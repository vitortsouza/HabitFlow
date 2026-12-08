// HabitFlow sync API - Cloudflare Worker (single file, no npm deps)
// Bindings: DB (D1), FILES (R2). Secret: JWT_SECRET.

const KINDS = new Set(["habits","check_ins","reminders","bad_habits","relapses","urges","icons"]);
const MAX_UPLOAD = 8 * 1024 * 1024;
const JWT_TTL = 30 * 24 * 60 * 60; // 30 days

// ---------- helpers ----------
function json(data, status = 200, extra = {}) {
  return new Response(JSON.stringify(data), { status, headers: { "Content-Type": "application/json", ...extra } });
}
function err(msg, status = 400) { return json({ error: msg }, status); }

async function readBody(request) {
  const ct = request.headers.get("content-type") || "";
  if (ct.includes("application/json")) return await request.json();
  return await request.text();
}

// ---------- crypto ----------
function b64url(buf) {
  const bytes = buf instanceof ArrayBuffer ? new Uint8Array(buf) : buf;
  let s = "";
  for (let i = 0; i < bytes.length; i++) s += String.fromCharCode(bytes[i]);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}
function b64urlDecode(str) {
  str = str.replace(/-/g, "+").replace(/_/g, "/");
  while (str.length % 4) str += "=";
  const bin = atob(str);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes;
}

async function hmacSign(secret, data) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(data));
  return b64url(sig);
}
async function hmacVerify(secret, data, sig) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["verify"]);
  try { return await crypto.subtle.verify("HMAC", key, b64urlDecode(sig), new TextEncoder().encode(data)); }
  catch { return false; }
}

async function makeJWT(secret, payload) {
  const header = { alg: "HS256", typ: "JWT" };
  const now = Math.floor(Date.now() / 1000);
  const body = { ...payload, iat: now, exp: now + JWT_TTL };
  const h = b64url(new TextEncoder().encode(JSON.stringify(header)));
  const p = b64url(new TextEncoder().encode(JSON.stringify(body)));
  const sig = await hmacSign(secret, h + "." + p);
  return h + "." + p + "." + sig;
}
async function verifyJWT(secret, token) {
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const ok = await hmacVerify(secret, parts[0] + "." + parts[1], parts[2]);
  if (!ok) return null;
  try {
    const payload = JSON.parse(new TextDecoder().decode(b64urlDecode(parts[1])));
    if (payload.exp && payload.exp < Math.floor(Date.now() / 1000)) return null;
    return payload;
  } catch { return null; }
}

async function pbkdf2Hash(password, saltBytes) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits({ name: "PBKDF2", salt: saltBytes, iterations: 100000, hash: "SHA-256" }, key, 256);
  return b64url(bits);
}
function randomBytes(n) {
  const b = new Uint8Array(n);
  crypto.getRandomValues(b);
  return b;
}

// ---------- rate limit (per isolate, best-effort) ----------
const rateBuckets = new Map();
function rateLimit(ip) {
  const now = Date.now();
  const window = 15 * 60 * 1000;
  const max = 10;
  let b = rateBuckets.get(ip);
  if (!b || now - b.start > window) { b = { start: now, count: 0 }; rateBuckets.set(ip, b); }
  b.count++;
  return b.count > max;
}

// ---------- schema ----------
let schemaReady = false;
async function ensureSchema(db) {
  if (schemaReady) return;
  await db.batch([
    db.prepare(`CREATE TABLE IF NOT EXISTS users (id INTEGER PRIMARY KEY AUTOINCREMENT, email TEXT UNIQUE NOT NULL, password_hash TEXT NOT NULL, salt TEXT NOT NULL, created_at INTEGER NOT NULL)`),
    db.prepare(`CREATE TABLE IF NOT EXISTS items (user_id INTEGER NOT NULL, kind TEXT NOT NULL, item_id INTEGER NOT NULL, data TEXT NOT NULL, updated_at INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (user_id, kind, item_id))`),
  ]);
  schemaReady = true;
}

// ---------- auth middleware ----------
async function authUser(request, env) {
  const h = request.headers.get("Authorization") || "";
  const m = h.match(/^Bearer\s+(.+)$/i);
  if (!m) return null;
  const payload = await verifyJWT(env.JWT_SECRET, m[1]);
  if (!payload || !payload.uid) return null;
  return payload.uid;
}

