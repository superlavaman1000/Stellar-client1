// Microsoft account sign-in for Minecraft: Java Edition.
//
// Microsoft OAuth (in a sign-in window) -> Xbox Live -> XSTS -> Minecraft services -> profile.
// Tokens are stored encrypted with the operating system's key store (Electron safeStorage).
const { app, BrowserWindow, safeStorage } = require('electron');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const paths = require('./paths');
const { clientId } = require('./auth-config');
const { isNetworkError, statusOf } = require('./friendly');

const AUTHORIZE_URL = 'https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize';
const TOKEN_URL = 'https://login.microsoftonline.com/consumers/oauth2/v2.0/token';
const REDIRECT_URI = 'https://login.microsoftonline.com/common/oauth2/nativeclient';
const SCOPE = 'XboxLive.signin offline_access';

const XBOX_ERRORS = {
  2148916233: "This Microsoft account doesn't have an Xbox profile yet. Sign in once at xbox.com, then try again.",
  2148916235: 'Xbox Live is not available in your country or region.',
  2148916236: 'This account needs adult verification on xbox.com before it can sign in.',
  2148916237: 'This account needs adult verification on xbox.com before it can sign in.',
  2148916238: 'This is a child account. An adult must add it to a Microsoft family before it can play.',
};

const file = () => path.join(paths.root(), 'accounts.dat');
const legacyFile = () => path.join(paths.root(), 'account.dat');

function isConfigured() {
  return Boolean(clientId);
}

/** Developer mode: the launcher is running from source (npm start), not installed. */
function devMode() {
  return require('./devmode').devMode();
}

/**
 * May this PC play without a Microsoft account? Developer mode, or the developer switch on an installed
 * launcher (see devmode.js). Everyone else needs a signed-in account to play.
 */
function offlinePlay() {
  return require('./devmode').offlinePlay();
}

function hasAccount() {
  return Boolean(activeAccount(readStore()));
}

// ---------- storage ----------
// accounts.dat holds every signed-in account, encrypted with the OS keychain when available:
// { active: "<uuid>", accounts: [{ id, name, skin, slim, cape, xuid, mcToken, mcExpires, msRefreshToken }] }

let warnedPlain = false;
/** Without the OS key store (rare: some Linux desktops) tokens are kept as plain text. Say so in the log, once. */
function encryptionAvailable() {
  const ok = safeStorage.isEncryptionAvailable();
  if (!ok && !warnedPlain) {
    warnedPlain = true;
    console.warn('[Stellar] The OS key store is unavailable: sign-in tokens in accounts.dat are stored unencrypted.');
  }
  return ok;
}

function readEncrypted(f) {
  const raw = fs.readFileSync(f);
  const json = encryptionAvailable() ? safeStorage.decryptString(raw) : raw.toString('utf8');
  return JSON.parse(json);
}

function readStore() {
  try {
    const store = readEncrypted(file());
    if (store && Array.isArray(store.accounts)) return store;
  } catch {
    // fall through: no store yet, or an older single-account file
  }
  try {
    const legacy = readEncrypted(legacyFile());
    if (legacy && legacy.id) {
      const store = { active: legacy.id, accounts: [legacy] };
      writeStore(store);
      fs.rmSync(legacyFile(), { force: true });
      return store;
    }
  } catch {
    // nothing to migrate
  }
  return { active: null, accounts: [] };
}

function writeStore(store) {
  const json = JSON.stringify(store);
  const data = encryptionAvailable() ? safeStorage.encryptString(json) : Buffer.from(json, 'utf8');
  fs.mkdirSync(paths.root(), { recursive: true });
  fs.writeFileSync(file(), data);
}

function activeAccount(store) {
  return store.accounts.find((a) => a.id === store.active) || store.accounts[0] || null;
}

function saveAccount(account, makeActive) {
  const store = readStore();
  const i = store.accounts.findIndex((a) => a.id === account.id);
  if (i >= 0) store.accounts[i] = account;
  else store.accounts.push(account);
  if (makeActive || !store.active) store.active = account.id;
  writeStore(store);
  // A real sign-in to an account that owns Minecraft (see devmode.js).
  require('./settings').markVerified();
}

/**
 * Mojang hands out skin and cape addresses as http://textures.minecraft.net/...; the launcher page only loads
 * https images, so they're upgraded (the texture server serves the same file over https).
 */
function secureTexture(url) {
  return typeof url === 'string' && /^https?:\/\/textures\.minecraft\.net\//.test(url) ? url.replace(/^http:/, 'https:') : null;
}

function publicAccount(account) {
  return account ? { id: account.id, name: account.name, skin: secureTexture(account.skin), slim: Boolean(account.slim), cape: secureTexture(account.cape) } : null;
}

// ---------- HTTP ----------

