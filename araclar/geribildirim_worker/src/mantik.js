// MineLeague geri bildirim alıcısı — iş mantığı.
//
// Bu dosya Worker çalışma ortamına bağlı değildir: doğrulama, temizleme, hız sınırı hesabı ve yetki saf fonksiyonlardır
// (node --test ile denenir); D1 yalnız `db` parametresiyle gelir. Worker girişi: worker.js.
//
// GİZLİLİK KURALI: ham IP adresi, kullanıcı adı, UUID, User-Agent ya da başka başlık HİÇBİR YERE yazılmaz
// (ne tabloya ne günlüğe). IP yalnız hız sınırı için, günlük değişen tuzla özetlenip kullanılır.

// ---- Sabitler (sayılar burada) ------------------------------------------------------------------------------------
export const SINIRLAR = Object.freeze({
	govdeBayt: 4096, // POST gövdesi en çok 4 KB
	metinUzunluk: 1000, // serbest metin en çok 1000 karakter
	saatlikIpKabul: 20, // aynı IP'den saatte en çok 20 kabul
	gunlukIpKabul: 100, // aynı IP'den günde en çok 100 kabul
	gunlukToplamKabul: 5000, // bütün dünyadan günde en çok 5000 kabul (taşkın koruması)
	saklamaGun: 365, // kayıtlar (geri bildirim + maç) 1 yıl sonra silinir
	listeVarsayilan: 100,
	listeEn: 500,
	// Maç verisi (docs/arge/12_mac_verisi_toplama.md §6). Sayaçları geri bildirimden ayrıdır.
	macGovdeBayt: 32768, // "tur":"mac" gövdesi en çok 32 KB
	macSaatlikIp: 6, // aynı IP özetinden saatte en çok 6 maç
	macGunlukIp: 60, // aynı IP özetinden günde en çok 60 maç
	macSaatlikSunucu: 6, // aynı `sunucu` numarasından saatte en çok 6 maç
	macGunlukToplam: 10000, // bütün dünyadan günde en çok 10000 maç (taşkın koruması)
	macListeVarsayilan: 50,
	macListeEn: 200,
});

const KONULAR = ['genel', 'denge', 'hata', 'oneri'];
const KAYNAKLAR = ['pencere', 'komut'];
const UST_ALANLAR = ['tur', 'veri'];
const VERI_ALANLARI = ['metin', 'puan', 'konu', 'sampiyon', 'dil', 'modSurumu', 'macId', 'kaynak'];
const ZORUNLU_ALANLAR = ['metin', 'puan', 'konu', 'modSurumu', 'kaynak'];

const SAMPIYON_RE = /^[a-z0-9_]{0,40}$/;
const DIL_RE = /^[A-Za-z0-9_-]{0,10}$/;
const SURUM_RE = /^[0-9A-Za-z.+_?-]{1,20}$/;
const MAC_ID_RE = /^[A-Za-z0-9_.:-]{1,64}$/;
// Bu bir GÜVENLİK ÖNLEMİ DEĞİL, yalnız gürültü süzgecidir: User-Agent'ı herkes taklit edebilir. Amaç, rastgele
// tarayıcı/tarayıcı-botu isteklerini daha en başta elemektir. Gerçek koruma: şema doğrulaması + hız sınırı.
const UA_RE = /^MineLeague\/[0-9A-Za-z.+_?-]{1,30}$/;

const KOK_METNI =
	'MineLeague feedback endpoint\n' +
	'This address only receives optional feedback that a player chooses to send after a match,\n' +
	'and anonymous end-of-match statistics from MineLeague servers (server owners and players can turn this off).\n' +
	'No names, UUIDs or IP addresses are stored. The privacy notice is shown inside the mod: feedback window -> Privacy.\n' +
	'Gizlilik bildirimi modun içinde gösterilir: geri bildirim penceresi -> Gizlilik.\n';

// ---- Küçük yardımcılar --------------------------------------------------------------------------------------------
const gunDamgasi = (d) => d.toISOString().slice(0, 10); // 2026-11-18
const saatDamgasi = (d) => d.toISOString().slice(0, 13); // 2026-11-18T14

const BASLIK = {
	'Cache-Control': 'no-store',
	'X-Content-Type-Options': 'nosniff',
};

function json(durum, nesne, ek = {}) {
	return new Response(JSON.stringify(nesne), {
		status: durum,
		headers: { 'Content-Type': 'application/json; charset=utf-8', ...BASLIK, ...ek },
	});
}

function duzMetin(durum, metin, ek = {}) {
	return new Response(metin, {
		status: durum,
		headers: { 'Content-Type': 'text/plain; charset=utf-8', ...BASLIK, ...ek },
	});
}

// Bütün hatalar aynı biçimde: { ok: false, hata, alan? } (§6 sözleşmesi; mod yalnız durum koduna bakar).
const hata = (durum, kod, ek = {}, alan) => json(durum, { ok: false, hata: kod, ...(alan ? { alan } : {}) }, ek);

function duzNesne(x) {
	return typeof x === 'object' && x !== null && !Array.isArray(x);
}

async function sha256(girdi) {
	return new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(girdi)));
}

const onaltilik = (bayt) => Array.from(bayt, (b) => b.toString(16).padStart(2, '0')).join('');

// ---- Metin temizleme ----------------------------------------------------------------------------------------------
// Denetim karakterleri, görünmez/yön değiştiren karakterler ve eşsiz vekil (lone surrogate) çiftleri atılır;
// satır sonları \n'ye çevrilir, sekme boşluk olur, 3+ boş satır 2'ye iner, baş/son boşluk kırpılır.
const DENETIM_RE = /[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F-\u009F\u200B-\u200F\u2028\u2029\u202A-\u202E\u2060-\u2064\u2066-\u2069\uFEFF]/g;
const YETIM_VEKIL_RE = /[\uD800-\uDBFF](?![\uDC00-\uDFFF])|(?<![\uD800-\uDBFF])[\uDC00-\uDFFF]/g;

