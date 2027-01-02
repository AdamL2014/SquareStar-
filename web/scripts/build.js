// Sestaví jednosouborovou verzi webu (dist/index.html) – tu servíruje přímo plugin z JARu (src/main/resources/web/index.html).
// Spuštění: npm run build
import vm from "node:vm";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
const R = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const rd = (f) => fs.readFileSync(path.join(R, "src", f), "utf8");

const order = ["util", "config", "live", "demo", "ranks", "icons", "models3d", "rig3d", "skin", "fx", "render3d", "voxdata", "voxel", "player3d", "wear3d", "podium", "render", "film", "launch", "sky", "hero", "machine", "drive", "map3d_demo", "map3d", "webchat", "lobbymap", "errors", "account", "wardrobe", "shop", "tutor", "nabor", "panel", "kino", "games", "pvp", "music", "join", "motion", "glass", "i18n", "main"];
// každý modul ve vlastním rozsahu (žádné kolize jmen), importy -> const { … } = __modul
const mod = (n) => {
  let src = rd(`js/${n}.js`);
  const ex = [...src.matchAll(/^export (?:const|function|async function) ([A-Za-z0-9_$]+)/gm)].map((m) => m[1]);
  src = src.replace(/^import \{([^}]*)\} from "\.\/([\w-]+)\.js";\s*$/gm, (_, names, from) => `const {${names}} = __${from.replace(/-/g, "_")};`)
    .replace(/^export (const|function|async function) /gm, "$1 ");
  const isMain = n === "main";
  return isMain ? `await (async () => {\n${src}\n})();` : `const __${n} = (() => {\n${src}\nreturn { ${ex.join(", ")} };\n})();`;
};
// obrázky z img/ se vloží přímo do souboru
const img = (f) => `data:image/${f.endsWith("png") ? "png" : "webp"};base64,` + fs.readFileSync(path.join(R, "src/img", f)).toString("base64");
const acc = rd("js/account.js"), pick = (s, re) => [...s.matchAll(re)].map((m) => m[1]);
const dyn = [...new Set(["pvp", "battle", "hide", "race", "fun", ...pick(acc, /npc: "(\w+)"/g)].map((h) => `npc-${h}`).concat(pick(acc.match(/const KEYS = [\s\S]*?\n\];/)[0], /\["(\w+)", "/g).map((l) => `loot-${l}`)))];
const inl = (s) => s.replace(/src="img\/(npc|loot)-\$\{([^}]+)\}\.webp"/g, (_, k, v) => `src="\${__img["${k}-" + ${v}]}"`).replace(/(["'])img\/([\w-]+\.(?:png|webp))\1/g, (_, q, f) => q + img(f) + q);
const code = `const __img = ${JSON.stringify(Object.fromEntries(dyn.map((h) => [h, img(`${h}.webp`)])))};\n` + inl(order.map(mod).join("\n"));
const js = `(async()=>{\n${code}\n})();`;
const fav = "data:image/svg+xml;base64," + Buffer.from(rd("favicon.svg")).toString("base64");
const cssImg = new Set();   // každý obrázek ze stylů se vloží jen jednou jako proměnná
let html = inl(rd("index.html"))
  .replace(/<link rel="preload"[^>]*>\n?/g, "")
  .replace('<link rel="stylesheet" href="css/mars.css">', "").replace('<link rel="stylesheet" href="css/pages.css">', "").replace('<link rel="stylesheet" href="css/wear.css">', "").replace('<link rel="stylesheet" href="css/nabor.css">', "").replace('<link rel="stylesheet" href="css/kino.css">', "").replace('<link rel="stylesheet" href="css/film.css">', "").replace('<link rel="stylesheet" href="css/tabs.css">', "").replace('<link rel="stylesheet" href="css/v2.css">', "").replace('<link rel="stylesheet" href="css/main.css">', () => `<style>\n${(rd("css/main.css") + rd("css/mars.css") + rd("css/pages.css") + rd("css/wear.css") + rd("css/nabor.css") + rd("css/kino.css") + rd("css/film.css") + rd("css/tabs.css") + rd("css/v2.css")).replace(/url\(\.\.\/img\/([\w-]+\.\w+)\)/g, (_, f) => { cssImg.add(f); return `var(--i-${f.replace(/\W/g, "-")})`; }).replace(/url\(\.\.\/fonts\/([\w-]+\.woff2)\)/g, (_, f) => "url(data:font/woff2;base64," + fs.readFileSync(path.join(R, "src/fonts", f)).toString("base64") + ")")}\n</style>`)
  .replace('href="favicon.svg"', `href="${fav}"`)
  .replace('<script type="module" src="js/main.js"></script>', () => `<script>\n${js}\n</script>`);
html = html.replace("<style>\n", () => `<style>\n:root{${[...cssImg].map((f) => `--i-${f.replace(/\W/g, "-")}:url(${img(f)})`).join(";")}}\n`);
new vm.Script(html.match(/<script>\n([\s\S]*?)\n<\/script>/)[1]);   // kontrola syntaxe: rozbitý web se nesmí dostat na server
fs.mkdirSync(path.join(R, "dist"), { recursive: true });
fs.writeFileSync(path.join(R, "dist/index.html"), html);
console.log("dist/index.html", (html.length / 1024).toFixed(1), "kB");
