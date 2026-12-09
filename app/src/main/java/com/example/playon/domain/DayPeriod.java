package com.example.playon.domain;

/** Bagian hari dari jam mulai lari, untuk judul seperti "Lari Pagi". */
public enum DayPeriod {
    MORNING,    // 04:00–10:59
    MIDDAY,     // 11:00–14:59
    AFTERNOON,  // 15:00–17:59
    NIGHT;      // 18:00–03:59

    public static DayPeriod ofHour(int hour) {
        if (hour >= 4 && hour < 11) {
            return MORNING;
        }
        if (hour >= 11 && hour < 15) {
            return MIDDAY;
        }
        if (hour >= 15 && hour < 18) {
            return AFTERNOON;
        }
        return NIGHT;
    }
}
