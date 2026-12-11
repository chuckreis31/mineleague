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

	/**
	 * Ödünç kitin durumu ({@link KitOdunc}): şampiyon başkasının kiti, istatistikler çağıranın verdiği (çatallanmış) nesne;
	 * veri ve beklemeler sıfırdan.
	 */
	PlayerState(Champion sampiyon, com.kuzencraft.sampiyonlar.stat.Statlar statlar) {
		this.sampiyon = sampiyon;
		this.veri = sampiyon.yeniVeri();
		this.statlar = statlar;
	}

	/** Yetenek verisi/beklemeleri sıfır, istatistikler (seviye, eşya, mana) eskisiyle aynı ({@link HataKalkani}). */
	PlayerState(PlayerState eski) {
		this.sampiyon = eski.sampiyon;
		this.veri = sampiyon.yeniVeri();
		this.statlar = eski.statlar;
	}

	/**
	 * Yetenek derecesi (istatistik yoksa en üst). Dönüşümlü şampiyonun ikinci formunda derecenin geldiği yuva
	 * ({@link Donusum#dereceYuvasi}: Vahşi Cadı'nın puma yetenekleri ultinin derecesiyle).
	 */
	public int derece(int slot) {
		int y = Donusum.dereceYuvasi(this, slot);
		var lol = sampiyon.lol();
		return statlar == null ? (y == 3 ? com.kuzencraft.sampiyonlar.stat.Statlar.ultiSeviyeleri(lol).length
				: com.kuzencraft.sampiyonlar.stat.Statlar.temelDereceSayisi(lol)) : Math.max(1, statlar.derece[y]);
	}

	/** Öğrenilmiş mi (istatistik yoksa evet)? Dönüşümlüde derecenin geldiği yuvaya bakar. */
	public boolean ogrenildi(int slot) {
		return statlar == null || statlar.derece[Donusum.dereceYuvasi(this, slot)] > 0;
	}

	/** Yuvanın şu anki LoL yetenek kaydı (dönüşümlüde ikinci formun kaydı: {@link Donusum#veriYuvasi}). */
	public com.kuzencraft.sampiyonlar.stat.LolVeri.Yetenek yetenekVerisi(int slot) {
		return statlar == null ? null : statlar.veri.yetenek(Donusum.veriYuvasi(this, slot));
	}

	/** Yetenek sayısı (LoL verisinden, şu anki dereceye göre; dönüşümlüde şu anki formun). */
	public double d(int slot, String anahtar) {
		return statlar == null ? 0 : yetenekVerisi(slot).d(anahtar, derece(slot));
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
