package com.kuzencraft.sampiyonlar.client.model.anim;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

/**
 * Bir anahtar kare klibi: Minecraft'ın {@link AnimationDefinition}'ı (Blockbench "Java (Mojang)" animasyon dışa aktarımıyla
 * aynı biçim) + ad. Kemik adları <b>ortak adlardır</b> ({@link #KOK}, {@code kafa}, {@code govde}, {@code sag_kol},
 * {@code sol_kol}, {@code sag_bacak}, {@code sol_bacak}, {@link #SILAH}); oyuncu modelinde vanilya kemiklerine, tam / minik
 * modellerde aynı adlı parçalara bağlanır ({@link KlipOnbellegi}). Değerler <b>eklenir</b> (o anki pozun üstüne), klip sıfır
 * ofsetle başlayıp bitmelidir (döngülüler hariç).
 * <p>
 * <b>Süre klipte yazmaz.</b> Tanımdaki uzunluk yalnız "yazım zaman çizelgesi"dir (genelde 1.0: kare zamanları = oran);
 * gerçek süre veriden gelir ve çizelge ona gerilir: {@code lol/animasyon.json → mcKlipSuresi.<ad>}, şampiyonun kendi klibi
 * için {@code lol/sampiyonlar/<id>.json → mcKlipSuresi.<ad>} ({@link com.kuzencraft.sampiyonlar.client.model.Baglama}).
 */
public final class Klip {
	/** Bütün model (ayak hizasından döner / ölçeklenir): gövde eğme, dönme, sıçrama. */
	public static final String KOK = "kok";
	/**
	 * Eldeki silah: insan modelinde eşyanın tutuş noktasından döner; tam / minik modelde bu adda kemik yoksa ana eldeki
	 * {@code sag_silah} (sol elli oyuncuda {@code sol_silah}) oynar ({@code MinikIskelet.elde}), o da yoksa atlanır.
	 */
	public static final String SILAH = "silah";

	public final String ad;
	public final AnimationDefinition tanim;
	/** Ortak kitaplık klibi: modelde olmayan kemik sessizce atlanır. Şampiyonun kendi klibinde eksik kemik hatadır. */
	public final boolean ortak;

	private Klip(String ad, AnimationDefinition tanim, boolean ortak) {
		this.ad = ad;
		this.tanim = tanim;
		this.ortak = ortak;
	}

	/** Ortak kitaplık klibi ({@link Klipler}); süresi {@code animasyon.json → mcKlipSuresi.<ad>}. */
	public static Klip ortak(String ad, AnimationDefinition tanim) {
		return new Klip(ad, tanim, true);
	}

	/** Şampiyonun kendi klibi (model dosyasında); süresi {@code sampiyonlar/<id>.json → mcKlipSuresi.<ad>}. */
	public static Klip ozel(String ad, AnimationDefinition tanim) {
		return new Klip(ad, tanim, false);
	}

	public boolean dongulu() {
		return tanim.looping();
	}

	@Override
	public String toString() {
		return ad;
	}

	// --- Yazım yardımcıları (model dosyalarında: import static ...Klip.*) ------------------------------------------

	/** Dönüş kanalı (derece; {@link #k}). */
	public static AnimationChannel don(Keyframe... kareler) {
		return new AnimationChannel(AnimationChannel.Targets.ROTATION, kareler);
	}

	/** Konum kanalı (piksel; {@link #p}). */
	public static AnimationChannel tasi(Keyframe... kareler) {
		return new AnimationChannel(AnimationChannel.Targets.POSITION, kareler);
	}

	/** Ölçek kanalı ({@link #o}). */
	public static AnimationChannel olcek(Keyframe... kareler) {
		return new AnimationChannel(AnimationChannel.Targets.SCALE, kareler);
	}

	/** Dönüş karesi: {@code t} anında (x, y, z) derece ofset, yumuşak geçiş. */
	public static Keyframe k(float t, float x, float y, float z) {
		return new Keyframe(t, KeyframeAnimations.degreeVec(x, y, z), AnimationChannel.Interpolations.CATMULLROM);
	}

	/** Dönüş karesi, doğrusal geçiş (sabit hızlı dönme, keskin vuruş). */
	public static Keyframe kd(float t, float x, float y, float z) {
		return new Keyframe(t, KeyframeAnimations.degreeVec(x, y, z), AnimationChannel.Interpolations.LINEAR);
	}

	/** Konum karesi: piksel ofset; y yukarı artı (Blockbench gibi), z öne eksi. */
	public static Keyframe p(float t, float x, float y, float z) {
		return new Keyframe(t, KeyframeAnimations.posVec(x, y, z), AnimationChannel.Interpolations.CATMULLROM);
	}

	/** Konum karesi, doğrusal geçiş (yere iniş gibi keskin hareket). */
	public static Keyframe pd(float t, float x, float y, float z) {
		return new Keyframe(t, KeyframeAnimations.posVec(x, y, z), AnimationChannel.Interpolations.LINEAR);
	}

	/** Ölçek karesi: 1 = değişmez. */
	public static Keyframe o(float t, float x, float y, float z) {
		return new Keyframe(t, KeyframeAnimations.scaleVec(x, y, z), AnimationChannel.Interpolations.CATMULLROM);
	}
}
