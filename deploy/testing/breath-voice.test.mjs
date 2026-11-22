import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const code=fs.readFileSync(new URL('../../portal/tools/breath-voice.js',import.meta.url),'utf8');
function setup(voices=[{localService:true,lang:'zh-CN'}]){
  const events={},winEvents={},spoken=[];let canceled=0;
  const button={addEventListener(k,f){events[k]=f;},setAttribute(){}};
  const document={hidden:false,addEventListener(k,f){events[k]=f;}};
  const window={speechSynthesis:{getVoices:()=>voices,cancel(){canceled++;},speak(u){spoken.push(u);}},SpeechSynthesisUtterance:function(t){this.text=t;},addEventListener(k,f){winEvents[k]=f;}};
  vm.runInNewContext(code,{window,document});
  return {voice:window.createBreathVoice(button),events,winEvents,document,spoken,get canceled(){return canceled;}};
}
test('voice defaults on but explicit practice start required; fixed phases never accumulate',()=>{
  const h=setup();h.voice.phase('吸气');assert.equal(h.spoken.length,0);
  h.voice.start();h.voice.phase('吸气');h.voice.phase('吸气');h.voice.phase('呼气');
  assert.deepEqual(h.spoken.map(u=>u.text),['吸气','呼气']);assert.ok(h.canceled>=4);
  h.events.click();h.voice.phase('吸气');assert.equal(h.spoken.length,2);
  h.voice.stop();h.voice.start();h.voice.phase('呼气');assert.equal(h.spoken.length,2);
  h.events.click();h.voice.phase('吸气');assert.equal(h.spoken.length,3);
});
test('remote or non-Chinese voices never synthesize; unknown text ignored',()=>{
  for(const voices of [[],[{localService:false,lang:'zh-CN'}],[{localService:true,lang:'en-US'}]]){
    const h=setup(voices);h.voice.start();h.voice.phase('吸气');assert.equal(h.spoken.length,0);
  }
  const h=setup();h.voice.start();h.voice.phase('private text');assert.equal(h.spoken.length,0);
});
test('background and pagehide cancel and require another start',()=>{
  const h=setup();h.voice.start();h.voice.phase('吸气');
  h.document.hidden=true;h.events.visibilitychange();h.document.hidden=false;h.voice.phase('呼气');
  assert.equal(h.spoken.length,1);h.voice.start();h.voice.phase('吸气');assert.equal(h.spoken.length,2);
  h.winEvents.pagehide();h.voice.phase('呼气');assert.equal(h.spoken.length,2);
});
