import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import fs from 'node:fs';
const root=new URL('../../',import.meta.url),read=p=>fs.readFileSync(new URL(p,root),'utf8');
const context=vm.createContext({window:{}});vm.runInContext(read('portal/tools/storage-safety.js'),context);
const safety=context.window.lifeToolSafety;
test('stored attacks are escaped at the actual recent-record rendering boundary',()=>{
 const attack='<img src=x onerror="alert(document.cookie)"><script>alert(1)</script>';
 const store=safety.urge({records:[{t:Date.now(),kind:'delay',outcome:'passed',before:null,after:0,text:attack,triggers:['<svg onload=alert(1)>','深夜']}]});
 assert.equal(store.records[0].text,attack);assert.deepEqual([...store.records[0].triggers],['深夜']);
 const page=read('portal/tools/urge_firstaid/index.html');
 const fn=page.slice(page.indexOf('  function renderStats(){'),page.indexOf("  $('#btnStatsBack')"));
 const nodes=new Map();const node=()=>({innerHTML:'',style:{},appendChild(){}});
 const render=vm.createContext({store,lifeToolSafety:safety,DAY:86400000,Date,Math,weekRecords:()=>store.records,streakDays:()=>0,pad:String,fmtWhen:()=> 'synthetic date',document:{createElement:node},$:selector=>{if(!nodes.has(selector))nodes.set(selector,node());return nodes.get(selector);}});
 vm.runInContext(fn+';renderStats();',render);
 const html=nodes.get('#recentList').innerHTML;
 assert.ok(html.includes('&lt;img'));assert.ok(html.includes('&lt;script&gt;'));
 assert.ok(!html.includes('<img'));assert.ok(!html.includes('<script>'));
});
test('malformed schemas, numbers, enums and prototype keys cannot enter rendering',()=>{
 for(const value of [null,[],{},'bad',42])assert.equal(safety.urge(value).records.length,0);
 const result=safety.urge({records:[null,{t:0,kind:'sos',before:'<svg>',after:0,outcome:'passed'}],checks:JSON.parse('{"__proto__":[1],"2026-11-05":["phone","<img>",-1,"phone"]}')});
 assert.equal(result.records.length,0);assert.equal(Object.getPrototypeOf(result.checks),null);
 assert.deepEqual([...result.checks['2026-11-05']],['phone']);assert.equal(result.checks.__proto__,undefined);
 assert.equal(safety.dark([{t:0,sec:Infinity}]).length,0);
});
test('tool pages have no analytics/auth/network code; scripts parse and malformed JSON is caught',()=>{
 for(const tool of ['dark_ease','urge_firstaid']){
  const page=read(`portal/tools/${tool}/index.html`);
  assert.doesNotMatch(page,/fetch\s*\(|XMLHttpRequest|sendBeacon|sessionStorage|pet-home-token|analytics\.js/);
  assert.match(page,/connect-src 'none'/);assert.match(page,/换网站账号不会隔离/);
  for(const match of page.matchAll(/<script[^>]*>([\s\S]*?)<\/script>/g))new vm.Script(match[1]);
  assert.match(page,/catch\s*\(e\)/);
 }
});
test('dark exit removes shade immediately and closes resources, including late wake-lock grant',()=>{
 const page=read('portal/tools/dark_ease/index.html');assert.match(page,/veil\.style\.transition = 'none'/);
 assert.match(page,/function stopAudio/);assert.match(page,/au\.ctx\.close\(/);assert.match(page,/state\.session!==requestedSession/);
 assert.match(page,/pagehide/);assert.match(page,/if\(document\.hidden\).*finish\(true\)/);
});
test('delay restores elapsed wall time after background without accumulating timer ticks',()=>{
 const page=read('portal/tools/urge_firstaid/index.html');const start=page.indexOf('  function delayTick()');const end=page.indexOf('  function stopDelay()',start);
 const nodes=new Map(),ctx=vm.createContext({DLY:{running:true,raf:0,endAt:100,dur:100},Date:{now:()=>200},cancelAnimationFrame(){},requestAnimationFrame(){throw Error('Expired timer must not schedule');},vibrate(){},$:key=>{if(!nodes.has(key))nodes.set(key,{style:{},hidden:true});return nodes.get(key);}});
 vm.runInContext(page.slice(start,end)+';delayTick();',ctx);assert.equal(ctx.DLY.running,false);assert.equal(nodes.get('#delayAsk').hidden,false);assert.equal(nodes.get('#delayClock').textContent,'00:00');
});
