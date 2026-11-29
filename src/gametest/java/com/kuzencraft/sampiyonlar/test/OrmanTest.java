package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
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
 * Orman (Faz 3E): kampların doğma zamanı, canavar sayısı ve canı, kampça saldırı, canavar hasarı, tasma ve sıfırlanma,
 * öldürme altını/TP'si, mavi ve kırmızı güç, kayanın bölünmesi, kampın yeniden doğma zamanı. Düz dünyada altı kamp yan yana.
 */
public class OrmanTest extends TestTabani {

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
				n.kamplar = new ArrayList<>(List.of(
						new VadiNoktalari.KampNoktasi("mavi_bekci", 10.5, -30.5), new VadiNoktalari.KampNoktasi("kizil_diken", 28.5, -30.5),
						new VadiNoktalari.KampNoktasi("kurbaga", 46.5, -30.5), new VadiNoktalari.KampNoktasi("kurtlar", 64.5, -30.5),
						new VadiNoktalari.KampNoktasi("yirticilar", 82.5, -30.5), new VadiNoktalari.KampNoktasi("kayalar", 100.5, -30.5)));
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @p 55.5 -60 -10.5 180 0");

			// --- Doğma: 0:55'te dördü, 1:07'de kurbağa ve kayalar ---
			Mac.oyunSuresiAyarla(56 * 20);
			c.waitTicks(3);
			int erken = s.computeOnServer(sv -> canavarSayisi());
			Mac.oyunSuresiAyarla(68 * 20);
			c.waitTicks(3);
			int hepsi = s.computeOnServer(sv -> canavarSayisi());
			kontrol("0:55'te 4 kamp (1+1+3+6 = 11 canavar)", erken, erken == 11);
			kontrol("1:07'de kurbaga ve kayalar da (14 canavar)", hepsi, hepsi == 14);
			float[] canlar = s.computeOnServer(sv -> new float[] {canavar("mavi_bekci").getMaxHealth(), canavar("buyuk_kurt").getMaxHealth(),
					canavar("kurbaga").getMaxHealth()});
			kontrol("seviye 1 canlari: bekci 2300, buyuk kurt 1600, kurbaga 2050", canlar[0],
					canlar[0] == 2300 && canlar[1] == 1600 && canlar[2] == 2050);
			// Seviye tablosu (wiki Template:Jungle monster stat): ara seviyeler doğrusal değil
			double[] tablo = s.computeOnServer(sv -> {
				var tr = com.kuzencraft.sampiyonlar.stat.LolVeri.orman().getAsJsonObject("turler");
				var k = tr.getAsJsonObject("kurbaga");
				var m = tr.getAsJsonObject("mavi_bekci");
				return new double[] {com.kuzencraft.sampiyonlar.mac.OrmanCanavari.seviyeli(k, "can", 5), com.kuzencraft.sampiyonlar.mac.OrmanCanavari.seviyeli(k, "can", 14),
						com.kuzencraft.sampiyonlar.mac.OrmanCanavari.seviyeli(m, "can", 5), com.kuzencraft.sampiyonlar.mac.OrmanCanavari.seviyeli(k, "sg", 7),
						com.kuzencraft.sampiyonlar.mac.OrmanCanavari.seviyeli(k, "tp", 3), com.kuzencraft.sampiyonlar.mac.OrmanCanavari.seviyeli(k, "tp", 12)};
			});
			kontrol("orman tablosu: kurbaga can sv5 2870, sv14 4407.5; bekci sv5 3220", tablo[0],
					Math.abs(tablo[0] - 2870) < 0.01 && Math.abs(tablo[1] - 4407.5) < 0.01 && Math.abs(tablo[2] - 3220) < 0.01);
			kontrol("orman tablosu: kurbaga SG sv7 94.5, TP sv3 150, sv12 180 (8'de sabit)", tablo[3],
					Math.abs(tablo[3] - 94.5) < 0.01 && Math.abs(tablo[4] - 150) < 0.01 && Math.abs(tablo[5] - 180) < 0.01);
			c.waitTicks(20);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			s.runCommand("tp @p 55.5 -53 10.5 180 8");
			c.waitTicks(60); // "MAÇ BAŞLADI" yazısı kaybolsun
			c.takeScreenshot("orman-kamplar");
			float dusme = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth() - oyuncu(sv).getHealth());
			kontrol("macta dusme hasari yok (7 bloktan dustu)", dusme, dusme < 1);

			// --- Kampça saldırı: küçük kurda vurunca üç kurt da oyuncuya döner ---
			s.runCommand("tp @p 64.5 -60 -24.5 180 0");
			c.waitTicks(3);
			int kurtlar = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Hasar.ver(p, canavar("kurt"), 50, Hasar.Tur.FIZIKSEL, true);
				int n = 0;
				for (OrmanCanavari m : kamp("kurtlar").uyeler()) if (m.hedef() == p) n++;
				return n;
			});
			kontrol("kampca saldiri: 3 kurdun hepsi saldiriyor", kurtlar, kurtlar == 3);

			// --- Tasma: 650 birimden (11.6 blok) uzağa kaçınca dönerler, kampta canları dolar ---
			s.runCommand("tp @p 64.5 -60 -2.5 180 0");
			boolean dondu = false;
			for (int i = 0; i < 40 && !dondu; i++) {
				c.waitTicks(5);
				dondu = s.computeOnServer(sv -> kamp("kurtlar").uyeler().stream().allMatch(m -> m.hedef() == null));
			}
			kontrol("tasma: kurtlar oyuncuyu birakti", dondu ? 1 : 0, dondu);
			c.waitTicks(80);
			boolean doldu = s.computeOnServer(sv -> kamp("kurtlar").uyeler().stream().allMatch(m -> m.getHealth() >= m.getMaxHealth() && !m.donuyor()));
			kontrol("sifirlanma: kampa donunce canlar doldu", doldu ? 1 : 0, doldu);

			// --- Canavar hasarı: Mavi Bekçi SG 66, Kaşif zırhı 24 → 53.23 ---
			s.runCommand("tp @p 10.5 -60 -27.5 180 0");
			c.waitTicks(3);
			s.runOnServer(sv -> {
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
				Hasar.ver(oyuncu(sv), canavar("mavi_bekci"), 10, Hasar.Tur.FIZIKSEL, true);
			});
			float kayip = 0;
			for (int i = 0; i < 80 && kayip <= 0; i++) {
				c.waitTicks(1);
				kayip = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth() - oyuncu(sv).getHealth());
			}
			kontrol("mavi bekci vurusu 66 x 100/124 = 53.23", kayip, Math.abs(kayip - 53.23) < 0.5);

			// --- Öldürme: +90 altın, +95 TP, mavi güç (yetenek hızı 10, mana yenilenmesi) ---
			double[] mavi = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = Mac.istatistik(p);
				Statlar st = AbilityManager.durum(p).statlar;
				int altin0 = ist.altin, tp0 = st.tp;
				OrmanCanavari b = canavar("mavi_bekci");
				b.setHealth(1);
				Hasar.ver(p, b, 50, Hasar.Tur.FIZIKSEL, true);
				return new double[] {ist.altin - altin0, st.tp - tp0, Orman.gucuVar(p, "mavi") ? 1 : 0, st.bonus("yetenekHizi"),
						kamp("mavi_bekci").dogacak() - Mac.oyunSuresi()};
			});
			kontrol("mavi bekci: +90 altin, +95 TP", mavi[0], mavi[0] == 90 && mavi[1] == 95);
			int csMavi = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).minyon);
			kontrol("CS: mavi bekci 4 sayildi (LoL wiki: buyuk canavar 4)", csMavi, csMavi == 4);
			kontrol("mavi guc: yetenek hizi 10", mavi[3], mavi[2] == 1 && Math.abs(mavi[3] - 10) < 0.01);
			kontrol("bekci kampi 5 dk sonra dogacak", mavi[4], Math.abs(mavi[4] - 300 * 20) <= 1);
			double manaArtisi = s.computeOnServer(sv -> {
				Statlar st = AbilityManager.durum(oyuncu(sv)).statlar;
				st.mana = 0;
				return st.maxMana();
			});
			c.waitTicks(100);
			double mana = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).statlar.mana);
			// 5 sn: kendi yenilenmesi (Kaşif 8.5/5 sn) + mavi güç (%5 × 375 + 25 = 43.75)
			kontrol("mavi guc mana: 5 sn'de 8.5 + 43.75", mana, Math.abs(mana - 52.25) < 2);

			// --- Kırmızı güç: öldürünce al, vuruş 3 × 5 gerçek hasar yakar ve yavaşlatır ---
			// Yırtıcı kampının yanına geç (tasma dışından vurulan canavar kampa dönüp canını doldurur)
			s.runCommand("tp @p 82.5 -60 -24.5 180 0");
			c.waitTicks(3);
			double[] kirmizi = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				OrmanCanavari r = canavar("kizil_diken");
				r.setHealth(1);
				Hasar.ver(p, r, 50, Hasar.Tur.FIZIKSEL, true);
				OrmanCanavari y = canavar("yirtici");
				double can0 = y.getHealth();
				Orman.isabet(p, y);
				return new double[] {Orman.gucuVar(p, "kirmizi") ? 1 : 0, can0, y.getId()};
			});
			c.waitTicks(45);
			double[] yanma = s.computeOnServer(sv -> {
				OrmanCanavari y = (OrmanCanavari) sv.overworld().getEntity((int) kirmizi[2]);
				return new double[] {kirmizi[1] - y.getHealth(), y.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
						.getModifiers().isEmpty() ? 0 : 1};
			});
			kontrol("kirmizi guc alindi", kirmizi[0], kirmizi[0] == 1);
			kontrol("kirmizi guc yanmasi 3 x 5 = 15 gercek hasar", yanma[0], Math.abs(yanma[0] - 15) < 0.5);

			// --- Kaya bölünmesi: Kadim Kaya ölünce 4 küçük kaya ---
			int kayalar = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				OrmanCanavari k = canavar("kadim_kaya");
				k.setHealth(1);
				Hasar.ver(p, k, 50, Hasar.Tur.FIZIKSEL, true);
				return (int) kamp("kayalar").uyeler().stream().filter(m -> m.tur().equals("kucuk_kaya")).count();
			});
			kontrol("kadim kaya 4 kucuk kayaya bolundu", kayalar, kayalar == 4);
			int csKadim = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).minyon);
			kontrol("CS: kizil diken 4 + kadim kaya 2 = 10", csKadim, csKadim == 10);
			c.waitTicks(10);
			s.runCommand("tp @p 100.5 -56 -22.5 180 30");
			c.waitTicks(15);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("orman-kaya-bolunmesi");
			// Kamp bitince: 4 küçük kaya (4 x 0.25) + kaya (0.5) + onun 2 küçük kayası (2 x 0.25) → kamp toplamı 4, küsurat kalmaz
			double[] csKamp = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				for (int i = 0; i < 20 && !kamp("kayalar").uyeler().isEmpty(); i++) {
					OrmanCanavari k = kamp("kayalar").uyeler().getFirst();
					k.setHealth(1);
					Hasar.ver(p, k, 50, Hasar.Tur.FIZIKSEL, true);
				}
				Mac.Istatistik ist = Mac.istatistik(p);
				return new double[] {ist.minyon, ist.canavarCsKesir, kamp("kayalar").uyeler().size()};
			});
			kontrol("CS: kaya kampi toplam 4 (12, kusurat 0)", csKamp[0], csKamp[0] == 12 && Math.abs(csKamp[1]) < 1e-6 && csKamp[2] == 0);

			// --- Orman yavrusu (Kor Yavrusu, V26.16) ---
			double[] yavru = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = Mac.istatistik(p);
				com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.oyuncuSifirla(p);
				ist.esyalar.set(0, "kor_yavrusu");
				ist.adetler[0] = 1;
				Statlar st = AbilityManager.durum(p).statlar;
				double carpma0 = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.carpmaHasari(p);
				com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.odulAyarla(p, 14);
				// Seviye atlamasın (TP sayacı sıfırlanır): ölçüm için 10. seviyede 0 TP
				int sv0 = st.seviye, tpEski = st.tp;
				st.seviye = 10;
				st.tp = 0;
				int tp0 = st.tp;
				OrmanCanavari k = canavar("kurbaga");
				double kurbagaTp = OrmanCanavari.seviyeli(LolVeri.orman().getAsJsonObject("turler").getAsJsonObject("kurbaga"), "tp", k.seviye());
				k.setHealth(1);
				Hasar.ver(p, k, 50, Hasar.Tur.FIZIKSEL, true);
				double carpma1 = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.carpmaHasari(p);
				int odul = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.odul(p);
				double ekTp = st.tp - tp0 - kurbagaTp;
				st.seviye = sv0;
				st.tp = tpEski;
				com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.odulAyarla(p, 35);
				double carpma2 = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.carpmaHasari(p);
				OrmanCanavari kurt = canavar("kurt");
				double giris = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.girisCarpani(kurt, p);
				double cikis = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.cikisCarpani(p, kurt, Hasar.Tur.FIZIKSEL);
				double cikisGercek = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.cikisCarpani(p, kurt, Hasar.Tur.GERCEK);
				return new double[] {carpma0, carpma1, carpma2, odul, ekTp, giris, cikis, cikisGercek};
			});
			kontrol("yavru: Carpma 600 -> 15 odulde 1000 -> 35'te 1400", yavru[1], yavru[0] == 600 && yavru[1] == 1000 && yavru[2] == 1400);
			kontrol("yavru: buyuk canavar +1 odul, +80 +150 (ilk) TP", yavru[4], yavru[3] == 15 && Math.abs(yavru[4] - 230) < 1);
			kontrol("yavru: canavardan %50 hasar, canavara +%10 (gercek haric)", yavru[6], yavru[5] == 0.5 && Math.abs(yavru[6] - 1.1) < 1e-9 && yavru[7] == 1);
			// Son evrim (35 ödül): eşya tüketilir, yuva boşalır; etkileri ve tek yavru sınırı sürer (LoL wiki Scorchclaw Pup:
			// "Upon the companion reaching its final evolution, this item is consumed"; "effects and item group limitations persist")
			c.waitTicks(3);
			String[] tuketim = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = Mac.istatistik(p);
				List<String> yuvalar = new java.util.ArrayList<>(ist.esyalar.subList(0, 6));
				return new String[] {String.valueOf(ist.esyalar.contains("kor_yavrusu")), com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.yavru(p),
						String.valueOf(com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.tuketildi(p)),
						String.valueOf(com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.carpmaHasari(p)),
						String.valueOf(com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.evrim(p)),
						com.kuzencraft.sampiyonlar.mac.DukkanKurali.engel("ruzgar_yavrusu", yuvalar, null, "", true, true),
						com.kuzencraft.sampiyonlar.mac.DukkanKurali.engel("uzun_kilic", yuvalar, null, "", true, true)};
			});
			kontrol("yavru: son evrimde esya tuketildi, yuva bos (" + String.join(",", java.util.Arrays.asList(tuketim)) + ")", 0,
					"false".equals(tuketim[0]) && "true".equals(tuketim[2]));
			kontrol("yavru: tuketilince etkiler suruyor (kor, Ilkel Carpma 1400, evrim 2)", 0,
					"kor".equals(tuketim[1]) && "1400.0".equals(tuketim[3]) && "2".equals(tuketim[4]));
			kontrol("yavru: tuketilince ikinci yavru alinamaz, Carpma'li oyuncu baska esya alabilir", 0,
					tuketim[5] != null && tuketim[5].contains("tek_yavru") && tuketim[6] == null);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			// Yavru saldırısı: sana saldıran canavara saniyede bir gerçek hasar
			java.util.concurrent.atomic.AtomicReference<OrmanCanavari> kurtRef = new java.util.concurrent.atomic.AtomicReference<>();
			float[] kurtCan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				OrmanCanavari kurt = canavar("kurbaga") != null ? canavar("kurbaga") : canavar("buyuk_kurt");
				if (kurt == null) kurt = canavar("buyuk_kurt");
				kurtRef.set(kurt);
				p.teleportTo(kurt.getX() + 2, kurt.getY(), kurt.getZ());
				Hasar.ver(p, kurt, 1, Hasar.Tur.GERCEK, true);
				Orman.isabet(p, kurt); // normal vuruş: kamp bize saldırır
				return new float[] {kurt.getHealth(), kurt.getId()};
			});
			c.waitTicks(45);
			float kurtSonra = s.computeOnServer(sv -> {
				OrmanCanavari o = kurtRef.get();
				System.out.println("[ORMAN] yavru saldirisi hedefi: " + o.tur() + " canli=" + o.isAlive() + " hedef=" + o.hedef() + " can=" + o.getHealth());
				return o.getHealth();
			});
			kontrol("yavru saldirisi: kurda 2 sn'de en az 2 x 20 gercek hasar", kurtCan[0] - kurtSonra, kurtCan[0] - kurtSonra >= 39);
			// Canavar Avcısı: minyon altını canavar altınının %40'ını geçince minyon başına 13 az
			int[] avci = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				int ilk = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.minyonAltini(p, 21);
				int son = ilk;
				for (int i = 0; i < 40; i++) son = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.minyonAltini(p, 21);
				Mac.istatistik(p).esyalar.set(0, "");
				com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.oyuncuSifirla(p); // tüketilmiş yavru da gitsin
				return new int[] {ilk, son};
			});
			kontrol("canavar avcisi: once 21, esik asilinca 8", avci[1], avci[0] == 21 && avci[1] == 8);

			// --- Draconic kamplar: bölge oluşunca Mavi Bekçi kutsanır; ölünce 60 sn arma ruhu (öldüren alamaz) ---
			double[] dr = s.computeOnServer(sv -> {
				com.kuzencraft.sampiyonlar.mac.EjderBolgesi.testDonustur(sv, "dag");
				Orman.Kamp k = kamp("mavi_bekci");
				if (k.dogacak() >= 0) Mac.oyunSuresiAyarla(k.dogacak());
				return new double[] {k.dogacak()};
			});
			c.waitTicks(3);
			double[] dr2 = s.computeOnServer(sv -> {
				OrmanCanavari b = canavar("mavi_bekci");
				ServerPlayer p = oyuncu(sv);
				if (b == null) return new double[] {-1, 0, 0};
				double kutsal = "dag".equals(b.draconic()) ? 1 : 0;
				p.teleportTo(b.getX() + 2, b.getY(), b.getZ());
				b.setHealth(1);
				Hasar.ver(p, b, 100, Hasar.Tur.GERCEK, true);
				var r = Orman.ruhlar();
				return new double[] {kutsal, r.size(), r.isEmpty() ? 0 : (r.get(0).bitis() - Mac.oyunSuresi()) / 20.0};
			});
			kontrol("draconic: bolge olunca mavi bekci kutsandi", dr2[0], dr2[0] == 1);
			kontrol("draconic: oldurunce kampta 60 sn arma ruhu", dr2[2], dr2[1] == 1 && Math.abs(dr2[2] - 60) < 0.1);
			c.waitTicks(10);
			int ruhKaldi = s.computeOnServer(sv -> Orman.ruhlar().size());
			kontrol("draconic: oldurenin kendisi ruhu alamaz (yavru sahibi takim arkadasi alir)", ruhKaldi, ruhKaldi == 1);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("orman-draconic-ruh");

			// --- Cehennem korları: kaybeden takımın yarısında 2 kat sık ---
			double[] kor = s.computeOnServer(sv -> {
				String kaybeden = com.kuzencraft.sampiyonlar.mac.EjderBolgesi.kaybedenTakim(sv);
				var cj = LolVeri.epik().getAsJsonObject("bolge").getAsJsonObject("cehennem");
				int kirmiziTaraf = 0, n = 4000;
				for (int i = 0; i < n; i++) {
					Orman.Kamp k = com.kuzencraft.sampiyonlar.mac.EjderBolgesi.korKampi(sv, com.kuzencraft.sampiyonlar.mac.VadiNoktalari.seviye(sv), cj);
					if (k.tur.equals("kayalar")) kirmiziTaraf++;
				}
				return new double[] {"kirmizi".equals(kaybeden) ? 1 : 0, kirmiziTaraf / (double) n};
			});
			// 6 kamptan yalnız kayalar kırmızı yarıda: eşitse 1/6, 2 kat ağırlıkla 2/7 = 0.286
			kontrol("korlar: kaybeden takimin yarisinda 2 kat (2/7)", kor[1], kor[0] == 1 && kor[1] > 0.25 && kor[1] < 0.32);

			// --- Kimya bölgesi bitkileri: bal meyvesi ve görüş çiçeği ---
			double[] km = s.computeOnServer(sv -> {
				com.kuzencraft.sampiyonlar.mac.EjderBolgesi.testDonustur(sv, "kimya");
				int meyve = 0, cicek = 0, blok = 0;
				for (var b : com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.bitkiler()) {
					if (b.tur == com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.Tur.MEYVE) meyve++;
					else cicek++;
					if (!sv.overworld().getBlockState(b.yer).isAir()) blok++;
				}
				return new double[] {meyve, cicek, blok};
			});
			// Test haritasında her kamptan bir tane ve iç kule yok: 4 meyve, 6 çiçek (gerçek haritada 8 + 14)
			kontrol("kimya: 4 meyve + 6 cicek (test haritasi), bloklari dikili", km[0], km[0] == 4 && km[1] == 6 && km[2] == 10);
			double[] my = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				var meyve = com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.bitkiler().stream()
						.filter(b -> b.tur == com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.Tur.MEYVE).findFirst().orElseThrow();
				p.teleportTo(meyve.yer.getX() + 3.5, meyve.yer.getY(), meyve.yer.getZ() + 0.5);
				com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.patlat(p, meyve);
				int adet = com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.meyveler().size();
				p.setHealth(p.getMaxHealth() - 400);
				float h0 = p.getHealth();
				float k0 = com.kuzencraft.sampiyonlar.champion.Destek.kalkanToplami(p);
				com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.ye(p);
				Statlar st = AbilityManager.durum(p).statlar;
				double bek = Math.max(p.getMaxHealth() * 0.035, LolVeri.seviyeArasi(14, 116, st.seviye));
				return new double[] {adet, p.getHealth() - h0, bek, com.kuzencraft.sampiyonlar.champion.Destek.kalkanToplami(p) - k0, meyve.olgun() ? 1 : 0};
			});
			kontrol("bal meyvesi: patlayinca 5 meyve, bitki tomurcuga doner", my[0], my[0] == 5 && my[4] == 0);
			kontrol("bal meyvesi: can %3.5 / 14-116 iyilesir + ayni kalkan (Kimya)", my[1], Math.abs(my[1] - my[2]) < 1 && Math.abs(my[3] - my[2]) < 1);
			// Yürüyerek yeme
			s.runOnServer(sv -> {
				var f = com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.meyveler().get(0);
				oyuncu(sv).teleportTo(f.yer().x, f.yer().y, f.yer().z);
			});
			c.waitTicks(3);
			int kalanMeyve = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.meyveler().size());
			kontrol("bal meyvesi: ustunden gecen yer", kalanMeyve, kalanMeyve == 4);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("orman-kimya-meyve");
			com.kuzencraft.sampiyonlar.mac.Minyon[] rk = new com.kuzencraft.sampiyonlar.mac.Minyon[1];
			net.minecraft.core.BlockPos cy = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.bitkiler().stream()
					.filter(b -> b.tur == com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.Tur.CICEK).findFirst().orElseThrow().yer);
			// +z'ye bakarak çiçeğin önünde dur (istemci de aynı yöne baksın)
			s.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f %d %.2f 0 0", cy.getX() + 0.5, cy.getY(), cy.getZ() - 1.5));
			c.waitTicks(4);
			double[] ck = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				var cicek = com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.bitkiler().stream()
						.filter(b -> b.tur == com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.Tur.CICEK).findFirst().orElseThrow();
				rk[0] = Minyonlar.dogur(sv, "kirmizi", "orta", com.kuzencraft.sampiyonlar.mac.Minyon.Tur.BUYUCU, Mac.oyunSuresi());
				rk[0].snapTo(cicek.yer.getX() + 0.5, cicek.yer.getY(), cicek.yer.getZ() + 8.5, 0, 0);
				com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.patlat(p, cicek);
				return new double[] {com.kuzencraft.sampiyonlar.mac.EkGorus.acigaMi("mavi", rk[0]) ? 1 : 0};
			});
			c.waitTicks(10);
			double cicekHiz = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).statlar.bonus("hareket"));
			kontrol("gorus cicegi: konideki rakip minyon acikta (12 sn)", ck[0], ck[0] == 1);
			kontrol("gorus cicegi: yonune bakan dosta %40 hiz", cicekHiz, cicekHiz >= 0.399);
			c.takeScreenshot("orman-kimya-cicek");
			s.runOnServer(sv -> rk[0].discard());

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			int kalan = s.computeOnServer(sv -> {
				// Ölüm animasyonundaki (1 sn) canavarlar sayılmaz
				var l = sv.overworld().getEntitiesOfClass(OrmanCanavari.class, new net.minecraft.world.phys.AABB(-200, -100, -200, 200, 100, 200), e -> e.isAlive());
				for (OrmanCanavari m : l) System.out.println("[ORMAN] kalan canavar: " + m.tur() + " " + m.position() + " canli=" + m.isAlive());
				return l.size();
			});
			double yh = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).statlar.bonus("yetenekHizi"));
			kontrol("mac sonu: canavarlar kalkti, mavi guc bitti", kalan, kalan == 0 && Math.abs(yh) < 0.01);
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Orman testleri başarısız: " + hatalar);
	}

	private static int canavarSayisi() {
		int n = 0;
		for (Orman.Kamp k : Orman.kamplar()) n += k.uyeler().size();
		return n;
	}

	private static Orman.Kamp kamp(String tur) {
		for (Orman.Kamp k : Orman.kamplar()) if (k.tur.equals(tur)) return k;
		return null;
	}

	private static OrmanCanavari canavar(String tur) {
		for (Orman.Kamp k : Orman.kamplar()) {
			for (OrmanCanavari m : k.uyeler()) if (m.tur().equals(tur) && m.isAlive()) return m;
		}
		return null;
	}
}
