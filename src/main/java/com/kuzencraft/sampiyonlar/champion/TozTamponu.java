package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.network.TozPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Takım renkli toz parçacıklarını ({@link Takimlar#tozGoreli}) tick boyunca biriktirir, tick sonunda oyuncu başına tek
 * {@link TozPayload} yollar (İ12 / Fable P2: eskiden nokta başına, oyuncu başına ayrı vanilla paketi; oyuncu başına trafiğin
 * %69'u). Süzme vanilla + sis ile aynı: noktanın 32 blok içindeki ({@code ServerLevel.sendParticles}) ve sis kuralına
 * göre o noktayı gören ({@link Sis#izleyenAlir(ServerPlayer, Vec3)}, eski {@code SisParcacikMixin}) oyuncuya gider.
 * Modsuz istemciye eski vanilla paketi gider; botlara ({@link FakePlayer}) hiçbir şey.
 */
public final class TozTamponu {
	private TozTamponu() {}

	/** Vanilla parçacık menzili (overrideLimiter=false): oyuncunun blok merkezine uzaklık. */
	private static final double MENZIL = 32.0;

	private record Kayit(int stil, double x, double y, double z) {}

	private static final class Tampon {
		final List<TozPayload.Stil> stiller = new ArrayList<>();
		final Map<TozPayload.Stil, Integer> sira = new HashMap<>();
		final List<Kayit> noktalar = new ArrayList<>();
	}

	private static final Map<ServerLevel, Tampon> TAMPONLAR = new IdentityHashMap<>();

	/** Testler için: şimdiye dek yollanan toz paketi ve nokta sayısı. */
	public static int yollananPaket, yollananNokta;

	static {
		com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("TozTamponu", TAMPONLAR::clear); // sıfırlama defteri
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(TozTamponu::bosalt);
	}

	/** Bir toz noktası ekler (sunucu iş parçacığı). */
	static void ekle(ServerLevel level, String takim, int dostRenk, int rakipRenk, float boyut,
			double x, double y, double z, int adet, double dx, double dy, double dz) {
		Tampon t = TAMPONLAR.computeIfAbsent(level, l -> new Tampon());
		TozPayload.Stil s = new TozPayload.Stil(Takimlar.MAVI.equals(takim), dostRenk, rakipRenk, boyut, adet,
				(float) dx, (float) dy, (float) dz).yuvarla();
		Integer i = t.sira.get(s);
		if (i == null) {
			i = t.stiller.size();
			t.stiller.add(s);
			t.sira.put(s, i);
		}
		t.noktalar.add(new Kayit(i, x, y, z));
	}

	private static void bosalt(MinecraftServer server) {
		if (TAMPONLAR.isEmpty()) return;
		for (Map.Entry<ServerLevel, Tampon> e : TAMPONLAR.entrySet()) {
			ServerLevel level = e.getKey();
			Tampon t = e.getValue();
			if (t.noktalar.isEmpty()) continue;
			for (ServerPlayer p : level.players()) {
				if (p instanceof FakePlayer) continue;
				if (ServerPlayNetworking.canSend(p, TozPayload.TYPE)) yolla(p, t);
				else vanilla(level, p, t);
			}
		}
		TAMPONLAR.clear();
	}

	private static boolean alir(ServerPlayer p, BlockPos merkez, Kayit k) {
		Vec3 v = new Vec3(k.x, k.y, k.z);
		return merkez.closerToCenterThan(v, MENZIL) && Sis.izleyenAlir(p, v);
	}

	private static void yolla(ServerPlayer p, Tampon t) {
		BlockPos o = p.blockPosition();
		int[] yeniSira = new int[t.stiller.size()];
		java.util.Arrays.fill(yeniSira, -1);
		List<TozPayload.Stil> stiller = new ArrayList<>();
		List<TozPayload.Nokta> noktalar = new ArrayList<>();
		for (Kayit k : t.noktalar) {
			if (!alir(p, o, k)) continue;
			if (yeniSira[k.stil] < 0) {
				yeniSira[k.stil] = stiller.size();
				stiller.add(t.stiller.get(k.stil));
			}
			noktalar.add(new TozPayload.Nokta(yeniSira[k.stil], kayma(k.x - o.getX()), kayma(k.y - o.getY()), kayma(k.z - o.getZ())));
		}
		if (noktalar.isEmpty()) return;
		ServerPlayNetworking.send(p, new TozPayload(o.getX(), o.getY(), o.getZ(), stiller, noktalar));
		yollananPaket++;
		yollananNokta += noktalar.size();
	}

	private static short kayma(double d) {
		return (short) Math.clamp(Math.round(d * TozPayload.KAYMA), Short.MIN_VALUE, Short.MAX_VALUE);
	}

	/** Modsuz istemci: eski yol (nokta başına vanilla paketi; sis süzmesi SisParcacikMixin'de). */
	private static void vanilla(ServerLevel level, ServerPlayer p, Tampon t) {
		for (Kayit k : t.noktalar) {
			TozPayload.Stil s = t.stiller.get(k.stil);
			boolean dost = Takimlar.dostGorur(p, s.mavi() ? Takimlar.MAVI : Takimlar.KIRMIZI);
			level.sendParticles(p, new DustParticleOptions(dost ? s.dostRenk() : s.rakipRenk(), s.boyut()), false, false,
					k.x, k.y, k.z, s.adet(), s.dx(), s.dy(), s.dz(), 0);
		}
	}
}
