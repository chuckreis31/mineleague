package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Baglam;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KaliciYuk;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.DukkanKurali;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDovuscu;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Tank / dövüşçü eşyaları (M4): tarif fiyatları (parçalar + birleştirme ücreti), sınır grupları (Hidra, Büyü Kılıcı, Yakma, Mana
 * Akışı), Dev Kalbi (dolum, güçlü vuruş, kalıcı can, hedef beklemesi, büyüme), Yaşam Zırhı (eşya canı, hasarsız yenilenme),
 * Hükümdar Zırhı (bonus candan ve eksik candan SG), Hidralar (Yarma + can çalma, etkinler, yavaşlatma/hız, bekleme), Derinlik
 * Maskesi (büyü hasarı artışı, menzil), Zehirli Testere (Ağır Yara), Karanlık Ay (iki isabet, kalkan, bekleme), Deney Zırhı
 * (ulti), Obur Çizmeler (katılım yükü, sınır), Kalyon Kıran (5. vuruş, minyonda harcanmaz, Çıkarma Ekibi), Ejder Mızrağı (temel
 * yetenek hızı, Odak), Yaban Pelerini (yükler, hareketsizlik, fiziksel yük vermez), Buz Eldiveni (güçlü vuruş, buz alanı,
 * bekleme), Hayalet Alev (Yakma, Issızlık), Kış Habercisi → Ebedî Kış (Huşu, dönüşüm, Sonsuzluk kalkanı). Hedefler kukla.
 */
public class EsyaDovuscuTest extends TestTabani {
	/** Tarifli yeni eşyalar → Data Dragon 16.23 birleştirme ücreti (gold.base). */
	private static final Object[][] TARIFLER = {
			{"zorba_bicak", 212}, {"kristal_bileklik", 100}, {"dev_kalbi", 400}, {"yasam_zirhi", 500}, {"hukumdar_zirhi", 1000},
			{"sarsinti_baltasi", 750}, {"lanet_baltasi", 313}, {"obur_balta", 150}, {"derinlik_maskesi", 1000}, {"zehirli_testere", 250},
			{"karanlik_ay", 625}, {"deney_zirhi", 500}, {"obur_cizmeler", 800}, {"kalyon_kiran", 175}, {"ejder_mizragi", 675},
			{"yaban_pelerini", 750}, {"buz_eldiveni", 800}, {"hayalet_alev", 650}, {"kis_habercisi", 300}, {"dirilis_kilici", 800}};

	public EsyaDovuscuTest() {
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
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kilic_ustasi"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			disari();

			tarifler();
			sinirGruplari();
			devKalbi();
			yasamZirhi();
			hukumdarZirhi();
			hidralar();
			derinlikMaskesi();
			zehirliTestere();
			karanlikAy();
			deneyZirhi();
			oburCizmeler();
			kalyonKiran();
			ejderMizragi();
			yabanPelerini();
			buzEldiveni();
			hayaletAlev();
			kisHabercisi();
			dirilisKilici();

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			double kalan = s.computeOnServer(sv -> st(sv).bonus("ad") + st(sv).bonus("can") + st(sv).bonus("tumCanCalma"));
			kontrol("mac sonu: esya bonuslari kalkti", kalan, Math.abs(kalan) < 0.01);
			temizle();
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Tank/dövüşçü eşya testleri başarısız: " + hatalar);
	}

	/** Fıskiye dışı, güneye (+z) bakar: ölçümlere fıskiye iyileştirmesi karışmasın. */
	private void disari() {
		s.runCommand("tp @p 25.5 -60 25.5 0 0");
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
		// İç içe tarif: Yakut varken Dev Kalbi 3000 - 400 (Kristal Bileklik'in Yakut'u)
		int ic = s.computeOnServer(sv -> Dukkan.fiyat("dev_kalbi", Arrays.asList("yakut", "", "", "", "", "")));
		kontrol("ic ice tarif: Yakut varken Dev Kalbi 2600", ic, ic == 2600);
	}

