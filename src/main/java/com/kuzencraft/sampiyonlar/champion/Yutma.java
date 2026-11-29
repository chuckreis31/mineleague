package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.network.EfektPayload;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Bir birimi yutup taşıma (Nehir Oburu'nun Yutma'sı gibi): yutulan birim yutanın içinde taşınır (her tick onun konumuna
 * alınır), hedef alınamaz ({@link Dokunulmazlik}: hasar almaz, yeteneklere/saldırılara/minyonlara/kulelere hedef olmaz),
 * görünmez ({@link Gorunmezlik}: sis ve istemci çizimi) ve bastırılmıştır ({@link KitleKontrol#bastir}: hareket, saldırı,
 * yetenek yok). {@link #cikar} ile bir noktaya bırakılır; yutan ölür ya da kaybolursa yutulan olduğu yere bırakılır.
 */
public final class Yutma {
	/** Bir yutma kaydı. */
	public static final class Kayit {
		public final LivingEntity yutan, yutulan;
		public final boolean dusman;

		Kayit(LivingEntity yutan, LivingEntity yutulan, boolean dusman) {
			this.yutan = yutan;
			this.yutulan = yutulan;
			this.dusman = dusman;
		}
	}

	/** yutulan → kayıt */
	private static final Map<LivingEntity, Kayit> KAYITLAR = new IdentityHashMap<>();

	private Yutma() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
	}

	/**
	 * @param tick en uzun süre (yutan {@link #cikar} çağırmazsa bu sürede kendiliğinden çıkar)
	 * @param dusman düşman mı (yalnız kayıt için; ikisi de bastırılır)
	 */
	public static void yut(LivingEntity yutan, LivingEntity yutulan, int tick, boolean dusman) {
		if (!yutulan.isAlive() || KAYITLAR.containsKey(yutulan) || KAYITLAR.containsKey(yutan)) return;
		KAYITLAR.put(yutulan, new Kayit(yutan, yutulan, dusman));
		Dokunulmazlik.ver(yutulan, tick);
		Gorunmezlik.ver(yutulan, tick);
		KitleKontrol.bastir(yutulan, tick);
		Hareket.durdur(yutulan);
		tasi(yutan, yutulan);
	}

	/** Bu birim şu an yutulmuş mu? */
	public static boolean yutulduMu(LivingEntity e) {
		return KAYITLAR.containsKey(e);
	}

	/** Bu yutanın içindeki birim (yoksa null). */
	public static LivingEntity icindeki(LivingEntity yutan) {
		for (Kayit k : KAYITLAR.values()) if (k.yutan == yutan) return k.yutulan;
		return null;
	}

	/** Yutulanı {@code nokta}ya bırakır (dokunulmazlık, görünmezlik ve bastırma kalkar). */
	public static void cikar(LivingEntity yutulan, Vec3 nokta) {
		if (KAYITLAR.remove(yutulan) == null) return;
		Dokunulmazlik.kaldir(yutulan);
		Gorunmezlik.kaldir(yutulan);
		yutulan.removeEffect(MobEffects.INVISIBILITY);
		if (yutulan instanceof ServerPlayer p) AbilityManager.efektYayinla(p, new EfektPayload(EfektPayload.GIZLILIK, p.getId(), 0, 0, 0));
		KitleKontrol.bastirmaKaldir(yutulan);
		if (yutulan.isAlive()) {
			Hareket.yerlestir(yutulan, nokta);
			yutulan.resetFallDistance();
		}
	}

	private static void tasi(LivingEntity yutan, LivingEntity yutulan) {
		Hareket.yerlestir(yutulan, yutan.position());
		yutulan.setDeltaMovement(Vec3.ZERO);
		yutulan.resetFallDistance();
	}

	private static void tick() {
		if (KAYITLAR.isEmpty()) return;
		for (Kayit k : new ArrayList<>(KAYITLAR.values())) {
			if (!k.yutulan.isAlive() || k.yutulan.isRemoved()) {
				KAYITLAR.remove(k.yutulan);
				continue;
			}
			// Süre doldu (yutan bırakmadıysa) ya da yutan öldü/kayboldu: olduğu yere bırak
			if (!k.yutan.isAlive() || k.yutan.isRemoved() || k.yutan.level() != k.yutulan.level() || !Dokunulmazlik.aktif(k.yutulan)) {
				cikar(k.yutulan, k.yutan.position());
				continue;
			}
			tasi(k.yutan, k.yutulan);
		}
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}): yutulanlar bulundukları yere bırakılır. */
	public static void hepsiniTemizle() {
		for (Kayit k : new ArrayList<>(KAYITLAR.values())) cikar(k.yutulan, k.yutan.position());
		KAYITLAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Yutma", com.kuzencraft.sampiyonlar.mac.MacDurumu.NORMAL - 10, b -> hepsiniTemizle(), b -> hepsiniTemizle(), b -> hepsiniTemizle()); } // sıfırlama defteri: KK ve dokunulmazlık temizliğinden önce: yutulanlar bırakılır
}
