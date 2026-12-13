// Maç verisi alıcısı (docs/arge/12_mac_verisi_toplama.md §4, §6): şema, boyut, hız sınırı, yineleme, okuma, temizlik.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { DatabaseSync } from 'node:sqlite';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';
import { istekIsle, macDogrula, zamanlanmisIsle, SINIRLAR } from '../src/mantik.js';
import { tekDosyaUret } from '../betik/tek-dosya.js';
import { ADRES, SIMDI, ctx, gecerliGovde, gecerliMac, gonder, oku, ortam } from '../yardim/yardimci.js';

const KOK = join(dirname(fileURLToPath(import.meta.url)), '..');
const calistir = (istek, env, secenek = { simdi: SIMDI }) => istekIsle(istek, env, ctx(), secenek);
const saatSonra = (n) => new Date(SIMDI.getTime() + n * 3600_000);
const macSayisi = (env) => env.DB.sql('SELECT COUNT(*) AS n FROM mac')[0].n;
const bayt = (x) => new TextEncoder().encode(x).length;
/** Aynı maçın yinelenmeyen kopyası (sureSn farklı). */
const farkli = (i, veri = {}) => gecerliMac({ sureSn: 300 + i, ...veri });

/** `degistir(govde)` gövdeyi bozar; doğrulama { hata, alan } ile reddetmeli. */
function reddet(degistir, hata, alan) {
	const g = gecerliMac();
	degistir(g);
	const s = macDogrula(g);
	assert.equal(s.ok, false, `reddedilmeliydi: ${hata} ${alan}`);
	assert.equal(s.hata, hata, `${alan}: ${JSON.stringify(s)}`);
	if (alan !== undefined) assert.equal(s.alan, alan);
}
function kabul(degistir) {
	const g = gecerliMac();
	degistir(g);
	const s = macDogrula(g);
	assert.equal(s.ok, true, JSON.stringify(s));
	return s.kayit;
}

// ---- Şema ---------------------------------------------------------------------------------------------------------
test('ornek/mac.json geçerli: 10 oyuncu, olaylar; saklanan veri gövdeyle aynı', () => {
	const g = gecerliMac();
	assert.equal(g.veri.oyuncular.length, 10);
	assert.ok(g.veri.olaylar.length > 20);
	for (const tur of ['oldurme', 'kule', 'inhibitor', 'epik']) assert.ok(g.veri.olaylar.some((o) => o.tur === tur), tur);
	const s = macDogrula(g);
	assert.equal(s.ok, true, JSON.stringify(s));
	assert.deepEqual(s.kayit, g.veri);
});

test('her düzeyde bilinmeyen alan → bilinmeyen_alan (alan yolu ile)', () => {
	reddet((g) => (g.ekstra = 1), 'bilinmeyen_alan', 'ekstra');
	reddet((g) => (g.veri.macId = '2026-11-20_1403'), 'bilinmeyen_alan', 'macId'); // eski göndericinin alanı
	reddet((g) => (g.veri.takimlar.yesil = g.veri.takimlar.mavi), 'bilinmeyen_alan', 'takimlar.yesil');
	reddet((g) => (g.veri.takimlar.mavi.ejderRuhu = 1), 'bilinmeyen_alan', 'takimlar.mavi.ejderRuhu');
	reddet((g) => (g.veri.oyuncular[3].ping = 40), 'bilinmeyen_alan', 'oyuncular[3].ping');
	reddet((g) => (g.veri.olaylar[0].x = 12), 'bilinmeyen_alan', 'olaylar[0].x');
	reddet((g) => (g.veri.olaylar.find((o) => o.tur === 'epik').olduren = 'kurt_avci'), 'bilinmeyen_alan'); // epikte olduren yok
	reddet((g) => (g.veri.olaylar.find((o) => o.tur === 'kule').canavar = 'baron'), 'bilinmeyen_alan');
	reddet((g) => (g.veri = JSON.parse(JSON.stringify(g.veri).replace('{"bicim"', '{"__proto__":{"a":1},"bicim"'))), 'bilinmeyen_alan', '__proto__');
});

