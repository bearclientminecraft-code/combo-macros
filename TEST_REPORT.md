# Проверка BlossomAura 1.2.0

16 декабря 2026. Отдельная worker-машина: 4 vCPU / 16 ГБ RAM;
Zulu JDK 21.0.6, Gradle 9.2.1, fabric-loom 1.14.10, Minecraft 1.21.11,
Yarn 1.21.11+build.6, Loader 0.20.1, Fabric API 0.141.7+1.21.11.

## Итог: BUILD SUCCESSFUL
**167 JUnit запусков: 0 failures, 0 errors, 0 skipped.**

| Набор | Cases |
|---|---:|
| CombatAndContinuityTest | 34 |
| CommandCompletionTest | 47 |
| CommandSystemTest | 4 |
| JitterRegressionTest | 2 |
| LaboratoryTest | 80 |

До изменений исходные CommandSystemTest 1.1 прошли 4/4.
После изменений targeted suite: 85/85; полный clean build: 167/167.
Все 120 прежних тестов сохранены, добавлены 47 completion cases.

```sh
./gradlew test --tests dev.blossom.aura.CommandCompletionTest \
  --tests dev.blossom.aura.CommandSystemTest \
  --tests dev.blossom.aura.CombatAndContinuityTest --warning-mode all
./gradlew clean build --warning-mode all
```
Полная сборка выполнила все 10 задач, включая remapJar/remapSourcesJar.
Javac 21 выполняет type-check и `-Xlint:all -Xlint:-processing`, без warnings
в clean build. Отдельных lint/typechecker-плагинов нет.
Изменённая Java отформатирована google-java-format 1.24.0.

## Что изменилось
| До (1.1) | После (1.2) |
|---|---|
| Скрытые варианты только по Tab в ChatScreenMixin | Suggestions в native ChatInputSuggestor, popup при вводе '.' |
| Полные строки, completion только в конце | Токен/диапазон у курсора, правый остаток строки сохраняется |
| Без usage/подсветки | Usage с диапазонами, цветные аргументы, подсветка ошибок |
| Собственный цикл Tab | Ванильные окно, narration, tooltip, Tab/Shift+Tab, ↑/↓, клик/scroll/Esc |

Новый чистый CommandCompletion не зависит от Minecraft, Fabric, LWJGL или
Brigadier; адаптер только превращает его результат в native Suggestions.
Обычный чат, '/' и другие экраны не перехватываются. Старый ChatScreenMixin
удалён из исходников и production JAR, так что он не съедает Tab перед окном.
Автоматическое открытие учитывает настройку AutoSuggestions; Tab открывает
список вручную. При acceptance сохраняются исходные window/results для
повторного цикла Tab; старый async slash callback не обрабатывает '.' как '/'.

## Что покрывают 47 новых cases
- Все 16 команд после '.', регистр, точный диапазон замены и отсутствие двойной точки.
- Подкоманды, параметры, режимы, bool/enum, бинд-примеры, текущие числовые значения.
- Yaw/Pitch всех пяти алгоритмов, динамические ModelSpec keys/диапазоны;
  правильный регистр параметров совпадает с AxisSettings.set.
- Актуальные имена после save/delete; quote/escape/Unicode и незакрытая строка.
- Вставка в середине, правый остаток, пробелы/табуляция, UTF-16 offsets.
- Usage без вариантов, неизвестные/лишние аргументы, неверные/неполные числа,
  точный signed long seed, immutable results и отсутствие мутаций конфигурации.
- '/' и обычный чат не дают локальных результатов. Прежний architecture test
  продолжает запрещать игровые импорты во всём pure core.

## Проверка реальных классов и remap
Прочитаны декомпилированные ChatScreen, ChatInputSuggestor, TextFieldWidget
из реальной 1.21.11. В Yarn используется **ChatInputSuggestor**, не CommandSuggestor.
Проверено, что ChatScreen уже делегирует этому объекту render/keyboard/mouse,
а TextFieldWidget вызывает refresh listener и при перемещении курсора.

Production target: `ChatInputSuggestor → net/minecraft/class_4717` (official `gjh`).
Через javap и classfile matcher сверены 13 @Shadow fields, show(Z)V и четыре
injection selector с дескрипторами настоящего Minecraft classfile после remap:

| Named | Production selector |
|---|---|
| refresh | `method_23934()V` |
| showCommandSuggestions | `method_23937()V` |
| provideRenderText | `method_23931(Ljava/lang/String;I)Lnet/minecraft/class_5481;` |
| render | `method_23923(Lnet/minecraft/class_332;II)V` |

Регистрация mixin и fabric.mod.json version=1.2.0 присутствуют в JAR.
Полный вывод: `build/mixin-descriptor-verification.txt`,
`build/mixin-remapped-javap.txt`. Это статическая проверка, не live Mixin test.

## Артефакты
JAR: `build/libs/blossomaura-1.2.0.jar` (115966 байт).
SHA-256: `91c74f2fbc705a40a7bae0eeff4277d75d8be9be08363d6e2e0d76d14c255a39`.
Source JAR и SHA256SUMS находятся рядом.
Логи: `build/baseline-1.1-tests.log`, `build/targeted-tests.log`,
`build/build-verification.log`.
HTML: `build/reports/tests/test/index.html`; XML: `build/test-results/test/`.

## НЕ runtime-tested / ручная приёмка
**Игра не запускалась. Нет игровых Before/After screenshots.**
Не проверены живое применение Mixin, внешний вид/координаты/масштаб popup,
реальные Tab/Shift+Tab/стрелки/мышь/scroll/Esc, narration и совместимость с
другими модами чата. Старые ограничения проверки атак/критов/silent, GUI/HUD
и серверной обработки остаются (см. DESIGN §8 и README).

В тестовом мире Fabric 1.21.11:
1. Оставить в mods только новый JAR, проверить latest.log на Mixin errors.
2. Ввести '.' и '.com': список появляется сразу и сужается. ↑/↓ + Tab,
   повторный Tab/Shift+Tab, клик, scroll и Esc работают как в '/'.
3. Пройти '.combat weapon ', '.crit autojump ', '.multipoint distribution '.
   Проверить usage line, tooltip и красное выделение неверного аргумента.
4. Переключить пять моделей, проверить '.yaw ' / '.pitch ' и текущие значения.
5. Сохранить профиль с пробелом/кавычкой, проверить load/delete completion,
   незакрытую кавычку, вставку у курсора в середине строки.
6. Проверить обычный чат, '/help' и '/give', настройки AutoSuggestions on/off,
   историю сообщений, узкое окно и разные GUI scale; затем другие моды отдельно.


## 1.2.3 follow-up

- Fixed `AimPointResolver.offsetXZ`: the selected multipoint's X/Z are now retained, with the configured bounded offset applied around that selected point.
- Added graceful return-anchor handling when Aura is disabled.
- Moved GCD quantization after the final speed cap and constrained quantized steps to that cap.
- Added `.export "name"`, separate export directory, and export-name completion.
- Java 21 dependency-free core compile and 5,000-step smoke test passed. Full Gradle/JUnit/Fabric build remains unverified because Gradle distribution download failed due DNS/network unavailability.
