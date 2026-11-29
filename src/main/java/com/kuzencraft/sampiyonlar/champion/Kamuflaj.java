package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.network.EfektPayload;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * LoL kamuflajı (wiki Camouflage; Sis Nişancısı'nın Kara Sis Laneti): birim {@link Gorunmezlik} ile gizlenir, ama yakınındaki
 * ({@code acigaMenzil} blok) bir rakip şampiyon ya da kule onu açığa çıkarır; rakip uzaklaşınca yeniden gizlenir. Saldırınca
 * ({@link #boz}) bir süre açıkta kalır. Sis ve istemci çizimi {@link Gorunmezlik}'ten gelir (kule gerçek görüşü de açar).
 * <p>Fark: LoL'de yalnız yakındaki rakip görür; burada yakında rakip varken herkes görür (sis takım başına değil, birim
 * başına karar verir).
 */
public final class Kamuflaj {
	private static final class Kayit {
		long bitis;
		double acigaMenzil;
		long tekrar;
		boolean gizli;
	}

	private static final Map<LivingEntity, Kayit> KAYITLAR = new IdentityHashMap<>();

	private Kamuflaj() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
	}

	/** {@code tick} süre kamuflaj; süren kamuflaj uzar. @param acigaMenzil rakibin açığa çıkardığı mesafe (blok) */
	public static void ver(LivingEntity e, int tick, double acigaMenzil) {
		if (!e.isAlive() || tick <= 0) return;
		Kayit k = KAYITLAR.computeIfAbsent(e, x -> new Kayit());
		k.bitis = Math.max(k.bitis, e.level().getGameTime() + tick);
		k.acigaMenzil = acigaMenzil;
		guncelle(e, k, e.level().getGameTime());
	}

	/** Kamuflaj etkisi altında mı (o an görünür olsa bile)? */
	public static boolean aktif(LivingEntity e) {
		Kayit k = KAYITLAR.get(e);
		return k != null && k.bitis > e.level().getGameTime();
	}

	/** Şu an gizli mi (açığa çıkmamış)? */
	public static boolean gizliMi(LivingEntity e) {
		Kayit k = KAYITLAR.get(e);
		return k != null && k.gizli && Gorunmezlik.aktif(e);
	}

	/** Kamuflaj bozuldu (saldırı): açığa çıkar, {@code tick} sonra (süre bitmediyse) yeniden gizlenir. */
	public static void boz(LivingEntity e, int tick) {
		Kayit k = KAYITLAR.get(e);
		if (k == null) return;
		k.tekrar = e.level().getGameTime() + tick;
		if (k.gizli) aciga(e, k);
	}

	/** Kamuflaj hemen biter (şampiyon bırakıldı): görünür olur. */
	public static void kaldir(LivingEntity e) {
		Kayit k = KAYITLAR.remove(e);
		if (k != null && k.gizli) aciga(e, k);
	}

	/** Bir hasarın kaynağı kamufleyse bozulur (LoL: saldırı ve yetenekler kamuflajı bozar). */
	public static void hasarVerdi(Entity kaynak, int tick) {
		if (kaynak instanceof LivingEntity e && KAYITLAR.containsKey(e)) boz(e, tick);
	}

	private static void tick() {
		if (KAYITLAR.isEmpty()) return;
		for (Iterator<Map.Entry<LivingEntity, Kayit>> it = KAYITLAR.entrySet().iterator(); it.hasNext();) {
			var g = it.next();
			LivingEntity e = g.getKey();
			Kayit k = g.getValue();
			long simdi = e.level().getGameTime();
			if (!e.isAlive() || e.isRemoved() || simdi >= k.bitis) {
				if (k.gizli) aciga(e, k);
				it.remove();
				continue;
			}
			guncelle(e, k, simdi);
		}
	}

	private static void guncelle(LivingEntity e, Kayit k, long simdi) {
		boolean acik = simdi < k.tekrar || rakipYakin(e, k.acigaMenzil);
		if (acik && k.gizli) aciga(e, k);
		else if (!acik && !k.gizli) {
			k.gizli = true;
			Gorunmezlik.ver(e, (int) (k.bitis - simdi));
		}
	}

	private static void aciga(LivingEntity e, Kayit k) {
		k.gizli = false;
		Gorunmezlik.kaldir(e);
		e.removeEffect(MobEffects.INVISIBILITY);
		if (e instanceof ServerPlayer p) AbilityManager.efektYayinla(p, new EfektPayload(EfektPayload.GIZLILIK, p.getId(), 0, 0, 0));
	}

	/** Menzildeki rakip şampiyon (oyuncu ya da kukla) ya da kule. */
	private static boolean rakipYakin(LivingEntity e, double r) {
		AABB kutu = e.getBoundingBox().inflate(r, 3, r);
		for (LivingEntity x : e.level().getEntitiesOfClass(LivingEntity.class, kutu, x -> x != e && x.isAlive())) {
			if (!(x instanceof ServerPlayer || x instanceof Kukla || x instanceof com.kuzencraft.sampiyonlar.mac.Kule)) continue;
			if (x.isSpectator() || x.isAlliedTo(e) || e.isAlliedTo(x)) continue;
			double dx = x.getX() - e.getX(), dz = x.getZ() - e.getZ();
			if (dx * dx + dz * dz <= r * r) return true;
		}
		return false;
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}): bütün kamuflajlar biter, gizlenenler görünür olur. */
	public static void hepsiniTemizle() {
		for (var g : new ArrayList<>(KAYITLAR.entrySet())) {
			if (g.getValue().gizli) aciga(g.getKey(), g.getValue());
		}
		KAYITLAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Kamuflaj", com.kuzencraft.sampiyonlar.mac.MacDurumu.NORMAL - 5, b -> hepsiniTemizle(), b -> hepsiniTemizle(), b -> hepsiniTemizle()); } // sıfırlama defteri: görünmezlikten önce: açığa çıkarır
}
