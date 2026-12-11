package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.ZamanKaydi;
import com.kuzencraft.sampiyonlar.champion.champions.ZamanBukucu;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;

/**
 * 23. parti: Ekko (iç kimlik {@code zaman_bukucu}). Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon
 * sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok,
 * kritik yok). SG 58 + 3×17 = 109, YG 0. 1 blok = 56 LoL birimi.
 * <ul>
 *   <li>Ortak {@link ZamanKaydi}: N tick önceki konum, son N tick'te kaybedilen can (iyileşme düşülmez), boyut değişince
 *       geçersiz.</li>
 *   <li>Q gidiş 140 + dönüş 140, ilk şampiyonda alana açılır (%60 yavaşlatma).</li>
 *   <li>Pasif: 3. yük 140 büyü (18. seviye), Ekko'ya %80 hareket hızı; W pasifi: %30 altındaki hedefe kayıp canın %3'ü.</li>
 *   <li>W: 3 sn sonra küre (%40 yavaşlatma); Ekko girince 2,25 sn sersemletme + 180 kalkan.</li>
 *   <li>E: 350 birim atılma, sonraki vuruş +300 menzil, hedefin yanına ışınlanır, +150 büyü.</li>
 *   <li>R: 4 sn önceki yere döner (0,5 sn hedef alınamaz), 500 büyü; iyileşme 200 × (1 + kayıp %'si × 0,03).</li>
 * </ul>
 * Ekran görüntüleri: Q alanı, W küresi, E vuruşu, R öncesi görüntü (yalnız Ekko'ya) ve varış, skin önden ve HUD.
 */
