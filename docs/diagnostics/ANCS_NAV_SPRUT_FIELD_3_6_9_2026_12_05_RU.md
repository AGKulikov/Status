# FIELD3.6.9 — 05.12.2026

Источник Natro-diagnostics-1733816072117322248.zip, SHA256
`6dd9b46f95a65b12f0585a35ec834c0cbc98bfb64a9cbe06fa7ef74a1d79d0c5`.
ZIP CRC и SHA всех present channels manifest PASS. Экспорт Natro3.6.9/code208021402,
latest e44-3634, elapsed48730ms; телефонный хвост снят позже, snapshot не атомарен.
ECARX KX11 Android9. Исходные журналы и личные данные в Git не публикуются.

## Версионная граница

d7f — Natro3.6.8; в его начале ещё Music6. Старый OFFLINE applied194104msboot
предшествует verified Music7 APK264885ms. Navigator369 verified352129ms,
Natro369 verified440277ms. apk_verified не доказывает время окончания установки.
Новые процессы4dd9/50b3, затем cold d3a/e44 — Natro369. Исполнение Music7
подтверждено CREATION_RACE_DELAY; Navigator явно module3.6.9/wire_format2.
Сохранённые старые133/ANR/ошибки не приписываются новому выпуску.

## ANCS

| Сеанс369 | CONNECTING→READY | Дополнительный контекст |
|---|---:|---|
| После обновления50b3 |3.163с|READY09:53:27.466MSK, первая попытка|
| Cold d3a |4.429с|READY24.636сboot|
| Cold e44 |4.095с|READY24.821сboot|

После обновления сначала короткий4dd9 без BLE, затем50b3: от первой записи
нового процесса до READY20.451с, от начала устойчивого50b3 —15.722с.
Основная часть этого интервала предшествует CONNECTING; причина всей задержки
по одному журналу не доказана. В новых сеансах нет ненулевого callback status,
errors_total или133. Ветка раннего поиска не была вызвана — все первые попытки
сразу успешны. Это положительный warm результат, не проверка восстановления
при повторном зависании. Уведомления warm50b3 не поступали в доступном образце;
delivery enabled не доказывает их фактическую доставку.

Cold NS→popup submitted1.879/2.030с; pixels_verified=false. APP_NAME очередь55/75мс,
обработка4/3мс, store_lock_wait0. d3a READY→WAIT_RADIO/radio=false перед следующей
загрузкой, инициатор неизвестен. Последние callbacks warm/e44 остаются READY,
errors0, но наблюдение только19.428/26.509с после READY. Старые133: d7f3.6.8
05.12(status40 затем133, восстановление20.121с) и сохранённый4e94 от04.12.
Опорные phone.txt connect/READY852/951,1077/1183,1396/1502; popup1228/1554.

## Музыка

| Cold369 | Native schedule | Effective delay | ONLINE creation | ONLINE applied | PLAYING |
|---|---:|---:|---:|---:|---:|
| d3a |28223мс|10000мс вместо5000|29074мс|29077мс|29218мс|
| e44 |25205мс|9368мс вместо5000|26687мс|26691мс|26089мс|

В обоих случаях реально создана и применена ONLINE-очередь. Дополнительное
ожидание включилось корректно, однако онлайн-результат пришёл через851/1482мс:
он успел бы и в старые5с. Нельзя утверждать, что именно grace устранила прошлый
отказ. e44 PLAYING на602мс раньше ONLINE applied: уже звучащий трек нельзя
автоматически приписать этой очереди. Warm369 новой queue sequence нет.

Автозапуск PLAYING через15.918/11.506с от bootcapture; после фактического PLAY
3.869/4.322с. Настройка3с соблюдена; d3a дополнительно ждал Wi-Fi, e44 начал
подготовку через3.022с. Provider acquisition2.030/1.952с плюс штатная binding/
preparation. Повторных PLAY не обнаружено, attempts включают observe-only.
Старый d7f до обновлений PLAYING спустя176.524с отcapture и OFFLINE затем —
отдельный старый отказ с длительным ожиданием Wi-Fi, не результат Music7.

## SprutHub

| Сеанс | Первое CONNECTING→ONLINE | Устройства |
|---|---:|---:|
| Warm50b3 |3.977с|246|
| Cold d3a |8.226с|246|
| Cold e44 |8.883с|246|

d3a отменил активность исходного DNS на22.760сboot; новый DNS19мс,
ONLINE28.305сboot. Старый DNS завершился ошибкой через20.033с на40.127сboot,
уже после ONLINE нового подключения; это не новый отказ текущего соединения.
e44 DNS54мс, авторизация5.907с; key derivation5.301с wall/1.043с CPU текущего
потока. Разница wall/CPU не устанавливает конкретный источник ожидания.
Повторная auth использует RAM key. d3a auth3.800с/key2.848с/4challenge restarts.

Новая ветка20budget rechecks не срабатывала: wait started/exhausted отсутствуют.
Поэтому ускорение нельзя приписывать именно369fix; обычный DNS retirement
существовал в368. d3a SSLabort43.771с совпадает сradio-off/shutdown/networklost
44.131с перед следующим boot — отдельная спонтанная неисправность не доказана.

## Навигатор, карты и общие ошибки

Warm dispatch→WINDOWED3.654с, trustedendpoint4.402с.
Cold WINDOWED17.211/16.573с, endpoint17.633/17.037с. Холодный старт остаётся долгим;
разница относительно прежних~16с сама по себе не доказывает новую регрессию.
Application4.800/4.172с, MapActivity create5.401/7.571с; native init1.521/1.573с
вложен вApplication, нельзя складывать вложенные времена.

Формат2/module3.6.9 принят: latestcaptured21/rejected0. Оба cold ROUTE_INACTIVE,
поэтому активная синяя табличка не испытана. HUD/cluster frames90/81 к46–47сboot
подтверждают обновления буферов, не физические пиксели. transparent_readback_unverified
и physical_contentunknown не доказывают пустую карту. Cluster cards0 — конфигурация,
не доказанный новый дефект. Warm optimistic confirmation expired предшествует
успешному WINDOWED, а не окончательному отказу.

Новых Natro crash/ANR не обнаружено: последние ANR02.12, crash13.10. Событие
перезапуска ecarx.xsf.inputservice после обновления — external_process_lifecycle,
не падение Natro; причина не установлена. Writer безdrops/errors, исправлены
оборванные хвосты1443байт (journal) и1166байт(phone). Phone ограничен1600строками,
foreign live tail не запрошен. Отсутствие записи вне этих границ не доказательство.

## Вывод и следующий шаг

FIELD PARTIAL: warm ANCS подключился без перезагрузки, дваcoldONLINE Music,
триSprutONLINE и корректнаяNavдиагностика. Полная стабильность, повторное
silent/133 recovery и занятыйDNSbudget не испытаны. Активный маршрут/пиксели OPEN.
Приоритет дальнейшего исследования: время до началаBLE после обновления,
provider/native media preparation, Sprut keywallwait и vendor coldstartup.
Runtime/APK не менялись; новый выпуск не создавался.
