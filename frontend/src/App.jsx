import { useEffect, useMemo, useState } from "react";

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || "").replace(/\/$/, "");
const KEYS = {
  provider: "memory-console-provider",
  model: "memory-console-model",
  token: "memory-assistant-token"
};
const VIEWS = {
  today: ["今天", "从最近的对话和重要信息继续。"],
  chat: ["对话", "随时说下来，重要内容会被整理。"],
  memories: ["记忆", "查看、搜索和修正助理对你的了解。"]
};
const CATEGORY_LABELS = {
  preference: "偏好", profile: "个人信息", ongoing_task: "正在进行",
  stack: "常用工具", note: "重要信息"
};

async function api(path, options = {}, ai = {}) {
  const token = localStorage.getItem(KEYS.token);
  const headers = {
    "Content-Type": "application/json",
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(ai.provider ? { "x-ai-provider": ai.provider } : {}),
    ...(ai.model ? { "x-ai-model": ai.model } : {}),
    ...(options.headers || {})
  };
  const response = await fetch(`${API_BASE_URL}${path}`, { ...options, headers });
  if (!response.ok) {
    if (response.status === 401 && !path.endsWith("/login") && !path.endsWith("/register")) {
      localStorage.removeItem(KEYS.token);
      window.dispatchEvent(new Event("memory-auth-expired"));
    }
    let message = `请求失败：${response.status}`;
    try {
      const data = await response.json();
      message = data.message || data.detail || message;
    } catch {
      // Keep the HTTP fallback when the body is not JSON.
    }
    throw new Error(message);
  }
  return response.status === 204 ? null : response.json();
}

function formatTime(value) {
  if (!value) return "";
  try {
    return new Intl.DateTimeFormat("zh-CN", {
      month: "short", day: "numeric", hour: "2-digit", minute: "2-digit"
    }).format(new Date(value));
  } catch {
    return value;
  }
}

function categoryLabel(category) {
  return CATEGORY_LABELS[category] || "其他";
}

function EmptyState({ title, body }) {
  return <div className="empty-state"><strong>{title}</strong>{body ? <p>{body}</p> : null}</div>;
}

function MemoryCard({ memory, onUpdate, onDelete, compact = false }) {
  return (
    <article className={`memory-card ${compact ? "compact" : ""}`}>
      <div className="memory-card-head">
        <span className="category-label">{categoryLabel(memory.category)}</span>
        {memory.pinned ? <span className="pin-label">重要</span> : null}
      </div>
      <p className="memory-copy">{memory.value}</p>
      <p className="memory-meta">更新于 {formatTime(memory.updatedAt || memory.createdAt)}</p>
      {!compact ? <div className="memory-actions">
        <button type="button" onClick={() => onUpdate(memory, { pinned: !memory.pinned, status: "active" })}>
          {memory.pinned ? "取消重要" : "设为重要"}
        </button>
        <button type="button" onClick={() => onUpdate(memory, { status: memory.status === "archived" ? "active" : "archived" })}>
          {memory.status === "archived" ? "恢复" : "归档"}
        </button>
        <button className="danger-action" type="button" onClick={() => onDelete(memory)}>删除</button>
      </div> : null}
    </article>
  );
}

