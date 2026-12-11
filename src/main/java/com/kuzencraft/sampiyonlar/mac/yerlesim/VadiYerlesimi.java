package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * Vadi'nin dünyadaki yeri (Ar-Ge 13 §1). <b>Yerel koordinat</b> = haritanın Vadi boyutundaki (paketteki) koordinatı; bütün
 * ölçümler ({@code VadiNoktalari}) yerel kalır, dünyaya bu kayıtla çevrilir. Ayrı boyut kurulumu ({@code /vadi kur onay})
 * = {@link #AYRI_BOYUT}: köken 0, davranış bugünküyle aynı. v1'de dönüş yok (kullanıcı kararı 1): Vadi hep aynı yöne bakar.
 *
 * @param dunya boyut kimliği (ör. {@code minecraft:overworld}, {@code sampiyonlar:vadi})
 * @param kx    yerel (0,0,0)'ın dünyadaki x'i (yerel → dünya: +kx)
 */
public record VadiYerlesimi(String dunya, int kx, int ky, int kz) {
	/** Bugünkü ayrı boyut kurulumu: köken 0. */
	public static final VadiYerlesimi AYRI_BOYUT = new VadiYerlesimi(VadiBoyutu.ANAHTAR.identifier().toString(), 0, 0, 0);

	/**
	 * Paketin zemin yüksekliği (yerel y): kalıp önizlemesi seçilen zemine {@code ky = zemin - YEREL_ZEMIN} ile oturtur. Setin
	 * harita tanımından ({@link com.kuzencraft.sampiyonlar.mac.HaritaTanimi#zemin}; SR: 10).
	 */
	public static final int YEREL_ZEMIN = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.varsayilan().zemin();

	/**
	 * Gerçek dünyaya kurulan alan (yerel), setin harita tanımından ({@link com.kuzencraft.sampiyonlar.mac.HaritaTanimi#cerceve};
	 * hazır harita yoksa 1 bloklık boş kutu). SR'de 289×289: oyunun kendisi + 7 blok pay. Paket 432×432 (x −128…303, z −144…287,
	 * y 0…31). Kullanıcı isteği (20 Kasım 2026): kalıbın kenarı oynanabilir alanın bitişine olabildiğince yakın olsun. Ölçüm:
	 * üslerin yuvarlak doğma platformları köşelere (≈ x −50 / 225, z −70 / 205) uzanır; bu kutu onları 6-7 blok payla kapsar,
	 * dışında kalan yalnız süs halkası (ladin ağaçları, taş/yün tepeler; kesik kenarı yamaç örter). 281 platformun dibine
	 * 3 blok kalıyordu, 265 platformu kesiyordu; ilk sürüm 337 (bütün süs halkası) idi. Merkez (88, 68) ≈ haritanın simetri
	 * merkezi (87.5, 68.5). Önizleme, inşa ve alan kuralları hep buradan okur; eski boyla kurulmuş yerleşimin kaldırılması
	 * yedeğe bakar, bu değerden etkilenmez.
	 * <p>
	 * Gerçek dünyaya yerleşim yalnız varsayılan haritayla olur (Ar-Ge 26 §2): bu kutu ve {@link #YEREL_ZEMIN} hep varsayılan
	 * haritanındır, seçili haritanın değil (ek haritalar yalnız ayrı Vadi boyutuna kurulur; orada alan bütün boyuttur).
	 * <p>
	 * Bu kutu <b>ölçüm çerçevesidir</b>; gerçekte kurulan / temizlenen / korunan yer kutunun içindeki maskedir
	 * ({@link #maskede}, {@link VadiMaskesi}): haritanın gerçek dış hattı, boş iki köşe ve süs halkası dışarıda.
	 */
	public static final BoundingBox YEREL_ALAN = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.varsayilan().cerceve();

	/**
	 * Tek soru noktası: yerel sütun Vadi'nin parçası mı (gerçek dünyaya kurulumda inşa edilen, temizlenen, korunan yer)?
	 * Ayrı Vadi boyutunda sorulmaz (boyutun tamamı Vadi).
	 */
	public static boolean maskede(int lx, int lz) {
		return VadiMaskesi.icinde(lx, lz);
	}

	/** Dünya sütunu (blok) bu yerleşimin maskesinde mi? */
	public boolean maskedeDunya(int x, int z) {
		return maskede(x - kx, z - kz);
	}

	public Vec3 dunyaya(double x, double y, double z) {
		return new Vec3(x + kx, y + ky, z + kz);
	}

	public Vec3 dunyaya(Vec3 yerel) {
		return dunyaya(yerel.x, yerel.y, yerel.z);
	}

	public BlockPos dunyaya(BlockPos yerel) {
		return yerel.offset(kx, ky, kz);
	}

	public Vec3 yerele(Vec3 dunyada) {
		return new Vec3(dunyada.x - kx, dunyada.y - ky, dunyada.z - kz);
	}

	public BlockPos yerele(BlockPos dunyada) {
		return dunyada.offset(-kx, -ky, -kz);
	}

	/** Alanın dünyadaki kutusu ({@link #YEREL_ALAN} kaydırılmış). */
	public BoundingBox alan() {
		return YEREL_ALAN.moved(kx, ky, kz);
	}

	/** Ayrı Vadi boyutu kurulumu mu? */
	public boolean ayriBoyut() {
		return AYRI_BOYUT.dunya.equals(dunya);
	}
}
