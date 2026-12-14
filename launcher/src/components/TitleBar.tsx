import { StellarMark } from './Icons';

export function TitleBar({ backendKind, fixture }: { backendKind: 'tauri' | 'preview'; fixture: string | null }) {
  const isNative = backendKind === 'tauri';
  const control = async (action: 'minimize' | 'toggleMaximize' | 'close') => {
    const { getCurrentWindow } = await import('@tauri-apps/api/window');
    await getCurrentWindow()[action]();
  };
  return (
    <header className="titlebar" data-tauri-drag-region>
      <StellarMark size={16} orbit={false} />
      <span className="title" data-tauri-drag-region>Stellar Client</span>
      {!isNative && <span className="chip warn" title="Running in a browser without the desktop backend">Browser preview</span>}
      {fixture && <span className="chip warn" title="Development fixture data, not real">Dev fixture: {fixture}</span>}
      <span className="spacer" data-tauri-drag-region />
      {isNative && (
        <div className="winctl">
          <button aria-label="Minimize" onClick={() => control('minimize')}>&#xE921;</button>
          <button aria-label="Maximize" onClick={() => control('toggleMaximize')}>&#xE922;</button>
          <button aria-label="Close" className="close" onClick={() => control('close')}>&#xE8BB;</button>
        </div>
      )}
    </header>
  );
}
