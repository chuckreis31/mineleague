package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.IzleyiciIstekPayload;
import com.kuzencraft.sampiyonlar.network.IzleyiciPayload;
import com.kuzencraft.sampiyonlar.stat.KaynakCubugu;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * İzleyici yayını (Ar-Ge 23 A15; LoL'deki maç izleme arayüzü): maçı izleyen tam görüşlü izleyiciye üstte 5v5 şerit
 * ({@link IzleyiciPayload}), takım görüşü seçimi ve bir oyuncuya kameraya kilitlenme.
 * <ul>
 *   <li><b>Kim alır</b> ({@link #yetkili}): oyun aşamasında, maçın kadrosunda olmayan (sahte oyuncu değil), maçın alanındaki ve
 *       {@link Sis#serbestGorur} izin veren oyuncu (varsayılan ayarda op + izleyici/yaratıcı modu). Ortak sisteki takımsız
 *       izleyici ve maçtaki oyuncu bu paketi <b>hiç</b> almaz (iki takımın ultisi, canı, konumu sızmasın); yetkisini kaybeden
 *       bir kez {@link IzleyiciPayload#BOS} alır, seçtiği görüş ve kamera bırakılır.</li>
 *   <li><b>Görüş</b> ({@link #gorusAnahtari}): tam (varsayılan, eskisi gibi sis yok), iki takımın birleşik görüşü, mavi ya da
 *       kırmızı takımınki. {@link Sis} bu anahtarla izleyiciyi o tarafın sisine tabi tutar (birimler, ses, efekt), minimap da
 *       aynı görüşü kullanır.</li>
 *   <li><b>Kamera</b>: izleyici modundaki yetkili izleyici kadrodaki bir oyuncuya kilitlenir (vanilya {@code setCamera}; Shift
 *       vanilyada da bırakır). Kilit maç sonunda ve yetki kalkınca bırakılır.</li>
 * </ul>
 * Maç yokken hiçbir şey gönderilmez (sessiz mod).
 */
public final class IzleyiciYayini {
	private IzleyiciYayini() {}

	/** Paket aralığı (tick). */
	private static final int ARALIK = 10;
	/** Seçilen görüş (yalnız tam görüşlü izleyici; yoksa tam görüş). */
	private static final Map<UUID, Byte> GORUS = new HashMap<>();
	/** Yayın verisi alan izleyiciler (yetki kalkınca bir kez BOS gider). */
	private static final Set<UUID> ALAN = new HashSet<>();
	/** Kamerasını bizim kilitlediğimiz izleyiciler. */
	private static final Set<UUID> KAMERA = new HashSet<>();
	private static final DegisinceGonder GONDERILEN = new DegisinceGonder();
	/** Testler: gönderilen veri paketi ve reddedilen istek sayısı. */
	public static int gonderilen, reddedilen;

	/** Izleyiciler.init çağırır. */
	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(IzleyiciYayini::tick);
	}

	/** Yayını alabilir mi: oyun aşamasında, kadro dışı, maçın alanında, tam görüşlü izleyici. */
	public static boolean yetkili(ServerPlayer p) {
		return Mac.asama() == Mac.Asama.OYUN && !(p instanceof FakePlayer) && Mac.istatistik(p) == null && !Mac.katilimciMi(p)
				&& Mac.macIlgilisi(p) && Sis.serbestGorur(p);
	}

	/**
	 * {@link Sis} için izleyicinin görüş anahtarı: null = tam görüş; {@link Takimlar#MAVI}, {@link Takimlar#KIRMIZI} ya da
	 * {@link Sis#BIRLESIK}. Yetkisi olmayana her zaman null (Sis zaten yalnız tam görüşlüye sorar).
	 */
	public static String gorusAnahtari(ServerPlayer p) {
		Byte g = GORUS.get(p.getUUID());
		if (g == null) return null;
		return switch (g) {
			case IzleyiciPayload.MAVI -> Takimlar.MAVI;
			case IzleyiciPayload.KIRMIZI -> Takimlar.KIRMIZI;
			case IzleyiciPayload.IKISI -> Sis.BIRLESIK;
			default -> null;
		};
	}

	/** İstemciden gelen görüş / kamera isteği (PaketSiniri üzerinden). Yetkisiz izleyicinin isteği yok sayılır. */
	public static void istek(IzleyiciIstekPayload paket, ServerPlayer p) {
		if (!yetkili(p)) {
			reddedilen++;
			return;
		}
		if (paket.islem() == IzleyiciIstekPayload.GORUS) {
			int g = paket.deger();
			if (g < 0 || g >= IzleyiciPayload.GORUS_SAYISI) return;
			if (g == IzleyiciPayload.TAM) GORUS.remove(p.getUUID());
			else GORUS.put(p.getUUID(), (byte) g);
		} else if (paket.islem() == IzleyiciIstekPayload.KAMERA) {
			if (paket.deger() < 0) {
				kameraBirak(p);
			} else {
				Entity e = p.level().getEntity(paket.deger());
				if (!p.isSpectator() || !(e instanceof ServerPlayer h) || Mac.istatistik(h) == null || h.level() != p.level()) {
					reddedilen++;
					return;
				}
				p.setCamera(h);
				KAMERA.add(p.getUUID());
			}
		}
		GONDERILEN.unut(p); // seçimin sonucu bir sonraki pakette hemen görünsün
	}

	private static void kameraBirak(ServerPlayer p) {
		if (KAMERA.remove(p.getUUID()) && p.getCamera() != p) p.setCamera(p);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % ARALIK != 0) return;
		boolean oyun = Mac.asama() == Mac.Asama.OYUN;
		if (!oyun && ALAN.isEmpty()) return;
		List<IzleyiciPayload.Oyuncu> oyuncular = null;
		int[] altin = null;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!ServerPlayNetworking.canSend(p, IzleyiciPayload.TYPE)) continue;
			if (oyun && yetkili(p)) {
				if (oyuncular == null) {
					oyuncular = oyuncular(server);
					altin = altinlar(server);
				}
				ALAN.add(p.getUUID());
				if (KAMERA.contains(p.getUUID()) && p.getCamera() == p) KAMERA.remove(p.getUUID()); // Shift ile bıraktı
				Byte g = GORUS.get(p.getUUID());
				Entity kamera = p.getCamera();
				IzleyiciPayload paket = new IzleyiciPayload(g == null ? IzleyiciPayload.TAM : g, kamera == p ? -1 : kamera.getId(),
						altin[0], altin[1], oyuncular);
				if (!GONDERILEN.gerekli(p, paket, server.getTickCount())) continue;
				ServerPlayNetworking.send(p, paket);
				gonderilen++;
			} else if (ALAN.remove(p.getUUID())) {
				birak(p);
			}
		}
	}

	/** Yayını kapat: BOS gider, görüş ve kamera bırakılır. */
	private static void birak(ServerPlayer p) {
		GORUS.remove(p.getUUID());
		kameraBirak(p);
		GONDERILEN.unut(p);
		if (ServerPlayNetworking.canSend(p, IzleyiciPayload.TYPE)) ServerPlayNetworking.send(p, IzleyiciPayload.BOS);
	}

	/** Kadrodaki çevrimiçi oyuncular: önce mavi, sonra kırmızı; takım içinde rol sırası (Tab gibi). */
	static List<IzleyiciPayload.Oyuncu> oyuncular(MinecraftServer server) {
		List<ServerPlayer> kadro = new ArrayList<>(Mac.katilimcilar(server));
		kadro.removeIf(p -> Mac.katilimciTakimi(p) == null);
		kadro.sort(Comparator.<ServerPlayer>comparingInt(p -> Takimlar.MAVI.equals(Mac.katilimciTakimi(p)) ? 0 : 1)
				.thenComparingInt(p -> Roller.sira(Roller.rol(p))).thenComparing(ServerPlayer::getScoreboardName));
		List<IzleyiciPayload.Oyuncu> l = new ArrayList<>(kadro.size());
		for (ServerPlayer p : kadro) l.add(oyuncu(p));
		return l;
	}

	private static IzleyiciPayload.Oyuncu oyuncu(ServerPlayer p) {
		PlayerState s = AbilityManager.durum(p);
		byte takim = (byte) (Takimlar.MAVI.equals(Mac.katilimciTakimi(p)) ? 0 : 1);
		PlayerState asil = AbilityManager.asilDurum(p); // ödünç kit sürse de kendi şampiyonu
		String sampiyon = asil == null || asil.sampiyon == null ? "" : asil.sampiyon.id();
		int seviye = s == null || s.statlar == null ? 1 : s.statlar.seviye;
		byte can = (byte) Math.clamp(Math.round(100 * p.getHealth() / Math.max(1, p.getMaxHealth())), 0, 100);
		KaynakCubugu.Deger k = KaynakCubugu.hesapla(p, s);
		byte kaynak = (byte) (k.tur().cubuk() && k.maks() > 0 ? Math.clamp(Math.round(100F * k.deger() / k.maks()), 0, 100) : -1);
		short ulti, ultiToplam = 0;
		if (s == null || s.statlar == null || s.statlar.derece[3] == 0) ulti = -2;
		else {
			ulti = (short) ((s.sayaclar[3] + 19) / 20);
			ultiToplam = (short) ((s.maksSayaclar[3] + 19) / 20);
		}
		String[] b = SihirdarBuyuleri.takili(p);
		short[] kalan = new short[2], toplam = new short[2];
		for (int i = 0; i < 2; i++) {
			kalan[i] = (short) ((SihirdarBuyuleri.durumKalanTick(p, i) + 19) / 20);
			JsonObject j = b[i].isEmpty() ? null : SihirdarBuyuleri.buyu(b[i]);
			toplam[i] = (short) (j != null && j.has("bekleme") ? Math.round(SihirdarBuyuleri.bekleme(p, b[i])) : kalan[i]);
		}
		return new IzleyiciPayload.Oyuncu(takim, p.getId(), p.getScoreboardName(), sampiyon, (byte) seviye, can, kaynak,
				(byte) k.tur().ordinal(), ulti, ultiToplam, b[0], kalan[0], toplam[0], b[1], kalan[1], toplam[1],
				(short) Mac.dogmaSaniye(p));
	}

	/** Takımların değeri {mavi, kırmızı}: altın + eşyaların fiyatı ({@link Dukkan#deger}; LoL izleyicisindeki takım altını). */
	private static int[] altinlar(MinecraftServer server) {
		int[] t = new int[2];
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			Mac.Istatistik s = Mac.istatistik(p);
			if (s != null) t[Takimlar.MAVI.equals(s.takim) ? 0 : 1] += Dukkan.deger(s);
		}
		return t;
	}

	/** Maç bitti / sunucu durdu: yayın alanlara BOS, kameralar bırakılır, seçimler silinir. */
	private static void temizle(MinecraftServer server) {
		if (server != null) {
			for (UUID u : Set.copyOf(ALAN)) {
				ServerPlayer p = server.getPlayerList().getPlayer(u);
				if (p != null) birak(p);
			}
			for (UUID u : Set.copyOf(KAMERA)) {
				ServerPlayer p = server.getPlayerList().getPlayer(u);
				if (p != null) kameraBirak(p);
			}
		}
		ALAN.clear();
		GORUS.clear();
		KAMERA.clear();
		GONDERILEN.temizle();
	}

	static {
		MacDurumu.kaydet("IzleyiciYayini", MacDurumu.NORMAL, null, b -> temizle(b.server()), b -> temizle(null));
		MacDurumu.kanca("IzleyiciYayini.sayaclar", () -> gonderilen = reddedilen = 0);
	} // sıfırlama defteri
}
