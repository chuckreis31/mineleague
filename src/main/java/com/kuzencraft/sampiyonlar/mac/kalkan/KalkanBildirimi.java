package com.kuzencraft.sampiyonlar.mac.kalkan;

import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.network.KalkanPayload;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/**
 * Kalkan başlarken ve biterken oyuncuya gidenler (Ar-Ge 14 §6-7):
 * <ul>
 *   <li>Sohbete tek bilgi satırı (kasaya alınan eşya ve saklanan stat sayısıyla, {@code Kalkan}). Sonuna harita modlarının
 *       "adil oyun" kodları eklenir (görünmez § biçim kodları; Xaero sohbetteki sistem mesajında arar, bkz.
 *       {@code data/sampiyonlar/kalkan.json → harita}). Kalkan bitince "kalktı" satırı (eşyalar ve statlar geri verildi),
 *       başta kod gittiyse sonunda kaldırma kodları.</li>
 *   <li>İstemciye {@link KalkanPayload}: tuş katmanı açık mı (sunucu sahibi kapatabilir), tuşu maçta da çalışan modlar.</li>
 * </ul>
 * Savaş sisi zaten sunucuda (sisteki varlık istemciye hiç gitmez): harita modunun radarı sisin arkasını göremez; kodlar ek önlem.
 * Yeniden bağlanan oyuncu (harita modunun oturumu yeni) kalkan altındaysa satırı ve kodları yeniden alır.
 */
public final class KalkanBildirimi {
	private KalkanBildirimi() {}

	/** Başlangıç kodu gönderilmiş oyuncular (bitişte kaldırma kodu bunlara gider). */
	private static final Set<UUID> KODLU = new HashSet<>();
	/** Testler için: gönderilen bilgi satırı sayısı (giriş + çıkış). */
	public static volatile int gonderilen;

	static void girdi(ServerPlayer p) {
		KalkanAyari ayar = KalkanAyari.aktif();
		MutableComponent satir = Component.translatable("sampiyonlar.kalkan_bilgi.acik");
		int[] saklanan = Kalkan.saklananlar(p); // eşya kasası ve stat arındırma (K1): ne saklandı
		if (saklanan != null && saklanan[0] + saklanan[1] > 0) {
			satir.append(" ").append(Component.translatable("sampiyonlar.kalkan_bilgi.saklanan", saklanan[0], saklanan[1]));
		}
		String kodlar = ayar.katmanAcik(KalkanAyari.HARITA) ? birlestir(ayar.haritaBaslangic()) : "";
		if (!kodlar.isEmpty()) {
			satir.append(Component.literal(kodlar)); // görünmez: yalnız biçim kodları
			KODLU.add(p.getUUID());
		}
		p.sendSystemMessage(satir);
		gonderilen++;
		if (ServerPlayNetworking.canSend(p, KalkanPayload.TYPE)) {
			ServerPlayNetworking.send(p, new KalkanPayload(ayar.katmanAcik(KalkanAyari.TUSLAR), ayar.tusIzinleri()));
		}
	}

	/** Kalkan bitti (çevrimiçi: kapsam taraması; maç yokken girişte: {@code Kalkan.geldi}): tek satır, kod gittiyse kaldırma kodu. */
	static void cikti(ServerPlayer p) {
		MutableComponent satir = Component.translatable("sampiyonlar.kalkan_bilgi.kalkti");
		if (KODLU.remove(p.getUUID())) satir.append(Component.literal(birlestir(KalkanAyari.aktif().haritaBitis())));
		p.sendSystemMessage(satir);
		gonderilen++;
	}

	/** Oyuncu çıktı: harita modunun oturumu da kapandı, kaldırma kodu gerekmez. */
	static void unut(UUID oyuncu) {
		KODLU.remove(oyuncu);
	}

	private static String birlestir(List<String> kodlar) {
		return String.join("", kodlar);
	}

	static { MacDurumu.sunucuDurunca("KalkanBildirimi", KODLU::clear); } // sıfırlama defteri
}
