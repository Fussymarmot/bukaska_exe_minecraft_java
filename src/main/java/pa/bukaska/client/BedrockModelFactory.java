package pa.bukaska.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import pa.bukaska.client.BedrockData.*;

/** Bedrock geometry -> vanilla LayerDefinition (bones = ModelParts, cubes = boxes; rotated cubes get their own sub-part). */
public final class BedrockModelFactory {
    private BedrockModelFactory() {}

    private static float[] abs(float[] pivot) { return new float[]{pivot[0], 24f - pivot[1], pivot[2]}; }

    public static LayerDefinition build(Geo geo) {
        MeshDefinition mesh = new MeshDefinition();
        Map<String, PartDefinition> defs = new HashMap<>();
        Map<String, float[]> abs = new HashMap<>();
        for (Bone b : geo.bones) {
            PartDefinition parent = b.parent != null && defs.containsKey(b.parent) ? defs.get(b.parent) : mesh.getRoot();
            float[] pa = b.parent != null && abs.containsKey(b.parent) ? abs.get(b.parent) : new float[]{0, 0, 0};
            float[] me = abs(b.pivot);
            abs.put(b.name, me);
            CubeListBuilder plain = CubeListBuilder.create();
            int idx = 0;
            java.util.List<Cube> rotated = new java.util.ArrayList<>();
            for (Cube c : b.cubes) {
                if (c.rot != null && (c.rot[0] != 0 || c.rot[1] != 0 || c.rot[2] != 0)) { rotated.add(c); continue; }
                plain.texOffs((int) c.uv[0], (int) c.uv[1]).mirror(c.mir)
                        .addBox(c.o[0] - b.pivot[0], b.pivot[1] - (c.o[1] + c.s[1]), c.o[2] - b.pivot[2], c.s[0], c.s[1], c.s[2], new CubeDeformation(c.inf));
            }
            PartDefinition part = parent.addOrReplaceChild(b.name, plain, PartPose.offsetAndRotation(me[0] - pa[0], me[1] - pa[1], me[2] - pa[2],
                    (float) Math.toRadians(b.rot[0]), (float) Math.toRadians(b.rot[1]), (float) Math.toRadians(b.rot[2])));
            defs.put(b.name, part);
            for (Cube c : rotated) {
                float[] cp = c.piv != null ? c.piv : b.pivot;
                float[] cabs = abs(cp);
                CubeListBuilder cb = CubeListBuilder.create().texOffs((int) c.uv[0], (int) c.uv[1]).mirror(c.mir)
                        .addBox(c.o[0] - cp[0], cp[1] - (c.o[1] + c.s[1]), c.o[2] - cp[2], c.s[0], c.s[1], c.s[2], new CubeDeformation(c.inf));
                part.addOrReplaceChild(b.name + "__cube" + (idx++), cb, PartPose.offsetAndRotation(cabs[0] - me[0], cabs[1] - me[1], cabs[2] - me[2],
                        (float) Math.toRadians(c.rot[0]), (float) Math.toRadians(c.rot[1]), (float) Math.toRadians(c.rot[2])));
            }
        }
        return LayerDefinition.create(mesh, geo.tw, geo.th);
    }
}
