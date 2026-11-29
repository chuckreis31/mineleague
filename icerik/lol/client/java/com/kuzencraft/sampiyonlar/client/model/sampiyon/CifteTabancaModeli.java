package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.CifteTabanca;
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
 * Çifte Tabanca: iki ışık tabancalı gece tetikçisi; düz tepeli kısa saç, sivri keçi sakalı, çeneye dek dik yakalı uzun koyu
 * palto (önü açık, arkası baldıra iner), göğüste ışıklı kolye, gümüş tokalar. Doku ve tabancalar
 * {@code araclar/model/cifte_tabanca.py} (128x64 palto, 64x64 tabanca ×2), skin {@code araclar/skin/cifte_tabanca.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: düz tepeli saç, keçi sakalı; dik palto yakası (önü açık halka), ışıklı kolye, gümüş tokalı kemer,
 *       paltonun arka eteği ({@code pelerin}, baldıra iner), bacaklara bağlı ön etek parçaları (ortası yarık), katlı manşet,
 *       çizme kıvrımı. 20 blokta: koyu uzun palto + dik yaka + iki elde açık renk tabanca.</li>
 *   <li><b>İki silah</b>: ana elde {@code cifte_tabanca} (namlu eşya +Y: silah kemiğiyle döner), öbür elde
 *       {@code cifte_tabanca_sol} (namlu kolun doğrultusunda: öbür elin silah kemiği yok, kol nişan alınca namlu da alır).</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#YAN_TEK_EL}.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #SAG_ATIS} / {@link #SOL_ATIS}; pasifin ikinci atışı {@code ozel(0)} →
 *       {@link #CIFT_ATIS} (sunucuda {@code CifteTabanca.ANIM_IKINCI}); Q {@link #ISIN_NISANI} (iki tabanca üst üste, yan
 *       duruş, 0,5'te ağır geri tepme); W {@link #CAPRAZ_ATIS}; E {@link #ATILMA_KAYIS}; R {@link #SERI_ATIS} (döngülü, kanal
 *       boyunca; erken biterse sunucu keser); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(CifteTabanca.class)
public final class CifteTabancaModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.YAN_TEK_EL);
		m.silah("cifte_tabanca");
		m.yanSilah("cifte_tabanca_sol");
		m.duzVurus(SAG_ATIS).sirayla(SOL_ATIS).onizleme(0.14F, 0.24F, 0.45F);
		m.ozel(CifteTabanca.ANIM_IKINCI, CIFT_ATIS).onizleme(0.14F, 0.26F, 0.5F);
		m.yuva(0, ISIN_NISANI).onizleme(0.3F, 0.5F, 0.62F);
		m.yuva(1, CAPRAZ_ATIS).onizleme(0.3F, 0.5F, 0.7F);
		m.yuva(2, ATILMA_KAYIS).onizleme(0.2F, 0.5F, 0.8F);
		m.yuva(3, SERI_ATIS).toplam("sure").onizleme(0.05F, 0.3F, 0.55F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi cifte_tabanca.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -9, -4.5F, 9, 2, 9)            // düz tepeli saç
				.texOffs(36, 0).addBox(-1, -0.6F, -4.4F, 2, 2, 1), PartPose.ZERO);  // çeneden sarkan keçi sakalı
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create()
				.texOffs(0, 11).addBox(-5, -2.5F, -3, 10, 3, 6)                 // dik yaka (önü açık)
				.texOffs(42, 0).addBox(-0.5F, 2.5F, -2.6F, 1, 2, 1), 0, 20, true), PartPose.ZERO);   // ışıklı kolye
		pelerin(govde, 0, 27, 9, 17);                                          // paltonun arka eteği
		for (boolean sol : new boolean[] {false, true}) {
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(CubeListBuilder.create(), sol, 54, 0, -3.5F, 6.5F, -2.5F, 5, 3, 5), PartPose.ZERO);   // katlı manşet
			CubeListBuilder bacak = ayna(CubeListBuilder.create(), sol, 36, 4, -2.5F, -0.5F, -2.6F, 4, 9, 5);  // ön etek
			ayna(bacak, sol, 54, 8, -2.5F, 9, -2.5F, 5, 1, 5);                 // çizme kıvrımı
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacak, PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler cifte_tabanca.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ---------------------
	// Ana el: kol −72 + taban −18 = −90 (öne yatay), silah −88 = namlu kolun uzantısı. Öbür el: kol −72 + taban −18, namlu
	// kendiliğinden kolun doğrultusunda (cifte_tabanca_sol).

	/** Sağ atış (düz vuruş): sağ omuz öne, sağ tabanca nişanda, 0,24'te geri tepme; sol tabanca aşağıda. */
	public static final Klip SAG_ATIS = Klip.ozel("sag_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -72, -6, 0), kd(0.22F, -72, -6, 0), k(0.3F, -88, -6, 0), k(0.5F, -72, -6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, -88, 0, 0), k(0.6F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, 12, 0, -10), k(0.6F, 12, 0, -10), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, 0, -14, 0), k(0.6F, 0, -14, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.14F, 0, 12, 0), k(0.6F, 0, 12, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol atış (düz vuruş, ikinci): sol omuz öne, sol tabanca nişanda, 0,24'te geri tepme; sağ tabanca aşağıda. */
	public static final Klip SOL_ATIS = Klip.ozel("sol_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -72, 6, 0), kd(0.22F, -72, 6, 0), k(0.3F, -88, 6, 0), k(0.5F, -72, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, 14, 0, 10), k(0.6F, 14, 0, 10), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, -60, 0, 0), k(0.6F, -60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, 0, 14, 0), k(0.6F, 0, 14, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.14F, 0, -12, 0), k(0.6F, 0, -12, 0), k(1, 0, 0, 0)))
			.build());

	/** Çift atış (pasifin ikinci atışı): iki tabanca birden öne, sol tabanca 0,26'da teper; gövde düz. */
	public static final Klip CIFT_ATIS = Klip.ozel("cift_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -72, -14, 0), k(0.6F, -72, -14, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, -88, 0, 0), k(0.6F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -72, 14, 0), kd(0.24F, -72, 14, 0), k(0.32F, -88, 14, 0), k(0.55F, -72, 14, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Işın nişanı (Q, hazırlık 0,4-0,25 sn): yana dönüp iki tabancayı üst üste öne uzatır (sol el sağın altında), 0,5'te
	 * (0,7 sn × 0,5 = 0,35 sn) ağır geri tepme iki kolu yukarı atar, gövde geri yaslanır.
	 */
	public static final Klip ISIN_NISANI = Klip.ozel("isin_nisani", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -70, 28, 0), kd(0.5F, -70, 28, 0), k(0.58F, -104, 28, 0), k(0.8F, -76, 24, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, -88, 0, 0), k(0.85F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -66, 46, 0), kd(0.5F, -66, 46, 0), k(0.58F, -100, 46, 0), k(0.8F, -72, 42, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, 4, -40, 0), kd(0.5F, 4, -40, 0), k(0.6F, -10, -40, 0), k(0.85F, 0, -34, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 0, 36, 0), k(0.85F, 0, 32, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, -14, 0, 8), k(0.85F, -14, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, 16, 0, -8), k(0.85F, 16, 0, -8), k(1, 0, 0, 0)))
			.build());

	/** Çapraz atış (W, 0,25 sn): sol tabanca öne-yukarı uzanır, sağ tabanca göğsün önünden çaprazlanır; 0,5'te sol teper. */
	public static final Klip CAPRAZ_ATIS = Klip.ozel("capraz_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -86, 4, 0), kd(0.5F, -86, 4, 0), k(0.58F, -110, 4, 0), k(0.8F, -86, 4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -48, -58, 0), k(0.8F, -48, -58, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, -40, 0, 0), k(0.8F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, 0, 22, 0), k(0.8F, 0, 22, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -6, -20, 0), k(0.8F, -6, -20, 0), k(1, 0, 0, 0)))
			.build());

	/** Atılma kayışı (E, ~0,32 sn): öne eğilip alçalır, kollar ve tabancalar geriye savrulur, palto arkada uçuşur. */
	public static final Klip ATILMA_KAYIS = Klip.ozel("atilma_kayis", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 26, 0, 0), k(0.75F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -2, 0), p(0.75F, 0, -2, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 58, 0, 14), k(0.75F, 54, 0, 12), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 58, 0, -14), k(0.75F, 54, 0, -12), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -24, 0, 0), k(0.75F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -46, 0, 0), k(0.75F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 34, 0, 0), k(0.75F, 30, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Seri atış (R, döngülü: bir tur = iki atış): iki tabanca önde, sırayla sağ ve sol teper; bacaklar serbest (yürür). */
	public static final Klip SERI_ATIS = Klip.ozel("seri_atis", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation("sag_kol", don(k(0, -72, -10, 0), k(0.1F, -86, -10, 0), k(0.4F, -72, -10, 0), k(1, -72, -10, 0)))
			.addAnimation(Klip.SILAH, don(k(0, -88, 0, 0), k(1, -88, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -72, 10, 0), k(0.5F, -72, 10, 0), k(0.6F, -86, 10, 0), k(0.9F, -72, 10, 0), k(1, -72, 10, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(1, 0, 0, 0)))
			.build());
}
