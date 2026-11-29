package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.OlmezSavasci;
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
 * Ölmez Savaşçı: çıplak kollu kuzey savaşçısı, başında giyilmiş kurt kafası, omuzlarında gri kürk, elde dev iki elli kılıç.
 * Doku ve kılıç {@code araclar/model/olmez_savasci.py} (128x64 ek parça, 64x64 kılıç), skin {@code araclar/skin/olmez_savasci.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: kurt kafası başlık (alnın üstünde öne uzanan burun, siyah burun ucu, iki kulak, alnın üstünde
 *       dişler), enseden sarkan post, yırtık kenarlı kürk pelerin; iki omuzda iri kürk yığını ({@code omuzluk} adıyla: kolun
 *       dönüşünün yarısını geri alır), göğüste çapraz deri kayış, kemer + kemik toka, kürk saçaklı deri peştamal, deri
 *       bileklik, kürk çizme ağzı.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#MUHAFIZ}: kılıç omzun önünde dik.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla ağır ters / çapraz / çift el; Q {@link #KAN_HIRSI} (yumruk göğüste, baş göğe:
 *       öfkeyi yakıp iyileşme); W {@link #NARA} (soluklanıp 0,3 sn'de öne atılarak kükreme); E kılıçla dönme (atılma
 *       süresince iki tur: {@code olmez_savasci.json → E.mcDonusSure / mcDonusTur}); R göğe kaldırma (ölümsüz öfke);
 *       geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(OlmezSavasci.class)
public final class OlmezSavasciModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.MUHAFIZ);
		m.silah("olmez_savasci");
		m.duzVurus(Klipler.AGIR_TERS).sirayla(Klipler.AGIR_CAPRAZ, Klipler.CIFT_EL_SAVURMA);
		m.yuva(0, KAN_HIRSI);
		m.yuva(1, NARA).onizleme(0.25F, 0.4F, 0.6F);
		m.yuva(2, Klipler.KILIC_DONME).toplam("mcDonusSure").tekrar("mcDonusTur");
		m.yuva(3, Klipler.GOGE_KALDIRMA);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi olmez_savasci.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		kok.addOrReplaceChild("kafa", InsanParcalari.hayvanBasligi(CubeListBuilder.create(), 0, 0), PartPose.ZERO); // kurt kafası başlık
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 13, true), PartPose.ZERO);
		pestamal(govde, 36, 13, 6, 7);
		pelerin(govde, 0, 20, 10, 13);
		govde.addOrReplaceChild("kayis", CubeListBuilder.create().texOffs(50, 13).addBox(-1, -7, -0.5F, 2, 14, 1),
				PartPose.offsetAndRotation(0, 6, -2.45F, 0, 0, 0.62F));
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 60, 34), PartPose.ZERO);
			InsanParcalari.kurkOmuzluk(kol, sol, 0, 34);                     // iri kürk yığını (karşı dönüşlü)
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", ayna(CubeListBuilder.create(), sol, 80, 34, -2.5F, 8.5F, -2.5F, 5, 2, 5), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler olmez_savasci.json → mcKlipSuresi) -----------------------------------------------------

	/** Kan hırsı (Q, 0,6 sn): kılıçlı kol aşağı-yana düşer (kılıç ucu öne-aşağı, yere yakın), öbür yumruk göğüste, göğüs öne, baş göğe kalkar. */
	public static final Klip KAN_HIRSI = Klip.ozel("kan_hirsi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, 12, 0, 26), k(0.72F, 10, 0, 24), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -76, 44, 0), k(0.72F, -72, 42, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, -30, 0, 0), k(0.72F, -28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.22F, -28, 0, 0), k(0.72F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -7, 0, 0), k(0.72F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.25F, 0, 0.6F, 0), p(0.72F, 0, 0.4F, 0), p(1, 0, 0, 0)))
			.build());

	/**
	 * Nara (W, 0,8 sn): soluklanıp geriye yaslanır (0-0,3), 0,375'te (0,3 sn = gecikme) gövde ve baş öne atılır, kollar
	 * yana açılır (kılıç kolun uzantısı), bacaklar açık; baş titrer, toparlanma.
	 */
	public static final Klip NARA = Klip.ozel("nara", AnimationDefinition.Builder.withLength(1)
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -18, 0, 0), kd(0.375F, 12, 0, 0), kd(0.45F, 12, 5, 0), kd(0.52F, 12, -5, 0),
					kd(0.6F, 12, 5, 0), kd(0.68F, 12, -4, 0), k(0.76F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -8, 0, 0), kd(0.375F, 14, 0, 0), k(0.76F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -24, 0, 10), kd(0.375F, 10, 0, 66), k(0.76F, 8, 0, 62), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -24, 0, -10), kd(0.375F, 10, 0, -66), k(0.76F, 8, 0, -62), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, -30, 0, 0), k(0.375F, -86, 0, 0), k(0.76F, -84, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.375F, -10, 0, 10), k(0.76F, -10, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.375F, 10, 0, -10), k(0.76F, 10, 0, -10), k(1, 0, 0, 0)))
			.build());
}
