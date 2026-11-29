package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.NehirYengeci;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.Yengecler;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Nehir yengeci: 2:55'te iki yengeç (%35 az can, %13 küçük), dolaşma hızı 155, vurulunca kaçma (255), zırh 42,
 * ödül (55 altın, 100 TP), hız türbesi (savaştayken yok, 5 sn sonra %30), ikisi ölünce 2:30 sonra tek tam yengeç. Düz dünya.
 */
public class YengecTest extends TestTabani {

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
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 40.5, -45);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 80.5, 135);
				n.ejderCukuru = new VadiNoktalari.Us(50.5, -60, -20.5, 0);
				n.baronCukuru = new VadiNoktalari.Us(0.5, -60, -20.5, 0);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @p 25.5 -60 -10.5 180 30");

			// --- 2:55'te iki yengeç: seviye 1 can 1550 × 0.65 = 1007.5, boy 1.4 × 0.87 ---
			Mac.oyunSuresiAyarla(174 * 20);
			c.waitTicks(3);
			boolean erken = s.computeOnServer(sv -> yengecSayisi() == 0);
			Mac.oyunSuresiAyarla(175 * 20);
			c.waitTicks(3);
			double[] ilk = s.computeOnServer(sv -> {
				NehirYengeci y = Yengecler.nehirler().get(0).yengec();
				return y == null ? new double[] {yengecSayisi(), 0, 0, 0}
						: new double[] {yengecSayisi(), y.getMaxHealth(), y.getAttributeValue(Attributes.SCALE), y.zirh()};
			});
			kontrol("2:55'te iki yengec (once yok)", ilk[0], erken && ilk[0] == 2);
			kontrol("ilk yengec can 1007.5, boy 1.218, zirh 42", ilk[1],
					Math.abs(ilk[1] - 1007.5) < 0.5 && Math.abs(ilk[2] - 1.218) < 0.001 && ilk[3] == 42);
			int yolNokta = s.computeOnServer(sv -> Yengecler.nehirler().get(0).yol.size());
			kontrol("nehir yolu 10 nokta (iki kenar)", yolNokta, yolNokta == 10);

			// --- Dolaşma: 155 birim/sn ≈ 2.8 blok/sn ---
			c.waitTicks(20);
			double yuruyus = yolOlc(40) / 2;
			kontrol("dolasma hizi ~2.8 blok/sn (155)", yuruyus, yuruyus > 1.8 && yuruyus < 3.4);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			Vec3 gor = s.computeOnServer(sv -> Yengecler.nehirler().get(0).yengec().position());
			s.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f -58.5 %.2f facing %.2f -60 %.2f", gor.x - 4, gor.z + 4, gor.x, gor.z));
			c.waitTicks(3);
			c.takeScreenshot("yengec-dolasma");

			// --- Vuruş: 100 fiziksel, zırh 42 → 70.42; sonra kaçar ---
			Vec3 yp = s.computeOnServer(sv -> Yengecler.nehirler().get(0).yengec().position());
			s.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f -60 %.2f", yp.x + 3, yp.z));
			c.waitTicks(2);
			double kayip = s.computeOnServer(sv -> {
				NehirYengeci y = Yengecler.nehirler().get(0).yengec();
				float h0 = y.getHealth();
				Hasar.ver(oyuncu(sv), y, 100, Hasar.Tur.FIZIKSEL, true);
				return (double) (h0 - y.getHealth());
			});
			kontrol("yengece vurus 100 x 100/142 = 70.42", kayip, Math.abs(kayip - 70.42) < 0.1);
			double[] kac0 = s.computeOnServer(sv -> {
				NehirYengeci y = Yengecler.nehirler().get(0).yengec();
				return new double[] {y.kaciyor() ? 1 : 0, y.distanceTo(oyuncu(sv)), y.getX(), y.getZ()};
			});
			double kacYol = yolOlc(30);
			double[] kac1 = s.computeOnServer(sv -> {
				NehirYengeci y = Yengecler.nehirler().get(0).yengec();
				return new double[] {y.kaciyor() ? 1 : 0, y.distanceTo(oyuncu(sv)), y.getX(), y.getZ()};
			});
			double kacHiz = kacYol / 1.5;
			kontrol("vurulunca kacar, uzaklasir", kac1[1], kac0[0] == 1 && kac1[0] == 1 && kac1[1] > kac0[1] + 0.5);
			kontrol("kacma hizi ~4.6 blok/sn (255)", kacHiz, kacHiz > 3.2 && kacHiz < 5.4);
			c.waitTicks(5 * 20);
			boolean sakin = s.computeOnServer(sv -> !Yengecler.nehirler().get(0).yengec().kaciyor());
			kontrol("4 sn sonra kacmayi birakir", sakin ? 1 : 0, sakin);

			// --- Öldürme: +55 altın, +100 TP, ejderha tarafında türbe; öbür yengeç yaşarken yeniden doğma yok ---
			double[] olum = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Statlar st = AbilityManager.durum(p).statlar;
				Mac.Istatistik ist = Mac.istatistik(p);
				int a = ist.altin, tp = st.tp;
				NehirYengeci y = Yengecler.nehirler().get(0).yengec();
				y.setHealth(1);
				Hasar.ver(p, y, 100, Hasar.Tur.FIZIKSEL, true);
				Vec3 t = Yengecler.turbeler().isEmpty() ? Vec3.ZERO : Yengecler.turbeler().get(0).merkez();
				return new double[] {ist.altin - a, st.tp - tp, Yengecler.turbeler().size(), t.x, t.z, Yengecler.dogacak()};
			});
			kontrol("yengec: +55 altin, +100 TP", olum[0], olum[0] == 55 && olum[1] == 100);
			// türbe çukur→orta çizgisinin %22'sinde: 50.5 - 25 × 0.22 = 45
			kontrol("hiz turbesi ejderha cukurunun onunde (45, -20.5)", olum[3], olum[2] == 1 && Math.abs(olum[3] - 45) < 0.01 && Math.abs(olum[4] + 20.5) < 0.01);
			kontrol("obur yengec yasarken yeniden dogma yok", olum[5], olum[5] == -1);
			// Türbe görüşü: öldüren takıma 525 birim (EkGorus → Sis), rakibe yok
			double[] tg = s.computeOnServer(sv -> {
				double r = 0;
				for (var k : com.kuzencraft.sampiyonlar.mac.EkGorus.kaynaklar(sv, "mavi")) r = Math.max(r, k.yaricap());
				return new double[] {r, com.kuzencraft.sampiyonlar.mac.EkGorus.kaynaklar(sv, "kirmizi").size()};
			});
			kontrol("turbe oldurene 525 birim gorus verir (rakibe vermez)", tg[0],
					Math.abs(tg[0] - com.kuzencraft.sampiyonlar.stat.LolVeri.blok(525)) < 0.01 && tg[1] == 0);

			// --- Türbe: az önce vurduğu için hız yok; 5 sn sonra %30 ---
			s.runCommand("tp @p 45 -60 -20.5 180 30");
			c.waitTicks(10);
			double hemen = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).statlar.bonus("hareket"));
			c.waitTicks(5 * 20);
			double sonra = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).statlar.bonus("hareket"));
			kontrol("turbe: savastayken hiz yok", hemen, hemen < 0.001);
			kontrol("turbe: 5 sn sonra %30 hiz", sonra, Math.abs(sonra - 0.3) < 0.001);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			s.runCommand("tp @p 45 -55 -11.5 180 30");
			c.waitTicks(20);
			c.takeScreenshot("yengec-turbe");
			s.runCommand("tp @p 25.5 -60 -10.5 180 0");
			c.waitTicks(40);
			double cikinca = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).statlar.bonus("hareket"));
			kontrol("turbeden cikinca 1.5 sn'de biter", cikinca, cikinca < 0.001);

			// --- İkinci yengeç ölünce 2:30 sonra tek, tam yengeç ---
			int kalan = s.computeOnServer(sv -> {
				NehirYengeci y = Yengecler.nehirler().get(1).yengec();
				y.setHealth(1);
				Hasar.ver(oyuncu(sv), y, 100, Hasar.Tur.FIZIKSEL, true);
				return Yengecler.dogacak() - Mac.oyunSuresi();
			});
			kontrol("ikisi olunce 2:30 sonra", kalan, Math.abs(kalan - 3000) <= 1);
			Mac.oyunSuresiAyarla(Yengecler.dogacak());
			c.waitTicks(3);
			double[] yeni = s.computeOnServer(sv -> {
				NehirYengeci y = null;
				for (Yengecler.Nehir n : Yengecler.nehirler()) if (n.yengec() != null) y = n.yengec();
				return y == null ? new double[] {yengecSayisi(), 0, 0} : new double[] {yengecSayisi(), y.getMaxHealth(), y.getAttributeValue(Attributes.SCALE)};
			});
			kontrol("yeniden: tek yengec, can 1550, boy 1.4", yeni[1], yeni[0] == 1 && Math.abs(yeni[1] - 1550) < 0.5 && Math.abs(yeni[2] - 1.4) < 0.001);

			// --- 20:00 (Baron): Boşluk yengeci; ölünce enerji öldüren takıma rakipleri açığa çıkarır ---
			Mac.oyunSuresiAyarla(1200 * 20);
			c.waitTicks(25);
			boolean bosluk = s.computeOnServer(sv -> {
				for (Yengecler.Nehir n : Yengecler.nehirler()) if (n.yengec() != null) return n.yengec().bosluk();
				return false;
			});
			kontrol("20:00'de yengec Bosluk yengecine dondu", bosluk ? 1 : 0, bosluk);
			Vec3 by = s.computeOnServer(sv -> {
				for (Yengecler.Nehir n : Yengecler.nehirler()) if (n.yengec() != null) return n.yengec().position();
				return Vec3.ZERO;
			});
			s.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f -55 %.2f facing %.2f -60 %.2f", by.x - 5, by.z - 5, by.x, by.z));
			c.waitTicks(10);
			c.takeScreenshot("yengec-bosluk");
			com.kuzencraft.sampiyonlar.mac.Minyon[] rakip = new com.kuzencraft.sampiyonlar.mac.Minyon[1];
			double[] be = s.computeOnServer(sv -> {
				rakip[0] = Minyonlar.dogur(sv, "kirmizi", "orta", com.kuzencraft.sampiyonlar.mac.Minyon.Tur.BUYUCU, Mac.oyunSuresi());
				rakip[0].snapTo(by.x + 6, by.y, by.z, 0, 0);
				NehirYengeci y = null;
				for (Yengecler.Nehir n : Yengecler.nehirler()) if (n.yengec() != null) y = n.yengec();
				y.setHealth(1);
				Hasar.ver(oyuncu(sv), y, 100, Hasar.Tur.FIZIKSEL, true);
				return new double[] {Yengecler.enerjiler().size(), com.kuzencraft.sampiyonlar.mac.EkGorus.acigaMi("mavi", rakip[0]) ? 1 : 0};
			});
			c.waitTicks(35); // enerji 1.5 sn'de yayılır
			double[] be2 = s.computeOnServer(sv -> new double[] {com.kuzencraft.sampiyonlar.mac.EkGorus.acigaMi("mavi", rakip[0]) ? 1 : 0,
					com.kuzencraft.sampiyonlar.mac.EkGorus.acigaMi("kirmizi", rakip[0]) ? 1 : 0,
					com.kuzencraft.sampiyonlar.mac.Sis.goruyor(sv, "mavi", rakip[0]) ? 1 : 0});
			kontrol("bosluk yengeci olunce enerji yayilir", be[0], be[0] == 1);
			kontrol("enerji rakip minyonu oldurene acar (12 sn)", be2[0], be2[0] == 1 && be2[1] == 0 && be2[2] == 1);
			c.takeScreenshot("yengec-bosluk-enerji");
			s.runOnServer(sv -> rakip[0].discard());
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			int artik = s.computeOnServer(sv -> sv.overworld().getEntitiesOfClass(NehirYengeci.class,
					new net.minecraft.world.phys.AABB(-200, -100, -200, 200, 100, 200), e -> e.isAlive()).size());
			kontrol("mac sonu: yengecler ve turbeler kalkti", artik, artik == 0 && Yengecler.turbeler().isEmpty());
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Yengec testi basarisiz: " + hatalar);
	}

	/** {@code tick} boyunca yengecin her tick kat ettiği yatay yolu toplar (halka köşelerinde net yer değiştirme yanıltır). */
	private double yolOlc(int tick) {
		double yol = 0;
		Vec3 once = s.computeOnServer(sv -> Yengecler.nehirler().get(0).yengec().position());
		for (int i = 0; i < tick; i++) {
			c.waitTicks(1);
			Vec3 simdi = s.computeOnServer(sv -> Yengecler.nehirler().get(0).yengec().position());
			yol += simdi.subtract(once).horizontalDistance();
			once = simdi;
		}
		return yol;
	}

	private static int yengecSayisi() {
		int n = 0;
		for (Yengecler.Nehir r : Yengecler.nehirler()) if (r.yengec() != null) n++;
		return n;
	}

	protected void kontrol(String ad, double deger, boolean ok) {
		TumTestler.olcum(ok);
		System.out.println("[SAMPIYON-TEST] yengec: " + ad + " = " + deger + (ok ? " ✓" : " ✗"));
		if (!ok) hatalar.add(ad + " (" + deger + ")");
	}
}
