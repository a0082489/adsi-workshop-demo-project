package com.example.attendance.leave.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record LeaveBalanceResponse(
    BigDecimal totalRemaining,
    List<YearBalance> balances
) {
    public record YearBalance(
        int fiscalYear,
        BigDecimal grantedDays,
        BigDecimal usedDays,
        BigDecimal remainingDays,
        LocalDate grantDate,
        LocalDate expiryDate
    ) {}
}
