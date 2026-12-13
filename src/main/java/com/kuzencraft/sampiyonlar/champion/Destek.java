package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Destek etkileri: süreli kalkan (sarı kalpler) ve iyileştirme.
 * <p>
 * Kalkan, Minecraft'ın emilim (absorption) canını kullanır. Emilim {@code MAX_ABSORPTION} özniteliğiyle sınırlı
 * olduğu için kalkan süresince bu sınır geçici olarak yükseltilir. Altın elma gibi başka emilim kaynaklarıyla
 * karışmasın diye süre bitince sadece kalkandan kalan kadarı silinir.
 */
public final class Destek {
	private static final Identifier KALKAN_SINIR = Sampiyonlar.id("kalkan_siniri");

	private static final class Kalkan {
		float miktar;
		int kalan;
		/** Kaynağın adı (ör. "icor" = Kan İçen); kalan miktarı sorgulamak için. Boş olabilir. */
		String anahtar = "";
		/** Sönen kalkan: süre boyunca doğrusal azalır, süre bitince 0 (Pençe Eldiveni'nin Hayat Çizgisi). */
		boolean sonen;
	}

	/**
	 * Maç sonu istatistiği için iyileştirmeyi / kalkanı veren şampiyon: yetenek kullanılırken ve şampiyonun tick'inde
	 * {@link AbilityManager} ayarlar; yoksa (eşya, büyü, gecikmeli etki) alanın kendisi sayılır.
	 */
	public static net.minecraft.server.level.ServerPlayer verici;

	/** Bir canlıdaki tüm aktif kalkanlar (birden fazla kaynaktan gelebilir). */
	private static final Map<LivingEntity, List<Kalkan>> KALKANLAR = new HashMap<>();

