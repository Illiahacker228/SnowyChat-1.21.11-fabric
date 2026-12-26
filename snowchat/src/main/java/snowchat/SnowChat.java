package snowchat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;

public class SnowChat implements ClientModInitializer {
    private static final float GRAVITY = 600, BREAK_SPEED = 230, MAX_R = 24;
    private static final int WHITE = 0xFFE9EDF0, SHADE = 0xFFC3CDD6, DARK = 0xFF26262B, ORANGE = 0xFFD9653B, BROWN = 0xFF8A5A36;

    private static class Flake { float x, y, speed, phase, size; }
    private static class Ball { float x, y, r, vx, vy; }
    private static class Bit { float x, y, vx, vy, area; }

    private final Random random = new Random();
    private final List<Flake> flakes = new ArrayList<>();
    private final List<Ball> balls = new ArrayList<>();
    private final List<Bit> bits = new ArrayList<>();
    private float[] snow = new float[0];
    private Ball held;
    private float mouseX, mouseY, scale = 1;
    private int width, height;
    private long lastTime;

    @Override
    public void onInitializeClient() {
        Config.load();
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof ChatScreen)) return;
            width = w;
            height = h;
            boolean fresh = snow.length == 0 || flakes.isEmpty();
            snow = Arrays.copyOf(snow, w);
            if (fresh) {
                for (int i = 2; i < w - 2; i++) snow[i] = Math.max(snow[i], Config.strength.start);
            }
            held = null;
            builtAt = 0;
            spanCount = 0;
            lastTime = System.nanoTime();

            ScreenEvents.afterRender(screen).register((s, g, mx, my, delta) -> {
                long now = System.nanoTime();
                float dt = Math.min(0.05F, (now - lastTime) / 1_000_000_000F);
                lastTime = now;
                if (dt <= 0) return;
                drag(mx, my, dt);
                update(dt);
                draw(g);
            });
            ScreenMouseEvents.allowMouseClick(screen).register((s, e) ->
                    !click((float) e.x(), (float) e.y(), e.button()));
            ScreenMouseEvents.afterMouseRelease(screen).register((s, e, consumed) -> {
                if (e.button() == 0) held = null;   // скорость остаётся: получается бросок
                return consumed;
            });
            ScreenEvents.remove(screen).register(s -> {
                balls.clear();
                bits.clear();
                flakes.clear();
                Arrays.fill(snow, 0);
                held = null;
            });
        });
    }

    private int floor() { return height - 14; }

    private float ground(float x) {
        int i = Math.max(0, Math.min(width - 1, (int) x));
        return floor() - snow[i];
    }

    private void addSnow(float x, float area) {
        for (int i = -4; i <= 4; i++) {
            int j = (int) x + i;
            if (j >= 2 && j < width - 2) {
                snow[j] = Math.min(Config.strength.maxSnow * 2, snow[j] + area * (5 - Math.abs(i)) / 25F);
            }
        }
    }

    /** Забирает снег вокруг x и возвращает, сколько забрали. */
    private float take(float x, float radius, float amount) {
        float taken = 0;
        for (int i = (int) (x - radius); i <= x + radius; i++) {
            if (i < 0 || i >= width) continue;
            float t = Math.min(snow[i], amount);
            snow[i] -= t;
            taken += t;
        }
        return taken;
    }

    private void grow(Ball b, float area) {
        b.r = Math.min(MAX_R, (float) Math.sqrt(b.r * b.r + area / Math.PI));
    }

    private boolean click(float x, float y, int button) {
        Ball hit = null;
        for (Ball b : balls) {
            if (Math.hypot(x - b.x, y - b.y) <= b.r + 2) hit = b;
        }
        if (button == 1 && hit != null) {
            balls.remove(hit);
            shatter(hit);
            return true;
        }
        if (button != 0) return false;
        if (hit == null) {
            if (x < 2 || x >= width - 2 || y >= floor() || y < ground(x) - 6
                    || snow[(int) x] < 1 || balls.size() >= 24) return false;
            hit = new Ball();
            hit.x = x;
            hit.y = y;
            hit.r = 3;
            grow(hit, take(x, 7, 5));
            balls.add(hit);
        }
        held = hit;
        held.vx = held.vy = 0;
        mouseX = x;
        mouseY = y;
        return true;
    }

    private void drag(float mx, float my, float dt) {
        if (held == null) return;
        float dx = mx - mouseX, dy = my - mouseY;
        mouseX = mx;
        mouseY = my;
        held.vx = Math.max(-500, Math.min(500, held.vx * 0.6F + dx / dt * 0.4F));
        held.vy = Math.max(-500, Math.min(500, held.vy * 0.6F + dy / dt * 0.4F));
        held.x = mx;
        held.y = Math.min(my, floor() - held.r * 0.75F);
        if (held.y + held.r > ground(held.x) && dx != 0) {
            grow(held, take(held.x, held.r * 0.7F, Math.min(2, Math.abs(dx) * 0.15F)));
        }
    }

    private void shatter(Ball b) {
        int n = Math.max(1, Math.min(8 + (int) b.r / 2, 60 - bits.size()));
        for (int i = 0; i < n; i++) {
            Bit p = new Bit();
            p.x = b.x + (random.nextFloat() - 0.5F) * b.r;
            p.y = b.y + (random.nextFloat() - 0.5F) * b.r;
            p.vx = b.vx * 0.2F + (random.nextFloat() - 0.5F) * 160;
            p.vy = -random.nextFloat() * 140;
            p.area = (float) Math.PI * b.r * b.r / n;
            bits.add(p);
        }
    }

    private void spawn(Flake f, boolean anywhere) {
        f.x = random.nextFloat() * width;
        f.y = anywhere ? random.nextFloat() * floor() : -3;
        f.speed = 18 + random.nextFloat() * 30;
        f.phase = random.nextFloat() * 6.28F;
        f.size = 0.5F + random.nextFloat() * 1.3F;
    }

    private void update(float dt) {
        while (flakes.size() > Config.strength.flakes) flakes.remove(flakes.size() - 1);
        while (flakes.size() < Config.strength.flakes) {
            Flake f = new Flake();
            spawn(f, true);
            flakes.add(f);
        }
        for (Flake f : flakes) {
            f.phase += dt * 2;
            f.x += (float) Math.sin(f.phase) * 8 * dt;
            f.y += f.speed * dt;
            if (f.y >= ground(f.x)) {
                int x = (int) f.x;
                if (x >= 0 && x < width && snow[x] < Config.strength.maxSnow) addSnow(f.x, f.size * Config.strength.gain);
                spawn(f, false);
            }
        }

        settleTime += dt;
        if (settleTime >= 0.033F) {          // осыпание 30 раз в секунду
            settle(Math.min(0.1F, settleTime));
            settleTime = 0;
        }
        if (!bits.isEmpty() || !balls.isEmpty()) physics(dt);
    }

    private float settleTime;

    private void settle(float dt) {
        for (int i = 2; i < width - 3; i++) {
            float d = snow[i] - snow[i + 1];
            float move = d * Math.min(0.5F, dt * 3);
            if (Math.abs(d) > 0.8F) move = (d - Math.signum(d) * 0.8F) * 0.4F;
            snow[i] -= move;
            snow[i + 1] += move;
        }
    }

    private void physics(float dt) {
        for (int i = bits.size() - 1; i >= 0; i--) {
            Bit p = bits.get(i);
            p.vy += GRAVITY * dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            if (p.y >= ground(p.x)) {
                addSnow(p.x, p.area);
                bits.remove(i);
            }
        }

        balls.sort(Comparator.comparingDouble((Ball b) -> -b.y));
        List<Ball> broken = new ArrayList<>();
        for (Ball b : balls) {
            if (b == held) continue;
            b.vy += GRAVITY * dt;
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            if (b.x < b.r || b.x > width - b.r) {
                b.x = Math.max(b.r, Math.min(width - b.r, b.x));
                b.vx *= -0.5F;
            }

            float bottom = ground(b.x) + b.r * 0.2F;
            if (b.y + b.r >= bottom) {
                if (b.vy > BREAK_SPEED) {
                    broken.add(b);
                    continue;
                }
                b.y = bottom - b.r;
                b.vy = 0;
                // катится со склона и накручивает на себя снег
                float slope = (floor() - ground(b.x + b.r) - (floor() - ground(b.x - b.r))) / (2 * b.r);
                b.vx -= slope * 220 * dt;
                b.vx *= (float) Math.exp(-3 * dt);
                if (Math.abs(b.vx) > 6) grow(b, take(b.x, b.r * 0.7F, Math.abs(b.vx) * dt * 0.15F));
            }

            for (Ball o : balls) {
                if (o == b || o == held || o.y < b.y) continue;
                float dx = b.x - o.x, dy = b.y - o.y;
                float min = (b.r + o.r) * 0.85F;
                float dist = (float) Math.hypot(dx, dy);
                if (dist >= min) continue;
                if (b.vy > BREAK_SPEED) {
                    broken.add(b);
                    break;
                }
                if (Math.abs(dx) < min * 0.7F) {          // сверху: стоит на нём
                    b.y = o.y - (float) Math.sqrt(min * min - dx * dx);
                    b.x -= dx * Math.min(1, dt * 8);
                    b.vy = 0;
                    b.vx *= 0.8F;
                } else {                                  // сбоку: отталкиваются
                    float push = (min - dist) / 2 * Math.signum(dx);
                    b.x += push;
                    o.x -= push;
                    float v = b.vx;
                    b.vx = o.vx * 0.6F;
                    o.vx = v * 0.6F;
                }
            }
        }
        for (Ball b : broken) {
            balls.remove(b);
            shatter(b);
        }
    }

    // Всё рисуется в настоящих пикселях экрана, поэтому края гладкие.
    private void rect(GuiGraphics g, float x0, float y0, float x1, float y1, int color) {
        g.fill(Math.round(x0 * scale), Math.round(y0 * scale), Math.round(x1 * scale), Math.round(y1 * scale), color);
    }

    private void circle(GuiGraphics g, float cx, float cy, float r, int color) {
        int x = Math.round(cx * scale), y = Math.round(cy * scale);
        float pr = r * scale;
        int start = (int) -pr, last = -1;
        for (int dy = start; dy <= (int) pr + 1; dy++) {
            int w = dy > pr ? -1 : Math.round((float) Math.sqrt(Math.max(0, pr * pr - dy * dy)) / 2) * 2;
            if (dy == start) last = w;
            if (w != last) {
                g.fill(x - last, y + start, x + last, y + dy, color);
                start = dy;
                last = w;
            }
        }
    }

    // Форма сугроба пересчитывается 15 раз в секунду, а не каждый кадр.
    private int[] spans = new int[4096];   // по 4 числа: x0, y0, x1, y1
    private int[] heights = new int[0];
    private int spanCount;
    private long builtAt;

    private void buildSnow() {
        int bottom = Math.round(floor() * scale);
        int left = Math.round(2 * scale), right = Math.round((width - 2) * scale);
        spanCount = 0;
        if (right <= left) return;
        int columns = (right - left + 3) / 4;
        if (heights.length != columns) heights = new int[columns];
        int max = 0;
        for (int c = 0; c < columns; c++) {
            float x = (left + c * 4) / scale;
            int i = Math.min(width - 1, (int) x);
            float h = snow[i] * Math.max(0, Math.min(1, Math.min(x - 2, width - 2 - x) / 6));
            heights[c] = h > 0.05F ? (int) Math.ceil(h * scale / 3) * 3 : 0;
            max = Math.max(max, heights[c]);
        }
        for (int row = 0; row < max; row += 3) {
            int from = -1;
            for (int c = 0; c <= columns; c++) {
                boolean filled = c < columns && heights[c] > row;
                if (filled && from < 0) from = c;
                if (!filled && from >= 0) {
                    if (spanCount + 4 > spans.length) spans = Arrays.copyOf(spans, spans.length * 2);
                    spans[spanCount++] = left + from * 4;
                    spans[spanCount++] = bottom - row - 3;
                    spans[spanCount++] = Math.min(right, left + c * 4);
                    spans[spanCount++] = bottom - row;
                    from = -1;
                }
            }
        }
    }

    private void drawSnow(GuiGraphics g) {
        long now = System.nanoTime();
        if (now - builtAt > 66_000_000L) {
            builtAt = now;
            buildSnow();
        }
        for (int i = 0; i < spanCount; i += 4) {
            g.fill(spans[i], spans[i + 1], spans[i + 2], spans[i + 3], WHITE);
        }
    }

    private void draw(GuiGraphics g) {
        scale = (float) Minecraft.getInstance().getWindow().getGuiScale();
        g.pose().pushMatrix();
        g.pose().scale(1 / scale, 1 / scale);

        drawSnow(g);

        for (Ball b : balls) {
            circle(g, b.x, b.y, b.r, SHADE);
            circle(g, b.x - b.r * 0.08F, b.y - b.r * 0.08F, b.r * 0.9F, WHITE);
        }
        for (Ball b : balls) decorate(g, b);
        for (Bit p : bits) circle(g, p.x, p.y, 1.2F, WHITE);
        for (Flake f : flakes) {                       // снежинка = один квадратик
            float d = Math.max(0.7F, f.size);
            rect(g, f.x, f.y, f.x + d, f.y + d, 0xB4FFFFFF);
        }

        g.pose().popMatrix();
    }

    private boolean onTop(Ball upper, Ball lower) {
        return upper != lower && upper.y < lower.y && Math.abs(upper.x - lower.x) < lower.r * 0.7F
                && Math.hypot(upper.x - lower.x, upper.y - lower.y) <= (upper.r + lower.r) * 0.95F;
    }

    /** Если ком стоит на коме и сверху пусто, это голова снеговика. */
    private void decorate(GuiGraphics g, Ball head) {
        if (head == held || head.r < 4) return;
        Ball body = null;
        for (Ball o : balls) {
            if (o == held) continue;
            if (onTop(o, head)) return;
            if (onTop(head, o)) body = o;
        }
        if (body == null) return;
        float x = head.x, y = head.y, r = head.r;
        circle(g, x - r * 0.33F, y - r * 0.2F, r * 0.12F, DARK);
        circle(g, x + r * 0.33F, y - r * 0.2F, r * 0.12F, DARK);
        for (int i = 0; i < 6; i++) {                                   // морковка
            float h = r * 0.14F * (1 - i / 6F);
            rect(g, x + r * i * 0.13F, y + r * 0.1F - h, x + r * (i + 1) * 0.13F, y + r * 0.1F + h, ORANGE);
        }
        rect(g, x - r * 0.8F, y + r * 0.65F, x + r * 0.8F, y + r * 0.95F, ORANGE);   // шарф
        rect(g, x + r * 0.2F, y + r * 0.9F, x + r * 0.55F, y + r * 1.7F, ORANGE);

        // сколько комков в стопке под головой
        List<Ball> stack = new ArrayList<>();
        for (Ball current = head; stack.size() < balls.size(); ) {
            Ball next = null;
            for (Ball o : balls) {
                if (o != held && onTop(current, o)) next = o;
            }
            if (next == null) break;
            stack.add(next);
            current = next;
        }
        if (stack.size() < 2) return;              // нужно минимум 3 кома вместе с головой
        for (Ball part : stack) {
            for (int i = -1; i <= 1; i++) {
                circle(g, part.x, part.y + i * part.r * 0.35F, part.r * 0.1F, DARK);
            }
        }
        arm(g, body, -1);
        arm(g, body, 1);
    }

    /** Ручка-веточка: идёт вверх в сторону и раздваивается. */
    private void arm(GuiGraphics g, Ball b, int side) {
        float x = b.x + side * b.r * 0.9F, y = b.y;
        for (int i = 0; i <= 8; i++) {
            float ax = x + side * b.r * i * 0.11F, ay = y - b.r * i * 0.06F;
            rect(g, ax - 0.6F, ay - 0.6F, ax + 0.6F, ay + 0.6F, BROWN);
            if (i > 5) rect(g, ax - 0.5F, ay - (i - 5) * b.r * 0.13F - 0.5F,
                    ax + 0.5F, ay - (i - 5) * b.r * 0.13F + 0.5F, BROWN);
        }
    }
}
