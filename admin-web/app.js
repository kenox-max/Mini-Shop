import { initializeApp } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithRedirect,
  signInWithEmailAndPassword,
  sendPasswordResetEmail,
  getRedirectResult,
  onAuthStateChanged,
  signOut
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  addDoc,
  query,
  orderBy,
  limit,
  onSnapshot,
  serverTimestamp
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";

// Configuration aligned with Mini Shop Firebase project & custom Firestore database
const firebaseConfig = {
  apiKey: "AIzaSyCxvKJ2sseVe4jLlVsFWh_skQMGmnxUVFQ",
  authDomain: "gen-lang-client-0868578748.firebaseapp.com",
  projectId: "gen-lang-client-0868578748",
  storageBucket: "gen-lang-client-0868578748.firebasestorage.app",
  messagingSenderId: "540606724291",
  appId: "1:540606724291:android:aac2ccff61258e4fa1ca76"
};

const FIRESTORE_DB_ID = "ai-studio-android-minishop-ef908aa5-edc4-4adf-ac2d-13b7fdbbb514";
const BOOTSTRAP_ADMIN_EMAIL = "lako65582@gmail.com";

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app, FIRESTORE_DB_ID);
const googleProvider = new GoogleAuthProvider();

const DEFAULT_UNITS = [
  { unitId: "piece", nameEn: "Piece", nameAm: "ፒስ", nameOm: "Muraasa", symbol: "pcs", sortOrder: 1 },
  { unitId: "kilogram", nameEn: "Kilogram", nameAm: "ኪሎ ግራም", nameOm: "Kiiloo giraamii", symbol: "kg", sortOrder: 2 },
  { unitId: "gram", nameEn: "Gram", nameAm: "ግራም", nameOm: "Giraamii", symbol: "g", sortOrder: 3 },
  { unitId: "liter", nameEn: "Liter", nameAm: "ሊትር", nameOm: "Liitira", symbol: "L", sortOrder: 4 },
  { unitId: "meter", nameEn: "Meter", nameAm: "ሜትር", nameOm: "Meetira", symbol: "m", sortOrder: 5 },
  { unitId: "package", nameEn: "Package", nameAm: "ፓኬጅ", nameOm: "Paakeejii", symbol: "pkg", sortOrder: 6 },
  { unitId: "box", nameEn: "Box", nameAm: "ሳጥን", nameOm: "Saanduqa", symbol: "box", sortOrder: 7 }
];

const DEFAULT_SHOP_TYPES = [
  "Grocery",
  "Supermarket",
  "Pharmacy",
  "Electronics",
  "Clothing",
  "Restaurant",
  "Cosmetics",
  "Hardware",
  "Bookshop / Stationery",
  "General Store",
  "Other"
];

const INDUSTRY_MODULE_CATALOG = [
  { key: "batch_fefo", label: "Batches & FEFO" },
  { key: "pharmacy_rx", label: "Pharmacy & Rx" },
  { key: "product_variants", label: "Variants & SKUs" },
  { key: "serial_warranty", label: "Serials & Warranty" },
  { key: "repair_service", label: "Repairs & Service" },
  { key: "restaurant_tables_orders", label: "Tables & Kitchen" },
  { key: "recipes_waste", label: "Recipes & Waste" },
  { key: "cashier_shifts", label: "Shifts & Terminals" },
  { key: "promotions", label: "Promotions" },
  { key: "project_sales", label: "Project Sales" },
  { key: "bookshop_bundles", label: "ISBN & Bundles" }
];

const CATEGORY_DEFAULT_MODULES = {
  grocery: ["batch_fefo"],
  supermarket: ["batch_fefo", "cashier_shifts", "promotions"],
  pharmacy: ["batch_fefo", "pharmacy_rx"],
  electronics: ["product_variants", "serial_warranty", "repair_service"],
  clothing: ["product_variants"],
  restaurant: ["restaurant_tables_orders", "recipes_waste"],
  cosmetics: ["batch_fefo", "product_variants"],
  hardware: ["project_sales"],
  bookshop_stationery: ["bookshop_bundles"],
  general_store: [],
  other: []
};

function defaultModulesForCategory(categoryName) {
  const key = String(categoryName || "").trim().toLowerCase().replace(/[^a-z0-9]+/g, "_");
  const matched = state.shopTypes.find((t) =>
    t.id === key || String(t.name || "").trim().toLower() === String(categoryName || "").trim().toLowerCase()
  );
  if (matched && Array.isArray(matched.defaultModules)) return matched.defaultModules;
  if (key.includes("pharm")) return CATEGORY_DEFAULT_MODULES.pharmacy;
  if (key.includes("supermarket")) return CATEGORY_DEFAULT_MODULES.supermarket;
  if (key.includes("electr")) return CATEGORY_DEFAULT_MODULES.electronics;
  if (key.includes("cloth") || key.includes("fashion")) return CATEGORY_DEFAULT_MODULES.clothing;
  if (key.includes("restaur") || key.includes("cafe")) return CATEGORY_DEFAULT_MODULES.restaurant;
  if (key.includes("cosmet") || key.includes("beauty")) return CATEGORY_DEFAULT_MODULES.cosmetics;
  if (key.includes("hardwar") || key.includes("construct")) return CATEGORY_DEFAULT_MODULES.hardware;
  if (key.includes("book") || key.includes("station")) return CATEGORY_DEFAULT_MODULES.bookshop_stationery;
  if (key.includes("grocer")) return CATEGORY_DEFAULT_MODULES.grocery;
  return [];
}

function moduleLabel(key) {
  const found = INDUSTRY_MODULE_CATALOG.find((m) => m.key === key);
  return found ? found.label : key;
}

const state = {
  user: null,
  isAdmin: false,
  users: [],
  agents: [],
  adminUids: new Set(),
  shopProfiles: new Map(),
  complaints: [],
  units: [],
  shopTypes: [],
  contactConfig: {},
  auditLogs: [],
  charts: {},
  pendingStatusChange: null,
  unsubUsers: null,
  unsubShopProfiles: null,
  unsubAgents: null,
  unsubComplaints: null,
  unsubThread: null,
  knownUserIds: new Set(),
  initialUsersLoaded: false,
  knownComplaintIds: new Set(),
  initialComplaintsLoaded: false
};

const el = (id) => document.getElementById(id);

