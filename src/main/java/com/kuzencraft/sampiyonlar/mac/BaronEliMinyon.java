package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;

/**
 * Baron Eli'nin minyonlara etkisi (LoL wiki Hand of Baron). Baron Elli şampiyonun 600 birimi içinde güçsüz dost minyon
 * varsa 1450 birimdeki bütün dost minyonlar güçlenir; 1500 birimde Baron Elli kimse kalmayınca güç biter.
 * <ul>
 *   <li>Hepsi: en düşük hız yakındaki şampiyonların ortalamasının %92.5'i (en çok 500).</li>
 *   <li>Yakın: +75 menzil, %30 büyük, rakip minyon/kuleye 500 birimde %50 hız, şampiyondan %50-70 / minyondan %85 az hasar.</li>
 *   <li>Büyücü: +100 menzil, mermi 900, +20 SG, şampiyondan %50-70 az hasar.</li>
 *   <li>Kuşatma: +750 menzil, mermi 1600, saldırı hızı yarı, +50 SG, yapıya taban×2 + bonus×3, diğerlerine taban + bonus×2,
 *       200 birim sıçrama, %30 büyük.</li>
 *   <li>Süper: 800 birimde %50 hız, %25 saldırı hızı, %15 büyük.</li>
 * </ul>
 * Yakın ve büyücü minyon alan/süreli/ek hasardan da %15 az alır. Değerler {@code epik.baron.el.minyon}.
 */
public final class BaronEliMinyon {
	private static final Set<Minyon> GUCLU = Collections.newSetFromMap(new WeakHashMap<>());
	private static final net.minecraft.resources.Identifier BOY = Sampiyonlar.id("baron_eli_boy");
	private static final net.minecraft.resources.Identifier HIZ = Sampiyonlar.id("baron_eli_hiz");

	private BaronEliMinyon() {}

	private static JsonObject veri() {
		return LolVeri.epik().getAsJsonObject("baron").getAsJsonObject("el").getAsJsonObject("minyon");
	}

	private static JsonObject tur(Minyon m) {
		return veri().getAsJsonObject(m.tur().id);
	}

	public static boolean guclu(Minyon m) {
		return GUCLU.contains(m);
	}

	static void sifirla() {
		for (Minyon m : new ArrayList<>(GUCLU)) birak(m);
		GUCLU.clear();
	}

	// --- Güçlenme (saniyede iki kez) -------------------------------------------------------------------

