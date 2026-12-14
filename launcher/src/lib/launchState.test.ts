import { describe, expect, it } from 'vitest';
import { canCancel, formatBytes, launchReducer, type LaunchState } from './launchState';

const idle: LaunchState = { kind: 'idle' };
const run = (events: Parameters<typeof launchReducer>[1][], from: LaunchState = idle) => events.reduce(launchReducer, from);

describe('launchReducer', () => {
  it('walks the happy path to running and back to idle', () => {
    let s = run([{ type: 'request', instanceId: 'pvp' }, { type: 'stage', stage: 'resolve' }]);
    expect(s).toMatchObject({ kind: 'launching', stage: 'resolve' });
    s = run([{ type: 'stage', stage: 'start' }, { type: 'started', pid: 42 }], s);
    expect(s).toEqual({ kind: 'running', instanceId: 'pvp', pid: 42 });
    expect(launchReducer(s, { type: 'exited' })).toEqual(idle);
  });

  it('ignores a second launch request while launching or running', () => {
    const launching = run([{ type: 'request', instanceId: 'pvp' }]);
    expect(launchReducer(launching, { type: 'request', instanceId: 'other' })).toBe(launching);
    const running = run([{ type: 'started', pid: 1 }], launching);
    expect(launchReducer(running, { type: 'request', instanceId: 'other' })).toBe(running);
  });

  it('cancels a download in progress and keeps the instance id', () => {
    const s = run([
      { type: 'request', instanceId: 'pvp' },
      { type: 'stage', stage: 'verify' },
      { type: 'progress', bytesDone: 1000, bytesTotal: 5000 },
    ]);
    expect(canCancel(s)).toBe(true);
    expect(launchReducer(s, { type: 'cancel' })).toEqual({ kind: 'cancelled', instanceId: 'pvp' });
  });

  it('refuses to cancel once the game process is starting', () => {
    const s = run([{ type: 'request', instanceId: 'pvp' }, { type: 'stage', stage: 'start' }]);
    expect(canCancel(s)).toBe(false);
    expect(launchReducer(s, { type: 'cancel' })).toBe(s);
  });

  it('records the failing stage and keeps the instance for retry', () => {
    const s = run([
      { type: 'request', instanceId: 'pvp' },
      { type: 'stage', stage: 'resolve' },
      { type: 'error', message: 'network unreachable' },
    ]);
    expect(s).toEqual({ kind: 'failed', instanceId: 'pvp', stage: 'resolve', message: 'network unreachable' });
    expect(launchReducer(s, { type: 'request', instanceId: 'pvp' })).toMatchObject({ kind: 'launching', stage: 'auth' });
  });

  it('never moves a stage backwards and ignores stray events', () => {
    const s = run([{ type: 'request', instanceId: 'pvp' }, { type: 'stage', stage: 'verify' }]);
    expect(launchReducer(s, { type: 'stage', stage: 'auth' })).toBe(s);
    expect(launchReducer(idle, { type: 'progress', bytesDone: 1, bytesTotal: 2 })).toBe(idle);
    expect(launchReducer(idle, { type: 'started', pid: 1 })).toBe(idle);
  });
});

describe('formatBytes', () => {
  it('uses binary units', () => {
    expect(formatBytes(512)).toBe('512 B');
    expect(formatBytes(1536)).toBe('1.5 KB');
    expect(formatBytes(5 * 1024 * 1024)).toBe('5.0 MB');
  });
});
