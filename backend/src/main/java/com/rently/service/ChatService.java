package com.rently.service;

import com.rently.dto.chat.ChatRoomDto;
import com.rently.dto.chat.MessageDto;
import com.rently.dto.chat.SendMessageRequest;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.exception.ResourceNotFoundException;
import com.rently.model.Booking;
import com.rently.model.ChatRoom;
import com.rently.model.Message;
import com.rently.model.User;
import com.rently.repository.ChatRoomRepository;
import com.rently.repository.MessageRepository;
import com.rently.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatRoomRepository chatRoomRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final StringRedisTemplate redisTemplate;
    private final com.rently.util.EncryptionUtil encryptionUtil;
    private final NotificationService notificationService;

    private static final String USER_PRESENCE_KEY = "chat:room:%d:user:%d";
    private static final Duration PRESENCE_TTL = Duration.ofSeconds(30);

    public ChatRoom createRoomForBooking(Booking booking) {
        ChatRoom room = ChatRoom.builder()
                .booking(booking)
                .owner(booking.getOwner())
                .renter(booking.getRenter())
                .active(true)
                .build();
        return chatRoomRepository.save(room);
    }

    @Transactional
    public MessageDto sendMessage(SendMessageRequest req, String senderEmail) {
        if (req.getRoomId() == null) {
            throw new BusinessException("Chat room ID is required");
        }

        User sender = userRepository.findByEmail(senderEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        ChatRoom room = chatRoomRepository.findById(req.getRoomId())
                .orElseThrow(() -> new ResourceNotFoundException("ChatRoom", req.getRoomId()));

        if (!isParticipant(room, sender.getId())) {
            throw new BusinessException("Not a participant in this chat room");
        }

        if (!room.isActive()) {
            throw new BusinessException("Chat room is inactive");
        }

        Message message = Message.builder()
                .room(room)
                .sender(sender)
                .content(encryptionUtil.encrypt(req.getContent()))
                .build();

        Message saved = messageRepository.save(message);
        MessageDto dto = toDto(saved);

        // Push to WebSocket topic for real-time delivery
        messagingTemplate.convertAndSend("/topic/chat/" + room.getId(), dto);

        // Push notification if receiver is offline (fall back cleanly if Redis is unavailable)
        User receiver = room.getOwner().getId().equals(sender.getId()) ? room.getRenter() : room.getOwner();
        String presenceKey = String.format(USER_PRESENCE_KEY, room.getId(), receiver.getId());
        Boolean isOnline = Boolean.FALSE;
        try {
            isOnline = redisTemplate.hasKey(presenceKey);
        } catch (Exception ex) {
            log.warn("Redis unavailable while checking presence for room {}: {}", room.getId(), ex.getMessage());
        }
        if (!Boolean.TRUE.equals(isOnline)) {
            log.debug("Receiver {} is offline, push notification would be sent", receiver.getId());
            notificationService.notifyNewChatMessage(receiver, sender.getName());
        }

        return dto;
    }

    @Transactional
    public Page<MessageDto> getRoomMessages(Long roomId, String userEmail, Pageable pageable) {
        User user = userRepository.findByEmail(userEmail).orElseThrow(() -> new BusinessException("User not found"));
        ChatRoom room = chatRoomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("ChatRoom", roomId));

        if (!isParticipant(room, user.getId())) {
            throw new BusinessException("Access denied");
        }

        messageRepository.markAllAsRead(roomId, user.getId());
        return messageRepository.findByRoomIdAndDeletedFalseOrderBySentAtDesc(roomId, pageable).map(this::toDto);
    }

    @Transactional(readOnly = true)
    public List<ChatRoomDto> getUserRooms(String email) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new BusinessException("User not found"));
        return chatRoomRepository.findByOwnerIdOrRenterIdOrderByCreatedAtDesc(user.getId(), user.getId())
                .stream()
                .map(ChatRoomDto::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public void updatePresence(Long roomId, String email) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> new BusinessException("User not found"));
        ChatRoom room = chatRoomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("ChatRoom", roomId));
        if (!isParticipant(room, user.getId())) {
            throw new ForbiddenException("Not a participant in this chat room");
        }
        String key = String.format(USER_PRESENCE_KEY, roomId, user.getId());
        try {
            redisTemplate.opsForValue().set(key, "1", PRESENCE_TTL);
        } catch (Exception ex) {
            log.warn("Redis unavailable while updating presence for room {}: {}", roomId, ex.getMessage());
        }
    }

    private boolean isParticipant(ChatRoom room, Long userId) {
        return room.getOwner().getId().equals(userId) || room.getRenter().getId().equals(userId);
    }

    private MessageDto toDto(Message m) {
        return MessageDto.builder()
                .id(m.getId())
                .roomId(m.getRoom().getId())
                .senderId(m.getSender().getId())
                .senderName(m.getSender().getName())
                .content(encryptionUtil.decrypt(m.getContent()))
                .read(m.isRead())
                .sentAt(m.getSentAt())
                .build();
    }
}
