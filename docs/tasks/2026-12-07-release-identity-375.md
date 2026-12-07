# Release identity / storage — 3.7.5

До edits: source cb48b48, active release/natro-3.7.5; remote374248074de. Пользователь прямо поручил исправить и публиковать. REL-001…017 полностью прочитаны; COMMON/current/routing и глобальный checkpoint375 применены. SOURCE/TEST/APK/PUBLISH/FIELD раздельны. Backup contract reviewed current374 and370 owner/default policies plus source inventory.

Scope: Natro208021408 / Navigator739564652, previous signed374 pins; packaging358 unchanged, Music8/Helper71 unchanged. Existing native hooks/protocol boundary unchanged; no new settings/defaults/roots. Defaults335…407→408, same408, reject334/409/schema mismatch. Old tests retained.

Checks: release version metadata, exact bridge identity, previous pin, backup migration no mutation on rejection, storage owner diff review, required CI/signature/payload/pair/public readback. Before freeze TEST OPEN; APK/PUBLISH/FIELD OPEN. Automatic external-write review currently blocks public mutation; preparing exact reviewable source first.

Local identity checks29/29PASS. Initial regression failed because375 was still the explicitly unreviewed future version in one old boundary test; moved that sentinel to376 and retained all historical cases. Backup migration408 regression awaits actual Android CI. Three storage owner diffs reviewed; no new settings/roots/defaults/schema.
