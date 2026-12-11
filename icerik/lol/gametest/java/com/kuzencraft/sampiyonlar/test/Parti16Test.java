package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.BuharGolemi;
import com.kuzencraft.sampiyonlar.champion.champions.NehirOburu;
import com.kuzencraft.sampiyonlar.champion.Kamuflaj;
import com.kuzencraft.sampiyonlar.champion.champions.SisNisancisi;
import com.kuzencraft.sampiyonlar.champion.champions.DemirBoynuz;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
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
 * 16. parti: Buhar Golemi (Blitzcrank), Demir Boynuz (Alistar), Sis Nişancısı (Senna), Nehir Oburu (Tahm Kench). Hedefler
 * antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z)
 * bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok: YG 0, bonus SG 0, kritik 0). 1 blok = 56 LoL birimi.
 * Buhar Golemi (18): SG 62 + 3,5 × 17 = 121,5; mana 267 + 40 × 17 = 947; can 600 + 109 × 17 = 2453.
 * Demir Boynuz (18): SG 62 + 3,75 × 17 = 125,75; can 685 + 120 × 17 = 2725.
 * Sis Nişancısı (18): SG 50 (artış 0), menzil 600 (10,7 blok).
 * Nehir Oburu (18): SG 56 + 3,2 × 17 = 110,4; can 640 + 103 × 17 = 2391; pasif 60 (bonus can 0).
 */
public class Parti16Test extends TestTabani {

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

