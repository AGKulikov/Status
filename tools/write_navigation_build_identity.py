#!/usr/bin/env python3
"""Generate compile-time metadata; never query PackageManager on early startup."""
import argparse
from pathlib import Path
import re


def source(version):
    if not re.fullmatch(r"[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}", version):
        raise ValueError("Navigator build VERSION_NAME must be a bounded numeric release")
    return ('/* Generated at build time; no runtime IO. */\npackage ru.natro.navigation;\n'
            'final class NavigatorStartupBuildIdentity {\n'
            f'    static final String VERSION = "{version}";\n'
            '}\n')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--version', required=True)
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    value = source(args.version)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(value, encoding='utf-8')
