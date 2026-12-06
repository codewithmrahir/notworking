const http = require("node:http");
const fs = require("node:fs");
const path = require("node:path");
const crypto = require("node:crypto");
const os = require("node:os");

const PORT = Number(process.env.PORT || 8080);
const HOST = process.env.HOST || "0.0.0.0";
const WEB_DIR = __dirname;
const DATA_DIR = path.join(WEB_DIR, "data");
const DB_FILE = path.join(DATA_DIR, "db.json");

const FIREBASE_PROJECT_ID = "gen-lang-client-0964870841";
const ADMIN_EMAILS = new Set([
  "firebase7248@gmail.com",
  "maheshambaliya72@gmail.com"
]);
const GOOGLE_CERTS_URL =
  "https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com";

let cachedGoogleCerts = { certs: null, expiresAt: 0 };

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
  updateButtonText: "UPDATE NOW",
  updatedAt: Date.now()
};

function createDefaultDb() {
  const now = Date.now();
  return {
    hmacSecret: crypto.randomBytes(32).toString("hex"),
    settings: { ...DEFAULT_SETTINGS, updatedAt: now },
    credentials: [
      {
        id: "cred_default_mrahir",
        userId: "MRAHIR",
        password: "MRAHIR7250",
        note: "Default App Login Credential",
        enabled: true,
        createdAt: now,
        updatedAt: now
      }
    ],
    playlists: [],
    users: [],
    blockedDevices: []
  };
}

function ensureDataDir() {
  if (!fs.existsSync(DATA_DIR)) {
    fs.mkdirSync(DATA_DIR, { recursive: true });
  }
}

function loadDb() {
  ensureDataDir();
  if (!fs.existsSync(DB_FILE)) {
    const initial = createDefaultDb();
    saveDb(initial);
    return initial;
  }
  try {
    const raw = fs.readFileSync(DB_FILE, "utf8");
    const parsed = JSON.parse(raw);
    const defaults = createDefaultDb();
    const db = {
      hmacSecret:
        typeof parsed.hmacSecret === "string" && parsed.hmacSecret.length >= 32
          ? parsed.hmacSecret
          : defaults.hmacSecret,
      settings: { ...DEFAULT_SETTINGS, ...(parsed.settings || {}) },
      credentials: Array.isArray(parsed.credentials) && parsed.credentials.length > 0
        ? parsed.credentials
        : defaults.credentials,
      playlists: Array.isArray(parsed.playlists) ? parsed.playlists : [],
      users: Array.isArray(parsed.users) ? parsed.users : [],
      blockedDevices: Array.isArray(parsed.blockedDevices) ? parsed.blockedDevices : []
    };
    return db;
  } catch {
    const fallback = createDefaultDb();
    saveDb(fallback);
    return fallback;
  }
}

function saveDb(db) {
  ensureDataDir();
  const tmpFile = `${DB_FILE}.${process.pid}.${Date.now()}.tmp`;
  fs.writeFileSync(tmpFile, JSON.stringify(db, null, 2), "utf8");
  fs.renameSync(tmpFile, DB_FILE);
}

let db = loadDb();

function sendJson(res, status, data) {
  const body = JSON.stringify(data);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization",
    "Cache-Control": "no-store"
  });
  res.end(body);
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    let raw = "";
    let size = 0;
    req.on("data", (chunk) => {
      size += chunk.length;
      if (size > 256 * 1024) {
        reject(new Error("Request body too large"));
        req.destroy();
        return;
      }
      raw += chunk;
    });
    req.on("end", () => {
      if (!raw.trim()) return resolve({});
      try {
        resolve(JSON.parse(raw));
      } catch {
        reject(new Error("Invalid JSON body"));
      }
    });
    req.on("error", reject);
  });
}

function clampInt(val, min, max, fallback) {
  const num = Math.round(Number(val));
  if (!Number.isFinite(num)) return fallback;
  return Math.max(min, Math.min(max, num));
}

function sanitizeId(raw) {
  return String(raw || "").trim().replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 128);
}

function normalizeIp(raw) {
  let ip = String(raw || "").trim();
  if (ip.includes(",")) ip = ip.split(",")[0].trim();
  if (ip.startsWith("::ffff:")) ip = ip.slice(7);
  if (ip === "::1") ip = "127.0.0.1";
  return ip.slice(0, 64);
}

