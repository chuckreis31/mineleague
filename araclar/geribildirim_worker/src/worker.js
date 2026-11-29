// MineLeague geri bildirim alıcısı — Cloudflare Worker girişi (modül biçimi).
// Bütün mantık mantik.js'te; burası yalnız Cloudflare'in beklediği iki girişi bağlar.
import { istekIsle, zamanlanmisIsle } from './mantik.js';

export default {
	/** HTTP istekleri. */
	fetch(request, env, ctx) {
		return istekIsle(request, env, ctx);
	},
	/** Zamanlanmış tetikleyici (wrangler.toml → [triggers] crons): eski kayıtlar ve sayaçlar silinir. */
	scheduled(event, env, ctx) {
		ctx.waitUntil(zamanlanmisIsle(env));
	},
};
