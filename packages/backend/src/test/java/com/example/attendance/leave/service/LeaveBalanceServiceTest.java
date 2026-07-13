package com.example.attendance.leave.service;

import com.example.attendance.department.entity.Department;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.entity.Role;
import com.example.attendance.leave.entity.LeaveBalance;
import com.example.attendance.leave.repository.LeaveBalanceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveBalanceServiceTest {

    @Mock
    private LeaveBalanceRepository leaveBalanceRepository;

    private LeaveBalanceServiceImpl service;

    private UUID employeeId;

    @BeforeEach
    void setUp() {
        service = new LeaveBalanceServiceImpl(leaveBalanceRepository);
        employeeId = UUID.randomUUID();
    }

    @Nested
    @DisplayName("残日数取得")
    class GetBalance {

        @Test
        @DisplayName("有効期限内の残高合計を返す")
        void getBalance_returnsValidBalances() {
            // Arrange
            var balance2025 = LeaveBalance.builder()
                    .id(UUID.randomUUID())
                    .employee(Employee.builder().id(employeeId).build())
                    .fiscalYear(2025)
                    .grantedDays(new BigDecimal("10"))
                    .usedDays(new BigDecimal("7.5"))
                    .grantDate(LocalDate.of(2025, 10, 1))
                    .expiryDate(LocalDate.of(2027, 9, 30))
                    .build();
            var balance2026 = LeaveBalance.builder()
                    .id(UUID.randomUUID())
                    .employee(Employee.builder().id(employeeId).build())
                    .fiscalYear(2026)
                    .grantedDays(new BigDecimal("11"))
                    .usedDays(new BigDecimal("1"))
                    .grantDate(LocalDate.of(2026, 10, 1))
                    .expiryDate(LocalDate.of(2028, 9, 30))
                    .build();

            when(leaveBalanceRepository.findByEmployeeIdAndExpiryDateAfterOrderByGrantDateAsc(
                    any(UUID.class), any(LocalDate.class)))
                    .thenReturn(List.of(balance2025, balance2026));

            // Act
            var result = service.getBalance(employeeId);

            // Assert
            assertThat(result.totalRemaining()).isEqualByComparingTo(new BigDecimal("12.5"));
            assertThat(result.balances()).hasSize(2);
            assertThat(result.balances().get(0).remainingDays())
                    .isEqualByComparingTo(new BigDecimal("2.5"));
            assertThat(result.balances().get(1).remainingDays())
                    .isEqualByComparingTo(new BigDecimal("10"));
        }

        @Test
        @DisplayName("残高がない場合は0を返す")
        void getBalance_noBalances_returnsZero() {
            // Arrange
            when(leaveBalanceRepository.findByEmployeeIdAndExpiryDateAfterOrderByGrantDateAsc(
                    any(UUID.class), any(LocalDate.class)))
                    .thenReturn(List.of());

            // Act
            var result = service.getBalance(employeeId);

            // Assert
            assertThat(result.totalRemaining()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(result.balances()).isEmpty();
        }
    }

    @Nested
    @DisplayName("日数消化")
    class ConsumeDays {

        @Test
        @DisplayName("古い年度から消化される（FIFO）")
        void consumeDays_consumesFromOldestFirst() {
            // Arrange
            var balance2025 = LeaveBalance.builder()
                    .id(UUID.randomUUID())
                    .employee(Employee.builder().id(employeeId).build())
                    .fiscalYear(2025)
                    .grantedDays(new BigDecimal("10"))
                    .usedDays(new BigDecimal("8"))
                    .grantDate(LocalDate.of(2025, 10, 1))
                    .expiryDate(LocalDate.of(2027, 9, 30))
                    .version(0L)
                    .build();
            var balance2026 = LeaveBalance.builder()
                    .id(UUID.randomUUID())
                    .employee(Employee.builder().id(employeeId).build())
                    .fiscalYear(2026)
                    .grantedDays(new BigDecimal("11"))
                    .usedDays(BigDecimal.ZERO)
                    .grantDate(LocalDate.of(2026, 10, 1))
                    .expiryDate(LocalDate.of(2028, 9, 30))
                    .version(0L)
                    .build();

            when(leaveBalanceRepository.findByEmployeeIdAndExpiryDateAfterOrderByGrantDateAsc(
                    any(UUID.class), any(LocalDate.class)))
                    .thenReturn(List.of(balance2025, balance2026));

            // Act: 3日消化 → 2025から2日、2026から1日
            service.consumeDays(employeeId, new BigDecimal("3"));

            // Assert
            assertThat(balance2025.getUsedDays()).isEqualByComparingTo(new BigDecimal("10"));
            assertThat(balance2026.getUsedDays()).isEqualByComparingTo(new BigDecimal("1"));
        }
    }

    @Nested
    @DisplayName("日数復元")
    class RestoreDays {

        @Test
        @DisplayName("最新の年度から復元される")
        void restoreDays_restoresFromNewestFirst() {
            // Arrange
            var balance2025 = LeaveBalance.builder()
                    .id(UUID.randomUUID())
                    .employee(Employee.builder().id(employeeId).build())
                    .fiscalYear(2025)
                    .grantedDays(new BigDecimal("10"))
                    .usedDays(new BigDecimal("10"))
                    .grantDate(LocalDate.of(2025, 10, 1))
                    .expiryDate(LocalDate.of(2027, 9, 30))
                    .version(0L)
                    .build();
            var balance2026 = LeaveBalance.builder()
                    .id(UUID.randomUUID())
                    .employee(Employee.builder().id(employeeId).build())
                    .fiscalYear(2026)
                    .grantedDays(new BigDecimal("11"))
                    .usedDays(new BigDecimal("3"))
                    .grantDate(LocalDate.of(2026, 10, 1))
                    .expiryDate(LocalDate.of(2028, 9, 30))
                    .version(0L)
                    .build();

            when(leaveBalanceRepository.findByEmployeeIdAndExpiryDateAfterOrderByGrantDateAsc(
                    any(UUID.class), any(LocalDate.class)))
                    .thenReturn(List.of(balance2025, balance2026));

            // Act: 5日復元 → 2026から3日、2025から2日
            service.restoreDays(employeeId, new BigDecimal("5"));

            // Assert
            assertThat(balance2026.getUsedDays()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(balance2025.getUsedDays()).isEqualByComparingTo(new BigDecimal("8"));
        }
    }

    @Nested
    @DisplayName("合計残日数取得")
    class GetTotalRemaining {

        @Test
        @DisplayName("有効期限内の残日数合計を返す")
        void getTotalRemaining_returnsSum() {
            // Arrange
            var balance = LeaveBalance.builder()
                    .id(UUID.randomUUID())
                    .employee(Employee.builder().id(employeeId).build())
                    .fiscalYear(2026)
                    .grantedDays(new BigDecimal("11"))
                    .usedDays(new BigDecimal("3"))
                    .grantDate(LocalDate.of(2026, 10, 1))
                    .expiryDate(LocalDate.of(2028, 9, 30))
                    .build();

            when(leaveBalanceRepository.findByEmployeeIdAndExpiryDateAfterOrderByGrantDateAsc(
                    any(UUID.class), any(LocalDate.class)))
                    .thenReturn(List.of(balance));

            // Act
            var result = service.getTotalRemaining(employeeId);

            // Assert
            assertThat(result).isEqualByComparingTo(new BigDecimal("8"));
        }
    }
}