function isPrivateOrLocalIp(ip) {
  if (!ip) return true;
  if (ip === "127.0.0.1" || ip === "::1" || ip === "0.0.0.0") return true;
  if (ip.startsWith("10.") || ip.startsWith("192.168.") || ip.startsWith("169.254.")) return true;
  const m = ip.match(/^172\.(\d+)\./);
  if (m) {
    const second = Number(m[1]);
    if (second >= 16 && second <= 31) return true;
  }
  return false;
}

function resolveClientIp(req, bodyIp) {
  const forwarded = normalizeIp(req.headers["x-forwarded-for"] || req.headers["x-real-ip"] || "");
  const socketIp = normalizeIp(req.socket?.remoteAddress || "");
  const clientReportedIp = normalizeIp(bodyIp || "");

  if (forwarded && !isPrivateOrLocalIp(forwarded)) return forwarded;
  if (clientReportedIp && !isPrivateOrLocalIp(clientReportedIp)) return clientReportedIp;
  if (socketIp && !isPrivateOrLocalIp(socketIp)) return socketIp;
  return clientReportedIp || forwarded || socketIp || "";
}

function sanitizeSettingsPayload(raw, base = DEFAULT_SETTINGS) {
  return {
    planName: String(raw.planName ?? base.planName).trim().slice(0, 64) || "1 Month Premium",
    planPriceInr: clampInt(raw.planPriceInr ?? base.planPriceInr, 0, 100000, 100),
    planDurationDays: clampInt(raw.planDurationDays ?? base.planDurationDays, 1, 3650, 30),
    upiId: String(raw.upiId ?? base.upiId).trim().slice(0, 100),
    upiMerchantName:
      String(raw.upiMerchantName ?? base.upiMerchantName).trim().slice(0, 80) || "MiniTV Premium",
    lockEnabled: raw.lockEnabled !== undefined ? Boolean(raw.lockEnabled) : Boolean(base.lockEnabled),
    noticeEnabled:
      raw.noticeEnabled !== undefined ? Boolean(raw.noticeEnabled) : Boolean(base.noticeEnabled),
    noticeText: String(raw.noticeText ?? base.noticeText).trim().slice(0, 500),
    channelFeedUrl: String(raw.channelFeedUrl ?? base.channelFeedUrl).trim().slice(0, 400),
    includeDefaultFeed:
      raw.includeDefaultFeed !== undefined
        ? Boolean(raw.includeDefaultFeed)
        : Boolean(base.includeDefaultFeed),
    playerAutoRetry:
      raw.playerAutoRetry !== undefined ? Boolean(raw.playerAutoRetry) : Boolean(base.playerAutoRetry),
    playerDefaultQuality:
      String(raw.playerDefaultQuality ?? base.playerDefaultQuality).trim().slice(0, 24) || "Auto",
    playerUserAgent: String(raw.playerUserAgent ?? base.playerUserAgent).trim().slice(0, 250),
    updateEnabled:
      raw.updateEnabled !== undefined ? Boolean(raw.updateEnabled) : Boolean(base.updateEnabled),
    updateVersionCode: clampInt(raw.updateVersionCode ?? base.updateVersionCode, 1, 1000000, 1),
    updateVersionName:
      String(raw.updateVersionName ?? base.updateVersionName).trim().slice(0, 32) || "1.0",
    updateForce: raw.updateForce !== undefined ? Boolean(raw.updateForce) : Boolean(base.updateForce),
    updateTitle: String(raw.updateTitle ?? base.updateTitle).trim().slice(0, 80),
    updateWhatsNew: String(raw.updateWhatsNew ?? base.updateWhatsNew).trim().slice(0, 500),
    updateMessage: String(raw.updateMessage ?? base.updateMessage).trim().slice(0, 500),
    updateUrl: String(raw.updateUrl ?? base.updateUrl).trim().slice(0, 400),
    updateButtonText:
      String(raw.updateButtonText ?? base.updateButtonText).trim().slice(0, 40) || "UPDATE NOW",
    updatedAt: Date.now()
  };
}

function base64UrlDecode(str) {
  const padded = str.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((str.length + 3) % 4);
  return Buffer.from(padded, "base64");
}

function base64UrlEncode(buf) {
  return Buffer.from(buf)
    .toString("base64")
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");
}

function signAppToken(payload) {
  const header = base64UrlEncode(JSON.stringify({ alg: "HS256", typ: "MTV" }));
  const body = base64UrlEncode(JSON.stringify(payload));
  const sig = crypto
    .createHmac("sha256", db.hmacSecret)
    .update(`${header}.${body}`)
    .digest();
  return `${header}.${body}.${base64UrlEncode(sig)}`;
}

