package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.client.GorunumAyari;
import com.kuzencraft.sampiyonlar.client.TakimRengi;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Kameraya çok yakın dost gövdesi yarı saydam (Ar-Ge 27, kullanıcı kararı §3.3): birinci şahısta ≈2 blok içindeki dost
 * şampiyon ve dost minyon, mesafeyle yumuşak geçişle saydamlaşır ({@code gorunum.json → gosterge → mcYakinDost*}); düşman
 * hep katı. Ayar {@code GorunumAyari.yakinDostSaydam} (varsayılan açık). Üçüncü şahısta ve izleyicide (kamera başka
 * varlıkta, izleyici kipi) uygulanmaz. Saydamlık çizim durumu çıkarılırken hesaplanır ({@link #alfa(Entity)}), çizimde
 * durumdan okunur ({@link #alfa(EntityRenderState)}): şampiyon modeli {@link ModelKatmani}, minyon {@code MinyonRenderer}.
 * Çizim türü vanilyanın saydam varlık türü ({@code entityTranslucent}; kendini F5'te hayalet görme ve çalıdaki dost aynı yolu
 * kullanır). Eldeki eşya (şampiyon silahı dahil) aynı saydamlıkla çizilir ({@link SaydamEsya}). Can çubuğu ve ad
 * saydamlaşmaz.
 */
public final class YakinDost {
	private static final double TAM = com.kuzencraft.sampiyonlar.client.efekt.GostergeYerlesimi.ayar("mcYakinDostTam");
	private static final double EN_YAKIN = com.kuzencraft.sampiyonlar.client.efekt.GostergeYerlesimi.ayar("mcYakinDostEnYakin");
	private static final float EN_AZ = (float) com.kuzencraft.sampiyonlar.client.efekt.GostergeYerlesimi.ayar("mcYakinDostAlfa");
	/** Çizim durumu → saydamlık (yalnız < 1 olanlar; durum nesnesi atılınca kendiliğinden düşer). */
	private static final Map<EntityRenderState, Float> DURUM = new WeakHashMap<>();
	/** Testler: son hesaplanan saydam gövde sayısı (birikir). */
	public static volatile int saydamCizilen;

	private YakinDost() {}

	/** Bu varlık şu an kaç saydam çizilmeli (1 = katı)? Çizim durumu çıkarılırken çağrılır. */
	public static float alfa(Entity e) {
		if (!GorunumAyari.get().yakinDostSaydam) return 1;
		Minecraft mc = Minecraft.getInstance();
		Player ben = mc.player;
		if (ben == null || e == ben || ben.isSpectator() || mc.getCameraEntity() != ben || !mc.options.getCameraType().isFirstPerson()) return 1;
		if (!dost(e, ben)) return 1;
		Vec3 kamera = mc.gameRenderer.mainCamera().position();
		AABB kutu = e.getBoundingBox();
		double dx = Math.max(Math.max(kutu.minX - kamera.x, 0), kamera.x - kutu.maxX);
		double dy = Math.max(Math.max(kutu.minY - kamera.y, 0), kamera.y - kutu.maxY);
		double dz = Math.max(Math.max(kutu.minZ - kamera.z, 0), kamera.z - kutu.maxZ);
		return alfa(Math.sqrt(dx * dx + dy * dy + dz * dz));
	}

	/** Kutuya uzaklıktan saydamlık: {@code mcYakinDostTam}'dan uzakta 1, {@code mcYakinDostEnYakin}'da en az; arası yumuşak. */
	public static float alfa(double uzak) {
		if (uzak >= TAM) return 1;
		double t = Math.max(0, Math.min(1, (uzak - EN_YAKIN) / (TAM - EN_YAKIN)));
		t = t * t * (3 - 2 * t);
		return (float) (EN_AZ + (1 - EN_AZ) * t);
	}

	/** Dost mu: şampiyon takımı (Vadi takımı göreli; değilse aynı takım), minyon tarafı. */
	static boolean dost(Entity e, Player ben) {
		if (e instanceof Minyon m) return TakimRengi.dost(m.mavi());
		if (!(e instanceof Player p) || p.getTeam() == null) return false;
		String t = p.getTeam().getName();
		if (com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI.equals(t) || com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI.equals(t)) {
			return TakimRengi.dost(t);
		}
		return p.getTeam() == ben.getTeam();
	}

	/** Durum çıkarılırken: saydamlığı duruma bağla (1 ise bağı kaldır). */
	public static float yaz(Entity e, EntityRenderState s) {
		float a = alfa(e);
		if (a < 0.999F) {
			DURUM.put(s, a);
			saydamCizilen++;
			// Eldeki eşya da (çağıran silahı ele koyduktan sonra gelir): gövde saydamken silah katı kalmasın
			if (s instanceof ArmedEntityRenderState eller) {
				SaydamEsya.soldur(eller.rightHandItemState, a);
				SaydamEsya.soldur(eller.leftHandItemState, a);
			}
		} else {
			DURUM.remove(s);
		}
		return a;
	}

	/** Görünmez (hayalet) gövdede: saydamlık bağını kaldır (çizim kendi hayalet yolundan gider). */
	public static void sil(EntityRenderState s) {
		DURUM.remove(s);
	}

	/** Çizimde: durumun saydamlığı (yoksa 1). */
	public static float alfa(EntityRenderState s) {
		Float a = DURUM.get(s);
		return a == null ? 1 : a;
	}

	/** Saydamlıktan beyaz ton (ARGB). */
	public static int renk(float alfa) {
		return Math.round(Math.max(0, Math.min(1, alfa)) * 255) << 24 | 0xFFFFFF;
	}
}
