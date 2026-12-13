package com.realityshift.game;

import com.badlogic.gdx.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.*;
import com.badlogic.gdx.utils.viewport.FitViewport;

public class Main extends ApplicationAdapter {
    private static final int T = World.TILE;
    // sky top, sky horizon, far ridge, near ridge, per level
    private static final String[][] SKY = {
        {"1b1440","ff7a59","7a3b6c","45275a"}, {"071c33","35b6a6","1d6173","123e55"}, {"170720","c2334d","5c1a45","34102f"}};
    private final World world = new World();
    private final float[][] bits = new float[160][6];   // x, y, vx, vy, life, gold
    private GestureBridge gestures;
    private ShapeRenderer g;
    private SpriteBatch batch;
    private BitmapFont font;
    private FitViewport view;
    private int state;                                   // 0 title, 1 playing, 2 over, 3 won
    private float clock, total, shake, cam;
    private int next;
    private boolean jumpBefore = true, airborne;
    private final java.util.List<float[]> gems = new java.util.ArrayList<>();   // x, y
    private int collected;
    private boolean started;
    private Texture picture;
    private byte[] shown;

    @Override public void create() {
        gestures = new GestureBridge(5005);
        g = new ShapeRenderer();
        batch = new SpriteBatch();
        font = new BitmapFont();
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        view = new FitViewport(1040, 480);
        Gdx.graphics.setWindowedMode(1300, 600);
        gestures.startCamera();
    }

    private void burst(float x, float y, int n, boolean gold) {
        for (int i = 0; i < n; i++) {
            float[] b = bits[next = (next + 1) % bits.length];
            b[0] = x; b[1] = y; b[2] = MathUtils.random(-160f, 160f); b[3] = MathUtils.random(-40f, 220f);
            b[4] = MathUtils.random(0.3f, 0.8f); b[5] = gold ? 1 : 0;
        }
    }

    private void update(float dt, boolean left, boolean right, boolean jump) {
        boolean pressed = jump && !jumpBefore;
        jumpBefore = jump;
        if (state != 1) {
            if (pressed) {
                int from = state == 3 ? 0 : state == 2 ? world.level : saved();
                state = 1; total = 0; collected = 0; world.deaths = 0; world.load(from); placeGems(); started = false;
            }
            return;
        }
        total += dt;
        started |= left || right || jump;                 // the level waits for your first move
        int result = started ? world.step(dt, left, right, jump) : 0;
        for (java.util.Iterator<float[]> it = gems.iterator(); it.hasNext(); ) {
            float[] gem = it.next();
            if (Math.abs(gem[0] - world.x - 14) < 26 && Math.abs(gem[1] - world.y - 22) < 34) {
                it.remove();
                burst(gem[0], gem[1], 12, true);
                collected++;
            }
        }
        if (world.grounded && airborne) burst(world.x + 14, world.y, 8, false);
        airborne = !world.grounded;
        if (result == -1) {
            burst(world.x + 14, Math.max(world.y, 10) + 22, 40, false);
            shake = 0.35f;
            world.respawn();
            started = false;
        } else if (result == 1) {
            burst(world.x + 14, world.y + 40, 60, true);
            if (world.level + 1 < World.COUNT) { save(world.level + 1); world.load(world.level + 1); placeGems(); started = false; }
            else { save(0); state = 3; }
        }
    }

    private void placeGems() {
        gems.clear();
        int[][] p = World.PLATFORMS[world.level];
        for (int i = 1; i < p.length; i++) {
            float end = (p[i - 1][0] + p[i - 1][2]) * T, start = p[i][0] * T;
            gems.add(new float[]{(end + start) / 2, Math.max(p[i - 1][1], p[i][1]) * T + 75});
            gems.add(new float[]{start + p[i][2] * T / 2f, p[i][1] * T + 30});
        }
    }

    private int saved() { return Gdx.app.getPreferences("elemental").getInteger("level", 0); }

    private void save(int level) {
        Preferences p = Gdx.app.getPreferences("elemental");
        p.putInteger("level", level);
        p.flush();
    }

    @Override public void render() {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 1 / 30f);
        clock += dt;
        update(dt, gestures.held("LEFT"), gestures.held("RIGHT"), gestures.held("JUMP"));
        String[] sky = SKY[world.level % SKY.length];
        cam = state == 0 ? clock * 30 : Math.max(0, world.x - 280);
        shake = Math.max(0, shake - dt);

