package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.DisliProfesor;
import com.kuzencraft.sampiyonlar.client.model.MinikIskelet;
import com.kuzencraft.sampiyonlar.client.model.MinikModel;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.NesneParcalari;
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
import net.minecraft.util.Mth;

/**
 * Dişli Profesör (minik): dalgın mucit. Ortak minik iskelet + kocaman açık sarı kabarık saç (tepede iki kat yığın, iki
 * yanda kabarık tutam, dışa fışkıran beş perçem), gür kaşlar, iri burun, kalın sarı bıyık, mavi camlı pirinç gözlük (camın
 * ardında büyümüş gözler), beyaz laboratuvar önlüğü (bakır düğmeler, cepte kalemler), sırtta dönen dişlili alet çantası
 * (ağzından tornavida bakar); elde büyük İngiliz anahtarı (modelin parçası). Q'da boş elde küçük taret, E'de boş elde
 * fırtına bombası. Doku {@code araclar/model/disli_profesor.py} (2 kat çözünürlük; aynı betik iki taret biriminin dokusunu da
 * yazar).
 * <p>Klipler (süreleri {@code lol/sampiyonlar/disli_profesor.json → mcKlipSuresi}; düz vuruşta süre saldırı aralığından):
 * <ul>
 *   <li>{@link #ANAHTAR_ATESI} düz vuruş: anahtarı tabanca gibi öne uzatır (%18 ateş), geri teper.</li>
 *   <li>{@link #TARET_KOYMA} Q: çömelip boş elindeki küçük tareti önüne koyar (%32 = gecikme), anahtarla bir kez vurur.</li>
 *   <li>{@link #SERI_ATIS} W: boş elini öne uzatır, %42'den (gecikme) üç kısa geri tepme; anahtar havada.</li>
 *   <li>{@link #ALTTAN_ATIS} E: çömelip boş eldeki bombayı alttan atar (%42 = gecikme).</li>
 *   <li>{@link #ANAHTAR_KALDIRMA} R: zıplayıp anahtarı başının üstüne kaldırır, boş yumruk havada.</li>
 *   <li>{@link #TAMIR} geri çağırma (döngülü): yere oturup anahtarla önündeki bir şeyi tıkırdatır.</li>
 * </ul>
 * Sürekli hareket ({@link Govde}): saç perçemleri adımla yaylanır, sırttaki dişli döner, bıyık nefesle kıpırdar.
 */
@ModelSahibi(DisliProfesor.class)
public final class DisliProfesorModeli extends ModelTanimi {
	/** Konum ofsetleri minikte {@link MinikIskelet#KONUM_OLCEGI} ile küçülür: piksel yazmak için bu çarpanla yaz. */
	private static final float PX = 1 / MinikIskelet.KONUM_OLCEGI;
	/** Anahtarın eldeki duruşu: tutan kolun {@code TUTAN_ACI}'sını (−14,3°) geri alır, anahtar dik durur; ucu hafif dışa. */
	private static final float ANAHTAR_X = 0.25F, ANAHTAR_Z = -0.2F;

