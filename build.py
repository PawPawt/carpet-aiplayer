"""Build directly against a local 1.20.4 Fabric intermediary installation, with no downloads."""
from pathlib import Path
import io, argparse, hashlib, json, os, subprocess, tempfile, zipfile

src = Path(__file__).resolve().parent
args = argparse.ArgumentParser()
args.add_argument('--mc', type=Path, required=True, help='Minecraft root with versions and libraries')
args.add_argument('--instance', required=True, help='Fabric instance folder name under versions')
args.add_argument('--jdk', type=Path, required=True, help='JDK 17+ root containing bin/javac')
args.add_argument('--output-dir', type=Path, default=src/'build', help='Output folder (default: build)')
args.add_argument('--upstream', type=Path, required=True, help='Numen Fabric 1.20.4 0.1.7-beta JAR, used at build time')
opt = args.parse_args()
inst = opt.mc/'versions'/opt.instance
manifest = next(f for f in inst.glob('*.json') if f.with_suffix('.jar').is_file())
meta = json.loads(manifest.read_text(encoding='utf-8-sig'))
assert meta['clientVersion']=='1.20.4'
cp = [next((inst/'.fabric/remappedJars').glob('minecraft-1.20.4-*/client-intermediary.jar')),
      next((inst/'mods').glob('*fabric-carpet-*.jar')), next((inst/'mods').glob('*modmenu-*.jar'))]
numen=opt.upstream
if hashlib.sha256(numen.read_bytes()).hexdigest()!='98aa44d722253934e1f7334f0c4273341c132ea8d8a9b7b47a3e400c3f1be2d6':
    args.error('Wrong upstream JAR. See BUILD.md for version and SHA-256.')
cp.append(numen)
for lib in meta['libraries']:
    group,artifact,version,*extra=lib['name'].split(':')
    if extra: continue
    jar=opt.mc/'libraries'/group.replace('.','/')/artifact/version/f'{artifact}-{version}.jar'
    if jar.is_file(): cp.append(jar)
opt.output_dir.mkdir(parents=True,exist_ok=True)
target=opt.output_dir/'carpet-aiplayer-1.20.4-3.2.0+confirm.1.jar'
with tempfile.TemporaryDirectory(prefix='companion-') as d:
    tmp=Path(d)
    with zipfile.ZipFile(next((inst/'mods').glob('fabric-api-*.jar'))) as z:
        for n in z.namelist():
            if n.endswith('.jar') and any(t in n for t in ('fabric-key-binding-api-v1-','fabric-api-base-','fabric-command-api-v2-','fabric-message-api-v1-','fabric-lifecycle-events-v1-','fabric-networking-api-v1-')):
                path=tmp/Path(n).name
                path.write_bytes(z.read(n))
                cp.append(path)
    (tmp/'classes').mkdir()
    subprocess.run([str(opt.jdk/'bin'/'javac'),'-J-Dfile.encoding=UTF-8','-J-Duser.language=en','-encoding','UTF-8','--release','17','-proc:none','-cp',os.pathsep.join(map(str,cp)),'-d',str(tmp/'classes'),*map(str,sorted((src/'src').rglob('*.java')))],check=True)
    with zipfile.ZipFile(target.with_suffix('.pending'),'w') as jar:
        for folder in (tmp/'classes',src/'resources'):
            for file in sorted(folder.rglob('*')):
                if file.is_file():jar.writestr(zipfile.ZipInfo(file.relative_to(folder).as_posix()),file.read_bytes(),compress_type=zipfile.ZIP_DEFLATED)
        with zipfile.ZipFile(numen) as base:
            plugin=next(n for n in base.namelist() if n.startswith('META-INF/jars/numen_minecraft-'))
            with zipfile.ZipFile(io.BytesIO(base.read(plugin))) as content:
                for archive in (base,content):
                    for item in archive.infolist():
                        name=item.filename
                        if item.is_dir() or name in {plugin,'fabric.mod.json','META-INF/MANIFEST.MF',
                                'com/dwinovo/numen/api/platform/FabricPlatformHelper.class'}:continue
                        if name.startswith('com/dwinovo/numen/api/client/') and name.endswith('.class'):
                            outer=name[:-6].split('$',1)[0]
                            if (src/'src'/(outer+'.java')).is_file(): continue
                        if archive is content:
                            if name=='pack.mcmeta':continue
                            if name.startswith('numen/'):name='bundled-minecraft/'+name
                        # Never redistribute the original mod icons, UI artwork or textures.
                        if name.startswith(('assets/numen/icons/','assets/numen/textures/')) or name.endswith('.png'):
                            if name not in jar.NameToInfo:raise ValueError('Missing replacement '+name)
                            continue
                        if name in jar.NameToInfo:raise ValueError('Duplicate '+name)
                        jar.writestr(zipfile.ZipInfo(name),archive.read(item),compress_type=zipfile.ZIP_DEFLATED)
        data=json.loads((src/'resources/fabric.mod.json').read_text('utf8'))
        assert data['id']=='aiplayer' and set(data['depends'])=={'java','fabric-api','minecraft','fabricloader'}
        assert set(n for n in jar.namelist() if n.endswith('.jar'))=={j['file'] for j in data['jars']}
        assert all(n in jar.NameToInfo for n in data['mixins'])
    target.with_suffix('.pending').replace(target)
print(target.name, hashlib.sha256(target.read_bytes()).hexdigest())