export function metinTemizle(s) {
	return s
		.replace(/\r\n?/g, '\n')
		.replace(/\t/g, ' ')
		.replace(YETIM_VEKIL_RE, '')
		.replace(DENETIM_RE, '')
		.replace(/ +\n/g, '\n') // satır sonundaki boşluklar
		.replace(/\n{3,}/g, '\n\n')
		.trim();
}

// ---- Şema doğrulaması ---------------------------------------------------------------------------------------------
// Dönüş: { ok: true, kayit } ya da { ok: false, hata: '<kod>', alan?: '<alan>' }.
export function geribildirimDogrula(govde) {
	const ret = (kod, alan) => ({ ok: false, hata: kod, ...(alan ? { alan } : {}) });
	if (!duzNesne(govde)) return ret('govde_nesne_degil');
	for (const k of Object.keys(govde)) if (!UST_ALANLAR.includes(k)) return ret('bilinmeyen_alan');
	if (govde.tur !== 'geribildirim') return ret('gecersiz_tur', 'tur');
	const v = govde.veri;
	if (!duzNesne(v)) return ret('gecersiz_veri', 'veri');
	for (const k of Object.keys(v)) if (!VERI_ALANLARI.includes(k)) return ret('bilinmeyen_alan');
	for (const k of ZORUNLU_ALANLAR) if (v[k] === undefined) return ret('eksik_alan', k);

	if (typeof v.metin !== 'string') return ret('gecersiz_alan', 'metin');
	if (v.metin.length > SINIRLAR.metinUzunluk) return ret('cok_uzun', 'metin');
	if (!Number.isInteger(v.puan) || v.puan < 0 || v.puan > 5) return ret('gecersiz_alan', 'puan');
	if (typeof v.konu !== 'string' || !KONULAR.includes(v.konu)) return ret('gecersiz_alan', 'konu');
	if (typeof v.kaynak !== 'string' || !KAYNAKLAR.includes(v.kaynak)) return ret('gecersiz_alan', 'kaynak');
	if (typeof v.modSurumu !== 'string' || !SURUM_RE.test(v.modSurumu)) return ret('gecersiz_alan', 'modSurumu');

	const sampiyon = v.sampiyon === undefined ? '' : v.sampiyon;
	if (typeof sampiyon !== 'string' || !SAMPIYON_RE.test(sampiyon)) return ret('gecersiz_alan', 'sampiyon');
	const dil = v.dil === undefined ? '' : v.dil;
	if (typeof dil !== 'string' || !DIL_RE.test(dil)) return ret('gecersiz_alan', 'dil');
	const macId = v.macId === undefined || v.macId === null ? null : v.macId;
	if (macId !== null && (typeof macId !== 'string' || !MAC_ID_RE.test(macId))) return ret('gecersiz_alan', 'macId');

	const metin = metinTemizle(v.metin);
	if (metin === '' && v.puan === 0) return ret('bos_geribildirim');

	return { ok: true, kayit: { metin, puan: v.puan, konu: v.konu, sampiyon, dil, modSurumu: v.modSurumu, macId, kaynak: v.kaynak } };
}

export const kullaniciAjaniGecerliMi = (ua) => typeof ua === 'string' && UA_RE.test(ua);

// ---- Maç verisi şeması (docs/arge/12_mac_verisi_toplama.md §6; burada olmayan alan reddedilir) ------------------
const TAKIMLAR = ['mavi', 'kirmizi'];
const MAC_VERI_ALANLARI = ['bicim', 'modSurumu', 'mcSurumu', 'gun', 'sureSn', 'kazanan', 'insanSayisi', 'botSayisi', 'botZorluk', 'sunucu', 'takimlar', 'oyuncular', 'olaylar'];
const TAKIM_ALANLARI = ['oldurme', 'kule', 'inhibitor', 'ejder', 'baron'];
const OYUNCU_ALANLARI = [
	'bot', 'takim', 'kazandi', 'sampiyon', 'rol', 'seviye', 'oldurme', 'olum', 'asist', 'minyon', 'altin',
	'sampiyonHasari', 'alinanHasar', 'iyilestirme', 'totemKoyulan', 'totemKirilan', 'esyalar', 'runler', 'runOneri', 'buyuler', 'cevrimici',
];
const OLAY_ALANLARI = {
	kule: ['sn', 'tur', 'takim', 'yapi', 'koridor'],
	inhibitor: ['sn', 'tur', 'takim', 'yapi', 'koridor'],
	epik: ['sn', 'tur', 'takim', 'canavar'],
	oldurme: ['sn', 'tur', 'takim', 'olen', 'olduren', 'asist'],
};
// Değeri null olabilen alanlar yoksa null sayılır (Gson varsayılanı null alanı hiç yazmaz); diğer bütün alanlar zorunlu.
const NULL_OLABILIR = ['botZorluk', 'takim', 'koridor', 'olduren'];

