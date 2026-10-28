(() => {
  'use strict';
  const pages = new Set(['/', '/index.html', '/manual.html', '/claim.html', '/home.html', '/register.html']);
  if (!pages.has(location.pathname) || !crypto.randomUUID || navigator.webdriver) return;
  const footer = document.querySelector('footer');
  if (footer) {
    const disclosure = document.createElement('small');
    disclosure.textContent = '访问统计使用每日轮换的浏览器标识，不采集IP、表单或聊天内容，仅保留近90天数据。';
    footer.append(disclosure);
  }
  let sent = false;
  const collect = () => {
    if (sent || document.visibilityState !== 'visible') return;
    sent = true;
    const day = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Shanghai' }).format(new Date());
    let visitorId = crypto.randomUUID();
    try {
      const previous = JSON.parse(localStorage.getItem('pet-metrics-visitor') || 'null');
      if (previous?.day === day && /^[a-f0-9-]{36}$/i.test(previous.id)) visitorId = previous.id;
      localStorage.setItem('pet-metrics-visitor', JSON.stringify({ day, id: visitorId }));
    } catch { /* Storage disabled: this view is a separate approximate visitor. */ }
    // Never include URL query/hash, account tokens, referrers or form contents.
    fetch('/api/analytics/pageview', {
      method: 'POST', credentials: 'omit', referrerPolicy: 'no-referrer', keepalive: true,
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ eventId: crypto.randomUUID(), visitorId, path: location.pathname })
    }).catch(() => {});
  };
  document.addEventListener('visibilitychange', collect);
  collect();
})();
