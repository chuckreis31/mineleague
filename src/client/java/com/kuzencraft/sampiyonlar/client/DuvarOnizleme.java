package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.DuvarAsimi;
import com.kuzencraft.sampiyonlar.client.efekt.Gosterge;
import com.kuzencraft.sampiyonlar.mac.Gecitler;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Duvar aşan atılmanın basılı tutma önizlemesi: tuş {@link #BEKLE} tick basılı kalınca, yol bir duvarı aşıyorsa
 * ({@link DuvarAsimi}, sunucuyla aynı hesap) aradaki duvar blokları <b>yalnız bu istemcide</b> saydam cama döner ve iniş
 * noktası göstergede işaretlenir; tuş bırakılınca ya da iptal edilince bloklar eski hâline döner.
 * <p>
 * Hile değil: (1) Arazi zaten istemcide (Minecraft bütün parçayı gönderir); yalnız onun görünüşü değişir. (2) Sisteki rakipler
 * sunucudan hiç gönderilmez ({@code Sis.istemcidenGizle}); cam onları getirmez. (3) Görüş kuralı ({@link Gorus}) camı değil
 * asıl duvarı görür ({@link #gercekBloklar}). (4) Cam da tam blok çarpışmalıdır: istemcinin hareketi değişmez, yalnız tam küp
 * çarpışmalı bloklar değiştirilir; geçit kutuları atlanır. Sunucuya hiçbir şey gitmez; atılmanın inişini sunucu yeniden hesaplar.
 */
public final class DuvarOnizleme {
	private DuvarOnizleme() {}

	/** Önizlemenin açılması için en az basılı tutma (tick); kısa basış eski davranış (titreme yok). */
	public static final int BEKLE = 4;
	/** Saydamlaşan duvar yüksekliği (ayak hizasından, blok) ve yan genişlik (yolun iki yanı, blok). */
	private static final int YUKSEKLIK = 6, YAN = 1;
	private static final BlockState CAM = Blocks.GLASS.defaultBlockState();
	/** Yalnız istemci: komşu güncellemesi yok, yeniden çizim var. */
	private static final int BAYRAK = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private static final Map<BlockPos, BlockState> ESKI = new HashMap<>();
	private static @Nullable ClientLevel seviye;
	private static int basili;
	/** Son hesaplanan iniş (test/HUD için; önizleme kapalıyken null). */
	public static volatile @Nullable Vec3 varis;

	/**
	 * Her istemci tick'inde bir kez çağrılır.
	 * @param yon   önizlenen atılmanın yatay doğrultusu; null = önizleme istenmiyor (bloklar geri döner)
	 * @param menzil blok
	 */
	public static void tick(@Nullable LocalPlayer p, @Nullable Vec3 yon, double menzil) {
		if (p == null || yon == null || yon.lengthSqr() < 1.0E-4) {
			basili = 0;
			kapat();
			return;
		}
		if (++basili < BEKLE) return;
		ClientLevel level = (ClientLevel) p.level();
		if (seviye != null && seviye != level) {
			ESKI.clear(); // dünya değişti: eski dünyanın blokları zaten gitti
			seviye = null;
		}
		DuvarAsimi a = DuvarAsimi.hesapla(level, p, p.position(), yon, menzil);
		if (!a.asar()) {
			kapat();
			return;
		}
		varis = a.varis();
		Gosterge.duvarVaris = a.varis();
		Vec3 d = new Vec3(yon.x, 0, yon.z).normalize();
		Vec3 yan = new Vec3(-d.z, 0, d.x);
		Set<BlockPos> istenen = new HashSet<>();
		Vec3 bas = p.position();
		for (DuvarAsimi.Gecis g : a.gecisler()) {
			Vec3 c = g.cikis();
			double cikis = (c.x - bas.x) * d.x + (c.z - bas.z) * d.z;
			int taban = (int) Math.floor(Math.min(bas.y, c.y) + 0.01);
			for (double m = g.giris(); m <= cikis + 0.3; m += 0.25) {
				for (int s = -YAN; s <= YAN; s++) {
					double x = bas.x + d.x * m + yan.x * s * 0.7, z = bas.z + d.z * m + yan.z * s * 0.7;
					for (int y = taban; y < taban + YUKSEKLIK; y++) {
						BlockPos bp = BlockPos.containing(x, y, z);
						if (istenen.contains(bp)) continue;
						BlockState st = ESKI.containsKey(bp) ? ESKI.get(bp) : level.getBlockState(bp);
						if (uygun(level, bp, st)) istenen.add(bp.immutable());
					}
				}
			}
		}
		// Artık istenmeyenleri geri koy, yenileri cama çevir
		for (var it = ESKI.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			if (!istenen.contains(e.getKey())) {
				geriKoy(level, e.getKey(), e.getValue());
				it.remove();
			}
		}
		for (BlockPos bp : istenen) {
			if (ESKI.containsKey(bp)) continue;
			ESKI.put(bp, level.getBlockState(bp));
			level.setBlock(bp, CAM, BAYRAK);
		}
		seviye = level;
	}

	/** Önizleme açık mı (en az bir blok saydam)? */
	public static boolean acik() {
		return !ESKI.isEmpty();
	}

	public static int saydamSayisi() {
		return ESKI.size();
	}

	/** Tam küp çarpışmalı arazi bloğu mu (cam çarpışmayı değiştirmesin), geçit kutusunun dışında mı? */
	private static boolean uygun(ClientLevel level, BlockPos bp, BlockState st) {
		if (st.isAir() || st.is(Blocks.BARRIER) || st.hasBlockEntity() || Gecitler.cam(st)) return false;
		if (!Block.isShapeFullBlock(st.getCollisionShape(level, bp))) return false;
		return !Gecitler.kutuda(level, bp);
	}

	/** Bütün saydam blokları eski hâline döndürür. */
	public static void kapat() {
		varis = null;
		Gosterge.duvarVaris = null;
		if (ESKI.isEmpty()) return;
		ClientLevel level = Minecraft.getInstance().level;
		if (level != null && level == seviye) {
			for (var e : ESKI.entrySet()) geriKoy(level, e.getKey(), e.getValue());
		}
		ESKI.clear();
		seviye = null;
	}

	/** Sunucu bu arada bloğu değiştirdiyse (yalnız bizim camımız duruyorsa geri koy) dokunma. */
	private static void geriKoy(ClientLevel level, BlockPos bp, BlockState eski) {
		if (level.getBlockState(bp) == CAM) level.setBlock(bp, eski, BAYRAK);
	}

	/**
	 * Görüş hesapları için: önizleme camlarının yerine asıl blokları gösteren görünüm ({@link Gorus} duvar arkasındaki
	 * rakibi camın ardından da göremesin).
	 */
	public static BlockGetter gercekBloklar(BlockGetter level) {
		if (ESKI.isEmpty()) return level;
		return new BlockGetter() {
			@Override
			public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
				return level.getBlockEntity(pos);
			}

			@Override
			public BlockState getBlockState(BlockPos pos) {
				BlockState e = ESKI.get(pos);
				return e != null ? e : level.getBlockState(pos);
			}

			@Override
			public FluidState getFluidState(BlockPos pos) {
				return getBlockState(pos).getFluidState();
			}

			@Override
			public int getHeight() {
				return level.getHeight();
			}

			@Override
			public int getMinY() {
				return level.getMinY();
			}
		};
	}
}
