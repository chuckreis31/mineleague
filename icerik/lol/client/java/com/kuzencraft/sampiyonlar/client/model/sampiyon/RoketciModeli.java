package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.Roketci;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKaydi;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Roketçi: dikenli pembe saçlı, alnında camgöbeği gözlüklü, koyu yelekli, turuncu atkılı, göğsünde fişek kemeri taşıyan
 * coşkulu nişancı; iki silah: elde kalçadan tutulan makineli, sırtta roketatar. Doku ve makineli
 * {@code araclar/model/roketci.py} (128x64 ek parça, 64x64 makineli), skin {@code araclar/skin/roketci.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: saç kabuğu + dokuz pembe diken, alında iki camlı gözlük, turuncu atkı (önde iki ucu sarkar),
 *       göğüste çapraz fişek kemeri, pembe fişekli kemer, sol bilekte şok bobini; sırtta çapraz roketatar.</li>
 *   <li><b>Biçim değiştiren yetenek</b> (Q, silah değiştirme; sunucu görünüş bayrağı {@link Roketci#BAYRAK_ROKET}):
 *       roketatar biçiminde sırttaki roketatar gizlenir, sağ omzun üstünde roketatar ({@code omuz_roket}), sırtta makineli
 *       ({@code sirt_makineli}) görünür; eldeki makineli üçüncü şahısta gizlenir ve sağ kol omuzdaki roketatarı tutar
 *       ({@link #POZ}). Birinci şahısta makineli kalır (bilinen sınır: altyapıda bayrağa bağlı silah yok).</li>
 *   <li><b>Taşıma</b> {@link #POZ}: makinelide namlular öne, gövde kalça hizasında, sol el üst tutamakta; roketatarda
 *       kol öne uzanıp omuzdaki roketatarın kabzasında.</li>
 *   <li><b>Klipler</b>: düz vuruş {@link #SERI_ATIS} (makineli: titreyen seri atış), roketatar biçiminde {@link #ROKET_ATISI}
 *       ({@code ozel}, sunucuda {@code Roketci.saldiriCarpani}); Q {@link #SILAH_DEGISTIRME} (omzun arkasına uzanır); W
 *       {@link #BILEK_SOKU} (sol bilekteki bobini öne uzatır, 0,6 sn yüklenip ateşler); E {@link #TUZAK_ATMA} (sol elle
 *       alttan savurma); R {@link #DEV_ROKET} (çömelip omza alır, 0,6 sn'de sert geri tepme); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(Roketci.class)
public final class RoketciModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare)
				.gizle("sirt_roket", Roketci.BAYRAK_ROKET)
				.goster("omuz_roket", Roketci.BAYRAK_ROKET)
				.goster("sirt_makineli", Roketci.BAYRAK_ROKET);
		m.insanPozu(RoketciModeli::poz);
		m.silah("roketci");
		m.duzVurus(SERI_ATIS).onizleme(0.15F, 0.3F, 0.5F);
		m.ozel(Roketci.ANIM_ROKET, ROKET_ATISI).onizleme(0.1F, 0.22F, 0.5F);
		m.yuva(0, SILAH_DEGISTIRME).onizleme(0.2F, 0.4F, 0.7F);
		m.yuva(1, BILEK_SOKU).onizleme(0.35F, 0.71F, 0.82F);    // atış 0,6 sn (0,85 sn'lik klipte 0,71)
		m.yuva(2, TUZAK_ATMA).onizleme(0.18F, 0.36F, 0.6F);
		m.yuva(3, DEV_ROKET).onizleme(0.3F, 0.62F, 0.75F);       // atış 0,6 sn
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	// --- Taşıma pozu: biçime göre iki poz ---------------------------------------------------------------------------------

	/** Makineli: kol aşağı-öne (toplam −26°, hafif yana açık), silah aynı açıyla geri (namlu yatay), sol el üst tutamakta. */
	public static final TasimaPozu MAKINELI = new TasimaPozu("makineli", -26, -14, 6, -26, 0, 0, new float[] {-46, 32, 0});
	/** Roketatar: sağ kol öne uzanıp omuzdaki roketatarın kabzasında; sol kol hafif önde. */
	public static final TasimaPozu ROKETATAR = new TasimaPozu("roketatar", -84, -4, 0, 0, 0, 0, new float[] {-28, 14, 0});

	/**
	 * Biçime göre taşıma pozu; roketatar biçiminde eldeki makineli gizlenir (silah kemiği sıfır ölçek: eşya el kemiğiyle
	 * çizildiği için görünmez olur; gerçek bir eşya tutuluyorsa dokunulmaz).
	 */
	static void poz(PlayerModel m, ModelPart silah, AvatarRenderState s) {
		SampiyonRenderState ek = (SampiyonRenderState) s;
		boolean roket = (ek.sampiyonlar$bayraklar() & (1 << Roketci.BAYRAK_ROKET)) != 0;
		(roket ? ROKETATAR : MAKINELI).poz(m, silah, s);
		ModelKaydi kayit = ek.sampiyonlar$model();
		if (roket && kayit != null && (s.mainArm == HumanoidArm.RIGHT ? s.rightHandItemStack : s.leftHandItemStack) == kayit.silah(true)) {
			silah.xScale = silah.yScale = silah.zScale = 0;
		}
	}

	/** Ek parçalar (doku yerleşimi roketci.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kafa: saç kabuğu, alında gözlük (bant + iki cam); kabuktan çıkan dokuz diken
		CubeListBuilder kafaKutu = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -9.6F, -4.5F, 9, 3, 9)
				.texOffs(52, 0).addBox(-4.5F, -6.6F, -4.5F, 9, 2, 9);
		ayna(kafaKutu, false, 88, 0, -3.8F, -7.6F, -5.5F, 3, 3, 1);
		ayna(kafaKutu, true, 88, 0, -3.8F, -7.6F, -5.5F, 3, 3, 1);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		diken(kafa, "diken1", true, -2, -9, -1, 0.25F, 0, -0.55F);
		diken(kafa, "diken2", true, 2, -9, -1, 0.25F, 0, 0.55F);
		diken(kafa, "diken3", true, 0, -9, 1.5F, -0.45F, 0, 0);
		diken(kafa, "diken4", false, -1.5F, -9, -3, 0.75F, 0, -0.25F);
		diken(kafa, "diken5", false, 1.5F, -9, -3, 0.75F, 0, 0.3F);
		diken(kafa, "diken6", false, -4, -7.5F, 1.5F, -0.3F, 0, -1.15F);
		diken(kafa, "diken7", false, 4, -7.5F, 1.5F, -0.3F, 0, 1.15F);
		diken(kafa, "diken8", false, 0, -7.5F, 4, -1.15F, 0, 0);
		diken(kafa, "diken9", true, -2.5F, -8, 3, -0.85F, 0, -0.5F);
		// Gövde: atkı halkası + önde sarkan iki uç, pembe fişekli kemer, göğüste çapraz fişek kemeri
		CubeListBuilder govdeKutu = kemer(CubeListBuilder.create(), 0, 27, true)
				.texOffs(0, 12).addBox(-4.5F, -1, -2.5F, 9, 2, 5)
				.texOffs(28, 12).addBox(1, 1, -3.2F, 2, 6, 1)
				.texOffs(36, 12).addBox(2.6F, 1, -3, 2, 4, 1);
		PartDefinition govde = kok.addOrReplaceChild("govde", govdeKutu, PartPose.ZERO);
		govde.addOrReplaceChild("fisek", CubeListBuilder.create().texOffs(42, 12).addBox(-1, -7, -0.5F, 2, 14, 1),
				PartPose.offsetAndRotation(0, 5, -2.55F, 0, 0, -0.66F));
		// Sırtta çapraz roketatar (burun sol omzun arkasında), roketatar biçiminde sağ omuzda; sırtta makineli
		roketatar(govde, "sirt_roket", PartPose.offsetAndRotation(0, 7.5F, 5.2F, -1.5708F, 0, 0.32F));
		roketatar(govde, "omuz_roket", PartPose.offset(-6, -2.5F, -2));
		govde.addOrReplaceChild("sirt_makineli", CubeListBuilder.create()
				.texOffs(0, 35).addBox(-2, -2.5F, -4, 4, 5, 8)
				.texOffs(24, 35).addBox(-1.5F, -1.5F, -12, 3, 3, 8),
				PartPose.offsetAndRotation(-0.5F, 8, 5, -1.5708F, 0, -0.5F));
		// Sol bilekte şok bobini (halka + öne bakan yayıcı)
		CubeListBuilder solKol = ayna(CubeListBuilder.create(), true, 46, 35, -3.5F, 4.5F, -2.5F, 5, 3, 5);
		ayna(solKol, true, 66, 35, -2, 5, -3.5F, 2, 2, 1);
		kok.addOrReplaceChild("sol_kol", solKol, PartPose.ZERO);
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Pembe saç dikeni: büyük 2x5x2 (36, 0) ya da küçük 2x3x2 (44, 0); kökü kafada, ucu −y. */
	private static void diken(PartDefinition kafa, String ad, boolean buyuk, float x, float y, float z, float xRot, float yRot, float zRot) {
		kafa.addOrReplaceChild(ad, CubeListBuilder.create().texOffs(buyuk ? 36 : 44, 0).addBox(-1, buyuk ? -5 : -3, -1, 2, buyuk ? 5 : 3, 2),
				PartPose.offsetAndRotation(x, y, z, xRot, yRot, zRot));
	}

	/**
	 * Roketatar (ek parça; ekseni −z, burun önde): tüp 4x4x14 (48, 12), savaş başlığı 5x5x3 (84, 12), uç 3x3x2 (100, 12),
	 * egzoz halkası 5x5x1 (110, 12), iki kanatçık 1x3x3 (84, 20), altta kabza 1x4x2 (92, 20), üstte nişangâh 1x2x2 (98, 20).
	 */
	private static void roketatar(PartDefinition ebeveyn, String ad, PartPose durus) {
		CubeListBuilder b = CubeListBuilder.create()
				.texOffs(48, 12).addBox(-2, -2, -7, 4, 4, 14)
				.texOffs(84, 12).addBox(-2.5F, -2.5F, -10, 5, 5, 3)
				.texOffs(100, 12).addBox(-1.5F, -1.5F, -12, 3, 3, 2)
				.texOffs(110, 12).addBox(-2.5F, -2.5F, 7, 5, 5, 1)
				.texOffs(92, 20).addBox(-0.5F, 2, -5, 1, 4, 2)
				.texOffs(98, 20).addBox(-0.5F, -4, -4, 1, 2, 2);
		ayna(b, false, 84, 20, -3, -1.5F, 3.5F, 1, 3, 3);
		ayna(b, true, 84, 20, -3, -1.5F, 3.5F, 1, 3, 3);
		ebeveyn.addOrReplaceChild(ad, b, durus);
	}

	// --- Kendi klipleri (süreler roketci.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------------
	// Makineli nişanı: sağ kol toplam −28° (klip −10 + vanilya −18), silah −28 (namlu yatay), sol el üst tutamakta.

	/** Seri atış (düz vuruş, makineli): kalçadan, namlu yatay, 0,1-0,5 arası titreyen geri tepme, gövde hafif geride. */
	public static final Klip SERI_ATIS = Klip.ozel("seri_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, -12, -14, 6), kd(0.14F, -16, -14, 6), kd(0.2F, -11, -14, 6), kd(0.26F, -16, -14, 6),
					kd(0.32F, -11, -14, 6), kd(0.38F, -16, -14, 6), kd(0.44F, -11, -14, 6), k(0.6F, -10, -14, 6), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.08F, 0, 0, 0), pd(0.14F, 0, 0, 0.8F), pd(0.2F, 0, 0, 0), pd(0.26F, 0, 0, 0.8F),
					pd(0.32F, 0, 0, 0), pd(0.38F, 0, 0, 0.8F), pd(0.44F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -46, 32, 0), kd(0.14F, -50, 32, 0), kd(0.2F, -46, 32, 0), kd(0.26F, -50, 32, 0),
					kd(0.32F, -46, 32, 0), kd(0.38F, -50, 32, 0), kd(0.44F, -46, 32, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.08F, -28, 0, 0), k(0.6F, -28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -4, 8, 0), k(0.5F, -4, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 6, -8, 0), k(0.6F, 6, -8, 0), k(1, 0, 0, 0)))
			.build());

	/** Roket atışı (roketatar biçiminin düz vuruşu, 0,7 sn): kol omuzdaki roketatarda, 0,12'de sert geri tepme, toparlanma. */
	public static final Klip ROKET_ATISI = Klip.ozel("roket_atisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, -66, -4, 0), kd(0.12F, -66, -4, 0), kd(0.18F, -76, -4, 0), k(0.45F, -66, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -28, 14, 0), kd(0.12F, -28, 14, 0), kd(0.18F, -10, 14, -20), k(0.45F, -28, 14, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, 3, -6, 0), kd(0.12F, 3, -6, 0), kd(0.2F, -10, -10, 0), k(0.5F, 0, -4, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, 0, 0), pd(0.2F, 0, 0, 2), p(0.5F, 0, 0, 0.5F), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.08F, 6, -6, 0), kd(0.12F, 6, -6, 0), kd(0.2F, -8, -6, 0), k(0.5F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, 10, 0, 0), k(0.5F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, -12, 0, 0), k(0.5F, -4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Silah değiştirme (Q, 0,5 sn): sağ kol omzun arkasına uzanır, gövde sola burulur, silahı öne çeker. */
	public static final Klip SILAH_DEGISTIRME = Klip.ozel("silah_degistirme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.35F, -170, 0, 22), k(0.5F, -165, 0, 18), k(0.75F, -40, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.35F, -20, 0, -18), k(0.75F, -40, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.35F, 40, 0, 0), k(0.6F, 20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.35F, -4, 18, 0), k(0.75F, 2, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.35F, -6, -24, 0), k(0.75F, 4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Bilek şoku (W, 0,85 sn): ayaklar açılır, sol kol öne uzanır (bobin önde), 0,71'e (0,6 sn) dek titreyerek yüklenir,
	 * sonra kol yukarı tepen bir atış; makineli kalçada.
	 */
	public static final Klip BILEK_SOKU = Klip.ozel("bilek_soku", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -88, 10, 0), kd(0.3F, -86, 10, 0), kd(0.4F, -90, 10, 0), kd(0.5F, -86, 10, 0), kd(0.6F, -90, 10, 0),
					kd(0.7F, -86, 10, 0), kd(0.76F, -112, 10, 0), k(0.9F, -90, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.15F, 0, 0, -1), pd(0.7F, 0, 0, -1), pd(0.76F, 0, 0, 1.5F), p(0.9F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -10, -10, 14), k(0.9F, -10, -10, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -20, 0, 0), k(0.9F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 4, 22, 0), k(0.7F, 5, 22, 0), kd(0.76F, -6, 22, 0), k(0.9F, 0, 20, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 4, -20, 0), k(0.9F, 4, -20, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, 14, 0, 8), k(0.9F, 14, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -16, 0, -8), k(0.9F, -16, 0, -8), k(1, 0, 0, 0)))
			.build());

	/** Tuzak atma (E, 0,6 sn): sol kol geriye kurulur, 0,3'te alttan öne savrulup üç tuzağı bırakır, gövde öne eğilir. */
	public static final Klip TUZAK_ATMA = Klip.ozel("tuzak_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, 48, 0, -14), kd(0.32F, -70, -20, -10), k(0.55F, -64, -16, -8), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 6, 14, 0), kd(0.32F, 16, -10, 0), k(0.55F, 12, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 10, 0, 0), k(0.55F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.18F, 0, 0, 0), k(0.32F, -26, 0, 0), k(0.55F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.32F, 16, 0, 0), k(0.55F, 14, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Dev roket (R, 1 sn): çömelip silahı omza kaldırır (sağ kol öne yatay, silah kolun uzantısı), 0,6'da (0,6 sn) ateş:
	 * gövde geriye savrulur, ayaklar kayar; toparlanma.
	 */
	public static final Klip DEV_ROKET = Klip.ozel("dev_roket", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -72, -6, 0), k(0.58F, -71, -6, 0), kd(0.6F, -72, -6, 0), kd(0.66F, -98, -6, 0), k(0.85F, -76, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -84, 38, 0), k(0.58F, -83, 38, 0), kd(0.6F, -84, 38, 0), kd(0.66F, -40, 20, -30), k(0.85F, -60, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, -90, 0, 0), k(0.6F, -90, 0, 0), kd(0.66F, -86, 0, 0), k(0.85F, -90, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, 8, -12, 0), k(0.58F, 9, -12, 0), kd(0.6F, 9, -12, 0), kd(0.68F, -16, -16, 0), k(0.88F, -2, -8, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.25F, 0, -2, 0), p(0.6F, 0, -2, 0), pd(0.7F, 0, -1, 3), p(0.88F, 0, 0, 2), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 6, -10, 0), k(0.6F, 6, -10, 0), kd(0.68F, -10, -10, 0), k(0.9F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, 22, 0, 6), k(0.6F, 22, 0, 6), k(0.7F, 26, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, -30, 0, -6), k(0.6F, -30, 0, -6), k(0.7F, -22, 0, -6), k(1, 0, 0, 0)))
			.build());
}
