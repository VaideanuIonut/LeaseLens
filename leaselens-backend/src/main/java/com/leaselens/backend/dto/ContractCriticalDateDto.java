package com.leaselens.backend.dto;

import java.time.LocalDate;

public record ContractCriticalDateDto(String type, LocalDate date, String status) {}
