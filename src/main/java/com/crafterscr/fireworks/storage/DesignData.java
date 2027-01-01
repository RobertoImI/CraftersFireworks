package com.crafterscr.fireworks.storage;

import com.crafterscr.fireworks.firework.Art;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import com.crafterscr.fireworks.firework.Show;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Guarda y lee los diseños. Design corrige cualquier valor fuera de rango. */
public final class DesignData {
    public static final Codec<Design> CODEC = CompoundTag.CODEC.xmap(DesignData::fromTag, DesignData::toTag);
    public static final StreamCodec<ByteBuf, Design> STREAM_CODEC = ByteBufCodecs.COMPOUND_TAG.map(DesignData::fromTag, DesignData::toTag);

    public static final Codec<Shell> SHELL_CODEC = CompoundTag.CODEC.xmap(DesignData::shellFromTag, DesignData::shellToTag);
    public static final StreamCodec<ByteBuf, Shell> SHELL_STREAM = ByteBufCodecs.COMPOUND_TAG.map(DesignData::shellFromTag, DesignData::shellToTag);
    public static final Codec<Ground> GROUND_CODEC = CompoundTag.CODEC.xmap(DesignData::groundFromTag, DesignData::groundToTag);
    public static final StreamCodec<ByteBuf, Ground> GROUND_STREAM = ByteBufCodecs.COMPOUND_TAG.map(DesignData::groundFromTag, DesignData::groundToTag);
    public static final Codec<Show> SHOW_CODEC = CompoundTag.CODEC.xmap(DesignData::showFromTag, DesignData::showToTag);
    public static final StreamCodec<ByteBuf, Show> SHOW_STREAM = ByteBufCodecs.COMPOUND_TAG.map(DesignData::showFromTag, DesignData::showToTag);
    /** Tamaño máximo de un espectáculo al enviarlo al servidor. */
    public static final int MAX_SHOW_BYTES = 30_000;
    public static final StreamCodec<ByteBuf, Show> SHOW_PACKED = ByteBufCodecs.byteArray(MAX_SHOW_BYTES).map(DesignData::unpackShow, DesignData::packShow);
    public static final StreamCodec<ByteBuf, Firework> ANY_STREAM = ByteBufCodecs.COMPOUND_TAG.map(DesignData::anyFromTag, DesignData::anyToTag);

    private DesignData() { }

    public static CompoundTag anyToTag(Firework f) {
        return switch (f) {
            case Design d -> toTag(d);
            case Shell s -> {
                CompoundTag t = shellToTag(s);
                t.putBoolean("normal", true);
                yield t;
            }
            case Ground g -> {
                CompoundTag t = groundToTag(g);
                t.putBoolean("ground", true);
                yield t;
            }
        };
    }

    public static CompoundTag groundToTag(Ground g) {
        CompoundTag t = new CompoundTag();
        t.putInt("type", g.type());
        t.putInt("color", g.color());
        t.putInt("color2", g.color2());
        t.putInt("height", g.height());
        t.putInt("width", g.width());
        t.putInt("seconds", g.seconds());
        t.putBoolean("crackle", g.crackle());
        t.putBoolean("pixel", g.pixel());
        return t;
    }

    public static Ground groundFromTag(CompoundTag t) {
        return new Ground(t.getInt("type"), t.getInt("color"), t.getInt("color2"), t.getInt("height"), t.getInt("width"), t.getInt("seconds"),
                t.getBoolean("crackle"), t.getBoolean("pixel"));
    }

    public static Firework anyFromTag(CompoundTag t) {
        return t.getBoolean("normal") ? shellFromTag(t) : t.getBoolean("ground") ? groundFromTag(t) : fromTag(t);
    }

    public static CompoundTag shellToTag(Shell s) {
        CompoundTag t = new CompoundTag();
        t.putInt("size", s.size());
        t.putInt("height", s.height());
        ListTag stars = new ListTag();
        for (Shell.Star st : s.stars()) {
            CompoundTag c = new CompoundTag();
            c.putInt("shape", st.shape());
            c.putInt("colors", mask(st.colors()));
            c.putInt("fades", mask(st.fades()));
            c.putBoolean("trail", st.trail());
            c.putBoolean("twinkle", st.twinkle());
            stars.add(c);
        }
        t.put("stars", stars);
        return t;
    }

