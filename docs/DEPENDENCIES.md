# Интеграции и кандидаты для 0.11 и 0.13

Проверены опубликованные JAR для Minecraft 1.21.1. Метаданные Modrinth сверены с манифестами, классы и сигнатуры проверены через `jar tf` и `javap`. В 0.11 проверен совместный запуск с LSO. Остальные кандидаты не подключены.

## Установка для 0.11

[LSO 2.4.7.2](https://modrinth.com/mod/legendary-survival-overhaul/version/AZzEduN3) устанавливается отдельно на обе стороны. Проверенный SHA-256 `6FCA055E218E7D3A482007AFE62FAE1138463B898357C5D552FC373C77AD9260`. Зависимость необязательная, при наличии разрешена только эта версия из-за привязки к полям Config.Baked. Поставлять чужой JAR в составе Last Pulse не требуется. Проверены NeoForge 21.1.269 и Java 21.

При загрузке и перечитывании конфигурации адаптер устанавливает в памяти LSO `localizedBodyDamageEnabled`, `healthOverhaulEnabled`, `customHealthRegenEnabled`, `absorptionEffectOverride` и `lowHydrationEffect` в false, `naturalRegenerationEnabled` в true. Последний флаг позволяет использовать обычное лечение с ограничением Last Pulse. Отключение размытия связано с отсутствием minecraft:shaders/post/blobs2.json. Настройки температуры и жажды остаются у LSO. Если LSO отсутствует, загрузка его классов не выполняется.

## Проверенные версии

| Кандидат | Проверенная версия и лицензия | Точка интеграции и границы |
|---|---|---|
| Legendary Survival Overhaul | 2.4.7.2, NeoForge от 21.1.197. Modrinth указывает ARR, манифест JAR — MIT. Условия распространения требуют прояснения. | `TemperatureUtil.getPlayerTargetTemperature(Player)`, `ModAttachments.TEMPERATURE/THIRST`, `TemperatureAttachment.getTemperatureLevel()`, `ThirstAttachment.getHydrationLevel()`. Есть раздельные настройки `localizedBodyDamageEnabled`, `healthOverhaulEnabled`, `customHealthRegenEnabled`; изоляция проверена в игре на 2.4.7.2. [Релиз](https://modrinth.com/mod/legendary-survival-overhaul/version/AZzEduN3) |
| Cold Sweat | 2.4.5, NeoForge. Modrinth указывает GPL-3.0-or-later, манифест JAR — «GNU General Public License v3.1». | `Temperature.get(LivingEntity, Trait)` с `WORLD` и `BODY`. Подавление дублирующих эффектов и HUD проверяется в игре перед интеграцией. [Релиз](https://modrinth.com/mod/cold-sweat/version/LTu4f6QB) |
| Dehydration | 1.4.2+1.21.1, Fabric, GPL-3.0-only. | `ThirstManagerAccess.getThirstManager()`, `ThirstManager.getThirstLevel()` и `setThirstLevel(int)`. Файл этой версии несовместим с прямой загрузкой NeoForge. [Релиз](https://modrinth.com/mod/dehydration/version/Ls1nAcYc) |
| Sable: Ragdolls | 0.8.1, NeoForge от 21.1.219, Sable от 1.1.0. Modrinth и манифест JAR указывают Apache-2.0. Старый релиз CurseForge помечен ARR. | `RagdollAPI.launch(ServerPlayer, Vec3, RagdollLaunchOptions)`, `isRagdolled(ServerPlayer)`, `RagdollSession.release()` и `setDismountLocked(boolean)`. Есть события начала, конца и взаимодействия. [Релиз](https://modrinth.com/mod/sable-ragdolls/version/7VQ9pGev) |
| Ragdoll Reactions | 0.8.0, NeoForge от 21.1.219, Sable от 1.1.0, Sable Player Ragdoll от 0.8.1. Modrinth и манифест указывают Apache-2.0, старый релиз CurseForge — ARR. | В JAR есть серверный `ReactionConfig` с общим `ENABLED` и отдельными переключателями падений, ударов и взрывов. Публичный API сессий предоставляет Sable: Ragdolls, пакета API в этом JAR нет. [Релиз](https://modrinth.com/mod/ragdoll-reactions/version/ITBE1E6c) |
