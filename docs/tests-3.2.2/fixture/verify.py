"""Check the exact artifact, world observations and companion receipts. Only use an isolated demo run."""
import json,sys,re,sqlite3,hashlib
from pathlib import Path
if len(sys.argv)<3:raise SystemExit("python verify.py JAR RUN_DIRECTORY [RETRY_DIRECTORY ...]")
jar=Path(sys.argv[1])
d=Path(sys.argv[2]).resolve()
sha=hashlib.sha256(jar.read_bytes()).hexdigest()
def load_run(d):
    record=json.loads((d/'result.json').read_text(encoding='utf-8'))
    assert record['exit']==0
    assert any(j['id']=='aiplayer' and j['sha256']==sha for j in record['jar'])
    marks=[i.split('TWPROBE ')[1] for i in record['probe'] if 'TWPROBE ' in i]
    checks=[i.split(' ',3)[1:] for i in marks if i.startswith(('PASS ','MISS ')) and 'failures' not in i]
    send=[]
    for mark in marks:
        if mark.startswith('SEND '):
            _,route,k,q=mark.split(' ',3)
            send.append((route,int(k),[q.rstrip('。！!，,') if route=='J' else q]))
        if mark.startswith('FOLLOW '):
            _,k,q=mark.split(' ',2)
            assert int(k)==send[-1][1]
            send[-1][2].append(q)
    assert send and len(send)==len(checks)
    if (d/'config/carpet-aiplayer/allow-all-companion-actions.enabled').is_file():
        assert marks.count("OWNER_ALLOW 8")==len(send)
        assert not any('OTHER CONSENT' in line for line in marks)
    db=next(d.glob('saves/*/numen/numen.db'))
    c=sqlite3.connect(db.as_uri()+'?mode=ro',uri=True)
    ordered=[]
    for seq,body in c.execute('select seq,body from stream_rows order by seq'):
        msg=json.loads(body).get('message',{}).get('content','')
        if isinstance(msg,str):
            q=re.findall('<query [^>]*>(.*?)</query>',msg,re.S)
            if q:ordered.append(dict(request=q[-1],results=[],text=[],scripts=[],labels=[]))
        elif isinstance(msg,list) and ordered:
            for item in msg:
                if item['type']=='text':ordered[-1]['text'].append(item['text'])
                if item['type']=='tool_use':
                    ordered[-1]['scripts'].append(item['input'].get('code',''))
                    ordered[-1]['labels'].append(item['input'].get('description',''))
                if item['type']=='tool_result':ordered[-1]['results'].append(json.loads(item['content']))
    c.close()
    assert len(ordered)==sum(len(item[2]) for item in send)

    assert any(s.startswith('FINISH ') for s in marks)
    missed={tuple(s.split(' ')[1:3]) for s in marks if s.startswith('MISS ')}
    assert bool(record['success'])== (not missed)
    return marks,checks,send,ordered,missed
marks,checks,send,ordered,missed=load_run(d)
for folder in sys.argv[3:]:
    _,retry_checks,retry_send,retry_ordered,failed=load_run(Path(folder).resolve())
    assert not failed
    pos=0
    for triplet,check in zip(retry_send,retry_checks):
        key=tuple(check[:2])
        assert key in missed and triplet in send
        idx=send.index(triplet)
        assert tuple(checks[idx][:2])==key
        offset=sum(len(v[2]) for v in send[:idx])
        n=len(triplet[2])
        assert [x['request'] for x in ordered[offset:offset+n]]==triplet[2]
        checks[idx]=check
        ordered[offset:offset+n]=retry_ordered[pos:pos+n]
        pos+=n
        missed.remove(key)
        print('rechecked',key)
