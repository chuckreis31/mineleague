// D1'in küçük bellek içi sahtesi: gerçek SQLite (node:sqlite) üzerinde schema.sql'i çalıştırır, D1'in
// prepare/bind/all/first/run/batch yüzeyini taklit eder. Böylece Worker'daki SQL de gerçekten denenir.
import { DatabaseSync } from 'node:sqlite';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const SCHEMA = readFileSync(join(dirname(fileURLToPath(import.meta.url)), '..', 'schema.sql'), 'utf8');

export function sahteD1() {
	const sqlite = new DatabaseSync(':memory:');
	sqlite.exec(SCHEMA);

	class Ifade {
		constructor(sql) {
			this.sql = sql;
			this.p = [];
		}
		bind(...p) {
			// Gerçek D1 gibi: undefined bağlanamaz.
			if (p.some((x) => x === undefined)) throw new TypeError('D1_TYPE_ERROR: undefined bağlanamaz');
			this.p = p;
			return this;
		}
		async all() {
			const satirlar = sqlite.prepare(this.sql).all(...this.p).map((s) => ({ ...s }));
			return { results: satirlar, success: true, meta: {} };
		}
		async first(kolon) {
			const { results } = await this.all();
			return kolon ? (results[0] ? results[0][kolon] : null) : (results[0] ?? null);
		}
		async run() {
			const r = sqlite.prepare(this.sql).run(...this.p);
			return { results: [], success: true, meta: { changes: Number(r.changes), last_row_id: Number(r.lastInsertRowid) } };
		}
	}

	return {
		prepare: (sql) => new Ifade(sql),
		async batch(ifadeler) {
			sqlite.exec('BEGIN');
			try {
				const sonuc = [];
				for (const i of ifadeler) sonuc.push(await i.all());
				sqlite.exec('COMMIT');
				return sonuc;
			} catch (e) {
				sqlite.exec('ROLLBACK');
				throw e;
			}
		},
		/** Testler için: ham SQL (D1 yüzeyinde yok). */
		sql: (s, ...p) => sqlite.prepare(s).all(...p).map((x) => ({ ...x })),
	};
}
