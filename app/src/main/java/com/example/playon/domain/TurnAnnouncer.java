package com.example.playon.domain;

/**
 * Kapan instruksi belokan dibacakan (plan master bagian 10, P2): 100 m dan 20 m sebelum titik
 * belok. Posisi di sepanjang rute (alongM) dihitung dari {@link PolylineMatcher}.
 */
public final class TurnAnnouncer {

    public static final double EARLY_M = 100;
    public static final double NOW_M = 20;
    /** Jendela pencocokan posisi supaya loop tidak melompat ke ujung rute. */
    public static final double WINDOW_BACK_M = 30;
    public static final double WINDOW_AHEAD_M = 200;

    public enum Phase { EARLY, NOW }

    /** Satu pengumuman: instruksi ke-{@code step}, jarak tersisa {@code distanceM}. */
    public static final class Cue {
        public final int step;
        public final Phase phase;
        public final double distanceM;

        Cue(int step, Phase phase, double distanceM) {
            this.step = step;
            this.phase = phase;
            this.distanceM = distanceM;
        }
    }

    /** Posisi titik belok tiap langkah, meter dari awal rute (urut naik). */
    private final double[] turnAlongM;
    private final boolean[] earlyDone;
    private final boolean[] nowDone;
    private int next = 1;   // langkah 0 = berangkat, dibacakan sekali di awal
    private boolean departed;
    private double progressM;

    public TurnAnnouncer(double[] turnAlongM) {
        this.turnAlongM = turnAlongM;
        earlyDone = new boolean[turnAlongM.length];
        nowDone = new boolean[turnAlongM.length];
    }

    /** Jendela [min, max] untuk {@link PolylineMatcher#match(double, double, double, double)}. */
    public double windowMin() {
        return progressM - WINDOW_BACK_M;
    }

    public double windowMax() {
        return progressM + WINDOW_AHEAD_M;
    }

    /**
     * @param alongM posisi pelari di sepanjang rute
     * @return instruksi yang perlu dibacakan sekarang, atau null
     */
    public Cue onProgress(double alongM) {
        if (turnAlongM.length == 0) {
            return null;
        }
        progressM = Math.max(progressM, alongM);
        if (!departed) {
            departed = true;
            return new Cue(0, Phase.NOW, 0);
        }
        // Lewati belokan yang sudah terlewat.
        while (next < turnAlongM.length && turnAlongM[next] < progressM - NOW_M) {
            next++;
        }
        if (next >= turnAlongM.length) {
            return null;
        }
        double remaining = turnAlongM[next] - progressM;
        if (remaining <= NOW_M && !nowDone[next]) {
            nowDone[next] = true;
            earlyDone[next] = true;
            int step = next;
            next++;
            return new Cue(step, Phase.NOW, Math.max(0, remaining));
        }
        if (remaining <= EARLY_M && !earlyDone[next]) {
            earlyDone[next] = true;
            // Belokan yang sangat dekat dengan belokan sebelumnya: cukup pengumuman "sekarang".
            return remaining > NOW_M + 10 ? new Cue(next, Phase.EARLY, remaining) : null;
        }
        return null;
    }

    /**
     * Instruksi ORS dipakai di tengah kalimat ("Dalam 50 meter, belok kiri"): huruf pertama
     * dikecilkan, kecuali kata itu singkatan (huruf keduanya juga kapital).
     */
    public static String midSentence(String instruction) {
        if (instruction == null || instruction.length() < 2) {
            return instruction;
        }
        char first = instruction.charAt(0);
        if (!Character.isUpperCase(first) || Character.isUpperCase(instruction.charAt(1))) {
            return instruction;
        }
        return Character.toLowerCase(first) + instruction.substring(1);
    }
}
