import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signOut,
  onAuthStateChanged
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";

const firebaseConfig = {
  apiKey: "AIzaSyDOtaVbPUu2ezXIcciIaKqIObY60iADZCU",
  authDomain: "gen-lang-client-0964870841.firebaseapp.com",
  projectId: "gen-lang-client-0964870841",
  storageBucket: "gen-lang-client-0964870841.firebasestorage.app",
  messagingSenderId: "1053676896283",
  appId: "1:1053676896283:android:3023bf2971ba7f7ce978be"
};

const ADMIN_EMAILS = ["firebase7248@gmail.com", "maheshambaliya72@gmail.com"];

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: "select_account" });

const el = {
  authScreen: document.getElementById("authScreen"),
  adminShell: document.getElementById("adminShell"),
  protocolAlert: document.getElementById("protocolAlert"),
  authErrorBox: document.getElementById("authErrorBox"),
  btnGoogleSignIn: document.getElementById("btnGoogleSignIn"),
  btnGoogleSignInLabel: document.getElementById("btnGoogleSignInLabel"),
  adminEmailLabel: document.getElementById("adminEmailLabel"),
  btnSignOut: document.getElementById("btnSignOut"),

  sidebar: document.getElementById("sidebar"),
  btnMobileMenu: document.getElementById("btnMobileMenu"),
  navItems: Array.from(document.querySelectorAll(".nav-item[data-tab]")),
  tabPanels: Array.from(document.querySelectorAll(".tab-panel")),
  navPendingBadge: document.getElementById("navPendingBadge"),

  kpiTotalInstalls: document.getElementById("kpiTotalInstalls"),
  kpiActivePlans: document.getElementById("kpiActivePlans"),
  kpiPendingRequests: document.getElementById("kpiPendingRequests"),
  kpiUpdateSummary: document.getElementById("kpiUpdateSummary"),
  kpiUpdateMeta: document.getElementById("kpiUpdateMeta"),
  kpiBlockedCount: document.getElementById("kpiBlockedCount"),
  kpiChannelCount: document.getElementById("kpiChannelCount"),
  dashServerUrlValue: document.getElementById("dashServerUrlValue"),
  btnCopyServerUrl: document.getElementById("btnCopyServerUrl"),
  dashRecentUsersBody: document.getElementById("dashRecentUsersBody"),
  dashPendingBody: document.getElementById("dashPendingBody"),
  btnDashSyncNow: document.getElementById("btnDashSyncNow"),
  btnDashRefreshFeed: document.getElementById("btnDashRefreshFeed"),
  btnGoUsersAll: document.getElementById("btnGoUsersAll"),
  btnGoUsersPending: document.getElementById("btnGoUsersPending"),

  filterPills: Array.from(document.querySelectorAll(".pill[data-filter]")),
  inputSearchUsers: document.getElementById("inputSearchUsers"),
  btnExportCsv: document.getElementById("btnExportCsv"),
  usersTableBody: document.getElementById("usersTableBody"),

  credentialForm: document.getElementById("credentialForm"),
  inputCredId: document.getElementById("inputCredId"),
  inputCredUserId: document.getElementById("inputCredUserId"),
  inputCredPassword: document.getElementById("inputCredPassword"),
  inputCredNote: document.getElementById("inputCredNote"),
  btnSaveCred: document.getElementById("btnSaveCred"),
  btnCancelCredEdit: document.getElementById("btnCancelCredEdit"),
  credentialsTableBody: document.getElementById("credentialsTableBody"),

  shieldBanForm: document.getElementById("shieldBanForm"),
  inputBanTarget: document.getElementById("inputBanTarget"),
  inputBanReason: document.getElementById("inputBanReason"),
  inputBanTargetType: document.getElementById("inputBanTargetType"),
  inputBanDays: document.getElementById("inputBanDays"),
  btnBanSubmit: document.getElementById("btnBanSubmit"),
  btnUnblockAll: document.getElementById("btnUnblockAll"),
  shieldTableBody: document.getElementById("shieldTableBody"),

  feedForm: document.getElementById("feedForm"),
  inputIncludeDefaultFeed: document.getElementById("inputIncludeDefaultFeed"),
  inputChannelFeedUrl: document.getElementById("inputChannelFeedUrl"),
  addPlaylistForm: document.getElementById("addPlaylistForm"),
  inputPlaylistName: document.getElementById("inputPlaylistName"),
  inputPlaylistUrl: document.getElementById("inputPlaylistUrl"),
  btnAddPlaylist: document.getElementById("btnAddPlaylist"),
  playlistsTableBody: document.getElementById("playlistsTableBody"),
  btnReloadChannels: document.getElementById("btnReloadChannels"),
  channelsSummaryLabel: document.getElementById("channelsSummaryLabel"),
  inputSearchChannels: document.getElementById("inputSearchChannels"),
  channelsTableBody: document.getElementById("channelsTableBody"),

  playerForm: document.getElementById("playerForm"),
  inputPlayerAutoRetry: document.getElementById("inputPlayerAutoRetry"),
  inputPlayerQuality: document.getElementById("inputPlayerQuality"),
  inputPlayerUserAgent: document.getElementById("inputPlayerUserAgent"),

  appUpdateForm: document.getElementById("appUpdateForm"),
  inputUpdateEnabled: document.getElementById("inputUpdateEnabled"),
  inputUpdateForce: document.getElementById("inputUpdateForce"),
  inputTargetVersionCode: document.getElementById("inputTargetVersionCode"),
  inputTargetVersionName: document.getElementById("inputTargetVersionName"),
  inputUpdateTitle: document.getElementById("inputUpdateTitle"),
  inputUpdateButtonText: document.getElementById("inputUpdateButtonText"),
  inputUpdateUrl: document.getElementById("inputUpdateUrl"),
  inputUpdateWhatsNew: document.getElementById("inputUpdateWhatsNew"),
  inputUpdateMessage: document.getElementById("inputUpdateMessage"),
  appUpdateStatusText: document.getElementById("appUpdateStatusText"),
  btnDisableAppUpdate: document.getElementById("btnDisableAppUpdate"),
  btnSaveAppUpdate: document.getElementById("btnSaveAppUpdate"),
  appManageTableBody: document.getElementById("appManageTableBody"),

  noticeForm: document.getElementById("noticeForm"),
  inputNoticeEnabled: document.getElementById("inputNoticeEnabled"),
  inputNoticeText: document.getElementById("inputNoticeText"),

  settingsForm: document.getElementById("settingsForm"),
  inputLockEnabled: document.getElementById("inputLockEnabled"),
  inputPlanName: document.getElementById("inputPlanName"),
  inputPlanPrice: document.getElementById("inputPlanPrice"),
  inputPlanDays: document.getElementById("inputPlanDays"),
  inputUpiId: document.getElementById("inputUpiId"),
  inputMerchantName: document.getElementById("inputMerchantName"),
  settingsStatusText: document.getElementById("settingsStatusText"),
  btnSaveSettings: document.getElementById("btnSaveSettings"),
  btnExportConfigJson: document.getElementById("btnExportConfigJson"),

  toast: document.getElementById("toast")
};

