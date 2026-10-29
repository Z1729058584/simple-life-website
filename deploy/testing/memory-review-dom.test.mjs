// Controlled event/DOM contract tests; NOT a browser, visual, or real-network E2E test.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { resolve } from 'node:path';
import vm from 'node:vm';
import { randomUUID } from 'node:crypto';
import test from 'node:test';

const root = resolve(fileURLToPath(new URL('../..', import.meta.url)));
class Element {
  constructor(tag = 'div') { this.tagName = tag; this.children = []; this._text = ''; this.hidden = false; this.disabled = false; this.checked = false; this.value = ''; this.className = ''; this.classList = { add: () => {} }; }
  set textContent(value) { this._text = String(value ?? ''); this.children = []; }
  get textContent() { return this._text + this.children.map(n => n.textContent).join(''); }
  set innerHTML(_) { throw new Error('HTML insertion is forbidden in this contract harness'); }
  append(...nodes) {
    for (let n of nodes) {
      if (typeof n === 'string') { const t = new Element('#text'); t.textContent = n; n = t; }
      if (n.parentElement) n.parentElement.children = n.parentElement.children.filter(c => c !== n);
      n.parentElement = this; this.children.push(n);
    }
  }
  replaceChildren(...nodes) { this._text = ''; this.children = []; this.append(...nodes); }
  after() {}
  descendants() { return this.children.flatMap(n => [n, ...n.descendants()]); }
  querySelectorAll(selector) {
    return this.descendants().filter(n => selector === 'input:checked' ? n.tagName === 'input' && n.checked
      : selector === 'button:not(:disabled)' ? n.tagName === 'button' && !n.disabled
      : selector.startsWith('.') ? n.className.split(/\s+/).includes(selector.slice(1)) : n.tagName === selector);
  }
  querySelector(selector) { return this.querySelectorAll(selector)[0] || null; }
  reset() { for (const field of Object.values(this.elements || {})) field.value = ''; }
}

function harness(page, responder) {
  const html = readFileSync(resolve(root, `portal/${page}.html`), 'utf8'), tree = new Element('document'), ids = new Map();
  for (const match of html.matchAll(/<([a-z0-9]+)\b([^>]*\bid="([^"]+)"[^>]*)>/g)) {
    const n = new Element(match[1]); n.id = match[3]; n.hidden = /\bhidden\b/.test(match[2]);
    n.className = match[2].match(/class="([^"]+)"/)?.[1] || ''; ids.set(n.id, n); tree.append(n);
  }
  for (const match of html.matchAll(/<form\b[^>]*id="([^"]+)"[^>]*>([\s\S]*?)<\/form>/g)) {
    const form = ids.get(match[1]); form.elements = {};
    for (const field of match[2].matchAll(/<(input|textarea|select)\b[^>]*name="([^"]+)"[^>]*>/g)) {
      const n = new Element(field[1]); n.name = field[2]; form.elements[n.name] = n; form.append(n);
    }
  }
  const get = id => ids.get(id) || tree.descendants().find(n => n.id === id);
  if (page === 'reviews') {
    const approve = new Element('button'); approve.name = 'approve';
    const reject = new Element('button'); reject.name = 'reject';
    get('decision').append(get('checks'), get('reason'), approve, reject); get('status').value = 'PENDING';
  } else {
    const label = new Element('label'); get('profile-form').append(label);
    for (const id of ['buy-ai','buy-skin']) { const card = new Element(); const index = new Element('span'); index.className = 'item-index'; card.append(index,get(id)); tree.append(card); }
  }
  let confirmResult = true;
  const confirmations = [], requests = [], storage = new Map();
  const context = vm.createContext({
    document: { getElementById:get, createElement:tag=>new Element(tag), createTextNode:text=>{const n=new Element('#text');n.textContent=text;return n;},
      querySelectorAll:selector=>tree.querySelectorAll(selector), querySelector:selector=>selector === '#profile-form label' ? get('profile-form').querySelector('label') : tree.querySelector(selector) },
    sessionStorage: { getItem:key=>storage.get(key)||null, setItem:(key,value)=>storage.set(key,value), removeItem:key=>storage.delete(key) },
    fetch: async (url, options={}) => {
      const req={url,method:options.method||'GET',body:options.body?JSON.parse(options.body):null}; requests.push(req);
      const result=await responder(req); const data=JSON.stringify(result.data);
      return { ok:result.status>=200&&result.status<300, status:result.status, json:async()=>JSON.parse(data), text:async()=>data };
    },
    confirm:message=>{confirmations.push(message);return confirmResult;},
    Option:class extends Element { constructor(label,value) {super('option');this.textContent=label;this.value=value;} },
    location:{search:'',href:'',replace(url){this.href=url;},assign(url){this.href=url;}},
    FormData:class { constructor(form){this.form=form;}get(key){return this.form.elements[key]?.value || '';} },
    window:{}, crypto:{randomUUID}, structuredClone, URLSearchParams, URL, Blob, Intl, Date, console,
    setTimeout:()=>1, clearTimeout:()=>{}
  });
  vm.runInContext(readFileSync(resolve(root,`portal/${page === 'reviews' ? 'reviews' : 'home'}.js`),'utf8'),context,{filename:`${page}.js`});
  return { get,requests,confirmations,context,tree,setConfirm:value=>{confirmResult=value;},
    login: async()=>{ const f=get(page==='reviews'?'login-form':'auth-form');f.elements.email.value='synthetic@example.invalid';f.elements.password.value='synthetic-only-password';await f.onsubmit({preventDefault(){},currentTarget:f,target:f});await settle(); } };
}
const settle = async()=>{await new Promise(resolve=>setImmediate(resolve));};
const categories=['SAFETY','SEXUAL_CONTENT','MINORS','VIOLENCE','HATE_HARASSMENT','PRIVACY','FRAUD_LINKS','COPYRIGHT','ILLEGAL_CONTENT'];
const row={id:'synthetic-review',entryId:'one',status:'PENDING',version:0,submittedAt:'2026-10-29T00:00:00Z'};
const payload='<img src=x onerror="throw new Error(\'must not execute\')">';
function adminFixture({ordinary=false,enabled=true,status='PENDING'}={}) {
  const review={...row,status}; let pendingDetail;
  const handler=async req=>{
    if(req.url==='/api/auth/login')return{status:200,data:{token:'synthetic-not-a-real-jwt'}};
    if(ordinary)return{status:403,data:{message:'仅管理员可访问'}};
    if(req.url.endsWith('/decision')) {review.status=req.body.approve?'APPROVED':'REJECTED';return{status:200,data:review};}
    if(req.url.includes('/memory-reviews?'))return{status:200,data:{reviewEnabled:enabled,publicSharingEnabled:false,categories,items:[review],page:0,totalPages:1}};
    if(req.url==='/api/admin/memory-reviews/'+row.id) {
      if(pendingDetail)return pendingDetail;
      return{status:200,data:{review,content:status==='EXPIRED'?null:{title:payload,text:payload,photo:'window'},history:[{action:'VIEWED',at:'2026-10-29T00:00:00Z'}]}};
    }
    throw new Error('Unexpected synthetic request '+req.url);
  };
  return {handler,delayDetail:promise=>{pendingDetail=promise;}};
}
const decide = async(h,approve)=>h.get('decision').onsubmit({preventDefault(){},submitter:{name:approve?'approve':'reject'}});