const MAC_SURUM_RE = /^\d+\.\d+\.\d+([-+.][0-9A-Za-z.-]{1,20})?$/;
const MC_SURUM_RE = /^[0-9A-Za-z.+-]{1,16}$/;
const GUN_RE = /^\d{4}-\d{2}-\d{2}$/;
const ZORLUK_RE = /^[a-z_]{1,16}$/;
const SUNUCU_RE = /^[0-9a-f]{16}$/;
const SAMPIYON_KIMLIK_RE = /^[a-z0-9_]{1,32}$/;
const ROL_RE = /^[a-z_]{0,16}$/;
const ESYA_RE = /^[a-z0-9_]{1,40}$/;
const RUN_RE = /^[a-z0-9_,;:|-]{0,200}$/;
const BUYU_RE = /^[a-z0-9_]{1,32}$/;
const YAPI_RE = /^[a-z_]{1,24}$/;
const KORIDOR_RE = /^[a-z_]{0,16}$/;
const CANAVAR_RE = /^[a-z_]{1,32}$/;
// Ek güvenlik ağı (§2: oyuncu kimliği hiç yok): şemaya uysa bile UUID'ye benzeyen değer (32 onaltılık hane ya da
// tireli UUID) içeren metin reddedilir. Gerçek kimliklerde (şampiyon, eşya, rün) böyle bir dizi olmaz.
const KIMLIK_RE = /[0-9a-f]{32}|[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/i;

class MacHatasi {
	constructor(hata, alan) {
		this.hata = hata;
		this.alan = alan;
	}
}
const red = (kod, alan) => {
	throw new MacHatasi(kod, alan);
};
const yolEkle = (yol, ad) => (yol ? `${yol}.${ad}` : ad);

/** Nesnenin anahtarları tam olarak `izinli` (eksik → eksik_alan, fazla → bilinmeyen_alan). Null olabilenler yoksa null olur. */
function alanlariDenetle(x, izinli, yol) {
	if (!duzNesne(x)) red('gecersiz_alan', yol);
	for (const k of Object.keys(x)) if (!izinli.includes(k)) red('bilinmeyen_alan', yolEkle(yol, String(k).slice(0, 40)));
	const sonuc = {};
	for (const k of izinli) {
		if (Object.prototype.hasOwnProperty.call(x, k)) sonuc[k] = x[k];
		else if (NULL_OLABILIR.includes(k)) sonuc[k] = null;
		else red('eksik_alan', yolEkle(yol, k));
	}
	return sonuc;
}
function tamSayi(v, alt, ust, yol) {
	if (!Number.isInteger(v) || v < alt || v > ust) red('gecersiz_alan', yol);
	return v;
}
function metinAlan(v, re, yol) {
	if (typeof v !== 'string' || !re.test(v)) red('gecersiz_alan', yol);
	if (KIMLIK_RE.test(v)) red('kimlik_benzeri', yol);
	return v;
}
function mantiksal(v, yol) {
	if (typeof v !== 'boolean') red('gecersiz_alan', yol);
	return v;
}
function takimAlan(v, yol, nullOlabilir = false) {
	if (nullOlabilir && v === null) return null;
	if (!TAKIMLAR.includes(v)) red('gecersiz_alan', yol);
	return v;
}
function dizi(v, en, yol, alt = 0) {
	if (!Array.isArray(v) || v.length < alt || v.length > en) red('gecersiz_alan', yol);
	return v;
}
function gercekGun(v, yol) {
	if (typeof v !== 'string' || !GUN_RE.test(v)) red('gecersiz_alan', yol);
	const t = new Date(v + 'T00:00:00Z');
	if (Number.isNaN(t.getTime()) || t.toISOString().slice(0, 10) !== v) red('gecersiz_alan', yol); // 2026-02-30 gibi
	return v;
}

function takimDenetle(x, yol) {
	const t = alanlariDenetle(x, TAKIM_ALANLARI, yol);
	const s = {};
	for (const k of TAKIM_ALANLARI) s[k] = tamSayi(t[k], 0, 999, yolEkle(yol, k));
	return s;
}

function oyuncuDenetle(x, yol) {
	const o = alanlariDenetle(x, OYUNCU_ALANLARI, yol);
	const y = (k) => yolEkle(yol, k);
	const s = {
		bot: mantiksal(o.bot, y('bot')),
		takim: takimAlan(o.takim, y('takim')),
		kazandi: mantiksal(o.kazandi, y('kazandi')),
		sampiyon: metinAlan(o.sampiyon, SAMPIYON_KIMLIK_RE, y('sampiyon')),
		rol: metinAlan(o.rol, ROL_RE, y('rol')),
		seviye: tamSayi(o.seviye, 1, 30, y('seviye')),
	};
	for (const k of ['oldurme', 'olum', 'asist', 'minyon']) s[k] = tamSayi(o[k], 0, 9999, y(k));
	s.altin = tamSayi(o.altin, 0, 999999, y('altin'));
	for (const k of ['sampiyonHasari', 'alinanHasar', 'iyilestirme']) s[k] = tamSayi(o[k], 0, 99999999, y(k));
	for (const k of ['totemKoyulan', 'totemKirilan']) s[k] = tamSayi(o[k], 0, 9999, y(k));
	s.esyalar = dizi(o.esyalar, 8, y('esyalar')).map((e, i) => metinAlan(e, ESYA_RE, `${y('esyalar')}[${i}]`));
	s.runler = metinAlan(o.runler, RUN_RE, y('runler'));
	s.runOneri = mantiksal(o.runOneri, y('runOneri'));
	s.buyuler = dizi(o.buyuler, 2, y('buyuler')).map((b, i) => metinAlan(b, BUYU_RE, `${y('buyuler')}[${i}]`));
	s.cevrimici = mantiksal(o.cevrimici, y('cevrimici'));
	return s;
}

function olayDenetle(x, yol) {
	if (!duzNesne(x)) red('gecersiz_alan', yol);
	const izinli = Object.prototype.hasOwnProperty.call(OLAY_ALANLARI, x.tur) ? OLAY_ALANLARI[x.tur] : null;
	if (izinli === null) red('gecersiz_alan', yolEkle(yol, 'tur'));
	const o = alanlariDenetle(x, izinli, yol);
	const y = (k) => yolEkle(yol, k);
	const s = { sn: tamSayi(o.sn, 0, 14400, y('sn')), tur: o.tur, takim: takimAlan(o.takim, y('takim'), true) };
	if (o.tur === 'kule' || o.tur === 'inhibitor') {
		s.yapi = metinAlan(o.yapi, YAPI_RE, y('yapi'));
		s.koridor = o.koridor === null ? null : metinAlan(o.koridor, KORIDOR_RE, y('koridor'));
	} else if (o.tur === 'epik') {
		s.canavar = metinAlan(o.canavar, CANAVAR_RE, y('canavar'));
	} else {
		s.olen = metinAlan(o.olen, SAMPIYON_KIMLIK_RE, y('olen'));
		s.olduren = o.olduren === null ? null : metinAlan(o.olduren, SAMPIYON_KIMLIK_RE, y('olduren'));
		s.asist = tamSayi(o.asist, 0, 9, y('asist'));
	}
	return s;
}

/**
 * `{"tur":"mac","veri":{...}}` için katı şema. Dönüş: { ok: true, kayit } ya da { ok: false, hata, alan? }.
 * kayit.veri = yalnız sözleşme alanlarından, sabit sırayla yeniden kurulmuş nesne (saklanan JSON budur).
 */
export function macDogrula(govde) {
	try {
		if (!duzNesne(govde)) red('govde_nesne_degil');
		for (const k of Object.keys(govde)) if (!UST_ALANLAR.includes(k)) red('bilinmeyen_alan', String(k).slice(0, 40));
		if (govde.tur !== 'mac') red('gecersiz_tur', 'tur');
		if (!duzNesne(govde.veri)) red('gecersiz_veri', 'veri');
		const v = alanlariDenetle(govde.veri, MAC_VERI_ALANLARI, '');
		const botSayisi = tamSayi(v.botSayisi, 0, 20, 'botSayisi');
		// "bot yoksa null, yoksa ≤ 16 karakter"
		let botZorluk = null;
		if (botSayisi === 0) {
			if (v.botZorluk !== null) red('gecersiz_alan', 'botZorluk');
		} else botZorluk = metinAlan(v.botZorluk, ZORLUK_RE, 'botZorluk');
		const veri = {
			bicim: tamSayi(v.bicim, 1, 1, 'bicim'),
			modSurumu: metinAlan(v.modSurumu, MAC_SURUM_RE, 'modSurumu'),
			mcSurumu: metinAlan(v.mcSurumu, MC_SURUM_RE, 'mcSurumu'),
			gun: gercekGun(v.gun, 'gun'),
			sureSn: tamSayi(v.sureSn, 300, 14400, 'sureSn'),
			kazanan: takimAlan(v.kazanan, 'kazanan'),
			insanSayisi: tamSayi(v.insanSayisi, 1, 20, 'insanSayisi'),
			botSayisi,
			botZorluk,
			sunucu: metinAlan(v.sunucu, SUNUCU_RE, 'sunucu'),
			takimlar: null,
			oyuncular: null,
			olaylar: null,
		};
		const t = alanlariDenetle(v.takimlar, TAKIMLAR, 'takimlar');
		veri.takimlar = { mavi: takimDenetle(t.mavi, 'takimlar.mavi'), kirmizi: takimDenetle(t.kirmizi, 'takimlar.kirmizi') };
		veri.oyuncular = dizi(v.oyuncular, 20, 'oyuncular', 1).map((o, i) => oyuncuDenetle(o, `oyuncular[${i}]`));
		veri.olaylar = dizi(v.olaylar, 400, 'olaylar').map((o, i) => olayDenetle(o, `olaylar[${i}]`));
		return { ok: true, kayit: veri };
	} catch (e) {
		if (e instanceof MacHatasi) return { ok: false, hata: e.hata, ...(e.alan ? { alan: e.alan } : {}) };
		throw e;
	}
}

/** Yinelenen gövdeyi tanımak için: SHA-256(sunucu | gun | sureSn | oyuncular). Kimlik değil, içerik özeti. */
export async function macKopyaAnahtari(veri) {
	return onaltilik(await sha256(`${veri.sunucu}|${veri.gun}|${veri.sureSn}|${JSON.stringify(veri.oyuncular)}`));
}

// ---- IP → hız sınırı anahtarı -------------------------------------------------------------------------------------
// IPv6 için ilk 64 bit (/64) kullanılır: tek bir bağlantının içinde adres döndürerek sınırı aşmak zorlaşır.
export function ipBicimle(ip) {
	if (typeof ip !== 'string' || ip === '') return 'bilinmiyor';
	const v4 = /^::ffff:(\d{1,3}(?:\.\d{1,3}){3})$/i.exec(ip);
	if (v4) return v4[1];
	if (!ip.includes(':')) return ip;
	const parcalar = ip.split('::');
	if (parcalar.length > 2) return ip;
	const sol = parcalar[0] === '' ? [] : parcalar[0].split(':');
	const sag = parcalar.length === 2 && parcalar[1] !== '' ? parcalar[1].split(':') : [];
	if (parcalar.length === 1 ? sol.length !== 8 : sol.length + sag.length > 7) return ip;
	const tam = parcalar.length === 1 ? sol : [...sol, ...Array(8 - sol.length - sag.length).fill('0'), ...sag];
	if (!tam.every((g) => /^[0-9a-fA-F]{1,4}$/.test(g))) return ip;
	return tam.slice(0, 4).map((g) => g.toLowerCase().padStart(4, '0')).join(':') + '::/64';
}

/** Ham IP saklanmaz: SHA-256(tuz | gün | IP). Tuz her gün (tarih katıldığı için) değişir. */
export async function ipAnahtari(ip, tuz, gun) {
	return onaltilik(await sha256(`${tuz}|${gun}|${ipBicimle(ip)}`));
}

// ---- Hız sınırı ---------------------------------------------------------------------------------------------------
const SAY_SQL =
	'INSERT INTO hiz_sayac (anahtar, pencere, gun, sayi) VALUES (?, ?, ?, 1) ' +
	'ON CONFLICT (anahtar, pencere) DO UPDATE SET sayi = sayi + 1 RETURNING sayi';

async function say(db, anahtar, pencere, gun) {
	const r = await db.prepare(SAY_SQL).bind(anahtar, pencere, gun).all();
	return Number(r.results[0].sayi);
}

/** Sonraki saat/gün başına kaç saniye var (Retry-After için). */
function beklemeSn(simdi, birim) {
	const sonraki = new Date(simdi);
	if (birim === 'saat') sonraki.setUTCMinutes(60, 0, 0);
	else sonraki.setUTCHours(24, 0, 0, 0);
	return Math.max(1, Math.ceil((sonraki - simdi) / 1000));
}

/**
 * Sayaçları bir artırır, sınır aşıldıysa { izin: false, neden, beklemeSn } döner.
 * Sınır aşan istekler de sayacı artırır (saldırgan sınırdayken bile kendini erkenden kilitler; zararsız).
 */
export async function hizKontrol(db, ipOzeti, simdi, sinirlar = SINIRLAR) {
	const gun = gunDamgasi(simdi);
	if ((await say(db, ipOzeti, 'S' + saatDamgasi(simdi), gun)) > sinirlar.saatlikIpKabul)
		return { izin: false, neden: 'saatlik', beklemeSn: beklemeSn(simdi, 'saat') };
	if ((await say(db, ipOzeti, 'G' + gun, gun)) > sinirlar.gunlukIpKabul)
		return { izin: false, neden: 'gunluk', beklemeSn: beklemeSn(simdi, 'gun') };
	if ((await say(db, '*', 'G' + gun, gun)) > sinirlar.gunlukToplamKabul)
		return { izin: false, neden: 'toplam', beklemeSn: beklemeSn(simdi, 'gun') };
	return { izin: true };
}

/**
 * Maç sayaçları (geri bildirimden ayrı: pencere öneki 'M'). IP özeti saatte/günde, `sunucu` numarası saatte, genel günde.
 * `sunucu` zaten kaydın içinde giden rastgele numaradır; sayaç anahtarı olarak bir gün durur.
 */
export async function macHizKontrol(db, ipOzeti, sunucu, simdi, sinirlar = SINIRLAR) {
	const gun = gunDamgasi(simdi);
	const saat = 'MS' + saatDamgasi(simdi);
	if ((await say(db, ipOzeti, saat, gun)) > sinirlar.macSaatlikIp) return { izin: false, neden: 'saatlik', beklemeSn: beklemeSn(simdi, 'saat') };
	if ((await say(db, ipOzeti, 'MG' + gun, gun)) > sinirlar.macGunlukIp) return { izin: false, neden: 'gunluk', beklemeSn: beklemeSn(simdi, 'gun') };
	if ((await say(db, 'sunucu:' + sunucu, saat, gun)) > sinirlar.macSaatlikSunucu)
		return { izin: false, neden: 'sunucu', beklemeSn: beklemeSn(simdi, 'saat') };
	if ((await say(db, '*', 'MG' + gun, gun)) > sinirlar.macGunlukToplam) return { izin: false, neden: 'toplam', beklemeSn: beklemeSn(simdi, 'gun') };
	return { izin: true };
}

// ---- Yetki (okuma anahtarı) ---------------------------------------------------------------------------------------
/** Sabit zamanlı karşılaştırma: iki girdi de SHA-256'ya çevrilir (uzunluk sızmaz), baytlar XOR ile toplanır. */
export async function sabitZamanliEsit(a, b) {
	const [x, y] = await Promise.all([sha256(String(a)), sha256(String(b))]);
	let fark = 0;
	for (let i = 0; i < x.length; i++) fark |= x[i] ^ y[i];
	return fark === 0;
}

/**
 * `Authorization: Bearer <anahtar>`. OKUMA_ANAHTARI her uçta geçer (okuma + silme). İsteğe bağlı RAPOR_ANAHTARI yalnız okuma
 * uçlarında geçer, silemez (zamanlanmış rapor ajanları için). Anahtar tanımsız ya da 16 karakterden kısaysa reddedilir.
 */
export async function yetkiliMi(request, env, yalnizOkuma = false) {
	const m = /^Bearer\s+(\S+)$/i.exec(request.headers.get('Authorization') || '');
	if (!m) return false;
	const anahtarlar = yalnizOkuma ? [env.OKUMA_ANAHTARI, env.RAPOR_ANAHTARI] : [env.OKUMA_ANAHTARI];
	let gecti = false;
	for (const anahtar of anahtarlar) {
		if (typeof anahtar !== 'string' || anahtar.length < 16) continue;
		if (await sabitZamanliEsit(m[1], anahtar)) gecti = true;
	}
	return gecti;
}

// ---- Gövde okuma (sınırlı) ----------------------------------------------------------------------------------------
/** Önce Content-Length'e bakar (gövdeyi okumadan), sonra okurken sınırı da uygular. { durum } ya da { metin } döner. */
export async function govdeOku(request, sinir = SINIRLAR.govdeBayt) {
	const bildirilen = request.headers.get('Content-Length');
	if (bildirilen !== null) {
		if (!/^\d{1,12}$/.test(bildirilen)) return { durum: 400, hata: 'gecersiz_uzunluk' };
		if (Number(bildirilen) > sinir) return { durum: 413, hata: 'govde_cok_buyuk' };
	}
	if (!request.body) return { durum: 400, hata: 'bos_govde' };
	const okuyucu = request.body.getReader();
	const parcalar = [];
	let toplam = 0;
	for (;;) {
		const { done, value } = await okuyucu.read();
		if (done) break;
		toplam += value.byteLength;
		if (toplam > sinir) {
			await okuyucu.cancel();
			return { durum: 413, hata: 'govde_cok_buyuk' };
		}
		parcalar.push(value);
	}
	const bayt = new Uint8Array(toplam);
	let konum = 0;
	for (const p of parcalar) {
		bayt.set(p, konum);
		konum += p.byteLength;
	}
	try {
		return { metin: new TextDecoder('utf-8', { fatal: true }).decode(bayt), bayt: toplam };
	} catch {
		return { durum: 400, hata: 'gecersiz_utf8' };
	}
}

function jsonMi(request) {
	const [tur, ...ek] = (request.headers.get('Content-Type') || '').split(';');
	if (tur.trim().toLowerCase() !== 'application/json') return false;
	for (const e of ek) {
		const m = /^\s*charset\s*=\s*"?([^"\s]+)"?\s*$/i.exec(e);
		if (m && m[1].toLowerCase() !== 'utf-8') return false;
	}
	return true;
}

