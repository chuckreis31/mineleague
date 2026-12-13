// Uçtan uca: istekIsle, sahte D1 (gerçek SQLite) üzerinde. Ağ yok.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';
import { istekIsle, zamanlanmisIsle, SINIRLAR } from '../src/mantik.js';
import { tekDosyaUret } from '../betik/tek-dosya.js';
import { ADRES, ANAHTAR, SIMDI, TUZ, ctx, gecerliGovde, gonder, oku, ortam } from '../yardim/yardimci.js';

const KOK = join(dirname(fileURLToPath(import.meta.url)), '..');
const calistir = (istek, env, secenek = { simdi: SIMDI }) => istekIsle(istek, env, ctx(), secenek);
const saatSonra = (n) => new Date(SIMDI.getTime() + n * 3600_000);

test('geçerli gövde 201 ile kabul edilir ve satır yazılır', async () => {
	const env = ortam();
	const y = await calistir(gonder(gecerliGovde()), env);
	assert.equal(y.status, 201);
	const satirlar = env.DB.sql('SELECT * FROM geribildirim');
	assert.equal(satirlar.length, 1);
	const s = satirlar[0];
	assert.equal(s.alinma, '2026-11-18T14:03:21.123Z');
	assert.equal(s.metin, 'Çok eğlenceli bir maçtı, Baron biraz güçlü.');
	assert.equal(s.puan, 4);
	assert.equal(s.konu, 'denge');
	assert.equal(s.sampiyon, 'test_sampiyon');
	assert.equal(s.dil, 'tr_tr');
	assert.equal(s.mod_surumu, '0.51.0');
	assert.equal(s.mac_id, '2026-11-18_1403');
	assert.equal(s.kaynak, 'pencere');
});

test('metin kaydedilmeden temizlenir', async () => {
	const env = ortam();
	await calistir(gonder(gecerliGovde({ metin: '  selam\u0000‮ dünya \r\n\r\n\r\n\r\nson  ' })), env);
	assert.equal(env.DB.sql('SELECT metin FROM geribildirim')[0].metin, 'selam dünya\n\nson');
});

test('saklanan veride IP, User-Agent, ülke ya da başlık YOK', async () => {
	const env = ortam();
	const ip = '198.51.100.99';
	const y = await calistir(
		gonder(gecerliGovde(), { 'CF-IPCountry': 'TR', 'X-Forwarded-For': ip, 'User-Agent': 'MineLeague/9.9.9', Referer: 'https://ornek.com/gizli' }, ip),
		env,
	);
	assert.equal(y.status, 201);
	// Tablo sütunları tam olarak sözleşmedeki alanlar:
	const sutunlar = env.DB.sql("SELECT name FROM pragma_table_info('geribildirim')").map((r) => r.name);
	assert.deepEqual(sutunlar, ['id', 'alinma', 'metin', 'puan', 'konu', 'sampiyon', 'dil', 'mod_surumu', 'mac_id', 'kaynak']);
	// Bütün tabloların bütün içeriğinde ham IP / UA / ülke / referer geçmez:
	const dokum = JSON.stringify([env.DB.sql('SELECT * FROM geribildirim'), env.DB.sql('SELECT * FROM hiz_sayac')]);
	for (const yasak of [ip, '198.51', '9.9.9', 'TR"', 'ornek.com', 'gizli', 'CF-', 'Mozilla'])
		assert.ok(!dokum.includes(yasak), `veritabanında "${yasak}" bulundu`);
	// Hız sayacı anahtarı ham IP değil, 64 hanelik özet (genel sayaç '*'):
	for (const r of env.DB.sql('SELECT anahtar FROM hiz_sayac')) assert.match(r.anahtar, /^([0-9a-f]{64}|\*)$/);
});

test('bilinmeyen alan, uzun metin, yanlış konu, yanlış tür → 400', async () => {
	const env = ortam();
	const veri = gecerliGovde().veri;
	const denemeler = [
		{ ...gecerliGovde(), uuid: 'x' },
		{ tur: 'geribildirim', veri: { ...veri, ad: 'Ayşe' } },
		gecerliGovde({ metin: 'a'.repeat(1001) }),
		gecerliGovde({ konu: 'sikayet' }),
		{ ...gecerliGovde(), tur: 'mac' },
		gecerliGovde({ metin: '', puan: 0 }),
	];
	for (const d of denemeler) assert.equal((await calistir(gonder(d), env)).status, 400, JSON.stringify(d).slice(0, 60));
	assert.equal(env.DB.sql('SELECT COUNT(*) AS n FROM geribildirim')[0].n, 0);
});

