package com.rently.dto.chat;

import com.rently.dto.booking.BookingResponse;
import com.rently.model.ChatRoom;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ChatRoomDto {
    private Long id;
    private BookingSummary booking;
    private BookingResponse.UserSummary owner;
    private BookingResponse.UserSummary renter;
    private boolean active;
    private LocalDateTime createdAt;

    @Data
    @Builder
    public static class BookingSummary {
        private Long id;
        private String bookingCode;
    }

    public static ChatRoomDto fromEntity(ChatRoom room) {
        return ChatRoomDto.builder()
                .id(room.getId())
                .booking(BookingSummary.builder()
                        .id(room.getBooking().getId())
                        .bookingCode(room.getBooking().getBookingCode())
                        .build())
                .owner(BookingResponse.UserSummary.builder()
                        .id(room.getOwner().getId())
                        .name(room.getOwner().getName())
                        .profilePicUrl(room.getOwner().getProfilePicUrl())
                        .avgRating(room.getOwner().getAvgRating() != null ? room.getOwner().getAvgRating().doubleValue() : 0.0)
                        .build())
                .renter(BookingResponse.UserSummary.builder()
                        .id(room.getRenter().getId())
                        .name(room.getRenter().getName())
                        .profilePicUrl(room.getRenter().getProfilePicUrl())
                        .avgRating(room.getRenter().getAvgRating() != null ? room.getRenter().getAvgRating().doubleValue() : 0.0)
                        .build())
                .active(room.isActive())
                .createdAt(room.getCreatedAt())
                .build();
    }
}
