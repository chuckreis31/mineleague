package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.IsikBuyucusu;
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
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * Işık Büyücüsü: genç ışık büyücüsü; bele inen açık sarı saç, alında beş köşeli altın yıldızlı ince taç, omuzlara yayılan
 * altın yaka ve göğüste mavi taşlı broş, altın kemer, önde ve arkada altın kenarlı uzun beyaz etek, altın kenarlı çan yenler;
 * elde ucunda parlayan ışık küresi taşıyan fildişi-altın asa. Doku ve asa {@code araclar/model/isik_buyucusu.py} (128x64 ek
 * parça, 64x64 asa), skin {@code araclar/skin/isik_buyucusu.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: saç kabuğu + yüzü çerçeveleyen perçemler + arkada iki boğumlu uzun saç ({@code sac} → {@code sac_uc}:
 *       yürürken savrulur); alın bandı ve önünde yıldız ({@code yildiz}: nefesle hafif parlar / büyür); yaka, broş + taş;
 *       kemer + toka; önde {@code etek} (öne çıkan bacakla açılır), arkada {@code etek_arka} (geriye giden bacakla açılır);
 *       çan yenler.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ASA}: uzun asa yanda dik, yürüme sopası gibi.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #ASA_UZATMA} (küreyi hedefe uzatır) / {@link Klipler#MIZRAK_KESME} (baş üstünden
 *       çapraz savurma); Q {@link #ALTTAN_SAVURMA}; W {@link #ASA_FIRLATMA}; E {@link #YUKARI_ATMA} (sol elle alan fırlatma;
 *       ikinci basışta yeniden oynar); R {@link #ISIN_YUKLEME} (iki elle yükleme, 1 sn'de ateş); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(IsikBuyucusu.class)
public final class IsikBuyucusuModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), IsikBuyucusuModeli::herKare);
		m.insanPozu(TasimaPozu.ASA);
		m.silah("isik_buyucusu");
		m.duzVurus(ASA_UZATMA).sirayla(Klipler.MIZRAK_KESME);
		m.yuva(0, ALTTAN_SAVURMA).onizleme(0.22F, 0.42F, 0.65F);
		m.yuva(1, ASA_FIRLATMA).onizleme(0.18F, 0.32F, 0.8F);
		m.yuva(2, YUKARI_ATMA).onizleme(0.2F, 0.4F, 0.65F);
		m.yuva(3, ISIN_YUKLEME).onizleme(0.4F, 0.72F, 0.85F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi isik_buyucusu.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Saç kabuğu, perçemler, alın bandı (önde, perçemlerin önünde)
		CubeListBuilder kafaKutu = CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 1, 9)
				.texOffs(52, 0).addBox(-4.5F, -8.1F, -5.0F, 9, 1, 1);
		ayna(kafaKutu, false, 36, 0, -5, -7.6F, -4.6F, 1, 8, 3);
		ayna(kafaKutu, true, 44, 0, -5, -7.6F, -4.6F, 1, 8, 3);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		// Yıldız: üst kol, yatay kollar, iki alt ayak (beş köşe); merkezi alın bandının üstünde
		kafa.addOrReplaceChild("yildiz", CubeListBuilder.create()
				.texOffs(52, 3).addBox(-2.5F, -0.5F, -0.5F, 5, 1, 1)
				.texOffs(64, 3).addBox(-0.5F, -2.5F, -0.5F, 1, 3, 1, new CubeDeformation(0, 0, -0.05F))
				.texOffs(68, 3).addBox(-1.5F, 0.5F, -0.5F, 1, 2, 1)
				.texOffs(68, 3).mirror().addBox(0.5F, 0.5F, -0.5F, 1, 2, 1), PartPose.offset(0, -9.6F, -5.3F));
		PartDefinition sac = kafa.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(0, 10).addBox(-4.5F, 0, -1, 9, 10, 2),
				PartPose.offsetAndRotation(0, -8, 4.3F, SAC_EGIM, 0, 0));
		sac.addOrReplaceChild("sac_uc", CubeListBuilder.create().texOffs(24, 12).addBox(-4, 0, -0.5F, 8, 8, 1),
				PartPose.offsetAndRotation(0, 9.6F, 0.2F, SAC_UC_EGIM, 0, 0));
		// Gövde: omuzlara yayılan yaka, göğüste broş + mavi taş, kemer + toka, önde / arkada uzun etek
		CubeListBuilder govdeKutu = kemer(CubeListBuilder.create(), 52, 24, true)
				.texOffs(0, 24).addBox(-5, -0.6F, -2.5F, 10, 2, 5)
				.texOffs(32, 24).addBox(-2, 2.2F, -3.0F, 4, 4, 1)
				.texOffs(44, 24).addBox(-1, 3.2F, -3.6F, 2, 2, 1);
		PartDefinition govde = kok.addOrReplaceChild("govde", govdeKutu, PartPose.ZERO);
		pestamal(govde, 0, 32, 8, 11);
		govde.addOrReplaceChild("etek_arka", CubeListBuilder.create().texOffs(20, 32).addBox(-4, 0, -0.5F, 8, 11, 1),
				PartPose.offsetAndRotation(0, 10, 2.7F, ETEK_ARKA_EGIM, 0, 0));
		// Çan yenler (dirsek altından bileğe genişleyen, altın kenarlı)
		for (boolean sol : new boolean[] {false, true}) {
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", CubeListBuilder.create(), PartPose.ZERO); // boş: arka etek bacak açısını okur
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", ayna(CubeListBuilder.create(), sol, 40, 32, -3.5F, 5.5F, -2.5F, 5, 4, 5), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static final float SAC_EGIM = 0.12F, SAC_UC_EGIM = 0.1F, ETEK_ARKA_EGIM = 0.05F;

	/** Ortak parçalar + saç (yürürken savrulur, kafa öne eğilince sarkık kalır), arka etek (geriye giden bacakla açılır), yıldız. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		sacSavur(kok.getChild("kafa"), s);
		arkaEtek(kok, "etek_arka", ETEK_ARKA_EGIM);
		ModelPart yildiz = kok.getChild("kafa").getChild("yildiz");
		float parilti = 1 + 0.06F * Mth.sin(s.ageInTicks * 0.15F);
		yildiz.xScale = yildiz.yScale = parilti;
	}

	/** Arkadaki uzun saç ({@code sac} → {@code sac_uc}): yürürken arkaya savrulur, adımla dalgalanır, kafa öne eğilince sarkık. */
	static void sacSavur(ModelPart kafa, AvatarRenderState s) {
		ModelPart sac = kafa.getChild("sac");
		ModelPart uc = sac.getChild("sac_uc");
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float t = s.ageInTicks;
		sac.xRot = sac.getInitialPose().xRot() + 0.17F * yuru + Mth.sin(adim * 2) * 0.05F * yuru + Mth.sin(t * 0.06F) * 0.02F
				- Math.min(0, kafa.xRot) * 0.9F;
		uc.xRot = uc.getInitialPose().xRot() + 0.12F * yuru + Mth.sin(adim * 2 - 0.9F) * 0.1F * yuru + Mth.sin(t * 0.08F) * 0.03F;
		uc.zRot = Mth.sin(adim) * 0.08F * yuru;
	}

	/** Gövdenin arkasındaki uzun etek paneli: geriye giden bacağın içine girmez (pelerinin bacak kuralı), gövde eğilince dik kalır. */
	static void arkaEtek(ModelPart kok, String ad, float egim) {
		ModelPart govde = kok.getChild("govde");
		ModelPart e = govde.getChild(ad);
		float bacakGeri = Math.max(0, Math.max(kok.getChild("sag_bacak").xRot, kok.getChild("sol_bacak").xRot));
		e.xRot = egim + bacakGeri * 0.95F - govde.xRot;
	}

	// --- Kendi klipleri (süreler isik_buyucusu.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------

	/** Asa uzatma (düz vuruş): asayı hafif geri çekip küreyi hedefe doğru uzatır (0,35), sol el geride; toparlanma. */
	public static final Klip ASA_UZATMA = Klip.ozel("asa_uzatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -34, 12, 14), kd(0.35F, -80, -8, 0), k(0.6F, -74, -6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.18F, -20, 0, 0), kd(0.35F, -88, 0, 0), k(0.6F, -84, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.35F, 14, 0, -18), k(0.6F, 12, 0, -16), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, -4, -12, 0), kd(0.35F, 6, 10, 0), k(0.6F, 5, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.35F, -16, 0, 0), k(0.6F, -14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Alttan savurma (Q, 0,6 sn): asa sağ arkada aşağıdan kurulur (0,22), öne-yukarı yay çizerek küre hedefe döner (0,42 = 0,25 sn
	 * büyü anı), sol avuç öne itilir; toparlanma.
	 */
	public static final Klip ALTTAN_SAVURMA = Klip.ozel("alttan_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.22F, 28, 18, 30), kd(0.42F, -108, -18, 0), k(0.65F, -98, -14, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.22F, 30, 0, 0), kd(0.42F, -88, 0, 0), k(0.65F, -80, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.22F, -20, 0, -22), kd(0.42F, -88, 22, 0), k(0.65F, -84, 18, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.22F, -4, -22, 0), kd(0.42F, 8, 14, 0), k(0.65F, 6, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.22F, 0, 14, 0), k(0.42F, 0, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.42F, -20, 0, 0), k(0.65F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.42F, 10, 0, 0), k(0.65F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Asa fırlatma (W, 0,8 sn): asa baş üstünde geriye kurulur (0,18), cirit gibi öne fırlatılır (0,3), kol uzanık bekler,
	 * dönen asayı yukarıda yakalar (0,8); toparlanma.
	 */
	public static final Klip ASA_FIRLATMA = Klip.ozel("asa_firlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -150, 10, 18), kd(0.32F, -72, -10, 0), k(0.55F, -64, -6, 0), k(0.8F, -124, 0, 12), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.18F, 40, 0, 0), kd(0.32F, -88, 0, 0), k(0.55F, -88, 0, 0), k(0.8F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -46, 0, -28), k(0.32F, 12, 0, -30), k(0.8F, -24, 0, -20), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, -8, -18, 0), kd(0.32F, 10, 12, 0), k(0.55F, 6, 8, 0), k(0.8F, -2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.8F, -16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.32F, -24, 0, 0), k(0.55F, -20, 0, 0), k(0.8F, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.32F, 14, 0, 0), k(0.55F, 12, 0, 0), k(0.8F, 0, 0, 0)))
			.build());

	/** Yukarı atma (E, 0,6 sn): sol el aşağıda geriye kurulup (0,2) öne-yukarı yay çizerek ışığı fırlatır (0,4), baş yukarı; asa yanda kalkık. */
	public static final Klip YUKARI_ATMA = Klip.ozel("yukari_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 34, 0, -12), kd(0.4F, -124, -10, -10), k(0.65F, -114, -8, -10), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.4F, -36, 0, 22), k(0.65F, -32, 0, 20), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.4F, 34, 0, 0), k(0.65F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 6, 0, 0), k(0.4F, -18, 0, 0), k(0.65F, -14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 6, 12, 0), kd(0.4F, -6, -10, 0), k(0.65F, -4, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.4F, -18, 0, 0), k(0.65F, -16, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Işın yükleme (R, 1,4 sn): iki elle asayı önde yatay tutar, öne eğilip diz kırarak yükler (0,1-0,7), 0,72'de (1 sn = R
	 * gecikmesi) ateş: gövde geri teper, kollar kalkar; toparlanma.
	 */
	public static final Klip ISIN_YUKLEME = Klip.ozel("isin_yukleme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -70, -24, 0), k(0.68F, -74, -26, 0), kd(0.72F, -94, -20, 0), k(0.88F, -86, -22, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -66, 36, 0), k(0.68F, -70, 38, 0), kd(0.72F, -90, 30, 0), k(0.88F, -82, 32, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -88, 0, 0), k(0.88F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 4, 0, 0), k(0.68F, 10, 0, 0), kd(0.72F, -10, 0, 0), k(0.88F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, -1, 0), p(0.68F, 0, -1.5F, 0), p(0.72F, 0, -0.5F, 0), p(0.88F, 0, -0.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, -24, 0, 0), k(0.88F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, 16, 0, 0), k(0.88F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, -6, 0, 0), k(0.88F, -6, 0, 0), k(1, 0, 0, 0)))
			.build());
}
