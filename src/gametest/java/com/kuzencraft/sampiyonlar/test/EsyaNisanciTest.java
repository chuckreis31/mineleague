package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.DukkanKurali;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Totem;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleriNisanci;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Nişancı / suikastçı eşyaları (M3, LoL 16.23): her eşyanın tarif fiyatı (parçalar + birleştirme ücreti), satın alma ve LoL
 * "Limited to 1" grupları (Ölümcül, Çürüme, Büyü Kılıcı; tek efsanevi; sunucu = istemci kuralı), statlar ve pasif/etkinler:
 * Hasat, On İkiden, Aşkınlık, Enerji (yürüyüş, vuruş, Keskin Nişancı, Yıldırım, Kıvılcım Zinciri, Gök Kubbe, Galvaniz), Kalıp
 * Patlayıcı + Sabotaj, Acı Soğuk, Ölüm + Vergi, Pratik + Sağanak, Akış, Öz Biçen'in Büyü Kılıcı, Açılış Yaylımı, Batır, Rüzgâr
 * Öfkesi, Gölge + Karşıtlık, Musallat + Hayalet Adımı (gerçek 5 tuşu), Kalkan Kıran, Gece Sinsisi + Karartma, Yücelik.
 * Oyuncu Kaşif (uzak menzil, mana); hedefler antrenman kuklası. Dükkânın Tüm Eşyalar sekmesinde yeni eşyalar listelenir.
 */
public class EsyaNisanciTest extends TestTabani {
	/** LoL birleştirme ücretleri ve toplam fiyatlar (Data Dragon 16.23.1 gold.base / gold.total). */
	private static final Map<String, int[]> FIYAT = new LinkedHashMap<>();

	static {
		FIYAT.put("orak", new int[] {450, 450});
		FIYAT.put("avci_sapani", new int[] {100, 600});
		FIYAT.put("kilavuz_tuy", new int[] {425, 775});
		FIYAT.put("zorba_bicak", new int[] {212, 1337});
		FIYAT.put("titrek_kama", new int[] {950, 2650});
		FIYAT.put("seri_top", new int[] {850, 2650});
		FIYAT.put("simsek_kilici", new int[] {963, 3000});
		FIYAT.put("burc_yikan", new int[] {663, 3000});
		FIYAT.put("ayaz_kini", new int[] {500, 3000});
		FIYAT.put("kivilcim_bicagi", new int[] {625, 3000});
		FIYAT.put("haracci", new int[] {525, 3000});
		FIYAT.put("yaban_oklari", new int[] {750, 3000});
		FIYAT.put("dongu_kilici", new int[] {363, 2750});
		FIYAT.put("oz_bicen", new int[] {500, 3050});
		FIYAT.put("iblis_oklari", new int[] {850, 2650});
		FIYAT.put("derin_avcisi", new int[] {325, 3000});
		FIYAT.put("kasirga_sadagi", new int[] {850, 2650});
		FIYAT.put("son_esik", new int[] {1100, 3000});
		FIYAT.put("hayalet_kilic", new int[] {675, 2800});
		FIYAT.put("engerek_disi", new int[] {625, 2500});
		FIYAT.put("karanlik_pala", new int[] {750, 2800});
		FIYAT.put("kibir", new int[] {750, 2800});
		FIYAT.put("firtina_usturasi", new int[] {700, 3200});
	}

	public EsyaNisanciTest() {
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
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif")); // uzak menzilli: uzak değerleri ölçülür
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @p 0.5 -60 0.5 0 0");
			c.waitTicks(3);

			fiyatlar();
			gruplar();
			s.runCommand("tp @p 25.5 -60 25.5 0 0"); // fıskiye iyileştirmesi ölçümleri bozmasın
			c.waitTicks(3);
			statlar();
			hasatVeSapan();
			askinlik();
			enerji();
			kivilcim();
			simsek();
			burcVeAyaz();
			haracci();
			yabanOklari();
			donguVeKibir();
			ozBicen();
			iblisOklari();
			derinAvcisi();
			kasirga();
			sonEsik();
			yilanDisi();
			karanlikPala();
			hayaletKilic();
			dukkanEkrani();

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			double kalan = s.computeOnServer(sv -> st(sv).bonus("olumculluk") + st(sv).bonus("menzil"));
			kontrol("mac sonu: esya bonuslari kalkti", kalan, Math.abs(kalan) < 0.001);
			temizle();
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		bitir("Nişancı eşya");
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
		kontrol("23 esya: toplam fiyat ve birlestirme ucreti LoL ile ayni, parcalar + ucret = fiyat " + hata, hata.length(), hata.isEmpty());
		// İç içe: Hançer varken Avcı Sapanı'nın parçası sayılır → Seri Top = 2650 - 250
		int ic = s.computeOnServer(sv -> Dukkan.fiyat("seri_top", Arrays.asList("hancer", "", "", "", "", "")));
		kontrol("ic ice tarif: Hancer varken Seri Top 2400", ic, ic == 2400);
	}

	// --- Satın alma ve gruplar ------------------------------------------------------------------------------------