	private void sinirGruplari() {
		String[] r = s.computeOnServer(sv -> {
			List<String> titan = Arrays.asList("titan_baltasi", "", "", "", "", "");
			List<String> hilal = Arrays.asList("hilal_baltasi", "zorba_bicak", "", "", "", "");
			List<String> kudret = Arrays.asList("uclu_kudret", "", "", "", "", "");
			List<String> gunes = Arrays.asList("gunes_kalkani", "", "", "", "", "");
			List<String> mana = Arrays.asList("mana_kilici", "", "", "", "", "");
			List<String> kalp = Arrays.asList("dev_kalbi", "", "", "", "", "");
			List<String> cizme = Arrays.asList("celik_cizmeler", "", "", "", "", "");
			List<String> bos = Arrays.asList("", "", "", "", "", "");
			return new String[] {DukkanKurali.engel("obur_balta", titan, null, "", false), DukkanKurali.engel("lanet_baltasi", hilal, null, "", false),
					DukkanKurali.engel("buz_eldiveni", kudret, null, "", false), DukkanKurali.engel("hayalet_alev", gunes, null, "", false),
					DukkanKurali.engel("kis_habercisi", mana, null, "", false), DukkanKurali.engel("dev_kalbi", kalp, null, "", false),
					DukkanKurali.engel("obur_cizmeler", cizme, null, "", false), DukkanKurali.engel("ebedi_kis", bos, null, "", false),
					DukkanKurali.engel("yasam_zirhi", kalp, null, "", false)};
		});
		kontrol("sinir: Titan Baltasi varken Obur Balta alinmaz (Hydra)", 0, r[0] != null && r[0].contains("sinir_grubu"));
		kontrol("sinir: Hilal Baltasi + Zorba Bicagi -> Lanet Baltasi alinir (tarifte tuketilir)", 0, r[1] == null);
		kontrol("sinir: Uclu Kudret varken Buz Eldiveni alinmaz (Spellblade)", 0, r[2] != null && r[2].contains("sinir_grubu"));
		kontrol("sinir: Gunes Kalkani varken Hayalet Alev alinmaz (Immolate)", 0, r[3] != null && r[3].contains("sinir_grubu"));
		kontrol("sinir: Mana Kilici varken Kis Habercisi alinmaz (Manaflow)", 0, r[4] != null && r[4].contains("sinir_grubu"));
		kontrol("sinir: ikinci Dev Kalbi alinmaz", 0, r[5] != null && r[5].contains("tek_efsanevi"));
		kontrol("sinir: Celik Cizmeler varken Obur Cizmeler alinmaz (tek cizme)", 0, r[6] != null);
		kontrol("sinir: Ebedi Kis dukkanda alinmaz (donusum)", 0, r[7] != null);
		kontrol("sinir: Dev Kalbi + Yasam Zirhi birlikte alinir", 0, r[8] == null);
	}

	// --- Dev Kalbi ---------------------------------------------------------------------------------------------------

