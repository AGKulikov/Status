# Natro 3.6.3 / 208021396 — опубликованный выпуск

## Восстановленное доказательство публикации,02.12.2026

GitHub release465139244 опубликован01.12.2026 17:35UTC; tag `natro-v3.6.3`
указывает на runtime `72d8a7d6c77d09aceeddc8c42b55479c297c1891`.
Build46701443089 и publish46704541092 SUCCESS. Полный CI:2533 Android,
339 Python, без ошибок/пропусков. Ниже сохранён текст подготовки на runtime
коммите; его OPEN/«последняя3.6.2» — историческое состояние до выпуска.

Перенесены побайтно существующие отчёты из CIcommit
`3aa51e32b878fdfeb2013724e4f73190c228cc71`: [Natro](release-report.json),
[Navigator](navigator-release-report.json), [проверки](verification-summary.json),
[подпись Natro](signature-verification.txt),
[подпись Navigator](navigator-signature-verification.txt).
Это восстановление выполненных доказательств, не повторная сборка.

Natro SHA256 `a56dae9bf1b16291c9c1ac170d68e0500695a855690528518eeb8df87137512e`;
Navigator SHA256 `db86f0f147acdcfd8a5cf0fc5c25ed004132174d62224f71b39ded4157fe7d36`.
Оба APK подписаны прежним сертификатом. FIELD/физическая установка и работа
проверяются отдельно. [Новые полевые факты](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_3_2026_12_02_RU.md).

## История подготовки

# Natro 3.6.3 / 208021396 — подготовка

Пользователь поручил исправить ANCS и SprutHub и дополнить журналы ANCS,
Navigator и SprutHub. [Состав и критерии](../../tasks/2026-12-01-ancs-nav-sprut-363.md)
записаны до реализации на базе `b71509d74209617c09984750a253c31c251ddfa0`.

SOURCE реализован и проверен локально; публикация точного дерева ожидается.
Локальные проверки: ANCS95 JUnit +8 adapter/process-gate replay, Sprut13,
Navigator15 pure-JVM, packaging9. Полный CI, APK и PUBLISH пока OPEN;
локальные тесты их не заменяют. Последний опубликованный выпуск — 3.6.2.
FIELD, системная причина GATT 133 и внутренний provider-timeout Навигатора
не считаются закрытыми будущей сборкой или дополнительными журналами.

## Планируемая пара

Navigator `30.3.0 Natro 3.6.3` / 739564640 строится на подписанной 3.5.8
с SHA-256 `364e1cd52edf67cf1a735cc589ecfe54db80cccfd8f7a3858485ea489a1ad778`.
AppComponentFactory добавляет ограниченную раннюю диагностику; новый provider
не создаётся, vendor payload и правила запуска/показа сохраняются. Helper 71
остаётся прежним. Состав записан до соответствующих правок; готовность пары
подтверждается только отдельными CI/APK/PUBLISH доказательствами.
