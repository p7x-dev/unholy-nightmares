"""Generate registry manifest, vanilla datapack resources and material sprites."""
from mineral_art import mineral
from inventory_art import art
import random
import struct
import zlib
from collections import defaultdict

# id, Russian genitive, palette, dimension, attempts, size, min/max Y, tool tier
ORES = [
    ('silver','серебра','c8eaff','overworld',7,7,-24,52,'iron'),
    ('titanium','титана','99a2cb','overworld',5,5,-56,8,'diamond'),
    ('cobalt','кобальта','377fff','overworld',6,5,-40,24,'iron'),
    ('adamantite','адамантита','ed4766','overworld',2,3,-61,-36,'diamond'),
    ('deep_crystal','глубинного кристалла','4ffcd0','overworld',3,4,-58,-22,'diamond'),
    ('infernium','инферния','ff8432','nether',5,6,12,108,'diamond'),
    ('hellstone','адского камня','b43446','nether',3,4,8,42,'diamond'),
    ('ember_crystal','огненного кристалла','ffda59','nether',4,4,44,114,'iron'),
    ('moonstone_crystal','лунного кристалла','bda6ff','overworld',2,3,60,180,'iron'),
    ('sunstone_crystal','солнечного кристалла','ffbf73','nether',3,4,72,116,'diamond'),
    ('enderium','эндерия','9843da','end',4,5,8,60,'diamond'),
    ('astral_crystal','астрального кристалла','5ee4ff','end',2,3,28,76,'diamond'),
    ('void','пустоты','9550fa','veil',7,6,16,144,'diamond'),
    ('abyssal','бездны','1981ad','veil',6,5,8,90,'diamond'),
    ('oblivion_crystal','кристалла забвения','ebe0fe','veil',3,4,36,156,'diamond'),
    ('nightmare','кошмара','cf214f','veil',2,3,8,76,'diamond'),
    ('tidal_crystal','приливного кристалла','38d9cb','overworld',4,4,-28,32,'iron'),
    ('dawnsteel','рассветной стали','ffa676','overworld',3,5,-45,10,'iron'),
]
ALLOYS = [
    ('titanium_alloy','титанового сплава','83d0ec','titanium','cobalt'),
    ('infernal_steel','адской стали','e95624','infernium','hellstone'),
    ('abyssal_steel','стали бездны','209fb6','abyssal','infernal_steel'),
    ('void_alloy','сплава пустоты','aa63de','void','enderium'),
    ('nightmare_alloy','сплава кошмара','f43270','nightmare','void_alloy'),
]
NS = 'lycanitesreborn:'


def sprite(path, form, color, realm):
    rng = random.Random(path.name)
    if form == 'ore':
        name = path.stem.removesuffix('_ore')
        index = [row[0] for row in ORES].index(name)
        return png(path,16,16,mineral(name,color,realm,index))
    if form != 'block':
        return art(path,form,color)
    def pixel(x,y):
        shade = rng.randrange(-12,13)
        shade += 35 if min(x,y)==0 else -52 if max(x,y)==15 else 16-(x+y)*2
        return bytes(max(0,min(255,c+shade)) for c in bytes.fromhex(color))+b'\xff'
    png(path,16,16,pixel)


def png(path,width,height,pixel):
    def chunk(key,data):
        return struct.pack('>I',len(data))+key+data+struct.pack('>I',zlib.crc32(key+data))
    rows = b''.join(b'\0'+b''.join(pixel(x,y) for x in range(width)) for y in range(height))
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',width,height,8,6,0,0,0))
                     +chunk(b'IDAT',zlib.compress(rows))+chunk(b'IEND',b''))