function verifyAppToken(token) {
  if (!token || typeof token !== "string") return null;
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [header, body, sig] = parts;
  const expected = base64UrlEncode(
    crypto.createHmac("sha256", db.hmacSecret).update(`${header}.${body}`).digest()
  );
  const a = Buffer.from(sig);
  const b = Buffer.from(expected);
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) return null;
  try {
    return JSON.parse(base64UrlDecode(body).toString("utf8"));
  } catch {
    return null;
  }
}

async function fetchGooglePublicCerts() {
  const now = Date.now();
  if (cachedGoogleCerts.certs && now < cachedGoogleCerts.expiresAt) {
    return cachedGoogleCerts.certs;
  }
  const resp = await fetch(GOOGLE_CERTS_URL);
  if (!resp.ok) {
    throw new Error(`Failed to fetch Google verification keys (HTTP ${resp.status})`);
  }
  const certs = await resp.json();
  const cc = resp.headers.get("cache-control") || "";
  const maxAgeMatch = cc.match(/max-age=(\d+)/i);
  const ttlMs = maxAgeMatch ? Number(maxAgeMatch[1]) * 1000 : 300_000;
  cachedGoogleCerts = {
    certs,
    expiresAt: now + Math.max(60_000, ttlMs)
  };
  return certs;
}

async function verifyAdminRequest(req) {
  const authHeader = String(req.headers.authorization || "");
  if (!authHeader.startsWith("Bearer ")) {
    throw Object.assign(new Error("Missing Admin Google Authorization token"), { status: 401 });
  }
  const token = authHeader.slice(7).trim();
  const parts = token.split(".");
  if (parts.length !== 3) {
    throw Object.assign(new Error("Malformed Firebase ID token"), { status: 401 });
  }

  let header;
  let claims;
  try {
    header = JSON.parse(base64UrlDecode(parts[0]).toString("utf8"));
    claims = JSON.parse(base64UrlDecode(parts[1]).toString("utf8"));
  } catch {
    throw Object.assign(new Error("Invalid Firebase token encoding"), { status: 401 });
  }

  if (header.alg !== "RS256" || !header.kid) {
    throw Object.assign(new Error("Unsupported token algorithm"), { status: 401 });
  }

  const certs = await fetchGooglePublicCerts();
  const certPem = certs[header.kid];
  if (!certPem) {
    cachedGoogleCerts.expiresAt = 0;
    const freshCerts = await fetchGooglePublicCerts();
    if (!freshCerts[header.kid]) {
      throw Object.assign(new Error("Token signing key not found"), { status: 401 });
    }
    return verifyClaimsWithCert(parts, claims, freshCerts[header.kid]);
  }
  return verifyClaimsWithCert(parts, claims, certPem);
}

function verifyClaimsWithCert(parts, claims, certPem) {
  const verifier = crypto.createVerify("RSA-SHA256");
  verifier.update(`${parts[0]}.${parts[1]}`);
  const sigBuf = base64UrlDecode(parts[2]);
  if (!verifier.verify(certPem, sigBuf)) {
    throw Object.assign(new Error("Invalid Firebase token signature"), { status: 401 });
  }

  const nowSec = Math.floor(Date.now() / 1000);
  if (claims.aud !== FIREBASE_PROJECT_ID) {
    throw Object.assign(new Error("Token audience mismatch"), { status: 403 });
  }
  if (claims.iss !== `https://securetoken.google.com/${FIREBASE_PROJECT_ID}`) {
    throw Object.assign(new Error("Token issuer mismatch"), { status: 403 });
  }
  if (!claims.sub || typeof claims.sub !== "string") {
    throw Object.assign(new Error("Token subject missing"), { status: 403 });
  }
  if (typeof claims.exp !== "number" || claims.exp <= nowSec) {
    throw Object.assign(new Error("Admin session expired. Please refresh or sign in again."), { status: 401 });
  }

  const email = String(claims.email || "").toLowerCase();
  if (!claims.email_verified || !ADMIN_EMAILS.has(email)) {
    throw Object.assign(new Error(`Account "${email || "unknown"}" is not an authorized Admin.`), {
      status: 403
    });
  }
  return claims;
}

