# BlossomAura — проектирование до реализации

## 1. Проверка платформы
Проверено по Maven Fabric, Fabric Meta и исходникам Fabric API / Yarn Javadoc
1.21.11+build.6 (16 декабря 2026): Minecraft 1.21.11, Fabric Loader 0.20.1
присутствует в `/v2/versions/loader/1.21.11`, API 0.141.7+1.21.11.
Выбран опубликованный стабильный Fabric Loom **1.14.10** (plugin id `fabric-loom`, remapping), Gradle 9.2.1,
Java 21. Установлен Zulu 21.0.6. Yarn — 1.21.11+build.6.
Источники: https://maven.fabricmc.net/net/fabricmc/fabric-loom/maven-metadata.xml,
https://meta.fabricmc.net/v2/versions/loader/1.21.11,
https://maven.fabricmc.net/docs/yarn-1.21.11+build.6/.

Проверенные изменения API: `Screen.keyPressed(KeyInput)` вместо старых трёх int;
`KeyBinding.Category` вместо строки; HUD через `HudElementRegistry` и
`HudElement.render(DrawContext, RenderTickCounter)`. Мир: новый пакет
`client.rendering.v1.world`, `WorldRenderEvents.AFTER_ENTITIES`, матрицы и
`consumers()` в WorldRenderContext; координаты относительно камеры.
Не использовать старый LAST. Chat: `ClientSendMessageEvents.ALLOW_CHAT`
возвращает false для локальных точечных команд (сообщение не уходит серверу).
В 1.0/1.1 Tab для '.' обрабатывался отдельным ChatScreenMixin. В 1.2 он
заменён hook в реальный ChatInputSuggestor: pure completion + ванильное окно
(см. §9). Slash-dispatcher для локальных команд не используется.
Все окончательные сигнатуры будут проверены компилятором, журнал — в build.

## 2. Архитектура и интерфейсы
Чистая Java: `rotation` (контекст, углы, движок, интерфейс профиля), `profiles`
(пять независимых математических моделей), `multipoint` (генерация и выбор),
`config` (модель и JSON-хранилище), `combat` (чистые боевые предикаты), `commands` (парсер, валидация, completion).
Эти пакеты не импортируют Minecraft/Fabric/LWJGL; архитектурный тест это проверяет.
Адаптеры `client`/`gui` получают сущности и ввод, преобразуют Vec3d/Box в записи
чистой Java, вызывают движок и рисуют результат. Обратных зависимостей нет.
Движок — отдельный экземпляр на наблюдателя/цель; сброс при смене алгоритма,
профиля, цели, включении и смене мира. Начиная с 1.1 адаптер выполняет атаки и опциональную временную серверную
ротацию; чистая политика `combat/CombatPolicy` не зависит от игры.
Цель выбирается в range и удерживается до инвалидирования.

Контекст: current/target/previous yaw,pitch, deltaYaw/Pitch, horizontalDistance,
verticalDistance, targetPosition, selectedPoint, previousSelectedPoint, tick,
previousRotation, deltaTime. Градусы; dt в тиках (обычно 1); pitch [-90,90].
Yaw хранится в [-180,180); ошибка кратчайшего пути через atan2(sin,cos).
Предыдущая ротация и выбранная точка сохраняются адаптером; алгоритмы не читают мир.

## 3. Общая математика и настройки
`W(a)=((a+180)%360+360)%360-180`; `E(t,c)=deg(atan2(sin(rad(t-c)),cos(rad(t-c))))`.
Pitch error — обычная разность после clamp. Общий ограничитель каждой оси:
`L=dt*min(maxStep, speed*factor*(1-0.9*smoothFactor))`;
`out=current+clamp(candidate-current,-L,L)`; yaw-разность предварительно W.
Таким образом speed — градусы/тик, factor — множитель скорости, smoothFactor
[0,1] снижает допустимую скорость до 10%, maxStep — жёсткий потолок/тик.
Разные оси имеют полностью независимые параметры. Все числа конечны, диапазоны
валидируются. Параметры модели действуют только для соответствующей модели;
Hybrid дополнительно использует настройки трёх вложенных профилей.

