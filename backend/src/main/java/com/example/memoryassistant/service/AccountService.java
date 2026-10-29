package com.example.memoryassistant.service;

import com.example.memoryassistant.model.AccountExport;
import com.example.memoryassistant.model.ConversationOut;
import com.example.memoryassistant.model.MemoryOut;
import com.example.memoryassistant.model.UserOut;
import com.example.memoryassistant.repository.ConversationTurnRepository;
import com.example.memoryassistant.repository.MemoryRepository;
import com.example.memoryassistant.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Comparator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final UserRepository userRepository;
    private final MemoryRepository memoryRepository;
    private final ConversationTurnRepository conversationRepository;
    private final com.example.memoryassistant.repository.PetHomeRepository petHomeRepository;
    private final com.example.memoryassistant.repository.PetDeviceRepository petDeviceRepository;
    private final com.example.memoryassistant.repository.PetClaimRepository petClaimRepository;
    private final com.example.memoryassistant.repository.GameSaveRepository gameSaveRepository;
    private final com.example.memoryassistant.repository.CommerceOrderRepository commerceOrderRepository;
    private final com.example.memoryassistant.repository.SkinEntitlementRepository skinEntitlementRepository;
    private final com.example.memoryassistant.repository.AiCreditWalletRepository aiCreditWalletRepository;
    private final com.example.memoryassistant.repository.AiUsageRepository aiUsageRepository;
    private final com.example.memoryassistant.repository.MemoryReviewRepository reviews;
    private final com.example.memoryassistant.repository.MemoryReviewAuditRepository reviewAudit;

    public AccountService(
        UserRepository userRepository,
        MemoryRepository memoryRepository,
        ConversationTurnRepository conversationRepository,
        com.example.memoryassistant.repository.PetHomeRepository petHomeRepository,
        com.example.memoryassistant.repository.PetDeviceRepository petDeviceRepository,
        com.example.memoryassistant.repository.PetClaimRepository petClaimRepository,
        com.example.memoryassistant.repository.GameSaveRepository gameSaveRepository,
        com.example.memoryassistant.repository.CommerceOrderRepository commerceOrderRepository,
        com.example.memoryassistant.repository.SkinEntitlementRepository skinEntitlementRepository,
        com.example.memoryassistant.repository.AiCreditWalletRepository aiCreditWalletRepository,
        com.example.memoryassistant.repository.AiUsageRepository aiUsageRepository,
        com.example.memoryassistant.repository.MemoryReviewRepository reviews,
        com.example.memoryassistant.repository.MemoryReviewAuditRepository reviewAudit
    ) {
        this.userRepository = userRepository;
        this.memoryRepository = memoryRepository;
        this.conversationRepository = conversationRepository;
        this.petHomeRepository = petHomeRepository;
        this.petDeviceRepository = petDeviceRepository;
        this.petClaimRepository = petClaimRepository;
        this.gameSaveRepository = gameSaveRepository;
        this.commerceOrderRepository = commerceOrderRepository;
        this.skinEntitlementRepository = skinEntitlementRepository;
        this.aiCreditWalletRepository = aiCreditWalletRepository;
        this.aiUsageRepository = aiUsageRepository;
        this.reviews = reviews;
        this.reviewAudit = reviewAudit;
    }

    public AccountExport export(String userId) {
        var user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("账号不存在"));
        var memories = memoryRepository.findByUserId(userId).stream()
            .map(MemoryOut::fromEntity)
            .toList();
        var conversations = conversationRepository.findByUserId(userId).stream()
            .sorted(Comparator.comparing(item -> item.getCreatedAt()))
            .map(ConversationOut::fromEntity)
            .toList();
        return new AccountExport(LocalDateTime.now(), UserOut.fromEntity(user), memories, conversations);
    }

    @Transactional
    public void clearData(String userId) {
        reviewAudit.deleteByUserId(userId);
        reviews.deleteByUserId(userId);
        petDeviceRepository.deleteByUserId(userId);
        gameSaveRepository.deleteById(userId);
        petHomeRepository.findById(userId).ifPresent(petHomeRepository::delete);
        conversationRepository.deleteByUserId(userId);
        memoryRepository.deleteByUserId(userId);
    }

    @Transactional
    public void deleteAccount(String userId) {
        var user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("账号不存在"));
        var orders = commerceOrderRepository.findByUserId(userId);
        for (var order : orders) {
            if (order.getBuyerEmail() == null) order.setBuyerEmail(user.getEmail());
        }
        commerceOrderRepository.saveAll(orders);
        clearData(userId);
        aiUsageRepository.deleteByUserId(userId);
        aiCreditWalletRepository.deleteById(userId);
        skinEntitlementRepository.deleteById(userId);
        petClaimRepository.deleteById(userId);
        userRepository.deleteById(userId);
    }
}
