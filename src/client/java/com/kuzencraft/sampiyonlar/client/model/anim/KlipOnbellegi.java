package com.kuzencraft.sampiyonlar.client.model.anim;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Bir model örneğinin pişmiş klipleri ({@link PisirilmisKlip}): klip ilk oynadığında o modelin parçalarına bağlanır, sonra
 * hazır kullanılır. Model nesnesiyle yaşar (kaynak paketi yenilenince model de önbellek de yeniden kurulur), statik durum yok.
 */
public final class KlipOnbellegi {
	/** Modellerde ayak hizası (piksel, model uzayında aşağı artı): {@link Klip#KOK} bu noktadan döner / ölçeklenir. */
	public static final float AYAK_Y = 24;

	private static final Quaternionf DONUS = new Quaternionf();
	private static final Vector3f NOKTA = new Vector3f();

	private final Function<String, ModelPart> kemikBul;
	private final float konumOlcegi;
	private final String model;
	private final Map<Klip, PisirilmisKlip> duz = new IdentityHashMap<>(), ayna = new IdentityHashMap<>();

	/**
	 * @param kemikBul ortak kemik adı → parça (yoksa null) @param konumOlcegi kliplerdeki piksel ofsetlerinin çarpanı
	 * (oyuncu boyundaki model 1) @param model hata iletisinde görünecek ad
	 */
	public KlipOnbellegi(Function<String, ModelPart> kemikBul, float konumOlcegi, String model) {
		this.kemikBul = kemikBul;
		this.konumOlcegi = konumOlcegi;
		this.model = model;
	}

	public PisirilmisKlip al(Klip klip, boolean aynali) {
		Map<Klip, PisirilmisKlip> m = aynali ? ayna : duz;
		PisirilmisKlip p = m.get(klip);
		if (p == null) {
			p = PisirilmisKlip.pisir(klip, kemikBul, aynali, konumOlcegi, model);
			m.put(klip, p);
		}
		return p;
	}

	/**
	 * Klipler kökü yalnız döndürür / ölçekler; kök model uzayının başlangıcında (boyun hizası) durduğu için öyle bırakılırsa
	 * ayaklar yerden kayar. Bu, dönüşü ve ölçeği ayak hizasına taşır (konumu düzeltir). Bütün klipler uygulandıktan sonra
	 * bir kez çağrılır.
	 */
	public static void kokuAyagaBagla(ModelPart kok) {
		if (kok.xRot == 0 && kok.yRot == 0 && kok.zRot == 0 && kok.yScale == 1) return;
		NOKTA.set(0, AYAK_Y * kok.yScale, 0);
		DONUS.rotationZYX(kok.zRot, kok.yRot, kok.xRot).transform(NOKTA);
		kok.x -= NOKTA.x;
		kok.y += AYAK_Y - NOKTA.y;
		kok.z -= NOKTA.z;
	}
}