### Smooth
`k=response`, `candidate=c+e*(1-exp(-k*dt))`. response>0 — скорость
экспоненциального сближения. Плюсы: монотонность и независимость от частоты шагов
до ограничителя. Минус: асимптотическое достижение, без предсказания движения.
Пример c=0,t=90,k=.25,dt=1: alpha=.221199, candidate=19.9079°;
при speed=10,smooth=.7,factor=1,maxStep=45 получаем 3.7°.

### Adaptive
`g=gain*(1+angleGain*abs(e)/180+distanceGain*D)`;
`vDesired=e*(1-exp(-g*dt))/dt`,
`v=clamp(vDesired,vPrevious-acceleration*dt,vPrevious+acceleration*dt)`;
`candidate=c+clamp(v*dt,-abs(e),abs(e))` с сохранением направления ошибки.
D=hypot(horizontalDistance,verticalDistance). yaw e вычисляется Atan2.
Плюс: реагирует на дальность и угол, ограничивает ускорение. Минусы: требует
состояния скорости; сильный distanceGain может быстро упереться в потолок.
Параметры gain=.15,angleGain=1,distanceGain=.1,acceleration=2.
Пример e=90,D=5: g=.3,vDesired=23.326, vPrevious=0 => v=2, шаг 2°.

### Sinusoidal
При смене цели phaseTime=0; затем `u=phaseTime`,
`alpha=(1-exp(-response*dt))*(1+amplitude*exp(-decay*u)*sin(2*pi*frequency*u+phase))`;
`candidate=c+e*clamp(alpha,0,1)`. Частота в циклах/тик, phase в радианах,
amplitude [0,.9], decay>0. Sin задаёт колебание скорости, экспонента гасит его;
для ненулевой ошибки при постоянной цели есть сходимость. Ограничитель общий.
Плюсы: контролируемый ритм и затухание. С 1.1 alpha ограничена 1:
перелёта через цель нет; фаза не перезапускается на движении цели (только reset).
Пример response=.25,amplitude=.4,frequency=.08,decay=.08,phase=0,u=1:
alpha≈.26055, e=90 => candidate≈23.45° до лимита.

### Bezier
Непрерывная yaw-ветвь: P0=(cYaw,cPitch), P3=P0+(eYaw,ePitch).
Для каждой координаты i:
`P1_i=P0_i+control1_i*e_i+bend_i*n_i`,
`P2_i=P0_i+control2_i*e_i-bend_i*n_i`,
где n=(-ePitch,eYaw)/max(1,hypot(eYaw,ePitch)) — общая нормаль пути.
`B(t)=(1-t)^3 P0+3(1-t)^2*t P1+3(1-t)*t^2 P2+t^3 P3`.
`t_i=clamp(elapsed/duration_i,0,1)`. Разные duration осей деформируют
параметризацию, но не конечные точки. При движении цели endpoint и соседний control point сдвигаются
на изменение yaw/pitch, сохраняя elapsed и начальную касательную; после t=1
лимитер догоняет актуальную конечную точку. Pitch clamp применяется движком, bend задаётся в градусах.
Плюсы: настоящий двумерный криволинейный путь. Минус: быстрое движение endpoint меняет форму остатка кривой. control1=.25,control2=.75,duration=20,bend=10.
Пример P0=(0,0),P3=(90,30), одинаковые control1/2 и bend=0: B(.5)=(45,15);
B(0)=P0,B(1)=P3. При bend≠0 середина остаётся симметричной, четверть — нет.

### Hybrid
Состояния Smooth, Adaptive, Sinusoidal отдельны от их самостоятельных экземпляров.
`step=(ws*stepSmooth+wa*stepAdaptive+wn*stepSinusoidal)/(ws+wa+wn)` по каждой оси;
ошибки yaw разворачиваются относительно current до смешивания. Затем общий лимитер
Hybrid. ws,wa,wn>=0, сумма>0; настройки вложенных профилей доступны отдельно.
Плюс: управляемый компромисс; минус: больше параметров, tuning сложнее.
Вложенные шаги сначала проходят собственные ограничения осей. Без ограничений: шаги 19.9079,2,23.45 и веса .4,.4,.2 => шаг≈13.45°. С настройками по умолчанию вложенные шаги 3.7,2,3.7 => 3.02° до общего лимита Hybrid.

