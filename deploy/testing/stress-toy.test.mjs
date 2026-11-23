import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const html=fs.readFileSync(new URL('../../portal/tools/stress_toy/index.html',import.meta.url),'utf8');
const script=html.match(/<script>([\s\S]*?)<\/script>/)[1];
function harness(){
 const nodes=new Map(),events={},windowEvents={},frames=new Map(),captures=new Set(),calls={closed:0,created:0,vibrations:[],draws:0};let id=0;
 const graphics=new Proxy({}, {get:(o,k)=>o[k]??(o[k]=(...args)=>{calls.draws++;if(k==='beginPath')calls.path=[];if(k==='quadraticCurveTo'){calls.path.push(args.slice(0,2));if(calls.path.length===72)calls.lastDoughPath=calls.path.slice();}return {addColorStop(){}};})});
 function node(){return {style:{},events:{},clientWidth:320,clientHeight:640,classList:{add(){},remove(){}},addEventListener(k,v){this.events[k]=v;},setAttribute(k,v){this[k]=v;},getAttribute(){return this.mat;},getBoundingClientRect(){return {left:0,top:0};},getContext(){return graphics;},setPointerCapture(i){captures.add(i);},hasPointerCapture(i){return captures.has(i);},releasePointerCapture(i){captures.delete(i);}};}
 const mats=['dough','bubble','paper'].map(mat=>Object.assign(node(),{mat}));
 const document={hidden:false,getElementById(k){if(!nodes.has(k))nodes.set(k,node());return nodes.get(k);},querySelectorAll(){return mats;},createElement:node,addEventListener(k,v){events[k]=v;}};
 const param={setValueAtTime(){},exponentialRampToValueAtTime(){}};
 const audioNode=()=>({frequency:param,gain:param,Q:{},connect(){},start(){},stop(){}});
 class Audio{constructor(){calls.created++;this.sampleRate=100;this.state='running';this.currentTime=0;}createOscillator(){return audioNode();}createGain(){return audioNode();}createBufferSource(){return audioNode();}createBiquadFilter(){return audioNode();}createBuffer(){return {getChannelData(){return new Float32Array(40);}};}close(){calls.closed++;return Promise.resolve();}}
 const context=vm.createContext({document,window:{devicePixelRatio:1,innerWidth:320,innerHeight:640,AudioContext:Audio,addEventListener(k,v){windowEvents[k]=v;}},navigator:{vibrate(v){calls.vibrations.push(v);}},location:{assign(v){calls.destination=v;}},requestAnimationFrame(fn){frames.set(++id,fn);return id;},cancelAnimationFrame(i){frames.delete(i);},setTimeout,clearTimeout,performance:{now:()=>100},Map,Math,Float32Array});
 vm.runInContext(script.replace('  resize();\n  resume();','  window.testDough=D;\n  resize();\n  resume();'),context);return {nodes,events,windowEvents,frames,captures,calls,document,mats,dough:context.window.testDough};
}
test('three materials render without startup audio',()=>{
 const h=harness();assert.equal(h.calls.created,0);assert.equal(h.frames.size,1);
 for(const mat of h.mats){mat.events.click();const [id,frame]=[...h.frames][0];h.frames.delete(id);frame(100);assert.equal(h.frames.size,1);}
 assert.ok(h.calls.draws>0);assert.equal(h.nodes.get('stage').width,320);
});
test('background closes audio, releases capture and cancels animation; resume is single',()=>{
 const h=harness(),canvas=h.nodes.get('stage');canvas.events.pointerdown({pointerId:7,clientX:160,clientY:270,preventDefault(){}});
 assert.equal(h.calls.created,1);assert.ok(h.captures.has(7));h.document.hidden=true;h.events.visibilitychange();
 assert.equal(h.calls.closed,1);assert.equal(h.captures.size,0);assert.equal(h.frames.size,0);assert.equal(h.calls.vibrations.at(-1),0);
 h.document.hidden=false;h.events.visibilitychange();h.windowEvents.pageshow();assert.equal(h.frames.size,1);assert.equal(h.calls.created,1);
 h.windowEvents.pagehide();assert.equal(h.frames.size,0);
});
test('muted contact does not create audio; capture loss and Escape leave safely',()=>{
 const h=harness();h.nodes.get('btnSound').events.click.call(h.nodes.get('btnSound'));
 const canvas=h.nodes.get('stage');canvas.events.pointerdown({pointerId:1,clientX:1,clientY:1,preventDefault(){}});assert.equal(h.calls.created,0);
 canvas.events.lostpointercapture({pointerId:1});assert.equal(h.captures.size,0);
 h.events.keydown({key:'Escape'});assert.equal(h.calls.destination,'../');assert.equal(h.frames.size,0);
});
test('zero-storage page blocks network, preserves zoom and exposes back navigation',()=>{
 assert.doesNotMatch(html,/localStorage|sessionStorage|fetch\s*\(|XMLHttpRequest|sendBeacon|analytics|innerHTML|maximum-scale/);
 assert.match(html,/connect-src 'none'/);assert.match(html,/id="backTools" href="\.\.\/"/);assert.match(html,/safe-area-inset-bottom/);
});
test('grab pulls a local region, retains sculpted shape after release, reset restores it',()=>{
 const h=harness(),canvas=h.nodes.get('stage'),d=h.dough;
 assert.ok(d?.nodes.length===72);
 const before=d.nodes.map(n=>({x:n.x,y:n.y}));let time=100;
 function step(count){for(let i=0;i<count;i++){const [id,fn]=[...h.frames][0];h.frames.delete(id);fn(time+=16);}}
 const down=(id,x,y)=>canvas.events.pointerdown({pointerId:id,clientX:x,clientY:y,preventDefault(){}});
 down(1,250,280);canvas.events.pointermove({pointerId:1,clientX:295,clientY:180,preventDefault(){}});step(100);
 assert.equal(d.grabs.size,1);assert.ok(d.nodes.some((n,i)=>Math.hypot(n.x-before[i].x,n.y-before[i].y)>25));
 canvas.events.pointerup({pointerId:1});step(200);assert.equal(d.grabs.size,0);
 assert.ok(d.nodes.some((n,i)=>Math.hypot(n.x-before[i].x,n.y-before[i].y)>20));
 assert.ok(d.nodes.every(n=>Number.isFinite(n.x)&&Number.isFinite(n.y)&&n.x>=18&&n.x<=302));
 const draws=h.calls.draws;
 h.nodes.get('btnReset').events.click();assert.ok(d.nodes.every((n,i)=>Math.hypot(n.x-before[i].x,n.y-before[i].y)<0.001));
 assert.ok(h.calls.draws>draws,'reset draws immediately before any RAF');
 assert.equal(h.calls.lastDoughPath.length,72);
 assert.ok(h.calls.lastDoughPath.every(([x,y])=>Math.abs(Math.hypot(x-d.cx,y-d.cy)-d.R)<0.001),'immediate rendered outline is circular');
 step(120);
 const radii=d.nodes.map(n=>Math.hypot(n.x-d.cx,n.y-d.cy));
 assert.ok(Math.max(...radii)-Math.min(...radii)<0.01,'later frames remain circular');
 down(2,70,280);down(3,250,280);assert.equal(d.grabs.size,2);
 canvas.events.pointermove({pointerId:2,clientX:24,clientY:230,preventDefault(){}});
 canvas.events.pointermove({pointerId:3,clientX:296,clientY:330,preventDefault(){}});step(80);
 canvas.events.pointerup({pointerId:2});assert.equal(d.grabs.size,1);assert.ok(d.grabs.has(3));
 canvas.events.pointermove({pointerId:3,clientX:260,clientY:400,preventDefault(){}});step(40);
 assert.ok(d.nodes.every(n=>Number.isFinite(n.x)&&Number.isFinite(n.y)));
 h.windowEvents.pagehide();assert.equal(d.grabs.size,0);assert.equal(h.captures.size,0);
});
