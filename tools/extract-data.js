// Extrai os dados do site DarkValues (data.js) para assets/items.json + copia as imagens.
const fs = require("fs"), path = require("path");
const root = path.resolve(__dirname, "../..");
const src = path.join(root, "darkvalues-mm2");
global.window = {};
fs.readFileSync(path.join(src, "data.js"), "utf8").split("\n").forEach(l => { try { eval(l); } catch (e) {} });
const meta = window.MM2_META || {};
const items = window.MM2_ITEMS.map(it => ({
  id: it.id, name: it.name, category: it.category, itemClass: it.itemClass, tier: it.tier,
  value: it.value, priceless: !!it.priceless, range: it.range || null, stability: it.stability,
  demand: it.demand, rarity: it.rarity, changeAbs: it.changeAbs || 0, changePct: it.changePct || 0,
  isNew: !!it.isNew, isChroma: !!it.isChroma, weaponType: it.weaponType || "", origin: it.origin || "",
  image: it.image || ""
}));
const out = { meta: { snapshotDate: meta.snapshotDate || "", updatedAt: meta.updatedAt || "", updatedTime: meta.updatedTime || "", sourceName: meta.sourceName || "Supreme Values", sourceUrl: meta.sourceUrl || "https://supremevalues.com/", totalItems: items.length }, items };
const outDir = path.join(__dirname, "../assets");
fs.mkdirSync(path.join(outDir, "images"), { recursive: true });
fs.writeFileSync(path.join(outDir, "items.json"), JSON.stringify(out));
let copied = 0;
for (const it of items) {
  if (!it.image) continue;
  const from = path.join(src, it.image);
  const to = path.join(outDir, it.image);
  if (fs.existsSync(from)) { fs.copyFileSync(from, to); copied++; }
}
console.log("items:", items.length, "images:", copied, "json bytes:", fs.statSync(path.join(outDir, "items.json")).size, "snapshot:", out.meta.snapshotDate);