test('admin login, body-free queue, explicit literal-text detail and all-check approval',async()=>{
  const f=adminFixture(),h=harness('reviews',f.handler);assert.equal(h.requests.length,0);await h.login();
  assert.equal(h.get('workspace').hidden,false);assert.equal(h.get('queue').textContent.includes(payload),false);
  await h.get('queue').querySelector('button').onclick();assert.equal(h.get('title').textContent,payload);assert.equal(h.get('content').children.length,0);
  await decide(h,true);assert.equal(h.requests.filter(r=>r.url.endsWith('/decision')).length,0);
  h.get('checks').querySelectorAll('input').forEach(n=>n.checked=true);await decide(h,true);
  const req=h.requests.find(r=>r.url.endsWith('/decision'));assert.equal(req.body.approve,true);assert.deepEqual(req.body.checked,categories);assert.equal(req.body.reason,null);
  assert.equal(h.get('detail').hidden,true);assert.match(h.get('availability').textContent,/公开分享：关闭/);
});
test('ordinary login cannot display queue or detail',async()=>{
  const h=harness('reviews',adminFixture({ordinary:true}).handler);await h.login();
  assert.equal(h.get('workspace').hidden,true);assert.equal(h.get('queue').children.length,0);assert.equal(h.get('detail').hidden,true);
});
test('rejection needs a checked matching reason, then clears detail',async()=>{
  const h=harness('reviews',adminFixture().handler);await h.login();await h.get('queue').querySelector('button').onclick();
  await decide(h,false);assert.equal(h.requests.filter(r=>r.url.endsWith('/decision')).length,0);
  h.get('reason').value='PRIVACY';await decide(h,false);assert.equal(h.requests.filter(r=>r.url.endsWith('/decision')).length,0);
  h.get('checks').querySelectorAll('input').find(n=>n.value==='PRIVACY').checked=true;await decide(h,false);
  const req=h.requests.find(r=>r.url.endsWith('/decision'));assert.equal(req.body.approve,false);assert.equal(req.body.reason,'PRIVACY');assert.equal(h.get('detail').hidden,true);
});
test('cancelled approval confirmation sends no decision',async()=>{
  const h=harness('reviews',adminFixture().handler);await h.login();await h.get('queue').querySelector('button').onclick();
  h.get('checks').querySelectorAll('input').forEach(n=>n.checked=true);h.setConfirm(false);await decide(h,true);
  assert.equal(h.requests.filter(r=>r.url.endsWith('/decision')).length,0);
});
test('logout clears private detail and ignores a late successful detail response',async()=>{
  const f=adminFixture(),h=harness('reviews',f.handler);await h.login();await h.get('queue').querySelector('button').onclick();
  let release;f.delayDetail(new Promise(resolve=>{release=resolve;}));const late=h.get('queue').querySelector('button').onclick();
  h.get('logout').onclick();release({status:200,data:{review:row,content:{title:payload,text:payload},history:[]}});await late;
  assert.equal(h.get('workspace').hidden,true);assert.equal(h.get('content').textContent,'');assert.equal(h.get('title').textContent,'');assert.equal(h.get('queue').children.length,0);
});
test('disabled workflow disables opening; expired detail cannot expose decision form',async()=>{
  const off=harness('reviews',adminFixture({enabled:false}).handler);await off.login();assert.equal(off.get('queue').querySelector('button').disabled,true);
  const expired=harness('reviews',adminFixture({status:'EXPIRED'}).handler);await expired.login();await expired.get('queue').querySelector('button').onclick();assert.equal(expired.get('decision').hidden,true);
});

