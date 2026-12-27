# Changelog · Unholy Nightmares

This history starts with the project's first Minecraft 1.21.1 Fabric release. Features under **Unreleased** are present in the current workspace but are not part of the published `alpha.11` JAR yet.

## Unreleased · working tree

### Added

- Добавлены персональные кошмары Вайрана, зависящие от прогресса игрока, и сохранение сюжетных наблюдений.
- Добавлены отложенные личные сообщения, чёрная книга с дневником событий и достижения для сюжетной цепочки.
- Добавлены вступительная, боссовые и финальная катсцены; их можно отключить в настройках мода.
- Добавлена цепочка испытаний Голгофы с боссами Нижнего мира и Края, а также новые боссы, арены и тематические модели.
- Добавлены **The Shooting Star**, сканирование и добыча руд, режимы кирки для жил и переплавки, а также соответствующие достижения.
- Добавлены **Closed Vessel**, новые наборы снаряжения, поселение Вайрана, структуры и сюжетные предметы.
- Добавлены настраиваемые параметры добычи, текстур и интеграций с Avaritia и Biomes O' Plenty.
- Подготовлены детализированные текстуры, новые модели существ и игровые скриншоты для галереи.

### Changed

- Настройки мода перенесены в `config/unholy-nightmares/`; старые JSON из `config/lycanites-reborn/` переносятся при первом запуске.
- Достижение **Strength of the World** выдаётся при первом входе игрока в мир.

## v0.1.0-alpha.11 · 2026-12-24

- К JAR мода на CurseForge автоматически прикрепляются 128x ресурспак и Lycanitary как дополнительные файлы.
- Повторный запуск CI обновляет файлы существующего GitHub Release вместо повторного создания занятого тега.

## v0.1.0-alpha.10 · 2026-12-24

- Исправлен release workflow: сборка, JAR, шейдер и ресурспак проходят проверку и публикуются автоматически.
- Для загрузки JAR на CurseForge поддерживаются секреты `CURSEFORGE_API_TOKEN` и `CURSEFORGE_API_KEY`; отсутствие обязательных настроек теперь приводит к понятной ошибке.

## v0.1.0-alpha.9 · 2026-12-24

- Добавлены подробное руководство `docs/UNHOLY_NIGHTMARES.md` и двуязычный changelog.
- Обновлены ссылки в README и описание проекта Unholy Nightmares.

## v0.1.0-alpha.8 · 2026-12-24

- CI начал собирать и прикладывать к GitHub Release Fabric JAR, 128x ресурспак, Lycanitary и контрольные суммы.
- Добавлена автоматическая сборка ресурспака из ресурсов JAR.

## v0.1.0-alpha.7 · 2026-12-24

- Обновлены страницы и визуальные материалы проекта под названием **Unholy Nightmares**.
- Восстановлен затопленный короткий путь Кракена; проверка ресурсов теперь учитывает сюжетную добычу.
- Добавлены редкое оружие данжей и обновления Lycanitary.

## v0.1.0-alpha.6 · 2026-12-17

- Добавлен необязательный шейдер Lycanitary и его предварительный просмотр.

## v0.1.0-alpha.5 · 2026-12-17

- Добавлены данжи, структуры поселений, руды и таблицы добычи.
- Исправлена генерация достижения для подводной встречи с Кракеном.
- Добавлены дополнительные переводы и три маршрута через данж Кракена.

## v0.1.0-alpha.4 · 2026-12-17

- Оптимизированы рендеринг Кракена и мешей существ.
- Добавлены тестирование встречи в Creative и иллюстрированный каталог существ.
- Улучшены русская и английская локализации.

## v0.1.0-alpha.3 · 2026-12-17

- Кракен переработан в колоссального осьминога.
- Портал во внутреннее измерение выровнен относительно его пасти.

## v0.1.0-alpha.2 · 2026-12-17

- Добавлены блуждающий Кракен, портал во внутренний данж и сердце Кракена.
- Добавлены общие состояния встречи и возвращение из внутреннего измерения.

## v0.1.0-alpha.1 · 2026-12-17

- Первый Fabric-релиз для Minecraft 1.21.1.
- Перенесены существа, модели Blockbench, предметы, блоки, рецепты и базовые механики выживания.
- Настроены сборка Gradle Loom, упаковка ресурсов и базовая проверка JAR в CI.

## English

### Unreleased · working tree

- Added player-specific Vairan nightmares driven by story progress and persistent story observations.
- Added delayed private messages, a Black Book containing the player's story record, and achievements for the story arc.
- Added opening, boss and final cutscenes, with an in-game setting to disable them.
- Added the Golgotha trial chain with Nether and End bosses, arenas and themed models.
- Added **The Shooting Star**, ore scanning and mining, pickaxe vein-mining and smelting modes, plus related advancements.
- Added **Closed Vessel**, themed equipment, Vairan's settlement, structures and story items.
- Added configurable mining, texture and optional Avaritia/Biomes O' Plenty integrations.
- Prepared detailed textures, creature models and in-game screenshots for the gallery.

### Changed

- Moved mod settings to `config/unholy-nightmares/` and added one-time migration of older JSON files from `config/lycanites-reborn/`.
- **Strength of the World** is awarded when a player first enters a world.

## v0.1.0-alpha.11 · 2026-12-24

- The 128x resource pack and Lycanitary are automatically attached as additional files to the mod file on CurseForge.
- Re-running CI updates assets on an existing GitHub Release instead of trying to recreate its occupied tag.

## v0.1.0-alpha.10 · 2026-12-24

- Fixed the release workflow so the build, JAR, shader and resource pack are verified and published automatically.
- CurseForge JAR publishing accepts `CURSEFORGE_API_TOKEN` or `CURSEFORGE_API_KEY`; missing required settings now produce a clear error.

## v0.1.0-alpha.9 · 2026-12-24

- Added the detailed `docs/UNHOLY_NIGHTMARES.md` guide and a bilingual changelog.
- Updated README links and the Unholy Nightmares project description.

## v0.1.0-alpha.8 · 2026-12-24

- CI began packaging the Fabric JAR, 128x resource pack, Lycanitary and checksums as GitHub Release assets.
- Added resource-pack generation from the mod's assets.

## v0.1.0-alpha.7 · 2026-12-24

- Updated project pages and visual materials to the **Unholy Nightmares** name.
- Restored the flooded Kraken shortcut and included story loot in resource verification.
- Added rare dungeon weapons and Lycanitary updates.

## v0.1.0-alpha.6 · 2026-12-17

- Added the optional Lycanitary shader and its preview.

## v0.1.0-alpha.5 · 2026-12-17

- Added dungeons, settlement structures, ores and loot tables.
- Fixed advancement generation for the underwater Kraken encounter.
- Added more translations and three routes through the Kraken dungeon.

## v0.1.0-alpha.4 · 2026-12-17

- Optimized Kraken and creature-mesh rendering.
- Added Creative encounter testing and an illustrated creature catalog.
- Improved Russian and English localization.

## v0.1.0-alpha.3 · 2026-12-17

- Redesigned the Kraken as a colossal octopus.
- Aligned the portal to its inner dimension with its mouth.

## v0.1.0-alpha.2 · 2026-12-17

- Added the wandering Kraken, its inner-dungeon portal and the Kraken Heart.
- Added shared encounter state and a return route from the inner dimension.

## v0.1.0-alpha.1 · 2026-12-17

- First Fabric release for Minecraft 1.21.1.
- Ported creatures, Blockbench models, items, blocks, recipes and core survival mechanics.
- Set up Gradle Loom builds, resource packaging and the initial CI JAR checks.
