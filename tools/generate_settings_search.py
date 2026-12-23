#!/usr/bin/env python3
"""Build a deterministic field index with allowlisted routes to actual nested editor forms."""
import json,re
import xml.etree.ElementTree as ET
from collections import defaultdict
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]

def method_ranges(source):
    # Mask comments/strings while keeping source offsets and line starts. Balanced braces then
    # retain complete form bodies, including their listeners, rather than treating onClick as owner.
    masked=re.sub(r'"(?:[^"\\]|\\.)*"|\'(?:[^\'\\]|\\.)*\'|//[^\n]*|/\*[\s\S]*?\*/',
                  lambda m: ''.join('\n' if c=='\n' else ' ' for c in m[0]),source)
    result=[]
    for method in re.finditer(r'^    (?:@\w+\s+)*(?:public|private|protected)\s+(?:(?:static|final|synchronized)\s+)*[\w<>.?\[\], @]+?\s+(\w+)\s*\([^;{}]*\)\s*(?:throws[^{}]+)?\{',masked,re.M):
        depth=1;end=method.end()
        while end<len(masked) and depth:
            depth+=(masked[end]=='{')-(masked[end]=='}');end+=1
        result.append((method.start(),end,method[1]))
    return result

def routes(source):
    result={}
    annotation=r'@(?:dezz\.status\.widget\.settings\.)?SettingsSearchForm(?:\(([^\n]*)\))?\s*(?:@\w+\s*)?(?:private|public|protected)\s+[\w<>]+\s+(\w+)'
    for match in re.finditer(annotation,source):
        alias=re.search(r'value\s*=\s*"([^"\\]+)"',match[1] or '')
        name=alias[1] if alias else match[2]
        result[name]=result[match[2]]=name
    return result

MAIN = ROOT / 'app/src/main'
INHERITED = {
    'LauncherSettingsActivity': ['PassengerLauncherSettingsActivity'],
    'DriverPanelSettingsActivity': ['PassengerPanelSettingsActivity'],
    'DriverFavoritesSettingsActivity': ['PassengerFavoritesSettingsActivity'],
    'AllAppsSettingsActivity': ['PassengerAllAppsSettingsActivity', 'PassengerHomeAllAppsSettingsActivity'],
}
# Only helpers inside an annotated, user-facing form. No menu command is executed by search.
HELPERS = {
    'HudPanelSettingsActivity': {
        'addVisualElementOptions': 'editElement', 'volumeHideSwitch': 'editElement',
        'addTrafficPaletteOptions': 'editElement', 'addNavigationCameraPresets': 'editMapSurface',
        '': 'editGlobalOptions',
    },
    'InstrumentPanelSettingsActivity': {'addCameraPresets': 'editMapPerformance', '': 'editSelected'},
    'ScenarioSettingsActivity': {'': 'showEditor'},
    'IntentScenarioSettingsActivity': {'': 'showEditor'},
}
# Skip addView itself to inspect the nested control builder. Skip hints, preview captions,
# dynamic progress labels and the common navigation / commit actions.
CONTROL = re.compile(
    r'\b(?:setText|setHint|label|button|actionButton|panelButton|toggle|field|number|slider|'
    r'numericField|dialogSeek|\w*Slider|color\w*|switch\w*|stringField|add(?!View|Hint|Title|Header|Section)\w*|labeled\w*|'
    r'visual(?:Color|Int|Spinner|Switch)|OptionalColorButton|\w+ColorField)\s*\('
    r'[^;{}]{0,160}?"((?:[^"\\]|\\.)*[А-Яа-яЁё](?:[^"\\]|\\.)*)"')
