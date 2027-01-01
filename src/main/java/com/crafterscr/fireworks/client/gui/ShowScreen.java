package com.crafterscr.fireworks.client.gui;

import com.crafterscr.fireworks.client.library.Library;
import com.crafterscr.fireworks.client.render.CreeperFace;
import com.crafterscr.fireworks.client.render.Sky;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import com.crafterscr.fireworks.firework.Show;
import com.crafterscr.fireworks.firework.animation.Anim;
import com.crafterscr.fireworks.network.SaveShowPayload;
import com.crafterscr.fireworks.storage.DesignData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Programa de la caja: lista de pasos a la derecha, ensayo del espectáculo a la izquierda. */
public class ShowScreen extends Screen {
    private static final int ROW_H = 15;
    private static final int[] TIMERS = {0, 5, 10, 15, 30, 60, 120, 300, 600};

    private final BlockPos pos;
    private final List<Show.Step> steps;
    private boolean loop, running, playing, sent;
    private int selected, scroll, timer;
    private long start;
    private final Map<Object, Anim> cache = new HashMap<>();
    private int panelX, panelW, viewX, viewY, viewW, viewH, listTop, rows;

    private ShowScreen(BlockPos pos, Show show, boolean running) {
        super(Component.translatable("crafters_fireworks.show.title"));
        this.pos = pos;
        this.steps = new ArrayList<>(show.steps());
        this.loop = show.loop();
        setTimer(show.timer());
        this.running = running;
    }

    private void setTimer(int seconds) {
        for (int i = 0; i < TIMERS.length; i++) if (TIMERS[i] <= seconds) timer = i;
    }

    /** Cambia todo el programa por uno guardado y lo ensaya. */
    private void load(Show s) {
        steps.clear();
        steps.addAll(s.steps());
        loop = s.loop();
        setTimer(s.timer());
        selected = scroll = 0;
        playing = true;
        start = Util.getMillis();
    }

    public static void open(BlockPos pos, Show show, boolean running) {
        CreeperFace.load();
        Minecraft.getInstance().setScreen(new ShowScreen(pos, show, running));
    }

    private static Component tr(String key, Object... args) { return Component.translatable("crafters_fireworks." + key, args); }

    private Show show() { return new Show(steps, loop, TIMERS[timer]); }

    private void send(int action) {
        if (DesignData.packShow(show()).length > DesignData.MAX_SHOW_BYTES) {
            // No cabe en un paquete: se guarda en la computadora para no perder el trabajo
            try {
                Library.save(new Library.Entry(Library.freeName(true, tr("lib.my_show").getString()), show()));
            } catch (java.io.IOException ignored) { /* el aviso de abajo ya explica que no se envió */ }
            minecraft.player.displayClientMessage(tr("show.too_big"), false);
            return;
        }
        PacketDistributor.sendToServer(new SaveShowPayload(pos, show(), action));
    }