const DEFAULT_SETTINGS = {
  planName: "1 Month Premium",
  planPriceInr: 100,
  planDurationDays: 30,
  upiId: "",
  upiMerchantName: "MiniTV Premium",
  lockEnabled: false,
  noticeEnabled: false,
  noticeText: "",
  channelFeedUrl: "",
  includeDefaultFeed: false,
  playerAutoRetry: true,
  playerDefaultQuality: "Auto",
  playerUserAgent: "",
  updateEnabled: false,
  updateVersionCode: 1,
  updateVersionName: "1.0",
  updateForce: false,
  updateTitle: "Update Available",
  updateWhatsNew: "",
  updateMessage: "",
  updateUrl: "",
  updateButtonText: "UPDATE NOW"
};

let currentAdminUser = null;
let allUsers = [];
let allCredentials = [];
let blockedEntries = [];
let allPlaylists = [];
let liveChannels = [];
let feedPreviewErrors = [];
let currentFilter = "all";
let targetVersionCode = 1;
let currentSettings = { ...DEFAULT_SETTINGS };
let lastFeedSignature = "";
let toastTimer = null;
let pollTimer = null;

if (window.location.protocol === "file:") {
  el.protocolAlert.classList.remove("hidden");
}

function showToast(msg) {
  el.toast.textContent = msg;
  el.toast.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.toast.classList.add("hidden"), 3200);
}

function showAuthError(msg) {
  el.authErrorBox.textContent = msg;
  el.authErrorBox.classList.remove("hidden");
}

function clearAuthError() {
  el.authErrorBox.textContent = "";
  el.authErrorBox.classList.add("hidden");
}

function switchTab(tabKey) {
  el.navItems.forEach((btn) => btn.classList.toggle("active", btn.dataset.tab === tabKey));
  el.tabPanels.forEach((panel) => panel.classList.toggle("active", panel.id === `tab-${tabKey}`));
  el.sidebar.classList.remove("open");
}

function toMillis(val) {
  if (!val) return 0;
  const num = Number(val);
  return Number.isFinite(num) ? num : 0;
}

function formatDateTime(val) {
  const ms = toMillis(val);
  if (!ms) return "—";
  return new Date(ms).toLocaleString("en-GB", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "numeric",
    minute: "2-digit",
    hour12: true
  });
}

function clampInt(val, min, max, fallback) {
  const num = Math.round(Number(val));
  if (!Number.isFinite(num)) return fallback;
  return Math.max(min, Math.min(max, num));
}

function isPlanActive(u) {
  return u.planStatus === "active" && toMillis(u.planExpiresAt) > Date.now();
}

function remainingDays(u) {
  const expMs = toMillis(u.planExpiresAt);
  if (expMs <= Date.now()) return 0;
  return Math.floor((expMs - Date.now()) / 86400000) + 1;
}

function isUserUpdated(u) {
  return Number(u.appVersionCode || 1) >= targetVersionCode;
}

