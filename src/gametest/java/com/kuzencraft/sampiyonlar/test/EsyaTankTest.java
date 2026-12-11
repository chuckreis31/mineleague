package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Baglam;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.DukkanKurali;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.UsKorumasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleriTank;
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
 * Tank / destek / büyücü eşyaları (M2): tarif fiyatları (parçalar + birleştirme ücreti), LoL eşya sınır grupları (dükkân ve
 * istemci kuralı), Şan yükü (Kara Mühür → Ruh Hırsızı: kazanma, sınır, yükseltmede taşınma, ölünce kayıp, satınca silinme),
 * Hiçlik Kabuğu, Şenlik Borusu (yakın/uzak), Şövalye Andı (nişanla bağlanma, hasar yönlendirme, eşik, iyileşme, bekleme),
 * Kırağı Sancağı, Batık Gemi Zırhı, Alacakaranlık, Canlı Koşum, Fırtına Akını (gecikmeli vuruş, bekleme, ölüm alanı), Acemi
 * Miğferi ve Doldurulabilir İksir (şarj, fıskiyede dolum, satış). Hedefler antrenman kuklası.
 */
public class EsyaTankTest extends TestTabani {
	/** Tarifli yeni eşyalar → Data Dragon 16.23 birleştirme ücreti (gold.base). */
	private static final Object[][] TARIFLER = {
			{"ruh_hirsizi", 1150}, {"kanatli_plaka", 400}, {"batik_zirh", 900}, {"hiclik_kabugu", 650}, {"senlik_borusu", 800},
			{"sovalye_andi", 400}, {"kiragi_sancagi", 700}, {"alacakaranlik", 300}, {"canli_kosum", 900}, {"firtina_akini", 800}};

	public EsyaTankTest() {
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
			UsKorumasi.kapali = true;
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
			s.runCommand("tp @p 25.5 -60 25.5 0 10"); // fıskiye dışı (iyileştirme/alışveriş ölçümleri bozulmasın)
			c.waitTicks(3);

			tarifler();
			sinirGruplari();
			san();
			hiclik();
			senlik();
			sovalyeAndi();
			kiragi();
			batik();
			alacakaranlik();
			canliKosum();
			firtinaAkini();
			migferVeIksir();

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			double kalan = s.computeOnServer(sv -> st(sv).bonus("ap") + st(sv).bonus("zirh"));
			kontrol("mac sonu: esya bonuslari kalkti", kalan, Math.abs(kalan) < 0.01);
			temizle();
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			UsKorumasi.kapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Tank/destek/büyücü eşya testleri başarısız: " + hatalar);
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
		// İç içe tarif: Yakut varken Batık Gemi Zırhı 2900 - 400
		int ic = s.computeOnServer(sv -> Dukkan.fiyat("batik_zirh", Arrays.asList("yakut", "", "", "", "", "")));
		kontrol("ic ice tarif: Yakut varken Batik Gemi Zirhi 2500 (Kanatli Plaka'nin Yakut'u)", ic, ic == 2500);
	}

	/** Fıskiyeye (alışveriş) ya da dışarı (ölçümler: fıskiye iyileştirmesi karışmasın). */
	private void fiskiye(boolean ic) {
		s.runCommand(ic ? "tp @p 0.5 -60 0.5 0 10" : "tp @p 25.5 -60 25.5 0 10");
		c.waitTicks(3);
	}

