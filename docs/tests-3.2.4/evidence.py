import json,sqlite3,sys,zipfile,hashlib,re
from pathlib import Path
repo,jar,work=map(Path,sys.argv[1:4])
dst=repo/'docs/tests-3.2.4'
dst.mkdir(exist_ok=True,parents=True)
sha=hashlib.sha256(jar.read_bytes()).hexdigest()
with zipfile.ZipFile(jar) as z,zipfile.ZipFile(repo/'downloads/carpet-aiplayer-1.20.4-3.2.3.jar') as old:
 names=z.namelist()
 assert not any('paipai/'+n+'.class' in names for n in ('SkillPlan','ForestPlan','DeliveryPlan','SpokenTasks','Replan','LocalTasks','Skills','Jobs','Planner','LocalIntent'))
 assert 'companion-zh.txt' not in names
 skills=[n for n in old.namelist() if '/skills/' in n]
 assert len(skills)>0 and all(old.read(n)==z.read(n) for n in skills)
 print('upstream',len(skills),'same')
for pair in sys.argv[4:]:
 n,label=pair.split(':')
 run=Path((work/n/'latest.txt').read_text('utf8').strip())
 rec=json.loads((run/'result.json').read_text('utf8'))
 assert rec['exit']==0
 assert any(j['id']=='aiplayer' and j['sha256']==sha for j in rec['jar'])
 rows=[x.split("TWPROBE ",1)[1] for x in rec['probe'] if 'TWPROBE ' in x]
 rows=[x for x in rows if x.startswith(('PASS','MISS','SEND','JOURNAL','EXIT','REOPEN','FAIL','FINISH','OWNER_ALLOW','SETTLE'))]
 assert len([x for x in rows if x.startswith('JOURNAL')])==3
 db=next(run.glob('saves/*/numen/numen.db'))
 c=sqlite3.connect(db.as_uri()+'?mode=ro',uri=True)
 evidence=[]
 for i,body in c.execute('select seq,body from stream_rows order by seq'):
  msg=json.loads(body).get('message',{}).get('content',[])
  if not isinstance(msg,list):continue
  for v in msg:
   if v['type']=='tool_use':
    code=v['input'].get('code',v['input'].get('query',''))
    evidence.append(str(i)+' '+v['name']+'\n'+code.strip())
   elif v['type']=='tool_result':
    evidence.append(str(i)+' '+str(v['content'])[:600])
 records=list(run.glob('config/carpet-aiplayer/pending-v2/*/*/*.json'))
 out='\n'.join(['sha256 '+sha,*rows,'pending '+str(len(records)),'',*evidence])+'\n'
 assert not re.search('Sophrine|[A-Z]:[\\\\/]|[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-',out)
 (dst/(label+'.txt')).write_bytes(('\n'.join(x.rstrip() for x in out.splitlines())+'\n').encode())
 print(label,len(records),[x[:24] for x in rows if x.startswith(('MISS','PASS','EXIT'))])