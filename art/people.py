"""blender -b --factory-startup -P art/people.py -- <out folder> <names|all|town number> [game=folder] [look] [face]
Everyone who lives in the seven towns. Each one is dressed here by hand from the pieces in folk.py."""
import os, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from folk import *

PEOPLE = {}


def person(name, town, title='', fem=0, fat=0.0, **build):
    def wrap(fn):
        PEOPLE[name] = dict(town=town, title=title, fem=fem, fat=fat, build=build, make=fn)
        return fn
    return wrap


def shirt(p, c, g=0.0, r=1.0, puff=0.0, cuff=None, bare=False, **kw):
    m = tint(c)
    trunk(p, m, g, **kw)
    sleeves_(p, m, None, r, puff, tint(cuff) if cuff and cuff.startswith('#') else cuff, bare=bare)
    return m


def coat(p, c, trim=None, long=.55, g=.013, v=.34, lapel=None, r=1.12, cuff=None, wide=.055, arc=(-66, 246), flare=.35, lining=None):
    """An open coat with collar, cuffs and tails."""
    m = tint(c)
    trunk(p, m, g, True, 1300, v=v, wide=.05)
    sleeves_(p, m, None, r, 0, tint(cuff) if cuff and cuff.startswith('#') else cuff)
    lapels(p, tint(lapel) if lapel else m, 1.10, wide, trim)
    skirt(p, m, long, 1.35, flare, arc, trim, 1.05, tint(lining) if lining else None, r=1.06)
    return m


def vest(p, c, g=.012, v=.26, wide=.040, kind='cloth', trim=None):
    m = tint(c, kind)
    trunk(p, m, g, False, 1100, low=1.00, v=v, wide=wide, short=True)
    if trim:
        p.girdle(trim, 1.012, .012, .006, .008, 28)
    return m


def tunic(p, c, trim=None, long=.34, r=1.0, puff=0.0, cuff=None, bare=False, belt='#4a2d1b', buckle='gold', flare=.35, g=.004, **kw):
    m = shirt(p, c, g, r, puff, cuff, bare, **kw)
    skirt(p, m, long, 1.4, flare, None, trim, 1.04)
    if belt:
        belt_(p, tint(belt, 'leather'), buckle)
    return m


def robe_(p, c, trim=None, wide=.095, lapel=None, long=1.02, sash=None, cross=True, lining=None, gather=1.6, flare=.26, neck='#efe7d8', drop=.12):
    """A long robe with hanging sleeves."""
    trunk(p, tint(neck), 0, True, 700)
    m = tint(c)
    trunk(p, m, .010, True, 1200, v=.16 if cross else .10, wide=.05)
    wide_sleeves(p, m, trim, wide, drop, tint(lining) if lining else None)
    if lapel:
        lapels(p, tint(lapel) if lapel.startswith('#') else lapel, wide=.050, trim=None, cross=cross, stand_=False)
    skirt(p, m, long, gather, flare, None, trim, 1.05, cols=46, rows=16)
    if sash:
        belt_(p, tint(sash), None, 1.06, .085, .012, True)
    return m


def kimono(p, c, collar='#efe6d6', obi='#7a2f3a', hem=None, cord=None, wide=.105, drop=.22, bow=True):
    trunk(p, tint('#f0e8da'), 0, True, 700)
    m = tint(c)
    trunk(p, m, .010, True, 1200, v=.14, wide=.05)
    wide_sleeves(p, m, None, wide, drop, tint(hem) if hem else None)
    lapels(p, tint(collar), wide=.052, cross=True, stand_=False)
    skirt(p, m, 1.00, 1.18, .10, None, tint(hem) if hem else None, 1.05, cols=42, rows=16, trim_r=.011)
    o = tint(obi)
    p.girdle(o, 1.130, .150 if p.fem else .075, .016, .016, 30, rows=4)
    if cord:
        p.girdle(tint(cord), 1.130, .016, .032, .010, 30)
        p.s.ball(p.w, tint(cord), p.front(0, 1.130, .040), .015, 8, 5, (1.2, .7, .9))
    if p.fem and bow:
        q = p.front(0, 1.15, .030, True)
        for d in (-1, 1):
            p.s.box(p.w, o, q + V((d * .055, .030, .015)), (.115, .060, .115), (0, d * 12, 0), .022)
        p.s.box(p.w, o, q + V((0, .045, .010)), (.045, .055, .100), bevel=.018)
        p.s.sheet('skirtB', o, lambda u, v: q + V(((u - .5) * .12, .030 + .03 * v, -.03 - .24 * v)), 4, 6, .012, smooth='soft')
    return m


def geta(p, sock='#ece6da'):
    boots(p, tint(sock), .16, None, '#5a3a24')


# ================================================================ 0 Luminar, the harbour city: navy, white and gold
@person('elysia', 0, '항만장 엘리시아', 1)
def _(p):
    visage(p, 'fair', 'blue', 'gold', 0, smile=.8)
    mane(p, 'bun', 'gold', 3)
    shirt(p, '#f1ece2')
    coat(p, '#24406f', 'gold', .78, lapel='#f3eee2', cuff='#f3eee2', lining='#8c2f35')
    buttons(p, 'gold', .052, 1.40, 1.12, 4)
    trousers(p, tint('#e9e1d0'))
    boots(p, tint('#3a2418', 'leather'), .50, tint('#5c3a25', 'leather'))
    for d in (-1, 1):
        fringe_(p, 'gold', d)
    hat(p, 'captain', '#24406f', 'gold')
    p.dot('gold', -.075, 1.42, .013)
    p.band(tint('#8c2f35'), [(.135, 1.50), (.03, 1.32), (-.11, 1.10)], .050, .020)
    prop(p, 'map')


@person('orbel', 0, '별지기 오르벨', 0, hunch=.03)
def _(p):
    visage(p, 'pale', 'violet', 'white', .9, .97, nose=1.0, smile=.6)
    mane(p, 'long', 'white', 4, .34)
    whiskers(p, 'white', 'long', .30)
    m = robe_(p, '#2c2f63', 'gold', lapel='#c9a24a', sash='#8f6fc0', lining='#4b3a7c')
    cloak(p, tint('#1f2350'), 1.25, tint('#4b3a7c'), 'gold')
    boots(p, tint('#2b2027', 'leather'), .16)
    hat(p, 'wizard', '#2c2f63', '#d9b24f')
    for x, z in ((-.07, 1.38), (.08, 1.30), (-.05, 1.22)):
        star4(p.s, p.w, 'gold', p.front(x, z, .006), .018, .006)
    prop(p, 'staff', '#7fd0ff')


@person('toma', 0, '길잡이 토마', 0)
def _(p):
    visage(p, 'warm', 'green', 'brown', .15, smile=.9)
    mane(p, 'messy', 'brown', 5)
    tunic(p, '#4f7a58', None, .30, cuff='#6b4a2e')
    cloak(p, tint('#8a5a34'), .95, tint('#c9a878'))
    trousers(p, tint('#6b5540'))
    boots(p, tint('#4b2f1d', 'leather'), .46, tint('#7a5233', 'leather'))
    p.band(tint('#d8c9a2'), [(-.085, 1.535), (0, 1.480), (.085, 1.535)], .060, .012)
    satchel(p, '#7a4f2c', 1)
    pouch(p, a=-120)
    prop(p, 'spyglass')


@person('hanna', 0, '보급관 한나', 1, .45)
def _(p):
    visage(p, 'rose', 'brown', 'copper', .2, 1.04, smile=1.0)
    mane(p, 'crown', 'copper', 6)
    shirt(p, '#efe6d2', 0, 1.05, .012, bare=True)
    vest(p, '#8c3f34', trim=None)
    skirt(p, tint('#3f5a78'), .80, 1.7, .45, None, tint('#e6d8b4'))
    apron(p, tint('#efe8d8'), True, .62, .30)
    boots(p, tint('#4a2d1b', 'leather'), .30)
    keys(p, -20)
    prop(p, 'basket', 'fruit')


