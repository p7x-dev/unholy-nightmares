# Porting status

Target platform is Minecraft 1.21.1, Fabric Loader 0.16.10, Fabric API, and Java 21.

| Component | Status | Notes |
|---|---|---|
| Fabric build and metadata | Implemented, compile verified | Fabric 1.21.1 metadata and CI workflow are present. `compileJava` succeeds on the available Java 21 runtime; full client and gameplay verification remain pending. |
| Creative inventory | Implemented | Registered items, spawn eggs, foods, equipment and new story items are exposed in creative tabs. Verify the current tab count against the built catalog before release. |
| Creature catalog | Prototype | 131 catalog spawn eggs cover the original species and variants. Generic movement and combat remain for most species; several have dedicated behaviors. Natural spawning is only registered for selected variants and Sporebell. Taming, mounts, souls and bestiary progression are not ported. |
| Entity models | Implemented, in-game verification pending | Catalog entries use Blockbench geometry; 128 use the custom renderer. Maka, Maka Alpha and Roc use the legacy renderer with Blockbench meshes. Separate models/renderers also exist for the Kraken, Bellkeeper and story entities. |
| Original assets | Included locally | Source assets are packaged. Their runtime compatibility and usage have not all been checked. |
| Taming, pets, mounts | Not ported | Original systems remain Forge-based. |
| Summoning and soul progression | Prototype | A staff currently creates a Spriggan. Original contracts, soulbound pets, resource costs and progression are not ported. |
| Incubator | Prototype | The block creates a Spriggan when used with its spawn egg. Original incubation mechanics are not ported. |
| Equipment and materials | Partial | New equipment, materials, ores and bulk mining tools are present. Full original equipment parts, creature-specific drops and balancing remain incomplete. |
| Staffs | Prototype | Summoning and elemental staffs are registered with recipes and simple effects. Original elemental interactions and progression are not ported. |
| Recipes | Partial | Staffs, incubator and 64 food recipes. Original food stats and vanilla effects are supported. Custom effects and drops requiring unported items remain pending. |
| Fluid world generation | Partial | Acid, ooze, poison, and moglava blocks are registered and their lake features are assigned to the original biome tags. Spring features are excluded until custom fluid registry entries are ported. The blocks currently use vanilla water/lava fluid behavior and textures. |
| Chunk spawning | Not ported | The original custom Forge feature is excluded from the Fabric build. |
| Dungeons and structures | Partial | Procedural multi-floor dungeons, ancient-city additions and village outposts are present, alongside the Kraken interior and Veil structures. Per-biome dungeon variants, classic modular dungeon parity and broad in-game generation checks remain open. |
| Story and trials | Prototype | Veil, Vairan first-meeting and recurring dream scenes, a choice-panel conversation, surrender and bargain routes, and first-encounter cinematics for all registered boss families are implemented. The exact dialogue outcomes and full playthrough still need in-game review. |
| Bestiary and discovery | Not ported | Original discovery progression and interfaces remain unported. |
| Global events | Not ported | Original Forge event hooks remain unported. |
| New encounters | Alpha | Kraken and Heart use separate models outside the 131-entry catalog. In-game verification pending. |
| en_us and ru_ru | Partial | Existing source translations are preserved and new slice labels are merged in. Full coverage of new content is pending. |
| Client runtime verification | Pending | A user-provided client log showed worldgen spring features require custom fluid registry entries that the prototype does not provide. Spring features are excluded while lake features remain enabled. Retry world creation with a fresh build and exercise the new story and dungeon content. |
| Dedicated server verification | Pending | Fabric server loaded the mod entrypoint, then stopped because the local test environment had no accepted `eula.txt`. No EULA acceptance was made on the user's behalf. |
| Distribution rights | Review required | The source license restricts complete standalone redistribution without author permission. Current builds are local development artifacts. |
