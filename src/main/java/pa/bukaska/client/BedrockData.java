package pa.bukaska.client;

import com.google.gson.*;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Loads the Bedrock data bundled by tools/convert.py (geometry / animations / controllers / client entity definitions). No Minecraft classes here. */
public final class BedrockData {
    // ---------------------------------------------------------------- geometry
    public static final class Cube { public float[] o, s, uv; public float inf; public boolean mir; public float[] piv, rot; }
    public static final class Bone { public String name, parent; public float[] pivot, rot; public List<Cube> cubes = new ArrayList<>(); }
    public static final class Geo { public int tw, th; public List<Bone> bones = new ArrayList<>(); }

    // ---------------------------------------------------------------- animation
    public static final class Key { public double time; public Molang.Node[] pre, post; public boolean catmull; }
    public static final class Channel {
        public Molang.Node[] constant; public List<Key> keys;
        public double[] eval(Molang.Ctx c, double t) {
            double[] r = new double[3];
            if (constant != null) { for (int k = 0; k < 3; k++) r[k] = constant[k].eval(c); return r; }
            if (keys == null || keys.isEmpty()) return r;
            if (t <= keys.get(0).time) return vec(keys.get(0).pre, c);
            Key last = keys.get(keys.size() - 1);
            if (t >= last.time) return vec(last.post, c);
            int i = 0;
            while (i + 1 < keys.size() && keys.get(i + 1).time <= t) i++;
            Key a = keys.get(i), b = keys.get(i + 1);
            double f = (t - a.time) / Math.max(1e-6, b.time - a.time);
            double[] va = vec(a.post, c), vb = vec(b.pre, c);
            if (a.catmull || b.catmull) {
                double[] v0 = vec((i > 0 ? keys.get(i - 1) : a).post, c), v3 = vec((i + 2 < keys.size() ? keys.get(i + 2) : b).pre, c);
                for (int k = 0; k < 3; k++) {
                    double p0 = v0[k], p1 = va[k], p2 = vb[k], p3 = v3[k];
                    r[k] = 0.5 * ((2 * p1) + (-p0 + p2) * f + (2 * p0 - 5 * p1 + 4 * p2 - p3) * f * f + (-p0 + 3 * p1 - 3 * p2 + p3) * f * f * f);
                }
            } else for (int k = 0; k < 3; k++) r[k] = va[k] + (vb[k] - va[k]) * f;
            return r;
        }
        private static double[] vec(Molang.Node[] n, Molang.Ctx c) { return new double[]{n[0].eval(c), n[1].eval(c), n[2].eval(c)}; }
    }
    public static final class BoneAnim { public Channel rot, pos, scale; }
    public static final class Anim {
        public boolean loop, hold; public double length; public Molang.Node timeUpdate; public Map<String, BoneAnim> bones = new LinkedHashMap<>();
    }

    // ---------------------------------------------------------------- controllers
    public static final class AnimRef { public String name; public Molang.Node blend; }
    public static final class Transition { public String to; public Molang.Node cond; }
    public static final class State { public List<AnimRef> anims = new ArrayList<>(); public List<Transition> transitions = new ArrayList<>(); public Molang.Node onEntry, onExit; }
    public static final class Controller { public String initial = "default"; public Map<String, State> states = new LinkedHashMap<>(); }

    // ---------------------------------------------------------------- client entity
    public static final class Animate { public String name; public Molang.Node cond; }
    public static final class ClientDef {
        public Map<String, String> geometry = new HashMap<>(), textures = new HashMap<>(), animations = new HashMap<>(), controllers = new HashMap<>();
        public List<Animate> animate = new ArrayList<>(); public List<Molang.Node> pre = new ArrayList<>(), init = new ArrayList<>();
    }

    public static Map<String, Geo> GEO = new HashMap<>();
    public static Map<String, Anim> ANIM = new HashMap<>();
    public static Map<String, Controller> CTRL = new HashMap<>();
    public static Map<String, ClientDef> ENT = new HashMap<>();
    private static boolean loaded;

