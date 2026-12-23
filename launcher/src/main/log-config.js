// Log4Shell: Minecraft versions before 1.18.1 log with a Log4j that can be tricked by a chat message into loading
// code from the internet. Mojang protects them with a safe logging configuration named in the version file, which
// the launcher has to download and pass to Java. That configuration prints XML events, which plainLog turns back
// into the usual "[12:34:56] [Render thread/INFO]: text" lines.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const paths = require('./paths');
const { downloadFile } = require('./download');

/** Does this version ship a Log4j from before the fix (2.17)? Versions without Log4j (before 1.7) don't. */
function needsProtection(version) {
  return (version.libraries || []).some((lib) => {
    const m = /^org\.apache\.logging\.log4j:log4j-core:(\d+)\.(\d+)/.exec(lib.name || '');
    return Boolean(m) && (Number(m[1]) < 2 || (Number(m[1]) === 2 && Number(m[2]) < 17));
  });
}

function hasSha1(file, sha1) {
  try {
    return crypto.createHash('sha1').update(fs.readFileSync(file)).digest('hex') === String(sha1).toLowerCase();
  } catch {
    return false;
  }
}

/** The Java arguments that protect this version, downloading Mojang's configuration first. [] when it needs none. */
async function logArgs(version, download = downloadFile) {
  if (!needsProtection(version)) return [];
  // Switches the dangerous lookups off in Log4j 2.10 and newer (1.17 to 1.18.1). Older ones ignore it and need the file.
  const args = ['-Dlog4j2.formatMsgNoLookups=true'];
  const client = version.logging?.client;
  if (client?.file?.url && client.file.sha1 && client.argument) {
    const file = path.join(paths.assets(), 'log_configs', path.basename(String(client.file.id)));
    // This file is the protection, so its contents are checked on every launch, not only its size.
    if (!hasSha1(file, client.file.sha1)) {
      fs.rmSync(file, { force: true });
      await download({ url: client.file.url, path: file, sha1: client.file.sha1, size: client.file.size });
    }
    args.push(client.argument.replace('${path}', file));
  }
  return args;
}

const ENTITIES = { lt: '<', gt: '>', quot: '"', apos: "'", amp: '&' };
const unescape = (s) => s.replace(/&(lt|gt|quot|apos|amp);/g, (_, e) => ENTITIES[e]);
/** The text of an element: CDATA parts as they are, the rest with its entities resolved. */
const textOf = (xml) => xml.replace(/<!\[CDATA\[([\s\S]*?)\]\]>|([^<]+)/g, (_, raw, plain) => (raw === undefined ? unescape(plain || '') : raw));

/** One Log4j XML event as plain log lines, or null when it isn't one. */
function plainEvent(xml) {
  const head = /<(?:log4j:)?Event\b([^>]*)>/.exec(xml);
  const message = /<(?:log4j:)?Message>([\s\S]*?)<\/(?:log4j:)?Message>/.exec(xml);
  if (!head || !message) return null;
  const attr = (name) => unescape(new RegExp(`\\b${name}="([^"]*)"`).exec(head[1])?.[1] || '');
  const at = new Date(Number(attr('timestamp')) || Date.now());
  const time = [at.getHours(), at.getMinutes(), at.getSeconds()].map((n) => String(n).padStart(2, '0')).join(':');
  const thrown = /<(?:log4j:)?Throwable>([\s\S]*?)<\/(?:log4j:)?Throwable>/.exec(xml);
  const text = `[${time}] [${attr('thread')}/${attr('level')}]: ${textOf(message[1])}${thrown ? `\n${textOf(thrown[1])}` : ''}`;
  return text.split(/\r?\n/).filter((line, i) => i === 0 || line.trim());
}

/** Takes output line by line and hands on plain lines. Lines that aren't part of an event pass through untouched. */
function plainLog(emit) {
  let event = [];
  const line = (text) => {
    if (!event.length && !/^\s*<(?:log4j:)?Event\b/.test(text)) return emit(text);
    event.push(text);
    const ended = /<\/(?:log4j:)?Event>\s*$/.test(text);
    // An event that never ends (the game was killed in the middle of one) must not swallow the rest.
    if (!ended && event.length < 5000) return undefined;
    const all = event;
    event = [];
    (plainEvent(all.join('\n')) || all).forEach((l) => emit(l));
    return undefined;
  };
  /** The output ended: whatever is left of an unfinished event. */
  line.end = () => event.splice(0).forEach((l) => emit(l));
  return line;
}

module.exports = { needsProtection, logArgs, plainEvent, plainLog };
