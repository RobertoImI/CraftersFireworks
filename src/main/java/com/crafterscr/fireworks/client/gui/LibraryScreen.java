package com.crafterscr.fireworks.client.gui;

import com.crafterscr.fireworks.client.library.Library;
import com.crafterscr.fireworks.client.render.Sky;
import com.crafterscr.fireworks.client.render.SparkBatch;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Show;
import com.crafterscr.fireworks.firework.animation.Anim;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Mis diseños y Mis espectáculos: guardar, cargar, borrar, exportar e importar. */
public class LibraryScreen extends Screen {
    private static final int ROW_H = 15;

    private final Screen parent;
    private final boolean shows;
    /** Lo que se está editando en la pantalla anterior; nulo si no hay nada que guardar. */
    private final Object current;
    private final Consumer<Object> onLoad;
    private final Map<Object, Anim> cache = new HashMap<>();
    private List<String> names = new ArrayList<>();
    /** Índice en la lista; en espectáculos los dos primeros son los ejemplos incluidos. */
    private int selected = -1, scroll, ticks;
    private Library.Entry shown;
    private String typed, status = "";
    private static final List<String> EXAMPLES = List.of("lib.example", "lib.example_day");
    private boolean statusBad, askReplace, askDelete;
    private long start;
    private Ui.Btn saveBtn;
    private int panelX, panelW, viewX, viewY, viewW, viewH, listTop, rows;

    LibraryScreen(Screen parent, boolean shows, Object current, String name, Consumer<Object> onLoad) {
        super(tr(shows ? "lib.shows" : "lib.designs"));
        this.parent = parent;
        this.shows = shows;
        this.current = current;
        this.onLoad = onLoad;
        this.typed = Library.clean(name);
    }

    private static Component tr(String key, Object... args) { return Component.translatable("crafters_fireworks." + key, args); }

    private int builtin() { return shows ? EXAMPLES.size() : 0; }
    private int size() { return names.size() + builtin(); }
    private boolean isExample() { return shows && selected >= 0 && selected < builtin(); }
    private String label(int i) { return i < builtin() ? tr(EXAMPLES.get(i)).getString() : names.get(i - builtin()); }

    @Override
    protected void init() {
        names = Library.list(shows);
        panelW = Design.clamp((int) (width * .44), 160, 260);
        panelX = width - panelW - 6;
        viewX = 6; viewY = 24; viewW = panelX - 12; viewH = height - viewY - 30;
        int w = panelW - 2, h = 17, half = panelW / 2, by = height - 25, tools = by - 2 * 20 - 5;
        listTop = 46;
        rows = Math.max(2, (tools - 4 - listTop) / ROW_H);
        if (selected >= size()) select(size() - 1);
        scroll = Design.clamp(scroll, 0, Math.max(0, size() - rows));

        int sw = 74;
        EditBox name = new EditBox(font, panelX + 1, 25, w - sw - 4, h - 2, tr("lib.name"));
        name.setMaxLength(40);
        name.setHint(tr("lib.name"));
        name.setValue(typed);
        name.setResponder(s -> { typed = s; if (askReplace) { askReplace = false; saveBtn.setMessage(tr("lib.save")); } });
        addRenderableWidget(name);
        saveBtn = new Ui.Btn(panelX + w - sw, 24, sw, h, tr(askReplace ? "lib.replace" : "lib.save"), false, () -> askReplace, this::save);
        saveBtn.active = current != null;
        saveBtn.setTooltip(Tooltip.create(tr("lib.save.tip")));
        addRenderableWidget(saveBtn);

        Ui.Btn copy = button(panelX, tools, half - 2, h, "lib.copy", "lib.copy.tip", this::copy);
        copy.active = shown != null;
        button(panelX + half, tools, half - 2, h, "lib.paste", "lib.paste.tip", this::paste);
        button(panelX, tools + 20, half - 2, h, "lib.folder", "lib.folder.tip", () -> Util.getPlatform().openUri(Library.folder(shows).toUri()));
        Ui.Btn del = button(panelX + half, tools + 20, half - 2, h, askDelete ? "lib.delete.sure" : "lib.delete", "lib.delete.tip", this::delete);
        del.active = selected >= 0 && !isExample();

        addRenderableWidget(new Ui.Btn(panelX, by, half - 2, 19, tr("lib.back"), false, null, this::onClose));
        Ui.Btn load = new Ui.Btn(panelX + half, by, panelW - half, 19, tr("lib.load"), true, null, () -> { onLoad.accept(shown.item()); onClose(); });
        load.active = shown != null;
        load.setTooltip(Tooltip.create(tr("lib.load.tip")));
        addRenderableWidget(load);
    }

