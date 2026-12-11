package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Odul;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.client.DukkanEkrani;
import com.kuzencraft.sampiyonlar.client.SecimEkrani;
import com.kuzencraft.sampiyonlar.mac.DukkanKurali;
import com.kuzencraft.sampiyonlar.mac.Oneriler;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.language.I18n;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ekonomi ve dükkan (Faz 3D): başlangıç ve pasif altın, öldürme altını, üs dışında alışverişin reddi, satın alma ve
 * istatistik, tarif indirimi, tek çizme kuralı, satış (%70), iksir (gerçek 1 tuşuyla), yetenek hızı, can çalma, dükkan ekranı
 * (LoL düzeni: Önerilen / Tüm Eşyalar, öneri verisi ve botlar, süzgeçler, arama iki dilde, ızgara/liste, seç/çift tık/sağ tık,
 * satma, Geri al, istemci kuralı = sunucu kararı, küçük ve büyük pencerede yerleşim).
 */
public class DukkanTest extends TestTabani {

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
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -45);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 135);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			int bas = s.computeOnServer(sv -> ist(sv).altin);
			kontrol("baslangic altini 500", bas, bas == 500);

			// --- Pasif altın: 1:05'ten sonra 10 sn'de 20.4 ---
			Mac.oyunSuresiAyarla(65 * 20);
			int once = s.computeOnServer(sv -> ist(sv).altin);
			c.waitTicks(200);
			int pasif = s.computeOnServer(sv -> ist(sv).altin) - once;
			kontrol("pasif altin 10 sn'de ~20.4", pasif, pasif == 20 || pasif == 21);
			int[] oldurme = s.computeOnServer(sv -> new int[] {Dukkan.oldurmeAltini(1), Dukkan.oldurmeAltini(10), Dukkan.oldurmeAltini(18)});
			kontrol("oldurme altini 300 / 340 / 420", oldurme[1], oldurme[0] == 300 && oldurme[1] == 340 && oldurme[2] == 420);

			// --- Ödül (wiki Champion gold bounties V26.03) ---
			int[] odul = s.computeOnServer(sv -> {
				Mac.Istatistik x = new Mac.Istatistik();
				Odul.macBasi(x);
				int[] r = new int[12];
				r[0] = Odul.oldurmeOdulu(x, 1);                                   // 300
				Odul.savas(x, 0);
				Odul.oldurmeKazanci(x, 300, 0);                                    // +100 bekler
				Odul.tick(x, 50);
				r[1] = (int) Math.round(x.odulBirikim);                            // savaşta: 0
				Odul.tick(x, 100);
				r[2] = Odul.oldurmeOdulu(x, 1);                                   // 100 tampon: 300
				Odul.oldurmeKazanci(x, 300, 0);
				Odul.tick(x, 200);
				r[3] = Odul.oldurmeOdulu(x, 1);                                   // 400
				r[4] = Odul.tabloOdulu(x);                                         // 100
				Odul.gvKazanci(x, 400);                                            // +20
				Odul.tick(x, 300);
				r[5] = Odul.oldurmeOdulu(x, 1);                                   // 420
				Odul.olum(x, 1, 420);
				r[6] = Odul.oldurmeOdulu(x, 1);                                   // kapatma silindi: 300
				Odul.olum(x, 1, 450);
				r[7] = Odul.oldurmeOdulu(x, 1);                                   // 300 − 450/3.5 = 171
				Odul.gvKazanci(x, 70);                                             // eksideyken 1/7: +10
				Odul.tick(x, 400);
				r[8] = Odul.oldurmeOdulu(x, 1);                                   // 181
				Odul.olum(x, 1, 5000);
				r[9] = Odul.oldurmeOdulu(x, 1);                                   // en az 50
				x.odulBirikim = 1000;
				r[10] = Odul.oldurmeOdulu(x, 1);                                  // taban + 700 = 1000
				Odul.olum(x, 1, 1000);
				r[11] = Odul.oldurmeOdulu(x, 1);                                  // fazla 200 kalır: 500
				return r;
			});
			System.out.println("[DUKKAN] odul: " + java.util.Arrays.toString(odul));
			kontrol("odul: taban 300, savasta birikim bekler", odul[1], odul[0] == 300 && odul[1] == 0);
			kontrol("odul: oldurme altininin 1/3'u, ilk 100 tampon (300 -> 300 -> 400, tabloda 100)", odul[3],
					odul[2] == 300 && odul[3] == 400 && odul[4] == 100);
			kontrol("odul: minyon altininin 1/20'si (400 -> +20)", odul[5], odul[5] == 420);
			kontrol("odul: olunce kapatma silinir, sonra 1/3.5 duser (300, 171)", odul[7], odul[6] == 300 && odul[7] == 171);
			kontrol("odul: eksideyken minyon altininin 1/7'si, en az 50", odul[8], odul[8] == 181 && odul[9] == 50);
			kontrol("odul: tek oldurmede en fazla taban+700, fazlasi kalir", odul[10], odul[10] == 1000 && odul[11] == 500);

			// --- Kapatma altını bastırma (6:00 sonrası, takım üstünlüğüne göre) ve erken oyun asist azaltması ---
			double[] bastir = s.computeOnServer(sv -> {
				int dk6 = 6 * 60 * 20;
				Mac.Istatistik x = Mac.istatistik(oyuncu(sv));
				int altin = x.altin;
				java.util.List<String> esya = new ArrayList<>(x.esyalar);
				x.altin = 100;
				x.esyalar.set(0, "uzun_kilic");
				x.adetler[0] = 1;
				double deger = Dukkan.deger(x);
				x.altin = altin;
				x.esyalar.set(0, esya.get(0));
				x.adetler[0] = esya.get(0).isEmpty() ? 0 : 1;
				return new double[] {Odul.bastirma(dk6 - 1, 10000, 10000), Odul.bastirma(dk6, 10000, 10000),
						Odul.bastirma(dk6, 10500, 10000), Odul.bastirma(dk6, 11000, 10000), Odul.bastirma(dk6, 11300, 10000),
						Odul.bastirma(dk6, 12000, 10000), Odul.bastirma(dk6, 9000, 10000),
						Odul.asistCarpani(0), Odul.asistCarpani(7 * 60 * 20), Odul.asistCarpani(20 * 60 * 20), deger};
			});
			System.out.println("[DUKKAN] bastirma: " + java.util.Arrays.toString(bastir));
			kontrol("bastirma: 6:00'dan once yok, dengede %100", bastir[1], bastir[0] == 0 && bastir[1] == 1.0);
			kontrol("bastirma: kurbanin takimi onde %5 / %9.5 / %12 -> %90 / %60 / %30", bastir[3],
					bastir[2] == 0.9 && bastir[3] == 0.6 && bastir[4] == 0.3);
			kontrol("bastirma: acik ondeyse yok, gerideyse %100", bastir[5], bastir[5] == 0 && bastir[6] == 1.0);
			kontrol("asist azaltmasi: 0:00 %50, 7:00 %75, 14:00 sonrasi %100", bastir[8],
					Math.abs(bastir[7] - 0.5) < 1e-9 && Math.abs(bastir[8] - 0.75) < 1e-9 && bastir[9] == 1.0);
			kontrol("takim degeri: altin + esya fiyati (100 + 350)", bastir[10], bastir[10] == 450);

			// --- Üs dışında alışveriş yok ---
			s.runCommand("tp @p 25.5 -60 25.5");
			c.waitTicks(3);
			String disarida = s.computeOnServer(sv -> Dukkan.satinAl(oyuncu(sv), "uzun_kilic"));
			kontrol("us disinda alisveris reddedildi", disarida == null ? 0 : 1, disarida != null);
			// --- Tuş eşyası (LoL Trinket): yalnız dükkânda, bedava; şarj ve dolum sayacı korunur ---
			String tusDisarida = s.computeOnServer(sv -> Dukkan.satinAl(oyuncu(sv), com.kuzencraft.sampiyonlar.mac.KahinMercegi.ID));
			s.runCommand("tp @p 0.5 -60 0.5");
			c.waitTicks(3);
			String[] tus = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				int y = com.kuzencraft.sampiyonlar.mac.Totemler.YUVA;
				int altin0 = ist(sv).altin, sarj0 = ist(sv).adetler[y], dolum0 = com.kuzencraft.sampiyonlar.mac.Totemler.dolumSn(p);
				String a = Dukkan.satinAl(p, com.kuzencraft.sampiyonlar.mac.KahinMercegi.ID);
				String yuva1 = ist(sv).esyalar.get(y);
				int sarj1 = ist(sv).adetler[y], dolum1 = com.kuzencraft.sampiyonlar.mac.Totemler.dolumSn(p);
				String zaten = Dukkan.satinAl(p, com.kuzencraft.sampiyonlar.mac.KahinMercegi.ID);
				String gozcu = Dukkan.satinAl(p, "gozcu_gozu");
				String geri = Dukkan.satinAl(p, com.kuzencraft.sampiyonlar.mac.Totemler.GIZLI);
				String yuva2 = ist(sv).esyalar.get(y);
				Dukkan.satinAl(p, com.kuzencraft.sampiyonlar.mac.KahinMercegi.ID); // ekran görüntüsü için mercekte kalsın
				return new String[] {String.valueOf(a), yuva1, sarj0 + "/" + sarj1, dolum0 + "/" + dolum1, String.valueOf(zaten), String.valueOf(gozcu),
						String.valueOf(geri), yuva2, String.valueOf(altin0 - ist(sv).altin)};
			});
			System.out.println("[DUKKAN] tus esyasi: " + String.join(" | ", tus));
			kontrol("tus esyasi: us disinda degistirilemez", tusDisarida == null ? 0 : 1, tusDisarida != null);
			kontrol("tus esyasi: dukkanda kahin mercegine gecti, sarj ve dolum korundu, bedava", 0,
					tus[0].equals("null") && tus[1].equals("kahin_mercegi") && tus[2].equals("1/1") && tus[3].split("/")[0].equals(tus[3].split("/")[1])
							&& tus[8].equals("0"));
			kontrol("tus esyasi: ayni esya yine secilmez, gozcu gozu alinmaz, gizli totem'e geri doner", 0,
					!tus[4].equals("null") && !tus[5].equals("null") && tus[6].equals("null") && tus[7].equals("gizli_totem"));

			// --- Satın alma: Uzun Kılıç → +10 SG, -350 altın ---
			double[] kilic = s.computeOnServer(sv -> {
				ist(sv).altin = 5000;
				double ad0 = st(sv).ad();
				String h = Dukkan.satinAl(oyuncu(sv), "uzun_kilic");
				return new double[] {h == null ? 1 : 0, st(sv).ad() - ad0, 5000 - ist(sv).altin};
			});
			kontrol("uzun kilic: +10 SG, 350 altin", kilic[1], kilic[0] == 1 && Math.abs(kilic[1] - 10) < 0.01 && kilic[2] == 350);

			// --- Tarif: Yakut (400) varken Dev Kemer 500; toplam can +350 ---
			double[] tarif = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				double can0 = st(sv).maxCan();
				Dukkan.satinAl(p, "yakut");
				int fiyat = Dukkan.fiyat("dev_kemer", ist(sv).esyalar.subList(0, 6));
				int altin0 = ist(sv).altin;
				Dukkan.satinAl(p, "dev_kemer");
				long yakut = ist(sv).esyalar.stream().filter("yakut"::equals).count();
				return new double[] {fiyat, altin0 - ist(sv).altin, st(sv).maxCan() - can0, yakut, p.getMaxHealth() - can0};
			});
			kontrol("tarif: yakut varken dev kemer 500", tarif[0], tarif[0] == 500 && tarif[1] == 500);
			kontrol("tarif: yakut tuketildi, can +350", tarif[2], tarif[3] == 0 && Math.abs(tarif[2] - 350) < 0.01);
			kontrol("en yuksek can oyuncuya uygulandi", tarif[4], Math.abs(tarif[4] - 350) < 0.5);

			// --- Çizme: Çizme → Berrak Çizmeler (tarif); ikinci çizme reddedilir; yetenek hızı 10 ---
			String[] cizme = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				String a = Dukkan.satinAl(p, "cizme");
				String b = Dukkan.satinAl(p, "berrak_cizmeler");
				String ikinci = Dukkan.satinAl(p, "cizme");
				return new String[] {String.valueOf(a), String.valueOf(b), String.valueOf(ikinci)};
			});
			kontrol("cizme yukseltildi, ikinci cizme reddedildi", 0, cizme[0].equals("null") && cizme[1].equals("null") && !cizme[2].equals("null"));
			int bekleme = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				PlayerState ps = AbilityManager.durum(p);
				StatMotoru.dereceArtir(p, ps.statlar, 0);
				ps.statlar.mana = ps.statlar.maxMana();
				ps.sayaclar[0] = 0;
				AbilityManager.useAbility(p, new YetenekKullanPayload(0, 0, 1));
				return ps.sayaclar[0];
			});
			// Kaşif Q 1. derece 5.5 sn → 10 yetenek hızıyla 5.5 × 100/110 = 5.0 sn = 100 tick
			kontrol("yetenek hizi 10: Q beklemesi 5.5 -> 5.0 sn", bekleme, Math.abs(bekleme - 100) <= 1);

			// --- Satış: Dev Kemer %70 = 630 ---
			double[] satis = s.computeOnServer(sv -> {
				int yuva = ist(sv).esyalar.indexOf("dev_kemer");
				int a0 = ist(sv).altin;
				double can0 = st(sv).maxCan();
				Dukkan.sat(oyuncu(sv), yuva);
				return new double[] {ist(sv).altin - a0, can0 - st(sv).maxCan()};
			});
			kontrol("satis %70: dev kemer +630, can -350", satis[0], satis[0] == 630 && Math.abs(satis[1] - 350) < 0.01);

			// --- Can çalma: Vampir Asası %7 → minyona 100 fiziksel vuruşta 7 can ---
			double calma = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Dukkan.satinAl(p, "vampir_asasi");
				Minyon m = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
				m.snapTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
				p.setHealth(p.getMaxHealth() - 50);
				float h0 = p.getHealth();
				Hasar.ver(p, m, 100, Hasar.Tur.FIZIKSEL, true);
				Minyonlar.sifirla();
				return p.getHealth() - h0;
			});
			kontrol("can calma %7: 100 hasarda 7 can", calma, Math.abs(calma - 7) < 0.05);

			// --- İksir: iki tane aynı yuvada; gerçek yuva tuşuyla (LoL düzeni) iç, 15 sn'de 120 (+ Kaşif'in kendi yenilenmesi 12) ---
			int[] iksir = s.computeOnServer(sv -> {
				Dukkan.satinAl(oyuncu(sv), "can_iksiri");
				Dukkan.satinAl(oyuncu(sv), "can_iksiri");
				int yuva = ist(sv).esyalar.indexOf("can_iksiri");
				return new int[] {yuva, ist(sv).adetler[yuva]};
			});
			kontrol("iksir yiginlandi (2 adet tek yuvada)", iksir[1], iksir[0] >= 0 && iksir[1] == 2);
			s.runCommand("tp @p 25.5 -60 25.5"); // fıskiye iyileştirmesi ölçümü bozmasın
			c.waitTicks(15); // envanter istemciye ulaşsın
			float can0 = s.computeOnServer(sv -> {
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() - 300);
				return oyuncu(sv).getHealth();
			});
			int secili0 = c.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
			c.getInput().pressKey(o -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.ESYA_TUSLARI[iksir[0]]);
			c.waitTicks(15 * 20 + 2);
			float can1 = s.computeOnServer(sv -> oyuncu(sv).getHealth());
			int kalanIksir = s.computeOnServer(sv -> ist(sv).adetler[iksir[0]]);
			int secili1 = c.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
			kontrol("iksir: 15 sn'de 120 + 12 yenilenme", can1 - can0, Math.abs(can1 - can0 - 132) < 2.5);
			kontrol("iksir: bir tane harcandi, hotbar secimi degismedi", kalanIksir, kalanIksir == 1 && secili0 == secili1);

			// --- Geri al (LoL Undo): tam iade, tarif parçaları geri gelir; satış da geri alınır ---
			s.runCommand("tp @p 0.5 -60 0.5");
			c.waitTicks(3);
			String[] geri = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik x = ist(sv);
				for (int i = 0; i < 6; i++) {
					x.esyalar.set(i, "");
					x.adetler[i] = 0;
				}
				Dukkan.statlariUygula(p);
				Dukkan.gecmisiSil(p);
				x.altin = 3000;
				double canG0 = st(sv).maxCan();
				String bos = Dukkan.geriAl(p);
				Dukkan.satinAl(p, "yakut");                       // 400
				Dukkan.satinAl(p, "dev_kemer");                   // 500 (yakut tüketildi)
				int a1 = x.altin;
				String g1 = Dukkan.geriAl(p);                     // dev kemer → yakut geri
				int a2 = x.altin;
				String yuva2 = String.join(",", x.esyalar.subList(0, 6));
				String g2 = Dukkan.geriAl(p);                     // yakut → 3000
				int a3 = x.altin;
				double canFark = st(sv).maxCan() - canG0;
				Dukkan.satinAl(p, "uzun_kilic");                  // 350
				Dukkan.sat(p, x.esyalar.indexOf("uzun_kilic"));   // +%70
				int a4 = x.altin;
				String g3 = Dukkan.geriAl(p);                     // satış geri: kılıç geri, satış altını geri
				boolean kilicGeri = x.esyalar.contains("uzun_kilic") && x.altin == 3000 - 350 && a4 > x.altin; // satış altını geri alındı
				String g4 = Dukkan.geriAl(p);                     // alma geri: 3000
				int a5 = x.altin;
				String son = Dukkan.geriAl(p);
				return new String[] {String.valueOf(bos), a1 + "", String.valueOf(g1), a2 + "", yuva2, String.valueOf(g2), a3 + "",
						String.valueOf(canFark), String.valueOf(g3), String.valueOf(kilicGeri), String.valueOf(g4), a5 + "", String.valueOf(son)};
			});
			System.out.println("[DUKKAN] geri al: " + String.join(" | ", geri));
			kontrol("geri al: gecmis bosken reddedilir", 0, !geri[0].equals("null") && !geri[12].equals("null"));
			kontrol("geri al: dev kemer tam iade (2100 -> 2600), yakut geri geldi", Integer.parseInt(geri[3]),
					geri[1].equals("2100") && geri[2].equals("null") && geri[3].equals("2600") && geri[4].contains("yakut") && !geri[4].contains("dev_kemer"));
			kontrol("geri al: yakut da geri alindi, altin 3000, can bonusu yok", Integer.parseInt(geri[6]),
					geri[5].equals("null") && geri[6].equals("3000") && Math.abs(Double.parseDouble(geri[7])) < 0.01);
			kontrol("geri al: satis geri alinir, sonra alis (3000)", Integer.parseInt(geri[11]),
					geri[8].equals("null") && geri[9].equals("true") && geri[10].equals("null") && geri[11].equals("3000"));

			// Geçmiş silinir: hasar alınca, dükkândan çıkınca, eşya (iksir) kullanınca
			boolean[] silinme = new boolean[6];
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Dukkan.satinAl(p, "uzun_kilic");
				silinme[0] = Dukkan.geriAlinabilir(p);
				p.hurtServer(p.level(), p.damageSources().generic(), 1);
				silinme[1] = !Dukkan.geriAlinabilir(p);
				Dukkan.satinAl(p, "can_iksiri");
				silinme[4] = Dukkan.geriAlinabilir(p);
				Dukkan.kullan(p, ist(sv).esyalar.indexOf("can_iksiri"));
				silinme[5] = !Dukkan.geriAlinabilir(p);
				Dukkan.satinAl(p, "uzun_kilic");
				silinme[2] = Dukkan.geriAlinabilir(p);
			});
			s.runCommand("tp @p 25.5 -60 25.5");
			c.waitTicks(15);
			silinme[3] = s.computeOnServer(sv -> !Dukkan.geriAlinabilir(oyuncu(sv)));
			kontrol("geri al gecmisi: hasar alinca silindi", 0, silinme[0] && silinme[1]);
			kontrol("geri al gecmisi: iksir icince silindi", 0, silinme[4] && silinme[5]);
			kontrol("geri al gecmisi: dukkandan cikinca silindi", 0, silinme[2] && silinme[3]);

			// İstemci: Geri al düğmesi (gerçek tıklama); yığın boşken pasif (pasif altın ölçümü bozmasın)
			Dukkan.pasifAltinKapali = true;
			s.runCommand("tp @p 0.5 -60 0.5 -45 0");
			c.waitTicks(15);
			c.runOnClient(mc -> mc.gui.setScreen(new com.kuzencraft.sampiyonlar.client.DukkanEkrani()));
			c.waitTicks(3);
			int[] dugme0 = c.computeOnClient(com.kuzencraft.sampiyonlar.client.DukkanEkrani::geriAlDugmesi);
			int altinOnce = s.computeOnServer(sv -> ist(sv).altin);
			s.runOnServer(sv -> Dukkan.satinAl(oyuncu(sv), "uzun_kilic"));
			c.waitTicks(10);
			int[] dugme1 = c.computeOnClient(com.kuzencraft.sampiyonlar.client.DukkanEkrani::geriAlDugmesi);
			c.takeScreenshot("dukkan-geri-al");
			c.getInput().setCursorPos(dugme1[0], dugme1[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(10);
			int altinSonra = s.computeOnServer(sv -> ist(sv).altin);
			int[] dugme2 = c.computeOnClient(com.kuzencraft.sampiyonlar.client.DukkanEkrani::geriAlDugmesi);
			Dukkan.pasifAltinKapali = false;
			System.out.println("[DUKKAN] geri al dugmesi: " + dugme0[2] + "/" + dugme1[2] + "/" + dugme2[2]);
			kontrol("Geri al dugmesi: bosken pasif, alistan sonra etkin, tiklayinca tam iade ve tekrar pasif", altinSonra - altinOnce,
					dugme0[2] == 0 && dugme1[2] == 1 && altinSonra == altinOnce && dugme2[2] == 0);
			c.runOnClient(mc -> mc.gui.setScreen(null));

			// --- Görüntü: dükkan ekranı (gerçek P tuşuyla) ---
			s.runCommand("tp @p 0.5 -60 0.5 -45 0");
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.waitTicks(10);
			s.runOnServer(sv -> Dukkan.altinVer(oyuncu(sv), 120)); // eylem çubuğu mesajı HUD ile çakışmasın (görüntüde bak)
			c.waitTicks(3);
			c.takeScreenshot("dukkan-esya-cubugu");
			c.getInput().pressKey(o -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.DUKKAN_TUSU);
			c.waitTicks(5);
			boolean acik = c.computeOnClient(mc -> mc.gui.screen() instanceof com.kuzencraft.sampiyonlar.client.DukkanEkrani);
			kontrol("P tusu dukkani acti", acik ? 1 : 0, acik);
			c.takeScreenshot("dukkan-ekrani");
			c.runOnClient(mc -> mc.gui.setScreen(null));

			// --- Dükkân arayüzü (LoL düzeni): sekmeler, öneriler, süzgeçler, arama, tıklama kuralları, yerleşim ---
			Dukkan.pasifAltinKapali = true;
			try {
				arayuz();
			} finally {
				Dukkan.pasifAltinKapali = false;
				c.runOnClient(mc -> {
					DukkanEkrani.varsayilan();
					mc.gui.setScreen(null);
				});
			}

			// --- Orman yavrusu kuralları (LoL 25.09+): Çarpma gerekir, tek, satılamaz; Çarpmalı önce yavru alır ---
			String[] orman = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = ist(sv);
				ist.altin += 5000;
				for (int i = 0; i < 6; i++) {
					ist.esyalar.set(i, "");
					ist.adetler[i] = 0;
				}
				String carpmasiz = Dukkan.satinAl(p, "kor_yavrusu");
				p.setAttached(com.kuzencraft.sampiyonlar.Sampiyonlar.SIHIRDAR_BUYULERI, "sicrama,carpma");
				String kilit = Dukkan.satinAl(p, "uzun_kilic");
				String iksirAl = Dukkan.satinAl(p, "can_iksiri");
				String yavru = Dukkan.satinAl(p, "kor_yavrusu");
				String ikinci = Dukkan.satinAl(p, "ruzgar_yavrusu");
				String sonra = Dukkan.satinAl(p, "uzun_kilic");
				String sat = Dukkan.sat(p, ist.esyalar.indexOf("kor_yavrusu"));
				p.setAttached(com.kuzencraft.sampiyonlar.Sampiyonlar.SIHIRDAR_BUYULERI, "sicrama,tutusturma");
				for (int i = 0; i < 6; i++) {
					ist.esyalar.set(i, "");
					ist.adetler[i] = 0;
				}
				Dukkan.statlariUygula(p);
				return new String[] {String.valueOf(carpmasiz), String.valueOf(kilit), String.valueOf(iksirAl), String.valueOf(yavru),
						String.valueOf(ikinci), String.valueOf(sonra), String.valueOf(sat)};
			});
			System.out.println("[DUKKAN] orman kurallari: " + String.join(" | ", orman));
			boolean ormanTamam = !orman[0].equals("null") && orman[1].contains("yavru") && orman[2].equals("null") && orman[3].equals("null")
					&& !orman[4].equals("null") && orman[5].equals("null") && orman[6].contains("yavru_satilamaz");
			kontrol("orman yavrusu: Carpma gerekir, Carpmali once yavru (iksir serbest), tek, satilamaz (yavruya ozel neden)", ormanTamam ? 1 : 0, ormanTamam);

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			double adSonra = s.computeOnServer(sv -> st(sv).bonus("ad"));
			kontrol("mac sonu: esya bonuslari kalkti", adSonra, Math.abs(adSonra) < 0.01);
			Minyonlar.dalgalarKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Dükkan testleri başarısız: " + hatalar);
	}

	private static Mac.Istatistik ist(MinecraftServer sv) {
		return Mac.istatistik(oyuncu(sv));
	}

	private static final int SOL = InputConstants.MOUSE_BUTTON_LEFT, SAG = InputConstants.MOUSE_BUTTON_RIGHT;

	/** Yuvaları doğrudan kur (satın alma kuralları ayrı ölçülür), altını ayarla, istemciye gönder. */
	private void kur(int altin, String... ids) {
		s.runOnServer(sv -> {
			Mac.Istatistik x = ist(sv);
			for (int i = 0; i < 6; i++) {
				x.esyalar.set(i, i < ids.length ? ids[i] : "");
				x.adetler[i] = i < ids.length && !ids[i].isEmpty() ? 1 : 0;
			}
			x.altin = altin;
			Dukkan.statlariUygula(oyuncu(sv));
			Dukkan.gecmisiSil(oyuncu(sv));
			Dukkan.gonder(oyuncu(sv));
		});
		c.waitTicks(4);
	}

	private void tikla(int[] k, int tus) {
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(1);
		c.getInput().pressMouse(tus);
	}

	private int altin() {
		return s.computeOnServer(sv -> ist(sv).altin);
	}

	private boolean acik() {
		return c.computeOnClient(mc -> mc.gui.screen() instanceof DukkanEkrani);
	}

	private void dukkaniAc() {
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(2);
		c.getInput().pressKey(o -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.DUKKAN_TUSU);
		c.waitTicks(4);
	}

	private void dilSec(String dil) {
		c.runOnClient(mc -> {
			mc.options.languageCode = dil;
			mc.getLanguageManager().setSelected(dil);
			mc.reloadResourcePacks();
		});
		String hedef = dil.equals("en_us") ? "All Items" : dil.equals("tr_tr") ? "Tüm Eşyalar" : null;
		c.waitFor(mc -> mc.gui.overlay() == null && mc.getLanguageManager().getSelected().equals(dil)
				&& (hedef == null || I18n.get("sampiyonlar.dukkan.sekme.tum").equals(hedef)), 20 * 60);
		c.waitTicks(5);
	}

	/** Dil dosyasındaki eşya adları (normalleştirilmiş). */
	private static Map<String, String> adlar(String dil) {
		Map<String, String> m = new HashMap<>();
		try (var in = DukkanTest.class.getResourceAsStream("/assets/sampiyonlar/lang/" + dil + ".json")) {
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (String id : LolVeri.ekonomi().getAsJsonObject("esyalar").keySet()) {
				if (o.has("sampiyonlar.esya." + id)) m.put(id, SecimEkrani.normal(o.get("sampiyonlar.esya." + id).getAsString()));
			}
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		return m;
	}

	/**
	 * Şampiyona özel öneriler ve botların sırası: her şampiyonun her rolü için (ana rol + "diger") ve her türün blokları
	 * için eşyalar var, bot sırası yuva sayısını aşmaz, en çok bir çizme, aynı yetenek grubundan (Hayat Çizgisi, Büyü Kılıcı,
	 * Yakma) en çok bir eşya, ve sıra Dukkan kurallarıyla (DukkanKurali) başlangıç + sıra olarak sırayla alınabilir
	 * (Orman rolünde Çarpmalı); başlangıç eşyaları başlangıç altınına (500) sığar.
	 */
	private void onerileriDenetle() {
		List<String> sorun = new ArrayList<>();
		int[] sayac = new int[3]; // şampiyon, rol varyantı, tür
		List<String> ozelsiz = new ArrayList<>();
		s.runOnServer(sv -> {
			List<List<String>> gruplar = List.of(List.of("pence_eldiveni", "kalkanli_yay", "melek_asasi", "uyanmis_melek_asasi"),
					List.of("parilti", "uclu_kudret", "ruh_kilici"), List.of("gunes_kalkani", "kor_yelegi"));
			int baslangicAltini = LolVeri.ekonomi().get("baslangicAltini").getAsInt();
			for (var ch : com.kuzencraft.sampiyonlar.champion.ChampionRegistry.all()) {
				sayac[0]++;
				if (Oneriler.ozelRoller(ch.id()).isEmpty()) ozelsiz.add(ch.id());
				// bütün roller: rolü yok (""), beş rol (kendi bloğu olmayan rolde türün blokları)
				for (String rol : List.of("", "ust", "orman", "orta", "alt", "destek")) {
					sayac[1]++;
					sira(sorun, ch.id() + "/" + rol, rol, Oneriler.blok(ch, rol, "baslangic"), Oneriler.botSirasi(ch, rol), gruplar, baslangicAltini);
				}
			}
			for (String tur : Oneriler.TURLER) {
				sayac[2]++;
				List<String> sira = new ArrayList<>();
				for (String b : List.of("cekirdek", "durum")) sira.addAll(Oneriler.blok(tur, b));
				List<String> kesik = new ArrayList<>();
				boolean cizme = false;
				for (String id : sira) {
					String t = LolVeri.esya(id).get("tur").getAsString();
					if (kesik.size() >= Dukkan.yuvaSayisi() || !(t.equals("efsanevi") || t.equals("cizme") || t.equals("destansi")) || kesik.contains(id) || t.equals("cizme") && cizme) continue;
					cizme |= t.equals("cizme");
					kesik.add(id);
				}
				sira(sorun, "tur:" + tur, tur.equals("orman") ? "orman" : "ust", Oneriler.blok(tur, "baslangic"), kesik, gruplar, baslangicAltini);
			}
		});
		System.out.println("[DUKKAN] oneri denetimi: " + sayac[0] + " sampiyon, " + sayac[1] + " rol varyanti, " + sayac[2] + " tur; kendi blogu olmayan: " + ozelsiz);
		kontrol("oneriler: her sampiyon/rol/tur icin bot sirasi <= yuva, tek cizme, grup cakismasi yok, sirayla alinabilir, baslangic 500 altina sigar " + sorun,
				sorun.size(), sorun.isEmpty() && sayac[0] > 0 && sayac[1] >= sayac[0]);
	}

	/**
	 * Bir başlangıç bloğunun ve bot sırasının kurallara uyup uymadığını denetler; sorunlar listeye eklenir. Sıra: boş
	 * envanterde yuva sayısına sığar ve her eşya Dukkan kurallarıyla sırayla alınır (başlangıç eşyaları ve Doran'ın yuvası
	 * ayrı konu: botlar onları satmaz, bu yüzden pratikte son eşya yer bulamayabilir; DUKKAN satırında sayılır). Başlangıç:
	 * 500 altınla sırayla denenir (bot hepsini dener, alınabilenleri alır); türün varsayılan bloğu seçenek listesidir (3 yavru),
	 * şampiyonun kendi bloğunun hepsi alınmalı; Orman rolünde tam bir yavru, koridor/destek rolünde hiç yavru olmamalı.
	 */
	private static void sira(List<String> sorun, String ad, String rol, List<String> baslangic, List<String> sira, List<List<String>> gruplar, int baslangicAltini) {
		int yuva = Dukkan.yuvaSayisi();
		if (sira.size() > yuva) sorun.add(ad + ": sira " + sira.size() + " > yuva");
		if (new java.util.HashSet<>(sira).size() != sira.size()) sorun.add(ad + ": sirada tekrar " + sira);
		int cizme = 0;
		for (String id : sira) if (LolVeri.esya(id) != null && LolVeri.esya(id).get("tur").getAsString().equals("cizme")) cizme++;
		if (cizme > 1) sorun.add(ad + ": birden fazla cizme " + sira);
		for (var g : gruplar) {
			int n = 0;
			for (String id : sira) if (g.contains(id)) n++;
			if (n > 1) sorun.add(ad + ": ayni yetenek grubundan birden fazla " + g + " " + sira);
		}
		List<String> sahip = new ArrayList<>(java.util.Collections.nCopies(yuva, ""));
		for (String id : sira) {
			String neden = DukkanKurali.engel(id, sahip, null, "", false);
			if (neden != null) {
				sorun.add(ad + ": sirada " + id + " alinamaz (" + neden + ")");
				continue;
			}
			int bos = sahip.indexOf("");
			if (bos >= 0) sahip.set(bos, id);
		}
		// Başlangıç
		boolean yavruVar = false;
		for (String id : baslangic) if (LolVeri.esya(id) != null && LolVeri.esya(id).get("tur").getAsString().equals("orman")) yavruVar = true;
		if (rol.equals("orman") && !yavruVar) sorun.add(ad + ": orman rolunde yavru yok " + baslangic);
		if (!rol.isEmpty() && !rol.equals("orman") && yavruVar) sorun.add(ad + ": koridor/destek basinda yavru " + baslangic);
		boolean carpmali = rol.equals("orman") || rol.isEmpty() && yavruVar;
		List<String> bas = new ArrayList<>(java.util.Collections.nCopies(yuva, ""));
		List<String> alinamayan = new ArrayList<>();
		int altin = baslangicAltini, yavru = 0;
		for (String id : baslangic) {
			var e = LolVeri.esya(id);
			if (e == null) {
				sorun.add(ad + ": baslangic esyasi yok " + id);
				continue;
			}
			int fiyat = e.get("altin").getAsInt();
			if (DukkanKurali.engel(id, bas, null, "", carpmali) != null || fiyat > altin) {
				alinamayan.add(id);
				continue;
			}
			altin -= fiyat;
			bas.set(bas.indexOf(""), id);
			if (e.get("tur").getAsString().equals("orman")) yavru++;
		}
		boolean varsayilan = Oneriler.TURLER.stream().anyMatch(t -> Oneriler.blok(t, "baslangic").equals(baslangic));
		if (!varsayilan && !alinamayan.isEmpty()) sorun.add(ad + ": kendi baslangic esyalari 500 altinla alinamiyor " + alinamayan + " " + baslangic);
		if (rol.equals("orman") && yavru != 1) sorun.add(ad + ": orman rolunde tam bir yavru alinmali (" + yavru + ") " + baslangic);
		if (altin == baslangicAltini) sorun.add(ad + ": baslangicta hicbir sey alinamadi " + baslangic);
	}

	/** Dükkân ekranı (istemci): iki sekme, öneriler, süzgeçler, arama (iki dil), tıklama kuralları, satma/geri al, yerleşim. */
	private void arayuz() {
		String eskiDil = c.computeOnClient(mc -> mc.getLanguageManager().getSelected());
		try {
			if (!eskiDil.equals("tr_tr")) dilSec("tr_tr"); // Türkçe ekran görüntüleri; İngilizcesi sonda
			arayuzIc();
		} finally {
			c.runOnClient(mc -> mc.gui.setScreen(null));
			if (!c.computeOnClient(mc -> mc.getLanguageManager().getSelected()).equals(eskiDil)) dilSec(eskiDil);
		}
	}

	private void arayuzIc() {
		s.runCommand("tp @p 0.5 -60 0.5 -45 0");
		s.runOnServer(sv -> oyuncu(sv).setAttached(Sampiyonlar.ROL, ""));
		kur(5000);
		List<String> hepsi = new ArrayList<>(LolVeri.ekonomi().getAsJsonObject("esyalar").keySet());
		// Rünlerin verdiği eşyalar (bisküvi, iksirler, bedava çizme) dükkânda satılmaz ve listelenmez
		hepsi.removeIf(id -> com.kuzencraft.sampiyonlar.mac.Dukkan.dukkandaYok(LolVeri.esya(id)));

		// --- Öneri verisi: her kimlik esyalar.json'da; botların sırası eski dizilimle aynı (dükkân ve botlar aynı veri) ---
		List<String> eksik = new ArrayList<>();
		for (String id : Oneriler.butunKimlikler()) if (LolVeri.esya(id) == null) eksik.add(id);
		kontrol("oneriler.json: butun kimlikler esyalar.json'da (" + eksik + ")", eksik.size(), eksik.isEmpty());
		Map<String, List<String>> eskiDizilim = Map.of(
				"nisanci", List.of("ofkeli_cizmeler", "sis_kilici", "yildiz_kilici", "kan_icen", "kalkanli_yay", "golge_dansci"),
				"buyucu", List.of("buyucu_cizmeleri", "kin_kitabi", "kor_cicegi", "buyucu_sapkasi", "delici_asa", "kum_saati"),
				"dovuscu", List.of("celik_cizmeler", "kara_satir", "safak_baltasi", "pence_eldiveni", "bitmez_keder", "runik_kalkan"),
				"tank", List.of("celik_cizmeler", "gunes_kalkani", "kehanet_kalkani", "runik_kalkan", "diken_zirh", "buz_yurek"),
				"destek", List.of("berrak_cizmeler", "demir_madalyon", "kurtulus_feneri", "ruh_sureti", "runik_kalkan", "gunes_kalkani"),
				"orman", List.of("celik_cizmeler", "kara_satir", "safak_baltasi", "gunes_kalkani", "bitmez_keder", "runik_kalkan"));
		List<String> farkli = new ArrayList<>();
		for (var t : eskiDizilim.entrySet()) {
			// tür adıyla: Oneriler.botSirasi şampiyondan türü bulur; burada doğrudan türün blokları
			List<String> l = new ArrayList<>();
			boolean cizme = false;
			for (String b : List.of("cekirdek", "durum")) {
				for (String id : Oneriler.blok(t.getKey(), b)) {
					String tur = LolVeri.esya(id).get("tur").getAsString();
					if (l.size() >= 6 || !(tur.equals("efsanevi") || tur.equals("cizme") || tur.equals("destansi")) || l.contains(id)) continue;
					if (tur.equals("cizme") && cizme) continue;
					cizme |= tur.equals("cizme");
					l.add(id);
				}
			}
			if (!l.equals(t.getValue())) farkli.add(t.getKey() + "=" + l);
		}
		kontrol("botlarin esya sirasi onerilerden, eskisiyle ayni (" + farkli + ")", farkli.size(), farkli.isEmpty());
		// Türün blokları şampiyonun kendi bloğu olmayınca kullanılır; Kaşif'in kendi blokları var (u.gg) ve botSirasi onları kullanır
		List<String> kasifSira = s.computeOnServer(sv -> Oneriler.botSirasi(com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get("kasif"), ""));
		// Beklenen sıra veriden okunur (öneriler yeniden üretilince test eskimesin): Kaşif'in kendi çekirdeğiyle başlar
		List<String> kasifCekirdek = s.computeOnServer(sv -> Oneriler.blok(com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get("kasif"), "", "cekirdek"));
		kontrol("Oneriler.botSirasi(kasif) = Kasif'in kendi sirasi (cekirdek + durum) " + kasifSira, kasifSira.size(),
				!kasifCekirdek.isEmpty() && kasifSira.size() >= kasifCekirdek.size() && kasifSira.size() <= 6
						&& kasifSira.subList(0, kasifCekirdek.size()).equals(kasifCekirdek));
		var kasif = com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get("kasif");
		kontrol("Oneriler: rol Orman iken Kasif'in koridor bloklari degil, orman turunun bloklari (yavru)",
				Oneriler.blok(kasif, "orman", "baslangic").size(), Oneriler.blok(kasif, "orman", "baslangic").equals(Oneriler.blok("orman", "baslangic")));
		onerileriDenetle();

		// --- Önerilen sekmesi: oynanan şampiyonun rolüne göre dört blok ---
		c.runOnClient(mc -> DukkanEkrani.varsayilan());
		dukkaniAc();
		kontrol("P dukkani acti (Onerilen sekmesi)", c.computeOnClient(mc -> DukkanEkrani.sekme()), acik() && c.computeOnClient(mc -> DukkanEkrani.sekme()) == DukkanEkrani.ONERILEN);
		String tur = c.computeOnClient(DukkanEkrani::oneriTuru);
		Map<String, List<String>> bloklar = c.computeOnClient(DukkanEkrani::bolumler);
		boolean bloklarTamam = tur.equals("nisanci") && bloklar.keySet().equals(new java.util.LinkedHashSet<>(List.of("sampiyonlar.dukkan.oneri.baslangic",
				"sampiyonlar.dukkan.oneri.ilk", "sampiyonlar.dukkan.oneri.cekirdek", "sampiyonlar.dukkan.oneri.durum")))
				&& bloklar.get("sampiyonlar.dukkan.oneri.baslangic").equals(Oneriler.blok(kasif, "", "baslangic"))
				&& bloklar.get("sampiyonlar.dukkan.oneri.cekirdek").equals(Oneriler.blok(kasif, "", "cekirdek"))
				&& bloklar.get("sampiyonlar.dukkan.oneri.durum").equals(Oneriler.blok(kasif, "", "durum"));
		System.out.println("[DUKKAN] oneriler (" + tur + "): " + bloklar);
		kontrol("Onerilen: Kasif -> kendi bloklari (baslangic, ilk, cekirdek, durum)", bloklar.size(), bloklarTamam);
		String seciliIlk = c.computeOnClient(DukkanEkrani::secili);
		kontrol("Onerilen: ilk cekirdek esya secili (sag panel bos degil)", seciliIlk.length(), seciliIlk.equals(Oneriler.blok(kasif, "", "cekirdek").get(0)));
		c.takeScreenshot("dukkan-onerilen");
		// Orman rolü: orman blokları (yavru başlangıcı)
		s.runOnServer(sv -> oyuncu(sv).setAttached(Sampiyonlar.ROL, "orman"));
		c.waitTicks(4);
		dukkaniAc();
		String ormanTur = c.computeOnClient(DukkanEkrani::oneriTuru);
		List<String> ormanBas = c.computeOnClient(mc -> DukkanEkrani.bolumler(mc).get("sampiyonlar.dukkan.oneri.baslangic"));
		kontrol("Onerilen: Orman rolunde orman bloklari (yavru)", ormanBas == null ? 0 : ormanBas.size(),
				ormanTur.equals("orman") && ormanBas != null && ormanBas.contains("kor_yavrusu"));
		s.runOnServer(sv -> oyuncu(sv).setAttached(Sampiyonlar.ROL, ""));
		c.waitTicks(4);
		dukkaniAc();

		// --- Tüm Eşyalar (gerçek tıkla): 93 eşyanın hepsi, kademe sırası, bölüm içinde fiyat sırası ---
		tikla(c.computeOnClient(mc -> DukkanEkrani.dugmeKonumu(mc, "tum")), SOL);
		c.waitTicks(3);
		List<String> tum = c.computeOnClient(DukkanEkrani::listeIdleri);
		Map<String, List<String>> kademe = c.computeOnClient(DukkanEkrani::bolumler);
		boolean sirali = true;
		for (List<String> l : kademe.values()) {
			for (int i = 1; i < l.size(); i++) if (LolVeri.esya(l.get(i - 1)).get("altin").getAsInt() > LolVeri.esya(l.get(i)).get("altin").getAsInt()) sirali = false;
		}
		kontrol("Tum Esyalar: sekme acildi, " + hepsi.size() + " esyanin hepsi (" + tum.size() + ")", tum.size(),
				c.computeOnClient(mc -> DukkanEkrani.sekme()) == DukkanEkrani.TUM && tum.size() == hepsi.size() && new java.util.HashSet<>(tum).equals(new java.util.HashSet<>(hepsi)));
		kontrol("Tum Esyalar: Baslangic > Temel > Destansi > Efsanevi, bolumde fiyat artan", kademe.size(),
				new ArrayList<>(kademe.keySet()).equals(List.of("sampiyonlar.dukkan.bolum.baslangic", "sampiyonlar.dukkan.bolum.temel",
						"sampiyonlar.dukkan.bolum.destansi", "sampiyonlar.dukkan.bolum.efsanevi")) && sirali);
		c.takeScreenshot("dukkan-tum-izgara");
		// Ekranın kurduğu çeviri anahtarları dil dosyasında var (bölüm, öneri bloğu, süzgeç, tür adları)
		List<String> anahtarsiz = c.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			List<String> k = new ArrayList<>(kademe.keySet());
			for (String b : Oneriler.BLOKLAR) k.add("sampiyonlar.dukkan.oneri." + b);
			for (String t : Oneriler.TURLER) k.add("sampiyonlar.dukkan.tur." + t);
			for (String sz : DukkanEkrani.suzgecler(mc)) k.add("sampiyonlar.dukkan.suzgec." + sz.split(":", 2)[1]);
			for (String a : k) if (!net.minecraft.locale.Language.getInstance().has(a)) l.add(a);
			return l;
		});
		kontrol("dukkan ceviri anahtarlari var " + anahtarsiz, anahtarsiz.size(), anahtarsiz.isEmpty());

		// --- Süzgeçler: hiçbiri boş değil; Zırh (gerçek tık) + Efsanevi birlikte ---
		List<String> suzgecler = c.computeOnClient(DukkanEkrani::suzgecler);
		List<String> bos = new ArrayList<>();
		for (String sz : suzgecler) {
			String[] p = sz.split(":", 2);
			int n = c.computeOnClient(mc -> {
				DukkanEkrani.suzgecDegistir(mc, p[0], p[1]);
				int adet = DukkanEkrani.listeIdleri(mc).size();
				DukkanEkrani.suzgecDegistir(mc, p[0], p[1]);
				return adet;
			});
			if (n == 0) bos.add(sz);
		}
		kontrol("suzgecler: " + suzgecler.size() + " suzgec, hicbiri bos degil (" + bos + ")", bos.size(),
				bos.isEmpty() && suzgecler.contains("stat:zirh") && suzgecler.contains("tur:tur.efsanevi") && suzgecler.size() >= 15);
		tikla(c.computeOnClient(mc -> DukkanEkrani.suzgecKonumu(mc, "zirh")), SOL);
		c.waitTicks(3);
		List<String> zirhli = c.computeOnClient(DukkanEkrani::listeIdleri);
		long zirhBeklenen = hepsi.stream().filter(id -> LolVeri.esya(id).getAsJsonObject("statlar").has("zirh")).count();
		boolean hepsiZirh = !zirhli.isEmpty() && zirhli.stream().allMatch(id -> LolVeri.esya(id).getAsJsonObject("statlar").has("zirh"));
		kontrol("suzgec Zirh: yalniz zirh veren esyalar (" + zirhli.size() + "/" + zirhBeklenen + ")", zirhli.size(), hepsiZirh && zirhli.size() == zirhBeklenen);
		tikla(c.computeOnClient(mc -> DukkanEkrani.suzgecKonumu(mc, "tur.efsanevi")), SOL);
		c.waitTicks(3);
		List<String> zirhEfs = c.computeOnClient(DukkanEkrani::listeIdleri);
		boolean ikisi = !zirhEfs.isEmpty() && zirhEfs.stream().allMatch(id -> LolVeri.esya(id).getAsJsonObject("statlar").has("zirh")
				&& LolVeri.esya(id).get("tur").getAsString().equals("efsanevi")) && zirhEfs.size() < zirhli.size();
		kontrol("suzgec Zirh + Efsanevi birlikte: " + zirhEfs, zirhEfs.size(), ikisi);
		// Liste görünümü (gerçek tık), süzgeçli ekran görüntüsü
		tikla(c.computeOnClient(mc -> DukkanEkrani.dugmeKonumu(mc, "liste")), SOL);
		c.waitTicks(3);
		boolean listeOldu = c.computeOnClient(mc -> DukkanEkrani.listeGorunumu());
		kontrol("liste gorunumu dugmesi", listeOldu ? 1 : 0, listeOldu);
		int[] kartK = c.computeOnClient(mc -> DukkanEkrani.konum(mc, zirhEfs.get(0)));
		c.getInput().setCursorPos(kartK[0], kartK[1]);
		c.waitTicks(3);
		c.takeScreenshot("dukkan-tum-liste-suzgec");
		tikla(c.computeOnClient(mc -> DukkanEkrani.suzgecKonumu(mc, "statlar")), SOL); // Temizle
		c.waitTicks(3);
		kontrol("Temizle: butun esyalar geri geldi", c.computeOnClient(DukkanEkrani::listeIdleri).size(),
				c.computeOnClient(DukkanEkrani::listeIdleri).size() == hepsi.size());
		c.takeScreenshot("dukkan-tum-liste");
		// Seçim hatırlanır: ekran kapanıp açılınca liste görünümü ve sekme aynı
		dukkaniAc();
		boolean hatirlandi = c.computeOnClient(mc -> DukkanEkrani.listeGorunumu() && DukkanEkrani.sekme() == DukkanEkrani.TUM);
		kontrol("gorunum ve sekme hatirlandi", hatirlandi ? 1 : 0, hatirlandi);
		tikla(c.computeOnClient(mc -> DukkanEkrani.dugmeKonumu(mc, "izgara")), SOL);
		c.waitTicks(3);
		boolean izgaraOldu = !c.computeOnClient(mc -> DukkanEkrani.listeGorunumu());
		kontrol("izgara gorunumu dugmesi", izgaraOldu ? 1 : 0, izgaraOldu);

		// --- Arama: Ctrl+L odaklar, yazdıkça süzer; odaktayken P dükkânı kapatmaz; Esc önce aramayı temizler ---
		c.getInput().holdControl();
		c.getInput().pressKey(InputConstants.KEY_L);
		c.getInput().releaseControl();
		c.waitTicks(2);
		int odak = c.computeOnClient(mc -> DukkanEkrani.aramaKutusu(mc)[2]);
		c.getInput().typeChars("kılıç");
		c.waitTicks(3);
		Map<String, String> tr = adlar("tr_tr"), en = adlar("en_us");
		List<String> bulunan = c.computeOnClient(DukkanEkrani::listeIdleri);
		java.util.Set<String> beklenen = new java.util.HashSet<>();
		for (String id : hepsi) if (tr.getOrDefault(id, "").contains("kilic") || en.getOrDefault(id, "").contains("kilic")) beklenen.add(id);
		kontrol("Ctrl+L arama kutusunu odakladi", odak, odak == 1);
		kontrol("arama 'kılıç': yalniz eslesenler (" + bulunan.size() + "/" + beklenen.size() + ")", bulunan.size(),
				bulunan.contains("uzun_kilic") && !bulunan.contains("yakut") && new java.util.HashSet<>(bulunan).equals(beklenen));
		c.getInput().pressKey(o -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.DUKKAN_TUSU);
		c.waitTicks(3);
		kontrol("arama odaktayken P dukkani kapatmadi", acik() ? 1 : 0, acik());
		int[] ipK = c.computeOnClient(mc -> DukkanEkrani.konum(mc, "dev_kilic"));
		c.getInput().setCursorPos(ipK[0], ipK[1]);
		c.waitTicks(3);
		c.takeScreenshot("dukkan-arama");
		c.getInput().pressKey(InputConstants.KEY_ESCAPE);
		c.waitTicks(3);
		String sonra = c.computeOnClient(DukkanEkrani::aramaMetni);
		kontrol("Esc once aramayi temizledi (dukkan acik)", sonra.length(), sonra.isEmpty() && acik()
				&& c.computeOnClient(DukkanEkrani::listeIdleri).size() == hepsi.size());
		// Odak yokken P dükkânı kapatır ve basılı kalan P yeniden açmaz
		c.getInput().pressKey(o -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.DUKKAN_TUSU);
		c.waitTicks(5);
		kontrol("P dukkani kapatti (yeniden acilmadi)", acik() ? 1 : 0, !acik());

		// --- Seçim, sağ panel, tıklama kuralları (gerçek fare) ---
		kur(5000, "vampir_asasi");
		dukkaniAc();
		int[] sis = c.computeOnClient(mc -> DukkanEkrani.konum(mc, "sis_kilici"));
		int a0 = altin();
		tikla(sis, SOL);
		c.waitTicks(6);
		String sec = c.computeOnClient(DukkanEkrani::secili);
		List<String> panel = c.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			int[] k = new int[2];
			for (int i = 0; i < DukkanEkrani.panelSimgeSayisi(mc); i++) l.add(DukkanEkrani.panelSimgesi(mc, i, k));
			return l;
		});
		kontrol("tek sol tik: secer, satin almaz", altin() - a0, sec.equals("sis_kilici") && altin() == a0);
		kontrol("sag panel: tarif agaci (vampir asasi, kavisli yay, kazma, uzun kilic, hancer) " + panel, panel.size(),
				panel.containsAll(List.of("sis_kilici", "vampir_asasi", "kavisli_yay", "kazma", "uzun_kilic", "hancer")));
		int[] al = c.computeOnClient(DukkanEkrani::alDugmesi);
		kontrol("sag panel: Satin al dugmesi var", al[0], al[0] > 0);
		c.getInput().setCursorPos(sis[0], sis[1]);
		c.waitTicks(3);
		c.takeScreenshot("dukkan-ipucu");
		// Çift tık alır: Uzun Kılıç 350
		int[] kilicK = c.computeOnClient(mc -> DukkanEkrani.konum(mc, "uzun_kilic"));
		c.waitTicks(2);
		int a1 = altin();
		c.getInput().setCursorPos(kilicK[0], kilicK[1]);
		c.waitTicks(1);
		c.getInput().pressMouse(SOL);
		c.getInput().pressMouse(SOL);
		c.waitTicks(8);
		kontrol("cift tik: Uzun Kilic alindi (350)", a1 - altin(), a1 - altin() == 350);
		// Sağ tık alır: Yakut 400
		int[] yakutK = c.computeOnClient(mc -> DukkanEkrani.konum(mc, "yakut"));
		c.waitTicks(2);
		int a2 = altin();
		tikla(yakutK, SAG);
		c.waitTicks(14);
		kontrol("sag tik: Yakut alindi (400)", a2 - altin(), a2 - altin() == 400);
		// Panelde parça varken fiyat düşer ve Satın al düğmesi alır: Sis Kılıcı = 3200 − 900 (vampir) − 350 (uzun kılıç kazmanın parçası değil) ...
		int fiyatSis = s.computeOnServer(sv -> Dukkan.fiyat("sis_kilici", ist(sv).esyalar.subList(0, 6)));
		tikla(c.computeOnClient(mc -> DukkanEkrani.konum(mc, "sis_kilici")), SOL);
		c.waitTicks(6);
		int a3 = altin();
		tikla(c.computeOnClient(DukkanEkrani::alDugmesi), SOL);
		c.waitTicks(8);
		kontrol("Satin al dugmesi: Sis Kilici indirimli fiyata alindi (" + fiyatSis + ")", a3 - altin(), a3 - altin() == fiyatSis
				&& s.computeOnServer(sv -> ist(sv).esyalar.contains("sis_kilici") && !ist(sv).esyalar.contains("vampir_asasi")));
		// Satma (kendi yuvana sağ tık) ve Geri al düğmesi
		int yakutYuva = s.computeOnServer(sv -> ist(sv).esyalar.indexOf("yakut"));
		int a4 = altin();
		tikla(c.computeOnClient(mc -> DukkanEkrani.yuvaKonumu(mc, yakutYuva)), SAG);
		c.waitTicks(8);
		int satis = altin() - a4;
		kontrol("yuvaya sag tik: Yakut satildi (+280)", satis, satis == 280 && !s.computeOnServer(sv -> ist(sv).esyalar.contains("yakut")));
		tikla(c.computeOnClient(DukkanEkrani::geriAlDugmesi), SOL);
		c.waitTicks(8);
		kontrol("Geri al: Yakut geri geldi, satis altini geri alindi", altin() - a4, altin() == a4 && s.computeOnServer(sv -> ist(sv).esyalar.contains("yakut")));

		// --- Parası yetmeyen ve kilitli eşyalar alınamaz ---
		s.runOnServer(sv -> {
			ist(sv).altin = 10;
			Dukkan.gonder(oyuncu(sv));
		});
		c.waitTicks(4);
		int[] devK = c.computeOnClient(mc -> DukkanEkrani.konum(mc, "dev_kilic"));
		c.waitTicks(2);
		tikla(devK, SAG);
		c.waitTicks(12); // sağ tık satın alması sağ çift tık süresi (300 ms) kadar bekler
		String yetersiz = c.computeOnClient(mc -> I18n.get("sampiyonlar.dukkan.yetersiz_altin", 0, 0));
		String m1 = c.computeOnClient(mc -> DukkanEkrani.sonMesaj());
		kontrol("parasi yetmeyen: alinmadi, sebep yazdi", altin(), altin() == 10 && m1.startsWith(yetersiz.substring(0, yetersiz.indexOf('('))));
		kur(5000, "uzun_kilic", "uzun_kilic", "uzun_kilic", "uzun_kilic", "berrak_cizmeler", "yakut");
		dukkaniAc();
		String[] engeller = c.computeOnClient(mc -> new String[] {DukkanEkrani.engel(mc, "buyu_kitabi"), DukkanEkrani.engel(mc, "uyanmis_mana_kilici"),
				DukkanEkrani.engel(mc, "cizme"), DukkanEkrani.engel(mc, "dev_kemer"), DukkanEkrani.engel(mc, "can_iksiri")});
		System.out.println("[DUKKAN] engeller: " + String.join(" | ", engeller));
		kontrol("kilitli: yuva dolu, donusum, ikinci cizme nedenli; tarif (dev kemer yakutu tuketir) serbest", 0,
				!engeller[0].isEmpty() && !engeller[1].isEmpty() && !engeller[2].isEmpty() && engeller[3].isEmpty() && !engeller[4].isEmpty());
		int a5 = altin();
		tikla(c.computeOnClient(mc -> DukkanEkrani.konum(mc, "buyu_kitabi")), SAG);
		c.waitTicks(12);
		String m2 = c.computeOnClient(mc -> DukkanEkrani.sonMesaj());
		kontrol("yuva dolu: sag tik almadi, nedeni yazdi", altin() - a5, altin() == a5 && m2.equals(engeller[0]));
		c.runOnClient(mc -> mc.gui.setScreen(null));

		// --- İstemcideki kural (DukkanKurali) sunucunun kararıyla aynı: her eşya, üç durumda ---
		List<String> uyusmaz = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Mac.Istatistik x = ist(sv);
			List<String> l = new ArrayList<>();
			String[][] durumlar = {{}, {"uzun_kilic", "uzun_kilic", "uzun_kilic", "uzun_kilic", "berrak_cizmeler", "can_iksiri"}, {"kor_yavrusu"}, {}};
			for (int d = 0; d < durumlar.length; d++) {
				boolean carpma = d >= 2;
				p.setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, carpma ? "sicrama,carpma" : "sicrama,tutusturma");
				for (String id : hepsi) {
					if (com.kuzencraft.sampiyonlar.mac.Totemler.tusEsyasi(id)) continue;
					for (int i = 0; i < 6; i++) {
						x.esyalar.set(i, i < durumlar[d].length ? durumlar[d][i] : "");
						x.adetler[i] = i < durumlar[d].length ? 1 : 0;
					}
					x.altin = 100000;
					List<Integer> adet = new ArrayList<>();
					for (int i = 0; i < 6; i++) adet.add(x.adetler[i]);
					String tahmin = DukkanKurali.engel(id, new ArrayList<>(x.esyalar.subList(0, 6)), adet, x.esyalar.get(com.kuzencraft.sampiyonlar.mac.Totemler.YUVA), carpma,
							false, com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(p).statlar.seviye);
					com.kuzencraft.sampiyonlar.stat.Karisimlar.alimKilidiniSil(p); // 5 sn karışım kilidi yalnız sunucuda (zamana bağlı)
					String gercek = Dukkan.satinAl(p, id);
					if ((tahmin == null) != (gercek == null)) l.add(d + ":" + id + " tahmin=" + tahmin + " sunucu=" + gercek);
				}
			}
			p.setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "sicrama,tutusturma");
			Dukkan.gecmisiSil(p);
			return l;
		});
		kontrol("DukkanKurali = sunucu karari (4 durum x " + hepsi.size() + " esya) " + uyusmaz, uyusmaz.size(), uyusmaz.isEmpty());
		kur(2400, "vampir_asasi", "cizme");

		// --- Yerleşim: küçük pencerede (854x480, GUI 2 = 427x240), GUI 1 ve 1920x1080 GUI 4'te taşma / üst üste binme yok ---
		int eskiOlcek = c.computeOnClient(mc -> mc.options.guiScale().get());
		List<String> sorunlar = new ArrayList<>();
		int[][] boyutlar = {{854, 480, 0}, {854, 480, 1}, {1920, 1080, 4}, {1920, 1080, 2}};
		for (int[] b : boyutlar) {
			c.getInput().resizeWindow(b[0], b[1]);
			c.runOnClient(mc -> {
				mc.options.guiScale().set(b[2]);
				mc.resizeGui();
			});
			dukkaniAc();
			for (int sk = 0; sk < 2; sk++) {
				for (int gor = 0; gor < 2; gor++) {
					int skF = sk, gorF = gor;
					c.runOnClient(mc -> {
						DukkanEkrani.sekmeSec(mc, skF);
						DukkanEkrani.gorunumSec(mc, gorF == 1);
					});
					c.waitTicks(2);
					for (String sorun : c.computeOnClient(DukkanEkrani::yerlesimSorunlari)) sorunlar.add(b[0] + "x" + b[1] + "/" + b[2] + " s" + sk + " g" + gor + ": " + sorun);
				}
			}
			if (b[2] == 0) {
				c.runOnClient(mc -> DukkanEkrani.sekmeSec(mc, DukkanEkrani.TUM));
				c.waitTicks(2);
				c.takeScreenshot("dukkan-kucuk-pencere");
			}
			if (b[0] == 1920 && b[2] == 2) c.takeScreenshot("dukkan-buyuk-pencere");
		}
		c.getInput().resizeWindow(854, 480);
		c.runOnClient(mc -> {
			mc.options.guiScale().set(eskiOlcek);
			mc.resizeGui();
		});
		c.waitTicks(3);
		System.out.println("[DUKKAN] yerlesim: " + sorunlar);
		kontrol("yerlesim: bolgeler pencerede, ust uste binmiyor (" + sorunlar.size() + ")", sorunlar.size(), sorunlar.isEmpty());

		// --- İngilizce istemci: İngilizce adla arama (Türkçe ad da bulur), ekran görüntüleri ---
		c.runOnClient(mc -> DukkanEkrani.varsayilan());
		dilSec("en_us");
		try {
			dukkaniAc();
			c.takeScreenshot("en-dukkan-onerilen");
			c.getInput().holdControl();
			c.getInput().pressKey(InputConstants.KEY_RETURN);
			c.getInput().releaseControl();
			c.waitTicks(2);
			int odakEn = c.computeOnClient(mc -> DukkanEkrani.aramaKutusu(mc)[2]);
			c.getInput().typeChars("blade");
			c.waitTicks(3);
			List<String> enBulunan = c.computeOnClient(DukkanEkrani::listeIdleri);
			java.util.Set<String> enBeklenen = new java.util.HashSet<>();
			// LoL adları da aranır (arama_esya_takma_adlari.json; ekranda görünmez): "Doran's Blade" vb.
			java.util.Map<String, String> lolAd = new java.util.HashMap<>();
			try (java.io.InputStream in = DukkanTest.class.getResourceAsStream("/assets/sampiyonlar/arama_esya_takma_adlari.json")) {
				if (in != null) for (var e : com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) {
					if (e.getValue().isJsonArray()) lolAd.put(e.getKey(), com.kuzencraft.sampiyonlar.client.SecimEkrani.normal(e.getValue().toString()));
				}
			} catch (java.io.IOException ex) {
				throw new RuntimeException(ex);
			}
			for (String id : hepsi) if (en.getOrDefault(id, "").contains("blade") || tr.getOrDefault(id, "").contains("blade") || lolAd.getOrDefault(id, "").contains("blade")) enBeklenen.add(id);
			kontrol("Ctrl+Enter odakladi; Ingilizce istemcide 'blade': " + enBulunan, enBulunan.size(), odakEn == 1 && enBulunan.size() > 2
					&& c.computeOnClient(mc -> DukkanEkrani.sekme()) == DukkanEkrani.TUM && new java.util.HashSet<>(enBulunan).equals(enBeklenen));
			c.takeScreenshot("en-dukkan-arama");
			c.getInput().pressKey(InputConstants.KEY_ESCAPE);
			c.waitTicks(2);
			c.runOnClient(mc -> DukkanEkrani.gorunumSec(mc, true));
			int[] k = c.computeOnClient(mc -> DukkanEkrani.konum(mc, "sis_kilici"));
			tikla(k, SOL);
			c.waitTicks(4);
			c.takeScreenshot("en-dukkan-tum-liste");
			c.runOnClient(mc -> DukkanEkrani.gorunumSec(mc, false));
		} finally {
			c.runOnClient(mc -> mc.gui.setScreen(null));
		}
	}
}