function escapeHtml(val) {
  return String(val ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function toMs(ts) {
  if (!ts) return 0;
  if (typeof ts.toMillis === "function") return ts.toMillis();
  if (typeof ts.seconds === "number") return ts.seconds * 1000;
  return Number(ts) || 0;
}

function fmtDate(ts) {
  const ms = toMs(ts);
  if (!ms) return "-";
  return new Date(ms).toLocaleDateString("en-CA");
}

function fmtDateTime(ts) {
  const ms = toMs(ts);
  if (!ms) return "-";
  return new Date(ms).toLocaleString();
}

function fmtResolution(c) {
  const start = toMs(c.createdAt);
  const end = toMs(c.resolvedAt);
  if (!start || !end || end < start) return "-";
  const mins = Math.round((end - start) / 60000);
  if (mins < 60) return `${mins}m`;
  const hrs = (mins / 60).toFixed(1);
  return `${hrs}h`;
}

function showToast(msg) {
  const banner = el("toast-banner");
  banner.textContent = msg;
  banner.classList.remove("hidden");
  clearTimeout(banner._t);
  banner._t = setTimeout(() => banner.classList.add("hidden"), 4200);
}

function setTheme(theme) {
  document.documentElement.setAttribute("data-theme", theme);
  localStorage.setItem("ms_admin_theme", theme);
  el("theme-toggle-btn").textContent = theme === "dark" ? "Light Mode" : "Dark Mode";
}

function initTheme() {
  const saved = localStorage.getItem("ms_admin_theme") || "light";
  setTheme(saved);
}

async function verifyAdminAccess(user) {
  if (!user) return false;
  if ((user.email || "").toLowerCase() === BOOTSTRAP_ADMIN_EMAIL && user.emailVerified) {
    return true;
  }
  try {
    const snap = await getDoc(doc(db, "admins", user.uid));
    return snap.exists();
  } catch {
    return false;
  }
}

async function writeAuditLog(action, targetId, summary) {
  try {
    const logId = `log_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`;
    await setDoc(doc(db, "admin_audit_logs", logId), {
      adminEmail: state.user?.email || BOOTSTRAP_ADMIN_EMAIL,
      action: action.slice(0, 80),
      targetId: String(targetId || "").slice(0, 128),
      summary: String(summary || "").slice(0, 500),
      createdAt: serverTimestamp()
    });
  } catch (err) {
    console.warn("Audit log write skipped:", err);
  }
}

async function loadAllData() {
  try {
    const results = await Promise.allSettled([
      getDocs(collection(db, "users")),
      getDocs(collection(db, "agents")),
      getDocs(collection(db, "admins")),
      getDocs(collection(db, "shop_profiles")),
      getDocs(query(collection(db, "measurement_units"), orderBy("sortOrder", "asc"))),
      getDocs(query(collection(db, "shop_types"), orderBy("sortOrder", "asc"))),
      getDoc(doc(db, "app_config", "contact")),
      getDocs(query(collection(db, "admin_audit_logs"), orderBy("createdAt", "desc"), limit(100)))
    ]);

    const val = (idx) => (results[idx]?.status === "fulfilled" ? results[idx].value : null);

    const usersSnap = val(0);
    if (usersSnap) {
      state.users = usersSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
      state.knownUserIds = new Set(state.users.map((u) => u.id));
      state.initialUsersLoaded = true;
    }

    const agentsSnap = val(1);
    if (agentsSnap) {
      state.agents = agentsSnap.docs.map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => (a.name || "").localeCompare(b.name || ""));
    }

    const adminsSnap = val(2);
    state.adminUids = new Set((adminsSnap?.docs || []).map((d) => d.id));

    const shopsSnap = val(3);
    if (shopsSnap) {
      state.shopProfiles = new Map(shopsSnap.docs.map((d) => [d.id, { id: d.id, ...d.data() }]));
    }

    const unitsSnap = val(4);
    if (unitsSnap) {
      state.units = unitsSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    }

    const typesSnap = val(5);
    if (typesSnap) {
      state.shopTypes = typesSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    }

    const contactSnap = val(6);
    if (contactSnap) {
      state.contactConfig = contactSnap.exists() ? contactSnap.data() : {};
    }

    const auditSnap = val(7);
    if (auditSnap) {
      state.auditLogs = auditSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
    }

    const firstRejected = results.find((r) => r.status === "rejected");
    if (firstRejected) {
      console.warn("Partial admin data load failure:", firstRejected.reason);
    }

    renderAll();
  } catch (err) {
    console.error("Error loading admin data:", err);
    showToast(`Failed to load data: ${err.message}`);
  }
}

function stopRealtimeListeners() {
  if (state.unsubUsers) { state.unsubUsers(); state.unsubUsers = null; }
  if (state.unsubShopProfiles) { state.unsubShopProfiles(); state.unsubShopProfiles = null; }
  if (state.unsubAgents) { state.unsubAgents(); state.unsubAgents = null; }
  if (state.unsubComplaints) { state.unsubComplaints(); state.unsubComplaints = null; }
  if (state.unsubThread) { state.unsubThread(); state.unsubThread = null; }
}

function startRealtimeListeners() {
  stopRealtimeListeners();

  state.unsubUsers = onSnapshot(collection(db, "users"), (snap) => {
    const nextUsers = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
    if (state.initialUsersLoaded) {
      for (const u of nextUsers) {
        if (!state.knownUserIds.has(u.id)) {
          showToast(`New user registered: ${u.shopName || u.ownerName || u.email || u.id}`);
          break;
        }
      }
    }
    state.users = nextUsers;
    state.knownUserIds = new Set(nextUsers.map((u) => u.id));
    state.initialUsersLoaded = true;
    populateUserFilterSelects();
    renderOverview();
    renderUsers();
    renderAgents();
    renderReports();
  }, (err) => {
    console.warn("Users snapshot error:", err);
    showToast(`Users sync error: ${err.message}`);
  });

  state.unsubShopProfiles = onSnapshot(collection(db, "shop_profiles"), (snap) => {
    state.shopProfiles = new Map(snap.docs.map((d) => [d.id, { id: d.id, ...d.data() }]));
    renderOverview();
    renderUsers();
    renderReports();
  }, (err) => {
    console.warn("Shop profiles snapshot error:", err);
    showToast(`Shop profiles sync error: ${err.message}`);
  });

  state.unsubAgents = onSnapshot(collection(db, "agents"), (snap) => {
    state.agents = snap.docs.map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => (a.name || "").localeCompare(b.name || ""));
    populateUserFilterSelects();
    renderAgents();
    renderReports();
  }, (err) => {
    console.warn("Agents snapshot error:", err);
    showToast(`Agents sync error: ${err.message}`);
  });

  const q = query(collection(db, "complaints"), orderBy("createdAt", "desc"));
  state.unsubComplaints = onSnapshot(q, (snap) => {
    const nextList = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
    if (state.initialComplaintsLoaded) {
      for (const item of nextList) {
        if (!state.knownComplaintIds.has(item.id)) {
          showToast(`New complaint received: ${item.ticketCode || item.id} (${item.shopName || "Shop"})`);
          break;
        }
      }
    }
    state.complaints = nextList;
    state.knownComplaintIds = new Set(nextList.map((c) => c.id));
    state.initialComplaintsLoaded = true;
    renderOverview();
    renderComplaints();
    renderReports();
  }, (err) => {
    console.warn("Complaints snapshot error:", err);
    showToast(`Complaints sync error: ${err.message}`);
  });
}

function normalizeStatus(raw) {
  const s = String(raw || "ACTIVE").toUpperCase();
  return s === "INACTIVE" || s === "SUSPENDED" ? s : "ACTIVE";
}

function statusBadgeClass(st) {
  if (st === "SUSPENDED") return "badge-danger";
  if (st === "INACTIVE") return "badge-warn";
  return "badge-ok";
}

function isProtectedAdminAccount(u) {
  if (!u) return false;
  return (u.email || "").toLowerCase() === BOOTSTRAP_ADMIN_EMAIL || state.adminUids.has(u.id);
}

function renderAll() {
  populateUserFilterSelects();
  renderOverview();
  renderUsers();
  renderAgents();
  renderComplaints();
  renderUnits();
  renderShopTypes();
  renderContactForm();
  renderReports();
  renderAuditLogs();
}

function renderOverview() {
  const now = Date.now();
  const sevenDaysAgo = now - 7 * 86400000;
  const totalUsers = state.users.length;
  const totalShops = state.shopProfiles.size || state.users.filter((u) => !!u.shopName).length;
  const newUsers = state.users.filter((u) => toMs(u.createdAt) >= sevenDaysAgo).length;
  const activeUsers = state.users.filter((u) => normalizeStatus(u.status) === "ACTIVE").length;
  const restrictedUsers = totalUsers - activeUsers;

  const unresolvedStatuses = new Set(["SUBMITTED", "UNDER_REVIEW", "AWAITING_USER_RESPONSE"]);
  const unresolvedCount = state.complaints.filter((c) => unresolvedStatuses.has(c.status)).length;
  const resolvedList = state.complaints.filter((c) => c.status === "RESOLVED" || c.status === "CLOSED");

  const durations = state.complaints
    .filter((c) => toMs(c.resolvedAt) > toMs(c.createdAt))
    .map((c) => (toMs(c.resolvedAt) - toMs(c.createdAt)) / 3600000);
  const avgHrs = durations.length ? (durations.reduce((a, b) => a + b, 0) / durations.length).toFixed(1) : "0.0";

  const navBadge = el("nav-complaints-badge");
  if (unresolvedCount > 0) {
    navBadge.textContent = String(unresolvedCount);
    navBadge.classList.remove("hidden");
  } else {
    navBadge.classList.add("hidden");
  }

  const kpis = [
    { label: "Total Registered Users", value: totalUsers, sub: `${newUsers} new in 7d` },
    { label: "Total Registered Shops", value: totalShops, sub: `${state.shopTypes.length || DEFAULT_SHOP_TYPES.length} categories` },
    { label: "Active Users", value: activeUsers, sub: `${restrictedUsers} inactive/suspended` },
    { label: "Unresolved Complaints", value: unresolvedCount, sub: `${resolvedList.length} resolved/closed` },
    { label: "Avg Resolution Time", value: `${avgHrs}h`, sub: `${durations.length} timed tickets` }
  ];

  el("overview-kpis").innerHTML = kpis.map((k) => `
    <div class="kpi-card">
      <div class="kpi-label">${escapeHtml(k.label)}</div>
      <div class="kpi-value">${escapeHtml(k.value)}</div>
      <div class="kpi-sub">${escapeHtml(k.sub)}</div>
    </div>
  `).join("");

  const statusCounts = ["SUBMITTED", "UNDER_REVIEW", "AWAITING_USER_RESPONSE", "RESOLVED", "CLOSED"].map((st) => ({
    st,
    count: state.complaints.filter((c) => c.status === st).length
  }));
  el("complaint-stats-box").innerHTML = statusCounts.map((r) => `
    <div class="stat-row">
      <span>${escapeHtml(r.st.replace(/_/g, " "))}</span>
      <strong>${r.count}</strong>
    </div>
  `).join("");

  const recent = [...state.users]
    .sort((a, b) => toMs(b.createdAt) - toMs(a.createdAt))
    .slice(0, 8);
  el("recent-users-tbody").innerHTML = recent.length
    ? recent.map((u) => {
      const st = normalizeStatus(u.status);
      return `
      <tr>
        <td>${escapeHtml(u.ownerName || "-")}</td>
        <td>${escapeHtml(u.shopName || "-")}</td>
        <td>${escapeHtml(u.shopType || "-")}</td>
        <td>${escapeHtml(u.city || "-")}</td>
        <td><span class="badge ${statusBadgeClass(st)}">${escapeHtml(st)}</span></td>
      </tr>
    `;
    }).join("")
    : `<tr><td colspan="5" class="muted">No registered users yet.</td></tr>`;

  renderCharts();
}

