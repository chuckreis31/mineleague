package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.DuvarAsimi;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.DuvarOnizleme;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Duvar aşan atılma ({@link DuvarAsimi}) ve basılı tutma önizlemesi ({@link DuvarOnizleme}), gerçek tuşlarla.
 * <p>
 * Düz dünya, oyuncu (0.5, 0.5) +Z'ye bakar. Çifte Tabanca E (Amansız Takip, 425 birim ≈ 7,6 blok): ince duvar (2 blok)
 * aşılır; kalın duvar (10 blok, iniş duvarın içinde, öte yüz uzak) aşılmaz (önünde durur); iniş duvarın içindeyse öte yüze
 * (yakın olan) iner; bariyer aşılmaz; kısa basış (önizlemesiz) da aşar. Sıçrama (F): basılı tut → önizleme, bırak → aşar;
 * sağ tık iptal eder. Dönen Kesik ve Gizemli Göç ince duvarı aşar. Maçta: duvarın ardındaki rakip kukla önizleme açıkken
 * istemcide yok (sis). Hazır harita varsa duvar kalınlık/yükseklik taraması ve haritada gerçek Sıçrama.
 * Ekran görüntüleri: duvar-onizleme, duvar-onizleme-sis, duvar-harita-once, duvar-harita-onizleme.
 */
@Katman(Katman.GECE)
public class DuvarAtilmaTest extends TestTabani {

	private static void yaz(String m) {
		System.out.println("[DUVAR] " + m);
	}

