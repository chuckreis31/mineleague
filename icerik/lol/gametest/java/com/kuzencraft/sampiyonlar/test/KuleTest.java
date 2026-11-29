package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/**
 * Kuleler ve inhibitör (Faz 3C): yıkım sırası (dış → iç → inhibitör kulesi → inhibitör → nexus kuleleri → nexus),
 * kulenin şampiyona hasarı ve ısınma, minyona en yüksek can yüzdesi, minyonu şampiyona tercih etme, erken ve arka kapı
 * koruması, minyonun kuleye hasarı, küresel/ilk kule altını, süper minyon, inhibitör ve nexus kulesinin yeniden doğması.
 * Düz dünya, tek koridor (x ekseni): mavi üs x=0.5, kırmızı üs x=100.5; kırmızının orta koridorunda bütün yapılar.
 */
public class KuleTest extends TestTabani {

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
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				n.yapilar = new ArrayList<>(List.of(
						new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", 55.5, 0.5),
						new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "ic", 66.5, 0.5),
						new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "inhibKule", 75.5, 0.5),
						new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "inhibitor", 81.5, 0.5),
						new VadiNoktalari.YapiNoktasi("kirmizi", null, "nexusKule", 85.5, 6.5),
						new VadiNoktalari.YapiNoktasi("kirmizi", null, "nexusKule", 85.5, -5.5),
						new VadiNoktalari.YapiNoktasi("mavi", "orta", "dis", 30.5, 0.5)));
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			int sayi = s.computeOnServer(sv -> Yapilar.hepsi().size());
			kontrol("7 yapi kuruldu", sayi, sayi == 7);
			c.waitTicks(12);
			String koruma = s.computeOnServer(sv -> korumaDizisi(sv));
			kontrol("baslangic korumasi: sadece dis kuleler acik, nexus kapali", koruma.length(), koruma.equals("dis:0 ic:1 inhibKule:1 inhibitor:1 nexusKule:1 nexusKule:1 nexus:1"));
			System.out.println("[KULE] koruma: " + koruma);

			// --- Can çubuğu yakından/uzaktan aynı renkte (0.34.6: yarı saydam sıralama yüzünden yakında yan parçalar koyu
			// zeminin altında kalıyordu). Kendi (mavi) dış kulemize farklı uzaklık ve açılardan bak; canı %50, 5 kaplamadan 3'ü dolu.
			s.runOnServer(sv -> {
				Kule k = kule(sv, "mavi", "dis");
				k.setHealth(k.getMaxHealth() * 0.5F);
			});
			double[][] bakislar = {{16, 0}, {8, 0}, {4.5, 0}, {3.2, 0}, {6, 50}, {3.5, -60}};
			for (double[] b : bakislar) {
				String tp = s.computeOnServer(sv -> {
					Kule k = kule(sv, "mavi", "dis");
					double a = Math.toRadians(b[1]);
					double dx = -Math.cos(a), dz = Math.sin(a); // kuleden oyuncuya yatay yön
					double px = k.getX() + dx * b[0], pz = k.getZ() + dz * b[0];
					// Çubuğun yeri (KuleGorseli.cubukYeri ile aynı): kuleden kameraya doğru pay kadar önde, zeminden 3 blok
					double pay = Math.min(k.getBbWidth() / 2 + 1.2, b[0] * 0.5);
					double cx = k.getX() + dx * pay, cz = k.getZ() + dz * pay, cy = k.getY() + Math.min(3.0, k.getBbHeight() + 0.8);
					double yx = cx - px, yz = cz - pz, yy = cy - (k.getY() + 1.62);
					float yaw = (float) Math.toDegrees(Math.atan2(-yx, yz));
					float pitch = (float) -Math.toDegrees(Math.atan2(yy, Math.sqrt(yx * yx + yz * yz)));
					// snapTo istemciye gitmiyor; tp komutu kamerayı da taşır
					return String.format(java.util.Locale.ROOT, "tp @p %.3f %.3f %.3f %.2f %.2f", px, k.getY(), pz, yaw, pitch);
				});
				s.runCommand(tp);
				c.waitTicks(b == bakislar[0] ? 60 : 8); // ilkinde "Maç başladı" yazısı geçsin
				c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				c.takeScreenshot("kule-cubuk-" + (int) (b[0] * 10) + "-" + (int) b[1]);
			}
			s.runOnServer(sv -> kule(sv, "mavi", "dis").setHealth(kule(sv, "mavi", "dis").getMaxHealth()));

			// --- Kule şampiyona vurur: dk 1'de SG 182 + 168/14 = 194, Kaşif zırhı 24 → 156.45; ikinci vuruş ısınma +%50 → 234.68 ---
			Mac.oyunSuresiAyarla(60 * 20);
			s.runCommand("tp @p 45.5 -60 0.5 -90 0");
			float[] vuruslar = new float[2];
			for (int v = 0; v < 2; v++) {
				float once = s.computeOnServer(sv -> oyuncu(sv).getHealth());
				float kayip = 0;
				for (int i = 0; i < 60 && kayip <= 0; i++) {
					c.waitTicks(1);
					float simdi = s.computeOnServer(sv -> oyuncu(sv).getHealth());
					kayip = once - simdi;
				}
				vuruslar[v] = kayip;
			}
			s.runCommand("tp @p 20.5 -60 0.5 -90 0");
			kontrol("kule -> sampiyon 1. vurus 156.45", vuruslar[0], Math.abs(vuruslar[0] - 156.45) < 1);
			kontrol("kule -> sampiyon 2. vurus (isinma +%50) 234.68", vuruslar[1], Math.abs(vuruslar[1] - 234.68) < 1.5);

			// --- Hedef uyarısı: kule kilitlenince yalnız hedefe bir kez paket (ses + kenar parlaması + çizgi), bırakınca biter ---
			c.waitTicks(5);
			int uyariIstemci0 = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.KuleUyari.sayac);
			int uyariSunucu0 = s.computeOnServer(sv -> Kule.uyariSayisi);
			int uyariKule0 = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.KuleUyari.kule());
			kontrol("uyari: menzil disinda kule hedefi yok", uyariKule0, uyariKule0 == -1);
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
			s.runCommand("tp @p 45.5 -60 0.5 -90 0");
			int uyariBekle = 0;
			while (uyariBekle < 40 && c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.KuleUyari.sayac) == uyariIstemci0) {
				c.waitTicks(1);
				uyariBekle++;
			}
			c.waitTicks(3);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("kule-hedef-uyari");
			c.waitTicks(30); // kilit sürer, kule tekrar vurur: yeni uyarı olmamalı
			int[] uyari = {c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.KuleUyari.sayac) - uyariIstemci0,
					s.computeOnServer(sv -> Kule.uyariSayisi) - uyariSunucu0,
					c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.KuleUyari.kule()),
					s.computeOnServer(sv -> kule(sv, "kirmizi", "dis").getId())};
			System.out.println("[KULE] uyari: " + java.util.Arrays.toString(uyari) + " bekleme " + uyariBekle);
			kontrol("uyari: kilitlenince tek uyari (ses), kilit surerken tekrar yok", uyari[0], uyari[0] == 1 && uyari[1] == 1);
			kontrol("uyari: istemci hedef alan kuleyi biliyor (cizgi)", uyari[2], uyari[2] == uyari[3]);
			s.runCommand("tp @p 20.5 -60 0.5 -90 0");
			c.waitTicks(8);
			int uyariBitti = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.KuleUyari.kule());
			kontrol("uyari: menzilden cikinca kule birakti", uyariBitti, uyariBitti == -1);
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));

			// Bundan sonra oyuncu 18. seviye (ölmesin)
			s.runOnServer(sv -> {
				Statlar st = AbilityManager.durum(oyuncu(sv)).statlar;
				st.kumHavuzu();
				com.kuzencraft.sampiyonlar.stat.StatMotoru.uygula(oyuncu(sv), st);
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			});
			c.waitTicks(100); // ısınma sıfırlansın

			// --- Kule minyonu şampiyona tercih eder; minyona en yüksek canının %45'i (465 → 209.25) ---
			s.runOnServer(sv -> {
				Minyon m = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				m.snapTo(47.5, -60, -3.5, -90, 0);
			});
			s.runCommand("tp @p 46.5 -60 3.5 -90 0");
			c.waitTicks(3);
			float minyonKaybi = 0;
			boolean minyonuSecti = false;
			for (int i = 0; i < 60 && minyonKaybi <= 0; i++) {
				c.waitTicks(1);
				minyonKaybi = s.computeOnServer(sv -> Minyonlar.canli().isEmpty() ? 0 : 465 - Minyonlar.canli().getFirst().getHealth());
				if (!minyonuSecti) minyonuSecti = s.computeOnServer(sv -> kule(sv, "kirmizi", "dis").hedef() instanceof Minyon);
			}
			kontrol("kule: minyonu sampiyona tercih etti", minyonuSecti ? 1 : 0, minyonuSecti);
			kontrol("kule -> yakin minyon %45 = 209.25", minyonKaybi, Math.abs(minyonKaybi - 209.25) < 0.5);
			s.runCommand("tp @p 20.5 -60 0.5 -90 0");
			s.runOnServer(sv -> Minyonlar.sifirla());

			// --- Menzil şekli ve duvar (harita uyarlaması, 14 Kasım 2026: "iç kuleler ormanın içine vuruyor") ---
			// Büyük menzil (1000 birim = 17,9 blok) yalnız x ekseni boyunca |z| <= 3 şeridinde; dışında 750 (13,4 blok).
			s.runOnServer(sv -> {
				Kule k = kule(sv, "kirmizi", "dis");
				k.menzilAyarla(1000);
				k.seritAyarla(0, -3, 3);
			});
			boolean[] sekil = s.computeOnServer(sv -> {
				Kule k = kule(sv, "kirmizi", "dis");
				return new boolean[] {k.sekilIcinde(39.5, 0.5, 0.3), k.sekilIcinde(55.5, 16.5, 0.3), k.sekilIcinde(55.5, 12.5, 0.3)};
			});
			kontrol("sekil: koridorda 16 blok icinde", sekil[0] ? 1 : 0, sekil[0]);
			kontrol("sekil: serit disinda 16 blok disinda", sekil[1] ? 1 : 0, !sekil[1]);
			kontrol("sekil: serit disinda 12 blok (LoL 750) icinde", sekil[2] ? 1 : 0, sekil[2]);
			c.waitTicks(100); // ısınma sıfırlansın
			float koridorda = vurusBekle("tp @p 39.5 -60 0.5 -90 0", 60);
			kontrol("koridordaki oyuncuya (16 blok) vurur", koridorda, koridorda > 0);
			s.runCommand("tp @p 20.5 -60 0.5 -90 0");
			c.waitTicks(100);
			float ormanda = vurusBekle("tp @p 55.5 -60 16.5 180 0", 50);
			kontrol("koridor disindaki (ormandaki) oyuncuya (16 blok) vurmaz", ormanda, ormanda <= 0);
			s.runOnServer(sv -> {
				Kule k = kule(sv, "kirmizi", "dis");
				k.menzilAyarla(0);
				k.seritAyarla(0, 0, 0);
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			});
			// Duvar: kule ile oyuncu arasında 3 blok yüksek taş duvar (10 blok, menzilde) → vurmaz; duvar kalkınca vurur
			s.runCommand("tp @p 20.5 -60 0.5 -90 0");
			s.runCommand("fill 49 -60 -4 49 -58 5 minecraft:stone_bricks");
			c.waitTicks(100);
			float duvarArkasi = vurusBekle("tp @p 45.5 -60 0.5 -90 0", 50);
			kontrol("duvar arkasindaki oyuncuya vurmaz", duvarArkasi, duvarArkasi <= 0);
			// Tek blokluk basamak / alçak çit görüşü kesmez
			s.runCommand("fill 49 -60 -4 49 -58 5 minecraft:air");
			s.runCommand("fill 49 -60 -4 49 -60 5 minecraft:stone_bricks");
			float basamak = vurusBekle(null, 60);
			kontrol("tek blok yuksek engelin arkasindakine vurur", basamak, basamak > 0);
			s.runCommand("fill 49 -60 -4 49 -60 5 minecraft:air");
			s.runCommand("tp @p 20.5 -60 0.5 -90 0");
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
			c.waitTicks(100);

			// --- Devre dışı bırakma (Parti 13: ortak KuleKapatma, Fırtına Ayısı'nın Fırtına Getiren'i): 60 tick hedef tutmaz,
			//     ateş etmez; süre bitince yine vurur. Yetenek hasarı (KuleKapatma.hasarVer) kuleye işler, kendi kulemize dokunmaz ---
			double[] kapat = s.computeOnServer(sv -> {
				Kule k = kule(sv, "kirmizi", "dis");
				Kule dost = kule(sv, "mavi", "dis");
				int n = com.kuzencraft.sampiyonlar.champion.KuleKapatma.alanda(oyuncu(sv), k.position(), 3, 60).size();
				int n2 = com.kuzencraft.sampiyonlar.champion.KuleKapatma.alanda(oyuncu(sv), dost.position(), 3, 60).size();
				float once = k.getHealth();
				com.kuzencraft.sampiyonlar.champion.KuleKapatma.hasarVer(oyuncu(sv), k, 300, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL);
				float kayipK = once - k.getHealth();
				k.setHealth(once);
				return new double[] {n, n2, kayipK, k.devreDisiMi() ? 1 : 0};
			});
			kontrol("kule kapatma: alandaki dusman kulesi devre disi", kapat[0], kapat[0] == 1 && kapat[3] == 1);
			kontrol("kule kapatma: kendi kulemiz etkilenmez", kapat[1], kapat[1] == 0);
			kontrol("kule kapatma: yetenek hasari kuleye isler", kapat[2], kapat[2] > 0);
			float kapaliyken = vurusBekle("tp @p 45.5 -60 0.5 -90 0", 50);
			kontrol("devre disi kule vurmaz", kapaliyken, kapaliyken <= 0);
			float acilinca = vurusBekle(null, 50);
			kontrol("devre disi suresi bitince kule yine vurur", acilinca, acilinca > 0);
			s.runCommand("tp @p 20.5 -60 0.5 -90 0");
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
			c.waitTicks(100);

			// --- Şampiyon kuleye: Kaşif SG ~ (sv18) × 100/160; erken koruma yok (25.05), yakında dost minyon yoksa %80 az;
			//     minyon gidince koruma 3 sn sonra döner. Kristal Büyümesi: en yüksekte, sv18 → canın %18,9'u gerçek hasar ---
			double[] korumaOlcum = s.computeOnServer(sv -> {
				Kule k = kule(sv, "kirmizi", "dis");
				k.kristalAyarla(-1);
				ServerPlayer p = oyuncu(sv);
				Statlar st = AbilityManager.durum(p).statlar;
				double temel = st.ad() * 100 / 160;
				p.snapTo(k.getX() - 9, k.getY(), k.getZ(), -90, 0);
				Mac.oyunSuresiAyarla(2 * 60 * 20);
				float once = k.getHealth();
				com.kuzencraft.sampiyonlar.stat.Hasar.ver(p, k, st.ad(), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL, true);
				double erken = once - k.getHealth();
				Minyon m = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				m.snapTo(k.getX() - 5, k.getY(), k.getZ() + 2, -90, 0);
				once = k.getHealth();
				com.kuzencraft.sampiyonlar.stat.Hasar.ver(p, k, st.ad(), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL, true);
				double tam = once - k.getHealth();
				m.snapTo(k.getX() - 150, k.getY(), k.getZ(), -90, 0); // uzaklaştır
				// minyon gitti: 3 sn dolmadan koruma kapalı, sonra açık
				Mac.oyunSuresiAyarla(Mac.oyunSuresi() + 40);
				once = k.getHealth();
				com.kuzencraft.sampiyonlar.stat.Hasar.ver(p, k, st.ad(), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL, true);
				double gecikme = once - k.getHealth();
				Mac.oyunSuresiAyarla(Mac.oyunSuresi() + 30);
				once = k.getHealth();
				com.kuzencraft.sampiyonlar.stat.Hasar.ver(p, k, st.ad(), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL, true);
				double arka = once - k.getHealth();
				// Kristal: minyon yanında, büyüme 300 sn önce başlamış (en yüksek); seviye 18 tek oyuncu
				m.snapTo(k.getX() - 5, k.getY(), k.getZ() + 2, -90, 0); // geri getir (aşağıdaki minyon->kule testi de kullanır)
				k.kristalAyarla(300);
				int gorsel = k.kristal();
				once = k.getHealth();
				com.kuzencraft.sampiyonlar.stat.Hasar.ver(p, k, st.ad(), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL, true);
				double kristalli = once - k.getHealth();
				double temel2 = st.ad() * 100 / (100 + k.zirh()); // can %90'ın altına indi: Siper yükü zırhı artırdı
				once = k.getHealth();
				com.kuzencraft.sampiyonlar.stat.Hasar.ver(p, k, st.ad(), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL, true);
				double sonraki = once - k.getHealth();
				k.testSifirla(); // kristal vuruşu Siper yükü ve kaplama kırdı: sonraki testler etkilenmesin
				return new double[] {temel, erken, arka, tam, gecikme, kristalli, sonraki, gorsel, k.getMaxHealth(), st.seviye, temel2};
			});
			System.out.println("[KULE] sampiyon->kule temel " + korumaOlcum[0] + " minyonsuz " + korumaOlcum[1] + " arka " + korumaOlcum[2]
					+ " tam " + korumaOlcum[3] + " gecikme " + korumaOlcum[4] + " kristalli " + korumaOlcum[5]);
			kontrol("sampiyon->kule: zirh 60 (x100/160)", korumaOlcum[3], Math.abs(korumaOlcum[3] - korumaOlcum[0]) < 0.5);
			kontrol("arka kapi: minyonsuz %80 az (erken koruma yok)", korumaOlcum[1], Math.abs(korumaOlcum[1] - korumaOlcum[0] * 0.2) < 0.5);
			kontrol("arka kapi: minyon gidince 3 sn tam hasar", korumaOlcum[4], Math.abs(korumaOlcum[4] - korumaOlcum[0]) < 0.5);
			kontrol("arka kapi: 3 sn sonra yine %80 az", korumaOlcum[2], Math.abs(korumaOlcum[2] - korumaOlcum[0] * 0.2) < 0.5);
			double beklenenKristal = korumaOlcum[0] + (0.033 + 0.156 * (korumaOlcum[9] - 1) / 17) * korumaOlcum[8];
			kontrol("kristal: en yuksekte (sv" + (int) korumaOlcum[9] + ") can yuzdesi gercek hasar (" + Math.round(beklenenKristal) + ")", korumaOlcum[5],
					Math.abs(korumaOlcum[5] - beklenenKristal) < 1 && korumaOlcum[7] == 100);
			kontrol("kristal: tukenince sonraki vurus normal", korumaOlcum[6], Math.abs(korumaOlcum[6] - korumaOlcum[10]) < 0.5);

			// --- Minyon kuleye: yakın SG 11 × %60 = 6.6, zırh 60 → 4.125 ---
			float minyonVurusu = 0;
			float kuleOnce = s.computeOnServer(sv -> kule(sv, "kirmizi", "dis").getHealth());
			for (int i = 0; i < 80 && minyonVurusu <= 0; i++) {
				c.waitTicks(1);
				// Kulenin minyona vurduğu anlar karışmasın: kule canı yalnızca minyon vurunca düşer
				minyonVurusu = kuleOnce - s.computeOnServer(sv -> kule(sv, "kirmizi", "dis").getHealth());
			}
			kontrol("minyon -> kule 6.6 x 100/160 = 4.125", minyonVurusu, Math.abs(minyonVurusu - 4.125) < 0.05);
			s.runOnServer(sv -> Minyonlar.sifirla());

			// --- Basamaklı SG (LoL wiki): dış 182 + 12/dk 0:30'dan (13:30'da 350); iç 187 + 16/dk 3:00'ten (17:00'de 427) ---
			double[] sg = s.computeOnServer(sv -> {
				Kule d = kule(sv, "kirmizi", "dis"), i = kule(sv, "kirmizi", "ic");
				return new double[] {d.sg(29), d.sg(30), d.sg(13 * 60 + 29), d.sg(13 * 60 + 30), d.sg(40 * 60), i.sg(179), i.sg(180), i.sg(17 * 60), i.sg(30 * 60)};
			});
			kontrol("SG basamaklari: dis 182/194/338/350/350, ic 187/203/427/427", sg[3],
					sg[0] == 182 && sg[1] == 194 && sg[2] == 338 && sg[3] == 350 && sg[4] == 350 && sg[5] == 187 && sg[6] == 203 && sg[7] == 427 && sg[8] == 427);

			// --- Aşınma: dış kule 13:00'te -45 zırh, küresel altın -30; 15:00'ten sonra -60 / -40 ---
			double[] asinma = s.computeOnServer(sv -> {
				int simdi = Mac.oyunSuresi();
				Kule d = kule(sv, "kirmizi", "dis"), i = kule(sv, "kirmizi", "ic");
				Mac.oyunSuresiAyarla(13 * 60 * 20);
				double z13 = d.zirh(), a13 = d.asinmaAltini(), ic13 = i.zirh();
				Mac.oyunSuresiAyarla(20 * 60 * 20);
				double z20 = d.buyuDirenci(), a20 = d.asinmaAltini();
				Mac.oyunSuresiAyarla(simdi);
				return new double[] {z13, a13, ic13, z20, a20};
			});
			kontrol("asinma: 13. dk dis kule zirh 30 (-10/dk), altin -30; ic kule etkilenmez", asinma[0], asinma[0] == 30 && asinma[1] == 30 && asinma[2] == 60);
			kontrol("asinma: 15. dk sonrasi direnc 0, altin -40", asinma[3], asinma[3] == 0 && asinma[4] == 40);

			// --- Yıkım: dış kule → iç açılır; küresel 50 + ilk kule 300 + kalan 5 kaplama (5 × 120) ---
			int[] altin = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				int once = Mac.istatistik(p).altin;
				Kule k = kule(sv, "kirmizi", "dis");
				k.setHealth(1);
				AbilityManager.durum(p).statlar.sonrakiSaldiri = 0;
				com.kuzencraft.sampiyonlar.stat.Hasar.ver(p, k, 500, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL, true);
				return new int[] {Mac.istatistik(p).altin - once, k.isAlive() ? 1 : 0};
			});
			kontrol("dis kule yikildi", altin[1], altin[1] == 0);
			kontrol("altin: kuresel 50 + ilk kule 300 + 5 kaplama 600", altin[0], altin[0] == 950);
			c.waitTicks(12);
			koruma = s.computeOnServer(sv -> korumaDizisi(sv));
			kontrol("dis yikilinca ic acildi", koruma.length(), koruma.startsWith("ic:0 inhibKule:1 inhibitor:1"));

			// --- Kaplama + Siper (iç kule): canı %90'ın altına inince 1 kaplama (+120 altın) ve 1 Siper yükü (26.01 eşikleri aynı) ---
			s.runCommand("tp @p 20.5 -60 0.5 -90 0");
			double[] kaplama = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Kule k = kule(sv, "kirmizi", "ic");
				p.snapTo(k.getX() - 9, k.getY(), k.getZ(), -90, 0);
				int k0 = k.kaplama();
				double z0 = k.zirh();
				k.setHealth(k.getMaxHealth() * 0.8F + 1);
				int a0 = Mac.istatistik(p).altin;
				com.kuzencraft.sampiyonlar.stat.Hasar.ver(p, k, 300, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL, true);
				return new double[] {k0, z0, k.kaplama(), Mac.istatistik(p).altin - a0, k.siperYuku(), k.zirh(), k.buyuDirenci(), k.getHealth() / k.getMaxHealth(),
						k.sonHasarVerenler(10).contains(p.getUUID()) ? 1 : 0};
			});
			kontrol("kaplama: koridor kulesi 5 kaplamayla basliyor, Siper yok (zirh 60)", kaplama[0], kaplama[0] == 5 && kaplama[1] == 60);
			kontrol("kaplama: %90 altina inince 1 kaplama dustu, +120 altin", kaplama[3], kaplama[2] == 4 && kaplama[3] == 120 && kaplama[7] < 0.8);
			kontrol("Siper: %90 esigi 1 yuk, yakinda 1 sampiyon = +30 zirh/direnc", kaplama[5],
					kaplama[4] == 1 && kaplama[5] == 90 && kaplama[6] == 90);
			double[] siper = s.computeOnServer(sv -> {
				Kule k = kule(sv, "kirmizi", "ic");
				k.setHealth(k.getMaxHealth() * 0.56F);
				oyuncu(sv).snapTo(k.getX() - 14, k.getY(), k.getZ(), -90, -12);
				com.kuzencraft.sampiyonlar.stat.Hasar.ver(oyuncu(sv), k, 2000, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL, true);
				Mac.oyunSuresiAyarla(Mac.oyunSuresi() + 19 * 20);
				return new double[] {k.siperYuku(), k.kaplama(), k.getHealth() / k.getMaxHealth()};
			});
			kontrol("Siper + kaplama: %75 ve %55 esikleri +2 yuk (toplam 3), 2 kaplama daha dustu (kalan 2)", siper[0] * 10 + siper[1], siper[0] == 3 && siper[1] == 2);
			int asist = s.computeOnServer(sv -> kule(sv, "kirmizi", "ic").sonHasarVerenler(10).contains(oyuncu(sv).getUUID()) ? 1 : 0);
			kontrol("kaplama asisti: vuran sampiyon 10 sn kayitli, 19 sn sonra dustu", kaplama[8] * 10 + asist, kaplama[8] == 1 && asist == 0);
			c.waitTicks(3);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("kule-kaplama-siper");
			int siperDurum = s.computeOnServer(sv -> kule(sv, "kirmizi", "ic").siperYuku());
			kontrol("Siper: son yukten 19 sn sonra hala var", siperDurum, siperDurum == 3);
			s.runOnServer(sv -> Mac.oyunSuresiAyarla(Mac.oyunSuresi() + 2 * 20));
			c.waitTicks(3);
			siperDurum = s.computeOnServer(sv -> kule(sv, "kirmizi", "ic").siperYuku());
			kontrol("Siper: 20 sn dolunca bitti", siperDurum, siperDurum == 0);

			// --- Kaplama 14:00 sonrası da altın verir (26.01); minyon kırarsa altın yok; sohbet mesajı ---
			int[] gecKaplama = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Kule k = kule(sv, "kirmizi", "ic");
				p.snapTo(k.getX() - 9, k.getY(), k.getZ(), -90, 0);
				int simdi = Mac.oyunSuresi();
				Mac.oyunSuresiAyarla(20 * 60 * 20);
				k.testSifirla(); // 5 kaplama; eşikler 26.01: %90/75/55/30
				int kap0 = k.kaplama();
				k.setHealth(k.getMaxHealth() * 0.9F + 1);
				int a0 = Mac.istatistik(p).altin;
				com.kuzencraft.sampiyonlar.stat.Hasar.ver(p, k, 300, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL, true);
				int gecAltin = Mac.istatistik(p).altin - a0, kap1 = k.kaplama();
				k.setHealth(k.getMaxHealth() * 0.75F + 1);
				Minyon m = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				int a1 = Mac.istatistik(p).altin;
				k.minyonVurdu(m, 400);
				int minyonAltin = Mac.istatistik(p).altin - a1, kap2 = k.kaplama();
				m.discard();
				Mac.oyunSuresiAyarla(simdi);
				return new int[] {kap0, kap1, gecAltin, kap2, minyonAltin};
			});
			System.out.println("[KULE] gec kaplama: " + java.util.Arrays.toString(gecKaplama));
			kontrol("kaplama: 20. dk'da da dusuyor ve +120 altin (26.01: 14:00'te kalkmiyor)", gecKaplama[2],
					gecKaplama[1] == gecKaplama[0] - 1 && gecKaplama[2] == 120);
			kontrol("kaplama: minyon kirsa da yakindaki sampiyon +120 altin alir (LoL 14.19)", gecKaplama[4], gecKaplama[3] == gecKaplama[1] - 1 && gecKaplama[4] == 120);
			c.waitTicks(3);
			c.takeScreenshot("kule-kaplama-mesaj");

			// --- O1 minyon/yapı kuralları: orta kuşatma kuleye %30 hızlı (V10.23), süper minyon güç alanı +35/+35 ve can
			// yenilenmesi 67.5/5 sn, kule süper minyona en yüksek canının %7'si (Super Mech Armor) ---
			double[] o1 = s.computeOnServer(sv -> {
				Kule k = kule(sv, "kirmizi", "ic");
				Minyon orta = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.KUSATMA, 600);
				Minyon ust = Minyonlar.dogur(sv, "mavi", "ust", Minyon.Tur.KUSATMA, 600);
				Minyon sup = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.SUPER, 600);
				Minyon yakin = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				Minyon rakip = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
				double z0 = yakin.zirh(), d0 = yakin.buyuDirenci();
				sup.setHealth(sup.getMaxHealth() - 500);
				sup.superTick((net.minecraft.server.level.ServerLevel) sup.level());
				double[] r = {orta.temelAralik(k), ust.temelAralik(k), orta.temelAralik(rakip), yakin.zirh() - z0, yakin.buyuDirenci() - d0,
						rakip.zirh(), sup.getMaxHealth() - sup.getHealth(), k.hasar(sup, Mac.oyunSuresi() / 20.0) / sup.getMaxHealth(), sup.zirh()};
				for (Minyon m : new Minyon[] {orta, ust, sup, yakin, rakip}) m.discard();
				return r;
			});
			System.out.println("[KULE] O1: " + java.util.Arrays.toString(o1));
			kontrol("orta kusatma kuleye 15 tick (1.0 x 1.3 SH), ust kusatma ve minyona 20", o1[0], o1[0] == 15 && o1[1] == 20 && o1[2] == 20);
			kontrol("super guc alani: dost yakin minyona +35 zirh/+35 direnc, rakibe ve supere yok", o1[3],
					o1[3] == 35 && o1[4] == 35 && o1[5] == 0 && o1[8] == 100);
			kontrol("super can yenilenmesi 67.5 / 5 sn = 13.5 (500 eksikten 486.5 kaldi)", o1[6], Math.abs(o1[6] - 486.5) < 0.01);
			kontrol("kule super minyona en yuksek canin %7'si", o1[7], Math.abs(o1[7] - 0.07) < 1e-9);

			// --- Kaplama paylaşımı: 1200 birimdeki rakip şampiyonlar bölüşür, menzil dışı almaz (kıran ve asist hariç) ---
			int[] pay = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Kule k = kule(sv, "kirmizi", "ic");
				int simdi = Mac.oyunSuresi();
				Mac.oyunSuresiAyarla(20 * 60 * 20 + 11 * 20); // yukarıdaki vuruşlar 10 sn'lik asist listesinden düşsün
				double r = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(
						com.kuzencraft.sampiyonlar.stat.LolVeri.yapilar().getAsJsonObject("kaplama").get("yerelMenzil").getAsDouble());
				Bot b = new Bot((net.minecraft.server.level.ServerLevel) k.level(),
						new com.mojang.authlib.GameProfile(java.util.UUID.fromString("00000000-0000-0000-0000-0000000ca91a"), "KaplamaSahte"));
				com.kuzencraft.sampiyonlar.champion.Takimlar.katil(b, com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI);
				List<ServerPlayer> adaylar = List.of(p, b);
				// ikisi de yakında (ikincisi menzil sınırının hemen içinde), minyon kırdı → ikiye bölünür, oyuncu 60 alır
				p.snapTo(k.getX() - 9, k.getY(), k.getZ(), -90, 0);
				b.snapTo(k.getX() + r - 1, k.getY(), k.getZ(), 90, 0);
				var ikisi = Yapilar.kaplamaAlanlari(k, null, adaylar);
				int a0 = Mac.istatistik(p).altin;
				int kisiBasi = Yapilar.kaplamaPayiVer(ikisi, 1, 120);
				int alinan = Mac.istatistik(p).altin - a0;
				// sahte oyuncu menzil dışında → yalnız gerçek oyuncu
				b.snapTo(k.getX() + r + k.getBbWidth() + 3, k.getY(), k.getZ(), 90, 0);
				int tek = Yapilar.kaplamaAlanlari(k, null, adaylar).size();
				// ikisi de menzil dışında, minyon kırdı → kimse almaz; menzil dışındaki kıran şampiyonsa o alır
				p.snapTo(k.getX() - r - k.getBbWidth() - 3, k.getY(), k.getZ(), -90, 0);
				int hic = Yapilar.kaplamaAlanlari(k, null, adaylar).size();
				var kiranUzak = Yapilar.kaplamaAlanlari(k, p, adaylar);
				// kırmızı takımdan (kulenin kendi takımı) biri hiç almaz
				com.kuzencraft.sampiyonlar.champion.Takimlar.katil(b, com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI);
				b.snapTo(k.getX() + 3, k.getY(), k.getZ(), 90, 0);
				int dostKule = Yapilar.kaplamaAlanlari(k, null, adaylar).contains(b) ? 1 : 0;
				sv.getScoreboard().removePlayerFromTeam(b.getScoreboardName());
				b.discard();
				p.snapTo(k.getX() - 9, k.getY(), k.getZ(), -90, 0);
				Mac.oyunSuresiAyarla(simdi);
				return new int[] {ikisi.size(), kisiBasi, alinan, tek, hic, kiranUzak.size() == 1 && kiranUzak.contains(p) ? 1 : 0, dostKule};
			});
			System.out.println("[KULE] kaplama paylasim: " + java.util.Arrays.toString(pay));
			kontrol("kaplama paylasimi: menzildeki iki rakip sampiyon 120'yi boluşur (60'ar)", pay[2], pay[0] == 2 && pay[1] == 60 && pay[2] == 60);
			kontrol("kaplama paylasimi: menzil disindaki sampiyon almaz", pay[3], pay[3] == 1);
			kontrol("kaplama paylasimi: minyon kirdi, yakinda kimse yok -> altin yok", pay[4], pay[4] == 0);
			kontrol("kaplama paylasimi: kiran sampiyon uzakta olsa da alir", pay[5], pay[5] == 1);
			kontrol("kaplama paylasimi: kulenin kendi takimi almaz", pay[6], pay[6] == 0);
			s.runCommand("tp @p 20.5 -60 0.5 -90 0");
			c.waitTicks(3);

			// --- Yıkılma görseli (kullanıcı isteği): iç kulenin yerine taş kule kur, yıkınca yukarıdan aşağı silinsin ---
			int[] taban = s.computeOnServer(sv -> {
				Kule k = kule(sv, "kirmizi", "ic");
				int x = (int) Math.floor(k.getX()), y = (int) Math.floor(k.getY()), z = (int) Math.floor(k.getZ());
				var level = sv.overworld();
				for (int dy = 0; dy < 9; dy++) {
					int r = dy == 8 ? 2 : 1;
					for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
						level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x + dx, y + dy, z + dz),
								(dy == 8 ? net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE : net.minecraft.world.level.block.Blocks.STONE_BRICKS).defaultBlockState());
					}
				}
				oyuncu(sv).snapTo(k.getX() - 13, k.getY(), k.getZ() + 0.5, -90, -8);
				return new int[] {x, y, z};
			});
			c.waitTicks(10);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("kule-yikim-once");
			s.runOnServer(sv -> yik(sv, "ic"));
			c.waitTicks(22);
			c.takeScreenshot("kule-yikim-suruyor");
			boolean[] yari = s.computeOnServer(sv -> {
				var level = sv.overworld();
				return new boolean[] {level.getBlockState(new net.minecraft.core.BlockPos(taban[0], taban[1] + 8, taban[2])).isAir(),
						!level.getBlockState(new net.minecraft.core.BlockPos(taban[0] + 1, taban[1] + 1, taban[2])).isAir()};
			});
			kontrol("yikim: tepe silindi, alt katlar henuz duruyor (yukaridan asagi)", yari[0] ? 1 : 0, yari[0] && yari[1]);
			c.waitTicks(50);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("kule-moloz");
			int[] moloz = s.computeOnServer(sv -> {
				var level = sv.overworld();
				int ust = 0, alt = 0;
				for (int dy = 0; dy < 9; dy++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
					boolean dolu = !level.getBlockState(new net.minecraft.core.BlockPos(taban[0] + dx, taban[1] + dy, taban[2] + dz)).isAir();
					if (dolu && dy >= 3) ust++;
					if (dolu && dy < 2) alt++;
				}
				return new int[] {ust, alt, com.kuzencraft.sampiyonlar.mac.YapiYikimi.hepsiBitti() ? 1 : 0};
			});
			kontrol("yikim bitti: kule gitti, yerde moloz kaldi", moloz[1], moloz[0] == 0 && moloz[1] > 0 && moloz[2] == 1);
			s.runCommand("tp @p 20.5 -60 0.5 -90 0");
			c.waitTicks(3);

			// --- Parti 14: Fitil Cini'nin Çanta Bombası kule infazı (derece 5: canı %35'in altındaki rakip kuleyi yıkar) ---
			kuleInfazi();

			// iç (yıkıldı), inhibitör kulesi, inhibitör → nexus kuleleri açılır; mavi orta koridora süper minyon
			for (String tur : new String[] {"inhibKule", "inhibitor"}) {
				s.runOnServer(sv -> yik(sv, tur));
				c.waitTicks(12);
			}
			koruma = s.computeOnServer(sv -> korumaDizisi(sv));
			System.out.println("[KULE] inhibitor sonrasi: " + koruma);
			kontrol("inhibitor yikilinca nexus kuleleri acildi, nexus hala kapali", koruma.length(), koruma.equals("nexusKule:0 nexusKule:0 nexus:1"));
			int sup = s.computeOnServer(sv -> Yapilar.superMinyon("mavi", "orta"));
			kontrol("rakip inhibitoru yikik koridora 1 super minyon", sup, sup == 1);
			// Wiki Super minion: inhibitörün dönmesine 2 dalga kala (30 sn aralıkta < 60 sn) süper minyon çıkmaz
			int[] durma = s.computeOnServer(sv -> {
				int kalan = Yapilar.inhibitorKalan("kirmizi", "orta");
				int simdi = Mac.oyunSuresi();
				return new int[] {kalan, Yapilar.superMinyon("mavi", "orta", simdi + kalan - 61 * 20, 600),
						Yapilar.superMinyon("mavi", "orta", simdi + kalan - 59 * 20, 600),
						Yapilar.superMinyon("mavi", "orta", simdi + kalan - 51 * 20, 500)};
			});
			kontrol("inhibitor 5 dk sonra donecek", durma[0], Math.abs(durma[0] - 300 * 20) <= 20);
			kontrol("super: donmeye 61 sn kala var, 59 sn kala yok (2 x 30 sn), 25 sn aralikta 51 sn kala var", durma[1] * 100 + durma[2] * 10 + durma[3],
					durma[1] == 1 && durma[2] == 0 && durma[3] == 1);
			String dalga = s.computeOnServer(sv -> Minyonlar.superEkle(Minyonlar.bilesim(3, 200, true), 1).toString());
			kontrol("super minyon kusatmanin yerini alir, onde", dalga.length(), dalga.equals("[SUPER, YAKIN, YAKIN, YAKIN, BUYUCU, BUYUCU, BUYUCU]"));
			s.runOnServer(sv -> yik(sv, "nexusKule"));
			s.runOnServer(sv -> yik(sv, "nexusKule"));
			c.waitTicks(12);
			koruma = s.computeOnServer(sv -> korumaDizisi(sv));
			kontrol("iki nexus kulesi yikilinca nexus acildi", koruma.length(), koruma.equals("nexus:0"));
			c.takeScreenshot("kule-yikildi");

			// --- Yeniden doğma: nexus kulesi 3 dk (%40 can), inhibitör 5 dk ---
			Mac.oyunSuresiAyarla(Mac.oyunSuresi() + 181 * 20);
			c.waitTicks(25);
			String nk = s.computeOnServer(sv -> {
				StringBuilder sb = new StringBuilder();
				for (VadiYapisi y : Yapilar.hepsi()) if (y.tur() == VadiYapisi.Tur.NEXUS_KULE) sb.append(Math.round(y.getHealth())).append(' ');
				return sb.toString().trim();
			});
			// Doğduktan sonraki 25 tikte saniyede 6 yenilenme en fazla 2 kez işleyebilir (%40 eşiği %70'e kadar yenilenir)
			boolean dogdu = nk.split(" ").length == 2;
			for (String h : nk.split(" ")) dogdu &= !h.isEmpty() && Integer.parseInt(h) >= 1400 && Integer.parseInt(h) <= 1412;
			System.out.println("[KULE] nexus kuleleri: " + nk);
			kontrol("3 dk sonra nexus kuleleri %40 canla dogdu (1400 + en fazla 2 x 6 yenilenme)", nk.length(), dogdu);
			Mac.oyunSuresiAyarla(Mac.oyunSuresi() + 120 * 20);
			c.waitTicks(25);
			koruma = s.computeOnServer(sv -> korumaDizisi(sv));
			System.out.println("[KULE] 5 dk sonra: " + koruma);
			kontrol("5 dk sonra inhibitor dondu, nexus kuleleri ve nexus yine korunuyor", koruma.length(),
					koruma.equals("inhibitor:0 nexusKule:1 nexusKule:1 nexus:1"));

			// --- Görüntü: düşman kulesinin menzil çemberi ve can çubukları ---
			s.runOnServer(sv -> Mac.oyunSuresiAyarla(6 * 60 * 20));
			s.runCommand("tp @p 68.5 -57.5 0.5 -90 12");
			c.waitTicks(20);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("kule-menzil-ve-cubuklar");

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			int[] geri = s.computeOnServer(sv -> {
				var level = sv.overworld();
				var tepe = level.getBlockState(new net.minecraft.core.BlockPos(taban[0], taban[1] + 8, taban[2]));
				var kenar = level.getBlockState(new net.minecraft.core.BlockPos(taban[0] + 2, taban[1], taban[2] + 2));
				int r = tepe.is(net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE) && kenar.isAir() ? 1 : 0;
				// test kulesini kaldır
				for (int dy = 0; dy < 9; dy++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
					level.setBlockAndUpdate(new net.minecraft.core.BlockPos(taban[0] + dx, taban[1] + dy, taban[2] + dz),
							net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
				}
				return new int[] {r, com.kuzencraft.sampiyonlar.mac.YapiYikimi.sayi()};
			});
			kontrol("mac bitince kule taslari geri geldi, moloz kalkti", geri[0], geri[0] == 1 && geri[1] == 0);
			int kalan = s.computeOnServer(sv -> sv.overworld().getEntitiesOfClass(VadiYapisi.class, new AABB(-200, -100, -200, 200, 100, 200), e -> true).size());
			kontrol("mac sonu: yapilar kaldirildi", kalan, kalan == 0);
			Minyonlar.dalgalarKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Kule testleri başarısız: " + hatalar);
	}

	/**
	 * Parti 14: Çanta Bombası (Fitil Cini W, derece 5) inhibitör kulesinin yanında patlar: canı %40 iken kule durur, %34 iken
	 * yıkılır (yıkılma akışı: küresel altın). Korunan kule (nexus kulesi) infaz edilmez. Sonra Kaşif'e dönülür.
	 */
	private void kuleInfazi() {
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			AbilityManager.sampiyonSec(p, com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get("fitil_cini"));
		});
		c.waitTicks(2);
		boolean korunanDurdu = s.computeOnServer(sv -> {
			Kule nk = kule(sv, "kirmizi", "nexusKule");
			nk.setHealth(nk.getMaxHealth() * 0.1F);
			boolean yikildi = com.kuzencraft.sampiyonlar.mac.KuleInfazi.infaz(nk, oyuncu(sv), 0.35);
			nk.setHealth(nk.getMaxHealth());
			return !yikildi && nk.isAlive();
		});
		kontrol("infaz: korunan nexus kulesi yikilmaz", korunanDurdu ? 1 : 0, korunanDurdu);
		double[] sonuc = new double[2];
		for (int deneme = 0; deneme < 2; deneme++) {
			float oran = deneme == 0 ? 0.40F : 0.34F;
			String tp = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Kule k = kule(sv, "kirmizi", "inhibKule");
				k.setHealth(k.getMaxHealth() * oran);
				var d = AbilityManager.durum(p);
				d.statlar.derece[1] = 5;
				d.statlar.mana = d.statlar.maxMana();
				AbilityManager.sayaclariSifirla(p);
				// iç kulenin molozundan (x 64-68) uzakta dur
				return String.format(java.util.Locale.ROOT, "tp @p %.2f %.2f %.2f -90 0", k.getX() - 6, k.getY(), k.getZ());
			});
			s.runCommand(tp);
			c.waitTicks(3);
			int altinOnce = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new com.kuzencraft.sampiyonlar.network.YetenekKullanPayload(1, 0, 0)));
			c.waitTicks(14);
			s.runOnServer(sv -> {
				Kule k = kule(sv, "kirmizi", "inhibKule");
				var yer = com.kuzencraft.sampiyonlar.champion.champions.FitilCini.cantaYeri(AbilityManager.durum(oyuncu(sv)));
				System.out.println("[KULE] infaz denemesi: canta=" + yer + " kule=" + k.position() + " korunuyor=" + k.korunuyor()
						+ " can=" + k.getHealth() / k.getMaxHealth() + " oyuncu=" + oyuncu(sv).position());
			});
			s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new com.kuzencraft.sampiyonlar.network.YetenekKullanPayload(1, 0, 0)));
			c.waitTicks(3);
			final int d0 = deneme;
			s.runOnServer(sv -> {
				Kule k = kule(sv, "kirmizi", "inhibKule");
				sonuc[d0] = k == null || !k.isAlive() ? 1 : 0;
			});
			int altinFark = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin) - altinOnce;
			if (deneme == 0) kontrol("infaz: canı %40 olan kule cantadan sonra duruyor", sonuc[0], sonuc[0] == 0);
			else kontrol("infaz: canı %34 olan kule yikildi, kuresel altin geldi (" + altinFark + ")", sonuc[1], sonuc[1] == 1 && altinFark > 0);
		}
		c.takeScreenshot("kule-infaz");
		s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get("kasif")));
		s.runCommand("tp @p 20.5 -60 0.5 -90 0");
		c.waitTicks(3);
	}

	/** Kırmızı yapıların koruma durumu (sıralı) + nexus. */
	private static String korumaDizisi(MinecraftServer sv) {
		StringBuilder sb = new StringBuilder();
		for (String tur : new String[] {"dis", "ic", "inhibKule", "inhibitor", "nexusKule"}) {
			for (VadiYapisi y : Yapilar.hepsi()) {
				if (y.isAlive() && y.takim().equals("kirmizi") && y.tur().id.equals(tur)) sb.append(tur).append(':').append(y.korunuyor() ? 1 : 0).append(' ');
			}
		}
		Nexus x = null;
		for (Nexus n : sv.overworld().getEntitiesOfClass(Nexus.class, new AABB(-200, -100, -200, 200, 100, 200), e -> true)) {
			if (n.getTeam() != null && n.getTeam().getName().equals("kirmizi")) x = n;
		}
		sb.append("nexus:").append(x != null && x.korunuyor() ? 1 : 0);
		return sb.toString();
	}

	private static void yik(MinecraftServer sv, String tur) {
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y.isAlive() && y.takim().equals("kirmizi") && y.tur().id.equals(tur)) {
				y.kill(sv.overworld());
				return;
			}
		}
	}

	private static Kule kule(MinecraftServer sv, String takim, String tur) {
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y instanceof Kule k && y.isAlive() && y.takim().equals(takim) && y.tur().id.equals(tur)) return k;
		}
		return null;
	}

	/** İsteğe bağlı komutu çalıştırıp en çok {@code tick} boyunca oyuncunun can kaybını bekler (0 = vurulmadı). */
	private float vurusBekle(String komut, int tick) {
		float once = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		if (komut != null) s.runCommand(komut);
		float kayip = 0;
		for (int i = 0; i < tick && kayip <= 0; i++) {
			c.waitTicks(1);
			kayip = once - s.computeOnServer(sv -> oyuncu(sv).getHealth());
		}
		return kayip;
	}

	/** Fabric'in FakePlayer'ı takımda görünmez (getTeam hep null); takımı skor tablosundan okusun (YukTest'teki gibi). */
	private static final class Bot extends net.fabricmc.fabric.api.entity.FakePlayer {
		Bot(net.minecraft.server.level.ServerLevel level, com.mojang.authlib.GameProfile profil) {
			super(level, profil);
		}

		@Override
		public net.minecraft.world.scores.PlayerTeam getTeam() {
			return level().getScoreboard().getPlayersTeam(getScoreboardName());
		}
	}
}