function renderCharts() {
  if (typeof Chart === "undefined") return;
  const destroyChart = (key) => { if (state.charts[key]) { state.charts[key].destroy(); delete state.charts[key]; } };

  // Build 6-month / date buckets for user registrations & shop growth
  const monthBuckets = new Map();
  const sortedUsers = [...state.users].sort((a, b) => toMs(a.createdAt) - toMs(b.createdAt));
  for (const u of sortedUsers) {
    const ms = toMs(u.createdAt);
    const label = ms ? new Date(ms).toISOString().slice(0, 7) : "Current";
    monthBuckets.set(label, (monthBuckets.get(label) || 0) + 1);
  }
  if (monthBuckets.size === 0) monthBuckets.set(new Date().toISOString().slice(0, 7), 0);
  const labels = Array.from(monthBuckets.keys());
  const counts = labels.map((l) => monthBuckets.get(l));
  let cum = 0;
  const cumulativeShops = counts.map((c) => (cum += c));

  destroyChart("userTrends");
  state.charts.userTrends = new Chart(el("chart-user-trends"), {
    type: "line",
    data: {
      labels,
      datasets: [{
        label: "New Users",
        data: counts,
        borderColor: "#0f766e",
        backgroundColor: "rgba(15, 118, 110, 0.14)",
        fill: true,
        tension: 0.3
      }]
    },
    options: { responsive: true, maintainAspectRatio: false }
  });

  destroyChart("shopGrowth");
  state.charts.shopGrowth = new Chart(el("chart-shop-growth"), {
    type: "bar",
    data: {
      labels,
      datasets: [{
        label: "Cumulative Shops",
        data: cumulativeShops,
        backgroundColor: "#14b8a6",
        borderRadius: 6
      }]
    },
    options: { responsive: true, maintainAspectRatio: false }
  });

  const cityMap = new Map();
  for (const u of state.users) {
    const c = (u.city || "Unspecified").trim();
    cityMap.set(c, (cityMap.get(c) || 0) + 1);
  }
  destroyChart("usersCity");
  state.charts.usersCity = new Chart(el("chart-users-city"), {
    type: "doughnut",
    data: {
      labels: cityMap.size ? Array.from(cityMap.keys()) : ["No data"],
      datasets: [{
        data: cityMap.size ? Array.from(cityMap.values()) : [1],
        backgroundColor: ["#0f766e", "#14b8a6", "#f59e0b", "#3b82f6", "#ec4899", "#8b5cf6"]
      }]
    },
    options: { responsive: true, maintainAspectRatio: false }
  });

  const typeMap = new Map();
  for (const u of state.users) {
    const t = (u.shopType || "General Store").trim();
    typeMap.set(t, (typeMap.get(t) || 0) + 1);
  }
  destroyChart("shopsType");
  state.charts.shopsType = new Chart(el("chart-shops-type"), {
    type: "bar",
    data: {
      labels: typeMap.size ? Array.from(typeMap.keys()) : ["No data"],
      datasets: [{
        label: "Shops",
        data: typeMap.size ? Array.from(typeMap.values()) : [0],
        backgroundColor: "#0284c7",
        borderRadius: 6
      }]
    },
    options: { responsive: true, maintainAspectRatio: false }
  });
}

function populateUserFilterSelects() {
  const cities = Array.from(new Set(state.users.map((u) => (u.city || "").trim()).filter(Boolean))).sort();
  const types = Array.from(new Set([
    ...state.shopTypes.map((t) => t.name),
    ...state.users.map((u) => (u.shopType || "").trim()).filter(Boolean)
  ])).sort();

  const agentMap = new Map();
  for (const ag of state.agents) {
    const code = (ag.agentCode || "").trim().toUpperCase();
    if (code) agentMap.set(code, `${ag.name || code} (${code})`);
  }
  for (const u of state.users) {
    const code = (u.referredByAgentCode || "").trim().toUpperCase();
    if (code && !agentMap.has(code)) {
      agentMap.set(code, `${u.referredByAgentName || code} (${code})`);
    }
  }

  const citySel = el("users-filter-city");
  const curCity = citySel.value;
  citySel.innerHTML = `<option value="">All Cities</option>` + cities.map((c) => `<option value="${escapeHtml(c)}">${escapeHtml(c)}</option>`).join("");
  citySel.value = curCity;

  const typeSel = el("users-filter-type");
  const curType = typeSel.value;
  typeSel.innerHTML = `<option value="">All Categories</option>` + types.map((t) => `<option value="${escapeHtml(t)}">${escapeHtml(t)}</option>`).join("");
  typeSel.value = curType;

  const agentSel = el("users-filter-agent");
  const curAgent = agentSel.value;
  agentSel.innerHTML = `<option value="">All Agents</option>` +
    Array.from(agentMap.entries()).map(([code, label]) => `<option value="${escapeHtml(code)}">${escapeHtml(label)}</option>`).join("");
  agentSel.value = curAgent;
}

