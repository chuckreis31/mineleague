package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.gogusPlakasi;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.BoslukGezgini;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Boşluk Gezgini: canlı boşluk zırhı giymiş avcı; kaskın altında yüzün alt yarısı açık, omuzlarda füze kapsülleri. İnsan türü
 * (oyuncu modeli + ek parça; silahsız, kollar silah gibi kullanılır). Doku {@code araclar/model/bosluk_gezgini.py} (128x64),
 * skin {@code araclar/skin/bosluk_gezgini.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: kask (camgöbeği vizör, arkada sırt yüzgeci), göğüs plakası + plazma çekirdeği, sırt plakası;
 *       omuzlarda kapalı kapsül, bileklikler; bacak zırhı.</li>
 *   <li><b>Evrim görünüşü</b> (görünüş bayrakları, sunucu {@link BoslukGezgini}): Kıvılcım Fırtınası {@code kapsul_acik_*}
 *       (kapsüllerin kapağı açılır), Derin İz {@code kol_topu} (sağ önkolda top), Gölge Dolumu {@code sirt_kanat_*} (sırtta
 *       iki çift yüzgeç kanat).</li>
 *   <li><b>Klipler</b> (süreler {@code bosluk_gezgini.json → mcKlipSuresi}): düz vuruş ortak ateş etme; Q {@link #YAGMUR}
 *       (kollar yana açılıp kapsüller ateşler); W {@link #ISIN} (sağ kol nişan, sol el destek); E {@link #DOLUM} (eğilip
 *       güç toplar); R {@link #ATILIM} (öne atılma); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(BoslukGezgini.class)
public final class BoslukGezginiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.ek(tanim(), InsanParcalari::herKare);
		k.goster("kapsul_acik_sag", BoslukGezgini.BAYRAK_KAPSUL).goster("kapsul_acik_sol", BoslukGezgini.BAYRAK_KAPSUL);
		k.goster("kol_topu", BoslukGezgini.BAYRAK_TOP);
		k.goster("sirt_kanat_sag", BoslukGezgini.BAYRAK_KANAT).goster("sirt_kanat_sol", BoslukGezgini.BAYRAK_KANAT);
		k.duzVurus(Klipler.ATES_ETME);
		k.yuva(0, YAGMUR).onizleme(0.2F, 0.4F, 0.7F);
		k.yuva(1, ISIN).onizleme(0.25F, 0.5F, 0.75F);
		k.yuva(2, DOLUM).onizleme(0.2F, 0.5F, 0.85F);
		k.yuva(3, ATILIM).onizleme(0.15F, 0.35F, 0.7F);
		k.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi bosluk_gezgini.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 5, 9)           // kask (yüzün üst yarısı)
				.texOffs(36, 0).addBox(-3.5F, -5.6F, -4.8F, 7, 2, 1), PartPose.ZERO); // vizör
		kafa.addOrReplaceChild("kask_yuzgec", CubeListBuilder.create().texOffs(52, 0).addBox(-1, -3, 0, 2, 3, 5),
				PartPose.offsetAndRotation(0, -8.4F, -1, -0.25F, 0, 0));
		PartDefinition govde = kok.addOrReplaceChild("govde", gogusPlakasi(CubeListBuilder.create(), 18, 14, true)
				.texOffs(0, 14).addBox(-3.5F, 1, 2, 7, 9, 2), PartPose.ZERO);   // sırt plakası
		// Gölge Dolumu: sırtta iki çift yüzgeç kanat (sol ayna)
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kanat = govde.addOrReplaceChild(sol ? "sirt_kanat_sol" : "sirt_kanat_sag",
					ayna(CubeListBuilder.create(), sol, 46, 14, -8, -1, 0, 8, 3, 1), PartPose.offsetAndRotation(sol ? 1.5F : -1.5F, 2.5F, 3.5F,
							0.2F, sol ? -0.5F : 0.5F, sol ? -0.6F : 0.6F));
			kanat.addOrReplaceChild("alt", ayna(CubeListBuilder.create(), sol, 64, 14, -6, 0, 0, 6, 2, 1),
					PartPose.offsetAndRotation(0, 3, 0, 0, 0, sol ? 0.45F : -0.45F));
		}
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(bileklik(CubeListBuilder.create(), sol, 48, 26), sol, 0, 26, -4, -3, -3, 5, 4, 6), PartPose.ZERO); // kapalı kapsül
			// Kıvılcım Fırtınası: kapsülün kapağı açık (yukarı kalkmış), ağzında füze uçları
			kol.addOrReplaceChild(sol ? "kapsul_acik_sol" : "kapsul_acik_sag", ayna(CubeListBuilder.create(), sol, 22, 26, -4.5F, -1, -3.5F, 6, 1, 7),
					PartPose.offsetAndRotation(0, -3.5F, 3, 0.6F, 0, 0));
			if (!sol) {
				// Derin İz: sağ önkolda plazma topu
				kol.addOrReplaceChild("kol_topu", CubeListBuilder.create().texOffs(68, 26).addBox(-4, 4, -2.5F, 5, 4, 4), PartPose.ZERO);
			}
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 0, 40), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler bosluk_gezgini.json → mcKlipSuresi) ---------------------------------------------------

	/** Yağmur (Q): kollar yana-yukarı açılır, gövde geri yaslanır (0,4 füzeler çıkar), toparlanma. */
	public static final Klip YAGMUR = Klip.ozel("bg_yagmur", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -60, 0, 50), k(0.4F, -100, 0, 60), k(0.7F, -90, 0, 55), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -60, 0, -50), k(0.4F, -100, 0, -60), k(0.7F, -90, 0, -55), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.4F, -15, 0, 0), k(0.7F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.4F, -8, 0, 0), k(0.7F, -6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Işın (W): sağ kol öne nişan alır, sol el önkolu destekler (0,25-0,5 nişan, 0,5 atış geri tepmesi), toparlanma. */
	public static final Klip ISIN = Klip.ozel("bg_isin", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -88, -10, 0), kd(0.5F, -96, -10, 0), k(0.6F, -84, -10, 0), k(0.8F, -86, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -70, 40, 0), k(0.8F, -70, 40, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, 0, -20, 0), k(0.5F, -4, -20, 0), k(0.8F, 0, -18, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, 14, 0, 0), k(0.8F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, -14, 0, 0), k(0.8F, -14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Dolum (E): öne eğilir, kollar geriye açılır (güç toplar), sonda doğrulur. */
	public static final Klip DOLUM = Klip.ozel("bg_dolum", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 40, 0, 20), k(0.8F, 46, 0, 24), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 40, 0, -20), k(0.8F, 46, 0, -24), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 16, 0, 0), k(0.8F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -1, 0), p(0.8F, 0, -1.2F, 0), p(1, 0, 0, 0)))
			.build());

	/** Atılım (R): gövde öne yatar, sağ kol öne uzanır, bacaklar açılır (0,35), toparlanma. */
	public static final Klip ATILIM = Klip.ozel("bg_atilim", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -40, 0, 10), kd(0.35F, -100, -6, 0), k(0.7F, -90, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.35F, 40, 0, -20), k(0.7F, 34, 0, -18), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.35F, 20, 0, 0), k(0.7F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.35F, -30, 0, 0), k(0.7F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.35F, 26, 0, 0), k(0.7F, 18, 0, 0), k(1, 0, 0, 0)))
			.build());
}
