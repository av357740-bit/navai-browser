const fs = require('node:fs');
const path = require('node:path');

const root = path.resolve(__dirname, '..');
const distRenderer = path.join(root, 'dist', 'renderer');
fs.mkdirSync(distRenderer, { recursive: true });

for (const file of ['index.html', 'styles.css']) {
  const src = path.join(root, 'src', 'renderer', file);
  const dst = path.join(distRenderer, file);
  fs.copyFileSync(src, dst);
}

const domBridgeSrc = path.resolve(root, '..', 'app', 'src', 'main', 'assets', 'js', 'navai_dom_bridge.js');
const domBridgeDst = path.join(root, 'dist', 'navai_dom_bridge.js');
if (!fs.existsSync(domBridgeSrc)) {
  throw new Error(`Missing shared DOM bridge asset at ${domBridgeSrc}`);
}
fs.copyFileSync(domBridgeSrc, domBridgeDst);
console.log('NavAI Desktop assets bundled successfully.');
