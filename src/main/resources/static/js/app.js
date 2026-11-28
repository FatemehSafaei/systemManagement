const state = {
  token: localStorage.getItem("token"),
  user: null,
  currentView: null,
};
const reportState = new WeakMap();
let PAGE_SIZE = 10;
const THEME_KEY = "leave_theme";
const JALALI_MONTHS = ["فروردین","اردیبهشت","خرداد","تیر","مرداد","شهریور","مهر","آبان","آذر","دی","بهمن","اسفند"];

const ICONS = {
  dashboard: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect width="7" height="9" x="3" y="3" rx="1"/><rect width="7" height="5" x="14" y="3" rx="1"/><rect width="7" height="9" x="14" y="12" rx="1"/><rect width="7" height="5" x="3" y="16" rx="1"/></svg>',
  request: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>',
  history: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8"/><path d="M3 3v5h5"/><path d="M12 7v5l4 2"/></svg>',
  approvals: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 11l3 3L22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>',
  calendar: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M8 2v4M16 2v4M3 10h18M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"/></svg>',
  reports: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 3v18h18"/><path d="M7 16l4-8 4 5 4-7"/></svg>',
  users: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75"/></svg>',
  queue: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/></svg>',
};

const MENUS = {
  EMPLOYEE: [
    { id: "emp-dashboard", label: "داشبورد من", icon: "dashboard" },
    { id: "emp-request", label: "درخواست مرخصی", icon: "request" },
    { id: "emp-history", label: "تاریخچه و لغو", icon: "history" },
  ],
  MANAGER: [
    { id: "mgr-dashboard", label: "داشبورد مدیر", icon: "dashboard" },
    { id: "mgr-approvals", label: "صف تأیید تیم", icon: "approvals" },
    { id: "mgr-calendar", label: "تقویم / هم‌پوشانی تیم", icon: "calendar" },
    { id: "mgr-reports", label: "گزارش تیم", icon: "reports" },
  ],
  HR: [
    { id: "hr-dashboard", label: "داشبورد HR", icon: "dashboard" },
    { id: "hr-queue", label: "صف تأیید HR", icon: "queue" },
    { id: "hr-reports", label: "گزارش سازمان و CSV", icon: "reports" },
    { id: "hr-users", label: "ثبت / مدیریت کاربران", icon: "users" },
  ],
  ADMIN: [
    { id: "admin-dashboard", label: "داشبورد ادمین", icon: "dashboard" },
    { id: "hr-reports", label: "گزارش سازمان و CSV", icon: "reports" },
    { id: "hr-users", label: "ثبت / مدیریت کاربران", icon: "users" },
  ],
};

const VIEW_TITLES = {
  "emp-dashboard": "داشبورد کارمند",
  "emp-request": "درخواست مرخصی",
  "emp-history": "تاریخچه و لغو",
  "mgr-dashboard": "داشبورد مدیر",
  "mgr-approvals": "صف تأیید تیم",
  "mgr-calendar": "تقویم / هم‌پوشانی تیم",
  "mgr-reports": "گزارش تیم",
  "hr-dashboard": "داشبورد HR",
  "hr-queue": "صف تأیید HR",
  "hr-reports": "گزارش سازمان",
  "hr-users": "مدیریت کاربران",
  "admin-dashboard": "داشبورد ادمین",
};

const AVATARS = [
  { key: "woman", color: "#ffd6e8", svg: '<svg viewBox="0 0 64 64" xmlns="http://www.w3.org/2000/svg"><circle cx="32" cy="32" r="32" fill="#ffe4f1"/><ellipse cx="32" cy="40" rx="18" ry="14" fill="#ffc2d9"/><circle cx="32" cy="24" r="12" fill="#ffb4d0"/><path d="M16 20c6-12 26-12 32 0-8-4-24-4-32 0z" fill="#ff7eb3"/><circle cx="27" cy="24" r="1.8" fill="#5b2140"/><circle cx="37" cy="24" r="1.8" fill="#5b2140"/><path d="M28 30c2 2 6 2 8 0" stroke="#5b2140" stroke-width="1.6" fill="none" stroke-linecap="round"/></svg>' },
  { key: "man", color: "#cfe8ff", svg: '<svg viewBox="0 0 64 64" xmlns="http://www.w3.org/2000/svg"><circle cx="32" cy="32" r="32" fill="#e8f3ff"/><ellipse cx="32" cy="42" rx="18" ry="13" fill="#b9dcff"/><circle cx="32" cy="24" r="12" fill="#9dceff"/><path d="M18 18h28v6c-4 4-10 5-14 5s-10-1-14-5z" fill="#4ea1ff"/><circle cx="27" cy="24" r="1.8" fill="#1e3a5f"/><circle cx="37" cy="24" r="1.8" fill="#1e3a5f"/><path d="M28 30c2 2 6 2 8 0" stroke="#1e3a5f" stroke-width="1.6" fill="none" stroke-linecap="round"/></svg>' },
  { key: "fox", color: "#ffe0c2", svg: '<svg viewBox="0 0 64 64" xmlns="http://www.w3.org/2000/svg"><circle cx="32" cy="32" r="32" fill="#fff1e6"/><path d="M12 30l10-14 10 8 10-8 10 14-8 20H20z" fill="#ff9f43"/><path d="M26 36l6 8 6-8" fill="#fff7f0"/><circle cx="25" cy="32" r="2.2" fill="#5c2b0a"/><circle cx="39" cy="32" r="2.2" fill="#5c2b0a"/><circle cx="32" cy="38" r="2" fill="#ff6b35"/></svg>' },
  { key: "cat", color: "#e4d7ff", svg: '<svg viewBox="0 0 64 64" xmlns="http://www.w3.org/2000/svg"><circle cx="32" cy="32" r="32" fill="#f3edff"/><path d="M16 24l8 8V18zm32 0l-8 8V18z" fill="#b79cff"/><circle cx="32" cy="34" r="15" fill="#cbb6ff"/><circle cx="26" cy="32" r="2.2" fill="#3b2667"/><circle cx="38" cy="32" r="2.2" fill="#3b2667"/><path d="M32 36v4M28 42h8" stroke="#3b2667" stroke-width="1.8" stroke-linecap="round"/></svg>' },
  { key: "panda", color: "#e8eef5", svg: '<svg viewBox="0 0 64 64" xmlns="http://www.w3.org/2000/svg"><circle cx="32" cy="32" r="32" fill="#f5f7fa"/><circle cx="32" cy="34" r="16" fill="#ffffff" stroke="#d0d7e2" stroke-width="2"/><circle cx="20" cy="20" r="8" fill="#2f3542"/><circle cx="44" cy="20" r="8" fill="#2f3542"/><ellipse cx="25" cy="32" rx="5" ry="6" fill="#2f3542"/><ellipse cx="39" cy="32" rx="5" ry="6" fill="#2f3542"/><circle cx="25" cy="32" r="2" fill="#fff"/><circle cx="39" cy="32" r="2" fill="#fff"/><ellipse cx="32" cy="40" rx="3" ry="2" fill="#ff7f9f"/></svg>' },
  { key: "bunny", color: "#ffe8f0", svg: '<svg viewBox="0 0 64 64" xmlns="http://www.w3.org/2000/svg"><circle cx="32" cy="32" r="32" fill="#fff0f5"/><ellipse cx="22" cy="14" rx="6" ry="12" fill="#ffb6c9"/><ellipse cx="42" cy="14" rx="6" ry="12" fill="#ffb6c9"/><ellipse cx="22" cy="16" rx="2.5" ry="7" fill="#ffd3e0"/><ellipse cx="42" cy="16" rx="2.5" ry="7" fill="#ffd3e0"/><circle cx="32" cy="36" r="16" fill="#ffc2d4"/><circle cx="26" cy="34" r="2" fill="#5c2a3d"/><circle cx="38" cy="34" r="2" fill="#5c2a3d"/><ellipse cx="32" cy="40" rx="3" ry="2" fill="#ff7f9f"/></svg>' },
];
const SIDEBAR_KEY = "leave_sidebar_collapsed";

