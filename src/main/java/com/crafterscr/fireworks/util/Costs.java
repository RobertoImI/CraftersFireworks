package com.crafterscr.fireworks.util;

import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Materiales en supervivencia. En creativo los cohetes son gratis. */
public final class Costs {
    public record Need(ItemStack icon, Predicate<ItemStack> test, int count) { }

    private Costs() { }

    public static List<Need> of(Firework f, int count) {
        List<Need> out = new ArrayList<>();
        if (f instanceof Design d) {
            add(out, Items.PAPER, count);
            if (d.style() == Design.DRONES) add(out, Items.REDSTONE, count * 2);
            else add(out, Items.GUNPOWDER, count * (d.height() > 55 ? 3 : d.height() > 28 ? 2 : 1));
            if (d.style() == Design.SMOKE) add(out, Items.COAL, (count + 3) / 4);
            out.add(new Need(new ItemStack(Items.RED_DYE), s -> s.getItem() instanceof DyeItem, (count + 7) / 8));
            return out;
        }
        if (f instanceof Ground g) {
            add(out, Items.PAPER, count);
            add(out, Items.GUNPOWDER, count * (1 + g.seconds() / 10));
            out.add(new Need(new ItemStack(Items.RED_DYE), s -> s.getItem() instanceof DyeItem, (count + 7) / 8));
            return out;
        }
        // Igual que en la mesa de trabajo: cada tanda da 3 cohetes y gasta una estrella de cada tipo
        Shell s = (Shell) f;
        int batch = (count + 2) / 3, powder = 0, trail = 0, twinkle = 0;
        int[] shapes = new int[Shell.SHAPES], dyes = new int[16];
        for (Shell.Star st : s.stars()) {
            powder++;
            shapes[st.shape()]++;
            if (st.trail()) trail++;
            if (st.twinkle()) twinkle++;
            for (int c : st.colors()) dyes[c]++;
            for (int c : st.fades()) dyes[c]++;
        }
        add(out, Items.PAPER, batch);
        add(out, Items.GUNPOWDER, batch * (s.flightLevel() + powder * s.size()));
        add(out, Items.FIRE_CHARGE, batch * shapes[Shell.LARGE]);
        add(out, Items.GOLD_NUGGET, batch * shapes[Shell.STAR]);
        if (shapes[Shell.CREEPER] > 0) out.add(new Need(new ItemStack(Items.CREEPER_HEAD), i -> i.is(ItemTags.SKULLS), batch * shapes[Shell.CREEPER]));
        add(out, Items.FEATHER, batch * shapes[Shell.BURST]);
        add(out, Items.GLOW_BERRIES, batch * shapes[Shell.WILLOW]);
        add(out, Items.BAMBOO, batch * shapes[Shell.PALM]);
        add(out, Items.QUARTZ, batch * shapes[Shell.CROSSETTE]);
        add(out, Items.FLINT, batch * shapes[Shell.THUNDER]);
        add(out, Items.COAL, batch * shapes[Shell.SMOKE]);
        add(out, Items.HONEYCOMB, batch * shapes[Shell.BEES]);
        add(out, Items.DIAMOND, batch * trail);
        add(out, Items.GLOWSTONE_DUST, batch * twinkle);
        for (int i = 0; i < 16; i++) if (dyes[i] > 0) add(out, DyeItem.byColor(DyeColor.byId(i)), batch * dyes[i]);
        return out;
    }

    private static void add(List<Need> out, Item item, int n) {
        if (n > 0) out.add(new Need(new ItemStack(item), s -> s.is(item), n));
    }

    public static int have(Player player, Predicate<ItemStack> what) {
        Inventory inv = player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (what.test(inv.getItem(i))) n += inv.getItem(i).getCount();
        return n;
    }

    public static boolean canPay(Player p, Firework f, int count) {
        if (p.getAbilities().instabuild) return true;
        for (Need n : of(f, count)) if (have(p, n.test()) < n.count()) return false;
        return true;
    }

    public static void pay(Player p, Firework f, int count) {
        if (p.getAbilities().instabuild) return;
        Inventory inv = p.getInventory();
        for (Need need : of(f, count)) {
            int n = need.count();
            for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (!need.test().test(s)) continue;
                int k = Math.min(n, s.getCount());
                s.shrink(k);
                n -= k;
            }
        }
        inv.setChanged();
    }
}
