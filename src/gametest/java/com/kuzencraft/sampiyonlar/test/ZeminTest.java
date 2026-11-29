package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Hazır Vadi haritasında yer hedefli yeteneklerin nişan noktası ({@link Hedefleme#yereNisan}): haritanın her yerinden
 * (koridor, nehir camı, basamak, yarım blok, patika) yere nişan alınır; nokta yüzeyin içine gömülüyor mu, oradaki bir
 * hedefi alanın dikey payı (2,5 blok) kaçırıyor mu sayılır. Eski hesap (blok tabanlı, yan yüze çarpınca bloğun içine
 * düşen) de aynı noktalarda ölçülüp karşılaştırılır. "[ZEMIN] ..." satırları.
 */
@Katman(Katman.HIZLI)
public class ZeminTest extends TestTabani {

	private static void yaz(String s) {
		System.out.println("[ZEMIN] " + s);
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
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 90) {
				context.waitTicks(10);
				bekle += 10;
			}
			sv.runCommand("execute in sampiyonlar:vadi run tp @p 90 40 70");
			context.waitTicks(20);

			int[] say = sv.computeOnServer(s -> olc(VadiBoyutu.seviye(s), s.getPlayerList().getPlayers().getFirst()));
			yaz(String.format("ornek %d (gorus acik), eski gomulu %d, eski alan kacirdi %d | yeni gomulu %d, yeni alan kacirdi %d,"
					+ " yeni hedefe uzak (>1,5 blok) %d | eski noktayi Alan'a verince gomulu %d", say[0], say[1], say[2], say[3], say[4],
					say[5], say[6]));
			kontrol("ornek sayisi yeterli", say[0], say[0] > 500);
			kontrol("yeni: gomulu nokta yok", say[3], say[3] == 0);
			kontrol("yeni: alan hedefi kacirmiyor (eskiden " + say[2] + ")", say[4], say[4] == 0);
			kontrol("yeni: nokta nisan alinan yerde (1,5 blok icinde)", say[5], say[5] == 0);
			kontrol("Alan merkezi zemine oturuyor (eski nokta verilse bile)", say[6], say[6] == 0);
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Zemin testleri basarisiz: " + hatalar);
	}

	/**
	 * Harita üstünde ızgara: her hedef sütunun yüzeyine, 6 blok güneybatısındaki yüzeyde duran oyuncunun gözünden nişan.
	 * @return [örnek, eski gömülü, eski kaçırma, yeni gömülü, yeni kaçırma, yeni uzak, Alan'a verilen eski noktadan gömülü]
	 */
	private static int[] olc(ServerLevel level, ServerPlayer p) {
		int[] s = new int[7];
		Map<String, Integer> eskiBloklar = new HashMap<>();
		Vec3 eskiKonum = p.position();
		float eskiYaw = p.getYRot(), eskiPitch = p.getXRot();
		for (int x = -70; x <= 245; x += 5) {
			for (int z = -90; z <= 228; z += 5) {
				// Hedef: sütun içinde blok sınırına denk gelmeyen bir nokta
				Vec3 t0 = new Vec3(x + 0.37, 120, z + 0.61);
				Vec3 hedef = Hedefleme.zemin(level, t0, 0, 140);
				if (hedef == null) continue;
				for (int yon = 0; yon < 4; yon++) {
					double dx = yon == 0 ? -4.3 : yon == 1 ? 4.3 : yon == 2 ? -2.1 : 3.4;
					double dz = yon == 0 ? -4.1 : yon == 1 ? -3.2 : yon == 2 ? 5.2 : 3.9;
					Vec3 ayak = Hedefleme.zemin(level, new Vec3(hedef.x + dx, hedef.y + 3, hedef.z + dz), 0, 8);
					if (ayak == null) continue;
					Vec3 goz = ayak.add(0, p.getEyeHeight(), 0);
					// Hedef noktası gözden görünmüyorsa (arada tepe/duvar) atla
					BlockHitResult gorus = level.clip(new ClipContext(goz, hedef.add(0, 0.02, 0), ClipContext.Block.COLLIDER,
							ClipContext.Fluid.NONE, p));
					if (gorus.getType() != HitResult.Type.MISS && gorus.getLocation().distanceTo(hedef) > 0.3) continue;
					// Göz hizasının üstündeki yüzeye nişan (yukarı bakış) LoL'de yok; ışın yüzeyi sıyırıp geçer
					if (hedef.y > goz.y - 0.3) continue;
					// Yüzeyin hemen içine nişan: float yaw/pitch ışını kenardan sıyırtmasın
					Vec3 bak = hedef.add(0, -0.05, 0).subtract(goz);
					double yatay = Math.sqrt(bak.x * bak.x + bak.z * bak.z);
					p.setPos(ayak.x, ayak.y, ayak.z);
					p.setYRot((float) (Math.toDegrees(Math.atan2(-bak.x, bak.z))));
					p.setXRot((float) (-Math.toDegrees(Math.atan2(bak.y, yatay))));
					// Float yaw/pitch ışını hedeften önce yandaki köşeye (ağaç, basamak kenarı) çarptırabilir: örnek geçersiz
					BlockHitResult gercek = level.clip(new ClipContext(goz, goz.add(p.getLookAngle().scale(20)), ClipContext.Block.COLLIDER,
							ClipContext.Fluid.NONE, p));
					if (gercek.getType() == HitResult.Type.MISS || gercek.getLocation().distanceTo(hedef) > 0.5) continue;
					s[0]++;
					Vec3 eski = eskiYereNisan(p, 20);
					Vec3 yeni = Hedefleme.yereNisan(p, 20);
					if (eski != null && Hedefleme.icinde(level, eski.add(0, 0.01, 0))) {
						s[1]++;
						BlockPos bp = BlockPos.containing(eski.add(0, 0.01, 0));
						eskiBloklar.merge(BuiltInRegistries.BLOCK.getKey(level.getBlockState(bp).getBlock()).getPath(), 1, Integer::sum);
					}
					if (eski == null || Math.abs(eski.y - hedef.y) >= 2.5) s[2]++;
					if (yeni != null && Hedefleme.icinde(level, yeni.add(0, 0.01, 0))) s[3]++;
					if (yeni == null || Math.abs(yeni.y - hedef.y) >= 2.5) {
						s[4]++;
						if (s[4] <= 12) yaz("kacirma: goz " + goz + " hedef " + hedef + " yeni " + yeni);
					}
					if (yeni == null || yeni.distanceTo(hedef) > 1.5) s[5]++;
					if (eski != null && Hedefleme.icinde(level, Hedefleme.zemineOturt(level, eski, 1.5).add(0, 0.01, 0))) {
						s[6]++;
						yaz("alan gomulu: eski " + eski + " " + level.getBlockState(BlockPos.containing(eski.add(0, 0.01, 0)))
								+ " ust " + level.getBlockState(BlockPos.containing(eski.add(0, 1.01, 0)))
								+ " ust2 " + level.getBlockState(BlockPos.containing(eski.add(0, 2.01, 0))));
					}
				}
			}
		}
		p.setPos(eskiKonum.x, eskiKonum.y, eskiKonum.z);
		p.setYRot(eskiYaw);
		p.setXRot(eskiPitch);
		yaz("eski gomulu noktanin blogu: " + eskiBloklar);
		return s;
	}

	/** Düzeltmeden önceki {@code Hedefleme.yereNisan} (karşılaştırma için birebir kopya). */
	private static Vec3 eskiYereNisan(ServerPlayer oyuncu, double menzil) {
		ServerLevel level = oyuncu.level();
		Vec3 goz = oyuncu.getEyePosition();
		Vec3 bitis = goz.add(oyuncu.getLookAngle().scale(menzil));
		BlockHitResult sonuc = level.clip(new ClipContext(goz, bitis, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, oyuncu));
		Vec3 nokta = sonuc.getType() == HitResult.Type.MISS ? bitis : sonuc.getLocation();
		BlockPos bp = BlockPos.containing(nokta.x, nokta.y + 0.01, nokta.z);
		for (int i = 0; i < 14; i++) {
			BlockPos alt = bp.below();
			if (!level.getBlockState(alt).getCollisionShape(level, alt).isEmpty()) {
				return new Vec3(nokta.x, bp.getY(), nokta.z);
			}
			bp = alt;
		}
		return null;
	}
}
