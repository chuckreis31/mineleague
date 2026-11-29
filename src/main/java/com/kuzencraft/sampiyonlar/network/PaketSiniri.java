package com.kuzencraft.sampiyonlar.network;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * İstemciden gelen mod paketlerinde oyuncu başına hız sınırı (tek ortak sayaç; değerler {@code data/sampiyonlar/ag.json}).
 * Bütün C2S alıcıları {@link #al} ile kaydedilir: paket sunucu iş parçacığında sayılır, pencerede sınırı aşan düşürülür
 * (oyuncu atılmaz, günlüğe pencere başına bir uyarı). Sahte oyuncular (botlar) ağdan paket yollamaz, sayılmaz.
 */
public final class PaketSiniri {
	private PaketSiniri() {}

	/** Pencere uzunluğu (tick) ve pencere başına en çok paket. */
	public static final int PENCERE, AZAMI;

	static {
		int pencere = 20, azami = 40;
		try (InputStream in = PaketSiniri.class.getResourceAsStream("/data/sampiyonlar/ag.json")) {
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
					.getAsJsonObject("paketSiniri");
			pencere = o.get("pencereTick").getAsInt();
			azami = o.get("pencereBasinaAzami").getAsInt();
		} catch (Exception e) {
			Sampiyonlar.LOGGER.error("ag.json okunamadı; varsayılan paket sınırı kullanılıyor", e);
		}
		PENCERE = Math.max(1, pencere);
		AZAMI = Math.max(1, azami);
	}

	private static final class Sayac {
		int baslangic, sayi;
		boolean uyarildi;
	}

	private static final Map<UUID, Sayac> SAYACLAR = new HashMap<>();
	/** Sınır yüzünden düşürülen paket sayısı (testler için). */
	public static int dusurulen;
	/** Sunucuya ulaşan C2S mod paketi sayısı, düşürülenler dahil (testler için: "hiç paket gitmedi" ölçümü). */
	public static int alinan;

	/** Oyuncu çıkınca sayacı silinir. */
	public static void init() {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> server.execute(() -> SAYACLAR.remove(handler.getPlayer().getUUID())));
	}

	/**
	 * C2S alıcısı kaydeder: paket sunucu iş parçacığında, sınır içindeyse {@code isle}'ye verilir.
	 */
	public static <T extends CustomPacketPayload> void al(CustomPacketPayload.Type<T> tip, BiConsumer<T, ServerPlayer> isle) {
		ServerPlayNetworking.registerGlobalReceiver(tip, (payload, ctx) -> ctx.server().execute(() -> {
			ServerPlayer p = ctx.player();
			alinan++;
			if (izin(p)) isle.accept(payload, p);
		}));
	}

	/** Bu paket sayılıp işlensin mi? (Pencerede {@link #AZAMI}'yi aşan paket düşer.) Yalnız sunucu iş parçacığında. */
	public static boolean izin(ServerPlayer p) {
		int simdi = p.level().getServer().getTickCount();
		Sayac s = SAYACLAR.computeIfAbsent(p.getUUID(), u -> new Sayac());
		// Pencere bitti ya da başka sunucu/dünya (tick sayacı baştan): yeni pencere
		if (simdi - s.baslangic >= PENCERE || simdi < s.baslangic) {
			s.baslangic = simdi;
			s.sayi = 0;
			s.uyarildi = false;
		}
		if (++s.sayi <= AZAMI) return true;
		dusurulen++;
		if (!s.uyarildi) {
			s.uyarildi = true;
			Sampiyonlar.LOGGER.warn("{} paket sınırını aştı ({} tick'te {} paketten fazla); fazlası düşürülüyor",
					p.getScoreboardName(), PENCERE, AZAMI);
		}
		return false;
	}

	/** Testler / maç temizliği: bütün sayaçları sıfırla. */
	public static void sifirla() {
		SAYACLAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.sunucuDurunca("PaketSiniri", PaketSiniri::sifirla); com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("PaketSiniri.dusurulen", () -> { dusurulen = 0; alinan = 0; }); } // sıfırlama defteri
}