assert not missed,missed
receipts={0:'AP_LOG:4:1:0:1',1:'DELIVERY_DONE',2:'AP_CROP:1:1',3:'AP_ARRIVE',4:'AP_GIVE:3:3',5:'AP_NO_BOX',6:'AP_LOG:3:0:0:0',7:'stdout:',8:'DELIVERY_DONE',9:'AP_GIVE:3:3',10:'AP_LOG:6:0:0:0',11:'AP_SHORT:1:3',12:'',13:'AP_LOG:4:0:0:0',14:'DELIVERY_DONE',15:'AP_ORCHARD:3:',16:'AP_ORCHARD:1:4:SAP',22:'AP_LOG:4:0:0:0',24:'CRAFT_DONE',25:'AP_ORCHARD:0:0:STOCK',26:'AP_NEAR',27:'AP_ORCHARD:0:0:AXE',28:'AP_NEAR'}
idx=0
for (route,k,qs),(rt,t,world) in zip(send,checks):
    turns=ordered[idx:idx+len(qs)]
    idx+=len(qs)
    assert route==rt and int(t)==k and 'ground=[]' in world,(route,k,world)
    assert [o['request'] for o in turns]==qs,(route,k,qs,[o['request'] for o in turns])
    res=[r for o in turns for r in o['results']]
    text=' '.join(s for o in turns for s in o['text'])
    r='\n'.join(x['message'] for x in res if x.get('success'))
    assert (receipts.get(k,'') in r or k==0 and 'AP_ORCHARD:1:4:OK' in r) and 'AP_PARTIAL' not in r,(route,k,text,r[-170:])
    if k<17 or k in (22,25,27) or k>=30:
        assert text and all(v['success'] for v in res),(route,k,text,str(res)[-160:])
        assert len(res)==sum(len(o['scripts']) for o in turns)
    if k in (1,8,14):assert '交到你背包' in text and 'SCAN_END' in r
    if k==4:assert '已交到你背包' in text
    if k==5:assert sum(m.startswith('UI_OK') for m in marks)==4
    if k==7:assert all(x in r and x in text for x in ['-56.5','116','71.5']),(text,r)
    if k==9:assert '没有确认' in text
    if k==12:assert not res and '未移动' in text
    if k==15:assert 'expected=21 chest=21 held=0 planted=true' in world and 'AP_ORCHARD:3:21:OK' in r
    if k==16:assert '树苗不足' in text
    if k in (17,18,19):
        n=3 if k==18 else 1
        assert any(f'STOP_AUDIT busy=false rounds={n} ' in l for l in marks)
        assert ('chest=21 held=0 planted=true' if n==3 else 'chest=4 held=0 planted=false') in world
    if k in (23,29):
        assert not turns[0]['scripts'] and '？' in text and turns[1]['scripts']
    if k==25:assert '单箱' in text and '双箱' in text and '3456' in text
    if k==27:assert '缺少制作木斧的材料' in text
    if k in (21,26,28):
        pins=set(re.findall('AP_PIN:[a-z_]+(?::[-0-9]+){6}',r))
        assert len(pins)==1,pins
    if k==36:
        scripts=[s for o in turns for s in o['scripts']]
        decisions=[v for s in scripts for v in re.findall("choice='(SEARCH|WAIT|FINISH)'",s)]
        assert len(decisions)==2 and r.count('AP_REVIEW:')==2,decisions
        assert not any('模型不可用' in str(o.get('labels',[])) for o in turns)
        assert 'AP_MISSING:5:4' in r and 'AP_ORCHARD:1:4:NEXT' in r and 'AP_ORCHARD:2:8:OK' in r,(r[-200:],text)
    if 30<=k<=35:
        actual=re.findall(r'AP_(?:(?:CROP|GIVE|SHORT):\d+:\d+|LOG:\d+:\d+:\d+:\d+)',r)
        assert actual=={30:['AP_CROP:1:1','AP_GIVE:3:3'],31:['AP_GIVE:3:3','AP_CROP:1:1'],32:['AP_SHORT:1:3'],33:['AP_CROP:0:0'],34:['AP_CROP:1:1','AP_LOG:6:0:0:0','AP_GIVE:3:3'],35:['AP_CROP:1:1','AP_LOG:0:0:0:0']}[k],actual
        if k in (32,33,35):assert '未执行后续步骤' in text
print('OK',len(send),'cases',len(ordered),'requests',sha)
