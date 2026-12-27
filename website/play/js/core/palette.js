export const XColors = Object.freeze({
  bg: '#121214',
  bgDeep: '#0A0A0D',
  drawer: '#151518',
  surface: '#1A1A1E',
  raised: '#222227',
  border: '#2C2C33',
  borderHover: '#52525B',

  accent: '#F38020',
  accentBright: '#FAAD3F',
  accentContainer: '#2B1B0E',

  success: '#22C55E',
  danger: '#EF4444',

  textPrimary: '#F4F4F5',
  textMuted: '#A1A1AA',
  textSubtle: '#71717A',

  neonCyan: '#22D3EE',
  neonGold: '#FBBF24',
  neonViolet: '#A855F7',
  neonEmerald: '#34D399',
  neonRose: '#FB7185',
  neonCobalt: '#60A5FA',
  neonAmber: '#F97316',
});

export function hexToRgba(hex, alpha) {
  const clean = hex.replace('#', '');
  const r = parseInt(clean.slice(0, 2), 16);
  const g = parseInt(clean.slice(2, 4), 16);
  const b = parseInt(clean.slice(4, 6), 16);
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}

export function lerpColor(hexA, hexB, t) {
  const clamped = Math.max(0, Math.min(1, t));
  const a = hexA.replace('#', '');
  const b = hexB.replace('#', '');
  const ar = parseInt(a.slice(0, 2), 16);
  const ag = parseInt(a.slice(2, 4), 16);
  const ab = parseInt(a.slice(4, 6), 16);
  const br = parseInt(b.slice(0, 2), 16);
  const bg = parseInt(b.slice(2, 4), 16);
  const bb = parseInt(b.slice(4, 6), 16);
  const r = Math.round(ar + (br - ar) * clamped);
  const g = Math.round(ag + (bg - ag) * clamped);
  const bl = Math.round(ab + (bb - ab) * clamped);
  return `rgb(${r}, ${g}, ${bl})`;
}

export function drawRoundRectPath(ctx, x, y, w, h, r) {
  const radius = Math.min(r, w * 0.5, h * 0.5);
  ctx.beginPath();
  ctx.roundRect(x, y, w, h, radius);
}
