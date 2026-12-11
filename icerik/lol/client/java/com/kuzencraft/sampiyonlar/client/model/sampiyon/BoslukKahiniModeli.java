package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.BoslukKahini;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * Hiçlik Kâhini: başlıklı, yüzü gölgede kalan kâhin; başın iki yanından ve arkasından yükselen altın kenarlı yüksek yaka,
 * alında altın taç bandı ve eflatun taş, yere inen mürdüm cüppe (önde uzun etek, iki yanda yırtmaçlı yan etek, arkada
 * uzun pelerin), koyu kuşak + göz taşlı toka, altın yuvarlak omuzluk, çan yenler; elde boyundan uzun koyu asa, tepede
 * altın pençe arasında eflatun göz taşı. İnsan türü. Doku ve asa {@code araclar/model/bosluk_kahini.py} (128x64 ek parça,
 * 64x64 asa), skin {@code araclar/skin/bosluk_kahini.py}.
 * <ul>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ASA}: asa sağ yanda dik.</li>
 *   <li><b>Klipler</b> (süreler {@code bosluk_kahini.json → mcKlipSuresi}): düz vuruş ortak büyü fırlatma; Q {@link #KAPI_ACMA}
 *       (iki kol yana açılır, 0,35); W {@link #SURU_SALMA} (asa yere vurulur, 0,35); E {@link #LANET_GOSTERME} (sol el
 *       hedefi gösterir, 0,3); R {@link #KAVRAMA_KANALI} (kanal boyunca iki el öne uzanıp pençeler, titrer); geri çağırma
 *       diz çökme. Sürekli: cüppe etekleri adımla salınır, yaka nefesle hafif açılır.</li>
 * </ul>
 */
@ModelSahibi(BoslukKahini.class)
public final class BoslukKahiniModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.ek(tanim(), BoslukKahiniModeli::herKare);
		k.insanPozu(TasimaPozu.ASA);
		k.silah("bosluk_kahini");
		k.duzVurus(Klipler.BUYU_FIRLATMA);
		k.yuva(0, KAPI_ACMA).onizleme(0.18F, 0.35F, 0.65F);
		k.yuva(1, SURU_SALMA).onizleme(0.18F, 0.35F, 0.65F);
		k.yuva(2, LANET_GOSTERME).onizleme(0.15F, 0.3F, 0.6F);
		k.yuva(3, KAVRAMA_KANALI).onizleme(0.1F, 0.5F, 0.9F);
		k.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi bosluk_kahini.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5, -9, -5, 10, 1, 10)                    // başlık üstü
				.texOffs(40, 0).addBox(-5, -8, 4, 10, 9, 1)                     // başlık arkası
				.texOffs(82, 0).addBox(-4, -7.6F, -4.7F, 8, 1, 1)               // alında altın taç bandı
				.texOffs(102, 0).addBox(-1, -8.6F, -4.9F, 2, 2, 1), PartPose.ZERO); // taç bandında eflatun taş
		for (boolean sol : new boolean[] {false, true}) {
			kafa.addOrReplaceChild(sol ? "sol_baslik" : "sag_baslik", ayna(CubeListBuilder.create(), sol, 62, 0, -5, -8, -5, 1, 9, 9), PartPose.ZERO);
		}
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 36, 20, true)
				.texOffs(112, 20).addBox(-1, 2.5F, -2.9F, 2, 2, 1), PartPose.ZERO);   // göğüs taşı
		// Yüksek yaka: başın arkasında ve iki yanında yükselen altın kenarlı plakalar (nefesle hafif açılır)
		govde.addOrReplaceChild("yaka_arka", CubeListBuilder.create().texOffs(0, 20).addBox(-5, -7, 0, 10, 7, 1),
				PartPose.offsetAndRotation(0, 0.5F, 2.4F, YAKA_EGIM, 0, 0));
		for (boolean sol : new boolean[] {false, true}) {
			govde.addOrReplaceChild(sol ? "yaka_sol" : "yaka_sag", ayna(CubeListBuilder.create(), sol, 22, 20, -0.5F, -6, -2.5F, 1, 6, 5),
					PartPose.offsetAndRotation(sol ? 5.6F : -5.6F, 0.5F, 0.2F, 0, 0, sol ? YAKA_YAN : -YAKA_YAN));
			govde.addOrReplaceChild(sol ? "etek_sol" : "etek_sag", ayna(CubeListBuilder.create(), sol, 76, 38, -4.9F, 0, -2, 1, 12, 4),
					PartPose.offset(0, 10, 0));
		}
		pestamal(govde, 94, 20, 8, 12);
		pelerin(govde, 72, 20, 10, 16);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(CubeListBuilder.create(), sol, 56, 38, -3.5F, 6.5F, -2.5F, 5, 3, 5), PartPose.ZERO);   // çan yen
			omuzluk(kol, sol, 0, 38, 2, false, true);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", CubeListBuilder.create(), PartPose.ZERO); // boş: etek bacak açısını okur
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Yaka eğimi (radyan): arka plaka hafif arkaya yatık, yan plakalar dışa açık. */
	private static final float YAKA_EGIM = 0.12F, YAKA_YAN = 0.18F;

	/** Ortak parçalar (peştamal, pelerin, omuzluk) + yan eteklerin adımla salınması, yakanın nefesle açılması. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		ModelPart govde = kok.getChild("govde");
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float salin = Mth.sin(adim) * 0.08F * yuru;
		govde.getChild("etek_sag").zRot = Math.abs(salin);
		govde.getChild("etek_sol").zRot = -Math.abs(salin);
		float nefes = Mth.sin(s.ageInTicks * 0.08F) * 0.03F;
		govde.getChild("yaka_arka").xRot = YAKA_EGIM + nefes;
		govde.getChild("yaka_sag").zRot = -YAKA_YAN - nefes;
		govde.getChild("yaka_sol").zRot = YAKA_YAN + nefes;
	}

	// --- Kendi klipleri (süreler bosluk_kahini.json → mcKlipSuresi; asa = Klip.SILAH) ------------------------------------

	/** Kapı açma (Q): iki kol göğüste toplanır (0,18), 0,35'te iki yana açılır, avuçlar dışa; baş hafif geriye; toparlanma. */
	public static final Klip KAPI_ACMA = Klip.ozel("bk_kapi_acma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -70, -40, 0), kd(0.35F, -80, 10, 70), k(0.65F, -76, 8, 66), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.35F, -30, 0, 0), k(0.65F, -28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -70, 40, 0), kd(0.35F, -80, -10, -70), k(0.65F, -76, -8, -66), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 8, 0, 0), k(0.35F, -12, 0, 0), k(0.65F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 6, 0, 0), kd(0.35F, -4, 0, 0), k(0.65F, -3, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Sürü salma (W): asa baş hizasına kalkar (0,18), 0,35'te ucu öne-aşağı yere vurulur, gövde eğilir; toparlanma. */
	public static final Klip SURU_SALMA = Klip.ozel("bk_suru_salma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -120, 0, 10), kd(0.35F, -40, -10, 0), k(0.65F, -38, -8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.18F, -20, 0, 0), kd(0.35F, 30, 0, 0), k(0.65F, 28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.35F, -30, 0, -40), k(0.65F, -28, 0, -36), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, -6, 0, 0), kd(0.35F, 14, 0, 0), k(0.65F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.18F, 0, 0.5F, 0), p(0.35F, 0, -0.8F, 0), p(0.65F, 0, -0.8F, 0), p(1, 0, 0, 0)))
			.build());

	/** Lanet gösterme (E): sol kol öne uzanır, işaret eden el hedefe (0,3); asa geride, baş hedefe eğik; toparlanma. */
	public static final Klip LANET_GOSTERME = Klip.ozel("bk_lanet_gosterme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -40, 20, -20), kd(0.3F, -92, -8, 0), k(0.6F, -88, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -24, 0, 12), k(0.6F, -22, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, 6, 8, 0), k(0.6F, 5, 6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, 4, 14, 0), k(0.6F, 3, 12, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kavrama kanalı (R, süre kanal boyunca): iki kol öne kalkıp hedefe uzanır (0,1), parmaklar pençe gibi titrer, gövde öne
	 * eğik, ayaklar yerden hafif kalkar (havada süzülür); sonda toparlanma.
	 */
	public static final Klip KAVRAMA_KANALI = Klip.ozel("bk_kavrama_kanali", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -96, -10, 6), k(0.3F, -90, -6, 10), k(0.5F, -98, -12, 4),
					k(0.7F, -90, -6, 10), k(0.9F, -96, -10, 6), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.1F, -60, 0, 0), k(0.9F, -60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -96, 10, -6), k(0.3F, -102, 14, -2), k(0.5F, -92, 8, -10),
					k(0.7F, -102, 14, -2), k(0.9F, -96, 10, -6), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 10, 0, 0), k(0.9F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, 8, 0, 0), k(0.9F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.1F, 0, 1.5F, 0), p(0.5F, 0, 2, 0), p(0.9F, 0, 1.5F, 0), p(1, 0, 0, 0)))
			.build());
}
