package com.rently.dto.auth;

import com.rently.model.User;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class UserProfileDto {
    private Long id;
    private String name;
    private String email;
    private String phone;
    private String role;
    private String profilePicUrl;
    private boolean aadhaarVerified;
    private boolean dlVerified;
    private BigDecimal walletBalance;
    private BigDecimal avgRating;
    private int totalReviews;
    private String emergencyContactName;
    private String emergencyContactPhone;

    public static UserProfileDto fromEntity(User user) {
        return UserProfileDto.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .role(user.getRole().name())
                .profilePicUrl(user.getProfilePicUrl())
                .aadhaarVerified(user.isAadhaarVerified())
                .dlVerified(user.isDlVerified())
                .walletBalance(user.getWalletBalance())
                .avgRating(user.getAvgRating())
                .totalReviews(user.getTotalReviews())
                .emergencyContactName(user.getEmergencyContactName())
                .emergencyContactPhone(user.getEmergencyContactPhone())
                .build();
    }
}