EXCLUDE = {'Выбрать элементы', 'Предпросмотр обновлён', 'Приложения боковой панели пассажира', 'Карта на центральном экране', 'Отмена', 'Применить', 'Назад', 'Готово', 'Удалить', 'Добавить', 'Убрать', 'Обновить',
           'Очистить', 'В меню', 'Блок пуст', 'Элемент не выбран', 'Показ уведомлений',
           'Иконки приложений телефона', 'Иконки и действия', 'Приложения пассажира',
           'Общие настройки меню «Все приложения»', 'Настроить «Избранное» пассажира',
           'Настроить «Избранное» панели водителя', 'Настроить защищённый APNs-ключ',
           'Настроить кнопки избранных маршрутов…', 'Журнал подключения очищен',
           'Добавить, убрать и переставить приложения…', 'Выбрано полей:', 'Отображается',
           'Кнопки системной шторки', 'В шторке', 'Загрузка каталога…', 'Нет данных',
           'Выполнение…', 'Выполнить', 'Включить', 'Настроить', 'Копия', 'Показывается',
           'Пример действия', 'Пример поля ввода', 'Пример переключателя', 'Ничего не найдено',
           'Кнопки избранных маршрутов', 'Сохранить', 'Скрыто', 'Цель не выбрана',
           'Connecting… / Выполнение…', 'Установленные приложения не найдены',
           'Режим по умолчанию активен. Используется: 64 л', 'Обновляем список датчиков…',
           'Оформление настроек', 'Изменение штатного действия выполнится после «Применить»'}


def profile_source(source, passenger):
    # A shared Java layout can supply different labels in each profile.
    source = re.sub(r'(?:passengerPanel\(\)|isPassengerLauncherProfile\(\)|\bpassenger)\s*\?'
                    r'\s*("[^"]*")\s*:\s*("[^"]*")', lambda m: m[1 if passenger else 2], source)
    literals = dict(re.findall(r'\bstatic final String (\w+)\s*=\s*("[^"]+");', source))
    return re.sub(r'(\bsetText\()([A-Z][A-Z_]+)(\))',
                  lambda m: m[1] + literals.get(m[2], m[2]) + m[3], source)


