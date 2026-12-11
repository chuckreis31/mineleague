package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kolZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.YeminliMizrak;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Yeminli Mızrak: kukuletalı, kemik maskeli intikam ruhu; koyu çelik zırh, yırtık pelerin, elde hayalet yeşili uçlu kara
 * mızrak. İnsan türü (oyuncu modeli + ek parça + silah). Doku ve mızrak {@code araclar/model/yeminli_mizrak.py} (128x64 ek
 * parça, 64x64 mızrak), skin {@code araclar/skin/yeminli_mizrak.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: kukuleta (üst, iki yan, arka, öne uzanan sivri uç), yüzün üst yarısında ak kemik maske; koyu
 *       çelik kemer + yeşil taşlı toka, önde kısa peştamal, uzun yırtık pelerin; iki lamlı kanatlı omuzluk, dirseklik +
 *       bileklik, uyluk plakası + dizlik.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ASA}: mızrak sağ yanda dik.</li>
 *   <li><b>Klipler</b> (süreler {@code yeminli_mizrak.json → mcKlipSuresi}): düz vuruş {@link #FIRLATMA} (mızrağı omuz
 *       üstünden fırlatır gibi savurma; sırayla {@link Klipler#MIZRAK_UST_SAPLAMA}); Q {@link #FIRLATMA}; W ortak büyü
 *       fırlatma; E {@link #SOKME} (sol el pençe gibi uzanıp mızrakları geri çeker); R {@link #CAGRI} (kollar yana açılır,
 *       göğse çeker); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(YeminliMizrak.class)
public final class YeminliMizrakModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.ek(tanim(), InsanParcalari::herKare);
		k.insanPozu(TasimaPozu.ASA);
		k.silah("yeminli_mizrak");
		k.duzVurus(FIRLATMA).sirayla(Klipler.MIZRAK_UST_SAPLAMA);
		k.yuva(0, FIRLATMA).onizleme(0.2F, 0.32F, 0.6F);
		k.yuva(1, Klipler.BUYU_FIRLATMA);
		k.yuva(2, SOKME).onizleme(0.2F, 0.4F, 0.7F);
		k.yuva(3, CAGRI).onizleme(0.2F, 0.5F, 0.8F);
		k.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi yeminli_mizrak.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5, -9, -5, 10, 1, 10)                  // kukuleta üstü
				.texOffs(60, 0).addBox(-5, -8, 4, 10, 9, 1)                   // kukuleta arkası
				.texOffs(96, 0).addBox(-4, -7.5F, -4.6F, 8, 5, 1), PartPose.ZERO); // kemik maske (gözler yarık)
		for (boolean sol : new boolean[] {false, true}) {
			kafa.addOrReplaceChild(sol ? "sol_kukuleta" : "sag_kukuleta", ayna(CubeListBuilder.create(), sol, 40, 0, -5, -8, -5, 1, 9, 9),
					PartPose.ZERO);
		}
		kafa.addOrReplaceChild("kukuleta_uc", CubeListBuilder.create().texOffs(82, 0).addBox(-2, -1, -3, 4, 2, 3),
				PartPose.offsetAndRotation(0, -8.6F, -4.2F, 0.35F, 0, 0));
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 20, true), PartPose.ZERO);
		pelerin(govde, 36, 20, 10, 16);
		pestamal(govde, 58, 20, 4, 8);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 40, 40), PartPose.ZERO);
			omuzluk(kol, sol, 0, 37, 2, true);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 80, 40), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler yeminli_mizrak.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------

	/** Fırlatma (düz vuruş / Q): mızrağı omuz üstüne kurar (0,15), 0,32'de öne fırlatır gibi savurur, adımla toparlanır. */
	public static final Klip FIRLATMA = Klip.ozel("ym_firlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -150, 10, 10), kd(0.32F, -70, -10, 0), k(0.6F, -60, -8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -80, 0, 0), k(0.32F, -88, 0, 0), k(0.6F, -60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -50, 0, -20), k(0.32F, 20, 0, -14), k(0.6F, 14, 0, -10), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -6, 18, 0), kd(0.32F, 10, -14, 0), k(0.6F, 6, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, 10, 0, 0), k(0.32F, -20, 0, 0), k(0.6F, -14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -16, 0, 0), k(0.32F, 14, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Söküm (E): sol el pençe gibi öne uzanır (0,2), yumruk olup geri çekilir, gövde arkaya yaslanır (0,4); toparlanır. */
	public static final Klip SOKME = Klip.ozel("ym_sokme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -96, 14, 0), kd(0.4F, -30, 20, -20), k(0.7F, -24, 16, -18), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.2F, 0, 0, -1.5F), p(0.4F, 0, 0, 1), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 10), k(0.7F, -26, 0, 8), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 8, -8, 0), kd(0.4F, -10, 10, 0), k(0.7F, -8, 8, 0), k(1, 0, 0, 0)))
			.build());

	/** Çağrı (R): kollar yana açılır, baş göğe (0,2-0,3), sonra eller göğse çekilir (0,5), diz hafif kırık tutar. */
	public static final Klip CAGRI = Klip.ozel("ym_cagri", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -110, 0, 60), k(0.3F, -112, 0, 62), kd(0.5F, -70, -40, 0), k(0.8F, -66, -38, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -110, 0, -60), k(0.3F, -112, 0, -62), kd(0.5F, -70, 40, 0), k(0.8F, -66, 38, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -20, 0, 0), k(0.5F, 8, 0, 0), k(0.8F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, 0, 0), p(0.5F, 0, -0.8F, 0), p(0.8F, 0, -0.8F, 0), p(1, 0, 0, 0)))
			.build());
}
