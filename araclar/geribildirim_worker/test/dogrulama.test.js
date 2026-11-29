// Saf fonksiyonlar: şema doğrulaması, metin temizleme, IP biçimleme, sabit zamanlı karşılaştırma.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { geribildirimDogrula, metinTemizle, ipBicimle, ipAnahtari, sabitZamanliEsit, kullaniciAjaniGecerliMi } from '../src/mantik.js';
import { gecerliGovde } from '../yardim/yardimci.js';

const hataKodu = (govde) => {
	const s = geribildirimDogrula(govde);
	assert.equal(s.ok, false, 'reddedilmeliydi');
	return s;
};

test('geçerli gövde kabul edilir ve alanlar taşınır', () => {
	const s = geribildirimDogrula(gecerliGovde());
	assert.equal(s.ok, true);
	assert.equal(s.kayit.puan, 4);
	assert.equal(s.kayit.konu, 'denge');
	assert.equal(s.kayit.macId, '2026-11-18_1403');
});

test('isteğe bağlı alanlar yoksa kabul: sampiyon, dil, macId', () => {
	const g = gecerliGovde();
	delete g.veri.sampiyon;
	delete g.veri.dil;
	delete g.veri.macId;
	const s = geribildirimDogrula(g);
	assert.equal(s.ok, true);
	assert.deepEqual([s.kayit.sampiyon, s.kayit.dil, s.kayit.macId], ['', '', null]);
	g.veri.macId = null; // null da "yok" sayılır
	assert.equal(geribildirimDogrula(g).ok, true);
});

test('bilinmeyen alan reddedilir (üst düzey ve veri içinde)', () => {
	assert.equal(hataKodu({ ...gecerliGovde(), ekstra: 1 }).hata, 'bilinmeyen_alan');
	assert.equal(hataKodu(gecerliGovde({ uuid: 'x' })).hata, 'bilinmeyen_alan');
	assert.equal(hataKodu(JSON.parse('{"tur":"geribildirim","veri":{"__proto__":{"a":1}}}')).hata, 'bilinmeyen_alan');
});

test('yanlış tür reddedilir', () => {
	assert.equal(hataKodu({ ...gecerliGovde(), tur: 'mac' }).hata, 'gecersiz_tur');
	assert.equal(hataKodu({ veri: gecerliGovde().veri }).hata, 'gecersiz_tur');
});

test('gövde nesne değilse ya da veri nesne değilse ret', () => {
	for (const g of [null, [], 'x', 5]) assert.equal(hataKodu(g).hata, 'govde_nesne_degil');
	assert.equal(hataKodu({ tur: 'geribildirim', veri: [] }).hata, 'gecersiz_veri');
});

test('uzun metin reddedilir, tam 1000 karakter kabul', () => {
	assert.equal(hataKodu(gecerliGovde({ metin: 'a'.repeat(1001) })).hata, 'cok_uzun');
	assert.equal(geribildirimDogrula(gecerliGovde({ metin: 'a'.repeat(1000) })).ok, true);
});

test('yanlış konu / kaynak / puan / tür tipleri reddedilir', () => {
	assert.equal(hataKodu(gecerliGovde({ konu: 'sikayet' })).alan, 'konu');
	assert.equal(hataKodu(gecerliGovde({ kaynak: 'web' })).alan, 'kaynak');
	for (const p of [-1, 6, 4.5, '4', null, NaN]) assert.equal(hataKodu(gecerliGovde({ puan: p })).alan, 'puan', String(p));
	assert.equal(hataKodu(gecerliGovde({ metin: 5 })).alan, 'metin');
});

test('eksik zorunlu alan reddedilir', () => {
	for (const k of ['metin', 'puan', 'konu', 'modSurumu', 'kaynak']) {
		const g = gecerliGovde();
		delete g.veri[k];
		const s = hataKodu(g);
		assert.equal(s.hata, 'eksik_alan');
		assert.equal(s.alan, k);
	}
});

test('şampiyon, dil, sürüm, maç kimliği biçimleri', () => {
	assert.equal(hataKodu(gecerliGovde({ sampiyon: 'Ahri' })).alan, 'sampiyon'); // büyük harf yok
	assert.equal(hataKodu(gecerliGovde({ sampiyon: 'a'.repeat(41) })).alan, 'sampiyon');
	assert.equal(hataKodu(gecerliGovde({ dil: 'turkce_cok_uzun' })).alan, 'dil');
	assert.equal(hataKodu(gecerliGovde({ modSurumu: '1'.repeat(21) })).alan, 'modSurumu');
	assert.equal(hataKodu(gecerliGovde({ modSurumu: '<script>' })).alan, 'modSurumu');
	assert.equal(hataKodu(gecerliGovde({ macId: 'a b' })).alan, 'macId');
	assert.equal(hataKodu(gecerliGovde({ macId: 'a'.repeat(65) })).alan, 'macId');
	assert.equal(geribildirimDogrula(gecerliGovde({ sampiyon: '', modSurumu: '0.51.0+26.3' })).ok, true);
});

