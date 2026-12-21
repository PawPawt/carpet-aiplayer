import os,subprocess as sp,concurrent.futures as ft,sys
from pathlib import Path
r=Path(__file__).resolve().parent
build=Path(sys.argv[1]).resolve()
src=build/'src'
out=build/'gpu'
def compile(p):
 obj=out/(p.stem+'.o')
 flags=['g++','-std=c++17','-DQWEN_STATIC','-DGGML_SHARED','-O3','-march=native','-ffunction-sections','-fdata-sections','-I'+str(build/'include13368'),'-I'+str(src/'src'),'-I'+str(src),'-I'+str(build/'bin'),'-c',str(p),'-o',str(obj)]
 res=sp.run(flags,stdout=sp.PIPE,stderr=sp.STDOUT,cwd=out)
 (r/(p.stem+'.log')).write_bytes(res.stdout)
 if res.returncode!=0:print(res.stdout.decode('utf8','replace')[:870])
 return obj if res.returncode==0 else None
with ft.ThreadPoolExecutor(4) as pool:
 objs=list(pool.map(compile,[src/'tools/qwen-tts.cpp',src/'src/qwen.cpp',src/'src/pipeline-tts.cpp',src/'src/pipeline-codec.cpp']))
assert all(objs)
res=sp.run(['g++','-O3','-static-libgcc','-static-libstdc++','-Wl,--gc-sections',*map(str,objs),'ggml.dll','ggml-base.dll','-o','qwen-speak.exe'],cwd=out,stdout=sp.PIPE,stderr=sp.STDOUT)
(r/'link.log').write_bytes(res.stdout)
print(res.returncode,res.stdout.decode('utf8','replace')[:1100])
