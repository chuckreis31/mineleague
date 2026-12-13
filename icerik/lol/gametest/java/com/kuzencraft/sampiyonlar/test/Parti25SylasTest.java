package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.KitOdunc;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.KirikZincir;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Input;

/**
 * 25. parti: Sylas (iç kimlik {@code kirik_zincir}) ve ortak ödünç kitin tek yuva kipi ({@code KitOdunc.Ayar.tekYuva},
 * {@code Statlar.yansima}). Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi
 * takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok, kritik yok).
 * SG 61 + 3×17 = 112, YG 0.
 * <ul>
 *   <li>Pasif: yetenek yük verir ve saldırı hızını artırır; yüklü vuruş ana hedefe SG×1,3, çevredekine SG×0,4 büyü.</li>
 *   <li>Q: zincir 120, patlama 280 (5. derece); W: atılma + 215 büyü + yaralıyken iki kat iyileşme; E: atılma, Kaçır 280 +
 *       havaya kaldırma.</li>
 *   <li>R: iki ayrı rakibin ultisi (Lux: YG oranlı, Darius: bonus SG oranlı → YG'ye döner) Sylas'ın istatistikleri ve Gasp'ın
 *       derecesiyle çalışır; aynı hedef kilidi; atıldıktan sonra ödünç temiz biter (statlar, kit, Gasp beklemesi).</li>
 * </ul>
 */
public class Parti25SylasTest extends TestTabani {
	private static final double SG = 61 + 3 * 17;
	private static final String ID = "kirik_zincir";
	private static final UUID LUX = UUID.fromString("00000000-0000-0000-0000-0000000f2501");
	private static final UUID DARIUS = UUID.fromString("00000000-0000-0000-0000-0000000f2502");

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		this.ekranOnEki = "parti25sylas-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			zincir();
			pasif();
			kralKatili();
			firar();
			gaspLux();
			gaspDarius();
			gaspKilidi();
			gorunum();

