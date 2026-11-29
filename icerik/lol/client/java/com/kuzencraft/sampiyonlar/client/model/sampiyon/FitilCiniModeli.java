package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.FitilCini;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.MinikIskelet;
import com.kuzencraft.sampiyonlar.client.model.MinikModel;
import com.kuzencraft.sampiyonlar.client.model.NesneParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * Fitil Cini (minik): bombadan başka şeyle ilgilenmeyen açık yeşil tenli ufaklık. Ortak minik iskelet + alnında kızıl bandana
 * (arkada düğüm, rüzgârda uçuşan iki uç), bandananın üstünden fışkıran kavrulmuş uçlu turuncu diken saçlar, iki yana yatay
 * uzanan uzun sivri kulaklar (solunda altın küpe), iri beyaz deli gözler ve sırıtış, yanakta is lekeleri, göğüste çapraz
 * kayış ve üstünde üç küçük bomba, sırtta ağzından bomba ve fitil sarkan çanta; elde fitili yanan yuvarlak bomba (modelin
 * parçası). R'de iki elle başının üstüne kaldırdığı dev bomba. Doku {@code araclar/model/fitil_cini.py} (2 kat çözünürlük).
 * <p>Klipler (süreleri {@code lol/sampiyonlar/fitil_cini.json → mcKlipSuresi}; düz vuruşta süre saldırı aralığından):
 * <ul>
 *   <li>{@link #ATIS} düz vuruş: bombayı omzunun üstünden fırlatır (%18), yenisini çantadan çeker.</li>
 *   <li>{@link #GUCLU_ATIS} pasifin güçlü vuruşu (sunucu {@code OZEL + 0}): sıçrayıp burularak fırlatır, kahkahayla başı geride.</li>
 *   <li>{@link #SEKEN_ATIS} Q: çömelip bombayı yerden yuvarlar gibi alttan atar (%28 = 0,25 sn gecikme).</li>
 *   <li>{@link #CANTA_ATISI} W: boş eliyle sırtından çantayı çekip alttan savurur (%31 = gecikme).</li>
 *   <li>{@link #MAYIN_SACMA} E: çömelip iki kolunu yana açarak mayınları saçar, sekip kalkar (%31 = gecikme).</li>
 *   <li>{@link #MEGA_ATIS} R: dev bombayı iki elle başının üstüne kaldırır, %37,5'te (gecikme) öne savurur, kollar havada sevinir.</li>
 *   <li>{@link #JONGLOR} geri çağırma (döngülü): bağdaş kurup bombayı havaya atıp tutar, gözüyle izler.</li>
 * </ul>
 * Sürekli hareket ({@link Govde}): fitil kıvılcımı titrer ve döner, bandana uçları uçuşur, kulaklar adımla sallanır;
 * fırlatılan bomba elden çıkınca yenisi çekilene dek el boş.
 */
@ModelSahibi(FitilCini.class)
public final class FitilCiniModeli extends ModelTanimi {
	/** Konum ofsetleri minikte {@link MinikIskelet#KONUM_OLCEGI} ile küçülür: piksel yazmak için bu çarpanla yaz. */
	private static final float PX = 1 / MinikIskelet.KONUM_OLCEGI;
	private static final Set<Direction> GUNEY = EnumSet.of(Direction.SOUTH),
			BATI = EnumSet.of(Direction.WEST);
	/** Sunucudaki özel tetikleyici ({@code FitilCini.ANIM_GUCLU}). */
	public static final int OZEL_GUCLU = 0;

	@Override
	public void kur(ModelKurucu k) {
		k.minik(ag(), Govde::new).boy(1.4F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(ATIS).onizleme(0.1F, 0.18F, 0.4F);
		k.ozel(OZEL_GUCLU, GUCLU_ATIS).onizleme(0.1F, 0.18F, 0.35F);
		k.yuva(0, SEKEN_ATIS).onizleme(0.12F, 0.28F, 0.45F);
		k.yuva(1, CANTA_ATISI).onizleme(0.1F, 0.22F, 0.31F);
		k.yuva(2, MAYIN_SACMA).onizleme(0.15F, 0.31F, 0.5F);
		k.yuva(3, MEGA_ATIS).onizleme(0.15F, 0.37F, 0.7F);
		k.geriCagirma(JONGLOR);
	}

	// --- Ağ -------------------------------------------------------------------------------------------------------------

	static MeshDefinition ag() {
		MeshDefinition ag = MinikIskelet.govde();
		PartDefinition kok = ag.getRoot();
		PartDefinition kafa = kok.getChild("kafa");
		// Bandana: alnı saran kızıl bant (üstü açık; saç tepeden fışkırır), arkada düğüm ve iki uç
		PartDefinition bandana = kafa.addOrReplaceChild("bandana", CubeListBuilder.create()
				.texOffs(64, 0).addBox(-4.5F, -8, -4, 9, 2, 8, new CubeDeformation(0.35F))
				.texOffs(100, 0).addBox(-1, -8, 4.1F, 2, 2, 1.5F), PartPose.ZERO);
		bandana.addOrReplaceChild("bandana_uc", CubeListBuilder.create().texOffs(108, 0).addBox(-1, 0, 0, 2, 5, 0, GUNEY),
				PartPose.offsetAndRotation(-0.6F, -6.8F, 5.3F, 0.5F, 0, 0.25F));
		bandana.addOrReplaceChild("bandana_uc2", CubeListBuilder.create().texOffs(108, 0).addBox(-1, 0, 0, 2, 5, 0, GUNEY),
				PartPose.offsetAndRotation(0.7F, -6.8F, 5.4F, 0.7F, 0, -0.35F));
		// Diken saçlar: tepeden beş tutam, dışa ve arkaya yatık (uçları kavrulmuş)
		float[][] dikenler = {{-3.1F, -1, 0.1F, -0.75F}, {-1.2F, -1.8F, 0.5F, -0.3F}, {1.1F, -1.4F, -0.2F, 0.3F}, {3.1F, -0.5F, 0.3F, 0.8F}, {0, 1.6F, 1.1F, 0.05F}, {-2, 2.2F, 1.0F, -0.45F}, {2.1F, 2, 0.9F, 0.5F}};
		for (int i = 0; i < dikenler.length; i++) {
			float[] d = dikenler[i];
			kafa.addOrReplaceChild("diken" + i, CubeListBuilder.create().texOffs(112, 0).addBox(-0.75F, -4.5F, -0.75F, 1.5F, 4.5F, 1.5F),
					PartPose.offsetAndRotation(d[0], -7.9F, d[1], -0.25F - d[2] * 0.6F, 0, d[3]));
		}
		// Uzun sivri kulaklar: kafanın yanlarından neredeyse yatay, uçları hafif yukarı; solunda altın küpe
		kafa.addOrReplaceChild("sag_kulak", CubeListBuilder.create()
				.texOffs(64, 12).addBox(-5, -1.25F, -0.5F, 5, 2.5F, 1)
				.texOffs(76, 12).addBox(-7.5F, -1.5F, -0.5F, 3, 1.5F, 1), PartPose.offsetAndRotation(-4.4F, -4, 0.2F, 0, 0.3F, 0.2F));
		PartDefinition solKulak = kafa.addOrReplaceChild("sol_kulak", CubeListBuilder.create()
				.texOffs(64, 12).mirror().addBox(0, -1.25F, -0.5F, 5, 2.5F, 1)
				.texOffs(76, 12).mirror().addBox(4.5F, -1.5F, -0.5F, 3, 1.5F, 1), PartPose.offsetAndRotation(4.4F, -4, 0.2F, 0, -0.3F, -0.2F));
		solKulak.addOrReplaceChild("kupe", CubeListBuilder.create().texOffs(84, 12).addBox(-0.5F, 0, -0.25F, 1, 1.5F, 0.5F), PartPose.offset(2.2F, 1.1F, 0));
		MinikIskelet.kapaklar(kafa, 88, 12);

		PartDefinition govde = kok.getChild("govde");
		govde.addOrReplaceChild("kemer", CubeListBuilder.create().texOffs(64, 16).addBox(-3.5F, 4.5F, -2, 7, 1, 4, new CubeDeformation(0.22F)), PartPose.ZERO);
		// Göğüste çapraz kayışın üstünde üç küçük bomba
		float[][] gogus = {{-2.1F, 1.3F}, {-0.4F, 2.8F}, {1.3F, 4.1F}};
		for (int i = 0; i < gogus.length; i++) {
			govde.addOrReplaceChild("gogus_bomba" + i, CubeListBuilder.create().texOffs(96, 12).addBox(-0.75F, -0.75F, -0.75F, 1.5F, 1.5F, 1.5F),
					PartPose.offsetAndRotation(gogus[i][0], gogus[i][1], -2.5F, 0, 0.3F * (i - 1), 0.2F));
		}
		// Sırt çantası: kapaklı deri çanta, ağzından bir bomba ve fitili bakar
		PartDefinition canta = govde.addOrReplaceChild("sirt_canta", CubeListBuilder.create()
				.texOffs(64, 22).addBox(-2.5F, 0, 0, 5, 5, 2.5F)
				.texOffs(80, 22).addBox(-2.5F, -0.6F, -0.2F, 5, 2, 3, new CubeDeformation(0.15F)), PartPose.offsetAndRotation(0, 1.2F, 2, 0.08F, 0, 0));
		canta.addOrReplaceChild("canta_bomba", CubeListBuilder.create().texOffs(96, 22).addBox(-1, -2, -1, 2, 2, 2)
				.texOffs(104, 22).addBox(0, -4, -0.5F, 0, 2, 1, BATI), PartPose.offsetAndRotation(1.2F, -0.4F, 1.3F, -0.2F, 0, 0.25F));

		// Elde: fitili yanan bomba (ana elde), W'de boş eldeki çanta, R'de dev bomba
		MinikIskelet.elde(kok, "silah", FitilCiniModeli::bomba,
				PartPose.offsetAndRotation(MinikIskelet.EL_X, MinikIskelet.EL_Y + 0.8F, -1.6F, -0.9F, 0, 0)); // avuçta, fitil öne-yukarı
		kivilcimEkle(kok.getChild("sag_kol").getChild("sag_silah"));
		kivilcimEkle(kok.getChild("sol_kol").getChild("sol_silah"));
		MinikIskelet.elde(kok, "canta", b -> b.texOffs(92, 36).addBox(-1.5F, -0.5F, -1, 3, 3, 2), PartPose.offset(MinikIskelet.EL_X, MinikIskelet.EL_Y + 0.8F, 0));
		MinikIskelet.elde(kok, "dev_bomba", FitilCiniModeli::devBomba, PartPose.offset(MinikIskelet.EL_X + 4.2F, MinikIskelet.EL_Y + 4.5F, 0));
		return ag;
	}

	/** Yuvarlak bomba, merkezine göre: artı biçimli üç kutu (köşeler oyuk), üstte pirinç ağız, fitil (ucundaki kıvılcım ayrı parça). */
	private static void bomba(CubeListBuilder b) {
		NesneParcalari.kure(b, 0, 32, 14, 32, 26, 32, 4, 3)
				.texOffs(40, 32).addBox(-0.75F, -2.6F, -0.75F, 1.5F, 1, 1.5F)
				.texOffs(46, 32).addBox(0, -5, -0.75F, 0, 2.5F, 1.5F, BATI);
	}

	/** R'deki dev bomba (iki elin arasında, başın üstünde): artı biçimli üç kutu, pirinç ağız, kalın fitil. */
	private static void devBomba(CubeListBuilder b) {
		NesneParcalari.kure(b, 0, 40, 28, 40, 64, 36, 8, 6)
				.texOffs(52, 40).addBox(-1.5F, 3.5F, -1.5F, 3, 2, 3)
				.texOffs(52, 46).addBox(0, 5.3F, -1, 0, 4, 2, BATI);
	}

	/** Birinci şahıs: kısa yeşil kol, avuçta bomba (fitil ve kıvılcım ekranın sağ altında). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition ag = MinikIskelet.birinciSahisKoluAgi();
		MinikIskelet.elde(ag.getRoot(), "silah", FitilCiniModeli::bomba,
				PartPose.offsetAndRotation(MinikIskelet.BIRINCI_EL_X, MinikIskelet.BIRINCI_EL_Y + 1.5F, -0.5F, -1.2F, 0, 0));
		kivilcimEkle(ag.getRoot().getChild("sag_kol").getChild("sag_silah"));
		kivilcimEkle(ag.getRoot().getChild("sol_kol").getChild("sol_silah"));
		return MinikIskelet.katman(ag);
	}

	/** Fitilin ucunda çapraz iki düzlem kıvılcım ({@link NesneParcalari#kivilcim}; {@link Govde} döndürür, boyunu titretir). */
	private static void kivilcimEkle(PartDefinition silah) {
		NesneParcalari.kivilcim(silah, 50, 32, 0, -5, 0);
	}

	// --- Klipler (çizelge 0..1; süre veriden) ---------------------------------------------------------------------------
	// Kol açıları tabana eklenir (tutan kol −14,3°; boş kol 0). Bomba fırlatılınca Govde elde gizler (BOS_* aralıkları).

	/** Düz vuruş: kolu başının arkasına kurar (%10), omzunun üstünden fırlatır (%18), boş kol dengeler; yenisini çeker. */
	public static final Klip ATIS = Klip.ozel("atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -175, 0, 8), kd(0.18F, -100, 0, 0), k(0.3F, -50, 0, 0), k(0.55F, 20, 0, 12),
					k(0.75F, 10, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -65, 0, -12), k(0.18F, 25, 0, -18), k(0.4F, 10, 0, -8), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -8, 20, 0), kd(0.18F, 10, -16, 0), k(0.4F, 4, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, -6, -14, 0), k(0.18F, 6, 10, 0), k(0.45F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.1F, 10, 0, 0), k(0.18F, -22, 0, 0), k(0.5F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.1F, -6, 0, 0), k(0.18F, 14, 0, 0), k(0.5F, 4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Pasifin güçlü vuruşu: sıçrayıp burulur, fırlatır (%18), havada başını geri atıp kahkaha atar. */
	public static final Klip GUCLU_ATIS = Klip.ozel("guclu_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -185, 0, 14), kd(0.18F, -95, 0, -6), k(0.32F, -40, 0, 0), k(0.55F, 20, 0, 12),
					k(0.75F, 10, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -80, 0, -20), k(0.22F, 20, 0, -40), k(0.35F, -150, 0, -20), k(0.6F, -20, 0, -8), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -12, 35, 0), kd(0.18F, 12, -25, 0), k(0.35F, -6, -10, 0), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.06F, 0, -0.8F * PX, 0), p(0.16F, 0, 2.6F * PX, 0), p(0.35F, 0, 0.6F * PX, 0), p(0.45F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, -6, -20, 0), k(0.18F, 4, 14, 0), k(0.32F, -26, 0, 6), k(0.45F, -18, 0, -6), k(0.6F, -22, 0, 4), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.16F, -40, 0, 0), k(0.4F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.16F, 25, 0, 0), k(0.4F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Q: çömelir, kolu arkada-aşağıda kurar (%12), bombayı yerden yuvarlar gibi alttan bırakır (%28), öne uzanıp izler. */
	public static final Klip SEKEN_ATIS = Klip.ozel("seken_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, 72, 0, 14), kd(0.28F, -40, 0, 0), k(0.42F, -80, 0, -6), k(0.75F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -40, 0, -10), k(0.28F, 40, 0, -20), k(0.6F, 10, 0, -8), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 16, 14, 0), kd(0.28F, 22, -10, 0), k(0.45F, 18, -6, 0), k(0.8F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, -1.2F * PX, 0), p(0.45F, 0, -1.2F * PX, 0), p(0.8F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, -10, -10, 0), k(0.28F, -20, 6, 0), k(0.6F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, 30, 0, 0), k(0.45F, 30, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, -50, 0, 0), k(0.45F, -50, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kulak", don(k(0, 0, 0, 0), k(0.28F, 0, 0, -20), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kulak", don(k(0, 0, 0, 0), k(0.28F, 0, 0, 20), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** W: boş el omzunun üstünden çantayı çeker (%10), aşağı-geri kurar (%22), alttan öne-yukarı savurur (%31: elden çıkar). */
	public static final Klip CANTA_ATISI = Klip.ozel("canta_atisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -190, 0, 20), k(0.22F, 55, 0, -10), kd(0.31F, -125, 0, -10), k(0.45F, -140, 0, -12),
					k(0.8F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.22F, -30, 0, 20), k(0.4F, 15, 0, 20), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -4, -12, 0), k(0.22F, 12, 18, 0), kd(0.31F, -6, -14, 0), k(0.5F, -4, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 0, 20, 0), k(0.22F, 4, -10, 0), k(0.31F, -14, 0, 0), k(0.6F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.22F, -16, 0, 0), k(0.31F, 12, 0, 0), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.22F, 14, 0, 0), k(0.31F, -20, 0, 0), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** E: iki kolunu göğsünde çaprazlayıp çömelir (%15), sekip kollarını yana-yukarı açarak mayınları saçar (%31), iner. */
	public static final Klip MAYIN_SACMA = Klip.ozel("mayin_sacma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -50, -40, -30), kd(0.31F, -120, 0, 70), k(0.5F, -110, 0, 60), k(0.85F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -60, 40, 30), kd(0.31F, -135, 0, -70), k(0.5F, -125, 0, -60), k(0.85F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -1.4F * PX, 0), p(0.31F, 0, 1.8F * PX, 0), p(0.45F, 0, 0, 0), p(0.55F, 0, -0.6F * PX, 0),
					p(0.75F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 16, 0, 0), k(0.31F, -10, 0, 0), k(0.55F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 14, 0, 0), k(0.31F, -18, 0, 0), k(0.6F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 10), k(0.31F, 0, 0, 18), k(0.55F, -20, 0, 8), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -30, 0, -10), k(0.31F, 0, 0, -18), k(0.55F, -20, 0, -8), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kulak", don(k(0, 0, 0, 0), k(0.15F, 0, 0, -15), k(0.31F, 0, 0, 25), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kulak", don(k(0, 0, 0, 0), k(0.15F, 0, 0, 15), k(0.31F, 0, 0, -25), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * R: dev bombayı çeker (%5), iki elle başının üstüne kaldırıp geriye yaslanır (%15-28), %37,5'te (gecikme) öne savurur,
	 * kolları havada sevinir (%60-85), toparlanır.
	 */
	public static final Klip MEGA_ATIS = Klip.ozel("mega_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -160, 0, -14), k(0.28F, -175, 0, -14), kd(0.375F, -80, 0, -10), k(0.5F, -60, 0, 0),
					k(0.62F, -160, 0, 30), k(0.85F, -150, 0, 26), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -170, 0, 14), k(0.28F, -185, 0, 14), kd(0.375F, -90, 0, 10), k(0.5F, -70, 0, 0),
					k(0.62F, -170, 0, -30), k(0.85F, -160, 0, -26), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -10, 0, 0), k(0.28F, -16, 0, 0), kd(0.375F, 18, 0, 0), k(0.5F, 14, 0, 0),
					k(0.62F, -4, 0, 0), k(0.85F, -4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -0.8F * PX, 0), p(0.375F, 0, -1.2F * PX, -1.4F * PX), p(0.55F, 0, 0, -1 * PX),
					p(0.62F, 0, 1.6F * PX, -1 * PX), p(0.72F, 0, 0, -1 * PX), p(0.8F, 0, 1.2F * PX, -1 * PX), p(0.9F, 0, 0, -0.5F * PX), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), k(0.375F, 8, 0, 0), k(0.62F, -24, 0, 0), k(0.85F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, 12, 0, 10), k(0.375F, 22, 0, 8), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -14, 0, -10), k(0.375F, -36, 0, -8), k(0.6F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Geri çağırma (döngülü): bağdaş kurar, bombayı iki kez havaya atıp tutar (fitil yanıyor), başı ve gözleri bombayı izler. */
	public static final Klip JONGLOR = Klip.ozel("jonglor", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, tasi(p(0, 0, -2.4F * PX, 0), p(1, 0, -2.4F * PX, 0)))
			.addAnimation("sag_bacak", don(k(0, -85, 25, 0), k(1, -85, 25, 0)))
			.addAnimation("sol_bacak", don(k(0, -85, -25, 0), k(1, -85, -25, 0)))
			.addAnimation("sag_kol", don(k(0, -70, 0, 0), k(0.08F, -95, 0, 0), k(0.25F, -80, 0, 0), k(0.45F, -70, 0, 0), k(0.5F, -66, 0, 0),
					k(0.58F, -95, 0, 0), k(0.75F, -80, 0, 0), k(0.95F, -70, 0, 0), k(1, -70, 0, 0)))
			.addAnimation("sag_silah", tasi(p(0, 0, 0, 0), p(0.1F, 0, 0, -3 * PX), p(0.25F, 0, 0, -6 * PX), p(0.4F, 0, 0, -3 * PX), p(0.5F, 0, 0, 0),
					p(0.6F, 0, 0, -3 * PX), p(0.75F, 0, 0, -6 * PX), p(0.9F, 0, 0, -3 * PX), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -40, 10, 0), k(0.5F, -36, 10, 0), k(1, -40, 10, 0)))
			.addAnimation("kafa", don(k(0, 4, -8, 0), k(0.25F, -22, -8, 4), k(0.5F, 4, -8, 0), k(0.75F, -22, -8, -4), k(1, 4, -8, 0)))
			.build());

	// --- Sürekli hareket ------------------------------------------------------------------------------------------------

	/**
	 * Fitil kıvılcımı döner ve titrer, bandana uçları uçuşur, kulaklar adımla sallanır; fırlatılan bomba elden çıkınca yenisi
	 * çekilene dek el boş; W'de boş eldeki çanta, R'de dev bomba.
	 */
	static final class Govde extends MinikModel {
		private final ModelPart bandanaUc, bandanaUc2, sagKulak, solKulak;
		private final ModelPart[] kivilcim = new ModelPart[2];

		Govde(ModelPart kok) {
			super(kok);
			ModelPart bandana = kafa.getChild("bandana");
			bandanaUc = bandana.getChild("bandana_uc");
			bandanaUc2 = bandana.getChild("bandana_uc2");
			sagKulak = kafa.getChild("sag_kulak");
			solKulak = kafa.getChild("sol_kulak");
			eldeGoster("canta", CANTA_ATISI, 0.1F, 0.31F);             // W: boş elde çanta bombası
			eldeGoster("dev_bomba", MEGA_ATIS, 0.04F, 0.375F).anaElde(); // R: iki elin arasında dev bomba
			kivilcim[0] = sagKol.getChild("sag_silah").getChild("kivilcim");
			kivilcim[1] = solKol.getChild("sol_silah").getChild("kivilcim");
		}

		@Override
		protected void minikPoz(AvatarRenderState s) {
			float hiz = Math.min(1, s.walkAnimationSpeed), dur = 1 - hiz, t = s.ageInTicks;
			float adim = s.walkAnimationPos * ADIM_SIKLIGI * 0.6662F;
			// Kıvılcım: döner, boyu titrer
			for (ModelPart k : kivilcim) NesneParcalari.kivilcimCanlandir(k, t);
			// Bandana uçları: duruşta hafif, yürürken arkaya kalkıp dalgalanır
			bandanaUc.xRot += hiz * 0.7F + Mth.sin(t * 0.55F) * 0.15F * hiz + Mth.sin(t * 0.09F) * 0.06F * dur;
			bandanaUc2.xRot += hiz * 0.6F + Mth.sin(t * 0.55F + 1.1F) * 0.15F * hiz + Mth.sin(t * 0.09F + 0.9F) * 0.06F * dur;
			bandanaUc.zRot += Mth.sin(t * 0.33F) * 0.08F * hiz;
			// Kulaklar adımla iner kalkar, ara sıra seğirir
			float segirme = seyrek(t * 0.05F);
			sagKulak.zRot += Mth.cos(adim * 2) * 0.1F * hiz + segirme * 0.3F;
			solKulak.zRot -= Mth.cos(adim * 2) * 0.1F * hiz + seyrek(t * 0.05F + 2.6F) * 0.3F;
			// Klibe bağlı görünürlük
			SampiyonRenderState ek = (SampiyonRenderState) s;
			Klip klip = ek.sampiyonlar$klip();
			float sn = ek.sampiyonlar$klipSaniye();
			boolean bos = klip == ATIS && sn > 0.18F && sn < 0.6F
					|| klip == GUCLU_ATIS && sn > 0.18F && sn < 0.6F
					|| klip == SEKEN_ATIS && sn > 0.28F && sn < 0.7F
					|| klip == MEGA_ATIS && sn > 0.04F && sn < 0.9F;
			if (sagSilah != null) sagSilah.visible &= !bos;
			if (solSilah != null) solSilah.visible &= !bos;
		}

	}
}
