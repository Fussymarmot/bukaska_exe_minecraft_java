# bukaska_exe — Fabric-порт аддона bykaski.exe.legacy

Мод-id: `bukaska_exe`. Все id контента остались прежними, namespace `pa` (pa:bykaska, pa:ebonit, pa:parilka ...), имена из en_US.lang сохранены.

## Сборка
1. Открой https://fabricmc.net/develop/, выбери Minecraft 26.4 и впиши `fabric_api_version` и `loom_version` в `gradle.properties` (Fabric Loader 0.20.1 уже прописан). Нужна Java 25.
2. `gradle build` -> `build/libs/bukaska_exe-0.0.1.jar`.

## Статус
Код НЕ компилировался (в среде разработки не было доступа к Minecraft/Fabric). Проверено на реальных данных: JSON-ресурсы, Molang-интерпретатор, загрузчик и аниматор (все 72 клиентских сущности).
Возможные правки при первой сборке: сигнатуры `PaTrader.updateTrades/rewardTradeXp`, регистрация рендереров Fabric API, `Identifier`.

## Структура
- `tools/convert.py` — конвертер аддона (повторный запуск: `python3 tools/convert.py <распакованный аддон> .`)
- `pa_content.json` — предметы, блоки, мобы, снаряды, спавн (читается при старте)
- `assets/pa/bedrock/` — геометрия, анимации, контроллеры Bedrock (рендерятся рантайм-движком Molang)
