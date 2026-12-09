package com.rently.controller;

import com.rently.dto.chat.ChatRoomDto;
import com.rently.dto.chat.MessageDto;
import com.rently.dto.chat.SendMessageRequest;
import com.rently.exception.UnauthorizedException;
import com.rently.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/v1/chat")
@RequiredArgsConstructor
@Tag(name = "Chat", description = "In-app masked messaging between owner and renter")
public class ChatController {

    private final ChatService chatService;

    // ── REST Endpoints ──────────────────────────────────────────────────────────

    @GetMapping("/rooms")
    @Operation(summary = "Get all chat rooms for authenticated user")
    public ResponseEntity<List<ChatRoomDto>> getRooms(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(chatService.getUserRooms(userDetails.getUsername()));
    }

    @GetMapping("/rooms/{roomId}/messages")
    @Operation(summary = "Get paginated message history for a room")
    public ResponseEntity<Page<MessageDto>> getMessages(
            @PathVariable Long roomId,
            @AuthenticationPrincipal UserDetails userDetails,
            @PageableDefault(size = 30) Pageable pageable) {
        return ResponseEntity.ok(chatService.getRoomMessages(roomId, userDetails.getUsername(), pageable));
    }

    @PostMapping("/rooms/{roomId}/messages")
    @Operation(summary = "Send a message via REST (fallback)")
    public ResponseEntity<MessageDto> sendMessage(
            @PathVariable Long roomId,
            @Valid @RequestBody SendMessageRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        req.setRoomId(roomId);
        return ResponseEntity.ok(chatService.sendMessage(req, userDetails.getUsername()));
    }

    // ── WebSocket Endpoints (STOMP) ──────────────────────────────────────────────
    // Client sends to: /app/chat.send
    // Messages broadcast to: /topic/chat/{roomId}

    @MessageMapping("/chat.send")
    public void handleWebSocketMessage(@Valid @Payload SendMessageRequest req, Principal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthenticated WebSocket message");
        }
        chatService.sendMessage(req, principal.getName());
    }

    @MessageMapping("/chat.presence")
    public void handlePresence(@Payload String roomIdStr, Principal principal) {
        if (principal == null) {
            return;
        }
        try {
            Long roomId = Long.parseLong(roomIdStr);
            chatService.updatePresence(roomId, principal.getName());
        } catch (Exception ignored) {}
    }
}
