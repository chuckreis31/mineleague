package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KorKiz;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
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
import net.minecraft.world.entity.HumanoidArm;

/**
 * Kor Kız (minik): kızıl-turuncu saçlı, iri yeşil gözlü, oyuncak ayısını hiç bırakmayan ateş büyücüsü kız. Ortak minik
 * iskelet + kaküllü saç kabuğu, iki yanda altın tokalı yuvarlak topuzlar ve ensede kısa küt saç, beyaz yakalı (önde iki
 * yuvarlak kanat) mor elbise, beyaz dantelli etek, çıplak bacaklarda beyaz çorap ve koyu ayakkabı. Ana elinde avucunun
 * üstünde süzülen kor ve çevresinde titreyen alev, öbür kolunda koltuğunun altında sıkıca tuttuğu yamalı, düğme gözlü
 * oyuncak ayı (ikisi de modelin parçası). Doku {@code araclar/model/kor_kiz.py} (2 kat çözünürlük).
 * <p>Klipler (süreleri {@code lol/sampiyonlar/kor_kiz.json → mcKlipSuresi}; düz vuruşta süre saldırı aralığından):
 * <ul>
 *   <li>{@link #ALEV_FISKESI} düz vuruş: avucunu omzuna çekip hedefe doğru fiskeler (%18), alev parlar.</li>
 *   <li>{@link #ATES_TOPU_ATMA} Q: koru büyütüp kolunu başının arkasına kurar, omzunun üstünden fırlatır (%20); el boşalır.</li>
 *   <li>{@link #ALEV_PUSKURTME} W: ayağını açıp avucunu öne iter (%15), alev büyür ve titreyerek fışkırır.</li>
 *   <li>{@link #KENDINE_SARILMA} E: ayısıyla kendine sarılıp büzülür (%12), sıçrayıp kollarını iki yana açar (%25).</li>
 *   <li>{@link #AYI_FIRLATMA} R: ayıyı arkaya savurup alttan öne-yukarı fırlatır (%25 = 0,25 sn gecikme); kol boşalır.</li>
 *   <li>{@link #AYIYLA_SALLANMA} geri çağırma (döngülü): oturup ayısını kucağına alır, sallanır, gözleri kapalı.</li>
 * </ul>
 * Sürekli hareket ({@link Govde}): alev titrer ve döner, ayıyı tutan kol az sallanır (ayı koltuğunda), topuzlar ve ense saçı
 * adımla seker, etek açılır. Biçim değiştiren yetenek: R'de ayı yoldaş olarak sahaya inince eldeki gizlenir (sunucu
 * bayrağı {@link KorKiz#BAYRAK_AYI}; ateş ayısının kendisi ayrı varlık).
 */
@ModelSahibi(KorKiz.class)
public final class KorKizModeli extends ModelTanimi {
	/** Konum ofsetleri minikte {@link MinikIskelet#KONUM_OLCEGI} ile küçülür: piksel yazmak için bu çarpanla yaz. */
	private static final float PX = 1 / MinikIskelet.KONUM_OLCEGI;
	private static final Set<Direction> KUZEY = EnumSet.of(Direction.NORTH), BATI = EnumSet.of(Direction.WEST);

	@Override
	public void kur(ModelKurucu k) {
		k.minik(ag(), Govde::new).boy(1.35F).birinciSahisKolu(birinciSahisKolu());
		k.gizle("sag_ayi", KorKiz.BAYRAK_AYI); // R: ayı sahadayken elde değil
		k.gizle("sol_ayi", KorKiz.BAYRAK_AYI);
		k.duzVurus(ALEV_FISKESI).onizleme(0.1F, 0.18F, 0.4F);
		k.yuva(0, ATES_TOPU_ATMA).onizleme(0.12F, 0.2F, 0.4F);
		k.yuva(1, ALEV_PUSKURTME).onizleme(0.08F, 0.15F, 0.4F);
		k.yuva(2, KENDINE_SARILMA).onizleme(0.12F, 0.25F, 0.5F);
		k.yuva(3, AYI_FIRLATMA).onizleme(0.12F, 0.25F, 0.45F);
		k.geriCagirma(AYIYLA_SALLANMA);
	}

	// --- Ağ -------------------------------------------------------------------------------------------------------------

