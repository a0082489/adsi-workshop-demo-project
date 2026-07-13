package com.example.attendance.leave.dto;

import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record LeaveResponse(
    UUID id,
    UUID requesterId,
    String requesterName,
    UUID approverId,
    String approverName,
    LocalDate startDate,
    LocalDate endDate,
    LeaveType leaveType,
    String reason,
    LeaveStatus status,
    BigDecimal leaveDays,
    String rejectReason,
    Long version,
    Instant createdAt
) {
    public static LeaveResponse from(LeaveRequest request) {
        return new LeaveResponse(
            request.getId(),
            request.getRequester().getId(),
            request.getRequester().getName(),
            request.getApprover() != null ? request.getApprover().getId() : null,
            request.getApprover() != null ? request.getApprover().getName() : null,
            request.getStartDate(),
            request.getEndDate(),
            request.getLeaveType(),
            request.getReason(),
            request.getStatus(),
            request.getLeaveDays(),
            request.getRejectReason(),
            request.getVersion(),
            request.getCreatedAt()
        );
    }
}
