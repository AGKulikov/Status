# Проверка публичного исходного архива 3.7.7

`check_public_source.py` не выполняет сетевых запросов и не распаковывает архив.
Он предназначен для уже анонимно скачанного asset после публикации, до перемещения
release branch на следующий documentation-only commit.

Фиксированы SOURCE `7adf411583b4d0a9244364d88d84e0ac46ca33f3`, tree
`624969380da021be16a335a50dde03d86cc8850f`, branch `release/natro-3.7.7`, tag
`natro-v3.7.7`, prefix `Natro-3.7.7-source/`. Допустим asset
`Natro-3.7.7-source.tar.gz` или `Natro-3.7.7-source.zip` с точным public release URL.

В output directory нужны архив и `public-source-metadata.json` из свежих release,
tag и branch API snapshots. Структура сохраняет прежние376 поля и добавляет
branch и фактический anonymous-download receipt:

```json
{
  "releaseId": 123,
  "publishedAt": "ACTUAL_PUBLIC_RELEASE_TIMESTAMP",
  "tag": "natro-v3.7.7",
  "target": "7adf411583b4d0a9244364d88d84e0ac46ca33f3",
  "draft": false,
  "prerelease": false,
  "tagObject": {"type": "commit", "sha": "7adf411583b4d0a9244364d88d84e0ac46ca33f3"},
  "branch": "release/natro-3.7.7",
  "branchObject": {"type": "commit", "sha": "7adf411583b4d0a9244364d88d84e0ac46ca33f3"},
  "asset": {
    "id": 456,
    "name": "Natro-3.7.7-source.tar.gz",
    "size": 12345,
    "digest": "sha256:ACTUAL_HEX_DIGEST",
    "url": "https://github.com/AGKulikov/Status/releases/download/natro-v3.7.7/Natro-3.7.7-source.tar.gz"
  },
  "anonymousDownload": {
    "url": "https://github.com/AGKulikov/Status/releases/download/natro-v3.7.7/Natro-3.7.7-source.tar.gz",
    "httpStatus": 200,
    "sha256": "ACTUAL_HEX_DIGEST",
    "bytes": 12345,
    "authorizationSent": false,
    "cookiesSent": false
  }
}
```

Числа123/456/12345 и timestamp/digest placeholders — пример схемы, не evidence.
Receipt заполняет downloader по реальному запросу без Authorization и Cookies.
Не записывать signed redirect URLs. `anonymousPublicDownload` в результате
опирается на этот отдельно полученный receipt, а не на сетевую операцию verifier.

```sh
python check_public_source.py \
  --checkout /path/to/checkout \
  --output-directory /path/to/download \
  --expected-release-id ACTUAL_RELEASE_ID \
  --expected-asset-id ACTUAL_ASSET_ID \
  --expected-sha256 ACTUAL_HEX_DIGEST
```

Проверка сопоставляет все Git blob bytes, paths и режимы файлов, не только число
файлов. Дополнительно проверяются digest/size, точный tag/branch, duplicate paths, ZIP NUL aliases,
traversal, root, лишние директории, special permissions/types, hardlinks,
symlink escape, известные запрещённые binary extensions и ограниченный набор
высокоуверенных secret patterns. Для Git ZIP стандартные DOS defaults принимаются
только как обычный неисполняемый файл или директория; executable/symlink требуют
Unix metadata. Execute bits должны быть canonical0/111 и соответствовать Git mode.

`test_check_public_source.py` содержит7synthetic tests для обоих форматов,
положительных и отрицательных safety/metadata controls. Отдельный
`source-verifier-local-smoke.json` описывает сопоставление локально созданных Git
архивов обоих форматов. Это подготовительная проверка helper, а не публичного asset.
Настоящий результат появится в `source-publication-verification.json` только после
получения опубликованного asset и реального metadata/receipt.

Pattern scan не является полным аудитом секретов/лицензий; FIELD/KX11 не проверяется.
Frozen source377 содержит0symlinks. Лексическая проверка ссылок не заявляется
универсальным анализом цепочек symlinks для будущих других деревьев.
