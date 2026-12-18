"""Check real editor labels and safe routes without requiring generated APK assets."""
import json
from pathlib import Path
import sys
import unittest
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import generate_settings_search as search


class SettingsSearchTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.index = json.loads(search.build())

    def fields(self, editor, label):
        return [e for e in self.index if e['activity'].endswith('.' + editor + 'SettingsActivity')
                and e['text'] == label]

    def field(self, editor, label):
        choices = self.fields(editor, label)
        self.assertEqual(len(choices), 1, (editor, label, choices))
        return choices[0]

    def test_driver_top_bar_has_one_search_destination(self):
        label = "Скрывать строку состояния только на главном экране"
        self.field("Launcher", label)
        self.assertFalse(self.fields("PassengerLauncher", label))

    def test_unique_fields_and_allowlisted_routes(self):
        names = (e.get('{http://schemas.android.com/apk/res/android}name')
                 for e in ET.parse(search.MAIN / 'AndroidManifest.xml').iter('activity'))
        activities = {'dezz.status.widget' + n if n.startswith('.') else n for n in names}
        parent = {child: base for base, children in search.INHERITED.items() for child in children}
        seen = set()
        for activity in {e['activity'] for e in self.index}:
            self.assertIn(activity, activities)
            package, screen = activity.rsplit('.', 1)
            path = search.MAIN / 'java' / package.replace('.', '/') / (parent.get(screen, screen) + '.java')
            allowed = set(search.routes(path.read_text()).values()) | {''}
            for field in self.index:
                if field['activity'] != activity:
                    continue
                key = (activity, field.get('variant', ''), field['text'], field['route'])
                self.assertNotIn(key, seen)
                seen.add(key)
                self.assertIn(field['route'], allowed, key)
                self.assertNotIn(field['text'], {'Готово', 'Сохранить', 'Назад', 'Скрыто'})

    def test_launch_mode_matches_the_owner_of_the_field(self):
        for owner, label, mode in (
                ('NavigatorWindow','Плавность основной карты','navigator_map'),
                ('NavigatorWindow','Зафиксировать окно',''),
                ('MediaPanel','Всегда управлять выбранным плеером','music_player'),
                ('PanelElement','Показывать часы на главном экране','home_clock')):
            self.assertEqual(self.field(owner, label).get('variant', ''), mode)
        self.assertEqual({hit.get('variant','') for hit in self.fields('ClimatePanel', 'Активный цвет')},
                         {'', 'home_climate'})

    def test_shared_layouts_follow_selected_profile(self):
        for driver, passenger, first, second in (
                ('DriverPanel', 'PassengerPanel', 'Включить панель водителя', 'Включить панель пассажира'),
                ('Launcher', 'PassengerLauncher', 'Выбрать домашний экран по умолчанию',
                 'Открывать рабочий стол пассажира при запуске Natro')):
            self.field(driver, first)
            self.field(passenger, second)
            self.assertFalse(self.fields(driver, second) or self.fields(passenger, first))
        for editor in ('AllApps', 'PassengerAllApps', 'PassengerHomeAllApps'):
            for label in ('Столбцы', 'Показывать приложения', 'Масштаб иконок'):
                self.field(editor, label)
        self.field('MediaPanel', 'Всегда управлять выбранным плеером')

    def test_nested_controls_use_the_correct_widget_and_map(self):
        for editor, route, kinds in (
                ('HudPanel', 'editElement', ['NAV_COMBINED']),
                ('InstrumentPanel', 'editSelected', ['NAVIGATION_INFO', 'NAV_MANEUVER_CARD'])):
            hit = self.field(editor, 'Между строками')
            self.assertEqual((hit['route'], hit['kinds']), (route, kinds))
        self.assertEqual(self.field('InstrumentPanel', 'Размыть края карты')['route'], 'editMapPerformance')
        self.assertEqual(self.field('NavigatorWindow', 'Плавность основной карты')['route'], '')
        self.assertFalse(self.fields('HudPanel', 'Плавность основной карты'))

    def test_row_and_item_controls_select_only_relevant_choices(self):
        for editor in ('DriverPanel', 'PassengerPanel'):
            self.assertEqual(self.field(editor, 'Расстояние между информационными иконками')['route'],
                             'showInformationGroupSettings')
            self.assertEqual(self.field(editor, 'Цвет векторной иконки')['route'], 'editColors')
            signal = self.field(editor, 'Показывать шкалу сигнала')
            self.assertEqual((signal['route'], signal['kinds']), ('editInformationAppearance', ['CELLULAR']))
            self.assertNotIn('CELLULAR', self.field(editor, 'Показывать значение')['kinds'])
        self.assertEqual(self.field('InformationPanel', 'Видимость')['route'], 'editItem')

    def test_translatable_fields_preserve_the_resource_for_localized_focus(self):
        by_key = {e['resource']: e['activity'] for e in self.index if 'resource' in e}
        self.assertTrue(by_key['hide_stock_system_content'].endswith('.MainActivity'))
        self.assertTrue(by_key['phone_low_battery_threshold_1_title'].endswith('.PhoneConnectorSettingsActivity'))
        self.assertEqual(self.field('PhoneNotificationAutomation',
                                    'Ждать во время камеры 360° или парктроников')['resource'],
                         'phone_notification_delay_external_overlays')


if __name__ == '__main__':
    unittest.main()
