// Offline measurement of saved face/hand files, so later device-tier changes can be compared with today's output.
// Usage: node Measure-CaptureBaseline.cjs <captures-folder> [--out result.json] [--check baseline.json]
// The folder holds face_captures/*/face.png and hand_captures/{side_id.jpg, side_id.jpg.quality.json, palms/side_id.jpg}.
// Metrics are this tool's own, not the app's gate scores: sharpness is computed after scaling to a 480 px short side
// so phones with different capture resolutions are compared on the same footing.
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const {execFileSync} = require('node:child_process');

const args = process.argv.slice(2);
const folder = path.resolve(args[0] || '.');
const option = name => { const i = args.indexOf(name); return i >= 0 ? args[i + 1] : null; };
const SHORT_SIDE = 480;

function probe(file) {
  const [w, h] = execFileSync('ffprobe', ['-v', 'error', '-select_streams', 'v:0', '-show_entries', 'stream=width,height',
    '-of', 'csv=p=0', file]).toString().trim().split(',').map(Number);
  return {width: w, height: h};
}
function grayScaled(file, size) {
  const scale = Math.min(size.width, size.height) / SHORT_SIDE;
  const width = Math.round(size.width / scale), height = Math.round(size.height / scale);
  const pixels = execFileSync('ffmpeg', ['-hide_banner', '-loglevel', 'error', '-i', file,
    '-vf', `scale=${width}:${height}:flags=area`, '-f', 'rawvideo', '-pix_fmt', 'gray', '-'], {maxBuffer: width * height + 4096});
  return {pixels, width, height, scale};
}
// Variance of the 4-neighbour Laplacian inside [x0,x1)×[y0,y1) of the scaled image.
function sharpness(g, x0 = 1, y0 = 1, x1 = g.width - 1, y1 = g.height - 1) {
  x0 = Math.max(1, Math.floor(x0)); y0 = Math.max(1, Math.floor(y0));
  x1 = Math.min(g.width - 1, Math.ceil(x1)); y1 = Math.min(g.height - 1, Math.ceil(y1));
  let n = 0, sum = 0, sq = 0;
  for (let y = y0; y < y1; y++) for (let x = x0; x < x1; x++) {
    const i = y * g.width + x, p = g.pixels;
    const v = p[i - 1] + p[i + 1] + p[i - g.width] + p[i + g.width] - 4 * p[i];
    n++; sum += v; sq += v * v;
  }
  return n ? +(sq / n - (sum / n) ** 2).toFixed(2) : null;
}
function exposure(g) {
  let sum = 0, dark = 0, bright = 0;
  for (const v of g.pixels) { sum += v; if (v < 16) dark++; if (v > 239) bright++; }
  const n = g.pixels.length;
  return {lumaMean: +(sum / n).toFixed(1), darkPct: +(100 * dark / n).toFixed(2), brightPct: +(100 * bright / n).toFixed(2)};
}
function measure(file, kind) {
  const size = probe(file);
  const g = grayScaled(file, size);
  const row = {kind, file: path.relative(folder, file).replaceAll('\\', '/'), ...size, bytes: fs.statSync(file).size,
    shortSide: Math.min(size.width, size.height),
    sha256: crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex'), ...exposure(g), sharpness: sharpness(g)};
  if (kind === 'face') {
    // Central half covers eyes, nose and mouth in the saved face crop.
    row.centerSharpness = sharpness(g, g.width * .25, g.height * .25, g.width * .75, g.height * .75);
  }
  if (kind === 'hand') {
    const meta = JSON.parse(fs.readFileSync(file + '.quality.json', 'utf8'));
    const pts = meta.landmarks;
    const xs = pts.map(p => p[0]), ys = pts.map(p => p[1]);
    // Smallest gap between any landmark and the image edge, as a fraction of the short side.
    row.landmarkMarginPct = +(100 * Math.min(Math.min(...xs), Math.min(...ys), size.width - Math.max(...xs),
      size.height - Math.max(...ys)) / Math.min(size.width, size.height)).toFixed(2);
    const palm = [0, 1, 5, 9, 13, 17].map(i => pts[i]);
    const px = palm.map(p => p[0] / g.scale), py = palm.map(p => p[1] / g.scale);
    row.palmSharpness = sharpness(g, Math.min(...px), Math.min(...py), Math.max(...px), Math.max(...py));
    row.side = meta.side;
  }
  return row;
}

const rows = [];
const faces = path.join(folder, 'face_captures');
if (fs.existsSync(faces)) for (const d of fs.readdirSync(faces).sort()) {
  const f = path.join(faces, d, 'face.png');
  if (fs.existsSync(f)) rows.push(measure(f, 'face'));
}
const hands = path.join(folder, 'hand_captures');
if (fs.existsSync(hands)) for (const f of fs.readdirSync(hands).filter(n => n.endsWith('.jpg')).sort()) {
  rows.push(measure(path.join(hands, f), 'hand'));
  const palm = path.join(hands, 'palms', f);
  if (fs.existsSync(palm)) rows.push(measure(palm, 'palm'));
  else rows.push({kind: 'palm', file: `hand_captures/palms/${f}`, missing: true});
}

const summary = {};
for (const kind of ['face', 'hand', 'palm']) {
  const list = rows.filter(r => r.kind === kind && !r.missing);
  if (!list.length) continue;
  const stat = key => { const v = list.map(r => r[key]).filter(x => typeof x === 'number'); return v.length ? {min: Math.min(...v), max: Math.max(...v)} : undefined; };
  summary[kind] = {count: list.length, shortSide: stat('shortSide'), sharpness: stat('sharpness'), lumaMean: stat('lumaMean'),
    darkPct: stat('darkPct'), brightPct: stat('brightPct'), centerSharpness: stat('centerSharpness'),
    palmSharpness: stat('palmSharpness'), landmarkMarginPct: stat('landmarkMarginPct')};
}

// Check mode: a new file fails when it is clearly worse than the weakest file in the baseline.
const failures = [];
const baselinePath = option('--check');
if (baselinePath) {
  const base = JSON.parse(fs.readFileSync(baselinePath, 'utf8')).summary;
  for (const r of rows) {
    const b = base[r.kind];
    if (r.missing) { failures.push(`${r.file}: missing`); continue; }
    if (!b) continue;
    const low = (key, factor) => b[key] && r[key] != null && r[key] < b[key].min * factor &&
      failures.push(`${r.file}: ${key} ${r[key]} < ${(b[key].min * factor).toFixed(2)}`);
    low('shortSide', .95); low('sharpness', .8); low('centerSharpness', .8); low('palmSharpness', .8);
    if (b.landmarkMarginPct && r.landmarkMarginPct < 0) failures.push(`${r.file}: landmark outside image`);
    if (r.darkPct > (b.darkPct?.max ?? 0) + 5) failures.push(`${r.file}: darkPct ${r.darkPct}`);
    if (r.brightPct > (b.brightPct?.max ?? 0) + 5) failures.push(`${r.file}: brightPct ${r.brightPct}`);
  }
}

const result = {schema: 1, folder: path.basename(folder), shortSide: SHORT_SIDE, summary, rows,
  ...(baselinePath ? {checkedAgainst: path.basename(baselinePath), failures} : {})};
const out = option('--out');
if (out) fs.writeFileSync(out, JSON.stringify(result, null, 2) + '\n');
for (const r of rows) console.log(r.missing ? `${r.kind}\t${r.file}\tMISSING` :
  `${r.kind}\t${r.width}x${r.height}\tsharp=${r.sharpness}\t${r.kind === 'face' ? 'center=' + r.centerSharpness :
    r.kind === 'hand' ? 'palm=' + r.palmSharpness + '\tmargin=' + r.landmarkMarginPct + '%' : ''}\tluma=${r.lumaMean}\t${r.file}`);
if (baselinePath) { console.log(failures.length ? `FAIL ${failures.length}\n` + failures.join('\n') : 'PASS'); process.exitCode = failures.length ? 1 : 0; }
