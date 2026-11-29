import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';
import { sahteD1 } from './sahte_d1.js';

export const ADRES = 'https://mineleague-geribildirim.ornek.workers.dev';
export const TUZ = 'test-tuzu-en-az-16-karakter';
export const ANAHTAR = 'okuma-anahtari-en-az-16-karakter';
export const SIMDI = new Date('2026-11-18T14:03:21.123Z');

export const gecerliVeri = () => ({
	metin: 'Çok eğlenceli bir maçtı, Baron biraz güçlü.',
	puan: 4,
	konu: 'denge',
	sampiyon: 'test_sampiyon',
	dil: 'tr_tr',
	modSurumu: '0.51.0',
	macId: '2026-11-18_1403',
	kaynak: 'pencere',
});
export const gecerliGovde = (veri = {}) => ({ tur: 'geribildirim', veri: { ...gecerliVeri(), ...veri } });

/** ornek/mac.json (10 oyunculu geçerli maç) her çağrıda yeni kopya; `veri` ile alanlar ezilebilir. */
const MAC_ORNEK = readFileSync(join(dirname(fileURLToPath(import.meta.url)), '..', 'ornek', 'mac.json'), 'utf8');
export const gecerliMac = (veri = {}) => {
	const g = JSON.parse(MAC_ORNEK);
	Object.assign(g.veri, veri);
	return g;
};

export function ortam() {
	return { DB: sahteD1(), TUZ, OKUMA_ANAHTARI: ANAHTAR };
}

/** POST isteği. `govde` nesne ya da (ham) metin; başlıklar `ek` ile ezilebilir. */
export function gonder(govde, ek = {}, ip = '203.0.113.7') {
	const metin = typeof govde === 'string' ? govde : JSON.stringify(govde);
	return new Request(ADRES + '/', {
		method: 'POST',
		headers: {
			'Content-Type': 'application/json; charset=utf-8',
			'User-Agent': 'MineLeague/0.51.0',
			'CF-Connecting-IP': ip,
			...ek,
		},
		body: metin,
	});
}

export function oku(yol, yontem = 'GET', anahtar = ANAHTAR) {
	return new Request(ADRES + yol, { method: yontem, headers: anahtar ? { Authorization: 'Bearer ' + anahtar } : {} });
}

export const ctx = () => ({ waitUntil() {} });
