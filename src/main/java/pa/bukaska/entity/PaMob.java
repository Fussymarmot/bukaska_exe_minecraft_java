package pa.bukaska.entity;

import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import pa.bukaska.Content;

/** Generic data-driven mob: every pa:* creature of the addon is an instance of this class configured by pa_content.json. */
public class PaMob extends PathfinderMob {
    private final int[] counters = new int[3];

    public PaMob(EntityType<? extends PaMob> type, Level level) {
        super(type, level);
        Content.Mob d = PaCommon.def(this);
        if (d != null) {
            if (d.xp != null) this.xpReward = d.xp.intValue();
            if (d.flying) {
                this.moveControl = new FlyingMoveControl(this, 10, true);
                this.setNoGravity(true);
            }
            if (d.open_doors && getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation g) g.setCanOpenDoors(true);
        }
    }

    @Override protected void registerGoals() { PaCommon.registerGoals(this, this.goalSelector, this.targetSelector); }

    @Override protected PathNavigation createNavigation(Level level) {
        Content.Mob d = PaCommon.def(this);
        if (d != null && d.flying) {
            FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
            nav.setCanOpenDoors(false);
            nav.setCanFloat(true);
            return nav;
        }
        return super.createNavigation(level);
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData data) {
        SpawnGroupData r = super.finalizeSpawn(level, difficulty, reason, data);
        PaCommon.equip(this, PaCommon.def(this));
        return r;
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!level().isClientSide()) PaCommon.serverTick(this, PaCommon.def(this), counters);
    }

    @Override public boolean fireImmune() { Content.Mob d = PaCommon.def(this); return d != null && d.fire_immune || super.fireImmune(); }

    @Override public boolean causeFallDamage(double distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        Content.Mob d = PaCommon.def(this);
        return !(d != null && d.flying) && super.causeFallDamage(distance, multiplier, source);
    }

    // torfytopets uses the drowned sound set in the addon (sounds.json)
    private boolean drowned() { Content.Mob d = PaCommon.def(this); return d != null && d.id.equals("torfytopets"); }
    @Override protected SoundEvent getAmbientSound() { return drowned() ? SoundEvents.DROWNED_AMBIENT : super.getAmbientSound(); }
    @Override protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource s) { return drowned() ? SoundEvents.DROWNED_HURT : super.getHurtSound(s); }
    @Override protected SoundEvent getDeathSound() { return drowned() ? SoundEvents.DROWNED_DEATH : super.getDeathSound(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { if (drowned()) playSound(SoundEvents.DROWNED_STEP, 0.15f, 1f); else super.playStepSound(pos, state); }
}
