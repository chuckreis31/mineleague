package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.MinikTopcu;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.MinikIskelet;
import com.kuzencraft.sampiyonlar.client.model.MinikModel;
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
import net.minecraft.world.entity.HumanoidArm;

/**
 * Minik Topçu (minik): çilli ufaklık topçu. Ortak minik iskelet + deri pilot başlığı (kubbe, ense ve yan kapakları), alında
 * iri mavi camlı pirinç gözlük, başlığın altından yana-arkaya sivri kulaklar, ensede turuncu saç perçemi, boynunda arkaya
 * uçuşan iki uçlu turuncu atkı, zeytin yeşili tulum (askılar, kemer, gülle torbası), turuncu eldivenler; elde boyundan uzun
 * pirinç top (modelin parçası; namlu elin dışında, yan kulptan tutulur). Doku {@code araclar/model/minik_topcu.py}.
 * <p>Duruşta top kalça yanında, ağzı öne-aşağı; atışlarda omza alınır (bazuka gibi, namlu omzun üstünde, kuyruğu arkada).
 * Klipler (süreleri {@code lol/sampiyonlar/minik_topcu.json → mcKlipSuresi}):
 * <ul>
 *   <li>{@link #TOP_ATISI} düz vuruş: topu omza alıp ateş, ağız yukarı teper, gövde geri sarsılır (atış %16).</li>
 *   <li>{@link #HIZLI_ATES} Q: namluyu göğe kaldırıp üç hızlı kutlama atışı, boş el yumruk sallar.</li>
 *   <li>{@link #ROKET_ZIPLAMA} W: çömelip namluyu yere çevirir, %25'te (yeteneğin gecikmesi) ateşle havaya fırlar, dizler
 *       karında, inişte çöker.</li>
 *   <li>{@link #BOMBA_ATMA} E: boş el kemerden fitilli bombayı alıp tepeden fırlatır (%32; saldırı hazırlığı).</li>
 *   <li>{@link #DEV_ATIS} R: ayaklar açık, boş el hedefi gösterir, %25'te (gecikme) dev atış: geri kayar, gövde arkaya savrulur.</li>
 *   <li>{@link #OTURUS} geri çağırma (döngülü): yere oturur, topu yanına dikip başını ona yaslar, gözleri kapalı.</li>
 * </ul>
 * Sürekli hareket ({@link Govde}): atkı uçları yürürken / sıçrarken arkaya uçuşur, perçem ve kulaklar seğirir, ağır topu
 * tutan kol az sallanır.
 */
@ModelSahibi(MinikTopcu.class)
public final class MinikTopcuModeli extends ModelTanimi {
	/** Konum ofsetleri minikte {@link MinikIskelet#KONUM_OLCEGI} ile küçülür: piksel yazmak için bu çarpanla yaz. */
	private static final float PX = 1 / MinikIskelet.KONUM_OLCEGI;
	private static final Set<Direction> GUNEY = EnumSet.of(Direction.SOUTH);
	/** Topun eldeki taban duruşu (kol kemiğine göre, derece): namlu öne-aşağı ~8°. Klip açıları buna eklenir. */
	private static final float TOP_X = 22;

