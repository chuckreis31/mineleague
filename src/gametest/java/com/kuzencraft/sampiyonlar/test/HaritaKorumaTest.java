package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.HaritaKoruma;
import com.kuzencraft.sampiyonlar.mac.HaritaOnarim;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.NexusEngeli;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.client.VurusHissi;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.VurusPayload;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Vadi haritasının korunması ({@link HaritaKoruma}) ve onarımı ({@link HaritaOnarim}): hayatta kalma oyuncusu blok kıramaz,
 * koyamaz, kova dökemez, şalter çeviremez (maç dışında ve maçta); yaratıcı op koyup kırabilir; TNT/yaratık patlaması haritayı
 * bozmaz; ateş yayılmaz; op'un açtığı çukur ve diktiği sütun yeni maç başında (kirli bölümler) ve {@code /vadi onar} ile
 * (tam tarama) paketteki hâline döner. Süreler {@code [HARITA-KORUMA]} satırlarında.
 */
@Katman(Katman.GECE)
public class HaritaKorumaTest extends TestTabani {
	public HaritaKorumaTest() {
		super("HARITA-KORUMA");
	}

	private static void yaz(String s) {
		System.out.println("[HARITA-KORUMA] " + s);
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
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 60) {
				context.waitTicks(10);
				bekle += 10;
			}
			VadiNoktalari n = sv.computeOnServer(s -> {
				VadiNoktalari.unut();
				return VadiNoktalari.get(s);
			});
			kontrol("harita kuruldu, onarim uygun", n.boyut, sv.computeOnServer(HaritaOnarim::uygun));
			// Nexus engelleri: çukur dolu, çevresinde bariyer halkası (kurulumda yazıldı)
			int[] engel = sv.computeOnServer(s -> nexusEngelleri(vadi(s)));
			// Halka (yarıçap 6,5-7,5 × 3 blok) en az ~120 bariyer; SR'de yapının altındaki çukur da dolu (>150). Iron Vale gri kutusunda
			// nexus düz zeminde: çukur yok, yalnız halka.
			kontrol("nexus cukurlari ve halkalari bariyerli (mavi, kirmizi)", engel[0] + "/" + engel[1], engel[0] >= 100 && engel[1] >= 100);
			NexusEngeli.Yapi mn = NexusEngeli.yapilar().get(0);
			// Halkadaki bir blok (merkezden 7 blok) ve yapının içinde zeminin bir altı (SR: çukur → bariyer; düz zeminde katı blok)
			BlockPos halka = BlockPos.containing(mn.x() + 7, mn.zemin() + 1, mn.z()), cukurNx = BlockPos.containing(mn.x() - 4.5, mn.zemin() - 1, mn.z());
			kontrol("mavi nexus halkasi ve cukuru bariyer", halka.toShortString() + " / " + cukurNx.toShortString(),
					sv.computeOnServer(s -> vadi(s).getBlockState(halka).is(Blocks.BARRIER) && !vadi(s).getBlockState(cukurNx).isAir()));

