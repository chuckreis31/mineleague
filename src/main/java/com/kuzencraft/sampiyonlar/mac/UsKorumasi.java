package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Üs Koruması (B7; LoL Homeguard Yama 26.1, lol/mac.json → usKorumasi):
 * <ul>
 *   <li>Maç başlangıcı, yeniden doğma ve fıskiyedeyken aktif olur.</li>
 *   <li>14:00 öncesi %80 → %40, sonrası %150 → %65; fıskiyeden çıkınca 4 sn azalır.</li>
 *   <li>Savaşa girince, orman kampı bölgesine girince veya koridor dış kule/hedef hizasına ulaşınca biter.</li>
 * </ul>
 */
public final class UsKorumasi {
	private UsKorumasi() {}

	public static final String ANAHTAR = "us_korumasi";
	/** Testler için: üs koruması hız patlamasını kapatır (fıskiye içi eşya ölçümleri karışmasın). */
	public static boolean kapali;
	private static final int TOZ = 0x80E8FF;

	private static final class Durum {
		boolean aktif;
		int cikisTick = -1;
		int baslangicTick;
		double guncelOran;
	}

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();

	private static JsonObject v() {
		return LolVeri.mac().getAsJsonObject("usKorumasi");
	}

	/** Denetim / hız yenileme aralığı (tick; json {@code mcAdimTick}). */
	private static int adim() {
		return Math.max(1, v().get("mcAdimTick").getAsInt());
	}

	public static void sifirla() {
		DURUMLAR.clear();
	}

	// --- Public okuma metotları (ETKİ) ------------------------------------------------------------------

	public static boolean aktifMi(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d != null && d.aktif;
	}

	public static double hizOrani(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d != null && d.aktif ? d.guncelOran : 0;
	}

	// --- Aktivasyon & tick -------------------------------------------------------------------------------

	/** Maç başlangıcı, yeniden doğma veya fıskiyeye girişte Üs Korumasını başlat/yenile. */
	public static void baslat(ServerPlayer p) {
		if (kapali || p == null || Mac.asama() != Mac.Asama.OYUN) return;
		Durum d = DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
		d.aktif = true;
		d.cikisTick = -1;
		d.baslangicTick = Mac.oyunSuresi();
		d.guncelOran = hizHesapla(d, Mac.oyunSuresi());
		PlayerState ps = AbilityManager.durum(p);
		if (ps != null && ps.statlar != null) {
			ps.statlar.geciciEkle("hareket", ANAHTAR, d.guncelOran, adim() + 2, p.level().getGameTime());
		}
	}

	private static void bitir(ServerPlayer p, Durum d) {
		d.aktif = false;
		d.cikisTick = -1;
		d.guncelOran = 0;
		PlayerState ps = AbilityManager.durum(p);
		if (ps != null && ps.statlar != null) ps.statlar.geciciKaldir(ANAHTAR);
	}

	private static double hizHesapla(Durum d, int oyunTick) {
		JsonObject o = v();
		boolean sonra = oyunTick >= o.get("donemSn").getAsDouble() * 20;
		double ilk = o.get(sonra ? "hizIlkSonrasi" : "hizIlkOncesi").getAsDouble();
		double son = o.get(sonra ? "hizSonSonrasi" : "hizSonOncesi").getAsDouble();
		if (d.cikisTick < 0) return ilk;
		double azalma = Math.max(1, o.get("azalmaSn").getAsDouble() * 20);
		double t = Math.min(1.0, Math.max(0.0, (oyunTick - d.cikisTick) / azalma));
		return ilk + (son - ilk) * t;
	}

	/** Oyuncu ölünce Üs Koruması anında düşer. */
	public static void oldu(ServerPlayer p) {
		if (p == null) return;
		Durum d = DURUMLAR.get(p.getUUID());
		if (d != null && d.aktif) bitir(p, d);
	}