test('boş metin + puan 0 reddedilir; boş metin + puan>0 ve metin + puan 0 kabul', () => {
	assert.equal(hataKodu(gecerliGovde({ metin: '', puan: 0 })).hata, 'bos_geribildirim');
	assert.equal(hataKodu(gecerliGovde({ metin: ' \n\t\u200B ', puan: 0 })).hata, 'bos_geribildirim'); // temizlenince boş
	assert.equal(geribildirimDogrula(gecerliGovde({ metin: '', puan: 3 })).ok, true);
	assert.equal(geribildirimDogrula(gecerliGovde({ metin: 'selam', puan: 0 })).ok, true);
});

test('metin temizleme: denetim karakterleri, satır sonu, kırpma', () => {
	assert.equal(metinTemizle('  merhaba\u0000 dünya\u0007  '), 'merhaba dünya');
	assert.equal(metinTemizle('a\r\nb\rc'), 'a\nb\nc');
	assert.equal(metinTemizle('a\t\tb'), 'a  b');
	assert.equal(metinTemizle('a\n\n\n\n\nb'), 'a\n\nb');
	assert.equal(metinTemizle('a\u202Eb\u200Bc\uFEFFd'), 'abcd'); // yön değiştiren / sıfır genişlik
	assert.equal(metinTemizle('a\uD800b'), 'ab'); // eşsiz vekil
	assert.equal(metinTemizle('😀 şğü İ'), '😀 şğü İ'); // geçerli Unicode korunur
});

test('IP biçimleme: IPv4 aynen, IPv6 /64, v4-eşlemeli, boş', () => {
	assert.equal(ipBicimle('203.0.113.7'), '203.0.113.7');
	assert.equal(ipBicimle('2001:db8:1:2:3:4:5:6'), '2001:0db8:0001:0002::/64');
	assert.equal(ipBicimle('2001:db8:1:2:aaaa:bbbb:cccc:dddd'), ipBicimle('2001:DB8:1:2::1'));
	assert.equal(ipBicimle('2001:db8::1'), '2001:0db8:0000:0000::/64');
	assert.equal(ipBicimle('::1'), '0000:0000:0000:0000::/64');
	assert.equal(ipBicimle('::ffff:198.51.100.9'), '198.51.100.9');
	assert.equal(ipBicimle(''), 'bilinmiyor');
	assert.equal(ipBicimle(null), 'bilinmiyor');
	assert.equal(ipBicimle('not:an:ip:::::x'), 'not:an:ip:::::x'); // bozuk: olduğu gibi (yine de özetlenir)
});

test('IP anahtarı: özet, ham IP içermez, tuz ve güne bağlı', async () => {
	const a = await ipAnahtari('203.0.113.7', 'tuz-bir-uzun-tuz-16ch', '2026-11-18');
	assert.match(a, /^[0-9a-f]{64}$/);
	assert.ok(!a.includes('203'));
	assert.equal(a, await ipAnahtari('203.0.113.7', 'tuz-bir-uzun-tuz-16ch', '2026-11-18'));
	assert.notEqual(a, await ipAnahtari('203.0.113.7', 'tuz-bir-uzun-tuz-16ch', '2026-11-19')); // gün değişince
	assert.notEqual(a, await ipAnahtari('203.0.113.7', 'baska-tuz-baska-tuz-1', '2026-11-18'));
	assert.notEqual(a, await ipAnahtari('203.0.113.8', 'tuz-bir-uzun-tuz-16ch', '2026-11-18'));
});

test('sabit zamanlı eşitlik', async () => {
	assert.equal(await sabitZamanliEsit('abc', 'abc'), true);
	assert.equal(await sabitZamanliEsit('abc', 'abd'), false);
	assert.equal(await sabitZamanliEsit('abc', 'abcd'), false);
	assert.equal(await sabitZamanliEsit('', 'a'), false);
});

test('User-Agent biçimi', () => {
	assert.equal(kullaniciAjaniGecerliMi('MineLeague/0.51.0'), true);
	assert.equal(kullaniciAjaniGecerliMi('MineLeague/?'), true);
	for (const u of [null, '', 'Mozilla/5.0', 'MineLeague', 'MineLeague/', 'MineLeague/1.0 extra', 'Java-http-client/25', 'mineleague/1.0'])
		assert.equal(kullaniciAjaniGecerliMi(u), false, String(u));
});
