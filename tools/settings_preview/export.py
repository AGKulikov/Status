"""Offline interactive review file. Execute from a project checkout with Python 3 and a JDK."""
from pathlib import Path
from collections import defaultdict
import json
import sys
import re

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import settings_reference as ref

def model():
    ref.DUMP = ref.DUMP.replace('d.activityClassName:d.action);','d.activityClassName:d.action,String.join(" ",d.keywords));')
    rows = ref.catalog()
    search = json.loads(ref.generate_settings_search.build())
    ref.validate([row[:6] for row in rows], ref.manifest(), search)
    grouped = defaultdict(list)
    for entry in search:
        grouped[entry['activity']].append((entry.get('route',''),entry['text']))
    extra = json.loads((HERE/'details.json').read_text())
    data = {'groups': [], 'pages': []}
    for row in rows:
        if row[0]=='group':
            data['groups'].append(row[1:])
            continue
        kind,group,uid,title,desc,target,keys = row
        sections = {}
        def add(name,text):
            entries = sections.setdefault(name,[])
            if text not in entries:
                entries.append(text)
        for section in extra.get(uid, []):
            for label in section['items']:
                add(section['title'],label)
        if uid=='app_transfer':
            sections={'Подключение':sections['Сервер'],'Файлы iPhone':['Подключить „Файлы“ iPhone','Отозвать доступ к файлам'],
                      'Буфер и ADB':sections['Буфер обмена']+['В буфер / для iPhone','В терминал ADB','Разрешить ADB-команды для доверенных телефонов'],
                      'Папки':[v for v in sections['Файлы'] if 'Файлы“ iPhone' not in v]}
        if uid=='panel_hud':
            sections={'Основное':['Включить HUD','Запускать HUD после перезагрузки','Основной экран','+ Элемент','+ Подложка'],
                      'Карта':['Поворот и полосы 95 % · живые светофоры 60 %','Размер живых светофоров и плашек секунд','Размер знаков движения по полосам','Живые светофоры и секунды'],
                      'Элемент':['Между строками','Внутренние поля','Размер шрифта расстояния','Размер шрифта улицы / направления']}
        if uid=='panel_instrument_cluster':
            sections={'Основное':['Панель','5 вариантов','Модули','Штатные элементы','+ Элемент','Запустить'],'Карта':[]}
        if uid in ('home_behavior','passenger_home'):
            sections={'Основное':['Полноэкранный режим','Открывать Навигатор при возврате домой'],
                      'Компоновка':['Режим компоновки','Показывать сетку в режиме компоновки','Шаг привязки','Добавить элемент','Цвет фона']}
        if uid=='navigator_window':
            sections={'Окно':['Разрешить оконный режим','Зафиксировать окно','Сохранять пропорции при изменении размера','Запоминать положение и размер'],
                      'Кнопки окна':[], 'Оформление окна':[], 'Размер и положение':[], 'Основная карта':[]}
        if uid=='connector_phone':
            sections={'Подключение':['Подключение iPhone','Выбранный iPhone','Выбрать сопряжённый iPhone'],'Уведомления':[], 'Заряд':[], 'Интеграции':[]}
        if uid=='navigation_media_panel':
            sections={'Основное':['Показывать медиаблок на HOME','Всегда управлять выбранным плеером','Автоматически продолжать музыку после загрузки','Задержка запуска музыки']}
        if uid=='settings_appearance':
            sections={'Оформление':['Тема меню','Размер текста меню']}
        items=grouped.get(target,[])
        for route,label in items:
            if any(label in v for v in sections.values()): continue
            if uid in extra and len(items)<6: continue
            tab=ref.ROUTES.get(route,'Дополнительно') if route else 'Основное'
            if uid=='navigator_window':
                if re.search('^Кнопка|^Ручка|^Уголок',label): tab='Кнопки окна'
                elif re.search('тени|рамки|Скругление|Непрозрачность',label):tab='Оформление окна'
                elif re.search('^Отступ|Высота окна|Ширина окна',label):tab='Размер и положение'
                else:tab='Основная карта'
            elif uid=='connector_phone':
                if re.search('заряд|предупрежд',label,re.I): tab='Заряд'
                elif re.search('уведом|прилож|сообщ',label,re.I):tab='Уведомления'
                elif re.search('Передавать|переключатель',label,re.I):tab='Интеграции'
                else:tab='Подключение'
            elif uid in ('passenger_home','home_behavior'):
                tab='Компоновка' if 'компоновку' in label else 'Основное'
            elif uid in ('panel_instrument_cluster','panel_hud'):
                if label in ['Карта','Параметры']:continue
                if route in ['editMapSurface','editMapPerformance']:tab='Карта'
                if route in ['editElement','editSelected']:tab='Элемент'
                if route in ['editGlobalOptions','editStockHudControls','editStockElements']:tab='Дополнительно'
            elif not route and len(items)>12:
                if re.search('цвет|скругл|тем[аы]|шрифт|прозрачн|фон ',label,re.I): tab='Оформление'
                elif re.search('отступ|ширина|высота|размер|позиция|расстояние|столбц|строк[аи]|толщина',label,re.I):tab='Положение'
                elif re.search('после|задержк|времени|нажат|действи|сброс',label,re.I):tab='Поведение'
            add(tab,label)
        for activity,(owner,child) in ref.CHILDREN.items():
            if owner!=uid: continue
            children=grouped.get(ref.BASE+activity,[]) or grouped.get(activity,[])
            if children:
                for route,label in children:
                    add(child,label)
            elif all(child not in values for values in sections.values()):
                add(next(iter(sections)), child)
        if uid=='connector_phone':
            sections['Заряд']=['Предупреждать о низком заряде','Первое предупреждение о заряде','Второе предупреждение о заряде']+sections['Заряд'][3:]
        if 'Основное' in sections and uid not in ('automation_intent','automation_visual'):
            sections={'Основное':sections['Основное'],**sections}
        sections={k:v for k,v in sections.items() if v}
        if not sections: raise ValueError('No fields '+uid)
        data['pages'].append(dict(id=uid,g=group,name=title,desc=desc,tags=keys,widget=kind=='widget',sections=sections))
    return data

if __name__=='__main__':
    data=model()
    dst=Path(sys.argv[1])
    dst.write_text((HERE/'template.html').read_text().replace('__MENU__',json.dumps(data,ensure_ascii=False,separators=(',',':')).replace('</','<\\/')))
    print(len(data['pages']),dst.stat().st_size)
