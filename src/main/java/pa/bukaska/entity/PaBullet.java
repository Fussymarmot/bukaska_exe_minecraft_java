package pa.bukaska.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import pa.bukaska.Content;

/**
 * Bedrock "projectile" entities (pa:*_bullet). Implemented as a (non-AI) Mob so that the same Bedrock model renderer can draw
 * them; movement, gravity, block and entity collision are done by hand.
 */
public class PaBullet extends Mob {
    private Entity shooter;
    private int life;

    public PaBullet(EntityType<? extends PaBullet> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.noPhysics = false;
    }

    private Content.Projectile cfg() {
        return Content.PROJECTILES.get(BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath());
    }

    public void fire(Entity owner, Vec3 dir) {
        this.shooter = owner;
        Content.Projectile c = cfg();
        this.setPos(owner.getX() + dir.x * 0.8, owner.getEyeY() - 0.1 + dir.y * 0.8, owner.getZ() + dir.z * 0.8);
        this.setDeltaMovement(dir.scale(c.power));
        this.setYRot((float) (Math.atan2(-dir.x, dir.z) * 57.2958));
        this.setXRot((float) (-Math.atan2(dir.y, Math.hypot(dir.x, dir.z)) * 57.2958));
    }

    @Override public boolean isPushable() { return false; }
    @Override public boolean isInvulnerable() { return true; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
    @Override public boolean canBeCollidedWith(Entity other) { return false; }
    @Override public boolean removeWhenFarAway(double d) { return true; }

    @Override public void tick() {
        super.tick();
        Content.Projectile c = cfg();
        if (c == null) return;
        Vec3 v = getDeltaMovement().add(0, -c.gravity, 0);
        Vec3 from = position(), to = from.add(v);
        if (!level().isClientSide() && level() instanceof ServerLevel sl) {
            if (++life > 200) { discard(); return; }
            BlockHitResult bh = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            LivingEntity hit = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(v).inflate(0.3),
                    e -> e != shooter && e != this && !(e instanceof PaBullet) && e.isAlive() && !(e instanceof Player p && p.isSpectator()))) {
                double d = e.distanceToSqr(from);
                if (d < best) { best = d; hit = e; }
            }
            if (hit != null) { onHitEntity(sl, c, hit); if (c.destroy_on_hit) { onImpact(sl, c); return; } }
            if (bh.getType() == HitResult.Type.BLOCK) { onImpact(sl, c); return; }
        }
        setDeltaMovement(v);
        setPos(to.x, to.y, to.z);
        setYRot((float) (Math.atan2(-v.x, v.z) * 57.2958));
        setXRot((float) (-Math.atan2(v.y, Math.hypot(v.x, v.z)) * 57.2958));
    }

    private void onHitEntity(ServerLevel sl, Content.Projectile c, LivingEntity e) {
        DamageSource src = shooter instanceof LivingEntity le ? damageSources().mobProjectile(this, le) : damageSources().generic();
        if (c.damage > 0) e.hurtServer(sl, src, c.damage);
        if (c.effect != null) {
            BuiltInRegistries.MOB_EFFECT.get(net.minecraft.resources.Identifier.withDefaultNamespace(c.effect.effect))
                    .ifPresent(h -> e.addEffect(new MobEffectInstance(h, c.effect.ticks, c.effect.amp)));
        }
        Vec3 push = getDeltaMovement().normalize().scale(0.4);
        e.push(push.x, 0.1, push.z);
    }

    private void onImpact(ServerLevel sl, Content.Projectile c) {
        if (c.explode != null) {
            sl.explode(this, getX(), getY(), getZ(), c.explode.power, c.explode.fire,
                    c.explode.blocks ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE);
        }
        discard();
    }
}
