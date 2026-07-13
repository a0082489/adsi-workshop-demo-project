package com.example.attendance.leave.service;

import com.example.attendance.leave.dto.LeaveBalanceResponse;
import com.example.attendance.leave.entity.LeaveBalance;
import com.example.attendance.leave.repository.LeaveBalanceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class LeaveBalanceServiceImpl implements LeaveBalanceService {

    private final LeaveBalanceRepository leaveBalanceRepository;

    public LeaveBalanceServiceImpl(LeaveBalanceRepository leaveBalanceRepository) {
        this.leaveBalanceRepository = leaveBalanceRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveBalanceResponse getBalance(UUID employeeId) {
        var balances = getValidBalances(employeeId);

        var totalRemaining = balances.stream()
                .map(LeaveBalance::getRemainingDays)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        var yearBalances = balances.stream()
                .map(b -> new LeaveBalanceResponse.YearBalance(
                        b.getFiscalYear(),
                        b.getGrantedDays(),
                        b.getUsedDays(),
                        b.getRemainingDays(),
                        b.getGrantDate(),
                        b.getExpiryDate()
                ))
                .toList();

        return new LeaveBalanceResponse(totalRemaining, yearBalances);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getTotalRemaining(UUID employeeId) {
        return getValidBalances(employeeId).stream()
                .map(LeaveBalance::getRemainingDays)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public void consumeDays(UUID employeeId, BigDecimal days) {
        var balances = getValidBalances(employeeId);
        var remaining = days;

        for (var balance : balances) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;

            var available = balance.getRemainingDays();
            var toConsume = remaining.min(available);
            balance.setUsedDays(balance.getUsedDays().add(toConsume));
            remaining = remaining.subtract(toConsume);
        }
    }

    @Override
    public void restoreDays(UUID employeeId, BigDecimal days) {
        var balances = new ArrayList<>(getValidBalances(employeeId));
        Collections.reverse(balances);
        var remaining = days;

        for (var balance : balances) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;

            var used = balance.getUsedDays();
            var toRestore = remaining.min(used);
            balance.setUsedDays(used.subtract(toRestore));
            remaining = remaining.subtract(toRestore);
        }
    }

    private List<LeaveBalance> getValidBalances(UUID employeeId) {
        return leaveBalanceRepository
                .findByEmployeeIdAndExpiryDateAfterOrderByGrantDateAsc(employeeId, LocalDate.now());
    }
}
