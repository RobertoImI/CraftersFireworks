package com.crafterscr.fireworks.registry;

import com.crafterscr.fireworks.CraftersFireworks;
import com.crafterscr.fireworks.entity.TextRocketEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, CraftersFireworks.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<TextRocketEntity>> TEXT_ROCKET = ENTITIES.register("text_rocket",
            () -> EntityType.Builder.<TextRocketEntity>of(TextRocketEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(12).updateInterval(20).noSave().build("text_rocket"));

    private ModEntities() { }
}