def control_labels(source, screen, passenger):
    methods = method_ranges(source)
    allowed = routes(source)
    helpers = HELPERS.get(screen, {})
    for match in CONTROL.finditer(source):
        try:
            label = json.loads('"'+match[1]+'"').strip()
        except ValueError:
            continue
        if not 4 <= len(label) <= 85 or '\n' in label or label in EXCLUDE:
            continue
        if (label.startswith(('·', ':', '✓', 'Например:', 'ЖИВОЙ ', 'Предпросмотр ·', 'Состояние:'))
                or label.endswith(('.', ',', '·', '«')) or source[match.end():].lstrip().startswith('+')):
            continue
        if source[max(0, match.start()-28):match.start()].endswith('destinationStatus.'):
            continue
        if screen == 'LauncherSettingsActivity':
            if ('рабочий стол пассажира' in label.lower() and not passenger
                    or 'домашний экран по умолчанию' in label.lower() and passenger
                    or 'скрывать строку состояния только на главном экране' in label.lower() and passenger):
                continue
        start, owner = next(((a, name) for a, b, name in methods if a <= match.start() < b), (0, ''))
        if owner.startswith(('refresh', 'update', 'confirm', 'renderPreview', 'showValidation')):
            continue
        if (screen == 'DriverPanelSettingsActivity' and owner == 'shortcutRow'
                and label == 'Расстояние между информационными иконками'):
            # The row dialog edits the same setting and can select the correct existing row.
            continue
        if screen == 'FavoriteRoutesSettingsActivity' and owner == 'chooseRoute':
            continue
        if screen == 'LauncherShortcutSettingsActivity' and 'Shade' in owner:
            continue
        route = allowed.get(helpers.get(owner, owner), '')
        kind = ''
        if screen == 'DriverPanelSettingsActivity' and route == 'editInformationAppearance':
            if label in {'Показывать шкалу сигнала', 'Показывать название оператора',
                         'Показывать тип сети (LTE/3G/5G)'}:
                kind = 'CELLULAR'
            elif label == 'Показывать значение':
                yield label, route, 'STATUS'
                kind = 'OTHER'
            elif label == 'Иконка, цвет, обводка и бейдж как в статусной строке':
                yield label, route, 'STATUS'
                kind = 'CELLULAR'
        if owner == 'addVisualElementOptions' and route == 'editElement':
            cases = re.findall(r'\bcase ([A-Z_]+):', source[start:match.start()])
            if cases:
                kind = cases[-1]
        if screen == 'InstrumentPanelSettingsActivity' and route == 'editSelected':
            # Widget-specific controls must not offer an unrelated speedometer or clock.
            if label in {'Затемнение нижнего края карты (цветная полоса)', 'Размыть края карты',
                         'Степень размытия края', 'Размер зоны размытия'}:
                route = allowed.get('editMapPerformance', '')
            elif label in {'Автоширина', 'Автовысота', 'Доля места для знака'}:
                kind = 'NAV_MANEUVER_CARD'
            elif label in {'Между строками', 'Внутренние поля', 'Раздельные отступы', 'Цвет таблички', 'Скругление таблички',
                           'Размер расстояния до манёвра', 'Размер основного текста', 'Размер исходного знака',
                           'Размер дополнительной информации', 'Размер названия улицы / направления'}:
                yield label, route, 'NAVIGATION_INFO'
                kind = 'NAV_MANEUVER_CARD'
        if label == 'Раздельные отступы' and 'new ManeuverPaddingEditor(' in source:
            # The common slider lives in the shared child editor. Preserve its search entry.
            yield 'Внутренние поля', route, kind
            if kind == 'NAV_MANEUVER_CARD':
                yield 'Внутренние поля', route, 'NAVIGATION_INFO'
        yield label, route, kind
    if screen in {'DriverPanelSettingsActivity', 'DriverFavoritesSettingsActivity'}:
        for start, end, method in methods:
            if method in {'editColors', 'editAppearance'} and method in allowed:
                for choices in re.findall(r'String\[\] choices = \{([^}]+)\}', source[start:end]):
                    for label in re.findall(r'"([^"]+)"', choices):
                        yield label, allowed[method], ''
            if method == 'showInformationGroupSettings' and method in allowed:
                for label in re.findall(r'compactButton\("(Цвет фона ряда|Состав ряда / сменить группу)"', source[start:end]):
                    yield label, allowed[method], ''
    if screen == 'SprutHubSettingsActivity':
        for label in re.findall(r'smallButton\("(Обновить показания автомобиля)"',source):
            yield label, '', ''
    if screen == 'AllAppsSettingsActivity':
        for label in re.findall(r'text\("(Показывать приложения)"', source):
            yield label, '', ''
    if screen == 'PanelElementSettingsActivity':
        for label in re.findall(r'title = "(Показывать [^"]+)";', source):
            yield label, '', ''
    if screen == 'InformationPanelSettingsActivity':
        # These are individual form labels. Elsewhere text() mostly renders hints and previews.
        for start, end, method in methods:
            if method == 'editItem' and method in allowed:
                for label in re.findall(r'text\("(Иконка|Видимость|Масштаб)"', source[start:end]):
                    yield label, allowed[method], ''
            if method == 'bindControls':
                for label in re.findall(r'decorateButton\(background, "([^"]+)"', source[start:end]):
                    yield label, '', ''