function findActiveBlock({ userKey, customUserId, deviceId, ipAddress }) {
  const now = Date.now();
  const candidates = new Set(
    [userKey, customUserId, deviceId, ipAddress, sanitizeId(userKey), sanitizeId(deviceId), sanitizeId(ipAddress)]
      .filter(Boolean)
      .map((v) => String(v).toLowerCase())
  );

  for (const entry of db.blockedDevices) {
    if (entry.durationDays > 0 && entry.expiresAt && entry.expiresAt <= now) {
      continue;
    }
    const val = String(entry.targetValue || "").trim().toLowerCase();
    const idVal = String(entry.id || "").trim().toLowerCase();
    if (candidates.has(val) || candidates.has(idVal)) {
      return entry;
    }
  }
  return null;
}

function parseFeedTextForPreview(raw) {
  const trimmed = (raw || "").trim();
  const parsed = [];
  if (!trimmed) return parsed;

  if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
    const json = JSON.parse(trimmed);
    const items = Array.isArray(json)
      ? json
      : Array.isArray(json.channels)
      ? json.channels
      : Array.isArray(json.Channel)
      ? json.Channel
      : Array.isArray(json.data)
      ? json.data
      : Object.values(json);

    for (const item of items) {
      if (item && typeof item === "object" && (item.name || item.title)) {
        const servers = Array.isArray(item.servers)
          ? item.servers.length
          : Array.isArray(item.serverList)
          ? item.serverList.length
          : item.url || item.streamUrl
          ? 1
          : 0;
        parsed.push({
          name: String(item.name || item.title),
          category: String(item.category || item.group || "All"),
          serverCount: servers,
          drm: String(item.drmScheme || item.drm_scheme || (item.drm ? "DRM" : "None"))
        });
      }
    }
    return parsed;
  }

  const lines = trimmed.split(/\r?\n/);
  let currentName = "";
  let currentCat = "All";
  let currentDrm = "None";
  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line) continue;
    if (line.startsWith("#EXTINF")) {
      const grpMatch = line.match(/group-title="([^"]*)"/i);
      const tvgNameMatch = line.match(/tvg-name="([^"]*)"/i);
      currentCat = grpMatch && grpMatch[1] ? grpMatch[1] : "All";
      const commaIdx = line.lastIndexOf(",");
      const suffixName = commaIdx >= 0 ? line.slice(commaIdx + 1).trim() : "";
      currentName = suffixName || (tvgNameMatch && tvgNameMatch[1] ? tvgNameMatch[1].trim() : "Channel");
      currentDrm = "None";
    } else if (line.toLowerCase().startsWith("#kodiprop:inputstream.adaptive.license_type=")) {
      const val = (line.split("=")[1] || "").trim().toLowerCase();
      if (val.includes("clearkey")) currentDrm = "ClearKey";
      else if (val.includes("widevine")) currentDrm = "Widevine";
      else if (val.includes("playready")) currentDrm = "PlayReady";
      else if (val) currentDrm = val;
    } else if (!line.startsWith("#")) {
      parsed.push({
        name: currentName || "Channel",
        category: currentCat || "All",
        serverCount: 1,
        drm: currentDrm || "None"
      });
      currentName = "";
      currentCat = "All";
      currentDrm = "None";
    }
  }
  return parsed;
}

function serveStaticFile(res, urlPath) {
  let cleanPath = urlPath.split("?")[0];
  if (cleanPath === "/") cleanPath = "/index.html";
  const safePath = path.normalize(cleanPath).replace(/^(\.\.[/\\])+/, "");
  const fullPath = path.join(WEB_DIR, safePath);
  if (!fullPath.startsWith(WEB_DIR) || safePath.includes("server.js") || safePath.startsWith("data")) {
    res.writeHead(404);
    res.end("Not found");
    return;
  }
  fs.readFile(fullPath, (err, content) => {
    if (err) {
      res.writeHead(404);
      res.end("Not found");
      return;
    }
    const ext = path.extname(fullPath).toLowerCase();
    const mime =
      ext === ".html"
        ? "text/html; charset=utf-8"
        : ext === ".css"
        ? "text/css; charset=utf-8"
        : ext === ".js"
        ? "application/javascript; charset=utf-8"
        : ext === ".json"
        ? "application/json; charset=utf-8"
        : "application/octet-stream";
    res.writeHead(200, { "Content-Type": mime, "Cache-Control": "no-store" });
    res.end(content);
  });
}

