import { useEffect, useMemo, useRef, useState } from 'react';
import type { Account, LauncherBackend, LogLine, PracticeSummary, RecentServer } from '../backend/types';
import { HeroArt } from '../components/HeroArt';
import { IconAlert, IconChevron, IconDownload, IconLog, IconPlay, StellarMark } from '../components/Icons';
import { RELEASE_NOTES } from '../content/releaseNotes';
import {
  canCancel, formatBytes, isBusy, launchReducer, STAGE_LABEL, type LaunchEvent, type LaunchState,
} from '../lib/launchState';
import { lastPlayedLabel, summarize, type InstanceManifest } from '../lib/manifest';
import { redact } from '../lib/redact';

interface Props {
  backend: LauncherBackend;
  account: Account | null;
  onAccount: (a: Account) => void;
  notify: (msg: string) => void;
}

export function Home({ backend, account, onAccount, notify }: Props) {
  const [instances, setInstances] = useState<InstanceManifest[] | null>(null);
  const [activeId, setActiveId] = useState<string | null>(null);
  const [servers, setServers] = useState<RecentServer[]>([]);
  const [practice, setPractice] = useState<PracticeSummary | null>(null);
  const [launch, setLaunch] = useState<LaunchState>({ kind: 'idle' });
  const [logs, setLogs] = useState<LogLine[]>([]);
  const [logOpen, setLogOpen] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const launchRef = useRef(launch);
  launchRef.current = launch;

  useEffect(() => {
    let live = true;
    Promise.all([backend.listInstances(), backend.recentServers(), backend.lastPractice()]).then(([inst, srv, prac]) => {
      if (!live) return;
      setInstances(inst);
      setActiveId((cur) => cur ?? inst[0]?.id ?? null);
      setServers(srv.slice(0, 3));
      setPractice(prac);
    });
    return () => {
      live = false;
    };
  }, [backend, account]);

  const active = instances?.find((i) => i.id === activeId) ?? null;
  const dispatch = (e: LaunchEvent) => setLaunch((s) => launchReducer(s, e));

  // DEV fixtures only: `&autolaunch=1&log=1` start the fixture launch so its states can be screenshotted.
  useEffect(() => {
    if (!import.meta.env.DEV || !backend.fixture || !active) return;
    const q = new URLSearchParams(window.location.search);
    if (q.get('autolaunch')) void startLaunch();
    if (q.get('log')) setLogOpen(true);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [active?.id]);

  const startLaunch = async () => {
    if (!active || isBusy(launchRef.current)) return; // duplicate launches are ignored
    setLogs([]);
    try {
      await backend.launch(active.id, dispatch, (l) => setLogs((prev) => [...prev.slice(-1999), l]));
    } catch (err) {
      dispatch({ type: 'error', message: err instanceof Error ? err.message : String(err) });
      notify(err instanceof Error ? err.message : String(err));
    }
  };

  const signIn = async () => {
    try {
      onAccount(await backend.signIn());
    } catch (err) {
      notify(err instanceof Error ? err.message : String(err));
    }
  };

  const createFirst = async () => {
    try {
      const inst = await backend.createInstance('pvp', 'Crystal PvP');
      setInstances((prev) => [...(prev ?? []), inst]);
      setActiveId(inst.id);
    } catch (err) {
      notify(err instanceof Error ? err.message : String(err));
    }
  };

  const report = useMemo(
    () => redact([
      `Stellar Client launcher report`,
      launch.kind === 'failed' ? `Failed at: ${STAGE_LABEL[launch.stage]} - ${launch.message}` : `State: ${launch.kind}`,
      active ? `Instance: ${summarize(active)}` : 'Instance: none',
      '',
      ...logs.map((l) => `${l.at} ${l.text}`),
    ].join('\n')),
    [launch, logs, active],
  );

  const copyReport = async () => {
    try {
      await navigator.clipboard.writeText(report);
      notify('Redacted report copied.');
    } catch {
      notify('Clipboard unavailable. Open the log to copy it manually.');
    }
  };

  // Primary action, always in the same place --------------------------------------------------
  let primary: JSX.Element;
  if (!account) {
    primary = <button className="btn primary launch" onClick={signIn}>Sign in with Microsoft</button>;
  } else if (instances && instances.length === 0) {
    primary = <button className="btn primary launch" onClick={createFirst}>Create your first instance</button>;
  } else if (launch.kind === 'failed') {
    primary = <button className="btn primary launch" onClick={startLaunch}><IconPlay />Retry</button>;
  } else if (launch.kind === 'launching') {
    primary = <button className="btn primary launch" disabled aria-busy>Launching...</button>;
  } else if (launch.kind === 'running') {
    primary = <button className="btn primary launch" disabled>Running</button>;
  } else {
    primary = <button className="btn primary launch" onClick={startLaunch} disabled={!active}><IconPlay />Launch</button>;
  }

  return (
    <>
      <div className="page-header">
        <h1 className="page-title">Home</h1>
        <div className="header-status">
          <span><IconDownload width={16} height={16} />{launch.kind === 'launching' && launch.bytesTotal
            ? `${formatBytes(launch.bytesDone)} of ${formatBytes(launch.bytesTotal)}` : 'No downloads'}</span>
          {import.meta.env.DEV && <span title="Social service not built yet">Friends: not connected</span>}
        </div>
      </div>

      <section className="hero" aria-label="Active instance">
        <HeroArt />
        <div className="hero-content">
          <div className="eyebrow"><StellarMark size={14} orbit={false} />ACTIVE INSTANCE</div>
          {active ? (
            <>
              <div className="hero-name" title={active.name}>{active.name}</div>
              <div className="hero-meta num">{summarize(active)}</div>
            </>
          ) : (
            <>
              <div className="hero-name">{account ? 'No instance yet' : 'Welcome to Stellar'}</div>
              <div className="hero-meta">
                {account ? 'Create an isolated Fabric 1.21.1 instance to get started.' : 'Sign in with the Microsoft account that owns Minecraft: Java Edition.'}
              </div>
            </>
          )}
          {launch.kind === 'failed' && (
            <div className="hero-note error" role="alert">
              <IconAlert width={14} height={14} style={{ verticalAlign: -2, marginRight: 6 }} />
              {STAGE_LABEL[launch.stage]} failed. {launch.message}
            </div>
          )}

          <div className="hero-actions">
            {primary}
            <div className="selector">
              <button className="btn square" aria-label="Choose instance" aria-haspopup="listbox" aria-expanded={menuOpen}
                disabled={!account || isBusy(launch)} onClick={() => setMenuOpen((o) => !o)}>
                <IconChevron />
              </button>
              {menuOpen && (
                <div className="menu" role="listbox" aria-label="Instances">
                  {(instances ?? []).map((i) => (
                    <button key={i.id} role="option" aria-selected={i.id === activeId}
                      onClick={() => { setActiveId(i.id); setMenuOpen(false); }}>
                      <span className="name">{i.name}</span>
                      <span className="sub">{i.minecraft} · Fabric · {lastPlayedLabel(i.lastPlayedAt)}</span>
                    </button>
                  ))}
                  <button className="new" onClick={() => { setMenuOpen(false); void createFirst(); }}>+ New instance</button>
                </div>
              )}
            </div>
            {launch.kind === 'failed' ? (
              <>
                <button className="btn quiet" onClick={() => setLogOpen(true)}><IconLog />View log</button>
                <button className="btn quiet" onClick={copyReport}>Copy redacted report</button>
              </>
            ) : (
              <button className="btn quiet" disabled={!active || isBusy(launch)}>Edit instance</button>
            )}
          </div>
        </div>

        {launch.kind === 'launching' && (
          <div className="progress" aria-live="polite">
            <div className="progress-row"><span>{STAGE_LABEL[launch.stage]}</span>
              <span className="num">{launch.bytesTotal ? `${formatBytes(launch.bytesDone)} / ${formatBytes(launch.bytesTotal)}` : ''}</span>
            </div>
            <div className={'bar' + (launch.bytesTotal ? '' : ' indeterminate')}>
              <div style={launch.bytesTotal ? { width: `${Math.min(100, (100 * launch.bytesDone) / launch.bytesTotal)}%` } : undefined} />
            </div>
            <div style={{ display: 'flex', gap: 8, justifyContent: 'flex-end' }}>
              <button className="btn quiet" onClick={() => setLogOpen(true)}><IconLog />Logs</button>
              <button className="btn" disabled={!canCancel(launch)} title={canCancel(launch) ? undefined : 'The game is starting and can no longer be cancelled safely'}
                onClick={async () => { await backend.cancelLaunch(); dispatch({ type: 'cancel' }); }}>Cancel</button>
            </div>
          </div>
        )}
      </section>

      <div className="home-grid">
        <section className="card" aria-labelledby="recent-servers">
          <h2 id="recent-servers">Recent servers</h2>
          {servers.length === 0 ? (
            <div className="empty">
              <p>Servers you join appear here with their latency.</p>
              <button className="btn" disabled title="Servers page is planned">Add a server</button>
            </div>
          ) : (
            servers.map((s) => (
              <div key={s.name} className="server-row">
                <span>{s.name}</span>
                <span className="num">{s.latencyMs === null ? 'Unavailable' : `${s.latencyMs} ms`}</span>
                <button className="btn">Join</button>
              </div>
            ))
          )}
        </section>
        <section className="card" aria-labelledby="practice">
          <h2 id="practice">Last practice</h2>
          {practice ? (
            <div className="num">{Math.round(practice.durationSec / 60)} min · best combo {practice.bestCombo ?? '-'}</div>
          ) : (
            <div className="empty">
              <p>Practice sessions record time, CPS and best combo in game.</p>
              <button className="btn" disabled title="Practice sessions arrive in the competitive release">Start a practice session</button>
            </div>
          )}
        </section>
      </div>

      <section className="card notes" aria-labelledby="notes">
        <h2 id="notes">Release notes</h2>
        {RELEASE_NOTES.map((n) => (
          <div key={n.version}>
            <div className="ver">{n.version} · {n.date}</div>
            <ul>{n.items.map((i) => <li key={i}>{i}</li>)}</ul>
          </div>
        ))}
      </section>

      {logOpen && (
        <section className="drawer" aria-label="Launch log">
          <header>
            <h2>Launch log</h2>
            <button className="btn quiet" onClick={copyReport}>Copy redacted report</button>
            <button className="btn" onClick={() => setLogOpen(false)}>Close</button>
          </header>
          <pre>{logs.length ? logs.map((l) => `${l.at}  ${redact(l.text)}`).join('\n') : 'No log output yet.'}</pre>
        </section>
      )}
    </>
  );
}
