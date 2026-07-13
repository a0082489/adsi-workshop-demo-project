package com.example.attendance.leave.service;

import com.example.attendance.department.entity.Department;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.entity.Role;
import com.example.attendance.employee.repository.EmployeeRepository;
import com.example.attendance.leave.dto.LeaveCreateRequest;
import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveType;
import com.example.attendance.leave.repository.LeaveRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@ActiveProfiles("test")
class LeaveServiceTest {

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Mock
    private LeaveBalanceService leaveBalanceService;

    @Mock
    private EmployeeRepository employeeRepository;

    private LeaveServiceImpl service;

    private Department department;
    private Employee employee;
    private Employee manager;

    @BeforeEach
    void setUp() {
        service = new LeaveServiceImpl(
                leaveRequestRepository, leaveBalanceService, employeeRepository);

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

        manager = Employee.builder()
                .id(UUID.randomUUID())
                .name("佐藤次郎")
                .email("sato@example.com")
                .password("hashed")
                .department(department)
                .role(Role.EMPLOYEE)
                .isManager(true)
                .hireDate(LocalDate.of(2020, 4, 1))
                .build();
    }

    @Nested
    @DisplayName("有給申請作成")
    class Create {

        @Test
        @DisplayName("全日有給を申請するとPENDINGで作成される")
        void create_fullDay_createsPending() {
            // Arrange
            var request = new LeaveCreateRequest(
                    LocalDate.of(2026, 7, 14),
                    LocalDate.of(2026, 7, 14),
                    LeaveType.FULL_DAY,
                    "私用のため"
            );
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.create(employee.getId(), request);

            // Assert
            assertThat(result.status()).isEqualTo(LeaveStatus.PENDING);
            assertThat(result.leaveDays()).isEqualByComparingTo(BigDecimal.ONE);
            assertThat(result.reason()).isEqualTo("私用のため");
        }

        @Test
        @DisplayName("午前半休を申請するとleaveDays=0.5で作成される")
        void create_amHalf_leaveDaysIsHalf() {
            // Arrange
            var request = new LeaveCreateRequest(
                    LocalDate.of(2026, 7, 14),
                    LocalDate.of(2026, 7, 14),
                    LeaveType.AM_HALF,
                    "通院のため"
            );
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.create(employee.getId(), request);

            // Assert
            assertThat(result.leaveDays()).isEqualByComparingTo(new BigDecimal("0.5"));
        }

        @Test
        @DisplayName("複数日申請で土日がスキップされ平日のみカウントされる")
        void create_multipleDays_skipsWeekends() {
            // Arrange: 2026-07-13(月)〜2026-07-19(日) → 平日5日
            var request = new LeaveCreateRequest(
                    LocalDate.of(2026, 7, 13),
                    LocalDate.of(2026, 7, 19),
                    LeaveType.FULL_DAY,
                    "旅行のため"
            );
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.create(employee.getId(), request);

            // Assert
            assertThat(result.leaveDays()).isEqualByComparingTo(new BigDecimal("5"));
        }

        @Test
        @DisplayName("startDate > endDate の場合バリデーションエラー")
        void create_invalidDates_throwsBadRequest() {
            // Arrange
            var request = new LeaveCreateRequest(
                    LocalDate.of(2026, 7, 18),
                    LocalDate.of(2026, 7, 14),
                    LeaveType.FULL_DAY,
                    "理由"
            );
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));

