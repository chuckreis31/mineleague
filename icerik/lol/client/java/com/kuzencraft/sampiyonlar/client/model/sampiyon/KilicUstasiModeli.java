package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KilicUstasi;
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
 * Kılıç Ustası: dağ manastırından gezgin kılıççı; geniş konik hasır şapka, alt yüzde yeşil bez maske, omuzları saran
 * altın yakalı yeşil atkı, sırtta boş kını taşıyan uzun koyu yeşil pelerin, önde yeşil etek, altın bileklikler; elde ince
 * düz kılıç. Doku ve kılıç {@code araclar/model/kilic_ustasi.py} (128x64 ek parça, 64x64 kılıç), skin
 * {@code araclar/skin/kilic_ustasi.py}.
 * <ul>
 *   <li><b>Taşıma</b> {@link #TASIMA} ({@link TasimaPozu#YAN_TEK_EL}'in cilalı hâli): kılıç sağ yanda, uç öne-aşağı.</li>
 *   <li><b>Klipler</b> (hafif kılıç: ağır setten kısa ve keskin): düz vuruş sırayla {@link Klipler#KILIC_SAVURMA} /
 *       {@link #TERS_YATAY} / {@link Klipler#SAPLAMA}; dördüncü vuruşun ikinci darbesi {@link #CIFT_KESIS} ({@code ozel(0)},
 *       sunucuda {@code KilicUstasi.ANIM_CIFTE}); Q {@link #ATILMA_KESIS} (görünmez sıçrayışlar, başta ve sonda görünür);
 *       W {@link #BAGDAS} (bağdaş kurup kılıcı önüne diker; kanal süresine gerilir, kımıldayınca sunucu keser); E
 *       {@link #KILIC_SELAMI}; R {@link #HIZ_ATILIMI}; geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(KilicUstasi.class)
public final class KilicUstasiModeli extends ModelTanimi {
	/** Hafif tek el taşıyışı: kol yanda hafif önde, kılıç ucu öne-aşağı (YAN_TEK_EL'den biraz daha dışa ve kalkık). */
	public static final TasimaPozu TASIMA = new TasimaPozu("yan_tek_el_hafif", -12, 6, 8, -34, 0, 0, null);

	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TASIMA);
		m.silah("kilic_ustasi");
		m.duzVurus(Klipler.KILIC_SAVURMA).sirayla(TERS_YATAY, Klipler.SAPLAMA);
		m.yuva(0, ATILMA_KESIS).onizleme(0.2F, 0.32F, 0.6F);
		m.yuva(1, BAGDAS).toplam("sure").onizleme(0.03F, 0.3F, 0.97F);
		m.yuva(2, KILIC_SELAMI).onizleme(0.2F, 0.35F, 0.6F);
		m.yuva(3, HIZ_ATILIMI).onizleme(0.2F, 0.4F, 0.65F);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(KilicUstasi.ANIM_CIFTE, CIFT_KESIS).onizleme(0.18F, 0.3F, 0.5F);
	}

	/** Ek parçalar (doku yerleşimi kilic_ustasi.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Geniş konik hasır şapka: kenar 14x1x14 alnın hizasında, üstünde basamaklı koni ve tepe düğmesi
		kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-7, -8.4F, -7, 14, 1, 14)
				.texOffs(0, 15).addBox(-5, -10.4F, -5, 10, 2, 10)
				.texOffs(40, 15).addBox(-3, -12.4F, -3, 6, 2, 6)
				.texOffs(64, 15).addBox(-1, -13.4F, -1, 2, 1, 2)
				.texOffs(22, 47).addBox(-4.5F, -3.1F, -4.6F, 9, 3, 1), PartPose.ZERO);   // bez maske (burnun altından çeneye)
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 66, 27, true)
				.texOffs(38, 27).addBox(-4.5F, -0.5F, -2.5F, 9, 3, 5), PartPose.ZERO);   // omuz atkısı (altın V yaka)
		pestamal(govde, 104, 27, 6, 8);
		PartDefinition pelerin = pelerin(govde, 0, 27, 10, 18);
		// Sırtta çapraz boş kın: pelerinin dış yüzünde (pelerinle savrulur), sağ omuzdan sol kalçaya
		pelerin.addOrReplaceChild("kin", CubeListBuilder.create()
				.texOffs(22, 27).addBox(-1, -7, -0.5F, 2, 14, 1)
				.texOffs(28, 27).addBox(-1.5F, -8.5F, -1, 3, 2, 2)
				.texOffs(28, 31).addBox(-1.5F, 6.5F, -1, 3, 2, 2), PartPose.offsetAndRotation(0, 6.5F, 1.6F, 0, 0, -0.62F));
		for (boolean sol : new boolean[] {false, true}) {
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 0, 47), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler kilic_ustasi.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------
	// Kol açıları vanilya eşya tutma tabanına (sağ kol −18°) eklenir; dik kılıcın ileri yataydan yükselişi ≈ 18 − kolX + silahX.

	/** Ters yatay kesiş (düz vuruş): kılıç sol kalçadan bel hizasında sağa süpürülür (0,3), gövde soldan sağa burulur. */
	public static final Klip TERS_YATAY = Klip.ozel("ters_yatay", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, -62, -62, 0), kd(0.32F, -70, 46, 30), k(0.5F, -50, 30, 18), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, 10, 0, -14), k(0.32F, -16, 0, -8), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.16F, -70, 0, 0), k(0.32F, -84, 0, 0), k(0.5F, -70, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, 0, 20, 0), kd(0.34F, 0, -20, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Çifte kesiş (dördüncü vuruşun ikinci darbesi): baş üstünden sol alta iner (0,18), dönüşte sol alttan sağ üste çıkar
	 * (0,36): havada X çizen iki hızlı kesik.
	 */
	public static final Klip CIFT_KESIS = Klip.ozel("cift_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, -140, 24, 24), kd(0.18F, -44, -44, -6), k(0.24F, -46, -50, -6),
					kd(0.36F, -150, 30, 34), k(0.55F, -110, 20, 20), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.08F, 20, 0, 0), k(0.18F, -40, 0, 0), k(0.24F, -60, 0, 0), k(0.36F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, 0, -14, 0), kd(0.18F, 4, 18, 0), k(0.24F, 4, 18, 0), kd(0.36F, -4, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -20, 0, -10), k(0.36F, 6, 0, -14), k(1, 0, 0, 0)))
			.build());

	/**
	 * Atılma kesişi (Q, 0,45 sn): çöker, kılıcı geriye alır (0-0,15), öne atılıp kılıcı önünden geçirir (0,3); oyuncu
	 * sıçrayışlar boyunca görünmez: klip başta ve sonda okunur.
	 */
	public static final Klip ATILMA_KESIS = Klip.ozel("atilma_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 14, 18, 0), kd(0.3F, 22, -16, 0), k(0.6F, 12, -10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -2, 0), p(0.3F, 0, -1, -3), p(0.6F, 0, -1, -2), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 40, 0, 30), kd(0.3F, -76, -40, 0), k(0.6F, -60, -36, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -60, 0, 0), k(0.3F, -86, 0, 0), k(0.6F, -82, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -40, 0, -10), k(0.3F, 30, 0, -16), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 0), k(0.3F, -40, 0, 0), k(0.6F, -26, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, 24, 0, 0), k(0.3F, 34, 0, 0), k(0.6F, 20, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Bağdaş (W kanalı): yere oturup bacaklarını önünde çaprazlar, iki eliyle kılıcı önüne dik tutar, baş eğik. Döngüsüz:
	 * kanal süresine gerilir (giriş / çıkış ilk ve son %5'te); kımıldayınca sunucu keser.
	 */
	public static final Klip BAGDAS = Klip.ozel("bagdas", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.05F, 0, -9.5F, 0), p(0.96F, 0, -9.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.05F, -86, 32, 0), k(0.96F, -86, 32, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.05F, -86, -32, 0), k(0.96F, -86, -32, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.05F, -34, -26, 0), k(0.5F, -32, -26, 0), k(0.96F, -34, -26, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.05F, -50, 30, 0), k(0.5F, -48, 30, 0), k(0.96F, -50, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.05F, 36, 0, 0), k(0.96F, 36, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.05F, 20, 0, 0), k(0.5F, 24, 0, 0), k(0.96F, 20, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kılıç selamı (E, 0,5 sn): kılıcı yüzünün önünde dik kaldırır (0,2), bir an tutar, bilekle yana-aşağı silker (0,45).
	 */
	public static final Klip KILIC_SELAMI = Klip.ozel("kilic_selami", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -68, -24, 0), k(0.35F, -70, -24, 0), kd(0.48F, 8, 10, 22), k(0.7F, 4, 6, 16), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, 4, 0, 0), k(0.35F, 4, 0, 0), kd(0.48F, -58, 0, 0), k(0.7F, -50, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 6, 0, 0), k(0.35F, 6, 0, 0), k(0.5F, -4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -6, 0, -8), k(0.5F, 4, 0, -14), k(1, 0, 0, 0)))
			.build());

	/**
	 * Hız atılımı (R, 0,6 sn): öne eğilip çöker, kılıcı geriye-aşağı süpürür, öbür kol öne (0,2-0,45: koşuya kalkış),
	 * sonra doğrulur.
	 */
	public static final Klip HIZ_ATILIMI = Klip.ozel("hiz_atilimi", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 24, 0, 0), k(0.45F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -2.5F, 0), p(0.45F, 0, -2.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 56, 0, 18), k(0.45F, 58, 0, 18), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -84, 0, 0), k(0.45F, -84, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -64, 0, -6), k(0.45F, -60, 0, -6), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -22, 0, 0), k(0.45F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -34, 0, 0), k(0.45F, -32, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 26, 0, 0), k(0.45F, 24, 0, 0), k(1, 0, 0, 0)))
			.build());
}