    private static JsonObject read(String res) {
        try (Reader r = new InputStreamReader(BedrockData.class.getResourceAsStream(res), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (Exception e) { throw new RuntimeException("Cannot read " + res, e); }
    }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        for (var e : read("/assets/pa/bedrock/geometry.json").entrySet()) GEO.put(e.getKey(), geo(e.getValue().getAsJsonObject()));
        for (var e : read("/assets/pa/bedrock/animations.json").entrySet()) ANIM.put(e.getKey(), anim(e.getValue().getAsJsonObject()));
        for (var e : read("/assets/pa/bedrock/controllers.json").entrySet()) CTRL.put(e.getKey(), ctrl(e.getValue().getAsJsonObject()));
        for (var e : read("/assets/pa/bedrock/entities.json").entrySet()) ENT.put(e.getKey(), ent(e.getValue().getAsJsonObject()));
    }

    private static float[] fa(JsonElement e, float... def) {
        if (e == null || !e.isJsonArray()) return def;
        JsonArray a = e.getAsJsonArray();
        float[] r = new float[a.size()];
        for (int i = 0; i < r.length; i++) r[i] = a.get(i).getAsFloat();
        return r;
    }

    private static Geo geo(JsonObject o) {
        Geo g = new Geo();
        g.tw = o.get("tw").getAsInt(); g.th = o.get("th").getAsInt();
        for (JsonElement be : o.getAsJsonArray("bones")) {
            JsonObject b = be.getAsJsonObject();
            Bone bone = new Bone();
            bone.name = b.get("name").getAsString();
            bone.parent = b.get("parent") == null || b.get("parent").isJsonNull() ? null : b.get("parent").getAsString();
            bone.pivot = fa(b.get("pivot"), 0, 0, 0); bone.rot = fa(b.get("rot"), 0, 0, 0);
            for (JsonElement ce : b.getAsJsonArray("cubes")) {
                JsonObject c = ce.getAsJsonObject();
                Cube cu = new Cube();
                cu.o = fa(c.get("o")); cu.s = fa(c.get("s")); cu.uv = fa(c.get("uv"), 0, 0);
                cu.inf = c.get("inf").getAsFloat(); cu.mir = c.get("mir").getAsBoolean();
                cu.piv = fa(c.get("piv"), (float[]) null); cu.rot = fa(c.get("rot"), (float[]) null);
                bone.cubes.add(cu);
            }
            g.bones.add(bone);
        }
        // parents first
        List<Bone> sorted = new ArrayList<>(); Set<String> done = new HashSet<>(); List<Bone> rest = new ArrayList<>(g.bones);
        int guard = 0;
        while (!rest.isEmpty() && guard++ < 10000) {
            Iterator<Bone> it = rest.iterator();
            while (it.hasNext()) { Bone b = it.next(); if (b.parent == null || done.contains(b.parent)) { sorted.add(b); done.add(b.name); it.remove(); } }
            if (guard > 200 && !rest.isEmpty()) { for (Bone b : rest) b.parent = null; }
        }
        g.bones = sorted;
        return g;
    }

    private static Molang.Node[] vec3(JsonElement e) {
        Molang.Node[] n = new Molang.Node[3];
        if (e != null && e.isJsonArray() && e.getAsJsonArray().size() >= 3) {
            for (int i = 0; i < 3; i++) n[i] = prim(e.getAsJsonArray().get(i));
        } else {
            Molang.Node one = e == null ? Molang.ZERO : prim(e);
            n[0] = one; n[1] = one; n[2] = one;
        }
        return n;
    }

    private static Molang.Node prim(JsonElement e) {
        if (e.isJsonPrimitive()) {
            JsonPrimitive p = e.getAsJsonPrimitive();
            if (p.isNumber()) return Molang.constant(p.getAsDouble());
            if (p.isBoolean()) return Molang.constant(p.getAsBoolean() ? 1 : 0);
            return Molang.compile(p.getAsString());
        }
        return Molang.ZERO;
    }

    private static Channel channel(JsonElement e) {
        Channel c = new Channel();
        if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("vector")) { c.constant = vec3(o.get("vector")); return c; }
            c.keys = new ArrayList<>();
            for (var en : o.entrySet()) {
                Key k = new Key();
                try { k.time = Double.parseDouble(en.getKey()); } catch (NumberFormatException ex) { continue; }
                JsonElement v = en.getValue();
                if (v.isJsonObject()) {
                    JsonObject vo = v.getAsJsonObject();
                    k.post = vec3(vo.has("post") ? vo.get("post") : vo.get("pre"));
                    k.pre = vec3(vo.has("pre") ? vo.get("pre") : vo.get("post"));
                    k.catmull = vo.has("lerp_mode") && vo.get("lerp_mode").getAsString().equals("catmullrom");
                } else { k.pre = k.post = vec3(v); }
                c.keys.add(k);
            }
            c.keys.sort(Comparator.comparingDouble(k -> k.time));
        } else c.constant = vec3(e);
        return c;
    }

    private static Anim anim(JsonObject o) {
        Anim a = new Anim();
        if (o.has("loop")) { JsonElement l = o.get("loop"); a.loop = l.isJsonPrimitive() && l.getAsJsonPrimitive().isBoolean() && l.getAsBoolean(); a.hold = l.isJsonPrimitive() && l.getAsJsonPrimitive().isString(); }
        if (o.has("animation_length")) a.length = o.get("animation_length").getAsDouble();
        if (o.has("anim_time_update")) a.timeUpdate = prim(o.get("anim_time_update"));
        if (o.has("bones")) for (var en : o.getAsJsonObject("bones").entrySet()) {
            BoneAnim b = new BoneAnim();
            JsonObject bo = en.getValue().getAsJsonObject();
            if (bo.has("rotation")) b.rot = channel(bo.get("rotation"));
            if (bo.has("position")) b.pos = channel(bo.get("position"));
            if (bo.has("scale")) b.scale = channel(bo.get("scale"));
            a.bones.put(en.getKey(), b);
        }
        if (a.length <= 0) { // derive from the last keyframe
            for (BoneAnim b : a.bones.values()) for (Channel ch : new Channel[]{b.rot, b.pos, b.scale})
                if (ch != null && ch.keys != null && !ch.keys.isEmpty()) a.length = Math.max(a.length, ch.keys.get(ch.keys.size() - 1).time);
        }
        return a;
    }

    private static Controller ctrl(JsonObject o) {
        Controller c = new Controller();
        if (o.has("initial_state")) c.initial = o.get("initial_state").getAsString();
        for (var en : o.getAsJsonObject("states").entrySet()) {
            State s = new State();
            JsonObject so = en.getValue().getAsJsonObject();
            if (so.has("animations")) for (JsonElement ae : so.getAsJsonArray("animations")) {
                AnimRef r = new AnimRef();
                if (ae.isJsonPrimitive()) { r.name = ae.getAsString(); r.blend = Molang.constant(1); }
                else { var first = ae.getAsJsonObject().entrySet().iterator().next(); r.name = first.getKey(); r.blend = prim(first.getValue()); }
                s.anims.add(r);
            }
            if (so.has("transitions")) for (JsonElement te : so.getAsJsonArray("transitions")) {
                var first = te.getAsJsonObject().entrySet().iterator().next();
                Transition t = new Transition(); t.to = first.getKey(); t.cond = prim(first.getValue());
                s.transitions.add(t);
            }
            if (so.has("on_entry")) s.onEntry = joined(so.getAsJsonArray("on_entry"));
            if (so.has("on_exit")) s.onExit = joined(so.getAsJsonArray("on_exit"));
            c.states.put(en.getKey(), s);
        }
        return c;
    }

    private static Molang.Node joined(JsonArray a) {
        StringBuilder sb = new StringBuilder();
        for (JsonElement e : a) sb.append(e.getAsString()).append(';');
        return Molang.compile(sb.toString());
    }

    private static Map<String, String> smap(JsonObject o, String key) {
        Map<String, String> m = new HashMap<>();
        if (o.has(key)) for (var e : o.getAsJsonObject(key).entrySet()) m.put(e.getKey(), e.getValue().getAsString());
        return m;
    }

    private static ClientDef ent(JsonObject o) {
        ClientDef d = new ClientDef();
        d.geometry = smap(o, "geometry"); d.textures = smap(o, "textures"); d.animations = smap(o, "animations"); d.controllers = smap(o, "controllers");
        if (o.has("animate")) for (JsonElement e : o.getAsJsonArray("animate")) {
            Animate a = new Animate();
            if (e.isJsonPrimitive()) a.name = e.getAsString();
            else { var first = e.getAsJsonObject().entrySet().iterator().next(); a.name = first.getKey(); a.cond = prim(first.getValue()); }
            d.animate.add(a);
        }
        if (o.has("pre_animation")) for (JsonElement e : o.getAsJsonArray("pre_animation")) d.pre.add(Molang.compile(e.getAsString()));
        if (o.has("initialize")) for (JsonElement e : o.getAsJsonArray("initialize")) d.init.add(Molang.compile(e.getAsString()));
        return d;
    }

    private BedrockData() {}
}
