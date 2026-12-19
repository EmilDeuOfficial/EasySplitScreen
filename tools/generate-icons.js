// Draws img/logo.png and the in-game icon: a screen split into a top and a bottom view, in 32x32 pixel art.
// Usage: node tools/generate-icons.js
const fs = require('fs');
const zlib = require('zlib');

const SIZE = 32;
const color = (x, y) => {
	if (x < 2 || x >= 30 || y < 4 || y >= 28) return [30, 32, 40];
	if (y >= 15 && y < 17) return [30, 32, 40];
	const top = y < 15;
	const local = top ? y - 4 : y - 17;
	const ground = 7 + (top ? (x < 12 ? -1 : x < 22 ? 1 : 0) : (x < 9 ? 1 : x < 19 ? -1 : 0));
	if (local >= ground + 2) return [134, 96, 67];
	if (local >= ground) return [95, 159, 53];
	const sun = top ? x >= 23 && x < 27 && local >= 1 && local < 5 : x >= 5 && x < 9 && local >= 1 && local < 5;
	if (sun) return top ? [255, 221, 87] : [236, 236, 244];
	return top ? [120, 180, 255] : [58, 62, 122];
};

const crcTable = Array.from({ length: 256 }, (_, n) => {
	let c = n;
	for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
	return c >>> 0;
});
const crc = buf => (buf.reduce((c, b) => crcTable[(c ^ b) & 0xff] ^ (c >>> 8), 0xffffffff) ^ 0xffffffff) >>> 0;
const chunk = (type, data) => {
	const out = Buffer.alloc(12 + data.length);
	out.writeUInt32BE(data.length, 0);
	out.write(type, 4);
	data.copy(out, 8);
	out.writeUInt32BE(crc(out.subarray(4, 8 + data.length)), 8 + data.length);
	return out;
};

function png(pixels) {
	const scale = pixels / SIZE;
	const raw = Buffer.alloc(pixels * (1 + pixels * 3));
	for (let y = 0; y < pixels; y++) {
		for (let x = 0; x < pixels; x++) {
			raw.set(color(Math.floor(x / scale), Math.floor(y / scale)), y * (1 + pixels * 3) + 1 + x * 3);
		}
	}
	const header = Buffer.alloc(13);
	header.writeUInt32BE(pixels, 0);
	header.writeUInt32BE(pixels, 4);
	header.set([8, 2, 0, 0, 0], 8);
	return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
		chunk('IHDR', header), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}

const root = require('path').resolve(__dirname, '..');
fs.mkdirSync(`${root}/img`, { recursive: true });
fs.writeFileSync(`${root}/img/logo.png`, png(512));
fs.writeFileSync(`${root}/src/main/resources/assets/easysplitscreen/icon.png`, png(128));
console.log('ok');
