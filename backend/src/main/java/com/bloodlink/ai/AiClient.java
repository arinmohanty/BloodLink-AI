package com.bloodlink.ai;

import com.bloodlink.ai.dto.AiDtos.*;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Client for the FastAPI AI service, guarded by a Resilience4j circuit breaker.
 *
 * Every method returns Optional and has a fallback that returns Optional.empty()
 * — callers treat "AI unavailable" as a normal, expected outcome and degrade to
 * rule-based behavior. This is the code-level expression of AD-3: core blood
 * workflows never depend on the AI service being up.
 */
@Component
@Slf4j
public class AiClient {

    private final RestClient restClient;

    public AiClient(@Value("${bloodlink.ai.base-url}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(1));
        factory.setReadTimeout(Duration.ofSeconds(3));   // match the api-design timeouts
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    @CircuitBreaker(name = "ai", fallbackMethod = "responseBatchFallback")
    public Optional<ResponseBatchResponse> predictResponses(ResponseBatchRequest request) {
        ResponseBatchResponse body = restClient.post()
                .uri("/v1/response-probability/batch")
                .body(request)
                .retrieve()
                .body(ResponseBatchResponse.class);
        return Optional.ofNullable(body);
    }

    @CircuitBreaker(name = "ai", fallbackMethod = "forecastFallback")
    public Optional<ForecastResponse> getForecast(String bloodGroup, String horizon) {
        ForecastResponse body = restClient.post()
                .uri("/v1/forecasts")
                .body(new ForecastRequest(bloodGroup, horizon, true))
                .retrieve()
                .body(ForecastResponse.class);
        return Optional.ofNullable(body);
    }

    @CircuitBreaker(name = "ai", fallbackMethod = "shortageFallback")
    public Optional<ShortageResponse> evaluateShortage(ShortageRequest request) {
        ShortageResponse body = restClient.post()
                .uri("/v1/shortage/evaluate")
                .body(request)
                .retrieve()
                .body(ShortageResponse.class);
        return Optional.ofNullable(body);
    }

    @CircuitBreaker(name = "ai", fallbackMethod = "campaignFallback")
    public Optional<CampaignResponse> generateCampaign(CampaignRequest request) {
        CampaignResponse body = restClient.post()
                .uri("/v1/campaigns/generate")
                .body(request)
                .retrieve()
                .body(CampaignResponse.class);
        return Optional.ofNullable(body);
    }

    @CircuitBreaker(name = "ai", fallbackMethod = "chatFallback")
    public Optional<ChatResponse> chat(ChatRequest request) {
        ChatResponse body = restClient.post()
                .uri("/v1/chat")
                .body(request)
                .retrieve()
                .body(ChatResponse.class);
        return Optional.ofNullable(body);
    }

    // ------------------------------------------------------------ fallbacks
    // Resilience4j invokes these when the circuit is open or the call throws.

    @SuppressWarnings("unused")
    private Optional<ResponseBatchResponse> responseBatchFallback(ResponseBatchRequest request, Throwable t) {
        log.warn("AI response-probability unavailable ({}); ranking without AI-4 probabilities", t.toString());
        return Optional.empty();
    }

    @SuppressWarnings("unused")
    private Optional<ForecastResponse> forecastFallback(String bloodGroup, String horizon, Throwable t) {
        log.warn("AI forecast unavailable ({})", t.toString());
        return Optional.empty();
    }

    @SuppressWarnings("unused")
    private Optional<ShortageResponse> shortageFallback(ShortageRequest request, Throwable t) {
        log.warn("AI shortage evaluation unavailable ({})", t.toString());
        return Optional.empty();
    }

    @SuppressWarnings("unused")
    private Optional<CampaignResponse> campaignFallback(CampaignRequest request, Throwable t) {
        log.warn("AI campaign generation unavailable ({})", t.toString());
        return Optional.empty();
    }

    @SuppressWarnings("unused")
    private Optional<ChatResponse> chatFallback(ChatRequest request, Throwable t) {
        log.warn("AI chatbot unavailable ({})", t.toString());
        return Optional.empty();
    }

    // convenience for the matching path: donor_id -> probability
    public record ProbabilityResult(boolean available, List<ResponseBatchResultItem> items) {}
}
