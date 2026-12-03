# SprutHub — FIELD3.6.5, 03.12.2026

## Вывод

Сеть и авторизация остаются отдельными источниками задержки. В первом холодном
сеансе3.6.5 ONLINE достигнут за31,630с от первого connect: две DNS ошибки,
затем **25 локально отбракованных proof / 24 restart и compatibility_retry_limit**,
и только четвёртое соединение завершило авторизацию/каталог. В последнем холодном
сеансе ONLINE за11,141с; основной измеренный участок — первый KDF5,742с wall при
1,548с CPU. Это свежие факты3.6.5, а не старые строки3.6.4.

Новая transport диагностика полезна на повторных соединениях, но **теряет ранние
границы первого соединения до чтения настройки debug**. У последнего сеанса нет
ни одной scope=transport записи, хотя обычный журнал сохраняет connect и HTTP101.
Причина подтверждена кодом и порядком событий; исправление этого пробела — конкретный
следующий шаг. Runtime, реестр и настройки при этом исследовании не менялись.

## Источник, область, требования

Вход: приватный каталог `diagnostics-2026-12-03`, manifest3.6.5/code208021398,
session e18-32b2, elapsed66004мс, Android9/SDK28, QUALCOMM KX11. Ссылка `journal.log:N`
или `operations.log:N` ниже означает физическую строку соответствующего входного
файла. Не публикуются endpoint, IP/DNS адреса, credentials, salt/challenge/proof/token
или пользовательские данные. Общие checksum/export/crash выводы ведёт root.
Времена интервалов монотонные; настенные часы в этом отчёте — МСК.
Manifest SHA256: `d9d497c7951d85d88fb884c62959c008379ff40741e784d50046a7b58e7f9e1c`.

Исходники: release/natro-3.6.5 HEAD038d953e2f01df9300e96b307d56e4cebbd3b618,
remote подтверждён root; релизный source dcf17df9e51081f3e5c6fcfbb426a71f507f2726.
Прочитаны AGENTS, COMMON/CURRENT, профильный checkpoint
`docs/tasks/2026-12-02-365-sprut.md` с final CI/PUBLISH, релевантный указатель требований
и FIELD3.6.4. Requirements check PASS24/449, revision2de5e70dcb1ccb29.
Поиск NATRO-031/Sprut/DNS/DIAG-003/004/009: все20 snippets; применимы
S097/S106 (bounded opt-in/privacy/неизвестное), S294 (NATRO-031), S299 (network hint
ускоряет только pending reconnect), S304 (45с/24restarts), S305 (KDF/snapshot
наблюдаемость), S308 (FIELD3.6.4), S309 (состав3.6.5), S310 (выпуск и FIELD OPEN).
S310 прочитан полностью; прежние профильные условия не отменены. Иконки, QNX,
маршрут iPhone и backup в других совпадениях этой Sprut-проверкой не изменяются.

Затронуты NATRO-031, DIAG-003/004/009 и общие REL-007/008/011/014. SOURCE/TEST/APK/PUBLISH
выпуска не пересматриваются; FIELD сетевой причины, latency и полного восстановления
остаётся OPEN. GATE-058/060/061/096 относится к общему выпуску/соседним подсистемам,
этим анализом не закрывается. Новых канонических ID или функциональных решений нет.

## Разделение сеансов

| Сеанс | Версия / источник | connect→HTTP101 | Auth context | connect→ONLINE |
|---|---|---:|---:|---:|
| 6bf8-3a00f | 3.6.5, journal1911; после обновления,18:07:01 | ≈330мс; trace от enqueue319мс | 3288мс;7proof/6restart | Не зафиксирован: каталог только начат |
| 7042-3beb0 | 3.6.5, journal2213;18:07:08 | ≈245мс; trace234мс | 1419мс;2proof/1restart | 2830мс,246устройств |
| e63-395d | 3.6.5, journal3722; coldboot18:10:03 | Сначала2DNS failure; соединение3≈787мс,4≈282мс | auth3:6514мс и limit; auth4:2486мс,4proof/3restart | 31630мс от первой попытки; успешная попытка4711мс |
| e18-32b2 | 3.6.5, journal4974; latest coldboot18:11:19 | 347мс по обычному журналу; подробный trace отсутствует | 7742мс;4proof/3restart | 11141мс,246устройств |

