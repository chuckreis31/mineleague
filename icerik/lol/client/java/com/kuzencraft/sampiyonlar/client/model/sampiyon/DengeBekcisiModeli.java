package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.DengeBekcisi;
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
 * Denge Bekçisi: dağ manastırının sessiz bekçisi; alt yüzü lacivert bez maskeli, gözleri açık, tepede topuz, mavi alın bandı,
 * göğüste çapraz kuşak, gri çelik omuzluk, elde ruh mavisi oluklu geniş düz kılıç. Süzülen ruh kılıcı ayrı görsel efekttir
 * ({@code DengeBekcisi.STIL_DB_KILIC}); modele dokunmaz. Doku ve kılıç {@code araclar/model/denge_bekcisi.py} (128x64 ek
 * parça, 64x64 kılıç), skin {@code araclar/skin/denge_bekcisi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: burun altından enseye saran bez maske + çeneden sarkan bez, mavi alın bandı, topuz ve içinden
 *       geçen gümüş saç çubuğu; gümüş tokalı kemer, sol omuzdan sağ kalçaya çapraz kuşak (önde ve arkada), lacivert önlük ({@code etek})
 *       ve arkada uzun lacivert etek ({@code pelerin}: yürürken açılır); tek lamlı kanatlı gri omuzluk, gri bileklik, uyluk
 *       plakası, dizlik.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#YAN_TEK_EL}: kılıç yanda, ucu öne-aşağı.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla kılıç savurma / {@link #YUKSELEN_KESIS} / saplama; Q {@link #EL_CEKME} (açık avuç
 *       ileri uzanır, sonra göğse çekilir: uzaktaki kılıcı geri çağırma); W {@link #DIK_SIPER} (kılıç yüzün önünde dik, öbür
 *       el bıçağa yaslı); E {@link #OMUZ_ATILISI} (omuz önde eğik atılma); R {@link #KANAL_DURUSU} (kılıç ucu yerde, iki el
 *       topuzda, baş eğik; kanal süresince); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(DengeBekcisi.class)