@person('vargas', 0, '선장 바르가스', 0, .30, shoulder=1.08, chest=1.08, limb=1.10)
def _(p):
    visage(p, 'tan', 'grey', 'dark', .65, 1.05, nose=1.1, jaw=1.08, smile=.3)
    mane(p, 'tail', 'dark', 7, .20)
    whiskers(p, 'dark', 'full', .13)
    shirt(p, '#ece3d0')
    coat(p, '#6e2028', 'gold', .80, lapel='#b8863a', cuff='#b8863a', lining='#2a1a1c')
    belt_(p, tint('#3a2316', 'leather'), 'gold', 1.06, .060, .022)
    trousers(p, tint('#3a3a44'), .010)
    boots(p, tint('#2a1a12', 'leather'), .54, tint('#4d3020', 'leather'), wide=1.06)
    hat(p, 'captain', '#241a1e', 'gold')
    p.s.horn('head', tint('#e9e2d6'), [(.06, .10, 1.94), (.11, .16, 2.02), (.13, .24, 2.03), (.12, .30, 1.98)], .022, .004, 7, 9, flat=.4)
    prop(p, 'spyglass')


@person('mei', 0, '빵장수 메이', 1, .15)
def _(p):
    visage(p, 'rose', 'amber', 'brown', 0, 1.02, smile=1.0)
    mane(p, 'bob', 'brown', 8)
    shirt(p, '#f4ead6', 0, 1.05, .014, bare=True)
    vest(p, '#d08a3c')
    skirt(p, tint('#b8643a'), .78, 1.7, .45)
    apron(p, tint('#fbf4e6'), True, .60, .29, trim=tint('#d08a3c'))
    boots(p, tint('#6b4325', 'leather'), .22)
    hat(p, 'baker', '#fbf6ea')
    prop(p, 'basket', 'bread')


@person('jamil', 0, '향신료 상인 자밀', 0, .20)
def _(p):
    visage(p, 'brown', 'dark', 'black', .3, smile=.8, nose=.9)
    mane(p, 'short', 'black', 9)
    whiskers(p, 'black', 'goatee', .05)
    robe_(p, '#c0702c', 'gold', lapel='#7a2432', sash='#7a2432', lining='#e2b660')
    boots(p, tint('#7a4a28', 'leather'), .16, toe=.03)
    hat(p, 'turban', '#e9d9b6', '#c23b4a')
    necklace(p, 'gold', '#c23b4a' and tint('#c23b4a', 'skin', rough=.15), .12)
    prop(p, 'bottle', '#d08a2c')


@person('teo', 0, '활 장인 테오', 0, limb=.95)
def _(p):
    visage(p, 'fair', 'green', 'ash', .1, .97)
    mane(p, 'back', 'ash', 10)
    shirt(p, '#e8dfc8', 0, 1, 0, bare=True)
    vest(p, '#5c6b3a', kind='leather')
    skirt(p, tint('#5c6b3a'), .24, 1.2, .3, None, None, 1.03)
    belt_(p, tint('#4a2d1b', 'leather'))
    trousers(p, tint('#7d6a4a'))
    boots(p, tint('#4b2f1d', 'leather'), .48, tint('#6d4629', 'leather'))
    hat(p, 'flat', '#4a5a30')
    p.s.horn('head', tint('#c8493a'), [(.085, .02, 1.92), (.11, .08, 1.98), (.115, .16, 2.02)], .012, .002, 6, 7, flat=.4)
    pouch(p, a=-125)
    p.hold = ''


@person('brit', 0, '가죽 장인 브리트', 1)
def _(p):
    visage(p, 'warm', 'grey', 'red', .2)
    mane(p, 'braid', 'red', 11, .34)
    shirt(p, '#c9bda2', 0, 1, 0, bare=True)
    apron(p, tint('#6d4123', 'leather'), True, .52, .30, strap=tint('#3f2615', 'leather'))
    trousers(p, tint('#4b4a52'))
    boots(p, tint('#39241a', 'leather'), .46)
    p.glove = tint('#5a3a22', 'leather')
    pouch(p, a=-130)
    pouch(p, '#7a5233', -48, .97, .85)


@person('fiona', 0, '연금술사 피오나', 1)
def _(p):
    visage(p, 'pale', 'teal', 'plum', 0, .98, smile=.6)
    mane(p, 'waves', 'plum', 12, .30)
    robe_(p, '#2f5c5e', 'gold', .085, '#e2d6b2', sash='#c9a24a', lining='#173234')
    shawl(p, tint('#4d8a83'), 'gold', 1.36)
    boots(p, tint('#2b2027', 'leather'), .20)
    hat(p, 'goggles', '#000000', '#b98a35')
    for a, c in ((-125, '#b84a6a'), (-105, '#d8a23a'), (-62, '#4aa0c8')):
        bottle(p, c, a)
    prop(p, 'bottle', '#58c98a')


@person('rodan', 0, '무기상 로단', 0, .10, shoulder=1.10, chest=1.10, limb=1.22)
def _(p):
    visage(p, 'tan', 'brown', 'dark', .4, 1.05, jaw=1.12, smile=.3, brows=1.25)
    mane(p, 'bald', 'dark', 13)
    whiskers(p, 'dark', 'walrus')
    shirt(p, '#8a8274', 0, 1.1, 0, bare=True)
    apron(p, tint('#4a2f1e', 'leather'), True, .54, .33, strap=tint('#2c1b11', 'leather'))
    trousers(p, tint('#3d3a3c'))
    boots(p, tint('#2c1c13', 'leather'), .44, wide=1.08)
    prop(p, 'hammer')


@person('greta', 0, '갑옷상 그레타', 1, .10, shoulder=1.00, limb=1.02, chest=1.0)
def _(p):
    visage(p, 'ruddy', 'blue', 'straw', .25, 1.02, jaw=1.06)
    mane(p, 'twins', 'straw', 14, .24)
    shirt(p, '#6f7683', 0, 1.05)
    vest(p, '#8e96a4', .016, .16, kind='metal')
    skirt(p, tint('#58392a', 'leather'), .44, 1.2, .3)
    belt_(p, tint('#33201a', 'leather'), 'silver', 1.03, .055)
    trousers(p, tint('#4a4650'))
    boots(p, tint('#2e2320', 'leather'), .50, tint('#8e96a4', 'metal'))
    mantle(p, tint('#8e96a4', 'metal'), 'gold', .95)
    prop(p, 'hammer')


@person('niko', 0, '생선 장수 니코', 0, .25)
def _(p):
    visage(p, 'tan', 'blue', 'grey', .5, smile=.9, nose=1.0)
    mane(p, 'short', 'grey', 15)
    whiskers(p, 'grey', 'full', .06)
    shirt(p, '#d8dfe4', 0, 1.05, 0, bare=True)
    for z in (1.14, 1.21, 1.28, 1.35, 1.42):
        p.girdle(tint('#33567e'), z, .026, .003, .004, 30)
    apron(p, tint('#4c6a72', 'leather'), True, .60, .31)
    trousers(p, tint('#39424e'), .012)
    boots(p, tint('#2f3a34', 'leather'), .52, tint('#4a5a50', 'leather'), wide=1.08)
    hat(p, 'scarf', '#b8402f')
    prop(p, 'fish')


