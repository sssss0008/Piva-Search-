//! Extractive multi-page summary: TextRank, query bias and MMR redundancy removal.
//! It only selects sentences from the pages, and tags each with its source.

use crate::text::tokenize;
use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet};

#[derive(Deserialize)]
pub struct Source {
    pub text: String,
}

#[derive(Deserialize)]
pub struct SummaryRequest {
    pub query: String,
    pub sources: Vec<Source>,
    #[serde(default = "default_sentences")]
    pub max_sentences: usize,
}

fn default_sentences() -> usize {
    5
}

#[derive(Serialize, Debug)]
pub struct Sentence {
    pub text: String,
    /// Index of the source in the request.
    pub source: usize,
}

/// Bounds the quadratic similarity step so large pages stay fast on a phone.
const MAX_SENTENCES_PER_SOURCE: usize = 60;
const MAX_SOURCES: usize = 8;

/// Removes Markdown links, images and heading or list marks, keeping visible text.
fn clean_line(line: &str) -> String {
    let line = line.trim().trim_start_matches(['#', '>', '*', '-', '|', ' ']);
    let mut out = String::new();
    let mut rest = line;
    while let Some(open) = rest.find('[') {
        let Some(mid) = rest[open..].find("](").map(|m| open + m) else { break };
        let Some(close) = rest[mid..].find(')').map(|c| mid + c) else { break };
        let before = &rest[..open];
        match before.strip_suffix('!') {
            Some(b) => out.push_str(b),
            None => {
                out.push_str(before);
                out.push_str(&rest[open + 1..mid]);
            }
        }
        rest = &rest[close + 1..];
    }
    out.push_str(rest);
    out.replace("**", "").replace('`', "")
}

pub fn split_sentences(text: &str) -> Vec<String> {
    let mut out = Vec::new();
    for line in text.lines().map(clean_line) {
        let mut current = String::new();
        let mut chars = line.chars().peekable();
        while let Some(c) = chars.next() {
            current.push(c);
            let ends = matches!(c, '.' | '!' | '?' | '।')
                && chars.peek().is_none_or(|n| n.is_whitespace());
            if ends {
                out.push(std::mem::take(&mut current));
            }
        }
        out.push(current);
    }
    out.into_iter()
        .map(|s| s.trim().to_string())
        // Drops menu items and wall-of-text blobs.
        .filter(|s| s.split_whitespace().count() >= 6 && s.chars().count() <= 400)
        .collect()
}

fn cosine(a: &HashMap<String, f64>, b: &HashMap<String, f64>) -> f64 {
    let dot: f64 = a.iter().filter_map(|(k, v)| b.get(k).map(|w| v * w)).sum();
    let norm = |m: &HashMap<String, f64>| m.values().map(|v| v * v).sum::<f64>().sqrt();
    let d = norm(a) * norm(b);
    if d > 0.0 { dot / d } else { 0.0 }
}

pub fn summarize(req: &SummaryRequest) -> Vec<Sentence> {
    let mut sentences: Vec<(usize, usize, String)> = Vec::new();
    let mut seen = HashSet::new();
    for (source, page) in req.sources.iter().take(MAX_SOURCES).enumerate() {
        for (pos, s) in split_sentences(&page.text).into_iter().take(MAX_SENTENCES_PER_SOURCE).enumerate() {
            if seen.insert(s.to_lowercase()) {
                sentences.push((source, pos, s));
            }
        }
    }
    let n = sentences.len();
    if n == 0 {
        return Vec::new();
    }

    let tokens: Vec<Vec<String>> = sentences.iter().map(|s| tokenize(&s.2)).collect();
    let mut df: HashMap<&str, f64> = HashMap::new();
    for t in &tokens {
        for w in t.iter().map(String::as_str).collect::<HashSet<_>>() {
            *df.entry(w).or_default() += 1.0;
        }
    }
    let vectors: Vec<HashMap<String, f64>> = tokens
        .iter()
        .map(|t| {
            let mut v = HashMap::new();
            for w in t {
                *v.entry(w.clone()).or_insert(0.0) += (1.0 + n as f64 / df[w.as_str()]).ln();
            }
            v
        })
        .collect();

    let sim: Vec<Vec<f64>> = (0..n)
        .map(|i| (0..n).map(|j| if i == j { 0.0 } else { cosine(&vectors[i], &vectors[j]) }).collect())
        .collect();
    let out_sum: Vec<f64> = sim.iter().map(|row| row.iter().sum()).collect();
    let mut centrality = vec![1.0 / n as f64; n];
    for _ in 0..30 {
        centrality = (0..n)
            .map(|i| {
                let inbound: f64 = (0..n)
                    .filter(|&j| out_sum[j] > 0.0)
                    .map(|j| sim[j][i] / out_sum[j] * centrality[j])
                    .sum();
                0.15 / n as f64 + 0.85 * inbound
            })
            .collect();
    }
    let max_c = centrality.iter().copied().fold(f64::MIN_POSITIVE, f64::max);

    let query: HashSet<String> = tokenize(&req.query).into_iter().collect();
    let score: Vec<f64> = (0..n)
        .map(|i| {
            let words: HashSet<&String> = tokens[i].iter().collect();
            let hit = if query.is_empty() {
                0.0
            } else {
                query.iter().filter(|q| words.contains(q)).count() as f64 / query.len() as f64
            };
            let early = 1.0 / (1.0 + sentences[i].1 as f64 * 0.2);
            0.40 * centrality[i] / max_c + 0.45 * hit + 0.15 * early
        })
        .collect();

    let mut picked: Vec<usize> = Vec::new();
    while picked.len() < req.max_sentences.min(n) {
        let best = (0..n)
            .filter(|i| !picked.contains(i))
            .map(|i| {
                let overlap = picked.iter().map(|&p| sim[i][p]).fold(0.0, f64::max);
                (i, score[i] - 0.6 * overlap, overlap)
            })
            .filter(|c| c.2 < 0.7)
            .max_by(|a, b| a.1.total_cmp(&b.1));
        match best {
            Some((i, _, _)) => picked.push(i),
            None => break,
        }
    }
    picked
        .into_iter()
        .map(|i| Sentence { text: sentences[i].2.clone(), source: sentences[i].0 })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    fn run(query: &str, pages: &[&str], max: usize) -> Vec<Sentence> {
        summarize(&SummaryRequest {
            query: query.into(),
            sources: pages.iter().map(|p| Source { text: (*p).into() }).collect(),
            max_sentences: max,
        })
    }

    #[test]
    fn picks_relevant_without_duplicates() {
        let a = "Rust guarantees memory safety without using a garbage collector. The weather in the city was pleasant all week long.";
        let b = "Rust guarantees memory safety without using any garbage collector. Ownership rules let Rust free memory at compile time.";
        let out = run("rust memory", &[a, b], 2);
        assert_eq!(out.len(), 2);
        assert!(out.iter().all(|s| s.text.contains("Rust")));
        assert_ne!(out[0].text.contains("garbage"), out[1].text.contains("garbage"));
    }

    #[test]
    fn strips_markdown() {
        let s = split_sentences("## See [the Rust book](https://x.y/a.b) for more detail on this.");
        assert_eq!(s, vec!["See the Rust book for more detail on this."]);
    }

    #[test]
    fn nepali_sentences() {
        let s = split_sentences("नेपाल दक्षिण एसियामा रहेको एक सुन्दर देश हो। काठमाडौं यस देशको राजधानी र ठूलो सहर हो।");
        assert_eq!(s.len(), 2);
    }

    #[test]
    fn empty() {
        assert!(run("x", &[""], 5).is_empty());
    }
}
