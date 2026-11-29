package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.MinimapHud;
import com.kuzencraft.sampiyonlar.client.TabEkrani;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Cali;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import com.kuzencraft.sampiyonlar.mac.Roller;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.MinimapPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.RolPayload;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Kullanıcının gerçek maçından üç bildirim (16 Kasım 2026), hazır Vadi haritasında:
 * <ol>
 *   <li><b>Tab sırası</b>: oyuncu istemciden (RolPayload) Üst'ü seçer, {@code /vadi bot doldur}, maç; seçimde Orta'ya
 *       geçer (sunucu kaydındaki gerçek maç böyleydi). Tab satırları her iki takımda Üst, Orman, Orta, Nişancı, Destek
 *       sırasında mı, istemciye giden tablo da öyle mi. Ekran görüntüsü: saha-tab.</li>
 *   <li><b>Minimapte yapı canı</b>: kulelere/inhibitöre/nexusa farklı can verilir; istemciye (rakip yapılar dahil) doğru
 *       yüzde gelir, ikon canı kadar dolu çizilir. Ekran görüntüsü: saha-minimap-yapi.</li>
 *   <li><b>Çalı</b>: haritadaki her çalı (Cali kümesi) için, koridora minyon taşma mesafesindekilerde: mavi oyuncu çalının
 *       içinde, kırmızı minyon çalının dışında 3-7 blok ötede (duvarsız): oyuncu kırmızıya gizli mi, minyon onu hedef alıyor
 *       mu; denetim: aynı minyonun yanında, çalı dışında duran oyuncuyu hedef alır. Ayrıca harita yüzeyindeki bitki blok
 *       türleri sayılır (çalı sayılmayan bitki kümesi var mı). Ekran görüntüsü: saha-cali-ust-kirmizi.</li>
 * </ol>
 */
@Katman(Katman.GECE)
public class SahaBildirimTest extends TestTabani {
	public SahaBildirimTest() {
		super("SAHA");
	}

	private TestServerContext sv;

	private static void yaz(String s) {
		System.out.println("[SAHA] " + s);
	}

