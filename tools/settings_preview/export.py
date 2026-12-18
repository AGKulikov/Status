"""Build the self-contained settings review from the actual Android catalog and search index."""
from pathlib import Path
from collections import defaultdict
import json
import sys
import re

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import settings_reference as ref

LINKED = {'phone_app_icons': ('automation_phone_notifications', 'Значки приложений'),
          'shade_editor': ('panel_system_shade', 'Раскладка шторки')}


def rows_with_keywords():
    # Keep the same variant and section columns as the reference. Only the review needs synonyms.
    original = ref.DUMP
    try:
        ref.DUMP = original.replace('d.section);', 'd.section,String.join(" ",d.keywords));')
        return ref.catalog()
    finally:
        ref.DUMP = original


def label(text):
    return text.replace('на HOME', 'на рабочем столе').replace('  ›', '').strip()


def tab_for(uid, route, text, size):
    if uid in ('panel_instrument_cluster', 'panel_hud'):
        return {'editMapSurface':'Карта', 'editMapPerformance':'Карта',
                'editElement':'Элемент', 'editSelected':'Элемент',
                'editBackdrop':'Подложка', 'editGlobalOptions':'Параметры',
                'editStockHudControls':'Параметры', 'editStockElements':'Штатные элементы'
                }.get(route, ref.ROUTES.get(route, 'Основное') if route else 'Основное')
    if uid == 'connector_phone':
        if re.search('заряд|предупрежд|Передавать|переключатель|готовность', text, re.I):
            return 'Поведение'
        if re.search('уведом|прилож|сообщ|категор|статус', text, re.I):
            return 'Что получать'
        if re.search('журнал|проверить|диагност', text, re.I): return 'Дополнительно'
        return 'Основное'
    if uid == 'connector_sprut':
        return 'Устройства' if 'Поиск' in text else 'Данные автомобиля'
    if uid == 'connector_ha': return 'Устройства'
    if uid == 'connector_mqtt': return 'Дополнительные параметры'
    if uid in ('automation_visual','automation_intent'):
        return 'Новый сценарий' if uid == 'automation_visual' else 'Новое правило'
    if uid == 'navigation_routes': return 'Настройка кнопки'
    if uid in ('driver_favorites','passenger_favorites'):
        if 'Закрывать' in text: return 'Автозакрытие'
        if re.search('строки|Столбцы|яче',text): return 'Раскладка'
        return 'Оформление'
    if uid == 'panel_vehicle' and not route and text.startswith(('Показывать','Получать')): return 'Показатели'
    if uid == 'panel_information' and not route and re.search('Столб|Стро|Промежуток',text): return 'Сетка'
    if uid == 'home_clock': return 'Часы'
    if uid == 'home_elements': return 'Приложения в виджете'
    if uid == 'shade_editor': return 'Оформление'
    if uid == 'music_player': return 'Воспроизведение'
    if uid == 'navigation_media_panel':
        if 'Сбросить' in text: return 'Дополнительно'
        if re.search('Столбцы|Строки|Высота|Ширина|Расстояние',text): return 'Сетка'
        if re.search('Акцент|Отступ|Скругление|круж|полос|Оформление',text): return 'Оформление'
        return 'Состав'
    if uid == 'panel_navigation': return 'Сетка'
    if uid == 'panel_actions' and not route: return 'Плитки'
    if route: return ref.ROUTES.get(route,'Дополнительно')
    if size > 12:
        if re.search('цвет|скругл|тем[аы]|шрифт|прозрачн|фон ',text,re.I): return 'Оформление'
        if re.search('отступ|ширина|высота|размер|позиция|расстояние|столбц|строк[аи]|толщина',text,re.I): return 'Положение'
        if re.search('после|задержк|времени|нажат|действи|сброс',text,re.I): return 'Поведение'
    return 'Основное'


