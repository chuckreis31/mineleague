package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.jspecify.annotations.Nullable;

/**
 * Hazır silah taşıma pozları ({@link InsanPozu}; {@code k.insanPozu(TasimaPozu.MUHAFIZ)}). Ana kol silahı taşır (nefesle
 * hafif iner kalkar, yürürken adımla yaylanır, vanilya gibi sallanmaz); öbür kol ya yarım salınır ya da silahı destekler
 * (iki el). Klip oynarken poz, klibin başında ve sonunda yumuşakça vanilya eşya tutma pozuna (sağ kol −18°: bütün
 * kliplerin tabanı) geçer ({@link #klipAgirligi}). Gerçek bir eşya tutuluyorsa (maç dışı), binerken, yüzerken, uçarken,
 * eşya kullanırken vanilya pozu kalır.
 * <p>Açılar derece; kol x− = öne / yukarı, sağ kol y+ = dışa döner, z+ = yana açılır; silah x+ = ucu yukarı / geriye
 * ({@code TUTUS_DIK} ile dik modellenmiş silahta: 0 = uç öne, ~60 kol −32° iken dik). Sol elli oyuncuda y / z aynalanır.
 * {@code araclar/poz_sim.py} kılıç ekseninin omuzluk / kafa çarpışmasını önden ölçer; değerleri oradan seç, kontak
 * sayfasından doğrula ({@code model_onizleme.py --kitaplik} insan modellerinde bütün hazır pozları da çeker).
 */
public final class TasimaPozu implements InsanPozu {
	/**
	 * Muhafız taşıyışı (Kral Muhafızı): kabza kalçanın önünde, namlu omuzluğun önünde dik ve omza yaslı, ucu başın üstünde.
	 * Büyük omuzluk + geniş namluda omza yatırma iç içe girer; bu poz girmez. Öbür kol yarım salınır.
	 */
	public static final TasimaPozu MUHAFIZ = new TasimaPozu("muhafiz", -32, 4, 10, 60, 10, 0, null);
	/**
	 * Önde dik tutuş (asa, sancak, mızrak, büyük çekiç sapı): el göbek önünde, silah gövdenin önünde dik; öbür kol yarım
	 * salınır. Uzun silahta alt ucu dizin önüne iner.
	 */
	public static final TasimaPozu ONDE_DIK = new TasimaPozu("onde_dik", -48, -34, 4, 42, 10, 0, null);
	/** Tek el yan tutuş (hafif kılıç, hançer, tabanca): kol hafif önde sarkık, ucu öne-aşağı (28 piksellik namluda uç yere yakın); öbür kol yarım salınır. */
	public static final TasimaPozu YAN_TEK_EL = new TasimaPozu("yan_tek_el", -10, 0, 6, -40, 0, 0, null);
	/**
	 * İki el önde (balta, büyük kılıç, tüfek, kalkan arkası): silah göğsün önünde çapraz, uç sol omzun üstüne yatık; öbür el
	 * sapı tutar.
	 */
	public static final TasimaPozu IKI_EL = new TasimaPozu("iki_el", -40, -28, 4, 36, -30, 0, new float[] {-48, 30, 0});
	/** Asa (yürüme sopası gibi): kol yanda hafif önde, asa dik, alt ucu yere yakın; öbür kol yarım salınır. */
	public static final TasimaPozu ASA = new TasimaPozu("asa", -32, 38, -6, 60, -10, 0, null);

	/** Önizleme (ModelTest --kitaplik) bütün hazır pozları sırayla çeker. */
	public static final TasimaPozu[] HEPSI = {MUHAFIZ, ONDE_DIK, YAN_TEK_EL, IKI_EL, ASA};

	/** Vanilya eşya tutma pozu (kliplerin tabanı), derece. */
	public static final float NOTR_KOL_X = -18;
	private static final float DERECE = Mth.DEG_TO_RAD;

	public final String ad;
	private final float kolX, kolY, kolZ, silahX, silahY, silahZ;
	/** Öbür kol sabit (x, y, z; iki el) ya da null (yarım salınım). */
	private final float @Nullable [] destek;

