'use strict';
const $ = id => document.getElementById(id);
const labels = { SAFETY:'整体语境与危险行为', SEXUAL_CONTENT:'色情及性剥削', MINORS:'未成年人保护', VIOLENCE:'暴力与自伤风险', HATE_HARASSMENT:'仇恨与骚扰', PRIVACY:'个人隐私及肖像授权', FRAUD_LINKS:'诈骗、广告及链接', COPYRIGHT:'版权与素材授权', ILLEGAL_CONTENT:'其他违法内容' };
const states = { PENDING:'待人工审核', APPROVED:'审核通过（未公开）', REJECTED:'已退回', WITHDRAWN:'已撤回', STALE:'内容已变更，审核失效', EXPIRED:'审核快照已到期' };
let token = sessionStorage.getItem('pet-home-token') || '', page = 0, selected, generation = 0;
const node = (tag, text) => { const n = document.createElement(tag); n.textContent = text; return n; };
function clearDetail() { selected = null; $('detail').hidden = true; for (const id of ['title','content','photo','history','checks']) $(id).replaceChildren(); }
function lock(message) { generation++; clearDetail(); $('queue').replaceChildren(); $('workspace').hidden = true; $('login').hidden = false; $('notice').textContent = message; }
async function api(path, options = {}) {
  const response = await fetch(path, { cache:'no-store', ...options, headers:{ 'Content-Type':'application/json', ...(token ? { Authorization:`Bearer ${token}` } : {}) } });
  const data = await response.json();
  if (!response.ok) { if ([401,403].includes(response.status)) lock('登录失效、没有管理员权限，或审核尚未启用。'); throw new Error(data.message || '请求失败'); }
  return data;
}
async function load() {
  const request = ++generation; clearDetail(); $('queue').replaceChildren();
  try {
    const data = await api(`/api/admin/memory-reviews?status=${encodeURIComponent($('status').value)}&page=${page}&size=20`);
    if (request !== generation) return;
    $('workspace').hidden = false; $('login').hidden = true;
    $('availability').textContent = `人工审核：${data.reviewEnabled ? '已启用' : '未启用'}；公开分享：关闭。`;
    for (const r of data.items) {
      const row = node('p', `${states[r.status]} · ${new Date(r.submittedAt).toLocaleString()} · ${r.id} `);
      const open = node('button','查看明确提交的内容'); open.disabled = !data.reviewEnabled;
      open.onclick = () => detail(r.id); row.append(open); $('queue').append(row);
    }
    if (!data.items.length) $('queue').append(node('p','此状态暂无记录。'));
    $('page').textContent = `第 ${data.totalPages ? page + 1 : 0} / ${data.totalPages} 页`;
    $('previous').disabled = page === 0; $('next').disabled = page + 1 >= data.totalPages; $('notice').textContent = '';
  } catch (error) { if (request === generation) $('notice').textContent = error.message; }
}
async function detail(id) {
  const request = ++generation; clearDetail();
  try {
    const data = await api(`/api/admin/memory-reviews/${encodeURIComponent(id)}`);
    if (request !== generation) return;
    selected = data.review; $('detail').hidden = false;
    $('title').textContent = data.content?.title || '快照已撤回或失效'; $('content').textContent = data.content?.text || '';
    $('photo').textContent = data.content?.photo ? `内置配图：${data.content.photo}` : '无配图';
    $('reason').replaceChildren(new Option('请选择退回原因',''));
    for (const [category,label] of Object.entries(labels)) {
      const wrapper = node('label',''); const input = document.createElement('input'); input.type = 'checkbox'; input.value = category;
      wrapper.append(input, document.createTextNode(label)); $('checks').append(wrapper); $('reason').append(new Option(label,category));
    }
    for (const item of data.history) $('history').append(node('p', `${new Date(item.at).toLocaleString()} · ${item.action}${item.reason ? ` · ${labels[item.reason]}` : ''}`));
    $('decision').hidden = selected.status !== 'PENDING' || !data.content;
    $('notice').textContent = states[selected.status];
  } catch (error) { $('notice').textContent = error.message; }
}
$('decision').onsubmit = async event => {
  event.preventDefault(); if (!selected) return;
  const review = selected, request = ++generation;
  const approve = event.submitter?.name === 'approve';
  const checked = [...$('checks').querySelectorAll('input:checked')].map(n => n.value);
  const reason = approve ? null : $('reason').value || null;
  if (approve && checked.length !== Object.keys(labels).length) { $('notice').textContent = '通过前须逐项完成人工检查。'; return; }
  if (!approve && (!reason || !checked.includes(reason))) { $('notice').textContent = '请选择退回原因并勾选对应风险。'; return; }
  if (!confirm(approve ? '确认完成全部人工检查？仅标记通过，不会公开。' : '确认退回此条回忆？私密原记录将保留。')) return;
  const buttons = [...$('decision').querySelectorAll('button')]; buttons.forEach(b => b.disabled = true);
  try { await api(`/api/admin/memory-reviews/${encodeURIComponent(review.id)}/decision`, { method:'POST', body:JSON.stringify({ version:review.version, approve, checked, reason }) }); if (request === generation) await load(); }
  catch (error) { if (request === generation) { clearDetail(); $('notice').textContent = `${error.message} 请刷新队列后重新查看。`; } }
  finally { buttons.forEach(b => b.disabled = false); }
};
$('login-form').onsubmit = async event => {
  event.preventDefault(); const form = event.currentTarget;
  try { const data = await api('/api/auth/login', { method:'POST', body:JSON.stringify({ email:form.elements.email.value, password:form.elements.password.value }) }); token = data.token; sessionStorage.setItem('pet-home-token',token); page = 0; await load(); }
  catch (error) { $('notice').textContent = error.message; } finally { form.elements.password.value = ''; }
};
$('refresh').onclick = load; $('status').onchange = () => { page = 0; load(); };
$('previous').onclick = () => { if (page > 0) { page--; load(); } }; $('next').onclick = () => { page++; load(); };
$('logout').onclick = () => { token = ''; sessionStorage.removeItem('pet-home-token'); lock('已退出。'); };
if (token) load();
