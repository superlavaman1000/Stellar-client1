import { describe, expect, it } from 'vitest';
import { lastPlayedLabel, summarize, type InstanceManifest } from './manifest';

const base: InstanceManifest = {
  schemaVersion: 1,
  id: 'crystal-pvp',
  name: 'Crystal PvP',
  preset: 'pvp',
  minecraft: '1.21.1',
  loader: { type: 'fabric', version: '0.20.1' },
  mods: [
    { id: 'fabric-api', version: '0.116.19+1.21.1', source: 'modrinth', enabled: true },
    { id: 'stellarclient', version: '0.1.0', source: 'builtin', enabled: true },
    { id: 'sodium', version: 'x', source: 'modrinth', enabled: false },
  ],
};

describe('summarize', () => {
  it('counts only enabled mods', () => {
    expect(summarize(base)).toBe('1.21.1 · Fabric · 2 mods');
  });
  it('uses singular for one mod', () => {
    expect(summarize({ ...base, mods: base.mods.slice(0, 1) })).toBe('1.21.1 · Fabric · 1 mod');
  });
  it('shows zero honestly', () => {
    expect(summarize({ ...base, mods: [] })).toBe('1.21.1 · Fabric · 0 mods');
  });
});

describe('lastPlayedLabel', () => {
  const now = new Date('2026-12-13T12:00:00Z');
  it('handles never and invalid', () => {
    expect(lastPlayedLabel(null, now)).toBe('Never played');
    expect(lastPlayedLabel('nope', now)).toBe('Never played');
  });
  it('formats relative times', () => {
    expect(lastPlayedLabel('2026-12-13T11:55:00Z', now)).toBe('5 min ago');
    expect(lastPlayedLabel('2026-12-13T09:00:00Z', now)).toBe('3 h ago');
    expect(lastPlayedLabel('2026-12-10T12:00:00Z', now)).toBe('3 d ago');
  });
});