    private Ui.Btn button(int x, int y, int w, int h, String key, String tip, Runnable action) {
        Ui.Btn b = new Ui.Btn(x, y, w, h, tr(key), false, null, action);
        b.setTooltip(Tooltip.create(tr(tip)));
        return addRenderableWidget(b);
    }

    // ---------- Acciones ----------
    private void say(boolean bad, String key, Object... args) { status = tr(key, args).getString(); statusBad = bad; }

    private void select(int i) {
        selected = i;
        shown = null;
        askDelete = false;
        start = Util.getMillis();
        if (i < 0) return;
        try {
            shown = isExample() ? new Library.Entry(label(i), i == 0 ? Show.example() : Show.day()) : Library.load(shows, label(i));
            if (shown.isShow() != shows) { shown = null; say(true, "lib.wrong"); }
        } catch (IOException e) { say(true, "lib.unreadable"); }
    }

    private void selectName(String name) {
        names = Library.list(shows);
        int i = names.indexOf(name);
        select(i < 0 ? -1 : i + builtin());
        if (selected < scroll) scroll = Math.max(0, selected);
        if (selected >= scroll + rows) scroll = selected - rows + 1;
    }

    private void save() {
        String name = Library.clean(typed);
        if (name.isEmpty()) { say(true, "lib.need_name"); return; }
        if (Library.exists(shows, name) && !askReplace) {
            askReplace = true;
            say(false, "lib.exists", name);
            rebuildWidgets();
            return;
        }
        askReplace = false;
        try {
            Library.save(new Library.Entry(name, current));
            say(false, "lib.saved", name);
            selectName(name);
        } catch (IOException e) { say(true, "lib.write_error"); }
        rebuildWidgets();
    }

    private void delete() {
        if (!askDelete) { askDelete = true; rebuildWidgets(); return; }
        String name = label(selected);
        try {
            Library.delete(shows, name);
            say(false, "lib.deleted", name);
        } catch (IOException e) { say(true, "lib.write_error"); }
        names = Library.list(shows);
        select(Math.min(selected, size() - 1));
        rebuildWidgets();
    }

    private void copy() {
        try {
            minecraft.keyboardHandler.setClipboard(Library.encode(shown));
            say(false, "lib.copied");
        } catch (IOException e) { say(true, "lib.write_error"); }
    }

    private void paste() {
        try {
            add(Library.decode(minecraft.keyboardHandler.getClipboard()), "");
        } catch (IOException e) { say(true, "lib.bad_code"); }
        rebuildWidgets();
    }

    /** Importar nunca pisa lo que ya existe: si el nombre está ocupado, agrega un número. */
    private void add(Library.Entry e, String fallback) throws IOException {
        String name = e.name().isEmpty() ? Library.clean(fallback) : e.name();
        if (name.isEmpty()) name = tr("lib.imported_name").getString();
        name = Library.freeName(e.isShow(), name);
        Library.save(new Library.Entry(name, e.item()));
        if (e.isShow() == shows) {
            say(false, "lib.imported", name);
            selectName(name);
        } else say(false, e.isShow() ? "lib.imported_show" : "lib.imported_design", name);
    }

    /** Arrastrar archivos a la ventana también los importa. */
    @Override
    public void onFilesDrop(List<Path> files) {
        for (Path p : files) {
            try {
                if (!Files.isRegularFile(p)) continue;
                add(Library.read(p), p.getFileName().toString().replaceAll("\\.[^.]*$", ""));
            } catch (IOException e) { say(true, "lib.bad_file", p.getFileName().toString()); }
        }
        rebuildWidgets();
    }

