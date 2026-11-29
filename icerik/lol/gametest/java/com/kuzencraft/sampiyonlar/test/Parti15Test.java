package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.CifteTabanca;
import com.kuzencraft.sampiyonlar.champion.champions.KorsanKralice;
import com.kuzencraft.sampiyonlar.champion.champions.MinikTopcu;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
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
 * 15. parti: Korsan Kraliçe (Korsan Kraliçe), Minik Topçu (Minik Topçu), Çifte Tabanca (Çifte Tabanca). Hedefler antrenman kuklası
 * (1000 can, 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18
 * kum havuzu (dereceler en üstte, eşya yok: YG 0, bonus SG 0, kritik 0). 1 blok = 56 LoL birimi.
 * SG (18): Korsan Kraliçe 55 + 2,4×17 = 95,8; Minik Topçu 60 + 3,4×17 = 117,8; Çifte Tabanca 60 + 2,9×17 = 109,3.
 */
public class Parti15Test extends TestTabani {
	private static final double KRK_SG = 95.8, MT_SG = 117.8, CT_SG = 109.3;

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

			korsanKralice();
			minikTopcu();
			cifteTabanca();
			ultiDuvari("korsan_kralice", "KRK R");
			ultiDuvari("cifte_tabanca", "CT R");
			minikTopcuMacta();
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti15-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("15. parti testleri başarısız: " + hatalar);
	}

	// --- Korsan Kraliçe ------------------------------------------------------------------------------------------------

	private void korsanKralice() {
		hazirla("korsan_kralice");
		double ad = s.computeOnServer(sv -> st(sv).ad());
		kontrol("KRK: 18. seviye SG 95,8", ad, Math.abs(ad - KRK_SG) < 0.01);
		// Pasif: yeni hedefe ilk vuruş SG + %100 SG; aynı hedefe ikincisi yalnız SG; Salınım beklemesi 2 sn kısalır
		int k = kukla(0, 4);
		s.runOnServer(sv -> durum(sv).sayaclar[1] = 200);
		saldir(k);
		c.waitTicks(5);
		float p1 = kayip(k);
		int wBekleme = s.computeOnServer(sv -> durum(sv).sayaclar[1]);
		saldir(k);
		c.waitTicks(5);
		float p2 = kayip(k) - p1;
		kontrol("KRK pasif: ilk vurus 95,8 + 95,8", p1, Math.abs(p1 - 2 * KRK_SG) < 1);
		kontrol("KRK pasif: ayni hedefe ikinci vurus 95,8", p2, Math.abs(p2 - KRK_SG) < 1);
		kontrol("KRK pasif: Salinim beklemesi 2 sn kisaldi", wBekleme, wBekleme <= 200 - 40 && wBekleme > 140);
		temizle();

		// Q: ilk kukla 120 + 95,8 = 215,8 (+ Aşk Dokunuşu 95,8); arkasındaki kuklaya seker, aynısı
		hazirla("korsan_kralice");
		int q1 = kukla(0, 6), q2 = kukla(0.5, 9), yan = kukla(6, 6);
		yetenek(0);
		c.waitTicks(15);
		float a1 = kayip(q1), a2 = kayip(q2), ay = kayip(yan);
		kontrol("KRK Q: ilk hedef 215,8 + 95,8", a1, Math.abs(a1 - (215.8 + KRK_SG)) < 1);
		kontrol("KRK Q: arkadaki kuklaya sekme 215,8 + 95,8", a2, Math.abs(a2 - (215.8 + KRK_SG)) < 1);
		kontrol("KRK Q: yandaki kukla sekme almaz", ay, ay < 0.5);
		temizle();
		// Q: ilk hedef ölürse sekme %150 kritik: 323,7 + 95,8
		hazirla("korsan_kralice");
		int o1 = kukla(0, 6), o2 = kukla(0.5, 9);
		s.runOnServer(sv -> kuklaVarlik(sv, o1).setHealth(50));
		yetenek(0);
		c.waitTicks(15);
		float ok2 = kayip(o2);
		kontrol("KRK Q: ilk hedef olunce sekme kritik 323,7 + 95,8", ok2, Math.abs(ok2 - (215.8 * 1.5 + KRK_SG)) < 1);
		temizle();

		// W: +%100 saldırı hızı, hemen +100 hareket; hasar alınca biter, 4 sn sonra +50, 7 sn sonra +100
		hazirla("korsan_kralice");
		yetenek(1);
		c.waitTicks(2);
		double[] w = s.computeOnServer(sv -> new double[] {st(sv).bonus("saldiriHizi"), st(sv).bonus("hareketDuz")});
		kontrol("KRK W: +%100 saldiri hizi", w[0], Math.abs(w[0] - 1.0) < 0.001);
		kontrol("KRK W: basinca +100 hareket", w[1], Math.abs(w[1] - 100) < 0.01);
		s.runOnServer(sv -> oyuncu(sv).hurtServer(sv.overworld(), sv.overworld().damageSources().generic(), 1));
		c.waitTicks(2);
		double wHasar = s.computeOnServer(sv -> st(sv).bonus("hareketDuz"));
		s.runOnServer(sv -> KorsanKralice.savasDisi(durum(sv), 4 * 20 + 1, sv.overworld().getGameTime()));
		c.waitTicks(2);
		double w4 = s.computeOnServer(sv -> st(sv).bonus("hareketDuz"));
		s.runOnServer(sv -> KorsanKralice.savasDisi(durum(sv), 7 * 20 + 1, sv.overworld().getGameTime()));
		c.waitTicks(2);
		double w7 = s.computeOnServer(sv -> st(sv).bonus("hareketDuz"));
		kontrol("KRK W: hasar alinca hareket bonusu 0", wHasar, wHasar < 0.01);
		kontrol("KRK W: 4 sn savas disi +50", w4, Math.abs(w4 - 50) < 0.01);
		kontrol("KRK W: 7 sn savas disi +100", w7, Math.abs(w7 - 100) < 0.01);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));

		// E: nişan noktasındaki kukla 2 sn'de toplam 210 büyü ve %40 yavaşlatma
		hazirla("korsan_kralice");
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		int e = kukla(0, 8);
		yetenek(2);
		c.waitTicks(20);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, e)));
		c.waitTicks(30);
		float eK = kayip(e);
		kontrol("KRK E: toplam 210 buyu", eK, Math.abs(eK - 210) < 1);
		kontrol("KRK E: %40 yavaslatma", yavas, Math.abs(yavas - 0.4) < 0.01);
		temizle();

		// R: 18 dalga; dalga başı 40 + %60 SG = 97,48; konideki kukla dalga katı hasar alır, konı dışı 0
		hazirla("korsan_kralice");
		int r = kukla(0, 9), disari = kukla(7, 4);
		yetenek(3);
		c.waitTicks(16);
		float rK = kayip(r);
		boolean suruyor = s.computeOnServer(sv -> KorsanKralice.ultiSuruyor(durum(sv)));
		c.waitTicks(50);
		int dalga = s.computeOnServer(sv -> KorsanKralice.atilanDalga(durum(sv)));
		float rD = kayip(disari);
		double kat = rK / 97.48;
		kontrol("KRK R: kanal suruyor", suruyor ? 1 : 0, suruyor);
		kontrol("KRK R: 18 dalga atildi", dalga, dalga == 18);
		kontrol("KRK R: konideki kukla dalga basi 97,48 (kat)", rK, rK > 97 && Math.abs(kat - Math.round(kat)) < 0.02);
		kontrol("KRK R: koni disindaki kukla 0", rD, rD < 0.5);
		temizle();
		// R kritik: kritik şansı %100 → dalga başı ×1,45 = 141,35
		hazirla("korsan_kralice");
		s.runOnServer(sv -> {
			st(sv).kaliciAyarla("kritik", "test", 1.0);
			EsyaPasifleri.kritikZar = () -> 0.0;
		});
		int rk = kukla(0, 9);
		yetenek(3);
		c.waitTicks(12);
		float rkK = kayip(rk);
		double kat2 = rkK / (97.48 * 1.45);
		kontrol("KRK R: kritik dalga 141,35 (kat)", rkK, rkK > 140 && Math.abs(kat2 - Math.round(kat2)) < 0.02);
		s.runOnServer(sv -> {
			st(sv).kaliciAyarla("kritik", "test", 0);
			EsyaPasifleri.kritikZar = () -> 1.0;
		});
		c.waitTicks(50);
		f5Ekran("krk");
		temizle();
	}

	// --- Minik Topçu ---------------------------------------------------------------------------------------------------

	private void minikTopcu() {
		hazirla("minik_topcu");
		double[] st = s.computeOnServer(sv -> new double[] {st(sv).ad(), st(sv).menzilBlok(),
				OtomatikSaldiri.halkaMenzili(oyuncu(sv), durum(sv))});
		kontrol("MT: 18. seviye SG 117,8", st[0], Math.abs(st[0] - MT_SG) < 0.01);
		kontrol("MT pasif: menzil 717,65 birim", st[1], Math.abs(st[1] - LolVeri.blok(717.65)) < 0.001);
		kontrol("MT pasif: menzil halkasi = menzil + pay", st[2], Math.abs(st[2] - LolVeri.blok(717.65) - OtomatikSaldiri.MENZIL_PAYI) < 0.001);
		// 12 blokta (≈ 672 birim; 550'nin dışı) kukla vurulur
		int uzak = kukla(0, 12.3);
		saldir(uzak);
		c.waitTicks(10);
		float uK = kayip(uzak);
		kontrol("MT pasif: 12 bloktaki kukla vuruldu (117,8)", uK, Math.abs(uK - MT_SG) < 1);
		temizle();

		// Q: +%120 saldırı hızı
		hazirla("minik_topcu");
		yetenek(0);
		c.waitTicks(2);
		double q = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		kontrol("MT Q: +%120 saldiri hizi", q, Math.abs(q - 1.2) < 0.001);

		// W: nişan noktasına sıçrar; inişte 210 büyü + %40 yavaşlatma
		hazirla("minik_topcu");
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		int w = kukla(0, 8);
		yetenek(1);
		c.waitTicks(4);
		float wErken = kayip(w);
		double wTepe = enYuksek(22);
		float wK = kayip(w);
		double[] wd = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w))});
		kontrol("MT W: hazirlikta hasar yok", wErken, wErken < 0.5);
		kontrol("MT W: inis 210 buyu", wK, Math.abs(wK - 210) < 1);
		kontrol("MT W: sicradi (z > 5)", wd[0], wd[0] > 5);
		kontrol("MT W: %40 yavaslatma", wd[1], Math.abs(wd[1] - 0.4) < 0.01);
		// Yay: 8 blokluk sıçramada tepe 8 × 0,25 = 2 blok (düz kayma değil)
		kontrol("MT W: yay cizdi (tepe > 1,2 blok)", wTepe + 60, wTepe > -58.8);
		temizle();

		// W duvar aşar (LoL: konum hedefli atılma araziyi aşar): 2 blok kalın, 6 blok yüksek duvara bakınca duvarın ardına,
		// yay duvarın üstünden geçer
		hazirla("minik_topcu");
		s.runCommand("fill -4 -60 3 4 -55 4 stone");
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(3);
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			mc.gui.hud.getChat().clearMessages(false);
		});
		yetenek(1);
		double duvarTepe = enYuksek(9);
		c.takeScreenshot("parti15-mt-w-yay"); // yayın ortası, duvarın üstü (F5)
		duvarTepe = Math.max(duvarTepe, enYuksek(21));
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		double[] dz = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), oyuncu(sv).getY()});
		kontrol("MT W: duvarin ardina indi (z > 5,3, yerde)", dz[0] + " y " + dz[1], dz[0] > 5.3 && Math.abs(dz[1] + 60) < 0.6);
		kontrol("MT W: yay duvarin ustunden gecti (tepe > -54)", duvarTepe, duvarTepe > -54.2);
		c.takeScreenshot("parti15-mt-w-duvar");
		s.runCommand("fill -4 -60 3 4 -55 4 air");
		c.waitTicks(2);

		// W beklemesi şampiyon katılımıyla sıfırlanır (LoL: "Scoring an enemy champion takedown ... will reset Rocket Jump's
		// cooldown"): kukla şampiyon sayılır, normal vuruşla öldürülür
		hazirla("minik_topcu");
		int olen0 = kukla(0, 6);
		s.runOnServer(sv -> {
			durum(sv).sayaclar[1] = 300;
			kuklaVarlik(sv, olen0).setHealth(50);
		});
		saldir(olen0);
		c.waitTicks(10);
		int[] ol = s.computeOnServer(sv -> new int[] {durum(sv).sayaclar[1], kuklaVarlik(sv, olen0) == null || !kuklaVarlik(sv, olen0).isAlive() ? 1 : 0});
		kontrol("MT W: sampiyon oldurme W beklemesini sifirladi", ol[0] + " oldu=" + ol[1], ol[1] == 1 && ol[0] == 0);
		temizle();

		// E: bomba + 3 vuruş, 4 sn sonra patlar: 160 × 1,75 = 280 + 3 × 117,8
		hazirla("minik_topcu");
		int e = kukla(0, 6);
		yetenek(2);
		c.waitTicks(12);
		int yigin0 = s.computeOnServer(sv -> MinikTopcu.bombaYigini(durum(sv)));
		for (int i = 0; i < 3; i++) {
			saldir(e);
			c.waitTicks(8);
		}
		int yigin3 = s.computeOnServer(sv -> MinikTopcu.bombaYigini(durum(sv)));
		c.waitTicks(60);
		float eK = kayip(e);
		kontrol("MT E: bomba yapisti (0 yigin)", yigin0, yigin0 == 0);
		kontrol("MT E: 3 vurus = 3 yigin", yigin3, yigin3 == 3);
		kontrol("MT E: 4 sn sonra patlama 280 + 3 x 117,8", eK, Math.abs(eK - (280 + 3 * MT_SG)) < 1.5);
		temizle();
		// E: 4. yığında hemen patlar (160 × 2 = 320) ve şampiyonda Roket Zıplayışı beklemesi sıfırlanır
		hazirla("minik_topcu");
		int e4 = kukla(0, 6), yakin = kukla(1.5, 6);
		yetenek(2);
		c.waitTicks(12);
		s.runOnServer(sv -> durum(sv).sayaclar[1] = 300);
		for (int i = 0; i < 4; i++) {
			saldir(e4);
			c.waitTicks(8);
		}
		float e4K = kayip(e4), yK = kayip(yakin);
		int[] e4d = s.computeOnServer(sv -> new int[] {MinikTopcu.bombaYigini(durum(sv)), durum(sv).sayaclar[1]});
		kontrol("MT E: 4 yigin hemen patladi 320 + 4 x 117,8", e4K, Math.abs(e4K - (320 + 4 * MT_SG)) < 1.5);
		kontrol("MT E: yandaki kukla patlamadan 320", yK, Math.abs(yK - 320) < 1);
		kontrol("MT E: bomba bitti", e4d[0], e4d[0] == -1);
		kontrol("MT E: dolu patlama W beklemesini sifirladi", e4d[1], e4d[1] == 0);
		temizle();
		// E: son yığını Patlatıcı Atış koyarsa patlama itme bitene dek ertelenir (LoL: "the detonation will instead be delayed
		// until the end of the knock back"): isabette yalnız R 325, itme bitince + 320
		hazirla("minik_topcu");
		int eR = kukla(0, 6);
		yetenek(2);
		c.waitTicks(12);
		for (int i = 0; i < 3; i++) {
			saldir(eR);
			c.waitTicks(8);
		}
		s.runOnServer(sv -> kuklaVarlik(sv, eR).setHealth(kuklaVarlik(sv, eR).getMaxHealth()));
		yetenek(3);
		int dolu = bekle(30, sv -> MinikTopcu.bombaYigini(durum(sv)) == 4);
		float isabette = kayip(eR);
		c.waitTicks(25);
		float itmeSonu = kayip(eR);
		int eRBomba = s.computeOnServer(sv -> MinikTopcu.bombaYigini(durum(sv)));
		kontrol("MT E+R: son yigin R'den, patlama itme sonuna ertelendi (325 -> 325 + 320)",
				"dolu tick " + dolu + ", isabette " + isabette + ", sonra " + itmeSonu + ", bomba " + eRBomba,
				dolu >= 0 && Math.abs(isabette - 325) < 1 && Math.abs(itmeSonu - 645) < 1.5 && eRBomba == -1);
		temizle();
		// E pasif: normal vuruşla ölen kukla patlar, yanındakine 105 büyü
		hazirla("minik_topcu");
		int olen = kukla(0, 6), komsu = kukla(1.2, 6);
		s.runOnServer(sv -> kuklaVarlik(sv, olen).setHealth(50));
		saldir(olen);
		c.waitTicks(10);
		float kK = kayip(komsu);
		kontrol("MT E pasif: olen kuklanin patlamasi komsuya 105", kK, Math.abs(kK - 105) < 1);
		temizle();

		// R: 325 büyü; hedef ve 200 birimdeki kukla 1000 birim (≈17,9 blok) itilir ve sersemler (0,7 sn)
		hazirla("minik_topcu");
		int r = kukla(0, 6), rYan = kukla(1.5, 6.5);
		yetenek(3);
		c.waitTicks(12);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, r)) && KitleKontrol.sersemMi(kuklaVarlik(sv, rYan)));
		c.waitTicks(16);
		float rK = kayip(r), rYK = kayip(rYan);
		double[] z = s.computeOnServer(sv -> new double[] {kuklaVarlik(sv, r).getZ(), kuklaVarlik(sv, rYan).getZ()});
		kontrol("MT R: hedef 325 buyu", rK, Math.abs(rK - 325) < 1);
		kontrol("MT R: yandaki kukla hasar almaz", rYK, rYK < 0.5);
		kontrol("MT R: ikisi de sersem", sersem ? 1 : 0, sersem);
		kontrol("MT R: hedef ~17,9 blok itildi (z > 20)", z[0], z[0] > 20);
		kontrol("MT R: yandaki de itildi (z > 20)", z[1], z[1] > 20);
		f5Ekran("mt");
		temizle();
	}

	// --- Çifte Tabanca --------------------------------------------------------------------------------------------------

	private void cifteTabanca() {
		hazirla("cifte_tabanca");
		double ad = s.computeOnServer(sv -> st(sv).ad());
		kontrol("CT: 18. seviye SG 109,3", ad, Math.abs(ad - CT_SG) < 0.01);
		// Nöbet: yakındaki düşman şampiyon sersemleyince 2 atış +5 (+%15 SG) = 21,4 büyü
		int n = kukla(0, 5);
		s.runOnServer(sv -> KitleKontrol.sersemlet(kuklaVarlik(sv, n), 20));
		c.waitTicks(2);
		int nobet = s.computeOnServer(sv -> CifteTabanca.nobet(durum(sv)));
		saldir(n);
		c.waitTicks(6);
		float nK = kayip(n);
		kontrol("CT pasif nobet: 2 atis hazir", nobet, nobet == 2);
		kontrol("CT pasif nobet: vurus 109,3 + 21,4", nK, Math.abs(nK - (CT_SG + 5 + 0.15 * CT_SG)) < 1);
		temizle();

		// Q: 0,25 sn hazırlık; yakındaki ve arkasındaki kukla 250 fiziksel; sonra Işık Tetikçisi
		hazirla("cifte_tabanca");
		int q1 = kukla(0, 5), q2 = kukla(0, 13);
		yetenek(0);
		c.waitTicks(3);
		float qErken = kayip(q1);
		c.waitTicks(6);
		float a1 = kayip(q1), a2 = kayip(q2);
		boolean pasif = s.computeOnServer(sv -> CifteTabanca.pasifHazir(oyuncu(sv), durum(sv)));
		kontrol("CT Q: hazirlikta hasar yok", qErken, qErken < 0.5);
		kontrol("CT Q: yakin kukla 250", a1, Math.abs(a1 - 250) < 1);
		kontrol("CT Q: arkadaki kukla 250", a2, Math.abs(a2 - 250) < 1);
		kontrol("CT Q: Isik Tetikcisi hazir", pasif ? 1 : 0, pasif);
		// Pasif: vuruş 109,3 + 0,25 sn sonra ikinci atış %60 = 65,58; her isabet E'yi 2 sn kısaltır (kukla şampiyon)
		s.runOnServer(sv -> durum(sv).sayaclar[2] = 400);
		float once = kayip(q1);
		saldir(q1);
		c.waitTicks(4);
		float ilk = kayip(q1) - once;
		c.waitTicks(10);
		float iki = kayip(q1) - once - ilk;
		int eBekleme = s.computeOnServer(sv -> durum(sv).sayaclar[2]);
		kontrol("CT pasif: ilk atis 109,3", ilk, Math.abs(ilk - CT_SG) < 1);
		kontrol("CT pasif: ikinci atis %60 SG = 65,58", iki, Math.abs(iki - 0.6 * CT_SG) < 1);
		kontrol("CT pasif: E beklemesi 2 x 2 sn kisaldi", eBekleme, eBekleme <= 400 - 80 && eBekleme > 400 - 80 - 20);
		temizle();

		// W: 8 bloktaki kukla 215 büyü + işaret; işaretliye vurunca +80 hareket
		hazirla("cifte_tabanca");
		int w = kukla(0, 8);
		yetenek(1);
		c.waitTicks(16);
		float wK = kayip(w);
		boolean isaret = s.computeOnServer(sv -> CifteTabanca.isaretli(kuklaVarlik(sv, w)));
		saldir(w);
		c.waitTicks(8);
		double hiz = s.computeOnServer(sv -> st(sv).bonus("hareketDuz"));
		kontrol("CT W: 215 buyu", wK, Math.abs(wK - 215) < 1);
		kontrol("CT W: isaretlendi", isaret ? 1 : 0, isaret);
		kontrol("CT W: isaretliye vurunca +80 hareket", hiz, Math.abs(hiz - 80) < 0.01);
		temizle();

		// E: 425 birim (≈7,6 blok) atılma, saldırı zamanlayıcısı sıfırlanır
		hazirla("cifte_tabanca");
		s.runOnServer(sv -> st(sv).sonrakiSaldiri = sv.overworld().getGameTime() + 1000);
		yetenek(2);
		c.waitTicks(14);
		double[] ed = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), st(sv).sonrakiSaldiri});
		// 425 birim = 7,6 blok; gerçek istemcili oyuncu ortak atılma motorunda ~2 blok kayar (ölçüm 9,8)
		kontrol("CT E: ~7,6 blok atildi (+ kayma)", ed[0], ed[0] > 6.5 && ed[0] < 11);
		kontrol("CT E: saldiri zamanlayicisi sifirlandi", ed[1], ed[1] == 0);

		// R: 22 kurşun, her biri 45 + %25 SG = 72,33; tekrar basınca biter; kritik şansı %100 → 44 kurşun
		hazirla("cifte_tabanca");
		int r = kukla(0, 9);
		yetenek(3);
		c.waitTicks(14);
		float rK = kayip(r);
		int toplam = s.computeOnServer(sv -> CifteTabanca.kiyimToplam(durum(sv)));
		double kat = rK / 72.325;
		kontrol("CT R: 22 kursun", toplam, toplam == 22);
		kontrol("CT R: kurşun basi 72,33 (kat)", rK, rK > 72 && Math.abs(kat - Math.round(kat)) < 0.03);
		f5Ekran("ct");
		yetenek(3); // tekrar basış (≥ 0,75 sn)
		c.waitTicks(2);
		boolean bitti = !s.computeOnServer(sv -> CifteTabanca.kiyimSuruyor(durum(sv)));
		int atilan = s.computeOnServer(sv -> CifteTabanca.kiyimAtilan(durum(sv)));
		kontrol("CT R: tekrar basinca bitti", atilan, bitti && atilan < 22);
		temizle();
		hazirla("cifte_tabanca");
		s.runOnServer(sv -> st(sv).kaliciAyarla("kritik", "test", 1.0));
		kukla(0, 9);
		yetenek(3);
		c.waitTicks(2);
		int kritikToplam = s.computeOnServer(sv -> CifteTabanca.kiyimToplam(durum(sv)));
		kontrol("CT R: kritik %100 → 44 kurşun", kritikToplam, kritikToplam == 44);
		s.runOnServer(sv -> st(sv).kaliciAyarla("kritik", "test", 0));
		c.waitTicks(62);
		temizle();
	}

	/** {@code tik} tick boyunca oyuncunun sunucudaki en yüksek ayak y'si (yay ölçümü). */
	private double enYuksek(int tik) {
		double enCok = -1000;
		StringBuilder iz = new StringBuilder();
		for (int i = 0; i < tik; i++) {
			c.waitTick();
			double[] p = s.computeOnServer(sv -> new double[] {oyuncu(sv).getY(), oyuncu(sv).getZ()});
			enCok = Math.max(enCok, p[0]);
			iz.append(String.format(java.util.Locale.ROOT, " (%.1f %.1f)", p[1], p[0] + 60));
		}
		satir("yay izi (z, yerden y):" + iz);
		return enCok;
	}

	/**
	 * Maçta Minik Topçu: Patlayıcı Yük rakip kulede (taş gövdeli: gövde ortası taşın içinde, sisin duvar ışını görmez)
	 * patlayınca kulenin yanındaki rakip birim hasar alır, patlamanın görsel/ses noktası kulenin topçuya bakan yüzünde ve
	 * görülür (eskiden gövde ortasındaydı: ses sise takılıyor, efekt havada asılıydı); maçta şampiyon öldürme W'yi sıfırlar.
	 */
	private void minikTopcuMacta() {
		com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = true;
		com.kuzencraft.sampiyonlar.mac.Dukkan.pasifAltinKapali = true;
		s.runOnServer(sv -> {
			com.kuzencraft.sampiyonlar.mac.VadiNoktalari n = new com.kuzencraft.sampiyonlar.mac.VadiNoktalari();
			n.mavi = new com.kuzencraft.sampiyonlar.mac.VadiNoktalari.Us(0.5, -60, -100.5, 0);
			n.kirmizi = new com.kuzencraft.sampiyonlar.mac.VadiNoktalari.Us(60.5, -60, 100.5, 180);
			com.kuzencraft.sampiyonlar.mac.VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("execute as @p run vadi katil mavi");
		s.computeOnServer(com.kuzencraft.sampiyonlar.mac.Mac::baslat);
		c.waitTicks(5);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "minik_topcu"));
		c.waitTicks(70);
		kontrol("MT macta: mac basladi", com.kuzencraft.sampiyonlar.mac.Mac.asama(), com.kuzencraft.sampiyonlar.mac.Mac.asama() == com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN);
		s.runCommand("effect give @a minecraft:resistance infinite 255 true");
		s.runCommand("tp @p 0.5 -60 0.5 0 -8");
		// Rakip dış kule (0.5, 14.5; 7 blok geniş, 9 yüksek) ve gövdesi: 4×4 taş sütun
		s.runCommand("fill -1 -60 13 2 -52 16 stone");
		int kule = s.computeOnServer(sv -> {
			st(sv).kumHavuzu();
			st(sv).mana = st(sv).maxMana();
			com.kuzencraft.sampiyonlar.mac.VadiNoktalari n = com.kuzencraft.sampiyonlar.mac.VadiNoktalari.get(sv);
			n.yapilar = new ArrayList<>(List.of(new com.kuzencraft.sampiyonlar.mac.VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", 0.5, 14.5)));
			com.kuzencraft.sampiyonlar.mac.VadiNoktalari.kaydet(sv, n);
			com.kuzencraft.sampiyonlar.mac.Yapilar.kur(sv);
			return com.kuzencraft.sampiyonlar.mac.Yapilar.hepsi().getFirst().getId();
		});
		int yan = kukla(4, 10); // kulenin dibinde, kule merkezine ~5,7 blok (kulede patlama yarıçapı 600 ≈ 10,7 blok)
		c.waitTicks(10);
		double[] gorus = s.computeOnServer(sv -> {
			LivingEntity k = (LivingEntity) sv.overworld().getEntity(kule);
			net.minecraft.world.phys.Vec3 orta = k.getBoundingBox().getCenter();
			net.minecraft.world.phys.Vec3 nokta = com.kuzencraft.sampiyonlar.champion.Hedefleme.carpmaNoktasi(k, oyuncu(sv).position());
			return new double[] {com.kuzencraft.sampiyonlar.mac.Sis.noktaGoruyor(Takimlar.MAVI, sv.overworld(), orta) ? 1 : 0,
					com.kuzencraft.sampiyonlar.mac.Sis.izleyenAlir(oyuncu(sv), nokta) ? 1 : 0, nokta.y, nokta.z};
		});
		kontrol("MT E kule: govde ortasi tasin icinde sisli, carpma noktasi (kulenin yuzu, yerde) gorulur",
				"orta=" + gorus[0] + " yuz=" + gorus[1] + " y=" + gorus[2] + " z=" + gorus[3],
				gorus[0] == 0 && gorus[1] == 1 && gorus[2] < -58.5 && gorus[3] < 11.5);
		yetenek(2);
		c.waitTicks(15);
		int yigin = s.computeOnServer(sv -> MinikTopcu.bombaYigini(durum(sv)));
		kontrol("MT E kule: bomba kuleye yapisti", yigin, yigin == 0);
		c.takeScreenshot("parti15-mt-e-kule");
		c.waitTicks(80);
		float yK = kayip(yan);
		int bitti = s.computeOnServer(sv -> MinikTopcu.bombaYigini(durum(sv)));
		kontrol("MT E kule: patlama kulenin dibindeki rakibe 160 (kulede 600 yaricap)", yK + " bomba=" + bitti, bitti == -1 && yK > 150 && yK < 170);

		// Maçta şampiyon öldürme W beklemesini sıfırlar
		int olen = kukla(-3, 5);
		s.runOnServer(sv -> {
			durum(sv).sayaclar[1] = 300;
			kuklaVarlik(sv, olen).setHealth(50);
		});
		saldir(olen);
		c.waitTicks(10);
		int wb = s.computeOnServer(sv -> durum(sv).sayaclar[1]);
		kontrol("MT macta: sampiyon oldurme W beklemesini sifirladi", wb, wb == 0);

		s.runOnServer(com.kuzencraft.sampiyonlar.mac.Mac::iptal);
		c.waitTicks(5);
		s.runOnServer(sv -> {
			com.kuzencraft.sampiyonlar.mac.Yapilar.sifirla();
			com.kuzencraft.sampiyonlar.mac.VadiNoktalari n = com.kuzencraft.sampiyonlar.mac.VadiNoktalari.get(sv);
			n.yapilar = new ArrayList<>();
			com.kuzencraft.sampiyonlar.mac.VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("fill -1 -60 13 2 -52 16 air");
		s.runCommand("effect clear @a");
		temizle();
		com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = false;
		com.kuzencraft.sampiyonlar.mac.Dukkan.pasifAltinKapali = false;
		s.runCommand("execute as @p run vadi ayril");
		c.waitTicks(5);
	}

	/** Rüzgar duvarı: ulti kurşunları araya konan düşman duvarında durur (KuklaTest kalıbına uymayan uzun kanallar). */
	private void ultiDuvari(String sampiyon, String ad) {
		hazirla(sampiyon);
		int k = kukla(0, 9);
		s.runOnServer(sv -> {
			ServerPlayer rakip = net.fabricmc.fabric.api.entity.FakePlayer.get(sv.overworld());
			sv.getScoreboard().addPlayerToTeam(rakip.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), Takimlar.KIRMIZI));
			com.kuzencraft.sampiyonlar.champion.champions.RuzgarKilici.testDuvari(rakip, new net.minecraft.world.phys.Vec3(0.5, -60, 4.5),
					new net.minecraft.world.phys.Vec3(0, 0, 1), 200);
		});
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(70);
		float kK = kayip(k);
		kontrol(ad + ": ruzgar duvari butun kursunlari durdurdu", kK, kK < 0.5);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.champions.RuzgarKilici.testDuvarlariTemizle());
		temizle();
	}

	
}
