"""Mut2 AI service: feed and comment ranking.

Only the Supabase Edge Functions call these endpoints. The Android app never does.
Every ranking endpoint requires the shared service token in the
x-mut2-service-token header. If MUT2_SERVICE_TOKEN is not set, the endpoints refuse
requests (fail closed).
"""

import hmac
import os
from datetime import datetime, timezone
from typing import Annotated

from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel, Field

from app.scoring import CommentCandidate, FeedCandidate, HeuristicRanker, Ranker

MAX_ITEMS = 100

app = FastAPI(title="Mut2 AI service", version="0.2.0")
ranker: Ranker = HeuristicRanker()


class FeedItemIn(BaseModel):
    id: str = Field(min_length=1, max_length=64)
    created_at: datetime
    likes_count: int = Field(default=0, ge=0)
    comments_count: int = Field(default=0, ge=0)
    shares_count: int = Field(default=0, ge=0)
    liked_by_me: bool = False


class RankFeedIn(BaseModel):
    items: list[FeedItemIn] = Field(max_length=MAX_ITEMS)


class CommentItemIn(BaseModel):
    id: str = Field(min_length=1, max_length=64)
    created_at: datetime
    likes_count: int = Field(default=0, ge=0)
    is_reply: bool = False


class RankCommentsIn(BaseModel):
    items: list[CommentItemIn] = Field(max_length=MAX_ITEMS)


class RankingOut(BaseModel):
    order: list[str]
    model: str


def require_service_token(
    x_mut2_service_token: Annotated[str | None, Header()] = None,
) -> None:
    expected = os.environ.get("MUT2_SERVICE_TOKEN", "")
    if not expected:
        raise HTTPException(status_code=503, detail="service token not configured")
    presented = x_mut2_service_token or ""
    if not hmac.compare_digest(presented.encode("utf-8"), expected.encode("utf-8")):
        raise HTTPException(status_code=401, detail="invalid service token")


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


@app.post(
    "/rank-feed",
    response_model=RankingOut,
    dependencies=[Depends(require_service_token)],
)
def rank_feed(body: RankFeedIn) -> RankingOut:
    now = datetime.now(timezone.utc)
    candidates = [
        FeedCandidate(
            id=item.id,
            created_at=item.created_at,
            likes_count=item.likes_count,
            comments_count=item.comments_count,
            shares_count=item.shares_count,
            liked_by_me=item.liked_by_me,
        )
        for item in body.items
    ]
    return RankingOut(order=ranker.rank_feed(candidates, now), model=ranker.name)


@app.post(
    "/rank-comments",
    response_model=RankingOut,
    dependencies=[Depends(require_service_token)],
)
def rank_comments(body: RankCommentsIn) -> RankingOut:
    now = datetime.now(timezone.utc)
    candidates = [
        CommentCandidate(
            id=item.id,
            created_at=item.created_at,
            likes_count=item.likes_count,
            is_reply=item.is_reply,
        )
        for item in body.items
    ]
    return RankingOut(order=ranker.rank_comments(candidates, now), model=ranker.name)
