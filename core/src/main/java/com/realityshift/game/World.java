package com.realityshift.game;

/** Levels, hazards and physics. No libGDX code, so it can be tested on its own. */
public class World {
    public static final int TILE = 40, W = 28, H = 44, LIVES = 3, SAW_R = 18;
    /** Platforms: {x, top, width} in tiles. */
    private static final int[][][] HAND_PLATFORMS = {
        {{0,3,8},{11,3,7},{21,4,6},{30,3,9},{42,4,5},{50,3,8}},
        {{0,3,6},{9,4,4},{16,5,3},{22,3,8},{33,4,3},{39,5,3},{45,3,9},{57,4,6}},
        {{0,3,5},{8,4,3},{14,5,2},{19,4,3},{25,4,7},{35,4,2},{40,3,3},{46,4,6},{55,5,2},{60,4,3},{66,3,7}}
    };
    /** Spikes: {tile x, tile top}, each one tile wide. */
    private static final int[][][] HAND_SPIKES = {
        {{14,3},{34,3},{35,3}},
        {{25,3},{26,3},{49,3},{51,3},{60,4}},
        {{28,4},{29,4},{49,4},{61,4},{69,3}}
    };
    /** Saws: {tile x, centre height, swing} in tile, pixels, pixels. */
    private static final int[][][] HAND_SAWS = {
        {{24,240,50},{46,240,60}},
        {{19,260,70},{36,230,80},{54,200,90}},
        {{11,240,80},{22,240,80},{38,220,90},{52,250,90},{64,210,90}}
    };
    public static final int COUNT = 53;
    public static final int[][][] PLATFORMS = new int[COUNT][][], SPIKES = new int[COUNT][][], SAWS = new int[COUNT][][];
    /** Layout variant for each generated level, chosen so that every level can be finished. */
    static final int[] VARIANT = new int[50];
    static {
        for (int i = 0; i < 3; i++) { PLATFORMS[i] = HAND_PLATFORMS[i]; SPIKES[i] = HAND_SPIKES[i]; SAWS[i] = HAND_SAWS[i]; }
        for (int i = 3; i < COUNT; i++) generate(i, VARIANT[i - 3]);
    }

    static void generate(int level, int variant) {
        java.util.Random r = new java.util.Random(level * 1000L + variant);
        float d = (level - 3) / 49f;                       // 0 = easiest, 1 = hardest
        int n = 6 + Math.round(d * 6);
        int[][] plat = new int[n][];
        java.util.List<int[]> spikes = new java.util.ArrayList<>(), saws = new java.util.ArrayList<>();
        plat[0] = new int[]{0, 3, 6};
        for (int i = 1; i < n; i++) {
            int[] last = plat[i - 1];
            int end = last[0] + last[2];
            int top = Math.max(2, Math.min(6, last[1] + r.nextInt(3) - 1));
            int gap = 2 + (r.nextFloat() < d ? 1 : 0) + (r.nextFloat() < d * 0.5f ? 1 : 0);
            if (top > last[1]) gap = Math.min(gap, 3);
            int width = i == n - 1 ? 6 : Math.max(2, 5 - Math.round(d * 3) + r.nextInt(2));
            plat[i] = new int[]{end + gap, top, width};
            if (i < n - 1 && width >= 4 && r.nextFloat() < 0.4f + 0.6f * d) spikes.add(new int[]{end + gap + width / 2, top});
            if (r.nextFloat() < 0.15f + 0.7f * d) saws.add(new int[]{end + gap / 2, 220 + r.nextInt(50), 60 + r.nextInt(40)});
        }
        PLATFORMS[level] = plat;
        SPIKES[level] = spikes.toArray(new int[0][]);
        SAWS[level] = saws.toArray(new int[0][]);
    }

    public int level, lives, deaths;
    public float x, y, vy, time, goalX;
    public boolean grounded, facingRight = true;
    float coyote, buffer;
    boolean jumpWasHeld;

    public void load(int l) {
        level = l; lives = LIVES;
        int[][] p = PLATFORMS[l]; int[] last = p[p.length - 1];
        goalX = (last[0] + last[2] - 2) * TILE;
        respawn();
    }

    public void respawn() { x = 2 * TILE; y = PLATFORMS[level][0][1] * TILE; vy = 0; time = 0; grounded = true; buffer = coyote = 0; }

    /** A wall of dark energy that chases the runner from the left. */
    public float rift() { return -280 + time * (60 + 40f * level / COUNT); }

    public float sawY(int[] s) { return s[1] + s[2] * (float) Math.sin(time * (level < 3 ? 1.8f + level * 0.4f : 2f + 2f * (level - 3) / 49f) + s[0]); }

    /** Advances one frame. Returns 1 at the goal flag, -1 when the runner dies, else 0. */
    public int step(float dt, boolean left, boolean right, boolean jump) {
        time += dt;
        float dx = ((right ? 1 : 0) - (left ? 1 : 0)) * 220 * dt;
        if (dx != 0) facingRight = dx > 0;
        x = Math.max(0, x + dx);
        for (int[] p : PLATFORMS[level]) {
            float l = p[0] * TILE, r = l + p[2] * TILE;
            if (x + W > l && x < r && y < p[1] * TILE - 1) x = dx > 0 ? l - W : r;
        }
        coyote = grounded ? 0.12f : coyote - dt;
        buffer = jump && !jumpWasHeld ? 0.15f : buffer - dt;
        jumpWasHeld = jump;
        if (buffer > 0 && coyote > 0) { vy = 520; buffer = 0; coyote = 0; }
        vy -= 1300 * dt;
        float oldY = y;
        y += vy * dt;
        grounded = false;
        for (int[] p : PLATFORMS[level]) {
            float l = p[0] * TILE, r = l + p[2] * TILE, top = p[1] * TILE;
            if (x + W > l && x < r && oldY >= top - 1 && y <= top) { y = top; vy = 0; grounded = true; }
        }
        boolean hit = y < -60 || x + W < rift();
        for (int[] s : SPIKES[level])
            hit |= x + W > s[0] * TILE + 8 && x < s[0] * TILE + 32 && y < s[1] * TILE + 16 && y + H > s[1] * TILE;
        for (int[] s : SAWS[level]) {
            float cx = s[0] * TILE, cy = sawY(s);
            float ax = cx - Math.max(x, Math.min(cx, x + W)), ay = cy - Math.max(y, Math.min(cy, y + H));
            hit |= ax * ax + ay * ay < (SAW_R - 3) * (SAW_R - 3);
        }
        if (hit) { lives--; deaths++; return -1; }
        return grounded && x >= goalX ? 1 : 0;
    }
}
