package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.HaritaHedefi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.YonluKalkan;
import com.kuzencraft.sampiyonlar.champion.champions.EgilmezMizrak;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec3;

/**
 * 22. parti: Eğilmez Mızrak (Pantheon). Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon sayılır).
 * Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok, kritik yok).
 * SG 64 + 3,3×17 = 120,1 (bonus SG 0, YG 0). 1 blok = 56 LoL birimi.
 * <ul>
 *   <li>Q dokunuş 190 (560 birim), beklemenin %60'ı iade; fırlatma 190, sonraki hedef %50 = 95; infaz (&lt; %20 can) 455;
 *       güçlü Q +240; tutma süresi dolarsa tam bekleme + %50 mana iadesi.</li>
 *   <li>W azami canın %8'i = 80 + 1 sn sersemletme; güçlü W: sonraki saldırı 3 vuruş, her biri %55 SG.</li>
 *   <li>E: önden gelen hasar 0, arkadan tam; koni saplamaları 0,167 × SG, sonda darbe 255; güçlü E 30 zırh/BD.</li>
 *   <li>R: 2 sn hazırlık, havada hedef alınamaz; mızrak 190 + iniş 700 (tatlı nokta), kenarda %50'ye inen azalma; iniş
 *       Fani Dirayeti'ni doldurur; hazırlık kesilirse 30 sn bekleme.</li>
 *   <li>Pasif: her yetenek / saldırı 1 yük, 5 yükte sonraki yetenek güçlü; geri çağırma yükü doldurur.</li>
 * </ul>
 * Ekran görüntüleri: Q tutma / iz, W, E siperi, R hedef alanı / iniş (F5), skin önden ve HUD.
 */
