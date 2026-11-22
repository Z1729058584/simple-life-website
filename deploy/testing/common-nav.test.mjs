import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const root=new URL('../../portal/',import.meta.url);
for(const name of ['index','home','claim','manual','register','reviews'])test(`${name} has one tools link inside native more navigation`,()=>{
 const html=fs.readFileSync(new URL(name+'.html',root),'utf8');
 const header=html.match(/<header\b[\s\S]*?<\/header>/)[0];
 assert.match(header,/<nav\b[\s\S]*?<details class="nav-more"><summary>更多<\/summary>[\s\S]*?<a href="\/tools\/">生活小工具<\/a>[\s\S]*?<\/details>[\s\S]*?<\/nav>/);
 assert.equal((html.match(/href="\/tools\/"/g)||[]).length,1);
 assert.match(html,/src="\/common-nav.js" defer/);assert.match(html,/href="\/common-nav.css"/);
});
test('Escape closes menu and restores summary focus; outside or link click dismisses',()=>{
 const handlers={};let focused=false,prevented=false;
 const inside={},outside={},link={};
 inside.closest=outside.closest=()=>null;link.closest=()=>link;
 const menu={open:true,contains:t=>t!==outside,querySelector:()=>({focus(){focused=true;}})};
 const document={querySelectorAll:()=>[menu],addEventListener:(k,f)=>handlers[k]=f};
 vm.runInNewContext(fs.readFileSync(new URL('common-nav.js',root),'utf8'),{document});
 handlers.click({target:inside});assert.equal(menu.open,true);
 handlers.keydown({key:'Escape',preventDefault(){prevented=true;}});assert.equal(menu.open,false);assert.ok(focused&&prevented);
 menu.open=true;handlers.click({target:outside});assert.equal(menu.open,false);
 menu.open=true;handlers.click({target:link});assert.equal(menu.open,false);
});
