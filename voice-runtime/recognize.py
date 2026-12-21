"""Length-prefixed mono s16 audio, text replies on stdout. No network, no recordings."""
from pathlib import Path
import sys,struct,os,re
here=Path(__file__).resolve().parent
os.chdir(here)
sys.path.insert(0,str(here/'lib'))
import numpy as np
import sherpa_onnx
engine=sherpa_onnx.OfflineRecognizer.from_sense_voice(model='model.int8.onnx',tokens='tokens.txt',language='zh',use_itn=True,num_threads=4)
def decode(pcm):
    x=np.frombuffer(pcm,dtype='<i2').astype('float32')/32768
    if len(x)<3200:return ''
    x-=x.mean()
    levels=np.sqrt(np.mean(x[:len(x)//320*320].reshape(-1,320)**2,axis=1))
    high=np.percentile(levels,95)
    if high<0.0025 or high<1.65*np.percentile(levels,10) or np.sum(levels>max(0.0017,high*.15))<5:return ''
    x=np.clip(x*min(8,.85/max(abs(x).max(),.00001)),-1,1)
    s=engine.create_stream()
    s.accept_waveform(16000,np.pad(x,(1600,3200)))
    engine.decode_stream(s)
    t=re.sub(r'<\|[^|]*\|>','',s.result.text).strip()
    t=re.sub(r'(?<=[一-鿿0-9]) +(?=[一-鿿0-9])','',t)
    t=re.sub(r'[\r\n\t]+',' ',t)
    if not re.search('[一-鿿a-zA-Z0-9]',t) or re.search(r'(.{2,6})\1{4}',t):return ''
    return t
if __name__=='__main__':
    while True:
        h=sys.stdin.buffer.read(4)
        if len(h)!=4:break
        n=struct.unpack('>I',h)[0]
        if n>1920000 or n%2:break
        data=sys.stdin.buffer.read(n)
        if len(data)!=n:break
        txt=decode(data).encode('utf8')
        sys.stdout.buffer.write(struct.pack('>I',len(txt))+txt)
        sys.stdout.buffer.flush()