    public static Shell shellFromTag(CompoundTag t) {
        List<Shell.Star> stars = new ArrayList<>();
        ListTag list = t.getList("stars", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), Shell.MAX_STARS); i++) {
            CompoundTag c = list.getCompound(i);
            stars.add(new Shell.Star(c.getInt("shape"), ints(c, "colors"), ints(c, "fades"), c.getBoolean("trail"), c.getBoolean("twinkle")));
        }
        return new Shell(stars, t.getInt("size"), t.getInt("height"));
    }

    private static List<Integer> ints(CompoundTag t, String key) {
        List<Integer> out = new ArrayList<>();
        int mask = t.getInt(key);
        for (int i = 0; i < 16; i++) if ((mask >> i & 1) != 0) out.add(i);
        return out;
    }

    /** Los 16 tintes caben en un número: así un espectáculo largo pesa poco al enviarlo. */
    private static int mask(List<Integer> dyes) {
        int m = 0;
        for (int d : dyes) m |= 1 << d;
        return m;
    }

    public static CompoundTag showToTag(Show s) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("loop", s.loop());
        t.putInt("timer", s.timer());
        ListTag steps = new ListTag();
        for (Show.Step p : s.steps()) {
            CompoundTag c = new CompoundTag();
            c.put("firework", anyToTag(p.firework()));
            c.putInt("delay", p.delay());
            c.putInt("count", p.count());
            c.putInt("spacing", p.spacing());
            c.putInt("side", p.side());
            if (p.apart()) c.putBoolean("apart", true);
            steps.add(c);
        }
        t.put("steps", steps);
        return t;
    }

    public static Show showFromTag(CompoundTag t) {
        List<Show.Step> steps = new ArrayList<>();
        ListTag list = t.getList("steps", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), Show.MAX_STEPS); i++) {
            CompoundTag c = list.getCompound(i);
            steps.add(new Show.Step(anyFromTag(c.getCompound("firework")), c.getInt("delay"), c.getInt("count"), c.getInt("spacing"), c.getInt("side"), c.getBoolean("apart")));
        }
        return new Show(steps, t.getBoolean("loop"), t.getInt("timer"));
    }

    public static CompoundTag toTag(Design d) {
        CompoundTag t = new CompoundTag();
        ListTag lines = new ListTag();
        for (String s : d.lines()) lines.add(StringTag.valueOf(s));
        t.put("lines", lines);
        t.putIntArray("colors", d.colors().stream().mapToInt(Integer::intValue).toArray());
        t.putInt("font", d.font());
        t.putInt("weight", d.weight());
        t.putBoolean("hollow", d.hollow());
        t.putInt("mode", d.mode());
        t.putInt("color2", d.color2());
        t.putInt("fade", d.fade());
        t.putBoolean("outline", d.outline());
        t.putInt("outline_color", d.outlineColor());
        t.putInt("reveal", d.reveal());
        t.putInt("extra", d.extra());
        t.putBoolean("trail", d.trail());
        t.putBoolean("twinkle", d.twinkle());
        t.putInt("size", d.size());
        t.putInt("detail", d.detail());
        t.putInt("hold", d.hold());
        t.putInt("height", d.height());
        t.putBoolean("face_viewer", d.faceViewer());
        t.putBoolean("pixel", d.pixel());
        if (d.style() != Design.FIRE) t.putInt("style", d.style());
        if (!d.art().isEmpty()) {
            // Dos celdas por byte
            String c = d.art().cells();
            byte[] raw = new byte[c.length() / 2];
            for (int i = 0; i < raw.length; i++) raw[i] = (byte) (Character.digit(c.charAt(i * 2), 16) << 4 | Character.digit(c.charAt(i * 2 + 1), 16));
            t.putInt("art_n", d.art().n());
            t.putInt("art_size", d.artSize());
            t.putByteArray("art", raw);
        }
        return t;
    }

    private static Art art(CompoundTag t) {
        if (!t.contains("art")) return Art.EMPTY;
        byte[] raw = t.getByteArray("art");
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < Math.min(raw.length, 512); i++) s.append(Character.forDigit(raw[i] >> 4 & 15, 16)).append(Character.forDigit(raw[i] & 15, 16));
        return new Art(t.getInt("art_n"), s.toString());
    }

    /** Un espectáculo con muchos dibujos no cabría en un paquete sin comprimir. */
    public static byte[] packShow(Show s) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            NbtIo.writeCompressed(showToTag(s), out);
            return out.toByteArray();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    private static Show unpackShow(byte[] data) {
        try {
            return showFromTag(NbtIo.readCompressed(new ByteArrayInputStream(data), NbtAccounter.create(4_000_000L)));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public static Design fromTag(CompoundTag t) {
        List<String> lines = new ArrayList<>();
        ListTag list = t.getList("lines", Tag.TAG_STRING);
        for (int i = 0; i < Math.min(list.size(), Design.MAX_LINES); i++) lines.add(list.getString(i));
        List<Integer> colors = new ArrayList<>();
        int[] raw = t.getIntArray("colors");
        for (int i = 0; i < Math.min(raw.length, Design.MAX_LINES); i++) colors.add(raw[i]);
        return new Design(lines, t.getInt("font"), t.getInt("weight"), t.getBoolean("hollow"), t.getInt("mode"), colors,
                t.getInt("color2"), t.getInt("fade"), t.getBoolean("outline"), t.getInt("outline_color"), t.getInt("reveal"),
                t.getInt("extra"), t.getBoolean("trail"), t.getBoolean("twinkle"), t.getInt("size"), t.getInt("detail"),
                t.getInt("hold"), t.getInt("height"), t.getBoolean("face_viewer"), t.getBoolean("pixel"), art(t), t.contains("art_size") ? t.getInt("art_size") : 16, t.getInt("style"));
    }
}
