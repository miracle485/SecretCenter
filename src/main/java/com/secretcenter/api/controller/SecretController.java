package com.secretcenter.api.controller;

import com.secretcenter.dto.CreateSecretRequest;
import com.secretcenter.dto.CreateSecretResponse;
import com.secretcenter.dto.SecretListPageResponse;
import com.secretcenter.dto.SecretMetadataResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import com.secretcenter.service.SecretService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/secrets")
public class SecretController {

    private final SecretService secretService;

    public SecretController(SecretService secretService) {
        this.secretService = secretService;
    }

    @PostMapping
    public ResponseEntity<CreateSecretResponse> createSecret(@Valid @RequestBody CreateSecretRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(secretService.createSecret(request));
    }

    @GetMapping
    public SecretListPageResponse listSecrets(@RequestParam(defaultValue = "0") @Min(0) int page,
                                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return secretService.listSecrets(page, size);
    }

    @GetMapping("/{name}")
    public SecretMetadataResponse getSecretMetadata(@PathVariable String name) {
        return secretService.getSecretMetadata(name);
    }
}