// ---- Alma ---------------------------------------------------------------------------------------------------------
// Tek adres, iki tür: gövde en çok macGovdeBayt okunur (Content-Length bundan büyükse okunmadan 413), "tur" "mac"
// değilse geri bildirimin kendi sınırı (govdeBayt) uygulanır. Böylece geri bildirim sınırı değişmez.
async function gonderimAl(request, env, ctx, simdi, sinirlar) {
	if (!env.DB || typeof env.TUZ !== 'string' || env.TUZ.length < 16) return hata(500, 'yapilandirma');
	if (!kullaniciAjaniGecerliMi(request.headers.get('User-Agent'))) return hata(403, 'gecersiz_istemci');
	if (!jsonMi(request)) return hata(415, 'yalniz_json');

	const g = await govdeOku(request, Math.max(sinirlar.govdeBayt, sinirlar.macGovdeBayt));
	if (g.durum) return hata(g.durum, g.hata);
	let nesne;
	try {
		nesne = JSON.parse(g.metin);
	} catch {
		return g.bayt > sinirlar.govdeBayt ? hata(413, 'govde_cok_buyuk') : hata(400, 'gecersiz_json');
	}
	const macMi = duzNesne(nesne) && nesne.tur === 'mac';
	if (!macMi && g.bayt > sinirlar.govdeBayt) return hata(413, 'govde_cok_buyuk');
	return macMi ? macKaydet(nesne, request, env, ctx, simdi, sinirlar) : geribildirimKaydet(nesne, request, env, ctx, simdi, sinirlar);
}

