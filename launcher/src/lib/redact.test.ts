import { describe, expect, it } from 'vitest';
import { redact } from './redact';

describe('redact', () => {
  it('removes access tokens from launch arguments', () => {
    const out = redact('java -jar mc.jar --username Steve --accessToken abc.def.ghi --version 1.21.1');
    expect(out).not.toContain('abc.def.ghi');
    expect(out).toContain('--accessToken <redacted>');
    expect(out).toContain('--username Steve');
  });

  it('removes tokens in JSON bodies', () => {
    const out = redact('{"access_token":"secret1","refresh_token":"secret2","expires_in":3600}');
    expect(out).not.toMatch(/secret[12]/);
    expect(out).toContain('"expires_in":3600');
  });

  it('removes OAuth codes in query strings and bearer headers', () => {
    expect(redact('GET /callback?code=M.R3_BAY.abc&state=x')).not.toContain('M.R3_BAY.abc');
    expect(redact('Authorization: Bearer xyz123')).toBe('Authorization: Bearer <redacted>');
    expect(redact('Authorization: XBL3.0 x=1;tok')).toBe('Authorization: XBL3.0 <redacted>');
  });

  it('removes JWT-shaped strings anywhere', () => {
    const jwt = 'eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U';
    expect(redact(`token ${jwt} end`)).toBe('token <redacted-jwt> end');
  });

  it('hides the user name in Windows and Unix paths', () => {
    expect(redact('C:\\Users\\Alex Smith\\AppData\\Roaming')).toBe('C:\\Users\\<user>\\AppData\\Roaming');
    expect(redact('C:/Users/alex/stellar')).toBe('C:/Users/<user>/stellar');
    expect(redact('/home/alex/.stellar')).toBe('/home/<user>/.stellar');
  });

  it('hides emails and private addresses but keeps public hosts', () => {
    const out = redact('user a.b@example.com joined 192.168.1.20 then play.example.net 8.8.8.8');
    expect(out).toBe('user <email> joined <private-ip> then play.example.net 8.8.8.8');
  });

  it('leaves ordinary log lines alone', () => {
    const line = '[23:18:25] [Render thread/INFO] (Stellar Client) ready: 5 modules';
    expect(redact(line)).toBe(line);
  });
});

describe('redact paths', () => {
  it('handles a user name at the end of a path', () => {
    expect(redact('dir C:\\Users\\alex')).toBe('dir C:\\Users\\<user>');
  });
  it('redacts several paths on one line', () => {
    expect(redact('C:\\Users\\a b\\x and C:\\Users\\c\\y')).toBe('C:\\Users\\<user>\\x and C:\\Users\\<user>\\y');
  });
});
