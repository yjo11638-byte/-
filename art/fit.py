"""Fits the mobs that carry the giants to the new bodies: hit box, step, reach, muzzle, rush and blink checks.

    python fit.py <data/aetherfall folder> <Foes.java>      (safe to run again)
"""
import os, re, sys
root, foes = sys.argv[1:3]; fn = os.path.join(root, 'function')
rows = re.findall(r'new Kind\("(\w+)",.*?([\d.]+)F, "', open(foes, encoding='utf-8').read())
TALL = {'wither_skeleton': 2.4, 'evoker': 1.95, 'husk': 1.95, 'vindicator': 1.95, 'piglin_brute': 1.95, 'stray': 1.99}


def edit(name, change):
    p = os.path.join(fn, name); t = open(p, encoding='utf-8').read(); n = change(t)
    if n != t: open(p, 'w', encoding='utf-8', newline='\n').write(n)


for i, (name, half) in enumerate(rows):
    H = 2 * float(half); reach = round(.21 * H, 2)

    def summon(t):
        mob = re.search(r'summon minecraft:(\w+)', t).group(1); scale = .70 * H / TALL[mob]
        t = re.sub(r'(\{id:"minecraft:scale",base:)[\d.]+d', lambda m: m.group(1) + '%.2fd' % scale, t)
        t = re.sub(r',\{id:"minecraft:step_height",base:[\d.]+d\}', '', t)
        t = re.sub(r'(\{id:"minecraft:scale",base:[\d.]+d\})', r'\1,{id:"minecraft:step_height",base:1.6d}', t)
        # how far a plain blow lands beyond the body
        part = '"minecraft:attack_range":{max_reach:%.2ff}' % reach
        t = re.sub(r'"minecraft:attack_range":\{[^}]*\},?', '', t).replace(',components:{}', '')
        if 'mainhand:{id:' not in t: t = re.sub(r'\}(\s*\n)', r',equipment:{mainhand:{id:"minecraft:stick",count:1}},drop_chances:{mainhand:0f}}\1', t, count=1)
        if re.search(r'mainhand:\{id:"[^"]+",count:1,components:\{', t): t = re.sub(r'(mainhand:\{id:"[^"]+",count:1,components:\{)', lambda m: m.group(1) + part + ',', t)
        else: t = re.sub(r'(mainhand:\{id:"[^"]+",count:1)\}', lambda m: m.group(1) + ',components:{' + part + '}}', t)
        print(i, name, 'body %.1f' % H, 'box %.1f x %.1f' % (scale * (.7 if mob == 'wither_skeleton' else .6), scale * TALL[mob]), 'reach', reach)
        return t
    edit('boss.mcfunction' if i == 0 else f'boss/spawn{i}.mcfunction', summon)

    for f in sorted(os.listdir(os.path.join(fn, 'boss'))):
        if not re.match(rf'b{i}_\d+\.mcfunction$', f): continue

        def moves(t):
            out = []
            for line in t.split('\n'):
                m = re.search(r'positioned ~ ~[\d.]+ ~ facing entity .* eyes rotated ~(-?\d*) ~ run function aetherfall:boss/orb/', line)
                if m:  # aimed shots leave the hands, rings stay low so that they still cross the floor
                    turn = int(m.group(1) or 0); line = re.sub(r'positioned ~ ~[\d.]+ ~', 'positioned ~ ~%.1f ~' % (.42 * H if abs(turn) <= 24 else 1.7), line, count=1)
                if 'feet rotated ~ 0 if block' in line:
                    line = re.sub(r'distance=[\d.]+\.\.24', 'distance=%.1f..24' % (2.0 + .15 * H), line)
                    line = re.sub(r'if block \^ .*? run tp', 'if block ^ ^0.3 ^2 #aetherfall:pass if block ^ ^1.3 ^2 #aetherfall:pass if block ^ ^3.3 ^2 #aetherfall:pass if block ^1 ^2 ^1.6 #aetherfall:pass if block ^-1 ^2 ^1.6 #aetherfall:pass run tp', line)
                if 'positioned ^ ^ ^-5 if block' in line and '~ ~4 ~' not in line:
                    line = line.replace(' run tp @s', ''.join(f' if block {q} #aetherfall:pass' for q in ('~ ~2 ~', '~ ~4 ~', '~1 ~1 ~1', '~-1 ~1 ~1', '~1 ~1 ~-1', '~-1 ~1 ~-1')) + ' run tp @s')
                out.append(line)
            return '\n'.join(out)
        edit('boss/' + f, moves)