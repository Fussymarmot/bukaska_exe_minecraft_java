#!/usr/bin/env python3
"""Bedrock .mcaddon (unpacked) -> Fabric (Java) mod resources.

usage: convert.py <unpacked addon dir> <mod project dir>

Generates under <mod>/src/main/resources:
  assets/pa/...   (lang, textures, item models, blockstates, bedrock/*.json for entity models+animations)
  data/pa/...     (recipes, loot tables, tags)
  pa_content.json (items / blocks / mobs / projectiles / spawn rules, read by Java at startup)
Content namespace stays "pa" so every id (pa:bykaska, pa:ebonit ...) is unchanged.
"""
import json, glob, os, re, sys, shutil, collections

SRC, OUT = sys.argv[1], sys.argv[2]
B = os.path.join(SRC, 'bykaski.exe.legacy_behavior_pack')
R = os.path.join(SRC, 'bykaski.exe.legacy_resource_pack')
RES = os.path.join(OUT, 'src/main/resources')
NS = 'pa'
report = collections.defaultdict(list)


def load(p):
    s = open(p, encoding='utf-8-sig').read()
    try:
        return json.loads(s)
    except Exception:
        s = re.sub(r'(?m)^\s*//.*$', '', s)
        s = re.sub(r'/\*.*?\*/', '', s, flags=re.S)
        s = re.sub(r',(\s*[}\]])', r'\1', s)
        return json.loads(s)


def wjson(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=1)


def path_of(ident):  # "pa:bykaska" -> "bykaska"
    return ident.split(':', 1)[1] if ':' in ident else ident


def norm_name(n):
    return re.sub(r'[^a-z0-9_.-]', '_', n.lower())


# ---------------------------------------------------------------- vanilla item id mapping (Bedrock -> Java)
RENAME = {'wool': 'white_wool', 'carrotonastick': 'carrot_on_a_stick', 'planks': 'oak_planks',
          'wooden_door': 'oak_door', 'fish': 'cod', 'cooked_fish': 'cooked_cod', 'reeds': 'sugar_cane',
          'speckled_melon': 'glistering_melon_slice', 'netherbrick': 'nether_brick', 'record_13': 'music_disc_13', 'fireball': 'fire_charge',
          'log': 'oak_log', 'stonebrick': 'stone_bricks', 'cooked_porkchop': 'cooked_porkchop',
          'beef': 'beef', 'chicken': 'chicken', 'porkchop': 'porkchop'}
VANILLA_OK = set('''air coal bone bone_meal gold_nugget iron_axe iron_sword blaze_rod stone_sword wooden_shovel wooden_hoe
arrow bow iron_hoe cooked_chicken white_dye phantom_membrane sugar iron_helmet shield golden_sword wooden_axe wooden_pickaxe
white_wool diamond_sword string wheat_seeds bamboo chainmail_helmet stone_axe wooden_sword golden_helmet leather_helmet
turtle_helmet stone_pickaxe brick stone_shovel brush gold_ingot dragon_breath diamond_boots diamond_chestplate baked_potato
trident clay_ball diamond dirt iron_ingot command_block carrot_on_a_stick fishing_rod warped_fungus_on_a_stick diamond_hoe lead
crossbow fermented_spider_eye bucket golden_pickaxe iron_pickaxe iron_shovel shears cooked_beef pumpkin_pie diamond_leggings
diamond_axe mace diamond_helmet golden_shovel flint stick stone_hoe emerald apple blaze_powder gunpowder beetroot
oak_planks cobblestone redstone glowstone_dust paper book leather feather egg slime_ball spider_eye rotten_flesh iron_nugget
gold_ingot coal wheat bread potato carrot water_bucket lava_bucket tnt string fire_charge yellow_dye red_dye blue_dye green_dye black_dye orange_dye purple_dye pink_dye lime_dye gray_dye light_gray_dye brown_dye cyan_dye magenta_dye light_blue_dye iron_block gold_block diamond_block redstone_block coal_block emerald_block stone glass sand gravel oak_log'''.split())

PA_ITEMS = set()  # filled below


def java_item(bid):
    """Bedrock item id -> Java item id string or None."""
    if bid is None:
        return None
    ns, p = (bid.split(':', 1) + [None])[:2] if ':' in bid else ('minecraft', bid)
    if p is None:
        ns, p = 'minecraft', bid
    if ns == 'pa':
        return 'pa:' + p if p in PA_ITEMS else None
    p = RENAME.get(p, p)
    return 'minecraft:' + p if p in VANILLA_OK else None


