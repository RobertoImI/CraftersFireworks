package com.crafterscr.fireworks.client.gui;

import com.crafterscr.fireworks.firework.animation.Burst;
import java.util.function.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Controles propios del diseñador. */
public final class Ui {
    public static final int PANEL = 0xF0141A2E, ROW = 0xFF222B47, ROW_HOVER = 0xFF2E3A60, LINE = 0xFF3A4773, TEXT = 0xFFE8ECFF, DIM = 0xFF98A3C7,
            ACCENT = 0xFFFFC24A, ACCENT_DARK = 0xFFE08A1E;

    private Ui() { }

    public static Font font() { return Minecraft.getInstance().font; }

    public static void box(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        // Rectángulo con esquinas suavizadas
        g.fill(x + 1, y, x + w - 1, y + h, border);
        g.fill(x, y + 1, x + w, y + h - 1, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    public static void fit(GuiGraphics g, Component text, int cx, int cy, int max, int color) {
        int w = font().width(text);
        float s = w > max ? Math.max(.5f, max / (float) w) : 1f;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font(), text, -w / 2, -4, color, false);
        g.pose().popPose();
    }

    public static final class Btn extends AbstractButton {
        private final Runnable action;
        private final BooleanSupplier on;
        private final boolean primary;

        public Btn(int x, int y, int w, int h, Component label, boolean primary, BooleanSupplier on, Runnable action) {
            super(x, y, w, h, label);
            this.action = action; this.on = on; this.primary = primary;
        }

        @Override
        public void onPress() { action.run(); }

        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean sel = on != null && on.getAsBoolean(), hover = active && isHoveredOrFocused();
            int fill = !active ? 0xFF1A2036 : primary ? (hover ? 0xFFFFD27A : ACCENT) : sel ? 0xFF4A3A1C : hover ? ROW_HOVER : ROW;
            int border = !active ? 0xFF2A3350 : primary ? ACCENT_DARK : sel ? ACCENT : hover ? 0xFF6F80BF : LINE;
            box(g, getX(), getY(), width, height, fill, border);
            fit(g, getMessage(), getX() + width / 2, getY() + height / 2, width - 6, !active ? 0xFF5E688A : primary ? 0xFF2A1A05 : sel ? ACCENT : TEXT);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** Selector con flechas: mitad izquierda retrocede, mitad derecha avanza. */
    public static final class Cycle extends AbstractWidget {
        private final Component label;
        private final int count;
        private final IntSupplier get;
        private final IntConsumer set;
        private final IntFunction<Component> name;

        public Cycle(int x, int y, int w, int h, Component label, int count, IntSupplier get, IntConsumer set, IntFunction<Component> name) {
            super(x, y, w, h, label);
            this.label = label; this.count = count; this.get = get; this.set = set; this.name = name;
        }

        @Override
        public void onClick(double mx, double my) {
            int d = mx < getX() + width / 2.0 ? -1 : 1;
            set.accept((get.getAsInt() + d + count) % count);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean hover = active && isHovered(), left = mx < getX() + width / 2;
            box(g, getX(), getY(), width, height, active ? ROW : 0xFF1A2036, hover ? 0xFF6F80BF : active ? LINE : 0xFF2A3350);
            int cy = getY() + height / 2;
            g.drawString(font(), "<", getX() + 5, cy - 4, hover && left ? ACCENT : DIM, false);
            g.drawString(font(), ">", getX() + width - 10, cy - 4, hover && !left ? ACCENT : DIM, false);
            fit(g, Component.empty().append(label).append(": ").append(name.apply(get.getAsInt())), getX() + width / 2, cy, width - 28, active ? TEXT : 0xFF5E688A);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    public static final class Slide extends AbstractSliderButton {
        private final int min, max;
        private final IntConsumer set;
        private final IntFunction<Component> text;

        public Slide(int x, int y, int w, int h, int min, int max, int now, IntConsumer set, IntFunction<Component> text) {
            super(x, y, w, h, text.apply(now), (now - min) / (double) (max - min));
            this.min = min; this.max = max; this.set = set; this.text = text;
        }

        private int current() { return (int) Math.round(min + value * (max - min)); }

        @Override
        protected void updateMessage() { setMessage(text.apply(current())); }

        @Override
        protected void applyValue() { set.accept(current()); }

        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean hover = isHoveredOrFocused();
            box(g, getX(), getY(), width, height, ROW, hover ? 0xFF6F80BF : LINE);
            int w = (int) ((width - 6) * value);
            g.fill(getX() + 1, getY() + 1, getX() + 2 + w, getY() + height - 1, 0xFF5B4420);
            g.fill(getX() + 1 + w, getY() + 1, getX() + 5 + w, getY() + height - 1, hover ? 0xFFFFE0A0 : ACCENT);
            fit(g, getMessage(), getX() + width / 2, getY() + height / 2, width - 10, TEXT);
        }
    }

    /** Cuadro de saturación y brillo con barra de tono. */
    public static final class Picker extends AbstractWidget {
        private final IntSupplier get;
        private final IntConsumer set;
        private float h, s, v;
        private int last = -1;
        private boolean onHue;

        public Picker(int x, int y, int w, int hgt, IntSupplier get, IntConsumer set) {
            super(x, y, w, hgt, Component.empty());
            this.get = get; this.set = set;
        }

        private int hueX() { return getX() + width - 14; }

        private void sync() {
            int c = get.getAsInt();
            if (c == last) return;
            float[] a = Burst.toHsv(c);
            if (a[1] > 0 && a[2] > 0) h = a[0];
            s = a[1]; v = a[2]; last = c;
        }

        private void pick(double mx, double my) {
            float y = (float) Math.max(0, Math.min(1, (my - getY()) / (height - 1)));
            if (onHue) h = Math.min(.999f, y);
            else {
                s = (float) Math.max(0, Math.min(1, (mx - getX()) / (hueX() - getX() - 5)));
                v = 1 - y;
            }
            last = Burst.hsv(h, s, v);
            set.accept(last);
        }

        @Override
        public void onClick(double mx, double my) { sync(); onHue = mx >= hueX() - 2; pick(mx, my); }

        @Override
        protected void onDrag(double mx, double my, double dx, double dy) { pick(mx, my); }

        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            sync();
            int w = hueX() - 4 - getX();
            for (int i = 0; i < w; i++)
                g.fillGradient(getX() + i, getY(), getX() + i + 1, getY() + height, 0xFF000000 | Burst.hsv(h, i / (float) (w - 1), 1), 0xFF000000);
            for (int i = 0; i < height; i++)
                g.fill(hueX(), getY() + i, getX() + width, getY() + i + 1, 0xFF000000 | Burst.hsv(i / (float) height, 1, 1));
            int px = getX() + Math.round(s * (w - 1)), py = getY() + Math.round((1 - v) * (height - 1)), hy = getY() + Math.round(h * (height - 1));
            g.renderOutline(px - 3, py - 3, 7, 7, 0xFF000000);
            g.renderOutline(px - 2, py - 2, 5, 5, 0xFFFFFFFF);
            g.renderOutline(hueX() - 2, hy - 2, 18, 4, 0xFFFFFFFF);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) { }
    }

    public static final class Swatch extends AbstractWidget {
        /** Marca los colores elegidos con un punto, para selección múltiple. */
        public boolean mark;
        /** Dibuja una X, para el borrador. */
        public boolean cross;
        private final IntSupplier color;
        private final BooleanSupplier on;
        private final Runnable action;

        public Swatch(int x, int y, int w, int h, IntSupplier color, BooleanSupplier on, Runnable action) {
            super(x, y, w, h, Component.empty());
            this.color = color; this.on = on; this.action = action;
        }

        @Override
        public void onClick(double mx, double my) { action.run(); }

        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            box(g, getX(), getY(), width, height, 0xFF000000 | color.getAsInt(), on.getAsBoolean() ? 0xFFFFFFFF : isHovered() ? ACCENT : 0xFF0A0E1C);
            if (cross) fit(g, Component.literal("✕"), getX() + width / 2, getY() + height / 2, width, DIM);
            if (mark && on.getAsBoolean()) box(g, getX() + width / 2 - 3, getY() + height / 2 - 3, 6, 6, 0xFFFFFFFF, 0xFF000000);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) { }
    }
}
