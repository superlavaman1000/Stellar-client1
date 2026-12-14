import { invoke } from '@tauri-apps/api/core';
import { listen } from '@tauri-apps/api/event';
import type { InstanceManifest } from '../lib/manifest';
import type { LaunchEvent } from '../lib/launchState';
import type { Account, LauncherBackend, LogLine, PracticeSummary, RecentServer } from './types';

/**
 * Contract with the Rust side (launcher/src-tauri, not yet built: Rust is not installed on the dev machine).
 * Command names here are the API the native code must implement; see docs/LAUNCHER_BACKEND.md.
 */
export function tauriBackend(): LauncherBackend {
  return {
    kind: 'tauri',
    fixture: null,
    getAccount: () => invoke<Account | null>('get_account'),
    signIn: () => invoke<Account>('sign_in'),
    listInstances: () => invoke<InstanceManifest[]>('list_instances'),
    createInstance: (preset, name) => invoke<InstanceManifest>('create_instance', { preset, name }),
    launch: async (instanceId, onEvent, onLog) => {
      const stopEvents = await listen<LaunchEvent>('launch://event', (e) => onEvent(e.payload));
      const stopLogs = await listen<LogLine>('launch://log', (e) => onLog(e.payload));
      try {
        await invoke('launch_instance', { instanceId });
      } finally {
        stopEvents();
        stopLogs();
      }
    },
    cancelLaunch: () => invoke('cancel_launch'),
    recentServers: () => invoke<RecentServer[]>('recent_servers'),
    lastPractice: () => invoke<PracticeSummary | null>('last_practice'),
  };
}

export function isTauri(): boolean {
  return typeof window !== 'undefined' && '__TAURI_INTERNALS__' in window;
}
