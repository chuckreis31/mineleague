package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * ARAM (Howling Abyss) minyon yolu: oyuncusuz köprüde iki takımın aynı tick doğan yakın dövüş minyonları köprünün ortasında
 * (z ≈ 0) buluşmalı; kırmızı taraf maviyle aynı yolu aynı sürede yürümeli. Önce koridor yol noktalarının zemin yüksekliği
 * (minyonun {@code moveTo} hedefi) dökülür ve iki tarafta ayna (blok z ↔ −1−z) karşılaştırılır; sonra buluşma noktası, iki
 * minyonun yürüdüğü yol ve aradaki zaman farkı ölçülür (kullanıcı gözlemi 11.12.2026: kırmızı minyonlar ortaya gelmiyordu).
 */
@Katman(Katman.ORTA)
public class AramMinyonYoluTest extends AramTabani {
	/** Buluşma: iki minyonun yatay uzaklığı bu kadar (yakın dövüş menzili + gövde) altına inince. */
	private static final double BULUSMA = 3.0;
	private static final int ZAMAN_ASIMI = 90 * 20;

	@Override
	protected void oyun() {
		yolNoktalari();
		bulusma();
	}

	/** Yol noktalarının hedef yüksekliği; maviyle kırmızının ayna noktası aynı yükseklikte olmalı. */
	private void yolNoktalari() {
		String sonuc = s.computeOnServer(sv -> {
			ServerLevel l = VadiNoktalari.seviye(sv);
			List<Vec3> yol = VadiNoktalari.get(sv).koridor("orta");
			StringBuilder sb = new StringBuilder();
			int fark = 0;
			StringBuilder profil = new StringBuilder(" | profil x1279/1280/1281:");
			for (int z = -112; z <= 111; z++) {
				int a = VadiNoktalari.yukseklik(l, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 1279, z);
				int b = VadiNoktalari.yukseklik(l, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 1280, z);
				int e = VadiNoktalari.yukseklik(l, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 1281, z);
				if (a != 81 || b != 81 || e != 81) profil.append(' ').append(z).append(':').append(a).append('/').append(b).append('/').append(e);
			}
			for (int i = 1; i + 1 < yol.size(); i++) {
				Vec3 p = yol.get(i);
				int x = (int) Math.floor(p.x), z = (int) Math.floor(p.z);
				int y = VadiNoktalari.yukseklik(l, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				int ayna = VadiNoktalari.yukseklik(l, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, -1 - z);
				sb.append(String.format(Locale.ROOT, " (%d,%d)y%d", x, z, y));
				if (y != 81) fark++;
				if (y != ayna) sb.append("[ayna y").append(ayna).append(']');
			}
			// Yol noktaları ayna simetrik olmalı (blok merkezleri z ↔ −z): kırmızı minyon maviyle aynı yolu yürür
			for (Vec3 p : yol) {
				boolean var = yol.stream().anyMatch(q -> Math.abs(q.x - p.x) < 1e-6 && Math.abs(q.z + p.z) < 1e-6);
				if (!var) {
					fark++;
					sb.append(String.format(Locale.ROOT, " [aynasız z %.1f]", p.z));
				}
			}
			return fark + "|" + sb + profil;
		});
		int bozuk = Integer.parseInt(sonuc.substring(0, sonuc.indexOf('|')));
		satir("yol noktaları:" + sonuc.substring(sonuc.indexOf('|') + 1));
		kontrol("yol noktaları ayna simetrik, aradakiler köprü zemininde (y 81; üstünde yapı/kemer yok)", bozuk, bozuk == 0);
	}

	private void bulusma() {
		int[] idler = s.computeOnServer(sv -> {
			for (Minyon m : List.copyOf(Minyonlar.canli())) m.discard();
			Minyon mavi = Minyonlar.dogur(sv, Takimlar.MAVI, "orta", Minyon.Tur.YAKIN, 0);
			Minyon kirmizi = Minyonlar.dogur(sv, Takimlar.KIRMIZI, "orta", Minyon.Tur.YAKIN, 0);
			return new int[] {mavi.getId(), kirmizi.getId()};
		});
		// {maviZ, kırmızıZ, maviDoğuşZ, kırmızıDoğuşZ, maviY, kırmızıY, maviX, kırmızıX}
		double[] ilk = durum(idler);
		satir(String.format(Locale.ROOT, "doğuş: mavi z %.1f y %.1f, kırmızı z %.1f y %.1f", ilk[0], ilk[4], ilk[1], ilk[5]));
		int t = 0;
		double[] d = ilk;
		StringBuilder iz = new StringBuilder();
		while (t < ZAMAN_ASIMI) {
			c.waitTicks(5);
			t += 5;
			d = durum(idler);
			if (d == null) break;
			if (t % 100 == 0) iz.append(String.format(Locale.ROOT, " %ds: M(%.1f,%.1f,%.1f) K(%.1f,%.1f,%.1f)", t / 20, d[6], d[4], d[0], d[7], d[5], d[1]));
			if (Math.hypot(d[0] - d[1], d[6] - d[7]) < BULUSMA) break;
		}
		satir("iz:" + iz);
		boolean bulustu = d != null && t < ZAMAN_ASIMI;
		kontrol("iki minyon " + ZAMAN_ASIMI / 20 + " sn içinde buluşur", t + " tick", bulustu);
		if (!bulustu || d == null) {
			s.runOnServer(sv -> Minyonlar.canli().forEach(Minyon::discard));
			return;
		}
		double orta = (d[0] + d[1]) / 2;
		double maviYol = d[0] - ilk[0], kirmiziYol = ilk[1] - d[1];
		double hiz = (maviYol + kirmiziYol) / 2 / t; // blok/tick
		double zamanFarki = Math.abs(maviYol - kirmiziYol) / hiz;
		satir(String.format(Locale.ROOT, "buluşma %d tick (%.1f sn): z %.2f (mavi %.2f, kırmızı %.2f); yürünen mavi %.2f, kırmızı %.2f blok; "
				+ "hız %.3f blok/tick; zaman farkı %.1f tick", t, t / 20.0, orta, d[0], d[1], maviYol, kirmiziYol, hiz, zamanFarki));
		// Blok aynası z ↔ −1−z: blok merkezleri z ↔ −z, haritanın ortası z = 0
		kontrol("buluşma köprünün ortasında (|z| ≤ 2)", orta, Math.abs(orta) <= 2);
		kontrol("iki taraf aynı sürede yürür (fark ≤ 20 tick)", zamanFarki, zamanFarki <= 20);
		s.runOnServer(sv -> Minyonlar.canli().forEach(Minyon::discard));
	}

	private double[] durum(int[] idler) {
		return s.computeOnServer(sv -> {
			ServerLevel l = VadiNoktalari.seviye(sv);
			if (!(l.getEntity(idler[0]) instanceof Minyon m) || !(l.getEntity(idler[1]) instanceof Minyon k) || !m.isAlive() || !k.isAlive()) return null;
			return new double[] {m.getZ(), k.getZ(), 0, 0, m.getY(), k.getY(), m.getX(), k.getX()};
		});
	}
}