@person('hagen', 0, '석공 하겐', 0, .20, shoulder=1.14, chest=1.14, limb=1.25, hand=1.16)
def _(p):
    visage(p, 'ruddy', 'grey', 'ash', .55, 1.08, nose=1.1, jaw=1.12, smile=.4)
    mane(p, 'short', 'ash', 16)
    whiskers(p, 'ash', 'full', .10)
    shirt(p, '#a89a84', 0, 1.12, 0, bare=True)
    vest(p, '#5e5a58', kind='leather')
    belt_(p, tint('#3e281a', 'leather'), 'silver', 1.02, .060)
    trousers(p, tint('#6a6258'), .010)
    boots(p, tint('#4a3a2c', 'leather'), .40, wide=1.10)
    hat(p, 'flat', '#77706a')
    pouch(p, a=-125, size=1.1)
    prop(p, 'hammer')


@person('lily', 0, '직물 상인 릴리', 1)
def _(p):
    visage(p, 'fair', 'violet', 'dark', 0, .97, smile=.8)
    mane(p, 'waves', 'dark', 17, .22)
    shirt(p, '#f0e2ea', 0, 1.1, .022)
    vest(p, '#7a4a86', trim='gold')
    skirt(p, tint('#a8456a'), .92, 1.9, .55, None, 'gold')
    shawl(p, tint('#e0b84f'), tint('#a8456a'), 1.40)
    boots(p, tint('#4a2d3b', 'leather'), .20)
    hat(p, 'beret', '#7a4a86', 'gold')
    prop(p, 'cloth')


@person('kaisar', 0, '길드장 카이사르', 0, .10, shoulder=1.14, chest=1.12, limb=1.18)
def _(p):
    visage(p, 'warm', 'amber', 'grey', .7, 1.05, nose=1.0, jaw=1.10, smile=.2)
    p.s.tube('head', tint('#c98f78', 'skin'), [(.036, -.099, 1.862), (.044, -.094, 1.828), (.050, -.088, 1.785), (.047, -.083, 1.755)], .0022, 5, 8)
    mane(p, 'back', 'grey', 18)
    whiskers(p, 'grey', 'full', .07)
    shirt(p, '#3b3230')
    coat(p, '#7a1f26', 'gold', .84, lapel='#2a1c1c', cuff='#2a1c1c', lining='#c08a34')
    belt_(p, tint('#2c1b13', 'leather'), 'gold', 1.06, .062, .022)
    trousers(p, tint('#2b2a30'))
    boots(p, tint('#241812', 'leather'), .54, tint('#4a2f1f', 'leather'))
    mantle(p, tint('#9a7a35', 'metal'), 'gold')
    ruff(p, tint('#6d5a48', 'fur'), .195, 1.548, .85, 5, 60)
    cloak(p, tint('#2a1c1c'), 1.22, tint('#7a1f26'))
    p.dot('gold', -.075, 1.40, .017)


@person('lucielle', 0, '대신관 루시엘', 1)
def _(p):
    visage(p, 'pale', 'amber', 'silver', .1, .97, smile=.7)
    mane(p, 'long', 'silver', 19, .55)
    robe_(p, '#f3eee2', 'gold', .115, '#c9a24a', sash=None, cross=False, lining='#e2c46f', drop=.20)
    for d in (-1, 1):
        p.band(tint('#e2b64c'), [(d * .085, 1.54), (d * .085, 1.30), (d * .088, 1.02), (d * .096, .62)], .062, .016, n=16)
        p.band('gold', [(d * .096, .66), (d * .096, .62)], .070, .022, n=3)
    cloak(p, tint('#e9e2d2'), 1.45, tint('#c9a24a'), 'gold', 1.35, .6)
    boots(p, tint('#d8cdb4', 'leather'), .16)
    hat(p, 'mitre', '#f6f1e4', 'gold')
    necklace(p, 'gold', tint('#ffd76a', 'skin', rough=.1), .14)
    prop(p, 'staff', '#ffd45a')


@person('luminar_a', 0)
def _(p):                                                   # a deckhand
    visage(p, 'tan', 'brown', 'brown', .1, smile=.8)
    mane(p, 'messy', 'brown', 31)
    shirt(p, '#e8e6de', 0, 1, 0, bare=True)
    for z in (1.12, 1.19, 1.26, 1.33, 1.40):
        p.girdle(tint('#2d4c78'), z, .024, .003, .004, 30)
    p.band(tint('#b8402f'), [(-.085, 1.545), (0, 1.480), (.085, 1.545)], .055, .010)
    belt_(p, tint('#8c5f34', 'leather'), 'gold', 1.02)
    trousers(p, tint('#3d5678'), .016)
    boots(p, tint('#4b2f1d', 'leather'), .22)
    rope(p, 1)


@person('luminar_b', 0, fem=1)
def _(p):                                                   # a townswoman out for the market
    visage(p, 'fair', 'green', 'copper', 0, smile=.9)
    mane(p, 'braid', 'copper', 32)
    shirt(p, '#f5eee0', 0, 1.1, .020)
    vest(p, '#2f5f8c')
    skirt(p, tint('#5d8fb8'), .90, 1.8, .50, None, tint('#f5eee0'))
    boots(p, tint('#5a3a24', 'leather'), .18)
    hat(p, 'straw', '#dcc27e', '#2f5f8c')
    prop(p, 'basket', 'flower')


@person('luminar_c', 0, fat=.5)
def _(p):                                                   # a shipping merchant
    visage(p, 'rose', 'brown', 'ash', .4, 1.06, smile=.6)
    mane(p, 'curly', 'ash', 33)
    whiskers(p, 'ash', 'moustache')
    shirt(p, '#f0e8d8')
    vest(p, '#b88a3c', .010, .22)
    buttons(p, 'gold', 0, 1.30, 1.06, 5)
    coat(p, '#3d5a50', 'gold', .62, .026, .40, '#2a4038', wide=.060)
    trousers(p, tint('#c9bb9c'), .006)
    boots(p, tint('#2c1d16', 'leather'), .24)
    prop(p, 'ledger', '#2a4038')


@person('luminar_d', 0, fem=1, hunch=.02)
def _(p):                                                   # an old net mender
    visage(p, 'warm', 'grey', 'white', .9, smile=.9)
    mane(p, 'bun', 'white', 34)
    shirt(p, '#c9b8a0')
    skirt(p, tint('#4a4660'), .86, 1.6, .42)
    apron(p, tint('#d8cdb8'), False, .56, .28)
    shawl(p, tint('#7c3f4c'), tint('#d8b878'), 1.26)
    boots(p, tint('#3a2a22', 'leather'), .16)


# ================================================================ 1 Frosthelm: fur, iron and dark wool
@person('halvar', 1, '장로 할바르', 0, .15, shoulder=1.12, chest=1.14, limb=1.10)
def _(p):
    visage(p, 'ruddy', 'blue', 'white', 1.0, 1.05, nose=1.1, smile=.4)
    mane(p, 'long', 'white', 41, .26)
    whiskers(p, 'white', 'long', .34)
    p.s.ring('head', 'gold', (0, -.090, 1.600), (0, 0, 1), .014, .006, 14, 6)
    tunic(p, '#4a5a72', 'silver', .62, cuff='#6b5a48', g=.006)
    p.band(tint('#8a7a66', 'leather'), [(-.12, 1.50), (0, 1.30), (.12, 1.08)], .040, .012)
    cloak(p, tint('#5a4636', 'fur'), 1.35, tint('#3a2c24'))
    ruff(p, tint('#cfc6ba', 'fur'), .225, 1.545, 1.25, 4, 100)
    trousers(p, tint('#4a4038'))
    boots(p, tint('#4a3222', 'leather'), .46, tint('#cfc6ba', 'fur'))
    hat(p, 'circlet', '#7fd0ff', 'silver')
    prop(p, 'staff', '#a8e4ff')


