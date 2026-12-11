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

import com.kuzencraft.sampiyonlar.champion.champions.PusuAslani;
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
 * Rengar: aslan başlı yırtıcı avcı; kahverengi-altın yele, kızıl savaş boyası, kemik diş kolye, elde kavisli kemik bıçak.
 * Doku ve bıçak {@code araclar/model/pusu_aslani.py} (128x64 ek parça, 64x64 bıçak), skin {@code araclar/skin/pusu_aslani.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: başın arkasını ve yanlarını saran gür yele (tepede kabarık tutam), öne çıkan burun + koyu burun
 *       ucu, yelenin üstünde iki yuvarlak kulak; göğüste kemik diş kolye; kemer + kemik toka, deri peştamal; arkaya sarkan
 *       kuyruk (uçta koyu püskül); iki omuzda yele kürkü; deri bileklik.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#IKI_EL}: bıçak önde çapraz, öbür el hazır (sinsi duruş).</li>
 *   <li><b>Klipler</b>: düz vuruş pençe gibi çapraz / ters savurma; Q saplama; W {@link #KUKREME} (göğüs açılıp baş göğe);
 *       E bola fırlatma; R sinsi çökme; geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(PusuAslani.class)
public final class PusuAslaniModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.IKI_EL);
		m.silah("pusu_aslani");
		m.duzVurus(Klipler.AGIR_CAPRAZ).sirayla(Klipler.AGIR_TERS);
		m.yuva(0, Klipler.SAPLAMA);
		m.yuva(1, KUKREME).onizleme(0.2F, 0.45F, 0.7F);
		m.yuva(2, Klipler.BUYU_FIRLATMA);
		m.yuva(3, Klipler.DIZ_COKME);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi pusu_aslani.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		CubeListBuilder bas = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5, -9, -2, 10, 11, 7)            // yele: başın arkası ve yanları
				.texOffs(36, 0).addBox(-2, -4, -5.5F, 4, 3, 2)          // burun
				.texOffs(50, 0).addBox(-1, -4.3F, -6, 2, 1, 1)          // burun ucu
				.texOffs(36, 8).addBox(-3, -10.5F, -1, 6, 2, 5);        // tepe tutamı
		ayna(bas, false, 58, 0, -4.8F, -11, 0, 2, 2, 1);                 // kulaklar
		ayna(bas, true, 58, 0, -4.8F, -11, 0, 2, 2, 1);
		kok.addOrReplaceChild("kafa", bas, PartPose.ZERO);
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 20, true), PartPose.ZERO);
		pestamal(govde, 40, 20, 6, 7);
		govde.addOrReplaceChild("kolye", CubeListBuilder.create()
				.texOffs(66, 0).addBox(-3.5F, 0.6F, -2.6F, 7, 1, 1)
				.texOffs(84, 0).addBox(-2.5F, 1.6F, -2.7F, 1, 2, 1)
				.texOffs(84, 0).addBox(-0.5F, 1.6F, -2.7F, 1, 2, 1)
				.texOffs(84, 0).addBox(1.5F, 1.6F, -2.7F, 1, 2, 1), PartPose.ZERO);
		PartDefinition kuyruk = govde.addOrReplaceChild("kuyruk", CubeListBuilder.create().texOffs(60, 20).addBox(-0.5F, -0.5F, 0, 1, 1, 9),
				PartPose.offsetAndRotation(0, 10.5F, 2, -0.75F, 0, 0));
		kuyruk.addOrReplaceChild("kuyruk_uc", CubeListBuilder.create().texOffs(82, 20).addBox(-1, -1, 0, 2, 2, 3),
				PartPose.offsetAndRotation(0, 0, 8.5F, 0.5F, 0, 0));
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 60, 34), PartPose.ZERO);
			InsanParcalari.kurkOmuzluk(kol, sol, 0, 34);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klibi (süre pusu_aslani.json → mcKlipSuresi) -------------------------------------------------------------

	/** Kükreme (W, 0,6 sn): çömelip 0,25'te göğüs açılır, kollar yana, baş öne-yukarı titrer; toparlanma. */
	public static final Klip KUKREME = Klip.ozel("kukreme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 14, 0, 0), kd(0.25F, -22, 0, 0), kd(0.35F, -22, 5, 0), kd(0.45F, -22, -5, 0),
					kd(0.55F, -22, 4, 0), k(0.7F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 10, 0, 0), kd(0.25F, -10, 0, 0), k(0.7F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -0.6F, 0), p(0.3F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 10), kd(0.25F, -10, 0, 70), k(0.7F, -8, 0, 64), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, -10), kd(0.25F, -10, 0, -70), k(0.7F, -8, 0, -64), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, -60, 0, 0), k(0.7F, -58, 0, 0), k(1, 0, 0, 0)))
			.build());
}
