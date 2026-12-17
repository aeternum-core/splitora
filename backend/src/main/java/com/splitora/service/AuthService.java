package com.splitora.service;

import com.splitora.dto.AuthDtos.*;
import com.splitora.entity.User;
import com.splitora.entity.Wallet;
import com.splitora.entity.enums.AccountStatus;
import com.splitora.entity.enums.NotificationType;
import com.splitora.exception.AuthenticationFailedException;
import com.splitora.exception.DuplicateResourceException;
import com.splitora.exception.InvalidFinancialOperationException;
import com.splitora.exception.ResourceNotFoundException;
import com.splitora.repository.UserRepository;
import com.splitora.repository.WalletRepository;
import com.splitora.security.CustomUserDetails;
import com.splitora.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class AuthService {

    private static final List<String> AVATAR_PALETTE = List.of(
            "#0F766E", "#1D4ED8", "#0369A1", "#4338CA", "#047857", "#B45309", "#6D28D9"
    );

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final NotificationService notificationService;

    public AuthService(
            UserRepository userRepository,
            WalletRepository walletRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            NotificationService notificationService
    ) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.notificationService = notificationService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String cleanUsername = request.username().trim().toLowerCase();
        String cleanEmail = request.email().trim().toLowerCase();
        String cleanFullName = request.fullName().trim();

        if (userRepository.existsByUsernameIgnoreCase(cleanUsername)) {
            throw new DuplicateResourceException("Username @" + cleanUsername + " is already taken.");
        }
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new DuplicateResourceException("An account with email " + cleanEmail + " already exists.");
        }

        String avatarColor = AVATAR_PALETTE.get(Math.abs(cleanUsername.hashCode()) % AVATAR_PALETTE.size());
        User user = new User(
                cleanFullName,
                cleanUsername,
                cleanEmail,
                passwordEncoder.encode(request.password()),
                avatarColor
        );
        user = userRepository.save(user);

        Wallet wallet = new Wallet(user);
        wallet = walletRepository.save(wallet);

        notificationService.createNotification(
                user,
                "Welcome to Splitora",
                "Your digital wallet is ready. Add simulated funds or create a group to start splitting expenses.",
                NotificationType.WALLET,
                wallet.getId()
        );

        String token = jwtService.generateToken(new CustomUserDetails(user));
        return new AuthResponse(token, "Bearer", toProfileResponse(user, wallet.getBalance()));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String identifier = request.identifier().trim();
        User user = userRepository.findByUsernameOrEmail(identifier)
                .orElseThrow(() -> new AuthenticationFailedException("Invalid username/email or password."));

        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new AuthenticationFailedException("Your account is currently suspended.");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new AuthenticationFailedException("Invalid username/email or password.");
        }

        BigDecimal balance = walletRepository.findByUserId(user.getId())
                .map(Wallet::getBalance)
                .orElse(BigDecimal.ZERO);

        String token = jwtService.generateToken(new CustomUserDetails(user));
        return new AuthResponse(token, "Bearer", toProfileResponse(user, balance));
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Long userId) {
        User user = getActiveUserOrThrow(userId);
        BigDecimal balance = walletRepository.findByUserId(userId)
                .map(Wallet::getBalance)
                .orElse(BigDecimal.ZERO);
        return toProfileResponse(user, balance);
    }

    @Transactional
    public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = getActiveUserOrThrow(userId);
        user.setFullName(request.fullName().trim());
        if (request.avatarColor() != null && !request.avatarColor().isBlank()) {
            user.setAvatarColor(request.avatarColor().trim());
        }
        if (request.currencyPreference() != null && !request.currencyPreference().isBlank()) {
            user.setCurrencyPreference(request.currencyPreference().trim());
        }
        userRepository.save(user);
        BigDecimal balance = walletRepository.findByUserId(userId)
                .map(Wallet::getBalance)
                .orElse(BigDecimal.ZERO);
        return toProfileResponse(user, balance);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = getActiveUserOrThrow(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new InvalidFinancialOperationException("Current password is incorrect.");
        }
        if (request.currentPassword().equals(request.newPassword())) {
            throw new InvalidFinancialOperationException("New password must be different from your current password.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public List<UserSummaryDto> searchUsers(String query, Long currentUserId) {
        String sanitized = query == null ? "" : query.trim();
        if (sanitized.length() < 2) {
            return List.of();
        }
        return userRepository.searchActiveUsers(sanitized, currentUserId).stream()
                .limit(15)
                .map(u -> new UserSummaryDto(u.getId(), u.getFullName(), u.getUsername(), u.getEmail(), u.getAvatarColor()))
                .toList();
    }

    public User getActiveUserOrThrow(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new AuthenticationFailedException("Account is inactive.");
        }
        return user;
    }

    private UserProfileResponse toProfileResponse(User user, BigDecimal balance) {
        return new UserProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getUsername(),
                user.getEmail(),
                user.getStatus(),
                user.getAvatarColor(),
                user.getCurrencyPreference(),
                balance,
                user.getCreatedAt()
        );
    }
}
