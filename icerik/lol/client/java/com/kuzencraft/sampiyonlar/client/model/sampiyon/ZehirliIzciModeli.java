package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.o;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.olcek;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.ZehirliIzci;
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
 * Zehirli İzci (minik): kürklü küçük orman izcisi. Ortak minik iskelet + kocaman kırmızı benekli mantar şapka (yana yatık,
 * sağında iki tüy), şapkanın altından sarkan yuvarlak kulaklar, öne çıkık burun, yaprak pelerin, yukarı kıvrık kabarık
 * kuyruk, kemer ve önde mantarlı torba; elde üfleme borusu (modelin parçası: yarı saydamken de modelle birlikte saydam).
 * Doku {@code araclar/model/zehirli_izci.py} (2 kat çözünürlük).
 * <p>Klipler (süreleri {@code lol/sampiyonlar/zehirli_izci.json → mcKlipSuresi}; W'ninki yeteneğin "sure"si):
 * <ul>
 *   <li>{@link #UFLEME} düz vuruş: boruyu ağza kaldırıp üfleme (yanaklar şişer), vuruş anı %18.</li>
 *   <li>{@link #GUCLU_UFLEME} Q: geriye yaslanıp derin nefes, öne atılıp üfleme, kulaklar geriye.</li>
 *   <li>{@link #KOSU} W: öne eğik koşu duruşu (kollar geride, pelerin ve kuyruk savrulur) yeteneğin süresi boyunca.</li>
 *   <li>{@link #MANTAR_BIRAKMA} R: çömelip boş eldeki mantarı yere bırakma.</li>
 *   <li>{@link #BEKLEYIS} geri çağırma (döngülü): yere oturup gözleri kapalı başını sallar.</li>
 * </ul>
 * Sürekli hareket ({@link Govde}): duruşta salınma ve göz kırpma, kuyruk, kulak seğirmesi, tüyler, pelerin; boruyu tutan
 * kol az sallanır.
 */
@ModelSahibi(ZehirliIzci.class)
public final class ZehirliIzciModeli extends ModelTanimi {
	/** Konum ofsetleri minikte {@link MinikIskelet#KONUM_OLCEGI} ile küçülür: piksel yazmak için bu çarpanla yaz. */
	private static final float PX = 1 / MinikIskelet.KONUM_OLCEGI;
	private static final Set<Direction> GUNEY = EnumSet.of(Direction.SOUTH), BATI = EnumSet.of(Direction.WEST);

	@Override
	public void kur(ModelKurucu k) {
		k.minik(ag(), Govde::new).boy(1.4F).birinciSahisKolu(birinciSahisKolu());
		k.duzVurus(UFLEME);
		k.yuva(0, GUCLU_UFLEME).onizleme(0.12F, 0.22F, 0.45F); // geriye yaslanma %12'de
		k.yuva(1, KOSU).toplam("sure");
		k.yuva(3, MANTAR_BIRAKMA);
		k.geriCagirma(BEKLEYIS);
	}

	// --- Ağ -------------------------------------------------------------------------------------------------------------

	static MeshDefinition ag() {
		MeshDefinition ag = MinikIskelet.govde();
		PartDefinition kok = ag.getRoot();
		PartDefinition kafa = kok.getChild("kafa");
		// Mantar şapka: üç kat kubbe (kenar 14, orta 12, tepe 8); her kat iki kutudan artı biçimi, köşeleri birer piksel
		// oyuk (yuvarlak durur). İkinci kutu dikeyde milim kısa: üst / alt yüzler çakışıp titremesin. Sağa hafif yatık.
		CubeDeformation kisa = new CubeDeformation(0, -0.03F, 0);
		PartDefinition sapka = kafa.addOrReplaceChild("sapka", CubeListBuilder.create()
				.texOffs(64, 0).addBox(-7, -1.5F, -6, 14, 1.5F, 12)
				.texOffs(64, 14).addBox(-6, -1.5F, -7, 12, 1.5F, 14, kisa)
				.texOffs(0, 32).addBox(-6, -3.5F, -5, 12, 2, 10)
				.texOffs(0, 44).addBox(-5, -3.5F, -6, 10, 2, 12, kisa)
				.texOffs(44, 32).addBox(-4, -5, -3, 8, 1.5F, 6)
				.texOffs(44, 40).addBox(-3, -5, -4, 6, 1.5F, 8, kisa), PartPose.offsetAndRotation(0, -6.5F, 0, 0, 0, -0.07F));
		// İki tüy: şapkanın sağ kenarına sokulu, yukarı ve geriye (düzlem; iki yandan görünür)
		sapka.addOrReplaceChild("tuy", CubeListBuilder.create().texOffs(120, 0).addBox(0, -8, -1, 0, 8, 2, BATI),
				PartPose.offsetAndRotation(-6.6F, -2.2F, 2, -0.45F, 0, -0.5F));
		sapka.addOrReplaceChild("tuy2", CubeListBuilder.create().texOffs(124, 0).addBox(0, -6, -1, 0, 6, 2, BATI),
				PartPose.offsetAndRotation(-6.6F, -2.2F, 3.2F, -0.85F, 0, -0.28F));
		// Kulaklar: şapkanın altından yana ve aşağı sarkan yuvarlak kulaklar
		kafa.addOrReplaceChild("sag_kulak", CubeListBuilder.create().texOffs(116, 16).addBox(-3, -1.5F, -0.5F, 3, 3, 1),
				PartPose.offsetAndRotation(-4.5F, -5, 0.5F, 0, 0.25F, -0.35F));
		kafa.addOrReplaceChild("sol_kulak", CubeListBuilder.create().texOffs(116, 16).mirror().addBox(0, -1.5F, -0.5F, 3, 3, 1),
				PartPose.offsetAndRotation(4.5F, -5, 0.5F, 0, -0.25F, 0.35F));
		// Burun: yüzün altında öne çıkık ağız-burun
		kafa.addOrReplaceChild("burun", CubeListBuilder.create().texOffs(116, 12).addBox(-2, -3, -5, 4, 2, 1), PartPose.ZERO);
		// Göz kapakları: kırpma ve uyuklama anında görünür (ortak; MinikModel kırptırır)
		MinikIskelet.kapaklar(kafa, 72, 37);

		PartDefinition govde = kok.getChild("govde");
		govde.addOrReplaceChild("kemer", CubeListBuilder.create().texOffs(72, 32).addBox(-3.5F, 4.5F, -2, 7, 1, 4, new CubeDeformation(0.22F)), PartPose.ZERO);
		// Önde sol kalçada torba; ağzından bir mantar bakar
		PartDefinition torba = govde.addOrReplaceChild("torba", CubeListBuilder.create().texOffs(94, 32).addBox(-1.5F, 0, -1, 3, 2, 2),
				PartPose.offsetAndRotation(1.9F, 5.1F, -2.5F, 0, -0.3F, 0));
		torba.addOrReplaceChild("torba_mantar", CubeListBuilder.create()
				.texOffs(112, 32).addBox(-0.5F, -1, -0.5F, 1, 1, 1)
				.texOffs(104, 32).addBox(-1, -2, -1, 2, 1, 2), PartPose.offsetAndRotation(0.5F, 0.2F, 0, 0, 0, 0.25F));
		// Yaprak pelerin: omuzlardan sırta (düzlem, alt kenarı yaprak uçlu)
		govde.addOrReplaceChild("pelerin", CubeListBuilder.create().texOffs(80, 37).addBox(-4, 0, 0, 8, 8, 0, GUNEY),
				PartPose.offsetAndRotation(0, 0.1F, 2.05F, 0.1F, 0, 0));
		// Kabarık kuyruk: belden geriye çıkar, pelerinin arkasında yukarı kalkar, ucu öne kıvrılır (yandan S, arkadan dik
		// bir tutam). Üç parça: her biri bir öncekine göre döner, sallanınca dalga gibi gecikir.
		PartDefinition kuyruk = govde.addOrReplaceChild("kuyruk", CubeListBuilder.create().texOffs(0, 58).addBox(-1.5F, -1.5F, 0, 3, 3, 3),
				PartPose.offsetAndRotation(0, 6.3F, 1.8F, 0.3F, 0, 0));
		PartDefinition kuyrukOrta = kuyruk.addOrReplaceChild("kuyruk_orta", CubeListBuilder.create().texOffs(96, 37)
				.addBox(-2, -2, 0, 4, 4, 4, new CubeDeformation(0.1F)), PartPose.offsetAndRotation(0, 0, 2.6F, 0.95F, 0, 0));
		kuyrukOrta.addOrReplaceChild("kuyruk_uc", CubeListBuilder.create().texOffs(112, 37)
				.addBox(-1.5F, -1.5F, 0, 3, 3, 3, new CubeDeformation(0.2F)), PartPose.offsetAndRotation(0, 0, 3.8F, 0.85F, 0, 0));

		// Elde: üfleme borusu (ana elde görünür) ve R klibinde boş eldeki mantar
		MinikIskelet.elde(kok, "silah", ZehirliIzciModeli::boru,
				PartPose.offsetAndRotation(MinikIskelet.EL_X, MinikIskelet.EL_Y, 0, 0.42F, 0, 0));
		MinikIskelet.elde(kok, "mantar", ZehirliIzciModeli::mantar, PartPose.offset(MinikIskelet.EL_X, MinikIskelet.EL_Y + 0.6F, -0.4F));
		return ag;
	}

	/** Üfleme borusu, tutuş noktasına göre: kamış öne (−z) 11 piksel, el arka ucun hemen önünde; arkada ağızlık. */
	private static void boru(CubeListBuilder b) {
		b.texOffs(44, 50).addBox(-0.5F, -0.5F, -11, 1, 1, 12, new CubeDeformation(0.1F))   // kamış
				.texOffs(70, 50).addBox(-1, -1, 0.6F, 2, 2, 1, new CubeDeformation(-0.15F))  // ağızlık
				.texOffs(76, 50).addBox(-1, -1, -11.6F, 2, 2, 1, new CubeDeformation(-0.2F)) // uç halkası
				.texOffs(82, 50).addBox(-0.5F, -0.5F, -2.5F, 1, 1, 3, new CubeDeformation(0.28F)) // deri sargı (tutamak)
				.texOffs(90, 50).addBox(0, 0.3F, -9.4F, 0, 3, 2, BATI);                       // püskül
	}

	/** R'de avuçtaki küçük mantar. */
	private static void mantar(CubeListBuilder b) {
		b.texOffs(112, 34).addBox(-0.5F, -1, -0.5F, 1, 2, 1)
				.texOffs(116, 32).addBox(-1.5F, -2.6F, -1.5F, 3, 2, 3);
	}

	/** Birinci şahıs: kısa kürklü kol, elde boru (vuruşta vanilya savurmasıyla birlikte oynar). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition ag = MinikIskelet.birinciSahisKoluAgi();
		MinikIskelet.elde(ag.getRoot(), "silah", ZehirliIzciModeli::boru,
				PartPose.offsetAndRotation(MinikIskelet.BIRINCI_EL_X, MinikIskelet.BIRINCI_EL_Y, 0, 0.2F, 0, 0));
		return MinikIskelet.katman(ag);
	}

	// --- Klipler (çizelge 0..1; süre veriden) ---------------------------------------------------------------------------

	// Boruyu ağza getiren duruş (kol + boru), üç klip paylaşır: omuz öne-içe kayar (kısa kol ağza yetişsin), kol içe döner,
	// boru kendi ekseninde döner ki kamış tam öne baksın, arka ucu ağızda kalsın. Sol el önden destekler.
	private static final float[] KOL = {-101, -40, -6}, BORU = {112, -63, 0}, DESTEK = {-105, 45, 6};
	private static final float OMUZ_X = 0.6F * PX, OMUZ_Y = 0.3F * PX, OMUZ_Z = -2 * PX;

	/** Düz vuruş: boruyu ağza kaldırır (sol el destekler), yanakları şişirip üfler; vuruş anı %18. */
	public static final Klip UFLEME = Klip.ozel("ufleme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, KOL[0], KOL[1], KOL[2]), k(0.18F, KOL[0] - 4, KOL[1], KOL[2]), k(0.5F, KOL[0], KOL[1], KOL[2]), k(0.8F, -20, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.1F, OMUZ_X, OMUZ_Y, OMUZ_Z), p(0.5F, OMUZ_X, OMUZ_Y, OMUZ_Z), p(0.8F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.1F, BORU[0], BORU[1], BORU[2]), k(0.5F, BORU[0], BORU[1], BORU[2]), k(0.8F, 15, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, DESTEK[0], DESTEK[1], DESTEK[2]), k(0.5F, DESTEK[0], DESTEK[1], DESTEK[2]), k(0.8F, -10, 5, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.12F, -OMUZ_X, OMUZ_Y, OMUZ_Z), p(0.5F, -OMUZ_X, OMUZ_Y, OMUZ_Z), p(0.8F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 5, 0, 0), k(0.18F, 1, 0, 0), k(0.5F, 5, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", olcek(o(0, 1, 1, 1), o(0.12F, 1, 1, 1), o(0.17F, 1.08F, 1.08F, 1.08F), o(0.25F, 1, 1, 1), o(1, 1, 1, 1)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -3, 0, 0), k(0.2F, 5, 0, 0), k(0.5F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kuyruk", don(k(0, 0, 0, 0), k(0.2F, 16, 0, 0), k(0.6F, 4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Q: geriye yaslanıp derin nefes (kafa şişer), öne atılıp güçlü üfleme; kulaklar, kuyruk, pelerin savrulur. */
	public static final Klip GUCLU_UFLEME = Klip.ozel("guclu_ufleme", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -16, 0, 0), k(0.22F, 16, 0, 0), k(0.45F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, 0, 1.2F * PX), p(0.22F, 0, 0, -1.8F * PX), p(0.45F, 0, 0, -1.4F * PX), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, -10, 0, 0), k(0.22F, 4, 0, 0), k(0.45F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", olcek(o(0, 1, 1, 1), o(0.12F, 1.12F, 1.12F, 1.12F), o(0.2F, 1.12F, 1.12F, 1.12F), o(0.25F, 0.95F, 0.95F, 0.95F), o(0.35F, 1, 1, 1), o(1, 1, 1, 1)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, KOL[0], KOL[1], KOL[2]), k(0.22F, KOL[0] - 5, KOL[1], KOL[2]), k(0.55F, KOL[0], KOL[1], KOL[2]), k(0.85F, -20, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.1F, OMUZ_X, OMUZ_Y, OMUZ_Z), p(0.55F, OMUZ_X, OMUZ_Y, OMUZ_Z), p(0.85F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.1F, BORU[0], BORU[1], BORU[2]), k(0.55F, BORU[0], BORU[1], BORU[2]), k(0.85F, 15, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, DESTEK[0], DESTEK[1], DESTEK[2]), k(0.55F, DESTEK[0], DESTEK[1], DESTEK[2]), k(0.85F, -10, 5, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.12F, -OMUZ_X, OMUZ_Y, OMUZ_Z), p(0.55F, -OMUZ_X, OMUZ_Y, OMUZ_Z), p(0.85F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, 10, 0, 0), k(0.22F, -28, 0, 0), k(0.55F, -22, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, -8, 0, 0), k(0.22F, 22, 0, 0), k(0.55F, 16, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kulak", don(k(0, 0, 0, 0), k(0.12F, 0, -10, 10), k(0.22F, 0, 50, -10), k(0.5F, 0, 30, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kulak", don(k(0, 0, 0, 0), k(0.12F, 0, 10, -10), k(0.22F, 0, -50, 10), k(0.5F, 0, -30, 0), k(1, 0, 0, 0)))
			.addAnimation("kuyruk", don(k(0, 0, 0, 0), k(0.12F, 20, 0, 0), k(0.22F, -35, 0, 0), k(0.5F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("pelerin", don(k(0, 0, 0, 0), k(0.12F, -5, 0, 0), k(0.25F, 35, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** W: öne eğik koşu duruşu (kollar geride, kulaklar, pelerin, kuyruk savrulur) yeteneğin süresi boyunca; yürüme altta sürer. */
	public static final Klip KOSU = Klip.ozel("kosu", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.05F, 28, 0, 0), k(0.93F, 28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.025F, 0, 1.5F * PX, 0), p(0.05F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.05F, -24, 0, 0), k(0.93F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.05F, 72, 0, 25), k(0.93F, 72, 0, 25), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.05F, 72, 0, -25), k(0.93F, 72, 0, -25), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.05F, 60, 0, 0), k(0.93F, 60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("pelerin", don(k(0, 0, 0, 0), k(0.05F, 60, 0, 0), k(0.93F, 60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kuyruk", don(k(0, 0, 0, 0), k(0.05F, -50, 0, 0), k(0.93F, -50, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kulak", don(k(0, 0, 0, 0), k(0.05F, 0, 50, -8), k(0.93F, 0, 50, -8), k(1, 0, 0, 0)))
			.addAnimation("sol_kulak", don(k(0, 0, 0, 0), k(0.05F, 0, -50, 8), k(0.93F, 0, -50, 8), k(1, 0, 0, 0)))
			.build());

	/** R: tek dizini kırıp çömelir, boş eldeki mantarı önüne koyar (mantar %32'de elden çıkar), kalkar. */
	public static final Klip MANTAR_BIRAKMA = Klip.ozel("mantar_birakma", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.18F, 0, -2.2F * PX, 0), p(0.45F, 0, -2.2F * PX, 0), p(0.72F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 10, 0, 0), k(0.45F, 9, 0, 0), k(0.72F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.18F, -75, 0, 0), k(0.45F, -72, 0, 0), k(0.72F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.18F, 25, 0, 0), k(0.45F, 25, 0, 0), k(0.72F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -30, 0, -6), k(0.32F, -18, 0, -6), k(0.5F, -26, 0, -6), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, 20, 0, 15), k(0.5F, 15, 0, 12), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.18F, -55, 0, 0), k(0.5F, -50, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 10, 0, 0), k(0.5F, 8, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kuyruk", don(k(0, 0, 0, 0), k(0.18F, 25, 0, 0), k(0.5F, 20, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Geri çağırma (döngülü): yere oturur, eller dizlerde, gözleri kapalı başını sallar; kuyruk yavaşça sallanır. */
	public static final Klip BEKLEYIS = Klip.ozel("bekleyis", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, tasi(p(0, 0, -2.4F * PX, 0), p(1, 0, -2.4F * PX, 0)))
			.addAnimation("sag_bacak", don(k(0, -85, 12, 0), k(1, -85, 12, 0)))
			.addAnimation("sol_bacak", don(k(0, -85, -12, 0), k(1, -85, -12, 0)))
			.addAnimation("sag_kol", don(k(0, -38, -12, 0), k(0.5F, -34, -12, 0), k(1, -38, -12, 0)))
			.addAnimation("sol_kol", don(k(0, -38, 12, 0), k(0.5F, -34, 12, 0), k(1, -38, 12, 0)))
			.addAnimation("kafa", don(k(0, 12, 0, -4), k(0.5F, 22, 0, 4), k(1, 12, 0, -4)))
			.addAnimation("kuyruk", don(k(0, 0, -22, 0), k(0.5F, 0, 22, 0), k(1, 0, -22, 0)))
			.addAnimation("sag_kulak", don(k(0, 0, 0, -12), k(1, 0, 0, -12)))
			.addAnimation("sol_kulak", don(k(0, 0, 0, 12), k(1, 0, 0, 12)))
			.build());

	// --- Sürekli hareket ------------------------------------------------------------------------------------------------

	/**
	 * Kuyruk / kulak / tüy / pelerin; R'de avuçtaki mantar, geri çağırmada kapalı gözler. Duruş salınımı, göz kırpma ve
	 * boruyu tutan kolun az sallanması ortak ({@link MinikModel}).
	 */
	static final class Govde extends MinikModel {
		private final ModelPart tuy, tuy2, sagKulak, solKulak, pelerin, kuyruk, kuyrukOrta, kuyrukUc;

		Govde(ModelPart kok) {
			super(kok);
			ModelPart sapka = kafa.getChild("sapka");
			tuy = sapka.getChild("tuy");
			tuy2 = sapka.getChild("tuy2");
			sagKulak = kafa.getChild("sag_kulak");
			solKulak = kafa.getChild("sol_kulak");
			pelerin = govde.getChild("pelerin");
			kuyruk = govde.getChild("kuyruk");
			kuyrukOrta = kuyruk.getChild("kuyruk_orta");
			kuyrukUc = kuyrukOrta.getChild("kuyruk_uc");
			eldeGoster("mantar", MANTAR_BIRAKMA, 0, 0.32F); // R: boş eldeki mantar (yere koyana dek)
		}

		@Override
		protected void minikPoz(AvatarRenderState s) {
			float hiz = Math.min(1, s.walkAnimationSpeed), dur = 1 - hiz, t = s.ageInTicks;
			float adim = s.walkAnimationPos * ADIM_SIKLIGI * 0.6662F;
			boolean sagEl = s.mainArm != HumanoidArm.LEFT;
			float salinim = Mth.sin(t * 0.07F); // ortak duruş salınımıyla aynı faz (pelerin eşlik eder)
			// Kuyruk: duruşta yavaş, yürürken adımla sallanır; uç gecikmeli
			kuyruk.yRot = Mth.sin(t * 0.16F) * 0.3F * dur + Mth.sin(adim) * 0.35F * hiz;
			kuyruk.xRot += Mth.sin(t * 0.09F) * 0.06F - 0.2F * hiz;
			kuyrukOrta.xRot += Mth.sin(t * 0.16F - 0.6F) * 0.1F + 0.15F * hiz;
			kuyrukOrta.yRot = Mth.sin(t * 0.16F - 0.7F) * 0.2F * dur;
			kuyrukUc.xRot += Mth.sin(t * 0.16F - 1.3F) * 0.16F;
			kuyrukUc.yRot = Mth.sin(t * 0.16F - 1.4F) * 0.25F * dur + Mth.sin(adim - 0.8F) * 0.3F * hiz;
			// Kulak seğirmesi: birkaç saniyede bir kısa çırpınma (iki kulak ayrı zamanda)
			float sag = seyrek(t * 0.045F), sol = seyrek(t * 0.045F + 2.1F);
			sagKulak.zRot -= sag * 0.45F - Mth.cos(adim * 2) * 0.08F * hiz;
			solKulak.zRot += sol * 0.45F - Mth.cos(adim * 2) * 0.08F * hiz;
			// Tüyler: nefesle ve adımla esner
			tuy.zRot += Mth.sin(t * 0.1F) * 0.06F + Mth.cos(adim * 2) * 0.12F * hiz;
			tuy2.zRot += Mth.sin(t * 0.1F + 0.7F) * 0.05F + Mth.cos(adim * 2 + 0.5F) * 0.1F * hiz;
			// Pelerin yürürken savrulur
			pelerin.xRot += hiz * 0.45F + Mth.sin(adim * 2) * 0.08F * hiz + salinim * 0.03F * dur;
		}

		/** Geri çağırmada gözler kapalı (uyukluyor). */
		@Override
		protected boolean gozlerKapali(AvatarRenderState s) {
			return ((SampiyonRenderState) s).sampiyonlar$klip() == BEKLEYIS;
		}

	}
}
