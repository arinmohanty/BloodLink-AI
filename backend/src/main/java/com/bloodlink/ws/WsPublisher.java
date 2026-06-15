package com.bloodlink.ws;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/**
 * Thin façade over the STOMP broker so domain modules never depend on messaging
 * internals. Topic names follow api-design.md §3.10.
 */
@Service
@RequiredArgsConstructor
public class WsPublisher {

    private final SimpMessagingTemplate template;

    public void requestUpdate(UUID tenantId, Map<String, Object> payload) {
        if (tenantId != null) {
            template.convertAndSend("/topic/tenant." + tenantId + ".requests", payload);
        }
    }

    public void inventoryUpdate(UUID bloodBankId, Map<String, Object> payload) {
        template.convertAndSend("/topic/tenant." + bloodBankId + ".inventory", payload);
    }

    public void emergencyBoard(Map<String, Object> payload) {
        template.convertAndSend("/topic/emergency.board", payload);
    }

    public void toUser(UUID userId, String queue, Map<String, Object> payload) {
        template.convertAndSendToUser(userId.toString(), queue, payload);
    }
}
