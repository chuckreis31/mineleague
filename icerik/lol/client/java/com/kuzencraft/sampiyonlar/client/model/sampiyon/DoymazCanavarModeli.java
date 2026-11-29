package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.olcek;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.o;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.DoymazCanavar;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.VarlikModeli;
import com.kuzencraft.sampiyonlar.client.model.YaratikParcalari;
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
 * Doymaz Canavar tam modeli (oyuncu modelinin yerine): boşluktan gelmiş, kambur, dikenli bir yaratık. Kalçadan öne eğilen
 * üç parçalı gövde (kalça, karın, göğüs + sırt kamburu ve iki kürek yumrusu), göğsün önünde alçak taşınan geniş kafa (kalın
 * kaş ve kemik yumruları, dört kehribar göz, boynuzlar, yanak dikenleri, öne taşan alt çene, iki sıra diş, iki azı), dikenli
 * omuz kasları ve uzun kollar (dirsek dikeni, pençeli el), geriye kıvrık (dijitigrad) bacaklar, kalın üç parçalı kuyruk ve
 * göğüs tepesinden kuyruğa inen yüzgeç-diken sırası. Gövde ~2,25 blok (dikenler biraz üstünde; vuruş kutusu yine
 * oyuncununki); ~105 kutu (çoğu küçük diken). Ziyafet yığınıyla büyüme ölçek özniteliğinden gelir ({@code DoymazCanavar.boyAyarla} →
 * {@code Attributes.SCALE}): çizici modeli, can çubuğu tepesini ve etiketi aynı oranda büyütür, modelde ek iş yok
 * (DoymazCanavarBuyumeTest ölçer).
 * <p>
 * Doku 128x128 ({@code araclar/model/doymaz_canavar.py}); kutuların doku yerleri aşağıdaki {@code U_*} sabitlerinde, betikteki
 * {@code YER} tablosuyla aynı.
 * <p>
 * Klipler (pençe, ısırık, kükreme, çökme ortak kitaplıktan, süreleri {@code lol/animasyon.json}; kendi kliplerinin süreleri
 * {@code lol/sampiyonlar/doymaz_canavar.json → mcKlipSuresi}; düz vuruş süresi saldırı aralığından). Kemik adları ortak
 * yaratık adları ({@code Klipler} yaratık bölümü):
 * <ul>
 *   <li>düz vuruş {@link Klipler#PENCE} (sağ pençe savurma) ve şampiyon sınıfının her ikinci vuruşta yolladığı özel 0
 *       {@link Klipler#ISIRIK} (kafa atıp ısırma); Keskin Dikenler doluyken vuruş özel 1 {@link #DIKEN_SAVURMA} (sırtını
 *       kabartıp öne silkinme);</li>
 *   <li>Q {@link #YARILMA}: doğrulup iki yumruğu yere indirir; iniş yarığın patladığı ana (gecikme 0,627 sn) denk;</li>
 *   <li>W {@link Klipler#KUKREME} (1,4 sn): soluk alıp çömelir, 0,5 sn'de (gecikme) kafayı öne atıp ağzını sonuna kadar açar, titrer;</li>
 *   <li>E {@link #KABARMA}: sırt dikenleri dikilip büyür (bilenir), gövde silkinir (etki anında);</li>
 *   <li>R {@link #ZIYAFET}: ağzı açık atılır, ilk üçte birde çene kapanır (gerçek hasar anı), başını kaldırıp yutar;</li>
 *   <li>geri çağırma {@link Klipler#COKME}: arka ayakları üstüne çöker, pençelerini yere dayar, başı eğik, ağır nefes (döngülü).</li>
 * </ul>
 * Sürekli hareket: nefes (göğüs, çene), kuyruk salınımı, kafa bakışı, ağır adımlı yürüme. Birinci şahısta pençeli ön kol.
 */
@ModelSahibi(DoymazCanavar.class)
public final class DoymazCanavarModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.tam(tanim(), Govde::new).boy(2.25F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(Klipler.PENCE);
		k.ozel(0, Klipler.ISIRIK);
		k.ozel(1, DIKEN_SAVURMA);
		k.yuva(0, YARILMA).onizleme(0.45F, 0.63F, 0.8F); // yumruklar 0,63'te iner
		k.yuva(1, Klipler.KUKREME);
		k.yuva(2, KABARMA);
		k.yuva(3, ZIYAFET).onizleme(0.15F, 0.25F, 0.45F); // çene 0,25'te kapanır
		k.geriCagirma(Klipler.COKME);
	}

	// --- Doku yerleri (u, v). Kutu ölçüleri addBox'ta; betikteki YER tablosu ikisini birlikte tutar (aynı olmalı). --------
	private static final int[] U_GOGUS = {0, 0}, U_KARIN = {58, 0}, U_KUYRUK3 = {102, 0}, U_DIKEN_UC = {122, 0};
	private static final int[] U_KALCA = {0, 23}, U_SIRT = {44, 23}, U_OMUZ = {78, 23}, U_BOYNUZ = {106, 23}, U_KUYRUK_UC = {114, 23};
	private static final int[] U_AYAK = {0, 39}, U_AYAK_TIRNAK = {24, 39}, U_TIRNAK = {32, 39}, U_UST_KOL = {38, 39}, U_ON_KOL = {62, 39};
	private static final int[] U_EL = {82, 39}, U_DIKEN_B = {118, 39};
	private static final int[] U_UYLUK = {0, 55}, U_BALDIR = {22, 55}, U_KUYRUK1 = {38, 55}, U_KUYRUK2 = {66, 55};
	private static final int[] U_DIKEN_O = {114, 55}, U_DIKEN_UC2 = {122, 55};
	private static final int[] U_YZ_TABAN = {0, 71}, U_YZ_ORTA = {16, 71}, U_YZ_UC = {28, 71}, U_YZK_TABAN = {34, 71}, U_YZK_ORTA = {46, 71}, U_KUREK = {52, 71};
	private static final int[] U_KAFA = {0, 92}, U_CENE = {44, 92}, U_KAS = {86, 92};
	private static final int[] U_UST_DIS = {0, 110}, U_ALT_DIS = {0, 113}, U_YAN_DIS = {20, 110}, U_YAN_DIS_ALT = {34, 110}, U_AZI = {48, 110};

	private static CubeListBuilder kup(int[] uv) {
		return CubeListBuilder.create().texOffs(uv[0], uv[1]);
	}

	/** Kemik diken türleri (ortak kurucu {@link YaratikParcalari#diken}): büyük 2x4x2 + 1x3x1, küçük 2x3x2 + 1x2x1. */
	private static final YaratikParcalari.Diken DIKEN_BUYUK = new YaratikParcalari.Diken(U_DIKEN_B[0], U_DIKEN_B[1], 2, 4, U_DIKEN_UC[0], U_DIKEN_UC[1], 1, 3, -3.6F);
	private static final YaratikParcalari.Diken DIKEN_KUCUK = new YaratikParcalari.Diken(U_DIKEN_O[0], U_DIKEN_O[1], 2, 3, U_DIKEN_UC2[0], U_DIKEN_UC2[1], 1, 2, -2.7F);
	/** Sırt yüzgeç-dikeni katları ({@link YaratikParcalari#katli}): büyük 9 piksel boy (2x3x6 + 2x3x4 + 1x3x2), küçük 6 (2x2x4 + 1x2x2 + 1x2x1). */
	private static final YaratikParcalari.Kat[] YUZGEC_BUYUK = {
			new YaratikParcalari.Kat(U_YZ_TABAN[0], U_YZ_TABAN[1], -1, -3, -3, 2, 3, 6),
			new YaratikParcalari.Kat(U_YZ_ORTA[0], U_YZ_ORTA[1], -1, -6, -1.2F, 2, 3, 4),
			new YaratikParcalari.Kat(U_YZ_UC[0], U_YZ_UC[1], -0.5F, -9, 0.6F, 1, 3, 2)};
	private static final YaratikParcalari.Kat[] YUZGEC_KUCUK = {
			new YaratikParcalari.Kat(U_YZK_TABAN[0], U_YZK_TABAN[1], -1, -2, -2, 2, 2, 4),
			new YaratikParcalari.Kat(U_YZK_ORTA[0], U_YZK_ORTA[1], -0.5F, -4, -0.6F, 1, 2, 2),
			new YaratikParcalari.Kat(U_DIKEN_UC2[0], U_DIKEN_UC2[1], -0.5F, -6, 0.6F, 1, 2, 1)};

	private static void diken(PartDefinition p, String ad, boolean buyuk, float x, float y, float z, float xr, float zr) {
		YaratikParcalari.diken(p, ad, buyuk ? DIKEN_BUYUK : DIKEN_KUCUK, x, y, z, xr, zr);
	}

	private static void yuzgec(PartDefinition p, String ad, boolean buyuk, float x, float y, float z, float xr) {
		YaratikParcalari.katli(p, ad, buyuk ? YUZGEC_BUYUK : YUZGEC_KUCUK, x, y, z, xr);
	}

	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		// Gövde: kalça (yerden 15 piksel) → karın → göğüs; her biri bir öncekine göre öne eğik (toplam ~35°); sırtta kambur
		PartDefinition kalca = kok.addOrReplaceChild("kalca", kup(U_KALCA).addBox(-6.5F, -3.5F, -4.5F, 13, 7, 9),
				PartPose.offsetAndRotation(0, 9, 3, 0.1F, 0, 0));
		PartDefinition karin = kalca.addOrReplaceChild("karin", kup(U_KARIN).addBox(-6, -9, -5, 12, 9, 10),
				PartPose.offsetAndRotation(0, -2.5F, -0.5F, 0.25F, 0, 0));
		PartDefinition gogus = karin.addOrReplaceChild("gogus", kup(U_GOGUS).addBox(-8.5F, -10, -6.5F, 17, 11, 12),
				PartPose.offsetAndRotation(0, -8, -0.5F, 0.25F, 0, 0));
		gogus.addOrReplaceChild("sirt", kup(U_SIRT).addBox(-6.5F, -9.5F, 4.5F, 13, 8, 4), PartPose.ZERO);
		// Kürek kası: kamburun arkasında iki yumru; aralarındaki oluktan yüzgeç-dikenler çıkar (arkadan düz duvar görünmesin)
		gogus.addOrReplaceChild("sag_kurek", kup(U_KUREK).addBox(-6.5F, -9, 8, 5, 6, 2), PartPose.offsetAndRotation(0, 0, 0, 0, 0.12F, 0));
		gogus.addOrReplaceChild("sol_kurek", kup(U_KUREK).mirror().addBox(1.5F, -9, 8, 5, 6, 2), PartPose.offsetAndRotation(0, 0, 0, 0, -0.12F, 0));

		// Sırt sırası: göğüs tepesinden kambur boyunca kalçaya inen yüzgeç-dikenler (yüzeye dik, geriye yatık) + göğüs köşelerinde iki diken
		yuzgec(gogus, "diken_s1", true, 0, -10, 1.5F, -0.55F);
		yuzgec(gogus, "diken_s2", true, 0, -8, 8.5F, -1.25F);
		yuzgec(gogus, "diken_s3", false, 0, -3.5F, 8.5F, -1.35F);
		diken(gogus, "diken_s4", false, -5.5F, -10, -1, -0.45F, -0.5F);
		diken(gogus, "diken_s5", false, 5.5F, -10, -1, -0.45F, 0.5F);
		yuzgec(karin, "diken_k1", false, 0, -6, 5, -1.2F);
		yuzgec(kalca, "diken_k2", false, 0, -3.5F, 2.5F, -0.5F);

		// Kafa: göğsün ön üstünde, alçak ve geniş; kalın kaş (üstünde kemik yumrular), boynuzlar, üst dişler.
		// Alt çene ayrı kemik: kafadan geniş, öne taşar; dişleri ve iki azısı ağız kapalıyken de görünür.
		PartDefinition kafa = gogus.addOrReplaceChild("kafa", kup(U_KAFA).addBox(-6, -5, -10, 12, 8, 10)
				.texOffs(U_UST_DIS[0], U_UST_DIS[1]).addBox(-5, 3, -9.6F, 10, 2, 0)
				.texOffs(U_YAN_DIS[0], U_YAN_DIS[1]).addBox(-5.5F, 3, -9.4F, 0, 2, 7).addBox(5.5F, 3, -9.4F, 0, 2, 7),
				PartPose.offsetAndRotation(0, -5.5F, -6, -0.6F, 0, 0));
		PartDefinition kas = kafa.addOrReplaceChild("kas", kup(U_KAS).addBox(-6.5F, -5.5F, -10.6F, 13, 3, 3), PartPose.ZERO);
		for (int i = -1; i <= 1; i++) {
			kas.addOrReplaceChild("yumru" + (i + 1), kup(U_DIKEN_UC2).addBox(-0.5F, -2, -0.5F, 1, 2, 1),
					PartPose.offsetAndRotation(i * 3.5F, -5.2F, -9.6F, 0.35F, 0, i * -0.25F));
		}
		for (int y : new int[] {-1, 1}) {
			PartDefinition b = kafa.addOrReplaceChild(y < 0 ? "sag_boynuz" : "sol_boynuz", kup(U_BOYNUZ).addBox(-1, -4, -1, 2, 4, 2),
					PartPose.offsetAndRotation(4.5F * y, -4.5F, -4, -1.0F, 0, 0.45F * y));
			b.addOrReplaceChild("uc", kup(U_DIKEN_UC).addBox(-0.5F, -3, -0.5F, 1, 3, 1), PartPose.offsetAndRotation(0, -3.6F, 0, -0.5F, 0, 0));
		}
		// Yanak dikenleri: kafanın arka köşelerinden geriye-dışarı (önden kutu kafa değil, dikenli bir taç)
		for (int y : new int[] {-1, 1}) {
			diken(kafa, (y < 0 ? "sag" : "sol") + "_yanak_diken", false, 5.6F * y, 0.5F, -2.5F, -1.2F, 0.9F * y);
			diken(kafa, (y < 0 ? "sag" : "sol") + "_yanak_diken2", false, 5.4F * y, -2.5F, -1.2F, -1.0F, 1.15F * y);
		}
		kafa.addOrReplaceChild("cene", kup(U_CENE).addBox(-5.5F, 0, -10.5F, 11, 5, 10)
				.texOffs(U_ALT_DIS[0], U_ALT_DIS[1]).addBox(-5, -2, -10.2F, 10, 2, 0)
				.texOffs(U_YAN_DIS_ALT[0], U_YAN_DIS_ALT[1]).addBox(-5.1F, -2, -9.6F, 0, 2, 7).addBox(5.1F, -2, -9.6F, 0, 2, 7)
				.texOffs(U_AZI[0], U_AZI[1]).addBox(-5.1F, -4, -10.6F, 1, 4, 1).addBox(4.1F, -4, -10.6F, 1, 4, 1),
				PartPose.offsetAndRotation(0, 2.5F, -0.5F, 0.18F, 0, 0));

		// Kollar: göğsün üst yanlarından; omuz kası (üç diken fışkırır), dirsek dikeni, el + üç pençe
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition kol = gogus.addOrReplaceChild(t + "kol", kup(U_UST_KOL).mirror(ayna).addBox(-3, -2, -3, 6, 10, 6),
					PartPose.offsetAndRotation(9.5F * y, -7.5F, -1, -0.75F, 0, -0.15F * y));
			PartDefinition omuz = kol.addOrReplaceChild(t + "omuz", kup(U_OMUZ).mirror(ayna).addBox(-3.5F, -3.8F, -3.5F, 7, 4, 7),
					PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0.12F * y));
			diken(omuz, t + "omuz_diken1", true, 1.2F * y, -3.4F, -0.5F, 0.1F, 0.5F * y);
			diken(omuz, t + "omuz_diken2", false, 2.2F * y, -2.8F, 2.4F, -0.55F, 0.75F * y);
			diken(omuz, t + "omuz_diken3", false, -1.2F * y, -3.4F, 1.6F, -0.5F, 0.15F * y);
			PartDefinition onKol = kol.addOrReplaceChild(t + "on_kol", kup(U_ON_KOL).mirror(ayna).addBox(-2.5F, -1, -2.5F, 5, 11, 5),
					PartPose.offsetAndRotation(0, 8, 0, -0.55F, 0, 0));
			diken(onKol, t + "dirsek_diken", false, 0, 0.5F, 2, -1.9F, 0);
			PartDefinition el = onKol.addOrReplaceChild(t + "el", kup(U_EL).mirror(ayna).addBox(-3, 0, -3.5F, 6, 3, 6),
					PartPose.offsetAndRotation(0, 9.5F, 0, 0.3F, 0, 0));
			el.addOrReplaceChild(t + "pence", kup(U_TIRNAK).addBox(-2.6F, 0, -0.5F, 1, 4, 1).addBox(-0.5F, 0, -0.8F, 1, 4, 1)
					.addBox(1.6F, 0, -0.5F, 1, 4, 1), PartPose.offsetAndRotation(0, 2.2F, -2.6F, -0.5F, 0, 0));
		}

		// Bacaklar: uyluk öne, baldır geriye (dijitigrad), ayak yerde düz; üç ayak tırnağı + topuk mahmuzu
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition uyluk = kok.addOrReplaceChild(t + "bacak", kup(U_UYLUK).mirror(ayna).addBox(-2.5F, -2, -3, 5, 9, 6),
					PartPose.offsetAndRotation(5.5F * y, 9.5F, 4, -0.55F, 0, 0));
			PartDefinition baldir = uyluk.addOrReplaceChild(t + "baldir", kup(U_BALDIR).mirror(ayna).addBox(-2, -1, -2, 4, 9, 4),
					PartPose.offsetAndRotation(0, 6.5F, 0, 1.05F, 0, 0));
			PartDefinition ayak = baldir.addOrReplaceChild(t + "ayak", kup(U_AYAK).mirror(ayna).addBox(-2.5F, 0, -5, 5, 2, 7)
					.texOffs(U_AYAK_TIRNAK[0], U_AYAK_TIRNAK[1]).addBox(-2.4F, 0.8F, -7.5F, 1, 1, 3).addBox(-0.5F, 0.8F, -7.8F, 1, 1, 3)
					.addBox(1.4F, 0.8F, -7.5F, 1, 1, 3), PartPose.offsetAndRotation(0, 7.5F, 0, -0.5F, 0, 0));
			ayak.addOrReplaceChild(t + "mahmuz", kup(U_DIKEN_UC2).addBox(-0.5F, -2, -0.5F, 1, 2, 1), PartPose.offsetAndRotation(0, 0.5F, 1.8F, -2.0F, 0, 0));
		}

		// Kuyruk: kalın kökten incelen üç parça; hafif sarkar, ucu kalkık; sırtında yüzgeç-dikenler, ucunda kemik
		PartDefinition k1 = kalca.addOrReplaceChild("kuyruk1", kup(U_KUYRUK1).addBox(-3.5F, -3, 0, 7, 6, 7),
				PartPose.offsetAndRotation(0, -0.5F, 3.5F, -0.4F, 0, 0));
		yuzgec(k1, "diken_q1", false, 0, -2.6F, 3.5F, -0.35F);
		PartDefinition k2 = k1.addOrReplaceChild("kuyruk2", kup(U_KUYRUK2).addBox(-2.5F, -2.5F, 0, 5, 5, 6),
				PartPose.offsetAndRotation(0, 0.3F, 6.3F, -0.25F, 0, 0));
		yuzgec(k2, "diken_q2", false, 0, -2.1F, 3, -0.3F);
		PartDefinition k3 = k2.addOrReplaceChild("kuyruk3", kup(U_KUYRUK3).addBox(-1.5F, -1.5F, 0, 3, 3, 5),
				PartPose.offsetAndRotation(0, 0.3F, 5.5F, 0.3F, 0, 0));
		k3.addOrReplaceChild("kuyruk_uc", kup(U_KUYRUK_UC).addBox(-1, -1, 0, 2, 2, 3), PartPose.offsetAndRotation(0, -0.2F, 4.5F, 0.35F, 0, 0));
		return LayerDefinition.create(mesh, 128, 128);
	}

	/**
	 * Birinci şahıs: oyuncu kolunun yerine pençeli ön kol (gövdedeki ön kol / el / pençe doku bölgeleri). Oyuncu kolundan
	 * 2 piksel dışarıda: el, HUD'un yanında görünsün.
	 */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		for (int y : new int[] {-1, 1}) {
			boolean ayna = y > 0;
			PartDefinition kol = kok.addOrReplaceChild(y < 0 ? "sag_kol" : "sol_kol", kup(U_ON_KOL).mirror(ayna).addBox(-2.5F, -6, -2.5F, 5, 11, 5),
					PartPose.offset(7 * y, 2, 0));
			PartDefinition el = kol.addOrReplaceChild("el", kup(U_EL).mirror(ayna).addBox(-3, 0, -3.5F, 6, 3, 6), PartPose.offset(0, 4.5F, 0));
			// pençeler kol doğrultusunda: uçları elin önünden ekrana uzansın (yana yatık olunca elin arkasında kalıyordu)
			el.addOrReplaceChild("pence", kup(U_TIRNAK).addBox(-2.6F, 0, -0.5F, 1, 4, 1).addBox(-0.5F, 0, -0.8F, 1, 4, 1)
					.addBox(1.6F, 0, -0.5F, 1, 4, 1), PartPose.offsetAndRotation(0, 2.5F, -2.2F, 0.15F, 0, 0));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Sürekli hareket: bakış, nefes, kuyruk, yürüme. Tetiklenen klipler tabanda ({@link VarlikModeli}) üstüne uygulanır. */
	private static final class Govde extends VarlikModeli {
		private final ModelPart kafa, cene, gogus, karin, kuyruk1, kuyruk2, kuyruk3, sagKol, solKol;

		Govde(ModelPart kok) {
			super(kok);
			karin = kok.getChild("kalca").getChild("karin");
			gogus = karin.getChild("gogus");
			kafa = gogus.getChild("kafa");
			cene = kafa.getChild("cene");
			kuyruk1 = kok.getChild("kalca").getChild("kuyruk1");
			kuyruk2 = kuyruk1.getChild("kuyruk2");
			kuyruk3 = kuyruk2.getChild("kuyruk3");
			sagKol = gogus.getChild("sag_kol");
			solKol = gogus.getChild("sol_kol");
		}

		@Override
		protected void poz(AvatarRenderState s) {
			float t = s.ageInTicks;
			// Bakış: kafa izler, eğilen gövde bakışın bir kısmını üstlenir
			float yaw = Mth.clamp(s.yRot, -50, 50) * Mth.DEG_TO_RAD, pitch = Mth.clamp(s.xRot, -35, 35) * Mth.DEG_TO_RAD;
			kafa.yRot += yaw * 0.75F;
			gogus.yRot += yaw * 0.25F;
			kafa.xRot += pitch * 0.7F;
			// Nefes: göğüs kalkar, kollar açılıp kapanır, çene hafif aralanır
			float nefes = Mth.sin(t * 0.075F);
			gogus.xRot -= nefes * 0.03F;
			karin.y += nefes * 0.25F;
			sagKol.zRot += nefes * 0.03F;
			solKol.zRot -= nefes * 0.03F;
			cene.xRot += (nefes + 1) * 0.04F;
			// Kuyruk: ağır yan salınım, uca doğru gecikmeli
			kuyruk1.yRot += Mth.sin(t * 0.06F) * 0.12F;
			kuyruk2.yRot += Mth.sin(t * 0.06F - 0.8F) * 0.16F;
			kuyruk3.yRot += Mth.sin(t * 0.06F - 1.6F) * 0.22F;
			yuru(YURUME, s, 1.6F, 2.5F);
		}
	}

	// --- Klipler -------------------------------------------------------------------------------------------------------
	// Eksenler: x+ = öne eğilme / kol geriye; kol x− = öne kalkar. Uzunluk yazım çizelgesi (1.0); süre veriden.

	/** Yürüme: ağır, ayaklar yere basarken kalça çöker, gövde yalpalar, kollar karşı bacakla, kuyruk savrulur. */
	private static final Klip YURUME = Klip.ozel("yurume", AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation("sag_bacak", don(k(0, -28, 0, 0), k(0.25F, 0, 0, 0), k(0.5F, 28, 0, 0), k(0.75F, -5, 0, 0), k(1, -28, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 10, 0, 0), k(0.25F, 0, 0, 0), k(0.5F, 5, 0, 0), k(0.75F, 40, 0, 0), k(1, 10, 0, 0)))
			.addAnimation("sag_ayak", don(k(0, 18, 0, 0), k(0.25F, 0, 0, 0), k(0.5F, -33, 0, 0), k(0.75F, -30, 0, 0), k(1, 18, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 28, 0, 0), k(0.25F, -5, 0, 0), k(0.5F, -28, 0, 0), k(0.75F, 0, 0, 0), k(1, 28, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 5, 0, 0), k(0.25F, 40, 0, 0), k(0.5F, 10, 0, 0), k(0.75F, 0, 0, 0), k(1, 5, 0, 0)))
			.addAnimation("sol_ayak", don(k(0, -33, 0, 0), k(0.25F, -30, 0, 0), k(0.5F, 18, 0, 0), k(0.75F, 0, 0, 0), k(1, -33, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 22, 0, 0), k(0.5F, -22, 0, 0), k(1, 22, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -22, 0, 0), k(0.5F, 22, 0, 0), k(1, -22, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.5F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, -15, 0, 0), k(0.5F, 0, 0, 0), k(1, -15, 0, 0)))
			.addAnimation("kalca", tasi(p(0, 0, -0.8F, 0), p(0.25F, 0, 0.4F, 0), p(0.5F, 0, -0.8F, 0), p(0.75F, 0, 0.4F, 0), p(1, 0, -0.8F, 0)))
			.addAnimation("karin", don(k(0, 0, 0, -4), k(0.5F, 0, 0, 4), k(1, 0, 0, -4)))
			.addAnimation("gogus", don(k(0, 0, 6, 2), k(0.5F, 0, -6, -2), k(1, 0, 6, 2)))
			.addAnimation("kafa", don(k(0, 0, -5, 0), k(0.5F, 0, 5, 0), k(1, 0, -5, 0)))
			.addAnimation("kuyruk1", don(k(0, 0, -10, 0), k(0.5F, 0, 10, 0), k(1, 0, -10, 0)))
			.addAnimation("kuyruk2", don(k(0.1F, 0, -12, 0), k(0.6F, 0, 12, 0), k(1.1F, 0, -12, 0)))
			.build());

	/** Keskin Dikenler doluyken vuruş (özel 1): sırtını kamburlaştırıp öne silkinir, dikenler ileri savrulur. */
	public static final Klip DIKEN_SAVURMA = Klip.ozel("diken_savurma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.15F, -18, 0, 0), kd(0.32F, 22, 0, 0), k(0.6F, 8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("karin", don(k(0, 0, 0, 0), k(0.15F, -8, 0, 0), kd(0.32F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("diken_s1", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 0), kd(0.32F, 35, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("diken_s2", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 0), kd(0.32F, 40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 20, 0, 20), kd(0.32F, -30, 0, 5), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 20, 0, -20), kd(0.32F, -30, 0, -5), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.32F, 30, 0, 0), k(0.7F, 0, 0, 0)))
			.build());

	/**
	 * Q Yarılma (1,0 sn): doğrulur, iki kolu başının üstüne kaldırır (0-0,4), 0,63'te (= veride gecikme 0,627 sn) iki
	 * yumruğu yere indirir; çöküş ve toparlanma.
	 */
	public static final Klip YARILMA = Klip.ozel("yarilma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("karin", don(k(0, 0, 0, 0), k(0.4F, -22, 0, 0), k(0.5F, -26, 0, 0), kd(0.63F, 18, 0, 0), k(0.8F, 14, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.4F, -15, 0, 0), k(0.5F, -18, 0, 0), kd(0.63F, 15, 0, 0), k(0.8F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.4F, -150, 0, 10), k(0.5F, -165, 0, 12), kd(0.63F, -35, 0, 5), k(0.8F, -30, 0, 5), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.4F, -150, 0, -10), k(0.5F, -165, 0, -12), kd(0.63F, -35, 0, -5), k(0.8F, -30, 0, -5), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.4F, -35, 0, 0), kd(0.63F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.4F, -35, 0, 0), kd(0.63F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.45F, -25, 0, 0), kd(0.63F, 15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.45F, 40, 0, 0), k(0.63F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kalca", tasi(p(0, 0, 0, 0), p(0.45F, 0, 1.5F, 0), pd(0.63F, 0, -1.5F, 0), p(0.8F, 0, -1.2F, 0), p(1, 0, 0, 0)))
			.build());

	/** E Keskin Dikenler (0,8 sn): kamburunu kabartır, sırt dikenleri dikilir, gövde iki kez silkinir. */
	public static final Klip KABARMA = Klip.ozel("kabarma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.25F, 10, 0, 0), k(0.35F, 10, 0, 6), k(0.45F, 10, 0, -6), k(0.55F, 10, 0, 5),
					k(0.65F, 10, 0, -4), k(1, 0, 0, 0)))
			.addAnimation("karin", don(k(0, 0, 0, 0), k(0.25F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("diken_s1", don(k(0, 0, 0, 0), k(0.25F, 30, 0, 0), k(0.75F, 30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("diken_s2", don(k(0, 0, 0, 0), k(0.25F, 35, 0, 0), k(0.75F, 35, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("diken_s3", don(k(0, 0, 0, 0), k(0.25F, 35, 0, 0), k(0.75F, 35, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("diken_s4", don(k(0, 0, 0, 0), k(0.25F, 10, 0, -20), k(0.75F, 10, 0, -20), k(1, 0, 0, 0)))
			.addAnimation("diken_s5", don(k(0, 0, 0, 0), k(0.25F, 10, 0, 20), k(0.75F, 10, 0, 20), k(1, 0, 0, 0)))
			.addAnimation("diken_k1", don(k(0, 0, 0, 0), k(0.25F, 30, 0, 0), k(0.75F, 30, 0, 0), k(1, 0, 0, 0)))
			// dikenler bilenir: kısa bir an büyür (etki anı 0,25), sonra eski boyuna iner
			.addAnimation("diken_s1", olcek(o(0, 1, 1, 1), o(0.25F, 1.4F, 1.4F, 1.4F), o(0.75F, 1.3F, 1.3F, 1.3F), o(1, 1, 1, 1)))
			.addAnimation("diken_s2", olcek(o(0, 1, 1, 1), o(0.25F, 1.45F, 1.45F, 1.45F), o(0.75F, 1.3F, 1.3F, 1.3F), o(1, 1, 1, 1)))
			.addAnimation("diken_s3", olcek(o(0, 1, 1, 1), o(0.25F, 1.5F, 1.5F, 1.5F), o(0.75F, 1.3F, 1.3F, 1.3F), o(1, 1, 1, 1)))
			.addAnimation("diken_k1", olcek(o(0, 1, 1, 1), o(0.25F, 1.5F, 1.5F, 1.5F), o(0.75F, 1.3F, 1.3F, 1.3F), o(1, 1, 1, 1)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, 10, 0, 25), k(0.75F, 10, 0, 25), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, 10, 0, -25), k(0.75F, 10, 0, -25), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -15, 0, 0), k(0.75F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.25F, 25, 0, 0), k(0.75F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kuyruk1", don(k(0, 0, 0, 0), k(0.25F, 25, 0, 0), k(0.75F, 25, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * R Ziyafet (1,3 sn): ağzı sonuna kadar açık öne atılır, 0,25'te çene kapanır (gerçek hasar anı), kafasını iki yana
	 * sallayıp koparır, başını kaldırıp yutar (göğüs şişer), doğrulur.
	 */
	public static final Klip ZIYAFET = Klip.ozel("ziyafet", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("kok", don(k(0, 0, 0, 0), k(0.15F, 10, 0, 0), k(0.3F, 6, 0, 0), k(0.6F, -4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kok", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, -3), p(0.3F, 0, 0, -2), p(0.6F, 0, 0, 1), p(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.15F, 15, 0, 0), k(0.3F, 12, 0, 0), k(0.45F, 12, 0, 0), k(0.65F, -20, 0, 0),
					k(0.8F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), kd(0.25F, 15, 0, 0), k(0.33F, 15, 18, 0), k(0.41F, 15, -18, 0),
					k(0.49F, 15, 12, 0), k(0.65F, -22, 0, 0), k(0.8F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", don(k(0, 0, 0, 0), k(0.15F, 70, 0, 0), kd(0.25F, -4, 0, 0), k(0.5F, 0, 0, 0), k(0.62F, 25, 0, 0),
					k(0.7F, 0, 0, 0), k(0.78F, 18, 0, 0), k(0.86F, 0, 0, 0), k(1, 0, 0, 0)))
			// yutkunma: çenenin altı (gerdan) şişip iner
			.addAnimation("cene", olcek(o(0, 1, 1, 1), o(0.66F, 1, 1, 1), o(0.74F, 1.08F, 1.35F, 1.05F), o(0.86F, 1, 1, 1), o(1, 1, 1, 1)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -60, 0, 30), kd(0.25F, -20, -20, 0), k(0.6F, -10, 0, 5), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -60, 0, -30), kd(0.25F, -20, 20, 0), k(0.6F, -10, 0, -5), k(1, 0, 0, 0)))
			.build());
}
