package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Hareketsiz bırakan kitle kontrolü bir kez savuşturma (LoL "immobilize"e bağışıklık; Deli Hekim'in pasifi). Sersemletme,
 * kökleme ve havaya kaldırma uygulanmadan önce {@link KitleKontrol} buraya sorar; bir savuşturucu true dönerse etki hiç
 * uygulanmaz (savuşturucu kendi bedelini — can, bekleme — kendisi işler). Yavaşlatma, susturma, büyüleme, korku ve
 * bastırma etkilenmez. Büyü kalkanı ({@link KitleKontrol#bagisikMi}) önce gelir.
 */
public final class KkSavma {
	/** @param kaynak kitle kontrolü uygulayan (bilinmiyorsa null) */
	public interface Savusturucu {
		boolean savustur(LivingEntity hedef, Entity kaynak);
	}

	private static final List<Savusturucu> SAVUSTURUCULAR = new ArrayList<>();

	private KkSavma() {}

	public static void ekle(Savusturucu s) {
		SAVUSTURUCULAR.add(s);
	}

	/** Bu hareketsizleştirme savuşturuldu mu? (true → uygulama) */
	public static boolean savustur(LivingEntity hedef, Entity kaynak) {
		for (Savusturucu s : SAVUSTURUCULAR) if (s.savustur(hedef, kaynak)) return true;
		return false;
	}
}
