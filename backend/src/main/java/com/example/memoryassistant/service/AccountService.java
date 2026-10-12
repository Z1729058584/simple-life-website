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

    public AccountService(
        UserRepository userRepository,
        MemoryRepository memoryRepository,
        ConversationTurnRepository conversationRepository,
        com.example.memoryassistant.repository.PetHomeRepository petHomeRepository
    ) {
        this.userRepository = userRepository;
        this.memoryRepository = memoryRepository;
        this.conversationRepository = conversationRepository;
        this.petHomeRepository = petHomeRepository;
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
        petHomeRepository.findById(userId).ifPresent(petHomeRepository::delete);
        conversationRepository.deleteByUserId(userId);
        memoryRepository.deleteByUserId(userId);
    }

    @Transactional
    public void deleteAccount(String userId) {
        clearData(userId);
        userRepository.deleteById(userId);
    }
}
