package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Botun bir karardaki algısı ({@link BotZeka#karar} başında bir kez toplanır): can oranı, saldırı menzili, koridor yolu,
 * 24 blok içindeki görünen rakip şampiyonlar, rakip/dost minyonlar, rakip yapılar (nexus dahil) ve kuleler (sisin gizlediği rakipler
 * yok sayılır). Davranışlar arası notlar ({@link #minyonSecimi}, {@link #sonVurus}, {@link #yapi}) da burada taşınır:
 * zincirdeki bir davranışın bulduğunu sonraki kullanır. Ortak geometri yardımcıları da burada (statik).
 */
final class BotAlgi {
	final PlayerState ps;
	final Statlar st;
	final String takim;
	/** Can oranı (0-1). */
	final double oran;
	/** Saldırı menzili (blok, {@link BotZeka#menzil}). */
	final double menzil;
	/** Kendi koridorunun yol noktaları (kendi nexusundan). */
	final List<Vec3> yol;
	final List<ServerPlayer> rakipler = new ArrayList<>();
	final List<Minyon> rakipMinyon = new ArrayList<>(), dostMinyon = new ArrayList<>();
	/** Rakibin yıkılacak yapıları ({@link MacYapisi}: kule, inhibitör, nexus). */
	final List<LivingEntity> rakipYapi = new ArrayList<>();
	final List<Kule> rakipKule = new ArrayList<>();
	/** Takım görevi ({@link BotTakim}): koridor / it / toplan / hedef / savun. */
	final BotTakim.Gorev gorev;

	// --- Davranışlar arası notlar (karar boyunca) ---
	/** Minyonsuz karar (ormancı ya da destek ortağının yanında): son vuruş yapılmaz. */
	boolean minyonsuz;
	/** Seçilen minyon ve son vuruş mu (null = yok). */
	BotSavas.MinyonSecimi minyonSecimi;
	/** Şimdi alınabilecek son vuruş var (minyon rakip kulesinin altında değil). */
	boolean sonVurus;
	/** Vurulacak rakip yapı (null = yok). */
	LivingEntity yapi;

	private BotAlgi(BotZeka z, PlayerState ps, Statlar st) {
		Bot bot = z.bot;
		this.ps = ps;
		this.st = st;
		this.takim = Takimlar.takimi(bot);
		this.oran = bot.getHealth() / Math.max(1, bot.getMaxHealth());
		this.menzil = z.menzil(st);
		// Görev önce: koridoru (itme / grup kuşatması / savunma) yolu belirler
		this.gorev = BotTakim.get(takim).gorev(z);
		z.gorevKoridoru = gorev.koridor();
		this.yol = z.hareket.koridorYolu();
	}

	/** Çevreyi tarar (sisin gizlediği rakipler yok sayılır). */
	static BotAlgi topla(BotZeka z, PlayerState ps, Statlar st) {
		BotAlgi a = new BotAlgi(z, ps, st);
		Bot bot = z.bot;
		ServerLevel level = bot.level();
		String takim = a.takim;
		AABB alan = bot.getBoundingBox().inflate(24, 8, 24);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, alan, e -> e != bot && e.isAlive())) {
			if (e instanceof ServerPlayer p) {
				if (Mac.katilimciMi(p) && !p.isSpectator() && !Mac.oluMu(p) && !takim.equals(Takimlar.takimi(p)) && gorunur(takim, p)) a.rakipler.add(p);
			} else if (e instanceof Minyon m) {
				if (takim.equals(m.takim())) a.dostMinyon.add(m);
				else if (gorunur(takim, m)) a.rakipMinyon.add(m);
			} else if (e instanceof MacYapisi && e.getTeam() != null && !takim.equals(e.getTeam().getName())) {
				a.rakipYapi.add(e);
				if (e instanceof Kule k) a.rakipKule.add(k);
			}
		}
		return a;
	}

	// --- Ortak yardımcılar ---------------------------------------------------------------------------------

	/** Savaş sisi: bu takım birimi görüyor mu? (Maçta son sis hesabına göre.) */
	static boolean gorunur(String takim, LivingEntity e) {
		return !Sis.gizliMi(takim, e);
	}

	/** Kulenin menzilinde dost minyon var mı (kule onlara vursun, bot girebilir)? */
	static boolean dostAltinda(Kule k, List<Minyon> dostMinyon) {
		for (Minyon m : dostMinyon) if (m.isAlive() && k.sekilIcinde(m.getX(), m.getZ(), 0.5)) return true;
		return false;
	}

	/** Birim, bir rakip kulesinin menzilinde mi (dost minyon olsa da: ormancı kule altına dalmaz)? */
	static boolean rakipKulesinde(LivingEntity e, String takim) {
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y instanceof Kule k && k.isAlive() && k.getTeam() != null && !takim.equals(k.getTeam().getName()) && k.sekilIcinde(e.getX(), e.getZ(), 1)) return true;
		}
		return false;
	}

	static boolean rakipYakininda(LivingEntity e, List<ServerPlayer> rakipler, double r) {
		for (ServerPlayer p : rakipler) if (p.distanceTo(e) < r) return true;
		return false;
	}

	/** Gözden hedefin kutusuna en kısa mesafe ({@link com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri} menzil ölçüsü). */
	static double kenarMesafe(LivingEntity kim, LivingEntity e) {
		Vec3 g = kim.getEyePosition();
		AABB b = e.getBoundingBox();
		double x = Math.max(b.minX, Math.min(g.x, b.maxX)), y = Math.max(b.minY, Math.min(g.y, b.maxY)), z = Math.max(b.minZ, Math.min(g.z, b.maxZ));
		return g.distanceTo(new Vec3(x, y, z));
	}

	static double yatay(Vec3 a, Vec3 b) {
		double dx = a.x - b.x, dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}
}
