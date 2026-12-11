package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Gecitler;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Üs geçitleri ({@link Gecitler}): hazır haritada mavi takım oyuncusu ileri tuşuyla kendi (mavi) geçidinden geçer, kırmızı
 * geçitte durur; sunucudaki konum istemcinin tahminiyle aynı (geri çekilme yok). Mavi ve kırmızı minyon kendi geçidinden geçer,
 * rakibinkinde durur. Nişan ışını (clip) ve mermi kuralı da takıma göre. Vadi dışında aynı cam katı.
 * Ekran görüntüleri: gecit-mavi-once, gecit-mavi-sonra, gecit-kirmizi.
 */
public class GecitTest extends TestTabani {

	private static void yaz(String s) {
		System.out.println("[GECIT] " + s);
	}

	/**
	 * Geçidin geçiş geometrisi: cam yığınının ortası, geçiş yönü (birim) ve camların bu yön üstündeki izdüşüm aralığı, ayakta
	 * durulan y. Yön: önce +x (SR'nin geçitleri x boyunca aşılır), olmazsa cam çizgisine dik yön, sonra öbür eksenler; seçilen yönde
	 * camın iki yanında 2-4 blok yürünür olmalı (zemin katı, iki blok açık).
	 */
	record Gecis(double cx, double cz, double dx, double dz, double pMin, double pMax, int y) {
		double izdusum(double x, double z) {
			return (x - cx) * dx + (z - cz) * dz;
		}

		double x(double p) {
			return cx + dx * p;
		}

		double z(double p) {
			return cz + dz * p;
		}

		float yaw() {
			return (float) Math.toDegrees(Math.atan2(-dx, dz));
		}
	}

	static Gecis gecis(ServerLevel level, Gecitler.Gecit g) {
		int y = g.y0();
		List<double[]> camlar = new ArrayList<>();
		for (int x = g.x0(); x <= g.x1(); x++) for (int z = g.z0(); z <= g.z1(); z++) {
			BlockPos p = new BlockPos(x, y, z);
			if (Gecitler.gecitTakimi(level, p, level.getBlockState(p)) != null) camlar.add(new double[] {x + 0.5, z + 0.5});
		}
		if (camlar.isEmpty()) return new Gecis(g.ortaX(), g.ortaZ(), 1, 0, -0.5, 0.5, y);
		double cx = 0, cz = 0;
		for (double[] c : camlar) {
			cx += c[0];
			cz += c[1];
		}
		cx /= camlar.size();
		cz /= camlar.size();
		double sxx = 0, szz = 0, sxz = 0;
		for (double[] c : camlar) {
			sxx += (c[0] - cx) * (c[0] - cx);
			szz += (c[1] - cz) * (c[1] - cz);
			sxz += (c[0] - cx) * (c[1] - cz);
		}
		double aci = 0.5 * Math.atan2(2 * sxz, sxx - szz); // cam çizgisinin yönü
		// Geçiş çizgisi ortadaki camın merkezinden geçer (SR: geçidin orta satırı)
		double[] orta = camlar.getFirst();
		for (double[] c : camlar) if (Math.hypot(c[0] - cx, c[1] - cz) < Math.hypot(orta[0] - cx, orta[1] - cz)) orta = c;
		cx = orta[0];
		cz = orta[1];
		double[][] adaylar = {{1, 0}, {-Math.sin(aci), Math.cos(aci)}, {Math.sin(aci), -Math.cos(aci)}, {-1, 0}, {0, 1}, {0, -1}};
		for (double[] d : adaylar) {
			double en = Double.MAX_VALUE, son = -Double.MAX_VALUE;
			for (double[] c : camlar) {
				if (Math.abs(-(c[0] - cx) * d[1] + (c[1] - cz) * d[0]) > 0.75) continue; // yalnız geçiş çizgisinin üstündeki camlar
				double p = (c[0] - cx) * d[0] + (c[1] - cz) * d[1];
				en = Math.min(en, p - 0.5);
				son = Math.max(son, p + 0.5);
			}
			Gecis aday = new Gecis(cx, cz, d[0], d[1], en, son, y);
			// Yürünecek hattın tamamı (camın 2,5 blok önünden 2,5 blok arkasına) açık olmalı; cam hücreleri hariç
			boolean tamam = true;
			for (double p = en - 2.5; tamam && p <= son + 2.5; p += 0.5) {
				if (p > en - 0.25 && p < son + 0.25) continue;
				tamam = acik(level, aday, p);
			}
			if (tamam) return aday;
		}
		double en = Double.MAX_VALUE, son = -Double.MAX_VALUE;
		for (double[] c : camlar) {
			if (Math.abs(c[1] - cz) > 0.75) continue;
			en = Math.min(en, c[0] - cx - 0.5);
			son = Math.max(son, c[0] - cx + 0.5);
		}
		return new Gecis(cx, cz, 1, 0, en, son, y);
	}

