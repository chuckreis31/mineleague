package com.kuzencraft.sampiyonlar.client.model.anim;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;

/**
 * Bir {@link Klip}'in belli bir modelin parçalarına bağlanmış hâli. Vanilya {@code KeyframeAnimation} ile aynı işi yapar,
 * farkları: kemik adı eşlemesi (ortak ad → modelin parçası), ortak kliplerde eksik kemiği atlama, sol elli oyuncu için
 * ayna, konum ölçeği (minik modelde piksel ofsetleri küçülür), süreye germe ve <b>kare başına nesne üretmeme</b>
 * (vanilya her uygulamada bir {@code Vector3f} + arama lambdası üretir).
 */
public final class PisirilmisKlip {
	private static final int DONUS = 0, KONUM = 1, OLCEK = 2;

	private record Giris(ModelPart parca, AnimationChannel.Target hedef, Keyframe[] kareler, int tur, boolean ayna) {}

	/** Çizim iş parçacığında tek geçici vektör. */
	private static final Vector3f GECICI = new Vector3f();

	private final Giris[] girisler;
	private final float uzunluk;
	private final boolean dongulu;
	private final float konumOlcegi;

	private PisirilmisKlip(Giris[] girisler, float uzunluk, boolean dongulu, float konumOlcegi) {
		this.girisler = girisler;
		this.uzunluk = uzunluk;
		this.dongulu = dongulu;
		this.konumOlcegi = konumOlcegi;
	}

	/**
	 * @param kemikBul ortak kemik adı → modelin parçası (yoksa null) @param ayna sağ/sol kemikler yer değiştirir, yan
	 * eksenler ters çevrilir (silahı sol elinde tutan oyuncu) @param konumOlcegi konum ofsetlerinin çarpanı
	 */
	static PisirilmisKlip pisir(Klip klip, Function<String, ModelPart> kemikBul, boolean ayna, float konumOlcegi, String model) {
		List<Giris> out = new ArrayList<>();
		for (Map.Entry<String, List<AnimationChannel>> en : klip.tanim.boneAnimations().entrySet()) {
			String ad = ayna ? aynaAdi(en.getKey()) : en.getKey();
			ModelPart parca = kemikBul.apply(ad);
			// Tam / minik modelde "silah" kemiği yok: elde tutulan modelin parçası, ana eldeki kopyası oynar (Klip.SILAH)
			if (parca == null && Klip.SILAH.equals(ad)) parca = kemikBul.apply(ayna ? "sol_silah" : "sag_silah");
			if (parca == null) {
				if (klip.ortak) continue;
				throw new IllegalArgumentException("Klip '" + klip.ad + "': '" + ad + "' kemiği " + model + " modelinde yok");
			}
			for (AnimationChannel kanal : en.getValue()) {
				if (kanal.keyframes().length == 0) continue;
				int tur = kanal.target() == AnimationChannel.Targets.ROTATION ? DONUS
						: kanal.target() == AnimationChannel.Targets.POSITION ? KONUM : OLCEK;
				out.add(new Giris(parca, kanal.target(), kanal.keyframes(), tur, ayna));
			}
		}
		return new PisirilmisKlip(out.toArray(Giris[]::new), klip.tanim.lengthInSeconds(), klip.dongulu(), konumOlcegi);
	}

	private static String aynaAdi(String ad) {
		if (ad.startsWith("sag_")) return "sol_" + ad.substring(4);
		if (ad.startsWith("sol_")) return "sag_" + ad.substring(4);
		return ad;
	}

	/** Yazım çizelgesinin uzunluğu (sn). */
	public float uzunluk() {
		return uzunluk;
	}

	/**
	 * Klibi yazım çizelgesindeki {@code saniye} anında, parçaların o anki pozuna ekleyerek uygular.
	 * @param olcek 0..1 karışım (yürüme döngüsünde hız; olay kliplerinde 1)
	 */
	public void uygula(float saniye, float olcek) {
		if (dongulu && uzunluk > 0) saniye %= uzunluk;
		Vector3f v = GECICI;
		for (Giris g : girisler) {
			Keyframe[] k = g.kareler;
			int son = k.length - 1, sonraki = 0;
			while (sonraki < son && k[sonraki].timestamp() < saniye) sonraki++;
			int onceki = Math.max(0, sonraki - 1);
			if (saniye >= k[son].timestamp()) onceki = sonraki = son;
			float aralik = k[sonraki].timestamp() - k[onceki].timestamp();
			float alfa = aralik <= 0 ? 0 : Math.max(0, Math.min(1, (saniye - k[onceki].timestamp()) / aralik));
			k[sonraki].interpolation().apply(v, alfa, k, onceki, sonraki, olcek);
			if (g.tur == KONUM) {
				v.mul(konumOlcegi);
				if (g.ayna) v.x = -v.x;
			} else if (g.tur == DONUS && g.ayna) {
				v.y = -v.y;
				v.z = -v.z;
			}
			g.hedef.apply(g.parca, v);
		}
	}
}