## 4. MultiPoint
Count 1..512, horizontal/vertical 1..32, regenerationInterval 1..1200 тиков.
Точки хранятся в нормализованных координатах [0,1]^3, поэтому следуют за хитбоксом
между регенерациями; смена настроек/цели инвалидирует кэш сразу.
Uniform — последовательность с иррациональным шагом x/z и стратификацией y;
Grid — равномерная решётка horizontal×vertical×horizontal, при запросе сверх
ёмкости решётка автоматически расширяется; ровно count уникальных точек.
Custom — детерминированная низкодисперсная последовательность с bias к центру,
seed и bias настраиваемы. Horizontal/vertical определяют частоту слоёв/колонок
также в Uniform/Custom. Selection: NEAREST (к глазу), ANGLE (минимальная
угловая ошибка), CYCLE (индекс меняется при регенерации). Preview переключаем.
С 1.1 переход CUSTOM к новой генерации сглаживается в нормализованных координатах
`alpha=1-0.75^dt` (25% за тик). ANGLE/NEAREST держат текущий индекс, пока улучшение
не превысит соответственно 3°/0.1 блока. CYCLE меняется намеренно; сам выход
вращения всё равно ограничен maxStep и интерполируется.

## 5. Команды и GUI
Локальный лексер поддерживает пробелы в двойных кавычках и экранирование `\"`/`\\`.
Проверяются количество аргументов, enum, конечность/диапазон чисел, имена профилей.
`.help`, `.bind aura [show|KEY]` (без аргумента после aura — экран захвата клавиши),
`.save "name"`, `.load "name"`, `.delete "name"`, `.list`,
`.yaw [speed|smooth|factor|maxStep|параметр_модели value|reset]`, аналогично pitch;
`.rotation smooth|adaptive|sinusoidal|bezier|hybrid|info`,
`.multipoint count|horizontal|vertical|interval|distribution|selection|preview|bias|seed value`.
Дополнительно `.aura` toggle, `.gui`, `.range number`. Tab в чате дополняет
команды, параметры, enum и имена сохранений; никакие неизвестные '.' команды
не отправляются серверу. Ошибки читаемы, без стеков в чат.
GUI: основной экран (алгоритмы, toggle, список профилей, сохранение/загрузка),
редактор осей с динамическими полями активной модели, MultiPoint экран.
Изменения чисел применяются атомарно кнопкой Apply, ошибки остаются на экране.
HUD: углы/дельты и история yaw/pitch; world preview — все точки, выбранная
цветом, луч направления. Палитра мода: тёмный фон #171522, акцент #F2A8CE,
текст #F7ECF4, выбранная точка #75E6BD; стандартный Minecraft font.

## 6. JSON и сохранение
`<gameDir>/BlossomAura/<sha256 UTF8 name>.json`, отдельный `settings.json`
для последнего активного состояния и keycode. SHA-256 сохраняет короткое имя файла даже для 80 Unicode-символов; настоящее имя хранится внутри JSON. Атомарная запись через temp+move,
ошибочный файл не заменяет текущие настройки. Сохраняются все пять наборов
параметров, обе оси, MultiPoint, имя, range; schemaVersion=1.
Пример (сокращён; отсутствующие поля принимают задокументированные defaults):
```json
{"schemaVersion":1,"name":"Smooth Rotation","algorithm":"SMOOTH","range":6,
 "models":{"SMOOTH":{"yaw":{"speed":10,"smoothFactor":0.7,"factor":1,"maxStep":45,
 "parameters":{"response":0.25}},"pitch":{"speed":8,"smoothFactor":0.6,"factor":1,
 "maxStep":45,"parameters":{"response":0.25}}}},
 "multipoint":{"count":8,"horizontal":2,"vertical":2,"regenerationInterval":10,
 "distribution":"GRID","selection":"ANGLE","preview":true,"bias":1,"seed":42}}
```

