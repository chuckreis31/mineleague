package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.YildizSifacisi;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * Yıldız Şifacısı: açık mavi tenli göksel şifacı. İnsan türü (oyuncu modeli + ek parça), silahsız. Doku
 * {@code araclar/model/yildiz_sifacisi.py} (128x64), skin {@code araclar/skin/yildiz_sifacisi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: alında öne-yukarı uzanan altın boynuz (burgulu), sivri mavi kulaklar, lavanta saç (kakküllü tepe,
 *       yüzün iki yanında göğse inen perçemler, ense, dize inen uzun saç: {@code pelerin} adıyla, yürürken arkaya açılır),
 *       beyaz puf omuzlar, göğüste altın yıldız broş, altın kemer + yıldız toka, altın bilezikler; dört panelli uzun beyaz
 *       etek (yıldız işlemeli, lavanta kenarlı): ön panel öne çıkan bacakla, arka panel geri giden bacakla açılır, yan
 *       paneller bacakların dışında sabit.</li>
 *   <li><b>Klipler</b> (süreler {@code yildiz_sifacisi.json → mcKlipSuresi}): düz vuruş sırayla sağ el / sol el büyü atışı;
 *       Q {@link #GOGE_ISARET} (eli göğe kaldırıp hedefe indirme); W {@link #EL_UZATMA} (iki el önde, dosta şifa); E
 *       {@link #KOLLARI_ACMA} (önden yana açılan kollar: alan); R {@link #DUA} (eller göğüste, sonra göğe açılır, parmak
 *       ucunda yükselir); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(YildizSifacisi.class)
public final class YildizSifacisiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.ek(tanim(), YildizSifacisiModeli::herKare);
		k.duzVurus(Klipler.BUYU_FIRLATMA).sirayla(SOL_EL_ATIS);
		k.yuva(0, GOGE_ISARET).onizleme(0.2F, 0.45F, 0.7F);
		k.yuva(1, EL_UZATMA).onizleme(0.15F, 0.3F, 0.6F);
		k.yuva(2, KOLLARI_ACMA).onizleme(0.2F, 0.45F, 0.75F);
		k.yuva(3, DUA).onizleme(0.2F, 0.55F, 0.85F);
		k.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi yildiz_sifacisi.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		// --- Kafa: saç tepesi (önde kakül), ense saçı, perçemler, boynuz, kulaklar ----------------------------------------
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 3, 9, new CubeDeformation(0.05F))
				.texOffs(36, 0).addBox(-4.5F, -8, 4.3F, 9, 8, 1), PartPose.ZERO);
		for (boolean sol : new boolean[] {false, true}) {
			kafa.addOrReplaceChild(sol ? "sol_perce" : "sag_perce", ayna(CubeListBuilder.create(), sol, 56, 0, -6, -6.5F, -3.8F, 2, 10, 2),
					PartPose.ZERO);
			kafa.addOrReplaceChild(sol ? "sol_kulak" : "sag_kulak", ayna(CubeListBuilder.create(), sol, 76, 0, -1, -4, -1, 1, 4, 2),
					PartPose.offsetAndRotation(sol ? 4.3F : -4.3F, -3.6F, 0.5F, -0.45F, 0, sol ? 0.4F : -0.4F));
		}
		PartDefinition boynuz = kafa.addOrReplaceChild("boynuz", CubeListBuilder.create().texOffs(64, 0).addBox(-1, -3, -1, 2, 3, 2),
				PartPose.offsetAndRotation(0, -8.2F, -3.4F, 0.45F, 0, 0));
		boynuz.addOrReplaceChild("boynuz_uc", CubeListBuilder.create().texOffs(72, 0).addBox(-0.5F, -4, -0.5F, 1, 4, 1),
				PartPose.offsetAndRotation(0, -2.6F, 0, 0.12F, 0, 0));

		// --- Gövde: broş, kemer, uzun saç (pelerin), dört panelli etek ----------------------------------------------------
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create()
				.texOffs(110, 0).addBox(-1.5F, 1.2F, -3, 3, 3, 1), 0, 12, true), PartPose.ZERO);
		govde.addOrReplaceChild("pelerin", CubeListBuilder.create().texOffs(88, 0).addBox(-4.5F, 0, 0, 9, 16, 2),
				PartPose.offsetAndRotation(0, 0.3F, 3.4F, InsanParcalari.PELERIN_EGIM, 0, 0));
		pestamal(govde, 36, 12, 9, 11);
		govde.addOrReplaceChild("arka_etek", CubeListBuilder.create().texOffs(56, 12).addBox(-4.5F, 0, -0.5F, 9, 11, 1),
				PartPose.offset(0, 10, 2.7F));
		for (boolean sol : new boolean[] {false, true}) {
			govde.addOrReplaceChild(sol ? "sol_etek" : "sag_etek", ayna(CubeListBuilder.create(), sol, 76, 12, -0.5F, 0, -2.5F, 1, 11, 5),
					PartPose.offsetAndRotation(sol ? 4.6F : -4.6F, 10, 0, 0, 0, sol ? -0.1F : 0.1F));
			// Kollar: puf omuz (omuzluk adıyla: kolun dönüşünün yarısını geri alır), altın bilezik
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 20, 24), PartPose.ZERO);
			kol.addOrReplaceChild("omuzluk", ayna(CubeListBuilder.create(), sol, 0, 24, -3.5F, -2.3F, -2.5F, 5, 3, 5), PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", CubeListBuilder.create(), PartPose.ZERO); // boş: herKare bacak açısını okur
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Her kare: ortak parçalar (ön etek, uzun saç, puf omuz) + arka etek geri giden bacakla açılır, perçemler ve kulaklar salınır. */
	private static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		sinirla(kok.getChild("govde"), 0.55F);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float t = s.ageInTicks;
		ModelPart govde = kok.getChild("govde");
		float geri = Math.max(0, Math.max(kok.getChild("sag_bacak").xRot, kok.getChild("sol_bacak").xRot));
		govde.getChild("arka_etek").xRot = Math.min(0.75F, geri * 0.95F - govde.xRot);
		ModelPart kafa = kok.getChild("kafa");
		// perçemler başla dönmesin: kafa öne eğilince dik sarkar, yürürken hafif savrulur
		float sarkma = -kafa.xRot * 0.8F;
		kafa.getChild("sag_perce").xRot = sarkma + Mth.sin(adim * 2) * 0.06F * yuru;
		kafa.getChild("sol_perce").xRot = sarkma + Mth.sin(adim * 2 + 0.7F) * 0.06F * yuru;
		float kulak = Mth.sin(t * 0.06F) * 0.04F;
		kafa.getChild("sag_kulak").zRot = -0.4F - kulak;
		kafa.getChild("sol_kulak").zRot = 0.4F + kulak;
	}

	/**
	 * Uzun ön etek ve uzun saç / cüppe ({@code pelerin}) diz çökmede / yürürken tabla ya da çubuk gibi açılmasın: ortak
	 * açılmayı sınırla (ön etek en çok 0,75 radyan, arka parça en çok {@code arka}).
	 */
	static void sinirla(ModelPart govde, float arka) {
		ModelPart etek = govde.getChild("etek");
		etek.xRot = Math.max(etek.xRot, -0.75F);
		ModelPart sac = govde.getChild("pelerin");
		sac.xRot = Math.min(sac.xRot, arka);
	}

	// --- Kendi klipleri (çizelge 0..1; süre veriden) ---------------------------------------------------------------------

	/** Sol el büyü atışı (düz vuruş): ortak büyü fırlatmanın aynası (sol eli omuz üstüne çekip öne savurma, vuruş ~0,38). */
	public static final Klip SOL_EL_ATIS = Klip.ozel("sol_el_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -150, -24, -14), k(0.38F, -78, 18, 0), k(0.6F, -62, 14, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -18, 0, 14), k(0.4F, 12, 0, 6), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -5, 14, 0), k(0.4F, 8, -14, 0), k(1, 0, 0, 0)))
			.build());

	/** Göğe işaret (Q): sağ eli göğe kaldırıp (0,2) yıldızı hedefe indirir gibi öne-aşağı uzatır (0,45), baş eşlik eder. */
	public static final Klip GOGE_ISARET = Klip.ozel("goge_isaret", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -172, 0, 12), kd(0.45F, -82, -8, 0), k(0.7F, -76, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -10, 0, -24), k(0.7F, -6, 0, -18), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -28, 0, 0), k(0.45F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -6, 0, 0), k(0.45F, 7, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, 0.8F, 0), p(0.45F, 0, 0, 0), p(1, 0, 0, 0)))
			.build());

	/** El uzatma (W): iki el önde avuçlar açık (0,15), 0,3'te şifa itişi (eller biraz daha ileri), baş hafif eğik. */
	public static final Klip EL_UZATMA = Klip.ozel("el_uzatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -74, -14, 0), kd(0.3F, -86, -10, 0), k(0.6F, -82, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -74, 14, 0), kd(0.3F, -86, 10, 0), k(0.6F, -82, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 0), p(0.3F, 0, 0, -1.5F), p(0.6F, 0, 0, -1), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 0), p(0.3F, 0, 0, -1.5F), p(0.6F, 0, 0, -1), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, 10, 0, 8), k(0.7F, 8, 0, 6), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, 6, 0, 0), k(0.7F, 4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kolları açma (E): eller önde çapraz (0,2), alanı serer gibi alçaktan iki yana açılır (0,45), dizler hafif kırık. */
	public static final Klip KOLLARI_ACMA = Klip.ozel("kollari_acma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -70, -38, 0), kd(0.45F, -30, 0, 74), k(0.75F, -28, 0, 70), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -70, 38, 0), kd(0.45F, -30, 0, -74), k(0.75F, -28, 0, -70), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -0.6F, 0), p(0.45F, 0, -1, 0), p(0.75F, 0, -0.8F, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 8, 0, 0), k(0.45F, -4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 14, 0, 0), k(0.45F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.45F, -8, 0, 6), k(0.75F, -8, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.45F, 8, 0, -6), k(0.75F, 8, 0, -6), k(1, 0, 0, 0)))
			.build());

	/**
	 * Dua (R): eller göğüste kavuşur, baş eğik (0,2); kollar göğe açılır, baş göğe kalkar, parmak ucunda yükselir (0,55'ten
	 * 0,85'e tutar), iner.
	 */
	public static final Klip DUA = Klip.ozel("dua", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -62, -42, 0), k(0.32F, -64, -42, 0), kd(0.55F, -158, 0, 28), k(0.85F, -154, 0, 26), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -62, 42, 0), k(0.32F, -64, 42, 0), kd(0.55F, -158, 0, -28), k(0.85F, -154, 0, -26), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 18, 0, 0), k(0.32F, 16, 0, 0), k(0.55F, -26, 0, 0), k(0.85F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 5, 0, 0), k(0.55F, -6, 0, 0), k(0.85F, -5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.32F, 0, 0, 0), p(0.55F, 0, 1.2F, 0), p(0.85F, 0, 1.2F, 0), p(1, 0, 0, 0)))
			.build());
}
