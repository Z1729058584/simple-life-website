package com.example.memoryassistant.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChatRequest {

    @NotBlank
    @Size(max = 2000)
    private String message;

    // Opt in per message: a live search uses an additional paid provider call.
    private boolean webSearch;
}