			s.runOnServer(sv -> {
				KitOdunc.bitir(oyuncu(sv), KitOdunc.Neden.SIFIRLAMA);
				for (UUID u : new UUID[] {LUX, DARIUS}) {
					FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(u, "SylasHedef"));
					AbilityManager.sampiyonSec(f, null);
					Takimlar.katil(f, null);
					AbilityManager.durumuAt(u);
				}
			});
			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti25sylas-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("25. parti (Sylas) testleri başarısız: " + hatalar);
	}

	private void sifir() {
		s.runOnServer(sv -> KitOdunc.bitir(oyuncu(sv), KitOdunc.Neden.SIFIRLAMA));
		temizle();
		hazirla(ID);
		s.runOnServer(sv -> KirikZincir.kilitleriSil(oyuncu(sv)));
		KirikZincir.sonQIlk = KirikZincir.sonQPatlama = KirikZincir.sonW = KirikZincir.sonWIyilesme = -1;
		KirikZincir.sonE = KirikZincir.sonPasif = KirikZincir.sonPasifIkincil = -1;
		KirikZincir.sonGasp = null;
	}

	private int yuk() {
		return s.computeOnServer(sv -> KirikZincir.yuk(AbilityManager.asilDurum(oyuncu(sv))));
	}

	private double lolCan() {
		return s.computeOnServer(sv -> Hasar.lolCan(oyuncu(sv), oyuncu(sv).getHealth()));
	}

	private boolean aktif() {
		return s.computeOnServer(sv -> KitOdunc.aktif(oyuncu(sv)));
	}

	private double uzaklik(int kukla) {
		return s.computeOnServer(sv -> oyuncu(sv).distanceTo(kuklaVarlik(sv, kukla)));
	}

	// --- Q: Kırbaç Zincir ----------------------------------------------------------------------------------------------------

	private void zincir() {
		sifir();
		int k = kukla(0, 8);
		s.runCommand("tp @p 0.5 -60 0.5 0 11"); // nişan yerde ~8 blok önde
		c.waitTicks(2);
		yetenek(0);
		c.waitTicks(3);
		float erken = kayip(k);
		c.waitTicks(7);
		float ilk = kayip(k);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, k)));
		c.waitTicks(4);
		f5Ekran("q");
		c.waitTicks(10);
		float toplam = kayip(k);
		kontrol("Sylas Q: gecikmeden önce hasar yok", erken, erken == 0);
		kontrol("Sylas Q: zincir 120 büyü (5. derece)", ilk, Math.abs(ilk - 120) < 1.5 && Math.abs(KirikZincir.sonQIlk - 120) < 0.01);
		kontrol("Sylas Q: zincir %35 yavaşlattı", yavas, Math.abs(yavas - 0.35) < 0.01);
		kontrol("Sylas Q: patlama 280 (toplam 400)", toplam, Math.abs(toplam - 400) < 1.5 && Math.abs(KirikZincir.sonQPatlama - 280) < 0.01);
		kontrol("Sylas Q: bir yük verdi", yuk(), yuk() == 1);
	}

	// --- Pasif: Petrisit Patlaması ---------------------------------------------------------------------------------------------

	private void pasif() {
		sifir();
		int ana = kukla(0, 2.5);
		int yan = kukla(2.5, 4);
		double shOnce = s.computeOnServer(sv -> st(sv).saldiriHizi());
		s.runCommand("tp @p 0.5 -60 0.5 0 60"); // Q yere, kuklalardan uzağa değil: kuklalar hasar alır, ölçüm farkla
		yetenek(0);
		c.waitTicks(25);
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		double shSonra = s.computeOnServer(sv -> st(sv).saldiriHizi());
		float anaOnce = kayip(ana), yanOnce = kayip(yan);
		saldir(ana);
		c.waitTicks(8);
		float anaFark = kayip(ana) - anaOnce, yanFark = kayip(yan) - yanOnce;
		kontrol("Sylas pasif: yük saldırı hızını artırdı (" + String.format("%.3f → %.3f", shOnce, shSonra) + ")", shSonra,
				shSonra > shOnce + 0.3);
		kontrol("Sylas pasif: ana hedefe SG×1,3 = " + String.format("%.1f", SG * 1.3) + " büyü", anaFark, Math.abs(anaFark - SG * 1.3) < 1.5);
		kontrol("Sylas pasif: çevredekine SG×0,4 = " + String.format("%.1f", SG * 0.4) + " büyü", yanFark, Math.abs(yanFark - SG * 0.4) < 1.5);
		kontrol("Sylas pasif: yük harcandı", yuk(), yuk() == 0);
		// Yük yokken düz vuruş: fiziksel SG
		float once = kayip(ana);
		saldir(ana);
		c.waitTicks(8);
		float duz = kayip(ana) - once;
		kontrol("Sylas pasif: yüksüz vuruş düz SG (" + SG + ")", duz, Math.abs(duz - SG) < 1.5);
	}

	// --- W: Kral Katili ------------------------------------------------------------------------------------------------------

	private void kralKatili() {
		sifir();
		int k = kukla(0, 6);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.3F));
		double canOnce = lolCan();
		yetenek(1);
		c.waitTicks(4);
		f5Ekran("w");
		c.waitTicks(8);
		float h = kayip(k);
		double iyilesme = lolCan() - canOnce;
		double yakin = uzaklik(k);
		kontrol("Sylas W: hedefe atıldı (uzaklık " + String.format("%.2f", yakin) + ")", yakin, yakin < 2.5);
		kontrol("Sylas W: 215 büyü (5. derece)", h, Math.abs(h - 215) < 1.5);
		// %30 canda (≤ %40): en çok iyileşme = 100 × 2 = 200 (+ birkaç tick can yenilemesi)
		kontrol("Sylas W: yaralıyken iki kat iyileşme (200)", iyilesme, Math.abs(KirikZincir.sonWIyilesme - 200) < 0.5 && iyilesme > 195 && iyilesme < 215);
		// Tam canda en az iyileşme
		sifir();
		kukla(0, 6);
		yetenek(1);
		c.waitTicks(12);
		kontrol("Sylas W: tam canda en az iyileşme (100)", KirikZincir.sonWIyilesme, Math.abs(KirikZincir.sonWIyilesme - 100) < 0.5);
	}

	// --- E: Firar / Kaçır ----------------------------------------------------------------------------------------------------

	private void firar() {
		sifir();
		int k = kukla(0, 13);
		double zOnce = s.computeOnServer(sv -> oyuncu(sv).getZ());
		yetenek(2);
		c.waitTicks(10);
		double zSonra = s.computeOnServer(sv -> oyuncu(sv).getZ());
		int pencere = s.computeOnServer(sv -> AbilityManager.asilDurum(oyuncu(sv)).sayaclar[2]);
		// 400 birim = 7,1 blok; MC: varıştan sonra istemci ivmesi 1-2 blok daha taşır (öteki atılmalar gibi, EsyaBuyucuTest)
		kontrol("Sylas E: Firar ~7 blok öne atıldı (" + String.format("%.2f", zSonra - zOnce) + ")", zSonra - zOnce, zSonra - zOnce > 6 && zSonra - zOnce < 9.5);
		kontrol("Sylas E: Firar beklemesi başladı", pencere, pencere > 0);
		kontrol("Sylas E: Firar yük verdi", yuk(), yuk() == 1);
		yetenek(2);
		c.waitTicks(15);
		boolean hava = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, k)));
		f5Ekran("e");
		c.waitTicks(6);
		float h = kayip(k);
		double yakin = uzaklik(k);
		kontrol("Sylas E: Kaçır hedefe çekti (uzaklık " + String.format("%.2f", yakin) + ")", yakin, yakin < 2.5);
		kontrol("Sylas E: Kaçır 280 büyü", h, Math.abs(h - 280) < 1.5);
		kontrol("Sylas E: Kaçır havaya kaldırdı", hava, hava);
		kontrol("Sylas E: Kaçır da yük verdi", yuk(), yuk() == 2);
	}

	// --- R: Gasp ------------------------------------------------------------------------------------------------------------

	/** Oyuncunun (dx, dz) ötesinde, kırmızı takımda {@code sampiyon} seçmiş sahte rakip. */
	private void rakip(UUID u, String sampiyon, double dx, double dz) {
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(u, "SylasHedef"));
			Takimlar.katil(f, Takimlar.KIRMIZI);
			AbilityManager.sampiyonSec(f, ChampionRegistry.get(sampiyon));
			StatMotoru.uygula(f, AbilityManager.durum(f).statlar);
			f.setHealth(f.getMaxHealth());
			f.setPos(p.getX() + dx, p.getY(), p.getZ() + dz);
		});
	}

	private boolean gasp(UUID u) {
		return s.computeOnServer(sv -> KirikZincir.gaspDene(oyuncu(sv), FakePlayer.get(sv.overworld(), new GameProfile(u, "SylasHedef"))));
	}

	/** Lux'un ultisi (YG oranlı): Sylas'ın YG'siyle ve Gasp'ın 3. derecesiyle: 500 + YG×1,2. */
	private void gaspLux() {
		sifir();
		rakip(LUX, "isik_buyucusu", 3, 6);
		// Sylas'a 100 YG ve 50 bonus SG; misafir aynı statları görmeli
		s.runOnServer(sv -> {
			st(sv).kaliciAyarla("ap", "test_yg", 100);
			st(sv).kaliciAyarla("ad", "test_sg", 50);
		});
		Statlar asilSt = s.computeOnServer(sv -> st(sv));
		double ygAsil = s.computeOnServer(sv -> st(sv).ap());
		boolean oldu = gasp(LUX);
		c.waitTicks(2);
		kontrol("Sylas R: Lux'un ultisi çalındı", KirikZincir.sonGasp, oldu && "isik_buyucusu".equals(KirikZincir.sonGasp) && aktif());
		String r = s.computeOnServer(sv -> KitOdunc.kayit(oyuncu(sv)).yuvaDurumu(3).sampiyon.id());
		String q = s.computeOnServer(sv -> KitOdunc.kayit(oyuncu(sv)).yuvaDurumu(0).sampiyon.id());
		String etkin = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sampiyon.id());
		boolean ayniSt = s.computeOnServer(sv -> st(sv) == asilSt);
		double ygMisafir = s.computeOnServer(sv -> KitOdunc.kayit(oyuncu(sv)).yuvaDurumu(3).statlar.ap());
		int derece = s.computeOnServer(sv -> KitOdunc.kayit(oyuncu(sv)).yuvaDurumu(3).statlar.derece[3]);
		kontrol("Sylas R: ulti yuvası Lux'un, Q yuvası Sylas'ın", r + "/" + q, "isik_buyucusu".equals(r) && ID.equals(q));
		kontrol("Sylas R: etkin durum ve statlar Sylas'ın", etkin, ID.equals(etkin) && ayniSt);
		kontrol("Sylas R: çalınan ulti Sylas'ın YG'sini görür (" + ygAsil + ")", ygMisafir, Math.abs(ygMisafir - ygAsil) < 0.01 && ygAsil >= 100);
		kontrol("Sylas R: çalınan ulti Gasp'ın derecesinde (3)", derece, derece == 3);
		kontrol("Sylas R: Gasp yük verdi", yuk(), yuk() == 1);
		int k = kukla(0, 8);
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(10);
		f5Ekran("r-lux");
		c.waitTicks(30);
		float h = kayip(k);
		double beklenen = 500 + ygAsil * 1.2;
		kontrol("Sylas R: Lux ultisi 500 + YG×1,2 = " + beklenen, h, Math.abs(h - beklenen) < 2);
		kontrol("Sylas R: çalınan ulti atılınca ödünç bitti", aktif(), !aktif());
		int gaspBekleme = s.computeOnServer(sv -> AbilityManager.asilDurum(oyuncu(sv)).sayaclar[3]);
		String sonra = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sampiyon.id());
		boolean ayniSonra = s.computeOnServer(sv -> st(sv) == asilSt && st(sv).yansimaKaynagi == null);
		double ygSonra = s.computeOnServer(sv -> st(sv).ap());
		double manaYuzde = s.computeOnServer(sv -> st(sv).mana / st(sv).maxMana());
		kontrol("Sylas R: ulti atılınca Gasp beklemesi başladı", gaspBekleme, gaspBekleme > 20 * 25);
		kontrol("Sylas R: bitince temiz dönüş (kit, statlar)", sonra, ID.equals(sonra) && ayniSonra && Math.abs(ygSonra - ygAsil) < 0.01);
		kontrol("Sylas R: çalınan ulti bedelsiz (mana dolu)", manaYuzde, manaYuzde > 0.98);
		kontrol("Sylas R: çalınan ultiyi atmak da yük verdi", yuk(), yuk() == 2);
	}

	/** Darius'un ultisi (bonus SG oranlı, YG oranı yok): bonus SG×0,75 → bonus SG yerine YG×0,4 ile: 375 + YG×0,3. */
	private void gaspDarius() {
		sifir();
		rakip(DARIUS, "kanli_balta", -3, 6);
		s.runOnServer(sv -> {
			st(sv).kaliciAyarla("ap", "test_yg", 100);
			st(sv).kaliciAyarla("ad", "test_sg", 50);
		});
		double yg = s.computeOnServer(sv -> st(sv).ap());
		double sgAsil = s.computeOnServer(sv -> st(sv).bonusAd());
		boolean oldu = gasp(DARIUS);
		c.waitTicks(2);
		double sgMisafir = s.computeOnServer(sv -> KitOdunc.kayit(oyuncu(sv)).yuvaDurumu(3).statlar.bonusAd());
		double sgToplam = s.computeOnServer(sv -> KitOdunc.kayit(oyuncu(sv)).yuvaDurumu(3).statlar.ad());
		kontrol("Sylas R: Darius'un ultisi çalındı", KirikZincir.sonGasp, oldu && "kanli_balta".equals(KirikZincir.sonGasp));
		kontrol("Sylas R: YG'siz ultide bonus SG = YG×0,4 (" + yg * 0.4 + "; asıl bonus SG " + sgAsil + ")", sgMisafir,
				Math.abs(sgMisafir - yg * 0.4) < 0.01);
		kontrol("Sylas R: YG'siz ultide toplam SG = YG×0,6", sgToplam, Math.abs(sgToplam - yg * 0.6) < 0.01);
		int k = kukla(0, 3);
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(20);
		float h = kayip(k);
		double beklenen = 375 + yg * 0.4 * 0.75;
		kontrol("Sylas R: Darius ultisi 375 + YG×0,4×0,75 = " + beklenen + " gerçek", h, Math.abs(h - beklenen) < 2);
		c.waitTicks(10);
		double sgSonra = s.computeOnServer(sv -> st(sv).bonusAd());
		kontrol("Sylas R: bitince Sylas'ın kendi bonus SG'si (" + sgAsil + ")", sgSonra, !aktif() && Math.abs(sgSonra - sgAsil) < 0.01);
	}

	/** Aynı hedefe ikinci Gasp kilitli (hedefin ulti beklemesinin %200'ü, en az 40 sn); süre dolunca çalınan ulti biter. */
	private void gaspKilidi() {
		sifir();
		rakip(LUX, "isik_buyucusu", 3, 6);
		boolean ilk = gasp(LUX);
		long kilit = s.computeOnServer(sv -> KirikZincir.kilit(oyuncu(sv), FakePlayer.get(sv.overworld(), new GameProfile(LUX, "SylasHedef"))));
		// Beklenen: hedefin kendi ulti derecesindeki taban beklemesinin %200'ü (en az 40 sn)
		double beklenen = s.computeOnServer(sv -> {
			PlayerState h = AbilityManager.asilDurum(FakePlayer.get(sv.overworld(), new GameProfile(LUX, "SylasHedef")));
			int d = Math.max(1, h.statlar.derece[3]);
			return Math.max(40, 2 * ChampionRegistry.get("isik_buyucusu").lol().yetenek(3).bekleme(d));
		});
		s.runOnServer(sv -> KitOdunc.bitir(oyuncu(sv), KitOdunc.Neden.SURE));
		c.waitTicks(2);
		boolean bitti = !aktif();
		boolean ikinci = gasp(LUX);
		kontrol("Sylas R: aynı hedef kilidi " + kilit / 20 + " sn (beklenen " + beklenen + ")", kilit, ilk && kilit > 20 * (beklenen - 1) && kilit <= 20 * beklenen);
		kontrol("Sylas R: süre dolunca ödünç bitti", bitti, bitti);
		kontrol("Sylas R: kilitliyken aynı hedef çalınamaz", ikinci, !ikinci && !aktif());
		// Başka hedef (Darius) kilitli değil
		rakip(DARIUS, "kanli_balta", -3, 6);
		boolean baska = gasp(DARIUS);
		kontrol("Sylas R: başka hedef çalınabilir", baska, baska && aktif());
		s.runOnServer(sv -> KitOdunc.bitir(oyuncu(sv), KitOdunc.Neden.SIFIRLAMA));
	}

	private void gorunum() {
		sifir();
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			mc.gui.hud.getChat().clearMessages(false);
		});
		c.waitTicks(70); // eylem çubuğu yazısı (Gasp kilidi) sönsün
		c.takeScreenshot(ekranOnEki + "skin-on");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		c.waitTicks(2);
	}
}
