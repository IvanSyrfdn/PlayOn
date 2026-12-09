package com.example.playon.domain;

import com.example.playon.model.ValidationResult;

/**
 * Validasi target lari (plan master bagian 11).
 * Jarak wajib. Waktu opsional: timeS = 0 berarti tanpa target waktu, jadi aturan pace dilewati.
 */
public final class RunValidator {

    public static final double MIN_DIST_M = 500;
    public static final double MAX_DIST_M = 42200;

    /** Pace di bawah ini diterima, tapi diberi peringatan "setara atlet elite". */
    public static final double ELITE_PACE_SEC_PER_KM = 210;   // 3:30 per km
    /** Pace di atas ini ditolak. */
    public static final double MAX_PACE_SEC_PER_KM = 900;     // 15:00 per km

    private RunValidator() {
    }

    public static ValidationResult validate(double distM, int timeS) {
        if (Double.isNaN(distM) || distM < MIN_DIST_M) {
            return ValidationResult.invalid("Jarak minimal 0,5 km.");
        }
        if (distM > MAX_DIST_M) {
            return ValidationResult.invalid("Jarak maksimal 42,2 km.");
        }
        if (timeS < 0) {
            return ValidationResult.invalid("Waktu target tidak boleh negatif.");
        }
        if (timeS == 0) {
            return ValidationResult.ok();   // tanpa target waktu
        }

        double pace = PaceCalculator.targetPaceSecPerKm(distM, timeS);
        double fastest = fastestPaceSecPerKm(distM);
        if (pace < fastest) {
            return ValidationResult.invalid("Target terlalu cepat: pace "
                    + PaceCalculator.format(pace) + " per km, lebih cepat dari rekor dunia ("
                    + PaceCalculator.format(fastest) + " per km).");
        }
        if (pace > MAX_PACE_SEC_PER_KM) {
            return ValidationResult.invalid("Target terlalu lambat: pace "
                    + PaceCalculator.format(pace) + " per km. Batas terlambat 15:00 per km.");
        }
        if (pace < ELITE_PACE_SEC_PER_KM) {
            return ValidationResult.okWithWarning("Pace " + PaceCalculator.format(pace)
                    + " per km setara atlet elite.");
        }
        return ValidationResult.ok();
    }

    /** Batas pace tercepat (detik per km) menurut rekor dunia untuk jarak tersebut. */
    public static double fastestPaceSecPerKm(double distM) {
        if (distM <= 5000) {
            return 150;   // 2:30
        }
        if (distM <= 10000) {
            return 155;   // 2:35
        }
        if (distM <= 21100) {
            return 160;   // 2:40
        }
        return 170;       // 2:50
    }
}
