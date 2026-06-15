"""Curated knowledge base for the RAG chatbot (AI-6).

Each document is one topic, split into retrievable chunks. In production these
live in ai.kb_documents / ai.kb_chunks (with embeddings); here they seed both the
in-memory retriever and the schema migration. Content is general donation guidance
only — never diagnosis (the guardrail enforces that separately).
"""
from __future__ import annotations

from dataclasses import dataclass


@dataclass(frozen=True)
class KbChunk:
    doc_title: str
    category: str
    section: str
    content: str


KNOWLEDGE_BASE: list[KbChunk] = [
    KbChunk("Eligibility basics", "ELIGIBILITY", "Age and weight",
            "To donate whole blood you must generally be between 18 and 65 years old and weigh at "
            "least 50 kg. These thresholds keep both the donor and recipient safe."),
    KbChunk("Eligibility basics", "ELIGIBILITY", "Donation interval",
            "After a whole-blood donation you should wait before donating again so your body can "
            "replenish red cells. BloodLink uses a configurable interval, commonly around 90 days. "
            "You will be reminded automatically when you become eligible again."),
    KbChunk("Eligibility basics", "ELIGIBILITY", "Temporary deferral",
            "You may be temporarily deferred after a tattoo or piercing (about 3 months), recent "
            "illness, certain medications, pregnancy, or recent travel to some regions. When in "
            "doubt, the blood bank staff make the final decision at screening."),
    KbChunk("Donation process", "PROCESS", "What happens on the day",
            "A donation visit takes about 30-45 minutes. Staff check your haemoglobin and basic "
            "vitals, you donate roughly 450 ml over 8-10 minutes, then you rest and have a snack. "
            "A single whole-blood donation can help up to three patients."),
    KbChunk("Donation process", "PROCESS", "Before and after",
            "Eat a good meal and drink water before donating, and avoid heavy exercise right after. "
            "Most donors feel completely normal within a short rest period."),
    KbChunk("Blood compatibility", "COMPATIBILITY", "Universal donor and recipient",
            "For red cells, O negative is the universal donor (anyone can receive it) and AB positive "
            "is the universal recipient (can receive from anyone). Rh-negative recipients should only "
            "receive Rh-negative red cells."),
    KbChunk("Blood compatibility", "COMPATIBILITY", "Group matching",
            "In an emergency, exact-group blood is preferred, but compatible alternatives can be used: "
            "for example an A negative patient can receive A negative or O negative red cells."),
    KbChunk("Scheduling and camps", "SCHEDULING", "Finding a camp",
            "BloodLink lists published donation camps near you, sorted by distance. You can register "
            "interest in a camp, and you'll get reminders when you're eligible to donate again."),
    KbChunk("Emergency guidance", "EMERGENCY", "Requesting blood urgently",
            "If you need blood urgently, use the Emergency Request form. You'll receive a tracking "
            "code and an operator is notified immediately. The platform contacts compatible nearby "
            "donors on your behalf — your personal details are never shared directly with donors."),
    KbChunk("Emergency guidance", "EMERGENCY", "Responding to an alert",
            "If you receive an emergency alert, it means a patient near you needs your blood group. "
            "You can accept or decline in one tap. Accepting shares only your response, not your "
            "phone number — BloodLink mediates all contact."),
]
