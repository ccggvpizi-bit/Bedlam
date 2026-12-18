## 1.38.0 · автономная база

Рабочий модуль корень проекта, ветка codex/neoforge-1.21.1. У новых кораблей появляется флаг outpost в bedlam_raid_ship. Kurogane.baseInterior задаёт компоновку, сохраняя прежние точки R-9, двигателей, контроля, люков и старта. CarrierLogistics размещает однократные запасы и выполняет секундную проверку гидропоники и COMMS. Подкрепление привязано к активному SkyRaidersEvent. CarrierDefense обслуживает выкатку, возврат и сохранение здоровья. OutpostRules содержит изолированные правила производства, вызова, ремонта и проверки кнопок. Новых сетевых типов нет. Данные прежних бортов не мигрируют. Схема и точные координаты в docs/KUROGANE-1.38.md внутри модуля.


## Kurogane 1.39.0 · Living Carrier

Новые борта помечены living в bedlam_raid_ship. CarrierSecurity ведёт тревогу, таймеры и состояние шторки. CarrierTerminal проверяет позицию, корабль и токен. CarrierScreen запрашивает состояние через Touch с ключом −1 раз в секунду. CarrierSystems проверяет offline и CONTROL (11, −5, 44), на старых бортах REPAIR. CarrierLogistics.supply вызывается при сборке. CarrierMachine сохраняет общие запасы в stores, для экспозиции синхронизирует первый предмет. Схема и сценарии проверки описаны в docs/KUROGANE-1.39.md модуля.


## P0 · 1.39.1

ServerLevelPlot через SableChunkEventPlatformImpl публикует ChunkEvent.Load того же измерения. StaticTerrain проверяет SubLevelContainer.inBounds по координатам чанка. Три общих миксина пропускают обработку таких событий внутри RuinedCityManager, QuarryManager и WorldChaos. Для прямых очередей дополнительно защищены buildCityChunk и buildQuarryChunk. Единственная сборка тела в SableRaidShips.launch принимает только ARASAKA, PIRATE и COURIER и передаёт placed.keySet(). При замене vendor обязательно проверить имена lambda и сигнатуры через tools/check_terrain.py.


## Flight Control 1.40.0

FlightControl вычисляет курс, торможение и коррекцию наклона. AeroDrive использует общий регулятор курса, CarrierFlight распределяет усилия по соплам. CarrierTerminal принимает координаты относительно серверного центра карты, проверяет владельца, токен, расстояние и границу мира. flight 0 означает ручной режим, 1 маршрут, 2 удержание. Цель destX/destZ и gyroMode хранятся на борту. Подробнее в docs/FLIGHT.md модуля.


## Flight Control Fix 1.42.0

CarrierTerminal.helmCommand проверяет капитана и состояние страницы. Ключ 14 переключает параметры, 15–18 регулируют высоту и ручную скорость. Инженер регулирует только bias и локальные системы. FlightControl.limit используется и для выдачи топлива, и для индикации. Насос учитывает линейную скорость Sable. K-9 сохраняет запас для коррекции при больших ошибках высоты.