    @Override
    protected void init() {
        panelW = Design.clamp((int) (width * .44), 160, 260);
        panelX = width - panelW - 6;
        viewX = 6; viewY = 24; viewW = panelX - 12; viewH = height - viewY - 30;
        selected = Design.clamp(selected, 0, Math.max(0, steps.size() - 1));

        int w = panelW - 2, by = height - 25, h = 17;
        int editTop = by - 3 * 20 - 5;
        listTop = 46;
        rows = Math.max(2, (editTop - 4 - listTop) / ROW_H);
        scroll = Design.clamp(scroll, 0, Math.max(0, steps.size() - rows));
        boolean some = !steps.isEmpty(), full = steps.size() >= Show.MAX_STEPS;

        // Barra de la lista
        int q = w - 4 * 20;
        add(0, q / 3, "show.add_text", !full, some && steps.get(selected).drones() ? Design.droneText("¡Hola!", 0x5CF2FF, 0xFF4FD8, 4) : Design.welcome());
        add(1, q / 3, "show.add_normal", !full, Shell.classic());
        add(2, q / 3, "show.add_ground", !full, Ground.preset(Ground.FOUNTAIN));
        icon(panelX + q, "×2", "show.copy", some && !full, () -> { steps.add(selected + 1, steps.get(selected)); selected++; });
        icon(panelX + q + 20, "▲", "show.up", selected > 0, () -> { steps.add(selected - 1, steps.remove(selected)); selected--; });
        icon(panelX + q + 40, "▼", "show.down", selected < steps.size() - 1, () -> { steps.add(selected + 1, steps.remove(selected)); selected++; });
        icon(panelX + q + 60, "✕", "show.delete", some, () -> steps.remove(selected));

        // Ajustes del paso elegido
        if (some) {
            Show.Step s = steps.get(selected);
            int half = panelW / 2;
            boolean chained = s.drones() && steps.subList(0, selected).stream().anyMatch(Show.Step::drones);
            if (chained) {
                Ui.Btn link = new Ui.Btn(panelX + w - 72, editTop + 40, 72, h, tr(s.apart() ? "show.apart" : "show.linked"), false, () -> !steps.get(selected).apart(), () -> {
                    Show.Step p = steps.get(selected);
                    steps.set(selected, new Show.Step(p.firework(), p.delay(), p.count(), p.spacing(), p.side(), !p.apart()));
                    rebuildWidgets();
                });
                link.setTooltip(Tooltip.create(tr("show.linked.tip")));
                addRenderableWidget(link);
            }
            addRenderableWidget(new Ui.Btn(panelX, editTop, half - 2, h, tr("show.edit"), false, null, () -> design(selected, s.firework())));
            addRenderableWidget(new Ui.Slide(panelX + half, editTop, half - 2, h, 0, 40, s.delay(), v -> edit(v, null, null, null), v -> tr("show.delay", v / 2 + (v % 2 == 0 ? "" : ".5"))));
            addRenderableWidget(new Ui.Slide(panelX, editTop + 20, half - 2, h, 1, Show.MAX_COUNT, s.count(), v -> edit(null, v, null, null), v -> tr("show.count", v)));
            addRenderableWidget(new Ui.Slide(panelX + half, editTop + 20, half - 2, h, 2, 30, s.spacing(), v -> edit(null, null, v, null), v -> tr("show.spacing", v)));
            addRenderableWidget(new Ui.Slide(panelX, editTop + 40, chained ? w - 74 : w, h, -60, 60, s.side(), v -> edit(null, null, null, v),
                    v -> v == 0 ? tr("show.side.center") : tr(v < 0 ? "show.side.left" : "show.side.right", Math.abs(v))));
        }

        // Temporizador antes de comenzar
        int tx = 16 + font.width(title);
        Ui.Cycle clock = new Ui.Cycle(tx, 3, viewX + viewW - tx, 17, tr("show.timer"), TIMERS.length, () -> timer, v -> timer = v,
                v -> v == 0 ? tr("show.timer.off") : Component.literal(TIMERS[v] < 60 ? TIMERS[v] + " s" : TIMERS[v] / 60 + " min"));
        clock.setTooltip(Tooltip.create(tr("show.timer.tip")));
        addRenderableWidget(clock);

        // Barra inferior
        int bw = viewW / 3;
        addRenderableWidget(new Ui.Btn(viewX, by, bw - 3, 19, tr(playing ? "show.stop_test" : "show.test"), false, () -> playing, () -> { playing = !playing; start = Util.getMillis(); rebuildWidgets(); }));
        addRenderableWidget(new Ui.Btn(viewX + bw, by, bw - 3, 19, tr("show.loop"), false, () -> loop, () -> loop = !loop));
        Ui.Btn ex = new Ui.Btn(viewX + bw * 2, by, viewW - bw * 2, 19, tr("lib.shows"), false, null, () -> minecraft.setScreen(
                new LibraryScreen(this, true, steps.isEmpty() ? null : show(), tr("lib.my_show").getString(), o -> load((Show) o))));
        ex.setTooltip(Tooltip.create(tr("lib.shows.tip")));
        addRenderableWidget(ex);
        int half = panelW / 2;
        addRenderableWidget(new Ui.Btn(panelX, by, half - 2, 19, tr("show.save"), false, null, this::onClose));
        Ui.Btn go = new Ui.Btn(panelX + half, by, panelW - half, 19, tr(running ? "show.stop" : "show.start"), true, null, () -> { send(running ? 2 : 1); sent = true; onClose(); });
        go.active = some;
        addRenderableWidget(go);
    }

    private void add(int i, int w, String key, boolean active, Firework start) {
        Ui.Btn b = new Ui.Btn(panelX + i * w, 24, w - 2, 17, tr(key), false, null, () -> design(null, start));
        b.active = active;
        addRenderableWidget(b);
    }

    private void icon(int x, String label, String tip, boolean active, Runnable action) {
        Ui.Btn b = new Ui.Btn(x, 24, 18, 17, Component.literal(label), false, null, () -> { action.run(); reveal(); rebuildWidgets(); });
        b.active = active;
        b.setTooltip(Tooltip.create(tr(tip)));
        addRenderableWidget(b);
    }

    private void reveal() {
        selected = Design.clamp(selected, 0, Math.max(0, steps.size() - 1));
        if (selected < scroll) scroll = selected;
        if (selected >= scroll + rows) scroll = selected - rows + 1;
    }

    private void edit(Integer delay, Integer count, Integer spacing, Integer side) {
        Show.Step s = steps.get(selected);
        steps.set(selected, new Show.Step(s.firework(), delay != null ? delay : s.delay(), count != null ? count : s.count(),
                spacing != null ? spacing : s.spacing(), side != null ? side : s.side(), s.apart()));
    }