@person('ingrid', 1, '모피 상인 잉그리드', 1, .10)
def _(p):
    visage(p, 'fair', 'blue', 'gold', .1, smile=.7)
    mane(p, 'twins', 'gold', 42, .36)
    tunic(p, '#8c3b34', tint('#e2d6bc'), .70, 1.06, .008, '#e2d6bc')
    ruff(p, tint('#e6e0d6', 'fur'), .200, 1.545, 1.15, 5, 96)
    trousers(p, tint('#5a4a3c'))
    boots(p, tint('#6b4a30', 'leather'), .46, tint('#e6e0d6', 'fur'))
    for d in ('.L', '.R'):
        fur_ring(p, 'armL' + d, tint('#e6e0d6', 'fur'), p.s.j('armL' + d).lerp(p.s.j('hand' + d), .84), p.s.j('hand' + d) - p.s.j('armL' + d), .046, .018, 12, 3)
    pouch(p, a=-125)
    prop(p, 'cloth', '#8a7458')


@person('torvald', 1, '대장장이 토르발', 0, .15, shoulder=1.20, chest=1.20, limb=1.35, hand=1.20)
def _(p):
    visage(p, 'ruddy', 'grey', 'red', .4, 1.08, nose=1.1, jaw=1.12, smile=.4, brows=1.3)
    mane(p, 'tail', 'red', 43, .16)
    whiskers(p, 'red', 'full', .20)
    shirt(p, '#5e564e', 0, 1.1, 0, bare=True)
    apron(p, tint('#3f2a1d', 'leather'), True, .56, .35, strap=tint('#241610', 'leather'))
    trousers(p, tint('#3c3a40'), .008)
    boots(p, tint('#3a281c', 'leather'), .46, tint('#7a6552', 'fur'), wide=1.10)
    ruff(p, tint('#6b5442', 'fur'), .200, 1.548, .8, 6, 50)
    prop(p, 'hammer')


@person('leif', 1, '사냥꾼 레이프', 0)
def _(p):
    visage(p, 'fair', 'green', 'brown', .2, .98, smile=.4)
    mane(p, 'messy', 'brown', 44)
    whiskers(p, 'brown', 'goatee', .03)
    tunic(p, '#5a5f4a', None, .40, cuff='#4a3524')
    cloak(p, tint('#6a5a44', 'fur'), .90, tint('#3a3024'))
    ruff(p, tint('#7a6850', 'fur'), .205, 1.545, 1.0, 7, 80)
    hat(p, 'hood', '#4f543f', '#8a7a5a')
    trousers(p, tint('#5c4c3a'))
    boots(p, tint('#4a3323', 'leather'), .50, tint('#7a6850', 'fur'))
    satchel(p, '#5a3a22', -1)


def norse(p, c, fem, seed, hair_, colour, beard=None, fur='#b8ab98', skin_='fair', eye='blue', hatted=None, holding=None, what=None, age=.2, trim='#d8c9a8'):
    visage(p, skin_, eye, colour, age, 1.0 if fem else 1.03, smile=.6)
    mane(p, hair_, colour, seed, .30)
    if beard:
        whiskers(p, colour, *beard)
    tunic(p, c, tint(trim), .74 if fem else .42, 1.05, 0, trim)
    if hatted:
        hat(p, *hatted)
    ruff(p, tint(fur, 'fur'), .200, 1.545, 1.05, seed, 80)
    trousers(p, tint('#54483c'))
    boots(p, tint('#4f3625', 'leather'), .44, tint(fur, 'fur'))
    if holding:
        prop(p, holding, what)


person('frost_a', 1)(lambda p: norse(p, '#3f5a74', 0, 45, 'back', 'straw', ('full', .12), age=.3))
person('frost_b', 1, fem=1)(lambda p: norse(p, '#7a4a62', 1, 46, 'crown', 'copper', eye='green', holding='basket', what='bread'))
person('frost_c', 1, fat=.4)(lambda p: norse(p, '#6a5a3c', 0, 47, 'short', 'ash', ('long', .20), '#7d6b58', 'ruddy', 'brown', ('fur', '#5a4636', '#8a765e'), 'mug', age=.6))
person('frost_d', 1, fem=1)(lambda p: norse(p, '#4a7278', 1, 48, 'braid', 'white', None, '#dcd4c8', 'pale', 'grey', ('scarf', '#8c3b34'), 'lantern', age=.8))


# ================================================================ 2 Sylvaren: tall, pointed ears, leaf and silver
ELF = dict(tall=1.05, wide=.93)


@person('elarien', 2, '숲지기 엘라리엔', 1, **ELF)
def _(p):
    visage(p, 'elf', 'green', 'silver', .05, .95, .4, smile=.5, ears='elf')
    mane(p, 'long', 'silver', 51, .70)
    robe_(p, '#3f6b4a', 'gold', .115, '#c9b46a', sash='#7a9a5a', lining='#a8c07a', drop=.24)
    cloak(p, tint('#2c5038'), 1.48, tint('#6f8f52'), 'gold', 1.4, .6)
    mantle(p, tint('#7fa85c'), 'gold', .95)
    boots(p, tint('#4a4a30', 'leather'), .22)
    hat(p, 'circlet', '#7fe08a', 'gold')
    necklace(p, 'gold', tint('#7fe08a', 'skin', rough=.1), .10)
    prop(p, 'staff', '#8be58a')


@person('sirion', 2, '활 장인 시리온', 0, **ELF)
def _(p):
    visage(p, 'elf', 'amber', 'gold', .05, .95, .6, smile=.3, ears='elf')
    mane(p, 'long', 'gold', 52, .40)
    tunic(p, '#5a7340', tint('#c9b46a'), .46, cuff='#6b4a2e', g=.006)
    vest(p, '#6b4a2e', .014, .28, kind='leather')
    cloak(p, tint('#3a5230'), 1.10, tint('#7d8f58'))
    trousers(p, tint('#6e6248'))
    boots(p, tint('#5a3f28', 'leather'), .52, tint('#7d5a3a', 'leather'))
    satchel(p, '#6b4a2e', -1)


@person('neriel', 2, '약초사 네리엘', 1, **ELF)
def _(p):
    visage(p, 'elf', 'violet', 'copper', 0, .96, .4, smile=.9, ears='elf')
    mane(p, 'twins', 'copper', 53, .40)
    shirt(p, '#efe8d2', 0, 1.1, .020)
    vest(p, '#6f8f52')
    skirt(p, tint('#8a6f9c'), .90, 1.8, .45, None, tint('#6f8f52'))
    apron(p, tint('#e2d8b8'), False, .50, .26)
    boots(p, tint('#5a4430', 'leather'), .22)
    hat(p, 'flowers', '#d9618a', '#8f7bd0')
    bottle(p, '#7ec45a', -122)
    bottle(p, '#c878c0', -58)
    prop(p, 'basket', 'herb')


@person('fin', 2, '버섯 상인 핀', 0, .15, leg=.90, torso=.94)
def _(p):
    visage(p, 'warm', 'green', 'red', .1, 1.04, .8, smile=1.0, ears='elf')
    mane(p, 'curly', 'red', 54, volume=.95)
    shirt(p, '#e6dabc', 0, 1.05, .012, bare=True)
    vest(p, '#8a4a34')
    belt_(p, tint('#4a3020', 'leather'))
    trousers(p, tint('#5f6b3c'), .014)
    boots(p, tint('#6b4a2e', 'leather'), .30, tint('#8a6540', 'leather'), toe=.035)
    s = p.s                                                 # a hat like a toadstool
    s.sweep('head', tint('#b23c2e'), [(0, .014, 1.900), (0, .014, 1.915), (0, .014, 1.965), (0, .014, 2.010), (0, .014, 2.030)], [(.150, .165), (.172, .188), (.140, .152), (.072, .078), (.010, .010)], 22, up=(1, 0, 0), smooth='soft')
    for k in range(9):
        a, t = k * 2.4, .35 + .5 * (k * .37 % 1)
        s.ball('head', tint('#f2e6cf'), (math.cos(a) * .172 * t * 1.0, .014 + math.sin(a) * .186 * t, 2.030 - .100 * t * t - .008), .019, 8, 5, (1, 1, .5))
    p.dot('gold', 0, 1.18, .009)
    satchel(p, '#7a5233', 1, size=1.1)
    prop(p, 'basket', 'mushroom')


