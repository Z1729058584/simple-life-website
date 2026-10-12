package com.example.memoryassistant.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record PetHomeDocument(
    @NotBlank @Size(max = 40) String name,
    @NotNull @Size(max = 120) String personality,
    @NotNull @Size(max = 200) String likes,
    boolean published,
    @NotNull @Size(max = 100) List<@Valid Entry> entries
) {
    public record Entry(
        @NotBlank @Size(max = 64) String id,
        @NotBlank @Size(max = 80) String title,
        @NotNull @Size(max = 2000) String text,
        @NotNull @Pattern(regexp = "|window|rain|rooftop") String photo,
        boolean shared
    ) {}
    public static PetHomeDocument empty() {
        return new PetHomeDocument("小强", "温柔、好奇", "晒太阳，看窗外", false, List.of());
    }
}
