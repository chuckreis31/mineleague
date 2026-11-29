package com.kuzencraft.sampiyonlar.client.model.anim;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.o;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.olcek;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import net.minecraft.client.animation.AnimationDefinition;

/**
 * Ortak klip kitaplığı: insan ve minik modellerin paylaştığı hareketler, ağır silah seti ve diz çökme (Kral Muhafızı pilotundan),
 * minikte yüze getirme (Zehirli İzci'den), yaratık klipleri (Doymaz Canavar'dan; ortak yaratık kemik adlarıyla). Hareketin
 * <b>türü</b> LoL'den, çizimi özgün.
 * Şampiyon model dosyası yuvalarını ve düz vuruşunu bunlara bağlar; uymuyorsa kendi klibini ({@link Klip#ozel}) yazar.
 * <p>
 * Yazım kuralları: çizelge 0..1 (süre veriden, {@code animasyon.json → mcKlipSuresi}); silahlı kol {@code sag_kol} (sol elli
 * oyuncuda ayna otomatik); vuruş anı çizelgenin ilk üçte birinde (hasar tıkla aynı anda işler, kol gecikmesin); gövde
 * hareketi {@code kok} ile (oyuncu modelinde {@code govde} dönünce kollar ve kafa gövdeyle gelmez). Eksenler (derece,
 * model öne −Z'ye bakar): kol x− = öne/yukarı kalkar, sağ kol y− = içe (göğsün önüne), z+ = yana açılır (sol kolda y ve z
 * ters); {@code kok} x+ = öne eğilir; {@code silah} x− = ucu ileri (kolun doğrultusuna) yatırır, x+ = geriye. Eksenler
 * kontak sayfasından doğrulandı ({@code model_onizleme.py --kitaplik}). Yeni klip eklersen süresini {@code animasyon.json}'a da yaz
 * (yoksa oyun açılırken hata verir).
 */
public final class Klipler {
	private Klipler() {}

	/** Tek el kılıç savurma: sağ üstten sol alta çapraz kesiş. */
	public static final Klip KILIC_SAVURMA = Klip.ortak("kilic_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, -125, 28, 25), k(0.34F, -50, -48, -8), k(0.55F, -22, -36, -4), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, 14, 0, -10), k(0.34F, -14, 0, -4), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, 0, -16, 0), k(0.36F, 0, 22, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.16F, 20, 0, 0), k(0.36F, -35, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Çift el savurma: silahı iki elle başın üstüne kaldırıp öne indirme. */
	public static final Klip CIFT_EL_SAVURMA = Klip.ortak("cift_el_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.22F, -165, -22, 0), k(0.4F, -48, -26, 0), k(0.6F, -40, -24, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.22F, -165, 22, 0), k(0.4F, -48, 30, 0), k(0.6F, -40, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.22F, -9, 0, 0), k(0.42F, 13, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.22F, 30, 0, 0), k(0.42F, -45, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Saplama: kolu geri çekip silahı ileri itme (mızrak, hançer, rapier). */
	public static final Klip SAPLAMA = Klip.ortak("saplama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -25, 30, 12), k(0.34F, -88, -8, 0), k(0.55F, -84, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.18F, 0, 0, 2), p(0.34F, 0, 0, -3), p(0.55F, 0, 0, -2.5F), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, -4, -14, 0), k(0.36F, 8, 12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.18F, -30, 0, 0), k(0.34F, -80, 0, 0), k(0.55F, -80, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Ok germe: sol kol yayı ileri tutar, sağ kol kirişi çekip bırakır. */
	public static final Klip OK_GERME = Klip.ortak("ok_germe", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -88, 18, 0), k(0.7F, -88, 18, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -88, -40, 0), k(0.55F, -84, -12, 0), k(0.62F, -86, -44, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 0), p(0.55F, 0, 0, 3), p(0.62F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 0, -22, 0), k(0.7F, 0, -22, 0), k(1, 0, 0, 0)))
			.build());

