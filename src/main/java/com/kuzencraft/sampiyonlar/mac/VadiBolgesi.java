package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Haritanın bölgeleri (rünler soruyor: Suda Yürüme nehir, Derin Totem düşman ormanı).
 * <ul>
 *   <li><b>Nehir</b>: ayağın altı nehir camı ya da su ({@link Yengecler#nehirMi}; hazır haritada nehir camı y=9, üstünde
 *       yürünür). Düz/üretilmiş haritalarda su yeterli.</li>
 *   <li><b>Bir takımın ormanı</b>: haritanın o takıma ait yarısı (o takımın fıskiyesine daha yakın), koridor yolundan
 *       {@code koridorYari} birimden uzak, nehir değil ve fıskiyeden {@code usYaricap} birimden uzak (üs içi orman değil).</li>
 * </ul>
 */
public final class VadiBolgesi {
	private VadiBolgesi() {}

	/** Birim nehirde mi (ayağının altı nehir camı/su)? */
	public static boolean nehirde(Entity e) {
		return e.level() instanceof ServerLevel l && Yengecler.nehirMi(l, e.getX(), e.getZ(), e.getY());
	}

	/** Bu nokta nehirde mi ({@code yer.y} yürüme yüksekliği)? */
	public static boolean nehirde(ServerLevel l, Vec3 yer) {
		return Yengecler.nehirMi(l, yer.x, yer.z, yer.y);
	}

	/**
	 * Bu nokta {@code takim}'ın ormanında mı? @param koridorYari koridor yolunun yarı genişliği (LoL birimi)
	 * @param usYaricap fıskiyenin çevresinde orman sayılmayan yarıçap (LoL birimi)
	 */
	public static boolean ormaninda(MinecraftServer server, ServerLevel l, Vec3 yer, String takim, double koridorYari, double usYaricap) {
		VadiNoktalari n = VadiNoktalari.get(server);
		if (!n.hazir() || takim == null) return false;
		VadiNoktalari.Us us = n.us(takim), karsi = n.us(Takimlar.MAVI.equals(takim) ? Takimlar.KIRMIZI : Takimlar.MAVI);
		double dKendi = kare(yer.x - us.x) + kare(yer.z - us.z), dKarsi = kare(yer.x - karsi.x) + kare(yer.z - karsi.z);
		if (dKendi >= dKarsi) return false; // öbür yarı
		double usB = LolVeri.blok(usYaricap);
		if (dKendi <= usB * usB) return false;
		if (nehirde(l, yer)) return false;
		return koridorUzakligi(n, yer) > LolVeri.blok(koridorYari);
	}

	/** Noktanın en yakın koridor yoluna yatay uzaklığı (blok). */
	public static double koridorUzakligi(VadiNoktalari n, Vec3 yer) {
		double en = Double.MAX_VALUE;
		for (String k : VadiNoktalari.KORIDOR_ADLARI) {
			List<Vec3> yol = n.koridor(k);
			for (int i = 0; i + 1 < yol.size(); i++) en = Math.min(en, parcaUzakligi(yer, yol.get(i), yol.get(i + 1)));
		}
		return en;
	}

	private static double parcaUzakligi(Vec3 p, Vec3 a, Vec3 b) {
		double dx = b.x - a.x, dz = b.z - a.z, uz = dx * dx + dz * dz;
		double t = uz < 1e-9 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.z - a.z) * dz) / uz));
		return Math.hypot(p.x - (a.x + dx * t), p.z - (a.z + dz * t));
	}

	private static double kare(double x) {
		return x * x;
	}
}
