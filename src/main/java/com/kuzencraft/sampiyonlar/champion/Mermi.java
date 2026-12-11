package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Parçacıklarla görünen, sunucuda ilerleyen büyü mermisi (gerçek bir varlık değildir).
 * Düz gidebilir ya da bir hedefi takip edebilir; duvarda durur; en fazla {@code maksIsabet} düşmana çarpar.
 *
 * <pre>
 * Mermi.firlat(new Mermi(oyuncu, baslangic, yon, 1.5, 16)
 *     .maksIsabet(2)
 *     .iz(p -> level.sendParticles(...))
 *     .isabet((hedef, m) -> ...));
 * </pre>
 */
public final class Mermi {
	private static final List<Mermi> AKTIF = new ArrayList<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			List<Mermi> yeni = new ArrayList<>();
			// isabet geri çağrıları yeni mermi fırlatabilir; listeyi bozmamak için ayrı tut
			ArrayList<Mermi> kopya = new ArrayList<>(AKTIF);
			AKTIF.clear();
			for (Mermi m : kopya) {
				boolean[] devam = {false};
				// hatalı mermi (isabet geri çağrısı) atılır, diğerleri ve sunucu sürer
				HataKalkani.calistir("mermi (" + m.sahip.getScoreboardName() + ")", () -> Baglam.icinde(m.sahip, () -> devam[0] = m.tick()));
				if (devam[0]) yeni.add(m);
			}
			AKTIF.addAll(0, yeni);
		});
	}

	/** Mermileri durduran engeller (ör. Rüzgar Kılıcı'nın duvarı): (konum, atan) için true dönerse mermi yok olur. */
	public interface Engel {
		boolean engeller(Vec3 konum, net.minecraft.world.entity.LivingEntity atan);
	}

	public static final List<Engel> ENGELLER = new ArrayList<>();

	/**
	 * Mermi sistemi dışındaki uçan saldırılar (minyon ve şampiyon normal vuruşları) için: {@code onceki → simdi} yolunda bir
	 * engel (rüzgar duvarı) var mı? Varsa engel noktasında bulut çıkarır.
	 */
	public static boolean engellendi(ServerLevel level, Vec3 onceki, Vec3 simdi, net.minecraft.world.entity.LivingEntity atan) {
		if (ENGELLER.isEmpty()) return false;
		int adim = Math.max(1, (int) Math.ceil(onceki.distanceTo(simdi) / 0.4));
		for (int i = 1; i <= adim; i++) {
			Vec3 k = onceki.lerp(simdi, i / (double) adim);
			for (Engel e : ENGELLER) {
				if (e.engeller(k, atan)) {
					level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, k.x, k.y, k.z, 6, 0.1, 0.1, 0.1, 0.02);
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Harita boyu ultinin gerçek menzili: hazır Vadi'de (ayrı boyut ya da yerleşim) harita sınırında kesilir
	 * ({@link com.kuzencraft.sampiyonlar.mac.yerlesim.VadiMaskesi#yolBoyu}); başka dünyada ve haritada menzil aynen.
	 * Minimap önizlemesi ({@code MinimapHud.nisanYolu}) aynı hesabı yapar.
	 */
	public static double haritaMenzili(ServerLevel level, Vec3 bas, Vec3 yon, double menzil) {
		var n = com.kuzencraft.sampiyonlar.mac.VadiNoktalari.get(level.getServer());
		if (!n.vadiMi() || level != com.kuzencraft.sampiyonlar.mac.VadiNoktalari.seviye(level.getServer())) return menzil;
		var y = n.yerlesim();
		Vec3 d = yon.normalize();
		return com.kuzencraft.sampiyonlar.mac.yerlesim.VadiMaskesi.yolBoyu(com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir(), bas.x - y.kx(), bas.z - y.kz(), d.x, d.z, menzil);
	}

	public static void firlat(Mermi m) {
		if (m.gorselStil > 0 && m.sahip.level() instanceof ServerLevel level) {
			m.gorselId = GorselEfekt.mermi(level, m.gorselStil, m.konum, m.yon, m.hiz, m.kalan, m.gorselBoyut,
					m.geriDonen ? m.sahip : m.takip, m.geriDonen,
					m.hizlanmaMesafe == Double.MAX_VALUE ? -1 : m.hizlanmaMesafe, m.sonHiz);
		}
		AKTIF.add(m);
	}

	public final ServerPlayer sahip;
	private Vec3 konum;
	/** Atıldığı nokta (yenilenen görselin sis kuralı). */
	private final Vec3 atis;
	private Vec3 yon;
	private double hiz;
	private double kalan;
	private double gidilen;
	private double hizlanmaMesafe = Double.MAX_VALUE;
	private double sonHiz;
	private java.util.function.Predicate<LivingEntity> filtre = e -> true;
	private int maksIsabet = 1;
	private double genislik = 0.7;
	private LivingEntity takip;
	private Consumer<Vec3> iz = p -> {};
	private BiConsumer<LivingEntity, Mermi> isabet = (h, m) -> {};
	private Consumer<Vec3> bitince = p -> {};
	private Consumer<Vec3> engellenince;
	private final Set<UUID> vurulan = new HashSet<>();
	private int isabetSayisi;
	private boolean geriDonen;
	private boolean donuyor;
	private boolean duvardanGecer;
	private double dikeyPay;
	private int gorselStil;
	private float gorselBoyut = 1;
	private int gorselId;
	private boolean durdu;

	/**
	 * @param hiz   blok / tick
	 * @param menzil en fazla kaç blok gider
	 */
	public Mermi(ServerPlayer sahip, Vec3 baslangic, Vec3 yon, double hiz, double menzil) {
		this.sahip = sahip;
		this.konum = baslangic;
		this.atis = baslangic;
		this.yon = yon.normalize();
		this.hiz = hiz;
		this.kalan = menzil;
	}

	public Mermi maksIsabet(int n) {
		this.maksIsabet = n;
		return this;
	}

	public Mermi genislik(double g) {
		this.genislik = g;
		return this;
	}

	/** Sadece bu koşulu sağlayan düşmanlara çarpar (ör. Mega Roket minyonlardan geçip ilk şampiyonda patlar). */
	public Mermi filtre(java.util.function.Predicate<LivingEntity> f) {
		this.filtre = f;
		return this;
	}

	/** {@code mesafe} blok gittikten sonra hızı {@code yeniHiz}'e çıkar (blok/tick). */
	public Mermi hizlan(double mesafe, double yeniHiz) {
		this.hizlanmaMesafe = mesafe;
		this.sonHiz = yeniHiz;
		return this;
	}

	/** Atıldığı noktadan beri gidilen yol (blok). */
	public double gidilen() {
		return gidilen;
	}

	/** Hedefi takip eden mermi (ör. ulti). Takip edilen hedefe değince çarpar. */
	public Mermi takip(LivingEntity hedef) {
		this.takip = hedef;
		return this;
	}

	public Mermi iz(Consumer<Vec3> iz) {
		this.iz = iz;
		return this;
	}

	public Mermi isabet(BiConsumer<LivingEntity, Mermi> isabet) {
		this.isabet = isabet;
		return this;
	}

	/** Mermi durduğunda (menzil bitti, duvar ya da isabet sınırı) son konumla çağrılır. */
	public Mermi bitince(Consumer<Vec3> bitince) {
		this.bitince = bitince;
		return this;
	}

	/**
	 * Rüzgar duvarı gibi bir {@link #ENGELLER} mermiyi durdurunca son konumla çağrılır ({@link #bitince} çağrılmaz:
	 * patlayan mermiler duvarda patlamasın). Ör. Zirve Kılıcı duvardan önce vurduğu şampiyona yine atılır.
	 */
	public Mermi engellenince(Consumer<Vec3> f) {
		this.engellenince = f;
		return this;
	}

	/**
	 * Bumerang: menzilin sonunda sahibine geri döner, dönüşte aynı düşmanlara tekrar çarpabilir
	 * ve duvarlardan geçer. Sahibine ulaşınca biter.
	 */
	/** Bloklardan geçer (küresel ultiler gibi). Rüzgar duvarı gibi {@link #ENGELLER} yine durdurur. */
	public Mermi duvardanGecer() {
		this.duvardanGecer = true;
		return this;
	}

	/**
	 * İsabet kutusunun dikey yarı boyu (LoL 2B: harita boyu yatay mermi nehirdeki ve tepedeki hedefe de değer; json
	 * {@code mcDikeyPay}). 0 = genişlik kadar.
	 */
	public Mermi dikeyPay(double blok) {
		this.dikeyPay = blok;
		return this;
	}

	/** İstemcide dokulu görsel (bkz. {@link GorselEfekt} STIL_*). Parçacık izinin yerine ya da yanına. */
	public Mermi gorsel(int stil, float boyut) {
		this.gorselStil = stil;
		this.gorselBoyut = boyut;
		return this;
	}

	public Mermi geriDonen() {
		this.geriDonen = true;
		return this;
	}

	/** Dönüş yolunda mı (ör. dönüşte farklı hasar için). */
	public boolean donuyor() {
		return donuyor;
	}

	public Vec3 konum() {
		return konum;
	}

	public int isabetSayisi() {
		return isabetSayisi;
	}

	/**
	 * İsabet geri çağrısından mermiyi durdurur ({@link #bitince} bu noktada çağrılır): yoldaki minyonlara vurup ilk
	 * şampiyonda duran mermi (Dört Kurşun'un Ölümcül Çizgi'si, Saçma Haydut'un ultisi).
	 */
	public void dur() {
		durdu = true;
	}

	private void bitis() {
		if (gorselId > 0 && sahip.level() instanceof ServerLevel level) GorselEfekt.bitir(level, gorselId, konum);
		bitince.accept(konum);
	}

	private void geriDon() {
		donuyor = true;
		vurulan.clear();
		isabetSayisi = 0;
		maksIsabet = Integer.MAX_VALUE;
		kalan = Double.MAX_VALUE;
	}

	/**
	 * LoL'de yetenek atışları zeminde ilerler: yere (aşağı bakarak) ya da bir basamağa/yarım bloğa çarpan mermi
	 * gömülüp sönmez, yüzeyin üstünden yatay devam eder. Bir bloktan yüksek engel (duvar) ise durdurur.
	 * @return devam edilecek nokta; duvarsa null
	 */
	private Vec3 yerdeKay(ServerLevel level, Vec3 sonraki) {
		Vec3 duz = new Vec3(yon.x, 0, yon.z);
		if (takip == null && duz.lengthSqr() < 0.04) return null; // dimdik yere atılmış
		Vec3 zemin = Hedefleme.zemin(level, sonraki, ZEMIN_TIRMANMA, 0.0);
		if (zemin == null) return null;
		if (takip == null) yon = duz.normalize();
		return new Vec3(sonraki.x, zemin.y + ZEMIN_PAYI, sonraki.z);
	}

	/** Basamak tırmanma sınırı (blok): bir tam blok + yarım bloğun üstü. */
	static final double ZEMIN_TIRMANMA = 1.05;
	/** Zeminde kayan merminin yüzeyden yüksekliği (blok; kısa yaratıklara da değsin). */
	static final double ZEMIN_PAYI = 0.35;

	/** Yön/yükseklik değişince istemcideki düz giden görseli yeni yoldan yeniden başlat. */
	private void gorseliYenile(ServerLevel level, Vec3 yeni) {
		if (gorselStil <= 0 || gorselId <= 0) return;
		GorselEfekt.bitir(level, gorselId, konum);
		gorselId = GorselEfekt.mermi(level, gorselStil, yeni, yon, hiz, Math.max(0.5, kalan), gorselBoyut,
				geriDonen ? sahip : takip, geriDonen,
				hizlanmaMesafe == Double.MAX_VALUE ? -1 : Math.max(0, hizlanmaMesafe - gidilen), sonHiz, atis);
	}

	/** Atanın takımının üs geçidi ({@link com.kuzencraft.sampiyonlar.mac.Gecitler}): mermi içinden geçer; rakibinkinde durur. */
	private boolean kendiGecidi(ServerLevel level, Vec3 p) {
		net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(p);
		return com.kuzencraft.sampiyonlar.mac.Gecitler.gecebilir(sahip, bp, level.getBlockState(bp));
	}

	/** @return devam ediyorsa true */
	private boolean tick() {
		if (sahip.isRemoved() || !(sahip.level() instanceof ServerLevel level)) return false;
		double adim = 0.4;
		for (double d = 0; d < hiz; d += adim) {
			if (takip != null) {
				if (!takip.isAlive() || takip.level() != level) {
					bitis();
					return false;
				}
				yon = takip.getBoundingBox().getCenter().subtract(konum).normalize();
			}
			if (donuyor) {
				Vec3 eve = sahip.getEyePosition().add(0, -0.4, 0);
				if (eve.distanceToSqr(konum) < 1.0) {
					bitis();
					return false;
				}
				yon = eve.subtract(konum).normalize();
			}
			Vec3 sonraki = konum.add(yon.scale(adim));
			if (!donuyor && !duvardanGecer && Hedefleme.kati(level, sonraki) && !kendiGecidi(level, sonraki)) {
				Vec3 kay = yerdeKay(level, sonraki);
				if (kay == null) {
					if (geriDonen) {
						geriDon();
						continue;
					}
					bitis();
					return false;
				}
				sonraki = kay;
				gorseliYenile(level, sonraki);
			}
			konum = sonraki;
			kalan -= adim;
			gidilen += adim;
			if (gidilen >= hizlanmaMesafe) {
				hiz = sonHiz;
				hizlanmaMesafe = Double.MAX_VALUE;
			}
			for (Engel e : ENGELLER) {
				if (e.engeller(konum, sahip)) {
					level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, konum.x, konum.y, konum.z, 6, 0.1, 0.1, 0.1, 0.02);
					if (engellenince != null) {
						if (gorselId > 0) GorselEfekt.bitir(level, gorselId, konum);
						engellenince.accept(konum);
					}
					return false;
				}
			}
			iz.accept(konum);

			AABB kutu = new AABB(konum, konum).inflate(genislik, Math.max(genislik, dikeyPay), genislik);
			for (LivingEntity h : level.getEntitiesOfClass(LivingEntity.class, kutu, e -> KitleKontrol.dusmanMi(sahip, e) && filtre.test(e))) {
				if (takip != null && h != takip) continue;
				if (vurulan.add(h.getUUID())) {
					isabetSayisi++;
					isabet.accept(h, this);
					if (isabetSayisi >= maksIsabet || durdu) {
						bitis();
						return false;
					}
				}
			}
			if (kalan <= 0 && !donuyor) {
				if (geriDonen) {
					geriDon();
					continue;
				}
				bitis();
				return false;
			}
		}
		return true;
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}): uçan bütün mermiler isabet etmeden yok olur. */
	public static void hepsiniTemizle() {
		AKTIF.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Mermi", Mermi::hepsiniTemizle); } // sıfırlama defteri
}