function getFilteredUsers() {
  const q = el("users-search").value.trim().toLowerCase();
  const city = el("users-filter-city").value;
  const type = el("users-filter-type").value;
  const agent = el("users-filter-agent").value;
  const status = el("users-filter-status").value;
  const fromVal = el("users-filter-from").value;
  const toVal = el("users-filter-to").value;
  const fromMs = fromVal ? new Date(fromVal + "T00:00:00").getTime() : 0;
  const toMsLimit = toVal ? new Date(toVal + "T23:59:59").getTime() : Infinity;

  return state.users.filter((u) => {
    if (q) {
      const hay = `${u.ownerName || ""} ${u.shopName || ""} ${u.city || ""} ${u.email || ""} ${u.referredByAgentName || ""} ${u.referredByAgentCode || ""} ${u.id}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    if (city && (u.city || "").trim() !== city) return false;
    if (type && (u.shopType || "").trim() !== type) return false;
    if (agent && (u.referredByAgentCode || "").trim().toUpperCase() !== agent.toUpperCase()) return false;
    const st = normalizeStatus(u.status);
    if (status && st !== status) return false;
    const regMs = toMs(u.createdAt);
    if (fromMs && regMs < fromMs) return false;
    if (toMsLimit < Infinity && regMs > toMsLimit) return false;
    return true;
  });
}

function formatAgentCell(u) {
  const code = (u.referredByAgentCode || "").trim();
  const name = (u.referredByAgentName || "").trim();
  if (!code && !name) return `<span class="muted small">-</span>`;
  return `<strong>${escapeHtml(name || code)}</strong>${code ? `<br/><span class="mono muted small">${escapeHtml(code)}</span>` : ""}`;
}

function renderUsers() {
  const list = getFilteredUsers();
  el("users-tbody").innerHTML = list.length
    ? list.map((u) => {
      const st = normalizeStatus(u.status);
      const protectedAdmin = isProtectedAdminAccount(u);
      let actionButtons = `<button class="btn btn-outline btn-sm" data-view-user="${escapeHtml(u.id)}">Profile</button>`;
      if (protectedAdmin) {
        actionButtons += `<span class="badge badge-neutral">Protected Admin</span>`;
      } else if (st === "ACTIVE") {
        actionButtons += `
          <button class="btn btn-warn btn-sm" data-status-user="${escapeHtml(u.id)}" data-next-status="INACTIVE" data-action-label="Deactivate">Deactivate</button>
          <button class="btn btn-danger btn-sm" data-status-user="${escapeHtml(u.id)}" data-next-status="SUSPENDED" data-action-label="Suspend">Suspend</button>
        `;
      } else if (st === "INACTIVE") {
        actionButtons += `
          <button class="btn btn-primary btn-sm" data-status-user="${escapeHtml(u.id)}" data-next-status="ACTIVE" data-action-label="Activate">Activate</button>
          <button class="btn btn-danger btn-sm" data-status-user="${escapeHtml(u.id)}" data-next-status="SUSPENDED" data-action-label="Suspend">Suspend</button>
        `;
      } else {
        actionButtons += `
          <button class="btn btn-primary btn-sm" data-status-user="${escapeHtml(u.id)}" data-next-status="ACTIVE" data-action-label="Reactivate">Reactivate</button>
          <button class="btn btn-outline btn-sm" data-status-user="${escapeHtml(u.id)}" data-next-status="INACTIVE" data-action-label="Deactivate">Deactivate</button>
        `;
      }
      return `
        <tr>
          <td>
            <strong>${escapeHtml(u.ownerName || "-")}</strong><br/>
            <span class="muted small">${escapeHtml(u.email || "-")}</span><br/>
            <span class="mono muted">${escapeHtml(u.id)}</span>
          </td>
          <td>${escapeHtml(u.shopName || "-")}</td>
          <td>${escapeHtml(u.shopType || "-")}</td>
          <td>${escapeHtml(u.city || "-")}</td>
          <td>${formatAgentCell(u)}</td>
          <td>${escapeHtml(fmtDate(u.createdAt))}</td>
          <td>${escapeHtml(fmtDateTime(u.lastActiveAt))}</td>
          <td><span class="badge ${statusBadgeClass(st)}">${st}</span></td>
          <td><div style="display:flex;gap:6px;flex-wrap:wrap;">${actionButtons}</div></td>
        </tr>
      `;
    }).join("")
    : `<tr><td colspan="9" class="muted">No matching users found.</td></tr>`;

  el("users-tbody").querySelectorAll("[data-view-user]").forEach((btn) => {
    btn.addEventListener("click", () => openUserModal(btn.dataset.viewUser));
  });
  el("users-tbody").querySelectorAll("[data-status-user]").forEach((btn) => {
    btn.addEventListener("click", () => openStatusConfirmModal(btn.dataset.statusUser, btn.dataset.nextStatus, btn.dataset.actionLabel));
  });
}

function openStatusConfirmModal(uid, nextStatus, actionLabel) {
  const u = state.users.find((x) => x.id === uid);
  if (!u || isProtectedAdminAccount(u)) {
    showToast("Administrator accounts are protected from suspension or deactivation.");
    return;
  }
  state.pendingStatusChange = { uid, nextStatus, actionLabel, user: u };
  el("status-confirm-title").textContent = `${actionLabel} Account`;
  el("status-confirm-desc").textContent =
    `Confirm changing ${u.shopName || u.ownerName || uid} (${u.email || "-"}) from ${normalizeStatus(u.status)} to ${nextStatus}?`;
  el("status-confirm-reason").value = "";
  el("status-confirm-modal").classList.remove("hidden");
}

async function applyConfirmedStatusChange() {
  const pending = state.pendingStatusChange;
  if (!pending) return;
  const { uid, nextStatus, user } = pending;
  if (isProtectedAdminAccount(user)) {
    showToast("Administrator accounts cannot be suspended or deactivated.");
    el("status-confirm-modal").classList.add("hidden");
    return;
  }
  const reason = el("status-confirm-reason").value.trim().slice(0, 300);
  const adminEmail = state.user?.email || BOOTSTRAP_ADMIN_EMAIL;
  try {
    await updateDoc(doc(db, "users", uid), {
      status: nextStatus,
      statusChangedAt: serverTimestamp(),
      statusChangedBy: adminEmail,
      statusReason: reason,
      updatedAt: serverTimestamp()
    });
    const actionName =
      nextStatus === "SUSPENDED" ? "USER_SUSPENDED" :
      nextStatus === "INACTIVE" ? "USER_DEACTIVATED" :
      "USER_ACTIVATED";
    await writeAuditLog(
      actionName,
      uid,
      `Admin ${adminEmail} set account ${uid} status to ${nextStatus}${reason ? ` (Reason: ${reason})` : ""}`
    );
    el("status-confirm-modal").classList.add("hidden");
    state.pendingStatusChange = null;
    showToast(`Account updated to ${nextStatus}`);
    await loadAllData();
  } catch (err) {
    showToast(`Failed to update account: ${err.message}`);
  }
}

function renderAgents() {
  const tbody = el("agents-tbody");
  if (!tbody) return;
  tbody.innerHTML = state.agents.length
    ? state.agents.map((ag) => {
      const codeUpper = (ag.agentCode || "").trim().toUpperCase();
      const referrals = state.users.filter((u) =>
        (u.referredByAgentCode || "").trim().toUpperCase() === codeUpper ||
        (ag.id && u.referredByAgentId === ag.id)
      ).length;
      return `
        <tr>
          <td class="mono">${escapeHtml(codeUpper)}</td>
          <td>
            <strong>${escapeHtml(ag.name || "-")}</strong>
            ${ag.notes ? `<br/><span class="small muted">${escapeHtml(ag.notes)}</span>` : ""}
          </td>
          <td>${escapeHtml(ag.phone || "-")}</td>
          <td><strong>${referrals}</strong></td>
          <td><span class="badge ${ag.active !== false ? "badge-ok" : "badge-warn"}">${ag.active !== false ? "ACTIVE" : "INACTIVE"}</span></td>
          <td>
            <div style="display:flex;gap:6px;flex-wrap:wrap;">
              <button class="btn btn-outline btn-sm" data-edit-agent="${escapeHtml(ag.id)}">Edit</button>
              <button class="btn btn-outline btn-sm" data-toggle-agent="${escapeHtml(ag.id)}">${ag.active !== false ? "Disable" : "Enable"}</button>
            </div>
          </td>
        </tr>
      `;
    }).join("")
    : `<tr><td colspan="6" class="muted">No agents added yet.</td></tr>`;

  tbody.querySelectorAll("[data-edit-agent]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const ag = state.agents.find((x) => x.id === btn.dataset.editAgent);
      if (!ag) return;
      el("agent-doc-id").value = ag.id;
      el("agent-code").value = ag.agentCode || "";
      el("agent-name").value = ag.name || "";
      el("agent-phone").value = ag.phone || "";
      el("agent-notes").value = ag.notes || "";
      el("agent-active").checked = ag.active !== false;
    });
  });

  tbody.querySelectorAll("[data-toggle-agent]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const ag = state.agents.find((x) => x.id === btn.dataset.toggleAgent);
      if (!ag) return;
      try {
        await updateDoc(doc(db, "agents", ag.id), {
          active: ag.active === false,
          updatedAt: serverTimestamp()
        });
        await writeAuditLog("AGENT_STATUS", ag.id, `Toggled agent ${ag.agentCode} active=${ag.active === false}`);
        await loadAllData();
      } catch (err) {
        showToast(err.message);
      }
    });
  });
}

function openUserModal(uid) {
  const u = state.users.find((x) => x.id === uid);
  if (!u) return;
  const shop = state.shopProfiles.get(uid) || {};
  const userComplaints = state.complaints.filter((c) => c.userId === uid);
  const st = normalizeStatus(u.status);
  const agentDisplay = (u.referredByAgentName || u.referredByAgentCode)
    ? `${u.referredByAgentName || ""}${u.referredByAgentCode ? ` (${u.referredByAgentCode})` : ""}`
    : "-";

  const categoryName = shop.shopType || u.shopType || "General Store";
  const baseDefaults = defaultModulesForCategory(categoryName);
  const enabledOverrides = Array.isArray(shop.enabledModules) ? shop.enabledModules : [];
  const disabledOverrides = Array.isArray(shop.disabledModules) ? shop.disabledModules : [];
  const effectiveSet = new Set([...baseDefaults, ...enabledOverrides]);
  disabledOverrides.forEach((k) => effectiveSet.delete(k));

  el("user-modal-title").textContent = `${u.shopName || "Shop Profile"} — ${u.ownerName || ""}`;
  el("user-modal-body").innerHTML = `
    <div class="stack">
      <div class="row-2">
        <div><strong>User ID:</strong><div class="mono">${escapeHtml(u.id)}</div></div>
        <div><strong>Email:</strong><div>${escapeHtml(u.email || "-")}</div></div>
        <div><strong>Owner Name:</strong><div>${escapeHtml(u.ownerName || "-")}</div></div>
        <div><strong>Phone:</strong><div>${escapeHtml(shop.phone || u.phone || "-")}</div></div>
        <div><strong>Shop Name:</strong><div>${escapeHtml(shop.shopName || u.shopName || "-")}</div></div>
        <div><strong>Category &amp; City:</strong><div>${escapeHtml(categoryName)} &bull; ${escapeHtml(shop.city || u.city || "-")}</div></div>
        <div><strong>Account Status:</strong><div><span class="badge ${statusBadgeClass(st)}">${escapeHtml(st)}</span>${u.statusReason ? ` &bull; ${escapeHtml(u.statusReason)}` : ""}</div></div>
        <div><strong>Last Status Change:</strong><div>${escapeHtml(u.statusChangedBy || "-")} &bull; ${escapeHtml(fmtDateTime(u.statusChangedAt))}</div></div>
        <div><strong>Referring Agent:</strong><div>${escapeHtml(agentDisplay)}</div></div>
        <div><strong>Currency / Costing:</strong><div>${escapeHtml(shop.currency || "ETB")} / ${escapeHtml(shop.costingMethod || "FIFO")}</div></div>
        <div><strong>Registered / Last Active:</strong><div>${escapeHtml(fmtDateTime(u.createdAt))} / ${escapeHtml(fmtDateTime(u.lastActiveAt))}</div></div>
      </div>
      <hr/>
      <div>
        <h4>Business Modules (${effectiveSet.size} Industry Active + 11 Core)</h4>
        <div class="row-2" style="gap:6px;margin:8px 0;">
          ${INDUSTRY_MODULE_CATALOG.map((m) => `
            <label class="field checkbox-field" style="margin:0;">
              <input type="checkbox" data-user-mod="${escapeHtml(m.key)}" ${effectiveSet.has(m.key) ? "checked" : ""} />
              <span>${escapeHtml(m.label)}</span>
            </label>
          `).join("")}
        </div>
        <button id="save-user-modules-btn" class="btn btn-primary btn-sm" type="button">Save Module Overrides</button>
      </div>
      <hr/>
      <h4>Submitted Complaints (${userComplaints.length})</h4>
      ${userComplaints.length ? userComplaints.map((c) => `
        <div class="msg-bubble">
          <strong>${escapeHtml(c.ticketCode)} &bull; ${escapeHtml(c.subject)}</strong>
          <div class="small muted">${escapeHtml(c.status)} &bull; ${escapeHtml(c.priority)} &bull; ${escapeHtml(fmtDateTime(c.createdAt))}</div>
          <div>${escapeHtml(c.description || "")}</div>
        </div>
      `).join("") : `<p class="muted">No complaints submitted by this user.</p>`}
    </div>
  `;

  el("save-user-modules-btn")?.addEventListener("click", async () => {
    const selected = Array.from(el("user-modal-body").querySelectorAll("[data-user-mod]"))
      .filter((cb) => cb.checked)
      .map((cb) => cb.dataset.userMod);
    const defaultSet = new Set(baseDefaults);
    const nextEnabled = selected.filter((k) => !defaultSet.has(k));
    const nextDisabled = baseDefaults.filter((k) => !selected.includes(k));
    try {
      await updateDoc(doc(db, "shop_profiles", uid), {
        enabledModules: nextEnabled,
        disabledModules: nextDisabled,
        updatedAt: serverTimestamp()
      });
      await writeAuditLog("SHOP_MODULES_UPDATED", uid, `Updated module overrides for ${u.shopName || uid}`);
      showToast("Saved module overrides");
      await loadAllData();
    } catch (err) {
      showToast(`Module update failed (ensure updated firestore.rules are deployed): ${err.message}`);
    }
  });

  el("user-modal").classList.remove("hidden");
}

function exportUsers(format) {
  const rows = getFilteredUsers();
  const headers = ["User ID", "Owner Name", "Shop Name", "Shop Type", "City", "Email", "Phone", "Referring Agent Name", "Referring Agent Code", "Status", "Status Reason", "Registered Date", "Last Active"];
  const data = rows.map((u) => [
    u.id,
    u.ownerName || "",
    u.shopName || "",
    u.shopType || "",
    u.city || "",
    u.email || "",
    u.phone || "",
    u.referredByAgentName || "",
    u.referredByAgentCode || "",
    normalizeStatus(u.status),
    u.statusReason || "",
    fmtDate(u.createdAt),
    fmtDateTime(u.lastActiveAt)
  ]);

  if (format === "csv") {
    const csv = "\uFEFF" + [headers, ...data].map((r) => r.map((v) => `"${String(v).replace(/"/g, '""')}"`).join(",")).join("\n");
    downloadBlob(csv, "text/csv;charset=utf-8;", `minishop_users_${Date.now()}.csv`);
  } else {
    const html = `<html><head><meta charset="utf-8"></head><body><table border="1">
      <tr>${headers.map((h) => `<th>${escapeHtml(h)}</th>`).join("")}</tr>
      ${data.map((r) => `<tr>${r.map((c) => `<td>${escapeHtml(c)}</td>`).join("")}</tr>`).join("")}
    </table></body></html>`;
    downloadBlob(html, "application/vnd.ms-excel;charset=utf-8;", `minishop_users_${Date.now()}.xls`);
  }
}