	static void tick(MinecraftServer server, int simdi) {
		if (simdi % 10 != 0) return;
		ServerLevel level = VadiNoktalari.seviye(server);
		JsonObject v = veri();
		double guc = LolVeri.blok(v.get("guclendirme").getAsDouble()), yay = LolVeri.blok(v.get("yayilma").getAsDouble()),
				kayip = LolVeri.blok(v.get("kayip").getAsDouble());
		List<ServerPlayer> elli = new ArrayList<>();
		for (ServerPlayer p : Mac.katilimcilar(server)) if (Epikler.baronEli(p) && !Mac.oluMu(p)) elli.add(p);
		// Kayıp: 1500 birimde Baron Elli dost yok
		for (Minyon m : new ArrayList<>(GUCLU)) {
			boolean var = false;
			for (ServerPlayer p : elli) if (m.takim().equals(Takimlar.takimi(p)) && p.distanceTo(m) <= kayip) var = true;
			if (!var || !m.isAlive()) birak(m);
		}
		for (ServerPlayer p : elli) {
			String t = Takimlar.takimi(p);
			List<Minyon> yakin = level.getEntitiesOfClass(Minyon.class, p.getBoundingBox().inflate(yay, 6, yay),
					m -> m.isAlive() && t.equals(m.takim()) && m.distanceTo(p) <= yay);
			boolean tetik = false;
			for (Minyon m : yakin) if (!GUCLU.contains(m) && m.distanceTo(p) <= guc) tetik = true;
			if (!tetik) continue;
			for (Minyon m : yakin) {
				if (GUCLU.add(m)) {
					level.sendParticles(ParticleTypes.WITCH, m.getX(), m.getY() + 1, m.getZ(), 8, 0.3, 0.4, 0.3, 0);
				}
			}
		}
		// Boy ve hız
		for (Minyon m : GUCLU) {
			JsonObject k = tur(m);
			if (k.has("boy")) {
				m.getAttribute(Attributes.SCALE).addOrUpdateTransientModifier(new AttributeModifier(BOY, k.get("boy").getAsDouble(),
						AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
			}
			double taban = m.lolHiz(), son = taban;
			if (k.has("hiz") && rakipYakinda(level, m, LolVeri.blok(k.get("hizMenzili").getAsDouble()))) son *= 1 + k.get("hiz").getAsDouble();
			son = Math.max(son, enAzHiz(level, m));
			double oran = Minyonlar.hizOzniteligi(son) / Math.max(1.0E-6, Minyonlar.hizOzniteligi(taban)) - 1;
			m.getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(new AttributeModifier(HIZ, oran,
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			if (m.tickCount % 40 == 0) level.sendParticles(ParticleTypes.WITCH, m.getX(), m.getY() + 0.2, m.getZ(), 3, 0.3, 0, 0.3, 0);
		}
	}

	private static void birak(Minyon m) {
		GUCLU.remove(m);
		m.getAttribute(Attributes.SCALE).removeModifier(BOY);
		m.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(HIZ);
	}

	/** Yakındaki (1450 birim) şampiyonların ortalama LoL hızının %92.5'i, en çok 500. */
	static double enAzHiz(ServerLevel level, Minyon m) {
		JsonObject v = veri();
		double r = LolVeri.blok(v.get("yayilma").getAsDouble()), t = 0;
		int n = 0;
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, m.getBoundingBox().inflate(r, 6, r), p -> Mac.katilimciMi(p) && !Mac.oluMu(p))) {
			Statlar st = Hasar.statlar(p);
			if (st == null || p.distanceTo(m) > r) continue;
			t += st.hareketHizi();
			n++;
		}
		return n == 0 ? 0 : Math.min(v.get("enAzHizSiniri").getAsDouble(), t / n * v.get("enAzHizOrani").getAsDouble());
	}

	private static boolean rakipYakinda(ServerLevel level, Minyon m, double r) {
		AABB kutu = m.getBoundingBox().inflate(r + 3, 6, r + 3);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, kutu, e -> e instanceof Minyon || e instanceof Kule)) {
			String t = e instanceof Minyon o ? o.takim() : ((Kule) e).takim();
			if (!t.equals(m.takim()) && e.isAlive() && Math.max(0, e.distanceTo(m) - e.getBbWidth() / 2) <= r) return true;
		}
		return false;
	}

	// --- Minyon kancaları ----------------------------------------------------------------------------------

	static double menzilEk(Minyon m) {
		if (!guclu(m)) return 0;
		JsonObject k = tur(m);
		return k.has("menzil") ? LolVeri.blok(k.get("menzil").getAsDouble()) : 0;
	}

	static int saldiriAraligi(Minyon m, int aralik) {
		if (!guclu(m)) return aralik;
		JsonObject k = tur(m);
		return k.has("saldiriHizi") ? Math.max(1, (int) Math.round(aralik / (1 + k.get("saldiriHizi").getAsDouble()))) : aralik;
	}

	static double mermiHizi(Minyon m, double hiz) {
		if (!guclu(m)) return hiz;
		JsonObject k = tur(m);
		return k.has("mermiHizi") ? k.get("mermiHizi").getAsDouble() : hiz;
	}

	/** Güçlü minyonun ek SG'si (büyücü +20, kuşatma +50). */
	public static double ekSg(Minyon m) {
		if (!guclu(m)) return 0;
		JsonObject k = tur(m);
		return k.has("sg") ? k.get("sg").getAsDouble() : 0;
	}