function toJalaliLabel(iso) {
  if (!iso || typeof jalaali === "undefined") return iso || "—";
  const [y, m, d] = iso.split("-").map(Number);
  if (!y || !m || !d) return iso;
  const j = jalaali.toJalaali(y, m, d);
  return `${j.jy}/${String(j.jm).padStart(2, "0")}/${String(j.jd).padStart(2, "0")}`;
}

function jalaliToIso(jy, jm, jd) {
  if (typeof jalaali === "undefined") return "";
  const g = jalaali.toGregorian(Number(jy), Number(jm), Number(jd));
  return `${g.gy}-${String(g.gm).padStart(2, "0")}-${String(g.gd).padStart(2, "0")}`;
}

function isoToJalaliParts(iso) {
  if (!iso || typeof jalaali === "undefined") return null;
  const [y, m, d] = iso.split("-").map(Number);
  if (!y || !m || !d) return null;
  return jalaali.toJalaali(y, m, d);
}

function mountJalaliBox(box, hiddenInput) {
  if (!box || !hiddenInput || box.dataset.ready === "1") return;
  box.dataset.ready = "1";
  const now = new Date();
  const todayJ = typeof jalaali !== "undefined"
    ? jalaali.toJalaali(now.getFullYear(), now.getMonth() + 1, now.getDate())
    : { jy: 1404, jm: 1, jd: 1 };
  const year = document.createElement("select");
  const month = document.createElement("select");
  const day = document.createElement("select");
  for (let y = todayJ.jy + 1; y >= todayJ.jy - 5; y--) {
    year.innerHTML += `<option value="${y}">${y}</option>`;
  }
  JALALI_MONTHS.forEach((name, idx) => {
    month.innerHTML += `<option value="${idx + 1}">${name}</option>`;
  });
  const syncDays = () => {
    const jy = Number(year.value);
    const jm = Number(month.value);
    const dim = typeof jalaali !== "undefined" ? jalaali.jalaaliMonthLength(jy, jm) : 30;
    const prev = Number(day.value) || 1;
    day.innerHTML = "";
    for (let d = 1; d <= dim; d++) day.innerHTML += `<option value="${d}">${d}</option>`;
    day.value = String(Math.min(prev, dim));
  };
  const syncHidden = () => {
    hiddenInput.value = jalaliToIso(year.value, month.value, day.value);
    hiddenInput.dispatchEvent(new Event("change", { bubbles: true }));
  };
  const applyFromHidden = () => {
    const parts = isoToJalaliParts(hiddenInput.value) || todayJ;
    year.value = String(parts.jy);
    month.value = String(parts.jm);
    syncDays();
    day.value = String(parts.jd);
  };
  year.onchange = () => { syncDays(); syncHidden(); };
  month.onchange = () => { syncDays(); syncHidden(); };
  day.onchange = syncHidden;
  box.append(year, month, day);
  if (!hiddenInput.value) {
    year.value = String(todayJ.jy);
    month.value = String(todayJ.jm);
    syncDays();
    day.value = String(todayJ.jd);
    syncHidden();
  } else {
    applyFromHidden();
  }
}

function mountAllJalali(scope = document) {
  scope.querySelectorAll(".jalali-box").forEach((box) => {
    let input = null;
    if (box.dataset.for) input = document.getElementById(box.dataset.for);
    if (!input && box.dataset.forAuto) {
      input = box.parentElement?.querySelector(`input[name="${box.dataset.forAuto}"]`);
    }
    mountJalaliBox(box, input);
  });
}

const LEAVE_TYPE_LABELS = {
  ANNUAL: "استحقاقی",
  HALF_DAY: "نیم‌روز",
  HOURLY: "ساعتی",
  SICK: "استعلاجی",
  UNPAID: "بدون حقوق",
};

const THEMES = ["frost", "dark", "pastel", "cream", "green", "ocean"];

function normalizeTheme(theme) {
  if (theme === "light") return "frost";
  return THEMES.includes(theme) ? theme : "frost";
}

function applyTheme(theme, persistRemote = false) {
  const next = normalizeTheme(theme);
  document.documentElement.setAttribute("data-theme", next);
  localStorage.setItem(THEME_KEY, next);
  if (state.user) state.user.theme = next;
  document.querySelectorAll(".theme-btn").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.theme === next);
  });
  if (persistRemote) saveProfilePrefs({ theme: next });
}

function avatarByKey(key) {
  return AVATARS.find((a) => a.key === key) || AVATARS[0];
}

function renderAvatarHtml(key, color) {
  const av = avatarByKey(key);
  const bg = color || av.color;
  return `<span class="avatar-face" style="background:${bg};display:grid;place-items:center;width:100%;height:100%">${av.svg}</span>`;
}