test('JSON olmayan gövde ve yanlış içerik türü reddedilir', async () => {
	const env = ortam();
	assert.equal((await calistir(gonder('merhaba, bu json değil'), env)).status, 400);
	assert.equal((await calistir(gonder('{"tur":'), env)).status, 400);
	assert.equal((await calistir(gonder(JSON.stringify(gecerliGovde()), { 'Content-Type': 'text/plain' }), env)).status, 415);
	assert.equal((await calistir(gonder(JSON.stringify(gecerliGovde()), { 'Content-Type': 'application/x-www-form-urlencoded' }), env)).status, 415);
	assert.equal((await calistir(gonder(JSON.stringify(gecerliGovde()), { 'Content-Type': 'application/json; charset=latin1' }), env)).status, 415);
	assert.equal((await calistir(gonder(JSON.stringify(gecerliGovde()), { 'Content-Type': 'Application/JSON' }), env)).status, 201);
	assert.equal((await calistir(gonder(''), env)).status, 400);
	// Geçersiz UTF-8:
	const bozuk = new Request(ADRES + '/', {
		method: 'POST',
		headers: { 'Content-Type': 'application/json', 'User-Agent': 'MineLeague/1', 'CF-Connecting-IP': '203.0.113.1' },
		body: new Uint8Array([0x7b, 0xff, 0xfe, 0x7d]),
	});
	assert.equal((await calistir(bozuk, env)).status, 400);
});

test('4 KB üstü geri bildirim 413 (32 KB üstü Content-Length ile gövde okunmadan; başlıksız akışta okurken)', async () => {
	const env = ortam();
	const buyuk = JSON.stringify(gecerliGovde({ metin: 'a'.repeat(1000) })) + ' '.repeat(5000);
	assert.ok(buyuk.length > SINIRLAR.govdeBayt);
	// 1) Content-Length bildirimi (4-32 KB: "tur"u görmek için okunur, geri bildirimse yine 413):
	assert.equal((await calistir(gonder(buyuk, { 'Content-Length': String(buyuk.length) }), env)).status, 413);
	// 2) Maç sınırının (32 KB) da üstündeyse gövde hiç okunmaz:
	const cokBuyuk = buyuk + ' '.repeat(SINIRLAR.macGovdeBayt);
	const bildirimli = gonder(cokBuyuk, { 'Content-Length': String(cokBuyuk.length) });
	assert.equal((await calistir(bildirimli, env)).status, 413);
	assert.equal(bildirimli.bodyUsed, false);
	// 3) Başlık yok (parçalı akış): okurken sınır
	const akis = new ReadableStream({
		start(k) {
			k.enqueue(new TextEncoder().encode('{"tur":"geribildirim",'));
			for (let i = 0; i < 10; i++) k.enqueue(new TextEncoder().encode(' '.repeat(1000)));
			k.close();
		},
	});
	const parcali = new Request(ADRES + '/', {
		method: 'POST',
		headers: { 'Content-Type': 'application/json', 'User-Agent': 'MineLeague/1', 'CF-Connecting-IP': '203.0.113.2' },
		body: akis,
		duplex: 'half',
	});
	assert.equal((await calistir(parcali, env)).status, 413);
	// Tam 4096 bayt (sınır dahil) kabul edilir:
	const tam = JSON.stringify(gecerliGovde());
	const bayt = (x) => new TextEncoder().encode(x).length;
	const dolgulu = tam + ' '.repeat(SINIRLAR.govdeBayt - bayt(tam));
	assert.equal(bayt(dolgulu), SINIRLAR.govdeBayt);
	assert.equal((await calistir(gonder(dolgulu), env)).status, 201);
	assert.equal((await calistir(gonder(dolgulu + ' '), env)).status, 413);
	// Bozuk Content-Length:
	assert.equal((await calistir(gonder(tam, { 'Content-Length': 'abc' }), env)).status, 400);
});

