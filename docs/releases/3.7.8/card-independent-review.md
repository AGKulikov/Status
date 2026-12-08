# Независимое source/pipeline review CARD378

Дата: 08.12.2026. База: `79abb89590eadef0f6c0f891e0c505cdfb168b77`.
Область: CARD378-A/B/C и границы producer → observer → sample → main consumer.
Это отдельный review от авторов CARD production. Production-файлы reviewer не менял;
добавлен только `tools/tests/test_turn_equivalent_group_pipeline.py`.

## Результат и границы

**Scoped SOURCE/TEST review PASS** на fingerprints ниже: обязательные исправления
consumer guards рассмотрены, финальные девять integrated cases прошли при
неизменных before/after source/fixture SHA. Известных must-fix в этой проверенной
области не осталось. Это не общий release PASS: полный Android/Python CI, actual APK,
publish и KX11 FIELD проверяются отдельно. Причина всех ambiguous/gap событий
FIELD377 не установлена.

Native-exception guard был обязательным исправлением: failed original setter мог
частично изменить view и оставить cached MapCard прежним. Отдельный integrated
case дал RED при стабильных before/after SHA, затем GREEN на финальном source.
Теперь соответствующий field остаётся unavailable до успешного decoded setter
того же поля; createTexture не снимает poison. Тест подтверждает, что новые pixels90
без успешной команды не оживляют cached100, а успешный setter и новый proof
восстанавливают90. Original exception identity и balanced mutation counters сохранены.

Первый независимый consumer replay воспроизвёл выдачу старой группы после создания
третьего native owner/texture между proof и consume. В receipt сохранены два
записанных до compile source SHA и точная assertion; после-run SHA и полный snapshot
того промежуточного дерева не сохранялись. Поэтому receipt не объявляет полноту
provenance того дерева. Исправление передаёт весь captured candidate universe и
строго сравнивает его перед выдачей, включая новую ревизию прежнего owner.

Дополнительный integrated replay воспроизвёл distance/screensaver ABA: содержимое
изменилось и вернулось к прежнему, а старый proof возобновлял выдачу. Первые два RED
наблюдались без pinned production snapshot; это честно обозначено в receipt и не
считается source-bound RED. Semantic contentRevision теперь меняется только при
реальном изменении содержимого и сохраняется атомарно в Frozen/Texture/history;
возврат значения не восстанавливает старую группу, одинаковый setter не отзывает её.

## Проверенная связка

[Receipt](card-pipeline-local-verification.json): финальный stable-hash прогон всех девяти
cases PASS (2,838с), с real org.json и настоящими StockTurnTextures, StockManeuverCommands,
PrimaryTurnObserver, StockTurnPixelMatcher, PrimaryTurnSample,
ManeuverDestinationVisibility и ReflectMethods. Native фабрика/Android API/буфер
PixelCopy синтетические. Проверены:

- Native factory создаёт двух owners; реальный async observer на PIXELS формирует
  group proof; общий immutable payload доходит до currentCard.
- Самая ранняя native(time,revision) сохраняется, позднее capture не омолаживает
  команду, новый fixed command побеждает старое GPU-содержимое; исходный TTL1500мс.
- Новый competitor/изменённая texture/изменение member после proof до consume
  отклоняют выдачу. Reentrant изменение раннего member при freeze следующего
  отклоняет общий snapshot.
- Distance и screensaver ABA не восстанавливают старый proof; identical setters
  оставляют неизменившееся содержимое допустимым.
- Failed native setter не оставляет старый proof, новые pixels без успешного
  восстановления failed field не возвращают старую команду; успешная команда
  плюс новый pixel proof восстанавливают корректное содержимое.
- Group не создаёт live binding и `forMap()` возвращает null.

Actual NavigatorStatePublisher/IPC/HUD renderer тестом не исполняются. Publisher
проверен source review: main buildSnapshot получает group, а NavigationFrame/map
получает только `turnProof.forMap()`. JSON payload не подменяется выбранным owner.

## Source review

Worker сравнивает position/action/canonical identity, combined/anchor/geometry,
полный native payload и все пиксели. UNKNOWN/непосещённые trials блокируют группу;
положительные предыдущие ревизии того же owner проверяются при первом появлении
конкурирующего owner. Cross-tile aggregation остаётся на PIXELS и использует прежний
общий budget25,165,824/deadline900мс/cancellation. Bitmap loops на main не добавлены.

Consumer валидирует весь candidate universe, каждого живого owner, association,
contentRevision и exact frozen payload. Member monitors берутся в stable order.
Native mutation отмечается до delegate invocation и снимается в finally; epoch
сверяется в конце общего snapshot, поэтому reentrant/concurrent изменение раннего
member не скрывается поздней проверкой другого. Original native exceptions проходят
с прежней причиной: fail-closed invalidation не подменяет throwable, а finally
снимает in-flight marker. Observational failure не меняет original renderer.

Группа отзывает старые window bindings и не выбирает owner для будущих setters.
Single-owner live path сохраняется. Native timing frozen вместе с payload и не
перезаписывается при history/reacquisition. Source-level MAIN-only граница не
объявляется доказательством фактических pixels на машине.

## Независимая performance-проверка

[Whole-observer review](performance/REVIEW.md) рассмотрен отдельно:630/630 fresh
legacy acquisitions и330/330 fresh group proofs, group map-authorized0;
8/8 cancellation configurations PASS. Четыре measured production hashes совпадают
с final pipeline. Стоимость новой работы не скрыта: largest cold group/history
22,378,042 из25,165,824 work units, около31,08MB worker allocation/sequence и134,869ms
worker CPU на этом executor. Это не измерение KX11/main-thread/IPC или peak heap,
не гарантия завершения любого legal scene и не заявление об общем ускорении.
Consumer guards тестируются отдельной реальной связкой выше.

## Финальные reviewed production fingerprints

Компилируемые production файлы в матрице совпадают с финальным9/9 receipt.
NavigatorStatePublisher проверен по исходникам; actual Publisher/IPC execution
не включены в pipeline harness. Предыдущие промежуточные receipts сохранены и не
выдаются за финальные source hashes.

| Файл | SHA-256 |
|---|---|
| `navigator-mod/src/main/java/ru/natro/navigation/PrimaryTurnObserver.java` | `60a61346ed1bf536f574cc0c09608cce5a602adcf7bc8ae6d8a80b0e12d23182` |
| `navigator-mod/src/main/java/ru/natro/navigation/PrimaryTurnSample.java` | `e8973acff8e918304a0fb9e10c15c58b790f6ead416ea0a5879d7093a84d2e26` |
| `navigator-mod/src/main/java/ru/natro/navigation/StockTurnTextures.java` | `cc188cf7a492fe307d67c741dc9bddb7a21d44beba506691e05cf5edbfb4f7f1` |
| `navigator-mod/src/main/java/ru/natro/navigation/StockManeuverCommands.java` | `ef44e7235202b914cec6e048cb0207bca88a6114aa5f09593a09e6c1b50cdb5f` |
| `navigator-mod/src/main/java/ru/natro/navigation/StockTurnPixelMatcher.java` | `29fef7d00357ff594b4c2cbdb1b9183510f9bd2c2c16252d051ab877aa91c0f9` |
| `navigator-mod/src/main/java/ru/natro/navigation/NavigatorStatePublisher.java` | `d3cc04101c95695c4e01b3335c2a4c8c5ca0217109825f358fa576c90f163ac5` |
