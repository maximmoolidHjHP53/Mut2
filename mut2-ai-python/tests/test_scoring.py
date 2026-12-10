import unittest
from datetime import datetime, timedelta, timezone

from app.scoring import (
    CommentCandidate,
    FeedCandidate,
    HeuristicRanker,
    age_hours,
    recency_weight,
)

NOW = datetime(2026, 12, 10, 12, 0, tzinfo=timezone.utc)


def post(post_id, hours_ago, likes=0, comments=0, shares=0):
    return FeedCandidate(
        id=post_id,
        created_at=NOW - timedelta(hours=hours_ago),
        likes_count=likes,
        comments_count=comments,
        shares_count=shares,
        liked_by_me=False,
    )


class RecencyTests(unittest.TestCase):
    def test_brand_new_content_has_full_weight(self):
        self.assertEqual(recency_weight(0), 1.0)

    def test_one_half_life_halves_the_weight(self):
        self.assertAlmostEqual(recency_weight(12), 0.5)

    def test_future_timestamps_count_as_zero_age(self):
        self.assertEqual(age_hours(NOW + timedelta(hours=1), NOW), 0.0)


class FeedRankingTests(unittest.TestCase):
    def setUp(self):
        self.ranker = HeuristicRanker()

    def test_empty_input_returns_empty_order(self):
        self.assertEqual(self.ranker.rank_feed([], NOW), [])

    def test_newer_post_wins_when_engagement_is_equal(self):
        order = self.ranker.rank_feed([post("old", 30), post("new", 1)], NOW)
        self.assertEqual(order, ["new", "old"])

    def test_strong_engagement_can_outrank_a_newer_post(self):
        viral = post("viral", 6, likes=50_000, comments=3_000, shares=900)
        fresh = post("fresh", 0.5)
        self.assertEqual(self.ranker.rank_feed([fresh, viral], NOW)[0], "viral")

    def test_duplicate_ids_are_returned_once(self):
        order = self.ranker.rank_feed(
            [post("a", 1), post("a", 1, likes=5), post("b", 2)],
            NOW,
        )
        self.assertEqual(sorted(order), ["a", "b"])
        self.assertEqual(len(order), 2)

    def test_naive_datetimes_are_treated_as_utc(self):
        naive_recent = FeedCandidate(
            id="naive",
            created_at=datetime(2026, 12, 10, 11, 0),
            likes_count=0,
            comments_count=0,
            shares_count=0,
            liked_by_me=False,
        )
        aware_older = post("aware", 2)
        self.assertEqual(self.ranker.rank_feed([aware_older, naive_recent], NOW), ["naive", "aware"])


class CommentRankingTests(unittest.TestCase):
    def setUp(self):
        self.ranker = HeuristicRanker()

    def test_empty_input_returns_empty_order(self):
        self.assertEqual(self.ranker.rank_comments([], NOW), [])

    def test_well_liked_older_comment_beats_fresh_unliked_one(self):
        liked = CommentCandidate("liked", NOW - timedelta(hours=5), 40, False)
        fresh = CommentCandidate("fresh", NOW - timedelta(minutes=6), 0, False)
        self.assertEqual(self.ranker.rank_comments([fresh, liked], NOW)[0], "liked")

    def test_top_level_comment_ranks_above_reply_with_equal_signals(self):
        top = CommentCandidate("top", NOW, 5, False)
        reply = CommentCandidate("reply", NOW, 5, True)
        self.assertEqual(self.ranker.rank_comments([reply, top], NOW), ["top", "reply"])


if __name__ == "__main__":
    unittest.main()
