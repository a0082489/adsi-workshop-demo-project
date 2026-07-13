package com.example.attendance.leave.repository;

import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, UUID> {

    @EntityGraph(attributePaths = {"requester", "approver"})
    List<LeaveRequest> findByRequesterIdOrderByCreatedAtDesc(UUID requesterId);

    @EntityGraph(attributePaths = {"requester", "approver"})
    List<LeaveRequest> findByRequesterIdAndStatusOrderByCreatedAtDesc(
            UUID requesterId, LeaveStatus status);

    @EntityGraph(attributePaths = {"requester", "requester.department"})
    List<LeaveRequest> findByRequesterDepartmentIdAndStatusOrderByCreatedAtDesc(
            UUID departmentId, LeaveStatus status);

    @Query("SELECT lr FROM LeaveRequest lr WHERE lr.requester.id IN :employeeIds " +
           "AND lr.status = :status AND lr.startDate <= :endDate AND lr.endDate >= :startDate")
    List<LeaveRequest> findByEmployeeIdsAndStatusAndDateRange(
            @Param("employeeIds") List<UUID> employeeIds,
            @Param("status") LeaveStatus status,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
