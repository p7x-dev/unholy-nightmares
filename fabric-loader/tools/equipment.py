"""Equipment visuals, enchantment tags and crafting recipes."""
from inventory_art import ARMOR, art

SETS = [
    ('titanium','титановый','titanium_alloy_ingot','deep_crystal','84cef2','longsword'),
    ('adamantite','адамантитовый','adamantite_ingot','moonstone_crystal','ee4269','sword'),
    ('infernal','адский','infernal_steel_ingot','sunstone_crystal','ff7929','greatsword'),
    ('astral','астральный','enderium_ingot','astral_crystal','748cff','glaive'),
    ('abyssal','глубинный','abyssal_steel_ingot','deep_crystal','1bc9ce','scythe'),
    ('void','пустотный','void_alloy_ingot','oblivion_crystal','b360ff','blade'),
    ('nightmare','кошмарный','nightmare_alloy_ingot','oblivion_crystal','df237f','greatsword'),
]
PATTERNS = {
    'helmet': ['MMM','M M'],
    'chestplate': ['M M','MCM','MMM'],
    'leggings': ['MMM','M M','M M'],
    'boots': ['M M','M M'],
    'pickaxe': ['MMM',' S ',' S '],
    'axe': ['MM','MS',' S'],
    'hoe': ['MM',' S',' S'],
    'shovel': ['M','S','S'],
    'longsword': [' M ',' M ','CSC'],
    'sword': ['M','C','S'],
    'greatsword': [' M ','MMM','CSC'],
    'glaive': ['  M',' CM','S  '],
    'scythe': ['MMM',' CS',' S '],
    'blade': ['  M',' CM','S C'],
}
NAMES = ['шлем','нагрудник','поножи','ботинки','кирка','топор','мотыга','лопата',
         'длинный меч','меч','двуручный меч','глефа','коса','клинок']


def armor_layer(color, layer):
    def pixel(x,y):
        if y<16:
            if layer==2 or x>=32: return bytes(4)
            if 8<=x<16 and 11<=y<16 and (9<=x<=14 or y==11): return bytes(4)
        elif layer==2:
            if x>=40: return bytes(4)
        elif x<16 and y<26: return bytes(4)
        trim = y in (10,15,20,30) or (20<=x<28 and y==24+min(x-20,27-x))
        if trim: return bytes.fromhex('ffce76ff')
        if (x+y)%8==0 or y in (25,31): return bytes.fromhex('302640ff')
        light = (.48,.64,.84,.72)[x%4] + (y%4)*.03
        return bytes(int(c*light) for c in bytes.fromhex(color))+b'\xff'
    return pixel


def generate_equipment(output,translations,write,png):
    assets = output/'assets/lycanitesreborn'
    tags = {}
    items = []
    for name,ru,metal,crystal,color,weapon in SETS:
        for layer in (1,2):
            png(assets/f'textures/models/armor/{name}_layer_{layer}.png',64,32,armor_layer(color,layer))
        for kind in list(PATTERNS)[:8]+[weapon]:
            item = name+'_'+kind
            items.append(item)
            pattern = PATTERNS[kind]
            keys = {'M':'lycanitesreborn:'+metal,'C':'lycanitesreborn:'+crystal,'S':'minecraft:stick'}
            write(output/f'data/lycanitesreborn/recipe/{item}.json',dict(type='minecraft:crafting_shaped',
                  pattern=pattern,key={k:dict(item=v) for k,v in keys.items() if k in ''.join(pattern)},
                  result=dict(id='lycanitesreborn:'+item)))
            tag = 'swords' if kind==weapon else kind if kind in ARMOR else kind+'s'
            if kind in ARMOR: tag = dict(helmet='head',chestplate='chest',leggings='leg',boots='foot')[kind]+'_armor'
            tags.setdefault(tag,[]).append('lycanitesreborn:'+item)
            parent = 'generated' if kind in ARMOR else 'handheld'
            write(assets/f'models/item/{item}.json',dict(parent='minecraft:item/'+parent,textures=dict(layer0='lycanitesreborn:item/'+item)))
            art(assets/f'textures/item/{item}.png',kind,color)
            label = 'item.lycanitesreborn.'+item
            translations['en_us'][label] = item.replace('_',' ').title()
            adjective = ru
            if kind in ('leggings','boots'): adjective = ru[:-2]+('ие' if ru.endswith('кий') else 'ые')
            if kind in ('pickaxe','hoe','shovel','glaive','scythe'): adjective = ru[:-2]+'ая'
            translations['ru_ru'][label] = adjective.capitalize()+' '+NAMES[list(PATTERNS).index(kind)]
    for tag,values in tags.items():
        write(output/f'data/minecraft/tags/item/{tag}.json',dict(replace=False,values=values))
    write(output/'unholy-equipment.json',items)