function paintAvatars() {
  if (!state.user) return;
  const key = state.user.avatarKey || "woman";
  const color = state.user.avatarColor || avatarByKey(key).color;
  ["sideAvatar", "topAvatar", "menuAvatar"].forEach((id) => {
    const el = document.getElementById(id);
    if (!el) return;
    el.style.background = color;
    el.innerHTML = renderAvatarHtml(key, color);
  });
  const picker = document.getElementById("avatarPicker");
  if (!picker) return;
  picker.innerHTML = AVATARS.map((a) => `
    <button type="button" class="avatar-option ${a.key === key ? "active" : ""}" data-avatar="${a.key}" title="${a.key}">
      <div class="avatar" style="background:${a.color}">${a.svg}</div>
    </button>
  `).join("");
  picker.querySelectorAll(".avatar-option").forEach((btn) => {
    btn.onclick = async (e) => {
      e.stopPropagation();
      const selected = avatarByKey(btn.dataset.avatar);
      state.user.avatarKey = selected.key;
      state.user.avatarColor = selected.color;
      paintAvatars();
      await saveProfilePrefs({ avatarKey: selected.key, avatarColor: selected.color });
    };
  });
}

async function saveProfilePrefs(partial) {
  if (!state.token) return;
  try {
    const updated = await api("/api/auth/profile", {
      method: "PATCH",
      body: JSON.stringify(partial),
    });
    state.user.theme = updated.theme || state.user.theme;
    state.user.avatarKey = updated.avatarKey || state.user.avatarKey;
    state.user.avatarColor = updated.avatarColor || state.user.avatarColor;
  } catch (err) {
    toast(err.message, "error");
  }
}

function applySidebarCollapsed(collapsed) {
  document.getElementById("appShell")?.classList.toggle("sidebar-collapsed", collapsed);
  localStorage.setItem(SIDEBAR_KEY, collapsed ? "1" : "0");
}

function toast(message, type = "success") {
  const el = document.getElementById("toast");
  el.textContent = message;
  el.className = `toast ${type}`;
  setTimeout(() => el.classList.add("hidden"), 2800);
}

function setButtonLoading(btn, loading, label) {
  if (!btn) return;
  if (loading) {
    btn.dataset.label = btn.textContent;
    btn.disabled = true;
    btn.textContent = label || "لطفاً صبر کنید...";
  } else {
    btn.disabled = false;
    btn.textContent = btn.dataset.label || btn.textContent;
  }
}

function formatApiError(data, fallback = "Request failed") {
  if (!data) return fallback;
  if (data.errors && typeof data.errors === "object") {
    const parts = Object.entries(data.errors).map(([k, v]) => `${k}: ${v}`);
    if (parts.length) return parts.join(" | ");
  }
  return data.detail || data.title || data.message || fallback;
}

async function api(path, options = {}) {
  const headers = { ...(options.headers || {}) };
  if (options.body && !(options.body instanceof FormData) && options.method && options.method !== "GET") {
    headers["Content-Type"] = headers["Content-Type"] || "application/json";
  }
  if (state.token) headers.Authorization = `Bearer ${state.token}`;
  let res;
  try {
    res = await fetch(path, { ...options, headers });
  } catch {
    throw new Error("ارتباط با سرور برقرار نشد");
  }
  if (options.raw) return res;
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = { message: text }; }
  if (!res.ok) {
    if (res.status === 401 && !path.includes("/api/auth/login")) {
      showLogin();
    }
    throw new Error(formatApiError(data, `خطا ${res.status}`));
  }
  return data;
}

function todayIso() {
  return new Date().toISOString().slice(0, 10);
}

function monthBounds() {
  const now = new Date();
  const from = new Date(Date.UTC(now.getFullYear(), now.getMonth(), 1));
  const to = new Date(Date.UTC(now.getFullYear(), now.getMonth() + 1, 0));
  const iso = (d) => d.toISOString().slice(0, 10);
  return { from: iso(from), to: iso(to) };
}

function statusBadge(status) {
  if (status === "APPROVED") return `<span class="badge approved">تأیید شده</span>`;
  if (status === "REJECTED") return `<span class="badge rejected">رد شده</span>`;
  if (status === "CANCELLED") return `<span class="badge cancelled">لغو شده</span>`;
  if (status === "INFO_REQUIRED") return `<span class="badge info">نیاز به اطلاعات</span>`;
  if (status === "PENDING_HR") return `<span class="badge pending">در انتظار HR</span>`;
  return `<span class="badge pending">در انتظار مدیر</span>`;
}

function initials(name) {
  const parts = String(name || "?").trim().split(/\s+/).filter(Boolean);
  if (!parts.length) return "?";
  return parts.slice(0, 2).map((p) => p[0]).join("").toUpperCase();
}

function avatarColor(seed) {
  const colors = ["#4f46e5", "#0891b2", "#059669", "#d97706", "#db2777", "#7c3aed", "#2563eb"];
  let hash = 0;
  const s = String(seed || "");
  for (let i = 0; i < s.length; i++) hash = (hash * 31 + s.charCodeAt(i)) >>> 0;
  return colors[hash % colors.length];
}

function personCell(name, sub) {
  const color = avatarColor(name);
  return `<div class="person-cell">
    <div class="avatar" style="background:${color}">${initials(name)}</div>
    <div><strong>${name || "—"}</strong>${sub ? `<span>${sub}</span>` : ""}</div>
  </div>`;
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
  const type = document.getElementById("leaveType")?.value;
  const from = document.getElementById("fromDate")?.value;
  const to = document.getElementById("toDate")?.value;
  if (!type) return;
  let days = 0;
  if (type === "ANNUAL") days = countWeekdays(from, to);
  else if (type === "HALF_DAY") days = 1;
  document.getElementById("daysPreview").textContent = String(days);
  document.getElementById("timeRow").classList.toggle("hidden", type !== "HOURLY");
}

function showAuthPanel(panelId) {
  ["loginPanel", "registerPanel", "forgotPanel"].forEach((id) => {
    document.getElementById(id).classList.toggle("hidden", id !== panelId);
  });
}

function closeOverlays() {
  document.getElementById("notifPanel").classList.add("hidden");
  document.getElementById("profileMenu").classList.add("hidden");
  document.getElementById("profileBtn").setAttribute("aria-expanded", "false");
}

function applySessionFromLogin(data) {
  state.token = data.accessToken;
  localStorage.setItem("token", state.token);
  state.user = {
    id: data.userId,
    username: data.username,
    fullName: data.fullName,
    role: data.role,
    annualBalance: data.annualBalance,
    email: data.email || "",
    department: data.department || "",
    theme: localStorage.getItem(THEME_KEY) || data.theme || "frost",
    avatarKey: data.avatarKey || "woman",
    avatarColor: data.avatarColor || avatarByKey(data.avatarKey || "woman").color,
  };
  applyTheme(state.user.theme);
  saveProfilePrefs({ theme: state.user.theme });
}

function fillUserChrome() {
  const u = state.user;
  document.getElementById("sideUserName").textContent = u.fullName;
  document.getElementById("sideUserRole").textContent = u.role;
  document.getElementById("topUserName").textContent = u.fullName;
  document.getElementById("topUserRole").textContent = u.role;
  document.getElementById("menuUserName").textContent = u.fullName;
  document.getElementById("menuUserRole").textContent = u.role;
  document.getElementById("menuUserEmail").textContent = u.email || u.username;
  paintAvatars();
}

