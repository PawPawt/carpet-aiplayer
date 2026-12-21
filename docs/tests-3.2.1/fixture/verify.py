from pathlib import Path
import hashlib,sys,re,json,sqlite3
root=Path(__file__).parent
if len(sys.argv)!=4 or sys.argv[2] not in ('trees','panels','commands','pack','confirm'):raise SystemExit('verify.py JAR {trees,panels,commands,pack,confirm} RUN_DIRECTORY')
jar=Path(sys.argv[1])
sha=hashlib.sha256(jar.read_bytes()).hexdigest()
docs=root/'verified'
docs.mkdir(exist_ok=True)
def evidence(name):
 d=Path(sys.argv[3]).resolve()
 assert (root/'runs').resolve() in d.parents
 record=json.loads((d/'result.json').read_text(encoding='utf-8'))
 assert record['success'] and record['exit']==0
 assert any(j['id']=='aiplayer' and j['sha256']==sha for j in record['jar'])
 marks=[i.split('TWPROBE ')[1] for i in record['probe'] if "TWPROBE " in i]
 send=[i.split(' ',3)[1:] for i in marks if i.startswith('SEND ')]
 checks=[i.split(' ',3)[1:] for i in marks if i.startswith('PASS ') and not 'failures' in i]
 db=next(d.glob('saves/*/numen/numen.db'))
 c=sqlite3.connect(db.as_uri()+'?mode=ro',uri=True)
 ordered=[]
 for seq,body in c.execute('select seq,body from stream_rows order by seq'):
  msg=json.loads(body).get('message',{}).get('content','')
  if isinstance(msg,str):
   q=re.findall('<query [^>]*>(.*?)</query>',msg,re.S)
   if q:ordered.append(dict(request=q[-1],results=[],text=[],scripts=[]))
  elif isinstance(msg,list) and ordered:
   for item in msg:
    if item['type']=='text': ordered[-1]['text'].append(item['text'])
    if item['type']=='tool_use':ordered[-1]['scripts'].append(item['input'].get('code',''))
    if item['type']=='tool_result':ordered[-1]['results'].append(json.loads(item['content']))
 assert len(ordered)==len(send)==len(checks),(len(ordered),len(send),len(checks))
 lines=['# '+name, 'sha256 '+sha,'installed mods '+str(len(record['jar']))]+[i for i in marks if i.startswith('UI_OK')]
 if name=='confirm':assert len(lines)==7
 if name=='trees':lines += [i for i in marks if i.startswith(('GROW ','REPLANT ','DEPOSIT ','STOP_SENT ','STOP_AUDIT ','LEAF_TICKS '))]
 receipts={0:'AP_LOG:4:1:0:1',1:'DELIVERY_DONE',2:'AP_CROP:1:1',3:'AP_ARRIVE',4:'AP_GIVE:3:3',5:'AP_NO_BOX',6:'AP_LOG:3:0:0:0',7:'stdout:',8:'DELIVERY_DONE',9:'AP_GIVE:3:3',10:'AP_LOG:6:0:0:0',11:'AP_SHORT:1:3',12:'',13:'AP_LOG:4:0:0:0',14:'DELIVERY_DONE',15:'AP_ORCHARD:3:',16:'AP_ORCHARD:1:4:SAP'}
 for (route,k,q),(rt,t,world),o in zip(send,checks,ordered):
  k=int(k)
  assert route==rt and k==int(t) and o['request']==(q.rstrip('。！!，,') if route=='J' else q) and 'ground=[]' in world,(route,k,q,o['request'],world)
  if k==17:
   assert any('STOP_SENT' in x for x in marks)
   assert any('STOP_AUDIT busy=false rounds=1 grown=1' in x and 'chest=4 held=0 planted=false ground=[]' in x for x in marks)
   lines+=['',f'PASS {route} {k}  {q}',world,'/ai stop (cancelled on purpose)']
   continue
  res=o['results'];text=' '.join(o['text']);assert text and all(r['success'] for r in res),(route,k,text,str(res)[-220:])
  r='\n'.join(x['message'] for x in res)
  assert receipts[k] in r and 'AP_PARTIAL' not in r and len(res)==len(o['scripts']),(route,k,text,r[-100:])
  if k in (1,8,14):assert '交到你背包' in text and 'SCAN_END' in r
  if k==4:assert '已交到你背包' in text
  if k==9:assert '没有确认' in text
  if k==12:assert not res and '未移动' in text
  if k==7:assert all(x in r and x in text for x in ['-56.5','116','71.5']),(text,r)
  if k in (15,16):
   rounds=re.findall('AP_ROUND:([0-9]+):([0-9]+):([0-9]+)',r)
   assert len(res)==(3 if k==15 else 2) and len(rounds)==(3 if k==15 else 1),(rounds,r[-300:])
   total=0
   for i,(number,delta,held) in enumerate(rounds,1):
    total+=int(delta)
    assert int(number)==i and int(held)==total and int(delta)>0
   if k==15:
    assert f'expected={total} chest={total} held=0 planted=true' in world and 'AP_ORCHARD:3:'+str(total)+':OK' in r
   else:assert '树苗不足' in text
   world+=' rounds='+str(rounds)
  if k in (0,13):
   digs=r.count('minecraft.dig:')
   world=world.replace(' sneak=false','')+f' digReceiptCount={digs}'
  lines+=['',f'PASS {route} {k}  {q}',world,'Lua × '+str(len(res))+'  '+receipts[k],text]
  for idx,script in enumerate(o['scripts']):
   if (route=='workspace' or name=='confirm') and script:
    dest=docs/'lua';dest.mkdir(exist_ok=True)
    assert not re.search(r'[A-Z]:\\|token=|Users/',script)
    (dest/f'{k:02d}-{idx+1}.lua').write_text(script+'\n',encoding='utf8')
 (docs/(name+'.txt')).write_text('\n'.join(lines)+'\n',encoding='utf8')
 print(name,len(send),'passed with receipts')
 return [(r,k) for r,k,q in send]
evidence(sys.argv[2])
