package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.GorunumAyari;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.efekt.CubukNisani;
import com.kuzencraft.sampiyonlar.client.efekt.UzakNisan;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.BirimGorunumu;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 27 tur 5: can çubuğuna bakarak nişan, uzun menzil ve duvar arkası (maçta; ben Caitlyn, sahte rakip Kaşif, görüş için
 * sahte dost).
 * <ol>
 *   <li>Uzun menzil: 55 bloktaki rakibin bloğu (R hazırken) çizilir, nişangâh onu bulur, R kilitlenir ve kurşun ulaşır; 70 blokta
 *       blok yok, sunucu reddeder. R beklemedeyken uzak blok yok (varsayılan {@code mcUzakBlokBeklemede} 0).</li>
 *   <li>Duvar arkası (5 blok taş duvar, dostum rakibi görüyor): soluk blok çizilir, R kilitlenir ve kurşun ulaşır.</li>
 *   <li>Aynı sahne sis (dost uzakta): işaret yok, sunucu reddeder. Çalıdaki ve görünmez rakip: işaret yok, sunucu reddeder.</li>
 *   <li>Çizgi yetenek (E, ağ: yavaşlatır) duvar arkasındaki bloğa bakarken: bakış kilidi kurulmaz, E gerçek bakışla gider ve
 *       duvarda durur (karşı ölçüm: duvar kalkınca kilit kurulur ve E rakibi yavaşlatır).</li>
 *   <li>Normal vuruş duvar arkasındaki bloğa bakıp tıklayınca gitmez.</li>
 * </ol>
 * Sahte oyuncu hasar hattından hasar almaz: isabet ölçümleri etkiye bağlı (R kurşununun ömrü dolmadan bitmesi, E yavaşlatması).
 */
