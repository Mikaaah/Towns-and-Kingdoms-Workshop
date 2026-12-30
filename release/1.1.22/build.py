"""Build Workshop 1.1.22 from the published 1.1.21 binary and this Java 21 patch."""
from pathlib import Path
from hashlib import sha256
from tempfile import TemporaryDirectory
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import argparse, os, subprocess, tomllib, json

ROOT = Path(__file__).resolve().parent
BASE = 'd9cc6394ed105d6616ff6849d51112792a82ccf792ece100a317e3f419292fa1'
OUT = 'towns-and-kingdoms-workshop-1.1.22-neoforge-1.21.1.jar'
META = 'META-INF/neoforge.mods.toml'
MIXIN = 'tnkcore.xp.mixins.json'
PKG = 'nl/townsandkingdoms/core/compat/xp/'
MODS = ['sophisticatedcore','sophisticatedbackpacks','create_enchantment_industry']

def compile_sources(folder, cp):
    with TemporaryDirectory() as tmp:
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','21','-target','21',
                        '-encoding','UTF-8','-proc:none','-cp',cp,'-d',tmp,
                        *sorted(str(p) for p in (ROOT/folder).rglob('*.java'))],check=True)
        return {p.relative_to(tmp).as_posix():p.read_bytes() for p in Path(tmp).rglob('*.class')}

def write(path, data):
    with ZipFile(path,'w') as archive:
        for name in sorted(data):
            info = ZipInfo(name, (2026,12,27,0,0,0))
            archive.writestr(info, data[name], compress_type=ZIP_DEFLATED, compresslevel=5)
    with ZipFile(path) as jar:
        assert jar.testzip() is None
        assert set(jar.namelist()) == set(data)
        assert all(jar.read(n)==blob for n,blob in data.items())
    print(sha256(path.read_bytes()).hexdigest(), path)

def build(source, dest, cp, checks):
    if sha256(source.read_bytes()).hexdigest() != BASE:
        raise ValueError('Expected the published Workshop 1.1.21 JAR from CurseForge file 10571956')
    dest.mkdir(exist_ok=True,parents=True)
    with ZipFile(source) as jar:
        data={name:jar.read(name) for name in jar.namelist()}
        assert len(data)==len(jar.namelist())
    additions=compile_sources('src',cp)
    assert all(n.startswith(PKG) and int.from_bytes(b[6:8],'big')==65 for n,b in additions.items())
    additions[MIXIN]=(ROOT/'resources'/MIXIN).read_bytes()
    cfg=json.loads(additions[MIXIN])
    assert len(cfg['mixins'])==5 and cfg['client']==['TooltipMixin']
    assert cfg['plugin'].replace('.','/')+'.class' in additions
    for cls in cfg['mixins'] + cfg['client']:
        assert cfg['package'].replace('.','/')+'/'+cls+'.class' in additions
    assert data.keys().isdisjoint(additions)
    assert data[META].count(b'version="1.1.21"')==1
    data[META]=data[META].replace(b'version="1.1.21"',b'version="1.1.22"')
    data[META]+=f'\n[[mixins]]\nconfig="{MIXIN}"\nrequiredMods={json.dumps(MODS)}\n'.encode()
    meta=tomllib.loads(data[META].decode())
    assert [(m['modId'],m['version']) for m in meta['mods']]==[('tnkcore','1.1.22')]
    assert meta['mixins'][-1]=={'config':MIXIN,'requiredMods':MODS}
    data.update(additions)
    write(dest/OUT,data)
    with ZipFile(source) as before, ZipFile(dest/OUT) as after:
        assert all(before.read(n)==after.read(n) for n in before.namelist() if n!=META)
        print(len(before.namelist())-1,'unchanged entries,',len(additions),'added')
    if checks:
        with TemporaryDirectory() as test_classes:
            test_cp = str(dest/OUT)+os.pathsep+cp
            subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','21','-target','21',
                            '-proc:none','-cp',test_cp,'-d',test_classes,str(ROOT/'tests/VersionCheck.java')],check=True)
            subprocess.run(['java','-cp',test_classes+os.pathsep+test_cp,
                            'nl.townsandkingdoms.core.compat.xp.VersionCheck'],check=True)
        tests=compile_sources('checks',str(dest/OUT)+os.pathsep+cp)
        tests[META]=(ROOT/'checks/resources'/META).read_bytes()
        write(dest/'workshop-xp-checks.jar',tests)

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('source',type=Path)
    p.add_argument('dest',type=Path)
    p.add_argument('--classpath',default=os.getenv('TNK_CP'))
    p.add_argument('--instance',type=Path,help='Use libraries/ and mods/ in an installed NeoForge 21.1.267 server')
    p.add_argument('--checks',action='store_true')
    args=p.parse_args()
    if args.instance:
        lib=args.instance/'libraries'
        first=[]
        for folder,pattern in [(lib,'net/neoforged/neoforge/21.1.267/*-server.jar'),
                               (lib,'net/minecraft/server/1.21.1-*/*-srg.jar'),
                               (lib,'net/neoforged/neoforge/21.1.267/*-universal.jar'),
                               (args.instance/'mods','sophisticatedcore-1.21.1-1.5.49.*.jar')]:
            found=list(folder.glob(pattern))
            if len(found)!=1:p.error('Expected exactly one '+pattern+' in '+str(folder))
            first.extend(found)
        args.classpath=os.pathsep.join(str(f) for f in first+sorted(lib.rglob('*.jar')))
    if not args.classpath:p.error('Set TNK_CP or supply --instance or --classpath')
    build(args.source,args.dest,args.classpath,args.checks)