async function apiRequest(path, options = {}) {
  if (!currentAdminUser) {
    throw new Error("Admin not signed in");
  }
  const token = await currentAdminUser.getIdToken();
  const res = await fetch(path, {
    method: options.method || "GET",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${token}`
    },
    body: options.body ? JSON.stringify(options.body) : undefined,
    cache: "no-store"
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `HTTP ${res.status}`);
  }
  return data;
}

async function refreshAdminState(quiet = false) {
  if (!currentAdminUser) return;
  try {
    const data = await apiRequest("/api/admin/state");
    currentSettings = { ...DEFAULT_SETTINGS, ...(data.settings || {}) };
    allCredentials = Array.isArray(data.credentials) ? data.credentials : [];
    allPlaylists = Array.isArray(data.playlists) ? data.playlists : [];
    allUsers = Array.isArray(data.users) ? data.users : [];
    blockedEntries = Array.isArray(data.blockedDevices) ? data.blockedDevices : [];
    targetVersionCode = Math.max(1, Number(currentSettings.updateVersionCode || 1));

    const activeFormFocused = document.activeElement &&
      ["INPUT", "TEXTAREA", "SELECT"].includes(document.activeElement.tagName);
    if (!activeFormFocused) {
      syncFormsFromSettings();
    }

    renderAll();
    maybeRefreshChannels();
  } catch (err) {
    if (!quiet) {
      showToast(`Sync error: ${err.message}`);
    }
  }
}

function startPolling() {
  stopPolling();
  pollTimer = setInterval(() => refreshAdminState(true), 5000);
}

function stopPolling() {
  if (pollTimer) {
    clearInterval(pollTimer);
    pollTimer = null;
  }
}

async function refreshServerUrlBanner() {
  if (!el.dashServerUrlValue) return;
  const host = window.location.hostname;
  if (host && host !== "localhost" && host !== "127.0.0.1") {
    el.dashServerUrlValue.textContent = window.location.origin;
    return;
  }
  try {
    const res = await fetch("/api/server-info", { cache: "no-store" });
    const info = await res.json();
    if (Array.isArray(info.lanUrls) && info.lanUrls.length > 0) {
      el.dashServerUrlValue.textContent = info.lanUrls[0];
      return;
    }
  } catch {
    // fallback below
  }
  el.dashServerUrlValue.textContent = window.location.origin;
}

async function persistSettings(partial, feedbackMsg) {
  const merged = { ...currentSettings, ...partial };
  const data = await apiRequest("/api/admin/settings", {
    method: "POST",
    body: merged
  });
  currentSettings = { ...DEFAULT_SETTINGS, ...(data.settings || merged) };
  targetVersionCode = Math.max(1, Number(currentSettings.updateVersionCode || 1));
  syncFormsFromSettings();
  renderAll();
  maybeRefreshChannels();
  showToast(feedbackMsg);
}

function syncFormsFromSettings() {
  el.inputLockEnabled.checked = Boolean(currentSettings.lockEnabled);
  el.inputPlanName.value = currentSettings.planName || "1 Month Premium";
  el.inputPlanPrice.value = String(currentSettings.planPriceInr ?? 100);
  el.inputPlanDays.value = String(currentSettings.planDurationDays ?? 30);
  el.inputUpiId.value = currentSettings.upiId || "";
  el.inputMerchantName.value = currentSettings.upiMerchantName || "MiniTV Premium";

  el.inputNoticeEnabled.checked = Boolean(currentSettings.noticeEnabled);
  el.inputNoticeText.value = currentSettings.noticeText || "";

  el.inputIncludeDefaultFeed.checked = Boolean(currentSettings.includeDefaultFeed);
  el.inputChannelFeedUrl.value = currentSettings.channelFeedUrl || "";

  el.inputPlayerAutoRetry.checked = Boolean(currentSettings.playerAutoRetry);
  el.inputPlayerQuality.value = currentSettings.playerDefaultQuality || "Auto";
  el.inputPlayerUserAgent.value = currentSettings.playerUserAgent || "";

  el.inputUpdateEnabled.checked = Boolean(currentSettings.updateEnabled);
  el.inputUpdateForce.checked = Boolean(currentSettings.updateForce);
  el.inputTargetVersionCode.value = String(currentSettings.updateVersionCode || 1);
  el.inputTargetVersionName.value = currentSettings.updateVersionName || "1.0";
  el.inputUpdateTitle.value = currentSettings.updateTitle || "";
  el.inputUpdateButtonText.value = currentSettings.updateButtonText || "UPDATE NOW";
  el.inputUpdateUrl.value = currentSettings.updateUrl || "";
  el.inputUpdateWhatsNew.value = currentSettings.updateWhatsNew || "";
  el.inputUpdateMessage.value = currentSettings.updateMessage || "";
  el.appUpdateStatusText.textContent = currentSettings.updateEnabled
    ? `Status: ACTIVE — Pushing v${currentSettings.updateVersionName || "1.0"} (Code ${currentSettings.updateVersionCode || 1})${currentSettings.updateForce ? " [FORCED]" : " [Optional]"}`
    : "Status: Update Popup Off";
}

function getActiveFeedUrls() {
  const urls = [];
  if (currentSettings.includeDefaultFeed && /^https?:\/\//i.test(currentSettings.channelFeedUrl || "")) {
    urls.push(currentSettings.channelFeedUrl.trim());
  }
  for (const pl of allPlaylists) {
    if (pl.enabled && pl.url && /^https?:\/\//i.test(pl.url.trim())) {
      const u = pl.url.trim();
      if (!urls.includes(u)) urls.push(u);
    }
  }
  return urls;
}

function maybeRefreshChannels() {
  const sig = getActiveFeedUrls().join("|");
  if (sig !== lastFeedSignature) {
    lastFeedSignature = sig;
    fetchLiveChannels();
  }
}

async function fetchLiveChannels() {
  const activeUrls = getActiveFeedUrls();
  if (activeUrls.length === 0) {
    liveChannels = [];
    feedPreviewErrors = [];
    renderAll();
    return;
  }
  try {
    const data = await apiRequest("/api/admin/channels-preview", {
      method: "POST",
      body: { urls: activeUrls }
    });
    liveChannels = Array.isArray(data.channels) ? data.channels : [];
    feedPreviewErrors = Array.isArray(data.errors) ? data.errors : [];
  } catch (err) {
    liveChannels = [];
    feedPreviewErrors = [err.message];
  }
  renderAll();
}

function renderAll() {
  const total = allUsers.length;
  const activeCount = allUsers.filter((u) => isPlanActive(u)).length;
  const pendingUsers = allUsers.filter((u) => u.planStatus === "pending");
  const updatedCount = allUsers.filter((u) => isUserUpdated(u)).length;
  const outdatedCount = Math.max(0, total - updatedCount);

  el.kpiTotalInstalls.textContent = String(total);
  el.kpiActivePlans.textContent = String(activeCount);
  el.kpiPendingRequests.textContent = String(pendingUsers.length);
  el.kpiUpdateSummary.textContent = `${updatedCount} / ${outdatedCount}`;
  el.kpiUpdateMeta.textContent = `Updated vs Outdated (vCode ${targetVersionCode}+)`;
  el.kpiBlockedCount.textContent = String(blockedEntries.length);
  el.kpiChannelCount.textContent = String(liveChannels.length);

  if (pendingUsers.length > 0) {
    el.navPendingBadge.textContent = String(pendingUsers.length);
    el.navPendingBadge.classList.remove("hidden");
  } else {
    el.navPendingBadge.classList.add("hidden");
  }

  renderDashboardRecentUsers();
  renderDashboardPending(pendingUsers);
  renderUsersTable();
  renderCredentialsTable();
  renderShieldTable();
  renderAppManageTable();
  renderPlaylistsTable();
  renderChannelsTable();
}

function renderDashboardRecentUsers() {
  el.dashRecentUsersBody.innerHTML = "";
  if (allUsers.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 5;
    td.className = "empty-cell";
    td.textContent = "No users registered yet. When users sign in with MRAHIR / MRAHIR7250, their Name, Phone, Device ID & IP appear here.";
    tr.appendChild(td);
    el.dashRecentUsersBody.appendChild(tr);
    return;
  }

  for (const u of allUsers.slice(0, 10)) {
    const tr = document.createElement("tr");

    const tdUser = document.createElement("td");
    const n = document.createElement("div");
    n.className = "cell-title";
    n.textContent = u.displayName || "MiniTV User";
    const idSub = document.createElement("div");
    idSub.className = "cell-sub";
    idSub.textContent = `User ID: ${u.customUserId || "—"}`;
    tdUser.append(n, idSub);

    const tdPhone = document.createElement("td");
    tdPhone.textContent = u.deviceModel || "Android Device";

    const tdDev = document.createElement("td");
    const code = document.createElement("code");
    code.textContent = u.deviceId || "—";
    tdDev.appendChild(code);

    const tdIp = document.createElement("td");
    const ipBadge = document.createElement("span");
    ipBadge.className = "badge badge-sky";
    ipBadge.textContent = u.ipAddress || "Unavailable";
    tdIp.appendChild(ipBadge);

    const tdSeen = document.createElement("td");
    tdSeen.className = "cell-sub";
    tdSeen.textContent = formatDateTime(u.lastActiveAt || u.updatedAt);

    tr.append(tdUser, tdPhone, tdDev, tdIp, tdSeen);
    el.dashRecentUsersBody.appendChild(tr);
  }
}

function renderDashboardPending(pendingUsers) {
  el.dashPendingBody.innerHTML = "";
  if (pendingUsers.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 5;
    td.className = "empty-cell";
    td.textContent = "No pending UTR requests.";
    tr.appendChild(td);
    el.dashPendingBody.appendChild(tr);
    return;
  }

  for (const u of pendingUsers.slice(0, 8)) {
    const tr = document.createElement("tr");
    const tdUser = document.createElement("td");
    const n = document.createElement("div");
    n.className = "cell-title";
    n.textContent = u.displayName || u.deviceModel || "MiniTV User";
    const em = document.createElement("div");
    em.className = "cell-sub";
    em.textContent = `ID: ${u.customUserId || "—"} • IP: ${u.ipAddress || "—"}`;
    tdUser.append(n, em);

    const tdDev = document.createElement("td");
    const c = document.createElement("code");
    c.textContent = u.deviceId || u.userId || "—";
    tdDev.appendChild(c);

    const tdUtr = document.createElement("td");
    tdUtr.textContent = u.utrReference || "—";

    const tdPlan = document.createElement("td");
    tdPlan.textContent = `₹${u.planPriceInr ?? currentSettings.planPriceInr} (${currentSettings.planDurationDays}d)`;

    const tdAct = document.createElement("td");
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "btn btn-crimson-outline btn-sm";
    btn.textContent = `Approve ${currentSettings.planDurationDays}d`;
    btn.addEventListener("click", () => handleActivateUser(u, btn));
    tdAct.appendChild(btn);

    tr.append(tdUser, tdDev, tdUtr, tdPlan, tdAct);
    el.dashPendingBody.appendChild(tr);
  }
}

function renderUsersTable() {
  const q = el.inputSearchUsers.value.trim().toLowerCase();
  const filtered = allUsers.filter((u) => {
    const active = isPlanActive(u);
    const updated = isUserUpdated(u);
    if (currentFilter === "pending" && u.planStatus !== "pending") return false;
    if (currentFilter === "active" && !active) return false;
    if (currentFilter === "locked" && (active || u.planStatus === "pending")) return false;
    if (currentFilter === "outdated" && updated) return false;
    if (!q) return true;
    return [u.displayName, u.customUserId, u.userId, u.deviceId, u.ipAddress, u.deviceModel, u.utrReference, u.appVersionName]
      .filter(Boolean).join(" ").toLowerCase().includes(q);
  });

  el.usersTableBody.innerHTML = "";
  if (filtered.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 6;
    td.className = "empty-cell";
    td.textContent = allUsers.length === 0
      ? "No registered users yet. Users appear automatically after signing in with your User ID & Password."
      : "No users match the filter/search.";
    tr.appendChild(td);
    el.usersTableBody.appendChild(tr);
    return;
  }

  for (const u of filtered) {
    const tr = document.createElement("tr");

    const tdUser = document.createElement("td");
    const nameEl = document.createElement("div");
    nameEl.className = "cell-title";
    nameEl.textContent = u.displayName || "MiniTV User";
    const credSub = document.createElement("div");
    credSub.className = "cell-sub";
    credSub.textContent = `User ID: ${u.customUserId || "—"}`;
    tdUser.append(nameEl, credSub);

    const tdDevice = document.createElement("td");
    const phoneEl = document.createElement("div");
    phoneEl.className = "cell-title";
    phoneEl.textContent = `${u.deviceModel || "Device"} • Android ${u.androidVersion || "?"}`;
    const devRow = document.createElement("div");
    devRow.className = "device-row";
    const devCode = document.createElement("code");
    devCode.textContent = u.deviceId || "Unknown";
    const copyBtn = document.createElement("button");
    copyBtn.type = "button";
    copyBtn.className = "copy-btn";
    copyBtn.textContent = "Copy ID";
    copyBtn.addEventListener("click", async () => {
      const val = u.deviceId || u.userId || "";
      try {
        await navigator.clipboard.writeText(val);
        showToast("Copied Device ID");
      } catch {
        showToast(val);
      }
    });
    devRow.append(devCode, copyBtn);
    const ipRow = document.createElement("div");
    ipRow.className = "cell-sub";
    ipRow.textContent = `IP Address: ${u.ipAddress || "Unavailable"}`;
    tdDevice.append(phoneEl, devRow, ipRow);

    const tdVer = document.createElement("td");
    const updated = isUserUpdated(u);
    const updBadge = document.createElement("span");
    updBadge.className = `badge ${updated ? "badge-sky" : "badge-rose"}`;
    updBadge.textContent = updated ? "Updated" : "Outdated";
    const verSub = document.createElement("div");
    verSub.className = "cell-sub";
    verSub.textContent = `v${u.appVersionName || "1.0"} (Code ${u.appVersionCode || 1})`;
    tdVer.append(updBadge, verSub);

    const tdPlan = document.createElement("td");
    const active = isPlanActive(u);
    const badge = document.createElement("span");
    if (active) {
      badge.className = "badge badge-green";
      badge.textContent = `ACTIVE • ${remainingDays(u)}d left`;
    } else if (u.planStatus === "pending") {
      badge.className = "badge badge-sky";
      badge.textContent = "PENDING UTR";
    } else if (u.planStatus === "expired" || u.planStatus === "active") {
      badge.className = "badge badge-red";
      badge.textContent = "EXPIRED";
    } else {
      badge.className = "badge badge-amber";
      badge.textContent = currentSettings.lockEnabled ? "FREE / LOCKED" : "FREE ACCESS";
    }
    const detail = document.createElement("div");
    detail.className = "cell-sub";
    detail.textContent = u.utrReference
      ? `UTR: ${u.utrReference}`
      : active
      ? `Expires: ${formatDateTime(u.planExpiresAt)}`
      : `₹${u.planPriceInr ?? currentSettings.planPriceInr} • ${u.planName || currentSettings.planName}`;
    tdPlan.append(badge, detail);

    const tdActive = document.createElement("td");
    tdActive.className = "cell-sub";
    tdActive.textContent = formatDateTime(u.lastActiveAt || u.updatedAt);

    const tdActions = document.createElement("td");
    const grp = document.createElement("div");
    grp.className = "action-group";

    const btnActivate = document.createElement("button");
    btnActivate.type = "button";
    btnActivate.className = "btn btn-crimson-outline btn-sm";
    btnActivate.textContent = `Activate ${currentSettings.planDurationDays}d`;
    btnActivate.addEventListener("click", () => handleActivateUser(u, btnActivate));

    const btnLock = document.createElement("button");
    btnLock.type = "button";
    btnLock.className = "btn btn-outline btn-sm";
    btnLock.textContent = "Lock";
    btnLock.addEventListener("click", () => handleLockUser(u, btnLock));

    const btnBan = document.createElement("button");
    btnBan.type = "button";
    btnBan.className = "btn btn-outline btn-sm";
    btnBan.textContent = "Ban";
    btnBan.addEventListener("click", () => quickBanUser(u));

    const btnRemove = document.createElement("button");
    btnRemove.type = "button";
    btnRemove.className = "btn btn-outline btn-sm";
    btnRemove.textContent = "Remove";
    btnRemove.addEventListener("click", () => handleDeleteUser(u, btnRemove));

    grp.append(btnActivate, btnLock, btnBan, btnRemove);
    tdActions.appendChild(grp);

    tr.append(tdUser, tdDevice, tdVer, tdPlan, tdActive, tdActions);
    el.usersTableBody.appendChild(tr);
  }
}

function resetCredentialForm() {
  el.inputCredId.value = "";
  el.inputCredUserId.value = "";
  el.inputCredPassword.value = "";
  el.inputCredNote.value = "";
  el.btnSaveCred.textContent = "Save Credential";
  el.btnCancelCredEdit.classList.add("hidden");
}

function renderCredentialsTable() {
  el.credentialsTableBody.innerHTML = "";
  if (allCredentials.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 5;
    td.className = "empty-cell";
    td.textContent = "No app credentials configured.";
    tr.appendChild(td);
    el.credentialsTableBody.appendChild(tr);
    return;
  }

  for (const c of allCredentials) {
    const tr = document.createElement("tr");

    const tdUser = document.createElement("td");
    tdUser.className = "cell-title";
    tdUser.textContent = c.userId;

    const tdPass = document.createElement("td");
    const code = document.createElement("code");
    code.textContent = c.password;
    tdPass.appendChild(code);

    const tdNote = document.createElement("td");
    tdNote.className = "cell-sub";
    tdNote.textContent = c.note || "—";

    const tdStatus = document.createElement("td");
    const badge = document.createElement("span");
    badge.className = `badge ${c.enabled ? "badge-green" : "badge-amber"}`;
    badge.textContent = c.enabled ? "ACTIVE" : "DISABLED";
    tdStatus.appendChild(badge);

    const tdAct = document.createElement("td");
    const grp = document.createElement("div");
    grp.className = "action-group";

    const btnEdit = document.createElement("button");
    btnEdit.type = "button";
    btnEdit.className = "btn btn-outline btn-sm";
    btnEdit.textContent = "Edit";
    btnEdit.addEventListener("click", () => {
      el.inputCredId.value = c.id;
      el.inputCredUserId.value = c.userId;
      el.inputCredPassword.value = c.password;
      el.inputCredNote.value = c.note || "";
      el.btnSaveCred.textContent = "Update Credential";
      el.btnCancelCredEdit.classList.remove("hidden");
      el.inputCredUserId.focus();
    });

    const btnToggle = document.createElement("button");
    btnToggle.type = "button";
    btnToggle.className = "btn btn-outline btn-sm";
    btnToggle.textContent = c.enabled ? "Disable" : "Enable";
    btnToggle.addEventListener("click", async () => {
      btnToggle.disabled = true;
      try {
        await apiRequest("/api/admin/credentials/toggle", {
          method: "POST",
          body: { id: c.id }
        });
        await refreshAdminState(true);
        showToast(`${c.userId} ${c.enabled ? "disabled" : "enabled"}`);
      } catch (err) {
        showToast(`Failed: ${err.message}`);
      } finally {
        btnToggle.disabled = false;
      }
    });

    const btnDel = document.createElement("button");
    btnDel.type = "button";
    btnDel.className = "btn btn-crimson-outline btn-sm";
    btnDel.textContent = "Delete";
    btnDel.addEventListener("click", async () => {
      btnDel.disabled = true;
      try {
        await apiRequest("/api/admin/credentials/delete", {
          method: "POST",
          body: { id: c.id }
        });
        await refreshAdminState(true);
        showToast(`Deleted ${c.userId}`);
      } catch (err) {
        showToast(`Delete failed: ${err.message}`);
      } finally {
        btnDel.disabled = false;
      }
    });

    grp.append(btnEdit, btnToggle, btnDel);
    tdAct.appendChild(grp);
    tr.append(tdUser, tdPass, tdNote, tdStatus, tdAct);
    el.credentialsTableBody.appendChild(tr);
  }
}

function renderShieldTable() {
  el.shieldTableBody.innerHTML = "";
  if (blockedEntries.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 6;
    td.className = "empty-cell";
    td.textContent = "No blocked accounts, devices, or IPs in Security Shield.";
    tr.appendChild(td);
    el.shieldTableBody.appendChild(tr);
    return;
  }

  for (const entry of blockedEntries) {
    const tr = document.createElement("tr");

    const tdTarget = document.createElement("td");
    tdTarget.className = "cell-title";
    tdTarget.textContent = entry.targetValue || entry.id;

    const tdType = document.createElement("td");
    const typeBadge = document.createElement("span");
    typeBadge.className = "badge badge-rose";
    typeBadge.textContent = entry.targetType === "uid"
      ? "User Key"
      : entry.targetType === "ip"
      ? "IP Address"
      : "Device ID";
    tdType.appendChild(typeBadge);

    const tdReason = document.createElement("td");
    tdReason.textContent = entry.reason || "Blocked by admin";

    const tdDur = document.createElement("td");
    tdDur.className = "cell-sub";
    tdDur.textContent = entry.durationDays > 0 ? `${entry.durationDays} day(s)` : "Permanent";

    const tdExp = document.createElement("td");
    tdExp.textContent = entry.durationDays > 0 && entry.expiresAt
      ? formatDateTime(entry.expiresAt)
      : "Never";

    const tdAction = document.createElement("td");
    const btnUnblock = document.createElement("button");
    btnUnblock.type = "button";
    btnUnblock.className = "btn btn-outline btn-sm";
    btnUnblock.textContent = "Unblock";
    btnUnblock.addEventListener("click", async () => {
      btnUnblock.disabled = true;
      try {
        await apiRequest("/api/admin/shield/unblock", {
          method: "POST",
          body: { id: entry.id }
        });
        await refreshAdminState(true);
        showToast(`Unblocked ${entry.targetValue || entry.id}`);
      } catch (err) {
        showToast(`Unblock failed: ${err.message}`);
      } finally {
        btnUnblock.disabled = false;
      }
    });
    tdAction.appendChild(btnUnblock);

    tr.append(tdTarget, tdType, tdReason, tdDur, tdExp, tdAction);
    el.shieldTableBody.appendChild(tr);
  }
}

function renderAppManageTable() {
  el.appManageTableBody.innerHTML = "";
  if (allUsers.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 5;
    td.className = "empty-cell";
    td.textContent = "No user telemetry recorded yet.";
    tr.appendChild(td);
    el.appManageTableBody.appendChild(tr);
    return;
  }

  for (const u of allUsers) {
    const tr = document.createElement("tr");
    const tdUser = document.createElement("td");
    tdUser.textContent = `${u.displayName || "User"} (${u.customUserId || "—"})`;

    const tdDev = document.createElement("td");
    const phone = document.createElement("div");
    phone.textContent = u.deviceModel || "Device";
    const code = document.createElement("code");
    code.textContent = u.deviceId || "—";
    tdDev.append(phone, code);

    const tdVer = document.createElement("td");
    tdVer.textContent = `v${u.appVersionName || "1.0"} (Code ${u.appVersionCode || 1})`;

    const tdState = document.createElement("td");
    const updated = isUserUpdated(u);
    const badge = document.createElement("span");
    badge.className = `badge ${updated ? "badge-sky" : "badge-rose"}`;
    badge.textContent = updated ? "Updated" : "Outdated";
    tdState.appendChild(badge);

    const tdSeen = document.createElement("td");
    tdSeen.className = "cell-sub";
    tdSeen.textContent = formatDateTime(u.lastActiveAt || u.updatedAt);

    tr.append(tdUser, tdDev, tdVer, tdState, tdSeen);
    el.appManageTableBody.appendChild(tr);
  }
}

function renderPlaylistsTable() {
  el.playlistsTableBody.innerHTML = "";
  if (allPlaylists.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 4;
    td.className = "empty-cell";
    td.textContent = "No custom playlists added yet. Add a JSON or M3U URL above.";
    tr.appendChild(td);
    el.playlistsTableBody.appendChild(tr);
    return;
  }

  for (const pl of allPlaylists) {
    const tr = document.createElement("tr");

    const tdName = document.createElement("td");
    tdName.className = "cell-title";
    tdName.textContent = pl.name || "Playlist";

    const tdUrl = document.createElement("td");
    const code = document.createElement("code");
    code.textContent = pl.url || "";
    tdUrl.appendChild(code);

    const tdStatus = document.createElement("td");
    const badge = document.createElement("span");
    badge.className = `badge ${pl.enabled ? "badge-green" : "badge-amber"}`;
    badge.textContent = pl.enabled ? "ACTIVE" : "DISABLED";
    tdStatus.appendChild(badge);

    const tdAct = document.createElement("td");
    const grp = document.createElement("div");
    grp.className = "action-group";

    const btnToggle = document.createElement("button");
    btnToggle.type = "button";
    btnToggle.className = "btn btn-outline btn-sm";
    btnToggle.textContent = pl.enabled ? "Disable" : "Enable";
    btnToggle.addEventListener("click", async () => {
      btnToggle.disabled = true;
      try {
        await apiRequest("/api/admin/playlists/toggle", {
          method: "POST",
          body: { id: pl.id }
        });
        await refreshAdminState(true);
        showToast(`${pl.name} ${pl.enabled ? "disabled" : "enabled"}`);
      } catch (err) {
        showToast(`Update failed: ${err.message}`);
      } finally {
        btnToggle.disabled = false;
      }
    });

    const btnRemove = document.createElement("button");
    btnRemove.type = "button";
    btnRemove.className = "btn btn-crimson-outline btn-sm";
    btnRemove.textContent = "Remove";
    btnRemove.addEventListener("click", async () => {
      btnRemove.disabled = true;
      try {
        await apiRequest("/api/admin/playlists/delete", {
          method: "POST",
          body: { id: pl.id }
        });
        await refreshAdminState(true);
        showToast(`Removed ${pl.name}`);
      } catch (err) {
        showToast(`Remove failed: ${err.message}`);
      } finally {
        btnRemove.disabled = false;
      }
    });

    grp.append(btnToggle, btnRemove);
    tdAct.appendChild(grp);
    tr.append(tdName, tdUrl, tdStatus, tdAct);
    el.playlistsTableBody.appendChild(tr);
  }
}

function renderChannelsTable() {
  const q = el.inputSearchChannels.value.trim().toLowerCase();
  const filtered = liveChannels.filter((ch) => {
    if (!q) return true;
    return `${ch.name} ${ch.category}`.toLowerCase().includes(q);
  });

  if (feedPreviewErrors.length > 0) {
    el.channelsSummaryLabel.textContent = `Showing ${filtered.length} of ${liveChannels.length} channels (Warnings: ${feedPreviewErrors.join(", ")})`;
  } else {
    el.channelsSummaryLabel.textContent = `Showing ${filtered.length} of ${liveChannels.length} channels`;
  }
  el.channelsTableBody.innerHTML = "";

  if (filtered.length === 0) {
    const tr = document.createElement("tr");
    const td = document.createElement("td");
    td.colSpan = 4;
    td.className = "empty-cell";
    td.textContent = liveChannels.length === 0
      ? "No channels loaded yet. Add and enable a playlist above."
      : "No matching channels.";
    tr.appendChild(td);
    el.channelsTableBody.appendChild(tr);
    return;
  }

  for (const ch of filtered.slice(0, 200)) {
    const tr = document.createElement("tr");
    const tdName = document.createElement("td");
    tdName.className = "cell-title";
    tdName.textContent = ch.name;

    const tdCat = document.createElement("td");
    const b = document.createElement("span");
    b.className = "badge badge-rose";
    b.textContent = ch.category || "All";
    tdCat.appendChild(b);

    const tdSrv = document.createElement("td");
    tdSrv.textContent = `${ch.serverCount} server(s)`;

    const tdDrm = document.createElement("td");
    tdDrm.className = "cell-sub";
    tdDrm.textContent = ch.drm || "None";

    tr.append(tdName, tdCat, tdSrv, tdDrm);
    el.channelsTableBody.appendChild(tr);
  }
}

async function handleActivateUser(u, button) {
  button.disabled = true;
  try {
    const days = clampInt(currentSettings.planDurationDays, 1, 3650, 30);
    await apiRequest("/api/admin/users/activate", {
      method: "POST",
      body: { userId: u.userId, durationDays: days }
    });
    await refreshAdminState(true);
    showToast(`Activated ${u.displayName || u.userId} for ${days} days`);
  } catch (err) {
    showToast(`Activation failed: ${err.message}`);
  } finally {
    button.disabled = false;
  }
}

async function handleLockUser(u, button) {
  button.disabled = true;
  try {
    await apiRequest("/api/admin/users/lock", {
      method: "POST",
      body: { userId: u.userId }
    });
    await refreshAdminState(true);
    showToast(`Locked ${u.displayName || u.userId}`);
  } catch (err) {
    showToast(`Lock failed: ${err.message}`);
  } finally {
    button.disabled = false;
  }
}

async function handleDeleteUser(u, button) {
  button.disabled = true;
  try {
    await apiRequest("/api/admin/users/delete", {
      method: "POST",
      body: { userId: u.userId }
    });
    await refreshAdminState(true);
    showToast(`Removed ${u.displayName || u.deviceId}`);
  } catch (err) {
    showToast(`Remove failed: ${err.message}`);
  } finally {
    button.disabled = false;
  }
}

function quickBanUser(u) {
  switchTab("shield");
  const target = u.deviceId || u.ipAddress || u.userId || "";
  el.inputBanTarget.value = target;
  el.inputBanTargetType.value = u.deviceId ? "device" : u.ipAddress ? "ip" : "uid";
  el.inputBanReason.value = `Blocked user (${u.displayName || u.deviceModel || "Admin action"})`;
  el.inputBanTarget.focus();
}

function exportUsersCsv() {
  if (allUsers.length === 0) {
    showToast("No users to export");
    return;
  }
  const headers = [
    "UserName", "LoginUserID", "PhoneName", "DeviceID", "IPAddress", "AndroidVersion",
    "AppVersionName", "AppVersionCode", "UpdatedStatus", "PlanStatus", "UTR", "ExpiresAt", "LastActiveAt"
  ];
  const esc = (v) => `"${String(v ?? "").replace(/"/g, '""')}"`;
  const rows = allUsers.map((u) => [
    u.displayName || "", u.customUserId || "", u.deviceModel || "", u.deviceId || "", u.ipAddress || "", u.androidVersion || "",
    u.appVersionName || "", u.appVersionCode ?? "", isUserUpdated(u) ? "Updated" : "Outdated",
    isPlanActive(u) ? "active" : (u.planStatus || "free"), u.utrReference || "",
    formatDateTime(u.planExpiresAt), formatDateTime(u.lastActiveAt || u.updatedAt)
  ]);
  const csv = [headers, ...rows].map((r) => r.map(esc).join(",")).join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `minitv-users-${new Date().toISOString().slice(0, 10)}.csv`;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}

