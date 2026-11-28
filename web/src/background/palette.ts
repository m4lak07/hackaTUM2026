// The only two colours of the background; everything else is a mix of these.
export const PINK: [number, number, number] = [245, 215, 227]; // #F5D7E3
export const PLUM: [number, number, number] = [86, 4, 80]; // #560450
/** A deep shade of the plum, used as the dark page base. */
export const DEEP: [number, number, number] = [26, 1, 24]; // #1A0118

/** A tint between pink (t = 0) and plum (t = 1). */
export function mix(t: number): [number, number, number] {
  return [0, 1, 2].map((i) => Math.round(PINK[i] + (PLUM[i] - PINK[i]) * t)) as [number, number, number];
}

export function rgba(c: [number, number, number], a: number): string {
  return `rgba(${c[0]}, ${c[1]}, ${c[2]}, ${a})`;
}
