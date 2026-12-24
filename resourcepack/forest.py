"""Generate axis-aware log and foliage models for Java 1.21.1."""
import json
import math
from pathlib import Path
import sys
import zipfile


def log_geometry():
    elements = []
    # Each pair of thin prisms supplies four opposing facets of the trunk.
    half = 8 * math.sin(math.pi / 16)
    inset = 8 - 8 * math.cos(math.pi / 16)
    for sector, angle in enumerate((0, 22.5, 45, -22.5)):
        for axis, directions in enumerate((('north', 'south'), ('west', 'east'))):
            lo = [8-half, 0, inset] if not axis else [inset, 0, 8-half]
            hi = [16-lo[0], 16, 16-lo[2]]
            rotation = dict(origin=[8, 8, 8], axis='y', angle=angle)
            offset = 4*sector + 2*axis
            faces = {d: dict(texture='#side', uv=[offset, 0, offset+2, 16]) for d in directions}
            elements.append(dict(**{'from': lo}, to=hi, rotation=rotation, faces=faces))
    # Non-overlapping strips approximate a circle without transparency or z fighting.
    for z in range(16):
        edge = max(inset, 8 - math.sqrt(64 - (z-7.5)**2))
        elements.append({'from': [edge, 0, z], 'to': [16-edge, 16, z+1],
                         'faces': {d: dict(texture='#end', cullface=d) for d in ('up', 'down')}})
    return dict(parent='minecraft:block/block', textures=dict(particle='#side'), elements=elements)


def foliage(tint):
    face = {'texture': '#all', 'uv': [0, 0, 16, 16]}
    if tint:
        face['tintindex'] = 0
    elements = [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': {
        side: dict(face, cullface=side) for side in ('up', 'down', 'west', 'east', 'north', 'south')}}]
    for angle in (-45, 45):
        elements.append({'from': [-3, -1, 8], 'to': [19, 17, 8],
                         'rotation': dict(axis='y', angle=angle, origin=[8, 8, 8]),
                         'faces': dict(north=face, south=face)})
    return dict(parent='minecraft:block/block', textures=dict(particle='#all'), elements=elements)


def add(pack, directory):
    def write(path, data):
        pack.writestr('assets/minecraft/'+path+'.json', json.dumps(data, separators=(',', ':')))

    for png in directory.glob('*.png'):
        pack.write(png, 'assets/minecraft/textures/block/'+png.name)
    write('models/block/unholy_round', log_geometry())
    write('models/block/unholy_foliage', foliage(True))
    write('models/block/unholy_blossom', foliage(False))
    for tree in ('oak','spruce','birch','jungle','acacia','dark_oak','mangrove','cherry','crimson','warped'):
        fungus = tree in ('crimson','warped')
        for prefix in ('','stripped_'):
            log = prefix+tree+('_stem' if fungus else '_log')
            for name in (log, prefix+tree+('_hyphae' if fungus else '_wood')):
                side = 'minecraft:block/'+log
                write('models/block/'+name, dict(parent='minecraft:block/unholy_round',
                       textures=dict(side=side, end=side+'_top' if name==log else side)))
                ref = 'minecraft:block/'+name
                write('blockstates/'+name, {'variants': {
                    'axis=x': dict(model=ref, x=90, y=90), 'axis=y': dict(model=ref), 'axis=z': dict(model=ref, x=90)}})
    for leaf in directory.glob('*_leaves.png'):
        color = 'blossom' if 'azalea' in leaf.name or 'cherry' in leaf.name else 'foliage'
        write('models/block/'+leaf.stem, dict(parent='minecraft:block/unholy_'+color,
              textures=dict(all='minecraft:block/'+leaf.stem)))


if __name__ == '__main__':
    with zipfile.ZipFile(sys.argv[1], 'a', zipfile.ZIP_DEFLATED) as archive:
        add(archive, Path(sys.argv[2]))
