/**
 * Original Stellar hero: a basalt duel arena floating above clouds at night, two distant blocky players on
 * the right and a pale eclipsed moon over the far tower. Drawn as flat voxel shapes so it doubles as the
 * local SVG fallback. Horizon at 62% of the height; the left 55% fades into opaque ink for text.
 */
const W = 1008;
const H = 304;
const HORIZON = Math.round(H * 0.62); // 188

// Deterministic star field (no randomness at runtime, so screenshots are stable).
function stars(): Array<[number, number, number, number]> {
  const out: Array<[number, number, number, number]> = [];
  let seed = 7;
  const rnd = () => {
    seed = (seed * 16807) % 2147483647;
    return seed / 2147483647;
  };
  for (let i = 0; i < 70; i++) {
    const x = Math.round(380 + rnd() * (W - 390));
    const y = Math.round(8 + rnd() * (HORIZON - 70));
    const s = rnd() > 0.85 ? 3 : 2;
    out.push([x, y, s, 0.35 + rnd() * 0.6]);
  }
  return out;
}
const STARS = stars();

/** Stepped cloud bank: a row of blocks whose heights follow a gentle wave. */
function cloudBank(y: number, block: number, amp: number, phase: number, color: string, from = 300) {
  const rects = [];
  for (let x = from; x < W; x += block) {
    const h = Math.round((Math.sin((x + phase) / 70) * 0.5 + 0.5) * amp + block);
    rects.push(<rect key={x} x={x} y={y - h} width={block} height={H - y + h} fill={color} />);
  }
  return rects;
}

export function HeroArt() {
  const arenaX = 560;
  const arenaW = 300;
  const top = 196;
  return (
    <svg className="hero-art" viewBox={`0 0 ${W} ${H}`} preserveAspectRatio="xMidYMid slice" role="img"
      aria-label="Night sky over a floating basalt duel arena">
      <defs>
        <linearGradient id="sky" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#0A0E1C" />
          <stop offset="0.62" stopColor="#1B1F3E" />
          <stop offset="1" stopColor="#141A30" />
        </linearGradient>
        <radialGradient id="glow" cx="0.78" cy="0.62" r="0.45">
          <stop offset="0" stopColor="#B6A4FF" stopOpacity="0.22" />
          <stop offset="1" stopColor="#B6A4FF" stopOpacity="0" />
        </radialGradient>
        <linearGradient id="fade" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0" stopColor="#090C14" stopOpacity="1" />
          <stop offset="0.3" stopColor="#090C14" stopOpacity="0.96" />
          <stop offset="0.55" stopColor="#090C14" stopOpacity="0" />
        </linearGradient>
      </defs>

      <rect width={W} height={H} fill="url(#sky)" />
      <rect width={W} height={H} fill="url(#glow)" />
      {STARS.map(([x, y, s, o], i) => (
        <rect key={i} x={x} y={y} width={s} height={s} fill="#F4F7FF" opacity={o} />
      ))}

      {/* Eclipsed moon above the far tower */}
      <circle cx={824} cy={58} r={30} fill="#E8E4F8" />
      <circle cx={834} cy={52} r={28} fill="#11152B" />
      <circle cx={824} cy={58} r={31} fill="none" stroke="#B6A4FF" strokeOpacity="0.35" strokeWidth="2" />

      {/* Distant cloud layer at the horizon */}
      {cloudBank(HORIZON + 6, 12, 10, 0, '#232A4A')}

      {/* Far tower */}
      <g fill="#171C30">
        <rect x={812} y={96} width={24} height={HORIZON - 90} />
        <rect x={806} y={90} width={36} height={10} />
        <rect x={806} y={84} width={8} height={6} />
        <rect x={820} y={84} width={8} height={6} />
        <rect x={834} y={84} width={8} height={6} />
      </g>
      <rect x={821} y={112} width={6} height={8} fill="#6BE4F5" opacity="0.5" />

      {/* Floating arena: flat basalt top with an inverted stepped underside */}
      <g>
        <rect x={arenaX} y={top} width={arenaW} height={10} fill="#3A4159" />
        <rect x={arenaX} y={top} width={arenaW} height={3} fill="#4A526C" />
        {[0, 1, 2, 3, 4, 5].map((i) => {
          const inset = 18 + i * 22;
          return (
            <rect key={i} x={arenaX + inset} y={top + 10 + i * 10} width={arenaW - inset * 2} height={10}
              fill={i % 2 ? '#262C40' : '#2C3349'} />
          );
        })}
        {/* Basalt column grooves */}
        {Array.from({ length: 15 }, (_, i) => (
          <rect key={i} x={arenaX + 10 + i * 20} y={top + 3} width={2} height={7} fill="#2B3147" />
        ))}
        {/* Corner pillars */}
        <rect x={arenaX + 4} y={top - 26} width={10} height={26} fill="#30374E" />
        <rect x={arenaX + arenaW - 14} y={top - 26} width={10} height={26} fill="#30374E" />
        <rect x={arenaX + 4} y={top - 30} width={10} height={4} fill="#B6A4FF" opacity="0.8" />
        <rect x={arenaX + arenaW - 14} y={top - 30} width={10} height={4} fill="#B6A4FF" opacity="0.8" />
      </g>

      {/* Two distant blocky players facing each other on the right of the arena */}
      <g transform={`translate(${arenaX + 176} ${top - 30})`}>
        <rect x={2} y={0} width={8} height={8} fill="#C9B9A0" />
        <rect x={0} y={8} width={12} height={12} fill="#5B6FC4" />
        <rect x={1} y={20} width={4} height={10} fill="#2D3557" />
        <rect x={7} y={20} width={4} height={10} fill="#2D3557" />
        <rect x={12} y={10} width={10} height={2} fill="#6BE4F5" />
      </g>
      <g transform={`translate(${arenaX + 230} ${top - 30})`}>
        <rect x={2} y={0} width={8} height={8} fill="#B79A86" />
        <rect x={0} y={8} width={12} height={12} fill="#9C4E66" />
        <rect x={1} y={20} width={4} height={10} fill="#3A2B3F" />
        <rect x={7} y={20} width={4} height={10} fill="#3A2B3F" />
        <rect x={-6} y={9} width={5} height={9} fill="#8C93A8" />
      </g>

      {/* Near cloud sea below the arena */}
      {cloudBank(262, 16, 16, 40, '#1F2644', 260)}
      {cloudBank(286, 20, 12, 120, '#262E50', 200)}

      <rect width={W} height={H} fill="url(#fade)" />
    </svg>
  );
}
