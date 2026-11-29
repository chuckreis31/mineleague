package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.AlevLordu;
import com.kuzencraft.sampiyonlar.champion.champions.BuzOkcusu;
import com.kuzencraft.sampiyonlar.champion.champions.DerinDalgic;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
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
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * 8. parti: Buz Okçusu (Buz Okçusu), Alev Lordu (Alev Lordu), Derin Dalgıç (Derin Dalgıç). Hedefler antrenman kuklası (1000 can, 0 zırh /
 * büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu
 * (dereceler en üstte, eşya yok: YG 0, bonus SG 0, kritik 0). 1 blok = 56 LoL birimi.
 * SG (18. seviye): Buz Okçusu 59 + 3×17 = 110; Derin Dalgıç 58 + 3,3×17 = 114,1. Derin Dalgıç can 646 + 100×17 = 2346.
 */
public class Parti8Test extends TestTabani {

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

			buzOkcusu();
			alevLordu();
			derinDalgic();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti8-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("8. parti testleri başarısız: " + hatalar);
	}

	// --- Buz Okçusu --------------------------------------------------------------------------------------------------

	private void buzOkcusu() {
		hazirla("buz_okcusu");
		double ad = s.computeOnServer(sv -> st(sv).ad());
		kontrol("BO: 18. seviye SG 110", ad, Math.abs(ad - 110) < 0.01);
		// Pasif: normal vuruş SG kadar, Buz %30 yavaşlatma (18. seviye), 1 Odak
		int k = kukla(0, 6);
		saldir(k);
		c.waitTicks(6);
		float v1 = kayip(k);
		double[] p = s.computeOnServer(sv -> new double[] {KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, k)), BuzOkcusu.odak(durum(sv))});
		kontrol("BO pasif: vurus 110", v1, Math.abs(v1 - 110) < 1);
		kontrol("BO pasif: Buz %30 yavaslatma", p[0], Math.abs(p[0] - 0.3) < 0.01);
		kontrol("BO Q: vurus 1 Odak verdi", p[1], p[1] == 1);
		// Odak yetersizken Q basılmaz
		yetenek(0);
		c.waitTicks(1);
		boolean qYok = s.computeOnServer(sv -> durum(sv).sayaclar[0] == 0 && durum(sv).sampiyon.hudAktifSureler(durum(sv))[0] == 0);
		kontrol("BO Q: 1 Odakla basilmadi", qYok ? 1 : 0, qYok);
		for (int i = 0; i < 3; i++) {
			saldir(k);
			c.waitTicks(4);
		}
		int odak = s.computeOnServer(sv -> BuzOkcusu.odak(durum(sv)));
		kontrol("BO Q: 4 vurusta 4 Odak", odak, odak == 4);
		double shOnce = s.computeOnServer(sv -> st(sv).saldiriHizi());
		yetenek(0);
		c.waitTicks(2);
		double[] q = s.computeOnServer(sv -> new double[] {st(sv).saldiriHizi(), BuzOkcusu.odak(durum(sv)),
				durum(sv).sampiyon.hudAktifSureler(durum(sv))[0]});
		kontrol("BO Q: Odak harcandi, 6 sn aktif", q[1] * 1000 + q[2], q[1] == 0 && q[2] > 110 && q[2] <= 120);
		kontrol("BO Q: saldiri hizi artti (+%60 x 0,658)", q[0] - shOnce, Math.abs(q[0] - shOnce - 0.6 * 0.658) < 0.01
				|| q[0] >= 2.5);
		s.runOnServer(sv -> kuklaVarlik(sv, k).setHealth(1000));
		saldir(k);
		c.waitTicks(6);
		float ilk = kayip(k);
		s.runOnServer(sv -> kuklaVarlik(sv, k).setHealth(1000));
		saldir(k);
		c.waitTicks(6);
		float ikinci = kayip(k);
		kontrol("BO Q: ilk saganak %156 SG = 171,6", ilk, Math.abs(ilk - 171.6) < 1);
		kontrol("BO Q: sonraki saganak %130 SG = 143", ikinci, Math.abs(ikinci - 143) < 1);
		temizle();

		// W: koni; ortadaki ve yandaki kukla 200'er (bir kez), şampiyon → kritik Buz (%60'tan başlar)
		hazirla("buz_okcusu");
		int orta = kukla(0, 8), yan = kukla(2.8, 8), disarida = kukla(6, 8);
		yetenek(1);
		c.waitTicks(7);
		double wYavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, orta)));
		c.waitTicks(8);
		float wo = kayip(orta), wy = kayip(yan), wd = kayip(disarida);
		kontrol("BO W: orta kukla 200 (tek ok)", wo, Math.abs(wo - 200) < 1);
		kontrol("BO W: yandaki kukla 200", wy, Math.abs(wy - 200) < 1);
		kontrol("BO W: koni disindaki kukla 0", wd, wd < 0.5);
		kontrol("BO W: kritik Buz (%60'tan azalan)", wYavas, wYavas > 0.45 && wYavas <= 0.6);
		temizle();

		// E: şahin: 2 yük → 1; varınca takıma 1000 birim (17,9 blok) görüş
		hazirla("buz_okcusu");
		s.runCommand("tp @p 0.5 -60 0.5 0 12");
		c.waitTicks(2);
		int e0 = s.computeOnServer(sv -> BuzOkcusu.sahinYuku(durum(sv)));
		yetenek(2);
		c.waitTicks(2);
		int[] e1 = s.computeOnServer(sv -> new int[] {BuzOkcusu.sahinYuku(durum(sv)), BuzOkcusu.sahinSayisi(durum(sv))});
		c.waitTicks(25);
		double[] e2 = s.computeOnServer(sv -> {
			double enIyi = 0;
			for (EkGorus.Kaynak g : EkGorus.kaynaklar(sv, Takimlar.MAVI)) {
				if (Math.abs(g.yaricap() - 1000 / 56.0) < 0.05 && g.goz().z > 4) enIyi = Math.max(enIyi, g.goz().z);
			}
			return new double[] {BuzOkcusu.sahinSayisi(durum(sv)), enIyi};
		});
		kontrol("BO E: 2 yuk, kullaninca 1, sahin ucuyor", e0 * 100 + e1[0] * 10 + e1[1], e0 == 2 && e1[0] == 1 && e1[1] == 1);
		kontrol("BO E: sahin vardi, ilerde 17,9 blok gorus", e2[1], e2[0] == 0 && e2[1] > 5);
		temizle();

		// R: 33 blok (çarpışma ~29,6 blokta = 1660 birim ≥ 1500) → 3,5 sn sersemletme; 600 büyü; arkadaki kuklaya da 600 + Buz
		hazirla("buz_okcusu");
		int uzak = kukla(0, 33), arka = kukla(0, 36);
		yetenek(3);
		c.waitTicks(30);
		float r1 = kayip(uzak), r2 = kayip(arka);
		double[] rd = s.computeOnServer(sv -> new double[] {BuzOkcusu.sonSersemSure(durum(sv)), KitleKontrol.sersemMi(kuklaVarlik(sv, uzak)) ? 1 : 0,
				KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, arka)), KitleKontrol.sersemMi(kuklaVarlik(sv, arka)) ? 1 : 0});
		kontrol("BO R: ilk sampiyon 600", r1, Math.abs(r1 - 600) < 1);
		kontrol("BO R: cevredeki 600", r2, Math.abs(r2 - 600) < 1);
		kontrol("BO R: 33 blokta sersemletme 3,5 sn", rd[0], Math.abs(rd[0] - 3.5) < 0.01 && rd[1] == 1);
		kontrol("BO R: cevredeki sersemlemedi, Buz'la yavas", rd[2], rd[3] == 0 && Math.abs(rd[2] - 0.3) < 0.01);
		f5Ekran("bo-r-sonrasi");
		temizle();
		// Yakın: 10 blok; çarpışma kenarda (130 + 65 birim önce) ~370 birim → 1 + 2,5 × 370/1500 ≈ 1,6 sn
		hazirla("buz_okcusu");
		int yakin = kukla(0, 10);
		yetenek(3);
		c.waitTicks(15);
		double rYakin = s.computeOnServer(sv -> BuzOkcusu.sonSersemSure(durum(sv)));
		kontrol("BO R: 10 blokta sersemletme ~1,6 sn", rYakin, rYakin > 1.45 && rYakin < 1.75);
		temizle();
	}

	// --- Alev Lordu ------------------------------------------------------------------------------------------------------

	private void alevLordu() {
		// Q: 190 büyü, alevsiz sersemletme yok, 1 yığın; 4 sn yanma = 1000 × %2 = 20
		hazirla("alev_lordu");
		int k = kukla(0, 8);
		yetenek(0);
		c.waitTicks(10);
		float q1 = kayip(k);
		int[] q1d = s.computeOnServer(sv -> new int[] {AlevLordu.alevYigini(oyuncu(sv), kuklaVarlik(sv, k)),
				KitleKontrol.sersemMi(kuklaVarlik(sv, k)) ? 1 : 0});
		kontrol("AL Q: 190 buyu (+ilk yanma tikleri)", q1, q1 >= 190 && q1 < 193);
		kontrol("AL Q: 1 Alev yigini, sersem yok", q1d[0] * 10 + q1d[1], q1d[0] == 1 && q1d[1] == 0);
		c.waitTicks(80);
		float yanma = kayip(k) - 190;
		kontrol("AL pasif: tek yigin 4 sn yanma = 20", yanma, Math.abs(yanma - 20) < 0.6);
		// Alevliyken Q: 1,75 sn sersemletme
		s.runOnServer(sv -> kuklaVarlik(sv, k).setHealth(1000));
		sifirla();
		yetenek(0);
		c.waitTicks(10);
		sifirla();
		yetenek(0);
		c.waitTicks(10);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, k)));
		kontrol("AL Q: alevli hedef sersemledi", sersem ? 1 : 0, sersem);
		// Üçüncü yığın: halka, 2 sn sonra %12 × 1000 = 120 patlama; çevredeki kuklaya da 120 ve 1 yığın
		int yanKukla = kukla(3, 8);
		sifirla();
		yetenek(0);
		c.waitTicks(8);
		boolean bekliyor = s.computeOnServer(sv -> AlevLordu.patlamaBekliyor(durum(sv), kuklaVarlik(sv, k))
				&& AlevLordu.alevYigini(oyuncu(sv), kuklaVarlik(sv, k)) == 3);
		kontrol("AL pasif: 3 yigin, patlama bekliyor", bekliyor ? 1 : 0, bekliyor);
		c.waitTicks(26);
		float once = kayip(k), yanOnce = kayip(yanKukla);
		c.waitTicks(18);
		float patlama = kayip(k) - once, yanPatlama = kayip(yanKukla) - yanOnce;
		int[] sonra = s.computeOnServer(sv -> new int[] {AlevLordu.alevYigini(oyuncu(sv), kuklaVarlik(sv, k)),
				AlevLordu.alevYigini(oyuncu(sv), kuklaVarlik(sv, yanKukla))});
		kontrol("AL pasif: patlama %12 = 120 (+yanma)", patlama, patlama >= 120 && patlama < 137);
		kontrol("AL pasif: cevredeki kukla 120", yanPatlama, yanPatlama >= 120 && yanPatlama < 123);
		kontrol("AL pasif: patlayan bagisik (0 yigin), cevredeki 1 yigin", sonra[0] * 10 + sonra[1], sonra[0] == 0 && sonra[1] == 1);
		temizle();

		// W: 0,627 sn gecikme, 255 büyü; alevliye %25 fazla = 318,75
		hazirla("alev_lordu");
		s.runCommand("tp @p 0.5 -60 0.5 0 20");
		c.waitTicks(2);
		int w = kukla(0, 4.5);
		yetenek(1);
		c.waitTicks(9);
		float wErken = kayip(w);
		c.waitTicks(8);
		float w1 = kayip(w);
		kontrol("AL W: gecikmeden once hasar yok", wErken, wErken < 0.5);
		kontrol("AL W: 255 buyu", w1, w1 >= 255 && w1 < 257);
		sifirla();
		yetenek(1);
		c.waitTicks(11);
		float wOnce = kayip(w);
		c.waitTicks(4);
		float w2 = kayip(w) - wOnce;
		kontrol("AL W: alevliye 318,75", w2, w2 >= 318.75 && w2 < 323);
		temizle();

		// E: alevsiz 300 birim (5,4 blok) yayılır; alevliyse 600 (10,7 blok). Yandaki kukla 6 blok uzakta
		hazirla("alev_lordu");
		int e = kukla(0, 7), eYan = kukla(6, 7);
		yetenek(2);
		c.waitTicks(3);
		float e1 = kayip(e), e1y = kayip(eYan);
		kontrol("AL E: hedef 155", e1, Math.abs(e1 - 155) < 1);
		kontrol("AL E: alevsiz yayilma 6 bloga ulasmaz", e1y, e1y < 0.5);
		sifirla();
		yetenek(2);
		c.waitTicks(3);
		float e2y = kayip(eYan);
		kontrol("AL E: alevli hedeften 6 bloga yayildi (155)", e2y, Math.abs(e2y - 155) < 1);
		temizle();

		// R: yalnız hedef → tek isabet 250
		hazirla("alev_lordu");
		int r = kukla(0, 8);
		yetenek(3);
		c.waitTicks(40);
		float rTek = kayip(r);
		kontrol("AL R: tek hedefte 1 isabet (250 + yanma)", rTek, rTek >= 250 && rTek < 262);
		temizle();
		// İki hedef: A-B-A-B-A → A 3 isabet (750), B 2 isabet (500) (+yanma ve patlama)
		hazirla("alev_lordu");
		int a = kukla(0, 8), b = kukla(3, 9);
		yetenek(3);
		c.waitTicks(10);
		f5Ekran("al-r-sekme");
		c.waitTicks(40);
		float ra = kayip(a), rb = kayip(b);
		kontrol("AL R: A 3 isabet (>= 750)", ra, ra >= 750 && ra < 1000);
		kontrol("AL R: B 2 isabet (>= 500)", rb, rb >= 500 && rb < 750);
		temizle();
	}

	// --- Derin Dalgıç ----------------------------------------------------------------------------------------------------

	private void derinDalgic() {
		// Pasif: ilk vuruş 114,1 + 128 = 242,1 ve kök; aynı hedefe 6 sn içinde ikinci vuruş sadece 114,1
		hazirla("derin_dalgic");
		int k = kukla(0, 2);
		saldir(k);
		c.waitTicks(2);
		float p1 = kayip(k);
		boolean kok = s.computeOnServer(sv -> KitleKontrol.kokluMu(kuklaVarlik(sv, k)));
		saldir(k);
		c.waitTicks(2);
		float p2 = kayip(k) - p1;
		kontrol("DD pasif: ilk vurus 242,1", p1, Math.abs(p1 - 242.1) < 1);
		kontrol("DD pasif: kokledi", kok ? 1 : 0, kok);
		kontrol("DD pasif: 6 sn icinde ikinci vurus 114,1", p2, Math.abs(p2 - 114.1) < 1);
		temizle();

		// W: kalkan 90 + %12 × 2346 = 371,52; kalkanlıyken vuruş hedefe ve çevresine 35 + 1,25 sn sonra 35
		hazirla("derin_dalgic");
		int h = kukla(0, 2), cevre = kukla(1.5, 2.5);
		yetenek(1);
		c.waitTicks(2);
		double kalkan = s.computeOnServer(sv -> (double) Destek.kalkanKalan(oyuncu(sv), "dd_w"));
		kontrol("DD W: kalkan 371,52", kalkan, Math.abs(kalkan - 371.52) < 0.5);
		saldir(h);
		c.waitTicks(2);
		float w1 = kayip(h), w1c = kayip(cevre);
		c.waitTicks(26);
		float w2 = kayip(h), w2c = kayip(cevre);
		kontrol("DD W: vurus 114,1 + 128 + 35 = 277,1", w1, Math.abs(w1 - 277.1) < 1);
		kontrol("DD W: 1,25 sn sonra +35 = 312,1", w2, Math.abs(w2 - 312.1) < 1);
		kontrol("DD W: cevredeki 35 + 35", w1c * 1000 + w2c, Math.abs(w1c - 35) < 0.5 && Math.abs(w2c - 70) < 0.5);
		temizle();

		// E: üç halka. 3 blok (168): yalnız 1. dalga 195; 7 blok (392): 2. ve 3. dalga 195 + 97,5; 10 blok (560): 3. dalga 195
		hazirla("derin_dalgic");
		int ic = kukla(0, 3), orta = kukla(0, -7), dis = kukla(-10, 0);
		yetenek(2);
		c.waitTicks(3);
		double eYavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, ic)));
		f5Ekran("dd-e-girdap");
		c.waitTicks(15);
		float ei = kayip(ic), eo = kayip(orta), ed = kayip(dis);
		kontrol("DD E: ic kukla 195", ei, Math.abs(ei - 195) < 1);
		kontrol("DD E: orta kukla 195 + 97,5 = 292,5", eo, Math.abs(eo - 292.5) < 1);
		kontrol("DD E: dis kukla 195", ed, Math.abs(ed - 195) < 1);
		kontrol("DD E: %50 azalan yavaslatma", eYavas, eYavas > 0.4 && eYavas <= 0.5);
		temizle();

		// Q düşmana: 245 büyü, sersemletme, ikisi ortada buluşur
		hazirla("derin_dalgic");
		int q = kukla(0, 12);
		yetenek(0);
		c.waitTicks(4);
		boolean ucuyor = s.computeOnServer(sv -> DerinDalgic.halatUcuyor(durum(sv)));
		c.waitTicks(4);
		boolean qSersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, q)));
		c.waitTicks(22);
		float qh = kayip(q);
		double[] qd = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), kuklaVarlik(sv, q).getZ() - oyuncu(sv).getZ()});
		kontrol("DD Q: capa ucuyor (yoldayken)", ucuyor ? 1 : 0, ucuyor);
		kontrol("DD Q: 245 buyu + sersem", qh, Math.abs(qh - 245) < 1 && qSersem);
		kontrol("DD Q: ortada bulustular (oyuncu z > 3, ara < 3)", qd[0] * 100 + qd[1], qd[0] > 3 && qd[1] < 3);
		temizle();
		// Q duvara: duvara çekilir, bekleme yarıya iner
		hazirla("derin_dalgic");
		s.runCommand("fill -3 -60 9 3 -57 9 minecraft:stone");
		c.waitTicks(2);
		yetenek(0);
		c.waitTicks(25);
		double[] qw = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), durum(sv).sayaclar[0]});
		s.runCommand("fill -3 -60 9 3 -57 9 minecraft:air");
		kontrol("DD Q duvar: duvara cekildi (z > 6)", qw[0], qw[0] > 6);
		kontrol("DD Q duvar: bekleme yariya indi (< 100 tick)", qw[1], qw[1] > 40 && qw[1] < 100);
		temizle();

		// R: yoldaki kukla 225 + havaya; hedef 400 + 2 sn sersem
		hazirla("derin_dalgic");
		int hedef = kukla(0, 12), yol = kukla(1.6, 6);
		yetenek(3);
		c.waitTicks(20);
		boolean yolHavada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, yol)));
		f5Ekran("dd-r-dalga");
		c.waitTicks(25);
		float rh = kayip(hedef), ry = kayip(yol);
		boolean[] rd = s.computeOnServer(sv -> new boolean[] {KitleKontrol.sersemMi(kuklaVarlik(sv, hedef)), DerinDalgic.bombaVar(durum(sv))});
		kontrol("DD R: yoldaki 225 ve havaya kalkti", ry, Math.abs(ry - 225) < 1 && yolHavada);
		kontrol("DD R: hedef 400, sersem", rh, Math.abs(rh - 400) < 1 && rd[0] && !rd[1]);
		temizle();
	}

	
	private void sifirla() {
		s.runOnServer(sv -> {
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			st(sv).mana = st(sv).maxMana();
		});
	}
}
