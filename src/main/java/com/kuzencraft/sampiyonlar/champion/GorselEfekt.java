package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.network.GorselPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Sunucu tarafı görsel efekt API'si. Sadece "ne, nerede, hangi stilde" bilgisini yakındaki oyunculara gönderir;
 * çizim ve hareket istemcideki efekt motorunda olur (bkz. {@code client.efekt.EfektMotoru}).
 * <p>
 * Yeni bir görünüm eklemek için: şampiyon sınıfında, {@link StilAraligi} ile bildirdiği kimlik aralığında bir
 * {@code STIL_*} sabiti tanımla; istemcide {@code client/efekt/stil/<Sinif>Efektleri} içinde nasıl çizileceğini yaz
 * (bu dosyaya da {@code client/efekt/Efektler}'e de dokunulmaz). Yalnız şampiyona ait olmayan ortak stiller buradadır.
 * Türler (mermi, patlama, yer, kafes, ışın, sütun, varlık halkası) ortak yapı taşlarıdır.
 * <p>
 * Savaş sisi (LoL: sisteki birimin görsel efekti görülmez; mermi görüşe girince görünür): maçta her efekt yalnız takımı onu
 * görebilen oyunculara gider ({@link Sis#izleyenAlir}). Alanlar merkezine ya da kenarına, ışın boyuna, varlık efekti ve bağ
 * varlığa göre bakılır. Sisten atılan mermi, yolunun görüşe girdiği noktadan, oraya varacağı tick'te gönderilir.
 * Süren efekt (alan, ışın, varlık halkası, bağ; {@link #SUREN_EN_AZ} tick ve üstü) başladığında görmeyen takıma, sonradan
 * görüşe girince kalan süresiyle bir kez gönderilir ({@link #SUREN}; istemci efekti geçen yaşından başlatır).
 * <p>
 * Sahip kuralı (Ar-Ge 16 G2 #6; 21 Kasım maçında sisteki Sancak Prensi'nin 18 blokluk bayrak alanının kenarı görüşe değdi,
 * istemci bütün daireyi çizdi, yeri anlaşıldı): efekti çıkaran şampiyon ({@link #sahip}: {@link Baglam} ile kodu çalışan
 * oyuncu) izleyene görünmüyorsa (sis, çalı, görünmezlik; {@link Sis#izleyenAlir(ServerPlayer, Entity)}) alan ve ışın
 * efektleri kenarına göre değil, yalnız kendi noktasına göre gider ({@link #sahipli}): alanın merkezi, ışının başı görülmeli.
 * Görülen yere düşen nesne (bayrak, isabet patlaması) LoL'deki gibi görünür; sisteki sahibin çevresindeki alan gitmez.
 * Mermi ({@link #mermi}) kendi kuralıyla kalır (yolunun görüşe girdiği noktadan); varlık efekti ve bağ varlığa bağlı.
 * <p>
 * Sahiplik (Ar-Ge 27, "alan kimin"): her paket sahibin takımını ({@link GorselPayload#sahip}: mavi/kırmızı/yok) taşır,
 * sahibin kendisine giden kopyada "kendi efektin" biti de vardır ({@link #alicisina}). Merkezde eklenir ({@link #gonder},
 * {@link #mermi}); şampiyon sınıfları değişmez. Varlık kimliği eklenmez: sisteki sahibin efekti yalnız tarafını söyler (ki
 * görülmeyen sahip izleyen için zaten rakiptir). Sahipsiz (canavar, kule, ortam) efekt "yok" kalır.
 */
public final class GorselEfekt {
	private GorselEfekt() {}

	// --- Türler (yapı taşları) ---------------------------------------------------------------
	public static final int TUR_MERMI = 1;      // [bx,by,bz, dx,dy,dz, hiz, menzil, boyut, geriDonen]
	public static final int TUR_BITIR = 2;      // [x,y,z]  (id'si verilen mermi/alanı bitir)
	public static final int TUR_PATLAMA = 3;    // [x,y,z, boyut, sure]
	public static final int TUR_YER = 4;        // [x,y,z, yaricap, sure]
	public static final int TUR_KAFES = 5;      // [x,y,z, yaricap, gecikme, sure]
	public static final int TUR_ISIN = 6;       // [ax,ay,az, bx,by,bz, genislik, sure]
	public static final int TUR_SUTUN = 7;      // [x,y,z, yaricap, yukseklik, sure]
	public static final int TUR_VARLIK = 8;     // [boyut, sure]   (varlık kimliğiyle, onu takip eder)
	public static final int TUR_DUSEN = 9;
	public static final int TUR_TEMIZLE = 11;   // []  (istemcideki bütün efektleri sil: maç başı/sonu)
	public static final int TUR_ALTIN = 12;     // [x,y,z, miktar]  (yalnız alan oyuncuya: ölen birimin üstünde "+N" altın yazısı)
	public static final int TUR_PING = 13;      // [x,y,z, tur, gonderenId] (yalnız takım arkadaşlarına: ping simgesi; varlık = işaretlenen birim)
	public static final int TUR_BAG = 10;       // [bVarlikId, sure, kalinlik] (varlık = a; a↔b arası zincir/bağ)      // [x,y,z, sure, boyut] (gökten düşen küre)

	// --- Ortak stiller (şampiyona ait olmayan görünümler; kimlikler 1-99) -----------------------------
	// Şampiyon stilleri burada DEĞİL: her şampiyon STIL_* sabitlerini kendi sınıfında, @StilAraligi ile bildirdiği
	// kimlik aralığında tanımlar (çakışmayı açılışta StilDenetimi yakalar); çizimi istemcide client/efekt/stil/ altında.
	public static final int STIL_OTOMATIK = 50;         // otomatik saldırı mermisi (küçük parlak top)
	public static final int STIL_YAPI_PATLAMA = 51;     // yıkılan kule/inhibitör/Nexus patlaması (patlama)
	public static final int STIL_BAG = 52;              // ortak Bag ipi: sarkan, nabız atan büyü ipi; kalınlık = ip kalınlığı (bağ; Parti 18)
	/** Tarihsel istisna: aralık kuralından önce Fırtına Ayısı'nın aralığında (6100-6199) verilmiş ortak kimlik; sayısı değişmez. */
	public static final int STIL_KULE_KAPALI = 6107;    // devre dışı kule (ortak KuleKapatma): tepede dönen kara bulut, kıvılcımlar (varlık)

	private static final AtomicInteger SAYAC = new AtomicInteger(1);
	private static final double MESAFE = 96;

	public static int yeniId() {
		return SAYAC.getAndIncrement();
	}

	/** Sisten atılmış, görüşe gireceği tick'i bekleyen mermi görseli (oyuncu başına). */
	private record Bekleyen(UUID oyuncu, int tick, int id, GorselPayload p) {}

	private static final List<Bekleyen> BEKLEYEN = new ArrayList<>();

	/**
	 * Kimlikli efekt → onu alan oyuncular ve başlangıç tick'i. Bitiş ({@link #bitir}) yalnız bunlara gider: sisteki merminin
	 * bitiş konumu görmeyen takıma sızmasın. Bitirilmeyen (kendiliğinden sönen) kayıtlar {@link #ALICI_OMUR} sonra silinir.
	 */
	private record Alicilar(int tick, java.util.Set<UUID> oyuncular) {}

	private static final Map<Integer, Alicilar> ALICI = new HashMap<>();

	/**
	 * Sis yüzünden herkese gitmemiş süren efekt: {@link #SUREN_ARALIK} tick'te bir, almamış yakın oyunculara görüş yeniden
	 * denenir; gören alır (bir kez: {@code alan}). @param yasIndis istemcinin geçen yaşı okuyacağı sayı indisi
	 * @param gecerli efektin bağlı olduğu varlık hâlâ dünyada mı
	 */
	private record Suren(int id, ServerLevel level, int basla, int omur, Supplier<Vec3> yakin, GorselPayload p,
			Predicate<ServerPlayer> gorur, BooleanSupplier gecerli, java.util.Set<UUID> alan, UUID sahip) {}

	private static final List<Suren> SUREN = new ArrayList<>();
	/** Bundan kısa efektler izlenmez (yeniden deneme aralığından kısa sürer). */
	public static final int SUREN_EN_AZ = 10;
	private static final int SUREN_ARALIK = 5;
	/** Görüşe sonradan girdiği için geç gönderilen efekt sayısı (testler için). */
	public static int gecGonderilen;
	private static final int ALICI_OMUR = 20 * 60 * 5;
	private static int simdikiTick;

	private static void aliciEkle(int id, ServerPlayer o) {
		if (id > 0) ALICI.computeIfAbsent(id, k -> new Alicilar(simdikiTick, new java.util.HashSet<>())).oyuncular().add(o.getUUID());
	}

	static {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			int simdi = server.getTickCount();
			simdikiTick = simdi;
			if (simdi % 200 == 0) ALICI.values().removeIf(a -> a.tick() > simdi || simdi - a.tick() > ALICI_OMUR);
			if (!SUREN.isEmpty() && simdi % SUREN_ARALIK == 0) surenleriDene(simdi);
			if (BEKLEYEN.isEmpty()) return;
			BEKLEYEN.removeIf(b -> {
				if (b.tick() > simdi + 400) return true; // sunucu değişti (testler): eski kayıt
				if (b.tick() > simdi) return false;
				ServerPlayer o = server.getPlayerList().getPlayer(b.oyuncu());
				if (o != null && ServerPlayNetworking.canSend(o, GorselPayload.TYPE)) {
					ServerPlayNetworking.send(o, b.p());
					aliciEkle(b.id(), o);
				}
				return true;
			});
		});
	}

	/** Süren efektleri, onları henüz almamış ve şimdi gören oyunculara kalan süreleriyle gönder. */
	private static void surenleriDene(int simdi) {
		if (!Sis.aktif()) {
			SUREN.clear();
			return;
		}
		SUREN.removeIf(s -> {
			int gecen = simdi - s.basla();
			if (gecen < 0 || gecen >= s.omur() - 1 || !s.gecerli().getAsBoolean()) return true;
			GorselPayload yasli = null;
			for (ServerPlayer o : PlayerLookup.around(s.level(), s.yakin().get(), MESAFE)) {
				if (s.alan().contains(o.getUUID()) || !ServerPlayNetworking.canSend(o, GorselPayload.TYPE) || !s.gorur().test(o)) continue;
				if (yasli == null) {
					List<Float> l = new ArrayList<>(s.p().sayilar());
					l.add((float) gecen);
					yasli = new GorselPayload(s.p().tur(), s.p().stil(), s.p().id(), s.p().varlik(), l, s.p().sahip());
				}
				ServerPlayNetworking.send(o, alicisina(yasli, o, s.sahip()));
				s.alan().add(o.getUUID());
				aliciEkle(s.id(), o);
				gecGonderilen++;
			}
			return false;
		});
	}

	/** Görüşe girmesi beklenen süren efekt sayısı (testler için). */
	public static int surenSayisi() {
		return SUREN.size();
	}

	/** Bu kimlikli efekti alan oyuncu sayısı (testler: bitiş yalnız bunlara gider). */
	public static int aliciSayisi(int id) {
		Alicilar a = ALICI.get(id);
		return a == null ? 0 : a.oyuncular().size();
	}

	/** Görüşe girmeyi bekleyen mermi görseli sayısı (testler için). */
	public static int bekleyenSayisi() {
		return BEKLEYEN.size();
	}

	/** @param gorur bu oyuncunun takımı efekti görüyor mu (sis) @param omur efektin istemcideki ömrü (tick) */
	private static void gonder(ServerLevel level, Vec3 yakin, GorselPayload p, Predicate<ServerPlayer> gorur, int omur) {
		gonder(level, () -> yakin, p, gorur, omur, () -> true);
	}

	/**
	 * @param omur efektin istemcideki ömrü (tick); {@link #SUREN_EN_AZ} ve üstüyse, sis yüzünden almayan oyuncular için
	 *             izlenir ve görüşe girince geç gönderilir
	 */
	private static void gonder(ServerLevel level, Supplier<Vec3> yakin, GorselPayload p, Predicate<ServerPlayer> gorur, int omur,
			BooleanSupplier gecerli) {
		java.util.Set<UUID> alan = new java.util.HashSet<>();
		ServerPlayer sahip = sahip();
		UUID sahipU = sahip == null ? null : sahip.getUUID();
		p = p.sahipli(takimBiti(sahip));
		for (ServerPlayer o : PlayerLookup.around(level, yakin.get(), MESAFE)) {
			if (!ServerPlayNetworking.canSend(o, GorselPayload.TYPE)) continue;
			if (gorur.test(o)) {
				ServerPlayNetworking.send(o, alicisina(p, o, sahipU));
				aliciEkle(p.id(), o);
				alan.add(o.getUUID());
			}
		}
		// Maçta (sis): sonradan görüşe giren (ya da menzile gelen) oyuncu için izle; maç dışında eskisi gibi tek gönderim
		if (omur >= SUREN_EN_AZ && Sis.aktif()) {
			SUREN.add(new Suren(p.id(), level, level.getServer().getTickCount(), omur, yakin, p, gorur, gecerli, alan, sahipU));
		}
	}

	/**
	 * Sahiplik bitleri (Ar-Ge 27; {@link GorselPayload#sahip}): efekti çıkaranın takımı. Sahipsiz ya da Vadi takımı olmayan
	 * sahip için {@link GorselPayload#TAKIM_YOK} (nötr). Varlık kimliği gönderilmez: yalnız taraf.
	 */
	static int takimBiti(ServerPlayer sahip) {
		if (sahip == null) return GorselPayload.TAKIM_YOK;
		String t = Takimlar.takimi(sahip);
		return Takimlar.MAVI.equals(t) ? GorselPayload.TAKIM_MAVI : Takimlar.KIRMIZI.equals(t) ? GorselPayload.TAKIM_KIRMIZI : GorselPayload.TAKIM_YOK;
	}

	/** Alıcıya giden hâli: sahibin kendisiyse "kendi efektin" biti eklenir. */
	static GorselPayload alicisina(GorselPayload p, ServerPlayer o, UUID sahip) {
		return sahip != null && sahip.equals(o.getUUID()) ? p.sahipli(p.sahip() | GorselPayload.SAHIP_KENDI) : p;
	}

	/** Alan efekti: merkezi ya da kenarındaki 8 noktadan biri görülüyorsa. */
	private static Predicate<ServerPlayer> alanda(Vec3 p, double yaricap) {
		return o -> {
			if (Sis.izleyenAlir(o, p)) return true;
			if (yaricap < 0.75) return false;
			for (int i = 0; i < 8; i++) {
				double a = i * Math.PI / 4;
				if (Sis.izleyenAlir(o, p.add(Math.cos(a) * yaricap, 0, Math.sin(a) * yaricap))) return true;
			}
			return false;
		};
	}

	/** Efektin sahibi: şu an yetenek kodu çalışan şampiyon ({@link Baglam#icinde} → {@link Destek#verici}); yoksa null. */
	static ServerPlayer sahip() {
		return Destek.verici;
	}

	/**
	 * Sahip kuralı: sahip izleyene görünüyorsa {@code gorunurken} (alan kenarı, ışın boyu), görünmüyorsa yalnız {@code nokta}
	 * görülüyorsa. Kural her denemede (süren efektin geç gönderiminde de) o anki görünürlüğe bakar.
	 */
	static Predicate<ServerPlayer> sahipli(Predicate<ServerPlayer> gorunurken, Vec3 nokta) {
		ServerPlayer s = sahip();
		if (s == null) return gorunurken;
		return o -> o == s || Sis.izleyenAlir(o, s) ? gorunurken.test(o) : Sis.izleyenAlir(o, nokta);
	}

	/** Işın: boyunca (1.5 blokta bir) bir noktası görülüyorsa. */
	private static Predicate<ServerPlayer> cizgide(Vec3 a, Vec3 b) {
		return o -> {
			double uzunluk = a.distanceTo(b);
			int adim = (int) Math.min(64, Math.ceil(uzunluk / 1.5));
			for (int i = 0; i <= adim; i++) {
				if (Sis.izleyenAlir(o, adim == 0 ? a : a.lerp(b, (double) i / adim))) return true;
			}
			return false;
		};
	}

	private static List<Float> f(double... d) {
		Float[] a = new Float[d.length];
		for (int i = 0; i < d.length; i++) a[i] = (float) d[i];
		return List.of(a);
	}

	/** İstemcide uçan bir mermi başlatır. @param takip takip edilen varlık (yoksa null) @return mermi kimliği */
	public static int mermi(ServerLevel level, int stil, Vec3 bas, Vec3 yon, double hiz, double menzil, double boyut, Entity takip) {
		return mermi(level, stil, bas, yon, hiz, menzil, boyut, takip, false);
	}

	/** @param geriDonen true ise menzil sonunda {@code takip}'e (atan kişiye) geri döner; gidişte takip etmez. */
	public static int mermi(ServerLevel level, int stil, Vec3 bas, Vec3 yon, double hiz, double menzil, double boyut, Entity takip,
			boolean geriDonen) {
		return mermi(level, stil, bas, yon, hiz, menzil, boyut, takip, geriDonen, -1, hiz);
	}

	/**
	 * @param hizlanmaMesafe bu kadar blok gidince istemcideki görsel {@code sonHiz}'a (blok/tick) çıkar
	 *                       (sunucudaki {@link Mermi#hizlan} ile aynı; negatifse hızlanmaz)
	 */
	public static int mermi(ServerLevel level, int stil, Vec3 bas, Vec3 yon, double hiz, double menzil, double boyut, Entity takip,
			boolean geriDonen, double hizlanmaMesafe, double sonHiz) {
		return mermi(level, stil, bas, yon, hiz, menzil, boyut, takip, geriDonen, hizlanmaMesafe, sonHiz, bas);
	}

	/**
	 * @param ilkBas merminin atıldığı nokta; görsel yolda yeniden başlasa da ({@code Mermi.gorseliYenile}) ortak sis kuralı
	 *               buna bakar: sisten çıkıp alanın dışına varan mermi orada "açıkta atılmış" sayılmaz
	 */
	static int mermi(ServerLevel level, int stil, Vec3 bas, Vec3 yon, double hiz, double menzil, double boyut, Entity takip,
			boolean geriDonen, double hizlanmaMesafe, double sonHiz, Vec3 ilkBas) {
		int id = yeniId();
		Vec3 y = yon.normalize();
		List<Float> sayilar = hizlanmaMesafe < 0
				? f(bas.x, bas.y, bas.z, y.x, y.y, y.z, hiz, menzil, boyut, geriDonen ? 1 : 0)
				: f(bas.x, bas.y, bas.z, y.x, y.y, y.z, hiz, menzil, boyut, geriDonen ? 1 : 0, hizlanmaMesafe, sonHiz);
		ServerPlayer sahip = sahip();
		UUID sahipU = sahip == null ? null : sahip.getUUID();
		int sahipBit = takimBiti(sahip);
		GorselPayload p = new GorselPayload(TUR_MERMI, stil, id, takip == null ? -1 : takip.getId(), sayilar, sahipBit);
		// Sis: atıldığı yeri gören hemen alır; görmeyen, yolun görüşüne girdiği ilk noktadan, oraya varınca alır
		Map<String, Double> ilkGorunen = new HashMap<>();
		int simdi = level.getServer().getTickCount();
		for (ServerPlayer o : PlayerLookup.around(level, bas, MESAFE + menzil)) {
			if (!ServerPlayNetworking.canSend(o, GorselPayload.TYPE)) continue;
			String takim = Sis.izleyenTakimi(o);
			if (takim == null || Sis.izleyenAlir(o, bas)) {
				if (takim != null && Sis.ortakAlanDisi(takim, bas) && !Sis.izleyenAlir(o, ilkBas)) continue;
				// Atış noktasına değil yola uzaklık: 416 blokluk ok, öbür uçta yolunun üstünde duran oyuncuya da görünür
				double t = Math.max(0, Math.min(menzil, o.position().subtract(bas).dot(y)));
				if (o.position().distanceToSqr(bas.add(y.scale(t))) <= MESAFE * MESAFE) {
					ServerPlayNetworking.send(o, alicisina(p, o, sahipU));
					aliciEkle(id, o);
				}
				continue;
			}
			double d = ilkGorunen.computeIfAbsent(takim, t -> {
				for (double m = 1; m <= menzil; m += 1) {
					Vec3 nokta = bas.add(y.scale(m));
					if (Sis.ortakAlanDisi(t, nokta)) break; // alandan sisteyken çıktı: hiç gösterilmez
					if (Sis.noktaGoruyor(t, level, nokta)) return m;
				}
				return -1.0;
			});
			if (d < 0) continue;
			double sure;
			List<Float> yeni;
			Vec3 b = bas.add(y.scale(d));
			if (hizlanmaMesafe < 0) {
				sure = d / hiz;
				yeni = f(b.x, b.y, b.z, y.x, y.y, y.z, hiz, menzil - d, boyut, geriDonen ? 1 : 0);
			} else if (d < hizlanmaMesafe) {
				sure = d / hiz;
				yeni = f(b.x, b.y, b.z, y.x, y.y, y.z, hiz, menzil - d, boyut, geriDonen ? 1 : 0, hizlanmaMesafe - d, sonHiz);
			} else {
				sure = hizlanmaMesafe / hiz + (d - hizlanmaMesafe) / sonHiz;
				yeni = f(b.x, b.y, b.z, y.x, y.y, y.z, sonHiz, menzil - d, boyut, geriDonen ? 1 : 0);
			}
			BEKLEYEN.add(new Bekleyen(o.getUUID(), simdi + Math.max(1, (int) Math.floor(sure)), id,
					alicisina(new GorselPayload(TUR_MERMI, stil, id, p.varlik(), yeni, sahipBit), o, sahipU)));
		}
		return id;
	}

	/** Mermiyi ya da alanı bitirir (son konumuyla). */
	public static void bitir(ServerLevel level, int id, Vec3 son) {
		if (id <= 0) return;
		// Görüşe girmeden biten mermi hiç gösterilmez; bitiş yalnız başlangıcı almış oyunculara gider
		BEKLEYEN.removeIf(b -> b.id() == id);
		SUREN.removeIf(s -> s.id() == id);
		Alicilar a = ALICI.remove(id);
		if (a == null) return;
		GorselPayload p = new GorselPayload(TUR_BITIR, 0, id, -1, f(son.x, son.y, son.z));
		for (UUID u : a.oyuncular()) {
			ServerPlayer o = level.getServer().getPlayerList().getPlayer(u);
			if (o != null && ServerPlayNetworking.canSend(o, GorselPayload.TYPE)) ServerPlayNetworking.send(o, p);
		}
	}

	/**
	 * LoL'deki gibi kazanılan altın, ölen birimin başının üstünde yükselen "+N" yazısıyla gösterilir; yalnız altını alan
	 * oyuncu görür. @return gönderildiyse true (istemci desteklemiyorsa çağıran eski yazıya düşer)
	 */
	public static boolean altinYazisi(ServerPlayer o, Vec3 p, int miktar) {
		if (!ServerPlayNetworking.canSend(o, GorselPayload.TYPE)) return false;
		ServerPlayNetworking.send(o, new GorselPayload(TUR_ALTIN, 0, 0, -1, f(p.x, p.y, p.z, miktar)));
		return true;
	}

	/**
	 * Ping (mac.Pingler): yalnız bu oyuncuya; istemci dünyada simge, minimapte simge ve kısa ses çıkarır. Sis kuralı
	 * Pingler'de: alıcı yalnız gönderenin takımı, işaretlenen birim de takımın gördüğü bir birim.
	 */
	public static void ping(ServerPlayer o, Vec3 p, int tur, int hedefId, int gonderenId) {
		if (!ServerPlayNetworking.canSend(o, GorselPayload.TYPE)) return;
		ServerPlayNetworking.send(o, new GorselPayload(TUR_PING, 0, 0, hedefId, f(p.x, p.y, p.z, tur, gonderenId)));
	}

	/**
	 * Yalnız bu oyuncunun gördüğü yer görseli (LoL: rakibin göremediği halka; Akali'nin Suikastçı İşareti).
	 * @return kimlik (erken bitirmek için {@link #bitirYalniz}); gönderilemediyse -1
	 */
	public static int yerYalniz(ServerPlayer o, int stil, Vec3 p, double yaricap, int sure) {
		if (!ServerPlayNetworking.canSend(o, GorselPayload.TYPE)) return -1;
		p = Hedefleme.zemineOturt(o.level(), p, 1.5);
		int id = yeniId();
		ServerPlayNetworking.send(o, new GorselPayload(TUR_YER, stil, id, -1, f(p.x, p.y, p.z, yaricap, sure)));
		return id;
	}

	/**
	 * Yalnız bu oyuncunun gördüğü, varlığı takip eden görsel (LoL: yalnız sahibinin gördüğü işaret; Caitlyn'in kapana / ağa
	 * yakalanan hedefteki Kafadan Vuruş nişanı). Sis kuralı {@link #varlik} ile aynı: oyuncu varlığı görmüyorsa gönderilmez.
	 * @return kimlik ({@link #bitirYalniz}); gönderilmediyse -1
	 */
	public static int varlikYalniz(ServerPlayer o, int stil, Entity e, double boyut, int sure) {
		if (!ServerPlayNetworking.canSend(o, GorselPayload.TYPE) || !Sis.izleyenAlir(o, e)) return -1;
		int id = yeniId();
		ServerPlayNetworking.send(o, new GorselPayload(TUR_VARLIK, stil, id, e.getId(), f(boyut, sure)));
		return id;
	}

	/** {@link #yerYalniz} / {@link #varlikYalniz} görselini erken bitirir. */
	public static void bitirYalniz(ServerPlayer o, int id) {
		if (id < 0 || !ServerPlayNetworking.canSend(o, GorselPayload.TYPE)) return;
		ServerPlayNetworking.send(o, new GorselPayload(TUR_BITIR, 0, id, -1, f(o.getX(), o.getY(), o.getZ())));
	}

	public static void patlama(ServerLevel level, int stil, Vec3 p, double boyut, int sure) {
		gonder(level, p, new GorselPayload(TUR_PATLAMA, stil, 0, -1, f(p.x, p.y, p.z, boyut, sure)), sahipli(alanda(p, boyut), p), sure);
	}

	/** Yere çizilen dokulu daire/halka. @return kimlik (erken bitirmek için) */
	public static int yer(ServerLevel level, int stil, Vec3 p, double yaricap, int sure) {
		p = Hedefleme.zemineOturt(level, p, 1.5); // yer görseli toprağın içinde kalmasın
		int id = yeniId();
		gonder(level, p, new GorselPayload(TUR_YER, stil, id, -1, f(p.x, p.y, p.z, yaricap, sure)), sahipli(alanda(p, yaricap), p), sure);
		return id;
	}

	public static void kafes(ServerLevel level, int stil, Vec3 p, double yaricap, int gecikme, int sure) {
		p = Hedefleme.zemineOturt(level, p, 1.5);
		gonder(level, p, new GorselPayload(TUR_KAFES, stil, 0, -1, f(p.x, p.y, p.z, yaricap, gecikme, sure)), sahipli(alanda(p, yaricap), p),
				gecikme + sure);
	}

	/** @return kimlik (ör. kırılan duvarı erken bitirmek için) */
	public static int isin(ServerLevel level, int stil, Vec3 a, Vec3 b, double genislik, int sure) {
		int id = yeniId();
		gonder(level, a, new GorselPayload(TUR_ISIN, stil, id, -1, f(a.x, a.y, a.z, b.x, b.y, b.z, genislik, sure)), sahipli(cizgide(a, b), a), sure);
		return id;
	}

	/** İki varlık arasında, ikisini takip eden bağ (zincir, fener ipi, büyü bağı). @return kimlik */
	public static int bag(ServerLevel level, int stil, Entity a, Entity b, double kalinlik, int sure) {
		int id = yeniId();
		gonder(level, a::position, new GorselPayload(TUR_BAG, stil, id, a.getId(), f(b.getId(), sure, kalinlik)),
				o -> Sis.izleyenAlir(o, a) || Sis.izleyenAlir(o, b), sure, () -> !a.isRemoved() && !b.isRemoved());
		return id;
	}

	public static void sutun(ServerLevel level, int stil, Vec3 p, double yaricap, double yukseklik, int sure) {
		gonder(level, p, new GorselPayload(TUR_SUTUN, stil, 0, -1, f(p.x, p.y, p.z, yaricap, yukseklik, sure)), sahipli(alanda(p, yaricap), p), sure);
	}

	/** Bir varlığın etrafında, onu takip eden efekt (kökleme halkaları, kalkan baloncuğu...). */
	public static int varlik(ServerLevel level, int stil, Entity e, double boyut, int sure) {
		int id = yeniId();
		gonder(level, e::position, new GorselPayload(TUR_VARLIK, stil, id, e.getId(), f(boyut, sure)), o -> Sis.izleyenAlir(o, e), sure,
				() -> !e.isRemoved());
		return id;
	}

	/** Gökten {@code sure} tick'te yere inen küre. */
	public static void dusen(ServerLevel level, int stil, Vec3 yer, int sure, double boyut) {
		gonder(level, yer, new GorselPayload(TUR_DUSEN, stil, 0, -1, f(yer.x, yer.y, yer.z, sure, boyut)), sahipli(alanda(yer, boyut), yer), sure);
	}

	/**
	 * Maç başı/sonu temizliği ({@link MacTemizligi}): bütün istemcilerde süren efektler (alanlar, tuzaklar, gölgeler, mermiler)
	 * silinir; sunucudaki bekleyen/izlenen kayıtlar atılır. Sahibini bilmeyen kendiliğinden sönen efektler de böylece gider.
	 */
	public static void hepsiniTemizle(net.minecraft.server.MinecraftServer server) {
		BEKLEYEN.clear();
		SUREN.clear();
		ALICI.clear();
		GorselPayload p = new GorselPayload(TUR_TEMIZLE, 0, 0, -1, List.of());
		for (ServerPlayer o : server.getPlayerList().getPlayers()) {
			if (ServerPlayNetworking.canSend(o, GorselPayload.TYPE)) ServerPlayNetworking.send(o, p);
		}
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("GorselEfekt", com.kuzencraft.sampiyonlar.mac.MacDurumu.SON, b -> hepsiniTemizle(b.server()), b -> hepsiniTemizle(b.server()), b -> hepsiniTemizle(b.server())); com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("GorselEfekt.gecGonderilen", () -> gecGonderilen = 0); } // sıfırlama defteri
}
