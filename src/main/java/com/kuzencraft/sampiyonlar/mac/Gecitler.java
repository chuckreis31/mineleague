package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.scores.Team;

/**
 * Üs geçitleri: hazır Vadi haritasında üsse giden yan yollardaki takım renkli cam duvarlar. LoL'deki gibi kendi takımı içinden
 * geçer, rakip geçemez.
 * <p>
 * {@code GecitMixin} geçit camının çarpışma şeklini, çarpışmayı soran varlığın takımı geçidin takımıysa boş döndürür. Takım
 * scoreboard'dan okunur (istemciye de gider), geçit kutuları da sabit: istemcinin hareket tahmini sunucuyla aynı kararı verir,
 * titremez. Varlığın ayağının altındaki cam katı kalır (üstünde durulur, içine düşülmez).
 * <p>
 * Mermiler: LoL'de rakip üssün geçidi/duvarı rakibin yeteneklerini de durdurur, kendi tarafın açıktır. Burada da vanilla
 * mermiler (ok vb.) atanın takımına göre geçer; modun {@code Mermi}'si kendi geçidinden geçer, rakibinkinde durur; nişan
 * ışınları ({@code Hedefleme}, oyuncunun çarpışma bağlamıyla {@code clip}) aynı kuralı kendiliğinden izler.
 * <p>
 * Yalnız Vadi'de ({@link VadiAlani}: Vadi boyutu ya da yerleştirilmiş Vadi'nin dünyası; kutular yerel, yerleşimle çevrilir) ve
 * aşağıdaki kutuların içindeki camlar (düz, renkli, ince) geçittir; haritanın başka camları (kule ve
 * Nexus kristalleri, lambalar) ve Vadi dışındaki bütün camlar vanilla kalır. Kutular setin harita tanımında
 * ({@link HaritaTanimi}); SR'de 15 Kasım 2026'da GecitTest dökümüyle ölçüldü: geçitler zemin y=11'in üstünde 3 blok (y 12-14)
 * çapraz duvarlar; mavi tarafta camgöbeği cam + düz cam + mavi ince cam, kırmızı tarafta turuncu cam + düz cam + kırmızı ince cam.
 */
public final class Gecitler {
	/** Bir geçit: takımı ve blok kutusu (uçlar dahil). */
	public record Gecit(String takim, int x0, int y0, int z0, int x1, int y1, int z1) {
		/** Yerel blok bu kutuda mı? */
		boolean icinde(int x, int y, int z) {
			return x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1;
		}

		/** Kutunun ortası (testler için). */
		public double ortaX() {
			return (x0 + x1 + 1) / 2.0;
		}

		public double ortaZ() {
			return (z0 + z1 + 1) / 2.0;
		}
	}

	/** {@link #gecitler()} önbelleği ve hangi tanımdan kurulduğu (seçili harita değişince yeniden kurulur). */
	private static volatile Gecit[] gecitler;
	private static volatile HaritaTanimi gecitTanimi;

	/**
	 * Seçili haritanın geçit kutuları ({@link HaritaTanimi#gecitler}; SR'de ölçülen camlar ±1 blok payla, y'de pay yok:
	 * üstteki lambalar y 15-16). Yerel koordinat. Hazır harita yoksa boş. Paylaşılan dizi: değiştirme.
	 */
	public static Gecit[] gecitler() {
		HaritaTanimi t = HaritaTanimi.hazir();
		Gecit[] g = gecitler;
		if (g == null || gecitTanimi != t) {
			g = kutular(t);
			gecitler = g;
			gecitTanimi = t;
		}
		return g;
	}

	private static Gecit[] kutular(HaritaTanimi t) {
		var l = t.gecitler();
		Gecit[] d = new Gecit[l.size()];
		for (int i = 0; i < d.length; i++) {
			HaritaTanimi.Gecit g = l.get(i);
			d[i] = new Gecit(g.takim, g.min[0], g.min[1], g.min[2], g.max[0], g.max[1], g.max[2]);
		}
		return d;
	}

	private static final Set<Block> CAMLAR = Collections.newSetFromMap(new IdentityHashMap<>());

	static {
		CAMLAR.add(Blocks.GLASS);
		CAMLAR.add(Blocks.GLASS_PANE);
		CAMLAR.addAll(Blocks.STAINED_GLASS.asList());
		CAMLAR.addAll(Blocks.STAINED_GLASS_PANE.asList());
	}

	private Gecitler() {}

	/** Cam (düz/renkli, blok/ince) mı? Çarpışma sorgusunda hızlı çıkış için. */
	public static boolean cam(BlockState s) {
		return CAMLAR.contains(s.getBlock());
	}

	/** Bu konumdaki blok bir geçit camı mı; öyleyse takımı, değilse null. */
	public static String gecitTakimi(Level level, BlockPos pos, BlockState s) {
		if (!cam(s) || level == null) return null;
		VadiYerlesimi y = VadiAlani.yerlesim(level);
		if (y == null) return null;
		int x = pos.getX() - y.kx(), by = pos.getY() - y.ky(), z = pos.getZ() - y.kz();
		for (Gecit g : gecitler()) if (g.icinde(x, by, z)) return g.takim();
		return null;
	}

	/**
	 * Bu dünya bloğu bir geçit kutusunun içinde mi (bloğun ne olduğuna bakmadan; {@code DuvarOnizleme})? Vadi dışında kutular
	 * olduğu gibi (köken 0) sınanır.
	 */
	public static boolean kutuda(Level level, BlockPos pos) {
		VadiYerlesimi y = VadiAlani.yerlesim(level);
		int x = pos.getX(), by = pos.getY(), z = pos.getZ();
		if (y != null) {
			x -= y.kx();
			by -= y.ky();
			z -= y.kz();
		}
		for (Gecit g : gecitler()) if (g.icinde(x, by, z)) return true;
		return false;
	}

	/** Varlığın takımı; mermiyse atanınki. */
	public static String takimi(Entity e) {
		if (e instanceof Projectile p && p.getOwner() != null) e = p.getOwner();
		Team t = e.getTeam();
		return t == null ? null : t.getName();
	}

	/** Bu varlık bu bloktan geçit olarak geçebilir mi? (Blok varlığın dünyasında.) */
	public static boolean gecebilir(Entity e, BlockPos pos, BlockState s) {
		return e != null && gecebilir(e, e.level(), pos, s);
	}

	/** Bu varlık {@code level}'deki bu bloktan geçit olarak geçebilir mi? */
	public static boolean gecebilir(Entity e, Level level, BlockPos pos, BlockState s) {
		if (e == null || !cam(s)) return false; // hızlı çıkış: çoğu blok burada döner
		String t = gecitTakimi(level, pos, s);
		return t != null && t.equals(takimi(e));
	}
}