## 7. Перенос в Blossom Client и проверка
Перенести rotation + нужный profiles класс и config-модели (хранилище Gson не
обязательно). Создать RotationEngine либо вызвать RotationProfile через чистый
RotationContext; преобразовать позиции клиента в Vec3 и передать dt. Не нужны
Fabric, GUI, команды или статический singleton. Hybrid требует ещё три модели.
MultiPoint переносится отдельно. Состояние экземпляров не делить между целями.
Тесты: wrap/Atan2, clamp, сходимость всех моделей, speed/maxStep, Bezier endpoints,
точные count 8/12/16/27, интервалы/распределения, JSON round-trip с новым manager,
лексер, валидация, отсутствие net.minecraft imports. Gradle build включает тесты.
Ручной запуск Minecraft недоступен: визуальный вид, захват ввода и поведение
рендера будут честно отмечены как не проверенные в запущенной игре.

## Уточнение после проверки сборкой
`net.fabricmc.fabric-loom` 1.14.10 не создаёт конфигурацию mappings; для этой
обфусцированной версии проверен и используется plugin id `fabric-loom` 1.14.10.
API рендера подтверждён компиляцией: `RenderLayers.lines()`,
`VertexRendering.drawOutline(MatrixStack, VertexConsumer, VoxelShape, offsets, color, width)`,
`Camera.getCameraPos()`. Вершины линии требуют `lineWidth`.


## 8. Изменения 1.1: причины рывков и порядок боя
Найдены по исходникам, не по визуальной записи игры:
1. В 1.0 setYaw/setPitch вызывались раз в END_CLIENT_TICK. Реальные
   ClientPlayerEntity.getYaw(float)/getPitch(float) в 1.21.11 игнорируют tickProgress
   для местного игрока — одной установки prevYaw недостаточно. Новый mixin
   подставляет кратчайшую дугу renderFrom→aim для этих float-overload в рендере.
2. Текущая ротация и ANGLE брались из игрока, одновременно изменяемого мышью.
   Теперь математическое aim-состояние отделено от визуального/мыши.
3. Ближайшая цель заново выбиралась каждый тик; близкие цели могли чередоваться.
   Текущая цель теперь удерживается в range. Не производится принудительный
   автоматический выбор другой цели, если текущая за стеной: ждём видимость.
4. CUSTOM менял координаты при regeneration; argmin точки мог дрожать.
   Добавлены нормализованный переход генераций и гистерезис выбора.
5. Sinusoidal alpha доходила до 1.9 → реальный overshoot; regression test
   воспроизводит его на старом коде, cap=1 устраняет.
6. Bezier сбрасывал elapsed при изменении target >0.1°, в т.ч. каждом тике
   движения → постоянно первый микрошаг. Второй regression test воспроизводит
   отставание; обновление endpoint без restart устраняет starvation.

Вызовы `beforeMovement`/`afterMovement` внедрены HEAD/TAIL реального приватного
`ClientPlayerEntity.sendMovementPackets`. Первый вызывается уже после физики
в ClientPlayerEntity.tick, а не в конце клиентского тика после отправки пакетов.
HEAD вычисляет aim/точки и ставит yaw/pitch; vanilla sendMovementPackets отправляет
обычный Full/LookAndOnGround, поддерживая собственные lastYawClient/lastPitchClient.
TAIL проверяет cooldown/дальность/угловую ошибку, ItemTags.SWORDS/AXES, Items.MACE,
видимость блока и critical policy; затем attackEntity+swingHand. При silent
first-person finally восстанавливает исходный yaw/pitch; рендер не видит временное
значение. Третий вид получает обычную ротацию, не silent. Езда отключена, поскольку
vanilla использует отдельную ветку пакетов для транспорта. Нет добавочных
поддельных ground/fall-пакетов, attack event не направляется в чат/команды.

Проверены реальные декомпилированные PlayerEntity.attack/isCriticalHit:
vanilla использует getAttackCooldownProgress(0.5F)>0.9F для обычного крита;
fallDistance>0, !onGround, !climbing, !touchingWater, !blindness, !vehicle,
living target, !sprinting. Лава дополнительно запрещена по требованию,
хотя отдельной lava-проверки в vanilla 1.21.11 нет.
Mace smash: MaceItem.shouldDealAdditionalDamage — fallDistance>1.5 && !isGliding.
Поэтому ONLY допускает обычный крит или настоящий smash; SMART на земле
бьёт без ожидания, в воздухе ждёт крит/smash. AutoJump только ONLY.

