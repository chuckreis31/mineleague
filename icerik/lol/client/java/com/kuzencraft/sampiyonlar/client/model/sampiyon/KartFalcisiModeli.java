package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KartFalcisi;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Kart Falcısı: gezgin kumarbaz falcı; hafif yatık, geniş kenarlı koyu mor şapka (altın bant, kırmızı taş), altın kenarlı
 * mor dik yaka, kırmızı kuşak, arkada uzun yarık ceket kuyruğu, önde ceket etekleri, krem dantel manşet; elde üç kartlık
 * yelpaze. Doku ve kartlar {@code araclar/model/kart_falcisi.py} (128x64 ek parça, 32x32 kartlar), skin
 * {@code araclar/skin/kart_falcisi.py}.
 * <ul>
 *   <li><b>Taşıma</b> {@link TasimaPozu#YAN_TEK_EL}: kart yelpazesi sağ yanda.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla {@link #KART_SAVURMA} (göğsün önünden dışa bilek savurması) /
 *       {@link #USTTEN_KART} (omuz üstünden); Q {@link #YELPAZE_ATIS} (kolu yatay süpürüp 0,36'da üç kart); W ilk basış
 *       {@link #KART_KARISTIRMA} (kartları başının yanına kaldırıp karıştırır), seçimde {@code ozel(0)} →
 *       {@link #KART_SECME} (seçilen kartı öne gösterir); R ilk basış {@link #FAL_ACMA} (kollar iki yana, baş yukarı),
 *       ışınlanma kanalında {@code ozel(1)} → {@link #ISINLANMA} (döngülü: kollar açık, yerinde döner; kanal kesilince
 *       sunucu durdurur); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(KartFalcisi.class)
public final class KartFalcisiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.YAN_TEK_EL);
		m.silah("kart_falcisi");
		m.duzVurus(KART_SAVURMA).sirayla(USTTEN_KART).onizleme(0.15F, 0.3F, 0.55F);
		m.yuva(0, YELPAZE_ATIS).onizleme(0.2F, 0.36F, 0.6F);
		m.yuva(1, KART_KARISTIRMA).onizleme(0.2F, 0.45F, 0.7F);
		m.ozel(KartFalcisi.ANIM_KART_SEC, KART_SECME).onizleme(0.2F, 0.35F, 0.7F);
		m.yuva(3, FAL_ACMA).onizleme(0.2F, 0.45F, 0.8F);
		m.ozel(KartFalcisi.ANIM_ISINLANMA, ISINLANMA).onizleme(0.1F, 0.35F, 0.6F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi kart_falcisi.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", CubeListBuilder.create(), PartPose.ZERO);
		// Şapka: kenar 12x1x12, tepe 8x4x8, tepenin dibinde altın bant 9x1x9 (milim yukarıda: kenarla çakışmasın); hafif yatık
		kafa.addOrReplaceChild("sapka", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-6, -1, -6, 12, 1, 12)
				.texOffs(48, 0).addBox(-4, -5, -4, 8, 4, 8)
				.texOffs(80, 0).addBox(-4.5F, -2.05F, -4.5F, 9, 1, 9),
				PartPose.offsetAndRotation(0, -7.2F, 0, -0.08F, 0, 0.07F));
		// Gövde: dik yaka (önü açık), kuşak + toka, arkada uzun ceket kuyruğu
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create()
				.texOffs(0, 13).addBox(-5, -2.5F, -3, 10, 3, 6), 0, 22, true), PartPose.ZERO);
		pelerin(govde, 48, 13, 9, 16);
		for (boolean sol : new boolean[] {false, true}) {
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 0, 32), PartPose.ZERO);   // manşet
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak",
					ayna(CubeListBuilder.create(), sol, 70, 13, -2.5F, -0.5F, -2.6F, 4, 9, 5), PartPose.ZERO);   // ceket eteği
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler kart_falcisi.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ---------------------
	// Sağ kol: x− = öne / yukarı, y− = göğsün önüne (içe), z+ = yana açılır; sol kolda y ve z ters.

	/** Kart savurma (düz vuruş): kol göğsün önüne kurulur (0,15), 0,3'te bilekten dışa savrulur; gövde açılır. */
	public static final Klip KART_SAVURMA = Klip.ozel("kart_savurma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -70, -48, 0), kd(0.22F, -72, -40, 0), k(0.3F, -88, 24, 0), k(0.55F, -76, 16, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -30, 30, 0), k(0.3F, -60, -20, 0), k(0.6F, -50, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, 14, 0), k(0.3F, 0, -12, 0), k(0.6F, 0, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 0, -12, 0), k(0.3F, 0, 10, 0), k(0.6F, 0, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, 10, 0, -14), k(0.6F, 8, 0, -10), k(1, 0, 0, 0)))
			.build());

	/** Üstten kart (düz vuruş, ikinci): kart omuz üstüne kalkar (0,15), 0,3'te önden aşağı fırlatılır. */
	public static final Klip USTTEN_KART = Klip.ozel("ustten_kart", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -150, -6, 12), kd(0.22F, -158, -6, 12), k(0.3F, -84, -6, 4), k(0.55F, -72, -4, 4), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, 20, 0, 0), k(0.3F, -70, 0, 0), k(0.6F, -50, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -4, -8, 0), k(0.3F, 8, 6, 0), k(0.6F, 4, 4, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -20, 0, -16), k(0.3F, 16, 0, -10), k(1, 0, 0, 0)))
			.build());

	/** Yelpaze atış (Q, 0,7 sn): kol göğsün önünden dışa yatay süpürür, 0,36'da (0,25 sn) üç kart; gövde birlikte döner. */
	public static final Klip YELPAZE_ATIS = Klip.ozel("yelpaze_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -86, -62, 0), kd(0.28F, -88, -56, 0), k(0.36F, -88, 44, 0), k(0.6F, -80, 36, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -80, 0, 0), k(0.6F, -80, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 0, 24, 0), k(0.36F, 2, -20, 0), k(0.65F, 0, -14, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 0, -20, 0), k(0.36F, 0, 16, 0), k(0.65F, 0, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, -20), k(0.36F, 10, 0, -26), k(0.65F, 6, 0, -18), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.36F, -14, 0, 0), k(0.65F, -10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kart karıştırma (W ilk basış, 0,8 sn): kartları başının sağına kaldırır, bilekten iki kez karıştırır, indirir. */
	public static final Klip KART_KARISTIRMA = Klip.ozel("kart_karistirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -146, 0, 34), k(0.75F, -146, 0, 34), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, 0, 0, 0), k(0.33F, 0, 40, 0), k(0.45F, 0, -40, 0), k(0.58F, 0, 40, 0), k(0.7F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -14, -10, 0), k(0.75F, -14, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -30, 0, -10), k(0.75F, -30, 0, -10), k(1, 0, 0, 0)))
			.build());

	/** Kart seçme (W tekrar basış, 0,5 sn): seçilen kartı göğüs hizasında öne uzatıp gösterir, 0,35'te bilek çevirir. */
	public static final Klip KART_SECME = Klip.ozel("kart_secme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -72, 0, 16), k(0.35F, -68, 0, 16), k(0.7F, -64, 0, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.2F, -20, 0, 0), k(0.35F, -20, 0, 50), k(0.7F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 8, -6, 0), k(0.7F, 8, -6, 0), k(1, 0, 0, 0)))
			.build());

	/** Fal açma (R ilk basış, 1 sn): kollar iki yana açılıp kalkar, baş yukarı, göğüs açık; toparlanma. */
	public static final Klip FAL_ACMA = Klip.ozel("fal_acma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -30, 0, 74), k(0.8F, -34, 0, 70), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -30, 0, -74), k(0.8F, -34, 0, -70), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, -40, 0, 0), k(0.8F, -40, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -8, 0, 0), k(0.8F, -6, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -24, 0, 0), k(0.8F, -20, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Işınlanma (R kanalı, döngülü: bir tur = bir dönüş): kollar yarı açık, kartlar öne, ayak ucunda yerinde döner. */
	public static final Klip ISINLANMA = Klip.ozel("isinlanma", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, don(kd(0, 0, 0, 0), kd(1, 0, 360, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, -1, 0), p(0.5F, 0, -1.6F, 0), p(1, 0, -1, 0)))
			.addAnimation("sag_kol", don(k(0, -50, 0, 60), k(0.5F, -56, 0, 64), k(1, -50, 0, 60)))
			.addAnimation("sol_kol", don(k(0, -50, 0, -60), k(0.5F, -56, 0, -64), k(1, -50, 0, -60)))
			.addAnimation(Klip.SILAH, don(k(0, -40, 0, 0), k(1, -40, 0, 0)))
			.addAnimation("kafa", don(k(0, -16, 0, 0), k(1, -16, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 4), k(1, 0, 0, 4)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, -4), k(1, 0, 0, -4)))
			.build());
}