			com.kuzencraft.sampiyonlar.champion.champions.SisNisancisi.zar = () -> 0; // hayalet hep çıksın
			buharGolemi();
			demirBoynuz();
			sisNisancisi();
			nehirOburu();
			// PARTI16-CAGRI

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti16-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("16. parti testleri başarısız: " + hatalar);
	}

	// --- Buhar Golemi ------------------------------------------------------------------------------------------------

	private void buharGolemi() {
		hazirla("buhar_golemi");
		double[] st0 = s.computeOnServer(sv -> new double[] {st(sv).ad(), st(sv).maxMana()});
		kontrol("BG: 18. seviye SG 121,5 / mana 947", st0[0] * 1000 + st0[1], Math.abs(st0[0] - 121.5) < 0.01 && Math.abs(st0[1] - 947) < 0.01);

		// Q: 10 bloktaki kukla 310 büyü, Golem'in önüne çekilir, sersemler
		int q = kukla(0, 10);
		yetenek(0);
		boolean sersem = false;
		for (int i = 0; i < 20 && !sersem; i++) {
			c.waitTicks(1);
			sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, q)));
		}
		c.waitTicks(12);
		float q1 = kayip(q);
		double qz = s.computeOnServer(sv -> kuklaVarlik(sv, q).getZ() - oyuncu(sv).getZ());
		kontrol("BG Q: 310 buyu", q1, Math.abs(q1 - 310) < 1);
		kontrol("BG Q: sersemledi", sersem ? 1 : 0, sersem);
		kontrol("BG Q: kukla one cekildi (< 3 blok)", qz, qz < 3 && qz > 0);
		f5Ekran("bg-q-cekis");
		temizle();

		// E: sonraki vuruş 121,5 + 121,5 = 243 ve havaya kaldırma; işaretler R pasifinden (R beklemede değil) → 1 sn sonra
		// 150 + %2 × 947 = 168,94; iki vuruş = iki işaret (1 sn arayla)
		hazirla("buhar_golemi");
		int e = kukla(0, 1.8);
		yetenek(2);
		c.waitTicks(2);
		saldir(e);
		c.waitTicks(3);
		float e1 = kayip(e);
		boolean havada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, e)));
		int isaret1 = s.computeOnServer(sv -> BuharGolemi.isaretSayisi(durum(sv), kuklaVarlik(sv, e)));
		saldir(e);
		c.waitTicks(3);
		float e2 = kayip(e) - e1;
		kontrol("BG E: guclu vurus 243", e1, Math.abs(e1 - 243) < 1);
		kontrol("BG E: havaya kalkti", havada ? 1 : 0, havada);
		kontrol("BG E: ikinci vurus normal 121,5", e2, Math.abs(e2 - 121.5) < 1);
		c.waitTicks(17);
		float r1 = kayip(e) - e1 - e2;
		c.waitTicks(20);
		float r2 = kayip(e) - e1 - e2 - r1;
		kontrol("BG R pasif: vurus isaret koydu", isaret1, isaret1 == 1);
		kontrol("BG R pasif: 1 sn sonra 168,94", r1, Math.abs(r1 - 168.94) < 1);
		kontrol("BG R pasif: ikinci isaret 1 sn sonra 168,94", r2, Math.abs(r2 - 168.94) < 1);
		temizle();

		// R: 8 bloktaki kalkanlı kukla: kalkan kırılır, 525 büyü, susturma; 12 bloktaki (600 birim = 10,7) dışarıda
		hazirla("buhar_golemi");
		int r = kukla(0, 8), uzak = kukla(0, 12);
		s.runOnServer(sv -> Destek.kalkan(kuklaVarlik(sv, r), 300, 200));
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(2);
		float rk = kayip(r), ru = kayip(uzak);
		double[] rd = s.computeOnServer(sv -> new double[] {kuklaVarlik(sv, r).getAbsorptionAmount(),
				KitleKontrol.susturulduMu(kuklaVarlik(sv, r)) ? 1 : 0});
		kontrol("BG R: kalkan kirildi, 525 cana gitti", rk, Math.abs(rk - 525) < 1 && rd[0] < 0.01);
		kontrol("BG R: susturuldu", rd[1], rd[1] == 1);
		kontrol("BG R: alan disindaki kukla 0", ru, ru < 0.5);
		f5Ekran("bg-r-alan");
		// R beklemedeyken vuruş işaret koymaz
		s.runOnServer(Kukla::temizle);
		int yakin = kukla(0, 1.8);
		saldir(yakin);
		c.waitTicks(2);
		int isaretYok = s.computeOnServer(sv -> BuharGolemi.isaretSayisi(durum(sv), kuklaVarlik(sv, yakin)));
		kontrol("BG R beklemede: vurus isaret koymaz", isaretYok, isaretYok == 0);
		temizle();

		// W: %70 SH, %80 hız 2,9 sn'de %10'a iner; 5 sn sonra kendine %30 yavaşlatma
		hazirla("buhar_golemi");
		yetenek(1);
		c.waitTicks(2);
		double[] w0 = s.computeOnServer(sv -> new double[] {st(sv).bonus("saldiriHizi"), st(sv).bonus("hareket")});
		c.waitTicks(60);
		double w1 = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		c.waitTicks(42);
		double[] w2 = s.computeOnServer(sv -> new double[] {st(sv).bonus("saldiriHizi"), KitleKontrol.yavaslamaOrani(oyuncu(sv))});
		kontrol("BG W: %70 bonus SH", w0[0], Math.abs(w0[0] - 0.7) < 0.001);
		kontrol("BG W: baslangic hizi ~%80", w0[1], w0[1] > 0.75 && w0[1] <= 0.8);
		kontrol("BG W: 3 sn sonra %10", w1, Math.abs(w1 - 0.1) < 0.001);
		kontrol("BG W: bitince SH gitti, %30 yavas", w2[0] * 10 + w2[1], w2[0] < 0.001 && Math.abs(w2[1] - 0.3) < 0.001);
		temizle();

		// Pasif: can %35'teyken 200 gerçek hasar (%30'un altına indirecek) → önce %35 × 947 = 331,45 kalkan; can değişmez
		hazirla("buhar_golemi");
		double[] p = s.computeOnServer(sv -> {
			ServerPlayer o = oyuncu(sv);
			BuharGolemi.bariyerSifirla(durum(sv));
			o.setHealth(o.getMaxHealth() * 0.35F);
			float once = o.getHealth();
			ServerPlayer rakip = net.fabricmc.fabric.api.entity.FakePlayer.get(sv.overworld());
			Hasar.yetenek(rakip, o, 200, Hasar.Tur.GERCEK);
			return new double[] {once - o.getHealth(), o.getAbsorptionAmount(), BuharGolemi.bariyerHazir(durum(sv)) - sv.overworld().getGameTime()};
		});
		kontrol("BG pasif: can azalmadi (kalkan emdi)", p[0], Math.abs(p[0]) < 0.5);
		kontrol("BG pasif: kalan kalkan 331,45 - 200 = 131,45", p[1], Math.abs(p[1] - 131.45) < 0.5);
		kontrol("BG pasif: 90 sn bekleme", p[2], p[2] > 1790 && p[2] <= 1800);
		// Beklemedeyken ikinci kez tetiklenmez
		double p2 = s.computeOnServer(sv -> {
			ServerPlayer o = oyuncu(sv);
			o.setAbsorptionAmount(0);
			o.setHealth(o.getMaxHealth() * 0.35F);
			float once = o.getHealth();
			Hasar.yetenek(net.fabricmc.fabric.api.entity.FakePlayer.get(sv.overworld()), o, 200, Hasar.Tur.GERCEK);
			return once - o.getHealth();
		});
		kontrol("BG pasif: beklemede kalkan yok, 200 cana gitti", p2, Math.abs(p2 - 200) < 0.5);
		temizle();
	}

	// --- Demir Boynuz ------------------------------------------------------------------------------------------------

	private void demirBoynuz() {
		// Q: 3 bloktaki kukla 220 büyü, havada + sersem; 9 bloktaki (375 birim = 6,7) 0; şampiyon kukla 1 yük
		hazirla("demir_boynuz");
		int q = kukla(0, 3), qUzak = kukla(0, 9);
		yetenek(0);
		c.waitTicks(2);
		float q1 = kayip(q), qu = kayip(qUzak);
		boolean[] qd = s.computeOnServer(sv -> new boolean[] {KitleKontrol.havadaMi(kuklaVarlik(sv, q)), KitleKontrol.sersemMi(kuklaVarlik(sv, q))});
		int yuk = s.computeOnServer(sv -> DemirBoynuz.yuk(durum(sv)));
		kontrol("DB Q: yakin kukla 220", q1, Math.abs(q1 - 220) < 1);
		kontrol("DB Q: havada ve sersem", qd[0] && qd[1] ? 1 : 0, qd[0] && qd[1]);
		kontrol("DB Q: uzak kukla 0", qu, qu < 0.5);
		kontrol("DB pasif: sersemletilen sampiyon 1 yuk", yuk, yuk == 1);
		f5Ekran("db-q-ezme");
		temizle();

		// W: 8 bloktaki kuklaya atılır: 275 büyü, ~12,5 blok geri savrulur, sersem
		hazirla("demir_boynuz");
		int w = kukla(0, 8);
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		double wz0 = s.computeOnServer(sv -> kuklaVarlik(sv, w).getZ());
		yetenek(1);
		boolean wSersem = false;
		for (int i = 0; i < 25 && !wSersem; i++) {
			c.waitTicks(1);
			wSersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, w)));
		}
		c.waitTicks(16);
		float w1 = kayip(w);
		double wz = s.computeOnServer(sv -> kuklaVarlik(sv, w).getZ()) - wz0;
		kontrol("DB W: 275 buyu", w1, Math.abs(w1 - 275) < 1);
		kontrol("DB W: sersemledi", wSersem ? 1 : 0, wSersem);
		kontrol("DB W: ~12,5 blok geri savruldu", wz, wz > 9 && wz < 14);
		temizle();

		// W + Q: atılırken Q basılır; varışta 220 + 275 = 495, savrulma 200 birim (~3,6 blok)
		hazirla("demir_boynuz");
		int wq = kukla(0, 8);
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		double wqz0 = s.computeOnServer(sv -> kuklaVarlik(sv, wq).getZ());
		yetenek(1);
		c.waitTicks(1);
		yetenek(0);
		c.waitTicks(30);
		float wq1 = kayip(wq);
		double wqz = s.computeOnServer(sv -> kuklaVarlik(sv, wq).getZ()) - wqz0;
		kontrol("DB W+Q: varista 495", wq1, Math.abs(wq1 - 495) < 1);
		kontrol("DB W+Q: kisa savrulma (~3,6 blok)", wqz, wqz > 2 && wqz < 5.5);
		temizle();

		// E: 2 bloktaki kukla 10 ezişte 200 büyü, 5 yük → sonraki vuruş 125,75 + 275 ve sersem
		hazirla("demir_boynuz");
		int e = kukla(0, 1.8);
		yetenek(2);
		c.waitTicks(104);
		float e1 = kayip(e);
		boolean[] eg = s.computeOnServer(sv -> new boolean[] {DemirBoynuz.cignemeYuku(durum(sv)) == 5,
				DemirBoynuz.guclu(durum(sv), sv.overworld().getGameTime())});
		saldir(e);
		c.waitTicks(3);
		float e2 = kayip(e) - e1;
		boolean eSersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, e)));
		kontrol("DB E: 10 ezis 200 buyu", e1, Math.abs(e1 - 200) < 1);
		kontrol("DB E: 5 yuk, guclu vurus hazir", eg[0] && eg[1] ? 1 : 0, eg[0] && eg[1]);
		kontrol("DB E: guclu vurus 400,75 ve sersem", e2, Math.abs(e2 - 400.75) < 1 && eSersem);
		temizle();

		// R: yavaşlatma temizlenir; 100 fiziksel hasar zırh + %75 azalır, gerçek hasar tam (100)
		hazirla("demir_boynuz");
		s.runOnServer(sv -> KitleKontrol.yavaslat(oyuncu(sv), 200, 0.5));
		yetenek(3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer o = oyuncu(sv);
			double yavas = KitleKontrol.yavaslamaOrani(o);
			var f = net.fabricmc.fabric.api.entity.FakePlayer.get(sv.overworld());
			float once = o.getHealth();
			Hasar.yetenek(f, o, 100, Hasar.Tur.FIZIKSEL);
			double fizikselKayip = once - o.getHealth();
			double beklenen = Hasar.azalt(100, st(sv).zirh()) * 0.25;
			double gercek = Hasar.sonMiktar(f, o, 100, Hasar.Tur.GERCEK);
			return new double[] {yavas, fizikselKayip, beklenen, gercek};
		});
		kontrol("DB R: yavaslatma temizlendi", r[0], r[0] == 0);
		kontrol("DB R: 100 fiziksel hasar %75 azaldi, gercek 100 kaldi", r[1], Math.abs(r[1] - r[2]) < 0.5 && Math.abs(r[3] - 100) < 0.01);
		f5Ekran("db-r-irade");
		temizle();

		// Pasif: 6 yükteyken Q bir şampiyona değer → kükreme: kendine %5 × 2725 = 136,25, dost kuklaya %7 × 1000 = 70
		hazirla("demir_boynuz");
		int pq = kukla(0, 3), dost = dostKukla(3, 0);
		s.runOnServer(sv -> {
			oyuncu(sv).setHealth(1000);
			LivingEntity d = kuklaVarlik(sv, dost);
			d.setHealth(500);
			DemirBoynuz.yukAyarla(durum(sv), 6);
		});
		yetenek(0);
		c.waitTicks(2);
		double[] pk = s.computeOnServer(sv -> new double[] {oyuncu(sv).getHealth() - 1000, kuklaVarlik(sv, dost).getHealth() - 500,
				DemirBoynuz.yuk(durum(sv))});
		kontrol("DB pasif: kukreme kendine 136,25 (+ can yenilenmesi)", pk[0], pk[0] >= 135.5 && pk[0] < 140);
		kontrol("DB pasif: dost kuklaya 70", pk[1], Math.abs(pk[1] - 70) < 1);
		kontrol("DB pasif: yuk sifirlandi", pk[2], pk[2] == 0);
		temizle();
	}

	// --- Sis Nişancısı -----------------------------------------------------------------------------------------------

	private void sisNisancisi() {
		// Q: 0,4 sn sonra ışın; yoldaki dost kukla 120 şifa, düşman kukla 130 fiziksel + %15 yavaş + işaret; kendine 120 şifa
		hazirla("sis_nisancisi");
		int qd = kukla(0, 6), dost = dostKukla(0, 3);
		s.runOnServer(sv -> {
			SisNisancisi.sisAyarla(durum(sv), 0);
			oyuncu(sv).setHealth(1000);
			kuklaVarlik(sv, dost).setHealth(500);
		});
		yetenek(0);
		c.waitTicks(5);
		float qErken = kayip(qd);
		c.waitTicks(6);
		float q1 = kayip(qd);
		double[] qs = s.computeOnServer(sv -> new double[] {oyuncu(sv).getHealth() - 1000, kuklaVarlik(sv, dost).getHealth() - 500,
				KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, qd)), SisNisancisi.isaretli(durum(sv), kuklaVarlik(sv, qd), sv.overworld().getGameTime()) ? 1 : 0});
		kontrol("SN Q: hazirlikta hasar yok", qErken, qErken < 0.5);
		kontrol("SN Q: dusman 130 fiziksel", q1, Math.abs(q1 - 130) < 1);
		kontrol("SN Q: kendine 120 sifa (+ can yenilenmesi)", qs[0], qs[0] >= 119 && qs[0] < 124);
		kontrol("SN Q: dost kuklaya 120 sifa", qs[1], Math.abs(qs[1] - 120) < 1);
		kontrol("SN Q: %15 yavas, isaretli", qs[2], Math.abs(qs[2] - 0.15) < 0.001 && qs[3] == 1);
		f5Ekran("sn-q-isin");
		// Vuruş işareti tüketir: 50 + 10 (Kalıntı Topu) + mevcut canın onda biri (1000 - 130 - 60 = 810 → 81) = 141; 1 Sis;
		// Q beklemesi 1 sn azalır
		int qOnce = s.computeOnServer(sv -> durum(sv).sayaclar[0]);
		saldir(qd);
		c.waitTicks(12);
		float a1 = kayip(qd) - q1;
		int[] as = s.computeOnServer(sv -> new int[] {SisNisancisi.sis(durum(sv)), durum(sv).sayaclar[0]});
		double ad = s.computeOnServer(sv -> st(sv).ad());
		kontrol("SN pasif: isareti tuketen vurus 141", a1, Math.abs(a1 - 141) < 1.5);
		kontrol("SN pasif: 1 Sis, SG 50,75", as[0] + ad / 1000, as[0] == 1 && Math.abs(ad - 50.75) < 0.01);
		kontrol("SN pasif: vurus Q beklemesini 1 sn azaltti", qOnce - as[1], qOnce - as[1] >= 30 && qOnce - as[1] <= 34);
		temizle();

		// Sis 20: +15 SG, +20 menzil, +%10 kritik
		hazirla("sis_nisancisi");
		s.runOnServer(sv -> SisNisancisi.sisAyarla(durum(sv), 20));
		double[] sis20 = s.computeOnServer(sv -> new double[] {st(sv).ad(), st(sv).bonus("menzil"), st(sv).bonus("kritik")});
		kontrol("SN Sis 20: SG 65, +20 menzil, +%10 kritik", sis20[0], Math.abs(sis20[0] - 65) < 0.01 && Math.abs(sis20[1] - 20) < 0.01
				&& Math.abs(sis20[2] - 0.1) < 0.001);
		// Ölen düşman şampiyondan hayalet çıkar; üstünden geçince toplanır
		int olen = kukla(3, 4);
		s.runOnServer(sv -> {
			SisNisancisi.sisAyarla(durum(sv), 0);
			Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, olen), 5000, Hasar.Tur.GERCEK);
		});
		c.waitTicks(2);
		int ruh = s.computeOnServer(sv -> SisNisancisi.ruhSayisi(durum(sv)));
		f5Ekran("sn-ruh");
		s.runCommand("tp @p 3.5 -60 4.5 0 0");
		c.waitTicks(3);
		int[] topla = s.computeOnServer(sv -> new int[] {SisNisancisi.ruhSayisi(durum(sv)), SisNisancisi.sis(durum(sv))});
		kontrol("SN pasif: olen sampiyondan 1 hayalet", ruh, ruh == 1);
		kontrol("SN pasif: hayalet toplandi, 1 Sis", topla[1], topla[0] == 0 && topla[1] == 1);
		temizle();

		// W: 8 bloktaki kukla 230 fiziksel; 1 sn sonra o ve 2 blok yanındaki köklenir
		hazirla("sis_nisancisi");
		int w1 = kukla(0, 8), w2 = kukla(2, 8);
		yetenek(1);
		c.waitTicks(10);
		float wk = kayip(w1), wk2 = kayip(w2);
		boolean erkenKok = s.computeOnServer(sv -> KitleKontrol.kokluMu(kuklaVarlik(sv, w1)));
		c.waitTicks(20);
		boolean[] kok = s.computeOnServer(sv -> new boolean[] {KitleKontrol.kokluMu(kuklaVarlik(sv, w1)), KitleKontrol.kokluMu(kuklaVarlik(sv, w2))});
		kontrol("SN W: ilk kukla 230, yandaki 0", wk + wk2 / 1000, Math.abs(wk - 230) < 1 && wk2 < 0.5);
		kontrol("SN W: 1 sn dolmadan kok yok", erkenKok ? 1 : 0, !erkenKok);
		kontrol("SN W: ikisi de koklendi", kok[0] && kok[1] ? 1 : 0, kok[0] && kok[1]);
		temizle();

		// E: 1 sn sonra kamuflaj (rakip 15 blokta), %20 hız; yakındaki dost kukla da kamufle; rakip 3 bloğa gelince açığa çıkar
		hazirla("sis_nisancisi");
		int uzakRakip = kukla(0, 15), eDost = dostKukla(3, 0);
		yetenek(2);
		c.waitTicks(10);
		boolean eErken = s.computeOnServer(sv -> Kamuflaj.aktif(oyuncu(sv)));
		c.waitTicks(14);
		double[] e1 = s.computeOnServer(sv -> new double[] {Kamuflaj.gizliMi(oyuncu(sv)) ? 1 : 0, Kamuflaj.aktif(kuklaVarlik(sv, eDost)) ? 1 : 0,
				st(sv).bonus("hareket")});
		kontrol("SN E: hazirlikta kamuflaj yok", eErken ? 1 : 0, !eErken);
		kontrol("SN E: kamufle ve gizli", e1[0], e1[0] == 1);
		kontrol("SN E: dost kukla da kamufle", e1[1], e1[1] == 1);
		kontrol("SN E: %20 hiz", e1[2], Math.abs(e1[2] - 0.2) < 0.001);
		f5Ekran("sn-e-sis");
		s.runOnServer(sv -> kuklaVarlik(sv, uzakRakip).teleportTo(0.5, -60, 3.5));
		c.waitTicks(3);
		double[] e2 = s.computeOnServer(sv -> new double[] {Kamuflaj.gizliMi(oyuncu(sv)) ? 1 : 0, Kamuflaj.aktif(oyuncu(sv)) ? 1 : 0});
		kontrol("SN E: yakin rakip aciga cikardi (kamuflaj suruyor)", e2[0] * 10 + e2[1], e2[0] == 0 && e2[1] == 1);
		s.runOnServer(sv -> kuklaVarlik(sv, uzakRakip).teleportTo(0.5, -60, 20.5));
		c.waitTicks(3);
		boolean yeniden = s.computeOnServer(sv -> Kamuflaj.gizliMi(oyuncu(sv)));
		kontrol("SN E: rakip uzaklasinca yeniden gizli", yeniden ? 1 : 0, yeniden);
		s.runOnServer(sv -> kuklaVarlik(sv, uzakRakip).teleportTo(0.5, -60, 8.5));
		c.waitTicks(1);
		saldir(uzakRakip);
		c.waitTicks(12);
		boolean bozuldu = s.computeOnServer(sv -> !Kamuflaj.gizliMi(oyuncu(sv)) && Kamuflaj.aktif(oyuncu(sv)));
		kontrol("SN E: saldirinca acikta", bozuldu ? 1 : 0, bozuldu);
		temizle();

		// R: 1 sn sonra; 30 bloktaki düşman 550 fiziksel; 20 blok önde 10 blok yandaki dost kukla ve kendine 200 kalkan
		hazirla("sis_nisancisi");
		int r = kukla(0, 30), rDost = dostKukla(10, 20);
		s.runOnServer(sv -> SisNisancisi.sisAyarla(durum(sv), 0));
		yetenek(3);
		c.waitTicks(10);
		float rErken = kayip(r);
		c.waitTicks(16);
		float rk = kayip(r);
		double[] rs = s.computeOnServer(sv -> new double[] {Destek.kalkanKalan(oyuncu(sv), "sn_r"), Destek.kalkanKalan(kuklaVarlik(sv, rDost), "sn_r")});
		kontrol("SN R: hazirlikta hasar yok", rErken, rErken < 0.5);
		kontrol("SN R: 30 bloktaki dusman 550", rk, Math.abs(rk - 550) < 1);
		kontrol("SN R: kendine 200 kalkan", rs[0], Math.abs(rs[0] - 200) < 0.5);
		kontrol("SN R: yandaki dost kuklaya 200 kalkan", rs[1], Math.abs(rs[1] - 200) < 0.5);
		f5Ekran("sn-r-isin");
		temizle();
	}

	// --- Nehir Oburu -------------------------------------------------------------------------------------------------

	private void nehirOburu() {
		// Pasif: vuruş 110,4 + 60 = 170,4 ve 1 yük
		hazirla("nehir_oburu");
		int k = kukla(0, 1.8);
		saldir(k);
		c.waitTicks(3);
		float p1 = kayip(k);
		int y1 = s.computeOnServer(sv -> NehirOburu.yigin(durum(sv), kuklaVarlik(sv, k)));
		kontrol("NO pasif: vurus 170,4", p1, Math.abs(p1 - 170.4) < 1);
		kontrol("NO pasif: 1 yuk", y1, y1 == 1);
		temizle();

		// Q: 8 bloktaki kukla 255 + 60 = 315, %50 yavaş, 1 yük; eksik canı 1000 olan Obur 50 + 70 = 120 iyileşir
		hazirla("nehir_oburu");
		int q = kukla(0, 8);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() - 1000));
		yetenek(0);
		c.waitTicks(6);
		float q1 = kayip(q);
		double[] qd = s.computeOnServer(sv -> new double[] {KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, q)),
				NehirOburu.yigin(durum(sv), kuklaVarlik(sv, q)), oyuncu(sv).getHealth() - (oyuncu(sv).getMaxHealth() - 1000)});
		kontrol("NO Q: 315 buyu", q1, Math.abs(q1 - 315) < 1);
		kontrol("NO Q: %50 yavas, 1 yuk", qd[0] * 10 + qd[1], Math.abs(qd[0] - 0.5) < 0.001 && qd[1] == 1);
		kontrol("NO Q: 120 iyilesme (+ yenilenme)", qd[2], qd[2] >= 119 && qd[2] < 123);
		// 3 yüklü kuklaya Q: sersemletir, yükler tükenir
		s.runOnServer(sv -> {
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			NehirOburu.yiginAyarla(durum(sv), kuklaVarlik(sv, q), 3);
			KitleKontrol.arindir(kuklaVarlik(sv, q));
		});
		yetenek(0);
		c.waitTicks(6);
		double[] q3 = s.computeOnServer(sv -> new double[] {KitleKontrol.sersemMi(kuklaVarlik(sv, q)) ? 1 : 0, NehirOburu.yigin(durum(sv), kuklaVarlik(sv, q))});
		kontrol("NO Q: 3 yukte sersem, yukler tukendi", q3[0] * 10 + q3[1], q3[0] == 1 && q3[1] == 0);
		f5Ekran("no-q-dil");
		temizle();

		// W: 1,35 sn kanal, sonra 10 bloktaki kuklanın yanına dalış: 240 büyü, havada; şampiyona değdi: beklemenin yarısı iade
		hazirla("nehir_oburu");
		int w = kukla(0, 10);
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		yetenek(1);
		c.waitTicks(20);
		float wErken = kayip(w);
		c.waitTicks(10);
		float w1 = kayip(w);
		double[] wd = s.computeOnServer(sv -> new double[] {KitleKontrol.havadaMi(kuklaVarlik(sv, w)) ? 1 : 0,
				Math.hypot(oyuncu(sv).getX() - kuklaVarlik(sv, w).getX(), oyuncu(sv).getZ() - kuklaVarlik(sv, w).getZ()), durum(sv).sayaclar[1], durum(sv).maksSayaclar[1]});
		kontrol("NO W: kanalda hasar yok", wErken, wErken < 0.5);
		kontrol("NO W: 240 buyu, havada", w1, Math.abs(w1 - 240) < 1 && wd[0] == 1);
		kontrol("NO W: kuklanin yanina daldi (yatay)", wd[1], wd[1] < 2.5);
		kontrol("NO W: bekleme yariya indi", wd[2], wd[2] < wd[3] * 0.5 && wd[2] > wd[3] * 0.5 - 40);
		f5Ekran("no-w-dalis");
		temizle();

		// E: 1000 gerçek hasarın %47'si gri can (470); basınca 470 kalkan
		hazirla("nehir_oburu");
		double[] e = s.computeOnServer(sv -> {
			ServerPlayer o = oyuncu(sv);
			Hasar.yetenek(net.fabricmc.fabric.api.entity.FakePlayer.get(sv.overworld()), o, 1000, Hasar.Tur.GERCEK);
			return new double[] {NehirOburu.gri(durum(sv))};
		});
		yetenek(2);
		c.waitTicks(2);
		double[] e2 = s.computeOnServer(sv -> new double[] {Destek.kalkanKalan(oyuncu(sv), "no_e"), NehirOburu.gri(durum(sv))});
		kontrol("NO E: 1000 hasarin %47'si gri can", e[0], Math.abs(e[0] - 470) < 0.5);
		kontrol("NO E: gri can 470 kalkana dondu", e2[0], Math.abs(e2[0] - 470) < 0.5 && e2[1] == 0);
		// 4 sn hasar almazsa gri can iyileşmeye döner (18. seviye %100)
		s.runOnServer(sv -> {
			ServerPlayer o = oyuncu(sv);
			o.setAbsorptionAmount(0);
			AbilityManager.sayaclariSifirla(o);
			o.setHealth(o.getMaxHealth());
			Hasar.yetenek(net.fabricmc.fabric.api.entity.FakePlayer.get(sv.overworld()), o, 1000, Hasar.Tur.GERCEK);
		});
		float once = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		c.waitTicks(100);
		float iyi = s.computeOnServer(sv -> oyuncu(sv).getHealth()) - once;
		double kalan = s.computeOnServer(sv -> NehirOburu.gri(durum(sv)));
		kontrol("NO E: 4 sn sonra gri can iyilesmeye dondu (~470)", iyi, iyi > 465 && iyi < 500 && kalan < 0.5);
		temizle();

		// R dost: yanındaki dost kuklayı yutar (hedef alınamaz, taşınır), Obur %60 hızlanır; 3 sn sonra tükürür: 950 sönen kalkan
		hazirla("nehir_oburu");
		int dost = dostKukla(0, 2);
		yetenek(3);
		c.waitTicks(3);
		double[] rd = s.computeOnServer(sv -> new double[] {com.kuzencraft.sampiyonlar.champion.Yutma.yutulduMu(kuklaVarlik(sv, dost)) ? 1 : 0,
				com.kuzencraft.sampiyonlar.champion.Dokunulmazlik.aktif(kuklaVarlik(sv, dost)) ? 1 : 0, st(sv).bonus("hareket")});
		kontrol("NO R dost: yutuldu, hedef alinamaz", rd[0] * 10 + rd[1], rd[0] == 1 && rd[1] == 1);
		kontrol("NO R dost: %60 hiz", rd[2], Math.abs(rd[2] - 0.6) < 0.001);
		s.runCommand("tp @p 5.5 -60 0.5 0 0");
		c.waitTicks(3);
		double tasindi = s.computeOnServer(sv -> kuklaVarlik(sv, dost).position().distanceTo(oyuncu(sv).position()));
		kontrol("NO R dost: Obur ile tasindi", tasindi, tasindi < 0.5);
		f5Ekran("no-r-yutma");
		c.waitTicks(56);
		double[] rs = s.computeOnServer(sv -> new double[] {com.kuzencraft.sampiyonlar.champion.Yutma.yutulduMu(kuklaVarlik(sv, dost)) ? 1 : 0,
				Destek.kalkanKalan(kuklaVarlik(sv, dost), "no_r")});
		kontrol("NO R dost: 3 sn sonra tukuruldu, sonen kalkan (~950)", rs[1], rs[0] == 0 && rs[1] > 850 && rs[1] <= 950);
		temizle();

		// R düşman: yüksüz kukla yutulamaz; 3 yüklü kukla yutulur, Obur %40 yavaş; 1 sn sonra tekrar basış: 400 + %15 × 1000 = 550
		hazirla("nehir_oburu");
		int r = kukla(0, 2);
		yetenek(3);
		c.waitTicks(2);
		int yuksuz = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("NO R: yuksuz dusman yutulamaz", yuksuz, yuksuz == 0);
		s.runOnServer(sv -> NehirOburu.yiginAyarla(durum(sv), kuklaVarlik(sv, r), 3));
		yetenek(3);
		c.waitTicks(3);
		double[] rr = s.computeOnServer(sv -> new double[] {com.kuzencraft.sampiyonlar.champion.Yutma.yutulduMu(kuklaVarlik(sv, r)) ? 1 : 0,
				KitleKontrol.yavaslamaOrani(oyuncu(sv)), KitleKontrol.bastirildiMi(kuklaVarlik(sv, r)) ? 1 : 0});
		kontrol("NO R dusman: yutuldu, bastirildi, Obur %40 yavas", rr[1], rr[0] == 1 && rr[2] == 1 && Math.abs(rr[1] - 0.4) < 0.001);
		yetenek(3); // 1 sn dolmadan: tükürmez
		c.waitTicks(2);
		boolean hala = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Yutma.yutulduMu(kuklaVarlik(sv, r)));
		c.waitTicks(18);
		yetenek(3);
		c.waitTicks(2);
		float rk = kayip(r);
		double[] rt = s.computeOnServer(sv -> new double[] {com.kuzencraft.sampiyonlar.champion.Yutma.yutulduMu(kuklaVarlik(sv, r)) ? 1 : 0,
				kuklaVarlik(sv, r).getZ() - oyuncu(sv).getZ()});
		kontrol("NO R dusman: 1 sn dolmadan tukurmedi", hala ? 1 : 0, hala);
		kontrol("NO R dusman: tukuruldu, 550 buyu", rk, rt[0] == 0 && Math.abs(rk - 550) < 1);
		kontrol("NO R dusman: ~5 blok one tukuruldu", rt[1], rt[1] > 3.5 && rt[1] < 6);
		temizle();
	}

	// --- Yardımcılar ---------------------------------------------------------------------------------------------

	protected void hazirla(String sampiyon) {
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			oyuncu(sv).removeAllEffects();
			oyuncu(sv).setAbsorptionAmount(0);
			KitleKontrol.arindir(oyuncu(sv));
			Statlar st = st(sv);
			if (st != null) {
				st.mana = st.maxMana();
				st.sonrakiSaldiri = 0;
			}
		});
		c.waitTicks(3);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
	}
}