test('UUID, oyuncu adı ya da kimlik taşıyan alanlar reddedilir', () => {
	reddet((g) => (g.veri.oyuncular[0].ad = 'Steve'), 'bilinmeyen_alan', 'oyuncular[0].ad');
	reddet((g) => (g.veri.oyuncular[0].uuid = '069a79f4-44e9-4726-a5be-fca90e38aaf5'), 'bilinmeyen_alan', 'oyuncular[0].uuid');
	reddet((g) => (g.veri.olaylar[0].kiran = '069a79f4-44e9-4726-a5be-fca90e38aaf5'), 'bilinmeyen_alan'); // yerel kayıttaki alan
	// Şemaya uyan ama UUID'ye benzeyen değerler (tiresiz UUID [a-z0-9_]'ya uyar):
	reddet((g) => (g.veri.oyuncular[2].sampiyon = '069a79f444e94726a5befca90e38aaf5'), 'kimlik_benzeri', 'oyuncular[2].sampiyon');
	reddet((g) => (g.veri.oyuncular[2].runler = 'a,069a79f4-44e9-4726-a5be-fca90e38aaf5'), 'kimlik_benzeri', 'oyuncular[2].runler');
	reddet((g) => (g.veri.oyuncular[2].esyalar = ['x069a79f444e94726a5befca90e38aaf5']), 'kimlik_benzeri', 'oyuncular[2].esyalar[0]');
	const ol = (g) => g.veri.olaylar.findIndex((o) => o.tur === 'oldurme' && o.olduren);
	reddet((g) => (g.veri.olaylar[ol(g)].olduren = '069a79f444e94726a5befca90e38aaf5'), 'kimlik_benzeri');
	reddet((g) => (g.veri.olaylar[ol(g)].olen = '069a79f4-44e9-4726-a5be-fca90e38aaf5'), 'gecersiz_alan'); // tire şampiyon kimliğinde yok
	reddet((g) => (g.veri.oyuncular[0].sampiyon = 'Steve'), 'gecersiz_alan', 'oyuncular[0].sampiyon'); // büyük harf
	reddet((g) => (g.veri.sunucu = 'oyun.ornek.com'), 'gecersiz_alan', 'sunucu');
});

test('eksik zorunlu alan → eksik_alan; null olabilenler yoksa null sayılır', () => {
	reddet((g) => delete g.veri.kazanan, 'eksik_alan', 'kazanan');
	reddet((g) => delete g.veri.takimlar.kirmizi, 'eksik_alan', 'takimlar.kirmizi');
	reddet((g) => delete g.veri.takimlar.mavi.baron, 'eksik_alan', 'takimlar.mavi.baron');
	reddet((g) => delete g.veri.oyuncular[9].cevrimici, 'eksik_alan', 'oyuncular[9].cevrimici');
	reddet((g) => delete g.veri.oyuncular[9].rol, 'eksik_alan', 'oyuncular[9].rol');
	reddet((g) => delete g.veri.olaylar[0].sn, 'eksik_alan', 'olaylar[0].sn');
	// Gson null alanı yazmayabilir: botZorluk/takim/koridor/olduren yoksa null
	const k = kabul((g) => {
		g.veri.botSayisi = 0;
		delete g.veri.botZorluk;
		const kule = g.veri.olaylar.find((o) => o.tur === 'kule');
		delete kule.takim;
		delete kule.koridor;
		const olum = g.veri.olaylar.find((o) => o.tur === 'oldurme');
		delete olum.olduren;
	});
	assert.equal(k.botZorluk, null);
	const kule = k.olaylar.find((o) => o.tur === 'kule');
	assert.deepEqual([kule.takim, kule.koridor], [null, null]);
	assert.equal(k.olaylar.find((o) => o.tur === 'oldurme').olduren, null);
});

