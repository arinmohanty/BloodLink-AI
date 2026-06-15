package com.bloodlink.ai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

/**
 * Wire DTOs for the AI service contract. snake_case from the Python side is mapped
 * with @JsonProperty so the Java side stays idiomatic camelCase.
 */
public final class AiDtos {

    private AiDtos() {}

    // ---- AI-4 response probability (batch) ----

    public record ResponseBatchItem(
            @JsonProperty("donor_id") String donorId,
            @JsonProperty("distance_km") double distanceKm,
            @JsonProperty("days_since_last_donation") Integer daysSinceLastDonation,
            @JsonProperty("prior_donations") int priorDonations,
            @JsonProperty("engagement_score") double engagementScore) {}

    public record ResponseBatchRequest(List<ResponseBatchItem> items) {}

    public record ResponseBatchResultItem(
            @JsonProperty("donor_id") String donorId,
            double probability,
            double confidence) {}

    public record ResponseBatchResponse(
            @JsonProperty("model_version") String modelVersion,
            Double auc,
            List<ResponseBatchResultItem> results) {}

    // ---- AI-5 campaign generation ----

    public record CampaignRequest(
            @JsonProperty("blood_group") String bloodGroup,
            @JsonProperty("risk_level") String riskLevel,
            String city,
            String channel,
            @JsonProperty("radius_km") double radiusKm,
            @JsonProperty("days_until_shortage") Integer daysUntilShortage) {}

    public record CampaignResponse(
            String channel,
            String subject,
            String content,
            Map<String, Object> audience,
            String rationale,
            List<String> warnings,
            @JsonProperty("model_version") String modelVersion) {}

    // ---- AI-2 forecast ----

    public record ForecastRequest(
            @JsonProperty("blood_group") String bloodGroup,
            String horizon,
            @JsonProperty("use_synthetic") boolean useSynthetic) {}

    public record ForecastPoint(
            @JsonProperty("period_start") String periodStart,
            @JsonProperty("predicted_units") double predictedUnits,
            @JsonProperty("lower_bound") double lowerBound,
            @JsonProperty("upper_bound") double upperBound) {}

    public record ModelForecast(
            @JsonProperty("model_name") String modelName,
            String horizon,
            Double mape,
            List<ForecastPoint> points) {}

    public record ForecastResponse(
            @JsonProperty("blood_group") String bloodGroup,
            String champion,
            List<ModelForecast> models) {}

    // ---- AI-3 shortage ----

    public record ShortageItemIn(
            @JsonProperty("blood_group") String bloodGroup,
            String component,
            @JsonProperty("current_units") int currentUnits) {}

    public record ShortageRequest(
            List<ShortageItemIn> items,
            @JsonProperty("use_synthetic_demand") boolean useSyntheticDemand) {}

    public record ShortageItemOut(
            @JsonProperty("blood_group") String bloodGroup,
            String component,
            @JsonProperty("current_units") int currentUnits,
            @JsonProperty("days_until_shortage") Integer daysUntilShortage,
            @JsonProperty("risk_level") String riskLevel,
            String recommendation) {}

    public record ShortageResponse(List<ShortageItemOut> assessments) {}

    // ---- AI-6 chatbot ----

    public record ChatRequest(String message, List<Map<String, String>> history) {}

    public record ChatSource(String title, String section, String category) {}

    public record ChatResponse(
            String answer,
            List<ChatSource> sources,
            boolean refused,
            double confidence,
            @JsonProperty("model_version") String modelVersion) {}
}
