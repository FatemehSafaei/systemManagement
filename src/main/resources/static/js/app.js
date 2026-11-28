const state = { token: localStorage.getItem("token"), user: null };

const loginView = document.getElementById("loginView");
const appView = document.getElementById("appView");
const userBar = document.getElementById("userBar");
const userLabel = document.getElementById("userLabel");
const balanceValue = document.getElementById("balanceValue");
const requestList = document.getElementById("requestList");
const listTitle = document.getElementById("listTitle");
const employeePanel = document.getElementById("employeePanel");

async function api(path, options = {}) {
  const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
  if (state.token) headers.Authorization = `Bearer ${state.token}`;
  const res = await fetch(path, { ...options, headers });
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  if (!res.ok) throw new Error(data?.detail || data?.message || "Request failed");
  return data;
}

function showApp() {
  loginView.classList.add("hidden");
  appView.classList.remove("hidden");
  userBar.classList.remove("hidden");
  userLabel.textContent = `${state.user.fullName} (${state.user.role})`;
  balanceValue.textContent = String(state.user.annualBalance);
  employeePanel.classList.toggle("hidden", state.user.role !== "EMPLOYEE");
  loadRequests();
}

function showLogin() {
  state.token = null;
  state.user = null;
  localStorage.removeItem("token");
  appView.classList.add("hidden");
  userBar.classList.add("hidden");
  loginView.classList.remove("hidden");
}

async function bootstrap() {
  if (!state.token) return;
  try {
    state.user = await api("/api/auth/me");
    showApp();
  } catch {
    showLogin();
  }
}

document.getElementById("loginForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const form = new FormData(e.target);
  const loginError = document.getElementById("loginError");
  loginError.textContent = "";
  try {
    const data = await api("/api/auth/login", {
      method: "POST",
      body: JSON.stringify({
        username: form.get("username"),
        password: form.get("password"),
      }),
    });
    state.token = data.accessToken;
    localStorage.setItem("token", state.token);
    state.user = {
      id: data.userId,
      username: data.username,
      fullName: data.fullName,
      role: data.role,
      annualBalance: data.annualBalance,
    };
    showApp();
  } catch (err) {
    loginError.textContent = err.message;
  }
});

document.getElementById("logoutBtn").addEventListener("click", showLogin);

document.getElementById("leaveForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const form = new FormData(e.target);
  const msg = document.getElementById("leaveMsg");
  msg.textContent = "";
  const payload = {
    leaveType: form.get("leaveType"),
    fromDate: form.get("fromDate"),
    toDate: form.get("toDate"),
    fromTime: form.get("fromTime") || null,
    toTime: form.get("toTime") || null,
    reason: form.get("reason") || null,
  };
  try {
    await api("/api/leave-requests", { method: "POST", body: JSON.stringify(payload) });
    msg.textContent = "درخواست ثبت شد";
    e.target.reset();
    state.user = await api("/api/auth/me");
    balanceValue.textContent = String(state.user.annualBalance);
    loadRequests();
  } catch (err) {
    msg.textContent = err.message;
    msg.style.color = "#b42318";
  }
});

async function loadRequests() {
  requestList.innerHTML = "در حال بارگذاری...";
  try {
    let items = [];
    if (state.user.role === "MANAGER") {
      listTitle.textContent = "صف تأیید مدیر";
      items = await api("/api/leave-requests/pending/manager");
    } else if (state.user.role === "HR") {
      listTitle.textContent = "صف تأیید منابع انسانی";
      items = await api("/api/leave-requests/pending/hr");
    } else {
      listTitle.textContent = "درخواست‌های من";
      items = await api("/api/leave-requests/mine");
    }
    if (!items.length) {
      requestList.innerHTML = "<p class='hint'>موردی نیست</p>";
      return;
    }
    requestList.innerHTML = "";
    for (const item of items) {
      const el = document.createElement("div");
      el.className = "item";
      el.innerHTML = `
        <strong>#${item.id} — ${item.employeeName} — ${item.leaveType}</strong>
        <div class="meta">${item.fromDate} تا ${item.toDate} | ${item.status}</div>
        <div>${item.reason || ""}</div>
      `;
      if (state.user.role === "MANAGER" && item.status === "PENDING_MANAGER") {
        el.appendChild(actionRow(item.id, "manager"));
      }
      if (state.user.role === "HR" && item.status === "PENDING_HR") {
        el.appendChild(actionRow(item.id, "hr"));
      }
      if (state.user.role === "EMPLOYEE" && (item.status === "PENDING_MANAGER" || item.status === "PENDING_HR")) {
        const cancel = document.createElement("button");
        cancel.className = "secondary";
        cancel.textContent = "لغو";
        cancel.onclick = async () => {
          await api(`/api/leave-requests/${item.id}/cancel`, { method: "POST", body: "{}" });
          loadRequests();
        };
        const actions = document.createElement("div");
        actions.className = "actions";
        actions.appendChild(cancel);
        el.appendChild(actions);
      }
      requestList.appendChild(el);
    }
  } catch (err) {
    requestList.innerHTML = `<p class="error">${err.message}</p>`;
  }
}

function actionRow(id, kind) {
  const wrap = document.createElement("div");
  wrap.className = "actions";
  const approve = document.createElement("button");
  approve.textContent = "تأیید";
  approve.onclick = async () => {
    await api(`/api/leave-requests/${id}/${kind}/approve`, { method: "POST", body: JSON.stringify({ comment: "تأیید" }) });
    state.user = await api("/api/auth/me");
    balanceValue.textContent = String(state.user.annualBalance);
    loadRequests();
  };
  const reject = document.createElement("button");
  reject.className = "danger";
  reject.textContent = "رد";
  reject.onclick = async () => {
    const comment = prompt("دلیل رد؟");
    if (!comment) return;
    await api(`/api/leave-requests/${id}/${kind}/reject`, { method: "POST", body: JSON.stringify({ comment }) });
    loadRequests();
  };
  wrap.append(approve, reject);
  return wrap;
}

bootstrap();