test('User-Agent MineLeague/<sürüm> değilse 403', async () => {
	const env = ortam();
	for (const ua of ['Mozilla/5.0', 'curl/8.0', 'MineLeague', 'Java-http-client/25']) {
		assert.equal((await calistir(gonder(gecerliGovde(), { 'User-Agent': ua }), env)).status, 403, ua);
	}
	const bos = new Request(ADRES + '/', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(gecerliGovde()) });
	assert.equal((await calistir(bos, env)).status, 403);
});

test('gizli değerler eksikse kayıt alınmaz (500, sessizce açık kalmaz)', async () => {
	const env = ortam();
	delete env.TUZ;
	assert.equal((await calistir(gonder(gecerliGovde()), env)).status, 500);
	const kisa = { ...ortam(), TUZ: 'kisa' };
	assert.equal((await calistir(gonder(gecerliGovde()), kisa)).status, 500);
});

test('hız sınırı: aynı IP saatte 20 kabul, 21. istek 429 + Retry-After', async () => {
	const env = ortam();
	for (let i = 1; i <= SINIRLAR.saatlikIpKabul; i++) assert.equal((await calistir(gonder(gecerliGovde()), env)).status, 201, `istek ${i}`);
	const y = await calistir(gonder(gecerliGovde()), env);
	assert.equal(y.status, 429);
	const bekle = Number(y.headers.get('Retry-After'));
	assert.ok(bekle > 0 && bekle <= 3600, 'Retry-After ' + bekle);
	assert.equal(env.DB.sql('SELECT COUNT(*) AS n FROM geribildirim')[0].n, 20);
	// Başka IP etkilenmez:
	assert.equal((await calistir(gonder(gecerliGovde(), {}, '203.0.113.200'), env)).status, 201);
	// Sonraki saatte yeniden açılır:
	assert.equal((await istekIsle(gonder(gecerliGovde()), env, ctx(), { simdi: saatSonra(1) })).status, 201);
});

test('hız sınırı: günde 100, sonra 429; gün dönünce açılır', async () => {
	const env = ortam();
	for (let saat = 0; saat < 5; saat++) {
		for (let i = 0; i < SINIRLAR.saatlikIpKabul; i++) {
			const y = await istekIsle(gonder(gecerliGovde()), env, ctx(), { simdi: saatSonra(saat) });
			assert.equal(y.status, 201);
		}
	}
	// 2026-11-18T14 + 5 saat = 19:03: günlük 100 doldu.
	const y = await istekIsle(gonder(gecerliGovde()), env, ctx(), { simdi: saatSonra(5) });
	assert.equal(y.status, 429);
	// Ertesi gün: yeni tuz/gün, yeni sayaç:
	assert.equal((await istekIsle(gonder(gecerliGovde()), env, ctx(), { simdi: saatSonra(24) })).status, 201);
});

test('toplam günlük üst sınır aşılınca farklı IP\'ler de 429 alır', async () => {
	const env = ortam();
	const sinirlar = { ...SINIRLAR, gunlukToplamKabul: 3 };
	for (let i = 1; i <= 3; i++) {
		assert.equal((await calistir(gonder(gecerliGovde(), {}, `203.0.113.${i}`), env, { simdi: SIMDI, sinirlar })).status, 201);
	}
	assert.equal((await calistir(gonder(gecerliGovde(), {}, '203.0.113.50'), env, { simdi: SIMDI, sinirlar })).status, 429);
});

test('geçersiz istekler hız sayacını harcamaz', async () => {
	const env = ortam();
	for (let i = 0; i < 30; i++) await calistir(gonder({ tur: 'mac', veri: {} }), env);
	assert.equal(env.DB.sql('SELECT COUNT(*) AS n FROM hiz_sayac')[0].n, 0);
	assert.equal((await calistir(gonder(gecerliGovde()), env)).status, 201);
});

test('hız sınırı IPv6\'da /64 üzerinden sayılır', async () => {
	const env = ortam();
	for (let i = 0; i < 20; i++) {
		assert.equal((await calistir(gonder(gecerliGovde(), {}, `2001:db8:1:2:${i + 1}::${i + 1}`), env)).status, 201);
	}
	assert.equal((await calistir(gonder(gecerliGovde(), {}, '2001:db8:1:2:ffff::1'), env)).status, 429);
});