function getLanUrls() {
  const urls = [];
  const ifaces = os.networkInterfaces();
  for (const list of Object.values(ifaces)) {
    if (!Array.isArray(list)) continue;
    for (const info of list) {
      if (info && info.family === "IPv4" && !info.internal && info.address) {
        urls.push(`http://${info.address}:${PORT}`);
      }
    }
  }
  return urls;
}

const server = http.createServer(async (req, res) => {
  if (req.method === "OPTIONS") {
    res.writeHead(204, {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type, Authorization"
    });
    res.end();
    return;
  }

  const parsedUrl = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);
  const pathname = parsedUrl.pathname;

  try {
    if (pathname === "/api/health" && req.method === "GET") {
      return sendJson(res, 200, { ok: true, service: "minitv-web-admin" });
    }
    if (pathname === "/api/server-info" && req.method === "GET") {
      return sendJson(res, 200, { ok: true, port: PORT, lanUrls: getLanUrls() });
    }

    // ==================== ANDROID APP ROUTES ====================
    if (pathname === "/api/app/login" && req.method === "POST") {
      const body = await readJsonBody(req);
      const name = String(body.name || "").trim().slice(0, 80);
      const userIdInput = String(body.userId || "").trim().slice(0, 64);
      const passwordInput = String(body.password || "").slice(0, 64);
      const deviceId = sanitizeId(body.deviceId || "") || `dev_${Date.now()}`;
      const deviceModel = String(body.deviceModel || "Android Device").trim().slice(0, 100);
      const androidVersion = String(body.androidVersion || "Unknown").trim().slice(0, 32);
      const appVersionCode = clampInt(body.appVersionCode, 1, 1000000, 1);
      const appVersionName = String(body.appVersionName || "1.0").trim().slice(0, 32);
      const ipAddress = resolveClientIp(req, body.ipAddress);

      if (name.length < 2) {
        return sendJson(res, 400, { error: "Please enter your name (at least 2 characters)." });
      }
      if (!userIdInput || !passwordInput) {
        return sendJson(res, 400, { error: "User ID and Password are required." });
      }

      const matchedCred = db.credentials.find(
        (c) =>
          c.enabled &&
          String(c.userId || "").trim().toLowerCase() === userIdInput.toLowerCase() &&
          String(c.password || "") === passwordInput
      );

      if (!matchedCred) {
        return sendJson(res, 401, { error: "Invalid User ID or Password." });
      }

      const canonicalUserId = String(matchedCred.userId).trim();
      const userKey = sanitizeId(`${canonicalUserId.toUpperCase()}__${deviceId}`);

      const blockEntry = findActiveBlock({
        userKey,
        customUserId: canonicalUserId,
        deviceId,
        ipAddress
      });
      if (blockEntry) {
        return sendJson(res, 403, {
          error: `Access suspended by Security Shield: ${blockEntry.reason || "Blocked by Admin"}`,
          blocked: blockEntry
        });
      }

      const now = Date.now();
      let user = db.users.find((u) => u.userId === userKey);
      if (!user) {
        user = {
          userId: userKey,
          customUserId: canonicalUserId,
          credentialId: matchedCred.id,
          displayName: name,
          deviceId,
          ipAddress,
          deviceModel,
          androidVersion,
          appVersionCode,
          appVersionName,
          planStatus: "free",
          planName: db.settings.planName,
          planPriceInr: db.settings.planPriceInr,
          utrReference: "",
          planStartedAt: null,
          planExpiresAt: null,
          lastActiveAt: now,
          createdAt: now,
          updatedAt: now
        };
        db.users.push(user);
      } else {
        user.customUserId = canonicalUserId;
        user.credentialId = matchedCred.id;
        user.displayName = name;
        user.deviceId = deviceId;
        if (ipAddress) user.ipAddress = ipAddress;
        user.deviceModel = deviceModel;
        user.androidVersion = androidVersion;
        user.appVersionCode = appVersionCode;
        user.appVersionName = appVersionName;
        user.lastActiveAt = now;
        user.updatedAt = now;
      }

      saveDb(db);

      const sessionToken = signAppToken({
        userKey,
        customUserId: canonicalUserId,
        deviceId,
        iat: now
      });

      return sendJson(res, 200, {
        ok: true,
        sessionToken,
        user,
        settings: db.settings,
        playlists: db.playlists.filter((p) => p.enabled),
        blocked: null
      });
    }

    if (pathname === "/api/app/sync" && req.method === "POST") {
      const authHeader = String(req.headers.authorization || "");
      const token = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
      const claims = verifyAppToken(token);
      if (!claims || !claims.userKey) {
        return sendJson(res, 401, { error: "Session expired. Please sign in again." });
      }

      const body = await readJsonBody(req);
      const user = db.users.find((u) => u.userId === claims.userKey);
      if (!user) {
        return sendJson(res, 401, { error: "Account removed by Admin. Please sign in again." });
      }

      const cred = db.credentials.find((c) => c.id === user.credentialId);
      if (cred && !cred.enabled) {
        return sendJson(res, 403, { error: "This User ID has been disabled by Admin." });
      }

      const ipAddress = resolveClientIp(req, body.ipAddress || user.ipAddress);
      if (body.deviceModel) user.deviceModel = String(body.deviceModel).trim().slice(0, 100);
      if (body.androidVersion) user.androidVersion = String(body.androidVersion).trim().slice(0, 32);
      if (body.appVersionCode) user.appVersionCode = clampInt(body.appVersionCode, 1, 1000000, user.appVersionCode);
      if (body.appVersionName) user.appVersionName = String(body.appVersionName).trim().slice(0, 32);
      if (ipAddress) user.ipAddress = ipAddress;
      user.lastActiveAt = Date.now();

      if (user.planStatus === "active" && user.planExpiresAt && user.planExpiresAt <= Date.now()) {
        user.planStatus = "expired";
        user.updatedAt = Date.now();
      }
      saveDb(db);

      const blockEntry = findActiveBlock({
        userKey: user.userId,
        customUserId: user.customUserId,
        deviceId: user.deviceId,
        ipAddress: user.ipAddress
      });

      return sendJson(res, 200, {
        ok: true,
        user,
        settings: db.settings,
        playlists: db.playlists.filter((p) => p.enabled),
        blocked: blockEntry
      });
    }

    if (pathname === "/api/app/utr" && req.method === "POST") {
      const authHeader = String(req.headers.authorization || "");
      const token = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
      const claims = verifyAppToken(token);
      if (!claims || !claims.userKey) {
        return sendJson(res, 401, { error: "Please sign in first." });
      }
      const user = db.users.find((u) => u.userId === claims.userKey);
      if (!user) {
        return sendJson(res, 401, { error: "Account not found." });
      }
      const body = await readJsonBody(req);
      const cleanUtr = String(body.utrReference || "").trim().slice(0, 64);
      if (cleanUtr.length < 6) {
        return sendJson(res, 400, { error: "Please enter a valid 6+ character UTR / Ref ID." });
      }
      user.planStatus = "pending";
      user.planName = String(body.planName || db.settings.planName || "1 Month Premium").slice(0, 64);
      user.planPriceInr = clampInt(body.planPriceInr ?? db.settings.planPriceInr, 0, 100000, 100);
      user.utrReference = cleanUtr;
      user.lastActiveAt = Date.now();
      user.updatedAt = Date.now();
      saveDb(db);
      return sendJson(res, 200, { ok: true, user });
    }

    // ==================== WEB ADMIN ROUTES (Google Auth Verified) ====================
    if (pathname.startsWith("/api/admin/")) {
      await verifyAdminRequest(req);

      if (pathname === "/api/admin/state" && req.method === "GET") {
        const usersSorted = [...db.users].sort((a, b) => {
          if (a.planStatus === "pending" && b.planStatus !== "pending") return -1;
          if (b.planStatus === "pending" && a.planStatus !== "pending") return 1;
          return (b.lastActiveAt || b.updatedAt || 0) - (a.lastActiveAt || a.updatedAt || 0);
        });
        const playlistsSorted = [...db.playlists].sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0));
        const blockedSorted = [...db.blockedDevices].sort((a, b) => (b.bannedAt || 0) - (a.bannedAt || 0));
        return sendJson(res, 200, {
          ok: true,
          settings: db.settings,
          credentials: db.credentials,
          playlists: playlistsSorted,
          users: usersSorted,
          blockedDevices: blockedSorted
        });
      }

      if (pathname === "/api/admin/settings" && req.method === "POST") {
        const body = await readJsonBody(req);
        db.settings = sanitizeSettingsPayload(body, db.settings);
        saveDb(db);
        return sendJson(res, 200, { ok: true, settings: db.settings });
      }

      if (pathname === "/api/admin/credentials/save" && req.method === "POST") {
        const body = await readJsonBody(req);
        const credId = String(body.id || "").trim();
        const userId = String(body.userId || "").trim().slice(0, 64);
        const password = String(body.password || "").trim().slice(0, 64);
        const note = String(body.note || "").trim().slice(0, 120);
        const enabled = body.enabled !== undefined ? Boolean(body.enabled) : true;

        if (userId.length < 2 || password.length < 3) {
          return sendJson(res, 400, {
            error: "User ID (min 2 chars) and Password (min 3 chars) are required."
          });
        }

        const duplicate = db.credentials.find(
          (c) => c.userId.toLowerCase() === userId.toLowerCase() && c.id !== credId
        );
        if (duplicate) {
          return sendJson(res, 409, { error: `User ID "${userId}" already exists.` });
        }

        const now = Date.now();
        if (credId) {
          const existing = db.credentials.find((c) => c.id === credId);
          if (!existing) {
            return sendJson(res, 404, { error: "Credential not found." });
          }
          existing.userId = userId;
          existing.password = password;
          existing.note = note;
          existing.enabled = enabled;
          existing.updatedAt = now;
        } else {
          db.credentials.unshift({
            id: `cred_${now}_${crypto.randomBytes(3).toString("hex")}`,
            userId,
            password,
            note,
            enabled,
            createdAt: now,
            updatedAt: now
          });
        }
        saveDb(db);
        return sendJson(res, 200, { ok: true, credentials: db.credentials });
      }

      if (pathname === "/api/admin/credentials/toggle" && req.method === "POST") {
        const body = await readJsonBody(req);
        const cred = db.credentials.find((c) => c.id === body.id);
        if (!cred) return sendJson(res, 404, { error: "Credential not found." });
        cred.enabled = !cred.enabled;
        cred.updatedAt = Date.now();
        saveDb(db);
        return sendJson(res, 200, { ok: true, credentials: db.credentials });
      }

      if (pathname === "/api/admin/credentials/delete" && req.method === "POST") {
        const body = await readJsonBody(req);
        if (db.credentials.length <= 1) {
          return sendJson(res, 400, { error: "Keep at least one active Sign-In credential." });
        }
        db.credentials = db.credentials.filter((c) => c.id !== body.id);
        saveDb(db);
        return sendJson(res, 200, { ok: true, credentials: db.credentials });
      }

      if (pathname === "/api/admin/playlists/add" && req.method === "POST") {
        const body = await readJsonBody(req);
        const name = String(body.name || "").trim().slice(0, 80);
        const url = String(body.url || "").trim().slice(0, 400);
        if (!name || !/^https?:\/\//i.test(url)) {
          return sendJson(res, 400, { error: "Enter a valid playlist name and http(s) URL." });
        }
        const now = Date.now();
        db.playlists.unshift({
          id: `pl_${now}_${crypto.randomBytes(3).toString("hex")}`,
          name,
          url,
          enabled: true,
          createdAt: now,
          updatedAt: now
        });
        saveDb(db);
        return sendJson(res, 200, { ok: true, playlists: db.playlists });
      }

      if (pathname === "/api/admin/playlists/toggle" && req.method === "POST") {
        const body = await readJsonBody(req);
        const pl = db.playlists.find((p) => p.id === body.id);
        if (!pl) return sendJson(res, 404, { error: "Playlist not found." });
        pl.enabled = !pl.enabled;
        pl.updatedAt = Date.now();
        saveDb(db);
        return sendJson(res, 200, { ok: true, playlists: db.playlists });
      }

      if (pathname === "/api/admin/playlists/delete" && req.method === "POST") {
        const body = await readJsonBody(req);
        db.playlists = db.playlists.filter((p) => p.id !== body.id);
        saveDb(db);
        return sendJson(res, 200, { ok: true, playlists: db.playlists });
      }

      if (pathname === "/api/admin/users/activate" && req.method === "POST") {
        const body = await readJsonBody(req);
        const user = db.users.find((u) => u.userId === body.userId);
        if (!user) return sendJson(res, 404, { error: "User not found." });
        const days = clampInt(body.durationDays ?? db.settings.planDurationDays, 1, 3650, 30);
        const now = Date.now();
        user.planStatus = "active";
        user.planName = String(db.settings.planName || "1 Month Premium").slice(0, 64);
        user.planPriceInr = clampInt(db.settings.planPriceInr, 0, 100000, 100);
        user.planStartedAt = now;
        user.planExpiresAt = now + days * 86_400_000;
        user.updatedAt = now;
        saveDb(db);
        return sendJson(res, 200, { ok: true, user });
      }

      if (pathname === "/api/admin/users/lock" && req.method === "POST") {
        const body = await readJsonBody(req);
        const user = db.users.find((u) => u.userId === body.userId);
        if (!user) return sendJson(res, 404, { error: "User not found." });
        const now = Date.now();
        user.planStatus = "expired";
        user.planExpiresAt = now - 1000;
        user.updatedAt = now;
        saveDb(db);
        return sendJson(res, 200, { ok: true, user });
      }

      if (pathname === "/api/admin/users/delete" && req.method === "POST") {
        const body = await readJsonBody(req);
        db.users = db.users.filter((u) => u.userId !== body.userId);
        saveDb(db);
        return sendJson(res, 200, { ok: true });
      }

      if (pathname === "/api/admin/shield/ban" && req.method === "POST") {
        const body = await readJsonBody(req);
        const targetValue = String(body.targetValue || "").trim().slice(0, 128);
        const banId = sanitizeId(targetValue);
        const reason = String(body.reason || "").trim().slice(0, 200);
        const targetType = ["uid", "device", "ip"].includes(body.targetType)
          ? body.targetType
          : "device";
        const durationDays = clampInt(body.durationDays, 0, 3650, 0);
        if (!banId || !reason) {
          return sendJson(res, 400, { error: "Target and reason are required." });
        }
        const now = Date.now();
        const expiresAt = durationDays > 0 ? now + durationDays * 86_400_000 : null;
        const existing = db.blockedDevices.find((b) => b.id === banId);
        if (existing) {
          existing.targetValue = targetValue;
          existing.targetType = targetType;
          existing.reason = reason;
          existing.durationDays = durationDays;
          existing.expiresAt = expiresAt;
          existing.updatedAt = now;
        } else {
          db.blockedDevices.unshift({
            id: banId,
            targetValue,
            targetType,
            reason,
            durationDays,
            bannedAt: now,
            expiresAt,
            updatedAt: now
          });
        }
        saveDb(db);
        return sendJson(res, 200, { ok: true, blockedDevices: db.blockedDevices });
      }

      if (pathname === "/api/admin/shield/unblock" && req.method === "POST") {
        const body = await readJsonBody(req);
        db.blockedDevices = db.blockedDevices.filter((b) => b.id !== body.id);
        saveDb(db);
        return sendJson(res, 200, { ok: true, blockedDevices: db.blockedDevices });
      }

      if (pathname === "/api/admin/shield/unblock-all" && req.method === "POST") {
        db.blockedDevices = [];
        saveDb(db);
        return sendJson(res, 200, { ok: true, blockedDevices: [] });
      }

      if (pathname === "/api/admin/channels-preview" && req.method === "POST") {
        const body = await readJsonBody(req);
        const urls = Array.isArray(body.urls)
          ? body.urls.filter((u) => typeof u === "string" && /^https?:\/\//i.test(u.trim())).slice(0, 20)
          : [];
        const errors = [];
        const lists = await Promise.all(
          urls.map(async (u) => {
            try {
              const controller = new AbortController();
              const timer = setTimeout(() => controller.abort(), 10000);
              const r = await fetch(u.trim(), { signal: controller.signal });
              clearTimeout(timer);
              if (!r.ok) {
                errors.push(`${new URL(u).hostname} (HTTP ${r.status})`);
                return [];
              }
              return parseFeedTextForPreview(await r.text());
            } catch (e) {
              errors.push(`${u}: ${e.message}`);
              return [];
            }
          })
        );
        const merged = [];
        const seen = new Set();
        for (const list of lists) {
          for (const ch of list) {
            const key = `${ch.name.toLowerCase()}|${ch.category.toLowerCase()}`;
            if (!seen.has(key)) {
              seen.add(key);
              merged.push(ch);
            }
          }
        }
        return sendJson(res, 200, { channels: merged, errors });
      }

      return sendJson(res, 404, { error: "Unknown admin endpoint" });
    }

    serveStaticFile(res, pathname);
  } catch (err) {
    const status = Number(err.status || 500);
    sendJson(res, status, { error: err.message || "Internal server error" });
  }
});

server.listen(PORT, HOST, () => {
  console.log(`MiniTV Web Admin Panel & API running at http://localhost:${PORT}`);
  const lans = getLanUrls();
  if (lans.length > 0) {
    console.log(`On your physical phone (same Wi-Fi), enter: ${lans.join(" or ")}`);
  }
});
