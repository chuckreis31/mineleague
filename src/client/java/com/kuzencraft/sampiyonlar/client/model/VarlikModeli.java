package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.KlipOnbellegi;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * Oyuncu modelinin <b>yerine</b> çizilen modellerin tabanı (tam model: yaratıklar; minik: {@link MinikModel}). Vanilya
 * yaratık modelleri gibi ayakları y = 24'te durur, öne (−Z) bakar. Alt sınıf {@link #poz}'da sürekli hareketi yazar
 * (bakış, nefes, yürüme döngüsü); tetiklenen klip (düz vuruş, yetenek, geri çağırma) burada, pozun üstüne uygulanır.
 * <p>Aynı model nesnesi o şampiyonu oynayan herkes için kullanılır ve çizim ertelemelidir: bütün poz her çağrıda
 * {@code setupAnim(durum)} içinde durumdan yeniden kurulur, modelde oyuncuya özel alan tutulmaz.
 */
public class VarlikModeli extends EntityModel<AvatarRenderState> {
	protected final ModelPart kok;
	private final KlipOnbellegi klipler;
	/** Görünüş bayrağı kuralları ({@link ModelKurucu#gizle}); yoksa null. Açılışta bir kez yazılır. */
	GorunusKurali @org.jspecify.annotations.Nullable [] gorunus;

	public VarlikModeli(ModelPart kok) {
		this(kok, 1);
	}

	/** @param konumOlcegi ortak kliplerdeki piksel ofsetlerinin çarpanı (oyuncu boyundaki model 1, minik ~0.55) */
	protected VarlikModeli(ModelPart kok, float konumOlcegi) {
		super(kok);
		this.kok = kok;
		Function<String, ModelPart> bul = kok.createPartLookup();
		this.klipler = new KlipOnbellegi(ad -> Klip.KOK.equals(ad) ? kok : bul.apply(ad), konumOlcegi, getClass().getSimpleName());
	}

	@Override
	public final void setupAnim(AvatarRenderState s) {
		super.setupAnim(s); // bütün parçalar başlangıç pozuna
		GorunusKurali.sifirla(gorunus);
		poz(s);
		SampiyonRenderState ek = (SampiyonRenderState) s;
		Klip klip = ek.sampiyonlar$klip();
		if (klip != null) klipler.al(klip, ek.sampiyonlar$klipAyna()).uygula(ek.sampiyonlar$klipSaniye(), 1);
		GorunusKurali.uygula(gorunus, s);
		KlipOnbellegi.kokuAyagaBagla(kok);
	}

	/** Açılışta ({@link ModelKurucu}): klibi şimdi bağlar; şampiyonun kendi klibinde modelde olmayan kemik varsa hata verir. */
	final void dogrula(Klip klip) {
		klipler.al(klip, false);
	}

	/** Sürekli hareket: kafa bakışı, nefes, yürüme. Parçalar başlangıç pozunda gelir. */
	protected void poz(AvatarRenderState s) {}

	/**
	 * Yürüme döngüsü klibini adım mesafesine göre uygular (klip döngülü olmalı; süresi mesafeye bağlıdır, veride aranmaz).
	 * @param hiz adım sıklığı çarpanı @param guc klibin tam güce ulaştığı yürüme hızının tersi (vanilya yaratıklarda 2-2.5)
	 */
	protected final void yuru(Klip dongu, AvatarRenderState s, float hiz, float guc) {
		float karisim = Math.min(s.walkAnimationSpeed * guc, 1);
		if (karisim <= 0) return;
		klipler.al(dongu, false).uygula(s.walkAnimationPos * 0.05F * hiz, karisim);
	}

	/** Klibi verilen anda (yazım çizelgesi, sn) uygular: modelin kendi sürekli klipleri için (ör. kuyruk sallama). */
	protected final void uygula(Klip klip, float saniye, float karisim) {
		klipler.al(klip, false).uygula(saniye, karisim);
	}
}