	/** Geçiş çizgisinin {@code p} noktası yürünür mü (altı katı, ayak ve baş boş)? */
	private static boolean acik(ServerLevel level, Gecis g, double p) {
		BlockPos b = BlockPos.containing(g.x(p), g.y(), g.z(p));
		return level.getBlockState(b).getCollisionShape(level, b).isEmpty() && level.getBlockState(b.above()).getCollisionShape(level, b.above()).isEmpty()
				&& !level.getBlockState(b.below()).getCollisionShape(level, b.below()).isEmpty();
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			var sv = dunya.getServer();
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 60) {
				context.waitTicks(10);
				bekle += 10;
			}
			sv.runOnServer(s -> Takimlar.katil(s.getPlayerList().getPlayers().getFirst(), Takimlar.MAVI));
			sv.runCommand("gamemode adventure @p");
			sv.runCommand("gamerule advance_time false");
			sv.runCommand("time set noon");

			Gecitler.Gecit mavi = Gecitler.gecitler()[0], kirmizi = Gecitler.gecitler()[2];
			// Geçit camları: her geçitte en az 10 cam, hepsi y 12-14
			String camSayisi = sv.computeOnServer(s -> {
				ServerLevel level = VadiBoyutu.seviye(s);
				StringBuilder sb = new StringBuilder();
				for (Gecitler.Gecit g : Gecitler.gecitler()) {
					int n = 0;
					for (int x = g.x0(); x <= g.x1(); x++) for (int y = g.y0(); y <= g.y1(); y++) for (int z = g.z0(); z <= g.z1(); z++) {
						BlockPos p = new BlockPos(x, y, z);
						if (Gecitler.gecitTakimi(level, p, level.getBlockState(p)) != null) n++;
					}
					sb.append(g.takim()).append('=').append(n).append(' ');
				}
				return sb.toString().trim();
			});
			kontrol("geçit camları haritada (her geçitte en az 10)", camSayisi, !camSayisi.matches(".*=\\d( .*|$)"));

			// --- Mavi oyuncu mavi geçitten ileri tuşuyla geçer ---
			String maviSonuc = yuru(context, dunya, sv, mavi, "gecit-mavi");
			kontrol("mavi oyuncu mavi geçitten geçti (istemci ve sunucu)", maviSonuc, maviSonuc.startsWith("gecti"));
			// --- Mavi oyuncu kırmızı geçitten geçemez ---
			String kirmiziSonuc = yuru(context, dunya, sv, kirmizi, "gecit-kirmizi");
			kontrol("mavi oyuncu kırmızı geçitte durdu", kirmiziSonuc, kirmiziSonuc.startsWith("durdu"));

			// --- Minyonlar (sunucuda Entity.move ile; yapay zekâ kapalı) ---
			for (Gecitler.Gecit g : new Gecitler.Gecit[] {mavi, kirmizi}) {
				for (String takim : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
					String m = sv.computeOnServer(s -> minyonYuru(s, g, takim));
					boolean gecmeli = takim.equals(g.takim());
					kontrol(takim + " minyon " + g.takim() + " geçidinde " + (gecmeli ? "geçer" : "durur"), m,
							m.startsWith(gecmeli ? "gecti" : "durdu"));
				}
			}

