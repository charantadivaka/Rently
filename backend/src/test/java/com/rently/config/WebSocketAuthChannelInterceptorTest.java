package com.rently.config;

import com.rently.repository.BookingRepository;
import com.rently.repository.ChatRoomRepository;
import com.rently.security.JwtTokenProvider;
import com.rently.security.UserDetailsServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebSocketAuthChannelInterceptorTest {

    @Mock private JwtTokenProvider tokenProvider;
    @Mock private UserDetailsServiceImpl userDetailsService;
    @Mock private ChatRoomRepository chatRoomRepository;
    @Mock private BookingRepository bookingRepository;

    @InjectMocks
    private WebSocketAuthChannelInterceptor interceptor;

    @Test
    void connectShouldRejectMissingAuthHeader() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(msg, mock(MessageChannel.class)));
    }

    @Test
    void connectShouldAuthenticateValidAccessToken() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.addNativeHeader("Authorization", "Bearer valid-jwt");
        accessor.setLeaveMutable(true);
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        UserDetails userDetails = new User("renter@test.com", "hash", List.of(new SimpleGrantedAuthority("ROLE_RENTER")));
        when(tokenProvider.validateAccessToken("valid-jwt")).thenReturn(true);
        when(tokenProvider.extractEmail("valid-jwt")).thenReturn("renter@test.com");
        when(userDetailsService.loadUserByUsername("renter@test.com")).thenReturn(userDetails);

        Message<?> result = interceptor.preSend(msg, mock(MessageChannel.class));
        assertNotNull(result);
        assertNotNull(accessor.getUser());
        assertEquals("renter@test.com", accessor.getUser().getName());
    }

    @Test
    void subscribeShouldRejectNonParticipantOnChatTopic() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/chat/42");
        accessor.setUser(new UsernamePasswordAuthenticationToken(
                "outsider@test.com", null, List.of(new SimpleGrantedAuthority("ROLE_RENTER"))));
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        when(chatRoomRepository.isParticipant(42L, "outsider@test.com")).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(msg, mock(MessageChannel.class)));
    }

    @Test
    void sendShouldRejectDirectTopicBroadcast() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/topic/chat/42");
        accessor.setUser(new UsernamePasswordAuthenticationToken(
                "attacker@test.com", null, List.of(new SimpleGrantedAuthority("ROLE_RENTER"))));
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(msg, mock(MessageChannel.class)));
    }

    @Test
    void sendShouldAllowAuthenticatedAppDestination() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/app/chat.send");
        accessor.setUser(new UsernamePasswordAuthenticationToken(
                "renter@test.com", null, List.of(new SimpleGrantedAuthority("ROLE_RENTER"))));
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertNotNull(interceptor.preSend(msg, mock(MessageChannel.class)));
    }
}
