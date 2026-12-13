package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * ARAM üs kapısı (Howling Abyss "frost gate", Ar-Ge 26 aşama 4b; sayılar {@code lol/aram.json → usKapisi}). Maçın ilk
 * {@code kapaliSure} sn'si kapalı; sonra nexusun arkasındaki kapıya ({@code usKapisi} yuvası) basan kendi takım şampiyonu tek
 * yönlü olarak dış kulesinin önüne ({@code usKapisiCikis} no 1), dış kule yıkıldıysa inhibitör kulesinin önüne (no 0) gider.
 * Yuvası olmayan haritada (SR) hiçbir şey yapmaz.
 */
public final class UsKapisi {
	private UsKapisi() {}

	private static JsonObject ayar() {
		return LolVeri.aram().getAsJsonObject("usKapisi");
	}

	/** Kapı açık mı (maçın ilk {@code kapaliSure} sn'si kapalı)? */
	public static boolean acik() {
		return Mac.oyunSuresi() >= Math.round(ayar().get("kapaliSure").getAsDouble() * 20);
	}

	/** Bu takımın kapısından çıkış noktası (dünya; yoksa null): dış kule ayaktaysa önü, değilse inhibitör kulesinin önü. */
	public static Vec3 cikis(MinecraftServer server, String takim) {
		int no = Yapilar.ayaktaMi(takim, VadiYapisi.Tur.DIS) ? 1 : 0;
		ServerLevel level = VadiNoktalari.seviye(server);
		for (VadiNoktalari.YuvaNoktasi y : VadiNoktalari.get(server).yuvaNoktalari("usKapisiCikis")) {
			if (takim.equals(y.takim()) && y.no() == no) return zemin(level, y.us());
		}
		return null;
	}

	/** Bu takımın kapısı (dünya; yoksa null). */
	public static Vec3 kapi(MinecraftServer server, String takim) {
		for (VadiNoktalari.YuvaNoktasi y : VadiNoktalari.get(server).yuvaNoktalari("usKapisi")) {
			if (takim.equals(y.takim())) return zemin(VadiNoktalari.seviye(server), y.us());
		}
		return null;
	}

	private static Vec3 zemin(ServerLevel level, VadiNoktalari.Us u) {
		double yy = level == null ? u.y : VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(u.x), (int) Math.floor(u.z));
		return new Vec3(u.x, yy, u.z);
	}

	/** Maç tick'i ({@link Mac}; yalnız ARAM, 5 tick'te bir). */
	static void tick(MinecraftServer server) {
		if (!MacModu.aram() || Mac.oyunSuresi() % 5 != 0 || !LolVeri.aram().has("usKapisi") || !acik()) return;
		ServerLevel level = VadiNoktalari.seviye(server);
		if (level == null) return;
		double r = ayar().get("mcYaricap").getAsDouble();
		for (String takim : List.of("mavi", "kirmizi")) {
			Vec3 k = kapi(server, takim);
			if (k == null) continue;
			if (Mac.oyunSuresi() % 10 == 0) level.sendParticles(ParticleTypes.SNOWFLAKE, k.x, k.y + 1, k.z, 6, r / 2, 0.6, r / 2, 0);
			for (ServerPlayer p : Mac.katilimcilar(server)) {
				if (!p.isAlive() || p.isSpectator() || p.level() != level || !takim.equals(Takimlar.takimi(p))) continue;
				Vec3 f = p.position().subtract(k);
				if (f.x * f.x + f.z * f.z > r * r || Math.abs(f.y) > 2.5) continue;
				gec(server, p, takim);
			}
		}
	}

	/** Oyuncuyu kapıdan geçirir (testler de çağırır). @return geçti mi (yere bağlıysa ya da çıkış yoksa false) */
	public static boolean gec(MinecraftServer server, ServerPlayer p, String takim) {
		Vec3 c = cikis(server, takim);
		if (c == null || !Hareket.isinlanNoktaya(p, c)) return false;
		p.level().playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8F, 1.5F);
		p.level().sendParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 1, c.z, 20, 0.4, 0.6, 0.4, 0.02);
		return true;
	}
}