def elf(p, c, c2, seed, hair_, colour, eye, long=.40, skin_='elf', holding=None, what=None, robe=False, hatted=None):
    visage(p, skin_, eye, colour, .05, .95, .5, smile=.6, ears='elf')
    mane(p, hair_, colour, seed, long)
    if robe:
        robe_(p, c, tint(c2), .095, c2, sash=c2)
        boots(p, tint('#5a4430', 'leather'), .18)
    else:
        tunic(p, c, tint(c2), .44, cuff='#6b4a2e', g=.006)
        cloak(p, tint(c2), .90)
        trousers(p, tint('#6b6248'))
        boots(p, tint('#5a3f28', 'leather'), .50, tint('#7d5a3a', 'leather'))
    if hatted:
        hat(p, *hatted)
    if holding:
        prop(p, holding, what)


person('sylva_a', 2, **ELF)(lambda p: elf(p, '#6a7f4a', '#3f5a3a', 55, 'back', 'brown', 'green'))
person('sylva_b', 2, fem=1, **ELF)(lambda p: elf(p, '#a9b87a', '#5f8a6a', 56, 'waves', 'gold', 'blue', .40, robe=True, hatted=('flowers', '#f0a8b8', '#f4e08a')))
person('sylva_c', 2, **ELF)(lambda p: elf(p, '#4f6f78', '#c0a860', 57, 'long', 'dark', 'violet', .50, 'brown', 'flute', robe=True))
person('sylva_d', 2, fem=1, **ELF)(lambda p: elf(p, '#8a5a48', '#5a7340', 58, 'braid', 'red', 'green', .40, holding='basket', what='fruit'))


# ================================================================ 3 Zahara: silk, turbans and gold under the sun
@person('rashid', 3, '술탄의 집사 라시드', 0)
def _(p):
    visage(p, 'brown', 'amber', 'black', .35, .98, .9, smile=.4)
    mane(p, 'short', 'black', 61)
    whiskers(p, 'black', 'goatee', .08)
    robe_(p, '#efe6d2', 'gold', .100, '#1f6f78', sash='#1f6f78', lining='#c9a24a')
    coat(p, '#1f6f78', 'gold', .92, .024, .42, 'gold' and '#c9a24a', 1.0, None, .050, (-50, 230))
    boots(p, tint('#c9a24a', 'leather'), .16, toe=.045)
    hat(p, 'turban', '#f3ecdc', '#2fb8a8')
    necklace(p, 'gold', tint('#2fb8a8', 'skin', rough=.1), .13)
    prop(p, 'scroll')


@person('yasmin', 3, '향신료 상인 야스민', 1)
def _(p):
    visage(p, 'brown', 'green', 'black', 0, .97, smile=.8, lip='#a8463e')
    mane(p, 'waves', 'black', 62, .36)
    shirt(p, '#c8502e', 0, 1.15, .024, cuff='gold')
    vest(p, '#7a1f3a', trim='gold')
    skirt(p, tint('#d88a2c'), .92, 1.9, .42, None, 'gold')
    belt_(p, tint('#7a1f3a'), None, 1.05, .070, .012, True)
    hat(p, 'veil', '#e2a63c', 'gold')
    boots(p, tint('#a86a34', 'leather'), .14, toe=.030)
    necklace(p, 'gold', None, .09, beads=.0085)
    prop(p, 'bottle', '#c8402e')


@person('karim', 3, '보석상 카림', 0, .55)
def _(p):
    visage(p, 'tan', 'dark', 'black', .35, 1.08, 1.0, smile=.9)
    mane(p, 'short', 'black', 63)
    whiskers(p, 'black', 'full', .07)
    robe_(p, '#5a2a6e', 'gold', .105, '#e2b84a', sash='#e2b84a', lining='#c85a8a')
    boots(p, tint('#8c3f5a', 'leather'), .16, toe=.050)
    hat(p, 'turban', '#e8c65a', '#d8304a')
    necklace(p, 'gold', tint('#d8304a', 'skin', rough=.1), .11, .006)
    necklace(p, 'gold', None, .17, beads=.0095)
    prop(p, 'gem', '#3f7fe0')


@person('nadia', 3, '지도 장인 나디아', 1)
def _(p):
    visage(p, 'deep', 'amber', 'black', .05, .98, smile=.7)
    mane(p, 'curly', 'black', 64)
    shirt(p, '#e8d8b4', 0, 1.0, .010, bare=True)
    vest(p, '#2f7f82', trim='gold')
    skirt(p, tint('#e8d8b4'), .30, 1.3, .35)
    belt_(p, tint('#8c3b2c'), None, 1.05, .070, .014, True)
    trousers(p, tint('#c9b184'), .030)
    boots(p, tint('#7a4a28', 'leather'), .42, tint('#a86f3f', 'leather'))
    p.band(tint('#c8703a'), [(-.090, 1.550), (0, 1.480), (.090, 1.550)], .070, .012)
    satchel(p, '#8a5a34', -1)
    prop(p, 'map')


def desert(p, c, c2, seed, colour, fem=0, eye='dark', skin_='brown', head_='turban', cloth_='#e9dcc0', gem='#c8402e', beard=None, holding=None, what=None, age=.2):
    visage(p, skin_, eye, colour, age, .98 if fem else 1.0, .7, smile=.6)
    mane(p, 'waves' if fem else 'short', colour, seed, .22)
    if beard:
        whiskers(p, colour, *beard)
    robe_(p, c, tint(c2), .095, c2, sash=c2)
    hat(p, head_, cloth_, gem)
    boots(p, tint('#8a5a34', 'leather'), .14, toe=.025)
    if holding:
        prop(p, holding, what)


person('zahra_a', 3)(lambda p: desert(p, '#d9c49a', '#a8502e', 65, 'black', beard=('full', .05)))
person('zahra_b', 3, fem=1)(lambda p: desert(p, '#3f8f90', '#e2b84a', 66, 'black', 1, 'green', 'tan', 'veil', '#efe6d2', 'gold', holding='basket', what='fruit'))
person('zahra_c', 3, fat=.35)(lambda p: desert(p, '#8c4a2e', '#e2c98a', 67, 'grey', 0, 'dark', 'deep', 'turban', '#b8402f', '#2fb8a8', ('long', .12), 'staff', '#2fb8a8', .7))
person('zahra_d', 3, fem=1)(lambda p: desert(p, '#b8456a', '#f0dcae', 68, 'dark', 1, 'amber', 'brown', 'veil', '#6a3a7e', 'gold', holding='bottle', what='#5aa0d8'))


# ================================================================ 4 Aeria: thin air, purple dusk and airship brass
@person('celes', 4, '하늘지기 셀레스', 1)
def _(p):
    visage(p, 'pale', 'violet', 'silver', 0, .96, .4, smile=.6)
    mane(p, 'waves', '#b9a8e0', 71, .62)
    robe_(p, '#e9e4f4', 'gold', .115, '#7a5fb0', sash='#4fb0b8', lining='#8fd0d8', drop=.22)
    cloak(p, tint('#6a55a8'), 1.46, tint('#8fd0d8'), 'gold', 1.4, .65)
    mantle(p, tint('#d9cff0'), 'gold', .85)
    boots(p, tint('#8a7fb0', 'leather'), .18)
    hat(p, 'circlet', '#8fe8f0', 'gold')
    for d in (-1, 1):                                       # small feathers over the ears
        for k in range(3):
            p.s.horn('head', tint('#f4f0fa'), [(d * .088, .030, 1.860 + k * .012), (d * (.120 + .01 * k), .070, 1.890 + k * .022), (d * (.125 + .014 * k), .130, 1.900 + k * .034)], .013, .002, 6, 7, flat=.35)
    prop(p, 'staff', '#a8f0ff')


