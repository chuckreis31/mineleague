package com.kuzencraft.sampiyonlar.champion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Kilitli oyuncunun konumunu sunucuda denetler (Ar-Ge 8 G4). {@link KitleKontrol} sersemletme/kökleme/bastırmayı hareket hızı
 * özniteliğiyle uygular; değiştirilmiş istemci özniteliği yok sayıp yürüyebilirdi. Kilit sürerken ({@link KitleKontrol#hareketKilitli})
 * oyuncunun o anki konumu çapa olur; {@code mixin/KilitHareketMixin} her hareket paketini {@link #reddet}'e sorar: çapadan
 * izin payından uzağa (ya da yukarı) giden paket işlenmez, oyuncu sunucudaki son geçerli konumuna ışınlanır.
 * <ul>
 *   <li><b>İzin payı</b> ({@code data/sampiyonlar/guvenlik.json → kilitKonumu}): kilit başındaki hızla kayma (havada momentum
 *       sönerken) ve gecikme (kilit gelmeden yola çıkmış paketler) payı. Aşağı düşmek serbest (çapa iner).</li>
 *   <li><b>Sunucu kaynaklı hareket</b> serbest: oyuncunun kendi atılması / sürüklenmesi ({@link Hareket#atiliyorMu}), çekme,
 *       itme, savurma, büyüleme/korku yürüyüşü gibi anlık hızlar (sunucudaki hız {@code zorlaHizEsigi}'ni aşınca
 *       {@code zorlaPayTick} boyunca çapa yok, sonra yeni yerinde çapa), sunucu ışınlaması ({@link #isinlandi}: Sıçrama,
 *       duvar aşımı, ölüm/doğma) çapayı yeni yere taşır. Havaya kaldırma kilit sayılmaz (yukarı hız serbest).</li>
 *   <li>Yaratıcı/izleyici modu, binek üstündeki ve sahte (bot) oyuncular denetlenmez (botlar paket yollamaz).</li>
 * </ul>
 */
public final class KilitKonumu {
	private KilitKonumu() {}

	/** Ayarlar ({@code guvenlik.json → kilitKonumu}). */
	public static final double YATAY_ESIK, DIKEY_ESIK, KAYMA_CARPANI, KAYMA_AZAMI, ZORLA_HIZ;
	public static final int GECIKME_AZAMI_TICK, ZORLA_PAY_TICK;

	static {
		double yatay = 1.0, dikey = 1.25, kayma = 10, kaymaAzami = 4, zorlaHiz = 0.08;
		int gecikme = 10, zorlaPay = 30;
		try (InputStream in = KilitKonumu.class.getResourceAsStream("/data/sampiyonlar/guvenlik.json")) {
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
					.getAsJsonObject("kilitKonumu");
			yatay = o.get("yatayEsik").getAsDouble();
			dikey = o.get("dikeyEsik").getAsDouble();
			kayma = o.get("kaymaCarpani").getAsDouble();
			kaymaAzami = o.get("kaymaAzami").getAsDouble();
			zorlaHiz = o.get("zorlaHizEsigi").getAsDouble();
			gecikme = o.get("gecikmeAzamiTick").getAsInt();
			zorlaPay = o.get("zorlaPayTick").getAsInt();
		} catch (Exception e) {
			Sampiyonlar.LOGGER.error("guvenlik.json (kilitKonumu) okunamadı; varsayılanlar kullanılıyor", e);
		}
		YATAY_ESIK = yatay;
		DIKEY_ESIK = dikey;
		KAYMA_CARPANI = kayma;
		KAYMA_AZAMI = kaymaAzami;
		ZORLA_HIZ = zorlaHiz;
		GECIKME_AZAMI_TICK = gecikme;
		ZORLA_PAY_TICK = zorlaPay;
	}

	/** Çapa: kilit başındaki konum (y düşüşle iner) ve yatay izin payı (blok). */
	private static final class Capa {
		final double x, z, pay;
		double y;

		Capa(Vec3 p, double pay) {
			this.x = p.x;
			this.y = p.y;
			this.z = p.z;
			this.pay = pay;
		}
	}

	private static final Map<UUID, Capa> CAPALAR = new HashMap<>();
	/** Oyuncu → sunucu kaynaklı hareket payının bittiği tick. */
	private static final Map<UUID, Integer> ZORLA = new HashMap<>();
	/** {@link #geriAl} sürerken true: kendi geri ışınlamamız çapayı taşımasın. */
	private static boolean geriAliyor;
	/** Reddedilen hareket paketi sayısı (testler). */
	public static int reddedilen;
	private static boolean uyarildi;

	public static void init() {
		// Sunucu tick'inin başı: paketlerle gelen yetenekler ve önceki tick sonunun atılmaları hızı vermiş, KitleKontrol
		// (tick sonu) henüz sıfırlamamış olur; istemciye giden anlık hız burada görülür
		ServerTickEvents.START_SERVER_TICK.register(KilitKonumu::tick);
	}

	private static void tick(MinecraftServer server) {
		int simdi = server.getTickCount();
		ZORLA.values().removeIf(t -> t < simdi);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!denetlenir(p)) {
				CAPALAR.remove(p.getUUID());
				continue;
			}
			if (zorlaMi(p, simdi)) continue;
			CAPALAR.computeIfAbsent(p.getUUID(), u -> yeniCapa(p));
		}
		CAPALAR.keySet().removeIf(u -> server.getPlayerList().getPlayer(u) == null);
	}

	private static boolean denetlenir(ServerPlayer p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator() && !p.isPassenger() && KitleKontrol.hareketKilitli(p);
	}

	/** Sunucu bu oyuncuyu şu an kendisi hareket ettiriyor mu (atılma, anlık hız ya da onların ardındaki pay)? */
	private static boolean zorlaMi(ServerPlayer p, int simdi) {
		Vec3 v = p.getDeltaMovement();
		if (Hareket.atiliyorMu(p) || v.horizontalDistanceSqr() > ZORLA_HIZ * ZORLA_HIZ || v.y > ZORLA_HIZ) {
			ZORLA.put(p.getUUID(), simdi + ZORLA_PAY_TICK);
		}
		Integer bitis = ZORLA.get(p.getUUID());
		if (bitis != null && bitis >= simdi) {
			CAPALAR.remove(p.getUUID());
			return true;
		}
		return false;
	}

	private static Capa yeniCapa(ServerPlayer p) {
		double v0 = Math.sqrt(p.getKnownMovement().horizontalDistanceSqr());
		double gecikme = Math.min(GECIKME_AZAMI_TICK, p.connection == null ? 0 : p.connection.latency() / 50.0);
		return new Capa(p.position(), YATAY_ESIK + Math.min(KAYMA_AZAMI, v0 * (KAYMA_CARPANI + gecikme)));
	}

	/**
	 * {@code KilitHareketMixin}: istemcinin bildirdiği bu konum reddedilsin mi? Kilitli değilse, sunucu oyuncuyu kendisi
	 * hareket ettiriyorsa ya da konum izin payı içindeyse hayır. Yalnız sunucu iş parçacığında.
	 */
	public static boolean reddet(ServerPlayer p, double x, double y, double z) {
		if (!denetlenir(p)) {
			CAPALAR.remove(p.getUUID());
			return false;
		}
		if (zorlaMi(p, p.level().getServer().getTickCount())) return false;
		Capa c = CAPALAR.computeIfAbsent(p.getUUID(), u -> yeniCapa(p));
		double dx = x - c.x, dz = z - c.z;
		if (dx * dx + dz * dz > c.pay * c.pay || y - c.y > DIKEY_ESIK) {
			reddedilen++;
			if (!uyarildi) {
				uyarildi = true;
				Sampiyonlar.LOGGER.warn("{} kilitliyken hareket etmeye çalıştı ({} blok); geri alındı (sonrakiler yazılmaz)",
						p.getScoreboardName(), String.format("%.2f", Math.sqrt(dx * dx + dz * dz)));
			}
			return true;
		}
		if (y < c.y) c.y = y; // düşmek serbest
		return false;
	}

	/** Reddedilen paketten sonra oyuncuyu son geçerli konumuna ışınlar ({@code isinla}); çapa yerinde kalır. */
	public static void geriAl(Runnable isinla) {
		geriAliyor = true;
		try {
			isinla.run();
		} finally {
			geriAliyor = false;
		}
	}

	/**
	 * Sunucu oyuncuyu ışınladı ({@code KilitHareketMixin}; oyuncu artık hedefte): hedef çapanın izin payının dışındaysa
	 * (Sıçrama, duvar aşımı, doğma) çapa yeni yerde yeniden alınır. Pay içindeki ışınlama çapayı taşımaz: vanilla'nın kendi
	 * geri alması ("moved too quickly/wrongly" → son geçerli konum) da buradan geçer; çapayı taşısaydı hileli istemci her
	 * seferinde biraz ilerleyip geri almayı bilerek tetikleyerek sersemken sürünebilirdi.
	 */
	public static void isinlandi(ServerPlayer p) {
		if (geriAliyor) return;
		Capa c = CAPALAR.get(p.getUUID());
		if (c == null) return;
		double dx = p.getX() - c.x, dz = p.getZ() - c.z;
		if (dx * dx + dz * dz <= c.pay * c.pay && p.getY() - c.y <= DIKEY_ESIK) return;
		CAPALAR.remove(p.getUUID());
	}

	/** Maç başı/sonu ve sunucu kapanışı ({@link KitleKontrol#hepsiniTemizle}). */
	public static void temizle() {
		CAPALAR.clear();
		ZORLA.clear();
		uyarildi = false;
	}
}
