package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;

import com.kuzencraft.sampiyonlar.champion.champions.TilkiBuyucu;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.NesneParcalari;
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
import net.minecraft.world.entity.HumanoidArm;

/**
 * Tilki Büyücü: tilki kulaklı genç büyücü; sırta inen siyah saç, tepede siyah dışlı pembe içli iki kulak, kızıl-pembe korse
 * üstünde beyaz şeritler, arkada fiyonklu beyaz kuşak, beyaz kenarlı kısa etek, beyaz şeritli çan yenler; belden yükselip
 * kıvrılan iri beyaz tilki kuyruğu (üç boğum + uç tutamı); ana elin yanında süzülen pembe-mavi büyü küresi. Silah yok. Doku
 * {@code araclar/model/tilki_buyucu.py} (128x64), skin {@code araclar/skin/tilki_buyucu.py}.
 * <ul>
 *   <li><b>Canlanma</b>: kuyruk boğum boğum sallanır (yürürken daha çok, yukarı kalkar), kulaklar ara sıra seğirir; küre
 *       ana elin yanında iner kalkar, kendi ekseninde döner. Düz vuruşta küre ileri atılıp geri gelir, Q klibinde elden
 *       çıktığı anda gizlenir, yakalanınca geri görünür (yalnız istemci: o an oynayan klipten).</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #SAG_EL_ITME} / {@link #SOL_EL_SAVURMA}; Q {@link #KURE_ATMA} (0,27'de atış,
 *       0,88'de yakalama); W {@link #ATESLE_DONUS} (kollar açık hızlı tam tur, sonra el havada); E {@link #OPUCUK_UCURMA} (sol
 *       el dudakta, 0,4'te öne açılır, arka bacak kalkar); R {@link #ATILMA} (öne eğik hamle, kollar arkada); geri çağırma
 *       diz çökme.</li>
 * </ul>
 */
