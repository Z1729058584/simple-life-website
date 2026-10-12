package com.example.memoryassistant.controller;

import com.example.memoryassistant.model.PetHomeDocument;
import com.example.memoryassistant.security.CurrentUser;
import com.example.memoryassistant.service.PetHomeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

@RestController
public class PetHomeController {
    private final PetHomeService homes;
    public PetHomeController(PetHomeService homes) { this.homes = homes; }
    public record Update(Long version, @Valid @NotNull PetHomeDocument home) {}
    @GetMapping("/api/pet-home")
    public PetHomeService.View get() { return homes.read(CurrentUser.id()); }
    @PutMapping("/api/pet-home")
    public PetHomeService.View put(@Valid @RequestBody Update request) {
        return homes.save(CurrentUser.id(), request.version(), request.home());
    }
    @GetMapping("/api/pet-home/export")
    public PetHomeService.View export() { return homes.read(CurrentUser.id()); }
    @GetMapping("/api/public/pet-homes/{id}")
    public PetHomeService.View shared(@PathVariable String id) { return homes.shared(id); }
}
