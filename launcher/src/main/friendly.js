// Plain-language errors for players. Network and server failures ("fetch failed", ENOTFOUND, "HTTP 503 for
// https://…", raw updater messages) become a short sentence; the technical detail only goes to the log.

const OFFLINE = "Couldn't connect. Check your internet connection and try again.";
const BUSY = 'The download server is busy, try again in a minute.';

const NETWORK_CODES = new Set([
  'ENOTFOUND', 'EAI_AGAIN', 'ECONNRESET', 'ECONNREFUSED', 'ECONNABORTED', 'ETIMEDOUT', 'ENETUNREACH',
  'ENETDOWN', 'EHOSTUNREACH', 'EPIPE', 'UND_ERR_CONNECT_TIMEOUT', 'UND_ERR_HEADERS_TIMEOUT',
  'UND_ERR_BODY_TIMEOUT', 'UND_ERR_SOCKET', 'UND_ERR_CLOSED', 'CERT_HAS_EXPIRED',
]);
const NETWORK_TEXT = /fetch failed|getaddrinfo|ENOTFOUND|EAI_AGAIN|ECONNRESET|ECONNREFUSED|ETIMEDOUT|ENETUNREACH|EHOSTUNREACH|socket hang up|network ?error|net::ERR_|timed? ?out|aborted due to timeout|other side closed/i;

/** The HTTP status in an error, from err.status or text like "HTTP 503", "GitHub said 403" or "(HTTP 502)". */
function statusOf(err) {
  if (err && Number.isInteger(err.status)) return err.status;
  if (err && Number.isInteger(err.statusCode)) return err.statusCode;
  const m = String(err?.message || err || '').match(/\b(?:HTTP|said|status(?: code)?|HttpError:?)\s*(\d{3})\b/i);
  return m ? Number(m[1]) : null;
}

/** True when the request never got an answer: no internet, DNS, a reset connection or a timeout. */
function isNetworkError(err) {
  if (!err) return false;
  for (let e = err, i = 0; e && i < 4; e = e.cause, i++) {
    if (e.code && NETWORK_CODES.has(e.code)) return true;
    if (e.name === 'TimeoutError' || e.name === 'AbortError') return true;
    if (NETWORK_TEXT.test(String(e.message || ''))) return true;
  }
  return false;
}

/** True when a server answered that it's overloaded or rate-limiting us (5xx, 429, GitHub's 403). */
function isBusyError(err) {
  const status = statusOf(err);
  if (status === 429 || (status >= 500 && status < 600)) return true;
  return status === 403 && /github/i.test(String(err?.message || '') + String(err?.url || ''));
}

/** What the PC's own disk said no to, in plain words, or null. */
function diskMessage(err) {
  if (err?.code === 'ENOSPC') return 'Your disk is full. Free up some space and try again.';
  const fileCall = /^(open|copyfile|rename|unlink|rmdir|rm|write|mkdir|cp)$/.test(String(err?.syscall || ''));
  if (err?.code === 'EBUSY' || (fileCall && (err.code === 'EPERM' || err.code === 'EACCES'))) {
    return 'Another program is using a file Stellar needs. Close Minecraft if it is still open, then try again.';
  }
  return null;
}

/** The player-facing sentence for a network/server failure, or null when the message is already fine. */
function friendlyMessage(err) {
  const disk = diskMessage(err);
  if (disk) return disk;
  if (isNetworkError(err)) return OFFLINE;
  if (isBusyError(err)) return BUSY;
  const text = String(err?.message || err || '');
  if (/^HTTP \d{3} for https?:\/\//.test(text) || /^HTTP \d{3} downloading /.test(text)) {
    return `A download failed (error ${statusOf(err)}). Try again in a minute.`;
  }
  if (/^Checksum mismatch for /.test(text)) return 'A download came through damaged. Try again.';
  return null;
}

/** Logs the technical detail (once) and returns an Error with a message a player can read. */
function friendly(err, context = '') {
  const message = friendlyMessage(err);
  if (!message) return err instanceof Error ? err : new Error(String(err));
  console.warn(`[Stellar]${context ? ` ${context}:` : ''}`, err?.cause ? `${err.message} (${err.cause.code || err.cause.message || err.cause})` : err?.message || err);
  const out = new Error(message);
  out.technical = String(err?.message || err);
  return out;
}

module.exports = { friendly, friendlyMessage, isNetworkError, isBusyError, statusOf, OFFLINE, BUSY };
