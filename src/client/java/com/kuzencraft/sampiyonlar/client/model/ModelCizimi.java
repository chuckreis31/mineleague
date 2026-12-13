package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.anim.AnimasyonDurumu;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Şampiyon modelinin çizim durumuna yazılan kısmı (mixin'lerin çağırdığı tek yer): hangi model, hangi klip hangi anda,
 * elde hangi silah, etiket ne yükseklikte. Hepsi durum <b>çıkarılırken</b> hesaplanır; modeller ve katman çizimde yalnız
 * durumdan okur (çizim ertelemeli, aynı model nesnesi herkes için kullanılır).
 */
public final class ModelCizimi {
	private ModelCizimi() {}

	/** {@code AvatarRenderer.extractRenderState} sonunda (mixin/AvatarRendererMixin). */
	public static void durumYaz(Avatar e, AvatarRenderState s, float kesir) {
		SampiyonRenderState ek = (SampiyonRenderState) s;
		ModelKaydi k = Modeller.get(e);
		ek.sampiyonlar$model(k);
		if (k == null) {
			ek.sampiyonlar$klip(null, 0, false);
			ek.sampiyonlar$bayraklar(0);
			return;
		}
		ek.sampiyonlar$bayraklar(com.kuzencraft.sampiyonlar.champion.ModelBayraklari.deger(e));
		Minecraft mc = Minecraft.getInstance();
		// Bakana görünmeyen (vanilya görünmezliği) oyuncuda silah da çizilmez: vanilya eldeki eşyayı çizer, havada duran
		// kılıç yerini ele verirdi. Kendine / takımına hayalet görünen oyuncuda kalır.
		if (!k.oyuncuModeliGizli() && !(s.isInvisible && s.isInvisibleToPlayer)
				&& !com.kuzencraft.sampiyonlar.client.efekt.KatmanAnahtari.silahKapali) silahTak(mc, e, s, k);
		boolean bastir = AnimasyonDurumu.yaz(e, s, kesir);
		// Klip kolu kendisi oynatır: vanilya savurma üstüne binmesin. Birinci şahısta klip yok (kemik değil poz yığını),
		// orada vanilya savurma silahı taşımaya devam eder.
		if (bastir && !(e == mc.player && mc.options.getCameraType().isFirstPerson())) {
			s.swingAnimation = 0;
			s.currentSwing = null;
		}
		// Ar-Ge 27: kameraya çok yakın dost yarı saydam (YakinDost). İnsan türünde oyuncu gövdesi de vanilyada değil
		// ModelKatmani'nda saydam çizilir: vanilyanın saydam gövdesi sabit %15 opaklık, mesafeyle geçiş vermiyor
		if (s.isInvisible) {
			YakinDost.sil(s);
		} else if (YakinDost.yaz(e, s) < 0.999F && !k.oyuncuModeliGizli()) {
			s.isInvisible = true;
			s.isInvisibleToPlayer = true;
		}
		// İsim etiketi görünen modelin tepesine (vanilya çarpışma kutusunun tepesine koyar)
		if (k.boy > 0 && s.nameTagAttachment != null) {
			float fark = k.boy * s.scale - e.getBbHeight();
			if (Math.abs(fark) > 0.05F) s.nameTagAttachment = s.nameTagAttachment.add(0, fark, 0);
		}
	}

	/**
	 * Üçüncü şahıs: boş ele şampiyonun silahını çizim durumunda koyar (vanilya {@code ItemInHandLayer} el kemiğine bağlı
	 * çizer; savurma ve klipler silahı taşır). Oyuncu gerçek bir eşya tutuyorsa dokunulmaz.
	 */
	private static void silahTak(Minecraft mc, Avatar e, AvatarRenderState s, ModelKaydi k) {
		ItemStack ana = k.silah(true), yan = k.silah(false);
		if (ana == null && yan == null) return;
		ItemModelResolver cozucu = mc.getItemModelResolver();
		boolean sagAna = s.mainArm == HumanoidArm.RIGHT;
		for (int i = 0; i < 2; i++) {
			ItemStack silah = i == 0 ? ana : yan;
			if (silah == null) continue;
			boolean sag = (i == 0) == sagAna;
			if (sag) {
				if (!s.rightHandItemStack.isEmpty()) continue;
				cozucu.updateForLiving(s.rightHandItemState, silah, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, e);
				s.rightHandItemStack = silah;
				s.rightArmPose = HumanoidModel.ArmPose.ITEM;
			} else {
				if (!s.leftHandItemStack.isEmpty()) continue;
				cozucu.updateForLiving(s.leftHandItemState, silah, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, e);
				s.leftHandItemStack = silah;
				s.leftArmPose = HumanoidModel.ArmPose.ITEM;
			}
		}
	}

	/**
	 * Birinci şahıs: boş elde yumruk yerine silah ({@code FirstPersonHandsAndItems.extractRenderState} sonunda,
	 * mixin/BirinciSahisSilahMixin). Yalnız çizim durumu değişir; oyuncunun elindeki eşya ve el değiştirme animasyonu aynı.
	 */
	public static void birinciSahisSilah(LocalPlayer p, FirstPersonHandsAndItemsRenderState s) {
		ModelKaydi k = Modeller.get(p);
		if (k == null) return;
		boolean sagAna = p.getMainArm() == HumanoidArm.RIGHT;
		ItemModelResolver cozucu = Minecraft.getInstance().getItemModelResolver();
		ItemStack ana = k.silah(true), yan = k.silah(false);
		if (ana != null && s.mainHandItem.isEmpty()) {
			ItemDisplayContext b = sagAna ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
			s.mainHandItem = ana;
			cozucu.updateForTopItem(s.mainHandRenderState, ana, b, p.level(), p, p.getId() + b.ordinal());
		}
		if (yan != null && s.offHandItem.isEmpty()) {
			ItemDisplayContext b = sagAna ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
			s.offHandItem = yan;
			cozucu.updateForTopItem(s.offHandRenderState, yan, b, p.level(), p, p.getId() + b.ordinal());
		}
	}

	/**
	 * Birinci şahıs boş el (mixin/BirinciSahisElMixin): oyuncu modeli gizli türlerde insan kolu çizilmez; modelin birinci
	 * şahıs kolu varsa o çizilir. @return vanilya kolu iptal edilsin mi
	 */
	public static boolean birinciSahisEl(AvatarRenderState s, HumanoidArm kol, PoseStack ps, SubmitNodeCollector c, int isik) {
		ModelKaydi k = ((SampiyonRenderState) s).sampiyonlar$model();
		if (k == null || !k.oyuncuModeliGizli()) return false;
		Model.Simple m = k.birinciSahisKolu(kol);
		if (m != null) c.submitModel(m, Unit.INSTANCE, ps, k.cizimTuru(false), isik, OverlayTexture.NO_OVERLAY, -1, null, 0);
		return true;
	}
}
