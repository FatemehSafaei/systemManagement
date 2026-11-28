package org.example.systemmanagement.service;

import org.example.systemmanagement.domain.LeaveType;
import org.example.systemmanagement.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;

@Component
public class WorkingDaysCalculator {

    public int calculateChargeableDays(LeaveType type, LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "End date must be on or after start date");
        }
        return switch (type) {
            case ANNUAL -> countWeekdaysInclusive(from, to);
            case HALF_DAY -> 1;
            case HOURLY, SICK, UNPAID -> 0;
        };
    }

    public int countWeekdaysInclusive(LocalDate from, LocalDate to) {
        int days = 0;
        for (LocalDate cursor = from; !cursor.isAfter(to); cursor = cursor.plusDays(1)) {
            DayOfWeek day = cursor.getDayOfWeek();
            if (day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY) {
                days++;
            }
        }
        if (days <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Selected range contains no working days");
        }
        return days;
    }
}
