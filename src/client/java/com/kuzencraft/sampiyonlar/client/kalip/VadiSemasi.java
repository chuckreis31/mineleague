package com.kuzencraft.sampiyonlar.client.kalip;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * Kalıbın üstüne çizilen Vadi işaretleri, <b>yerel</b> koordinatta (Ar-Ge 13 §3): üsler, nexuslar, kuleler, üç koridor ve epik
 * çukurlar. Hepsi setin hazır haritasının tanımından ({@link VadiNoktalari#vadiHaritasi()}: köken 0, yani
 * {@code mavi/kirmizi}, {@code nexusYerel}, {@code koridorYerel}, {@code yapilar()}, çukurlar yereldir) statik olarak okunur;
 * sunucuya sormaz. İlk kullanımda bir kez kurulur; çizim kalıbın kökeniyle kaydırır.
 */
final class VadiSemasi {
	/** Bir yer işareti: yerel (x, z), takım ({@link Takimlar#MAVI} / {@link Takimlar#KIRMIZI}; epikte null), tür. */
	record Isaret(double x, double z, String takim, Tur tur) {}

	enum Tur { US, NEXUS, KULE, INHIBITOR, EJDER, BARON }

	/** Koridorlar (ust, orta, alt): maviden kırmızıya yerel (x, z) noktaları. */
	final List<List<Vec3>> koridorlar = new ArrayList<>();
	final List<Isaret> isaretler = new ArrayList<>();
	/** Alanın yerel kutusu ({@link VadiYerlesimi#YEREL_ALAN}). */
	final BoundingBox alan = VadiYerlesimi.YEREL_ALAN;

	private static VadiSemasi tek;

	static VadiSemasi al() {
		if (tek == null) tek = new VadiSemasi();
		return tek;
	}

	private VadiSemasi() {
		// Kalıp = gerçek dünyaya yerleşim: yalnız varsayılan harita (Ar-Ge 26 §2)
		if (!com.kuzencraft.sampiyonlar.mac.HaritaTanimi.varsayilan().var()) return; // hazır harita yok: boş şema (kalıp zaten açılmaz)
		VadiNoktalari n = VadiNoktalari.vadiHaritasi(com.kuzencraft.sampiyonlar.mac.HaritaTanimi.varsayilan());
		for (String ad : VadiNoktalari.KORIDOR_ADLARI) koridorlar.add(n.koridorYerel(ad));
		isaretler.add(new Isaret(n.mavi.x, n.mavi.z, Takimlar.MAVI, Tur.US));
		isaretler.add(new Isaret(n.kirmizi.x, n.kirmizi.z, Takimlar.KIRMIZI, Tur.US));
		for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			VadiNoktalari.Us x = n.nexusYerel(t);
			isaretler.add(new Isaret(x.x, x.z, t, Tur.NEXUS));
		}
		for (VadiNoktalari.YapiNoktasi y : n.yapilar()) {
			isaretler.add(new Isaret(y.x, y.z, y.takim, "inhibitor".equals(y.tur) ? Tur.INHIBITOR : Tur.KULE));
		}
		VadiNoktalari.Us e = n.ejderCukuru(), b = n.baronCukuru();
		if (e != null) isaretler.add(new Isaret(e.x, e.z, null, Tur.EJDER));
		if (b != null) isaretler.add(new Isaret(b.x, b.z, null, Tur.BARON));
	}

	/** Alanın yerel merkezi (blok): kalıbın merkezi bakılan noktaya bu yerel nokta oturur. */
	static int merkezX() {
		BoundingBox a = VadiYerlesimi.YEREL_ALAN;
		return a.minX() + a.getXSpan() / 2;
	}

	static int merkezZ() {
		BoundingBox a = VadiYerlesimi.YEREL_ALAN;
		return a.minZ() + a.getZSpan() / 2;
	}
}
