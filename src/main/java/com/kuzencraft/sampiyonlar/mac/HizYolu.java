package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Hız yolu (Ar-Ge 21 §14.2; haritanın imza mekaniği): her koridorun iki ucunda, nexustan {@code bas..son} blok arasındaki
 * şerit. Yalnız o üssün takımının şampiyonları, savaşta değilken, şeridin üstünde hareket hızı kazanır; şeritten çıkınca
 * etki kısa süre daha sürer, savaşa girince anında düşer. Minyonlar etkilenmez. Şeritler {@link VadiNoktalari#hizYollari()}
 * (hazır haritanın "hizYolu" yuvaları), sayılar setin {@code imza.hizYolu} bloğu; biri yoksa özellik kapalıdır (LoL kopyası / SR).
 */
public final class HizYolu {
	/** Denetim aralığı (tick). */
	private static final int ADIM = 5;
	/** Geçici stat anahtarı ({@code Statlar.geciciEkle}). */
	public static final String ANAHTAR = "hiz_yolu";
	private static final int TOZ = 0xE0A060;

	/** Bir takımın şeridi: dünya (x, z) kırık çizgisi ve yarı genişlik. */
	public record Parca(String takim, double[] xs, double[] zs, double yari) {
		boolean ustunde(double x, double z) {
			for (int i = 0; i + 1 < xs.length; i++) {
				double ax = xs[i], az = zs[i], bx = xs[i + 1] - ax, bz = zs[i + 1] - az;
				double l2 = bx * bx + bz * bz;
				double t = l2 < 1.0E-9 ? 0 : Math.max(0, Math.min(1, ((x - ax) * bx + (z - az) * bz) / l2));
				double dx = x - (ax + bx * t), dz = z - (az + bz * t);
				if (dx * dx + dz * dz <= yari * yari) return true;
			}
			return false;
		}
	}

	private static final List<Parca> PARCALAR = new ArrayList<>();
	/** Şu an şeritte hızlanan oyuncular (ilk basışta yazı ve ses için). */
	private static final Set<UUID> USTUNDE = new HashSet<>();
	private static JsonObject veri;

	private HizYolu() {}

	public static boolean acik() {
		return !PARCALAR.isEmpty();
	}

	public static List<Parca> parcalar() {
		return Collections.unmodifiableList(PARCALAR);
	}

	/** Bu nokta bu takımın şeridinde mi (dünya x, z)? */
	public static boolean ustunde(String takim, double x, double z) {
		for (Parca p : PARCALAR) if (p.takim().equals(takim) && p.ustunde(x, z)) return true;
		return false;
	}

	public static void kur(MinecraftServer server) {
		sifirla();
		JsonObject v = LolVeri.imza("hizYolu");
		if (v == null) return; // sette sayı yok: özellik kapalı
		VadiNoktalari n = VadiNoktalari.get(server);
		for (VadiNoktalari.Serit s : n.hizYollari()) {
			List<Vec3> yol = n.koridor(s.koridor); // maviden kırmızıya
			if (yol.size() < 2) continue;
			double boy = 0;
			for (int i = 0; i + 1 < yol.size(); i++) boy += yatay(yol.get(i), yol.get(i + 1));
			ekle(Takimlar.MAVI, yol, s.bas, s.son, s.genislik / 2);
			ekle(Takimlar.KIRMIZI, yol, boy - s.son, boy - s.bas, s.genislik / 2);
		}
		if (!PARCALAR.isEmpty()) veri = v;
	}

	private static double yatay(Vec3 a, Vec3 b) {
		return Math.hypot(b.x - a.x, b.z - a.z);
	}

	/** Yolun {@code a..b} yay uzunlukları arasındaki kısmını (uçları ara değerle) şerit olarak ekler. */
	private static void ekle(String takim, List<Vec3> yol, double a, double b, double yari) {
		a = Math.max(0, a);
		if (b <= a) return;
		List<double[]> l = new ArrayList<>();
		double s = 0;
		for (int i = 0; i + 1 < yol.size(); i++) {
			Vec3 p = yol.get(i), q = yol.get(i + 1);
			double d = yatay(p, q);
			if (d > 1.0E-9 && s + d >= a && s <= b) {
				double t0 = Math.max(0, (a - s) / d), t1 = Math.min(1, (b - s) / d);
				if (l.isEmpty()) l.add(new double[] {p.x + (q.x - p.x) * t0, p.z + (q.z - p.z) * t0});
				l.add(new double[] {p.x + (q.x - p.x) * t1, p.z + (q.z - p.z) * t1});
			}
			s += d;
		}
		if (l.size() < 2) return;
		double[] xs = new double[l.size()], zs = new double[l.size()];
		for (int i = 0; i < xs.length; i++) {
			xs[i] = l.get(i)[0];
			zs[i] = l.get(i)[1];
		}
		PARCALAR.add(new Parca(takim, xs, zs, yari));
	}

	public static void sifirla() {
		PARCALAR.clear();
		USTUNDE.clear();
		veri = null;
	}

	public static void tick(MinecraftServer server, int oyunTick) {
		if (PARCALAR.isEmpty() || oyunTick % ADIM != 0) return;
		ServerLevel level = VadiNoktalari.seviye(server);
		double hiz = veri.get("hiz").getAsDouble();
		int kalan = (int) Math.round(veri.get("kalan").getAsDouble() * 20), savasYok = (int) Math.round(veri.get("savasYok").getAsDouble() * 20);
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			PlayerState ps = AbilityManager.durum(p);
			String t = Takimlar.takimi(p);
			if (ps == null || ps.statlar == null || t == null) continue;
			UUID u = p.getUUID();
			if (oyunTick - Epikler.sonSavas(p) < savasYok) { // savaşta: kalan etki de düşer
				ps.statlar.geciciKaldir(ANAHTAR);
				USTUNDE.remove(u);
				continue;
			}
			if (p.level() != level || Mac.oluMu(p) || !p.isAlive() || p.isSpectator() || !ustunde(t, p.getX(), p.getZ())) {
				USTUNDE.remove(u);
				continue;
			}
			ps.statlar.geciciEkle("hareket", ANAHTAR, hiz, kalan, p.level().getGameTime());
			if (USTUNDE.add(u)) {
				p.sendOverlayMessage(Component.translatable("sampiyonlar.imza.yol.girdi", String.valueOf(Math.round(hiz * 100))));
				Sesler.kisisel(p, SoundEvents.MINECART_RIDING, SoundSource.PLAYERS, 0.35F, 1.6F);
			}
			if (oyunTick % (2 * ADIM) == 0) Takimlar.tozGoreli(level, t, TOZ, TOZ, 0.9F, p.getX(), p.getY() + 0.1, p.getZ(), 2, 0.2, 0.02, 0.2);
		}
	}

	static { MacDurumu.kaydet("HizYolu", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); } // sıfırlama defteri
}
