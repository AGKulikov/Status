# SPDX-License-Identifier: GPL-3.0-or-later
"""Run the reducer against canned callbacks. Changes a temporary copy of ONE guard only."""
from pathlib import Path
import subprocess
import tempfile

here = Path(__file__).resolve().parent
source = here.parents[2] / 'app/src/main/java'
name = Path('dezz/status/widget/phone/transport/v2/AncsConnectionAttemptV2.java')
old = 'return attempts == 1 && connectionReceived && callbackCount == 0;'
original = (source / name).read_text()
if original.count(old) != 1:
    raise RuntimeError('The expected 3.9.9 guard changed')
for label, body in [('original', original), ('temporary', original.replace(old, old.replace('== 1', '> 0')))]:
    with tempfile.TemporaryDirectory() as d:
        candidate = Path(d) / name
        candidate.parent.mkdir(parents=True)
        candidate.write_text(body)
        subprocess.run(['java','com.sun.tools.javac.Main','-sourcepath',str(source),'-d',d,
                        str(candidate),str(here / 'Paired.java')], check=True)
        result = subprocess.check_output(['java','-ea','-cp',d,
                                          'dezz.status.widget.phone.transport.v2.Paired'], text=True)
        assert result.count('queued=false') == (2 if label=='original' else 0)
        print(label, result.strip(), sep='\n')