function buildNav() {
  const nav = document.getElementById("sideNav");
  const items = MENUS[state.user.role] || [];
  nav.innerHTML = items.map((item, idx) =>
    `<button type="button" class="nav-btn ${idx === 0 ? "active" : ""}" data-view="${item.id}">
      ${ICONS[item.icon] || ""}<span>${item.label}</span>
    </button>`
  ).join("");
  nav.querySelectorAll(".nav-btn").forEach((btn) => {
    btn.onclick = () => navigate(btn.dataset.view);
  });
  if (items[0]) navigate(items[0].id);
}

function navigate(viewId) {
  state.currentView = viewId;
  document.querySelectorAll(".nav-btn").forEach((b) => b.classList.toggle("active", b.dataset.view === viewId));
  document.querySelectorAll(".view").forEach((v) => v.classList.add("hidden"));
  const view = document.getElementById(`view-${viewId}`);
  if (view) view.classList.remove("hidden");
  const title = VIEW_TITLES[viewId] || "سامانه";
  document.getElementById("viewTitle").textContent = title;
  document.getElementById("breadcrumbCurrent").textContent = title;
  closeOverlays();
  loadView(viewId);
}

async function loadView(viewId) {
  try {
    if (viewId === "emp-dashboard") await loadEmpDashboard();
    if (viewId === "emp-history") await loadEmpHistory();
    if (viewId === "mgr-dashboard") await loadMgrDashboard();
    if (viewId === "mgr-approvals") await loadMgrApprovals();
    if (viewId === "mgr-calendar") initCalendarDefaults();
    if (viewId === "mgr-reports") await mountReports("mgrReportsMount");
    if (viewId === "hr-dashboard") await loadHrDashboard();
    if (viewId === "admin-dashboard") await loadAdminDashboard();
    if (viewId === "hr-reports") await mountReports("hrReportsMount");
    if (viewId === "hr-users") await loadUsersAdmin();
    if (viewId === "hr-queue") await loadHrQueue();
  } catch (err) {
    toast(err.message, "error");
  }
}

function showApp() {
  document.getElementById("authView").classList.add("hidden");
  document.getElementById("appShell").classList.remove("hidden");
  applySidebarCollapsed(localStorage.getItem(SIDEBAR_KEY) === "1");
  fillUserChrome();
  buildNav();
  refreshNotifications();
}

async function loadMgrDashboard() {
  const [pending, notifs] = await Promise.all([
    api("/api/leave-requests/pending/manager"),
    api("/api/notifications/unread-count"),
  ]);
  document.getElementById("mgrDashPending").textContent = String(pending.length);
  document.getElementById("mgrDashNotifs").textContent = String(notifs.count || 0);
}

async function loadHrDashboard() {
  const [pending, users, notifs] = await Promise.all([
    api("/api/leave-requests/pending/hr"),
    api("/api/users"),
    api("/api/notifications/unread-count"),
  ]);
  document.getElementById("hrDashPending").textContent = String(pending.length);
  document.getElementById("hrDashUsers").textContent = String(users.length);
  document.getElementById("hrDashNotifs").textContent = String(notifs.count || 0);
}

async function loadAdminDashboard() {
  const [users, notifs] = await Promise.all([
    api("/api/users"),
    api("/api/notifications/unread-count"),
  ]);
  document.getElementById("adminDashUsers").textContent = String(users.length);
  document.getElementById("adminDashNotifs").textContent = String(notifs.count || 0);
}

function showLogin() {
  const keptTheme = localStorage.getItem(THEME_KEY) || "frost";
  state.token = null;
  state.user = null;
  localStorage.removeItem("token");
  document.getElementById("appShell").classList.add("hidden");
  document.getElementById("authView").classList.remove("hidden");
  showAuthPanel("loginPanel");
  closeOverlays();
  applyTheme(keptTheme);
}

async function loadEmpDashboard() {
  const balance = await api("/api/balances/me");
  document.getElementById("statAvailable").textContent = balance.available;
  document.getElementById("statPending").textContent = balance.pendingReserved;
  document.getElementById("statUsed").textContent = balance.usedApproved;
  document.getElementById("statOpen").textContent = balance.pendingRequestCount;
  const mine = await api("/api/leave-requests/mine");
  renderRequestCards(document.getElementById("empDashRecent"), mine.slice(0, 5), { employeeActions: true });
}

async function loadEmpHistory() {
  const mine = await api("/api/leave-requests/mine");
  renderRequestCards(document.getElementById("empHistoryList"), mine, { employeeActions: true });
}

async function loadMgrApprovals() {
  const items = await api("/api/leave-requests/pending/manager");
  const box = document.getElementById("mgrApprovalsList");
  if (!items.length) {
    box.innerHTML = "<p class='hint'>موردی در صف نیست</p>";
    return;
  }
  box.innerHTML = "";
  for (const item of items) {
    const el = requestCard(item);
    try {
      const overlaps = await api(`/api/leave-requests/${item.id}/team-overlaps`);
      if (overlaps.length) {
        const o = document.createElement("div");
        o.className = "overlap";
        o.textContent = "هم‌پوشانی: " + overlaps.map((x) => `${x.employeeName} (${toJalaliLabel(x.fromDate)}→${toJalaliLabel(x.toDate)})`).join("، ");
        el.appendChild(o);
      }
    } catch (_) {}
    el.appendChild(managerActions(item.id));
    box.appendChild(el);
  }
}

function remountJalaliFor(ids) {
  ids.forEach((id) => {
    document.querySelectorAll(`.jalali-box[data-for="${id}"]`).forEach((box) => {
      box.dataset.ready = "0";
      box.innerHTML = "";
    });
  });
  mountAllJalali(document);
}

function initCalendarDefaults() {
  const from = document.getElementById("calFrom");
  const to = document.getElementById("calTo");
  if (!from || !to) return;
  if (!from.value || !to.value) {
    const start = new Date();
    const end = new Date();
    end.setDate(end.getDate() + 30);
    from.value = start.toISOString().slice(0, 10);
    to.value = end.toISOString().slice(0, 10);
    remountJalaliFor(["calFrom", "calTo"]);
  }
}

async function loadHrQueue() {
  const items = await api("/api/leave-requests/pending/hr");
  renderRequestCards(document.getElementById("hrQueueList"), items, { hrActions: true });
}

