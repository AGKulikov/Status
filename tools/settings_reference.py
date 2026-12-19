#!/usr/bin/env python3
"""Rebuild the human-readable Natro menu from its compiled catalog and Android sources."""
import argparse
from collections import defaultdict
import html
import json
from pathlib import Path
import re
import subprocess
import tempfile
import xml.etree.ElementTree as ET

import generate_settings_search

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / 'app/src/main'
BASE = 'dezz.status.widget.'
CATALOG = MAIN / 'java/dezz/status/widget/settings/SettingsDestinationCatalog.java'
OUTPUT = ROOT / 'docs/settings/SETTINGS_RU.md'
# These activities either display the UI itself or are system hand-offs, never settings pages.
NON_MENU = {'SettingsHubActivity', 'LauncherActivity', 'LauncherLayoutEditorActivity', 'PassengerLauncherActivity',
            'instrument.InstrumentPanelActivity', 'launcher.AppUninstallProxyActivity',
            'servicemode.LauncherTrampolineActivity', 'media.ButtonPromptActivity'}
# Context-required screens cannot be opened with a generic Intent from the catalog.
CHILDREN = {
    'YandexDiskConnectActivity': ('file_manager', 'Подключение Яндекс Диска'),
    'YandexDiskLoginActivity': ('file_manager', 'Яндекс Диск → Вход через браузер'),
    'AppSelectionActivity': ('status_widget', 'Где скрывать строку или индикатор'),
    'PhoneNotificationLayoutEditorActivity': ('automation_phone_notifications', 'Вид уведомления'),
    'VisualBrickEditorActivity': ('status_smart_elements', 'Вид и данные индикатора'),
}
ROUTES = {'addMqtt':'Новая плитка MQTT', 'tileCard':'Плитка выбранного окна', 'addCallPermission':'Доступ к звонкам',
          'addBrightnessPermission':'Разрешение на изменение яркости', 'addActionColumns':'Кнопки шторки',
          'buildControls':'Параметры блока шторки', 'renderEditor':'Выбранный маршрут', 'buildEditorScreen':'Выбранное окно',
          'showApplicationPicker':'Выбор приложения', '': 'На экране и в его элементах', 'editMapSurface': 'Карта',
          'editMapPerformance': 'Карта и её производительность', 'editSelected': 'Выбранный элемент',
          'showEditor': 'Редактор', 'editNavigatorIntegration': 'Карта и окно Навигатора',
          'editGlobalOptions': 'Общие параметры', 'editHorizontalGroup': 'Группа по горизонтали',
          'editElement': 'Элемент', 'editBackdrop': 'Подложка', 'editStockHudControls': 'Штатный HUD',
          'editAppearance': 'Оформление', 'editItem': 'Выбранный объект',
          'editStockElements': 'Штатные элементы', 'editBackground': 'Фон',
          'editHudRoadEvents': 'Дорожные события',
          'editInformationAppearance': 'Информационная кнопка', 'showInformationGroupSettings': 'Горизонтальный ряд',
          'chooseInformationGroup': 'Объединение в ряд', 'editColors': 'Цвета кнопки'}
# Execute the same pure-Java catalog the app uses. No second copy of its groups or sorting rules.
DUMP = r"""
import dezz.status.widget.settings.SettingsDestinationCatalog;
import dezz.status.widget.settings.SettingsDestinationCatalog.*;
class DumpMenu {
    static void out(String... cells) {
        for (String cell : cells) if (cell.contains("\t") || cell.contains("\n"))
            throw new IllegalArgumentException("Multiline menu entry");
        System.out.println(String.join("\t", cells));
    }
    static void entry(String kind, Destination d) {
        out(kind,d.group.id,d.id,d.title,d.subtitle,d.isActivity()?d.activityClassName:d.action,d.variant(),d.section);
    }
    public static void main(String[] args) throws Exception {
        for (Group g: Group.values()) {
            out("group",g.id,g.title,g.subtitle);
            for (Destination d: SettingsDestinationCatalog.forGroup(g)) entry("item",d);
        }
        for (Destination d: SettingsDestinationCatalog.contextual()) entry("linked", d);
    }
}
"""


