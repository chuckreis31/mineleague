package com.kuzencraft.sampiyonlar.mac;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Orman/nehir kaynaklı süreli görüş ({@link Sis}'e tek kanca): hız türbesinin görüşü (öldüren takıma 525 birim), Boşluk
 * yengecinin ölüm enerjisi ve görüş çiçeği (Kimya bölgesi). İki tür kayıt:
 * <ul>
 *   <li><b>Alan</b>: bir takıma bir noktadan, bitişe kadar normal görüş kaynağı (duvar keser ya da kesmez).</li>
 *   <li><b>Açığa çıkarma</b>: bir birim bir takıma bitişe kadar görünür (çalıda da); Sis'e o birimin üstünde duvar
 *       geçen küçük bir kaynak olarak verilir.</li>
 * </ul>
 * Zaman {@link Mac#oyunSuresi} tick'i.
 */
public final class EkGorus {
	private EkGorus() {}

	/** Sis'e verilen kaynak (Sis'in kendi kaynak kaydına çevrilir). */
	public record Kaynak(Vec3 goz, double yaricap, long cali, boolean duvarGecer) {}

	private record Alan(String takim, Vec3 merkez, double yaricap, int bitis, boolean duvarGecer) {}

	private static final List<Alan> ALANLAR = new ArrayList<>();
	/** takım → (varlık kimliği → bitiş tick'i) */
	private static final Map<String, Map<Integer, Integer>> ACIGA = new HashMap<>();

	/** Takıma {@code merkez}den {@code yaricap} blok görüş, {@code bitis} tick'ine kadar. */
	public static void alan(String takim, Vec3 merkez, double yaricap, int bitis, boolean duvarGecer) {
		if (takim == null) return;
		ALANLAR.add(new Alan(takim, merkez, yaricap, bitis, duvarGecer));
	}

	/** Birimi takıma {@code bitis} tick'ine kadar açığa çıkar (daha uzun bir açığa çıkarma varsa o kalır). */
	public static void aciga(String takim, LivingEntity e, int bitis) {
		if (takim == null) return;
		ACIGA.computeIfAbsent(takim, t -> new HashMap<>()).merge(e.getId(), bitis, Math::max);
	}

	/** Bu birim bu takıma açığa çıkarılmış mı (testler için)? */
	public static boolean acigaMi(String takim, LivingEntity e) {
		Map<Integer, Integer> m = ACIGA.get(takim);
		Integer b = m == null ? null : m.get(e.getId());
		return b != null && b > Mac.oyunSuresi();
	}

	/** Bu takımın şu anki ek görüş kaynakları (süresi bitenler atılır). */
	public static List<Kaynak> kaynaklar(MinecraftServer server, String takim) {
		int simdi = Mac.oyunSuresi();
		ALANLAR.removeIf(a -> a.bitis() <= simdi);
		List<Kaynak> l = new ArrayList<>();
		for (Alan a : ALANLAR) if (a.takim().equals(takim)) l.add(new Kaynak(a.merkez(), a.yaricap(), 0, a.duvarGecer()));
		l.addAll(Gozetleme.kaynaklar(takim)); // sahip olunan gözetleme noktaları (süresi sahiplikle biter)
		Map<Integer, Integer> m = ACIGA.get(takim);
		if (m != null) {
			m.values().removeIf(b -> b <= simdi);
			var level = VadiNoktalari.seviye(server);
			for (int id : m.keySet()) {
				Entity e = level.getEntity(id);
				if (e instanceof LivingEntity le && le.isAlive()) l.add(new Kaynak(le.position().add(0, 0.5, 0), 1.5, Cali.kimlik(le), true));
			}
		}
		return l;
	}

	public static void temizle() {
		ALANLAR.clear();
		ACIGA.clear();
	}
}
