package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.mac.Gecitler;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Duvar aşan atılma/ışınlanma (LoL: Sıçrama, Amansız Takip, Dönen Kesik, Gizemli Göç... ince duvarın ardına geçer).
 * <p>
 * Kural (LoL'deki gibi 2B düşünülür): atılma doğrultusunda {@code menzil} kadar ilerideki nokta hedeftir. Yol, oyuncunun
 * <b>sığdığı ve en çok 1 blok tırmanarak / 3 blok inerek</b> durabildiği noktalardan örneklenir; sığmadığı yerler duvardır.
 * İniş, hedefe en yakın geçerli noktadır (hedef duvarın içindeyse duvarın hangi yüzü yakınsa oraya; en çok
 * {@link #UZATMA} blok öteye). Duvarın üstü (1 bloktan yüksek) iniş sayılmaz: yükseklik yolun duvardan önceki zemininden ölçülür.
 * <p>
 * Aşılmaz engeller (yol bunlardan geçerse duvar aşılmaz, eski davranış: duvarın önünde durur): rakip üs geçidi camı
 * ({@link Gecitler}), bariyer (yapı kalıntısı, harita kenarı). Vadi boyutunda iniş oyun alanının dışında olamaz.
 * Sunucu ({@link Hareket#atilDuvarAsar}, {@link Hareket#isinlanDuvarAsar}) ve istemci önizlemesi aynı hesabı kullanır.
 *
 * @param varis    iniş noktası (ayak)
 * @param asar     yol en az bir duvarı aşıyor ve iniş duvarın ardında mı (değilse çağıran eski davranışı kullanır)
 * @param gecisler aşılan her duvar için giriş mesafesi (duvardan önceki son geçerli nokta, yatay) ve çıkış noktası
 */
public record DuvarAsimi(Vec3 varis, boolean asar, List<Gecis> gecisler) {
	/** Bir duvar geçişi: {@code giris} blok ilerideki son geçerli noktadan {@code cikis}'a (duvarın ardındaki ilk nokta). */
	public record Gecis(double giris, Vec3 cikis) {}

	/** Örnekleme adımı (blok). */
	public static final double ADIM = 0.25;
	/** Hedef duvarın içindeyse iniş en çok bu kadar öteye uzayabilir (blok; LoL: en yakın geçilebilir nokta). */
	public static final double UZATMA = 1.5;
	/** Tırmanma sınırı (blok) ve en çok iniş (blok). */
	public static final double TIRMAN = 1.0, IN = 3.0;
	/** Vadi oyun alanı, yerel (araclar/harita_paketle.py ile aynı). */
	private static final double X0 = -75, Z0 = -93, X1 = 250, Z1 = 232;

	private static final double[] DY = {0, 0.5, 1.0};

	/**
	 * @param yon yatay doğrultu (normalize edilir; sıfırsa {@code asar = false})
	 */
	public static DuvarAsimi hesapla(Level level, Entity kim, Vec3 bas, Vec3 yon, double menzil) {
		Vec3 d = new Vec3(yon.x, 0, yon.z);
		if (d.lengthSqr() < 1.0E-6 || menzil <= 0) return new DuvarAsimi(bas, false, List.of());
		d = d.normalize();
		double w = kim.getBbWidth() / 2, h = kim.getBbHeight();
		double refY = bas.y;
		boolean duvarda = false, yasak = false;
		double sonGecerli = 0;
		List<Gecis> gecisler = new ArrayList<>();
		Vec3 enIyi = null;
		double enIyiFark = Double.MAX_VALUE;
		int enIyiGecis = 0;
		double son = menzil + UZATMA;
		for (double m = ADIM; m <= son + 1.0E-6; m += ADIM) {
			double x = bas.x + d.x * m, z = bas.z + d.z * m;
			Double y = durus(level, kim, x, z, refY, w, h);
			if (y != null && !alanda(level, bas, x, z)) y = null;
			if (y == null) {
				if (!duvarda) {
					duvarda = true;
					if (engelYasak(level, kim, x, z, refY, w, h)) yasak = true;
				} else if (!yasak && engelYasak(level, kim, x, z, refY, w, h)) {
					yasak = true;
				}
				if (yasak) break;
				continue;
			}
			if (duvarda) {
				gecisler.add(new Gecis(sonGecerli, new Vec3(x, y, z)));
				duvarda = false;
			}
			refY = y;
			sonGecerli = m;
			double fark = Math.abs(m - menzil);
			// Hedefe en yakın geçerli nokta; menzil içindekiler eşitlikte öne geçer (ötesi yalnız hedef duvardaysa)
			if (m <= menzil + 1.0E-6 ? fark <= enIyiFark : fark < enIyiFark) {
				enIyi = new Vec3(x, y, z);
				enIyiFark = fark;
				enIyiGecis = gecisler.size();
			}
		}
		if (enIyi == null || enIyiGecis == 0) return new DuvarAsimi(enIyi == null ? bas : enIyi, false, List.of());
		return new DuvarAsimi(enIyi, true, List.copyOf(gecisler.subList(0, enIyiGecis)));
	}

	/**
	 * Yay atılmasının ({@link Hareket#atilYay}) {@code bas → son} yolu serbest mi: iniş oyun alanında ve yolun her (x, z)'sinde
	 * ayak hizasından yayın tepesine (+ boy) kadar aşılmaz blok (rakip geçit camı, bariyer, kırılmaz blok) yok. Yay duvarın
	 * üstünden geçtiği için sıradan duvarlar engel değildir.
	 * @param tepe yayın tepe yüksekliği (blok)
	 */
	public static boolean yaySerbest(Level level, Entity kim, Vec3 bas, Vec3 son, double tepe) {
		if (!alanda(level, bas, son.x, son.z)) return false;
		double w = kim.getBbWidth() / 2, h = kim.getBbHeight();
		double yatay = Math.hypot(son.x - bas.x, son.z - bas.z);
		int n = Math.max(1, (int) Math.ceil(yatay / ADIM));
		for (int i = 0; i <= n; i++) {
			double f = (double) i / n;
			double x = bas.x + (son.x - bas.x) * f, z = bas.z + (son.z - bas.z) * f;
			double y = bas.y + (son.y - bas.y) * f; // ayak doğrusu (zeminin altına bakılmaz)
			BlockPos a = BlockPos.containing(x - w, y + 0.01, z - w);
			BlockPos b = BlockPos.containing(x + w, y + Math.sin(Math.PI * f) * tepe + h, z + w);
			for (BlockPos p : BlockPos.betweenClosed(a, b)) {
				if (yasakBlok(level, p, level.getBlockState(p))) return false;
			}
		}
		return true;
	}

	/**
	 * Alan nişanlı duvar aşan atılmanın (Roket Zıplayışı) yatay uzaklığı: bakış ışını menzil içinde bir duvarın <b>yan</b>
	 * yüzüne çarpıyorsa, duvar yokmuş gibi ışının ayak hizasına indiği yatay uzaklık (yukarı/düz bakışta menzil; en çok
	 * menzil). Duvara çarpmıyorsa -1 (çağıran düz zemin nişanını kullanır). Sunucu ve istemci (önizleme) aynı hesabı kullanır.
	 */
	public static double alanNisaniUzakligi(Level level, Entity kim, Vec3 goz, Vec3 bakis, double menzil) {
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
		if (duz.lengthSqr() < 1.0E-4 || menzil <= 0) return -1;
		BlockHitResult c = level.clip(new ClipContext(goz, goz.add(bakis.scale(menzil)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, kim));
		if (c.getType() == HitResult.Type.MISS || c.getDirection().getAxis() == Direction.Axis.Y) return -1;
		double t = bakis.y < -1.0E-4 ? Math.min(menzil, (goz.y - kim.getY()) / -bakis.y) : menzil;
		return t * duz.length();
	}

	/**
	 * Alan nişanlı duvar aşan atılmanın inişi: {@link #alanNisaniUzakligi} doğrultusunda {@link #hesapla}; duvarın ardında
	 * geçerli iniş yoksa (ya da bakış duvara çarpmıyorsa) null.
	 */
	public static Vec3 alanNisani(Level level, Entity kim, Vec3 goz, Vec3 bakis, double menzil) {
		double d = alanNisaniUzakligi(level, kim, goz, bakis, menzil);
		if (d <= 0) return null;
		DuvarAsimi a = hesapla(level, kim, kim.position(), bakis, d);
		return a.asar() ? a.varis() : null;
	}

	/** Bu (x, z)'de, {@code refY}'den en çok 1 blok yukarı / 3 blok aşağı, varlığın sığıp durabildiği zemin yüksekliği. */
	private static Double durus(Level level, Entity kim, double x, double z, double refY, double w, double h) {
		for (double dy : DY) {
			double y = refY + dy;
			AABB k = new AABB(x - w, y, z - w, x + w, y + h, z + w);
			if (!level.noCollision(kim, k)) continue;
			// Zemine indir (0.125 adım; en çok IN blok)
			double zy = y;
			while (zy > refY - IN && level.noCollision(kim, k.move(0, zy - 0.125 - y, 0))) zy -= 0.125;
			if (zy <= refY - IN) return null; // dipsiz/derin çukur: geçerli değil
			return zy;
		}
		return null;
	}

	/** Bu duvar kesitinde aşılmaz bir blok (rakip geçit camı, bariyer) var mı? */
	private static boolean engelYasak(Level level, Entity kim, double x, double z, double refY, double w, double h) {
		BlockPos a = BlockPos.containing(x - w, refY, z - w), b = BlockPos.containing(x + w, refY + h + TIRMAN, z + w);
		for (BlockPos p : BlockPos.betweenClosed(a, b)) {
			if (yasakBlok(level, p, level.getBlockState(p))) return true;
		}
		return false;
	}

	/** Aşılmaz blok: bariyer ve kırılmaz bloklar (ana kaya, komut bloğu...: korunan yapılara/alanlara sızılmasın), rakip geçit camı. */
	private static boolean yasakBlok(Level level, BlockPos p, BlockState s) {
		if (s.is(Blocks.BARRIER) || s.getDestroySpeed(level, p) < 0) return true;
		return Gecitler.cam(s) && Gecitler.gecitTakimi(level, p, s) != null;
	}

	/**
	 * Vadi'de iniş noktası oyun alanında mı (Vadi dışında hep evet). Yerleştirilmiş Vadi'de yalnız alandan başlayan atılma
	 * sınırlanır; alanın dışındaki oyuncu dünyada serbest.
	 */
	private static boolean alanda(Level level, Vec3 bas, double x, double z) {
		VadiYerlesimi y = VadiAlani.yerlesim(level);
		if (y == null || !VadiAlani.yatayIcinde(level, bas.x, bas.z)) return true;
		double lx = x - y.kx(), lz = z - y.kz();
		return lx >= X0 && lx <= X1 && lz >= Z0 && lz <= Z1;
	}
}
