const state = { token: localStorage.getItem("token"), user: null, balance: null };

const loginView = document.getElementById("loginView");
const appView = document.getElementById("appView");
const userBar = document.getElementById("userBar");
const userLabel = document.getElementById("userLabel");
const requestList = document.getElementById("requestList");
const listTitle = document.getElementById("listTitle");
const employeeDash = document.getElementById("employeeDash");
const managerDash = document.getElementById("managerDash");
const leaveModal = document.getElementById("leaveModal");
const rejectModal = document.getElementById("rejectModal");
const toastEl = document.getElementById("toast");

function toast(message, type = "success") {
  toastEl.textContent = message;
  toastEl.className = `toast ${type}`;
  setTimeout(() => toastEl.classList.add("hidden"), 2800);
}

async function api(path, options = {}) {
  const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
  if (state.token) headers.Authorization = `Bearer ${state.token}`;
  const res = await fetch(path, { ...options, headers });
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  if (!res.ok) throw new Error(data?.detail || data?.title || data?.message || "Request failed");
  return data;
}

function todayIso() {
  return new Date().toISOString().slice(0, 10);
}

function countWeekdays(fromStr, toStr) {
  if (!fromStr || !toStr) return 0;
  const from = new Date(fromStr + "T00:00:00");
  const to = new Date(toStr + "T00:00:00");
  if (to < from) return 0;
  let days = 0;
  for (let d = new Date(from); d <= to; d.setDate(d.getDate() + 1)) {
    const day = d.getDay();
    if (day !== 0 && day !== 6) days++;
  }
  return days;
}

function updateDaysPreview() {
  const type = document.getElementById("leaveType").value;
  const from = document.getElementById("fromDate").value;
  const to = document.getElementById("toDate").value;
  let days = 0;
  if (type === "ANNUAL") days = countWeekdays(from, to);
  else if (type === "HALF_DAY") days = 1;
  document.getElementById("daysPreview").textContent = String(days);
  document.getElementById("timeRow").classList.toggle("hidden", type !== "HOURLY");
}

function statusBadge(status) {
  if (status === "APPROVED") return `<span class="badge approved">تأیید شده</span>`;
  if (status === "REJECTED") return `<span class="badge rejected">رد شده</span>`;
  if (status === "CANCELLED") return `<span class="badge cancelled">لغو شده</span>`;
  return `<span class="badge pending">در انتظار</span>`;
}

function showApp() {
  loginView.classList.add("hidden");
  appView.classList.remove("hidden");
  userBar.classList.remove("hidden");
  userLabel.textContent = `${state.user.fullName} (${state.user.role})`;
  employeeDash.classList.toggle("hidden", state.user.role !== "EMPLOYEE");
  managerDash.classList.toggle("hidden", state.user.role !== "MANAGER");
  refreshDashboard();
}

function showLogin() {
  state.token = null;
  state.user = null;
  localStorage.removeItem("token");
  appView.classList.add("hidden");
  userBar.classList.add("hidden");
  loginView.classList.remove("hidden");
}

async function refreshDashboard() {
  if (state.user.role === "EMPLOYEE") {
    state.balance = await api("/api/balances/me");
    document.getElementById("statAvailable").textContent = state.balance.available;
    document.getElementById("statPending").textContent = state.balance.pendingReserved;
    document.getElementById("statUsed").textContent = state.balance.usedApproved;
    document.getElementById("statOpen").textContent = state.balance.pendingRequestCount;
  }
  await loadRequests();
}

