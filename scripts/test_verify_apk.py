import struct, tempfile, unittest, zipfile
from pathlib import Path
from verify_apk import verify, check_elf

def elf(machine=183, align=16384, offset=0, va=0, typ=1):
    b=bytearray(120); b[:6]=b'\x7fELF\x02\x01'; struct.pack_into('<H',b,18,machine); struct.pack_into('<Q',b,32,64); struct.pack_into('<HH',b,54,56,1); struct.pack_into('<IIQQQQQQ',b,64,typ,0,offset,va,0,0,0,align); return bytes(b)
class Test(unittest.TestCase):
    def test_good_elf(self): self.assertEqual(check_elf(elf(),183),1)
    def test_small_align(self):
        with self.assertRaises(ValueError): check_elf(elf(align=4096),183)
    def test_bad_machine(self):
        with self.assertRaises(ValueError): check_elf(elf(),62)
    def test_bad_header(self):
        with self.assertRaises(ValueError): check_elf(b'abc',183)
    def test_bad_congruence(self):
        with self.assertRaises(ValueError): check_elf(elf(va=4096),183)
    def test_no_load(self):
        with self.assertRaises(ValueError): check_elf(elf(typ=2),183)
    def archive(self, **kwargs):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'sample.apk'
            with zipfile.ZipFile(p,'w') as z:
                z.writestr('AndroidManifest.xml',b'test'); z.writestr('classes.dex',b'test'); z.writestr('lib/arm64-v8a/libtest.so',elf(align=kwargs.get('align',16384)))
                if not kwargs.get('missing'): z.writestr('lib/x86_64/libtest.so',elf(machine=62))
                if kwargs.get('unexpected'): z.writestr('lib/armeabi-v7a/libtest.so',b'bad')
            return verify(p)
    def test_archive(self): self.assertEqual(len(self.archive()['sha256']),64)
    def test_missing_abi(self):
        with self.assertRaises(ValueError): self.archive(missing=True)
    def test_unexpected_abi(self):
        with self.assertRaises(ValueError): self.archive(unexpected=True)
    def test_bad_archive_elf(self):
        with self.assertRaises(ValueError): self.archive(align=4096)
if __name__=='__main__': unittest.main(verbosity=2)
