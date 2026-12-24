package com.my365days.goal;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ForecastTest {
    private static final LocalDate START = LocalDate.of(2027, 1, 1), DUE = LocalDate.of(2027, 4, 10);

    private static Forecast at(int progress, LocalDate today) {
        return Forecast.of("IN_PROGRESS", progress, START, DUE, today, List.of(), 0);
    }

    @Test
    void comparesProgressWithASteadyPace() {
        LocalDate half = START.plusDays(50);
        assertEquals("ON_TRACK", at(45, half).state());
        assertEquals("AT_RISK", at(30, half).state());
        assertEquals("OFF_TRACK", at(10, half).state());
        assertEquals(50, at(10, half).expected());
        assertEquals(half.plusDays(50), at(50, half).projectedFinish());
    }

    @Test
    void doesNotJudgeTooEarlyOrWithoutDates() {
        assertEquals("TOO_EARLY", at(0, START.plusDays(5)).state());
        assertEquals("NO_DATES", Forecast.of("IN_PROGRESS", 5, null, DUE, START, List.of(), 0).state());
        assertEquals("OVERDUE", at(90, DUE.plusDays(1)).state());
        assertEquals("DONE", at(100, DUE).state());
        assertNull(at(0, START.plusDays(60)).projectedFinish());
    }
}