// Navigation & UI Events
el.navItems.forEach((btn) => btn.addEventListener("click", () => switchTab(btn.dataset.tab)));
el.btnMobileMenu.addEventListener("click", () => el.sidebar.classList.toggle("open"));
el.btnGoUsersAll.addEventListener("click", () => {
  switchTab("users");
  el.filterPills.forEach((p) => p.classList.toggle("active", p.dataset.filter === "all"));
  currentFilter = "all";
  renderUsersTable();
});
el.btnGoUsersPending.addEventListener("click", () => {
  switchTab("users");
  el.filterPills.forEach((p) => p.classList.toggle("active", p.dataset.filter === "pending"));
  currentFilter = "pending";
  renderUsersTable();
});

el.btnDashSyncNow.addEventListener("click", async () => {
  await refreshAdminState(false);
  showToast("Synced with backend");
});

el.btnDashRefreshFeed.addEventListener("click", async () => {
  await fetchLiveChannels();
  showToast("Live channels reloaded");
});

if (el.btnCopyServerUrl) {
  el.btnCopyServerUrl.addEventListener("click", async () => {
    const val = (el.dashServerUrlValue?.textContent || "").trim();
    if (!val || val === "Detecting...") return;
    try {
      await navigator.clipboard.writeText(val);
      showToast(`Copied: ${val}`);
    } catch {
      showToast(val);
    }
  });
}

