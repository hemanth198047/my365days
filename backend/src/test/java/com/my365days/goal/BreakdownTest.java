package com.my365days.goal;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class BreakdownTest {
    @Test
    void coversALeapYearExactlyAndEndsOnTheTarget() {
        var q = Breakdown.of("Read", LocalDate.of(2028, 1, 1), LocalDate.of(2028, 12, 31),
                List.of(new Breakdown.Measure("Books", "books", BigDecimal.ZERO, BigDecimal.valueOf(24))));
        assertEquals(4, q.size());
        assertEquals(12, q.stream().mapToInt(x -> x.steps().size()).sum());
        assertEquals(LocalDate.of(2028, 2, 29), q.get(0).steps().get(1).due());
        assertEquals("Books at 24 books", q.get(3).criteria());
    }

    @Test
    void startsAndEndsMidMonth() {
        var q = Breakdown.of("x", LocalDate.of(2027, 2, 15), LocalDate.of(2027, 4, 10), List.of());
        assertEquals(2, q.size());
        assertEquals(LocalDate.of(2027, 2, 15), q.get(0).start());
        assertEquals(LocalDate.of(2027, 4, 10), q.get(1).due());
        assertNull(q.get(0).criteria());
    }
}
