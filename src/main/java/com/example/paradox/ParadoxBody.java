package com.example.paradox;

import com.example.paradox.being.Presence;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

public class ParadoxBody extends Mob {
    public ParadoxBody(EntityType<? extends ParadoxBody> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        setInvulnerable(true);
    }

    public boolean own;
    private final EntityType<?> kind = super.getType();

    @Override public EntityType<?> getType() { return kind != null ? kind : super.getType(); }

    @Override public void tick() {
        Level l = level();
        if (l != null && l.isClientSide()) super.tick();
        else tickCount++;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        Level l = level();
        if (l == null || !l.isClientSide()) Presence.struck(source);
        return false;
    }

    @Override public Component getName() { return Component.literal("Paradox"); }
    @Override public float getHealth() { return 1024.0F; }
    @Override public void setHealth(float health) {}
    @Override public boolean isDeadOrDying() { return false; }
    @Override public boolean isAlive() { return !isRemoved(); }
    @Override public boolean isInvulnerableTo(DamageSource source) { return true; }
    @Override public void kill() {}
    @Override public void die(DamageSource source) {}
    @Override public boolean addEffect(MobEffectInstance effect, Entity from) { return false; }
    @Override public void push(Entity other) {}
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void checkDespawn() {}
    @Override public boolean shouldBeSaved() { return false; }

    @Override public void remove(RemovalReason reason) {
        Level l = level();
        if (l != null && l.getServer() != null && !l.getServer().isSameThread()) return;
        if (Presence.lets(this, reason)) super.remove(reason);
    }
}
