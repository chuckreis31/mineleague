package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Kimlik;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Girişte mod sürümü el sıkışması. Sunucu, istemci {@link SurumPayload} kanalını tanıyorsa kendi sürümünü yollar; istemci
 * kendi sürümüyle cevap verir; farklıysa bağlantı çevrilmiş mesajla kesilir. İstemcide mod var ama bu kanal yoksa (el
 * sıkışmasından önceki eski sürüm) yine kesilir. Sürümler eşitse yalnız iki küçük paket gider, başka hiçbir şey değişmez.
 * <p><b>Cevap gelmezse</b> (Ar-Ge 9 M7): sürüm paketi yollanan istemci {@link #cevapTick} tick içinde cevap vermezse bağlantı
 * çevrilmiş mesajla kesilir (cevabı yutan değiştirilmiş istemci eskiden oynamayı sürdürüyordu). Sayaç yalnız paket gerçekten
 * yollandıysa başlar: kanalı tanımayan istemciye dokunulmaz.
 * <p><b>Modsuz istemci</b> buraya hiç gelmez: mod varlık türleri kaydeder, Fabric API'nin kayıt eşitlemesi
 * ({@code RegistrySyncManager.configureClient}) eşitleme paketini alamayan vanilya istemciyi yapılandırma aşamasında,
 * Fabric API'li ama bu modsuz istemciyi de bilinmeyen kayıtlar yüzünden kendi tarafında düşürür. Mod iki tarafta
 * zorunludur ({@code fabric.mod.json}: {@code environment "*"}); AutoModpack eksik modu girişten önce indirir.
 * <p>Mesajlar {@code translatableWithFallback}: eski istemcinin dil dosyasında anahtar yoksa iki dilli yedek metin görünür.
 */
public final class SurumKontrol {
	private SurumKontrol() {}

	/** Bu jar'ın sürümü (fabric.mod.json → gradle.properties {@code version}). */
	public static final String SURUM = FabricLoader.getInstance().getModContainer(Sampiyonlar.MOD_ID)
			.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");

	/** Sürümü doğrulanan bağlantı sayısı (testler için). */
	public static int dogrulanan;

	/** {@code ag.json → surum.cevapTick}: sürüm paketine bu kadar tick içinde cevap gelmezse bağlantı kesilir. */
	public static final int CEVAP_TICK;
	/** Geçerli süre (testler kısaltır; kanca {@link #CEVAP_TICK}'e döndürür). */
	public static int cevapTick;
	/** Cevabı beklenen oyuncu → son tick (sunucu tick sayacı). Yalnız sunucu iş parçacığında. */
	private static final Map<UUID, Integer> BEKLEYEN = new HashMap<>();
	/** Cevap gelmediği için kesilen bağlantı sayısı (testler için). */
	public static int zamanAsimi;

	static {
		int tick = 600;
		try (InputStream in = SurumKontrol.class.getResourceAsStream("/data/sampiyonlar/ag.json")) {
			tick = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
					.getAsJsonObject("surum").get("cevapTick").getAsInt();
		} catch (Exception e) {
			Sampiyonlar.LOGGER.error("ag.json okunamadı; varsayılan sürüm cevap süresi kullanılıyor", e);
		}
		CEVAP_TICK = Math.max(20, tick);
		cevapTick = CEVAP_TICK;
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(SurumPayload.TYPE, SurumPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SurumPayload.TYPE, SurumPayload.CODEC);
		ServerPlayConnectionEvents.JOIN.register((handler, gonderici, server) -> {
			ServerPlayer p = handler.getPlayer();
			if (p instanceof FakePlayer) return;
			if (ServerPlayNetworking.canSend(p, SurumPayload.TYPE)) {
				gonderici.sendPacket(new SurumPayload(SURUM));
				BEKLEYEN.put(p.getUUID(), server.getTickCount() + cevapTick);
			} else if (ServerPlayNetworking.canSend(p, DurumPayload.TYPE)) {
				Sampiyonlar.LOGGER.warn(("{}: " + Kimlik.modAdi() + " sürümü sürüm denetiminden eski; bağlantı kesiliyor (sunucu {})"), p.getScoreboardName(), SURUM);
				handler.disconnect(eskiMesaji());
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> server.execute(() -> BEKLEYEN.remove(handler.getPlayer().getUUID())));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (BEKLEYEN.isEmpty()) return;
			int simdi = server.getTickCount();
			for (Iterator<Map.Entry<UUID, Integer>> it = BEKLEYEN.entrySet().iterator(); it.hasNext();) {
				Map.Entry<UUID, Integer> e = it.next();
				if (simdi < e.getValue()) continue;
				it.remove();
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				if (p == null || p.connection == null) continue;
				zamanAsimi++;
				Sampiyonlar.LOGGER.warn(("{}: " + Kimlik.modAdi() + " sürüm paketine {} tick içinde cevap gelmedi; bağlantı kesiliyor (sunucu {})"),
						p.getScoreboardName(), cevapTick, SURUM);
				p.connection.disconnect(cevapYokMesaji());
			}
		});
		PaketSiniri.al(SurumPayload.TYPE, (payload, p) -> {
			BEKLEYEN.remove(p.getUUID());
			Component hata = uyusmazlik(payload.surum());
			if (hata == null) {
				dogrulanan++;
				return;
			}
			Sampiyonlar.LOGGER.warn(("{}: " + Kimlik.modAdi() + " sürümü uyuşmuyor (sunucu {}, istemci {}); bağlantı kesiliyor"),
					p.getScoreboardName(), SURUM, payload.surum());
			p.connection.disconnect(hata);
		});
	}

	/** İstemci sürümü bu sunucununkiyle uyuşmuyorsa bağlantı kesme mesajı, uyuşuyorsa null. */
	public static Component uyusmazlik(String istemci) {
		if (SURUM.equals(istemci)) return null;
		return Component.translatableWithFallback("sampiyonlar.surum.uyusmuyor",
				(Kimlik.modAdi() + ": sürüm uyuşmuyor / version mismatch (sunucu/server %s, sen/you %s)"), SURUM, istemci);
	}

	/** Sürüm el sıkışmasından eski bir mod sürümüyle gelen istemciye mesaj. */
	public static Component eskiMesaji() {
		return Component.translatableWithFallback("sampiyonlar.surum.eski",
				(Kimlik.modAdi() + ": sürümün eski / your version is outdated (sunucu/server %s)"), SURUM);
	}

	/** Sürüm paketine süresinde cevap vermeyen istemciye mesaj. */
	public static Component cevapYokMesaji() {
		return Component.translatableWithFallback("sampiyonlar.surum.cevap_yok",
				(Kimlik.modAdi() + ": sürüm denetimine cevap gelmedi / no reply to the version check (sunucu/server %s)"), SURUM);
	}

	static {
		com.kuzencraft.sampiyonlar.mac.MacDurumu.sunucuDurunca("SurumKontrol", BEKLEYEN::clear);
		com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("SurumKontrol.dogrulanan", () -> { dogrulanan = 0; zamanAsimi = 0; });
		com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("SurumKontrol.cevapTick", () -> cevapTick = CEVAP_TICK);
	} // sıfırlama defteri
}