def generate(output, translations, write):
    data = output/'data/lycanitesreborn'
    assets = output/'assets/lycanitesreborn'
    tags = defaultdict(list)
    manifest = {}
    def tag(kind,key,item):
        namespace,path = key.split(':')
        tags[output/f'data/{namespace}/tags/{kind}/{path}.json'].append(NS+item)

    def register(item,form,en,ru,group):
        block = form in ('ore','block')
        kind = 'block' if block else 'item'
        manifest[item] = dict(block=block, realm=realm if form=='ore' else '',
                              light=6 if name.endswith('_crystal') and block else 0)
        for lang,text in [('ru_ru',ru),('en_us',en)]:
            translations[lang][f'{kind}.lycanitesreborn.{item}'] = text
        sprite(assets/f'textures/{kind}/{item}.png',form,color,realm)
        model = NS+kind+'/'+item
        tag('item','c:'+group,item)
        tag('item','c:'+group.split('/')[0],item)
        if block:
            tag('block','c:'+group,item)
            tag('block','c:'+group.split('/')[0],item)
            tag('block','minecraft:mineable/pickaxe',item)
            tag('block',f'minecraft:needs_{tier}_tool',item)
            write(assets/f'blockstates/{item}.json',{'variants':{'':dict(model=model)}})
            write(assets/f'models/block/{item}.json',dict(parent='minecraft:block/cube_all',textures=dict(all=model)))
            write(assets/f'models/item/{item}.json',dict(parent=model))
            loot(item)
        else:
            write(assets/f'models/item/{item}.json',dict(parent='minecraft:item/generated',textures=dict(layer0=model)))

    def loot(item,drop=None):
        entry = dict(type='minecraft:item',name=NS+item)
        if drop:
            entry['conditions'] = [dict(condition='minecraft:match_tool',predicate=dict(predicates={
                'minecraft:enchantments':[dict(enchantments='minecraft:silk_touch',levels=dict(min=1))]}))]
            fortune = dict(function='minecraft:apply_bonus',enchantment='minecraft:fortune',formula='minecraft:ore_drops')
            entry = dict(type='minecraft:alternatives',children=[entry,dict(type='minecraft:item',name=NS+drop,functions=[fortune])])
        write(data/f'loot_table/blocks/{item}.json',dict(type='minecraft:block',pools=[
            dict(rolls=1,entries=[entry],functions=[dict(function='minecraft:explosion_decay')])]))

    def craft(result,ingredients,count=1):
        write(data/f'recipe/{result}_from_{ingredients[0]}.json',dict(type='minecraft:crafting_shapeless',
              ingredients=[dict(item=NS+i) for i in ingredients],result=dict(id=NS+result,count=count)))

    def compact(unit,block):
        craft(block,[unit]*9)
        craft(unit,[block],9)

    def storage(unit,group,ru):
        register(unit+'_block','block','Block of '+unit.replace('_',' ').title(),'Блок '+ru,'storage_blocks/'+group)
        compact(unit,unit+'_block')

    def metal():
        register(name+'_ingot','ingot',title+' Ingot','Слиток '+ru,'ingots/'+name)
        register(name+'_nugget','nugget',title+' Nugget','Самородок '+ru,'nuggets/'+name)
        compact(name+'_nugget',name+'_ingot')
        register(name+'_block','block','Block of '+title,'Блок '+ru,'storage_blocks/'+name)
        compact(name+'_ingot',name+'_block')

    for name,ru,color,realm,count,size,low,high,tier in ORES:
        title = name.replace('_',' ').title()
        ore = name+'_ore'
        register(ore,'ore',title+' Ore','Руда '+ru,'ores/'+name)
        if name.endswith('_crystal'):
            drop = name
            register(name,'gem',title,dict(tidal_crystal='Приливный кристалл',oblivion_crystal='Кристалл забвения',moonstone_crystal='Лунный кристалл',sunstone_crystal='Солнечный кристалл',deep_crystal='Глубинный кристалл',ember_crystal='Огненный кристалл',
                     astral_crystal='Астральный кристалл')[name],'gems/'+name)
            storage(name,name,ru)
        else:
            metal()
            drop = 'raw_'+name
            register(drop,'raw','Raw '+title,'Самородная руда '+ru,'raw_materials/'+name)
            storage(drop,drop,'необработанной руды '+ru)
            for source in (drop,ore):
                for method,time in [('smelting',200),('blasting',100)]:
                    write(data/f'recipe/{source}_{method}.json',dict(type='minecraft:'+method,ingredient=dict(item=NS+source),
                          result=dict(id=NS+name+'_ingot'),experience=0.8,cookingtime=time))
        loot(ore,drop)
        targets = {'overworld':['stone_ore_replaceables','deepslate_ore_replaceables'],
                   'nether':['base_stone_nether'],'end':['end_stone'],'veil':['stone_ore_replaceables']}[realm]
        def predicate(target):
            if realm=='end': return dict(predicate_type='minecraft:block_match',block='minecraft:end_stone')
            return dict(predicate_type='minecraft:tag_match',tag='minecraft:'+target)
        write(data/f'worldgen/configured_feature/{ore}.json',dict(type='minecraft:ore',config=dict(size=size,
              discard_chance_on_air_exposure=0.0,targets=[dict(target=predicate(t),state=dict(Name=NS+ore)) for t in targets])))
        write(data/f'worldgen/placed_feature/{ore}.json',dict(feature=NS+ore,placement=[
              dict(type='minecraft:count',count=count),dict(type='minecraft:in_square'),
              dict(type='minecraft:height_range',height=dict(type='minecraft:uniform',min_inclusive=dict(absolute=low),
                   max_inclusive=dict(absolute=high))),dict(type='minecraft:biome')]))
        biomes = [NS+'violet_reach',NS+'ashen_drift'] if realm=='veil' else ['#minecraft:is_'+realm]
        write(data/f'tags/worldgen/biome/{ore}.json',dict(values=biomes))
    for name,ru,color,base,addition in ALLOYS:
        realm,tier = '', 'diamond'
        title = name.replace('_',' ').title()
        metal()
        craft(name+'_ingot',[base+'_ingot']*2+[addition+'_ingot'],2)
    for name,color,en,ru,gem in [
        ('tide_charm','30e4c8','Tide Charm','Талисман прилива','tidal_crystal'),
        ('dusk_charm','ffa04a','Dusk Charm','Талисман сумерек','moonstone_crystal')]:
        register(name,'gem',en,ru,'charms/'+name)
        craft(name,['dawnsteel_ingot']*2+[gem])
    for path,values in tags.items():
        write(path,dict(replace=False,values=values))
    write(output/'unholy-materials.json',manifest)