test('okuma uçları anahtarsız / yanlış anahtarla 401', async () => {
	const env = ortam();
	for (const [yol, yontem] of [['/liste', 'GET'], ['/ozet', 'GET'], ['/kayit/1', 'DELETE']]) {
		assert.equal((await calistir(oku(yol, yontem, null), env)).status, 401, yol + ' anahtarsız');
		assert.equal((await calistir(oku(yol, yontem, 'yanlis-anahtar-yanlis-anahtar'), env)).status, 401, yol + ' yanlış');
	}
	// Başlık biçimi bozuk / Basic şeması:
	const basic = new Request(ADRES + '/liste', { headers: { Authorization: 'Basic ' + ANAHTAR } });
	assert.equal((await calistir(basic, env)).status, 401);
	// Anahtar tanımsız ya da kısa → kimse giremez:
	assert.equal((await calistir(oku('/liste'), { ...env, OKUMA_ANAHTARI: undefined })).status, 401);
	assert.equal((await calistir(oku('/liste', 'GET', 'kisa'), { ...env, OKUMA_ANAHTARI: 'kisa' })).status, 401);
});

test('RAPOR_ANAHTARI yalnız okur, silemez; tanımsızsa hiçbir şey açmaz', async () => {
	const RAPOR = 'rapor-anahtari-yalniz-okuma-16+';
	const env = { ...ortam(), RAPOR_ANAHTARI: RAPOR };
	await calistir(gonder(gecerliGovde()), env);
	for (const yol of ['/liste', '/ozet', '/mac/liste', '/mac/ozet']) {
		assert.equal((await calistir(oku(yol, 'GET', RAPOR), env)).status, 200, yol);
	}
	assert.equal((await calistir(oku('/kayit/1', 'DELETE', RAPOR), env)).status, 401);
	assert.equal(env.DB.sql('SELECT COUNT(*) AS n FROM geribildirim')[0].n, 1);
	// Asıl anahtar yine her yerde geçer:
	assert.equal((await calistir(oku('/liste'), env)).status, 200);
	// RAPOR_ANAHTARI tanımlı değilse ya da kısaysa onunla girilmez:
	assert.equal((await calistir(oku('/liste', 'GET', RAPOR), ortam())).status, 401);
	assert.equal((await calistir(oku('/liste', 'GET', 'kisa'), { ...ortam(), RAPOR_ANAHTARI: 'kisa' })).status, 401);
	assert.equal((await calistir(oku('/kayit/1', 'DELETE'), env)).status, 200);
});

test('/liste: doğru anahtarla kayıtlar, sonra/sonraId/limit', async () => {
	const env = ortam();
	for (let i = 0; i < 5; i++) {
		await istekIsle(gonder(gecerliGovde({ metin: `kayıt ${i}` }), {}, `203.0.113.${i + 1}`), env, ctx(), { simdi: new Date(SIMDI.getTime() + i * 1000) });
	}
	let y = await calistir(oku('/liste'), env);
	assert.equal(y.status, 200);
	assert.match(y.headers.get('Content-Type'), /application\/json/);
	const hepsi = await y.json();
	assert.equal(hepsi.length, 5);
	assert.deepEqual(Object.keys(hepsi[0]), ['id', 'alinma', 'metin', 'puan', 'konu', 'sampiyon', 'dil', 'modSurumu', 'macId', 'kaynak']);
	assert.equal(hepsi[0].metin, 'kayıt 0');
	// limit
	assert.equal((await (await calistir(oku('/liste?limit=2'), env)).json()).length, 2);
	assert.equal((await (await calistir(oku('/liste?limit=99999'), env)).json()).length, 5); // 500'e kırpılır
	assert.equal((await calistir(oku('/liste?limit=abc'), env)).status, 400);
	// sonra
	const sonra = (await (await calistir(oku('/liste?sonra=2026-11-18T14:03:23.123Z'), env)).json()).map((r) => r.metin);
	assert.deepEqual(sonra, ['kayıt 3', 'kayıt 4']);
	assert.equal((await calistir(oku('/liste?sonra=dun'), env)).status, 400);
	// sonraId
	const idyle = await (await calistir(oku(`/liste?sonraId=${hepsi[2].id}`), env)).json();
	assert.deepEqual(idyle.map((r) => r.metin), ['kayıt 3', 'kayıt 4']);
	assert.equal((await calistir(oku('/liste?sonraId=x'), env)).status, 400);
});

