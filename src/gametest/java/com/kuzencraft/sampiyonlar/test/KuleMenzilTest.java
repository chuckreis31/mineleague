package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Hazır Vadi haritasında koridor kulelerinin menzili (14 Kasım 2026, "iç kuleler ormanın içine vuruyor"): her dış/iç kulenin
 * çemberindeki yürünebilir sütunlar koridor (koridor çizgisine yakın) / koridor dışı diye ayrılır ve kulenin oraya duvar
 * ışını açık mı ({@link Kule#duvarYok}) sayılır. Koridordaki noktaların hepsine yakın vurmalı, koridor dışındakilerin çoğuna
 * vurmamalı. Kuşbakışı: build/run/clientGameTest/kule-menzil.png (yeşil = vurur, kırmızı = duvar arkası, sarı = koridor çizgisi).
 */
@Katman(Katman.GECE)
public class KuleMenzilTest extends TestTabani {
	public KuleMenzilTest() {
		super("KULE-MENZIL");
	}

	/** Kuşbakışı resmin alanı: setin harita çerçevesi (SR: -56..232). */
	private static final net.minecraft.world.level.levelgen.structure.BoundingBox CERCEVE = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().cerceve();
	private static final int X0 = CERCEVE.minX(), Z0 = CERCEVE.minZ(), X1 = CERCEVE.maxX() + 1, Z1 = CERCEVE.maxZ() + 1, OLCEK = 3;
	/** Koridor çizgisine bu kadar yakın sütun "koridor" sayılır (koridor yarı genişliği). */
	private static final double KORIDOR = 4.5;

	private static void yaz(String s) {
		System.out.println("[KULE-MENZIL] " + s);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null || System.getProperty("sampiyonlar.vadiUret") != null) return;
		TumTestler.haritaGerekli();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			var sv = dunya.getServer();
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 60) {
				context.waitTicks(10);
				bekle += 10;
			}
			sv.runOnServer(s -> {
				VadiNoktalari.unut();
				var p = s.getPlayerList().getPlayers().getFirst();
				com.kuzencraft.sampiyonlar.champion.Takimlar.katil(p, "mavi");
				yaz("mac baslat: " + Mac.baslat(s));
				com.kuzencraft.sampiyonlar.network.ModNetworking.sec(p, "kasif");
			});
			context.waitTicks(80);
			context.runOnClient(mc -> mc.gui.setScreen(null));
			String sonuc = sv.computeOnServer(s -> olc(VadiBoyutu.seviye(s), VadiNoktalari.get(s)));
			for (String satir : sonuc.split("\n")) yaz(satir);
			// İstemcideki menzil şekli: kırmızı kulelerin tepesinden aşağı bakış ve orta dış kulenin yanından
			// Yaratıcı mod: kule hedef almaz (izleyici modu maçta kalmıyor, oyuncu kuleye ölüyordu); uçarak havada dur
			String[] bakis = {kuleUstu("kirmizi", "orta", "ic"), kuleUstu("kirmizi", "alt", "ic"), kuleUstu("kirmizi", "ust", "dis"),
					String.format(Locale.ROOT, "%.1f 14 %.1f -45 15", TestHaritasi.merkezX() + 4.5, TestHaritasi.merkezZ() + 13.5)};
			for (int i = 0; i < bakis.length; i++) {
				sv.runCommand("gamemode creative @p");
				sv.runOnServer(s -> {
					var p = s.getPlayerList().getPlayers().getFirst();
					p.getAbilities().flying = true;
					p.onUpdateAbilities();
				});
				sv.runCommand("execute in sampiyonlar:vadi run tp @p " + bakis[i]);
				context.waitTicks(40);
				dunya.getConnection().waitForChunksRender();
				context.waitTicks(5);
				context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				context.takeScreenshot("kule-menzil-sekil-" + i);
			}
			yapiGorselleri(context, dunya, sv);
			sv.runOnServer(s -> {
				Mac.iptal(s);
				com.kuzencraft.sampiyonlar.champion.Takimlar.katil(s.getPlayerList().getPlayers().getFirst(), null);
			});
			context.waitTicks(10);
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Kule menzil olcumu basarisiz: " + hatalar);
	}

	/** Haritanın kulesinin tepesinden aşağı bakış ("x 36 z 0 90"; SR kırmızı orta iç: "134.5 36 110.5 0 90"). */
	private static String kuleUstu(String takim, String koridor, String tur) {
		for (var y : com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().yapilar()) {
			if (takim.equals(y.takim) && koridor.equals(y.koridor) && tur.equals(y.tur)) return String.format(Locale.ROOT, "%.1f 36 %.1f 0 90", y.x, y.z);
		}
		return TestHaritasi.merkez(36) + " 0 90";
	}

	/** Kırmızı takımın her türden bir yapısı (inhibitör dahil); yıkım ve çember görüntüleri için. */
	private static final String[] TURLER = {"dis", "ic", "inhibKule", "nexusKule", "inhibitor"};

	private static VadiYapisi yapi(String tur) {
		for (VadiYapisi y : Yapilar.hepsi()) if (y.isAlive() && y.takim().equals("kirmizi") && y.tur().id.equals(tur)) return y;
		return null;
	}

	/** Konuma yatayda en yakın yapı (yıkılmış olanlar dahil). */
	private static VadiYapisi enYakin(BlockPos p) {
		VadiYapisi en = null;
		double ed = Double.MAX_VALUE;
		for (VadiYapisi y : Yapilar.hepsi()) {
			double dx = p.getX() + 0.5 - y.getX(), dz = p.getZ() + 0.5 - y.getZ(), d = dx * dx + dz * dz;
			if (d < ed) {
				ed = d;
				en = y;
			}
		}
		return en;
	}

	/** Yapının çevresindeki (yatay 10, zeminden -2..+30) afişler; {@code dahil}: yıkıma giren konumlar. */
	private static int[] afisSay(ServerLevel level, VadiYapisi y, java.util.Set<BlockPos> dahil, StringBuilder disarida) {
		int ic = 0, dis = 0;
		int bx = (int) Math.floor(y.getX()), by = (int) Math.floor(y.getY()), bz = (int) Math.floor(y.getZ());
		for (BlockPos p : BlockPos.betweenClosed(bx - 10, by - 2, bz - 10, bx + 10, by + 30, bz + 10)) {
			var st = level.getBlockState(p);
			if (!(st.getBlock() instanceof net.minecraft.world.level.block.AbstractBannerBlock)) continue;
			if (enYakin(p) != y) continue; // komşu yapının (öbür nexus kulesi, inhibitör) afişi
			if (dahil.contains(p)) ic++;
			else {
				dis++;
				if (disarida != null) {
					disarida.append(' ').append(p.toShortString()).append('[');
					for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
						BlockPos q = p.relative(d);
						disarida.append(d.getName().charAt(0)).append('=')
								.append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(q).getBlock()).getPath())
								.append(dahil.contains(q) ? "*" : "").append(' ');
					}
					disarida.append(']');
				}
			}
		}
		return new int[] {ic, dis};
	}

	/**
	 * 15 Kasım 2026 (kullanıcı): yıkılan kulenin bayrakları havada kalıyordu; inhibitör ve nexus kulelerinin menzil
	 * çemberleri eski, bulanık dokuyla çiziliyordu. Her türün çemberi (keskin çizgi yolu) ve yıkımı ölçülüp görüntülenir.
	 */
	private void yapiGorselleri(ClientGameTestContext context, TestSingleplayerContext dunya,
			net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext sv) {
		// 1) Yıkıma girecek bloklar: kulenin çevresindeki bütün afişler dahil mi; renkli bloklar hangileri
		String olcum = sv.computeOnServer(s -> {
			ServerLevel level = VadiBoyutu.seviye(s);
			StringBuilder sb = new StringBuilder();
			for (VadiYapisi y : Yapilar.hepsi()) {
				var dahil = new java.util.HashSet<>(com.kuzencraft.sampiyonlar.mac.YapiYikimi.yapiBloklari(y));
				StringBuilder dis = new StringBuilder();
				int[] a = afisSay(level, y, dahil, dis);
				java.util.Map<String, Integer> tur = new java.util.TreeMap<>();
				for (BlockPos p : dahil) {
					String ad = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).getPath();
					if (ad.contains("banner") || ad.contains("wool") || ad.contains("concrete") || ad.contains("terracotta") || ad.contains("fence")) tur.merge(ad, 1, Integer::sum);
				}
				sb.append(String.format(Locale.ROOT, "%s %s %s (%.1f,%.1f,%.1f): %d blok, afis dahil %d / disarida %d%s; renkli: %s%n", y.takim(), y.koridor, y.tur().id,
						y.getX(), y.getY(), y.getZ(), dahil.size(), a[0], a[1], dis, tur));
			}
			return sb.toString();
		});
		int disarida = 0, toplamAfis = 0;
		java.util.regex.Pattern desen = java.util.regex.Pattern.compile("afis dahil (\\d+) / disarida (\\d+)");
		for (String satir : olcum.split("\n")) {
			yaz(satir);
			var m = desen.matcher(satir);
			if (m.find()) {
				toplamAfis += Integer.parseInt(m.group(1));
				disarida += Integer.parseInt(m.group(2));
			}
		}
		boolean kaide = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().yapiBloklari();
		if (kaide) kontrol("yapilarin cevresindeki afislerin hepsi yikima dahil (dahil " + toplamAfis + ")", disarida, disarida == 0 && toplamAfis > 0);
		else yaz("haritada kule kaidesi yok (gri kutu): afis/yikim denetimleri atlandi");

		// 2) Menzil çemberleri: inhibitör ve nexus kulesi (düşman = kırmızı) yanından, aynı keskin yoldan
		for (String tur : new String[] {"inhibKule", "nexusKule", "dis"}) {
			double[] k = sv.computeOnServer(s -> {
				VadiYapisi y = yapi(tur);
				return new double[] {y.getX(), y.getY(), y.getZ(), ((Kule) y).menzil()};
			});
			// Haritanın ortasına (SR ≈ 88, 70) doğru, menzilin biraz içinde, yukarıdan kuleye bak
			double ox = TestHaritasi.merkezX() - k[0], oz = TestHaritasi.merkezZ() - k[2], l = Math.hypot(ox, oz);
			double d = k[3] - 3, px = k[0] + ox / l * d, pz = k[2] + oz / l * d;
			sv.runCommand("gamemode creative @p");
			sv.runOnServer(s -> {
				var p = s.getPlayerList().getPlayers().getFirst();
				p.getAbilities().flying = true;
				p.onUpdateAbilities();
			});
			sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.1f %.1f %.1f facing %.1f %.1f %.1f",
					px, k[1] + 9, pz, k[0], k[1], k[2]));
			context.waitTicks(40);
			dunya.getConnection().waitForChunksRender();
			int once = context.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.efekt.KuleGorseli.CEMBER_CIZIMI);
			context.waitTicks(5);
			int sonra = context.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.efekt.KuleGorseli.CEMBER_CIZIMI);
			kontrol(tur + " cemberi keskin cizgi yolundan ciziliyor", sonra - once, sonra > once);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("kule-cember-" + tur);
		}

		if (!kaide) return;
		// 3) Her türden bir kırmızı yapıyı yık: bayraklar dahil hepsi silinir
		double[] dk = sv.computeOnServer(s -> {
			VadiYapisi y = yapi("dis");
			return new double[] {y.getX(), y.getY(), y.getZ()};
		});
		double ox = TestHaritasi.merkezX() - dk[0], oz = TestHaritasi.merkezZ() - dk[2], l = Math.hypot(ox, oz);
		sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.1f %.1f %.1f facing %.1f %.1f %.1f",
				dk[0] + ox / l * 16, dk[1] + 4, dk[2] + oz / l * 16, dk[0], dk[1] + 6, dk[2]));
		context.waitTicks(30);
		dunya.getConnection().waitForChunksRender();
		context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		context.takeScreenshot("kule-bayrak-once");
		java.util.Map<String, java.util.Set<BlockPos>> dahiller = sv.computeOnServer(s -> {
			java.util.Map<String, java.util.Set<BlockPos>> m = new java.util.HashMap<>();
			for (String tur : TURLER) {
				VadiYapisi y = yapi(tur);
				m.put(tur, new java.util.HashSet<>(com.kuzencraft.sampiyonlar.mac.YapiYikimi.yapiBloklari(y)));
				com.kuzencraft.sampiyonlar.mac.YapiYikimi.baslat(y);
			}
			return m;
		});
		context.waitTicks(100);
		dunya.getConnection().waitForChunksRender();
		context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		context.takeScreenshot("kule-bayrak-sonra");
		String kalan = sv.computeOnServer(s -> {
			ServerLevel level = VadiBoyutu.seviye(s);
			StringBuilder sb = new StringBuilder();
			for (String tur : TURLER) {
				VadiYapisi y = yapi(tur);
				int afis = afisSay(level, y, java.util.Set.of(), null)[1];
				int dolu = 0;
				for (BlockPos p : dahiller.get(tur)) if (p.getY() > y.getY() + 2 && !level.getBlockState(p).isAir()) dolu++;
				sb.append(tur).append(":afis=").append(afis).append(",ust=").append(dolu).append(' ');
			}
			return sb.toString().trim() + (com.kuzencraft.sampiyonlar.mac.YapiYikimi.hepsiBitti() ? " bitti" : " SURUYOR");
		});
		kontrol("yikimdan sonra bayrak/afis ve yapi ustu kalmadi", kalan,
				kalan.endsWith(" bitti") && !kalan.matches(".*afis=[1-9].*") && !kalan.matches(".*ust=[1-9].*"));

		// 4) Yıkıntılar geri yüklenir (maç sonu / yeniden doğma): afişler desenleriyle geri gelir
		String geri = sv.computeOnServer(s -> {
			com.kuzencraft.sampiyonlar.mac.YapiYikimi.hepsiniGeriYukle();
			ServerLevel level = VadiBoyutu.seviye(s);
			int afis = 0, desenli = 0, eksik = 0;
			for (String tur : TURLER) {
				for (BlockPos p : dahiller.get(tur)) {
					var st = level.getBlockState(p);
					if (st.isAir()) eksik++;
					if (st.getBlock() instanceof net.minecraft.world.level.block.AbstractBannerBlock) {
						afis++;
						if (level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.BannerBlockEntity b && !b.getPatterns().layers().isEmpty()) desenli++;
					}
				}
			}
			return afis + " afis, " + desenli + " desenli, " + eksik + " eksik";
		});
		kontrol("geri yukleme: yapi ve afisler yerinde (" + geri + ")", geri, geri.endsWith(" 0 eksik") && !geri.startsWith("0 afis"));
		context.waitTicks(10);
		dunya.getConnection().waitForChunksRender();
		context.takeScreenshot("kule-bayrak-geri");
	}

	private String olc(ServerLevel level, VadiNoktalari n) {
		List<List<Vec3>> koridorlar = new ArrayList<>();
		for (String ad : VadiNoktalari.KORIDOR_ADLARI) koridorlar.add(n.koridor(ad));
		int w = (X1 - X0), h = (Z1 - Z0);
		BufferedImage im = new BufferedImage(w * OLCEK, h * OLCEK, BufferedImage.TYPE_INT_RGB);
		int[] renk = new int[w * h];
		BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
		for (int i = 0; i < w; i++) {
			for (int j = 0; j < h; j++) {
				int x = X0 + i, z = Z0 + j;
				level.getChunk(x >> 4, z >> 4);
				int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
				var st = level.getBlockState(bp.set(x, y, z));
				int c = st.isAir() ? 0 : st.getMapColor(level, bp).col;
				renk[i * h + j] = ((c >> 16 & 255) * 3 / 5) << 16 | ((c >> 8 & 255) * 3 / 5) << 8 | (c & 255) * 3 / 5;
			}
		}
		StringBuilder sb = new StringBuilder();
		ArmorStand kukla = new ArmorStand(level, 0, 0, 0);
		int koridorToplam = 0, koridorVurur = 0, disToplam = 0, disVurur = 0, disVururOnce = 0;
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!(y instanceof Kule k) || y.tur() != VadiYapisi.Tur.DIS && y.tur() != VadiYapisi.Tur.IC) continue;
			double r = k.menzil();
			sb.append(genislik(level, k, n.koridor(k.koridor)));
			int kt = 0, kv = 0, dt = 0, dv = 0, dvo = 0;
			double enUzakKoridor = 0;
			for (int x = (int) Math.floor(k.getX() - r - 1); x <= k.getX() + r + 1; x++) {
				for (int z = (int) Math.floor(k.getZ() - r - 1); z <= k.getZ() + r + 1; z++) {
					double dx = x + 0.5 - k.getX(), dz = z + 0.5 - k.getZ();
					double d = Math.sqrt(dx * dx + dz * dz);
					if (d - 0.3 > r || d < VadiYapisi.Tur.DIS.genislik / 2 + 1) continue;
					int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
					if (Math.abs(gy - k.getY()) > 3) continue; // duvar tepesi / çukur
					if (!level.getBlockState(bp.set(x, gy, z)).getCollisionShape(level, bp).isEmpty()
							|| !level.getBlockState(bp.set(x, gy + 1, z)).getCollisionShape(level, bp).isEmpty()) continue;
					kukla.setPos(x + 0.5, gy, z + 0.5);
					boolean vurur = k.menzilde(kukla);
					boolean eskiden = d - 0.3 <= r; // eski düz daire, duvarsız
					double lol = Kule.lolMenzili();
					boolean koridor = koridorUzakligi(koridorlar, x + 0.5, z + 0.5) <= KORIDOR;
					if (koridor) {
						kt++;
						if (vurur) kv++;
						else sb.append(String.format(Locale.ROOT, "  koridorda vuramadigi: %d,%d,%d%n", x, gy, z));
						if (vurur) enUzakKoridor = Math.max(enUzakKoridor, d);
					} else {
						if (d - 0.3 > lol && koridorUzakligi(koridorlar, x + 0.5, z + 0.5) > 12) {
							// Koridor çizgisinden 12+ blok ve LoL menzilinin ötesi: eski düz daire hepsine vururdu; artık yalnız koridor
							// şeridinin (geniş koridorlarda çizgiden 12-15 blok uzağa kadar duvarlar arası) içindekilere
							dt++;
							if (eskiden) dvo++;
							if (vurur) dv++;
						}
					}
					int ix = x - X0, iz = z - Z0;
					if (ix >= 0 && ix < w && iz >= 0 && iz < h) {
						int c = renk[ix * h + iz];
						int rr = c >> 16 & 255, gg = c >> 8 & 255, bb = c & 255;
						renk[ix * h + iz] = vurur ? (rr / 2) << 16 | Math.min(255, gg / 2 + 120) << 8 | bb / 2
								: Math.min(255, rr / 2 + 130) << 16 | (gg / 2) << 8 | bb / 2;
					}
				}
			}
			koridorToplam += kt;
			koridorVurur += kv;
			disToplam += dt;
			disVurur += dv;
			disVururOnce += dvo;
			sb.append(String.format(Locale.ROOT, "%s %s %s (%.1f,%.1f,%.1f) menzil %.1f: koridor %d/%d vurur (en uzak %.1f), 750 otesi (cizgiden uzak) %d/%d vurur%n",
					k.takim(), k.koridor, y.tur().id, k.getX(), k.getY(), k.getZ(), r, kv, kt, enUzakKoridor, dv, dt));
		}
		for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) {
			int c = renk[i * h + j];
			for (int a = 0; a < OLCEK; a++) for (int b = 0; b < OLCEK; b++) im.setRGB(i * OLCEK + a, j * OLCEK + b, c);
		}
		for (List<Vec3> kor : koridorlar) {
			for (int t = 0; t + 1 < kor.size(); t++) {
				Vec3 a = kor.get(t), b = kor.get(t + 1);
				int adim = (int) (a.distanceTo(b) * OLCEK) + 1;
				for (int u = 0; u <= adim; u++) {
					double px = (a.x + (b.x - a.x) * u / adim - X0) * OLCEK, pz = (a.z + (b.z - a.z) * u / adim - Z0) * OLCEK;
					if (px >= 0 && px < w * OLCEK && pz >= 0 && pz < h * OLCEK) im.setRGB((int) px, (int) pz, 0xFFFF40);
				}
			}
		}
		try {
			javax.imageio.ImageIO.write(im, "png", new java.io.File("kule-menzil.png"));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		double koridorOran = koridorVurur / (double) Math.max(1, koridorToplam), disOran = disVurur / (double) Math.max(1, disToplam);
		kontrol(String.format(Locale.ROOT, "koridordaki sutunlarin %%97'sine vurur (%d/%d)", koridorVurur, koridorToplam), koridorOran, koridorOran >= 0.97);
		kontrol(String.format(Locale.ROOT, "750 otesi, koridor cizgisinden uzak vurdugu sutun: eskiden %d, simdi %d (yarisindan az; kalanlar genis koridorun kenari)", disVururOnce, disVurur),
				disOran, disVururOnce == 0 || disVurur < disVururOnce / 2); // 0: haritada LoL menzilini aşan kule yok (dar koridor)
		return sb.toString();
	}

	/**
	 * Kulenin önündeki koridor kesiti: kuleye en yakın koridor çizgisi noktası P, doğrultu D, normal N; P + sD noktalarından
	 * ±N yönünde duvara (MOTION_BLOCKING yüksekliği zeminden 2+ farklı) kadar yürünür. Kulenin normal üzerindeki kayması da.
	 */
	private static String genislik(ServerLevel level, Kule k, List<Vec3> kor) {
		double en = Double.MAX_VALUE;
		Vec3 p = null, d = null;
		for (int t = 0; t + 1 < kor.size(); t++) {
			Vec3 a = kor.get(t), b = kor.get(t + 1);
			double vx = b.x - a.x, vz = b.z - a.z, l2 = vx * vx + vz * vz;
			double u = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((k.getX() - a.x) * vx + (k.getZ() - a.z) * vz) / l2));
			Vec3 q = new Vec3(a.x + vx * u, 0, a.z + vz * u);
			double m = Math.hypot(q.x - k.getX(), q.z - k.getZ());
			if (m < en) {
				en = m;
				p = q;
				d = new Vec3(vx, 0, vz).normalize();
			}
		}
		Vec3 nn = new Vec3(-d.z, 0, d.x);
		double kayma = (k.getX() - p.x) * nn.x + (k.getZ() - p.z) * nn.z;
		StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "  kesit %s %s %s: P(%.1f,%.1f) aci %.1f derece, kule normalde %.1f; s:sol/sag =",
				k.takim(), k.koridor, k.tur().id, p.x, p.z, Math.toDegrees(Math.atan2(d.z, d.x)), kayma));
		int zemin = (int) Math.floor(k.getY());
		for (int s = -20; s <= 20; s += 4) {
			double[] w = new double[2];
			for (int yon = 0; yon < 2; yon++) {
				double sg = yon == 0 ? 1 : -1;
				double t = 0;
				for (; t < 30; t += 0.5) {
					int x = (int) Math.floor(p.x + d.x * s + nn.x * sg * t), z = (int) Math.floor(p.z + d.z * s + nn.z * sg * t);
					level.getChunk(x >> 4, z >> 4);
					int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
					if (Math.abs(h - zemin) >= 2) break;
				}
				w[yon] = t;
			}
			sb.append(String.format(Locale.ROOT, " %d:%.1f/%.1f", s, w[0], w[1]));
		}
		return sb.append('\n').toString();
	}

	private static double koridorUzakligi(List<List<Vec3>> koridorlar, double x, double z) {
		double en = Double.MAX_VALUE;
		for (List<Vec3> kor : koridorlar) {
			for (int t = 0; t + 1 < kor.size(); t++) {
				Vec3 a = kor.get(t), b = kor.get(t + 1);
				double vx = b.x - a.x, vz = b.z - a.z, l2 = vx * vx + vz * vz;
				double u = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - a.x) * vx + (z - a.z) * vz) / l2));
				double px = a.x + vx * u - x, pz = a.z + vz * u - z;
				en = Math.min(en, Math.sqrt(px * px + pz * pz));
			}
		}
		return en;
	}
}
