from pathlib import Path
from datetime import datetime
import os,sys,subprocess as sp,zipfile as zf,json,hashlib,time,shutil,re,argparse,msvcrt
ROOT=Path(__file__).resolve().parent
def read(p):return json.loads(p.read_text('utf-8-sig'))
def sha(p,algo='sha1'):return hashlib.new(algo,p.read_bytes()).hexdigest()
def put(p,s):p.write_text(s,encoding='utf8')
def run(a,**kwargs):
    ret=sp.run([str(v) for v in a],creationflags=sp.CREATE_NO_WINDOW,**kwargs)
    if ret.returncode:raise RuntimeError(f'{a[0]} error: {ret.returncode}')
def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('jar',type=Path)
    ap.add_argument('--mc',type=Path,required=True)
    ap.add_argument('--instance',required=True)
    ap.add_argument('--jdk',type=Path,required=True)
    ap.add_argument('--baseline',action='store_true')
    ap.add_argument('--no-world',action='store_true')
    ap.add_argument('--timeout',type=int,default=1100)
    ap.add_argument('--label',default='run')
    opt=ap.parse_args()
    if not re.fullmatch(r'[A-Za-z0-9_-]+',opt.label):raise ValueError('--label')
    handle=open(ROOT/'active.lock','a+b')
    handle.seek(0); msvcrt.locking(handle.fileno(),msvcrt.LK_NBLCK,1)
    p=opt.mc.resolve(); v=p/'versions'/opt.instance
    version=next(f for f in v.glob('*.json') if f.with_suffix('.jar').exists())
    meta=read(version)
    versionjar=version.with_suffix('.jar')
    assert sha(versionjar)==meta['downloads']['client']['sha1']
    assert meta['mainClass']=='net.fabricmc.loader.impl.launch.knot.KnotClient'
    assert meta['clientVersion']=='1.20.4'
    stamp=datetime.now().strftime('%Y%m%d_%H%M%S_%f')
    label=opt.label+'_'+stamp
    out=ROOT/'runs'/label
    print('RUN',out,flush=True)
    dst=out/'mods'
    for q in [out,dst,out/'natives',out/'config',out/'classes']:q.mkdir(parents=True,exist_ok=False)
    put(ROOT/'latest.txt',str(out))
    bin=opt.jdk.resolve()/'bin'
    java=bin/'java.exe';javac=bin/'javac.exe'
    cp=[];deps={};models=[]
    for item in meta['libraries']:
        g,a,ver,*r=item['name'].split(':')
        if r and r[0].startswith('natives-') and r[0]!='natives-windows':continue
        if 'linux-' in item['name'] or 'java-objc-bridge' in item['name']:continue
        rules=item.get('rules',[])
        if rules and not any(r.get('action')=='allow' and r.get('os',{}).get('name','windows')=='windows' for r in rules):continue
        jar=p/'libraries'/g.replace('.','/')/a/ver/('-'.join([a,ver]+r)+'.jar')
        assert jar.is_file(),jar
        key=g+':'+a+':'+str(r)
        if key in deps:continue
        sha1=item.get('downloads',{}).get('artifact',{}).get('sha1') or item.get('sha1')
        if sha1:assert sha(jar)==sha1,jar
        cp.append(jar);deps[key]=ver
        if r and r[0]=='natives-windows':
            with zf.ZipFile(jar) as z:
                for f in z.namelist():
                    if f.lower().endswith('.dll'):(out/'natives'/Path(f).name).write_bytes(z.read(f))
    cp.append(versionjar)
    assets=p/'assets'; idx=meta['assetIndex']['id']
    assert sha(assets/'indexes'/(idx+'.json'))==meta['assetIndex']['sha1']
    inter=next((v/'.fabric/remappedJars').glob('minecraft-1.20.4-*/client-intermediary.jar'))
    target=opt.jar.resolve()
    old=v/'mods'
    mods=[target,next(old.glob('fabric-api-*.jar')),next(old.glob('*fabric-carpet-*.jar')),next(old.glob('*FallingTree-*.jar')),next(old.glob('*modmenu-*.jar'))]
    if os.getenv('FULL')=='yes':mods=[target]+[m for m in old.glob('*.jar') if 'aiplayer' not in m.name and 'numen' not in m.name]
    shutil.copy2(v/'config/fallingtree.json',out/'config/fallingtree.json')
    (out/'config/carpet-aiplayer').mkdir()
    if os.getenv('ALLOW_ALL')=='yes':
        put(out/'config/carpet-aiplayer/allow-all-companion-actions.enabled','enabled')
    put(out/'config/carpet-aiplayer/settings.json',json.dumps(dict(model='qwen2.5-7b',backend='cuda',route='local',audio='local',voice=True,tone=5,speechRate=110)))
    put(out/'hosts.txt','127.0.0.1 localhost\n::1 localhost\n')
    put(out/'config/carpet-companion.offline','')
    for path in mods:
        with zf.ZipFile(path) as z:info=json.loads(z.read('fabric.mod.json'))
        if path==target:assert info['id']=='aiplayer'
        models.append({'id':info['id'],'version':info['version'],'sha256':sha(path,'sha256'),'file':path.name})
        shutil.copy2(path,dst/path.name)
    put(out/'mods.json',json.dumps(models,ensure_ascii=False,indent=2))
    if not opt.baseline and (ROOT/'vanilla-models.txt').is_file():shutil.copy2(ROOT/'vanilla-models.txt',out/'vanilla-models.txt')
    put(out/'options.txt','version:3700\nlang:zh_cn\nmaxFps:30\nrenderDistance:3\nsimulationDistance:5\nfullscreen:false\nshowAutosaveIndicator:false\nonboardAccessibility:false\nsoundCategory_master:0.0\n')
    cpc=';'.join(str(n) for n in [inter,target]+cp[:-1])
    probes=[ROOT/f for f in ['Probe.java','Invisible.java','Tick.java','NoGrab.java','Focus.java']]
    run([javac,'-J-Djava.io.tmpdir='+str(out/'natives'),'-J-Dfile.encoding=UTF-8','-encoding','UTF-8','--release','17','-proc:none','-cp',cpc,'-d',out/'classes',*probes],cwd=out,stderr=open(out/'compile.log','wb'))
    with zf.ZipFile(dst/'zz-test-probe.jar','w') as z:
        z.writestr('fabric.mod.json',json.dumps({'schemaVersion':1,'id':'twtestprobe','version':'1.0.0','name':'AIPlayer isolated task test','environment':'client','mixins':['probe.mixins.json'],'depends':{'minecraft':'1.20.4','aiplayer':'*'}}))
        z.writestr('probe.mixins.json',json.dumps({'required':True,'minVersion':'0.8','package':'twprobe.mixin','compatibilityLevel':'JAVA_17','client':['Invisible','Tick','NoGrab','Focus']}))
        for q in (out/'classes/twprobe').rglob('*.class'):z.write(q,q.relative_to(out/'classes').as_posix())
    if (ROOT/'speech-tests.txt').exists():shutil.copy2(ROOT/'speech-tests.txt',out/'speech-tests.txt')
    if os.getenv("REOPEN"):
        prior=Path(os.environ["REOPEN"]).resolve()
        assert ROOT.parent.resolve() in prior.parents and prior.name.startswith("live_")
        shutil.copytree(prior/'saves',out/'saves')
        pending='config/carpet-aiplayer/pending-v2'
        if (prior/pending).exists():shutil.copytree(prior/pending,out/pending)
        if (prior/'config/numen').exists():shutil.copytree(prior/'config/numen',out/'config/numen')
    natives=str(out/'natives')
    args=[java,'-Dwarm='+str(bool(os.getenv('REOPEN'))).lower(),'-Djdk.net.hosts.file='+str(out/'hosts.txt'),'-Dorder.routes='+os.getenv('ROUTES','workspace'),'-Dorder.tests='+os.getenv('TESTS','4,50,51,54'),'-Djdk.net.unixdomain.tmpdir=C:/not-a-real-path-csa/socket','-Dwood.world='+str(not opt.no_world).lower(),'-Dwood.baseline='+str(opt.baseline).lower(),'-Djava.io.tmpdir='+natives,'-Xms256m','-Xmx2900m','-XX:ActiveProcessorCount=3','-Dfile.encoding=UTF-8','-Djava.library.path='+natives,'-Djna.tmpdir='+natives,'-Dorg.lwjgl.system.SharedLibraryExtractPath='+natives,'-Dio.netty.native.workdir='+natives,'-Dfabric.log.disableAnsi=true','-Dfabric.skipMcProvider=false','-Dfabric.disableModShuffle=true','-Dfabric.debug.disableErrorGui=true','-Djava.net.useSystemProxies=false','-Dhttp.proxyHost=127.0.0.1','-Dhttp.proxyPort=1','-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=1','-cp',';'.join(str(n) for n in cp),meta['mainClass'],'--demo','--disableMultiplayer','--username','DemoPlayer','--version','1.20.4','--gameDir',out,'--assetsDir',assets,'--assetIndex',idx,'--accessToken','0','--uuid','00000000000000000000000000000000','--userType','legacy','--versionType','release','--width','960','--height','540']
    log=out/'console.log'
    env={key:os.environ[key] for key in ('WINDIR','SYSTEMROOT','COMSPEC','PATHEXT','PROCESSOR_ARCHITECTURE','LOCALAPPDATA','PATH','NUMBER_OF_PROCESSORS') if key in os.environ}
    for key in ('APPDATA','USERPROFILE','CODEX_HOME','TEMP','TMP'):
        folder=out/key;folder.mkdir(exist_ok=True);env[key]=str(folder)
    args.insert(1,'-Duser.home='+env['USERPROFILE'])
    with log.open('wb') as fp:
        proc=sp.Popen(list(map(str,args)),cwd=out,env=env,stdout=fp,stderr=sp.STDOUT,creationflags=sp.CREATE_NO_WINDOW|sp.BELOW_NORMAL_PRIORITY_CLASS)
        try:ret=proc.wait(timeout=opt.timeout)
        except sp.TimeoutExpired:
            proc.terminate();proc.wait(timeout=20);ret=-900
    txt=log.read_text('utf-8',errors='replace')
    lines=[line for line in txt.splitlines() if 'TWPROBE ' in line or 'Stopping!' in line]
    ok=ret==0 and 'TWPROBE PASS failures=0' in txt and 'Stopping!' in txt
    report={'success':ok,'exit':ret,'jar':models,'probe':lines}
    put(out/'result.json',json.dumps(report,indent=2,ensure_ascii=False))
    for line in lines:print(line[:128])
    if ok and opt.baseline:shutil.copy2(out/'model-report.txt',ROOT/'vanilla-models.txt')
    if not ok:print('FAILED',ret,'see',log);print(txt[-2800:]);return 1
    print('OK',out);return 0
if __name__=='__main__':sys.exit(main())
