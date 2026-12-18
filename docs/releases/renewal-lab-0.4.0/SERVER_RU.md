# Подключение личного источника для 0.4.0

Вариант для собственного доверенного Linux-узла с systemd. В автомобиле нужен маршрут к нему по закрытой сети. Если доступны только магнитола и iPhone, выбирайте «Локальный обмен». Тогда новый файл нужно получать отдельно.

## Подготовка

1. Проверьте [что делает экспортёр и где хранится пароль](../../../labs/renewal/provider/altkeeper/README.md). Вход выполняет владелец локально. Для самостоятельного режима AltKeeper нужен доступ к паролю. Если такой вариант неприемлем, остановитесь до ввода данных. Защищайте состояние Anisette, ключ источника и файл учётной записи. Не присылайте эти данные. Не используйте чужой сервис выдачи.
2. Возьмите каталог [provider](../../../labs/renewal/provider/README.md) из исходной версии 0.4.0 целиком. Для шаблона службы он расположен в /opt/natro/provider, бинарник в /opt/natro/natro-profile. Установите исходники и программу от root без возможности записи пользователем службы. Для бинарника нужны права исполнения пользователем natro-lab, например root:natro-lab и 0750. Для сборки и локальных проверок достаточно обычного пользователя.

```bash
cd /opt/natro/provider
python3 -B -W error test_serve.py -v
cd altkeeper
python3 -B -W error test_export.py -v
python3 -B build.py --out "$HOME/natro-profile"
```

3. Для [шаблона systemd](natro-source.service) заведите отдельного пользователя natro-lab. Подготовьте зашифрованный том в /mnt/natro-private и создайте на нём source.key по инструкции сервиса, от имени natro-lab. В него же поместите state от уже авторизованного локального AltKeeper. У каталога state должны быть права 0700, у файлов 0600 и владелец natro-lab. Для account.json используйте LoadCredentialEncrypted, как в инструкции экспортёра. У службы должен получиться файл /etc/credstore.encrypted/natro.cred. При работе расшифрованный файл доступен локальному пользователю службы во временном каталоге. Убедитесь, что /run находится в tmpfs и подкачка защищена.
4. В /etc/natro-lab/target.conf задайте только два значения. Пример ниже вымышленный, замените оба значения на точные данные установленного Natro Test. Если идентификатор без суффикса, не добавляйте его.

```ini
TEAM=ABCDE12345
BUNDLE=ru.natro.installtest.ABCDE12345
```

5. Проверьте пути и версию systemd. Поместите шаблон в /etc/systemd/system. Команды ниже запускать локально с правами администратора после проверки параметров и доступа. Служба слушает только 127.0.0.1. Запуск сам по себе не запрашивает профиль.

```bash
systemd-analyze verify /etc/systemd/system/natro-source.service
systemctl daemon-reload
systemctl enable --now natro-source.service
systemctl is-active natro-source.service
```

## Соединение с магнитолой

На своём HTTPS-сервере с сертификатом, которому уже доверяет эта магнитола, разрешите только нужный маршрут внутри защищённой сети. Не публикуйте сервис в интернете. Конфигурация зависит от вашей сети. Для nginx пример внутри уже ограниченного блока server приведён ниже. Проверяйте его через nginx -t перед применением. Внешнее соединение требует штатной проверки имени и цепочки сертификатов, перенаправления и HTTP недопустимы.

```nginx
location = /v1/natro-test {
    access_log off;
    if ($request_method != POST) { return 405; }
    if ($args != "") { return 400; }
    if ($http_content_length != "0") { return 400; }
    proxy_http_version 1.1;
    proxy_pass_request_headers off;
    proxy_pass_request_body off;
    proxy_set_header Host localhost;
    proxy_set_header Content-Length 0;
    proxy_set_header Authorization $http_authorization;
    proxy_set_header Connection close;
    proxy_cache off;
    proxy_buffering off;
    proxy_next_upstream off;
    proxy_read_timeout 49s;
    gzip off;
    proxy_pass http://127.0.0.1:8765;
}
```

С магнитолы должен быть доступен домен по HTTPS на порту 443 при работающем режиме модема. В Lab вводятся имя хоста и 32-значный ключ источника. Режим можно отключить на экране Lab без Wi-Fi. Для отзыва ключа на сервере остановите службу, создайте другой ключ и снова настройте Lab. Для полного прекращения работы отключите режим на магнитоле и выполните на узле `systemctl disable --now natro-source.service`.

Синтаксис шаблона проверен с systemd 257. Конкретная сеть, монтирование, обратный прокси и вход владельца в Apple здесь не проверялись. Для сквозного теста протокола в репозитории применяется временный HTTPS-сервер на loopback и синтетический профиль.
