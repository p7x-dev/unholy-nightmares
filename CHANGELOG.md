# Changelog · Unholy Nightmares

## Unreleased

### Added

- Добавлены модовые руды и материалы с настройкой генерации через `config/unholy-nightmares/ores.json`.
- Добавлена **The Shooting Star**: установка сканирует местность, добывает руды, складывает результат до сбора и может переплавлять добычу. Для кирок доступны режимы добычи жилы и автоплавки на `G`.
- Добавлены награды и достижения для прогрессии, добычи руд, сюжетных встреч и испытаний.
- Добавлены измерения и данжи, включая многоэтажную встречу с Кракеном, его внутренний данж и возвращение к месту крушения.
- Добавлены модели и анимации существ, тематические наборы снаряжения и рецепты.
- Добавлены необязательные HD-ресурспак и шейдер Lycanitary. Настройка текстур поддерживает целевые размеры до 2048 пикселей; увеличение размера без детализированных исходников само по себе детализацию не создаёт.
- Добавлена конфигурация в `config/unholy-nightmares/` с переносом старых JSON из `config/lycanites-reborn/` при первом запуске.
- Добавлены галерея игровых кадров и отдельные атмосферные промо-иллюстрации для сайта.

### Changed

- Название мода и материалы описания приведены к **Unholy Nightmares**.
- Достижение **Strength of the World** выдаётся при первом входе игрока в мир, включая уже созданные миры.
- CI собирает Fabric JAR, 128x ресурспак и Lycanitary, прикладывает их к GitHub Release и загружает JAR в CurseForge.
- Публикация CurseForge принимает секрет `CURSEFORGE_API_TOKEN` или `CURSEFORGE_API_KEY`; при отсутствии project ID или токена workflow завершится с понятной ошибкой вместо тихого пропуска.

### Fixed

- Исправлена проверка наличия настроек CurseForge в release workflow.
- Исправлены отдельные таблицы добычи и проверки включённых в JAR моделей и переводов.

## English

### Added

- Added configurable mod ores and materials through `config/unholy-nightmares/ores.json`.
- Added **The Shooting Star**, an ore-scanning and mining machine with stored output and optional smelting. Pickaxes can switch to vein mining and auto-smelting with `G`.
- Added progression, mining, story and trial advancements.
- Added dimensions and dungeons, including the multi-floor Kraken encounter, its inner dungeon and the wreckage return route.
- Added creature models and animations, themed equipment sets and recipes.
- Added optional HD resource pack and Lycanitary shader. Texture targets can reach 2048 pixels; upscaling alone does not add source detail.
- Added the `config/unholy-nightmares/` directory and one-time migration of older JSON files from `config/lycanites-reborn/`.
- Added an in-game screenshot gallery and separate atmospheric promo artwork for the website.

### Changed

- Updated the mod name and project copy to **Unholy Nightmares**.
- **Strength of the World** is awarded when a player first enters a world, including existing saves.
- CI packages the Fabric JAR, 128x resource pack and Lycanitary shader, attaches them to the GitHub Release and publishes the JAR to CurseForge.
- CurseForge publishing accepts either `CURSEFORGE_API_TOKEN` or `CURSEFORGE_API_KEY`. Missing project ID or token now fails the workflow with a clear message instead of silently skipping the upload.

### Fixed

- Fixed the CurseForge secret check in the release workflow.
- Fixed selected loot tables and verification of packaged models and translations.