Поля JSON верхнего уровня (schemaVersion=1 остаётся обратно совместимой):
attackEnabled=true, attackRange=3.0, cooldownThreshold=0.9, aimTolerance=3.0,
weaponFilter="ANY", criticalMode="OFF", autoJump=false, silentAim=false.
ANY означает только три поддержанных категории оружия. Старые профили получают
defaults через конструктор Gson; все поля проходят validate и round-trip
profile/session. Состояние enabled/aim/цель не сериализуется.
GUI Combat редактирует все восемь полей; команды и Tab описаны
в README. Пакеты combat/rotation/profiles/multipoint/config/commands остаются
полностью Minecraft-free. Диапазоны: attackRange .1..6, cooldown 0..1,
tolerance .1..45; это настройки клиента, не расширение серверной досягаемости.

Доказательства: 84 исходных теста, новые regression/policy/commands/config tests,
успешный clean build, javac lint, remap. Базовый тест воспроизводит обе
математические ошибки до исправления. Нельзя проверить визуальную плавность,
применение mixin в запущенном клиенте, реальные криты/атаки/серверную обработку
или взаимодействие с другим модом без запуска игры: это ручная приёмка.


## 9. Подсказки команд 1.2
Изучены декомпилированные Yarn 1.21.11+build.6 `ChatScreen`,
`ChatInputSuggestor`, `TextFieldWidget`. Реальное имя класса —
`net.minecraft.client.gui.screen.ChatInputSuggestor`, не CommandSuggestor.
ChatScreen уже делегирует ему render, Tab/стрелки, mouseClicked/mouseScrolled;
TextFieldWidget вызывает changed listener также при перемещении курсора.
Поэтому старый перехват Tab удалён целиком, а не оставлен перед ванильным окном.

Pure `commands/CommandCompletion.suggest(input, cursor, config, profileNames)`
возвращает неизменяемые варианты, UTF-16 диапазон замены целого текущего токена,
контекстный usage и цветовые spans. Небольшая грамматика описывает все команды,
подкоманды, enum, числовые параметры/диапазоны, GLFW-примеры и динамические
параметры выбранной модели. Числовые подсказки — текущие значения.
Tolerant lexer понимает незакрытые кавычки и `\"`/`\\` во время ввода;
вставка profileNames всегда проходит CommandLexer.quote. Исполнение по-прежнему
делает строгий CommandLexer/execute; completion ничего не применяет.
CommandSystem.suggest читает актуальные имена только для save/load/delete,
а complete(input) остаётся compatibility helper поверх того же результата.
Весь пакет commands не импортирует Minecraft/Fabric/LWJGL/Brigadier.

ChatInputSuggestorMixin обрабатывает только ChatScreen и '.' в начале строки.
В refresh HEAD он обнуляет чужой parse, преобразует pure result в Brigadier
Suggestions с точным StringRange и tooltip, затем вызывает ванильный show(false)
при активном окне и включённом AutoSuggestions. Во время completingSuggestions
исходные window/pendingSuggestions сохраняются: повтор Tab и Shift+Tab продолжает
исходный цикл, а не сужает его до уже вставленного значения.
Асинхронный showCommandSuggestions от старого '/' отменяется, если ввод уже '.'.
Другие префиксы и другие экраны проходят оригинальные методы без отмены.

Ванильный provideRenderText дополнен цветными spans для '.', а usage line рисуется
выше popup (или ванильным renderMessages, когда списка нет). Размеры/число строк
берутся у vanilla; длинная строка usage обрезается по ширине. Окно предложений,
его выделение, позиционирование, scroll, narration, tooltip, Tab/Shift+Tab,
стрелки, Esc и клики не переизобретены.

Статическая проверка: компиляция с javac lint, pure completion tests,
полный clean build, javap production JAR и сверка target descriptors.
Не проверено в запущенной игре: фактическое применение mixin, вид/позиция popup,
масштаб интерфейса, реальный ввод/мышь/Tab и совместимость с другими модами чата.
