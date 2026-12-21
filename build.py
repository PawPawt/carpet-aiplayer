"""Build directly against a local 1.20.4 Fabric intermediary installation, with no downloads."""
from pathlib import Path
import argparse, hashlib, json, os, subprocess, tempfile, zipfile

src = Path(__file__).resolve().parent
args = argparse.ArgumentParser()
args.add_argument('--mc', type=Path, required=True, help='Minecraft root with versions and libraries')
args.add_argument('--instance', required=True, help='Fabric instance folder name under versions')
args.add_argument('--jdk', type=Path, required=True, help='JDK 17+ root containing bin/javac')
args.add_argument('--output-dir', type=Path, default=src/'build', help='Output folder (default: build)')
opt = args.parse_args()
inst = opt.mc/'versions'/opt.instance
manifest = next(f for f in inst.glob('*.json') if f.with_suffix('.jar').is_file())
meta = json.loads(manifest.read_text(encoding='utf-8-sig'))
if meta.get('clientVersion')!='1.20.4':
    args.error('Expected a Fabric 1.20.4 instance with a resolved version manifest')
cp = [next((inst/'.fabric/remappedJars').glob('minecraft-1.20.4-*/client-intermediary.jar')),
      next((inst/'mods').glob('*fabric-carpet-*.jar')), next((inst/'mods').glob('*modmenu-*.jar'))]
for lib in meta['libraries']:
    group,artifact,version,*extra=lib['name'].split(':')
    if extra: continue
    jar=opt.mc/'libraries'/group.replace('.','/')/artifact/version/f'{artifact}-{version}.jar'
    if jar.is_file(): cp.append(jar)
opt.output_dir.mkdir(parents=True, exist_ok=True)
target=opt.output_dir/'carpet-aiplayer-1.20.4-2.2.1.jar'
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
    target.with_suffix('.pending').replace(target)
print(target.name, hashlib.sha256(target.read_bytes()).hexdigest())
