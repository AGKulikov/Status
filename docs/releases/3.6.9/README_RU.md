# Natro / Navigator3.6.9 и Music7 — опубликовано04.12.2026

Runtime `327ededa8189f2ef9800d7f7ea83a691c3fc1f09`, tree
`ef8c3c5184a0874973912c89a66089f73ffc48b6`. SOURCE/TEST/APK/PUBLISH PASS;
FIELD OPEN. [Задача](../../tasks/2026-12-04-improvements-369.md),
[отказы368 и исправление прежнего вывода](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_8_2026_12_04_RU.md).

CI47396753156/orchestrator4ad36fcce2fe2bfbdd40217899d237af35573a65:
2755Android/383Python,0failures/errors/skipped;525XML независимо пересчитаны.
Publisher47399414037/b14bde6df091144640c35433bde25f01ae399d8a SUCCESS.
Natro release469567057 published21:39:41MSK, Music469566644 published21:38:50MSK,
оба04.12.2026, теги runtime327ededa. Все3 APK проверены updater readback publisher.

| APK | versionCode | previous |
|---|---|---|
| Natro3.6.9 |208021402|3.6.8/208021401|
| Navigator30.3.0 Natro3.6.9 |739564646|3.6.8/739564645|
| Music7 |24026528|Music6/24026527|

Stable cert6e9855ae…365c75, один signer, v2/v3 и exactAPI28 подпись;
zipalign16KiB, пакеты и SDKmetadata прежние. Native policy/diagnostic hook
restoration, ABI, manifest/payload boundaries и signature-only handoff PASS.
Никаких ключей, proprietary APK или исходных приватных логов в Git.

Доказательства: [CI](ci-run-verification.json), [CI recount](independent-ci-verification.json),
[артефакты](artifact-verification.json), [сводка](verification-summary.json),
[прямые APK проверки](independent-apk-verification.json),
[Natro](release-report.json), [Navigator](navigator-release-report.json),
[Music](music-release-report.json). [Приёмка](acceptance-summary.md), [publisher](publication-run-verification.json),
[публичные APK/updater](publisher-public-channel-verification.json).

Состав: [Natro](release-notes.md), [Navigator](navigator-release-notes.md), [Music](music-release-notes.md).
ANCS recovery и Music grace не считаются доказанным устранением внешних причин;
vendor startup не ускорен; warm install/reconnect, active route, map pixels и
full restore проверяются на магнитоле. Helper71 без правок.

Отдельный root anonymous readback21:44:33MSK04.12 повторно скачал все3 APK:
[публичный канал](public-channel-verification.json). Latest/updater/tag source,
manifest/report/APK SHA, размеры, пакеты, версии и подписи совпали с проверенным
комплектом. Это independentreadback, а не копия publisher отчёта.
