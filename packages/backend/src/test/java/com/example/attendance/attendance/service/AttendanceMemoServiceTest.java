package com.example.attendance.attendance.service;

import com.example.attendance.attendance.entity.AttendanceRecord;
import com.example.attendance.attendance.entity.MemoChangeHistory;
import com.example.attendance.attendance.repository.AttendanceRecordRepository;
import com.example.attendance.attendance.repository.MemoChangeHistoryRepository;
import com.example.attendance.department.entity.Department;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.entity.Role;
import com.example.attendance.employee.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceMemoServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2025-01-15T00:00:00Z");
    private static final ZoneId ZONE_TOKYO = ZoneId.of("Asia/Tokyo");
    private static final LocalDate TODAY_TOKYO = LocalDate.of(2025, 1, 15);

    @Mock
    private AttendanceRecordRepository attendanceRepository;

    @Mock
    private MemoChangeHistoryRepository memoChangeHistoryRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    private AttendanceServiceImpl service;

    private Employee employee;
    private Department department;

    @BeforeEach
    void setUp() {
        var clock = Clock.fixed(FIXED_INSTANT, ZONE_TOKYO);
        service = new AttendanceServiceImpl(attendanceRepository, memoChangeHistoryRepository, employeeRepository, clock);

        department = Department.builder()
                .id(UUID.randomUUID())
                .name("Engineering")
                .build();

        employee = Employee.builder()
                .id(UUID.randomUUID())
                .name("田中太郎")
                .email("tanaka@example.com")
                .password("hashed")
                .department(department)
                .role(Role.EMPLOYEE)
                .isManager(false)
                .hireDate(LocalDate.of(2024, 4, 1))
                .build();
    }

    @Nested
    @DisplayName("MEMO-01: 出勤打刻時にメモを入力できる")
    class ClockInWithMemo {

        @Test
        @DisplayName("出勤打刻時にメモを付けるとレコードに保存される")
        void clockIn_withMemo_savesClockInMemo() {
            // Arrange
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
            when(attendanceRepository.save(any(AttendanceRecord.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.clockIn(employee.getId(), "電車遅延のため遅刻");

            // Assert
            var captor = ArgumentCaptor.forClass(AttendanceRecord.class);
            verify(attendanceRepository).save(captor.capture());
            assertThat(captor.getValue().getClockInMemo()).isEqualTo("電車遅延のため遅刻");
            assertThat(result.clockInMemo()).isEqualTo("電車遅延のため遅刻");
        }

        @Test
        @DisplayName("メモなし（null）でも正常に打刻できる")
        void clockIn_withoutMemo_savesNullMemo() {
            // Arrange
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
            when(attendanceRepository.save(any(AttendanceRecord.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.clockIn(employee.getId(), null);

            // Assert
            var captor = ArgumentCaptor.forClass(AttendanceRecord.class);
            verify(attendanceRepository).save(captor.capture());
            assertThat(captor.getValue().getClockInMemo()).isNull();
            assertThat(result.clockInMemo()).isNull();
        }

        @Test
        @DisplayName("100文字を超えるメモはバリデーションエラーになる")
        void clockIn_memoTooLong_throwsError() {
            // Arrange
            var longMemo = "あ".repeat(101);

            // Act & Assert
            assertThatThrownBy(() -> service.clockIn(employee.getId(), longMemo))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("MEMO-01: 退勤打刻時にメモを入力できる")
    class ClockOutWithMemo {

        @Test
        @DisplayName("退勤打刻時にメモを付けるとレコードに保存される")
        void clockOut_withMemo_savesClockOutMemo() {
            // Arrange
            var openRecord = AttendanceRecord.builder()
                    .id(UUID.randomUUID())
                    .employee(employee)
                    .workDate(TODAY_TOKYO)
                    .clockIn(Instant.parse("2025-01-14T23:00:00Z"))
                    .build();
            when(attendanceRepository.findByEmployeeIdAndWorkDateAndClockOutIsNull(employee.getId(), TODAY_TOKYO))
                    .thenReturn(Optional.of(openRecord));
            when(attendanceRepository.save(any(AttendanceRecord.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.clockOut(employee.getId(), "客先直帰");

            // Assert
            var captor = ArgumentCaptor.forClass(AttendanceRecord.class);
            verify(attendanceRepository).save(captor.capture());
            assertThat(captor.getValue().getClockOutMemo()).isEqualTo("客先直帰");
            assertThat(result.clockOutMemo()).isEqualTo("客先直帰");
        }

        @Test
        @DisplayName("メモなし（null）でも正常に退勤打刻できる")
        void clockOut_withoutMemo_savesNullMemo() {
            // Arrange
            var openRecord = AttendanceRecord.builder()
                    .id(UUID.randomUUID())
                    .employee(employee)
                    .workDate(TODAY_TOKYO)
                    .clockIn(Instant.parse("2025-01-14T23:00:00Z"))
                    .build();
            when(attendanceRepository.findByEmployeeIdAndWorkDateAndClockOutIsNull(employee.getId(), TODAY_TOKYO))
                    .thenReturn(Optional.of(openRecord));
            when(attendanceRepository.save(any(AttendanceRecord.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.clockOut(employee.getId(), null);

            // Assert
            var captor = ArgumentCaptor.forClass(AttendanceRecord.class);
            verify(attendanceRepository).save(captor.capture());
            assertThat(captor.getValue().getClockOutMemo()).isNull();
            assertThat(result.clockOutMemo()).isNull();
        }
    }

    @Nested
    @DisplayName("MEMO-03: メモ編集")
    class UpdateMemo {

        @Test
        @DisplayName("打刻日から7日以内ならメモを編集できる")
        void updateMemo_withinSevenDays_updatesSuccessfully() {
            // Arrange: 打刻日=1/15, 現在日=1/15（当日 → 7日以内）
            var recordId = UUID.randomUUID();
            var record = AttendanceRecord.builder()
                    .id(recordId)
                    .employee(employee)
                    .workDate(TODAY_TOKYO)
                    .clockIn(Instant.parse("2025-01-14T23:00:00Z"))
                    .clockInMemo("元のメモ")
                    .build();
            when(attendanceRepository.findById(recordId)).thenReturn(Optional.of(record));
            when(attendanceRepository.save(any(AttendanceRecord.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            service.updateMemo(recordId, employee.getId(), "CLOCK_IN_MEMO", "修正後のメモ");

            // Assert
            var captor = ArgumentCaptor.forClass(AttendanceRecord.class);
            verify(attendanceRepository).save(captor.capture());
            assertThat(captor.getValue().getClockInMemo()).isEqualTo("修正後のメモ");
        }

        @Test
        @DisplayName("打刻日から8日目以降はメモを編集できない（エラー）")
        void updateMemo_afterSevenDays_throwsError() {
            // Arrange: 打刻日=1/7, 現在日=1/15（8日経過 → 編集不可）
            var recordId = UUID.randomUUID();
            var record = AttendanceRecord.builder()
                    .id(recordId)
                    .employee(employee)
                    .workDate(LocalDate.of(2025, 1, 7))
                    .clockIn(Instant.parse("2025-01-06T23:00:00Z"))
                    .clockInMemo("古いメモ")
                    .build();
            when(attendanceRepository.findById(recordId)).thenReturn(Optional.of(record));

            // Act & Assert
            assertThatThrownBy(() ->
                    service.updateMemo(recordId, employee.getId(), "CLOCK_IN_MEMO", "変更したい"))
                    .isInstanceOf(ResponseStatusException.class);
        }

        @Test
        @DisplayName("打刻日からちょうど7日目はメモを編集できる")
        void updateMemo_exactlySevenDays_updatesSuccessfully() {
            // Arrange: 打刻日=1/8, 現在日=1/15（7日 → 編集可能）
            var recordId = UUID.randomUUID();
            var record = AttendanceRecord.builder()
                    .id(recordId)
                    .employee(employee)
                    .workDate(LocalDate.of(2025, 1, 8))
                    .clockIn(Instant.parse("2025-01-07T23:00:00Z"))
                    .clockInMemo("元のメモ")
                    .build();
            when(attendanceRepository.findById(recordId)).thenReturn(Optional.of(record));
            when(attendanceRepository.save(any(AttendanceRecord.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            service.updateMemo(recordId, employee.getId(), "CLOCK_IN_MEMO", "更新メモ");

            // Assert
            var captor = ArgumentCaptor.forClass(AttendanceRecord.class);
            verify(attendanceRepository).save(captor.capture());
            assertThat(captor.getValue().getClockInMemo()).isEqualTo("更新メモ");
        }

        @Test
        @DisplayName("他人のレコードはメモを編集できない")
        void updateMemo_differentEmployee_throwsError() {
            // Arrange
            var otherEmployee = Employee.builder()
                    .id(UUID.randomUUID())
                    .name("佐藤花子")
                    .build();
            var recordId = UUID.randomUUID();
            var record = AttendanceRecord.builder()
                    .id(recordId)
                    .employee(otherEmployee)
                    .workDate(TODAY_TOKYO)
                    .clockIn(Instant.parse("2025-01-14T23:00:00Z"))
                    .clockInMemo("他人のメモ")
                    .build();
            when(attendanceRepository.findById(recordId)).thenReturn(Optional.of(record));

            // Act & Assert
            assertThatThrownBy(() ->
                    service.updateMemo(recordId, employee.getId(), "CLOCK_IN_MEMO", "書き換え"))
                    .isInstanceOf(ResponseStatusException.class);
        }
    }

    @Nested
    @DisplayName("MEMO-04: メモ変更履歴")
    class MemoChangeHistoryTest {

        @Test
        @DisplayName("メモを編集すると変更履歴が記録される")
        void updateMemo_recordsChangeHistory() {
            // Arrange
            var recordId = UUID.randomUUID();
            var record = AttendanceRecord.builder()
                    .id(recordId)
                    .employee(employee)
                    .workDate(TODAY_TOKYO)
                    .clockIn(Instant.parse("2025-01-14T23:00:00Z"))
                    .clockInMemo("元のメモ")
                    .build();
            when(attendanceRepository.findById(recordId)).thenReturn(Optional.of(record));
            when(attendanceRepository.save(any(AttendanceRecord.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            service.updateMemo(recordId, employee.getId(), "CLOCK_IN_MEMO", "新しいメモ");

            // Assert
            var captor = ArgumentCaptor.forClass(MemoChangeHistory.class);
            verify(memoChangeHistoryRepository).save(captor.capture());
            var history = captor.getValue();
            assertThat(history.getPreviousValue()).isEqualTo("元のメモ");
            assertThat(history.getField()).isEqualTo("CLOCK_IN_MEMO");
            assertThat(history.getChangedBy().getId()).isEqualTo(employee.getId());
            assertThat(history.getAttendanceRecord().getId()).isEqualTo(recordId);
        }
    }
}
