package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.SerifNisanci;
import com.kuzencraft.sampiyonlar.client.GorunumAyari;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.efekt.CubukNisani;
import com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru;
import com.kuzencraft.sampiyonlar.client.efekt.KatmanAnahtari;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Ar-Ge 27 tur 3 (kullanıcı, 12.12.2026): yetenekler rakibin can çubuğuna bakarak da atılır; Caitlyn'in kapanına / ağına
 * yakalanan hedefte Kafadan Vuruş nişanı çıkar; Kozunu Oyna kurşunu duvardan geçer.
 * <ol>
 *   <li>Sunucu kuralı (kuklayla, maçsız): havaya bakan hedefli yetenek çubuk hedefi olmadan seçmez, olunca seçer; çizgi yetenek
 *       gövdeye yönelir; arkadaki / dost birimin kimliği kabul edilmez.</li>
 *   <li>Caitlyn: kapan → nişan işareti (yalnız kendisine), Kafadan Vuruş'la kalkar; R kanalı ve kurşunu araya duvar girince de sürer.</li>
 *   <li>İstemci yolu (maçta sahte rakip): nişangâh baş üstü bloğundayken {@link CubukNisani} onu bulur, normal vuruş ve
 *       yetenek paketi onu taşır; gövdeye ya da boşluğa bakınca bulmaz.</li>
 *   <li>Tur 4 (öbür birimler): minyon, canavar ve kule çubuğu da bulunur; şampiyon bloğu öbür çubuktan önce gelir; minyon
 *       çubuğuna bakıp tıklayınca vuruş başlar; minyon çubuğundayken çizgi yetenek yön değiştirmez (kilit yalnız
 *       şampiyonda); Tutuştur rakip şampiyona, Çarp canavara çubuktan gider (yakındaki yem birime değil).</li>
 *   <li>Tur 5 (küçük düzeltmeler): dost minyon çubuğu rakibinkinin önündeyken rakip seçilir (normal vuruş yalnız rakibi
 *       alır); hedefli eşya etkini (Şimşek) çubuk hedefini kullanır.</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class CubukNisanTest extends GorunumOrtak {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			sunucuKurali();
			isaret();
			duvar();
			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			c.runOnClient(mc -> GorunumAyari.varsayilan());
			// Kurt kampı arkamda (güneyde): Çarp ölçümü (kamp 1. dakikada doğar; istemci yolu o zamana dek biter)
			macKur(List.of(new VadiNoktalari.KampNoktasi("kurtlar", BEN.x, BEN.z + 7)));
			istemciYolu();
			Kule.kulelerKapali = true; // ölçülen kule bana ateş etmesin (antrenman aracı)
			try {
				oncelik();
				minyonCubugu();
				ustUste();
				rakipOnceligi();
				esyaCubugu();
				tutustur();
				kuleCubugu();
				carp();
			} finally {
				Kule.kulelerKapali = false;
			}
			kapat();
		}
		bitir("Can çubuğuna bakarak nişan, Caitlyn işareti, R duvardan geçer (Ar-Ge 27 tur 3)");
	}

	private void bak(double pitch) {
		s.runCommand("tp @p 0.5 -60 0.5 0 " + pitch);
		c.waitTicks(3);
	}

	private void kullan(int slot, int cubukHedef) {
		s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(slot, 0, 0, 0, cubukHedef)));
	}

	private boolean kanalda() {
		return s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
	}

	// --- 1. Sunucu kuralı ---------------------------------------------------------------------------------------------

	private void sunucuKurali() {
		// R (hedefli): 12 bloktaki kuklanın 20 derece üstüne bakıyorum (ışın başın ~3 blok üstünden geçer)
		hazirla("serif_nisanci");
		int h = kukla(0, 12);
		bak(-20);
		kullan(3, -1);
		c.waitTicks(2);
		kontrol("cubuk hedefi yokken havaya bakan R hedef bulmaz", kanalda() ? 1 : 0, !kanalda());
		kullan(3, h);
		c.waitTicks(3);
		kontrol("cubuk hedefiyle R kilitlenir (kanal basladi)", kanalda() ? 1 : 0, kanalda());
		c.waitTicks(35);
		float r = kayip(h);
		kontrol("cubuk hedefiyle R: 650 fiziksel", r, Math.abs(r - 650) < 1);
		temizle();

		// Q (çizgi): 25 derece yukarı bakarken çubuk hedefi yoksa başın üstünden geçer, varsa gövdeye yönelir
		hazirla("serif_nisanci");
		int q = kukla(0, 10);
		bak(-25);
		kullan(0, -1);
		c.waitTicks(28);
		float q0 = kayip(q);
		kontrol("cubuk hedefi yokken yukari atilan Q iskalar", q0, q0 < 0.5);
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		kullan(0, q);
		c.waitTicks(28);
		float q1 = kayip(q);
		kontrol("cubuk hedefiyle Q govdeye yonelir (isabet)", q1, q1 > 100);
		// Kilit kullanım bitince kalkar: bakış yine gerçek açı
		double y = s.computeOnServer(sv -> oyuncu(sv).getLookAngle().y);
		kontrol("kullanim bitince bakis kilidi yok (yukari bakiyor)", y, y > 0.35);
		temizle();

		// Kabul edilmeyenler: arkamdaki birim (açı), dost birim (R rakip ister), ölü kimlik
		hazirla("serif_nisanci");
		int arka = kukla(0, -10), dost = dostKukla(0, 12);
		bak(-20);
		int kabul0 = s.computeOnServer(sv -> Hedefleme.cubukKabul);
		kullan(3, arka);
		c.waitTicks(2);
		int kabul1 = s.computeOnServer(sv -> Hedefleme.cubukKabul);
		kontrol("arkadaki birimin kimligi kabul edilmez", kabul1 - kabul0, kabul1 == kabul0 && !kanalda());
		kullan(3, dost);
		c.waitTicks(2);
		kontrol("dostun cubuguyla rakip hedefli R atilmaz", kanalda() ? 1 : 0, !kanalda());
		kullan(3, 999_999);
		c.waitTicks(2);
		kontrol("olmayan kimlik: R atilmaz", kanalda() ? 1 : 0, !kanalda());
		// Dostun bloğunda bakış kilidi yok: yukarı atılan Q yukarı gider (arkadaki rakibe dönmez)
		int rakip = kukla(0, 14);
		kullan(0, dost);
		c.waitTicks(28);
		float qd = kayip(rakip);
		kontrol("dostun cubugunda cizgi yetenek yon degistirmez", qd, qd < 0.5);
		temizle();
	}

	// --- 2. Caitlyn: nişan işareti ve duvar -----------------------------------------------------------------------------

	private void isaret() {
		hazirla("serif_nisanci");
		int h = kukla(0, 8);
		s.runOnServer(sv -> SerifNisanci.kapanKur(oyuncu(sv), durum(sv), kuklaVarlik(sv, h).position(), 0));
		c.waitTicks(4);
		int g = s.computeOnServer(sv -> SerifNisanci.isaretGorseli(oyuncu(sv), durum(sv), kuklaVarlik(sv, h)));
		kontrol("kapana yakalanan hedefte nisan isareti var", g, g >= 0);
		boolean istemcide = c.computeOnClient(mc -> EfektMotoru.kimlikVar(g));
		kontrol("isaret istemciye geldi", istemcide ? 1 : 0, istemcide);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot(ekranOnEki + "cubuk-isaret-kapan");
		saldir(h);
		c.waitTicks(10);
		int g2 = s.computeOnServer(sv -> SerifNisanci.isaretGorseli(oyuncu(sv), durum(sv), kuklaVarlik(sv, h)));
		kontrol("Kafadan Vurus atilinca isaret kalkar", g2, g2 == -1);
		int t = 0;
		while (t < 40 && c.computeOnClient(mc -> EfektMotoru.kimlikVar(g))) {
			c.waitTick();
			t++;
		}
		kontrol("isaret istemcide de bitti", t, t < 40);
		temizle();

		// Ağ da işaret verir
		hazirla("serif_nisanci");
		int a = kukla(0, 6);
		yetenek(2);
		c.waitTicks(5);
		int ga = s.computeOnServer(sv -> SerifNisanci.isaretGorseli(oyuncu(sv), durum(sv), kuklaVarlik(sv, a)));
		kontrol("aga yakalanan hedefte nisan isareti var", ga, ga >= 0);
		c.waitTicks(6);
		c.takeScreenshot(ekranOnEki + "cubuk-isaret-ag");
		// Süre (1,8 sn) dolunca kendiliğinden kalkar
		c.waitTicks(40);
		int ga2 = s.computeOnServer(sv -> SerifNisanci.isaretGorseli(oyuncu(sv), durum(sv), kuklaVarlik(sv, a)));
		kontrol("sure dolunca isaret kalkar", ga2, ga2 == -1);
		temizle();
	}

	private void duvar() {
		// R: 20 bloktaki kuklaya kilitlen, kanal sürerken araya 5 blok yüksek taş duvar ör; kurşun yine vurur
		hazirla("serif_nisanci");
		int h = kukla(0, 20);
		bak(0);
		kullan(3, -1);
		c.waitTicks(3);
		kontrol("R kilitlendi", kanalda() ? 1 : 0, kanalda());
		s.runCommand("fill -3 -60 10 4 -56 10 stone");
		c.waitTicks(6);
		kontrol("araya duvar girince kanal surer", kanalda() ? 1 : 0, kanalda());
		c.takeScreenshot(ekranOnEki + "cubuk-r-duvar");
		c.waitTicks(34);
		float r = kayip(h);
		kontrol("R kursunu duvardan gecer: 650 fiziksel", r, Math.abs(r - 650) < 1);
		// Duvar varken yeni kilit: gövdeyi göremiyorum, ışın duvarda biter
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		kullan(3, -1);
		c.waitTicks(2);
		kontrol("duvarin arkasindaki hedefe isinla kilitlenilmez", kanalda() ? 1 : 0, !kanalda());
		s.runCommand("fill -3 -60 10 4 -56 10 air");
		temizle();
	}

	// --- 3. İstemci yolu --------------------------------------------------------------------------------------------------

	private void bakMac(int pitch) {
		s.runCommand("tp @p " + BEN.x + " " + BEN.y + " " + BEN.z + " 180 " + pitch);
		c.waitTicks(4);
	}

	private void istemciYolu() {
		int id = rakipKur(); // 7 blok önümde sahte rakip
		c.waitTicks(10);
		bakMac(12); // ayaklarına bakıyorum (göz hizasında nişangâh bloğun alt kenarına değebilir: orada ışın gövdeyi zaten bulur)
		int govdede = c.computeOnClient(mc -> CubukNisani.hedefId());
		int enUst = 1;
		StringBuilder dokum = new StringBuilder();
		for (int pitch = -2; pitch >= -40; pitch -= 2) {
			bakMac(pitch);
			int hid = c.computeOnClient(mc -> CubukNisani.hedefId());
			dokum.append(pitch).append(':').append(hid == id ? "X" : hid < 0 ? "-" : "?").append(' ');
			if (hid == id) enUst = pitch;
		}
		System.out.println("[CUBUKNISAN] aci dokumu (X = blokta): " + dokum);
		bakMac(-40);
		int bosta = c.computeOnClient(mc -> CubukNisani.hedefId());
		kontrol("ayaklarina bakinca cubuk hedefi yok", govdede, govdede == -1);
		kontrol("nisangah blogun ustundeyken sahibi bulunur (aci)", enUst, enUst <= -4);
		kontrol("bosluga bakinca cubuk hedefi yok", bosta, bosta == -1);
		final int blok = enUst;

		// Normal vuruş: bloğun en üst satırına bakıp tıkla (ışın başın epey üstünden geçer)
		bakMac(blok);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot(ekranOnEki + "cubuk-nisan-blokta");
		s.runOnServer(sv -> st(sv).sonrakiSaldiri = 0);
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(4);
		boolean vurdu = s.computeOnServer(sv -> st(sv).sonrakiSaldiri > sv.overworld().getGameTime());
		kontrol("cubuga bakip tiklayinca normal vurus baslar", vurdu ? 1 : 0, vurdu);
		// Çubuklar kapalıyken aynı açı: hedef yok, vuruş yok
		c.runOnClient(mc -> KatmanAnahtari.cubukKapali = true);
		c.waitTicks(10);
		int kapali = c.computeOnClient(mc -> CubukNisani.hedefId());
		c.waitTicks(30);
		s.runOnServer(sv -> st(sv).sonrakiSaldiri = 0);
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(4);
		boolean vurdu2 = s.computeOnServer(sv -> st(sv).sonrakiSaldiri > sv.overworld().getGameTime());
		kontrol("blok cizilmiyorken ayni acida hedef yok, vurus yok", kapali, kapali == -1 && !vurdu2);
		c.runOnClient(mc -> KatmanAnahtari.cubukKapali = false);
		c.waitTicks(10);

		// Yetenek tuşu: paket çubuk hedefini taşır, sunucu kabul eder
		s.runOnServer(sv -> StatMotoru.dereceArtir(oyuncu(sv), st(sv), 0));
		c.waitTicks(5);
		int kabul0 = s.computeOnServer(sv -> Hedefleme.cubukKabul);
		c.getInput().pressKey(SampiyonlarClient.TUSLAR[0]);
		c.waitTicks(2);
		c.getInput().pressKey(o -> o.keyAttack); // normal atış kipindeyse onay tıkı
		c.waitTicks(4);
		int kabul1 = s.computeOnServer(sv -> Hedefleme.cubukKabul);
		kontrol("yetenek tusu: sunucu cubuk hedefini kabul etti", kabul1 - kabul0, kabul1 > kabul0);
	}

	// --- 4. Tur 4: minyon, canavar, kule çubukları -------------------------------------------------------------------------

	/** BEN'den (ya da {@code yer}den) {@code yaw}/{@code pitch} ile bakar. */
	private void bakYer(Vec3 yer, double yaw, double pitch) {
		s.runCommand("tp @p " + yer.x + " " + yer.y + " " + yer.z + " " + yaw + " " + pitch);
		c.waitTicks(3);
	}

	/** {@code yer}den {@code hedef}e dönük yatay açı (MC yaw: 0 = +z). */
	private static double yawTo(Vec3 yer, Vec3 hedef) {
		return -Math.toDegrees(Math.atan2(hedef.x - yer.x, hedef.z - yer.z));
	}

	/**
	 * {@code yaw}'a dönüp bakışı {@code bas} dereceden {@code son} dereceye (yukarı) birer derece tarar.
	 * @return nişangâh {@code id}'nin çubuğundayken en yukarıdaki açı (bulunmadıysa 99)
	 */
	private int cubukAcisi(String ad, Vec3 yer, double yaw, int id, int bas, int son) {
		int enUst = 99;
		StringBuilder dokum = new StringBuilder();
		for (int pitch = bas; pitch >= son; pitch--) {
			bakYer(yer, yaw, pitch);
			int hid = c.computeOnClient(mc -> CubukNisani.hedefId());
			dokum.append(pitch).append(':').append(hid == id ? "X" : hid < 0 ? "-" : "?").append(' ');
			if (hid == id) enUst = pitch;
		}
		satir(ad + " aci dokumu (X = cubukta): " + dokum);
		return enUst;
	}

	/** Nişangâh şu an bir varlığın gövdesinde mi (vanilya seçimi)? */
	private boolean govdede() {
		return c.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult);
	}

	private int minyonKur(MinecraftServer sv, Vec3 yer, float canOrani) {
		return minyonKur(sv, Takimlar.KIRMIZI, yer, canOrani);
	}

	private int minyonKur(MinecraftServer sv, String takim, Vec3 yer, float canOrani) {
		Minyon m = Minyonlar.dogur(sv, takim, "orta", Minyon.Tur.YAKIN, Mac.oyunSuresi());
		if (m == null) return -1;
		m.setNoAi(true);
		m.snapTo(yer.x, yer.y, yer.z, 0, 0);
		m.setHealth(m.getMaxHealth() * canOrani);
		return m.getId();
	}

	private static LivingEntity varlik(MinecraftServer sv, int id) {
		return sv.overworld().getEntity(id) instanceof LivingEntity le ? le : null;
	}

	private void sil(int id) {
		s.runOnServer(sv -> {
			Entity e = sv.overworld().getEntity(id);
			if (e != null) e.discard();
		});
	}

	private float can(int id) {
		return s.computeOnServer(sv -> {
			LivingEntity e = varlik(sv, id);
			return e == null || !e.isAlive() ? -1F : e.getHealth();
		});
	}

	/** Öncelik kuralı (çizimden bağımsız): şampiyon bloğu öbür çubuktan önce; aynı sınıfta en yakın. */
	private void oncelik() {
		int[] r = c.computeOnClient(mc -> new int[] {
				CubukNisani.dene(new int[] {10, 20}, new boolean[] {false, true}, new double[] {2, 9}),
				CubukNisani.dene(new int[] {10, 11}, new boolean[] {false, false}, new double[] {5, 3}),
				CubukNisani.dene(new int[] {20, 21, 10}, new boolean[] {true, true, false}, new double[] {8, 6, 1})});
		kontrol("oncelik: yakindaki minyon cubugu yerine uzaktaki sampiyon blogu", r[0], r[0] == 20);
		kontrol("oncelik: ayni sinifta en yakin", r[1], r[1] == 11);
		kontrol("oncelik: iki sampiyon blogundan yakini", r[2], r[2] == 21);
	}

	/** Minyon çubuğu: nişangâh çubuktayken bulunur, tıklayınca vuruş başlar; çizgi yetenek yön değiştirmez. */
	private void minyonCubugu() {
		Vec3 yer = new Vec3(BEN.x + 6, BEN.y, BEN.z);
		int m = s.computeOnServer(sv -> minyonKur(sv, yer, 1F));
		kontrol("minyon dogdu", m, m >= 0);
		if (m < 0) return;
		c.waitTicks(10);
		double yaw = -90; // doğu
		int aci = cubukAcisi("minyon", BEN, yaw, m, 6, -25);
		kontrol("nisangah minyon cubugundayken sahibi bulunur (aci)", aci, aci != 99);
		if (aci == 99) {
			sil(m);
			return;
		}
		bakYer(BEN, yaw, aci);
		boolean govde = govdede();
		kontrol("minyon cubugu acisinda nisangah govdede degil", govde ? 1 : 0, !govde);
		ekran("cubuk-nisan-minyon");
		// Normal vuruş: çubuğa bakıp tıkla → vuruş başlar, minyon hasar alır
		float can0 = can(m);
		s.runOnServer(sv -> st(sv).sonrakiSaldiri = 0);
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(4);
		boolean vurdu = s.computeOnServer(sv -> st(sv).sonrakiSaldiri > sv.overworld().getGameTime());
		c.waitTicks(20);
		float can1 = can(m);
		kontrol("minyon cubuguna bakip tiklayinca vurus baslar (hasar)", can0 - can1, vurdu && can1 >= 0 && can1 < can0);

		// Çizgi yetenek (Q): çubuk hedefi minyon; sunucu kabul eder ama bakış kilitlenmez, Q başın üstünden geçer
		// Çubuğun epey üstü (ışın kimseyi bulmaz, Q başın üstünden geçer). Karşı ölçüm: çubuk hedefi olmadan aynı açıda Q iskalar
		bakYer(BEN, yaw, aci - 15);
		float canK = can(m);
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		kullan(0, -1);
		c.waitTicks(28);
		float canK2 = can(m);
		kontrol("karsi olcum: bu acida cubuk hedefi yokken Q minyonun ustunden gecer", canK - canK2, Math.abs(canK - canK2) < 0.5);
		float can2 = can(m);
		int[] once = s.computeOnServer(sv -> new int[] {Hedefleme.cubukKabul, Hedefleme.kilitKurulan});
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		kullan(0, m);
		c.waitTicks(28);
		int[] sonra = s.computeOnServer(sv -> new int[] {Hedefleme.cubukKabul, Hedefleme.kilitKurulan});
		float can3 = can(m);
		kontrol("minyon cubugu: sunucu cubuk hedefini kabul etti", sonra[0] - once[0], sonra[0] > once[0]);
		kontrol("minyon cubugunda bakis kilidi kurulmaz", sonra[1] - once[1], sonra[1] == once[1]);
		kontrol("minyon cubugunda cizgi yetenek yon degistirmez (minyon hasar almaz)", can2 - can3, can3 >= 0 && Math.abs(can2 - can3) < 0.5);
		sil(m);
		c.waitTicks(5);
	}

	/** Şampiyon bloğu ile hasarlı minyon çubuğu üst üste: şampiyon seçilir. */
	private void ustUste() {
		// Rakip ACIK'ta (7 blok kuzey); hasarlı minyon 1,5 blok önünde (çubuğu rakibin bloğuna biner, soluk çizilir)
		// Minyon 0,6 blok havada (yerçekimsiz): çubuğu ekranda rakibin bloğunun içine düşer
		Vec3 yer = new Vec3(ACIK.x, ACIK.y + 0.6, ACIK.z + 1.5);
		int m = s.computeOnServer(sv -> {
			int id = minyonKur(sv, yer, 0.5F);
			if (id >= 0) sv.overworld().getEntity(id).setNoGravity(true);
			return id;
		});
		int rakip = s.computeOnServer(sv -> bul(sv, RAKIP).getId());
		c.waitTicks(10);
		int ikisi = 0, sampiyon = 0, minyon = 0;
		StringBuilder dokum = new StringBuilder();
		for (int pitch = 6; pitch >= -30; pitch--) {
			bakYer(BEN, 180, pitch);
			int[] r = c.computeOnClient(mc -> new int[] {CubukNisani.sampiyonAdayi(), CubukNisani.birimAdayi(), CubukNisani.hedefId()});
			boolean iki = r[0] == rakip && r[1] == m;
			if (iki) {
				ikisi++;
				if (r[2] == rakip) sampiyon++;
				if (ikisi == 1) ekran("cubuk-nisan-ust-uste");
			}
			if (r[0] < 0 && r[1] == m) minyon++;
			dokum.append(pitch).append(':').append(iki ? "2" : r[0] == rakip ? "S" : r[1] == m ? "M" : "-").append(' ');
		}
		satir("ust uste aci dokumu (2 = ikisi, S = sampiyon, M = minyon): " + dokum);
		kontrol("sampiyon blogu + minyon cubugu ust uste olcumu var", ikisi, ikisi >= 1);
		kontrol("ust uste: sampiyon secilir", sampiyon + "/" + ikisi, ikisi >= 1 && sampiyon == ikisi);
		sil(m);
		c.waitTicks(5);
	}

	/**
	 * Rakip önceliği (tur 5; çizimden bağımsız, gerçek varlıklarla): dost minyonun çubuğu rakibinkinin önündeyken yetenek
	 * hedefi de normal vuruş hedefi de rakiptir; yalnız dost çubuğu varken normal vuruş hedef almaz; dost şampiyon bloğu
	 * rakibinkinin önündeyken normal vuruş rakip şampiyonu alır.
	 */
	private void rakipOnceligi() {
		Vec3 yer = new Vec3(BEN.x + 6, BEN.y, BEN.z);
		int dost = s.computeOnServer(sv -> minyonKur(sv, Takimlar.MAVI, yer, 0.5F));
		int dusman = s.computeOnServer(sv -> minyonKur(sv, Takimlar.KIRMIZI, yer.add(2, 0, 0), 0.5F));
		int rakip = s.computeOnServer(sv -> bul(sv, RAKIP).getId());
		kontrol("rakip onceligi: dost ve rakip minyon dogdu", dost + "/" + dusman, dost >= 0 && dusman >= 0);
		if (dost < 0 || dusman < 0) return;
		c.waitTicks(10);
		int[][] r = c.computeOnClient(mc -> new int[][] {
				CubukNisani.deneRakip(new int[] {dost, dusman}, new boolean[] {false, false}, new double[] {6, 8}),
				CubukNisani.deneRakip(new int[] {dost}, new boolean[] {false}, new double[] {6}),
				CubukNisani.deneRakip(new int[] {dost, rakip}, new boolean[] {true, true}, new double[] {3, 7}),
				CubukNisani.deneRakip(new int[] {dusman, rakip}, new boolean[] {false, true}, new double[] {2, 7})});
		kontrol("dost minyon cubugu ondeyken yetenek hedefi rakip minyon", r[0][0], r[0][0] == dusman);
		kontrol("dost minyon cubugu ondeyken normal vurus hedefi rakip minyon", r[0][1], r[0][1] == dusman);
		kontrol("yalniz dost cubugu: yetenek hedefi dost, normal vurus hedefi yok", r[1][0] + "/" + r[1][1], r[1][0] == dost && r[1][1] == -1);
		kontrol("dost blogu ondeyken normal vurus rakip sampiyonu alir (yetenek hedefi en yakin blok)", r[2][0] + "/" + r[2][1],
				r[2][0] == dost && r[2][1] == rakip);
		kontrol("normal vurusta rakip sampiyon rakip minyondan once", r[3][1], r[3][1] == rakip);
		sil(dost);
		sil(dusman);
		c.waitTicks(5);
	}

	/** Hedefli eşya etkini (Kıvılcım Kılıcı, Şimşek): rakibin bloğuna bakıp eşya tuşu → rakip vurulur ve yavaşlar. */
	private void esyaCubugu() {
		int rakip = s.computeOnServer(sv -> bul(sv, RAKIP).getId());
		s.runOnServer(sv -> {
			Mac.Istatistik ist = Mac.istatistik(oyuncu(sv));
			ist.esyalar.set(0, "kivilcim_kilici");
			ist.adetler[0] = 1;
			Dukkan.statlariUygula(oyuncu(sv));
			Dukkan.gonder(oyuncu(sv));
		});
		c.waitTicks(10);
		int aci = cubukAcisi("esya", BEN, 180, rakip, 4, -30);
		kontrol("esya: rakibin blogu bulundu", aci, aci != 99);
		if (aci == 99) return;
		bakYer(BEN, 180, aci);
		boolean govde = govdede();
		// Karşı ölçüm: aynı açıda çubuk hedefi olmadan (sunucu yolu) Şimşek hedef bulamaz
		String yok = s.computeOnServer(sv -> {
			try {
				Hedefleme.cubukBaslat(oyuncu(sv), -1);
				return String.valueOf(Dukkan.kullan(oyuncu(sv), 0));
			} finally {
				Hedefleme.bitir();
			}
		});
		kontrol("karsi olcum: cubuk hedefi yokken Simsek hedef bulamaz", yok, !govde && yok.contains("simsek_hedef_yok"));
		// Ölçü yavaşlatma: sahte oyuncu (FakePlayer) hasar almaz, Şimşek'in %25 yavaşlatması ise yalnız isabette gelir
		double yavas0 = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(varlik(sv, rakip)));
		c.getInput().pressKey(SampiyonlarClient.ESYA_TUSLARI[0]);
		c.waitTicks(6);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(varlik(sv, rakip)));
		kontrol("esya tusu cubuk hedefiyle Simsek'i rakibe atar (%25 yavaslatma)", yavas0 + " -> " + yavas,
				yavas0 < 1e-6 && Math.abs(yavas - 0.25) < 1e-6);
		s.runOnServer(sv -> {
			Mac.Istatistik ist = Mac.istatistik(oyuncu(sv));
			ist.esyalar.set(0, "");
			ist.adetler[0] = 0;
			Dukkan.statlariUygula(oyuncu(sv));
			Dukkan.gonder(oyuncu(sv));
		});
		c.waitTicks(30); // yavaşlatma bitsin
	}

	/** Tutuştur: rakibin bloğuna bakıp F → uzaktaki rakip yanar (yakındaki yem rakip değil). */
	private void tutustur() {
		int rakip = s.computeOnServer(sv -> bul(sv, RAKIP).getId());
		// Yem: 3 blok batımda ikinci rakip (Tutuştur nişansız atılınca menzildeki en yakını seçer)
		int yem = s.computeOnServer(sv -> sahte(sv, "GorYem", Takimlar.KIRMIZI, "kasif", new Vec3(BEN.x - 3, BEN.y, BEN.z)).getId());
		s.runOnServer(sv -> {
			oyuncu(sv).setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "tutusturma,carpma");
			SihirdarBuyuleri.antrenmanBeklemeSifirla(oyuncu(sv));
			SihirdarBuyuleri.gonder(oyuncu(sv));
		});
		c.waitTicks(15);
		int aci = cubukAcisi("tutustur", BEN, 180, rakip, 4, -30);
		kontrol("tutustur: rakibin blogu bulundu", aci, aci != 99);
		bakYer(BEN, 180, aci);
		boolean govde = govdede();
		c.getInput().pressKey(SampiyonlarClient.BUYU_TUSLARI[0]);
		c.waitTicks(6);
		boolean[] y = s.computeOnServer(sv -> new boolean[] {SihirdarBuyuleri.yaniyor(varlik(sv, rakip)), SihirdarBuyuleri.yaniyor(varlik(sv, yem))});
		kontrol("tutustur cubuk hedefiyle rakip sampiyona gider (yem yanmaz)", (y[0] ? "rakip" : "-") + "/" + (y[1] ? "yem" : "-"),
				!govde && y[0] && !y[1]);
		// Karşı ölçüm: aynı açıda çubuk hedefi olmadan (sunucu yolu) Tutuştur yemi seçer
		s.runOnServer(sv -> SihirdarBuyuleri.antrenmanBeklemeSifirla(oyuncu(sv)));
		s.runOnServer(sv -> {
			try {
				Hedefleme.cubukBaslat(oyuncu(sv), -1);
				SihirdarBuyuleri.kullan(oyuncu(sv), 0);
			} finally {
				Hedefleme.bitir();
			}
		});
		c.waitTicks(4);
		boolean yemYandi = s.computeOnServer(sv -> SihirdarBuyuleri.yaniyor(varlik(sv, yem)));
		kontrol("karsi olcum: cubuk hedefi yokken Tutustur yakindaki yemi secer", yemYandi ? 1 : 0, yemYandi);
		s.runOnServer(sv -> SihirdarBuyuleri.antrenmanBeklemeSifirla(oyuncu(sv)));
		// Yem kenara (sonraki ölçümler etkilenmesin)
		s.runOnServer(sv -> bul(sv, "GorYem").snapTo(BEN.x - 30, BEN.y, BEN.z + 30, 0, 0));
		c.waitTicks(5);
	}

	/** Kule çubuğu: nişangâh çubuktayken bulunur; tıklayınca kuleye vuruş başlar. */
	private void kuleCubugu() {
		Vec3 yer = new Vec3(BEN.x + 9, BEN.y, BEN.z);
		int k = s.computeOnServer(sv -> {
			Kule kule = Sampiyonlar.KULE.create(sv.overworld(), EntitySpawnReason.EVENT);
			kule.snapTo(yer.x, yer.y, yer.z, 0, 0);
			kule.kur(VadiYapisi.Tur.DIS, Takimlar.KIRMIZI, "orta", 5000, 0, 0);
			sv.overworld().addFreshEntity(kule);
			sv.getScoreboard().addPlayerToTeam(kule.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), Takimlar.KIRMIZI));
			return kule.getId();
		});
		c.waitTicks(15);
		int aci = cubukAcisi("kule", BEN, -90, k, 0, -40);
		kontrol("nisangah kule cubugundayken sahibi bulunur (aci)", aci, aci != 99);
		if (aci != 99) {
			bakYer(BEN, -90, aci);
			ekran("cubuk-nisan-kule");
			// Sunucu doğrulaması (yükseklik): kule çubuğu göz hizasında, tepede değil
			int kabul0 = s.computeOnServer(sv -> Hedefleme.cubukKabul);
			s.runOnServer(sv -> {
				Hedefleme.cubukBaslat(oyuncu(sv), k);
				Hedefleme.bitir();
			});
			int kabul1 = s.computeOnServer(sv -> Hedefleme.cubukKabul);
			kontrol("kule cubugu: sunucu dogrulamasi kabul eder", kabul1 - kabul0, kabul1 > kabul0);
			float can0 = can(k);
			s.runOnServer(sv -> st(sv).sonrakiSaldiri = 0);
			c.getInput().pressKey(o -> o.keyAttack);
			c.waitTicks(4);
			boolean vurdu = s.computeOnServer(sv -> st(sv).sonrakiSaldiri > sv.overworld().getGameTime());
			c.waitTicks(20);
			float can1 = can(k);
			kontrol("kule cubuguna bakip tiklayinca kuleye vurus baslar", can0 - can1, vurdu && can1 >= 0 && can1 < can0);
		}
		sil(k);
		c.waitTicks(5);
	}

	/** Çarp: kurdun çubuğuna bakıp G → büyük kurt (yakındaki yem minyon değil); canavar çubuğunda bakış kilidi yok. */
	private void carp() {
		Mac.oyunSuresiAyarla(56 * 20);
		int t = bekle(200, sv -> buyukKurt() != null);
		kontrol("kurt kampi dogdu", t, t >= 0);
		if (t < 0) return;
		c.waitTicks(10);
		Vec3 ben = new Vec3(BEN.x, BEN.y, BEN.z + 2);
		Vec3 kurt = s.computeOnServer(sv -> buyukKurt().position());
		int kid = s.computeOnServer(sv -> buyukKurt().getId());
		int yem = s.computeOnServer(sv -> minyonKur(sv, new Vec3(ben.x + 2, ben.y, ben.z), 1F));
		c.waitTicks(10);
		double yaw = yawTo(ben, kurt);
		int aci = cubukAcisi("kurt", ben, yaw, kid, 6, -35);
		kontrol("nisangah kurdun cubugundayken sahibi bulunur (aci)", aci, aci != 99);
		if (aci == 99) {
			sil(yem);
			return;
		}
		bakYer(ben, yaw, aci);
		ekran("cubuk-nisan-kurt");
		boolean govde = govdede();
		// Canavar çubuğu: sunucu kabul eder, bakış kilidi kurmaz
		int[] k = s.computeOnServer(sv -> {
			int k0 = Hedefleme.kilitKurulan, a0 = Hedefleme.cubukKabul;
			Hedefleme.cubukBaslat(oyuncu(sv), kid);
			boolean kilit = Hedefleme.bakisKilidi(oyuncu(sv)) != null;
			Hedefleme.bitir();
			return new int[] {Hedefleme.cubukKabul - a0, Hedefleme.kilitKurulan - k0, kilit ? 1 : 0};
		});
		kontrol("canavar cubugu kabul, bakis kilidi yok", k[0] + "/" + k[1] + "/" + k[2], k[0] == 1 && k[1] == 0 && k[2] == 0);
		float kurt0 = can(kid), yem0 = can(yem);
		c.getInput().pressKey(SampiyonlarClient.BUYU_TUSLARI[1]);
		c.waitTicks(6);
		float kurt1 = can(kid), yem1 = can(yem);
		kontrol("carp cubuk hedefiyle canavara gider (yem minyon saglam)", (kurt0 - kurt1) + " / yem " + (yem0 - yem1),
				!govde && kurt1 >= 0 && kurt0 - kurt1 > 300 && Math.abs(yem0 - yem1) < 0.5);
		sil(yem);
		s.runOnServer(sv -> SihirdarBuyuleri.antrenmanBeklemeSifirla(oyuncu(sv)));
		benBurada();
		c.waitTicks(5);
	}

	private static OrmanCanavari buyukKurt() {
		for (Orman.Kamp k : Orman.kamplar()) {
			for (OrmanCanavari m : k.uyeler()) if (m.tur().equals("buyuk_kurt") && m.isAlive()) return m;
		}
		return null;
	}
}
