package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.jspecify.annotations.Nullable;

/**
 * {@link MinikIskelet} üstüne kurulu model: kafa bakışı izler, yürürken kol-bacak sallanır (kısa adımlar, hızlı tempo, her
 * adımda küçük sekme ve öne eğilme), dururken hafifçe nefes alır ve gövde / kafa ayrı fazda salınır. Elde tutulan
 * ({@link MinikIskelet#elde}, ad "silah") yalnız ana elde görünür; onu tutan kol az sallanır, el kalça önünde kalır. Göz
 * kapakları ({@link MinikIskelet#kapaklar}) varsa ~5 sn'de bir kırpar, {@link #gozlerKapali} doğruyken kapalı kalır. Şampiyona özel sürekli hareket (sallanan kulak, kuyruk, şapka) gerekiyorsa bundan türetip
 * {@link #minikPoz}'u yaz ve {@code k.minik(ag, Sinif::new)} ile kaydet; gerekmiyorsa {@code k.minik(ag)} yeter.
 */
public class MinikModel extends VarlikModeli {
	protected final ModelPart kafa, govde, sagKol, solKol, sagBacak, solBacak;
	/** Elde tutulan (yoksa null): sağ ve sol kopya, yalnız ana eldeki görünür. */
	protected final @Nullable ModelPart sagSilah, solSilah;
	/** Göz kapakları ({@link MinikIskelet#kapaklar}; yoksa null). */
	protected final @Nullable ModelPart kapak;
	/** Yürüme döngüsünün oyuncu modeline göre sıklığı (kısa bacak: daha sık adım). */
	protected static final float ADIM_SIKLIGI = 1.5F;
	/** Elde tutanı taşıyan kolun salınım payı ve öne açısı (radyan): kol az sallanır, el kalça önünde. */
	protected static final float TUTAN_SALINIM = 0.35F, TUTAN_ACI = -0.25F;
	/** Duruştaki salınım (radyan): gövde ve kafa ayrı fazda, yürürken söner. */
	protected static final float GOVDE_SALINIMI = 0.035F, KAFA_SALINIMI = 0.05F;
	/** {@link #eldeGoster} kayıtları (kurucuda eklenir, her kare uygulanır). */
	private final List<EldeGorunus> eldeGorunusler = new ArrayList<>();

	public MinikModel(ModelPart kok) {
		super(kok, MinikIskelet.KONUM_OLCEGI);
		kafa = kok.getChild("kafa");
		govde = kok.getChild("govde");
		sagKol = kok.getChild("sag_kol");
		solKol = kok.getChild("sol_kol");
		sagBacak = kok.getChild("sag_bacak");
		solBacak = kok.getChild("sol_bacak");
		sagSilah = sagKol.hasChild("sag_silah") ? sagKol.getChild("sag_silah") : null;
		solSilah = solKol.hasChild("sol_silah") ? solKol.getChild("sol_silah") : null;
		kapak = kafa.hasChild("kapak") ? kafa.getChild("kapak") : null;
	}

	@Override
	protected final void poz(AvatarRenderState s) {
		kafa.yRot = s.yRot * Mth.DEG_TO_RAD;
		kafa.xRot = s.xRot * Mth.DEG_TO_RAD;
		// Yürüme: oyuncu modelinin salınımı; kısa bacakta sık ve küçük adım
		float hiz = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * ADIM_SIKLIGI * 0.6662F;
		float bacak = Mth.cos(adim) * 0.9F * hiz;
		sagKol.xRot = -Mth.cos(adim) * 0.9F * hiz;
		solKol.xRot = Mth.cos(adim) * 0.9F * hiz;
		sagBacak.xRot = bacak;
		solBacak.xRot = -bacak;
		kafa.zRot = Mth.sin(adim) * 0.06F * hiz; // adımla hafif yalpa
		// Adım açılınca gövde iner (ayaklar yerden kalkmasın), bacaklar dikken en yüksekte: her adımda küçük sekme; öne eğik
		kok.y += (1 - Mth.cos(bacak)) * 2.4F;
		kok.xRot += 0.07F * hiz;
		// Nefes: kollar hafifçe açılıp kapanır, kafa milim iner kalkar
		float nefes = Mth.sin(s.ageInTicks * 0.09F);
		sagKol.zRot = 0.1F + nefes * 0.04F;
		solKol.zRot = -0.1F - nefes * 0.04F;
		kafa.y += nefes * 0.15F;
		boolean sag = s.mainArm != HumanoidArm.LEFT;
		if (sagSilah != null || solSilah != null) {
			if (sagSilah != null) sagSilah.visible = sag;
			if (solSilah != null) solSilah.visible = !sag;
			// Elde tutanı taşıyan kol az sallanır, el kalça önünde (elde tutulan öne-aşağı bakar)
			if (sag ? sagSilah != null : solSilah != null) {
				ModelPart tutan = sag ? sagKol : solKol;
				tutan.xRot = tutan.xRot * TUTAN_SALINIM + TUTAN_ACI;
			}
		}
		// Duruşta hafif salınma (gövde ve kafa ayrı fazda)
		float dur = 1 - hiz;
		kok.zRot += Mth.sin(s.ageInTicks * 0.07F) * GOVDE_SALINIMI * dur;
		kafa.zRot += Mth.sin(s.ageInTicks * 0.07F + 1.3F) * KAFA_SALINIMI * dur;
		// Göz kırpma: ~5 sn'de bir 3 tick
		if (kapak != null) kapak.visible = gozlerKapali(s) || s.ageInTicks % 97 < 3;
		minikPoz(s);
		if (!eldeGorunusler.isEmpty()) {
			SampiyonRenderState ek = (SampiyonRenderState) s;
			Klip oynayan = ek.sampiyonlar$klip();
			float sn = ek.sampiyonlar$klipSaniye();
			for (EldeGorunus g : eldeGorunusler) g.uygula(oynayan, sn, sag);
		}
	}