	@Override
	public void kur(ModelKurucu k) {
		k.minik(ag(), Govde::new).boy(1.5F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(ANAHTAR_ATESI).onizleme(0.1F, 0.18F, 0.4F);
		k.yuva(0, TARET_KOYMA).onizleme(0.18F, 0.32F, 0.55F);
		k.yuva(1, SERI_ATIS).onizleme(0.3F, 0.42F, 0.62F);
		k.yuva(2, ALTTAN_ATIS).onizleme(0.2F, 0.42F, 0.6F);
		k.yuva(3, ANAHTAR_KALDIRMA).onizleme(0.12F, 0.3F, 0.6F);
		k.geriCagirma(TAMIR);
	}

	// --- Ağ -------------------------------------------------------------------------------------------------------------

	static MeshDefinition ag() {
		MeshDefinition ag = MinikIskelet.govde();
		PartDefinition kok = ag.getRoot();
		PartDefinition kafa = kok.getChild("kafa");
		// Kabarık saç: tepede arkaya kaymış iri yığın + üstünde ikinci yığın, iki yanda kulakları örten tutam
		kafa.addOrReplaceChild("sac", CubeListBuilder.create()
				.texOffs(64, 0).addBox(-5.5F, -10.5F, -3.5F, 11, 4, 9)
				.texOffs(64, 13).addBox(-3.5F, -13, -2, 7, 3, 6), PartPose.ZERO);
		kafa.addOrReplaceChild("sac_sag", CubeListBuilder.create().texOffs(104, 0).addBox(-3, -2.5F, -3, 3, 5, 6), PartPose.offsetAndRotation(-4.5F, -5.5F, 1, 0, 0, 0.12F));
		kafa.addOrReplaceChild("sac_sol", CubeListBuilder.create().texOffs(104, 0).mirror().addBox(0, -2.5F, -3, 3, 5, 6), PartPose.offsetAndRotation(4.5F, -5.5F, 1, 0, 0, -0.12F));
		// Dışa fışkıran perçemler (yaylanır)
		for (int i = 0; i < PERCEMLER.length; i++) {
			float[] d = PERCEMLER[i];
			kafa.addOrReplaceChild("percem" + i, CubeListBuilder.create().texOffs(122, 0).addBox(-0.75F, -3, -0.75F, 1.5F, 3, 1.5F),
					PartPose.offsetAndRotation(d[0], d[1], d[2], d[3], 0, d[4]));
		}
		// Yüz: gür kaşlar, iri burun, kalın bıyık, pirinç gözlük (camlar, köprü, saplar)
		kafa.addOrReplaceChild("kaslar", CubeListBuilder.create()
				.texOffs(102, 17).addBox(-4, -7.1F, -4.6F, 3, 1, 1)
				.texOffs(102, 17).mirror().addBox(1, -7.1F, -4.6F, 3, 1, 1), PartPose.ZERO);
		kafa.addOrReplaceChild("burun", CubeListBuilder.create().texOffs(108, 13).addBox(-1, -4.2F, -5.5F, 2, 2, 1.5F), PartPose.ZERO);
		kafa.addOrReplaceChild("biyik", CubeListBuilder.create().texOffs(90, 13).addBox(-4, -2.4F, -5.0F, 8, 2, 1), PartPose.offset(0, 0, 0));
		kafa.addOrReplaceChild("gozluk", CubeListBuilder.create()
				.texOffs(115, 13).addBox(-3.9F, -6, -5.2F, 3, 3, 1)
				.texOffs(115, 13).mirror().addBox(0.9F, -6, -5.2F, 3, 3, 1)
				.texOffs(110, 17).addBox(-1, -5.2F, -5.0F, 2, 1, 1, new CubeDeformation(-0.2F))
				.texOffs(90, 17).addBox(-4.9F, -5, -4.4F, 0.5F, 0.5F, 4.5F)
				.texOffs(90, 17).mirror().addBox(4.4F, -5, -4.4F, 0.5F, 0.5F, 4.5F), PartPose.ZERO);

		PartDefinition govde = kok.getChild("govde");
		// Laboratuvar önlüğü: gövdeyi saran, bacakların üstüne inen beyaz önlük
		govde.addOrReplaceChild("onluk", CubeListBuilder.create().texOffs(0, 32).addBox(-4, 0, -2.5F, 8, 8, 5), PartPose.offset(0, -0.1F, 0));
		// Sırtta alet çantası, üstünde dönen dişli, ağzından tornavida
		PartDefinition canta = govde.addOrReplaceChild("canta", CubeListBuilder.create().texOffs(26, 32).addBox(-2.5F, 0, 0, 5, 5, 2),
				PartPose.offset(0, 1, 2.5F));
		canta.addOrReplaceChild("disli", CubeListBuilder.create()
				.texOffs(40, 32).addBox(-2, -1, -0.5F, 4, 2, 1)
				.texOffs(50, 32).addBox(-1, -2, -0.5F, 2, 4, 1, new CubeDeformation(0, 0, -0.05F))
				.texOffs(56, 32).addBox(-0.5F, -0.5F, 0.2F, 1, 1, 1), PartPose.offset(0, 2.5F, 2.2F));
		canta.addOrReplaceChild("alet", CubeListBuilder.create().texOffs(60, 32).addBox(-0.5F, -4, -0.5F, 1, 4, 1),
				PartPose.offsetAndRotation(1.4F, 0.4F, 1, -0.2F, 0, 0.35F));

		// Elde: anahtar (ana elde), Q'da boş elde küçük taret, E'de boş elde fırtına bombası
		MinikIskelet.elde(kok, "silah", DisliProfesorModeli::anahtar,
				PartPose.offsetAndRotation(MinikIskelet.EL_X, MinikIskelet.EL_Y, 0, ANAHTAR_X, 0, ANAHTAR_Z));
		MinikIskelet.elde(kok, "taret", b -> b.texOffs(38, 46).addBox(-1.5F, -1.5F, -1.5F, 3, 3, 3)
				.texOffs(50, 46).addBox(-0.5F, -1, -3.5F, 1, 1, 2), PartPose.offset(MinikIskelet.EL_X, MinikIskelet.EL_Y + 1.6F, -0.3F));
		MinikIskelet.elde(kok, "bomba", b -> NesneParcalari.kure(b, 64, 32, 74, 32, 82, 32, 3, 2),
				PartPose.offset(MinikIskelet.EL_X, MinikIskelet.EL_Y + 1.4F, 0));
		return ag;
	}

	/** Perçemler: (x, y, z, xRot, zRot); tepeden ve yanlardan dışa, biri arkaya. */
	private static final float[][] PERCEMLER = {{-5.2F, -9.5F, 0.5F, 0, -0.95F}, {5.2F, -9.5F, 0.5F, 0, 0.95F}, {-2.2F, -12.6F, 0.8F, -0.35F, -0.55F},
			{2.3F, -12.6F, 0.6F, -0.25F, 0.6F}, {0, -10.5F, 5.2F, -1.25F, 0}};

	/** İngiliz anahtarı, tutuş noktasına göre: sap yukarı (−y) 8, aşağı 2 piksel; tepede açık ağızlı baş (biri kısa iki çene), altta topuz. */
	private static void anahtar(CubeListBuilder b) {
		b.texOffs(0, 46).addBox(-0.75F, -8, -0.75F, 1.5F, 10, 1.5F)                                  // sap
				.texOffs(6, 46).addBox(-2, -10, -0.75F, 4, 2, 1.5F)                                    // baş
				.texOffs(17, 46).addBox(-2, -12.5F, -0.75F, 1, 2.5F, 1.5F)                              // sabit çene (uzun)
				.texOffs(50, 49).addBox(1, -12, -0.75F, 1, 2, 1.5F)                                     // ayarlı çene (kısa)
				.texOffs(22, 46).addBox(-1, 2, -1, 2, 1, 2)                                             // topuz
				.texOffs(30, 46).addBox(-1, -1.5F, -1, 2, 3, 2, new CubeDeformation(0.05F));            // deri sargı
	}

	/** Birinci şahıs: kısa beyaz yenli kol, elde anahtar (başı ekranın sağ üstüne yatık, nişangâhtan uzak). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition ag = MinikIskelet.birinciSahisKoluAgi();
		MinikIskelet.elde(ag.getRoot(), "silah", DisliProfesorModeli::anahtar,
				PartPose.offsetAndRotation(MinikIskelet.BIRINCI_EL_X, MinikIskelet.BIRINCI_EL_Y, 0, 2.0F, 0.75F, 0));
		return MinikIskelet.katman(ag);
	}

	// --- Klipler (çizelge 0..1; süre veriden) ---------------------------------------------------------------------------
	// Açılar tabana eklenir: tutan kol −14,3° (MinikModel.TUTAN_ACI), anahtar +14,3°. Anahtarın dünyadaki doğrultusu
	// φ = kol + anahtar açısı (0 = dik yukarı, +90 = öne yatay); kol açısı a ise ekler: kol = a + 14,3, anahtar = (φ − a) − 14,3.

	/** Düz vuruş: anahtarı öne kurar (%10), tabanca gibi hedefe uzatıp ateşler (%18; a −90, φ +95), geri teper (%26), iner. */
	public static final Klip ANAHTAR_ATESI = Klip.ozel("anahtar_atesi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -45.7F, 0, 0), kd(0.18F, -75.7F, 0, 0), k(0.26F, -85.7F, 0, 0), k(0.5F, -73.7F, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.1F, 105.7F, 0, 0), kd(0.18F, 170.7F, 0, 0), k(0.26F, 160.7F, 0, 0), k(0.5F, 165.7F, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, 20, 0, -15), k(0.5F, 10, 0, -10), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -4, 10, 0), kd(0.18F, 6, -8, 0), k(0.26F, 2, -6, 0), k(0.5F, 3, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 4, 0, 0), k(0.26F, -4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Q: tek dizini kırıp çömelir, boş elindeki küçük tareti önüne koyar (%32: elden çıkar), anahtarla bir kez üstüne vurur
	 * (%48), kalkar.
	 */
	public static final Klip TARET_KOYMA = Klip.ozel("taret_koyma", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.18F, 0, -2.2F * PX, 0), p(0.55F, 0, -2.2F * PX, 0), p(0.8F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 12, 0, 0), k(0.55F, 10, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.18F, -75, 0, 0), k(0.55F, -72, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.18F, 25, 0, 0), k(0.55F, 25, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -32, 0, -6), k(0.32F, -20, 0, -6), k(0.5F, -28, 0, -10), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.32F, -60, 0, 10), kd(0.48F, -30, 0, 6), k(0.6F, -36, 0, 6), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.32F, 120, 0, 0), kd(0.48F, 140, 0, 0), k(0.6F, 130, 0, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 12, 0, 0), k(0.55F, 10, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** W: boş elini öne uzatır (%30), %42 / %52 / %62'de üç kısa geri tepme (roketler); anahtar havada (φ +10), iner. */
	public static final Klip SERI_ATIS = Klip.ozel("seri_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -88, 10, 0), kd(0.42F, -104, 10, 0), k(0.47F, -88, 10, 0), kd(0.52F, -104, 10, 0),
					k(0.57F, -88, 10, 0), kd(0.62F, -104, 10, 0), k(0.75F, -88, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -50, 0, 10), k(0.75F, -50, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.3F, 60, 0, 0), k(0.75F, 60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, 4, -10, 0), kd(0.42F, -3, -10, 0), k(0.47F, 3, -10, 0), kd(0.52F, -3, -10, 0),
					k(0.57F, 3, -10, 0), kd(0.62F, -3, -10, 0), k(0.75F, 2, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, 4, 10, 0), k(0.75F, 4, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, -16, 0, 0), k(0.75F, -14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** E: çömelir, boş eldeki bombayı arkada-aşağıda kurar (%20), yerden yuvarlar gibi alttan bırakır (%42), öne uzanıp izler. */
	public static final Klip ALTTAN_ATIS = Klip.ozel("alttan_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 72, 0, -14), kd(0.42F, -60, 0, 0), k(0.55F, -90, 0, 6), k(0.8F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, 12), k(0.42F, 26, 0, 16), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 14, -14, 0), kd(0.42F, 20, 10, 0), k(0.6F, 14, 6, 0), k(0.85F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -1.2F * PX, 0), p(0.6F, 0, -1.2F * PX, 0), p(0.85F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -10, 10, 0), k(0.42F, -20, -6, 0), k(0.7F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, 30, 0, 0), k(0.6F, 30, 0, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, -50, 0, 0), k(0.6F, -50, 0, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** R: çöküp zıplar, anahtarı başının üstüne kaldırır (%30; a −170, φ 0), boş yumruğu havada; iner, toparlanır. */
	public static final Klip ANAHTAR_KALDIRMA = Klip.ozel("anahtar_kaldirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, -1 * PX, 0), p(0.3F, 0, 2.4F * PX, 0), p(0.45F, 0, 0, 0), p(0.55F, 0, 0.6F * PX, 0),
					p(0.65F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 8, 0, 0), k(0.3F, -10, 0, 0), k(0.6F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -30, 0, 6), k(0.3F, -155.7F, 0, 0), k(0.7F, -150, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.12F, 20, 0, 0), k(0.3F, 155.7F, 0, 0), k(0.7F, 150, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -20, 0, -6), k(0.3F, -150, 0, -22), k(0.7F, -140, 0, -18), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 8, 0, 0), k(0.3F, -22, 0, 0), k(0.7F, -16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, -22, 0, 6), k(0.3F, 18, 0, 6), k(0.5F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, -22, 0, -6), k(0.3F, 10, 0, -6), k(0.5F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Geri çağırma (döngülü): yere oturur, anahtarla önündeki bir şeyi iki kez tıkırdatır (φ +80), boş el onu tutar, başı eğik. */
	public static final Klip TAMIR = Klip.ozel("tamir", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, tasi(p(0, 0, -2.4F * PX, 0), p(1, 0, -2.4F * PX, 0)))
			.addAnimation("sag_bacak", don(k(0, -85, 12, 0), k(1, -85, 12, 0)))
			.addAnimation("sol_bacak", don(k(0, -85, -12, 0), k(1, -85, -12, 0)))
			.addAnimation("sag_kol", don(k(0, -40, -10, 0), k(0.12F, -62, -10, 0), kd(0.25F, -40, -10, 0), k(0.37F, -62, -10, 0), kd(0.5F, -40, -10, 0),
					k(1, -40, -10, 0)))
			.addAnimation("sag_silah", don(k(0, 120, 0, 0), k(1, 120, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -40, 12, 0), k(0.5F, -36, 12, 0), k(1, -40, 12, 0)))
			.addAnimation("kafa", don(k(0, 18, 0, 0), k(0.25F, 22, 0, 2), k(0.5F, 18, 0, 0), k(0.75F, 16, 0, -3), k(1, 18, 0, 0)))
			.build());

	// --- Sürekli hareket ------------------------------------------------------------------------------------------------

	/** Saç perçemleri adımla yaylanır, sırttaki dişli döner, bıyık nefesle kıpırdar; Q'da taret, E'de bomba boş elde. */
	static final class Govde extends MinikModel {
		private final ModelPart[] percem = new ModelPart[PERCEMLER.length];
		private final ModelPart disli, biyik, sacSag, sacSol;

		Govde(ModelPart kok) {
			super(kok);
			for (int i = 0; i < percem.length; i++) percem[i] = kafa.getChild("percem" + i);
			disli = govde.getChild("canta").getChild("disli");
			biyik = kafa.getChild("biyik");
			sacSag = kafa.getChild("sac_sag");
			sacSol = kafa.getChild("sac_sol");
			eldeGoster("taret", TARET_KOYMA, 0, 0.32F);
			eldeGoster("bomba", ALTTAN_ATIS, 0, 0.42F);
		}

		@Override
		protected void minikPoz(AvatarRenderState s) {
			float hiz = Math.min(1, s.walkAnimationSpeed), t = s.ageInTicks;
			float adim = s.walkAnimationPos * ADIM_SIKLIGI * 0.6662F;
			for (int i = 0; i < percem.length; i++) {
				float faz = i * 1.3F;
				percem[i].xRot += Mth.sin(t * 0.08F + faz) * 0.05F + Mth.cos(adim * 2 + faz) * 0.14F * hiz;
				percem[i].zRot += Mth.sin(t * 0.06F + faz) * 0.05F;
			}
			sacSag.zRot += Mth.cos(adim * 2) * 0.06F * hiz;
			sacSol.zRot -= Mth.cos(adim * 2) * 0.06F * hiz;
			disli.zRot = t * 0.06F;
			biyik.yScale = 1 + 0.06F * Mth.sin(t * 0.09F);
			biyik.zRot = Mth.sin(t * 0.05F) * 0.03F;
		}
	}
}
