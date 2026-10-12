package com.example.memoryassistant.model;

import java.time.LocalDateTime;
import java.util.List;

public record AccountExport(
    LocalDateTime exportedAt,
    UserOut user,
    List<MemoryOut> memories,
    List<ConversationOut> conversations
) {}
