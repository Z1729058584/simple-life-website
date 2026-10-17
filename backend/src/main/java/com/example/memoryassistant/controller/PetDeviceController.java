package com.example.memoryassistant.controller;

import com.example.memoryassistant.security.CurrentUser;
import com.example.memoryassistant.service.PetDeviceService;
import java.util.List;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pets")
public class PetDeviceController {
    private final PetDeviceService devices;
    public PetDeviceController(PetDeviceService devices) { this.devices = devices; }

    public record PairingRequest(List<String> scopes) {}

    @PostMapping("/device-pairing")
    public ResponseEntity<PetDeviceService.Pairing> pair(@RequestBody(required = false) PairingRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(request == null || request.scopes() == null
                ? devices.createPairing(CurrentUser.id())
                : devices.createPairing(CurrentUser.id(), request.scopes()));
    }

    @GetMapping("/devices")
    public List<PetDeviceService.Device> list() { return devices.list(CurrentUser.id()); }

    @DeleteMapping("/devices/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable String id) { devices.revoke(CurrentUser.id(), id); }
}