			// --- Nişan ışını (oyuncu bağlamıyla clip) ve mermi kuralı ---
			String isin = sv.computeOnServer(s -> {
				ServerLevel level = VadiBoyutu.seviye(s);
				var p = s.getPlayerList().getPlayers().getFirst();
				StringBuilder sb = new StringBuilder();
				for (Gecitler.Gecit g : new Gecitler.Gecit[] {mavi, kirmizi}) {
					Gecis a = gecis(level, g);
					Vec3 bas = new Vec3(a.x(a.pMin() - 2.5), a.y() + 1.5, a.z(a.pMin() - 2.5)), son = new Vec3(a.x(a.pMax() + 3.5), a.y() + 1.5, a.z(a.pMax() + 3.5));
					var h = level.clip(new ClipContext(bas, son, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
					BlockPos cam = BlockPos.containing(a.cx(), a.y(), a.cz());
					sb.append(g.takim()).append(":isin=").append(h.getType() == HitResult.Type.MISS ? "gecti" : "durdu")
							.append(",mermi=").append(Gecitler.gecebilir(p, cam, level.getBlockState(cam)) ? "gecer" : "durur").append(' ');
				}
				return sb.toString().trim();
			});
			kontrol("mavi oyuncunun ışını/mermisi mavi geçitten geçer, kırmızıda durur", isin,
					isin.equals("mavi:isin=gecti,mermi=gecer kirmizi:isin=durdu,mermi=durur"));

			// --- Vadi dışında aynı konumdaki cam vanilla (katı) ---
			String vanilla = sv.computeOnServer(s -> {
				var level = s.overworld();
				var p = s.getPlayerList().getPlayers().getFirst();
				BlockPos b = new BlockPos(41, 12, -14);
				var eski = level.getBlockState(b);
				level.setBlockAndUpdate(b, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState());
				String r = level.getBlockState(b).getCollisionShape(level, b, net.minecraft.world.phys.shapes.CollisionContext.of(p)).isEmpty()
						? "bos" : "kati";
				level.setBlockAndUpdate(b, eski);
				return r;
			});
			kontrol("ana dünyada aynı yerdeki cam mavi oyuncu için katı", vanilla, vanilla.equals("kati"));
			sv.runOnServer(s -> Takimlar.katil(s.getPlayerList().getPlayers().getFirst(), null));
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Geçit testleri başarısız: " + hatalar);
	}

	/**
	 * Oyuncuyu geçidin batısına koyup doğuya bakarak (yaw -90) 50 tick ileri yürütür. Sonuç: "gecti"/"durdu" + istemci ve sunucu
	 * x'i. Önce ve sonra ekran görüntüsü.
	 */
	private String yuru(ClientGameTestContext context, TestSingleplayerContext dunya, TestServerContext sv, Gecitler.Gecit g, String ad) {
		Gecis a = sv.computeOnServer(s -> gecis(VadiBoyutu.seviye(s), g));
		yaz(String.format(Locale.ROOT, "%s geçidi orta (%.1f, %.1f) yön (%.2f, %.2f) camlar %.1f..%.1f y=%d", g.takim(), a.cx(), a.cz(), a.dx(), a.dz(),
				a.pMin(), a.pMax(), a.y()));
		sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.2f %d %.2f %.1f 10", a.x(a.pMin() - 2.5), a.y(), a.z(a.pMin() - 2.5),
				a.yaw()));
		context.waitTicks(30);
		dunya.getConnection().waitForChunksRender();
		context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		context.takeScreenshot(ad + "-once");
		context.getInput().holdKeyFor(o -> o.keyUp, 50);
		context.waitTicks(20);
		double istemci = context.computeOnClient(mc -> a.izdusum(mc.player.getX(), mc.player.getZ()));
		double sunucu = sv.computeOnServer(s -> {
			var p = s.getPlayerList().getPlayers().getFirst();
			return a.izdusum(p.getX(), p.getZ());
		});
		dunya.getConnection().waitForChunksRender();
		context.takeScreenshot(ad + "-sonra");
		boolean ayni = Math.abs(istemci - sunucu) < 0.1;
		String sonuc = istemci > a.pMax() + 1 && sunucu > a.pMax() + 1 ? "gecti" : istemci < a.pMin() + 0.5 && sunucu < a.pMin() + 0.5 ? "durdu" : "arada";
		return String.format(Locale.ROOT, "%s%s istemci=%.2f sunucu=%.2f (camlar %.1f..%.1f)", sonuc, ayni ? "" : " UYUSMAZ", istemci, sunucu, a.pMin(), a.pMax());
	}

	/** Minyonu geçidin bir yanına koyup 40 adım geçiş yönünde iter (Entity.move). */
	private static String minyonYuru(net.minecraft.server.MinecraftServer s, Gecitler.Gecit g, String takim) {
		ServerLevel level = VadiBoyutu.seviye(s);
		Gecis a = gecis(level, g);
		Minyon m = Sampiyonlar.MINYON.create(level, EntitySpawnReason.EVENT);
		m.setNoAi(true);
		m.snapTo(a.x(a.pMin() - 2.5), a.y(), a.z(a.pMin() - 2.5), a.yaw(), 0);
		level.addFreshEntity(m);
		s.getScoreboard().addPlayerToTeam(m.getScoreboardName(), Takimlar.takim(s.getScoreboard(), takim));
		for (int i = 0; i < 40; i++) m.move(MoverType.SELF, new Vec3(0.25 * a.dx(), -0.1, 0.25 * a.dz()));
		double p = a.izdusum(m.getX(), m.getZ());
		m.discard();
		String sonuc = p > a.pMax() + 1 ? "gecti" : p < a.pMin() + 0.5 ? "durdu" : "arada"; // ince cam hücrenin ortasında: kenarına girilir
		return String.format(Locale.ROOT, "%s p=%.2f (camlar %.1f..%.1f)", sonuc, p, a.pMin(), a.pMax());
	}
}
