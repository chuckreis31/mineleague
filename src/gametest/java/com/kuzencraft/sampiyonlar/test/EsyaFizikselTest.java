package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.DukkanKurali;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleriFiziksel;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Fiziksel eşyalar (M1, LoL 16.23): her eşya için tarif fiyatı (parçalar + birleştirme ücreti), satın alma, LoL "Limited to 1"
 * grupları (Ölümcül, Hayat Çizgisi, Cıva, Hidra, Acemi; tek efsanevi; sunucu = istemci kuralı), ölümcüllük ve zırh delme,
 * Devlerin Düşüşü, Büyütme, Gizemli Nişan, Kıtlık, Ziyafet, Ağır Yara, Acıyı Yok Say + Meydan Okuma, Büyü Yutan / Kara Ağız
 * kalkanı, Bozma (yetenek ve kitle kontrol engeli, bekleme yeniden başlar), Cıva (gerçek 5 tuşuyla, sersemken; bastırmada
 * değil), Hilal Baltası (Yarma + Hilal) ve Titan Baltası (Yarma + Titan Hilali). Hedefler antrenman kuklası; zırhlı / statlı
 * hedef gereken ölçümlerde sahte kırmızı şampiyon (Taş Dev). Dükkânın Tüm Eşyalar sekmesinde yeni eşyalar listelenir.
 */
public class EsyaFizikselTest extends TestTabani {
	/** LoL birleştirme ücretleri (Data Dragon 16.23.1 gold.base) ve toplam fiyatlar. */
	private static final Map<String, int[]> FIYAT = new LinkedHashMap<>();

	static {
		FIYAT.put("acemi_yayi", new int[] {400, 400});
		FIYAT.put("fisilti_kilici", new int[] {750, 1450});
		FIYAT.put("celik_muhur", new int[] {150, 1100});
		FIYAT.put("civa_kusagi", new int[] {900, 1300});
		FIYAT.put("buyu_yutan", new int[] {200, 1300});
		FIYAT.put("cellat_cagrisi", new int[] {450, 800});
		FIYAT.put("tirtikli_hancer", new int[] {300, 1000});
		FIYAT.put("hilal_baltasi", new int[] {500, 1200});
		FIYAT.put("dev_deviren", new int[] {550, 3300});
		FIYAT.put("olum_dansi", new int[] {275, 3300});
		FIYAT.put("civa_palasi", new int[] {125, 3200});
		FIYAT.put("kara_agiz", new int[] {750, 3100});
		FIYAT.put("olum_hatirasi", new int[] {150, 3000});
		FIYAT.put("gece_kilici", new int[] {850, 3000});
		FIYAT.put("bitmez_aclik", new int[] {825, 3100});
		FIYAT.put("buyulu_durbun", new int[] {275, 2800});
		FIYAT.put("titan_baltasi", new int[] {50, 3300});
	}

	public EsyaFizikselTest() {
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
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif")); // uzak menzilli: uzak menzil değerleri ölçülür
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @p 0.5 -60 0.5 0 0");
			c.waitTicks(3);

			fiyatlar();
			gruplar();
			delme();
			s.runCommand("tp @p 25.5 -60 25.5 0 0"); // fıskiye iyileştirmesi ölçümleri bozmasın
			c.waitTicks(3);
			devVeDurbun();
			aclikVeYara();
			olumDansi();
			buyuYutan();
			bozma();
			civa();
			hidra();
			dukkanEkrani();

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			double kalan = s.computeOnServer(sv -> st(sv).bonus("yuzdeZirhDelme") + st(sv).bonus("olumculluk") + st(sv).bonus("menzil"));
			kontrol("mac sonu: esya bonuslari kalkti", kalan, Math.abs(kalan) < 0.001);
			temizle();
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		bitir("Fiziksel eşya");
	}

	// --- Fiyat ve tarif ---------------------------------------------------------------------------------------------

	private void fiyatlar() {
		String hata = s.computeOnServer(sv -> {
			StringBuilder sb = new StringBuilder();
			List<String> bos = Arrays.asList("", "", "", "", "", "");
			for (Map.Entry<String, int[]> en : FIYAT.entrySet()) {
				String id = en.getKey();
				List<String> parcalar = DukkanKurali.parcalari(id);
				List<String> sahip = new ArrayList<>(bos);
				for (int i = 0; i < parcalar.size(); i++) sahip.set(i, parcalar.get(i));
				int toplam = Dukkan.fiyat(id, bos), birlestirme = Dukkan.fiyat(id, sahip);
				int parcaToplami = 0;
				for (String p : parcalar) parcaToplami += LolVeri.esya(p).get("altin").getAsInt();
				if (toplam != en.getValue()[1] || birlestirme != en.getValue()[0] || parcaToplami + birlestirme != toplam) {
					sb.append(id).append(' ').append(toplam).append('/').append(birlestirme).append(' ');
				}
			}
			return sb.toString();
		});
		kontrol("17 esya: toplam fiyat ve birlestirme ucreti LoL ile ayni, parcalar + ucret = fiyat " + hata, hata.length(), hata.isEmpty());
		// İç içe: Uzun Kılıç varken Dev Deviren = 3300 - 350
		int ic = s.computeOnServer(sv -> Dukkan.fiyat("dev_deviren", Arrays.asList("uzun_kilic", "", "", "", "", "")));
		kontrol("ic ice tarif: Uzun Kilic varken Dev Deviren 2950", ic, ic == 2950);
	}

