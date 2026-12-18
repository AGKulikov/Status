"""Exercise reference validation and regeneration with a small catalog, without a JDK."""
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import settings_reference as reference


class SettingsReferenceTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        root = Path(folder.name)
        main = root / 'app/src/main'
        self.output = root / 'docs/settings/SETTINGS_RU.md'
        config = patch.multiple(reference, ROOT=root, MAIN=main, OUTPUT=self.output,
                                CHILDREN={'ChildActivity': ('home', 'Выбор приложений')})
        config.start()
        self.addCleanup(config.stop)
        self.home = reference.BASE + 'HomeActivity'
        self.child = reference.BASE + 'ChildActivity'
        self.extra = reference.BASE + 'OtherActivity'
        for activity in (self.home, self.child, self.extra):
            source = reference.source(activity)
            source.parent.mkdir(parents=True, exist_ok=True)
            source.touch()
        (main / 'AndroidManifest.xml').write_text(
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application>'
            '<activity android:name=".HomeActivity"/><activity android:name=".ChildActivity"/>'
            '</application></manifest>', encoding='utf-8')
        self.declared = reference.manifest()
        self.rows = [
            ['group', 'main', 'Основные', 'Общие настройки'],
            ['item', 'main', 'home', 'Главный экран', 'Настройка экрана', self.home],
        ]
        self.search = [{'activity': self.child, 'text': 'Показывать приложения'}]

    def test_rejects_duplicate_groups_ids_titles_and_destinations(self):
        for row, reason in (
                (self.rows[0], 'Duplicate group'),
                (['item', 'main', 'home', 'Другой экран', '', self.extra], 'duplicate menu entry'),
                (['item', 'main', 'other', 'Главный экран', '', self.extra], 'duplicate menu entry'),
                (['widget', 'main', 'other', 'Виджет', '', self.home], 'duplicate menu entry')):
            with self.subTest(row=row), self.assertRaisesRegex(ValueError, reason):
                reference.validate(self.rows + [row], self.declared | {self.extra}, self.search)

    def test_rejects_missing_manifest_or_source_and_broken_child(self):
        for name, reason in ((self.home, 'Missing activity'), (self.child, 'Broken child path')):
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, reason):
                reference.validate(self.rows, self.declared - {name}, self.search)
        reference.source(self.home).unlink()
        with self.assertRaisesRegex(ValueError, 'Missing activity'):
            reference.validate(self.rows, self.declared, self.search)

    def test_unassigned_screen_fails_strict_mode_and_is_listed_in_audit(self):
        declared = self.declared | {self.extra}
        with self.assertRaisesRegex(ValueError, 'Unassigned Android screens: .*OtherActivity'):
            reference.render(self.rows, declared, self.search)
        audit = reference.render(self.rows, declared, self.search, strict=False)
        self.assertIn('OtherActivity.java', audit)
        self.assertIn('ChildActivity.java', audit)
        self.assertIn('Показывать приложения', audit)

    def test_unknown_search_screen_fails_validation(self):
        with self.assertRaisesRegex(ValueError, 'Unknown search destination'):
            reference.validate(self.rows, self.declared, [{'activity': self.extra, 'text': 'Поле'}])

    def test_check_is_read_only_and_regeneration_repairs_stale_reference(self):
        def run(*flags):
            with patch.object(sys, 'argv', ['settings_reference.py', *flags]):
                reference.main()

        with patch.object(reference, 'catalog', return_value=self.rows), \
                patch.object(reference.generate_settings_search, 'build', return_value=json.dumps(self.search)), \
                patch('builtins.print'):
            with self.assertRaisesRegex(SystemExit, 'Stale settings reference'):
                run('--check')
            self.assertFalse(self.output.exists())
            run()
            run('--check')
            original = self.output.read_bytes()
            self.rows[1][3] = 'Новый заголовок'
            with self.assertRaisesRegex(SystemExit, 'Stale settings reference'):
                run('--check')
            self.assertEqual(self.output.read_bytes(), original)
            run()
            self.assertIn('Новый заголовок', self.output.read_text(encoding='utf-8'))
            run('--check')


if __name__ == '__main__':
    unittest.main()
