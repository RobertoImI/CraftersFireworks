package com.crafterscr.fireworks.entity;

import com.crafterscr.fireworks.Config;
import com.crafterscr.fireworks.client.render.SkyRenderer;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.item.FireworkItems;
import com.crafterscr.fireworks.network.ExplodePayload;
import com.crafterscr.fireworks.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.network.PacketDistributor;

/** Cohete que sube siguiendo una curva fija y avisa a los jugadores cercanos al explotar. */
public class TextRocketEntity extends Entity implements ItemSupplier {
    private static final EntityDataAccessor<ItemStack> STACK = SynchedEntityData.defineId(TextRocketEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Float> FORWARD = SynchedEntityData.defineId(TextRocketEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> YAW = SynchedEntityData.defineId(TextRocketEntity.class, EntityDataSerializers.FLOAT);

    private static final EntityDataAccessor<Float> SIDE = SynchedEntityData.defineId(TextRocketEntity.class, EntityDataSerializers.FLOAT);

    private double startX, startY, startZ;
    private boolean started;
    private int flight;

    public TextRocketEntity(EntityType<? extends TextRocketEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void launch(Level level, Firework f, double x, double y, double z, float yaw, float forward, float side) { launch(level, f, x, y, z, yaw, forward, side, ExplodePayload.Link.NONE); }

    /** link solo importa si son drones. */
    public static void launch(Level level, Firework f, double x, double y, double z, float yaw, float forward, float side, ExplodePayload.Link link) {
        if (!f.launched()) {
            ignite(level, f, x, y, z, yaw, forward, side, link);
            return;
        }
        TextRocketEntity e = new TextRocketEntity(ModEntities.TEXT_ROCKET.get(), level);
        e.setPos(x, y, z);
        e.entityData.set(STACK, FireworkItems.rocket(f, 1));
        e.entityData.set(FORWARD, forward);
        e.entityData.set(YAW, yaw);
        e.entityData.set(SIDE, side);
        level.addFreshEntity(e);
        level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.AMBIENT, 3.0F, 1.0F);
    }

    /** Los de suelo, los drones y el humo que sale de abajo no necesitan cohete: se avisa a los jugadores y cada uno los dibuja. */
    private static void ignite(Level level, Firework f, double x, double y, double z, float yaw, float forward, float side, ExplodePayload.Link link) {
        if (!(level instanceof ServerLevel server)) return;
        double r = Math.toRadians(yaw), px = x - Math.sin(r) * forward - Math.cos(r) * side, pz = z + Math.cos(r) * forward - Math.sin(r) * side, py = y;
        if (forward != 0 || side != 0) {
            // Seguir el terreno si la diferencia es pequeña; con un techo o un barranco se queda al mismo nivel
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(px), (int) Math.floor(pz));
            if (Math.abs(ground - y) <= 6) py = ground;
        }
        // Los drones y el humo salen del piso, pero su figura se dibuja arriba
        py += f.altitude();
        PacketDistributor.sendToPlayersNear(server, null, px, py, pz, Config.VIEW_DISTANCE.get(), new ExplodePayload(f, px, py, pz, yaw, link));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STACK, ItemStack.EMPTY);
        builder.define(FORWARD, 0F);
        builder.define(YAW, 0F);
        builder.define(SIDE, 0F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!started) {
            started = true;
            startX = getX(); startY = getY(); startZ = getZ();
        }
        Firework d = FireworkItems.fireworkOf(getItem());
        // Se prepara la explosión mientras el cohete sube, para que no haya un tirón al abrirse
        if (flight == 0 && level().isClientSide) {
            SkyRenderer.prepare(d);
            if (d.smoke()) SkyRenderer.trail(d, position(), entityData.get(YAW), entityData.get(FORWARD), entityData.get(SIDE));
        }
        flight++;
        float life = d.rise(), u = Math.min(1F, flight / life);
        double up = d.height() * (1 - Math.pow(1 - u, 1.7)), out = entityData.get(FORWARD) * u, side = entityData.get(SIDE) * u;
        double yaw = Math.toRadians(entityData.get(YAW));
        setPos(startX - Math.sin(yaw) * out - Math.cos(yaw) * side, startY + up, startZ + Math.cos(yaw) * out - Math.sin(yaw) * side);

        if (level().isClientSide) {
            // El de humo no echa chispas: su estela la dibuja SkyRenderer
            for (int i = 0; i < 2 && !d.smoke(); i++)
                level().addParticle(ParticleTypes.FIREWORK, true, getX(), getY() - i * .4, getZ(),
                        random.nextGaussian() * .04, -.12 - random.nextDouble() * .1, random.nextGaussian() * .04);
        } else if (u >= 1F || flight > 3 && entityData.get(SIDE) == 0F && !level().noCollision(this)) {
            explode(d);
        }
    }

    private void explode(Firework d) {
        if (level() instanceof ServerLevel server)
            PacketDistributor.sendToPlayersNear(server, null, getX(), getY(), getZ(), Config.VIEW_DISTANCE.get(), new ExplodePayload(d, getX(), getY(), getZ(), entityData.get(YAW), ExplodePayload.Link.NONE));
        discard();
    }

    // El cliente calcula la misma curva: ignorar las correcciones evita tirones
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) { }

    @Override
    public void lerpMotion(double x, double y, double z) { }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }

    @Override
    public ItemStack getItem() { return entityData.get(STACK); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) { }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) { }
}
