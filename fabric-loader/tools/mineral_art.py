"""Small indexed mineral facets over tileable host-rock strata."""
import random

ROCK = {
    'overworld': ('34353e','444650','51525a','5d5e63','64666a'),
    'nether': ('3c191c','552425','723231','843c38','984942'),
    'veil': ('24232e','312f40','444354','58566b','676477'),
    'end': ('abaa7d','c1c18b','d6d79d','e3e5b3','ececbe'),
}
# Facets are ordered from reflected light to the occluded lower edge.
SHAPES = [
    (' 12','123','34 '), (' 1 ','123',' 4 '), ('12','34'),
    ('   1','  12',' 23 ','34  '), (' 11 ','1223',' 344'),
    ('  1 ',' 12 ',' 123',' 23 ',' 4  '), ('112',' 23','  4'),
    ('  1',' 12','123',' 34',' 4 '), (' 112','123 ','34  '),
]
LAYOUTS = [
    [(1,1,8),(8,2,2),(11,5,0),(4,6,3),(1,11,2),(8,11,4)],
    [(3,1,4),(10,4,0),(1,6,2),(5,8,6),(10,11,4)],
    [(1,2,0),(6,3,2),(10,1,3),(3,7,8),(9,8,1),(6,12,2),(12,12,2)],
    [(2,2,3),(9,4,8),(5,7,3),(1,11,0),(12,11,2)],
    [(2,2,7),(9,1,5),(6,7,7),(10,9,5),(2,12,2)],
]


def mineral(name, color, realm, index):
    rng = random.Random(name)
    palette = ROCK[realm]
    if name in ('silver','cobalt'):
        palette = ('545454','646464','747474','818181','909090')
    grid = {}
    seeds = [(rng.randrange(16),rng.randrange(16),rng.choice([1,2,2,3])) for _ in range(43)]
    for y in range(16):
        for x in range(16):
            def distance(seed):
                dx,dy = abs(x-seed[0]),abs(y-seed[1])
                return min(dx,16-dx)**2 + min(dy,16-dy)**2 * (3 if realm=='overworld' else 1)
            tone = min(seeds,key=distance)[2]
            if realm=='end' and (x+2*y)%8==0: tone -= 1
            if realm=='nether': tone += rng.choice([-1,0,1])
            grid[x,y] = bytes.fromhex(palette[max(0,min(4,tone))])
    ink = {}
    for x,y,shape in LAYOUTS[index%5]:
        for j,row in enumerate(SHAPES[shape]):
            for i,ch in enumerate(row):
                if ch!=' ':
                    a,b = x+i,y+j
                    for _ in range(index//5): a,b = 15-b,a
                    ink[a,b] = int(ch)
    rgb = bytes.fromhex(color)
    for (x,y),tone in ink.items():
        for dx,dy in [(0,1),(1,0),(-1,0),(0,-1)]:
            p = x+dx,y+dy
            if p not in ink and p in grid:
                grid[p] = bytes(int(c*.65) for c in grid[p])
        factor = [0,1,.95,.68,.38][tone]
        grid[x,y] = bytes(int(c*factor+(255-c)*(.6 if tone==1 else 0)) for c in rgb)
    return lambda x,y: grid[x,y]+b'\xff'