el.filterPills.forEach((pill) => {
  pill.addEventListener("click", () => {
    el.filterPills.forEach((p) => p.classList.remove("active"));
    pill.classList.add("active");
    currentFilter = pill.dataset.filter || "all";
    renderUsersTable();
  });
});
el.inputSearchUsers.addEventListener("input", renderUsersTable);
el.btnExportCsv.addEventListener("click", exportUsersCsv);

// App Credentials
el.credentialForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  el.btnSaveCred.disabled = true;
  try {
    await apiRequest("/api/admin/credentials/save", {
      method: "POST",
      body: {
        id: el.inputCredId.value.trim(),
        userId: el.inputCredUserId.value.trim(),
        password: el.inputCredPassword.value.trim(),
        note: el.inputCredNote.value.trim(),
        enabled: true
      }
    });
    const wasEdit = Boolean(el.inputCredId.value.trim());
    resetCredentialForm();
    await refreshAdminState(true);
    showToast(wasEdit ? "Credential updated" : "Credential saved");
  } catch (err) {
    showToast(`Credential save failed: ${err.message}`);
  } finally {
    el.btnSaveCred.disabled = false;
  }
});

el.btnCancelCredEdit.addEventListener("click", resetCredentialForm);

// Security Shield
el.shieldBanForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  el.btnBanSubmit.disabled = true;
  try {
    const targetValue = el.inputBanTarget.value.trim().slice(0, 128);
    const reason = el.inputBanReason.value.trim().slice(0, 200);
    const targetType = ["uid", "device", "ip"].includes(el.inputBanTargetType.value)
      ? el.inputBanTargetType.value
      : "device";
    const durationDays = clampInt(el.inputBanDays.value, 0, 3650, 0);
    await apiRequest("/api/admin/shield/ban", {
      method: "POST",
      body: { targetValue, reason, targetType, durationDays }
    });
    el.inputBanTarget.value = "";
    el.inputBanReason.value = "";
    el.inputBanDays.value = "0";
    await refreshAdminState(true);
    showToast(`Banned ${targetValue}`);
  } catch (err) {
    showToast(`Ban failed: ${err.message}`);
  } finally {
    el.btnBanSubmit.disabled = false;
  }
});