	private void gruplar() {
		String[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv);
			ist(sv).altin = 50000;
			List<String> sonuc = new ArrayList<>();
			// Seri Top parçalarıyla: 850 öder, tek yuva
			Dukkan.satinAl(p, "cosku_kamasi");
			Dukkan.satinAl(p, "avci_sapani");
			int once = ist(sv).altin;
			sonuc.add(String.valueOf(Dukkan.satinAl(p, "seri_top")));
			sonuc.add(String.valueOf(once - ist(sv).altin));
			sonuc.add(String.valueOf(ist(sv).esyalar.subList(0, 6).stream().filter(x -> !x.isEmpty()).count()));
			sonuc.add(engel(sv, "seri_top")); // tek efsanevi
			// Ölümcül: Dev Deviren varken Ayaz Kini ve Son Eşik alınmaz
			kur(sv, "dev_deviren");
			sonuc.add(engel(sv, "ayaz_kini"));
			sonuc.add(engel(sv, "son_esik"));
			// Çürüme: Delici Asa varken Son Eşik alınmaz
			kur(sv, "delici_asa");
			sonuc.add(engel(sv, "son_esik"));
			// Büyü Kılıcı: Üçlü Kudret varken Öz Biçen alınmaz; Parıltı tarifte tüketilirse alınır
			kur(sv, "uclu_kudret");
			sonuc.add(engel(sv, "oz_bicen"));
			kur(sv, "parilti");
			sonuc.add(engel(sv, "oz_bicen"));
			kur(sv);
			return sonuc.toArray(new String[0]);
		});
		kontrol("Seri Top alindi: 850 altin, tek yuva", r[1], "null".equals(r[0]) && "850".equals(r[1]) && "1".equals(r[2]));
		kontrol("tek efsanevi: ikinci Seri Top reddedildi", 0, r[3].startsWith("tek"));
		kontrol("Fatality: Dev Deviren varken Ayaz Kini, Son Esik reddedildi (sunucu = istemci) " + r[4] + " " + r[5], 0,
				r[4].startsWith("grup") && r[5].startsWith("grup"));
		kontrol("Blight: Delici Asa varken Son Esik reddedildi " + r[6], 0, r[6].startsWith("grup"));
		kontrol("Spellblade: Uclu Kudret varken Oz Bicen reddedildi; Parilti tuketilince alindi " + r[7] + " " + r[8], 0,
				r[7].startsWith("grup") && "alindi".equals(r[8]));
	}

	/** Satın almayı dener (sunucu) ve istemci kuralıyla karşılaştırır. @return "grup" / "tek" / "alindi" ya da hata metni */
	private static String engel(MinecraftServer sv, String id) {
		ServerPlayer p = oyuncu(sv);
		List<String> sahip = new ArrayList<>(ist(sv).esyalar.subList(0, 6));
		List<Integer> adet = new ArrayList<>();
		for (int i = 0; i < 6; i++) adet.add(ist(sv).adetler[i]);
		String istemci = DukkanKurali.engel(id, sahip, adet, "", false);
		String sunucu = Dukkan.satinAl(p, id);
		if (sunucu == null) return istemci == null ? "alindi" : "farkli: alindi / " + istemci;
		if (!sunucu.equals(istemci)) return "farkli: " + sunucu + " / " + istemci;
		if (sunucu.contains("sinir_grubu")) return "grup";
		if (sunucu.contains("tek_efsanevi")) return "tek";
		return sunucu;
	}

	// --- Statlar ------------------------------------------------------------------------------------------------------

	private void statlar() {
		String r = s.computeOnServer(sv -> {
			Statlar st = st(sv);
			StringBuilder sb = new StringBuilder();
			kur(sv);
			double ad = st.bonus("ad"), yh = st.bonus("yetenekHizi"), ol = st.bonus("olumculluk"), hz = st.bonus("hareket"), uh = st.bonus("ultiYetenekHizi"),
					kr = st.bonus("kritik"), zd = st.bonus("yuzdeZirhDelme");
			kur(sv, "zorba_bicak");
			sb.append(String.format(Locale.ROOT, "%.0f|%.0f|%.0f ", st.bonus("ad") - ad, st.bonus("yetenekHizi") - yh, st.bonus("olumculluk") - ol));
			kur(sv, "kilavuz_tuy");
			sb.append(String.format(Locale.ROOT, "%.0f|%.2f ", st.bonus("ad") - ad, st.bonus("hareket") - hz));
			kur(sv, "iblis_oklari");
			sb.append(String.format(Locale.ROOT, "%.0f|%.2f ", st.bonus("ultiYetenekHizi") - uh, st.bonus("kritik") - kr));
			kur(sv, "ayaz_kini");
			sb.append(String.format(Locale.ROOT, "%.2f ", st.bonus("yuzdeZirhDelme") - zd));
			kur(sv, "yaban_oklari");
			sb.append(String.format(Locale.ROOT, "%.2f", st.bonus("kritik") - kr));
			kur(sv);
			return sb.toString();
		});
		kontrol("statlar: Zorba Bicak 25 SG/10 YH/5 olumculluk, Kilavuz Tuy 15 SG/%4 hiz, Iblis Oklari 30 ulti hizi/%25 kritik, "
				+ "Ayaz Kini %35 zirh delme, Yaban Oklari kritiksiz baslar: " + r, 0, "25|10|5 15|0.04 30|0.25 0.35 0.00".equals(r));
	}

	// --- Orak, Avcı Sapanı ----------------------------------------------------------------------------------------------

	private void hasatVeSapan() {
		int k = kukla(0, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			LivingEntity kv = kuklaVarlik(sv, k);
			kur(sv);
			double ad0 = st(sv).bonus("ad");
			kur(sv, "orak");
			double ad = st(sv).bonus("ad") - ad0;
			p.setHealth(p.getMaxHealth() - 50);
			float h0 = p.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double iyi = p.getHealth() - h0;
			p.setHealth(p.getMaxHealth());
			int ilk = 0, yuzuncu = 0, sonra = 0;
			for (int i = 1; i <= 101; i++) {
				int a = EsyaPasifleriNisanci.minyonAltini(p);
				if (i <= 99) ilk += a;
				else if (i == 100) yuzuncu = a;
				else sonra = a;
			}
			// Avcı Sapanı: yetenek hasarı + 40 büyü; beklemede tekrar yok; vuruş beklemeyi 1 sn azaltır
			kur(sv, "avci_sapani");
			float c0 = kv.getHealth();
			Hasar.yetenek(p, kv, 10, Hasar.Tur.FIZIKSEL);
			double ilkHasar = c0 - kv.getHealth();
			double beklenen = Hasar.sonMiktar(p, kv, 10, Hasar.Tur.FIZIKSEL) + Hasar.sonMiktar(p, kv, 40, Hasar.Tur.BUYU);
			c0 = kv.getHealth();
			Hasar.yetenek(p, kv, 10, Hasar.Tur.FIZIKSEL);
			double ikinci = c0 - kv.getHealth();
			double yalniz = Hasar.sonMiktar(p, kv, 10, Hasar.Tur.FIZIKSEL);
			long hazir0 = EsyaPasifleriNisanci.durum(p).onIkidenHazir - p.level().getGameTime();
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			long hazir1 = EsyaPasifleriNisanci.durum(p).onIkidenHazir - p.level().getGameTime();
			kur(sv);
			return new double[] {ad, iyi, ilk, yuzuncu, sonra, ilkHasar, beklenen, ikinci, yalniz, hazir0, hazir1};
		});
		kontrol("Orak: +7 SG, vurusta 3 can", r[1], r[0] == 7 && Math.abs(r[1] - 3) < 0.01);
		kontrol("Hasat: 99 minyonda +1'er, 100'uncude +351, sonra 0", r[3], r[2] == 99 && r[3] == 351 && r[4] == 0);
		kontrol("On Ikiden: sampiyona hasarda +40 buyu", r[5], Math.abs(r[5] - r[6]) < 0.05);
		kontrol("On Ikiden: 40 sn bekleme, vurus 1 sn azaltir", r[7], Math.abs(r[7] - r[8]) < 0.05 && r[9] == 800 && r[10] == 780);
		temizle();
	}

	// --- Titrek Kama --------------------------------------------------------------------------------------------------

	private void askinlik() {
		int k = kukla(0, 3);
		c.waitTicks(2);
		int[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "titrek_kama");
			PlayerState d = durum(sv);
			Arrays.fill(d.sayaclar, 200);
			EsyaPasifleri.isabetEtkileri(p, kuklaVarlik(sv, k), true);
			int[] a = d.sayaclar.clone();
			EsyaPasifleri.isabetEtkileri(p, kuklaVarlik(sv, k), false); // yeteneğin isabet etkisi saymaz
			int[] b = d.sayaclar.clone();
			Arrays.fill(d.sayaclar, 0);
			kur(sv);
			return new int[] {a[0], a[1], a[2], a[3], b[0]};
		});
		kontrol("Askinlik: vurus temel yetenek beklemelerini %15 azaltti (200 -> 170), ulti degismedi", r[0],
				r[0] == 170 && r[1] == 170 && r[2] == 170 && r[3] == 200);
		kontrol("Askinlik: yetenek isabeti azaltmaz", r[4], r[4] == 170);
		temizle();
	}

	// --- Enerji: yürüyüş, vuruş, Keskin Nişancı, Yıldırım ---------------------------------------------------------------

	private void enerji() {
		s.runOnServer(sv -> {
			kur(sv, "seri_top");
			EsyaPasifleriNisanci.durum(oyuncu(sv)).enerji = 0;
		});
		c.waitTicks(2);
		s.runCommand("tp @p 27.5 -60 25.5 0 0"); // 2 blok
		c.waitTicks(2);
		double yuruyus = s.computeOnServer(sv -> EsyaPasifleriNisanci.durum(oyuncu(sv)).enerji);
		s.runCommand("tp @p 47.5 -60 25.5 0 0"); // 20 blok: ışınlanma sayılmaz
		c.waitTicks(2);
		double isinlanma = s.computeOnServer(sv -> EsyaPasifleriNisanci.durum(oyuncu(sv)).enerji);
		s.runCommand("tp @p 25.5 -60 25.5 0 0");
		c.waitTicks(2);
		kontrol("Enerji: 2 blok yurumek 2*56/24 = 4.67 yuk", yuruyus, Math.abs(yuruyus - 2 * LolVeri.birimBlok() / 24) < 0.05);
		kontrol("Enerji: isinlanma yuk vermez", isinlanma, Math.abs(isinlanma - yuruyus) < 0.001);
		int k = kukla(0, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			EsyaPasifleriNisanci.Durum d = EsyaPasifleriNisanci.durum(p);
			LivingEntity kv = kuklaVarlik(sv, k);
			d.enerji = 0;
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double vurusYuk = d.enerji;
			d.enerji = 100;
			return new double[] {vurusYuk};
		});
		kontrol("Enerji: vurus 6 yuk", r[0], Math.abs(r[0] - 6) < 1e-6);
		c.waitTicks(2);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			EsyaPasifleriNisanci.Durum d = EsyaPasifleriNisanci.durum(p);
			LivingEntity kv = kuklaVarlik(sv, k);
			double menzil = st(sv).bonus("menzil");
			float c0 = kv.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double hasar = c0 - kv.getHealth();
			double beklenen = Hasar.sonMiktar(p, kv, 40, Hasar.Tur.BUYU);
			double sonra = st(sv).bonus("menzil");
			// Fırtına Usturası: 100 büyü + %45 hareket 1.5 sn
			kur(sv, "firtina_usturasi");
			d.enerji = 100;
			double hiz0 = st(sv).bonus("hareket");
			c0 = kv.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double yildirim = c0 - kv.getHealth();
			double yBeklenen = Hasar.sonMiktar(p, kv, 100, Hasar.Tur.BUYU);
			double hiz = st(sv).bonus("hareket") - hiz0;
			c0 = kv.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true); // boşaldı: ek yok
			double bos = c0 - kv.getHealth();
			kur(sv);
			return new double[] {menzil, hasar, beklenen, sonra, d.enerji, yildirim, yBeklenen, hiz, bos};
		});
		kontrol("Keskin Nisanci: Enerji doluyken +150 menzil (550 x %35 = 192 > 150)", r2[0], Math.abs(r2[0] - 150) < 1e-6);
		kontrol("Keskin Nisanci: Enerji'li vurus +40 buyu, menzil geri, yuk 0", r2[1], Math.abs(r2[1] - r2[2]) < 0.05 && Math.abs(r2[3]) < 1e-6);
		kontrol("Yildirim: Enerji'li vurus +100 buyu, %45 hiz", r2[5], Math.abs(r2[5] - r2[6]) < 0.05 && Math.abs(r2[7] - 0.45) < 1e-6);
		kontrol("Yildirim: bosalmis Enerji'yle sonraki vurusta ek yok (yuk 6)", r2[8], r2[8] < 1e-6 && Math.abs(r2[4] - 6) < 1e-6);
		temizle();
	}

	// --- Kıvılcım Bıçağı ----------------------------------------------------------------------------------------------------

	private void kivilcim() {
		int k1 = kukla(0, 3), k2 = kukla(0, 5), k3 = kukla(0, 7), k4 = kukla(0, 9), k5 = kukla(0, 11), uzak = kukla(14, 30);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "kivilcim_bicagi");
			EsyaPasifleriNisanci.Durum d = EsyaPasifleriNisanci.durum(p);
			d.enerji = 0;
			EsyaPasifleri.isabetEtkileri(p, kuklaVarlik(sv, k1), true);
			double yuk = d.enerji;
			d.enerji = 100;
			LivingEntity[] l = {kuklaVarlik(sv, k1), kuklaVarlik(sv, k2), kuklaVarlik(sv, k3), kuklaVarlik(sv, k4), kuklaVarlik(sv, k5), kuklaVarlik(sv, uzak)};
			float[] once = new float[l.length];
			for (int i = 0; i < l.length; i++) once[i] = l[i].getHealth();
			EsyaPasifleri.isabetEtkileri(p, l[0], true);
			double[] o = new double[l.length + 2];
			for (int i = 0; i < l.length; i++) o[i] = once[i] - l[i].getHealth();
			o[l.length] = Hasar.sonMiktar(p, l[1], 60, Hasar.Tur.BUYU);
			o[l.length + 1] = yuk;
			kur(sv);
			return o;
		});
		kontrol("Elektrik Carpmasi: vurus 6 + 9 = 15 yuk", r[7], Math.abs(r[7] - 15) < 1e-6);
		kontrol("Kivilcim Zinciri (sv 1): 4 hedefe 60 buyu, sicrayarak", r[3],
				Math.abs(r[0] - r[6]) < 0.05 && Math.abs(r[1] - r[6]) < 0.05 && Math.abs(r[2] - r[6]) < 0.05 && Math.abs(r[3] - r[6]) < 0.05);
		kontrol("Kivilcim Zinciri: 5. hedef ve 500 birim disindaki kukla etkilenmez", r[4], r[4] < 1e-6 && r[5] < 1e-6);
		temizle();
	}

	// --- Şimşek Kılıcı ------------------------------------------------------------------------------------------------------

	private void simsek() {
		int k = kukla(0, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "simsek_kilici");
			EsyaPasifleriNisanci.Durum d = EsyaPasifleriNisanci.durum(p);
			LivingEntity kv = kuklaVarlik(sv, k);
			double ol0 = st(sv).bonus("olumculluk");
			d.enerji = 100;
			float c0 = kv.getHealth();
			double beklenen = Hasar.sonMiktar(p, kv, 0.06 * Hasar.lolCan(kv, kv.getHealth()), Hasar.Tur.FIZIKSEL);
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double vurus = c0 - kv.getHealth();
			double ol1 = st(sv).bonus("olumculluk");
			// Galvaniz: Enerji doluyken yetenek hasarı boşaltır
			st(sv).geciciKaldir("gokKubbe");
			d.enerji = 100;
			c0 = kv.getHealth();
			double yetenekHasari = Hasar.sonMiktar(p, kv, 10, Hasar.Tur.FIZIKSEL);
			Hasar.yetenek(p, kv, 10, Hasar.Tur.FIZIKSEL);
			double galvaniz = c0 - kv.getHealth();
			double kalan = d.enerji;
			// Enerji dolu değilken yetenek boşaltmaz
			d.enerji = 50;
			c0 = kv.getHealth();
			Hasar.yetenek(p, kv, 10, Hasar.Tur.FIZIKSEL);
			double bos = c0 - kv.getHealth();
			kur(sv);
			return new double[] {vurus, beklenen, ol1 - ol0, galvaniz, yetenekHasari, kalan, bos};
		});
		kontrol("Gok Kubbe: Enerji'li vurus anlik canin %6'si fiziksel (uzak), +12 olumculluk", r[0], Math.abs(r[0] - r[1]) < 0.1 && Math.abs(r[2] - 12) < 1e-6);
		kontrol("Galvaniz: dolu Enerji yetenek hasariyla bosaldi", r[3], r[3] > r[4] + 1 && r[5] == 0);
		kontrol("Galvaniz: Enerji dolu degilken yetenek bosaltmaz", r[6], Math.abs(r[6] - r[4]) < 0.05);
		temizle();
	}

	// --- Burç Yıkan, Ayaz Kini --------------------------------------------------------------------------------------------

	private void burcVeAyaz() {
		int k = kukla(0, 3), k2 = kukla(2, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "burc_yikan");
			LivingEntity kv = kuklaVarlik(sv, k);
			double ol = st(sv).bonus("olumculluk");
			float c0 = kv.getHealth();
			double beklenen = Hasar.sonMiktar(p, kv, 10, Hasar.Tur.FIZIKSEL) + Hasar.sonMiktar(p, kv, 20 + 0.75 * ol, Hasar.Tur.GERCEK);
			Hasar.yetenek(p, kv, 10, Hasar.Tur.FIZIKSEL);
			double ilk = c0 - kv.getHealth();
			c0 = kv.getHealth();
			Hasar.yetenek(p, kv, 10, Hasar.Tur.FIZIKSEL);
			double ikinci = c0 - kv.getHealth();
			long bekleme = EsyaPasifleriNisanci.durum(p).kalipHazir - p.level().getGameTime();
			// Sabotaj: katılımda hazır olur; kuklaya (kule/epik değil) vuruşta harcanmaz
			LivingEntity k2v = kuklaVarlik(sv, k2);
			Hasar.yetenek(p, k2v, 5000, Hasar.Tur.GERCEK);
			boolean sabotaj = EsyaPasifleriNisanci.durum(p).sabotaj;
			Hasar.ver(p, kv, 10, Hasar.Tur.FIZIKSEL, true);
			boolean kaldi = EsyaPasifleriNisanci.durum(p).sabotaj;
			// Ayaz Kini: yetenek hasarı canı %50 altındakini yavaşlatır
			kur(sv, "ayaz_kini");
			kv.setHealth(kv.getMaxHealth());
			Hasar.yetenek(p, kv, 10, Hasar.Tur.FIZIKSEL);
			double tamCan = KitleKontrol.yavaslamaOrani(kv);
			kv.setHealth(kv.getMaxHealth() * 0.4F);
			Hasar.ver(p, kv, 10, Hasar.Tur.FIZIKSEL, true);
			double vurusla = KitleKontrol.yavaslamaOrani(kv);
			Hasar.yetenek(p, kv, 10, Hasar.Tur.FIZIKSEL);
			double yarim = KitleKontrol.yavaslamaOrani(kv);
			kv.setHealth(kv.getMaxHealth());
			kur(sv);
			return new double[] {ilk, beklenen, ikinci, Hasar.sonMiktar(p, kv, 10, Hasar.Tur.FIZIKSEL), bekleme, sabotaj ? 1 : 0, kaldi ? 1 : 0,
					tamCan, vurusla, yarim};
		});
		kontrol("Kalip Patlayici: yetenek hasari +20 + 0.75 x olumculluk gercek (uzak)", r[0], Math.abs(r[0] - r[1]) < 0.05);
		kontrol("Kalip Patlayici: 20 sn bekleme", r[2], Math.abs(r[2] - r[3]) < 0.05 && r[4] == 400);
		kontrol("Sabotaj: katilimda hazir, kuklaya vurusta harcanmaz", r[5], r[5] == 1 && r[6] == 1);
		kontrol("Aci Soguk: tam canda yavaslatmaz, normal vurus yavaslatmaz", r[8], r[7] == 0 && r[8] == 0);
		kontrol("Aci Soguk: %50 altindakine yetenek hasari %30 yavaslatir", r[9], Math.abs(r[9] - 0.3) < 1e-6);
		temizle();
	}

	// --- Haraççı ----------------------------------------------------------------------------------------------------------

	private void haracci() {
		int k = kukla(0, 3), k2 = kukla(2, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "haracci");
			LivingEntity kv = kuklaVarlik(sv, k), k2v = kuklaVarlik(sv, k2);
			double vurus = Hasar.sonMiktar(p, kv, 10, Hasar.Tur.GERCEK);
			// Hasar sonrası canı %5'in hemen üstünde kalacak kukla yaşar, altına inecek olan infaz edilir
			k2v.setHealth((float) (k2v.getMaxHealth() * 0.05 + vurus * 2));
			Hasar.yetenek(p, k2v, 10, Hasar.Tur.GERCEK);
			boolean yasiyor = k2v.isAlive();
			kv.setHealth((float) (kv.getMaxHealth() * 0.05 + vurus * 0.5));
			int altin0 = ist(sv).altin;
			Hasar.yetenek(p, kv, 10, Hasar.Tur.GERCEK);
			boolean infaz = !kv.isAlive();
			int vergi = ist(sv).altin - altin0;
			kur(sv);
			return new double[] {yasiyor ? 1 : 0, infaz ? 1 : 0, vergi};
		});
		kontrol("Olum: %5'in ustunde kalan yasar", r[0], r[0] == 1);
		kontrol("Olum: %5'in altina inen infaz edildi; Vergi +25 altin", r[2], r[1] == 1 && r[2] == 25);
		temizle();
	}

	// --- Yaban Okları -----------------------------------------------------------------------------------------------------

	private void yabanOklari() {
		int k = kukla(0, 3), minyonGibi = kukla(2, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "yaban_oklari");
			EsyaPasifleriNisanci.Durum d = EsyaPasifleriNisanci.durum(p);
			d.pratikKritik = 0;
			d.saganakHazir = 0;
			EsyaPasifleri.sonKritik = false;
			double sh0 = st(sv).bonus("saldiriHizi"), kr0 = st(sv).bonus("kritik");
			for (int i = 0; i < 10; i++) EsyaPasifleri.isabetEtkileri(p, kuklaVarlik(sv, k), true);
			double kr10 = st(sv).bonus("kritik") - kr0;
			double sh = st(sv).bonus("saldiriHizi") - sh0;
			long hazir = d.saganakHazir - p.level().getGameTime();
			d.pratikKritik = 0.249;
			for (int i = 0; i < 2; i++) EsyaPasifleri.isabetEtkileri(p, kuklaVarlik(sv, minyonGibi), true);
			double tavan = st(sv).bonus("kritik") - kr0;
			// Satılınca kritik gider, yükler eşyada
			kur(sv);
			double satildi = st(sv).bonus("kritik") - kr0;
			d.pratikKritik = 0;
			return new double[] {kr10, sh, hazir, tavan, satildi};
		});
		kontrol("Pratik: 10 vurus %2 kritik (uzak %0.2), %25 tavan", r[0], Math.abs(r[0] - 0.02) < 1e-6 && Math.abs(r[3] - 0.25) < 1e-6);
		kontrol("Pratik: esya gidince kritik gider", r[4], Math.abs(r[4]) < 1e-6);
		// 10 vuruş: ilki Sağanak'ı açar (600), sonraki 9 her biri 1 sn azaltır (600 - 180 = 420)
		kontrol("Saganak: sampiyona vurus %30 saldiri hizi; 30 sn bekleme vurus basina 1 sn azalir", r[2], Math.abs(r[1] - 0.3) < 1e-6 && r[2] == 420);
		temizle();
	}

	// --- Döngü Kılıcı, Kibir ---------------------------------------------------------------------------------------------

	private void donguVeKibir() {
		int k = kukla(0, 3), k2 = kukla(2, 3), k3 = kukla(-2, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "dongu_kilici");
			PlayerState d = durum(sv);
			d.maksSayaclar[3] = 2000;
			d.sayaclar[3] = 2000;
			double ol = st(sv).bonus("olumculluk");
			Hasar.yetenek(p, kuklaVarlik(sv, k), 5000, Hasar.Tur.GERCEK);
			int akis = d.sayaclar[3];
			d.sayaclar[3] = 100;
			Hasar.yetenek(p, kuklaVarlik(sv, k2), 5000, Hasar.Tur.GERCEK);
			int alt = d.sayaclar[3];
			d.sayaclar[3] = 0;
			d.maksSayaclar[3] = 0;
			// Kibir: katılımda kalıcı yük, 90 sn 10 + 2 x yük SG (uzak)
			kur(sv, "kibir");
			double ad0 = st(sv).bonus("ad");
			Hasar.yetenek(p, kuklaVarlik(sv, k3), 5000, Hasar.Tur.GERCEK);
			double ad1 = st(sv).bonus("ad") - ad0;
			return new double[] {akis, 2000 - Math.round(2000 * (0.1 + 0.0025 * ol)), alt, ad1, EsyaPasifleriNisanci.durum(p).kibirYuk};
		});
		kontrol("Akis: katilimda ulti beklemesinin %10 + 0.25 x olumculluk'u geri geldi", r[0], r[0] == r[1]);
		kontrol("Akis: bekleme 0'in altina inmez", r[2], r[2] == 0);
		kontrol("Yucelik: ilk katilim 10 + 2 = 12 SG (uzak)", r[3], Math.abs(r[3] - 12) < 1e-6 && r[4] == 1);
		temizle();
		int k4 = kukla(0, 3);
		c.waitTicks(2);
		double[] r2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			st(sv).geciciKaldir("kibir");
			double ad0 = st(sv).bonus("ad");
			Hasar.yetenek(p, kuklaVarlik(sv, k4), 5000, Hasar.Tur.GERCEK);
			double ad = st(sv).bonus("ad") - ad0;
			int yuk = EsyaPasifleriNisanci.durum(p).kibirYuk;
			kur(sv);
			EsyaPasifleriNisanci.durum(p).kibirYuk = 0;
			return new double[] {ad, yuk};
		});
		kontrol("Yucelik: ikinci katilim 10 + 2 x 2 = 14 SG (yuk kalici)", r2[0], Math.abs(r2[0] - 14) < 1e-6 && r2[1] == 2);
		temizle();
	}

	// --- Öz Biçen ---------------------------------------------------------------------------------------------------------

	private void ozBicen() {
		int k = kukla(0, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "oz_bicen");
			Statlar st = st(sv);
			LivingEntity kv = kuklaVarlik(sv, k);
			EsyaPasifleri.durum(p).buyuKiliciHazir = 0;
			EsyaPasifleri.yetenekKullanildi(p, 0);
			st.mana = 0;
			double temel = 1.25 * st.temelAd(), ek = 50 * st.kritik();
			float c0 = kv.getHealth();
			double beklenen = Hasar.sonMiktar(p, kv, temel, Hasar.Tur.FIZIKSEL) + Hasar.sonMiktar(p, kv, ek, Hasar.Tur.FIZIKSEL);
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double hasar = c0 - kv.getHealth();
			double mana = st.mana;
			// 1.5 sn beklemede yetenek Büyü Kılıcı'nı doldurmaz
			EsyaPasifleri.yetenekKullanildi(p, 0);
			st.mana = 0;
			c0 = kv.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double ikinci = c0 - kv.getHealth();
			st.mana = st.maxMana();
			kur(sv);
			return new double[] {hasar, beklenen, mana, 0.5 * (temel + ek), ikinci, st.mana};
		});
		kontrol("Oz Bicen: %125 temel SG + kritik sansi x 50 (%25 -> 12.5) fiziksel", r[0], Math.abs(r[0] - r[1]) < 0.05);
		kontrol("Oz Bicen: bonus hasarin %50'si mana", r[2], Math.abs(r[2] - r[3]) < 0.01);
		kontrol("Oz Bicen: 1.5 sn beklemede ikinci guclu vurus yok", r[4], r[4] < 1e-6);
		temizle();
	}

	// --- İblis Okları -----------------------------------------------------------------------------------------------------

	private void iblisOklari() {
		int k = kukla(0, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "iblis_oklari");
			Statlar st = st(sv);
			LivingEntity kv = kuklaVarlik(sv, k);
			EsyaPasifleriNisanci.durum(p).yaylimHazir = 0;
			EsyaPasifleri.kritikZar = () -> 1.0; // doğal kritik yok
			double sh0 = st.bonus("saldiriHizi");
			EsyaPasifleri.yetenekKullanildi(p, 3);
			double sh = st.bonus("saldiriHizi") - sh0;
			double c1 = EsyaPasifleri.saldiriCarpani(p, st, kv);
			double c2 = EsyaPasifleri.saldiriCarpani(p, st, kv);
			double c3 = EsyaPasifleri.saldiriCarpani(p, st, kv);
			double c4 = EsyaPasifleri.saldiriCarpani(p, st, kv);
			double shSonra = st.bonus("saldiriHizi") - sh0;
			// 45 sn beklemede ulti yeniden açmaz
			EsyaPasifleri.yetenekKullanildi(p, 3);
			double c5 = EsyaPasifleri.saldiriCarpani(p, st, kv);
			// Doğal kritik: tam kritik + %15 gerçek hasar
			EsyaPasifleriNisanci.durum(p).yaylimHazir = 0;
			EsyaPasifleri.yetenekKullanildi(p, 3);
			EsyaPasifleri.kritikZar = () -> 0.0;
			double dogal = EsyaPasifleri.saldiriCarpani(p, st, kv);
			float c0 = kv.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double gercek = c0 - kv.getHealth();
			double beklenen = Hasar.sonMiktar(p, kv, 0.15 * st.ad() * dogal, Hasar.Tur.GERCEK);
			EsyaPasifleri.kritikZar = Math::random;
			EsyaPasifleriNisanci.durum(p).yaylimKalan = 0;
			kur(sv);
			return new double[] {sh, c1, c2, c3, c4, shSonra, c5, dogal, gercek, beklenen};
		});
		kontrol("Acilis Yaylimi: ulti sonrasi +%50 saldiri hizi", r[0], Math.abs(r[0] - 0.5) < 1e-6);
		kontrol("Acilis Yaylimi: 3 vurus zorla kritik, kritik bonusunun %80'i (x1.8), 4. normal, hiz gitti", r[1],
				Math.abs(r[1] - 1.8) < 1e-6 && Math.abs(r[2] - 1.8) < 1e-6 && Math.abs(r[3] - 1.8) < 1e-6 && r[4] == 1 && Math.abs(r[5]) < 1e-6);
		kontrol("Acilis Yaylimi: 45 sn beklemede ulti yeniden acmaz", r[6], r[6] == 1);
		kontrol("Acilis Yaylimi: dogal kritik tam (x2) + hasarin %15'i gercek", r[8], Math.abs(r[7] - 2) < 1e-6 && Math.abs(r[8] - r[9]) < 0.05);
	}

	// --- Derin Avcısı -----------------------------------------------------------------------------------------------------

	private void derinAvcisi() {
		temizle();
		int k = kukla(0, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "derin_avcisi");
			LivingEntity kv = kuklaVarlik(sv, k);
			EsyaPasifleriNisanci.durum(p).batirYuk = 0;
			kv.setHealth(kv.getMaxHealth() * 0.5F);
			float c0 = kv.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double ilkIki = c0 - kv.getHealth();
			double eksik = 1 - kv.getHealth() / kv.getMaxHealth();
			double beklenen = Hasar.sonMiktar(p, kv, 150 * 0.8 * (1 + 0.75 * eksik), Hasar.Tur.FIZIKSEL);
			c0 = kv.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double ucuncu = c0 - kv.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			return new double[] {ilkIki, ucuncu, beklenen};
		});
		kontrol("Batir: ilk iki vurusta ek yok", r[0], r[0] < 1e-6);
		kontrol("Batir: 3. vurus 120 (uzak, sv 1) x (1 + %75 x eksik can) fiziksel", r[1], Math.abs(r[1] - r[2]) < 0.05);
		c.waitTicks(82); // 2 yük birikti; 4 sn sonra düşer
		double sure = s.computeOnServer(sv -> {
			LivingEntity kv = kuklaVarlik(sv, k);
			float c0 = kv.getHealth();
			EsyaPasifleri.isabetEtkileri(oyuncu(sv), kv, true);
			double h = c0 - kv.getHealth();
			kur(sv);
			return h;
		});
		kontrol("Batir: yukler 4 sn'de duser (sonraki vurusta ek yok)", sure, sure < 1e-6);
		temizle();
	}

	// --- Kasırga Sadağı ---------------------------------------------------------------------------------------------------

	private void kasirga() {
		int ana = kukla(0, 3), a = kukla(2, 3), b = kukla(-2, 3), uc = kukla(0, 8);
		c.waitTicks(2);
		double[] r0 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "kasirga_sadagi");
			EsyaPasifleri.sonKritik = false;
			EsyaPasifleri.sonKritikCarpani = 1;
			LivingEntity av = kuklaVarlik(sv, a);
			double beklenen = Hasar.sonMiktar(p, av, 0.6 * st(sv).ad(), Hasar.Tur.FIZIKSEL);
			EsyaPasifleri.isabetEtkileri(p, kuklaVarlik(sv, ana), true);
			return new double[] {beklenen};
		});
		c.waitTicks(6);
		double[] r = s.computeOnServer(sv -> new double[] {kayip(sv, ana), kayip(sv, a), kayip(sv, b), kayip(sv, uc)});
		kontrol("Ruzgar Ofkesi: en yakin 2 dusmana SG'nin %60'i fiziksel ok, ana hedefe ek yok", r[1],
				r[0] < 1e-6 && Math.abs(r[1] - r0[0]) < 0.05 && Math.abs(r[2] - r0[0]) < 0.05);
		kontrol("Ruzgar Ofkesi: 3. dusmana ok yok", r[3], r[3] < 1e-6);
		s.runOnServer(sv -> {
			EsyaPasifleri.sonKritik = true;
			EsyaPasifleri.sonKritikCarpani = 2;
			EsyaPasifleri.isabetEtkileri(oyuncu(sv), kuklaVarlik(sv, ana), true);
			EsyaPasifleri.sonKritik = false;
			EsyaPasifleri.sonKritikCarpani = 1;
		});
		c.waitTicks(6);
		double kritik = s.computeOnServer(sv -> kayip(sv, a)) - r[1];
		kontrol("Ruzgar Ofkesi: ana vurus kritikse ok da kritik (x2)", kritik, Math.abs(kritik - 2 * r0[0]) < 0.1);
		s.runOnServer(sv -> kur(sv));
		temizle();
	}

	// --- Son Eşik ---------------------------------------------------------------------------------------------------------

	private void sonEsik() {
		int k = kukla(0, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "son_esik");
			Statlar st = st(sv);
			LivingEntity kv = kuklaVarlik(sv, k);
			EsyaPasifleriNisanci.Durum d = EsyaPasifleriNisanci.durum(p);
			d.karanlikSirada = false;
			d.isikYuk = d.karanlikYuk = 0;
			double z0 = st.bonus("zirh"), bd0 = st.bonus("buyuDirenci"), zdel0 = st.bonus("yuzdeZirhDelme"), bdel0 = st.bonus("yuzdeBuyuDelme");
			double beklenen = Hasar.sonMiktar(p, kv, 30 + 0.1 * st.bonusAd() + 0.1 * st.ap(), Hasar.Tur.BUYU);
			float c0 = kv.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true); // Aydınlık 1
			double golge = c0 - kv.getHealth();
			double z1 = st.bonus("zirh") - z0, bd1 = st.bonus("buyuDirenci") - bd0;
			EsyaPasifleri.isabetEtkileri(p, kv, true); // Karanlık 1
			double zd1 = st.bonus("yuzdeZirhDelme") - zdel0, bdd1 = st.bonus("yuzdeBuyuDelme") - bdel0;
			for (int i = 0; i < 6; i++) EsyaPasifleri.isabetEtkileri(p, kv, true); // ikişer daha: 3'te tavan
			double z3 = st.bonus("zirh") - z0, zd3 = st.bonus("yuzdeZirhDelme") - zdel0;
			kur(sv);
			return new double[] {golge, beklenen, z1, bd1, zd1, bdd1, z3, zd3};
		});
		kontrol("Golge: vurus 30 + %10 bonus SG + %10 YG buyu", r[0], Math.abs(r[0] - r[1]) < 0.05);
		kontrol("Karsitlik: Aydinlik +6 zirh ve BD (sv 1), Karanlik %10 zirh ve buyu delme", r[2],
				Math.abs(r[2] - 6) < 1e-6 && Math.abs(r[3] - 6) < 1e-6 && Math.abs(r[4] - 0.1) < 1e-6 && Math.abs(r[5] - 0.1) < 1e-6);
		kontrol("Karsitlik: 3 yukte tavan (18 zirh, %30 delme)", r[6], Math.abs(r[6] - 18) < 1e-6 && Math.abs(r[7] - 0.3) < 1e-6);
		temizle();
	}

	// --- Engerek Dişi ---------------------------------------------------------------------------------------------------------

	private void yilanDisi() {
		int k = kukla(0, 3), k2 = kukla(2, 3);
		c.waitTicks(2);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			kur(sv, "engerek_disi");
			LivingEntity kv = kuklaVarlik(sv, k), k2v = kuklaVarlik(sv, k2);
			Destek.kalkan(kv, 100, 400, "test");
			float a0 = kv.getAbsorptionAmount();
			double vurus = Hasar.sonMiktar(p, kv, 1, Hasar.Tur.GERCEK);
			Hasar.yetenek(p, kv, 1, Hasar.Tur.GERCEK);
			double a1 = kv.getAbsorptionAmount();
			// Zehirliyken yeni kalkan %35 zayıf (zehirsiz kuklaya aynı kalkanla karşılaştır)
			Destek.kalkan(k2v, 100, 400, "olcu");
			Destek.kalkan(kv, 100, 400, "yeni");
			double olcu = Destek.kalkanKalan(k2v, "olcu"), yeni = Destek.kalkanKalan(kv, "yeni");
			// Zehir sürerken ikinci hasar var olan kalkanları yeniden azaltmaz
			float a2 = kv.getAbsorptionAmount();
			Hasar.yetenek(p, kv, 1, Hasar.Tur.GERCEK);
			double a3 = kv.getAbsorptionAmount();
			kur(sv);
			return new double[] {a1, a0 * 0.65 - vurus, yeni, olcu * 0.65, a3, a2 - vurus};
		});
		kontrol("Kalkan Kiran: var olan kalkan %35 azaldi (uzak)", r[0], Math.abs(r[0] - r[1]) < 0.1);
		kontrol("Kalkan Kiran: zehirliyken yeni kalkan %35 zayif", r[2], Math.abs(r[2] - r[3]) < 0.05);
		kontrol("Kalkan Kiran: zehir yenilenmez (ikinci vurus kalkani azaltmadi)", r[4], Math.abs(r[4] - r[5]) < 0.1);
		temizle();
	}

	// --- Karanlık Pala ----------------------------------------------------------------------------------------------------

	private void karanlikPala() {
		int k = kukla(0, 3);
		c.waitTicks(2);
		s.runOnServer(sv -> {
			kur(sv, "karanlik_pala");
			EsyaPasifleriNisanci.gorunmez = p -> true;
		});
		c.waitTicks(23);
		double[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			LivingEntity kv = kuklaVarlik(sv, k);
			boolean hazir = EsyaPasifleriNisanci.durum(p).sinsiHazir;
			double ol = st(sv).bonus("olumculluk");
			double beklenen = Hasar.sonMiktar(p, kv, 50 + 1.5 * ol, Hasar.Tur.GERCEK);
			float c0 = kv.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double ilk = c0 - kv.getHealth();
			c0 = kv.getHealth();
			EsyaPasifleri.isabetEtkileri(p, kv, true);
			double ikinci = c0 - kv.getHealth();
			EsyaPasifleriNisanci.gorunmez = x -> false;
			return new double[] {hazir ? 1 : 0, ilk, beklenen, ikinci};
		});
		kontrol("Gece Sinsisi: 1 sn gorunmeyince sampiyona vurus +50 + 1.5 x olumculluk gercek", r[1], r[0] == 1 && Math.abs(r[1] - r[2]) < 0.05);
		kontrol("Gece Sinsisi: harcandi (ikinci vurusta ek yok)", r[3], r[3] < 1e-6);
		// Görüldükten sonra 4 sn hazır kalır, sonra gider
		s.runOnServer(sv -> EsyaPasifleriNisanci.gorunmez = p -> true);
		c.waitTicks(23);
		s.runOnServer(sv -> EsyaPasifleriNisanci.gorunmez = p -> false);
		c.waitTicks(40);
		boolean ara = s.computeOnServer(sv -> EsyaPasifleriNisanci.durum(oyuncu(sv)).sinsiHazir);
		c.waitTicks(45);
		boolean sonra = s.computeOnServer(sv -> EsyaPasifleriNisanci.durum(oyuncu(sv)).sinsiHazir);
		kontrol("Gece Sinsisi: goruldukten sonra 4 sn hazir kalir, sonra gider", 0, ara && !sonra);
		// Karartma: rakip gizli totemin görüşüne girince yakındaki rakip totemler kapanır; Karartma'da vuruş +1 (uzak)
		int[] t = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			EsyaPasifleriNisanci.durum(p).karartmaHazir = 0;
			Totem t1 = Totemler.olustur(sv.overworld(), p.position().add(3, 0, 0), Takimlar.KIRMIZI, false, null, 2400);
			Totem t2 = Totemler.olustur(sv.overworld(), p.position().add(-5, 0, 0), Takimlar.KIRMIZI, false, null, 2400);
			return new int[] {t1.getId(), t2.getId()};
		});
		c.waitTicks(3);
		double[] k2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Totem t1 = (Totem) sv.overworld().getEntity(t[0]), t2 = (Totem) sv.overworld().getEntity(t[1]);
			long bitis = EsyaPasifleriNisanci.durum(p).karartmaBitis - p.level().getGameTime();
			long hazir = EsyaPasifleriNisanci.durum(p).karartmaHazir - p.level().getGameTime();
			double r0 = EsyaPasifleriNisanci.karartildi(t1) && EsyaPasifleriNisanci.karartildi(t2) && Totemler.kapali(t1) ? 1 : 0;
			int ek = EsyaPasifleriNisanci.totemEkVurus(p, t1);
			t1.discard();
			t2.discard();
			kur(sv);
			return new double[] {r0, bitis, hazir, ek};
		});
		kontrol("Karartma: rakip totem gorunce 8 sn, 400 birimdeki rakip totemler kapali (90 sn bekleme)", k2[1],
				k2[0] == 1 && k2[1] > 150 && k2[1] <= 160 && k2[2] > 1790);
		kontrol("Karartma: kapali totemlere vurus 1 fazla (uzak)", k2[3], k2[3] == 1);
		temizle();
	}

	// --- Hayalet Kılıç (gerçek 5 tuşu) -----------------------------------------------------------------------------------

	private void hayaletKilic() {
		s.runOnServer(sv -> {
			kur(sv, "hayalet_kilic");
			EsyaPasifleri.durum(oyuncu(sv)).sonSampiyonaHasar = -100000;
			EsyaPasifleri.durum(oyuncu(sv)).sonSampiyondanHasar = -100000;
		});
		c.waitTicks(3);
		double musallat = s.computeOnServer(sv -> st(sv).bonus("hareketDuz"));
		int k = kukla(0, 3);
		c.waitTicks(2);
		s.runOnServer(sv -> Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, k), 10, Hasar.Tur.FIZIKSEL));
		c.waitTicks(2);
		double savasta = s.computeOnServer(sv -> st(sv).bonus("hareketDuz"));
		kontrol("Musallat: savas disinda +10 hiz (uzak), sampiyon savasinda yok", musallat, Math.abs(musallat - 10) < 1e-6 && Math.abs(savasta) < 1e-6);
		c.waitTicks(10);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		double hiz0 = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		c.getInput().pressKey(o -> SampiyonlarClient.ESYA_TUSLARI[0]);
		c.waitTicks(4);
		double[] r = s.computeOnServer(sv -> new double[] {st(sv).bonus("hareket") - hiz0, EsyaPasifleri.aktifBekleme(oyuncu(sv), "hayalet_kilic"),
				Dukkan.kullan(oyuncu(sv), 0) != null ? 1 : 0});
		kontrol("Hayalet Adimi (5 tusu): %15 hiz (uzak), 45 sn bekleme; beklemede kullanilmaz", r[0],
				Math.abs(r[0] - 0.15) < 1e-6 && r[1] > 40 * 20 && r[1] <= 45 * 20 && r[2] == 1);
		c.waitTicks(80);
		double bitti = s.computeOnServer(sv -> st(sv).bonus("hareket") - hiz0);
		kontrol("Hayalet Adimi: 4 sn sonra biter (uzak)", bitti, Math.abs(bitti) < 1e-6);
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
		kontrol("Tum Esyalar sekmesinde 23 yeni esya listeleniyor " + eksik, eksik.size(), eksik.isEmpty());
		int[] k = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.konum(mc, "kivilcim_bicagi"));
		c.waitTicks(2);
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(3);
		c.takeScreenshot("esya-nisanci-dukkan");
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

	private static Mac.Istatistik ist(MinecraftServer sv) {
		return Mac.istatistik(oyuncu(sv));
	}
}
