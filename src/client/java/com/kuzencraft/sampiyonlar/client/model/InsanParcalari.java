package com.kuzencraft.sampiyonlar.client.model;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * İnsan türünün ({@link ModelKurucu#ek}) hazır ek parçaları (Kral Muhafızı pilotundan): miğfer + tüy, göğüs plakası, kemer,
 * bacakla açılan peştamal, yürüyüşle savrulan pelerin, kat kat omuzluk, dirseklik / bileklik, uyluk plakası / dizlik ve
 * hepsini canlandıran {@link #herKare}. Her kurucu dokudaki yerini tek bir {@code (u, v)}'den alır; alt parçaların bloğu
 * javadoc'ta yazılı, betik tarafı aynı yerleşimi {@code araclar/model/_doku.py → *_yerleri(u, v)} ile verir (iki taraf
 * aynı olmalı; {@code DokuDenetimi} çakışan ya da boyanmamış yüzü yakalar).
 * <p>Kutular oyuncu modelinin piksel ölçeğinde, kemik köküne göre (sağ = −x). Sol parça {@code sol = true} ile sağın aynası:
 * koordinat sağ taraf için yazılır, sol kendiliğinden {@code x → −(x + w)} ve {@code mirror()} olur ({@link #ayna}).
 * <pre>
 *   Kral Muhafızı (128x64): migfer(0,0) tuy(60,0 / uç 40,6) gogusPlakasi(0,24) kemer(0,32) pestamal(36,32) pelerin(0,40)
 *                            omuzluk(80,0) kolZirhi(80,26) bacakZirhi(80,34)
 * </pre>
 * Canlanan parçalar standart adla eklenir ({@code tuy}/{@code uc}, {@code pelerin}, {@code etek}, {@code omuzluk},
 * {@code sancak}/{@code bayrak});
 * {@code k.ek(tanim(), InsanParcalari::herKare)} bunları bulur. Kendi her kare işin varsa önce bunu çağır.
 */
public final class InsanParcalari {
	private InsanParcalari() {}

	/** Omuzluğun kolun dönüşünden geri aldığı pay (0 = kolla döner, 1 = gövdeye sabit): kol kalkınca kafaya / silaha girmesin. */
	public static final float OMUZ_KARSI = 0.5F;

	/**
	 * Sağ taraf koordinatıyla kutu; {@code sol} ise aynası ({@code x → −(x + w)}, ayna doku). Bütün kurucular bunu kullanır,
	 * kendi parçan için de kullan.
	 */
	public static CubeListBuilder ayna(CubeListBuilder b, boolean sol, int u, int v, float x, float y, float z, float w, float h, float d) {
		return b.texOffs(u, v).mirror(sol).addBox(sol ? -(x + w) : x, y, z, w, h, d);
	}

	// --- Kafa ------------------------------------------------------------------------------------------------------------

	/** Miğfer (kafa kemiğinin kutularına): çelik bant 10x2x10 (u, v), kubbe 9x2x9 (u, v + 12), tepe 5x1x5 (u + 40, v). Blok 60x23. */
	public static CubeListBuilder migfer(CubeListBuilder b, int u, int v) {
		return b.texOffs(u, v).addBox(-5, -8.5F, -5, 10, 2, 10)
				.texOffs(u, v + 12).addBox(-4.5F, -10, -4.5F, 9, 2, 9)
				.texOffs(u + 40, v).addBox(-2.5F, -11, -2.5F, 5, 1, 5);
	}

	/** Miğfer tepesinden arkaya yatık iki parçalı tüy ({@code tuy} → {@code uc}); 2x6x4 (u, v), uç 2x5x3 (u, v + 10). Blok 12x18. */
	public static PartDefinition tuy(PartDefinition kafa, int u, int v) {
		return tuy(kafa, u, v, u, v + 10, -10.5F);
	}

	/** @param ucU ucun doku yeri @param y tüyün kafaya göre yüksekliği (miğferli −10,5; başı açıksa ~−8) */
	public static PartDefinition tuy(PartDefinition kafa, int u, int v, int ucU, int ucV, float y) {
		PartDefinition tuy = kafa.addOrReplaceChild("tuy", CubeListBuilder.create().texOffs(u, v).addBox(-1, -6, -2, 2, 6, 4),
				PartPose.offsetAndRotation(0, y, 0.5F, TUY_EGIM, 0, 0));
		tuy.addOrReplaceChild("uc", CubeListBuilder.create().texOffs(ucU, ucV).addBox(-1, -5, -1.5F, 2, 5, 3),
				PartPose.offsetAndRotation(0, -5.5F, 0.5F, TUY_UC_EGIM, 0, 0));
		return tuy;
	}

	/**
	 * Giyilmiş hayvan kafası başlık (kafa kemiğinin kutularına): kafa 9x4x9 (u, v), öne uzanan burun 4x3x4 (u + 36, v), burun
	 * ucu 2x1x1 (u + 52, v), iki kulak 2x3x2 (u + 58, v; sol ayna), enseden sarkan post 8x7x1 (u + 66, v). Blok 84x13
	 * ({@code _doku.hayvan_basligi_yerleri}, boya {@code _doku.kurk_boya}). Kurt, ayı, kaplan başlığı; Ölmez Savaşçı.
	 */
	public static CubeListBuilder hayvanBasligi(CubeListBuilder b, int u, int v) {
		b.texOffs(u, v).addBox(-4.5F, -10, -4.5F, 9, 4, 9)
				.texOffs(u + 36, v).addBox(-2, -10, -8.5F, 4, 3, 4)
				.texOffs(u + 52, v).addBox(-1, -10.4F, -9.2F, 2, 1, 1)
				.texOffs(u + 66, v).addBox(-4, -6, 4.5F, 8, 7, 1);
		ayna(b, false, u + 58, v, -4, -13, -1, 2, 3, 2);
		return ayna(b, true, u + 58, v, -4, -13, -1, 2, 3, 2);
	}

	// --- Gövde -----------------------------------------------------------------------------------------------------------

	/** Göğüs plakası 9x7x1 (u, v) + isteğe bağlı çıkıntılı amblem 3x4x1 (u + 20, v). Blok 28x8. */
	public static CubeListBuilder gogusPlakasi(CubeListBuilder b, int u, int v, boolean amblem) {
		b.texOffs(u, v).addBox(-4.5F, 0.5F, -3, 9, 7, 1);
		if (amblem) b.texOffs(u + 20, v).addBox(-1.5F, 1.5F, -4, 3, 4, 1);
		return b;
	}

	/** Kemer 9x2x5 (u, v) + isteğe bağlı önde toka 3x3x1 (u + 28, v). Blok 36x7. */
	public static CubeListBuilder kemer(CubeListBuilder b, int u, int v, boolean toka) {
		b.texOffs(u, v).addBox(-4.5F, 8, -2.5F, 9, 2, 5);
		if (toka) b.texOffs(u + 28, v).addBox(-1.5F, 7.5F, -3, 3, 3, 1);
		return b;
	}

	/** Önde peştamal 4x8x1 ({@code etek}): öne çıkan bacakla açılır, bacağın içine girmez. Blok 10x9. */
	public static PartDefinition pestamal(PartDefinition govde, int u, int v) {
		return pestamal(govde, u, v, 4, 8);
	}

	/** @param en genişlik (gövde 8) @param boy uzunluk (bacak 12; diz altına inerse yürürken bacağa girer) */
	public static PartDefinition pestamal(PartDefinition govde, int u, int v, int en, int boy) {
		return govde.addOrReplaceChild("etek", CubeListBuilder.create().texOffs(u, v).addBox(-en / 2F, 0, -0.5F, en, boy, 1),
				PartPose.offset(0, 10, -2.7F));
	}

	/** Sırtta kısa pelerin 10x14x1 ({@code pelerin}): yürürken arkaya açılır, arkaya giden bacağın içine girmez. Blok 22x15. */
	public static PartDefinition pelerin(PartDefinition govde, int u, int v) {
		return pelerin(govde, u, v, 10, 14);
	}

	/** @param boy 14 = diz arkası; uzun pelerin (20+) yürürken daha çok açılmalı, {@link #herKare}'nin payı yetmeyebilir */
	public static PartDefinition pelerin(PartDefinition govde, int u, int v, int en, int boy) {
		return govde.addOrReplaceChild("pelerin", CubeListBuilder.create().texOffs(u, v).addBox(-en / 2F, 0, 0, en, boy, 1),
				PartPose.offsetAndRotation(0, 0.3F, 2.6F, PELERIN_EGIM, 0, 0));
	}

	/**
	 * Sırt sancağı ({@code sancak}, gövdenin çocuğu): kürekten yükselen direk 1x26x1 (u, v), tepede topuz 2x2x2 (u + 4, v),
	 * dışa uzanan kol 7x1x1 (u + 4, v + 4) ve koldan sarkan bayrak 7x10x1 ({@code bayrak}, u + 4, v + 6; direk menteşesinde
	 * döner). Blok 20x27 ({@code _doku.sancak_yerleri}). {@link #herKare} bayrağı dalgalandırır, yürürken arkaya savurur.
	 * Duruş direğin dibi: pelerinin (yürürken arkaya açılır) ve kolun (geriye salınır) süpürdüğü hacmin dışında, omuz pivotu
	 * yüksekliğinde tut; Sancak Prensi'ninki konum (3,4, 3, 4,0), eğim (−0,12, 0, 0,1): sol kürek, tepe arkaya ve dışa yatık.
	 * Biçim değiştiren yetenek sancağı yere dikiyorsa model dosyasında {@code k.gizle("sancak", Sinif.BAYRAK_...)}.
	 */
	public static PartDefinition sirtSancagi(PartDefinition govde, int u, int v, PartPose durus) {
		PartDefinition sancak = govde.addOrReplaceChild("sancak", CubeListBuilder.create()
				.texOffs(u, v).addBox(-0.5F, -26, -0.5F, 1, 26, 1)
				.texOffs(u + 4, v).addBox(-1, -28, -1, 2, 2, 2)
				.texOffs(u + 4, v + 4).addBox(0.5F, -25, -0.5F, 7, 1, 1), durus);
		sancak.addOrReplaceChild("bayrak", CubeListBuilder.create().texOffs(u + 4, v + 6).addBox(0, 0, -0.5F, 7, 10, 1),
				PartPose.offset(0.5F, -24, 0));
		return sancak;
	}

	// --- Kollar ----------------------------------------------------------------------------------------------------------

	/**
	 * Kat kat yuvarlak omuzluk ({@code omuzluk}, kol kemiğinin çocuğu): kubbe 7x4x7 (u, v), iki lam 6x2x6 (u, v + 11) ve 5x2x5
	 * (u, v + 19), boyun yanında dik kanat 1x2x5 (u + 28, v). Blok 40x26; iki omuz aynı yeri paylaşır (sol ayna).
	 * {@link #herKare} kolun dönüşünün {@link #OMUZ_KARSI} kadarını geri alır ve nefesle indirip kaldırır.
	 */
	public static PartDefinition omuzluk(PartDefinition kol, boolean sol, int u, int v) {
		return omuzluk(kol, sol, u, v, 2, true);
	}

	/** @param lam kubbenin altındaki lam sayısı (0-2) @param kanat boyun yanındaki dik kanat */
	public static PartDefinition omuzluk(PartDefinition kol, boolean sol, int u, int v, int lam, boolean kanat) {
		return omuzluk(kol, sol, u, v, lam, kanat, false);
	}

	/**
	 * @param yuvarlak kubbeyi iri ve yuvarlak gösteren artı biçimli iki kat ({@code kat}, omuzluğun çocuğu): 9x3x5
	 * (u + 28, v) ve 5x3x9 (u + 28, v + 8; milim basık, yüzleri çakışmasın). Kanatla birlikte olmaz (aynı doku yeri);
	 * blok 56x26 ({@code _doku.omuzluk_yerleri(u, v, yuvarlak=True)}). Sancak Prensi.
	 */
	public static PartDefinition omuzluk(PartDefinition kol, boolean sol, int u, int v, int lam, boolean kanat, boolean yuvarlak) {
		if (kanat && yuvarlak) throw new IllegalArgumentException("omuzluk: kanat ve yuvarlak kat aynı doku yerini kullanır");
		CubeListBuilder b = CubeListBuilder.create();
		ayna(b, sol, u, v, -6, -3.5F, -3.5F, 7, 4, 7);
		if (lam >= 1) ayna(b, sol, u, v + 11, -5.5F, 0.5F, -3, 6, 2, 6);
		if (lam >= 2) ayna(b, sol, u, v + 19, -4.5F, 2.5F, -2.5F, 5, 2, 5);
		if (kanat) ayna(b, sol, u + 28, v, -1, -5.5F, -2.5F, 1, 2, 5);
		PartDefinition omuz = kol.addOrReplaceChild("omuzluk", b, PartPose.ZERO);
		if (yuvarlak) {
			CubeListBuilder kat = ayna(CubeListBuilder.create(), sol, u + 28, v, -7.5F, -3, -2.5F, 9, 3, 5);
			kat.texOffs(u + 28, v + 8).mirror(sol).addBox(sol ? 0.5F : -5.5F, -3, -4.5F, 5, 3, 9, new CubeDeformation(0, -0.03F, 0));
			omuz.addOrReplaceChild("kat", kat, PartPose.ZERO);
		}
		return omuz;
	}

	/**
	 * Kürk yığını omuzluk ({@code omuzluk} adıyla: {@link #herKare} karşı dönüşü buna da uygular): iri yığın 8x4x8 (u, v)
	 * + altında 7x2x7 (u + 32, v). Blok 60x12 ({@code _doku.kurk_omuzluk_yerleri}, boya {@code _doku.kurk_boya}). Ölmez Savaşçı.
	 */
	public static PartDefinition kurkOmuzluk(PartDefinition kol, boolean sol, int u, int v) {
		CubeListBuilder kurk = ayna(CubeListBuilder.create(), sol, u, v, -7, -3.5F, -4, 8, 4, 8);
		ayna(kurk, sol, u + 32, v, -6.5F, 0.5F, -3.5F, 7, 2, 7);
		return kol.addOrReplaceChild("omuzluk", kurk, PartPose.ZERO);
	}

	/**
	 * İki parçalı diken (omuzluk, bileklik, miğfer dikeni): taban {@code ad} + uç {@code ad_uc}, kendi kökünden yukarı (−y)
	 * uzanır; türü {@link YaratikParcalari.Diken} (ör. Kanlı Balta büyük: taban 2x5 (72, 0), uç 1x3 (80, 0), ucY −4,8).
	 * Sağ taraf koordinatı ve açısıyla yazılır; sol tarafta x konumu ve z dönüşü aynalanır (doku da ayna). Boya
	 * {@code _doku.diken_boya}.
	 */
	public static PartDefinition diken(PartDefinition ebeveyn, String ad, boolean sol, YaratikParcalari.Diken t, float x, float y, float z, float xRot, float zRot) {
		PartDefinition taban = ebeveyn.addOrReplaceChild(ad, CubeListBuilder.create().texOffs(t.tabanU(), t.tabanV()).mirror(sol)
				.addBox(-t.tabanEn() / 2, -t.tabanBoy(), -t.tabanEn() / 2, t.tabanEn(), t.tabanBoy(), t.tabanEn()),
				PartPose.offsetAndRotation(sol ? -x : x, y, z, xRot, 0, sol ? -zRot : zRot));
		taban.addOrReplaceChild(ad + "_uc", CubeListBuilder.create().texOffs(t.ucU(), t.ucV()).mirror(sol)
				.addBox(-t.ucEn() / 2, -t.ucBoy(), -t.ucEn() / 2, t.ucEn(), t.ucBoy(), t.ucEn()), PartPose.offset(0, t.ucY(), 0));
		return taban;
	}

	/** Dirseklik 5x2x5 (u, v) ve bileklik 5x2x5 (u + 20, v), kol kemiğinin kutularına. Blok 40x7. */
	public static CubeListBuilder kolZirhi(CubeListBuilder b, boolean sol, int u, int v) {
		dirseklik(b, sol, u, v);
		return bileklik(b, sol, u + 20, v);
	}

	public static CubeListBuilder dirseklik(CubeListBuilder b, boolean sol, int u, int v) {
		return ayna(b, sol, u, v, -3.5F, 4.5F, -2.5F, 5, 2, 5);
	}

	/** Bileklik (eldiven ağzı gibi durur). */
	public static CubeListBuilder bileklik(CubeListBuilder b, boolean sol, int u, int v) {
		return ayna(b, sol, u, v, -3.5F, 7.5F, -2.5F, 5, 2, 5);
	}

	// --- Bacaklar --------------------------------------------------------------------------------------------------------

	/** Uyluk plakası 4x4x5 (u, v + 6; iki bacağınki üst üste binmesin diye dışa kaymış) ve dizlik 3x3x2 (u, v). Blok 18x15. */
	public static CubeListBuilder bacakZirhi(CubeListBuilder b, boolean sol, int u, int v) {
		uylukPlakasi(b, sol, u, v + 6);
		return dizlik(b, sol, u, v);
	}

	public static CubeListBuilder uylukPlakasi(CubeListBuilder b, boolean sol, int u, int v) {
		return ayna(b, sol, u, v, -2.5F, -1, -2.5F, 4, 4, 5);
	}

	public static CubeListBuilder dizlik(CubeListBuilder b, boolean sol, int u, int v) {
		return ayna(b, sol, u, v, -1.5F, 3.5F, -3, 3, 3, 2);
	}

	// --- Her kare --------------------------------------------------------------------------------------------------------

	/** Başlangıç eğimleri (radyan); herKare bunların üstüne ekler. */
	public static final float TUY_EGIM = -0.35F, TUY_UC_EGIM = -0.6F, PELERIN_EGIM = 0.06F;
	private static final String[] KOLLAR = {"sag_kol", "sol_kol"};

	/**
	 * Standart adlı parçaları canlandırır (olmayan atlanır): tüy ve ucu yürüyüşle savrulur, nefesle esner; pelerin yürürken
	 * arkaya açılır ve arkaya giden bacağın içine girmez; peştamal öne çıkan bacakla açılır; omuzluk kolun dönüşünün
	 * {@link #OMUZ_KARSI} kadarını geri alır, nefesle iner kalkar. Kare başına nesne üretmez.
	 */
	public static void herKare(ModelPart kok, AvatarRenderState s) {
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float nefes = Mth.sin(s.ageInTicks * 0.08F);
		if (kok.hasChild("kafa")) {
			ModelPart kafa = kok.getChild("kafa");
			if (kafa.hasChild("tuy")) {
				ModelPart tuy = kafa.getChild("tuy");
				tuy.xRot = tuy.getInitialPose().xRot() - 0.18F * yuru + Mth.sin(adim * 2) * 0.09F * yuru + nefes * 0.03F;
				if (tuy.hasChild("uc")) {
					ModelPart uc = tuy.getChild("uc");
					uc.xRot = uc.getInitialPose().xRot() - 0.12F * yuru + Mth.sin(adim * 2 - 0.8F) * 0.14F * yuru + Mth.sin(s.ageInTicks * 0.11F) * 0.04F;
				}
			}
		}
		if (kok.hasChild("govde")) {
			ModelPart govde = kok.getChild("govde");
			float sagBacak = kok.hasChild("sag_bacak") ? kok.getChild("sag_bacak").xRot : 0;
			float solBacak = kok.hasChild("sol_bacak") ? kok.getChild("sol_bacak").xRot : 0;
			if (govde.hasChild("pelerin")) {
				// yürürken arkaya açılır; arkaya giden bacağın içine girmesin diye en az onun kadar açık
				ModelPart p = govde.getChild("pelerin");
				float bacakGeri = Math.max(0, Math.max(sagBacak, solBacak));
				float pelerin = p.getInitialPose().xRot() + 0.32F * yuru + Math.abs(Mth.sin(adim)) * 0.12F * yuru + nefes * 0.02F;
				p.xRot = Math.max(pelerin, bacakGeri * 0.75F) - govde.xRot * 0.6F;
			}
			if (govde.hasChild("etek")) {
				// öne çıkan bacakla öne açılır (bacak −x = öne)
				ModelPart e = govde.getChild("etek");
				float bacakOn = Math.max(0, -Math.min(sagBacak, solBacak));
				e.xRot = e.getInitialPose().xRot() - bacakOn * 0.95F - govde.xRot;
			}
			if (govde.hasChild("sancak")) {
				// sırt sancağının bayrağı direk menteşesinde dalgalanır, yürürken arkaya savrulur (y− = dış ucu arkaya)
				ModelPart sancak = govde.getChild("sancak");
				if (sancak.hasChild("bayrak")) sancak.getChild("bayrak").yRot = -0.45F * yuru - 0.12F - Mth.sin(s.ageInTicks * 0.09F) * 0.1F;
			}
		}
		float omuz = nefes * 0.25F;
		for (String ad : KOLLAR) {
			if (!kok.hasChild(ad)) continue;
			ModelPart kol = kok.getChild(ad);
			if (kol.hasChild("omuzluk")) omuzlukKarsiDonus(kol, kol.getChild("omuzluk"), OMUZ_KARSI, omuz);
		}
	}

	/**
	 * Omuzluk omuza bağlıymış gibi kolun dönüşünün {@code pay} kadarını geri alır (kol kalkınca omuzluk takla atıp kafaya /
	 * silaha girmesin); {@code y} başlangıç yüksekliğine eklenir (nefes).
	 */
	public static void omuzlukKarsiDonus(ModelPart kol, ModelPart omuzluk, float pay, float y) {
		omuzluk.y = omuzluk.getInitialPose().y() + y;
		omuzluk.xRot = -kol.xRot * pay;
		omuzluk.zRot = -kol.zRot * pay;
	}
}
