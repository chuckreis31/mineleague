package com.kuzencraft.sampiyonlar.mac.yerlesim;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Yerleşimin yedeği (Ar-Ge 13 karar 6): inşacının değiştireceği her sütunun, değişecek y aralığındaki blokları ve blok
 * varlıkları (sandık içerikleri dahil). Parça başına bir dosya, {@code <dünya>/mineleague/yerlesim/yedek/c.<x>.<z>.nbt}
 * (gzip'li NBT): parça değiştirilmeden <b>önce</b> yazılır, iş yarıda kesilse de o ana kadar değişen her parçanın yedeği
 * vardır. Biçim: {@code palet} (blok durumları), {@code alt}/{@code ust} (256 sütun, sütun = z*16+x; alt &gt; ust = sütun
 * değişmedi), {@code bloklar} (sütun sırasıyla, y artan, palet dizini), {@code varliklar} (tam meta verili blok varlıkları),
 * {@code dunyaVarliklari} (yedeğe alınan varlıklar: eşya çerçevesi, tablo, zırh askısı, araç...; {@link AlanVarliklari}).
 * <p>
 * Dosyalar önce {@code .tmp} adıyla yazılıp taşınır (F15): yazım sırasında çökme yarım dosya bırakmaz; kalan {@code .tmp}
 * yedek sayılmaz.
 */
public final class Yedek {
	public static final String KLASOR = "yedek";

	private Yedek() {}

	/** Bir parçanın yedeği: sütun aralıkları ve bloklar. */
	public record Parca(int cx, int cz, int[] alt, int[] ust, BlockState[] palet, int[] bloklar, List<CompoundTag> varliklar,
			List<CompoundTag> dunyaVarliklari, long bayt) {}

	/** Dünya varlıklarının (blok varlığı değil) yedekteki anahtarı. */
	public static final String DUNYA_VARLIKLARI = "dunyaVarliklari";

	public static Path dosya(Path klasor, int cx, int cz) {
		return klasor.resolve("c." + cx + "." + cz + ".nbt");
	}

	/**
	 * Parçanın verilen sütun aralıklarını okuyup dosyaya yazar.
	 * @param alt sütun başına en alt y (dahil); {@code alt[i] > ust[i]} = sütun yedeklenmez
	 * @return yazılan bayt
	 */
	public static long yaz(Path klasor, ServerLevel level, LevelChunk parca, int[] alt, int[] ust) throws IOException {
		return yaz(klasor, etiket(level, parca, alt, ust));
	}

	/** Dosyaya yazar (arka plan iş parçacığında da olur). @return yazılan bayt */
	public static long yaz(Path klasor, CompoundTag t) throws IOException {
		Files.createDirectories(klasor);
		Path d = dosya(klasor, t.getIntOr("cx", 0), t.getIntOr("cz", 0));
		atomikYaz(t, d);
		return Files.size(d);
	}

	/** Geçici dosyaya yazar, sonra hedefin yerine taşır (atomik taşıma yoksa düz değiştirme). */
	static void atomikYaz(CompoundTag t, Path d) throws IOException {
		Path gecici = d.resolveSibling(d.getFileName() + ".tmp");
		NbtIo.writeCompressed(t, gecici);
		tasi(gecici, d);
	}

	/** Geçici dosyayı hedefin yerine taşır. */
	static void tasi(Path gecici, Path d) throws IOException {
		try {
			Files.move(gecici, d, java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		} catch (java.nio.file.AtomicMoveNotSupportedException e) {
			Files.move(gecici, d, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		}
	}

	/**
	 * Parçanın yedeğine dünya varlıkları ekler (inşanın sonunda geç yüklenen varlıklar için; seyrek, sunucu iş parçacığında).
	 * Dosya yoksa sütunsuz bir yedek açılır.
	 */
	public static void varlikEkle(Path klasor, int cx, int cz, List<CompoundTag> eklenen) throws IOException {
		Files.createDirectories(klasor);
		Path d = dosya(klasor, cx, cz);
		CompoundTag t;
		if (Files.exists(d)) t = NbtIo.readCompressed(d, NbtAccounter.unlimitedHeap());
		else {
			t = new CompoundTag();
			t.putInt("cx", cx);
			t.putInt("cz", cz);
			int[] alt = new int[256], ust = new int[256];
			java.util.Arrays.fill(alt, 1);
			t.put("palet", new ListTag());
			t.putIntArray("alt", alt);
			t.putIntArray("ust", ust);
			t.putIntArray("bloklar", new int[0]);
			t.put("varliklar", new ListTag());
		}
		ListTag l = t.getListOrEmpty(DUNYA_VARLIKLARI).copy();
		for (CompoundTag v : eklenen) l.add(v);
		t.put(DUNYA_VARLIKLARI, l);
		atomikYaz(t, d);
	}

	/** Parçanın verilen sütun aralıklarını okur (sunucu iş parçacığında: dünyaya dokunur). */
	public static CompoundTag etiket(ServerLevel level, LevelChunk parca, int[] alt, int[] ust) {
		int cx = parca.getPos().x(), cz = parca.getPos().z();
		Map<BlockState, Integer> dizin = new HashMap<>();
		ListTag palet = new ListTag();
		int toplam = 0;
		for (int i = 0; i < 256; i++) if (alt[i] <= ust[i]) toplam += ust[i] - alt[i] + 1;
		int[] bloklar = new int[toplam];
		int k = 0;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int i = 0; i < 256; i++) {
			if (alt[i] > ust[i]) continue;
			int x = (cx << 4) + (i & 15), z = (cz << 4) + (i >> 4);
			for (int y = alt[i]; y <= ust[i]; y++) {
				BlockState s = parca.getBlockState(p.set(x, y, z));
				Integer d = dizin.get(s);
				if (d == null) {
					d = dizin.size();
					dizin.put(s, d);
					palet.add(NbtUtils.writeBlockState(s));
				}
				bloklar[k++] = d;
			}
		}
		ListTag varliklar = new ListTag();
		for (BlockEntity be : parca.getBlockEntities().values()) {
			BlockPos b = be.getBlockPos();
			int i = ((b.getZ() & 15) << 4) | (b.getX() & 15);
			if (alt[i] <= ust[i] && b.getY() >= alt[i] && b.getY() <= ust[i]) varliklar.add(be.saveWithFullMetadata(level.registryAccess()));
		}
		CompoundTag t = new CompoundTag();
		t.putInt("cx", cx);
		t.putInt("cz", cz);
		t.put("palet", palet);
		t.putIntArray("alt", alt);
		t.putIntArray("ust", ust);
		t.putIntArray("bloklar", bloklar);
		t.put("varliklar", varliklar);
		return t;
	}

	public static Parca oku(ServerLevel level, Path dosya) throws IOException {
		CompoundTag t = NbtIo.readCompressed(dosya, NbtAccounter.unlimitedHeap());
		var bloklar = level.registryAccess().lookupOrThrow(Registries.BLOCK);
		ListTag p = t.getListOrEmpty("palet");
		BlockState[] palet = new BlockState[p.size()];
		for (int i = 0; i < palet.length; i++) palet[i] = NbtUtils.readBlockState(bloklar, p.getCompoundOrEmpty(i));
		List<CompoundTag> varliklar = new ArrayList<>();
		for (Tag v : t.getListOrEmpty("varliklar")) if (v instanceof CompoundTag c) varliklar.add(c);
		List<CompoundTag> dunya = new ArrayList<>();
		for (Tag v : t.getListOrEmpty(DUNYA_VARLIKLARI)) if (v instanceof CompoundTag c) dunya.add(c);
		return new Parca(t.getIntOr("cx", 0), t.getIntOr("cz", 0), t.getIntArray("alt").orElse(new int[256]), t.getIntArray("ust").orElse(new int[256]),
				palet, t.getIntArray("bloklar").orElse(new int[0]), varliklar, dunya, Files.size(dosya));
	}

	/** Klasördeki yedek dosyaları (parça sırasıyla). */
	public static List<Path> dosyalar(Path klasor) throws IOException {
		if (!Files.isDirectory(klasor)) return List.of();
		try (Stream<Path> s = Files.list(klasor)) {
			return s.filter(f -> f.getFileName().toString().endsWith(".nbt")).sorted().toList();
		}
	}

	/** Klasördeki yedeklerin toplam boyu (bayt). */
	public static long boyut(Path klasor) {
		long n = 0;
		try {
			for (Path f : dosyalar(klasor)) n += Files.size(f);
		} catch (IOException ignored) {
			// yoksa 0
		}
		return n;
	}

	/** Klasörü içindekilerle siler. */
	public static void sil(Path klasor) throws IOException {
		if (!Files.exists(klasor)) return;
		try (Stream<Path> s = Files.walk(klasor)) {
			for (Path f : s.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(f);
		}
	}
}
