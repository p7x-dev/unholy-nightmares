# Unholy Nightmares roadmap

This roadmap follows the requested phases. Entries move to complete only after implementation and verification.

## Current priorities

1. Review the Vairan dialogue and long-absence arc in game, including the sunset achievement and delayed servant arrival.
2. Make catalog creatures spawn naturally using their authored dimension and biome rules, with conservative per-species spawn weights.
3. Port taming, soul progression, pets, mounts and the bestiary as connected gameplay systems.
4. Replace generic catalog combat with species-specific attacks and abilities; add the missing creature drops and connect them to loot tables.
5. Finish original equipment and elemental staff progression, then balance recipes, encounters and dungeon rewards.
6. Test procedural dungeons, village outposts, ancient-city additions and the Veil story path in fresh worlds and on a dedicated server.
7. Resolve distribution rights before preparing a public release.

### Kraken encounter (implemented, in-game testing pending)

- Exactly one enormous Kraken per save. It may surface anywhere on water, regardless of biome. Persist its identity and defeat globally across dimensions, chunk unloads and restarts. Relocate the same creature when it resurfaces. Never spawn a second one.
- One shared interior dungeon in a dedicated dimension. Enter through the mouth, cross flooded passages and find the Heart chest. All players share one Heart and encounter state. Persist each player's safe return location across reconnects.
- The giant sea creature reacts to damage without a health pool. Entering either an underwater dungeon or the Kraken awards Holy Diver. Open the chest inside to turn it into the Heart boss. Only killing the Heart defeats the Kraken.
- Award To Die For... (a broken heart over the ocean), followed by One Step Closer (footprints).
- Award Unholy Confessions on death inside, retreat during combat or leaving an unfinished attempt. Resolve victory before exit checks.
- On a surprise first encounter, Wild Healer can teleport the player to a quiet, safe location once. Persist the rescue per player. Treat rescue separately from abandoning a fight.

### Concepts for later testing

- Place root-covered shrines in forests, flooded observatories on coasts and broken foundries in volcanic areas. Each structure could hold a clue to restoring a dungeon gateway.
- Explore a tidal Lycanite Realm where the water recedes to expose mineral terraces and submerged passages. High water brings aquatic creatures into the ruins. Provide a dry route back to the gateway at both tides.
- Compare [Complementary Reimagined and Unbound](https://www.complementary.dev/shaders/) with Iris in the same scenes. Check Khalk's flames, dropped items, ore visibility, underwater contrast and frame times with and without shaders.

## Phase 1 — Awakening

- [ ] Audit original source, assets, dependencies, and license.
- [x] Establish Fabric 1.21.1 metadata, registrations, common/client separation and CI build workflow.
- [x] Port the creature catalog with Blockbench geometry and dedicated render paths.
- [ ] Verify client startup, world creation and dedicated-server startup from a clean build.
- [x] Document architecture and port status.

## Phase 2 — Resurrection

- [ ] Port original creatures, variants, attributes and all authored natural spawn conditions.
- [ ] Port taming, pets, mounts, summoning, and soul progression.
- [ ] Port bestiary and gradual creature discovery.
- [ ] Port original equipment, equipment parts, consumables, and recipes.
- [ ] Replace generic creature behavior with species-specific attacks and abilities.

## Phase 3 — Beyond the Abyss

- [ ] Complete and verify dungeon variants, structures and existing world-generation mechanics.
- [ ] Add the planned new creatures, materials, and modular dungeon pieces.

## Phase 4 — Arcane Evolution

- [ ] Port and expand staffs, elemental interactions, and modular equipment.
- [ ] Add data-driven recipes, progression, and crafting stations.

## Phase 5 — Age of Nightmares

- [ ] Add new bosses and global events.
- [ ] Add configurable new biomes and structures.
- [ ] Prototype the Lycanite Realm after core gameplay is stable.

## Phase 6 — Reborn

- [ ] Profile and optimize client and server performance.
- [ ] Balance content and test compatibility.
- [ ] Complete localization and documentation.
- [ ] Prepare a release only after license and distribution rights are resolved.