function sayacTemizligi(env, ctx, gun) {
	// Eski sayaçlar (dünün ve öncesi) sessizce silinir; cron da aynısını yapar.
	const temizlik = eskiSayaclariSil(env.DB, gun).catch(() => {});
	if (ctx && typeof ctx.waitUntil === 'function') ctx.waitUntil(temizlik);
	else return temizlik;
}

async function geribildirimKaydet(nesne, request, env, ctx, simdi, sinirlar) {
	const d = geribildirimDogrula(nesne);
	if (!d.ok) return hata(400, d.hata, {}, d.alan);

	try {
		const gun = gunDamgasi(simdi);
		const ozet = await ipAnahtari(request.headers.get('CF-Connecting-IP'), env.TUZ, gun);
		const hiz = await hizKontrol(env.DB, ozet, simdi, sinirlar);
		if (!hiz.izin) return hata(429, 'cok_istek', { 'Retry-After': String(hiz.beklemeSn) });
		const k = d.kayit;
		await env.DB.prepare(
			'INSERT INTO geribildirim (alinma, metin, puan, konu, sampiyon, dil, mod_surumu, mac_id, kaynak) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)',
		)
			.bind(simdi.toISOString(), k.metin, k.puan, k.konu, k.sampiyon, k.dil, k.modSurumu, k.macId, k.kaynak)
			.run();
		await sayacTemizligi(env, ctx, gun);
		return json(201, { tamam: true });
	} catch (e) {
		console.error('depo hatası:', e && e.message); // yalnız hata iletisi; istek bilgisi yazılmaz
		return hata(500, 'depo');
	}
}

