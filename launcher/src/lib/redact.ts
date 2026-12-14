/**
 * Removes secrets and personal details from logs before they are shown in a copyable report.
 * Order matters: specific token shapes first, then generic paths and addresses.
 */
const RULES: Array<[RegExp, string]> = [
  // Launch arguments and JSON fields that carry credentials
  [/(--(?:accessToken|clientId|xuid|session)\s+)\S+/gi, '$1<redacted>'],
  [/("(?:access_?token|refresh_?token|id_?token|accessToken|refreshToken|clientToken|xuid|uhs|code)"\s*:\s*")[^"]*(")/gi, '$1<redacted>$2'],
  [/((?:access_?token|refresh_?token|code)=)[^&\s]+/gi, '$1<redacted>'],
  [/(Authorization:\s*(?:Bearer|XBL3\.0)\s+)\S+/gi, '$1<redacted>'],
  // JWT-shaped strings anywhere
  [/\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/g, '<redacted-jwt>'],
  // Home directories on Windows and Unix
  // (names may contain spaces: take everything up to the next separator, else up to whitespace)
  [/([A-Za-z]:[\\/](?:Users|Documents and Settings)[\\/])(?:[^\\/"'\r\n<>|]+?(?=[\\/])|[^\\/\s"']+)/gi, '$1<user>'],
  [/(\/(?:home|Users)\/)[^/\s"']+/g, '$1<user>'],
  // Email addresses
  [/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/g, '<email>'],
  // Private IPv4 ranges (server addresses may be private; public ones are left for diagnostics)
  [/\b(?:10\.\d{1,3}|192\.168|172\.(?:1[6-9]|2\d|3[01]))\.\d{1,3}\.\d{1,3}\b/g, '<private-ip>'],
];

export function redact(text: string): string {
  let out = text;
  for (const [pattern, replacement] of RULES) {
    out = out.replace(pattern, replacement);
  }
  return out;
}