	/** Güçlü kuşatma minyonunun vuruşu: yapıya taban×2 + bonus×3, diğerlerine taban + bonus×2 (yoksa -1). */
	static double kusatmaHasari(Minyon m, LivingEntity e, double taban) {
		if (!guclu(m) || m.tur() != Minyon.Tur.KUSATMA) return -1;
		JsonObject k = tur(m);
		double bonus = ekSg(m);
		if (e instanceof Kule || e instanceof Nexus || e instanceof VadiYapisi) {
			return taban * k.get("yapiTaban").getAsDouble() + bonus * k.get("yapiBonus").getAsDouble();
		}
		return taban * k.get("digerTaban").getAsDouble() + bonus * k.get("digerBonus").getAsDouble();
	}

	/** Güçlü kuşatma minyonu: vurduğu yerin 200 birimindeki diğer rakip minyonlara ve şampiyonlara aynı vuruş. */
	static void sicrama(Minyon m, LivingEntity hedef) {
		if (!guclu(m) || m.tur() != Minyon.Tur.KUSATMA || !(m.level() instanceof ServerLevel level)) return;
		double r = LolVeri.blok(tur(m).get("sicrama").getAsDouble());
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, hedef.getBoundingBox().inflate(r, 2, r),
				e -> e != hedef && e.isAlive() && (e instanceof Minyon o && !o.takim().equals(m.takim())
						|| e instanceof ServerPlayer p && Mac.katilimciMi(p) && !Mac.oluMu(p) && !m.takim().equals(Takimlar.takimi(p))))) {
			if (e.distanceTo(hedef) > r) continue;
			Hasar.proc(() -> Hasar.birimden(m, e, m.saldiriHasari(e), false));
		}
		level.sendParticles(ParticleTypes.EXPLOSION, hedef.getX(), hedef.getY() + 0.5, hedef.getZ(), 1, 0, 0, 0, 0);
	}

	/** Şampiyondan gelen hasar çarpanı (yakın/büyücü: 20. dk %50, 30. dk %58, 40. dk %70). */
	public static double sampiyonCarpani(Minyon m) {
		if (!guclu(m) || !tur(m).has("sampiyonAzaltma")) return 1;
		JsonObject a = veri().getAsJsonObject("sampiyonAzaltma");
		return 1 - parcali(a.getAsJsonArray("dakika"), a.getAsJsonArray("deger"), Mac.oyunSuresi() / 1200.0);
	}

	/** Minyondan gelen hasar çarpanı (yakın: %85 az). */
	public static double minyonCarpani(Minyon m, LivingEntity kaynak) {
		if (!guclu(m) || !(kaynak instanceof Minyon) || !tur(m).has("minyonAzaltma")) return 1;
		return 1 - tur(m).get("minyonAzaltma").getAsDouble();
	}

	/** Alan/süreli/ek hasar (yani normal vuruş olmayan) çarpanı: yakın ve büyücü %15 az. */
	public static double alanCarpani(Minyon m, boolean otomatik) {
		if (otomatik || !guclu(m) || !tur(m).has("sampiyonAzaltma")) return 1;
		return 1 - veri().get("alanAzaltma").getAsDouble();
	}

	/** Noktalar arası doğrusal (uçlarda sabit). */
	static double parcali(JsonArray x, JsonArray y, double t) {
		if (t <= x.get(0).getAsDouble()) return y.get(0).getAsDouble();
		for (int i = 1; i < x.size(); i++) {
			double x0 = x.get(i - 1).getAsDouble(), x1 = x.get(i).getAsDouble();
			if (t <= x1) return y.get(i - 1).getAsDouble() + (y.get(i).getAsDouble() - y.get(i - 1).getAsDouble()) * (t - x0) / (x1 - x0);
		}
		return y.get(y.size() - 1).getAsDouble();
	}

	/** Testler için: minyonu hemen güçlendir. */
	public static void guclendir(Minyon m) {
		GUCLU.add(m);
	}
}