const MAC_EKLE_SQL =
	'INSERT INTO mac (alinma, gun, sunucu, mod_surumu, mc_surumu, sure_sn, kazanan, insan_sayisi, bot_sayisi, bot_zorluk, kopya, veri) ' +
	'VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (kopya) DO NOTHING RETURNING id';

/** 201 {ok, id}; aynı gövde daha önce kaydedildiyse yeni satır yazılmaz, 200 {ok, id} (eski kayıt) döner. */
async function macKaydet(nesne, request, env, ctx, simdi, sinirlar) {
	const d = macDogrula(nesne);
	if (!d.ok) return hata(400, d.hata, {}, d.alan);

	try {
		const v = d.kayit;
		const gun = gunDamgasi(simdi);
		const ozet = await ipAnahtari(request.headers.get('CF-Connecting-IP'), env.TUZ, gun);
		const hiz = await macHizKontrol(env.DB, ozet, v.sunucu, simdi, sinirlar);
		if (!hiz.izin) return hata(429, 'cok_istek', { 'Retry-After': String(hiz.beklemeSn) });
		const kopya = await macKopyaAnahtari(v);
		// alınma GÜNE yuvarlanır (F12): veri maç biter bitmez geldiği için tam an maçın bitiş saatini verirdi; gizlilik metni "saat yok" der
		const r = await env.DB.prepare(MAC_EKLE_SQL)
			.bind(gun + 'T00:00:00.000Z', v.gun, v.sunucu, v.modSurumu, v.mcSurumu, v.sureSn, v.kazanan, v.insanSayisi, v.botSayisi, v.botZorluk, kopya, JSON.stringify(v))
			.all();
		await sayacTemizligi(env, ctx, gun);
		if (r.results.length > 0) return json(201, { ok: true, id: Number(r.results[0].id) });
		const eski = await env.DB.prepare('SELECT id FROM mac WHERE kopya = ?').bind(kopya).first('id');
		return json(200, { ok: true, id: Number(eski) });
	} catch (e) {
		console.error('depo hatası:', e && e.message);
		return hata(500, 'depo');
	}
}