test('sınır dışı değerler ve yanlış türler reddedilir', () => {
	const o = (alan, deger, yol = alan) => [(g) => (g.veri[alan] = deger), yol];
	const oy = (alan, deger) => [(g) => (g.veri.oyuncular[1][alan] = deger), `oyuncular[1].${alan}`];
	const durumlar = [
		o('bicim', 2), o('bicim', '1'), o('bicim', 1.5),
		o('modSurumu', '0.56'), o('modSurumu', '0.56.0-' + 'a'.repeat(21)), o('modSurumu', 'v0.56.0'), o('modSurumu', '1.2.3-beta+abc'),
		o('mcSurumu', 'a'.repeat(17)), o('mcSurumu', ''), o('mcSurumu', '26 3'),
		o('gun', '2026-13-01'), o('gun', '2026-02-30'), o('gun', '20-11-2026'), o('gun', '2026-11-20T10:00'),
		o('sureSn', 299), o('sureSn', 14401), o('sureSn', 1987.5), o('sureSn', '1987'),
		o('kazanan', 'yesil'), o('kazanan', null),
		o('insanSayisi', 0), o('insanSayisi', 21), o('botSayisi', 21), o('botSayisi', -1),
		o('botZorluk', 'Orta'), o('botZorluk', 'a'.repeat(17)), o('botZorluk', null),
		o('sunucu', '3F2A9C41D07BE865'), o('sunucu', '3f2a9c41d07be86'), o('sunucu', 12345),
		o('takimlar', []), o('oyuncular', []), o('oyuncular', {}), o('olaylar', null),
		[(g) => (g.veri.takimlar.mavi.kule = 1000), 'takimlar.mavi.kule'],
		[(g) => (g.veri.takimlar.kirmizi.oldurme = -1), 'takimlar.kirmizi.oldurme'],
		oy('bot', 'true'), oy('kazandi', 1), oy('takim', 'yesil'), oy('seviye', 0), oy('seviye', 31),
		oy('oldurme', 10000), oy('olum', -1), oy('asist', 1.5), oy('minyon', 10000), oy('totemKoyulan', 10000), oy('totemKirilan', '3'),
		oy('altin', 1000000), oy('sampiyonHasari', 100000000), oy('alinanHasar', -5), oy('iyilestirme', 1e9),
		oy('sampiyon', ''), oy('sampiyon', 'a'.repeat(33)), oy('rol', 'Ust'), oy('rol', 'a'.repeat(17)),
		oy('esyalar', Array(9).fill('uzun_kilic')), oy('esyalar', 'uzun_kilic'),
		oy('runler', 'a'.repeat(201)), oy('runler', 'Fatih'), oy('runler', null), oy('runOneri', 'evet'),
		oy('buyuler', ['sicrama', 'carpma', 'tutusturma']), oy('cevrimici', null),
		[(g) => (g.veri.oyuncular[1].esyalar = ['Uzun Kılıç']), 'oyuncular[1].esyalar[0]'],
		[(g) => (g.veri.oyuncular[1].buyuler = ['a'.repeat(33)]), 'oyuncular[1].buyuler[0]'],
		[(g) => (g.veri.oyuncular[1] = 'kurt_avci'), 'oyuncular[1]'],
		[(g) => (g.veri.olaylar[0].sn = 14401), 'olaylar[0].sn'],
		[(g) => (g.veri.olaylar[0].tur = 'gol'), 'olaylar[0].tur'],
		[(g) => (g.veri.olaylar[0].takim = 'yesil'), 'olaylar[0].takim'],
		[(g) => (g.veri.olaylar[0] = null), 'olaylar[0]'],
	];
	const ilk = (g, tur) => g.veri.olaylar.findIndex((x) => x.tur === tur);
	durumlar.push(
		[(g) => (g.veri.olaylar[ilk(g, 'kule')].koridor = 'a'.repeat(17)), null],
		[(g) => (g.veri.olaylar[ilk(g, 'kule')].yapi = ''), null],
		[(g) => (g.veri.olaylar[ilk(g, 'epik')].canavar = 'ejder:ates'), null], // ':' sözleşmede yok
		[(g) => (g.veri.olaylar[ilk(g, 'oldurme')].asist = 10), null],
	);
	for (const [degistir, alan] of durumlar) reddet(degistir, 'gecersiz_alan', alan ?? undefined);
	// Çok fazla oyuncu / olay
	reddet((g) => (g.veri.oyuncular = Array(21).fill(g.veri.oyuncular[0])), 'gecersiz_alan', 'oyuncular');
	reddet((g) => (g.veri.olaylar = Array(401).fill(g.veri.olaylar[0])), 'gecersiz_alan', 'olaylar');
	// Bot varken botZorluk null olamaz, bot yokken dolu olamaz
	reddet((g) => (g.veri.botZorluk = null), 'gecersiz_alan', 'botZorluk');
	reddet((g) => (g.veri.botSayisi = 0), 'gecersiz_alan', 'botZorluk');
	// Üst düzey
	assert.equal(macDogrula([]).hata, 'govde_nesne_degil');
	assert.equal(macDogrula({ tur: 'mac', veri: [] }).hata, 'gecersiz_veri');
	assert.equal(macDogrula({ tur: 'geribildirim', veri: {} }).hata, 'gecersiz_tur');
});