function homeFixture(enabled=true) {
  let home={publicId:'synthetic-public-id',version:0,lastSyncedAt:null,home:{name:'pet',personality:'quiet',likes:'sun',published:false,entries:[{id:'one',title:payload,text:payload,photo:'',shared:false}]}};
  let items=[];
  return async req=>{
    if(req.url==='/api/auth/login')return{status:200,data:{token:'synthetic-not-a-real-jwt'}};
    if(req.url==='/api/pet-home') {if(req.method==='PUT')home={...home,home:req.body.home,version:home.version+1};return{status:200,data:home};}
    if(req.url.startsWith('/api/pet-home/reviews?'))return{status:200,data:{reviewEnabled:enabled,publicSharingEnabled:false,items,page:0,totalPages:items.length?1:0}};
    if(req.url==='/api/pet-home/entries/one/review') {assert.equal(req.body.homeVersion,home.version);home.version++;items=[{...row}];return{status:200,data:items[0]};}
    if(req.url.endsWith('/withdraw')) {items=[{...row,status:'WITHDRAWN',version:1}];return{status:200,data:items[0]};}
    if(req.url==='/api/pets/claim')return{status:200,data:{claimed:true}};
    if(req.url==='/api/commerce')return{status:200,data:{skinOwned:false,paymentAvailable:false,aiPaymentAvailable:false,aiAvailable:false,freeRemaining:20,monthlyFreeTotal:20,paidCredits:0,orders:[]}};
    throw new Error('Unexpected synthetic request '+req.url);
  };
}
test('home explicit submission confirmation, no public flags, refresh and withdrawal',async()=>{
  const h=harness('home',homeFixture());await h.login();
  const submit=h.get('entries').querySelectorAll('button').find(n=>n.textContent.includes('提交'));
  assert.ok(submit);assert.equal(h.get('entries').querySelector('p').textContent,payload);
  h.setConfirm(false);submit.onclick();await settle();assert.equal(h.requests.some(r=>r.url.endsWith('/review')),false);
  h.setConfirm(true);submit.onclick();await settle();const req=h.requests.find(r=>r.url.endsWith('/review'));
  assert.deepEqual(req.body,{homeVersion:0,consent:true});assert.equal(h.get('home-name').textContent,'pet的小家');
  const withdraw=h.get('memory-reviews').querySelectorAll('button').find(n=>n.textContent.includes('撤回'));
  assert.ok(withdraw);withdraw.onclick();await settle();assert.equal(h.requests.filter(r=>r.url.endsWith('/withdraw')).length,1);
  assert.match(h.get('memory-reviews').textContent,/已撤回/);assert.ok(h.get('entries').textContent.includes(payload));
});
test('home default-off has no submit button and private save stays private',async()=>{
  const h=harness('home',homeFixture(false));await h.login();assert.equal(h.get('entries').querySelectorAll('button').some(n=>n.textContent.includes('提交')),false);
  const f=h.get('entry-form');f.elements.title.value='synthetic new title';f.elements.text.value='synthetic private text';f.elements.photo.value='';
  f.onsubmit({preventDefault(){},target:f});await settle();const req=h.requests.find(r=>r.method==='PUT');
  assert.ok(req);assert.equal(req.body.home.published,false);assert.ok(req.body.home.entries.every(e=>e.shared===false));assert.equal(h.requests.some(r=>r.url.endsWith('/review')),false);
});
