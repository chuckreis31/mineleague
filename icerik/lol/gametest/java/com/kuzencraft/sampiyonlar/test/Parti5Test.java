package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Golgeler;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.GolgeUstasi;
import com.kuzencraft.sampiyonlar.champion.champions.KurtAvci;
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
import net.minecraft.world.phys.Vec3;

/**
 * 5. parti: Gölge Ustası (Gölge Ustası) ve Kurt Avcı (Kurt Avcı). Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci:
 * LoL hasarı olduğu gibi düşer). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu
 * (dereceler en üstte, eşya yok: YG 0, bonus SG 0). Gölge Ustası SG 120,8; Kurt Avcı SG 107,5, en yüksek can 2303.
 */
public class Parti5Test extends TestTabani {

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

			golgeUstasi();
			kurtAvci();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti5-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("5. parti testleri başarısız: " + hatalar);
	}

	// --- Gölge Ustası -------------------------------------------------------------------------------------------

	private void golgeUstasi() {
		hazirla("golge_ustasi", 0);
		// Q: ilk kuklaya 240, arkadakine %60 = 144 fiziksel; 55 enerji
		int a = kukla(0, 6), b = kukla(0, 10);
		yetenek(0);
		c.waitTicks(15);
		float[] q = {kayip(a), kayip(b)};
		double enerji = s.computeOnServer(sv -> st(sv).mana);
		kontrol("GU Q: ilk hedef 240", q[0], Math.abs(q[0] - 240) < 1);
		kontrol("GU Q: ikinci hedef 144", q[1], Math.abs(q[1] - 144) < 1);
		kontrol("GU Q: 55 enerji harcandi, 0,75 sn yenilenme (200 -> ~152)", enerji, enerji >= 150 && enerji <= 156);
		temizle();

		// W: gölge 650 birim (≈11,6 blok) ileri kayar; Q gölgeden de atılır. Kukla gölgenin ötesinde: iki yıldız da isabet
		// (240 + 240) ve sen + gölge aynı hedefi vurduğun için 50 enerji geri gelir
		hazirla("golge_ustasi", 0);
		yetenek(1);
		c.waitTicks(12);
		Vec3 g = s.computeOnServer(sv -> GolgeUstasi.golgeKonumu(oyuncu(sv), "w"));
		kontrol("GU W: golge ~11,6 blok ileride", g == null ? -1 : g.z, g != null && g.z > 11 && g.z < 12.6);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		c.takeScreenshot("gu-w-golge");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		int w = kukla(0, 14);
		s.runOnServer(sv -> st(sv).mana = 200);
		yetenek(0);
		c.waitTicks(15);
		float wq = kayip(w);
		double enerji2 = s.computeOnServer(sv -> st(sv).mana);
		kontrol("GU W+Q: sen + golge = 240 + 240", wq, Math.abs(wq - 480) < 1);
		kontrol("GU W+Q: 55 harcandi, 50 geri geldi (~195)", enerji2, enerji2 >= 193 && enerji2 <= 200);

		// E (gölge yakında, sen uzakta): kukla sadece gölgenin kesiğini yer: 160 + %40 yavaşlatma
		s.runOnServer(sv -> ((Kukla) sv.overworld().getEntity(w)).setHealth(1000));
		yetenek(2);
		c.waitTicks(3);
		float we = kayip(w);
		kontrol("GU W+E: golgenin kesigi 160", we, Math.abs(we - 160) < 1);

		// W tekrar: gölgeyle yer değiştir
		double[] yer = s.computeOnServer(sv -> {
			Vec3 gk = GolgeUstasi.golgeKonumu(oyuncu(sv), "w");
			AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(1, 0, 0));
			return new double[] {gk.z, oyuncu(sv).getZ()};
		});
		kontrol("GU W tekrar: golgeyle yer degistirdi", yer[1], Math.abs(yer[1] - yer[0]) < 0.6);
		temizle();

		// E (sen): 160 fiziksel; vurulan şampiyon başına Yaşayan Gölge 3 sn (60 tick) kısalır
		hazirla("golge_ustasi", 0);
		int e = kukla(0, 2.5);
		s.runOnServer(sv -> {
			durum(sv).sayaclar[1] = 200;
			durum(sv).maksSayaclar[1] = 200;
		});
		yetenek(2);
		c.waitTicks(2);
		float eHasar = kayip(e);
		int wSayac = s.computeOnServer(sv -> durum(sv).sayaclar[1]);
		kontrol("GU E: 160 fiziksel", eHasar, Math.abs(eHasar - 160) < 1);
		kontrol("GU E: W beklemesi 60 tick kisaldi (200 -> ~138)", wSayac, wSayac >= 134 && wSayac <= 141);

		// Pasif: canı %50'nin altındaki hedefe normal vuruş: 120,8 + %10 en yüksek can (100) büyü; 10 sn içinde tekrar yok
		s.runOnServer(sv -> ((Kukla) sv.overworld().getEntity(e)).setHealth(400));
		s.runOnServer(sv -> OtomatikSaldiri.dene(oyuncu(sv), (Kukla) sv.overworld().getEntity(e)));
		c.waitTicks(2);
		float p1 = 400 - s.computeOnServer(sv -> ((Kukla) sv.overworld().getEntity(e)).getHealth());
		s.runOnServer(sv -> {
			((Kukla) sv.overworld().getEntity(e)).setHealth(400);
			st(sv).sonrakiSaldiri = 0;
			OtomatikSaldiri.dene(oyuncu(sv), (Kukla) sv.overworld().getEntity(e));
		});
		c.waitTicks(2);
		float p2 = 400 - s.computeOnServer(sv -> ((Kukla) sv.overworld().getEntity(e)).getHealth());
		kontrol("GU pasif: 120,8 + 100 = 220,8", p1, Math.abs(p1 - 220.8) < 1);
		kontrol("GU pasif: 10 sn icinde ikinci vurus sadece 120,8", p2, Math.abs(p2 - 120.8) < 1);
		temizle();

		// R: 0,95 sn sonra kuklanın arkasına geç, yerinde gölge; işaret 3 sn: Q (240) + patlama 120,8 + %55 × 240 = 252,8
		hazirla("golge_ustasi", 0);
		int r = kukla(0, 6);
		yetenek(3);
		c.waitTicks(22);
		double[] rDurum = s.computeOnServer(sv -> {
			Vec3 gk = GolgeUstasi.golgeKonumu(oyuncu(sv), "r");
			return new double[] {oyuncu(sv).getZ(), gk == null ? -99 : gk.z};
		});
		kontrol("GU R: kuklanin arkasina gecti (z > 6,5)", rDurum[0], rDurum[0] > 6.5 && rDurum[0] < 9.5);
		kontrol("GU R: eski yerde golge", rDurum[1], Math.abs(rDurum[1] - 0.5) < 0.6);
		// Arkasına geçince kuklaya döner (kuzey); istemci bakışı sunucuyu ezmesin diye testte de kuzeye çevir
		s.runCommand("execute as @p at @s run tp @s ~ ~ ~ 180 0");
		c.waitTicks(1);
		yetenek(0);
		c.waitTicks(8);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		c.takeScreenshot("gu-r-olum-isareti");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		float rOnce = kayip(r);
		c.waitTicks(54);
		float rSon = kayip(r);
		kontrol("GU R: isaret icinde Q 240", rOnce, Math.abs(rOnce - 240) < 1);
		kontrol("GU R: patlama 120,8 + 0,55 x 240 = 252,8 (toplam 492,8)", rSon, Math.abs(rSon - 492.8) < 1.5);
		// R tekrar: gölgeyle yer değiştir (başlangıç noktasına dön)
		yetenek(3);
		c.waitTicks(2);
		double donus = s.computeOnServer(sv -> oyuncu(sv).getZ());
		kontrol("GU R tekrar: golgeye dondu", donus, Math.abs(donus - 0.5) < 0.6);
		temizle();
	}

	// --- Kurt Avcı -----------------------------------------------------------------------------------------------

	private void kurtAvci() {
		hazirla("kurt_avci", 0);
		// Pasif: normal vuruş 107,5 + 60,76 büyü; canın %25'in altında: 60,76 × 2,5 = 151,9 iyileşme
		int a = kukla(0, 2);
		float can0 = s.computeOnServer(sv -> {
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.2F);
			return oyuncu(sv).getHealth();
		});
		s.runOnServer(sv -> OtomatikSaldiri.dene(oyuncu(sv), (Kukla) sv.overworld().getEntity(a)));
		c.waitTicks(2);
		float pHasar = kayip(a);
		float pIyi = s.computeOnServer(sv -> oyuncu(sv).getHealth()) - can0;
		kontrol("KA pasif: 107,5 + 60,76 = 168,26", pHasar, Math.abs(pHasar - 168.26) < 1);
		kontrol("KA pasif: %25 altinda 151,9 iyilesme", pIyi, pIyi >= 150 && pIyi <= 156);

		// W pasif: %50'nin altındaki hedefe %110 saldırı hızı, %25'in altına iki katı
		double[] as = s.computeOnServer(sv -> {
			Kukla k = (Kukla) sv.overworld().getEntity(a);
			k.setHealth(400);
			st(sv).sonrakiSaldiri = 0;
			OtomatikSaldiri.dene(oyuncu(sv), k);
			double b1 = st(sv).bonus("saldiriHizi");
			k.setHealth(200);
			st(sv).sonrakiSaldiri = 0;
			OtomatikSaldiri.dene(oyuncu(sv), k);
			return new double[] {b1, st(sv).bonus("saldiriHizi")};
		});
		kontrol("KA W pasif: %40 canli hedefe +%110 saldiri hizi", as[0], Math.abs(as[0] - 1.1) < 0.01);
		kontrol("KA W pasif: %20 canli hedefe +%220", as[1], Math.abs(as[1] - 2.2) < 0.01);
		temizle();

		// Q: atılıp ısırır: %10 × 1000 + %120 × 107,5 = 229 büyü + pasif 60,76; 229 × %75 = 171,75 iyileşme
		hazirla("kurt_avci", 0);
		int q = kukla(0, 5);
		float qCan0 = s.computeOnServer(sv -> {
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.6F);
			return oyuncu(sv).getHealth();
		});
		yetenek(0);
		c.waitTicks(14);
		float qHasar = kayip(q);
		float qIyi = s.computeOnServer(sv -> oyuncu(sv).getHealth()) - qCan0;
		double qUzak = s.computeOnServer(sv -> (double) oyuncu(sv).distanceTo(sv.overworld().getEntity(q)));
		kontrol("KA Q: 229 + 60,76 = 289,76", qHasar, Math.abs(qHasar - 289.76) < 1);
		kontrol("KA Q: 171,75 iyilesme", qIyi, qIyi >= 170 && qIyi <= 176);
		kontrol("KA Q: hedefe atildi", qUzak, qUzak < 2.6);
		temizle();

		// E: %55 hasar azaltma; 1 sn sonra tekrar bas: 6,7 bloktaki kuklalar 1 sn korkar, azaltma biter
		hazirla("kurt_avci", 0);
		int e = kukla(2, 3);
		yetenek(2);
		c.waitTicks(3);
		double azaltma = s.computeOnServer(sv -> st(sv).bonus("hasarAzaltma"));
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		c.takeScreenshot("ka-e-uluma");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		c.waitTicks(18);
		yetenek(2);
		c.waitTicks(2);
		boolean[] korku = s.computeOnServer(sv -> new boolean[] {KitleKontrol.korkuMu((LivingEntity) sv.overworld().getEntity(e)),
				KurtAvci.uluyor(durum(sv))});
		double azaltma2 = s.computeOnServer(sv -> st(sv).bonus("hasarAzaltma"));
		kontrol("KA E: %55 hasar azaltma", azaltma, Math.abs(azaltma - 0.55) < 0.001);
		kontrol("KA E tekrar: kukla korktu, azaltma bitti", azaltma2, korku[0] && !korku[1] && azaltma2 < 0.001);
		temizle();

		// W etkin: en yakın şampiyonu (kukla) av olarak işaretler. %40 canlı ava koşarken %65 hareket hızı
		hazirla("kurt_avci", 0);
		int w = kukla(0, 20);
		yetenek(1);
		c.waitTicks(2);
		boolean av = s.computeOnServer(sv -> KurtAvci.avlanan(durum(sv)) == sv.overworld().getEntity(w));
		kontrol("KA W: kukla av olarak isaretlendi", av ? 1 : 0, av);
		s.runOnServer(sv -> ((Kukla) sv.overworld().getEntity(w)).setHealth(400));
		for (int i = 0; i < 12; i++) {
			s.runCommand(String.format(java.util.Locale.ROOT, "tp @p 0.5 -60 %.2f 0 0", 0.5 + i * 0.3));
			c.waitTicks(1);
		}
		double hiz = s.computeOnServer(sv -> KurtAvci.kanAviHizi(durum(sv)));
		kontrol("KA W: ava kosarken +%65 hareket hizi", hiz, Math.abs(hiz - 0.65) < 0.01);
		c.waitTicks(12); // dur: hız biter
		double hiz2 = s.computeOnServer(sv -> KurtAvci.kanAviHizi(durum(sv)));
		kontrol("KA W: durunca hiz bitti", hiz2, hiz2 < 0.01);
		temizle();

		// R: 837,5 birim (≈15 blok) sıçrama; yoldaki kukla 1,5 sn bastırılır (arınma kaldırmaz):
		// 525 büyü (6 vuruş) + 3 × pasif 60,76 = 707,28; 525 + 0 iyileşme (can %60)
		hazirla("kurt_avci", 0);
		int r = kukla(0, 8);
		float rCan0 = s.computeOnServer(sv -> {
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.6F);
			return oyuncu(sv).getHealth();
		});
		yetenek(3);
		c.waitTicks(10);
		boolean[] bas = s.computeOnServer(sv -> {
			LivingEntity k = (LivingEntity) sv.overworld().getEntity(r);
			KitleKontrol.arindir(k);
			return new boolean[] {KitleKontrol.bastirildiMi(k), KurtAvci.bastirilan(durum(sv)) == k};
		});
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		c.takeScreenshot("ka-r-bastirma");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		kontrol("KA R: kukla yakalandi, arinmaya ragmen bastirili", bas[0] ? 1 : 0, bas[0] && bas[1]);
		c.waitTicks(30);
		float rHasar = kayip(r);
		float rIyi = s.computeOnServer(sv -> oyuncu(sv).getHealth()) - rCan0;
		boolean bitti = s.computeOnServer(sv -> !KitleKontrol.bastirildiMi((LivingEntity) sv.overworld().getEntity(r)));
		kontrol("KA R: 525 + 3 x 60,76 = 707,28", rHasar, Math.abs(rHasar - 707.28) < 2);
		kontrol("KA R: 525 iyilesme (+~2 sn can yenilenmesi)", rIyi, rIyi >= 523 && rIyi <= 537);
		kontrol("KA R: bastirma bitti", bitti ? 1 : 0, bitti);
		temizle();
	}

	// --- Yardımcılar ---------------------------------------------------------------------------------------------

	private void hazirla(String sampiyon, int egim) {
		s.runCommand("tp @p 0.5 -60 0.5 0 " + egim);
		s.runOnServer(sv -> {
			Golgeler.hepsiniKaldir(oyuncu(sv));
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			oyuncu(sv).removeAllEffects();
			Statlar st = st(sv);
			if (st != null) {
				st.mana = st.maxMana();
				st.sonrakiSaldiri = 0;
			}
		});
		c.waitTicks(3);
	}

	protected void temizle() {
		s.runOnServer(sv -> {
			Kukla.temizle(sv);
			Golgeler.hepsiniKaldir(oyuncu(sv));
		});
		c.waitTicks(2);
	}
}
