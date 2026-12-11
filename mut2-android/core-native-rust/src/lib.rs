use std::collections::HashSet;

uniffi::include_scaffolding!("mut2_core");

/// Removes duplicate IDs, keeping the first occurrence and the original order.
pub fn dedupe_ids(ids: Vec<String>) -> Vec<String> {
    let mut seen = HashSet::with_capacity(ids.len());
    ids.into_iter().filter(|id| seen.insert(id.clone())).collect()
}

/// Filters out expired story IDs based on epoch milliseconds and deduplicates author order.
pub fn filter_active_story_authors(
    author_ids: Vec<String>,
    expires_at_ms: Vec<i64>,
    now_ms: i64,
) -> Vec<String> {
    let mut seen = HashSet::new();
    let mut out = Vec::new();
    for (uid, exp) in author_ids.into_iter().zip(expires_at_ms.into_iter()) {
        if exp > now_ms && seen.insert(uid.clone()) {
            out.push(uid);
        }
    }
    out
}
