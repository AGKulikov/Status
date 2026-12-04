"""Reproduce three pinned native startup wrappers; no arbitrary DEX replacement input."""
import hashlib
from pathlib import Path
import tempfile
import zipfile
try:
    from .build_navigation_startup_tool import build
    from .sign_natro_candidate import run
except ImportError:
    from build_navigation_startup_tool import build
    from sign_natro_candidate import run

LANES = ('classes4.dex', 'classes8.dex', 'classes15.dex')
BOUNDARY = 'navigator-native-startup-boundary.json'


def native_payload(baseline):
    classpath = build()
    payload, lanes = {}, {}
    with tempfile.TemporaryDirectory(prefix='navigation-startup-native-') as directory:
        root = Path(directory)
        with zipfile.ZipFile(baseline) as archive:
            for lane in LANES:
                before, after = root / ('before-' + lane), root / lane
                original = archive.read(lane)
                before.write_bytes(original)
                # Tool rejects a non-pinned input SHA, verifies its wrapper, then restores and
                # compares the entire canonical DEX including all untouched classes/methods.
                run('java', '-Xmx1g', '-cp', classpath, 'PatchStartupPhases',
                    'patch', lane, before, after)
                payload[lane] = after.read_bytes()
                lanes[lane] = dict(baselineSha256=hashlib.sha256(original).hexdigest(),
                                   patchedSha256=hashlib.sha256(payload[lane]).hexdigest(),
                                   wrappedMethods=1, failOpenCallbacks=3,
                                   canonicalOriginalRestorationVerified=True)
    return payload, dict(schema=1, api=28, firstMainThreadInvocationOnly=True,
                         timingScope='inclusive; intervals may overlap; do not sum',
                         originalExceptionIdentityPreserved=True,
                         nativeMethodArgumentsLogged=False, lanes=lanes)
