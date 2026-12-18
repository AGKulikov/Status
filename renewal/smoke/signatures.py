"""Offline, synthetic profiles only. Generate isolated leaf keys and CMS fixtures with OpenSSL 3."""
from pathlib import Path
from subprocess import DEVNULL, run
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
ORIGINAL = b'<?xml version="1.0"?><plist><string>certificate test</string></plist>'
NEXT = b'<?xml version="1.0"?><plist><string>fresh</string></plist>' + b' ' * 9096


def openssl(*args):
    run(['openssl', *args], cwd=tmp, check=True, stdout=DEVNULL, stderr=DEVNULL)


def create(name, *, ec=False, serial=7):
    key = ['-newkey', 'ec', '-pkeyopt', 'ec_paramgen_curve:P-256'] if ec else ['-newkey', 'rsa:2048']
    openssl('req', '-x509', '-new', '-nodes', *key, '-days', '2', '-set_serial', str(serial),
            '-subj', '/CN=Lab Test Only', '-addext', 'basicConstraints=critical,CA:FALSE',
            '-addext', 'keyUsage=digitalSignature', '-addext', 'subjectKeyIdentifier=hash',
            '-keyout', name + '.key', '-out', name + '.pem')


def sign(name, data, *options, leaf='original', digest='sha256'):
    (tmp / 'in.xml').write_bytes(data)
    openssl('cms', '-sign', '-md', digest, '-binary', '-outform', 'DER', '-nosmimecap',
            '-in', 'in.xml', '-signer', leaf + '.pem', '-inkey', leaf + '.key',
            '-out', name, *options)
    return (tmp / name).read_bytes()


with TemporaryDirectory(prefix='cms-synthetic-') as tmp:
    tmp = Path(tmp)
    create('original')
    create('sameid')  # different key despite same issuer and serial
    create('other', serial=8)
    create('ec', ec=True)
    (tmp / 'expect').write_bytes(NEXT)
    sign('ref', ORIGINAL, '-nodetach')
    sign('direct-ref', ORIGINAL, '-nodetach', '-noattr')
    sign('ec-ref', ORIGINAL, '-nodetach', leaf='ec')
    cms = sign('der', NEXT, '-nodetach')
    sign('ber', NEXT, '-nodetach', '-stream')
    sign('ski', NEXT, '-nodetach', '-keyid')
    sign('ec', NEXT, '-nodetach', leaf='ec', digest='sha384')
    sign('sha512', NEXT, '-nodetach', digest='sha512')
    sign('wrong', NEXT, '-nodetach', leaf='sameid')
    sign('extra-cert', NEXT, '-nodetach', '-certfile', 'other.pem')
    sign('multi', NEXT, '-nodetach', '-signer', 'other.pem', '-inkey', 'other.key')
    sign('no-cert', NEXT, '-nodetach', '-nocerts')
    direct = sign('no-attrs', NEXT, '-nodetach', '-noattr')
    (tmp / 'direct-changed').write_bytes(direct.replace(b'fresh', b'stale'))
    sign('weak', NEXT, '-nodetach', digest='sha1')
    sign('detached', NEXT)
    sign('wrong-type', NEXT, '-nodetach', '-econtent_type', '1.2.3.4')
    (tmp / 'altered-body').write_bytes(cms.replace(b'fresh', b'stale'))
    (tmp / 'bad-signature').write_bytes(cms[:-1] + bytes([cms[-1] ^ 1]))
    oid = bytes.fromhex('06092a864886f70d010904')
    assert cms.count(oid) == 1
    (tmp / 'duplicate').write_bytes(cms.replace(oid, oid[:-1] + b'\x03'))
    run(['javac', '-encoding', 'UTF-8', '-source', '8', '-target', '8', '-Xlint:-options',
         '-d', str(tmp), '../app/src/main/java/ru/natro/renewallab/Profiles.java', '../app/src/main/java/ru/natro/renewallab/ProfilePolicy.java', '../app/src/main/java/ru/natro/renewallab/ProfileDer.java',
         '../app/src/main/java/ru/natro/renewallab/ProfileSignature.java', 'test/ProfileSignatureTest.java'],
        cwd=ROOT, check=True)
    run(['java', '-cp', str(tmp), 'ru.natro.renewallab.ProfileSignatureTest'], cwd=tmp, check=True)
