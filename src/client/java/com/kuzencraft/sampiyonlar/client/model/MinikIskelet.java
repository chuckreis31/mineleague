package com.kuzencraft.sampiyonlar.client.model;

import java.util.function.Consumer;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Minik şampiyonların ortak iskeleti: iri kafa, kısa gövde, kısa kol ve bacak (yaklaşık 1,2 blok boy; vuruş kutusu yine
 * oyuncununki). Kemikler oyuncu modelindeki gibi <b>düz</b> dizilir (hepsi kökün çocuğu, aynı adlar) ki ortak klip
 * kitaplığı ({@code anim/Klipler}) hiç değişmeden çalışsın: {@code kafa}, {@code govde}, {@code sag_kol}, {@code sol_kol},
 * {@code sag_bacak}, {@code sol_bacak}.
 * <p>Şampiyon dosyası {@link #govde()} ağını alır, kemiklere kendi parçalarını ekler (şapka, kulak, sırt çantası...),
 * elde tutulanı {@link #elde} ile iki kola birden takar ve {@code k.minik(ag)} der.
 * <p>Doku 128x64 (piksel ölçeği; resim 2 katı çözünürlükte olabilir: 256x128 dokuda her model pikseli 2x2 doku pikseli).
 * <b>Sol üst çeyrek (x &lt; 64, y &lt; 32) ortak gövdenin açılımı</b>, geri kalanı (x ≥ 64 ya da y ≥ 32) şampiyonun kendi
 * parçalarına ayrılmıştır. Boyayan: {@code araclar/model/<id>.py} ({@code _minik.py} ya da {@code _ortak.minik_govde}).
 * <pre>
 *   kafa   9x8x8  texOffs(0, 0)   (açılım 34x16)      kol    2x6x2  texOffs(24, 16) (8x8), sol kol ayna
 *   govde  7x7x4  texOffs(0, 16)  (22x11)             bacak  3x4x3  texOffs(36, 16) (12x7), sol bacak ayna
 *   birinci şahıs kolu 3x9x3 texOffs(48, 16) (12x12)
 * </pre>
 */
public final class MinikIskelet {
	private MinikIskelet() {}

	public static final int DOKU_EN = 128, DOKU_BOY = 64;
	/** Modelin boyu (blok): can çubuğu ve etiket buna göre alçalır. */
	public static final float BOY = 1.2F;
	/** Ortak kliplerdeki piksel ofsetleri bu oranda küçülür (bacak 12 piksel yerine 4, gövde yarı boy). */
	public static final float KONUM_OLCEGI = 0.55F;
	/** Üçüncü şahıs kolunda elin ortası (kol kemiğine göre, sağ kol; sol kolda x ters): {@link #elde}'nin tutuş noktası. */
	public static final float EL_X = -1, EL_Y = 4.3F;
	/** Birinci şahıs kolunda elin ortası (sağ kol). */
	public static final float BIRINCI_EL_X = -1, BIRINCI_EL_Y = 9;

	/** Ortak gövde ağı; dönen ağın köküne / kemiklerine parça eklenebilir. */
	public static MeshDefinition govde() {
		MeshDefinition ag = new MeshDefinition();
		PartDefinition kok = ag.getRoot();
		// Ayak y=24. Bacak 4, gövde 7, kafa 8 piksel: tepe y=5 (19 piksel boy)
		kok.addOrReplaceChild("kafa", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8, -4, 9, 8, 8), PartPose.offset(0, 13, 0));
		kok.addOrReplaceChild("govde", CubeListBuilder.create().texOffs(0, 16).addBox(-3.5F, 0, -2, 7, 7, 4), PartPose.offset(0, 13, 0));
		kok.addOrReplaceChild("sag_kol", CubeListBuilder.create().texOffs(24, 16).addBox(-2, -1, -1, 2, 6, 2), PartPose.offset(-3.5F, 14, 0));
		kok.addOrReplaceChild("sol_kol", CubeListBuilder.create().texOffs(24, 16).mirror().addBox(0, -1, -1, 2, 6, 2), PartPose.offset(3.5F, 14, 0));
		kok.addOrReplaceChild("sag_bacak", CubeListBuilder.create().texOffs(36, 16).addBox(-1.5F, 0, -1.5F, 3, 4, 3), PartPose.offset(-1.75F, 20, 0));
		kok.addOrReplaceChild("sol_bacak", CubeListBuilder.create().texOffs(36, 16).mirror().addBox(-1.5F, 0, -1.5F, 3, 4, 3), PartPose.offset(1.75F, 20, 0));
		return ag;
	}

	/**
	 * Elde tutulan parçayı (boru, asa, çekiç, top) <b>iki kola birden</b> takar: {@code sag_<ad>} sağ kola, aynası
	 * {@code sol_<ad>} sol kola. {@code ad} "silah" ise {@link MinikModel} yalnız ana eldekini gösterir (sol elli oyuncu); kendi
	 * kliplerinde {@code sag_silah} yaz, sol elli oyuncuda ayna kendiliğinden {@code sol_silah}'ı oynatır.
	 * <p>{@code kutular} parçayı <b>tutuş noktasına göre</b> kurar (x'te simetrik: sol kopya aynı kutuların aynasıdır);
	 * {@code sag} sağ eldeki konum / duruş (kol kemiğine göre; üçüncü şahısta {@link #EL_X}/{@link #EL_Y}, birinci şahıs
	 * kolunda {@link #BIRINCI_EL_X}/{@link #BIRINCI_EL_Y}). Solda x, y dönüşü ve z dönüşü ters çevrilir.
	 * @param kok {@code sag_kol} / {@code sol_kol} kemiklerinin ebeveyni (gövde ağı ya da birinci şahıs kolu ağı)
	 */
	public static void elde(PartDefinition kok, String ad, Consumer<CubeListBuilder> kutular, PartPose sag) {
		CubeListBuilder s = CubeListBuilder.create();
		kutular.accept(s);
		CubeListBuilder l = CubeListBuilder.create().mirror();
		kutular.accept(l);
		kok.getChild("sag_kol").addOrReplaceChild("sag_" + ad, s, sag);
		kok.getChild("sol_kol").addOrReplaceChild("sol_" + ad, l,
				new PartPose(-sag.x(), sag.y(), sag.z(), sag.xRot(), -sag.yRot(), -sag.zRot(), sag.xScale(), sag.yScale(), sag.zScale()));
	}

	/**
	 * Göz kapakları ({@code kapak}, kafanın çocuğu): iki göz yerinde yüzün hemen önünde tek yüzlü düzlem, 2,5x2,5 piksel,
	 * doku (u, v) ve (u + 4, v) (betikte {@code _minik.goz_kapagi_dokusu(t, u, v, ten)}; göz yeri {@code _minik.minik_yuz} ile
	 * aynı). {@link MinikModel} kırpmada ve {@link MinikModel#gozlerKapali} doğruyken gösterir.
	 */
	public static void kapaklar(PartDefinition kafa, int u, int v) {
		kafa.addOrReplaceChild("kapak", CubeListBuilder.create()
				.texOffs(u, v).addBox(-3.5F, -5.5F, -4.03F, 2.5F, 2.5F, 0, java.util.EnumSet.of(net.minecraft.core.Direction.NORTH))
				.texOffs(u + 4, v).addBox(1, -5.5F, -4.03F, 2.5F, 2.5F, 0, java.util.EnumSet.of(net.minecraft.core.Direction.NORTH)),
				PartPose.ZERO);
	}

	/**
	 * Saç kabuğu ({@code sac}, kafanın çocuğu): kafadan 0,35 büyük 9x5x8 kutu (u, v), kafanın üst yarısını sarar. Doku
	 * {@code _minik.sac_kabugu}: önde yalnız kakül (gözlerin üstünde kesilir), yanlar / arka dolu ve kırık uçlu, altı boş
	 * (çerçeve). Blok 34x13. Küçük Çekiç; minik kız / oğlan saçları.
	 */
	public static PartDefinition sacKabugu(PartDefinition kafa, int u, int v) {
		return kafa.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(u, v).addBox(-4.5F, -8, -4, 9, 5, 8,
				new net.minecraft.client.model.geom.builders.CubeDeformation(0.35F)), PartPose.ZERO);
	}

	/**
	 * Örgü zinciri (kafanın çocuğu): üç boğum 2x3x2 (u, v), her biri bir öncekine göre döner ve sallanınca gecikir
	 * ({@code <yan>_orgu}, {@code _orgu2}, {@code _orgu3}), ucunda kurdele 2x1x2 (u + 8, v) ve püskül 2x2x2 (u, v + 6)
	 * ({@code <yan>_orgu_uc}). Blok 16x10 ({@code _minik.orgu_boya}). (x, y, z) sağ örgünün kökü (sol ayna: x ters), ör.
	 * kulak arkası (−4,4, −3,4, 2). Her kare {@link MinikModel#sarkit}; klipte {@code sag_orgu}/{@code sol_orgu} döndürülebilir.
	 * @return ilk boğum
	 */
	public static PartDefinition orgu(PartDefinition kafa, boolean sol, int u, int v, float x, float y, float z) {
		String yan = sol ? "sol" : "sag";
		PartDefinition o1 = kafa.addOrReplaceChild(yan + "_orgu", orguBogumu(sol, u, v),
				PartPose.offsetAndRotation(sol ? -x : x, y, z, 0.12F, 0, sol ? -0.12F : 0.12F));
		PartDefinition o2 = o1.addOrReplaceChild(yan + "_orgu2", orguBogumu(sol, u, v), PartPose.offsetAndRotation(0, 2.7F, 0, -0.05F, 0, sol ? 0.05F : -0.05F));
		PartDefinition o3 = o2.addOrReplaceChild(yan + "_orgu3", orguBogumu(sol, u, v), PartPose.offsetAndRotation(0, 2.7F, 0, -0.04F, 0, 0));
		o3.addOrReplaceChild(yan + "_orgu_uc", (sol ? CubeListBuilder.create().mirror() : CubeListBuilder.create())
				.texOffs(u + 8, v).addBox(-1, 2.4F, -1, 2, 1, 2, new net.minecraft.client.model.geom.builders.CubeDeformation(0.25F))
				.texOffs(u, v + 6).addBox(-1, 3.2F, -1, 2, 2, 2, new net.minecraft.client.model.geom.builders.CubeDeformation(-0.1F)), PartPose.ZERO);
		return o1;
	}

	private static CubeListBuilder orguBogumu(boolean sol, int u, int v) {
		return (sol ? CubeListBuilder.create().mirror() : CubeListBuilder.create()).texOffs(u, v).addBox(-1, 0, -1, 2, 3, 2);
	}

	/** Ağdan bu iskeletin doku boyunda katman (birinci şahıs kolu gibi ek ağlar için). */
	public static LayerDefinition katman(MeshDefinition ag) {
		return LayerDefinition.create(ag, DOKU_EN, DOKU_BOY);
	}

	/**
	 * Birinci şahısta görünen kısa kol (insan kolu yerine): {@link ModelKurucu#birinciSahisKolu} biçiminde, oyuncu kolunun
	 * yerine oturur (omuz (∓5, 2, 0)). Dokusu ortak gövdenin açılımında.
	 */
	public static LayerDefinition birinciSahisKolu() {
		return katman(birinciSahisKoluAgi());
	}

	/** {@link #birinciSahisKolu()}'nun ağı: elde tutulan eklenecekse ({@link #elde}) bunu al, {@link #katman} ile bitir. */
	public static MeshDefinition birinciSahisKoluAgi() {
		MeshDefinition ag = new MeshDefinition();
		PartDefinition kok = ag.getRoot();
		kok.addOrReplaceChild("sag_kol", CubeListBuilder.create().texOffs(48, 16).addBox(-2.5F, 1, -1.5F, 3, 9, 3), PartPose.offset(-5, 2, 0));
		kok.addOrReplaceChild("sol_kol", CubeListBuilder.create().texOffs(48, 16).mirror().addBox(-0.5F, 1, -1.5F, 3, 9, 3), PartPose.offset(5, 2, 0));
		return ag;
	}
}
