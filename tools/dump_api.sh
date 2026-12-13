#!/bin/bash
# Run from the project folder AFTER a failed `gradle build` (so that Gradle already downloaded Minecraft/Fabric API).
# Produces api_dump.txt with the real class locations and method signatures needed to fix the code.
OUT=api_dump.txt; : > "$OUT"
JARS=$(find ~/.gradle ./.gradle ./build -name '*.jar' 2>/dev/null | grep -v -E 'sources|javadoc|gradle-[0-9]|kotlin|groovy')
echo "== where are the classes ==" >> "$OUT"
for j in $JARS; do
  unzip -Z1 "$j" 2>/dev/null | grep -E '(^|/)(SoundType|ServerLevelAccessor|AbstractVillager|Villager|PartPose|SpawnEggItem|FuelRegistry[A-Za-z]*|EntityRendererRegistry|EntityRenderers|EntityModelLayerRegistry|ModelLayerRegistry|FabricItemGroup|FabricCreativeModeTab|CreativeModeTab|EntityRenderer|MobRenderer|LivingEntityRenderState|ItemGroupEvents|CreativeTabEvents|FabricDefaultAttributeRegistry|BiomeModifications|BiomeSelectors)\.class$' | sed "s|^|$j :: |"
done >> "$OUT"
MC=""
for j in $JARS; do unzip -Z1 "$j" 2>/dev/null | grep -q '^net/minecraft/world/item/SpawnEggItem.class$' && MC="$j" && break; done
echo "== minecraft jar: $MC ==" >> "$OUT"
sig() { echo "---- $1" >> "$OUT"; javap -protected -cp "$MC" "$1" 2>&1 | head -${2:-80} >> "$OUT"; }
CLS=$(unzip -Z1 "$MC" | grep -E '(^|/)(SoundType|AbstractVillager|ServerLevelAccessor)\.class$' | sed 's|\.class$||; s|/|.|g')
for c in $CLS; do sig "$c" 70; done
sig 'net.minecraft.world.item.SpawnEggItem' 20
sig 'net.minecraft.world.item.Item$Properties' 80
sig 'net.minecraft.world.entity.EntityType$Builder' 40
sig 'net.minecraft.world.entity.LivingEntity' 400 | true
for j in $JARS; do unzip -Z1 "$j" 2>/dev/null | grep -qE '(EntityRendererRegistry|EntityRenderers|FuelRegistry[A-Za-z]*|ModelLayerRegistry|EntityModelLayerRegistry)\.class$' && for c in $(unzip -Z1 "$j" | grep -E '(EntityRendererRegistry|EntityRenderers|FuelRegistry[A-Za-z]*|ModelLayerRegistry|EntityModelLayerRegistry|CreativeModeTab|ItemGroup)[A-Za-z]*\.class$' | grep fabric | sed 's|\.class$||; s|/|.|g'); do echo "---- $c" >> "$OUT"; javap -protected -cp "$j:$MC" "$c" 2>&1 | head -40 >> "$OUT"; done; done
echo "written $OUT ($(wc -l < $OUT) lines)"
