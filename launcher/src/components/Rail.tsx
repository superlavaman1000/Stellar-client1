import type { ComponentType, SVGProps } from 'react';
import {
  IconFriends, IconGallery, IconHome, IconInstances, IconMods, IconServers, IconSettings, IconWardrobe, StellarMark,
} from './Icons';

export type Route = 'home' | 'instances' | 'mods' | 'servers' | 'friends' | 'wardrobe' | 'gallery' | 'settings';

interface Item {
  id: Route;
  label: string;
  icon: ComponentType<SVGProps<SVGSVGElement>>;
  ready: boolean;
}

const PRIMARY: Item[] = [
  { id: 'home', label: 'Home', icon: IconHome, ready: true },
  { id: 'instances', label: 'Instances', icon: IconInstances, ready: false },
  { id: 'mods', label: 'Mods', icon: IconMods, ready: false },
  { id: 'servers', label: 'Servers', icon: IconServers, ready: false },
];
const SOCIAL: Item[] = [
  { id: 'friends', label: 'Friends', icon: IconFriends, ready: false },
  { id: 'wardrobe', label: 'Wardrobe', icon: IconWardrobe, ready: false },
  { id: 'gallery', label: 'Gallery', icon: IconGallery, ready: false },
];

/** Unfinished routes appear only in development builds, tagged "Planned". */
const visible = (items: Item[]) => items.filter((i) => i.ready || import.meta.env.DEV);

export function Rail({ route, onNavigate, accountName }: { route: Route; onNavigate: (r: Route) => void; accountName: string | null }) {
  const row = (item: Item) => {
    const Icon = item.icon;
    return (
      <button key={item.id} className="rail-item" aria-current={route === item.id ? 'page' : undefined}
        aria-label={item.label} title={item.label} onClick={() => onNavigate(item.id)}>
        <Icon />
        <span className="label">{item.label}</span>
        {!item.ready && <span className="tag">Planned</span>}
      </button>
    );
  };
  const social = visible(SOCIAL);
  return (
    <nav className="rail" aria-label="Main">
      <div className="brand">
        <StellarMark size={28} />
        <span className="wordmark">Stellar</span>
      </div>
      <div className="rail-group">{visible(PRIMARY).map(row)}</div>
      {social.length > 0 && <div className="rail-divider" role="separator" />}
      <div className="rail-group">{social.map(row)}</div>
      <div className="rail-bottom">
        {visible([{ id: 'settings', label: 'Settings', icon: IconSettings, ready: false }]).map(row)}
        <button className="rail-item" aria-label={accountName ? `Account: ${accountName}` : 'Account: signed out'}
          title={accountName ?? 'Signed out'}>
          <span className="head" aria-hidden>
            <svg width="16" height="16" viewBox="0 0 8 8" shapeRendering="crispEdges">
              <rect width="8" height="8" fill={accountName ? '#7A5A43' : '#2B354B'} />
              {accountName && <><rect y="3" width="8" height="5" fill="#C9A27E" /><rect x="1" y="4" width="2" height="1" fill="#F4F7FF" /><rect x="5" y="4" width="2" height="1" fill="#F4F7FF" /></>}
            </svg>
          </span>
          <span className="label">{accountName ?? 'Signed out'}</span>
        </button>
      </div>
    </nav>
  );
}
