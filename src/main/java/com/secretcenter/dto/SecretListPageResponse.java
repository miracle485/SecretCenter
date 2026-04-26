package com.secretcenter.dto;

import java.util.List;

public record SecretListPageResponse(
        List<SecretListItemResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
