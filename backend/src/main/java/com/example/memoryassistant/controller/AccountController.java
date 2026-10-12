package com.example.memoryassistant.controller;

import com.example.memoryassistant.model.AccountExport;
import com.example.memoryassistant.security.CurrentUser;
import com.example.memoryassistant.service.AccountService;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/export")
    public AccountExport export() {
        return accountService.export(CurrentUser.id());
    }

    @DeleteMapping("/data")
    public Map<String, Boolean> clearData() {
        accountService.clearData(CurrentUser.id());
        return Map.of("deleted", true);
    }

    @DeleteMapping
    public Map<String, Boolean> deleteAccount() {
        accountService.deleteAccount(CurrentUser.id());
        return Map.of("deleted", true);
    }
}
