package pa.bukaska.entity;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import pa.bukaska.Content;

/**
 * Entities of the addon with a trade_table (alkaeh, bariga, bomj22, prorab, dingle).
 * NOTE: the abstract AbstractVillager hooks changed between releases (updateTrades / rewardTradeXp);
 * if the compiler complains about them, adjust the two methods marked below.
 */
public class PaTrader extends AbstractVillager {
    private final int[] counters = new int[3];

    public PaTrader(EntityType<? extends PaTrader> type, Level level) { super(type, level); }

    @Override protected void registerGoals() {
        this.goalSelector.addGoal(0, new TradeWithPlayerGoal(this));
        this.goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        PaCommon.registerGoals(this, this.goalSelector, this.targetSelector);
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

    // ---- adjust here if the signature differs in your Minecraft version ----
    @Override protected void updateTrades(ServerLevel level) {
        Content.Mob d = PaCommon.def(this);
        if (d == null || d.trades == null) return;
        MerchantOffers offers = this.getOffers();
        for (Content.Trade t : d.trades) {
            Optional<net.minecraft.core.Holder.Reference<net.minecraft.world.item.Item>> give = BuiltInRegistries.ITEM.get(Identifier.parse(t.gives.item));
            var a = BuiltInRegistries.ITEM.get(Identifier.parse(t.wants.get(0).item));
            if (give.isEmpty() || a.isEmpty()) continue;
            Optional<ItemCost> b = Optional.empty();
            if (t.wants.size() > 1) {
                var bi = BuiltInRegistries.ITEM.get(Identifier.parse(t.wants.get(1).item));
                if (bi.isPresent()) b = Optional.of(new ItemCost(bi.get().value(), t.wants.get(1).n));
            }
            offers.add(new MerchantOffer(new ItemCost(a.get().value(), t.wants.get(0).n), b,
                    new ItemStack(give.get().value(), t.gives.n), t.max_uses, t.xp, 0.05f));
        }
    }

    @Override protected void rewardTradeXp(MerchantOffer offer) {
        if (offer.shouldRewardExp()) {
            int xp = 3 + this.random.nextInt(4);
            this.level().addFreshEntity(new ExperienceOrb(this.level(), this.getX(), this.getY() + 0.5, this.getZ(), xp));
        }
    }

    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return null; }
}
