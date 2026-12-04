# Кандидат Natro / Navigator3.6.9 и Music7

[Задача и требования](../../tasks/2026-12-04-improvements-369.md),
[FIELD3.6.8 и исправление вывода об ANCS](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_8_2026_12_04_RU.md).

SOURCE review и профильные тесты выполняются. Полный TEST/APK/PUBLISH OPEN,
опубликованным выпуском остаётся3.6.8. Это не готовый APK.

Номера: Natro208021402, Navigator739564646, Music24026528. Stable signature,
пакеты и пользовательские данные сохраняются; previous368/Music6, Helper71 без правок.
Состав: [Natro](release-notes.md), [Navigator](navigator-release-notes.md), [Music](music-release-notes.md).
FIELD post-update BLE, online recovery, active route, vendor cold-start и full restore OPEN.

## Проверенный кандидат

Runtime327ededa8189f2ef9800d7f7ea83a691c3fc1f09, exact treeef8c3c5184a0874973912c89a66089f73ffc48b6. CI47396753156/orchestrator4ad36fcce2fe2bfbdd40217899d237af35573a65:2755Android/383Python,0failures/errors/skips. Native restoration/ABI, compiled Navigator identity, stable single signer/v2/v3/API28, zipalign16KiB, install-over actual368/Music6 and three signature handoff reproductions PASS. Root independently recounted525XML suites and verified all3signed APKs. SOURCE/TEST/APK PASS; publisher authorized after review, PUBLISH not yet completed. FIELD remains OPEN.