@person('baron', 4, '비행선 선장 바론', 0, .20, shoulder=1.08, chest=1.08)
def _(p):
    visage(p, 'ruddy', 'teal', 'copper', .4, 1.04, 1.0, smile=.8)
    mane(p, 'short', 'copper', 72)
    whiskers(p, 'copper', 'walrus')
    shirt(p, '#e9dfc8')
    coat(p, '#4a3a6e', 'gold', .72, lapel='#c9a878', cuff='#c9a878', lining='#2f7f82')
    ruff(p, tint('#d8c8a8', 'fur'), .190, 1.550, .85, 8, 60)
    belt_(p, tint('#4a2f1d', 'leather'), 'gold', 1.06, .060, .022)
    trousers(p, tint('#8a7a5c'))
    boots(p, tint('#3f2a1c', 'leather'), .54, tint('#6d4a30', 'leather'))
    hat(p, 'peaked', '#4a3a6e', 'gold')
    q = p.s
    for d in (-1, 1):
        q.ring('head', tint('#b98a35', 'metal'), (d * .034, -.112, 1.962), (d * .20, -1, .55), .021, .006, 14, 6)
        q.ball('head', tint('#6fb7c9', 'skin', rough=.12), (d * .034, -.110, 1.962), .018, 10, 6, (1, .45, 1))
    p.glove = tint('#6d4a30', 'leather')
    prop(p, 'spyglass')


@person('luna', 4, '마법 상인 루나', 1)
def _(p):
    visage(p, 'fair', 'teal', 'plum', 0, .97, smile=.7)
    mane(p, 'bob', 'teal', 73)
    robe_(p, '#33306a', tint('#8fd0d8'), .110, '#c8b8f0', sash='#8f6fc0', lining='#4fb0b8', drop=.18)
    shawl(p, tint('#5a4a9c'), tint('#8fd0d8'), 1.38)
    boots(p, tint('#2b2440', 'leather'), .20)
    hat(p, 'wizard', '#33306a', '#8fd0d8')
    star4(p.s, 'head', 'gold', (0, -.112, 1.925), .022, .010)
    for a, c in ((-125, '#c878f0'), (-58, '#58d0e0')):
        bottle(p, c, a)
    prop(p, 'book', '#5a3a8a')


@person('mir', 4, '구름 찻집 주인 미르', 0, .10)
def _(p):
    visage(p, 'warm', 'amber', 'white', .15, 1.0, .5, smile=1.0)
    mane(p, 'curly', '#efeaf2', 74, volume=1.12)
    shirt(p, '#dfe9ee', 0, 1.05, .014, bare=True)
    vest(p, '#7a93c0')
    buttons(p, 'silver', 0, 1.24, 1.05, 4)
    apron(p, tint('#f4f1ea'), False, .60, .30, trim=tint('#7a93c0'))
    trousers(p, tint('#58587a'))
    boots(p, tint('#4a3a3a', 'leather'), .20)
    p.band(tint('#b89ad8'), [(-.085, 1.550), (0, 1.490), (.085, 1.550)], .050, .012)
    prop(p, 'tray', '#7f9fc8')


def sky(p, c, c2, seed, hair_, colour, fem=0, eye='blue', skin_='fair', hatted=None, holding=None, what=None, robe=False, age=.1, beard=None):
    visage(p, skin_, eye, colour, age, .97 if fem else 1.0, .5, smile=.7)
    mane(p, hair_, colour, seed, .34)
    if beard:
        whiskers(p, colour, *beard)
    if robe:
        robe_(p, c, tint(c2), .100, c2, sash=c2, drop=.16)
        shawl(p, tint(c2), None, 1.40)
        boots(p, tint('#4a4060', 'leather'), .18)
    else:
        shirt(p, '#ece6da')
        coat(p, c, None, .46, lapel=c2, cuff=c2)
        p.band(tint(c2), [(-.085, 1.560), (0, 1.500), (.085, 1.560)], .060, .022)
        trousers(p, tint('#7a7088'))
        boots(p, tint('#4a3428', 'leather'), .48, tint('#6d4f3a', 'leather'))
    if hatted:
        hat(p, *hatted)
    if holding:
        prop(p, holding, what)


person('aeria_a', 4)(lambda p: sky(p, '#5a6fa8', '#c9a878', 75, 'messy', 'ash', hatted=('goggles', '#000000', '#b98a35')))
person('aeria_b', 4, fem=1)(lambda p: sky(p, '#a890d8', '#5fb8bc', 76, 'tail', '#c8b0e8', 1, 'violet', 'pale', robe=True, holding='lantern'))
person('aeria_c', 4)(lambda p: sky(p, '#6a4f7e', '#8fc0c8', 77, 'back', 'grey', 0, 'grey', 'tan', robe=True, holding='book', what='#2f5f78', age=.7, beard=('long', .14)))
person('aeria_d', 4, fem=1)(lambda p: sky(p, '#3f7f88', '#e0b8c8', 78, 'bob', 'brown', 1, 'teal', 'brown', hatted=('beret', '#6a4f9c', 'gold')))


# ================================================================ 5 Karakdum: short, broad and proud of their beards
DWARF = dict(leg=.74, wide=1.24, tall=.95)


def dwarf(name, title='', fem=0, fat=.15, **kw):
    b = {**DWARF, **kw}
    if fem:
        b.update(wide=1.15)
    return person(name, 5, title, fem, fat, **b)


@dwarf('durin', '대장로 두린')
def _(p):
    visage(p, 'ruddy', 'blue', 'white', 1.0, 1.08, 1.4, 1.06, smile=.3, brows=1.6)
    mane(p, 'back', 'white', 81)
    whiskers(p, 'white', 'fork', .42)
    for d in (-1, 1):
        p.s.ring('head', 'gold', (d * .032, -.094, 1.580), (0, 0, 1), .014, .006, 14, 6)
    robe_(p, '#6e2430', 'gold', .095, '#c9a24a', sash='#c9a24a', lining='#3a1a20', neck='#3a2a26')
    mantle(p, tint('#a8812f', 'metal'), 'gold', 1.05)
    cloak(p, tint('#4a1a24'), 1.30, tint('#8a6a34'), 'gold')
    boots(p, tint('#3a2418', 'leather'), .34)
    p.s.ring('head', 'gold', (0, .016, 1.895), (0, 0, 1), .094, .011, 26, 6)
    for k in range(7):
        a = math.radians(270 + (k - 3) * 30)
        c = V((math.cos(a) * .096, .016 + math.sin(a) * .114, 1.905))
        p.s.box('head', 'gold', c + V((0, 0, .018)), (.022, .022, .044), (0, 0, math.degrees(a) + 90), .004)
        p.s.gem('head', tint('#e05030', 'skin', rough=.1), c + V((math.cos(a) * .012, math.sin(a) * .012, .010)), .008, .011, 6)
    prop(p, 'staff', '#ff8a3a')


