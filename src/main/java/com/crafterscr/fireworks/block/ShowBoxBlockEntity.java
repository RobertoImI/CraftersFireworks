package com.crafterscr.fireworks.block;

import com.crafterscr.fireworks.Config;
import com.crafterscr.fireworks.entity.TextRocketEntity;
import com.crafterscr.fireworks.firework.Show;
import com.crafterscr.fireworks.network.ExplodePayload;
import com.crafterscr.fireworks.registry.ModBlocks;
import com.crafterscr.fireworks.registry.ModComponents;
import com.crafterscr.fireworks.storage.DesignData;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ShowBoxBlockEntity extends BlockEntity {
    /** Cajas en marcha en el servidor, para respetar el límite. */
    private static final Set<ShowBoxBlockEntity> RUNNING = Collections.newSetFromMap(new WeakHashMap<>());

    private Show show = Show.EMPTY;
    private UUID owner;
    /** Ticks desde el inicio, o -1 si está detenido. */
    private int time = -1;
    private int next;
    /** Cuándo sale cada paso; se calcula al comenzar. */
    private int[] ticks = {};
    /** Número de esta función, para que los drones de una caja no se mezclen con los de otra. */
    private int run;
    /** Ticks que faltan de la cuenta regresiva. */
    private int countdown;

    public ShowBoxBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.SHOW_BOX_ENTITY.get(), pos, state); }

    public Show getShow() { return show; }
    public boolean isRunning() { return time >= 0; }

    public void setShow(Show s) {
        if (!s.equals(show)) stop();
        show = s;
        setChanged();
    }

    public void setOwner(UUID id) { owner = id; setChanged(); }

    /** Un operador o alguien en creativo; también quien la colocó, si el servidor lo permite. */
    public boolean canEdit(Player p) {
        return p.getAbilities().instabuild || p.hasPermissions(2)
                || Config.BOX_ACCESS.get() == Config.BoxAccess.OWNER && p.getUUID().equals(owner);
    }

    /** Devuelve false si ya hay demasiados espectáculos en marcha. */
    public boolean start() {
        if (show.steps().isEmpty()) return true;
        if (!RUNNING.contains(this) && RUNNING.size() >= Config.MAX_SHOWS.get()) return false;
        RUNNING.add(this);
        time = 0;
        next = 0;
        ticks = show.ticks();
        newRun();
        countdown = show.timer() * 20;
        return true;
    }

    private void newRun() { run = (1 + level.random.nextInt(1_000_000)) * 1024; }

    public void stop() {
        time = -1;
        countdown = 0;
        RUNNING.remove(this);
    }

    /** Al romper la caja o descargarse su zona deja de contar. */
    @Override
    public void setRemoved() {
        RUNNING.remove(this);
        super.setRemoved();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ShowBoxBlockEntity box) {
        if (box.time < 0) return;
        if (box.countdown > 0) {
            if (box.countdown % 20 == 0) box.announce(level, pos, box.countdown / 20);
            box.countdown--;
            return;
        }
        float yaw = state.getValue(ShowBoxBlock.FACING).toYRot() + 180F;
        while (box.next < box.ticks.length && box.ticks[box.next] <= box.time) {
            int step = box.next++;
            Show.Step s = box.show.steps().get(step);
            if (s.firework().isBlank()) continue;
            for (int i = 0; i < s.count(); i++) {
                // Los drones siguen con el mismo grupo de una figura a la otra
                ExplodePayload.Link link = s.drones() ? new ExplodePayload.Link(box.run + box.show.leader(step) * 16 + i, box.show.stay(step, i, box.ticks)) : ExplodePayload.Link.NONE;
                TextRocketEntity.launch(level, s.firework(), pos.getX() + .5, pos.getY() + 1.1, pos.getZ() + .5, yaw, 0, s.offset(i), link);
            }
        }
        box.time++;
        if (box.next >= box.ticks.length) {
            // Al repetir se deja una pausa para que terminen las últimas explosiones
            if (!box.show.loop() || !Config.ALLOW_LOOP.get()) box.stop();
            else if (box.time > box.show.length(box.ticks)) {
                // Las repeticiones no vuelven a esperar el temporizador
                box.time = 0;
                box.next = 0;
                box.newRun();
            }
        }
    }

    /** Avisa cuánto falta solo a quienes pueden manejar la caja, para que al público le llegue de sorpresa. */
    private void announce(Level level, BlockPos pos, int seconds) {
        Component text = Component.translatable("crafters_fireworks.show.countdown", String.format("%d:%02d", seconds / 60, seconds % 60));
        for (Player p : level.players())
            if (canEdit(p) && p.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) < 128 * 128) {
                p.displayClientMessage(text, true);
                if (seconds <= 5) p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, .5F, .8F);
            }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("show", DesignData.showToTag(show));
        if (owner != null) tag.putUUID("owner", owner);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        show = DesignData.showFromTag(tag.getCompound("show"));
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
    }

    // Así la caja conserva el espectáculo al romperla y volverla a colocar
    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        Show s = input.get(ModComponents.SHOW.get());
        if (s != null) show = s;
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (!show.steps().isEmpty()) builder.set(ModComponents.SHOW.get(), show);
    }
}
