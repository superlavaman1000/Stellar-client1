import { useEffect, useMemo, useState } from 'react';
import { createBackend } from './backend';
import type { Account } from './backend/types';
import { Rail, type Route } from './components/Rail';
import { TitleBar } from './components/TitleBar';
import { Home } from './pages/Home';
import { Planned } from './pages/Planned';

const PLANNED: Record<Exclude<Route, 'home'>, [string, string]> = {
  instances: ['Instances', 'Create, clone, back up and restore isolated instances from PvP, Builder, Survival and Low-end presets.'],
  mods: ['Mods', 'Built-in modules and external JARs for the active instance, with compatibility and dependency previews.'],
  servers: ['Servers', 'Favorites and recent servers with latency, version compatibility and the last profile used.'],
  friends: ['Friends', 'Requests, presence, parties and Join Friend for explicitly shared destinations.'],
  wardrobe: ['Wardrobe', 'Original cosmetics with a rotatable preview. No gameplay advantages.'],
  gallery: ['Gallery', 'Screenshots with thumbnails, favorites and confirmed delete.'],
  settings: ['Settings', 'Account, Java runtime, memory, directories, appearance, privacy, accessibility and updates.'],
};

export function App() {
  const backend = useMemo(createBackend, []);
  const [route, setRoute] = useState<Route>('home');
  const [account, setAccount] = useState<Account | null>(null);
  const [toast, setToast] = useState<string | null>(null);

  useEffect(() => {
    backend.getAccount().then(setAccount);
  }, [backend]);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 5000);
    return () => clearTimeout(t);
  }, [toast]);

  return (
    <div className="app">
      <TitleBar backendKind={backend.kind} fixture={backend.fixture} />
      <div className="body">
        <Rail route={route} onNavigate={setRoute} accountName={account?.name ?? null} />
        <main className="main">
          {route === 'home' ? (
            <Home backend={backend} account={account} onAccount={setAccount} notify={setToast} />
          ) : (
            <Planned title={PLANNED[route][0]} detail={PLANNED[route][1]} />
          )}
        </main>
      </div>
      {toast && <div className="toast" role="status">{toast}</div>}
    </div>
  );
}