# ---------------------------------------------------------------- scan content
ent_files = sorted(glob.glob(B + '/entities/*.json'))
item_files = sorted(glob.glob(B + '/items/*.json'))
block_files = sorted(glob.glob(B + '/blocks/*.json'))
for f in item_files:
    PA_ITEMS.add(path_of(load(f)['minecraft:item']['description']['identifier']))
BLOCKS = [path_of(load(f)['minecraft:block']['description']['identifier']) for f in block_files]
PA_ITEMS |= set(BLOCKS)

# ---------------------------------------------------------------- lang
lang = {}
for line in open(R + '/texts/en_US.lang', encoding='utf-8-sig'):
    line = line.rstrip('\n').split('\t#')[0]
    if '=' not in line:
        continue
    k, v = line.split('=', 1)
    lang[k.strip()] = v.rstrip()
jlang = {}
for k, v in lang.items():
    m = re.match(r'item\.pa:(.+?)\.name$', k)
    if m:
        jlang['item.pa.' + m.group(1)] = v; continue
    m = re.match(r'tile\.pa:(.+?)\.name$', k)
    if m:
        jlang['block.pa.' + m.group(1)] = v; continue
    m = re.match(r'entity\.pa:(.+?)\.name$', k)
    if m:
        jlang['entity.pa.' + m.group(1)] = v; continue
    m = re.match(r'item\.spawn_egg\.entity\.pa:(.+?)\.name$', k)
    if m:
        jlang['item.pa.' + m.group(1) + '_spawn_egg'] = v; continue
    report['lang_unmapped'].append(k)
jlang['itemGroup.pa.main'] = 'bykaski.exe.legacy'

# ---------------------------------------------------------------- textures
def copy_tex(srcdir, dstdir, flat=True):
    m = {}
    for p in glob.glob(srcdir + '/**/*.png', recursive=True):
        base = os.path.splitext(os.path.basename(p))[0]
        nn = norm_name(base)
        dst = os.path.join(RES, 'assets/pa/textures', dstdir, nn + '.png')
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copyfile(p, dst)
        m[base] = nn
    return m


item_tex = copy_tex(R + '/textures/items', 'item')
ent_tex = copy_tex(R + '/textures/entity', 'entity')
blk_tex = copy_tex(R + '/textures/blocks', 'block')
part_tex = copy_tex(R + '/textures/pa_particles', 'particle')
shutil.copyfile(R + '/textures/bullet.png', os.path.join(RES, 'assets/pa/textures/entity/bullet.png')) if os.path.exists(R + '/textures/bullet.png') else None
ent_tex.setdefault('bullet', 'bullet')

# sounds
os.makedirs(RES + '/assets/pa/sounds', exist_ok=True)
sounds = {}
for p in glob.glob(R + '/sounds/*.ogg'):
    shutil.copyfile(p, RES + '/assets/pa/sounds/' + norm_name(os.path.basename(p)))
for k, v in load(R + '/sounds/sound_definitions.json').items():
    sounds[k] = {'sounds': [{'name': 'pa:' + os.path.basename(s['name'] if isinstance(s, dict) else s)} for s in v['sounds']]}
wjson(RES + '/assets/pa/sounds.json', sounds)
jlang.update({'subtitles.pa.' + k: k for k in sounds})

# ---------------------------------------------------------------- items
js = open(B + '/scripts/item_trigger.js', encoding='utf-8').read()
effects = {}
for m in re.finditer(r"registerCustomComponent\('pa_([a-z0-9_]+):trigger',\s*\{(.*?)\n\}\);", js, re.S):
    name, body = m.group(1), m.group(2)
    add = [(e.group(1), int(e.group(2)), int(e.group(3))) for e in re.finditer(
        r'addEffect\("minecraft:([a-z_]+)",\s*(\d+),\s*\{amplifier:\s*(\d+)\}', body)]
    rem = re.findall(r'removeEffect\("minecraft:([a-z_]+)"', body)
    effects[name] = {'add': add, 'remove': rem, 'on_use_refund': 'onUse' in body and 'amount++' in body}