	static MeshDefinition ag() {
		MeshDefinition ag = MinikIskelet.govde();
		PartDefinition kok = ag.getRoot();
		PartDefinition kafa = kok.getChild("kafa");
		// Saç: kaküllü kabuk, iki yanda tokalı yuvarlak topuz, ensede kısa küt saç
		MinikIskelet.sacKabugu(kafa, 64, 0);
		for (boolean sol : new boolean[] {false, true}) {
			String yan = sol ? "sol" : "sag";
			PartDefinition topuz = kafa.addOrReplaceChild(yan + "_topuz",
					NesneParcalari.kure(sol ? CubeListBuilder.create().mirror() : CubeListBuilder.create(), 98, 0, 110, 0, 98, 6, 3.5F, 2.5F),
					PartPose.offset(sol ? 4.9F : -4.9F, -6.3F, 0.9F));
			topuz.addOrReplaceChild(yan + "_toka", (sol ? CubeListBuilder.create().mirror() : CubeListBuilder.create()).texOffs(120, 0)
					.addBox(-0.5F, -1, -0.75F, 1, 2, 1.5F), PartPose.offsetAndRotation(sol ? -1.3F : 1.3F, -1.2F, -0.6F, 0, 0, sol ? -0.5F : 0.5F));
		}
		kafa.addOrReplaceChild("sac_arka", CubeListBuilder.create().texOffs(110, 6).addBox(-4, 0, 0, 8, 3, 1), PartPose.offsetAndRotation(0, -3.6F, 4.1F, 0.1F, 0, 0));
		MinikIskelet.kapaklar(kafa, 120, 12);

		PartDefinition govde = kok.getChild("govde");
		// Beyaz yaka (halka + önde iki yuvarlak kanat), etek ve dantel
		govde.addOrReplaceChild("yaka", CubeListBuilder.create().texOffs(64, 13).addBox(-4, -0.5F, -2.5F, 8, 1, 5, new CubeDeformation(0.15F)), PartPose.ZERO);
		govde.addOrReplaceChild("sag_yaka", CubeListBuilder.create().texOffs(90, 13).addBox(-3, 0, -0.5F, 3, 2, 0.5F), PartPose.offsetAndRotation(0, 0.3F, -2.15F, 0.2F, 0, -0.2F));
		govde.addOrReplaceChild("sol_yaka", CubeListBuilder.create().texOffs(90, 13).mirror().addBox(0, 0, -0.5F, 3, 2, 0.5F), PartPose.offsetAndRotation(0, 0.3F, -2.15F, 0.2F, 0, 0.2F));
		PartDefinition etek = govde.addOrReplaceChild("etek", CubeListBuilder.create().texOffs(64, 20).addBox(-4, 0, -2.75F, 8, 2.5F, 5.5F), PartPose.offset(0, 5.2F, 0));
		etek.addOrReplaceChild("dantel", CubeListBuilder.create().texOffs(91, 20).addBox(-4, 2.1F, -2.75F, 8, 0.5F, 5.5F, new CubeDeformation(0.15F)), PartPose.ZERO);

		// Elde: ana elde kor ve alev, öbür kolunda oyuncak ayı
		MinikIskelet.elde(kok, "silah", b -> NesneParcalari.kure(b, 34, 32, 41, 32, 47, 32, 2, 1.5F),
				PartPose.offsetAndRotation(MinikIskelet.EL_X, MinikIskelet.EL_Y + 0.4F, -1.6F, -0.5F, 0, 0));
		alevEkle(kok.getChild("sag_kol").getChild("sag_silah"));
		alevEkle(kok.getChild("sol_kol").getChild("sol_silah"));
		MinikIskelet.elde(kok, "ayi", KorKizModeli::ayi, PartPose.offsetAndRotation(MinikIskelet.EL_X - 0.4F, MinikIskelet.EL_Y - 0.6F, -1.7F, 0.35F, 0.3F, 0));
		return ag;
	}

	/** Korun üstünde titreyen alev ({@code alev}): çapraz iki düzlem 2x3. */
	private static void alevEkle(PartDefinition silah) {
		silah.addOrReplaceChild("alev", CubeListBuilder.create()
				.texOffs(54, 32).addBox(-1, -3, 0, 2, 3, 0, KUZEY)
				.texOffs(58, 32).addBox(0, -3, -1, 0, 3, 2, BATI), PartPose.offset(0, -0.6F, 0));
	}

