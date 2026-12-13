package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.opak;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.MacYapisi;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Maç yapıları ({@link MacYapisi}: kule, inhibitör, nexus): büyük can çubuğu (her zaman takım renginde — gri okunmuyordu;
 * yapılar LoL'deki gibi sisten etkilenmez), inhibitörde süzülen kristal ışığı (nexusunki {@link NexusGorseli}'nde),
 * düşman kulesine yaklaşınca yerde saldırı menzili çemberi (LoL'deki gibi; içine girince kırmızılaşır).
 * Çemberin yüksekliği kule başına bir kez, çemberin geçtiği zeminden ölçülür ve sabit kalır.
 */
public final class KuleGorseli {
	private static final double CUBUK_MENZILI = 48;
	/** Daire olmayan menzil şeklinin sınırındaki çizgi parçası sayısı. */
	private static final int SEKIL_PARCA = 120;

	private KuleGorseli() {}

	static void ciz(Ciz c) {
		Minecraft mc = Minecraft.getInstance();
		var level = mc.level;
		if (level == null || mc.player == null) return;
		String benim = mc.player.getTeam() == null ? null : mc.player.getTeam().getName();
		double menzil = LolVeri.blok(LolVeri.yapilar().get("menzil").getAsDouble());
		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof MacYapisi yapi) || !e.isAlive()) continue;
			LivingEntity govde = yapi.varlik();
			Vec3 taban = govde.getPosition(c.kesir);
			if (taban.distanceToSqr(c.kamera) > CUBUK_MENZILI * CUBUK_MENZILI) continue;
			int rgb = com.kuzencraft.sampiyonlar.client.TakimRengi.renk(Takimlar.MAVI.equals(yapi.takim()), 0x4E9BFF, 0xFF4E4E);
			cubuk(c, govde, cubukYeri(c, govde, taban), rgb);
			if (!(e instanceof VadiYapisi y)) continue; // nexus: ışığı NexusGorseli'nde, menzil çemberi yok
			if (!(y instanceof Kule)) {
				Vec3 m = taban.add(0, y.getBbHeight() * 0.6 + 0.15 * Mth.sin(c.zaman * 0.1F), 0);
				c.kure(katki("parilti"), m, 2.4F, 0, renk(rgb, 0.5F, true));
				c.kure(katki("halka_ince"), m, 1.6F, c.zaman * 0.04F, renk(0xFFFFFF, 0.6F, true));
				continue;
			}
			// Menzil çemberi: sadece düşman kulesi, yaklaşınca belirir ("halka_ince" çizgisi yarıçapın %86-93'ünde)
			if (benim == null || benim.equals(y.takim())) continue;
			Kule k = (Kule) y;
			menzil = k.menzil(); // haritaya özgü olabilir
			double dx = mc.player.getX() - taban.x, dz = mc.player.getZ() - taban.z;
			double uzak = Math.sqrt(dx * dx + dz * dz);
			if (uzak > menzil + 8) continue;
			// Kırmızı: kule sana vurabilir (menzil şeklinin içinde ve arada duvar yok; sunucuyla aynı hesap)
			boolean icinde = k.menzilde(mc.player);
			float alfa = (float) Math.min(1, (menzil + 8 - uzak) / 6);
			int argb = renk(icinde ? 0xFF3030 : 0xFFD0A0, 0.75F * alfa, true);
			cemberCiz(c, k, taban, cemberY(level, y, menzil), argb);
		}
	}

	/**
	 * Menzil sınırı keskin çizgi parçalarıyla: şeritli kule (koridor boyunca uzun, arkasında LoL'ün 750'si) de düz daireli
	 * kule (inhibitör/nexus kuleleri; {@link Kule#menzilSiniri} her yönde aynı) de aynı yoldan çizilir. Eskiden düz daire
	 * "halka_ince" dokusuyla çiziliyordu; bulanık ve yumuşak görünüyordu (kullanıcı, 15 Kasım 2026).
	 */
	private static void cemberCiz(Ciz c, Kule k, Vec3 taban, double cy, int argb) {
		CEMBER_CIZIMI++;
		Vec3 onceki = null, ilk = null;
		for (int i = 0; i <= SEKIL_PARCA; i++) {
			double a = i * Math.PI * 2 / SEKIL_PARCA, cx = Math.cos(a), cz = Math.sin(a);
			double r = k.menzilSiniri(cx, cz);
			Vec3 p = i == SEKIL_PARCA ? ilk : new Vec3(taban.x + cx * r, cy, taban.z + cz * r);
			if (ilk == null) ilk = p;
			if (onceki != null) c.zeminSerit(katki("serit"), onceki, p, 0.3F, argb, 0, 1);
			onceki = p;
		}
	}

	/** Testler için: keskin çember yolundan çizilen çember sayısı (bütün kule türleri bu yoldan geçer). */
	public static int CEMBER_CIZIMI;

	/**
	 * Can çubuğunun yeri. Kule: göz hizasında (zeminden 3 blok), kulenin kameraya bakan yüzünün önünde. Hazır haritanın taş
	 * kuleleri ~12 blok boyunda ve sütunlu; tepeye konan çubuk hem çok yüksekte kalıyor hem de taş taç içinde görünmüyordu
	 * (kullanıcı, 14 Kasım 2026: "kırmızı bayrakların önüne, göz hizasına"). Diğer yapılar: tepelerinin üstünde.
	 */
	private static Vec3 cubukYeri(Ciz c, LivingEntity y, Vec3 taban) {
		if (!(y instanceof Kule)) return taban.add(0, y.getBbHeight() + 0.8, 0);
		Vec3 yon = new Vec3(c.kamera.x - taban.x, 0, c.kamera.z - taban.z);
		double uzak = yon.length();
		double pay = y.getBbWidth() / 2 + 1.2;
		// Kamera kulenin içine çok yakınsa öne itme (çubuk kameranın arkasına düşmesin)
		Vec3 one = uzak < 1.0E-3 ? Vec3.ZERO : yon.scale(Math.min(pay, uzak * 0.5) / uzak);
		return taban.add(one).add(0, Math.min(3.0, y.getBbHeight() + 0.8), 0);
	}

	/** Kule kimliği → çemberin sabit yüksekliği. */
	private static final java.util.Map<Integer, Double> CEMBER_Y = new java.util.HashMap<>();

	/** Bağlantı kesilince / yeni dünyada: kimlikler başka dünyada başka varlıklara ait. */
	public static void sifirla() {
		CEMBER_Y.clear();
	}

	/**
	 * Çemberin çizileceği yükseklik: menzil çizgisinin geçtiği 32 noktadaki zemin yüksekliklerinin ortancası (koridor
	 * zemini; çukur ya da duvar tek tük noktalar sonucu değiştirmez). Parçalar yüklenince bir kez hesaplanır.
	 */
	private static double cemberY(net.minecraft.client.multiplayer.ClientLevel level, VadiYapisi y, double menzil) {
		Double v = CEMBER_Y.get(y.getId());
		if (v != null) return v;
		double[] h = new double[32];
		for (int i = 0; i < h.length; i++) {
			double a = i * Math.PI * 2 / h.length;
			int bx = (int) Math.floor(y.getX() + Math.cos(a) * menzil), bz = (int) Math.floor(y.getZ() + Math.sin(a) * menzil);
			if (!level.hasChunk(bx >> 4, bz >> 4)) return y.getY() + 0.05;
			h[i] = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
		}
		java.util.Arrays.sort(h);
		double sonuc = h[h.length / 2] + 0.06;
		if (CEMBER_Y.size() > 256) CEMBER_Y.clear();
		CEMBER_Y.put(y.getId(), sonuc);
		return sonuc;
	}

	/**
	 * Can çubuğuna bakarak nişan ({@link CubukNisani}; Ar-Ge 27 tur 4): çizilen yapı çubuğunun (arka şerit: en
	 * {@code uzun + 0,12}, boy 0,34) ekran dikdörtgeni aday olur. Bakış kilidi yok (yalnız şampiyonda); yapı gövdesi büyük
	 * olduğundan ışın çoğu zaman onu zaten bulur, çubuk uzaktan / yandan bakışı kolaylaştırır.
	 */
	private static void nisanAdayi(Ciz c, LivingEntity y, Vec3 tepe, float uzun) {
		if (KatmanAnahtari.cubukKapali) return;
		double[] e = GostergeYerlesimi.ekranda(c, tepe);
		if (e == null) return;
		double w = (uzun / 2.0 + 0.06) / e[2], h = 0.17 / e[2];
		CubukNisani.aday(y.getId(), false, e[2], e[0] - w, e[0] + w, e[1] - h, e[1] + h, GostergeYerlesimi.ayar("mcNisanPayi") * 2 * h);
	}

	private static void cubuk(Ciz c, LivingEntity y, Vec3 tepe, int rgb) {
		float oran = Math.max(0, Math.min(1, y.getHealth() / Math.max(1, y.getMaxHealth())));
		Vec3 bakis = tepe.subtract(c.kamera);
		// Ekrana hizalı (Ar-Ge 27 tur 2): geniş görüş açısında ekran kenarındaki yapı çubuğu eğik durmasın
		Vec3 sag = CanCubugu.ekranSag(c);
		float uzun = y instanceof VadiYapisi v && !v.tur().kule() ? 2.6F : 3.2F; // inhibitör kısa; kule ve nexus uzun
		Vec3 sol = tepe.subtract(sag.scale(uzun / 2)), sagUc = tepe.add(sag.scale(uzun / 2));
		nisanAdayi(c, y, tepe, uzun);
		c.serit(opak("beyaz"), sol.subtract(sag.scale(0.06)), sagUc.add(sag.scale(0.06)), 0.34F, renk(0x101014, 1, false), 0, 1, 0);
		Vec3 one = bakis.normalize().scale(-0.03);
		// Kaplama (LoL can çubuğundaki 5 parça): kalan kaplamaların dilim sınırlarında çubuk ayrı parçalar hâlinde, aralarında
		// boşlukla çizilir. Eskiden tek çubuğun üstüne koyu çentik bindiriliyordu; yakından bakınca kenardaki çentikler
		// perspektifle çubuğun arkasında kalıp kayboluyordu (uzakta 4, yakında 3 parça görünüyordu; kullanıcı, 14 Kasım 2026).
		int kaplama = y instanceof Kule k0 ? k0.kaplama() : 0;
		double bosluk = 0.035, dolu = 0;
		for (int i = 0; i < Math.max(1, kaplama); i++) {
			double bas = kaplama > 1 ? (double) i / 5 : 0, son = kaplama > 1 && i < kaplama - 1 ? (double) (i + 1) / 5 : 1;
			double a0 = uzun * bas + (bas > 0 ? bosluk : 0), a1 = Math.min(uzun * son - (son < 1 ? bosluk : 0), uzun * oran);
			if (a1 <= a0) continue;
			c.serit(opak("beyaz"), sol.add(one).add(sag.scale(a0)), sol.add(one).add(sag.scale(a1)), 0.22F, renk(rgb, 1, false), 0, 1, 0);
			dolu = a1;
		}
		KatmanAnahtari.YAPI_CUBUKLARI.put(y.getId(), (float) (dolu / uzun)); // testler: salt okunur
		if (!(y instanceof Kule k)) return;
		// Siper: çubuğun üstünde altın şerit (yük başına çeyrek)
		int siper = k.siperYuku();
		if (siper > 0) {
			Vec3 ust = sol.add(one).add(CanCubugu.ekranUst(c).scale(0.24));
			c.serit(opak("beyaz"), ust, ust.add(sag.scale(uzun * siper / 4.0)), 0.08F, renk(0xFFD040, 1, false), 0, 1, 0);
		}
		// Kristal Büyümesi: çubuğun sağında büyüdükçe irileşen mor kristal (ilk vuran şampiyon gerçek hasar verir)
		int kristal = k.kristal();
		if (kristal > 0) {
			float g = kristal / 100F;
			Vec3 p = sagUc.add(sag.scale(0.45)).add(one);
			c.kure(katki("parilti"), p, 0.8F + 0.6F * g, 0, renk(0x8A5AFF, 0.55F, true));
			c.kure(katki("yildiz"), p, 0.4F + 0.4F * g, c.zaman * 0.04F, renk(0xD8B0FF, 1, true));
		}
	}
}
