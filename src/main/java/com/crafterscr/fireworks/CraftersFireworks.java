package com.crafterscr.fireworks;

import com.crafterscr.fireworks.core.Art;
import com.crafterscr.fireworks.core.Design;
import com.crafterscr.fireworks.core.Firework;
import com.crafterscr.fireworks.core.Shell;
import com.crafterscr.fireworks.core.Show;
import com.crafterscr.fireworks.show.ShowBoxBlock;
import com.crafterscr.fireworks.show.ShowBoxBlockEntity;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(CraftersFireworks.MODID)
public class CraftersFireworks {
    public static final String MODID = "crafters_fireworks";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Design>> DESIGN = COMPONENTS.registerComponentType("design",
            b -> b.persistent(DesignData.CODEC).networkSynchronized(DesignData.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Shell>> SHELL = COMPONENTS.registerComponentType("shell",
            b -> b.persistent(DesignData.SHELL_CODEC).networkSynchronized(DesignData.SHELL_STREAM));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Show>> SHOW = COMPONENTS.registerComponentType("show",
            b -> b.persistent(DesignData.SHOW_CODEC).networkSynchronized(DesignData.SHOW_STREAM));

    public static final DeferredBlock<ShowBoxBlock> SHOW_BOX = BLOCKS.register("show_box", () -> new ShowBoxBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BARREL)));
    public static final DeferredItem<BlockItem> SHOW_BOX_ITEM = ITEMS.register("show_box", () -> new BlockItem(SHOW_BOX.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShowBoxBlockEntity>> SHOW_BOX_ENTITY = BLOCK_ENTITIES.register("show_box",
            () -> BlockEntityType.Builder.of(ShowBoxBlockEntity::new, SHOW_BOX.get()).build(null));

    public static final DeferredItem<TextRocketItem> ROCKET = ITEMS.register("text_rocket", () -> new TextRocketItem(new Item.Properties()));
    public static final DeferredItem<DesignerItem> DESIGNER = ITEMS.register("designer", () -> new DesignerItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<EntityType<?>, EntityType<TextRocketEntity>> ROCKET_ENTITY = ENTITIES.register("text_rocket",
            () -> EntityType.Builder.<TextRocketEntity>of(TextRocketEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(12).updateInterval(20).noSave().build("text_rocket"));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.crafters_fireworks"))
            .icon(() -> new ItemStack(ROCKET.get()))
            .displayItems((params, out) -> {
                out.accept(DESIGNER.get());
                out.accept(SHOW_BOX_ITEM.get());
                out.accept(box(Show.example(), "example"));
                for (Firework f : List.of(Design.welcome(), Design.congrats(), Design.crafters(), Design.party(), Design.drawing(Art.flower(), 20, Design.NONE), Shell.star(), Shell.creeper(), Shell.grand())) out.accept(rocket(f, 1));
            }).build());

    public CraftersFireworks(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT);
        container.registerConfig(ModConfig.Type.SERVER, Config.SERVER);
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ITEMS.register(bus);
        COMPONENTS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        bus.addListener(Net::register);
        bus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // Los dispensadores lanzan el cohete: sirve para programar espectáculos con redstone
        event.enqueueWork(() -> DispenserBlock.registerBehavior(ROCKET.get(), new DefaultDispenseItemBehavior() {
            @Override
            protected ItemStack execute(BlockSource source, ItemStack stack) {
                var pos = DispenserBlock.getDispensePosition(source);
                // El texto se lee mirando hacia el frente del dispensador
                float yaw = source.state().getValue(DispenserBlock.FACING).toYRot() + 180F;
                TextRocketEntity.launch(source.level(), fireworkOf(stack), pos.x(), pos.y(), pos.z(), yaw, 0, 0);
                stack.shrink(1);
                return stack;
            }
        }));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    private static ItemStack box(Show show, String name) {
        ItemStack stack = new ItemStack(SHOW_BOX_ITEM.get());
        stack.set(SHOW.get(), show);
        stack.set(DataComponents.ITEM_NAME, Component.translatable("crafters_fireworks.box." + name));
        return stack;
    }

    /** Cohete del mod con cualquier fuego artificial dentro. */
    public static ItemStack rocket(Firework f, int count) {
        ItemStack stack = new ItemStack(ROCKET.get(), count);
        if (f instanceof Design d) stack.set(DESIGN.get(), d);
        else stack.set(SHELL.get(), (Shell) f);
        return stack;
    }

    /** Lo que recibe el jugador: los normales de tamaño 1 son cohetes de Minecraft auténticos. */
    public static ItemStack product(Firework f, int count) {
        if (!(f instanceof Shell s) || s.size() > 1) return rocket(f, count);
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET, count);
        stack.set(DataComponents.FIREWORKS, Vanilla.toFireworks(s));
        return stack;
    }

    public static boolean isFirework(ItemStack stack) {
        if (stack.is(ROCKET.get())) return true;
        var f = stack.get(DataComponents.FIREWORKS);
        return stack.is(Items.FIREWORK_ROCKET) && f != null && !f.explosions().isEmpty();
    }

    public static Firework fireworkOf(ItemStack stack) {
        Shell shell = stack.get(SHELL.get());
        if (shell != null) return shell;
        var f = stack.get(DataComponents.FIREWORKS);
        if (stack.is(Items.FIREWORK_ROCKET) && f != null && !f.explosions().isEmpty()) return Vanilla.fromFireworks(f);
        return stack.getOrDefault(DESIGN.get(), Design.welcome());
    }
}
