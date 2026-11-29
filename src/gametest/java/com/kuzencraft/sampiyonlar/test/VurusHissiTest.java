package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.client.VurusHissi;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.VurusPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Vuruş hissi (14 Kasım 2026, kullanıcı: "yakın dövüşçüyle kuleye vurduğumda vurup vurmadığımdan emin olamıyorum").
 * Gerçek sol tıkla (istemci yolu: nişangah → OtomatikSaldiriPayload) yakın dövüşçü Gölge Ustası kuleye, inhibitöre, nexusa
 * ve minyona vurur. Yapıların etrafına haritadaki gibi taş yapı kurulur (nexus kristali kendi gövdesinden geniş). Ölçülen:
 * vuruş sunucuya gitti mi, hasar verdi mi, vuranın istemcisine isabet / menzil dışı / korunuyor geri bildirimi geldi mi.
 */
@Katman(Katman.HIZLI)
public class VurusHissiTest extends TestTabani {
	public VurusHissiTest() {
		super("VURUS");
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
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				n.yapilar = new ArrayList<>(List.of(
						new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", 55.5, 0.5),
						new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "ic", 66.5, 0.5),
						new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "inhibKule", 75.5, 0.5),
						new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "inhibitor", 81.5, 0.5),
						new VadiNoktalari.YapiNoktasi("kirmizi", null, "nexusKule", 85.5, 6.5),
						new VadiNoktalari.YapiNoktasi("kirmizi", null, "nexusKule", 85.5, -5.5)));
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "golge_ustasi"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			double menzil = s.computeOnServer(sv -> Math.max(AbilityManager.durum(oyuncu(sv)).statlar.menzilBlok(), 2.6));
			System.out.println("[VURUS] yakin menzil (blok): " + menzil);

			// Haritadaki taş yapılar: dış kule (alt 5x5 + üst 3x3, 9 kat), inhibitör kristali (3x3x3), nexus (5x5 kaide + 3x3x4 kristal)
			s.runOnServer(sv -> {
				var level = sv.overworld();
				kutu(level, 53, -60, -2, 57, -58, 2, Blocks.STONE_BRICKS);
				kutu(level, 54, -57, -1, 56, -52, 1, Blocks.STONE_BRICKS);
				kutu(level, 80, -60, -1, 82, -58, 1, Blocks.AMETHYST_BLOCK);
				Nexus x = Mac.nexus("kirmizi");
				int nx = (int) Math.floor(x.getX()), ny = (int) Math.floor(x.getY()), nz = (int) Math.floor(x.getZ());
				kutu(level, nx - 2, ny, nz - 2, nx + 2, ny, nz + 2, Blocks.POLISHED_ANDESITE);
				kutu(level, nx - 1, ny + 1, nz - 1, nx + 1, ny + 4, nz + 1, Blocks.AMETHYST_BLOCK);
			});
			c.waitTicks(5);

			// Oyuncu 18. seviye: ölçüm sırasında kuleler vursa da ölmesin (her ölçümde can dolar)
			s.runOnServer(sv -> {
				var st = AbilityManager.durum(oyuncu(sv)).statlar;
				st.kumHavuzu();
				com.kuzencraft.sampiyonlar.stat.StatMotoru.uygula(oyuncu(sv), st);
				// Kuleler oyuncuya ateş etmesin (ekran görüntüsünü ışınları kapatmasın): menzil 1 birim
				for (VadiYapisi y : Yapilar.hepsi()) if (y instanceof Kule k) k.menzilAyarla(1);
			});

			// --- Minyon (küçük hedef; vanilla seçimi zaten buluyor) ---
			int minyonId = s.computeOnServer(sv -> {
				Minyon m = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.YAKIN, 600);
				m.snapTo(30.5, -60, 0.5, 90, 0);
				m.setNoAi(true);
				return m.getId();
			});
			c.waitTicks(3);
			Olcum minyon = olc(minyonId, 30.5 - 0.3 - 2.0, 0.5, -90, 25, "vurus-minyon");
			kontrol("minyon 2.0 blok: hasar ve isabet bildirimi (" + minyon + ")", minyon.hasar, minyon.hasar > 0 && minyon.sonuc == VurusPayload.ISABET);
			s.runOnServer(sv -> Minyonlar.sifirla());

			// --- Kule: bbox kenarından farklı uzaklıklarda; nişangah kulenin taşında (0.32.x'e kadar vuruş hiç gitmiyordu) ---
			int kuleId = s.computeOnServer(sv -> kule(sv, "dis").getId());
			double kenar = s.computeOnServer(sv -> kule(sv, "dis").getBoundingBox().minX);
			double[][] kuleDurumlari = {{0.6, 0}, {1.5, 0}, {1.5, 35}, {2.5, 0}, {3.2, 0}};
			for (double[] d : kuleDurumlari) {
				String ad = String.format(Locale.ROOT, "kule %.1f blok, egim %d", d[0], (int) d[1]);
				Olcum o = olc(kuleId, kenar - d[0], 0.5, -90, (float) d[1], d[0] == 1.5 && d[1] == 0 ? "vurus-kule-isabet" : null);
				kontrol(ad + ": hasar ve isabet bildirimi (" + o + ")", o.hasar, o.hasar > 0 && o.sonuc == VurusPayload.ISABET);
			}
			// Menzil dışı (4.5 blok): hasar yok, "menzil dışı" bildirimi
			Olcum uzak = olc(kuleId, kenar - 4.5, 0.5, -90, 0, "vurus-menzil-disi");
			kontrol("kule 4.5 blok: hasar yok, menzil disi bildirimi (" + uzak + ")", uzak.hasar, uzak.hasar <= 0 && uzak.sonuc == VurusPayload.MENZIL_DISI);
			// Basılı tutunca (3 tick'te bir istek) menzil dışı bildirimi seyrek: 20 tick'te en çok 3
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
			int sayac0 = c.computeOnClient(mc -> VurusHissi.sayac);
			c.getInput().holdKeyFor(o -> o.keyAttack, 20);
			c.waitTicks(2);
			int bosBildirim = c.computeOnClient(mc -> VurusHissi.sayac) - sayac0;
			kontrol("basili tutunca menzil disi bildirimi seyrek (20 tick <= 3)", bosBildirim, bosBildirim >= 1 && bosBildirim <= 3);
			// Basılı tutup menzile girince art arda vurur (saldırı hızıyla)
			s.runCommand(String.format(Locale.ROOT, "tp @p %.3f -60 0.5 -90 0", kenar - 1.5));
			c.waitTicks(3);
			float kuleOnce = s.computeOnServer(sv -> can(sv, kuleId));
			int isabet0 = c.computeOnClient(mc -> VurusHissi.sayac);
			c.getInput().holdKeyFor(o -> o.keyAttack, 50);
			c.waitTicks(2);
			int isabetler = c.computeOnClient(mc -> VurusHissi.sayac) - isabet0;
			float kuleKaybi = kuleOnce - s.computeOnServer(sv -> can(sv, kuleId));
			kontrol("basili tutunca 2.5 sn'de en az 2 isabet bildirimi, kule can kaybetti (" + kuleKaybi + ")", isabetler, isabetler >= 2 && kuleKaybi > 0);

			// --- İnhibitör (korunuyor): vuruş gider, hasar yok, "korunuyor" bildirimi ---
			int inhibId = s.computeOnServer(sv -> yapi(sv, "inhibitor").getId());
			double inhibKenar = s.computeOnServer(sv -> yapi(sv, "inhibitor").getBoundingBox().minX);
			Olcum inhib = olc(inhibId, inhibKenar - 1.5, 0.5, -90, 10, "vurus-korunuyor");
			kontrol("inhibitor (korunuyor): hasar yok, korunuyor bildirimi (" + inhib + ")", inhib.hasar, inhib.hasar <= 0 && inhib.sonuc == VurusPayload.KORUNUYOR);

			// --- Nexus: kristal gövdeden (2,6 blok) geniş; nişangah kristal taşında ---
			int nexusId = s.computeOnServer(sv -> Mac.nexus("kirmizi").getId());
			double nexusKenar = s.computeOnServer(sv -> Mac.nexus("kirmizi").getBoundingBox().minX);
			double nexusZ = s.computeOnServer(sv -> Mac.nexus("kirmizi").getZ());
			Olcum nexus = olc(nexusId, nexusKenar - 2.0, nexusZ, -90, 0, null);
			kontrol("nexus (kristal tasinda, korunuyor): vurus nexusa ulasti (" + nexus + ")", nexus.sonuc, nexus.sonuc == VurusPayload.KORUNUYOR);
			// Nexus açılınca (kuleler yıkık) aynı noktadan vurulur
			s.runOnServer(sv -> {
				for (VadiYapisi y : Yapilar.hepsi()) if (y.isAlive() && y.takim().equals("kirmizi")) y.kill(sv.overworld());
			});
			c.waitTicks(15);
			Olcum nexusAcik = olc(nexusId, nexusKenar - 2.0, nexusZ, -90, 0, "vurus-nexus");
			kontrol("nexus acik: kristal tasindan vurulur, isabet bildirimi (" + nexusAcik + ")", nexusAcik.hasar,
					nexusAcik.hasar > 0 && nexusAcik.sonuc == VurusPayload.ISABET);

			s.runOnServer(Mac::iptal);
			Minyonlar.dalgalarKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Vuruş hissi testleri başarısız: " + hatalar);
	}

	/** Ölçüm: istemcinin nişangahı (varlık mı blok mu), hedefin can kaybı, vurana gelen bildirim. */
	private record Olcum(String nisangah, double hasar, int sonuc) {
		@Override
		public String toString() {
			String[] adlar = {"isabet", "kritik", "menzil-disi", "korunuyor"};
			return String.format(Locale.ROOT, "nisangah=%s hasar=%.2f bildirim=%s", nisangah, hasar, sonuc < 0 ? "yok" : adlar[sonuc]);
		}
	}

	/** Oyuncuyu (x, z)'ye ışınlar, verilen açıyla bakar, gerçek sol tık basar; hedefin can kaybını ve bildirimi ölçer. */
	private Olcum olc(int hedefId, double x, double z, float yaw, float pitch, String ekran) {
		s.runCommand(String.format(Locale.ROOT, "tp @p %.3f -60 %.3f %.2f %.2f", x, z, yaw, pitch));
		c.waitTicks(4);
		s.runOnServer(sv -> {
			AbilityManager.durum(oyuncu(sv)).statlar.sonrakiSaldiri = 0;
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
		});
		String nisangah = c.computeOnClient(mc -> mc.hitResult == null ? "yok"
				: mc.hitResult instanceof EntityHitResult e ? (e.getEntity().getId() == hedefId ? "hedef" : "baska-varlik")
				: mc.hitResult.getType().name().toLowerCase(Locale.ROOT));
		c.runOnClient(mc -> {
			VurusHissi.sonSonuc = -1;
			mc.gui.hud.getChat().clearMessages(false);
			mc.gui.hud.clearTitles();
		});
		float once = s.computeOnServer(sv -> can(sv, hedefId));
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(2);
		if (ekran != null) c.takeScreenshot(ekran);
		c.waitTicks(2);
		float sonra = s.computeOnServer(sv -> can(sv, hedefId));
		int sonuc = c.computeOnClient(mc -> VurusHissi.sonHedef == hedefId ? VurusHissi.sonSonuc : -1);
		Olcum o = new Olcum(nisangah, once - sonra, sonuc);
		System.out.println("[VURUS] " + o);
		return o;
	}

	private static float can(MinecraftServer sv, int id) {
		return sv.overworld().getEntity(id) instanceof LivingEntity le ? le.getHealth() : -1;
	}

	private static void kutu(net.minecraft.server.level.ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1,
			net.minecraft.world.level.block.Block blok) {
		for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) {
			level.setBlockAndUpdate(new BlockPos(x, y, z), blok.defaultBlockState());
		}
	}

	private static Kule kule(MinecraftServer sv, String tur) {
		return (Kule) yapi(sv, tur);
	}

	private static VadiYapisi yapi(MinecraftServer sv, String tur) {
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y.isAlive() && y.takim().equals("kirmizi") && y.tur().id.equals(tur)) return y;
		}
		return null;
	}
}
