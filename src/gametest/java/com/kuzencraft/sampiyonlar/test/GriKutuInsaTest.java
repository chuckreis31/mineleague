package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Gri kutu kurulumu (Ar-Ge 21 Adım 2; Ironvale deposundan kopyalandı 06.12.2026, kaynak commit e475f341; Ar-Ge 26 ARAM):
 * {@code araclar/gri_kutu.py}'nin sütun dosyasını ({@code sutunlar.bin}, GKV1) yeni bir test dünyasının Vadi boyutuna (boş, düz)
 * blok blok kurar, dünyayı kaydeder ve Vadi boyutunun bölge dosyalarını {@code -PgriKutuCikti} klasörüne
 * ({@code haritalar/aram/region}) kopyalar; paket sonra {@code araclar/harita_paketle.py --harita=aram}.
 * Böylece paketteki parçalar 26.3'ün kendi kaydettiği hâldedir (blok durumları, ışık, yükseklik haritaları oyunun).
 * <p>
 * Ayrıca kuşbakışı tarama ({@code harita-tarama.png/.tsv}, minimap dokusu için) ve göz hizasından ekran görüntüleri
 * ({@code grikutu-*}; bakış noktaları sütun klasöründeki {@code harita.json}'dan). Yalnız {@code -PgriKutu=build/gri_kutu/aram_sr}.
 */
@Katman(Katman.ELLE)
public class GriKutuInsaTest extends TestTabani {
	public GriKutuInsaTest() {
		super("GRI-KUTU");
	}

	private record Sutunlar(BlockState[] palet, int x0, int z0, int w, int h, byte[] govde) {}

	@Override
	public void runTest(ClientGameTestContext context) {
		String kaynak = System.getProperty("sampiyonlar.griKutu");
		if (kaynak == null) throw TestAtlandi.mod("yalnız -PgriKutu ile");
		Path klasor = Path.of(kaynak);
		Path cikti = Path.of(System.getProperty("sampiyonlar.griKutuCikti", "haritalar/aram"));
		JsonObject tanim;
		byte[] ham;
		try {
			ham = Files.readAllBytes(klasor.resolve("sutunlar.bin"));
			tanim = JsonParser.parseString(Files.readString(klasor.resolve("harita.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		Path bolge;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			var sv = dunya.getServer();
			Sutunlar s = sv.computeOnServer(srv -> oku(srv, ham));
			satir("sütunlar: " + s.w + "x" + s.h + " (" + s.x0 + "," + s.z0 + "), palet " + s.palet.length);
			long t0 = System.currentTimeMillis();
			// Parça sırası (x'e göre 16'lık şeritler): her şerit ayrı sunucu işi, istemci donmasın
			int[] ofs = ofsetler(s);
			long toplam = 0;
			for (int sx = 0; sx < s.w; sx += 16) {
				final int bas = sx;
				toplam += sv.computeOnServer(srv -> serit(VadiBoyutu.seviye(srv), s, ofs, bas, Math.min(s.w, bas + 16)));
				context.waitTicks(1);
			}
			satir(String.format(Locale.ROOT, "kuruldu: %d blok, %.1f sn", toplam, (System.currentTimeMillis() - t0) / 1000.0));
			context.waitTicks(40); // ışık güncellemeleri
			bolge = sv.computeOnServer(srv -> {
				srv.saveAllChunks(true, true, true);
				return DimensionType.getStorageFolder(VadiBoyutu.ANAHTAR, srv.getWorldPath(LevelResource.ROOT)).resolve("region");
			});
			satir("kaydedildi: " + bolge);
			// Kuşbakışı tarama: harita.json minimap sınırları (minimap.py bunu okur)
			var sinir = tanim.getAsJsonObject("minimap").getAsJsonArray("sinir");
			int mx0 = (int) sinir.get(0).getAsDouble(), mz0 = (int) sinir.get(1).getAsDouble(), mx1 = (int) sinir.get(2).getAsDouble(),
					mz1 = (int) sinir.get(3).getAsDouble();
			sv.runOnServer(srv -> HaritaTest.kusbakisi(VadiBoyutu.seviye(srv), mx0, mz0, mx1, mz1, 1, false));
			// Göz hizası: klasörde bakislar.txt varsa ("ad x y z yaw pitch", araclar/harita_sanat.py) onlar, yoksa harita.json'dan
			List<String[]> liste = sabitBakislar(klasor);
			if (liste == null) {
				liste = new ArrayList<>();
				int i = 0;
				for (String b : bakislar(tanim)) liste.add(new String[] {String.valueOf(i++), b});
			}
			int eskiMesafe = context.computeOnClient(mc -> mc.options.renderDistance().get());
			context.runOnClient(mc -> {
				mc.options.renderDistance().set(10);
				if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			});
			for (String[] b : liste) {
				sv.runCommand("gamemode spectator @p");
				sv.runCommand("execute in sampiyonlar:vadi run tp @p " + b[1]);
				context.waitTicks(15);
				// waitForChunksRender görüş mesafesi açıkken haritanın dışındaki boş parçalar yüzünden bitmiyor: sabit bekleme
				context.waitTicks(80);
				context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
				context.takeScreenshot("grikutu-" + b[0]);
			}
			context.runOnClient(mc -> {
				mc.options.renderDistance().set(eskiMesafe);
				if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			});
		}
		// Dünya kapandı (son kayıt yapıldı): bölge dosyalarını kopyala
		try {
			Path hedef = cikti.resolve("region");
			Files.createDirectories(hedef);
			try (var eski = Files.list(hedef)) {
				for (Path p : eski.toList()) if (p.getFileName().toString().endsWith(".mca")) Files.delete(p);
			}
			int n = 0;
			try (var l = Files.list(bolge)) {
				for (Path p : l.toList()) {
					if (!p.getFileName().toString().endsWith(".mca")) continue;
					Files.copy(p, hedef.resolve(p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
					n++;
				}
			}
			satir(n + " bölge dosyası -> " + hedef);
			kontrol("bölge dosyası kopyalandı", n, n > 0);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		bitir("Gri kutu kurulumu");
	}

	private static Sutunlar oku(MinecraftServer srv, byte[] ham) {
		try (DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(ham))) {
			byte[] imza = new byte[4];
			in.readFully(imza);
			if (!"GKV1".equals(new String(imza, StandardCharsets.US_ASCII))) throw new IOException("GKV1 değil");
			int n = in.readInt();
			BlockState[] palet = new BlockState[n];
			var bloklar = srv.overworld().holderLookup(Registries.BLOCK);
			for (int i = 0; i < n; i++) {
				String ad = in.readUTF();
				palet[i] = BlockStateParser.parseForBlock(bloklar, ad, false).blockState();
			}
			int x0 = in.readInt(), z0 = in.readInt(), w = in.readInt(), h = in.readInt();
			return new Sutunlar(palet, x0, z0, w, h, in.readAllBytes());
		} catch (IOException | com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new IllegalStateException("sutunlar.bin okunamadı", e);
		}
	}

	/** Her sütunun gövdedeki başlangıcı (x-major, sonra z). */
	private static int[] ofsetler(Sutunlar s) {
		int[] o = new int[s.w * s.h];
		int p = 0;
		for (int i = 0; i < o.length; i++) {
			o[i] = p;
			p += 1 + 4 * (s.govde[p] & 0xFF);
		}
		return o;
	}

	private static long serit(ServerLevel level, Sutunlar s, int[] ofs, int ix0, int ix1) {
		BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
		long n = 0;
		int bayrak = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
		for (int ix = ix0; ix < ix1; ix++) {
			for (int iz = 0; iz < s.h; iz++) {
				int x = s.x0 + ix, z = s.z0 + iz;
				int p = ofs[ix * s.h + iz];
				int k = s.govde[p++] & 0xFF;
				level.getChunk(x >> 4, z >> 4);
				for (int j = 0; j < k; j++) {
					int y0 = s.govde[p] & 0xFF, ln = s.govde[p + 1] & 0xFF;
					int b = ((s.govde[p + 2] & 0xFF) << 8) | (s.govde[p + 3] & 0xFF);
					p += 4;
					BlockState st = s.palet[b];
					for (int y = y0; y < y0 + ln; y++) {
						level.setBlock(bp.set(x, y, z), st, bayrak);
						n++;
					}
				}
			}
		}
		return n;
	}

	/** Klasördeki bakislar.txt ("ad x y z yaw pitch" satırları; harita sanatının sabit kameraları), yoksa null. */
	private static List<String[]> sabitBakislar(Path klasor) {
		Path p = klasor.resolve("bakislar.txt");
		if (!Files.exists(p)) return null;
		try {
			List<String[]> l = new ArrayList<>();
			for (String s : Files.readAllLines(p, StandardCharsets.UTF_8)) {
				s = s.strip();
				if (s.isEmpty() || s.startsWith("#")) continue;
				int bosluk = s.indexOf(' ');
				l.add(new String[] {s.substring(0, bosluk), s.substring(bosluk + 1)});
			}
			return l;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * Tek koridorlu harita (ARAM, Ar-Ge 26; çukur yok) için bakış noktaları (x y z yaw pitch): üsten koridora, dış kulenin
	 * arkasından, ortadan iki yana göz hizası, sağlık paketi, yüksekten iki üs.
	 */
	private static List<String> tekKoridorBakislari(JsonObject t) {
		List<String> l = new ArrayList<>();
		var us = t.getAsJsonObject("usler").getAsJsonObject("mavi");
		double ux = us.get("x").getAsDouble(), uy = us.get("y").getAsDouble(), uz = us.get("z").getAsDouble();
		var nx = t.getAsJsonObject("nexuslar").getAsJsonObject("mavi");
		double nexZ = nx.get("z").getAsDouble(), zemin = t.getAsJsonObject("cerceve").get("zemin").getAsDouble();
		double oy = zemin + 2.6; // koridorda göz hizası (ayakta durulan y + 1,6)
		l.add(String.format(Locale.ROOT, "%.1f %.1f %.1f 0 12", ux, uy + 3, uz)); // üsten koridora
		l.add(String.format(Locale.ROOT, "%.1f %.1f %.1f 0 6", ux, uy + 1.6, nexZ + 12)); // nexus kulelerinin önünden inhibitöre
		for (var e : t.getAsJsonArray("yapilar")) {
			var o = e.getAsJsonObject();
			if (!o.get("takim").getAsString().equals("mavi") || !o.get("tur").getAsString().equals("dis")) continue;
			double x = o.get("x").getAsDouble(), z = o.get("z").getAsDouble();
			l.add(String.format(Locale.ROOT, "%.1f %.1f %.1f 0 6", x + 4, oy, z - 10)); // dış kulenin arkasından ortaya
		}
		double ox = ux; // koridor ekseni (x)
		l.add(String.format(Locale.ROOT, "%.1f %.1f %.1f 0 4", ox, oy, -3.0)); // ortadan kırmızıya
		l.add(String.format(Locale.ROOT, "%.1f %.1f %.1f 180 4", ox, oy, 3.0)); // ortadan maviye
		for (var e : t.getAsJsonArray("yuvalar")) {
			var o = e.getAsJsonObject();
			if (!o.get("tur").getAsString().equals("saglikPaketi") || !o.get("takim").getAsString().equals("mavi")) continue;
			l.add(String.format(Locale.ROOT, "%.1f %.1f %.1f -90 25", o.get("x").getAsDouble() + 8, oy + 3, o.get("z").getAsDouble()));
			break;
		}
		l.add(String.format(Locale.ROOT, "%.1f 60 %.1f 0 35", ox, uz - 30)); // mavi üssün arkasından yüksekten
		l.add(String.format(Locale.ROOT, "%.1f 75 %.1f 90 50", ox + 70, 0.0)); // yandan, bütün koridor
		return l;
	}

	/** Bakış noktaları (x y z yaw pitch): üs, dış kule, nehir/çukurlar, kamp, geçit. Çukursuz haritada {@link #tekKoridorBakislari}. */
	private static List<String> bakislar(JsonObject t) {
		if (!t.has("cukurlar")) return tekKoridorBakislari(t);
		List<String> l = new ArrayList<>();
		var us = t.getAsJsonObject("usler").getAsJsonObject("mavi");
		double ux = us.get("x").getAsDouble(), uy = us.get("y").getAsDouble(), uz = us.get("z").getAsDouble();
		l.add(String.format(Locale.ROOT, "%.1f %.1f %.1f 0 12", ux, uy + 3, uz)); // üsten haritaya
		for (var e : t.getAsJsonArray("yapilar")) {
			var o = e.getAsJsonObject();
			if (!o.get("takim").getAsString().equals("mavi") || !o.get("tur").getAsString().equals("dis")) continue;
			double x = o.get("x").getAsDouble(), z = o.get("z").getAsDouble();
			l.add(String.format(Locale.ROOT, "%.1f 13.6 %.1f %d 8", x - 6, z - 10, 30)); // kulenin arkasından koridor
		}
		var c = t.getAsJsonObject("cukurlar");
		var kolos = c.getAsJsonObject("baron");
		var ejder = c.getAsJsonObject("ejder");
		l.add(String.format(Locale.ROOT, "%.1f 15 %.1f -90 20", kolos.get("x").getAsDouble() - 22, 0.0));
		l.add(String.format(Locale.ROOT, "%.1f 12 %.1f -90 10", 30.0, 0.0)); // nehir boyunca kuzeye (+x, Kolos)
		l.add(String.format(Locale.ROOT, "%.1f 12 %.1f 90 10", -20.0, 0.0)); // güneye (-x, ejderha)
		l.add(String.format(Locale.ROOT, "%.1f 16 %.1f 180 25", ejder.get("x").getAsDouble(), 16.0));
		var kamp = t.getAsJsonArray("kamplar").get(2).getAsJsonObject(); // mavi bekçi
		l.add(String.format(Locale.ROOT, "%.1f %.1f %.1f -45 30", kamp.get("x").getAsDouble() - 4, kamp.get("y").getAsDouble() + 3,
				kamp.get("z").getAsDouble() - 4));
		// Mavi geçit: nexustan geçide doğru, geçidin 5 blok gerisinden
		var g = t.getAsJsonArray("gecitler").get(0).getAsJsonObject();
		var gmin = g.getAsJsonArray("min");
		var gmax = g.getAsJsonArray("max");
		double gx = (gmin.get(0).getAsDouble() + gmax.get(0).getAsDouble() + 1) / 2, gz = (gmin.get(2).getAsDouble() + gmax.get(2).getAsDouble() + 1) / 2;
		var nx = t.getAsJsonObject("nexuslar").getAsJsonObject("mavi");
		double dx = gx - nx.get("x").getAsDouble(), dz = gz - nx.get("z").getAsDouble(), d = Math.hypot(dx, dz);
		dx /= d;
		dz /= d;
		l.add(String.format(Locale.ROOT, "%.1f %.1f %.1f %.0f 12", gx - dx * 6, gmin.get(1).getAsDouble() + 1.6, gz - dz * 6,
				Math.toDegrees(Math.atan2(-dx, dz))));
		l.add(String.format(Locale.ROOT, "%.1f 60 %.1f 0 30", 0.0, uz - 40)); // mavi üssün arkasından yüksekten
		l.add("-170 70 0 -90 32"); // ejderha tarafından kuzeye
		return l;
	}
}