EFFECT_MAP = {'fatal_poison': 'wither'}  # Java has no fatal poison; wither is the closest lethal effect
VALID_EFFECT = set('''absorption blindness hunger haste health_boost jump_boost levitation mining_fatigue nausea regeneration
saturation strength water_breathing wither poison instant_health slowness speed weakness resistance fire_resistance
invisibility night_vision glowing'''.split())

items_out = []
recipes_out = 0
for f in item_files:
    d = load(f)['minecraft:item']
    iid = path_of(d['description']['identifier'])
    c = d['components']
    it = {'id': iid, 'stack': c.get('minecraft:max_stack_size', 64)}
    fd = c.get('minecraft:food')
    um = c.get('minecraft:use_modifiers', {})
    if fd:
        it['food'] = {'nutrition': fd.get('nutrition', 0),
                      'saturation': round(fd.get('saturation_modifier', 0) * fd.get('nutrition', 0) * 2, 3),
                      'always': bool(fd.get('can_always_eat'))}
        it['consume_seconds'] = max(um.get('use_duration', 1.6), 0.05)
        it['anim'] = c.get('minecraft:use_animation', 'eat')
        if fd.get('using_converts_to'):
            it['converts_to'] = path_of(fd['using_converts_to'])
    cd = c.get('minecraft:cooldown')
    if cd:
        it['cooldown'] = cd['duration']
    if 'minecraft:projectile' in c:
        it['gun'] = path_of(c['minecraft:projectile']['projectile_entity'])
    if 'minecraft:fuel' in c:
        it['fuel_ticks'] = int(c['minecraft:fuel']['duration'] * 20)
    ef = effects.get(iid, {})
    adds = []
    for n, dur, amp in ef.get('add', []):
        n = EFFECT_MAP.get(n, n)
        if n not in VALID_EFFECT:
            report['bad_effect'].append((iid, n)); continue
        adds.append({'effect': n, 'ticks': dur, 'amp': amp})
    if adds:
        it['effects'] = adds
    rem = [EFFECT_MAP.get(n, n) for n in ef.get('remove', [])]
    if rem:
        it['remove_effects'] = rem
    if ef.get('on_use_refund'):
        it['infinite'] = True
    items_out.append(it)

    # model + item definition
    tex = None
    icon = c.get('minecraft:icon')
    tname = 'pa_' + iid
    tex = item_tex.get(tname) or item_tex.get(icon.split(':')[-1] if isinstance(icon, str) else '', None)
    if tex is None:
        report['item_no_texture'].append(iid)
        continue
    wjson(RES + f'/assets/pa/models/item/{iid}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'pa:item/' + tex}})
    wjson(RES + f'/assets/pa/items/{iid}.json', {'model': {'type': 'minecraft:model', 'model': f'pa:item/{iid}'}})

# ---------------------------------------------------------------- blocks
blocks_out = []
blocks_json = load(R + '/blocks.json')
for f in block_files:
    d = load(f)['minecraft:block']
    bid = path_of(d['description']['identifier'])
    c = d['components']
    snd = blocks_json.get('pa:' + bid, {}).get('sound', 'normal')
    blocks_out.append({'id': bid, 'hardness': c.get('minecraft:destructible_by_mining', {}).get('seconds_to_destroy', 1.0),
                       'resistance': c.get('minecraft:destructible_by_explosion', {}).get('explosion_resistance', 3.0),
                       'friction': c.get('minecraft:friction', 0.6), 'light': c.get('minecraft:light_emission', 0),
                       'sound': snd, 'map_color': c.get('minecraft:map_color', '#808080'),
                       'tags': [k[4:] for k in c if k.startswith('tag:')]})
    t = blocks_json.get('pa:' + bid, {}).get('textures')
    if isinstance(t, dict):
        def T(x): return 'pa:block/' + blk_tex['pa_' + bid + '_' + x] if ('pa_' + bid + '_' + x) in blk_tex else None
        top, bot, side = t.get('up'), t.get('down'), t.get('side')
        mt = {k: 'pa:block/' + norm_name(v) for k, v in {'up': top, 'down': bot, 'side': side}.items()}
        model = {'parent': 'minecraft:block/cube_bottom_top', 'textures': {'top': mt['up'], 'bottom': mt['down'], 'side': mt['side'], 'particle': mt['side']}}
    else:
        tn = norm_name(t or ('pa_' + bid))
        model = {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'pa:block/' + tn}}
    wjson(RES + f'/assets/pa/models/block/{bid}.json', model)
    wjson(RES + f'/assets/pa/blockstates/{bid}.json', {'variants': {'': {'model': f'pa:block/{bid}'}}})
    wjson(RES + f'/assets/pa/models/item/{bid}.json', {'parent': f'pa:block/{bid}'})
    wjson(RES + f'/assets/pa/items/{bid}.json', {'model': {'type': 'minecraft:model', 'model': f'pa:block/{bid}'}})
    lt = os.path.join(B, 'loot_tables/blocks/pa_' + bid + '.json')
    # block loot: empty bedrock table => drop itself (Java default behaviour for these simple blocks)
    drop_self = {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:item', 'name': 'pa:' + bid}],
                 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]}
    pools = load(lt).get('pools', []) if os.path.exists(lt) else []
    wjson(RES + f'/data/pa/loot_table/blocks/{bid}.json', drop_self)
    if pools:
        report['block_loot_note'].append(bid)

