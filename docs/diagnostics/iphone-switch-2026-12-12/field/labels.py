"""Static status mapping on the reviewed Android revision. No logs required."""
from pathlib import Path
import sys
import re
import xml.etree.ElementTree as ET

base = Path(sys.argv[1]) / 'app/src/main'
widget = base / 'java/dezz/status/widget'
source = (widget / 'PhoneConnectorSettingsActivity.java').read_text(encoding='utf-8')
enum = (widget / 'phone/transport/v2/android/AndroidIphoneLeEnrollmentV2.java').read_text(encoding='utf-8')
resources = ET.parse(base / 'res/values-ru/strings.xml').getroot()
texts = {r.attrib['name']: r.text for r in resources.findall('string')}
method = source.split('private String enrollmentPhaseText(', 1)[1].split('private boolean notificationDeliveryEnabled(',1)[0]
states = re.findall(r'\b[A-Z_]{3,}\b',enum.split('enum Phase {',1)[1].split('}',1)[0])
mapping = {}
pending = []
for line in method.splitlines():
    key = re.search(r'case ([A-Z_]+):',line)
    if key:
        pending.append(key[1])
    if 'default:' in line:
        pending = [phase for phase in states if phase not in mapping]
    result = re.search(r'return getString\(R.string.(phone_le_enrollment_\w+)',line)
    if result:
        for phase in pending:
            mapping[phase] = result[1]
        pending = []
assert len(states) > 20 and set(mapping) == set(states)
assert mapping['WAITING_FOR_GATT_OWNER'] == 'phone_le_enrollment_starting'
assert mapping['WAITING_FOR_SAS_CONFIRMATION'] == 'phone_le_enrollment_compare'
for group, expected in [('starting',None), ('scanning',6), ('bonding',10)]:
    key = 'phone_le_enrollment_' + group
    items = [state for state in states if mapping[state] == key]
    if expected is not None:
        assert len(items) == expected
    print(texts[key])
    print(', '.join(items))
    print()
for key in ['phone_le_enrollment_not_configured', 'phone_le_enrollment_prerequisite']:
    assert 'Helper v52' in texts[key]
    print(key, 'Helper v52')
