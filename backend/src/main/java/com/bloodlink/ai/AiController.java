package com.bloodlink.ai;

import com.bloodlink.ai.dto.AiDtos;
import com.bloodlink.ai.dto.AiDtos.*;
import com.bloodlink.common.error.ApiException;
import com.bloodlink.common.error.ErrorCode;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Backend façade over the AI service. Clients never reach the AI service directly;
 * this layer adds authorization, and turns "AI unavailable" (circuit open) into a
 * clean 503 AI_UNAVAILABLE for the AI-only features (chat, campaign generation).
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "ai", description = "Chatbot, campaign generation, forecasts and insights")
public class AiController {

    private final AiClient aiClient;
    private final AiInsightsService insightsService;

    // ---- AI insights feed + forecasts ----

    @GetMapping("/ai/insights")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','BLOOD_BANK_ADMIN','HOSPITAL_ADMIN')")
    public AiInsightsService.InsightsResponse insights() {
        return insightsService.insights();
    }

    @GetMapping("/ai/forecasts")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','BLOOD_BANK_ADMIN','HOSPITAL_ADMIN')")
    public AiDtos.ForecastResponse forecasts(@RequestParam String group,
                                             @RequestParam(defaultValue = "WEEKLY") String horizon) {
        return insightsService.forecast(group, horizon);
    }

    // ---- AI-6 chatbot: available to any authenticated user ----

    public record ChatMessageRequest(@NotBlank @Size(max = 1000) String message) {}

    @PostMapping("/chat/messages")
    public ChatResponse chat(@Valid @RequestBody ChatMessageRequest req) {
        return aiClient.chat(new ChatRequest(req.message(), List.of()))
                .orElseThrow(() -> new ApiException(ErrorCode.AI_UNAVAILABLE,
                        "The assistant is temporarily unavailable. See the FAQ, or contact the blood bank."));
    }

    // ---- AI-5 campaign generation: blood bank admins ----

    public record GenerateCampaignRequest(
            @NotBlank String bloodGroup,
            String riskLevel,
            String city,
            String channel,
            Integer daysUntilShortage) {}

    @PostMapping("/campaigns/generate")
    @PreAuthorize("hasRole('BLOOD_BANK_ADMIN')")
    public CampaignResponse generate(@Valid @RequestBody GenerateCampaignRequest req) {
        CampaignRequest aiReq = new CampaignRequest(
                req.bloodGroup(),
                req.riskLevel() == null ? "HIGH" : req.riskLevel(),
                req.city(),
                req.channel() == null ? "SMS" : req.channel(),
                25.0,
                req.daysUntilShortage());
        return aiClient.generateCampaign(aiReq)
                .orElseThrow(() -> new ApiException(ErrorCode.AI_UNAVAILABLE,
                        "Campaign generation is temporarily unavailable. Try again shortly."));
    }
}
