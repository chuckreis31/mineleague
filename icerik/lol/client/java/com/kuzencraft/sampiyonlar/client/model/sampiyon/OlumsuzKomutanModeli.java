package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kolZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.OlumsuzKomutan;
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
 * Ölümsüz Komutan: diriltilmiş dev general; kemik boynuzlu, çene kafesli çatlak miğfer (kızıl göz yarığı), paslı zırh,
 * göğüste yeşil ruh ışığı, kemik dikenli omuzluklar, uzun yırtık pelerin; elde iki elle taşınan dev cellat baltası. Doku ve
 * balta {@code araclar/model/olumsuz_komutan.py} (128x128 ek parça, 64x64 balta), skin {@code araclar/skin/olumsuz_komutan.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: kapalı miğfer + çene kafesi + tepe sırtı, iki parçalı yukarı kıvrık boynuzlar; paslı göğüs
 *       zırhı + ruh ışığı, kafatası tokalı kemer, zincir plaka peştamal, yırtık uzun pelerin; iki lamlı omuzluk + üç kemik
 *       diken (kolun dönüşünün yarısını geri alır), dirseklik, bileklik, uyluk plakası, dizlik, demir çizme.</li>
 *   <li><b>Görünüş bayrağı</b> {@link OlumsuzKomutan#BAYRAK_DIRILIS} (pasif diriliş süresi): miğferin ve omuzların üstünde
 *       yeşil ruh alevi, göğüste büyüyen ruh ışığı.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#IKI_EL}: balta göğsün önünde çapraz.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla ağır çapraz / dikey; Q {@link #BALTA_YUKLEME} (döngülü: baltayı başının üstünde göğe
 *       kaldırıp titreyerek yükler, yük süresi boyunca), bırakınca ağır indirme ({@code ozel}); W {@link #RUH_CAGIRMA} (kollar
 *       aşağıda açık, baş geride); E {@link #BOGURME} (geriye çekilip 0,25 sn'de öne atılarak böğürür); R {@link #HUCUM}
 *       (döngülü: öne eğik koşu, balta arkada sürüklenir, süre boyunca), tekrar basınca sıçrayış ({@code ozel}: gökten
 *       indirme) ve yere çarpma {@link #YERE_CARPMA} ({@code ozel}); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(OlumsuzKomutan.class)
public final class OlumsuzKomutanModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.IKI_EL);
		m.silah("olumsuz_komutan");
		m.duzVurus(Klipler.AGIR_CAPRAZ).sirayla(Klipler.AGIR_DIKEY);
		m.yuva(0, BALTA_YUKLEME).toplam("yukSure").onizleme(0.1F, 0.3F, 0.6F);
		m.yuva(1, RUH_CAGIRMA).onizleme(0.2F, 0.4F, 0.7F);
		m.yuva(2, BOGURME).onizleme(0.25F, 0.36F, 0.6F);
		m.yuva(3, HUCUM).toplam("sure").onizleme(0.02F, 0.05F, 0.08F);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(OlumsuzKomutan.ANIM_INDIRME, Klipler.AGIR_INDIRME).onizleme(0.15F, 0.3F, 0.55F);
		m.ozel(OlumsuzKomutan.ANIM_YERE_CARPMA, YERE_CARPMA).onizleme(0.05F, 0.14F, 0.5F);
		m.ozel(OlumsuzKomutan.ANIM_SICRAYIS, Klipler.GOKTEN_INDIRME).onizleme(0.1F, 0.2F, 0.26F);
		m.goster("alev", OlumsuzKomutan.BAYRAK_DIRILIS);
		m.goster("alev_sag", OlumsuzKomutan.BAYRAK_DIRILIS);
		m.goster("alev_sol", OlumsuzKomutan.BAYRAK_DIRILIS);
		m.goster("ruh_buyuk", OlumsuzKomutan.BAYRAK_DIRILIS);
	}

	/** Ek parçalar (doku yerleşimi olumsuz_komutan.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.5F, -4.5F, 9, 9, 9)        // kapalı miğfer
				.texOffs(36, 0).addBox(-3.5F, -3, -5.5F, 7, 3, 1)          // çene kafesi
				.texOffs(52, 0).addBox(-0.5F, -10.5F, -4, 1, 2, 8),        // tepe sırtı
				PartPose.ZERO);
		boynuz(kafa, false);
		boynuz(kafa, true);
		kafa.addOrReplaceChild("alev", CubeListBuilder.create().texOffs(90, 0).addBox(-3, -13.5F, -2, 6, 5, 4), PartPose.ZERO);

		PartDefinition govde = kok.addOrReplaceChild("govde", CubeListBuilder.create()
				.texOffs(0, 18).addBox(-4.5F, 0.5F, -3, 9, 9, 6)           // paslı göğüs zırhı
				.texOffs(32, 18).addBox(-1.5F, 2.5F, -3.6F, 3, 3, 1)       // ruh ışığı
				.texOffs(52, 18).addBox(-5, 9, -3.5F, 10, 2, 7)            // kemer
				.texOffs(86, 18).addBox(-1.5F, 8.5F, -4, 3, 3, 1),         // kafatası toka
				PartPose.ZERO);
		govde.addOrReplaceChild("ruh_buyuk", CubeListBuilder.create().texOffs(40, 18).addBox(-2.5F, 1.5F, -3.8F, 5, 5, 1), PartPose.ZERO);
		pestamal(govde, 94, 18, 8, 7);
		pelerin(govde, 0, 34, 11, 17);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 64, 34), PartPose.ZERO);
			PartDefinition omuz = omuzluk(kol, sol, 24, 34, 2, false);
			// Omuzluk kubbesinin üstünde kemik dikenler (sağ omuz koordinatı; dışa = −x, z− öne)
			InsanParcalari.diken(omuz, "kemik_buyuk", sol, KEMIK, -3.4F, -3.3F, 0, 0, -0.5F);
			InsanParcalari.diken(omuz, "kemik_on", sol, KEMIK, -2.2F, -3.3F, -2.4F, 0.5F, -0.3F);
			InsanParcalari.diken(omuz, "kemik_arka", sol, KEMIK, -2.2F, -3.3F, 2.4F, -0.5F, -0.3F);
			omuz.addOrReplaceChild(sol ? "alev_sol" : "alev_sag", ayna(CubeListBuilder.create(), sol, 90, 0, -5.5F, -8.5F, -2, 6, 5, 4), PartPose.ZERO);
			CubeListBuilder bacak = bacakZirhi(CubeListBuilder.create(), sol, 104, 34);
			ayna(bacak, sol, 0, 52, -2.5F, 9, -2.5F, 5, 3, 5);                                           // demir çizme
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacak, PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Miğferin yanından dışa çıkıp ucu yukarı kıvrılan iki parçalı kemik boynuz (taban 3x5 (70, 0), uç 2x4 (82, 0)). */
	private static void boynuz(PartDefinition kafa, boolean sol) {
		String ad = sol ? "boynuz_sol" : "boynuz_sag";
		PartDefinition taban = InsanParcalari.diken(kafa, ad, sol, BOYNUZ, -4.2F, -6.6F, -0.5F, -0.2F, -1.05F);
		taban.addOrReplaceChild(ad + "_uc", CubeListBuilder.create().texOffs(82, 0).mirror(sol).addBox(-1, -4, -1, 2, 4, 2),
				PartPose.offsetAndRotation(0, -4.8F, 0, -0.2F, 0, sol ? -0.75F : 0.75F));
	}

	/** Boynuz (taban + uç; uç {@link #boynuz} yeniden kurar) ve omuz kemik dikeni: taban 2x4 (52, 34) + uç 1x3 (60, 34). */
	private static final YaratikParcalari.Diken BOYNUZ = new YaratikParcalari.Diken(70, 0, 3, 5, 82, 0, 2, 4, -5 + 0.2F),
			KEMIK = new YaratikParcalari.Diken(52, 34, 2, 4, 60, 34, 1, 3, -4 + 0.2F);

	// --- Kendi klipleri (süreler olumsuz_komutan.json → mcKlipSuresi) ---------------------------------------------------

	/**
	 * Balta yükleme (Q, döngülü; yük süresi boyunca): ayaklar açık çömelir, balta iki elle başın üstünde göğe dik (kolun
	 * uzantısı), gövde geriye gerilmiş; kollar ve gövde titrer. (Omuz arkasına kurulunca önden balta hiç görünmüyordu.)
	 */
	public static final Klip BALTA_YUKLEME = Klip.ozel("balta_yukleme", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, don(k(0, -8, 8, 0), k(0.25F, -7, 9, 1), k(0.5F, -8, 8, 0), k(0.75F, -7, 7, -1), k(1, -8, 8, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, -1.5F, 0), p(0.5F, 0, -1.7F, 0), p(1, 0, -1.5F, 0)))
			.addAnimation("sag_kol", don(k(0, -166, -8, 10), k(0.25F, -169, -8, 10), k(0.5F, -166, -8, 10), k(0.75F, -169, -8, 10), k(1, -166, -8, 10)))
			.addAnimation(Klip.SILAH, don(k(0, -86, 0, 0), k(1, -86, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -178, 14, -6), k(0.25F, -181, 14, -6), k(0.5F, -178, 14, -6), k(0.75F, -181, 14, -6), k(1, -178, 14, -6)))
			.addAnimation("kafa", don(k(0, -14, 0, 0), k(1, -14, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, -18, 0, 12), k(1, -18, 0, 12)))
			.addAnimation("sol_bacak", don(k(0, 16, 0, -12), k(1, 16, 0, -12)))
			.build());

	/** Ruh çağırma (W, 0,7 sn): kollar aşağıda yana açılır, avuçlar yukarı, göğüs ileri, baş geride; toparlanma. */
	public static final Klip RUH_CAGIRMA = Klip.ozel("ruh_cagirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -24, 0, 42), k(0.75F, -22, 0, 40), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, -50, 0, 0), k(0.75F, -50, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -30, 0, -48), k(0.75F, -28, 0, -46), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -10, 0, 0), k(0.75F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -30, 0, 0), k(0.75F, -26, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Böğürme (E, 0,7 sn): geriye çekilir, kollar geride (0,25); 0,36'da (0,25 sn = gecikme) gövde ve baş öne atılır, kollar
	 * arkaya-yana açılır, baş titrer; toparlanma.
	 */
	public static final Klip BOGURME = Klip.ozel("bogurme", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -10, 0, 0), kd(0.36F, 16, 0, 0), k(0.72F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -22, 0, 0), kd(0.36F, 10, 0, 0), kd(0.44F, 10, 5, 0), kd(0.52F, 10, -5, 0),
					kd(0.6F, 10, 4, 0), k(0.72F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, 12, 0, 14), kd(0.36F, 26, 0, 44), k(0.72F, 22, 0, 40), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.36F, -60, 0, 0), k(0.72F, -60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, 12, 0, -14), kd(0.36F, 26, 0, -44), k(0.72F, 22, 0, -40), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.36F, -14, 0, 8), k(0.72F, -12, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.36F, 12, 0, -8), k(0.72F, 10, 0, -8), k(1, 0, 0, 0)))
			.build());

	/** Hücum (R, döngülü; süre boyunca): gövde öne eğik, balta sağda arkaya-aşağı sürüklenir, sol kol koşuda sallanır. */
	public static final Klip HUCUM = Klip.ozel("hucum", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, don(k(0, 20, 0, 0), k(0.5F, 22, 0, 0), k(1, 20, 0, 0)))
			.addAnimation("kafa", don(k(0, -18, 0, 0), k(1, -18, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 34, 0, 16), k(0.5F, 38, 0, 16), k(1, 34, 0, 16)))
			.addAnimation(Klip.SILAH, don(k(0, -125, 0, 0), k(1, -125, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -50, 0, -10), k(0.5F, 34, 0, -10), k(1, -50, 0, -10)))
			.build());

	/** Yere çarpma (hücumun sonu, 0,8 sn): balta baş üstünden başlar, 0,12'de yere iner (hasar anı), çöküş; toparlanma. */
	public static final Klip YERE_CARPMA = Klip.ozel("yere_carpma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, -168, -12, 0), kd(0.12F, -40, -22, 0), k(0.55F, -38, -22, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -182, 18, 0), kd(0.12F, -56, 30, 0), k(0.55F, -54, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, -88, 0, 0), kd(0.12F, -84, 0, 0), k(0.55F, -82, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, -10, 0, 0), kd(0.12F, 26, 0, 0), k(0.55F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, -2.5F, -1), p(0.55F, 0, -2.2F, -1), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, -24, 0, 0), k(0.12F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, -32, 0, 8), k(0.55F, -28, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, 22, 0, -8), k(0.55F, 20, 0, -8), k(1, 0, 0, 0)))
			.build());
}
