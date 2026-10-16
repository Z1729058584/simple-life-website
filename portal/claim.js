const tokenKey = 'pet-home-token';
const token = sessionStorage.getItem(tokenKey);
const notice = document.getElementById('claim-notice');
const sections = ['claim-loading', 'claim-guest', 'claim-ready', 'claim-owned'];

function show(id) {
  for (const name of sections) document.getElementById(name).hidden = name !== id;
}

async function request(path, options = {}) {
  const response = await fetch(path, {
    ...options,
    headers: { Authorization: `Bearer ${token}`, ...options.headers }
  });
  let result;
  try { result = await response.json(); }
  catch { throw new Error(`服务暂不可用（${response.status}），请稍后重试`); }
  if (!response.ok) {
    if (response.status === 401) {
      sessionStorage.removeItem(tokenKey);
      show('claim-guest');
    }
    throw new Error(result.message || '操作失败，请稍后重试');
  }
  return result;
}

async function load() {
  if (!token) { show('claim-guest'); return; }
  try {
    const status = await request('/api/pets/claim');
    show(status.claimed ? 'claim-owned' : 'claim-ready');
  } catch (error) {
    notice.textContent = error.message;
    if (!document.getElementById('claim-guest').hidden) return;
    show('claim-ready');
  }
}

document.getElementById('claim-button').addEventListener('click', async (event) => {
  const button = event.currentTarget;
  button.disabled = true;
  notice.textContent = '正在把小强带进你的小家…';
  try {
    await request('/api/pets/claim', { method: 'POST' });
    notice.textContent = '';
    show('claim-owned');
  } catch (error) {
    notice.textContent = error.message;
  } finally {
    button.disabled = false;
  }
});

document.getElementById('download-button').addEventListener('click', async (event) => {
  const button = event.currentTarget;
  button.disabled = true;
  notice.textContent = '正在准备安装包…';
  try {
    const ticket = await request('/api/pets/download-ticket', { method: 'POST' });
    notice.textContent = '下载即将开始。';
    window.location.href = ticket.url;
  } catch (error) {
    notice.textContent = error.message;
  } finally {
    button.disabled = false;
  }
});

load();
