package pa.bukaska.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import pa.bukaska.client.BedrockData.*;

/** Entity model built from Bedrock geometry; setupAnim applies the pose computed by AnimRuntime (Bedrock animations / controllers). */
public class PaModel extends EntityModel<PaRenderState> {
    private final Map<String, ModelPart> bones = new HashMap<>();

    public PaModel(ModelPart root, Geo geo) {
        super(root);
        for (Bone b : geo.bones) {
            ModelPart parent = b.parent != null && bones.containsKey(b.parent) ? bones.get(b.parent) : root;
            if (parent.hasChild(b.name)) bones.put(b.name, parent.getChild(b.name));
        }
    }

    @Override public void setupAnim(PaRenderState state) {
        super.setupAnim(state);
        for (ModelPart p : bones.values()) p.resetPose();
        if (state.runtime == null) return;
        for (var e : state.runtime.pose.entrySet()) {
            ModelPart p = bones.get(e.getKey());
            if (p == null) continue;
            AnimRuntime.Pose a = e.getValue();
            // Bedrock: +y is up, Java model space: +y is down. Rotations keep their sign (same convention as vanilla cow/pig bodies).
            p.xRot += (float) Math.toRadians(a.rot[0]);
            p.yRot += (float) Math.toRadians(a.rot[1]);
            p.zRot += (float) Math.toRadians(a.rot[2]);
            p.x += (float) a.pos[0];
            p.y -= (float) a.pos[1];
            p.z += (float) a.pos[2];
            p.xScale *= (float) a.scale[0];
            p.yScale *= (float) a.scale[1];
            p.zScale *= (float) a.scale[2];
        }
    }
}
