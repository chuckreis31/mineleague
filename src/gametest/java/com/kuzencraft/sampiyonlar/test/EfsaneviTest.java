package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Efsanevi eşyalar ve eşya pasifleri (Faz 3D): tarif indirimi (iç içe), satın alma, statlar, kritik, her pasif türünden en az
 * bir sayısal ölçüm (isabet hasarı, Büyü Kılıcı, Kaynayan Vuruş, Yankı, Azap, Kor Çiçeği, yüzde büyü delme, Oyma, Dikenler,
 * Sağlam Kaya, Hayat Çizgisi, Büyü Kalkanı, Kan Kalkanı, Mana Akışı + Huşu, Yakalayan Pençeler, Yakma, Izdırap, Işık Kalkanı
 * Vuruşu, üç vuruşta yavaşlatma, sebat, Tükenmez), etkin eşyalar (Kum Saati, Demir Madalyon) ve dükkanın efsanevi sekmesi.
 */
public class EfsaneviTest extends TestTabani {
	public EfsaneviTest() {
		bicim = "%.3f";
	}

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
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @p 0.5 -60 0.5");
			c.waitTicks(3);

			// --- Fiyat ve tarif (iç içe) ---
			int[] fiyat = s.computeOnServer(sv -> new int[] {
					Dukkan.fiyat("sis_kilici", Arrays.asList("vampir_asasi", "kavisli_yay", "", "", "", "")),
					Dukkan.fiyat("sis_kilici", Arrays.asList("hancer", "", "", "", "", "")),
					Dukkan.fiyat("uclu_kudret", Arrays.asList("parlak_zerre", "yakut", "", "", "", "")),
					Dukkan.fiyat("kum_saati", Arrays.asList("bez_zirh", "buyu_kitabi", "", "", "", ""))});
			kontrol("tarif: vampir+kavisli varken Sis Kilici 1600", fiyat[0], fiyat[0] == 1600);
			kontrol("ic ice tarif: hancer varken Sis Kilici 2950", fiyat[1], fiyat[1] == 2950);
			kontrol("ic ice tarif: zerre+yakut varken Uclu Kudret 2683", fiyat[2], fiyat[2] == 2683);
			kontrol("ic ice tarif: bez zirh+kitap varken Kum Saati 2550", fiyat[3], fiyat[3] == 2550);
			double[] alim = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				ist(sv).altin = 10000;
				double ad0 = st(sv).ad();
				Dukkan.satinAl(p, "hancer");
				String h = Dukkan.satinAl(p, "sis_kilici");
				long dolu = ist(sv).esyalar.subList(0, 6).stream().filter(x -> !x.isEmpty()).count();
				return new double[] {h == null ? 1 : 0, 10000 - ist(sv).altin, dolu, st(sv).ad() - ad0, st(sv).bonus("canCalma"),
						st(sv).bonus("saldiriHizi")};
			});
			kontrol("Sis Kilici alindi: hancer tuketildi, 3200 altin, tek yuva", alim[1], alim[0] == 1 && alim[1] == 3200 && alim[2] == 1);
			kontrol("Sis Kilici statlari: +40 SG, %10 can calma, %25 saldiri hizi", alim[3],
					Math.abs(alim[3] - 40) < 0.01 && Math.abs(alim[4] - 0.10) < 1e-6 && Math.abs(alim[5] - 0.25) < 1e-6);
			s.runCommand("tp @p 25.5 -60 25.5"); // fıskiye iyileştirmesi/manası ölçümleri bozmasın
			c.waitTicks(3);

			// --- İsabet hasarı: Sis Kenarı (uzak menzil %6 anlık can, fiziksel) ---
			double[] sis = s.computeOnServer(sv -> {
				Minyon m = minyon(sv, 2);
				double can = m.getHealth();
				EsyaPasifleri.isabetEtkileri(oyuncu(sv), m, true);
				double r[] = {can - m.getHealth(), Hasar.azalt(can * 0.06, m.zirh())};
				m.discard();
				return r;
			});
			kontrol("Sis Kenari: anlik canin %6'si fiziksel", sis[0], Math.abs(sis[0] - sis[1]) < 0.05);

			// --- Kritik (V26.01: taban %200): Yıldız Kılıcı (%25 şans, ×2.30), Kehanet Kalkanı'na %30 az ---
			double[] kritik = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "yildiz_kilici");
				FakePlayer f = sahte(sv);
				EsyaPasifleri.guncelle(f, List.of("kehanet_kalkani"));
				Minyon m = minyon(sv, 2);
				EsyaPasifleri.kritikZar = () -> 0.0;
				double k1 = EsyaPasifleri.saldiriCarpani(p, st(sv), m);
				double k2 = EsyaPasifleri.saldiriCarpani(p, st(sv), f);
				EsyaPasifleri.kritikZar = () -> 0.99;
				double k3 = EsyaPasifleri.saldiriCarpani(p, st(sv), m);
				m.discard();
				EsyaPasifleri.guncelle(f, List.of());
				kadroya(f, null);
				return new double[] {st(sv).kritik(), k1, k2, k3};
			});
			kontrol("Yildiz Kilici: %25 kritik sansi", kritik[0], Math.abs(kritik[0] - 0.25) < 1e-6);
			kontrol("kritik carpani 2.00 + 0.30 = 2.30, zar tutmazsa 1", kritik[1], Math.abs(kritik[1] - 2.30) < 1e-6 && kritik[3] == 1);
			kontrol("Kehanet Kalkani: kritik %30 az (2.30 -> 1.61)", kritik[2], Math.abs(kritik[2] - 1.61) < 1e-6);

			// --- Büyü Kılıcı (Üçlü Kudret): yetenekten sonraki vuruş +%200 temel SG; Çabukluk +20 hareket ---
			double[] bk = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "uclu_kudret");
				Minyon m = minyon(sv, 2);
				EsyaPasifleri.yetenekKullanildi(p, 0);
				double can = m.getHealth();
				EsyaPasifleri.isabetEtkileri(p, m, true);
				double ilk = can - m.getHealth();
				can = m.getHealth();
				EsyaPasifleri.isabetEtkileri(p, m, true);
				double ikinci = can - m.getHealth();
				double r[] = {ilk, Hasar.azalt(2 * st(sv).temelAd(), m.zirh()), ikinci, st(sv).bonus("hareketDuz")};
				m.discard();
				return r;
			});
			kontrol("Buyu Kilici: +%200 temel SG fiziksel", bk[0], Math.abs(bk[0] - bk[1]) < 0.05);
			kontrol("Buyu Kilici harcandi (ikinci vurus 0), Cabukluk +20 hareket", bk[2], bk[2] < 0.001 && Math.abs(bk[3] - 20) < 0.01);

			// --- Kaynayan Vuruş + Gazap (Hiddet Bıçağı): 4 yük %32 saldırı hızı, 6. vuruş isabeti iki kez ---
			double[] ofke = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "hiddet_bicagi");
				Minyon m = minyon(sv, 2);
				double[] vurus = new double[6];
				for (int i = 0; i < 6; i++) {
					double can = m.getHealth();
					EsyaPasifleri.isabetEtkileri(p, m, true);
					vurus[i] = can - m.getHealth();
				}
				double r[] = {vurus[0], Hasar.azalt(30, m.buyuDirenci()), st(sv).bonus("saldiriHizi") - 0.25, vurus[4], vurus[5]};
				m.discard();
				return r;
			});
			kontrol("Gazap: vuruslar +30 buyu", ofke[0], Math.abs(ofke[0] - ofke[1]) < 0.05);
			kontrol("Kaynayan Vurus: 4 yuk = %32 saldiri hizi", ofke[2], Math.abs(ofke[2] - 0.32) < 1e-6);
			kontrol("Hayalet Vurus: 6. vurus Gazap'i iki kez uygular", ofke[4], Math.abs(ofke[4] - 2 * ofke[3]) < 0.05);

			// --- Yankı (Yankı Asası): ana hedef 75+%5 YG hemen, artan 3 yük ×%20 0,25 sn arayla; iki yan hedefe 75+%5 YG küreyle
			// 0,528 sn sonra (wiki Luden's Echo); 12 sn bekleme ---
			double[] yanki0 = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "yanki_asasi");
				Minyon a = minyon(sv, 2), b = minyon(sv, 3), d = minyon(sv, 4);
				double ca = a.getHealth(), cb = b.getHealth(), cd = d.getHealth();
				Hasar.yetenek(p, a, 100, Hasar.Tur.BUYU);
				double tek = 75 + 0.05 * st(sv).ap();
				return new double[] {a.getId(), b.getId(), d.getId(), ca, cb, cd, ca - a.getHealth(), cb - b.getHealth(),
						Hasar.azalt(100, a.buyuDirenci()) + Hasar.azalt(tek, a.buyuDirenci()), tek};
			});
			c.waitTicks(6);
			double yanYolda = s.computeOnServer(sv -> yanki0[4] - ((Minyon) sv.overworld().getEntity((int) yanki0[1])).getHealth());
			c.waitTicks(20);
			double[] yanki = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Minyon a = (Minyon) sv.overworld().getEntity((int) yanki0[0]), b = (Minyon) sv.overworld().getEntity((int) yanki0[1]),
						d = (Minyon) sv.overworld().getEntity((int) yanki0[2]);
				double tek = yanki0[9];
				double ya = yanki0[3] - a.getHealth(), yb = yanki0[4] - b.getHealth(), yd = yanki0[5] - d.getHealth();
				double beklenenA = Hasar.azalt(100, a.buyuDirenci()) + Hasar.azalt(tek * 1.6, a.buyuDirenci());
				double cb2 = b.getHealth();
				Hasar.yetenek(p, b, 100, Hasar.Tur.BUYU);
				double ikinci = cb2 - b.getHealth();
				double r[] = {ya, beklenenA, yb, yd, Hasar.azalt(tek, b.buyuDirenci()), ikinci, Hasar.azalt(100, b.buyuDirenci())};
				a.discard();
				b.discard();
				d.discard();
				return r;
			});
			kontrol("Yanki: ilk anda ana hedefe yalniz 100 + 75(+%5 YG), yan hedefe 0", yanki0[6],
					Math.abs(yanki0[6] - yanki0[8]) < 0.05 && yanki0[7] < 0.01);
			kontrol("Yanki: yan hedef kuresi 0,3 sn'de henuz varmadi", yanYolda, yanYolda < 0.01);
			kontrol("Yanki: ana hedef toplam 100 + 75(+%5 YG) x1.6 (artan yukler 0,25 sn arayla)", yanki[0], Math.abs(yanki[0] - yanki[1]) < 0.05);
			kontrol("Yanki: iki yan hedefe 75(+%5 YG) (0,528 sn sonra)", yanki[2], Math.abs(yanki[2] - yanki[4]) < 0.05 && Math.abs(yanki[3] - yanki[4]) < 0.05);
			kontrol("Yanki: hemen ikinci yetenekte yanki yok", yanki[5], Math.abs(yanki[5] - yanki[6]) < 0.05);

			// --- Azap (Azap Maskesi): 3 sn'de 6 tik × en yüksek canın %1'i büyü ---
			double[] azap = s.computeOnServer(sv -> {
				kur(sv, "azap_maskesi");
				Minyon m = minyon(sv, 2);
				m.setNoAi(true);
				Hasar.yetenek(oyuncu(sv), m, 1, Hasar.Tur.BUYU);
				return new double[] {m.getId(), m.getHealth(), Hasar.azalt(0.01 * m.getMaxHealth(), m.buyuDirenci()) * 6};
			});
			c.waitTicks(80);
			double azapHasar = s.computeOnServer(sv -> {
				Minyon m = (Minyon) sv.overworld().getEntity((int) azap[0]);
				double h = azap[1] - m.getHealth();
				m.discard();
				return h;
			});
			kontrol("Azap: 3 sn'de 6 x %1 en yuksek can", azapHasar, Math.abs(azapHasar - azap[2]) < 0.1);

			// --- Izdırap: şampiyonla 3+ sn savaşta %6 fazla; Kor Çiçeği: %40 altına büyü ×1.2 ---
			double[] carpan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Minyon m = minyon(sv, 2);
				EsyaPasifleri.Durum d = EsyaPasifleri.durum(p);
				long simdi = p.level().getGameTime();
				d.sonSampiyonSavasi = simdi;
				d.savasBaslangic = simdi - 100;
				double izdirap = EsyaPasifleri.cikisCarpani(p, m, Hasar.Tur.BUYU);
				d.sonSampiyonSavasi = -100000;
				kur(sv, "kor_cicegi");
				double yuksek = EsyaPasifleri.cikisCarpani(p, m, Hasar.Tur.BUYU);
				m.setHealth(m.getMaxHealth() * 0.3F);
				double dusuk = EsyaPasifleri.cikisCarpani(p, m, Hasar.Tur.BUYU);
				double fiz = EsyaPasifleri.cikisCarpani(p, m, Hasar.Tur.FIZIKSEL);
				m.discard();
				return new double[] {izdirap, yuksek, dusuk, fiz};
			});
			kontrol("Izdirap: savasta %6 fazla hasar", carpan[0], Math.abs(carpan[0] - 1.06) < 1e-6);
			kontrol("Kor Cicegi: %40 altinda buyu x1.2, ustunde/fizikselde 1", carpan[2],
					Math.abs(carpan[2] - 1.2) < 1e-6 && carpan[1] == 1 && carpan[3] == 1);

			// --- Sahte kırmızı şampiyon: Delici Asa %40 büyü delme, Oyma %30 zırh azaltma, Işık Kalkanı Vuruşu, 3 vuruşta yavaşlatma ---
			double[] samp = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				FakePlayer f = sahte(sv);
				Statlar fs = AbilityManager.durum(f).statlar;
				kur(sv);
				double once = Hasar.sonMiktar(p, f, 100, Hasar.Tur.BUYU);
				kur(sv, "delici_asa");
				double sonra = Hasar.sonMiktar(p, f, 100, Hasar.Tur.BUYU);
				double beklenen = Hasar.azalt(100, fs.buyuDirenci() * 0.6) / Hasar.azalt(100, fs.buyuDirenci());
				kur(sv, "kara_satir");
				double zirh0 = fs.zirh();
				for (int i = 0; i < 6; i++) EsyaPasifleri.hasarVerildi(p, f, 10, Hasar.Tur.FIZIKSEL, true, false);
				double zirh1 = fs.zirh();
				double cosku = st(sv).bonus("hareketDuz");
				kur(sv, "safak_baltasi");
				EsyaPasifleri.kritikZar = () -> 0.99;
				p.setHealth(p.getMaxHealth() - 200);
				float can0 = p.getHealth();
				double k1 = EsyaPasifleri.saldiriCarpani(p, st(sv), f);
				double iyilesen = p.getHealth() - can0;
				double k2 = EsyaPasifleri.saldiriCarpani(p, st(sv), f);
				double beklenenIy = 0.45 * st(sv).temelAd() + 0.04 * 200;
				// Aşırı iyileşme: tam candayken bir sonraki hedefe Işık Vuruşu → iyileşmenin tamamı 8 sn bonus can
				p.setHealth(p.getMaxHealth());
				double canAzami0 = p.getMaxHealth();
				var isikKukla = com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), p.position().add(2, 0, 2), 180,
						com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI, false);
				double canBonus0 = st(sv).bonus("can");
				EsyaPasifleri.saldiriCarpani(p, st(sv), isikKukla);
				double asiriBonus = st(sv).bonus("can") - canBonus0;
				double asiriBeklenen = 0.45 * st(sv).temelAd();
				double canAzami1 = p.getMaxHealth();
				isikKukla.discard();
				st(sv).geciciKaldir("isik_asiri"); // sonraki ölçümlerin bonus canına karışmasın
				com.kuzencraft.sampiyonlar.stat.StatMotoru.uygula(p, st(sv));
				kur(sv, "sis_kilici");
				double hiz0 = f.getAttributeValue(Attributes.MOVEMENT_SPEED);
				for (int i = 0; i < 3; i++) EsyaPasifleri.isabetEtkileri(p, f, true);
				double hiz1 = f.getAttributeValue(Attributes.MOVEMENT_SPEED);
				AbilityManager.sampiyonSec(f, null);
				kadroya(f, null);
				return new double[] {sonra / once, beklenen, zirh1 / zirh0, cosku, k1, k2, iyilesen, beklenenIy, hiz1 / hiz0,
						asiriBonus, asiriBeklenen, canAzami1 - canAzami0};
			});
			kontrol("Delici Asa: %40 buyu delme", samp[0], Math.abs(samp[0] - samp[1]) < 1e-4);
			kontrol("Oyma: 5 yukte %30 zirh azaltma", samp[2], Math.abs(samp[2] - 0.7) < 1e-4);
			kontrol("Cosku: fiziksel hasarla +10 hareket (uzak menzil)", samp[3], Math.abs(samp[3] - 10) < 0.01);
			kontrol("Isik Kalkani Vurusu: sampiyona zorunlu %160 kritik, sonra bekleme", samp[4], Math.abs(samp[4] - 1.6) < 1e-6 && samp[5] == 1);
			kontrol("Isik Kalkani Vurusu: %45 temel SG + eksik canin %4'u iyilesme", samp[6], Math.abs(samp[6] - samp[7]) < 0.05);
			kontrol("Pencheleyen Golgeler: 3. vurus %30 yavaslatir", samp[8], Math.abs(samp[8] - 0.7) < 0.02);
			kontrol("Isik Kalkani: tam candayken iyilesme 8 sn bonus can olur (azami can artar)", samp[9],
					Math.abs(samp[9] - samp[10]) < 0.05 && Math.abs(samp[11] - samp[10]) < 0.5);

			// --- Dikenler (Diken Zırh): vuran minyona 20 + bonus zırhın %10'u büyü ---
			double[] diken = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "diken_zirh");
				Minyon m = minyon(sv, 2);
				double can = m.getHealth();
				Hasar.birimden(m, p, 30, false);
				double r[] = {can - m.getHealth(), Hasar.azalt(20 + 0.1 * st(sv).bonusZirh(), m.buyuDirenci())};
				m.discard();
				return r;
			});
			kontrol("Dikenler: 20 + %10 bonus zirh buyu hasari", diken[0], Math.abs(diken[0] - diken[1]) < 0.05);

			// --- Sağlam Kaya (Bekçi Zırhı): normal vuruş 15 azalır, en fazla %20 ---
			double[] kaya = s.computeOnServer(sv -> {
				kur(sv, "bekci_zirhi");
				return new double[] {EsyaPasifleri.gelenVurus(oyuncu(sv), 100), EsyaPasifleri.gelenVurus(oyuncu(sv), 50)};
			});
			kontrol("Saglam Kaya: 100 -> 85, 50 -> 40", kaya[0], Math.abs(kaya[0] - 85) < 1e-6 && Math.abs(kaya[1] - 40) < 1e-6);

			// --- Hayat Çizgisi (Kalkanlı Yay): %30'un altına inecekken 320 kalkan (uzak, seviye 1), 90 sn bekleme ---
			double[] hayat = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "kalkanli_yay");
				p.setHealth(p.getMaxHealth() * 0.35F);
				EsyaPasifleri.hayatCizgisi(p, p.getMaxHealth() * 0.1);
				double k1 = Destek.kalkanKalan(p, "hayatCizgisi");
				EsyaPasifleri.hayatCizgisi(p, p.getMaxHealth() * 0.1);
				double k2 = Destek.kalkanKalan(p, "hayatCizgisi");
				return new double[] {k1, k2};
			});
			kontrol("Hayat Cizgisi: 320 kalkan, beklemede ikincisi yok", hayat[0], Math.abs(hayat[0] - 320) < 0.5 && Math.abs(hayat[1] - 320) < 0.5);

			// --- Büyü Kalkanı (Rünik Kalkan): 15 sn büyü hasarı yoksa en yüksek canın %15'i, yalnız büyüyü emer ---
			s.runOnServer(sv -> {
				kur(sv, "runik_kalkan");
				EsyaPasifleri.durum(oyuncu(sv)).sonBuyuHasari = oyuncu(sv).level().getGameTime() - 15 * 20;
			});
			c.waitTicks(2);
			double[] runik = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				double k = EsyaPasifleri.durum(p).buyuKalkani;
				double kalan = EsyaPasifleri.buyuKalkaniEmer(p, 100);
				return new double[] {k, p.getMaxHealth() * 0.15, kalan, EsyaPasifleri.durum(p).buyuKalkani};
			});
			kontrol("Buyu Kalkani: en yuksek canin %15'i", runik[0], Math.abs(runik[0] - runik[1]) < 0.5);
			kontrol("Buyu Kalkani: 100 buyu hasarini emdi", runik[2], runik[2] == 0 && Math.abs(runik[3] - (runik[0] - 100)) < 0.01);

			// --- Kan Kalkanı (Kan İçen): can doluyken can çalma kalkana döner ---
			double[] kan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "kan_icen");
				p.setHealth(p.getMaxHealth());
				Minyon m = minyon(sv, 2);
				float kayip = Hasar.ver(p, m, 200, Hasar.Tur.FIZIKSEL, true);
				m.discard();
				return new double[] {Destek.kalkanKalan(p, "icor"), Math.min(165, kayip * 0.15)};
			});
			kontrol("Kan Kalkani: asan %15 can calma kalkan oldu", kan[0], kan[1] > 1 && Math.abs(kan[0] - kan[1]) < 0.05);

			// --- Mana Akışı + Huşu (Mana Kılıcı): yükle +3 mana (minyon); SG = %2 en yüksek mana ---
			s.runOnServer(sv -> {
				kur(sv, "mana_kilici");
				EsyaPasifleri.durum(oyuncu(sv)).manaYuk = 4;
				Minyon m = minyon(sv, 2);
				Hasar.yetenek(oyuncu(sv), m, 10, Hasar.Tur.BUYU);
				m.discard();
			});
			c.waitTicks(12);
			double[] mana = s.computeOnServer(sv -> {
				Statlar st = st(sv);
				return new double[] {EsyaPasifleri.durum(oyuncu(sv)).gozyasiMana, EsyaPasifleri.durum(oyuncu(sv)).manaYuk,
						st.ad() - st.temelAd() - 35, 0.02 * st.maxMana()};
			});
			kontrol("Mana Akisi: bir yukle +3 en yuksek mana", mana[0], Math.abs(mana[0] - 3) < 1e-6 && mana[1] == 3);
			kontrol("Husu: en yuksek mananin %2'si SG", mana[2], Math.abs(mana[2] - mana[3]) < 0.01);

			// --- Dönüşüm: Mana Akışı 360'a dolunca Mana Kılıcı / Melek Asası uyanır (wiki Muramana / Seraph's Embrace V26.01) ---
			s.runOnServer(sv -> {
				EsyaPasifleri.durum(oyuncu(sv)).gozyasiMana = 360;
				kur(sv, "mana_kilici");
			});
			c.waitTicks(3);
			double[] muramana = s.computeOnServer(sv -> new double[] {"uyanmis_mana_kilici".equals(ist(sv).esyalar.get(0)) ? 1 : 0,
					st(sv).bonus("mana")});
			kontrol("Mana Kilici 360 manada Uyanmis Mana Kilici'na donustu (+1000 mana)", muramana[1],
					muramana[0] == 1 && Math.abs(muramana[1] - 1000) < 0.01);
			s.runOnServer(sv -> {
				EsyaPasifleri.durum(oyuncu(sv)).gozyasiMana = 360;
				kur(sv, "melek_asasi");
			});
			c.waitTicks(12);
			double[] serafin = s.computeOnServer(sv -> new double[] {"uyanmis_melek_asasi".equals(ist(sv).esyalar.get(0)) ? 1 : 0,
					st(sv).ap(), 70 + 0.02 * st(sv).bonus("mana")});
			kontrol("Melek Asasi donustu; Husu bonus mananin %2'si YG (70 + 20)", serafin[1],
					serafin[0] == 1 && Math.abs(serafin[1] - serafin[2]) < 0.01 && Math.abs(serafin[1] - 90) < 0.01);
			String reddedildi = s.computeOnServer(sv -> String.valueOf(Dukkan.satinAl(oyuncu(sv), "uyanmis_melek_asasi")));
			kontrol("donusum esyasi dukkanda satin alinmaz", 0, !"null".equals(reddedildi));

			// --- Serafin Hayat Çizgisi: en yüksek mananın %18'i kalkan ---
			double[] serafinKalkan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				EsyaPasifleri.durum(p).hayatHazir = 0;
				p.setHealth(p.getMaxHealth() * 0.35F);
				double once = Destek.kalkanKalan(p, "hayatCizgisi"); // önceki testin kalkanı sürüyor olabilir
				EsyaPasifleri.hayatCizgisi(p, p.getMaxHealth() + once);
				return new double[] {Destek.kalkanKalan(p, "hayatCizgisi") - once, 0.18 * st(sv).maxMana()};
			});
			kontrol("Serafin Hayat Cizgisi: en yuksek mananin %18'i", serafinKalkan[0], serafinKalkan[0] > 1
					&& Math.abs(serafinKalkan[0] - serafinKalkan[1]) < 0.5);

			// --- Şok (Uyanmış Mana Kılıcı): şampiyona yetenek hasarı + mana %, aynı hedefe 6.5 sn'de bir; vuruşta %1.2 ---
			double[] sok = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "uyanmis_mana_kilici");
				com.kuzencraft.sampiyonlar.champion.Kukla k = com.kuzencraft.sampiyonlar.champion.Kukla.oyuncuyaKoy(p, false, 3);
				float h0 = k.getHealth();
				Hasar.yetenek(p, k, 10, Hasar.Tur.BUYU);
				float h1 = k.getHealth();
				Hasar.yetenek(p, k, 10, Hasar.Tur.BUYU);
				float h2 = k.getHealth();
				EsyaPasifleri.isabetEtkileri(p, k, true);
				float h3 = k.getHealth();
				kur(sv);
				Hasar.yetenek(p, k, 10, Hasar.Tur.BUYU);
				float h4 = k.getHealth();
				EsyaPasifleri.isabetEtkileri(p, k, true);
				float h5 = k.getHealth();
				k.discard();
				return new double[] {h0 - h1, h1 - h2, h2 - h3, h3 - h4, h4 - h5};
			});
			System.out.println("[EFSANEVI] sok: " + java.util.Arrays.toString(sok));
			kontrol("Sok: yetenekte ek fiziksel hasar, 6.5 sn icinde ikincisi yok", sok[0], sok[0] > sok[3] + 0.05
					&& Math.abs(sok[1] - sok[3]) < 0.01);
			kontrol("Sok: sampiyona vurusta ek hasar (esyasiz 0)", sok[2], sok[2] > 0.05 && sok[4] < 0.01);

			// --- Pençe Eldiveni'nin Hayat Çizgisi 4.5 sn'de söner (önce eski kalkanlar bitsin) ---
			c.waitTicks(65);
			double[] sonen = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "pence_eldiveni");
				EsyaPasifleri.durum(p).hayatHazir = 0;
				p.setHealth(p.getMaxHealth() * 0.35F);
				EsyaPasifleri.hayatCizgisi(p, p.getMaxHealth() * 0.1);
				return new double[] {Destek.kalkanKalan(p, "hayatCizgisi")};
			});
			c.waitTicks(45);
			double sonenSonra = s.computeOnServer(sv -> (double) Destek.kalkanKalan(oyuncu(sv), "hayatCizgisi"));
			System.out.println("[EFSANEVI] pence kalkani: " + sonen[0] + " -> " + sonenSonra);
			kontrol("Pence Hayat Cizgisi: 4.5 sn'de soner (2.25 sn'de ~yarisi)", sonenSonra, sonen[0] > 1
					&& Math.abs(sonenSonra - sonen[0] / 2) < sonen[0] * 0.06);

			// --- Büyücü Şapkası: 130 YG × 1.3 = 169; Yakalayan Pençeler: temel SG'nin %50'si ---
			s.runOnServer(sv -> kur(sv, "buyucu_sapkasi", "pence_eldiveni"));
			c.waitTicks(12);
			double[] stat = s.computeOnServer(sv -> new double[] {st(sv).ap(), st(sv).ad() - st(sv).temelAd(), 0.5 * st(sv).temelAd()});
			kontrol("Buyucu Sapkasi: 130 YG x1.3 = 169", stat[0], Math.abs(stat[0] - 169) < 1e-6);
			kontrol("Yakalayan Penceler: temel SG'nin %50'si bonus SG", stat[1], Math.abs(stat[1] - stat[2]) < 0.01);

			// --- Yakma (Güneş Kalkanı): saniyede 20 + %1.5 bonus can, minyona ×1.5 ---
			double[] yakma = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "gunes_kalkani");
				Minyon m = minyon(sv, 2);
				m.setNoAi(true);
				EsyaPasifleri.durum(p).sonHasarOlayi = p.level().getGameTime();
				return new double[] {m.getId(), m.getHealth(), Hasar.azalt((20 + 0.015 * st(sv).bonusCan()) * 1.5, m.buyuDirenci())};
			});
			c.waitTicks(20);
			double yakmaHasar = s.computeOnServer(sv -> {
				Minyon m = (Minyon) sv.overworld().getEntity((int) yakma[0]);
				double h = yakma[1] - m.getHealth();
				m.discard();
				return h;
			});
			kontrol("Yakma: 1 sn'de (20 + %1.5 bonus can) x1.5 buyu", yakmaHasar, Math.abs(yakmaHasar - yakma[2]) < 0.05);

			// --- Yakma infazı: bir tık daha ölecek minyon ölür (1.5 tık canlı), 3 tık canlı yaşar ---
			double[] infaz = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "gunes_kalkani");
				Minyon m1 = minyon(sv, 2), m2 = minyon(sv, -2);
				m1.setHealth((float) (yakma[2] * 1.5));
				m2.setHealth((float) (yakma[2] * 3));
				EsyaPasifleri.durum(p).sonHasarOlayi = p.level().getGameTime();
				return new double[] {m1.getId(), m2.getId()};
			});
			c.waitTicks(20);
			double[] infazSonra = s.computeOnServer(sv -> {
				Minyon m1 = (Minyon) sv.overworld().getEntity((int) infaz[0]);
				Minyon m2 = (Minyon) sv.overworld().getEntity((int) infaz[1]);
				double r[] = {m1 == null || !m1.isAlive() ? 1 : 0, m2 != null && m2.isAlive() ? m2.getHealth() : -1};
				if (m1 != null) m1.discard();
				if (m2 != null) m2.discard();
				return r;
			});
			kontrol("Yakma infazi: 1.5 tik canli minyon oldu, 3 tik canli yasadi (2 tik kaldi)", infazSonra[1],
					infazSonra[0] == 1 && Math.abs(infazSonra[1] - 2 * yakma[2]) < 0.1);

			// --- Ruh Kılıcı: yetenekten sonra güçlü vuruş beklerken +%50 saldırı hızı, vuruşla biter ---
			double[] ruh = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "ruh_kilici");
				EsyaPasifleri.durum(p).buyuKiliciHazir = 0;
				double h0 = st(sv).bonus("saldiriHizi");
				EsyaPasifleri.yetenekKullanildi(p, 0);
				double h1 = st(sv).bonus("saldiriHizi");
				Minyon m = minyon(sv, 2);
				EsyaPasifleri.isabetEtkileri(p, m, true);
				double h2 = st(sv).bonus("saldiriHizi");
				m.discard();
				return new double[] {h0, h1, h2};
			});
			kontrol("Ruh Kilici: guclu vurus beklerken +%50 saldiri hizi, vurusla biter", ruh[1] - ruh[0],
					Math.abs(ruh[1] - ruh[0] - 0.5) < 1e-6 && Math.abs(ruh[2] - ruh[0]) < 1e-6);

			// --- Sebat: Akıl Sınırı %20; Cıva Çizmeleri ile çarpımsal 1 − 0.8×0.7 = %44 ---
			int[] sebat = s.computeOnServer(sv -> {
				kur(sv, "akil_siniri");
				int a = KitleKontrol.sebatli(oyuncu(sv), 100);
				kur(sv, "akil_siniri", "civa_cizmeleri");
				return new int[] {a, KitleKontrol.sebatli(oyuncu(sv), 100)};
			});
			kontrol("Sebat: %20 (100 -> 80), Civa ile %44 (100 -> 56)", sebat[1], sebat[0] == 80 && sebat[1] == 56);

			// --- Tükenmez (Acemi Yüzüğü): saniyede +1 mana ---
			long[] t0 = s.computeOnServer(sv -> {
				kur(sv, "acemi_yuzugu");
				st(sv).mana = 0;
				EsyaPasifleri.durum(oyuncu(sv)).sonSampiyonaHasar = -100000; // sahte şampiyona hasar: 5 sn'lik 2 mana bitsin
				return new long[] {oyuncu(sv).level().getGameTime(), oyuncu(sv).tickCount};
			});
			c.waitTicks(40);
			// Ölçüm penceresindeki tik sayısı tam bilinsin: Tükenmez oyun zamanının her 20. tikinde, kendi yenilenme 10 tikte bir
			double[] tuk = s.computeOnServer(sv -> {
				long g1 = oyuncu(sv).level().getGameTime(), k1 = oyuncu(sv).tickCount;
				long tukenmez = g1 / 20 - t0[0] / 20, yenilenme = k1 / 10 - t0[1] / 10;
				return new double[] {st(sv).mana, tukenmez + yenilenme * st(sv).manaYenileme() / 10, tukenmez};
			});
			kontrol("Tukenmez: 2 sn'de +2 mana (+ kendi yenilenmesi)", tuk[0], Math.abs(tuk[0] - tuk[1]) < 0.01);

			// --- Etkin eşyalar (gerçek 1 tuşuyla): Kum Saati durağanlığı; Demir Madalyon kalkanı ---
			s.runOnServer(sv -> {
				kur(sv, "kum_saati", "demir_madalyon");
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			});
			s.runCommand("tp @p 25.5 -60 25.5");
			c.waitTicks(15);
			c.getInput().pressKey(o -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.ESYA_TUSLARI[0]);
			c.waitTicks(2);
			double[] zaman = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Minyon m = minyon(sv, 2);
				float can = p.getHealth();
				float h = Hasar.birimden(m, p, 100, false);
				m.discard();
				String ikinci = Dukkan.kullan(p, 0);
				return new double[] {EsyaPasifleri.durgunMu(p) ? 1 : 0, KitleKontrol.sersemMi(p) ? 1 : 0, h, can - p.getHealth(), ikinci != null ? 1 : 0};
			});
			kontrol("Kum Saati: duragan, sersem kilidi, hasar 0, bekleme", zaman[2],
					zaman[0] == 1 && zaman[1] == 1 && zaman[2] == 0 && zaman[3] == 0 && zaman[4] == 1);
			c.takeScreenshot("efsanevi-kum-saati");
			c.waitTicks(12); // envanter paketi yarım saniyede bir
			int[] hud = c.computeOnClient(mc -> {
				var d = com.kuzencraft.sampiyonlar.client.EsyaHud.durum;
				return new int[] {d.beklemeler().isEmpty() ? -1 : d.beklemeler().get(0), d.toplamBeklemeler().isEmpty() ? -1 : d.toplamBeklemeler().get(0)};
			});
			kontrol("HUD: Kum Saati beklemesi istemciye geldi (toplam 120 sn)", hud[0], hud[0] > 2000 && hud[0] < 2400 && hud[1] == 2400);
			c.waitTicks(55);
			boolean bitti = s.computeOnServer(sv -> !EsyaPasifleri.durgunMu(oyuncu(sv)));
			kontrol("Kum Saati: 2.5 sn sonra biter", bitti ? 1 : 0, bitti);
			c.getInput().pressKey(o -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.ESYA_TUSLARI[1]);
			c.waitTicks(2);
			double madalyon = s.computeOnServer(sv -> (double) Destek.kalkanKalan(oyuncu(sv), "madalyon"));
			kontrol("Demir Madalyon: seviye 1'de 290 kalkan", madalyon, Math.abs(madalyon - 290) < 0.5);

			// --- Kurtuluş Feneri ölüyken kullanılır; Kehanet Kalkanı ölüyken kullanılmaz ---
			int[] olu = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				kur(sv, "kurtulus_feneri", "kehanet_kalkani");
				p.setXRot(60);
				Mac.Istatistik x = ist(sv);
				x.oluSure = 200;
				boolean oluMu = Mac.oluMu(p);
				String h1 = Dukkan.kullan(p, 0); // maçta harita açılır: bekleme nokta tıklanınca başlar
				int tiksiz = EsyaPasifleri.aktifBekleme(p, "kurtulus_feneri");
				var hp = com.kuzencraft.sampiyonlar.network.HaritaHedefPayload.ESYA;
				com.kuzencraft.sampiyonlar.champion.HaritaHedefi.secildi(p, new com.kuzencraft.sampiyonlar.network.HaritaHedefPayload(
						hp, 0, true, 0, (float) p.getX() + 5, (float) p.getZ(), 0, 0));
				String h2 = Dukkan.kullan(p, 1);
				x.oluSure = 0;
				return new int[] {oluMu ? 1 : 0, h1 == null && tiksiz == 0 ? 1 : 0, EsyaPasifleri.aktifBekleme(p, "kurtulus_feneri"),
						h2 == null ? 1 : 0, EsyaPasifleri.aktifBekleme(p, "kehanet_kalkani")};
			});
			kontrol("Kurtulus: oluyken kullanildi (bekleme 90 sn), Kehanet Kalkani kullanilmadi", olu[2],
					olu[0] == 1 && olu[1] == 1 && olu[2] == 1800 && olu[3] == 1 && olu[4] == 0);

			c.waitTicks(3);
			c.runOnClient(mc -> mc.gui.setScreen(null)); // Kurtuluş'un açtığı harita (gerçek tık: EvrenselHedefTest)

			// --- Görüntü: dükkanın efsanevi sekmesi ve tarif ağacı ---
			s.runCommand("tp @p 0.5 -60 0.5 -45 0");
			s.runOnServer(sv -> {
				kur(sv, "kavisli_yay", "vampir_asasi", "cizme");
				ist(sv).altin = 2400;
			});
			c.waitTicks(15);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.getInput().pressKey(o -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.DUKKAN_TUSU);
			c.waitTicks(5);
			c.runOnClient(mc -> {
				com.kuzencraft.sampiyonlar.client.DukkanEkrani.varsayilan();
				com.kuzencraft.sampiyonlar.client.DukkanEkrani.sekmeSec(mc, com.kuzencraft.sampiyonlar.client.DukkanEkrani.TUM);
			});
			c.waitTicks(3);
			// Sis Kılıcı'nın üstüne gel (ipucu)
			int[] konum = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.konum(mc, "sis_kilici"));
			c.waitTicks(2);
			kontrol("efsanevi sekmesinde Sis Kilici var", konum[0], konum[0] >= 0);
			if (konum[0] >= 0) {
				c.getInput().setCursorPos(konum[0], konum[1]);
				c.waitTicks(3);
			}
			c.takeScreenshot("dukkan-efsanevi");
			// --- Gerçek fare tıklamasıyla: sol tık kilitler, "Satın al" düğmesi alır (vampir + kavisli varken 1600) ---
			int altinSol = s.computeOnServer(sv -> ist(sv).altin);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(8);
			int solTikHarcama = altinSol - s.computeOnServer(sv -> ist(sv).altin);
			kontrol("tek sol tik satin almaz (altin degismedi)", solTikHarcama, solTikHarcama == 0);
			// Çift tık artık satın alır (LoL); DukkanTest ölçer
			// Her iki sekmede de listedeki bütün eşyalara gerçek fare sol tıkı (her eşyaya bir kez; aynı eşyaya iki tık çift tık
			// sayılır ve alır): hiçbiri satın alınmamalı (kullanıcı: "simgeye sol tıklayınca satın alıyor"). Altın bol olsun.
			s.runOnServer(sv -> ist(sv).altin = 20000);
			c.waitTicks(5);
			StringBuilder alinanlar = new StringBuilder();
			int denenen = 0;
			for (int sek = 0; sek < 2; sek++) {
				final int sk = sek;
				c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.sekmeSec(mc, sk));
				c.waitTicks(3);
				java.util.Set<String> idler = new java.util.LinkedHashSet<>(c.computeOnClient(com.kuzencraft.sampiyonlar.client.DukkanEkrani::listeIdleri));
				for (String id : idler) {
					int[] k = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.konum(mc, id));
					if (k[0] < 0) continue;
					int once = s.computeOnServer(sv -> ist(sv).altin);
					c.getInput().setCursorPos(k[0], k[1]);
					c.waitTicks(1);
					c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
					c.waitTicks(3);
					int fark = once - s.computeOnServer(sv -> ist(sv).altin);
					denenen++;
					if (fark != 0) alinanlar.append(id).append('(').append(fark).append(") ");
				}
			}
			kontrol("listedeki " + denenen + " esyanin hicbiri sol tikla alinmadi", alinanlar.length() == 0 ? 0 : 1,
					alinanlar.length() == 0);
			if (alinanlar.length() > 0) System.out.println("[EFSANEVI] sol tikla alinanlar: " + alinanlar);
			c.runOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.sekmeSec(mc, com.kuzencraft.sampiyonlar.client.DukkanEkrani.TUM));
			c.waitTicks(3);
			int[] konum2 = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.konum(mc, "sis_kilici"));
			c.waitTicks(2);
			c.getInput().setCursorPos(konum2[0], konum2[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(3);
			String kilit = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.secili(mc));
			kontrol("sol tik: Sis Kilici sag panelde secildi", kilit.length(), "sis_kilici".equals(kilit));
			int[] dugme = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.alDugmesi(mc));
			int altin0 = s.computeOnServer(sv -> ist(sv).altin);
			c.getInput().setCursorPos(dugme[0], dugme[1]);
			c.waitTicks(2);
			c.takeScreenshot("dukkan-kilitli-tarif");
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(10);
			int[] tik = s.computeOnServer(sv -> new int[] {altin0 - ist(sv).altin, ist(sv).esyalar.indexOf("sis_kilici")});
			kontrol("Satin al dugmesi: Sis Kilici 1600 altina alindi (parcalar tuketildi)", tik[0], tik[0] == 1600 && tik[1] >= 0);
			// Sağ tıkla doğrudan al: Uzun Kılıç 350
			int[] kilic = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.konum(mc, "uzun_kilic"));
			c.waitTicks(2);
			int altin1 = s.computeOnServer(sv -> ist(sv).altin);
			c.getInput().setCursorPos(kilic[0], kilic[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
			c.waitTicks(14); // sağ tık satın alması sağ çift tık süresi (300 ms) kadar bekler
			int sagTik = s.computeOnServer(sv -> altin1 - ist(sv).altin);
			kontrol("sag tik: Uzun Kilic 350 altina alindi", sagTik, sagTik == 350);
			// Altın yetmezse ekranda sebep yazar
			s.runOnServer(sv -> ist(sv).altin = 10);
			c.waitTicks(15);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
			c.waitTicks(12);
			String mesaj = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.sonMesaj());
			String yetersiz = c.computeOnClient(mc -> net.minecraft.client.resources.language.I18n.get("sampiyonlar.dukkan.yetersiz_altin", 0, 0));
			kontrol("yetersiz altinda ekranda sebep yaziyor", mesaj.length(), mesaj.startsWith(yetersiz.substring(0, yetersiz.indexOf('('))));
			c.takeScreenshot("dukkan-temel");
			// Üst eşyalar: Uzun Kılıç'ın dönüştüğü eşyalar panelin "Şuna dönüşür" satırında (sığmayanlar tekerlekle; DukkanTest)
			int[] ust = c.computeOnClient(mc -> new int[] {com.kuzencraft.sampiyonlar.client.DukkanEkrani.ustEsyaSayisi("uzun_kilic"),
					com.kuzencraft.sampiyonlar.client.DukkanEkrani.panelSimgeSayisi(mc)});
			kontrol("dukkan: Uzun Kilic'in ust esyalari panelde (satir dolu)", ust[0], ust[0] > 6 && ust[1] >= 7);
			// Kendi eşyana sol tık satmaz, seçer; paneldeki üst eşyaya sol tık almaz, onu gösterir
			s.runOnServer(sv -> ist(sv).altin = 5000);
			c.waitTicks(15);
			int yuva = s.computeOnServer(sv -> ist(sv).esyalar.indexOf("uzun_kilic"));
			int[] yk = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.yuvaKonumu(mc, yuva));
			c.getInput().setCursorPos(yk[0], yk[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(10);
			boolean duruyor = s.computeOnServer(sv -> ist(sv).esyalar.contains("uzun_kilic"));
			String sec = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.secili(mc));
			kontrol("envanterde sol tik: satmadi, Uzun Kilic secildi", yuva, yuva >= 0 && duruyor && "uzun_kilic".equals(sec));
			int[] pk = new int[2];
			String ustId = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.panelSimgesi(mc, 0, pk)); // ilk üst eşya
			int altin2 = s.computeOnServer(sv -> ist(sv).altin);
			c.getInput().setCursorPos(pk[0], pk[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(10);
			int fark = s.computeOnServer(sv -> altin2 - ist(sv).altin);
			String sec2 = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.secili(mc));
			kontrol("panelde sol tik: almadi, " + ustId + " gosterildi", fark, fark == 0 && !ustId.isEmpty() && ustId.equals(sec2));
			c.takeScreenshot("dukkan-ust-esya-secildi");
			c.runOnClient(mc -> mc.gui.setScreen(null));

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			double kalan = s.computeOnServer(sv -> st(sv).bonus("kritik") + st(sv).bonus("ad"));
			kontrol("mac sonu: esya bonuslari kalkti", kalan, Math.abs(kalan) < 0.01);
			EsyaPasifleri.kritikZar = Math::random;
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Efsanevi eşya testleri başarısız: " + hatalar);
	}

	/** Eşyaları doğrudan yuvalara koy (satın alma kuralları ayrı test edildi) ve uygula. */
	private static void kur(MinecraftServer sv, String... ids) {
		Mac.Istatistik s = ist(sv);
		for (int i = 0; i < 6; i++) {
			s.esyalar.set(i, i < ids.length ? ids[i] : "");
			s.adetler[i] = i < ids.length ? 1 : 0;
		}
		Dukkan.statlariUygula(oyuncu(sv));
		Dukkan.gonder(oyuncu(sv));
	}

	/** Oyuncunun önünde kırmızı bir minyon (yerinde durur). */
	private static Minyon minyon(MinecraftServer sv, double uzaklik) {
		ServerPlayer p = oyuncu(sv);
		Minyon m = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
		m.snapTo(p.getX() + uzaklik, p.getY(), p.getZ(), 0, 0);
		m.setNoAi(true);
		return m;
	}

	/** Sahte kırmızı şampiyon (Taş Dev); dünyaya eklenmez. */
	private static FakePlayer sahte(MinecraftServer sv) {
		FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(UUID.fromString("00000000-0000-0000-0000-0000000e5a11"), "EfsaneviSahte"));
		kadroya(f, "kirmizi"); // maçta kadro dışı oyuncu karışamaz (Izleyiciler); maç sonu kadroyu siler
		AbilityManager.sampiyonSec(f, ChampionRegistry.get("tas_dev"));
		Statlar fs = AbilityManager.durum(f).statlar;
		StatMotoru.uygula(f, fs);
		f.setHealth(f.getMaxHealth());
		return f;
	}

	private static Mac.Istatistik ist(MinecraftServer sv) {
		return Mac.istatistik(oyuncu(sv));
	}
}
