package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KaraBuyucu;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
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
 * Kara Büyücü (minik): yüzü şapkasının gölgesinde kalan, yalnız iki sarı gözü parlayan ufak büyücü. Ortak minik iskelet +
 * boyundan uzun, dört katlı, ucu arkaya kıvrık sivri şapka (geniş kenar, dibinde perçinli demir bant), boyunda dikenli
 * demir yaka, ayak bileğine inen derin mor cüppe (önde açık mor biye), çan biçimli yenler ve kara eldivenler; elde boyundan
 * uzun kara asa, ucunda çatallı yuvada köşesi üstünde duran mor kristal ve çevresinde dönen kıvılcım (modelin parçası).
 * Doku {@code araclar/model/kara_buyucu.py} (2 kat çözünürlük).
 * <p>Klipler (süreleri {@code lol/sampiyonlar/kara_buyucu.json → mcKlipSuresi}; düz vuruşta süre saldırı aralığından):
 * <ul>
 *   <li>{@link #ASA_SAVURMA} düz vuruş: asayı başının üstünden öne-aşağı savurur, kristal hedefi gösterir (%18).</li>
 *   <li>{@link #ASA_ITME} Q: yana dönüp asayı kalçasından eskrimci gibi öne iter (%18; mermi basışta çıkar).</li>
 *   <li>{@link #KALDIRIP_INDIRME} W: asayı iki kolla göğe kaldırır, titreyerek bekler, düşüş anında (1,22 sn: %87) öndeki
 *       yeri gösterir.</li>
 *   <li>{@link #ASA_DIKME} E: asayı kaldırıp yere diker (%40), duvar kurulurken (0,5 sn: %55) kollarını iki yana açar.</li>
 *   <li>{@link #IKI_ELLE_HEDEFLEME} R: asayı iki elle başının arkasına kurar, %25'te hedefe doğru iter, geri teper.</li>
 *   <li>{@link #ASAYA_YASLANMA} geri çağırma (döngülü): asayı önüne dikip iki eliyle tutunur, başı eğik, gözleri kapalı.</li>
 * </ul>
 * Sürekli hareket ({@link Govde}): şapkanın katları yürürken arkaya yatıp sallanır, kristal yavaşça döner ve iner kalkar,
 * kıvılcım titrer, cüppe eteği adımla açılır. Biçim değiştiren yetenek yok.
 */
@ModelSahibi(KaraBuyucu.class)
public final class KaraBuyucuModeli extends ModelTanimi {
	/** Konum ofsetleri minikte {@link MinikIskelet#KONUM_OLCEGI} ile küçülür: piksel yazmak için bu çarpanla yaz. */
	private static final float PX = 1 / MinikIskelet.KONUM_OLCEGI;
	/** Asanın eldeki taban duruşu (radyan): kolun öne açısını geri alır, asa dik, ucu hafif dışa yatık. */
	private static final float ASA_X = 0.25F, ASA_Z = -0.2F;

	@Override
	public void kur(ModelKurucu k) {
		k.minik(ag(), Govde::new).boy(1.75F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(ASA_SAVURMA).onizleme(0.1F, 0.18F, 0.4F);
		k.yuva(0, ASA_ITME).onizleme(0.1F, 0.18F, 0.4F);
		k.yuva(1, KALDIRIP_INDIRME).onizleme(0.3F, 0.7F, 0.87F);
		k.yuva(2, ASA_DIKME).onizleme(0.2F, 0.4F, 0.6F);
		k.yuva(3, IKI_ELLE_HEDEFLEME).onizleme(0.15F, 0.25F, 0.45F);
		k.geriCagirma(ASAYA_YASLANMA);
	}

	// --- Ağ -------------------------------------------------------------------------------------------------------------

	static MeshDefinition ag() {
		MeshDefinition ag = MinikIskelet.govde();
		PartDefinition kok = ag.getRoot();
		PartDefinition kafa = kok.getChild("kafa");
		// Şapka: kaşların hizasında geniş kenar (artı biçimli iki kutu), kafayı örten ilk kat ve dibinde demir bant, üstünde
		// her biri bir öncekine göre arkaya yatan üç kat ve kıvrık uç
		CubeDeformation kisa = new CubeDeformation(0, -0.03F, 0);
		PartDefinition sapka = kafa.addOrReplaceChild("sapka", CubeListBuilder.create()
				.texOffs(64, 0).addBox(-7, -0.5F, -5, 14, 1, 10)
				.texOffs(64, 11).addBox(-5, -0.5F, -7, 10, 1, 14, kisa)
				.texOffs(0, 32).addBox(-5, -3, -4.5F, 10, 2.5F, 9)
				.texOffs(0, 44).addBox(-5, -1.6F, -4.5F, 10, 1, 9, new CubeDeformation(0.25F)), PartPose.offsetAndRotation(0, -6.1F, 0, -0.05F, 0, 0));
		PartDefinition kat2 = sapka.addOrReplaceChild("sapka2", CubeListBuilder.create().texOffs(38, 32).addBox(-3.5F, -2.6F, -3.25F, 7, 2.6F, 6.5F),
				PartPose.offsetAndRotation(0, -2.9F, 0.4F, -0.16F, 0, 0));
		PartDefinition kat3 = kat2.addOrReplaceChild("sapka3", CubeListBuilder.create().texOffs(38, 42).addBox(-2.25F, -2.4F, -2, 4.5F, 2.4F, 4),
				PartPose.offsetAndRotation(0, -2.5F, 0.3F, -0.38F, 0, 0.05F));
		PartDefinition kat4 = kat3.addOrReplaceChild("sapka4", CubeListBuilder.create().texOffs(38, 50).addBox(-1.25F, -2.2F, -1.25F, 2.5F, 2.2F, 2.5F),
				PartPose.offsetAndRotation(0, -2.3F, 0.2F, -0.55F, 0, 0.08F));
		kat4.addOrReplaceChild("sapka_uc", CubeListBuilder.create().texOffs(48, 50).addBox(-0.75F, -2, -0.75F, 1.5F, 2, 1.5F),
				PartPose.offsetAndRotation(0, -2.1F, 0.1F, -0.8F, 0, 0.1F));
		MinikIskelet.kapaklar(kafa, 30, 55);

		PartDefinition govde = kok.getChild("govde");
		// Boyunda demir yaka ve dışa-yukarı bakan dikenler (kafanın dışında kalır)
		govde.addOrReplaceChild("yaka", CubeListBuilder.create().texOffs(0, 55).addBox(-4, -0.6F, -2.5F, 8, 1.5F, 5, new CubeDeformation(0.2F)), PartPose.ZERO);
		float[][] dikenler = {{-4.4F, -0.4F, -1.2F, 0, 1.05F}, {4.4F, -0.4F, -1.2F, 0, -1.05F}, {-4.4F, -0.4F, 1.4F, 0.3F, 0.95F},
				{4.4F, -0.4F, 1.4F, 0.3F, -0.95F}, {-2, -0.4F, 2.8F, 0.95F, 0.35F}, {2, -0.4F, 2.8F, 0.95F, -0.35F}};
		for (int i = 0; i < dikenler.length; i++) {
			float[] d = dikenler[i];
			govde.addOrReplaceChild("yaka_diken" + i, CubeListBuilder.create().texOffs(26, 55).addBox(-0.5F, -2.5F, -0.5F, 1, 2.5F, 1),
					PartPose.offsetAndRotation(d[0], d[1], d[2], d[3], 0, d[4]));
		}
		// Cüppenin eteği: belden ayak bileğine (bacakların yalnız çizmesi görünür), adımla açılır
		govde.addOrReplaceChild("etek", CubeListBuilder.create().texOffs(66, 32).addBox(-4, 0, -2.5F, 8, 3.5F, 5), PartPose.offset(0, 5.4F, 0));
		// Çan biçimli yenler: el bileğinde kolu saran geniş ağız
		kok.getChild("sag_kol").addOrReplaceChild("sag_yen", CubeListBuilder.create().texOffs(92, 32).addBox(-2.5F, 1.2F, -1.5F, 3, 2, 3, new CubeDeformation(0.15F)), PartPose.ZERO);
		kok.getChild("sol_kol").addOrReplaceChild("sol_yen", CubeListBuilder.create().texOffs(92, 32).mirror().addBox(-0.5F, 1.2F, -1.5F, 3, 2, 3, new CubeDeformation(0.15F)), PartPose.ZERO);

		// Elde: kara asa (ana elde görünür), ucunda kristal ve kıvılcım
		MinikIskelet.elde(kok, "silah", KaraBuyucuModeli::asa, PartPose.offsetAndRotation(MinikIskelet.EL_X, MinikIskelet.EL_Y, 0, ASA_X, 0, ASA_Z));
		kristalEkle(kok.getChild("sag_kol").getChild("sag_silah"));
		kristalEkle(kok.getChild("sol_kol").getChild("sol_silah"));
		return ag;
	}

	/** Kara asa, tutuş noktasına göre: sap yukarı (−y) 14, aşağı 4 piksel; tepede demir yaka ve iki çatal, altta demir topuz. */
	private static void asa(CubeListBuilder b) {
		b.texOffs(124, 0).addBox(-0.5F, -14, -0.5F, 1, 18, 1)
				.texOffs(112, 0).addBox(-1, -15, -1, 2, 1, 2)
				.texOffs(112, 4).addBox(-1.4F, -17.5F, -0.25F, 0.5F, 2.5F, 0.5F)
				.texOffs(112, 4).addBox(0.9F, -17.5F, -0.25F, 0.5F, 2.5F, 0.5F)
				.texOffs(114, 4).addBox(-0.75F, 4, -0.75F, 1.5F, 1, 1.5F);
	}

	/** Asanın ucunda köşesi üstünde duran kristal ({@code kristal}) ve çevresinde kıvılcım ({@code kivilcim}). */
	private static void kristalEkle(PartDefinition silah) {
		silah.addOrReplaceChild("kristal", CubeListBuilder.create().texOffs(112, 8).addBox(-1.25F, -1.25F, -1.25F, 2.5F, 2.5F, 2.5F),
				PartPose.offsetAndRotation(0, -17.4F, 0, 0.6155F, 0, 0.7854F));
		NesneParcalari.kivilcim(silah, 112, 14, 0, -17.4F, 0);
	}

	/** Birinci şahıs: kısa mor yenli kol, elde asa; sap ekranın içine, kristal sağ üstte (nişangâhı kapatmasın). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition ag = MinikIskelet.birinciSahisKoluAgi();
		MinikIskelet.elde(ag.getRoot(), "silah", KaraBuyucuModeli::asa,
				PartPose.offsetAndRotation(MinikIskelet.BIRINCI_EL_X, MinikIskelet.BIRINCI_EL_Y, 0, 2.0F, 0.75F, 0));
		kristalEkle(ag.getRoot().getChild("sag_kol").getChild("sag_silah"));
		kristalEkle(ag.getRoot().getChild("sol_kol").getChild("sol_silah"));
		return MinikIskelet.katman(ag);
	}

	// --- Klipler (çizelge 0..1; süre veriden) ---------------------------------------------------------------------------
	// Asanın dünyadaki doğrultusu φ = kol + asa açısı (0 = dik yukarı, +90 = öne yatay, −90 = arkaya yatay). Tabanda tutan
	// kol −14,3°, asa +14,3° (φ = 0). Kol a, asa φ için ekler: kol = a + 14,3, asa = φ − a − 14,3.

	/** Düz vuruş: kolu dik kaldırıp kristali sırtına yatırır (%10), başının üstünden öne-aşağı savurur (%18: hedefi gösterir). */
	public static final Klip ASA_SAVURMA = Klip.ozel("asa_savurma", AnimationDefinition.Builder.withLength(1)
			// a: −175 (φ −100) → −55 (φ +115) → −45 (φ +95)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -160.7F, 0, 6), kd(0.18F, -40.7F, 0, 0), k(0.4F, -30.7F, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.1F, 60.7F, 0, 0), kd(0.18F, 155.7F, 0, 0), k(0.4F, 125.7F, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -40, 0, -24), k(0.18F, 35, 0, -14), k(0.45F, 12, 0, -6), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -12, 10, 0), kd(0.18F, 14, -8, 0), k(0.45F, 6, -3, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, -12, -6, 0), k(0.18F, 10, 4, 0), k(0.5F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.1F, 8, 0, 0), k(0.18F, -18, 0, 0), k(0.5F, -6, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Q: yana dönüp asayı kalçasında yatay, kristali öne kurar (%10; boş el önde nişan alır), eskrimci gibi atılıp asayı
	 * öne iter (%18; boş kol dengede arkada), uzanmış bekler, toparlanır.
	 */
	public static final Klip ASA_ITME = Klip.ozel("asa_itme", AnimationDefinition.Builder.withLength(1)
			// a: +30 (φ +90, kalçada) → −85 (φ +90, önde)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, 44.3F, 0, 10), kd(0.18F, -70.7F, -10, 0), k(0.42F, -68.7F, -10, 0), k(0.75F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.1F, 45.7F, 0, 0), kd(0.18F, 160.7F, 0, 0), k(0.42F, 158.7F, 0, 0), k(0.75F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -85, 10, 0), kd(0.18F, 40, 0, -35), k(0.42F, 36, 0, -32), k(0.75F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -6, 40, 0), kd(0.18F, 14, -18, 0), k(0.42F, 12, -18, 0), k(0.75F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.1F, 0, 0, 0.8F * PX), p(0.18F, 0, -0.6F * PX, -1.8F * PX), p(0.42F, 0, -0.6F * PX, -1.8F * PX),
					p(0.75F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, -4, -34, 0), k(0.18F, -4, 14, 0), k(0.5F, -2, 12, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.1F, 10, 0, 0), kd(0.18F, -48, 0, 0), k(0.45F, -44, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.18F, 32, 0, 0), k(0.45F, 30, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * W: asayı iki kolla göğe kaldırır (%12; kristal dik yukarıda), titreyerek bekler, düşüş anında (%87) asayı öne-aşağı
	 * indirip yeri gösterir, toparlanır.
	 */
	public static final Klip KALDIRIP_INDIRME = Klip.ozel("kaldirip_indirme", AnimationDefinition.Builder.withLength(1)
			// a: −170 (φ 0) → −60 (φ +120)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -155.7F, 0, -4), k(0.3F, -150.7F, 0, -2), k(0.45F, -157.7F, 0, -5), k(0.6F, -151.7F, 0, -2),
					k(0.75F, -158.7F, 0, -4), kd(0.87F, -45.7F, 0, 0), k(0.95F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.12F, 155.7F, 0, 0), k(0.75F, 155.7F, 0, 0), kd(0.87F, 165.7F, 0, 0), k(0.95F, 120, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -165, 0, 14), k(0.3F, -160, 0, 18), k(0.45F, -167, 0, 12), k(0.6F, -161, 0, 18),
					k(0.75F, -168, 0, 12), kd(0.87F, -40, 0, -20), k(0.95F, -30, 0, -14), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -10, 0, 0), k(0.75F, -12, 0, 0), kd(0.87F, 16, 0, 0), k(0.95F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, 0.5F * PX, 0), p(0.75F, 0, 0.7F * PX, 0), p(0.87F, 0, -0.8F * PX, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, -24, 0, 0), k(0.75F, -26, 0, 0), k(0.87F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, 0, 0, 8), k(0.75F, 0, 0, 8), k(0.87F, -18, 0, 4), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, 0, 0, -8), k(0.75F, 0, 0, -8), k(0.87F, 10, 0, -4), k(1, 0, 0, 0)))
			.build());

	/**
	 * E: asayı önünde kaldırır (%20), yere diker (%40), duvar kurulurken (%55) boş kolunu ve gövdesini bir yay çizerek iki
	 * yana açar; asa dik kalır.
	 */
	public static final Klip ASA_DIKME = Klip.ozel("asa_dikme", AnimationDefinition.Builder.withLength(1)
			// a: −70 (φ 0, asa havada) → −15 (φ 0, dikili)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -55.7F, 0, 0), kd(0.4F, -0.7F, 0, 10), k(0.55F, -10, 0, 40), k(0.8F, -10, 0, 34), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.2F, 55.7F, 0, 0), kd(0.4F, 0.7F, 0, -10), k(0.55F, 10, 0, -40), k(0.8F, 10, 0, -34), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, 0.6F * PX, 0), p(0.4F, 0, -0.9F * PX, 0), p(0.55F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -6, 0, 0), kd(0.4F, 12, 0, 0), k(0.55F, -4, 0, 0), k(0.8F, -4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -40, 30, 10), k(0.4F, -70, 20, 0), k(0.55F, -100, 0, -80), k(0.8F, -95, 0, -75), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -10, 0, 0), k(0.4F, 10, 0, 0), k(0.55F, -14, 0, 0), k(0.8F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.4F, 0, 0, 12), k(0.8F, 0, 0, 12), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.4F, 0, 0, -12), k(0.8F, 0, 0, -12), k(1, 0, 0, 0)))
			.build());

	/** R: asayı iki elle başının arkasına kurar (%15), %25'te hedefe doğru iter, geri teper (%35), toparlanır. */
	public static final Klip IKI_ELLE_HEDEFLEME = Klip.ozel("iki_elle_hedefleme", AnimationDefinition.Builder.withLength(1)
			// a: −170 (φ −60) → −88 (φ +92)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -155.7F, -10, -4), kd(0.25F, -73.7F, -12, 0), k(0.35F, -60.7F, -10, 0), k(0.6F, -66.7F, -10, 0),
					k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.15F, 95.7F, 0, 0), kd(0.25F, 165.7F, 0, 0), k(0.35F, 150, 0, 0), k(0.6F, 155, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -160, 20, 14), kd(0.25F, -80, 30, 6), k(0.35F, -70, 30, 4), k(0.6F, -74, 28, 4), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -14, 0, 0), kd(0.25F, 16, 0, 0), k(0.35F, -6, 0, 0), k(0.6F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, 0.6F * PX, 0.8F * PX), p(0.25F, 0, 0, -1.2F * PX), p(0.35F, 0, 0, 0.6F * PX), p(0.6F, 0, 0, 0),
					p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -18, 0, 0), k(0.25F, 4, 0, 0), k(0.35F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, 12, 0, 0), k(0.25F, -22, 0, 0), k(0.6F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -8, 0, 0), k(0.25F, 16, 0, 0), k(0.6F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Geri çağırma (döngülü): asayı önüne diker, iki eliyle tepesine tutunur; başı eğik, sallanır, gözleri kapalı. */
	public static final Klip ASAYA_YASLANMA = Klip.ozel("asaya_yaslanma", AnimationDefinition.Builder.withLength(1).looping()
			// a: −40 (φ 0)
			.addAnimation("sag_kol", don(k(0, -25.7F, -18, 0), k(0.5F, -28.7F, -18, 0), k(1, -25.7F, -18, 0)))
			.addAnimation("sag_silah", don(k(0, 25.7F, 0, 12), k(0.5F, 28.7F, 0, 12), k(1, 25.7F, 0, 12)))
			.addAnimation("sol_kol", don(k(0, -48, 30, 18), k(0.5F, -51, 30, 18), k(1, -48, 30, 18)))
			.addAnimation("kafa", don(k(0, 18, -6, 4), k(0.5F, 22, -6, 6), k(1, 18, -6, 4)))
			.addAnimation(Klip.KOK, don(k(0, 6, 0, 2), k(0.5F, 8, 0, -2), k(1, 6, 0, 2)))
			.build());

	// --- Sürekli hareket ------------------------------------------------------------------------------------------------

	/** Şapka katları sallanır, kristal döner ve iner kalkar, kıvılcım titrer, etek adımla açılır; geri çağırmada gözler kapalı. */
	static final class Govde extends MinikModel {
		private final ModelPart[] katlar = new ModelPart[4];
		private final ModelPart etek;
		private final ModelPart[] kristal = new ModelPart[2], kivilcim = new ModelPart[2];

		Govde(ModelPart kok) {
			super(kok);
			katlar[0] = kafa.getChild("sapka").getChild("sapka2");
			katlar[1] = katlar[0].getChild("sapka3");
			katlar[2] = katlar[1].getChild("sapka4");
			katlar[3] = katlar[2].getChild("sapka_uc");
			etek = govde.getChild("etek");
			ModelPart sag = sagKol.getChild("sag_silah"), sol = solKol.getChild("sol_silah");
			kristal[0] = sag.getChild("kristal");
			kristal[1] = sol.getChild("kristal");
			kivilcim[0] = sag.getChild("kivilcim");
			kivilcim[1] = sol.getChild("kivilcim");
		}

		@Override
		protected void minikPoz(AvatarRenderState s) {
			float hiz = Math.min(1, s.walkAnimationSpeed), dur = 1 - hiz, t = s.ageInTicks;
			float adim = s.walkAnimationPos * ADIM_SIKLIGI * 0.6662F;
			// Şapka: yürürken katlar arkaya yatar ve adımla sallanır (uca doğru gecikir), dururken hafifçe salınır
			for (int i = 0; i < katlar.length; i++) {
				float g = 0.4F + 0.3F * i;
				katlar[i].xRot += -hiz * 0.08F * g + Mth.sin(adim * 2 - i * 0.6F) * 0.05F * g * hiz + Mth.sin(t * 0.06F - i * 0.5F) * 0.025F * g * dur;
				katlar[i].zRot += Mth.cos(adim - i * 0.6F) * 0.05F * g * hiz + Mth.sin(t * 0.045F - i * 0.7F) * 0.03F * g * dur;
			}
			// Kristal: yavaşça döner, iner kalkar; kıvılcım çevresinde titrer
			for (int i = 0; i < 2; i++) {
				kristal[i].yRot = t * 0.06F;
				kristal[i].y += Mth.sin(t * 0.12F) * 0.35F;
				NesneParcalari.kivilcimCanlandir(kivilcim[i], t);
			}
			// Etek: öne çıkan bacakla açılır
			float acik = Math.abs(sagBacak.xRot - solBacak.xRot);
			etek.xRot = acik * 0.1F;
			etek.zScale = 1 + acik * 0.12F;
		}

		@Override
		protected boolean gozlerKapali(AvatarRenderState s) {
			return ((SampiyonRenderState) s).sampiyonlar$klip() == ASAYA_YASLANMA;
		}
	}
}