async function postForm(url, params) {
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams(params).toString(),
  });
  const body = await res.json().catch(() => ({}));
  if (!res.ok) {
    const err = new Error(body.error_description || body.error || `Microsoft sign-in failed (HTTP ${res.status})`);
    err.status = res.status;
    err.oauthError = body.error || '';
    err.fromTokenEndpoint = true;
    throw err;
  }
  return body;
}

/** An error that keeps the HTTP status, so callers can tell "rejected" from "server trouble". */
function httpError(message, status) {
  const err = new Error(message);
  err.status = status;
  return err;
}

async function postJson(url, payload, headers = {}) {
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json', ...headers },
    body: JSON.stringify(payload),
  });
  const body = await res.json().catch(() => ({}));
  return { ok: res.ok, status: res.status, body };
}

// ---------- steps ----------

/** Opens the Microsoft sign-in window and returns the authorization code. */
function requestAuthCode(parent, verifier) {
  const challenge = crypto.createHash('sha256').update(verifier).digest('base64url');
  const stateParam = crypto.randomBytes(16).toString('hex');
  const url =
    `${AUTHORIZE_URL}?` +
    new URLSearchParams({
      client_id: clientId,
      response_type: 'code',
      redirect_uri: REDIRECT_URI,
      scope: SCOPE,
      prompt: 'select_account',
      code_challenge: challenge,
      code_challenge_method: 'S256',
      state: stateParam,
    }).toString();

  return new Promise((resolve, reject) => {
    const win = new BrowserWindow({
      width: 500,
      height: 680,
      parent,
      modal: Boolean(parent),
      title: 'Sign in with Microsoft',
      icon: path.join(__dirname, '..', '..', 'assets', 'icon.png'),
      backgroundColor: '#ffffff',
      autoHideMenuBar: true,
      webPreferences: { partition: 'msa-login', sandbox: true, contextIsolation: true, nodeIntegration: false },
    });
    let settled = false;
    const finish = (err, code) => {
      if (settled) return;
      settled = true;
      if (!win.isDestroyed()) win.close();
      err ? reject(err) : resolve(code);
    };
    const check = (target) => {
      if (!target.startsWith(REDIRECT_URI)) return false;
      const params = new URL(target).searchParams;
      if (params.get('error')) {
        const cancelled = params.get('error') === 'access_denied';
        finish(new Error(cancelled ? 'Sign-in was cancelled' : params.get('error_description') || params.get('error')));
      } else if (params.get('state') !== stateParam) {
        finish(new Error('Sign-in response did not match the request. Try again.'));
      } else {
        finish(null, params.get('code'));
      }
      return true;
    };
    win.webContents.on('will-redirect', (e, target) => check(target) && e.preventDefault());
    win.webContents.on('will-navigate', (e, target) => check(target) && e.preventDefault());
    win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
    win.on('closed', () => finish(new Error('Sign-in was cancelled')));
    win.loadURL(url);
  });
}

async function microsoftTokens(params) {
  return postForm(TOKEN_URL, { client_id: clientId, scope: SCOPE, ...params });
}

/** Microsoft access token -> Minecraft access token, profile and Xbox user id. */
async function minecraftLogin(msAccessToken) {
  const xbl = await postJson('https://user.auth.xboxlive.com/user/authenticate', {
    Properties: { AuthMethod: 'RPS', SiteName: 'user.auth.xboxlive.com', RpsTicket: `d=${msAccessToken}` },
    RelyingParty: 'http://auth.xboxlive.com',
    TokenType: 'JWT',
  });
  if (!xbl.ok) throw httpError(`Xbox Live sign-in failed (HTTP ${xbl.status})`, xbl.status);

  const xsts = await postJson('https://xsts.auth.xboxlive.com/xsts/authorize', {
    Properties: { SandboxId: 'RETAIL', UserTokens: [xbl.body.Token] },
    RelyingParty: 'rp://api.minecraftservices.com/',
    TokenType: 'JWT',
  });
  if (!xsts.ok) throw httpError(XBOX_ERRORS[xsts.body.XErr] || `Xbox Live authorization failed (HTTP ${xsts.status})`, xsts.status);
  const claims = xsts.body.DisplayClaims.xui[0];

  const mc = await postJson('https://api.minecraftservices.com/authentication/login_with_xbox', {
    identityToken: `XBL3.0 x=${claims.uhs};${xsts.body.Token}`,
  });
  if (!mc.ok) {
    if (mc.status === 403) {
      console.warn("[Stellar] login_with_xbox answered 403: the app registration isn't approved for Minecraft.");
      throw httpError("Microsoft sign-in for Minecraft isn't available right now. Try again later.", 403);
    }
    throw httpError(`Minecraft sign-in failed (HTTP ${mc.status})`, mc.status);
  }

  const res = await fetch('https://api.minecraftservices.com/minecraft/profile', {
    headers: { Authorization: `Bearer ${mc.body.access_token}` },
  });
  if (res.status === 404) {
    const err = new Error("This Microsoft account doesn't own Minecraft: Java Edition.");
    err.notOwned = true;
    throw err;
  }
  if (!res.ok) throw httpError(`Could not load the Minecraft profile (HTTP ${res.status})`, res.status);
  const profile = await res.json();

  return {
    id: profile.id,
    name: profile.name,
    xuid: claims.xid || '',
    mcToken: mc.body.access_token,
    mcExpires: Date.now() + (mc.body.expires_in || 86400) * 1000,
    skin: secureTexture(((profile.skins || []).find((k) => k.state === 'ACTIVE') || {}).url),
    slim: ((profile.skins || []).find((k) => k.state === 'ACTIVE') || {}).variant === 'SLIM',
    cape: secureTexture(((profile.capes || []).find((k) => k.state === 'ACTIVE') || {}).url),
  };
}

