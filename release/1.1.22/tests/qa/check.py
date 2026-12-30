"""Audit the XP integration in a candidate Workshop jar. Never launches or writes into the server."""
from pathlib import Path
import argparse, tempfile, subprocess, zipfile, tomllib, json, os, sys, re
HERE = Path(__file__).resolve().parent
PACKAGE = 'nl.townsandkingdoms.core.compat.xp'
CFG = 'tnkcore.xp.mixins.json'
def one(root, pat):
    xs = list(root.glob(pat))
    if len(xs) != 1: raise RuntimeError(f'Expected one {pat}, found {len(xs)}')
    return xs[0]
def check(cond, msg):
    if not cond: raise AssertionError(msg)
def getmod(jar):
    with zipfile.ZipFile(jar) as j:
        return tomllib.loads(j.read('META-INF/neoforge.mods.toml').decode('utf-8-sig'))
def metadata(path):
    t = getmod(path)
    check([(m['modId'],m['version']) for m in t['mods']]==[('tnkcore','1.1.22')], 'Expected Workshop 1.1.22 only')
    regs = [m for m in t['mixins'] if m['config']==CFG]
    check(len(regs)==1, 'Expected exactly one registered XP mixin config')
    with zipfile.ZipFile(path) as jar:
        names=jar.namelist()
        check(not jar.testzip(), 'Workshop jar CRC failure')
        check(len(names)==len(set(names)), 'duplicate jar entries')
        check(not any(n.startswith('dev/tnk/xp/') or 'tnk_xp_bridge.mixins' in n or 'tnk-xp-bridge-' in n for n in names),'standalone files present')
        for n in names:
            if not n.endswith('.class'):continue
            data=jar.read(n)
            check(b'dev/tnk/xp/' not in data and b'dev.tnk.xp.' not in data, 'old package reference in '+n)
            if n.startswith(PACKAGE.replace('.','/')+'/'):
                check(b'Lnet/neoforged/fml/common/Mod;' not in data,'extra mod in '+n)
        x=json.loads(jar.read(CFG)); mixpkg=x['package']
        check(mixpkg==PACKAGE+'.mixin',f'Unexpected mixin package: {mixpkg}')
        common=x['mixins']; client=x.get('client',[])
        check(len(common)==5 and len(client)==1 and set(common)=={'TankMixin','MagnetMixin','PumpMixin','CookingMixin','BottleMixin'} and client==['TooltipMixin'], 'Wrong mixins or distribution')
        check(x.get('injectors',{}).get('defaultRequire')==1,'Expected defaultRequire=1')
        mods = set(regs[0].get('requiredMods',[]))
        required={d['modId'] for d in t.get('dependencies',{}).get('tnkcore',[]) if d.get('type')=='required'}
        if not {'sophisticatedcore','create_enchantment_industry'} <= mods|required:
            check(bool(x.get('plugin')),'No optional mod gate for XP compatibility')
        for n in common+client:check((mixpkg+'.'+n).replace('.','/')+'.class' in names,'missing '+n)
        if 'plugin' in x:check(x['plugin'].replace('.','/')+'.class' in names,'missing mixin plugin')
        print('Workshop metadata OK. 5 common + 1 client, no standalone XP mod. Gate:',sorted(mods),x.get('plugin',''))
def verify_ce(cei):
    with zipfile.ZipFile(cei) as z:
        prefix='data/create_enchantment_industry/'
        a=json.loads(z.read(prefix+'data_maps/fluid/unit/experience.json'))['values']['sophisticatedcore:xp_still']['neoforge:value']
        check(a==20, 'wrong CEI conversion ratio')
        for name,group,key in [('filling','ingredients','fluid'),('emptying','results','id')]:
            o=json.loads(z.read(prefix+'recipe/'+name+'/experience_bottle.json'))
            check(any(x.get(key)=='create_enchantment_industry:experience' and x.get('amount')==10 for x in o[group]), 'bottle ratio mismatch')
    print('CEI data OK. 20 legacy units per XP and 10 mB per bottle.')
def run():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('jar',type=Path)
    ap.add_argument('--instance',type=Path,required=True,help='NeoForge 21.1.267 server root with mods/ and libraries/')
    args=ap.parse_args()
    MODS=args.instance.resolve()/'mods'
    LIB=args.instance.resolve()/'libraries'
    jar=args.jar.resolve(strict=True)
    metadata(jar)
    core=one(MODS,'sophisticatedcore-*.jar')
    bp=one(MODS,'sophisticatedbackpacks-*.jar')
    cei=one(MODS,'create-enchantment-industry-*.jar')
    for p in (core,bp,cei):
        print('Reference:',p.name,getmod(p)['mods'][0]['version'])
    verify_ce(cei)
    libraries=[*LIB.glob('org/apache/maven/maven-artifact/*/*.jar'),one(LIB,'net/neoforged/neoforge/*/*-universal.jar'),one(LIB,'net/neoforged/neoforge/*/*-server.jar'),one(LIB,'net/minecraft/server/*/*-srg.jar'),one(LIB,'net/fabricmc/sponge-mixin/*/*.jar'),*LIB.glob('net/neoforged/fancymodloader/loader/*/*.jar'),*LIB.glob('cpw/mods/modlauncher/*/*.jar'),*LIB.glob('net/neoforged/bus/*/*.jar')]
    asm=sorted(LIB.glob('org/ow2/asm/*/9.10.1/*.jar'))
    check(len(asm)>=3, 'Missing ASM')
    cp=os.pathsep.join(map(str,asm))
    with tempfile.TemporaryDirectory(prefix='build-',dir=HERE) as tmp:
        tmp=Path(tmp)
        java=['java','-Xmx250m','-XX:ActiveProcessorCount=2','-XX:-UsePerfData','-Djava.io.tmpdir='+str(tmp)]
        def do(*opts):subprocess.run(java+list(map(str,opts)),cwd=tmp,check=True)
        def compile(cp,*src):do('-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-source','21','-target','21','-encoding','UTF-8','-d',tmp,'-cp',cp,*src)
        compile(cp,HERE/'Verify.java')
        do('-cp',str(tmp)+os.pathsep+cp,'Verify',jar,core,bp,cei,*libraries)
        from fixtures import fixtures
        src=[]
        for name,body in fixtures.items():
            package,cls=name.rsplit('.',1)
            p=tmp/(cls+'.java');p.write_text('package '+package+';\n'+body);src.append(p)
        compile(str(jar),*src,HERE/'Behavior.java')
        do('-ea','-Xverify:all','-cp',str(tmp)+os.pathsep+str(jar),'Behavior')
    print('PASS. Offline bytecode and isolated behavior checks. No full game or NeoForge launch.')
if __name__=='__main__':
    sys.dont_write_bytecode=True
    run()
