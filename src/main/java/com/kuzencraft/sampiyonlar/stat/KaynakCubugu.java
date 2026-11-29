package com.kuzencraft.sampiyonlar.stat;

import com.kuzencraft.sampiyonlar.champion.PlayerState;
import net.minecraft.server.level.ServerPlayer;

/**
 * Kaynak çubuğu (Ar-Ge 17 A2): şampiyonun can çubuğunun altında ne gösterilir, tek yerden. Hem alt paneldeki çubuk
 * ({@code client/StatHud}, {@code StatPayload}) hem başın üstündeki çubuk ({@code CubukPayload}, {@code client/efekt/CanCubugu})
 * bu sınıfın {@link #hesapla} sonucunu ve {@link Tur} renklerini kullanır, ikisi hiç ayrışmaz.
 * <p>
 * Kural: json {@code kaynak} türü ({@link LolVeri.Kaynak}) kendi çubuk türünü bildirir (mana mavi, enerji sarı, akış beyaz).
 * Çubuğu olmayan kaynakta (kaynaksız, can bedelli) şampiyon gösterilecek bir pasif yükü bildiriyorsa
 * ({@code Champion.kaynakYuku}, ör. Ölmez Savaşçı'nın Öfke'si) o çizilir; yoksa çubuk yok. Yeni kaynak türü =
 * {@code LolVeri.Kaynak}'a çubuk türüyle bir satır (gerekirse burada yeni {@link Tur}); başka yer değişmez.
 */
public final class KaynakCubugu {
	private KaynakCubugu() {}

	/**
	 * Çizilecek çubuğun türü (sıra ağ üzerinden gider). Renkler özgün (LoL'ün renk mantığı: mana mavi, enerji sarı, akış
	 * beyaz, öfke kırmızı).
	 * @param ust alt paneldeki dolgunun üst rengi (ARGB) @param alt alt rengi @param dunya başın üstündeki dolgu (RGB)
	 * @param bedelli yeteneklerin bedeli bu çubuktan mı (yetersizse HUD yuvayı mavi karartır)
	 * @param doluParlar dolunca belirgin parlasın mı (akış: dolu = kalkan hazır)
	 */
	public enum Tur {
		YOK(0, 0, 0, false, false),
		MANA(0xFF4A8CF0, 0xFF1E4AA8, 0x2F64E0, true, false),
		ENERJI(0xFFF0D050, 0xFFA88A20, 0xF0CC3C, true, false),
		AKIS(0xFFE4E8EC, 0xFF8C9096, 0xB4B8BE, false, true),
		YUK(0xFFE85A40, 0xFF8A2418, 0xD8442E, false, true);

		public final int ust, alt, dunya;
		public final boolean bedelli, doluParlar;

		Tur(int ust, int alt, int dunya, boolean bedelli, boolean doluParlar) {
			this.ust = ust;
			this.alt = alt;
			this.dunya = dunya;
			this.bedelli = bedelli;
			this.doluParlar = doluParlar;
		}

		/** Çubuk çizilir mi? */
		public boolean cubuk() {
			return this != YOK;
		}

		/** Ağdan gelen sıra → tür (bilinmeyen: YOK). */
		public static Tur of(int sira) {
			Tur[] t = values();
			return sira >= 0 && sira < t.length ? t[sira] : YOK;
		}

		/** Bu türün dolu parlaması (doluysa ve tür parlıyorsa). */
		public boolean parlar(int deger, int maks) {
			return doluParlar && maks > 0 && deger >= maks;
		}
	}

	/** Şampiyonun gösterilecek pasif yükü ({@code Champion.kaynakYuku}): şu anki ve en çok değer. */
	public record Yuk(double deger, double maks) {}

	/** Çubuğun içeriği: tür, şu anki ve en çok değer (çubuk yoksa YOK, 0, 0). */
	public record Deger(Tur tur, int deger, int maks) {
		public static final Deger BOS = new Deger(Tur.YOK, 0, 0);
	}

	/** Bu şampiyonun çubuğu. */
	public static Deger hesapla(ServerPlayer p, PlayerState s) {
		if (s == null || s.statlar == null) return Deger.BOS;
		Statlar st = s.statlar;
		Tur t = st.veri.kaynak.cubuk;
		if (t.cubuk()) {
			int maks = (int) Math.round(st.maxMana());
			if (maks > 0) return new Deger(t, Math.clamp((long) Math.floor(st.mana), 0, maks), maks);
			return Deger.BOS;
		}
		Yuk y = s.sampiyon == null || p == null ? null : s.sampiyon.kaynakYuku(p, s);
		if (y == null || y.maks() <= 0) return Deger.BOS;
		int maks = (int) Math.round(y.maks());
		return new Deger(Tur.YUK, Math.clamp((long) Math.floor(y.deger()), 0, maks), maks);
	}
}
