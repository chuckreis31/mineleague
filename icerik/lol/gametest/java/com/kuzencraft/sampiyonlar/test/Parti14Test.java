package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Olumsuzluk;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.AgitHortlagi;
import com.kuzencraft.sampiyonlar.champion.champions.AkMelek;
import com.kuzencraft.sampiyonlar.champion.champions.FitilCini;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * 14. parti: Fitil Cini (Fitil Cini), Ağıt Hortlağı (Ağıt Hortlağı), Ak Melek (Ak Melek). Hedefler antrenman kuklası (1000 can, 0 zırh /
 * büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler
 * en üstte, eşya yok: YG 0, bonus SG 0, kritik 0). 1 blok = 56 LoL birimi.
 * SG (18): Fitil Cini 55 + 3,1×17 = 107,7; Ak Melek 50 + 2,5×17 = 92,5.
 * Ağıt Hortlağı'nın ölüm sonrası pasifi maçta {@code MacTest}'te, Çanta Bombası'nın kule infazı {@code KuleTest}'te.
 */
public class Parti14Test extends TestTabani {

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

			fitilCini();
			agitHortlagi();
			akMelek();
			akMelekMenzil();
			akMelekQ();
			olumsuzCubuk();
			botRolleri();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti14-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("14. parti testleri başarısız: " + hatalar);
	}

	// --- Fitil Cini ----------------------------------------------------------------------------------------------------

	private void fitilCini() {
		hazirla("fitil_cini");
		double ad = s.computeOnServer(sv -> st(sv).ad());
		kontrol("FC: 18. seviye SG 107,7", ad, Math.abs(ad - 107.7) < 0.01);
		// Pasif: ilk vuruş 107,7 + 184; hemen ikinci vuruş yalnız 107,7 (12 sn bekleme)
		int k = kukla(0, 6);
		saldir(k);
		c.waitTicks(10);
		float p1 = kayip(k);
		saldir(k);
		c.waitTicks(10);
		float p2 = kayip(k) - p1;
		long kalan = s.computeOnServer(sv -> FitilCini.fitilKalan(oyuncu(sv), durum(sv)));
		kontrol("FC pasif: ilk vurus 107,7 + 184", p1, Math.abs(p1 - 291.7) < 1);
		kontrol("FC pasif: ikinci vurus yalniz 107,7", p2, Math.abs(p2 - 107.7) < 1);
		// Yetenek kullanınca bekleme 6 sn kısalır (13+ seviye)
		yetenek(0);
		long kalan2 = s.computeOnServer(sv -> FitilCini.fitilKalan(oyuncu(sv), durum(sv)));
		kontrol("FC pasif: yetenek bekleme 6 sn kisaltti", kalan - kalan2, Math.abs((kalan - kalan2) - 120) <= 3);
		temizle();

		// Q: yere (6 blok) atılan bomba ilk inişte düşman yok → seker; 2. inişte (8,4) kuklaya değer: 280
		hazirla("fitil_cini");
		int q = kukla(0, 10.4);
		s.runCommand("tp @p 0.5 -60 0.5 0 15");
		c.waitTicks(2);
		yetenek(0);
		c.waitTicks(6);
		float qErken = kayip(q);
		c.waitTicks(20);
		float q1 = kayip(q);
		kontrol("FC Q: ilk iniste patlamadi (kukla uzakta)", qErken, qErken < 0.5);
		kontrol("FC Q: sekip kuklada patladi, 280", q1, Math.abs(q1 - 280) < 1);
		temizle();

		// W: kuklanın dibine çanta; tekrar basınca 210 ve kukla dışarı itilir
		hazirla("fitil_cini");
		int w = kukla(0, 8);
		yetenek(1);
		c.waitTicks(10);
		boolean yerde = s.computeOnServer(sv -> FitilCini.cantaYerde(durum(sv)));
		yetenek(1);
		c.waitTicks(14);
		float w1 = kayip(w);
		double uzak = s.computeOnServer(sv -> {
			LivingEntity e = kuklaVarlik(sv, w);
			return Math.hypot(e.getX() - 0.5, e.getZ() - 8.5);
		});
		kontrol("FC W: canta yere dustu", yerde ? 1 : 0, yerde);
		kontrol("FC W: tekrar basinca patladi, 210", w1, Math.abs(w1 - 210) < 1);
		kontrol("FC W: kukla disari itildi (> 5 blok)", uzak, uzak > 5);
		temizle();
		// W kendiliğinden 4 sn sonra patlar
		hazirla("fitil_cini");
		int w2 = kukla(0, 8);
		yetenek(1);
		c.waitTicks(70);
		float wErken = kayip(w2);
		c.waitTicks(20);
		float wSon = kayip(w2);
		kontrol("FC W: 4 sn dolunca kendiliginden patladi", wSon, wErken < 0.5 && Math.abs(wSon - 210) < 1);
		temizle();

		// E: kuklanın üstüne mayınlar: iç halkadaki 3 mayın değer: 190 + 2 × 76 = 342, %50 yavaşlar
		hazirla("fitil_cini");
		int e = kukla(0, 8);
		yetenek(2);
		c.waitTicks(25);
		float e1 = kayip(e);
		double[] mayin = s.computeOnServer(sv -> new double[] {FitilCini.mayinSayisi(durum(sv)), KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, e))});
		kontrol("FC E: ic halkadaki 3 mayin 190 + 76 + 76", e1, Math.abs(e1 - 342) < 1);
		kontrol("FC E: 8 mayin kaldi, kukla %50 yavas", mayin[0] * 10 + mayin[1], mayin[0] == 8 && Math.abs(mayin[1] - 0.5) < 0.001);
		f5Ekran("fc-e-mayinlar");
		temizle();

		// R: 30 bloktaki kuklaya (1,617 sn): merkezdeki 700, 5,5 blok yandaki %65 = 455
		hazirla("fitil_cini");
		int r1 = kukla(0, 30), r2 = kukla(6, 30);
		yetenek(3);
		c.waitTicks(26);
		float rErken = kayip(r1);
		f5Ekran("fc-r-dusuyor");
		c.waitTicks(14);
		float rm = kayip(r1), rd = kayip(r2);
		kontrol("FC R: dusmeden hasar yok (1,6 sn)", rErken, rErken < 0.5);
		kontrol("FC R: merkez 700, cevre 455", rm + rd / 1000, Math.abs(rm - 700) < 1 && Math.abs(rd - 455) < 1);
		temizle();
	}

	// --- Ağıt Hortlağı ---------------------------------------------------------------------------------------------------

	private void agitHortlagi() {
		// Q: tek kuklaya iki kat (232); yan yana iki kuklaya 116'şar
		hazirla("agit_hortlagi");
		int q = kukla(0, 8);
		yetenek(0);
		c.waitTicks(6);
		float qErken = kayip(q);
		c.waitTicks(10);
		float q1 = kayip(q);
		kontrol("AH Q: gecikmede hasar yok", qErken, qErken < 0.5);
		kontrol("AH Q: tek hedef iki kat 232", q1, Math.abs(q1 - 232) < 1);
		temizle();
		hazirla("agit_hortlagi");
		int qa = kukla(0, 8), qb = kukla(1.2, 8);
		yetenek(0);
		c.waitTicks(16);
		float qa1 = kayip(qa), qb1 = kayip(qb);
		kontrol("AH Q: iki hedef 116'sar", qa1 + qb1, Math.abs(qa1 - 116) < 1 && Math.abs(qb1 - 116) < 1);
		temizle();

		// W: bakışa dik duvar; kuklaya değer: %80 yavaşlatma (azalarak), bir kez
		hazirla("agit_hortlagi");
		int w = kukla(0, 8);
		yetenek(1);
		c.waitTicks(3);
		double yavas1 = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w)));
		c.waitTicks(50);
		double yavas2 = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w)));
		int duvar = s.computeOnServer(sv -> AgitHortlagi.duvarSayisi(durum(sv)));
		kontrol("AH W: duvar dikildi, kukla ~%80 yavas", yavas1, duvar == 1 && yavas1 > 0.75 && yavas1 <= 0.8);
		kontrol("AH W: yavaslama azaldi (2,5 sn sonra ~%40)", yavas2, yavas2 > 0.3 && yavas2 < 0.5);
		f5Ekran("ah-w-duvar");
		temizle();

		// E: aç → 1 sn'de 4 tik × 27,5 = 110; mana saniyede 78 azalır; kapat → son tik
		hazirla("agit_hortlagi");
		int e = kukla(2, 3);
		double manaOnce = s.computeOnServer(sv -> st(sv).mana);
		yetenek(2);
		c.waitTicks(20);
		float e1 = kayip(e);
		double manaSonra = s.computeOnServer(sv -> st(sv).mana);
		boolean acik = s.computeOnServer(sv -> AgitHortlagi.kirletmeAcik(durum(sv)));
		f5Ekran("ah-e-kirletme");
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		yetenek(2);
		c.waitTicks(2);
		float e2 = kayip(e);
		boolean kapali = !s.computeOnServer(sv -> AgitHortlagi.kirletmeAcik(durum(sv)));
		kontrol("AH E: acik, 1 sn'de ~110", e1, acik && e1 > 80 && e1 < 140);
		kontrol("AH E: saniyede ~78 mana", manaOnce - manaSonra, Math.abs(manaOnce - manaSonra - 78) < 10);
		kontrol("AH E: kapatinca son tik 27,5", e2 - e1, kapali && Math.abs(e2 - e1 - 27.5) < 0.6);
		temizle();

		// R: 3 sn kanal; bitince yakındaki ve 60 blok uzaktaki kukla 500 (uzaklık sınırı yok)
		hazirla("agit_hortlagi");
		int r1 = kukla(0, 8), r2 = kukla(0, 60);
		yetenek(3);
		c.waitTicks(40);
		float rErken = kayip(r1);
		boolean kanalda = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
		f5Ekran("ah-r-kanal");
		c.waitTicks(25);
		float ra = kayip(r1), rb = kayip(r2);
		kontrol("AH R: kanal suruyor, hasar yok", rErken, kanalda && rErken < 0.5);
		kontrol("AH R: iki kukla (60 blok dahil) 500", ra + rb, Math.abs(ra - 500) < 1 && Math.abs(rb - 500) < 1);
		temizle();
	}

	// --- Ak Melek ------------------------------------------------------------------------------------------------------

	private void akMelek() {
		hazirla("ak_melek");
		// 18. seviye: menzil 625 (11,2 blok), uzak saldırı; Gayret hep 5
		double[] m = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			var ch = durum(sv).sampiyon;
			return new double[] {ch.surekliEkSaldiriMenzili(p, durum(sv)), ch.uzakSaldiri(p, durum(sv), null) ? 1 : 0, st(sv).ad()};
		});
		kontrol("AM: 18. seviye ek menzil 450 birim (8,04 blok), uzak saldiri", m[0], Math.abs(m[0] - 450 / 56.0) < 0.01 && m[1] == 1);
		kontrol("AM: 18. seviye SG 92,5", m[2], Math.abs(m[2] - 92.5) < 0.01);
		// 10 bloktaki kuklaya vuruş: 92,5 + E pasifi 35 + 16. seviye dolu Gayret → alev dalgası 41 = 168,5
		int k = kukla(0, 10);
		saldir(k);
		c.waitTicks(12);
		float a1 = kayip(k);
		int gayret = s.computeOnServer(sv -> AkMelek.gayret(durum(sv)));
		kontrol("AM vurus: 92,5 + 35 + dalga 41", a1, Math.abs(a1 - 168.5) < 1);
		kontrol("AM pasif: 16. seviyede Gayret 5", gayret, gayret == 5);
		// E etkin: sonraki vuruş + eksik canın %10'u (vuruş ve E pasifinden sonra: 168,5 + 127,5 = 296 → 29,6)
		yetenek(2);
		saldir(k);
		c.waitTicks(12);
		float a2 = kayip(k) - a1;
		kontrol("AM E: eksik canin %10'u eklendi (~29,6)", a2 - 168.5, Math.abs(a2 - 168.5 - 29.6) < 1.5);
		temizle();
		// Seviye eşikleri: 5. seviyede yakın dövüş, E etkinken 525 menzil; 6. seviyede uzak + 350
		double[] sv5 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			PlayerState d = durum(sv);
			st(sv).seviye = 5;
			var ch = d.sampiyon;
			double ek5 = ch.surekliEkSaldiriMenzili(p, d);
			boolean uzak5 = ch.uzakSaldiri(p, d, null);
			AbilityManager.sayaclariSifirla(p);
			AbilityManager.useAbility(p, new YetenekKullanPayload(2, 0, 0));
			double eAzami = ch.azamiEkSaldiriMenzili(p, d);
			st(sv).seviye = 6;
			double ek6 = ch.surekliEkSaldiriMenzili(p, d);
			boolean uzak6 = ch.uzakSaldiri(p, d, null);
			st(sv).seviye = 18;
			return new double[] {ek5, uzak5 ? 1 : 0, eAzami, ek6, uzak6 ? 1 : 0};
		});
		kontrol("AM sv5: yakin dovus, ek menzil yok", sv5[0] + sv5[1], sv5[0] == 0 && sv5[1] == 0);
		kontrol("AM sv5: E etkinken vurus menzili 525 (+350 birim)", sv5[2], Math.abs(sv5[2] - 350 / 56.0) < 0.01);
		kontrol("AM sv6: uzak saldiri, +350 birim", sv5[3], Math.abs(sv5[3] - 350 / 56.0) < 0.01 && sv5[4] == 1);

		// Q: ilk kukla 180, %45 yavaş
		hazirla("ak_melek");
		int q = kukla(0, 8);
		yetenek(0);
		c.waitTicks(10);
		float q1 = kayip(q);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, q)));
		kontrol("AM Q: 180 + %45 yavas", q1 + yavas, Math.abs(q1 - 180) < 1 && Math.abs(yavas - 0.45) < 0.001);
		temizle();

		// W: nişangahtaki dost kukla ve kendisi 155 iyileşir; ikisi de %40 hız (kendisi)
		hazirla("ak_melek");
		int dost = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), oyuncu(sv).position().add(0, 0, 5), 180, Takimlar.MAVI, true).getId());
		c.waitTicks(2);
		float[] once = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			p.setHealth(p.getMaxHealth() - 400);
			return new float[] {p.getHealth(), kuklaVarlik(sv, dost).getHealth()};
		});
		yetenek(1);
		c.waitTicks(2);
		double[] w = s.computeOnServer(sv -> new double[] {oyuncu(sv).getHealth() - once[0], kuklaVarlik(sv, dost).getHealth() - once[1],
				st(sv).bonus("hareket")});
		kontrol("AM W: kendisi 155 iyilesti (+2 tick dogal yenilenme)", w[0], w[0] > 154.5 && w[0] < 158);
		kontrol("AM W: dost kukla 155 iyilesti", w[1], Math.abs(w[1] - 155) < 1);
		kontrol("AM W: %40 hiz (+ Gayret %10)", w[2], w[2] >= 0.4 - 0.001);
		temizle();

		// R: dost yokken kendine 2,5 sn ölümsüzlük (vanilla hasar işlemez); sonra çevredeki kukla 400
		hazirla("ak_melek");
		int r = kukla(2, 0);
		s.runCommand("tp @p 0.5 -60 0.5 0 60");
		c.waitTicks(2);
		long t0 = s.computeOnServer(sv -> sv.overworld().getGameTime());
		yetenek(3);
		c.waitTicks(2);
		double[] rr = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			float o = p.getHealth();
			p.hurtServer(sv.overworld(), sv.overworld().damageSources().generic(), 10);
			return new double[] {Olumsuzluk.aktif(p) ? 1 : 0, o - p.getHealth()};
		});
		// Zamanlama oyun saatine göre: süre bitmeden kılıç yok, bitince 400. Erken ölçüm süre bittikten sonraya kayarsa
		// denetim düşer (boşa geçmez); ekran görüntüsü ölçümlerden sonra
		int rSure = s.computeOnServer(sv -> durum(sv).tick(3, "sure"));
		bekleTick(t0, rSure - 6);
		double[] erken = s.computeOnServer(sv -> new double[] {kayip(sv, r), sv.overworld().getGameTime() - t0});
		bekleTick(t0, rSure + 6);
		float r1 = kayip(r);
		boolean bitti = !s.computeOnServer(sv -> Olumsuzluk.aktif(oyuncu(sv)));
		f5Ekran("am-r-sonu"); // T9: ekran görüntüsü zamanlama ölçümlerinin hepsinden sonra (arada uzun sürerse ölçüm kayıyordu)
		kontrol("AM R: kendine olumsuzluk, hasar islemedi", rr[1], rr[0] == 1 && rr[1] < 0.01);
		kontrol("AM R: sure bitmeden kilic yok (" + (long) erken[1] + ". tick)", erken[0], erken[1] < rSure && erken[0] < 0.5);
		kontrol("AM R: 2,5 sn sonra kiliclar 400, olumsuzluk bitti", r1, Math.abs(r1 - 400) < 1 && bitti);
		temizle();
		// R nişangahtaki dosta
		hazirla("ak_melek");
		int dost2 = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), oyuncu(sv).position().add(0, 0, 6), 180, Takimlar.MAVI, true).getId());
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(2);
		boolean dostOlumsuz = s.computeOnServer(sv -> Olumsuzluk.aktif(kuklaVarlik(sv, dost2)) && !Olumsuzluk.aktif(oyuncu(sv)));
		kontrol("AM R: nisangahtaki dost olumsuz oldu", dostOlumsuz ? 1 : 0, dostOlumsuz);
		temizle();
	}

	/**
	 * Gerçek sol tıkla (istemci: nişangah → OtomatikSaldiriPayload → sunucu doğrulaması) saldırı menzili: 1/6/11/16. seviyede
	 * ve 1. seviyede E etkinken kukla menzil halkasının hemen içinde vurulur, hemen dışında vurulmaz. Halka (StatPayload),
	 * istemcinin arama menzili, sunucu doğrulaması ve botlar aynı değeri kullanır (Champion.surekliEkSaldiriMenzili).
	 * Eskiden istemci hedefi temel (175) menzille arıyordu: 6. seviyede halka 525'e büyüse de tık gitmiyordu.
	 */
	private void akMelekMenzil() {
		hazirla("ak_melek");
		double gen = 0.6;
		// {seviye, E etkin mi, beklenen halka (LoL birimi; menzil payı hariç)}
		double[][] durumlar = {{1, 0, 175}, {6, 0, 525}, {11, 0, 525}, {16, 0, 625}, {1, 1, 525}};
		for (double[] d : durumlar) {
			int sev = (int) d[0];
			boolean e = d[1] == 1;
			double halka = halkaOlc(sev, e);
			double beklenen = d[2] / 56.0 + OtomatikSaldiri.MENZIL_PAYI;
			String ad = "AM menzil sv" + sev + (e ? " E" : "");
			kontrol(ad + ": halka " + (int) d[2] + " (+pay) blok", halka, Math.abs(halka - beklenen) < 0.02);
			for (double fark : new double[] {-0.3, 0.4}) {
				int k = kukla(0, halka + fark + gen / 2);
				c.waitTicks(3);
				if (e) halkaOlc(sev, true); // E 6 sn ve vuruşta harcanır: her ölçümde tazele
				double hasar = gercekTik(k, sev);
				boolean icinde = fark < 0;
				kontrol(ad + (icinde ? ": sinirin hemen ici vurulur" : ": sinirin hemen disi vurulmaz") + String.format(Locale.ROOT, " (%.2f blok)", halka + fark),
						hasar, icinde ? hasar > 1 : hasar < 0.01);
				temizle();
			}
		}
		s.runOnServer(sv -> st(sv).seviye = 18);
		c.waitTicks(6);
	}

	/** Seviyeyi ayarlar (E istenirse açar), istemciye halka gelene kadar bekler. @return istemcideki halka yarıçapı (blok) */
	private double halkaOlc(int seviye, boolean e) {
		s.runOnServer(sv -> {
			st(sv).seviye = seviye;
			if (st(sv).derece[2] == 0) st(sv).derece[2] = 1;
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			if (e) AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(2, 0, 0));
		});
		c.waitTicks(8);
		double sunucu = s.computeOnServer(sv -> OtomatikSaldiri.halkaMenzili(oyuncu(sv), durum(sv)));
		double istemci = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.stat.halkaBlok());
		if (Math.abs(sunucu - istemci) > 0.02) kontrol("halka istemciye geldi (sunucu " + sunucu + ")", istemci, false);
		return istemci;
	}

	/** Oyuncu kuklaya bakarken gerçek sol tık; mermi varana kadar bekler. @return kuklanın can kaybı */
	private double gercekTik(int k, int seviye) {
		float aci = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			var m = kuklaVarlik(sv, k).getBoundingBox().getCenter().subtract(p.getEyePosition());
			return (float) Math.toDegrees(-Math.atan2(m.y, Math.sqrt(m.x * m.x + m.z * m.z)));
		});
		s.runCommand(String.format(Locale.ROOT, "tp @p 0.5 -60 0.5 0 %.2f", aci));
		c.waitTicks(3);
		float once = s.computeOnServer(sv -> {
			st(sv).sonrakiSaldiri = 0;
			st(sv).seviye = seviye;
			return kuklaVarlik(sv, k).getHealth();
		});
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(14);
		return s.computeOnServer(sv -> once - kuklaVarlik(sv, k).getHealth());
	}

	/**
	 * Q (LoL Radiant Blast): kılıç ilk düşmanda durur, isabetin 100 birim önünü merkez alan artı biçimli alanda genişler. Hatta
	 * ilk kuklanın arkasındaki (ileri kol, 400) ve yanındaki (yan kol, 150) kuklalar da 180 alır; alanın dışındaki almaz.
	 */
	private void akMelekQ() {
		hazirla("ak_melek");
		int ilk = kukla(0, 8);
		int arka = kukla(0, 8 + 100 / 56.0 + 4);
		int yan = kukla(2.3, 8 + 100 / 56.0);
		int uzak = kukla(5, 8);
		c.waitTicks(3);
		yetenek(0);
		c.waitTicks(12);
		f5Ekran("am-q-patlama");
		float a = kayip(ilk), b = kayip(arka), y = kayip(yan), u = kayip(uzak);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, arka)));
		kontrol("AM Q: ilk kukla 180", a, Math.abs(a - 180) < 1);
		kontrol("AM Q: arkadaki kukla (ileri kol) 180 + %45 yavas", b + yavas, Math.abs(b - 180) < 1 && Math.abs(yavas - 0.45) < 0.001);
		kontrol("AM Q: yandaki kukla (yan kol) 180", y, Math.abs(y - 180) < 1);
		kontrol("AM Q: alanin disindaki kukla hasar almadi", u, u < 0.01);
		temizle();
	}

	/**
	 * Ölümsüzlük (Ak Melek R) ve ölüm eşiği (Ölmez Savaşçı R) herkese görünür: oyuncu (mavi) rakip kuklanın ve dost kuklanın can
	 * çubuğunu altın görür; süre bitince normal renge döner. Ekran görüntüsü: parti14-olumsuz-cubuk.
	 */
	private void olumsuzCubuk() {
		hazirla("ak_melek");
		int rakip = kukla(-1.2, 4);
		int esikli = kukla(1.2, 4);
		int dost = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), oyuncu(sv).position().add(0, 0, 7), 180, Takimlar.MAVI, true).getId());
		int normal = kukla(3.5, 6);
		s.runOnServer(sv -> {
			Olumsuzluk.ver(kuklaVarlik(sv, rakip), 60);
			Olumsuzluk.ver(kuklaVarlik(sv, dost), 60);
			com.kuzencraft.sampiyonlar.champion.OlumEsigi.ver(kuklaVarlik(sv, esikli), 30, 60);
		});
		c.waitTicks(4);
		boolean[] gorulen = c.computeOnClient(mc -> new boolean[] {
				altin(mc, rakip), altin(mc, esikli), altin(mc, dost), altin(mc, normal)});
		// Çubuklar yalnız maçta çizilir: istemciye maç sürüyor de (CanCubuguTest gibi)
		c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.MacHud.durum = new com.kuzencraft.sampiyonlar.network.MacPayload(
				com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN.ordinal(), 0, 600, 0, 0, 0, 0, 0, 0, 0, 0, -1, 100, 100));
		s.runCommand("tp @p 0.5 -60 -2.5 0 10");
		c.waitTicks(3);
		int altinPiksel = altinSay(c.takeScreenshot("parti14-olumsuz-cubuk"));
		kontrol("olumsuz cubuk: rakip ve dost olumsuz kukla, olum esikli kukla altin; digeri degil",
				(gorulen[0] ? 1000 : 0) + (gorulen[1] ? 100 : 0) + (gorulen[2] ? 10 : 0) + (gorulen[3] ? 1 : 0),
				gorulen[0] && gorulen[1] && gorulen[2] && !gorulen[3]);
		c.waitTicks(70);
		boolean sonra = c.computeOnClient(mc -> altin(mc, rakip) || altin(mc, esikli) || altin(mc, dost));
		int sonraPiksel = altinSay(c.takeScreenshot("parti14-olumsuz-cubuk-bitti"));
		// Arayüzün altın çerçevesi iki karede de var (~300 piksel): fark üç çubuktan gelir
		kontrol("olumsuz cubuk: sure bitince normal renk (altin piksel " + altinPiksel + " -> " + sonraPiksel + ")",
				(sonra ? 100000 : 0) + sonraPiksel, !sonra && altinPiksel - sonraPiksel > 300);
		c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.MacHud.durum = com.kuzencraft.sampiyonlar.network.MacPayload.BOS);
		temizle();
	}

	/** Ekran görüntüsünde CanCubugu.ALTIN'a (255, 200, 60) yakın piksel sayısı. */
	private static int altinSay(java.nio.file.Path yol) {
		try {
			java.awt.image.BufferedImage r = javax.imageio.ImageIO.read(yol.toFile());
			int n = 0;
			for (int y = 0; y < r.getHeight(); y++) {
				for (int x = 0; x < r.getWidth(); x++) {
					int p = r.getRGB(x, y), kr = p >> 16 & 255, ye = p >> 8 & 255, ma = p & 255;
					if (kr > 225 && ye > 170 && ye < 230 && ma < 110) n++;
				}
			}
			return n;
		} catch (java.io.IOException e) {
			return -1;
		}
	}

	private static boolean altin(net.minecraft.client.Minecraft mc, int id) {
		return mc.level.getEntity(id) instanceof LivingEntity e && com.kuzencraft.sampiyonlar.client.efekt.CanCubugu.olumsuzMu(e);
	}

	/** Oyun saati {@code t0 + tick}'e varana dek bekler. */
	private void bekleTick(long t0, int tick) {
		for (int i = 0; i < 400; i++) {
			long simdi = s.computeOnServer(sv -> sv.overworld().getGameTime());
			if (simdi - t0 >= tick) return;
			c.waitTick();
		}
	}

	/** Bot rolleri LoL pozisyonlarından (json "roller"; LoL wiki): Ak Melek üst, Fitil Cini alt, Ağıt Hortlağı orman. */
	private void botRolleri() {
		boolean[] r = s.computeOnServer(sv -> new boolean[] {
				com.kuzencraft.sampiyonlar.mac.Botlar.rolUyar(ChampionRegistry.get("ak_melek"), "orta"),
				com.kuzencraft.sampiyonlar.mac.Botlar.rolUyar(ChampionRegistry.get("ak_melek"), "ust"),
				com.kuzencraft.sampiyonlar.mac.Botlar.rolUyar(ChampionRegistry.get("ak_melek"), "alt"),
				com.kuzencraft.sampiyonlar.mac.Botlar.rolUyar(ChampionRegistry.get("fitil_cini"), "alt"),
				com.kuzencraft.sampiyonlar.mac.Botlar.rolUyar(ChampionRegistry.get("agit_hortlagi"), "orman")});
		kontrol("bot rolleri: Ak Melek ust (orta, alt degil); Fitil Cini alt, Agit Hortlagi orman",
				(r[0] ? 10000 : 0) + (r[1] ? 1000 : 0) + (r[2] ? 100 : 0) + (r[3] ? 10 : 0) + (r[4] ? 1 : 0), !r[0] && r[1] && !r[2] && r[3] && r[4]);
	}

	
}