public class Parti23EkkoTest extends TestTabani {
	private static final double SG = 58 + 3 * 17;
	private static final String ID = "zaman_bukucu";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		this.ekranOnEki = "parti23ekko-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			zamanKaydi();
			kapan();
			pasifler();
			yakinsama();
			sicrama();
			krono();
			gorunum();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti23ekko-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("23. parti (Ekko) testleri başarısız: " + hatalar);
	}

	// --- Ortak ZamanKaydi ---------------------------------------------------------------------------------------------------

	private void zamanKaydi() {
		hazirla(ID);
		int k = kukla(0, 3);
		ZamanKaydi zk = new ZamanKaydi(40);
		// 30 tick kaydet: 10. tick'te kuklayı 5 blok taşı, 20. tick'te 100 can düşür, 25. tick'te 50 iyileştir
		for (int i = 0; i < 30; i++) {
			int n = i;
			s.runOnServer(sv -> {
				var e = kuklaVarlik(sv, k);
				if (n == 10) e.teleportTo(e.getX() + 5, e.getY(), e.getZ());
				if (n == 20) e.setHealth(e.getHealth() - 100);
				if (n == 25) e.setHealth(e.getHealth() + 50);
				zk.kaydet(e);
			});
			c.waitTick();
		}
		double[] o = s.computeOnServer(sv -> {
			var e = kuklaVarlik(sv, k);
			ZamanKaydi.Kayit eski = zk.once(e, 25);
			ZamanKaydi.Kayit yeni = zk.once(e, 5);
			ZamanKaydi.Kayit enEski = zk.once(e, 200);
			return new double[] {eski == null ? -99 : eski.konum().x - e.getX(), yeni == null ? -99 : yeni.konum().x - e.getX(),
					zk.kayip(e, 15), zk.kayip(e, 5), enEski == null ? -99 : enEski.konum().x - e.getX(), zk.kayitSayisi()};
		});
		kontrol("ZamanKaydi: 25 tick önce 5 blok geride", o[0], Math.abs(o[0] + 5) < 0.01);
		kontrol("ZamanKaydi: 5 tick önce bugünkü yerde", o[1], Math.abs(o[1]) < 0.01);
		kontrol("ZamanKaydi: son 15 tick kayıp 100 (iyileşme düşülmez)", o[2], Math.abs(o[2] - 100) < 0.01);
		kontrol("ZamanKaydi: son 5 tick kayıp 0", o[3], Math.abs(o[3]) < 0.01);
		kontrol("ZamanKaydi: yeterince eski kayıt yoksa en eskisi", o[4], Math.abs(o[4] + 5) < 0.01);
		kontrol("ZamanKaydi: 30 kayıt", o[5], o[5] == 30);
		temizle();
	}

	// --- Q: Kurmalı Kapan ---------------------------------------------------------------------------------------------------

	private void kapan() {
		hazirla(ID);
		int k = kukla(0, 5);
		yetenek(0);
		c.waitTicks(10);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, k)));
		float gidis = kayip(k);
		f5Ekran("q-alan");
		c.waitTicks(45);
		float toplam = kayip(k);
		double[] q = ZamanBukucu.sonQ;
		int yuk = s.computeOnServer(sv -> ZamanBukucu.rezonansYuku(durum(sv), kuklaVarlik(sv, k)));
		kontrol("Ekko Q: gidiş 140 büyü", gidis, Math.abs(gidis - 140) < 1.5);
		kontrol("Ekko Q: alan %60 yavaşlatır", yavas, Math.abs(yavas - 0.6) < 0.02);
		kontrol("Ekko Q: gidiş + dönüş 280", toplam, Math.abs(toplam - 280) < 2);
		kontrol("Ekko Q: gidişte 1, dönüşte 1 isabet", q == null ? -1 : q[2] * 10 + q[3], q != null && q[2] == 1 && q[3] == 1);
		kontrol("Ekko pasif: Q iki yük koydu", yuk, yuk == 2);
		temizle();
	}

	// --- Pasifler: Rezonans ve Paralel Yakınsama pasifi -----------------------------------------------------------------------

	private void pasifler() {
		hazirla(ID);
		int k = kukla(0, 2);
		double hiz0 = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		for (int i = 0; i < 3; i++) {
			saldir(k);
			c.waitTicks(8);
		}
		float kK = kayip(k);
		double hiz1 = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		int yuk = s.computeOnServer(sv -> ZamanBukucu.rezonansYuku(durum(sv), kuklaVarlik(sv, k)));
		double beklenen = 3 * SG + 140;
		kontrol("Ekko pasif: 3 vuruş + 140 rezonans = " + Math.round(beklenen), kK, Math.abs(kK - beklenen) < 2);
		kontrol("Ekko pasif: rezonans 140 (18. seviye)", ZamanBukucu.sonRezonans, Math.abs(ZamanBukucu.sonRezonans - 140) < 0.01);
		kontrol("Ekko pasif: şampiyonda %80 hareket hızı", hiz1 - hiz0, Math.abs((hiz1 - hiz0) - 0.8) < 0.01);
		kontrol("Ekko pasif: yükler harcandı", yuk, yuk == 0);
		// Kilit: 4 sn içinde aynı hedefe yük konmaz
		saldir(k);
		c.waitTicks(6);
		int kilitli = s.computeOnServer(sv -> ZamanBukucu.rezonansYuku(durum(sv), kuklaVarlik(sv, k)));
		kontrol("Ekko pasif: patlayan hedef 4 sn yüklenmez", kilitli, kilitli == 0);
		temizle();

		// Paralel Yakınsama pasifi: canı %20 olan kuklaya vuruş + kayıp canın %3'ü; isabet kancası saldırı hasarından sonra
		// çalışır, kayıp can vuruşu da içerir: (800 + SG) × 0,03
		hazirla(ID);
		int d = kukla(0, 2);
		s.runOnServer(sv -> kuklaVarlik(sv, d).setHealth(200));
		saldir(d);
		c.waitTicks(8);
		float dK = s.computeOnServer(sv -> 200 - kuklaVarlik(sv, d).getHealth());
		double wBek = SG + (800 + SG) * 0.03;
		kontrol("Ekko W pasifi: SG + (800 + SG) × %3 = " + Math.round(wBek), dK, Math.abs(dK - wBek) < 1.5);
		temizle();
	}

	// --- W: Paralel Yakınsama -----------------------------------------------------------------------------------------------

	private void yakinsama() {
		// Ekko dışarıdayken: 3 sn sonra küre yavaşlatır, sersemletmez
		hazirla(ID);
		int k = kukla(0, 5);
		yetenek(1);
		c.waitTicks(2);
		s.runCommand("tp @p 0.5 -60 -12 0 0");
		c.waitTicks(56);
		boolean erken = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, k)) > 0);
		c.waitTicks(6);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, k)));
		boolean sersem0 = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, k)));
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		c.takeScreenshot(ekranOnEki + "w-kure");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		kontrol("Ekko W: 3 sn dolmadan küre yok", erken, !erken);
		kontrol("Ekko W: küre %40 yavaşlatır", yavas, Math.abs(yavas - 0.4) < 0.02);
		kontrol("Ekko W: Ekko dışarıdayken sersemletme yok", sersem0, !sersem0);
		// Ekko küreye girer: patlar, 2,25 sn sersemletme + 180 kalkan
		s.runCommand("tp @p 0.5 -60 3 0 0");
		c.waitTicks(3);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, k)));
		float kalkan = s.computeOnServer(sv -> Destek.kalkanKalan(oyuncu(sv), "zb_w"));
		double[] w = ZamanBukucu.sonW;
		kontrol("Ekko W: girince sersemletti", sersem, sersem);
		kontrol("Ekko W: kalkan 180", w == null ? -1 : w[0], w != null && Math.abs(w[0] - 180) < 0.01);
		kontrol("Ekko W: kalkan uygulandı (" + kalkan + ")", kalkan, kalkan > 150);
		c.waitTicks(40);
		boolean hala = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, k)));
		c.waitTicks(6);
		boolean bitti = s.computeOnServer(sv -> !KitleKontrol.sersemMi(kuklaVarlik(sv, k)));
		kontrol("Ekko W: sersemletme 2,25 sn sürer", hala && bitti, hala && bitti);
		temizle();
	}

	// --- E: Zaman Sıçraması -------------------------------------------------------------------------------------------------

	private void sicrama() {
		hazirla(ID);
		int k = kukla(0, 12);
		yetenek(2);
		c.waitTicks(12); // 350 birim = 6,25 blok; varışta ~1,4 blok kayma ortak atılmada (Hareket), üst sınır geniş
		double z0 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		boolean hazir = s.computeOnServer(sv -> ZamanBukucu.sicramaHazir(durum(sv)));
		kontrol("Ekko E: ~6,25 blok atıldı (z " + Math.round(z0 * 10) / 10.0 + ")", z0, z0 > 5.5 && z0 < 8.6);
		kontrol("Ekko E: güçlü vuruş hazır", hazir, hazir);
		saldir(k);
		c.waitTicks(3);
		f5Ekran("e-vurus");
		c.waitTicks(5);
		float kK = kayip(k);
		double mesafe = s.computeOnServer(sv -> oyuncu(sv).distanceTo(kuklaVarlik(sv, k)));
		kontrol("Ekko E: vuruş + 150 büyü = " + Math.round(SG + 150), kK, Math.abs(kK - (SG + 150)) < 1.5);
		kontrol("Ekko E: hedefin yanına ışınlandı (" + Math.round(mesafe * 10) / 10.0 + ")", mesafe, mesafe < 3.2);
		boolean bitti = s.computeOnServer(sv -> !ZamanBukucu.sicramaHazir(durum(sv)));
		kontrol("Ekko E: güçlü vuruş harcandı", bitti, bitti);
		temizle();
	}

	// --- R: Kronokırılma ----------------------------------------------------------------------------------------------------

	private void krono() {
		hazirla(ID);
		s.runOnServer(sv -> ZamanBukucu.kaydiSifirla(durum(sv)));
		int k = kukla(0, 3);
		c.waitTicks(20);
		s.runCommand("tp @p 3.5 -60 -12 0 0");
		c.waitTicks(20);
		// 4 sn içinde canın yarısını kaybeder
		double[] can = s.computeOnServer(sv -> {
			var p = oyuncu(sv);
			p.setHealth(p.getMaxHealth() * 0.5F);
			return new double[] {p.getMaxHealth(), p.getHealth()};
		});
		c.waitTicks(48);
		Vec3 donus = s.computeOnServer(sv -> ZamanBukucu.donusNoktasi(oyuncu(sv), durum(sv)));
		kontrol("Ekko R: dönüş noktası başlangıç yeri", donus == null ? -99 : donus.z, donus != null && Math.abs(donus.z - 0.5) < 0.6);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		c.takeScreenshot(ekranOnEki + "r-golge");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		float can0 = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		yetenek(3);
		c.waitTicks(4);
		boolean dokunulmaz = s.computeOnServer(sv -> Dokunulmazlik.aktif(oyuncu(sv)));
		c.waitTicks(10);
		f5Ekran("r-varis");
		float kK = kayip(k);
		double z = s.computeOnServer(sv -> oyuncu(sv).getZ());
		float can1 = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		double[] r = ZamanBukucu.sonR;
		double kayipYuzde = 100 * (can[0] - can[1]) / can[0];
		double iyilesme = 200 * (1 + Math.min(3, kayipYuzde * 0.03));
		kontrol("Ekko R: dönerken hedef alınamaz", dokunulmaz, dokunulmaz);
		kontrol("Ekko R: başlangıç yerine döndü (z " + Math.round(z * 10) / 10.0 + ")", z, Math.abs(z - 0.5) < 1);
		kontrol("Ekko R: kuklaya 500 büyü", kK, Math.abs(kK - 500) < 2);
		kontrol("Ekko R: son 4 sn kaybı %50", r == null ? -1 : r[3], r != null && Math.abs(r[3] - (can[0] - can[1])) < 1);
		kontrol("Ekko R: iyileşme " + Math.round(iyilesme), r == null ? -1 : r[2], r != null && Math.abs(r[2] - iyilesme) < 0.5);
		kontrol("Ekko R: can arttı (" + Math.round(can1 - can0) + ")", can1 - can0, can1 - can0 > iyilesme * 0.9);
		int bekleme = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("Ekko R: bekleme 50 sn", bekleme, bekleme > 900 && bekleme <= 1000);
		temizle();
	}

	// --- Görünüm: skin önden ve HUD -----------------------------------------------------------------------------------------

	private void gorunum() {
		hazirla(ID);
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			mc.gui.hud.getChat().clearMessages(false);
		});
		c.waitTicks(4);
		c.takeScreenshot(ekranOnEki + "skin-on");
		yetenek(2);
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		c.waitTicks(6);
		c.takeScreenshot(ekranOnEki + "hud");
	}
}