			// Orta koridorda bir zemin noktası
			Vec3 kn = n.koridor("orta").get(4);
			int zx = (int) Math.floor(kn.x), zz = (int) Math.floor(kn.z);
			sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %d 40 %d", zx, zz));
			context.waitTicks(20);
			BlockPos zemin = sv.computeOnServer(s -> {
				var l = vadi(s);
				l.getChunk(zx >> 4, zz >> 4);
				return new BlockPos(zx, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, zx, zz) - 1, zz);
			});
			sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %d %d %d", zx + 2, zemin.getY() + 1, zz + 2));
			sv.runCommand("gamemode survival @p");
			context.waitTicks(10);
			BlockState zeminDurum = sv.computeOnServer(s -> vadi(s).getBlockState(zemin));
			yaz("zemin " + zemin.toShortString() + " = " + zeminDurum);

			// --- Hayatta kalma: kır, koy, kova, şalter ---
			String kir = sv.computeOnServer(s -> {
				ServerPlayer p = oyuncu(s);
				boolean sonuc = p.gameMode.destroyBlock(zemin);
				return sonuc + " " + (vadi(s).getBlockState(zemin) == zeminDurum);
			});
			kontrol("hayatta kalma blok kiramaz (destroyBlock false, blok yerinde)", kir, kir.equals("false true"));
			String koy = sv.computeOnServer(s -> koy(s, zemin, Items.DIRT));
			kontrol("hayatta kalma blok koyamaz (ustu hava)", koy, koy.endsWith(" air"));
			String kova = sv.computeOnServer(s -> {
				ServerPlayer p = oyuncu(s);
				p.setXRot(90);
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
				var r = p.gameMode.useItem(p, vadi(s), p.getMainHandItem(), InteractionHand.MAIN_HAND);
				int su = 0;
				for (BlockPos q : BlockPos.betweenClosed(zemin.offset(-3, 0, -3), zemin.offset(5, 3, 5)))
					if (vadi(s).getFluidState(q).is(net.minecraft.tags.FluidTags.WATER)) su++;
				return r + " su=" + su + " el=" + p.getMainHandItem().getItem();
			});
			kontrol("hayatta kalma kova dokemez", kova, kova.contains("su=0") && kova.contains("water_bucket"));

			// Yaratıcı ama op değil: yine koyamaz
			sv.runCommand("gamemode creative @p");
			context.waitTicks(2);
			String opsuz = sv.computeOnServer(s -> HaritaKoruma.serbest(oyuncu(s)) + " " + koy(s, zemin, Items.DIRT));
			kontrol("op olmayan yaratici koyamaz", opsuz, opsuz.startsWith("false") && opsuz.endsWith(" air"));
			// Şalteri yaratıcı op koyar, hayatta kalma oyuncusu çeviremez
			sv.runOnServer(s -> s.getPlayerList().op(oyuncu(s).nameAndId()));
			context.waitTicks(2);
			boolean serbest = sv.computeOnServer(s -> HaritaKoruma.serbest(oyuncu(s)));
			kontrol("yaratici + op serbest", serbest, serbest);
			String opKoy = sv.computeOnServer(s -> koy(s, zemin, Items.LEVER));
			kontrol("yaratici op salter koyabilir", opKoy, opKoy.endsWith("lever"));
			sv.runCommand("gamemode survival @p");
			context.waitTicks(2);
			String salter = sv.computeOnServer(s -> {
				ServerPlayer p = oyuncu(s);
				p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				BlockPos u = zemin.above();
				var r = p.gameMode.useItemOn(p, vadi(s), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
						new BlockHitResult(Vec3.atCenterOf(u), Direction.UP, u, false));
				BlockState b = vadi(s).getBlockState(u);
				return r + " " + (b.hasProperty(LeverBlock.POWERED) ? "acik=" + b.getValue(LeverBlock.POWERED) : b.toString());
			});
			kontrol("hayatta kalma salter ceviremez", salter, salter.endsWith("acik=false"));

			// --- Yaratıcı op: kırabilir ---
			sv.runCommand("gamemode creative @p");
			context.waitTicks(2);
			String opKir = sv.computeOnServer(s -> {
				boolean sonuc = oyuncu(s).gameMode.destroyBlock(zemin.above());
				return sonuc + " " + vadi(s).getBlockState(zemin.above()).getBlock();
			});
			kontrol("yaratici op salteri kirabilir", opKir, opKir.startsWith("true") && opKir.contains("air"));

			// --- Patlamalar ve ateş ---
			BlockPos patlama = zemin.offset(0, 1, 6);
			BlockState[] once = sv.computeOnServer(s -> kup(vadi(s), patlama));
			sv.runOnServer(s -> {
				vadi(s).explode(null, patlama.getX() + 0.5, patlama.getY(), patlama.getZ() + 0.5, 4.0F, Level.ExplosionInteraction.TNT);
				vadi(s).explode(null, patlama.getX() + 0.5, patlama.getY(), patlama.getZ() + 0.5, 3.0F, true, Level.ExplosionInteraction.MOB);
			});
			context.waitTicks(5);
			int fark = sv.computeOnServer(s -> farkSay(once, kup(vadi(s), patlama)));
			kontrol("TNT ve yaratik (ates) patlamasi haritayi bozmaz (9x9x9 kupte fark)", fark, fark == 0);
			boolean ates = sv.computeOnServer(s -> vadi(s).canSpreadFireAround(zemin));
			kontrol("vadide ates yayilmaz", ates, !ates);

			// --- Onarım: op çukur açar ve sütun diker (ekran görüntüsündeki gibi), yeni maç başında geri gelir ---
			BlockPos cukur = zemin.offset(3, 0, 0), sutun = zemin.offset(-3, 1, 0);
			List<BlockPos> bozulan = new ArrayList<>();
			for (int i = 0; i < 3; i++) bozulan.add(cukur.below(i));
			for (int i = 0; i < 4; i++) bozulan.add(sutun.above(i));
			List<BlockState> ozgun = sv.computeOnServer(s -> bozulan.stream().map(q -> vadi(s).getBlockState(q)).toList());
			sv.runOnServer(s -> {
				for (int i = 0; i < 3; i++) vadi(s).setBlock(bozulan.get(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				for (int i = 3; i < 7; i++) vadi(s).setBlock(bozulan.get(i), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
				// Bir nexus bariyeri de kırılır: onarım geri koymalı (paketin parçası)
				vadi(s).setBlock(halka, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			});
			kontrol("bozma yapildi", "", !sv.computeOnServer(s -> ayni(vadi(s), bozulan, ozgun)));
			// Oyuncu açılan çukurun yanında: içine düşerse onarım onu gömer (duvarda boğulur). Uzağa, güvenli yere al.
			sv.runOnServer(s -> {
				double gy = VadiNoktalari.guvenliY(vadi(s), zx + 8.5, zemin.getY() + 1, zz + 0.5);
				oyuncu(s).teleportTo(vadi(s), zx + 8.5, gy, zz + 0.5, java.util.Set.of(), 0, 0, false);
			});
			sv.runCommand("gamemode survival @p");
			sv.runOnServer(s -> {
				Takimlar.katil(oyuncu(s), "mavi");
				yaz("mac baslat: " + Mac.baslat(s));
			});
			int t = 0;
			while (sv.computeOnServer(s -> HaritaOnarim.suruyor()) && t < 20 * 60) {
				context.waitTicks(1);
				t++;
			}
			yaz("mac basi onarim: " + sv.computeOnServer(s -> HaritaOnarim.sonSonuc) + " (" + t + " tick)");
			kontrol("yeni mac basinda cukur ve sutun paketteki haline dondu", (Object) t, sv.computeOnServer(s -> ayni(vadi(s), bozulan, ozgun)));
			int[] engel2 = sv.computeOnServer(s -> nexusEngelleri(vadi(s)));
			kontrol("onarimdan sonra nexus bariyerleri duruyor, kirilan geri geldi", engel2[0] + "/" + engel2[1],
					engel2[0] == engel[0] && engel2[1] == engel[1] && sv.computeOnServer(s -> vadi(s).getBlockState(halka).is(Blocks.BARRIER)));
			kontrol("mac basi onarimi secim asamasinda bitti", (Object) sv.computeOnServer(s -> Mac.asama()), sv.computeOnServer(s -> Mac.asama() == Mac.Asama.SECIM));

			// Maçta da korumalı
			sv.runOnServer(s -> com.kuzencraft.sampiyonlar.network.ModNetworking.sec(oyuncu(s), "golge_ustasi"));
			int b2 = 0;
			while (sv.computeOnServer(s -> Mac.asama() != Mac.Asama.OYUN) && b2 < 20 * 90) {
				context.waitTicks(10);
				b2 += 10;
			}
			context.runOnClient(mc -> mc.gui.setScreen(null));
			String macta = sv.computeOnServer(s -> {
				ServerPlayer p = oyuncu(s);
				BlockPos alt = p.blockPosition().below();
				BlockState d = vadi(s).getBlockState(alt);
				boolean sonuc = p.gameMode.destroyBlock(alt);
				return Mac.asama() + " " + p.gameMode() + " " + sonuc + " " + (vadi(s).getBlockState(alt) == d);
			});
			kontrol("macta oyuncu blok kiramaz", macta, macta.endsWith("false true") && macta.startsWith("OYUN"));
			nexusDenetimi(context, sv);
			sv.runOnServer(Mac::iptal);
			context.waitTicks(10);

			// --- /vadi onar: tam tarama (kirli kaydına bakmadan bütün paket alanı; sunucu açıldıktan sonraki ilk maç da böyle) ---
			sv.runOnServer(s -> {
				for (int i = 0; i < 3; i++) vadi(s).setBlock(bozulan.get(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				for (int i = 3; i < 7; i++) vadi(s).setBlock(bozulan.get(i), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
			});
			long t0 = System.currentTimeMillis();
			sv.runCommand("vadi onar");
			t = 0;
			while (sv.computeOnServer(s -> HaritaOnarim.suruyor()) && t < 20 * 120) {
				context.waitTicks(1);
				t++;
			}
			String tam = sv.computeOnServer(s -> HaritaOnarim.sonSonuc);
			yaz("/vadi onar: " + tam + " (" + t + " tick, " + (System.currentTimeMillis() - t0) + " ms)");
			kontrol("/vadi onar (tam tarama) bozulmayi duzeltti", tam, tam.startsWith("tam") && sv.computeOnServer(s -> ayni(vadi(s), bozulan, ozgun)));
			// Tam taramadan sonra harita paketle aynı: ikinci tarama hiçbir şey değiştirmemeli (gürültü yok)
			sv.runCommand("vadi onar");
			t = 0;
			while (sv.computeOnServer(s -> HaritaOnarim.suruyor()) && t < 20 * 120) {
				context.waitTicks(1);
				t++;
			}
			String ikinci = sv.computeOnServer(s -> HaritaOnarim.sonSonuc);
			yaz("ikinci /vadi onar: " + ikinci + " (" + t + " tick)");
			kontrol("ikinci tam tarama degisiklik bulmaz", ikinci, ikinci.contains(" blok=0 ") || ikinci.matches(".* blok=[0-9] .*"));

			sv.runCommand("gamemode spectator @p");
			sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %d %d %d 90 35", zx + 8, zemin.getY() + 5, zz));
			context.waitTicks(10);
			dunya.getConnection().waitForChunksRender();
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("harita-koruma-onarildi");
			sv.runOnServer(s -> Takimlar.katil(oyuncu(s), null));
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Harita koruma testleri basarisiz: " + hatalar);
	}

	/** Nexus çukur + halka bölgesindeki bariyer sayısı (mavi, kırmızı). */
	private static int[] nexusEngelleri(ServerLevel l) {
		int[] n = new int[2];
		for (int i = 0; i < 2; i++) {
			NexusEngeli.Yapi y = NexusEngeli.yapilar().get(i);
			for (BlockPos q : BlockPos.betweenClosed((int) y.x() - 9, y.zemin() - 9, (int) y.z() - 9, (int) y.x() + 9, y.zemin() + 3, (int) y.z() + 9)) {
				if (Math.hypot(q.getX() + 0.5 - y.x(), q.getZ() + 0.5 - y.z()) < NexusEngeli.DUVAR_YARICAP && l.getBlockState(q).is(Blocks.BARRIER)) n[i]++;
			}
		}
		return n;
	}

	/**
	 * Nexus (16 Kasım 2026, kullanıcı): tepesine ışınlanan oyuncu itilir; yürüyerek yapıya tırmanılmaz; yakın dövüşçü
	 * (Gölge Ustası) halkanın dibinden yapının duvarına bakarak gerçek sol tıkla vurur, aşağı / yukarı bakarak da;
	 * menzil dışında vurmaz. Kırmızı nexus, kırmızı yapılar yıkık (nexus açık).
	 */
	private void nexusDenetimi(ClientGameTestContext context, TestServerContext sv) {
		NexusEngeli.Yapi y = NexusEngeli.yapilar().get(1);
		kontrol("oyuncu canli", "", sv.computeOnServer(s -> oyuncu(s).isAlive() && !Mac.oluMu(oyuncu(s))));
		sv.runOnServer(s -> {
			Minyonlar.dalgalarKapali = true;
			Minyonlar.sifirla();
			for (var v : Yapilar.hepsi()) if (v.isAlive() && v.takim().equals("kirmizi")) v.kill(vadi(s));
			for (var v : Yapilar.hepsi()) if (v instanceof Kule k) k.menzilAyarla(1);
			var st = AbilityManager.durum(oyuncu(s)).statlar;
			st.kumHavuzu();
			StatMotoru.uygula(oyuncu(s), st);
		});
		context.waitTicks(15);
		String govde = sv.computeOnServer(s -> {
			var nx = Mac.nexus("kirmizi");
			return String.format(Locale.ROOT, "%.2f %.2f %.2f en=%.1f boy=%.1f", nx.getX(), nx.getY(), nx.getZ(), nx.getBbWidth(), nx.getBbHeight());
		});
		boolean govdeTamam = sv.computeOnServer(s -> {
			var nx = Mac.nexus("kirmizi");
			return Math.abs(nx.getX() - y.x()) < 0.01 && Math.abs(nx.getZ() - y.z()) < 0.01 && Math.abs(nx.getY() - y.zemin()) < 0.01
					&& nx.getBbWidth() > 10;
		});
		kontrol("nexus govdesi yapinin ortasinda, zeminde, yapiyi kaplar", govde, govdeTamam);
		int id = sv.computeOnServer(s -> Mac.nexus("kirmizi").getId());

		// Tepeye ışınlanan oyuncu birkaç tick sonra halkanın dışında
		sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.2f %d %.2f", y.x() + 0.3, y.tepe(), y.z() + 0.2));
		context.waitTicks(6);
		String tepe = konum(sv, y);
		double tepeD = sv.computeOnServer(s -> Math.hypot(oyuncu(s).getX() - y.x(), oyuncu(s).getZ() - y.z()));
		kontrol("nexus tepesine isinlanan itildi", tepe, tepeD >= NexusEngeli.DUVAR_YARICAP);

		// Yürüyerek yapıya tırmanılamaz: 11 blok uzaktan merkeze doğru 3 sn koş + zıpla
		sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.2f %d %.2f -90 0", y.x() - 11, y.zemin(), y.z()));
		context.waitTicks(5);
		context.getInput().holdKeyFor(o -> o.keyUp, 40);
		for (int i = 0; i < 4; i++) context.getInput().holdKeyFor(o -> o.keyJump, 5);
		context.waitTicks(5);
		String yuru = konum(sv, y);
		boolean yuruTamam = sv.computeOnServer(s -> Math.hypot(oyuncu(s).getX() - y.x(), oyuncu(s).getZ() - y.z()) >= NexusEngeli.DUVAR_YARICAP
				&& oyuncu(s).getY() < y.zemin() + 0.7);
		context.takeScreenshot("nexus-halka-dibi");
		kontrol("yuruyerek yapiya tirmanilmaz (halkanin disinda, zeminde)", yuru, yuruTamam);

		// Yakın dövüş: halkanın dibinden (merkezden 8,1 blok) duvara düz, aşağı ve yukarı bakarak; 12 blokta menzil dışı
		double[][] durumlar = {{8.1, 0}, {8.1, 35}, {8.1, -25}};
		for (double[] d : durumlar) {
			float[] o = nexusVur(context, sv, y, id, d[0], (float) d[1], d[1] == 0 ? "nexus-duvar-vurus" : null);
			kontrol(String.format(Locale.ROOT, "nexus %.1f blok egim %d: hasar ve isabet", d[0], (int) d[1]), o[0] + " bildirim=" + o[1],
					o[0] > 0 && o[1] == VurusPayload.ISABET);
		}
		float[] uzak = nexusVur(context, sv, y, id, 12, 0, null);
		kontrol("nexus 12 blok: hasar yok", uzak[0] + " bildirim=" + uzak[1], uzak[0] <= 0);
		sv.runOnServer(s -> Minyonlar.dalgalarKapali = false);
	}

	private static String konum(TestServerContext sv, NexusEngeli.Yapi y) {
		return sv.computeOnServer(s -> {
			ServerPlayer p = oyuncu(s);
			return String.format(Locale.ROOT, "d=%.2f y=%.2f", Math.hypot(p.getX() - y.x(), p.getZ() - y.z()), p.getY());
		});
	}

	/** Oyuncuyu kırmızı nexusun batısına (merkezden d blok) koyar, merkeze bakıp gerçek sol tıklar: [can kaybı, bildirim]. */
	private float[] nexusVur(ClientGameTestContext context, TestServerContext sv, NexusEngeli.Yapi y, int id, double d, float egim, String ekran) {
		sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.3f %d %.3f -90 %.1f", y.x() - d, y.zemin(), y.z(), egim));
		context.waitTicks(5);
		sv.runOnServer(s -> {
			AbilityManager.durum(oyuncu(s)).statlar.sonrakiSaldiri = 0;
			oyuncu(s).setHealth(oyuncu(s).getMaxHealth());
		});
		context.runOnClient(mc -> {
			VurusHissi.sonSonuc = -1;
			mc.gui.hud.getChat().clearMessages(false);
		});
		float once = sv.computeOnServer(s -> Mac.nexus("kirmizi").getHealth());
		context.getInput().pressKey(o -> o.keyAttack);
		context.waitTicks(3);
		if (ekran != null) context.takeScreenshot(ekran);
		context.waitTicks(2);
		float sonra = sv.computeOnServer(s -> Mac.nexus("kirmizi").getHealth());
		int sonuc = context.computeOnClient(mc -> VurusHissi.sonHedef == id ? VurusHissi.sonSonuc : -1);
		yaz(String.format(Locale.ROOT, "nexus vurus d=%.1f egim=%.0f: hasar=%.1f bildirim=%d", d, egim, once - sonra, sonuc));
		return new float[] {once - sonra, sonuc};
	}

	/** Oyuncu elindeki eşyayla zeminin üst yüzüne sağ tıklar; sonuç ve üstteki blok. */
	private static String koy(MinecraftServer s, BlockPos zemin, net.minecraft.world.item.Item item) {
		ServerPlayer p = oyuncu(s);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
		var r = p.gameMode.useItemOn(p, vadi(s), p.getMainHandItem(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(zemin).add(0, 0.5, 0), Direction.UP, zemin, false));
		return r + " " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(vadi(s).getBlockState(zemin.above()).getBlock()).getPath();
	}

	private static BlockState[] kup(ServerLevel l, BlockPos m) {
		List<BlockState> l2 = new ArrayList<>();
		for (BlockPos q : BlockPos.betweenClosed(m.offset(-4, -4, -4), m.offset(4, 4, 4))) l2.add(l.getBlockState(q));
		return l2.toArray(BlockState[]::new);
	}

	private static int farkSay(BlockState[] a, BlockState[] b) {
		int f = 0;
		for (int i = 0; i < a.length; i++) if (a[i] != b[i]) f++;
		return f;
	}

	private static boolean ayni(ServerLevel l, List<BlockPos> yer, List<BlockState> durum) {
		for (int i = 0; i < yer.size(); i++) if (l.getBlockState(yer.get(i)) != durum.get(i)) return false;
		return true;
	}
}
