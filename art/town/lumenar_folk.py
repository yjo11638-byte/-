"""Who lives in Luminar. Runs inside lumenar.py, once every stone is laid."""
from parts import person
def stand_(x, y, z, yaw, name, job, tags, color='aqua'): person(T, x, y, z, yaw, name, job, 'plains', color, still=True, tags=tags)
# the harbour square: the first faces anyone sees
stand_(326, 67, 443, 40, '항만장 엘리시아', 'cleric', ('afElder', 'af_cleric'), 'gold')
stand_(313, 67, 443, -40, '별지기 오르벨', 'librarian', ('afTrade', 'af_librarian'))
stand_(336, 67, 436, 90, '길잡이 토마', 'cartographer', ('afTrade', 'af_cartographer'))
stand_(304, 67, 436, -90, '보급관 한나', 'butcher', ('afTrade', 'af_butcher'))
stand_(326, 66, 473, 0, '선장 바르가스', 'fisherman', ('afTrade', 'af_fisherman'))
# the market: ten stalls, one keeper each
keepers = [('빵장수 메이', 'farmer'), ('향신료 상인 자밀', 'butcher'), ('활 장인 테오', 'fletcher'), ('가죽 장인 브리트', 'leatherworker'), ('연금술사 피오나', 'cleric'), ('무기상 로단', 'weaponsmith'), ('갑옷상 그레타', 'armorer'), ('생선 장수 니코', 'fisherman'), ('석공 하겐', 'mason'), ('직물 상인 릴리', 'shepherd')]
for i, (name, job) in enumerate(keepers):
    k, row = i % 5, i // 5; x, z, yaw = 208 + k * 10, (393 if row else 382), (180 if row else 0)
    for y in (73, 74): T.free(x, y, z) or T.set(x, y, z, 'air')
    stand_(x, 73, z, yaw, name, job, ('afTrade', 'af_' + job))
# the guild and the cathedral
stand_(409, 73, 396, 0, '길드장 카이사르', 'toolsmith', ('afElder', 'afGuild'), 'gold')
stand_(CX, 129, 262, 0, '대신관 루시엘', 'cleric', ('afElder', 'afPriest'), 'gold')
# people in the streets
spots = [(int(a), int(b)) for a, b in zip(*np.nonzero(road & (L > 0) & (L < 6)))]; rng.shuffle(spots); jobs = ['mason', 'shepherd', 'fisherman', 'leatherworker', 'librarian', 'none', 'none', 'none', 'cleric', 'cartographer']; count = 0; taken = []
for a, b in spots:
    if count >= 54: break
    y = int(H[a, b])
    if min([abs(a - p) + abs(b - q) for p, q in taken] or [99]) < 16 and not (abs(a - CX) < 60 and b > 400 and count % 3 == 0): continue
    if T.free(a, y + 1, b) and T.free(a, y + 2, b) and not T.free(a, y, b) and T.get(a, y, b) not in ('water', 'lava'):
        person(T, a, y + 1, b, rng.randint(-180, 180), None, rng.choice(jobs), rng.choice(['plains', 'plains', 'savanna', 'swamp'])); taken.append((a, b)); count += 1
for k in range(9):
    x, z = rng.choice([(rng.randint(120, 520), 462), (rng.randint(205, 255), 388), (320 + rng.randint(-4, 4), 520)])
    y = 67 if z > 400 else 73
    if T.free(x, y, z): T.mob(x + .5, y, z + .5, rng.randint(-180, 180), {'id': 'minecraft:cat', 'variant': 'minecraft:' + rng.choice(['tabby', 'black', 'red', 'siamese', 'calico', 'white', 'ragdoll', 'jellie']), 'PersistenceRequired': True, 'Tags': ['afTown']})
# suits of the city guard keep watch at the square and the stairs
def suit(x, y, z, yaw):
    if T.free(x, y, z) and not T.free(x, y - 1, z): T.mob(x + .5, y, z + .5, yaw, {'id': 'minecraft:armor_stand', 'Invulnerable': True, 'ShowArms': True, 'NoBasePlate': True, 'DisabledSlots': 4144959, 'Tags': ['afTown'], 'equipment': {'head': {'id': 'minecraft:iron_helmet', 'count': 1}, 'chest': {'id': 'minecraft:iron_chestplate', 'count': 1}, 'legs': {'id': 'minecraft:iron_leggings', 'count': 1}, 'feet': {'id': 'minecraft:iron_boots', 'count': 1}, 'mainhand': {'id': 'minecraft:iron_spear', 'count': 1}, 'offhand': {'id': 'minecraft:shield', 'count': 1}}})
for sd in (-1, 1):
    for z in (418, 404, 372, 340, 306): suit(CX + sd * 9, int(H[CX + sd * 9, z]) + 1, z, 90 if sd > 0 else -90)
    for x in (CX + sd * 6,): suit(x, 129, 258, 0)
print('%d people' % count)
