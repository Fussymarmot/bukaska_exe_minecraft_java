package pa.bukaska.entity;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import pa.bukaska.Content;

/** minecraft:behavior.avoid_mob_type (family based). */
public class PaAvoidGoal extends Goal {
    private final PathfinderMob mob;
    private final Content.Avoid avoid;
    private LivingEntity threat;

    public PaAvoidGoal(PathfinderMob mob, Content.Avoid avoid) {
        this.mob = mob; this.avoid = avoid;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override public boolean canUse() {
        List<LivingEntity> l = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(avoid.dist),
                e -> e != mob && e.isAlive() && PaCommon.matchesFamily(e, avoid.families));
        threat = l.stream().min(java.util.Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        if (threat == null) return false;
        Vec3 away = DefaultRandomPos.getPosAway(mob, 16, 7, threat.position());
        return away != null && threat.distanceToSqr(away.x, away.y, away.z) > threat.distanceToSqr(mob);
    }

    @Override public void start() {
        Vec3 away = DefaultRandomPos.getPosAway(mob, 16, 7, threat.position());
        if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, mob.distanceToSqr(threat) < 49 ? avoid.sprint : avoid.walk);
    }

    @Override public boolean canContinueToUse() { return !mob.getNavigation().isDone(); }
}