// ---- Okuma / silme (yalnız anahtarla) -----------------------------------------------------------------------------
async function liste(url, db) {
	const sonra = url.searchParams.get('sonra');
	const sonraId = url.searchParams.get('sonraId');
	const limit = url.searchParams.get('limit');
	let sonraIso = '';
	if (sonra !== null) {
		const t = Date.parse(sonra);
		if (Number.isNaN(t)) return hata(400, 'gecersiz_sonra');
		sonraIso = new Date(t).toISOString();
	}
	if (sonraId !== null && !/^\d{1,15}$/.test(sonraId)) return hata(400, 'gecersiz_sonraId');
	let en = SINIRLAR.listeVarsayilan;
	if (limit !== null) {
		if (!/^\d{1,9}$/.test(limit)) return hata(400, 'gecersiz_limit');
		en = Math.min(Math.max(Number(limit), 1), SINIRLAR.listeEn);
	}
	const r = await db
		.prepare(
			'SELECT id, alinma, metin, puan, konu, sampiyon, dil, mod_surumu AS modSurumu, mac_id AS macId, kaynak ' +
				'FROM geribildirim WHERE alinma > ? AND id > ? ORDER BY id ASC LIMIT ?',
		)
		.bind(sonraIso, sonraId === null ? 0 : Number(sonraId), en)
		.all();
	return json(200, r.results);
}

async function ozet(db) {
	const sorgu = (kolon) =>
		db.prepare(`SELECT ${kolon} AS ad, COUNT(*) AS sayi FROM geribildirim GROUP BY ${kolon} ORDER BY sayi DESC, ad ASC`);
	const [genel, konu, puan, surum, sampiyon] = await db.batch([
		db.prepare(
			'SELECT COUNT(*) AS toplam, MIN(alinma) AS enEski, MAX(alinma) AS enYeni, ' +
				'AVG(CASE WHEN puan > 0 THEN puan END) AS ortalamaPuan FROM geribildirim',
		),
		sorgu('konu'),
		sorgu('puan'),
		sorgu('mod_surumu'),
		sorgu('sampiyon'),
	]);
	const sozluk = (r) => Object.fromEntries(r.results.map((x) => [x.ad === '' ? '(yok)' : String(x.ad), x.sayi]));
	const g = genel.results[0];
	return json(200, {
		toplam: g.toplam,
		enEski: g.enEski,
		enYeni: g.enYeni,
		ortalamaPuan: g.ortalamaPuan === null ? null : Math.round(g.ortalamaPuan * 100) / 100,
		konu: sozluk(konu),
		puan: sozluk(puan),
		modSurumu: sozluk(surum),
		sampiyon: sozluk(sampiyon),
	});
}

async function sil(id, db) {
	const r = await db.prepare('DELETE FROM geribildirim WHERE id = ?').bind(Number(id)).run();
	const n = (r.meta && r.meta.changes) || 0;
	return n > 0 ? json(200, { silindi: n }) : hata(404, 'kayit_yok');
}

// ---- Maç okuma (yalnız anahtarla) --------------------------------------------------------------------------------
/** En yeniler önce. `once=<id>` o kayıttan eskileri getirir (sayfalama: son satırın id'si), `limit` en çok macListeEn. */
async function macListe(url, db) {
	const once = url.searchParams.get('once');
	const limit = url.searchParams.get('limit');
	if (once !== null && !/^\d{1,15}$/.test(once)) return hata(400, 'gecersiz_once');
	let en = SINIRLAR.macListeVarsayilan;
	if (limit !== null) {
		if (!/^\d{1,9}$/.test(limit)) return hata(400, 'gecersiz_limit');
		en = Math.min(Math.max(Number(limit), 1), SINIRLAR.macListeEn);
	}
	const r = await db
		.prepare('SELECT id, alinma, veri FROM mac WHERE id < ? ORDER BY id DESC LIMIT ?')
		.bind(once === null ? Number.MAX_SAFE_INTEGER : Number(once), en)
		.all();
	return json(200, r.results.map((x) => ({ id: x.id, alinma: x.alinma, veri: JSON.parse(x.veri) })));
}

// Oyuncu satırları ayrı tabloda değil, saklanan JSON'dan (json_each) hesaplanır: tek tablo, tek silme.
const OYUNCU_SATIRLARI = "FROM mac, json_each(mac.veri, '$.oyuncular') AS o";
const ALAN = (ad) => `json_extract(o.value, '$.${ad}')`;

