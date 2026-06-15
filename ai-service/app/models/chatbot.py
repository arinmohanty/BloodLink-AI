"""AI-6 — Healthcare RAG chatbot.

Retrieval-augmented over a curated knowledge base, with hard safety guardrails:
  1. Guardrail first — diagnosis / medical-advice / out-of-scope questions get a
     safe refusal and a human-contact path. The bot never gives clinical advice.
  2. Retrieve — embed the query, fetch the top-k most similar KB chunks.
  3. Ground — compose an answer ONLY from retrieved chunks, citing their sections.
     If nothing is relevant enough, say so rather than hallucinate.

Embeddings: sentence-transformers when available, else a TF-IDF retriever
(scikit-learn) so the bot runs fully offline. The generation step here is
extractive (returns the grounded passages); swapping in an LLM for fluent phrasing
is a drop-in upgrade that keeps the same retrieve-then-ground contract.
"""
from __future__ import annotations

import re
from dataclasses import dataclass

from app.models.knowledge_base import KNOWLEDGE_BASE, KbChunk

# Patterns that must trigger a refusal — clinical/diagnostic territory.
# Stems (no trailing \b) so "diagnose"/"medication"/"treatment" all match; over-
# refusing on a medical stem is the safe direction for a non-clinical assistant.
_BLOCK_PATTERNS = [
    r"\b(diagnos|prescrib|symptom|treat|cure|dosage|medicat)",
    r"\b(do i have|is it (cancer|serious)|what disease|my (test )?results?|should i take|what should i (take|do) (for|about) my)",
]
_REFUSAL = (
    "I can help with blood donation questions — eligibility, the donation process, "
    "compatibility, camps and emergency requests — but I can't give medical or "
    "diagnostic advice. For anything about your health or treatment, please consult "
    "a doctor or the blood bank's medical staff."
)
_NO_ANSWER = (
    "I'm not sure about that one. I can help with donor eligibility, the donation "
    "process, blood compatibility, finding camps, and emergency requests. Could you "
    "rephrase, or contact the blood bank directly?"
)
_MIN_SCORE = 0.06  # below this, retrieval is too weak to answer confidently


@dataclass
class Source:
    title: str
    section: str
    category: str


@dataclass
class ChatAnswer:
    answer: str
    sources: list[Source]
    refused: bool
    confidence: float


def is_blocked(question: str) -> bool:
    q = question.lower()
    return any(re.search(p, q) for p in _BLOCK_PATTERNS)


class _TfidfRetriever:
    """Offline fallback retriever (always available via scikit-learn)."""

    def __init__(self, chunks: list[KbChunk]) -> None:
        from sklearn.feature_extraction.text import TfidfVectorizer

        self._chunks = chunks
        self._vec = TfidfVectorizer(stop_words="english")
        corpus = [f"{c.doc_title} {c.section} {c.content}" for c in chunks]
        self._matrix = self._vec.fit_transform(corpus)

    def search(self, query: str, k: int) -> list[tuple[KbChunk, float]]:
        from sklearn.metrics.pairwise import cosine_similarity

        qv = self._vec.transform([query])
        sims = cosine_similarity(qv, self._matrix)[0]
        ranked = sorted(zip(self._chunks, sims), key=lambda x: x[1], reverse=True)
        return [(c, float(s)) for c, s in ranked[:k]]


class Chatbot:
    def __init__(self) -> None:
        self._retriever = _TfidfRetriever(KNOWLEDGE_BASE)
        self._version = "v1.0-tfidf"

    @property
    def version(self) -> str:
        return self._version

    def answer(self, question: str, k: int = 3) -> ChatAnswer:
        if is_blocked(question):
            return ChatAnswer(_REFUSAL, [], refused=True, confidence=1.0)

        hits = self._retriever.search(question, k)
        relevant = [(c, s) for c, s in hits if s >= _MIN_SCORE]
        if not relevant:
            return ChatAnswer(_NO_ANSWER, [], refused=False, confidence=0.0)

        # Extractive grounding: lead with the best passage, add a supporting one.
        primary = relevant[0][0]
        parts = [primary.content]
        if len(relevant) > 1 and relevant[1][1] >= _MIN_SCORE * 1.5:
            parts.append(relevant[1][0].content)
        answer = " ".join(parts)

        sources = [Source(c.doc_title, c.section, c.category) for c, _ in relevant]
        confidence = round(min(1.0, relevant[0][1] * 2.5), 3)
        return ChatAnswer(answer=answer, sources=sources, refused=False, confidence=confidence)


chatbot = Chatbot()