# ---------------------------------------------------------------- loot tables (entity + equipment)
def conv_loot(path):
    d = load(path)
    pools = []
    for pool in d.get('pools', []):
        entries = []
        for e in pool.get('entries', []):
            nm = java_item(e.get('name'))
            weight = e.get('weight', 1)
            if nm is None and e.get('name') != 'minecraft:air':
                report['loot_dropped_item'].append(e.get('name')); continue
            if nm == 'minecraft:air' or e.get('name') == 'minecraft:air':
                entries.append({'type': 'minecraft:empty', 'weight': weight}); continue
            ent = {'type': 'minecraft:item', 'name': nm, 'weight': weight}
            for fn in e.get('functions', []):
                if fn['function'] == 'set_count':
                    cnt = fn['count']
                    if isinstance(cnt, dict):
                        ent.setdefault('functions', []).append({'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': cnt['min'], 'max': cnt['max']}})
                    else:
                        ent.setdefault('functions', []).append({'function': 'minecraft:set_count', 'count': cnt})
            entries.append(ent)
        pools.append({'rolls': pool.get('rolls', 1), 'entries': entries})
    return {'type': 'minecraft:entity', 'pools': pools}


loot_names = set()
for p in glob.glob(B + '/loot_tables/entities/*.json'):
    n = os.path.basename(p)[3:-5]
    loot_names.add(n)
    wjson(RES + f'/data/pa/loot_table/entities/{n}.json', conv_loot(p))

# ---------------------------------------------------------------- recipes
def ing(k):
    nm = java_item(k['item'] if isinstance(k, dict) else k)
    return nm


for p in sorted(glob.glob(B + '/recipes/*.json')):
    d = load(p)
    for kind in d:
        if not kind.startswith('minecraft:recipe_'):
            continue
        r = d[kind]
        rid = r['description']['identifier'].replace(':', '_')
        rid = norm_name(rid)
        res = r.get('result') if 'result' in r else r.get('output')
        res = res if isinstance(res, dict) else {'item': res, 'count': 1}
        rname = java_item(res['item'])
        if rname is None:
            rname = ('pa:' + path_of(res['item'])) if path_of(res['item']) in PA_ITEMS or path_of(res['item']).endswith('_spawn_egg') else None
        if rname is None:
            report['recipe_skipped'].append((rid, res['item'])); continue
        out = None
        if kind == 'minecraft:recipe_shaped':
            key = {}
            bad = False
            for k, v in r['key'].items():
                n = ing(v)
                if n is None:
                    bad = True; report['recipe_bad_ing'].append((rid, v)); break
                key[k] = n
            if bad: continue
            out = {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': r['pattern'], 'key': key,
                   'result': {'id': rname, 'count': res.get('count', 1)}}
        elif kind == 'minecraft:recipe_shapeless':
            ings = []
            for v in r['ingredients']:
                n = ing(v)
                if n is None:
                    report['recipe_bad_ing'].append((rid, v)); ings = None; break
                ings.append(n)
            if ings is None: continue
            out = {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': ings,
                   'result': {'id': rname, 'count': res.get('count', 1)}}
        elif kind == 'minecraft:recipe_furnace':
            n = ing(r['input'])
            if n is None: report['recipe_bad_ing'].append((rid, r['input'])); continue
            out = {'type': 'minecraft:smelting', 'category': 'misc', 'ingredient': n, 'result': {'id': rname}, 'experience': 0.1, 'cookingtime': 200}
        else:
            report['recipe_unknown_kind'].append(kind); continue
        wjson(RES + f'/data/pa/recipe/{rid}.json', out)
        recipes_out += 1

