package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.dizlik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.GeceAvcisi;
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
 * Gece Avcısı: gece avına çıkan çevik nişancı; arkaya kıvrılan sivri mor kapüşon, gözleri örten kızıl ışıklı vizör, ensede
 * yükselen dik gümüş yaka, yere yakın inen yırtmaçlı mor pelerin, gümüş kol koruyucuları; elde küçük gümüş arbalet. Doku ve
 * arbalet {@code araclar/model/gece_avcisi.py} (128x64 giysi, 64x64 arbalet), skin {@code araclar/skin/gece_avcisi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: önü açık kapüşon ve iki boğumlu, arkaya kıvrılan sivri ucu; yüzü kesen vizör (kızıl mercek); dik
 *       gümüş yaka (ensede, başın arkasında yükselir); gümüş tokalı kemer, arka kalçada cıvata kesesi ve uçları; uzun pelerin (alt ortası
 *       yırtmaçlı, yürürken açılır); önkolda yüzgeçli gümüş koruyucu; gümüş dizlik, çizme kıvrımı. 20 blokta: sivri
 *       kapüşon + yaka + uzun pelerin.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#YAN_TEK_EL}: arbalet kalçada, ucu öne-aşağı.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #NISAN_ATISI} / {@link #KALCA_ATISI}; Q {@link #TAKLA_TOPLANMA}
 *       (takla dönüşü ayrı: bacak ve kollar toplanır); W pasif (klipsiz); E {@link #AGIR_ATIS} (iki elle nişan, 0,25'te ağır
 *       geri tepme); R {@link #GECE_CAGRISI} (kollar açılır, baş göğe); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(GeceAvcisi.class)
public final class GeceAvcisiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.YAN_TEK_EL);
		m.silah("gece_avcisi");
		m.duzVurus(NISAN_ATISI).sirayla(KALCA_ATISI).onizleme(0.14F, 0.24F, 0.45F);
		m.yuva(0, TAKLA_TOPLANMA).onizleme(0.15F, 0.5F, 0.85F);
		m.yuva(2, AGIR_ATIS).onizleme(0.18F, 0.27F, 0.5F);
		m.yuva(3, GECE_CAGRISI).onizleme(0.2F, 0.45F, 0.7F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi gece_avcisi.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kapüşon (önü ve altı açık; ön kenar gümüş) + yüzü kesen vizör (yanları kapüşonun 0,5 dışında: yüzler çakışmasın)
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.5F, -4.5F, 9, 8, 9)
				.texOffs(36, 8).addBox(-5, -5.5F, -4.9F, 10, 2, 1), PartPose.ZERO);
		// sivri uç: tepeden arkaya kıvrılan iki boğum
		PartDefinition uc = kafa.addOrReplaceChild("kapus_ucu", CubeListBuilder.create().texOffs(36, 0).addBox(-2.5F, -3, -2.5F, 5, 3, 5),
				PartPose.offsetAndRotation(0, -8.3F, 1.2F, -0.55F, 0, 0));
		uc.addOrReplaceChild("kapus_ucu2", CubeListBuilder.create().texOffs(56, 0).addBox(-1.5F, -4, -1.5F, 3, 4, 3),
				PartPose.offsetAndRotation(0, -2.6F, 0.4F, -0.7F, 0, 0))
				.addOrReplaceChild("kapus_ucu3", CubeListBuilder.create().texOffs(68, 9).addBox(-0.5F, -3, -0.5F, 1, 3, 1),
				PartPose.offsetAndRotation(0, -3.6F, 0.2F, -0.6F, 0, 0));
		// Gövde: dik gümüş yaka (ense + iki yan), kemer, arka kalçada cıvata kesesi, uzun yırtmaçlı pelerin
		CubeListBuilder govdeKutu = kemer(CubeListBuilder.create()
				.texOffs(0, 17).addBox(-5.5F, -5, 4.2F, 11, 6, 1), 0, 27, true)
				.texOffs(38, 17).addBox(-4, 7, 2.2F, 3, 4, 2);
		PartDefinition govde = kok.addOrReplaceChild("govde", govdeKutu, PartPose.ZERO);
		for (int i = 0; i < 3; i++) {
			govde.addOrReplaceChild("civata" + i, CubeListBuilder.create().texOffs(48, 17).addBox(-0.5F, -2, -0.5F, 1, 2, 1),
					PartPose.offsetAndRotation(-3.4F + i, 7.2F, 3.2F, 0.15F * (i - 1), 0, 0.2F * (1 - i)));
		}
		pelerin(govde, 0, 34, 10, 17);
		// Kollar: yüzgeçli gümüş koruyucu; bacaklar: dizlik, çizme kıvrımı
		for (boolean sol : new boolean[] {false, true}) {
			CubeListBuilder kol = ayna(CubeListBuilder.create(), sol, 68, 0, -3.5F, 5, -2.5F, 5, 4, 5);
			ayna(kol, sol, 88, 0, -4.5F, 5.5F, -1, 1, 3, 2);
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kol, PartPose.ZERO);
			CubeListBuilder bacak = dizlik(CubeListBuilder.create(), sol, 94, 0);
			ayna(bacak, sol, 72, 9, -2.5F, 7, -2.5F, 5, 1, 5);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacak, PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler gece_avcisi.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -----------------------

	/** Nişan atışı (düz vuruş): arbaleti göz hizasına kaldırır (kol öne yatay, namlu kolun uzantısı), 0,24'te geri teper. */
	public static final Klip NISAN_ATISI = Klip.ozel("nisan_atisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -74, -4, 0), kd(0.22F, -74, -4, 0), k(0.3F, -90, -4, 0), k(0.5F, -74, -4, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, -88, 0, 0), k(0.6F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, 10, 0, -8), k(0.6F, 10, 0, -8), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, 0, -12, 0), k(0.6F, 0, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.14F, 4, 10, 0), k(0.6F, 4, 10, 0), k(1, 0, 0, 0)))
			.build());

	/** Kalçadan atış (düz vuruş, ikinci): yan dönüp çömelir, arbaleti kalçadan çabucak kaldırır, 0,22'de geri teper. */
	public static final Klip KALCA_ATISI = Klip.ozel("kalca_atisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -50, 6, 0), kd(0.22F, -54, 6, 0), k(0.3F, -66, 6, 0), k(0.5F, -50, 6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, -58, 0, 0), k(0.5F, -58, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, 26, 0, -22), k(0.5F, 26, 0, -22), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, 8, 28, 0), k(0.55F, 8, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.14F, 0, -1, 0), p(0.55F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.14F, 0, -24, 0), k(0.55F, 0, -24, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.14F, -24, 0, 6), k(0.55F, -24, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.14F, 20, 0, -4), k(0.55F, 20, 0, -4), k(1, 0, 0, 0)))
			.build());

	/** Takla toplanması (Q, takla süresi 0,45 sn): dizler göğse, kollar içe; takla dönüşü ayrıca bütün modeli çevirir. */
	public static final Klip TAKLA_TOPLANMA = Klip.ozel("takla_toplanma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -100, 0, 0), k(0.8F, -100, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -100, 0, 0), k(0.8F, -100, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -60, -30, 0), k(0.8F, -60, -30, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -70, 34, 0), k(0.8F, -70, 34, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 30, 0, 0), k(0.8F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, 4, -2), p(0.8F, 0, 4, -2), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 24, 0, 0), k(0.8F, 24, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Ağır atış (E): iki elle (sol el arbaletin altında) nişan, öne eğik; 0,25'te ağır geri tepme kolları yukarı atar, bir adım
	 * geri; toparlanma.
	 */
	public static final Klip AGIR_ATIS = Klip.ozel("agir_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -72, -8, 0), kd(0.25F, -72, -8, 0), k(0.33F, -104, -8, 0), k(0.55F, -80, -8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.18F, -88, 0, 0), kd(0.25F, -88, 0, 0), k(0.33F, -70, 0, 0), k(0.55F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -84, 30, 0), kd(0.25F, -84, 30, 0), k(0.33F, -114, 30, 0), k(0.55F, -86, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 8, 6, 0), kd(0.25F, 8, 6, 0), k(0.36F, -12, 6, 0), k(0.6F, 0, 4, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.25F, 0, 0, 0), p(0.38F, 0, 0, 2), p(0.6F, 0, 0, 2), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 4, -6, 0), k(0.33F, -10, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.36F, 18, 0, 0), k(0.6F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.18F, -18, 0, 0), k(0.6F, -14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Gece çağrısı (R): kollar iki yana açılır (arbalet yana), göğüs öne, baş göğe kalkar; pelerin rüzgârla dalgalanır gibi. */
	public static final Klip GECE_CAGRISI = Klip.ozel("gece_cagrisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -10, 0, 86), k(0.7F, -14, 0, 92), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, -80, 0, 0), k(0.7F, -80, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -10, 0, -86), k(0.7F, -14, 0, -92), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -30, 0, 0), k(0.7F, -34, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -6, 0, 0), k(0.7F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, 1, 0), p(0.7F, 0, 1.5F, 0), p(1, 0, 0, 0)))
			.build());
}