test('sınır değerleri kabul edilir', () => {
	kabul((g) => Object.assign(g.veri, { sureSn: 300, insanSayisi: 20, botSayisi: 0, botZorluk: null, olaylar: [] }));
	kabul((g) => Object.assign(g.veri, { sureSn: 14400, modSurumu: '1.2.3-beta.1', mcSurumu: '26.3-rc1', gun: '2028-02-29' }));
	kabul((g) => (g.veri.oyuncular = Array(20).fill(g.veri.oyuncular[0])));
	kabul((g) => (g.veri.olaylar = Array(400).fill(g.veri.olaylar[0])));
	kabul((g) =>
		Object.assign(g.veri.oyuncular[0], {
			rol: '', runler: '', esyalar: [], buyuler: [], seviye: 30, altin: 999999,
			sampiyonHasari: 99999999, oldurme: 9999, totemKirilan: 0,
		}),
	);
	kabul((g) => Object.assign(g.veri.olaylar.find((o) => o.tur === 'kule'), { koridor: '', takim: null }));
	kabul((g) => Object.assign(g.veri.olaylar.find((o) => o.tur === 'oldurme'), { olduren: null, asist: 0, sn: 0 }));
});

// ---- İstekler -----------------------------------------------------------------------------------------------------
test('POST mac: 201 {ok:true,id}; satır yazılır, IP/UA saklanmaz', async () => {
	const env = ortam();
	const ip = '198.51.100.77';
	const y = await calistir(gonder(gecerliMac(), { 'User-Agent': 'MineLeague/9.8.7', 'CF-IPCountry': 'TR' }, ip), env);
	assert.equal(y.status, 201);
	const yanit = await y.json();
	assert.equal(yanit.ok, true);
	assert.ok(Number.isInteger(yanit.id) && yanit.id > 0);
	const s = env.DB.sql('SELECT * FROM mac')[0];
	assert.equal(s.id, yanit.id);
	assert.deepEqual(
		[s.alinma, s.gun, s.sunucu, s.mod_surumu, s.mc_surumu, s.sure_sn, s.kazanan, s.insan_sayisi, s.bot_sayisi, s.bot_zorluk],
		['2026-11-18T00:00:00.000Z', '2026-11-20', '3f2a9c41d07be865', '0.56.0', '26.3', 1987, 'mavi', 4, 6, 'orta'],
	);
	assert.match(s.kopya, /^[0-9a-f]{64}$/);
	assert.deepEqual(JSON.parse(s.veri), gecerliMac().veri);
	const dokum = JSON.stringify([env.DB.sql('SELECT * FROM mac'), env.DB.sql('SELECT * FROM hiz_sayac')]);
	for (const yasak of [ip, '198.51', '9.8.7', 'TR"']) assert.ok(!dokum.includes(yasak), yasak);
	// Geri bildirim tablosuna bir şey yazılmaz
	assert.equal(env.DB.sql('SELECT COUNT(*) AS n FROM geribildirim')[0].n, 0);
});

test('POST mac hataları {ok:false,hata,alan}; kayıt ve sayaç yok', async () => {
	const env = ortam();
	const g = gecerliMac();
	g.veri.oyuncular[4].isim = 'Ayşe';
	const y = await calistir(gonder(g), env);
	assert.equal(y.status, 400);
	assert.deepEqual(await y.json(), { ok: false, hata: 'bilinmeyen_alan', alan: 'oyuncular[4].isim' });
	const y2 = await calistir(gonder(gecerliMac({ sureSn: 120 })), env);
	assert.deepEqual(await y2.json(), { ok: false, hata: 'gecersiz_alan', alan: 'sureSn' });
	assert.equal(macSayisi(env), 0);
	assert.equal(env.DB.sql('SELECT COUNT(*) AS n FROM hiz_sayac')[0].n, 0);
	// User-Agent / içerik türü kuralları maçta da geçerli
	assert.equal((await calistir(gonder(gecerliMac(), { 'User-Agent': 'curl/8.0' }), env)).status, 403);
	assert.equal((await calistir(gonder(JSON.stringify(gecerliMac()), { 'Content-Type': 'text/plain' }), env)).status, 415);
});

