// Cloudflare panelindeki kod düzenleyicisine TEK dosya yapıştırmak isteyenler için:
// src/mantik.js + src/worker.js dosyalarını dist/worker.tek.js içinde birleştirir.
// Kullanım: npm run tek-dosya   (wrangler ile dağıtıyorsan buna gerek yok)
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

export function tekDosyaUret(kok) {
	const mantik = readFileSync(join(kok, 'src', 'mantik.js'), 'utf8').replace(/^export (?=async function|function|const|class)/gm, '');
	const worker = readFileSync(join(kok, 'src', 'worker.js'), 'utf8').replace(/^import .*$/m, '');
	return `// MineLeague geri bildirim alıcısı — tek dosya (betik/tek-dosya.js ile üretildi; elle düzenleme, src/ altını düzenle).\n${mantik}\n${worker}`;
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
	const kok = join(dirname(fileURLToPath(import.meta.url)), '..');
	mkdirSync(join(kok, 'dist'), { recursive: true });
	writeFileSync(join(kok, 'dist', 'worker.tek.js'), tekDosyaUret(kok));
	console.log('Yazıldı: dist/worker.tek.js');
}
