package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Golgeler;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.UzakBagisiklik;
import com.kuzencraft.sampiyonlar.champion.champions.BulutMaymunu;
import com.kuzencraft.sampiyonlar.champion.champions.FirtinaAyisi;
import com.kuzencraft.sampiyonlar.champion.champions.HilalMizrak;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * 13. parti: Bulut Maymunu (Bulut Maymunu), Hilal Mızrak (Hilal Mızrak), Fırtına Ayısı (Fırtına Ayısı). Hedefler antrenman kuklası (1000 can,
 * 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu
 * (dereceler en üstte, eşya yok: YG 0, bonus SG 0, kritik 0). 1 blok = 56 LoL birimi.
 * SG (18): Bulut Maymunu 66 + 3,5×17 = 125,5; Hilal Mızrak 63 + 3×17 = 114; Fırtına Ayısı 65 + 3,5×17 = 124,5.
 * Can (18): Fırtına Ayısı 650 + 104×17 = 2418.
 */
public class Parti13Test extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			bulutMaymunu();
			hilalMizrak();
			firtinaAyisi();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti13-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("13. parti testleri başarısız: " + hatalar);
	}

	// --- Bulut Maymunu --------------------------------------------------------------------------------------------------

	private void bulutMaymunu() {
		hazirla("bulut_maymunu");
		double ad = s.computeOnServer(sv -> st(sv).ad());
		kontrol("BM: 18. seviye SG 125,5", ad, Math.abs(ad - 125.5) < 0.01);
		// Q: 5 bloktaki kukla normal menzil dışında; Ezici Darbe ile +175 birim: 125,5 + 120 = 245,5
		int q = kukla(0, 5);
		saldir(q);
		c.waitTicks(2);
		float qOnce = kayip(q);
		yetenek(0);
		c.waitTicks(1);
		saldir(q);
		c.waitTicks(2);
		float q1 = kayip(q);
		kontrol("BM Q: 5 bloktaki kuklaya Q'suz vurulamaz", qOnce, qOnce < 0.5);
		kontrol("BM Q: menzil uzar, 125,5 + 120 = 245,5", q1, Math.abs(q1 - 245.5) < 1);
		// Pasif: şampiyona hasar → yığın, zırh 10 × (1 + yığın)
		double[] pasif = s.computeOnServer(sv -> new double[] {BulutMaymunu.yigin(durum(sv)), st(sv).bonus("zirh")});
		kontrol("BM pasif: kuklaya vuruş yığın verdi (2: vuruş + Q)", pasif[0], pasif[0] == 2);
		kontrol("BM pasif: zırh 10 x (1 + 2) = 30", pasif[1], Math.abs(pasif[1] - 30) < 0.01);
		temizle();

		// W: görünmez olur, ileri atılır, yerinde kopya kalır; kopya yanındaki kuklaya %60 SG (75,3) vurur
		hazirla("bulut_maymunu");
		int yan = kukla(2, 0);
		yetenek(1);
		c.waitTicks(3);
		boolean[] w = s.computeOnServer(sv -> new boolean[] {Gorunmezlik.aktif(oyuncu(sv)),
				Golgeler.bul(oyuncu(sv), "bm_w") != null});
		c.waitTicks(30);
		double[] w2 = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), kayip(sv, yan)});
		kontrol("BM W: gorunmez", w[0] ? 1 : 0, w[0]);
		kontrol("BM W: kopya olustu", w[1] ? 1 : 0, w[1]);
		kontrol("BM W: ileri atildi (~5,4 blok)", w2[0], w2[0] > 4.5 && w2[0] < 7);
		double vurus = w2[1] / 75.3;
		kontrol("BM W: kopya kuklaya %60 SG ile vurdu (75,3'un kati)", w2[1], w2[1] > 70 && Math.abs(vurus - Math.round(vurus)) < 0.05);
		// Saldırmak görünmezliği bozar
		hazirla("bulut_maymunu");
		int yakin = kukla(0, 2);
		yetenek(1);
		c.waitTicks(10);
		s.runOnServer(sv -> Kukla.koy(sv.overworld(), oyuncu(sv).position().add(0, 0, 2), 180, Takimlar.KIRMIZI, false));
		boolean bozuldu = s.computeOnServer(sv -> {
			LivingEntity k = null;
			for (Kukla kk : sv.overworld().getEntitiesOfClass(Kukla.class, oyuncu(sv).getBoundingBox().inflate(3), x -> true)) k = kk;
			st(sv).sonrakiSaldiri = 0;
			OtomatikSaldiri.dene(oyuncu(sv), k);
			return !Gorunmezlik.aktif(oyuncu(sv));
		});
		kontrol("BM W: saldirmak gorunmezligi bozar", bozuldu ? 1 : 0, bozuldu);
		kayip(yakin);
		temizle();

		// E: nişangahtaki kukla + en yakın 2 kukla 240 büyü; üçüncüsü (daha uzak) 0; %60 saldırı hızı
		hazirla("bulut_maymunu");
		int e0 = kukla(0, 8), e1 = kukla(1.5, 8), e2 = kukla(-1.5, 8), e3 = kukla(0, 10.5);
		yetenek(2);
		c.waitTicks(15);
		float[] e = {kayip(e0), kayip(e1), kayip(e2), kayip(e3)};
		double sh = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		double ez = s.computeOnServer(sv -> oyuncu(sv).getZ());
		kontrol("BM E: hedefe atildi", ez, ez > 5);
		kontrol("BM E: hedef 240", e[0], Math.abs(e[0] - 240) < 1);
		kontrol("BM E: yandaki iki kukla 240", e[1] + e[2], Math.abs(e[1] - 240) < 1 && Math.abs(e[2] - 240) < 1);
		kontrol("BM E: ucuncu ek hedef yok", e[3], e[3] < 0.5);
		kontrol("BM E: %60 saldiri hizi", sh, Math.abs(sh - 0.6) < 0.001);
		temizle();

		// R: 8 vuruş × (%2 × 1000 + %34,375 × 125,5) = 8 × 63,14 = 505,1; bir kez havaya kalkar; ikinci basış yeniden döndürür
		hazirla("bulut_maymunu");
		int r = kukla(2, 0);
		yetenek(3);
		boolean havada = false;
		for (int i = 0; i < 10 && !havada; i++) {
			c.waitTicks(1);
			havada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, r)));
		}
		c.waitTicks(50);
		float r1 = kayip(r);
		boolean bitti = !s.computeOnServer(sv -> BulutMaymunu.donuyor(durum(sv)));
		kontrol("BM R: kukla havaya kalkti", havada ? 1 : 0, havada);
		kontrol("BM R: 8 vurus = 505,1", r1, Math.abs(r1 - 505.1) < 2);
		kontrol("BM R: 2 sn sonra donme bitti", bitti ? 1 : 0, bitti);
		yetenek(3);
		c.waitTicks(2);
		boolean ikinci = s.computeOnServer(sv -> BulutMaymunu.donuyor(durum(sv)));
		kontrol("BM R: ikinci basis yeniden dondurur", ikinci ? 1 : 0, ikinci);
		temizle();
	}

	// --- Hilal Mızrak ---------------------------------------------------------------------------------------------------

	private void hilalMizrak() {
		// Q: 3 vuruş × (114 + 75) = 567; 3. vuruş pasif +%60 SG = 68,4 → 635,4; 3. vuruş havaya kaldırır; diğer beklemeler -3 sn
		hazirla("hilal_mizrak");
		int q = kukla(0, 2);
		s.runOnServer(sv -> durum(sv).sayaclar[1] = 200);
		yetenek(0);
		c.waitTicks(1);
		saldir(q);
		c.waitTicks(1);
		saldir(q);
		c.waitTicks(1);
		saldir(q);
		c.waitTicks(1);
		float q1 = kayip(q);
		boolean havada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, q)));
		int wSayac = s.computeOnServer(sv -> durum(sv).sayaclar[1]);
		boolean meydan = s.computeOnServer(sv -> HilalMizrak.meydan(durum(sv)) == kuklaVarlik(sv, q));
		kontrol("HM Q+pasif: 3 x 189 + 68,4 = 635,4", q1, Math.abs(q1 - 635.4) < 1);
		kontrol("HM Q: 3. vurus havaya kaldirdi", havada ? 1 : 0, havada);
		kontrol("HM Q: W beklemesi 3 sn kisaldi (200 -> ~137)", wSayac, wSayac >= 130 && wSayac <= 140);
		kontrol("HM pasif: vurulan kukla Meydan Okundu", meydan ? 1 : 0, meydan);
		temizle();

		// W: koni (yakın kukla) 4 × (17,5 + 8,55) = 104,2 + saplama 190 + 102,6 = 292,6 → 396,8; uzak kukla yalnız saplama
		// 292,6 ve %50 yavaş; uzaktaki şampiyon Meydan Okunur
		hazirla("hilal_mizrak");
		int yakin = kukla(0, 2), uzak = kukla(0, 15);
		yetenek(1);
		c.waitTicks(16);
		float wy = kayip(yakin), wu = kayip(uzak);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, uzak)));
		boolean wMeydan = s.computeOnServer(sv -> HilalMizrak.meydan(durum(sv)) == kuklaVarlik(sv, uzak));
		kontrol("HM W: yakin kukla kesikler + saplama 396,8", wy, Math.abs(wy - 396.8) < 1);
		kontrol("HM W: uzak kukla yalniz saplama 292,6", wu, Math.abs(wu - 292.6) < 1);
		kontrol("HM W: saplama %50 yavaslatir", yavas, Math.abs(yavas - 0.5) < 0.01);
		kontrol("HM W: en uzaktaki Meydan Okundu", wMeydan ? 1 : 0, wMeydan);
		// E: Meydan Okunan kukla 15 blokta (650 = 11,6 blok menzil dışında, 1100 = 19,6 içinde): atılır, 150 büyü, %30 yavaş, %70 SH
		s.runOnServer(sv -> {
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			kuklaVarlik(sv, yakin).discard(); // nişan çizgisinde öndeki kukla kalksın
		});
		yetenek(2);
		c.waitTicks(16);
		float eu = kayip(uzak) - wu;
		double[] ed = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), st(sv).bonus("saldiriHizi")});
		kontrol("HM E: Meydan Okunana uzaktan atildi", ed[0], ed[0] > 11);
		kontrol("HM E: 150 buyu", eu, Math.abs(eu - 150) < 1);
		kontrol("HM E: %70 saldiri hizi", ed[1], Math.abs(ed[1] - 0.7) < 0.001);
		temizle();

		// R: kukla 275 + %15 × mevcut can (1000) = 425; Meydan Okunmayan itilir + sersemler, Meydan Okunan yerinde kalır;
		// 4 sn uzaktan bağışıklık
		hazirla("hilal_mizrak");
		int meydanKukla = kukla(0, 2), itilen = kukla(0, -3);
		saldir(meydanKukla);
		c.waitTicks(2);
		float m0 = kayip(meydanKukla);
		yetenek(3);
		c.waitTicks(9);
		float ri = kayip(itilen);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, itilen)));
		c.waitTicks(14);
		double[] rz = s.computeOnServer(sv -> new double[] {kuklaVarlik(sv, itilen).getZ(), kuklaVarlik(sv, meydanKukla).getZ()});
		float rm = kayip(meydanKukla) - m0;
		boolean bagisik = s.computeOnServer(sv -> UzakBagisiklik.aktif(oyuncu(sv)));
		double beklenenMeydan = 275 + 0.15 * (1000 - m0);
		kontrol("HM R: itilen kukla 275 + 150 = 425", ri, Math.abs(ri - 425) < 1);
		kontrol("HM R: Meydan Okunan 275 + %15 mevcut", rm, Math.abs(rm - beklenenMeydan) < 1);
		kontrol("HM R: Meydan Okunmayan sersemledi", sersem ? 1 : 0, sersem);
		kontrol("HM R: Meydan Okunmayan ~12,5 bloga itildi", rz[0], rz[0] < -9);
		kontrol("HM R: Meydan Okunan yerinde", rz[1], Math.abs(rz[1] - 2.5) < 0.6);
		kontrol("HM R: uzaktan bagisiklik etkin", bagisik ? 1 : 0, bagisik);
		temizle();
	}

	// --- Fırtına Ayısı --------------------------------------------------------------------------------------------------

	private void firtinaAyisi() {
		// Q: hızlanma %26, sonraki vuruş 124,5 + 50 = 174,5 ve 1 sn sersemletme
		hazirla("firtina_ayisi");
		int q = kukla(0, 2);
		yetenek(0);
		c.waitTicks(6);
		double hiz = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		saldir(q);
		c.waitTicks(2);
		float q1 = kayip(q);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, q)));
		int yigin = s.computeOnServer(sv -> FirtinaAyisi.yigin(durum(sv)));
		kontrol("FA Q: %26 hareket hizi (kukla onde: x2 = %52)", hiz, Math.abs(hiz - 0.26) < 0.001 || Math.abs(hiz - 0.52) < 0.001);
		kontrol("FA Q: 124,5 + 50 = 174,5", q1, Math.abs(q1 - 174.5) < 1);
		kontrol("FA Q: hedef sersem", sersem ? 1 : 0, sersem);
		kontrol("FA pasif: hasar yigin verdi", yigin, yigin >= 1);
		// Pasif: 5 yığında vuruş yıldırımı: 68 büyü ek, yandaki kuklaya zincir 68
		int zincir = kukla(2, 2);
		s.runOnServer(sv -> {
			for (int i = 0; i < 5; i++) com.kuzencraft.sampiyonlar.stat.Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, q), 1, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK);
		});
		float z0 = kayip(q);
		saldir(q);
		c.waitTicks(2);
		float zq = kayip(q) - z0, zy = kayip(zincir);
		kontrol("FA pasif: 5 yiginda vurus 124,5 + 68 yildirim", zq, Math.abs(zq - 192.5) < 1);
		kontrol("FA pasif: yildirim yandakine zincirlendi (68)", zy, Math.abs(zy - 68) < 1);
		temizle();

		// W: 105 + 1,1 × 124,5 = 241,95; Yaralı hedefe ×1,5 = 362,9 ve 80 + %20 eksik can iyileşme
		hazirla("firtina_ayisi");
		int w = kukla(0, 3);
		yetenek(1);
		c.waitTicks(8);
		float w1 = kayip(w);
		boolean yarali = s.computeOnServer(sv -> FirtinaAyisi.yaraliMi(durum(sv), kuklaVarlik(sv, w)));
		s.runOnServer(sv -> {
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() - 500);
		});
		float can0 = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		yetenek(1);
		c.waitTicks(8);
		float w2 = kayip(w) - w1;
		float iyilesme = s.computeOnServer(sv -> oyuncu(sv).getHealth()) - can0;
		kontrol("FA W: 241,95", w1, Math.abs(w1 - 241.95) < 1);
		kontrol("FA W: hedef Yarali", yarali ? 1 : 0, yarali);
		kontrol("FA W: Yaraliya x1,5 = 362,9", w2, Math.abs(w2 - 362.93) < 1);
		kontrol("FA W: 80 + %20 x 500 = 180 iyilesme", iyilesme, Math.abs(iyilesme - 180) < 4);
		temizle();

		// E: 2 sn sonra 200 + %15 × 1000 = 350 büyü, %40 yavaş; ayaklarının dibine atınca %14 × 2418 = 338,5 kalkan
		hazirla("firtina_ayisi");
		int e = kukla(0, 8);
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(30);
		float eErken = kayip(e);
		c.waitTicks(14);
		float e1 = kayip(e);
		double eYavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, e)));
		kontrol("FA E: 1,5 sn'de henuz dusmedi", eErken, eErken < 0.5);
		kontrol("FA E: 350 buyu", e1, Math.abs(e1 - 350) < 1);
		kontrol("FA E: %40 yavas", eYavas, Math.abs(eYavas - 0.4) < 0.01);
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		s.runCommand("tp @p 0.5 -60 0.5 0 90");
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(44);
		float kalkan = s.computeOnServer(sv -> Destek.kalkanKalan(oyuncu(sv), "fa_e"));
		kontrol("FA E: icindeyken kalkan 338,5", kalkan, Math.abs(kalkan - 338.52) < 1);
		temizle();

		// R: 8 bloğa sıçrar, 700 fiziksel; 12 sn +525 can, +50 menzil
		hazirla("firtina_ayisi");
		int r = kukla(0, 8);
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(28);
		float r1 = kayip(r);
		double[] rd = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), st(sv).maxCan(), st(sv).bonus("menzil")});
		kontrol("FA R: sicradi (z > 6)", rd[0], rd[0] > 6);
		kontrol("FA R: 700 fiziksel", r1, Math.abs(r1 - 700) < 1);
		kontrol("FA R: azami can 2418 + 525", rd[1], Math.abs(rd[1] - 2943) < 1);
		kontrol("FA R: +50 menzil", rd[2], Math.abs(rd[2] - 50) < 0.01);
		temizle();
	}

	

	protected float kayip(int id) {
		return s.computeOnServer(sv -> kayip(sv, id));
	}
}
