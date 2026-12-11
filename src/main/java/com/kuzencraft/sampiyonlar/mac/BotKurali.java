package com.kuzencraft.sampiyonlar.mac;

import net.minecraft.world.entity.LivingEntity;

/**
 * Bir şampiyona özel bot kuralı (Parti 17: Dört Kurşun kanallı ulti, Kart Falcısı kart seçimi ve ışınlanma). Şampiyon
 * {@link com.kuzencraft.sampiyonlar.champion.Champion#botKurali} ile <b>bot başına yeni bir örnek</b> verir (durumu örnekte
 * tutulur); motor ({@link BotOzel}) genel kararların yerine ya da yanına şu noktalarda çağırır. Hepsi isteğe bağlıdır.
 * Kural yalnız {@link BotBaglami}'nın açık yüzünü kullanır: şampiyon sınıfına bot kodu gömülmez, motor şampiyona bağlanmaz.
 */
public interface BotKurali {
	/**
	 * Genel yetenek kararı ({@code BotYetenek.yetenekDene}) bu yuvayı bu hedefe kullanmadan önce sorar; false = bu yuva şimdi
	 * genel kuralla kullanılmaz (kendi kuralın {@link #karar} / {@link #tick} içinde kullanır ya da hiç).
	 */
	default boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		return true;
	}

	/** Bot bir kanalın içinde ve kural onu yönetiyor mu (true: bu tick bot yürümez, başka karar vermez)? */
	default boolean kanalda(BotBaglami b) {
		return false;
	}

	/** Her tick (karar aralığından bağımsız; maçta, canlıyken). */
	default void tick(BotBaglami b) {}

	/** Her karar aralığında, genel davranış zincirinden önce (kararı bozmaz; algı {@link BotBaglami} üzerinden okunur). */
	default void karar(BotBaglami b) {}
}
