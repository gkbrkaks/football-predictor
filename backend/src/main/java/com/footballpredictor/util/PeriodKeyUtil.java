package com.footballpredictor.util;

import com.footballpredictor.enums.PeriodType;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.IsoFields;

public final class PeriodKeyUtil {

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    private PeriodKeyUtil() {
    }

    public static String weekKey(Instant instant) {
        var date = instant.atZone(ZoneOffset.UTC).toLocalDate();
        int week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        int year = date.get(IsoFields.WEEK_BASED_YEAR);
        return String.format("%d-W%02d", year, week);
    }

    public static String monthKey(Instant instant) {
        return instant.atZone(ZoneOffset.UTC).toLocalDate().format(MONTH_FORMAT);
    }

    public static String resolveKey(PeriodType periodType, Instant instant) {
        return switch (periodType) {
            case WEEKLY -> weekKey(instant);
            case MONTHLY -> monthKey(instant);
            case ALL_TIME -> "";
        };
    }
}
