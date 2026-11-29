package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.KanliBalta;
import com.kuzencraft.sampiyonlar.champion.champions.PeriCadisi;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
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
 * 6. parti: Kanlı Balta (Kanlı Balta) ve Peri Cadısı (Peri Cadısı). Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci).
 * Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok:
 * YG 0, bonus SG 0). Kanlı Balta SG 149, can 2590; Peri Cadısı SG 91,2. 1 blok = 56 LoL birimi.
 */
public class Parti6Test extends TestTabani {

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

			kanliBalta();
			periCadisi();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti6-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("6. parti testleri başarısız: " + hatalar);
	}

	// --- Kanlı Balta ------------------------------------------------------------------------------------------------

	private void kanliBalta() {
		hazirla("kanli_balta");
		// Q: 0,75 sn sonra. Bıçak (dış halka, 4,3-8,2 blok): 170 + %140 × 149 = 378,6; sap (iç): %35 = 132,51.
		// Bıçağın vurduğu 1 şampiyon (kukla): eksik canın %17'si
		int ic = kukla(0, 2.5), dis = kukla(0, 6);
		s.runOnServer(sv -> oyuncu(sv).setHealth(1000));
		yetenek(0);
		c.waitTicks(10);
		float qErken = kayip(dis);
		c.waitTicks(7);
		float qIc = kayip(ic), qDis = kayip(dis);
		float can = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		int yigin = s.computeOnServer(sv -> KanliBalta.yigin(oyuncu(sv), kuklaVarlik(sv, dis)));
		int yiginIc = s.computeOnServer(sv -> KanliBalta.yigin(oyuncu(sv), kuklaVarlik(sv, ic)));
		kontrol("KB Q: 0,75 sn'den once hasar yok", qErken, qErken < 0.5);
		kontrol("KB Q: bicak 378,6", qDis, Math.abs(qDis - 378.6) < 1);
		kontrol("KB Q: sap %35 = 132,51", qIc, Math.abs(qIc - 132.51) < 1);
		kontrol("KB Q: iyilesme %17 x 1590 eksik = 270,3 (1000 -> ~1270)", can, can >= 1266 && can <= 1282);
		kontrol("KB Q: bicak kanatti (1 yigin), sap kanatmadi", yigin * 10 + yiginIc, yigin == 1 && yiginIc == 0);
		// Kanama: 1 yığın, 1,25 sn'de bir 7,5 (seviye 18), 5 sn → 30
		c.waitTicks(105);
		float kanama = kayip(dis) - qDis;
		kontrol("KB pasif: 1 yigin 5 sn'de 4 x 7,5 = 30", kanama, Math.abs(kanama - 30) < 1);
		temizle();

		// W: sonraki vuruş %160 SG = 238,4, %90 yavaşlatma; saldırı sayacı sıfırlanır
		hazirla("kanli_balta");
		int w = kukla(0, 2);
		s.runOnServer(sv -> st(sv).sonrakiSaldiri = sv.overworld().getGameTime() + 100);
		yetenek(1);
		s.runOnServer(sv -> OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, w)));
		c.waitTicks(2);
		float wHasar = kayip(w);
		double wYavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w)));
		kontrol("KB W: sayac sifirlandi, vurus %160 SG = 238,4", wHasar, Math.abs(wHasar - 238.4) < 1);
		kontrol("KB W: %90 yavaslatma", wYavas, Math.abs(wYavas - 0.9) < 0.02);

		// Pasif: 5 yığın → Nox Kudreti (+230 SG); sonraki vuruş 379
		for (int i = 0; i < 4; i++) {
			s.runOnServer(sv -> {
				st(sv).sonrakiSaldiri = 0;
				OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, w));
			});
			c.waitTicks(1);
		}
		boolean kudret = s.computeOnServer(sv -> KanliBalta.kudretli(durum(sv)));
		double bonusAd = s.computeOnServer(sv -> st(sv).bonusAd());
		int yigin5 = s.computeOnServer(sv -> KanliBalta.yigin(oyuncu(sv), kuklaVarlik(sv, w)));
		kontrol("KB pasif: 5 yigin", yigin5, yigin5 == 5);
		kontrol("KB pasif: Nox Kudreti +230 SG", bonusAd, kudret && Math.abs(bonusAd - 230) < 0.5);
		s.runOnServer(sv -> kuklaVarlik(sv, w).setHealth(1000));
		s.runOnServer(sv -> {
			st(sv).sonrakiSaldiri = 0;
			OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, w));
		});
		c.waitTicks(1);
		float kudretVurus = kayip(w);
		kontrol("KB pasif: kudretle vurus 149 + 230 = 379", kudretVurus, Math.abs(kudretVurus - 379) < 1);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("kb-kanama-kudret");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		temizle();

		// E: pasif %40 zırh delme; 0,25 sn sonra 50° konideki kukla (8 blok) öne çekilir, yandaki (79°) kalır
		hazirla("kanli_balta");
		int on = kukla(0, 8), yan = kukla(6, 1.2);
		yetenek(2);
		c.waitTicks(20);
		double[] e = s.computeOnServer(sv -> new double[] {
				kuklaVarlik(sv, on).distanceTo(oyuncu(sv)), kuklaVarlik(sv, yan).getX() - oyuncu(sv).getX(),
				KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, on)), st(sv).bonus("yuzdeZirhDelme")});
		kontrol("KB E: konideki kukla ~3 bloga cekildi", e[0], e[0] < 4);
		kontrol("KB E: konideki kukla %40 yavas", e[2], Math.abs(e[2] - 0.4) < 0.02);
		kontrol("KB E: yandaki kukla cekilmedi", e[1], e[1] > 5.5);
		kontrol("KB E: pasif %40 zirh delme", e[3], Math.abs(e[3] - 0.4) < 0.001);
		temizle();

		// R: 375 gerçek + yığın başı %20. 3 yığınlı kukla (3 vuruş × 149 = 447): R 375 × 1,6 = 600
		hazirla("kanli_balta");
		int r = kukla(0, 2);
		for (int i = 0; i < 3; i++) {
			s.runOnServer(sv -> {
				st(sv).sonrakiSaldiri = 0;
				OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, r));
			});
			c.waitTicks(1);
		}
		s.runOnServer(sv -> kuklaVarlik(sv, r).setHealth(1000));
		yetenek(3);
		c.waitTicks(10);
		float rHasar = kayip(r);
		int rYigin = s.computeOnServer(sv -> KanliBalta.yigin(oyuncu(sv), kuklaVarlik(sv, r)));
		int rSayac = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("KB R: 3 yiginla 375 x 1,6 = 600 gercek", rHasar, Math.abs(rHasar - 600) < 1);
		kontrol("KB R: vurustan sonra 4. yigin", rYigin, rYigin == 4);
		kontrol("KB R: oldurmedi, bekleme suruyor", rSayac, rSayac > 1000);
		// Öldürünce (3. derece): bekleme kalıcı sıfırlanır
		s.runOnServer(sv -> {
			kuklaVarlik(sv, r).setHealth(200);
			durum(sv).sayaclar[3] = 0;
		});
		yetenek(3);
		c.waitTicks(10);
		int rSifir = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("KB R: oldurdu, bekleme sifirlandi", rSifir, rSifir == 0);
		// 2. derecede: sıfırlanır ama 20 sn pencere açılır
		temizle(); // yeniden doğacak kukla da kalksın
		int r2 = kukla(0, 2);
		s.runOnServer(sv -> {
			st(sv).derece[3] = 2;
			kuklaVarlik(sv, r2).setHealth(200);
			durum(sv).sayaclar[3] = 0;
		});
		yetenek(3);
		c.waitTicks(10);
		int[] pencere = s.computeOnServer(sv -> new int[] {durum(sv).sayaclar[3], KanliBalta.giyotinPenceresi(durum(sv))});
		kontrol("KB R (2. derece): sifirlandi, 20 sn pencere", pencere[0] * 10000 + pencere[1], pencere[0] == 0 && pencere[1] > 380);
		s.runOnServer(sv -> st(sv).derece[3] = 3);
		temizle();
	}

	// --- Peri Cadısı ------------------------------------------------------------------------------------------------

	private void periCadisi() {
		hazirla("peri_cadisi");
		// Q: cadı + Pırıl mızrakları aynı kuklaya: 200 + %50 = 300; %80 yavaşlatma, azalarak
		int q = kukla(0, 6);
		yetenek(0);
		c.waitTicks(4);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(4);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("pc-q-mizraklar");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		c.waitTicks(4);
		float qHasar = kayip(q);
		double qYavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, q)));
		kontrol("PC Q: iki mizrak 200 + 100 = 300", qHasar, Math.abs(qHasar - 300) < 1);
		kontrol("PC Q: azalan yavaslatma (0,8'den az, 0,5'ten cok)", qYavas, qYavas > 0.5 && qYavas < 0.8);
		temizle();

		// Pasif: normal vuruş 91,2 + Pırıl 3 × 39 = 208,2
		hazirla("peri_cadisi");
		int p = kukla(0, 5);
		s.runOnServer(sv -> OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, p)));
		c.waitTicks(25);
		float pHasar = kayip(p);
		kontrol("PC pasif: 91,2 + 3 x 39 = 208,2", pHasar, Math.abs(pHasar - 208.2) < 1);

		// W düşmana: 2 sn dönüşüm (susturma + silahsız + küçülme)
		yetenek(1);
		c.waitTicks(3);
		double[] w = s.computeOnServer(sv -> {
			LivingEntity k = kuklaVarlik(sv, p);
			return new double[] {KitleKontrol.donustuMu(k) ? 1 : 0, KitleKontrol.susturulduMu(k) && KitleKontrol.silahsizMi(k) ? 1 : 0, k.getScale()};
		});
		kontrol("PC W: kukla donustu, susturuldu ve silahsiz", w[0] * 10 + w[1], w[0] == 1 && w[1] == 1);
		kontrol("PC W: hayvancik boyutu 0,55", w[2], Math.abs(w[2] - 0.55) < 0.02);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("pc-w-donusum");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		c.waitTicks(40);
		boolean bitti = s.computeOnServer(sv -> !KitleKontrol.donustuMu(kuklaVarlik(sv, p)));
		kontrol("PC W: 2 sn sonra dondu", bitti ? 1 : 0, bitti);

		// E düşmana: 230 büyü; Pırıl kuklayı izler
		s.runOnServer(sv -> kuklaVarlik(sv, p).setHealth(1000));
		yetenek(2);
		c.waitTicks(2);
		float eHasar = kayip(p);
		boolean izliyor = s.computeOnServer(sv -> PeriCadisi.pirilTasiyicisi(oyuncu(sv), durum(sv)) == kuklaVarlik(sv, p));
		kontrol("PC E dusman: 230 buyu", eHasar, Math.abs(eHasar - 230) < 1);
		kontrol("PC E dusman: Piril kuklayi izliyor", izliyor ? 1 : 0, izliyor);
		temizle();

		// W kendine (kimseye bakmıyor): %30 saldırı hızı, %25 hareket hızı
		hazirla("peri_cadisi");
		yetenek(1);
		c.waitTicks(1);
		double[] wk = s.computeOnServer(sv -> new double[] {st(sv).bonus("saldiriHizi"), st(sv).bonus("hareket")});
		kontrol("PC W kendine: %30 saldiri hizi", wk[0], Math.abs(wk[0] - 0.3) < 0.001);
		kontrol("PC W kendine: %25 hareket hizi", wk[1], Math.abs(wk[1] - 0.25) < 0.001);

		// E dosta: 230 kalkan, Pırıl dosta geçer
		int dost = dostKukla(0, 5);
		yetenek(2);
		c.waitTicks(2);
		double kalkan = s.computeOnServer(sv -> (double) Destek.kalkanKalan(kuklaVarlik(sv, dost), "pc_e"));
		boolean dostta = s.computeOnServer(sv -> PeriCadisi.pirilTasiyicisi(oyuncu(sv), durum(sv)) == kuklaVarlik(sv, dost));
		kontrol("PC E dost: 230 kalkan", kalkan, Math.abs(kalkan - 230) < 1);
		kontrol("PC E dost: Piril dostta", dostta ? 1 : 0, dostta);

		// R dosta: +575 azami can, %40 boyut; çevresindeki düşman havaya kalkar, sonra %60 yavaşlar
		int yakin = kukla(1.5, 5);
		yetenek(3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			LivingEntity d = kuklaVarlik(sv, dost);
			return new double[] {d.getMaxHealth(), d.getScale(), KitleKontrol.havadaMi(kuklaVarlik(sv, yakin)) ? 1 : 0};
		});
		kontrol("PC R dost: azami can 1000 -> 1575", r[0], Math.abs(r[0] - 1575) < 1);
		kontrol("PC R dost: boyut 1,4", r[1], Math.abs(r[1] - 1.4) < 0.02);
		kontrol("PC R: yakindaki dusman havada", r[2], r[2] == 1);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(3);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("pc-r-buyume");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		c.waitTicks(30);
		double rYavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, yakin)));
		kontrol("PC R: alandaki dusman %60 yavas", rYavas, Math.abs(rYavas - 0.6) < 0.02 || !s.computeOnServer(sv ->
				kuklaVarlik(sv, yakin).distanceTo(kuklaVarlik(sv, dost)) < 7.1));
		c.waitTicks(115);
		double rSonra = s.computeOnServer(sv -> (double) kuklaVarlik(sv, dost).getMaxHealth());
		kontrol("PC R: 7 sn sonra azami can 1000", rSonra, Math.abs(rSonra - 1000) < 1);
		temizle();

		// R kendine: Lulu'nun azami canı +575 (oyuncu, LoL ölçekli)
		hazirla("peri_cadisi");
		double can0 = s.computeOnServer(sv -> (double) oyuncu(sv).getMaxHealth());
		yetenek(3);
		c.waitTicks(3);
		double can1 = s.computeOnServer(sv -> (double) oyuncu(sv).getMaxHealth());
		kontrol("PC R kendine: azami can +575", can1 - can0, Math.abs(can1 - can0 - 575) < 1);
		temizle();
	}

	
}
