package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KucukCekic;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.MinikIskelet;
import com.kuzencraft.sampiyonlar.client.model.MinikModel;
import com.kuzencraft.sampiyonlar.client.model.NesneParcalari;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * Küçük Çekiç (minik): inatçı küçük demirci kız. Ortak minik iskelet + sarı saç (kakül, kabarık kabuk), altın taç bandı ve
 * önünde küçük taç, iki yanda bele inen uzun sarı örgüler (mavi kurdeleli), gümüş göğüslük, mavi kısa etek ve kemer, sırtta
 * altın kenarlı yuvarlak gümüş kalkan; elde boyundan uzun savaş çekici (modelin parçası; duruşta yanında dik, başı kafasının
 * üstünde). Doku {@code araclar/model/kucuk_cekic.py} (2 kat çözünürlük).
 * <p>Klipler (süreleri {@code lol/sampiyonlar/kucuk_cekic.json → mcKlipSuresi}; düz vuruşta süre saldırı aralığından):
 * <ul>
 *   <li>{@link Klipler#MINIK_AGIR_INDIRME} / {@link Klipler#MINIK_AGIR_CAPRAZ} düz vuruş sırası: çekici iki elle başın üstünden indirir (%26).</li>
 *   <li>{@link #CEKIC_SOKU} Q: sıçrayıp çekici önüne yere çakar; vuruş %33 = yeteneğin gecikmesi (0,33 sn).</li>
 *   <li>{@link #DURUS} W: çekici yere vurup göğsünü kabartır, yeteneğin süresi boyunca öne eğik koşar (çekiç omzunda).</li>
 *   <li>{@link #HUCUM} E: çekici koçbaşı gibi öne uzatıp eğilerek atılır.</li>
 *   <li>{@link #YUKLEME} R (kanal, döngülü): çömelip çekici arkaya-aşağı kurar, titrer; bırakınca {@link #HUKUM_VURUSU}
 *       (sunucu {@code OZEL + 0}): aşağıdan yukarı savurur (%15). Kanal boşa giderse sunucu klibi keser.</li>
 *   <li>{@link #KALKAN_FIRLATMA} pasif (sunucu {@code OZEL + 1}): boş eliyle sırtındaki kalkanı alıp fırlatır (%34); kalkan
 *       sırttan kalkar.</li>
 *   <li>{@link #OTURUS} geri çağırma (döngülü): bağdaş kurup çekici omzuna yaslar, gözleri kapalı sallanır.</li>
 * </ul>
 * Sürekli hareket ({@link Govde}): örgüler sarkar (kafa eğilince yerçekimine göre), yürürken sallanır; etek adımla açılır.
 * Biçim değiştiren yetenek: pasifte kalkan yerdeyken (fırlatılıştan geri alınana dek) sırttaki gizli: sunucu görünüş bayrağı
 * {@link KucukCekic#BAYRAK_KALKAN} ({@code champion/ModelBayraklari}) + {@code k.gizle("kalkan", ...)}.
 */
@ModelSahibi(KucukCekic.class)
public final class KucukCekicModeli extends ModelTanimi {
	/** Konum ofsetleri minikte {@link MinikIskelet#KONUM_OLCEGI} ile küçülür: piksel yazmak için bu çarpanla yaz. */
	private static final float PX = 1 / MinikIskelet.KONUM_OLCEGI;
	/** Sunucudaki özel tetikleyiciler ({@code KucukCekic.ANIM_*}). */
	public static final int OZEL_HUKUM = 0, OZEL_KALKAN = 1;
	/** Çekicin eldeki taban duruşu (radyan): kolun öne açısını (TUTAN_ACI) geri alır ki çekiç dik dursun, başı dışa yatık. */
	private static final float CEKIC_X = 0.25F, CEKIC_Z = -0.28F;

	@Override
	public void kur(ModelKurucu k) {
		k.minik(ag(), Govde::new).boy(1.45F).birinciSahisKolu(birinciSahisKolu());
		k.gizle("kalkan", KucukCekic.BAYRAK_KALKAN); // pasif: kalkan yerdeyken sırttaki gizli
		k.duzVurus(Klipler.MINIK_AGIR_INDIRME).sirayla(Klipler.MINIK_AGIR_CAPRAZ).onizleme(0.12F, 0.26F, 0.5F);
		k.yuva(0, CEKIC_SOKU).onizleme(0.2F, 0.33F, 0.55F);
		k.yuva(1, DURUS).toplam("sure").onizleme(0.04F, 0.1F, 0.5F);
		k.yuva(2, HUCUM).onizleme(0.1F, 0.4F, 0.85F);
		k.yuva(3, YUKLEME).toplam("kanal").onizleme(0.05F, 0.3F, 0.6F);
		k.ozel(OZEL_HUKUM, HUKUM_VURUSU).onizleme(0.05F, 0.15F, 0.35F);
		k.ozel(OZEL_KALKAN, KALKAN_FIRLATMA).onizleme(0.14F, 0.26F, 0.34F);
		k.geriCagirma(OTURUS);
	}

	// --- Ağ -------------------------------------------------------------------------------------------------------------

	static MeshDefinition ag() {
		MeshDefinition ag = MinikIskelet.govde();
		PartDefinition kok = ag.getRoot();
		PartDefinition kafa = kok.getChild("kafa");
		// Saç kabuğu: kafayı saran kabarık saç (önde yalnız kakül, altı açık); üstünde altın taç bandı, önünde küçük taç
		MinikIskelet.sacKabugu(kafa, 64, 0);
		kafa.addOrReplaceChild("tac", CubeListBuilder.create()
				.texOffs(64, 14).addBox(-4.5F, -8, -4, 9, 1.5F, 8, new CubeDeformation(0.55F))
				.texOffs(100, 0).addBox(-1.5F, -10.3F, -5, 3, 2, 0.5F), PartPose.ZERO);
		// Örgüler: kulak arkasından bele inen üç boğum (her biri bir öncekine göre döner, sallanınca gecikir), ucunda kurdele ve püskül
		for (boolean sol : new boolean[] {false, true}) MinikIskelet.orgu(kafa, sol, 108, 0, -4.4F, -3.4F, 2);
		MinikIskelet.kapaklar(kafa, 100, 6);

		PartDefinition govde = kok.getChild("govde");
		// Gümüş göğüslük, kemer, kısa etek (belden biraz açılır)
		govde.addOrReplaceChild("gogusluk", CubeListBuilder.create().texOffs(64, 24).addBox(-3, 0.6F, -2.6F, 6, 4, 1), PartPose.ZERO);
		govde.addOrReplaceChild("kemer", CubeListBuilder.create().texOffs(80, 24).addBox(-3.5F, 4.5F, -2, 7, 1, 4, new CubeDeformation(0.22F)), PartPose.ZERO);
		govde.addOrReplaceChild("etek", CubeListBuilder.create().texOffs(64, 32).addBox(-4, 0, -2.5F, 8, 2, 5), PartPose.offset(0, 5.2F, 0));
		// Sırtta yuvarlak kalkan (artı biçimli iki kutu + ortada göbek); pasifte fırlatılınca gizlenir
		govde.addOrReplaceChild("kalkan", NesneParcalari.yuvarlakKalkan(CubeListBuilder.create(), 92, 32), PartPose.offset(0, 3.6F, 2.6F));

		// Elde: çekiç (ana elde görünür) ve pasifte boş eldeki kalkan
		MinikIskelet.elde(kok, "silah", KucukCekicModeli::cekic,
				PartPose.offsetAndRotation(MinikIskelet.EL_X, MinikIskelet.EL_Y, 0, CEKIC_X, 0, CEKIC_Z));
		MinikIskelet.elde(kok, "kalkan", b -> NesneParcalari.yuvarlakKalkan(b, 92, 32), PartPose.offset(MinikIskelet.EL_X, MinikIskelet.EL_Y + 2.5F, 0));
		return ag;
	}

	/**
	 * Savaş çekici, tutuş noktasına göre: sap yukarı (−y) 15, aşağı 4 piksel; başı 4x4x7 (vurma yüzleri önde ve arkada), altın
	 * bilezik ve yaka, sapta deri sargı, altta altın topuz.
	 */
	private static void cekic(CubeListBuilder b) {
		b.texOffs(0, 32).addBox(-0.75F, -15, -0.75F, 1.5F, 19, 1.5F)                              // sap
				.texOffs(8, 32).addBox(-2, -18.5F, -3.5F, 4, 4, 7)                                // baş
				.texOffs(8, 44).addBox(-2.5F, -19, -4.5F, 5, 5, 1)                                // ön vurma yüzü
				.texOffs(8, 44).addBox(-2.5F, -19, 3.5F, 5, 5, 1)                                 // arka vurma yüzü
				.texOffs(20, 44).addBox(-2, -18.5F, -0.5F, 4, 4, 1, new CubeDeformation(0.25F))  // altın bilezik
				.texOffs(30, 32).addBox(-1.5F, -15, -1.5F, 3, 1, 3)                               // yaka
				.texOffs(30, 37).addBox(-1, 3.5F, -1, 2, 1.5F, 2)                                 // topuz
				.texOffs(44, 32).addBox(-0.75F, -2, -0.75F, 1.5F, 4, 1.5F, new CubeDeformation(0.2F)); // deri sargı
	}

	/** Birinci şahıs: kısa kol, elde çekiç; sap kol doğrultusunda ekranın içine, baş sağ üstte (nişangâhı kapatmasın). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition ag = MinikIskelet.birinciSahisKoluAgi();
		MinikIskelet.elde(ag.getRoot(), "silah", KucukCekicModeli::cekic,
				PartPose.offsetAndRotation(MinikIskelet.BIRINCI_EL_X, MinikIskelet.BIRINCI_EL_Y, 0, 2.0F, 0.45F, 0));
		return MinikIskelet.katman(ag);
	}

	// --- Klipler (çizelge 0..1; süre veriden) ---------------------------------------------------------------------------
	// Düz vuruş kitaplıkta (Klipler.MINIK_AGIR_INDIRME / MINIK_AGIR_CAPRAZ). Açılar tabana eklenir: tutan kol −14,3°
	// (MinikModel.TUTAN_ACI), çekiç +14,3°. Çekicin dünyadaki doğrultusu φ = kol + çekiç açısı (0 = dik yukarı, +90 = öne
	// yatay, −90 = arkaya yatay, ±180 = aşağı); kol açısı a ise elin konumu. Ekler: kol = a + 14,3, çekiç = (φ − a) − 14,3.

	/** Q: çömelir, sıçrayıp çekici başının üstüne kaldırır, %33'te (gecikme) önüne çakarak iner; çöküp bekler, kalkar. */
	public static final Klip CEKIC_SOKU = Klip.ozel("cekic_soku", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.08F, 0, -1.2F * PX, 0), p(0.2F, 0, 3.2F * PX, 0), p(0.33F, 0, -1.2F * PX, 0),
					p(0.55F, 0, -1 * PX, 0), p(0.85F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, 8, 0, 0), k(0.2F, -14, 0, 0), kd(0.33F, 20, 0, 0), k(0.55F, 16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, -20, 0, 8), k(0.2F, -160, 0, 6), kd(0.33F, -28, 0, 0), k(0.55F, -28, 0, 0),
					k(0.85F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.08F, 0, 0, 0), k(0.2F, 70, 0, 0), kd(0.33F, 128, 0, 0), k(0.55F, 128, 0, 0),
					k(0.85F, 5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -20, 0, 10), k(0.2F, -155, 0, 26), kd(0.33F, -36, 0, 30), k(0.55F, -36, 0, 30),
					k(0.85F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.08F, 10, 0, 0), k(0.2F, -18, 0, 0), k(0.33F, 14, 0, 0), k(0.55F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.08F, -22, 0, 6), k(0.2F, 12, 0, 4), k(0.33F, -34, 0, 10), k(0.55F, -30, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.08F, -22, 0, -6), k(0.2F, 18, 0, -4), k(0.33F, 20, 0, -10), k(0.55F, 18, 0, -10), k(1, 0, 0, 0)))
			.addAnimation("sag_orgu", don(k(0, 0, 0, 0), k(0.2F, 40, 0, 0), k(0.33F, -50, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_orgu", don(k(0, 0, 0, 0), k(0.2F, 40, 0, 0), k(0.34F, -48, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * W: çekici yanına vurur (%4), göğsünü kabartıp boş yumruğunu kaldırır (%10), sonra yeteneğin süresi boyunca öne eğik koşar;
	 * çekiç sağ omzunda (a −54, φ −60), boş kol geride, örgüler arkaya uçuşur. Yürüme altta sürer.
	 */
	public static final Klip DURUS = Klip.ozel("durus", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.04F, 6, 0, 0), k(0.1F, -10, 0, 0), k(0.17F, 22, 0, 0), k(0.93F, 22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.04F, 0, -0.8F * PX, 0), p(0.1F, 0, 0.5F * PX, 0), p(0.17F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.04F, 8, 0, 0), k(0.1F, -16, 0, 0), k(0.17F, -20, 0, 0), k(0.93F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.04F, -18, 0, 0), k(0.1F, -18, 0, 0), k(0.17F, -40, 0, 0), k(0.93F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.04F, 18, 0, 0), k(0.1F, 18, 0, 0), k(0.17F, -20, 0, 0), k(0.93F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.04F, -30, 0, -10), k(0.1F, -165, 0, -12), k(0.17F, 65, 0, -20), k(0.93F, 65, 0, -20), k(1, 0, 0, 0)))
			.addAnimation("sag_orgu", don(k(0, 0, 0, 0), k(0.17F, 55, 0, 0), k(0.93F, 55, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_orgu", don(k(0, 0, 0, 0), k(0.17F, 55, 0, 0), k(0.93F, 55, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** E: çekici koçbaşı gibi önde tutar (a −80, φ +60; gövde öne eğik: dünyada yataya yakın), iki el sapta, öne eğilip atılır; örgüler arkaya uçar. */
	public static final Klip HUCUM = Klip.ozel("hucum", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, 26, 0, 0), k(0.8F, 24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, -24, 0, 0), k(0.8F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -66, -10, 0), k(0.8F, -66, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.1F, 126, 0, 0), k(0.8F, 126, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -70, 0, 30), k(0.8F, -70, 0, 30), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.1F, 30, 0, 0), k(0.45F, -30, 0, 0), k(0.8F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.1F, -30, 0, 0), k(0.45F, 30, 0, 0), k(0.8F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_orgu", don(k(0, 0, 0, 0), k(0.1F, 70, 0, 0), k(0.8F, 65, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_orgu", don(k(0, 0, 0, 0), k(0.1F, 70, 0, 0), k(0.8F, 65, 0, 0), k(1, 0, 0, 0)))
			.build());

	// R kurulu duruşu: kol geride (a +36), çekiç arkada-aşağı (φ −110); bırakış aşağıdan öne-yukarı (φ −300 ≡ +60), sonra dik (−360)
	private static final float YUK_KOL = 50.3F, YUK_CEKIC = -160.3F;

	/** R kanalı (döngülü): ayaklar açık çömelir, çekici arkaya-aşağı kurar, sol el sapta; kol ve gövde titrer. */
	public static final Klip YUKLEME = Klip.ozel("yukleme", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, don(k(0, 14, 12, 0), k(0.25F, 15, 13, 1), k(0.5F, 14, 12, 0), k(0.75F, 15, 11, -1), k(1, 14, 12, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, -1.2F * PX, 0), p(0.5F, 0, -1.3F * PX, 0), p(1, 0, -1.2F * PX, 0)))
			.addAnimation("sag_kol", don(k(0, YUK_KOL, 0, 10), k(0.25F, YUK_KOL + 3, 0, 10), k(0.5F, YUK_KOL, 0, 10), k(0.75F, YUK_KOL + 3, 0, 10), k(1, YUK_KOL, 0, 10)))
			.addAnimation("sag_silah", don(k(0, YUK_CEKIC, 0, 0), k(1, YUK_CEKIC, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 35, -30, 25), k(0.25F, 38, -30, 25), k(0.5F, 35, -30, 25), k(0.75F, 38, -30, 25), k(1, 35, -30, 25)))
			.addAnimation("kafa", don(k(0, -12, -10, 0), k(1, -12, -10, 0)))
			.addAnimation("sag_bacak", don(k(0, -18, 0, 14), k(1, -18, 0, 14)))
			.addAnimation("sol_bacak", don(k(0, 18, 0, -14), k(1, 18, 0, -14)))
			.build());

	/** R bırakış (sunucu OZEL + 0): kurulu duruştan çekici aşağıdan öne-yukarı savurur (%15), baş üstünde dik biter, toparlanır. */
	public static final Klip HUKUM_VURUSU = Klip.ozel("hukum_vurusu", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 14, 12, 0), kd(0.15F, -4, -10, 0), k(0.35F, -12, -14, 0), k(0.7F, -4, -4, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, -1.2F * PX, 0), p(0.15F, 0, 0.8F * PX, 0), p(0.35F, 0, 1.4F * PX, 0), p(0.6F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, YUK_KOL, 0, 10), kd(0.15F, -75.7F, 0, 0), k(0.35F, -150.7F, 0, 0), k(0.75F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, YUK_CEKIC, 0, 0), kd(0.15F, -224.3F, 0, 0), k(0.35F, -209.3F, 0, 0), k(0.75F, -320, 0, 0), k(1, -360, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 35, -30, 25), kd(0.15F, -80, 0, 28), k(0.35F, -150, 0, 24), k(0.75F, -30, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, -12, -10, 0), k(0.15F, -10, 0, 0), k(0.35F, -22, 0, 0), k(0.7F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, -18, 0, 14), k(0.15F, 10, 0, 8), k(0.35F, 14, 0, 6), k(0.7F, 4, 0, 2), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 18, 0, -14), k(0.15F, -20, 0, -8), k(0.35F, -16, 0, -6), k(0.7F, -4, 0, -2), k(1, 0, 0, 0)))
			.addAnimation("sag_orgu", don(k(0, 0, 0, 0), k(0.15F, 45, 0, 0), k(0.35F, 60, 0, 0), k(0.7F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_orgu", don(k(0, 0, 0, 0), k(0.15F, 45, 0, 0), k(0.35F, 60, 0, 0), k(0.7F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Pasif (sunucu OZEL + 1): boş el omzunun üstünden sırttaki kalkanı alır (%14: kalkan sırttan ele geçer), göğsünün önünden
	 * çapraz kurar (%26), açılarak fırlatır (%34: elden çıkar); gövde burulur.
	 */
	public static final Klip KALKAN_FIRLATMA = Klip.ozel("kalkan_firlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -185, 0, 25), k(0.26F, -85, 0, 75), kd(0.34F, -90, 0, -45), k(0.5F, -70, 0, -35),
					k(0.85F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, -4, -10, 0), k(0.26F, 4, 28, 0), kd(0.34F, 6, -30, 0), k(0.55F, 3, -18, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.14F, -6, 12, 0), k(0.26F, 0, -20, 0), k(0.34F, 0, 24, 0), k(0.6F, 0, 12, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.26F, -10, 0, 12), k(0.4F, -6, 0, 18), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.26F, 10, 0, 0), k(0.36F, -16, 0, 0), k(0.6F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.26F, -10, 0, 0), k(0.36F, 14, 0, 0), k(0.6F, 6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Geri çağırma (döngülü): bağdaş kurup oturur, çekici sağ omzuna yaslar (a −60, φ −60), sol el dizinde, başı çekice yaslı, gözleri kapalı. */
	public static final Klip OTURUS = Klip.ozel("oturus", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, tasi(p(0, 0, -2.4F * PX, 0), p(1, 0, -2.4F * PX, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 2), k(0.5F, 0, 0, -2), k(1, 0, 0, 2)))
			.addAnimation("sag_bacak", don(k(0, -85, 25, 0), k(1, -85, 25, 0)))
			.addAnimation("sol_bacak", don(k(0, -85, -25, 0), k(1, -85, -25, 0)))
			.addAnimation("sag_kol", don(k(0, -45.7F, -15, 0), k(1, -45.7F, -15, 0)))
			.addAnimation("sag_silah", don(k(0, -14.3F, 0, 16), k(1, -14.3F, 0, 16)))
			.addAnimation("sol_kol", don(k(0, -40, 10, 0), k(0.5F, -36, 10, 0), k(1, -40, 10, 0)))
			.addAnimation("kafa", don(k(0, 10, 0, 12), k(0.5F, 16, 0, 16), k(1, 10, 0, 12)))
			.build());

	// --- Sürekli hareket ------------------------------------------------------------------------------------------------

	/**
	 * Örgüler yerçekimine göre sarkar (kafanın eğimini geri alır) ve yürürken sallanır, uçlar gecikir; etek adımla açılır;
	 * pasifte sırttaki kalkan elden ele geçer; geri çağırmada gözler kapalı.
	 */
	static final class Govde extends MinikModel {
		private final ModelPart[] sagOrgu = new ModelPart[3], solOrgu = new ModelPart[3];
		private final ModelPart etek;

		Govde(ModelPart kok) {
			super(kok);
			sagOrgu[0] = kafa.getChild("sag_orgu");
			solOrgu[0] = kafa.getChild("sol_orgu");
			for (int i = 1; i < 3; i++) {
				sagOrgu[i] = sagOrgu[i - 1].getChild("sag_orgu" + (i + 1));
				solOrgu[i] = solOrgu[i - 1].getChild("sol_orgu" + (i + 1));
			}
			etek = govde.getChild("etek");
			// Pasif: kalkan %13'ten sonra sırttan boş ele geçer, %34'te fırlatılır (yerdeyken sunucu bayrağı gizler)
			eldeGoster("kalkan", KALKAN_FIRLATMA, 0.13F, 0.34F).sirttan(govde.getChild("kalkan"));
		}

		@Override
		protected void minikPoz(AvatarRenderState s) {
			// Örgüler: kafanın eğimini geri alıp aşağı sarkar; yürürken arkaya kalkıp adımla sallanır; boğumlar gecikir
			sarkit(sagOrgu, kafa, s, 0, 1);
			sarkit(solOrgu, kafa, s, 1, -1);
			// Etek: öne çıkan bacakla hafif açılır
			etek.xRot = Math.abs(sagBacak.xRot - solBacak.xRot) * 0.12F;
			etek.zScale = 1 + Math.abs(sagBacak.xRot - solBacak.xRot) * 0.08F;
		}

		@Override
		protected boolean gozlerKapali(AvatarRenderState s) {
			return ((SampiyonRenderState) s).sampiyonlar$klip() == OTURUS;
		}
	}
}
