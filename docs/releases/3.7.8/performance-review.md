# Независимый review измерений CARD 3.7.8

2026-12-08. **PASS для проверки методики, исходников и записанных результатов
этого синтетического корпуса.** Общая производительность автомобиля,
потребление памяти, GC и FIELD этим результатом не принимаются.

Проверены [runner, результаты и ограничения](performance/README.md),
[отчёт измерений](performance/REVIEW.md), четыре фактических production-класса
и frozen fixture из runtime 3.7.7
`7adf411583b4d0a9244364d88d84e0ac46ca33f3`. Независимый
[read-only audit](performance-review.py) повторно вычислил исходные и effective
fixture hashes, baseline/current source hashes, hashes runner/probes и выбранных
receipts. [Результат аудита](performance-review.json) содержит точные входы и
расчёты. Java, timed scenarios и тяжёлые тесты проверяющий не запускал.

## Сопоставимость и результаты

Во всех вариантах одинаковая исходная JAVA-фикстура 3.7.7; единственная обычная
совместимость — добавленное поле `Texture.card`. Для cancellation отдельно
проверена ровно заявленная замена `SystemClock` на монотонные часы. Полные
`PrimaryTurnObserver`, `PrimaryTurnSample`, `StockTurnPixelMatcher` и
`ReflectMethods` берутся из своего варианта, без подмены baseline-классов.
Реальные `StockTurnTextures`, Publisher, native PixelCopy и consumer в эти четыре
класса не входят: они требуют отдельной проверки.

Первый baseline пересекался с другим заданием. Точная граница сценариев не была
записана, поэтому все 32 сценария повторены двумя сегментами 15+17. Выбор строк
проверен по `merge-provenance.json`; первоначальные строки не участвуют в
сравнении времени и allocations. Сообщение владельца о свободном CPU-окне
учтено как описание проведения измерения, а не как доказательство из timestamps
receipts. Одиночный парный прогон не даёт статистической гарантии.

В обоих вариантах сохранены 630/630 fresh unique результатов в 21 прежнем
сценарии, с совершенно одинаковыми work units. Ещё 330/330 попыток в 11 новых
сценариях 3.7.8 дают fresh group proof; в baseline эти последовательности дают
0 fresh proof. Retained-only результатов нет. Ни один group sample не разрешает
map artwork. Work metadata читается из фактически захваченного `ObservedScene`,
поэтому отказ baseline и очистка `precedingProjection` не превращают стоимость
отказа в ноль. Все CPU/allocation deltas положительны; дополнительный JVM probe
подтверждает доступность и включённое состояние счётчиков.

## Стоимость новой возможности

Ранний отказ 3.7.7 после второго положительного owner выполняет меньше работы,
чем завершение полного доказательства группы. В тяжёлом cold group/history
сценарии текущий вариант расходует **134.869 мс worker CPU и 31.085 MB выделенных
байтов на последовательность**; quiet baseline останавливается с отсутствующим
proof при 31.274 мс и 8.395 MB. Дополнительную стоимость нельзя описывать как
отсутствие роста CPU или allocations.

Для контекста ниже сравниваются групповые и прежние unique сценарии внутри
одного текущего варианта 3.7.8. Геометрия и режим движения сопоставимы, но
идентичность/различие текстур и успешные пути алгоритма разные. Это показывает
диапазон уже измеренной работы, а не доказывает ускорение одной операции.

| Group / прежний unique сценарий | CPU group / unique, мс | Отношение CPU | Отношение allocations |
| --- | ---: | ---: | ---: |
| group64 / stationary64 | 0.855 / 0.757 | 1.131 | 1.011 |
| movinggroup64 / moving64 | 15.957 / 16.168 | 0.987 | 1.007 |
| twosegmentgroup64 / twosegment64 | 31.117 / 26.498 | 1.174 | 0.990 |
| coldtwosegmentgroup64 / coldtwosegment64 | 32.900 / 30.789 | 1.069 | 0.991 |
| coldlargegroup8history / coldlarge8history | 134.869 / 187.804 | 0.718 | 1.000021 |
| largegroup8history / large8history | 83.340 / 141.192 | 0.590 | 1.000339 |

Максимум нового cold group/history — **22 378 042 из 25 165 824 work units**.
Остаток — **2 787 782 units, 11.078%** прежнего лимита. Тяжёлый прежний unique
сценарий текущего варианта использует 22 302 851 units, 187.804 мс worker CPU
и 31.084 MB allocations; добавка group work составляет 75 191 units, около
0.337%. Счётчик allocations показывает суммарные выделения, а не retained/peak
heap. Из этих чисел нельзя вывести допустимую нагрузку на Android GC.

CPU и allocations охватывают только `NatroTurnArtwork`, включая обе captures
dual-segment последовательности. Work/trial metadata относится к последней
capture. Main/UI, hooks, IPC, реальные native copies и общий процесс сюда не
входят. Wall timing содержит подготовку синтетического изображения и polling,
поэтому не является измерением UI latency.

## Ограничения и gates

Source review подтверждает прежние 64 trials, 512 KiPixel readback, общий
25 165 824-unit budget, один worker, 900 мс cooperative deadline и 1500 мс
freshness. Новое полное сравнение пикселей списывает работу из общего budget;
строковое сравнение предварительно резервирует длину. Пределы, разрешение,
настроенный FPS, AA и частота данных ради этих результатов не снижались.

Восемь cancellation конфигураций закрывают обе версии, deadline/generation
и unique/eight-owner setup. После возврата заблокированного `getPixels` capture
освобождается, proof отсутствует, work остаётся ровно 12 432 units. При deadline
прошло не менее 950 мс, main timeout намеренно не исполнялся и generation не
менялась. Это проверяет cooperative stop после raster call, но не hard preemption
и не отдельное прерывание посередине нового `sameContent` loop.

Проверены применимые строки NATRO-023/GATE-075 и обновлённый
`S346@a0dc743ca246405a` после `requirements.py check` — 24 модуля,
449 canonical rows. Для данного корпуса не найдено нового нарушения work cap,
freshness или map exclusion, которое само по себе блокирует выпуск. Это условный
вывод только об исследованной части: остальные source/consumer/regression,
exact CI, APK и publication gates должны быть закрыты независимо.

GATE-075 и физические NAV/CARD gates остаются OPEN: нужны реальные process/thread
CPU, GC, frame pacing, качество, скорость и непрерывность на KX11. Не заявляются
снижение CPU, отсутствие регрессии, завершение каждой допустимой сцены или
предельные задержки на машине. При исчерпании budget результат должен оставаться
UNKNOWN. Число измерительных итераций и cancellation конфигураций не добавляется
к числу unit-тестов или полного CI.

Итоговый consumer exception-path fix не меняет четыре измеренных класса;
повторный hash audit это подтвердил. Его поведение и производительность реального
upstream/downstream пути данным benchmark не доказываются. Если любой из четырёх
классов изменится до freeze, соответствующие результаты необходимо переснять;
read-only audit откажется принимать несовпадающие hashes.

Воспроизведение только независимого аудита, без запуска JVM:

```sh
python docs/releases/3.7.8/performance-review.py --repo . --output /tmp/natro378-performance-review.json
```
