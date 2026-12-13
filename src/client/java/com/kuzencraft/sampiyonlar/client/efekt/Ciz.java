package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Efekt çizim yapı taşları. Her kare {@link EfektMotoru} tarafından doldurulur; efektler bu yöntemlerle çizer.
 * <ul>
 *   <li>{@link #kure} — kameraya dönük kare (parlayan küre, yıldız, patlama)</li>
 *   <li>{@link #serit} — iki nokta arası, kameraya dönük kalın şerit (ışın, iz, kılıç izi)</li>
 *   <li>{@link #yatay} — yere yatay çizilen kare (alan, halka, yanık)</li>
 *   <li>{@link #dikey} — Y ekseni etrafında döndürülmüş dikey kare (diken, kanat)</li>
 *   <li>{@link #silindir} — dikey halka duvar (kafes, rüzgar duvarı, kasırga)</li>
 * </ul>
 * İki karışım modu var: <b>katkı</b> (ışık gibi üst üste toplanır, parlar; siyah = görünmez) ve
 * <b>saydam</b> (normal yarı saydam, tam parlak; koyu renkler için).
 */
public final class Ciz {
	public SubmitNodeCollector toplayici;
	public PoseStack poz;
	public Vec3 kamera;
	public Quaternionf kameraYon;
	/** Kare arası kesir (0..1). */
	public float kesir;
	/** Akan dokular için oyun zamanı (tick + kesir). */
	public float zaman;

	private static final Map<Identifier, RenderType> KATKI = new HashMap<>();
	private static final Map<Identifier, RenderType> SAYDAM = new HashMap<>();
	private static final Map<String, Identifier> DOKU = new HashMap<>();

	public static Identifier doku(String ad) {
		return DOKU.computeIfAbsent(ad, a -> Sampiyonlar.id("textures/efekt/" + a + ".png"));
	}

	/**
	 * Parlayan (katkı) mod: vanilla "energy swirl" ile aynı (toplamalı karışım, tam parlak) ama DERİNLİK YAZMAZ.
	 * Böylece üst üste binen parlak katmanlar birbirini kesmez (yerdeki halka + daire + yıldız gibi).
	 */
	private static final RenderPipeline PARLAK = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.ENERGY_SWIRL_SNIPPET)
			.withLocation(Sampiyonlar.id("pipeline/parlak_efekt"))
			.withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.build());

	public static RenderType katki(String doku) {
		return KATKI.computeIfAbsent(doku(doku), d -> tipKaydet(RenderType.create("sampiyonlar_parlak",
				RenderSetup.builder(PARLAK).withTexture("Sampler0", d).useLightmap().sortOnUpload().createRenderSetup()), d, T_KATKI));
	}

	public static RenderType saydam(String doku) {
		return saydam(doku(doku));
	}

	static RenderType saydam(Identifier doku) {
		return SAYDAM.computeIfAbsent(doku, d -> tipKaydet(RenderTypes.entityTranslucentEmissive(d), d, T_SAYDAM));
	}

	private static final Map<Identifier, Identifier> BEYAZ_DOKU = new HashMap<>();

	/**
	 * Katkı dokusunun beyaz kopyası (RGB = 255, biçim yalnız alfada). Efekt dokuları parlaklığı hem RGB'de hem alfada
	 * saklar; katkı modu RGB'yi kullanır. Aynı doku saydam çizilince RGB rengi karartır (yumuşak kenar koyu çamura döner).
	 * Merkezî tavan katkılı dolguyu saydama çevirirken bu kopyayı kullanır: renk tam, biçim alfadan. İlk kullanımda bir kez
	 * üretilir; okunamazsa özgün doku kalır.
	 */
	static Identifier beyazDoku(Identifier d) {
		return BEYAZ_DOKU.computeIfAbsent(d, k -> {
			var mc = net.minecraft.client.Minecraft.getInstance();
			try (var in = mc.getResourceManager().open(k); var im = com.mojang.blaze3d.platform.NativeImage.read(in)) {
				var beyaz = im.mappedCopy(p -> p | 0x00FFFFFF);
				Identifier yeni = Identifier.fromNamespaceAndPath(k.getNamespace(), "dinamik/beyaz/" + k.getPath());
				mc.getTextureManager().register(yeni, new net.minecraft.client.renderer.texture.DynamicTexture(yeni::toString, beyaz));
				return yeni;
			} catch (Exception e) {
				Sampiyonlar.LOGGER.warn("Efekt dokusunun beyaz kopyası üretilemedi: {}", k, e);
				return k;
			}
		});
	}

	/**
	 * Opak, tam parlak (ışıktan etkilenmez) ve DERİNLİK YAZAN mod: üst üste binen düz parçalar (can çubuğu zemini + dolgu)
	 * için. {@link #saydam} derinlik yazmaz ve dörtgenleri merkez uzaklığına göre sıralar; yakından bakınca kenardaki
	 * dolgu parçaları ortadaki zeminden "uzak" sayılıp zeminin altında kalıyordu. Burada önde olan, sıradan bağımsız önde
	 * kalır. Alfa yok sayılır (doku alfası 0,1 altıysa kesilir).
	 */
	private static final RenderPipeline OPAK_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
			.withLocation(Sampiyonlar.id("pipeline/opak_parlak"))
			.withShaderDefine("ALPHA_CUTOUT", 0.1F)
			.withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER1)
			.withColorTargetState(ColorTargetState.DEFAULT)
			.withCull(false)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.build());
	private static final Map<Identifier, RenderType> OPAK = new HashMap<>();

	public static RenderType opak(String doku) {
		return OPAK.computeIfAbsent(doku(doku), d -> RenderType.create("sampiyonlar_opak",
				RenderSetup.builder(OPAK_PIPELINE).withTexture("Sampler0", d).useOverlay().createRenderSetup()));
	}

	/**
	 * Her şeyin önünde çizilen düz renk (derinlik testi yok, yazmaz; saydam aşamada, uzaktan yakına sıralı): can çubukları
	 * için (LoL'deki gibi gövdenin ya da önündeki birimin arkasında kalmaz). Sıralama dörtgen merkezine göre olduğundan
	 * ÜST ÜSTE BİNEN dörtgenler çizme; yan yana döşe ({@link CanCubugu}).
	 */
	private static final RenderPipeline USTTE_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
			.withLocation(Sampiyonlar.id("pipeline/ustte_parlak"))
			.withShaderDefine("ALPHA_CUTOUT", 0.1F)
			.withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER1)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withCull(false)
			.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
			.build());
	private static final Map<Identifier, RenderType> USTTE = new HashMap<>();

	static {
		// Gölgelendirici (Iris) açıkken de çizilsin
		IrisUyumu.bildir(PARLAK, IrisUyumu.PARLAK);
		IrisUyumu.bildir(OPAK_PIPELINE, IrisUyumu.OPAK);
		IrisUyumu.bildir(USTTE_PIPELINE, IrisUyumu.SAYDAM);
	}

	public static RenderType ustte(String doku) {
		return ustte(doku(doku));
	}

	/** {@link #ustte(String)}, efekt klasörü dışındaki bir dokuyla (ör. şampiyon portresi). Doku başına önbellekli. */
	public static RenderType ustte(Identifier doku) {
		return USTTE.computeIfAbsent(doku, d -> RenderType.create("sampiyonlar_ustte",
				RenderSetup.builder(USTTE_PIPELINE).withTexture("Sampler0", d).useOverlay().sortOnUpload().createRenderSetup()));
	}

	/**
	 * Düz dörtgen: {@code merkez + sag·x + ust·y}, x ∈ [x0, x1], y ∈ [y0, y1] ({@code sag} ve {@code ust} birim vektör).
	 * Yan yana dörtgenler aynı tabanla kurulursa kenarları tam çakışır (aralarında boşluk/bindirme olmaz).
	 */
	public void dortgen(RenderType rt, Vec3 merkez, Vec3 sag, Vec3 ust, double x0, double x1, double y0, double y1, int argb0) {
		Vec3 m = merkez.subtract(kamera);
		Vec3 p00 = m.add(sag.scale(x0)).add(ust.scale(y0)), p10 = m.add(sag.scale(x1)).add(ust.scale(y0));
		Vec3 p11 = m.add(sag.scale(x1)).add(ust.scale(y1)), p01 = m.add(sag.scale(x0)).add(ust.scale(y1));
		if (!hazirla(rt, argb0, merkez, Math.abs((x1 - x0) * (y1 - y0)), (float) Math.abs(x1 - x0) / 2, B_DUVAR)) return;
		final int renk = renkSon, mod = modSon;
		final KareIsigi k = kare;
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rtSon, (pose, b) -> {
			int argb = k.uygula(renk, mod);
			v(b, pose, (float) p00.x, (float) p00.y, (float) p00.z, 0, 1, argb);
			v(b, pose, (float) p10.x, (float) p10.y, (float) p10.z, 1, 1, argb);
			v(b, pose, (float) p11.x, (float) p11.y, (float) p11.z, 1, 0, argb);
			v(b, pose, (float) p01.x, (float) p01.y, (float) p01.z, 0, 0, argb);
		});
	}

	/** Renk + saydamlık. Katkı modunda saydamlık parlaklığa çevrilir (karışım alfayı kullanmaz). */
	public static int renk(int rgb, float alfa, boolean katki) {
		alfa = Math.max(0, Math.min(1, alfa));
		if (katki) {
			int r = (int) (((rgb >> 16) & 0xFF) * alfa), g = (int) (((rgb >> 8) & 0xFF) * alfa), b = (int) ((rgb & 0xFF) * alfa);
			return 0xFF000000 | (r << 16) | (g << 8) | b;
		}
		return ((int) (alfa * 255) << 24) | (rgb & 0xFFFFFF);
	}

	// =========================================================================================================
	// Ar-Ge 27 savaş okunabilirliği: efekt bağlamı (beyaz perde tavanı, soluk dolgu, sahiplik kenarı)
	// =========================================================================================================
	// Bütün yetenek efektleri bu yapı taşlarından geçer; ayar ve tavan burada TEK yerde uygulanır, stil sınıfları
	// değişmez. Yalnız {@link EfektMotoru} bir efekti çizerken (bağlam açıkken) ve yalnız {@link #katki}/{@link #saydam}
	// dokularında: can çubuğu, halka, kule gibi gösterge çizimleri ({@link #opak}, {@link #ustte}) hiç etkilenmez.
	//  1. Büyük yer çizimi (yatay, katkılı, yarıçap >= DOLGU_ESIGI) katkılı değil saydam çizilir: üst üste binince
	//     toplanıp beyaza gitmez, rengine yaklaşır. ARAM zemini açık gri (≈ 200): kanal başına ~40 pay var, büyük katkılı
	//     halka bandı renkli olsa bile karoyu beyaza iter; bu yüzden halka (kenar) dokusu da saydama geçer ama daha opak
	//     (KENAR_SAYDAM): sınır çizgisi belirgin kalır, dolgu soluk.
	//     Dolgunun rengi DOLGU_RENK_TAVANI'nda kalır: açık renkli zemin karosunu doygun beyaza itemez.
	//  2. Merkezî tavan: karedeki bütün katkılı ilkellerin ekran ışığı toplanır (parlaklık × doku doluluğu × ekran payı);
	//     TAVAN'ı aşınca dolgu G = (TAVAN/E)^US ile, kenar √G ile kısılır. Rengin gri (beyaz) bileşeni daha sert
	//     (G^GRI_US) kısılır: perdeyi üç kanalı birden dolduran beyaz/pastel ışık yapar, renkli parıltı tek kanalı doldurur;
	//     böylece kalabalıkta yeteneğin rengi kalır, beyazı söner. Çizim kare sonuna ertelendiği için (SubmitNodeCollector)
	//     çarpan aynı karede, bütün efektler toplandıktan sonra uygulanır.
	//  3. Tek ilkelin ekran ışığı TEK_SINIR'ı aşarsa (kameraya yakın dev küre/duvar) kendisi ayrıca kısılır (kenar dokusu
	//     iki kat payla).
	//  4. Büyük yüzeyin beyazı: açık zemine (≈ 200) ya da gökyüzüne eklenen TEK bir beyazımsı katkı katmanı bile pikseli
	//     doygun beyaza iter (ölçüm: perde çoğu karede toplam ışıktan değil, tek tek büyük pastel/beyaz çizimlerden). Ekranın
	//     GRI_PAY'ından büyük yer kaplayan katkılı ilkelin gri bileşeni √(GRI_PAY / pay) ile kısılır: büyük parıltı
	//     rengini korur, beyazlığı söner; küçük kıvılcım ve ince çizgi değişmez. Kenar dokusunda daha yumuşak.
	//  4. Oyuncu ayarı: efektYogunlugu dolgu ve süsü (kenar dokusu olmayan her şey) kısar; dostEfektYogunlugu yalnız dost
	//     (kendim değil) efektlere çarpan. Kenar dokuları ve takım kenarı yoğunlukla kaybolmaz.
	private static final int T_KATKI = 1, T_SAYDAM = 2, T_KENAR = 4;
	private static final Map<RenderType, Integer> TIP = new HashMap<>();
	private static final Map<RenderType, Identifier> RT_DOKU = new HashMap<>();
	/** Doku doluluğu (ortalama parlaklık × alfa; {@code efekt_dokulari.py} dokularından ölçüldü): ekran ışığı tahmini. */
	private static final Map<String, Float> DOLULUK = Map.ofEntries(Map.entry("parilti", 0.08F), Map.entry("yildiz", 0.03F),
			Map.entry("halka_ince", 0.10F), Map.entry("halka_kalin", 0.28F), Map.entry("isin", 0.21F), Map.entry("patlama", 0.04F),
			Map.entry("daire", 0.47F), Map.entry("ruzgar", 0.11F), Map.entry("duvar", 0.16F), Map.entry("hilal", 0.08F),
			Map.entry("catlak", 0.08F), Map.entry("simsek", 0.12F), Map.entry("akis", 0.58F), Map.entry("kilic", 0.52F),
			Map.entry("diken", 0.21F), Map.entry("zincir", 0.09F), Map.entry("serit", 0.19F), Map.entry("kalp", 0.30F),
			Map.entry("gokkusagi", 0.11F), Map.entry("siluet", 0.46F), Map.entry("kanat", 0.17F), Map.entry("beyaz", 1F));
	private static final Map<RenderType, Float> RT_DOLULUK = new HashMap<>();
	/**
	 * Kenar dokusunun bant eni / yarıçap ({@code efekt_dokulari.py} dokularından ölçüldü: alfa > 0 bölgesi). Büyük
	 * yarıçapta bant dünyada genişler (halka_kalin 13,8 blokta 5,7 blok): {@link #GENIS_KENAR}'dan genişse dolgu sayılır.
	 */
	private static final Map<String, Float> BANT = Map.of("halka_ince", 0.14F, "halka_kalin", 0.41F, "gokkusagi", 0.17F);
	private static final Map<RenderType, Float> RT_BANT = new HashMap<>();

	/** Yer dolgusu bu yarıçaptan (blok) büyükse saydama çevrilir. */
	static final float DOLGU_ESIGI = 1.4F;
	/** Saydama çevrilen dolgunun opaklığı (katkılı parlaklık × bu). */
	static final float SAYDAM_DOLGU = 0.35F, KENAR_SAYDAM = 0.9F;
	/** Saydam dolgu ekranın bu payından fazlasını kaplıyorsa √(DOLGU_PAY / pay) ile soluklaşır (en az {@link #IC_PAY_EN_AZ}). */
	static final float DOLGU_PAY = 0.08F;
	private static final com.google.gson.JsonObject OKUNURLUK =
			com.kuzencraft.sampiyonlar.stat.BirimGorunumu.ayar().getAsJsonObject("efektOkunurlugu");
	/**
	 * Ar-Ge 27 tur 4 ({@code gorunum.json → efektOkunurlugu → mcDolgu*}): kamera büyük bir yer alanının içindeyken
	 * (yatay uzaklık yarıçaptan az, alanın en çok IC_YUKSEKLIK blok üstünde) dolgu opaklığı IC_DOLGU, stilin kenar dokusu
	 * IC_KENAR katına iner; kenara yaklaşırken yarıçapın IC_GECIS payı + 0,5 blokta yumuşak geçer. Ekran payı çarpanının
	 * tabanı IC_PAY_EN_AZ (önceden 0,35).
	 */
	static final float IC_DOLGU = OKUNURLUK.get("mcDolguIcerde").getAsFloat(), IC_KENAR = OKUNURLUK.get("mcDolguKenarIcerde").getAsFloat();
	static final float IC_YUKSEKLIK = OKUNURLUK.get("mcDolguIcYukseklik").getAsFloat(), IC_GECIS = OKUNURLUK.get("mcDolguIcGecis").getAsFloat();
	static final float IC_PAY_EN_AZ = OKUNURLUK.get("mcDolguPayEnAz").getAsFloat();
	static final float GENIS_KENAR = OKUNURLUK.get("mcDolguGenisKenar").getAsFloat();
	/**
	 * Ar-Ge 27 tur 4 ({@code mcSutun*}): dikey uzanımı SUTUN_BOY bloktan uzun katkılı çizim (gökten inen sütun, dikey ışın)
	 * saydam çizilir; en parlak kanalı SUTUN_RENK_TAVANI (0..1), opaklığı parlaklık × SUTUN_OPAK.
	 */
	static final float SUTUN_BOY = OKUNURLUK.get("mcSutunBoy").getAsFloat(), SUTUN_RENK_TAVANI = OKUNURLUK.get("mcSutunRenkTavani").getAsFloat();
	static final float SUTUN_OPAK = OKUNURLUK.get("mcSutunOpak").getAsFloat();
	/**
	 * Yere yatay {@code yaricap} bloklu dairenin ekranda kapladığı pay (0..1, açısal tahmin): yatay açı × dikey açı, FOV'a
	 * oranla, elips payı π/4. Merkez-uzaklık tahmininden ({@link #hazirla} {@code pay}) farkı: alçak ve kenara yakın
	 * kamerada (alan ekranın alt yarısını kaplarken) küçük çıkmaz (Ar-Ge 27 tur 4 ölçümü: Ziggs R, kamera kenarın 2,3 blok
	 * dışında: eski tahmin 0,05, ekranda ≈ 0,3). Kameranın arkasındaki alan da sayılır (görünmez; inceltmesi zararsız).
	 */
	private double zeminPayi(Vec3 m, float yaricap) {
		double dx = kamera.x - m.x, dz = kamera.z - m.z;
		double uz = Math.sqrt(dx * dx + dz * dz), h = Math.max(0.3, Math.abs(kamera.y - m.y));
		double yatay, dikey;
		if (uz <= yaricap) {
			// içeride: aşağı bakınca dairenin açısal çapı
			yatay = dikey = 2 * Math.atan(yaricap / h);
		} else {
			yatay = 2 * Math.asin(yaricap / uz);
			dikey = Math.atan(h / (uz - yaricap)) - Math.atan(h / (uz + yaricap));
		}
		return Math.min(1, yatay / fovYatay) * Math.min(1, dikey / fovDikey) * (Math.PI / 4);
	}

	/** Kenar dokusunun dünyadaki bant eni {@link #GENIS_KENAR} bloktan geniş mi (o zaman inceltmede dolgu sayılır). */
	private static boolean genisKenar(RenderType rt, float yaricap) {
		return yaricap * RT_BANT.getOrDefault(rt, 0.1F) > GENIS_KENAR;
	}

	/** Şerit/tüp ancak bu kadar dik ise (|dy| / boy) dikey sayılır. */
	private static final double SUTUN_DIKLIK = 0.7;

	private static float dikeyUzanim(Vec3 a, Vec3 b) {
		double dy = Math.abs(b.y - a.y), boy = a.distanceTo(b);
		return boy > 0 && dy / boy >= SUTUN_DIKLIK ? (float) dy : 0F;
	}

	/**
	 * Büyük yer dolgusunun "kamera içeride / dolgu ekranı kaplıyor" opaklık çarpanı (0..1). Dolgu (kenar değil) ekran
	 * payıyla ({@link #zeminPayi}) DOLGU_PAY'ı aşınca DOLGU_PAY / pay ile incelir (en az IC_PAY_EN_AZ); kamera alanın
	 * içindeyse ayrıca IC_DOLGU (stilin kenar dokusu IC_KENAR) katına.
	 */
	private float icDolgu(Vec3 m, float yaricap, boolean kenar) {
		float carpan = 1F;
		if (!kenar) {
			double pay = zeminPayi(m, yaricap);
			if (pay > DOLGU_PAY) carpan = Math.max(IC_PAY_EN_AZ, (float) (DOLGU_PAY / pay));
		}
		double yukseklik = kamera.y - m.y;
		if (yukseklik > -1 && yukseklik < IC_YUKSEKLIK) {
			double dx = kamera.x - m.x, dz = kamera.z - m.z;
			double ic = yaricap - Math.sqrt(dx * dx + dz * dz); // > 0: içeride
			if (ic > 0) {
				float t = (float) Math.min(1, ic / (yaricap * IC_GECIS + 0.5));
				float hedef = kenar ? IC_KENAR : IC_DOLGU;
				carpan = Math.min(carpan, 1 - (1 - hedef) * t);
			}
		}
		return carpan;
	}
	/** Ar-Ge 27 tur 6 ({@code gorunum.json → efektOkunurlugu → mcMermi* / mcIsin* / mcIsaret*}): mermi ve ışında sahiplik. */
	static final float MERMI_HALKA_ORAN = OKUNURLUK.get("mcMermiHalkaOran").getAsFloat(),
			MERMI_HALKA_EN_AZ = OKUNURLUK.get("mcMermiHalkaEnAz").getAsFloat(), MERMI_HALKA_EN_COK = OKUNURLUK.get("mcMermiHalkaEnCok").getAsFloat();
	static final float MERMI_HALKA_DOST = OKUNURLUK.get("mcMermiHalkaDost").getAsFloat(), MERMI_HALKA_RAKIP = OKUNURLUK.get("mcMermiHalkaRakip").getAsFloat();
	static final float ISIN_KENAR_DOST = OKUNURLUK.get("mcIsinKenarDost").getAsFloat(), ISIN_KENAR_RAKIP = OKUNURLUK.get("mcIsinKenarRakip").getAsFloat();
	static final float ISIN_KENAR_ARALIK = OKUNURLUK.get("mcIsinKenarAralik").getAsFloat(), ISIN_KESIK = OKUNURLUK.get("mcIsinKesik").getAsFloat();
	static final float ISARET_EKRAN_PAY = OKUNURLUK.get("mcIsaretEkranPay").getAsFloat();
	static final float ISIN_EKSEN_PAY = OKUNURLUK.get("mcIsinEksenPay").getAsFloat();
	static final float ISARET_YAKIN_MESAFE = OKUNURLUK.get("mcIsaretYakinMesafe").getAsFloat();
	/** Ar-Ge 27 tur 6 ({@code mcZemin*}): üst üste binen yer dolgularının toplam kaplama tavanı ({@link #zeminTavani}). */
	static final float ZEMIN_TAVAN = OKUNURLUK.get("mcZeminToplamTavan").getAsFloat();
	static final float ZEMIN_KATKI = OKUNURLUK.get("mcZeminKatkiAgirlik").getAsFloat(), ZEMIN_YUKSEKLIK = OKUNURLUK.get("mcZeminYukseklik").getAsFloat();
	/** Rakip alanının sınırı tavanın bu katı: üst üste binişte önce dost (ve kendi) dolgu incelir, kaçılacak alan okunur kalır. */
	static final float ZEMIN_RAKIP_PAY = OKUNURLUK.get("mcZeminRakipPay").getAsFloat();
	static final int ZEMIN_EN_COK_KAYIT = OKUNURLUK.get("mcZeminEnCokKayit").getAsInt();
	/** Saydam dolgunun en parlak kanalı (0..1): açık zemin (≈ 230) bunun üstüne binince 240'ı aşmaz. */
	static final float DOLGU_RENK_TAVANI = 0.82F;
	/** Karedeki toplam katkılı ekran ışığı bunu aşınca tavan devreye girer (1 = ekranın tamamı tam beyaz bir kat). */
	static float TAVAN = 0.15F;
	static final float US = 0.85F, G_EN_AZ = 0.18F, GRI_US = 1.8F;
	/** Tek ilkelin ekran ışığı sınırı (kameraya yakın dev yüzey). */
	static final float TEK_SINIR = 0.06F;
	/** Ekran payı bundan büyük katkılı ilkelin gri (beyaz) bileşeni kısılır; en az GRI_EN_AZ (kenar dokusu KENAR_GRI_EN_AZ). */
	static final float GRI_PAY = 0.015F, GRI_EN_AZ = 0.12F, KENAR_GRI_EN_AZ = 0.4F, RENK_EN_AZ = 0.4F;
	private static final int B_ZEMIN = 0, B_KURE = 1, B_DUVAR = 2, B_CIZGI = 3;

	private static RenderType tipKaydet(RenderType rt, Identifier d, int tip) {
		String yol = d.getPath();
		String ad = yol.substring(yol.lastIndexOf('/') + 1).replace(".png", "");
		if (ad.startsWith("halka") || ad.equals("gokkusagi")) tip |= T_KENAR;
		TIP.put(rt, tip);
		RT_DOKU.put(rt, d);
		RT_DOLULUK.put(rt, DOLULUK.getOrDefault(ad, 0.3F));
		RT_BANT.put(rt, BANT.getOrDefault(ad, 0.1F));
		return rt;
	}

	/**
	 * Kare boyu ışık hesabı. Çizim lambdaları kare sonunda çalışır; {@link #uygula} o anda bu karenin çarpanını okur
	 * (bütün efektler toplanmış, {@link #bitir} çağrılmış olur).
	 */
	static final class KareIsigi {
		float g = 1, gKenar = 1, gGri = 1, gKenarGri = 1;
		double enerji;
		/** Testler/ölçüm: son karenin toplam katkılı ekran ışığı ve çarpanı. */
		static volatile double sonEnerji;
		static volatile float sonG = 1;
		/** Testler/ölçüm: saydama çevrilen uzun dikey çizim sayısı (birikimli; {@link #SUTUN_BOY}). */
		static volatile int sonSutun;

		void bas() {
			enerji = 0;
		}

		void bitir() {
			float tavan = TAVAN;
			g = enerji <= tavan ? 1F : Math.max(G_EN_AZ, (float) Math.pow(tavan / enerji, US));
			gKenar = (float) Math.sqrt(g);
			gGri = (float) Math.pow(g, GRI_US);
			gKenarGri = (float) Math.pow(gKenar, GRI_US);
			sonEnerji = enerji;
			sonG = g;
		}

		int uygula(int argb, int mod) {
			return mod == 1 ? griAyri(argb, g, gGri) : mod == 2 ? griAyri(argb, gKenar, gKenarGri) : argb;
		}

		/** Katkılı rengi gri (en küçük kanal) ve renk (fazlası) diye ayırıp ayrı çarpanla kısar. */
		static int griAyri(int argb, float renk, float gri) {
			if (renk >= 1 && gri >= 1) return argb;
			int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
			int m = Math.min(r, Math.min(g, b));
			float mg = m * gri;
			return (argb & 0xFF000000) | (Math.round(mg + (r - m) * renk) << 16) | (Math.round(mg + (g - m) * renk) << 8)
					| Math.round(mg + (b - m) * renk);
		}
	}

	final KareIsigi kare = new KareIsigi();
	/** Bir yetenek efekti çiziliyor mu ({@link #baglamAc}). */
	private boolean efektte;
	/** Efektin sahibi: 0 yok (nötr), 1 mavi, 2 kırmızı ({@code GorselPayload.sahipTakimi}). */
	private int sahipTakim;
	private boolean kendi, dost;
	/** Çizilen efekt {@link Efektler.VarlikEfekti} mi (kendi takım kenarı çağrısı yok). */
	private boolean varlikta;
	/** {@link #hazirla}: bu yatay ilkelden sonra dış yarıçapına takım kenarı çizilsin ({@link #yatay}). */
	private boolean kenarEkle;
	/** Dost çarpanı ({@code dostEfektYogunlugu}; kendim ve rakip için 1) ve dolgu/süs çarpanı ({@code efektYogunlugu}). */
	private float iliskiCarpani = 1, yogunluk = 1;
	/** Süs seyreltme birikimi (efektYogunlugu < 1: küçük süs ilkellerinin yalnız bu oranı çizilir; belirlenimli). */
	private float susBirikim;
	/** Bu ölçüden (blok) küçük, kenar dokusu olmayan küre/şerit/dikey ilkel "süs" sayılır. */
	static final float SUS_OLCU = 0.45F;
	private double ekranAlani = 7.1;
	/** Kare başı: dikey ve yatay görüş açısı (radyan; {@link #zeminPayi}). */
	private double fovDikey = Math.PI / 2, fovYatay = 2.13;
	// hazirla(...) çıktısı
	private RenderType rtSon;
	private int renkSon, modSon;

	/** {@link EfektMotoru} kare başında: ışık toplamı sıfırlanır, ekran alanı (FOV, en/boy) güncellenir. */
	void kareBasla() {
		kare.bas();
		zeminSay = zeminTasan = 0;
		var mc = net.minecraft.client.Minecraft.getInstance();
		double fov = Math.toRadians(mc.options.fov().get());
		double t = Math.tan(fov / 2);
		var w = mc.getWindow();
		double oran = w.getHeight() > 0 ? (double) w.getWidth() / w.getHeight() : 16 / 9.0;
		ekranAlani = 4 * t * t * oran;
		fovDikey = fov;
		fovYatay = 2 * Math.atan(t * oran);
	}

	void kareBitir() {
		zeminTavani();
		kare.bitir();
	}

	/** Bu efekti çizmeden önce ({@link EfektMotoru}): sahiplik ve ayar çarpanları. */
	void baglamAc(EfektMotoru.Efekt e) {
		efektte = true;
		stilSu = e.stil;
		varlikta = e instanceof Efektler.VarlikEfekti;
		kenarEkle = false;
		sahipTakim = e.sahip & com.kuzencraft.sampiyonlar.network.GorselPayload.SAHIP_TAKIM;
		kendi = (e.sahip & com.kuzencraft.sampiyonlar.network.GorselPayload.SAHIP_KENDI) != 0;
		dost = sahipTakim != 0 && com.kuzencraft.sampiyonlar.client.TakimRengi.dost(sahipTakim == com.kuzencraft.sampiyonlar.network.GorselPayload.TAKIM_MAVI);
		var ayar = com.kuzencraft.sampiyonlar.client.GorunumAyari.get();
		iliskiCarpani = dost && !kendi ? ayar.dostEfektYogunlugu : 1F;
		yogunluk = ayar.efektYogunlugu;
		susBirikim = 0.5F;
	}

	void baglamKapat() {
		efektte = false;
		sahipTakim = 0;
		kendi = dost = varlikta = kenarEkle = false;
		isinIzle = false;
		iliskiCarpani = yogunluk = 1;
	}

	/**
	 * İlkelin son borusu ({@link #rtSon}), rengi ({@link #renkSon}) ve kare sonu çarpan kipi ({@link #modSon}: 0 yok,
	 * 1 dolgu tavanı, 2 kenar tavanı). @param alan ilkelin dünyadaki alanı (blok²) @param olcu yarıçap/genişlik (blok)
	 * @return false = çizme (görünmez)
	 */
	private boolean hazirla(RenderType rt, int argb, Vec3 m, double alan, float olcu, int bicim) {
		return hazirla(rt, argb, m, alan, olcu, bicim, 0F);
	}

	/** @param dikeyBoy ilkelin dikey uzanımı (blok; dikey sütun/ışın kuralı {@link #SUTUN_BOY}), yatay/küre için 0 */
	private boolean hazirla(RenderType rt, int argb, Vec3 m, double alan, float olcu, int bicim, float dikeyBoy) {
		rtSon = rt;
		renkSon = argb;
		modSon = 0;
		zeminSon = null;
		if (!efektte) return true;
		Integer tipK = TIP.get(rt);
		if (tipK == null) return true;
		int tip = tipK;
		boolean kenar = (tip & T_KENAR) != 0;
		if (!kenar && yogunluk < 1 && bicim != B_ZEMIN && olcu < SUS_OLCU) {
			// Düşük yoğunlukta küçük süsün (kıvılcım, yaprak, ince şerit) bir kısmı hiç çizilmez: sayı da azalır
			susBirikim += yogunluk;
			if (susBirikim < 1) return false;
			susBirikim -= 1;
		}
		float f = iliskiCarpani * (kenar ? 1F : yogunluk);
		double d = Math.max(0.75, m.distanceTo(kamera));
		double egim = bicim == B_ZEMIN ? Math.max(0.15, Math.min(1, Math.abs(kamera.y - m.y) / d)) : 1;
		double pay = Math.min(1.5, alan * egim / (d * d * ekranAlani));
		boolean buyukZemin = bicim == B_ZEMIN && olcu >= DOLGU_ESIGI;
		if ((tip & T_SAYDAM) != 0) {
			// Stilin kendi saydam (koyu) yer dolgusu da kamera içerideyken incelir (Ar-Ge 27 tur 4); kenar dokusu değil
			if (buyukZemin && (!kenar || genisKenar(rt, olcu))) f *= icDolgu(m, olcu, false);
			renkSon = olcekleAlfa(argb, f);
			if (bicim == B_ZEMIN) zeminKaydet(rt, kenar, olcu, m, false, (renkSon >>> 24) / 255F);
			return true;
		}
		float p = Math.max((argb >> 16) & 0xFF, Math.max((argb >> 8) & 0xFF, argb & 0xFF)) / 255F;
		if (p <= 0.004F) return false;
		// 1. Büyük yer çizimi → saydam (toplanıp beyaza gitmez); dolgu soluk, kenar opak. Kamera alanın içindeyken ya da
		//    dolgu ekranın büyük payını kaplarken dolgu daha da soluklaşır ({@link #icDolgu}): zemin ve birimler renk
		//    perdesine gömülmez; stilin kenar dokusu daha az kısılır, takım kenarı ({@link #takimKenari}) hiç kısılmaz.
		if (buyukZemin) {
			float k = DOLGU_RENK_TAVANI / p;
			int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * k)), g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * k));
			int b = Math.min(255, Math.round((argb & 0xFF) * k));
			boolean genis = kenar && genisKenar(rt, olcu);
			float ic = icDolgu(m, olcu, kenar && !genis);
			float opak = (kenar ? KENAR_SAYDAM : SAYDAM_DOLGU) * ic;
			// Takım kenarı olmayan varlık efektinin geniş halkası inceldiyse sınırı ince takım kenarıyla okunur kalır
			if (genis && ic < 0.95F && varlikta) kenarEkle = true;
			rtSon = saydam(beyazDoku(RT_DOKU.get(rt)));
			renkSon = renk((r << 16) | (g << 8) | b, Math.min(1, p * f * opak), false);
			zeminKaydet(rt, kenar, olcu, m, false, (renkSon >>> 24) / 255F);
			return true;
		}
		// 1b. Uzun dikey sütun / ışın (Ar-Ge 27 tur 4): gökyüzü zaten mavi kanalda tavanda (≈ 177, 204, 255); üstüne
		//     eklenen her katkılı ışık kırmızı ve yeşili de 240'a iterek pikseli beyaza çevirir: gri bileşeni kısmak (4)
		//     yetmez. Zemin dolgusu gibi saydama çevrilir, en parlak kanalı SUTUN_RENK_TAVANI'nda: gök de duvar da
		//     beyaza gitmez, sütun rengiyle (altın, mor...) okunur. Biçim ve boy değişmez.
		if (dikeyBoy >= SUTUN_BOY) {
			float k = SUTUN_RENK_TAVANI / p;
			int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * k)), g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * k));
			int b = Math.min(255, Math.round((argb & 0xFF) * k));
			rtSon = saydam(beyazDoku(RT_DOKU.get(rt)));
			renkSon = renk((r << 16) | (g << 8) | b, Math.min(1, p * f * SUTUN_OPAK), false);
			KareIsigi.sonSutun++;
			return true;
		}
		// 2-3. Ekran ışığı
		double isik = p * f * RT_DOLULUK.getOrDefault(rt, 0.3F) * pay;
		float tek = kenar ? 2 * TEK_SINIR : TEK_SINIR;
		if (isik > tek) {
			float k = (float) Math.sqrt(tek / isik);
			f *= k;
			isik *= k;
		}
		// 4. Büyük yüzeyin gri bileşeni
		float griK = 1;
		float renkK = 1;
		if (pay > GRI_PAY) {
			griK = (float) Math.sqrt(GRI_PAY / pay);
			// renk bileşeni de, daha yumuşak: büyük parıltı açık arka planda tek kanaldan doyurmasın
			renkK = Math.max(RENK_EN_AZ, (float) Math.sqrt(griK));
			griK = kenar ? Math.max(KENAR_GRI_EN_AZ, (float) Math.sqrt(griK)) : Math.max(GRI_EN_AZ, griK);
			if (kenar) renkK = Math.max(renkK, 0.7F);
		}
		kare.enerji += isik;
		renkSon = KareIsigi.griAyri(olcekleRgb(argb, f), renkK, griK);
		modSon = kenar ? 2 : 1;
		if (bicim == B_ZEMIN) {
			int s = renkSon;
			zeminKaydet(rt, kenar, olcu, m, true, Math.max((s >> 16) & 0xFF, Math.max((s >> 8) & 0xFF, s & 0xFF)) / 255F * ZEMIN_KATKI);
		}
		return true;
	}

	// =========================================================================================================
	// Ar-Ge 27 tur 6: üst üste binen yer dolgularının toplam opaklık tavanı
	// =========================================================================================================
	// Tek tek dolgular tur 4'te inceldi; karışık sahnede (Viktor W + R, Jinx R, sersem halkaları) aynı zemine binen pek çok
	// katman toplanınca zemin yine renge boyanıyordu. Her yere yatay çizim ({@link #yatay}) bir {@link ZeminPayi} kaydı
	// bırakır: yeri, yarıçapı, kaplaması (opaklık × doku doluluğu). Kare sonunda ({@link #zeminTavani}) her kaydın içinden
	// alınan 13 noktada bütün kayıtların kaplaması toplanır; ortalaması sınırı (ZEMIN_TAVAN ile kaydın kendisinden büyüğü;
	// rakip alanında ZEMIN_TAVAN × ZEMIN_RAKIP_PAY) aşan kayıt sınır / ortalama katına iner. Çizim kare sonuna ertelendiğinden çarpan aynı karede uygulanır.
	// Sayılmaz, kısılmaz: büyük alanın ince stil kenarı (sınır çizgisi) ve takım kenarı (doğrudan {@link #halka}).

	/** Bir yer dolgusunun bu karedeki kaydı (havuzdan; kare başında yeniden kullanılır). */
	static final class ZeminPayi {
		double x, y, z;
		float r, a, ort, carpan = 1;
		boolean katki, rakip;
		int stil;
		RenderType rt;

		int uygula(int argb) {
			if (carpan >= 1) return argb;
			return katki ? olcekleRgb(argb, carpan) : olcekleAlfa(argb, carpan);
		}
	}

	private final java.util.ArrayList<ZeminPayi> zeminHavuz = new java.util.ArrayList<>();
	private int zeminSay, zeminTasan;
	/** {@link #zeminTavani} komşu listesi (kare başına yeniden kullanılır). */
	private int[] zeminKomsu = new int[64];
	/** {@link #yatay} çağırıyor: bu ilkel yer dolgusu kaydı bırakabilir. */
	private boolean zeminAday;
	/** {@link #hazirla} çıktısı: bu ilkelin kaydı (yoksa null). */
	private ZeminPayi zeminSon;
	/** Çizilen efektin stili (döküm için). */
	private int stilSu;
	/** Testler/ölçüm (salt okunur): son karenin kayıt sayısı, kısılan kayıt, en yüksek ortalama kaplama, en küçük çarpan. */
	static volatile int sonZeminSayisi, sonZeminKisilan, sonZeminTasan;
	static volatile float sonZeminEnCok, sonZeminEnAzCarpan = 1;

	private void zeminKaydet(RenderType rt, boolean kenar, float olcu, Vec3 m, boolean katkiMi, float opak) {
		if (!zeminAday) return;
		if (kenar && olcu >= DOLGU_ESIGI && !genisKenar(rt, olcu)) return; // büyük alanın sınır çizgisi okunur kalır
		float a = opak * RT_DOLULUK.getOrDefault(rt, 0.3F);
		if (a <= 0.002F) return;
		if (zeminSay >= ZEMIN_EN_COK_KAYIT) { // aşırı kalabalık kare: maliyet sınırlı kalsın, fazlası kısılmadan çizilir
			zeminTasan++;
			return;
		}
		ZeminPayi z;
		if (zeminSay < zeminHavuz.size()) z = zeminHavuz.get(zeminSay);
		else zeminHavuz.add(z = new ZeminPayi());
		zeminSay++;
		z.x = m.x;
		z.y = m.y;
		z.z = m.z;
		z.r = olcu;
		z.a = a;
		z.ort = a;
		z.carpan = 1;
		z.katki = katkiMi;
		z.rakip = sahipTakim != 0 && !dost;
		z.stil = stilSu;
		z.rt = rt;
		zeminSon = z;
	}

	/** Örnek noktaları (birim daire içinde): merkez, 0,5 yarıçapta 6, 0,85 yarıçapta 6 (30° kaydırılmış). */
	private static final float[] ORNEK_X = new float[13], ORNEK_Z = new float[13];

	static {
		for (int k = 1; k <= 12; k++) {
			double aci = Math.toRadians(k <= 6 ? k * 60 : k * 60 + 30), r = k <= 6 ? 0.5 : 0.85;
			ORNEK_X[k] = (float) (Math.cos(aci) * r);
			ORNEK_Z[k] = (float) (Math.sin(aci) * r);
		}
	}

	private void zeminTavani() {
		int n = zeminSay;
		int kisilan = 0;
		float enCok = 0, enAz = 1;
		boolean kapali = KatmanAnahtari.zeminTavaniKapali;
		List<String> dokum = KatmanAnahtari.zeminDokumu ? new java.util.ArrayList<>() : null;
		if (zeminKomsu.length < n) zeminKomsu = new int[Math.max(n, zeminKomsu.length * 2)];
		for (int i = 0; i < n; i++) {
			ZeminPayi zi = zeminHavuz.get(i);
			// Kaba eleme: diski bu diske değmeyen kayıt örnek noktalara girmez (maliyet n² ucuz denetim + 13 × komşu)
			int kn = 0;
			for (int j = 0; j < n; j++) {
				ZeminPayi zj = zeminHavuz.get(j);
				if (Math.abs(zj.y - zi.y) > ZEMIN_YUKSEKLIK) continue;
				double dx = zi.x - zj.x, dz = zi.z - zj.z, rr = zi.r + zj.r;
				if (dx * dx + dz * dz <= rr * rr) zeminKomsu[kn++] = j;
			}
			double top = 0;
			for (int k = 0; k < 13; k++) {
				double px = zi.x + ORNEK_X[k] * zi.r, pz = zi.z + ORNEK_Z[k] * zi.r;
				for (int q = 0; q < kn; q++) {
					ZeminPayi zj = zeminHavuz.get(zeminKomsu[q]);
					double dx = px - zj.x, dz = pz - zj.z;
					if (dx * dx + dz * dz <= (double) zj.r * zj.r) top += zj.a;
				}
			}
			zi.ort = (float) (top / 13);
			float sinir = Math.max(ZEMIN_TAVAN * (zi.rakip ? ZEMIN_RAKIP_PAY : 1), zi.a);
			zi.carpan = kapali || zi.ort <= sinir ? 1F : sinir / zi.ort;
			if (zi.carpan < 1) kisilan++;
			enCok = Math.max(enCok, zi.ort);
			enAz = Math.min(enAz, zi.carpan);
			if (dokum != null) {
				Identifier d = RT_DOKU.get(zi.rt);
				String ad = d == null ? "?" : d.getPath().substring(d.getPath().lastIndexOf('/') + 1).replace(".png", "");
				dokum.add(String.format(java.util.Locale.ROOT, "%d %s %s%s r=%.2f a=%.3f ort=%.3f c=%.2f @%.1f,%.1f,%.1f", zi.stil, ad,
						zi.katki ? "katki" : "saydam", zi.rakip ? " rakip" : "", zi.r, zi.a, zi.ort, zi.carpan, zi.x, zi.y, zi.z));
			}
		}
		sonZeminSayisi = n;
		sonZeminTasan = zeminTasan;
		sonZeminKisilan = kisilan;
		sonZeminEnCok = enCok;
		sonZeminEnAzCarpan = enAz;
		if (dokum != null) KatmanAnahtari.zeminDokumu(dokum);
	}

	private static int olcekleRgb(int argb, float f) {
		if (f >= 1) return argb;
		int r = (int) (((argb >> 16) & 0xFF) * f), g = (int) (((argb >> 8) & 0xFF) * f), b = (int) ((argb & 0xFF) * f);
		return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
	}

	private static int olcekleAlfa(int argb, float f) {
		if (f >= 1) return argb;
		return ((int) (((argb >>> 24) & 0xFF) * f) << 24) | (argb & 0xFFFFFF);
	}

	/**
	 * Takım kenarı (Ar-Ge 27 sorun 2): yer alanının sınırında takım rengi çizgi. Dost (benim takımım) ince düz mavi, kendi
	 * efektim biraz kalın ve tam opak, rakip daha kalın ve kesikli kırmızı (renk tek ipucu olmasın: renk körü de ayırır).
	 * Koyu alt bant beyaz zeminde ve parlak dolgu üstünde çizgiyi seçilir kılar. Sahipsiz (nötr) efekt ve ayar kapalıyken
	 * çizilmez. Saydam (katkısız) çizilir: üstüne binen ışıkla beyaza gitmez.
	 * @param gorunur 0..1 (efektin kendi açılıp kapanması)
	 */
	public void takimKenari(Vec3 m, float r, float gorunur) {
		if (!efektte || sahipTakim == 0 || r < KENAR_EN_AZ || gorunur <= 0.02F) return;
		if (!com.kuzencraft.sampiyonlar.client.GorunumAyari.get().alanKenariTakimRengi) return;
		int rgb = com.kuzencraft.sampiyonlar.client.TakimRengi.iliskiRengi(dost);
		float a = gorunur * (kendi ? 1F : dost ? 0.85F : 0.95F) * (dost && !kendi ? Math.max(0.6F, iliskiCarpani) : 1F);
		float genis = kendi ? 0.13F : dost ? 0.10F : 0.17F;
		int parca = Math.max(24, Math.min(128, Math.round(r * 6))) / 4 * 4;
		boolean kesikli = !dost;
		Vec3 mm = m.add(0, 0.03, 0);
		RenderType rt = saydam("beyaz");
		KatmanAnahtari.takimKenari++; // testler: salt okunur sayaç
		halka(rt, mm, r, genis + 0.10F, parca, kesikli, renk(0x0A0E18, 0.55F * a, false));
		halka(rt, mm.add(0, 0.005, 0), r, genis, parca, kesikli, renk(rgb, a, false));
	}

	// =========================================================================================================
	// Ar-Ge 27 tur 6: mermi ve ışında sahiplik (yer alanındaki takım kenarının eşi)
	// =========================================================================================================
	// Kalabalıkta bir merminin/ışının dosta mı rakibe mi ait olduğu renginden anlaşılmıyordu (stil rengi şampiyona sabit).
	// Bilgi pakette zaten var ({@code GorselPayload.sahip}: takım + "kendi" biti; varlık kimliği yok, sis kuralı aynı): yeni
	// paket alanı gerekmez. Merkezde çizilir (stil sınıflarına dokunulmaz), saydam ve katkısız (beyaza gitmez), ışık tavanı
	// ve opaklık tavanı işaretleri kısmaz. Takım kenarındaki gibi dost düz, rakip kesikli ve daha kalın: renk körü de ayırır.

	/** Sahiplik işareti çizilir mi (sahipli efekt, ayar açık, görünür). */
	private boolean isaretCizilir(float gorunur) {
		return efektte && sahipTakim != 0 && gorunur > 0.02F && !KatmanAnahtari.sahiplikKapali && com.kuzencraft.sampiyonlar.client.GorunumAyari.get().mermiIsinIsareti;
	}

	/** İşaretin opaklığı: takım kenarıyla aynı kural (dost biraz soluk, dost yoğunluk ayarı en az 0,6). */
	private float isaretOpak(float gorunur) {
		return gorunur * (kendi ? 1F : dost ? 0.85F : 0.95F) * (dost && !kendi ? Math.max(0.6F, iliskiCarpani) : 1F);
	}

	/** {@link KatmanAnahtari#SAHIPLIK} sırası: 0 dost, 1 rakip, 2 kendi (+3 ışın). */
	private int isaretTuru() {
		return kendi ? 2 : dost ? 0 : 1;
	}

	/**
	 * Yön atışı mermisinin çevresinde kameraya dönük takım renkli ince halka ({@link Efektler.Mermi#ciz}). Yarıçap mermi
	 * boyuyla, kalınlık uzaklıkla en az ekran payı kadar; rakip halkası kesikli ve kalın. Koyu alt bant parlak mermi ve açık
	 * gök önünde de seçilir kılar.
	 * @param boyut merminin boyu (blok) @param gorunur 0..1
	 */
	public void mermiSahipligi(Vec3 p, float boyut, float gorunur) {
		if (!isaretCizilir(gorunur)) return;
		float yakin = yakinlik(p);
		if (yakin <= 0) return;
		int rgb = com.kuzencraft.sampiyonlar.client.TakimRengi.iliskiRengi(dost);
		float a = isaretOpak(gorunur) * yakin;
		float r = Math.max(MERMI_HALKA_EN_AZ, Math.min(MERMI_HALKA_EN_COK, boyut * MERMI_HALKA_ORAN));
		float kalin = isaretKalinligi(dost ? MERMI_HALKA_DOST : MERMI_HALKA_RAKIP, p.distanceTo(kamera));
		RenderType rt = saydam("beyaz");
		ekranHalkasi(rt, p, r, kalin * 2.2F, !dost, renk(0x0A0E18, 0.5F * a, false));
		ekranHalkasi(rt, p, r, kalin, !dost, renk(rgb, a, false));
		KatmanAnahtari.sahiplik(isaretTuru(), rgb);
	}

	/** Kameraya dönük halka çizgisi (ekran düzleminde). Kesikliyse dört parçadan biri boş. */
	private void ekranHalkasi(RenderType rt, Vec3 m, float r, float genislik, boolean kesikli, int argb) {
		Vec3 sag = CanCubugu.ekranSag(this), ust = CanCubugu.ekranUst(this);
		Vec3 o = m.subtract(kamera);
		float ri = Math.max(0, r - genislik / 2), rd = r + genislik / 2;
		int parca = 24;
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rt, (pose, b) -> {
			for (int i = 0; i < parca; i++) {
				if (kesikli && i % 4 == 3) continue;
				double a0 = i * Math.PI * 2 / parca, a1 = (i + 1) * Math.PI * 2 / parca;
				Vec3 y0 = sag.scale(Math.cos(a0)).add(ust.scale(Math.sin(a0))), y1 = sag.scale(Math.cos(a1)).add(ust.scale(Math.sin(a1)));
				Vec3 p0 = o.add(y0.scale(ri)), p1 = o.add(y0.scale(rd)), p2 = o.add(y1.scale(rd)), p3 = o.add(y1.scale(ri));
				v(b, pose, (float) p0.x, (float) p0.y, (float) p0.z, 0, 0, argb);
				v(b, pose, (float) p1.x, (float) p1.y, (float) p1.z, 0, 1, argb);
				v(b, pose, (float) p2.x, (float) p2.y, (float) p2.z, 1, 1, argb);
				v(b, pose, (float) p3.x, (float) p3.y, (float) p3.z, 1, 0, argb);
			}
		});
	}

	// Işın ekseni izi: stilin o karede a→b boyunca gerçekten çizdiği parça ({@link #isinIzleBasla} … {@link #isinSahipligi}).
	// Uzayan ışın (Kesici Işın, Saplama, alev dalgası...) varacağı yeri şerit önceden göstermesin; ışın paketindeki "genislik"
	// bazı stillerde koni açısı / koni eni olduğundan şerit aralığı da çizilen parçadan alınır. Stil sınıflarına dokunulmaz.
	private boolean isinIzle;
	private Vec3 izA = Vec3.ZERO, izE = Vec3.ZERO;
	private double izBoy, izMin, izMax, izTumMax;
	private float izGen;

	/** {@link Efektler.Isin#ciz}: stil çizmeden önce eksen izini başlatır. */
	void isinIzleBasla(Vec3 a, Vec3 b) {
		Vec3 yon = b.subtract(a);
		izBoy = yon.length();
		isinIzle = efektte && izBoy >= 1.0E-4;
		if (!isinIzle) return;
		izA = a;
		izE = yon.scale(1 / izBoy);
		izMin = Double.MAX_VALUE;
		izMax = izTumMax = -Double.MAX_VALUE;
		izGen = 0;
	}

	/** Çizilen parça (p→q, eni {@code en}) ışın eksenine oturuyorsa izin aralığına ve enine katılır. */
	private void isinIzKaydet(Vec3 p, Vec3 q, float en) {
		if (!isinIzle) return;
		Vec3 dp = p.subtract(izA), dq = q.subtract(izA);
		double tp = dp.dot(izE), tq = dq.dot(izE);
		izTumMax = Math.max(izTumMax, Math.max(tp, tq));
		if (dp.subtract(izE.scale(tp)).lengthSqr() > ISIN_EKSEN_PAY * ISIN_EKSEN_PAY
				|| dq.subtract(izE.scale(tq)).lengthSqr() > ISIN_EKSEN_PAY * ISIN_EKSEN_PAY) return;
		izMin = Math.min(izMin, Math.max(0, Math.min(tp, tq)));
		izMax = Math.max(izMax, Math.min(izBoy, Math.max(tp, tq)));
		izGen = Math.max(izGen, en);
	}

	/**
	 * Işının iki yanında takım renkli ince kenar şeridi ({@link Efektler.Isin#ciz}, stil çizdikten sonra): yalnız stilin bu
	 * karede eksen boyunca çizdiği aralıkta, çizilen en geniş parçanın eninin yarısı + aralık kadar dışta, kameraya dönük.
	 * Eksende parça yoksa (koni, direk, diken) çizilmez. Rakip şeridi kesikli ve kalın.
	 * @param gorunur 0..1
	 */
	public void isinSahipligi(float gorunur) {
		boolean iz = isinIzle;
		isinIzle = false;
		if (!iz || !isaretCizilir(gorunur) || izMax - izMin < 0.2) return;
		Vec3 a = izA.add(izE.scale(izMin)), b = izA.add(izE.scale(izMax));
		int rgb = com.kuzencraft.sampiyonlar.client.TakimRengi.iliskiRengi(dost);
		float al = isaretOpak(gorunur);
		RenderType rt = saydam("beyaz");
		for (int taraf = -1; taraf <= 1; taraf += 2) isinSeridi(rt, a, b, taraf, izGen / 2 + ISIN_KENAR_ARALIK, !dost, rgb, al);
		int tur = isaretTuru();
		KatmanAnahtari.sahiplik(3 + tur, rgb);
		float[] kayit = KatmanAnahtari.ISIN_IZ[tur];
		kayit[0] = (float) izMin;
		kayit[1] = (float) izMax;
		kayit[2] = (float) izTumMax;
		kayit[3] = (float) izBoy;
	}

	/**
	 * İşaret çizgisinin kalınlığı (blok): uzakta ekranda aşağı yukarı sabit (uzaklık × {@link #ISARET_EKRAN_PAY}, rakip 1,6 kat),
	 * orta uzaklıkta en az {@code enAz}; {@link #ISARET_YAKIN_MESAFE}'den yakında bu en az da uzaklıkla incelir (kameranın
	 * yanından geçen ışının şeridi ekranda kalın bant olmasın).
	 */
	private float isaretKalinligi(float enAz, double uzaklik) {
		return Math.max(enAz * (float) Math.min(1, uzaklik / ISARET_YAKIN_MESAFE), (float) (uzaklik * ISARET_EKRAN_PAY * (dost ? 1 : 1.6)));
	}

	/**
	 * Işının bir yanındaki şerit (a→b, eksenden {@code ofsTaban} + kalınlığın yarısı dışta). Parça parça çizilir: her parçanın
	 * kalınlığı ve kameraya dönük yanı kendi uzaklığından ({@link #isaretKalinligi}), kameraya çok yakın parça solar
	 * ({@link #yakinlik}, mermi halkasıyla aynı). Önce koyu alt bant (2,2 kat), sonra takım rengi; kesikliyse dört parçadan biri boş.
	 */
	private void isinSeridi(RenderType rt, Vec3 a, Vec3 b, int taraf, float ofsTaban, boolean kesikli, int rgb, float al) {
		Vec3 yon = b.subtract(a);
		double boy = yon.length();
		int parca = Math.max(kesikli ? 4 : 1, (int) Math.ceil(boy / ISIN_KESIK));
		float enAz = dost ? ISIN_KENAR_DOST : ISIN_KENAR_RAKIP;
		float[] xyz = new float[parca * 24];
		int[] renkler = new int[parca * 2];
		int say = 0;
		for (int i = 0; i < parca; i++) {
			if (kesikli && i % 4 == 3) continue;
			Vec3 p0 = a.add(yon.scale((double) i / parca)), p1 = a.add(yon.scale((double) (i + 1) / parca));
			Vec3 m = p0.add(p1).scale(0.5);
			float yakin = yakinlik(m);
			if (yakin <= 0) continue;
			Vec3 yan = yon.cross(kamera.subtract(m));
			if (yan.lengthSqr() < 1.0E-8) yan = yon.cross(new Vec3(0, 1, 0));
			if (yan.lengthSqr() < 1.0E-8) continue;
			yan = yan.normalize();
			float kalin = isaretKalinligi(enAz, m.distanceTo(kamera));
			Vec3 merkez = yan.scale(taraf * (ofsTaban + kalin / 2)).subtract(kamera);
			for (int kat = 0; kat < 2; kat++) {
				Vec3 k = yan.scale((kat == 0 ? kalin * 2.2F : kalin) / 2);
				Vec3[] q = {p0.add(merkez).subtract(k), p0.add(merkez).add(k), p1.add(merkez).add(k), p1.add(merkez).subtract(k)};
				int o = (say * 2 + kat) * 12;
				for (int j = 0; j < 4; j++) {
					xyz[o + j * 3] = (float) q[j].x;
					xyz[o + j * 3 + 1] = (float) q[j].y;
					xyz[o + j * 3 + 2] = (float) q[j].z;
				}
				renkler[say * 2 + kat] = kat == 0 ? renk(0x0A0E18, 0.5F * al * yakin, false) : renk(rgb, al * yakin, false);
			}
			say++;
		}
		if (say == 0) return;
		final int n = say;
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rt, (pose, buf) -> {
			for (int kat = 0; kat < 2; kat++) { // koyu bantlar önce
				for (int i = 0; i < n; i++) {
					int o = (i * 2 + kat) * 12, argb = renkler[i * 2 + kat];
					v(buf, pose, xyz[o], xyz[o + 1], xyz[o + 2], 0, 0, argb);
					v(buf, pose, xyz[o + 3], xyz[o + 4], xyz[o + 5], 0, 1, argb);
					v(buf, pose, xyz[o + 6], xyz[o + 7], xyz[o + 8], 1, 1, argb);
					v(buf, pose, xyz[o + 9], xyz[o + 10], xyz[o + 11], 1, 0, argb);
				}
			}
		});
	}

	/** Kenar dokularının dış sınırı / yarıçap (halka_kalin 0,97, halka_ince 0,95; {@link #yatay} takım kenarı). */
	static final float DIS_KENAR = 0.96F;

	/** Bundan küçük alana (iz lekesi, küçük tuzak) takım kenarı çizilmez: kalabalıkta halka yığını olur. */
	static final float KENAR_EN_AZ = 1.2F;

	/** Yere yatay halka çizgisi (sabit dünya kalınlığı). Kesikliyse dört parçadan üçü çizilir. */
	public void halka(RenderType rt, Vec3 m, float r, float genislik, int parca, boolean kesikli, int argb) {
		float x0 = (float) (m.x - kamera.x), y0 = (float) (m.y - kamera.y), z0 = (float) (m.z - kamera.z);
		float ri = Math.max(0, r - genislik / 2), rd = r + genislik / 2;
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rt, (pose, b) -> {
			for (int i = 0; i < parca; i++) {
				if (kesikli && i % 4 == 3) continue;
				double a0 = i * Math.PI * 2 / parca, a1 = (i + 1) * Math.PI * 2 / parca;
				float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
				v(b, pose, x0 + c0 * ri, y0, z0 + s0 * ri, 0, 0, argb);
				v(b, pose, x0 + c0 * rd, y0, z0 + s0 * rd, 0, 1, argb);
				v(b, pose, x0 + c1 * rd, y0, z0 + s1 * rd, 1, 1, argb);
				v(b, pose, x0 + c1 * ri, y0, z0 + s1 * ri, 1, 0, argb);
			}
		});
	}

	private static void v(VertexConsumer b, PoseStack.Pose p, float x, float y, float z, float u, float vv, int argb) {
		b.addVertex(p, x, y, z).setColor(argb).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0);
	}

	/** Kameraya çok yakın efektler ekranı kaplamasın: 0,6 bloktan yakında görünmez, 1,8 bloğa kadar solar. */
	private float yakinlik(Vec3 p) {
		double d = p.distanceTo(kamera);
		return (float) Math.max(0, Math.min(1, (d - 0.6) / 1.2));
	}

	private static int olcekle(int argb, float f) {
		if (f >= 1) return argb;
		int a = (int) (((argb >>> 24) & 0xFF) * f), r = (int) (((argb >> 16) & 0xFF) * f);
		int g = (int) (((argb >> 8) & 0xFF) * f), b = (int) ((argb & 0xFF) * f);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/**
	 * Kameraya dönük yazı (isim etiketi gibi), duvar arkasından da görünür. Uzaktayken küçülüp okunmaz olmasın diye
	 * 8 bloktan ötede mesafeyle büyür (ekranda aşağı yukarı sabit boy, LoL'deki altın yazısı gibi).
	 * @param olcek 1 = isim etiketi boyu
	 */
	public void yazi(Vec3 p, String metin, int argb, float olcek) {
		var font = net.minecraft.client.Minecraft.getInstance().font;
		var satir = net.minecraft.network.chat.Component.literal(metin).getVisualOrderText();
		float mesafe = (float) p.distanceTo(kamera);
		float k = 0.025F * olcek * Math.max(1, mesafe / 8F);
		poz.pushPose();
		poz.translate((float) (p.x - kamera.x), (float) (p.y - kamera.y), (float) (p.z - kamera.z));
		poz.rotate(kameraYon);
		poz.scale(k, -k, k);
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitText(poz, -font.width(satir) / 2F, 0, satir, true, net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH,
				LightCoordsUtil.FULL_BRIGHT, argb, 0, 0);
		poz.popPose();
	}

	/** Kameraya dönük kare. @param boyut kenar uzunluğu (blok) @param donme ekran düzleminde dönme (radyan) */
	public void kure(RenderType rt, Vec3 p, float boyut, float donme, int argb0) {
		float yakin = yakinlik(p);
		if (yakin <= 0) return;
		if (!hazirla(rt, olcekle(argb0, yakin), p, boyut * boyut * 0.785, boyut / 2, B_KURE)) return;
		final int renk = renkSon, mod = modSon;
		final KareIsigi k = kare;
		final RenderType rs = rtSon;
		poz.pushPose();
		poz.translate((float) (p.x - kamera.x), (float) (p.y - kamera.y), (float) (p.z - kamera.z));
		poz.rotate(kameraYon);
		if (donme != 0) poz.rotate(Axis.ZP.rotation(donme));
		poz.scale(boyut, boyut, boyut);
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rs, (pose, b) -> {
			int argb = k.uygula(renk, mod);
			v(b, pose, -0.5F, -0.5F, 0, 0, 1, argb);
			v(b, pose, 0.5F, -0.5F, 0, 1, 1, argb);
			v(b, pose, 0.5F, 0.5F, 0, 1, 0, argb);
			v(b, pose, -0.5F, 0.5F, 0, 0, 0, argb);
		});
		poz.popPose();
	}

	/**
	 * İki nokta arası, kameraya dönük şerit. Doku: U uzunluk boyunca (tekrarlanır), V genişlik boyunca.
	 * @param u0 başlangıç U (kaydırmak için zamanla değiştir) @param uUzunluk dokunun kaç kez tekrarlanacağı
	 * @param yanKaydir şeridi yan yönde kaydır (ışının kenar renkleri için, blok)
	 */
	public void serit(RenderType rt, Vec3 a, Vec3 b, float genislik, int argb0, float u0, float uUzunluk, float yanKaydir) {
		Vec3 yon = b.subtract(a);
		if (yon.lengthSqr() < 1.0E-6) return;
		Vec3 orta = a.add(b).scale(0.5);
		if (!hazirla(rt, argb0, orta, yon.length() * genislik, genislik / 2, B_CIZGI, dikeyUzanim(a, b))) return;
		isinIzKaydet(a, b, genislik + 2 * Math.abs(yanKaydir));
		final int renk = renkSon, mod = modSon;
		final KareIsigi kI = kare;
		final RenderType rs = rtSon;
		Vec3 kameraya = kamera.subtract(orta);
		Vec3 yan = yon.cross(kameraya);
		if (yan.lengthSqr() < 1.0E-8) yan = yon.cross(new Vec3(0, 1, 0));
		if (yan.lengthSqr() < 1.0E-8) yan = new Vec3(1, 0, 0);
		yan = yan.normalize();
		Vec3 k = yan.scale(genislik / 2);
		Vec3 kay = yan.scale(yanKaydir);
		Vec3 a1 = a.add(kay).subtract(k).subtract(kamera), a2 = a.add(kay).add(k).subtract(kamera);
		Vec3 b1 = b.add(kay).subtract(k).subtract(kamera), b2 = b.add(kay).add(k).subtract(kamera);
		float u1 = u0 + uUzunluk;
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rs, (pose, buf) -> {
			int argb = kI.uygula(renk, mod);
			v(buf, pose, (float) a1.x, (float) a1.y, (float) a1.z, u0, 0, argb);
			v(buf, pose, (float) a2.x, (float) a2.y, (float) a2.z, u0, 1, argb);
			v(buf, pose, (float) b2.x, (float) b2.y, (float) b2.z, u1, 1, argb);
			v(buf, pose, (float) b1.x, (float) b1.y, (float) b1.z, u1, 0, argb);
		});
	}

	/**
	 * Hacimli ışın: {@code a}→{@code b} ekseni etrafında {@code kenar} yüzlü tüp. Her açıdan (ışının içinden bakarken bile)
	 * dolu görünür. Kameraya çok yakın başlangıç ileri kaydırılır. Doku: U uzunluk boyunca, V yüz boyunca.
	 * @param yanKaydir tüpü ışına dik, yatay yönde kaydır (kenar renkleri için)
	 */
	public void tup(RenderType rt, Vec3 a0, Vec3 b, float yaricap, int kenar, int argb0, float u0, float uUzunluk, float yanKaydir) {
		Vec3 yon = b.subtract(a0);
		double boy = yon.length();
		if (boy < 1.0E-4) return;
		Vec3 e = yon.scale(1 / boy);
		// Kameraya 1,5 bloktan yakın başlangıcı ileri al
		Vec3 a = a0;
		double t = kamera.subtract(a0).dot(e);
		if (t > -1.5 && t < boy && kamera.distanceTo(a0.add(e.scale(Math.max(0, t)))) < yaricap + 1.0) {
			double ileri = Math.max(0, t) + 1.5;
			if (ileri >= boy) return;
			a = a0.add(e.scale(ileri));
		}
		Vec3 yukari = Math.abs(e.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
		Vec3 x = e.cross(yukari).normalize(), y = x.cross(e).normalize();
		Vec3 kay = x.scale(yanKaydir);
		Vec3 ka = a.add(kay).subtract(kamera), kb = b.add(kay).subtract(kamera);
		float u1 = u0 + uUzunluk * (float) (a.distanceTo(b) / boy);
		if (!hazirla(rt, argb0, a.add(b).scale(0.5), a.distanceTo(b) * yaricap * 2, yaricap, B_CIZGI, dikeyUzanim(a, b))) return;
		isinIzKaydet(a, b, 2 * yaricap + 2 * Math.abs(yanKaydir));
		final int renk = renkSon, mod = modSon;
		final KareIsigi kI = kare;
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rtSon, (pose, buf) -> {
			int argb = kI.uygula(renk, mod);
			for (int i = 0; i < kenar; i++) {
				double t0 = i * Math.PI * 2 / kenar, t1 = (i + 1) * Math.PI * 2 / kenar;
				Vec3 o0 = x.scale(Math.cos(t0) * yaricap).add(y.scale(Math.sin(t0) * yaricap));
				Vec3 o1 = x.scale(Math.cos(t1) * yaricap).add(y.scale(Math.sin(t1) * yaricap));
				v(buf, pose, (float) (ka.x + o0.x), (float) (ka.y + o0.y), (float) (ka.z + o0.z), u0, 0, argb);
				v(buf, pose, (float) (ka.x + o1.x), (float) (ka.y + o1.y), (float) (ka.z + o1.z), u0, 1, argb);
				v(buf, pose, (float) (kb.x + o1.x), (float) (kb.y + o1.y), (float) (kb.z + o1.z), u1, 1, argb);
				v(buf, pose, (float) (kb.x + o0.x), (float) (kb.y + o0.y), (float) (kb.z + o0.z), u1, 0, argb);
			}
		});
	}

	/** Zemine yatay şerit (iki uç arası, yatay genişlik). Doku: U uzunluk boyunca, V genişlik boyunca. */
	public void zeminSerit(RenderType rt, Vec3 a, Vec3 b, float genislik, int argb0, float u0, float uUzunluk) {
		Vec3 yon = new Vec3(b.x - a.x, 0, b.z - a.z);
		if (yon.lengthSqr() < 1.0E-6) return;
		if (!hazirla(rt, argb0, a.add(b).scale(0.5), yon.length() * genislik, genislik / 2, B_ZEMIN)) return;
		final int renk = renkSon, mod = modSon;
		final KareIsigi kI = kare;
		final RenderType rs = rtSon;
		Vec3 yan = new Vec3(-yon.z, 0, yon.x).normalize().scale(genislik / 2);
		Vec3 a1 = a.subtract(yan).subtract(kamera), a2 = a.add(yan).subtract(kamera);
		Vec3 b1 = b.subtract(yan).subtract(kamera), b2 = b.add(yan).subtract(kamera);
		float u1 = u0 + uUzunluk;
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rs, (pose, buf) -> {
			int argb = kI.uygula(renk, mod);
			v(buf, pose, (float) a1.x, (float) a1.y, (float) a1.z, u0, 0, argb);
			v(buf, pose, (float) a2.x, (float) a2.y, (float) a2.z, u0, 1, argb);
			v(buf, pose, (float) b2.x, (float) b2.y, (float) b2.z, u1, 1, argb);
			v(buf, pose, (float) b1.x, (float) b1.y, (float) b1.z, u1, 0, argb);
		});
	}

	/** İki zemin noktası arasında dikey panel (rüzgar perdesi). U: a→b boyunca (tekrarlanır), V: üst (0) → alt (1). */
	public void panel(RenderType rt, Vec3 a, Vec3 b, float yukseklik, int argb0, float u0, float uUzunluk) {
		Vec3 ka = a.subtract(kamera), kb = b.subtract(kamera);
		float u1 = u0 + uUzunluk;
		if (!hazirla(rt, argb0, a.add(b).scale(0.5).add(0, yukseklik / 2, 0), a.distanceTo(b) * yukseklik, yukseklik / 2, B_DUVAR,
				Math.abs(yukseklik))) return;
		isinIzKaydet(a, b, 0);
		final int renk = renkSon, mod = modSon;
		final KareIsigi kI = kare;
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rtSon, (pose, buf) -> {
			int argb = kI.uygula(renk, mod);
			v(buf, pose, (float) ka.x, (float) ka.y, (float) ka.z, u0, 1, argb);
			v(buf, pose, (float) kb.x, (float) kb.y, (float) kb.z, u1, 1, argb);
			v(buf, pose, (float) kb.x, (float) kb.y + yukseklik, (float) kb.z, u1, 0, argb);
			v(buf, pose, (float) ka.x, (float) ka.y + yukseklik, (float) ka.z, u0, 0, argb);
		});
	}

	/** Bu varlık kameranın kendisi mi ve birinci şahıs mı? (kendi gövdene çizilen efektler ekranı kaplamasın) */
	public static boolean kendiGozunden(net.minecraft.world.entity.Entity e) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		return e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
	}

	/** Yere yatay kare (merkezli, kenarı 2×yarıçap). */
	public void yatay(RenderType rt, Vec3 m, float yaricap, float donme, int argb0) {
		float c = (float) Math.cos(donme) * yaricap, s = (float) Math.sin(donme) * yaricap;
		float x = (float) (m.x - kamera.x), y = (float) (m.y - kamera.y), z = (float) (m.z - kamera.z);
		kenarEkle = false;
		zeminAday = true;
		boolean ciz;
		try {
			ciz = hazirla(rt, argb0, m, 4.0 * yaricap * yaricap, yaricap, B_ZEMIN);
		} finally {
			zeminAday = false;
		}
		if (!ciz) return;
		final int renk = renkSon, mod = modSon;
		final KareIsigi kI = kare;
		final ZeminPayi zp = zeminSon; // Ar-Ge 27 tur 6: toplam opaklık tavanı (kare sonunda hesaplanır)
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rtSon, (pose, b) -> {
			int argb = kI.uygula(renk, mod);
			if (zp != null) argb = zp.uygula(argb);
			v(b, pose, x - c + s, y, z - s - c, 0, 0, argb);
			v(b, pose, x - c - s, y, z - s + c, 0, 1, argb);
			v(b, pose, x + c - s, y, z + s + c, 1, 1, argb);
			v(b, pose, x + c + s, y, z + s - c, 1, 0, argb);
		});
		if (kenarEkle) {
			kenarEkle = false;
			// efektin kendi solması: katkılı renkte parlaklık (en parlak kanal)
			int pk = Math.max((argb0 >> 16) & 0xFF, Math.max((argb0 >> 8) & 0xFF, argb0 & 0xFF));
			takimKenari(m, yaricap * DIS_KENAR, Math.min(1F, pk / 255F * 1.5F));
		}
	}

	/**
	 * Dikey kare: tabanı {@code taban}'da, Y etrafında {@code aci} kadar dönmüş, üst kısmı {@code egim} kadar
	 * (radyan, dışa doğru) yatık. Diken, kanat, rüzgar perdesi parçası için.
	 */
	public void dikey(RenderType rt, Vec3 taban, float genislik, float yukseklik, float aci, float egim, int argb0) {
		float yx = (float) Math.cos(aci), yz = (float) Math.sin(aci); // genişlik yönü
		float dx = -yz, dz = yx;                                       // dışa doğru
		float h = genislik / 2;
		float ex = (float) Math.sin(egim) * yukseklik, ey = (float) Math.cos(egim) * yukseklik;
		float x = (float) (taban.x - kamera.x), y = (float) (taban.y - kamera.y), z = (float) (taban.z - kamera.z);
		if (!hazirla(rt, argb0, taban.add(0, yukseklik / 2, 0), genislik * yukseklik, genislik / 2, B_DUVAR, Math.abs(ey))) return;
		final int renk = renkSon, mod = modSon;
		final KareIsigi kI = kare;
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rtSon, (pose, b) -> {
			int argb = kI.uygula(renk, mod);
			v(b, pose, x - yx * h, y, z - yz * h, 0, 1, argb);
			v(b, pose, x + yx * h, y, z + yz * h, 1, 1, argb);
			v(b, pose, x + yx * h + dx * ex, y + ey, z + yz * h + dz * ex, 1, 0, argb);
			v(b, pose, x - yx * h + dx * ex, y + ey, z - yz * h + dz * ex, 0, 0, argb);
		});
	}

	/** Dikey silindir duvar. Doku: U çevre boyunca ({@code uTekrar} kez), V yukarıdan (0) aşağıya (1). */
	public void silindir(RenderType rt, Vec3 taban, float yaricap, float yukseklik, int parca, int argb0, float uTekrar, float uKaydir) {
		float x0 = (float) (taban.x - kamera.x), y0 = (float) (taban.y - kamera.y), z0 = (float) (taban.z - kamera.z);
		// Ekranda görünen: ön ve arka yüz (2 × çap × yükseklik)
		if (!hazirla(rt, argb0, taban.add(0, yukseklik / 2, 0), 4.0 * yaricap * Math.abs(yukseklik), yaricap, B_DUVAR,
				Math.abs(yukseklik))) return;
		final int renk = renkSon, mod = modSon;
		final KareIsigi kI = kare;
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		toplayici.submitCustomGeometry(poz, rtSon, (pose, b) -> {
			int argb = kI.uygula(renk, mod);
			for (int i = 0; i < parca; i++) {
				double a0 = i * Math.PI * 2 / parca, a1 = (i + 1) * Math.PI * 2 / parca;
				float xa = x0 + (float) Math.cos(a0) * yaricap, za = z0 + (float) Math.sin(a0) * yaricap;
				float xb = x0 + (float) Math.cos(a1) * yaricap, zb = z0 + (float) Math.sin(a1) * yaricap;
				float ua = uKaydir + uTekrar * i / parca, ub = uKaydir + uTekrar * (i + 1) / parca;
				v(b, pose, xa, y0, za, ua, 1, argb);
				v(b, pose, xb, y0, zb, ub, 1, argb);
				v(b, pose, xb, y0 + yukseklik, zb, ub, 0, argb);
				v(b, pose, xa, y0 + yukseklik, za, ua, 0, argb);
			}
		});
	}
}
