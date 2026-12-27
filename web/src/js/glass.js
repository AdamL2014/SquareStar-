// Tekuté sklo: rozmazání a sytost umí každý prohlížeč (glass.css), ohyb světla na okrajích navíc Chrome a Edge.
const SVG = "http://www.w3.org/2000/svg"; let n = 0, defs = null;
const can = typeof navigator !== "undefined" && /Chrome\//.test(navigator.userAgent) && !matchMedia("(prefers-reduced-transparency:reduce)").matches;
function lens(el) {
  const id = "lens" + ++n, f = document.createElementNS(SVG, "filter"); defs ??= (() => { const s = document.createElementNS(SVG, "svg"); s.setAttribute("width", 0); s.setAttribute("height", 0); s.style.position = "absolute"; s.setAttribute("aria-hidden", "true"); document.body.append(s); return s; })(); f.id = id; defs.append(f); let W = 0, H = 0;
  const make = () => {
    const w = Math.round(el.offsetWidth), h = Math.round(el.offsetHeight); if (!w || !h || (w === W && h === H)) return; W = w; H = h; const r = Math.min(h / 2, parseFloat(getComputedStyle(el).borderTopLeftRadius) || 20), e = Math.min(26, h * .3);
    /* mapa posunu: uprostřed neutrální, na okrajích stáčí obraz dovnitř jako čočka */
    const map = `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}"><defs><linearGradient id="a" x1="0" x2="1"><stop offset="0" stop-color="#f00"/><stop offset="1" stop-color="#000"/></linearGradient><linearGradient id="b" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#0f0"/><stop offset="1" stop-color="#000"/></linearGradient><filter id="c" x="-20%" y="-50%" width="140%" height="200%"><feGaussianBlur stdDeviation="${e / 2.4}"/></filter></defs><rect width="${w}" height="${h}" fill="#000"/><rect width="${w}" height="${h}" rx="${r}" fill="url(#a)"/><rect width="${w}" height="${h}" rx="${r}" fill="url(#b)" style="mix-blend-mode:screen"/><rect x="${e / 2}" y="${e / 2}" width="${w - e}" height="${h - e}" rx="${Math.max(2, r - e / 2)}" fill="#808000" filter="url(#c)"/></svg>`;
    f.setAttribute("x", 0); f.setAttribute("y", 0); f.setAttribute("width", w); f.setAttribute("height", h); f.setAttribute("filterUnits", "userSpaceOnUse"); f.setAttribute("color-interpolation-filters", "sRGB");
    f.innerHTML = `<feImage href="data:image/svg+xml,${encodeURIComponent(map)}" x="0" y="0" width="${w}" height="${h}" result="m"/><feGaussianBlur in="SourceGraphic" stdDeviation="3.2" result="s"/><feDisplacementMap in="s" in2="m" scale="${Math.min(70, h * .9)}" xChannelSelector="R" yChannelSelector="G"/>`;
    el.style.backdropFilter = `url(#${id}) saturate(1.25) brightness(1.05)`;
  };
  new ResizeObserver(make).observe(el); make();
}
export function startGlass() { if (can) document.querySelectorAll(".lg").forEach(lens); }
