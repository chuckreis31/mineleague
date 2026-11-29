package com.kuzencraft.sampiyonlar.mac.yerlesim;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Gerçek dünyaya yerleştirilmiş Vadi'nin sınırı (Ar-Ge 13 güvenlik incelemesi): dışarıdan içeri (ya da içeriden dışarı) sıvı
 * yayılması ve piston itişi/çekişi alanı değiştirmesin. Onarım ({@code HaritaOnarim}) yine de her değişikliği kirli işaretler
 * ve maç başında geri alır; bu sınıf değişikliği baştan keser.
 * <p>
 * Bölge = alanın sütunları ({@link VadiAlani#yatayIcinde}; her yükseklikte): haritanın üstüne dökülen su da sınırda durur.
 * Ayrı Vadi boyutunda ve yerleşimsiz dünyada hiçbir şey engellenmez (bugünkü davranış).
 */
public final class AlanSiniri {
	private AlanSiniri() {}

	/** Bu dünyada sınırı olan bir yerleşim var mı (ayrı boyut değil)? */
	public static boolean sinirli(Level level) {
		return level != null && !level.isClientSide() && !VadiAlani.ayriBoyut(level) && VadiAlani.alan(level) != null;
	}

	/** Nokta alanın sütunlarında mı? */
	public static boolean icerde(Level level, BlockPos p) {
		return VadiAlani.yatayIcinde(level, p.getX() + 0.5, p.getZ() + 0.5);
	}

	/** İki nokta sınırın iki ayrı yanında mı? */
	public static boolean gecer(Level level, BlockPos a, BlockPos b) {
		return sinirli(level) && icerde(level, a) != icerde(level, b);
	}

	/** Sıvı {@code hedef}e {@code yon} yönünde akıyor (kaynak = hedefin bir gerisi): sınırı geçiyor mu? */
	public static boolean siviGecer(Level level, BlockPos hedef, Direction yon) {
		return gecer(level, hedef.relative(yon.getOpposite()), hedef);
	}

	/**
	 * Piston hareketi sınırı geçiyor mu: pistonun başı, itilen/çekilen her blok, gideceği yer ve kırılan bloklar pistonla aynı
	 * yanda olmalı.
	 */
	public static boolean pistonGecer(Level level, BlockPos piston, Direction bakis, Direction itme, List<BlockPos> itilen, List<BlockPos> kirilan) {
		if (!sinirli(level)) return false;
		boolean p = icerde(level, piston);
		if (icerde(level, piston.relative(bakis)) != p) return true;
		for (BlockPos b : itilen) if (icerde(level, b) != p || icerde(level, b.relative(itme)) != p) return true;
		for (BlockPos b : kirilan) if (icerde(level, b) != p) return true;
		return false;
	}

	/**
	 * Onarımın kapsadığı yer mi ({@code HaritaBlokMixin}): Vadi boyutunda her yer; yerleşimde alanın sütunları, alanın tabanından
	 * yukarısı (harita + üstü: inşacı tavana kadar boşaltmıştı, üstüne yapılan da geri alınır).
	 */
	public static boolean onarimda(Level level, BlockPos p) {
		if (VadiAlani.ayriBoyut(level)) return true;
		BoundingBox a = VadiAlani.alan(level);
		return a != null && p.getY() >= a.minY() && icerde(level, p);
	}
}
