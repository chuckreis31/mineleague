package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * ARAM sağlık paketleri (Howling Abyss "Health Relic", Ar-Ge 26 aşama 4b; sayılar {@code lol/aram.json → saglikPaketi}).
 * Yerleri haritanın {@code saglikPaketi} yuvaları ({@code no} 0 = dış kulenin önü, 1 = iki kule arası); ilk doğuş
 * {@code ilk[no]} sn, alındıktan {@code yeniden} sn sonra yeniden. Her iki takım da alabilir: alan şampiyon anında eksik
 * can ve mananın {@code anlikOran}'ını kazanır, {@code gecikme} sn sonra paketin yerinde {@code patlamaYaricap}
 * içindeki bütün şampiyonlar (iki takım) eksiklerinin {@code patlamaOran}'ını. Yuvası olmayan haritada (SR) hiçbir şey yapmaz.
 */
public final class SaglikPaketleri {
	private SaglikPaketleri() {}

	/** Bir paket: yeri, ne zaman hazır olacağı (oyun tick'i) ve süren patlaması. */
	public static final class Paket {
		public final String takim;
		public final int no;
		public final Vec3 konum;
		int hazirTick;
		int patlamaTick = -1;

		Paket(String takim, int no, Vec3 konum, int hazirTick) {
			this.takim = takim;
			this.no = no;
			this.konum = konum;
			this.hazirTick = hazirTick;
		}

		/** Alınabilir mi (doğmuş, alınmamış)? */
		public boolean hazir() {
			return hazirTick >= 0 && Mac.oyunSuresi() >= hazirTick;
		}

		/** Bir sonraki doğuşun oyun tick'i (testler için). */
		public int hazirTick() {
			return hazirTick;
		}
	}

	private static final List<Paket> PAKETLER = new ArrayList<>();
	private static boolean kuruldu;

	private static JsonObject ayar() {
		return LolVeri.aram().getAsJsonObject("saglikPaketi");
	}

	/** Maçın paketleri (ilk tick'te kurulur; testler için). */
	public static List<Paket> paketler() {
		return PAKETLER;
	}

	private static void kur(MinecraftServer server) {
		kuruldu = true;
		PAKETLER.clear();
		ServerLevel level = VadiNoktalari.seviye(server);
		if (level == null || !LolVeri.aram().has("saglikPaketi")) return;
		var ilk = ayar().getAsJsonArray("ilk");
		for (VadiNoktalari.YuvaNoktasi y : VadiNoktalari.get(server).yuvaNoktalari("saglikPaketi")) {
			int no = Math.max(0, Math.min(ilk.size() - 1, y.no()));
			double yy = VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(y.us().x), (int) Math.floor(y.us().z));
			PAKETLER.add(new Paket(y.takim(), y.no(), new Vec3(y.us().x, yy, y.us().z), (int) Math.round(ilk.get(no).getAsDouble() * 20)));
		}
	}

	/** Maç tick'i ({@link Mac}; yalnız ARAM). */
	static void tick(MinecraftServer server) {
		if (!MacModu.aram()) return;
		if (!kuruldu) kur(server);
		if (PAKETLER.isEmpty()) return;
		ServerLevel level = VadiNoktalari.seviye(server);
		if (level == null) return;
		JsonObject a = ayar();
		int simdi = Mac.oyunSuresi();
		double almaR = a.get("mcAlmaYaricapi").getAsDouble();
		for (Paket pk : PAKETLER) {
			if (pk.patlamaTick >= 0 && simdi >= pk.patlamaTick) {
				pk.patlamaTick = -1;
				patla(level, pk, a);
			}
			if (!pk.hazir()) continue;
			if (simdi % 10 == 0) level.sendParticles(ParticleTypes.HEART, pk.konum.x, pk.konum.y + 0.8, pk.konum.z, 2, 0.25, 0.2, 0.25, 0);
			for (ServerPlayer p : Mac.katilimcilar(server)) {
				if (!p.isAlive() || p.isSpectator() || p.level() != level) continue;
				Vec3 f = p.position().subtract(pk.konum);
				if (f.x * f.x + f.z * f.z > almaR * almaR || Math.abs(f.y) > 2.5) continue;
				al(level, pk, p, a, simdi);
				break;
			}
		}
	}

	/** Paketi {@code p} alır (testler de çağırır): anlık can/mana, patlama {@code gecikme} sn sonra, yeniden doğuş sayacı. */
	public static void al(ServerLevel level, Paket pk, LivingEntity p, JsonObject a, int simdi) {
		doldur(p, a.get("anlikOran").getAsDouble());
		pk.hazirTick = simdi + (int) Math.round(a.get("yeniden").getAsDouble() * 20);
		pk.patlamaTick = simdi + (int) Math.round(a.get("gecikme").getAsDouble() * 20);
		level.playSound(null, pk.konum.x, pk.konum.y, pk.konum.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.4F);
	}

	private static void patla(ServerLevel level, Paket pk, JsonObject a) {
		double r = LolVeri.blok(a.get("patlamaYaricap").getAsDouble());
		double oran = a.get("patlamaOran").getAsDouble();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(pk.konum, pk.konum).inflate(r, 4, r),
				e -> e.isAlive() && Hasar.statlar(e) != null && e.position().distanceTo(pk.konum) <= r)) {
			if (e instanceof ServerPlayer sp && sp.isSpectator()) continue;
			doldur(e, oran);
		}
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pk.konum.x, pk.konum.y + 0.5, pk.konum.z, 40, r / 3, 0.3, r / 3, 0);
		level.playSound(null, pk.konum.x, pk.konum.y, pk.konum.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 0.8F);
	}

	/** Eksik can ve mananın {@code oran}'ı (şampiyon LoL ölçeğinde; mana yalnız manalı şampiyona). */
	private static void doldur(LivingEntity e, double oran) {
		double eksik = Hasar.lolCan(e, e.getMaxHealth() - e.getHealth());
		if (eksik > 0) Destek.iyilestir(e, (float) (eksik * oran));
		Statlar st = Hasar.statlar(e);
		if (st != null && st.veri.kaynak == LolVeri.Kaynak.MANA) st.mana = Math.min(st.maxMana(), st.mana + (st.maxMana() - st.mana) * oran);
	}

	static {
		MacDurumu.kaydet("SaglikPaketleri", () -> {
			PAKETLER.clear();
			kuruldu = false;
		});
	}
}
