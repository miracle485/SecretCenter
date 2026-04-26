package com.secretcenter.api.controller;

import com.secretcenter.dto.ResolveCredentialRequest;
import com.secretcenter.dto.ResolveCredentialResponse;
import com.secretcenter.service.SecretService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/credentials")
public class CredentialController {

    private final SecretService secretService;

    public CredentialController(SecretService secretService) {
        this.secretService = secretService;
    }

    @PostMapping("/resolve")
    public ResolveCredentialResponse resolveCredentials(@Valid @RequestBody ResolveCredentialRequest request) {
        return secretService.resolveCredentials(request);
    }
}