export default function App() {
  const [activeView, setActiveView] = useState("today");
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [user, setUser] = useState(null);
  const [authChecking, setAuthChecking] = useState(true);
  const [authMode, setAuthMode] = useState("login");
  const [authForm, setAuthForm] = useState({ email: "", password: "" });
  const [authStatus, setAuthStatus] = useState("");
  const [authBusy, setAuthBusy] = useState(false);
  const [provider, setProvider] = useState(() => localStorage.getItem(KEYS.provider) || "");
  const [model, setModel] = useState(() => localStorage.getItem(KEYS.model) || "");
  const [config, setConfig] = useState(null);
  const [conversations, setConversations] = useState([]);
  const [memories, setMemories] = useState([]);
  const [review, setReview] = useState(null);
  const [message, setMessage] = useState("");
  const [quickMemory, setQuickMemory] = useState("");
  const [memorySearch, setMemorySearch] = useState("");
  const [showInactive, setShowInactive] = useState(false);
  const [lastStored, setLastStored] = useState([]);
  const [chatStatus, setChatStatus] = useState("");
  const [memoryStatus, setMemoryStatus] = useState("");
  const [busy, setBusy] = useState(false);
  const [saving, setSaving] = useState(false);
  const [refreshing, setRefreshing] = useState(false);

  const providers = config?.providers || [];
  const currentProvider = useMemo(
    () => providers.find((item) => item.id === provider) || providers[0] || null,
    [provider, providers]
  );
  const models = currentProvider?.models || [];
  const currentModel = models.find((item) => item.id === model) || models[0] || null;
  const activeMemories = memories.filter((item) => item.status === "active");
  const importantMemories = activeMemories.filter((item) => item.pinned).slice(0, 3);
  const recentMemories = (importantMemories.length ? importantMemories : activeMemories).slice(0, 3);
  const latestConversation = conversations.at(-1);
  const filteredMemories = useMemo(() => {
    const query = memorySearch.trim().toLocaleLowerCase();
    if (!query) return memories;
    return memories.filter((item) =>
      [item.value, item.key, item.category, categoryLabel(item.category)]
        .filter(Boolean)
        .some((value) => String(value).toLocaleLowerCase().includes(query))
    );
  }, [memories, memorySearch]);

  useEffect(() => {
    const handleExpired = () => setUser(null);
    window.addEventListener("memory-auth-expired", handleExpired);
    loadSession();
    return () => window.removeEventListener("memory-auth-expired", handleExpired);
  }, []);

  useEffect(() => {
    if (user) refreshAll();
  }, [showInactive, user?.id]);

  useEffect(() => {
    if (!config) return;
    const nextProvider = provider || config.provider || providers[0]?.id || "";
    if (nextProvider && nextProvider !== provider) {
      setProvider(nextProvider);
      localStorage.setItem(KEYS.provider, nextProvider);
    }
  }, [config, provider, providers]);

  useEffect(() => {
    if (!currentProvider) return;
    const nextModel = model && currentProvider.models.some((item) => item.id === model)
      ? model
      : config?.model || currentProvider.models[0]?.id || "";
    if (nextModel && nextModel !== model) {
      setModel(nextModel);
      localStorage.setItem(KEYS.model, nextModel);
    }
  }, [config, currentProvider, model]);

  async function loadSession() {
    if (!localStorage.getItem(KEYS.token)) {
      setAuthChecking(false);
      return;
    }
    try {
      setUser(await api("/api/auth/me"));
    } catch {
      localStorage.removeItem(KEYS.token);
    } finally {
      setAuthChecking(false);
    }
  }

  async function refreshAll() {
    setRefreshing(true);
    await Promise.allSettled([refreshConfig(), refreshConversations(), refreshMemories(), refreshReview()]);
    setRefreshing(false);
  }

  async function refreshConfig() {
    try {
      setConfig(await api("/api/app-config", { method: "GET" }, { model }));
    } catch (error) {
      setChatStatus(error.message);
    }
  }

  async function refreshConversations() {
    try {
      setConversations(await api("/api/conversations"));
    } catch (error) {
      setChatStatus(error.message);
    }
  }

  async function refreshMemories() {
    try {
      const params = new URLSearchParams({
        includeInactive: String(showInactive), includeExpired: String(showInactive)
      });
      setMemories(await api(`/api/memories?${params}`));
    } catch (error) {
      setMemoryStatus(error.message);
    }
  }

  async function refreshReview() {
    try {
      setReview(await api("/api/memories/review"));
    } catch (error) {
      setMemoryStatus(error.message);
    }
  }

  function openChatWith(text) {
    setMessage(text);
    setActiveView("chat");
  }

  async function submitMessage(event) {
    event.preventDefault();
    const text = message.trim();
    if (!text || busy) return;
    setBusy(true);
    setChatStatus("正在思考…");
    setLastStored([]);
    setConversations((previous) => [
      ...previous,
      { id: `local-user-${Date.now()}`, role: "user", content: text, createdAt: new Date().toISOString() }
    ]);
    try {
      const payload = await api(
        "/api/chat",
        { method: "POST", headers: { "Idempotency-Key": crypto.randomUUID() }, body: JSON.stringify({ message: text }) },
        { provider, model }
      );
      setMessage("");
      setConversations((previous) => [
        ...previous,
        { id: `local-assistant-${Date.now()}`, role: "assistant", content: payload.reply, createdAt: new Date().toISOString() }
      ]);
      setLastStored(payload.storedMemories || []);
      setChatStatus(payload.mode === "ai" ? "" : "当前使用基础应答模式");
      await Promise.all([refreshMemories(), refreshReview()]);
    } catch (error) {
      setChatStatus(error.message);
    } finally {
      setBusy(false);
    }
  }

  async function createQuickMemory(event) {
    event.preventDefault();
    const value = quickMemory.trim();
    if (!value || saving) return;
    setSaving(true);
    setMemoryStatus("正在保存…");
    try {
      await api("/api/memories", {
        method: "POST",
        body: JSON.stringify({
          category: "note",
          key: `note-${Date.now()}`,
          value,
          confidence: 1,
          source: "manual",
          pinned: false
        })
      });
      setQuickMemory("");
      setMemoryStatus("已记住");
      await Promise.all([refreshMemories(), refreshReview()]);
    } catch (error) {
      setMemoryStatus(error.message);
    } finally {
      setSaving(false);
    }
  }

  async function updateMemory(memory, changes) {
    setMemoryStatus("正在更新…");
    try {
      await api(`/api/memories/${memory.id}`, {
        method: "PATCH", body: JSON.stringify(changes)
      });
      setMemoryStatus("已更新");
      await Promise.all([refreshMemories(), refreshReview()]);
    } catch (error) {
      setMemoryStatus(error.message);
    }
  }

  async function deleteMemory(memory) {
    if (!window.confirm("确定删除这条记忆吗？")) return;
    try {
      await api(`/api/memories/${memory.id}`, { method: "DELETE" });
      setMemoryStatus("已删除");
      await Promise.all([refreshMemories(), refreshReview()]);
    } catch (error) {
      setMemoryStatus(error.message);
    }
  }

  function changeProvider(value) {
    const nextProvider = providers.find((item) => item.id === value);
    const nextModel = nextProvider?.models?.[0]?.id || "";
    setProvider(value);
    setModel(nextModel);
    localStorage.setItem(KEYS.provider, value);
    if (nextModel) localStorage.setItem(KEYS.model, nextModel);
  }

  function changeModel(value) {
    setModel(value);
    localStorage.setItem(KEYS.model, value);
  }

  async function submitAuth(event) {
    event.preventDefault();
    setAuthBusy(true);
    setAuthStatus("");
    try {
      const result = await api(`/api/auth/${authMode}`, {
        method: "POST",
        body: JSON.stringify(authForm)
      });
      localStorage.setItem(KEYS.token, result.token);
      setUser(result.user);
      setAuthForm({ email: "", password: "" });
    } catch (error) {
      setAuthStatus(error.message);
    } finally {
      setAuthBusy(false);
      setAuthChecking(false);
    }
  }

  function logout() {
    localStorage.removeItem(KEYS.token);
    setUser(null);
    setConversations([]);
    setMemories([]);
    setReview(null);
    setSettingsOpen(false);
  }

  async function exportData() {
    try {
      const data = await api("/api/account/export");
      const url = URL.createObjectURL(new Blob([JSON.stringify(data, null, 2)], { type: "application/json" }));
      const link = document.createElement("a");
      link.href = url;
      link.download = `memory-assistant-export-${new Date().toISOString().slice(0, 10)}.json`;
      link.click();
      URL.revokeObjectURL(url);
    } catch (error) {
      setMemoryStatus(error.message);
    }
  }

  async function clearData() {
    if (!window.confirm("确定清空全部对话和记忆吗？此操作无法撤销。")) return;
    try {
      await api("/api/account/data", { method: "DELETE" });
      setConversations([]);
      setMemories([]);
      setReview(null);
      setSettingsOpen(false);
    } catch (error) {
      setMemoryStatus(error.message);
    }
  }

  async function deleteAccount() {
    if (!window.confirm("确定删除账号吗？对话和记忆会删除，皮肤权益与未用 AI 次数将无法继续使用；付款订单的必要信息会保留用于核账与退款。需要售后帮助请联系 1729058584@qq.com。此操作无法撤销。")) return;
    try {
      await api("/api/account", { method: "DELETE" });
      logout();
    } catch (error) {
      setMemoryStatus(error.message);
    }
  }

  if (authChecking) {
    return <div className="auth-loading">正在载入…</div>;
  }

  if (!user) {
    return (
      <main className="auth-shell">
        <section className="auth-intro">
          <span className="brand-mark">记</span>
          <p className="section-label">记忆助手</p>
          <h1>把重要的事，留给一个记得住的助理。</h1>
          <p>继续未完成的计划，保留你的偏好，也随时可以查看和删除。</p>
        </section>
        <section className="auth-panel">
          <div className="auth-tabs">
            <button className={authMode === "login" ? "active" : ""} type="button" onClick={() => setAuthMode("login")}>登录</button>
            <button className={authMode === "register" ? "active" : ""} type="button" onClick={() => setAuthMode("register")}>注册</button>
          </div>
          <form onSubmit={submitAuth}>
            <label><span>邮箱</span><input type="email" value={authForm.email} onChange={(event) => setAuthForm({ ...authForm, email: event.target.value })} autoComplete="email" required /></label>
            <label><span>密码</span><input type="password" minLength={8} maxLength={72} value={authForm.password} onChange={(event) => setAuthForm({ ...authForm, password: event.target.value })} autoComplete={authMode === "login" ? "current-password" : "new-password"} required /></label>
            <span className="status-text error">{authStatus}</span>
            <button className="primary-button" type="submit" disabled={authBusy}>{authBusy ? "请稍候" : authMode === "login" ? "登录" : "创建账号"}</button>
          </form>
        </section>
        <footer className="icp-footer auth-icp"><a href="https://beian.miit.gov.cn/" target="_blank" rel="noopener noreferrer">浙ICP备2026087238号-1</a></footer>
      </main>
    );
  }

  return (
    <div className="app-shell">
      <aside className="app-sidebar">
        <div className="brand-block">
          <span className="brand-mark">记</span>
          <div><strong>记忆助手</strong><span>你的日常助理</span></div>
        </div>
        <nav className="primary-nav" aria-label="主要导航">
          {Object.entries(VIEWS).map(([id, item]) => (
            <button className={activeView === id ? "active" : ""} key={id} type="button" onClick={() => setActiveView(id)}>
              {item[0]}
              {id === "memories" && activeMemories.length ? <span>{activeMemories.length}</span> : null}
            </button>
          ))}
        </nav>
        <div className="sidebar-footer">
          <span className={`connection-dot ${currentProvider?.available ? "online" : ""}`} />
          <span>{currentProvider?.available ? "助理在线" : "基础模式"}</span>
        </div>
      </aside>

      <main className="app-main">
        <header className="topbar">
          <div><h1>{VIEWS[activeView][0]}</h1><p>{VIEWS[activeView][1]}</p></div>
          <div className="topbar-actions">
            <button className="quiet-button" type="button" onClick={refreshAll} disabled={refreshing}>
              {refreshing ? "同步中" : "同步"}
            </button>
            <button className="quiet-button" type="button" onClick={() => setSettingsOpen(true)}>设置</button>
          </div>
        </header>

        {activeView === "today" ? (
          <div className="today-view">
            <section className="welcome-band">
              <p className="section-label">现在想做什么？</p>
              <h2>说下来，接着往前走。</h2>
              <div className="quick-actions">
                <button type="button" onClick={() => openChatWith("帮我整理一下今天要处理的事情")}>整理今天</button>
                <button type="button" onClick={() => openChatWith("根据你记得的内容，我最近在忙什么？")}>回顾近况</button>
                <button type="button" onClick={() => setActiveView("memories")}>记一件事</button>
              </div>
            </section>
            <section className="summary-strip" aria-label="概览">
              <div><strong>{review?.stats?.active ?? activeMemories.length}</strong><span>条有效记忆</span></div>
              <div><strong>{review?.stats?.pinned ?? 0}</strong><span>条重要信息</span></div>
              <div><strong>{review?.stats?.stale ?? 0}</strong><span>条待确认</span></div>
            </section>
            <div className="today-columns">
              <section className="content-section">
                <div className="section-heading">
                  <div><p className="section-label">继续</p><h2>最近的对话</h2></div>
                  <button type="button" onClick={() => setActiveView("chat")}>打开对话</button>
                </div>
                {latestConversation ? (
                  <button className="conversation-preview" type="button" onClick={() => setActiveView("chat")}>
                    <span>{latestConversation.role === "assistant" ? "助理" : "你"}</span>
                    <p>{latestConversation.content}</p>
                    <time>{formatTime(latestConversation.createdAt)}</time>
                  </button>
                ) : <EmptyState title="还没有对话" body="从一个问题或今天的计划开始。" />}
              </section>
              <section className="content-section">
                <div className="section-heading">
                  <div><p className="section-label">重要</p><h2>记得这些</h2></div>
                  <button type="button" onClick={() => setActiveView("memories")}>查看全部</button>
                </div>
                <div className="compact-memory-list">
                  {recentMemories.length
                    ? recentMemories.map((memory) => <MemoryCard key={memory.id} memory={memory} compact />)
                    : <EmptyState title="暂时没有记忆" body="记录偏好、计划或重要信息。" />}
                </div>
              </section>
            </div>
          </div>
        ) : null}

        {activeView === "chat" ? (
          <section className="chat-workspace">
            <div className="chat-thread" aria-live="polite">
              {conversations.length ? conversations.map((turn) => (
                <article className={`message-row ${turn.role}`} key={turn.id}>
                  <span className="message-author">{turn.role === "assistant" ? "助理" : "你"}</span>
                  <div className="message-body"><p>{turn.content}</p><time>{formatTime(turn.createdAt)}</time></div>
                </article>
              )) : <EmptyState title="从这里开始" body="可以聊计划、偏好，或者任何想继续推进的事情。" />}
            </div>
            {lastStored.length ? (
              <div className="memory-receipt">
                <div>
                  <strong>已记住 {lastStored.length} 条信息</strong>
                  <p>{lastStored.map((item) => item.value).join("；")}</p>
                </div>
                <button type="button" onClick={() => setActiveView("memories")}>检查</button>
              </div>
            ) : null}
            <form className="composer" onSubmit={submitMessage}>
              <textarea
                aria-label="输入消息"
                value={message}
                onChange={(event) => setMessage(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "Enter" && !event.shiftKey) {
                    event.preventDefault();
                    event.currentTarget.form?.requestSubmit();
                  }
                }}
                placeholder="说说你正在做什么，或者问一个问题…"
                rows={3}
                disabled={busy}
              />
              <div className="composer-footer">
                <span className={chatStatus ? "status-text error" : "status-text"}>{chatStatus}</span>
                <button className="primary-button" type="submit" disabled={busy || !message.trim()}>
                  {busy ? "发送中" : "发送"}
                </button>
              </div>
            </form>
          </section>
        ) : null}

        {activeView === "memories" ? (
          <div className="memory-view">
            <form className="quick-memory-form" onSubmit={createQuickMemory}>
              <label htmlFor="quick-memory">记一件重要的事</label>
              <div>
                <input
                  id="quick-memory"
                  value={quickMemory}
                  onChange={(event) => setQuickMemory(event.target.value)}
                  placeholder="例如：我每周三晚上去游泳"
                  autoComplete="off"
                />
                <button className="primary-button" type="submit" disabled={saving || !quickMemory.trim()}>
                  {saving ? "保存中" : "记住"}
                </button>
              </div>
            </form>
            <div className="memory-toolbar">
              <input
                type="search"
                aria-label="搜索记忆"
                value={memorySearch}
                onChange={(event) => setMemorySearch(event.target.value)}
                placeholder="搜索记忆"
              />
              <label className="toggle-label">
                <input type="checkbox" checked={showInactive} onChange={(event) => setShowInactive(event.target.checked)} />
                <span>显示已归档</span>
              </label>
            </div>
            <div className="memory-section-heading">
              <div><p className="section-label">全部</p><h2>{filteredMemories.length} 条记忆</h2></div>
              <span className="status-text">{memoryStatus}</span>
            </div>
            <section className="memory-grid">
              {filteredMemories.length
                ? filteredMemories.map((memory) => (
                  <MemoryCard key={memory.id} memory={memory} onUpdate={updateMemory} onDelete={deleteMemory} />
                ))
                : <EmptyState title="没有找到相关记忆" body="换个关键词，或者记录一条新的信息。" />}
            </section>
          </div>
        ) : null}
        <footer className="icp-footer"><a href="https://beian.miit.gov.cn/" target="_blank" rel="noopener noreferrer">浙ICP备2026087238号-1</a></footer>
      </main>

      {settingsOpen ? (
        <div className="modal-backdrop" role="presentation" onMouseDown={() => setSettingsOpen(false)}>
          <section
            className="settings-modal"
            role="dialog"
            aria-modal="true"
            aria-labelledby="settings-title"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <div className="modal-heading">
              <div><p className="section-label">偏好</p><h2 id="settings-title">设置</h2></div>
              <button type="button" onClick={() => setSettingsOpen(false)}>关闭</button>
            </div>
            <div className="account-summary">
              <span>当前账号</span>
              <strong>{user.email}</strong>
            </div>
            <label className="settings-field">
              <span>AI 服务</span>
              <select value={currentProvider?.id || provider} onChange={(event) => changeProvider(event.target.value)}>
                {providers.map((item) => <option key={item.id} value={item.id}>{item.label}</option>)}
              </select>
            </label>
            <label className="settings-field">
              <span>模型</span>
              <select value={currentModel?.id || model} onChange={(event) => changeModel(event.target.value)}>
                {models.map((item) => <option key={item.id} value={item.id}>{item.label}</option>)}
              </select>
            </label>
            <div className="privacy-actions">
              <div><strong>你的数据</strong><p>可以随时导出或清空全部对话和记忆。</p></div>
              <button type="button" onClick={exportData}>导出数据</button>
              <button type="button" onClick={clearData}>清空数据</button>
            </div>
            <div className="account-actions">
              <button type="button" onClick={logout}>退出登录</button>
              <button className="danger-action" type="button" onClick={deleteAccount}>删除账号</button>
            </div>
            <p className="muted">售后与退款：<a href="mailto:1729058584@qq.com">1729058584@qq.com</a>。删除账号后将保留必要付款订单信息用于核账与退款。</p>
          </section>
        </div>
      ) : null}
    </div>
  );
}