    /** index nulo = paso nuevo después del elegido. */
    private void design(Integer index, Firework f) {
        DesignerScreen.open(f, this, done -> {
            if (index != null) {
                Show.Step s = steps.get(index);
                steps.set(index, new Show.Step(done, s.delay(), s.count(), s.spacing(), s.side(), s.apart()));
            } else {
                int at = steps.isEmpty() ? 0 : selected + 1;
                steps.add(at, new Show.Step(done, steps.isEmpty() ? 0 : 4, 1, 14, 0));
                selected = at;
                reveal();
            }
        });
    }

    /** Cerrar con Escape también guarda, para no perder el trabajo. */
    @Override
    public void onClose() {
        if (!sent) send(0);
        super.onClose();
    }

    private boolean inList(double mx, double my) { return mx >= panelX && mx < panelX + panelW - 2 && my >= listTop && my < listTop + rows * ROW_H; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (inList(mx, my)) {
            int i = scroll + (int) ((my - listTop) / ROW_H);
            if (i < steps.size()) { selected = i; rebuildWidgets(); }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (!inList(mx, my)) return super.mouseScrolled(mx, my, dx, dy);
        scroll = Design.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, steps.size() - rows));
        return true;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(0, 0, width, height, 0xD0080B18, 0xE0101530);
        Ui.box(g, panelX - 4, 20, panelW + 7, height - 23, Ui.PANEL, Ui.LINE);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        Show show = show();
        g.drawString(font, title, 8, 8, Ui.ACCENT, true);
        int total = steps.isEmpty() ? 0 : show.ticks()[steps.size() - 1] / 20;
        Component sum = tr("show.summary", steps.size(), total);
        g.drawString(font, sum, width - 8 - font.width(sum), 8, Ui.DIM, false);
        int tick = playing ? (int) ((Util.getMillis() - start) / 50) : -1;
        list(g, show, mx, my, tick);
        stage(g, show);
    }

    private void list(GuiGraphics g, Show show, int mx, int my, int tick) {
        int w = panelW - 2;
        if (steps.isEmpty()) {
            Ui.fit(g, tr("show.empty"), panelX + w / 2, listTop + 20, w - 8, Ui.DIM);
            Ui.fit(g, tr("show.empty2"), panelX + w / 2, listTop + 34, w - 8, Ui.DIM);
            return;
        }
        int[] ticks = show.ticks();
        for (int r = 0; r < rows && scroll + r < steps.size(); r++) {
            int i = scroll + r, y = listTop + r * ROW_H;
            Show.Step s = steps.get(i);
            int at = ticks[i];
            boolean live = tick >= at && tick < at + 24, sel = i == selected, hover = inList(mx, my) && (my - listTop) / ROW_H == r;
            Ui.box(g, panelX, y, w - 5, ROW_H - 1, live ? 0xFF5B4420 : sel ? 0xFF33406B : hover ? Ui.ROW_HOVER : Ui.ROW, sel ? Ui.ACCENT : Ui.LINE);
            g.drawString(font, String.format("%d:%02d", at / 1200, at / 20 % 60), panelX + 4, y + 3, Ui.DIM, false);
            int color = Show.colorOf(s.firework());
            g.fill(panelX + 30, y + 4, panelX + 36, y + 10, 0xFF000000 | color);
            Component name = switch (s.firework()) {
                case Design d -> d.title().isBlank() ? tr(d.art().isEmpty() ? "empty" : "kind.art") : Component.literal(d.title());
                case Shell shell -> tr("shape." + shell.stars().get(0).shape()).copy().append(" ×" + shell.size());
                case Ground ground -> tr("ground.type." + ground.type());
            };
            // Una marca une las figuras que forman los mismos drones
            if (s.drones() && show.leader(i) != i) name = Component.literal("↳ ").append(name);
            int room = w - 46 - (s.count() > 1 ? 20 : 0);
            g.drawString(font, font.plainSubstrByWidth(name.getString(), room), panelX + 41, y + 3, Ui.TEXT, false);
            if (s.count() > 1) g.drawString(font, "(" + s.count() + ")", panelX + w - 24, y + 3, Ui.ACCENT, false);
        }
        if (steps.size() > rows) {
            int track = rows * ROW_H - 1, bar = Math.max(8, track * rows / steps.size()), by = listTop + (track - bar) * scroll / Math.max(1, steps.size() - rows);
            g.fill(panelX + w - 3, listTop, panelX + w, listTop + track, 0xFF1A2036);
            g.fill(panelX + w - 3, by, panelX + w, by + bar, 0xFF6F80BF);
        }
    }

    private void stage(GuiGraphics g, Show show) {
        float now = playing ? (Util.getMillis() - start) / 50f : -1;
        float end = Sky.stage(g, viewX, viewY, viewW, viewH, show, cache, now, selected);
        if (playing) g.drawString(font, String.format("%d:%02d", (int) (now / 1200), (int) (now / 20) % 60), viewX + 5, viewY + 5, 0xFFC6D2F5, true);
        else if (!steps.isEmpty()) g.drawString(font, tr("show.step", selected + 1), viewX + 5, viewY + 5, 0xFFC6D2F5, true);
        if (playing && now > end + 10) start = Util.getMillis();
    }
}
