package com.example.attendance.leave.service;

import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.repository.EmployeeRepository;
import com.example.attendance.leave.dto.LeaveCreateRequest;
import com.example.attendance.leave.dto.LeaveResponse;
import com.example.attendance.leave.dto.PendingLeaveResponse;
import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveType;
import com.example.attendance.leave.repository.LeaveRequestRepository;
import com.github.f4b6a3.uuid.UuidCreator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class LeaveServiceImpl implements LeaveService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceService leaveBalanceService;
    private final EmployeeRepository employeeRepository;

    public LeaveServiceImpl(
            LeaveRequestRepository leaveRequestRepository,
            LeaveBalanceService leaveBalanceService,
            EmployeeRepository employeeRepository) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveBalanceService = leaveBalanceService;
        this.employeeRepository = employeeRepository;
    }

    @Override
    public LeaveResponse create(UUID requesterId, LeaveCreateRequest request) {
        var requester = findEmployee(requesterId);

        validateCreateRequest(request);

        var leaveDays = calculateLeaveDays(request.startDate(), request.endDate(), request.leaveType());

        var leaveRequest = LeaveRequest.builder()
                .id(UuidCreator.getTimeOrderedEpoch())
                .requester(requester)
                .startDate(request.startDate())
                .endDate(request.endDate())
                .leaveType(request.leaveType())
                .reason(request.reason())
                .status(LeaveStatus.PENDING)
                .leaveDays(leaveDays)
                .build();

        return LeaveResponse.from(leaveRequestRepository.save(leaveRequest));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveResponse> findByRequester(UUID requesterId, LeaveStatus status) {
        List<LeaveRequest> requests;
        if (status == null) {
            requests = leaveRequestRepository.findByRequesterIdOrderByCreatedAtDesc(requesterId);
        } else {
            requests = leaveRequestRepository.findByRequesterIdAndStatusOrderByCreatedAtDesc(
                    requesterId, status);
        }
        return requests.stream().map(LeaveResponse::from).toList();
    }

    @Override
    public LeaveResponse cancel(UUID leaveId, UUID requesterId, Long version) {
        var leaveRequest = findLeaveRequest(leaveId);

        if (!leaveRequest.getRequester().getId().equals(requesterId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "自分の申請のみ取消できます");
        }
        if (leaveRequest.getStatus() != LeaveStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "承認済みの申請のみ取消できます");
        }
        checkVersion(leaveRequest, version);

        leaveRequest.setStatus(LeaveStatus.CANCELLED);
        leaveBalanceService.restoreDays(requesterId, leaveRequest.getLeaveDays());

        return LeaveResponse.from(leaveRequestRepository.save(leaveRequest));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PendingLeaveResponse> findPending(UUID managerId) {
        var manager = findEmployee(managerId);
        if (!manager.isManager()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "承認権限がありません");
        }
        var departmentId = manager.getDepartment().getId();

        return leaveRequestRepository
                .findByRequesterDepartmentIdAndStatusOrderByCreatedAtDesc(
                        departmentId, LeaveStatus.PENDING)
                .stream()
                .map(PendingLeaveResponse::from)
                .toList();
    }

    @Override
    public LeaveResponse approve(UUID leaveId, UUID approverId, Long version) {
        var leaveRequest = findLeaveRequest(leaveId);
        var approver = findEmployee(approverId);

        validatePendingStatus(leaveRequest);
        validateApprover(leaveRequest, approver);
        checkVersion(leaveRequest, version);

        leaveRequest.setStatus(LeaveStatus.APPROVED);
        leaveRequest.setApprover(approver);
        leaveBalanceService.consumeDays(
                leaveRequest.getRequester().getId(), leaveRequest.getLeaveDays());

        return LeaveResponse.from(leaveRequestRepository.save(leaveRequest));
    }

    @Override
    public LeaveResponse reject(UUID leaveId, UUID approverId, String reason, Long version) {
        var leaveRequest = findLeaveRequest(leaveId);
        var approver = findEmployee(approverId);

        validatePendingStatus(leaveRequest);
        validateApprover(leaveRequest, approver);
        checkVersion(leaveRequest, version);

        leaveRequest.setStatus(LeaveStatus.REJECTED);
        leaveRequest.setApprover(approver);
        leaveRequest.setRejectReason(reason);

        return LeaveResponse.from(leaveRequestRepository.save(leaveRequest));
    }

    private void validateCreateRequest(LeaveCreateRequest request) {
        if (request.startDate().isAfter(request.endDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "開始日は終了日以前である必要があります");
        }
        if (request.leaveType() != LeaveType.FULL_DAY
                && !request.startDate().equals(request.endDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "半日有給は1日のみ指定可能です");
        }
    }

    private BigDecimal calculateLeaveDays(LocalDate startDate, LocalDate endDate, LeaveType leaveType) {
        if (leaveType != LeaveType.FULL_DAY) {
            return new BigDecimal("0.5");
        }

        long weekdays = 0;
        var current = startDate;
        while (!current.isAfter(endDate)) {
            var dow = current.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                weekdays++;
            }
            current = current.plusDays(1);
        }
        return BigDecimal.valueOf(weekdays);
    }

    private void validateApprover(LeaveRequest leaveRequest, Employee approver) {
        var requesterDeptId = leaveRequest.getRequester().getDepartment().getId();
        var approverDeptId = approver.getDepartment().getId();

        boolean isSelfApproval = approver.isManager()
                && approver.getId().equals(leaveRequest.getRequester().getId());
        boolean isSameDepartmentManager = approver.isManager()
                && approverDeptId.equals(requesterDeptId);

        if (!isSelfApproval && !isSameDepartmentManager) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "承認権限がありません");
        }
    }

    private void validatePendingStatus(LeaveRequest leaveRequest) {
        if (leaveRequest.getStatus() != LeaveStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "承認待ちの申請のみ操作できます");
        }
    }

    private void checkVersion(LeaveRequest leaveRequest, Long version) {
        if (!leaveRequest.getVersion().equals(version)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "データが更新されています");
        }
    }

    private LeaveRequest findLeaveRequest(UUID id) {
        return leaveRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "申請が見つかりません"));
    }

    private Employee findEmployee(UUID id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "社員が見つかりません"));
    }
}
