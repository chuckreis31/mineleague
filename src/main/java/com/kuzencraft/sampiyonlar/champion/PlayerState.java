package com.kuzencraft.sampiyonlar.champion;

/** Bir oyuncunun çalışma anındaki yetenek durumu (kaydedilmez). */
public final class PlayerState {
	public final Champion sampiyon;
	public final int[] sayaclar = new int[4];
	public final int[] maksSayaclar = new int[4];
	public final Object veri;
	/** LoL istatistikleri (veride yoksa null). */
	public final com.kuzencraft.sampiyonlar.stat.Statlar statlar;

	public PlayerState(Champion sampiyon) {
		this.sampiyon = sampiyon;
		this.veri = sampiyon.yeniVeri();
		var lol = com.kuzencraft.sampiyonlar.stat.LolVeri.get(sampiyon.id());
		this.statlar = lol == null ? null : new com.kuzencraft.sampiyonlar.stat.Statlar(lol);
	}

	/** Yetenek verisi/beklemeleri sıfır, istatistikler (seviye, eşya, mana) eskisiyle aynı ({@link HataKalkani}). */
	PlayerState(PlayerState eski) {
		this.sampiyon = eski.sampiyon;
		this.veri = sampiyon.yeniVeri();
		this.statlar = eski.statlar;
	}

	/** Yetenek derecesi (istatistik yoksa en üst). */
	public int derece(int slot) {
		return statlar == null ? (slot == 3 ? 3 : 5) : Math.max(1, statlar.derece[slot]);
	}

	/** Yetenek sayısı (LoL verisinden, şu anki dereceye göre). */
	public double d(int slot, String anahtar) {
		return statlar == null ? 0 : statlar.veri.yetenek(slot).d(anahtar, derece(slot));
	}

	/** Mesafe değeri, bloğa çevrilmiş. */
	public double blok(int slot, String anahtar) {
		return com.kuzencraft.sampiyonlar.stat.LolVeri.blok(d(slot, anahtar));
	}

	/** Süre değeri (sn) → tick. */
	public int tick(int slot, String anahtar) {
		return (int) Math.round(d(slot, anahtar) * 20);
	}

	public double ad() {
		return statlar == null ? 0 : statlar.ad();
	}

	public double bonusAd() {
		return statlar == null ? 0 : statlar.bonusAd();
	}

	public double ap() {
		return statlar == null ? 0 : statlar.ap();
	}

	@SuppressWarnings("unchecked")
	public <T> T veri() {
		return (T) veri;
	}
}
