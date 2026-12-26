'use strict';
// Denezo kaynak paketi: bundled-pack/ klasöründen DenezoPack.zip üretir, resourcepacks'e koyar, options.txt'te açar.
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const { P } = require('./paths');

const NAME = 'DenezoPack.zip';
const ENTRY = 'file/' + NAME;

function walk(dir, base = dir, out = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const f = path.join(dir, e.name);
    if (e.isDirectory()) walk(f, base, out); else out.push([f, path.relative(base, f).split(path.sep).join('/')]);
  }
  return out;
}

const KNIFE = 'assets/minecraft/textures/item/denezo_butterfly.png';
const SKINS = ['classic', 'doppler', 'fade', 'crimson', 'ocean', 'gold', 'void', 'emerald'];

// Bıçak skinleri: sadece 4x4'lük bıçak bölgesinin renkleri değişir.
const BLADE = {
  classic: (x, y) => [205 + x * 6, 215 + y * 4, 230],
  doppler: (x, y) => [[120, 40, 200], [30, 120, 230], [200, 60, 160], [60, 30, 140]][(x + y) % 4],
  fade: (x, y) => [[255, 170, 40], [255, 90, 120], [170, 70, 210], [90, 110, 240]][Math.min(3, (y * 4 + x) >> 2)],
  crimson: (x, y) => [150 + x * 12, 20 + y * 6, 30],
  ocean: (x, y) => [20, 90 + y * 25, 170 + x * 18],
  gold: (x, y) => [210 + x * 8, 170 + y * 10, 40],
  void: (x, y) => [25 + x * 5, 15 + y * 4, 45 + (x + y) * 8],
  emerald: (x, y) => [20, 140 + x * 15, 70 + y * 10],
};

let CRC_T = null;
function crc32(buf) {
  if (!CRC_T) { CRC_T = new Int32Array(256); for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1; CRC_T[n] = c; } }
  let c = -1; for (let i = 0; i < buf.length; i++) c = CRC_T[(c ^ buf[i]) & 255] ^ (c >>> 8);
  return (c ^ -1) >>> 0;
}
function chunk(type, data) {
  const t = Buffer.from(type), len = Buffer.alloc(4), crc = Buffer.alloc(4);
  len.writeUInt32BE(data.length); crc.writeUInt32BE(crc32(Buffer.concat([t, data])));
  return Buffer.concat([len, t, data, crc]);
}
/** 16x16 RGBA bıçak dokusunu üretir (kabza/siper sabit, bıçak seçilen skinden). */
function knifePng(skin) {
  const blade = BLADE[skin] || BLADE.classic;
  const raw = Buffer.alloc(16 * (1 + 16 * 4));
  for (let y = 0; y < 16; y++) {
    raw[y * 65] = 0;
    for (let x = 0; x < 16; x++) {
      let px = [0, 0, 0, 0];
      if (y < 4) {
        let c;
        if (x < 4) c = blade(x, y);
        else if (x < 8) c = [120, 130, 145];
        else if (x < 12) c = (x + y) % 4 ? [28, 26, 34] : [150, 30, 45];
        else c = [215, 175, 60];
        px = [c[0], c[1], c[2], 255];
      }
      raw.set(px, y * 65 + 1 + x * 4);
    }
  }
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(16, 0); ihdr.writeUInt32BE(16, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', require('zlib').deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}

function build(srcDir, dest, skin) {
  const z = new AdmZip();
  for (const [f, rel] of walk(srcDir)) z.addFile(rel, fs.readFileSync(f));
  z.updateFile(KNIFE, knifePng(SKINS.includes(skin) ? skin : 'classic'));
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  fs.writeFileSync(dest, z.toBuffer());
}

function readPacks(lines) {
  const i = lines.findIndex(l => l.startsWith('resourcePacks:'));
  let arr = ['vanilla'];
  if (i >= 0) { try { arr = JSON.parse(lines[i].slice('resourcePacks:'.length)); } catch { /* bozuk satır: sıfırdan */ } }
  return { i, arr };
}

function setPacks(on) {
  const f = path.join(P.game, 'options.txt');
  let lines = [];
  try { lines = fs.readFileSync(f, 'utf8').split(/\r?\n/).filter(l => l.length); } catch { /* yok */ }
  const { i, arr } = readPacks(lines);
  const has = arr.includes(ENTRY);
  if (on === has) return false;
  const next = on ? [...arr, ENTRY] : arr.filter(x => x !== ENTRY);
  const line = 'resourcePacks:' + JSON.stringify(next);
  if (i >= 0) lines[i] = line; else lines.push(line);
  fs.mkdirSync(P.game, { recursive: true });
  fs.writeFileSync(f, lines.join('\n') + '\n');
  return true;
}

/** settings.autoPack !== false: kur. İlk kurulumda açar; sonra oyuncu kapatırsa tekrar açmaz. false: kaldırır. */
function apply(settings, srcDir, markOnce) {
  const dest = path.join(P.resourcepacks, NAME);
  if (settings.autoPack === false) {
    try { fs.rmSync(dest, { force: true }); } catch { /* */ }
    setPacks(false);
    return 'removed';
  }
  if (!fs.existsSync(srcDir)) return 'nosrc';
  build(srcDir, dest, settings.knifeSkin);
  if (!settings.packEnabledOnce) { setPacks(true); markOnce(); return 'enabled'; }
  return 'updated';
}

module.exports = { SKINS, knifePng, apply, build, setPacks, NAME, ENTRY };
