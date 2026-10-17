package com.example.memoryassistant.controller;

import com.example.memoryassistant.security.CurrentUser;
import com.example.memoryassistant.service.GameSaveService;
import com.example.memoryassistant.service.PetDeviceService;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GameSaveController {
    private final GameSaveService saves;
    private final PetDeviceService devices;

    public GameSaveController(GameSaveService saves, PetDeviceService devices) {
        this.saves = saves;
        this.devices = devices;
    }

    public record Update(Long version, @NotNull JsonNode save) {}

    @GetMapping("/api/game-save")
    public GameSaveService.Progress progress() { return saves.progress(CurrentUser.id()); }

    @GetMapping("/api/game-save/export")
    public ResponseEntity<GameSaveService.View> export() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(saves.read(CurrentUser.id()));
    }

    @GetMapping("/api/desktop/game-save")
    public ResponseEntity<GameSaveService.View> read(
        @RequestHeader(value = "X-Pet-Device-Token", required = false) String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(saves.read(devices.requireOwner(token, PetDeviceService.GAME_SAVE_SCOPE)));
    }

    @PutMapping("/api/desktop/game-save")
    public ResponseEntity<GameSaveService.View> save(
        @RequestHeader(value = "X-Pet-Device-Token", required = false) String token,
        @Valid @RequestBody Update request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(saves.save(devices.requireOwner(token, PetDeviceService.GAME_SAVE_SCOPE),
                request.version(), request.save()));
    }
}