    /** Detecta los archivos que se agregan a la carpeta con la pantalla abierta. */
    @Override
    public void tick() {
        super.tick();
        if (++ticks % 20 != 0) return;
        List<String> now = Library.list(shows);
        if (now.equals(names)) return;
        String keep = selected >= builtin() && selected < size() ? label(selected) : null;
        names = now;
        if (keep != null) selectName(keep);
        else if (!isExample()) select(-1);
        scroll = Design.clamp(scroll, 0, Math.max(0, size() - rows));
        // Sin reconstruir mientras se escribe el nombre, para no perder el cursor
        if (!(getFocused() instanceof EditBox)) rebuildWidgets();
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    private boolean inList(double mx, double my) { return mx >= panelX && mx < panelX + panelW - 2 && my >= listTop && my < listTop + rows * ROW_H; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (inList(mx, my)) {
            int i = scroll + (int) ((my - listTop) / ROW_H);
            if (i < size()) { status = ""; select(i); rebuildWidgets(); }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (!inList(mx, my)) return super.mouseScrolled(mx, my, dx, dy);
        scroll = Design.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, size() - rows));
        return true;
    }

    // ---------- Dibujo ----------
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
        g.drawString(font, title, 8, 8, Ui.ACCENT, true);
        int w = panelW - 2;
        if (size() == 0) {
            Ui.fit(g, tr("lib.empty"), panelX + w / 2, listTop + 20, w - 8, Ui.DIM);
            Ui.fit(g, tr("lib.empty2"), panelX + w / 2, listTop + 34, w - 8, Ui.DIM);
        }
        for (int r = 0; r < rows && scroll + r < size(); r++) {
            int i = scroll + r, y = listTop + r * ROW_H;
            boolean sel = i == selected, hover = inList(mx, my) && (my - listTop) / ROW_H == r;
            Ui.box(g, panelX, y, w - 5, ROW_H - 1, sel ? 0xFF33406B : hover ? Ui.ROW_HOVER : Ui.ROW, sel ? Ui.ACCENT : Ui.LINE);
            g.drawString(font, font.plainSubstrByWidth(label(i), w - 16), panelX + 6, y + 3, i < builtin() ? Ui.ACCENT : Ui.TEXT, false);
        }
        if (size() > rows) {
            int track = rows * ROW_H - 1, bar = Math.max(8, track * rows / size()), y = listTop + (track - bar) * scroll / Math.max(1, size() - rows);
            g.fill(panelX + w - 3, listTop, panelX + w, listTop + track, 0xFF1A2036);
            g.fill(panelX + w - 3, y, panelX + w, y + bar, 0xFF6F80BF);
        }
        Component note = status.isEmpty() ? tr("lib.hint") : Component.literal(status);
        Ui.fit(g, note, viewX + viewW / 2, height - 16, viewW - 6, status.isEmpty() ? Ui.DIM : statusBad ? 0xFFFF7A7A : 0xFF7CFF9A);
        preview(g);
    }

    private void preview(GuiGraphics g) {
        float now = (Util.getMillis() - start) / 50f;
        if (shown != null && shown.item() instanceof Show s) {
            float end = Sky.stage(g, viewX, viewY, viewW, viewH, s, cache, now, -1);
            if (now > end + 10) start = Util.getMillis();
            g.drawString(font, tr("show.summary", s.steps().size(), s.steps().isEmpty() ? 0 : s.ticks()[s.steps().size() - 1] / 20), viewX + 5, viewY + 5, 0xFFC6D2F5, true);
            return;
        }
        Ui.box(g, viewX - 1, viewY - 1, viewW + 2, viewH + 2, 0xFF050714, Ui.LINE);
        g.enableScissor(viewX, viewY, viewX + viewW, viewY + viewH);
        boolean day = shown != null && shown.item() instanceof Firework w && !w.isBlank() && cache.computeIfAbsent(w, k -> Anim.of(w, 7)).smoky;
        Sky.background(g, viewX, viewY, viewX + viewW, viewY + viewH, day);
        if (shown != null && shown.item() instanceof Firework f && !f.isBlank()) {
            Anim a = cache.computeIfAbsent(f, k -> Anim.of(f, 7));
            SparkBatch batch = new SparkBatch(g.pose().last().pose(), 1, 0, 0, 0, -1, 0);
            Sky.single(batch, f, a, now, viewX, viewY, viewW, viewH);
            Sky.finish(batch);
            if (now > a.life + 10) start = Util.getMillis();
        }
        g.disableScissor();
    }
}
