// Yerel deneme sunucusu: worker'ın gerçek mantığını (src/mantik.js istekIsle) bellekteki SQLite ile http://127.0.0.1:<port>
// adresinde çalıştırır; Cloudflare gerekmez. araclar/geribildirim_cek.py'yi denemek için (araclar/geribildirim_cek_test.py).
// Kullanım: node betik/yerel_sunucu.js [port] [geri bildirim sayısı]   (okuma anahtarı yardim/yardimci.js → ANAHTAR)
// Başlayınca tek satır "HAZIR <port>" yazar; port 0 = boş bir port.
import http from 'node:http';
import { istekIsle } from '../src/mantik.js';
import { ortam, gonder, gecerliGovde, gecerliMac, ctx } from '../yardim/yardimci.js';

const port = Number(process.argv[2] || 0);
const adet = Number(process.argv[3] || 0);
const env = ortam();
const konular = ['hata', 'denge', 'oneri', 'genel'];

for (let i = 1; i <= adet; i++) {
	// Hız sınırı IP başına: her kayıt ayrı (belgelere ayrılmış) adresten
	const ip = `198.51.${Math.floor(i / 250)}.${i % 250}`;
	const y = await istekIsle(gonder(gecerliGovde({ metin: `deneme ${i}`, konu: konular[i % 4], puan: i % 6 }), {}, ip), env, ctx());
	if (y.status !== 201 && y.status !== 200) throw new Error(`tohum ${i}: HTTP ${y.status} ${await y.text()}`);
}
await istekIsle(gonder(gecerliMac(), {}, '203.0.113.50'), env, ctx());

const sunucu = http.createServer(async (istek, cevap) => {
	const parcalar = [];
	for await (const p of istek) parcalar.push(p);
	const govde = parcalar.length ? Buffer.concat(parcalar) : undefined;
	const basliklar = { ...istek.headers };
	if (!basliklar['cf-connecting-ip']) basliklar['cf-connecting-ip'] = '203.0.113.9';
	const r = new Request(`http://127.0.0.1${istek.url}`, { method: istek.method, headers: basliklar, body: govde });
	const y = await istekIsle(r, env, ctx());
	cevap.writeHead(y.status, Object.fromEntries(y.headers));
	cevap.end(Buffer.from(await y.arrayBuffer()));
});
sunucu.listen(port, '127.0.0.1', () => console.log(`HAZIR ${sunucu.address().port}`));
