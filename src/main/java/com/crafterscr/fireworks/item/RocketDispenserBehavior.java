package com.crafterscr.fireworks.item;

import com.crafterscr.fireworks.entity.TextRocketEntity;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;

/** Los dispensadores lanzan el cohete: sirve para programar espectáculos con redstone. */
public class RocketDispenserBehavior extends DefaultDispenseItemBehavior {
    @Override
    protected ItemStack execute(BlockSource source, ItemStack stack) {
        var pos = DispenserBlock.getDispensePosition(source);
        // El texto se lee mirando hacia el frente del dispensador
        float yaw = source.state().getValue(DispenserBlock.FACING).toYRot() + 180F;
        TextRocketEntity.launch(source.level(), FireworkItems.fireworkOf(stack), pos.x(), pos.y(), pos.z(), yaw, 0, 0);
        stack.shrink(1);
        return stack;
    }
}
