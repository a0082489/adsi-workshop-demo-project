package com.example.attendance.leave.controller;

import com.example.attendance.common.config.CorsConfig;
import com.example.attendance.common.config.SecurityConfig;
import com.example.attendance.leave.dto.LeaveBalanceResponse;
import com.example.attendance.leave.dto.LeaveResponse;
import com.example.attendance.leave.dto.PendingLeaveResponse;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveType;
import com.example.attendance.leave.service.LeaveBalanceService;
import com.example.attendance.leave.service.LeaveService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
    controllers = LeaveController.class,
    excludeFilters = @ComponentScan.Filter(
        type = FilterType.ASSIGNABLE_TYPE,
        classes = {SecurityConfig.class, CorsConfig.class}
    )
)
@Import(LeaveControllerTest.TestSecurityConfig.class)
@ActiveProfiles("test")
class LeaveControllerTest {

    @org.springframework.boot.test.context.TestConfiguration
    static class TestSecurityConfig {
        @Bean
        public SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private LeaveService leaveService;

    @MockitoBean
    private LeaveBalanceService leaveBalanceService;

    private static final UUID EMPLOYEE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID MANAGER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID LEAVE_ID = UUID.fromString("00000000-0000-0000-0000-000000000010");

    @Test
    @DisplayName("POST /api/leaves は201を返す")
    void create_validRequest_returns201() throws Exception {
        // Arrange
        var response = new LeaveResponse(
                LEAVE_ID, EMPLOYEE_ID, "田中太郎", null, null,
                LocalDate.of(2026, 7, 14), LocalDate.of(2026, 7, 14),
                LeaveType.FULL_DAY, "私用のため", LeaveStatus.PENDING,
                BigDecimal.ONE, null, 0L, Instant.now()
        );
        when(leaveService.create(eq(EMPLOYEE_ID), any())).thenReturn(response);

        // Act & Assert
        mockMvc.perform(post("/api/leaves")
                        .param("requesterId", EMPLOYEE_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "startDate": "2026-07-14",
                                "endDate": "2026-07-14",
                                "leaveType": "FULL_DAY",
                                "reason": "私用のため"
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.leaveDays").value(1));
    }

    @Test
    @DisplayName("GET /api/leaves は自分の申請一覧を返す")
    void findByRequester_returns200() throws Exception {
        // Arrange
        var response = new LeaveResponse(
                LEAVE_ID, EMPLOYEE_ID, "田中太郎", null, null,
                LocalDate.of(2026, 7, 14), LocalDate.of(2026, 7, 14),
                LeaveType.FULL_DAY, "私用のため", LeaveStatus.PENDING,
                BigDecimal.ONE, null, 0L, Instant.now()
        );
        when(leaveService.findByRequester(EMPLOYEE_ID, null)).thenReturn(List.of(response));

        // Act & Assert
        mockMvc.perform(get("/api/leaves")
                        .param("requesterId", EMPLOYEE_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    @DisplayName("GET /api/leaves/balance は残日数を返す")
    void getBalance_returns200() throws Exception {
        // Arrange
        var balanceResponse = new LeaveBalanceResponse(
                new BigDecimal("12.5"),
                List.of(new LeaveBalanceResponse.YearBalance(
                        2026, new BigDecimal("11"), BigDecimal.ZERO,
                        new BigDecimal("11"),
                        LocalDate.of(2026, 10, 1), LocalDate.of(2028, 9, 30)
                ))
        );
        when(leaveBalanceService.getBalance(EMPLOYEE_ID)).thenReturn(balanceResponse);

        // Act & Assert
        mockMvc.perform(get("/api/leaves/balance")
                        .param("employeeId", EMPLOYEE_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRemaining").value(12.5));
    }

    @Test
    @DisplayName("PATCH /api/leaves/{id}/cancel は200を返す")
    void cancel_returns200() throws Exception {
        // Arrange
        var response = new LeaveResponse(
                LEAVE_ID, EMPLOYEE_ID, "田中太郎", null, null,
                LocalDate.of(2026, 7, 14), LocalDate.of(2026, 7, 14),
                LeaveType.FULL_DAY, "私用のため", LeaveStatus.CANCELLED,
                BigDecimal.ONE, null, 1L, Instant.now()
        );
        when(leaveService.cancel(LEAVE_ID, EMPLOYEE_ID, 0L)).thenReturn(response);

        // Act & Assert
        mockMvc.perform(patch("/api/leaves/{id}/cancel", LEAVE_ID)
                        .param("requesterId", EMPLOYEE_ID.toString())
                        .param("version", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("GET /api/leaves/pending は承認待ち一覧を返す")
    void findPending_returns200() throws Exception {
        // Arrange
        var response = new PendingLeaveResponse(
                LEAVE_ID, EMPLOYEE_ID, "田中太郎",
                LocalDate.of(2026, 7, 14), LocalDate.of(2026, 7, 18),
                LeaveType.FULL_DAY, "旅行のため", new BigDecimal("5"), 0L, Instant.now()
        );
        when(leaveService.findPending(MANAGER_ID)).thenReturn(List.of(response));

        // Act & Assert
        mockMvc.perform(get("/api/leaves/pending")
                        .param("managerId", MANAGER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requesterName").value("田中太郎"));
    }

    @Test
    @DisplayName("PATCH /api/leaves/{id}/approve は200を返す")
    void approve_returns200() throws Exception {
        // Arrange
        var response = new LeaveResponse(
                LEAVE_ID, EMPLOYEE_ID, "田中太郎", MANAGER_ID, "佐藤次郎",
                LocalDate.of(2026, 7, 14), LocalDate.of(2026, 7, 14),
                LeaveType.FULL_DAY, "私用のため", LeaveStatus.APPROVED,
                BigDecimal.ONE, null, 1L, Instant.now()
        );
        when(leaveService.approve(LEAVE_ID, MANAGER_ID, 0L)).thenReturn(response);

        // Act & Assert
        mockMvc.perform(patch("/api/leaves/{id}/approve", LEAVE_ID)
                        .param("approverId", MANAGER_ID.toString())
                        .param("version", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    @DisplayName("PATCH /api/leaves/{id}/reject は200を返す")
    void reject_returns200() throws Exception {
        // Arrange
        var response = new LeaveResponse(
                LEAVE_ID, EMPLOYEE_ID, "田中太郎", MANAGER_ID, "佐藤次郎",
                LocalDate.of(2026, 7, 14), LocalDate.of(2026, 7, 14),
                LeaveType.FULL_DAY, "私用のため", LeaveStatus.REJECTED,
                BigDecimal.ONE, "繁忙期のため", 1L, Instant.now()
        );
        when(leaveService.reject(LEAVE_ID, MANAGER_ID, "繁忙期のため", 0L))
                .thenReturn(response);

        // Act & Assert
        mockMvc.perform(patch("/api/leaves/{id}/reject", LEAVE_ID)
                        .param("approverId", MANAGER_ID.toString())
                        .param("version", "0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            { "reason": "繁忙期のため" }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectReason").value("繁忙期のため"));
    }
}
