//! Shared tokenizing helpers.

const STOP_WORDS: &[&str] = &[
    "a", "an", "and", "are", "as", "at", "be", "been", "but", "by", "can", "for", "from", "has",
    "have", "how", "in", "is", "it", "its", "of", "on", "or", "that", "the", "their", "there",
    "these", "they", "this", "to", "was", "were", "what", "when", "where", "which", "who", "will",
    "with", "you", "your",
];

/// Lowercased words without stop words. Splitting on whitespace and ASCII
/// punctuation keeps combining marks (for example Nepali vowel signs) intact.
pub fn tokenize(s: &str) -> Vec<String> {
    s.split(|c: char| c.is_whitespace() || c.is_ascii_punctuation() || "।॥“”‘’—–…".contains(c))
        .filter(|w| !w.is_empty())
        .map(str::to_lowercase)
        .filter(|w| !STOP_WORDS.contains(&w.as_str()))
        .collect()
}