public final class DengeBekcisiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.YAN_TEK_EL);
		m.silah("denge_bekcisi");
		m.duzVurus(Klipler.KILIC_SAVURMA).sirayla(YUKSELEN_KESIS, Klipler.SAPLAMA);
		m.yuva(0, EL_CEKME).onizleme(0.2F, 0.45F, 0.65F);
		m.yuva(1, DIK_SIPER).onizleme(0.2F, 0.5F, 0.8F);
		m.yuva(2, OMUZ_ATILISI).onizleme(0.15F, 0.45F, 0.8F);
		m.yuva(3, KANAL_DURUSU).toplam("kanal").onizleme(0.1F, 0.5F, 0.9F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi denge_bekcisi.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -3, -4.5F, 9, 3, 9)            // maske (burun altından enseye)
				.texOffs(36, 0).addBox(-3, -0.4F, -4.7F, 6, 2, 1)              // çeneden sarkan bez
				.texOffs(36, 4).addBox(-4.5F, -6.9F, -4.5F, 9, 1, 9)           // alın bandı
				.texOffs(72, 0).addBox(-1.5F, -10.6F, -0.5F, 3, 3, 3)          // topuz
				.texOffs(84, 0).addBox(-3.5F, -9.6F, 0.5F, 7, 1, 1), PartPose.ZERO); // topuzdan geçen saç çubuğu
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 0, 14, true), PartPose.ZERO);
		govde.addOrReplaceChild("kusak", CubeListBuilder.create().texOffs(36, 14).addBox(-1, -6.5F, -0.5F, 2, 13, 1),
				PartPose.offsetAndRotation(0, 5.6F, -2.5F, 0, 0, -0.58F));
		govde.addOrReplaceChild("kusak_arka", CubeListBuilder.create().texOffs(36, 14).addBox(-1, -6.5F, -0.5F, 2, 13, 1),
				PartPose.offsetAndRotation(0, 5.6F, 2.5F, 0, 0, 0.58F));
		pestamal(govde, 42, 14, 6, 9);
		pelerin(govde, 56, 14, 8, 12);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 60, 30), PartPose.ZERO);
			omuzluk(kol, sol, 0, 30, 1, true);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 80, 30), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler denge_bekcisi.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------

	/** Yükselen kesiş (düz vuruş): kılıç sol alttan sağ üste çapraz yükselir (0,32), gövde açılır. */
	public static final Klip YUKSELEN_KESIS = Klip.ozel("yukselen_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, -20, -60, -10), kd(0.32F, -128, 30, 26), k(0.52F, -120, 26, 22), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, -30, 10, -8), k(0.32F, 10, 0, -20), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.16F, -30, 0, 0), k(0.32F, -76, 0, 0), k(0.52F, -70, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, 6, 22, 0), kd(0.34F, -4, -20, 0), k(0.55F, -2, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.34F, -16, 0, 0), k(0.55F, -14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** El çekme (Q, 0,6 sn): sol el açık avuçla ileri uzanır (0,2), sonra yumruk olup göğse çekilir (0,45); kılıç geride. */
	public static final Klip EL_CEKME = Klip.ozel("el_cekme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -96, -8, 0), k(0.3F, -94, -8, 0), kd(0.45F, -58, 44, 0), k(0.75F, -56, 42, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.2F, 0, 0, -2), p(0.3F, 0, 0, -2), p(0.45F, 0, 0, 0.5F), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 6, 0, 16), k(0.75F, 4, 0, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, 20, 0, 0), k(0.75F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 4, -18, 0), k(0.3F, 4, -18, 0), k(0.45F, -4, 10, 0), k(0.75F, -2, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 0, 10, 0), k(0.45F, 0, -6, 0), k(1, 0, 0, 0)))
			.build());

	/** Dik siper (W, 0,8 sn): kılıç yüzün önünde dik, öbür el açık avuçla bıçağa yaslı, ayaklar açık; tutulur. */
	public static final Klip DIK_SIPER = Klip.ozel("dik_siper", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -66, -34, 0), k(0.8F, -64, -34, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -22, 0, 0), k(0.8F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -84, 30, 0), k(0.8F, -82, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 2, 0, 0), k(0.8F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -1, 0), p(0.8F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -6, 0, 12), k(0.8F, -6, 0, 12), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 6, 0, -12), k(0.8F, 6, 0, -12), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 8, 0, 0), k(0.8F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Omuz atılışı (E, 0,75 sn): sol omuz önde, gövde öne eğik ve yana dönük, kollar toplanmış; varışta (0,8) doğrulma. */
	public static final Klip OMUZ_ATILISI = Klip.ozel("omuz_atilisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 20, -34, 0), k(0.75F, 22, -36, 0), k(0.9F, 4, -8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, -1.2F, 0), p(0.75F, 0, -1.2F, 0), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -40, 40, 0), k(0.75F, -42, 40, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, 30, 0, 18), k(0.75F, 32, 0, 18), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, 40, 0, 0), k(0.75F, 40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, -34, 0, 0), k(0.75F, -34, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, 28, 0, 0), k(0.75F, 28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, -16, 30, 0), k(0.75F, -16, 32, 0), k(1, 0, 0, 0)))
			.build());

	/** Kanal duruşu (R, kanal süresince): kılıç ucu önde yerde, iki el topuzda, baş eğik, dizler hafif kırık. */
	public static final Klip KANAL_DURUSU = Klip.ozel("kanal_durusu", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.05F, -48, -26, 0), k(0.5F, -46, -26, 0), k(0.95F, -48, -26, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.05F, -50, 30, 0), k(0.5F, -48, 30, 0), k(0.95F, -50, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.05F, -168, 0, 0), k(0.95F, -168, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.05F, 22, 0, 0), k(0.5F, 26, 0, 0), k(0.95F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.05F, 0, -0.8F, 0), p(0.95F, 0, -0.8F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.05F, -8, 0, 6), k(0.95F, -8, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.05F, 6, 0, -6), k(0.95F, 6, 0, -6), k(1, 0, 0, 0)))
			.build());
}