test('/ozet: konu, puan, sürüm ve şampiyon sayıları', async () => {
	const env = ortam();
	const ekle = (veri, ip) => calistir(gonder(gecerliGovde(veri), {}, ip), env);
	await ekle({ konu: 'denge', puan: 4, sampiyon: 'a' }, '203.0.113.1');
	await ekle({ konu: 'denge', puan: 2, sampiyon: 'a', modSurumu: '0.52.0' }, '203.0.113.2');
	await ekle({ konu: 'hata', puan: 0, sampiyon: '' }, '203.0.113.3');
	const y = await calistir(oku('/ozet'), env);
	assert.equal(y.status, 200);
	const o = await y.json();
	assert.equal(o.toplam, 3);
	assert.deepEqual(o.konu, { denge: 2, hata: 1 });
	assert.deepEqual(o.puan, { 0: 1, 2: 1, 4: 1 });
	assert.deepEqual(o.modSurumu, { '0.51.0': 2, '0.52.0': 1 });
	assert.deepEqual(o.sampiyon, { a: 2, '(yok)': 1 });
	assert.equal(o.ortalamaPuan, 3); // puan verilmeyen (0) ortalamaya girmez
	// Boş veritabanı da çalışır:
	const bos = await (await calistir(oku('/ozet'), ortam())).json();
	assert.equal(bos.toplam, 0);
	assert.equal(bos.ortalamaPuan, null);
});

test('DELETE /kayit/<id>: siler, ikinci kez 404; yanlış kimlik biçimi 404', async () => {
	const env = ortam();
	await calistir(gonder(gecerliGovde()), env);
	const id = env.DB.sql('SELECT id FROM geribildirim')[0].id;
	assert.equal((await calistir(oku(`/kayit/${id}`, 'DELETE'), env)).status, 200);
	assert.equal(env.DB.sql('SELECT COUNT(*) AS n FROM geribildirim')[0].n, 0);
	assert.equal((await calistir(oku(`/kayit/${id}`, 'DELETE'), env)).status, 404);
	assert.equal((await calistir(oku('/kayit/abc', 'DELETE'), env)).status, 404);
	assert.equal((await calistir(oku('/kayit/', 'DELETE'), env)).status, 404);
});

test('kök sayfa düz metin, veri yok; başka yol/yöntem 404/405', async () => {
	const env = ortam();
	await calistir(gonder(gecerliGovde({ metin: 'gizli-metin-123' })), env);
	const k = await calistir(new Request(ADRES + '/'), env);
	assert.equal(k.status, 200);
	assert.match(k.headers.get('Content-Type'), /text\/plain/);
	const metin = await k.text();
	assert.match(metin, /MineLeague feedback endpoint/);
	assert.match(metin, /Gizlilik bildirimi modun içinde/); // gizlilik bildirimi mod içinde (geri bildirim penceresi → Gizlilik)
	assert.ok(!metin.includes('gizli-metin-123'));
	// GIZLILIK_ADRESI verilmişse eklenir
	assert.match(await (await calistir(new Request(ADRES + '/'), { ...env, GIZLILIK_ADRESI: 'https://ornek.com/gizlilik' })).text(), /https:\/\/ornek\.com\/gizlilik/);
	assert.equal((await calistir(new Request(ADRES + '/baska'), env)).status, 404);
	assert.equal((await calistir(new Request(ADRES + '/admin'), env)).status, 404);
	assert.equal((await calistir(new Request(ADRES + '/', { method: 'PUT' }), env)).status, 405);
	assert.equal((await calistir(new Request(ADRES + '/', { method: 'DELETE' }), env)).status, 405);
	assert.equal((await calistir(oku('/liste', 'POST'), env)).status, 405);
	assert.equal((await calistir(oku('/ozet', 'DELETE'), env)).status, 405);
	assert.equal((await calistir(oku('/kayit/1', 'GET'), env)).status, 405);
	// CORS başlığı verilmez (tarayıcıdan çağrılamaz)
	assert.equal(k.headers.get('Access-Control-Allow-Origin'), null);
});

