package com.kuzencraft.sampiyonlar.champion;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * İki aşamalı yetenek (LoL "recast": Kör Keşiş'in Ses Dalgası → Yankılanan Darbe gibi). İlk kullanım başarılı olunca
 * {@link #ac} ile bir tekrar penceresi açılır; pencere açıkken yetenek beklemedeyken de basılabilir
 * ({@code Champion.tekrarKullanilabilir} → {@link #acik}) ve ikinci aşama çalışır. İsteğe bağlı bir hedef (işaretlenen
 * düşman, kalkan verilen dost) pencereyle birlikte tutulur.
 * <p>Pencere oyun saatine göre tutulur (tick gerekmez); şampiyon değişince {@link #temizle}.
 */
public final class IkiAsamali {
	private record Pencere(long bitis, LivingEntity hedef) {}

	private static final Map<UUID, Pencere[]> PENCERELER = new HashMap<>();

	private IkiAsamali() {}

	private static Pencere[] dizi(ServerPlayer p) {
		return PENCERELER.computeIfAbsent(p.getUUID(), x -> new Pencere[4]);
	}

	/** Tekrar penceresini açar. @param hedef ikinci aşamanın hedefi (null olabilir) */
	public static void ac(ServerPlayer p, int slot, int tick, LivingEntity hedef) {
		dizi(p)[slot] = new Pencere(p.level().getGameTime() + tick, hedef);
	}

	public static boolean acik(ServerPlayer p, int slot) {
		return kalan(p, slot) > 0;
	}

	/** Pencerenin kalan süresi (tick; kapalıysa 0). */
	public static int kalan(ServerPlayer p, int slot) {
		Pencere[] d = PENCERELER.get(p.getUUID());
		if (d == null || d[slot] == null) return 0;
		long k = d[slot].bitis() - p.level().getGameTime();
		if (k <= 0) {
			d[slot] = null;
			return 0;
		}
		return (int) k;
	}

	/** Pencereyle tutulan hedef (pencere kapalıysa ya da hedef öldüyse null). */
	public static LivingEntity hedef(ServerPlayer p, int slot) {
		if (!acik(p, slot)) return null;
		LivingEntity h = PENCERELER.get(p.getUUID())[slot].hedef();
		return h != null && h.isAlive() && h.level() == p.level() ? h : null;
	}

	public static void kapat(ServerPlayer p, int slot) {
		Pencere[] d = PENCERELER.get(p.getUUID());
		if (d != null) d[slot] = null;
	}

	public static void temizle(ServerPlayer p) {
		PENCERELER.remove(p.getUUID());
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}): açık bütün ikinci basış pencereleri kapanır. */
	public static void hepsiniTemizle() {
		PENCERELER.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("IkiAsamali", IkiAsamali::hepsiniTemizle); } // sıfırlama defteri
}
