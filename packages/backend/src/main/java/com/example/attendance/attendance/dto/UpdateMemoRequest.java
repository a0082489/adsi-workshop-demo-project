package com.example.attendance.attendance.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateMemoRequest(
        @NotNull @Pattern(regexp = "CLOCK_IN_MEMO|CLOCK_OUT_MEMO") String field,
        @Size(max = 100) String newValue
) {
}