	/**
	 * Klip anında elde beliren nesne (sırttan alınan kalkan, kemerden alınan bomba, torbadan mantar):
	 * {@code MinikIskelet.elde(kok, ad, ...)} ile iki kola takılmış {@code sag_<ad>} / {@code sol_<ad>}, {@code klip}
	 * oynarken çizelge anı {@code bas < an < son} iken <b>boş elde</b> (ana elin öbürü) görünür, başka zaman gizli.
	 * {@code bas ≤ 0} klibin başından demek. Kurucuda bir kez çağır; dönen kayda {@link EldeGorunus#anaElde()} (elde tutulan
	 * silahın yerine ana elde) ve {@link EldeGorunus#sirttan} (sırttaki / kemerdeki kopya {@code bas}'tan klibin sonuna dek
	 * gizlenir: nesne oradan alındı) eklenebilir. Sunucunun görünüş bayrağıyla ({@code k.gizle}) birleşir.
	 */
	protected final EldeGorunus eldeGoster(String ad, Klip klip, float bas, float son) {
		ModelPart sagP = sagKol.getChild("sag_" + ad), solP = solKol.getChild("sol_" + ad);
		EldeGorunus g = new EldeGorunus(sagP, solP, klip, bas, son);
		eldeGorunusler.add(g);
		return g;
	}

	/** {@link #eldeGoster} kaydı. */
	protected static final class EldeGorunus {
		private final ModelPart sagP, solP;
		private final Klip klip;
		private final float bas, son;
		private boolean anaEl;
		private @Nullable ModelPart sirt;

		private EldeGorunus(ModelPart sagP, ModelPart solP, Klip klip, float bas, float son) {
			this.sagP = sagP;
			this.solP = solP;
			this.klip = klip;
			this.bas = bas;
			this.son = son;
		}

		/** Boş el yerine ana elde göster (ör. iki elle kaldırılan dev bomba). */
		public EldeGorunus anaElde() {
			this.anaEl = true;
			return this;
		}

		/** Sırttaki / kemerdeki kopya {@code bas}'tan klibin sonuna dek gizlenir. */
		public EldeGorunus sirttan(ModelPart sirt) {
			this.sirt = sirt;
			return this;
		}

		void uygula(@Nullable Klip oynayan, float sn, boolean sagAna) {
			boolean basladi = oynayan == klip && (bas <= 0 || sn > bas);
			boolean elde = basladi && sn < son;
			boolean sagda = anaEl == sagAna;
			sagP.visible = elde && sagda;
			solP.visible = elde && !sagda;
			if (sirt != null) sirt.visible = !basladi;
		}
	}

	/**
	 * Sarkan zincir (örgü, kuyruk, kulak, püskül): ilk halka {@code ebeveyn}'in eğiminin %80'ini geri alıp aşağı sarkar,
	 * yürürken arkaya kalkar; halkalar adımla sallanır, uca doğru gecikir ve genlik artar; duruşta hafif salınır. Değerler
	 * başlangıç pozuna eklenir ({@link #minikPoz}'da çağır). En çok üç halka ayrı ayarlıdır, fazlası üçüncünün değerlerini
	 * alır. @param faz zincirler arası faz (iki örgü: 0 ve 1) @param yan ilk halkanın yana sallanma yönü (sağ +1, sol −1)
	 */
	protected final void sarkit(ModelPart[] zincir, ModelPart ebeveyn, AvatarRenderState s, float faz, float yan) {
		float hiz = Math.min(1, s.walkAnimationSpeed), dur = 1 - hiz, t = s.ageInTicks;
		float adim = s.walkAnimationPos * ADIM_SIKLIGI * 0.6662F;
		zincir[0].xRot += -ebeveyn.xRot * 0.8F + hiz * 0.35F + Mth.sin(adim * 2 + faz) * 0.12F * hiz + Mth.sin(t * 0.07F + faz) * 0.03F * dur;
		zincir[0].zRot += -ebeveyn.zRot * 0.8F + Mth.cos(adim) * 0.1F * hiz * yan;
		for (int i = 1; i < zincir.length; i++) {
			int j = Math.min(i, 2);
			zincir[i].xRot += Mth.sin(adim * 2 + faz - SARK_GECIKME[j]) * SARK_GENLIK[j] * hiz + Mth.sin(t * 0.07F + faz - SARK_DUR_GECIKME[j]) * SARK_DUR[j] * dur;
		}
	}

	/** 0..1, çoğu zaman 0: sinüsün tepesinde kısa bir sıçrama (kulak seğirmesi, kırpma): {@code seyrek(t * 0.05F)}. */
	protected static float seyrek(float faz) {
		float v = Math.max(0, Mth.sin(faz));
		v *= v;
		v *= v;
		v *= v;
		return v * v;
	}

	private static final float[] SARK_GECIKME = {0, 0.7F, 1.4F}, SARK_GENLIK = {0.12F, 0.14F, 0.16F}, SARK_DUR_GECIKME = {0, 0.6F, 1.2F},
			SARK_DUR = {0.03F, 0.04F, 0.05F};

	/** Gözler kapalı mı (uyuklama, geri çağırma, kanal): kapaklar sürekli görünür. Klibe göre: {@code sampiyonlar$klip()}. */
	protected boolean gozlerKapali(AvatarRenderState s) {
		return false;
	}

	/** Şampiyona özel sürekli hareket (ek parçalar); ortak poz uygulanmış gelir. */
	protected void minikPoz(AvatarRenderState s) {}
}
