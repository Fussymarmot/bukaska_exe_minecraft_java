package pa.bukaska;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Data model of pa_content.json (produced by tools/convert.py from the Bedrock addon). */
public final class Content {
    public static final class Effect { public String effect; public int ticks; public int amp; }
    public static final class Food { public int nutrition; public float saturation; public boolean always; }
    public static final class Item {
        public String id; public int stack = 64; public Food food; public float consume_seconds = 1.6f; public String anim = "eat";
        public String converts_to; public Float cooldown; public String gun; public Integer fuel_ticks;
        public List<Effect> effects; public List<String> remove_effects; public boolean infinite;
    }
    public static final class Block {
        public String id; public float hardness = 1f, resistance = 3f, friction = 0.6f; public int light; public String sound = "normal"; public String map_color = "#808080";
    }
    public static final class Swell { public float power, fuse, start, stop; public boolean fire; }
    public static final class Ranged { public String projectile; public float interval_min, interval_max, radius; }
    public static final class Avoid { public List<String> families = new ArrayList<>(); public float dist; public double walk, sprint; }
    public static final class SpawnEntity { public String id; public int wait_min, wait_max, count; public boolean single_use; }
    public static final class AreaAttack { public float range, damage; }
    public static final class TradeItem { public String item; public int n; }
    public static final class Trade { public List<TradeItem> wants; public TradeItem gives; public int max_uses, xp; }
    public static final class Pick { public String item; public int weight; }
    public static final class Mob {
        public String id; public float width, height, scale = 1f, health = 20f, speed = 0.23f; public Float attack, follow_range, knockback_resistance;
        public List<String> families = new ArrayList<>();
        public boolean swim, panic, leap, flee_sun, burns_in_daylight, fire_immune, flying, open_doors, break_doors, stroll, look_around,
                look_at_player, hurt_by, can_climb, melee, teleport, vehicle;
        public List<String> break_blocks;
        public List<String> targets; public boolean target_must_see; public float target_radius = 16;
        public Avoid avoid; public Swell swell; public Ranged ranged; public SpawnEntity spawn_entity; public AreaAttack area_attack;
        public Float xp; public String loot; public List<List<Pick>> equipment; public List<Trade> trades;
    }
    public static final class Projectile {
        public String id; public float damage, power = 1.5f, gravity = 0.03f; public boolean destroy_on_hit = true; public float width = 0.25f, height = 0.25f;
        public String shoot_sound; public Effect effect; public Explode explode;
    }
    public static final class Explode { public float power; public boolean fire, blocks; }
    public static final class Egg { public String id; public String texture; }
    public static final class SpawnRule { public String id; public int weight, min, max; public List<String> biomes; public float max_light; }

    public static final class Root {
        public List<Item> items; public List<Block> blocks; public List<Mob> mobs; public List<Projectile> projectiles;
        public List<Egg> spawn_eggs; public List<SpawnRule> spawns;
    }

    public static Root ROOT;
    public static final Map<String, Mob> MOBS = new HashMap<>();
    public static final Map<String, Projectile> PROJECTILES = new HashMap<>();

    public static void load() {
        if (ROOT != null) return;
        try (Reader r = new InputStreamReader(Content.class.getResourceAsStream("/pa_content.json"), StandardCharsets.UTF_8)) {
            ROOT = new Gson().fromJson(r, Root.class);
        } catch (Exception e) {
            throw new RuntimeException("Cannot read pa_content.json", e);
        }
        for (Mob m : ROOT.mobs) MOBS.put(m.id, m);
        for (Projectile p : ROOT.projectiles) PROJECTILES.put(p.id, p);
    }

    private Content() {}
}