function downloadBlob(content, mime, filename) {
  const blob = new Blob([content], { type: mime });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

function renderComplaints() {
  const q = el("complaints-search").value.trim().toLowerCase();
  const status = el("complaints-filter-status").value;
  const priority = el("complaints-filter-priority").value;

  const list = state.complaints.filter((c) => {
    if (q) {
      const hay = `${c.ticketCode || ""} ${c.shopName || ""} ${c.userEmail || ""} ${c.subject || ""} ${c.description || ""}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    if (status && c.status !== status) return false;
    if (priority && c.priority !== priority) return false;
    return true;
  });

  el("complaints-tbody").innerHTML = list.length
    ? list.map((c) => `
      <tr>
        <td>
          <strong class="mono">${escapeHtml(c.ticketCode || c.id)}</strong><br/>
          <span>${escapeHtml(c.subject || "")}</span>
        </td>
        <td>
          <strong>${escapeHtml(c.shopName || "-")}</strong><br/>
          <span class="small muted">${escapeHtml(c.userEmail || c.userId || "-")}</span>
        </td>
        <td>${escapeHtml(c.category || "-")}</td>
        <td><span class="badge ${c.priority === "URGENT" || c.priority === "HIGH" ? "badge-danger" : "badge-neutral"}">${escapeHtml(c.priority || "MEDIUM")}</span></td>
        <td><span class="badge ${c.status === "RESOLVED" || c.status === "CLOSED" ? "badge-ok" : "badge-warn"}">${escapeHtml(c.status || "SUBMITTED")}</span></td>
        <td>${escapeHtml(fmtDateTime(c.createdAt))}</td>
        <td>${escapeHtml(fmtResolution(c))}</td>
        <td><button class="btn btn-primary btn-sm" data-open-complaint="${escapeHtml(c.id)}">Manage</button></td>
      </tr>
    `).join("")
    : `<tr><td colspan="8" class="muted">No complaints match your filter.</td></tr>`;

  el("complaints-tbody").querySelectorAll("[data-open-complaint]").forEach((btn) => {
    btn.addEventListener("click", () => openComplaintModal(btn.dataset.openComplaint));
  });
}

function openComplaintModal(ticketDocId) {
  const c = state.complaints.find((x) => x.id === ticketDocId);
  if (!c) return;
  const statuses = ["SUBMITTED", "UNDER_REVIEW", "AWAITING_USER_RESPONSE", "RESOLVED", "CLOSED"];
  const priorities = ["LOW", "MEDIUM", "HIGH", "URGENT"];

  el("complaint-modal-title").textContent = `${c.ticketCode || c.id} — ${c.subject || "Complaint"}`;
  el("complaint-modal-body").innerHTML = `
    <div class="stack">
      <div class="row-2">
        <div><strong>Shop:</strong> ${escapeHtml(c.shopName || "-")}</div>
        <div><strong>User Email:</strong> ${escapeHtml(c.userEmail || c.userId || "-")}</div>
        <div><strong>Category:</strong> ${escapeHtml(c.category || "-")}</div>
        <div><strong>Submitted:</strong> ${escapeHtml(fmtDateTime(c.createdAt))}</div>
      </div>
      <div class="msg-bubble">${escapeHtml(c.description || "")}</div>
      ${c.attachmentBase64 ? `<div><strong>Attached Screenshot:</strong><br/><img class="screenshot-img" src="data:image/jpeg;base64,${escapeHtml(c.attachmentBase64)}" alt="Complaint screenshot"/></div>` : ""}

      <div class="row-2">
        <label class="field">
          <span>Status</span>
          <select id="cmp-status" class="input">
            ${statuses.map((s) => `<option value="${s}" ${c.status === s ? "selected" : ""}>${s}</option>`).join("")}
          </select>
        </label>
        <label class="field">
          <span>Priority</span>
          <select id="cmp-priority" class="input">
            ${priorities.map((p) => `<option value="${p}" ${c.priority === p ? "selected" : ""}>${p}</option>`).join("")}
          </select>
        </label>
      </div>

      <label class="field">
        <span>Administrator Response / Reply</span>
        <textarea id="cmp-reply" rows="3" class="input" placeholder="Write response to shop owner...">${escapeHtml(c.adminResponse || "")}</textarea>
      </label>

      <button id="cmp-save-btn" class="btn btn-primary">Save Status &amp; Send Reply</button>

      <hr/>
      <h4>Conversation Thread</h4>
      <div id="cmp-thread" class="thread-box"><span class="muted small">Loading messages...</span></div>
    </div>
  `;
  el("complaint-modal").classList.remove("hidden");

  if (state.unsubThread) { state.unsubThread(); state.unsubThread = null; }
  const msgQ = query(collection(db, "complaints", ticketDocId, "messages"), orderBy("createdAt", "asc"));
  state.unsubThread = onSnapshot(msgQ, (snap) => {
    const msgs = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
    el("cmp-thread").innerHTML = msgs.length
      ? msgs.map((m) => `
        <div class="msg-bubble ${m.senderRole === "ADMIN" ? "admin" : ""}">
          <div class="small muted"><strong>${escapeHtml(m.senderName || m.senderRole)}</strong> (${escapeHtml(m.senderRole)}) &bull; ${escapeHtml(fmtDateTime(m.createdAt))}</div>
          <div>${escapeHtml(m.body)}</div>
        </div>
      `).join("")
      : `<span class="muted small">No messages in thread yet.</span>`;
  }, (err) => {
    console.warn("Complaint thread snapshot error:", err);
    showToast(`Thread sync error: ${err.message}`);
  });

  el("cmp-save-btn").addEventListener("click", async () => {
    const nextStatus = el("cmp-status").value;
    const nextPriority = el("cmp-priority").value;
    const replyText = el("cmp-reply").value.trim();

    try {
      const updates = {
        status: nextStatus,
        priority: nextPriority,
        adminResponse: replyText,
        hasUnreadAdminReply: Boolean(replyText),
        updatedAt: serverTimestamp()
      };
      if (nextStatus === "RESOLVED" && !c.resolvedAt) {
        updates.resolvedAt = serverTimestamp();
      }
      await updateDoc(doc(db, "complaints", ticketDocId), updates);

      if (replyText) {
        const msgId = `msg_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`;
        await setDoc(doc(db, "complaints", ticketDocId, "messages", msgId), {
          ticketId: ticketDocId,
          userId: c.userId || "",
          senderId: state.user?.uid || "admin",
          senderName: `Admin (${state.user?.email || BOOTSTRAP_ADMIN_EMAIL})`,
          senderRole: "ADMIN",
          body: replyText,
          createdAt: serverTimestamp()
        });
      }

      await writeAuditLog("COMPLAINT_UPDATED", ticketDocId, `Updated ${c.ticketCode || ticketDocId} to ${nextStatus}/${nextPriority}`);
      showToast("Complaint updated & reply published");
      el("complaint-modal").classList.add("hidden");
    } catch (err) {
      showToast(`Failed to update complaint: ${err.message}`);
    }
  });
}

function renderUnits() {
  el("units-tbody").innerHTML = state.units.length
    ? state.units.map((u) => `
      <tr>
        <td class="mono">${escapeHtml(u.unitId || u.id)}</td>
        <td>${escapeHtml(u.nameEn)}</td>
        <td>${escapeHtml(u.nameAm)}</td>
        <td>${escapeHtml(u.nameOm)}</td>
        <td>${escapeHtml(u.symbol || "")}</td>
        <td><span class="badge ${u.active !== false ? "badge-ok" : "badge-danger"}">${u.active !== false ? "Yes" : "No"}</span></td>
        <td><button class="btn btn-outline btn-sm" data-edit-unit="${escapeHtml(u.unitId || u.id)}">Edit</button></td>
      </tr>
    `).join("")
    : `<tr><td colspan="7" class="muted">No measurement units yet. Click "Seed Defaults".</td></tr>`;

  el("units-tbody").querySelectorAll("[data-edit-unit]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const u = state.units.find((x) => (x.unitId || x.id) === btn.dataset.editUnit);
      if (!u) return;
      el("unit-id").value = u.unitId || u.id;
      el("unit-symbol").value = u.symbol || "";
      el("unit-en").value = u.nameEn || "";
      el("unit-am").value = u.nameAm || "";
      el("unit-om").value = u.nameOm || "";
      el("unit-order").value = u.sortOrder ?? 1;
      el("unit-active").checked = u.active !== false;
    });
  });
}

async function seedDefaultUnits() {
  try {
    for (const u of DEFAULT_UNITS) {
      await setDoc(doc(db, "measurement_units", u.unitId), {
        unitId: u.unitId,
        nameEn: u.nameEn,
        nameAm: u.nameAm,
        nameOm: u.nameOm,
        symbol: u.symbol,
        active: true,
        sortOrder: u.sortOrder,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    }
    await writeAuditLog("UNITS_SEEDED", "measurement_units", "Seeded default multilingual measurement units");
    showToast("Default measurement units seeded");
    await loadAllData();
  } catch (err) {
    showToast(`Seed failed: ${err.message}`);
  }
}

function renderShopTypes() {
  const modContainer = el("type-default-modules");
  if (modContainer && !modContainer.children.length) {
    modContainer.innerHTML = INDUSTRY_MODULE_CATALOG.map((m) => `
      <label class="field checkbox-field" style="margin:0;">
        <input type="checkbox" data-type-mod="${escapeHtml(m.key)}" />
        <span>${escapeHtml(m.label)}</span>
      </label>
    `).join("");
  }

  el("shop-types-tbody").innerHTML = state.shopTypes.length
    ? state.shopTypes.map((t) => {
      const mods = Array.isArray(t.defaultModules) ? t.defaultModules : defaultModulesForCategory(t.name);
      return `
      <tr>
        <td class="mono">${escapeHtml(t.id)}</td>
        <td>${escapeHtml(t.name)}</td>
        <td>${mods.length ? escapeHtml(mods.map(moduleLabel).join(", ")) : `<span class="muted">Core only</span>`}</td>
        <td>${escapeHtml(t.sortOrder ?? 0)}</td>
        <td><span class="badge ${t.active !== false ? "badge-ok" : "badge-danger"}">${t.active !== false ? "Active" : "Disabled"}</span></td>
        <td>
          <button class="btn btn-outline btn-sm" data-toggle-type="${escapeHtml(t.id)}">
            ${t.active !== false ? "Disable" : "Enable"}
          </button>
        </td>
      </tr>
    `;
    }).join("")
    : `<tr><td colspan="6" class="muted">No shop categories yet. Click "Seed Defaults".</td></tr>`;

  el("shop-types-tbody").querySelectorAll("[data-toggle-type]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const t = state.shopTypes.find((x) => x.id === btn.dataset.toggleType);
      if (!t) return;
      try {
        await updateDoc(doc(db, "shop_types", t.id), {
          active: t.active === false,
          updatedAt: serverTimestamp()
        });
        await writeAuditLog("SHOP_TYPE_UPDATED", t.id, `Toggled shop type ${t.name}`);
        await loadAllData();
      } catch (err) {
        showToast(err.message);
      }
    });
  });
}

async function seedDefaultShopTypes() {
  try {
    for (let i = 0; i < DEFAULT_SHOP_TYPES.length; i++) {
      const name = DEFAULT_SHOP_TYPES[i];
      const typeId = name.toLowerCase().replace(/[^a-z0-9]+/g, "_");
      await setDoc(doc(db, "shop_types", typeId), {
        name,
        defaultModules: CATEGORY_DEFAULT_MODULES[typeId] || [],
        active: true,
        sortOrder: i + 1,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    }
    await writeAuditLog("SHOP_TYPES_SEEDED", "shop_types", "Seeded 11 universal shop categories");
    showToast("Default shop categories seeded");
    await loadAllData();
  } catch (err) {
    showToast(`Seed failed: ${err.message}`);
  }
}

function renderContactForm() {
  const c = state.contactConfig || {};
  el("cfg-email").value = c.officialEmail || "";
  el("cfg-phone").value = c.supportPhone || "";
  el("cfg-website").value = c.websiteUrl || "";
  el("cfg-telegram").value = c.telegramUrl || "";
  el("cfg-facebook").value = c.facebookUrl || "";
  el("cfg-tiktok").value = c.tiktokUrl || "";
  el("cfg-x").value = c.xUrl || "";
  el("cfg-instagram").value = c.instagramUrl || "";
  el("cfg-youtube").value = c.youtubeUrl || "";
}

function renderReports() {
  const activeCount = state.users.filter((u) => normalizeStatus(u.status) === "ACTIVE").length;
  const openComplaints = state.complaints.filter((c) => ["SUBMITTED", "UNDER_REVIEW", "AWAITING_USER_RESPONSE"].includes(c.status)).length;
  const byCategory = new Map();
  state.users.forEach((u) => {
    const cat = (u.shopType || "General Store").trim() || "General Store";
    byCategory.set(cat, (byCategory.get(cat) || 0) + 1);
  });
  const catRows = Array.from(byCategory.entries())
    .sort((a, b) => b[1] - a[1])
    .map(([cat, count]) => `<div class="stat-row"><span>${escapeHtml(cat)}</span><strong>${count}</strong></div>`)
    .join("");

  el("platform-report-body").innerHTML = `
    <div class="stat-row"><span>Registered Shop Accounts</span><strong>${state.users.length}</strong></div>
    <div class="stat-row"><span>Active Accounts</span><strong>${activeCount}</strong></div>
    <div class="stat-row"><span>Registered Field Agents</span><strong>${state.agents.length}</strong></div>
    <div class="stat-row"><span>Configured Multilingual Measurement Units</span><strong>${state.units.length}</strong></div>
    <div class="stat-row"><span>Configured Shop Categories</span><strong>${state.shopTypes.length}</strong></div>
    <div class="stat-row"><span>Total Support Tickets / Open Tickets</span><strong>${state.complaints.length} / ${openComplaints}</strong></div>
    <hr/>
    <h4>Businesses by Category</h4>
    ${catRows || `<p class="muted">No categorized shops yet.</p>`}
  `;
}

function renderAuditLogs() {
  el("audit-tbody").innerHTML = state.auditLogs.length
    ? state.auditLogs.map((l) => `
      <tr>
        <td>${escapeHtml(fmtDateTime(l.createdAt))}</td>
        <td>${escapeHtml(l.adminEmail || "-")}</td>
        <td><span class="badge badge-neutral">${escapeHtml(l.action || "-")}</span></td>
        <td class="mono">${escapeHtml(l.targetId || "-")}</td>
        <td>${escapeHtml(l.summary || "-")}</td>
      </tr>
    `).join("")
    : `<tr><td colspan="5" class="muted">No audit logs recorded yet.</td></tr>`;
}

function bindEvents() {
  document.querySelectorAll(".nav-item").forEach((btn) => {
    btn.addEventListener("click", () => {
      document.querySelectorAll(".nav-item").forEach((b) => b.classList.remove("active"));
      btn.classList.add("active");
      const sec = btn.dataset.section;
      document.querySelectorAll(".section").forEach((s) => s.classList.remove("active"));
      el(`sec-${sec}`).classList.add("active");
      el("section-title").textContent = btn.querySelector(".nav-label").textContent;
      el("sidebar").classList.remove("open");
    });
  });

  el("mobile-menu-btn").addEventListener("click", () => el("sidebar").classList.toggle("open"));
  el("refresh-data-btn").addEventListener("click", loadAllData);

  const toggleTheme = () => {
    const next = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
    setTheme(next);
  };
  el("theme-toggle-btn").addEventListener("click", toggleTheme);
  el("settings-theme-btn").addEventListener("click", toggleTheme);

  const showAuthError = (msg) => {
    el("auth-info")?.classList.add("hidden");
    const box = el("auth-error");
    if (!box) return;
    box.textContent = msg;
    box.classList.remove("hidden");
  };

  const showAuthInfo = (msg) => {
    el("auth-error")?.classList.add("hidden");
    const box = el("auth-info");
    if (!box) return;
    box.textContent = msg;
    box.classList.remove("hidden");
  };

  const clearAuthAlerts = () => {
    el("auth-error")?.classList.add("hidden");
    el("auth-info")?.classList.add("hidden");
  };

  const friendlyAuthError = (err, fallback) => {
    const code = err?.code || "";
    if (code === "auth/invalid-email") return "Please enter a valid email address.";
    if (code === "auth/invalid-credential" || code === "auth/wrong-password" || code === "auth/user-not-found") {
      return "Invalid email or password. Double-check your credentials or reset your password.";
    }
    if (code === "auth/operation-not-allowed") {
      return "Email/Password sign-in is not enabled yet in Firebase Console (Authentication → Sign-in method → Email/Password). You can still use the Google / Gmail tab above.";
    }
    if (code === "auth/too-many-requests") {
      return "Too many attempts. Please wait a moment and try again.";
    }
    if (code === "auth/popup-closed-by-user" || code === "auth/cancelled-popup-request") {
      return "Sign-in window was closed before completing.";
    }
    return err?.message || fallback;
  };

  const switchAuthTab = (mode) => {
    clearAuthAlerts();
    const isGoogle = mode === "google";
    el("auth-tab-google")?.classList.toggle("active", isGoogle);
    el("auth-tab-google")?.setAttribute("aria-selected", String(isGoogle));
    el("auth-tab-email")?.classList.toggle("active", !isGoogle);
    el("auth-tab-email")?.setAttribute("aria-selected", String(!isGoogle));
    el("auth-panel-google")?.classList.toggle("hidden", !isGoogle);
    el("email-signin-form")?.classList.toggle("hidden", isGoogle);
  };

  el("auth-tab-google")?.addEventListener("click", () => switchAuthTab("google"));
  el("auth-tab-email")?.addEventListener("click", () => switchAuthTab("email"));

  const startGoogleSignIn = async (hintEmail = "") => {
    clearAuthAlerts();
    const provider = new GoogleAuthProvider();
    const params = { prompt: "select_account" };
    if (hintEmail) params.login_hint = hintEmail;
    provider.setCustomParameters(params);
    try {
      await signInWithPopup(auth, provider);
    } catch (err) {
      if (err?.code === "auth/popup-blocked" || err?.code === "auth/operation-not-supported-in-this-environment") {
        await signInWithRedirect(auth, provider);
      } else {
        showAuthError(friendlyAuthError(err, "Google sign-in failed."));
      }
    }
  };

  el("manual-gmail-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const email = el("manual-email-input").value.trim().toLowerCase();
    if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      showAuthError("Please enter a valid Gmail or Google email address.");
      return;
    }
    await startGoogleSignIn(email);
  });

  el("google-signin-btn").addEventListener("click", async () => {
    await startGoogleSignIn("");
  });

  el("email-signin-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    clearAuthAlerts();
    const email = el("email-input").value.trim().toLowerCase();
    const password = el("password-input").value;
    if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      showAuthError("Please enter a valid email address.");
      return;
    }
    if (!password) {
      showAuthError("Please enter your password.");
      return;
    }
    const btn = el("email-signin-btn");
    btn.disabled = true;
    try {
      await signInWithEmailAndPassword(auth, email, password);
    } catch (err) {
      showAuthError(friendlyAuthError(err, "Email sign-in failed."));
    } finally {
      btn.disabled = false;
    }
  });

  el("forgot-password-btn")?.addEventListener("click", async () => {
    clearAuthAlerts();
    const email = el("email-input").value.trim().toLowerCase();
    if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      showAuthError("Enter your admin email above first, then click Forgot password.");
      return;
    }
    try {
      await sendPasswordResetEmail(auth, email);
      showAuthInfo(`Password reset link sent to ${email}. Check your inbox and spam folder.`);
    } catch (err) {
      showAuthError(friendlyAuthError(err, "Could not send password reset email."));
    }
  });

  const handleSignOut = async () => {
    stopRealtimeListeners();
    state.initialUsersLoaded = false;
    state.initialComplaintsLoaded = false;
    state.knownUserIds.clear();
    state.knownComplaintIds.clear();
    await signOut(auth);
  };
  el("signout-btn").addEventListener("click", handleSignOut);
  el("unauthorized-signout-btn").addEventListener("click", handleSignOut);

  ["users-search", "users-filter-city", "users-filter-type", "users-filter-agent", "users-filter-status", "users-filter-from", "users-filter-to"]
    .forEach((id) => el(id).addEventListener("input", renderUsers));

  ["complaints-search", "complaints-filter-status", "complaints-filter-priority"]
    .forEach((id) => el(id).addEventListener("input", renderComplaints));

  el("export-users-csv-btn").addEventListener("click", () => exportUsers("csv"));
  el("export-users-xls-btn").addEventListener("click", () => exportUsers("xls"));

  el("close-user-modal").addEventListener("click", () => el("user-modal").classList.add("hidden"));
  el("close-complaint-modal").addEventListener("click", () => {
    if (state.unsubThread) { state.unsubThread(); state.unsubThread = null; }
    el("complaint-modal").classList.add("hidden");
  });
  el("close-status-modal").addEventListener("click", () => el("status-confirm-modal").classList.add("hidden"));
  el("cancel-status-confirm-btn").addEventListener("click", () => el("status-confirm-modal").classList.add("hidden"));
  el("apply-status-confirm-btn").addEventListener("click", applyConfirmedStatusChange);

  el("agent-form-reset-btn").addEventListener("click", () => {
    el("agent-doc-id").value = "";
    el("agent-form").reset();
    el("agent-active").checked = true;
  });

  el("agent-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const rawCode = el("agent-code").value.trim().toUpperCase();
    const cleanName = el("agent-name").value.trim();
    if (!/^[A-Z0-9_-]{2,32}$/.test(rawCode) || !cleanName) {
      showToast("Valid Agent Code (2-32 chars) and Name are required.");
      return;
    }
    const existingId = el("agent-doc-id").value.trim();
    const docId = existingId || `agent_${rawCode.toLowerCase().replace(/[^a-z0-9_-]/g, "_")}`;
    const dup = state.agents.find((a) => a.id !== docId && (a.agentCode || "").toUpperCase() === rawCode);
    if (dup) {
      showToast(`Agent code ${rawCode} is already used by ${dup.name}`);
      return;
    }
    try {
      const existingDoc = state.agents.find((a) => a.id === docId);
      if (!existingDoc) {
        await setDoc(doc(db, "agents", docId), {
          agentCode: rawCode,
          name: cleanName.slice(0, 120),
          phone: el("agent-phone").value.trim().slice(0, 40),
          notes: el("agent-notes").value.trim().slice(0, 500),
          active: el("agent-active").checked,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        });
      } else {
        await updateDoc(doc(db, "agents", docId), {
          agentCode: rawCode,
          name: cleanName.slice(0, 120),
          phone: el("agent-phone").value.trim().slice(0, 40),
          notes: el("agent-notes").value.trim().slice(0, 500),
          active: el("agent-active").checked,
          updatedAt: serverTimestamp()
        });
      }
      await writeAuditLog("AGENT_UPSERT", docId, `Saved agent ${rawCode} (${cleanName})`);
      showToast(`Saved agent ${cleanName} (${rawCode})`);
      el("agent-doc-id").value = "";
      e.target.reset();
      el("agent-active").checked = true;
      await loadAllData();
    } catch (err) {
      showToast(`Failed to save agent: ${err.message}`);
    }
  });

  el("seed-units-btn").addEventListener("click", seedDefaultUnits);
  el("seed-types-btn").addEventListener("click", seedDefaultShopTypes);

  el("unit-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const unitId = el("unit-id").value.trim().toLowerCase().replace(/[^a-z0-9_-]/g, "_");
    const payload = {
      unitId,
      nameEn: el("unit-en").value.trim(),
      nameAm: el("unit-am").value.trim(),
      nameOm: el("unit-om").value.trim(),
      symbol: el("unit-symbol").value.trim(),
      active: el("unit-active").checked,
      sortOrder: Number(el("unit-order").value) || 1,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    };
    try {
      await setDoc(doc(db, "measurement_units", unitId), payload);
      await writeAuditLog("UNIT_UPSERT", unitId, `Saved multilingual unit ${payload.nameEn}`);
      showToast(`Saved measurement unit "${payload.nameEn}"`);
      e.target.reset();
      await loadAllData();
    } catch (err) {
      showToast(`Failed to save unit: ${err.message}`);
    }
  });

  el("shop-type-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const name = el("type-name").value.trim();
    const rawId = el("type-id").value.trim() || name;
    const typeId = rawId.toLowerCase().replace(/[^a-z0-9_-]+/g, "_");
    const defaultModules = Array.from(el("type-default-modules")?.querySelectorAll("[data-type-mod]") || [])
      .filter((cb) => cb.checked)
      .map((cb) => cb.dataset.typeMod);
    try {
      await setDoc(doc(db, "shop_types", typeId), {
        name,
        defaultModules,
        active: el("type-active").checked,
        sortOrder: Number(el("type-order").value) || 1,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
      await writeAuditLog("SHOP_TYPE_UPSERT", typeId, `Saved shop category ${name} (${defaultModules.length} default modules)`);
      showToast(`Saved category "${name}"`);
      e.target.reset();
      await loadAllData();
    } catch (err) {
      showToast(`Failed to save category: ${err.message}`);
    }
  });

  el("contact-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = {
      officialEmail: el("cfg-email").value.trim(),
      supportPhone: el("cfg-phone").value.trim(),
      websiteUrl: el("cfg-website").value.trim(),
      telegramUrl: el("cfg-telegram").value.trim(),
      facebookUrl: el("cfg-facebook").value.trim(),
      tiktokUrl: el("cfg-tiktok").value.trim(),
      xUrl: el("cfg-x").value.trim(),
      instagramUrl: el("cfg-instagram").value.trim(),
      youtubeUrl: el("cfg-youtube").value.trim(),
      updatedAt: serverTimestamp()
    };
    try {
      await setDoc(doc(db, "app_config", "contact"), payload);
      await writeAuditLog("CONTACT_CONFIG_UPDATED", "contact", "Published Contact Us & social links");
      showToast("Contact & social media configuration published");
    } catch (err) {
      showToast(`Publish failed: ${err.message}`);
    }
  });

  el("download-platform-report-btn").addEventListener("click", () => {
    const csv = [
      "Metric,Value",
      `Total Users,${state.users.length}`,
      `Active Users,${state.users.filter((u) => normalizeStatus(u.status) === "ACTIVE").length}`,
      `Registered Agents,${state.agents.length}`,
      `Total Complaints,${state.complaints.length}`,
      `Measurement Units,${state.units.length}`,
      `Shop Categories,${state.shopTypes.length}`
    ].join("\n");
    downloadBlob("\uFEFF" + csv, "text/csv;charset=utf-8;", `minishop_platform_summary_${Date.now()}.csv`);
  });
}

initTheme();
bindEvents();
getRedirectResult(auth).catch(() => {});

onAuthStateChanged(auth, async (user) => {
  state.user = user;
  if (!user) {
    stopRealtimeListeners();
    state.isAdmin = false;
    state.users = [];
    state.agents = [];
    state.adminUids.clear();
    state.shopProfiles = new Map();
    state.complaints = [];
    state.units = [];
    state.shopTypes = [];
    state.contactConfig = {};
    state.auditLogs = [];
    state.initialUsersLoaded = false;
    state.initialComplaintsLoaded = false;
    state.knownUserIds.clear();
    state.knownComplaintIds.clear();
    el("auth-gate").classList.remove("hidden");
    el("app-shell").classList.add("hidden");
    el("unauthorized-panel").classList.add("hidden");
    return;
  }

  const ok = await verifyAdminAccess(user);
  if (state.user?.uid !== user.uid) return;
  state.isAdmin = ok;
  if (!ok) {
    stopRealtimeListeners();
    state.users = [];
    state.agents = [];
    state.adminUids.clear();
    state.shopProfiles = new Map();
    state.complaints = [];
    state.auditLogs = [];
    el("auth-gate").classList.remove("hidden");
    el("app-shell").classList.add("hidden");
    el("unauthorized-text").textContent = `Account ${user.email} is not authorized as an administrator.`;
    el("unauthorized-panel").classList.remove("hidden");
    return;
  }

  el("auth-gate").classList.add("hidden");
  el("unauthorized-panel").classList.add("hidden");
  el("app-shell").classList.remove("hidden");
  el("admin-email-label").textContent = user.email || user.uid;

  await loadAllData();
  if (state.user?.uid !== user.uid || !state.isAdmin) return;
  startRealtimeListeners();
});