def model():
    rows = rows_with_keywords()
    search = json.loads(ref.generate_settings_search.build())
    ref.validate([row[:8] for row in rows], ref.manifest(), search)
    grouped = defaultdict(list)
    for entry in search:
        grouped[entry.get('variant') or entry['activity']].append((entry.get('route',''),label(entry['text'])))
    extra = json.loads((HERE/'details.json').read_text())
    data = {'groups': [], 'pages': []}
    for row in rows:
        if row[0]=='group':
            data['groups'].append(row[1:])
            continue
        kind,group,uid,title,desc,target,variant,section,keys = row
        sections = {}
        def add(name,text):
            if any(text in items for items in sections.values()): return
            sections.setdefault(name,[]).append(text)
        for part in extra.get(uid, []):
            for text in part['items']:
                add(part['title'],text)
        items=grouped[variant or target]
        for route,text in items:
            if uid in {'settings_appearance','app_adb','home_behavior','passenger_home','phone_app_icons',
                       'all_apps','passenger_home_apps','passenger_panel_apps','phone_live_activity',
                       'status_presets','app_service_mode','automation_phone_notifications'}: continue
            if uid in ('panel_hud','panel_instrument_cluster') and text in ('Карта','Параметры','Карта HUD'): continue
            if uid == 'connector_phone' and text == 'Значок': continue
            if uid == 'connector_sprut' and text.startswith(('Получение показаний','Передача:', 'Для целочисленной')): continue
            if uid == 'connector_mqtt' and text in ('Дополнительные параметры','Скрыть дополнительные параметры'): continue
            if text.startswith(('Получаем список датчиков','Состояние:','Оставьте пустым')): continue
            add(tab_for(uid,route,text,len(items)),text)
        for activity,(owner,child) in ref.CHILDREN.items():
            if owner!=uid: continue
            children=grouped.get(ref.BASE+activity,[]) or grouped.get(activity,[])
            for _,text in children:
                add(child,text)
            if not children and uid not in ('file_manager','status_widget','status_smart_elements',
                                             'automation_phone_notifications'):
                add(next(iter(sections)),child)
        if not sections: raise ValueError('No fields '+uid)
        data['pages'].append(dict(id=uid,g=group,name=title,desc=desc,tags=keys,
                                  linked=kind=='linked',variant=variant,section=section,sections=sections,links={}))
    pages={p['id']:p for p in data['pages']}
    for p in data['pages']:
        if not p['linked']: continue
        owner,text=LINKED[p['id']]
        if not any(text in tab for tab in pages[owner]['sections'].values()):
            raise ValueError('No link to '+p['id'])
        pages[owner]['links'][text]=p['id']
    shortcuts={
        'home_behavior':{'Все приложения водителя':'all_apps'},
        'passenger_home':{'Приложения рабочего стола пассажира':'passenger_home_apps'},
        'passenger_home_apps':{'Приложения боковой панели пассажира':'passenger_panel_apps'},
        'home_elements':{'Избранные приложения':'panel_apps'},
        'panel_hud':{'Карта на центральном экране':'navigator_map'},
        'panel_navigation':{'Избранные маршруты':'navigation_routes'},
        'panel_drive_selector':{'Назначить действия кнопкам Natro':'media_buttons'},
        'status_widget':{'Встроенные стили':'builtin_styles'},
        'automation_visual':{'Внешние команды':'automation_intent'},
        'connector_phone':{'Показ уведомлений':'automation_phone_notifications',
                           'Настроить защищённый APNs-ключ':'phone_live_activity'},
        'app_transfer':{'Полученные с телефона':'file_manager','Открыть текст в терминале ADB':'app_adb'}
    }
    for uid in ('home_behavior','passenger_home'):
        shortcuts[uid]['Плеер и автозапуск музыки · оба экрана']='music_player'
    for uid,links in shortcuts.items():
        for text,target in links.items():
            if target not in pages or not any(text in fields for fields in pages[uid]['sections'].values()):
                raise ValueError('Invalid review shortcut '+uid+' / '+text)
            pages[uid]['links'][text]=target
    return data


if __name__=='__main__':
    data=model()
    dst=Path(sys.argv[1])
    dst.write_text((HERE/'template.html').read_text().replace('__MENU__',json.dumps(data,ensure_ascii=False,separators=(',',':')).replace('</','<\\/')))
    print(len(data['pages']),dst.stat().st_size)
