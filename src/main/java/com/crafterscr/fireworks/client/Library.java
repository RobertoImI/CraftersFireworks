package com.crafterscr.fireworks.client;

import com.crafterscr.fireworks.DesignData;
import com.crafterscr.fireworks.core.Firework;
import com.crafterscr.fireworks.core.Show;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

/**
 * Diseños y espectáculos guardados por el jugador, un archivo de texto por cada uno.
 * El contenido del archivo es el mismo código que se copia y se pega para compartir.
 */
final class Library {
    private static final String PREFIX = "CFW1:", EXT = ".txt";
    private static final Pattern CODE = Pattern.compile(PREFIX + "([A-Za-z0-9+/=\\s]+)");
    private static final int MAX_CHARS = 300_000;

    /** item es un Firework o un Show. */
    record Entry(String name, Object item) {
        boolean isShow() { return item instanceof Show; }
    }

    private Library() { }

    static Path folder(boolean shows) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("crafters_fireworks").resolve(shows ? "espectaculos" : "disenos");
    }

    static List<String> list(boolean shows) {
        List<String> out = new ArrayList<>();
        try {
            Files.createDirectories(folder(shows));
            try (var files = Files.list(folder(shows))) {
                files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(EXT)).map(n -> n.substring(0, n.length() - EXT.length()))
                        .sorted(String.CASE_INSENSITIVE_ORDER).forEach(out::add);
            }
        } catch (IOException ignored) { /* sin carpeta no hay nada que mostrar */ }
        return out;
    }

    /** Deja un nombre válido como archivo en cualquier sistema. */
    static String clean(String name) {
        String s = name.replaceAll("[^\\p{L}\\p{N} _-]", "").strip();
        if (s.length() > 40) s = s.substring(0, 40).strip();
        return s.matches("(?i)(con|prn|aux|nul|com\\d|lpt\\d)") ? s + "_" : s;
    }

    static boolean exists(boolean shows, String name) { return Files.exists(folder(shows).resolve(name + EXT)); }

    static String freeName(boolean shows, String name) {
        String s = name;
        for (int i = 2; exists(shows, s); i++) s = name + " " + i;
        return s;
    }

    static void save(Entry e) throws IOException {
        Files.createDirectories(folder(e.isShow()));
        Files.writeString(folder(e.isShow()).resolve(e.name() + EXT), encode(e));
    }

    static Entry load(boolean shows, String name) throws IOException {
        return new Entry(name, read(folder(shows).resolve(name + EXT)).item());
    }

    static Entry read(Path file) throws IOException {
        if (Files.size(file) > MAX_CHARS) throw new IOException("archivo demasiado grande");
        return decode(Files.readString(file));
    }

    static void delete(boolean shows, String name) throws IOException { Files.deleteIfExists(folder(shows).resolve(name + EXT)); }

    static String encode(Entry e) throws IOException {
        CompoundTag t = new CompoundTag();
        t.putString("name", e.name());
        if (e.item() instanceof Show s) t.put("show", DesignData.showToTag(s));
        else t.put("firework", DesignData.anyToTag((Firework) e.item()));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.writeCompressed(t, out);
        return PREFIX + Base64.getEncoder().encodeToString(out.toByteArray());
    }

    /** Acepta el código aunque venga con otro texto alrededor. Lo que llegue fuera de rango se corrige al leerlo. */
    static Entry decode(String text) throws IOException {
        Matcher m = CODE.matcher(text.length() > MAX_CHARS ? "" : text);
        if (!m.find()) throw new IOException("no hay un código");
        try {
            byte[] data = Base64.getDecoder().decode(m.group(1).replaceAll("\\s", ""));
            CompoundTag t = NbtIo.readCompressed(new ByteArrayInputStream(data), NbtAccounter.create(4_000_000L));
            String name = clean(t.getString("name"));
            if (t.contains("show")) return new Entry(name, DesignData.showFromTag(t.getCompound("show")));
            if (t.contains("firework")) return new Entry(name, DesignData.anyFromTag(t.getCompound("firework")));
        } catch (RuntimeException e) {
            throw new IOException("código dañado", e);
        }
        throw new IOException("código desconocido");
    }
}