	// --- Satın alma ve gruplar ------------------------------------------------------------------------------------

	private void gruplar() {
		String[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv);
			ist(sv).altin = 50000;
			double ad0 = st(sv).bonus("ad"), kr0 = st(sv).bonus("kritik"), sh0 = st(sv).bonus("saldiriHizi"), cc0 = st(sv).bonus("tumCanCalma");
			List<String> sonuc = new ArrayList<>();
			// Dev Deviren parçalarıyla: 550 öder, tek yuva
			Dukkan.satinAl(p, "fisilti_kilici");
			Dukkan.satinAl(p, "ogle_sadagi");
			int once = ist(sv).altin;
			sonuc.add(String.valueOf(Dukkan.satinAl(p, "dev_deviren")));
			sonuc.add(String.valueOf(once - ist(sv).altin));
			sonuc.add(String.valueOf(ist(sv).esyalar.subList(0, 6).stream().filter(x -> !x.isEmpty()).count()));
			sonuc.add(String.format(java.util.Locale.ROOT, "%.3f|%.3f|%.3f", st(sv).bonus("yuzdeZirhDelme"), st(sv).bonus("kritik") - kr0, st(sv).bonus("ad") - ad0));
			// Fatality: ikinci üye (Ölüm Hatırası, Fısıltı Kılıcı) reddedilir; dükkân kuralı istemciyle aynı (Kara Satır'ı M2 etiketler)
			sonuc.add(engel(sv, "olum_hatirasi"));
			sonuc.add(engel(sv, "fisilti_kilici"));
			sonuc.add(engel(sv, "olum_hatirasi"));
			sonuc.add(engel(sv, "dev_deviren")); // tek efsanevi
			// Hayat Çizgisi: Büyü Yutan → Kara Ağız olur (parça tüketilir); sonra Kalkanlı Yay / Büyü Yutan alınmaz
			kur(sv);
			Dukkan.satinAl(p, "buyu_yutan");
			sonuc.add(String.valueOf(Dukkan.satinAl(p, "kara_agiz")));
			sonuc.add(engel(sv, "buyu_yutan"));
			sonuc.add(engel(sv, "buyu_yutan"));
			// Cıva: Kuşak → Pala (tüketilir), sonra ikinci Kuşak alınmaz; Hidra: Hilal → Titan, sonra Hilal alınmaz
			kur(sv);
			Dukkan.satinAl(p, "civa_kusagi");
			sonuc.add(String.valueOf(Dukkan.satinAl(p, "civa_palasi")));
			sonuc.add(engel(sv, "civa_kusagi"));
			Dukkan.satinAl(p, "hilal_baltasi");
			sonuc.add(String.valueOf(Dukkan.satinAl(p, "titan_baltasi")));
			sonuc.add(engel(sv, "hilal_baltasi"));
			// Acemi grubu: Acemi Yayı'ndan sonra Acemi Kılıcı alınmaz; Acemi Yayı statları
			kur(sv);
			sonuc.add(String.valueOf(Dukkan.satinAl(p, "acemi_yayi")));
			sonuc.add(engel(sv, "acemi_yayi"));
			sonuc.add(String.format(java.util.Locale.ROOT, "%.3f|%.3f|%.3f", st(sv).bonus("ad") - ad0, st(sv).bonus("saldiriHizi") - sh0, st(sv).bonus("tumCanCalma") - cc0));
			kur(sv);
			return sonuc.toArray(new String[0]);
		});
		kontrol("Dev Deviren alindi: 550 altin, tek yuva", r[1], "null".equals(r[0]) && "550".equals(r[1]) && "1".equals(r[2]));
		kontrol("Dev Deviren statlari: %35 zirh delme, %25 kritik, +35 SG " + r[3], 0, "0.350|0.250|35.000".equals(r[3]));
		kontrol("Fatality: Olum Hatirasi, Fisilti Kilici reddedildi (sunucu = istemci)", 0,
				r[4].startsWith("grup") && r[5].startsWith("grup") && r[6].startsWith("grup"));
		kontrol("tek efsanevi: ikinci Dev Deviren reddedildi", 0, r[7].startsWith("tek"));
		kontrol("Lifeline: Buyu Yutan -> Kara Agiz alindi; sonra Buyu Yutan reddedildi", 0,
				"null".equals(r[8]) && r[9].startsWith("grup") && r[10].startsWith("grup"));
		kontrol("Civa: Kusak -> Pala alindi, ikinci Kusak reddedildi; Hidra: Hilal -> Titan alindi, Hilal reddedildi", 0,
				"null".equals(r[11]) && r[12].startsWith("grup") && "null".equals(r[13]) && r[14].startsWith("grup"));
		kontrol("Acemi: Acemi Yayi alindi (+7 SG, %15 SH, %1.5 her seyden can calma), Starter: ikinci Acemi Yayi reddedildi " + r[17], 0,
				"null".equals(r[15]) && r[16].startsWith("grup") && "7.000|0.150|0.015".equals(r[17]));
	}

	/**
	 * Satın almayı dener (sunucu) ve istemci kuralıyla karşılaştırır. @return "grup" / "tek" (doğru engel, iki taraf aynı),
	 * "alindi" (engel yok) ya da hata metni
	 */
	private static String engel(MinecraftServer sv, String id) {
		ServerPlayer p = oyuncu(sv);
		List<String> sahip = new ArrayList<>(ist(sv).esyalar.subList(0, 6));
		List<Integer> adet = new ArrayList<>();
		for (int i = 0; i < 6; i++) adet.add(ist(sv).adetler[i]);
		String istemci = DukkanKurali.engel(id, sahip, adet, "", false);
		String sunucu = Dukkan.satinAl(p, id);
		if (sunucu == null) return "alindi";
		if (!sunucu.equals(istemci)) return "farkli: " + sunucu + " / " + istemci;
		if (sunucu.contains("sinir_grubu")) return "grup";
		if (sunucu.contains("tek_efsanevi")) return "tek";
		return sunucu;
	}

	// --- Ölümcüllük, zırh delme -----------------------------------------------------------------------------------

	private void delme() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			FakePlayer f = sahte(sv);
			double zirh = AbilityManager.durum(f).statlar.zirh();
			kur(sv);
			double yok = Hasar.sonMiktar(p, f, 100, Hasar.Tur.FIZIKSEL);
			kur(sv, "tirtikli_hancer");
			double hancer = Hasar.sonMiktar(p, f, 100, Hasar.Tur.FIZIKSEL);
			kur(sv, "gece_kilici");
			double gece = Hasar.sonMiktar(p, f, 100, Hasar.Tur.FIZIKSEL);
			kur(sv, "dev_deviren");
			double dev = Hasar.sonMiktar(p, f, 100, Hasar.Tur.FIZIKSEL);
			kur(sv, "dev_deviren", "gece_kilici");
			double ikisi = Hasar.sonMiktar(p, f, 100, Hasar.Tur.FIZIKSEL);
			birak(f);
			kur(sv);
			return new double[] {zirh, yok, hancer, gece, dev, ikisi};
		});
		double z = r[0], olcek = r[1] / Hasar.azalt(100, z); // şampiyon hasar ayarı (Ayarlar) çarpanı
		kontrol("Tirtikli Hancer: 10 olumculluk (zirh " + Math.round(z) + " -> " + Math.round(z - 10) + ")", r[2],
				Math.abs(r[2] - olcek * Hasar.azalt(100, z - 10)) < 0.01);
		kontrol("Gece Kilici: 15 olumculluk", r[3], Math.abs(r[3] - olcek * Hasar.azalt(100, z - 15)) < 0.01);
		kontrol("Dev Deviren: %35 zirh delme", r[4], Math.abs(r[4] - olcek * Hasar.azalt(100, z * 0.65)) < 0.01);
		kontrol("once yuzde delme sonra olumculluk (LoL sirasi)", r[5], Math.abs(r[5] - olcek * Hasar.azalt(100, Math.max(0, z * 0.65 - 15))) < 0.01);
	}

	// --- Devlerin Düşüşü, Büyütme, Gizemli Nişan ------------------------------------------------------------------

	private void devVeDurbun() {
		int yakin = kukla(0, 1.2), uzak = kukla(0, 14);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			FakePlayer f = sahte(sv);
			Statlar fs = AbilityManager.durum(f).statlar;
			kur(sv, "dev_deviren");
			double bos = EsyaPasifleriFiziksel.cikisCarpani(p, f, false);
			fs.kaliciAyarla("can", "test", 750);
			double yarim = EsyaPasifleriFiziksel.cikisCarpani(p, f, false);
			fs.kaliciAyarla("can", "test", 3000);
			double tam = EsyaPasifleriFiziksel.cikisCarpani(p, f, true);
			birak(f);
			kur(sv, "buyulu_durbun");
			LivingEntity ky = kuklaVarlik(sv, yakin), ku = kuklaVarlik(sv, uzak);
			double durbunYakin = EsyaPasifleriFiziksel.cikisCarpani(p, ky, true);
			double durbunUzak = EsyaPasifleriFiziksel.cikisCarpani(p, ku, true);
			double durbunYetenek = EsyaPasifleriFiziksel.cikisCarpani(p, ku, false);
			// Hasar hattında: uzak kuklaya normal vuruş ×1.10
			float can = ku.getHealth();
			Hasar.ver(p, ku, 100, Hasar.Tur.FIZIKSEL, true);
			double vurus = can - ku.getHealth(), beklenen = Hasar.sonMiktar(p, ku, 100, Hasar.Tur.FIZIKSEL) * 1.10;
			// Gizemli Nişan: hasar verdiğin şampiyon (kukla) ölünce +100 menzil
			double menzil0 = st(sv).bonus("menzil");
			Hasar.yetenek(p, ky, 5000, Hasar.Tur.GERCEK);
			double menzil1 = st(sv).bonus("menzil");
			double birim = Math.max(0, p.distanceTo(ky) - (p.getBbWidth() + ky.getBbWidth()) / 2) * LolVeri.birimBlok();
			return new double[] {bos, yarim, tam, durbunYakin, 1 + 0.1 * Math.min(1, birim / 500), durbunUzak, durbunYetenek, vurus, beklenen,
					menzil0, menzil1};
		});
		kontrol("Devlerin Dusus: bonus can 0 -> x1, 750 -> x1.075, 3000 -> x1.15 (1500'de tavan)", r[1],
				Math.abs(r[0] - 1) < 1e-6 && Math.abs(r[1] - 1.075) < 1e-6 && Math.abs(r[2] - 1.15) < 1e-6);
		kontrol("Buyutme: yakin kukla uzakliga gore", r[3], Math.abs(r[3] - r[4]) < 1e-6 && r[3] < 1.03);
		kontrol("Buyutme: 14 blok (>500 birim) x1.10, yetenege islemez", r[5], Math.abs(r[5] - 1.10) < 1e-6 && Math.abs(r[6] - 1) < 1e-6);
		kontrol("Buyutme hasar hattinda: normal vurus x1.10", r[7], Math.abs(r[7] - r[8]) < 0.05);
		kontrol("Gizemli Nisan: katilimda +100 menzil (8 sn)", r[10], Math.abs(r[10] - r[9] - 100) < 1e-6);
		temizle();
	}

	// --- Kıtlık, Ziyafet, Ağır Yara ---------------------------------------------------------------------------------

	private void aclikVeYara() {
		int k = kukla(0, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "bitmez_aclik");
			double haste = st(sv).bonus("yetenekHizi"), bonusAd = st(sv).bonusAd();
			double cc0 = st(sv).bonus("tumCanCalma") - 0.05; // eşyanın %5'i dışındaki kaynaklar
			Hasar.yetenek(p, kuklaVarlik(sv, k), 10, Hasar.Tur.FIZIKSEL);
			Hasar.yetenek(p, kuklaVarlik(sv, k), 5000, Hasar.Tur.GERCEK);
			double cc1 = st(sv).bonus("tumCanCalma") - cc0;
			// Ağır Yara: şampiyona fiziksel hasar → %40 (iyileşme 100 → 60); büyü hasarı uygulamaz. Dünyada olmayan sahte oyuncu
			// hasar almaz: eşyayı sahte rakip taşır, oyuncuya vurur
			kur(sv);
			FakePlayer f = sahte(sv);
			Statlar ps = st(sv);
			EsyaPasifleri.guncelle(f, List.of("cellat_cagrisi"));
			ps.geciciKaldir("agirYara");
			Hasar.yetenek(f, p, 30, Hasar.Tur.BUYU);
			double buyu = ps.bonus("iyilesmeAzaltma");
			Hasar.yetenek(f, p, 30, Hasar.Tur.FIZIKSEL);
			double fiz = ps.bonus("iyilesmeAzaltma");
			p.setHealth(p.getMaxHealth() - 300);
			float h0 = p.getHealth();
			p.heal(100);
			double iyi = p.getHealth() - h0;
			ps.geciciKaldir("agirYara");
			EsyaPasifleri.guncelle(f, List.of("olum_hatirasi"));
			Hasar.yetenek(f, p, 30, Hasar.Tur.FIZIKSEL);
			double hatira = ps.bonus("iyilesmeAzaltma");
			ps.geciciKaldir("agirYara");
			EsyaPasifleri.guncelle(f, List.of());
			birak(f);
			p.setHealth(p.getMaxHealth());
			return new double[] {haste, 5 + 0.10 * bonusAd, cc0, cc1, buyu, fiz, iyi, hatira};
		});
		kontrol("Kitlik: 5 + bonus SG'nin %10'u (uzak) yetenek hizi", r[0], Math.abs(r[0] - r[1]) < 1e-6 && r[0] > 11);
		kontrol("Ziyafet: katilimda %5 + %15 her seyden can calma", r[3], Math.abs(r[3] - 0.20) < 1e-6);
		kontrol("Agir Yara (Cellat Cagrisi): buyu hasari uygulamaz, fiziksel %40 (iyilesme 100 -> 60)", r[6],
				r[4] == 0 && Math.abs(r[5] - 0.4) < 1e-6 && Math.abs(r[6] - 60) < 0.5);
		kontrol("Agir Yara (Olum Hatirasi): %40", r[7], Math.abs(r[7] - 0.4) < 1e-6);
		temizle();
	}

	// --- Ölüm Dansı ---------------------------------------------------------------------------------------------------

	private void olumDansi() {
		double[] r0 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "olum_dansi");
			p.setHealth(p.getMaxHealth());
			FakePlayer f = sahte(sv);
			double beklenen = Hasar.sonMiktar(f, p, 200, Hasar.Tur.FIZIKSEL);
			float h0 = p.getHealth();
			Hasar.yetenek(f, p, 200, Hasar.Tur.FIZIKSEL);
			double hemen = h0 - p.getHealth();
			double ertelenen = EsyaPasifleriFiziksel.ertelenen(oyuncu(sv));
			birak(f);
			return new double[] {beklenen, hemen, ertelenen, p.getHealth()};
		});
		kontrol("Aciyi Yok Say (uzak %10): hemen %90", r0[1], Math.abs(r0[1] - 0.9 * r0[0]) < 0.05);
		kontrol("Aciyi Yok Say: %10 ertelendi", r0[2], Math.abs(r0[2] - 0.1 * r0[0]) < 0.05);
		c.waitTicks(25);
		double ara = s.computeOnServer(sv -> EsyaPasifleriFiziksel.ertelenen(oyuncu(sv)));
		c.waitTicks(45);
		double[] r1 = s.computeOnServer(sv -> new double[] {EsyaPasifleriFiziksel.ertelenen(oyuncu(sv)), oyuncu(sv).getHealth()});
		kontrol("Aciyi Yok Say: 1 sn'de ucte biri geldi, 3 sn'de hepsi", ara, Math.abs(ara - r0[2] * 2 / 3) < 0.05 && r1[0] < 1e-6);
		// Can kaybı: ertelenen gerçek hasar (yenilenme payı 4)
		double kayip = r0[3] - r1[1];
		kontrol("Aciyi Yok Say: ertelenen kisim gercek hasar olarak geldi", kayip, kayip > r0[2] - 4 && kayip <= r0[2] + 0.05);
		// Meydan Okuma: hasar verdiğin şampiyon ölünce kalan erteleme silinir, 2 sn'de bonus SG'nin %75'i iyileşme
		int k = kukla(0, 3);
		c.waitTicks(2);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			FakePlayer f = sahte(sv);
			Hasar.yetenek(f, p, 200, Hasar.Tur.FIZIKSEL);
			birak(f);
			double once = EsyaPasifleriFiziksel.ertelenen(p);
			p.setHealth(p.getMaxHealth() - 400);
			Hasar.yetenek(p, kuklaVarlik(sv, k), 10, Hasar.Tur.FIZIKSEL);
			Hasar.yetenek(p, kuklaVarlik(sv, k), 5000, Hasar.Tur.GERCEK);
			return new double[] {once, EsyaPasifleriFiziksel.ertelenen(p), p.getHealth(), 0.75 * st(sv).bonusAd()};
		});
		kontrol("Meydan Okuma: katilimda ertelenen hasar silindi", r2[1], r2[0] > 1 && r2[1] < 1e-6);
		c.waitTicks(45);
		double iyi = s.computeOnServer(sv -> oyuncu(sv).getHealth()) - r2[2];
		kontrol("Meydan Okuma: 2 sn'de bonus SG'nin %75'i iyilesme (" + Math.round(r2[3]) + ")", iyi, iyi > r2[3] - 0.05 && iyi < r2[3] + 4);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Büyü Yutan / Kara Ağız ---------------------------------------------------------------------------------------

	private void buyuYutan() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			FakePlayer f = sahte(sv);
			kur(sv, "buyu_yutan");
			double son = Hasar.sonMiktar(f, p, 150, Hasar.Tur.BUYU);
			// Fiziksel hasar tetiklemez
			p.setHealth(p.getMaxHealth() * 0.32F);
			double hf = Hasar.sonMiktar(f, p, 150, Hasar.Tur.FIZIKSEL);
			float a = p.getHealth();
			Hasar.yetenek(f, p, 150, Hasar.Tur.FIZIKSEL);
			double fizKayip = a - p.getHealth();
			// Büyü hasarı %30'un altına indirecek: kalkan (seviye 1: 110 × 0.75 = 82.5) önce emer
			p.setHealth(p.getMaxHealth() * 0.32F);
			float b = p.getHealth();
			Hasar.yetenek(f, p, 150, Hasar.Tur.BUYU);
			double ilk = b - p.getHealth();
			// Beklemede: ikinci büyü hasarı tam işler (kalan kalkan yok: hepsi harcandı)
			p.setHealth(p.getMaxHealth() * 0.32F);
			float h2 = p.getHealth();
			Hasar.yetenek(f, p, 150, Hasar.Tur.BUYU);
			double ikinci = h2 - p.getHealth();
			// Kara Ağız: ortak bekleme sıfırlanınca 200 + 1.5 bonus SG, ×0.75; %10 her şeyden can çalma
			kur(sv, "kara_agiz");
			EsyaPasifleri.durum(p).hayatHazir = 0;
			double cc0 = st(sv).bonus("tumCanCalma");
			double son2 = Hasar.sonMiktar(f, p, 150, Hasar.Tur.BUYU); // Kara Ağız'ın büyü direnci farklı
			p.setHealth(p.getMaxHealth() * 0.32F);
			Hasar.yetenek(f, p, 150, Hasar.Tur.BUYU);
			double kalkan = EsyaPasifleriFiziksel.durum(p).buyuKalkani + son2; // emilen + kalan = kurulan
			double beklenenKalkan = (200 + 1.5 * st(sv).bonusAd()) * 0.75;
			double cc1 = st(sv).bonus("tumCanCalma");
			birak(f);
			kur(sv);
			EsyaPasifleri.durum(p).hayatHazir = 0;
			EsyaPasifleriFiziksel.durum(p).buyuKalkani = 0; // kalan büyü kalkanı sonraki ölçümleri bozmasın
			p.setHealth(p.getMaxHealth());
			return new double[] {son, hf, fizKayip, ilk, ikinci, kalkan, beklenenKalkan, cc0, cc1};
		});
		kontrol("Buyu Yutan: fiziksel hasar tetiklemez", r[2], Math.abs(r[2] - r[1]) < 0.05);
		kontrol("Buyu Yutan: 82.5 buyu kalkani once emer (uzak, sv 1)", r[3], Math.abs(r[3] - Math.max(0, r[0] - 82.5)) < 0.05);
		kontrol("Buyu Yutan: 90 sn beklemede ikinci kalkan yok", r[4], Math.abs(r[4] - r[0]) < 0.05);
		kontrol("Kara Agiz: (200 + %150 bonus SG) x 0.75 kalkan", r[5], Math.abs(r[5] - r[6]) < 0.05);
		kontrol("Kara Agiz: savas boyu %10 her seyden can calma", r[8], Math.abs(r[8] - r[7] - 0.10) < 1e-6);
	}

	// --- Gece Kılıcı (Bozma) ----------------------------------------------------------------------------------------

	private void bozma() {
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			FakePlayer f = sahte(sv);
			kur(sv, "gece_kilici");
			p.setHealth(p.getMaxHealth());
			long simdi = p.level().getGameTime();
			// Normal vuruş engellenmez, kalkan hazır kalır
			float h0 = p.getHealth();
			Hasar.ver(f, p, 100, Hasar.Tur.FIZIKSEL, true);
			double oto = h0 - p.getHealth();
			boolean hazir0 = EsyaPasifleriFiziksel.durum(p).bozmaHazir <= simdi;
			EsyaPasifleriFiziksel.durum(p).bozmaHazir = 0; // normal vuruş beklemeyi yeniden başlatmasın diye ölçüm öncesi hazır
			// Yetenek: ilk ve aynı tick'teki ikinci vuruş engellenir
			float h1 = p.getHealth();
			Hasar.yetenek(f, p, 100, Hasar.Tur.BUYU);
			Hasar.yetenek(f, p, 100, Hasar.Tur.FIZIKSEL);
			double yet = h1 - p.getHealth();
			long hazir = EsyaPasifleriFiziksel.durum(p).bozmaHazir - simdi;
			birak(f);
			return new double[] {oto, hazir0 ? 1 : 0, yet, hazir};
		});
		kontrol("Bozma: normal vurus engellenmez, kalkan harcanmaz", r[0], r[0] > 1 && r[1] == 1);
		kontrol("Bozma: yetenek (ve ayni tick'teki ikinci vurusu) engellendi, 40 sn bekleme", r[2], r[2] < 1e-6 && r[3] == 800);
		c.waitTicks(3);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			FakePlayer f = sahte(sv);
			long simdi = p.level().getGameTime();
			// Beklemedeyken yetenek işler ve beklemeyi baştan başlatır
			EsyaPasifleriFiziksel.durum(p).bozmaHazir = simdi + 100;
			float h = p.getHealth();
			Hasar.yetenek(f, p, 100, Hasar.Tur.BUYU);
			double islendi = h - p.getHealth();
			long yeniden = EsyaPasifleriFiziksel.durum(p).bozmaHazir - simdi;
			birak(f);
			// Kitle kontrolü: hazır kalkan sersemletmeyi engeller
			EsyaPasifleriFiziksel.durum(p).bozmaHazir = 0;
			KitleKontrol.sersemlet(p, 40);
			boolean sersem = KitleKontrol.sersemMi(p);
			long kk = EsyaPasifleriFiziksel.durum(p).bozmaHazir - simdi;
			KitleKontrol.arindir(p);
			kur(sv);
			p.setHealth(p.getMaxHealth());
			return new double[] {islendi, yeniden, sersem ? 1 : 0, kk};
		});
		kontrol("Bozma: beklemede yetenek isler, sampiyon hasari beklemeyi bastan baslatir (40 sn) " + r2[1], r2[0], r2[0] > 1 && r2[1] == 800);
		kontrol("Bozma: sersemletmeyi engelledi", r2[2], r2[2] == 0 && r2[3] == 800);
	}

	// --- Cıva (gerçek 5 tuşu) -------------------------------------------------------------------------------------------

	private void civa() {
		s.runOnServer(sv -> kur(sv, "civa_palasi", "civa_kusagi"));
		c.waitTicks(10);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		// Bastırılmışken kullanılamaz, bekleme başlamaz
		s.runOnServer(sv -> KitleKontrol.bastir(oyuncu(sv), 60));
		c.getInput().pressKey(o -> SampiyonlarClient.ESYA_TUSLARI[0]);
		c.waitTicks(4);
		double[] r0 = s.computeOnServer(sv -> new double[] {KitleKontrol.bastirildiMi(oyuncu(sv)) ? 1 : 0,
				EsyaPasifleri.aktifBekleme(oyuncu(sv), "civa_palasi")});
		kontrol("Civa: bastirmada kullanilmaz (bekleme yok)", r0[0], r0[0] == 1 && r0[1] == 0);
		s.runOnServer(sv -> {
			KitleKontrol.bastirmaKaldir(oyuncu(sv));
			KitleKontrol.sersemlet(oyuncu(sv), 100);
			KitleKontrol.yavaslat(oyuncu(sv), 100, 0.5);
		});
		c.waitTicks(2);
		boolean sersemdi = s.computeOnServer(sv -> KitleKontrol.sersemMi(oyuncu(sv)));
		double hiz0 = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		c.getInput().pressKey(o -> SampiyonlarClient.ESYA_TUSLARI[0]);
		c.waitTicks(4);
		double[] r = s.computeOnServer(sv -> new double[] {KitleKontrol.sersemMi(oyuncu(sv)) ? 1 : 0, KitleKontrol.yavaslamaOrani(oyuncu(sv)),
				st(sv).bonus("hareket"), EsyaPasifleri.aktifBekleme(oyuncu(sv), "civa_palasi")});
		kontrol("Civa (5 tusu): sersemken kullanildi, sersemlik ve yavaslatma kalkti", r[0], sersemdi && r[0] == 0 && r[1] == 0);
		kontrol("Civa: 2 sn %50 hareket hizi, 90 sn bekleme", r[2], Math.abs(r[2] - hiz0 - 0.5) < 1e-6 && r[3] > 85 * 20 && r[3] <= 90 * 20);
		// Kuşak (6 tuşu): ayrı bekleme (Pala'nınki geçmez), hız vermez; köklenmişken kullanılır
		s.runOnServer(sv -> KitleKontrol.kokle(oyuncu(sv), 100));
		c.waitTicks(41);
		double hiz1 = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		c.getInput().pressKey(o -> SampiyonlarClient.ESYA_TUSLARI[1]);
		c.waitTicks(4);
		double[] k = s.computeOnServer(sv -> new double[] {KitleKontrol.kokluMu(oyuncu(sv)) ? 1 : 0, st(sv).bonus("hareket"),
				EsyaPasifleri.aktifBekleme(oyuncu(sv), "civa_kusagi")});
		kontrol("Civa Kusagi (6 tusu): kok kalkti, hiz yok, kendi 90 sn beklemesi", k[0], k[0] == 0 && Math.abs(k[1] - hiz1) < 1e-6 && Math.abs(hiz1 - hiz0) < 1e-6 && k[2] > 85 * 20);
		s.runOnServer(sv -> kur(sv));
	}

	// --- Hilal Baltası, Titan Baltası ------------------------------------------------------------------------------------

	private void hidra() {
		// Oyuncu güneye (+z) bakar; ana hedef 3 blok önde, biri arkasında (4), biri araya (2.2), biri uzakta yanda (x 9)
		int ana = kukla(0, 3), arka = kukla(0, 4), ara = kukla(0.3, 2.2), uzak = kukla(9, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "hilal_baltasi");
			LivingEntity a = kuklaVarlik(sv, ana), b = kuklaVarlik(sv, arka), d = kuklaVarlik(sv, ara), u = kuklaVarlik(sv, uzak);
			double ad = st(sv).ad();
			double ca = a.getHealth(), cb = b.getHealth(), cd = d.getHealth(), cu = u.getHealth();
			EsyaPasifleri.isabetEtkileri(p, a, true);
			return new double[] {ca - a.getHealth(), cb - b.getHealth(), cd - d.getHealth(), cu - u.getHealth(),
					Hasar.sonMiktar(p, b, 0.2 * ad, Hasar.Tur.FIZIKSEL)};
		});
		kontrol("Yarma (Hilal Baltasi): ana hedefe ek yok, cevresindekilere %20 SG (uzak)", r[1],
				r[0] < 1e-6 && Math.abs(r[1] - r[4]) < 0.05 && Math.abs(r[2] - r[4]) < 0.05);
		kontrol("Yarma: 350 birim disindaki kukla etkilenmez", r[3], r[3] < 1e-6);
		c.waitTicks(1);
		double[] h = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			LivingEntity a = kuklaVarlik(sv, ana), u = kuklaVarlik(sv, uzak);
			double ca = a.getHealth(), cu = u.getHealth();
			String hata = Dukkan.kullan(p, 0);
			return new double[] {hata == null ? 1 : 0, ca - a.getHealth(), cu - u.getHealth(),
					Hasar.sonMiktar(p, a, 0.75 * st(sv).ad(), Hasar.Tur.FIZIKSEL), EsyaPasifleri.aktifBekleme(p, "hilal_baltasi")};
		});
		kontrol("Hilal: onundeki kuklaya %75 SG, yandaki uzaga 0, 10 sn bekleme", h[1],
				h[0] == 1 && Math.abs(h[1] - h[3]) < 0.05 && h[2] < 1e-6 && h[4] == 200);
		temizle();
		int ana2 = kukla(0, 3), arka2 = kukla(0, 4), ara2 = kukla(0.3, 2.2);
		c.waitTicks(2);
		double[] t = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "titan_baltasi");
			LivingEntity a = kuklaVarlik(sv, ana2), b = kuklaVarlik(sv, arka2), d = kuklaVarlik(sv, ara2);
			double can = p.getMaxHealth();
			double ca = a.getHealth(), cb = b.getHealth(), cd = d.getHealth();
			EsyaPasifleri.isabetEtkileri(p, a, true);
			double[] n = {ca - a.getHealth(), cb - b.getHealth(), cd - d.getHealth()};
			// Titan Hilali: saldırı zamanlayıcısı sıfırlanır, sonraki vuruş %2 / %4.5 (uzak)
			st(sv).sonrakiSaldiri = p.level().getGameTime() + 40;
			String hata = Dukkan.kullan(p, 0);
			boolean sifir = st(sv).sonrakiSaldiri <= p.level().getGameTime();
			ca = a.getHealth();
			cb = b.getHealth();
			EsyaPasifleri.isabetEtkileri(p, a, true);
			double ga = ca - a.getHealth(), gb = cb - b.getHealth();
			ca = a.getHealth();
			EsyaPasifleri.isabetEtkileri(p, a, true);
			double sonra = ca - a.getHealth();
			return new double[] {n[0], Hasar.sonMiktar(p, a, 0.005 * can, Hasar.Tur.FIZIKSEL), n[1], Hasar.sonMiktar(p, b, 0.015 * can, Hasar.Tur.FIZIKSEL),
					n[2], hata == null && sifir ? 1 : 0, ga, Hasar.sonMiktar(p, a, 0.02 * can, Hasar.Tur.FIZIKSEL), gb,
					Hasar.sonMiktar(p, b, 0.045 * can, Hasar.Tur.FIZIKSEL), sonra, EsyaPasifleri.aktifBekleme(p, "titan_baltasi")};
		});
		kontrol("Titan Yarmasi: ana hedefe can %0.5, arkadakine %1.5 (uzak); aradaki (onde) etkilenmez", t[0],
				Math.abs(t[0] - t[1]) < 0.05 && Math.abs(t[2] - t[3]) < 0.05 && t[4] < 1e-6);
		kontrol("Titan Hilali: vurus zamanlayicisi sifirlandi; guclu vurus %2 / %4.5", t[6],
				t[5] == 1 && Math.abs(t[6] - t[7]) < 0.05 && Math.abs(t[8] - t[9]) < 0.05);
		kontrol("Titan Hilali harcandi (sonraki vurus normal), bekleme guclu vurustan 10 sn", t[10],
				Math.abs(t[10] - t[1]) < 0.05 && t[11] == 200);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Dükkân ekranı -------------------------------------------------------------------------------------------------

	private void dukkanEkrani() {
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		s.runOnServer(sv -> ist(sv).altin = 5000);
		c.waitTicks(15);
		c.getInput().pressKey(o -> SampiyonlarClient.DUKKAN_TUSU);
		c.waitTicks(5);
		c.runOnClient(mc -> {
			com.kuzencraft.sampiyonlar.client.DukkanEkrani.varsayilan();
			com.kuzencraft.sampiyonlar.client.DukkanEkrani.sekmeSec(mc, com.kuzencraft.sampiyonlar.client.DukkanEkrani.TUM);
		});
		c.waitTicks(3);
		List<String> idler = c.computeOnClient(com.kuzencraft.sampiyonlar.client.DukkanEkrani::listeIdleri);
		List<String> eksik = new ArrayList<>();
		for (String id : FIYAT.keySet()) if (!idler.contains(id)) eksik.add(id);
		kontrol("Tum Esyalar sekmesinde 17 yeni esya listeleniyor " + eksik, eksik.size(), eksik.isEmpty());
		int[] k = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.konum(mc, "dev_deviren"));
		c.waitTicks(2);
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(3);
		c.takeScreenshot("esya-fiziksel-dukkan");
		c.runOnClient(mc -> mc.gui.setScreen(null));
	}

	// --- Yardımcılar -----------------------------------------------------------------------------------------------------

	/** Eşyaları doğrudan yuvalara koy ve uygula. */
	private static void kur(MinecraftServer sv, String... ids) {
		Mac.Istatistik s = ist(sv);
		for (int i = 0; i < 6; i++) {
			s.esyalar.set(i, i < ids.length ? ids[i] : "");
			s.adetler[i] = i < ids.length ? 1 : 0;
		}
		Dukkan.statlariUygula(oyuncu(sv));
		Dukkan.gonder(oyuncu(sv));
	}

	/** Sahte kırmızı şampiyon (Taş Dev); dünyaya eklenmez. Bitince {@link #birak}. */
	private static FakePlayer sahte(MinecraftServer sv) {
		FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(UUID.fromString("00000000-0000-0000-0000-0000000f1511"), "FizikselSahte"));
		kadroya(f, "kirmizi");
		AbilityManager.sampiyonSec(f, ChampionRegistry.get("tas_dev"));
		Statlar fs = AbilityManager.durum(f).statlar;
		StatMotoru.uygula(f, fs);
		f.setHealth(f.getMaxHealth());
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