el.btnUnblockAll.addEventListener("click", async () => {
  if (blockedEntries.length === 0) {
    showToast("No blocked entries to clear");
    return;
  }
  el.btnUnblockAll.disabled = true;
  try {
    await apiRequest("/api/admin/shield/unblock-all", { method: "POST", body: {} });
    await refreshAdminState(true);
    showToast("All Security Shield entries unblocked");
  } catch (err) {
    showToast(`Unblock failed: ${err.message}`);
  } finally {
    el.btnUnblockAll.disabled = false;
  }
});

// Channels & Playlists
el.feedForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    await persistSettings(
      {
        includeDefaultFeed: el.inputIncludeDefaultFeed.checked,
        channelFeedUrl: el.inputChannelFeedUrl.value
      },
      "Primary feed settings saved"
    );
  } catch (err) {
    showToast(`Save failed: ${err.message}`);
  }
});

el.inputIncludeDefaultFeed.addEventListener("change", async () => {
  try {
    await persistSettings(
      { includeDefaultFeed: el.inputIncludeDefaultFeed.checked },
      el.inputIncludeDefaultFeed.checked ? "Primary feed enabled" : "Primary feed disabled"
    );
  } catch (err) {
    showToast(`Save failed: ${err.message}`);
  }
});

el.addPlaylistForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  el.btnAddPlaylist.disabled = true;
  try {
    const name = el.inputPlaylistName.value.trim().slice(0, 80);
    const url = el.inputPlaylistUrl.value.trim().slice(0, 400);
    await apiRequest("/api/admin/playlists/add", {
      method: "POST",
      body: { name, url }
    });
    el.inputPlaylistName.value = "";
    el.inputPlaylistUrl.value = "";
    await refreshAdminState(true);
    showToast("Playlist added");
  } catch (err) {
    showToast(`Add playlist failed: ${err.message}`);
  } finally {
    el.btnAddPlaylist.disabled = false;
  }
});

