package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Yığınlı süreli hasar (LoL kanama / yanma yığınları; ör. Kanlı Balta'nın Kanama'sı). Her (kaynak, ad) çifti bir hedefte
 * en fazla {@code maks} yığın taşır; her uygulama yığın ekler ve süreyi yeniler. Her {@code aralik} tick'te yığın sayısı ×
 * yığın başı hasar, ek (proc) hasar olarak verilir: isabet etkisi tetiklemez ama öldürme/asist sayılır.
 * İsteğe bağlı görsel: hedefte {@link GorselEfekt#varlik} (boyut = yığın sayısı).
 */
public final class Kanama {
	private static final class Yigin {
		ServerPlayer kaynak;
		int adet, kalan, sayac, aralik, gorselStil, gorselId;
		double tikHasari;
		Hasar.Tur tur;
	}

	private record Anahtar(ServerPlayer kaynak, String ad) {}

	private static final Map<LivingEntity, Map<Anahtar, Yigin>> YIGINLAR = new HashMap<>();

	/** Okuma (Ar-Ge 23 A1, {@code stat/EtkiListesi}): hedefteki bir yığın grubu. */
	public record Gorunum(String ad, int adet, int kalan, Hasar.Tur tur) {}

	/** Okuma: hedefteki bütün süreli hasar yığınları (kaynak başına ayrı). */
	public static java.util.List<Gorunum> yiginlar(LivingEntity hedef) {
		Map<Anahtar, Yigin> m = YIGINLAR.get(hedef);
		if (m == null || m.isEmpty()) return java.util.List.of();
		java.util.List<Gorunum> l = new java.util.ArrayList<>();
		for (Map.Entry<Anahtar, Yigin> en : m.entrySet()) {
			Yigin y = en.getValue();
			if (y.adet > 0 && y.kalan > 0) l.add(new Gorunum(en.getKey().ad(), y.adet, y.kalan, y.tur));
		}
		return l;
	}

	private Kanama() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
	}

	/**
	 * Yığın ekler ve süreyi yeniler.
	 * @param ekle         eklenecek yığın (en fazla {@code maks}'a kadar)
	 * @param sure         süre (tick); her uygulamada yenilenir
	 * @param aralik       hasar aralığı (tick)
	 * @param yiginBasiTik bir yığının her aralıkta verdiği LoL hasarı (son uygulamadaki değer geçerli)
	 * @param gorselStil   0 = görsel yok
	 * @return yeni yığın sayısı
	 */
	public static int uygula(ServerPlayer kaynak, LivingEntity hedef, String ad, int ekle, int maks, int sure, int aralik,
			double yiginBasiTik, Hasar.Tur tur, int gorselStil) {
		if (!hedef.isAlive() || ekle <= 0) return yigin(hedef, kaynak, ad);
		Yigin y = YIGINLAR.computeIfAbsent(hedef, x -> new HashMap<>()).computeIfAbsent(new Anahtar(kaynak, ad), x -> new Yigin());
		int once = y.adet;
		y.kaynak = kaynak;
		y.adet = Math.min(maks, y.adet + ekle);
		y.kalan = sure;
		y.aralik = Math.max(1, aralik);
		y.tikHasari = yiginBasiTik;
		y.tur = tur;
		y.gorselStil = gorselStil;
		if (gorselStil != 0 && hedef.level() instanceof ServerLevel level && (y.adet != once || y.gorselId == 0)) {
			if (y.gorselId != 0) GorselEfekt.bitir(level, y.gorselId, hedef.position());
			y.gorselId = GorselEfekt.varlik(level, gorselStil, hedef, y.adet, sure);
		}
		return y.adet;
	}

	/** Hedefteki yığın sayısı (bu kaynak ve ad için). */
	public static int yigin(LivingEntity hedef, ServerPlayer kaynak, String ad) {
		Map<Anahtar, Yigin> m = YIGINLAR.get(hedef);
		Yigin y = m == null ? null : m.get(new Anahtar(kaynak, ad));
		return y == null ? 0 : y.adet;
	}

	/** Kalan süre (tick). */
	public static int kalan(LivingEntity hedef, ServerPlayer kaynak, String ad) {
		Map<Anahtar, Yigin> m = YIGINLAR.get(hedef);
		Yigin y = m == null ? null : m.get(new Anahtar(kaynak, ad));
		return y == null ? 0 : y.kalan;
	}

	/** Yığınları siler. */
	public static void temizle(LivingEntity hedef, ServerPlayer kaynak, String ad) {
		Map<Anahtar, Yigin> m = YIGINLAR.get(hedef);
		if (m == null) return;
		Yigin y = m.remove(new Anahtar(kaynak, ad));
		if (y != null) gorselBitir(hedef, y);
	}

	private static void gorselBitir(LivingEntity hedef, Yigin y) {
		if (y.gorselId != 0 && hedef.level() instanceof ServerLevel level) GorselEfekt.bitir(level, y.gorselId, hedef.position());
		y.gorselId = 0;
	}

	private static void tick() {
		List<Runnable> hasarlar = new ArrayList<>();
		Iterator<Map.Entry<LivingEntity, Map<Anahtar, Yigin>>> it = YIGINLAR.entrySet().iterator();
		while (it.hasNext()) {
			var en = it.next();
			LivingEntity e = en.getKey();
			if (!e.isAlive() || e.isRemoved()) {
				it.remove();
				continue;
			}
			Iterator<Yigin> yi = en.getValue().values().iterator();
			while (yi.hasNext()) {
				Yigin y = yi.next();
				y.kalan--;
				if (++y.sayac % y.aralik == 0 && y.kaynak != null) {
					ServerPlayer k = y.kaynak;
					double h = y.adet * y.tikHasari;
					Hasar.Tur tur = y.tur;
					hasarlar.add(() -> Hasar.procHasar(k, e, h, tur));
				}
				if (y.kalan <= 0) {
					gorselBitir(e, y);
					yi.remove();
				}
			}
			if (en.getValue().isEmpty()) it.remove();
		}
		// Hasar olayları haritayı değiştirebilir (ölüm, yeni yığın): döngüden sonra
		hasarlar.forEach(Runnable::run);
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}) ve sunucu kapanışı: bütün yığınlar (kanama, zehir...) silinir. */
	public static void hepsiniTemizle() {
		YIGINLAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Kanama", Kanama::hepsiniTemizle); } // sıfırlama defteri
}
