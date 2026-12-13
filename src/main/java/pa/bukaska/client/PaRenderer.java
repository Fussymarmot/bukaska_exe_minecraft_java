package pa.bukaska.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import pa.bukaska.BukaskaExe;
import pa.bukaska.Content;
import pa.bukaska.client.BedrockData.*;

public class PaRenderer extends MobRenderer<Mob, PaRenderState, PaModel> {
    private final Identifier texture;
    private final ClientDef def;
    private final Map<Mob, AnimRuntime> runtimes = new WeakHashMap<>();

    public static ModelLayerLocation layer(String id) { return new ModelLayerLocation(BukaskaExe.id(id), "main"); }

    public PaRenderer(EntityRendererProvider.Context ctx, String id) {
        super(ctx, new PaModel(ctx.bakeLayer(layer(id)), BedrockData.GEO.get(BedrockData.ENT.get(id).geometry.get("default"))), shadow(id));
        this.def = BedrockData.ENT.get(id);
        String tex = def.textures.get("default");
        this.texture = BukaskaExe.id("textures/entity/" + (tex == null ? "bullet.png" : tex));
    }

    private static float shadow(String id) {
        Content.Mob m = Content.MOBS.get(id);
        return m == null ? 0f : m.width * 0.5f * m.scale;
    }

    @Override public PaRenderState createRenderState() { return new PaRenderState(); }

    @Override public Identifier getTextureLocation(PaRenderState state) { return texture; }

    @Override public void extractRenderState(Mob entity, PaRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        if (def.animate.isEmpty() && def.pre.isEmpty()) { state.runtime = null; return; }
        AnimRuntime rt = runtimes.computeIfAbsent(entity, e -> new AnimRuntime(def));
        rt.setQuery("modified_distance_moved", state.walkAnimationPos);
        rt.setQuery("modified_move_speed", state.walkAnimationSpeed);
        rt.setQuery("target_x_rotation", state.xRot);
        rt.setQuery("target_y_rotation", state.yRot);
        rt.setQuery("body_y_rotation", state.bodyRot);
        rt.setQuery("is_baby", entity.isBaby() ? 1 : 0);
        rt.setQuery("is_moving", state.walkAnimationSpeed > 0.01f ? 1 : 0);
        rt.setQuery("is_on_ground", entity.onGround() ? 1 : 0);
        rt.setQuery("is_in_water", entity.isInWater() ? 1 : 0);
        rt.setQuery("is_riding", entity.isPassenger() ? 1 : 0);
        rt.setQuery("is_sneaking", entity.isCrouching() ? 1 : 0);
        rt.setVar("attack_time", entity.swinging ? entity.swingTime / 6.0 : 0.0);
        rt.setVar("swim_amount", entity.isSwimming() ? 1 : 0);
        rt.update((entity.tickCount + partialTick) / 20.0);
        state.runtime = rt;
    }
}
