package pa.bukaska.entity;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import pa.bukaska.Content;

/** minecraft:behavior.swell + minecraft:explode (creeper-like). */
public class PaSwellGoal extends Goal {
    private final PathfinderMob mob;
    private final Content.Swell cfg;
    private int fuse;

    public PaSwellGoal(PathfinderMob mob, Content.Swell cfg) {
        this.mob = mob; this.cfg = cfg;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override public boolean canUse() {
        LivingEntity t = mob.getTarget();
        return t != null && (fuse > 0 || mob.distanceToSqr(t) < cfg.start * cfg.start);
    }

    @Override public void start() { mob.getNavigation().stop(); }

    @Override public void tick() {
        LivingEntity t = mob.getTarget();
        if (t == null || mob.distanceToSqr(t) > cfg.stop * cfg.stop) { fuse = Math.max(0, fuse - 1); return; }
        mob.getNavigation().stop();
        if (++fuse >= (int) (cfg.fuse * 20)) {
            mob.level().explode(mob, mob.getX(), mob.getY(0.5), mob.getZ(), cfg.power, cfg.fire, Level.ExplosionInteraction.MOB);
            mob.discard();
        }
    }
}