        ScreenUtils.clear(0, 0, 0, 1);
        view.apply(true);
        view.getCamera().position.set(520 + MathUtils.random(-1f, 1f) * shake * 24, 240 + MathUtils.random(-1f, 1f) * shake * 24, 0);
        view.getCamera().update();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        g.setProjectionMatrix(view.getCamera().combined);
        g.begin(ShapeRenderer.ShapeType.Filled);
        Color top = Color.valueOf(sky[0]), low = Color.valueOf(sky[1]);
        g.rect(-20, -20, 840, 520, low, low, top, top);
        g.setColor(1, 0.9f, 0.7f, 0.12f); g.circle(600, 270, 110);
        g.setColor(1, 0.92f, 0.75f, 0.9f); g.circle(600, 270, 64);
        ridge(Color.valueOf(sky[2]), 0.2f, 210, 90, 190);
        ridge(Color.valueOf(sky[3]), 0.45f, 130, 70, 130);
        for (int i = 0; i < 36; i++) {                    // drifting embers
            float x = ((i * 137 - clock * (12 + i % 5 * 9) - cam * 0.6f) % 820 + 820) % 820;
            g.setColor(1, 0.85f, 0.55f, 0.5f); g.circle(x, (i * 83 + MathUtils.sin(clock + i) * 14) % 480, 1 + i % 3 * 0.6f);
        }
        if (state == 1) drawLevel(Color.valueOf(sky[1]));
        else drawRunner(386, 150 + MathUtils.sin(clock * 2) * 6, true);
        for (float[] b : bits) if (b[4] > 0) {
            b[4] -= dt; b[3] -= 500 * dt; b[0] += b[2] * dt; b[1] += b[3] * dt;
            g.setColor(1, b[5] == 1 ? 0.82f : 0.45f, b[5] == 1 ? 0.3f : 0.4f, Math.max(0, b[4]));
            g.rect(b[0] - cam, b[1], 5, 5);
        }
        g.end();