@ModelSahibi(TilkiBuyucu.class)
public final class TilkiBuyucuModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), TilkiBuyucuModeli::herKare);
		m.duzVurus(SAG_EL_ITME).sirayla(SOL_EL_SAVURMA);
		m.yuva(0, KURE_ATMA).onizleme(0.15F, 0.27F, 0.5F);
		m.yuva(1, ATESLE_DONUS).onizleme(0.25F, 0.5F, 0.7F);
		m.yuva(2, OPUCUK_UCURMA).onizleme(0.25F, 0.4F, 0.7F);
		m.yuva(3, ATILMA).onizleme(0.15F, 0.4F, 0.7F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi tilki_buyucu.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Saç kabuğu, perçemler, sırta inen saç; tepede iki kulak (dışa yatık, taban + uç)
		CubeListBuilder kafaKutu = CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 1, 9);
		ayna(kafaKutu, false, 36, 0, -5, -7.6F, -4.6F, 1, 8, 3);
		ayna(kafaKutu, true, 44, 0, -5, -7.6F, -4.6F, 1, 8, 3);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		for (boolean sol : new boolean[] {false, true}) {
			// üç kademe (4 → 2 → 1 piksel genişlik): üçgen tilki kulağı
			PartDefinition kulak = kafa.addOrReplaceChild(sol ? "kulak_sol" : "kulak_sag", CubeListBuilder.create().texOffs(110, 0).mirror(sol)
					.addBox(-2, -2, -0.5F, 4, 2, 1), PartPose.offsetAndRotation(sol ? 2.6F : -2.6F, -8.4F, 0.4F, -0.15F, 0, sol ? KULAK_Z : -KULAK_Z));
			PartDefinition uc = kulak.addOrReplaceChild(sol ? "kulak_sol_uc" : "kulak_sag_uc", CubeListBuilder.create().texOffs(120, 0).mirror(sol)
					.addBox(-1, -2, -0.5F, 2, 2, 1), PartPose.offset(sol ? 0.3F : -0.3F, -1.9F, 0));
			uc.addOrReplaceChild(sol ? "kulak_sol_tepe" : "kulak_sag_tepe", CubeListBuilder.create().texOffs(110, 4).mirror(sol)
					.addBox(-0.5F, -1, -0.5F, 1, 1, 1), PartPose.offset(sol ? 0.3F : -0.3F, -1.9F, 0));
		}
		PartDefinition sac = kafa.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(0, 10).addBox(-4.5F, 0, -1, 9, 9, 2),
				PartPose.offsetAndRotation(0, -8, 4.3F, 0.12F, 0, 0));
		sac.addOrReplaceChild("sac_uc", CubeListBuilder.create().texOffs(24, 12).addBox(-4, 0, -0.5F, 8, 6, 1),
				PartPose.offsetAndRotation(0, 8.6F, 0.2F, 0.1F, 0, 0));
		// Gövde: korse, kuşak + arkada fiyonk, kısa etek (ön / arka), kuyruk
		PartDefinition govde = kok.addOrReplaceChild("govde", CubeListBuilder.create()
				.texOffs(44, 12).addBox(-4.5F, 0.5F, -2.8F, 9, 7, 1)
				.texOffs(66, 0).addBox(-4.5F, 7.5F, -2.5F, 9, 3, 5)
				.texOffs(94, 0).addBox(-3, 7.3F, 2.3F, 6, 3, 2), PartPose.ZERO);
		pestamal(govde, 0, 24, 8, 6);
		govde.addOrReplaceChild("etek_arka", CubeListBuilder.create().texOffs(18, 24).addBox(-4, 0, -0.5F, 8, 6, 1),
				PartPose.offsetAndRotation(0, 10, 2.7F, 0.08F, 0, 0));
		PartDefinition k1 = govde.addOrReplaceChild("kuyruk1", CubeListBuilder.create().texOffs(0, 34).addBox(-1.5F, -1.5F, 0, 3, 3, 5),
				PartPose.offsetAndRotation(0, 10.2F, 2.6F, KUYRUK1, KUYRUK_YAN, 0));
		PartDefinition k2 = k1.addOrReplaceChild("kuyruk2", CubeListBuilder.create().texOffs(16, 34).addBox(-2.5F, -2.5F, 0, 5, 5, 7),
				PartPose.offsetAndRotation(0, 0, 4.4F, KUYRUK2, 0, 0));
		PartDefinition k3 = k2.addOrReplaceChild("kuyruk3", CubeListBuilder.create().texOffs(40, 34).addBox(-2, -2, 0, 4, 4, 5),
				PartPose.offsetAndRotation(0, 0, 6.6F, KUYRUK3, 0, 0));
		k3.addOrReplaceChild("kuyruk_uc", CubeListBuilder.create().texOffs(58, 34).addBox(-1, -1, 0, 2, 2, 2), PartPose.offsetAndRotation(0, 0, 4.6F, 0.3F, 0, 0));
		for (boolean sol : new boolean[] {false, true}) {
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", ayna(CubeListBuilder.create(), sol, 36, 24, -3.5F, 5.5F, -2.5F, 5, 4, 5), PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", CubeListBuilder.create(), PartPose.ZERO); // boş: arka etek bacak açısını okur
		}
		// Süzülen küre (kökte: gövdenin yönüyle döner, herKare ana elin yanına koyar)
		kok.addOrReplaceChild("kure", NesneParcalari.kure(CubeListBuilder.create(), 64, 24, 82, 24, 98, 24, 5, 4), PartPose.offset(-9, 4, -3));
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static final float KULAK_Z = 0.36F, KUYRUK1 = 0.05F, KUYRUK2 = 0.4F, KUYRUK3 = 0.6F;
	/** Kuyruk sola-arkaya akar (önden sol kalçanın yanında görünür). */
	private static final float KUYRUK_YAN = 0.95F;

	/** Ortak parçalar + saç, arka etek, kuyruk, kulak seğirmesi, süzülen küre. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		ModelPart kafa = kok.getChild("kafa");
		IsikBuyucusuModeli.sacSavur(kafa, s);
		IsikBuyucusuModeli.arkaEtek(kok, "etek_arka", 0.08F);
		float t = s.ageInTicks;
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		// Kuyruk: boğum boğum gecikmeli salınım; yürürken yukarı kalkar ve adımla sallanır
		ModelPart k1 = kok.getChild("govde").getChild("kuyruk1");
		ModelPart k2 = k1.getChild("kuyruk2");
		ModelPart k3 = k2.getChild("kuyruk3");
		float sal = Mth.sin(t * 0.07F), sal2 = Mth.sin(t * 0.07F - 0.8F), sal3 = Mth.sin(t * 0.07F - 1.6F);
		float adimSal = Mth.sin(adim) * yuru;
		k1.yRot = KUYRUK_YAN + sal * 0.18F + adimSal * 0.2F;
		k2.yRot = sal2 * 0.25F + Mth.sin(adim - 0.6F) * yuru * 0.2F;
		k3.yRot = sal3 * 0.3F + Mth.sin(adim - 1.2F) * yuru * 0.2F;
		k1.xRot = KUYRUK1 + 0.25F * yuru + Mth.sin(t * 0.05F) * 0.04F;
		k2.xRot = KUYRUK2 - 0.1F * yuru;
		k3.xRot = KUYRUK3 + Mth.sin(t * 0.09F) * 0.06F;
		// Kulaklar: arada bir hızlı seğirme
		float segir = Math.max(0, Mth.sin(t * 0.045F) - 0.92F) * 6;
		kafa.getChild("kulak_sag").zRot = -KULAK_Z - segir * 0.25F;
		kafa.getChild("kulak_sol").zRot = KULAK_Z + segir * 0.25F * Mth.sin(t * 0.9F);
		// Küre: ana elin yanında iner kalkar, döner; düz vuruşta ileri atılır, Q'da elden çıkınca gizli
		ModelPart kure = kok.getChild("kure");
		boolean sag = s.mainArm != HumanoidArm.LEFT;
		float x = sag ? -10.5F : 10.5F, y = 1 + Mth.sin(t * 0.1F) * 1.2F, z = -2;
		boolean gorunur = true;
		Klip klip = ((SampiyonRenderState) s).sampiyonlar$klip();
		if (klip != null) {
			float oran = ((SampiyonRenderState) s).sampiyonlar$klipSaniye() / klip.tanim.lengthInSeconds();
			if (klip == SAG_EL_ITME || klip == SOL_EL_SAVURMA) {
				float ileri = Mth.sin(Mth.clamp((oran - 0.2F) / 0.6F, 0, 1) * Mth.PI);
				z -= 7 * ileri;
				x *= 1 - 0.5F * ileri;
			} else if (klip == KURE_ATMA) {
				gorunur = oran < 0.27F || oran > 0.88F;
				float ele = Mth.clamp(oran / 0.2F, 0, 1) * (oran < 0.27F ? 1 : 0);
				x *= 1 - 0.3F * ele;
				z -= 5 * ele;
			}
		}
		kure.visible = gorunur;
		kure.x = x;
		kure.y = y;
		kure.z = z;
		kure.yRot = t * 0.06F;
		kure.xRot = 0.3F;
	}

	// --- Kendi klipleri (süreler tilki_buyucu.json → mcKlipSuresi; düz vuruşta saldırı aralığından) --------------------

	/** Sağ el itme (düz vuruş): sağ el yana-geri kurulur (0,18), 0,35'te avuç öne itilir (küre ileri atılır). */
	public static final Klip SAG_EL_ITME = Klip.ozel("sag_el_itme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -40, 20, 22), kd(0.35F, -90, -10, 0), k(0.6F, -84, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.35F, 10, 0, -16), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 0, -12, 0), kd(0.35F, 4, 10, 0), k(0.6F, 3, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.35F, 0, 0, -8), k(1, 0, 0, 0)))
			.build());

	/** Sol el savurma (düz vuruş, sıradaki): sol el göğsün önünden (0,18) dışa doğru yelpaze gibi savrulur (0,35). */
	public static final Klip SOL_EL_SAVURMA = Klip.ozel("sol_el_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -80, 56, 0), kd(0.35F, -86, -30, -10), k(0.6F, -76, -24, -8), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.35F, 10, 0, 16), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 0, 14, 0), kd(0.35F, 2, -12, 0), k(0.6F, 2, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.35F, 0, 0, 8), k(1, 0, 0, 0)))
			.build());

	/**
	 * Küre atma (Q, 1,1 sn): sağ el küreyi yanından alır (0,15), 0,27'de öne fırlatır, kol uzanık bekler (küre gidip
	 * dönüyor), 0,88'de dönen küreyi göğsüne yakalar; toparlanma.
	 */
	public static final Klip KURE_ATMA = Klip.ozel("kure_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -58, 22, 30), kd(0.27F, -96, -8, 0), k(0.75F, -90, -6, 0), kd(0.88F, -52, -30, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.27F, 14, 0, -20), k(0.75F, 10, 0, -16), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, -14, 0), kd(0.27F, 6, 8, 0), k(0.75F, 4, 6, 0), k(0.88F, -2, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.27F, -18, 0, 0), k(0.75F, -14, 0, 0), k(0.9F, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.27F, 10, 0, 0), k(0.75F, 8, 0, 0), k(0.9F, 0, 0, 0)))
			.build());

	/** Ateşle dönüş (W, 0,6 sn): kollar yana açık, 0-0,5 arası hızlı tam tur; sonra sağ el zarifçe havaya kalkar. */
	public static final Klip ATESLE_DONUS = Klip.ozel("atesle_donus", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(kd(0, 0, 0, 0), kd(0.5F, 0, -360, 0), k(1, 0, -360, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 70), k(0.5F, -20, 0, 66), k(0.7F, -150, 0, 12), k(0.85F, -146, 0, 12), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -20, 0, -70), k(0.5F, -20, 0, -66), k(0.7F, -12, 0, -30), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.5F, 0, 0, 0), k(0.7F, -12, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, 0, 0, -10), k(0.5F, 0, 0, -10), k(0.7F, 0, 0, 0)))
			.build());

	/**
	 * Öpücük uçurma (E, 0,7 sn): sol el dudağa (0,25), 0,4'te (gecikme 0,25 sn) avuç öne açılır, gövde öne eğilir, arka
	 * bacak geriye kalkar, baş yana eğik; toparlanma.
	 */
	public static final Klip OPUCUK_UCURMA = Klip.ozel("opucuk_ucurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -128, 40, 0), kd(0.4F, -96, -12, -6), k(0.7F, -90, -10, -6), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, 10, 0, 24), k(0.7F, 8, 0, 20), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 0, -10, 10), k(0.4F, -6, 0, 8), k(0.7F, -4, 0, 6), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -2, 0, 0), kd(0.4F, 8, 0, 0), k(0.7F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, 4, 0, 0), k(0.4F, 34, 0, 0), k(0.7F, 30, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Atılma (R, 0,4 sn): öne eğik hamle, kollar geriye savrulur, öndeki bacak ileri; varışta doğrulma. */
	public static final Klip ATILMA = Klip.ozel("atilma", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 28, 0, 0), k(0.7F, 26, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 55, 0, 22), k(0.7F, 50, 0, 18), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 55, 0, -22), k(0.7F, 50, 0, -18), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -40, 0, 0), k(0.7F, -36, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, 36, 0, 0), k(0.7F, 32, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -24, 0, 0), k(0.7F, -22, 0, 0), k(1, 0, 0, 0)))
			.build());
}