test('boyut: maç 32768 bayta kadar kabul, üstü 413; geri bildirim sınırı 4096 kalır', async () => {
	const env = ortam();
	const tam = JSON.stringify(gecerliMac());
	assert.ok(bayt(tam) > SINIRLAR.govdeBayt, 'örnek 4 KB üstü olmalı');
	const dolgulu = tam + ' '.repeat(SINIRLAR.macGovdeBayt - bayt(tam));
	assert.equal(bayt(dolgulu), SINIRLAR.macGovdeBayt);
	assert.equal((await calistir(gonder(dolgulu), env)).status, 201);
	assert.equal((await calistir(gonder(dolgulu + ' '), env)).status, 413);
	// Content-Length 32 KB üstü: gövde okunmadan
	const buyuk = dolgulu + ' '.repeat(1000);
	const istek = gonder(buyuk, { 'Content-Length': String(bayt(buyuk)) });
	assert.equal((await calistir(istek, env)).status, 413);
	assert.equal(istek.bodyUsed, false);
	// Geri bildirim 4 KB'ı aşarsa (maç sınırının altında olsa da) 413
	const gb = JSON.stringify(gecerliGovde());
	assert.equal((await calistir(gonder(gb + ' '.repeat(SINIRLAR.govdeBayt - bayt(gb) + 1)), env)).status, 413);
	assert.equal((await calistir(gonder(gb + ' '.repeat(SINIRLAR.govdeBayt - bayt(gb))), env)).status, 201);
	// 4 KB üstü bozuk JSON → 413 (eski davranış), altı → 400
	assert.equal((await calistir(gonder('{"tur":"mac",' + ' '.repeat(5000)), env)).status, 413);
	assert.equal((await calistir(gonder('{"tur":"mac",'), env)).status, 400);
	assert.equal(macSayisi(env), 1);
});

test('yinelenen gövde bir kez kaydedilir (aynı id, 200); farklı maç yeni satır', async () => {
	const env = ortam();
	const a = await calistir(gonder(gecerliMac()), env);
	assert.equal(a.status, 201);
	const id = (await a.json()).id;
	// Aynı içerik, farklı anahtar sırası ve farklı IP: yine aynı maç
	const g = gecerliMac();
	const tersSira = { veri: Object.fromEntries(Object.entries(g.veri).reverse()), tur: 'mac' };
	tersSira.veri.oyuncular = g.veri.oyuncular.map((o) => Object.fromEntries(Object.entries(o).reverse()));
	const b = await calistir(gonder(tersSira, {}, '203.0.113.99'), env);
	assert.equal(b.status, 200);
	assert.deepEqual(await b.json(), { ok: true, id });
	assert.equal(macSayisi(env), 1);
	// sureSn farklı → farklı maç
	assert.equal((await calistir(gonder(gecerliMac({ sureSn: 1988 })), env)).status, 201);
	// oyuncu satırı farklı → farklı maç
	const c = gecerliMac();
	c.veri.oyuncular[0].altin += 1;
	assert.equal((await calistir(gonder(c), env)).status, 201);
	assert.equal(macSayisi(env), 3);
});

test('hız sınırı: aynı IP saatte 6 maç, 7. → 429 + Retry-After; sonraki saat açılır', async () => {
	const env = ortam();
	// Her biri farklı sunucu numarası: yalnız IP sınırı ölçülür
	const sunucu = (i) => (i + 1).toString(16).padStart(16, '0');
	for (let i = 0; i < SINIRLAR.macSaatlikIp; i++) assert.equal((await calistir(gonder(farkli(i, { sunucu: sunucu(i) })), env)).status, 201, `maç ${i}`);
	const y = await calistir(gonder(farkli(50, { sunucu: sunucu(50) })), env);
	assert.equal(y.status, 429);
	assert.deepEqual(await y.json(), { ok: false, hata: 'cok_istek' });
	const bekle = Number(y.headers.get('Retry-After'));
	assert.ok(bekle > 0 && bekle <= 3600, 'Retry-After ' + bekle);
	assert.equal(macSayisi(env), 6);
	// Başka IP etkilenmez; sonraki saatte aynı IP açılır
	assert.equal((await calistir(gonder(farkli(51, { sunucu: sunucu(51) }), {}, '203.0.113.200'), env)).status, 201);
	assert.equal((await calistir(gonder(farkli(52, { sunucu: sunucu(52) })), env, { simdi: saatSonra(1) })).status, 201);
});