	protected void kontrol(String ad, Object deger, boolean tamam) {
		TumTestler.olcum(tamam);
		yaz(ad + ": " + deger + " -> " + (tamam ? "TAMAM" : "HATA"));
		if (!tamam) hatalar.add(ad + " = " + deger);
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
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> SihirdarBuyuleri.sec(oyuncu(sv), 0, "sicrama"));
			c.runOnClient(mc -> SampiyonlarClient.hizliAtis = false);
			duzDunya();
			macta();
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		if (VadiHaritasi.var()) harita(context);
		if (!hatalar.isEmpty()) throw new AssertionError("Duvar atılma testleri başarısız: " + hatalar);
		TumTestler.haritaGerekli(); // düz dünya bölümü geçti; harita bölümü sr.bin olmadan koşmadı
	}

	// --- Düz dünya ölçümleri -----------------------------------------------------------------------------------------

	private void duzDunya() {
		// Taban: duvarsız E (atılma hedefi 8.1; oyuncu hızla biraz öteye kayabilir)
		duvar("air", 3, 4);
		double taban = atilVeOlc();
		yaz("duvarsiz E: z = " + f(taban));
		// Çifte Tabanca E: ince duvar, basılı tut (önizleme) → bırak
		duvar("stone", 3, 4);
		hazirla("cifte_tabanca");
		c.getInput().holdKey(SampiyonlarClient.TUSLAR[2]);
		c.waitTicks(10);
		boolean acik = c.computeOnClient(mc -> DuvarOnizleme.acik());
		int sayi = c.computeOnClient(mc -> DuvarOnizleme.saydamSayisi());
		boolean istemciCam = c.computeOnClient(mc -> mc.level.getBlockState(new BlockPos(0, -59, 3)).is(Blocks.GLASS));
		boolean sunucuTas = s.computeOnServer(sv -> sv.overworld().getBlockState(new BlockPos(0, -59, 3)).is(Blocks.STONE));
		Vec3 onVaris = c.computeOnClient(mc -> DuvarOnizleme.varis);
		kontrol("E basili: onizleme acik, duvar istemcide cam / sunucuda tas", sayi + " blok, varis " + onVaris,
				acik && sayi > 10 && istemciCam && sunucuTas && onVaris != null && onVaris.z > 5.3);
		c.takeScreenshot("duvar-onizleme");
		c.getInput().releaseKey(SampiyonlarClient.TUSLAR[2]);
		c.waitTicks(20);
		double z = konumZ();
		boolean geriDondu = c.computeOnClient(mc -> mc.level.getBlockState(new BlockPos(0, -59, 3)).is(Blocks.STONE) && !DuvarOnizleme.acik());
		kontrol("E birakinca ince duvari asti (duvarsiz E ile ayni yere; onizleme varisi " + (onVaris == null ? "-" : f(onVaris.z)) + ")",
				f(z) + " (duvarsiz " + f(taban) + ")", z > 5.3 && Math.abs(z - taban) < 0.6);
		kontrol("birakinca duvar bloklari istemcide geri geldi", geriDondu, geriDondu);

		// Kısa basış (bas-bırak, önizleme açılmaz): eski davranış gibi hemen atılır, yine aşar
		hazirla("cifte_tabanca");
		c.getInput().pressKey(SampiyonlarClient.TUSLAR[2]);
		boolean kisaAcik = false;
		for (int i = 0; i < 20; i++) {
			c.waitTicks(1);
			kisaAcik |= c.computeOnClient(mc -> DuvarOnizleme.acik());
		}
		z = konumZ();
		kontrol("kisa basis: onizleme acilmadi, ince duvari asti", f(z) + " acik=" + kisaAcik, !kisaAcik && z > 5.3);

		// Kalın duvar (z 3-12): iniş duvarda, öte yüz 5 blok uzak → önünde durur
		duvar("stone", 3, 12);
		z = atilVeOlc();
		kontrol("kalin duvar (10 blok): asmaz, onunde durur", f(z), z < 3.0);

		// İniş duvarın içinde (z 7-8): öte yüz (9.3) hedefe (8.1) daha yakın → öte yüze
		duvar("stone", 7, 8);
		z = atilVeOlc();
		kontrol("inis duvar icinde: en yakin gecerli nokta (duvarin ote yuzu, 9.3 + duvarsiz kayma)", f(z), z > 9.0 && z < 9.3 + (taban - 8.1) + 0.6);

		// Bariyer aşılmaz (yapı kalıntısı, harita kenarı)
		duvar("barrier", 3, 4);
		z = atilVeOlc();
		kontrol("bariyer duvari asilmaz", f(z), z < 3.0);

		// Duvarın üstü iniş sayılmaz: 2 blok kalın, 6 blok uzun duvar; öte tarafta zemin yok (çukur 5 blok) → aşmaz
		duvar("stone", 3, 4);
		s.runCommand("fill -6 -64 5 6 -61 20 air");
		z = atilVeOlc();
		kontrol("duvarin ardi derin cukur: asmaz", f(z), z < 3.0);
		s.runCommand("fill -6 -64 5 6 -61 20 grass_block");

		// Sıçrama: basılı tut → önizleme, bırak → aşar
		duvar("stone", 3, 4);
		hazirla("cifte_tabanca");
		c.getInput().holdKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
		c.waitTicks(10);
		boolean fAcik = c.computeOnClient(mc -> DuvarOnizleme.acik());
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.waitTicks(2);
		c.takeScreenshot("flash-nisan-duvar-onunde");
		double fBekle = konumZ();
		c.getInput().releaseKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
		c.waitTicks(10);
		z = konumZ();
		kontrol("Sicrama basili: onizleme acik, basiliyken atilmadi; birakinca asti (~7.6)", f(fBekle) + " -> " + f(z),
				fAcik && fBekle < 1 && z > 5.3 && z < 8.5);

		// Sıçrama iptal: basılı tutarken sağ tık
		hazirla("cifte_tabanca");
		c.getInput().holdKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
		c.waitTicks(8);
		c.getInput().holdKey(o -> o.keyUse);
		c.waitTicks(2);
		c.getInput().releaseKey(o -> o.keyUse);
		c.getInput().releaseKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
		c.waitTicks(10);
		z = konumZ();
		long bekleme = s.computeOnServer(sv -> SihirdarBuyuleri.kalanTick(oyuncu(sv), 0));
		boolean kapali = c.computeOnClient(mc -> !DuvarOnizleme.acik());
		kontrol("Sicrama sag tikla iptal: atilmadi, bekleme yok, duvar geri", f(z) + " bekleme=" + bekleme, z < 1 && bekleme <= 0 && kapali);

		// Sıçrama, duvar yokken (22 Kasım D9): yetenekler gibi basılı tutunca nişan göstergesi, bırakınca atılır
		duvar("air", 3, 4);
		hazirla("cifte_tabanca");
		c.getInput().holdKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
		c.waitTicks(6);
		z = konumZ();
		boolean gosterge = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.efekt.Gosterge.aktif != null
				&& com.kuzencraft.sampiyonlar.client.efekt.Gosterge.aktif.tur() == com.kuzencraft.sampiyonlar.champion.Nisan.Tur.YON);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.waitTicks(2);
		c.takeScreenshot("flash-nisan-duvarsiz");
		c.getInput().releaseKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
		c.waitTicks(8);
		double z2 = konumZ();
		kontrol("Sicrama duvarsiz: basiliyken gosterge acik, atilmadi; birakinca atti", f(z) + " -> " + f(z2), gosterge && z < 1 && z2 > 6.5);

		// Hızlı atış (N): hemen atılır, gösterge yok
		hazirla("cifte_tabanca");
		c.runOnClient(mc -> SampiyonlarClient.hizliAtis = true);
		c.getInput().holdKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
		c.waitTicks(3);
		z = konumZ();
		boolean gostergeYok = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.efekt.Gosterge.aktif == null);
		c.getInput().releaseKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
		c.runOnClient(mc -> SampiyonlarClient.hizliAtis = false);
		kontrol("Sicrama hizli atis modunda basinca hemen, gosterge yok", f(z), z > 6.5 && gostergeYok);

		// Dönen Kesik (Ölmez Savaşçı E) ve Gizemli Göç (Kaşif E): ince duvar
		duvar("stone", 3, 4);
		z = atilVeOlc("olmez_savasci");
		kontrol("Donen Kesik ince duvari asar", f(z), z > 5.3);
		z = atilVeOlc("kasif");
		kontrol("Gizemli Goc ince duvari asar", f(z), z > 5.3);
		duvar("air", 3, 12);
	}

	/** Oyuncuyu başa al, şampiyonu seç, sayaçları sıfırla. */
	protected void hazirla(String sampiyon) {
		s.runCommand("tp @p 0.5 -60 0.5 0 12");
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			SihirdarBuyuleri.beklemeSifirla(oyuncu(sv));
			oyuncu(sv).setDeltaMovement(Vec3.ZERO);
		});
		c.waitTicks(6);
	}

	private double atilVeOlc() {
		return atilVeOlc("cifte_tabanca");
	}

	/** E'yi gerçek tuşla bas, 6 tick tut (önizleme), bırak; 20 tick sonra sunucudaki z. */
	private double atilVeOlc(String sampiyon) {
		hazirla(sampiyon);
		c.getInput().holdKey(SampiyonlarClient.TUSLAR[2]);
		c.waitTicks(6);
		c.getInput().releaseKey(SampiyonlarClient.TUSLAR[2]);
		c.waitTicks(20);
		return konumZ();
	}

	private void duvar(String blok, int z0, int z1) {
		s.runCommand("fill -6 -60 1 6 -50 20 air");
		if (!blok.equals("air")) s.runCommand(String.format(Locale.ROOT, "fill -4 -60 %d 4 -55 %d %s", z0, z1, blok));
		c.waitTicks(3);
	}

	private double konumZ() {
		return s.computeOnServer(sv -> oyuncu(sv).getZ());
	}

	// --- Maçta: sis ------------------------------------------------------------------------------------------------------

	private void macta() {
		Minyonlar.dalgalarKapali = true;
		Dukkan.pasifAltinKapali = true;
		s.runOnServer(sv -> {
			VadiNoktalari n = new VadiNoktalari();
			n.mavi = new VadiNoktalari.Us(0.5, -60, -100.5, 0);
			n.kirmizi = new VadiNoktalari.Us(60.5, -60, 100.5, 180);
			VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("execute as @p run vadi katil mavi");
		s.computeOnServer(Mac::baslat);
		c.waitTicks(5);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "cifte_tabanca"));
		c.waitTicks(70);
		kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
		duvar("stone", 3, 4);
		int kukla = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(0.5, -60, 7.5), 180, Takimlar.KIRMIZI, false).getId());
		s.runCommand("tp @p 0.5 -60 0.5 0 12");
		c.waitTicks(15);
		boolean once = istemcideVar(kukla);
		c.getInput().holdKey(SampiyonlarClient.TUSLAR[2]);
		c.waitTicks(15);
		boolean acik = c.computeOnClient(mc -> DuvarOnizleme.acik());
		boolean sonra = istemcideVar(kukla);
		kontrol("macta: onizleme acik, duvarin ardindaki rakip istemcide yok (sis)", "once=" + once + " onizlemede=" + sonra,
				acik && !once && !sonra);
		c.takeScreenshot("duvar-onizleme-sis");
		// Sağ tıkla iptal (yetenek göstergesi)
		c.getInput().holdKey(o -> o.keyUse);
		c.waitTicks(2);
		c.getInput().releaseKey(o -> o.keyUse);
		c.getInput().releaseKey(SampiyonlarClient.TUSLAR[2]);
		c.waitTicks(5);
		boolean kapandi = c.computeOnClient(mc -> !DuvarOnizleme.acik() && mc.level.getBlockState(new BlockPos(0, -59, 3)).is(Blocks.STONE));
		kontrol("sag tik: yetenek onizlemesi kapandi, duvar geri", kapandi, kapandi);
		s.runOnServer(Mac::iptal);
		c.waitTicks(5);
		s.runCommand("sampiyon kukla temizle");
		Minyonlar.dalgalarKapali = false;
		Dukkan.pasifAltinKapali = false;
		s.runCommand("execute as @p run vadi ayril");
		duvar("air", 3, 4);
	}

	private boolean istemcideVar(int id) {
		return c.computeOnClient(mc -> mc.level.getEntity(id) != null);
	}

	// --- Hazır harita: duvar taraması ve gerçek Sıçrama ---------------------------------------------------------------

	private void harita(ClientGameTestContext context) {
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			var sv = dunya.getServer();
			this.s = sv;
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(x -> VadiHaritasi.kuruluyor()) && bekle < 20 * 60) {
				context.waitTicks(10);
				bekle += 10;
			}
			sv.runCommand("gamemode adventure @p");
			sv.runCommand("time set noon");
			sv.runCommand("gamerule advance_time false");
			sv.runOnServer(x -> Takimlar.katil(oyuncu(x), Takimlar.MAVI));
			sv.runOnServer(x -> SihirdarBuyuleri.sec(oyuncu(x), 0, "sicrama"));
			sv.runCommand("execute in sampiyonlar:vadi run tp @p 100 13 100");
			context.waitTicks(20);
			double flash = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(SihirdarBuyuleri.buyu("sicrama").get("menzil").getAsDouble());
			// Tarama: koridor/orman zemininde (y 11-15) 6 blokta bir nokta, 8 yön; Sıçrama menzili
			double[] ornek = sv.computeOnServer(x -> tara(x, flash));
			yaz(String.format(Locale.ROOT, "harita taramasi: %d nokta x 8 yon, duvarli yol %d, asilan %d (%%%.0f); duvar kalinligi ort %.1f / medyan %.1f / en cok %.1f blok; "
					+ "asilan duvar yuksekligi ort %.1f / en az %.0f / en cok %.0f blok; asilamayan (kalin) yol %d", (int) ornek[0], (int) ornek[1], (int) ornek[2],
					ornek[1] > 0 ? 100 * ornek[2] / ornek[1] : 0, ornek[3], ornek[4], ornek[5], ornek[6], ornek[7], ornek[8], (int) ornek[9]));
			kontrol("haritada asilabilir duvarlar var", (int) ornek[2], ornek[2] > 20);
			// Haritada gerçek Sıçrama: taramanın bulduğu ince duvarlı bir yer
			if (ornek[10] != 0 || ornek[11] != 0) {
				double x0 = ornek[10], y0 = ornek[11], z0 = ornek[12], yaw = ornek[13];
				sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.2f %.2f %.2f %.1f 15", x0, y0, z0, yaw));
				sv.runOnServer(x -> {
					ModNetworking.sec(oyuncu(x), "cifte_tabanca");
					SihirdarBuyuleri.beklemeSifirla(oyuncu(x));
				});
				context.waitTicks(30);
				dunya.getConnection().waitForChunksRender();
				context.takeScreenshot("duvar-harita-once");
				context.getInput().holdKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
				context.waitTicks(10);
				int sayi = context.computeOnClient(mc -> DuvarOnizleme.saydamSayisi());
				context.takeScreenshot("duvar-harita-onizleme");
				context.getInput().releaseKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
				context.waitTicks(10);
				double yol = sv.computeOnServer(x -> Math.hypot(oyuncu(x).getX() - x0, oyuncu(x).getZ() - z0));
				kontrol(String.format(Locale.ROOT, "haritada Sicrama duvari asti (%.1f %.1f %.1f yaw %.0f)", x0, y0, z0, yaw),
						f(yol) + " blok, " + sayi + " saydam", sayi > 0 && yol > 3);
			}
			sv.runOnServer(x -> Takimlar.katil(oyuncu(x), null));
		}
	}

	/** [nokta, duvarlı yol, aşılan, kalınlık ort, medyan, en çok, yükseklik ort, en az, en çok, aşılamayan, örnek x, y, z, yaw]. */
	private static double[] tara(MinecraftServer sv, double menzil) {
		ServerLevel level = VadiBoyutu.seviye(sv);
		ServerPlayer p = oyuncu(sv);
		int nokta = 0, duvarli = 0, asilan = 0, asilamayan = 0;
		List<Double> kalin = new ArrayList<>(), yuksek = new ArrayList<>();
		double[] ornek = null;
		for (int x = -50; x <= 225; x += 6) {
			for (int z = -70; z <= 206; z += 6) {
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				if (y < 11 || y > 15) continue;
				Vec3 bas = new Vec3(x + 0.5, y, z + 0.5);
				if (!level.noCollision(p, p.getBoundingBox().move(bas.subtract(p.position())))) continue;
				nokta++;
				for (int a = 0; a < 8; a++) {
					double aci = a * Math.PI / 4;
					Vec3 yon = new Vec3(-Math.sin(aci), 0, Math.cos(aci)); // MC yaw = a*45
					DuvarAsimi d = DuvarAsimi.hesapla(level, p, bas, yon, menzil);
					// Yol duvarla kesiliyor mu (aşılsın aşılmasın): eski ışınlanmanın gidebildiği < menzil-0.5
					boolean kesik = !d.asar() && bas.distanceTo(new Vec3(d.varis().x, bas.y, d.varis().z)) < menzil - 0.75;
					if (d.asar()) {
						duvarli++;
						asilan++;
						for (DuvarAsimi.Gecis g : d.gecisler()) {
							Vec3 cik = g.cikis();
							double cikisM = (cik.x - bas.x) * yon.x + (cik.z - bas.z) * yon.z;
							kalin.add(cikisM - g.giris() - 0.6); // oyuncu genişliği payı
							Vec3 orta = bas.add(yon.scale((g.giris() + cikisM) / 2));
							int h = 0;
							while (h < 30 && !level.getBlockState(BlockPos.containing(orta.x, bas.y + h, orta.z)).getCollisionShape(level, BlockPos.containing(orta.x, bas.y + h, orta.z)).isEmpty()) h++;
							yuksek.add((double) h);
							if (ornek == null && cikisM - g.giris() < 3.5 && h >= 3 && g.giris() > 1.0) ornek = new double[] {bas.x, bas.y, bas.z, a * 45.0};
						}
					} else if (kesik) {
						duvarli++;
						asilamayan++;
					}
				}
			}
		}
		Function<List<Double>, Double> ort = l -> l.stream().mapToDouble(v -> v).average().orElse(0);
		List<Double> sk = new ArrayList<>(kalin);
		sk.sort(null);
		double medyan = sk.isEmpty() ? 0 : sk.get(sk.size() / 2);
		double enKalin = sk.isEmpty() ? 0 : sk.getLast();
		double yMin = yuksek.stream().mapToDouble(v -> v).min().orElse(0), yMax = yuksek.stream().mapToDouble(v -> v).max().orElse(0);
		if (ornek == null) ornek = new double[4];
		return new double[] {nokta, duvarli, asilan, ort.apply(kalin), medyan, enKalin, ort.apply(yuksek), yMin, yMax, asilamayan,
				ornek[0], ornek[1], ornek[2], ornek[3]};
	}

	private static String f(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}
}
