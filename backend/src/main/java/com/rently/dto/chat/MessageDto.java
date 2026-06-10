package com.rently.dto.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class MessageDto {
    private Long id;
    private Long roomId;
    private Long senderId;
    private String senderName;
    private String content;
    private boolean read;
    private LocalDateTime sentAt;
}