	private Destek() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
	}

	/** {@code miktar} canlık (2 = 1 kalp) kalkan verir; {@code tick} sonra kalanı silinir. */
	public static void kalkan(LivingEntity e, float miktar, int tick) {
		kalkan(e, miktar, tick, "");
	}

	/** Adlandırılmış kalkan: {@link #kalkanKalan} ile bu kaynaktan ne kadar kaldığı sorulabilir. */
	public static void kalkan(LivingEntity e, float miktar, int tick, String anahtar) {
		kalkan(e, miktar, tick, anahtar, false);
	}

	/** Süre boyunca doğrusal sönen kalkan (LoL "decays over X seconds"). */
	public static void sonenKalkan(LivingEntity e, float miktar, int tick, String anahtar) {
		kalkan(e, miktar, tick, anahtar, true);
	}

	private static void kalkan(LivingEntity e, float miktar, int tick, String anahtar, boolean sonen) {
		if (com.kuzencraft.sampiyonlar.stat.Hasar.gecersiz(miktar, "Destek.kalkan")) return; // NaN emilim kalıcı bozulmadır
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.baglamEngeller(e)) return; // kadro dışı oyuncu maçın birimine kalkan veremez
		if (!e.isAlive() || miktar <= 0) return;
		miktar *= (float) vereninGucu(e); // veren şampiyonun iyileştirme ve kalkan gücü
		miktar = com.kuzencraft.sampiyonlar.stat.EsyaPasifleriBuyucu.destekVerildi(verici, e, miktar, tick); // Somut Mana; Kutsama, Akıntı, Ruh Emme, Yıldız Lütfu
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDestek.destekVerildi(verici, e); // Hayalperest, Kızıl İonia Çizmeleri
		miktar = com.kuzencraft.sampiyonlar.stat.Hasar.olcekle(e, miktar); // LoL değeri → hedefin ölçeği
		var st = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(e);
		if (st != null) miktar *= (float) (1 + st.bonus("iyilesmeGucu")); // Kimya ejderhası: kalkan gücü
		miktar *= (float) com.kuzencraft.sampiyonlar.stat.Runler.iyilestirmeCarpani(e, true); // Canlandırma, Doruk Büyüsü
		miktar *= (float) com.kuzencraft.sampiyonlar.stat.EsyaPasifleriNisanci.kalkanCarpani(e); // Engerek Dişi: zehirliye kalkan zayıf
		if (com.kuzencraft.sampiyonlar.stat.Hasar.gecersiz(miktar, "Destek.kalkan (çarpan sonrası)")) return;
		Kalkan k = new Kalkan();
		k.miktar = miktar;
		k.kalan = tick;
		k.anahtar = anahtar;
		k.sonen = sonen;
		List<Kalkan> liste = KALKANLAR.computeIfAbsent(e, x -> new ArrayList<>());
		liste.add(k);
		sinirAyarla(e, toplam(liste));
		e.setAbsorptionAmount(e.getAbsorptionAmount() + miktar);
		com.kuzencraft.sampiyonlar.mac.MacSonu.iyilestirme(verici, e, miktar);
		com.kuzencraft.sampiyonlar.stat.Runler.kalkanVerildi(e, miktar); // Kalkan Darbesi, Peri
		if (e.level() instanceof ServerLevel level) {
			// Ayak hizasında küçük altın toz (birinci şahısta göze gelmesin)
			level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0xFFD060, 0.7F), e.getX(), e.getY() + 0.15, e.getZ(),
					8, 0.45, 0.05, 0.45, 0);
		}
	}

	/** Var olan bütün kalkanları {@code oran} kadar azaltır (Engerek Dişi'nin Kalkan Kıran'ı). */
	public static void kalkanlariAzalt(LivingEntity e, double oran) {
		List<Kalkan> liste = KALKANLAR.get(e);
		if (liste == null || oran <= 0) return;
		float dusen = 0;
		for (Kalkan k : liste) {
			float d = (float) (k.miktar * Math.min(1, oran));
			k.miktar -= d;
			dusen += d;
		}
		e.setAbsorptionAmount(Math.max(0, e.getAbsorptionAmount() - dusen));
		sinirAyarla(e, toplam(liste));
	}

	/** Bir canlıdaki toplam aktif kalkan (kalan emilim değil, verilen toplam). */
	public static float kalkanToplami(LivingEntity e) {
		List<Kalkan> liste = KALKANLAR.get(e);
		return liste == null ? 0 : toplam(liste);
	}

	/** Bu adla verilmiş kalkanlardan kalan toplam (hedefin ölçeğinde). */
	public static float kalkanKalan(LivingEntity e, String anahtar) {
		List<Kalkan> liste = KALKANLAR.get(e);
		if (liste == null) return 0;
		float t = 0;
		for (Kalkan k : liste) if (k.anahtar.equals(anahtar)) t += k.miktar;
		return t;
	}

	/**
	 * Süreli bonus azami can (LoL "bonus can"; ör. Peri Cadısı'nın Vahşi Büyüme'si). Kazanılan kadar can da dolar; süre
	 * bitince azami can geri iner. Şampiyon oyuncuda istatistik bonusu ({@code "can"}), diğer birimlerde öznitelik.
	 * @param lolMiktar LoL canı (hedefin ölçeğine çevrilir)
	 */
	public static void azamiCanEkle(LivingEntity e, double lolMiktar, int tick, String anahtar) {
		if (com.kuzencraft.sampiyonlar.stat.Hasar.gecersiz(lolMiktar, "Destek.azamiCanEkle")) return;
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.baglamEngeller(e)) return;
		if (!e.isAlive() || lolMiktar <= 0) return;
		var st = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(e);
		if (st != null && e instanceof net.minecraft.server.level.ServerPlayer p) {
			st.geciciEkle("can", anahtar, lolMiktar, tick, p.level().getGameTime());
			// Stat motoru azami canı artırınca aradaki fark kadar can ekler
			com.kuzencraft.sampiyonlar.stat.StatMotoru.uygula(p, st);
			return;
		}
		float miktar = com.kuzencraft.sampiyonlar.stat.Hasar.olcekle(e, lolMiktar);
		GeciciOznitelik.ekle(e, net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH,
				com.kuzencraft.sampiyonlar.Sampiyonlar.id("azami_can_" + anahtar), miktar,
				net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE, tick);
		e.heal(miktar);
	}

	public static void iyilestir(LivingEntity e, float miktar) {
		iyilestir(e, miktar, true);
	}

	/**
	 * Şampiyonun kendi pasif/yetenek can yenilemesi (miktar hedefin ölçeğinde; eskiden doğrudan {@code heal}): ARAM'da şampiyonun
	 * denge çarpanı ({@code aram/denge.json → iyilestirme}; aura kendine iyileştirmeyi azaltmaz) uygulanır
	 * ({@link com.kuzencraft.sampiyonlar.stat.AramDengesi#destekCarpani}). Klasikte çarpan 1: davranış eskisiyle aynı
	 * (eşya/rün çarpanları bu yolda eskiden de yoktu, eklenmedi).
	 */
	public static void kendiniIyilestir(net.minecraft.server.level.ServerPlayer p, float miktar) {
		double c = com.kuzencraft.sampiyonlar.stat.AramDengesi.destekCarpani(p, p, false);
		p.heal(c == 1 ? miktar : (float) (miktar * c));
	}

	/**
	 * @param parcacik false: kalp parçacığı yok (sık tekrarlanan kendine iyileşme, ör. Deli Hekim'in Azami Doz'u: yarım saniyede
	 *                 bir göz hizasında çıkan kalpler birinci şahısta ekranı kapatıyordu)
	 */
	public static void iyilestir(LivingEntity e, float miktar, boolean parcacik) {
		if (com.kuzencraft.sampiyonlar.stat.Hasar.gecersiz(miktar, "Destek.iyilestir")) return; // NaN can kalıcı bozulmadır
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.baglamEngeller(e)) return; // kadro dışı oyuncu maçın birimini iyileştiremez
		if (!e.isAlive() || miktar <= 0) return;
		miktar *= (float) vereninGucu(e); // veren şampiyonun iyileştirme ve kalkan gücü
		miktar = com.kuzencraft.sampiyonlar.stat.EsyaPasifleriBuyucu.destekVerildi(verici, e, miktar, -1); // Somut Mana; Kutsama, Akıntı, Ruh Emme, Yıldız Lütfu
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDestek.destekVerildi(verici, e); // Hayalperest, Kızıl İonia Çizmeleri
		miktar = com.kuzencraft.sampiyonlar.stat.Hasar.olcekle(e, miktar); // LoL değeri → hedefin ölçeği
		miktar *= (float) com.kuzencraft.sampiyonlar.stat.Runler.iyilestirmeCarpani(e); // Canlandırma
		if (com.kuzencraft.sampiyonlar.stat.Hasar.gecersiz(miktar, "Destek.iyilestir (çarpan sonrası)")) return;
		float once = e.getHealth();
		e.heal(miktar);
		com.kuzencraft.sampiyonlar.mac.MacSonu.iyilestirme(verici, e, e.getHealth() - once);
		com.kuzencraft.sampiyonlar.stat.Runler.iyilestirildi(e); // Peri
		if (parcacik && e.level() instanceof ServerLevel level) {
			int adet = Math.max(2, Math.min(10, (int) miktar));
			level.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() * 0.8, e.getZ(), adet, 0.4, 0.3, 0.4, 0);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY(0.5), e.getZ(), 8, 0.4, 0.5, 0.4, 0);
		}
	}

	/**
	 * Veren şampiyonun iyileştirme ve kalkan gücü (LoL "heal and shield power"; eşyaların {@code iyilestirmeGucu}'su): o an
	 * yetenek kodu çalışan ({@link #verici}, {@link Baglam}) şampiyonun verdiği iyileştirme ve kalkan, kendisine de, bu oranda
	 * artar; rakibe giden (hasar bağlamındaki Hayat Çizgisi gibi) artmaz. Canlandırma rünü kendi çarpanıyla
	 * ({@code Runler.iyilestirmeCarpani}) uygulandığı için onun ("run") payı düşülür. Bağlamsız iyileştirme/kalkan (eşya etkini,
	 * eşya tick'i) gücü kendisi uygular (Kurtuluş, Sadakat).
	 */
	private static double vereninGucu(LivingEntity alan) {
		if (verici == null) return 1;
		var st = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(verici);
		if (st == null || alan != verici && KitleKontrol.dusmanMi(verici, alan)) return 1;
		return 1 + Math.max(0, st.bonus("iyilestirmeGucu") - st.kalici("iyilestirmeGucu", "run"));
	}

	private static void tick() {
		Iterator<Map.Entry<LivingEntity, List<Kalkan>>> it = KALKANLAR.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<LivingEntity, List<Kalkan>> en = it.next();
			LivingEntity e = en.getKey();
			List<Kalkan> liste = en.getValue();
			if (!e.isAlive() || e.isRemoved()) {
				sinirAyarla(e, 0);
				it.remove();
				continue;
			}
			// Emilim kırıldıysa (hasar aldıysa) kalkanları da o kadar azalt
			float toplam = toplam(liste);
			float mevcut = e.getAbsorptionAmount();
			if (mevcut < toplam) {
				float eksik = toplam - mevcut;
				for (Kalkan k : liste) {
					float d = Math.min(k.miktar, eksik);
					k.miktar -= d;
					eksik -= d;
					if (eksik <= 0) break;
				}
			}
			boolean degisti = false;
			Iterator<Kalkan> ki = liste.iterator();
			while (ki.hasNext()) {
				Kalkan k = ki.next();
				if (k.sonen && k.kalan > 0 && k.miktar > 0) {
					float azal = k.miktar / k.kalan;
					k.miktar -= azal;
					e.setAbsorptionAmount(Math.max(0, e.getAbsorptionAmount() - azal));
				}
				if (--k.kalan <= 0 || k.miktar <= 0.01F) {
					if (k.miktar > 0) e.setAbsorptionAmount(Math.max(0, e.getAbsorptionAmount() - k.miktar));
					ki.remove();
					degisti = true;
				}
			}
			if (liste.isEmpty()) {
				sinirAyarla(e, 0);
				it.remove();
			} else if (degisti) {
				sinirAyarla(e, toplam(liste));
			}
		}
	}

	private static float toplam(List<Kalkan> liste) {
		float t = 0;
		for (Kalkan k : liste) t += k.miktar;
		return t;
	}

	private static void sinirAyarla(LivingEntity e, float miktar) {
		AttributeInstance inst = e.getAttribute(Attributes.MAX_ABSORPTION);
		if (inst == null) return;
		inst.removeModifier(KALKAN_SINIR);
		if (miktar > 0) {
			inst.addTransientModifier(new AttributeModifier(KALKAN_SINIR, miktar, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}) ve sunucu kapanışı: bütün kalkanlar (emilimiyle) kalkar. */
	public static void hepsiniTemizle() {
		for (LivingEntity e : new ArrayList<>(KALKANLAR.keySet())) {
			sinirAyarla(e, 0);
			e.setAbsorptionAmount(0);
		}
		KALKANLAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Destek", Destek::hepsiniTemizle); } // sıfırlama defteri
}
