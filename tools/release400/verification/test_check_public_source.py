"""Synthetic no-network/no-extraction safety controls for the release verifier."""
import copy
import contextlib
import hashlib
import importlib.util
import io
import json
import pathlib
import runpy
import stat
import tarfile
import tempfile
import unittest
from unittest import mock
import warnings
import zipfile

spec = importlib.util.spec_from_file_location('verifier', pathlib.Path(__file__).with_name('check_public_source.py'))
v = importlib.util.module_from_spec(spec)
spec.loader.exec_module(v)
v.configure('a' * 40, 'b' * 40, '4.0.0')
P = v.PREFIX


class MemoryGit:
    def __init__(self, link=b'file.txt'):
        self.tracked = {'src/file.txt': ('100644', 'a'), 'src/run': ('100755', 'b'),
                        'src/link': ('120000', 'c')}
        self.data = {'a': b'hello\n', 'b': b'#!/bin/sh\nexit 0\n', 'c': link}
        self.directories = {P, P + '/src'}

    def read(self, oid):
        return self.data[oid]


def items(link='file.txt'):
    return [(P+'/', 'dir', 0o775, b''), (P+'/src/', 'dir', 0o775, b''),
            (P+'/src/file.txt', 'file', 0o664, b'hello\n'),
            (P+'/src/run', 'file', 0o775, b'#!/bin/sh\nexit 0\n'),
            (P+'/src/link', 'link', 0o777, link.encode())]


def write(path, entries):
    if path.suffix == '.zip':
        with zipfile.ZipFile(path, 'w', compression=zipfile.ZIP_DEFLATED) as z:
            for name, kind, mode, data in entries:
                info = zipfile.ZipInfo(name)
                info.create_system = 3
                types = {'dir': stat.S_IFDIR, 'file': stat.S_IFREG, 'link': stat.S_IFLNK,
                         'fifo': stat.S_IFIFO}
                info.external_attr = (types[kind] | mode) << 16
                with warnings.catch_warnings():
                    warnings.simplefilter('ignore', UserWarning)
                    z.writestr(info, data)
    else:
        with tarfile.open(path, 'w:gz') as t:
            for name, kind, mode, data in entries:
                info = tarfile.TarInfo(name); info.mode = mode
                if kind == 'dir': info.type = tarfile.DIRTYPE
                elif kind == 'link': info.type = tarfile.SYMTYPE; info.linkname = data.decode()
                elif kind == 'fifo': info.type = tarfile.FIFOTYPE
                elif kind == 'hard': info.type = tarfile.LNKTYPE; info.linkname = data.decode()
                else: info.type = tarfile.REGTYPE; info.size = len(data)
                t.addfile(info, io.BytesIO(data) if kind == 'file' else None)


