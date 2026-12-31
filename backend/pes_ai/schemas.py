from __future__ import annotations
from pydantic import BaseModel, Field, ConfigDict
from typing import Literal


class ChatTurn(BaseModel):
    model_config = ConfigDict(extra="forbid")
    role: Literal["user", "assistant"]
    content: str = Field(min_length=1, max_length=16000)


class ChatRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    conversation_id: str | None = Field(default=None, max_length=80)
    client_message_id: str | None = Field(default=None, max_length=80)
    message: str = Field(min_length=1, max_length=16000)
    history: list[ChatTurn] = Field(default_factory=list, max_length=80)
    mode: Literal["companion", "analyst", "coach", "researcher", "executor"] = "companion"
    stream: bool = True
    preferred_model: str | None = Field(default=None, max_length=120)


class Usage(BaseModel):
    input_tokens: int | None = None
    output_tokens: int | None = None
    total_tokens: int | None = None
    cost_usd_estimate: float | None = None
    cost_is_estimate: bool = True


class ChatResponse(BaseModel):
    conversation_id: str
    message_id: str
    content: str
    provider: str
    model: str
    usage: Usage


class MemorySourceMessage(BaseModel):
    model_config = ConfigDict(extra="forbid")
    id: str = Field(min_length=1, max_length=80)
    role: Literal["user", "assistant"]
    content: str = Field(min_length=1, max_length=5000)


class MemoryExtractionRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    conversation_id: str = Field(min_length=1, max_length=80)
    source_message_ids: list[str] = Field(default_factory=list, max_length=40)
