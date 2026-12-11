package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.network.EfektPayload;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * LoL görünmezliği (wiki Invisibility): birim rakiplerine görünmez; yalnız <b>Gerçek Görüş</b> açığa çıkarır (kule alanı).
 * Savaş sisi ({@code mac/Sis}) görünmez rakibi o takımın istemcilerine hiç göndermez (hilesiz); Kâhin Merceği yalnız
 * siluetini gösterir. İstemcide çizim {@link EfektPayload#GIZLILIK} ile kapanır; gerçek görüşle açığa çıkınca
 * {@link EfektPayload#ACIGA} gelir. Kamuflaj (yakındaki rakip şampiyonun açtığı) bizde yok.
 * <p>Yeni bir görünmezlik yeteneği {@link #ver} çağırsın (yalnız vanilla görünmezlik iksiri etkisi sis için sayılmaz:
 * Kılıç Ustası'nın Alfa Saldırısı görünmez değil, hedef alınamazdır — {@link Dokunulmazlik}).
 */
public final class Gorunmezlik {
	private static final Map<UUID, Long> BITIS = new ConcurrentHashMap<>();

	private Gorunmezlik() {}

	/** Oyuncu {@code tick} süre görünmez olur (vanilla etki + istemci çizimi + sis). */
	public static void ver(ServerPlayer p, int tick) {
		p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, tick, 0, false, false, true));
		AbilityManager.efektYayinla(p, new EfektPayload(EfektPayload.GIZLILIK, p.getId(), 0, 0, tick));
		BITIS.merge(p.getUUID(), p.level().getGameTime() + tick, Math::max);
	}

	/** Oyuncu olmayan birim (kukla; testler) {@code tick} süre görünmez olur. */
	public static void ver(LivingEntity e, int tick) {
		if (e instanceof ServerPlayer p) {
			ver(p, tick);
			return;
		}
		e.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, tick, 0, false, false, true));
		BITIS.merge(e.getUUID(), e.level().getGameTime() + tick, Math::max);
	}

	public static void kaldir(LivingEntity e) {
		BITIS.remove(e.getUUID());
	}

	/** Görünmezliği hemen bozar (saldırınca açığa çıkma: Bulut Maymunu'nun Savaşçı Hilekâr'ı). Görünmez değilse bir şey yapmaz. */
	public static void boz(ServerPlayer p) {
		if (BITIS.remove(p.getUUID()) == null) return;
		p.removeEffect(MobEffects.INVISIBILITY);
		AbilityManager.efektYayinla(p, new EfektPayload(EfektPayload.GIZLILIK, p.getId(), 0, 0, 0));
	}

	/** Şu an görünmez mi? */
	public static boolean aktif(LivingEntity e) {
		Long b = BITIS.get(e.getUUID());
		if (b == null) return false;
		if (e.level().getGameTime() >= b || !e.isAlive()) {
			BITIS.remove(e.getUUID());
			return false;
		}
		return true;
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}). */
	public static void hepsiniTemizle() {
		BITIS.clear();
	}

	/**
	 * {@code bakan} bu birimi görünmezlik yüzünden göremiyor mu (hedef alamaz)? Vanilla görünmezlik (takım arkadaşı görür)
	 * + LoL gerçek görüşü: {@link #ver} ile görünmez olan birim, bakanın takımının kule alanındaysa ({@code Sis.gercekGorus})
	 * görülür ve seçilebilir ({@code Hedefleme.secilebilir}, {@code OtomatikSaldiri.hedefOlabilir}).
	 */
	public static boolean gizliMi(ServerPlayer bakan, LivingEntity e) {
		if (!e.isInvisibleTo(bakan)) return false;
		if (!aktif(e)) return true;
		String takim = Takimlar.takimi(bakan);
		return takim == null || !com.kuzencraft.sampiyonlar.mac.Sis.gercekGorus(takim, e);
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Gorunmezlik", Gorunmezlik::hepsiniTemizle); } // sıfırlama defteri
}