@dwarf('grimbald', '명장 그림발드', shoulder=1.26, limb=1.58)
def _(p):
    visage(p, 'ruddy', 'amber', 'black', .5, 1.08, 1.5, 1.08, smile=.2, brows=1.6)
    mane(p, 'topknot', 'black', 82)
    whiskers(p, 'black', 'long', .34)
    p.s.ring('head', 'silver', (0, -.092, 1.610), (0, 0, 1), .015, .007, 14, 6)
    shirt(p, '#5a4a40', 0, 1.08, 0, bare=True)
    apron(p, tint('#3a2519', 'leather'), True, .50, .36, strap=tint('#20140d', 'leather'))
    trousers(p, tint('#3a3638'), .010)
    boots(p, tint('#2f2018', 'leather'), .40, tint('#6a6e78', 'metal'))
    hat(p, 'goggles', '#000000', '#8a6a34')
    prop(p, 'hammer')


@dwarf('helga', '갑옷 장인 헬가', 1)
def _(p):
    visage(p, 'ruddy', 'green', 'copper', .15, 1.06, .9, smile=.8)
    mane(p, 'twins', 'copper', 83, .30)
    shirt(p, '#7a5a44', 0, 1.08)
    vest(p, '#8d8f98', .018, .14, kind='metal')
    skirt(p, tint('#4a3024', 'leather'), .46, 1.2, .3)
    belt_(p, tint('#2c1b13', 'leather'), 'gold', 1.03, .060)
    mantle(p, tint('#8d8f98', 'metal'), 'gold', 1.0)
    trousers(p, tint('#4a4448'))
    boots(p, tint('#33231a', 'leather'), .40, tint('#8d8f98', 'metal'))
    hat(p, 'horned', '#7a7d86', 'gold')
    prop(p, 'hammer')


@dwarf('bolin', '광부 볼린', fat=.35)
def _(p):
    visage(p, 'ruddy', 'brown', 'red', .3, 1.08, 1.4, smile=1.0, brows=1.3)
    mane(p, 'short', 'red', 84)
    whiskers(p, 'red', 'long', .24)
    shirt(p, '#a8763c', 0, 1.06, 0, bare=True)
    for d in (-1, 1):                                       # braces
        p.band(tint('#4a3020', 'leather'), [(d * .070, 1.545), (d * .075, 1.30), (d * .080, 1.03)], .030, .010)
        p.band(tint('#4a3020', 'leather'), [(d * .070, 1.545), (d * .050, 1.30), (d * .070, 1.03)], .030, .010, back=True)
    belt_(p, tint('#33211a', 'leather'), 'gold', 1.02, .060)
    trousers(p, tint('#4f5a68'), .012)
    boots(p, tint('#4a3222', 'leather'), .38)
    hat(p, 'helm', '#b08a3a', '#6a5a40')
    if 'lamp_glow' not in MATS:
        paint('lamp_glow', '#ffb648', '#ffcf70', '#ffe7a8', 'skin', 8, 0, True, rough=0)
    p.s.sweep('head', tint('#6a5a40', 'metal'), [(0, -.105, 1.925), (0, -.135, 1.930)], [(.024, .024), (.028, .028)], 12, smooth=True)
    p.s.ball('head', 'lamp_glow', (0, -.134, 1.930), .022, 10, 6, (1, .5, 1))
    pouch(p, a=-125, size=1.1)
    prop(p, 'pick')


def delver(p, c, seed, colour, beard, fem=0, hatted=None, holding=None, what=None, eye='brown', age=.3, hair_='back', v='#5a4030'):
    visage(p, 'ruddy', eye, colour, age, 1.07, .9 if fem else 1.4, smile=.7, brows=1.0 if fem else 1.4)
    mane(p, hair_, colour, seed, .28)
    if beard:
        whiskers(p, colour, *beard)
    tunic(p, c, tint('#c9a24a'), .50 if not fem else .74, 1.05, 0, '#4a3020', g=.006, belt='#33211a')
    vest(p, v, .016, .22, kind='leather')
    trousers(p, tint('#4a4448'), .008)
    boots(p, tint('#3f2a1e', 'leather'), .38, tint('#6b4a34', 'leather'))
    if hatted:
        hat(p, *hatted)
    if holding:
        prop(p, holding, what)


dwarf('karak_a')(lambda p: delver(p, '#4f6a7a', 85, 'brown', ('long', .30), hatted=('helm', '#7a7d86', 'gold')))
dwarf('karak_b', fem=1)(lambda p: delver(p, '#8c4a5a', 86, 'gold', None, 1, None, 'mug', None, 'blue', .1, 'braid', '#6b4a34'))
dwarf('karak_c', fat=.5)(lambda p: delver(p, '#7a6a3a', 87, 'black', ('fork', .34), holding='mug', hair_='bald', age=.5))
dwarf('karak_d', fem=1)(lambda p: delver(p, '#4a7a5a', 88, 'red', None, 1, ('scarf', '#c9a24a'), 'basket', 'bread', 'green', .2, 'back'))


# ================================================================ 6 Hanabira: silk, paper and falling blossom
@person('haruka', 6, '촌장 하루카', 1)
def _(p):
    visage(p, 'fair', 'dark', 'black', .30, .97, .35, smile=.7, lip='#b8404a')
    mane(p, 'bun', 'black', 91)
    kimono(p, '#5a3a6e', '#f3e6ea', '#c9a24a', '#c86a92', '#b8304a', .115, .28)
    for x, z, k in ((-.090, 1.36, 0), (.100, 1.30, 1), (-.055, 1.27, 2)):
        for j in range(5):
            e = TAU * j / 5
            p.dot(tint('#f0a8c0'), x + math.cos(e) * .012, z + math.sin(e) * .012, .009)
    geta(p)
    hat(p, 'pins', '#f08aa8', 'gold')
    p.s.box('held.R', tint('#d9b24f'), p.s.j('held.R') + V((0, -.03, -.05)), (.020, .030, .190), bevel=.006)
    p.hold = 'carry'


@person('sakura', 6, '여관 주인 사쿠라', 1)
def _(p):
    visage(p, 'rose', 'brown', 'dark', 0, .98, .35, smile=1.0)
    mane(p, 'crown', 'dark', 92)
    kimono(p, '#e08aa4', '#fbf2ea', '#5a8a6a', '#fbe0e6', '#f3e6c0', .105, .18)
    apron(p, tint('#fbf6ec'), False, .62, .27)
    geta(p)
    hat(p, 'pins', '#fbd0dc', '#b8304a')
    prop(p, 'tray', '#3f5f58')


@person('murase', 6, '검 장인 무라세', 0, limb=1.12, shoulder=1.05)
def _(p):
    visage(p, 'warm', 'dark', 'grey', .75, 1.0, .6, smile=.1, brows=1.2)
    mane(p, 'topknot', 'grey', 93)
    whiskers(p, 'grey', 'goatee', .12)
    trunk(p, tint('#e6dcc8'), 0, True, 700)
    m = tint('#3a4250')
    trunk(p, m, .010, True, 1200, v=.16, wide=.05)
    sleeves_(p, m, p.skin, 1.25, .010, bare=True)
    lapels(p, tint('#20242c'), wide=.046, cross=True, stand_=False)
    skirt(p, tint('#2a2f3a'), .92, 1.9, .42, None, None, 1.05, cols=48, rows=16)
    belt_(p, tint('#7a5a3a'), None, 1.07, .060, .014, True)
    p.s.sheet('head', tint('#e9e2d0'), lambda u, v: V((math.cos(TAU * u) * (.0885 + .004), .016 + math.sin(TAU * u) * (.107 + .002), 1.905 - .030 * v)), 24, 2, .006, smooth='soft')
    geta(p, '#d8d0c0')
    prop(p, 'hammer')


