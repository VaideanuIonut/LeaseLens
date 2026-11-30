package com.leaselens.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ContractRecentRentRollDto(
        LocalDate dueDate,
        BigDecimal amountDue,
        BigDecimal amountPaid,
        LocalDate paymentDate,
        String status) {}