	protected static ServerPlayer oyuncu(MinecraftServer s) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) if (!(p instanceof Bot)) return p;
		return null;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			sv = dunya.getServer();
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 90) {
				c.waitTicks(10);
				bekle += 10;
			}
			sv.runOnServer(s -> {
				VadiNoktalari.unut();
				Minyonlar.dalgalarKapali = true;
				Dukkan.pasifAltinKapali = true;
			});
			sv.runCommand("gamerule advance_time false");
			sv.runCommand("time set noon");
			sv.runCommand("execute as @p run vadi katil mavi");

			tabSirasi();
			minimapYapilari();
			calilar();

			sv.runOnServer(s -> {
				Minyonlar.dalgalarKapali = false;
				Dukkan.pasifAltinKapali = false;
			});
			sv.runCommand("execute as @p run vadi ayril");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("SahaBildirimTest: " + String.join("; ", hatalar));
	}

	// --- 1. Tab sırası ------------------------------------------------------------------------------------------

	private String rolOku() {
		return sv.computeOnServer(s -> Roller.rol(oyuncu(s)));
	}

	/** Takımın Tab satırları "ad/rol" olarak (sunucunun gönderdiği sırayla). */
	private static String satirlar(List<TabloPayload.Satir> l, int takim) {
		List<String> r = new ArrayList<>();
		for (TabloPayload.Satir s : l) if (s.takim() == takim) r.add(s.ad() + "/" + s.rol());
		return String.join(" ", r);
	}

	private static boolean rolSirali(List<TabloPayload.Satir> l, int takim) {
		int onceki = -1;
		for (TabloPayload.Satir s : l) {
			if (s.takim() != takim) continue;
			int i = Roller.sira(s.rol());
			if (i < onceki) return false;
			onceki = i;
		}
		return true;
	}

	private void tabSirasi() {
		// Gerçek istemciden rol seçimi (seçim ekranındaki düğmenin gönderdiği paket)
		c.runOnClient(mc -> ClientPlayNetworking.send(new RolPayload("ust")));
		c.waitTicks(5);
		kontrol("istemciden Üst seçildi (sunucu kaydı)", rolOku(), rolOku().equals("ust"));
		sv.runCommand("vadi bot doldur");
		c.waitTicks(25);
		String botRolleri = sv.computeOnServer(s -> {
			List<String> l = new ArrayList<>();
			for (Bot b : Botlar.hepsi()) if (Takimlar.MAVI.equals(Takimlar.takimi(b))) l.add(Roller.rol(b));
			java.util.Collections.sort(l);
			return String.join(",", l);
		});
		kontrol("mavi botlar Üst'ü boş bıraktı", botRolleri, botRolleri.equals("alt,destek,orman,orta"));

		String hata = sv.computeOnServer(Mac::baslat);
		kontrol("maç başladı (yasak + seçim)", hata, hata == null);
		c.waitTicks(5);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		boolean ortaya = false;
		int t = 0;
		while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 120) {
			if (Mac.asama() == Mac.Asama.SECIM && !Mac.yasakAsamasinda()) {
				if (!ortaya) {
					// Sunucu kaydındaki maç: oyuncu seçimde Orta'ya geçti (oyun boyu orta koridorda oynadı)
					c.runOnClient(mc -> ClientPlayNetworking.send(new RolPayload("orta")));
					ortaya = true;
					c.waitTicks(30); // botlar rolleri her saniye yeniden dağıtır
				}
				sv.runOnServer(s -> {
					ServerPlayer p = oyuncu(s);
					Mac.Istatistik ist = Mac.istatistik(p);
					if (ist == null || ist.kilitli) return;
					for (String id : new String[] {"kasif", "tas_dev", "gece_avcisi", "ates_kizi"}) {
						ModNetworking.sec(p, id);
						if (Mac.istatistik(p).kilitli) return;
					}
				});
			}
			c.waitTicks(10);
			t += 10;
		}
		kontrol("oyun başladı", Mac.asama(), Mac.asama() == Mac.Asama.OYUN);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(30);

		String[] sunucu = sv.computeOnServer(s -> {
			List<TabloPayload.Satir> l = Mac.tabloSatirlari(s, oyuncu(s));
			return new String[] {satirlar(l, 0), satirlar(l, 1), String.valueOf(rolSirali(l, 0) && rolSirali(l, 1)), Roller.rol(oyuncu(s))};
		});
		yaz("sunucu mavi: " + sunucu[0]);
		yaz("sunucu kirmizi: " + sunucu[1]);
		kontrol("oyuncunun rolü (seçimde Orta'ya geçti)", sunucu[3], sunucu[3].equals("orta"));
		kontrol("sunucu Tab satırları iki takımda rol sırasında", sunucu[0] + " | " + sunucu[1], sunucu[2].equals("true"));
		kontrol("mavi: her rol bir kez (bot Orta'dan Üst'e geçti)", sunucu[0],
				sunucu[0].matches("\\S+/ust \\S+/orman \\S+/orta \\S+/alt \\S+/destek") && sunucu[0].contains("/orta") && sunucu[0].split(" ")[2].startsWith(sv.computeOnServer(s -> oyuncu(s).getScoreboardName())));
		List<TabloPayload.Satir> istemci = c.computeOnClient(mc -> TabEkrani.tablo.satirlar());
		kontrol("istemciye giden Tab tablosu da rol sırasında", satirlar(istemci, 0), rolSirali(istemci, 0) && rolSirali(istemci, 1)
				&& satirlar(istemci, 0).equals(sunucu[0]));
		c.getInput().holdKey(o -> o.keyPlayerList);
		c.waitTicks(3);
		c.takeScreenshot("saha-tab");
		c.getInput().releaseKey(o -> o.keyPlayerList);

		// Rolsüz oyuncu (seçili role tekrar tıklayıp kaldıran) LoL'de olduğu gibi boş kalan rolün yerinde görünür
		String rolsuz = sv.computeOnServer(s -> {
			ServerPlayer p = oyuncu(s);
			p.setAttached(com.kuzencraft.sampiyonlar.Sampiyonlar.ROL, "");
			List<TabloPayload.Satir> l = Mac.tabloSatirlari(s, p);
			String r = satirlar(l, 0);
			p.setAttached(com.kuzencraft.sampiyonlar.Sampiyonlar.ROL, "orta");
			return r;
		});
		yaz("rolsüz oyuncu: " + rolsuz);
		String ad = sv.computeOnServer(s -> oyuncu(s).getScoreboardName());
		kontrol("rolsüz oyuncu takımdaki boş rolün (orta) yerinde, en altta değil", rolsuz, rolsuz.split(" ").length == 5
				&& rolsuz.split(" ")[2].startsWith(ad + "/"));

		sv.runCommand("vadi bot temizle");
		c.waitTicks(5);
	}

	// --- 2. Minimapte yapı canı ---------------------------------------------------------------------------------

	private static VadiYapisi yapi(String takim, VadiYapisi.Tur tur, double x, double z) {
		VadiYapisi en = null;
		double enAz = Double.MAX_VALUE;
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!y.isAlive() || !takim.equals(y.takim()) || y.tur() != tur) continue;
			double d = Math.hypot(y.getX() - x, y.getZ() - z);
			if (d < enAz) {
				enAz = d;
				en = y;
			}
		}
		return en;
	}

	private void minimapYapilari() {
		// [takım, tür, x, z, can %]
		Object[][] l = {
				{Takimlar.MAVI, VadiYapisi.Tur.DIS, 141.5, -46.0, 100},
				{Takimlar.MAVI, VadiYapisi.Tur.IC, 78.5, -36.5, 60},
				{Takimlar.MAVI, VadiYapisi.Tur.INHIB_KULE, 31.5, -42.5, 25},
				{Takimlar.MAVI, VadiYapisi.Tur.INHIBITOR, 16.5, -42.5, 10},
				{Takimlar.KIRMIZI, VadiYapisi.Tur.DIS, 204.5, 15.5, 40},
				{Takimlar.KIRMIZI, VadiYapisi.Tur.IC, 193.5, 72.5, 75}};
		Map<Integer, Integer> beklenen = sv.computeOnServer(s -> {
			Map<Integer, Integer> m = new HashMap<>();
			for (Object[] o : l) {
				VadiYapisi y = yapi((String) o[0], (VadiYapisi.Tur) o[1], (double) o[2], (double) o[3]);
				if (y == null) continue;
				y.setHealth(y.getMaxHealth() * (int) o[4] / 100F);
				m.put(y.getId(), (int) o[4]);
			}
			Nexus x = Mac.nexus(Takimlar.KIRMIZI);
			if (x != null) {
				x.setHealth(x.getMaxHealth() * 0.5F);
				m.put(x.getId(), 50);
			}
			return m;
		});
		kontrol("yapılar bulundu", beklenen.size(), beklenen.size() == l.length + 1);
		// Mavi üssün yakınından bak (minimap her yerde aynı; rakip yapı görüş dışında)
		sv.runCommand("execute in sampiyonlar:vadi run tp @p 60 30 -30 0 60");
		c.waitTicks(30);
		Map<Integer, Integer> gelen = c.computeOnClient(mc -> {
			Map<Integer, Integer> m = new HashMap<>();
			for (MinimapPayload.Birim b : MinimapHud.durum().birimler()) if (beklenen.containsKey(b.id())) m.put(b.id(), (int) b.can());
			return m;
		});
		kontrol("istemciye her yapının (rakipler dahil, görüş dışında) can yüzdesi geliyor (±2: yenilenme)", gelen + " / " + beklenen, gelen.keySet().equals(beklenen.keySet()) && beklenen.entrySet().stream().allMatch(e -> Math.abs(gelen.get(e.getKey()) - e.getValue()) <= 2)); // inhibitör yenilenir
		int[] kesimler = {MinimapHud.kesim(0, 6, 100), MinimapHud.kesim(0, 6, 50), MinimapHud.kesim(0, 6, 10), MinimapHud.kesim(0, 6, 0)};
		kontrol("ikon dolgusu: %100 tam, %50 yarı, %10 bir satır, %0 boş (6 satırlık kule)", java.util.Arrays.toString(kesimler),
				java.util.Arrays.equals(kesimler, new int[] {0, 3, 5, 6}));
		c.takeScreenshot("saha-minimap-yapi");
		sv.runOnServer(s -> {
			for (VadiYapisi y : Yapilar.hepsi()) if (y.isAlive()) y.setHealth(y.getMaxHealth());
			Nexus x = Mac.nexus(Takimlar.KIRMIZI);
			if (x != null) x.setHealth(x.getMaxHealth());
		});
	}

	// --- 3. Çalılar ---------------------------------------------------------------------------------------------

	/** Bir çalı kümesi: kimlik, blok sayısı, oyuncunun duracağı (en içteki) taban bloğu, en yakın koridor ve uzaklığı. */
	private record Kume(long id, int boy, BlockPos ic, String koridor, double koridorUzak) {}

	private static double[] enYakinKoridor(MinecraftServer s, Vec3 p) {
		String[] adlar = VadiNoktalari.KORIDOR_ADLARI;
		double enD = Double.MAX_VALUE;
		int en = 0;
		for (int k = 0; k < adlar.length; k++) {
			List<Vec3> yol = VadiNoktalari.get(s).koridor(adlar[k]);
			for (int i = 0; i + 1 < yol.size(); i++) {
				Vec3 a = yol.get(i), b = yol.get(i + 1);
				double dx = b.x - a.x, dz = b.z - a.z, uz = dx * dx + dz * dz;
				double u = uz < 1.0E-6 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.z - a.z) * dz) / uz));
				double d = Math.hypot(p.x - (a.x + dx * u), p.z - (a.z + dz * u));
				if (d < enD) {
					enD = d;
					en = k;
				}
			}
		}
		return new double[] {en, enD};
	}

	private static boolean cali(ServerLevel l, BlockPos p) {
		return Cali.caliBlok(l.getBlockState(p));
	}

	/** Haritayı tara: çalı kümeleri + yüzeydeki bitki türleri sayımı (günlüğe). */
	private static List<Kume> kumeler(MinecraftServer s) {
		ServerLevel l = VadiBoyutu.seviye(s);
		VadiNoktalari n = VadiNoktalari.get(s);
		int x0 = (int) Math.min(n.mavi.x, n.kirmizi.x) - 30, x1 = (int) Math.max(n.mavi.x, n.kirmizi.x) + 30;
		int z0 = (int) Math.min(n.mavi.z, n.kirmizi.z) - 30, z1 = (int) Math.max(n.mavi.z, n.kirmizi.z) + 30;
		for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) l.getChunk(cx, cz);
		Map<Long, List<BlockPos>> kume = new HashMap<>();
		Map<String, Integer> bitki = new TreeMap<>();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				int h = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
				for (int y = h - 1; y >= h - 4; y--) {
					m.set(x, y, z);
					BlockState st = l.getBlockState(m);
					if (st.isAir()) continue;
					if (Cali.caliBlok(st)) {
						BlockPos p = m.immutable();
						kume.computeIfAbsent(Cali.kimlik(l, p), k -> new ArrayList<>()).add(p);
					} else if (st.getCollisionShape(l, m).isEmpty() && st.getFluidState().isEmpty()) {
						bitki.merge(BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath(), 1, Integer::sum);
					}
				}
			}
		}
		yaz("yüzeydeki çalı sayılmayan geçilebilir bloklar: " + bitki);
		List<Kume> sonuc = new ArrayList<>();
		for (Map.Entry<Long, List<BlockPos>> e : kume.entrySet()) {
			List<BlockPos> bl = e.getValue();
			double ox = 0, oz = 0;
			for (BlockPos p : bl) {
				ox += p.getX();
				oz += p.getZ();
			}
			ox /= bl.size();
			oz /= bl.size();
			// Oyuncunun duracağı yer: altı dolu, kendisi ve dört yanı çalı olan taban bloğu (yoksa herhangi taban), merkeze en yakın
			BlockPos en = null;
			double enAz = Double.MAX_VALUE;
			for (int tur = 0; tur < 2 && en == null; tur++) {
				for (BlockPos p : bl) {
					if (Cali.caliBlok(l.getBlockState(p.below())) || l.getBlockState(p.below()).isAir()) continue;
					if (tur == 0 && !(cali(l, p.north()) && cali(l, p.south()) && cali(l, p.east()) && cali(l, p.west()))) continue;
					double d = Math.hypot(p.getX() + 0.5 - ox, p.getZ() + 0.5 - oz);
					if (d < enAz) {
						enAz = d;
						en = p;
					}
				}
			}
			if (en == null) continue;
			double[] k = enYakinKoridor(s, Vec3.atBottomCenterOf(en));
			sonuc.add(new Kume(e.getKey(), bl.size(), en, VadiNoktalari.KORIDOR_ADLARI[(int) k[0]], k[1]));
		}
		sonuc.sort(java.util.Comparator.comparingDouble(Kume::koridorUzak));
		return sonuc;
	}

	/** Çalının dışında, oyuncuya 3-7 blok, duvarsız ve aynı yükseklikte minyon yeri (yoksa null). */
	private static Vec3 minyonYeri(ServerLevel l, BlockPos ic, Vec3 koridorYonu) {
		Vec3 oyuncuGovde = Vec3.atBottomCenterOf(ic).add(0, 1.0, 0);
		Vec3 en = null;
		double enPuan = Double.MAX_VALUE;
		for (int r = 3; r <= 7; r++) {
			for (int a = 0; a < 24; a++) {
				double aci = a * Math.PI * 2 / 24;
				int x = (int) Math.floor(ic.getX() + 0.5 + Math.cos(aci) * r), z = (int) Math.floor(ic.getZ() + 0.5 + Math.sin(aci) * r);
				int h = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				BlockPos ayak = new BlockPos(x, h, z);
				if (Math.abs(h - ic.getY()) > 2 || cali(l, ayak) || cali(l, ayak.above()) || cali(l, ayak.below())) continue;
				if (!l.getBlockState(ayak).getCollisionShape(l, ayak).isEmpty() || !l.getBlockState(ayak.above()).getCollisionShape(l, ayak.above()).isEmpty()) continue;
				Vec3 v = Vec3.atBottomCenterOf(ayak);
				if (Sis.duvarEngeli(l, v.add(0, 1.2, 0), oyuncuGovde)) continue;
				// koridora doğru olanı yeğle (minyon koridordan taşmasın)
				double puan = r + v.subtract(Vec3.atBottomCenterOf(ic)).normalize().dot(koridorYonu) * -2;
				if (puan < enPuan) {
					enPuan = puan;
					en = v;
				}
			}
			if (en != null) return en;
		}
		return null;
	}

	/** Koridor çizgisine en yakın noktaya doğru birim vektör (yatay). */
	private static Vec3 koridorYonu(MinecraftServer s, String koridor, Vec3 p) {
		List<Vec3> yol = VadiNoktalari.get(s).koridor(koridor);
		Vec3 en = p;
		double enD = Double.MAX_VALUE;
		for (int i = 0; i + 1 < yol.size(); i++) {
			Vec3 a = yol.get(i), b = yol.get(i + 1);
			double dx = b.x - a.x, dz = b.z - a.z, uz = dx * dx + dz * dz;
			double u = uz < 1.0E-6 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.z - a.z) * dz) / uz));
			Vec3 q = new Vec3(a.x + dx * u, p.y, a.z + dz * u);
			double d = q.distanceTo(p);
			if (d < enD) {
				enD = d;
				en = q;
			}
		}
		Vec3 v = en.subtract(p);
		return v.lengthSqr() < 1.0E-6 ? Vec3.ZERO : v.normalize();
	}

	private void tpOyuncu(Vec3 v, float yaw) {
		sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.2f %.2f %.2f %.1f 10", v.x, v.y, v.z, yaw));
	}

	/** Minyonu yerinde tut, oyuncuyu doldur; {@code sure} tick boyunca minyon oyuncuyu hedef aldı mı, oyuncu gizli miydi. */
	private boolean[] izle(int minyonId, Vec3 yer, int sure) {
		boolean hedefledi = false, hepGizli = true;
		for (int t = 0; t < sure; t += 2) {
			c.waitTicks(2);
			boolean[] r = sv.computeOnServer(s -> {
				ServerPlayer p = oyuncu(s);
				p.setHealth(p.getMaxHealth());
				Minyon m = (Minyon) VadiBoyutu.seviye(s).getEntity(minyonId);
				if (m == null) return new boolean[] {false, true};
				m.teleportTo(yer.x, yer.y, yer.z);
				m.setDeltaMovement(Vec3.ZERO);
				return new boolean[] {m.hedef() == p, Sis.gizliMi(Takimlar.KIRMIZI, p)};
			});
			// İlk sis hesabı (5 tick'te bir) gelene kadar sayma: o arada oyuncu henüz gizli değil, minyonun hedef bakışı da
			// İ8'den beri kimliğe göre kaydırılmış tick'te (bir sonraki bakışta gizli hedef bırakılır)
			if (t >= 6) {
				hedefledi |= r[0];
				hepGizli &= r[1];
			}
		}
		return new boolean[] {hedefledi, hepGizli};
	}

	private void calilar() {
		sv.runOnServer(s -> oyuncu(s).setGameMode(GameType.ADVENTURE));
		sv.runCommand("effect give @p minecraft:resistance 600 4 true");
		double tasma = LolVeri.blok(LolVeri.minyonlar().get("tasma").getAsDouble());
		List<Kume> hepsi = sv.computeOnServer(SahaBildirimTest::kumeler);
		yaz("çalı kümesi: " + hepsi.size() + ", minyon taşma mesafesi " + String.format(Locale.ROOT, "%.1f", tasma) + " blok");
		int denenen = 0, gorulen = 0, hedeflenen = 0, denetimHata = 0, yersiz = 0;
		Kume ustKirmizi = null;
		double ustKirmiziUzak = Double.MAX_VALUE;
		for (Kume k : hepsi) {
			if (k.koridorUzak() > tasma - 2) continue;
			Vec3 ic = Vec3.atBottomCenterOf(k.ic());
			Vec3 yon = sv.computeOnServer(s -> koridorYonu(s, k.koridor(), ic));
			Vec3 my = sv.computeOnServer(s -> minyonYeri(VadiBoyutu.seviye(s), k.ic(), yon));
			String ad = String.format(Locale.ROOT, "çalı %s (%d,%d,%d) %d blok, %s koridoruna %.1f", Long.toHexString(k.id()), k.ic().getX(),
					k.ic().getY(), k.ic().getZ(), k.boy(), k.koridor(), k.koridorUzak());
			if (my == null) {
				yaz(ad + ": minyon yeri yok (duvar/yükseklik), atlandı");
				yersiz++;
				continue;
			}
			denenen++;
			double kuleUzak = Math.hypot(ic.x - 204.5, ic.z - 15.5); // kırmızı üst dış kule
			if (k.koridor().equals("ust") && kuleUzak < ustKirmiziUzak) {
				ustKirmiziUzak = kuleUzak;
				ustKirmizi = k;
			}
			tpOyuncu(ic, 0);
			int id = sv.computeOnServer(s -> {
				Minyon m = Minyonlar.dogur(s, Takimlar.KIRMIZI, k.koridor(), Minyon.Tur.YAKIN, 600);
				m.teleportTo(my.x, my.y, my.z);
				return m.getId();
			});
			boolean[] icinde = izle(id, my, 24);
			// Denetim: aynı minyonun 2 blok yanında, çalının dışında (görünür) oyuncu hedef alınır
			Vec3 disari0 = my.add(yon.scale(2));
			boolean disariCali = sv.computeOnServer(s -> {
				ServerLevel l = VadiBoyutu.seviye(s);
				BlockPos b = BlockPos.containing(disari0);
				return cali(l, b) || cali(l, b.above());
			});
			Vec3 disari = disariCali ? my.add(1.2, 0, 0) : disari0;
			tpOyuncu(disari, 0);
			boolean[] dista = izle(id, my, 16);
			sv.runOnServer(s -> {
				var e = VadiBoyutu.seviye(s).getEntity(id);
				if (e != null) e.discard();
			});
			yaz(String.format(Locale.ROOT, "%s: içerde gizli=%s minyon hedefledi=%s | dışarıda hedefledi=%s", ad, icinde[1], icinde[0], dista[0]));
			if (!icinde[1]) gorulen++;
			if (icinde[0]) hedeflenen++;
			if (!dista[0]) denetimHata++;
		}
		kontrol("koridor yanındaki çalılarda denenen", denenen + " (yer bulunamayan " + yersiz + ")", denenen >= 8);
		kontrol("çalıdaki mavi oyuncu kırmızıya hep gizli (Cali tanımı çalıyı kapsıyor)", gorulen + " çalıda görüldü", gorulen == 0);
		kontrol("kırmızı minyon çalıdaki oyuncuyu hiç hedef almadı", hedeflenen + " çalıda hedefledi", hedeflenen == 0);
		kontrol("denetim: çalı dışındaki oyuncuyu minyon hedef aldı", denetimHata + " çalıda almadı", denetimHata == 0);

		// Kullanıcının çalısı: üst koridorda kırmızı dış kuleye en yakın çalı — görüntü
		if (ustKirmizi != null) {
			Kume k = ustKirmizi;
			Vec3 ic = Vec3.atBottomCenterOf(k.ic());
			Vec3 yon = sv.computeOnServer(s -> koridorYonu(s, k.koridor(), ic));
			Vec3 my = sv.computeOnServer(s -> minyonYeri(VadiBoyutu.seviye(s), k.ic(), yon));
			yaz(String.format(Locale.ROOT, "üst koridor kırmızı tarafı çalısı: (%d,%d,%d), kırmızı dış kuleye %.1f blok", k.ic().getX(), k.ic().getY(),
					k.ic().getZ(), ustKirmiziUzak));
			if (my != null) {
				float yaw = (float) Math.toDegrees(Math.atan2(-(my.x - ic.x), my.z - ic.z));
				tpOyuncu(ic, yaw);
				int id = sv.computeOnServer(s -> {
					Minyon m = Minyonlar.dogur(s, Takimlar.KIRMIZI, k.koridor(), Minyon.Tur.YAKIN, 600);
					m.teleportTo(my.x, my.y, my.z);
					return m.getId();
				});
				boolean[] r = izle(id, my, 20);
				kontrol("kullanıcının çalısı: oyuncu gizli, minyon hedeflemedi", "gizli=" + r[1] + " hedef=" + r[0], r[1] && !r[0]);
				c.takeScreenshot("saha-cali-ust-kirmizi");
				sv.runOnServer(s -> {
					var e = VadiBoyutu.seviye(s).getEntity(id);
					if (e != null) e.discard();
				});
			}
		}
		sv.runCommand("effect clear @p");
	}
}
