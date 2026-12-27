"""Run with python3 src/test/verify_wild.py after gradle build."""
from pathlib import Path
import json
from math import isclose
from io import BytesIO
from zipfile import ZipFile

root = Path(__file__).resolve().parents[2]
jars = [f for f in (root / "build/libs").glob("*.jar") if not f.name.endswith("-sources.jar")]
jar = max(jars, key=lambda f: f.stat().st_mtime_ns)
assets = "assets/lycanitesreborn/"
data = "data/lycanitesreborn/"


def walk(group):
    yield group
    for child in group["children"]:
        if isinstance(child, dict):
            yield from walk(child)


with ZipFile(jar) as archive:
    def read(path):
        return json.loads(archive.read(path))

    with ZipFile(BytesIO(archive.read(assets + "shaders/lycanitary.zip"))) as shaderpack:
        shader_files = set(shaderpack.namelist())
        assert {"shaders/dimension.properties", "shaders/final.fsh", "shaders/end/final.fsh",
                "shaders/nether/final.fsh", "shaders/kraken/final.fsh"} <= shader_files

    items = {"summoning_staff", "elemental_staff", "soul_incubator", "acid", "ooze", "poison", "moglava"}
    items.update({
        "kraken_scale", "sculk_heart", "void_crown", "ember_core", "kraken_core",
        "kraken_cutlass", "abyssal_pike", "kraken_harpoon", "abyssal_pearl", "stormglass",
        "kraken_helmet", "kraken_chestplate", "kraken_leggings", "kraken_boots",
    })
    for mob, motion in zip(("spriggan", "grue", "silex"), ("hover", "lurk", "swim")):
        items.add(mob + "_spawn_egg")
        model = read(assets + f"models/wild/{mob}_wild.bbmodel")
        assert archive.read(assets + f"textures/entity/{mob}_wild.png").startswith(b"\x89PNG")
        source = root.parent / "blockbench" / f"{mob}_wild.bbmodel"
        assert model == json.loads(source.read_text())
        groups = list(walk(model["outliner"][0]))
        ids = {g["uuid"] for g in groups}
        meshes = {c for g in groups for c in g["children"] if isinstance(c, str)}
        assert meshes == {m["uuid"] for m in model["elements"]}
        for mesh in model["elements"]:
            for face in mesh["faces"].values():
                assert len(face["vertices"]) in (3, 4)
                assert set(face["vertices"]) <= mesh["vertices"].keys() & face["uv"].keys()
        clips = {a["name"].split(".")[-1] for a in model["animations"]}
        assert {"idle", "attack", "emerge", "hurt", motion} <= clips
        prefixes = {"spriggan": ("Rootlet", "Claw", "Antler", "Twig", "Frond"),
                    "grue": ("Finger", "Horn"), "silex": ("Fin", "Tail")}[mob]
        for clip in model["animations"]:
            for prefix in prefixes:
                moving = [g for g in groups if g["name"].startswith(prefix)]
                assert moving, prefix
                for group in moving:
                    frames = clip["animators"][group["uuid"]]["keyframes"]
                    assert len({str(frame["data_points"]) for frame in frames}) > 1, group["name"]
            assert clip["animators"].keys() <= ids
        assert read(data + f"loot_table/entities/{mob}.json")["pools"]
    diver = read(data + "advancement/dungeon/holy_diver.json")
    assert diver["parent"] == "lycanitesreborn:dungeon/flaying_whales"
    assert read(data+"advancement/dungeon/flaying_whales.json")["parent"] == "lycanitesreborn:dungeon/root"
    assert read(data+"advancement/dungeon/clossed_vexel.json")["display"]["icon"]["id"] == "lycanitesreborn:closed_vessel"
    assert read(assets+"models/item/closed_vessel.json")["textures"]["layer0"] == "lycanitesreborn:item/closed_vessel"
    assert archive.read(assets+"textures/item/closed_vessel.png").startswith(b"\x89PNG")
    for lang in ("ru_ru", "en_us"):
        strings=read(assets+f"lang/{lang}.json")
        for key in ("story.lycanitesreborn.best_player", "item.lycanitesreborn.closed_vessel", "story.lycanitesreborn.daisy"):
            assert strings[key], key
    for entry in ("observatory", "kraken", "sanctuary", "echo_vault", "foundry", "citadel"):
        commands = archive.read(data + f"function/dungeon/enter_{entry}.mcfunction").decode().splitlines()
        assert "advancement grant @s only lycanitesreborn:dungeon/holy_diver" not in commands
    for boss in ("kraken", "kraken_heart"):
        filename = f"{boss}_reborn.bbmodel"
        mesh = read(assets + "models/wild/" + filename)
        assert mesh == json.loads((root.parent / "blockbench" / filename).read_text())
        assert archive.read(assets + f"textures/entity/{boss}_reborn.png").startswith(b"\x89PNG")
        groups = list(walk(mesh["outliner"][0]))
        if boss == "kraken":
            assert sum(g["name"].startswith("Arm ") for g in groups) == 56
            assert any(g["name"] == "Vortex" for g in groups)
        assert {a["name"].split(".")[-1] for a in mesh["animations"]} >= {"idle","emerge","attack","hurt","swim"}
        for clip in mesh["animations"]:
            assert set(clip["animators"]) == {g["uuid"] for g in groups}
    interior = read(data + "dimension/kraken_interior.json")
    assert interior["type"] == "lycanitesreborn:kraken_interior"
    assert interior["generator"]["settings"]["structure_overrides"] == []
    salts = set()
    for realm in ("overworld", "nether", "end"):
        name = f"procedural_{realm}"
        structure_set = read(data + f"worldgen/structure_set/{name}.json")
        assert structure_set["structures"] == [{"structure": f"lycanitesreborn:{name}", "weight": 1}], name
        placement = structure_set["placement"]
        assert placement["type"] == "minecraft:random_spread", name
        assert (placement["spacing"], placement["separation"]) == (10, 4), name
        assert placement["salt"] not in salts, name
        salts.add(placement["salt"])
    assert read(data+"dimension_type/kraken_interior.json")["height"] >= 80
    for goal, parent in (("to_die_for","holy_diver"), ("one_step_closer","to_die_for"),
                         ("unholy_confessions","holy_diver")):
        advancement = read(data + f"advancement/dungeon/{goal}.json")
        assert advancement["parent"] == "lycanitesreborn:dungeon/" + parent
        assert "earned" in advancement["criteria"]
    hourkeeper = read(assets+"models/wild/hourkeeper.bbmodel")
    assert {a["name"] for a in hourkeeper["animations"]} == {"idle","rewind"}
    assert archive.read(assets+"textures/entity/hourkeeper.png").startswith(b"\x89PNG")
    assert read(data+"advancement/dungeon/to_end_the_rapture.json")["parent"] == "lycanitesreborn:dungeon/the_final_gates"
    catalog = read("lycanites-creatures.json")
    names = {row["name"] for row in catalog}
    bestiary = read(data + "bestiary/entries.json")["entries"]
    bestiary_by_id = {entry["id"]: entry for entry in bestiary}
    assert set(bestiary_by_id) == names | {"bellkeeper", "kraken", "kraken_heart"}
    assert all(entry["displayName"] and entry["displayNameRu"]
               and entry["description"] and entry["descriptionRu"] for entry in bestiary)
    variants = {"sporebell", "void_darkling", "void_aegis", "void_morock", "void_vapula",
                "lava_jengu", "nether_spriggan", "magma_silex"}
    assert variants <= names, variants - names
    assert len(names) == len(catalog) == 121 + len(variants)
    assert {name for name in names if name.endswith("_royal")} == {
        "apollyon_royal", "silex_royal", "grue_royal", "spriggan_royal"
    }
    for row in catalog:
        name, model = row["name"], row["model"]
        if name in {"amalgalich", "rahovart", "astaroth", "asmodeus", "apollyon", "apollyon_royal", "ostimien", "ignibus", "clink", "vorach", "umibas", "raidra", "concapede", "tpumpkyn", "behemophet", "belphegor", "ent", "treant", "bobeko", "brucha", "arix", "gnekk", "kobold", "conba", "troll", "ettin", "ghoul", "cryptkeeper", "wildkin", "shambler", "geken", "aglebemu", "herma", "khalk", "ningen", "stryder", "jabberwock", "kathoga", "cockatrice", "quetzodracl", "cherufe", "volcan"}:
            assert row["custom"] and model == name + "_reborn"
            project = read(assets + f"models/wild/{model}.bbmodel")
            clips = {a["name"]: a for a in project["animations"]}
            bones = {g["uuid"] for g in walk(project["outliner"][0])}
            if name in {"khalk", "cherufe", "volcan"}:
                flames = [g for g in walk(project["outliner"][0]) if g["name"].startswith("Flame")]
                assert len(flames) == (50 if name == "khalk" else 30)
                elements = {e["uuid"]: e for e in project["elements"]}
                groups = list(walk(project["outliner"][0]))
                wisps = [g for g in groups if g["name"].startswith("Wisp")]
                sparks = [g for g in groups if g["name"].startswith("Cinder fleck")]
                assert len(wisps) == len(flames) and len(sparks) == (len(flames) + 2) // 3
                for flame in flames + wisps + sparks:
                    assert flame["children"]
                    for child in flame["children"]:
                        faces = elements[child]["faces"]
                        assert faces and all(f["texture"] == 1 for f in faces.values())
                    for clip in clips.values():
                        frames = clip["animators"][flame["uuid"]]["keyframes"]
                        motion = ("position", "y") if flame in sparks else ("rotation", "z")
                        for channel, axis in (("scale", "y"), motion):
                            values = {f["data_points"][0][axis] for f in frames if f["channel"] == channel}
                            assert len(values) > 1, (clip["name"], flame["name"], channel)
            actions = ["idle", "walk", "attack", "hurt", "emerge"]
            if name in {"geken", "aglebemu"}:
                actions.append("jump")
            if name in {"ignibus", "raidra", "cockatrice", "quetzodracl"}:
                actions.append("fly")
            if name in {"ningen", "stryder"}:
                actions.extend(("swim", "drift"))
            for action in actions:
                clip = clips[f"{name}.{action}"]
                assert clip["length"] > 0 and clip["animators"].keys() == bones, clip["name"]
                if action in ("idle", "walk", "jump", "swim", "drift", "fly"):
                    assert clip["loop"] == "loop", clip["name"]
                    for track in clip["animators"].values():
                        frames = track["keyframes"]
                        assert frames, track["name"]
                        for channel in {f["channel"] for f in frames}:
                            keys = [f for f in frames if f["channel"] == channel]
                            context = (clip["name"], track["name"], channel)
                            assert keys[0]["time"] == 0 and isclose(keys[-1]["time"], clip["length"]), context
                            if channel == "rotation":
                                start, end = (keys[i]["data_points"][0] for i in (0, -1))
                                for axis in "xyz":
                                    assert (end[axis] - start[axis]) % 360 == 0, context
                            else:
                                assert keys[0]["data_points"] == keys[-1]["data_points"], context
        items.add(name + "_spawn_egg")
        if row["custom"]:
            mesh = read(assets + f"models/wild/{model}.bbmodel")
            assert mesh == json.loads((root.parent / "blockbench" / (model + ".bbmodel")).read_text())
        else:
            mesh = read(assets + f"creature_meshes/{model}.json")
        texture = model if row["custom"] else name
        assert archive.read(assets + f"textures/entity/{texture}.png").startswith(b"\x89PNG")
        attached = {c for g in walk(mesh["outliner"][0]) for c in g["children"] if isinstance(c, str)}
        assert attached and attached == {e["uuid"] for e in mesh["elements"]}, name
    metadata = read("fabric.mod.json")
    assert "fabric-gametest" not in metadata["entrypoints"]
    assert "data/minecraft/worldgen/world_preset/flat.json" not in archive.namelist()
    assert not any(name.endswith("/VeilGameTest.class") for name in archive.namelist())
    veil = read(data + "dimension/veil.json")
    assert veil["type"] == "lycanitesreborn:veil"
    assert read(data + "dimension_type/veil.json")["height"] == 256
    source = veil["generator"]["biome_source"]
    biomes = {entry["biome"] for entry in source["biomes"]}
    assert biomes == {"lycanitesreborn:violet_reach", "lycanitesreborn:ashen_drift"}
    for biome in biomes:
        name = biome.split(":")[1]
        mobs = read(data + f"worldgen/biome/{name}.json")["spawners"]["monster"]
        assert any(mob["type"] == "lycanitesreborn:void_aegis" for mob in mobs)
        assert any(mob["type"] == "lycanitesreborn:void_morock" for mob in mobs) == (name == "ashen_drift")
    assert metadata["name"] == "Unholy Nightmares: You Belong Here"
    for ore in ("shadow_ore", "ember_ore", "end_ore"):
        texture = assets + f"textures/block/{ore}.png"
        pixels = archive.read(texture)
        assert pixels == (root/"src/main/resources"/texture).read_bytes()
        assert pixels[16:24] == bytes.fromhex("0000001000000010") and pixels[25] == 2, ore
        assert read(assets+f"models/block/{ore}.json")["textures"]["all"] == "lycanitesreborn:block/"+ore
    assert read(assets+"models/item/lycanites_reborn_icon.json")["textures"]["layer0"] == "lycanitesreborn:item/unholy_nightmares"
    for lang in ("ru_ru","en_us"):
        group_name = read(assets+f"lang/{lang}.json")["itemGroup.lycanitesreborn.main"]
        assert isinstance(group_name, str) and group_name.strip()
    assert archive.read(metadata["icon"]).startswith(b"\x89PNG")
    materials = read("unholy-materials.json")
    veil_ores = {name for name, spec in materials.items() if spec["realm"] == "veil"}
    assert veil_ores == {"void_ore","abyssal_ore","oblivion_crystal_ore","nightmare_ore"}
    for ore in veil_ores:
        assert set(read(data + f"tags/worldgen/biome/{ore}.json")["values"]) == biomes
    items.update(materials)
    equipment = read("unholy-equipment.json")
    assert len(set(equipment)) == len(equipment) == 63
    sprites = set()
    for name in equipment + [name for name, spec in materials.items() if not spec["block"]]:
        icon = archive.read(assets + f"textures/item/{name}.png")
        assert icon[16:24] == bytes.fromhex("0000004000000040") and icon[25] == 6, name
        if name in equipment:
            assert icon not in sprites, name
            sprites.add(icon)
    for name in equipment:
        recipe = read(data + f"recipe/{name}.json")
        assert recipe["result"]["id"] == "lycanitesreborn:" + name
        assert set("".join(recipe["pattern"])) - {" "} == set(recipe["key"])
        for ingredient in recipe["key"].values():
            item = ingredient["item"]
            assert item=="minecraft:stick" or item.removeprefix("lycanitesreborn:") in materials, item
        assert archive.read(assets + f"textures/item/{name}.png").startswith(b"\x89PNG")
    items.update(equipment)
    for item, spec in materials.items():
        if spec["block"]:
            assert read(data + f"loot_table/blocks/{item}.json")["pools"]
        if spec["realm"]:
            assert read(data + f"worldgen/placed_feature/{item}.json")["feature"] == "lycanitesreborn:" + item
            assert read(data + f"worldgen/configured_feature/{item}.json")["config"]["size"] > 0
    items.update(d["name"] for d in read("lycanites-foods.json"))
    for item in items:
        item_model = read(assets + f"models/item/{item}.json")
        if item.endswith("_spawn_egg"):
            assert item_model["elements"]
            assert ("gold" in str(item_model["elements"])) == item.endswith("_royal_spawn_egg")
    for lang in ("en_us", "ru_ru"):
        texts = read(assets + f"lang/{lang}.json")
        for item in items:
            assert any(f"{kind}.lycanitesreborn.{item}" in texts for kind in ("item", "block")), item
    recipes = [p for p in archive.namelist() if p.startswith(data+"recipe/") and p.endswith(".json")]
    for path in recipes:
        recipe = read(path)
        namespace, result = recipe["result"]["id"].split(":", 1)
        assert namespace == "minecraft" or namespace == "lycanitesreborn" and result in items, path
        assert all(isinstance(v, (dict, list)) for v in recipe.get("key", {}).values()), path
    for fluid in ("acid", "moglava", "ooze", "poison"):
        values = read(data + f"tags/worldgen/placed_feature/{fluid}_pools.json")["values"]
        assert f"lycanitesreborn:{fluid}_lake" in values
        assert {"id": f"lycanitesreborn:{fluid}_spring", "required": False} in values
    print(f"Checked {len(catalog)+3} creatures, {len(items)} items and {len(recipes)} recipes in {jar.name}")