public class Parti22PantheonTest extends TestTabani {
	private static final double SG = 64 + 3.3 * 17;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		this.ekranOnEki = "parti22pantheon-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			mizrak();
			hucum();
			siper();
			cokus();
			pasif();
			gorunum();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti22pantheon-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("22. parti (Pantheon) testleri başarısız: " + hatalar);
	}

	private void birak() {
		s.runOnServer(sv -> AbilityManager.tusBirakildi(oyuncu(sv), 0));
	}

	private void yukAyarla(int n) {
		s.runOnServer(sv -> EgilmezMizrak.yukAyarla(durum(sv), n));
	}

	private int yuk() {
		return s.computeOnServer(sv -> EgilmezMizrak.yuk(durum(sv)));
	}

	// --- Q: Meteor Mızrağı --------------------------------------------------------------------------------------------------

	private void mizrak() {
		// Dokunuş (hemen bırak): önde 190 fiziksel, beklemenin %60'ı iade, 1 yük
		hazirla("egilmez_mizrak");
		yukAyarla(0);
		int a = kukla(0, 3);
		yetenek(0);
		c.waitTicks(1);
		birak();
		c.waitTicks(10);
		float aK = kayip(a);
		int[] bek = s.computeOnServer(sv -> new int[] {durum(sv).sayaclar[0], durum(sv).maksSayaclar[0]});
		double[] q = EgilmezMizrak.sonQ;
		kontrol("Pantheon Q dokunuş: 190 fiziksel", aK, Math.abs(aK - 190) < 1.5);
		kontrol("Pantheon Q dokunuş: saplama türü", q == null ? -1 : q[0], q != null && q[0] == 0);
		// %60 iade: kalan ≈ %40 (10 tick geçti)
		kontrol("Pantheon Q dokunuş: beklemenin %60'ı iade (" + bek[0] + "/" + bek[1] + ")", bek[0],
				bek[0] < bek[1] * 0.45 && bek[0] > bek[1] * 0.3);
		kontrol("Pantheon pasif: Q 1 yük", yuk(), yuk() == 1);
		temizle();

		// Fırlatma (0,5 sn tut): delen mızrak, ilk hedef 190, ikinci %50 = 95
		hazirla("egilmez_mizrak");
		yukAyarla(0);
		int b1 = kukla(0, 7);
		int b2 = kukla(0.3, 12);
		yetenek(0);
		c.waitTicks(6);
		f5Ekran("q-tutma");
		c.waitTicks(4);
		birak();
		c.waitTicks(2);
		f5Ekran("q-iz");
		c.waitTicks(20);
		float b1K = kayip(b1), b2K = kayip(b2);
		int bekF = s.computeOnServer(sv -> durum(sv).sayaclar[0]);
		q = EgilmezMizrak.sonQ;
		kontrol("Pantheon Q fırlatma: fırlatma türü", q == null ? -1 : q[0], q != null && q[0] == 1);
		kontrol("Pantheon Q fırlatma: ilk hedef 190", b1K, Math.abs(b1K - 190) < 1.5);
		kontrol("Pantheon Q fırlatma: ikinci hedef 95", b2K, Math.abs(b2K - 95) < 1.5);
		kontrol("Pantheon Q fırlatma: iade yok (tam bekleme)", bekF, bekF > 120);
		temizle();

		// Güçlü Q (5 yük) dokunuş: 190 + 240 = 430; yük harcanır
		hazirla("egilmez_mizrak");
		yukAyarla(5);
		int g = kukla(0, 3);
		yetenek(0);
		c.waitTicks(1);
		birak();
		c.waitTicks(10);
		float gK = kayip(g);
		q = EgilmezMizrak.sonQ;
		kontrol("Pantheon güçlü Q: 430", gK, Math.abs(gK - 430) < 1.5);
		kontrol("Pantheon güçlü Q: güçlü işaretli", q == null ? -1 : q[2], q != null && q[2] == 1);
		kontrol("Pantheon güçlü Q: yük harcandı", yuk(), yuk() == 0);

		// İnfaz: canı %20'nin altındaki hedefe 455 (ham hesap)
		int inf = kukla(2, 3);
		double[] infaz = s.computeOnServer(sv -> {
			var k = kuklaVarlik(sv, inf);
			EgilmezMizrak em = (EgilmezMizrak) durum(sv).sampiyon;
			double tam = em.qHasar(durum(sv), k, false, false);
			k.setHealth(150);
			double dusuk = em.qHasar(durum(sv), k, false, false);
			return new double[] {tam, dusuk};
		});
		kontrol("Pantheon Q: tam candaki hedefe 190", infaz[0], Math.abs(infaz[0] - 190) < 0.01);
		kontrol("Pantheon Q infaz: %20 altında 455", infaz[1], Math.abs(infaz[1] - 455) < 0.01);
		temizle();

		// Tutma süresi (4 sn) dolar: atılmaz, tam bekleme, manasının yarısı (12,5) iade
		hazirla("egilmez_mizrak");
		s.runOnServer(sv -> st(sv).mana = 100);
		double mana0 = s.computeOnServer(sv -> st(sv).mana);
		yetenek(0);
		c.waitTicks(90);
		double mana1 = s.computeOnServer(sv -> st(sv).mana);
		int bekleme = s.computeOnServer(sv -> durum(sv).sayaclar[0]);
		boolean tutuyor = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sampiyon.tekrarKullanilabilir(oyuncu(sv), durum(sv), 0));
		// -25 + 12,5 iade + 4,5 sn yenilenme (7,35 + 0,45×17)/5 × 4,5 = 13,5 → net +1
		kontrol("Pantheon Q boşa: mana -25 + 12,5 iade (+ yenilenme)", mana1 - mana0, Math.abs((mana1 - mana0) - 1.0) < 2.5);
		kontrol("Pantheon Q boşa: tam bekleme", bekleme, bekleme > 100);
		kontrol("Pantheon Q boşa: tutma bitti", tutuyor, !tutuyor);
		temizle();
	}

	// --- W: Kalkan Hücumu ---------------------------------------------------------------------------------------------------

	private void hucum() {
		// Nişanda düşman yoksa bekleme başlamaz
		hazirla("egilmez_mizrak");
		yukAyarla(0);
		yetenek(1);
		c.waitTicks(2);
		int bos = s.computeOnServer(sv -> durum(sv).sayaclar[1]);
		kontrol("Pantheon W: hedef yoksa bekleme yok", bos, bos == 0);

		// Atılır, azami canın %8'i = 80, 1 sn sersem
		int k = kukla(0, 6);
		yetenek(1);
		int sinir = bekle(30, sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, k)));
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, k)));
		f5Ekran("w");
		double mesafe = s.computeOnServer(sv -> oyuncu(sv).distanceTo(kuklaVarlik(sv, k)));
		float kK = kayip(k);
		kontrol("Pantheon W: 80 fiziksel", kK, Math.abs(kK - 80) < 1);
		kontrol("Pantheon W: sersemletti (tick " + sinir + ")", sersem, sersem);
		kontrol("Pantheon W: hedefe atıldı", mesafe, mesafe < 2.5);
		temizle();

		// Güçlü W: sonraki saldırı 3 vuruş, her biri %55 SG (+ 80 W)
		hazirla("egilmez_mizrak");
		yukAyarla(5);
		int g = kukla(0, 2);
		yetenek(1);
		c.waitTicks(12);
		saldir(g);
		c.waitTicks(16);
		float gK = kayip(g);
		double beklenen = 80 + 3 * 0.55 * SG;
		kontrol("Pantheon güçlü W: 80 + 3 × %55 SG = " + Math.round(beklenen), gK, Math.abs(gK - beklenen) < 3);
		kontrol("Pantheon pasif: 3 vuruş 3 yük", yuk(), yuk() == 3);
		temizle();
	}

	// --- E: Siperli Saldırı -------------------------------------------------------------------------------------------------

	private void siper() {
		hazirla("egilmez_mizrak");
		yukAyarla(0);
		int on = kukla(0, 2.5);
		int arka = kukla(0, -3);
		yetenek(2);
		c.waitTicks(6);
		f5Ekran("e-siper");
		double[] kalkan = s.computeOnServer(sv -> new double[] {
				YonluKalkan.aktif(oyuncu(sv)) ? 1 : 0,
				YonluKalkan.uygula(oyuncu(sv), kuklaVarlik(sv, on), 100),
				YonluKalkan.uygula(oyuncu(sv), kuklaVarlik(sv, arka), 100)});
		boolean siperde = s.computeOnServer(sv -> EgilmezMizrak.siperde(durum(sv)));
		c.waitTicks(30);
		float onK = kayip(on), arkaK = kayip(arka);
		double[] e = EgilmezMizrak.sonE;
		double saplama = 0.167 * SG;
		kontrol("Pantheon E: kalkan açık", kalkan[0], kalkan[0] == 1);
		kontrol("Pantheon E: önden hasar 0", kalkan[1], kalkan[1] == 0);
		kontrol("Pantheon E: arkadan hasar tam", kalkan[2], kalkan[2] == 100);
		kontrol("Pantheon E: siper sürüyor", siperde, siperde);
		kontrol("Pantheon E: darbe 255", e == null ? -1 : e[0], e != null && Math.abs(e[0] - 255) < 0.01);
		kontrol("Pantheon E: önde 255 + 5-7 saplama (" + Math.round(saplama * 10) / 10.0 + ")", onK,
				onK > 255 + 4.5 * saplama && onK < 255 + 7.5 * saplama);
		kontrol("Pantheon E: arkadaki etkilenmez", arkaK, arkaK == 0);
		boolean bitti = s.computeOnServer(sv -> !EgilmezMizrak.siperde(durum(sv)) && !YonluKalkan.aktif(oyuncu(sv)));
		kontrol("Pantheon E: süre sonunda kalkan kalktı", bitti, bitti);
		temizle();

		// Güçlü E: bitişte 30 zırh / büyü direnci
		hazirla("egilmez_mizrak");
		yukAyarla(5);
		double z0 = s.computeOnServer(sv -> st(sv).bonus("zirh"));
		yetenek(2);
		c.waitTicks(36);
		double z1 = s.computeOnServer(sv -> st(sv).bonus("zirh"));
		double bd1 = s.computeOnServer(sv -> st(sv).bonus("buyuDirenci"));
		kontrol("Pantheon güçlü E: +30 zırh", z1 - z0, Math.abs((z1 - z0) - 30) < 0.5);
		kontrol("Pantheon güçlü E: +30 büyü direnci", bd1, Math.abs(bd1 - 30) < 0.5);
		temizle();
	}

	// --- R: Gökkubbenin Çöküşü ----------------------------------------------------------------------------------------------

	private void cokus() {
		hazirla("egilmez_mizrak");
		yukAyarla(0);
		int merkez = kukla(0, 10);
		int kenar = kukla(0, 16);
		s.runOnServer(sv -> {
			Vec3 n = oyuncu(sv).position().add(0, 0, 10);
			HaritaHedefi.seciliNokta(oyuncu(sv), n, () -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(3, 0, 0)));
		});
		c.waitTicks(10);
		boolean hazirlik = s.computeOnServer(sv -> EgilmezMizrak.cokuste(durum(sv)));
		f5Ekran("r-hedef");
		c.waitTicks(34);
		boolean havada = s.computeOnServer(sv -> Dokunulmazlik.aktif(oyuncu(sv)));
		c.waitTicks(43);
		f5Ekran("r-inis");
		c.waitTicks(10);
		float mK = kayip(merkez), kK = kayip(kenar);
		double z = s.computeOnServer(sv -> oyuncu(sv).getZ());
		int bekleme = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		double[] r = EgilmezMizrak.sonR;
		double t = (6 - 125 / 56.0) / ((450 - 125) / 56.0);
		double kenarBek = 700 * (1 - 0.5 * t);
		kontrol("Pantheon R: hazırlık sürüyor", hazirlik, hazirlik);
		kontrol("Pantheon R: havada hedef alınamaz", havada, havada);
		kontrol("Pantheon R: merkez 190 mızrak + 700 iniş", mK, Math.abs(mK - 890) < 2);
		kontrol("Pantheon R: kenarda azalan hasar " + Math.round(kenarBek), kK, Math.abs(kK - kenarBek) < 6);
		kontrol("Pantheon R: iniş tam hasar 700", r == null ? -1 : r[0], r != null && Math.abs(r[0] - 700) < 0.01);
		kontrol("Pantheon R: hedef noktaya indi", z, Math.abs(z - 10.5) < 1.5);
		kontrol("Pantheon R: bekleme başladı", bekleme, bekleme > 2000);
		kontrol("Pantheon R: iniş yükü doldurdu", yuk(), yuk() == 5);
		temizle();

		// Hazırlıkta sersemlerse iptal: 30 sn bekleme, iniş yok
		hazirla("egilmez_mizrak");
		s.runOnServer(sv -> {
			Vec3 n = oyuncu(sv).position().add(0, 0, 10);
			HaritaHedefi.seciliNokta(oyuncu(sv), n, () -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(3, 0, 0)));
		});
		c.waitTicks(10);
		s.runOnServer(sv -> KitleKontrol.sersemlet(oyuncu(sv), 10));
		c.waitTicks(4);
		boolean iptal = s.computeOnServer(sv -> !EgilmezMizrak.cokuste(durum(sv)));
		int iptalBek = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		double z2 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		kontrol("Pantheon R iptal: R bitti", iptal, iptal);
		kontrol("Pantheon R iptal: 30 sn bekleme", iptalBek, iptalBek > 500 && iptalBek <= 600);
		kontrol("Pantheon R iptal: yerinde kaldı", z2, Math.abs(z2 - 0.5) < 1);
		c.waitTicks(10); // sersemletme bitsin (sonraki adım saldırı ister)
		temizle();
	}

	// --- Pasif: Fani Dirayeti -----------------------------------------------------------------------------------------------

	private void pasif() {
		hazirla("egilmez_mizrak");
		yukAyarla(0);
		int k = kukla(0, 2);
		saldir(k);
		c.waitTicks(10);
		kontrol("Pantheon pasif: saldırı 1 yük", yuk(), yuk() == 1);
		s.runOnServer(sv -> durum(sv).sampiyon.geriCagirildi(oyuncu(sv), durum(sv)));
		kontrol("Pantheon pasif: geri çağırma yükü doldurur", yuk(), yuk() == 5);
		temizle();
	}

	// --- Görünüm: skin önden ve HUD -----------------------------------------------------------------------------------------

	private void gorunum() {
		hazirla("egilmez_mizrak");
		yukAyarla(5);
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
		c.waitTicks(4);
		c.takeScreenshot(ekranOnEki + "hud");
	}
}