// ---------- public API ----------

/** Signs in with Microsoft and adds the account (or refreshes it if it's already added), making it active. */
let signingIn = 0;

async function login(parent) {
  if (!isConfigured()) throw new Error("Microsoft sign-in isn't available right now. Try again later.");
  signingIn++;
  try {
    const verifier = crypto.randomBytes(48).toString('base64url');
    const code = await requestAuthCode(parent, verifier);
    const ms = await microsoftTokens({
      grant_type: 'authorization_code',
      code,
      redirect_uri: REDIRECT_URI,
      code_verifier: verifier,
    });
    const account = { ...(await minecraftLogin(ms.access_token)), msRefreshToken: ms.refresh_token };
    saveAccount(account, true);
    return publicAccount(account);
  } finally {
    signingIn--;
  }
}

/** Is a Microsoft sign-in in progress (its window open, or tokens being fetched)? Updates wait for it. */
function signInOpen() {
  return signingIn > 0;
}

/** Removes an account (the active one when no id is given). */
function logout(id) {
  const store = readStore();
  const target = id || store.active;
  store.accounts = store.accounts.filter((a) => a.id !== target);
  if (store.active === target) store.active = store.accounts[0] ? store.accounts[0].id : null;
  writeStore(store);
}

function switchAccount(id) {
  const store = readStore();
  if (!store.accounts.some((a) => a.id === id)) throw new Error('That account is no longer signed in');
  store.active = id;
  writeStore(store);
  return status();
}

function status() {
  if (!isConfigured()) return { configured: false, dev: devMode(), offline: offlinePlay(), account: null, accounts: [] };
  const store = readStore();
  return {
    configured: true,
    dev: devMode(),
    offline: offlinePlay(),
    account: publicAccount(activeAccount(store)),
    accounts: store.accounts.map(publicAccount),
  };
}

/** Microsoft turned the refresh token down for good (revoked, expired or password changed). */
function refreshRejected(err) {
  return Boolean(err?.fromTokenEndpoint) && (err.oauthError === 'invalid_grant' || err.status === 401);
}

/**
 * The active account with a fresh Minecraft token, refreshing it if it's about to expire.
 * The account is only signed out when Microsoft rejects it or it no longer owns Minecraft. When Microsoft
 * or Xbox can't be reached, the saved profile is used as it is (like the official launcher's offline mode:
 * singleplayer works, servers need a fresh token) and the result has offline: true.
 */
async function getLaunchAccount() {
  const account = activeAccount(readStore());
  if (!account) throw new Error('Sign in with your Microsoft account to play');
  if (account.mcExpires - Date.now() > 5 * 60 * 1000) return account;
  // Two asks at once (Play right after opening the launcher) share one refresh.
  if (!refreshing.has(account.id)) refreshing.set(account.id, refresh(account).finally(() => refreshing.delete(account.id)));
  return refreshing.get(account.id);
}

const refreshing = new Map(); // account id -> the refresh under way

async function refresh(account) {
  try {
    const ms = await microsoftTokens({ grant_type: 'refresh_token', refresh_token: account.msRefreshToken });
    const refreshed = { ...(await minecraftLogin(ms.access_token)), msRefreshToken: ms.refresh_token || account.msRefreshToken };
    saveAccount(refreshed, false);
    return refreshed;
  } catch (err) {
    if (refreshRejected(err)) {
      logout(account.id);
      throw new Error(`The sign-in for ${account.name} has expired. Sign in with Microsoft again.`);
    }
    if (err.notOwned) {
      logout(account.id);
      throw err;
    }
    const status = statusOf(err);
    if (isNetworkError(err) || (status >= 500 && status < 600) || status === 429) {
      console.warn(`[Stellar] Couldn't refresh the sign-in for ${account.name}, using the saved one:`, err.message, err.cause?.code || '');
      return account.mcExpires > Date.now() ? account : { ...account, offline: true };
    }
    throw err;
  }
}

module.exports = { isConfigured, devMode, offlinePlay, hasAccount, status, login, logout, switchAccount, getLaunchAccount, signInOpen };
