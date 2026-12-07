# 3.7.5 — локальная проверка перед source freeze

07.12.2026. SOURCE реализован, профильные независимые reviews PASS; готов к
фиксации runtime commit/tree. Это локальный working-tree результат до freeze,
не CI run и не проверка новых APK. Точный commit/tree будет записан после freeze.

| Проверка | Результат / evidence |
|---|---|
| Полный Python discovery | **520/520 PASS**, failures/errors/skipped0. [Исходный JSON](local-python-result.json): wall171.755s; [unittest log](local-python-tests.log):171.527s. Focused runs не прибавляются к520 |
| Весь Navigator Java + D8 | PASS с официальными platform36r02/build-tools36 после финальных CARD/matcher edits. [Compiler log](local-nav-compile.log); classes19.dex SHA256 `ba5a829acd6fa90cdee29a92a07d22c75a1ac6f5fa0795fbeeec468d210c48dc` |
| CARD source | [Independent review](../../tasks/2026-12-07-card-source-review-375.md) PASS:25 методов и3 budget/expiry/capacity replays; baseline defects воспроизведены отдельно |
| Sweep / matcher | [Sweep review/repair](../../tasks/2026-12-07-card-proof-review-375.md), [final matcher review](../../tasks/2026-12-07-pixel-matcher-review-375.md) PASS:6 методов,84positive/84ambiguity cases. В6000 сравнительных случаях все4025 прежних positives сохранены; fullscan≤4/edgechecks≤900 |
| ANCS | [Review](../../tasks/2026-12-07-ancs-review-375.md) PASS,32 независимых portable methods; авторский36 включает18 recovery. Эти пересекающиеся наборы не суммируются |
| Diagnostics | [Review](../../tasks/2026-12-07-diagnostics-review-375.md) PASS:23 JUnit,10млн случайных и160тыс concurrent наблюдений; layout policy прежняя |
| Resource cache | [Review](../../tasks/2026-12-07-startup-review-375.md) PASS:6 actual-Java replays; живые values/views не кэшируются |
| Identity / storage | [Review](../../tasks/2026-12-07-release-review-375.md) PASS; inventory101 owners. Root проверил native API32 и settings48 editors/253 form methods/3017 field labels |

Первый Gradle wrapper `--version` не получил зависимости из-за сетевого доступа
JVM; AndroidJUnit при этой попытке не запускался. Поэтому полный Gradle suite,
новая backup Robolectric regression, Natro APK и signed pair остаются OPEN.
Локальная компиляция Navigator не заменяет их.

Промежуточные замечания и отрицательные воспроизведения сохранены в профильных
checkpoint/review: diagnostic sink до deadline, eviction выбранного source,
fractional gap и opaque-edge ranking; ошибочный ранний synthetic painter также
явно отделён от подтверждённых failures. Новый успех их не стирает.

CI/APK/source publication OPEN; внешняя запись BLOCKED автоматической проверкой
до разрешения конкретного payload. FIELD OPEN: непрерывность обоих экранов,
CPU cost matcher на ECARX, точная native причина reset/mismatch, accepted30+8с
ANCS/native133, полный cold startup, update и restore/powerloss не закрыты.
