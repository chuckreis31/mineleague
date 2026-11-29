package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.BuzTrolu;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.YaratikParcalari;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Buz Trolü: iri buz trolü; kırık buz taç, öne taşan alt çene ve yukarı kalkan dişler, omuzlarda buz kristalli beyaz kürk,
 * elde iki elle taşınan buz sopa. Doku ve sopa {@code araclar/model/buz_trolu.py} (128x64 ek parça, 64x64 sopa), skin
 * {@code araclar/skin/buz_trolu.py}. Tür insan: trolün iriliği ek parçalardan (kürk yaka, omuz yığını, yelek) gelir, oyuncu
 * iskeleti hareketlere yetiyor.
 * <ul>
 *   <li><b>Ek parçalar</b>: kafada taç bandı + buz sivrileri (sol arkadaki kırık), kalın kaş, alt çene + iki diş, sivri kulaklar;
 *       boyunda kürk yaka, göğüste kürk yelek, deri kemer + buz toka, kürk peştamal; omuzlarda kürk yığını ve içinden çıkan iki
 *       buz kristali (kürkle birlikte kolun dönüşünün yarısını geri alır); bilek ve baldırda kürk sargı.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#IKI_EL}: sopa göğsün önünde çapraz.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla ağır çapraz / dikey; Q {@link #CENE_ACMA} (başını geri atıp çenesini şaklatır), güçlenen
 *       vuruşu {@link #ATILIP_VURUS} (öne atılıp dişler + sopa; sunucuda {@code BuzTrolu.saldiriIsabet} → {@code ozel}); W yere
 *       vurma (buz alanı); E {@link #AVUC_KALDIRMA} (sol eli aşağıdan göğe savurur, 0,25 sn'de en üstte); R {@link #CAN_EMME}
 *       (sol eli hedefe uzatır, 0,25 sn'de pençe, sonra göğsüne çeker); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(BuzTrolu.class)
public final class BuzTroluModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.IKI_EL);
		m.silah("buz_trolu");
		m.duzVurus(Klipler.AGIR_CAPRAZ).sirayla(Klipler.AGIR_DIKEY);
		m.yuva(0, CENE_ACMA).onizleme(0.3F, 0.5F, 0.7F);
		m.yuva(1, Klipler.YERE_VURMA).onizleme(0.25F, 0.44F, 0.7F);
		m.yuva(2, AVUC_KALDIRMA).onizleme(0.22F, 0.42F, 0.7F);
		m.yuva(3, CAN_EMME).onizleme(0.33F, 0.55F, 0.78F);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(BuzTrolu.ANIM_ISIRIK, ATILIP_VURUS).onizleme(0.15F, 0.32F, 0.6F);
	}

	/** Ek parçalar (doku yerleşimi buz_trolu.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		CubeListBuilder kafaKutu = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -9, -4.5F, 9, 2, 9)        // taç bandı
				.texOffs(60, 0).addBox(-4.5F, -2.5F, -5.4F, 9, 3, 2)    // öne taşan alt çene
				.texOffs(94, 0).addBox(-4.5F, -5.2F, -4.6F, 9, 1, 1);   // kalın kaş
		for (boolean sol : new boolean[] {false, true}) {
			ayna(kafaKutu, sol, 82, 0, -4.2F, -4.8F, -5.1F, 1, 3, 1);  // çene köşesinden yukarı diş
			ayna(kafaKutu, sol, 86, 0, -7, -6, -0.5F, 3, 2, 1);        // yana sivri kulak
		}
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		// Kırık buz taç: ortada büyük sivri, iki yanda orta sivriler, sağ arkada bir tane (sol arkadaki kırık)
		InsanParcalari.diken(kafa, "tac_orta", false, BUYUK, 0, -8.6F, -3.6F, -0.12F, 0);
		InsanParcalari.diken(kafa, "tac_on_sag", false, ORTA, -3, -8.6F, -3.4F, -0.12F, -0.3F);
		InsanParcalari.diken(kafa, "tac_on_sol", true, ORTA, -3, -8.6F, -3.4F, -0.12F, -0.3F);
		InsanParcalari.diken(kafa, "tac_yan_sag", false, ORTA, -3.6F, -8.6F, 0.4F, 0, -0.45F);
		InsanParcalari.diken(kafa, "tac_yan_sol", true, ORTA, -3.6F, -8.6F, 0.4F, 0, -0.45F);
		InsanParcalari.diken(kafa, "tac_arka", false, BUYUK, -2.2F, -8.6F, 3.4F, 0.25F, -0.2F);

		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create()
				.texOffs(64, 20).addBox(-5.5F, -0.5F, -3.5F, 11, 3, 7)     // kürk yaka
				.texOffs(36, 8).addBox(-4.5F, 1, -2.5F, 9, 7, 5), 64, 8, true), PartPose.ZERO); // kürk yelek + kemer
		pestamal(govde, 100, 8, 6, 7);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(CubeListBuilder.create(), sol, 0, 12, -3.5F, 6.5F, -2.5F, 5, 3, 5), PartPose.ZERO);   // bilek kürkü
			PartDefinition omuz = InsanParcalari.kurkOmuzluk(kol, sol, 0, 30);
			// Kürkün içinden fışkıran buz kristalleri (sağ omuz koordinatı; dışa = −x, z− öne)
			InsanParcalari.diken(omuz, "buz_buyuk", sol, BUYUK, -4, -3.3F, 0.8F, 0.15F, -0.35F);
			InsanParcalari.diken(omuz, "buz_on", sol, ORTA, -1.8F, -3.3F, -1.8F, -0.35F, -0.12F);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak",
					ayna(CubeListBuilder.create(), sol, 0, 20, -2.5F, 8.5F, -2.5F, 5, 3, 5), PartPose.ZERO);   // baldır kürkü
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Buz sivrileri ({@link InsanParcalari#diken}): büyük taban 2x5 (36, 0) + uç 1x3 (44, 0); orta 2x3 (48, 0) + 1x2 (56, 0). */
	private static final YaratikParcalari.Diken BUYUK = new YaratikParcalari.Diken(36, 0, 2, 5, 44, 0, 1, 3, -5 + 0.2F),
			ORTA = new YaratikParcalari.Diken(48, 0, 2, 3, 56, 0, 1, 2, -3 + 0.2F);

	// --- Kendi klipleri (süreler buz_trolu.json → mcKlipSuresi) ---------------------------------------------------------

	/** Çene açma (Q, 0,45 sn): başını geriye atıp ağzını açar (0,3), sertçe öne şaklatır (0,5); sopa hafif kalkar. */
	public static final Klip CENE_ACMA = Klip.ozel("cene_acma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -30, 0, 0), kd(0.5F, 18, 0, 0), k(0.7F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -7, 0, 0), kd(0.5F, 9, 0, 0), k(0.7F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -40, 0, 12), k(0.5F, -30, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -34, 0, -26), k(0.5F, -14, 0, -12), k(1, 0, 0, 0)))
			.build());

	/**
	 * Atılıp vuruş (Q'nun güçlenen vuruşu, 0,6 sn): başı geri, ağzı açık kurulur (0,15), 0,32'de öne atılıp hedefe dişlerini geçirir;
	 * sopa sağ üstten çapraz iner, sol el hedefi kavrar; toparlanma.
	 */
	public static final Klip ATILIP_VURUS = Klip.ozel("atilip_vurus", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, 1), p(0.32F, 0, 0, -3), p(0.6F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -8, 0, 0), kd(0.32F, 20, 0, 0), k(0.6F, 16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -32, 0, 0), kd(0.32F, 16, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -150, 35, 35), k(0.34F, -55, -50, -10), k(0.6F, -40, -45, -5), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, 20, 0, 0), k(0.34F, -85, 0, 0), k(0.6F, -85, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -60, 0, -30), k(0.32F, -84, 18, 0), k(0.6F, -62, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.32F, -24, 0, 0), k(0.6F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.32F, 18, 0, 0), k(0.6F, 15, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Avuç kaldırma (E, 0,6 sn): çömelip sol eli yanda yere indirir (0,25), 0,42'de (0,25 sn = gecikme) avucu açık göğe
	 * savurur, gövde doğrulur, baş kalkar; sopa yanda.
	 */
	public static final Klip AVUC_KALDIRMA = Klip.ozel("avuc_kaldirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, 22, 0, -30), kd(0.42F, -150, 0, -22), k(0.75F, -140, 0, -18), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -10, 0, 12), k(0.42F, -28, 0, 22), k(0.75F, -24, 0, 20), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, 12, -14, 0), kd(0.42F, -10, 10, 0), k(0.75F, -8, 8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.25F, 0, -1.5F, 0), p(0.42F, 0, 0.4F, 0), p(0.75F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 16, 0, 0), k(0.42F, -26, 0, 0), k(0.75F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, -22, 0, 8), k(0.42F, -6, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, 20, 0, -8), k(0.42F, 6, 0, -6), k(1, 0, 0, 0)))
			.build());

	/**
	 * Can emme (R, 0,75 sn): sol eli açık pençe hedefe uzatır, 0,33'te (0,25 sn = gecikme) en uzakta; sonra yumruk yapıp
	 * göğsüne çeker, baş geriye, sopa yana açılır (gücü içine çekiyor).
	 */
	public static final Klip CAN_EMME = Klip.ozel("can_emme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -60, 0, -15), kd(0.33F, -96, 10, 0), k(0.5F, -92, 10, 0), k(0.78F, -62, -34, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.33F, 0, 0, -1.5F), p(0.5F, 0, 0, -1.5F), p(0.78F, 0, 0, 0.5F), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.33F, 10, -10, 0), k(0.5F, 10, -10, 0), k(0.78F, -12, 5, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.33F, 6, -8, 0), k(0.5F, 4, -8, 0), k(0.78F, -26, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.33F, -10, 0, 26), k(0.78F, -6, 0, 36), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.33F, -18, 0, 0), k(0.78F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.33F, 14, 0, 0), k(0.78F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());
}
