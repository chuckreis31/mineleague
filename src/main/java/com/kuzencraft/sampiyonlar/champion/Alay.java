package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Alay (LoL "taunt"): hedef alay edene doğru yürür ve yalnız ona otomatik saldırır; yetenek kullanamaz (kanalları keser:
 * {@link KitleKontrol#susturulduMu} alayı da sayar). Sebat kısaltır, arınma ({@link KitleKontrol#arindir}) kaldırır,
 * kitle kontrole bağışık hedefe ({@link KitleKontrol#bagisikMi}) işlemez. Yaratıklar alay edeni hedef alır.
 * <p>İlk kullanan: Denge Bekçisi'nin Gölge Atılışı. Maç başı temizliği {@link KitleKontrol#hepsiniTemizle} üzerinden.
 */
public final class Alay {
	private Alay() {}

	private static final class Kayit {
		final LivingEntity kaynak;
		int kalan;

		Kayit(LivingEntity kaynak, int kalan) {
			this.kaynak = kaynak;
			this.kalan = kalan;
		}
	}

	private static final Map<LivingEntity, Kayit> ALAYLAR = new HashMap<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
		// Alay edilen oyuncu alay edenden başkasına vuramaz
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			Kayit k = ALAYLAR.get(player);
			return k != null && k.kalan > 0 && entity != k.kaynak ? InteractionResult.FAIL : InteractionResult.PASS;
		});
	}

	/** {@code e}'yi {@code kaynak}'a alay ettirir ({@code tick} süre, sebatla kısalır). */
	public static void alayEt(LivingEntity e, LivingEntity kaynak, int tick) {
		if (!e.isAlive() || KitleKontrol.kkEngellendi(e) || com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(kaynak, e)) return;
		tick = KitleKontrol.sebatli(e, tick);
		if (tick <= 0) return;
		Kayit eski = ALAYLAR.get(e);
		ALAYLAR.put(e, new Kayit(kaynak, Math.max(tick, eski != null && eski.kaynak == kaynak ? eski.kalan : 0)));
		if (e instanceof ServerPlayer p) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.kk.alay"));
			if (Kanal.aktif(p)) Kanal.kes(p);
		}
		if (e instanceof Mob mob) mob.setTarget(kaynak);
		KitleKontrol.kkBildir(e, kaynak, tick, true); // rünler (Artçı Sarsıntı, Buzul...)
	}

	public static boolean aktif(LivingEntity e) {
		Kayit k = ALAYLAR.get(e);
		return k != null && k.kalan > 0;
	}

	/** Alay eden (yoksa null). */
	public static LivingEntity kaynak(LivingEntity e) {
		Kayit k = ALAYLAR.get(e);
		return k != null && k.kalan > 0 ? k.kaynak : null;
	}

	/** Kalan süre (tick). */
	public static int kalan(LivingEntity e) {
		Kayit k = ALAYLAR.get(e);
		return k == null ? 0 : k.kalan;
	}

	/** Arınma / ölüm: alay biter. */
	public static void kaldir(LivingEntity e) {
		ALAYLAR.remove(e);
	}

	private static void tick() {
		if (ALAYLAR.isEmpty()) return;
		for (Iterator<Map.Entry<LivingEntity, Kayit>> it = new ArrayList<>(ALAYLAR.entrySet()).iterator(); it.hasNext();) {
			Map.Entry<LivingEntity, Kayit> en = it.next();
			LivingEntity e = en.getKey();
			Kayit k = en.getValue();
			LivingEntity kaynak = k.kaynak;
			if (!e.isAlive() || e.isRemoved() || --k.kalan <= 0 || kaynak == null || !kaynak.isAlive() || kaynak.level() != e.level()) {
				ALAYLAR.remove(e, k);
				continue;
			}
			// Sersemken/havadayken yürüyemez (alay süresi yine akar)
			if (KitleKontrol.sersemMi(e) || KitleKontrol.kokluMu(e)) continue;
			if (e instanceof Mob mob) {
				mob.setTarget(kaynak);
				continue;
			}
			Vec3 fark = kaynak.position().subtract(e.position());
			double menzil = 1.6;
			if (e instanceof ServerPlayer p) {
				var st = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(p);
				if (st != null) menzil = st.menzilBlok() + (kaynak.getBbWidth() + p.getBbWidth()) / 2;
				// Menzildeyse alay edene otomatik saldırır (saldırı hızı OtomatikSaldiri'da)
				if (fark.horizontalDistance() <= menzil) {
					com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(p, kaynak);
					continue;
				}
			}
			if (fark.horizontalDistanceSqr() > menzil * menzil * 0.8) {
				Vec3 yon = new Vec3(fark.x, 0, fark.z).normalize().scale(0.16);
				Hareket.hizVer(e, new Vec3(yon.x, Math.min(e.getDeltaMovement().y, 0), yon.z));
			}
			if (e.tickCount % 6 == 0 && e.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.ANGRY_VILLAGER, e.getX(), e.getY() + e.getBbHeight() + 0.4, e.getZ(), 1, 0.1, 0.05, 0.1, 0);
			}
		}
	}

	/** Maç başı/sonu temizliği ve sunucu kapanışı ({@link KitleKontrol#hepsiniTemizle}). */
	public static void hepsiniTemizle() {
		ALAYLAR.clear();
	}
}
