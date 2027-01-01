package com.crafterscr.fireworks.registry;

import com.crafterscr.fireworks.CraftersFireworks;
import com.crafterscr.fireworks.block.ShowBoxBlock;
import com.crafterscr.fireworks.block.ShowBoxBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CraftersFireworks.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CraftersFireworks.MODID);

    public static final DeferredBlock<ShowBoxBlock> SHOW_BOX = BLOCKS.register("show_box", () -> new ShowBoxBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BARREL)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShowBoxBlockEntity>> SHOW_BOX_ENTITY = BLOCK_ENTITIES.register("show_box",
            () -> BlockEntityType.Builder.of(ShowBoxBlockEntity::new, SHOW_BOX.get()).build(null));

    private ModBlocks() { }
}
