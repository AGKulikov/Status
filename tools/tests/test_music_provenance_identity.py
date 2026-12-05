"""Music8 rebuilds from pinned Music4 while installing over Music7; identity-only binary XML change."""
import struct
import sys
import unittest
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from prepare_music_wave import identity
from patch_music_manifest import chunks


def fixture(code=24026525, name='2026.10.2 #169gpr Natro 4'):
    strings=['manifest','versionCode','versionName',name,'ru.yandex.music.natro.bootstrap']
    offsets=[];blob=b''
    for text in strings:
        offsets.append(len(blob));blob+=struct.pack('<H',len(text))+text.encode('utf-16le')+b'\0\0'
    blob+=b'\0'*((-len(blob))%4)
    start=28+4*len(strings)
    pool=struct.pack('<HHI5I',1,28,start+len(blob),len(strings),0,0,start,0)+struct.pack('<5I',*offsets)+blob
    attrs=struct.pack('<IIIHBBI',0xffffffff,1,0xffffffff,8,0,0x10,code)+struct.pack('<IIIHBBI',0xffffffff,2,3,8,0,3,3)
    node=struct.pack('<HHIII',0x102,16,76,1,0xffffffff)+struct.pack('<IIHHHHHH',0xffffffff,0,20,20,2,0,0,0)+attrs
    payload=pool+node
    return struct.pack('<HHI',3,8,len(payload)+8)+payload


class MusicProvenanceIdentity(unittest.TestCase):
    def test_music4_packaging_yields_music6_and_only_versions_change(self):
        before=fixture();after=identity(before,4,6)
        self.assertEqual(len(before),len(after))
        parts_before=list(chunks(before));parts_after=list(chunks(after))
        self.assertEqual(parts_before[0][1].replace('Natro 4'.encode('utf-16le'),'Natro 6'.encode('utf-16le')),parts_after[0][1])
        node=bytearray(parts_before[1][1]);struct.pack_into('<I',node,52,24026527)
        self.assertEqual(bytes(node),parts_after[1][1])
        self.assertIn('ru.yandex.music.natro.bootstrap'.encode('utf-16le'),after)

    def test_music7_packaging_identity(self):
        before=fixture();after=identity(before,4,7)
        self.assertEqual(len(before),len(after))
        self.assertIn('Natro 7'.encode('utf-16le'),after)
        node=list(chunks(after))[1][1]
        self.assertEqual(struct.unpack_from('<I',node,52)[0],24026528)

    def test_music8_packaging_identity_and_version_only_diff(self):
        before=fixture();after=identity(before,4,8)
        self.assertEqual(len(before),len(after))
        chunks_before=list(chunks(before));chunks_after=list(chunks(after))
        self.assertEqual(chunks_before[0][1].replace('Natro 4'.encode('utf-16le'),'Natro 8'.encode('utf-16le')),chunks_after[0][1])
        node=bytearray(chunks_before[1][1]);struct.pack_into('<I',node,52,24026529)
        self.assertEqual(bytes(node),chunks_after[1][1])

    def test_unknown_baseline_and_double_upgrade_fail_closed(self):
        for data in (fixture(24026526),fixture(name='2026.10.2 #169gpr Natro 5'),identity(fixture(),4,6)):
            with self.assertRaises(ValueError):identity(data,4,6)
        for pair in ((5,6),(4,9),(4,4)):
            with self.assertRaises(ValueError):identity(fixture(),*pair)


if __name__=='__main__':unittest.main()