test('hız sınırı: aynı IP günde 60 maç; gün dönünce açılır', async () => {
	const env2 = ortam();
	let n = 0;
	const sunucu = () => (++n).toString(16).padStart(16, '0');
	const sabah = new Date('2026-11-18T00:10:00Z');
	const saatte = (s) => new Date(sabah.getTime() + s * 3600_000);
	for (let saat = 0; saat < 10; saat++)
		for (let i = 0; i < SINIRLAR.macSaatlikIp; i++)
			assert.equal((await calistir(gonder(farkli(n, { sunucu: sunucu() })), env2, { simdi: saatte(saat) })).status, 201);
	const y = await calistir(gonder(farkli(n, { sunucu: sunucu() })), env2, { simdi: saatte(10) });
	assert.equal(y.status, 429);
	assert.ok(Number(y.headers.get('Retry-After')) > 3600, 'gün sonuna kadar');
	assert.equal((await calistir(gonder(farkli(n, { sunucu: sunucu() })), env2, { simdi: saatte(24) })).status, 201);
});

test('hız sınırı: aynı sunucu numarası saatte 6 maç (farklı IP\'lerden de)', async () => {
	const env = ortam();
	for (let i = 0; i < SINIRLAR.macSaatlikSunucu; i++) assert.equal((await calistir(gonder(farkli(i), {}, `203.0.113.${i + 1}`), env)).status, 201);
	const y = await calistir(gonder(farkli(40), {}, '203.0.113.40'), env);
	assert.equal(y.status, 429);
	assert.ok(Number(y.headers.get('Retry-After')) <= 3600);
	// Başka sunucu etkilenmez; aynı sunucu sonraki saatte açılır
	assert.equal((await calistir(gonder(farkli(41, { sunucu: 'abcdef0123456789' }), {}, '203.0.113.41'), env)).status, 201);
	assert.equal((await calistir(gonder(farkli(42), {}, '203.0.113.42'), env, { simdi: saatSonra(1) })).status, 201);
});

test('maç ve geri bildirim sayaçları ayrı; genel günlük maç sınırı', async () => {
	const env = ortam();
	for (let i = 0; i < SINIRLAR.macSaatlikIp; i++) await calistir(gonder(farkli(i, { sunucu: `${i}`.padStart(16, 'a') })), env);
	assert.equal((await calistir(gonder(farkli(9, { sunucu: 'f'.repeat(16) })), env)).status, 429);
	// Maç sınırı dolu IP geri bildirim gönderebilir
	assert.equal((await calistir(gonder(gecerliGovde()), env)).status, 201);
	// Geri bildirim sınırı dolu IP maç gönderebilir
	const env2 = ortam();
	for (let i = 0; i < SINIRLAR.saatlikIpKabul; i++) await calistir(gonder(gecerliGovde()), env2);
	assert.equal((await calistir(gonder(gecerliGovde()), env2)).status, 429);
	assert.equal((await calistir(gonder(gecerliMac()), env2)).status, 201);
	// Genel günlük üst sınır
	const env3 = ortam();
	const sinirlar = { ...SINIRLAR, macGunlukToplam: 2 };
	for (let i = 0; i < 2; i++)
		assert.equal((await calistir(gonder(farkli(i, { sunucu: `${i}`.padStart(16, 'b') }), {}, `203.0.113.${i + 1}`), env3, { simdi: SIMDI, sinirlar })).status, 201);
	assert.equal((await calistir(gonder(farkli(5, { sunucu: 'c'.repeat(16) }), {}, '203.0.113.50'), env3, { simdi: SIMDI, sinirlar })).status, 429);
});