def catalog():
    with tempfile.TemporaryDirectory() as tmp:
        files = [str(CATALOG)]
        for name in ('Nullable', 'NonNull'):
            file = Path(tmp, name+'.java')
            file.write_text(f'package androidx.annotation; public @interface {name} {{}}')
            files.append(str(file))
        dump = Path(tmp, 'DumpMenu.java')
        dump.write_text(DUMP)
        subprocess.run(['javac', '-J-XX:-UsePerfData', '-encoding', 'UTF-8', '-d', tmp, *files, str(dump)], check=True)
        result = subprocess.run(['java', '-XX:-UsePerfData', '-Dfile.encoding=UTF-8', '-cp', tmp, 'DumpMenu'],
                                stdout=subprocess.PIPE, encoding='utf-8', check=True)
    return [row.split('\t') for row in result.stdout.splitlines()]


def manifest():
    names = set()
    for element in ET.parse(MAIN / 'AndroidManifest.xml').findall('.//activity'):
        name = element.attrib['{http://schemas.android.com/apk/res/android}name']
        names.add(BASE[:-1]+name if name.startswith('.') else name)
    return names


def source(name):
    return MAIN / 'java' / (name.replace('.', '/')+'.java')


def validate(rows, declared, search):
    groups, ids, targets, titles, modes = {}, set(), set(), set(), set()
    for kind, *cells in rows:
        if kind == 'group':
            group, title, summary = cells
            if group in groups:
                raise ValueError('Duplicate group '+group)
            groups[group] = (title, summary)
            continue
        group, uid, title, _, target = cells[:5]
        variant = cells[5] if len(cells) > 5 else ''
        if variant and variant != uid:
            raise ValueError('Unknown screen variant '+variant)
        if group not in groups or uid in ids or (target, variant) in modes or (group, title) in titles:
            raise ValueError('Unknown section or duplicate menu entry '+uid)
        if not target.startswith('action.') and (target not in declared or not source(target).exists()):
            raise ValueError('Missing activity '+target)
        modes.add((target, variant))
        ids.add(uid)
        targets.add(target)
        titles.add((group, title))
    if not groups or set(groups) != {r[1] for r in rows if r[0] == 'item'}:
        raise ValueError('Empty settings category')
    for activity, (owner, _) in CHILDREN.items():
        if BASE+activity not in declared or owner not in ids or not source(BASE+activity).is_file():
            raise ValueError('Broken child path '+activity)
    for entry in search:
        if entry['activity'] not in declared:
            raise ValueError('Unknown search destination '+entry['activity'])
        if entry.get('variant') and (entry['activity'], entry['variant']) not in modes:
            raise ValueError('Unknown search variant '+entry['variant'])
    pending = declared - targets - {BASE+n for n in NON_MENU.union(CHILDREN)}
    return groups, sorted(pending)


def escape(value):
    return html.escape(value, quote=False).replace('|','&#124;').replace('\n',' ')


def source_link(name):
    return '['+escape(name.split('.')[-1])+'](../../'+source(name).relative_to(ROOT).as_posix()+')'


