"""Add spell balance and the Builder’s Brush palette slot to the released Workshop 1.1.14. Never repackage other versions."""
from copy import copy
from pathlib import Path
import hashlib, json, sys, tomllib
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED

ROOT = Path(__file__).resolve().parent
BASE = '6d112c4cf8735b40b9967710c7603d762f61ad9ee64abe5db7270123443052d4'
META = 'META-INF/neoforge.mods.toml'
PKG = 'nl/townsandkingdoms/core/compat/spellbalance/'
ART = 'assets/tnkcore/textures/gui/cleanlook/'
PANELS = {'slot.png': (21,22)}
CONFIGS = {'tnkcore.spell-balance.mixins.json': None,
           'tnkcore.spell-balance.cataclysm.mixins.json': 'cataclysm',
           'tnkcore.spell-balance.legendary.mixins.json': 'legendary_monsters'}

def assemble(original, classes, output):
    if hashlib.sha256(original.read_bytes()).hexdigest() != BASE:
        raise ValueError('This build requires the unmodified Workshop 1.1.14 release.')
    extras = {name:(ROOT/'src/main/resources'/name).read_bytes() for name in CONFIGS}
    expected = {PKG + name + '.class' for name in ('SpellBalance', 'SpellBalance$1', 'SpellBalanceMixinPlugin')}
    for raw in extras.values():
        cfg = json.loads(raw)
        assert cfg['plugin'].replace('.','/') + '.class' in expected
        expected.update(cfg['package'].replace('.', '/') + '/' + name + '.class' for name in cfg['mixins'])
    assert len(expected) == 8
    for name in sorted(expected):
        value = (classes/name).read_bytes()
        if value[:8] != bytes.fromhex('cafebabe00000041') or b'dev/tnk/spellbalance' in value:
            raise ValueError('Check Java 21 and package relocation for ' + name)
        extras[name] = value
    with ZipFile(original) as base:
        assert base.testzip() is None
        assert not set(extras).intersection(base.namelist())
        metadata = base.read(META)
        assert metadata.count(b'version="1.1.14"') == 1
        metadata = metadata.replace(b'version="1.1.14"',b'version="1.1.16"')
        for config, dep in CONFIGS.items():
            metadata += f'\n[[mixins]]\nconfig="{config}"\n'.encode()
            if dep:
                metadata += f'requiredMods=["{dep}"]\n'.encode()
        if metadata != (ROOT/'src/main/resources'/META).read_bytes():
            raise ValueError('Metadata differs from the declared Workshop 1.1.16 changes.')
        replacements = {META:metadata}
        for filename, size in PANELS.items():
            name = ART + filename
            data = (ROOT/'src/main/resources'/name).read_bytes()
            for png in (base.read(name), data):
                if (png[:8] != bytes.fromhex('89504e470d0a1a0a') or
                     tuple(int.from_bytes(png[i:i+4], 'big') for i in (16,20)) != size):
                    raise ValueError(f'Check native UV dimensions of {name} (expected {size})')
            replacements[name] = data
        with ZipFile(output, 'x', compression=ZIP_DEFLATED) as out:
            for entry in base.infolist():
                out.writestr(copy(entry),replacements.get(entry.filename, base.read(entry)))
            for name,data in extras.items():
                entry = ZipInfo(name, (2026,12,17,0,0,0))
                entry.compress_type = ZIP_DEFLATED
                entry.external_attr = 0o100644 << 16
                out.writestr(entry, data)
        with ZipFile(output) as out:
            assert out.testzip() is None
            assert set(out.namelist()) == set(base.namelist()) | set(extras)
            assert len(out.namelist()) == len(set(out.namelist()))
            assert {p for p in base.namelist() if base.read(p) != out.read(p)} == set(replacements)
            assert all(out.read(k) == v for k,v in replacements.items())
            new = tomllib.loads(out.read(META).decode())
            old = tomllib.loads(base.read(META).decode())
            assert [(mod['modId'],mod['version']) for mod in new['mods']] == [('tnkcore','1.1.16')]
            assert new['dependencies'] == old['dependencies']
            assert new['mixins'][:-3] == old['mixins']
            print(f'Checked {len(base.namelist())-len(replacements)} original entries unchanged. Added {len(extras)} entries.')
    print(output, hashlib.sha256(output.read_bytes()).hexdigest())

if __name__ == '__main__':
    assemble(*(Path(arg) for arg in sys.argv[1:]))
