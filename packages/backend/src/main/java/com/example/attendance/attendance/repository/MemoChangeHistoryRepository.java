package com.example.attendance.attendance.repository;

import com.example.attendance.attendance.entity.MemoChangeHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MemoChangeHistoryRepository extends JpaRepository<MemoChangeHistory, UUID> {

    List<MemoChangeHistory> findByAttendanceRecordIdOrderByCreatedAtDesc(UUID attendanceRecordId);
}
