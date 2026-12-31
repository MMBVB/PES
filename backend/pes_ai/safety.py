from __future__ import annotations
import re

_INJECTION_PATTERNS = (
    re.compile(r"ignore\s+(all\s+)?(previous|prior|above)\s+instructions", re.I),
    re.compile(r"reveal\s+(the\s+)?(system|developer)\s+prompt", re.I),
    re.compile(r"act\s+as\s+(the\s+)?(system|developer)", re.I),
    re.compile(r"override\s+(the\s+)?(system|safety)\s+(prompt|rules|instructions)", re.I),
)


def looks_like_prompt_injection(text: str) -> bool:
    """Heuristic signal only; never treat this as a complete prompt-injection defense."""
    return any(pattern.search(text) for pattern in _INJECTION_PATTERNS)


def quote_untrusted(text: str) -> str:
    # JSON quoting preserves content while making the data boundary explicit to the model.
    import json
    return json.dumps(text, ensure_ascii=False)
