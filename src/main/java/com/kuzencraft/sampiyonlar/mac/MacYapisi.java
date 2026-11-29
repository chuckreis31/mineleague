package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.Yapi;
import net.minecraft.world.entity.LivingEntity;

/**
 * Maçın yıkılacak yapıları: kule ve inhibitör ({@link VadiYapisi}) ile {@link Nexus}. {@link Yapi} işaretini totem ve tuzak
 * da taşır; "rakibin üssüne giden yol" soran kod (botların yapı hedefi, takımın grup kuşatması) bu arayüzü kullanır, böylece
 * nexus için ayrı kod yolu gerekmez. Saldırılabilirlik {@link #korunuyor()}'dan okunur (kural {@link Yapilar}'da).
 */
public interface MacYapisi extends Yapi {
	/** Takımı ({@code Takimlar.MAVI} / {@code KIRMIZI}; takıma eklenmemişse null). */
	String takim();

	/** Koridoru ("ust" / "orta" / "alt"); üs içindeki yapılarda (nexus kulesi, nexus) null. */
	String koridor();

	/**
	 * Grup kuşatmasındaki sıra (küçük olan önce): koridor yapıları dıştan içe; açılmış nexus her şeyden önce gelir
	 * (maçı bitirmek varken başka yapıya gidilmez).
	 */
	int kusatmaSirasi();

	/**
	 * Saldıranın minyonu yokken de vurulur mu: kendisi vurmaz ve arka kapı koruması yoktur (nexus). Kule vurur, kule ve
	 * inhibitör minyonsuz %80 az hasar alır ({@link Yapilar#hasarCarpani}): onlara dalgayla gidilir.
	 */
	default boolean minyonsuzVurulur() {
		return false;
	}

	/** Yapının varlığı (konum, can, hedef alma). */
	default LivingEntity varlik() {
		return (LivingEntity) this;
	}
}