	/** Oyuncak ayı, tutuş noktasına (gövdesinin ortası) göre, yüzü önde (−z): kafa, kulaklar, burun, gövde, kollar, bacaklar. */
	private static void ayi(CubeListBuilder b) {
		b.texOffs(0, 32).addBox(-1.25F, -2.5F, -1, 2.5F, 2, 2)
				.texOffs(18, 32).addBox(-1.6F, -3, -0.25F, 1, 1, 0.5F)
				.texOffs(18, 32).addBox(0.6F, -3, -0.25F, 1, 1, 0.5F)
				.texOffs(21, 32).addBox(-0.5F, -1.5F, -1.5F, 1, 1, 0.5F)
				.texOffs(9, 32).addBox(-1.25F, -0.5F, -1, 2.5F, 2.5F, 2)
				.texOffs(24, 32).addBox(-2.1F, -0.3F, -0.5F, 1, 1.5F, 1)
				.texOffs(24, 32).addBox(1.1F, -0.3F, -0.5F, 1, 1.5F, 1)
				.texOffs(28, 32).addBox(-1.2F, 1.6F, -1.2F, 1, 1, 1)
				.texOffs(28, 32).addBox(0.2F, 1.6F, -1.2F, 1, 1, 1);
	}

	/** Birinci şahıs: kısa kol, avuçta kor ve alev (ekranın sağ altında). */
	private static LayerDefinition birinciSahisKolu() {
		MeshDefinition ag = MinikIskelet.birinciSahisKoluAgi();
		MinikIskelet.elde(ag.getRoot(), "silah", b -> NesneParcalari.kure(b, 34, 32, 41, 32, 47, 32, 2, 1.5F),
				PartPose.offsetAndRotation(MinikIskelet.BIRINCI_EL_X, MinikIskelet.BIRINCI_EL_Y + 1.5F, -0.5F, -1.2F, 0, 0));
		alevEkle(ag.getRoot().getChild("sag_kol").getChild("sag_silah"));
		alevEkle(ag.getRoot().getChild("sol_kol").getChild("sol_silah"));
		return MinikIskelet.katman(ag);
	}

	// --- Klipler (çizelge 0..1; süre veriden) ---------------------------------------------------------------------------
	// Kor tutan kol tabanda −14,3°; ayıyı tutan kol Govde'de öne açık (AYI_KOL). Açılar tabana eklenir.