// ---------- zip writer (minimal, STORE) ----------
function crc32(data) {
  let crc = 0xffffffff;
  for (let i = 0; i < data.length; i++) {
    crc ^= data[i];
    for (let k = 0; k < 8; k++) crc = (crc >>> 1) ^ (0xEDB88320 & -(crc & 1));
  }
  return (crc ^ 0xffffffff) >>> 0;
}
function createZip(files) {
  // files: [{name, data: Uint8Array}]
  const enc = new TextEncoder();
  const localParts = [];
  const central = [];
  let offset = 0;
  for (const f of files) {
    const nameBytes = enc.encode(f.name);
    const data = f.data instanceof Uint8Array ? f.data : new Uint8Array(f.data);
    const crc = crc32(data);
    // local header
    const lh = new Uint8Array(30 + nameBytes.length);
    const dv = new DataView(lh.buffer);
    dv.setUint32(0, 0x04034b50, true);
    dv.setUint16(4, 20, true);
    dv.setUint16(6, 0, true);
    dv.setUint16(8, 0, true); // store
    dv.setUint16(10, 0, true);
    dv.setUint16(12, 0, true);
    dv.setUint32(14, crc, true);
    dv.setUint32(18, data.length, true);
    dv.setUint32(22, data.length, true);
    dv.setUint16(26, nameBytes.length, true);
    dv.setUint16(28, 0, true);
    lh.set(nameBytes, 30);
    localParts.push(lh, data);
    // central dir entry
    const cd = new Uint8Array(46 + nameBytes.length);
    const cv = new DataView(cd.buffer);
    cv.setUint32(0, 0x02014b50, true);
    cv.setUint16(4, 20, true);
    cv.setUint16(6, 20, true);
    cv.setUint16(8, 0, true);
    cv.setUint16(10, 0, true);
    cv.setUint16(12, 0, true);
    cv.setUint16(14, 0, true);
    cv.setUint32(16, crc, true);
    cv.setUint32(20, data.length, true);
    cv.setUint32(24, data.length, true);
    cv.setUint16(28, nameBytes.length, true);
    cv.setUint16(30, 0, true);
    cv.setUint16(32, 0, true);
    cv.setUint16(34, 0, true);
    cv.setUint16(36, 0, true);
    cv.setUint32(38, 0, true);
    cv.setUint32(42, offset, true);
    cd.set(nameBytes, 46);
    central.push(cd);
    offset += lh.length + data.length;
  }
  const cdStart = offset;
  let cdSize = 0;
  for (const c of central) cdSize += c.length;
  // end of central directory
  const eocd = new Uint8Array(22);
  const ev = new DataView(eocd.buffer);
  ev.setUint32(0, 0x06054b50, true);
  ev.setUint16(4, 0, true);
  ev.setUint16(6, 0, true);
  ev.setUint16(8, files.length, true);
  ev.setUint16(10, files.length, true);
  ev.setUint32(12, cdSize, true);
  ev.setUint32(16, cdStart, true);
  ev.setUint16(20, 0, true);

  const total = offset + cdSize + 22;
  const out = new Uint8Array(total);
  let pos = 0;
  for (const p of localParts) { out.set(p, pos); pos += p.length; }
  for (const c of central) { out.set(c, pos); pos += c.length; }
  out.set(eocd, pos);
  return out;
}

// ---------- route handlers ----------
async function handleRegister(request, env) {
  const ip = request.headers.get("CF-Connecting-IP") || "unknown";
  if (rateLimit(ip)) return err("too many attempts", 429);
  let body;
  try { body = await request.json(); } catch { return err("invalid json"); }
  const email = (body.email || "").trim().toLowerCase();
  const password = body.password || "";
  if (!email || !password || password.length < 6) return err("email and password (>=6) required");
  await ensureSchema(env.DB);
  const existing = await env.DB.prepare("SELECT id FROM users WHERE email = ?").bind(email).first();
  if (existing) return err("email already registered", 409);
  const salt = randomBytes(16);
  const hash = await pbkdf2Hash(password, salt);
  const now = Date.now();
  const res = await env.DB.prepare("INSERT INTO users (email, password_hash, salt, created_at) VALUES (?,?,?,?)").bind(email, hash, b64url(salt), now).run();
  const uid = res.meta.last_row_id;
  const token = await makeJWT(env.JWT_SECRET, { uid, email });
  return json({ token, userId: uid, email });
}

async function handleLogin(request, env) {
  const ip = request.headers.get("CF-Connecting-IP") || "unknown";
  if (rateLimit(ip)) return err("too many attempts", 429);
  let body;
  try { body = await request.json(); } catch { return err("invalid json"); }
  const email = (body.email || "").trim().toLowerCase();
  const password = body.password || "";
  await ensureSchema(env.DB);
  const user = await env.DB.prepare("SELECT id, password_hash, salt FROM users WHERE email = ?").bind(email).first();
  if (!user) return err("invalid credentials", 401);
  const salt = b64urlDecode(user.salt);
  const hash = await pbkdf2Hash(password, salt);
  if (hash !== user.password_hash) return err("invalid credentials", 401);
  const token = await makeJWT(env.JWT_SECRET, { uid: user.id, email });
  return json({ token, userId: user.id, email });
}

async function handleListItems(request, env, uid) {
  await ensureSchema(env.DB);
  const url = new URL(request.url);
  const since = parseInt(url.searchParams.get("since") || "0", 10) || 0;
  const rows = await env.DB.prepare("SELECT kind, item_id, data, updated_at, deleted FROM items WHERE user_id = ? AND updated_at > ?").bind(uid, since).all();
  const items = (rows.results || []).map(r => ({ kind: r.kind, id: r.item_id, data: safeParse(r.data), updatedAt: r.updated_at, deleted: !!r.deleted }));
  return json({ items, serverTime: Date.now() });
}

