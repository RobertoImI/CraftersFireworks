package com.crafterscr.fireworks.client.gui;

import com.crafterscr.fireworks.client.library.ImageImport;
import com.crafterscr.fireworks.client.render.CreeperFace;
import com.crafterscr.fireworks.client.render.Sky;
import com.crafterscr.fireworks.client.render.SkyRenderer;
import com.crafterscr.fireworks.client.render.SparkBatch;
import com.crafterscr.fireworks.firework.Art;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import com.crafterscr.fireworks.firework.animation.Anim;
import com.crafterscr.fireworks.item.FireworkItems;
import com.crafterscr.fireworks.network.CreateRocketPayload;
import com.crafterscr.fireworks.storage.DesignData;
import com.crafterscr.fireworks.util.Costs;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Diseñador: controles a la derecha, cielo de prueba a la izquierda. */
public class DesignerScreen extends Screen {
    private static final int[] DYES = {0xFFFFFF, 0xC9D2DC, 0x8A93A0, 0xFF3B3B, 0xFF8A2B, 0xFFD54A, 0xFFF3B0, 0xA8FF3E,
            0x3DFF6E, 0x2EE6C5, 0x5CF2FF, 0x4AA3FF, 0x3A5BFF, 0x9B6BFF, 0xFF4FD8, 0xFF9AC8};
    private static final String[] SYMBOLS = {"★", "♥", "✦", "☺", "¡", "¿", "ñ"};
    private static final float RISE = 16;

    /** Copia editable del diseño. */
    private static final class Draft {
        String[] lines = new String[3];
        int[] colors = new int[6]; // línea 1, 2, 3, mezcla, contorno, final
        int font, weight, mode, reveal, extra, size, detail, hold, height;
        boolean hollow, outline, trail, twinkle, face, pixel;
        Art art;
        int artSize, style;

        Draft(Design d) {
            for (int i = 0; i < 3; i++) { lines[i] = d.lines().get(i); colors[i] = d.colors().get(i); }
            colors[3] = d.color2(); colors[4] = d.outlineColor(); colors[5] = d.fade();
            font = d.font(); weight = d.weight(); mode = d.mode(); reveal = d.reveal(); extra = d.extra();
            size = d.size(); detail = d.detail(); hold = d.hold(); height = d.height();
            hollow = d.hollow(); outline = d.outline(); trail = d.trail(); twinkle = d.twinkle(); face = d.faceViewer(); pixel = d.pixel();
            art = d.art(); artSize = d.artSize(); style = d.style();
        }

        Design build() {
            return new Design(List.of(lines), font, weight, hollow, mode, List.of(colors[0], colors[1], colors[2]), colors[3], colors[5],
                    outline, colors[4], reveal, extra, trail, twinkle, size, detail, hold, height, face, pixel, art, artSize, style);
        }
    }

    /** Copia editable de los fuegos normales. */
    private static final class ShellDraft {
        final List<StarDraft> stars = new ArrayList<>();
        int size, height;

        ShellDraft(Shell s) {
            for (Shell.Star st : s.stars()) stars.add(new StarDraft(st));
            size = s.size(); height = s.height();
        }

        Shell build() { return new Shell(stars.stream().map(StarDraft::build).toList(), size, height); }
    }

    private static final class StarDraft {
        int shape;
        final List<Integer> colors, fades;
        boolean trail, twinkle;

        StarDraft(Shell.Star s) { shape = s.shape(); colors = new ArrayList<>(s.colors()); fades = new ArrayList<>(s.fades()); trail = s.trail(); twinkle = s.twinkle(); }
        Shell.Star build() { return new Shell.Star(shape, colors, fades, trail, twinkle); }
    }

    /** draft apunta a textDraft o a artDraft, según lo que se esté editando. */
    private static Draft draft, textDraft, artDraft;
    private enum Kind { TEXT, ART, NORMAL, GROUND }

    private static Kind kind = Kind.TEXT;
    private static ShellDraft shell;
    /** Los de suelo son pocos datos: cada cambio crea uno nuevo. */
    private static Ground ground = Ground.preset(Ground.FOUNTAIN);
    private static int groundSlot;
    private static final int ART_TAB = 4;
    private static int tab, slot, amount = 8, star, brush = 4;
    private static boolean bucket, mirror;

    private final Deque<Art> undo = new ArrayDeque<>();
    /** Color del trazo en curso, o -1. */
    private int stroke = -1, lastX, lastY;
    private Component artNote;
    private int canvasX, canvasY, cell;

    /** Si no es nulo, la pantalla edita un paso de un espectáculo. */
    private final Consumer<Firework> onSave;
    private final Screen parent;
    private final Runnable restore;
    private Firework design;
    private Anim burst;
    private long start;
    private boolean boomed = true;
    private EditBox lastBox, hexBox;
    private boolean updatingHex;
    private Ui.Btn create;
    private int panelX, panelW, viewX, viewY, viewW, viewH, rowsTop, pitch;
    /** Lugar de la vista previa: todo el lado izquierdo, o un recuadro pequeño mientras se dibuja. */
    private int showX, showY, showW, showH;

    private DesignerScreen(Screen parent, Consumer<Firework> onSave, Runnable restore) {
        super(Component.translatable(onSave == null ? "crafters_fireworks.title" : "crafters_fireworks.title.step"));
        this.parent = parent;
        this.onSave = onSave;
        this.restore = restore;
    }

    public static void open(Firework from) { open(from, null, null); }