function requestCard(item) {
  const el = document.createElement("div");
  el.className = "item";
  el.innerHTML = `
    <div class="item-top">
      ${personCell(item.employeeName, `#${item.id}`)}
      ${statusBadge(item.status)}
    </div>
    <div class="meta">${LEAVE_TYPE_LABELS[item.leaveType] || item.leaveType} | ${toJalaliLabel(item.fromDate)} تا ${toJalaliLabel(item.toDate)} | ${item.durationDays} روز کاری</div>
    <div>${item.reason || ""}</div>
    ${item.decisionNote ? `<div class="meta">یادداشت: ${item.decisionNote}</div>` : ""}
  `;
  return el;
}

function renderRequestCards(container, items, opts = {}) {
  if (!items.length) {
    container.innerHTML = "<p class='hint'>موردی نیست</p>";
    return;
  }
  container.innerHTML = "";
  for (const item of items) {
    const el = requestCard(item);
    if (opts.employeeActions) el.appendChild(employeeActions(item));
    if (opts.hrActions) el.appendChild(hrActions(item.id));
    container.appendChild(el);
  }
}

function managerActions(id) {
  const wrap = document.createElement("div");
  wrap.className = "actions item-actions";
  const approve = document.createElement("button");
  approve.className = "btn-primary";
  approve.textContent = "تأیید";
  approve.onclick = async () => {
    try {
      await api(`/api/leave-requests/${id}/manager/approve`, { method: "POST", body: JSON.stringify({ comment: "تأیید" }) });
      toast("تأیید شد", "success");
      loadMgrApprovals();
      refreshNotifications();
    } catch (err) { toast(err.message, "error"); }
  };
  const reject = document.createElement("button");
  reject.className = "btn-danger";
  reject.textContent = "رد";
  reject.onclick = () => openDecisionModal(id, "manager-reject", "رد درخواست", "btn-danger");
  const info = document.createElement("button");
  info.className = "btn-secondary";
  info.textContent = "درخواست اطلاعات";
  info.onclick = () => openDecisionModal(id, "request-info", "درخواست اطلاعات بیشتر", "btn-secondary");
  wrap.append(approve, reject, info);
  return wrap;
}

function hrActions(id) {
  const wrap = document.createElement("div");
  wrap.className = "actions item-actions";
  const approve = document.createElement("button");
  approve.className = "btn-primary";
  approve.textContent = "تأیید HR";
  approve.onclick = async () => {
    try {
      await api(`/api/leave-requests/${id}/hr/approve`, { method: "POST", body: JSON.stringify({ comment: "تأیید HR" }) });
      toast("تأیید شد", "success");
      loadHrQueue();
      refreshNotifications();
    } catch (err) { toast(err.message, "error"); }
  };
  const reject = document.createElement("button");
  reject.className = "btn-danger";
  reject.textContent = "رد";
  reject.onclick = () => openDecisionModal(id, "hr-reject", "رد توسط HR", "btn-danger");
  wrap.append(approve, reject);
  return wrap;
}

function employeeActions(item) {
  const wrap = document.createElement("div");
  wrap.className = "actions item-actions";
  const canCancelPending = ["PENDING_MANAGER", "PENDING_HR", "INFO_REQUIRED"].includes(item.status);
  const canCancelApproved = item.status === "APPROVED" && item.fromDate > todayIso();
  if (canCancelPending || canCancelApproved) {
    const cancel = document.createElement("button");
    cancel.className = "btn-secondary";
    cancel.textContent = canCancelApproved ? "لغو تأییدشده" : "لغو";
    cancel.onclick = async () => {
      try {
        await api(`/api/leave-requests/${item.id}/cancel`, { method: "POST", body: "{}" });
        toast("لغو شد", "success");
        if (state.currentView === "emp-dashboard") loadEmpDashboard();
        else loadEmpHistory();
        refreshNotifications();
      } catch (err) { toast(err.message, "error"); }
    };
    wrap.appendChild(cancel);
  }
  if (item.status === "INFO_REQUIRED") {
    const reply = document.createElement("button");
    reply.className = "btn-primary";
    reply.textContent = "ارسال اطلاعات";
    reply.onclick = () => openDecisionModal(item.id, "provide-info", "پاسخ به مدیر", "btn-secondary");
    wrap.appendChild(reply);
  }
  return wrap;
}

function openDecisionModal(id, kind, title, buttonClass = "btn-danger") {
  document.getElementById("rejectRequestId").value = id;
  document.getElementById("rejectKind").value = kind;
  document.getElementById("rejectComment").value = "";
  document.getElementById("decisionModalTitle").textContent = title;
  const btn = document.getElementById("decisionSubmitBtn");
  btn.className = buttonClass;
  document.getElementById("rejectModal").classList.remove("hidden");
}

function collectReportParams(form) {
  const params = new URLSearchParams();
  const fromDate = form.querySelector('[name="fromDate"]')?.value?.trim();
  const toDate = form.querySelector('[name="toDate"]')?.value?.trim();
  const department = form.querySelector('[name="department"]')?.value?.trim();
  const status = form.querySelector('[name="status"]')?.value?.trim();
  const employeeId = form.querySelector('[name="employeeId"]')?.value?.trim();
  if (fromDate) params.set("fromDate", fromDate);
  if (toDate) params.set("toDate", toDate);
  if (department) params.set("department", department);
  if (status) params.set("status", status);
  if (employeeId) params.set("employeeId", employeeId);
  return { params, fromDate, toDate };
}

function updateReportMetrics(root, rows) {
  const pending = rows.filter((r) => ["PENDING_MANAGER", "PENDING_HR", "INFO_REQUIRED"].includes(r.status)).length;
  const approved = rows.filter((r) => r.status === "APPROVED").length;
  const rejected = rows.filter((r) => r.status === "REJECTED").length;
  root.querySelector(".js-metric-total").textContent = String(rows.length);
  root.querySelector(".js-metric-pending").textContent = String(pending);
  root.querySelector(".js-metric-approved").textContent = String(approved);
  root.querySelector(".js-metric-rejected").textContent = String(rejected);
}

function renderReportPage(local) {
  const { root, allRows, page } = local;
  const body = root.querySelector(".js-report-body");
  const exportBtn = root.querySelector(".js-report-export");
  const statusEl = root.querySelector(".js-report-status");
  const pageInfo = root.querySelector(".js-page-info");
  const prev = root.querySelector(".js-prev-page");
  const next = root.querySelector(".js-next-page");
  const numbers = root.querySelector(".js-page-numbers");
  const pageSize = Number(root.querySelector(".js-page-size")?.value || PAGE_SIZE);
  PAGE_SIZE = pageSize;
  const totalPages = Math.max(1, Math.ceil(allRows.length / PAGE_SIZE));
  const safePage = Math.min(Math.max(page, 1), totalPages);
  local.page = safePage;
  const start = (safePage - 1) * PAGE_SIZE;
  const slice = allRows.slice(start, start + PAGE_SIZE);

  if (!allRows.length) {
    body.innerHTML = `<tr class="empty-row"><td colspan="10">رکوردی برای نمایش نیست</td></tr>`;
    statusEl.textContent = "نتیجه‌ای نیست";
    pageInfo.textContent = "۰ رکورد";
    exportBtn.disabled = true;
    if (numbers) numbers.innerHTML = "";
  } else {
    body.innerHTML = slice.map((r) => `
      <tr>
        <td>#${r.id}</td>
        <td>${personCell(r.employeeName, r.department || "—")}</td>
        <td>${r.department || "—"}</td>
        <td>${LEAVE_TYPE_LABELS[r.leaveType] || r.leaveType}</td>
        <td>${toJalaliLabel(r.fromDate)}</td>
        <td>${toJalaliLabel(r.toDate)}</td>
        <td>${r.durationDays}</td>
        <td>${statusBadge(r.status)}</td>
        <td class="reason-cell">${r.reason || "—"}</td>
        <td><button type="button" class="linkish" data-detail="${r.id}">جزئیات</button></td>
      </tr>`).join("");
    statusEl.textContent = `${allRows.length} رکورد · صفحه ${safePage}/${totalPages}`;
    pageInfo.textContent = `${start + 1}–${Math.min(start + PAGE_SIZE, allRows.length)} از ${allRows.length}`;
    exportBtn.disabled = false;
    if (numbers) {
      numbers.innerHTML = Array.from({ length: totalPages }, (_, i) => i + 1).map((n) =>
        `<button type="button" class="${n === safePage ? "active" : ""}" data-page="${n}">${n}</button>`
      ).join("");
      numbers.querySelectorAll("button").forEach((btn) => {
        btn.onclick = () => {
          local.page = Number(btn.dataset.page);
          renderReportPage(local);
        };
      });
    }
    body.querySelectorAll("[data-detail]").forEach((btn) => {
      btn.onclick = () => {
        const row = allRows.find((x) => String(x.id) === btn.dataset.detail);
        if (!row) return;
        toast(`${row.employeeName}: ${LEAVE_TYPE_LABELS[row.leaveType] || row.leaveType} · ${toJalaliLabel(row.fromDate)} تا ${toJalaliLabel(row.toDate)}`, "success");
      };
    });
  }
  prev.disabled = safePage <= 1;
  next.disabled = safePage >= totalPages;
  updateReportMetrics(root, allRows);
}

async function runReportQuery(local) {
  const { root, form } = local;
  const loading = root.querySelector(".js-report-loading");
  const statusEl = root.querySelector(".js-report-status");
  try {
    const { params, fromDate, toDate } = collectReportParams(form);
    if (fromDate && toDate && toDate < fromDate) throw new Error("بازه تاریخ نامعتبر است");
    loading.classList.remove("hidden");
    statusEl.textContent = "در حال بارگذاری...";
    statusEl.className = "hint js-report-status";
    const query = params.toString();
    const rows = await api(`/api/reports/leave-requests${query ? `?${query}` : ""}`);
    let filtered = rows;
    if (local.pendingOnly) {
      filtered = rows.filter((r) => ["PENDING_MANAGER", "PENDING_HR", "INFO_REQUIRED"].includes(r.status));
    }
    local.lastQuery = query;
    local.allRows = filtered;
    local.page = 1;
    renderReportPage(local);
  } catch (err) {
    local.lastQuery = null;
    local.allRows = [];
    statusEl.textContent = err.message;
    statusEl.className = "error js-report-status";
    toast(err.message, "error");
    renderReportPage(local);
  } finally {
    loading.classList.add("hidden");
  }
}

function setActiveChip(root, chipId) {
  root.querySelectorAll(".js-chip").forEach((c) => c.classList.toggle("active", c.dataset.chip === chipId));
}

async function mountReports(mountId) {
  const mount = document.getElementById(mountId);
  const tpl = document.getElementById("reportsPanelTemplate");
  mount.innerHTML = "";
  mount.appendChild(tpl.content.cloneNode(true));
  const root = mount.firstElementChild;
  const form = root.querySelector(".js-report-form");
  const local = {
    root,
    form,
    lastQuery: "",
    allRows: [],
    page: 1,
    pendingOnly: false,
  };
  reportState.set(form, local);

  const [users, departments] = await Promise.all([
    api("/api/reports/employees"),
    api("/api/reports/departments"),
  ]);
  const empSelect = root.querySelector(".js-report-employee");
  const deptSelect = root.querySelector(".js-report-department");
  empSelect.innerHTML = `<option value="">همه</option>` + users.map((u) => `<option value="${u.id}">${u.fullName}</option>`).join("");
  deptSelect.innerHTML = `<option value="">همه</option>` + departments.map((d) => `<option value="${d}">${d}</option>`).join("");

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    e.stopPropagation();
    local.pendingOnly = false;
    setActiveChip(root, null);
    await runReportQuery(local);
  });

  mountAllJalali(root);
  root.querySelector(".js-prev-page").onclick = () => {
    local.page -= 1;
    renderReportPage(local);
  };
  root.querySelector(".js-next-page").onclick = () => {
    local.page += 1;
    renderReportPage(local);
  };
  root.querySelector(".js-page-size").onchange = () => {
    local.page = 1;
    renderReportPage(local);
  };

  root.querySelectorAll(".js-chip").forEach((chip) => {
    chip.onclick = async () => {
      const kind = chip.dataset.chip;
      const from = form.querySelector(".js-from");
      const to = form.querySelector(".js-to");
      const status = form.querySelector(".js-status");
      local.pendingOnly = false;

      if (kind === "this-month") {
        const b = monthBounds();
        from.value = b.from;
        to.value = b.to;
        setActiveChip(root, kind);
      } else if (kind === "all-dept") {
        deptSelect.value = "";
        setActiveChip(root, kind);
      } else if (kind === "pending") {
        status.value = "";
        local.pendingOnly = true;
        setActiveChip(root, kind);
      } else if (kind === "approved") {
        status.value = "APPROVED";
        setActiveChip(root, kind);
      } else if (kind === "clear") {
        from.value = "";
        to.value = "";
        status.value = "";
        deptSelect.value = "";
        empSelect.value = "";
        setActiveChip(root, null);
      }
      await runReportQuery(local);
    };
  });

  root.querySelector(".js-report-export").onclick = async () => {
    if (local.lastQuery === null) return;
    try {
      const q = local.lastQuery ? `?${local.lastQuery}` : "";
      const res = await api(`/api/reports/leave-requests/export${q}`, { raw: true });
      if (!res.ok) throw new Error("Export failed");
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = "leave-report.csv";
      a.click();
      URL.revokeObjectURL(url);
      toast("CSV دانلود شد", "success");
    } catch (err) {
      toast(err.message, "error");
    }
  };

  await runReportQuery(local);
}

async function loadUsersAdmin() {
  const [users, managers] = await Promise.all([
    api("/api/users"),
    api("/api/users/managers"),
  ]);
  document.getElementById("regManager").innerHTML =
    `<option value="">—</option>` + managers.map((m) => `<option value="${m.id}">${m.fullName}</option>`).join("");
  document.getElementById("usersList").innerHTML = users.map((u) => `
    <div class="item">
      ${personCell(u.fullName, `${u.role} · @${u.username}`)}
      <div class="meta">${u.department || "—"} · مانده ${u.annualBalance} · مدیر: ${u.managerName || "—"}</div>
    </div>
  `).join("");
}

async function refreshNotifications() {
  try {
    const count = await api("/api/notifications/unread-count");
    const badge = document.getElementById("notifBadge");
    if (count.count > 0) {
      badge.textContent = String(count.count);
      badge.classList.remove("hidden");
    } else badge.classList.add("hidden");
  } catch (_) {}
}

async function loadNotificationsPanel() {
  const panel = document.getElementById("notifPanel");
  const items = await api("/api/notifications");
  const unread = items.filter((n) => !n.read).length;
  panel.innerHTML = `
    <div class="notif-panel-head">
      <span>اعلان‌ها</span>
      ${items.length ? `<button type="button" class="linkish" id="markAllNotif">خواندن همه</button>` : ""}
    </div>
  `;
  if (!items.length) {
    panel.innerHTML += `<div class="notif-empty">اعلانی نیست</div>`;
  } else {
    panel.innerHTML += items.map((n) => `
      <div class="notif-item ${n.read ? "" : "unread"}" data-id="${n.id}" role="button" tabindex="0">
        <strong>${n.title}</strong>
        <div>${n.message}</div>
        <div class="meta">${n.createdAt || ""}</div>
      </div>
    `).join("");
  }

  panel.querySelectorAll(".notif-item[data-id]").forEach((el) => {
    el.onclick = async (e) => {
      e.stopPropagation();
      try {
        await api(`/api/notifications/${el.dataset.id}/read`, { method: "POST", body: "{}" });
        el.classList.remove("unread");
        await refreshNotifications();
        const stillUnread = panel.querySelectorAll(".notif-item.unread").length;
        if (!stillUnread) panel.classList.add("hidden");
      } catch (err) {
        toast(err.message, "error");
      }
    };
  });

  document.getElementById("markAllNotif")?.addEventListener("click", async (e) => {
    e.stopPropagation();
    try {
      await api("/api/notifications/read-all", { method: "POST", body: "{}" });
      await refreshNotifications();
      panel.classList.add("hidden");
      toast("همه اعلان‌ها خوانده شد", "success");
    } catch (err) {
      toast(err.message, "error");
    }
  });

  if (unread === 0 && items.length) {
    // keep panel open for history; badge already cleared
  }
}

async function hydrateSignupOptions() {
  const [managers, departments] = await Promise.all([
    api("/api/auth/managers"),
    api("/api/auth/departments"),
  ]);
  document.getElementById("signupManager").innerHTML =
    `<option value="">انتخاب کنید</option>` +
    managers.map((m) => `<option value="${m.id}">${m.fullName}${m.department ? " — " + m.department : ""}</option>`).join("");
  const deptSelect = document.getElementById("signupDepartment");
  const opts = departments.length ? departments : ["Engineering", "Human Resources", "Administration"];
  deptSelect.innerHTML =
    `<option value="">انتخاب کنید</option>` +
    opts.map((d) => `<option value="${d}">${d}</option>`).join("");
}

document.getElementById("loginForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const form = new FormData(e.target);
  const btn = document.getElementById("loginSubmitBtn");
  document.getElementById("loginError").textContent = "";
  setButtonLoading(btn, true, "در حال ورود...");
  try {
    const data = await api("/api/auth/login", {
      method: "POST",
      body: JSON.stringify({ username: form.get("username"), password: form.get("password") }),
    });
    applySessionFromLogin(data);
    showApp();
    toast("ورود موفق", "success");
  } catch (err) {
    document.getElementById("loginError").textContent = err.message;
    toast(err.message, "error");
  } finally {
    setButtonLoading(btn, false);
  }
});

document.getElementById("signupForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const fd = new FormData(e.target);
  const btn = document.getElementById("signupSubmitBtn");
  document.getElementById("registerError").textContent = "";
  setButtonLoading(btn, true, "در حال ثبت‌نام...");
  try {
    const data = await api("/api/auth/register", {
      method: "POST",
      body: JSON.stringify({
        username: fd.get("username"),
        password: fd.get("password"),
        fullName: fd.get("fullName"),
        email: fd.get("email"),
        department: fd.get("department"),
        managerId: Number(fd.get("managerId")),
      }),
    });
    applySessionFromLogin(data);
    showApp();
    toast("ثبت‌نام موفق — خوش آمدید", "success");
  } catch (err) {
    document.getElementById("registerError").textContent = err.message;
    toast(err.message, "error");
  } finally {
    setButtonLoading(btn, false);
  }
});

document.getElementById("forgotForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const fd = new FormData(e.target);
  const btn = document.getElementById("forgotSubmitBtn");
  document.getElementById("forgotError").textContent = "";
  document.getElementById("forgotMessage").textContent = "";
  setButtonLoading(btn, true, "در حال ارسال...");
  try {
    const res = await api("/api/auth/forgot-password", {
      method: "POST",
      body: JSON.stringify({ usernameOrEmail: fd.get("usernameOrEmail") }),
    });
    document.getElementById("forgotMessage").textContent = res.message || "درخواست ثبت شد";
    toast("درخواست بازیابی ارسال شد", "success");
  } catch (err) {
    document.getElementById("forgotError").textContent = err.message;
    toast(err.message, "error");
  } finally {
    setButtonLoading(btn, false);
  }
});

document.getElementById("showRegisterBtn").addEventListener("click", async () => {
  showAuthPanel("registerPanel");
  try { await hydrateSignupOptions(); } catch (err) { toast(err.message, "error"); }
});
document.getElementById("showForgotBtn").addEventListener("click", () => showAuthPanel("forgotPanel"));
document.getElementById("backToLoginFromRegister").addEventListener("click", () => showAuthPanel("loginPanel"));
document.getElementById("backToLoginFromForgot").addEventListener("click", () => showAuthPanel("loginPanel"));

document.getElementById("logoutBtn").addEventListener("click", () => {
  showLogin();
  toast("خارج شدید", "success");
});

document.getElementById("profileBtn").addEventListener("click", (e) => {
  e.stopPropagation();
  document.getElementById("notifPanel").classList.add("hidden");
  const menu = document.getElementById("profileMenu");
  const open = menu.classList.toggle("hidden") === false;
  document.getElementById("profileBtn").setAttribute("aria-expanded", String(open));
});

document.querySelectorAll(".theme-btn").forEach((btn) => {
  btn.addEventListener("click", (e) => {
    e.stopPropagation();
    applyTheme(btn.dataset.theme, true);
  });
});

document.getElementById("sidebarToggle")?.addEventListener("click", () => {
  const shell = document.getElementById("appShell");
  applySidebarCollapsed(!shell.classList.contains("sidebar-collapsed"));
});
document.getElementById("sidebarOpenBtn")?.addEventListener("click", () => {
  applySidebarCollapsed(false);
});

document.querySelectorAll("[data-goto]").forEach((btn) => {
  btn.addEventListener("click", () => navigate(btn.dataset.goto));
});

document.getElementById("notifBtn").addEventListener("click", async (e) => {
  e.stopPropagation();
  document.getElementById("profileMenu").classList.add("hidden");
  const panel = document.getElementById("notifPanel");
  if (!panel.classList.contains("hidden")) {
    panel.classList.add("hidden");
    return;
  }
  await loadNotificationsPanel();
  panel.classList.remove("hidden");
});

document.addEventListener("click", (e) => {
  const notifWrap = document.querySelector(".notif-wrap");
  const profileWrap = document.querySelector(".profile-wrap");
  if (notifWrap && !notifWrap.contains(e.target)) {
    document.getElementById("notifPanel").classList.add("hidden");
  }
  if (profileWrap && !profileWrap.contains(e.target)) {
    document.getElementById("profileMenu").classList.add("hidden");
    document.getElementById("profileBtn").setAttribute("aria-expanded", "false");
  }
});

document.getElementById("leaveForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const form = new FormData(e.target);
  try {
    await api("/api/leave-requests", {
      method: "POST",
      body: JSON.stringify({
        leaveType: form.get("leaveType"),
        fromDate: form.get("fromDate"),
        toDate: form.get("toDate"),
        fromTime: form.get("fromTime") || null,
        toTime: form.get("toTime") || null,
        reason: form.get("reason") || null,
      }),
    });
    e.target.reset();
    updateDaysPreview();
    toast("درخواست ثبت شد", "success");
    navigate("emp-history");
  } catch (err) {
    toast(err.message, "error");
  }
});

document.getElementById("calendarForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const fd = new FormData(e.target);
  const from = fd.get("from");
  const to = fd.get("to");
  const status = document.getElementById("calendarStatus");
  try {
    status.textContent = "در حال بارگذاری...";
    const rows = await api(`/api/leave-requests/team-calendar?from=${from}&to=${to}`);
    status.textContent = rows.length ? `${rows.length} مورد در بازه` : "موردی در این بازه نیست";
    renderRequestCards(document.getElementById("mgrCalendarList"), rows);
  } catch (err) {
    status.textContent = err.message;
    toast(err.message, "error");
  }
});

document.getElementById("registerForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const fd = new FormData(e.target);
  const payload = {
    username: fd.get("username"),
    password: fd.get("password"),
    fullName: fd.get("fullName"),
    nationalId: fd.get("nationalId") || null,
    role: fd.get("role"),
    department: fd.get("department") || null,
    jobTitle: fd.get("jobTitle") || null,
    email: fd.get("email") || null,
    managerId: fd.get("managerId") ? Number(fd.get("managerId")) : null,
    annualBalance: fd.get("annualBalance") ? Number(fd.get("annualBalance")) : 26,
  };
  try {
    await api("/api/users", { method: "POST", body: JSON.stringify(payload) });
    e.target.reset();
    document.getElementById("regRole").value = "EMPLOYEE";
    toast("کاربر ثبت شد", "success");
    loadUsersAdmin();
  } catch (err) {
    toast(err.message, "error");
  }
});

document.getElementById("regRole").addEventListener("change", (e) => {
  document.getElementById("managerSelectWrap").classList.toggle("hidden", e.target.value !== "EMPLOYEE");
});

document.getElementById("rejectForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const id = document.getElementById("rejectRequestId").value;
  const kind = document.getElementById("rejectKind").value;
  const comment = document.getElementById("rejectComment").value.trim();
  if (!comment) return toast("توضیح الزامی است", "error");
  const path =
    kind === "manager-reject" ? `/api/leave-requests/${id}/manager/reject` :
    kind === "hr-reject" ? `/api/leave-requests/${id}/hr/reject` :
    kind === "request-info" ? `/api/leave-requests/${id}/manager/request-info` :
    kind === "provide-info" ? `/api/leave-requests/${id}/provide-info` : null;
  try {
    await api(path, { method: "POST", body: JSON.stringify({ comment }) });
    document.getElementById("rejectModal").classList.add("hidden");
    toast("ثبت شد", "success");
    if (state.currentView) loadView(state.currentView);
    refreshNotifications();
  } catch (err) {
    toast(err.message, "error");
  }
});

document.getElementById("closeRejectModalBtn").addEventListener("click", () => {
  document.getElementById("rejectModal").classList.add("hidden");
});

function initLeaveFormDates() {
  mountAllJalali(document);
  const fromDate = document.getElementById("fromDate");
  const toDate = document.getElementById("toDate");
  if (!fromDate || !toDate) return;
  fromDate.addEventListener("change", () => {
    if (toDate.value && toDate.value < fromDate.value) toDate.value = fromDate.value;
    updateDaysPreview();
  });
  toDate.addEventListener("change", updateDaysPreview);
  document.getElementById("leaveType").addEventListener("change", updateDaysPreview);
  updateDaysPreview();
}

async function bootstrap() {
  applyTheme(localStorage.getItem(THEME_KEY) || "frost");
  initLeaveFormDates();
  if (!state.token) {
    showLogin();
    return;
  }
  try {
    const me = await api("/api/auth/me");
    state.user = {
      id: me.id,
      username: me.username,
      fullName: me.fullName,
      role: me.role,
      annualBalance: me.annualBalance,
      email: me.email || "",
      department: me.department || "",
      theme: localStorage.getItem(THEME_KEY) || me.theme || "frost",
      avatarKey: me.avatarKey || "woman",
      avatarColor: me.avatarColor || avatarByKey(me.avatarKey || "woman").color,
    };
    applyTheme(state.user.theme);
    showApp();
  } catch {
    showLogin();
  }
}

bootstrap();