@person('ren', 6, '차 상인 렌', 0)
def _(p):
    visage(p, 'fair', 'green', 'dark', .05, .97, .4, smile=.8)
    mane(p, 'tail', 'dark', 94, .26)
    kimono(p, '#5f8a62', '#f0ead8', '#e0c88a', '#3f6046', '#8a5a34', .100, .12)
    coat(p, '#33503c', None, .60, .026, .42, '#e0c88a', 1.0, None, .044, (-48, 228))
    geta(p)
    hat(p, 'kasa', '#d8bd7a', '#a8804a')
    prop(p, 'tray', '#6b4a34')


def petal(p, c, obi, seed, hair_, colour, fem=0, collar='#f3ecdc', hem=None, eye='dark', skin_='fair', hatted=None, holding=None, what=None, age=.05, beard=None, long=.3):
    visage(p, skin_, eye, colour, age, .97, .4, smile=.7)
    mane(p, hair_, colour, seed, long)
    if beard:
        whiskers(p, colour, *beard)
    kimono(p, c, collar, obi, hem, None, .105, .20 if fem else .10)
    geta(p)
    if hatted:
        hat(p, *hatted)
    if holding:
        prop(p, holding, what)


person('hanabi_a', 6)(lambda p: petal(p, '#4a5f86', '#e2d6bc', 95, 'topknot', 'black', hem='#2f3f60'))
person('hanabi_b', 6, fem=1)(lambda p: petal(p, '#f0c0a0', '#a8405a', 96, 'bun', 'black', 1, hem='#e0708a', hatted=('pins', '#e0708a', 'gold'), holding='lantern'))
person('hanabi_c', 6, hunch=.03)(lambda p: petal(p, '#7a6a5a', '#3f5a4a', 97, 'bald', 'white', skin_='warm', age=.95, beard=('long', .24), holding='broom'))
person('hanabi_d', 6, fem=1)(lambda p: petal(p, '#8fb0c8', '#e8b84a', 98, 'tail', 'dark', 1, hem='#5a7fa8', eye='brown', hatted=('kasa', '#dcc48a', '#b8304a'), holding='basket', what='flower', long=.45))


# ================================================================ children, and more of the harbour city
CHILD = dict(tall=.74, wide=1.04)


def child(p, tone, eye, hair_, style, seed, fem, wear):
    visage(p, tone, eye, hair_, 0, 1.04, .3, smile=1.0)
    mane(p, style, hair_, seed, .26)
    wear(p)
    boots(p, tint('#6b4a34', 'leather'), .20)


def boy(top, legs, scarf=None, vest_=None):
    def f(p):
        shirt(p, top, 0, 1.06, .008, bare=True)
        trousers(p, tint(legs), .012)
        if vest_:
            vest(p, vest_)
        if scarf:
            p.band(tint(scarf), [(-.095, 1.555), (0, 1.490), (.095, 1.555)], .066, .012)
    return f


def girl(top, dress, trim):
    def f(p):
        shirt(p, top, 0, 1.08, .016, bare=True)
        vest(p, dress)
        skirt(p, tint(dress), .66, 1.8, .55, None, tint(trim))
    return f


@person('luminar_e', 0, **CHILD)
def _(p):
    child(p, 'warm', 'brown', 'brown', 'messy', 101, 0, boy('#f2efe6', '#4a6a94', '#d8483c'))
    hat(p, 'flat', '#3f5f8c')
    prop(p, 'spyglass')


@person('luminar_f', 0, fem=1, **CHILD)
def _(p):
    child(p, 'rose', 'blue', 'gold', 'twins', 102, 1, girl('#fbf6ea', '#e8788c', '#fbf6ea'))
    prop(p, 'basket', 'flower')


@person('luminar_g', 0, shoulder=1.08)
def _(p):                                                   # a guard of the harbour off duty
    visage(p, 'fair', 'teal', 'dark', .1, 1.02, smile=.6)
    mane(p, 'short', 'dark', 103)
    tunic(p, '#2f4f86', 'gold', .36, 1.06, 0, '#8f98a6', g=.006)
    vest(p, '#b9c2cf', .014, .10, kind='metal')
    mantle(p, tint('#b9c2cf', 'metal'), 'gold', .95)
    trousers(p, tint('#4a5468'))
    boots(p, tint('#8f98a6', 'metal'), .42)
    cloak(p, tint('#2f4f86'), 1.10, tint('#e2b64c'))


@person('luminar_h', 0, fem=1)
def _(p):                                                   # plays for the people on the quay
    visage(p, 'brown', 'green', 'dark', 0, .98, smile=1.0)
    mane(p, 'curly', 'dark', 104, volume=1.05)
    shirt(p, '#f6e6c6', 0, 1.1, .020)
    vest(p, '#3f8f7c', trim='gold')
    skirt(p, tint('#e09a3e'), .88, 1.9, .52, None, tint('#3f8f7c'))
    boots(p, tint('#6b4325', 'leather'), .22)
    hat(p, 'flowers', '#e8788c', '#f0c04a')
    prop(p, 'flute')


@person('frost_e', 1, **CHILD)
def _(p):
    child(p, 'fair', 'blue', 'straw', 'bob', 105, 0, boy('#5a7a96', '#6a5644'))
    ruff(p, tint('#e6e0d6', 'fur'), .200, 1.545, 1.0, 5)
    hat(p, 'fur', '#8c3b34', '#e6e0d6')


@person('sylva_e', 2, fem=1, **CHILD)
def _(p):
    visage(p, 'elf', 'green', 'gold', 0, 1.02, .3, smile=1.0, ears='elf')
    mane(p, 'tail', 'gold', 106, .34)
    girl('#f0ecd2', '#7fa85c', '#f0e08a')(p)
    boots(p, tint('#6b4a34', 'leather'), .20)
    hat(p, 'flowers', '#f0a8b8', '#f4e08a')


@person('zahra_e', 3, **CHILD)
def _(p):
    child(p, 'brown', 'amber', 'black', 'curly', 107, 0, boy('#f0dcae', '#c9683c', '#2f8f90', '#2f8f90'))


@person('aeria_e', 4, fem=1, **CHILD)
def _(p):
    child(p, 'pale', 'violet', '#b9a8e0', 'twins', 108, 1, girl('#f4f0fa', '#7f9fd8', '#e2c46f'))
    hat(p, 'goggles', '#000000', '#b98a35')
    shawl(p, tint('#e2c46f'), None, 1.42)


@person('karak_e', 5, **{**DWARF, 'tall': .70, 'leg': .80})
def _(p):
    child(p, 'ruddy', 'brown', 'red', 'short', 109, 0, boy('#c98a3c', '#5a6474', None, '#6b4a34'))
    hat(p, 'helm', '#b08a3a', '#6a5a40')


@person('hanabi_e', 6, fem=1, **CHILD)
def _(p):
    visage(p, 'fair', 'dark', 'black', 0, 1.04, .3, smile=1.0)
    mane(p, 'bob', 'black', 110)
    kimono(p, '#f07a8c', '#fff4ea', '#f0c04a', '#ffffff', '#5a9a7a', .100, .14)
    geta(p)
    hat(p, 'pins', '#ffd0dc', '#f0c04a')

# ================================================================ making them
def build(name):
    """The finished figure, ready to be meshed."""
    q = PEOPLE[name]
    p = Folk(name)
    p.fem, p.fat, p.build = q['fem'], q['fat'], q['build']
    q['make'](p)
    finish(p)
    return p


if __name__ == '__main__':
    argv = sys.argv[sys.argv.index('--') + 1:]
    OUT, WHAT = argv[0], argv[1].split(',')
    OPT = dict(a.split('=') if '=' in a else (a, '1') for a in argv[2:])
    names = [n for n, q in PEOPLE.items() if WHAT == ['all'] or n in WHAT or str(q['town']) in WHAT]
    import studio
    for n in names:
        try:
            studio.make(n, build, PEOPLE[n], OUT, OPT)
        except Exception:
            import traceback
            print('FAILED', n)
            traceback.print_exc()
