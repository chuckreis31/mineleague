package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.TUY_EGIM;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.TUY_UC_EGIM;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KorsanKralice;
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
 * Korsan Kraliçe: kaptan; altın şeritli kara üç köşeli şapka ve yanda pembe tüy, omuzlara dökülen dalgalı kızıl-kahve saç,
 * altın düğmeli bordo kaptan ceketi, saçaklı altın apoletler, dantel jabo, yüksek deri çizmeler; iki elde pirinç namlulu
 * çakmaklı tabanca. Doku ve tabancalar {@code araclar/model/korsan_kralice.py} (128x64 giysi, 64x64 tabanca ×2), skin
 * {@code araclar/skin/korsan_kralice.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: şapkanın tepesi ve üçgen oluşturan üç kalkık kenarı (önde sivri uç), sol yanda arkaya kıvrık
 *       iki parçalı tüy ({@code tuy}: yürürken savrulur); arkada sırta inen saç kütlesi ve yüzün iki yanında uzun bukleler;
 *       altın tokalı kemer, dantel jabo, ceketin arka eteği ({@code pelerin}); omuzda saçaklı apolet ({@code omuzluk}: kol
 *       kalkınca omza bağlı kalır); geniş katlı manşet; diz üstünde açılan çizme konçları. 20 blokta: üç köşeli şapka + tüy +
 *       bordo-altın.</li>
 *   <li><b>İki silah</b>: ana elde {@code korsan_kralice}, öbür elde {@code korsan_kralice_sol} (namlu kolun doğrultusunda).</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#YAN_TEK_EL}.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #YAN_ATIS_SAG} / {@link #YAN_ATIS_SOL} (yan duruş, tabanca yatık); Q
 *       {@link #SEKME_ATISI} (atıp tabancayı parmakta çevirir); W {@link #SALINIM}; E {@link #HAVAYA_ATIS} (iki tabanca göğe);
 *       R {@link #KURSUN_DALGASI} (döngülü, ayaklar açık, iki tabanca yelpaze gibi tarar; kesilirse sunucu durdurur); geri
 *       çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(KorsanKralice.class)
public final class KorsanKraliceModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.YAN_TEK_EL);
		m.silah("korsan_kralice");
		m.yanSilah("korsan_kralice_sol");
		m.duzVurus(YAN_ATIS_SAG).sirayla(YAN_ATIS_SOL).onizleme(0.14F, 0.24F, 0.45F);
		m.yuva(0, SEKME_ATISI).onizleme(0.2F, 0.45F, 0.65F);
		m.yuva(1, SALINIM).onizleme(0.2F, 0.45F, 0.7F);
		m.yuva(2, HAVAYA_ATIS).onizleme(0.3F, 0.5F, 0.65F);
		m.yuva(3, KURSUN_DALGASI).toplam("sure").onizleme(0.05F, 0.3F, 0.55F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi korsan_kralice.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kafa: şapka tepesi, sırta inen saç, yüzün iki yanında bukleler
		CubeListBuilder kafaKutu = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -12, -4.5F, 9, 4, 9)                // şapka tepesi
				.texOffs(0, 13).addBox(-4.5F, -7, 4.1F, 9, 13, 2);              // arkadaki saç kütlesi
		ayna(kafaKutu, false, 22, 13, -5.1F, -6, -3, 1, 10, 4);               // bukleler (yanağın dışında)
		ayna(kafaKutu, true, 22, 13, -5.1F, -6, -3, 1, 10, 4);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		// Üç kalkık kenar: önde sivri uç (0, −7,5), arkada iki köşe (±6,5, 4,5); her kenar 14x3x1 aynı doku yerinde
		CubeListBuilder kenar = CubeListBuilder.create().texOffs(36, 0).addBox(-7, -4, -0.5F, 14, 4, 1);
		kafa.addOrReplaceChild("kenar_arka", kenar, PartPose.offsetAndRotation(0, -8.2F, 4.6F, -0.3F, 0, 0));
		kafa.addOrReplaceChild("kenar_sol", kenar, PartPose.offsetAndRotation(3.3F, -8.2F, -1.5F, 0.3F, -1.075F, 0));
		kafa.addOrReplaceChild("kenar_sag", kenar, PartPose.offsetAndRotation(-3.3F, -8.2F, -1.5F, 0.3F, 1.075F, 0));
		// Pembe tüy: sol kenardan arkaya kıvrık (InsanParcalari.herKare "tuy" / "uc"yu savurur)
		PartDefinition tuy = kafa.addOrReplaceChild("tuy", CubeListBuilder.create().texOffs(66, 0).addBox(-1, -6, -2, 2, 6, 4),
				PartPose.offsetAndRotation(4.4F, -10.5F, 2, TUY_EGIM - 0.25F, 0, 0.55F));
		tuy.addOrReplaceChild("uc", CubeListBuilder.create().texOffs(78, 0).addBox(-1, -5, -1.5F, 2, 5, 3),
				PartPose.offsetAndRotation(0, -5.5F, 0.5F, TUY_UC_EGIM, 0, 0));
		// Gövde: altın tokalı kemer, dantel jabo, ceketin arka eteği
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create()
				.texOffs(36, 6).addBox(-1.5F, 0.5F, -2.8F, 3, 3, 1), 0, 28, true), PartPose.ZERO);
		pelerin(govde, 0, 35, 10, 13);
		// Kollar: saçaklı apolet (omuzluk: herKare karşı döndürür), katlı manşet; bacaklar: çizme konçları
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 36, 12), PartPose.ZERO);
			CubeListBuilder apolet = ayna(CubeListBuilder.create(), sol, 88, 0, -4, -2.6F, -2.5F, 6, 1, 5);
			ayna(apolet, sol, 88, 6, -4, -1.6F, -2.5F, 6, 2, 5);
			kol.addOrReplaceChild("omuzluk", apolet, PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak",
					ayna(CubeListBuilder.create(), sol, 56, 12, -2.5F, 3, -2.5F, 5, 2, 5), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler korsan_kralice.json → mcKlipSuresi; düz vuruşta saldırı aralığından) --------------------

	/** Yan atış sağ (düz vuruş): yana dönük duruş, sağ kol öne, tabanca yana yatık; 0,24'te geri tepme. */
	public static final Klip YAN_ATIS_SAG = Klip.ozel("yan_atis_sag", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -72, 22, 0), kd(0.22F, -72, 22, 0), k(0.3F, -86, 22, 0), k(0.5F, -72, 22, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, -88, 0, 40), k(0.6F, -88, 0, 40), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, 6, 0, -30), k(0.6F, 6, 0, -30), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, 0, -28, 0), k(0.6F, 0, -28, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.14F, 0, 24, 6), k(0.6F, 0, 24, 6), k(1, 0, 0, 0)))
			.build());

	/** Yan atış sol (düz vuruş, ikinci): öbür yana dönük, sol tabancayla; sağ tabanca omza kalkık. */
	public static final Klip YAN_ATIS_SOL = Klip.ozel("yan_atis_sol", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -72, -22, 0), kd(0.22F, -72, -22, 0), k(0.3F, -86, -22, 0), k(0.5F, -72, -22, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -110, -10, 20), k(0.6F, -110, -10, 20), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, 10, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, 0, 28, 0), k(0.6F, 0, 28, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.14F, 0, -24, -6), k(0.6F, 0, -24, -6), k(1, 0, 0, 0)))
			.build());

	/** Sekme atışı (Q): sağ tabancayla 0,2'de atar, sonra tabancayı parmakta bir tur çevirip yukarı kaldırır. */
	public static final Klip SEKME_ATISI = Klip.ozel("sekme_atisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -72, -4, 0), kd(0.2F, -72, -4, 0), k(0.27F, -88, -4, 0), k(0.45F, -60, -4, 10), k(0.8F, -90, -4, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(kd(0, 0, 0, 0), kd(0.12F, -88, 0, 0), kd(0.38F, -88, 0, 0), kd(0.75F, 272, 0, 0), kd(0.85F, 272, 0, 0), kd(1, 360, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 0, -12, 0), k(0.6F, 0, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 0, 10, 0), k(0.6F, -8, 10, 8), k(1, 0, 0, 0)))
			.build());

	/** Salınım (W): kalça yana salınır, sol el belde, sağ tabanca parmakta döner, baş yana eğik. */
	public static final Klip SALINIM = Klip.ozel("salinim", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, 0, 10, 6), k(0.55F, 0, -6, -6), k(0.8F, 0, 4, 3), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 10, -30, -42), k(0.8F, 10, -30, -42), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -40, 0, 20), k(0.8F, -40, 0, 20), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(kd(0, 0, 0, 0), kd(0.2F, 0, 0, 0), kd(0.75F, 720, 0, 0), kd(1, 720, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 0, 0, 14), k(0.55F, 0, 0, -10), k(0.8F, 0, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, -10, 0, 0), k(0.55F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, 6, 0, 0), k(0.55F, -10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Havaya atış (E, 0,25 sn): iki tabanca göğe kalkar, baş yukarı; 0,5'te ikisi birden teper, gövde hafif geri. */
	public static final Klip HAVAYA_ATIS = Klip.ozel("havaya_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -148, -14, 0), kd(0.5F, -148, -14, 0), k(0.58F, -134, -14, 0), k(0.8F, -146, -14, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, -88, 0, 0), k(0.8F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -148, 14, 0), kd(0.5F, -148, 14, 0), k(0.58F, -134, 14, 0), k(0.8F, -146, 14, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -22, 0, 0), k(0.8F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -4, 0, 0), k(0.58F, -8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kurşun dalgası (R, döngülü: bir tur 0,4 sn): ayaklar açık, hafif çömelik; iki tabanca önde, biri sağa biri sola
	 * yelpaze gibi tararken sırayla teper. Kanal yerinde: bacak hareketi klipte.
	 */
	public static final Klip KURSUN_DALGASI = Klip.ozel("kursun_dalgasi", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation("sag_kol", don(k(0, -74, -26, 0), k(0.15F, -84, -26, 0), k(0.5F, -74, 8, 0), k(0.65F, -84, 8, 0), k(1, -74, -26, 0)))
			.addAnimation(Klip.SILAH, don(k(0, -88, 0, 0), k(1, -88, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -74, -8, 0), k(0.35F, -84, -8, 0), k(0.5F, -74, 26, 0), k(0.85F, -84, 26, 0), k(1, -74, -8, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 12), k(1, 0, 0, 12)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, -12), k(1, 0, 0, -12)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, -1, 0), p(1, 0, -1, 0)))
			.addAnimation("kafa", don(k(0, 4, 0, 0), k(1, 4, 0, 0)))
			.build());
}
