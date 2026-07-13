package com.example.attendance.leave.service;

import com.example.attendance.leave.dto.LeaveBalanceResponse;

import java.math.BigDecimal;
import java.util.UUID;

public interface LeaveBalanceService {

    LeaveBalanceResponse getBalance(UUID employeeId);

    BigDecimal getTotalRemaining(UUID employeeId);

    void consumeDays(UUID employeeId, BigDecimal days);

    void restoreDays(UUID employeeId, BigDecimal days);
}
