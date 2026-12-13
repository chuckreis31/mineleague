package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.SaglikPaketleri;
import com.kuzencraft.sampiyonlar.mac.UsKapisi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 26 aşama 4b: ARAM sağlık paketleri ({@link SaglikPaketleri}) ve üs kapısı ({@link UsKapisi}), {@code lol/aram.json}.
 * <ol>
 * <li>Üs kapısı ilk 15 sn kapalı; sonra kapıya basan dış kulenin önüne, dış kule yıkılınca inhibitör kulesinin önüne gider.</li>
 * <li>Haritada 4 paket (iki takım × dış/iç); ilk doğuş 1:45 / 2:30. Üstünden geçen eksik canının %8'ini alır, paket 90 sn
 * sonra yeniden doğar; 2,5 sn sonra patlama eksiğin %16'sını daha verir.</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class SaglikPaketiTest extends AramTabani {
	@Override
	protected void oyun() {
		kapi();
		paket();
	}

	private Vec3 kapiNoktasi(boolean cikis) {
		return s.computeOnServer(sv -> cikis ? UsKapisi.cikis(sv, Takimlar.MAVI) : UsKapisi.kapi(sv, Takimlar.MAVI));
	}

	private void kapidanGec() {
		Vec3 k = kapiNoktasi(false);
		s.runOnServer(sv -> oyuncu(sv).teleportTo(k.x, k.y, k.z));
		c.waitTicks(12);
	}

	private void kapi() {
		Vec3 k = kapiNoktasi(false);
		kontrol("mavi üs kapısı var", k, k != null);
		if (k == null) return;
		s.runOnServer(sv -> Mac.oyunSuresiAyarla(100));
		kapidanGec();
		double kapali = s.computeOnServer(sv -> oyuncu(sv).position().distanceTo(k));
		kontrol("ilk 15 sn kapı kapalı (yerinde kalır)", kapali, kapali < 2);

		s.runOnServer(sv -> Mac.oyunSuresiAyarla(15 * 20));
		Vec3 dis = kapiNoktasi(true);
		kapidanGec();
		double d1 = s.computeOnServer(sv -> horiz(oyuncu(sv).position(), dis));
		kontrol("açık kapı dış kulenin önüne götürür", d1, d1 < 1.5);

		s.runOnServer(sv -> {
			for (VadiYapisi y : Yapilar.hepsi()) if (Takimlar.MAVI.equals(y.takim()) && y.tur() == VadiYapisi.Tur.DIS) y.kill(VadiNoktalari.seviye(sv));
		});
		c.waitTicks(3);
		Vec3 inhib = kapiNoktasi(true);
		kapidanGec();
		double d2 = s.computeOnServer(sv -> horiz(oyuncu(sv).position(), inhib));
		kontrol("dış kule yıkılınca inhibitör kulesinin önüne (çıkış değişti)", String.format(Locale.ROOT, "%.1f, çıkışlar arası %.1f", d2, horiz(dis, inhib)),
				d2 < 1.5 && horiz(dis, inhib) > 5);
	}

	private static double horiz(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	private void paket() {
		c.waitTicks(2);
		String liste = s.computeOnServer(sv -> {
			StringBuilder b = new StringBuilder();
			for (SaglikPaketleri.Paket p : SaglikPaketleri.paketler()) b.append(p.takim).append(p.no).append('=').append(p.hazirTick()).append(' ');
			return b.toString().trim();
		});
		kontrol("4 paket, ilk doğuş 1:45 (dış) / 2:30 (iç)", liste, SaglikPaketleri.paketler().size() == 4
				&& liste.contains("mavi0=2100") && liste.contains("mavi1=3000") && liste.contains("kirmizi0=2100"));

		SaglikPaketleri.Paket pk = SaglikPaketleri.paketler().stream().filter(p -> p.takim.equals(Takimlar.MAVI) && p.no == 0).findFirst().orElse(null);
		if (pk == null) return;
		s.runOnServer(sv -> {
			Mac.oyunSuresiAyarla(2100 - 40);
			oyuncu(sv).teleportTo(pk.konum.x + 6, pk.konum.y, pk.konum.z);
		});
		c.waitTicks(5);
		kontrol("1:45'ten önce paket yok", "", !s.computeOnServer(sv -> pk.hazir()));
		s.runOnServer(sv -> {
			Mac.oyunSuresiAyarla(2100);
			ServerPlayer p = oyuncu(sv);
			p.setHealth(p.getMaxHealth() * 0.5F);
			p.teleportTo(pk.konum.x, pk.konum.y, pk.konum.z);
		});
		c.waitTicks(3);
		String alindi = s.computeOnServer(sv -> String.format(Locale.ROOT, "%.3f %s %d", oyuncu(sv).getHealth() / oyuncu(sv).getMaxHealth(), pk.hazir(),
				pk.hazirTick() - Mac.oyunSuresi()));
		String[] a = alindi.split(" ");
		double oran1 = Double.parseDouble(a[0]);
		int kalan = Integer.parseInt(a[2]);
		kontrol("alınca eksik canın %8'i, paket 90 sn sonra", alindi, Math.abs(oran1 - 0.54) < 0.01 && a[1].equals("false")
				&& kalan > 90 * 20 - 10 && kalan <= 90 * 20);
		c.waitTicks(55);
		double oran2 = s.computeOnServer(sv -> (double) (oyuncu(sv).getHealth() / oyuncu(sv).getMaxHealth()));
		double beklenen = oran1 + (1 - oran1) * 0.16;
		kontrol(String.format(Locale.ROOT, "2,5 sn sonra patlama eksiğin %%16'sı (beklenen %.3f)", beklenen), oran2, Math.abs(oran2 - beklenen) < 0.015);
	}
}
