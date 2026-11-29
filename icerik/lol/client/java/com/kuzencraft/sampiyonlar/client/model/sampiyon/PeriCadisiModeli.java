package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.PeriCadisi;
import com.kuzencraft.sampiyonlar.client.model.MinikIskelet;
import com.kuzencraft.sampiyonlar.client.model.MinikModel;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.NesneParcalari;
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
 * Peri Cadısı (minik): lila tenli, neşeli küçük cadı. Ortak minik iskelet + kocaman, geniş kenarlı, ucu yana sarkan mor cadı
 * şapkası (dibinde koyu bant ve büyük altın toka), alnını örten ve beline dek inen beyaza çalan lila saç (iki yanda yanağı
 * çevreleyen perçemler), pembe yanaklar, yaprak yakalı (önde yeşil V yaprak) mor elbise, fırfırlı etek, omuzda kabarık ve
 * bilekte fırfırlı kollar; elde ucu kıvrık sarmaşık değnek, kıvrımın üstünde dönen altın yıldız (modelin parçası). Yanında
 * uçan peri modelin parçası değil: sunucunun ayrı görsel efekti ({@code PeriCadisi.STIL_PC_PIX}).
 * Doku {@code araclar/model/peri_cadisi.py} (2 kat çözünürlük).
 * <p>Klipler (süreleri {@code lol/sampiyonlar/peri_cadisi.json → mcKlipSuresi}; düz vuruşta süre saldırı aralığından):
 * <ul>
 *   <li>{@link #DEGNEK_SALLAMA} düz vuruş: değneği omzunun üstünden hedefe sallar (%18), boş eliyle süsler.</li>
 *   <li>{@link #DEGNEK_UZATMA} Q: değneği arkaya kurup bir ayağı önde değneği uzatarak hamle yapar (%28 = 0,25 sn gecikme).</li>
 *   <li>{@link #FIRILDAK} W: kendi çevresinde bir tur döner (değnek başının üstünde), %20'de hedefi gösterir.</li>
 *   <li>{@link #ELLE_GONDERME} E: değneği öne uzatıp göğsünün önünden yana geniş bir yayla süpürür (%18), boş kol öbür yana açılır.</li>
 *   <li>{@link #ZIPLAYIP_KALDIRMA} R: çömelip sıçrar, iki kolunu V biçiminde göğe açar (%20), konar.</li>
 *   <li>{@link #DANS} geri çağırma (döngülü): ayaktan ayağa sekerek sallanır, değneğini başının üstünde sallar.</li>
 * </ul>
 * Sürekli hareket ({@link Govde}): şapkanın katları ve sarkan ucu sallanır, arka saç kafanın eğimini geri alıp sarkar ve
 * yürürken arkaya savrulur, yıldız döner ve parıldar, etek ve fırfır adımla açılır. Biçim değiştiren yetenek: R kendine
 * kullanılınca büyüme sunucunun ölçek özniteliği (kendiliğinden yansır); dönüştürme ve peri ayrı varlık / efekt.
 */
@ModelSahibi(PeriCadisi.class)
public final class PeriCadisiModeli extends ModelTanimi {
	/** Konum ofsetleri minikte {@link MinikIskelet#KONUM_OLCEGI} ile küçülür: piksel yazmak için bu çarpanla yaz. */
	private static final float PX = 1 / MinikIskelet.KONUM_OLCEGI;
	private static final Set<Direction> KUZEY = EnumSet.of(Direction.NORTH), BATI = EnumSet.of(Direction.WEST);
	/** Değneğin eldeki taban duruşu (radyan): kolun öne açısını geri alır, değnek dik, ucu dışa yatık. */
	private static final float DEGNEK_X = 0.25F, DEGNEK_Z = -0.3F;

	@Override
	public void kur(ModelKurucu k) {
		k.minik(ag(), Govde::new).boy(1.55F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(DEGNEK_SALLAMA).onizleme(0.1F, 0.18F, 0.4F);
		k.yuva(0, DEGNEK_UZATMA).onizleme(0.12F, 0.28F, 0.45F);
		k.yuva(1, FIRILDAK).onizleme(0.08F, 0.2F, 0.4F);
		k.yuva(2, ELLE_GONDERME).onizleme(0.08F, 0.18F, 0.45F);
		k.yuva(3, ZIPLAYIP_KALDIRMA).onizleme(0.1F, 0.2F, 0.45F);
		k.geriCagirma(DANS);
	}

	// --- Ağ -------------------------------------------------------------------------------------------------------------

	static MeshDefinition ag() {
		MeshDefinition ag = MinikIskelet.govde();
		PartDefinition kok = ag.getRoot();
		PartDefinition kafa = kok.getChild("kafa");
		// Saç: kafayı saran kabuk (önde kakül), yanaklarda iki perçem, arkada bele inen iki parçalı saç
		MinikIskelet.sacKabugu(kafa, 64, 0);
		kafa.addOrReplaceChild("sag_percem", CubeListBuilder.create().texOffs(120, 0).addBox(-0.75F, 0, -1, 1.5F, 4.5F, 2),
				PartPose.offsetAndRotation(-4.75F, -5.2F, -2.1F, 0, 0, 0.06F));
		kafa.addOrReplaceChild("sol_percem", CubeListBuilder.create().texOffs(120, 0).mirror().addBox(-0.75F, 0, -1, 1.5F, 4.5F, 2),
				PartPose.offsetAndRotation(4.75F, -5.2F, -2.1F, 0, 0, -0.06F));
		PartDefinition sacArka = kafa.addOrReplaceChild("sac_arka", CubeListBuilder.create().texOffs(98, 0).addBox(-4.5F, 0, 0, 9, 6, 1.5F),
				PartPose.offsetAndRotation(0, -4.6F, 4.2F, 0.08F, 0, 0));
		sacArka.addOrReplaceChild("sac_arka2", CubeListBuilder.create().texOffs(98, 8).addBox(-4, 0, 0, 8, 4, 1.5F),
				PartPose.offsetAndRotation(0, 5.8F, 0.05F, 0.05F, 0, 0));
		// Şapka: geniş kenar (artı biçimli iki kutu), kafayı örten taç, dibinde koyu bant ve önde altın toka; üstünde her biri
		// bir öncekine göre yana yatan katlar, ucu yana-aşağı sarkar
		CubeDeformation kisa = new CubeDeformation(0, -0.03F, 0);
		PartDefinition sapka = kafa.addOrReplaceChild("sapka", CubeListBuilder.create()
				.texOffs(0, 32).addBox(-8, -0.5F, -6, 16, 1, 12)
				.texOffs(0, 45).addBox(-6, -0.5F, -8, 12, 1, 16, kisa)
				.texOffs(64, 13).addBox(-5, -3, -4.75F, 10, 3, 9.5F)
				.texOffs(64, 26).addBox(-5, -1.7F, -4.75F, 10, 1.5F, 9.5F, new CubeDeformation(0.25F))
				.texOffs(118, 38).addBox(-1.5F, -2.25F, -5.55F, 3, 2.5F, 0.5F), PartPose.offsetAndRotation(0, -7.1F, 0, -0.06F, 0, 0.12F));
		PartDefinition kat2 = sapka.addOrReplaceChild("sapka2", CubeListBuilder.create().texOffs(56, 38).addBox(-3.5F, -3, -3.25F, 7, 3, 6.5F),
				PartPose.offsetAndRotation(0, -2.9F, 0.3F, -0.1F, 0, 0.12F));
		PartDefinition kat3 = kat2.addOrReplaceChild("sapka3", CubeListBuilder.create().texOffs(84, 38).addBox(-2.25F, -2.5F, -2, 4.5F, 2.5F, 4),
				PartPose.offsetAndRotation(0, -2.8F, 0.2F, -0.12F, 0, 0.35F));
		PartDefinition kat4 = kat3.addOrReplaceChild("sapka4", CubeListBuilder.create().texOffs(102, 38).addBox(-1.25F, -2.5F, -1.25F, 2.5F, 2.5F, 2.5F),
				PartPose.offsetAndRotation(0, -2.3F, 0, 0, 0, 0.6F));
		kat4.addOrReplaceChild("sapka_uc", CubeListBuilder.create().texOffs(112, 38).addBox(-0.75F, -2, -0.75F, 1.5F, 2, 1.5F),
				PartPose.offsetAndRotation(0, -2.3F, 0, 0, 0, 0.7F));
		MinikIskelet.kapaklar(kafa, 120, 55);

		PartDefinition govde = kok.getChild("govde");
		// Yaprak yaka ve göğüste V biçimli yeşil yaprak (düzlem)
		govde.addOrReplaceChild("yaka", CubeListBuilder.create().texOffs(56, 48).addBox(-4, -0.5F, -2.5F, 8, 1, 5, new CubeDeformation(0.2F)), PartPose.ZERO);
		govde.addOrReplaceChild("yaprak", CubeListBuilder.create().texOffs(82, 48).addBox(-2, 0, 0, 4, 3, 0, KUZEY), PartPose.offset(0, 0.6F, -2.2F));
		// Etek ve altında daha geniş fırfır (adımla açılır)
		PartDefinition etek = govde.addOrReplaceChild("etek", CubeListBuilder.create().texOffs(90, 46).addBox(-4, 0, -2.75F, 8, 2.5F, 5.5F), PartPose.offset(0, 5.2F, 0));
		etek.addOrReplaceChild("firfir", CubeListBuilder.create().texOffs(64, 55).addBox(-4.5F, 0, -3.25F, 9, 1, 6.5F), PartPose.offset(0, 2.3F, 0));
		// Kollar: omuzda kabarık, bilekte fırfır
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.getChild(sol ? "sol_kol" : "sag_kol");
			float x = sol ? -0.5F : -2.5F;
			String yan = sol ? "sol" : "sag";
			kol.addOrReplaceChild(yan + "_kabarik", (sol ? CubeListBuilder.create().mirror() : CubeListBuilder.create()).texOffs(96, 55)
					.addBox(x, -1.5F, -1.5F, 3, 2.5F, 3, new CubeDeformation(0.25F)), PartPose.ZERO);
			kol.addOrReplaceChild(yan + "_firfir", (sol ? CubeListBuilder.create().mirror() : CubeListBuilder.create()).texOffs(108, 55)
					.addBox(x, 2.2F, -1.5F, 3, 1, 3, new CubeDeformation(0.3F)), PartPose.ZERO);
		}

		// Elde: ucu kıvrık sarmaşık değnek, kıvrımın üstünde yıldız
		MinikIskelet.elde(kok, "silah", PeriCadisiModeli::degnek, PartPose.offsetAndRotation(MinikIskelet.EL_X, MinikIskelet.EL_Y, 0, DEGNEK_X, 0, DEGNEK_Z));
		yildizEkle(kok.getChild("sag_kol").getChild("sag_silah"));
		yildizEkle(kok.getChild("sol_kol").getChild("sol_silah"));
		return ag;
	}

	/** Sarmaşık değnek, tutuş noktasına göre: sap yukarı (−y) 10, aşağı 2 piksel; tepede sağa kıvrılıp aşağı dönen kıvrım. */
	private static void degnek(CubeListBuilder b) {
		b.texOffs(124, 13).addBox(-0.5F, -10, -0.5F, 1, 12, 1)
				.texOffs(110, 14).addBox(0.5F, -10, -0.5F, 2.5F, 1, 1)
				.texOffs(117, 14).addBox(2, -9, -0.5F, 1, 2, 1);
	}

	/** Kıvrımın üstünde dönen altın yıldız ({@code yildiz}: çapraz iki düzlem 3x3). */
	private static void yildizEkle(PartDefinition silah) {
		silah.addOrReplaceChild("yildiz", CubeListBuilder.create()
				.texOffs(110, 17).addBox(-1.5F, -1.5F, 0, 3, 3, 0, KUZEY)
				.texOffs(114, 17).addBox(0, -1.5F, -1.5F, 0, 3, 3, BATI), PartPose.offset(1.2F, -11.6F, 0));
	}

	/** Birinci şahıs: kısa mor kol, elde değnek; sap ekranın içine, yıldız sağ üstte. */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition ag = MinikIskelet.birinciSahisKoluAgi();
		MinikIskelet.elde(ag.getRoot(), "silah", PeriCadisiModeli::degnek,
				PartPose.offsetAndRotation(MinikIskelet.BIRINCI_EL_X, MinikIskelet.BIRINCI_EL_Y, 0, 2.0F, 0.5F, 0));
		yildizEkle(ag.getRoot().getChild("sag_kol").getChild("sag_silah"));
		yildizEkle(ag.getRoot().getChild("sol_kol").getChild("sol_silah"));
		return MinikIskelet.katman(ag);
	}

	// --- Klipler (çizelge 0..1; süre veriden) ---------------------------------------------------------------------------
	// Değneğin doğrultusu φ = kol + değnek açısı (0 = dik yukarı, +90 = öne yatay). Tabanda tutan kol −14,3°, değnek +14,3°.
	// Kol a, değnek φ için ekler: kol = a + 14,3, değnek = φ − a − 14,3.

	/** Düz vuruş: değneği omzunun üstüne kurar (%10), hedefe sallar (%18), boş eli süsler, hafifçe seker. */
	public static final Klip DEGNEK_SALLAMA = Klip.ozel("degnek_sallama", AnimationDefinition.Builder.withLength(1)
			// a: −120 (φ −30) → −70 (φ +75)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -105.7F, 0, 14), kd(0.18F, -55.7F, -8, 0), k(0.4F, -40.7F, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.1F, 75.7F, 0, 0), kd(0.18F, 130.7F, 0, 0), k(0.4F, 90, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -20, 0, -30), k(0.18F, -60, 0, -50), k(0.4F, -30, 0, -30), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -4, 16, 0), kd(0.18F, 6, -12, 0), k(0.45F, 2, -4, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, 0.8F * PX, 0), p(0.25F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, -6, -10, -6), k(0.18F, 4, 8, 4), k(0.5F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, -24, 0, 0), k(0.3F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Q: değneği arkaya kurar (%12), bir ayağı önde öne hamleyle uzatır (%28 = gecikme), bekler, toparlanır. */
	public static final Klip DEGNEK_UZATMA = Klip.ozel("degnek_uzatma", AnimationDefinition.Builder.withLength(1)
			// a: −30 (φ −50) → −92 (φ +92)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -15.7F, 0, 12), kd(0.28F, -77.7F, -10, 0), k(0.45F, -75.7F, -10, 0), k(0.8F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.12F, -34.3F, 0, 0), kd(0.28F, 169.7F, 0, 0), k(0.45F, 166.7F, 0, 0), k(0.8F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -50, 0, -20), kd(0.28F, 40, 0, -30), k(0.45F, 36, 0, -28), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -8, 18, 0), kd(0.28F, 16, -10, 0), k(0.45F, 14, -10, 0), k(0.8F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, 0, 0.8F * PX), p(0.28F, 0, -0.8F * PX, -1.4F * PX), p(0.45F, 0, -0.8F * PX, -1.4F * PX),
					p(0.8F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, -8, -12, 0), k(0.28F, -8, 8, 0), k(0.5F, -6, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, 10, 0, 0), kd(0.28F, -45, 0, 0), k(0.45F, -42, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.28F, 30, 0, 0), k(0.45F, 28, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** W: değnek başının üstünde, kendi çevresinde bir tam tur döner (%0-15), %20'de değnekle hedefi gösterir, toparlanır. */
	public static final Klip FIRILDAK = Klip.ozel("firildak", AnimationDefinition.Builder.withLength(1)
			// dönüşte a −165 (φ 0); gösteriş a −80 (φ +85)
			.addAnimation(Klip.KOK, don(kd(0, 0, 0, 0), kd(0.07F, 0, -180, 0), kd(0.14F, 0, -340, 0), k(0.2F, 6, -360, 0), k(0.45F, 4, -360, 0), k(1, 0, -360, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.07F, 0, 1.2F * PX, 0), p(0.16F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.06F, -150.7F, 0, 10), k(0.14F, -150.7F, 0, 10), kd(0.2F, -65.7F, -6, 0), k(0.45F, -62.7F, -6, 0),
					k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.06F, 150.7F, 0, 0), k(0.14F, 150.7F, 0, 0), kd(0.2F, 150.7F, 0, 0), k(0.45F, 145, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.07F, -20, 0, -70), k(0.14F, -20, 0, -70), k(0.2F, 10, 0, -30), k(0.5F, 0, 0, -10), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.07F, -14, 0, 8), k(0.14F, -14, 0, -8), k(0.2F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.07F, -30, 0, 0), k(0.16F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * E: değneği öne uzatıp göğsünün önünden (%8) yana doğru geniş bir yay çizerek süpürür (%18: "git!", peri gider), boş
	 * kolu öbür yana açılır; gövde süpürüşle döner.
	 */
	public static final Klip ELLE_GONDERME = Klip.ozel("elle_gonderme", AnimationDefinition.Builder.withLength(1)
			// a −90, φ +90 (değnek öne yatay); süpürüş y −45 → +55
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, -75.7F, -45, 0), kd(0.18F, -75.7F, 55, 0), k(0.45F, -70.7F, 50, 0), k(0.8F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.08F, 165.7F, 0, 0), k(0.18F, 165.7F, 0, 0), k(0.45F, 160, 0, 0), k(0.8F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -20, 0, 10), kd(0.18F, -40, 0, -70), k(0.45F, -36, 0, -64), k(0.8F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, -4, 18, 0), kd(0.18F, 8, -22, 0), k(0.45F, 6, -20, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.08F, -6, -10, 0), k(0.18F, -8, 16, 6), k(0.5F, -6, 14, 4), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.18F, -22, 0, 8), k(0.5F, -18, 0, 6), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.18F, 12, 0, -4), k(0.5F, 10, 0, -4), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** R: çömelir (%10), sıçrayıp iki kolunu V biçiminde göğe açar (%20; değnek dik), havada süzülür, konar (%55). */
	public static final Klip ZIPLAYIP_KALDIRMA = Klip.ozel("ziplayip_kaldirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.1F, 0, -1.4F * PX, 0), p(0.2F, 0, 2.6F * PX, 0), p(0.4F, 0, 2.2F * PX, 0), p(0.55F, 0, -0.6F * PX, 0),
					p(0.7F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, 14, 0, 0), k(0.2F, -10, 0, 0), k(0.45F, -6, 0, 0), k(0.6F, 6, 0, 0), k(1, 0, 0, 0)))
			// a: −165 (φ 0)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, 20, 0, 10), kd(0.2F, -150.7F, 0, 28), k(0.45F, -145.7F, 0, 30), k(0.7F, -20, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.1F, -20, 0, 0), kd(0.2F, 150.7F, 0, -28), k(0.45F, 145.7F, 0, -30), k(0.7F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, 20, 0, -10), kd(0.2F, -160, 0, -30), k(0.45F, -155, 0, -32), k(0.7F, -20, 0, -6), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 12, 0, 0), k(0.2F, -22, 0, 0), k(0.45F, -18, 0, 0), k(0.7F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.1F, -30, 0, 6), k(0.2F, 12, 0, 10), k(0.45F, 20, 0, 8), k(0.6F, -20, 0, 4), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.1F, -30, 0, -6), k(0.2F, 30, 0, -10), k(0.45F, 40, 0, -8), k(0.6F, -20, 0, -4), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Geri çağırma (döngülü): ayaktan ayağa seker, gövde sağa sola sallanır, değnek başının üstünde yay çizer. */
	public static final Klip DANS = Klip.ozel("dans", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 14), k(0.25F, 0, 25, 0), k(0.5F, 0, 0, -14), k(0.75F, 0, -25, 0), k(1, 0, 0, 14)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.125F, 0, 1.5F * PX, 0), p(0.25F, 0, 0, 0), p(0.375F, 0, 1.5F * PX, 0), p(0.5F, 0, 0, 0),
					p(0.625F, 0, 1.5F * PX, 0), p(0.75F, 0, 0, 0), p(0.875F, 0, 1.5F * PX, 0), p(1, 0, 0, 0)))
			// a −150, φ −20 → +20
			.addAnimation("sag_kol", don(k(0, -135.7F, 0, 10), k(0.5F, -135.7F, 0, 24), k(1, -135.7F, 0, 10)))
			.addAnimation("sag_silah", don(k(0, 115.7F, 0, 20), k(0.5F, 155.7F, 0, -20), k(1, 115.7F, 0, 20)))
			.addAnimation("sol_kol", don(k(0, -40, 0, -30), k(0.5F, -10, 0, -80), k(1, -40, 0, -30)))
			.addAnimation("kafa", don(k(0, -8, 0, -10), k(0.5F, -8, 0, 10), k(1, -8, 0, -10)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.125F, -45, 0, 10), k(0.25F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.5F, 0, 0, 0), k(0.625F, -45, 0, -10), k(0.75F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	// --- Sürekli hareket ------------------------------------------------------------------------------------------------

	/** Şapka katları ve ucu sallanır, arka saç sarkar ve savrulur, yıldız döner, etek ve fırfır adımla açılır. */
	static final class Govde extends MinikModel {
		private final ModelPart[] katlar = new ModelPart[4], sac = new ModelPart[2];
		private final ModelPart etek, firfir, sagPercem, solPercem;
		private final ModelPart[] yildiz = new ModelPart[2];

		Govde(ModelPart kok) {
			super(kok);
			katlar[0] = kafa.getChild("sapka").getChild("sapka2");
			katlar[1] = katlar[0].getChild("sapka3");
			katlar[2] = katlar[1].getChild("sapka4");
			katlar[3] = katlar[2].getChild("sapka_uc");
			sac[0] = kafa.getChild("sac_arka");
			sac[1] = sac[0].getChild("sac_arka2");
			sagPercem = kafa.getChild("sag_percem");
			solPercem = kafa.getChild("sol_percem");
			etek = govde.getChild("etek");
			firfir = etek.getChild("firfir");
			yildiz[0] = sagKol.getChild("sag_silah").getChild("yildiz");
			yildiz[1] = solKol.getChild("sol_silah").getChild("yildiz");
		}

		@Override
		protected void minikPoz(AvatarRenderState s) {
			float hiz = Math.min(1, s.walkAnimationSpeed), dur = 1 - hiz, t = s.ageInTicks;
			float adim = s.walkAnimationPos * ADIM_SIKLIGI * 0.6662F;
			// Şapka: katlar yürürken arkaya yatıp sallanır, sarkan uç en çok
			for (int i = 0; i < katlar.length; i++) {
				float g = 0.4F + 0.35F * i;
				katlar[i].xRot += -hiz * 0.06F * g + Mth.sin(adim * 2 - i * 0.7F) * 0.06F * g * hiz + Mth.sin(t * 0.07F - i * 0.6F) * 0.02F * g * dur;
				katlar[i].zRot += Mth.cos(adim - i * 0.7F) * 0.08F * g * hiz + Mth.sin(t * 0.05F - i * 0.8F) * 0.04F * g * dur;
			}
			// Saç: arka saç sarkar ve savrulur; perçemler adımla sallanır
			sarkit(sac, kafa, s, 0.5F, 1);
			float percem = Mth.cos(adim * 2) * 0.08F * hiz + Mth.sin(t * 0.08F) * 0.02F * dur;
			sagPercem.xRot += -kafa.xRot * 0.6F + percem;
			solPercem.xRot += -kafa.xRot * 0.6F - percem;
			// Yıldız döner ve parıldar
			for (ModelPart y : yildiz) NesneParcalari.kivilcimCanlandir(y, t * 0.5F);
			// Etek ve fırfır: öne çıkan bacakla açılır
			float acik = Math.abs(sagBacak.xRot - solBacak.xRot);
			etek.xRot = acik * 0.1F;
			etek.zScale = 1 + acik * 0.1F;
			firfir.zScale = 1 + acik * 0.06F;
		}
	}
}
