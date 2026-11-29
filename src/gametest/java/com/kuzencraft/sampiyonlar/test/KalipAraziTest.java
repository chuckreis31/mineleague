package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.kalip.KalipModu;
import com.kuzencraft.sampiyonlar.client.kalip.KalipOlcumu;
import com.kuzencraft.sampiyonlar.network.KalipAcPayload;
import com.mojang.datafixers.util.Pair;
import java.util.Locale;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Vadi yerleştirme kalıbı, üretilmiş normal dünyada (Ar-Ge 13 §3): düz arazi (ova), dağ ve deniz kıyısı bulunur; her birinde
 * kalıp yukarıdan bakılarak araziye oturtulur, dondurulur, yandan ekran görüntüsü alınır ("kalip-arazi-*"). Ölçümler: kıyıda su
 * uyarısı, dağda kaldırılacak blok ovadakinden çok, varsayılan zemin araziye yakın (ortanca).
 */
@Katman(Katman.ORTA)
public class KalipAraziTest extends TestTabani {
	private TestSingleplayerContext d;

	public KalipAraziTest() {
		bicim = "%.0f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(u -> u.setSeed("mineleague-kalip")).create()) {
			d = dunya;
			dunyaHazirla(dunya);
			s.runCommand("gamemode creative @a");
			int eskiMesafe = c.computeOnClient(mc -> mc.options.renderDistance().get());
			c.runOnClient(mc -> mc.options.renderDistance().set(10));
			satir("görüş mesafesi: " + c.computeOnClient(mc -> mc.options.getEffectiveRenderDistance()) + " parça");
			long[] ova = yer("ova", h -> h.is(Biomes.PLAINS));
			long[] dag = yer("dag", h -> h.is(Biomes.JAGGED_PEAKS) || h.is(Biomes.STONY_PEAKS) || h.is(Biomes.FROZEN_PEAKS));
			long[] kiyi = yer("kiyi", h -> h.is(BiomeTags.IS_BEACH));
			if (ova != null && dag != null) {
				kontrol("dağda kaldırılacak > ovada", dag[0] - ova[0], dag[0] > ova[0]);
			}
			if (kiyi != null) kontrol("kıyıda su oranı (%)", kiyi[1], kiyi[1] >= 3);
			kontrol("üç arazi de bulundu", (ova != null ? 1 : 0) + (dag != null ? 1 : 0) + (kiyi != null ? 1 : 0),
					ova != null && dag != null && kiyi != null);
			c.runOnClient(mc -> mc.options.renderDistance().set(eskiMesafe));
		}
		bitir("Kalıp arazi");
	}

	/**
	 * Biyomu bulur, kalıbı oraya oturtur, görüntü alır.
	 * @return {kaldırılacak, su yüzdesi}; bulunamadıysa null
	 */
	private long[] yer(String ad, Predicate<Holder<Biome>> biyom) {
		BlockPos p = s.computeOnServer(sv -> {
			Pair<BlockPos, Holder<Biome>> r = sv.overworld().findClosestBiome3d(biyom, BlockPos.ZERO.atY(64), 6400, 32, 64);
			return r == null ? null : r.getFirst();
		});
		if (p == null) {
			satir(ad + ": biyom bulunamadı");
			return null;
		}
		satir(ad + ": " + p.toShortString());
		// Yukarıdan dik bakış: kalıp tam biyomun üstüne oturur
		ucur(p.getX() + 0.5, 260, p.getZ() + 0.5, 0, 90);
		c.waitTicks(20);
		parcalariBekle(300);
		s.runOnServer(sv -> ServerPlayNetworking.send(oyuncu(sv), new KalipAcPayload(true)));
		for (int i = 0; i < 20 && !c.computeOnClient(mc -> KalipModu.gorunur()); i++) c.waitTick();
		// Ölçüm parçalar yüklendikçe (40 tick'te bir) yenilenir: alanın çoğu yüklenene kadar bekle
		int t = 0, durgun = 0;
		double onceki = 2;
		for (; t < 400; t += 10) {
			c.waitTicks(10);
			double yuksuz = c.computeOnClient(mc -> KalipModu.olcum() == null ? 1.0 : KalipModu.olcum().yukluDegilOrani());
			durgun = yuksuz < onceki - 0.005 ? 0 : durgun + 1;
			onceki = Math.min(onceki, yuksuz);
			if (t >= 40 && (yuksuz < 0.15 || durgun >= 8)) break; // görüş mesafesi bütün alanı kapsamayabilir
		}
		satir(ad + ": parçaların yüklenmesi " + t + " tick");
		c.getInput().pressKey(KalipModu.DONDUR_TUSU);
		c.waitTicks(3);
		BoundingBox a = c.computeOnClient(mc -> KalipModu.alan());
		int zemin = c.computeOnClient(mc -> KalipModu.zemin());
		String hud = c.computeOnClient(mc -> KalipModu.hudMetni());
		satir(ad + " HUD:\n" + hud);
		KalipOlcumu o = c.computeOnClient(mc -> KalipModu.olcum());
		long kaldir = o == null ? 0 : o.kaldirilacak(zemin);
		long su = o == null ? 0 : Math.round(o.suOrani() * 100);
		satir(String.format(Locale.ROOT, "%s: zemin %d, kaldırılacak %d, doldurulacak %d, su %%%d, yüklü değil %%%d", ad, zemin, kaldir,
				o == null ? 0 : o.doldurulacak(zemin), su, o == null ? 100 : Math.round(o.yukluDegilOrani() * 100)));
		int yerY = s.computeOnServer(sv -> sv.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()));
		kontrol(ad + ": zemin araziye yakın (fark)", Math.abs(zemin - yerY), Math.abs(zemin - yerY) <= 40);
		// Yandan bakış: alanın güneybatı köşesinin dışından merkeze
		double ox = (a.minX() + a.maxX() + 1) / 2.0, oz = (a.minZ() + a.maxZ() + 1) / 2.0;
		kameraBak(ox - 75, zemin + 55, oz + 75, ox, zemin, oz);
		c.takeScreenshot("kalip-arazi-" + ad);
		kameraBak(a.minX() - 14, zemin + 14, a.minZ() - 18, a.minX() + 12, zemin, a.minZ() + 12);
		c.takeScreenshot("kalip-arazi-" + ad + "-kose");
		s.runOnServer(sv -> ServerPlayNetworking.send(oyuncu(sv), new KalipAcPayload(false)));
		c.waitTicks(3);
		return new long[] {kaldir, su};
	}

	/**
	 * Kameranın çevresindeki parçalar gelip çizilene kadar bekler (en çok {@code sinir} tick). Fabric'in
	 * {@code waitForChunksRender}'ı görüş mesafesi değişince bitmiyordu.
	 */
	private void parcalariBekle(int sinir) {
		int r = 6, t = 0;
		for (; t < sinir; t += 5) {
			boolean hazir = c.computeOnClient(mc -> {
				int cx = mc.player.chunkPosition().x(), cz = mc.player.chunkPosition().z();
				for (int a = -r; a <= r; a++) {
					for (int b = -r; b <= r; b++) if (!mc.level.getChunkSource().hasChunk(cx + a, cz + b)) return false;
				}
				return mc.levelRenderer.hasRenderedAllSections();
			});
			if (hazir && t >= 20) break;
			c.waitTicks(5);
		}
		c.waitTicks(10);
	}

	private void ucur(double x, double y, double z, float yaw, float pitch) {
		s.runOnServer(sv -> {
			var p = oyuncu(sv);
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		s.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		c.waitTicks(4);
	}

	private void kameraBak(double x, double y, double z, double hx, double hy, double hz) {
		double dx = hx - x, dy = hy - y, dz = hz - z;
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
		ucur(x, y, z, yaw, pitch);
		c.waitTicks(20);
		parcalariBekle(300);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
	}
}
