/**
 * Launch flow as a pure state machine, shared by the UI and tests.
 * sign-in -> verify ownership -> select instance -> resolve dependencies -> verify files -> start -> running.
 */
export const STAGES = ['auth', 'ownership', 'instance', 'resolve', 'verify', 'start'] as const;
export type Stage = (typeof STAGES)[number];

export const STAGE_LABEL: Record<Stage, string> = {
  auth: 'Signing in',
  ownership: 'Checking Java Edition ownership',
  instance: 'Preparing instance',
  resolve: 'Resolving dependencies',
  verify: 'Verifying files',
  start: 'Starting game',
};

/** Stages where stopping cannot leave the instance half-written. */
export const CANCELLABLE: ReadonlySet<Stage> = new Set(['auth', 'ownership', 'instance', 'resolve', 'verify']);

export type LaunchState =
  | { kind: 'idle' }
  | { kind: 'launching'; instanceId: string; stage: Stage; bytesDone: number; bytesTotal: number | null }
  | { kind: 'running'; instanceId: string; pid: number | null }
  | { kind: 'cancelled'; instanceId: string }
  | { kind: 'failed'; instanceId: string; stage: Stage; message: string };

export type LaunchEvent =
  | { type: 'request'; instanceId: string }
  | { type: 'stage'; stage: Stage }
  | { type: 'progress'; bytesDone: number; bytesTotal: number | null }
  | { type: 'started'; pid: number | null }
  | { type: 'exited' }
  | { type: 'error'; message: string }
  | { type: 'cancel' }
  | { type: 'dismiss' };

export function isBusy(s: LaunchState): boolean {
  return s.kind === 'launching' || s.kind === 'running';
}

export function canCancel(s: LaunchState): boolean {
  return s.kind === 'launching' && CANCELLABLE.has(s.stage);
}

export function launchReducer(state: LaunchState, ev: LaunchEvent): LaunchState {
  switch (ev.type) {
    case 'request':
      // Duplicate launches are ignored while a launch or game is in progress.
      if (isBusy(state)) return state;
      return { kind: 'launching', instanceId: ev.instanceId, stage: 'auth', bytesDone: 0, bytesTotal: null };
    case 'stage':
      if (state.kind !== 'launching') return state;
      if (STAGES.indexOf(ev.stage) < STAGES.indexOf(state.stage)) return state; // never go backwards
      return { ...state, stage: ev.stage, bytesDone: 0, bytesTotal: null };
    case 'progress':
      if (state.kind !== 'launching') return state;
      return { ...state, bytesDone: Math.max(0, ev.bytesDone), bytesTotal: ev.bytesTotal };
    case 'started':
      if (state.kind !== 'launching') return state;
      return { kind: 'running', instanceId: state.instanceId, pid: ev.pid };
    case 'exited':
      return state.kind === 'running' ? { kind: 'idle' } : state;
    case 'error':
      if (state.kind === 'launching') {
        return { kind: 'failed', instanceId: state.instanceId, stage: state.stage, message: ev.message };
      }
      if (state.kind === 'running') {
        return { kind: 'failed', instanceId: state.instanceId, stage: 'start', message: ev.message };
      }
      return state;
    case 'cancel':
      if (!canCancel(state) || state.kind !== 'launching') return state;
      return { kind: 'cancelled', instanceId: state.instanceId };
    case 'dismiss':
      return state.kind === 'failed' || state.kind === 'cancelled' ? { kind: 'idle' } : state;
  }
}

export function formatBytes(n: number): string {
  if (n < 1024) return `${n} B`;
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`;
  if (n < 1024 * 1024 * 1024) return `${(n / 1024 / 1024).toFixed(1)} MB`;
  return `${(n / 1024 / 1024 / 1024).toFixed(2)} GB`;
}
