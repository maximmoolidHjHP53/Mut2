use std::collections::HashSet;

uniffi::include_scaffolding!("mut2_core");

/// Removes duplicate IDs, keeping the first occurrence and the original order.
pub fn dedupe_ids(ids: Vec<String>) -> Vec<String> {
    let mut seen = HashSet::with_capacity(ids.len());
    ids.into_iter().filter(|id| seen.insert(id.clone())).collect()
}

#[cfg(test)]
mod tests {
    use super::dedupe_ids;

    #[test]
    fn keeps_first_occurrence_in_order() {
        let input = vec!["a", "b", "a", "c", "b"].into_iter().map(String::from).collect();
        assert_eq!(dedupe_ids(input), vec!["a", "b", "c"]);
    }
}
