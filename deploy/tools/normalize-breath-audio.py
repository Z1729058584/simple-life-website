"""Normalize the two fixed, locally synthesized prompts; never changes device volume."""
from pathlib import Path
import hashlib,struct,wave,io
root=Path(__file__).resolve().parents[2]/'portal/tools/audio'
sources={'inhale.wav':'36e98fe61e15c04968da522e07bc667d52736916911e65ad1809adec83e67fec','exhale.wav':'5e511456be43bba952553753d16fa5af59c855168d175f815c7d36b6a0de14e9'}
for name,expected in sources.items():
    p=root/name;raw=p.read_bytes()
    with wave.open(io.BytesIO(raw),'rb') as w:
        assert (w.getnchannels(),w.getsampwidth(),w.getframerate())==(1,2,22050)
        values=struct.unpack('<'+'h'*w.getnframes(),w.readframes(w.getnframes()))
    peak=max(map(abs,values))
    if peak==26214:
        print(name,'already normalized');continue
    assert hashlib.sha256(raw).hexdigest()==expected,'Unexpected input; do not overwrite'
    gain=26214/peak
    pcm=struct.pack('<'+'h'*len(values),*(round(x*gain) for x in values))
    with wave.open(str(p),'wb') as w:
        w.setnchannels(1);w.setsampwidth(2);w.setframerate(22050);w.writeframes(pcm)
    print(name,'peak=26214; gain='+str(round(gain,3)))