Refs: connect/open/auth/ONLINE — journal1903/1945/2108–2109,
2205/2248/2336–2337/2361–2363,3714/3993/4430/4472/4563–4564/4596–4598,
4965/4968/5185–5186/5219–5221. Незначительная разница1–несколько мс между
вычитанием journal timestamps и внутренним duration обусловлена разными точками
снятия clock/sink; таблица отдельно называет origin. Auth context не начинается
в первом connect: например latest connect→authenticated8392мс, сам auth context7742мс.

У короткого 6bf8 snapshot requested244987мс, отправлены room/accessory/types,
получен только видимый room.list reply245041мс (journal2116–2121). Следующий
процесс начинает connect248098мс (2205). Отсутствие ONLINE в этом ограниченном
куске не доказывает crash либо отказ каталога; авторизация в нём успешна.

Operations сохраняет предыдущие3.6.4: 1998/eb0/ed0 от02.12; e01-33a5
03.12 17:58:57 (operations523), df6-30b6 18:03:18 (619). e01 имеет6connect
попыток520/569/576/583/590/597 без ONLINE в сохранившемся фрагменте; df6
ONLINE49792мс после3попыток616/695/702/736. Это не новые отказы3.6.5.
Старые ed0 reconnect после ONLINE (468–503) тоже относятся к3.6.4.

## DNS, availability и reconnect — e63

| Попытка | Границы журнала | Наблюдение |
|---|---|---|
| 1 | journal3714 connect23182→3891 DNSfailure33214→3892 terminal33215 | connect→DNSfailure10032мс; точный DNS span unknown: dns_ms=-1, start не захвачен |
| 2 | 3932 connect34591;3935–3939 trace | worker2мс от enqueue, DNS0мс (точность мс), terminal6мс от enqueue; failure=dns |
| 3 | 3986 connect37048;3989–3993 trace | worker17мс; DNS545мс/1address; post-DNS observer4мс, continuation→HTTP101211мс; total780мс от enqueue |
| 4 | 4464 connect50101;4467–4472 trace | worker6мс; DNS2мс/1address; observer1мс, continuation→HTTP101255мс; total268мс от enqueue |

После ошибок backoff scheduled/actual:982/1061мс (3900/3931),2244/2313мс
(3957/3985),5363/5541мс после auth limit (4432/4463). Таймеры выполняются;
зависшего reconnect в этих трёх ожиданиях нет. Необходимость отмены активного DNS
по onAvailable из этих данных не доказана и не является текущей политикой.

Все захваченные e63 snapshots показывают default_network_seq1, Wi-Fi mask1,
INTERNET1/VALIDATED1/captive0/configured_dns_count1. Уже в момент первой DNS ошибки
(3891) сеть отмечена validated, available_hint_seq2, age5380мс; последняя hint
получена примерно27834мс. На повторной ошибке и затем успехе эти признаки остаются
теми же (3936–3939/3990–3993). Поэтому VALIDATED/INTERNET не означает успех resolver.
Снимки не доказывают физический Wi-Fi/интернет сбой, конкретный DNS сервер или
смену маршрута; default seq1 — только первая наблюдаемая identity, ранней snapshot
нет. Мгновенная вторая ошибка совместима с negative cache, но **это гипотеза**.

Источник границ: SprutHubController1245–1264 читает только default-network metadata;
1271–1291 ускоряет только pending reconnect при отсутствии client. Новый onAvailable
не отменяет текущий DNS. Нет основания вводить внешний DNS, IPpin или TLS bypass.

После ONLINE e63 получен socket read/connection abort на73887/73998мс
(journal4864–4865), возле завершения boot; после него в другом coldboot новый
сеанс e18 успешен. Причина abort/перезагрузки этими строками не установлена.

## Авторизация: свежий local guard limit

