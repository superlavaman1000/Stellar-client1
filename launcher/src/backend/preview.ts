import type { InstanceManifest } from '../lib/manifest';
import { BackendUnavailable, type LauncherBackend, type LogLine } from './types';

const NEEDS_APP = 'This needs the Stellar desktop app. The browser preview has no access to accounts, files or the game.';

/** Honest browser preview: no account, no instances, no history. Nothing is invented. */
export function previewBackend(): LauncherBackend {
  return {
    kind: 'preview',
    fixture: null,
    getAccount: async () => null,
    signIn: async () => {
      throw new BackendUnavailable(NEEDS_APP);
    },
    listInstances: async () => [],
    createInstance: async () => {
      throw new BackendUnavailable(NEEDS_APP);
    },
    launch: async () => {
      throw new BackendUnavailable(NEEDS_APP);
    },
    cancelLaunch: async () => {},
    recentServers: async () => [],
    lastPractice: async () => null,
  };
}

/**
 * DEVELOPMENT ONLY fixtures for reviewing UI states (`?fixture=ready|signed-in|launching|failed`).
 * Never bundled into production builds: callers gate on import.meta.env.DEV, and the UI labels them.
 */
export function fixtureBackend(name: string): LauncherBackend {
  const signedIn = name !== 'signed-out';
  const instance: InstanceManifest = {
    schemaVersion: 1,
    id: 'crystal-pvp',
    name: 'Crystal PvP',
    preset: 'pvp',
    minecraft: '1.21.1',
    loader: { type: 'fabric', version: '0.20.1' },
    mods: [
      { id: 'fabric-api', version: '0.116.19+1.21.1', source: 'modrinth', enabled: true },
      { id: 'stellarclient', version: '0.1.0-dev', source: 'builtin', enabled: true },
    ],
    lastPlayedAt: null,
  };
  const instances = signedIn && name !== 'signed-in' ? [instance] : [];
  const base = previewBackend();
  return {
    ...base,
    fixture: name,
    getAccount: async () => (signedIn ? { name: 'DevPlayer', uuid: '00000000-0000-0000-0000-000000000000' } : null),
    listInstances: async () => instances,
    launch: async (id, onEvent, onLog) => {
      const log = (text: string) => onLog({ at: new Date().toISOString().slice(11, 19), text } satisfies LogLine);
      onEvent({ type: 'request', instanceId: id });
      log('[fixture] Starting launch for crystal-pvp');
      onEvent({ type: 'stage', stage: 'resolve' });
      log('[fixture] Resolving Fabric 0.20.1 for Minecraft 1.21.1');
      onEvent({ type: 'stage', stage: 'verify' });
      onEvent({ type: 'progress', bytesDone: 48_234_496, bytesTotal: 131_072_000 });
      log('[fixture] Verifying assets (C:\\Users\\Alex\\AppData\\Roaming\\Stellar\\assets) --accessToken abc123');
      if (name === 'failed') {
        log('[fixture] java.net.UnknownHostException: resources.download.minecraft.net');
        onEvent({ type: 'error', message: 'Could not reach the Minecraft download server. Check your connection, then retry.' });
      }
    },
  };
}
