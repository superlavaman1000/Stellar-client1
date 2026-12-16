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

function readEncrypted(f) {
  const raw = fs.readFileSync(f);
  const json = safeStorage.isEncryptionAvailable() ? safeStorage.decryptString(raw) : raw.toString('utf8');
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
  const data = safeStorage.isEncryptionAvailable() ? safeStorage.encryptString(json) : Buffer.from(json, 'utf8');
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
}

function publicAccount(account) {
  return account ? { id: account.id, name: account.name, skin: account.skin || null, slim: Boolean(account.slim), cape: account.cape || null } : null;
}

// ---------- HTTP ----------

async function postForm(url, params) {
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams(params).toString(),
  });
  const body = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(body.error_description || body.error || `Microsoft sign-in failed (HTTP ${res.status})`);
  return body;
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
  if (!xbl.ok) throw new Error(`Xbox Live sign-in failed (HTTP ${xbl.status})`);

  const xsts = await postJson('https://xsts.auth.xboxlive.com/xsts/authorize', {
    Properties: { SandboxId: 'RETAIL', UserTokens: [xbl.body.Token] },
    RelyingParty: 'rp://api.minecraftservices.com/',
    TokenType: 'JWT',
  });
  if (!xsts.ok) throw new Error(XBOX_ERRORS[xsts.body.XErr] || `Xbox Live authorization failed (HTTP ${xsts.status})`);
  const claims = xsts.body.DisplayClaims.xui[0];

  const mc = await postJson('https://api.minecraftservices.com/authentication/login_with_xbox', {
    identityToken: `XBL3.0 x=${claims.uhs};${xsts.body.Token}`,
  });
  if (!mc.ok) {
    if (mc.status === 403) {
      throw new Error("Minecraft refused this launcher's sign-in. The app registration still needs Mojang's approval.");
    }
    throw new Error(`Minecraft sign-in failed (HTTP ${mc.status})`);
  }

  const res = await fetch('https://api.minecraftservices.com/minecraft/profile', {
    headers: { Authorization: `Bearer ${mc.body.access_token}` },
  });
  if (res.status === 404) throw new Error("This Microsoft account doesn't own Minecraft: Java Edition.");
  if (!res.ok) throw new Error(`Could not load the Minecraft profile (HTTP ${res.status})`);
  const profile = await res.json();

  return {
    id: profile.id,
    name: profile.name,
    xuid: claims.xid || '',
    mcToken: mc.body.access_token,
    mcExpires: Date.now() + (mc.body.expires_in || 86400) * 1000,
    skin: ((profile.skins || []).find((k) => k.state === 'ACTIVE') || {}).url || null,
    slim: ((profile.skins || []).find((k) => k.state === 'ACTIVE') || {}).variant === 'SLIM',
    cape: ((profile.capes || []).find((k) => k.state === 'ACTIVE') || {}).url || null,
  };
}

// ---------- public API ----------

/** Signs in with Microsoft and adds the account (or refreshes it if it's already added), making it active. */
async function login(parent) {
  if (!isConfigured()) throw new Error('Microsoft sign-in is not set up for this build yet');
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

/** The active account with a fresh Minecraft token, refreshing it if it's about to expire. */
async function getLaunchAccount() {
  const account = activeAccount(readStore());
  if (!account) throw new Error('Sign in with your Microsoft account to play');
  if (account.mcExpires - Date.now() > 5 * 60 * 1000) return account;

  let ms;
  try {
    ms = await microsoftTokens({ grant_type: 'refresh_token', refresh_token: account.msRefreshToken });
  } catch {
    logout(account.id);
    throw new Error(`The sign-in for ${account.name} has expired. Sign in with Microsoft again.`);
  }
  const refreshed = { ...(await minecraftLogin(ms.access_token)), msRefreshToken: ms.refresh_token || account.msRefreshToken };
  saveAccount(refreshed, false);
  return refreshed;
}

module.exports = { isConfigured, devMode, offlinePlay, hasAccount, status, login, logout, switchAccount, getLaunchAccount };
