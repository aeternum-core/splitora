package com.splitora.dto;

import com.splitora.entity.enums.AccountStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "Full name is required.")
            @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters.")
            String fullName,

            @NotBlank(message = "Username is required.")
            @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters.")
            @Pattern(regexp = "^[a-zA-Z0-9_.-]+$", message = "Username may only contain letters, digits, underscores, dots, or hyphens.")
            String username,

            @NotBlank(message = "Email is required.")
            @Email(message = "Please enter a valid email address.")
            @Size(max = 160, message = "Email must be at most 160 characters.")
            String email,

            @NotBlank(message = "Password is required.")
            @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters.")
            String password
    ) {
    }

    public record LoginRequest(
            @NotBlank(message = "Username or email is required.")
            String identifier,

            @NotBlank(message = "Password is required.")
            String password
    ) {
    }

    public record UpdateProfileRequest(
            @NotBlank(message = "Full name is required.")
            @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters.")
            String fullName,

            @Size(max = 20, message = "Avatar color must be at most 20 characters.")
            String avatarColor,

            @Pattern(regexp = "^INR$", message = "Only INR currency is supported in this version.")
            String currencyPreference
    ) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required.")
            String currentPassword,

            @NotBlank(message = "New password is required.")
            @Size(min = 8, max = 100, message = "New password must be between 8 and 100 characters.")
            String newPassword
    ) {
    }

    public record UserProfileResponse(
            Long id,
            String fullName,
            String username,
            String email,
            AccountStatus status,
            String avatarColor,
            String currencyPreference,
            BigDecimal walletBalance,
            Instant createdAt
    ) {
    }

    public record UserSummaryDto(
            Long id,
            String fullName,
            String username,
            String email,
            String avatarColor
    ) {
    }

    public record AuthResponse(
            String token,
            String tokenType,
            UserProfileResponse user
    ) {
    }
}
