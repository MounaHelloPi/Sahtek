// Génère design/standalone/vitrine.html à partir de design/maquette/Main.dc.html.
// Usage : node design/tools/build-standalone.mjs [--test] [--out <fichier>]
//   --test  version de test pour des tiers : bandeau « Version de test, aucune commande réelle »,
//           enregistrement de talons retiré (licence à vérifier, SPEC FR-38 ; le son synthétisé le remplace),
//           lien « Donner mon avis » si la variable d'environnement FEEDBACK_URL est définie (https: ou mailto:).
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const args = process.argv.slice(2);
const testMode = args.includes("--test");
const outArg = args.indexOf("--out") >= 0 ? args[args.indexOf("--out") + 1] : null;
const feedback = (process.env.FEEDBACK_URL || "").trim();
if (feedback && !/^(https:\/\/|mailto:)[^\s"'<>]+$/.test(feedback)) throw new Error("FEEDBACK_URL doit être une adresse https:// ou mailto: sans espace");
const src = readFileSync(join(here, "../maquette/Main.dc.html"), "utf8");
const runtime = readFileSync(join(here, "runtime.js"), "utf8");

const helmet = /<helmet>([\s\S]*?)<\/helmet>/.exec(src)[1];
const template = /<\/helmet>([\s\S]*?)<\/x-dc>/.exec(src)[1];
const sc = /<script type="text\/x-dc" data-dc-script data-props='([^']*)'>([\s\S]*?)<\/script>/.exec(src);
const defs = JSON.parse(sc[1]);
const props = {};
for (const [k, v] of Object.entries(defs)) if (v && typeof v === "object" && "default" in v) props[k] = v.default;
let logic = sc[2];
if (testMode) {
  const re = /heelsData\(\) \{ return "[^"]*"; \}/;
  if (!re.test(logic)) throw new Error("heelsData() introuvable : adapter le script");
  logic = logic.replace(re, 'heelsData() { return ""; }');
}
const noteText = testMode ? "Version de test, aucune commande réelle · données simulées" : "Maquette de démonstration · données simulées · aucune commande réelle";
const feedbackLink = testMode && feedback ? ` · <a href="${feedback}" target="_blank" rel="noopener" style="color:#12294D;font-weight:700;margin-left:6px">Donner mon avis</a>` : "";
const json = (s) => JSON.stringify(s).replace(/</g, "\\u003c");

const html = `<!doctype html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Sahtek · maquette de la vitrine (données simulées)</title>
${helmet}
<style>
html,body{margin:0;height:100%;background:#E9E2D2;overflow:hidden}
#stage{position:absolute;left:0;top:0;transform-origin:0 0}
#note{position:fixed;left:0;right:0;bottom:0;height:28px;display:flex;align-items:center;justify-content:center;font:13px 'DM Sans',system-ui,sans-serif;color:#12294D;background:#FFF1C9;border-top:1px solid #E0A93B;z-index:99}
</style>
</head>
<body>
<div id="stage"></div>
<div id="note">${noteText}${feedbackLink}</div>
<script>${runtime}</script>
<script>
(function () {
  var stage = document.getElementById("stage");
  function fit() {
    var k = Math.min(window.innerWidth / 1280, (window.innerHeight - 28) / 780);
    stage.style.transform = "scale(" + k + ")";
    stage.style.left = Math.max(0, (window.innerWidth - 1280 * k) / 2) + "px";
  }
  window.addEventListener("resize", fit); fit();
  window.DCMount({ root: stage, props: ${json(props)}, template: ${json(template)}, logic: ${json(logic)} });
})();
</script>
</body>
</html>
`;
const out = outArg || join(here, "../standalone/vitrine.html");
mkdirSync(dirname(out), { recursive: true });
writeFileSync(out, html);
console.log("écrit " + out + " (" + html.length + " octets)");
