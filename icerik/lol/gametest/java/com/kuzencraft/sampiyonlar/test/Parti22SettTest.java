package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.RingPatronu;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Input;

/**
 * 22. parti: Ring Patronu (Sett). Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon sayılır, bonus canı 0).
 * Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, YG 0, eşya yok, kritik
 * yok). SG 60 + 4×17 = 128 (bonus SG 0); azami can 670 + 114×17 = 2608.
 * <ul>
 *   <li>Pasif: sol 128, sağ 128 + 90; 2 sn sonra sıra sola döner; eksik cana bağlı yenilenme.</li>
 *   <li>Q: vuruş başı +50 + (%1 + 1,28 × %3) × 1000 = +88,4.</li>
 *   <li>W: İnat birikir (sınır 1304), söner; kalkan = İnat; orta çizgi 160 + %25 İnat gerçek; bölge sınıflaması.</li>
 *   <li>E: 130 + 0,6 × 128 = 206,8; iki yanda düşman → sersem, tek yanda → %70 yavaş; çekiş.</li>
 *   <li>R: 400 (+ bonus can 0) kavranana; iniş yakınındakine uzaklıkla azalan; %99 yavaş.</li>
 * </ul>
 */
public class Parti22SettTest extends TestTabani {
	private static final double SG = 128;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		this.ekranOnEki = "parti22-sett-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			bolgeHesabi();
			pasif();
			yapistir();
			inat();
			balyoz();
			suratDagitan();
			yurekHoplatan();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti22-sett-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("22. parti (Sett) testleri başarısız: " + hatalar);
	}

	private double sg(MinecraftServer sv) {
		return st(sv).ad();
	}

	/** Birinci şahısta HUD'lu ekran (İnat çubuğu, yük etiketi). */
	private void hudEkran(String ad) {
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			mc.gui.hud.getChat().clearMessages(false);
		});
		c.waitTicks(4);
		c.takeScreenshot(ekranOnEki + ad);
	}

	/** Balyoz yamuğunun saf bölge hesabı (blok; LoL 300/620/70 genişlik, 720 uzunluk). */
	private void bolgeHesabi() {
		double L = LolVeri.blok(720), bas = LolVeri.blok(150), son = LolVeri.blok(310), m = LolVeri.blok(70);
		int orta = RingPatronu.balyozBolgesi(L * 0.5, 0.3, 0.3, L, bas, son, m);
		int kenar = RingPatronu.balyozBolgesi(L * 0.5, m + 1.2, 0.3, L, bas, son, m);
		int disari = RingPatronu.balyozBolgesi(L * 0.1, bas + 1.5, 0.3, L, bas, son, m);
		int sondaGenis = RingPatronu.balyozBolgesi(L * 0.95, bas + 1.5, 0.3, L, bas, son, m);
		int arkada = RingPatronu.balyozBolgesi(-1.5, 0, 0.3, L, bas, son, m);
		int uzak = RingPatronu.balyozBolgesi(L + 1, 0, 0.3, L, bas, son, m);
		kontrol("W bölge: orta çizgi = gerçek (2)", orta, orta == 2);
		kontrol("W bölge: kenar = fiziksel (1)", kenar, kenar == 1);
		kontrol("W bölge: başta dar (dışarıda)", disari, disari == 0);
		kontrol("W bölge: sonda geniş (içeride)", sondaGenis, sondaGenis == 1);
		kontrol("W bölge: arkada yok", arkada, arkada == 0);
		kontrol("W bölge: menzil ötesi yok", uzak, uzak == 0);
		double tam = RingPatronu.yurekCarpani(1, 2.2, 10.7, 0.5), kenarR = RingPatronu.yurekCarpani(10.7, 2.2, 10.7, 0.5);
		kontrol("R çarpanı: merkezde 1", tam, Math.abs(tam - 1) < 1e-9);
		kontrol("R çarpanı: kenarda 0,5", kenarR, Math.abs(kenarR - 0.5) < 1e-9);
	}

	// --- Pasif ---------------------------------------------------------------------------------------------------------------

	private void pasif() {
		hazirla("ring_patronu");
		double ad = s.computeOnServer(this::sg);
		kontrol("SG seviye 18 = 128", ad, Math.abs(ad - SG) < 0.01);
		int k = kukla(0, 1.6);
		saldir(k);
		c.waitTicks(3);
		float sol = kayip(k);
		boolean sagSirada = s.computeOnServer(sv -> RingPatronu.sagSirada(durum(sv)));
		kontrol("pasif: sol yumruk 128", sol, Math.abs(sol - SG) < 1);
		kontrol("pasif: sıradaki sağ", sagSirada, sagSirada);
		saldir(k);
		c.waitTicks(3);
		float sag = kayip(k) - sol;
		kontrol("pasif: sağ yumruk 128 + 90", sag, Math.abs(sag - (SG + 90)) < 1);
		// sol → 2 sn bekle → sıra sola döner
		saldir(k);
		c.waitTicks(3);
		float once = kayip(k);
		c.waitTicks(45);
		saldir(k);
		c.waitTicks(3);
		float sonra = kayip(k) - once;
		kontrol("pasif: 2 sn sonra sıra sola döner (128)", sonra, Math.abs(sonra - SG) < 1);
		temizle();

		// Eksik cana bağlı yenilenme: %50 eksikte saniyede 0,4 × 50 = 20 (+ taban 15,5 / 5 sn) → 2 sn'de ~46
		hazirla("ring_patronu");
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F));
		float c0 = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		c.waitTicks(40);
		float art = s.computeOnServer(sv -> oyuncu(sv).getHealth()) - c0;
		kontrol("pasif: %50 eksikte 2 sn'de ~46 can yenilenir", art, art > 36 && art < 56);
	}

	// --- Q -------------------------------------------------------------------------------------------------------------------

	private void yapistir() {
		hazirla("ring_patronu");
		int k = kukla(0, 1.6);
		yetenek(0);
		c.waitTicks(2);
		f5Ekran("q-hazir");
		int qv = s.computeOnServer(sv -> RingPatronu.qVurus(durum(sv)));
		double hiz = s.computeOnServer(sv -> st(sv).hareketHizi());
		kontrol("Q: iki güçlü vuruş", qv, qv == 2);
		saldir(k);
		c.waitTicks(3);
		float v1 = kayip(k);
		double ek = 50 + (0.01 + SG / 100 * 0.03) * 1000;
		kontrol("Q: 1. vuruş (sol) 128 + 88,4", v1, Math.abs(v1 - (SG + ek)) < 1.5);
		saldir(k);
		c.waitTicks(3);
		float v2 = kayip(k) - v1;
		kontrol("Q: 2. vuruş (sağ) 128 + 90 + 88,4", v2, Math.abs(v2 - (SG + 90 + ek)) < 1.5);
		int bitti = s.computeOnServer(sv -> RingPatronu.qVurus(durum(sv)));
		kontrol("Q: iki vuruştan sonra biter", bitti, bitti == 0);
		kontrol("Q: kukla (şampiyon) yakında → hareket hızı > 340", hiz, hiz > 400);
		temizle();
	}

	// --- W pasifi: İnat ------------------------------------------------------------------------------------------------------

	private void inatEkle(float miktar) {
		s.runOnServer(sv -> durum(sv).sampiyon.herhangiHasar(oyuncu(sv), sv.overworld().damageSources().generic(), miktar));
	}

	private double inatDegeri() {
		return s.computeOnServer(sv -> RingPatronu.inat(durum(sv)));
	}

	private void inat() {
		hazirla("ring_patronu");
		inatEkle(400);
		double i1 = inatDegeri();
		kontrol("İnat: alınan hasarın %100'ü", i1, Math.abs(i1 - 400) < 0.5);
		c.waitTicks(100);
		double i2 = inatDegeri();
		kontrol("İnat: 4 sn sonra söner (5. sn'de ~280)", i2, i2 > 255 && i2 < 300);
		inatEkle(5000);
		double i3 = inatDegeri();
		kontrol("İnat: azami canın %50'si (1304)", i3, Math.abs(i3 - 1304) < 1);
		hudEkran("inat-hud");
	}

	// --- W -------------------------------------------------------------------------------------------------------------------

	private void balyoz() {
		hazirla("ring_patronu");
		inatEkle(5000);
		int k = kukla(0, 5);
		yetenek(1);
		c.waitTicks(2);
		double kalkan = s.computeOnServer(sv -> (double) Destek.kalkanToplami(oyuncu(sv)));
		double kalan = inatDegeri();
		kontrol("W: kalkan ≈ harcanan İnat (1304)", kalkan, kalkan > 1240 && kalkan <= 1305);
		kontrol("W: İnat harcandı", kalan, kalan < 0.01);
		f5Ekran("w-hazirlik");
		float erken = kayip(k);
		kontrol("W: 0,75 sn dolmadan hasar yok", erken, erken < 0.5);
		c.waitTicks(15);
		f5Ekran("w-yumruk");
		c.waitTicks(3);
		float h = kayip(k);
		double bek = 160 + 1304 * 0.25;
		kontrol("W: orta çizgi 160 + %25 × 1304 = 486", h, Math.abs(h - bek) < 2);
		temizle();
	}

	// --- E -------------------------------------------------------------------------------------------------------------------

	private void suratDagitan() {
		hazirla("ring_patronu");
		int on = kukla(0, 4), arka = kukla(0, -4);
		yetenek(2);
		c.waitTicks(7);
		f5Ekran("e-carpma");
		float h1 = kayip(on), h2 = kayip(arka);
		boolean s1 = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, on)));
		boolean s2 = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, arka)));
		double bek = 130 + 0.6 * SG;
		kontrol("E: öndeki 206,8", h1, Math.abs(h1 - bek) < 1);
		kontrol("E: arkadaki 206,8", h2, Math.abs(h2 - bek) < 1);
		kontrol("E: iki yanda düşman → öndeki sersem", s1, s1);
		kontrol("E: iki yanda düşman → arkadaki sersem", s2, s2);
		c.waitTicks(10);
		double m1 = s.computeOnServer(sv -> (double) kuklaVarlik(sv, on).distanceTo(oyuncu(sv)));
		// 4 bloktan 150 birim (≈ 2,7 blok) öne çekilir; sürükleme varışa 0,8 blok kala biter (Hareket.surukle)
		kontrol("E: öndeki kendine çekildi", m1, m1 < 3.6 && m1 > 1.5);
		temizle();

		hazirla("ring_patronu");
		int tek = kukla(0, 4);
		yetenek(2);
		c.waitTicks(7);
		boolean st = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, tek)));
		double yv = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, tek)));
		kontrol("E: tek yanda → sersem değil", st, !st);
		kontrol("E: tek yanda → %70 yavaş", yv, Math.abs(yv - 0.7) < 0.01);
		temizle();
	}

	// --- R -------------------------------------------------------------------------------------------------------------------

	private void yurekHoplatan() {
		hazirla("ring_patronu");
		int h = kukla(0, 4);
		int yakin = kukla(0, 15);
		yetenek(3);
		c.waitTicks(6);
		boolean tasiyor = s.computeOnServer(sv -> RingPatronu.tasiyor(durum(sv)));
		double yanda = s.computeOnServer(sv -> (double) kuklaVarlik(sv, h).distanceTo(oyuncu(sv)));
		kontrol("R: taşıma sürüyor", tasiyor, tasiyor);
		kontrol("R: kavranan önünde taşınıyor", yanda, yanda < 2.2);
		f5Ekran("r-tasima");
		c.waitTicks(14);
		f5Ekran("r-inis");
		float kh = kayip(h), ky = kayip(yakin);
		double yv = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, yakin)));
		double z = s.computeOnServer(sv -> oyuncu(sv).getZ());
		kontrol("R: kavranan 400", kh, Math.abs(kh - 400) < 2);
		kontrol("R: iniş yakınındaki 200-400 (uzaklıkla azalır)", ky, ky >= 199 && ky < 400.5);
		kontrol("R: %99 yavaş", yv, Math.abs(yv - 0.99) < 0.01);
		kontrol("R: ~600 birim ileri taşıdı", z, z > 8 && z < 12.5);
		int bek = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("R: bekleme başladı (80 sn)", bek, bek > 1500);
		temizle();

		// Şampiyon olmayan hedef yok → kullanılmaz, bekleme başlamaz
		hazirla("ring_patronu");
		yetenek(3);
		c.waitTicks(2);
		int bos = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("R: hedef yoksa bekleme yok", bos, bos == 0);
	}
}