	public TasimaPozu(String ad, float kolX, float kolY, float kolZ, float silahX, float silahY, float silahZ, float @Nullable [] destek) {
		this.ad = ad;
		this.kolX = kolX;
		this.kolY = kolY;
		this.kolZ = kolZ;
		this.silahX = silahX;
		this.silahY = silahY;
		this.silahZ = silahZ;
		this.destek = destek;
	}

	@Override
	public void poz(PlayerModel m, ModelPart silah, AvatarRenderState s) {
		if (s.isSpectator || s.isVisuallySwimming || s.isFallFlying || s.isPassenger || s.isUsingItem || s.bedOrientation != null) return;
		ModelKaydi kayit = ((SampiyonRenderState) s).sampiyonlar$model();
		boolean sag = s.mainArm == HumanoidArm.RIGHT;
		// Gerçek bir eşya tutuyorsa (maç dışı) vanilya pozu kalır
		if (kayit == null || (sag ? s.rightHandItemStack : s.leftHandItemStack) != kayit.silah(true)) return;
		ModelPart ana = sag ? m.rightArm : m.leftArm, yan = sag ? m.leftArm : m.rightArm;
		float ayna = sag ? 1 : -1;
		float w = 1 - klipAgirligi((SampiyonRenderState) s);
		float yuru = Math.min(1, s.walkAnimationSpeed);
		float adim = s.walkAnimationPos * 0.6662F;
		float nefes = Mth.sin(s.ageInTicks * 0.08F);
		float comel = s.isCrouching ? 0.4F : 0;
		// Ana kol: silahı taşır (nefesle hafif iner kalkar, yürürken adımla hafif yaylanır)
		float kx = kolX + nefes * 1.5F + Mth.sin(adim * 2) * 2.5F * yuru;
		ana.xRot = Mth.lerp(w, NOTR_KOL_X, kx) * DERECE + comel;
		ana.yRot = ayna * w * kolY * DERECE;
		ana.zRot = ayna * w * kolZ * DERECE;
		silah.xRot = w * (silahX - nefes * 1.5F) * DERECE;
		silah.yRot = ayna * w * silahY * DERECE;
		silah.zRot = ayna * w * silahZ * DERECE;
		if (destek != null) {
			// Öbür el silahı tutar (nefesle ana kolla birlikte)
			yan.xRot = Mth.lerp(w, 0, destek[0] + nefes * 1.5F) * DERECE + comel;
			yan.yRot = -ayna * w * destek[1] * DERECE;
			yan.zRot = -ayna * w * destek[2] * DERECE;
			return;
		}
		// Öbür kol: duruşta hafif yana açık, yürürken vanilyanın yarısı kadar salınır (klipte sabit)
		float salinim = Mth.cos(adim + (sag ? 0 : Mth.PI)) * s.walkAnimationSpeed * 0.55F;
		yan.xRot = w * (salinim + (-4 + nefes * 1.2F) * DERECE) + comel;
		yan.yRot = 0;
		yan.zRot = -ayna * w * (6 + nefes) * DERECE;
	}

	/**
	 * Klibin taşıma pozunu bastırma ağırlığı (0 = taşıma, 1 = klibin tabanı): başta ve sonda yumuşak geçiş. Döngülü klipte
	 * hep 1; uzun klipte ({@link Klipler#DIZ_COKME}: kanal süresine gerilir) geçiş payı kısa.
	 */
	public static float klipAgirligi(SampiyonRenderState ek) {
		Klip klip = ek.sampiyonlar$klip();
		if (klip == null) return 0;
		if (klip.dongulu()) return 1;
		float oran = ek.sampiyonlar$klipSaniye() / klip.tanim.lengthInSeconds();
		boolean uzun = klip == Klipler.DIZ_COKME;
		float gir = uzun ? 0.04F : 0.1F, cik = uzun ? 0.03F : 0.25F;
		float a = Mth.clamp(Math.min(oran / gir, (1 - oran) / cik), 0, 1);
		return a * a * (3 - 2 * a);
	}

	/** Önizleme: hazır pozu bir süre zorla (null = model dosyasınınki). Yalnız ModelTest. */
	public static volatile @Nullable InsanPozu testPoz;

	static {
		com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("TasimaPozu.testPoz", () -> testPoz = null);
	}

	@Override
	public String toString() {
		return ad;
	}
}