el.btnReloadChannels.addEventListener("click", fetchLiveChannels);
el.inputSearchChannels.addEventListener("input", renderChannelsTable);

// Player Settings
el.playerForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    await persistSettings(
      {
        playerAutoRetry: el.inputPlayerAutoRetry.checked,
        playerDefaultQuality: el.inputPlayerQuality.value,
        playerUserAgent: el.inputPlayerUserAgent.value
      },
      "Player settings saved"
    );
  } catch (err) {
    showToast(`Save failed: ${err.message}`);
  }
});

// App Manage & Update Popup
el.inputTargetVersionCode.addEventListener("input", () => {
  const val = Number(el.inputTargetVersionCode.value);
  if (Number.isFinite(val) && val >= 1) {
    targetVersionCode = val;
    renderAll();
  }
});

el.appUpdateForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  el.btnSaveAppUpdate.disabled = true;
  try {
    const versionCode = clampInt(el.inputTargetVersionCode.value, 1, 1000000, 1);
    el.inputUpdateEnabled.checked = true;
    await persistSettings(
      {
        updateEnabled: true,
        updateForce: el.inputUpdateForce.checked,
        updateVersionCode: versionCode,
        updateVersionName: el.inputTargetVersionName.value,
        updateTitle: el.inputUpdateTitle.value,
        updateButtonText: el.inputUpdateButtonText.value,
        updateUrl: el.inputUpdateUrl.value,
        updateWhatsNew: el.inputUpdateWhatsNew.value,
        updateMessage: el.inputUpdateMessage.value
      },
      `Update popup v${el.inputTargetVersionName.value || versionCode} saved`
    );
  } catch (err) {
    showToast(`Update save failed: ${err.message}`);
  } finally {
    el.btnSaveAppUpdate.disabled = false;
  }
});

