package pa.bukaska.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import pa.bukaska.BukaskaExe;
import pa.bukaska.Content;

public class BukaskaExeClient implements ClientModInitializer {
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void onInitializeClient() {
        Content.load();
        BedrockData.load();
        for (var e : BukaskaExe.TYPES.entrySet()) {
            String id = e.getKey();
            BedrockData.ClientDef cd = BedrockData.ENT.get(id);
            if (cd == null || !BedrockData.GEO.containsKey(cd.geometry.get("default"))) continue;
            BedrockData.Geo geo = BedrockData.GEO.get(cd.geometry.get("default"));
            EntityModelLayerRegistry.registerModelLayer(PaRenderer.layer(id), () -> BedrockModelFactory.build(geo));
            EntityRendererRegistry.register((EntityType<Mob>) (EntityType) e.getValue(), ctx -> new PaRenderer(ctx, id));
        }
    }
}
