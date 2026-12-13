package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityProcessor;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vadi yerleşim alanındaki varlıklar (Fable 2 F14/F16; kullanıcı kararı 21 Kasım 2026: varlıklar silinmesin, Vadi alanının
 * dışına itilsin). Her varlığın işi {@link #islem}:
 * <ul>
 *   <li><b>{@link Islem#TASI}</b> (canlılar): hayvan, köylü / gezgin tüccar, golem, evcil ya da sahipli, adlandırılmış, kalıcı
 *       ({@code persistenceRequired}), tasmalı yaratık; adlı / kalıcı düşman da. Alanın en yakın kenarının dışında güvenli
 *       zemine ({@link #guvenliYer}: katı blok üstü, sıvı yok, gövdesi kadar boşluk) taşınır, orada kalır.</li>
 *   <li><b>{@link Islem#YEDEKLE}</b> (yere / bloğa bağlı süs ve araçlar): eşya çerçevesi, tablo, zırh askısı, kayık, vagon
 *       (sandıklı dahil), görüntü / etkileşim / işaretçi varlıkları, başka modların canlı olmayan varlıkları; kovadan bırakılmış
 *       ya da adlı su canlıları (karada yaşamaz). Tam verisiyle {@link Yedek}'e yazılır, {@code /vadi yerlesim kaldir}'da
 *       eski yerine geri konur. Gerekçe: bunlar asıldıkları duvar / durdukları ray olmadan dışarıda yaşamaz (çerçeve ve tablo
 *       düşüp eşyaya döner); yedek, blokları gibi onları da yerleşimden önceki hâline getirir.</li>
 *   <li><b>{@link Islem#SIL}</b>: yerdeki eşyalar, deneyim, mermi, düşen blok gibi geçici varlıklar; adsız ve sahipsiz düşman
 *       yaratık, yarasa, yabani su canlısı, açılmamış iskelet tuzağı; tasma düğümü; modun kendi birimleri.</li>
 * </ul>
 * Maçta alanda bulunan yabancı yaratıklara da aynı kural uygulanır ({@code VadiAlaniSunucu}; Ar-Ge 18 F); orada yedek
 * olmadığından {@link Islem#YEDEKLE} yerinde kalır.
 * Oyuncular burada değil ({@link Insaci#kenaraTasi}).
 */
public final class AlanVarliklari {
	private AlanVarliklari() {}

	public enum Islem { DOKUNMA, SIL, TASI, YEDEKLE }

	/** Güvenli yer bulunamazsa hedef bu kadar kez dışarı kaydırılır; sonuncusunda yüzeyin en üstüne konur. */
	public static final int SON_DENEME = 5;
	/** Her denemede hedef bu kadar blok daha dışarıda. */
	private static final int DENEME_ADIMI = 12;
	/** Hedef sütunun çevresinde aranan kare (yarıçap). */
	private static final int ARAMA = 10;

	/** Varlığın yerleşimde ne olacağı. */
	public static Islem islem(Entity e) {
		if (e instanceof Player) return Islem.DOKUNMA;
		String ad = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace();
		if (Sampiyonlar.MOD_ID.equals(ad)) return Islem.SIL; // maçın kendi birimleri (minyon, kukla, totem...)
		if (e instanceof LeashFenceKnotEntity) return Islem.SIL;
		if (e instanceof BlockAttachedEntity || e instanceof ArmorStand || e instanceof VehicleEntity || e instanceof Display
				|| e instanceof Interaction || e instanceof Marker) return Islem.YEDEKLE;
		if (e instanceof Mob m) {
			if (m instanceof WaterAnimal || m instanceof Bucketable) return korunur(m) ? Islem.YEDEKLE : Islem.SIL;
			if (korunur(m)) return Islem.TASI;
			if (m instanceof Enemy || m instanceof AmbientCreature) return Islem.SIL;
			if (m instanceof SkeletonHorse at && at.isTrap()) return Islem.SIL; // dışarı taşınsa orada açılırdı
			return Islem.TASI; // hayvan, köylü, golem...
		}
		if (e instanceof LivingEntity) return Islem.TASI; // başka modun canlısı
		// Canlı olmayan: vanilyanın geçici varlıkları silinir, başka modunkiler (mobilya, oturak...) yedeğe
		return "minecraft".equals(ad) ? Islem.SIL : Islem.YEDEKLE;
	}

	/** Adlandırılmış, kalıcı, sahipli / evcil, tasmalı ya da tüccar: hiçbir kuralda silinmez. */
	public static boolean korunur(Entity e) {
		if (e.hasCustomName()) return true;
		if (e instanceof OwnableEntity o && o.getOwnerReference() != null) return true;
		if (e instanceof AbstractHorse h && h.isTamed()) return true;
		if (e instanceof AbstractVillager) return true;
		if (e instanceof Bucketable b && b.fromBucket()) return true;
		if (e instanceof Leashable l && l.isLeashed()) return true;
		return e instanceof Mob m && m.isPersistenceRequired();
	}

	/** Birinin yaratığı: adlandırılmış, sahipli, kovadan bırakılmış ya da tasmalı ({@link #korunur}'un dar hâli). */
	static boolean birinin(Entity e) {
		return e.hasCustomName() || e instanceof OwnableEntity o && o.getOwnerReference() != null
				|| e instanceof Bucketable b && b.fromBucket() || e instanceof Leashable l && l.isLeashed();
	}

	// --- Taşıma ------------------------------------------------------------------------------------------------------------

	/**
	 * Varlığın (dünya x, z) taşınacağı sütun: alan kutusunun en yakın kenarının dışında (yamacın da ötesinde), kenara dik;
	 * dünya sınırının dışına düşen kenar atlanır. {@code deneme} arttıkça hedef {@link #DENEME_ADIMI} blok daha dışarıda.
	 */
	public static int[] hedefSutun(ServerLevel level, VadiYerlesimi yer, double x, double z, int deneme) {
		BoundingBox a = yer.alan();
		int pay = Insaci.YAMAC_EN_COK + 6 + DENEME_ADIMI * deneme;
		double x0 = a.minX() - pay, x1 = a.maxX() + 1 + pay, z0 = a.minZ() - pay, z1 = a.maxZ() + 1 + pay;
		double[] uzak = {x - a.minX(), a.maxX() + 1 - x, z - a.minZ(), a.maxZ() + 1 - z};
		double[][] hedef = {{x0, z}, {x1, z}, {x, z0}, {x, z1}};
		Integer[] sira = {0, 1, 2, 3};
		java.util.Arrays.sort(sira, (p, q) -> Double.compare(uzak[p], uzak[q]));
		var sinir = level.getWorldBorder();
		for (int i : sira) {
			if (sinir.isWithinBounds(hedef[i][0], hedef[i][1])) return new int[] {Mth.floor(hedef[i][0]), Mth.floor(hedef[i][1])};
		}
		return new int[] {Mth.floor(hedef[sira[0]][0]), Mth.floor(hedef[sira[0]][1])};
	}

	/** Sütun Vadi'nin dışında mı (maske, yamaç ve sınır halkasından uzak)? */
	public static boolean disarida(VadiYerlesimi yer, int x, int z) {
		int lx = x - yer.kx(), lz = z - yer.kz();
		return !yer.maskedeYerel(lx, lz) && VadiMaskesi.uzaklik(yer.tanim(), lx, lz) > Insaci.YAMAC_EN_COK + 2;
	}

	/**
	 * Hedef sütunun çevresinde ({@link #ARAMA}) varlığın duracağı güvenli yer: Vadi'nin dışında, katı ve üstü sağlam bloğun
	 * üstünde (sıvı, ateş, magma değil), gövdesi kadar boşluk, sıvısız. Yalnız yüklü parçalara bakılır (hedef sütunun parçası
	 * yüklü olmalı). {@code zorla}: bulunamazsa hedef sütunun en üstü (su yüzeyi de olabilir). @return yer ya da null
	 */
	public static Vec3 guvenliYer(ServerLevel level, VadiYerlesimi yer, Entity e, int hx, int hz, boolean zorla) {
		List<int[]> adaylar = new ArrayList<>();
		for (int dz = -ARAMA; dz <= ARAMA; dz++) for (int dx = -ARAMA; dx <= ARAMA; dx++) adaylar.add(new int[] {hx + dx, hz + dz, dx * dx + dz * dz});
		adaylar.sort((p, q) -> Integer.compare(p[2], q[2]));
		var boyut = e.getDimensions(e.getPose());
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int[] a : adaylar) {
			int x = a[0], z = a[1];
			if (!hazir(level, x >> 4, z >> 4) || !disarida(yer, x, z)) continue;
			if (!level.getWorldBorder().isWithinBounds(x + 0.5, z + 0.5)) continue;
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			if (y <= level.getMinY() || y >= level.getMaxY() - 2) continue;
			BlockState alt = level.getBlockState(p.set(x, y - 1, z));
			if (!alt.getFluidState().isEmpty() || !alt.isFaceSturdy(level, p, Direction.UP) || alt.is(BlockTags.FIRE)
					|| alt.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)) continue;
			boolean bos = true;
			for (int dy = 0; dy < Math.max(2, Mth.ceil(boyut.height())); dy++) {
				BlockState st = level.getBlockState(p.set(x, y + dy, z));
				if (!st.getFluidState().isEmpty() || st.is(BlockTags.FIRE)) bos = false;
			}
			if (!bos) continue;
			AABB kutu = boyut.makeBoundingBox(x + 0.5, y, z + 0.5);
			if (!level.noCollision(e, kutu)) continue;
			return new Vec3(x + 0.5, y, z + 0.5);
		}
		if (!zorla || !hazir(level, hx >> 4, hz >> 4)) return null;
		return new Vec3(hx + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, hx, hz), hz + 0.5);
	}

	/** Varlık konacak parçanın bileti için yarıçap: merkez parça varlık tick'i alır ({@link #hazir}). */
	public static final int BILET_YARICAPI = 2;

	/**
	 * Parça varlık konmaya hazır mı: yüklü, varlıkları yüklenmiş ve varlık tick'i alıyor (yalnız FULL parçaya konan varlık gizli
	 * bölüme girip kayboluyordu: YerlesimTest). Bilet {@link #BILET_YARICAPI} ile istenir.
	 */
	public static boolean hazir(ServerLevel level, int cx, int cz) {
		return level.getChunkSource().getChunkNow(cx, cz) != null && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(cx, cz))
				&& level.isPositionEntityTicking(new BlockPos(cx << 4, level.getMinY(), cz << 4));
	}

	/** Alanın dışına taşınacak varlık ve denemesi (hedef parçası yüklendikçe tick'lere yayılır). */
	public static final class Tasinan {
		public final Entity e;
		final double x, z;
		int deneme;
		/** Hedef parçasını bekleyen tick sayısı. */
		public int bekleme;

		public Tasinan(Entity e) {
			this.e = e;
			this.x = e.getX();
			this.z = e.getZ();
		}

		/** İlk denemenin hedef parçası (bilet önceden istensin). */
		public int[] ilkHedef(ServerLevel level, VadiYerlesimi yer) {
			return hedefSutun(level, yer, x, z, 0);
		}
	}

	public enum Sonuc { TASINDI, BEKLE, GITTI }

	/**
	 * Bir taşıma adımı: hedef parçası (varlıklarıyla) hazırsa güvenli yer aranır, yoksa hedef dışarı kaydırılır; son denemede
	 * yüzeyin en üstü. {@code bilet}: hazır olmayan hedef parçası için çağrılır (yükletsin). @return sonuç
	 */
	public static Sonuc dene(ServerLevel level, VadiYerlesimi yer, Tasinan t, java.util.function.BiConsumer<Integer, Integer> bilet) {
		if (t.e.isRemoved() || t.e.level() != level) return Sonuc.GITTI;
		while (true) {
			int[] h = hedefSutun(level, yer, t.x, t.z, t.deneme);
			int cx = h[0] >> 4, cz = h[1] >> 4;
			if (!hazir(level, cx, cz)) {
				bilet.accept(cx, cz);
				t.bekleme++;
				return Sonuc.BEKLE;
			}
			Vec3 p = guvenliYer(level, yer, t.e, h[0], h[1], t.deneme >= SON_DENEME);
			if (p != null) {
				tasi(t.e, p);
				return Sonuc.TASINDI;
			}
			t.deneme++;
		}
	}

	/** Varlığı (binek / yolcu bağı ve alandaki çite bağlı tasması çözülerek) verilen yere taşır. */
	public static void tasi(Entity e, Vec3 p) {
		if (e.isPassenger()) e.stopRiding();
		e.ejectPassengers();
		if (e instanceof Leashable l && l.isLeashed() && l.getLeashHolder() instanceof LeashFenceKnotEntity) l.dropLeash(); // çit alanda kalıyor: tasma eşya olarak düşer
		e.teleportTo(p.x, p.y, p.z);
		e.setDeltaMovement(Vec3.ZERO);
		e.resetFallDistance();
		if (e instanceof Mob m) m.getNavigation().stop();
		Sampiyonlar.LOGGER.info("Vadi yerleşimi: {} alanın dışına taşındı ({} {} {})", e.getType(), Mth.floor(p.x), Mth.floor(p.y), Mth.floor(p.z));
	}

	// --- Yedek -------------------------------------------------------------------------------------------------------------

	/** Varlığın tam verisi (yolcuları önce indirilir; yolcular kendi kuralıyla ele alınır). @return etiket ya da null (kaydedilemez) */
	public static CompoundTag kaydet(Entity e) {
		if (e.isPassenger()) e.stopRiding();
		e.ejectPassengers();
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, e.registryAccess());
		return e.saveAsPassenger(out) ? out.buildResult() : null;
	}

	/** Yedekteki varlığı dünyaya geri koyar (aynı kimlik dünyada varsa yeni kimlikle). @return konulan varlık ya da null */
	public static Entity geriKoy(ServerLevel level, CompoundTag t) {
		Entity e = EntityType.loadEntityRecursive(t.copy(), level, new EntitySpawnRequest(EntitySpawnReason.LOAD, false), EntityProcessor.NOP);
		if (e == null) {
			Sampiyonlar.LOGGER.warn("Vadi yerleşimi: yedekteki varlık okunamadı ({})", t.getStringOr("id", "?"));
			return null;
		}
		boolean konuldu = level.tryAddFreshEntityWithPassengers(e);
		if (!konuldu) {
			e.setUUID(UUID.randomUUID());
			konuldu = level.tryAddFreshEntityWithPassengers(e);
		}
		if (konuldu && level.getEntity(e.getUUID()) == null) Sampiyonlar.LOGGER.warn("Vadi yerleşimi: geri konan {} dünyada görünmüyor", e.getType());
		Sampiyonlar.LOGGER.debug("Vadi yerleşimi: yedekteki {} geri kondu ({} {} {}): {}", e.getType(), Mth.floor(e.getX()), Mth.floor(e.getY()),
				Mth.floor(e.getZ()), konuldu);
		return konuldu ? e : null;
	}
}
