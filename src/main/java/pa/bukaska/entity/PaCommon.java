package pa.bukaska.entity;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import pa.bukaska.BukaskaExe;
import pa.bukaska.Content;

/** Logic shared by PaMob and PaTrader (a trader has to extend AbstractVillager, so it cannot extend PaMob). */
public final class PaCommon {
    private PaCommon() {}

    public static Content.Mob def(Mob mob) {
        return Content.MOBS.get(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath());
    }

    public static AttributeSupplier.Builder attributes(Content.Mob m) {
        AttributeSupplier.Builder b = Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, m.health)
                .add(Attributes.MOVEMENT_SPEED, m.speed)
                .add(Attributes.ATTACK_DAMAGE, m.attack == null ? 0 : m.attack)
                .add(Attributes.FOLLOW_RANGE, m.follow_range != null ? m.follow_range : Math.max(16, m.target_radius))
                .add(Attributes.SCALE, m.scale);
        if (m.knockback_resistance != null) b.add(Attributes.KNOCKBACK_RESISTANCE, m.knockback_resistance);
        if (m.flying) b.add(Attributes.FLYING_SPEED, 0.4);
        return b;
    }

    public static void registerGoals(PathfinderMob mob, GoalSelector goals, GoalSelector targets) {
        Content.Mob d = def(mob);
        if (d == null) return;
        if (d.swim && !d.flying) goals.addGoal(0, new FloatGoal(mob));
        if (d.swell != null) goals.addGoal(1, new PaSwellGoal(mob, d.swell));
        if (d.panic) goals.addGoal(1, new PanicGoal(mob, 1.25));
        if (d.avoid != null && !d.avoid.families.isEmpty()) goals.addGoal(2, new PaAvoidGoal(mob, d.avoid));
        if (d.ranged != null) goals.addGoal(2, new PaRangedGoal(mob, d.ranged));
        if (d.flee_sun || d.burns_in_daylight) goals.addGoal(2, new FleeSunGoal(mob, 1.0));
        if (d.melee && d.attack != null) goals.addGoal(3, new MeleeAttackGoal(mob, 1.0, false));
        if (d.leap) goals.addGoal(3, new LeapAtTargetGoal(mob, 0.4f));
        if (d.open_doors || d.break_doors) goals.addGoal(4, new OpenDoorGoal(mob, true));
        if (d.stroll) goals.addGoal(6, d.flying ? new WaterAvoidingRandomFlyingGoal(mob, 1.0) : new WaterAvoidingRandomStrollGoal(mob, 1.0));
        if (d.look_at_player) goals.addGoal(7, new LookAtPlayerGoal(mob, Player.class, 8.0f));
        if (d.look_around) goals.addGoal(7, new RandomLookAroundGoal(mob));
        if (d.hurt_by) targets.addGoal(1, new HurtByTargetGoal(mob));
        if (d.targets != null && !d.targets.isEmpty()) targets.addGoal(2, new PaTargetGoal(mob, d));
    }

    /** True if `target` belongs to one of the (Bedrock) families listed. */
    public static boolean matchesFamily(LivingEntity target, List<String> fams) {
        for (String f : fams) {
            switch (f) {
                case "player" -> { if (target instanceof Player p && !p.isCreative() && !p.isSpectator()) return true; }
                case "villager", "wandering_trader" -> { if (target instanceof net.minecraft.world.entity.npc.villager.AbstractVillager) return true; }
                case "irongolem" -> { if (target instanceof net.minecraft.world.entity.animal.golem.IronGolem) return true; }
                case "snowgolem" -> { if (target instanceof net.minecraft.world.entity.animal.golem.SnowGolem) return true; }
                case "monster" -> { if (target instanceof net.minecraft.world.entity.monster.Monster) return true; }
                default -> {
                    if (target instanceof Mob m) {
                        Content.Mob md = def(m);
                        if (md != null && md.families.contains(f)) return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean sharesFamily(Mob a, LivingEntity b) {
        if (!(b instanceof Mob m)) return false;
        Content.Mob da = def(a), db = def(m);
        if (da == null || db == null) return false;
        for (String f : da.families) if (db.families.contains(f) && !f.equals("mob")) return true;
        return false;
    }

    /** equipment tables of the addon: one item per pool, the slot is derived from the item id */
    public static void equip(Mob mob, Content.Mob d) {
        if (d.equipment == null) return;
        for (List<Content.Pick> pool : d.equipment) {
            int total = 0;
            for (Content.Pick p : pool) total += Math.max(1, p.weight);
            int roll = mob.getRandom().nextInt(Math.max(1, total));
            for (Content.Pick p : pool) {
                roll -= Math.max(1, p.weight);
                if (roll < 0) {
                    if (p.item != null && !p.item.equals("minecraft:air")) {
                        var item = BuiltInRegistries.ITEM.get(net.minecraft.resources.Identifier.parse(p.item));
                        if (item.isPresent()) {
                            ItemStack st = new ItemStack(item.get().value());
                            String path = p.item.substring(p.item.indexOf(':') + 1);
                            EquipmentSlot slot = path.endsWith("_helmet") ? EquipmentSlot.HEAD : path.endsWith("_chestplate") ? EquipmentSlot.CHEST
                                    : path.endsWith("_leggings") ? EquipmentSlot.LEGS : path.endsWith("_boots") ? EquipmentSlot.FEET
                                    : path.equals("shield") ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
                            if (mob.getItemBySlot(slot).isEmpty()) mob.setItemSlot(slot, st);
                        }
                    }
                    break;
                }
            }
        }
    }

    /** per-tick server logic: spawn_entity, area_attack, break_blocks, burns_in_daylight */
    public static void serverTick(Mob mob, Content.Mob d, int[] counters) {
        if (!(mob.level() instanceof ServerLevel level) || d == null) return;
        // counters[0] = spawn timer, counters[1] = spawn done, counters[2] = generic
        if (d.spawn_entity != null && counters[1] == 0) {
            if (counters[0] == 0) counters[0] = Math.max(1, (d.spawn_entity.wait_min + mob.getRandom().nextInt(Math.max(1, d.spawn_entity.wait_max - d.spawn_entity.wait_min + 1)))) * 20;
            if (--counters[0] <= 0) {
                EntityType<?> t = BukaskaExe.TYPES.get(d.spawn_entity.id);
                if (t != null) for (int i = 0; i < d.spawn_entity.count; i++) t.spawn(level, mob.blockPosition(), EntitySpawnReason.MOB_SUMMONED);
                if (d.spawn_entity.single_use) counters[1] = 1;
            }
        }
        if (d.area_attack != null && mob.tickCount % 10 == 0) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(d.area_attack.range),
                    x -> x != mob && !(x instanceof Player) && !sharesFamily(mob, x))) {
                e.hurtServer(level, mob.damageSources().mobAttack(mob), d.area_attack.damage);
            }
        }
        if (d.break_blocks != null && !d.break_blocks.isEmpty() && mob.getTarget() != null && mob.tickCount % 20 == 0) {
            BlockPos front = mob.blockPosition().relative(mob.getDirection());
            for (BlockPos p : new BlockPos[]{front, front.above()}) {
                BlockState st = level.getBlockState(p);
                String path = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
                for (String allowed : d.break_blocks) {
                    if (path.equals(allowed) || path.endsWith("_" + allowed) || (allowed.equals("planks") && path.endsWith("_planks"))) {
                        level.destroyBlock(p, true, mob);
                        break;
                    }
                }
            }
        }
        if (d.burns_in_daylight && level.isBrightOutside() && !level.isRaining() && level.canSeeSky(mob.blockPosition())) mob.igniteForSeconds(8);
        if (d.teleport && mob.getTarget() != null && mob.tickCount % 100 == 0 && mob.getRandom().nextInt(3) == 0) {
            mob.teleportTo(mob.getX() + (mob.getRandom().nextDouble() - 0.5) * 16, mob.getY(), mob.getZ() + (mob.getRandom().nextDouble() - 0.5) * 16);
        }
    }
}