async function bootstrap() {
  const fromDate = document.getElementById("fromDate");
  const toDate = document.getElementById("toDate");
  const min = todayIso();
  fromDate.min = min;
  toDate.min = min;
  fromDate.addEventListener("change", () => {
    toDate.min = fromDate.value || min;
    if (toDate.value && toDate.value < toDate.min) toDate.value = toDate.min;
    updateDaysPreview();
  });
  toDate.addEventListener("change", updateDaysPreview);
  document.getElementById("leaveType").addEventListener("change", updateDaysPreview);
  updateDaysPreview();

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
  document.getElementById("loginError").textContent = "";
  try {
    const data = await api("/api/auth/login", {
      method: "POST",
      body: JSON.stringify({ username: form.get("username"), password: form.get("password") }),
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
    toast("ورود موفق", "success");
  } catch (err) {
    document.getElementById("loginError").textContent = err.message;
    toast(err.message, "error");
  }
});

document.getElementById("logoutBtn").addEventListener("click", () => {
  showLogin();
  toast("خارج شدید", "success");
});

document.getElementById("openLeaveModalBtn").addEventListener("click", () => {
  leaveModal.classList.remove("hidden");
});
document.getElementById("closeLeaveModalBtn").addEventListener("click", () => {
  leaveModal.classList.add("hidden");
});
document.getElementById("closeRejectModalBtn").addEventListener("click", () => {
  rejectModal.classList.add("hidden");
});

document.getElementById("leaveForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const form = new FormData(e.target);
  const fromDate = form.get("fromDate");
  const toDate = form.get("toDate");
  if (toDate < fromDate) {
    toast("تاریخ پایان باید بعد از شروع باشد", "error");
    return;
  }
  const payload = {
    leaveType: form.get("leaveType"),
    fromDate,
    toDate,
    fromTime: form.get("fromTime") || null,
    toTime: form.get("toTime") || null,
    reason: form.get("reason") || null,
  };
  try {
    await api("/api/leave-requests", { method: "POST", body: JSON.stringify(payload) });
    leaveModal.classList.add("hidden");
    e.target.reset();
    updateDaysPreview();
    toast("درخواست ثبت و موجودی رزرو شد", "success");
    await refreshDashboard();
  } catch (err) {
    toast(err.message, "error");
  }
});

document.getElementById("rejectForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const id = document.getElementById("rejectRequestId").value;
  const kind = document.getElementById("rejectKind").value;
  const comment = document.getElementById("rejectComment").value.trim();
  if (!comment) {
    toast("دلیل رد الزامی است", "error");
    return;
  }
  try {
    await api(`/api/leave-requests/${id}/${kind}/reject`, {
      method: "POST",
      body: JSON.stringify({ comment }),
    });
    rejectModal.classList.add("hidden");
    toast("درخواست رد شد", "success");
    await refreshDashboard();
  } catch (err) {
    toast(err.message, "error");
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
        <div><strong>#${item.id} — ${item.employeeName}</strong> ${statusBadge(item.status)}</div>
        <div class="meta">${item.leaveType} | ${item.fromDate} تا ${item.toDate} | ${item.durationDays} روز کاری</div>
        <div>${item.reason || ""}</div>
        ${item.decidedByName ? `<div class="meta">تصمیم‌گیرنده: ${item.decidedByName} ${item.decidedAt || ""}</div>` : ""}
        ${item.decisionNote ? `<div class="meta">یادداشت: ${item.decisionNote}</div>` : ""}
      `;

      if (state.user.role === "MANAGER" && item.status === "PENDING_MANAGER") {
        try {
          const overlaps = await api(`/api/leave-requests/${item.id}/team-overlaps`);
          if (overlaps.length) {
            const box = document.createElement("div");
            box.className = "overlap";
            box.innerHTML = "هم‌پوشانی تیم: " + overlaps.map(o => `${o.employeeName} (${o.fromDate}→${o.toDate})`).join("، ");
            el.appendChild(box);
          }
        } catch (_) { /* ignore overlap load errors */ }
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
          try {
            await api(`/api/leave-requests/${item.id}/cancel`, { method: "POST", body: "{}" });
            toast("درخواست لغو و رزرو آزاد شد", "success");
            await refreshDashboard();
          } catch (err) {
            toast(err.message, "error");
          }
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
    toast(err.message, "error");
  }
}

function actionRow(id, kind) {
  const wrap = document.createElement("div");
  wrap.className = "actions";
  const approve = document.createElement("button");
  approve.textContent = "تأیید";
  approve.onclick = async () => {
    try {
      await api(`/api/leave-requests/${id}/${kind}/approve`, {
        method: "POST",
        body: JSON.stringify({ comment: "تأیید" }),
      });
      toast("درخواست تأیید شد", "success");
      await refreshDashboard();
    } catch (err) {
      toast(err.message, "error");
    }
  };
  const reject = document.createElement("button");
  reject.className = "danger";
  reject.textContent = "رد";
  reject.onclick = () => {
    document.getElementById("rejectRequestId").value = id;
    document.getElementById("rejectKind").value = kind;
    document.getElementById("rejectComment").value = "";
    rejectModal.classList.remove("hidden");
  };
  wrap.append(approve, reject);
  return wrap;
}

bootstrap();