def render(rows, declared, search, strict=True):
    groups, pending = validate(rows, declared, search)
    if strict and pending:
        raise ValueError('Unassigned Android screens: '+', '.join(pending))
    labels = defaultdict(lambda: defaultdict(set))
    for item in search:
        labels[item.get('variant') or item['activity']][item.get('route','')].add(item['text'])
    items = [r for r in rows if r[0] != 'group']
    total = sum(r[0]=='item' for r in items)
    lines = ['# Настройки Natro', '',
             f'**Разделы · {len(groups)}   |   Пункты меню · {total}   |   Через связанные формы · {len(items)-total}   |   Вложенные экраны · {len(CHILDREN)}**', '',
             'Выберите раздел в оглавлении. Внутри каждого пункта можно раскрыть список подписей из поиска. '
             'Условные параметры появляются после выбора элемента, подключения устройства или включения функции.', '',
             '## Оглавление', '', '| Раздел | Что здесь находится | Пунктов |', '|---|---|---:|']
    for uid, (title, summary) in groups.items():
        size = sum(r[0]=='item' and r[1]==uid for r in items)
        lines.append(f'| [{escape(title)}](#section-{uid}) | {escape(summary)} | {size} |')

    def append_labels(target):
        if target not in labels:
            return
        sections = labels[target]
        size = sum(map(len,sections.values()))
        lines.extend(['', '<details>', f'<summary>Подписи в поиске · {size}</summary>', ''])
        for route, texts in sorted(sections.items()):
            lines.extend(['**'+escape(ROUTES.get(route, route))+'**', ''])
            lines.extend('- '+escape(text) for text in sorted(texts, key=str.casefold))
            lines.append('')
        lines.append('</details>')

    for index, (uid, (name, _)) in enumerate(groups.items(), 1):
        lines.extend(['', f'<a id="section-{uid}"></a>', '', f'## {index}. {escape(name)}'])
        previous_section = ''
        for kind, group, ident, title, sub, target, *extra in items:
            if group != uid:
                continue
            variant, section = extra if extra else ('', '')
            if kind == 'linked':
                section = 'Из раздела «'+('Показ уведомлений' if ident == 'phone_app_icons' else section)+'»'
            if section and section != previous_section:
                lines.extend(['', '### '+escape(section)])
            previous_section = section
            lines.extend(['', f'<a id="item-{ident}"></a>', '', ('#### ' if section else '### ')+escape(title), '',
                          escape(sub).rstrip('.')+'.', ''])
            route = 'Действие в меню' if target.startswith('action.') else source_link(target)
            if target == 'action.appearance':
                route = 'Внутри раздела · тема и размер применяются сразу'
            elif variant:
                route += ' · отдельный режим'
            lines.append(f'{route} · `{ident}`')
            for child, (owner, text) in CHILDREN.items():
                if ident == owner:
                    lines.extend(['', '↳ '+escape(text)+' · '+source_link(BASE+child)])
                    append_labels(BASE+child)
            append_labels(variant or target)
        lines.extend(['','[К оглавлению](#оглавление)'])

    if pending:
        lines.extend(['','## Требуют проверки', '',
                      'У этих экранов нет собственного пути в каталоге. Часть из них может открываться из виджетов.', ''])
        for name in pending:
            lines.append('- '+source_link(name))
            append_labels(name)
    lines.extend(['', '## Как обновляется документ', '',
                  'При сборке Android задача `syncSettingsReference` читает [каталог](../../app/src/main/java/dezz/status/widget/settings/SettingsDestinationCatalog.java), '
                  '[манифест](../../app/src/main/AndroidManifest.xml) и подписи из исходников. Для каждой задачи указан свой вход, в том числе у редакторов с несколькими режимами. '
                  'Переходы из связанных форм ведут к тому же редактору. Вложенные экраны требуют контекста.', '',
                  f'В поисковом индексе {len(search)} записей. Индекс включает подписи, подсказки и действия. '
                  'Состав динамических списков и значения из автомобиля в документ не попадают. '
                  'Проверка исходников не подтверждает работу экрана в автомобиле.', '',
                  'Для проверки без сборки выполните `python3 tools/settings_reference.py --check`. '
                  'Исправления вносятся в исходники и [правила вложенных переходов](../../tools/settings_reference.py).', ''])
    return '\n'.join(lines)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--check', action='store_true')
    parser.add_argument('--audit', action='store_true', help='List unmapped screens when auditing an older checkout')
    args = parser.parse_args()
    rows = catalog()
    declared = manifest()
    entries = json.loads(generate_settings_search.build())
    value = render(rows, declared, entries, strict=not args.audit)
    if not OUTPUT.is_file() or OUTPUT.read_text(encoding='utf-8') != value:
        if args.check:
            raise SystemExit('Stale settings reference. Run python3 tools/settings_reference.py')
        OUTPUT.parent.mkdir(parents=True, exist_ok=True)
        OUTPUT.write_text(value, encoding='utf-8')
    print(value.splitlines()[2], '·',len(entries),'search entries')


if __name__ == '__main__':
    main()