        batch.setProjectionMatrix(view.getCamera().combined);
        batch.begin();
        if (state == 1) {
            text("Level " + (world.level + 1) + " of " + World.PLATFORMS.length, 1.3f, 462, Align.center);
            text((int) total + " s      " + collected + " gems      " + world.deaths + " falls", 1.2f, 438, Align.center);
        } else {
            text(state == 0 ? "Elemental Adventure" : "You crossed the rift", 3f, 420, Align.center);
            text(state == 3 ? (int) total + " seconds, " + world.deaths + " falls" : "Outrun the rift and collect the gems.", 1.3f, 340, Align.center);
            text(state == 0 ? "Make a fist to start level " + (saved() + 1) : "Make a fist to play again", 1.6f, 80, Align.center);
        }
        batch.end();
        drawPanel();
    }

    /** Side panel with the live camera and the current hand shape. */
    private void drawPanel() {
        byte[] data = gestures.frame;
        if (data != null && data != shown) {
            shown = data;
            try {
                Pixmap pix = new Pixmap(data, 0, data.length);
                if (picture != null) picture.dispose();
                picture = new Texture(pix);
                pix.dispose();
            } catch (GdxRuntimeException ignored) { }
        }
        view.getCamera().position.set(520, 240, 0);
        view.getCamera().update();
        boolean fist = gestures.held("JUMP"), palm = !fist && gestures.held("RIGHT"), thumb = gestures.held("STOP");
        g.setProjectionMatrix(view.getCamera().combined);
        g.begin(ShapeRenderer.ShapeType.Filled);
        g.setColor(Color.valueOf("120c24")); g.rect(800, 0, 240, 480);
        g.setColor(Color.valueOf(fist ? "ff9f45" : palm ? "35e0c2" : "453a66")); g.rect(806, 286, 228, 174);
        g.setColor(Color.BLACK); g.rect(808, 288, 224, 170);
        g.setColor(Color.valueOf(palm ? "35e0c2" : "2a2048")); g.rect(808, 180, 224, 52);
        g.setColor(Color.valueOf(fist ? "ff9f45" : "2a2048")); g.rect(808, 118, 224, 52);
        g.setColor(Color.valueOf(thumb ? "c2334d" : "2a2048")); g.rect(808, 56, 224, 52);
        g.end();
        batch.setProjectionMatrix(view.getCamera().combined);
        batch.begin();
        font.getData().setScale(1.3f);
        font.setColor(1, 0.97f, 0.9f, 1);
        if (picture != null) batch.draw(picture, 808, 289, 224, 168);
        else font.draw(batch, "Starting camera...", 808, 380, 224, Align.center, false);
        font.draw(batch, "Open palm: run", 808, 213, 224, Align.center, false);
        font.draw(batch, "Fist: jump", 808, 151, 224, Align.center, false);
        font.draw(batch, "Thumbs up: stop", 808, 89, 224, Align.center, false);
        batch.end();
    }

    private void text(String s, float size, float y, int align) {
        font.getData().setScale(size);
        font.setColor(0, 0, 0, 0.5f); font.draw(batch, s, 3, y - 3, 800, align, false);
        font.setColor(1, 0.97f, 0.9f, 1); font.draw(batch, s, 0, y, 800, align, false);
    }

    private void ridge(Color c, float depth, float base, float height, float gap) {
        g.setColor(c);
        float off = -(cam * depth % gap);
        int first = (int) (cam * depth / gap);
        for (int i = -1; i < 800 / gap + 2; i++) {
            float x = off + i * gap, peak = base + height * Math.abs(MathUtils.sin((i + first) * 2.3f));
            g.rect(x, -20, gap + 1, base * 0.6f + 20);
            g.triangle(x - gap * 0.4f, base * 0.6f, x + gap * 0.5f, peak, x + gap * 1.4f, base * 0.6f);
        }
    }

    private void drawLevel(Color rim) {
        for (int[] p : World.PLATFORMS[world.level]) {
            float x = p[0] * T - cam, w = p[2] * T, top = p[1] * T;
            g.setColor(0.09f, 0.06f, 0.13f, 1); g.rect(x, -20, w, top + 20);
            g.setColor(0.17f, 0.12f, 0.22f, 1);
            for (float by = top - 36; by > 0; by -= 30)
                for (float bx = 6; bx < w - 20; bx += 40) g.rect(x + bx, by, 28, 18);
            g.setColor(rim); g.rect(x, top - 6, w, 6);
        }
        g.setColor(0.93f, 0.93f, 1, 1);
        for (int[] s : World.SPIKES[world.level]) for (int i = 0; i < 3; i++) {
            float x = s[0] * T - cam + i * 13.3f, y = s[1] * T;
            g.triangle(x, y, x + 6.6f, y + 20, x + 13.3f, y);
        }
        for (int[] s : World.SAWS[world.level]) {
            float x = s[0] * T - cam, y = world.sawY(s);
            g.setColor(1, 1, 1, 0.15f); g.rect(x - 1, y, 2, 500);
            g.setColor(0.95f, 0.3f, 0.35f, 1);
            for (int i = 0; i < 8; i++) {
                float a = clock * 8 + i * MathUtils.PI / 4;
                g.triangle(x + MathUtils.cos(a) * 25, y + MathUtils.sin(a) * 25,
                        x + MathUtils.cos(a + 0.5f) * 15, y + MathUtils.sin(a + 0.5f) * 15,
                        x + MathUtils.cos(a - 0.5f) * 15, y + MathUtils.sin(a - 0.5f) * 15);
            }
            g.circle(x, y, 17);
            g.setColor(0.2f, 0.08f, 0.15f, 1); g.circle(x, y, 6);
        }
        int[][] p = World.PLATFORMS[world.level];
        float gx = world.goalX - cam + 14, gy = p[p.length - 1][1] * T;
        g.setColor(1, 0.82f, 0.4f, 0.18f + 0.08f * MathUtils.sin(clock * 4)); g.circle(gx, gy + 40, 46);
        g.setColor(1, 0.82f, 0.4f, 1); g.ellipse(gx - 18, gy, 36, 78);
        g.setColor(1, 0.97f, 0.85f, 1); g.ellipse(gx - 10, gy + 8, 20, 60);
        for (float[] gem : gems) {
            float x = gem[0] - cam, y = gem[1] + MathUtils.sin(clock * 4 + gem[0]) * 4;
            g.setColor(1, 0.82f, 0.3f, 0.25f); g.circle(x, y, 14);
            g.setColor(1, 0.85f, 0.4f, 1); g.circle(x, y, 8, 4);
        }
        drawRunner(world.x - cam, world.y, world.facingRight);
        float edge = world.rift() - cam;
        if (edge > -20) {
            g.setColor(0.45f, 0.1f, 0.65f, 0.75f); g.rect(-20, -20, edge + 20, 520);
            g.setColor(0.9f, 0.4f, 1, 0.9f);
            for (int y = 0; y < 480; y += 24) g.triangle(edge, y, edge + 14 + MathUtils.sin(clock * 9 + y) * 8, y + 12, edge, y + 24);
        }
    }

    /** Original wind runner: hooded, with a trailing scarf. */
    private void drawRunner(float x, float y, boolean right) {
        int d = right ? 1 : -1;
        float cx = x + 14, step = world.grounded && state == 1 ? MathUtils.sin(world.x * 0.12f) * 6 : 3;
        g.setColor(0.21f, 0.88f, 0.76f, 1);
        for (int i = 0; i < 7; i++)
            g.circle(cx - d * (8 + i * 6), y + 29 + MathUtils.sin(clock * 10 - i) * i * 0.8f, 5 - i * 0.5f);
        g.setColor(0.08f, 0.05f, 0.12f, 1);
        g.rectLine(cx - 4, y + 14, cx - 4 - step, y, 6);
        g.rectLine(cx + 4, y + 14, cx + 4 + step, y, 6);
        g.setColor(0.95f, 0.93f, 0.88f, 1);
        g.triangle(cx - 14, y + 11, cx + 14, y + 11, cx, y + 38);
        g.circle(cx, y + 34, 11);
        g.setColor(0.08f, 0.05f, 0.12f, 1); g.circle(cx + d * 4, y + 33, 7);
        g.setColor(1, 0.82f, 0.4f, 1); g.circle(cx + d * 6, y + 34, 2);
    }

    @Override public void resize(int w, int h) { view.update(w, h, true); }

    @Override public void dispose() { gestures.close(); if (picture != null) picture.dispose(); g.dispose(); batch.dispose(); font.dispose(); }
}
