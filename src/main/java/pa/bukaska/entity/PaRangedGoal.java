package pa.bukaska.entity;

import java.util.EnumSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.phys.Vec3;
import pa.bukaska.BukaskaExe;
import pa.bukaska.Content;

/** minecraft:behavior.ranged_attack + minecraft:shooter. */
public class PaRangedGoal extends Goal {
    private final Mob mob;
    private final Content.Ranged cfg;
    private int cooldown;

    public PaRangedGoal(Mob mob, Content.Ranged cfg) {
        this.mob = mob; this.cfg = cfg;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean canUse() { LivingEntity t = mob.getTarget(); return t != null && t.isAlive(); }

    @Override public void tick() {
        LivingEntity t = mob.getTarget();
        if (t == null) return;
        double d2 = mob.distanceToSqr(t);
        mob.getLookControl().setLookAt(t, 30, 30);
        boolean los = mob.getSensing().hasLineOfSight(t);
        if (d2 > cfg.radius * cfg.radius * 0.5 || !los) mob.getNavigation().moveTo(t, 1.0); else mob.getNavigation().stop();
        if (--cooldown <= 0 && los && d2 < cfg.radius * cfg.radius && mob.level() instanceof ServerLevel level) {
            shoot(level, t);
            float span = Math.max(0, cfg.interval_max - cfg.interval_min);
            cooldown = (int) ((cfg.interval_min + mob.getRandom().nextFloat() * span) * 20) + 1;
        }
    }

    private void shoot(ServerLevel level, LivingEntity t) {
        Vec3 dir = new Vec3(t.getX() - mob.getX(), t.getEyeY() - mob.getEyeY(), t.getZ() - mob.getZ()).normalize();
        String kind = cfg.projectile;
        if (kind.startsWith("pa:")) {
            EntityType<?> et = BukaskaExe.TYPES.get(kind.substring(3));
            if (et != null && et.create(level, EntitySpawnReason.MOB_SUMMONED) instanceof PaBullet b) {
                b.fire(mob, dir);
                level.addFreshEntity(b);
            }
        } else if (kind.equals("wither_skull")) {
            WitherSkull s = new WitherSkull(level, mob, dir);
            s.setPos(mob.getX() + dir.x, mob.getEyeY() + dir.y * 0.5, mob.getZ() + dir.z);
            level.addFreshEntity(s);
        } else {
            SmallFireball f = new SmallFireball(level, mob, dir);
            f.setPos(mob.getX() + dir.x, mob.getEyeY() + dir.y * 0.5, mob.getZ() + dir.z);
            level.addFreshEntity(f);
        }
    }
}
