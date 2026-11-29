package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.o;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.olcek;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.BuharGolemi;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.VarlikModeli;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import java.util.EnumSet;
import java.util.Map;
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
 * Buhar Golemi tam modeli (oyuncu modelinin yerine): pirinçten, buharla çalışan iri bir makine. Gövde yuvarlak bir kazan
 * (artı biçimli iki kutu: önden ve yandan sekizgen okunur; perçinli bantlar, önünde basınç göstergesi ve titreyen ibresi,
 * arkasında kor ızgaralı ocak kapağı ve iki egzoz borusu), kazanın kapağına oturan kutu kafa (iki yuvarlak sarı mercek göz,
 * ızgara ağız = aşağı inebilen alt plaka, yanlarda cıvata kulaklar, tepede tüten baca), demir bel körüğü ve kalça, top
 * omuz mafsallı ince demir üst kol, iri pirinç ön kol (içinde katlı piston çubuğu: kol fırlatmada uzar) ve üç parmaklı demir
 * el, demir uyluk, pirinç baldır ve ağır çizme. Bacaya bağlı iki buhar bulutu sürekli yükselip söner. Boy ~2,5 blok.
 * <p>
 * Görünüş bayrağı {@link BuharGolemi#BAYRAK_YUMRUK}: yüklü yumruk hazırken sağ bilekte iki kıvılcımlı bobin halkası belirir.
 * <p>
 * Doku 128x128 ({@code araclar/model/buhar_golemi.py}); kutuların doku yerleri {@link #YER}'de, betikteki {@code YER} ile aynı.
 * <p>
 * Klipler (kendi kliplerinin süreleri {@code lol/sampiyonlar/buhar_golemi.json → mcKlipSuresi}):
 * <ul>
 *   <li>düz vuruş sırayla {@link Klipler#PENCE} ve {@link Klipler#SOL_PENCE}; yüklü yumruk hazırken vuruş sunucunun özel
 *       0'ı {@link #YUKARI_YUMRUK} (aşağıdan yukarı savurur, 0,36);</li>
 *   <li>Q {@link #KOL_FIRLATMA} (0,75 sn): sağ kolu geri kurar, 0,33'te (= 0,25 sn gecikme) öne fırlatır, ön kolun içindeki
 *       piston çubuğu uzar ve el ileri kayar; uzak durur, geri toplanır;</li>
 *   <li>W {@link #BUHAR_SALMA} (0,8 sn): çömelip kazanı sarsar, bacadan iri buhar çıkar, kollar pistonlar gibi pompalar;</li>
 *   <li>E {@link #YUMRUK_KURMA} (0,5 sn): sağ yumruğunu yüzüne kaldırıp sıkar, bileği döner;</li>
 *   <li>R {@link #BOSALMA} (0,6 sn): kollarını toplar, 0,42'de (= 0,25 sn) iki yana savurup açar, başı geri, ağız açık,
 *       ibre tam tur;</li>
 *   <li>geri çağırma {@link Klipler#OTURMA}.</li>
 * </ul>
 * Sürekli hareket: bakış, motor titreşimi, ibre, buhar bulutları, sert adımlı yürüme. Birinci şahısta pirinç ön kol ve el.
 */
@ModelSahibi(BuharGolemi.class)
public final class BuharGolemiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu k) {
		k.tam(tanim(), Govde::new).boy(2.5F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(Klipler.PENCE).sirayla(Klipler.SOL_PENCE);
		k.ozel(0, YUKARI_YUMRUK).onizleme(0.2F, 0.36F, 0.6F);
		k.yuva(0, KOL_FIRLATMA).onizleme(0.2F, 0.33F, 0.55F);
		k.yuva(1, BUHAR_SALMA).onizleme(0.2F, 0.4F, 0.7F);
		k.yuva(2, YUMRUK_KURMA).onizleme(0.25F, 0.45F, 0.7F);
		k.yuva(3, BOSALMA).onizleme(0.25F, 0.42F, 0.7F);
		k.geriCagirma(Klipler.OTURMA);
		k.goster("sag_bobin", BuharGolemi.BAYRAK_YUMRUK);
	}

	// --- Doku yerleri: ad → (u, v). Kutu ölçüleri addBox'ta; betikteki YER tablosu ikisini birlikte tutar (aynı olmalı). -----
	static final Map<String, int[]> YER = Map.ofEntries(
			Map.entry("kazan", new int[] {0, 0}), Map.entry("kazan2", new int[] {60, 0}), Map.entry("kapak", new int[] {0, 27}),
			Map.entry("kafa", new int[] {48, 30}), Map.entry("cene", new int[] {0, 40}), Map.entry("goz", new int[] {118, 30}),
			Map.entry("gosterge", new int[] {84, 48}), Map.entry("ibre", new int[] {120, 0}), Map.entry("kulak", new int[] {120, 4}),
			Map.entry("baca", new int[] {28, 40}), Map.entry("baca_ucu", new int[] {86, 43}), Map.entry("buhar1", new int[] {68, 47}),
			Map.entry("buhar2", new int[] {48, 47}), Map.entry("boru", new int[] {120, 10}), Map.entry("kalca", new int[] {28, 57}),
			Map.entry("karin", new int[] {96, 48}), Map.entry("omuz", new int[] {0, 49}), Map.entry("kol", new int[] {62, 57}),
			Map.entry("on_kol", new int[] {74, 59}), Map.entry("cubuk", new int[] {120, 20}), Map.entry("el", new int[] {86, 30}),
			Map.entry("parmak", new int[] {102, 67}), Map.entry("bobin", new int[] {0, 77}), Map.entry("uyluk", new int[] {0, 63}),
			Map.entry("baldir", new int[] {40, 77}), Map.entry("ayak", new int[] {64, 77}), Map.entry("ocak", new int[] {102, 59}));

	private static CubeListBuilder kup(String ad) {
		int[] uv = YER.get(ad);
		return CubeListBuilder.create().texOffs(uv[0], uv[1]);
	}

	private static CubeListBuilder kup(String ad, boolean ayna) {
		return kup(ad).mirror(ayna);
	}

	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();

		// Gövde: demir kalça (yerden 15 piksel) → bel körüğü → kazan (artı biçimli iki kutu = yuvarlak gövde), hafif öne eğik
		PartDefinition kalca = kok.addOrReplaceChild("kalca", kup("kalca").addBox(-5, -2.5F, -3.5F, 10, 5, 7),
				PartPose.offsetAndRotation(0, 9, 1, 0.05F, 0, 0));
		PartDefinition karin = kalca.addOrReplaceChild("karin", kup("karin").addBox(-4, -5, -3, 8, 5, 6),
				PartPose.offsetAndRotation(0, -2, 0, 0.08F, 0, 0));
		PartDefinition gogus = karin.addOrReplaceChild("gogus", kup("kazan").addBox(-9, -15, -6, 18, 15, 12)
						.texOffs(60, 0).addBox(-7.5F, -15, -7.5F, 15, 15, 15, new CubeDeformation(0, -0.03F, 0)),
				PartPose.offsetAndRotation(0, -4.5F, 0, 0.1F, 0, 0));
		gogus.addOrReplaceChild("kapak", kup("kapak").addBox(-6.5F, -16.5F, -5.5F, 13, 2, 11), PartPose.ZERO);
		// Basınç göstergesi (önde) + ibre (tek yüzlü düzlem, her kare titrer)
		PartDefinition gosterge = gogus.addOrReplaceChild("gosterge", kup("gosterge").addBox(-2.5F, -2.5F, -1, 5, 5, 1),
				PartPose.offset(0, -9.5F, -7.5F));
		gosterge.addOrReplaceChild("ibre", kup("ibre").addBox(-0.5F, -2.5F, 0, 1, 3, 0, EnumSet.of(Direction.NORTH)),
				PartPose.offset(0, 0.3F, -1.05F));
		// Arkada kor ızgaralı ocak kapağı ve iki egzoz borusu (arkadan tanınsın)
		gogus.addOrReplaceChild("ocak", kup("ocak").addBox(-4, -6, 7, 8, 6, 2), PartPose.ZERO);
		for (int y : new int[] {-1, 1})
			gogus.addOrReplaceChild(y < 0 ? "sag_boru" : "sol_boru", kup("boru", y > 0).addBox(-1, -8, -1, 2, 8, 2),
					PartPose.offsetAndRotation(4.5F * y, -12, 7.5F, -0.25F, 0, 0.12F * y));

		// Kafa: kazan kapağının üstünde kutu; yuvarlak mercek gözler, ızgara ağız (alt plaka), cıvata kulaklar, tüten baca
		PartDefinition kafa = gogus.addOrReplaceChild("kafa", kup("kafa").addBox(-5, -8, -4.5F, 10, 8, 9),
				PartPose.offsetAndRotation(0, -16, -1, -0.18F, 0, 0));
		kafa.addOrReplaceChild("gozler", kup("goz").addBox(-4.5F, -7, -5.5F, 4, 4, 1).addBox(0.5F, -7, -5.5F, 4, 4, 1), PartPose.ZERO);
		kafa.addOrReplaceChild("cene", kup("cene").addBox(-4, 0, -5.3F, 8, 3, 6), PartPose.offset(0, -3.2F, 0));
		kafa.addOrReplaceChild("kulaklar", kup("kulak").addBox(-6, -5.5F, -1.5F, 1, 3, 3).mirror().addBox(5, -5.5F, -1.5F, 1, 3, 3), PartPose.ZERO);
		PartDefinition baca = kafa.addOrReplaceChild("baca", kup("baca").addBox(-1.5F, -6, -1.5F, 3, 6, 3)
				.texOffs(86, 43).addBox(-2, -7, -2, 4, 1, 4), PartPose.offsetAndRotation(2.5F, -7.5F, 2, -0.12F, 0, 0.1F));
		baca.addOrReplaceChild("buhar1", kup("buhar1").addBox(-2, -2, -2, 4, 4, 4), PartPose.offset(0, -9.5F, 0));
		baca.addOrReplaceChild("buhar2", kup("buhar2").addBox(-2.5F, -2.5F, -2.5F, 5, 5, 5), PartPose.offset(0.5F, -14, 0.5F));

		// Kollar: kazanın üst yanlarında top omuz, ince demir üst kol, iri pirinç ön kol (içinde piston çubuğu), üç parmaklı el
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition kol = gogus.addOrReplaceChild(t + "kol", kup("omuz", ayna).addBox(-3.5F, -3.5F, -3.5F, 7, 7, 7)
							.texOffs(62, 57).addBox(-1.5F, 2.5F, -1.5F, 3, 8, 3),
					PartPose.offsetAndRotation(11.5F * y, -12.5F, 0, -0.2F, 0, -0.12F * y));
			PartDefinition onKol = kol.addOrReplaceChild(t + "on_kol", kup("on_kol", ayna).addBox(-3.5F, -1, -3.5F, 7, 11, 7),
					PartPose.offsetAndRotation(0, 10.5F, 0, -0.3F, 0, 0));
			onKol.addOrReplaceChild(t + "cubuk", kup("cubuk").addBox(-1, 0, -1, 2, 8, 2), PartPose.offset(0, 1, 0));
			PartDefinition el = onKol.addOrReplaceChild(t + "el", kup("el", ayna).addBox(-4, 0, -4, 8, 5, 8),
					PartPose.offsetAndRotation(0, 10, 0, 0.15F, 0, 0));
			el.addOrReplaceChild(t + "parmak", kup("parmak").addBox(-3.6F, 0, -1, 2, 4, 2).addBox(-1, 0, -1, 2, 4, 2).addBox(1.6F, 0, -1, 2, 4, 2),
					PartPose.offsetAndRotation(0, 4.5F, -2.5F, -0.35F, 0, 0));
			if (y < 0) // yüklü yumruk hazırken bilekte iki bobin halkası (görünüş bayrağı)
				el.addOrReplaceChild("sag_bobin", kup("bobin").addBox(-5, 0.5F, -5, 10, 1, 10).addBox(-5, 3, -5, 10, 1, 10), PartPose.ZERO);
		}

		// Bacaklar: demir uyluk, pirinç baldır (dizde mafsal), ağır çizme yere tam basar
		for (int y : new int[] {-1, 1}) {
			String t = y < 0 ? "sag_" : "sol_";
			boolean ayna = y > 0;
			PartDefinition uyluk = kok.addOrReplaceChild(t + "bacak", kup("uyluk", ayna).addBox(-2.5F, -1, -2.5F, 5, 7, 5),
					PartPose.offsetAndRotation(4.5F * y, 10, 1, -0.2F, 0, 0));
			PartDefinition baldir = uyluk.addOrReplaceChild(t + "baldir", kup("baldir", ayna).addBox(-3, -0.5F, -3, 6, 7, 6),
					PartPose.offsetAndRotation(0, 6, 0, 0.3F, 0, 0));
			baldir.addOrReplaceChild(t + "ayak", kup("ayak", ayna).addBox(-3.5F, -1, -6, 7, 3, 9),
					PartPose.offsetAndRotation(0, 6, 0, -0.1F, 0, 0));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Birinci şahıs: pirinç ön kol ve üç parmaklı demir el (HUD'un yanında). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		for (int y : new int[] {-1, 1}) {
			boolean ayna = y > 0;
			PartDefinition kol = kok.addOrReplaceChild(y < 0 ? "sag_kol" : "sol_kol", kup("on_kol", ayna).addBox(-3.5F, -6, -3.5F, 7, 11, 7),
					PartPose.offset(7 * y, 2, 0));
			PartDefinition el = kol.addOrReplaceChild("el", kup("el", ayna).addBox(-4, 0, -4, 8, 5, 8), PartPose.offset(0, 4.5F, 0));
			el.addOrReplaceChild("parmak", kup("parmak").addBox(-3.6F, 0, -1, 2, 4, 2).addBox(-1, 0, -1, 2, 4, 2).addBox(1.6F, 0, -1, 2, 4, 2),
					PartPose.offsetAndRotation(0, 4.5F, -2.5F, 0.1F, 0, 0));
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Sürekli hareket: bakış, motor titreşimi, ibre, buhar bulutları, yürüme. */
	private static final class Govde extends VarlikModeli {
		private final ModelPart kafa, gogus, ibre, buhar1, buhar2, sagKol, solKol;

		Govde(ModelPart kok) {
			super(kok);
			gogus = kok.getChild("kalca").getChild("karin").getChild("gogus");
			kafa = gogus.getChild("kafa");
			ibre = gogus.getChild("gosterge").getChild("ibre");
			ModelPart baca = kafa.getChild("baca");
			buhar1 = baca.getChild("buhar1");
			buhar2 = baca.getChild("buhar2");
			sagKol = gogus.getChild("sag_kol");
			solKol = gogus.getChild("sol_kol");
		}

		/** Bir buhar bulutu: bacadan çıkar (faz 0), yükselip büyür, sonunda söner (ölçek 0). */
		private static void bulut(ModelPart b, float faz, float yukari) {
			float f = faz - Mth.floor(faz);
			b.y -= f * yukari;
			b.x += Mth.sin(faz * 6.283F) * 0.6F;
			float olcek = f < 0.7F ? 0.6F + f * 1.2F : (1 - f) / 0.3F * 1.44F;
			b.xScale = b.yScale = b.zScale = olcek;
		}

		@Override
		protected void poz(AvatarRenderState s) {
			float t = s.ageInTicks;
			float yaw = Mth.clamp(s.yRot, -55, 55) * Mth.DEG_TO_RAD, pitch = Mth.clamp(s.xRot, -35, 35) * Mth.DEG_TO_RAD;
			kafa.yRot += yaw * 0.8F;
			gogus.yRot += yaw * 0.2F;
			kafa.xRot += pitch * 0.7F;
			// Motor titreşimi (rölanti): kazan ve kafa ince titrer, kollar hafif nefes alır
			gogus.zRot += Mth.sin(t * 2.1F) * 0.006F;
			kafa.y += Mth.sin(t * 1.7F) * 0.08F;
			float nefes = Mth.sin(t * 0.09F);
			sagKol.zRot += nefes * 0.02F;
			solKol.zRot -= nefes * 0.02F;
			// İbre basınçla titrer; buhar bulutları sırayla yükselir
			ibre.zRot += 0.5F + Mth.sin(t * 0.13F) * 0.35F + Mth.sin(t * 1.9F) * 0.06F;
			bulut(buhar1, t * 0.03F, 8);
			bulut(buhar2, t * 0.03F + 0.5F, 8);
			yuru(YURUME, s, 1.5F, 2.5F);
		}
	}

	// --- Klipler -------------------------------------------------------------------------------------------------------
	// Eksenler: x+ = öne eğilme / kol geriye; kol x− = öne kalkar; sağ kol z+ = yana açılır. Uzunluk yazım çizelgesi (1.0).

	/** Yürüme: sert, makine gibi adımlar; kazan yalpalar, kollar karşı bacakla kısa sallanır, ayak basarken gövde iner. */
	private static final Klip YURUME = Klip.ozel("yurume", AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation("sag_bacak", don(k(0, -26, 0, 0), k(0.5F, 22, 0, 0), k(1, -26, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 6, 0, 0), k(0.5F, 0, 0, 0), k(0.75F, 34, 0, 0), k(1, 6, 0, 0)))
			.addAnimation("sag_ayak", don(k(0, 18, 0, 0), k(0.5F, -20, 0, 0), k(0.75F, -26, 0, 0), k(1, 18, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 22, 0, 0), k(0.5F, -26, 0, 0), k(1, 22, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), k(0.25F, 34, 0, 0), k(0.5F, 6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_ayak", don(k(0, -20, 0, 0), k(0.25F, -26, 0, 0), k(0.5F, 18, 0, 0), k(1, -20, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 20, 0, 0), k(0.5F, -20, 0, 0), k(1, 20, 0, 0)))
			.addAnimation("sol_kol", don(k(0, -20, 0, 0), k(0.5F, 20, 0, 0), k(1, -20, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.5F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, -18, 0, 0), k(0.5F, 0, 0, 0), k(1, -18, 0, 0)))
			.addAnimation("kalca", tasi(pd(0, 0, -0.6F, 0), pd(0.25F, 0, 0.3F, 0), pd(0.5F, 0, -0.6F, 0), pd(0.75F, 0, 0.3F, 0), pd(1, 0, -0.6F, 0)))
			.addAnimation("gogus", don(k(0, 0, 5, 3), k(0.5F, 0, -5, -3), k(1, 0, 5, 3)))
			.addAnimation("kafa", don(k(0, 0, -4, 0), k(0.5F, 0, 4, 0), k(1, 0, -4, 0)))
			.build());

	/**
	 * Q kol fırlatma (0,75 sn): sağ kolu geriye kurar, ön kol katlanır (0,22); 0,33'te (= 0,25 sn gecikme) kol öne uzanır,
	 * ön koldaki piston çubuğu uzar, el ileri kayar (fırlayan kol); 0,7'ye dek uzak durur, sonra geri toplanır.
	 */
	public static final Klip KOL_FIRLATMA = Klip.ozel("kol_firlatma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.22F, 35, 15, 20), kd(0.33F, -80, -8, 0), k(0.7F, -80, -8, 0), k(0.85F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.22F, -80, 0, 0), kd(0.33F, 15, 0, 0), k(0.7F, 15, 0, 0), k(0.85F, 5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_cubuk", olcek(o(0, 1, 1, 1), o(0.3F, 1, 1, 1), o(0.36F, 1, 2.5F, 1), o(0.7F, 1, 2.5F, 1), o(0.82F, 1, 1, 1), o(1, 1, 1, 1)))
			.addAnimation("sag_el", tasi(pd(0, 0, 0, 0), pd(0.3F, 0, 0, 0), pd(0.36F, 0, -12, 0), pd(0.7F, 0, -12, 0), pd(0.82F, 0, 0, 0), pd(1, 0, 0, 0)))
			.addAnimation("sag_parmak", don(k(0, 0, 0, 0), k(0.3F, 0, 0, 0), k(0.36F, -45, 0, 0), k(0.7F, -45, 0, 0), k(0.8F, 15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.22F, -6, 22, 0), kd(0.33F, 8, -20, 0), k(0.7F, 6, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.22F, -25, 0, -12), kd(0.33F, 25, 0, -10), k(0.7F, 20, 0, -8), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.22F, 0, -15, 0), k(0.33F, 5, 12, 0), k(0.7F, 5, 10, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * W buhar salma (0,8 sn): dizlerini kırıp kazanı sarsar, kollar iki kez piston gibi pompalar, bacadan iri buhar çıkar,
	 * başını kaldırır; hızlanmaya hazır, öne eğik doğrulur.
	 */
	public static final Klip BUHAR_SALMA = Klip.ozel("buhar_salma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.15F, 0, -2, 0), p(0.4F, 0, -1.5F, 0), p(0.7F, 0, -0.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.15F, 8, 0, 0), k(0.22F, 8, 0, 4), k(0.29F, 8, 0, -4), k(0.36F, 8, 0, 3), k(0.43F, 8, 0, -3),
					k(0.6F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 30, 0, 20), k(0.3F, -30, 0, 15), k(0.45F, 30, 0, 20), k(0.6F, -20, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -30, 0, -15), k(0.3F, 30, 0, -20), k(0.45F, -30, 0, -15), k(0.6F, 30, 0, -10), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.15F, -60, 0, 0), k(0.3F, -20, 0, 0), k(0.45F, -60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), k(0.3F, -60, 0, 0), k(0.45F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 10, 0, 0), k(0.5F, -20, 0, 0), k(0.75F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", tasi(p(0, 0, 0, 0), p(0.4F, 0, -1.5F, 0), p(0.75F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation("buhar1", olcek(o(0, 1, 1, 1), o(0.3F, 2.2F, 2.2F, 2.2F), o(0.7F, 2.6F, 2.6F, 2.6F), o(1, 1, 1, 1)))
			.addAnimation("buhar2", olcek(o(0, 1, 1, 1), o(0.4F, 2, 2, 2), o(0.8F, 2.4F, 2.4F, 2.4F), o(1, 1, 1, 1)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), k(0.6F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), k(0.6F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_baldir", don(k(0, 0, 0, 0), k(0.15F, 30, 0, 0), k(0.6F, 15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_baldir", don(k(0, 0, 0, 0), k(0.15F, 30, 0, 0), k(0.6F, 15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_ayak", don(k(0, 0, 0, 0), k(0.15F, -10, 0, 0), k(0.6F, -5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_ayak", don(k(0, 0, 0, 0), k(0.15F, -10, 0, 0), k(0.6F, -5, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** E yumruk kurma (0,5 sn): sağ yumruğu yüzünün önüne kaldırır, parmaklar sıkılır, bilek döner (bobinler belirir). */
	public static final Klip YUMRUK_KURMA = Klip.ozel("yumruk_kurma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -50, -25, 25), k(0.7F, -50, -25, 25), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.25F, -100, 0, 0), k(0.7F, -100, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_el", don(k(0, 0, 0, 0), k(0.25F, 0, 0, 0), k(0.4F, 0, 70, 0), k(0.55F, 0, -30, 0), k(0.7F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_parmak", don(k(0, 0, 0, 0), k(0.3F, 80, 0, 0), k(0.75F, 80, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 5, -25, 0), k(0.7F, 5, -25, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.25F, -4, 10, 0), k(0.7F, -4, 10, 0), k(1, 0, 0, 0)))
			.build());

	/** Yüklü yumruk (özel 0): sağ yumruk aşağıya-geriye iner, 0,36'da yukarı-öne savrulur (havaya kaldıran vuruş). */
	public static final Klip YUKARI_YUMRUK = Klip.ozel("yukari_yumruk", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 40, 0, 20), kd(0.36F, -150, -10, 5), k(0.55F, -140, -10, 5), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.2F, -40, 0, 0), kd(0.36F, -15, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_parmak", don(k(0, 0, 0, 0), k(0.2F, 80, 0, 0), k(0.6F, 80, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.2F, 12, 18, 0), kd(0.36F, -12, -15, 0), k(0.6F, -6, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 8, -10, 0), k(0.36F, -12, 8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -1.5F, 0), p(0.36F, 0, 0.5F, 0), p(1, 0, 0, 0)))
			.build());

	/**
	 * R boşalma (0,6 sn): kollarını göğsünde toplar, öne kapanır (0,25), 0,42'de (= 0,25 sn gecikme) iki kolunu yana-yukarı
	 * savurup açar, başını geri atar, ağzı açılır, ibre tam tur döner; titreyerek toparlanır.
	 */
	public static final Klip BOSALMA = Klip.ozel("bosalma", AnimationDefinition.Builder.withLength(1.0F)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -60, -30, -10), kd(0.42F, -110, 0, 75), k(0.75F, -100, 0, 70), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -60, 30, 10), kd(0.42F, -110, 0, -75), k(0.75F, -100, 0, -70), k(1, 0, 0, 0)))
			.addAnimation("sag_on_kol", don(k(0, 0, 0, 0), k(0.25F, -70, 0, 0), kd(0.42F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_on_kol", don(k(0, 0, 0, 0), k(0.25F, -70, 0, 0), kd(0.42F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_parmak", don(k(0, 0, 0, 0), k(0.25F, 70, 0, 0), kd(0.42F, -40, 0, 0), k(0.8F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_parmak", don(k(0, 0, 0, 0), k(0.25F, 70, 0, 0), kd(0.42F, -40, 0, 0), k(0.8F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("gogus", don(k(0, 0, 0, 0), k(0.25F, 14, 0, 0), kd(0.42F, -12, 0, 0), k(0.5F, -12, 0, 3), k(0.58F, -12, 0, -3), k(0.66F, -10, 0, 2),
					k(0.8F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 15, 0, 0), kd(0.42F, -30, 0, 0), k(0.8F, -25, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("cene", tasi(p(0, 0, 0, 0), p(0.38F, 0, 0, 0), pd(0.42F, 0, -2, 0), p(0.8F, 0, -2, 0), p(1, 0, 0, 0)))
			.addAnimation("ibre", don(k(0, 0, 0, 0), k(0.25F, 0, 0, -40), kd(0.42F, 0, 0, 300), k(0.8F, 0, 0, 330), k(1, 0, 0, 360)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.25F, 0, -1.5F, 0), pd(0.42F, 0, 1, 0), p(0.6F, 0, 0, 0), p(1, 0, 0, 0)))
			.build());
}
