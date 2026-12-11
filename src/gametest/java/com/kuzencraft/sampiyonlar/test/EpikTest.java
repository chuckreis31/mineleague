package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.BaronEliMinyon;
import com.kuzencraft.sampiyonlar.mac.BaronKiti;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.EjderBolgesi;
import com.kuzencraft.sampiyonlar.mac.Gozcu;
import com.kuzencraft.sampiyonlar.mac.GozcuParali;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Larvalar;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.GeriCagir;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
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

/**
 * Ejderha ve Baron: doğma zamanları, can, vuruş, sıfırlanma, takım yükü (cehennem %3 SG, okyanus eksik can yenilenmesi),
 * ödüller, yeniden doğma, Baron'un en az 11. seviyesi, Baron kiti (tükürük/aşınma, bakış, arka diken, yetenek döngüsü, dokunaç,
 * Avcı şimşeği), Baron Eli (SG/YG, yarı geri çağırma, minyon menzil/SG/boy/hasar azaltma), Mor Larvalar (savunma, sürü, Larva
 * Dokunuşu/Açlığı), Çukur Gözcüsü (göz, Gözcü Gözü, paralı Gözcü atılması), ejderha bölgesi (cehennem). Düz dünya.
 */
@Katman(Katman.GECE)
public class EpikTest extends TestTabani {
	private static Kule kuleTest;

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
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -45);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 135);
				n.ejderCukuru = new VadiNoktalari.Us(40.5, -60, -30.5, 0);
				n.baronCukuru = new VadiNoktalari.Us(10.5, -60, -30.5, 0);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @p 40.5 -60 -24.5 180 0"); // ejderha menzili 500 birim ≈ 9 blok

			// --- Ejderha 5:00'te (cehennem seçildi), seviye 1: can 5106.25, zırh 65.6 ---
			Epikler.siradakiElement("cehennem");
			Mac.oyunSuresiAyarla(299 * 20);
			c.waitTicks(3);
			boolean erken = s.computeOnServer(sv -> Epikler.ejder() == null);
			Mac.oyunSuresiAyarla(300 * 20);
			c.waitTicks(3);
			double[] ejder = s.computeOnServer(sv -> {
				EpikCanavar e = Epikler.ejder();
				return e == null ? new double[] {0, 0} : new double[] {e.getMaxHealth(), e.zirh()};
			});
			kontrol("ejderha 5:00'te (once yok)", ejder[0], erken && ejder[0] > 0);
			kontrol("ejderha can 5106.25, zirh 65.6", ejder[0], Math.abs(ejder[0] - 5106.25) < 0.5 && Math.abs(ejder[1] - 65.6) < 0.01);
			int ejderSeviye = s.computeOnServer(sv -> Epikler.ejder().seviye());
			kontrol("ejderha en az 6. seviye (wiki: Starting level 6)", ejderSeviye, ejderSeviye == 6);

			// --- Vuruş: Cehennem SG 70, Kaşif zırhı 24 → 56.45 ---
			s.runOnServer(sv -> {
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
				Hasar.ver(oyuncu(sv), Epikler.ejder(), 100, Hasar.Tur.FIZIKSEL, true);
			});
			float kayip = 0;
			for (int i = 0; i < 60 && kayip <= 0; i++) {
				c.waitTicks(1);
				kayip = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth() - oyuncu(sv).getHealth());
			}
			kontrol("ejderha vurusu 70 x 100/124 = 56.45", kayip, Math.abs(kayip - 56.45) < 0.6);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			s.runCommand("tp @p 40.5 -57 -18.5 180 15");
			c.waitTicks(50); // "MAÇ BAŞLADI" yazısı kaybolsun
			c.takeScreenshot("epik-ejderha");

			// --- Sıfırlanma: menzilden çıkıp 5 sn bekle → yenilenir ---
			s.runCommand("tp @p 40.5 -60 25.5 180 0");
			c.waitTicks(5 * 20 + 60);
			double dolu = s.computeOnServer(sv -> Epikler.ejder().getHealth() / Epikler.ejder().getMaxHealth());
			kontrol("sifirlanma: kimse vurmayinca can doldu", dolu, dolu > 0.999);

			// --- Kovalama (wiki: "attacking and chasing the closest champion", hız 330) ve tasma (1200, sabır 3 sn) ---
			s.runCommand("tp @p 40.5 -60 -15.5 180 0"); // 15 blok: menzil (≈9) dışında
			s.runOnServer(sv -> {
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
				Epikler.ejder().setHealth(Epikler.ejder().getMaxHealth() / 2); // dönerken yenilenmesi ölçülebilsin
				Hasar.ver(oyuncu(sv), Epikler.ejder(), 100, Hasar.Tur.FIZIKSEL, true);
			});
			c.waitTicks(4);
			double ez0 = s.computeOnServer(sv -> Epikler.ejder().getZ());
			c.waitTicks(10);
			double[] kov = s.computeOnServer(sv -> new double[] {Epikler.ejder().getZ(), Epikler.ejder().hedef() == oyuncu(sv) ? 1 : 0});
			// 330 birim/sn = 5.89 blok/sn → 10 tick'te 2.95 blok
			kontrol("ejderha saldirgana yurur: 10 tick'te 2.95 blok (330 hiz)", kov[0] - ez0, kov[1] == 1 && Math.abs(kov[0] - ez0 - 2.95) < 0.3);
			// Oyuncu kaçar (≈6 blok/sn): ejderha yerde kovalar ama çukurundan (mcCukurYaricapi 9 blok) çıkmaz; hedefe
			// yürüyemeyince 3 sn sabrı biter, döner (21 Kasım maçı: eskiden uçup duvarları aşıyordu)
			double enUzak = 0, donusAni = -1, enYuksek = -1000, donusCan = -1;
			boolean donerkenHedefsiz = true;
			int tick = 0;
			for (double z = -15.5; z <= 15.5; z += 1.5, tick += 5) {
				s.runCommand("tp @p 40.5 -60 " + z + " 0 0");
				oyuncuyuDoldur();
				c.waitTicks(5);
				double[] d = s.computeOnServer(sv -> new double[] {Epikler.ejder().evdenUzak(), Epikler.ejder().getY(),
						Epikler.ejder().donuyor() ? 1 : 0, Epikler.ejder().hedef() == null ? 1 : 0, Epikler.ejder().getHealth()});
				enUzak = Math.max(enUzak, d[0]);
				enYuksek = Math.max(enYuksek, d[1]);
				if (d[2] == 1 && donusAni < 0) {
					donusAni = tick;
					donerkenHedefsiz = d[3] == 1;
					donusCan = d[4];
				}
			}
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			s.runCommand("tp @p 40.5 -60 15.5 180 0"); // kaçan oyuncu dönüp kovalayan ejderhaya bakar
			c.takeScreenshot("epik-ejderha-kovalar");
			for (int i = 0; i < 60 && donusAni < 0; i++, tick += 2) {
				oyuncuyuDoldur();
				c.waitTicks(2);
				double[] d = s.computeOnServer(sv -> new double[] {Epikler.ejder().evdenUzak(), Epikler.ejder().donuyor() ? 1 : 0,
						Epikler.ejder().hedef() == null ? 1 : 0, Epikler.ejder().getY(), Epikler.ejder().getHealth()});
				enUzak = Math.max(enUzak, d[0]);
				enYuksek = Math.max(enYuksek, d[3]);
				if (d[1] == 1) {
					donusAni = tick;
					donerkenHedefsiz = d[2] == 1;
					donusCan = d[4];
				}
			}
			kontrol("ejderha cukurun sinirina (9 blok) kadar kovalar, cikmaz", enUzak, enUzak > 8.5 && enUzak < 9.05);
			kontrol("ejderha yerde kalir (y -60, yukselmez)", enYuksek, Math.abs(enYuksek - -60) < 0.01);
			kontrol("hedefe yuruyemeyince sabir bitince doner, hedefi birakir", donusAni, donusAni > 0 && donerkenHedefsiz);
			int varis = -1;
			for (int i = 0; i < 100 && varis < 0; i++) {
				c.waitTicks(2);
				if (s.computeOnServer(sv -> !Epikler.ejder().donuyor())) varis = i * 2;
			}
			double[] ev = s.computeOnServer(sv -> new double[] {Epikler.ejder().evdenUzak(), Epikler.ejder().getY(), Epikler.ejder().getHealth()});
			c.waitTicks(10);
			double evY = s.computeOnServer(sv -> Epikler.ejder().getY());
			kontrol("cukura doner (1.2 blok), donerken yenilenir", ev[0], varis >= 0 && ev[0] < 1.2 && ev[2] > donusCan);
			kontrol("cukurda yerde durur (-60)", evY, Math.abs(evY - -60) < 0.01);
			// Duvar aşmaz: çukurun içinde 3 blok duvar, saldırgan arkasında; ejderha duvara dayanır, üstünden geçmez
			s.runCommand("fill 30 -60 -26 50 -58 -26 minecraft:stone");
			s.runCommand("tp @p 40.5 -60 -12.5 180 0"); // menzil (≈9 + gövde) dışında: ejderha yürümek ister
			s.runOnServer(sv -> {
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
				Hasar.ver(oyuncu(sv), Epikler.ejder(), 100, Hasar.Tur.FIZIKSEL, true);
			});
			double duvarZ = -1000, duvarY = -1000;
			for (int i = 0; i < 30; i++) {
				c.waitTicks(2);
				oyuncuyuDoldur();
				double[] d = s.computeOnServer(sv -> new double[] {Epikler.ejder().getZ() + Epikler.ejder().getBbWidth() / 2, Epikler.ejder().getY()});
				duvarZ = Math.max(duvarZ, d[0]);
				duvarY = Math.max(duvarY, d[1]);
			}
			kontrol("ejderha duvari asmaz (govde z <= -26, y -60)", duvarZ, duvarZ <= -25.99 && Math.abs(duvarY - -60) < 0.01);
			s.runCommand("fill 30 -60 -26 50 -58 -26 minecraft:air");
			// Baron sabittir (wiki Monster: "Baron Nashor is stationary") — Baron testi aşağıda yerinde ölçülür

			// --- Öldürme: +75 altın, +160 TP, cehennem yükü: SG %3 ---
			s.runCommand("tp @p 40.5 -60 -20.5 180 0");
			c.waitTicks(3);
			double[] olum = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Statlar st = AbilityManager.durum(p).statlar;
				Mac.Istatistik ist = Mac.istatistik(p);
				int a0 = ist.altin, tp0 = st.tp;
				double ad0 = st.ad();
				EpikCanavar e = Epikler.ejder();
				e.setHealth(1);
				Hasar.ver(p, e, 100, Hasar.Tur.FIZIKSEL, true);
				return new double[] {ist.altin - a0, st.tp - tp0, st.ad() / ad0, Epikler.yuk("mavi", "cehennem"),
						Epikler.ejderDogacak() - Mac.oyunSuresi()};
			});
			kontrol("ejderha: +75 altin, +160 TP", olum[0], olum[0] == 75 && olum[1] == 160);
			kontrol("cehennem yuku 1: saldiri gucu x1.03", olum[2], olum[3] == 1 && Math.abs(olum[2] - 1.03) < 0.001);
			kontrol("sonraki ejderha 5 dk sonra", olum[4], Math.abs(olum[4] - 6000) <= 1);

			// --- Okyanus: ikinci ejderha okyanus; 5 sn'de eksik canın %2'si ---
			Epikler.siradakiElement("okyanus");
			Mac.oyunSuresiAyarla(Epikler.ejderDogacak());
			c.waitTicks(3);
			s.runOnServer(sv -> {
				EpikCanavar e = Epikler.ejder();
				e.setHealth(1);
				Hasar.ver(oyuncu(sv), e, 100, Hasar.Tur.FIZIKSEL, true);
			});
			s.runCommand("tp @p 40.5 -60 25.5 180 0");
			int yuk = s.computeOnServer(sv -> Epikler.yuk("mavi", "okyanus"));
			// Okyanus her 100 tick'te (oyun süresi 100'ün katı) çalışır: tam o anı ölç
			int bekle = s.computeOnServer(sv -> 100 - Mac.oyunSuresi() % 100);
			c.waitTicks(Math.max(1, bekle - 2));
			double[] okyanus = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setHealth(p.getMaxHealth() - 500);
				return new double[] {p.getHealth()};
			});
			c.waitTicks(4);
			double artis = s.computeOnServer(sv -> (double) oyuncu(sv).getHealth()) - okyanus[0];
			// eksik 500 → %2 = 10; aynı aralıkta en fazla bir kendi yenilenme vuruşu (0.4)
			kontrol("okyanus yuku: 5 sn'de eksik canin %2'si (10)", artis, yuk == 1 && artis >= 9.9 && artis <= 10.5);

			// --- Baron 20:00, en az 11. seviye: can 17791.75 ---
			Mac.oyunSuresiAyarla(1200 * 20);
			c.waitTicks(3);
			double baronCan = s.computeOnServer(sv -> Epikler.baron() == null ? 0 : (double) Epikler.baron().getMaxHealth());
			kontrol("baron 20:00'de, seviye 11 cani 17791.75", baronCan, Math.abs(baronCan - 17791.75) < 0.5);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			s.runCommand("tp @p 10.5 -55 -15.5 180 20");
			c.waitTicks(15);
			c.takeScreenshot("epik-baron");

			// --- Baron kiti (wiki V26.01): tükürük + aşınma, bakış, arka diken, 6 vuruşta yetenek döngüsü ---
			double[] tk = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.teleportTo(10.5, -60, -20.5); // önünde, 250 birimden uzak → tükürük
				p.setHealth(p.getMaxHealth());
				BaronKiti.bicimSec("avci", 3); // sıradaki yetenek: dokunaç
				Statlar st = AbilityManager.durum(p).statlar;
				double z0 = st.zirh(), h0 = p.getHealth();
				BaronKiti.vurusTest(Epikler.baron(), p);
				return new double[] {BaronKiti.asinma(p), z0 - st.zirh(), h0 - p.getHealth(), "tukuruk".equals(BaronKiti.sonYetenek) ? 1 : 0};
			});
			// 350.5 fiziksel (zırh 24 → 282.7) + aşındırma 0.35 × 350.5 = 122.7 büyü; 2 + 1 aşınma = 1.5 zırh azalır
			kontrol("baron tukuruk: 2+1 asinma (-1.5 zirh)", tk[0], tk[3] == 1 && tk[0] == 3 && Math.abs(tk[1] - 1.5) < 0.01);
			kontrol("baron tukuruk + asindirma hasari 282.7..405", tk[2], tk[2] > 282 && tk[2] < 406);
			double bakis = s.computeOnServer(sv -> {
				EpikCanavar b = Epikler.baron();
				double once = b.getHealth();
				Hasar.ver(oyuncu(sv), b, 100, Hasar.Tur.GERCEK, false);
				return once - b.getHealth();
			});
			kontrol("baron'un bakisi: son vurdugundan %50 az hasar (100 -> 50)", bakis, Math.abs(bakis - 50) < 0.01);
			// Baron'un kendi saldırıları ölçümleri bozmasın: menzilden çık, savaş bitsin
			s.runCommand("tp @p 10.5 -60 30.5");
			c.waitTicks(130);
			String arka = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.teleportTo(10.5, -60, -38.5); // arkasında
				p.setHealth(p.getMaxHealth());
				BaronKiti.vurusTest(Epikler.baron(), p);
				p.teleportTo(10.5, -60, -20.5);
				return BaronKiti.sonYetenek;
			});
			kontrol("arkadaki hedefe cukurdan diken", 0, "diken".equals(arka));
			// 4 vuruş daha (toplam 6), 7.'si yetenek: dokunaç
			double h7 = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				for (int i = 0; i < 4; i++) {
					p.setHealth(p.getMaxHealth());
					BaronKiti.vurusTest(Epikler.baron(), p);
				}
				p.setHealth(p.getMaxHealth());
				BaronKiti.vurusTest(Epikler.baron(), p); // 7. çağrı: yetenek
				return (double) p.getHealth();
			});
			String y7 = s.computeOnServer(sv -> BaronKiti.sonYetenek);
			c.waitTicks(28); // dokunaç 1.25 sn sonra çıkar
			double[] dok = s.computeOnServer(sv -> new double[] {h7 - oyuncu(sv).getHealth(),
					com.kuzencraft.sampiyonlar.champion.KitleKontrol.havadaMi(oyuncu(sv)) || !oyuncu(sv).onGround() ? 1 : 0});
			System.out.println("[EPIK] y7=" + y7 + " havada=" + dok[1]);
			kontrol("6 vurustan sonra yetenek: dokunac (hasar + havaya)", dok[0], "dokunac".equals(y7) && dok[0] > 150 && dok[1] == 1);
			c.takeScreenshot("epik-baron-dokunac");
			c.waitTicks(30);
			// Döngü: dokunaçtan sonra asit havuzu; sonra biçim yeteneği (Avcı: anlık canın %20'si şimşek)
			String[] dongu = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				String[] r = new String[2];
				for (int k = 0; k < 2; k++) {
					for (int i = 0; i < 7; i++) {
						p.setHealth(p.getMaxHealth());
						BaronKiti.vurusTest(Epikler.baron(), p);
					}
					r[k] = BaronKiti.sonYetenek;
				}
				p.setHealth(p.getMaxHealth());
				return r;
			});
			double hAvci = s.computeOnServer(sv -> (double) oyuncu(sv).getHealth());
			c.waitTicks(20); // şimşek 0.7 sn sonra
			double avci = s.computeOnServer(sv -> hAvci - oyuncu(sv).getHealth());
			System.out.println("[EPIK] dongu=" + java.util.Arrays.toString(dongu));
			kontrol("dongu: dokunac -> asit havuzu -> bicim (avci)", 0, "asitHavuzu".equals(dongu[0]) && "avci".equals(dongu[1]));
			kontrol("avci simsegi: anlik canin %20'si buyu (direncle)", avci, avci > hAvci * 0.2 * 0.6 && avci < hAvci * 0.2 + 1);
			c.waitTicks(60);

			// --- Baron kiti minyonlara da işler: vuruş + aşınma (minyonun direnci düşer) ---
			Minyon[] bm = new Minyon[1];
			double[] bmin = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.teleportTo(10.5, -60, -18.5);
				bm[0] = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.KUSATMA, Mac.oyunSuresi());
				bm[0].snapTo(11.5, -60, -24.5, 0, 0);
				double h0 = bm[0].getHealth(), once = Hasar.sonMiktar(p, bm[0], 100, Hasar.Tur.FIZIKSEL), pa = BaronKiti.asinma(p);
				BaronKiti.vurusTest(Epikler.baron(), bm[0]);
				return new double[] {BaronKiti.asinma(bm[0]), h0 - bm[0].getHealth(), Hasar.sonMiktar(p, bm[0], 100, Hasar.Tur.FIZIKSEL) - once,
						BaronKiti.asinma(p) - pa};
			});
			kontrol("baron minyona vurur ve asindirir (oyuncuya degil, en az asinmali en yakin)", bmin[0], bmin[0] >= 1 && bmin[1] > 0 && bmin[3] == 0);
			kontrol("asinmis minyon daha cok hasar alir", bmin[2], bmin[2] > 0.1);
			s.runOnServer(sv -> bm[0].discard());

			// --- Hedef seçimi (wiki: her vuruşta "nearest unit"): ilk vuran uzaktaki şampiyona kilitli kalmaz ---
			com.kuzencraft.sampiyonlar.champion.Kukla[] yakinK = new com.kuzencraft.sampiyonlar.champion.Kukla[1];
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.teleportTo(10.5, -60, -16.5);
				p.setHealth(p.getMaxHealth());
				Hasar.ver(p, Epikler.baron(), 1, Hasar.Tur.GERCEK, false); // önce oyuncu vurur → hedefi oyuncu
				yakinK[0] = com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), new net.minecraft.world.phys.Vec3(11.5, -60, -24.5), 0, "kirmizi", false);
			});
			boolean yakinaVurdu = false;
			for (int i = 0; i < 50 && !yakinaVurdu; i++) {
				c.waitTicks(2);
				oyuncuyuDoldur();
				yakinaVurdu = s.computeOnServer(sv -> BaronKiti.bakisAltinda(yakinK[0]) && Epikler.baron().hedef() == yakinK[0]);
			}
			kontrol("baron her vurusta en yakin birimi secer (ilk vurana kilitlenmez)", 0, yakinaVurdu);
			s.runOnServer(sv -> yakinK[0].discard());
			s.runCommand("tp @p 10.5 -60 30.5");
			c.waitTicks(130);

			// --- Gecikmeli Evrim: savaştan 30 sn çıkmadan seviye atlamaz ---
			int[] ev0 = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				AbilityManager.durum(p).statlar.seviye = 15;
				Hasar.ver(p, Epikler.baron(), 1, Hasar.Tur.GERCEK, false);
				p.teleportTo(10.5, -60, 30.5);
				return new int[] {Epikler.baron().seviye()};
			});
			c.waitTicks(45);
			int evErken = s.computeOnServer(sv -> Epikler.baron().seviye());
			Mac.oyunSuresiAyarla(Mac.oyunSuresi() + 31 * 20);
			c.waitTicks(25);
			double[] evGec = s.computeOnServer(sv -> new double[] {Epikler.baron().seviye(), Epikler.baron().getMaxHealth()});
			kontrol("gecikmeli evrim: savastan hemen sonra seviye atlamaz (11)", evErken, ev0[0] == 11 && evErken == 11);
			kontrol("gecikmeli evrim: 30 sn savas disi -> ortalama seviye (15), can artti", evGec[0], evGec[0] == 15 && evGec[1] > 17791.75 + 1);
			s.runOnServer(sv -> AbilityManager.durum(oyuncu(sv)).statlar.seviye = 1);
			// --- Varlık: Baron'un gövdesine giren şampiyon önüne itilir ---
			s.runCommand("tp @p 10.5 -60 -30.5");
			c.waitTicks(12);
			double varlik = s.computeOnServer(sv -> oyuncu(sv).getZ());
			kontrol("varlik: govdesindeki sampiyon onune itilir", varlik, varlik > -30.5 + 0.5);
			s.runCommand("tp @p 10.5 -60 30.5");
			c.waitTicks(130);
			s.runCommand("tp @p 10.5 -60 -20.5");
			c.waitTicks(3);

			// --- Baron çukuru biçimi (Her Gören: tünel + mor zemin) Baron ölünce geri konur; çökmeye karşı dosyada ---
			int[] cukurOnce = s.computeOnServer(sv -> {
				EjderBolgesi.baronCukuruTest(Epikler.baron(), "herGoren");
				boolean dosya = java.nio.file.Files.exists(sv.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("sampiyonlar_ejder_bolgesi.nbt"));
				return new int[] {EjderBolgesi.baronDegisenBlok(), morZemin(sv), dosya ? 1 : 0};
			});
			kontrol("her goren: cukurun zemini mor (purpur), kayit dosyada", cukurOnce[1], cukurOnce[0] > 0 && cukurOnce[1] > 0 && cukurOnce[2] == 1);
			// --- Baron Eli: +250 altın, +650 TP, +12 SG, +20 YG (20. dk), geri çağırma 4 sn ---
			double[] el = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setHealth(p.getMaxHealth());
				Statlar st = AbilityManager.durum(p).statlar;
				Mac.Istatistik ist = Mac.istatistik(p);
				int a0 = ist.altin;
				double ap0 = st.ap();
				EpikCanavar b = Epikler.baron();
				b.setHealth(1);
				Hasar.ver(p, b, 100, Hasar.Tur.GERCEK, true);
				return new double[] {ist.altin - a0, Epikler.baronEli(p) ? 1 : 0, st.bonus("ad"), st.ap() - ap0, GeriCagir.sureTick(p),
						BaronKiti.asinma(p), Mac.oyunSuresi() / 1200.0};
			});
			kontrol("baron: +250 altin (100 + 150), Baron Eli var", el[0], el[0] == 250 && el[1] == 1);
			// 20. dk +20 → 40. dk +80 YG (o anki dakika); cehennem yükü YG'yi %3 artırır
			double ygBek = Math.round(20 + 60 * Math.max(0, Math.min(1, (el[6] - 20) / 20))) * 1.03;
			kontrol("baron eli: +20 YG (20. dk'dan dakikaya gore, cehennem %3 ile)", el[3], Math.abs(el[3] - ygBek) < 0.05);
			kontrol("baron eli: geri cagirma 4 sn", el[4], el[4] == 80);
			kontrol("baron olunce asinma kalkti", el[5], el[5] == 0);
			int[] cukurSonra = s.computeOnServer(sv -> new int[] {EjderBolgesi.baronDegisenBlok(), morZemin(sv)});
			kontrol("baron olunce cukurun mor zemini/tuneli geri kondu", cukurSonra[1], cukurSonra[0] == 0 && cukurSonra[1] == 0);

			// --- Baron Eli minyonları (wiki Hand of Baron): 600 birimde güçlenir; menzil/SG/boy, hasar azaltma ---
			List<Minyon> ml = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Minyonlar.testSeviyeFarki(0); // itme güçlendirmesi (küçük eksikler) ölçümü karıştırmasın
				List<Minyon> l = new ArrayList<>();
				Minyon.Tur[] t = Minyon.Tur.values();
				for (int i = 0; i < t.length; i++) {
					Minyon m = Minyonlar.dogur(sv, "mavi", "orta", t[i], Mac.oyunSuresi());
					m.snapTo(p.getX() + 2 + i, p.getY(), p.getZ() + 1, 0, 0);
					l.add(m);
				}
				return l;
			});
			double[] menzil0 = s.computeOnServer(sv -> new double[] {ml.get(1).menzilBlok(), ml.get(2).menzilBlok()});
			c.waitTicks(15);
			double[] mg = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Minyon yakin = ml.get(0), buyucu = ml.get(1), kusatma = ml.get(2), sup = ml.get(3);
				Minyonlar.testSeviyeFarki(0); // saniyede bir yeniden hesaplanır; ölçüm anında itme güçlendirmesi olmasın
				Minyon r = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, Mac.oyunSuresi());
				r.snapTo(p.getX() + 30, p.getY(), p.getZ(), 0, 0);
				Minyon yalin = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.BUYUCU, Mac.oyunSuresi()); // güçlenmemiş eşi
				double minyonSg = buyucu.saldiriHasari(r) - yalin.saldiriHasari(r);
				yalin.discard();
				double dk = Mac.oyunSuresi() / 1200.0, azBek = 100 * (1 - (0.5 + 0.08 * Math.max(0, dk - 20) / 10));
				double hepsi = 1;
				for (Minyon m : ml) if (!BaronEliMinyon.guclu(m)) hepsi = 0;
				double[] sonuc = {hepsi, minyonSg, (buyucu.menzilBlok() - menzil0[0]) / LolVeri.blok(1), (kusatma.menzilBlok() - menzil0[1]) / LolVeri.blok(1),
						yakin.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE),
						Hasar.sonMiktar(p, buyucu, 100, Hasar.Tur.FIZIKSEL), Hasar.sonMiktar(p, kusatma, 100, Hasar.Tur.FIZIKSEL),
						sup.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE), azBek,
						Hasar.sonMiktar(p, buyucu, 100, Hasar.Tur.GERCEK)};
				r.discard();
				return sonuc;
			});
			kontrol("baron eli: 600 birimdeki dost minyonlar guclendi", mg[0], mg[0] == 1);
			kontrol("baron eli: buyucu minyon +20 SG", mg[1], Math.abs(mg[1] - 20) < 0.01);
			kontrol("baron eli: buyucu +100, kusatma +750 menzil", mg[3], Math.abs(mg[2] - 100) < 0.5 && Math.abs(mg[3] - 750) < 0.5);
			kontrol("baron eli: yakin minyon %30, super %15 buyuk", mg[4], Math.abs(mg[4] - 0.55 * 1.3) < 0.01 && Math.abs(mg[7] - 0.95 * 1.15) < 0.01);
			kontrol("baron eli: 20. dk buyucu sampiyondan %50 az, kusatma azaltmasiz, gercek 100", mg[5],
					Math.abs(mg[5] - mg[8]) < 0.01 && mg[8] > 49 && Math.abs(mg[6] - 100) < 0.01 && Math.abs(mg[9] - 100) < 0.01);
			double dk30 = s.computeOnServer(sv -> {
				int once = Mac.oyunSuresi();
				Mac.oyunSuresiAyarla(30 * 1200);
				double v = Hasar.sonMiktar(oyuncu(sv), ml.get(1), 100, Hasar.Tur.FIZIKSEL);
				Mac.oyunSuresiAyarla(once);
				return v;
			});
			kontrol("baron eli: 30. dk %58 azaltma", dk30, Math.abs(dk30 - 42) < 0.01);
			c.takeScreenshot("epik-baron-eli-minyon");
			s.runOnServer(sv -> Minyonlar.sifirla());

			// --- Mor Larvalar (Voidgrubs): seviye 7 canı 2269, savunma iyileşmesi, sürü, Larva Dokunuşu ---
			double[] lv = s.computeOnServer(sv -> {
				Larvalar.dogurTest(sv);
				List<EpikCanavar> l = new ArrayList<>(Larvalar.larvalar());
				ServerPlayer p = oyuncu(sv);
				p.teleportTo(10.5, -60, -24.5);
				int a0 = Mac.istatistik(p).altin;
				double can = l.get(0).getMaxHealth();
				l.get(1).setHealth(1000);
				l.get(0).setHealth(1);
				Hasar.ver(p, l.get(0), 100, Hasar.Tur.GERCEK, true);
				return new double[] {l.size(), can, Mac.istatistik(p).altin - a0, Larvalar.yuk("mavi"), l.get(1).getHealth()};
			});
			kontrol("larva: 3 larva, seviye 7 cani 2269", lv[1], lv[0] == 3 && Math.abs(lv[1] - 2269) < 0.5);
			kontrol("larva: +30 altin, Larva Dokunusu 1", lv[2], lv[2] == 30 && lv[3] == 1);
			// 1000 + %30 × 2269 + %30 × 1269 = 2061.4
			kontrol("larva savunmasi: kalanlar iyilesti (2061.4)", lv[4], Math.abs(lv[4] - 2061.4) < 1);
			s.runOnServer(sv -> Hasar.ver(oyuncu(sv), Larvalar.larvalar().get(0), 10, Hasar.Tur.GERCEK, true));
			c.waitTicks(4);
			int kiymik = s.computeOnServer(sv -> sv.overworld().getEntitiesOfClass(EpikCanavar.class,
					new net.minecraft.world.phys.AABB(-10, -70, -60, 40, -40, 0), EpikCanavar::kiymik).size());
			kontrol("larva suru: savasa girince 4 kiymik", kiymik, kiymik == 4);
			c.takeScreenshot("epik-larva");
			// Larva Dokunuşu: yapıya vuruş 4 sn yanma; 3 yükte Larva Açlığı kıymığı
			double[] dk = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Kule k = Sampiyonlar.KULE.create(sv.overworld(), net.minecraft.world.entity.EntitySpawnReason.EVENT);
				k.snapTo(p.getX() + 4, p.getY(), p.getZ() + 4, 0, 0);
				k.kur(VadiYapisi.Tur.DIS, "kirmizi", "orta", 5000, 0, 0);
				sv.overworld().addFreshEntity(k);
				sv.getScoreboard().addPlayerToTeam(k.getScoreboardName(), com.kuzencraft.sampiyonlar.champion.Takimlar.takim(sv.getScoreboard(), "kirmizi"));
				kuleTest = k;
				Hasar.ver(p, k, 50, Hasar.Tur.GERCEK, true);
				return new double[] {Larvalar.yaniyor(k) ? 1 : 0, k.getHealth()};
			});
			c.waitTicks(40);
			double yanma = s.computeOnServer(sv -> dk[1] - kuleTest.getHealth());
			kontrol("larva dokunusu: yapiya vurus yanma birakir (2 sn'de hasar)", yanma, dk[0] == 1 && yanma > 0);
			double[] ac = s.computeOnServer(sv -> {
				Larvalar.yukVer("mavi", 3);
				Hasar.ver(oyuncu(sv), kuleTest, 10, Hasar.Tur.GERCEK, true);
				var l = Larvalar.kiymiklar();
				return new double[] {l.size(), l.isEmpty() ? 0 : l.getFirst().getMaxHealth()};
			});
			kontrol("larva acligi: 3 yukte yapiya vurunca dost kiymik", ac[0], ac[0] == 1 && ac[1] > 400);
			c.waitTicks(10);
			c.takeScreenshot("epik-larva-acligi");
			s.runOnServer(sv -> {
				for (EpikCanavar l : new ArrayList<>(Larvalar.larvalar())) l.discard();
				for (var k : new ArrayList<>(Larvalar.kiymiklar())) k.discard();
			});

			// --- Çukur Gözcüsü (Rift Herald): seviye 9 canı 11718, göz %12, ödül, Gözcü Gözü, paralı Gözcü ---
			double[] gz = s.computeOnServer(sv -> {
				Gozcu.dogurTest(sv);
				EpikCanavar g = Gozcu.gozcu();
				ServerPlayer p = oyuncu(sv);
				net.minecraft.world.phys.Vec3 v = g.getViewVector(1.0F);
				p.teleportTo(g.getX() - v.x * 3, g.getY(), g.getZ() - v.z * 3);
				double can = g.getMaxHealth(), once = g.getHealth();
				Hasar.ver(p, g, 100, Hasar.Tur.FIZIKSEL, true);
				double ilk = once - g.getHealth();
				once = g.getHealth();
				Hasar.ver(p, g, 100, Hasar.Tur.FIZIKSEL, true);
				return new double[] {can, ilk, once - g.getHealth()};
			});
			kontrol("gozcu: seviye 9 cani 11718", gz[0], Math.abs(gz[0] - 11718) < 0.5);
			// 100 fiziksel (zırh 87.92 → 53.2) + göz %12 × 11718 = 1406.2 gerçek; göz kapanınca yalnızca 53.2
			kontrol("gozcu gozu: arkadan vurus +%12 en yuksek can gercek, sonra kapanir", gz[1], Math.abs(gz[1] - 1459.4) < 2 && Math.abs(gz[2] - 53.2) < 1);
			double[] zayif = s.computeOnServer(sv -> {
				Minyon m = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, Mac.oyunSuresi());
				double r1 = Gozcu.gozcu().zayifCarpani(m), r2 = Gozcu.gozcu().zayifCarpani(oyuncu(sv));
				m.discard();
				return new double[] {r1, r2};
			});
			kontrol("gozcu: sampiyon disina %50 fazla (Cull the Weak)", zayif[0], zayif[0] == 1.5 && zayif[1] == 1);
			c.waitTicks(10);
			c.takeScreenshot("epik-gozcu");
			double[] go = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				// Seçili tuş eşyası Kâhin Merceği (2 şarj): göz yuvayı geçici alır, kullanılınca mercek döner
				Mac.istatistik(p).esyalar.set(com.kuzencraft.sampiyonlar.mac.Totemler.YUVA, com.kuzencraft.sampiyonlar.mac.KahinMercegi.ID);
				Mac.istatistik(p).adetler[com.kuzencraft.sampiyonlar.mac.Totemler.YUVA] = 2;
				int a0 = Mac.istatistik(p).altin;
				EpikCanavar g = Gozcu.gozcu();
				g.setHealth(1);
				Hasar.ver(p, g, 100, Hasar.Tur.GERCEK, true);
				p.teleportTo(p.getX() + 12, p.getY(), p.getZ()); // göz çukurun ortasında doğar: dibinde durursa hemen alır
				return new double[] {Mac.istatistik(p).altin - a0, Gozcu.gozYeri() == null ? 1 : 0};
			});
			c.waitTicks(36); // göz 1.66 sn sonra oluşur
			double gy = s.computeOnServer(sv -> {
				net.minecraft.world.phys.Vec3 y = Gozcu.gozYeri();
				if (y != null) oyuncu(sv).teleportTo(y.x, y.y, y.z);
				// Göz çukurun ortasında (kullanıcı, 15 Kasım 2026)
				var cukur = com.kuzencraft.sampiyonlar.mac.VadiNoktalari.get(sv).baronCukuru();
				return y == null ? 0 : cukur != null && Math.abs(y.x - cukur.x) < 0.01 && Math.abs(y.z - cukur.z) < 0.01 ? 1 : 2;
			});
			c.waitTicks(3);
			boolean sahip = s.computeOnServer(sv -> oyuncu(sv).getUUID().equals(Gozcu.gozSahibi()));
			kontrol("gozcu: +100 altin, goz 1.66 sn sonra cukurun ortasinda, ustunden gecen alir", gy, go[0] == 100 && go[1] == 1 && gy == 1 && sahip);

			// Test kulesi uzaklaşsın: oyuncuya vurursa "savaşta" sayılır ve göz 3 sn bekler (aşağıda ayrıca ölçülüyor)
			s.runOnServer(sv -> kuleTest.snapTo(200.5, -60, 200.5, 0, 0));
			// --- Gözcü Gözü eşyası (LoL Eye of the Herald): totem yuvasına geçer, 240 sn; " tuşu → 1 sn döküm, 350 birim önde 5 sn ezilir ---
			Object[] yv = s.computeOnServer(sv -> new Object[] {Mac.istatistik(oyuncu(sv)).esyalar.get(com.kuzencraft.sampiyonlar.mac.Totemler.YUVA),
					Gozcu.kalanSn(oyuncu(sv))});
			int kalanSn = (Integer) yv[1];
			kontrol("gozcu gozu totem yuvasina gecti, 240 sn", kalanSn, Gozcu.GOZ.equals(yv[0]) && kalanSn >= 238 && kalanSn <= 240);
			c.waitTicks(15);
			var hud = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.EsyaHud.durum);
			kontrol("HUD: totem yuvasinda goz ve kalan sure", hud.totemDolum(), Gozcu.GOZ.equals(hud.totem()) && hud.totemDolum() >= 237);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("epik-gozcu-gozu-yuva");
			// Göz yuvadayken dükkânda tuş eşyası değişir: yuvada göz kalır, göz bitince seçilen döner
			s.runCommand("tp @p 0.5 -60 0.5");
			c.waitTicks(3);
			String[] gd = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				String a = String.valueOf(com.kuzencraft.sampiyonlar.mac.Totemler.degistir(p, com.kuzencraft.sampiyonlar.mac.Totemler.GIZLI));
				String yuva = Mac.istatistik(p).esyalar.get(com.kuzencraft.sampiyonlar.mac.Totemler.YUVA);
				String secili = com.kuzencraft.sampiyonlar.mac.Totemler.seciliTusEsyasi(p);
				String b = String.valueOf(com.kuzencraft.sampiyonlar.mac.Totemler.degistir(p, com.kuzencraft.sampiyonlar.mac.KahinMercegi.ID));
				return new String[] {a, yuva, secili, b, com.kuzencraft.sampiyonlar.mac.Totemler.seciliTusEsyasi(p)};
			});
			kontrol("gozcu gozu yuvadayken tus esyasi degisir, yuvada goz kalir", 0, gd[0].equals("null") && Gozcu.GOZ.equals(gd[1])
					&& gd[2].equals("gizli_totem") && gd[3].equals("null") && gd[4].equals("kahin_mercegi"));
			s.runCommand("tp @p -100.5 -60 -100.5 -90 0"); // +x yönüne bak, yakında düşman birimi olmayan köşe (kuledeki Larva Dokunuşu yanması da oyuncu adına
			// hasar sayılır: bitip üstünden 3 sn geçsin, yoksa "minyon dışı savaş" beklemesi doğru olarak kullanımı erteler)
			c.waitTicks(100);
			c.getInput().pressKey(o -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.TOTEM_TUSU);
			c.waitTicks(4);
			boolean dokum = s.computeOnServer(sv -> Gozcu.dokumde());
			c.waitTicks(20);
			double[] ez = s.computeOnServer(sv -> {
				net.minecraft.world.phys.Vec3 y = Gozcu.ezilmeYeri();
				String yuva = Mac.istatistik(oyuncu(sv)).esyalar.get(com.kuzencraft.sampiyonlar.mac.Totemler.YUVA);
				return y == null ? new double[] {0, 0, 0} : new double[] {(y.x + 100.5) / LolVeri.blok(1), Math.abs(y.z + 100.5),
						"kahin_mercegi".equals(yuva) && Mac.istatistik(oyuncu(sv)).adetler[com.kuzencraft.sampiyonlar.mac.Totemler.YUVA] == 2
								&& Gozcu.gozSahibi() == null ? 1 : 0};
			});
			kontrol("gozcu gozu: tusla 1 sn dokum, baktigi yonde 350 birim onde ezilir", ez[0], dokum && Math.abs(ez[0] - 350) < 10 && ez[1] < 0.2);
			kontrol("gozcu gozu kullanilinca yuvaya secili tus esyasi (kahin mercegi, 2 sarj) doner", ez[2], ez[2] == 1);
			boolean erkenParali = s.computeOnServer(sv -> Gozcu.parali() == null);
			c.takeScreenshot("epik-gozcu-gozu-ezilme");
			// döküm 1 sn (ölçümden önce bitti) + ezilme 5 sn: doğduğu tick'te ölç (sonra yürümeye başlar)
			c.waitTicks(5 * 20 - 10);
			for (int i = 0; i < 30 && s.computeOnServer(sv -> Gozcu.parali() == null); i++) c.waitTicks(1);
			double[] pd = s.computeOnServer(sv -> {
				GozcuParali m = Gozcu.parali();
				return m == null ? new double[] {-1} : new double[] {Math.hypot(m.getX() - (-100.5 + LolVeri.blok(350)), m.getZ() + 100.5)};
			});
			kontrol("gozcu gozu: 5 sn ezilince parali Gozcu orada dogar", pd[0], erkenParali && pd[0] >= 0 && pd[0] < 1.5);
			c.takeScreenshot("epik-gozcu-gozu-dogdu");
			s.runOnServer(sv -> {
				if (Gozcu.parali() != null) Gozcu.parali().discard();
			});

			// Savaştayken (minyon dışı) 3 sn bekleme; süre dolunca kendiliğinden kullanılır
			String savasta = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Gozcu.gozVer(p);
				Epikler.savasKaydi(p, p.damageSources().playerAttack(p));
				return Gozcu.gozKullan(p);
			});
			kontrol("gozcu gozu: savastayken 3 sn bekler", savasta == null ? 0 : 1, savasta != null && !s.computeOnServer(sv -> Gozcu.dokumde()));
			s.runOnServer(sv -> Gozcu.kalanTest(1));
			c.waitTicks(3);
			double[] kendi = s.computeOnServer(sv -> {
				GozcuParali m = Gozcu.parali();
				ServerPlayer p = oyuncu(sv);
				double r = m == null ? -1 : Math.hypot(m.getX() - p.getX(), m.getZ() - p.getZ());
				if (m != null) m.discard();
				return new double[] {r, Gozcu.gozSahibi() == null ? 1 : 0};
			});
			kontrol("gozcu gozu: 240 sn dolunca kendiliginden, sahibinin yerinde", kendi[0], kendi[0] >= 0 && kendi[0] < 1.5 && kendi[1] == 1);
			double[] pr = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.teleportTo(20.5, -60, 20.5); // orta koridor (mavi → kırmızı nexus çizgisi)
				GozcuParali m = Gozcu.cagir(p);
				Kule k = kuleTest;
				k.setHealth(k.getMaxHealth());
				k.snapTo(26.5, -60, 26.5, 0, 0);
				return new double[] {m.getMaxHealth(), k.getHealth()};
			});
			kontrol("parali gozcu: seviye 9 cani 4319.8", pr[0], Math.abs(pr[0] - 4319.8) < 0.5);
			for (int i = 0; i < 7; i++) {
				c.waitTicks(10);
				s.runOnServer(sv -> {
					GozcuParali m = Gozcu.parali();
					if (m != null) System.out.println("[EPIK] parali " + m.position() + " hedef=" + m.hedef() + " hazir=" + m.hazirlaniyor() + " atilma="
							+ m.atilmaSayisi() + " can=" + m.getHealth() + " kule=" + kuleTest.position() + " " + kuleTest.getHealth() + " donuyor=" + m.donuyor());
				});
			}
			c.takeScreenshot("epik-parali-gozcu");
			double[] at = s.computeOnServer(sv -> {
				GozcuParali m = Gozcu.parali();
				return m == null ? new double[] {0, 0, 0} : new double[] {m.atilmaSayisi(), m.getHealth() / m.getMaxHealth(), pr[1] - kuleTest.getHealth()};
			});
			kontrol("parali gozcu atilmasi: yapiya 3000 gercek, kendi caninin %66'si gider", at[2], at[0] == 1 && at[1] < 0.4 && at[2] >= 2999);

			// --- Paralı Gözcü: vuruşu öndeki rakip minyonları iter ---
			double itme = s.computeOnServer(sv -> {
				GozcuParali m = Gozcu.parali();
				kuleTest.snapTo(200.5, -60, 200.5, 0, 0);
				Minyon r = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, Mac.oyunSuresi());
				r.snapTo(m.getX() + 1.5, m.getY(), m.getZ(), 0, 0);
				r.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
				m.saldiriHasari(r);
				double v = r.getDeltaMovement().horizontalDistance();
				r.discard();
				return v;
			});
			kontrol("parali gozcu vurusu ondeki rakip minyonu iter", itme, itme > 0.2);
			c.waitTicks(30);
			// --- Gözcü binicisi (rodeo): sağ tıkla bin, bakılan yöne koş; duvarda dur, %13.2 can ---
			double[] bn = s.computeOnServer(sv -> {
				GozcuParali m = Gozcu.parali();
				m.setHealth(m.getMaxHealth());
				m.snapTo(Math.floor(m.getX()) + 0.5, -60, Math.floor(m.getZ()) + 0.5, -90, 0);
				return new double[] {m.binebilir(oyuncu(sv)) ? 1 : 0, m.getX(), m.getZ()};
			});
			kontrol("rodeo: dost sampiyon binebilir", bn[0], bn[0] == 1);
			s.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f -60 %.2f -90 0", bn[1] - 2, bn[2]));
			s.runCommand(String.format(java.util.Locale.ROOT, "fill %d -60 %d %d -57 %d stone", (int) Math.floor(bn[1]) + 8, (int) Math.floor(bn[2]) - 3,
					(int) Math.floor(bn[1]) + 8, (int) Math.floor(bn[2]) + 3));
			c.waitTicks(3);
			s.runOnServer(sv -> Gozcu.parali().kosuTest(oyuncu(sv), new net.minecraft.world.phys.Vec3(1, 0, 0)));
			c.waitTicks(3);
			double[] k0 = s.computeOnServer(sv -> new double[] {Gozcu.parali().sirtta(oyuncu(sv)) && oyuncu(sv).distanceTo(Gozcu.parali()) < 3 ? 1 : 0, Gozcu.parali().getX(),
					Gozcu.parali().getHealth()});
			c.waitTicks(20);
			double[] k1 = s.computeOnServer(sv -> new double[] {Gozcu.parali().kosuyor() ? 1 : 0, Gozcu.parali().getX()});
			double kosuHizi = (k1[1] - k0[1]) / LolVeri.blok(1); // birim/sn (ilk saniye 150 → ~198)
			kontrol("rodeo: binici sirtinda, Gozcu kosuyor", k0[0], k0[0] == 1 && k1[0] == 1);
			kontrol("rodeo: ilk saniye hizi 150-200 birim/sn", kosuHizi, kosuHizi > 120 && kosuHizi < 230);
			c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			c.waitTicks(2);
			c.takeScreenshot("epik-gozcu-rodeo");
			c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
			for (int i = 0; i < 12 && s.computeOnServer(sv -> Gozcu.parali().kosuyor()); i++) c.waitTicks(10);
			double[] dv = s.computeOnServer(sv -> new double[] {Gozcu.parali().kosuyor() ? 1 : 0, Gozcu.parali().binici() == null ? 1 : 0,
					Gozcu.parali().getHealth() / k0[2], Gozcu.parali().rodeoHazir() ? 1 : 0});
			kontrol("rodeo: duvara carpinca durur, binici iner", dv[0], dv[0] == 0 && dv[1] == 1);
			kontrol("rodeo: duvarda Gozcu anlik caninin %13.2'sini kaybeder", dv[2], Math.abs(dv[2] - 0.868) < 0.01 && dv[3] == 0);
			// --- Sürüş akıcılığı (kullanıcı: "çok titreşimli, at sürer gibi olsun") ve bakışla yönlendirme ---
			// Gerçek binme: istemcide oyuncu Gözcü'nün yolcusu; ardışık tick'lerde kamera (göz) konumu düzgün ilerler (sıçramaz).
			s.runOnServer(sv -> {
				GozcuParali m = Gozcu.parali();
				m.setHealth(m.getMaxHealth());
				m.snapTo(bn[1], -60, bn[2] - 6, 0, 0);
			});
			s.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f -60 %.2f 0 0", bn[1], bn[2] - 8)); // +z'ye bakar
			c.waitTicks(3);
			s.runOnServer(sv -> Gozcu.parali().kosuTest(oyuncu(sv), new net.minecraft.world.phys.Vec3(0, 0, 1)));
			c.waitTicks(4);
			boolean istemciYolcu = c.computeOnClient(mc -> mc.player.getVehicle() instanceof GozcuParali);
			java.util.List<double[]> kamera = new ArrayList<>();
			for (int i = 0; i < 24; i++) {
				c.waitTicks(1);
				kamera.add(c.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getEyeY(), mc.player.getZ()}));
			}
			double enSarsinti = 0, enAdim = 0;
			for (int i = 2; i < kamera.size(); i++) {
				double[] a = kamera.get(i - 2), b = kamera.get(i - 1), d = kamera.get(i);
				double ax = (d[0] - b[0]) - (b[0] - a[0]), ay = (d[1] - b[1]) - (b[1] - a[1]), az = (d[2] - b[2]) - (b[2] - a[2]);
				enSarsinti = Math.max(enSarsinti, Math.sqrt(ax * ax + ay * ay + az * az));
				enAdim = Math.max(enAdim, Math.hypot(d[0] - b[0], d[2] - b[2]));
			}
			double yol = Math.hypot(kamera.getLast()[0] - kamera.getFirst()[0], kamera.getLast()[2] - kamera.getFirst()[2]);
			System.out.println(String.format(java.util.Locale.ROOT, "[EPIK] rodeo kamera: yolcu=%s yol=%.2f en adim=%.3f en sarsinti=%.3f blok/tick2",
					istemciYolcu, yol, enAdim, enSarsinti));
			kontrol("rodeo: istemcide binici Gozcu'nun yolcusu (gercek binme)", istemciYolcu ? 1 : 0, istemciYolcu);
			kontrol("rodeo: surus kamerasi titremez (ardisik tick ivmesi < 0.08 blok)", enSarsinti, yol > 1 && enSarsinti < 0.08);
			// Yönlendirme: bakış -x'e dönünce koşu yönü de döner (sınırlı dönüş hızıyla)
			c.runOnClient(mc -> {
				mc.player.setYRot(90);
				mc.player.setYHeadRot(90);
			});
			c.waitTicks(12);
			double[] don = s.computeOnServer(sv -> {
				GozcuParali m = Gozcu.parali();
				return new double[] {m.kosuYonu().x, m.kosuYonu().z, m.kosuyor() ? 1 : 0};
			});
			kontrol("rodeo: binici bakisini cevirince Gozcu o yone doner", don[0], don[2] == 1 && don[0] < -0.5);
			s.runOnServer(sv -> Gozcu.parali().kosuBitirTest());
			c.waitTicks(3);
			boolean indi = c.computeOnClient(mc -> mc.player.getVehicle() == null) && s.computeOnServer(sv -> oyuncu(sv).getVehicle() == null);
			kontrol("rodeo: kosu bitince binici iner (istemci ve sunucu)", indi ? 1 : 0, indi);
			// Yapıya çarpma: atılış hasarı (ikinci: 3000 × 0.6667), binicisine 550 kalkan, 5 + 3 (Larva Dokunuşu) kıymık
			s.runCommand(String.format(java.util.Locale.ROOT, "fill %d -60 %d %d -57 %d air", (int) Math.floor(bn[1]) + 8, (int) Math.floor(bn[2]) - 3,
					(int) Math.floor(bn[1]) + 8, (int) Math.floor(bn[2]) + 3));
			double[] y0 = s.computeOnServer(sv -> {
				GozcuParali m = Gozcu.parali();
				m.setHealth(m.getMaxHealth());
				m.snapTo(bn[1], -60, bn[2], -90, 0);
				kuleTest.setHealth(kuleTest.getMaxHealth());
				kuleTest.snapTo(bn[1] + 7, -60, bn[2], 0, 0);
				return new double[] {kuleTest.getHealth(), Larvalar.kiymiklar().size(), com.kuzencraft.sampiyonlar.champion.Destek.kalkanToplami(oyuncu(sv))};
			});
			s.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f -60 %.2f -90 0", bn[1] - 2, bn[2]));
			c.waitTicks(3);
			s.runOnServer(sv -> Gozcu.parali().kosuTest(oyuncu(sv), new net.minecraft.world.phys.Vec3(1, 0, 0)));
			for (int i = 0; i < 12 && s.computeOnServer(sv -> Gozcu.parali() == null || Gozcu.parali().binici() != null); i++) c.waitTicks(10);
			double[] y1 = s.computeOnServer(sv -> new double[] {y0[0] - kuleTest.getHealth(), Larvalar.kiymiklar().size() - y0[1],
					com.kuzencraft.sampiyonlar.champion.Destek.kalkanToplami(oyuncu(sv)) - y0[2], Gozcu.parali() == null ? 0 : Gozcu.parali().atilmaSayisi()});
			// 3000 × 0.6667 = 2000.1; ölçüm penceresinde doğan kıymıklar ve Gözcü de kuleye vurabilir
			kontrol("rodeo: yapiya carpma 3000 x 0.6667 gercek", y1[0], y1[0] >= 1999 && y1[0] < 2600 && y1[3] == 2);
			kontrol("rodeo: biniciye 550 kalkan, 5 + 3 kiymik", y1[2], Math.abs(y1[2] - 550) < 1 && y1[1] == 8);
			// Çarpmadan sonra (kullanıcı: "base'ime doğru koşmaya başladı"): en yakın koridorda ileri, rakip tarafa yürür
			double[] ileri = s.computeOnServer(sv -> {
				GozcuParali m = Gozcu.parali();
				if (m == null) return new double[] {-1, 0};
				var son = m.yolSonu();
				return new double[] {Math.hypot(m.getX() - son.x, m.getZ() - son.z), Math.hypot(m.siradakiNokta().x - son.x, m.siradakiNokta().z - son.z)};
			});
			kontrol("rodeo: carpmadan sonra Gozcu kendi ussune donmez (siradaki nokta rakibe daha yakin)", ileri[1] - ileri[0],
					ileri[0] >= 0 && ileri[1] <= ileri[0] + 1);
			// Yeniden binme (wiki): vurduğu kule yıkılmadan binilemez; yıkılınca yeniden binilir
			boolean binilmez = s.computeOnServer(sv -> Gozcu.parali() != null && !Gozcu.parali().binebilir(oyuncu(sv)));
			kontrol("rodeo: kule yikilmadan yeniden binilemez", binilmez ? 1 : 0, binilmez);
			s.runOnServer(sv -> kuleTest.kill(sv.overworld()));
			c.waitTicks(10);
			boolean yenidenBin = s.computeOnServer(sv -> {
				GozcuParali m = Gozcu.parali();
				ServerPlayer p = oyuncu(sv);
				if (m == null) return false;
				p.teleportTo(m.getX() - 2, m.getY(), m.getZ());
				if (!m.rodeoHazir() || !m.binebilir(p)) return false;
				m.bin(p);
				return true;
			});
			kontrol("rodeo: vurdugu kule yikilinca yeniden binilir", yenidenBin ? 1 : 0, yenidenBin);
			c.waitTicks(25);
			boolean ikinciKosu = s.computeOnServer(sv -> Gozcu.parali() != null && Gozcu.parali().sirtta(oyuncu(sv)));
			kontrol("rodeo: ikinci binis 0.75 sn sonra sirtta", ikinciKosu ? 1 : 0, ikinciKosu);
			s.runOnServer(sv -> {
				if (Gozcu.parali() != null) Gozcu.parali().kosuBitirTest();
			});
			c.waitTicks(5);
			c.takeScreenshot("epik-gozcu-rodeo-yapi");
			s.runOnServer(sv -> {
				for (var k : new ArrayList<>(Larvalar.kiymiklar())) k.discard();
			});
			s.runOnServer(sv -> {
				if (Gozcu.parali() != null) Gozcu.parali().discard();
				kuleTest.discard();
			});

			// --- Ejderha bölgesi: cehennem (yanık zemin, korlar) — bloklar maç sonunda geri ---
			double[] bl = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				EjderBolgesi.testDonustur(sv, "cehennem");
				int blok = EjderBolgesi.degisenBlok();
				Statlar st = AbilityManager.durum(p).statlar;
				double yh0 = st.bonus("yetenekHizi");
				for (int i = 0; i < 9; i++) EjderBolgesi.korAl(p, null, Mac.oyunSuresi());
				double yh = st.bonus("yetenekHizi") - yh0, hiz = st.bonus("hareket");
				return new double[] {blok, yh, hiz, "cehennem".equals(EjderBolgesi.element()) ? 1 : 0};
			});
			kontrol("cehennem bolgesi: cukur girisi yandi (blok degisti)", bl[0], bl[3] == 1 && bl[0] > 20);
			kontrol("cehennem koru: 9 kor = +9 yetenek hizi, %150 hiz", bl[1], Math.abs(bl[1] - 9) < 0.01 && bl[2] >= 1.5);
			s.runCommand("tp @p 40.5 -57 -14.5 180 25");
			c.waitTicks(25 * 20); // ilk kor kümesi; ekran görüntüsü yanık girişi göstersin
			c.takeScreenshot("epik-bolge-cehennem");

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			int kalan = s.computeOnServer(sv -> sv.overworld().getEntitiesOfClass(EpikCanavar.class,
					new net.minecraft.world.phys.AABB(-200, -100, -200, 200, 100, 200), e -> e.isAlive()).size()); // ölüm animasyonundakiler sayılmaz
			double bonus = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).statlar.bonus("ap"));
			kontrol("mac sonu: epikler kalkti, bonuslar sifir", kalan, kalan == 0 && Math.abs(bonus) < 0.01);
			double[] geri = s.computeOnServer(sv -> new double[] {EjderBolgesi.degisenBlok(), AbilityManager.durum(oyuncu(sv)).statlar.bonus("yetenekHizi")});
			kontrol("mac sonu: bolge bloklari geri kondu, kor yuku sifir", geri[0], geri[0] == 0 && Math.abs(geri[1]) < 0.01);
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Epik testleri başarısız: " + hatalar);
	}

	private void oyuncuyuDoldur() {
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
	}

	/** Baron çukurunun (10.5, -30.5) çevresindeki purpur blokları (Her Gören'in mor zemini). */
	private static int morZemin(net.minecraft.server.MinecraftServer sv) {
		int n = 0;
		var l = sv.overworld();
		for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(-20, -62, -60, 40, -55, 0)) {
			if (l.getBlockState(p).is(net.minecraft.world.level.block.Blocks.PURPUR_BLOCK)) n++;
		}
		return n;
	}
}
