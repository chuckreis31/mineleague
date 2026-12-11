package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.YikikKral;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * Viego: soluk tenli, uzun gümüş saçlı yıkık kral; başında kırık üç uçlu kara taç, çıplak göğsünde içinden turkuaz sis
 * sızan üçgen yarık, omuzlarından sarkan yırtık etekli koyu petrol palto, elde iki elli geniş kara kılıç (ortasında
 * parlayan turkuaz damar). Doku ve kılıç {@code araclar/model/yikik_kral.py} (128x64 ek parça, 64x64 kılıç), skin
 * {@code araclar/skin/yikik_kral.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: saç kabuğu + yüzü çerçeveleyen iki uzun perçem + arkada iki boğumlu uzun saç ({@code sac} →
 *       {@code sac_uc}: yürürken savrulur); hafif yana kaymış kırık taç ({@code tac}: bant + üç uç + taş); göğüste
 *       {@code yarik} (nefes gibi atar); açık paltonun ön kenarında ince altın şeritler, kemer + toka, sırtta uzun yırtık {@code pelerin}
 *       (yürürken açılır), bacaklarla birlikte dönen palto etekleri; sol omuzda dikenli omuzluk; bileklikler.</li>
 *   <li><b>Taşıma</b> {@link #TASIMA}: büyük kılıç sağ yanda, ucu arkada yere yakın sürünür (göğüs yarığı açıkta kalır).</li>
 *   <li><b>Klipler</b>: düz vuruş ağır çapraz / dikey; Q {@link Klipler#MIZRAK_ATILIS} (iki elle bele çekip 0,57'de uzun
 *       saplama; süre {@code mcKlipSuresi} ile 0,35 sn gecikmeye oturtuldu); W basılıyken {@link #SIS_TOPLAMA} (döngülü:
 *       kılıç yanda geride, öbür el önde sis toplar; sunucu bırakınca / kesilince durdurur), bırakınca {@code ozel}
 *       {@link #SIS_FIRLATMA} (öne atılıp sol elle fırlatma); E {@link #EL_SAVURMA} (sol elle öne-yana kısa savurma);
 *       R {@link #SICRAYIP_SAPLAMA} (havaya kalkıp 0,59'da kılıcı yere saplama); hortlağı sarma {@code ozel}
 *       {@link #KOLLARI_ACMA} (kollar iki yana açık, göğüs önde, baş geride); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(YikikKral.class)
public final class YikikKralModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), YikikKralModeli::herKare);
		m.insanPozu(TASIMA);
		m.silah("yikik_kral");
		m.duzVurus(Klipler.AGIR_CAPRAZ).sirayla(Klipler.AGIR_DIKEY);
		m.yuva(0, Klipler.MIZRAK_ATILIS).onizleme(0.42F, 0.57F, 0.8F);
		m.yuva(1, SIS_TOPLAMA).toplam("tutmaSure").onizleme(0.02F, 0.17F, 0.5F);
		m.yuva(2, EL_SAVURMA).onizleme(0.16F, 0.36F, 0.6F);
		m.yuva(3, SICRAYIP_SAPLAMA).onizleme(0.3F, 0.42F, 0.6F);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(YikikKral.ANIM_SARMA, KOLLARI_ACMA).onizleme(0.15F, 0.5F, 0.85F);
		m.ozel(YikikKral.ANIM_BIRAK, SIS_FIRLATMA).onizleme(0.1F, 0.28F, 0.55F);
	}

	/**
	 * Kılıcı sürükleme: kol yanda hafif geride ve dışta, kılıç ucu geriye-aşağı (38 piksellik namlunun ucu yere yakın, arkada
	 * sürünür); önden göğüs yarığı ve taç açıkta kalır. Öbür kol yarım salınır.
	 */
	public static final TasimaPozu TASIMA = new TasimaPozu("kilic_surukleme", 8, 0, 10, -156, 0, 0, null);

	/** Ek parçalar (doku yerleşimi yikik_kral.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Saç kabuğu ve yüzü çerçeveleyen iki uzun perçem (çene altına iner)
		CubeListBuilder kafaKutu = CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 1, 9);
		ayna(kafaKutu, false, 36, 0, -5, -7.6F, -4.6F, 1, 9, 3);
		ayna(kafaKutu, true, 44, 0, -5, -7.6F, -4.6F, 1, 9, 3);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		// Arkada omuz altına inen saç: iki boğum (herKare savurur)
		PartDefinition sac = kafa.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(0, 13).addBox(-4.5F, 0, -1, 9, 10, 2),
				PartPose.offsetAndRotation(0, -8, 4.3F, SAC_EGIM, 0, 0));
		sac.addOrReplaceChild("sac_uc", CubeListBuilder.create().texOffs(22, 13).addBox(-4, 0, -0.5F, 8, 8, 1),
				PartPose.offsetAndRotation(0, 9.6F, 0.2F, SAC_UC_EGIM, 0, 0));
		// Kırık taç: saçın üstünde hafif yana ve arkaya kaymış bant; önde ortada uzun, sağda orta, solda kırık kısa uç; taş
		kafa.addOrReplaceChild("tac", CubeListBuilder.create()
				.texOffs(52, 0).addBox(-3.5F, -1, -3.5F, 7, 1, 7)
				.texOffs(80, 0).addBox(-0.5F, -5, -3.5F, 1, 4, 1)
				.texOffs(84, 0).addBox(-3.5F, -4, -3.5F, 1, 3, 1)
				.texOffs(88, 0).addBox(2.5F, -3, -3.5F, 1, 2, 1)
				.texOffs(100, 0).addBox(-0.5F, -0.9F, -3.9F, 1, 1, 1),
				PartPose.offsetAndRotation(0, -8.6F, 0, -0.07F, 0, 0.08F));
		// Gövde: açık paltonun ön kenarları (çıplak göğsün iki yanında ince altın şerit), kemer + toka
		CubeListBuilder govdeKutu = kemer(CubeListBuilder.create(), 46, 13, true);
		ayna(govdeKutu, false, 40, 13, -4.3F, -0.2F, -2.6F, 1, 8, 1);
		ayna(govdeKutu, true, 40, 13, -4.3F, -0.2F, -2.6F, 1, 8, 1);
		PartDefinition govde = kok.addOrReplaceChild("govde", govdeKutu, PartPose.ZERO);
		// Göğüs yarığı: merkezinden ölçeklenir (herKare: nabız)
		govde.addOrReplaceChild("yarik", CubeListBuilder.create().texOffs(92, 0).addBox(-1.5F, -2, -0.5F, 3, 4, 1),
				PartPose.offset(0, 3.6F, -1.95F));
		pelerin(govde, 0, 26, 10, 18);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 82, 13), PartPose.ZERO);
			if (sol) {
				// Yalnız sol omuzda (kılıç sağ omuzda taşınır): kara metal kubbe + bir lam, üstünde taçla aynı biçimde diken
				PartDefinition omuz = omuzluk(kol, true, 36, 26, 1, false);
				omuz.addOrReplaceChild("omuz_diken", CubeListBuilder.create().texOffs(84, 0).addBox(-0.5F, -3, -0.5F, 1, 3, 1),
						PartPose.offsetAndRotation(3.2F, -3.3F, 0, 0, 0, 0.45F));
			}
			// Palto eteği: bacağın dış yarısını saran, dize inen panel (bacakla döner; ön iç kenarı yakanın devamı)
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", ayna(CubeListBuilder.create(), sol, 22, 26, -2.5F, 0, -2.5F, 2, 9, 5), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	private static final float SAC_EGIM = 0.06F, SAC_UC_EGIM = 0.05F;

	/** Ortak parçalar (pelerin, omuzluk) + saç (yürürken savrulur) + göğüs yarığının nabzı. */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		IsikBuyucusuModeli.sacSavur(kok.getChild("kafa"), s);
		ModelPart yarik = kok.getChild("govde").getChild("yarik");
		float nabiz = 1 + 0.1F * Mth.sin(s.ageInTicks * 0.12F);
		yarik.xScale = yarik.yScale = nabiz;
	}

	// --- Kendi klipleri (süreler yikik_kral.json → mcKlipSuresi) -----------------------------------------------------------
	// Kol açıları vanilya eşya tutma tabanına (sağ kol −18°) eklenir; kılıcın ileri yataydan yükselişi ≈ 18 − kolX + silahX
	// (−90 = uç yere, ±180 = uç geriye); kok öne eğilince (x+) o kadar daha aşağı döner.

	/**
	 * Sis toplama (W basılıyken, döngülü; bir tur 1 sn, toplam {@code tutmaSure}): sağ omuz geride, kılıç yanda ucu geriye-aşağı
	 * (yerde sürünür gibi), sol el göğüs önünde avuç yukarı (sis orada toplanır), dizler kırık; el ve gövde nefesle oynar.
	 */
	public static final Klip SIS_TOPLAMA = Klip.ozel("sis_toplama", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation("sag_kol", don(k(0, 26, 0, 14), k(0.5F, 29, 0, 15), k(1, 26, 0, 14)))
			.addAnimation(Klip.SILAH, don(k(0, -157, 0, 0), k(0.5F, -155, 0, 0), k(1, -157, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -62, 24, 0), k(0.5F, -72, 28, 0), k(1, -62, 24, 0)))
			.addAnimation(Klip.KOK, don(k(0, 8, -14, 0), k(0.5F, 10, -14, 0), k(1, 8, -14, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, -1, 0), p(0.5F, 0, -1.4F, 0), p(1, 0, -1, 0)))
			.addAnimation("sag_bacak", don(k(0, 16, 0, 4), k(1, 16, 0, 4)))
			.addAnimation("sol_bacak", don(k(0, -16, 0, -4), k(1, -16, 0, -4)))
			.addAnimation("kafa", don(k(0, -4, 12, 0), k(1, -4, 12, 0)))
			.build());

	/**
	 * Sis fırlatma (W bırakılınca, 0,5 sn): sol el geri çekilir (0,1), gövde öne atılırken sol kol dümdüz ileri fırlatır
	 * (0,28), kılıç arkada sürüklenir, sol bacak önde; toparlanma.
	 */
	public static final Klip SIS_FIRLATMA = Klip.ozel("sis_firlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -40, 30, 0), kd(0.28F, -96, -6, -6), k(0.55F, -88, -6, -6), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.1F, 0, 0, 1.5F), pd(0.28F, 0, 0, -2.5F), p(0.55F, 0, 0, -2), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, 20, 0, 12), k(0.28F, 44, 0, 18), k(0.55F, 38, 0, 16), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.1F, -120, 0, 0), k(0.28F, -150, 0, 0), k(0.55F, -146, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, 4, -16, 0), kd(0.28F, 18, 12, 0), k(0.55F, 14, 8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.1F, 0, -1, 0), pd(0.28F, 0, -1.5F, -2), p(0.55F, 0, -1.2F, -1.5F), p(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.1F, 8, 0, 0), kd(0.28F, -38, 0, 0), k(0.55F, -32, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.1F, -8, 0, 0), kd(0.28F, 26, 0, 0), k(0.55F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 0, 12, 0), k(0.28F, -12, -8, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * El savurma (E, 0,4 sn): sol el göğsün önünden (0,16) öne ve dışa savrulur (0,36: hayaleti salar), gövde sağdan sola
	 * döner; kılıçlı kol hafif geride, kılıcın ucu öne-aşağı iner.
	 */
	public static final Klip EL_SAVURMA = Klip.ozel("el_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, -58, 52, 0), kd(0.36F, -86, -20, -14), k(0.6F, -74, -26, -18), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, 6, 0, 6), k(0.36F, 14, 0, 10), k(0.6F, 12, 0, 8), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.16F, -54, 0, 0), k(0.36F, -72, 0, 0), k(0.6F, -68, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, 2, -12, 0), kd(0.36F, 6, 12, 0), k(0.6F, 4, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.16F, 0, 10, 0), k(0.36F, -4, -8, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Sıçrayıp saplama (R, 0,85 sn; saplama 0,59 = 0,5 sn): çöker (0,12), havaya kalkarken kılıcı iki elle başın üstüne
	 * kaldırır (0,42), 0,6'da yere inip kılıcı ucu aşağı önüne saplar (sağ diz önde, gövde kılıcın üstüne eğik); toparlanma.
	 */
	public static final Klip SICRAYIP_SAPLAMA = Klip.ozel("sicrayip_saplama", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, -1.5F, 0), p(0.42F, 0, 7, 0), pd(0.6F, 0, -3, -1), p(0.82F, 0, -2.6F, -1), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 8, 0, 0), k(0.42F, -12, 0, 0), kd(0.6F, 20, 0, 0), k(0.82F, 16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -30, -10, 0), k(0.42F, -160, -14, 4), kd(0.6F, -38, -26, 0), k(0.82F, -36, -24, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -30, 10, 0), k(0.42F, -178, 16, -4), kd(0.6F, -56, 32, 0), k(0.82F, -54, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -20, 0, 0), k(0.42F, -88, 0, 0), kd(0.6F, -126, 0, 0), k(0.82F, -126, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.42F, -24, 0, 0), k(0.6F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, -12, 0, 0), k(0.42F, 24, 0, 0), kd(0.6F, -46, 0, 0), k(0.82F, -44, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, 12, 0, 0), k(0.42F, 40, 0, 0), kd(0.6F, 40, 0, 0), k(0.82F, 38, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Kolları açma (hortlağı sararken, 1 sn; yerinde): kollar iki yana açılır (kılıç kolun uzantısı, ucu yana-aşağı, yassı yüzü öne dönük), göğüs
	 * öne çıkar, baş geriye düşer, gövde yerden hafifçe yükselir; ortada en açık, sonda toparlanır (sunucu bitince keser).
	 */
	public static final Klip KOLLARI_ACMA = Klip.ozel("kollari_acma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 24, 0, 64), k(0.5F, 28, 0, 72), k(0.85F, 24, 0, 64), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 6, 0, -66), k(0.5F, 10, 0, -74), k(0.85F, 6, 0, -66), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -84, 90, 0), k(0.85F, -84, 90, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -10, 0, 0), k(0.5F, -13, 0, 0), k(0.85F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, 1.5F, 0), p(0.5F, 0, 2.5F, 0), p(0.85F, 0, 1.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -22, 0, 0), k(0.5F, -28, 0, 0), k(0.85F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, 8, 0, 4), k(0.85F, 8, 0, 4), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, 14, 0, -4), k(0.85F, 14, 0, -4), k(1, 0, 0, 0)))
			.build());
}