// ---- Okuma --------------------------------------------------------------------------------------------------------
test('/mac/ozet ve /mac/liste yalnız anahtarla; yanlış yöntem 405', async () => {
	const env = ortam();
	await calistir(gonder(gecerliMac()), env);
	for (const yol of ['/mac/ozet', '/mac/liste', '/mac/liste?limit=1']) {
		assert.equal((await calistir(oku(yol, 'GET', null), env)).status, 401, yol + ' anahtarsız');
		const y = await calistir(oku(yol, 'GET', 'yanlis-anahtar-yanlis-anahtar'), env);
		assert.equal(y.status, 401, yol + ' yanlış');
		assert.ok(!(await y.text()).includes('kilic_ustasi'));
	}
	assert.equal((await calistir(oku('/mac/ozet', 'POST'), env)).status, 405);
	assert.equal((await calistir(oku('/mac/liste', 'DELETE'), env)).status, 405);
	assert.equal((await calistir(oku('/mac'), env)).status, 404);
	assert.equal((await calistir(oku('/mac/baska'), env)).status, 404);
	// POST /mac/... kabul adresi değil
	const yanlisAdres = new Request(ADRES + '/mac/ozet', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{}' });
	assert.equal((await calistir(yanlisAdres, env)).status, 405);
});

test('/mac/ozet: toplam, sunucu, insanlı, son 30 gün, şampiyon oynanma/kazanma, ortalama süre', async () => {
	const env = ortam();
	// Boş veritabanı
	const bos = await (await calistir(oku('/mac/ozet'), env)).json();
	assert.equal(bos.toplamMac, 0);
	assert.equal(bos.ortalamaSureSn, null);
	assert.deepEqual(bos.sampiyon, {});

	const eski = new Date(SIMDI.getTime() - 40 * 86400000);
	await calistir(gonder(gecerliMac(), {}, '203.0.113.1'), env, { simdi: eski }); // 1987 sn, 40 gün önce
	await calistir(gonder(gecerliMac({ sureSn: 2013 }), {}, '203.0.113.2'), env); // aynı sunucu
	const botsuz = gecerliMac({ sureSn: 1500, sunucu: '00000000000000aa', botSayisi: 0, botZorluk: null, insanSayisi: 2, kazanan: 'kirmizi' });
	botsuz.veri.oyuncular = [
		{ ...botsuz.veri.oyuncular[0], bot: false, takim: 'mavi', kazandi: false },
		{ ...botsuz.veri.oyuncular[6], bot: false, takim: 'kirmizi', kazandi: true },
	];
	await calistir(gonder(botsuz, {}, '203.0.113.3'), env);

	const o = await (await calistir(oku('/mac/ozet'), env)).json();
	assert.equal(o.toplamMac, 3);
	assert.equal(o.farkliSunucu, 2);
	assert.equal(o.insanliMac, 3);
	assert.equal(o.botsuzMac, 1);
	assert.deepEqual(o.son30Gun, { mac: 2, farkliSunucu: 2 });
	assert.equal(o.ortalamaSureSn, Math.round((1987 + 2013 + 1500) / 3));
	assert.equal(o.ortalamaInsan, Math.round(((4 + 4 + 2) / 3) * 100) / 100);
	// kilic_ustasi: 3 maç (insan), 2 kazanma; kurt_avci: 2 maç (bot), 2 kazanma; gece_avcisi: 3 maç (insan), 1 kazanma
	assert.deepEqual(o.sampiyon.kilic_ustasi, { oynanma: 3, kazanma: 2, kazanmaOrani: 0.667, insanOynanma: 3, insanKazanma: 2 });
	assert.deepEqual(o.sampiyon.kurt_avci, { oynanma: 2, kazanma: 2, kazanmaOrani: 1, insanOynanma: 0, insanKazanma: 0 });
	assert.deepEqual(o.sampiyon.gece_avcisi, { oynanma: 3, kazanma: 1, kazanmaOrani: 0.333, insanOynanma: 3, insanKazanma: 1 });
	assert.equal(Object.keys(o.sampiyon)[0], 'gece_avcisi'); // en çok oynanan önce (eşitlikte ada göre)
	assert.equal(o.enEski, eski.toISOString().slice(0, 10) + 'T00:00:00.000Z'); // alınma güne yuvarlı (F12)
});

test('/mac/liste: en yeniler önce, limit ve once ile sayfalama', async () => {
	const env = ortam();
	for (let i = 0; i < 5; i++) await calistir(gonder(farkli(i), {}, `203.0.113.${i + 1}`), env, { simdi: new Date(SIMDI.getTime() + i * 1000) });
	const hepsi = await (await calistir(oku('/mac/liste'), env)).json();
	assert.equal(hepsi.length, 5);
	assert.deepEqual(Object.keys(hepsi[0]), ['id', 'alinma', 'veri']);
	assert.deepEqual(hepsi.map((m) => m.veri.sureSn), [304, 303, 302, 301, 300]);
	assert.deepEqual(hepsi[4].veri, farkli(0).veri);
	const ilk2 = await (await calistir(oku('/mac/liste?limit=2'), env)).json();
	assert.deepEqual(ilk2.map((m) => m.veri.sureSn), [304, 303]);
	const sonraki = await (await calistir(oku(`/mac/liste?limit=2&once=${ilk2[1].id}`), env)).json();
	assert.deepEqual(sonraki.map((m) => m.veri.sureSn), [302, 301]);
	assert.equal((await (await calistir(oku('/mac/liste?limit=99999'), env)).json()).length, 5); // macListeEn'e kırpılır
	assert.equal((await calistir(oku('/mac/liste?limit=abc'), env)).status, 400);
	assert.equal((await calistir(oku('/mac/liste?once=-1'), env)).status, 400);
	assert.deepEqual(await (await calistir(oku('/mac/liste?once=1'), env)).json(), []);
});

// ---- Temizlik, göç, tek dosya -------------------------------------------------------------------------------------
test('zamanlanmış temizlik 365 günden eski maçları siler, yenileri kalır', async () => {
	const env = ortam();
	const gunOnce = (n) => new Date(SIMDI.getTime() - n * 86400000);
	await calistir(gonder(farkli(1), {}, '203.0.113.1'), env, { simdi: gunOnce(366) });
	await calistir(gonder(farkli(2), {}, '203.0.113.2'), env, { simdi: gunOnce(364) });
	await calistir(gonder(farkli(3), {}, '203.0.113.3'), env, { simdi: SIMDI });
	await calistir(gonder(gecerliGovde(), {}, '203.0.113.4'), env, { simdi: gunOnce(400) });
	const r = await zamanlanmisIsle(env, SIMDI);
	assert.equal(r.silinenMac, 1);
	assert.equal(r.silinenKayit, 1);
	assert.deepEqual(env.DB.sql('SELECT sure_sn FROM mac ORDER BY id').map((x) => x.sure_sn), [302, 303]);
	// Silinen maç yeniden gönderilirse yeni kayıt olur (yineleme özeti de silindi)
	assert.equal((await calistir(gonder(farkli(1), {}, '203.0.113.9'), env)).status, 201);
});

test('goc/002_mac.sql: schema.sql\'deki mac tablosuyla aynı, iki kez çalıştırmak zararsız', () => {
	const goc = readFileSync(join(KOK, 'goc', '002_mac.sql'), 'utf8');
	const sema = readFileSync(join(KOK, 'schema.sql'), 'utf8');
	const yapi = (db) => ({
		sutun: db.prepare("SELECT name, type, \"notnull\", pk FROM pragma_table_info('mac')").all().map((x) => ({ ...x })),
		indeks: db.prepare("SELECT name, \"unique\" FROM pragma_index_list('mac') ORDER BY name").all().map((x) => ({ ...x })),
	});
	// Eski kurulum: mac tablosu yok → göç → aynı yapı
	const eskiKurulum = new DatabaseSync(':memory:');
	eskiKurulum.exec(sema.slice(0, sema.indexOf('CREATE TABLE IF NOT EXISTS mac')));
	assert.equal(eskiKurulum.prepare("SELECT COUNT(*) AS n FROM sqlite_master WHERE name = 'mac'").get().n, 0);
	eskiKurulum.exec(goc);
	eskiKurulum.exec(goc);
	const yeni = new DatabaseSync(':memory:');
	yeni.exec(sema);
	assert.deepEqual(yapi(eskiKurulum), yapi(yeni));
	assert.ok(yapi(yeni).sutun.length >= 13);
	// Sütunlarda oyuncu/IP alanı yok
	for (const { name } of yapi(yeni).sutun) assert.ok(!/ip|uuid|ad$|isim|oyuncu_adi|adres/.test(name), name);
});

test('tek dosya paketi maç da alır', async () => {
	const kod = tekDosyaUret(KOK);
	const modul = await import('data:text/javascript;base64,' + Buffer.from(kod).toString('base64'));
	const env = ortam();
	const y = await modul.default.fetch(gonder(gecerliMac()), env, ctx());
	assert.equal(y.status, 201);
	assert.equal(macSayisi(env), 1);
	assert.equal((await modul.default.fetch(oku('/mac/ozet'), env, ctx())).status, 200);
});

test('isteğe bağlı mod: "aram" saklanır, yoksa alan yok, başka değer reddedilir (Ar-Ge 26 aşama 4)', () => {
	const klasik = macDogrula(gecerliMac());
	assert.equal(klasik.ok, true);
	assert.equal('mod' in klasik.kayit, false);
	const g = gecerliMac();
	g.veri.mod = 'aram';
	const aram = macDogrula(g);
	assert.equal(aram.ok, true);
	assert.equal(aram.kayit.mod, 'aram');
	const k = gecerliMac();
	k.veri.mod = 'klasik';
	const r = macDogrula(k);
	assert.equal(r.ok, false);
	assert.equal(r.alan, 'mod');
});
