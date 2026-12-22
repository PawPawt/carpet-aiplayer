"""Verify one isolated run and export only probe assertions and numeric receipts."""
from pathlib import Path
import sys,json,sqlite3,hashlib,re
jar,run,out=map(Path,sys.argv[1:])
record=json.loads((run/'result.json').read_text('utf8'))
digest=hashlib.sha256(jar.read_bytes()).hexdigest()
assert record['success'] and record['exit']==0
assert any(item['id']=='aiplayer' and item['sha256']==digest for item in record['jar'])
rows=[line.split('TWPROBE ',1)[-1] for line in record['probe'] if 'TWPROBE ' in line]
assert 'PASS failures=0' in rows
assert not any(line.startswith(('MISS ','FAIL ')) for line in rows)
keep=('QUEUE ','SEND ','EXIT ','PASS ','GROW ','REOPEN ','DEPOSIT ','REPLANT ','STOP_','OWNER_ALLOW ')
notes=[x for x in rows if x.startswith(keep)]
db=next((run/'saves').glob('*/numen/numen.db'))
c=sqlite3.connect(db.resolve().as_uri()+'?mode=ro',uri=True)
receipts=[]
for seq,row in c.execute("select seq,body from stream_rows order by seq"):
    content=json.loads(row).get('message',{}).get('content','')
    if not isinstance(content,list):continue
    for v in content:
        if v['type']=='tool_use':
            label=v['input'].get('description','')
            if label.startswith(('本地模型','模型重新规划','固定树位','按配方')):
                receipts.append(f'{seq} {label}')
        if v['type']=='tool_result':
            data=json.loads(v['content'])
            for msg in data.get('message','').splitlines():
                if re.fullmatch(r'AP_[A-Z_]+(?::[a-zA-Z0-9_-]+)*|DELIVERY_DONE|CRAFT_DONE',msg):
                    receipts.append(f'{seq} {msg}')
c.close()
files=list((run/'saves').glob('*/carpet-aiplayer/tasks-v1/*/*.json'))
assert len(files)==int(any(x.startswith('EXIT ') for x in rows)),files
if files:
    saved=json.loads(files[0].read_text('utf8'))
    assert 'minecraft.' not in json.dumps(saved) and 'local m=' not in str(saved)
    if saved.get('plan'):
        assert saved['plan']['index']==1 and saved['plan']['started']
    else:assert len(saved['tree']['coords'])==6
if any(x.startswith('PASS reopen ') for x in rows):
    assert not any(x.startswith('SEND ') for x in rows)
    start=next(i for i,x in enumerate(receipts) if '1/2' in x and '取1个苹果' in x and '取3个铁锭' in x)
    assert sum('AP_GIVE:1:1' in x for x in receipts[start:])==1
    assert sum('AP_GIVE:3:3' in x for x in receipts[start:])==1
if any(x.startswith('PASS treeReopen ') for x in rows):
    assert not any(x.startswith('SEND ') for x in rows)
    # The fixture sends stop after seeing the last sapling. The last Lua may still be collecting leaves.
    assert sum('AP_ROUND:' in x for x in receipts)>=2
    for i in range(1,4):
        deposit=next(j for j,x in enumerate(rows) if x.startswith(f'DEPOSIT {i} ') and 'before_replant=true' in x)
        planted=next(j for j,x in enumerate(rows) if x.startswith(f'REPLANT {i} ') and 'held=0' in x)
        assert deposit<planted
    assert any(x.startswith('STOP_AUDIT busy=false') and 'ground=[]' in x and 'planted=true' in x for x in rows)
if any(re.match(r'PASS \S+ 41 ',x) for x in rows):
    assert any('扩大搜索' in x for x in receipts)
    assert any('AP_SHORT:1:3' in x for x in receipts)
if any(re.match(r'PASS \S+ 44 ',x) for x in rows):
    assert any('AP_GIVE:64:64' in x for x in receipts) and any('AP_GIVE:6:6' in x for x in receipts)
out.write_bytes(('\n'.join(['SHA256 '+digest,*notes,'CHECKPOINTS '+str(len(files)),'','Lua',*receipts])+'\n').encode())
print(out.name,len(notes),len(receipts),'OK')