В e63 auth3 выполнены **25 proof attempts и24 fresh_challenge**, все24 записанных
restarts reason=local_parser_guard/same_socket. `proof_answer_send` в этом
диалоге **0**; серверное отклонение подписи не наблюдалось. Последняя proof_ready
на44422мс, complete на44424мс: outcome=compatibility_retry_limit,
auth_age6514мс, remaining38486мс, restarts_remaining0 (journal4429–4431).
Это предел количества попыток, не45с deadline и не ошибка пароля.

Первый локальный reject: journal4042–4043; последняя разрешённая fresh challenge:
4413–4414; параметры последней proof4426 — same_parameters. Source:
SprutHubController642–655 вызывает guard до отправки proof;667–671 резервирует
restart; SprutAuthAttempt58–63 выдаёт RetryLimitException после24restarts.
Predicate SprutHubController747–753 отбраковывает неалфавитно-цифровой первый
символ либо наличие `/`; стандартная Base64/криптография и этот guard не менялись.

Следующий auth4 после backoff завершён с4proof/3restart за2486мс (4475/4563),
затем каталог и ONLINE. Дополнительный цикл стоит backoff5541мс и нового KDF1988мс
wall; новый KDF ожидаем, потому что cache ограничен одним auth dialogue.
Не считать это доказанным дефектом cache: в auth3 один derive, остальные24 key hits.
И не считать25 локальных отказов доказательством неправильного server parser:
на этих25 proof не было отправки/ответа сервера. Повторялся ли фактический challenge,
и какой именно guard branch сработал, текущие metadata не показывают.

## CPU/wall и каталог

| Диалог | Первый derive wall / CPU | Proof / restart | Итог auth |
|---|---:|---:|---|
| 6bf8 auth1 | 2184/988мс (journal2002) | 7/6 | authenticated3288мс |
| 7042 auth1 | 1005/750мс (2292) | 2/1 | authenticated1419мс |
| e63 auth3 | 2912/1017мс (4039) | 25/24 | local limit6514мс |
| e63 auth4 | 1988/884мс (4507) | 4/3 | authenticated2486мс |
| e18 auth1 | **5742/1548мс** (5108) | 4/3 | authenticated7742мс |

Во всех диалогах m65536KiB/t3/p1, первая derive и затем matching key reuse.
Latest wall−thread CPU4194мс не приписывается исключительно алгоритму Argon2.
Кроме того, первая proof ждёт worker515мс (journal5013), sign396мс wall/12мс CPU
(5111). Это основание локализовать contention/планирование/GC, но не доказательство
конкретной причины. Controller603–612 отдельно измеряет queue и Debug.threadCpuTimeNanos;
кеш каталога также ставится на этот background scheduler (1194–1205), но журнал
не доказывает, какая задача занимала эти515мс. Не снижать KDF cost и не расширять
cache lifetime ради формального ускорения.

| Сеанс | Snapshot total | RPC→responses | Worker queue | Parse/events | Cache / registry | Bindings/listener |
|---|---:|---:|---:|---:|---:|---:|
| 7042 | 1004мс | 645 | 1 | 30/1 | 256/66 | 3/0 |
| e63 auth4 | 1641мс | 777 | 0 | 100/2 | 434/317 | 10/1 |
| e18 | 2670мс | 1521 | 1 | 121/6 | 376/632 | 9/4 |

Refs: journal2343/2351–2363,4570/4579–4598,5192/5201–5221. Сохранено246accessories,
cache persisted=true, ONLINE после прежней цепочки. Latest очередь snapshot1мс,
поэтому её нельзя назвать главным тормозом. Наибольшие наблюдённые этапы — получение
ответов1521мс и registry632мс; обычный возврат cache save не является full restore proof.
Последний observations.txt:27 сохраняет complete/outcome=online с age36835мс.

## Корректность и пробел нового transport trace

Повторные e63 trace имеют по5записей, suppressed0/diagnostic_failures0,
network_diagnostic_failures0. Арифметика post-DNS согласована:215=4+211мс у attempt3,
256=1+255мс у attempt4 (journal3993/4472). Здесь новый trace действительно разделяет
DNS и observer overhead; раздельных TCP/TLS spans нет. MAX24events/MAX6samples
не исчерпаны. Ни absence trace, ни нулевые счётчики не доказывают полную историю.

