package com.example.memoryassistant.controller;

import com.example.memoryassistant.security.CurrentUser;
import com.example.memoryassistant.service.PetClaimService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pets")
public class PetClaimController {
    private final PetClaimService claims;

    public PetClaimController(PetClaimService claims) {
        this.claims = claims;
    }

    @GetMapping("/claim")
    public PetClaimService.ClaimStatus status() {
        return claims.status(CurrentUser.id());
    }

    @PostMapping("/claim")
    public PetClaimService.ClaimStatus claim() {
        return claims.claim(CurrentUser.id());
    }

    @PostMapping("/download-ticket")
    public PetClaimService.DownloadTicket ticket() {
        return claims.ticket(CurrentUser.id());
    }

    @GetMapping("/download")
    public ResponseEntity<Resource> download(@RequestParam String ticket, jakarta.servlet.http.HttpServletRequest request) throws IOException {
        var details = claims.downloadDetails(ticket);
        Path archive = details.archive();
        request.setAttribute(com.example.memoryassistant.security.DownloadMetricsFilter.OBSERVATION, details);
        return ResponseEntity.ok()
            .contentType(archive.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".zip")
                ? MediaType.parseMediaType("application/zip") : MediaType.APPLICATION_OCTET_STREAM)
            .contentLength(Files.size(archive))
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(archive.getFileName().toString()).build().toString())
            .header("X-Content-Type-Options", "nosniff")
            .body(new FileSystemResource(archive));
    }
}
