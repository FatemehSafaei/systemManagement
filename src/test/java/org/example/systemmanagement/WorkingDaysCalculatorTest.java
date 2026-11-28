package org.example.systemmanagement;

import org.example.systemmanagement.domain.LeaveType;
import org.example.systemmanagement.exception.ApiException;
import org.example.systemmanagement.service.WorkingDaysCalculator;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkingDaysCalculatorTest {

    private final WorkingDaysCalculator calculator = new WorkingDaysCalculator();

    @Test
    void excludesWeekendsForAnnualLeave() {
        // Mon 2026-11-30 to Fri 2026-12-04 = 5 weekdays
        // Mon 2026-11-30 to Sun 2026-12-06 = 5 weekdays
        int days = calculator.calculateChargeableDays(
                LeaveType.ANNUAL,
                LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 12, 6)
        );
        assertThat(days).isEqualTo(5);
    }

    @Test
    void rejectsRangeWithOnlyWeekend() {
        assertThatThrownBy(() -> calculator.calculateChargeableDays(
                LeaveType.ANNUAL,
                LocalDate.of(2026, 12, 5),
                LocalDate.of(2026, 12, 6)
        )).isInstanceOf(ApiException.class);
    }

    @Test
    void halfDayCountsAsOne() {
        assertThat(calculator.calculateChargeableDays(
                LeaveType.HALF_DAY,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 1)
        )).isEqualTo(1);
    }
}