**Доказанный early-gate gap:** e18 connect21705 (4965), HTTP10122052 (4968),
journal enabled22204 (4974). Для e18 scope=transport0. У6bf8 первый DNS_complete
с dns_attempt0/ms−1 появляется после enable (1911/1939);7042 имеет только terminal
(2213/2247). Уe63 первый DNS начался до enable23642 (3722), после включения
появился только конец (3891). Это корректное unknown для утраченого начала,
но недостаточная наблюдаемость именно первой попытки.

Source цепочка, независимо подтверждена вторым read-only review:

- Controller457–460 передаёт `DiagnosticJournal::isEnabled` в trace.
- SprutTransportTrace64/75/124 пропускает ранние этапы;119 ставит terminal=true,
  даже если emit при выключенном gate ничего не сохранил.
- Application71 делает initializeEarly, полноценный initialize96–97 отложен
  до first useful surface (89–97).
- Обычный journal info идёт через record250–252 в bounded RAM recordEarly149–176,
  потому ранние connect/HTTP101 видны; новый trace до sink не доходит.

Это источник потери diagnostic metadata, **не источник сетевой задержки**.
Конкретный следующий fix: различать debug pending/enabled/disabled; сохранять
конечные ранние числовые spans в существующем RAM-пути и выбрасывать при disabled.
Network snapshots оставлять только после подтверждённого opt-in/off-main,
лимиты24/6/fail-open сохранить. Просто удалить gate и начать читать сеть до opt-in
нельзя. Нужны тесты open-before-initialize, DNS-start-before-enable/end-after,
явно disabled (ничего не сохраняется), сохранённый origin и неизменность resolver.

## Что доделывать дальше — приоритет Sprut

1. **Высокий: объяснить local guard exhaustion и лишний auth cycle, сохраняя guard.**
   Уже сейчас безопасна конкретная наблюдаемость guard: заменить bool внутренним
   result с прежним predicate и фиксированными причинами empty/unsafe_prefix/contains_slash/
   both/safe, сохранять bounded counters и факт challenge_changed для декодированного challenge относительно
   предыдущего в текущем диалоге. Не журналировать challenge/proof/их хеши; сравнение
   только в RAM, наружу boolean. Terminal должен показывать причину exhaustion и
   оставшийся time budget. Tests: прежние inputs дают строго те же accept/reject,
   malformed/wire проверки не ослаблены,25/24/45с и cancellation прежние, retry не
   превращается в повтор команды, сырой content не попадает в sink. Это следующий
   безопасный шаг внутри auth guard, **не разрешение снять `/`/prefix защиту**.
   Затем отдельный доказательный compatibility case с актуальным relay/client
   определит функциональное исправление. Увеличение лимита сверх24 либо пересылка
   заведомо guard-rejected proof сейчас не обоснованы. Гипотезы duplicate challenge
   и избыточно строгий guard остаются гипотезами.
2. **Высокий: исправить early-gate пробел transport metadata** указанным выше способом.
   Это уже source-proven дефект полноты, особенно важный для первого DNS после boot.
3. **Средний: локализовать не-CPU задержку cold KDF/worker и registry stage.**
   Факт5742/1548мс, queue515мс и registry632мс есть; очередной raw wall замер без
   workload/CPU корреляции мало полезен. Не ускорять ценой crypto/privacy/ONLINE gates.
4. **Средний: продолжить DNS readiness корреляцию после исправления раннего trace.**
   Уже доказано, что VALIDATED не исключает resolve failure. Конкретный внешний DNS/
   оператор/endpoint defect не установлен; сохранены системный resolver/TLS/routing.

Сравнение FIELD3.6.4: тогда latest53,547с в основном включал три DNS failures40,078с,
успешная попытка4,043с. Теперь e63 всего31,630с, но есть дополнительный local guard
limit; latest11,141с обусловлен в основном auth/KDF и каталогом, сеть доHTTP101347мс.
Разные boot/network/workload условия не позволяют объявить универсальное ускорение
или регрессию версии по этим двум значениям. Три завершённых3.6.5 snapshot ONLINE
и один короткий незавершённый фрагмент — частичное FIELD-доказательство, не полная
приёмка устойчивого SprutHub и не исправление внешней причины.