	public static void tick(MinecraftServer server, int oyunTick) {
		if (kapali) return;
		JsonObject o = v();
		int adim = adim();
		if (oyunTick % adim != 0) return;
		VadiNoktalari n = VadiNoktalari.get(server);
		if (!n.hazir()) return;
		ServerLevel level = VadiNoktalari.seviye(server);
		double fiskiyeR = Ayarlar.get().macFiskiyeYaricap + 1;
		int savasYok = (int) Math.round(o.get("savasYok").getAsDouble() * 20);
		int enUzun = (int) Math.round(o.get("enUzunSn").getAsDouble() * 20);

		for (ServerPlayer p : Mac.katilimcilar(server)) {
			String takim = Takimlar.takimi(p);
			PlayerState ps = AbilityManager.durum(p);
			if (takim == null || ps == null || ps.statlar == null) continue;
			Durum d = DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());

			VadiNoktalari.Us us = n.us(takim);
			if (us == null) continue;
			double usMesafe = Math.hypot(p.getX() - us.x, p.getZ() - us.z);
			boolean fiskiyede = !Mac.oluMu(p) && p.isAlive() && !p.isSpectator() && p.level() == level && usMesafe <= fiskiyeR;

			// Savaş kontrolü: savaşta biter (fıskiyede bile savaşta değilse yeniden açılır)
			if (oyunTick - Epikler.sonSavas(p) < savasYok) {
				if (d.aktif) bitir(p, d);
				continue;
			}
			if (fiskiyede) {
				baslat(p);
				continue;
			}
			if (!d.aktif) continue;
			if (Mac.oluMu(p) || !p.isAlive() || p.isSpectator() || p.level() != level) {
				bitir(p, d);
				continue;
			}
			// Fıskiyeden ilk çıkış anını kaydet
			if (d.cikisTick < 0) d.cikisTick = oyunTick;

			// Orman kampı bölgesine girerse veya koridor hedefini/dış sınırı aşarsa biter
			if (oyunTick - d.cikisTick >= enUzun || ormandaMi(p) || koridorHedefiniGecti(p, takim, us, usMesafe)) {
				bitir(p, d);
				continue;
			}

			d.guncelOran = hizHesapla(d, oyunTick);
			ps.statlar.geciciEkle("hareket", ANAHTAR, d.guncelOran, adim + 2, p.level().getGameTime());
			if (oyunTick % (2 * adim) == 0) {
				Takimlar.tozGoreli(level, takim, TOZ, TOZ, 0.9F, p.getX(), p.getY() + 0.1, p.getZ(), 2, 0.2, 0.02, 0.2);
			}
		}
	}

	/** Oyuncu orman kampı tasması içindeyse (ormana çıktıysa) biter. */
	private static boolean ormandaMi(ServerPlayer p) {
		double r = LolVeri.blok(LolVeri.orman().get("tasma").getAsDouble());
		for (Orman.Kamp k : Orman.kamplar()) {
			double dx = p.getX() - k.merkez.x, dz = p.getZ() - k.merkez.z;
			if (dx * dx + dz * dz <= r * r) return true;
		}
		return false;
	}

	/** Takımın kendi koridorundaki en ileri dost yapının (yoksa orta noktanın) ötesine geçti mi? */
	private static boolean koridorHedefiniGecti(ServerPlayer p, String takim, VadiNoktalari.Us us, double usMesafe) {
		double enIleri = 0;
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!y.isAlive() || !takim.equals(y.takim()) || y.tur() == VadiYapisi.Tur.INHIBITOR) continue;
			enIleri = Math.max(enIleri, Math.hypot(y.getX() - us.x, y.getZ() - us.z));
		}
		JsonObject o = v();
		// üsten en uzak ayakta dost yapının hizası
		if (enIleri > o.get("mcYapiEnAzMesafe").getAsDouble()) return usMesafe >= enIleri - o.get("mcHizaPayi").getAsDouble();
		// Kule yoksa üsten belli bir mesafe sonra (ör. rakip tarafına geçince) biter
		return p.position().distanceTo(us.konum()) > o.get("mcYapisizMesafe").getAsDouble();
	}

	static { MacDurumu.kaydet("UsKorumasi", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); MacDurumu.kanca("UsKorumasi.kapali", () -> kapali = false); } // sıfırlama defteri
}
