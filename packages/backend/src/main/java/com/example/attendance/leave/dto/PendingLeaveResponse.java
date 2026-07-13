package com.example.attendance.leave.dto;

import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record PendingLeaveResponse(
    UUID id,
    UUID requesterId,
    String requesterName,
    LocalDate startDate,
    LocalDate endDate,
    LeaveType leaveType,
    String reason,
    BigDecimal leaveDays,
    Long version,
    Instant createdAt
) {
    public static PendingLeaveResponse from(LeaveRequest request) {
        return new PendingLeaveResponse(
            request.getId(),
            request.getRequester().getId(),
            request.getRequester().getName(),
            request.getStartDate(),
            request.getEndDate(),
            request.getLeaveType(),
            request.getReason(),
            request.getLeaveDays(),
            request.getVersion(),
            request.getCreatedAt()
        );
    }
}
