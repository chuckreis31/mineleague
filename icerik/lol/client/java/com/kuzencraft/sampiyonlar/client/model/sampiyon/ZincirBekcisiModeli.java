package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.ZincirBekcisi;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.YaratikParcalari;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * Zincir Bekçisi: kapüşonlu ruh gardiyanı. İnsan türü (oyuncu modeli + ek parça), sağ elde asılı yeşil fener (silah,
 * {@code araclar/model/zincir_bekcisi.py}: 128x64 ek parça, 64x64 fener), skin {@code araclar/skin/zincir_bekcisi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: önü açık derin kapüşon (ensede sivri uç, alında gözleri gölgeleyen saçak), göğüste çapraz iki
 *       zincir, kemik tokalı kemer, sol kalçada zincir makarası ve ondan sarkan kancalı zincir (yürürken sallanır), yırtık
 *       ön etek ve uzun yırtık cüppe (pelerin), iki lamlı kara demir omuzluk (yeşil ışıklı yarık, iki diken), geniş cüppe
 *       yenleri, çizme ağzı.</li>
 *   <li><b>Taşıma</b> {@link #FENER}: sağ kol hafif önde, fener yumruğun altında dik asılı (tutuş ters: fener kolun
 *       doğrultusunda, kol öne kalkınca fener de öne savrulur).</li>
 *   <li><b>Klipler</b> (süreler {@code zincir_bekcisi.json → mcKlipSuresi}): düz vuruş sırayla sol elle zincir süpürme /
 *       sol elle baş üstünden zincir atma; Q {@link #KANCA_ATMA} (kancayı baş üstünde döndürüp 0,35'te fırlatma); W
 *       {@link #FENER_ATMA} (feneri alttan öne savurma); E {@link #ZINCIR_CEKME} (önden arkaya sert çekiş, gövde burulur);
 *       R iki kolla yere vurma (kitaplık); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(ZincirBekcisi.class)
public final class ZincirBekcisiModeli extends ModelTanimi {
	/** Fener taşıyışı: kol hafif önde ve yanda, fener (ters tutuş: kolun doğrultusunda) yere dik asılı. */
	public static final TasimaPozu FENER = new TasimaPozu("fener", -14, 0, 8, 14, 0, 0, null);

	@Override
	public void kur(ModelKurucu k) {
		k.ek(tanim(), ZincirBekcisiModeli::herKare);
		k.insanPozu(FENER);
		k.silah("zincir_bekcisi");
		k.duzVurus(SOL_SUPURME).sirayla(SOL_ATIS);
		k.yuva(0, KANCA_ATMA).onizleme(0.15F, 0.35F, 0.6F);
		k.yuva(1, FENER_ATMA).onizleme(0.2F, 0.4F, 0.7F);
		k.yuva(2, ZINCIR_CEKME).onizleme(0.15F, 0.35F, 0.6F);
		k.yuva(3, Klipler.YERE_VURMA).onizleme(0.25F, 0.42F, 0.7F);
		k.geriCagirma(Klipler.DIZ_COKME);
	}

	private static final YaratikParcalari.Diken DIKEN = new YaratikParcalari.Diken(60, 36, 2, 3, 68, 36, 1, 3, -3 + 0.2F);

	/** Ek parçalar (doku yerleşimi zincir_bekcisi.py → YER ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		// --- Kafa: önü açık kapüşon (ön yüz yalnız çerçeve), ensede sivri uç, alında saçak ---------------------------------
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 9, 9, new CubeDeformation(0.1F))
				.texOffs(52, 0).addBox(-4.5F, -9, -6, 9, 1, 2), PartPose.ZERO);
		kafa.addOrReplaceChild("kapusun_ucu", CubeListBuilder.create().texOffs(36, 0).addBox(-2, -2, 0, 4, 4, 4),
				PartPose.offsetAndRotation(0, -7, 3.4F, -0.35F, 0, 0));

		// --- Gövde: çapraz zincirler, kemer, kalçada makara + kancalı zincir, ön etek, cüppe -------------------------------
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create(), 6, 18, true), PartPose.ZERO);
		govde.addOrReplaceChild("zincir_sag", CubeListBuilder.create().texOffs(0, 18).addBox(-1, -7, -0.5F, 2, 14, 1),
				PartPose.offsetAndRotation(0, 4.6F, -2.6F, 0, 0, -0.55F));
		govde.addOrReplaceChild("zincir_sol", CubeListBuilder.create().texOffs(0, 18).mirror().addBox(-1, -7, -0.5F, 2, 14, 1),
				PartPose.offsetAndRotation(0, 4.6F, -3.1F, 0, 0, 0.55F));
		pestamal(govde, 42, 18, 7, 11);
		pelerin(govde, 58, 18, 10, 16);
		govde.addOrReplaceChild("makara", CubeListBuilder.create().texOffs(80, 18).addBox(-2, -2, -0.5F, 4, 4, 1),
				PartPose.offsetAndRotation(4.9F, 10.6F, -0.6F, 0, Mth.HALF_PI, 0));
		PartDefinition sarkan = govde.addOrReplaceChild("sarkan_zincir", CubeListBuilder.create().texOffs(90, 18).addBox(-0.5F, 0, -0.5F, 1, 7, 1),
				PartPose.offsetAndRotation(5.1F, 12, -0.6F, 0, 0, -0.08F));
		PartDefinition kanca = sarkan.addOrReplaceChild("kanca", CubeListBuilder.create().texOffs(94, 18).addBox(-0.5F, 0, -1, 1, 4, 2),
				PartPose.offset(0, 6.6F, 0));
		kanca.addOrReplaceChild("kanca_agzi", CubeListBuilder.create().texOffs(100, 18).addBox(-0.5F, -2, -3, 1, 2, 3),
				PartPose.offsetAndRotation(0, 4, 0, -0.35F, 0, 0));

		// --- Kollar ve bacaklar --------------------------------------------------------------------------------------------
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(CubeListBuilder.create(), sol, 40, 36, -3.5F, 5.5F, -2.5F, 5, 4, 5), PartPose.ZERO);   // cüppe yeni
			PartDefinition omuz = omuzluk(kol, sol, 0, 36, 2, true);
			InsanParcalari.diken(omuz, "diken", sol, DIKEN, -3.2F, -3.3F, -1.2F, -0.15F, -0.35F);
			InsanParcalari.diken(omuz, "diken2", sol, DIKEN, -3.4F, -3.3F, 1.6F, 0.2F, -0.45F);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", ayna(CubeListBuilder.create(), sol, 72, 36, -2.5F, 8, -2.5F, 5, 2, 5),
					PartPose.ZERO);                                                                               // çizme ağzı
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Her kare: ortak parçalar (cüppe, ön etek, omuzluk) + kancalı zincir adımla sallanır, kanca gecikmeli savrulur. */
	private static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		YildizSifacisiModeli.sinirla(kok.getChild("govde"), 0.5F);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float t = s.ageInTicks;
		ModelPart govde = kok.getChild("govde");
		ModelPart sarkan = govde.getChild("sarkan_zincir");
		sarkan.xRot = Mth.sin(adim) * 0.45F * yuru + Mth.sin(t * 0.08F) * 0.05F - govde.xRot;
		sarkan.zRot = -0.08F - Mth.abs(Mth.sin(adim)) * 0.12F * yuru;
		sarkan.getChild("kanca").xRot = Mth.sin(adim - 0.9F) * 0.35F * yuru + Mth.sin(t * 0.08F - 0.7F) * 0.08F;
	}

	// --- Kendi klipleri (çizelge 0..1; süre veriden) ---------------------------------------------------------------------

	/** Sol elle zincir süpürme (düz vuruş): sol kol göğsün önünden (0,18) dışa doğru savrulur (vuruş 0,34), gövde burulur. */
	public static final Klip SOL_SUPURME = Klip.ozel("sol_supurme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -84, 44, 0), kd(0.34F, -74, -26, -34), k(0.55F, -50, -18, -24), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 0, -18, 0), kd(0.36F, 4, 20, 0), k(0.6F, 2, 14, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.34F, 6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol elle baş üstünden atış (düz vuruş): sol eli omuz üstüne çekip zinciri öne savurur (vuruş ~0,38). */
	public static final Klip SOL_ATIS = Klip.ozel("sol_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -155, -20, -16), kd(0.38F, -80, 16, 0), k(0.6F, -64, 12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -5, 14, 0), k(0.4F, 8, -14, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kanca atma (Q): sol el kancayı baş üstünde iki kez döndürür (0-0,3), 0,35'te öne fırlatır, kol uzanmış kalır (kanca
	 * yolda), toparlanır. Fener sağda sabit.
	 */
	public static final Klip KANCA_ATMA = Klip.ozel("kanca_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -150, 20, -30), k(0.15F, -172, -10, -12), k(0.22F, -150, -30, -30),
					k(0.29F, -165, 10, -20), kd(0.36F, -84, 12, 0), k(0.7F, -80, 10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -4, 18, 0), kd(0.38F, 9, -16, 0), k(0.7F, 6, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -8, 0, 0), k(0.38F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.38F, -18, 0, 0), k(0.7F, -14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.38F, 12, 0, 0), k(0.7F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Fener atma (W): sağ kol feneri geriye kurup (0,2) alttan öne savurur (0,4), fener öne uzanır, toparlanır. */
	public static final Klip FENER_ATMA = Klip.ozel("fener_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 40, 0, 12), kd(0.4F, -88, -10, 0), k(0.7F, -80, -8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -20, 0, 0), k(0.4F, 30, 0, 0), k(0.7F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -4, -12, 0), kd(0.42F, 8, 10, 0), k(0.7F, 5, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, -20), k(0.42F, 10, 0, -10), k(1, 0, 0, 0)))
			.build());

	/**
	 * Zincir çekme (E): iki el önde zinciri yakalar (0,15), 0,35'te sağ omuz üstünden arkaya sert çeker, gövde burulup geriye
	 * yaslanır.
	 */
	public static final Klip ZINCIR_CEKME = Klip.ozel("zincir_cekme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -88, 26, 0), kd(0.35F, 30, -10, -26), k(0.6F, 22, -6, -20), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -60, -20, 0), kd(0.35F, 26, 0, 20), k(0.6F, 20, 0, 16), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 8, 16, 0), kd(0.37F, -10, -26, 0), k(0.6F, -7, -20, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, -1), p(0.37F, 0, 0, 1.2F), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 8, 0, 0), k(0.37F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.37F, 16, 0, 0), k(0.6F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.37F, -12, 0, 0), k(0.6F, -10, 0, 0), k(1, 0, 0, 0)))
			.build());
}
