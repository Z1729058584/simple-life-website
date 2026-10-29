const $ = (id) => document.getElementById(id);
const publicId = new URLSearchParams(location.search).get('p');
const returnTo = new URLSearchParams(location.search).get('next') === '/claim.html' ? '/claim.html' : null;
if (returnTo) document.querySelector('a[href="/register.html"]').href = '/register.html?next=%2Fclaim.html';
let token = sessionStorage.getItem('pet-home-token') || '';
let current;
let claimedPet = false;
let commerceState;
let reviewEnabled = false;
let reviewPage = 0;
let reviewPages = 0;
const reviewStates = { PENDING:'待人工审核', APPROVED:'审核通过（未公开）', REJECTED:'已退回', WITHDRAWN:'已撤回', STALE:'内容变更，审核失效', EXPIRED:'审核快照已到期' };
const reviewReasons = { SAFETY:'整体安全风险', SEXUAL_CONTENT:'色情或性剥削风险', MINORS:'未成年人保护', VIOLENCE:'暴力或自伤风险', HATE_HARASSMENT:'仇恨或骚扰', PRIVACY:'隐私或肖像授权', FRAUD_LINKS:'诈骗、广告或链接', COPYRIGHT:'版权或素材授权', ILLEGAL_CONTENT:'其他违法内容' };
const advancedSyncEnabled = false;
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
  if (response.status === 204) return null;
  const text = await response.text();
  let data;
  try { data = JSON.parse(text); } catch { throw new Error(`服务暂不可用（${response.status}），请稍后重试`); }
  if (!response.ok) { if (response.status === 401) { token = ''; sessionStorage.removeItem('pet-home-token'); $('house').hidden = true; $('auth').hidden = false; } throw new Error(data.message || '请求失败，请稍后重试'); }
  return data;
}
function el(tag, text) { const node = document.createElement(tag); if (text !== undefined) node.textContent = text; return node; }
const nameHelp = el('p', '宠物名字在这里修改并保存。');
nameHelp.className = 'muted';
document.querySelector('#profile-form label').after(nameHelp);
const aiCard = $('buy-ai').parentElement;
const aiHelp = el('p', '在支持平台 AI 的新版桌宠登录同一网站账号后即可使用文字聊天；仅成功回复计次，失败会退还。次数可以在这里反复加购。');
aiHelp.className = 'muted';
const refreshAi = el('button', '刷新余额'); refreshAi.type = 'button'; refreshAi.className = 'secondary';
refreshAi.onclick = () => mutate(() => loadCommerce());
aiCard.append(aiHelp, refreshAi);
function photo(key, alt) { const img = el('img'); img.src = `/assets/story-${key}.png`; img.alt = alt; img.loading = 'lazy'; return img; }
function render() {
  const h = current.home;
  $('auth').hidden = true; $('house').hidden = false; $('logout').hidden = !!publicId;
  $('home-name').textContent = `${h.name}的小家`;
  $('sync').textContent = current.lastSyncedAt ? `最后同步：${current.lastSyncedAt}` : '桌面状态：尚未同步';
  $('sync').hidden = !advancedSyncEnabled;
  document.querySelectorAll('.owner').forEach(n => n.hidden = !!publicId);
  $('owner-actions').hidden = !!publicId;
  const f = $('profile-form'); ['name','personality','likes'].forEach(k => f.elements[k].value = h[k]);
  $('entries').replaceChildren(); $('photos').replaceChildren();
  if (!h.entries.length) $('entries').append(el('p',publicId ? '还没有公开的回忆。' : '这里还很安静，记下你们的第一段回忆吧。'));
  for (const entry of h.entries) {
    const card=el('div'); card.className='entry';card.append(el('h3',entry.title),el('p',entry.text));
    if (!publicId) { const remove=el('button','删除'); remove.className='secondary';remove.onclick=()=>{if(confirm('删除这条回忆及其照片引用？'))mutate(async()=>{const h=structuredClone(current.home);h.entries=h.entries.filter(e=>e.id!==entry.id);await save(h);await loadReviews();});};card.append(remove);
      if (reviewEnabled) {
        const submit = el('button','提交这条回忆供人工审核'); submit.className='secondary'; submit.type='button';
        submit.onclick = () => {
          if (!confirm('同意将此条回忆的标题、正文和内置配图交给网站管理员审核？其他私密草稿不会提交；审核通过也不会公开。')) return;
          mutate(async () => {
            await api(`/api/pet-home/entries/${encodeURIComponent(entry.id)}/review`, { method:'POST', body:JSON.stringify({ homeVersion:current.version, consent:true }) });
            current = await api('/api/pet-home'); await loadReviews(); render(); notice('已提交人工审核；原记录仍为私密，不会自动公开。');
          });
        }; card.append(submit);
      }
    }
    $('entries').append(card);
    if(entry.photo){const fig=el('figure');fig.append(photo(entry.photo,entry.title),el('figcaption',entry.title));$('photos').append(fig);}
  }
  if (!$('photos').children.length) $('photos').append(el('p','还没有保存照片。'));
}
async function save(home, message='已保存'){
  const privateHome = { ...home, published: false, entries: home.entries.map(entry => ({ ...entry, shared: false })) };
  current=await api('/api/pet-home',{method:'PUT',body:JSON.stringify({version:current.version,home:privateHome})});
  render();notice(message);
}
async function mutate(action){const buttons=[...document.querySelectorAll('button:not(:disabled)')];buttons.forEach(b=>b.disabled=true);try{await action();}catch(e){notice(e.message);}finally{buttons.forEach(b=>b.disabled=false);if(commerceState)renderCommerce(commerceState);reviewPrevious.disabled=reviewPage===0;reviewNext.disabled=reviewPage+1>=reviewPages;}}
$('auth-form').onsubmit=e=>{e.preventDefault();const f=new FormData(e.target);mutate(async()=>{const result=await api('/api/auth/login',{method:'POST',body:JSON.stringify({email:f.get('email'),password:f.get('password')})});token=result.token;sessionStorage.setItem('pet-home-token',token);e.target.reset();if(returnTo){location.replace(returnTo);return;}await load();notice('欢迎回家');});};
$('profile-form').onsubmit=e=>{e.preventDefault();const f=new FormData(e.target);const name=f.get('name').trim();const renamed=name!==current.home.name;mutate(()=>save({...current.home,name,personality:f.get('personality'),likes:f.get('likes'),published:false},renamed?'名字已保存':'已保存'));};
$('entry-form').onsubmit=e=>{e.preventDefault();const f=new FormData(e.target);mutate(async()=>{const home=structuredClone(current.home);home.entries.push({id:crypto.randomUUID(),title:f.get('title'),text:f.get('text'),photo:f.get('photo'),shared:false});await save(home);e.target.reset();});};
$('logout').onclick=()=>{sessionStorage.removeItem('pet-home-token');location.href='/home.html';};
$('export').onclick=()=>mutate(async()=>{const data=await api('/api/pet-home/export');const url=URL.createObjectURL(new Blob([JSON.stringify(data,null,2)],{type:'application/json'}));const a=el('a');a.href=url;a.download='pet-home.json';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);notice('已导出小家资料和回忆');});
const reviewSection = el('section'); reviewSection.className = 'home-section owner'; reviewSection.id = 'memory-reviews';
const reviewNotice = el('p'); const reviewList = el('div'); const reviewPager = el('div');
const reviewPrevious = el('button','上一页'), reviewNext = el('button','下一页'), reviewPosition = el('span');
reviewPrevious.type = reviewNext.type = 'button';
reviewPrevious.onclick = () => mutate(async () => { if (reviewPage > 0) reviewPage--; await loadReviews(); });
reviewNext.onclick = () => mutate(async () => { reviewPage++; await loadReviews(); });
reviewPager.append(reviewPrevious, reviewPosition, reviewNext);
reviewSection.append(el('h2','回忆审核记录'), reviewNotice, reviewList, reviewPager);
$('memories').append(reviewSection);
async function loadReviews() {
  try {
    const data = await api(`/api/pet-home/reviews?page=${reviewPage}&size=20`); reviewEnabled = data.reviewEnabled; reviewPages = data.totalPages;
    reviewNotice.textContent = reviewEnabled ? '仅在你逐条确认后送交人工审核；审核通过不等于公开，公开分享仍关闭。' : '人工审核尚未启用；私密回忆仍可正常保存，公开分享仍关闭。';
    reviewList.replaceChildren();
    for (const r of data.items) {
      const row = el('p', `${reviewStates[r.status]} · ${new Date(r.submittedAt).toLocaleString()}${r.reason ? ` · 请检查：${reviewReasons[r.reason] || '内容风险'}` : ''} `);
      if (!['WITHDRAWN','STALE','EXPIRED'].includes(r.status)) {
        const withdraw = el('button','撤回并删除审核快照'); withdraw.type='button'; withdraw.className='secondary';
        withdraw.onclick = () => { if (confirm('撤回此条审核并删除审核快照？私密原记录不会删除。')) mutate(async () => {
          await api(`/api/pet-home/reviews/${encodeURIComponent(r.id)}/withdraw`, { method:'POST', body:JSON.stringify({version:r.version}) }); await loadReviews();
        }); }; row.append(withdraw);
      }
      reviewList.append(row);
    }
    reviewPosition.textContent = `第 ${data.totalPages ? reviewPage+1 : 0} / ${data.totalPages} 页`;
    reviewPrevious.disabled = reviewPage===0; reviewNext.disabled = reviewPage+1>=data.totalPages; reviewPager.hidden = data.totalPages<=1;
  } catch {
    reviewEnabled = false; reviewList.replaceChildren(); reviewPager.hidden = true;
    reviewNotice.textContent = '审核状态暂不可用；请稍后刷新。私密保存不受影响，公开分享仍关闭。';
  }
}
const accountSection = el('section');
accountSection.id = 'account-sync';
accountSection.className = 'home-section owner account-sync';
accountSection.append(el('h2', '连接桌宠与秘密生活'), el('p', '使用网站账号保存小家和游戏进度。两项数据分别授权；桌宠客户端新版接入后才能真正同步。'));
const accountStatus = el('p'); accountStatus.id = 'account-sync-status'; accountSection.append(accountStatus);
const gameProgress = el('p'); gameProgress.id = 'game-progress'; accountSection.append(gameProgress);
const scopeChoices = el('div'); scopeChoices.className = 'sync-scopes';
for (const [scope, label] of [
  ['pet-home', '同步宠物小家'],
  ['game-save', '同步《秘密生活》游戏进度'],
  ['entitlements', '查看已购买皮肤权益'],
  ['updates', '检查并下载桌宠版本更新'],
  ['ai-chat', '使用平台 AI 聊天（按次数扣除免费或加购额度）']
]) {
  const wrapper = el('label'); const input = el('input'); input.type = 'checkbox'; input.value = scope;
  wrapper.append(input, document.createTextNode(label)); scopeChoices.append(wrapper);
}
accountSection.append(scopeChoices);
const pairButton = el('button', '生成一次性配对码'); pairButton.type = 'button'; pairButton.id = 'pair-device'; accountSection.append(pairButton);
const pairOutput = el('p'); pairOutput.id = 'pair-output'; pairOutput.hidden = true;
pairOutput.append(el('span', '请在桌宠新版中输入此码（10 分钟有效）： '), el('code'));
accountSection.append(pairOutput);
accountSection.append(el('h3', '已连接设备'));
const deviceList = el('div'); deviceList.id = 'device-list'; accountSection.append(deviceList);
accountSection.append(el('p', '网站已支持 HTTPS 连接；桌宠客户端新版接入账号配对后，才可同步小家与游戏进度。'));
if (advancedSyncEnabled) $('house').append(accountSection);