# ---------------------------------------------------------------- entities (behavior)
def fam_of(allc):
    return allc.get('minecraft:type_family', {}).get('family', [])


def effective(e):
    comps = dict(e.get('components', {}))
    groups = e.get('component_groups', {})
    added = []

    def walk(x):
        if isinstance(x, dict):
            if 'add' in x:
                added.extend(x['add'].get('component_groups', []))
            if 'randomize' in x:
                cands = [r for r in x['randomize'] if not any('baby' in g for g in r.get('add', {}).get('component_groups', []))]
                walk(max(cands or x['randomize'], key=lambda r: r.get('weight', 0)))
            for s in x.get('sequence', []):
                walk(s)
    walk(e.get('events', {}).get('minecraft:entity_spawned', {}))
    for g in added:
        for k, v in groups.get(g, {}).items():
            comps[k] = v
    return comps


def families_in(filters, out):
    if isinstance(filters, dict):
        if filters.get('test') == 'is_family' and filters.get('operator', '==') == '==':
            out.add(filters.get('value'))
        if 'other_with_families' in filters:
            v = filters['other_with_families']
            out.update(v if isinstance(v, list) else [v])
        for v in filters.values():
            families_in(v, out)
    elif isinstance(filters, list):
        for v in filters:
            families_in(v, out)


def first_num(s, default):
    m = re.search(r'\?\s*([0-9.]+)', s) if isinstance(s, str) else None
    return float(m.group(1)) if m else (float(s) if isinstance(s, (int, float)) else default)