	private void devKalbi() {
		temizle();
		int k = kukla(0, 3); // 3 blok < 700 birim
		s.runOnServer(sv -> kur(sv, "dev_kalbi"));
		c.waitTicks(3);
		boolean erken = s.computeOnServer(sv -> EsyaDovuscuHazir(sv, k));
		c.waitTicks(70);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			LivingEntity e = kuklaVarlik(sv, k);
			boolean hazir = EsyaPasifleriDovuscu.kalpHazir(p, e);
			double can0 = st(sv).bonus("can");
			double h = 70 + 0.06 * p.getMaxHealth();
			double beklenen = Hasar.sonMiktar(p, e, h, Hasar.Tur.FIZIKSEL);
			float once = e.getHealth();
			EsyaPasifleri.isabetEtkileri(p, e, true);
			double vurdu = once - e.getHealth();
			double kalici = st(sv).bonus("can") - can0;
			float once2 = e.getHealth();
			EsyaPasifleri.isabetEtkileri(p, e, true); // hedef beklemesi (30 sn)
			return new double[] {hazir ? 1 : 0, vurdu, beklenen, kalici, 0.1 * h, once2 - e.getHealth(), KaliciYuk.al(p, EsyaPasifleriDovuscu.KALP),
					p.getAttributeValue(Attributes.SCALE)};
		});
		kontrol("Dev Kalbi: 3 sn'den once dolmaz", 0, !erken);
		kontrol("Dev Kalbi: 700 birimde 3 sn -> guclu vurus hazir", r[0], r[0] == 1);
		kontrol("Dev Kalbi: 70 + en yuksek canin %6'si ek fiziksel", r[1], Math.abs(r[1] - r[2]) < 0.05);
		kontrol("Dev Kalbi: hasarin %10'u kalici en yuksek can", r[3], Math.abs(r[3] - r[4]) < 0.01 && Math.abs(r[6] - r[4]) < 0.01);
		kontrol("Dev Kalbi: hedef beklemesi (ikinci vurus guclenmez)", r[5], r[5] == 0);
		double satis = s.computeOnServer(sv -> {
			kur(sv);
			return KaliciYuk.al(oyuncu(sv), EsyaPasifleriDovuscu.KALP);
		});
		kontrol("Dev Kalbi: buyume (her 1000 can %3)", r[7], r[7] > 1.0 && r[7] < 1.31);
		kontrol("Dev Kalbi: satilinca kalici can gider (TAHMIN)", satis, satis == 0);
		temizle();
	}

	private static boolean EsyaDovuscuHazir(MinecraftServer sv, int k) {
		return EsyaPasifleriDovuscu.kalpHazir(oyuncu(sv), kuklaVarlik(sv, k));
	}

	// --- Yaşam Zırhı -------------------------------------------------------------------------------------------------

	private void yasamZirhi() {
		double tek = s.computeOnServer(sv -> {
			kur(sv, "yasam_zirhi");
			return st(sv).bonus("can");
		});
		kontrol("Yasam Gucu: 1000 + esya caninin %12'si = 1120", tek, Math.abs(tek - 1120) < 0.01);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "yasam_zirhi", "dev_kalbi");
			EsyaPasifleriDovuscu.Durum d = EsyaPasifleriDovuscu.durum(p);
			d.sonSampiyonHasari = d.sonDigerHasar = -100000;
			p.setHealth(p.getMaxHealth() * 0.5F);
			return new double[] {st(sv).bonus("can"), p.getHealth(), p.getMaxHealth()};
		});
		c.waitTicks(10);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double iy = p.getHealth() - r[1];
			EsyaPasifleriDovuscu.durum(p).sonDigerHasar = p.level().getGameTime(); // minyondan hasar: 3 sn bekler
			return new double[] {iy, p.getHealth()};
		});
		c.waitTicks(10);
		double sonra = s.computeOnServer(sv -> oyuncu(sv).getHealth() - r2[1]);
		double beklenen = 0.015 * r[2];
		kontrol("Yasam Zirhi + Dev Kalbi: 1900 esya cani + %12 = 2128 bonus can", r[0], Math.abs(r[0] - 2128) < 0.01);
		kontrol("Yasam Kalbi: 2000 bonus canla hasarsiz 0.5 sn'de en yuksek canin %1.5'i", r2[0], r2[0] >= beklenen * 0.95 && r2[0] <= beklenen * 1.3);
		kontrol("Yasam Kalbi: hasar aldiktan sonra yenilemez", sonra, sonra < beklenen * 0.5);
		s.runOnServer(sv -> kur(sv));
	}

	// --- Hükümdar Zırhı ----------------------------------------------------------------------------------------------

	private void hukumdarZirhi() {
		double tam = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "hukumdar_zirhi");
			p.setHealth(p.getMaxHealth());
			return st(sv).bonus("ad") - 40;
		});
		c.waitTicks(6);
		double tam2 = s.computeOnServer(sv -> st(sv).bonus("ad") - 40);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.3F));
		c.waitTicks(11);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Statlar st = st(sv);
			double eksik = 1 - p.getHealth() / p.getMaxHealth();
			double digerAd = st.temelAd() + 40 + 0.025 * st.bonusCan();
			return new double[] {st.ad(), digerAd * (1 + 0.10 * Math.min(1, eksik / 0.70))};
		});
		kontrol("Zorbalik: bonus canin %2.5'i SG (550 -> 13.75)", tam2, Math.abs(tam2 - 13.75) < 0.05 && Math.abs(tam - 13.75) < 0.05);
		kontrol("Hesap Sorma: %70 eksik canda toplam SG +%10", r[0], Math.abs(r[0] - r[1]) < 0.3);
		s.runOnServer(sv -> {
			kur(sv);
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
		});
	}

	// --- Hidralar ----------------------------------------------------------------------------------------------------

	private void hidralar() {
		temizle();
		disari();
		int k1 = kukla(0, 2), k2 = kukla(1, 2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "obur_balta");
			p.setHealth(p.getMaxHealth() * 0.5F);
			LivingEntity a = kuklaVarlik(sv, k1), b = kuklaVarlik(sv, k2);
			double yarma = Hasar.sonMiktar(p, b, 0.4 * st(sv).ad(), Hasar.Tur.FIZIKSEL);
			float bo = b.getHealth(), pc = p.getHealth();
			EsyaPasifleri.isabetEtkileri(p, a, true);
			double kb = bo - b.getHealth();
			double iy = p.getHealth() - pc;
			// Etkin: ikisine de %80 SG, can çalma işler
			double etkin = Hasar.sonMiktar(p, a, 0.8 * st(sv).ad(), Hasar.Tur.FIZIKSEL);
			float ao = a.getHealth();
			bo = b.getHealth();
			pc = p.getHealth();
			String h = EsyaPasifleri.kullan(p, "obur_balta");
			double ka = ao - a.getHealth(), kb2 = bo - b.getHealth(), iy2 = p.getHealth() - pc;
			String h2 = EsyaPasifleri.kullan(p, "obur_balta");
			return new double[] {kb, yarma, iy, h == null ? 1 : 0, ka, etkin, kb2, iy2, h2 != null && h2.contains("hazir_degil") ? 1 : 0,
					EsyaPasifleri.aktifBekleme(p, "obur_balta")};
		});
		kontrol("Obur Balta: Yarma komsuya %40 SG fiziksel", r[0], Math.abs(r[0] - r[1]) < 0.05);
		kontrol("Obur Balta: can calma (%12) Yarma'ya isler", r[2], Math.abs(r[2] - r[0] * 0.12) < 0.05 && r[2] > 0);
		kontrol("Obur Hilal: onundeki iki kuklaya %80 SG", r[4], r[3] == 1 && Math.abs(r[4] - r[5]) < 0.05 && Math.abs(r[6] - r[5]) < 0.5);
		kontrol("Obur Hilal: can calma etkine isler", r[7], Math.abs(r[7] - (r[4] + r[6]) * 0.12) < 0.1);
		kontrol("Obur Hilal: 10 sn bekleme", r[9], r[8] == 1 && r[9] == 200);
		double[] s1 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "sarsinti_baltasi");
			LivingEntity a = kuklaVarlik(sv, k1);
			double hiz0 = st(sv).bonus("hareket");
			String h = EsyaPasifleri.kullan(p, "sarsinti_baltasi");
			return new double[] {h == null ? 1 : 0, KitleKontrol.yavaslamaOrani(a), st(sv).bonus("hareket") - hiz0, EsyaPasifleri.aktifBekleme(p, "sarsinti_baltasi"), hiz0};
		});
		c.waitTicks(20);
		double hizSonra = s.computeOnServer(sv -> st(sv).bonus("hareket") - s1[4]);
		kontrol("Kirici Dalga: %35 yavaslatma, 15 sn bekleme", s1[1], s1[0] == 1 && Math.abs(s1[1] - 0.35) < 1e-6 && s1[3] == 300);
		kontrol("Kirici Dalga: iki sampiyon (kukla) -> +%70 hareket", s1[2], Math.abs(s1[2] - 0.70) < 1e-6);
		kontrol("Kirici Dalga: hiz 2 sn'de azalir (1 sn sonra ~%35)", hizSonra, hizSonra > 0.25 && hizSonra < 0.45);
		double[] l = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "lanet_baltasi");
			LivingEntity a = kuklaVarlik(sv, k1);
			double beklenen = Hasar.sonMiktar(p, a, 0.8 * st(sv).ad(), Hasar.Tur.FIZIKSEL);
			float ao = a.getHealth();
			String h = EsyaPasifleri.kullan(p, "lanet_baltasi");
			return new double[] {st(sv).bonus("olumculluk"), h == null ? ao - a.getHealth() : -1, beklenen, EsyaPasifleri.aktifBekleme(p, "lanet_baltasi")};
		});
		kontrol("Lanet Baltasi: 18 olumculluk", l[0], l[0] == 18);
		kontrol("Lanetli Hilal: %80 SG, 10 sn bekleme", l[1], Math.abs(l[1] - l[2]) < 0.05 && l[3] == 200);
		s.runOnServer(sv -> {
			kur(sv);
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
		});
		temizle();
	}

	// --- Derinlik Maskesi --------------------------------------------------------------------------------------------

	private void derinlikMaskesi() {
		temizle();
		int yakin = kukla(0, 3), uzak = kukla(0, 15); // 15 blok > 700 birim (12.5 blok)
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv);
			double y0 = Hasar.ver(p, kuklaVarlik(sv, yakin), 100, Hasar.Tur.BUYU, false);
			double u0 = Hasar.ver(p, kuklaVarlik(sv, uzak), 100, Hasar.Tur.BUYU, false);
			double f0 = Hasar.ver(p, kuklaVarlik(sv, yakin), 100, Hasar.Tur.FIZIKSEL, false);
			kur(sv, "derinlik_maskesi");
			double y1 = Hasar.ver(p, kuklaVarlik(sv, yakin), 100, Hasar.Tur.BUYU, false);
			double u1 = Hasar.ver(p, kuklaVarlik(sv, uzak), 100, Hasar.Tur.BUYU, false);
			double f1 = Hasar.ver(p, kuklaVarlik(sv, yakin), 100, Hasar.Tur.FIZIKSEL, false);
			kur(sv);
			return new double[] {y1 / y0, u1 / u0, f1 / f0};
		});
		kontrol("Bozgun: 700 birimdeki rakip %12 fazla buyu hasari alir", r[0], Math.abs(r[0] - 1.12) < 0.005);
		kontrol("Bozgun: 700 birim disinda artis yok", r[1], Math.abs(r[1] - 1) < 0.005);
		kontrol("Bozgun: fiziksel hasar artmaz", r[2], Math.abs(r[2] - 1) < 0.005);
		temizle();
	}

	// --- Zehirli Testere ---------------------------------------------------------------------------------------------

	private void zehirliTestere() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "zehirli_testere");
			// Sahte rakip Zehirli Testere'yle oyuncuya vurur (sahte oyuncu dünyada değil: hasar alamaz, verebilir)
			FakePlayer f = sahte(sv, "kirmizi", 41);
			kur(sv);
			EsyaPasifleri.guncelle(f, List.of("zehirli_testere"));
			Statlar ps = st(sv);
			ps.geciciKaldir("agirYara");
			Hasar.yetenek(f, p, 20, Hasar.Tur.BUYU);
			double buyu = ps.bonus("iyilesmeAzaltma");
			Hasar.yetenek(f, p, 20, Hasar.Tur.FIZIKSEL);
			double fiz = ps.bonus("iyilesmeAzaltma");
			ps.geciciKaldir("agirYara");
			EsyaPasifleri.guncelle(f, List.of());
			p.setHealth(p.getMaxHealth());
			return new double[] {buyu, fiz};
		});
		kontrol("Zehirli Testere: buyu hasari Agir Yara vermez", r[0], r[0] == 0);
		kontrol("Zehirli Testere: fiziksel hasar %40 Agir Yara", r[1], Math.abs(r[1] - 0.4) < 1e-6);
	}

	// --- Karanlık Ay -------------------------------------------------------------------------------------------------

	private void karanlikAy() {
		temizle();
		int k = kukla(0, 2);
		s.runOnServer(sv -> {
			kur(sv, "karanlik_ay");
			Hasar.ver(oyuncu(sv), kuklaVarlik(sv, k), 50, Hasar.Tur.FIZIKSEL, true);
		});
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			LivingEntity e = kuklaVarlik(sv, k);
			double beklenen = Hasar.sonMiktar(p, e, 50, Hasar.Tur.FIZIKSEL)
					+ Hasar.sonMiktar(p, e, 0.08 * Hasar.lolCan(e, e.getMaxHealth()), Hasar.Tur.FIZIKSEL);
			float once = e.getHealth();
			Hasar.ver(p, e, 50, Hasar.Tur.FIZIKSEL, true);
			double ikinci = once - e.getHealth();
			double kalkan = Destek.kalkanKalan(p, "ayYukselisi");
			return new double[] {ikinci, beklenen, kalkan, 150 + 0.4 * st(sv).bonusAd()};
		});
		c.waitTicks(2);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			LivingEntity e = kuklaVarlik(sv, k);
			double tek = Hasar.sonMiktar(p, e, 50, Hasar.Tur.FIZIKSEL);
			float once = e.getHealth();
			Hasar.ver(p, e, 50, Hasar.Tur.FIZIKSEL, true);
			return new double[] {once - e.getHealth(), tek, EsyaPasifleriDovuscu.durum(p).ayHazir - p.level().getGameTime()};
		});
		kontrol("Ay Yukselisi: 2 sn'de ikinci isabet -> en yuksek canin %8'i ek fiziksel", r[0], Math.abs(r[0] - r[1]) < 0.1);
		kontrol("Ay Yukselisi: 150 + bonus SG'nin %40'i kalkan", r[2], Math.abs(r[2] - r[3]) < 0.5);
		kontrol("Ay Yukselisi: 6 sn bekleme (ucuncu isabet guclenmez)", r2[0], Math.abs(r2[0] - r2[1]) < 0.05 && r2[2] > 100 && r2[2] <= 120);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Deney Zırhı -------------------------------------------------------------------------------------------------

	private void deneyZirhi() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "deney_zirhi");
			Statlar st = st(sv);
			double ulti = st.bonus("ultiYetenekHizi");
			double sh0 = st.bonus("saldiriHizi"), hz0 = st.bonus("hareket");
			EsyaPasifleri.yetenekKullanildi(p, 0); // ulti değil
			double q = st.bonus("saldiriHizi") - sh0;
			EsyaPasifleri.yetenekKullanildi(p, 3);
			double sh = st.bonus("saldiriHizi") - sh0, hz = st.bonus("hareket") - hz0;
			long hazir = EsyaPasifleriDovuscu.durum(p).asiriHazir - p.level().getGameTime();
			return new double[] {ulti, q, sh, hz, hazir};
		});
		kontrol("Deney Zirhi: +30 ulti hizi", r[0], r[0] == 30);
		kontrol("Asiri Yuk: yalniz ulti; yakin dovus +%50 saldiri hizi +%20 hareket", r[2], r[1] == 0 && Math.abs(r[2] - 0.5) < 1e-6 && Math.abs(r[3] - 0.2) < 1e-6);
		kontrol("Asiri Yuk: 30 sn bekleme", r[4], r[4] == 600);
		s.runOnServer(sv -> kur(sv));
	}

	// --- Obur Çizmeler -----------------------------------------------------------------------------------------------

	private void oburCizmeler() {
		temizle();
		int k = kukla(0, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "obur_cizmeler");
			double t0 = st(sv).bonus("tumCanCalma");
			EsyaPasifleriDovuscu.katilim(p, kuklaVarlik(sv, k), 0, true);
			double t1 = st(sv).bonus("tumCanCalma");
			for (int i = 0; i < 12; i++) EsyaPasifleriDovuscu.katilim(p, kuklaVarlik(sv, k), 0, false);
			double dolu = st(sv).bonus("tumCanCalma");
			kur(sv);
			kur(sv, "obur_cizmeler");
			return new double[] {t0, t1, dolu, st(sv).bonus("tumCanCalma"), st(sv).bonus("hareketDuz")};
		});
		kontrol("Obur Cizmeler: %4 her seyden can calma, +45 hareket", r[0], Math.abs(r[0] - 0.04) < 1e-6 && r[4] >= 45);
		kontrol("Katliam: katilim +%0.6", r[1], Math.abs(r[1] - 0.046) < 1e-6);
		kontrol("Katliam: en fazla 10 yuk (%10 toplam)", r[2], Math.abs(r[2] - 0.10) < 1e-6);
		kontrol("Katliam: satilinca yukler gider (TAHMIN)", r[3], Math.abs(r[3] - 0.04) < 1e-6);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Kalyon Kıran ------------------------------------------------------------------------------------------------

	private void kalyonKiran() {
		temizle();
		int k = kukla(0, 2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "kalyon_kiran");
			LivingEntity e = kuklaVarlik(sv, k);
			Minyon m = minyon(sv, "kirmizi", Minyon.Tur.YAKIN, 2);
			float once = e.getHealth();
			for (int i = 0; i < 4; i++) EsyaPasifleri.isabetEtkileri(p, e, true);
			double dort = once - e.getHealth();
			float mo = m.getHealth();
			EsyaPasifleri.isabetEtkileri(p, m, true); // minyon: yük harcanmaz
			double minyon = mo - m.getHealth();
			int yuk = EsyaPasifleriDovuscu.durum(p).kaptanYuk;
			double beklenen = Hasar.sonMiktar(p, e, 1.2 * st(sv).temelAd() + 0.05 * p.getMaxHealth(), Hasar.Tur.FIZIKSEL);
			once = e.getHealth();
			EsyaPasifleri.isabetEtkileri(p, e, true);
			double bes = once - e.getHealth();
			m.discard();
			return new double[] {dort, minyon, yuk, bes, beklenen, EsyaPasifleriDovuscu.durum(p).kaptanYuk};
		});
		kontrol("Kaptan: ilk 4 vurus ek hasar vermez", r[0], r[0] == 0);
		kontrol("Kaptan: minyona vurus yuku harcamaz (4'te kalir)", r[1], r[1] == 0 && r[2] == 4);
		kontrol("Kaptan: 5. vurus %120 temel SG + en yuksek canin %5'i, yuk sifirlanir", r[3], Math.abs(r[3] - r[4]) < 0.05 && r[5] == 0);
		double[] m = s.computeOnServer(sv -> {
			Minyon dost = minyon(sv, "mavi", Minyon.Tur.KUSATMA, 3);
			Minyon yakinDost = minyon(sv, "mavi", Minyon.Tur.YAKIN, -3);
			return new double[] {dost.getId(), yakinDost.getId(), dost.zirh(), yakinDost.zirh()};
		});
		c.waitTicks(12);
		double[] m2 = s.computeOnServer(sv -> {
			Minyon dost = (Minyon) sv.overworld().getEntity((int) m[0]);
			Minyon yakinDost = (Minyon) sv.overworld().getEntity((int) m[1]);
			double[] v = {dost.zirh() - m[2], dost.buyuDirenci(), yakinDost.zirh() - m[3]};
			dost.discard();
			yakinDost.discard();
			return v;
		});
		kontrol("Cikarma Ekibi: dost kusatma minyonu 1. seviyede +70 zirh", m2[0], Math.abs(m2[0] - 70) < 1e-6);
		kontrol("Cikarma Ekibi: yakin dovus minyonu almaz", m2[2], m2[2] == 0);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Ejder Mızrağı -----------------------------------------------------------------------------------------------

	private void ejderMizragi() {
		temizle();
		int k = kukla(0, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "ejder_mizragi");
			LivingEntity e = kuklaVarlik(sv, k);
			double h0 = Hasar.yetenek(p, e, 100, Hasar.Tur.FIZIKSEL); // yük 1 (bu isabet artmaz)
			double h1 = Hasar.yetenek(p, e, 100, Hasar.Tur.FIZIKSEL); // aynı saniye: yük yok, %3 artar
			double v1 = Hasar.ver(p, e, 100, Hasar.Tur.FIZIKSEL, true); // normal vuruş artmaz
			return new double[] {st(sv).bonus("temelYetenekHizi"), h0, h1, EsyaPasifleriDovuscu.durum(p).odakYuk, v1};
		});
		c.waitTicks(21);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			LivingEntity e = kuklaVarlik(sv, k);
			double h2 = Hasar.yetenek(p, e, 100, Hasar.Tur.FIZIKSEL);
			kur(sv);
			double v0 = Hasar.ver(p, e, 100, Hasar.Tur.FIZIKSEL, true);
			return new double[] {h2, EsyaPasifleriDovuscu.durum(p).odakYuk, v0};
		});
		kontrol("Ejder Gucu: +25 temel yetenek hizi", r[0], r[0] == 25);
		kontrol("Odak: 1 yuk -> yetenek hasari +%3 (yuk veren isabet artmaz)", r[2] / r[1], Math.abs(r[2] / r[1] - 1.03) < 0.002 && r[3] == 1);
		kontrol("Odak: saniyede bir yuk; 1 sn sonra 2. yuk", r2[0] / r[1], Math.abs(r2[0] / r[1] - 1.03) < 0.002 && r2[1] == 2);
		kontrol("Odak: normal vurus artmaz", r[4] / r2[2], Math.abs(r[4] / r2[2] - 1) < 0.002);
		temizle();
	}

	// --- Yaban Pelerini ----------------------------------------------------------------------------------------------

	private void yabanPelerini() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "yaban_pelerini");
			FakePlayer f = sahte(sv, "kirmizi", 42);
			EsyaPasifleriDovuscu.Durum d = EsyaPasifleriDovuscu.durum(p);
			d.dogaYuk = 0;
			double hiz0 = st(sv).bonus("hareket");
			Hasar.ver(f, p, 10, Hasar.Tur.FIZIKSEL, false);
			int fiz = d.dogaYuk;
			Hasar.ver(f, p, 10, Hasar.Tur.BUYU, false);
			Hasar.ver(f, p, 10, Hasar.Tur.BUYU, false); // aynı saniye: yük yok
			int iki = d.dogaYuk;
			Baglam.icinde(f, () -> KitleKontrol.kokle(p, 10));
			int kok = d.dogaYuk;
			KitleKontrol.arindir(p);
			for (int i = 0; i < 6; i++) {
				d.dogaKilit = 0;
				Hasar.ver(f, p, 10, Hasar.Tur.BUYU, false);
			}
			p.setHealth(p.getMaxHealth());
			return new double[] {fiz, iki, kok, d.dogaYuk, hiz0};
		});
		c.waitTicks(2);
		double[] r2 = s.computeOnServer(sv -> new double[] {st(sv).bonus("buyuDirenci") - 55, st(sv).bonus("hareket") - r[4]});
		kontrol("Sarsilmaz: fiziksel hasar yuk vermez, buyu hasari saniyede 1 yuk", r[1], r[0] == 0 && r[1] == 1);
		kontrol("Sarsilmaz: hareketsizlestirme 2 yuk", r[2], r[2] == 3);
		kontrol("Sarsilmaz: en fazla 8 yuk", r[3], r[3] == 8);
		kontrol("Sarsilmaz: 8 yukte +70 BD, +%6 hareket", r2[0], Math.abs(r2[0] - 70) < 1e-6 && Math.abs(r2[1] - 0.06) < 1e-6);
		s.runOnServer(sv -> EsyaPasifleriDovuscu.durum(oyuncu(sv)).dogaBitis = 0);
		c.waitTicks(2);
		double bitti = s.computeOnServer(sv -> st(sv).bonus("buyuDirenci") - 55);
		kontrol("Sarsilmaz: yukler bitince bonus kalkar", bitti, Math.abs(bitti) < 1e-6);
		s.runOnServer(sv -> kur(sv));
	}

	// --- Buz Eldiveni ------------------------------------------------------------------------------------------------

	private void buzEldiveni() {
		temizle();
		int k = kukla(0, 2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "buz_eldiveni");
			LivingEntity e = kuklaVarlik(sv, k);
			EsyaPasifleri.yetenekKullanildi(p, 0);
			double beklenen = Hasar.sonMiktar(p, e, 1.5 * st(sv).temelAd(), Hasar.Tur.FIZIKSEL);
			float once = e.getHealth();
			EsyaPasifleri.isabetEtkileri(p, e, true);
			double vurus = once - e.getHealth();
			double yav = KitleKontrol.yavaslamaOrani(e);
			int alan = EsyaPasifleriDovuscu.buzAlaniSayisi();
			EsyaPasifleri.yetenekKullanildi(p, 0); // 1.5 sn bekleme
			once = e.getHealth();
			EsyaPasifleri.isabetEtkileri(p, e, true);
			return new double[] {vurus, beklenen, yav, alan, once - e.getHealth()};
		});
		c.waitTicks(45);
		int alanSonra = s.computeOnServer(sv -> EsyaPasifleriDovuscu.buzAlaniSayisi());
		kontrol("Buz Eldiveni: guclu vurus %150 temel SG fiziksel", r[0], Math.abs(r[0] - r[1]) < 0.05);
		kontrol("Buz Eldiveni: buz alani %25 yavaslatir (yakin dovus)", r[2], Math.abs(r[2] - 0.25) < 1e-6 && r[3] == 1);
		kontrol("Buz Eldiveni: 1.5 sn bekleme", r[4], r[4] == 0);
		kontrol("Buz Eldiveni: alan 2 sn sonra kalkar", alanSonra, alanSonra == 0);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Hayalet Alev ------------------------------------------------------------------------------------------------

	private void hayaletAlev() {
		temizle();
		int k = kukla(0, 3), k2 = kukla(2, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "hayalet_alev");
			LivingEntity e = kuklaVarlik(sv, k);
			Hasar.ver(p, e, 1, Hasar.Tur.GERCEK, false); // hasar verdi: Yakma 3 sn
			return new double[] {e.getHealth(), Hasar.sonMiktar(p, e, 15 + 0.01 * st(sv).bonusCan(), Hasar.Tur.BUYU)};
		});
		c.waitTicks(20);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			LivingEntity e = kuklaVarlik(sv, k), e2 = kuklaVarlik(sv, k2);
			double yakma = r[0] - e.getHealth();
			double tik = 15 + 0.01 * st(sv).bonusCan();
			Minyon m = minyon(sv, "kirmizi", Minyon.Tur.YAKIN, 0);
			m.snapTo(e.getX() + 1, e.getY(), e.getZ(), 0, 0);
			double beklenen = Hasar.sonMiktar(p, e, 2 * tik, Hasar.Tur.BUYU);
			float o = e.getHealth();
			EsyaPasifleriDovuscu.katilim(p, m, 0, true);
			double issiz = o - e.getHealth();
			o = e.getHealth();
			EsyaPasifleriDovuscu.katilim(p, m, 0, true); // 12 sn bekleme
			double ikinci = o - e.getHealth();
			// Şampiyon katılımı: 500 birimde %400 (bekleme yok)
			double sampBeklenen = Hasar.sonMiktar(p, e, 4 * tik, Hasar.Tur.BUYU);
			o = e.getHealth();
			EsyaPasifleriDovuscu.katilim(p, e2, 20, false);
			double samp = o - e.getHealth();
			m.discard();
			return new double[] {yakma, issiz, beklenen, ikinci, samp, sampBeklenen};
		});
		kontrol("Hayalet Alev: Yakma 15 + bonus canin %1'i buyu (1 sn)", r2[0], Math.abs(r2[0] - r[1]) < 0.1);
		kontrol("Issizlik: oldurulen minyonun cevresine Yakma tikinin %200'u", r2[1], Math.abs(r2[1] - r2[2]) < 0.1);
		kontrol("Issizlik: sampiyon olmayanlarda 12 sn bekleme", r2[3], r2[3] == 0);
		kontrol("Issizlik: sampiyon katiliminda 500 birime %400", r2[4], Math.abs(r2[4] - r2[5]) < 0.1);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Kış Habercisi / Ebedî Kış -------------------------------------------------------------------------------------

	private void kisHabercisi() {
		temizle();
		int k = kukla(0, 3);
		double[] r = s.computeOnServer(sv -> {
			kur(sv, "kis_habercisi");
			EsyaPasifleri.durum(oyuncu(sv)).gozyasiMana = 0;
			Dukkan.statlariUygula(oyuncu(sv));
			return new double[] {st(sv).bonus("can"), st(sv).bonus("mana")};
		});
		kontrol("Kis Habercisi: Husu bonus mananin %15'i can (550 + 75)", r[0], Math.abs(r[0] - (550 + 0.15 * r[1])) < 0.01 && Math.abs(r[1] - 500) < 0.01);
		s.runOnServer(sv -> EsyaPasifleri.durum(oyuncu(sv)).gozyasiMana = 360);
		c.waitTicks(8);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			boolean donustu = ist(sv).esyalar.contains("ebedi_kis") && !ist(sv).esyalar.contains("kis_habercisi");
			Statlar st = st(sv);
			st.mana = st.maxMana();
			double beklenen = 100 + 0.045 * st.mana;
			Baglam.icinde(p, () -> KitleKontrol.sersemlet(kuklaVarlik(sv, k), 10));
			double kalkan = Destek.kalkanKalan(p, "ebedilik");
			long hazir = EsyaPasifleriDovuscu.durum(p).ebediHazir - p.level().getGameTime();
			return new double[] {donustu ? 1 : 0, st.bonus("can"), 550 + 0.15 * st.bonus("mana"), kalkan, beklenen, hazir};
		});
		kontrol("Mana Akisi 360 -> Ebedi Kis'a donusur", r2[0], r2[0] == 1);
		kontrol("Ebedi Kis: 1000 mana, Husu cani", r2[1], Math.abs(r2[1] - r2[2]) < 0.01);
		kontrol("Sonsuzluk: rakibi sersemletince 100 + mananin %4.5'i kalkan", r2[3], Math.abs(r2[3] - r2[4]) < 0.5);
		kontrol("Sonsuzluk: 8 sn bekleme", r2[5], r2[5] == 160);
		s.runOnServer(sv -> {
			KitleKontrol.arindir(kuklaVarlik(sv, k));
			kur(sv);
		});
		temizle();
	}

	// --- Diriliş Kılıcı ---------------------------------------------------------------------------------------------

	private void dirilisKilici() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "dirilis_kilici");
			Statlar st = st(sv);
			st.mana = 0;
			FakePlayer f = sahte(sv, "kirmizi", 43);
			Hasar.ver(f, p, 100000, Hasar.Tur.GERCEK, false); // ölümcül
			boolean canli = p.isAlive() && !Mac.oluMu(p);
			boolean durgun = EsyaPasifleri.durgunMu(p);
			double ikinci = Hasar.ver(f, p, 100, Hasar.Tur.FIZIKSEL, false); // durağanken hasar yok
			return new double[] {canli ? 1 : 0, durgun ? 1 : 0, ikinci, EsyaPasifleriDovuscu.durum(p).dirilisHazir - p.level().getGameTime(),
					0.5 * (st.maxCan() - st.bonusCan()), st(sv).bonus("ad"), st(sv).bonus("zirh")};
		});
		c.waitTicks(82);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Statlar st = st(sv);
			return new double[] {p.getHealth(), st.mana, st.maxMana(), EsyaPasifleri.durgunMu(p) ? 1 : 0};
		});
		kontrol("Dirilis Kilici: 55 SG, 45 zirh", r[5], r[5] == 55 && r[6] == 45);
		kontrol("Yeniden Dogus: olumcul hasarda olmez, durgun kalir, hasar almaz", r[0], r[0] == 1 && r[1] == 1 && r[2] == 0);
		kontrol("Yeniden Dogus: 300 sn bekleme", r[3], r[3] == 6000);
		kontrol("Yeniden Dogus: 4 sn sonra temel canin %50'si ve butun mana", r2[0], Math.abs(r2[0] - r[4]) < 3 && r2[3] == 0
				&& Math.abs(r2[1] - r2[2]) < 0.5);
		s.runOnServer(sv -> {
			kur(sv);
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
		});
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

	/** Oyuncunun yanında (x ekseninde) bir minyon (yerinde durur). */
	private static Minyon minyon(MinecraftServer sv, String takim, Minyon.Tur tur, double dx) {
		ServerPlayer p = oyuncu(sv);
		Minyon m = Minyonlar.dogur(sv, takim, "orta", tur, 600);
		m.snapTo(p.getX() + dx, p.getY(), p.getZ() + 1, 0, 0);
		m.setNoAi(true);
		return m;
	}

	/** Sahte şampiyon (Taş Dev; dünyaya eklenmez), maç kadrosunda verilen takımda. */
	private static FakePlayer sahte(MinecraftServer sv, String takim, int no) {
		FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(new UUID(0, no), "DovuscuSahte" + no));
		kadroya(f, takim);
		AbilityManager.sampiyonSec(f, ChampionRegistry.get("tas_dev"));
		Statlar fs = AbilityManager.durum(f).statlar;
		StatMotoru.uygula(f, fs);
		f.setHealth(f.getMaxHealth());
		Vec3 o = oyuncu(sv).position();
		f.snapTo(o.x - 3, o.y, o.z, 0, 0);
		return f;
	}

	private static Mac.Istatistik ist(MinecraftServer sv) {
		return Mac.istatistik(oyuncu(sv));
	}
}