function renderDevices(devices) {
  deviceList.replaceChildren();
  if (!devices.length) { deviceList.append(el('p', '还没有连接设备。')); return; }
  for (const device of devices) {
    const row = el('div'); row.className = 'sync-device';
    row.append(el('span', `${device.name} · ${device.scopes.join('、')}`));
    const revoke = el('button', '解除连接'); revoke.type = 'button'; revoke.className = 'secondary';
    revoke.onclick = () => { if (confirm(`解除“${device.name}”的同步授权？`)) mutate(async () => { await api(`/api/pets/devices/${encodeURIComponent(device.id)}`, { method: 'DELETE' }); pairOutput.hidden = true; await loadConnection(); notice('设备已解除连接'); }); };
    row.append(revoke); deviceList.append(row);
  }
}
function renderClaimStatus() {
  $('pet-claim-status').textContent = claimedPet ? '已领取 · 绑定当前账号' : '免费领取 · 绑定当前账号';
  $('claim-pet').textContent = claimedPet ? '下载安装包' : '免费领取经典小强';
  $('claim-pet').disabled = false;
  if (!claimedPet) {
    $('buy-skin').textContent = '免费领取经典小强';
    $('buy-skin').disabled = false;
  }
  accountStatus.replaceChildren();
  if (claimedPet) accountStatus.textContent = '经典小强已领取。可以选择要同步的数据并生成配对码。';
  else { accountStatus.append(el('span', '尚未领取宠物。'), el('a', '前往领取')); accountStatus.querySelector('a').href = '/claim.html'; }
  pairButton.disabled = !advancedSyncEnabled || !claimedPet;
}
async function loadConnection() {
  const claim = await api('/api/pets/claim');
  claimedPet = claim.claimed;
  renderClaimStatus();
  if (!advancedSyncEnabled) return;
  const [progress, devices] = await Promise.all([
    api('/api/game-save'), api('/api/pets/devices')
  ]);
  gameProgress.textContent = progress.updatedAt
    ? `云端游戏进度：${progress.title} · 完成章节 ${progress.completedChapters}/9 · 回忆 ${progress.memories} · 最近同步 ${new Date(progress.updatedAt).toLocaleString()}`
    : '云端还没有《秘密生活》存档；首次同步前请保留本地存档。';
  renderDevices(devices);
}
pairButton.onclick = () => {
  if (!advancedSyncEnabled) return;
  return mutate(async () => {
    const scopes = [...scopeChoices.querySelectorAll('input:checked')].map(input => input.value);
    if (!scopes.length) throw new Error('请先选择至少一项要同步的数据');
    const pairing = await api('/api/pets/device-pairing', { method: 'POST', body: JSON.stringify({ scopes }) });
    pairOutput.querySelector('code').textContent = pairing.code;
    pairOutput.hidden = false;
    notice('配对码已生成，仅在当前页面显示');
  });
};
async function loadCommerce() {
  commerceState = await api('/api/commerce');
  renderCommerce(commerceState);
  const returnedOrderId = new URLSearchParams(location.search).get('out_trade_no');
  if (returnedOrderId) {
    const returnedOrder = commerceState.orders.find(order => order.id === returnedOrderId);
    notice(returnedOrder?.status === 'REFUND_DUE'
      ? '这笔付款需要人工核对退款，请联系 1729058584@qq.com 并提供订单编号。'
      : '已从支付宝返回；请以这里显示的已购买权益和余额为准，未更新时点击“刷新余额”。');
  }
}
function renderCommerce(commerce) {
  $('skin-ownership').textContent = commerce.skinOwned ? '已购买 · 绑定当前账号' : '尚未购买';
  $('buy-skin').parentElement.querySelector('.item-index').textContent = commerce.skinOwned
    ? '02 / OWNED' : commerce.paymentAvailable ? '02 / AVAILABLE' : '02 / COMING SOON';
  $('ai-balance').textContent = `本月免费剩余 ${commerce.freeRemaining}/${commerce.monthlyFreeTotal} 次 · 加购剩余 ${commerce.paidCredits} 次${commerce.aiAvailable ? '' : ' · 平台 AI 当前不可用，已购次数保留'}`;
  $('buy-skin').disabled = claimedPet && (!commerce.paymentAvailable || commerce.skinOwned);
  $('buy-skin').textContent = !claimedPet ? '免费领取经典小强' : commerce.skinOwned ? '已拥有' : commerce.paymentAvailable ? '支付宝 ¥10 购买' : '当前账号暂不可购买';
  $('buy-ai').disabled = !commerce.aiPaymentAvailable;
  $('buy-ai').textContent = commerce.aiPaymentAvailable
    ? commerce.orders.some(order => order.productId === 'ai-100' && order.status === 'PAID')
      ? '支付宝 ¥10 再加购 100 次' : '支付宝 ¥10 加购 100 次'
    : commerce.paymentAvailable && !commerce.aiAvailable
      ? '平台 AI 当前不可用，暂不能加购' : '当前账号暂不可购买';
  $('buy-ai').parentElement.querySelector('.item-index').textContent = commerce.aiPaymentAvailable ? '03 / AVAILABLE' : '03 / UNAVAILABLE';
}
async function claimPet() {
  if (claimedPet) { location.assign('/claim.html'); return; }
  $('claim-pet').disabled = true;
  $('buy-skin').disabled = true;
  try {
    const result = await api('/api/pets/claim', { method: 'POST' });
    claimedPet = result.claimed;
    renderClaimStatus();
    notice('领取成功！现在可以下载安装包。');
    try { await loadCommerce(); }
    catch { notice('领取成功，权益状态暂未刷新，请稍后刷新页面。'); }
  } catch (error) {
    notice(error.message);
    renderClaimStatus();
    $('buy-skin').disabled = false;
  }
}
async function buy(productId) {
  await mutate(async () => {
    const result = await api('/api/commerce/orders', { method: 'POST', body: JSON.stringify({ productId }) });
    const paymentUrl = new URL(result.paymentUrl);
    if (paymentUrl.protocol !== 'https:' || !['openapi.alipay.com', 'openapi.alipaydev.com'].includes(paymentUrl.hostname)) throw new Error('支付地址无效');
    location.assign(paymentUrl.href);
  });
}
$('claim-pet').onclick = () => claimedPet ? location.assign('/claim.html') : claimPet();
$('buy-skin').onclick = () => claimedPet ? buy('orange-longhair') : claimPet();
$('buy-ai').onclick = () => buy('ai-100');
async function load(){current=await api(publicId?`/api/public/pet-homes/${encodeURIComponent(publicId)}`:'/api/pet-home');if(!publicId)await loadReviews();render();if(!publicId){await loadConnection();await loadCommerce();}}
if(publicId || token)load().then(()=>{if(returnTo && !publicId)location.replace(returnTo);}).catch(e=>{if(publicId)$('auth').hidden=true;notice(e.message);});
