const fs = require('node:fs');
const path = require('node:path');

const root = path.resolve(__dirname, '..');
const distRenderer = path.join(root, 'dist', 'renderer');
const distAssets = path.join(root, 'dist', 'assets');
fs.mkdirSync(distRenderer, { recursive: true });
fs.mkdirSync(distAssets, { recursive: true });

for (const file of ['index.html', 'styles.css']) {
  const src = path.join(root, 'src', 'renderer', file);
  const dst = path.join(distRenderer, file);
  fs.copyFileSync(src, dst);
}

for (const asset of ['icon.png', 'icon.ico', 'NavAI_Browser_Master_Prompt_and_Checklist.md']) {
  const src = path.join(root, 'assets', asset);
  const dst = path.join(distAssets, asset);
  if (fs.existsSync(src)) {
    fs.copyFileSync(src, dst);
  }
}

const domBridgeSrc = path.resolve(root, '..', 'app', 'src', 'main', 'assets', 'js', 'navai_dom_bridge.js');
const domBridgeDst = path.join(root, 'dist', 'navai_dom_bridge.js');
if (!fs.existsSync(domBridgeSrc)) {
  throw new Error(`Missing shared DOM bridge asset at ${domBridgeSrc}`);
}
fs.copyFileSync(domBridgeSrc, domBridgeDst);

const adblockSrcDir = path.resolve(root, '..', 'app', 'src', 'main', 'assets', 'adblock');
const adblockDstDir = path.join(distAssets, 'adblock');
fs.mkdirSync(adblockDstDir, { recursive: true });
for (const file of ['blocklist_hosts.txt', 'cosmetic_rules.css']) {
  const src = path.join(adblockSrcDir, file);
  if (fs.existsSync(src)) {
    fs.copyFileSync(src, path.join(adblockDstDir, file));
  }
}
console.log('NavAI Desktop assets, exact NavAI icons, strict AdBlock lists, and Master Prompt bundled successfully.');