@Katman(Katman.ORTA)
public class UzakNisanTest extends GorunumOrtak {
	private static final String DOST = "GorDost";
	/** Duvar sahnesi: rakip 20 blok kuzeyde, 5 blok yüksek taş duvar 10 blok kuzeyde (x ±6). */
	private static final double DUVAR_Z = BEN.z - 10.5, DUVAR_RAKIP_Z = BEN.z - 20;
	private String ad;
	private int rakip;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			c.runOnClient(mc -> GorunumAyari.varsayilan());
			macKur(List.of());
			ad = gercekAd(s);
			caitlyn();
			rakip = rakipKur();
			s.runOnServer(sv -> sahte(sv, DOST, Takimlar.MAVI, "kasif", new Vec3(BEN.x + 30, BEN.y, BEN.z + 30)));
			c.waitTicks(10);
			try {
				uzunMenzil();
				duvarArkasi();
				sisVeCali();
				cizgiYetenek();
				normalVurus();
				gorunmez(); // en sonda: istemcideki görünmezlik süresi sonraki ölçümleri etkilemesin
			} finally {
				ayar("mcUzakBlokBeklemede", 0);
				ayar("mcDuvarArkasi", 1);
			}
			kapat();
		}
		bitir("Can cubuguna bakarak nisan: uzun menzil ve duvar arkasi (Ar-Ge 27 tur 5)");
	}

	// --- Kurulum --------------------------------------------------------------------------------------------------------

	/** Ben Caitlyn: Q, E ve R öğrenilmiş, mana dolu, beklemeler sıfır. */
	private void caitlyn() {
		s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), ChampionRegistry.get("serif_nisanci")));
		c.waitTicks(5);
		hazir();
		c.waitTicks(10);
		String sam = c.computeOnClient(mc -> SampiyonlarClient.durum.sampiyon());
		kontrol("istemcide sampiyon Caitlyn", sam, "serif_nisanci".equals(sam));
	}

	private void hazir() {
		s.runOnServer(sv -> {
			Statlar st = st(sv);
			st.derece[0] = Math.max(1, st.derece[0]);
			st.derece[2] = Math.max(1, st.derece[2]);
			st.derece[3] = Math.max(1, st.derece[3]);
			st.mana = st.maxMana();
			st.sonrakiSaldiri = 0;
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			Kanal.kes(oyuncu(sv));
		});
	}

	private void bakis(double yaw, double pitch) {
		s.runCommand("tp " + ad + " " + BEN.x + " " + BEN.y + " " + BEN.z + " " + yaw + " " + pitch);
		c.waitTicks(3);
	}

	/** Rakibi ve dostu taşır (dost null: uzağa, görüş vermez). */
	private void yerlestir(Vec3 rakipYer, Vec3 dostYer) {
		Vec3 d = dostYer != null ? dostYer : new Vec3(BEN.x + 30, BEN.y, BEN.z + 30);
		s.runOnServer(sv -> {
			bul(sv, RAKIP).snapTo(rakipYer.x, rakipYer.y, rakipYer.z, 0, 0);
			bul(sv, DOST).snapTo(d.x, d.y, d.z, 180, 0);
			bul(sv, RAKIP).setHealth(bul(sv, RAKIP).getMaxHealth());
		});
		c.waitTicks(20);
	}

	private boolean gizli() {
		return s.computeOnServer(sv -> Sis.gizliMi(Takimlar.MAVI, bul(sv, RAKIP)));
	}

	private boolean kanalda() {
		return s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
	}

	/**
	 * Kuzeye bakışı {@code bas}'tan {@code son}'a (yukarı, eksi) {@code adim} derece tarar; istemcide {@code kosul} (aday
	 * kimliği üstünde) sağlanan açıların ortası (yoksa NaN).
	 */
	private double tara(String baslik, double bas, double son, double adim, java.util.function.Function<net.minecraft.client.Minecraft, Integer> aday) {
		List<Double> bulunan = new ArrayList<>();
		StringBuilder dokum = new StringBuilder();
		for (double p = bas; p >= son - 1.0E-6; p -= adim) {
			bakis(180, p);
			int id = c.computeOnClient(aday::apply);
			dokum.append(String.format("%.1f", p)).append(':').append(id == rakip ? "X" : id < 0 ? "-" : "?").append(' ');
			if (id == rakip) bulunan.add(p);
		}
		satir(baslik + " aci dokumu (X = rakip): " + dokum);
		return bulunan.isEmpty() ? Double.NaN : bulunan.get(bulunan.size() / 2);
	}

	/** Sunucuda doğrudan R (bakış şu anki açı) çubuk hedefiyle; @return {kabul farkı, kanal başladı mı} */
	private int[] sunucuR(int cubuk) {
		int k0 = s.computeOnServer(sv -> Hedefleme.cubukKabul);
		s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(3, 0, 0, 0, cubuk)));
		c.waitTicks(2);
		int k1 = s.computeOnServer(sv -> Hedefleme.cubukKabul);
		boolean kanal = kanalda();
		return new int[] {k1 - k0, kanal ? 1 : 0};
	}

	/** İstemciden R: tuş + (normal atış kipindeyse) onay tıkı. */
	private void istemciR() {
		c.getInput().pressKey(SampiyonlarClient.TUSLAR[3]);
		c.waitTicks(2);
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(4);
	}

	/**
	 * R kurşunu kanal bitince çıkar ve hedefe güdümlü uçar; ömrü ({@code mcKursunOmru} 10 sn) dolmadan, rakip canlıyken biterse
	 * hedefe ulaşmıştır (rüzgâr duvarı yok, yolda başka rakip şampiyon yok). Sahte oyuncu hasar almadığından can ölçülmez.
	 * @return {kurşun çıktı mı, ulaştığı tık (yoksa -1)}
	 */
	private int[] rKursunu() {
		boolean cikti = false;
		for (int i = 0; i < 100; i++) {
			c.waitTicks(1);
			boolean var = s.computeOnServer(sv -> durum(sv).sampiyon.hudAktifSureler(durum(sv))[3] == 1);
			if (var) cikti = true;
			else if (cikti) {
				int tik = i;
				return new int[] {1, s.computeOnServer(sv -> bul(sv, RAKIP).isAlive()) ? tik : -1};
			}
		}
		return new int[] {cikti ? 1 : 0, -1};
	}

	/** Bakış şu anki açıda E (çubuk hedefiyle ya da -1); @return sonraki 20 tıkta rakibin en büyük yavaşlama oranı. */
	private double eAt(double aci, int cubuk) {
		bakis(180, aci);
		s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(2, 0, 0, 0, cubuk)));
		double enCok = 0;
		for (int i = 0; i < 20; i++) {
			c.waitTicks(1);
			enCok = Math.max(enCok, s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(bul(sv, RAKIP))));
		}
		c.waitTicks(25); // yavaşlama (1 sn) bitsin
		hazir();
		return enCok;
	}

	// --- 1. Uzun menzil -----------------------------------------------------------------------------------------------

	private void uzunMenzil() {
		double rMenzil = c.computeOnClient(mc -> UzakNisan.menzil(true));
		kontrol("istemci: hazir R menzili ~62 blok (3500 birim)", rMenzil, Math.abs(rMenzil - 62) < 2);
		double sinir = s.computeOnServer(sv -> Hedefleme.cubukSiniri(rMenzil));
		kontrol("sunucu cubuk siniri R icin menzil + pay (eski sabit 48)", sinir, sinir > 60 && sinir < 67);
		double esya = s.computeOnServer(sv -> Hedefleme.cubukSiniri(0));
		kontrol("esya / buyu yolu (yetenek menzili yok): sinir 48 blok", esya, Math.abs(esya - 48) < 1.0E-6);

		Vec3 uzak = new Vec3(BEN.x, BEN.y, BEN.z - 55);
		yerlestir(uzak, new Vec3(BEN.x + 8, BEN.y, BEN.z - 52));
		kontrol("55 blok: dostum rakibi goruyor (sis yok)", gizli() ? 1 : 0, !gizli());
		bakis(180, 0);
		int[] blok = c.computeOnClient(mc -> new int[] {UzakNisan.uzakBlok, mc.level.getEntity(rakip) != null ? 1 : 0});
		kontrol("55 blok: rakip istemcide var ve blogu cizili (uzak blok)", blok[0] + "/" + blok[1], blok[0] >= 1 && blok[1] == 1);
		double aci = tara("55 blok", 1.0, -4.0, 0.2, mc -> CubukNisani.hedefId());
		kontrol("55 blok: nisangah rakibin blogunu bulur (aci)", aci, !Double.isNaN(aci));
		if (!Double.isNaN(aci)) {
			bakis(180, aci);
			ekran("uzak-nisan-55-blok");
			istemciR();
			kontrol("55 blok: cubuga bakip R kilitlenir (kanal)", kanalda() ? 1 : 0, kanalda());
			int[] k = rKursunu();
			kontrol("55 blok: R kursunu cikar ve rakibe ulasir (tik)", k[0] + "/" + k[1], k[0] == 1 && k[1] >= 0);
		}
		// Karşı ölçüm: aynı açıda çubuk hedefi yokken R kimseyi bulmaz
		hazir();
		bakis(180, Double.isNaN(aci) ? -1 : aci);
		int[] bos = sunucuR(-1);
		kontrol("karsi olcum: 55 blok, cubuk hedefi yokken R hedef bulmaz", bos[1], bos[1] == 0);
		// R beklemede: uzak blok çizilmez (varsayılan); kip 1 ile çizilir
		s.runOnServer(sv -> {
			durum(sv).sayaclar[3] = 400;
			durum(sv).maksSayaclar[3] = 400;
		});
		c.waitTicks(10);
		int beklemede = c.computeOnClient(mc -> UzakNisan.uzakBlok);
		kontrol("R beklemedeyken 55 bloktaki blok cizilmez (mcUzakBlokBeklemede 0)", beklemede, beklemede == 0);
		ayar("mcUzakBlokBeklemede", 1);
		c.waitTicks(3);
		int kip1 = c.computeOnClient(mc -> UzakNisan.uzakBlok);
		kontrol("mcUzakBlokBeklemede 1: beklemede de cizilir", kip1, kip1 >= 1);
		ayar("mcUzakBlokBeklemede", 0);
		hazir();

		// 70 blok: R menzili dışı: blok yok, sunucu reddeder
		yerlestir(new Vec3(BEN.x, BEN.y, BEN.z - 70), new Vec3(BEN.x + 8, BEN.y, BEN.z - 67));
		kontrol("70 blok: dostum rakibi goruyor", gizli() ? 1 : 0, !gizli());
		bakis(180, 0);
		int uzak70 = c.computeOnClient(mc -> UzakNisan.uzakBlok);
		double aci70 = tara("70 blok", 1.0, -3.0, 0.2, mc -> CubukNisani.hedefId());
		kontrol("70 blok: blok cizilmez, nisangah bulmaz", uzak70 + "/" + aci70, uzak70 == 0 && Double.isNaN(aci70));
		// Sunucu: değiştirilmiş istemci kimliği yollasa da (bakış rakibe) reddedilir
		bakis(180, -0.6);
		int[] r70 = sunucuR(rakip);
		kontrol("70 blok: sunucu cubuk hedefini reddeder, R atilmaz", r70[0] + "/" + r70[1], r70[0] == 0 && r70[1] == 0);
		hazir();
	}

	// --- 2. Duvar arkası --------------------------------------------------------------------------------------------------

	private void duvarKur(boolean var) {
		s.runCommand("fill " + (int) Math.floor(BEN.x - 6) + " -60 " + (int) Math.floor(DUVAR_Z) + " " + (int) Math.floor(BEN.x + 6) + " -56 "
				+ (int) Math.floor(DUVAR_Z) + (var ? " stone" : " air"));
		c.waitTicks(3);
	}

	private Vec3 duvarRakibi() {
		return new Vec3(BEN.x, BEN.y, DUVAR_RAKIP_Z);
	}

	/** Dost: rakibin 8 blok doğusunda, duvarın ucunun ötesinde (rakibi görür, benim bloğuma binmez). */
	private Vec3 duvarDostu() {
		return new Vec3(BEN.x + 9, BEN.y, DUVAR_RAKIP_Z);
	}

	private double duvarAcisi = Double.NaN;

	private void duvarArkasi() {
		duvarKur(true);
		yerlestir(duvarRakibi(), duvarDostu());
		kontrol("duvar: dostum rakibi goruyor", gizli() ? 1 : 0, !gizli());
		boolean hat = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.Gorus.gorunur((net.minecraft.world.entity.player.Player) mc.level.getEntity(rakip)));
		kontrol("duvar: benim gorus hattim yok (Gorus.gorunur false)", hat ? 1 : 0, !hat);
		bakis(180, 0);
		int d = c.computeOnClient(mc -> UzakNisan.duvarArkasi);
		kontrol("duvar: soluk blok cizilir (R hazir)", d, d == 1);
		duvarAcisi = tara("duvar arkasi", 2.0, -10.0, 0.25, mc -> CubukNisani.duvarAdayi());
		kontrol("duvar: nisangah soluk bloku bulur", duvarAcisi, !Double.isNaN(duvarAcisi));
		if (Double.isNaN(duvarAcisi)) return;
		bakis(180, duvarAcisi);
		int hid = c.computeOnClient(mc -> CubukNisani.hedefId());
		kontrol("duvar: yetenek hedefi rakip", hid, hid == rakip);
		ekran("uzak-nisan-duvar-arkasi");
		int duvar0 = s.computeOnServer(sv -> Hedefleme.kilitDuvar);
		istemciR();
		kontrol("duvar: cubuga bakip R kilitlenir (kanal)", kanalda() ? 1 : 0, kanalda());
		int duvar1 = s.computeOnServer(sv -> Hedefleme.kilitDuvar);
		kontrol("duvar: bakis kilidi kurulmadi (gorus hatti yok)", duvar1 - duvar0, duvar1 > duvar0);
		int[] k = rKursunu();
		kontrol("duvar: R kursunu duvar arkasindaki rakibe ulasir (tik)", k[0] + "/" + k[1], k[0] == 1 && k[1] >= 0);
		hazir();
		// R beklemedeyken soluk blok yok (kip 1); kip 2 her zaman
		s.runOnServer(sv -> {
			durum(sv).sayaclar[3] = 400;
			durum(sv).maksSayaclar[3] = 400;
		});
		c.waitTicks(10);
		int bek = c.computeOnClient(mc -> UzakNisan.duvarArkasi);
		kontrol("duvar: R beklemedeyken soluk blok yok (mcDuvarArkasi 1)", bek, bek == 0);
		ayar("mcDuvarArkasi", 2);
		c.waitTicks(3);
		int kip2 = c.computeOnClient(mc -> UzakNisan.duvarArkasi);
		kontrol("mcDuvarArkasi 2: beklemede de cizilir", kip2, kip2 == 1);
		ekran("uzak-nisan-duvar-kip2-beklemede");
		ayar("mcDuvarArkasi", 1);
		hazir();
	}

	// --- 3. Sis, çalı, görünmez ----------------------------------------------------------------------------------------

	private void sisVeCali() {
		// Aynı duvar sahnesi, dost uzakta: rakip siste
		yerlestir(duvarRakibi(), null);
		int t = bekle(40, sv -> Sis.gizliMi(Takimlar.MAVI, bul(sv, RAKIP)));
		kontrol("sis: dost yokken rakip siste", t, t >= 0);
		c.waitTicks(5);
		bakis(180, 0);
		int d = c.computeOnClient(mc -> UzakNisan.duvarArkasi);
		double aci = tara("sis", 2.0, -10.0, 0.5, mc -> CubukNisani.hedefId());
		kontrol("sis: isaret yok, nisangah bulmaz", d + "/" + aci, d == 0 && Double.isNaN(aci));
		bakis(180, Double.isNaN(duvarAcisi) ? -3 : duvarAcisi);
		ekran("uzak-nisan-duvar-sis");
		int[] r = sunucuR(rakip);
		kontrol("sis: sunucu reddeder, R atilmaz", r[0] + "/" + r[1], r[0] == 0 && r[1] == 0);
		hazir();

		// Çalı: duvarsız, 12 blok önümde 3×3 uzun çimen; rakip içinde, dost dışında
		duvarKur(false);
		int x = (int) Math.floor(BEN.x), z = (int) Math.floor(BEN.z - 12);
		s.runCommand("fill " + (x - 1) + " -60 " + (z - 1) + " " + (x + 1) + " -60 " + (z + 1) + " minecraft:tall_grass[half=lower]");
		s.runCommand("fill " + (x - 1) + " -59 " + (z - 1) + " " + (x + 1) + " -59 " + (z + 1) + " minecraft:tall_grass[half=upper]");
		yerlestir(new Vec3(BEN.x, BEN.y, BEN.z - 12), new Vec3(BEN.x + 6, BEN.y, BEN.z - 12));
		int tc = bekle(40, sv -> Sis.gizliMi(Takimlar.MAVI, bul(sv, RAKIP)));
		kontrol("cali: rakip calida gizli (dost disarida)", tc, tc >= 0);
		bakis(180, 0);
		double acic = tara("cali", 4.0, -12.0, 0.5, mc -> CubukNisani.hedefId());
		kontrol("cali: nisangah bulmaz", acic, Double.isNaN(acic));
		bakis(180, -4);
		int[] rc = sunucuR(rakip);
		kontrol("cali: sunucu reddeder, R atilmaz", rc[0] + "/" + rc[1], rc[0] == 0 && rc[1] == 0);
		s.runCommand("fill " + (x - 1) + " -60 " + (z - 1) + " " + (x + 1) + " -59 " + (z + 1) + " air");
		hazir();
		duvarKur(true);
	}

	// --- 4. Çizgi yetenek --------------------------------------------------------------------------------------------

	private void cizgiYetenek() {
		// E menzili ~14 blok: rakip 12,5 blokta, duvar (10,5) arada; dost doğuda, duvarın ucunun ötesinde rakibi görür
		Vec3 yakin = new Vec3(BEN.x, BEN.y, BEN.z - 12.5);
		yerlestir(yakin, new Vec3(BEN.x + 9, BEN.y, BEN.z - 12.5));
		kontrol("cizgi: dostum rakibi goruyor", gizli() ? 1 : 0, !gizli());
		bakis(180, 0);
		double aci = tara("cizgi", 2.0, -14.0, 0.25, mc -> CubukNisani.duvarAdayi());
		kontrol("cizgi: soluk blok bulundu", aci, !Double.isNaN(aci));
		if (Double.isNaN(aci)) return;
		bakis(180, aci);
		// Sunucu: kilit yok, getLookAngle gerçek bakış
		double[] k = s.computeOnServer(sv -> {
			Hedefleme.baslat(false, false);
			try {
				Hedefleme.cubukBaslat(oyuncu(sv), rakip, 23);
				Vec3 bak = oyuncu(sv).getLookAngle(), gercek = Hedefleme.gercekBakis(oyuncu(sv));
				return new double[] {Hedefleme.cubukHedefi(oyuncu(sv)) != null ? 1 : 0, Hedefleme.bakisKilidi(oyuncu(sv)) != null ? 1 : 0,
						bak.distanceTo(gercek)};
			} finally {
				Hedefleme.bitir();
			}
		});
		kontrol("cizgi: duvar arkasi bloku kabul, kilit yok, bakis gercek", k[0] + "/" + k[1] + "/" + String.format("%.4f", k[2]),
				k[0] == 1 && k[1] == 0 && k[2] < 1.0E-6);
		// E: çubuk hedefiyle ve karşı ölçüm (hedefsiz) aynı açıda; ikisi de duvarda durur (yavaşlatma yok)
		hazir();
		int kilit0 = s.computeOnServer(sv -> Hedefleme.kilitKurulan);
		double y1 = eAt(aci, rakip);
		int kilit1 = s.computeOnServer(sv -> Hedefleme.kilitKurulan);
		double y2 = eAt(aci, -1);
		kontrol("cizgi: cubuk hedefiyle E duvara gomulmez/donmez, hedefsizle ayni (iki yavaslatma)", y1 + " / " + y2 + " / kilit " + (kilit1 - kilit0),
				kilit1 == kilit0 && y1 < 1.0E-6 && y2 < 1.0E-6);
		// Karşı ölçüm: duvar kalkınca aynı açıda kilit kurulur, E gövdeye yönelir ve rakibi yavaşlatır
		duvarKur(false);
		c.waitTicks(5);
		double y3 = eAt(aci, rakip);
		int kilit2 = s.computeOnServer(sv -> Hedefleme.kilitKurulan);
		kontrol("karsi olcum: duvarsiz ayni acida kilit kurulur, E rakibi yavaslatir", y3 + " / kilit " + (kilit2 - kilit1),
				kilit2 > kilit1 && y3 > 0.4);
		duvarKur(true);
		bakis(180, 0);
		hazir();
	}

	// --- 5. Normal vuruş ----------------------------------------------------------------------------------------------

	private void normalVurus() {
		// Saldırı menzilinde (650 ≈ 11,6 blok): rakip 9 blok, duvar 4,5 blokta
		duvarKur(false);
		String dz = Integer.toString((int) Math.floor(BEN.z - 4.5));
		s.runCommand("fill " + (int) Math.floor(BEN.x - 5) + " -60 " + dz + " " + (int) Math.floor(BEN.x + 5) + " -56 " + dz + " stone");
		yerlestir(new Vec3(BEN.x, BEN.y, BEN.z - 9), new Vec3(BEN.x + 7, BEN.y, BEN.z - 9));
		kontrol("vurus: dostum rakibi goruyor", gizli() ? 1 : 0, !gizli());
		double aci = tara("vurus", 2.0, -25.0, 0.5, mc -> CubukNisani.duvarAdayi());
		kontrol("vurus: soluk blok bulundu", aci, !Double.isNaN(aci));
		if (!Double.isNaN(aci)) {
			bakis(180, aci);
			int[] h = c.computeOnClient(mc -> new int[] {CubukNisani.hedefId(), CubukNisani.rakipVarlik(x -> true) == null ? -1 : CubukNisani.rakipVarlik(x -> true).getId()});
			kontrol("vurus: yetenek hedefi rakip, normal vurus hedefi yok", h[0] + "/" + h[1], h[0] == rakip && h[1] == -1);
			ekran("uzak-nisan-duvar-vurus");
			s.runOnServer(sv -> st(sv).sonrakiSaldiri = 0);
			c.getInput().pressKey(o -> o.keyAttack);
			c.waitTicks(20);
			boolean vurdu = s.computeOnServer(sv -> st(sv).sonrakiSaldiri > sv.overworld().getGameTime() - 20);
			kontrol("vurus: duvar arkasindaki bloka tiklayinca normal vurus gitmez", vurdu ? "vurdu" : "-", !vurdu);
		}
		s.runCommand("fill " + (int) Math.floor(BEN.x - 5) + " -60 " + dz + " " + (int) Math.floor(BEN.x + 5) + " -56 " + dz + " air");
	}

	/** Görünmez rakip: duvar arkası, dost görüyor ama rakip görünmez (çubuk hedefi olmaz). */
	private void gorunmez() {
		duvarKur(true);
		yerlestir(duvarRakibi(), duvarDostu());
		s.runOnServer(sv -> Gorunmezlik.ver(bul(sv, RAKIP), 600));
		c.waitTicks(10);
		bakis(180, 0);
		int dg = c.computeOnClient(mc -> UzakNisan.duvarArkasi);
		double acig = tara("gorunmez", 2.0, -10.0, 0.5, mc -> CubukNisani.hedefId());
		kontrol("gorunmez: isaret yok, nisangah bulmaz", dg + "/" + acig, dg == 0 && Double.isNaN(acig));
		bakis(180, Double.isNaN(duvarAcisi) ? -3 : duvarAcisi);
		int[] rg = sunucuR(rakip);
		kontrol("gorunmez: sunucu reddeder, R atilmaz", rg[0] + "/" + rg[1], rg[0] == 0 && rg[1] == 0);
		s.runOnServer(sv -> Gorunmezlik.kaldir(bul(sv, RAKIP)));
		hazir();

	}

	/** {@code gorunum.json → gosterge} ayarını (istemci ve sunucu aynı nesne) değiştirir. */
	private void ayar(String ad, double deger) {
		BirimGorunumu.ayar().getAsJsonObject("gosterge").addProperty(ad, deger);
	}
}
