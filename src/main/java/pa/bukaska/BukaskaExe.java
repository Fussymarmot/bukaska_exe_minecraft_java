package pa.bukaska;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.registry.FuelRegistryEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.RemoveStatusEffectsConsumeEffect;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import pa.bukaska.entity.*;

/**
 * Registers everything described in pa_content.json. The namespace is "pa" so that all ids from the original
 * addon (pa:bykaska, pa:ebonit, pa:parilka ...) are unchanged; the mod id itself is "bukaska_exe".
 */
public class BukaskaExe implements ModInitializer {
    public static final String NS = "pa";
    public static final Map<String, EntityType<? extends Mob>> TYPES = new LinkedHashMap<>();
    public static final Map<String, net.minecraft.world.item.Item> ITEMS = new LinkedHashMap<>();

    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath(NS, path); }

    @Override
    public void onInitialize() {
        Content.load();
        registerBlocks();
        registerItems();
        registerEntities();
        registerSpawns();
        registerCreativeTab();
    }

    // ------------------------------------------------------------------------------------------ blocks
    private void registerBlocks() {
        for (Content.Block b : Content.ROOT.blocks) {
            ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(b.id));
            BlockBehaviour.Properties p = BlockBehaviour.Properties.of().setId(key).strength(b.hardness, b.resistance).friction(b.friction)
                    .lightLevel(s -> b.light).sound(sound(b.sound)).requiresCorrectToolForDrops();
            Block block = Registry.register(BuiltInRegistries.BLOCK, key, new Block(p));
            ResourceKey<net.minecraft.world.item.Item> ik = ResourceKey.create(Registries.ITEM, id(b.id));
            ITEMS.put(b.id, Registry.register(BuiltInRegistries.ITEM, ik, new BlockItem(block, new net.minecraft.world.item.Item.Properties().setId(ik).useBlockDescriptionPrefix())));
        }
    }

    private static SoundType sound(String s) {
        return switch (s) { case "moss_carpet" -> SoundType.MOSS_CARPET; default -> SoundType.STONE; };
    }

    // ------------------------------------------------------------------------------------------ items
    private static Holder<MobEffect> effect(String name) {
        return BuiltInRegistries.MOB_EFFECT.get(Identifier.withDefaultNamespace(name)).orElseThrow();
    }

    private void registerItems() {
        for (Content.Item c : Content.ROOT.items) {
            ResourceKey<net.minecraft.world.item.Item> key = ResourceKey.create(Registries.ITEM, id(c.id));
            net.minecraft.world.item.Item.Properties p = new net.minecraft.world.item.Item.Properties().setId(key).stacksTo(c.stack);
            if (c.food != null) {
                Consumable.Builder cb = Consumable.builder().consumeSeconds(c.consume_seconds).animation(
                        "drink".equals(c.anim) ? ItemUseAnimation.DRINK : ItemUseAnimation.EAT);
                if (c.effects != null && !c.effects.isEmpty()) {
                    List<MobEffectInstance> list = new ArrayList<>();
                    for (Content.Effect e : c.effects) list.add(new MobEffectInstance(effect(e.effect), e.ticks, e.amp));
                    cb.onConsume(new ApplyStatusEffectsConsumeEffect(list));
                }
                if (c.remove_effects != null && !c.remove_effects.isEmpty()) {
                    List<Holder<MobEffect>> rem = new ArrayList<>();
                    for (String n : new LinkedHashSet<>(c.remove_effects)) rem.add(effect(n));
                    cb.onConsume(new RemoveStatusEffectsConsumeEffect(HolderSet.direct(rem)));
                }
                p.food(new FoodProperties(c.food.nutrition, c.food.saturation, c.food.always), cb.build());
                if (c.converts_to != null) {
                    // "using_converts_to" in the addon points to the item itself: it is kept (not consumed) like in Bedrock
                    p.usingConvertsTo(BuiltInRegistries.ITEM.get(id(c.converts_to)).map(h -> h.value()).orElse(net.minecraft.world.item.Items.AIR));
                }
            }
            if (c.cooldown != null && c.gun == null) p.useCooldown(c.cooldown);
            net.minecraft.world.item.Item item = c.gun != null ? new PaGunItem(p, c.gun, c.cooldown == null ? 0 : c.cooldown, c.infinite) : new net.minecraft.world.item.Item(p);
            ITEMS.put(c.id, Registry.register(BuiltInRegistries.ITEM, key, item));
        }
        FuelRegistryEvents.BUILD.register((builder, context) -> {
            for (Content.Item c : Content.ROOT.items) if (c.fuel_ticks != null) builder.add(ITEMS.get(c.id), c.fuel_ticks);
        });
    }

    // ------------------------------------------------------------------------------------------ entities
    @SuppressWarnings("unchecked")
    private void registerEntities() {
        for (Content.Projectile pr : Content.ROOT.projectiles) {
            ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(pr.id));
            EntityType<PaBullet> t = EntityType.Builder.<PaBullet>of(PaBullet::new, MobCategory.MISC).sized(pr.width, pr.height)
                    .clientTrackingRange(8).updateInterval(1).build(key);
            Registry.register(BuiltInRegistries.ENTITY_TYPE, key, t);
            TYPES.put(pr.id, t);
            FabricDefaultAttributeRegistry.register(t, Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1));
        }
        for (Content.Mob m : Content.ROOT.mobs) {
            ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(m.id));
            boolean hostile = (m.targets != null && !m.targets.isEmpty()) || m.families.contains("monster");
            MobCategory cat = hostile ? MobCategory.MONSTER : MobCategory.CREATURE;
            EntityType.Builder<? extends Mob> b;
            if (m.trades != null && !m.trades.isEmpty()) b = EntityType.Builder.<PaTrader>of(PaTrader::new, cat);
            else b = EntityType.Builder.<PaMob>of(PaMob::new, cat);
            if (m.fire_immune) b = b.fireImmune();
            EntityType<? extends Mob> t = b.sized(m.width, m.height).clientTrackingRange(10).build(key);
            Registry.register(BuiltInRegistries.ENTITY_TYPE, key, t);
            TYPES.put(m.id, t);
            FabricDefaultAttributeRegistry.register((EntityType<? extends net.minecraft.world.entity.LivingEntity>) t, PaCommon.attributes(m));
        }
        for (Content.Egg e : Content.ROOT.spawn_eggs) {
            EntityType<? extends Mob> t = TYPES.get(e.id);
            if (t == null) continue;
            ResourceKey<net.minecraft.world.item.Item> key = ResourceKey.create(Registries.ITEM, id(e.id + "_spawn_egg"));
            ITEMS.put(e.id + "_spawn_egg", Registry.register(BuiltInRegistries.ITEM, key,
                    new SpawnEggItem(new net.minecraft.world.item.Item.Properties().setId(key).spawnEgg(t))));
        }
    }

    // ------------------------------------------------------------------------------------------ natural spawns
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void registerSpawns() {
        for (Content.SpawnRule r : Content.ROOT.spawns) {
            EntityType<? extends Mob> t = TYPES.get(r.id);
            if (t == null) continue;
            final float maxLight = r.max_light;
            net.minecraft.world.entity.SpawnPlacements.register((EntityType) t, SpawnPlacementTypes.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (SpawnPlacements.SpawnPredicate) (type, level, reason, pos, random) ->
                            !level.getBlockState(pos.below()).isAir() && level.getRawBrightness(pos, 0) <= maxLight);
            List<ResourceKey<net.minecraft.world.level.biome.Biome>> biomes = new ArrayList<>();
            for (String b : r.biomes) {
                switch (b) {
                    case "swamp" -> biomes.add(Biomes.SWAMP);
                    case "mangrove_swamp" -> biomes.add(Biomes.MANGROVE_SWAMP);
                    default -> biomes.add(Biomes.PLAINS);
                }
            }
            BiomeModifications.addSpawn(BiomeSelectors.includeByKey(biomes), MobCategory.MONSTER, t, r.weight, r.min, r.max);
        }
    }

    // ------------------------------------------------------------------------------------------ creative tab
    private void registerCreativeTab() {
        ResourceKey<CreativeModeTab> key = ResourceKey.create(Registries.CREATIVE_MODE_TAB, id("main"));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, key, CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                .title(Component.translatable("itemGroup.pa.main"))
                .icon(() -> new ItemStack(ITEMS.get("parilka")))
                .displayItems((params, out) -> ITEMS.values().forEach(out::accept))
                .build());
    }
}
