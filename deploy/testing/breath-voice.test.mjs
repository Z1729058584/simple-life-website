import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const code=fs.readFileSync(new URL('../../portal/tools/breath-voice.js',import.meta.url),'utf8');
function setup(){
 const events={},winEvents={},played=[],clips=[];let phase='吸气',rejection;
 const button={addEventListener(k,f){events[k]=f;},setAttribute(k,v){this[k]=v;}};
 const document={hidden:false,addEventListener(k,f){events[k]=f;}};
 class Audio{constructor(){this.paused=true;clips.push(this);}pause(){this.paused=true;}play(){this.paused=false;played.push(this.src);return {catch(fn){rejection=fn;}};}}
 const window={Audio,addEventListener(k,f){winEvents[k]=f;}};
 vm.runInNewContext(code,{window,document});
 return {voice:window.createBreathVoice(button,()=>phase),button,events,winEvents,document,played,clips,set phase(v){phase=v;},reject(){rejection?.();}};
}
test('start plays synchronously under user gesture; no startup audio or phase queue',()=>{
 const h=setup();assert.equal(h.button['aria-pressed'],'true');assert.equal(h.played.length,0);
 h.voice.start();assert.deepEqual(h.played,['/tools/audio/inhale.wav']);
 h.voice.phase('吸气');h.voice.phase('呼气');h.voice.phase('呼气');
 assert.deepEqual(h.played,['/tools/audio/inhale.wav','/tools/audio/exhale.wav']);
 assert.equal(h.clips[0].paused,true);
});
test('reenabling immediately plays actual phase without restarting practice',()=>{
 const h=setup();h.voice.start();h.events.click();h.phase='呼气';
 h.voice.phase('呼气');assert.equal(h.played.length,1);
 h.events.click();assert.equal(h.played.at(-1),'/tools/audio/exhale.wav');assert.equal(h.played.length,2);
 h.events.click();h.voice.stop();h.voice.start();assert.equal(h.played.length,2);
});
test('background and end pause both clips and require new start',()=>{
 const h=setup();h.voice.start();h.document.hidden=true;h.events.visibilitychange();
 assert.ok(h.clips.every(a=>a.paused));h.document.hidden=false;h.voice.phase('呼气');assert.equal(h.played.length,1);
 h.voice.start();h.winEvents.pagehide();assert.ok(h.clips.every(a=>a.paused));
});
test('playback failure is visible and stale failures do not overwrite muted state',()=>{
 const h=setup();h.voice.start();h.reject();assert.match(h.button.textContent,/未播放/);
 h.events.click();h.reject();assert.equal(h.button.textContent,'语音提示：关');
});
test('two fixed local audio files are nonempty PCM and CSP allows only same-origin media',()=>{
 for(const name of ['inhale','exhale']){
  const b=fs.readFileSync(new URL(`../../portal/tools/audio/${name}.wav`,import.meta.url));
  assert.equal(b.toString('ascii',0,4),'RIFF');assert.equal(b.toString('ascii',8,12),'WAVE');assert.ok(b.length>10000);
  assert.ok(b.subarray(1000).some(v=>v!==0));
 }
 for(const name of ['dark_ease','urge_firstaid'])assert.match(fs.readFileSync(new URL(`../../portal/tools/${name}/index.html`,import.meta.url),'utf8'),/media-src 'self'; connect-src 'none'/);
 assert.doesNotMatch(code,/speechSynthesis|https?:|fetch\(|getUserMedia/);
});
