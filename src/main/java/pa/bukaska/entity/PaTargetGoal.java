package pa.bukaska.entity;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import pa.bukaska.Content;

/** minecraft:behavior.nearest_attackable_target with Bedrock "families" filters. */
public class PaTargetGoal extends TargetGoal {
    private final Content.Mob def;
    private LivingEntity found;

    public PaTargetGoal(Mob mob, Content.Mob def) {
        super(mob, def.target_must_see);
        this.def = def;
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override public boolean canUse() {
        if (mob.getRandom().nextInt(10) != 0) return false;
        double r = Math.min(def.target_radius, mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE));
        List<LivingEntity> list = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(r),
                e -> e != mob && e.isAlive() && PaCommon.matchesFamily(e, def.targets) && !PaCommon.sharesFamily(mob, e)
                        && (!def.target_must_see || mob.getSensing().hasLineOfSight(e)));
        found = list.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        return found != null;
    }

    @Override public void start() {
        mob.setTarget(found);
        super.start();
    }
}
