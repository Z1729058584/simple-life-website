const form = document.getElementById('register-form');
const notice = document.getElementById('notice');
const returnTo = new URLSearchParams(location.search).get('next') === '/claim.html' ? '/claim.html' : '/home.html';
if (returnTo === '/claim.html') {
  document.querySelectorAll('a[href="/home.html"]').forEach((link) => {
    link.href = '/home.html?next=%2Fclaim.html';
  });
}

function showNotice(message) {
  notice.textContent = message;
}

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  const data = new FormData(form);
  const password = String(data.get('password') || '');
  if (password !== String(data.get('confirmPassword') || '')) {
    showNotice('两次输入的密码不一致');
    form.elements.confirmPassword.focus();
    return;
  }

  const button = form.querySelector('button[type="submit"]');
  button.disabled = true;
  showNotice('正在创建小家…');
  try {
    const response = await fetch('/api/auth/register', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: data.get('email'), password })
    });
    const text = await response.text();
    let result;
    try { result = JSON.parse(text); } catch { throw new Error(`服务暂不可用（${response.status}），请稍后重试`); }
    if (!response.ok) throw new Error(result.message || '注册失败，请稍后重试');
    sessionStorage.setItem('pet-home-token', result.token);
    location.replace(returnTo);
  } catch (error) {
    showNotice(error.message);
    button.disabled = false;
  }
});
