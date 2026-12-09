package com.example.playon.domain;

/** Hitungan arah kompas dalam derajat (0 = utara, searah jarum jam). */
public final class HeadingMath {

    private HeadingMath() {
    }

    /** Ubah sudut ke rentang [0, 360). */
    public static double normalize(double deg) {
        double d = deg % 360.0;
        return d < 0 ? d + 360.0 : d;
    }

    /** Selisih terpendek dari "from" ke "to", dalam rentang (-180, 180]. */
    public static double delta(double from, double to) {
        double d = normalize(to - from);
        return d > 180.0 ? d - 360.0 : d;
    }

    /**
     * Penghalusan eksponensial yang paham putaran: 350° ke 10° bergerak lewat 0°,
     * bukan memutar balik lewat 180°.
     *
     * @param alpha 0..1, makin kecil makin halus (dan makin lambat bereaksi)
     */
    public static double smooth(double previous, double next, double alpha) {
        return normalize(previous + alpha * delta(previous, next));
    }
}
