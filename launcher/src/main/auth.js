// Microsoft account sign-in for Minecraft: Java Edition.
//
// Microsoft OAuth (in a sign-in window) -> Xbox Live -> XSTS -> Minecraft services -> profile.
// Tokens are stored encrypted with the operating system's key store (Electron safeStorage).
const { BrowserWindow, safeStorage } = require('electron');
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

const file = () => path.join(paths.root(), 'account.dat');

function isConfigured() {
  return Boolean(clientId);
}

// ---------- storage ----------

function readAccount() {
  try {
    const raw = fs.readFileSync(file());
    const json = safeStorage.isEncryptionAvailable() ? safeStorage.decryptString(raw) : raw.toString('utf8');
    return JSON.parse(json);
  } catch {
    return null;
  }
}

function writeAccount(account) {
  const json = JSON.stringify(account);
  const data = safeStorage.isEncryptionAvailable() ? safeStorage.encryptString(json) : Buffer.from(json, 'utf8');
  fs.mkdirSync(paths.root(), { recursive: true });
  fs.writeFileSync(file(), data);
}

function publicAccount(account) {
  return account ? { id: account.id, name: account.name } : null;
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
  };
}

// ---------- public API ----------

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
  writeAccount(account);
  return publicAccount(account);
}

function logout() {
  fs.rmSync(file(), { force: true });
}

function status() {
  return { configured: isConfigured(), account: isConfigured() ? publicAccount(readAccount()) : null };
}

/** The signed-in account with a fresh Minecraft token, refreshing it if it's about to expire. */
async function getLaunchAccount() {
  const account = readAccount();
  if (!account) throw new Error('Sign in with your Microsoft account to play');
  if (account.mcExpires - Date.now() > 5 * 60 * 1000) return account;

  let ms;
  try {
    ms = await microsoftTokens({ grant_type: 'refresh_token', refresh_token: account.msRefreshToken });
  } catch {
    logout();
    throw new Error('Your sign-in has expired. Sign in with Microsoft again.');
  }
  const refreshed = { ...(await minecraftLogin(ms.access_token)), msRefreshToken: ms.refresh_token || account.msRefreshToken };
  writeAccount(refreshed);
  return refreshed;
}

module.exports = { isConfigured, status, login, logout, getLaunchAccount };
