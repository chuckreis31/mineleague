package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Hazır Vadi haritası ({@link VadiHaritasi}): {@code /vadi kur onay} haritayı Vadi boyutuna kurar mı, üsler/kamplar/kuleler
 * haritanın üstüne oturuyor mu, paket alanı dışı boş mu, ikinci kurulum (Vadi'de oyuncu varken) çalışıyor mu, gerçek maçta
 * minyonlar 6 koridorda ilerliyor ve kamplar doğuyor mu. Kuşbakışı tarama: build/run/clientGameTest/vadi-hazir.png.
 */
@Katman(Katman.GECE)
public class VadiHaritasiTest extends TestTabani {
	public VadiHaritasiTest() {
		super("VADI-HARITA");
	}

	private static void yaz(String s) {
		System.out.println("[VADI-HARITA] " + s);
	}

	private static ServerLevel vadi(MinecraftServer s) {
		return VadiBoyutu.seviye(s);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null || System.getProperty("sampiyonlar.vadiUret") != null) return;
		TumTestler.haritaGerekli();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			var sv = dunya.getServer();
			String oyuncuOnce = sv.computeOnServer(s -> ozet(s.getPlayerList().getPlayers().getFirst()));

			// --- Kurulum ---
			long t0 = System.currentTimeMillis();
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 60) {
				context.waitTicks(10);
				bekle += 10;
			}
			long sn = (System.currentTimeMillis() - t0) / 1000;
			kontrol("kurulum 60 sn icinde bitti (" + sn + " sn)", bekle, !sv.computeOnServer(s -> VadiHaritasi.kuruluyor()));
			VadiNoktalari n = sv.computeOnServer(s -> {
				VadiNoktalari.unut();
				return VadiNoktalari.get(s);
			});
			kontrol("noktalar: vadi boyutu, hazir harita", n.boyut + " vadiMi=" + n.vadiMi(),
					"sampiyonlar:vadi".equals(n.boyut) && n.vadiMi() && n.yapilar().size() == HaritaTanimi.hazir().yapilar().size()
					&& n.kamplar().size() == HaritaTanimi.hazir().kamplar().size() && !n.yapilar().isEmpty());

			// --- Harita yerinde mi: üs, nexus, kamp ve kule noktalarının altı dolu, üstü açık ---
			String zemin = sv.computeOnServer(s -> {
				var level = vadi(s);
				StringBuilder sb = new StringBuilder();
				int dolu = 0, toplam = 0;
				List<double[]> noktalar = new ArrayList<>();
				noktalar.add(new double[] {n.mavi.x, n.mavi.z});
				noktalar.add(new double[] {n.kirmizi.x, n.kirmizi.z});
				for (var k : n.kamplar()) noktalar.add(new double[] {k.x, k.z});
				for (double[] p : noktalar) {
					int y = yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(p[0]), (int) Math.floor(p[1]));
					toplam++;
					if (y > 5 && y < 40) dolu++;
					else sb.append(String.format(Locale.ROOT, "(%.0f,%.0f)=%d ", p[0], p[1], y));
				}
				return dolu + "/" + toplam + " " + sb;
			});
			kontrol("us ve kamp noktalari harita zemininde (y 6-39)", zemin, zemin.startsWith("14/14"));
			int yapiYuksek = sv.computeOnServer(s -> {
				var level = vadi(s);
				int say = 0;
				for (var y : n.yapilar()) {
					// Kule/inhibitör blokları zeminden yüksek (taramada halka merkezleri)
					int h = 0;
					for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
						h = Math.max(h, yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(y.x) + dx, (int) Math.floor(y.z) + dz));
					if (h > 14) say++;
				}
				return say;
			});
			if (HaritaTanimi.hazir().yapiBloklari()) {
				kontrol("kule/inhibitor yerlerinde yapi var (28'in en az 24'u)", yapiYuksek, yapiYuksek >= HaritaTanimi.hazir().yapilar().size() - 4);
			} else {
				yaz("haritada kule kaidesi yok (gri kutu; yapilar yalniz varlik): blok yapisi denetimi atlandi");
			}
			String disari = sv.computeOnServer(s -> {
				var level = vadi(s);
				int bos = 0;
				int[][] noktalar = {{-400, -400}, {600, 600}, {-300, 300}, {500, -250}};
				for (int[] p : noktalar) if (yukseklik(level, Heightmap.Types.MOTION_BLOCKING, p[0], p[1]) <= level.getMinY()) bos++;
				return bos + "/4";
			});
			kontrol("paket alani disi bos (hava)", disari, disari.equals("4/4"));

			sv.runOnServer(s -> HaritaTest.kusbakisi(vadi(s), -75, -93, 250, 232, 1, false, "vadi-hazir"));
			String[] bakislar = {TestHaritasi.merkez(150) + " 0 90", TestHaritasi.us(Takimlar.MAVI, 30) + " -45 35", TestHaritasi.merkezX() + " 30 30 0 40",
					TestHaritasi.us(Takimlar.KIRMIZI, 30) + " 135 35"};
			int i = 0;
			for (String b : bakislar) {
				sv.runCommand("gamemode spectator @p");
				sv.runCommand("execute in sampiyonlar:vadi run tp @p " + b);
				context.waitTicks(10);
				dunya.getConnection().waitForChunksRender();
				context.waitTicks(10);
				context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				context.takeScreenshot("vadi-hazir-" + (i++));
			}

			// --- Doğal doğma: oyuncu (yaratıcı, izleyici değil) mavi üs yakınında, 2400 tick (hayvanlar 400 tick'te bir).
			// Yüklenen vanilla yaratıkları kaldıran temizlik kapalı: ölçülen gerçekten doğmama olsun ---
			boolean moonrise = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("moonrise");
			sv.runOnServer(s -> VadiBoyutu.temizlikKapali = true);
			sv.runCommand("gamemode creative @p");
			sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.1f %d %.1f", n.mavi.x + 30, 30, n.mavi.z - 30));
			context.waitTicks(20);
			long g0 = sv.computeOnServer(s -> vadi(s).getGameTime());
			// (tick sprint test ortamında hızlanmıyor: istemci tick'leriyle eşzamanlı; 2400 tick = 2 dk, 6 hayvan döngüsü)
			context.waitTicks(2400);
			long gecen = sv.computeOnServer(s -> vadi(s).getGameTime()) - g0;
			String dogal = sv.computeOnServer(s -> vanillaOzet(vadi(s)));
			kontrol("2400 tick sonra vadide dogal dogan vanilla yaratik yok (" + gecen + " tick)", dogal, dogal.startsWith("0 ") && gecen >= 2400);

			// --- Kalıcı kayıtlı hayvanlar: 6 domuz doğur (zeminde; y=30'dan düşen domuz ölür), yeniden kur, oyuncuyu geri getirip say.
			// Konsoldan kurulum oyuncuyu taşımaz: domuzların parçaları ancak oyuncu dönünce yüklenir ---
			sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.1f %d %.1f", n.mavi.x, 30, n.mavi.z));
			context.waitTicks(20);
			domuzDogur(sv, n, 4);
			context.waitTicks(5);
			String domuzOnce = sv.computeOnServer(s -> vanillaOzet(vadi(s)));

			// --- İkinci kurulum: oyuncu Vadi'deyken (önce dışarı çıkarılmalı, parçalar boşalınca yazılmalı).
			// Varlık deposu silinmeden (0.34.6 davranışı): domuzlar geri gelmeli — teşhis ---
			sv.runOnServer(s -> VadiHaritasi.varlikDeposunuSil = false);
			t0 = System.currentTimeMillis();
			kur(context, sv);
			kontrol("ikinci kurulum bitti (" + (System.currentTimeMillis() - t0) / 1000 + " sn)", "",
					!sv.computeOnServer(s -> VadiHaritasi.kuruluyor()));
			int h2 = sv.computeOnServer(s -> yukseklik(vadi(s), Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(n.mavi.x), (int) Math.floor(n.mavi.z)));
			kontrol("ikinci kurulumdan sonra mavi us zemini", h2, h2 > 5 && h2 < 40);
			String domuz2 = mavideSay(context, sv, n);
			kontrol("teshis: varlik deposu silinmezse domuzlar yeniden kurulumdan sonra da var (once: " + domuzOnce + ")", domuz2,
					domuzOnce.startsWith("6 ") && domuz2.startsWith("6 "));

			// --- Üçüncü kurulum: varlık deposu silinir (Moonrise'da silinmez, yüklenince kaldırılır) ---
			sv.runOnServer(s -> VadiHaritasi.varlikDeposunuSil = true);
			kur(context, sv);
			String domuz3 = mavideSay(context, sv, n);
			if (moonrise) yaz("Moonrise: varlik deposu kurulumda silinmez (yuklenince kaldirilir); ucuncu kurulumdan sonra: " + domuz3);
			else kontrol("ucuncu kurulum (varlik deposu silinir) sonrasi eski domuzlar yok", domuz3, domuz3.startsWith("0 "));

			// --- Var olan dünya: kayıtlı domuzlar parçalar yüklenince kaldırılır ---
			domuzDogur(sv, n, 7);
			context.waitTicks(5);
			String kayitli = sv.computeOnServer(s -> vanillaOzet(vadi(s)));
			sv.runCommand("execute in minecraft:overworld run tp @p 0 120 0");
			int bosal = 0;
			while (sv.computeOnServer(s -> vadi(s).getChunkSource().getLoadedChunksCount()) > 0 && bosal < 20 * 30) {
				context.waitTicks(10);
				bosal += 10;
			}
			context.waitTicks(20);
			sv.runOnServer(s -> VadiBoyutu.temizlikKapali = false);
			String temiz = mavideSay(context, sv, n);
			kontrol("kayitli domuzlar yuklenince kaldirildi (once: " + kayitli + ", bosalma " + bosal + " tick)", temiz, temiz.startsWith("0 ")
					&& kayitli.startsWith(moonrise ? "" : "6 "));

			// --- Gerçek maç: 6 koridorda minyonlar, kamplar ---
			sv.runOnServer(s -> {
				var p = s.getPlayerList().getPlayers().getFirst();
				com.kuzencraft.sampiyonlar.champion.Takimlar.katil(p, "mavi");
				yaz("mac baslat: " + Mac.baslat(s));
				com.kuzencraft.sampiyonlar.network.ModNetworking.sec(p, "kasif");
			});
			context.waitTicks(80);
			context.runOnClient(mc -> mc.gui.setScreen(null));
			sv.runOnServer(s -> Mac.oyunSuresiAyarla(595));
			context.waitTicks(20 * 20);
			String minyon = sv.computeOnServer(s -> {
				StringBuilder sb = new StringBuilder();
				int ilerleyen = 0;
				for (String takim : new String[] {"mavi", "kirmizi"}) {
					for (String k : VadiNoktalari.KORIDOR_ADLARI) {
						int en = 0, adet = 0;
						for (var m : Minyonlar.canli()) {
							if (!m.koridor.equals(k) || !m.takim().equals(takim)) continue;
							adet++;
							en = Math.max(en, m.yolIndeks());
						}
						if (adet > 0 && en >= 3) ilerleyen++;
						sb.append(takim).append('/').append(k).append(' ').append(adet).append(" minyon nokta ").append(en).append("; ");
					}
				}
				return ilerleyen + "/6 " + sb;
			});
			kontrol("minyonlar 6 koridorda ilerliyor", minyon, minyon.startsWith("6/6"));
			// Kuleler haritanın taş kulelerinin içinde/üstünde (0.34.1: yüklü olmayan parçada y=0'a, yerin altına iniyordu)
			String kuleY = sv.computeOnServer(s -> {
				int dogru = 0, toplam = 0;
				StringBuilder yanlis = new StringBuilder();
				for (var y : com.kuzencraft.sampiyonlar.mac.Yapilar.hepsi()) {
					toplam++;
					if (y.getY() > 6 && y.getY() < 40 && y.getBbHeight() > 3) dogru++;
					else yanlis.append(String.format(Locale.ROOT, "%s(%.0f,%.0f,%.0f h%.1f) ", y.tur(), y.getX(), y.getY(), y.getZ(), y.getBbHeight()));
				}
				return dogru + "/" + toplam + " " + yanlis;
			});
			kontrol("yapilar harita zemininde (y 7-39) ve boylu", kuleY, kuleY.startsWith(kuleY.substring(kuleY.indexOf('/') + 1, kuleY.indexOf(' ')) + "/"));
			// Vanilla canavar/hayvan doğmadı (doğal doğma Vadi'de kapalı)
			String vanilla = sv.computeOnServer(s -> {
				int n2 = 0;
				StringBuilder sb = new StringBuilder();
				for (var e : vadi(s).getAllEntities()) {
					if (e instanceof net.minecraft.world.entity.Mob m && "minecraft".equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getNamespace())) {
						n2++;
						sb.append(m.getType().toShortString()).append(' ');
					}
				}
				return n2 + " " + sb;
			});
			kontrol("vadide vanilla canavar yok", vanilla, vanilla.startsWith("0 "));
			sv.runCommand("execute in sampiyonlar:vadi run tp @p " + TestHaritasi.merkez(100) + " 0 90");
			context.waitTicks(10);
			dunya.getConnection().waitForChunksRender();
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("vadi-hazir-mac");
			sv.runOnServer(s -> Mac.oyunSuresiAyarla(68 * 20));
			context.waitTicks(10);
			int canavar = sv.computeOnServer(s -> {
				int t = 0;
				for (var k : com.kuzencraft.sampiyonlar.mac.Orman.kamplar()) t += k.uyeler().size();
				return t;
			});
			kontrol("orman kamplari dogdu (12 kamp)", canavar, canavar >= 20);
			// Nehir yengeci: yol noktaları nehirde (cam/su), doğan yengeç 8 sn sonra hâlâ nehirde (karaya çıkıp takılmıyor)
			String yol = sv.computeOnServer(s -> {
				var level = vadi(s);
				StringBuilder sb = new StringBuilder();
				int karada = 0, toplam = 0;
				for (var nh : com.kuzencraft.sampiyonlar.mac.Yengecler.nehirler()) {
					sb.append(nh.ad).append('=').append(nh.yol.size()).append(' ');
					for (var p : nh.yol) {
						toplam++;
						if (!com.kuzencraft.sampiyonlar.mac.Yengecler.nehirMi(level, p.x, p.z, p.y)) karada++;
					}
					if (nh.yengec() == null) com.kuzencraft.sampiyonlar.mac.Yengecler.dogur(s, nh, true);
				}
				return karada + "/" + toplam + " karada; " + sb;
			});
			kontrol("yengec yolu nehirde (her nehirde en az 6 nokta)", yol, yol.startsWith("0/") && !yol.matches(".*=[0-5] .*"));
			context.waitTicks(20 * 8);
			String yengec = sv.computeOnServer(s -> {
				StringBuilder sb = new StringBuilder();
				int nehirde = 0, n2 = 0;
				for (var nh : com.kuzencraft.sampiyonlar.mac.Yengecler.nehirler()) {
					var y = nh.yengec();
					if (y == null) continue;
					n2++;
					boolean ok = com.kuzencraft.sampiyonlar.mac.Yengecler.nehirMi(vadi(s), y.getX(), y.getZ(), y.getY());
					if (ok) nehirde++;
					sb.append(String.format(Locale.ROOT, "%s(%.1f,%.1f,%.1f %s) ", nh.ad, y.getX(), y.getY(), y.getZ(), ok ? "nehir" : "KARA"));
				}
				return nehirde + "/" + n2 + " " + sb;
			});
			kontrol("yengecler 8 sn sonra nehirde", yengec, yengec.startsWith("2/2"));
			// Kule can çubuğu: mavi dış orta kulenin önünden ekran görüntüsü (çubuk göz hizasında, kulenin önünde)
			sv.runCommand("gamemode spectator @p");
			sv.runCommand("execute in sampiyonlar:vadi run tp @p 64.5 14 34.5 -30 5");
			context.waitTicks(15);
			dunya.getConnection().waitForChunksRender();
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("vadi-hazir-kule");
			// Minimap yönü (LoL düzeni): mavi üs sol alt, Baron sol üst, ejderha sağ alt, üst koridorun köşesi sol üst
			String yon = context.computeOnClient(mc -> {
				int s2 = 100;
				java.util.function.BiFunction<Double, Double, String> b = (x, z) -> {
					int px = com.kuzencraft.sampiyonlar.client.MinimapHud.ekranX(x, z, 0, s2);
					int py = com.kuzencraft.sampiyonlar.client.MinimapHud.ekranY(x, z, 0, s2);
					return (py < 50 ? "ust" : "alt") + "-" + (px < 50 ? "sol" : "sag");
				};
				var ust = n.koridor("ust");
				var kose = ust.get(ust.size() / 2);
				return "mavi=" + b.apply(n.mavi.x, n.mavi.z) + " baron=" + b.apply(n.baronCukuru().x, n.baronCukuru().z) + " ejder="
						+ b.apply(n.ejderCukuru().x, n.ejderCukuru().z) + " ustKoridorOrtasi=" + b.apply(kose.x, kose.z);
			});
			// Genel kural (her harita): mavi üs solda, kırmızı sağda; Baron/Kolos çukuru üst, ejderha alt yarıda; üst koridorun ortası üstte
			String genel = context.computeOnClient(mc -> {
				int s2 = 100;
				java.util.function.BiFunction<Double, Double, int[]> e = (x, z) -> new int[] {
						com.kuzencraft.sampiyonlar.client.MinimapHud.ekranX(x, z, 0, s2), com.kuzencraft.sampiyonlar.client.MinimapHud.ekranY(x, z, 0, s2)};
				var ust = n.koridor("ust");
				var kose = ust.get(ust.size() / 2);
				int[] m = e.apply(n.mavi.x, n.mavi.z), k = e.apply(n.kirmizi.x, n.kirmizi.z), b = e.apply(n.baronCukuru().x, n.baronCukuru().z),
						d = e.apply(n.ejderCukuru().x, n.ejderCukuru().z), u = e.apply(kose.x, kose.z);
				return (m[0] < k[0] ? "mavi-solda" : "mavi-SAGDA") + " " + (b[1] < 50 ? "baron-ustte" : "baron-ALTTA") + " "
						+ (d[1] > 50 ? "ejder-altta" : "ejder-USTTE") + " " + (u[1] < 50 ? "ust-koridor-ustte" : "ust-koridor-ALTTA");
			});
			kontrol("minimap yonu (" + yon + ")", genel, genel.equals("mavi-solda baron-ustte ejder-altta ust-koridor-ustte"));
			sv.runOnServer(s -> {
				Mac.iptal(s);
				com.kuzencraft.sampiyonlar.champion.Takimlar.katil(s.getPlayerList().getPlayers().getFirst(), null);
			});
			context.waitTicks(10);
			String oyuncuSonra = sv.computeOnServer(s -> ozet(s.getPlayerList().getPlayers().getFirst()));
			yaz("oyuncu once: " + oyuncuOnce + " / sonra: " + oyuncuSonra);
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Vadi haritasi testleri basarisiz: " + hatalar);
	}

	/** Yükseklik haritası (parça yüklü değilse Level.getHeight dünya tabanını döndürür: önce yükle). */
	private static int yukseklik(ServerLevel level, Heightmap.Types tur, int x, int z) {
		level.getChunk(x >> 4, z >> 4);
		return level.getHeight(tur, x, z);
	}

	private static void kur(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext sv) {
		sv.runCommand("vadi kur onay");
		int bekle = 0;
		while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 60) {
			context.waitTicks(10);
			bekle += 10;
		}
	}

	/** Oyuncuyu mavi üsse getirip domuzların parçaları (ve varlıkları) yüklenince Vadi'deki vanilla yaratıkları sayar. */
	private static String mavideSay(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext sv,
			VadiNoktalari n) {
		sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.1f %d %.1f", n.mavi.x, 30, n.mavi.z));
		context.waitTicks(60);
		return sv.computeOnServer(s -> vanillaOzet(vadi(s)));
	}

	private static void domuzDogur(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext sv, VadiNoktalari n, int dz) {
		for (int d = 0; d < 6; d++)
			sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run summon minecraft:pig %.1f %d %.1f", n.mavi.x + 4 + d,
					zemin(sv, n.mavi.x + 4 + d, n.mavi.z + dz), n.mavi.z + dz));
	}

	/** Domuzları düşüp ölmesinler diye zemine doğur (y=30'dan düşen domuz düşme hasarıyla ölür). */
	private static int zemin(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext sv, double x, double z) {
		return sv.computeOnServer(s -> yukseklik(vadi(s), Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)));
	}

	/** Vadi'de yüklü vanilla ({@code minecraft:}) yaratıklar: "adet tür tür ...". */
	private static String vanillaOzet(ServerLevel level) {
		int n = 0;
		StringBuilder sb = new StringBuilder();
		for (var e : level.getAllEntities()) {
			if (e instanceof net.minecraft.world.entity.Mob m && !m.isRemoved()
					&& "minecraft".equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getNamespace())) {
				n++;
				sb.append(m.getType().toShortString()).append(' ');
			}
		}
		return n + " " + sb;
	}

	private static String ozet(net.minecraft.server.level.ServerPlayer p) {
		BlockPos b = p.blockPosition();
		return p.level().dimension().identifier() + " " + b.getX() + "," + b.getY() + "," + b.getZ() + " " + p.gameMode();
	}
}
