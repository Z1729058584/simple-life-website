'use strict';
const $ = id => document.getElementById(id);
let token = sessionStorage.getItem('pet-home-token') || '';
let page = 0;
let generation = 0;
const today = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Shanghai' }).format(new Date());
$('end').value = today;
$('start').value = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Shanghai' }).format(new Date(Date.parse(`${today}T12:00:00+08:00`) - 29 * 86400000));
$('start').max = $('end').max = today;
const cell = text => { const td = document.createElement('td'); td.textContent = text; return td; };
const date = value => new Date(value).toLocaleString('zh-CN', { timeZone: 'Asia/Shanghai', hour12: false });
function lock(message) {
  generation++;
  $('dashboard').hidden = true; $('login').hidden = false;
  for (const id of ['cards', 'trend', 'users']) $(id).replaceChildren();
  $('notice').textContent = message;
}
async function api(path, options = {}) {
  const response = await fetch(path, { cache: 'no-store', ...options, headers: {
    'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {})
  } });
  const data = await response.json();
  if (!response.ok) {
    if (response.status === 401 || response.status === 403) lock(response.status === 403 ? '此账号没有管理员权限。' : '请重新登录。');
    throw new Error(response.status === 403 ? '此账号没有管理员权限。' : data.message || '读取失败');
  }
  return data;
}
function renderUsers(data) {
  $('users').replaceChildren();
  for (const user of data.items) { const tr = document.createElement('tr'); tr.append(cell(user.maskedEmail), cell(date(user.registeredAt))); $('users').append(tr); }
  $('page').textContent = `第 ${data.totalPages ? data.page + 1 : 0} / ${data.totalPages} 页 · 共 ${data.total} 个现存账号`;
  $('previous').disabled = page === 0; $('next').disabled = page + 1 >= data.totalPages;
}
async function load() {
  const request = ++generation;
  $('notice').textContent = '正在读取…';
  try {
    const data = await api(`/api/admin/analytics?start=${encodeURIComponent($('start').value)}&end=${encodeURIComponent($('end').value)}`);
    const userPage = await api(`/api/admin/users?page=${page}&size=20`);
    if (request !== generation) return;
    renderUsers(userPage);
    const sum = key => data.days.reduce((total, day) => total + day[key], 0);
    const cards = [['区间PV', sum('pv')], ['每日近似UV之和', sum('approximateVisitors')], ['现存注册总量', data.registeredCurrentTotal], ['区间新增注册（现存）', data.registrationsInRange], ['下载请求', sum('downloadRequests')], ['完整传输', sum('fullTransfers')], ['去重下载完成', sum('completedDownloads')]];
    $('cards').replaceChildren();
    for (const [label, count] of cards) { const item = document.createElement('div'); item.className = 'card'; const strong = document.createElement('strong'); strong.textContent = count; item.append(label, strong); $('cards').append(item); }
    $('trend').replaceChildren();
    for (const day of data.days) { const tr = document.createElement('tr'); for (const key of ['date', 'pv', 'approximateVisitors', 'registrations', 'downloadRequests', 'fullTransfers', 'completedDownloads', 'websiteDownloads', 'desktopDownloads', 'partialTransfers', 'failedTransfers']) tr.append(cell(day[key])); $('trend').append(tr); }
    $('coverage').textContent = `访问/下载采集：${data.collectionEnabled ? '已开启' : '已关闭'}；首次启用：${data.collectionStartedAt ? date(data.collectionStartedAt) : '尚未启用'}。注册记录存储时区：${data.registrationTimeZone}。`;
    $('dashboard').hidden = false; $('login').hidden = true; $('notice').textContent = '';
  } catch (error) { if (request === generation) $('notice').textContent = error.message || '读取失败，请稍后重试'; }
}
$('login-form').onsubmit = async event => {
  event.preventDefault();
  const form = event.currentTarget;
  try {
    const result = await api('/api/auth/login', { method: 'POST', body: JSON.stringify({ email: form.elements.email.value, password: form.elements.password.value }) });
    form.elements.password.value = ''; token = result.token; sessionStorage.setItem('pet-home-token', token); page = 0; await load();
  } catch (error) { form.elements.password.value = ''; $('notice').textContent = error.message || '登录失败'; }
};
$('range-form').onsubmit = event => { event.preventDefault(); load(); };
$('previous').onclick = async () => { if (page > 0) { page--; await load(); } };
$('next').onclick = async () => { page++; await load(); };
$('logout').onclick = () => { token = ''; sessionStorage.removeItem('pet-home-token'); lock('已退出登录。'); };
if (token) load();