def resource_keys(source, screen):
    if screen in {'MainActivity', 'PresetsActivity'}:
        layouts = ['section_general', 'section_status_position', 'section_appearance', 'section_layout'] if screen == 'MainActivity' else ['activity_presets']
        for name in layouts:
            for item in ET.parse(MAIN / 'res/layout' / (name+'.xml')).iter():
                key = item.get('{http://schemas.android.com/apk/res/android}text', '')
                if key.startswith('@string/') and not key.endswith('_hint'):
                    yield key[8:]
    if screen in {'PhoneConnectorSettingsActivity', 'PhoneNotificationAutomationSettingsActivity'}:
        for start, end, method in method_ranges(source):
            if method != 'buildScreen':
                continue
            for key in re.findall(r'R\.string\.(phone_\w+)', source[start:end]):
                if key.endswith(('_title', '_enable')) or key in {
                        'phone_device_title', 'phone_open_bluetooth', 'phone_le_enrollment_start',
                        'phone_le_enrollment_forget', 'phone_notification_delay_external_overlays',
                        'phone_test_ancs', 'phone_sprut_choose', 'phone_sprut_ancs_choose'}:
                    yield key


def scoped_labels(source, screen):
    # Shared editors use the very same launch contexts for catalog rows and search results.
    methods = {name:source[a:b] for a,b,name in method_ranges(source)}
    def in_method(name):
        return {label for label,_,_ in control_labels(methods.get(name, ''), screen, False)}
    if screen == 'NavigatorWindowSettingsActivity':
        return {label:['navigator_map'] for label in in_method('addMainMap')}
    if screen == 'MediaPanelSettingsActivity':
        return {label:['music_player'] for label in in_method('addPlaybackSettings')}
    if screen == 'ClimatePanelSettingsActivity':
        # The shared visual controls are independent in the widget and overlay stores.
        out = {label:['home_climate'] for label in in_method('addLauncherSettings')}
        for label in in_method('buildContent'):
            out.setdefault(label, ['', 'home_climate'])
        return out
    if screen == 'PanelElementSettingsActivity':
        out = {}
        for label,_,_ in control_labels(source,screen,False):
            if 'час' in label.lower():
                out[label] = ['home_clock']
            elif not ('приложен' in label.lower() or label == 'Приложения'):
                out[label] = ['', 'home_clock']
        return out
    return {}


def build():
    strings = {node.get('name'): ''.join(node.itertext()).strip()
               for node in ET.parse(MAIN / 'res/values-ru/strings.xml').findall('string')}
    values = []
    for path in sorted((MAIN / 'java/dezz/status/widget').rglob('*.java')):
        if 'SettingsActivity' not in path.name and path.stem not in {
                'MainActivity','PresetsActivity','PhoneAppIconsActivity','SystemShadeEditorActivity'}:
            continue
        if '/servicemode/' in str(path) or '/drivemode/' in str(path):
            continue
        source = path.read_text()
        package = re.search(r'package\s+([\w.]+);', source)
        if not package:
            continue
        for screen in [path.stem] + INHERITED.get(path.stem, []):
            activity = package[1]+'.'+screen
            text = profile_source(source, screen.startswith('Passenger'))
            scopes = scoped_labels(text, screen)
            labels = defaultdict(set)
            for label, route, kind in control_labels(text, path.stem, screen.startswith('Passenger')):
                labels[label, route].add(kind)
            resources = {}
            for key in resource_keys(text, path.stem):
                if key in strings and key not in {'menu_about', 'menu_settings', 'section_general'}:
                    resources[strings[key]] = key
                    labels[strings[key], ''].add('')
            for (label, route), kinds in sorted(labels.items()):
                item = {'activity':activity, 'text':label, 'route':route}
                if '' not in kinds:
                    item['kinds'] = sorted(kinds)
                if label in resources:
                    item['resource'] = resources[label]
                for variant in scopes.get(label, ['']):
                    values.append(dict(item,variant=variant) if variant else item)
    return json.dumps(values, ensure_ascii=False, indent=2)+'\n'


if __name__=='__main__':
    import sys
    path=ROOT/'app/src/main/assets/settings-search.json';value=build()
    if '--check' in sys.argv:
        if path.read_text()!=value:raise SystemExit('Settings search index is stale; run tools/generate_settings_search.py')
    else:path.write_text(value)
    print('Settings search index:',len(json.loads(value)),'controls')
