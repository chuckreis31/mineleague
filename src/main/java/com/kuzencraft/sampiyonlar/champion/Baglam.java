package com.kuzencraft.sampiyonlar.champion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Şampiyon kodunun geri çağrıları için tek sarmalayıcı (Ar-Ge 9, Ç3). Ortak yardımcılar (atılma varışı, kanal bitişi, hedefli
 * atış isabeti, ölüm işareti patlaması, tuzak tetiği, yoldaş aurası, uçan normal vuruşun isabeti...) şampiyonun verdiği
 * lambda'yı kendi tick döngülerinde çalıştırır; o döngüler {@code END_SERVER_TICK}'tedir, içlerinden çıkan istisna sunucuyu
 * durdurur. Geri çağrıyı doğrudan çağırma, buradan geçir:
 * <ul>
 *   <li>{@link #calistir}: hata kalkanı ({@link HataKalkani}) + sahibin bağlamı. Sahip şampiyon oyuncuysa hata onun yetenek
 *       durumunu sıfırlar (takılı kalan "atılıyor / kanalda" bayrağı kalmasın), değilse yalnız loglanır. Maç sürer.</li>
 *   <li>{@link #icinde}: yalnız bağlam, kalkansız (kalkanı kendi kuran döngüler: {@link Mermi}, {@link Alan},
 *       {@link AbilityManager}).</li>
 * </ul>
 * Bağlam eskiden yalnız {@code AbilityManager}'da (yetenek tuşu ve şampiyon tick'i) kuruluyordu: aynı yeteneğin mermi
 * isabetinde, alan tick'inde ya da atılma varışında verdiği kalkan/kitle kontrol sahipsiz kalıyordu ("örtük küresel bağlam").
 */
public final class Baglam {
	private Baglam() {}

	/**
	 * Geri çağrıyı sahibinin adına çalıştırır. @param sahip geri çağrıyı veren birim (oyuncu olmayabilir; null olabilir)
	 * @param yer log için kısa ad (ör. "atılma varışı") @return hatasız bitti mi
	 */
	public static boolean calistir(LivingEntity sahip, String yer, Runnable is) {
		if (sahip instanceof ServerPlayer p) return HataKalkani.oyuncu(p, yer, () -> icinde(p, is));
		return HataKalkani.calistir(yer, is);
	}

	/**
	 * İşi sahibinin bağlamında çalıştırır (hata kalkanı yok; çağıran kendi kalkanını kurmuş olmalı). Bağlam = "şu an bu
	 * oyuncunun yetenek kodu çalışıyor": rünler iş içinde verilen kitle kontrolün, kalkanın ve iyileştirmenin sahibini bilir
	 * ({@code Runler.baglamla}: Peri, Canlandırma, Artçı Sarsıntı, Buzul, Yaşam Pınarı, Yaklaşma Hızı) ve maç sonu tablosu
	 * iyileştirmeyi / kalkanı verene yazar ({@link Destek#verici}). İç içe çağrıda önceki bağlam geri gelir. Sahip oyuncu
	 * değilse iş bağlamsız çalışır.
	 */
	public static void icinde(LivingEntity sahip, Runnable is) {
		if (!(sahip instanceof ServerPlayer p)) {
			is.run();
			return;
		}
		ServerPlayer onceki = Destek.verici;
		Destek.verici = p;
		try {
			com.kuzencraft.sampiyonlar.stat.Runler.baglamla(p, is);
		} finally {
			Destek.verici = onceki;
		}
	}
}