    static void open(Firework from, Screen parent, Consumer<Firework> onSave) {
        if (draft == null) load();
        Runnable restore = onSave == null ? null : snapshot();
        if (from != null) set(from);
        CreeperFace.load();
        Minecraft.getInstance().setScreen(new DesignerScreen(parent, onSave, restore));
    }

    /** Editar un paso de un espectáculo no debe cambiar el diseño que el jugador tenía a medias. */
    private static Runnable snapshot() {
        Design text = textDraft.build(), art = artDraft.build();
        Shell stars = shell.build();
        Ground floor = ground;
        Kind was = kind;
        return () -> {
            textDraft = new Draft(text);
            artDraft = new Draft(art);
            shell = new ShellDraft(stars);
            ground = floor;
            kind = was;
            draft = kind == Kind.ART ? artDraft : textDraft;
            star = 0;
            fixTab();
        };
    }

    private static void set(Firework f) {
        star = 0;
        switch (f) {
            case Design d -> {
                kind = d.art().isEmpty() ? Kind.TEXT : Kind.ART;
                draft = new Draft(d);
                if (kind == Kind.ART) artDraft = draft; else textDraft = draft;
            }
            case Shell st -> {
                kind = Kind.NORMAL;
                shell = new ShellDraft(st);
            }
            case Ground g -> {
                kind = Kind.GROUND;
                ground = g;
            }
        }
        fixTab();
    }

    private static void fixTab() {
        if (small()) tab = Math.min(tab, 1);
        else if (kind == Kind.TEXT && tab == ART_TAB) tab = 0;
    }

    /** Los normales y los de suelo solo tienen dos pestañas. */
    private static boolean small() { return kind == Kind.NORMAL || kind == Kind.GROUND; }

    private static Firework current() { return kind == Kind.NORMAL ? shell.build() : kind == Kind.GROUND ? ground : draft.build(); }

    private static Path file() { return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("crafters_fireworks_last.dat"); }

    private static void load() {
        draft = textDraft = new Draft(Design.welcome());
        artDraft = new Draft(Design.drawing(Art.flower(), 20, Design.NONE));
        shell = new ShellDraft(Shell.classic());
        try {
            if (Files.exists(file())) {
                CompoundTag t = NbtIo.read(file());
                if (t != null) {
                    // El archivo de la versión 1.0 tenía el diseño de texto directamente
                    draft = textDraft = new Draft(DesignData.fromTag(t.contains("text") ? t.getCompound("text") : t));
                    if (t.contains("drawing")) artDraft = new Draft(DesignData.fromTag(t.getCompound("drawing")));
                    if (t.contains("ground")) ground = DesignData.groundFromTag(t.getCompound("ground"));
                    if (t.contains("normal")) shell = new ShellDraft(DesignData.shellFromTag(t.getCompound("normal")));
                }
            }
        } catch (Exception ignored) { /* sin diseño guardado: usar los de ejemplo */ }
    }

    @Override
    public void removed() {
        try {
            Files.createDirectories(file().getParent());
            CompoundTag t = new CompoundTag();
            t.put("text", DesignData.toTag(textDraft.build()));
            t.put("drawing", DesignData.toTag(artDraft.build()));
            t.put("ground", DesignData.groundToTag(ground));
            t.put("normal", DesignData.shellToTag(shell.build()));
            NbtIo.write(t, file());
        } catch (Exception ignored) { /* no es grave: solo no se recuerda el último diseño */ }
        super.removed();
    }

    @Override
    public void onClose() {
        if (restore != null) restore.run();
        minecraft.setScreen(parent);
    }

    private static Component tr(String key, Object... args) { return Component.translatable("crafters_fireworks." + key, args); }

