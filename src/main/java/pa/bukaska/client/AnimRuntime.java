package pa.bukaska.client;

import java.util.*;
import pa.bukaska.client.BedrockData.*;

/**
 * Per-entity animation state: evaluates scripts.pre_animation, scripts.animate (animations + animation controllers) with Molang
 * and produces an additive pose (rotation degrees / position pixels / scale) per bone name. Pure Java (no Minecraft classes).
 */
public final class AnimRuntime implements Molang.Ctx {
    public static final class Pose { public final double[] rot = new double[3], pos = new double[3], scale = {1, 1, 1}; }

    private final ClientDef def;
    private final Map<String, Double> vars = new HashMap<>();
    private final Map<String, Double> queries = new HashMap<>();
    private final Map<String, String> ctrlState = new HashMap<>();
    private final Map<String, Double> ctrlEntered = new HashMap<>();
    private final Map<String, Double> animStart = new HashMap<>();
    private double animTime, now;
    public final Map<String, Pose> pose = new HashMap<>();
    private boolean inited;

    public AnimRuntime(ClientDef def) { this.def = def; }

    public void setQuery(String name, double v) { queries.put(name, v); }
    public void setVar(String name, double v) { vars.put("variable." + name, v); }

    @Override public double get(String name) { return vars.getOrDefault(name, 0.0); }
    @Override public void set(String name, double v) { vars.put(name, v); }
    @Override public double query(String name, double[] args) {
        if (name.equals("anim_time")) return animTime;
        return queries.getOrDefault(name, 0.0);
    }

    /** @param time life time of the entity in seconds */
    public void update(double time) {
        now = time;
        queries.put("life_time", time);
        vars.putIfAbsent("variable.gliding_speed_value", 1.0);
        if (!inited) { inited = true; for (Molang.Node n : def.init) n.eval(this); }
        for (Molang.Node n : def.pre) n.eval(this);
        pose.clear();
        Set<String> active = new HashSet<>();
        for (Animate a : def.animate) {
            if (a.cond != null && a.cond.eval(this) == 0) continue;
            active.add(a.name);
            String ctl = def.controllers.get(a.name);
            if (ctl == null && def.animations.get(a.name) != null && def.animations.get(a.name).startsWith("controller.")) ctl = def.animations.get(a.name);
            if (ctl != null) { runController(a.name, ctl); continue; }
            String anim = def.animations.get(a.name);
            if (anim == null) continue;
            double start = animStart.computeIfAbsent("a:" + a.name, k -> time);
            play(anim, time - start, 1.0);
        }
        animStart.keySet().removeIf(k -> k.startsWith("a:") && !active.contains(k.substring(2)));
    }

    private void runController(String key, String id) {
        Controller c = BedrockData.CTRL.get(id);
        if (c == null) return;
        String cur = ctrlState.get(key);
        if (cur == null || !c.states.containsKey(cur)) {
            cur = c.states.containsKey(c.initial) ? c.initial : c.states.keySet().iterator().next();
            ctrlState.put(key, cur); ctrlEntered.put(key, now);
            State s0 = c.states.get(cur);
            if (s0.onEntry != null) s0.onEntry.eval(this);
        }
        for (int guard = 0; guard < 4; guard++) {
            State s = c.states.get(cur);
            String next = null;
            for (Transition t : s.transitions) if (t.cond.eval(this) != 0 && c.states.containsKey(t.to)) { next = t.to; break; }
            if (next == null) break;
            if (s.onExit != null) s.onExit.eval(this);
            cur = next; ctrlState.put(key, cur); ctrlEntered.put(key, now);
            State ns = c.states.get(cur);
            if (ns.onEntry != null) ns.onEntry.eval(this);
        }
        State s = c.states.get(cur);
        double t = now - ctrlEntered.get(key);
        for (AnimRef r : s.anims) {
            double w = r.blend.eval(this);
            String anim = def.animations.get(r.name);
            if (anim == null) continue;
            if (anim.startsWith("controller.")) { runController(key + "/" + r.name, anim); continue; }
            play(anim, t, w);
        }
    }

    private void play(String id, double t, double weight) {
        Anim a = BedrockData.ANIM.get(id);
        if (a == null || weight == 0) return;
        double time = t;
        if (a.timeUpdate != null) { animTime = t; time = a.timeUpdate.eval(this); }
        if (a.length > 0) {
            if (a.loop) time = time % a.length;
            else time = Math.min(time, a.length);
        }
        animTime = time;
        for (var e : a.bones.entrySet()) {
            BoneAnim b = e.getValue();
            Pose p = pose.computeIfAbsent(e.getKey(), k -> new Pose());
            if (b.rot != null) { double[] v = b.rot.eval(this, time); for (int k = 0; k < 3; k++) p.rot[k] += v[k] * weight; }
            if (b.pos != null) { double[] v = b.pos.eval(this, time); for (int k = 0; k < 3; k++) p.pos[k] += v[k] * weight; }
            if (b.scale != null) { double[] v = b.scale.eval(this, time); for (int k = 0; k < 3; k++) p.scale[k] *= 1 + (v[k] - 1) * weight; }
        }
    }
}
