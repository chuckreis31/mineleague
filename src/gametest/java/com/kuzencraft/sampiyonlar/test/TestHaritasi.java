package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;

/**
 * Testlerin hazır harita noktaları (Ar-Ge 21 §3.2): sabit SR koordinatı yazmak yerine setin harita tanımından
 * ({@link HaritaTanimi}). Merkez = iki nexusun ortası (SR: 87.5, 68.5). Tanım yoksa (ozgun) 0; o testler zaten
 * {@link TumTestler#haritaGerekli()} ile atlanır.
 */
final class TestHaritasi {
	private TestHaritasi() {}

	static double merkezX() {
		HaritaTanimi t = HaritaTanimi.hazir();
		return t.var() ? (t.nexus(Takimlar.MAVI).x + t.nexus(Takimlar.KIRMIZI).x) / 2 : 0;
	}

	static double merkezZ() {
		HaritaTanimi t = HaritaTanimi.hazir();
		return t.var() ? (t.nexus(Takimlar.MAVI).z + t.nexus(Takimlar.KIRMIZI).z) / 2 : 0;
	}

	/** {@code tp} için "x y z" (merkezin üstünde {@code y} yüksekliği; SR: "87.5 y 68.5"). */
	static String merkez(int y) {
		return merkezX() + " " + y + " " + merkezZ();
	}

	/** Takımın üssü "x z" ile yükseklik: "x y z" (SR mavi: "-36.5 y -54.5"). */
	static String us(String takim, int y) {
		HaritaTanimi.Nokta u = HaritaTanimi.hazir().us(takim);
		return u == null ? "0 " + y + " 0" : u.x + " " + y + " " + u.z;
	}
}
