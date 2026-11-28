// Base background layer: a few very large, soft colour blobs that wander slowly and ease gently
// towards the cursor. Written for Veila; only pink/plum tints from palette.ts.
import { PINK, PLUM, mix, rgba } from "./palette";

interface Blob {
  el: HTMLDivElement;
  /** home position as a fraction of the viewport */
  homeX: number;
  homeY: number;
  /** size as a fraction of the larger viewport side */
  size: number;
  /** how far the blob leans towards the cursor (0..1) */
  follow: number;
  /** wander periods in seconds and phases */
  periodX: number;
  periodY: number;
  phase: number;
  /** current eased position in px */
  x: number;
  y: number;
}

// Plum glows drifting over the deep base. t is the share of plum (1 = plum, 0 = pink).
const BLOB_DEFS = [
  { t: 1, alpha: 0.75, homeX: 0.18, homeY: 0.22, size: 0.95, follow: 0.1, periodX: 61, periodY: 47 },
  { t: 0.86, alpha: 0.45, homeX: 0.82, homeY: 0.3, size: 0.85, follow: 0.06, periodX: 53, periodY: 71 },
  { t: 1, alpha: 0.6, homeX: 0.7, homeY: 0.85, size: 1.05, follow: 0.14, periodX: 67, periodY: 43 },
  { t: 0.92, alpha: 0.4, homeX: 0.3, homeY: 0.78, size: 0.8, follow: 0.08, periodX: 44, periodY: 58 },
];

/** Soft round gradient with many stops so the falloff has no visible edge. */
function softCircle(color: [number, number, number], alpha: number): string {
  const stops = [0, 0.12, 0.25, 0.38, 0.5, 0.6, 0.68, 0.71].map((p) => {
    const falloff = Math.pow(Math.max(0, 1 - p / 0.71), 2) * (3 - 2 * Math.max(0, 1 - p / 0.71)) ; // smoothstep
    return `${rgba(color, +(alpha * falloff).toFixed(3))} ${Math.round(p * 100)}%`;
  });
  return `radial-gradient(circle at center, ${stops.join(", ")})`;
}

/** Tiny tiled pink/plum noise, generated here, that hides gradient banding. */
function noiseDataUrl(): string {
  const size = 96;
  const c = document.createElement("canvas");
  c.width = c.height = size;
  const ctx = c.getContext("2d");
  if (!ctx) return "";
  const img = ctx.createImageData(size, size);
  for (let i = 0; i < img.data.length; i += 4) {
    const plum = Math.random() < 0.5;
    const col = plum ? PLUM : PINK;
    img.data[i] = col[0];
    img.data[i + 1] = col[1];
    img.data[i + 2] = col[2];
    img.data[i + 3] = Math.round(Math.random() * 255);
  }
  ctx.putImageData(img, 0, 0);
  return c.toDataURL();
}

/** Adds the noise overlay (also used by the static fallback). */
export function addGrain(root: HTMLElement) {
  const url = noiseDataUrl();
  if (!url) return;
  const grain = document.createElement("div");
  grain.className = "bg-grain";
  grain.style.backgroundImage = `url(${url})`;
  root.append(grain);
}

/** Starts the drifting blobs inside root. Returns a stop function. */
export function startBlobs(root: HTMLElement): () => void {
  const layer = document.createElement("div");
  layer.className = "bg-blobs";
  root.prepend(layer);

  const blobs: Blob[] = BLOB_DEFS.map((d, i) => {
    const el = document.createElement("div");
    el.className = "bg-blob";
    el.style.background = softCircle(mix(d.t), d.alpha);
    layer.append(el);
    return { el, homeX: d.homeX, homeY: d.homeY, size: d.size, follow: d.follow,
      periodX: d.periodX, periodY: d.periodY, phase: i * 1.7, x: NaN, y: NaN };
  });

  let width = window.innerWidth;
  let height = window.innerHeight;
  function layout() {
    width = window.innerWidth;
    height = window.innerHeight;
    const side = Math.max(width, height);
    for (const b of blobs) {
      const px = Math.round(b.size * side);
      b.el.style.width = b.el.style.height = `${px}px`;
      b.el.style.marginLeft = b.el.style.marginTop = `${-px / 2}px`;
    }
  }
  layout();

  // cursor, eased so the blobs never jump
  let cursorX = width / 2;
  let cursorY = height / 2;
  let targetCursorX = cursorX;
  let targetCursorY = cursorY;
  function onPointerMove(e: PointerEvent) {
    targetCursorX = e.clientX;
    targetCursorY = e.clientY;
  }

  let frame = 0;
  let last = performance.now();
  function tick(now: number) {
    const dt = Math.min((now - last) / 1000, 0.1);
    last = now;
    const time = now / 1000;
    const ease = 1 - Math.exp(-dt * 0.6); // very slow approach
    cursorX += (targetCursorX - cursorX) * ease;
    cursorY += (targetCursorY - cursorY) * ease;

    for (const b of blobs) {
      const wanderX = Math.sin((time / b.periodX) * Math.PI * 2 + b.phase) * 0.09 * width;
      const wanderY = Math.cos((time / b.periodY) * Math.PI * 2 + b.phase * 0.7) * 0.08 * height;
      const homeX = b.homeX * width;
      const homeY = b.homeY * height;
      const tx = homeX + wanderX + (cursorX - homeX) * b.follow;
      const ty = homeY + wanderY + (cursorY - homeY) * b.follow;
      if (Number.isNaN(b.x)) { b.x = tx; b.y = ty; }
      b.x += (tx - b.x) * ease;
      b.y += (ty - b.y) * ease;
      b.el.style.transform = `translate3d(${b.x.toFixed(1)}px, ${b.y.toFixed(1)}px, 0)`;
    }
    frame = requestAnimationFrame(tick);
  }

  function onVisibility() {
    if (document.hidden) {
      cancelAnimationFrame(frame);
      frame = 0;
    } else if (!frame) {
      last = performance.now();
      frame = requestAnimationFrame(tick);
    }
  }

  window.addEventListener("pointermove", onPointerMove, { passive: true });
  window.addEventListener("resize", layout);
  document.addEventListener("visibilitychange", onVisibility);
  frame = requestAnimationFrame(tick);

  return () => {
    cancelAnimationFrame(frame);
    window.removeEventListener("pointermove", onPointerMove);
    window.removeEventListener("resize", layout);
    document.removeEventListener("visibilitychange", onVisibility);
    layer.remove();
  };
}
