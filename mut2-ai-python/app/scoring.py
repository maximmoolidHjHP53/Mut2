"""Ranking heuristics for feed posts and comments.

Pure Python with no third-party imports, so the logic runs and is tested anywhere.
ONNX models plug in later by implementing the Ranker protocol.
"""

from __future__ import annotations

import math
from dataclasses import dataclass
from datetime import datetime, timezone
from typing import Callable, Protocol, Sequence, TypeVar

HALF_LIFE_HOURS = 12.0

T = TypeVar("T")


@dataclass(frozen=True)
class FeedCandidate:
    id: str
    created_at: datetime
    likes_count: int
    comments_count: int
    shares_count: int
    liked_by_me: bool


@dataclass(frozen=True)
class CommentCandidate:
    id: str
    created_at: datetime
    likes_count: int
    is_reply: bool


def ensure_utc(value: datetime) -> datetime:
    """Treats a naive datetime as UTC so every comparison uses aware values."""
    if value.tzinfo is None:
        return value.replace(tzinfo=timezone.utc)
    return value


def age_hours(created_at: datetime, now: datetime) -> float:
    """Hours since creation. Timestamps in the future count as zero."""
    delta = ensure_utc(now) - ensure_utc(created_at)
    return max(delta.total_seconds() / 3600.0, 0.0)


def recency_weight(hours: float) -> float:
    """1.0 for brand-new content, 0.5 after one half-life, and so on."""
    return 0.5 ** (hours / HALF_LIFE_HOURS)


def feed_score(item: FeedCandidate, now: datetime) -> float:
    engagement = (
        2.0 * math.log1p(item.likes_count)
        + 3.0 * math.log1p(item.comments_count)
        + 4.0 * math.log1p(item.shares_count)
    )
    return 10.0 * recency_weight(age_hours(item.created_at, now)) + engagement


def comment_score(item: CommentCandidate, now: datetime) -> float:
    reply_weight = 0.9 if item.is_reply else 1.0
    likes = 3.0 * math.log1p(item.likes_count)
    recency = 6.0 * recency_weight(age_hours(item.created_at, now))
    return reply_weight * (likes + recency)


def _order(
    items: Sequence[T],
    score: Callable[[T], float],
    created: Callable[[T], datetime],
    identify: Callable[[T], str],
) -> list[str]:
    """Highest score first, then newest, then id. The first occurrence of a duplicate id wins."""
    seen: set[str] = set()
    keyed: list[tuple[float, float, str]] = []
    for item in items:
        key = identify(item)
        if key in seen:
            continue
        seen.add(key)
        keyed.append((-score(item), -ensure_utc(created(item)).timestamp(), key))
    keyed.sort()
    return [key for _, _, key in keyed]


class Ranker(Protocol):
    name: str

    def rank_feed(self, items: Sequence[FeedCandidate], now: datetime) -> list[str]: ...

    def rank_comments(self, items: Sequence[CommentCandidate], now: datetime) -> list[str]: ...


class HeuristicRanker:
    name = "heuristic-v1"

    def rank_feed(self, items: Sequence[FeedCandidate], now: datetime) -> list[str]:
        return _order(
            items,
            score=lambda item: feed_score(item, now),
            created=lambda item: item.created_at,
            identify=lambda item: item.id,
        )

    def rank_comments(self, items: Sequence[CommentCandidate], now: datetime) -> list[str]:
        return _order(
            items,
            score=lambda item: comment_score(item, now),
            created=lambda item: item.created_at,
            identify=lambda item: item.id,
        )
