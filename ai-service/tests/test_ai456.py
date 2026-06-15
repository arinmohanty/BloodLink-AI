"""AI-4/5/6 tests — all run on locally-available libraries (xgboost, sklearn)."""
from __future__ import annotations

from app.data.synthetic import SyntheticConfig, generate_all
from app.models.response import ResponseModel
from app.models import campaign
from app.models.chatbot import Chatbot, is_blocked


def test_ai4_classifier_beats_auc_target():
    data = generate_all(SyntheticConfig(seed=3, n_donors=800))
    model = ResponseModel()
    auc = model.train(data["alerts"])
    # the synthetic signal is learnable; US-8.4 target is AUC >= 0.75
    assert auc >= 0.75, f"AUC {auc:.3f} below target"


def test_ai4_predict_orders_by_likelihood():
    data = generate_all(SyntheticConfig(seed=3, n_donors=800))
    model = ResponseModel()
    model.train(data["alerts"])
    # near + engaged + rested should beat far + disengaged + recently-donated
    good = model.predict(distance_km=2, days_since_last_donation=200, prior_donations=8, engagement_score=0.9)
    poor = model.predict(distance_km=80, days_since_last_donation=10, prior_donations=0, engagement_score=0.1)
    assert good.probability > poor.probability
    assert 0.0 <= good.probability <= 1.0
    assert 0.0 <= good.confidence <= 1.0


def test_ai5_sms_respects_length_and_targets_compatible_groups():
    c = campaign.generate("O-", risk="CRITICAL", city="Bhubaneswar", channel="SMS", days_until_shortage=3)
    assert len(c.content) <= 160
    # O- is universal donor: only O- donors are compatible donors for an O- need
    assert c.audience.compatible_groups == ["O-"]
    # critical shortage widens the audience (lower probability threshold)
    assert c.audience.min_response_prob <= 0.25 + 1e-9


def test_ai5_email_has_subject_and_body():
    c = campaign.generate("AB+", risk="MEDIUM", city=None, channel="EMAIL")
    assert c.subject
    assert "donor" in c.content.lower()
    # AB+ universal recipient → many compatible donor groups
    assert len(c.audience.compatible_groups) == 8


def test_ai6_guardrail_blocks_medical_questions():
    assert is_blocked("Do I have anemia? what should i take?")
    bot = Chatbot()
    ans = bot.answer("Should I take medication for my low haemoglobin?")
    assert ans.refused
    assert "can't give medical" in ans.answer.lower() or "consult" in ans.answer.lower()


def test_ai6_answers_eligibility_question_with_sources():
    bot = Chatbot()
    ans = bot.answer("How often can I donate blood again after donating?")
    assert not ans.refused
    assert ans.sources  # grounded
    assert "90" in ans.answer or "interval" in ans.answer.lower()


def test_ai6_declines_when_out_of_scope():
    bot = Chatbot()
    ans = bot.answer("What is the capital of France?")
    assert not ans.refused
    assert ans.confidence == 0.0  # nothing relevant retrieved
