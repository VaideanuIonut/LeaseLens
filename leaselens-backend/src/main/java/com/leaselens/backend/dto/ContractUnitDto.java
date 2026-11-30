package com.leaselens.backend.dto;

import java.math.BigDecimal;

public record ContractUnitDto(
        Integer id,
        String number,
        Integer floor,
        BigDecimal area) {}
