package com.leaselens.backend.dto;

import java.util.List;

public record ContractsPageResponseDto(
        ContractSummaryDto summary,
        List<ContractListItemDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {}