class SafetyTests(unittest.TestCase):
    def test_configuration_requires_exact_commits_and_release_version(self):
        for source, tree, version in [('a'*39, 'b'*40, '4.0.0'),
                                      ('a'*40, 'X'*40, '4.0.0'),
                                      ('a'*40, 'b'*40, '3.7.10')]:
            with self.subTest(source=source, tree=tree, version=version):
                with self.assertRaises(ValueError):
                    v.configure(source, tree, version)
        self.assertEqual((v.SOURCE, v.TREE, v.PREFIX), ('a'*40, 'b'*40, P))

    def compare(self, entries, extension, git=None):
        with tempfile.TemporaryDirectory() as work:
            path = pathlib.Path(work) / ('fixture' + extension)
            write(path, entries)
            return v.compare_archive(path, git or MemoryGit())

    def test_good_tar_and_zip(self):
        for ext in ('.tar.gz', '.zip'):
            with self.subTest(ext=ext):
                report = self.compare(items(), ext)
                self.assertEqual(report['files'], 3)
                self.assertEqual(report['directories'], 2)
                self.assertEqual(report['executableFiles'], 1)
                self.assertEqual(report['symbolicLinks'], 1)

    def test_bad_paths_and_duplicates(self):
        bad = ['/'+P+'/x', P+'/../x', P+'/./src/file.txt', P+'//src/file.txt',
               P+'\\src\\file.txt', 'other/src/file.txt', P+'/src/file.txt/']
        for ext in ('.tar.gz', '.zip'):
            for name in bad:
                with self.subTest(ext=ext, name=name):
                    entry = items(); entry[2] = (name, 'file', 0o664, b'hello\n')
                    with self.assertRaises(ValueError): self.compare(entry, ext)
            for duplicate in (items()[2], (P, 'dir', 0o775, b'')):
                with self.subTest(ext=ext, duplicate=duplicate[0]):
                    with self.assertRaises(ValueError): self.compare(items()+[duplicate], ext)

    def test_types_modes_contents_inventory(self):
        for ext in ('.tar.gz', '.zip'):
            bad_cases = []
            for replacement in [(P+'/src/run','file',0o664,b'#!/bin/sh\nexit 0\n'),
                                (P+'/src/run','file',0o645,b'#!/bin/sh\nexit 0\n'),
                                (P+'/src/run','file',0o744,b'#!/bin/sh\nexit 0\n'),
                                (P+'/src/run','file',0o4775,b'#!/bin/sh\nexit 0\n'),
                                (P+'/src/run','file',0o775,b'changed'),
                                (P+'/src/run','fifo',0o775,b''),
                                (P+'/src/run','link',0o777,b'file.txt')]:
                entry = items();entry[3]=replacement;bad_cases.append(entry)
            bad_cases += [items()[:-1], items()+[(P+'/extra','file',0o664,b'x')],
                          items()+[(P+'/extra/','dir',0o775,b'')]]
            for entries in bad_cases:
                with self.subTest(ext=ext, entries=entries[-1][0]):
                    with self.assertRaises(ValueError): self.compare(entries, ext)
        entry=items();entry[3]=(P+'/src/run','hard',0o775,b'src/file.txt')
        with self.assertRaises(ValueError): self.compare(entry,'.tar.gz')

    def test_symlink_escape_even_if_same_git_blob(self):
        for ext in ('.tar.gz','.zip'):
            for target in ('../../escape','/absolute','..\\..\\escape'):
                with self.subTest(ext=ext,target=target):
                    with self.assertRaises(ValueError): self.compare(items(target),ext,MemoryGit(target.encode()))

    def test_secret_and_forbidden_binary_even_if_tracked(self):
        for ext in ('.tar.gz','.zip'):
            git=MemoryGit();git.tracked['src/bad.apk']=('100644','d');git.data['d']=b'binary'
            with self.assertRaises(ValueError):
                self.compare(items()+[(P+'/src/bad.apk','file',0o664,b'binary')],ext,git)
            git=MemoryGit();git.data['a']=b'ghp_'+b'A'*36
            entry=items();entry[2]=(P+'/src/file.txt','file',0o664,git.data['a'])
            with self.assertRaises(ValueError): self.compare(entry,ext,git)

    def test_zip_nul_path_cannot_alias_tracked_filename(self):
        with tempfile.TemporaryDirectory() as work:
            path=pathlib.Path(work)/'nul.zip'
            entry=items();entry[2]=(P+'/src/file.txt!XYZ','file',0o664,b'hello\n')
            write(path,entry)
            path.write_bytes(path.read_bytes().replace(b'file.txt!XYZ',b'file.txt\x00XYZ'))
            with zipfile.ZipFile(path) as z:
                self.assertEqual(z.infolist()[2].filename,P+'/src/file.txt')
                self.assertNotEqual(z.infolist()[2].orig_filename,z.infolist()[2].filename)
            with self.assertRaises(ValueError):v.compare_archive(path,MemoryGit())

    def test_metadata_boundaries_and_truthful_receipt(self):
        digest='a'*64
        meta=dict(releaseId=11,publishedAt='public-release-time',tag=v.TAG,target=v.SOURCE,
                  draft=False,prerelease=False,tagObject=dict(type='commit',sha=v.SOURCE),
                  branch=v.BRANCH,branchObject=dict(type='commit',sha=v.SOURCE),
                  asset=dict(id=22,name=v.ASSETS[0],size=100,digest='sha256:'+digest,
                             url=v.RELEASE_URL+v.ASSETS[0]))
        meta['anonymousDownload']=dict(url=meta['asset']['url'],httpStatus=200,sha256=digest,
                                      bytes=100,authorizationSent=False,cookiesSent=False)
        self.assertEqual(v.validate_metadata(meta,11,22,digest),meta['asset'])
        mutations=[('releaseId',12),('tag','wrong'),('target','0'*40),('draft',True),
                   ('prerelease',True),('branch','main'),('tagObject.sha','0'*40),
                   ('tagObject.type','tag'),('branchObject.sha','0'*40),('asset.id',23),
                   ('asset.name','wrong.tar.gz'),('asset.digest','sha256:'+'b'*64),
                   ('asset.url','https://example.org/asset'),('anonymousDownload.httpStatus',403),
                   ('anonymousDownload.sha256','b'*64),('anonymousDownload.bytes',99),
                   ('anonymousDownload.authorizationSent',True),('anonymousDownload.cookiesSent',True)]
        for path,value in mutations:
            broken=copy.deepcopy(meta);parts=path.split('.');node=broken
            for part in parts[:-1]:node=node[part]
            node[parts[-1]]=value
            with self.subTest(path=path):
                with self.assertRaises(ValueError):v.validate_metadata(broken,11,22,digest)


