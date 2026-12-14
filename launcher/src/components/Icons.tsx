import type { SVGProps } from 'react';

/** 20px outline icons drawn for Stellar. */
type P = SVGProps<SVGSVGElement>;
const base = (p: P) => ({
  width: 20, height: 20, viewBox: '0 0 20 20', fill: 'none', stroke: 'currentColor',
  strokeWidth: 1.6, strokeLinecap: 'round' as const, strokeLinejoin: 'round' as const, 'aria-hidden': true, ...p,
});

export const IconHome = (p: P) => <svg {...base(p)}><path d="M3 9.5 10 4l7 5.5V16a1 1 0 0 1-1 1h-3.5v-4.5h-5V17H4a1 1 0 0 1-1-1z" /></svg>;
export const IconInstances = (p: P) => <svg {...base(p)}><path d="m10 3 7 3.5-7 3.5-7-3.5z" /><path d="m3 10 7 3.5 7-3.5" /><path d="m3 13.5 7 3.5 7-3.5" /></svg>;
export const IconMods = (p: P) => <svg {...base(p)}><path d="M8 3h4v2.5a1.5 1.5 0 0 0 3 0V3h2v5h-2.5a1.5 1.5 0 0 0 0 3H17v6H3V8h2.5a1.5 1.5 0 0 0 0-3H3V3h5" /></svg>;
export const IconServers = (p: P) => <svg {...base(p)}><rect x="3" y="3.5" width="14" height="5" rx="1.5" /><rect x="3" y="11.5" width="14" height="5" rx="1.5" /><path d="M6 6h.01M6 14h.01" /></svg>;
export const IconFriends = (p: P) => <svg {...base(p)}><circle cx="7.5" cy="7" r="3" /><path d="M2.5 16.5a5 5 0 0 1 10 0" /><path d="M13 4.2a3 3 0 0 1 0 5.6M15 12.2a5 5 0 0 1 2.5 4.3" /></svg>;
export const IconWardrobe = (p: P) => <svg {...base(p)}><path d="M7 3 3.5 5.5 5 9l1.5-.8V17h7V8.2L15 9l1.5-3.5L13 3a3 3 0 0 1-6 0z" /></svg>;
export const IconGallery = (p: P) => <svg {...base(p)}><rect x="3" y="4" width="14" height="12" rx="2" /><circle cx="7.5" cy="8.5" r="1.5" /><path d="m17 13-4-4-7 7" /></svg>;
export const IconSettings = (p: P) => <svg {...base(p)}><circle cx="10" cy="10" r="2.5" /><path d="M10 2.5v2M10 15.5v2M17.5 10h-2M4.5 10h-2M15.3 4.7l-1.4 1.4M6.1 13.9l-1.4 1.4M15.3 15.3l-1.4-1.4M6.1 6.1 4.7 4.7" /></svg>;
export const IconPlay = (p: P) => <svg {...base({ ...p, fill: 'currentColor', stroke: 'none' })}><path d="M6 4.2v11.6a.8.8 0 0 0 1.2.7l9.3-5.8a.8.8 0 0 0 0-1.4L7.2 3.5A.8.8 0 0 0 6 4.2" /></svg>;
export const IconChevron = (p: P) => <svg {...base(p)}><path d="m6 8 4 4 4-4" /></svg>;
export const IconDownload = (p: P) => <svg {...base(p)}><path d="M10 3v9m-4-4 4 4 4-4M4 16h12" /></svg>;
export const IconLog = (p: P) => <svg {...base(p)}><path d="M5 3h7l3 3v11H5z" /><path d="M8 9h4M8 12h4" /></svg>;
export const IconAlert = (p: P) => <svg {...base(p)}><path d="M10 3 2.5 16.5h15z" /><path d="M10 8v4M10 14.5h.01" /></svg>;

/** The Stellar mark: four-point star, long lower point, lavender orbit behind upper left and in front of lower right. */
export function StellarMark({ size = 24, orbit = true }: { size?: number; orbit?: boolean }) {
  const star = 'M12 1.5 13.6 9.4 21 11 13.6 12.6 12 22.5 10.4 12.6 3 11 10.4 9.4z';
  if (!orbit || size < 20) {
    return (
      <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden>
        <path d={star} fill="var(--text)" />
      </svg>
    );
  }
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden>
      <defs>
        <clipPath id="orbit-back"><path d="M0 0H24L0 24z" /></clipPath>
        <clipPath id="orbit-front"><path d="M24 0V24H0z" /></clipPath>
      </defs>
      <ellipse cx="12" cy="12" rx="10.5" ry="4" transform="rotate(-24 12 12)" fill="none" stroke="var(--lavender)" strokeWidth="1.1" clipPath="url(#orbit-back)" />
      <path d={star} fill="var(--text)" />
      <ellipse cx="12" cy="12" rx="10.5" ry="4" transform="rotate(-24 12 12)" fill="none" stroke="var(--lavender)" strokeWidth="1.1" clipPath="url(#orbit-front)" />
    </svg>
  );
}
