/** Mirrors shared/schemas/instance-manifest.schema.json (schemaVersion 1). */
export interface InstanceManifest {
  schemaVersion: 1;
  id: string;
  name: string;
  preset: 'pvp' | 'builder' | 'survival' | 'low-end' | 'custom';
  minecraft: string;
  loader: { type: 'fabric'; version: string };
  java?: { major?: number; path?: string | null };
  memoryMb?: number;
  mods: Array<{ id: string; name?: string; version: string; source: 'builtin' | 'modrinth' | 'local'; enabled: boolean }>;
  createdAt?: string;
  lastPlayedAt?: string | null;
}

const LOADER_NAMES: Record<InstanceManifest['loader']['type'], string> = { fabric: 'Fabric' };

/** "1.21.1 · Fabric · 12 mods", counted from enabled mods in the manifest, never estimated. */
export function summarize(m: InstanceManifest): string {
  const count = m.mods.filter((mod) => mod.enabled).length;
  return `${m.minecraft} · ${LOADER_NAMES[m.loader.type]} · ${count} ${count === 1 ? 'mod' : 'mods'}`;
}

export function lastPlayedLabel(iso: string | null | undefined, now: Date = new Date()): string {
  if (!iso) return 'Never played';
  const then = new Date(iso);
  if (Number.isNaN(then.getTime())) return 'Never played';
  const mins = Math.floor((now.getTime() - then.getTime()) / 60000);
  if (mins < 1) return 'Just now';
  if (mins < 60) return `${mins} min ago`;
  const hours = Math.floor(mins / 60);
  if (hours < 24) return `${hours} h ago`;
  const days = Math.floor(hours / 24);
  if (days < 30) return `${days} d ago`;
  return then.toLocaleDateString();
}