	/** Ateş etme: silahı nişana kaldırma, geri tepme (tabanca, tüfek, üfleme borusu). */
	public static final Klip ATES_ETME = Klip.ortak("ates_etme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -86, -6, 0), k(0.24F, -108, -6, 0), k(0.45F, -86, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.14F, 0, 0, 0), p(0.24F, 0, 0, 1.5F), p(0.45F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.24F, -5, 0, 0), k(0.5F, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, -70, 0, 0), k(0.45F, -70, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Büyü fırlatma: eli omuz üstüne çekip öne savurma. */
	public static final Klip BUYU_FIRLATMA = Klip.ortak("buyu_firlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -150, 24, 14), k(0.38F, -78, -18, 0), k(0.6F, -62, -14, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -18, 0, -14), k(0.4F, 12, 0, -6), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -5, -14, 0), k(0.4F, 8, 14, 0), k(1, 0, 0, 0)))
			.build());

	/** Yere vurma: iki kolu kaldırıp çömelerek yere indirme. */
	public static final Klip YERE_VURMA = Klip.ortak("yere_vurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -170, 14, 0), k(0.42F, -35, -12, 0), k(0.7F, -30, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -170, -14, 0), k(0.42F, -35, 12, 0), k(0.7F, -30, 10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -10, 0, 0), k(0.44F, 26, 0, 0), k(0.7F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -14, 0, 0), k(0.44F, -16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kanal (döngülü): iki el önde, hafif salınım (geri çağırma, uzun büyüler). */
	public static final Klip KANAL = Klip.ortak("kanal", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation("sag_kol", don(k(0, -52, -22, 0), k(0.5F, -62, -26, 0), k(1, -52, -22, 0)))
			.addAnimation("sol_kol", don(k(0, -52, 22, 0), k(0.5F, -62, 26, 0), k(1, -52, 22, 0)))
			.addAnimation("kafa", don(k(0, 12, 0, 0), k(0.5F, 16, 0, 0), k(1, 12, 0, 0)))
			.build());

	/** Dönme (döngülü): kollar yana açık, bütün gövde kendi ekseninde bir tam tur. */
	public static final Klip DONME = Klip.ortak("donme", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, don(kd(0, 0, 0, 0), kd(1, 0, -360, 0)))
			.addAnimation("sag_kol", don(k(0, -20, 0, 78), k(1, -20, 0, 78)))
			.addAnimation("sol_kol", don(k(0, 0, 0, -60), k(1, 0, 0, -60)))
			.addAnimation(Klip.SILAH, don(k(0, -75, 0, 0), k(1, -75, 0, 0)))
			.build());

	/** Sıçrama: çöküp yukarı fırlama, bacakları toplama. */
	public static final Klip SICRAMA = Klip.ortak("sicrama", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -2, 0), p(0.45F, 0, 7, 0), p(0.8F, 0, 1, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 10, 0, 0), k(0.45F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.45F, -35, 0, 0), k(0.85F, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.45F, 25, 0, 0), k(0.85F, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 30, 0, 10), k(0.45F, -140, 0, 20), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 30, 0, -10), k(0.45F, -140, 0, -20), k(1, 0, 0, 0)))
			.build());

	// --- Ağır kılıç seti (insan; Kral Muhafızı pilotundan). Taban vanilya eşya tutma pozu; taşıma pozu (TasimaPozu) klipte
	// yumuşakça bu tabana geçer. silah x ≈ −88 = kılıç kolun uzantısı (göğe kaldırmada da bu; yoksa namlu arkaya yatar).

	/** Ağır çapraz: sağ üstten sol alta ağır kesiş (düz vuruş sırasının ilki: {@code duzVurus(AGIR_CAPRAZ).sirayla(AGIR_TERS, AGIR_DIKEY)}). */
	public static final Klip AGIR_CAPRAZ = Klip.ortak("agir_capraz", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -150, 35, 35), k(0.3F, -55, -50, -10), k(0.5F, -38, -45, -5), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -30, 0, -15), k(0.3F, -10, 0, -6), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, -4, -22, 0), k(0.32F, 6, 26, 0), k(0.55F, 4, 16, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, 20, 0, 0), k(0.3F, -85, 0, 0), k(0.5F, -85, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Ağır ters: soldan sağa ters yatay savurma (kılıç kolun doğrultusunda). */
	public static final Klip AGIR_TERS = Klip.ortak("agir_ters", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, -62, -75, 0), k(0.32F, -52, 50, 10), k(0.5F, -42, 65, 15), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, -20, 0, -10), k(0.32F, 10, 0, -20), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, 0, 24, 0), k(0.34F, 4, -26, 0), k(0.55F, 2, -14, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.16F, -88, 0, 0), k(0.32F, -88, 0, 0), k(0.5F, -80, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Ağır dikey: iki elle başın üstünden dikey indirme. */
	public static final Klip AGIR_DIKEY = Klip.ortak("agir_dikey", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -165, -20, 0), k(0.32F, -50, -25, 0), k(0.5F, -42, -22, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -183, 25, 0), k(0.32F, -68, 32, 0), k(0.5F, -60, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, -8, 0, 0), k(0.34F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.18F, 25, 0, 0), k(0.32F, -80, 0, 0), k(0.5F, -80, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Göğe kaldırma: silahı göğe kaldırıp hazırlanma (güçlendirme, Q / R hazırlığı); öbür kol yana açık, göğüs önde. */
	public static final Klip GOGE_KALDIRMA = Klip.ortak("goge_kaldirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -160, -10, 12), k(0.6F, -155, -10, 12), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -40, 0, -20), k(0.6F, -30, 0, -15), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, -88, 0, 0), k(0.6F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -15, 0, 0), k(0.6F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -6, 0, 0), k(0.6F, -4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Ağır indirme: iki elle sıçrayıp ağır yukarıdan indirme, öne hamle (güçlenen vuruş). */
	public static final Klip AGIR_INDIRME = Klip.ortak("agir_indirme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -175, -15, 0), k(0.3F, -40, -25, 0), k(0.55F, -40, -22, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -193, 20, 0), k(0.3F, -58, 32, 0), k(0.55F, -58, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -14, 0, 0), k(0.3F, 26, 0, 0), k(0.55F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, 1.5F, 0), p(0.3F, 0, 0, -2), p(0.55F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, 20, 0, 0), k(0.3F, -80, 0, 0), k(0.55F, -78, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), k(0.3F, -25, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -30, 0, 0), k(0.55F, -28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 20, 0, 0), k(0.55F, 18, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Siper: silahı iki elle öne dikip siper alma, ayaklar açık (kalkan, koruma, kanal). */
	public static final Klip SIPER = Klip.ortak("siper", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -35, -38, 0), k(0.75F, -35, -38, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -53, 40, 0), k(0.75F, -53, 40, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, 36, 0, 0), k(0.75F, 36, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -4, 0, 0), k(0.75F, -4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 6, 0, 0), k(0.75F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -10, 0, 6), k(0.75F, -10, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 12, 0, -6), k(0.75F, 12, 0, -6), k(1, 0, 0, 0)))
			.build());

	/** Kılıçla dönme (döngülü): kılıç yana uzanmış, bütün gövde kendi ekseninde bir tam tur ({@link #DONME}'nin ağır silahlısı). */
	public static final Klip KILIC_DONME = Klip.ortak("kilic_donme", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, don(kd(0, 0, 0, 0), kd(1, 0, -360, 0)))
			.addAnimation("sag_kol", don(k(0, -15, 0, 80), k(1, -15, 0, 80)))
			.addAnimation("sol_kol", don(k(0, -10, 0, -55), k(1, -10, 0, -55)))
			.addAnimation(Klip.SILAH, don(k(0, -80, 0, 0), k(1, -80, 0, 0)))
			.build());

	/** Gökten indirme: silahı iki elle göğe kaldırıp sertçe indirme (indirme anı ~0,26; gökten inen darbe, infaz). */
	public static final Klip GOKTEN_INDIRME = Klip.ortak("gokten_indirme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -175, -12, 6), k(0.22F, -178, -12, 6), k(0.29F, -35, -24, 0), k(0.6F, -32, -22, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -193, 14, -6), k(0.22F, -196, 14, -6), k(0.29F, -53, 30, 0), k(0.6F, -50, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, -88, 0, 0), k(0.22F, -88, 0, 0), k(0.29F, -85, 0, 0), k(0.6F, -82, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.14F, -30, 0, 0), k(0.22F, -32, 0, 0), k(0.29F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, -8, 0, 0), k(0.22F, -10, 0, 0), k(0.29F, 24, 0, 0), k(0.6F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.29F, -28, 0, 0), k(0.6F, -26, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.29F, 18, 0, 0), k(0.6F, 16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Diz çökme (insanların varsayılan geri çağırması): silahı önüne saplayıp diz çökme, başı eğik. Döngüsüz: süre sunucunun
	 * kanal süresine gerilir (giriş / çıkış ilk ve son %5'te), bozulunca kesilir. Silahsız şampiyonda eller dizde gibi durur.
	 */
	public static final Klip DIZ_COKME = Klip.ortak("diz_cokme", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.05F, 0, -6, 0), p(0.96F, 0, -6, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.05F, 72, 0, 0), k(0.96F, 72, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.05F, -62, 0, 0), k(0.96F, -62, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.05F, -62, -35, 0), k(0.5F, -60, -35, 0), k(0.96F, -62, -35, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.05F, -62, 40, 0), k(0.5F, -60, 40, 0), k(0.96F, -62, 40, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.05F, -170, 0, 0), k(0.96F, -170, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.05F, 18, 0, 0), k(0.5F, 24, 0, 0), k(0.96F, 18, 0, 0), k(1, 0, 0, 0)))
			.build());

	// --- Mızrak / uzun saplı silah seti (insan; Hilal Mızrak ve Sancak Prensi'nden). Taban vanilya eşya tutma pozu; taşıma
	// TasimaPozu.ASA (mızrak sağ yanda dik; ONDE_DIK uzun sapta yüzü kapatır). silah x ≈ −88 = sap kolun uzantısı.

	/** Mızrakla kesme (düz vuruş): iki elle başın üstünden çapraz aşağı indirme; ağız öne gelir (vuruş 0,32). */
	public static final Klip MIZRAK_KESME = Klip.ortak("mizrak_kesme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -150, 24, 18), kd(0.32F, -52, -38, -6), k(0.55F, -42, -34, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -122, -8, -10), k(0.32F, -52, 30, 0), k(0.55F, -46, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, 8, 0, 0), kd(0.32F, -72, 0, 0), k(0.55F, -70, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -4, -18, 0), k(0.34F, 8, 20, 0), k(0.55F, 5, 12, 0), k(1, 0, 0, 0)))
			.build());

	/** İki elle saplama (düz vuruş): sapı bele çekip iki elle alçaktan ileri iter, sağ ayak öne (vuruş 0,32). */
	public static final Klip MIZRAK_IKI_EL_SAPLAMA = Klip.ortak("mizrak_iki_el_saplama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -32, 22, 10), kd(0.32F, -76, -6, 0), k(0.55F, -72, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.18F, 0, 0, 2.5F), pd(0.32F, 0, 0, -3.5F), p(0.55F, 0, 0, -3), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -40, 30, 0), k(0.32F, -72, 26, 0), k(0.55F, -68, 24, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.18F, -62, 0, 0), k(0.32F, -86, 0, 0), k(0.55F, -84, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, -4, -16, 0), kd(0.34F, 12, 8, 0), k(0.55F, 10, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.34F, -28, 0, 0), k(0.55F, -26, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.34F, 18, 0, 0), k(0.55F, 16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Üstten saplama (düz vuruş): sapı omuz üstüne kaldırıp ucu aşağı-ileri sert saplar (vuruş 0,3). */
	public static final Klip MIZRAK_UST_SAPLAMA = Klip.ortak("mizrak_ust_saplama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -160, 10, 10), kd(0.3F, -100, -4, 0), k(0.55F, -96, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, -1, 1.5F), pd(0.3F, 0, 0, -3), p(0.55F, 0, 0, -2.5F), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -40, 0, -16), k(0.3F, -20, 0, -20), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -60, 0, 0), kd(0.3F, -100, 0, 0), k(0.55F, -98, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -6, -10, 0), kd(0.32F, 10, 8, 0), k(0.55F, 8, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.32F, -20, 0, 0), k(0.55F, -18, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Hazır duruş (güçlenme): sap iki elle önde yatay, ucu hedefe, dizler kırık; bekler. */
	public static final Klip MIZRAK_HAZIR_DURUS = Klip.ortak("mizrak_hazir_durus", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -58, -12, 0), k(0.75F, -56, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -66, 36, 0), k(0.75F, -64, 34, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, -78, 0, 0), k(0.75F, -76, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, 6, -12, 0), k(0.75F, 6, -10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, -1, 0), p(0.75F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -14, 0, 6), k(0.75F, -14, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 16, 0, -6), k(0.75F, 16, 0, -6), k(1, 0, 0, 0)))
			.build());

	/** Yukarı savurma: sapı geriden-alttan kaldırıp ağızla yukarı savurur (0,3; havaya kaldıran vuruş). */
	public static final Klip MIZRAK_YUKARI_SAVURMA = Klip.ortak("mizrak_yukari_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 28, 10, 14), kd(0.3F, -132, -10, 6), k(0.55F, -124, -10, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -18, 0, -10), k(0.3F, -120, 10, -6), k(0.55F, -112, 10, -6), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -70, 0, 0), k(0.3F, -88, 0, 0), k(0.55F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 12, 12, 0), kd(0.3F, -10, -10, 0), k(0.55F, -8, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 8, 0, 0), k(0.3F, -18, 0, 0), k(0.55F, -14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -16, 0, 0), k(0.3F, 6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Atılış (uzun saplama hamlesi): sapı iki elle bele çekip gövdeyi geri yaslar (0-0,45), 0,57'de öne hamle ederek uzun
	 * saplama, sağ bacak önde; toparlanma. Gecikmeli yetenekte süreyi gecikme / 0,57 seç (0,4 sn → 0,7 sn).
	 */
	public static final Klip MIZRAK_ATILIS = Klip.ortak("mizrak_atilis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.4F, -30, 26, 12), k(0.48F, -34, 26, 12), kd(0.57F, -90, -4, 0), k(0.8F, -86, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.45F, 0, 0, 3), pd(0.57F, 0, 0, -4), p(0.8F, 0, 0, -3.5F), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.4F, -40, 30, 0), k(0.48F, -42, 30, 0), kd(0.57F, -80, 26, 0), k(0.8F, -76, 24, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.4F, -70, 0, 0), k(0.57F, -90, 0, 0), k(0.8F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.4F, -8, -18, 0), k(0.48F, -9, -20, 0), kd(0.57F, 16, 6, 0), k(0.8F, 13, 4, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.45F, 0, -0.5F, 0), pd(0.57F, 0, -1.2F, 0), p(0.8F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.45F, 8, 0, 0), kd(0.57F, -36, 0, 0), k(0.8F, -32, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.45F, -10, 0, 0), kd(0.57F, 24, 0, 0), k(0.8F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.45F, -6, 14, 0), k(0.57F, 6, -4, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Dönerek süpürme (ağır / uzun silah): silahı sağa kurar, gövde sağa burulur (0-0,3); kollar yana açık, silah kolun
	 * uzantısı, bütün gövde 0,3-0,52 arası bir tam tur döner (süpürme 0,39), toparlanma. Hilal Mızrak; balta ve kılıçla da
	 * olur ({@link #KILIC_DONME} döngülü olanı). Tam tur {@code kok} y 360°: kareler kesintisiz sayılır (−314, −360), 360'a
	 * sarılırsa Catmull-Rom ters yöne döner.
	 */
	public static final Klip DONEREK_SUPURME = Klip.ortak("donerek_supurme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.28F, -42, 30, 48), k(0.34F, -16, 0, 82), k(0.6F, -16, 0, 82), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.28F, -52, 30, 0), k(0.34F, -10, 0, -55), k(0.6F, -10, 0, -55), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.28F, -60, 0, 0), k(0.34F, -84, 0, 0), k(0.6F, -84, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.28F, -4, 44, 0), kd(0.3F, -4, 46, 0), kd(0.52F, 4, -314, 0), k(0.7F, 0, -360, 0), k(1, 0, -360, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, -1.5F, 0), p(0.6F, 0, -1.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -14, 0, 10), k(0.6F, -14, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 12, 0, -10), k(0.6F, 12, 0, -10), k(1, 0, 0, 0)))
			.build());

	// --- Minik ---------------------------------------------------------------------------------------------------------

	// Yüze getirme duruşu (Zehirli İzci'nin üflemesinden): kısa minik kolu ağza yetişsin diye omuz öne-içe kayar, kol içe döner,
	// elde tutulan (silah → sag_silah) kendi ekseninde döner ki namlu tam öne baksın, arka ucu yüzde kalsın. Konum ofsetleri
	// minikte KONUM_OLCEGI ile küçülür: piksel yazmak için 1 / KONUM_OLCEGI ile çarpılmış.
	private static final float MPX = 1 / com.kuzencraft.sampiyonlar.client.model.MinikIskelet.KONUM_OLCEGI;
	/** Yüze getirme duruşunun açıları (derece): ana kol, elde tutulan, destekleyen kol; omuz kayması (piksel). */
	public static final float[] YUZ_KOL = {-101, -40, -6}, YUZ_SILAH = {112, -63, 0}, YUZ_DESTEK = {-105, 45, 6};
	public static final float YUZ_OMUZ_X = 0.6F, YUZ_OMUZ_Y = 0.3F, YUZ_OMUZ_Z = -2;

	/**
	 * Yüze getirip nişan alma (minik; üfleme borusu, top, tüfek): elde tutulanı ağız / göz hizasına kaldırır, öbür el önden
	 * destekler, %18'de kısa geri tepme, toparlanma. Elde tutulan {@code MinikIskelet.elde(kok, "silah", ...)} ile takılmış
	 * olmalı (yön: tutuş noktasından −z'ye uzanır). İnsan modelinde {@code silah} açıları uymaz: insanda {@link #ATES_ETME}.
	 */
	public static final Klip YUZE_GETIRME = Klip.ortak("yuze_getirme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, YUZ_KOL[0], YUZ_KOL[1], YUZ_KOL[2]), k(0.18F, YUZ_KOL[0] - 4, YUZ_KOL[1], YUZ_KOL[2]),
					k(0.5F, YUZ_KOL[0], YUZ_KOL[1], YUZ_KOL[2]), k(0.8F, -20, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.1F, YUZ_OMUZ_X * MPX, YUZ_OMUZ_Y * MPX, YUZ_OMUZ_Z * MPX),
					p(0.5F, YUZ_OMUZ_X * MPX, YUZ_OMUZ_Y * MPX, YUZ_OMUZ_Z * MPX), p(0.8F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.1F, YUZ_SILAH[0], YUZ_SILAH[1], YUZ_SILAH[2]),
					k(0.5F, YUZ_SILAH[0], YUZ_SILAH[1], YUZ_SILAH[2]), k(0.8F, 15, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, YUZ_DESTEK[0], YUZ_DESTEK[1], YUZ_DESTEK[2]),
					k(0.5F, YUZ_DESTEK[0], YUZ_DESTEK[1], YUZ_DESTEK[2]), k(0.8F, -10, 5, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.12F, -YUZ_OMUZ_X * MPX, YUZ_OMUZ_Y * MPX, YUZ_OMUZ_Z * MPX),
					p(0.5F, -YUZ_OMUZ_X * MPX, YUZ_OMUZ_Y * MPX, YUZ_OMUZ_Z * MPX), p(0.8F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 5, 0, 0), k(0.18F, 1, 0, 0), k(0.5F, 5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -3, 0, 0), k(0.2F, 5, 0, 0), k(0.5F, 2, 0, 0), k(1, 0, 0, 0)))
			.build());

	// Minik ağır silah indirme (Küçük Çekiç'ten). Elde tutulanın dünyadaki doğrultusu φ = kol açısı a + elde tutulanın açısı
	// (0 = dik yukarı, +90 = öne yatay, −90 = arkaya yatay, ±180 = aşağı); taban: tutan kol −14,3° (MinikModel.TUTAN_ACI),
	// elde tutulan +14,3° (Küçük Çekiç'in çekici dik dursun diye). Ekler: kol = a + 14,3, silah = (φ − a) − 14,3. Bütün tur
	// boyunca φ'yi kesintisiz say (−110 → −300): Catmull-Rom sayısal ara değer; 360'a sarmak yönü ters çevirir.
	// Baş üstü kurma (a −165, φ −95: başı kafanın arkasında yatay; φ −135 "sürükleme" gibi okundu) ve önde yere vuruş
	// (a −45, φ +105: baş yerde). Elde tutulan MinikIskelet.elde(kok, "silah", ...) ile takılı olmalı.
	private static final float[] MINIK_KUR = {-150.7F, 55.7F}, MINIK_VUR = {-30.7F, 135.7F};

	/** Minik ağır indirme (düz vuruş): iki elle baş üstüne kaldırıp önüne indirir (%26), gövde öne kapanır, sol el sapta. */
	public static final Klip MINIK_AGIR_INDIRME = minikIndirme("minik_agir_indirme", 0);
	/** Minik ağır çapraz: aynı indirme sağ omuz üstünden çapraz (gövde sağa burulup sola döner); sırayla {@link #MINIK_AGIR_INDIRME}. */
	public static final Klip MINIK_AGIR_CAPRAZ = minikIndirme("minik_agir_capraz", 1);

	private static Klip minikIndirme(String ad, float capraz) {
		float bur = 28 * capraz, kz = 30 * capraz;
		return Klip.ortak(ad, AnimationDefinition.Builder.withLength(1)
				.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, MINIK_KUR[0], 0, kz), kd(0.26F, MINIK_VUR[0], 0, -kz * 0.4F), k(0.45F, MINIK_VUR[0], 0, -kz * 0.4F),
						k(0.8F, -8, 0, 0), k(1, 0, 0, 0)))
				.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, MINIK_KUR[1], 0, 0), kd(0.26F, MINIK_VUR[1], 0, 0), k(0.45F, MINIK_VUR[1], 0, 0),
						k(0.8F, 5, 0, 0), k(1, 0, 0, 0)))
				.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -150, 0, 22 + kz * 0.5F), kd(0.26F, -38, 0, 28), k(0.45F, -38, 0, 28),
						k(0.8F, -8, 0, 0), k(1, 0, 0, 0)))
				.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -9, bur, 0), kd(0.26F, 14, -bur * 0.8F, 0), k(0.45F, 12, -bur * 0.6F, 0), k(1, 0, 0, 0)))
				.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, 0.4F * MPX, 0), p(0.26F, 0, -0.8F * MPX, 0), p(0.45F, 0, -0.6F * MPX, 0), p(1, 0, 0, 0)))
				.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, -14, -bur * 0.5F, 0), k(0.26F, 10, bur * 0.4F, 0), k(0.5F, 6, 0, 0), k(1, 0, 0, 0)))
				.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, 8, 0, 0), k(0.26F, -26, 0, 0), k(0.5F, -20, 0, 0), k(1, 0, 0, 0)))
				.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, -6, 0, 0), k(0.26F, 18, 0, 0), k(0.5F, 14, 0, 0), k(1, 0, 0, 0)))
				.build());
	}

	// --- Yaratık (tam model; Doymaz Canavar pilotundan) ------------------------------------------------------------------
	// Kemik adları: kalca → karin → gogus zinciri, gogus altında kafa (+ cene), sag_kol / sol_kol → sag_on_kol → sag_el,
	// sag_bacak → sag_baldir → sag_ayak, kalca altında kuyruk1 → kuyruk2 → kuyruk3. Eksik kemik atlanır (kuyruksuz, çenesiz
	// yaratık da kullanır); eğim ve kol boyu farklıysa kendi klibini bundan kopyalayıp ayarla.

	/** Pençe: sağ pençe geriye-yukarı kalkar, çaprazına savrulur (vuruş ~0,36), yerine döner; göğüs ve kafa eşlik eder. */
	public static final Klip PENCE = Klip.ortak("pence", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -95, 20, 35), kd(0.36F, -40, -35, -10), k(0.6F, -20, -25, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.18F, -45, 0, 0), kd(0.36F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_el", don(k(0, 0, 0, 0), k(0.18F, 20, 0, 0), kd(0.36F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.18F, -6, 18, 0), kd(0.36F, 8, -22, 0), k(0.6F, 4, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 0, -10, 0), k(0.36F, 5, 12, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.3F, 18, 0, 0), k(0.6F, 0, 0, 0)))
			.build());

	/** Isırık: kafa geri çekilip çene açılır, öne atılıp kapanır (~0,34). */
	public static final Klip ISIRIK = Klip.ortak("isirik", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, -28, 0, 0), kd(0.34F, 22, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.18F, 55, 0, 0), kd(0.34F, -6, 0, 0), k(0.5F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.18F, -10, 0, 0), kd(0.34F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", tasi(p(0, 0, 0, 0), p(0.18F, 0, 1, 1.5F), p(0.34F, 0, -1, -3), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, 15, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, 15, 0, -10), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kükreme / çığlık: soluk alıp geri çekilir (göğüs şişer), 0,36'da kafayı öne atıp ağzını sonuna kadar açar, kollar
	 * geriye açılır; kafa titrer, sonra toparlanır. Gecikmeli yetenekte süreyi gecikme / 0,36 seç (Doymaz: 0,5 sn → 1,4 sn).
	 */
	public static final Klip KUKREME = Klip.ortak("kukreme", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.3F, -16, 0, 0), kd(0.36F, 14, 0, 0), k(0.75F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", olcek(o(0, 1, 1, 1), o(0.3F, 1.08F, 1.06F, 1.1F), o(0.38F, 1, 1, 1), o(1, 1, 1, 1)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -30, 0, 0), kd(0.36F, 8, 0, 0), kd(0.45F, 8, 5, 0), kd(0.52F, 8, -5, 0),
					kd(0.6F, 8, 5, 0), kd(0.68F, 8, -5, 0), k(0.76F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.3F, 15, 0, 0), kd(0.36F, 65, 0, 0), k(0.75F, 60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -20, 0, 10), kd(0.36F, 35, 0, 45), k(0.75F, 35, 0, 45), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -20, 0, -10), kd(0.36F, 35, 0, -45), k(0.75F, 35, 0, -45), k(1, 0, 0, 0)))
			.addAnimation("karin", don(k(0, 0, 0, 0), k(0.3F, -8, 0, 0), kd(0.36F, 6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Yere çökme (döngülü; yaratıkların geri çağırması): arka ayaklarının üstüne çöker (bütün model 5 piksel iner, bacaklar
	 * katlanır, ayaklar yerde kalır), pençeler önde yere dayalı, başı eğik; ağır nefes, kuyruk yana kıvrık. İniş ve bacak
	 * açıları Doymaz'ın dijitigrad bacağına göre: başka bacak boyunda ayak yere girmesin diye kontrol et.
	 */
	public static final Klip COKME = Klip.ortak("cokme", AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation(Klip.KOK, tasi(p(0, 0, -5, 0), p(1, 0, -5, 0)))
			.addAnimation("kalca", don(k(0, -8, 0, 0), k(1, -8, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, -40, 0, 0), k(1, -40, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, -40, 0, 0), k(1, -40, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 55, 0, 0), k(1, 55, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 55, 0, 0), k(1, 55, 0, 0)))
			.addAnimation("sag_ayak", don(k(0, -15, 0, 0), k(1, -15, 0, 0)))
			.addAnimation("sol_ayak", don(k(0, -15, 0, 0), k(1, -15, 0, 0)))
			.addAnimation("gogus", don(k(0, 4, 0, 0), k(0.5F, -3, 0, 0), k(1, 4, 0, 0)))
			.addAnimation("kafa", don(k(0, 28, 0, 0), k(0.5F, 20, 0, 0), k(1, 28, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.5F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, -10, 0, -4), k(1, -10, 0, -4)))
			.addAnimation("sol_kol", don(k(0, -10, 0, 4), k(1, -10, 0, 4)))
			.addAnimation("sag_el", don(k(0, -25, 0, 0), k(1, -25, 0, 0)))
			.addAnimation("sol_el", don(k(0, -25, 0, 0), k(1, -25, 0, 0)))
			.addAnimation("kuyruk1", don(k(0, 15, 35, 0), k(1, 15, 35, 0)))
			.addAnimation("kuyruk2", don(k(0, 0, 40, 0), k(1, 0, 40, 0)))
			.addAnimation("kuyruk3", don(k(0, 0, 40, 0), k(0.5F, 0, 48, 0), k(1, 0, 40, 0)))
			.build());

	/** Sol pençe ({@link #PENCE}'nin aynası; Fırtına Ayısı'ndan): düz vuruşta {@code duzVurus(PENCE).sirayla(SOL_PENCE)}. */
	public static final Klip SOL_PENCE = Klip.ortak("sol_pence", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -95, -20, -35), kd(0.36F, -40, 35, 10), k(0.6F, -20, 25, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.18F, -45, 0, 0), kd(0.36F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_el", don(k(0, 0, 0, 0), k(0.18F, 20, 0, 0), kd(0.36F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.18F, -6, -18, 0), kd(0.36F, 8, 22, 0), k(0.6F, 4, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 0, 10, 0), k(0.36F, 5, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.3F, 18, 0, 0), k(0.6F, 0, 0, 0)))
			.build());

	/**
	 * Oturma taslağı ({@link #OTURMA}'nın kanalları): kendi kemiklerini ekleyecek şampiyon bundan kurar, ör. şişen göbek ve
	 * şapka: {@code Klip.ozel("oturma", Klipler.oturmaTaslak().addAnimation("gobek", ...).build())} (Nehir Oburu).
	 */
	public static AnimationDefinition.Builder oturmaTaslak() {
		return AnimationDefinition.Builder.withLength(1.0F).looping()
				// kalça yere iner (kalçanın altı yerden 5 piksel), bacaklar öne uzanır, dizler kalkık; gövde geriye yaslanır
				.addAnimation(Klip.KOK, tasi(p(0, 0, -5, 0), p(1, 0, -5, 0)))
				.addAnimation("kalca", don(k(0, -14, 0, 0), k(1, -14, 0, 0)))
				.addAnimation("sag_bacak", don(k(0, -55, 12, 0), k(1, -55, 12, 0)))
				.addAnimation("sol_bacak", don(k(0, -55, -12, 0), k(1, -55, -12, 0)))
				.addAnimation("sag_baldir", don(k(0, 25, 0, 0), k(1, 25, 0, 0)))
				.addAnimation("sol_baldir", don(k(0, 25, 0, 0), k(1, 25, 0, 0)))
				.addAnimation("sag_ayak", don(k(0, 25, 0, 0), k(1, 25, 0, 0)))
				.addAnimation("sol_ayak", don(k(0, 25, 0, 0), k(1, 25, 0, 0)))
				.addAnimation("sag_kol", don(k(0, -40, -25, 20), k(1, -40, -25, 20)))
				.addAnimation("sol_kol", don(k(0, -40, 25, -20), k(1, -40, 25, -20)))
				.addAnimation("sag_on_kol", don(k(0, -20, 0, 0), k(1, -20, 0, 0)))
				.addAnimation("sol_on_kol", don(k(0, -20, 0, 0), k(1, -20, 0, 0)))
				.addAnimation("kafa", don(k(0, 10, 0, 0), k(0.5F, 16, 0, 3), k(1, 10, 0, 0)));
	}

	/**
	 * Oturma (döngülü; iri gövdeli yaratıkların geri çağırması, {@link #COKME}'ye seçenek; Nehir Oburu'ndan): kalça yere
	 * iner, bacaklar öne uzanır, eller karında, başı uykulu sallanır. Bacak boyu farklıysa ayak yere girmesin diye bak.
	 */
	public static final Klip OTURMA = Klip.ortak("oturma", oturmaTaslak().build());

	/** Kitaplığın bütün klipleri (açılış denetimi ve önizleme için). */
	public static final Klip[] HEPSI = {KILIC_SAVURMA, CIFT_EL_SAVURMA, SAPLAMA, OK_GERME, ATES_ETME, BUYU_FIRLATMA, YERE_VURMA, KANAL, DONME, SICRAMA,
			AGIR_CAPRAZ, AGIR_TERS, AGIR_DIKEY, GOGE_KALDIRMA, AGIR_INDIRME, SIPER, KILIC_DONME, GOKTEN_INDIRME, DIZ_COKME,
			MIZRAK_KESME, MIZRAK_IKI_EL_SAPLAMA, MIZRAK_UST_SAPLAMA, MIZRAK_HAZIR_DURUS, MIZRAK_YUKARI_SAVURMA, MIZRAK_ATILIS, DONEREK_SUPURME,
			YUZE_GETIRME, MINIK_AGIR_INDIRME, MINIK_AGIR_CAPRAZ,
			PENCE, SOL_PENCE, ISIRIK, KUKREME, COKME, OTURMA};

	/** Yaratık klipleri (önizlemede yalnız tam modelde gösterilir; insan / minikte kemikleri yok). */
	public static final Klip[] YARATIK = {PENCE, SOL_PENCE, ISIRIK, KUKREME, COKME, OTURMA};

	/** Minik klipleri (önizlemede yalnız minik modelde; açıları minik kolun ve elde tutulanın tabanına göre). */
	public static final Klip[] MINIK = {YUZE_GETIRME, MINIK_AGIR_INDIRME, MINIK_AGIR_CAPRAZ};
}
