package com.rently.service;

import com.rently.dto.chat.MessageDto;
import com.rently.dto.chat.SendMessageRequest;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.model.ChatRoom;
import com.rently.model.Message;
import com.rently.model.User;
import com.rently.repository.ChatRoomRepository;
import com.rently.repository.MessageRepository;
import com.rently.repository.UserRepository;
import com.rently.util.EncryptionUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock private ChatRoomRepository chatRoomRepository;
    @Mock private MessageRepository messageRepository;
    @Mock private UserRepository userRepository;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private EncryptionUtil encryptionUtil;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private ChatService chatService;

    @Test
    void sendMessageShouldSucceedWhenRedisIsUnavailable() {
        User owner = User.builder().id(1L).name("Owner").email("owner@test.com").build();
        User renter = User.builder().id(2L).name("Renter").email("renter@test.com").build();
        ChatRoom room = ChatRoom.builder().id(7L).owner(owner).renter(renter).build();

        SendMessageRequest req = new SendMessageRequest();
        req.setRoomId(7L);
        req.setContent("Hello!");

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(chatRoomRepository.findById(7L)).thenReturn(Optional.of(room));
        when(encryptionUtil.encrypt("Hello!")).thenReturn("encrypted");
        when(encryptionUtil.decrypt("encrypted")).thenReturn("Hello!");
        when(messageRepository.save(any(Message.class))).thenAnswer(inv -> {
            Message m = inv.getArgument(0);
            m.setId(101L);
            return m;
        });
        when(redisTemplate.hasKey("chat:room:7:user:1")).thenThrow(new RedisConnectionFailureException("Redis down"));

        MessageDto result = chatService.sendMessage(req, "renter@test.com");

        assertEquals(101L, result.getId());
        assertEquals("Hello!", result.getContent());
        verify(messagingTemplate).convertAndSend(eq("/topic/chat/7"), any(MessageDto.class));
        verify(notificationService).notifyNewChatMessage(owner, "Renter");
    }

    @Test
    void updatePresenceShouldRejectNonParticipant() {
        User owner = User.builder().id(1L).email("owner@test.com").build();
        User renter = User.builder().id(2L).email("renter@test.com").build();
        User outsider = User.builder().id(9L).email("outsider@test.com").build();
        ChatRoom room = ChatRoom.builder().id(7L).owner(owner).renter(renter).build();

        when(userRepository.findByEmail("outsider@test.com")).thenReturn(Optional.of(outsider));
        when(chatRoomRepository.findById(7L)).thenReturn(Optional.of(room));

        assertThrows(ForbiddenException.class, () -> chatService.updatePresence(7L, "outsider@test.com"));
        verifyNoInteractions(redisTemplate);
    }

    @Test
    @SuppressWarnings("unchecked")
    void updatePresenceShouldSetPerUserTtlKeyForParticipant() {
        User owner = User.builder().id(1L).email("owner@test.com").build();
        User renter = User.builder().id(2L).email("renter@test.com").build();
        ChatRoom room = ChatRoom.builder().id(7L).owner(owner).renter(renter).build();
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(chatRoomRepository.findById(7L)).thenReturn(Optional.of(room));
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        chatService.updatePresence(7L, "renter@test.com");

        verify(valueOps).set("chat:room:7:user:2", "1", Duration.ofSeconds(30));
    }

    @Test
    void sendMessageRejectsMissingRoomIdAndInactiveRoom() {
        SendMessageRequest missingRoom = new SendMessageRequest();
        missingRoom.setContent("Hello");
        assertThrows(BusinessException.class, () -> chatService.sendMessage(missingRoom, "renter@test.com"));

        User owner = User.builder().id(1L).email("owner@test.com").build();
        User renter = User.builder().id(2L).email("renter@test.com").build();
        ChatRoom inactive = ChatRoom.builder().id(8L).owner(owner).renter(renter).active(false).build();

        SendMessageRequest inactiveReq = new SendMessageRequest();
        inactiveReq.setRoomId(8L);
        inactiveReq.setContent("Hi");

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(chatRoomRepository.findById(8L)).thenReturn(Optional.of(inactive));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> chatService.sendMessage(inactiveReq, "renter@test.com"));
        assertEquals("Chat room is inactive", ex.getMessage());
        verify(messageRepository, never()).save(any());
    }

    @Test
    void getRoomMessagesQueriesNewestFirst() {
        User owner = User.builder().id(1L).name("Owner").email("owner@test.com").build();
        User renter = User.builder().id(2L).name("Renter").email("renter@test.com").build();
        ChatRoom room = ChatRoom.builder().id(7L).owner(owner).renter(renter).build();
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 30);

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(chatRoomRepository.findById(7L)).thenReturn(Optional.of(room));
        when(messageRepository.findByRoomIdAndDeletedFalseOrderBySentAtDesc(7L, pageable))
                .thenReturn(org.springframework.data.domain.Page.empty(pageable));

        chatService.getRoomMessages(7L, "renter@test.com", pageable);

        verify(messageRepository).markAllAsRead(7L, 2L);
        verify(messageRepository).findByRoomIdAndDeletedFalseOrderBySentAtDesc(7L, pageable);
    }
}
