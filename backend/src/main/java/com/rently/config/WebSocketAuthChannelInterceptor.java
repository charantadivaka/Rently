package com.rently.config;

import com.rently.repository.BookingRepository;
import com.rently.repository.ChatRoomRepository;
import com.rently.security.JwtTokenProvider;
import com.rently.security.UserDetailsServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketAuthChannelInterceptor implements ChannelInterceptor {

    private final JwtTokenProvider tokenProvider;
    private final UserDetailsServiceImpl userDetailsService;
    private final ChatRoomRepository chatRoomRepository;
    private final BookingRepository bookingRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();
        if (command == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(command)) {
            authenticateConnect(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            Authentication auth = requireAuthenticated(accessor);
            authorizeSubscribe(accessor.getDestination(), auth);
        } else if (StompCommand.SEND.equals(command)) {
            requireAuthenticated(accessor);
            authorizeSend(accessor.getDestination());
        }

        return message;
    }

    private void authenticateConnect(StompHeaderAccessor accessor) {
        String authHeader = accessor.getFirstNativeHeader("Authorization");
        if (!StringUtils.hasText(authHeader)) {
            authHeader = accessor.getFirstNativeHeader("authorization");
        }
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            throw new AccessDeniedException("Missing or invalid WebSocket Authorization header");
        }

        String jwt = authHeader.substring(7);
        if (!tokenProvider.validateAccessToken(jwt)) {
            throw new AccessDeniedException("Invalid or expired WebSocket JWT token");
        }

        String email = tokenProvider.extractEmail(jwt);
        UserDetails userDetails = userDetailsService.loadUserByUsername(email);
        if (!userDetails.isEnabled()) {
            throw new AccessDeniedException("User account is disabled");
        }

        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
        accessor.setUser(auth);
    }

    private Authentication requireAuthenticated(StompHeaderAccessor accessor) {
        if (accessor.getUser() instanceof Authentication auth && auth.isAuthenticated()) {
            return auth;
        }
        throw new AccessDeniedException("Unauthenticated WebSocket operation");
    }

    private void authorizeSubscribe(String destination, Authentication auth) {
        if (!StringUtils.hasText(destination)) {
            throw new AccessDeniedException("Subscription destination is required");
        }

        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (isAdmin) {
            return;
        }

        String email = auth.getName();
        if (destination.startsWith("/topic/chat/")) {
            Long roomId = parseIdSuffix(destination, "/topic/chat/");
            if (!chatRoomRepository.isParticipant(roomId, email)) {
                log.warn("Unauthorized chat subscription attempt by {} to {}", email, destination);
                throw new AccessDeniedException("Not authorized to subscribe to this chat room");
            }
        } else if (destination.startsWith("/topic/tracking/")) {
            Long bookingId = parseIdSuffix(destination, "/topic/tracking/");
            if (!bookingRepository.isParticipant(bookingId, email)) {
                log.warn("Unauthorized tracking subscription attempt by {} to {}", email, destination);
                throw new AccessDeniedException("Not authorized to subscribe to this tracking topic");
            }
        } else if (destination.startsWith("/topic/sos/")) {
            Long bookingId = parseIdSuffix(destination, "/topic/sos/");
            if (!bookingRepository.isParticipant(bookingId, email)) {
                log.warn("Unauthorized SOS subscription attempt by {} to {}", email, destination);
                throw new AccessDeniedException("Not authorized to subscribe to this SOS topic");
            }
        } else if (!destination.startsWith("/user/")) {
            log.warn("Rejected subscription to unsupported destination {} by {}", destination, email);
            throw new AccessDeniedException("Not authorized to subscribe to destination: " + destination);
        }
    }

    private void authorizeSend(String destination) {
        if (!StringUtils.hasText(destination) || !destination.startsWith("/app/")) {
            log.warn("Rejected direct STOMP SEND to restricted destination: {}", destination);
            throw new AccessDeniedException("Client SEND is only permitted to /app/* destinations");
        }
    }

    private Long parseIdSuffix(String destination, String prefix) {
        try {
            return Long.parseLong(destination.substring(prefix.length()));
        } catch (NumberFormatException ex) {
            throw new AccessDeniedException("Invalid topic destination: " + destination);
        }
    }
}