/** Toplam maç, farklı sunucu, insanlı maç, son 30 gün, ortalama süre, şampiyon başına oynanma/kazanma. */
async function macOzet(db, simdi) {
	const otuzGun = new Date(simdi.getTime() - 30 * 86400000).toISOString();
	const [genel, insanli, sampiyon] = await db.batch([
		db
			.prepare(
				'SELECT COUNT(*) AS toplam, COUNT(DISTINCT sunucu) AS sunucu, ' +
					'COALESCE(SUM(CASE WHEN alinma >= ? THEN 1 ELSE 0 END), 0) AS son30Gun, ' +
					'COUNT(DISTINCT CASE WHEN alinma >= ? THEN sunucu END) AS son30GunSunucu, ' +
					'COALESCE(SUM(CASE WHEN bot_sayisi = 0 THEN 1 ELSE 0 END), 0) AS botsuz, ' +
					'AVG(sure_sn) AS ortSure, AVG(insan_sayisi) AS ortInsan, MIN(alinma) AS enEski, MAX(alinma) AS enYeni FROM mac',
			)
			.bind(otuzGun, otuzGun),
		// Paylaşan en az bir insan satırı olan maç (sözleşmeye göre hepsi; bozuk/eski kayıtları da gösterir)
		db.prepare(`SELECT COUNT(DISTINCT mac.id) AS n ${OYUNCU_SATIRLARI} WHERE ${ALAN('bot')} = 0`),
		db.prepare(
			`SELECT ${ALAN('sampiyon')} AS ad, COUNT(*) AS oynanma, SUM(${ALAN('kazandi')}) AS kazanma, ` +
				`SUM(CASE WHEN ${ALAN('bot')} = 0 THEN 1 ELSE 0 END) AS insanOynanma, ` +
				`SUM(CASE WHEN ${ALAN('bot')} = 0 THEN ${ALAN('kazandi')} ELSE 0 END) AS insanKazanma ` +
				`${OYUNCU_SATIRLARI} GROUP BY ad ORDER BY oynanma DESC, ad ASC`,
		),
	]);
	const g = genel.results[0];
	const oran = (k, n) => (n > 0 ? Math.round((k / n) * 1000) / 1000 : null);
	const yuvarla = (x, b = 1) => (x === null ? null : Math.round(x * b) / b);
	return json(200, {
		toplamMac: g.toplam,
		farkliSunucu: g.sunucu,
		insanliMac: insanli.results[0].n,
		botsuzMac: g.botsuz,
		son30Gun: { mac: g.son30Gun, farkliSunucu: g.son30GunSunucu },
		ortalamaSureSn: yuvarla(g.ortSure),
		ortalamaInsan: yuvarla(g.ortInsan, 100),
		enEski: g.enEski,
		enYeni: g.enYeni,
		sampiyon: Object.fromEntries(
			sampiyon.results.map((x) => [
				x.ad,
				{
					oynanma: x.oynanma,
					kazanma: x.kazanma,
					kazanmaOrani: oran(x.kazanma, x.oynanma),
					insanOynanma: x.insanOynanma,
					insanKazanma: x.insanKazanma,
				},
			]),
		),
	});
}

// ---- Yönlendirme --------------------------------------------------------------------------------------------------
/**
 * Bütün istekler buradan geçer. `secenek.simdi` ve `secenek.sinirlar` yalnız testler içindir.
 * env: DB (D1), TUZ (gizli), OKUMA_ANAHTARI (gizli), RAPOR_ANAHTARI (gizli, isteğe bağlı, yalnız okuma), GIZLILIK_ADRESI (isteğe bağlı).
 */
export async function istekIsle(request, env, ctx, secenek = {}) {
	const simdi = secenek.simdi || new Date();
	const sinirlar = secenek.sinirlar || SINIRLAR;
	const url = new URL(request.url);
	const yol = url.pathname;
	const yontem = request.method;

	if (yol === '/') {
		if (yontem === 'POST') return gonderimAl(request, env, ctx, simdi, sinirlar);
		if (yontem === 'GET' || yontem === 'HEAD') {
			const adres = typeof env.GIZLILIK_ADRESI === 'string' && env.GIZLILIK_ADRESI ? `Privacy / Gizlilik: ${env.GIZLILIK_ADRESI}\n` : '';
			return duzMetin(200, KOK_METNI + adres);
		}
		return hata(405, 'yontem_yok', { Allow: 'GET, HEAD, POST' });
	}

	const silYolu = /^\/kayit\/(\d{1,15})$/.exec(yol);
	const okumaYolu = ['/liste', '/ozet', '/mac/liste', '/mac/ozet'].includes(yol);
	if (!okumaYolu && !silYolu) return hata(404, 'yok');
	const beklenen = silYolu ? 'DELETE' : 'GET';
	if (yontem !== beklenen) return hata(405, 'yontem_yok', { Allow: beklenen });
	if (!env.DB) return hata(500, 'yapilandirma');
	if (!(await yetkiliMi(request, env, !silYolu))) return hata(401, 'yetkisiz', { 'WWW-Authenticate': 'Bearer' });

	try {
		if (silYolu) return await sil(silYolu[1], env.DB);
		if (yol === '/mac/liste') return await macListe(url, env.DB);
		if (yol === '/mac/ozet') return await macOzet(env.DB, simdi);
		return yol === '/liste' ? await liste(url, env.DB) : await ozet(env.DB);
	} catch (e) {
		console.error('depo hatası:', e && e.message);
		return hata(500, 'depo');
	}
}

// ---- Temizlik (cron + her kabulde sayaçlar) -----------------------------------------------------------------------
export async function eskiSayaclariSil(db, bugun) {
	const r = await db.prepare('DELETE FROM hiz_sayac WHERE gun < ?').bind(bugun).run();
	return (r.meta && r.meta.changes) || 0;
}

/** Zamanlanmış tetikleyici: saklama süresini (365 gün) aşan geri bildirimleri ve maçları, eski sayaçları siler. */
export async function zamanlanmisIsle(env, simdi = new Date(), sinirlar = SINIRLAR) {
	const esik = new Date(simdi.getTime() - sinirlar.saklamaGun * 86400000).toISOString();
	const r = await env.DB.prepare('DELETE FROM geribildirim WHERE alinma < ?').bind(esik).run();
	const m = await env.DB.prepare('DELETE FROM mac WHERE alinma < ?').bind(esik).run();
	const sayaclar = await eskiSayaclariSil(env.DB, gunDamgasi(simdi));
	return { silinenKayit: (r.meta && r.meta.changes) || 0, silinenMac: (m.meta && m.meta.changes) || 0, silinenSayac: sayaclar };
}
