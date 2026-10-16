const $ = (id) => document.getElementById(id);
const publicId = new URLSearchParams(location.search).get('p');
const returnTo = new URLSearchParams(location.search).get('next') === '/claim.html' ? '/claim.html' : null;
if (returnTo) document.querySelector('a[href="/register.html"]').href = '/register.html?next=%2Fclaim.html';
let token = sessionStorage.getItem('pet-home-token') || '';
let current;
let noticeTimer;
const notice = (message) => {
  clearTimeout(noticeTimer);
  $('notice').textContent = message;
  if (message) noticeTimer = setTimeout(() => { $('notice').textContent = ''; }, 5000);
};
const revealSections = document.querySelectorAll('.reveal');
if ('IntersectionObserver' in window) {
  const observer = new IntersectionObserver((entries) => {
    for (const entry of entries) {
      if (!entry.isIntersecting) continue;
      entry.target.classList.add('is-visible');
      observer.unobserve(entry.target);
    }
  }, { rootMargin: '0px 0px -32px 0px', threshold: 0.04 });
  revealSections.forEach((section) => observer.observe(section));
} else {
  revealSections.forEach((section) => section.classList.add('is-visible'));
}
async function api(path, options = {}) {
  const response = await fetch(path, { ...options, headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) } });
  const text = await response.text();
  let data;
  try { data = JSON.parse(text); } catch { throw new Error(`服务暂不可用（${response.status}），请稍后重试`); }
  if (!response.ok) { if (response.status === 401) { token = ''; sessionStorage.removeItem('pet-home-token'); $('house').hidden = true; $('auth').hidden = false; } throw new Error(data.message || '请求失败，请稍后重试'); }
  return data;
}
function el(tag, text) { const node = document.createElement(tag); if (text !== undefined) node.textContent = text; return node; }
function photo(key, alt) { const img = el('img'); img.src = `/assets/story-${key}.png`; img.alt = alt; img.loading = 'lazy'; return img; }
function render() {
  const h = current.home;
  $('auth').hidden = true; $('house').hidden = false; $('logout').hidden = !!publicId;
  $('home-name').textContent = `${h.name}的小家`;
  $('sync').textContent = current.lastSyncedAt ? `最后同步：${current.lastSyncedAt}` : '桌面状态：尚未同步';
  document.querySelectorAll('.owner').forEach(n => n.hidden = !!publicId);
  $('owner-actions').hidden = !!publicId;
  const f = $('profile-form'); ['name','personality','likes'].forEach(k => f.elements[k].value = h[k]); f.elements.published.checked = h.published;
  $('share-link').replaceChildren();
  if (h.published && current.publicId) { const a = el('a','打开公开小家'); a.href = `/home.html?p=${encodeURIComponent(current.publicId)}`; a.target='_blank'; a.rel='noopener'; $('share-link').append(a); }
  $('entries').replaceChildren(); $('photos').replaceChildren();
  if (!h.entries.length) $('entries').append(el('p',publicId ? '还没有公开的回忆。' : '这里还很安静，记下你们的第一段回忆吧。'));
  for (const entry of h.entries) {
    const card=el('div'); card.className='entry';card.append(el('h3',entry.title),el('p',entry.text));
    if (!publicId) { const share=el('button',entry.shared?'取消分享这条':'允许分享这条'); share.className='secondary';share.onclick=()=>mutate(async()=>{const h=structuredClone(current.home);h.entries=h.entries.map(e=>e.id===entry.id?{...e,shared:!e.shared}:e);await save(h);}); const remove=el('button','删除'); remove.className='secondary';remove.onclick=()=>{if(confirm('删除这条回忆及其照片引用？'))mutate(async()=>{const h=structuredClone(current.home);h.entries=h.entries.filter(e=>e.id!==entry.id);await save(h);});};card.append(share,remove); }
    $('entries').append(card);
    if(entry.photo){const fig=el('figure');fig.append(photo(entry.photo,entry.title),el('figcaption',entry.title));$('photos').append(fig);}
  }
  if (!$('photos').children.length) $('photos').append(el('p','还没有保存照片。'));
}
async function save(home){current=await api('/api/pet-home',{method:'PUT',body:JSON.stringify({version:current.version,home})});render();notice('已保存');}
async function mutate(action){const buttons=[...document.querySelectorAll('button:not(:disabled)')];buttons.forEach(b=>b.disabled=true);try{await action();}catch(e){notice(e.message);}finally{buttons.forEach(b=>b.disabled=false);}}
$('auth-form').onsubmit=e=>{e.preventDefault();const f=new FormData(e.target);mutate(async()=>{const result=await api('/api/auth/login',{method:'POST',body:JSON.stringify({email:f.get('email'),password:f.get('password')})});token=result.token;sessionStorage.setItem('pet-home-token',token);e.target.reset();if(returnTo){location.replace(returnTo);return;}await load();notice('欢迎回家');});};
$('profile-form').onsubmit=e=>{e.preventDefault();const f=new FormData(e.target);mutate(()=>save({...current.home,name:f.get('name'),personality:f.get('personality'),likes:f.get('likes'),published:f.has('published')}));};
$('entry-form').onsubmit=e=>{e.preventDefault();const f=new FormData(e.target);mutate(async()=>{const home=structuredClone(current.home);home.entries.push({id:crypto.randomUUID(),title:f.get('title'),text:f.get('text'),photo:f.get('photo'),shared:f.has('shared')});await save(home);e.target.reset();});};
$('logout').onclick=()=>{sessionStorage.removeItem('pet-home-token');location.href='/home.html';};
$('export').onclick=()=>mutate(async()=>{const data=await api('/api/pet-home/export');const url=URL.createObjectURL(new Blob([JSON.stringify(data,null,2)],{type:'application/json'}));const a=el('a');a.href=url;a.download='pet-home.json';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);notice('已导出小家资料和回忆');});
async function load(){current=await api(publicId?`/api/public/pet-homes/${encodeURIComponent(publicId)}`:'/api/pet-home');render();}
if(publicId || token)load().then(()=>{if(returnTo && !publicId)location.replace(returnTo);}).catch(e=>{if(publicId)$('auth').hidden=true;notice(e.message);});
