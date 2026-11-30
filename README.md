# Bedlam — случайные безумные ивенты (Fabric 1.21.1)

Раз в 8–15 минут (см. `BedlamConfig`) срабатывает случайный ивент: огромная надпись посреди экрана
(ванильный title) + звук, и начинается безумие. Одновременно идёт один ивент.

## Запуск
1. Нужна Java 21.
2. Скопируй из https://github.com/FabricMC/fabric-example-mod файлы `gradlew`, `gradlew.bat` и папку `gradle/`
   в корень проекта (или установи Gradle 8.8+). Либо открой проект в IntelliJ IDEA — он сам настроит Gradle.
3. `python build_report.py` — собрать и сохранить вывод в `build_report.txt`.
4. `gradlew runClient` — запустить игру из исходников. Jar-мод: `build/libs/bedlam-0.1.0.jar`.

## Команды (нужен оп / читы)
- `/bedlam list` — список ивентов
- `/bedlam start <id>` — запустить ивент сейчас
- `/bedlam stop` — остановить текущий
- `/bedlam timer [секунды]` — показать / поставить таймер до следующего
- `/bedlam enable|disable` — включить / выключить случайные ивенты

## Ивенты
Первая партия: frog_rain, trader_camp, london_mess, moon_gravity, chicken_jockeys,
steak_rain, meteor_shower, size_shift, teleport_fever, time_madness

Вторая партия: giga_asteroid, mega_tornado, tsunami, awakening, potion_chaos,
loot_rain, zombie_titan, slime_apocalypse, eclipse, zero_gravity

Третья партия: alien_invasion, mega_barracks, hell_invasion, super_volcano,
dance_party, ender_parcels, ice_age

Особенности третьей партии:
- mega_barracks: ивент только закладывает колонию. Дальше она растёт сама (пристройка раз в 40-80 секунд, пока рядом
  есть игрок), пока жив хоть один помеченный житель. Состояние — файл `bedlam_barracks.json` в папке мира.
- super_volcano: нужен горный биом в радиусе ~160 блоков, иначе ивент не стартует. Кратер остаётся навсегда
  (лавовое озеро остывает в обсидиан), лавовые потоки по склону убираются.
- alien_invasion: тарелки сбиваются из лука; именованные и прирученные животные не похищаются.
- hell_invasion: портал и адская земля убираются после ивента.
- Ударные волны (`util/Shockwaves`) используются астероидом, метеоритами, вулканом — подключай к своим взрывам.

## Триггерные ивенты (запускает игрок, не таймер)
- Сломать часть торгового табора (палатка, костёр, сено, бочка...) или ударить торговца/ламу ->
  "ТАБОР В ЯРОСТИ": торговцы становятся разъярёнными, приходят стрелки и старейшина.
- Убить 6 куриц меньше чем за минуту (когда нет другого ивента) -> `chicken_revenge`: Куриный Король и орда жокеев.
  Вес 0 — случайно не выпадает, но запускается командой `/bedlam start chicken_revenge`.

## Как добавить свой ивент
1. Создай класс в `event/impl`, унаследуй `BedlamEvent` (title, subtitle, durationTicks, onStart/onTick/onEnd).
2. Добавь строку в `BedlamEvents.registerAll()`.
Всё, что ивент меняет в мире (погода, блоки, атрибуты) — возвращай в `onEnd`.

## Новый моб
Класс в `entity`, регистрация в `ModEntities`, рендерер в `client/BedlamClient`, текстура в `assets/bedlam/textures/entity`.
Текстуры сейчас заглушки: `tools/make_textures.py`.