            // Act & Assert
            assertThatThrownBy(() -> service.create(employee.getId(), request))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("400");
        }

        @Test
        @DisplayName("半日有給でstartDate != endDate の場合バリデーションエラー")
        void create_halfDayMultipleDays_throwsBadRequest() {
            // Arrange
            var request = new LeaveCreateRequest(
                    LocalDate.of(2026, 7, 14),
                    LocalDate.of(2026, 7, 15),
                    LeaveType.AM_HALF,
                    "理由"
            );
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));

            // Act & Assert
            assertThatThrownBy(() -> service.create(employee.getId(), request))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("400");
        }
    }

    @Nested
    @DisplayName("自分の申請一覧")
    class FindByRequester {

        @Test
        @DisplayName("ログインユーザーの申請一覧を返す")
        void findByRequester_returnsOwnRequests() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.PENDING)
                    .leaveDays(BigDecimal.ONE)
                    .build();
            when(leaveRequestRepository.findByRequesterIdOrderByCreatedAtDesc(employee.getId()))
                    .thenReturn(List.of(leaveRequest));

            // Act
            var results = service.findByRequester(employee.getId(), null);

            // Assert
            assertThat(results).hasSize(1);
            assertThat(results.get(0).requesterId()).isEqualTo(employee.getId());
        }
    }

    @Nested
    @DisplayName("承認")
    class Approve {

        @Test
        @DisplayName("承認するとステータスがAPPROVEDになりLeaveBalanceが消化される")
        void approve_updatesStatusAndConsumesBalance() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.PENDING)
                    .leaveDays(BigDecimal.ONE)
                    .version(0L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));
            when(employeeRepository.findById(manager.getId()))
                    .thenReturn(Optional.of(manager));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.approve(leaveRequest.getId(), manager.getId(), 0L);

            // Assert
            assertThat(result.status()).isEqualTo(LeaveStatus.APPROVED);
            verify(leaveBalanceService).consumeDays(employee.getId(), BigDecimal.ONE);
        }

        @Test
        @DisplayName("承認者が部署の上長でない場合は403エラー")
        void approve_notManager_throwsForbidden() {
            // Arrange
            var otherDepartment = Department.builder()
                    .id(UUID.randomUUID())
                    .name("Sales")
                    .build();
            var otherManager = Employee.builder()
                    .id(UUID.randomUUID())
                    .name("鈴木三郎")
                    .email("suzuki@example.com")
                    .password("hashed")
                    .department(otherDepartment)
                    .role(Role.EMPLOYEE)
                    .isManager(true)
                    .hireDate(LocalDate.of(2020, 4, 1))
                    .build();
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.PENDING)
                    .leaveDays(BigDecimal.ONE)
                    .version(0L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));
            when(employeeRepository.findById(otherManager.getId()))
                    .thenReturn(Optional.of(otherManager));

            // Act & Assert
            assertThatThrownBy(() ->
                    service.approve(leaveRequest.getId(), otherManager.getId(), 0L))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("403");
        }

        @Test
        @DisplayName("上長の自己承認が正常に動作する")
        void approve_selfApproval_succeeds() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(manager)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.PENDING)
                    .leaveDays(BigDecimal.ONE)
                    .version(0L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));
            when(employeeRepository.findById(manager.getId()))
                    .thenReturn(Optional.of(manager));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.approve(leaveRequest.getId(), manager.getId(), 0L);

            // Assert
            assertThat(result.status()).isEqualTo(LeaveStatus.APPROVED);
        }
    }

    @Nested
    @DisplayName("却下")
    class Reject {

        @Test
        @DisplayName("却下するとステータスがREJECTEDになり理由が保存される")
        void reject_setsStatusAndReason() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.PENDING)
                    .leaveDays(BigDecimal.ONE)
                    .version(0L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));
            when(employeeRepository.findById(manager.getId()))
                    .thenReturn(Optional.of(manager));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.reject(leaveRequest.getId(), manager.getId(), "繁忙期のため", 0L);

            // Assert
            assertThat(result.status()).isEqualTo(LeaveStatus.REJECTED);
            assertThat(result.rejectReason()).isEqualTo("繁忙期のため");
        }
    }

    @Nested
    @DisplayName("取消")
    class Cancel {

        @Test
        @DisplayName("承認済みの有給を取り消すとCANCELLEDになりBalanceが復元される")
        void cancel_approved_cancelsAndRestoresBalance() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.APPROVED)
                    .leaveDays(BigDecimal.ONE)
                    .version(0L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.cancel(leaveRequest.getId(), employee.getId(), 0L);

            // Assert
            assertThat(result.status()).isEqualTo(LeaveStatus.CANCELLED);
            verify(leaveBalanceService).restoreDays(employee.getId(), BigDecimal.ONE);
        }

        @Test
        @DisplayName("PENDING状態の有給は取り消せない")
        void cancel_pending_throwsBadRequest() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.PENDING)
                    .leaveDays(BigDecimal.ONE)
                    .version(0L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));

            // Act & Assert
            assertThatThrownBy(() ->
                    service.cancel(leaveRequest.getId(), employee.getId(), 0L))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("409");
        }

        @Test
        @DisplayName("他人の有給は取り消せない")
        void cancel_otherUser_throwsForbidden() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.APPROVED)
                    .leaveDays(BigDecimal.ONE)
                    .version(0L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));

            // Act & Assert
            assertThatThrownBy(() ->
                    service.cancel(leaveRequest.getId(), manager.getId(), 0L))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("403");
        }
    }

    @Nested
    @DisplayName("ステータス遷移")
    class StatusTransition {

        @Test
        @DisplayName("APPROVED済みの申請は承認できない")
        void approve_alreadyApproved_throwsConflict() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.APPROVED)
                    .leaveDays(BigDecimal.ONE)
                    .version(0L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));
            when(employeeRepository.findById(manager.getId()))
                    .thenReturn(Optional.of(manager));

            // Act & Assert
            assertThatThrownBy(() ->
                    service.approve(leaveRequest.getId(), manager.getId(), 0L))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("409");
        }

        @Test
        @DisplayName("REJECTED済みの申請は却下できない")
        void reject_alreadyRejected_throwsConflict() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.REJECTED)
                    .leaveDays(BigDecimal.ONE)
                    .version(0L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));
            when(employeeRepository.findById(manager.getId()))
                    .thenReturn(Optional.of(manager));

            // Act & Assert
            assertThatThrownBy(() ->
                    service.reject(leaveRequest.getId(), manager.getId(), "理由", 0L))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("409");
        }
    }

    @Nested
    @DisplayName("承認待ち一覧")
    class FindPending {

        @Test
        @DisplayName("一般社員がfindPendingを呼ぶとForbiddenエラー")
        void findPending_notManager_throwsForbidden() {
            // Arrange
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));

            // Act & Assert
            assertThatThrownBy(() -> service.findPending(employee.getId()))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("403");
        }

        @Test
        @DisplayName("自部署メンバーのPENDING申請を返す")
        void findPending_returnsOwnDepartmentPending() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.PENDING)
                    .leaveDays(BigDecimal.ONE)
                    .build();
            when(employeeRepository.findById(manager.getId())).thenReturn(Optional.of(manager));
            when(leaveRequestRepository.findByRequesterDepartmentIdAndStatusOrderByCreatedAtDesc(
                    department.getId(), LeaveStatus.PENDING))
                    .thenReturn(List.of(leaveRequest));

            // Act
            var results = service.findPending(manager.getId());

            // Assert
            assertThat(results).hasSize(1);
        }
    }

    @Nested
    @DisplayName("楽観ロック")
    class OptimisticLock {

        @Test
        @DisplayName("バージョン不一致時はコンフリクトエラー")
        void approve_versionMismatch_throwsConflict() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 14))
                    .endDate(LocalDate.of(2026, 7, 14))
                    .leaveType(LeaveType.FULL_DAY)
                    .reason("私用")
                    .status(LeaveStatus.PENDING)
                    .leaveDays(BigDecimal.ONE)
                    .version(1L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));
            when(employeeRepository.findById(manager.getId()))
                    .thenReturn(Optional.of(manager));

            // Act & Assert
            assertThatThrownBy(() ->
                    service.approve(leaveRequest.getId(), manager.getId(), 0L))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("409");
        }
    }
}