	@Override
	public void kur(ModelKurucu k) {
		k.minik(ag(), Govde::new).boy(1.4F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(TOP_ATISI).onizleme(0.1F, 0.16F, 0.4F);
		k.yuva(0, HIZLI_ATES).onizleme(0.2F, 0.38F, 0.7F);
		k.yuva(1, ROKET_ZIPLAMA).onizleme(0.18F, 0.4F, 0.84F);
		k.yuva(2, BOMBA_ATMA).onizleme(0.2F, 0.32F, 0.5F);
		k.yuva(3, DEV_ATIS).onizleme(0.2F, 0.27F, 0.5F);
		k.geriCagirma(OTURUS);
	}

	// --- Ağ -------------------------------------------------------------------------------------------------------------

	static MeshDefinition ag() {
		MeshDefinition ag = MinikIskelet.govde();
		PartDefinition kok = ag.getRoot();
		PartDefinition kafa = kok.getChild("kafa");
		// Deri pilot başlığı: başı üstten saran kep (alt kenarı kaşın hemen üstünde), üstte kubbe, ensede ve yanlarda kapaklar.
		// Kep ve kubbe artı biçimli iki kutu (köşeler oyuk: yuvarlak deri başlık, kova gibi durmasın); ikinci kutu dikeyde
		// milim kısa ki üst / alt yüzler çakışıp titremesin.
		CubeDeformation kisa = new CubeDeformation(0, -0.03F, 0);
		kafa.addOrReplaceChild("baslik", CubeListBuilder.create()
				.texOffs(64, 0).addBox(-5, -8.5F, -4, 10, 3, 8)
				.texOffs(80, 40).addBox(-4.5F, -8.5F, -4.5F, 9, 3, 9, kisa)
				.texOffs(64, 12).addBox(-4, -9.5F, -3, 8, 1, 6)
				.texOffs(80, 52).addBox(-3.5F, -9.5F, -3.5F, 7, 1, 7, kisa)
				.texOffs(96, 12).addBox(-4.5F, -5.5F, 4, 9, 3, 1)
				.texOffs(104, 0).addBox(-5.5F, -5.5F, 0.5F, 1, 3, 3)
				.texOffs(104, 0).mirror().addBox(4.5F, -5.5F, 0.5F, 1, 3, 3), PartPose.ZERO);
		// Gözlük: alında iki iri mercek + köprü
		kafa.addOrReplaceChild("gozluk", CubeListBuilder.create()
				.texOffs(112, 0).addBox(-4.2F, -8.2F, -5.5F, 3, 2.5F, 1)
				.texOffs(112, 0).mirror().addBox(1.2F, -8.2F, -5.5F, 3, 2.5F, 1)
				.texOffs(120, 0).addBox(-1.25F, -7.5F, -5.1F, 2.5F, 1, 1), PartPose.ZERO);
		// Sivri kulaklar: başlığın altından yana, arkaya ve yukarı
		kafa.addOrReplaceChild("sag_kulak", CubeListBuilder.create()
				.texOffs(112, 6).addBox(-3, -1, -0.5F, 3, 2, 1)
				.texOffs(120, 6).addBox(-4.5F, -1.6F, -0.5F, 2, 1, 1), PartPose.offsetAndRotation(-4.4F, -4.2F, -0.6F, 0, 0.45F, 0.35F));
		kafa.addOrReplaceChild("sol_kulak", CubeListBuilder.create()
				.texOffs(112, 6).mirror().addBox(0, -1, -0.5F, 3, 2, 1)
				.texOffs(120, 6).mirror().addBox(2.5F, -1.6F, -0.5F, 2, 1, 1), PartPose.offsetAndRotation(4.4F, -4.2F, -0.6F, 0, -0.45F, -0.35F));
		// Ensede turuncu saç perçemi (başlığın altından arkaya fışkırır)
		kafa.addOrReplaceChild("percem", CubeListBuilder.create().texOffs(116, 12).addBox(-1.5F, -1, 0, 3, 2, 3),
				PartPose.offsetAndRotation(0, -4.6F, 4.4F, 0.35F, 0, 0));
		MinikIskelet.kapaklar(kafa, 96, 20);

		PartDefinition govde = kok.getChild("govde");
		govde.addOrReplaceChild("kemer", CubeListBuilder.create().texOffs(64, 27).addBox(-3.5F, 4.5F, -2, 7, 1, 4, new CubeDeformation(0.22F)), PartPose.ZERO);
		// Sol kalçada gülle torbası
		govde.addOrReplaceChild("torba", CubeListBuilder.create().texOffs(88, 27).addBox(-1.5F, 0, -1, 3, 2, 2),
				PartPose.offsetAndRotation(2.2F, 5.1F, -2.3F, 0, -0.35F, 0));
		// Atkı: boyna sarılı, arkada iki ucu uçuşur
		PartDefinition atki = govde.addOrReplaceChild("atki", CubeListBuilder.create().texOffs(64, 20).addBox(-4, -0.6F, -2.5F, 8, 1.5F, 5), PartPose.ZERO);
		atki.addOrReplaceChild("atki_uc", CubeListBuilder.create().texOffs(106, 20).addBox(-1, 0, 0, 2, 6, 0, GUNEY),
				PartPose.offsetAndRotation(-1.1F, 0.4F, 2.55F, 0.25F, 0, 0.12F));
		atki.addOrReplaceChild("atki_uc2", CubeListBuilder.create().texOffs(106, 20).addBox(-1, 0, 0, 2, 6, 0, GUNEY),
				PartPose.offsetAndRotation(1.0F, 0.4F, 2.6F, 0.35F, 0, -0.2F));

		// Elde: pirinç top (ana elde) ve E'de boş eldeki bomba
		MinikIskelet.elde(kok, "silah", MinikTopcuModeli::top,
				PartPose.offsetAndRotation(MinikIskelet.EL_X, MinikIskelet.EL_Y, 0, TOP_X * Mth.DEG_TO_RAD, 0, 0));
		MinikIskelet.elde(kok, "bomba", MinikTopcuModeli::bomba, PartPose.offset(MinikIskelet.EL_X, MinikIskelet.EL_Y + 0.8F, -0.3F));
		return ag;
	}

	/**
	 * Top, tutuş noktasına göre: namlu ekseni elin 2,5 piksel dışında (−x), öne (−z) 15, arkaya 7 piksel; yan kulp ele uzanır.
	 * Ağızda genişleyen halka, iki bilezik, üstte gez, arkada şişkin kuyruk ve kapak.
	 */
	private static void top(CubeListBuilder b) {
		b.texOffs(0, 32).addBox(-4, -1.5F, -13, 3, 3, 17)                              // namlu
				.texOffs(40, 32).addBox(-4.5F, -2, -15, 4, 4, 2)                         // ağız halkası
				.texOffs(52, 32).addBox(-4.5F, -2, 4, 4, 4, 3)                           // kuyruk (hazne)
				.texOffs(40, 40).addBox(-4, -1.5F, -9, 3, 3, 1, new CubeDeformation(0.3F))   // ön bilezik
				.texOffs(40, 40).addBox(-4, -1.5F, 0.5F, 3, 3, 1, new CubeDeformation(0.3F)) // arka bilezik
				.texOffs(48, 40).addBox(-1.5F, -0.5F, -0.5F, 1.5F, 1, 1)                  // yan kulp
				.texOffs(54, 40).addBox(-3, -2.5F, -12.5F, 1, 1, 2)                      // gez
				.texOffs(60, 40).addBox(-3.5F, -1, 7, 2, 2, 1);                          // kuyruk kapağı
	}

	/** E'de boş eldeki küçük fitilli bomba. */
	private static void bomba(CubeListBuilder b) {
		b.texOffs(68, 32).addBox(-1, -1, -1, 2, 2, 2)
				.texOffs(76, 32).addBox(-0.5F, -2, -0.5F, 1, 1, 1);
	}

	/** Birinci şahıs: kısa kol, elde top; namlu kol doğrultusunda ekranın içine uzanır (nişangâhı kapatmasın). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition ag = MinikIskelet.birinciSahisKoluAgi();
		MinikIskelet.elde(ag.getRoot(), "silah", MinikTopcuModeli::top,
				PartPose.offsetAndRotation(MinikIskelet.BIRINCI_EL_X, MinikIskelet.BIRINCI_EL_Y, 0, 1.25F, 0, 0));
		return MinikIskelet.katman(ag);
	}

	// --- Klipler (çizelge 0..1; süre veriden) ---------------------------------------------------------------------------
	// Kol ve top açıları tabana (kol −14°, top 22°) eklenen ofsetler; araclar/poz hesabıyla bulundu (namlu omzun üstünde,
	// el kulpta, namlu kafaya girmez). OMUZ: atış duruşu; HAVA: namlu göğe; ASAGI: namlu yere (sıçrama); DIK: oturuşta yanda dik.

	private static final float[] OMUZ_KOL = {-21, 10, 71}, OMUZ_TOP = {11, -14, 6};
	private static final float[] HAVA_KOL = {-46, 25, 66}, HAVA_TOP = {27, -16, 18};
	private static final float[] ASAGI_KOL = {37, -39, 35}, ASAGI_TOP = {33, -77, -18};
	private static final float[] DIK_KOL = {-43, 21, 14}, DIK_TOP = {-32, 29, 32};

	/** Düz vuruş: topu omza alır, ateş (%16): ağız yukarı teper, gövde ve kafa geri sarsılır, boş kol dengeye açılır. */
	public static final Klip TOP_ATISI = Klip.ozel("top_atisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, OMUZ_KOL[0], OMUZ_KOL[1], OMUZ_KOL[2]), k(0.16F, OMUZ_KOL[0] - 12, OMUZ_KOL[1], OMUZ_KOL[2]),
					k(0.32F, OMUZ_KOL[0], OMUZ_KOL[1], OMUZ_KOL[2]), k(0.62F, OMUZ_KOL[0], OMUZ_KOL[1], OMUZ_KOL[2]), k(0.88F, -10, 5, 10), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.1F, OMUZ_TOP[0], OMUZ_TOP[1], OMUZ_TOP[2]), k(0.16F, OMUZ_TOP[0] - 22, OMUZ_TOP[1], OMUZ_TOP[2]),
					k(0.32F, OMUZ_TOP[0], OMUZ_TOP[1], OMUZ_TOP[2]), k(0.62F, OMUZ_TOP[0], OMUZ_TOP[1], OMUZ_TOP[2]), k(0.88F, 5, -8, 5), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, 15, 0, -30), k(0.18F, 45, 0, -55), k(0.4F, 20, 0, -30), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, 2, 0, 0), k(0.17F, -9, 0, 0), k(0.35F, -2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.1F, 0, 0, 0), p(0.17F, 0, 0, 1.4F * PX), p(0.45F, 0, 0, 0.6F * PX), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 4, -8, 8), k(0.17F, -12, -8, 8), k(0.4F, 2, -6, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.17F, 18, 0, 0), k(0.5F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("atki_uc", don(k(0, 0, 0, 0), k(0.17F, 45, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("atki_uc2", don(k(0, 0, 0, 0), k(0.19F, 40, 0, 0), k(0.6F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Q: namluyu göğe kaldırır, üç hızlı kutlama atışı (%20, %38, %56), boş el yumruk sallar, baş yukarı. */
	public static final Klip HIZLI_ATES = Klip.ozel("hizli_ates", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, HAVA_KOL[0], HAVA_KOL[1], HAVA_KOL[2]),
					k(0.2F, HAVA_KOL[0] - 10, HAVA_KOL[1], HAVA_KOL[2]), k(0.29F, HAVA_KOL[0], HAVA_KOL[1], HAVA_KOL[2]),
					k(0.38F, HAVA_KOL[0] - 10, HAVA_KOL[1], HAVA_KOL[2]), k(0.47F, HAVA_KOL[0], HAVA_KOL[1], HAVA_KOL[2]),
					k(0.56F, HAVA_KOL[0] - 12, HAVA_KOL[1], HAVA_KOL[2]), k(0.7F, HAVA_KOL[0], HAVA_KOL[1], HAVA_KOL[2]), k(0.9F, -8, 4, 8), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.12F, HAVA_TOP[0], HAVA_TOP[1], HAVA_TOP[2]),
					k(0.2F, HAVA_TOP[0] - 14, HAVA_TOP[1], HAVA_TOP[2]), k(0.29F, HAVA_TOP[0], HAVA_TOP[1], HAVA_TOP[2]),
					k(0.38F, HAVA_TOP[0] - 14, HAVA_TOP[1], HAVA_TOP[2]), k(0.47F, HAVA_TOP[0], HAVA_TOP[1], HAVA_TOP[2]),
					k(0.56F, HAVA_TOP[0] - 16, HAVA_TOP[1], HAVA_TOP[2]), k(0.7F, HAVA_TOP[0], HAVA_TOP[1], HAVA_TOP[2]), k(0.9F, 5, -5, 4), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -150, 0, -12), k(0.27F, -170, 0, -18), k(0.38F, -150, 0, -12),
					k(0.5F, -172, 0, -18), k(0.7F, -150, 0, -12), k(0.9F, -20, 0, -5), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -22, -10, 0), k(0.7F, -18, -10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -6, 0, 0), k(0.2F, -9, 0, 0), k(0.38F, -9, 0, 0), k(0.56F, -10, 0, 0), k(0.75F, -4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.27F, 0, 0, 0), p(0.33F, 0, 1.2F * PX, 0), p(0.4F, 0, 0, 0), p(0.6F, 0, 0, 0),
					p(0.66F, 0, 1.2F * PX, 0), p(0.72F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("atki_uc", don(k(0, 0, 0, 0), k(0.3F, 30, 0, 0), k(0.6F, 35, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * W: çömelip namluyu yere çevirir (%22), %25'te ateşle havaya fırlar (dizler karında, boş kol göğe, atkı dalgalanır),
	 * %82'de iner ve çöker, kalkar. Sunucu sıçrayışı gecikmeden sonra başlatır.
	 */
	public static final Klip ROKET_ZIPLAMA = Klip.ozel("roket_ziplama", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.18F, 0, -1.6F * PX, 0), pd(0.25F, 0, -1.4F * PX, 0), p(0.36F, 0, 9 * PX, 0),
					p(0.6F, 0, 8 * PX, 0), pd(0.8F, 0, 0, 0), p(0.86F, 0, -1.6F * PX, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 12, 0, 0), k(0.3F, -10, 0, 0), k(0.55F, 6, 0, 0), k(0.8F, 0, 0, 0), k(0.86F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, ASAGI_KOL[0], ASAGI_KOL[1], ASAGI_KOL[2]), k(0.6F, ASAGI_KOL[0], ASAGI_KOL[1], ASAGI_KOL[2]),
					k(0.82F, 10, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.2F, ASAGI_TOP[0], ASAGI_TOP[1], ASAGI_TOP[2]), k(0.6F, ASAGI_TOP[0], ASAGI_TOP[1], ASAGI_TOP[2]),
					k(0.82F, 5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, 30, 0, -10), k(0.3F, -165, 0, -25), k(0.6F, -150, 0, -30), k(0.82F, -30, 0, -20), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.18F, -30, 0, 0), k(0.25F, -25, 0, 0), k(0.36F, -75, 0, 0), k(0.62F, -70, 0, 0),
					k(0.8F, -5, 0, 0), k(0.86F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.18F, 20, 0, 0), k(0.25F, 15, 0, 0), k(0.36F, -55, 0, 0), k(0.62F, -50, 0, 0),
					k(0.8F, 10, 0, 0), k(0.86F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 12, 0, 0), k(0.36F, -20, 0, 0), k(0.6F, -10, 0, 0), k(0.86F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("atki_uc", don(k(0, 0, 0, 0), k(0.36F, -40, 0, 0), k(0.6F, -55, 0, 0), k(0.86F, 40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("atki_uc2", don(k(0, 0, 0, 0), k(0.36F, -35, 0, 0), k(0.6F, -50, 0, 0), k(0.86F, 35, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("percem", don(k(0, 0, 0, 0), k(0.36F, -30, 0, 0), k(0.6F, -35, 0, 0), k(0.86F, 20, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** E: boş el kemerden bombayı alır (%14), tepeye kaldırır, öne fırlatır (%32: bomba elden çıkar), gövde döner. */
	public static final Klip BOMBA_ATMA = Klip.ozel("bomba_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, 20, 0, -8), k(0.24F, -165, 18, -22), k(0.34F, -70, -10, -5),
					k(0.5F, -50, -15, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 0, 10, 0), k(0.24F, -6, 22, 0), k(0.36F, 8, -18, 0), k(0.55F, 4, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 15, -12, 0), k(0.24F, -8, -20, 0), k(0.36F, 2, 15, 0), k(0.6F, 0, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.24F, -8, 0, 6), k(0.4F, -14, 0, 4), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.24F, -6, 0, 0), k(0.4F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.24F, 15, 0, 0), k(0.36F, -22, 0, 0), k(0.6F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.24F, -15, 0, 0), k(0.36F, 20, 0, 0), k(0.6F, 8, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * R: ayaklarını açıp topu omza alır, boş el hedefi gösterir (%20), %25'te dev atış: top ve kol teper, gövde arkaya
	 * savrulup geri kayar, boş kol arkaya fırlar; toparlanır.
	 */
	public static final Klip DEV_ATIS = Klip.ozel("dev_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, OMUZ_KOL[0], OMUZ_KOL[1], OMUZ_KOL[2]), k(0.24F, OMUZ_KOL[0] + 3, OMUZ_KOL[1], OMUZ_KOL[2]),
					k(0.28F, OMUZ_KOL[0] - 28, OMUZ_KOL[1], OMUZ_KOL[2]), k(0.5F, OMUZ_KOL[0] - 8, OMUZ_KOL[1], OMUZ_KOL[2]),
					k(0.7F, OMUZ_KOL[0], OMUZ_KOL[1], OMUZ_KOL[2]), k(0.9F, -10, 5, 10), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.18F, OMUZ_TOP[0], OMUZ_TOP[1], OMUZ_TOP[2]), k(0.28F, OMUZ_TOP[0] - 38, OMUZ_TOP[1], OMUZ_TOP[2]),
					k(0.5F, OMUZ_TOP[0] - 12, OMUZ_TOP[1], OMUZ_TOP[2]), k(0.7F, OMUZ_TOP[0], OMUZ_TOP[1], OMUZ_TOP[2]), k(0.9F, 5, -8, 5), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -95, -20, 0), k(0.24F, -95, -20, 0), k(0.3F, 50, 0, -65), k(0.55F, 30, 0, -40), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 8, 0, 0), k(0.24F, 9, 0, 0), k(0.3F, -18, 0, 0), k(0.55F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.18F, 0, -0.8F * PX, 0), pd(0.25F, 0, -0.8F * PX, 0), p(0.36F, 0, 0, 3.2F * PX),
					p(0.6F, 0, -0.3F * PX, 3.6F * PX), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.18F, -12, 0, 14), k(0.3F, -30, 0, 14), k(0.6F, -15, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.18F, 12, 0, -14), k(0.3F, 22, 0, -14), k(0.6F, 10, 0, -10), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 8, -8, 8), k(0.24F, 10, -8, 8), k(0.3F, -22, 0, 0), k(0.6F, -5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("atki_uc", don(k(0, 0, 0, 0), k(0.3F, 70, 0, 0), k(0.6F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("atki_uc2", don(k(0, 0, 0, 0), k(0.32F, 65, 0, 0), k(0.6F, 25, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("percem", don(k(0, 0, 0, 0), k(0.3F, 35, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Geri çağırma (döngülü): yere oturur, topu yanına dikip başını ona yaslar, gözleri kapalı; boş el dizde, ayak sallanır. */
	public static final Klip OTURUS = Klip.ozel("oturus", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, tasi(p(0, 0, -2.4F * PX, 0), p(1, 0, -2.4F * PX, 0)))
			.addAnimation("sag_bacak", don(k(0, -85, 10, 0), k(1, -85, 10, 0)))
			.addAnimation("sol_bacak", don(k(0, -85, -12, 0), k(0.5F, -70, -12, 0), k(1, -85, -12, 0)))
			.addAnimation("sag_kol", don(k(0, DIK_KOL[0], DIK_KOL[1], DIK_KOL[2]), k(1, DIK_KOL[0], DIK_KOL[1], DIK_KOL[2])))
			.addAnimation("sag_silah", don(k(0, DIK_TOP[0], DIK_TOP[1], DIK_TOP[2]), k(1, DIK_TOP[0], DIK_TOP[1], DIK_TOP[2])))
			.addAnimation("sol_kol", don(k(0, -40, 12, 0), k(0.5F, -36, 12, 0), k(1, -40, 12, 0)))
			.addAnimation("kafa", don(k(0, 8, 0, -14), k(0.5F, 14, 0, -18), k(1, 8, 0, -14)))
			.addAnimation("atki_uc", don(k(0, -10, 0, 0), k(1, -10, 0, 0)))
			.build());

	// --- Sürekli hareket ------------------------------------------------------------------------------------------------

	/** Atkı uçları, perçem, kulaklar; ağır topu tutan kol az sallanır; E'de boş eldeki bomba; geri çağırmada kapalı gözler. */
	static final class Govde extends MinikModel {
		private final ModelPart atkiUc, atkiUc2, percem, sagKulak, solKulak;

		Govde(ModelPart kok) {
			super(kok);
			ModelPart atki = govde.getChild("atki");
			atkiUc = atki.getChild("atki_uc");
			atkiUc2 = atki.getChild("atki_uc2");
			percem = kafa.getChild("percem");
			sagKulak = kafa.getChild("sag_kulak");
			solKulak = kafa.getChild("sol_kulak");
			eldeGoster("bomba", BOMBA_ATMA, 0.08F, 0.32F); // E: boş eldeki bomba (fırlatana dek)
		}

		@Override
		protected void minikPoz(AvatarRenderState s) {
			float hiz = Math.min(1, s.walkAnimationSpeed), dur = 1 - hiz, t = s.ageInTicks;
			float adim = s.walkAnimationPos * ADIM_SIKLIGI * 0.6662F;
			boolean sagEl = s.mainArm != HumanoidArm.LEFT;
			// Ağır top: tutan kolun salınımını ortak paydan da kıs (namlu yere sürtmesin)
			ModelPart tutan = sagEl ? sagKol : solKol;
			tutan.xRot = TUTAN_ACI + (tutan.xRot - TUTAN_ACI) * 0.4F;
			// Atkı uçları: duruşta hafif, yürürken arkaya kalkıp dalgalanır
			atkiUc.xRot += hiz * 0.95F + Mth.sin(t * 0.5F) * 0.12F * hiz + Mth.sin(t * 0.08F) * 0.05F * dur;
			atkiUc2.xRot += hiz * 0.85F + Mth.sin(t * 0.5F + 1.3F) * 0.14F * hiz + Mth.sin(t * 0.08F + 0.8F) * 0.05F * dur;
			atkiUc.zRot += Mth.sin(t * 0.3F) * 0.08F * hiz;
			// Perçem adımla zıplar; kulaklar ara sıra seğirir
			percem.xRot += Mth.cos(adim * 2) * 0.12F * hiz + Mth.sin(t * 0.1F) * 0.04F;
			float sag = seyrek(t * 0.05F), sol = seyrek(t * 0.05F + 2.4F);
			sagKulak.zRot += sag * 0.4F + Mth.cos(adim * 2) * 0.07F * hiz;
			solKulak.zRot -= sol * 0.4F + Mth.cos(adim * 2) * 0.07F * hiz;
			percem.yRot = Mth.sin(t * 0.06F) * 0.08F;
		}

		@Override
		protected boolean gozlerKapali(AvatarRenderState s) {
			return ((SampiyonRenderState) s).sampiyonlar$klip() == OTURUS;
		}
	}
}