	private void sinirGruplari() {
		fiskiye(true);
		String[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			List<String> yay = Arrays.asList("kalkanli_yay", "", "", "", "", "");
			List<String> muhur = Arrays.asList("kara_muhur", "", "", "", "", "");
			List<String> ruh = Arrays.asList("ruh_kilici", "", "", "", "", "");
			List<String> acemi = Arrays.asList("acemi_kilici", "", "", "", "", "");
			String a = DukkanKurali.engel("canli_kosum", yay, null, "", false);
			String b = DukkanKurali.engel("ruh_hirsizi", muhur, null, "", false);
			String c2 = DukkanKurali.engel("alacakaranlik", ruh, null, "", false);
			String d = DukkanKurali.engel("acemi_migferi", acemi, null, "", false);
			String e = DukkanKurali.engel("kara_muhur", acemi, null, "", false);
			String g = DukkanKurali.engel("canli_kosum", Arrays.asList("melek_asasi", "", "", "", "", ""), null, "", false); // dizi
			String ikinci = DukkanKurali.engel("hiclik_kabugu", Arrays.asList("hiclik_kabugu", "", "", "", "", ""), null, "", false);
			// Sunucu da aynı kuralı uygular
			ist(sv).altin = 20000;
			kur(sv, "kalkanli_yay");
			String f = Dukkan.satinAl(p, "canli_kosum");
			kur(sv);
			return new String[] {a, b, c2, d, e, f, g, ikinci};
		});
		fiskiye(false);
		kontrol("sinir: Kalkanli Yay varken Canli Kosum alinmaz (Lifeline)", 0, r[0] != null && r[0].contains("sinir_grubu"));
		kontrol("sinir: Kara Muhur -> Ruh Hirsizi alinir (tarifte tuketilir)", 0, r[1] == null);
		kontrol("sinir: Ruh Kilici varken Alacakaranlik alinmaz (Spellblade)", 0, r[2] != null && r[2].contains("sinir_grubu"));
		kontrol("sinir: Acemi Kilici varken Acemi Migferi alinmaz (Starter)", 0, r[3] != null && r[3].contains("sinir_grubu"));
		kontrol("sinir: Acemi Kilici varken Kara Muhur alinir (Glory ayri grup)", 0, r[4] == null);
		kontrol("sinir: sunucu da reddeder (Dukkan.satinAl)", 0, r[5] != null && r[5].contains("sinir_grubu"));
		kontrol("sinir: Melek Asasi (Manaflow + Lifeline) varken Canli Kosum alinmaz", 0, r[6] != null && r[6].contains("sinir_grubu"));
		kontrol("sinir: ayni efsaneviden ikincisi alinmaz", 0, r[7] != null && r[7].contains("tek_efsanevi"));
	}

	// --- Şan (Kara Mühür, Ruh Hırsızı) ---------------------------------------------------------------------------------

	private void san() {
		temizle();
		fiskiye(true);
		double[] alim = s.computeOnServer(sv -> {
			ist(sv).altin = 20000;
			kur(sv);
			double alindi = Dukkan.satinAl(oyuncu(sv), "kara_muhur") == null ? 1 : 0;
			return new double[] {alindi, st(sv).ap()}; // YG ölçümü eşyanın kendi 15 YG'sinden sonra
		});
		fiskiye(false);
		int k = kukla(0, 3);
		double[] r1 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double ap0 = alim[1];
			// Öldürme: kuklayı öldür (AFTER_DEATH → Katilim → Şan +2)
			Hasar.ver(p, kuklaVarlik(sv, k), 5000, Hasar.Tur.GERCEK, false);
			int oldurme = EsyaPasifleriTank.san(p);
			LivingEntity olu = kuklaVarlik(sv, k);
			EsyaPasifleriTank.katilim(p, olu == null ? Kukla.koy(sv.overworld(), p.position().add(0, 0, 6), 0, Takimlar.KIRMIZI, false) : olu, false);
			int asist = EsyaPasifleriTank.san(p);
			double apYuk = st(sv).ap() - ap0;
			for (int i = 0; i < 6; i++) EsyaPasifleriTank.katilim(p, Kukla.koy(sv.overworld(), p.position().add(2, 0, 6), 0, Takimlar.KIRMIZI, false), true);
			int dolu = EsyaPasifleriTank.san(p);
			double apDolu = st(sv).ap() - ap0;
			return new double[] {alim[0], oldurme, asist, apYuk, dolu, apDolu};
		});
		fiskiye(true);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			// Yükseltme: Kara Mühür → Ruh Hırsızı (1150 altın), yük taşınır
			int altin0 = ist(sv).altin;
			String h2 = Dukkan.satinAl(p, "ruh_hirsizi");
			int ucret = altin0 - ist(sv).altin;
			int yukselt = EsyaPasifleriTank.san(p);
			double hiz = st(sv).bonus("hareket");
			double apRuh = st(sv).bonus("ap");
			// Ölüm: 10 yük gider
			AbilityManager.oyuncuOldu(p);
			int olum = EsyaPasifleriTank.san(p);
			double hizOlum = st(sv).bonus("hareket");
			// Satış: yük silinir
			for (int i = 0; i < 5; i++) EsyaPasifleriTank.katilim(p, Kukla.koy(sv.overworld(), p.position().add(-2, 0, 6), 0, Takimlar.KIRMIZI, false), true);
			int satOnce = EsyaPasifleriTank.san(p);
			Dukkan.sat(p, ist(sv).esyalar.indexOf("ruh_hirsizi"));
			int sat = EsyaPasifleriTank.san(p);
			return new double[] {h2 == null ? 1 : 0, ucret, yukselt, hiz, apRuh, olum, hizOlum, satOnce, sat};
		});
		fiskiye(false);
		double[] r = new double[15];
		System.arraycopy(r1, 0, r, 0, 6);
		System.arraycopy(r2, 0, r, 6, 9);
		temizle();
		kontrol("Kara Muhur alindi", r[0], r[0] == 1);
		kontrol("San: oldurme +2 yuk", r[1], r[1] == 2);
		kontrol("San: asist +1 yuk, yuk basina 4 YG (3 yuk = 12)", r[3], r[2] == 3 && Math.abs(r[3] - 12) < 0.01);
		kontrol("San: Kara Muhur'de en fazla 10 yuk (40 YG)", r[4], r[4] == 10 && Math.abs(r[5] - 40) < 0.01);
		kontrol("Ruh Hirsizi: 1150 altina yukseltildi, 10 yuk tasindi", r[7], r[6] == 1 && r[7] == 1150 && r[8] == 10);
		kontrol("Ruh Hirsizi: 10 yukte +%10 hareket, YG 20 + 10x5", r[10], Math.abs(r[9] - 0.10) < 1e-6 && Math.abs(r[10] - 70) < 0.01);
		kontrol("San: olunce 10 yuk gider, hiz bonusu kalkar", r[11], r[11] == 0 && Math.abs(r[12]) < 1e-6);
		kontrol("San: satinca yuk silinir", r[14], r[13] == 20 && r[14] == 0);
	}

	// --- Hiçlik Kabuğu ---------------------------------------------------------------------------------------------------

	private void hiclik() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "hiclik_kabugu");
			EsyaPasifleri.Durum ed = EsyaPasifleri.durum(p);
			long simdi = p.level().getGameTime();
			ed.sonSampiyonSavasi = simdi;
			ed.savasBaslangic = simdi - 60; // 3 sn savaş: 3 yük
			return new double[] {st(sv).bonusZirh(), st(sv).bonus("buyuDirenci")};
		});
		c.waitTicks(2);
		double[] uc = s.computeOnServer(sv -> new double[] {st(sv).bonusZirh(), st(sv).bonus("buyuDirenci")});
		s.runOnServer(sv -> {
			EsyaPasifleri.Durum ed = EsyaPasifleri.durum(oyuncu(sv));
			long simdi = oyuncu(sv).level().getGameTime();
			ed.sonSampiyonSavasi = simdi;
			ed.savasBaslangic = simdi - 100; // 5 sn: dolu
		});
		c.waitTicks(2);
		double[] bes = s.computeOnServer(sv -> new double[] {st(sv).bonusZirh(), st(sv).bonus("buyuDirenci")});
		c.waitTicks(3 * 20 + 5); // savaş biter (3 sn)
		double[] bitti = s.computeOnServer(sv -> new double[] {st(sv).bonusZirh(), st(sv).bonus("buyuDirenci")});
		kontrol("Hiclik Kabugu: 3 yukte bonus yok (45 zirh / 45 BD)", uc[0], Math.abs(uc[0] - 45) < 0.01 && Math.abs(uc[1] - 45) < 0.01 && r[0] == 45);
		kontrol("Hiclik Kabugu: 5 yukte bonus zirh/BD +%30 (58.5)", bes[0], Math.abs(bes[0] - 58.5) < 0.01 && Math.abs(bes[1] - 58.5) < 0.01);
		kontrol("Hiclik Kabugu: savas bitince bonus kalkar", bitti[0], Math.abs(bitti[0] - 45) < 0.01 && Math.abs(bitti[1] - 45) < 0.01);
	}

	// --- Şenlik Borusu -------------------------------------------------------------------------------------------------

	private void senlik() {
		temizle();
		int k = kukla(0, 3);
		int dost = dostKukla(2, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "senlik_borusu");
			// Dost kuklayı yavaşlatmak tetiklemez
			Baglam.icinde(p, () -> KitleKontrol.yavaslat(kuklaVarlik(sv, dost), 40, 0.3));
			long dostSonra = EsyaPasifleriTank.durum(p).senlikBitis;
			double hiz0 = st(sv).bonus("hareketDuz");
			Baglam.icinde(p, () -> KitleKontrol.yavaslat(kuklaVarlik(sv, k), 40, 0.3));
			long simdi = p.level().getGameTime();
			return new double[] {dostSonra, EsyaPasifleriTank.durum(p).senlikBitis - simdi, st(sv).bonus("hareketDuz") - hiz0};
		});
		c.waitTicks(12);
		double as = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		kontrol("Senlik: dostu yavaslatmak tetiklemez", r[0], r[0] < 0);
		kontrol("Senlik: rakip sampiyonu yavaslatinca 8 sn (yakin), +20 hareket", r[1], r[1] == 160 && Math.abs(r[2] - 20) < 0.01);
		kontrol("Senlik: aura +%30 saldiri hizi (yakin)", as, Math.abs(as - 0.3) < 1e-6);
		// Uzak menzil: 4 sn (maçta şampiyon değişmez: uzak menzilli sahte sahip, Kâşif)
		double[] uzak = s.computeOnServer(sv -> {
			FakePlayer f = sahte(sv, "mavi", 0x0e5a23);
			AbilityManager.sampiyonSec(f, ChampionRegistry.get("kasif"));
			StatMotoru.uygula(f, AbilityManager.durum(f).statlar);
			EsyaPasifleri.guncelle(f, List.of("senlik_borusu"));
			Statlar fs = AbilityManager.durum(f).statlar;
			double h0 = fs.bonus("hareketDuz");
			Baglam.icinde(f, () -> KitleKontrol.sersemlet(kuklaVarlik(sv, k), 20));
			double sn = EsyaPasifleriTank.durum(f).senlikBitis - f.level().getGameTime();
			double h = fs.bonus("hareketDuz") - h0;
			EsyaPasifleri.guncelle(f, List.of());
			kadroya(f, null);
			return new double[] {sn, h, fs.veri.yakin() ? 1 : 0};
		});
		kontrol("Senlik: uzak menzil 4 sn (sersemletme de tetikler), +20 hareket", uzak[0], uzak[0] == 80 && Math.abs(uzak[1] - 20) < 0.01 && uzak[2] == 0);
		s.runOnServer(sv -> {
			kur(sv);
			st(sv).geciciKaldir("senlikHiz");
		});
		temizle();
	}

	// --- Şövalye Andı ----------------------------------------------------------------------------------------------------

	private void sovalyeAndi() {
		temizle();
		s.runCommand("tp @p 25.5 -60 25.5 0 10");
		c.waitTicks(3);
		int dost = dostKukla(0, 3);
		c.waitTicks(3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "sovalye_andi");
			p.setHealth(p.getMaxHealth());
			LivingEntity d = kuklaVarlik(sv, dost);
			String h = EsyaPasifleri.kullan(p, "sovalye_andi");
			boolean bagli = EsyaPasifleriTank.layik(p) == d;
			String h2 = EsyaPasifleri.kullan(p, "sovalye_andi"); // bekleme
			FakePlayer f = sahte(sv, "kirmizi", 0x0e5a21);
			float pOnce = p.getHealth() + p.getAbsorptionAmount();
			float dOnce = d.getHealth();
			double beklenenP = Hasar.sonMiktar(f, p, 300 * 0.14, Hasar.Tur.FIZIKSEL);
			double beklenenD = Hasar.sonMiktar(f, d, 300 * 0.86, Hasar.Tur.FIZIKSEL);
			Hasar.ver(f, d, 300, Hasar.Tur.FIZIKSEL, false); // dost kukla yarım canla (500) durur
			double pKayip = pOnce - (p.getHealth() + p.getAbsorptionAmount());
			double dKayip = dOnce - d.getHealth();
			// Gerçek hasar yönlendirilmez
			pOnce = p.getHealth();
			dOnce = d.getHealth();
			Hasar.ver(f, d, 50, Hasar.Tur.GERCEK, false);
			double gercekP = pOnce - p.getHealth(), gercekD = dOnce - d.getHealth();
			// Eşik: canı %30'un altındaki sahip almaz
			p.setHealth(p.getMaxHealth() * 0.25F);
			pOnce = p.getHealth();
			dOnce = d.getHealth();
			Hasar.ver(f, d, 100, Hasar.Tur.BUYU, false);
			double esikP = pOnce - p.getHealth(), esikD = dOnce - d.getHealth();
			kadroya(f, null);
			return new double[] {h == null ? 1 : 0, bagli ? 1 : 0, h2 != null && h2.contains("hazir_degil") ? 1 : 0, pKayip, beklenenP, dKayip,
					beklenenD, gercekP, gercekD, esikP, esikD};
		});
		kontrol("Sovalye Andi: nisangahtaki dost kukla Layik secildi", r[0], r[0] == 1 && r[1] == 1);
		kontrol("Sovalye Andi: 60 sn bekleme", r[2], r[2] == 1);
		kontrol("Fedakarlik: dostun hasarinin %14'u sahibe (direnc oncesi)", r[3], Math.abs(r[3] - r[4]) < 0.05 && r[4] > 1);
		kontrol("Fedakarlik: dost %86'sini alir", r[5], Math.abs(r[5] - r[6]) < 0.05);
		kontrol("Fedakarlik: gercek hasar yonlendirilmez", r[7], Math.abs(r[7]) < 0.01 && Math.abs(r[8] - 50) < 0.05);
		kontrol("Fedakarlik: sahibin cani %30'un altindayken yonlendirme yok", r[9], Math.abs(r[9]) < 0.01 && r[10] > 1);
		// İyileşme: Layık dostun şampiyonlara verdiği hasarın %12'si; bağlı sahip başkasına Layık olamaz
		int dusman = kukla(4, 3);
		double[] iy = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			FakePlayer a = sahte(sv, "mavi", 0x0e5a22);
			a.snapTo(p.getX() + 1, p.getY(), p.getZ(), 0, 0);
			String bag = EsyaPasifleriTank.andBagla(p, a);
			String ters = EsyaPasifleriTank.andBagla(a, p); // p'nin kendi bağı var: Layık olamaz
			p.setHealth(p.getMaxHealth() * 0.5F);
			float once = p.getHealth();
			LivingEntity e = kuklaVarlik(sv, dusman);
			float eOnce = e.getHealth();
			Hasar.ver(a, e, 400, Hasar.Tur.BUYU, false);
			double verilen = eOnce - e.getHealth();
			double iyiles = p.getHealth() - once;
			kadroya(a, null);
			return new double[] {bag == null ? 1 : 0, ters != null && ters.contains("and_bagli") ? 1 : 0, verilen, iyiles};
		});
		kontrol("And: sahte dost Layik, bagli sahip baskasina Layik olamaz", iy[1], iy[0] == 1 && iy[1] == 1);
		kontrol("Fedakarlik: dostun sampiyona hasarinin %12'si kadar iyilesme", iy[3], iy[2] > 10 && Math.abs(iy[3] - iy[2] * 0.12) < 0.1);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Kırağı Sancağı -----------------------------------------------------------------------------------------------

	private void kiragi() {
		temizle();
		int k = kukla(0, 3); // 3 blok < 350 birim (6.25 blok)
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "kiragi_sancagi");
			EsyaPasifleri.yetenekKullanildi(p, 0); // ulti değil
			long q = EsyaPasifleriTank.durum(p).zekeHazir;
			EsyaPasifleri.yetenekKullanildi(p, 3);
			return new double[] {st(sv).bonus("ultiYetenekHizi"), q, EsyaPasifleriTank.durum(p).zekeHazir - p.level().getGameTime()};
		});
		c.waitTicks(3);
		double[] basla = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			return new double[] {EsyaPasifleriTank.durum(p).zekeBitis - p.level().getGameTime(), kayip(sv, k)};
		});
		c.waitTicks(20);
		double[] sonra = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double yav = KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, k));
			EsyaPasifleri.yetenekKullanildi(p, 3); // bekleme (45 sn)
			return new double[] {kayip(sv, k), yav, EsyaPasifleriTank.durum(p).zekeHazir};
		});
		double sn = sonra[0] - basla[1];
		kontrol("Kiragi Sancagi: +15 ulti hizi", r[0], Math.abs(r[0] - 15) < 1e-6);
		kontrol("Kiragi: yalniz ulti tetikler; ulti sonrasi 5 sn hazir", r[2], r[1] < 0 && r[2] == 100);
		kontrol("Kiragi: rakip sampiyon 350 birimde -> firtina hemen basladi (5 sn)", basla[0], basla[0] > 90 && basla[0] <= 100);
		kontrol("Kiragi: 1 sn'de ~30 buyu hasari, %30 yavaslatma", sn, sn >= 22 && sn <= 38 && Math.abs(sonra[1] - 0.3) < 1e-6);
		kontrol("Kiragi: 45 sn bekleme (yeniden ulti tetiklemez)", sonra[2], sonra[2] < 0);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Batık Gemi Zırhı ------------------------------------------------------------------------------------------------

	private void batik() {
		temizle();
		s.runCommand("tp @p 25.5 -60 25.5 0 10");
		c.waitTicks(3);
		s.runOnServer(sv -> {
			kur(sv, "batik_zirh");
			EsyaPasifleriTank.durum(oyuncu(sv)).ivme = 0;
		});
		c.waitTicks(2);
		String ad = gercekAd(s);
		for (int i = 0; i < 20; i++) {
			s.runCommand("execute as " + ad + " at @s run tp @s ~0.3 ~ ~");
			c.waitTick();
		}
		double[] hareket = s.computeOnServer(sv -> new double[] {EsyaPasifleriTank.durum(oyuncu(sv)).ivme, st(sv).bonus("yavaslamaDirenci")});
		kontrol("Gemi Batiran: 1 sn harekette ~25 ivme yuku (4 sn'de 100)", hareket[0], hareket[0] >= 18 && hareket[0] <= 27);
		kontrol("Batmaz: %15 yavaslama direnci", hareket[1], Math.abs(hareket[1] - 0.15) < 1e-6);
		c.waitTicks(10);
		double dur = s.computeOnServer(sv -> EsyaPasifleriTank.durum(oyuncu(sv)).ivme);
		kontrol("Gemi Batiran: dururken yuk artmaz", dur, Math.abs(dur - hareket[0]) < 0.01);
		int k = kukla(0, 2);
		s.runOnServer(sv -> EsyaPasifleriTank.durum(oyuncu(sv)).ivme = 0);
		c.waitTicks(3);
		double hiz0 = s.computeOnServer(sv -> st(sv).bonus("hareketDuz"));
		s.runOnServer(sv -> EsyaPasifleriTank.durum(oyuncu(sv)).ivme = 100);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double hiz = st(sv).bonus("hareketDuz") - hiz0;
			LivingEntity e = kuklaVarlik(sv, k);
			EsyaPasifleri.isabetEtkileri(p, e, false); // isabet ama normal vuruş değil: harcanmaz
			double y1 = EsyaPasifleriTank.durum(p).ivme;
			float once = e.getHealth();
			double beklenen = Hasar.sonMiktar(p, e, 40 + st(sv).temelAd(), Hasar.Tur.FIZIKSEL);
			EsyaPasifleri.isabetEtkileri(p, e, true);
			return new double[] {hiz, y1, once - e.getHealth(), beklenen, EsyaPasifleriTank.durum(p).ivme};
		});
		kontrol("Gemi Batiran: 100 yukte +20 hareket", r[0], Math.abs(r[0] - 20) < 0.01);
		kontrol("Gemi Batiran: normal vurus olmayan isabet yuku harcamaz", r[1], r[1] == 100);
		kontrol("Gemi Batiran: vurus 40 + %100 temel SG fiziksel, yuk sifirlanir", r[2], Math.abs(r[2] - r[3]) < 0.05 && r[4] == 0);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Alacakaranlık ---------------------------------------------------------------------------------------------------

	private void alacakaranlik() {
		temizle();
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "alacakaranlik", "acemi_migferi");
			Minyon m = minyon(sv, 2);
			p.setHealth(p.getMaxHealth() * 0.5F);
			EsyaPasifleri.yetenekKullanildi(p, 0);
			float can = m.getHealth(), pc = p.getHealth();
			EsyaPasifleri.isabetEtkileri(p, m, true);
			double ilk = can - m.getHealth();
			double iy = p.getHealth() - pc;
			double beklenen = Hasar.sonMiktar(p, m, 0.75 * st(sv).temelAd() + 0.10 * st(sv).ap(), Hasar.Tur.BUYU) + Hasar.azalt(5, m.zirh());
			double beklenenIy = 0.10 * st(sv).ap() + 0.03 * st(sv).bonusCan();
			return new double[] {ilk, beklenen, iy, beklenenIy, m.getId(), m.getHealth(), Hasar.azalt(5, m.zirh())};
		});
		c.waitTicks(8);
		double[] tekrar = s.computeOnServer(sv -> {
			Minyon m = (Minyon) sv.overworld().getEntity((int) r[4]);
			double t = r[5] - m.getHealth();
			// Bekleme: hemen ikinci yetenek + vuruş güçlenmez (1.5 sn)
			EsyaPasifleri.yetenekKullanildi(oyuncu(sv), 0);
			float can = m.getHealth();
			EsyaPasifleri.isabetEtkileri(oyuncu(sv), m, true);
			double ikinci = can - m.getHealth();
			m.discard();
			return new double[] {t, ikinci};
		});
		kontrol("Alacakaranlik: guclu vurus %75 temel SG + %10 YG buyu (+ Odak 5)", r[0], Math.abs(r[0] - r[1]) < 0.05);
		kontrol("Alacakaranlik: %10 YG + bonus canin %3'u iyilesme", r[2], Math.abs(r[2] - r[3]) < 0.05 && r[3] > 10);
		kontrol("Alacakaranlik: 0.2 sn sonra isabet etkileri tekrar (Odak +5)", tekrar[0], Math.abs(tekrar[0] - r[6]) < 0.05);
		kontrol("Alacakaranlik: 1.5 sn bekleme (ikinci vurus yalniz Odak)", tekrar[1], Math.abs(tekrar[1] - r[6]) < 0.05);
		s.runOnServer(sv -> kur(sv));
	}

	// --- Canlı Koşum -----------------------------------------------------------------------------------------------------

	private void canliKosum() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "canli_kosum");
			Statlar st = st(sv);
			EsyaPasifleri.durum(p).hayatHazir = 0;
			p.setHealth(p.getMaxHealth());
			double can0 = st.bonus("can");
			EsyaPasifleri.hayatCizgisi(p, p.getMaxHealth() * 0.1); // eşiğin üstü: tetiklemez
			double ust = st.bonus("can") - can0;
			p.setHealth(p.getMaxHealth() * 0.4F);
			EsyaPasifleri.hayatCizgisi(p, p.getMaxHealth() * 0.2);
			double bonus = st.bonus("can") - can0;
			double beklenen = LolVeri.seviyeArasi(100, 300, st.seviye);
			long bitis = EsyaPasifleriTank.durum(p).kosumBitis;
			EsyaPasifleri.hayatCizgisi(p, p.getMaxHealth() * 0.3); // bekleme
			long bitis2 = EsyaPasifleriTank.durum(p).kosumBitis;
			return new double[] {ust, bonus, beklenen, bitis - p.level().getGameTime(), bitis2 - bitis, st.sebat(), st.bonus("hareket"),
					p.getAttributeValue(Attributes.SCALE), p.getHealth()};
		});
		c.waitTicks(20);
		double[] sonra = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double beklenen = LolVeri.seviyeArasi(100, 400, st(sv).seviye);
			return new double[] {p.getHealth(), beklenen};
		});
		kontrol("Canli Kosum: esigin ustunde tetiklemez", r[0], Math.abs(r[0]) < 0.01);
		kontrol("Canli Kosum: 5 sn bonus can (100-300, seviyeye gore)", r[1], Math.abs(r[1] - r[2]) < 0.01 && r[3] == 100);
		kontrol("Canli Kosum: %25 sebat, +%10 hareket, %15 buyume", r[5], Math.abs(r[5] - 0.25) < 1e-6 && Math.abs(r[6] - 0.10) < 1e-6
				&& Math.abs(r[7] - 1.15) < 1e-6);
		kontrol("Canli Kosum: 90 sn bekleme (ikinci kez tetiklemez)", r[4], r[4] == 0);
		kontrol("Canli Kosum: 1 sn'de yenilenmenin ~1/5'i", sonra[0] - r[8], sonra[0] - r[8] >= sonra[1] * 0.18);
		s.runOnServer(sv -> kur(sv));
		c.waitTicks(100); // bonus can / boyut söner
	}

	// --- Fırtına Akını ---------------------------------------------------------------------------------------------------

	private void firtinaAkini() {
		temizle();
		int k = kukla(0, 3);
		int yan = kukla(3, 3);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "firtina_akini");
			EsyaPasifleriTank.durum(p).saganakHazir = 0;
			LivingEntity e = kuklaVarlik(sv, k);
			Hasar.ver(p, e, e.getMaxHealth() * 0.2, Hasar.Tur.GERCEK, false); // %20: yetmez
			int az = EsyaPasifleriTank.saganakSayisi();
			Hasar.ver(p, e, e.getMaxHealth() * 0.06, Hasar.Tur.GERCEK, false); // 2.5 sn içinde toplam %26
			int tamam = EsyaPasifleriTank.saganakSayisi();
			Hasar.ver(p, e, e.getMaxHealth() * 0.3, Hasar.Tur.GERCEK, false); // bekleme: yeni sağanak yok
			return new double[] {az, tamam, EsyaPasifleriTank.saganakSayisi(), e.getHealth(),
					Hasar.sonMiktar(p, e, 125 + 0.1 * st(sv).ap(), Hasar.Tur.BUYU)};
		});
		c.waitTicks(30);
		double erken = s.computeOnServer(sv -> (double) kuklaVarlik(sv, k).getHealth());
		c.waitTicks(15);
		double[] vurdu = s.computeOnServer(sv -> new double[] {kuklaVarlik(sv, k).getHealth(), EsyaPasifleriTank.saganakSayisi()});
		kontrol("Firtina Akini: %20 can hasari Saganak acmaz", r[0], r[0] == 0);
		kontrol("Firtina Akini: 2.5 sn'de %25 -> Saganak (30 sn bekleme)", r[1], r[1] == 1 && r[2] == 1);
		kontrol("Saganak: 2 sn dolmadan vurmaz", r[3] - erken, Math.abs(r[3] - erken) < 0.01);
		kontrol("Saganak: 2 sn sonra 125 + %10 YG buyu hasari", r[3] - vurdu[0], Math.abs(r[3] - vurdu[0] - r[4]) < 0.05 && vurdu[1] == 0);
		// Hedef çarpmadan ölürse: 600 birimdeki rakip şampiyonlar aynı hasarı alır
		double[] olum = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			EsyaPasifleriTank.durum(p).saganakHazir = 0;
			LivingEntity e = kuklaVarlik(sv, k), y = kuklaVarlik(sv, yan);
			y.setHealth(y.getMaxHealth());
			float yOnce = y.getHealth();
			Hasar.ver(p, e, e.getMaxHealth() * 0.3, Hasar.Tur.GERCEK, false);
			Hasar.ver(p, e, e.getMaxHealth() * 5, Hasar.Tur.GERCEK, false);
			return new double[] {yOnce, Hasar.sonMiktar(p, y, 125 + 0.1 * st(sv).ap(), Hasar.Tur.BUYU)};
		});
		c.waitTicks(3);
		double yanKayip = s.computeOnServer(sv -> (double) (olum[0] - kuklaVarlik(sv, yan).getHealth()));
		kontrol("Saganak: hedef olunce yandaki rakip ayni hasari alir", yanKayip, Math.abs(yanKayip - olum[1]) < 0.05);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Acemi Miğferi, Doldurulabilir İksir ---------------------------------------------------------------------------

	private void migferVeIksir() {
		fiskiye(false);
		double[] r0 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "acemi_migferi");
			double can = st(sv).bonus("can"), zirh = st(sv).bonusZirh(), bd = st(sv).bonus("buyuDirenci");
			Minyon m = minyon(sv, 2);
			float once = m.getHealth();
			EsyaPasifleri.isabetEtkileri(p, m, true);
			double odak = once - m.getHealth(), beklenen = Hasar.azalt(5, m.zirh());
			m.discard();
			kur(sv);
			return new double[] {can, zirh, bd, odak, beklenen};
		});
		fiskiye(true);
		String alim = s.computeOnServer(sv -> {
			ist(sv).altin = 1000;
			return String.valueOf(Dukkan.satinAl(oyuncu(sv), "dolan_iksir"));
		});
		fiskiye(false);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			String h = "null".equals(alim) ? null : alim;
			int yuva = ist(sv).esyalar.indexOf("dolan_iksir");
			int adet = ist(sv).adetler[yuva];
			p.setHealth(p.getMaxHealth() * 0.5F);
			String k1 = Dukkan.kullan(p, yuva);
			int adet1 = ist(sv).adetler[yuva];
			String k2 = Dukkan.kullan(p, yuva); // iksir sürerken ikincisi içilmez
			return new double[] {h == null ? 1 : 0, adet, k1 == null ? 1 : 0, adet1,
					k2 != null && k2.contains("iksir_etkisinde") ? 1 : 0, p.getHealth(), yuva};
		});
		double[] r = new double[12];
		System.arraycopy(r0, 0, r, 0, 5);
		System.arraycopy(r2, 0, r, 5, 7);
		kontrol("Acemi Migferi: 150 can, 8 zirh, 8 BD", r[0], r[0] == 150 && r[1] == 8 && r[2] == 8);
		kontrol("Acemi Migferi: minyona vurus +5 fiziksel", r[3], Math.abs(r[3] - r[4]) < 0.05);
		kontrol("Doldurulabilir Iksir: alindi, 2 sarj", r[6], r[5] == 1 && r[6] == 2);
		kontrol("Doldurulabilir Iksir: icildi (1 sarj), iksir surerken ikincisi icilmez", r[8], r[7] == 1 && r[8] == 1 && r[9] == 1);
		c.waitTicks(24);
		int yuva = (int) r[11];
		double[] sonra = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			double iy = p.getHealth() - r[10];
			ist(sv).adetler[yuva] = 0;
			String bos = Dukkan.kullan(p, yuva);
			return new double[] {iy, bos != null && bos.contains("sarj_yok") ? 1 : 0, ist(sv).esyalar.get(yuva).equals("dolan_iksir") ? 1 : 0};
		});
		// 1.2 sn: 100/12 sn × 1.2 = 10 (doğal yenilenme de az ekler)
		kontrol("Doldurulabilir Iksir: 12 sn'de 100 can (1.2 sn'de ~10)", sonra[0], sonra[0] >= 9 && sonra[0] <= 14);
		kontrol("Doldurulabilir Iksir: sarj bitince yuvada kalir, icilmez", sonra[1], sonra[1] == 1 && sonra[2] == 1);
		s.runCommand("tp @p 0.5 -60 0.5 0 10"); // fıskiye: dolar
		c.waitTicks(25);
		double[] dolum = s.computeOnServer(sv -> {
			int adet = ist(sv).adetler[yuva];
			int altin = ist(sv).altin;
			String h = Dukkan.sat(oyuncu(sv), yuva);
			return new double[] {adet, h == null ? ist(sv).altin - altin : -1, ist(sv).esyalar.get(yuva).isEmpty() ? 1 : 0};
		});
		kontrol("Doldurulabilir Iksir: fiskiyede 2 sarja dolar", dolum[0], dolum[0] == 2);
		kontrol("Doldurulabilir Iksir: tek seferde 60 altina satilir", dolum[1], dolum[1] == 60 && dolum[2] == 1);
		s.runCommand("tp @p 25.5 -60 25.5 0 10");
		c.waitTicks(3);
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

	/** Oyuncunun önünde kırmızı bir minyon (yerinde durur). */
	private static Minyon minyon(MinecraftServer sv, double uzaklik) {
		ServerPlayer p = oyuncu(sv);
		Minyon m = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
		m.snapTo(p.getX() + uzaklik, p.getY(), p.getZ(), 0, 0);
		m.setNoAi(true);
		return m;
	}

	/** Sahte şampiyon (Taş Dev; dünyaya eklenmez), maç kadrosunda verilen takımda. */
	private static FakePlayer sahte(MinecraftServer sv, String takim, int no) {
		FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(new UUID(0, no), "TankSahte" + no));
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
