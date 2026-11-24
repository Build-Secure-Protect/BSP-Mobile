package com.mrgregles.bsp_mobile.construct;

/**
 * The Damage Control screen's sums (MB-15i), client-free for the tests: per kind, how many blocks, their average
 * health and how many need mending (below three quarters); and the colour a block's health is drawn in.
 */
public final class ConsoleSummary {
    public static final int SOUND = 0xFF19D3B0, LIGHT = 0xFFFFD23A, HEAVY = 0xFFF9801D, FAILING = 0xFFD8322C;

    private ConsoleSummary() {}

    public record Kind(int count, double average, int damaged) {}

    public static Kind[] summarise(byte[] kinds, byte[] health) {
        int[] n = new int[DamageConsole.KINDS], hurt = new int[DamageConsole.KINDS];
        double[] sum = new double[DamageConsole.KINDS];
        for (int i = 0; i < kinds.length; i++) {
            int k = Math.max(0, Math.min(DamageConsole.KINDS - 1, kinds[i]));
            n[k]++;
            sum[k] += health[i];
            if (health[i] < 75) {
                hurt[k]++;
            }
        }
        Kind[] out = new Kind[DamageConsole.KINDS];
        for (int k = 0; k < out.length; k++) {
            out[k] = new Kind(n[k], n[k] == 0 ? 100 : sum[k] / n[k], hurt[k]);
        }
        return out;
    }

    /** The colour for a health of {@code percent}: teal sound, gold light damage, orange heavy, red failing (ARGB). */
    public static int colour(double percent) {
        return percent >= 75 ? SOUND : percent >= 50 ? LIGHT : percent >= 25 ? HEAVY : FAILING;
    }
}
