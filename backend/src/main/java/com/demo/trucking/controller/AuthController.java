package com.demo.trucking.controller;

import com.demo.trucking.dto.AuthUserDto;
import com.demo.trucking.dto.CsrfTokenDto;
import com.demo.trucking.security.AppUserPrincipal;
import com.demo.trucking.service.AccountService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AccountService accounts;

    public AuthController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/csrf")
    public CsrfTokenDto csrf(CsrfToken csrfToken) {
        return new CsrfTokenDto(csrfToken.getToken());
    }

    @GetMapping("/me")
    public AuthUserDto currentUser(@AuthenticationPrincipal AppUserPrincipal principal) {
        return accounts.toAuthDto(principal);
    }
}
