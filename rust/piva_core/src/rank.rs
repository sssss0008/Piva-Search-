//! Relevance first, then domain authority, the upstream order and HTTPS.

use crate::text::tokenize;
use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet};

#[derive(Deserialize, Clone)]
pub struct Doc {
    pub url: String,
    pub domain: String,
    pub title: String,
    #[serde(default)]
    pub snippet: String,
    /// Position in a popularity list (1 = most visited), if the domain is listed.
    #[serde(default)]
    pub traffic_rank: Option<u32>,
}

#[derive(Deserialize)]
pub struct RankRequest {
    pub query: String,
    pub docs: Vec<Doc>,
}

#[derive(Serialize, Debug)]
pub struct Ranked {
    /// Index of the document in the request.
    pub index: usize,
    pub score: f64,
    pub relevance: f64,
    pub authority: f64,
}

const MAX_LISTED_RANK: f64 = 100_000.0;
const MAX_PER_DOMAIN: usize = 2;

/// Domain authority in 0..=1. Government and academic suffixes get a high floor.
pub fn authority(domain: &str, traffic_rank: Option<u32>) -> f64 {
    let d = domain.trim().trim_end_matches('.').to_lowercase();
    let popularity = match traffic_rank {
        Some(r) => (1.0 - f64::from(r.max(1)).ln() / MAX_LISTED_RANK.ln()).clamp(0.2, 1.0),
        None => 0.2,
    };
    let labels: Vec<&str> = d.split('.').collect();
    let n = labels.len();
    let institutional = |l: &str| matches!(l, "gov" | "edu" | "mil" | "ac");
    // "nih.gov" or "ox.ac.uk" / "tu.edu.np". A look-alike such as "gov.example.com" does not match.
    let official = (n >= 2 && matches!(labels[n - 1], "gov" | "edu" | "mil"))
        || (n >= 3 && labels[n - 1].len() == 2 && institutional(labels[n - 2]));
    if official {
        popularity.max(0.85)
    } else {
        popularity
    }
}

/// BM25 over title (counted three times) and snippet, scaled to 0..=1.
fn relevance(query: &str, docs: &[Doc]) -> Vec<f64> {
    let terms: HashSet<String> = tokenize(query).into_iter().collect();
    if terms.is_empty() || docs.is_empty() {
        return vec![0.0; docs.len()];
    }
    let bags: Vec<Vec<String>> = docs
        .iter()
        .map(|d| {
            let mut bag = tokenize(&d.snippet);
            let title = tokenize(&d.title);
            for _ in 0..3 {
                bag.extend(title.iter().cloned());
            }
            bag
        })
        .collect();
    let n = docs.len() as f64;
    let avg = (bags.iter().map(Vec::len).sum::<usize>() as f64 / n).max(1.0);
    let mut scores = vec![0.0; docs.len()];
    for term in &terms {
        let df = bags.iter().filter(|b| b.contains(term)).count() as f64;
        let idf = (1.0 + (n - df + 0.5) / (df + 0.5)).ln();
        for (score, bag) in scores.iter_mut().zip(&bags) {
            let tf = bag.iter().filter(|t| *t == term).count() as f64;
            *score += idf * tf * 2.2 / (tf + 1.2 * (0.25 + 0.75 * bag.len() as f64 / avg));
        }
    }
    let max = scores.iter().copied().fold(0.0, f64::max);
    if max > 0.0 {
        scores.iter_mut().for_each(|s| *s /= max);
    }
    scores
}

pub fn rank(req: &RankRequest) -> Vec<Ranked> {
    let rel = relevance(&req.query, &req.docs);
    let mut out: Vec<Ranked> = req
        .docs
        .iter()
        .enumerate()
        .map(|(i, d)| {
            let auth = authority(&d.domain, d.traffic_rank);
            let prior = 1.0 / (1.0 + i as f64 * 0.15);
            let https = if d.url.starts_with("https://") { 1.0 } else { 0.0 };
            // Authority counts for little on an off-topic page.
            let score = 0.45 * rel[i]
                + 0.30 * auth * (0.3 + 0.7 * rel[i])
                + 0.20 * prior
                + 0.05 * https;
            Ranked { index: i, score, relevance: rel[i], authority: auth }
        })
        .collect();
    out.sort_by(|a, b| b.score.total_cmp(&a.score));

    // Keep one site from filling the top of the page.
    let mut seen: HashMap<String, usize> = HashMap::new();
    let (mut head, tail): (Vec<_>, Vec<_>) = out.into_iter().partition(|r| {
        let count = seen.entry(req.docs[r.index].domain.to_lowercase()).or_insert(0);
        *count += 1;
        *count <= MAX_PER_DOMAIN
    });
    head.extend(tail);
    head
}

#[cfg(test)]
mod tests {
    use super::*;

    fn doc(domain: &str, title: &str, rank: Option<u32>) -> Doc {
        Doc {
            url: format!("https://{domain}/{}", title.len()),
            domain: domain.into(),
            title: title.into(),
            snippet: String::new(),
            traffic_rank: rank,
        }
    }

    fn order(query: &str, docs: Vec<Doc>) -> Vec<usize> {
        rank(&RankRequest { query: query.into(), docs }).iter().map(|r| r.index).collect()
    }

    #[test]
    fn authority_breaks_ties() {
        let docs = vec![
            doc("small.example", "Rust memory safety", None),
            doc("wikipedia.org", "Rust memory safety", Some(12)),
        ];
        assert_eq!(order("rust memory", docs), vec![1, 0]);
    }

    #[test]
    fn relevance_beats_authority() {
        let docs = vec![
            doc("google.com", "Weather today", Some(1)),
            doc("small.example", "Rust memory safety", None),
        ];
        assert_eq!(order("rust memory", docs), vec![1, 0]);
    }

    #[test]
    fn caps_one_domain() {
        let docs = vec![
            doc("a.example", "rust one", None),
            doc("a.example", "rust two!", None),
            doc("a.example", "rust three", None),
            doc("b.example", "rust", None),
        ];
        assert_eq!(*order("rust", docs).last().unwrap(), 2);
    }

    #[test]
    fn official_suffixes_and_lookalikes() {
        assert!(authority("tu.edu.np", None) >= 0.85);
        assert!(authority("nih.gov", None) >= 0.85);
        assert!(authority("gov.example.com", None) < 0.5);
        assert!(authority("edu.com", None) < 0.5);
    }

    #[test]
    fn empty_input() {
        assert!(order("", vec![]).is_empty());
    }
}
