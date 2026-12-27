package swordmaster;

/** Numbers both sides agree on. Times in seconds of the baked clips. */
final class Art {
    private Art() {}
    /** clip, damage factor, first and last moment the edge is live, earliest moment the next cut may start, forward step. */
    record Cut(String clip, float factor, float from, float to, float chain, float lunge, float roll) {}
    static final Cut[] CUTS = {
        null,
        new Cut("atk1", 1.00f, .150f, .310f, .37f, .16f, 0),
        new Cut("atk2", 1.10f, .120f, .300f, .37f, .16f, -42),
        new Cut("atk3", 1.30f, .170f, .335f, .42f, .40f, 0),
        new Cut("atk4", 1.50f, .200f, .530f, .58f, .20f, 0),
        new Cut("atk5", 2.20f, .370f, .480f, .80f, .30f, 90),
        new Cut("aura", 0f, 0, 0, .55f, 0, 0)
    };
    static final int GUARD = 6, GUARD_TICKS = 10;
    static final float REACH = 1.30f, AURA_REACH = 1.75f;       // hit length of the blade relative to the steel
    static final int CAST = 300, IMPACT = 220, DASH_TICKS = 5;
    static final double PLANE = 1.12;                            // height of the world cut above the caster's feet
    static final String[] TITLE = {"", "기사", "소드 익스퍼트", "소드마스터"};
    static final String[] SWORD = {"", "기사의 장검", "오러 장검", "창천 (蒼天)"};

    static int rank(int level) { return level >= 10 ? 3 : level >= 5 ? 2 : 1; }
    static int need(int level) { return (int) Math.round(40 * Math.pow(level, 1.3)); }
    static int mana(int level) { return 100 + 10 * level; }
    static float ease(double a, double b, double s) {
        double x = Math.clamp((s - a) / (b - a), 0, 1);
        return (float) (x * x * (3 - 2 * x));
    }
    /** Length of the energy blade over the cast, in blocks. */
    static final float[] SPAN_T = {3.92f, 4f, 4.5f, 5f, 5.5f, 6f, 6.5f, 7f, 7.5f, 8f, 8.5f};
    static final float[] SPAN = {1.2f, 2, 5, 12, 24, 35, 40, 28, 14, 4, 1.2f};
    static float span(float t) {
        if (t <= SPAN_T[0]) return SPAN[0];
        for (int i = 1; i < SPAN.length; i++) if (t <= SPAN_T[i]) {
            float u = (t - SPAN_T[i - 1]) / (SPAN_T[i] - SPAN_T[i - 1]);
            u = u * u * (3 - 2 * u) * .55f + u * .45f;           // each step lands with a small push
            return SPAN[i - 1] + (SPAN[i] - SPAN[i - 1]) * u;
        }
        return SPAN[SPAN.length - 1];
    }
}
