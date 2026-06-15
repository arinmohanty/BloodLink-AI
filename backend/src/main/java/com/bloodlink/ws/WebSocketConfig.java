package com.bloodlink.ws;

import com.bloodlink.auth.security.AuthPrincipal;
import com.bloodlink.auth.security.JwtService;
import com.bloodlink.common.Enums.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.security.Principal;
import java.util.Set;

/**
 * STOMP broker (api-design §3.10): JWT auth on CONNECT, tenant authorization on
 * SUBSCRIBE. Simple in-memory broker in v1; swap to a RabbitMQ relay for replicas
 * (architecture §9) without touching publishers.
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
@Slf4j
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtService jwtService;

    @Value("${bloodlink.cors.allowed-origins}")
    private String allowedOrigins;

    /** STOMP user principal wrapping the JWT identity. */
    public record WsUser(AuthPrincipal auth) implements Principal {
        @Override
        public String getName() {
            return auth.userId().toString();
        }
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOrigins(allowedOrigins.split(","));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setUserDestinationPrefix("/user");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor
                        .getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null) {
                    return message;
                }
                if (StompCommand.CONNECT.equals(accessor.getCommand())) {
                    String header = accessor.getFirstNativeHeader("Authorization");
                    if (header == null || !header.startsWith("Bearer ")) {
                        throw new IllegalArgumentException("Missing bearer token on WS connect");
                    }
                    AuthPrincipal principal = jwtService.verify(header.substring(7))
                            .orElseThrow(() -> new IllegalArgumentException("Invalid WS token"));
                    accessor.setUser(new WsUser(principal));
                }
                if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
                    authorizeSubscription(accessor);
                }
                return message;
            }
        });
    }

    /** Server-side topic authorization — clients cannot subscribe across tenants. */
    private void authorizeSubscription(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        Principal user = accessor.getUser();
        if (destination == null || !(user instanceof WsUser wsUser)) {
            throw new IllegalArgumentException("Unauthenticated subscription");
        }
        AuthPrincipal auth = wsUser.auth();

        // Personal queues are routed per-user by the broker; always allowed.
        if (destination.startsWith("/user/")) {
            return;
        }
        if (destination.startsWith("/topic/emergency.board")) {
            if (!Set.of(Role.EMERGENCY_OPERATOR, Role.SUPER_ADMIN).contains(auth.role())) {
                deny(destination, auth);
            }
            return;
        }
        if (destination.startsWith("/topic/tenant.")) {
            String tenantSegment = destination.substring("/topic/tenant.".length());
            String tenantId = tenantSegment.substring(0, tenantSegment.indexOf('.'));
            boolean allowed = auth.role() == Role.SUPER_ADMIN
                    || (auth.tenantId() != null && auth.tenantId().toString().equals(tenantId));
            if (!allowed) {
                deny(destination, auth);
            }
            return;
        }
        deny(destination, auth);
    }

    private void deny(String destination, AuthPrincipal auth) {
        log.warn("WS subscription denied: user={} role={} dest={}",
                auth.userId(), auth.role(), destination);
        throw new IllegalArgumentException("Subscription not allowed: " + destination);
    }
}