function safeParse(s) { try { return JSON.parse(s); } catch { return null; } }

async function handlePutItem(request, env, uid, kind, id) {
  if (!KINDS.has(kind)) return err("unknown kind", 400);
  if (!Number.isFinite(id)) return err("bad id", 400);
  await ensureSchema(env.DB);
  let body;
  try { body = await request.json(); } catch { return err("invalid json"); }
  const data = body.data !== undefined ? body.data : body;
  const incomingUpdated = Number(body.updatedAt || body.updated_at || Date.now());
  const existing = await env.DB.prepare("SELECT updated_at, deleted FROM items WHERE user_id=? AND kind=? AND item_id=?").bind(uid, kind, id).first();
  if (existing && incomingUpdated < existing.updated_at) {
    // server wins
    const row = await env.DB.prepare("SELECT data, updated_at, deleted FROM items WHERE user_id=? AND kind=? AND item_id=?").bind(uid, kind, id).first();
    return json({ ok: false, conflict: true, item: { kind, id, data: safeParse(row.data), updatedAt: row.updated_at, deleted: !!row.deleted } });
  }
  await env.DB.prepare("INSERT INTO items (user_id, kind, item_id, data, updated_at, deleted) VALUES (?,?,?,?,?,0) ON CONFLICT(user_id, kind, item_id) DO UPDATE SET data=excluded.data, updated_at=excluded.updated_at, deleted=0").bind(uid, kind, id, JSON.stringify(data), incomingUpdated).run();
  return json({ ok: true, updatedAt: incomingUpdated });
}

async function handleDeleteItem(env, uid, kind, id, updatedAt) {
  if (!KINDS.has(kind)) return err("unknown kind", 400);
  await ensureSchema(env.DB);
  const ts = updatedAt || Date.now();
  const existing = await env.DB.prepare("SELECT updated_at FROM items WHERE user_id=? AND kind=? AND item_id=?").bind(uid, kind, id).first();
  if (existing && ts < existing.updated_at) {
    return json({ ok: false, conflict: true });
  }
  await env.DB.prepare("INSERT INTO items (user_id, kind, item_id, data, updated_at, deleted) VALUES (?,?,?,?,?,1) ON CONFLICT(user_id, kind, item_id) DO UPDATE SET updated_at=excluded.updated_at, deleted=1").bind(uid, kind, id, "{}", ts).run();
  return json({ ok: true, updatedAt: ts });
}

async function handleGetBackup(env, uid) {
  const key = `backup/${uid}.zip`;
  const obj = await env.FILES.get(key);
  if (!obj) return new Response(null, { status: 404 });
  const buf = await obj.arrayBuffer();
  return new Response(buf, { status: 200, headers: { "Content-Type": "application/zip", "Content-Length": String(buf.byteLength) } });
}

async function handlePutBackup(request, env, uid) {
  const len = parseInt(request.headers.get("content-length") || "0", 10);
  if (len > MAX_UPLOAD) return err("payload too large", 413);
  const buf = await request.arrayBuffer();
  if (buf.byteLength > MAX_UPLOAD) return err("payload too large", 413);
  const key = `backup/${uid}.zip`;
  await env.FILES.put(key, buf, { httpMetadata: { contentType: "application/zip" } });
  return json({ ok: true, size: buf.byteLength });
}

// ---------- main ----------
export default {
  async fetch(request, env, ctx) {
    try {
      if (!env.JWT_SECRET) return err("server misconfigured", 500);
      await ensureSchema(env.DB);
      const url = new URL(request.url);
      const path = url.pathname;
      const method = request.method.toUpperCase();

      if (path === "/health" && method === "GET") {
        await env.DB.prepare("SELECT 1").first();
        return json({ ok: true, time: Date.now() });
      }

      if (path === "/auth/register" && method === "POST") return await handleRegister(request, env);
      if (path === "/auth/login" && method === "POST") return await handleLogin(request, env);

      // auth required below
      const uid = await authUser(request, env);
      if (!uid) return err("unauthorized", 401);

      // items
      if (path === "/items" && method === "GET") return await handleListItems(request, env, uid);

      const m = path.match(/^\/items\/([a-zA-Z_]+)\/(\d+)$/);
      if (m) {
        const kind = m[1];
        const id = parseInt(m[2], 10);
        if (method === "PUT") return await handlePutItem(request, env, uid, kind, id);
        if (method === "DELETE") {
          const ts = parseInt(url.searchParams.get("updatedAt") || "0", 10) || undefined;
          return await handleDeleteItem(env, uid, kind, id, ts);
        }
      }

      if (path === "/backup") {
        if (method === "GET") return await handleGetBackup(env, uid);
        if (method === "PUT") return await handlePutBackup(request, env, uid);
      }

      return err("not found", 404);
    } catch (e) {
      return err("internal error: " + (e && e.message ? e.message : String(e)), 500);
    }
  },
};
