package com.crafterscr.fireworks.registry;

import com.crafterscr.fireworks.CraftersFireworks;
import com.crafterscr.fireworks.item.DesignerItem;
import com.crafterscr.fireworks.item.TextRocketItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CraftersFireworks.MODID);

    public static final DeferredItem<BlockItem> SHOW_BOX = ITEMS.register("show_box", () -> new BlockItem(ModBlocks.SHOW_BOX.get(), new Item.Properties()));
    public static final DeferredItem<TextRocketItem> ROCKET = ITEMS.register("text_rocket", () -> new TextRocketItem(new Item.Properties()));
    /** Los de suelo usan otro objeto para distinguirlos de los cohetes en el inventario. */
    public static final DeferredItem<TextRocketItem> GROUND = ITEMS.register("ground_firework", () -> new TextRocketItem(new Item.Properties()));
    public static final DeferredItem<DesignerItem> DESIGNER = ITEMS.register("designer", () -> new DesignerItem(new Item.Properties().stacksTo(1)));

    private ModItems() { }
}
