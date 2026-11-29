package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KurmaliBebek;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.MinikIskelet;
import com.kuzencraft.sampiyonlar.client.model.MinikModel;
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
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * Kurmalı Bebek (minik): porselen yüzlü kurmalı bebek. Minik iskelet seçildi: iri porselen kafa ve kocaman parlak gözler
 * bebek oranını verir (insan modelinin 8 piksellik kafasında iri göz yer bulmaz); boy 1,3 blok, vuruş kutusu oyuncununki.
 * Doku {@code araclar/model/kurmali_bebek.py} (2 kat çözünürlük).
 * <ul>
 *   <li><b>Parçalar</b>: küt sarı saç (kakül kabuğu, yanlarda çeneye inen düz kesim, ense), saçta pirinç dişli toka; göz
 *       kapakları (kırpma); pirinç dişli gövde, göğüste dişli halka içinde mavi parlayan çekirdek; iki katlı çan biçimli
 *       pirinç plaka etek; omuzda pirinç bilye eklem, dirsek ve dizde koyu eklem şeridi; sırtta dönen kurma anahtarı.</li>
 *   <li><b>Klipler</b> (süreler {@code kurmali_bebek.json → mcKlipSuresi}): düz vuruş sırayla sağ el / sol el büyü atışı;
 *       Q {@link #ISARET} (kolu hedefe uzatıp komut); W {@link #SARSINTI} (kollar yana, kesik kesik titreme); E
 *       {@link #GONDERME} (kolu içten dışa savurup dosta gönderme); R {@link #SOK_KOMUTU} (kollar yavaşça başın üstüne,
 *       0,62'de = 0,5 sn'de yana sert açılır); geri çağırma {@link #KURULMA} (döngülü: kaskatı durur, baş tık tık yana
 *       döner, anahtar hızlı döner).</li>
 * </ul>
 * Yanında süzülen top ayrı varlıktır (sunucunun görsel efekti); bu model yalnız bebeği çizer.
 */
@ModelSahibi(KurmaliBebek.class)
public final class KurmaliBebekModeli extends ModelTanimi {
	private static final float PX = 1 / MinikIskelet.KONUM_OLCEGI;

	@Override
	public void kur(ModelKurucu k) {
		k.minik(ag(), Govde::new).boy(1.3F);
		k.duzVurus(Klipler.BUYU_FIRLATMA).sirayla(SOL_FISKE);
		k.yuva(0, ISARET).onizleme(0.15F, 0.3F, 0.6F);
		k.yuva(1, SARSINTI).onizleme(0.12F, 0.3F, 0.5F);
		k.yuva(2, GONDERME).onizleme(0.15F, 0.35F, 0.6F);
		k.yuva(3, SOK_KOMUTU).onizleme(0.4F, 0.65F, 0.85F);
		k.geriCagirma(KURULMA);
	}

	static MeshDefinition ag() {
		MeshDefinition ag = MinikIskelet.govde();
		PartDefinition kok = ag.getRoot();
		PartDefinition kafa = kok.getChild("kafa");
		// Küt saç: kakül kabuğu + yanlarda çeneye inen düz kesim + ense; sağda pirinç dişli toka
		MinikIskelet.sacKabugu(kafa, 64, 0);
		kafa.addOrReplaceChild("sag_sac", CubeListBuilder.create().texOffs(98, 0).addBox(-5.3F, -3.6F, -3, 1, 4, 7), PartPose.ZERO);
		kafa.addOrReplaceChild("sol_sac", CubeListBuilder.create().texOffs(98, 0).mirror().addBox(4.3F, -3.6F, -3, 1, 4, 7), PartPose.ZERO);
		kafa.addOrReplaceChild("ense_sac", CubeListBuilder.create().texOffs(64, 13).addBox(-4.5F, -3.6F, 4.1F, 9, 4, 1), PartPose.ZERO);
		kafa.addOrReplaceChild("toka", CubeListBuilder.create().texOffs(114, 0).addBox(-1.5F, -1.5F, -0.5F, 3, 3, 1),
				PartPose.offsetAndRotation(-5.4F, -6.6F, -1.2F, 0, Mth.HALF_PI, 0));
		MinikIskelet.kapaklar(kafa, 84, 13);

		PartDefinition govde = kok.getChild("govde");
		// Göğüste dişli halka ve mavi çekirdek
		govde.addOrReplaceChild("cekirdek", CubeListBuilder.create()
				.texOffs(64, 18).addBox(-2.5F, 0.6F, -2.5F, 5, 5, 1)
				.texOffs(76, 18).addBox(-1.5F, 1.6F, -3.1F, 3, 3, 1), PartPose.ZERO);
		// Çan biçimli iki katlı plaka etek (artı biçimli kutular; ikinci kutu milim basık: yüzler çakışmasın)
		CubeDeformation kisa = new CubeDeformation(0, -0.03F, 0);
		govde.addOrReplaceChild("etek", CubeListBuilder.create()
				.texOffs(0, 32).addBox(-4.5F, 4.6F, -3, 9, 2, 6)
				.texOffs(30, 32).addBox(-3.5F, 4.6F, -4, 7, 2, 8, kisa)
				.texOffs(0, 42).addBox(-5.5F, 6.4F, -4, 11, 2, 8)
				.texOffs(38, 42).addBox(-4.5F, 6.4F, -5, 9, 2, 10, kisa), PartPose.ZERO);
		// Sırtta kurma anahtarı: sap arkaya, iki kanatlı baş (sap ekseninde döner)
		PartDefinition anahtar = govde.addOrReplaceChild("anahtar", CubeListBuilder.create().texOffs(84, 18).addBox(-0.5F, -0.5F, 0, 1, 1, 3),
				PartPose.offset(0, 3.2F, 2));
		anahtar.addOrReplaceChild("anahtar_bas", CubeListBuilder.create()
				.texOffs(92, 18).addBox(-3.5F, -1.5F, 0, 3, 3, 1)
				.texOffs(92, 18).mirror().addBox(0.5F, -1.5F, 0, 3, 3, 1)
				.texOffs(120, 18).addBox(-0.5F, -0.5F, 0, 1, 1, 1, new CubeDeformation(0.2F)), PartPose.offset(0, 0, 3));
		// Eklemler: omuzda pirinç bilye, dirsek ve dizde koyu eklem şeridi
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.getChild(sol ? "sol_kol" : "sag_kol");
			float x = sol ? 1 : -1;
			kol.addOrReplaceChild("omuz_topu", CubeListBuilder.create().texOffs(100, 18).mirror(sol)
					.addBox(x - 1.5F, -1.8F, -1.5F, 3, 3, 3, new CubeDeformation(-0.25F)), PartPose.ZERO);
			kol.addOrReplaceChild("dirsek", CubeListBuilder.create().texOffs(112, 18).mirror(sol)
					.addBox(x - 1, 2, -1, 2, 1, 2, new CubeDeformation(0.15F)), PartPose.ZERO);
			kok.getChild(sol ? "sol_bacak" : "sag_bacak").addOrReplaceChild("diz", CubeListBuilder.create().texOffs(64, 24).mirror(sol)
					.addBox(-1.5F, 2, -1.5F, 3, 1, 3, new CubeDeformation(0.15F)), PartPose.ZERO);
		}
		return ag;
	}

	// --- Klipler (çizelge 0..1; süre veriden) ---------------------------------------------------------------------------

	/** Sol el büyü atışı (düz vuruş): ortak büyü fırlatmanın aynası. */
	public static final Klip SOL_FISKE = Klip.ozel("sol_fiske", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -150, -24, -14), k(0.38F, -78, 18, 0), k(0.6F, -62, 14, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -18, 0, 14), k(0.4F, 12, 0, 6), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -5, 14, 0), k(0.4F, 8, -14, 0), k(1, 0, 0, 0)))
			.build());

	/** İşaret (Q): sağ kolu hedefe dümdüz uzatır (0,15'te uzanmış), sol el belde, baş yana yatık; komut verir gibi. */
	public static final Klip ISARET = Klip.ozel("isaret", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), kd(0.15F, -92, -6, 0), k(0.6F, -90, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -10, 0, -38), k(0.6F, -10, 0, -38), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 0, -8, 12), k(0.6F, 0, -8, 12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, -14, 0), k(0.6F, 0, -12, 0), k(1, 0, 0, 0)))
			.build());

	/** Sarsıntı (W): kollar yana açılır (0,12), bütün gövde kesik kesik titrer (elektrik), baş sarsılır; söner. */
	public static final Klip SARSINTI = Klip.ozel("sarsinti", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -20, 0, 72), kd(0.2F, -26, 0, 64), kd(0.28F, -18, 0, 76), kd(0.36F, -24, 0, 66),
					k(0.6F, -20, 0, 70), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -20, 0, -72), kd(0.2F, -16, 0, -78), kd(0.28F, -24, 0, -64), kd(0.36F, -18, 0, -74),
					k(0.6F, -20, 0, -70), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), kd(0.12F, 0, 0, 5), kd(0.18F, 0, 0, -5), kd(0.24F, 0, 0, 4), kd(0.3F, 0, 0, -4),
					kd(0.36F, 0, 0, 3), kd(0.42F, 0, 0, -2), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), pd(0.12F, 0, 0.6F * PX, 0), pd(0.18F, 0, 0.2F * PX, 0), pd(0.24F, 0, 0.6F * PX, 0),
					pd(0.3F, 0, 0.2F * PX, 0), p(0.6F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), kd(0.15F, -10, 10, 0), kd(0.25F, -6, -12, 0), kd(0.35F, -10, 8, 0), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Gönderme (E): sağ kol göğsün önünden (0,15) yana-ileri savrulur (0,35), gövde döner; topu dosta yollar. */
	public static final Klip GONDERME = Klip.ozel("gonderme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -70, -40, 0), kd(0.35F, -84, 10, 58), k(0.6F, -78, 8, 52), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -10, 0, -20), k(0.6F, 0, 0, -12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, 16, 0), kd(0.37F, 0, -18, 0), k(0.6F, 0, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.35F, 0, -16, 0), k(0.6F, 0, -12, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Şok komutu (R; gecikme 0,5 sn): kollar yavaşça yandan başın üstüne kalkar, baş yukarı (0-0,55); 0,62'de kollar yana
	 * sert açılır, gövde sarsılır, baş öne düşer; tutar, toparlanır.
	 */
	public static final Klip SOK_KOMUTU = Klip.ozel("sok_komutu", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.55F, -168, 0, 18), kd(0.62F, -40, 0, 82), k(0.85F, -36, 0, 78), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.55F, -168, 0, -18), kd(0.62F, -40, 0, -82), k(0.85F, -36, 0, -78), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.55F, -22, 0, 0), kd(0.62F, 14, 0, 0), k(0.85F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.55F, 0, 0.8F * PX, 0), pd(0.62F, 0, -0.8F * PX, 0), p(0.75F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.55F, -6, 0, 0), kd(0.62F, 8, 0, 0), k(0.85F, 4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kurulma (geri çağırma, döngülü): kaskatı, kollar hafif yana açık; baş tık tık yana döner (sağ → orta → sol → orta),
	 * gövde her tıkta milim çöker; anahtar hızla döner ({@link Govde}).
	 */
	public static final Klip KURULMA = Klip.ozel("kurulma", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation("kafa", don(kd(0, 0, 0, 0), kd(0.2F, 0, 0, 0), kd(0.24F, 0, 18, 8), kd(0.45F, 0, 18, 8), kd(0.49F, 0, 0, 0),
					kd(0.7F, 0, 0, 0), kd(0.74F, 0, -18, -8), kd(0.95F, 0, -18, -8), kd(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, -4, 0, 12), k(1, -4, 0, 12)))
			.addAnimation("sol_kol", don(k(0, -4, 0, -12), k(1, -4, 0, -12)))
			.addAnimation(Klip.KOK, tasi(pd(0, 0, 0, 0), pd(0.24F, 0, -0.25F * PX, 0), pd(0.3F, 0, 0, 0), pd(0.74F, 0, -0.25F * PX, 0),
					pd(0.8F, 0, 0, 0), pd(1, 0, 0, 0)))
			.build());

	// --- Sürekli hareket ------------------------------------------------------------------------------------------------

	/** Anahtar sürekli döner (geri çağırmada hızlı), etek yürürken hafif sallanır, geri çağırmada gözler kapalı değil (bebek bakar). */
	static final class Govde extends MinikModel {
		private final ModelPart anahtar, etek;

		Govde(ModelPart kok) {
			super(kok);
			anahtar = govde.getChild("anahtar");
			etek = govde.getChild("etek");
		}

		@Override
		protected void minikPoz(AvatarRenderState s) {
			float hiz = Math.min(1, s.walkAnimationSpeed), t = s.ageInTicks;
			boolean kuruluyor = ((SampiyonRenderState) s).sampiyonlar$klip() == KURULMA;
			anahtar.zRot = t * (kuruluyor ? 0.45F : 0.06F);
			float adim = s.walkAnimationPos * ADIM_SIKLIGI * 0.6662F;
			etek.zRot = Mth.sin(adim) * 0.05F * hiz;
			etek.xRot = Mth.sin(adim * 2) * 0.03F * hiz;
		}
	}
}
