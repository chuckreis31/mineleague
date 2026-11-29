package com.kuzencraft.sampiyonlar.mac.kalkan;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ağ güvenlik duvarı (Ar-Ge 14 §4, kalkanın en güçlü katmanı): kalkan altındaki oyuncunun istemcisinden oyun evresinde gelen
 * özel paketler (C2S custom payload) ad alanına göre süzülür. İzinli olmayan ({@link KalkanAyari#izinli}) paket yok sayılır:
 * takla, büyü atma, özel saldırı gibi başka modların istemciden tetiklenen eylemleri (Better Combat, Spell Engine,
 * combat_roll...) böylece toptan susar. Mod adına özel kod yok: kural yalnız paket kimliğinin ad alanına bakar.
 *
 * <p>Kanca en alttaki ortak noktada: {@code ServerboundCustomPayloadPacket.handle} ({@code mixin/AgDuvariMixin}). Fabric
 * networking'in alıcıları da ({@code ServerGamePacketListenerImpl.handleCustomPayload} başındaki Fabric kancası) kendi
 * mixin'iyle vanilya yoluna giren modlar da bu çağrıdan sonra çalışır. Bağlantı/yapılandırma evresi ve sunucu → istemci
 * paketleri etkilenmez; modun kendi paketleri ({@code sampiyonlar}) geçer ve {@code network.PaketSiniri}'ne olduğu gibi gider.
 *
 * <p>Ağ (Netty) iş parçacığında çalışır: maç durumuna değil, {@link KalkanKapsami#korunuyor} kümesine ve değişmez
 * {@link KalkanAyari}'ye bakar. Susturulan paketler ad alanı başına sayılır; her ad alanı maç başına ilk seferde konsola tek
 * satır, maç sonunda özet.
 */
public final class AgDuvari {
	private AgDuvari() {}

	/** Ad alanı → bu maçta susturulan paket sayısı. */
	private static final Map<String, AtomicInteger> SAYILAR = new ConcurrentHashMap<>();
	/** Testler için: toplam susturulan (sıfırlanmaz; fark ölçülür). */
	public static final AtomicInteger TOPLAM = new AtomicInteger();

	/**
	 * Bu paket susturulsun mu? (Susturulacaksa sayar ve gerekirse konsola yazar.)
	 * @param oyuncu paketi yollayan (oyun evresindeki dinleyicinin oyuncusu)
	 * @param kimlik paketin kimliği ({@code CustomPacketPayload.type().id()})
	 */
	public static boolean sustur(ServerPlayer oyuncu, Identifier kimlik) {
		if (oyuncu == null || !KalkanKapsami.korunuyor(oyuncu.getUUID())) return false;
		KalkanAyari ayar = KalkanAyari.aktif();
		if (!ayar.katmanAcik(KalkanAyari.AG)) return false;
		String adAlani = kimlik.getNamespace();
		if (ayar.izinli(adAlani)) return false;
		TOPLAM.incrementAndGet();
		if (SAYILAR.computeIfAbsent(adAlani, a -> new AtomicInteger()).getAndIncrement() == 0) {
			Sampiyonlar.LOGGER.info("[Vadi kalkanı] '{}' ad alanlı istemci paketleri maçta susturuluyor (mod: {}; ilk: {} → {}). İzin için config/{} → agIzinEki",
					adAlani, modAdi(adAlani), oyuncu.getScoreboardName(), kimlik, KalkanAyari.DOSYA);
		}
		return true;
	}

	/** Bu maçta bu ad alanından susturulan paket sayısı. */
	public static int susturulan(String adAlani) {
		AtomicInteger n = SAYILAR.get(adAlani);
		return n == null ? 0 : n.get();
	}

	private static String modAdi(String adAlani) {
		return FabricLoader.getInstance().getModContainer(adAlani).map(m -> m.getMetadata().getName())
				.orElse("sunucuda yüklü değil");
	}

	/** Maç sonu: konsola tek satır özet (susturulan varsa), sayaçlar sıfırlanır. */
	static void ozetVeSifirla() {
		if (!SAYILAR.isEmpty()) {
			Map<String, Integer> sirali = new TreeMap<>();
			int toplam = 0;
			for (var g : SAYILAR.entrySet()) {
				sirali.put(g.getKey(), g.getValue().get());
				toplam += g.getValue().get();
			}
			Sampiyonlar.LOGGER.info("[Vadi kalkanı] Maç özeti, ağ: {} istemci paketi susturuldu {}", toplam, sirali);
		}
		SAYILAR.clear();
	}

	static {
		MacDurumu.kaydet("AgDuvari", MacDurumu.NORMAL, null, b -> ozetVeSifirla(), b -> SAYILAR.clear()); // sıfırlama defteri
	}
}
