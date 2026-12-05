# Приёмка 3.7.0

SOURCE / TEST / APK / PUBLISH PASS, FIELD OPEN. Runtime `6f799e88`,
CI47509787384: 2808 Android / 396 Python, 0 failures/errors/skips;
publisher47511195606 SUCCESS. Root независимо проверил 531 XML, три архива
Actions и реальные подписанные APK. Отрицательные CI1…4 сохранены в истории.

| Требования / область | Подтверждённый результат | Остаётся открытым |
|---|---|---|
| ANCS-001…015 / NOTIF / DIAG | Остаток ещё закрытого 8-секундного окна наследуется только при той же установке и загрузке. Unknown/expired/new boot/new install сохраняют полное ожидание. Receiver без IPC/storage; один владелец, ATT, teardown, retries и Helper 71 сохранены. | GATE-061/096: задержка и стабильность на KX11 после обновления, системные BLE причины, реальные пиксели уведомления. |
| MUSIC-BOOT-MOD342 / MUSIC-WAVE-DIAG | Первый eligible bind без лишних запросов; повторная проверка deadline после lookup. Исходные fallback, Wi-Fi, configured delay, cancellation, PLAY ownership и cold grace сохранены. Native hooks Music 7 побайтно прежние. | Загрузка провайдера, реальный online результат и звук. Ранний prewarm не включён. |
| NATRO-031 / DIAG | Nice 10→0 только на некэшированном KDF с восстановлением в finally; прежние crypto, TLS, route и command guards. Отдельные queue/wall/CPU измерения. | Ускорение на KX11 и конкретная причина времени вне CPU. |
| NAV-019/020/021 / MAP / CARD | Format3 с CPU/probe, ограниченный sampler с объединением просроченных сроков. Legacy parser и исторические release gates сохранены. Vendor startup hooks восстановимы, ABI проверен. | Внутренняя загрузка около 17 с, активный маршрут/табличка, физические пиксели. Прозрачный readback не равен отсутствию карты. |
| DIAG-001…004/008/009 | Четыре сессии, first64/tail128/milestones64, first READY pinned, первые120с, строка768chars, ≤8 automatic attempts. Generation fence/partial/pending/hash/privacy проверены. Пять writers принимают каталог, созданный соседним потоком, и отвергают настоящий отказ. | Durable clear до подтверждения pending=false и полная история при внезапной гибели процесса не гарантируются; нагрузка KX11 не измерена. |
| Backup / defaults | 335…402→403 и same403; отрицательные версии/схемы, explicit/effective/unknown сохранены. 67 migration tests, 101 storage owner, 10 различных owners просмотрены. Новых roots/settings/defaults/schema нет. | Полное аппаратное восстановление и power-loss матрица. |
| REL / BASE / UPDATE-CENTER349 | Exact source/tree, полный CI, stable single signer/v2/v3/exactAPI28, zipalign, native/payload/ABI и metadata install-over. Три приложения опубликованы и проверены публичным updater readback. | Физическая установка и пользовательская приёмка автомобиля. |

Не добавлено новых canonical IDs, не отменены старые отрицательные FIELD-результаты
и требования. Положительные короткие сеансы 3.6.9 не закрывают recovery ветки;
новые APK сами по себе не являются доказательством исчезновения всех задержек.
