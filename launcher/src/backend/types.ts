import type { InstanceManifest } from '../lib/manifest';
import type { LaunchEvent } from '../lib/launchState';

export interface Account {
  /** Minecraft profile name. */
  name: string;
  uuid: string;
}

export interface RecentServer {
  name: string;
  /** Hidden until the user chooses to reveal it. */
  address: string;
  /** Measured latency, or null when the last ping failed ("Unavailable"). */
  latencyMs: number | null;
  lastProfile: string | null;
}

export interface PracticeSummary {
  durationSec: number;
  bestCombo: number | null;
  /** CPS samples, one per second, measured in game. */
  cps: number[];
  endedAt: string;
}

export interface LogLine {
  at: string;
  text: string;
}

/**
 * Everything the UI needs from the native side. The Tauri implementation calls Rust commands; the preview
 * implementation runs in a plain browser and has no access to accounts, files or processes.
 */
export interface LauncherBackend {
  readonly kind: 'tauri' | 'preview';
  /** Set when a development fixture is active, so the UI can label it. */
  readonly fixture: string | null;
  getAccount(): Promise<Account | null>;
  signIn(): Promise<Account>;
  listInstances(): Promise<InstanceManifest[]>;
  createInstance(preset: InstanceManifest['preset'], name: string): Promise<InstanceManifest>;
  launch(instanceId: string, onEvent: (e: LaunchEvent) => void, onLog: (l: LogLine) => void): Promise<void>;
  cancelLaunch(): Promise<void>;
  recentServers(): Promise<RecentServer[]>;
  lastPractice(): Promise<PracticeSummary | null>;
}

export class BackendUnavailable extends Error {}
