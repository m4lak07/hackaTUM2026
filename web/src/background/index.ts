// Page background: plum base, drifting pink-tinted gradient blobs, faint pink fluid wisps on top.
// Reduced motion: only the static CSS gradient. No WebGL: blobs without the fluid.
import { addGrain, startBlobs } from "./blobs";
import { startFluid } from "./fluid";
import { PINK } from "./palette";

export function startBackground() {
  const root = document.createElement("div");
  root.className = "bg";
  root.setAttribute("aria-hidden", "true");
  document.body.prepend(root);
  addGrain(root);

  const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)");
  if (reduceMotion.matches) return;

  const stopBlobs = startBlobs(root);

  const canvas = document.createElement("canvas");
  canvas.className = "bg-fluid";
  root.insertBefore(canvas, root.querySelector(".bg-grain"));
  let stopFluid: (() => void) | null = null;
  try {
    stopFluid = startFluid(canvas, { color: PINK.map((v) => v / 255) as [number, number, number] });
  } catch {
    stopFluid = null;
  }
  if (!stopFluid) canvas.remove();
  else requestAnimationFrame(() => canvas.classList.add("visible"));

  // If the visitor turns on reduced motion while the page is open, settle to the static gradient.
  reduceMotion.addEventListener("change", (e) => {
    if (!e.matches) return;
    stopBlobs();
    stopFluid?.();
    canvas.remove();
  });
}