class PublicDownloadTests(unittest.TestCase):
    URL = 'https://github.com/AGKulikov/Status/releases/download/natro-v4.0.0/Natro-4.0.0-source.tar.gz'
    PAYLOAD = b'synthetic source archive bytes'

    def run_download(self, work, url=None, size=None, digest=None, version=None):
        output = pathlib.Path(work) / 'source.tar.gz'
        receipt = pathlib.Path(work) / 'receipt.json'
        response = io.BytesIO(self.PAYLOAD)
        response.status = 200
        opener = mock.Mock()
        opener.open.return_value = response
        args = ['download_public_source.py', '--url', url or self.URL,
                '--size', str(len(self.PAYLOAD) if size is None else size),
                '--sha256', digest or hashlib.sha256(self.PAYLOAD).hexdigest(),
                '--output', str(output), '--receipt', str(receipt)]
        if version is not None:
            args.extend(['--version', version])
        with mock.patch('sys.argv', args), mock.patch('urllib.request.build_opener', return_value=opener) as factory:
            with contextlib.redirect_stdout(io.StringIO()):
                try:
                    runpy.run_path(str(pathlib.Path(__file__).with_name('download_public_source.py')), run_name='__main__')
                except AssertionError:
                    return output, receipt, opener, factory.call_count, False
        return output, receipt, opener, factory.call_count, True

    def test_current_url_accepted_and_previous_url_rejected_without_network(self):
        with tempfile.TemporaryDirectory() as work:
            output, receipt, opener, calls, passed = self.run_download(work)
            self.assertTrue(passed)
            self.assertEqual(calls, 1)
            self.assertEqual(output.read_bytes(), self.PAYLOAD)
            request = opener.open.call_args.args[0]
            self.assertEqual(request.full_url, self.URL)
            self.assertEqual(request.get_header('User-agent'), 'Natro-public-source-verification/4.0.0')
            self.assertEqual(json.loads(receipt.read_text())['url'], self.URL)
        with tempfile.TemporaryDirectory() as work:
            output, receipt, opener, calls, passed = self.run_download(work, url=self.URL.replace('4.0.0', '3.9.9'))
            self.assertFalse(passed)
            self.assertEqual(calls, 0)
            opener.open.assert_not_called()
            self.assertFalse(output.exists() or receipt.exists())

    def test_402_url_is_bound_to_version_in_both_tag_and_filename(self):
        for version, tag, name, expected in [
                ('4.0.2', '4.0.2', '4.0.2', True), ('4.0.1', '4.0.1', '4.0.1', True),
                ('4.0.2', '4.0.1', '4.0.2', False), ('4.0.2', '4.0.2', '4.0.1', False),
                ('4.0.2', '4.0.0', '4.0.0', False), ('4.0.10', '4.0.10', '4.0.10', False)]:
            with self.subTest(version=version, tag=tag, name=name), tempfile.TemporaryDirectory() as work:
                url = f'https://github.com/AGKulikov/Status/releases/download/natro-v{tag}/Natro-{name}-source.tar.gz'
                output, receipt, opener, calls, passed = self.run_download(work, url=url, version=version)
                self.assertEqual((passed, calls, output.exists(), receipt.exists()),
                                 (expected, int(expected), expected, expected))
                if expected:
                    self.assertEqual(opener.open.call_args.args[0].get_header('User-agent'),
                                     'Natro-public-source-verification/' + version)
                else:
                    opener.open.assert_not_called()

    def test_download_size_hash_partial_cleanup_and_no_overwrite_guards(self):
        for options in ({'size': len(self.PAYLOAD) - 1}, {'size': len(self.PAYLOAD) + 1}, {'digest': '0' * 64}):
            with self.subTest(options=options), tempfile.TemporaryDirectory() as work:
                output, receipt, opener, calls, passed = self.run_download(work, **options)
                self.assertFalse(passed)
                self.assertEqual(calls, 1)
                opener.open.assert_called_once()
                self.assertFalse(output.exists() or receipt.exists() or output.with_suffix('.gz.part').exists())
        for filename in ('source.tar.gz', 'receipt.json', 'source.tar.gz.part'):
            with self.subTest(existing=filename), tempfile.TemporaryDirectory() as work:
                retained = pathlib.Path(work) / filename
                retained.write_bytes(b'keep original bytes')
                _, _, opener, calls, passed = self.run_download(work)
                self.assertFalse(passed)
                self.assertEqual(calls, 0)
                opener.open.assert_not_called()
                self.assertEqual(retained.read_bytes(), b'keep original bytes')


if __name__ == '__main__':
    unittest.main(verbosity=2)