el.btnDisableAppUpdate.addEventListener("click", async () => {
  el.btnDisableAppUpdate.disabled = true;
  try {
    await persistSettings({ updateEnabled: false }, "Update popup turned off");
  } catch (err) {
    showToast(`Failed: ${err.message}`);
  } finally {
    el.btnDisableAppUpdate.disabled = false;
  }
});

// Notices
el.noticeForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    await persistSettings(
      {
        noticeEnabled: el.inputNoticeEnabled.checked,
        noticeText: el.inputNoticeText.value
      },
      "Notice updated"
    );
  } catch (err) {
    showToast(`Notice save failed: ${err.message}`);
  }
});

// Settings & Export
el.btnExportConfigJson.addEventListener("click", () => {
  const payload = JSON.stringify(
    {
      exportedAt: new Date().toISOString(),
      settings: currentSettings,
      credentials: allCredentials,
      playlists: allPlaylists
    },
    null,
    2
  );
  const blob = new Blob([payload], { type: "application/json;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = "minitv-config.json";
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
  showToast("Exported minitv-config.json");
});

el.settingsForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  el.btnSaveSettings.disabled = true;
  el.settingsStatusText.textContent = "Saving...";
  try {
    await persistSettings(
      {
        lockEnabled: el.inputLockEnabled.checked,
        planName: el.inputPlanName.value,
        planPriceInr: Number(el.inputPlanPrice.value || 100),
        planDurationDays: Number(el.inputPlanDays.value || 30),
        upiId: el.inputUpiId.value,
        upiMerchantName: el.inputMerchantName.value
      },
      "Settings saved"
    );
    el.settingsStatusText.textContent = "Saved just now";
  } catch (err) {
    el.settingsStatusText.textContent = "Save failed";
    showToast(`Save failed: ${err.message}`);
  } finally {
    el.btnSaveSettings.disabled = false;
  }
});

// Admin Auth (Firebase Google Sign-In)
async function isAuthorizedAdmin(user) {
  if (!user || !user.emailVerified) return false;
  const email = (user.email || "").toLowerCase();
  return ADMIN_EMAILS.includes(email);
}

el.btnGoogleSignIn.addEventListener("click", async () => {
  clearAuthError();
  el.btnGoogleSignIn.disabled = true;
  el.btnGoogleSignInLabel.textContent = "Signing in...";
  try {
    await signInWithPopup(auth, googleProvider);
  } catch (err) {
    if (err?.code === "auth/popup-blocked") {
      try {
        await signInWithRedirect(auth, googleProvider);
        return;
      } catch (redirectErr) {
        showAuthError(redirectErr.message || "Google Sign-In redirect failed.");
      }
    } else if (err?.code === "auth/unauthorized-domain") {
      showAuthError(
        `Domain "${window.location.hostname}" is not authorized in Firebase Authentication > Settings > Authorized domains. Run via http://localhost:8080 or add your domain.`
      );
    } else {
      showAuthError(err?.message || "Google Sign-In failed.");
    }
  } finally {
    el.btnGoogleSignIn.disabled = false;
    el.btnGoogleSignInLabel.textContent = "Sign in with Google";
  }
});

el.btnSignOut.addEventListener("click", async () => {
  stopPolling();
  currentAdminUser = null;
  await signOut(auth);
  showToast("Signed out");
});

getRedirectResult(auth).catch((err) => {
  if (err && err.message) {
    showAuthError(err.message);
  }
});

onAuthStateChanged(auth, async (user) => {
  if (!user) {
    stopPolling();
    currentAdminUser = null;
    allUsers = [];
    allCredentials = [];
    blockedEntries = [];
    allPlaylists = [];
    liveChannels = [];
    lastFeedSignature = "";
    el.authScreen.classList.remove("hidden");
    el.adminShell.classList.add("hidden");
    return;
  }

  const allowed = await isAuthorizedAdmin(user);
  if (!allowed) {
    const emailLabel = user.email || user.uid;
    stopPolling();
    currentAdminUser = null;
    await signOut(auth);
    showAuthError(
      `Account "${emailLabel}" is not an authorized Admin. Sign in with firebase7248@gmail.com or maheshambaliya72@gmail.com.`
    );
    return;
  }

  clearAuthError();
  currentAdminUser = user;
  el.adminEmailLabel.textContent = user.email || user.uid;
  el.authScreen.classList.add("hidden");
  el.adminShell.classList.remove("hidden");
  refreshServerUrlBanner();
  await refreshAdminState(false);
  startPolling();
});
