package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Baglam;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.DukkanKurali;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleriBuyucu;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleriFiziksel;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Runler;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Büyücü / destek eşyaları (M5): tarif fiyatları (parçalar + birleştirme ücreti), sınır grupları (Annul, Blight, Eternity,
 * Manaflow), veren şampiyonun iyileştirme/kalkan gücü (ortak), Bozma (Yeşil Perde/Ağıt Peçesi), büyü Ağır Yarası, Ebedilik,
 * Zamansız, Kötü Alev + Kara Ateş, Kırağı Dokunuşu, Çürütücü Lanet, Uzak Atış + Odak, Kadim Isırık, Boşluk Örsü, Büyü Dansı,
 * Ölümden Hayat, Somut Mana, Şimşek, Arıt, Savaş Marşı, Ses Ötesi, Kutsama, Akıntı, Ruh Emme, Yıldız Lütfu, Buyruk/Denetim,
 * Fısıltı Halkası (Ahenk, Mana Akışı dosta, Şarkı Tacı'na dönüşüm, Uyum), İlk Işık. Hedefler antrenman kuklası.
 */
public class EsyaBuyucuTest extends TestTabani {
	/** Tarifli yeni eşyalar → Data Dragon 16.23 birleştirme ücreti (gold.base). */
	private static final Object[][] TARIFLER = {
			{"ezgi_aynasi", 50}, {"unutus_kuresi", 400}, {"yesil_perde", 400}, {"cag_katalizoru", 200}, {"agit_pecesi", 200},
			{"kara_mesale", 700}, {"ayaz_asasi", 450}, {"lanetli_tomar", 400}, {"kan_laneti", 750}, {"roket_kusagi", 350},
			{"ufuk_mercegi", 600}, {"yilan_disi", 500}, {"bosluk_orsu", 950}, {"cag_asasi", 450}, {"kozmik_itki", 450},
			{"mezar_cicegi", 200}, {"somutlastirici", 750}, {"kivilcim_kilici", 600}, {"fisilti_halkasi", 850}, {"kutsal_buhurdan", 700},
			{"safak_cekirdegi", 450}, {"ruh_yankisi", 500}, {"hukumdar_fermani", 700}, {"arindirici_lutuf", 900}, {"ay_tasi", 500},
			{"savas_marsi", 400}, {"akan_su_asasi", 800}};

	public EsyaBuyucuTest() {
		bicim = "%.3f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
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
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif")); // manalı, uzak menzilli
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			disari();

			tarifler();
			sinirGruplari();
			vereninGucu();
			bozma();
			agirYaraVeLanet();
			ebedilik();
			zamansiz();
			kotuAlev();
			ayazVeDans();
			uzakAtis();
			isirikVeBosluk();
			olumdenHayat();
			somutMana();
			simsek();
			arit();
			savasMarsiVeRoket();
			kutsamaVeAkinti();
			ruhEmme();
			yildizLutfu();
			buyruk();
			fisiltiHalkasi();

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			double kalan = s.computeOnServer(sv -> st(sv).bonus("ap") + st(sv).bonus("iyilestirmeGucu"));
			kontrol("mac sonu: esya bonuslari kalkti", kalan, Math.abs(kalan) < 0.01);
			temizle();
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Büyücü/destek eşya testleri başarısız: " + hatalar);
	}

	/** Fıskiye dışı, güneye bakar (iyileştirme/alışveriş ölçümleri fıskiyeden etkilenmesin). */
	private void disari() {
		s.runCommand("tp @p 25.5 -60 25.5 0 10");
		c.waitTicks(3);
	}

	// --- Tarif ve sınır grupları ---------------------------------------------------------------------------------------

	private void tarifler() {
		for (Object[] t : TARIFLER) {
			String id = (String) t[0];
			int[] r = s.computeOnServer(sv -> {
				JsonObject e = LolVeri.esya(id);
				int parca = 0;
				List<String> sahip = new ArrayList<>(Arrays.asList("", "", "", "", "", ""));
				int i = 0;
				for (JsonElement p : e.getAsJsonArray("parcalar")) {
					parca += LolVeri.esya(p.getAsString()).get("altin").getAsInt();
					sahip.set(i++, p.getAsString());
				}
				return new int[] {e.get("altin").getAsInt(), parca, Dukkan.fiyat(id, sahip), Dukkan.fiyat(id, List.of("", "", "", "", "", ""))};
			});
			int ucret = (int) t[1];
			kontrol("tarif " + id + ": fiyat = parcalar " + r[1] + " + birlestirme " + ucret, r[0],
					r[0] == r[1] + ucret && r[2] == ucret && r[3] == r[0]);
		}
	}

	private void sinirGruplari() {
		String[] r = s.computeOnServer(sv -> new String[] {
				DukkanKurali.engel("gece_kilici", bir("yesil_perde"), null, "", false),
				DukkanKurali.engel("agit_pecesi", bir("yesil_perde"), null, "", false),
				DukkanKurali.engel("mezar_cicegi", bir("kan_laneti"), null, "", false),
				DukkanKurali.engel("cag_asasi", bir("cag_katalizoru"), null, "", false),
				DukkanKurali.engel("cag_katalizoru", bir("cag_asasi"), null, "", false),
				DukkanKurali.engel("fisilti_halkasi", bir("gozyasi"), null, "", false),
				DukkanKurali.engel("fisilti_halkasi", bir("melek_asasi"), null, "", false),
				DukkanKurali.engel("sarki_taci", bir(""), null, "", false)});
		kontrol("sinir: Yesil Perde varken Gece Kilici alinmaz (Annul)", 0, r[0] != null && r[0].contains("sinir_grubu"));
		kontrol("sinir: Yesil Perde -> Agit Pecesi alinir (tarifte tuketilir)", 0, r[1] == null);
		kontrol("sinir: Kan Laneti varken Mezar Cicegi alinmaz (Blight)", 0, r[2] != null && r[2].contains("sinir_grubu"));
		kontrol("sinir: Cag Katalizoru -> Cag Asasi alinir, tersi alinmaz (Eternity)", 0, r[3] == null && r[4] != null && r[4].contains("sinir_grubu"));
		kontrol("sinir: Gozyasi -> Fisilti Halkasi alinir, Melek Asasi varken alinmaz (Manaflow)", 0,
				r[5] == null && r[6] != null && r[6].contains("sinir_grubu"));
		kontrol("Sarki Taci dukkanda alinmaz (donusum)", 0, r[7] != null);
	}

	private static List<String> bir(String id) {
		return Arrays.asList(id, "", "", "", "", "");
	}

	// --- Ortak: veren şampiyonun iyileştirme ve kalkan gücü, İlk Işık ------------------------------------------------------

	private void vereninGucu() {
		temizle();
		int dost = dostKukla(0, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			LivingEntity k = kuklaVarlik(sv, dost);
			kur(sv, "safak_cekirdegi");
			Statlar st = st(sv);
			double hsp = st.bonus("iyilestirmeGucu") - st.kalici("iyilestirmeGucu", "run");
			double ap = st.kalici("ap", "ilkIsik");
			k.setHealth(k.getMaxHealth() - 400);
			Destek.iyilestir(k, 100); // bağlamsız: güç yok
			double bagSiz = k.getHealth() - (k.getMaxHealth() - 400);
			k.setHealth(k.getMaxHealth() - 400);
			double[] rc = {1};
			Baglam.icinde(p, () -> {
				rc[0] = Runler.iyilestirmeCarpani(k);
				Destek.iyilestir(k, 100);
			});
			double bagli = k.getHealth() - (k.getMaxHealth() - 400);
			kur(sv, "safak_cekirdegi", "yasak_put");
			double ap2 = st.kalici("ap", "ilkIsik");
			kur(sv);
			return new double[] {hsp, ap, bagSiz, bagli, rc[0], ap2};
		});
		kontrol("Ilk Isik: %100 bonus mana yenilemesi -> +15 YG, guc %16 + %2", r[1], Math.abs(r[1] - 15) < 0.01 && Math.abs(r[0] - 0.18) < 1e-6);
		kontrol("Ilk Isik: Yasak Put'la (%150) +22.5 YG", r[5], Math.abs(r[5] - 22.5) < 0.01);
		kontrol("veren gucu: baglamsiz iyilestirme artmaz (100)", r[2], Math.abs(r[2] - 100) < 0.5);
		kontrol("veren gucu: sampiyonun iyilestirmesi %18 artar (118)", r[3], Math.abs(r[3] - 118 * r[4]) < 0.5);
		temizle();
	}

	// --- Bozma (Yeşil Perde, Ağıt Peçesi) ------------------------------------------------------------------------------

	private void bozma() {
		double[] r1 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "yesil_perde");
			FakePlayer f = sahte(sv, "kirmizi", 0x0e5b01);
			EsyaPasifleriFiziksel.durum(p).bozmaHazir = 0;
			p.setHealth(p.getMaxHealth());
			float ilk = Hasar.yetenek(f, p, 100, Hasar.Tur.BUYU);
			long bekleme = EsyaPasifleriFiziksel.durum(p).bozmaHazir - p.level().getGameTime();
			return new double[] {ilk, bekleme};
		});
		c.waitTicks(2);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			FakePlayer f = sahte(sv, "kirmizi", 0x0e5b01);
			float ikinci = Hasar.yetenek(f, p, 100, Hasar.Tur.BUYU);
			kur(sv, "agit_pecesi");
			EsyaPasifleriFiziksel.durum(p).bozmaHazir = 0;
			float peceIlk = Hasar.yetenek(f, p, 100, Hasar.Tur.BUYU);
			long bekleme = EsyaPasifleriFiziksel.durum(p).bozmaHazir - p.level().getGameTime();
			birak(f);
			kur(sv);
			p.setHealth(p.getMaxHealth());
			return new double[] {ikinci, peceIlk, bekleme};
		});
		kontrol("Yesil Perde: ilk dusman yetenegi engellenir, 60 sn bekleme", r1[1], r1[0] == 0 && r1[1] == 1200);
		kontrol("Yesil Perde: sonraki yetenek isler", r2[0], r2[0] > 0);
		kontrol("Agit Pecesi: engeller, 40 sn bekleme", r2[2], r2[1] == 0 && r2[2] == 800);
	}

	// --- Büyü Ağır Yarası (Unutuş Küresi, Lanetli Tomar), Çürütücü Lanet (Kan Laneti) -----------------------------------

	private void agirYaraVeLanet() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			FakePlayer f = sahte(sv, "kirmizi", 0x0e5b02);
			Statlar ps = st(sv);
			EsyaPasifleri.guncelle(f, List.of("unutus_kuresi"));
			ps.geciciKaldir("agirYara");
			Hasar.yetenek(f, p, 30, Hasar.Tur.FIZIKSEL);
			double fiz = ps.bonus("iyilesmeAzaltma");
			Hasar.yetenek(f, p, 30, Hasar.Tur.BUYU);
			double buyu = ps.bonus("iyilesmeAzaltma");
			ps.geciciKaldir("agirYara");
			EsyaPasifleri.guncelle(f, List.of("lanetli_tomar"));
			Hasar.yetenek(f, p, 30, Hasar.Tur.BUYU);
			double tomar = ps.bonus("iyilesmeAzaltma");
			ps.geciciKaldir("agirYara");
			// Çürütücü Lanet: yük başına %7.5 büyü direnci azaltma, en fazla 4
			EsyaPasifleri.guncelle(f, List.of("kan_laneti"));
			ps.geciciKaldir("kanLaneti");
			Hasar.yetenek(f, p, 30, Hasar.Tur.BUYU);
			double bir = ps.bonus("buyuDirenciAzaltma");
			for (int i = 0; i < 5; i++) {
				EsyaPasifleriBuyucu.durum(f).lanetHazir = 0;
				Hasar.yetenek(f, p, 30, Hasar.Tur.BUYU);
			}
			double dort = ps.bonus("buyuDirenciAzaltma");
			int yuk = EsyaPasifleriBuyucu.lanetYuku(p);
			// İç bekleme (0.3 sn): hemen ardından ikinci isabet yük eklemez
			ps.geciciKaldir("kanLaneti");
			EsyaPasifleriBuyucu.durum(f).lanetHazir = 0;
			Hasar.yetenek(f, p, 30, Hasar.Tur.BUYU);
			int once = EsyaPasifleriBuyucu.lanetYuku(p);
			Hasar.yetenek(f, p, 30, Hasar.Tur.BUYU);
			int sonra = EsyaPasifleriBuyucu.lanetYuku(p);
			ps.geciciKaldir("kanLaneti");
			EsyaPasifleri.guncelle(f, List.of());
			birak(f);
			p.setHealth(p.getMaxHealth());
			return new double[] {fiz, buyu, tomar, bir, dort, yuk, once, sonra};
		});
		kontrol("Unutus Kuresi: fiziksel hasar Agir Yara uygulamaz, buyu %40", r[1], r[0] == 0 && Math.abs(r[1] - 0.4) < 1e-6);
		kontrol("Lanetli Tomar: buyu hasari %40 Agir Yara", r[2], Math.abs(r[2] - 0.4) < 1e-6);
		kontrol("Curutucu Lanet: 1 yuk %7.5, en fazla 4 yuk %30", r[4], Math.abs(r[3] - 0.075) < 1e-6 && Math.abs(r[4] - 0.3) < 1e-6 && r[5] == 4);
		kontrol("Curutucu Lanet: 0.3 sn ic bekleme (ayni anda ikinci yuk yok)", r[7], r[7] == r[6]);
	}

	// --- Ebedilik (Çağ Katalizörü) ve Zamansız (Çağların Asası) ----------------------------------------------------------

	private void ebedilik() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "cag_katalizoru");
			Statlar st = st(sv);
			FakePlayer f = sahte(sv, "kirmizi", 0x0e5b03);
			st.mana = 0;
			p.setHealth(p.getMaxHealth());
			Hasar.yetenek(f, p, 100, Hasar.Tur.FIZIKSEL);
			double mana = st.mana;
			birak(f);
			// Harcanan mananın %25'i iyileşme, en fazla 20
			p.setHealth(p.getMaxHealth() - 100);
			st.mana = 500;
			EsyaPasifleriBuyucu.yetenekBasliyor(p, 0);
			st.mana -= 40;
			EsyaPasifleriBuyucu.yetenekKullanildi(p, 0);
			double iyi40 = p.getHealth() - (p.getMaxHealth() - 100);
			p.setHealth(p.getMaxHealth() - 100);
			EsyaPasifleriBuyucu.yetenekBasliyor(p, 0);
			st.mana -= 200;
			EsyaPasifleriBuyucu.yetenekKullanildi(p, 0);
			double iyi200 = p.getHealth() - (p.getMaxHealth() - 100);
			double beklenen = Hasar.olcekle(p, 10);
			kur(sv);
			p.setHealth(p.getMaxHealth());
			return new double[] {mana, iyi40, iyi200, beklenen};
		});
		kontrol("Ebedilik: sampiyondan 100 hasar -> 10 mana", r[0], Math.abs(r[0] - 10) < 0.01);
		kontrol("Ebedilik: 40 mana harcayinca 10 iyilesme", r[1], Math.abs(r[1] - r[3]) < 0.05);
		kontrol("Ebedilik: en fazla 20 iyilesme (200 mana)", r[2], Math.abs(r[2] - 2 * r[3]) < 0.05);
	}

	private void zamansiz() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "cag_asasi");
			Statlar st = st(sv);
			EsyaPasifleriBuyucu.Durum d = EsyaPasifleriBuyucu.durum(p);
			double ap0 = st.bonus("ap"), can0 = st.bonus("can"), mana0 = st.bonus("mana");
			int sev0 = st.seviye, puan0 = st.puan;
			d.zamansizSonraki = p.level().getGameTime() + 2; // dakikalık yük: tick ile
			return new double[] {ap0, can0, mana0, sev0, puan0};
		});
		c.waitTicks(5);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Statlar st = st(sv);
			EsyaPasifleriBuyucu.Durum d = EsyaPasifleriBuyucu.durum(p);
			int birinci = d.zamansizYuk;
			long sonraki = d.zamansizSonraki - p.level().getGameTime();
			EsyaPasifleri.Pasif z = EsyaPasifleri.pasif(p, "zamansiz");
			for (int i = 0; i < 8; i++) EsyaPasifleriBuyucu.zamansizYukle(p, st, d, z, p.level().getGameTime());
			int sev9 = st.seviye;
			double ap9 = st.bonus("ap"), can9 = st.bonus("can"), mana9 = st.bonus("mana");
			EsyaPasifleriBuyucu.zamansizYukle(p, st, d, z, p.level().getGameTime());
			int sev10 = st.seviye, puan10 = st.puan;
			kur(sv);
			int satinca = d.zamansizYuk;
			return new double[] {birinci, sonraki, sev9, ap9, can9, mana9, sev10, puan10, satinca};
		});
		kontrol("Zamansiz: suresi gelince 1 yuk, sonraki 60 sn", r2[0], r2[0] == 1 && r2[1] > 1190 && r2[1] <= 1200);
		kontrol("Zamansiz: 9 yuk = +27 YG, +90 can, +270 mana", r2[3] - r[0],
				Math.abs(r2[3] - r[0] - 27) < 0.01 && Math.abs(r2[4] - r[1] - 90) < 0.01 && Math.abs(r2[5] - r[2] - 270) < 0.01 && r2[2] == r[3]);
		kontrol("Zamansiz: 10. yukte bir seviye (+1 puan)", r2[6], r2[6] == r[3] + 1 && r2[7] == r[4] + 1);
		kontrol("Zamansiz: satinca yuk silinir", r2[8], r2[8] == 0);
		s.runOnServer(sv -> {
			st(sv).seviye = (int) r[3];
			st(sv).puan = (int) r[4];
			StatMotoru.uygula(oyuncu(sv), st(sv));
		});
	}

	// --- Kötü Alev + Kara Ateş (Kara Meşale) --------------------------------------------------------------------------------

	private void kotuAlev() {
		temizle();
		int k = kukla(0, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "kara_mesale");
			double ap = st(sv).ap();
			Hasar.yetenek(p, kuklaVarlik(sv, k), 100, Hasar.Tur.BUYU);
			return new double[] {ap, kayip(sv, k)};
		});
		c.waitTicks(3);
		double[] orta = s.computeOnServer(sv -> new double[] {st(sv).bonus("apCarpan"), EsyaPasifleriBuyucu.yananSayisi(oyuncu(sv))});
		c.waitTicks(65);
		double[] son = s.computeOnServer(sv -> new double[] {kayip(sv, k), st(sv).bonus("apCarpan")});
		double yanma = son[0] - r[1];
		kontrol("Kotu Alev: 3 sn'de 60 (+%6 YG) buyu hasari", yanma, Math.abs(yanma - (60 + 0.06 * r[0])) < 0.5);
		kontrol("Kara Ates: yanan sampiyon basina +%4 YG, yanma bitince kalkar", orta[0], Math.abs(orta[0] - 0.04) < 1e-6 && orta[1] == 1 && Math.abs(son[1]) < 1e-6);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Kırağı Dokunuşu (Ayaz Asası), Büyü Dansı (Kozmik İtki) -----------------------------------------------------------

	private void ayazVeDans() {
		temizle();
		int k1 = kukla(0, 3), k2 = kukla(2, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "ayaz_asasi");
			Hasar.yetenek(p, kuklaVarlik(sv, k1), 30, Hasar.Tur.BUYU);
			Hasar.ver(p, kuklaVarlik(sv, k2), 30, Hasar.Tur.FIZIKSEL, true);
			double y1 = KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, k1)), y2 = KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, k2));
			kur(sv, "kozmik_itki");
			Statlar st = st(sv);
			st.geciciKaldir("buyuDansi");
			double h0 = st.bonus("hareketDuz");
			Hasar.ver(p, kuklaVarlik(sv, k2), 30, Hasar.Tur.FIZIKSEL, true);
			double fiz = st.bonus("hareketDuz") - h0;
			Hasar.yetenek(p, kuklaVarlik(sv, k2), 30, Hasar.Tur.BUYU);
			double buyu = st.bonus("hareketDuz") - h0;
			st.geciciKaldir("buyuDansi");
			kur(sv);
			return new double[] {y1, y2, fiz, buyu};
		});
		kontrol("Kiragi Dokunusu: yetenek hasari %30 yavaslatir, normal vurus yavaslatmaz", r[0], Math.abs(r[0] - 0.3) < 1e-6 && r[1] == 0);
		kontrol("Buyu Dansi: buyu hasari +20 hareket, fiziksel vermez", r[3], r[2] == 0 && Math.abs(r[3] - 20) < 0.01);
		temizle();
	}

	// --- Uzak Atış + Odak (Ufuk Merceği) ------------------------------------------------------------------------------------

	private void uzakAtis() {
		temizle();
		int uzak = kukla(0, 13), yan = kukla(4, 13), yakin = kukla(0, 4);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "ufuk_mercegi");
			EsyaPasifleriBuyucu.durum(p).odakHazir = 0;
			EsyaPasifleriBuyucu.yetenekBasliyor(p, 0);
			Hasar.yetenek(p, kuklaVarlik(sv, yakin), 100, Hasar.Tur.BUYU);
			boolean yakinIsaret = EsyaPasifleriBuyucu.isaretli(p, kuklaVarlik(sv, yakin));
			double k0 = kayip(sv, uzak);
			Hasar.yetenek(p, kuklaVarlik(sv, uzak), 100, Hasar.Tur.BUYU);
			double ilk = kayip(sv, uzak) - k0;
			boolean uzakIsaret = EsyaPasifleriBuyucu.isaretli(p, kuklaVarlik(sv, uzak));
			boolean yanIsaret = EsyaPasifleriBuyucu.isaretli(p, kuklaVarlik(sv, yan));
			boolean gorunur = EsyaPasifleriBuyucu.aciga(com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(p), kuklaVarlik(sv, uzak));
			double k1 = kayip(sv, uzak);
			Hasar.yetenek(p, kuklaVarlik(sv, uzak), 100, Hasar.Tur.BUYU);
			double ikinci = kayip(sv, uzak) - k1;
			long odak = EsyaPasifleriBuyucu.durum(p).odakHazir - p.level().getGameTime();
			kur(sv);
			return new double[] {yakinIsaret ? 1 : 0, uzakIsaret ? 1 : 0, yanIsaret ? 1 : 0, gorunur ? 1 : 0, ilk, ikinci, odak};
		});
		kontrol("Uzak Atis: 600 birimden yakin hedef isaretlenmez, uzak hedef isaretlenir ve gorunur", r[1], r[0] == 0 && r[1] == 1 && r[3] == 1);
		kontrol("Uzak Atis: isaretli hedefe %10 fazla hasar", r[5] / r[4], Math.abs(r[5] / r[4] - 1.1) < 0.01);
		kontrol("Odak: 1400 birimdeki oteki sampiyon da isaretlenir, 30 sn bekleme", r[6], r[2] == 1 && r[6] == 600);
		temizle();
	}

	// --- Kadim Isırık (Yılan Dişi), Boşluk Örsü ------------------------------------------------------------------------------

	private void isirikVeBosluk() {
		temizle();
		int k = kukla(0, 3), k2 = kukla(2, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv);
			double as0 = st(sv).bonus("saldiriHizi");
			EsyaPasifleriBuyucu.isabet(p, kuklaVarlik(sv, k), true);
			double esyasiz = kayip(sv, k);
			kur(sv, "yilan_disi");
			double as1 = st(sv).bonus("saldiriHizi") - as0;
			double ap = st(sv).ap();
			EsyaPasifleriBuyucu.isabet(p, kuklaVarlik(sv, k), true);
			double isirik = kayip(sv, k) - esyasiz;
			// Boşluk Örsü: bonus canın %2'si YG; savaşta saniyede +%2 hasar (en fazla %8), dolunca tüm can çalma (uzak %6)
			kur(sv, "bosluk_orsu");
			Statlar st = st(sv);
			double apBosluk = st.kalici("ap", "bosluk"), bonusCan = st.bonusCan();
			EsyaPasifleri.Durum ed = EsyaPasifleri.durum(p);
			long simdi = p.level().getGameTime();
			ed.sonSampiyonSavasi = -100000;
			double a0 = kayip(sv, k2);
			Hasar.yetenek(p, kuklaVarlik(sv, k2), 100, Hasar.Tur.BUYU);
			double savassiz = kayip(sv, k2) - a0;
			ed.sonSampiyonSavasi = simdi;
			ed.savasBaslangic = simdi - 40; // 2 sn
			a0 = kayip(sv, k2);
			Hasar.yetenek(p, kuklaVarlik(sv, k2), 100, Hasar.Tur.BUYU);
			double iki = kayip(sv, k2) - a0;
			ed.sonSampiyonSavasi = simdi;
			ed.savasBaslangic = simdi - 200; // 10 sn: en fazla 4
			a0 = kayip(sv, k2);
			Hasar.yetenek(p, kuklaVarlik(sv, k2), 100, Hasar.Tur.BUYU);
			double dolu = kayip(sv, k2) - a0;
			return new double[] {as1, isirik, 15 + 0.15 * ap, esyasiz, apBosluk, bonusCan, savassiz, iki, dolu};
		});
		c.waitTicks(2);
		double calma = s.computeOnServer(sv -> st(sv).bonus("tumCanCalma"));
		s.runOnServer(sv -> {
			EsyaPasifleri.durum(oyuncu(sv)).sonSampiyonSavasi = -100000;
			kur(sv);
		});
		kontrol("Yilan Disi: +%50 saldiri hizi, isabette 15 (+%15 YG) buyu", r[1], Math.abs(r[0] - 0.5) < 1e-6 && Math.abs(r[1] - r[2]) < 0.05 && r[3] == 0);
		kontrol("Bosluk Asisi: bonus canin %2'si YG", r[4], Math.abs(r[4] - 0.02 * r[5]) < 0.01 && r[4] > 6.9);
		kontrol("Bosluk Yozlasmasi: 2 sn savasta +%4, en fazla +%8", r[8] / r[6], Math.abs(r[7] / r[6] - 1.04) < 0.005 && Math.abs(r[8] / r[6] - 1.08) < 0.005);
		kontrol("Bosluk Yozlasmasi: dolunca %6 tum can calma (uzak menzil)", calma, Math.abs(calma - 0.06) < 1e-6);
		temizle();
	}

	// --- Ölümden Hayat (Mezar Çiçeği) -----------------------------------------------------------------------------------------

	private void olumdenHayat() {
		temizle();
		int rakip = kukla(0, 3), dost = dostKukla(2, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "mezar_cicegi");
			EsyaPasifleriBuyucu.durum(p).olumdenHazir = 0;
			LivingEntity d = kuklaVarlik(sv, dost);
			d.setHealth(d.getMaxHealth() - 400);
			// Pencere dışı (3 sn'den eski hasar): dalga yok
			EsyaPasifleriBuyucu.katilim(p, kuklaVarlik(sv, rakip), 80);
			long hazir0 = EsyaPasifleriBuyucu.durum(p).olumdenHazir;
			EsyaPasifleriBuyucu.katilim(p, kuklaVarlik(sv, rakip), 20);
			long bekleme = EsyaPasifleriBuyucu.durum(p).olumdenHazir - p.level().getGameTime();
			return new double[] {hazir0, bekleme, 100 + 0.2 * st(sv).ap()};
		});
		c.waitTicks(45);
		double iyi = s.computeOnServer(sv -> 400 - kayip(sv, dost));
		double ikinci = s.computeOnServer(sv -> {
			LivingEntity d = kuklaVarlik(sv, dost);
			d.setHealth(d.getMaxHealth() - 400);
			EsyaPasifleriBuyucu.katilim(oyuncu(sv), kuklaVarlik(sv, rakip), 20); // beklemede
			return 0.0;
		});
		c.waitTicks(45);
		double bekl = s.computeOnServer(sv -> 400 - kayip(sv, dost));
		kontrol("Olumden Hayat: 3 sn'den eski hasarda dalga yok", r[0], r[0] == 0);
		kontrol("Olumden Hayat: dalga dostu 100 (+%20 YG) iyilestirir (60 sn bekleme)", iyi, iyi >= r[2] - 0.5 && iyi <= r[2] * 1.2 && r[1] == 1200);
		kontrol("Olumden Hayat: beklemedeyken dalga yok", bekl + ikinci, bekl < 0.5);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Somut Mana (Somutlaştırıcı) ------------------------------------------------------------------------------------------

	private void somutMana() {
		temizle();
		int k = kukla(0, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "somutlastirici");
			Statlar st = st(sv);
			double bedel0 = StatMotoru.manaBedeli(durum(sv), 0);
			double a0 = kayip(sv, k);
			Hasar.yetenek(p, kuklaVarlik(sv, k), 100, Hasar.Tur.BUYU);
			double once = kayip(sv, k) - a0;
			String h = EsyaPasifleri.kullan(p, "somutlastirici");
			double bedel1 = StatMotoru.manaBedeli(durum(sv), 0);
			a0 = kayip(sv, k);
			Hasar.yetenek(p, kuklaVarlik(sv, k), 100, Hasar.Tur.BUYU);
			double sonra = kayip(sv, k) - a0;
			a0 = kayip(sv, k);
			Hasar.ver(p, kuklaVarlik(sv, k), 100, Hasar.Tur.BUYU, true);
			double vurus = kayip(sv, k) - a0;
			double bonusMana = st.maxMana() - st.veri.stat("mana", st.seviye);
			durum(sv).sayaclar[0] = 200;
			durum(sv).sayaclar[3] = 200;
			int bekleme = EsyaPasifleri.aktifBekleme(p, "somutlastirici");
			return new double[] {h == null ? 1 : 0, bedel1 / bedel0, sonra / once, 1.15 + 0.00005 * bonusMana, vurus / once, bekleme};
		});
		c.waitTicks(20);
		int[] sayac = s.computeOnServer(sv -> new int[] {durum(sv).sayaclar[0], durum(sv).sayaclar[3]});
		s.runOnServer(sv -> {
			durum(sv).sayaclar[0] = 0;
			durum(sv).sayaclar[3] = 0;
			kur(sv);
		});
		kontrol("Somut Mana: kullanildi, 60 sn bekleme, mana bedeli x2", r[1], r[0] == 1 && Math.abs(r[1] - 2) < 1e-6 && r[5] == 1200);
		kontrol("Somut Mana: yetenek hasari %15 (+bonus mana) artar, normal vurus artmaz", r[2], Math.abs(r[2] - r[3]) < 0.005 && Math.abs(r[4] - 1) < 0.005);
		kontrol("Somut Mana: temel yetenek beklemesi %30 hizli (20 tick'te 26), ulti degil (20)", sayac[0],
				sayac[0] >= 173 && sayac[0] <= 175 && sayac[1] == 180);
		temizle();
	}

	// --- Şimşek (Kıvılcım Kılıcı) ---------------------------------------------------------------------------------------------

	private void simsek() {
		temizle();
		disari();
		String yok = s.computeOnServer(sv -> {
			kur(sv, "kivilcim_kilici");
			return String.valueOf(EsyaPasifleri.kullan(oyuncu(sv), "kivilcim_kilici"));
		});
		int k = kukla(0, 3);
		c.waitTicks(7); // sis 5 tick'te bir hesaplanır: yeni kukla ondan önce "görülmemiş" sayılır, hedefli etkin kilitlenmez (F2)
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double hasar = LolVeri.seviyeArasi(175, 253, st(sv).seviye) + 0.3 * st(sv).ap();
			String h = EsyaPasifleri.kullan(p, "kivilcim_kilici");
			double kay = kayip(sv, k);
			double yavas = KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, k));
			String h2 = EsyaPasifleri.kullan(p, "kivilcim_kilici");
			double ad = st(sv).bonus("ad"), calma = st(sv).bonus("tumCanCalma");
			kur(sv);
			return new double[] {h == null ? 1 : 0, kay, hasar, yavas, h2 != null && h2.contains("hazir_degil") ? 1 : 0, ad, calma};
		});
		kontrol("Simsek: nisanda rakip yokken kullanilmaz", 0, yok.contains("simsek_hedef_yok"));
		kontrol("Simsek: 175-253 (+%30 YG) buyu, %25 yavaslatma", r[1], r[0] == 1 && Math.abs(r[1] - r[2]) < 0.5 && Math.abs(r[3] - 0.25) < 1e-6);
		kontrol("Simsek: 60 sn bekleme; Kivilcim Kilici 40 SG, %10 tum can calma", r[5], r[4] == 1 && r[5] >= 40 && Math.abs(r[6] - 0.1) < 1e-6);
		temizle();
	}

	// --- Arıt (Arındırıcı Lütuf) ----------------------------------------------------------------------------------------------

	private void arit() {
		temizle();
		disari();
		int dost = dostKukla(0, 3);
		c.waitTicks(3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "arindirici_lutuf");
			LivingEntity d = kuklaVarlik(sv, dost);
			KitleKontrol.sersemlet(d, 100);
			d.setHealth(d.getMaxHealth() - 400);
			double[] rc = {1};
			Baglam.icinde(p, () -> rc[0] = Runler.iyilestirmeCarpani(d));
			String h = EsyaPasifleri.kullan(p, "arindirici_lutuf");
			double iyi = d.getHealth() - (d.getMaxHealth() - 400);
			boolean sersem = KitleKontrol.sersemMi(d);
			int bekleme = EsyaPasifleri.aktifBekleme(p, "arindirici_lutuf");
			return new double[] {h == null ? 1 : 0, iyi, 100 * 1.12 * rc[0], sersem ? 1 : 0, bekleme};
		});
		temizle();
		double[] kendi = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			EsyaPasifleri.sifirla(); // bekleme sıfırlansın
			kur(sv, "arindirici_lutuf");
			KitleKontrol.kokle(p, 100);
			String h = EsyaPasifleri.kullan(p, "arindirici_lutuf");
			boolean koklu = KitleKontrol.kokluMu(p);
			kur(sv);
			return new double[] {h == null ? 1 : 0, koklu ? 1 : 0};
		});
		kontrol("Arit: nisandaki dostun sersemlemesi kalkar, 120 sn bekleme", r[3], r[0] == 1 && r[3] == 0 && r[4] == 2400);
		kontrol("Arit: dost 100 (seviye 1) x %12 guc iyilesir", r[1], Math.abs(r[1] - r[2]) < 0.5);
		kontrol("Arit: nisanda dost yoksa kendi koklemen kalkar", kendi[1], kendi[0] == 1 && kendi[1] == 0);
	}

	// --- Savaş Marşı, Ses Ötesi (Roket Kuşağı) -------------------------------------------------------------------------------

	private void savasMarsiVeRoket() {
		temizle();
		disari();
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "savas_marsi");
			double h0 = st(sv).bonus("hareket");
			String h = EsyaPasifleri.kullan(p, "savas_marsi");
			double h1 = st(sv).bonus("hareket") - h0;
			int bekleme = EsyaPasifleri.aktifBekleme(p, "savas_marsi");
			st(sv).geciciKaldir("savasMarsi");
			// Ses Ötesi: köklüyken atılamaz (bekleme başlamaz)
			kur(sv, "roket_kusagi");
			KitleKontrol.kokle(p, 40);
			String kok = EsyaPasifleri.kullan(p, "roket_kusagi");
			int kokBekleme = EsyaPasifleri.aktifBekleme(p, "roket_kusagi");
			KitleKontrol.arindir(p);
			return new double[] {h == null ? 1 : 0, h1, bekleme, kok != null && kok.contains("atilamaz") ? 1 : 0, kokBekleme};
		});
		kontrol("Savas Marsi: +%30 hareket, 75 sn bekleme", r[1], r[0] == 1 && Math.abs(r[1] - 0.3) < 1e-6 && r[2] == 1500);
		kontrol("Ses Otesi: koklu iken atilamaz, bekleme baslamaz", r[3], r[3] == 1 && r[4] == 0);
		int k = kukla(0, 9);
		c.waitTicks(3);
		double[] roket = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double z0 = p.getZ();
			String h = EsyaPasifleri.kullan(p, "roket_kusagi");
			return new double[] {h == null ? 1 : 0, z0, 135 + 0.15 * st(sv).ap()};
		});
		c.waitTicks(25);
		double[] son = s.computeOnServer(sv -> new double[] {oyuncu(sv).getZ(), kayip(sv, k)});
		s.runOnServer(sv -> kur(sv));
		// MC: varıştan sonra oyuncunun istemci ivmesi 1-2 blok daha taşır (öteki atılmalar gibi)
		kontrol("Ses Otesi: one dogru atilir (275 birim ~ 4.9 blok, +ivme)", son[0] - roket[1], roket[0] == 1 && son[0] - roket[1] > 3.5 && son[0] - roket[1] < 7.5);
		kontrol("Ses Otesi: dusman bir kez 135 (+%15 YG) buyu hasari alir", son[1], Math.abs(son[1] - roket[2]) < 0.5);
		temizle();
		disari();
	}

	// --- Kutsama (Kutsal Buhurdan), Akıntı (Akarsu Asası) ------------------------------------------------------------------

	private void kutsamaVeAkinti() {
		temizle();
		int dost = dostKukla(0, 3), rakip = kukla(2, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "kutsal_buhurdan");
			Statlar st = st(sv);
			st.geciciKaldir("kutsama");
			double as0 = st.bonus("saldiriHizi");
			p.setHealth(p.getMaxHealth() - 10);
			Baglam.icinde(p, () -> Destek.iyilestir(p, 5)); // kendine: tetiklemez
			double kendi = st.bonus("saldiriHizi") - as0;
			EsyaPasifleriBuyucu.isabet(p, kuklaVarlik(sv, rakip), true);
			double kendiIsabet = kayip(sv, rakip);
			LivingEntity d = kuklaVarlik(sv, dost);
			d.setHealth(d.getMaxHealth() - 100);
			Baglam.icinde(p, () -> Destek.iyilestir(d, 20));
			double as = st.bonus("saldiriHizi") - as0;
			EsyaPasifleriBuyucu.isabet(p, kuklaVarlik(sv, rakip), true);
			double isabet = kayip(sv, rakip) - kendiIsabet;
			st.geciciKaldir("kutsama");
			// Akıntı: dosta iyileştirme → +40 YG, +15 yetenek hızı (6 sn); kendine tetiklemez
			kur(sv, "akan_su_asasi");
			double ap0 = st.bonus("ap"), ah0 = st.bonus("yetenekHizi");
			Baglam.icinde(p, () -> Destek.iyilestir(p, 5));
			double kendiAp = st.bonus("ap") - ap0;
			Baglam.icinde(p, () -> Destek.kalkan(d, 20, 40));
			double ap = st.bonus("ap") - ap0, ah = st.bonus("yetenekHizi") - ah0;
			st.geciciKaldir("akinti");
			st.geciciKaldir("akintiAh");
			kur(sv);
			p.setHealth(p.getMaxHealth());
			return new double[] {kendi, kendiIsabet, as, isabet, kendiAp, ap, ah};
		});
		kontrol("Kutsama: kendini iyilestirmek tetiklemez", r[0], r[0] == 0 && r[1] == 0);
		kontrol("Kutsama: dostu iyilestirince +%25 saldiri hizi, isabette 20 buyu", r[3], Math.abs(r[2] - 0.25) < 1e-6 && Math.abs(r[3] - 20) < 0.05);
		kontrol("Akinti: dosta kalkan +40 YG, +15 yetenek hizi; kendine tetiklemez", r[5], r[4] == 0 && Math.abs(r[5] - 40) < 0.01 && Math.abs(r[6] - 15) < 0.01);
		temizle();
	}

	// --- Ruh Emme (Ruh Yankısı) -------------------------------------------------------------------------------------------------

	private void ruhEmme() {
		temizle();
		int dost = dostKukla(0, 3), rakip = kukla(2, 3), rakip2 = kukla(-2, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "ruh_yankisi");
			EsyaPasifleriBuyucu.Durum d = EsyaPasifleriBuyucu.durum(p);
			d.ruhYuk = 0;
			Hasar.yetenek(p, kuklaVarlik(sv, rakip), 200, Hasar.Tur.BUYU);
			double yuk = d.ruhYuk;
			LivingEntity dk = kuklaVarlik(sv, dost);
			dk.setHealth(dk.getMaxHealth() - 400);
			double[] rc = {1};
			Baglam.icinde(p, () -> {
				rc[0] = Runler.iyilestirmeCarpani(dk);
				Destek.iyilestir(dk, 10);
			});
			double iyi = dk.getHealth() - (dk.getMaxHealth() - 400);
			double sonra = d.ruhYuk;
			Hasar.yetenek(p, kuklaVarlik(sv, rakip2), 900, Hasar.Tur.BUYU);
			double sinir = d.ruhYuk;
			d.ruhYuk = 0;
			kur(sv);
			return new double[] {yuk, iyi, 10 * rc[0] + 60, sonra, sinir, 80 + 10 * (st(sv).seviye - 1)};
		});
		kontrol("Ruh Emme: sampiyona 200 hasar -> 60 yuk", r[0], Math.abs(r[0] - 60) < 0.01);
		kontrol("Ruh Emme: dostu iyilestirince yukler harcanir (+60)", r[1], Math.abs(r[1] - r[2]) < 0.5 && r[3] == 0);
		kontrol("Ruh Emme: yuk siniri 80-250 (seviyeye gore)", r[4], Math.abs(r[4] - r[5]) < 0.01);
		temizle();
	}

	// --- Yıldız Lütfu (Ay Taşı) -------------------------------------------------------------------------------------------------

	private void yildizLutfu() {
		temizle();
		int a = dostKukla(0, 3), b = dostKukla(3, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "ay_tasi");
			LivingEntity ka = kuklaVarlik(sv, a), kb = kuklaVarlik(sv, b);
			ka.setHealth(ka.getMaxHealth() - 200);
			kb.setHealth(kb.getMaxHealth() - 400);
			double[] rc = {1};
			Baglam.icinde(p, () -> {
				rc[0] = Runler.iyilestirmeCarpani(ka);
				Destek.iyilestir(ka, 100);
			});
			double ia = ka.getHealth() - (ka.getMaxHealth() - 200), ib = kb.getHealth() - (kb.getMaxHealth() - 400);
			Baglam.icinde(p, () -> Destek.kalkan(ka, 100, 60));
			double kalkanB = Destek.kalkanKalan(kb, "ayTasi");
			return new double[] {ia, ib, rc[0], kalkanB};
		});
		kontrol("Yildiz Lutfu: dostu iyilestirmek en yarali obur dosta %30 sicrar", r[1], Math.abs(r[0] - 100 * r[2]) < 0.5 && Math.abs(r[1] - 30) < 1.5);
		kontrol("Yildiz Lutfu: kalkan %35 sicrar", r[3], Math.abs(r[3] - 35) < 1.5);
		temizle();
		int tek = dostKukla(0, 3);
		double tekIyi = s.computeOnServer(sv -> {
			LivingEntity k = kuklaVarlik(sv, tek);
			k.setHealth(k.getMaxHealth() - 400);
			Baglam.icinde(oyuncu(sv), () -> Destek.iyilestir(k, 100));
			double iyi = k.getHealth() - (k.getMaxHealth() - 400);
			kur(sv);
			return iyi;
		});
		kontrol("Yildiz Lutfu: yakinda baska dost yoksa ayni dost %30 daha alir", tekIyi, tekIyi >= 129 && tekIyi <= 140);
		temizle();
	}

	// --- Buyruk / Denetim (Hükümdar Fermanı) --------------------------------------------------------------------------------

	private void buyruk() {
		temizle();
		int k = kukla(0, 3), k2 = kukla(2, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "hukumdar_fermani");
			EsyaPasifleriBuyucu.durum(p).hareketsizYuvalar.clear();
			Baglam.icinde(p, () -> KitleKontrol.yavaslat(kuklaVarlik(sv, k2), 40, 0.5));
			boolean yavasIsaret = EsyaPasifleriBuyucu.savunmasiz(kuklaVarlik(sv, k2));
			EsyaPasifleriBuyucu.yetenekBasliyor(p, 1);
			Baglam.icinde(p, () -> KitleKontrol.sersemlet(kuklaVarlik(sv, k), 20));
			boolean isaret = EsyaPasifleriBuyucu.savunmasiz(kuklaVarlik(sv, k));
			double a0 = kayip(sv, k2);
			Hasar.yetenek(p, kuklaVarlik(sv, k2), 100, Hasar.Tur.BUYU);
			double normal = kayip(sv, k2) - a0;
			a0 = kayip(sv, k);
			Hasar.yetenek(p, kuklaVarlik(sv, k), 100, Hasar.Tur.BUYU);
			double savunmasiz = kayip(sv, k) - a0;
			double ah1 = EsyaPasifleriBuyucu.yetenekHiziEki(p, 1), ah0 = EsyaPasifleriBuyucu.yetenekHiziEki(p, 0);
			kur(sv);
			return new double[] {yavasIsaret ? 1 : 0, isaret ? 1 : 0, savunmasiz / normal, ah1, ah0};
		});
		kontrol("Buyruk: yavaslatma isaretlemez, sersemletme Savunmasiz yapar", r[1], r[0] == 0 && r[1] == 1);
		kontrol("Buyruk: Savunmasiz hedef %7 fazla hasar alir", r[2], Math.abs(r[2] - 1.07) < 0.005);
		kontrol("Denetim: hareketsizlestiren yuvaya +20 yetenek hizi, digerine yok", r[3], r[3] == 20 && r[4] == 0);
		temizle();
	}

	// --- Fısıltı Halkası (Ahenk, Mana Akışı dosta, dönüşüm), Şarkı Tacı (Uyum) -------------------------------------------

	private void fisiltiHalkasi() {
		temizle();
		int dost = dostKukla(0, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "fisilti_halkasi");
			Statlar st = st(sv);
			double bonusMana = st.maxMana() - st.veri.stat("mana", st.seviye);
			double ahenk = st.kalici("iyilestirmeGucu", "ahenk");
			EsyaPasifleri.Durum ed = EsyaPasifleri.durum(p);
			ed.gozyasiMana = 0;
			ed.manaYuk = 5;
			ed.manaYukSon = -1;
			LivingEntity d = kuklaVarlik(sv, dost);
			d.setHealth(d.getMaxHealth() - 100);
			Baglam.icinde(p, () -> Destek.iyilestir(d, 5));
			double mana = ed.gozyasiMana;
			ed.gozyasiMana = 356;
			ed.manaYukSon = -1;
			Baglam.icinde(p, () -> Destek.iyilestir(d, 5));
			return new double[] {bonusMana, ahenk, mana};
		});
		c.waitTicks(3);
		boolean donustu = s.computeOnServer(sv -> ist(sv).esyalar.contains("sarki_taci") && !ist(sv).esyalar.contains("fisilti_halkasi"));
		kontrol("Ahenk: her 100 bonus mana icin %0.5 guc", r[1], Math.abs(r[1] - r[0] * 0.00005) < 1e-9 && r[1] > 0);
		kontrol("Mana Akisi: dostu iyilestirmek bir yukle +8 mana (sampiyon)", r[2], Math.abs(r[2] - 8) < 1e-6);
		kontrol("Fisilti Halkasi 360 manada Sarki Taci'na donusur", 0, donustu);
		// Uyum: savaştayken saniyede bir en yaralı dost %0.8 en yüksek mana iyileşir; savaş dışında yok
		s.runOnServer(sv -> {
			LivingEntity d = kuklaVarlik(sv, dost);
			d.setHealth(d.getMaxHealth() - 300);
			EsyaPasifleri.durum(oyuncu(sv)).sonSampiyonSavasi = -100000;
		});
		c.waitTicks(25);
		double savasDisi = s.computeOnServer(sv -> 300 - kayip(sv, dost));
		double beklenen = s.computeOnServer(sv -> {
			EsyaPasifleri.Durum ed = EsyaPasifleri.durum(oyuncu(sv));
			ed.sonSampiyonSavasi = oyuncu(sv).level().getGameTime();
			ed.savasBaslangic = ed.sonSampiyonSavasi;
			EsyaPasifleriBuyucu.durum(oyuncu(sv)).uyumSonraki = 0;
			return st(sv).maxMana() * 0.008;
		});
		c.waitTicks(2);
		double uyum = s.computeOnServer(sv -> 300 - kayip(sv, dost));
		s.runOnServer(sv -> {
			EsyaPasifleri.durum(oyuncu(sv)).sonSampiyonSavasi = -100000;
			kur(sv);
		});
		kontrol("Uyum: savas disinda iyilestirmez", savasDisi, savasDisi < 0.5);
		kontrol("Uyum: savasta en yarali dost en yuksek mananin %0.8'i (x guc) iyilesir", uyum, uyum >= beklenen - 0.5 && uyum <= beklenen * 1.3);
		temizle();
	}

	// --- Yardımcılar -----------------------------------------------------------------------------------------------------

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

	/** Sahte şampiyon (Taş Dev; dünyaya eklenmez), maç kadrosunda verilen takımda. Bitince {@link #birak}. */
	private static FakePlayer sahte(MinecraftServer sv, String takim, int no) {
		FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(new UUID(0, no), "BuyucuSahte" + no));
		kadroya(f, takim);
		AbilityManager.sampiyonSec(f, ChampionRegistry.get("tas_dev"));
		Statlar fs = AbilityManager.durum(f).statlar;
		StatMotoru.uygula(f, fs);
		f.setHealth(f.getMaxHealth());
		f.snapTo(oyuncu(sv).getX() - 3, oyuncu(sv).getY(), oyuncu(sv).getZ(), 0, 0);
		return f;
	}

	private static void birak(FakePlayer f) {
		AbilityManager.sampiyonSec(f, null);
		kadroya(f, null);
	}

	private static Mac.Istatistik ist(MinecraftServer sv) {
		return Mac.istatistik(oyuncu(sv));
	}
}
