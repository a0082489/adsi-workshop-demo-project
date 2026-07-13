package com.example.attendance.leave.repository;

import com.example.attendance.leave.entity.LeaveBalance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, UUID> {

    List<LeaveBalance> findByEmployeeIdAndExpiryDateAfterOrderByGrantDateAsc(
            UUID employeeId, LocalDate date);

    List<LeaveBalance> findByEmployeeIdOrderByFiscalYearDesc(UUID employeeId);
}