    // ---------- Construcción ----------
    @Override
    protected void init() {
        panelW = Design.clamp((int) (width * .40), 148, 240);
        panelX = width - panelW - 6;
        viewX = 6; viewY = 24; viewW = panelX - 12; viewH = height - viewY - 30;
        rowsTop = 46;
        pitch = Design.clamp((height - 32 - rowsTop) / 9, 15, 23);
        lastBox = null;
        hexBox = null;

        int kw = 42;
        String[] kinds = {"kind.text", "kind.art", "kind.normal", "kind.ground"};
        for (Kind k : Kind.values())
            addRenderableWidget(new Ui.Btn(width - 8 - kw * (4 - k.ordinal()), 3, kw - 2, 16, tr(kinds[k.ordinal()]), false, () -> kind == k, () -> kind(k)));

        int lx = 16 + font.width(title), lw = Math.min(86, width - 14 - kw * 4 - lx);
        Ui.Btn lib = new Ui.Btn(lx, 3, lw, 16, tr("lib.designs"), false, null, () -> minecraft.setScreen(
                new LibraryScreen(this, false, design.isBlank() ? null : design, small() ? tr("lib.my_rocket").getString() : design.title().isBlank() ? tr("lib.my_art").getString() : design.title(), o -> use((Firework) o))));
        lib.setTooltip(Tooltip.create(tr("lib.designs.tip")));
        addRenderableWidget(lib);

        String[] names = {"tab.text", "tab.color", "tab.effects", "tab.rocket", "tab.art"};
        int[] ids = small() ? new int[]{0, 1} : kind == Kind.ART ? new int[]{ART_TAB, 0, 1, 2, 3} : new int[]{0, 1, 2, 3};
        int tw = panelW / ids.length;
        for (int i = 0; i < ids.length; i++) {
            int id = ids[i];
            String key = !small() ? names[id] : id == 1 ? kind == Kind.GROUND ? "tab.materials" : "tab.rocket" : kind == Kind.GROUND ? "kind.ground" : "tab.stars";
            addRenderableWidget(new Ui.Btn(panelX + i * tw, 24, tw - 2, 17, tr(key), false, () -> tab == id, () -> { tab = id; rebuildWidgets(); }));
        }
        showX = viewX; showY = viewY; showW = viewW; showH = viewH;
        if (kind == Kind.GROUND) { if (tab == 0) groundTab(); }
        else if (kind == Kind.NORMAL) { if (tab == 0) starsTab(); else shellTab(); }
        else switch (tab) {
            case 0 -> textTab();
            case 1 -> colorTab();
            case 2 -> effectsTab();
            case ART_TAB -> artTab();
            default -> rocketTab();
        }

        int by = height - 25, bw = viewW / 3;
        addRenderableWidget(new Ui.Btn(viewX, by, bw - 3, 19, tr("launch"), false, null, this::replay));
        Ui.Btn sky = new Ui.Btn(viewX + bw, by, bw - 3, 19, tr("sky"), false, null, this::inSky);
        // Desde un espectáculo no: salir al mundo cerraría la caja y se perderían los cambios
        sky.active = onSave == null;
        sky.setTooltip(Tooltip.create(tr("sky.tip")));
        addRenderableWidget(sky);
        Ui.Btn hand = new Ui.Btn(viewX + bw * 2, by, viewW - bw * 2, 19, tr("hand"), false, null, this::fromHand);
        hand.setTooltip(Tooltip.create(tr("hand.tip")));
        hand.active = minecraft.player != null && FireworkItems.isFirework(minecraft.player.getMainHandItem());
        addRenderableWidget(hand);

        if (onSave != null) {
            create = addRenderableWidget(new Ui.Btn(panelX, by, panelW, 19, tr("save_step"), true, null, () -> {
                onSave.accept(current());
                onClose();
            }));
        } else {
            int sw = (int) (panelW * .36);
            addRenderableWidget(new Ui.Slide(panelX, by, sw, 19, 1, 64, amount, v -> amount = v, v -> tr("amount", v)));
            create = addRenderableWidget(new Ui.Btn(panelX + sw + 3, by, panelW - sw - 3, 19, tr("create"), true, null, () -> {
                PacketDistributor.sendToServer(new CreateRocketPayload(current(), amount));
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F));
            }));
            create.setTooltip(Tooltip.create(tr("create.tip")));
        }

        if (burst == null) { rebuild(); replay(); }
    }

    private void kind(Kind k) {
        if (kind == k) return;
        Draft before = draft;
        boolean figures = !small();
        kind = k;
        draft = k == Kind.ART ? artDraft : textDraft;
        // En un espectáculo de drones o de humo, pasar de texto a dibujo mantiene el estilo
        if (onSave != null && figures && !small() && before.style != Design.FIRE) {
            draft.style = before.style;
            draft.reveal = before.reveal;
        }
        tab = k == Kind.ART ? ART_TAB : 0;
        rebuild();
        replay();
        rebuildWidgets();
    }

    // ---- Fuegos desde el suelo ----
    private void groundTab() {
        int h = pitch - 3, w = panelW - 2, half = panelW / 2;
        addRenderableWidget(new Ui.Cycle(panelX, row(0), w, h, tr("shape"), Ground.TYPES, () -> ground.type(), v -> {
            // Cada tipo trae sus medidas, pero se respetan los colores elegidos
            ground = Ground.preset(v).colors(ground.color(), ground.color2());
            groundChanged();
            rebuildWidgets();
        }, v -> tr("ground.type." + v)));
        for (int i = 0; i < 2; i++) {
            int id = i;
            Ui.Swatch s = new Ui.Swatch(panelX + i * half, row(1), half - 2, h, () -> id == 0 ? ground.color() : ground.color2(), () -> groundSlot == id, () -> groundSlot = id);
            s.setTooltip(Tooltip.create(tr("ground.color." + i)));
            addRenderableWidget(s);
        }
        addRenderableWidget(new Ui.Picker(panelX, row(2), w, row(4) - row(2) - 3, () -> groundSlot == 0 ? ground.color() : ground.color2(), this::groundColor));
        int cw = w / 16;
        for (int i = 0; i < 16; i++) {
            int c = DYES[i];
            addRenderableWidget(new Ui.Swatch(panelX + i * cw, row(4), cw - 1, h, () -> c, () -> (groundSlot == 0 ? ground.color() : ground.color2()) == c, () -> groundColor(c)));
        }
        boolean wide = ground.type() != Ground.FLARE;
        addRenderableWidget(new Ui.Slide(panelX, row(5), w, h, Ground.MIN_HEIGHT, Ground.MAX_HEIGHT, ground.height(), v -> { ground = ground.size(v, ground.width(), ground.seconds()); groundChanged(); }, v -> tr("ground.height", v)));
        Ui.Slide width = new Ui.Slide(panelX, row(6), w, h, Ground.MIN_WIDTH, Ground.MAX_WIDTH, ground.width(), v -> { ground = ground.size(ground.height(), v, ground.seconds()); groundChanged(); }, v -> tr("ground.width", v));
        width.active = wide; // la bengala solo depende de la altura
        addRenderableWidget(width);
        Ui.Slide time = new Ui.Slide(panelX, row(7), w, h, Ground.MIN_SECONDS, Ground.MAX_SECONDS, ground.seconds(), v -> { ground = ground.size(ground.height(), ground.width(), v); groundChanged(); }, v -> ground.lasts() ? tr("hold", v) : tr("ground.once"));
        time.active = ground.lasts();
        addRenderableWidget(time);
        boolean sparks = ground.type() != Ground.SMOKE, paper = ground.type() == Ground.CONFETTI;
        addRenderableWidget(new Ui.Btn(panelX, row(8), half - 2, h, tr(paper ? "ground.streamers" : "ground.crackle"), false, ground::crackle, () -> groundStyle(!ground.crackle(), ground.pixel()))).active = sparks;
        addRenderableWidget(new Ui.Btn(panelX + half, row(8), half - 2, h, tr(paper ? "ground.multicolor" : "ground.pixel"), false, ground::pixel, () -> groundStyle(ground.crackle(), !ground.pixel()))).active = sparks;
    }

    private void groundColor(int c) {
        ground = groundSlot == 0 ? ground.colors(c, ground.color2()) : ground.colors(ground.color(), c);
        // Al elegir colores propios, el confeti deja de ser multicolor
        if (ground.type() == Ground.CONFETTI) ground = new Ground(ground.type(), ground.color(), ground.color2(), ground.height(), ground.width(), ground.seconds(), ground.crackle(), false);
        groundChanged();
    }

    private void groundStyle(boolean crackle, boolean pixel) {
        ground = new Ground(ground.type(), ground.color(), ground.color2(), ground.height(), ground.width(), ground.seconds(), crackle, pixel);
        groundChanged();
        rebuildWidgets();
    }

    /** Sigue ardiendo mientras se ajusta; solo vuelve a empezar si ya se estaba apagando. */
    private void groundChanged() {
        rebuild();
        float age = age();
        if (age < burst.settled || age > burst.life - 45) start = Util.getMillis() - (long) ((rise() + burst.settled) * 50);
        boomed = true;
    }

    private float rise() { return design == null || design.launched() ? RISE : 0; }

    // ---- Dibujo en cuadrícula ----
    private boolean onArt() { return kind == Kind.ART && tab == ART_TAB; }

    private void artTab() {
        int h = pitch - 3, w = panelW - 2, cw = w / 8, ch = pitch - 4, q = panelW / 4;
        for (int i = 0; i < 16; i++) {
            int c = (i + 1) % 16; // el último es el borrador
            Ui.Swatch s = new Ui.Swatch(panelX + i % 8 * cw, row(0) + i / 8 * (ch + 1), cw - 2, ch, () -> c == 0 ? 0x10142A : Art.PALETTE[c], () -> brush == c, () -> brush = c);
            s.cross = c == 0;
            if (c == 0) s.setTooltip(Tooltip.create(tr("art.eraser")));
            addRenderableWidget(s);
        }
        tool(0, q, "art.bucket", () -> bucket, () -> bucket = !bucket);
        tool(1, q, "art.mirror", () -> mirror, () -> mirror = !mirror);
        tool(2, q, "art.undo", null, this::undo);
        tool(3, q, "art.clear", null, () -> setArt(new Art(draft.art.n(), "")));
        addRenderableWidget(new Ui.Slide(panelX, row(3), w, h, 4, 48, draft.artSize, v -> { draft.artSize = v; changed(); }, v -> tr("art.size", v)));
        Ui.Cycle grid = new Ui.Cycle(panelX, row(4), w, h, tr("art.grid"), Art.SIZES.length, () -> Arrays.binarySearch(Art.SIZES, draft.art.n()),
                v -> { setArt(draft.art.resize(Art.SIZES[v])); rebuildWidgets(); }, v -> Component.literal(Art.SIZES[v] + " × " + Art.SIZES[v]));
        grid.setTooltip(Tooltip.create(tr("art.grid.tip")));
        addRenderableWidget(grid);
        List<Art> examples = List.of(Art.flower(), Art.heart(), Art.sun());
        int t = panelW / 3;
        for (int i = 0; i < 3; i++) {
            Art a = examples.get(i);
            addRenderableWidget(new Ui.Btn(panelX + i * t, row(5), t - 2, h, tr("art.example." + i), false, null, () -> { setArt(a); rebuildWidgets(); }));
        }
        cell = Math.max(1, Math.min(viewW, viewH) / draft.art.n());
        canvasX = viewX + (viewW - cell * draft.art.n()) / 2;
        canvasY = viewY + (viewH - cell * draft.art.n()) / 2;
        showX = panelX + 1; showY = row(6) + 1; showW = w - 2; showH = height - 31 - showY;
    }

    private void tool(int i, int q, String key, java.util.function.BooleanSupplier on, Runnable action) {
        Ui.Btn b = new Ui.Btn(panelX + i * q, row(2), q - 2, pitch - 3, tr(key), false, on, action);
        b.setTooltip(Tooltip.create(tr(key + ".tip")));
        addRenderableWidget(b);
    }

    /** Cambia el dibujo entero, recordando el anterior para deshacer. */
    private void setArt(Art a) {
        remember();
        draft.art = a;
        changed();
    }

    private void remember() {
        undo.push(draft.art);
        if (undo.size() > 60) undo.removeLast();
    }

    private void undo() {
        if (undo.isEmpty()) return;
        boolean sized = undo.peek().n() != draft.art.n();
        draft.art = undo.pop();
        changed();
        if (sized) rebuildWidgets();
    }

    private int cellX(double mx) { return (int) Math.floor((mx - canvasX) / cell); }
    private int cellY(double my) { return (int) Math.floor((my - canvasY) / cell); }
    private boolean inGrid(int x, int y) { return x >= 0 && y >= 0 && x < draft.art.n() && y < draft.art.n(); }

    /** Pinta una línea de celdas, para que un movimiento rápido no deje huecos. */
    private void paint(int x0, int y0, int x1, int y1, int color) {
        int n = draft.art.n(), steps = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        char[] c = draft.art.cells().toCharArray();
        char d = Character.forDigit(color, 16);
        for (int i = 0; i <= steps; i++) {
            int x = Math.round(x0 + (x1 - x0) * i / (float) steps), y = Math.round(y0 + (y1 - y0) * i / (float) steps);
            if (!inGrid(x, y)) continue;
            c[y * n + x] = d;
            if (mirror) c[y * n + n - 1 - x] = d;
        }
        draft.art = new Art(n, new String(c));
        changed();
    }

    private void fill(int x, int y, int color) {
        int n = draft.art.n();
        char[] c = draft.art.cells().toCharArray();
        char from = c[y * n + x], to = Character.forDigit(color, 16);
        if (from == to) return;
        Deque<Integer> todo = new ArrayDeque<>();
        todo.push(y * n + x);
        if (mirror && c[y * n + n - 1 - x] == from) todo.push(y * n + n - 1 - x);
        while (!todo.isEmpty()) {
            int i = todo.pop();
            if (c[i] != from) continue;
            c[i] = to;
            if (i % n > 0) todo.push(i - 1);
            if (i % n < n - 1) todo.push(i + 1);
            if (i >= n) todo.push(i - n);
            if (i < n * n - n) todo.push(i + n);
        }
        draft.art = new Art(n, new String(c));
        changed();
    }

    /** Izquierdo pinta, derecho borra, el central toma el color de la celda. */
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = onArt() ? cellX(mx) : -1, y = onArt() ? cellY(my) : -1;
        if (!onArt() || !inGrid(x, y) || button > 2) return super.mouseClicked(mx, my, button);
        setFocused(null);
        artNote = null;
        if (button == 2) {
            brush = draft.art.at(x, y);
            return true;
        }
        int color = button == 1 ? 0 : brush;
        remember();
        if (bucket) fill(x, y, color);
        else {
            stroke = color;
            paint(x, y, x, y, color);
            lastX = x; lastY = y;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (stroke < 0 || !onArt()) return super.mouseDragged(mx, my, button, dx, dy);
        int x = cellX(mx), y = cellY(my);
        if (x != lastX || y != lastY) paint(lastX, lastY, x, y, stroke);
        lastX = x; lastY = y;
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (stroke >= 0) { stroke = -1; return true; }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (onArt() && key == org.lwjgl.glfw.GLFW.GLFW_KEY_Z && hasControlDown()) { undo(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    /** Arrastrar un PNG a la ventana lo convierte en dibujo. */
    @Override
    public void onFilesDrop(List<Path> files) {
        if (!onArt() || files.isEmpty()) return;
        try {
            setArt(ImageImport.read(files.get(0), draft.art.n()));
            artNote = draft.art.isEmpty() ? tr("art.import.empty") : null;
        } catch (Exception e) { artNote = tr("art.import.bad"); }
    }

    private void canvas(GuiGraphics g, int mx, int my) {
        int n = draft.art.n(), size = n * cell;
        Ui.box(g, viewX - 1, viewY - 1, viewW + 2, viewH + 2, 0xFF0A0D1C, Ui.LINE);
        g.fill(canvasX, canvasY, canvasX + size, canvasY + size, 0xFF10142A);
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++) {
                int c = draft.art.at(x, y);
                if (c != 0) g.fill(canvasX + x * cell, canvasY + y * cell, canvasX + (x + 1) * cell, canvasY + (y + 1) * cell, 0xFF000000 | Art.PALETTE[c]);
            }
        for (int i = 0; i <= n; i++) {
            int line = i == n / 2 ? 0x80FFC24A : i % 4 == 0 ? 0x50808FC8 : 0x28808FC8;
            g.fill(canvasX + i * cell, canvasY, canvasX + i * cell + 1, canvasY + size, line);
            g.fill(canvasX, canvasY + i * cell, canvasX + size, canvasY + i * cell + 1, line);
        }
        int x = cellX(mx), y = cellY(my);
        if (inGrid(x, y)) {
            g.renderOutline(canvasX + x * cell, canvasY + y * cell, cell + 1, cell + 1, 0xFFFFFFFF);
            if (mirror) g.renderOutline(canvasX + (n - 1 - x) * cell, canvasY + y * cell, cell + 1, cell + 1, 0xA0FFFFFF);
        }
        Component note = artNote != null ? artNote : draft.art.isEmpty() ? tr("art.hint") : null;
        if (note != null) Ui.fit(g, note, viewX + viewW / 2, viewY + viewH / 2, viewW - 12, artNote != null ? 0xFFFF9A7A : Ui.DIM);
    }

    // ---- Fuegos normales ----
    private void starsTab() {
        int h = pitch - 3, w = panelW - 2, half = panelW / 2;
        star = Math.min(star, shell.stars.size() - 1);
        StarDraft s = shell.stars.get(star);
        addRenderableWidget(new Ui.Cycle(panelX, row(0), w - 46, h, tr("star"), shell.stars.size(), () -> star, v -> { star = v; rebuildWidgets(); }, v -> Component.literal((v + 1) + " / " + shell.stars.size())));
        Ui.Btn add = new Ui.Btn(panelX + w - 44, row(0), 21, h, Component.literal("+"), false, null, () -> {
            shell.stars.add(star + 1, new StarDraft(s.build()));
            star++;
            shellChanged();
            rebuildWidgets();
        });
        add.active = shell.stars.size() < Shell.MAX_STARS;
        add.setTooltip(Tooltip.create(tr("star.add")));
        addRenderableWidget(add);
        Ui.Btn del = new Ui.Btn(panelX + w - 21, row(0), 21, h, Component.literal("-"), false, null, () -> { shell.stars.remove(star); shellChanged(); rebuildWidgets(); });
        del.active = shell.stars.size() > 1;
        del.setTooltip(Tooltip.create(tr("star.remove")));
        addRenderableWidget(del);
        addRenderableWidget(new Ui.Cycle(panelX, row(1), w, h, tr("shape"), Shell.SHAPES, () -> s.shape, v -> { s.shape = v; shellChanged(); }, v -> tr("shape." + v)));
        addRenderableWidget(new Ui.Btn(panelX, row(2), half - 2, h, tr("trail"), false, () -> s.trail, () -> { s.trail = !s.trail; shellChanged(); }));
        addRenderableWidget(new Ui.Btn(panelX + half, row(2), half - 2, h, tr("twinkle"), false, () -> s.twinkle, () -> { s.twinkle = !s.twinkle; shellChanged(); }));
        dyes(row(3.65f), s.colors, 1);
        dyes(row(5.95f), s.fades, 0);
        List<Shell> presets = List.of(Shell.classic(), Shell.star(), Shell.creeper(), Shell.grand());
        int pw = panelW / 4;
        for (int i = 0; i < 4; i++) {
            Shell p = presets.get(i);
            addRenderableWidget(new Ui.Btn(panelX + i * pw, row(8), pw - 2, h, tr("shell." + i), false, null, () -> use(p)));
        }
    }

    private void dyes(int y, List<Integer> list, int min) {
        int cw = (panelW - 2) / 8, ch = (int) (pitch * .8f);
        for (int i = 0; i < 16; i++) {
            Integer id = i;
            Ui.Swatch sw = new Ui.Swatch(panelX + i % 8 * cw, y + i / 8 * (ch + 1), cw - 2, ch, () -> Shell.DYES[id], () -> list.contains(id), () -> {
                if (list.contains(id)) { if (list.size() > min) list.remove(id); }
                else if (list.size() < Shell.MAX_COLORS) list.add(id);
                shellChanged();
            });
            sw.mark = true;
            addRenderableWidget(sw);
        }
    }

    private void shellTab() {
        int w = panelW - 2;
        slider(0, 0, w, 1, Shell.MAX_SIZE, shell.size, v -> shell.size = v, "shell_size");
        slider(1, 0, w, 8, 90, shell.height, v -> shell.height = v, "height");
    }

    private void shellChanged() { rebuild(); replay(); }

    private int row(float i) { return rowsTop + Math.round(i * pitch); }

    private void textTab() {
        int h = pitch - 3;
        for (int i = 0; i < 3; i++) {
            int id = i;
            EditBox box = new EditBox(font, panelX + 1, row(i) + 1, panelW - 4, h - 2, tr("line", i + 1));
            box.setMaxLength(Design.MAX_CHARS);
            box.setHint(tr("line", i + 1));
            box.setValue(draft.lines[i]);
            box.setResponder(s -> { draft.lines[id] = s; changed(); });
            addRenderableWidget(box);
            if (i == 0) lastBox = box;
        }
        int sw = panelW / SYMBOLS.length;
        for (int i = 0; i < SYMBOLS.length; i++) {
            String s = SYMBOLS[i];
            addRenderableWidget(new Ui.Btn(panelX + i * sw, row(3), sw - 2, h, Component.literal(s), false, null, () -> { if (lastBox != null) lastBox.insertText(s); }));
        }
        addRenderableWidget(new Ui.Cycle(panelX, row(4), panelW - 2, h, tr("font"), Design.FONTS, () -> draft.font, v -> { draft.font = v; draft.pixel = v >= 4; changed(); }, v -> tr("font." + v)));
        slider(5, 0, panelW - 2, 1, 5, draft.weight, v -> draft.weight = v, "weight");
        int half = panelW / 2;
        addRenderableWidget(new Ui.Btn(panelX, row(6), half - 2, h, tr("hollow"), false, () -> draft.hollow, () -> { draft.hollow = !draft.hollow; changed(); }));
        addRenderableWidget(new Ui.Btn(panelX + half, row(6), half - 2, h, tr("outline"), false, () -> draft.outline, () -> { draft.outline = !draft.outline; changed(); }));
        if (kind == Kind.ART) return;
        List<Design> presets = List.of(Design.welcome(), Design.congrats(), Design.crafters(), Design.party());
        for (int i = 0; i < 4; i++) {
            Design d = presets.get(i);
            addRenderableWidget(new Ui.Btn(panelX + i % 2 * half, row(7 + i / 2), half - 2, h, tr("preset." + i), false, null, () -> use(d)));
        }
    }

    private void colorTab() {
        int h = pitch - 3, w = panelW - 2;
        addRenderableWidget(new Ui.Cycle(panelX, row(0), w, h, tr("mode"), Design.MODES, () -> draft.mode, v -> { draft.mode = v; changed(); }, v -> tr("mode." + v)));
        int sw = w / 6;
        for (int i = 0; i < 6; i++) {
            int id = i;
            Ui.Swatch s = new Ui.Swatch(panelX + i * sw, row(1), sw - 2, h, () -> draft.colors[id], () -> slot == id, () -> { slot = id; showHex(); });
            s.setTooltip(Tooltip.create(tr("slot." + i)));
            addRenderableWidget(s);
        }
        int top = row(2.7f), ph = row(6) - top - 3;
        addRenderableWidget(new Ui.Picker(panelX, top, w, ph, () -> draft.colors[slot], this::setColor));
        int cw = w / 8, ch = pitch - 5;
        for (int i = 0; i < 16; i++) {
            int c = DYES[i];
            addRenderableWidget(new Ui.Swatch(panelX + i % 8 * cw, row(6) + i / 8 * (ch + 2), cw - 2, ch, () -> c, () -> draft.colors[slot] == c, () -> setColor(c)));
        }
        hexBox = new EditBox(font, panelX + 1, row(8) + 1, w - 2, h - 2, tr("hex"));
        hexBox.setMaxLength(7);
        hexBox.setResponder(s -> {
            if (updatingHex) return;
            String t = s.startsWith("#") ? s.substring(1) : s;
            if (t.matches("[0-9a-fA-F]{6}")) { draft.colors[slot] = Integer.parseInt(t, 16); changed(); }
        });
        addRenderableWidget(hexBox);
        showHex();
    }

    private void effectsTab() {
        int h = pitch - 3, w = panelW - 2, half = panelW / 2;
        boolean fire = draft.style == Design.FIRE, drones = draft.style == Design.DRONES;
        Ui.Cycle style = new Ui.Cycle(panelX, row(0), w, h, tr("style"), Design.STYLES, () -> draft.style, v -> {
            draft.style = v;
            // Lo más vistoso de los drones es que una figura se convierta en otra
            if (v == Design.DRONES) draft.reveal = Design.LETTERS;
            else draft.reveal = Design.BURST;
            rebuild();
            replay();
            rebuildWidgets();
        }, v -> tr("style." + v));
        style.setTooltip(Tooltip.create(tr("style.tip")));
        addRenderableWidget(style);
        if (drones) {
            Ui.Cycle order = new Ui.Cycle(panelX, row(1), w, h, tr("figures"), 2, () -> draft.reveal == Design.BURST ? 0 : 1, v -> { draft.reveal = v; rebuild(); replay(); }, v -> tr("figures." + v));
            order.setTooltip(Tooltip.create(tr("figures.tip")));
            addRenderableWidget(order);
        } else addRenderableWidget(new Ui.Cycle(panelX, row(1), w, h, tr("reveal"), fire ? Design.REVEALS : Design.RISE + 1, () -> draft.reveal, v -> { draft.reveal = v; rebuild(); replay(); }, v -> tr((fire ? "reveal." : "reveal.smoke.") + v)));
        addRenderableWidget(new Ui.Cycle(panelX, row(2), w, h, tr("extra"), Design.EXTRAS, () -> draft.extra, v -> { draft.extra = v; rebuild(); replay(); }, v -> tr("extra." + v))).active = fire;
        addRenderableWidget(new Ui.Btn(panelX, row(3), half - 2, h, tr("trail"), false, () -> draft.trail, () -> { draft.trail = !draft.trail; rebuild(); replay(); })).active = fire || drones;
        addRenderableWidget(new Ui.Btn(panelX + half, row(3), half - 2, h, tr("twinkle"), false, () -> draft.twinkle, () -> { draft.twinkle = !draft.twinkle; changed(); })).active = fire || drones;
        slider(4, 0, w, 1, 10, draft.hold, v -> draft.hold = v, "hold");
        slider(5, 0, w, 1, 5, draft.detail, v -> draft.detail = v, "detail");
        addRenderableWidget(new Ui.Cycle(panelX, row(6), w, h, tr("spark"), 2, () -> draft.pixel ? 1 : 0, v -> { draft.pixel = v == 1; changed(); }, v -> tr("spark." + v))).active = fire;
    }

    private void rocketTab() {
        int h = pitch - 3, w = panelW - 2;
        slider(0, 0, w, 2, 16, draft.size, v -> draft.size = v, "size");
        slider(1, 0, w, 8, 90, draft.height, v -> draft.height = v, "height");
        Ui.Btn face = new Ui.Btn(panelX, row(2), w, h, tr(draft.face ? "face.on" : "face.off"), false, () -> draft.face, () -> { draft.face = !draft.face; changed(); rebuildWidgets(); });
        face.setTooltip(Tooltip.create(tr("face.tip")));
        addRenderableWidget(face);
    }

    private void slider(int r, int dx, int w, int min, int max, int now, Consumer<Integer> set, String key) {
        addRenderableWidget(new Ui.Slide(panelX + dx, row(r), w, pitch - 3, min, max, now, v -> { set.accept(v); changed(); }, v -> tr(key, v)));
    }

    private void setColor(int c) { draft.colors[slot] = c & 0xFFFFFF; showHex(); changed(); }

    private void showHex() {
        if (hexBox == null) return;
        updatingHex = true;
        hexBox.setValue(String.format("#%06X", draft.colors[slot]));
        updatingHex = false;
    }

    // ---------- Acciones ----------
    private void use(Firework f) { set(f); rebuild(); replay(); rebuildWidgets(); }

    private void fromHand() {
        ItemStack s = minecraft.player.getMainHandItem();
        if (FireworkItems.isFirework(s)) use(FireworkItems.fireworkOf(s));
    }

    private void rebuild() {
        Firework d = current();
        if (burst != null && d.equals(design)) return;
        design = d;
        burst = Anim.of(d, 7);
    }

    /** Tras un cambio se salta directo al texto ya formado, para ver el resultado al instante. */
    private void changed() {
        rebuild();
        float age = age();
        if (age < burst.settled || age > (design instanceof Design d ? burst.settled + d.hold() * 20 - 20 : 24)) start = Util.getMillis() - (long) ((rise() + burst.settled) * 50);
        boomed = true;
    }

    private float age() { return (Util.getMillis() - start) / 50f - rise(); }

    private void replay() { start = Util.getMillis(); boomed = false; }

    private void inSky() {
        if (design.isBlank()) return;
        if (design instanceof Ground g) {
            // En el suelo, a unos pasos del jugador
            double r = Math.toRadians(minecraft.player.getYRot()), far = Math.max(10, Math.max(g.width(), g.height()) * 1.1);
            Vec3 me = minecraft.player.position();
            minecraft.setScreen(null);
            SkyRenderer.test(design, me.x - Math.sin(r) * far, me.y, me.z + Math.cos(r) * far, minecraft.player.getYRot());
            return;
        }
        if (!design.launched()) {
            // Los drones y el humo sin cohete salen del piso, a una distancia desde la que se vea toda la figura
            double r = Math.toRadians(minecraft.player.getYRot()), far = Math.max(design.altitude() * 1.1, burst.width * 1.05);
            Vec3 me = minecraft.player.position();
            minecraft.setScreen(null);
            SkyRenderer.test(design, me.x - Math.sin(r) * far, me.y + design.altitude(), me.z + Math.cos(r) * far, minecraft.player.getYRot());
            return;
        }
        var cam = minecraft.gameRenderer.getMainCamera();
        double yaw = Math.toRadians(cam.getYRot()), pitchUp = Math.toRadians(Math.max(18, Math.min(60, -cam.getXRot())));
        double dist = Math.max(24, Math.hypot(burst.width, burst.height) * 1.05);
        Vec3 p = cam.getPosition().add(-Math.sin(yaw) * Math.cos(pitchUp) * dist, Math.sin(pitchUp) * dist, Math.cos(yaw) * Math.cos(pitchUp) * dist);
        minecraft.setScreen(null);
        SkyRenderer.test(design, p.x, p.y, p.z, cam.getYRot());
    }

    // ---------- Dibujo ----------
    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(0, 0, width, height, 0xD0080B18, 0xE0101530);
        Ui.box(g, panelX - 4, 20, panelW + 7, height - 23, Ui.PANEL, Ui.LINE);
        g.fill(panelX, 42, panelX + panelW - 2, 43, Ui.LINE);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (getFocused() instanceof EditBox b && b != hexBox) lastBox = b;
        boolean creative = minecraft.player.getAbilities().instabuild;
        create.active = !design.isBlank() && (onSave != null || Costs.canPay(minecraft.player, design, amount));
        super.render(g, mx, my, pt);
        g.drawString(font, title, 8, 8, Ui.ACCENT, true);
        if (!small() && tab == 1) g.drawString(font, tr("slot." + slot), panelX + 1, row(2), Ui.TEXT, false);
        if (kind == Kind.NORMAL && tab == 0) {
            g.drawString(font, tr("dyes"), panelX + 1, row(3.1f), Ui.DIM, false);
            g.drawString(font, tr("dyes.fade"), panelX + 1, row(5.4f), Ui.DIM, false);
        }
        if (tab == (small() ? 1 : 3)) {
            int y = row(kind == Kind.GROUND ? 0 : kind == Kind.NORMAL ? 2 : 3) + 4;
            g.drawString(font, tr("dims", Math.round(burst.width), Math.round(burst.height)), panelX + 1, y, Ui.DIM, false);
            if (kind == Kind.NORMAL) {
                g.drawString(font, tr(shell.build().vanilla() ? "genuine" : shell.stars.stream().anyMatch(s -> s.shape >= Shell.VANILLA_SHAPES) ? "own_shape" : "enlarged"), panelX + 1, y + 12, Ui.DIM, false);
                y += 12;
            }
            if (onSave == null) {
                g.drawString(font, creative ? tr("free") : tr("needs"), panelX + 1, y + 14, Ui.ACCENT, false);
                if (!creative) {
                    int i = 0, cols = Math.max(1, panelW / 62);
                    for (Costs.Need n : Costs.of(design, amount)) {
                        int nx = panelX + i % cols * (panelW / cols), ny = y + 25 + i / cols * 17, have = Costs.have(minecraft.player, n.test());
                        if (ny + 16 > height - 28) break;
                        g.renderItem(n.icon(), nx, ny);
                        g.drawString(font, have + "/" + n.count(), nx + 18, ny + 4, have >= n.count() ? 0xFF7CFF9A : 0xFFFF7A7A, false);
                        i++;
                    }
                }
            }
        }
        if (onArt()) canvas(g, mx, my);
        preview(g);
    }

    private void preview(GuiGraphics g) {
        int x0 = showX, y0 = showY, x1 = showX + showW, y1 = showY + showH;
        Ui.box(g, x0 - 1, y0 - 1, showW + 2, showH + 2, 0xFF050714, Ui.LINE);
        float age = age();
        if (age >= 0 && !boomed) {
            boomed = true;
            boolean smoke = design.smoke();
            if (!(design instanceof Design d) || !d.drones()) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(smoke ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.FIREWORK_ROCKET_BLAST, smoke ? .6F : 1F, smoke ? .15F : .35F));
        }
        if (age > burst.life + 8) { start = Util.getMillis(); age = -rise(); }

        g.enableScissor(x0, y0, x1, y1);
        Sky.background(g, x0, y0, x1, y1, burst.smoky);
        SparkBatch batch = new SparkBatch(g.pose().last().pose(), 1, 0, 0, 0, -1, 0);
        if (!design.isBlank() || age < 0) Sky.single(batch, design, burst, age, x0, y0, showW, showH);
        Sky.finish(batch);
        if (!onArt()) g.drawString(font, design.isBlank() ? tr("empty") : tr("dims", Math.round(burst.width), Math.round(burst.height)), x0 + 5, y0 + 5, 0xFFC6D2F5, true);
        g.disableScissor();
    }
}