	/** Düz vuruş: avucunu omzuna çeker (%10), hedefe doğru fiskeler (%18), boş kolundaki ayı sallanır. */
	public static final Klip ALEV_FISKESI = Klip.ozel("alev_fiskesi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -90, 30, 30), kd(0.18F, -85, -12, 0), k(0.4F, -70, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.1F, 20, 0, 0), k(0.18F, -10, 0, 0), k(0.4F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, -4, 16, 0), kd(0.18F, 6, -12, 0), k(0.45F, 2, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, -4, -10, 0), k(0.18F, 2, 8, 0), k(0.5F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, 10, 0, -6), k(0.18F, -10, 0, -4), k(0.45F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.18F, -16, 0, 0), k(0.5F, -4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Q: koru büyütüp kolunu başının arkasına kurar (%12), omzunun üstünden fırlatır (%20), el boşalır; seker. */
	public static final Klip ATES_TOPU_ATMA = Klip.ozel("ates_topu_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -170, 0, 16), kd(0.2F, -85, 0, 0), k(0.35F, -50, 0, 0), k(0.6F, 10, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -20, 0, -10), k(0.2F, 15, 0, -10), k(0.5F, 5, 0, -4), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -8, 22, 0), kd(0.2F, 12, -16, 0), k(0.4F, 4, -6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, 0, 0), p(0.24F, 0, 1 * PX, 0), p(0.36F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, -8, -14, 0), k(0.2F, 6, 10, 0), k(0.45F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, 12, 0, 0), k(0.2F, -26, 0, 0), k(0.45F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, -8, 0, 0), k(0.2F, 16, 0, 0), k(0.45F, 4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** W: ayaklarını açıp avucunu göğsüne çeker (%8), öne iter (%15), alev büyüyüp titreyerek fışkırır (%15-60), toparlanır. */
	public static final Klip ALEV_PUSKURTME = Klip.ozel("alev_puskurtme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, -50, 20, 20), kd(0.15F, -95, -10, 0), k(0.3F, -92, -12, 2), k(0.45F, -96, -8, -2),
					k(0.6F, -92, -10, 2), k(0.85F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_silah", don(k(0, 0, 0, 0), k(0.15F, -30, 0, 0), k(0.6F, -30, 0, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, -8, 10, 0), kd(0.15F, 12, -8, 0), k(0.6F, 10, -8, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.08F, -6, 0, 0), k(0.15F, -12, 6, 0), k(0.6F, -10, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, -20, 0, 10), k(0.6F, -20, 0, 10), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, 16, 0, -10), k(0.6F, 16, 0, -10), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** E: ayısıyla kendine sarılıp büzülür (%12), sıçrayıp kollarını iki yana açar (%25), konar, toparlanır. */
	public static final Klip KENDINE_SARILMA = Klip.ozel("kendine_sarilma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -60, 40, -30), kd(0.25F, -110, 0, 70), k(0.5F, -100, 0, 60), k(0.8F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -40, -40, 30), kd(0.25F, -100, 0, -70), k(0.5F, -90, 0, -60), k(0.8F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, -1 * PX, 0), p(0.25F, 0, 1.6F * PX, 0), p(0.4F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 14, 0, 0), kd(0.25F, -8, 0, 0), k(0.5F, -4, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 20, 0, 0), k(0.25F, -18, 0, 0), k(0.5F, -12, 0, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, -20, 0, 0), k(0.25F, 10, 0, 10), k(0.45F, 0, 0, 6), k(0.7F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, -20, 0, 0), k(0.25F, 20, 0, -10), k(0.45F, 0, 0, -6), k(0.7F, 0, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * R: ayıyı tutan kolu arkaya savurur (%12), alttan öne-yukarı fırlatır (%25 = gecikme; ayı elden çıkar), kor tutan eliyle
	 * düştüğü yeri gösterir, toparlanır.
	 */
	public static final Klip AYI_FIRLATMA = Klip.ozel("ayi_firlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, 85, 0, -10), kd(0.25F, -120, 0, -6), k(0.4F, -140, 0, -10), k(0.8F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -30, 0, 20), k(0.3F, -95, -10, 0), k(0.55F, -90, -10, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 12, -24, 0), kd(0.25F, -10, 14, 0), k(0.45F, -4, 6, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.12F, 0, -0.8F * PX, 0), p(0.28F, 0, 0.8F * PX, 0), p(0.4F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, 6, 14, 0), k(0.25F, -16, -6, 0), k(0.5F, -20, -4, 0), k(0.85F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, 18, 0, 0), k(0.25F, -24, 0, 0), k(0.5F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, -12, 0, 0), k(0.25F, 14, 0, 0), k(0.5F, 4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Geri çağırma (döngülü): bağdaş kurup ayısını kucağına bastırır, öne arkaya sallanır, başı ayının üstünde; gözler kapalı. */
	public static final Klip AYIYLA_SALLANMA = Klip.ozel("ayiyla_sallanma", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation(Klip.KOK, tasi(p(0, 0, -2.4F * PX, 0), p(1, 0, -2.4F * PX, 0)))
			.addAnimation(Klip.KOK, don(k(0, 4, 0, 0), k(0.5F, 12, 0, 0), k(1, 4, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, -85, 25, 0), k(1, -85, 25, 0)))
			.addAnimation("sol_bacak", don(k(0, -85, -25, 0), k(1, -85, -25, 0)))
			.addAnimation("sag_kol", don(k(0, -40, 30, 0), k(0.5F, -44, 30, 0), k(1, -40, 30, 0)))
			.addAnimation("sol_kol", don(k(0, -20, -30, 0), k(0.5F, -24, -30, 0), k(1, -20, -30, 0)))
			.addAnimation("kafa", don(k(0, 14, 0, 8), k(0.5F, 18, 0, 10), k(1, 14, 0, 8)))
			.build());

	// --- Sürekli hareket ------------------------------------------------------------------------------------------------

	/** Ayıyı tutan kolun duruşu (radyan): öne ve içe açık, ayı koltuğunda; salınım payı. */
	private static final float AYI_KOL_X = -0.5F, AYI_KOL_SALINIM = 0.3F;

	/**
	 * Alev titrer ve döner (W'de büyür, Q'da fırlatılınca el boş), ayı ana elin öbüründe (R'de fırlatılınca elden çıkar),
	 * topuzlar ve ense saçı adımla seker, etek açılır; geri çağırmada gözler kapalı.
	 */
	static final class Govde extends MinikModel {
		private final ModelPart sagAyi, solAyi, etek, sacArka, sagTopuz, solTopuz;
		private final ModelPart[] alev = new ModelPart[2];

		Govde(ModelPart kok) {
			super(kok);
			sagAyi = sagKol.getChild("sag_ayi");
			solAyi = solKol.getChild("sol_ayi");
			etek = govde.getChild("etek");
			sacArka = kafa.getChild("sac_arka");
			sagTopuz = kafa.getChild("sag_topuz");
			solTopuz = kafa.getChild("sol_topuz");
			alev[0] = sagKol.getChild("sag_silah").getChild("alev");
			alev[1] = solKol.getChild("sol_silah").getChild("alev");
		}

		@Override
		protected void minikPoz(AvatarRenderState s) {
			float hiz = Math.min(1, s.walkAnimationSpeed), dur = 1 - hiz, t = s.ageInTicks;
			float adim = s.walkAnimationPos * ADIM_SIKLIGI * 0.6662F;
			SampiyonRenderState ek = (SampiyonRenderState) s;
			Klip klip = ek.sampiyonlar$klip();
			float sn = ek.sampiyonlar$klipSaniye();
			boolean sagAna = s.mainArm != HumanoidArm.LEFT;
			// Ayı: ana elin öbüründe; tutan kol öne-içe açık, az sallanır; R'de fırlatılınca elden çıkar
			boolean atildi = klip == AYI_FIRLATMA && sn > 0.27F;
			sagAyi.visible = !sagAna && !atildi;
			solAyi.visible = sagAna && !atildi;
			ModelPart ayiKol = sagAna ? solKol : sagKol;
			ayiKol.xRot = ayiKol.xRot * AYI_KOL_SALINIM + AYI_KOL_X;
			ayiKol.zRot += sagAna ? 0.12F : -0.12F;
			// Alev: titrer ve döner; Q'da kurulurken büyür, fırlatılınca el boş; W'de büyüyüp fışkırır
			float buyut = 1.35F;
			if (klip == ATES_TOPU_ATMA) buyut = sn < 0.2F ? 1.35F + sn * 4 : 1.35F;
			if (klip == ALEV_PUSKURTME && sn > 0.1F && sn < 0.7F) buyut = 2.6F;
			for (int i = 0; i < 2; i++) {
				alev[i].yRot = t * 0.35F;
				float boy = 0.85F + 0.25F * Mth.abs(Mth.sin(t * 1.3F + i));
				alev[i].xScale = alev[i].zScale = buyut * (1.1F - 0.2F * boy);
				alev[i].yScale = buyut * boy;
			}
			boolean bos = klip == ATES_TOPU_ATMA && sn > 0.2F && sn < 0.55F;
			if (sagSilah != null) sagSilah.visible &= !bos;
			if (solSilah != null) solSilah.visible &= !bos;
			// Topuzlar ve ense saçı adımla seker
			float sek = Mth.sin(adim * 2) * 0.35F * hiz + Mth.sin(t * 0.08F) * 0.08F * dur;
			sagTopuz.y += sek;
			solTopuz.y += sek;
			sacArka.xRot += -kafa.xRot * 0.6F + hiz * 0.25F + Mth.sin(adim * 2) * 0.1F * hiz;
			// Etek: öne çıkan bacakla açılır
			float acik = Math.abs(sagBacak.xRot - solBacak.xRot);
			etek.xRot = acik * 0.1F;
			etek.zScale = 1 + acik * 0.1F;
		}

		@Override
		protected boolean gozlerKapali(AvatarRenderState s) {
			return ((SampiyonRenderState) s).sampiyonlar$klip() == AYIYLA_SALLANMA;
		}
	}
}
