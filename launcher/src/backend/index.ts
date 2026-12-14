import { fixtureBackend, previewBackend } from './preview';
import { isTauri, tauriBackend } from './tauri';
import type { LauncherBackend } from './types';

export function createBackend(): LauncherBackend {
  if (isTauri()) return tauriBackend();
  const fixture = new URLSearchParams(window.location.search).get('fixture');
  if (import.meta.env.DEV && fixture) return fixtureBackend(fixture);
  return previewBackend();
}

export type { LauncherBackend } from './types';