mobs, projectiles, spawns = [], [], []
spawn_eggs = []
client_files = {os.path.basename(p)[3:-5]: p for p in glob.glob(R + '/entity/pa_*.json')}
for f in ent_files:
    e = load(f)['minecraft:entity']
    ident = e['description']['identifier']
    eid = path_of(ident)
    c = effective(e)
    if 'minecraft:projectile' in c and 'minecraft:health' not in c:
        pr = c['minecraft:projectile']
        oh = pr.get('on_hit', {})
        eff = oh.get('mob_effect', {})
        ex = c.get('minecraft:explode')
        cb = c.get('minecraft:collision_box', {})
        prj = {'id': eid, 'damage': oh.get('impact_damage', {}).get('damage', 0), 'power': pr.get('power', 1.5),
               'gravity': pr.get('gravity', 0.03), 'destroy_on_hit': oh.get('impact_damage', {}).get('destroy_on_hit', True),
               'width': cb.get('width', 0.25), 'height': cb.get('height', 0.25), 'shoot_sound': pr.get('shoot_sound')}
        if eff.get('effect'):
            en = EFFECT_MAP.get(eff['effect'], eff['effect'])
            if en in VALID_EFFECT:
                prj['effect'] = {'effect': en, 'ticks': int(eff.get('duration', eff.get('durationnormal', 200)) * (20 if 'duration' in eff and eff['duration'] < 100 else 1)), 'amp': eff.get('amplifier', 0)}
        if ex:
            prj['explode'] = {'power': ex.get('power', 2), 'fire': bool(ex.get('causes_fire', ex.get('causesFire', False))),
                              'blocks': bool(ex.get('breaks_blocks', True))}
        # explode-groups (grenade bullets keep explode in a component group)
        projectiles.append(prj)
        continue
    cb = c.get('minecraft:collision_box', {'width': 0.6, 'height': 1.8})
    m = {'id': eid, 'width': cb.get('width', 0.6), 'height': cb.get('height', 1.8), 'scale': c.get('minecraft:scale', {}).get('value', 1.0),
         'health': c.get('minecraft:health', {}).get('max', c.get('minecraft:health', {}).get('value', 20)),
         'speed': c.get('minecraft:movement', {}).get('value', 0.23), 'families': fam_of(c)}
    if 'minecraft:attack' in c:
        a = c['minecraft:attack']['damage']
        m['attack'] = a if isinstance(a, (int, float)) else (a[1] if isinstance(a, list) else 2)
    if 'minecraft:follow_range' in c:
        v = c['minecraft:follow_range']; m['follow_range'] = v.get('value', 16) if isinstance(v, dict) else v
    if 'minecraft:knockback_resistance' in c:
        v = c['minecraft:knockback_resistance']; m['knockback_resistance'] = v.get('value', 0) if isinstance(v, dict) else v
    for k, name in [('minecraft:behavior.float', 'swim'), ('minecraft:behavior.panic', 'panic'), ('minecraft:behavior.leap_at_target', 'leap'),
                    ('minecraft:behavior.flee_sun', 'flee_sun'), ('minecraft:burns_in_daylight', 'burns_in_daylight'),
                    ('minecraft:fire_immune', 'fire_immune'), ('minecraft:can_fly', 'flying'),
                    ('minecraft:behavior.open_door', 'open_doors'), ('minecraft:annotation.break_door', 'break_doors'),
                    ('minecraft:behavior.random_stroll', 'stroll'), ('minecraft:behavior.random_look_around', 'look_around'),
                    ('minecraft:behavior.look_at_player', 'look_at_player'), ('minecraft:behavior.hurt_by_target', 'hurt_by'),
                    ('minecraft:can_climb', 'can_climb'), ('minecraft:break_blocks', 'break_blocks'),
                    ('minecraft:behavior.melee_attack', 'melee'), ('minecraft:behavior.melee_box_attack', 'melee'),
                    ('minecraft:behavior.delayed_attack', 'melee')]:
        if k in c:
            m[name] = True
    if 'minecraft:break_blocks' in c:
        m['break_blocks'] = [norm_name(x) for x in c['minecraft:break_blocks'].get('breakable_blocks', [])]
    if 'minecraft:behavior.nearest_attackable_target' in c:
        tg = c['minecraft:behavior.nearest_attackable_target']
        fams = set(); families_in(tg.get('entity_types', []), fams)
        m['targets'] = sorted(x for x in fams if x)
        m['target_must_see'] = bool(tg.get('must_see', False))
        m['target_radius'] = tg.get('within_radius', 16)
    if 'minecraft:behavior.avoid_mob_type' in c:
        av = c['minecraft:behavior.avoid_mob_type']
        fams = set(); families_in(av.get('entity_types', []), fams)
        m['avoid'] = {'families': sorted(x for x in fams if x), 'dist': av.get('max_dist', 6),
                      'walk': av.get('walk_speed_multiplier', 1), 'sprint': av.get('sprint_speed_multiplier', 1.2)}
    if 'minecraft:behavior.swell' in c and 'minecraft:explode' in c:
        ex = c['minecraft:explode']
        sw = c['minecraft:behavior.swell']
        m['swell'] = {'power': ex.get('power', 3), 'fuse': ex.get('fuse_length', ex.get('fuseLength', 1.5)),
                      'start': sw.get('start_distance', 2.5), 'stop': sw.get('stop_distance', 6.0),
                      'fire': bool(ex.get('causes_fire', False))}
    if 'minecraft:shooter' in c and 'minecraft:behavior.ranged_attack' in c:
        d = c['minecraft:shooter'].get('def', '')
        ra = c['minecraft:behavior.ranged_attack']
        if d.startswith('pa:') and path_of(d) in {p['id'] for p in projectiles} | {x for x in (path_of(ee['description']['identifier']) for ee in [load(ff)['minecraft:entity'] for ff in ent_files])}:
            kind = 'pa:' + path_of(d)
        elif 'wither_skull' in d:
            kind = 'wither_skull'
        else:
            kind = 'fireball'
        m['ranged'] = {'projectile': kind, 'interval_min': ra.get('attack_interval_min', 1), 'interval_max': ra.get('attack_interval_max', 3),
                       'radius': ra.get('attack_radius', 15)}
    if 'minecraft:spawn_entity' in c:
        se = c['minecraft:spawn_entity']
        if se.get('spawn_entity', '').startswith('pa:'):
            m['spawn_entity'] = {'id': path_of(se['spawn_entity']), 'wait_min': se.get('min_wait_time', 60), 'wait_max': se.get('max_wait_time', 60),
                                 'count': se.get('num_to_spawn', 1), 'single_use': bool(se.get('single_use', False))}
    if 'minecraft:area_attack' in c:
        aa = c['minecraft:area_attack']
        m['area_attack'] = {'range': aa.get('damage_range', 1.0), 'damage': aa.get('damage_per_tick', 1)}
    if 'minecraft:teleport' in c:
        m['teleport'] = True
    if 'minecraft:experience_reward' in c:
        m['xp'] = first_num(c['minecraft:experience_reward'].get('on_death', 0), 0)
    if 'minecraft:loot' in c:
        ln = os.path.basename(c['minecraft:loot']['table'])[3:-5]
        m['loot'] = ln if ln in loot_names else None
    if 'minecraft:equipment' in c:
        en = os.path.basename(c['minecraft:equipment']['table'])[3:-5]
        pth = B + f'/loot_tables/entities/pa_{en}.json' if not en.endswith('_equipment') else B + f'/loot_tables/entities/pa_{en}.json'
        if os.path.exists(B + f'/loot_tables/entities/{os.path.basename(c["minecraft:equipment"]["table"])}'):
            pools = []
            for pool in load(B + f'/loot_tables/entities/{os.path.basename(c["minecraft:equipment"]["table"])}').get('pools', []):
                ent = []
                for en2 in pool.get('entries', []):
                    nm = java_item(en2.get('name'))
                    ent.append({'item': nm, 'weight': en2.get('weight', 1)})  # item None == nothing
                if ent:
                    pools.append(ent)
            if pools:
                m['equipment'] = pools
    tt = c.get('minecraft:trade_table') or c.get('minecraft:economy_trade_table')
    if tt:
        tf = os.path.basename(tt['table']) if 'table' in tt else None
        if tf:
            tp = B + '/trades/entities/' + tf
            if os.path.exists(tp):
                tiers = []
                for t in load(tp)['tiers']:
                    for g in t['groups']:
                        for tr in g['trades']:
                            w = [(java_item(x['item']), x.get('quantity', 1)) for x in tr.get('wants', [])]
                            gv = [(java_item(x['item']), x.get('quantity', 1)) for x in tr.get('gives', [])]
                            if not w or not gv or any(x[0] is None for x in w + gv):
                                report['trade_skipped'].append((eid, [x['item'] for x in tr.get('wants', []) + tr.get('gives', [])])); continue
                            tiers.append({'wants': [{'item': a, 'n': b} for a, b in w[:2]], 'gives': {'item': gv[0][0], 'n': gv[0][1]},
                                          'max_uses': 12 if tr.get('max_uses', -1) < 0 else tr['max_uses'], 'xp': tr.get('trader_exp', 1)})
                if tiers:
                    m['trades'] = tiers
    if 'minecraft:rideable' in c and fam_of(c) and 'simple_car' in fam_of(c):
        m['vehicle'] = True
    mobs.append(m)
    # spawn egg
    if e['description'].get('is_spawnable', True):
        egg_tex = item_tex.get('pa_' + eid + '_spawn_egg')
        spawn_eggs.append({'id': eid, 'texture': egg_tex})
        if egg_tex:
            wjson(RES + f'/assets/pa/models/item/{eid}_spawn_egg.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'pa:item/' + egg_tex}})
            wjson(RES + f'/assets/pa/items/{eid}_spawn_egg.json', {'model': {'type': 'minecraft:model', 'model': f'pa:item/{eid}_spawn_egg'}})
        else:
            report['egg_no_texture'].append(eid)
            wjson(RES + f'/assets/pa/models/item/{eid}_spawn_egg.json', {'parent': 'minecraft:item/template_spawn_egg'})
            wjson(RES + f'/assets/pa/items/{eid}_spawn_egg.json', {'model': {'type': 'minecraft:model', 'model': f'pa:item/{eid}_spawn_egg', 'tints': [
                {'type': 'minecraft:constant', 'value': 8421504}, {'type': 'minecraft:constant', 'value': 4210752}]}})

# spawn rules
for p in glob.glob(B + '/spawn_rules/*.json'):
    d = load(p)['minecraft:spawn_rules']
    cond = d['conditions'][0]
    spawns.append({'id': path_of(d['description']['identifier']),
                   'weight': cond.get('minecraft:weight', {}).get('default', 2),
                   'min': cond.get('minecraft:herd', {}).get('min_size', 1), 'max': cond.get('minecraft:herd', {}).get('max_size', 1),
                   'biomes': ['swamp', 'mangrove_swamp'] if 'swamp' in json.dumps(cond) else ['plains'],
                   'category': 'monster', 'max_light': cond.get('minecraft:brightness_filter', {}).get('max', 15)})
    # NOTE: bedrock tag "mirbukaski" (custom biome of another pack) has no Java equivalent -> only swamp rules are kept

# ---------------------------------------------------------------- bedrock client assets (geometry / animations / controllers)
def conv_geometry(path):
    d = load(path)
    out = {}
    geos = []
    if 'minecraft:geometry' in d:
        for g in d['minecraft:geometry']:
            ds = g['description']
            geos.append((ds['identifier'], ds.get('texture_width', 64), ds.get('texture_height', 64), g.get('bones', [])))
    else:
        for k, v in d.items():
            if k.startswith('geometry.'):
                geos.append((k.split(':')[0], v.get('texturewidth', 64), v.get('textureheight', 64), v.get('bones', [])))
    for gid, tw, th, bones in geos:
        ob = []
        for b in bones:
            pv = b.get('pivot', [0, 0, 0])
            cubes = []
            for cu in b.get('cubes', []):
                uv = cu.get('uv', [0, 0])
                sz = cu['size']
                if isinstance(uv, dict):
                    nf = uv.get('north', {}).get('uv')
                    if nf:
                        uv = [nf[0] - sz[2], nf[1] - sz[2]]
                    else:
                        uv = [0, 0]
                    report['perface_uv_approx'].append(gid)
                cubes.append({'o': cu['origin'], 's': sz, 'uv': uv, 'inf': cu.get('inflate', b.get('inflate', 0)),
                              'mir': cu.get('mirror', b.get('mirror', False)),
                              'piv': cu.get('pivot'), 'rot': cu.get('rotation')})
            ob.append({'name': b['name'], 'parent': b.get('parent'), 'pivot': pv, 'rot': b.get('rotation', [0, 0, 0]), 'cubes': cubes})
        out[gid] = {'tw': tw, 'th': th, 'bones': ob}
    return out


geos = {}
for p in glob.glob(R + '/models/entity/*.json'):
    try:
        geos.update(conv_geometry(p))
    except Exception as ex:
        report['geometry_error'].append((p, str(ex)))
wjson(RES + '/assets/pa/bedrock/geometry.json', geos)

anims = {}
for p in glob.glob(R + '/animations/*.json'):
    anims.update(load(p).get('animations', {}))
wjson(RES + '/assets/pa/bedrock/animations.json', anims)
ctrls = {}
for p in glob.glob(R + '/animation_controllers/*.json'):
    ctrls.update(load(p).get('animation_controllers', {}))
wjson(RES + '/assets/pa/bedrock/controllers.json', ctrls)

clients = {}
for eid, p in client_files.items():
    d = load(p)['minecraft:client_entity']['description']
    sc = d.get('scripts', {})
    ctl = {}
    for x in d.get('animation_controllers', []):
        if isinstance(x, dict):
            ctl.update(x)
    texs = {k: norm_name(os.path.basename(v)) for k, v in d.get('textures', {}).items()}
    for k, v in d.get('textures', {}).items():
        if os.path.splitext(os.path.basename(v))[0] not in ent_tex:
            report['entity_texture_missing'].append((eid, v))
    clients[eid] = {'geometry': {k: v for k, v in d.get('geometry', {}).items()}, 'textures': texs,
                    'animations': d.get('animations', {}), 'controllers': ctl,
                    'animate': sc.get('animate', []), 'pre_animation': sc.get('pre_animation', []),
                    'initialize': sc.get('initialize', []), 'scale': sc.get('scale')}
wjson(RES + '/assets/pa/bedrock/entities.json', clients)

# ---------------------------------------------------------------- tags
wjson(RES + '/data/minecraft/tags/block/mineable/pickaxe.json', {'values': ['pa:' + b for b in BLOCKS]})

# ---------------------------------------------------------------- lang out
wjson(RES + '/assets/pa/lang/en_us.json', jlang)
wjson(RES + '/assets/pa/lang/ru_ru.json', jlang)

# ---------------------------------------------------------------- content
wjson(RES + '/pa_content.json', {'items': items_out, 'blocks': blocks_out, 'mobs': mobs, 'projectiles': projectiles,
                                 'spawn_eggs': spawn_eggs, 'spawns': spawns})

print('items', len(items_out), 'blocks', len(blocks_out), 'mobs', len(mobs), 'projectiles', len(projectiles),
      'eggs', len(spawn_eggs), 'recipes', recipes_out, 'geometries', len(geos), 'animations', len(anims), 'controllers', len(ctrls),
      'client entities', len(clients))
for k, v in report.items():
    print('REPORT', k, len(v), sorted(set(map(str, v)))[:12])