test('zamanlanmış temizlik: 365 günden eski kayıtlar ve eski sayaçlar silinir, yenisi kalır', async () => {
	const env = ortam();
	const eski = new Date(SIMDI.getTime() - 366 * 86400000);
	const sinirda = new Date(SIMDI.getTime() - 364 * 86400000);
	await istekIsle(gonder(gecerliGovde({ metin: 'eski' }), {}, '203.0.113.1'), env, ctx(), { simdi: eski });
	await istekIsle(gonder(gecerliGovde({ metin: 'sınırda' }), {}, '203.0.113.2'), env, ctx(), { simdi: sinirda });
	await istekIsle(gonder(gecerliGovde({ metin: 'yeni' }), {}, '203.0.113.3'), env, ctx(), { simdi: SIMDI });
	const bugun = SIMDI.toISOString().slice(0, 10);
	// Her kabul, o güne ait olmayan sayaçları sildiği için bugünkü istekle eskiler gitmiştir; yine de cron'u dene:
	env.DB.sql("INSERT INTO hiz_sayac (anahtar, pencere, gun, sayi) VALUES ('x', 'G2020-01-01', '2020-01-01', 5)");
	const r = await zamanlanmisIsle(env, SIMDI);
	assert.equal(r.silinenKayit, 1);
	assert.ok(r.silinenSayac >= 1);
	assert.deepEqual(env.DB.sql('SELECT metin FROM geribildirim ORDER BY id').map((x) => x.metin), ['sınırda', 'yeni']);
	assert.ok(env.DB.sql('SELECT gun FROM hiz_sayac').every((x) => x.gun >= bugun));
});

test('her kabul eski sayaçları da temizler (cron kurulmasa da sayaç birikmez)', async () => {
	const env = ortam();
	await istekIsle(gonder(gecerliGovde(), {}, '203.0.113.1'), env, ctx(), { simdi: SIMDI });
	assert.equal(env.DB.sql('SELECT COUNT(*) AS n FROM hiz_sayac')[0].n, 3); // saat + gün + genel
	await istekIsle(gonder(gecerliGovde(), {}, '203.0.113.1'), env, ctx(), { simdi: saatSonra(24) });
	assert.ok(env.DB.sql('SELECT gun FROM hiz_sayac').every((x) => x.gun === '2026-11-19'));
});

test('tek dosya paketi çalışır ve aynı davranır', async () => {
	const kod = tekDosyaUret(KOK);
	assert.ok(!/^import /m.test(kod), 'import kalmamalı');
	assert.equal(kod.match(/export default/g).length, 1);
	const modul = await import('data:text/javascript;base64,' + Buffer.from(kod).toString('base64'));
	assert.equal(typeof modul.default.fetch, 'function');
	assert.equal(typeof modul.default.scheduled, 'function');
	const env = ortam();
	const y = await modul.default.fetch(gonder(gecerliGovde()), env, ctx());
	assert.equal(y.status, 201);
	assert.equal(env.DB.sql('SELECT COUNT(*) AS n FROM geribildirim')[0].n, 1);
	// scheduled bozuk olmadan çalışır
	let beklenen;
	await modul.default.scheduled({}, env, { waitUntil: (p) => (beklenen = p) });
	await beklenen;
});

test('schema.sql ve wrangler.toml.ornek IP/UA için alan içermez, yer tutucular duruyor', () => {
	const sema = readFileSync(join(KOK, 'schema.sql'), 'utf8').toLowerCase();
	const sutunSatirlari = sema.split('\n').filter((s) => /^\s+\w+\s+(text|integer)/.test(s)).join('\n');
	for (const yasak of ['ip ', 'user_agent', 'ua ', 'ulke', 'uuid', 'ad ']) assert.ok(!sutunSatirlari.includes(yasak), yasak);
	const toml = readFileSync(join(KOK, 'wrangler.toml.ornek'), 'utf8');
	assert.match(toml, /<VERITABANI_KIMLIGI>/);
	assert.match(toml, /<CLOUDFLARE_HESAP_KIMLIGI>/);
	assert.ok(!toml.includes(TUZ));
});
