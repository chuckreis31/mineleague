package com.kuzencraft.sampiyonlar.client.mixin;

import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.ModelKaydi;
import com.kuzencraft.sampiyonlar.client.model.SilahKemigi;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.KlipOnbellegi;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Oyuncu modeline şampiyon modeli desteği (her {@code PlayerModel} örneğinde: geniş / ince kollu gövde, zırh modelleri,
 * ek parçaların gizli iskeleti):
 * <ul>
 *   <li>Oyuncu modeli gizli türlerde (tam / minik) bütün kemikler gizlenir; yerine {@code ModelKatmani} çizer. Aynı model
 *       nesnesi bütün oyuncular için kullanıldığından kafa her karede geri açılır (vanilya yalnız gövdeyi / kolları ayarlar).</li>
 *   <li>Oynayan klip ({@code client/model/anim}) vanilya pozunun üstüne uygulanır: ortak kemik adları buradaki parçalara
 *       eşlenir ({@code kok} → kök, {@code kafa} → head, {@code sag_kol} → rightArm...). Katmanlar (zırh, eldeki eşya, ek
 *       parçalar) aynı pozu okur, yani klip onları da taşır.</li>
 *   <li>{@code silah} kemiği: modelde çizilmeyen boş bir parça; klip onu döndürür, {@code ElEsyasiKatmaniMixin} eldeki
 *       eşyaya uygular.</li>
 * </ul>
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin implements SilahKemigi {
	@Unique private final ModelPart sampiyonlar$silah = new ModelPart(List.of(), Map.of());
	@Unique private KlipOnbellegi sampiyonlar$klipler;

	@Override
	public ModelPart sampiyonlar$silahKemigi() {
		return sampiyonlar$silah;
	}

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void sampiyonlar$sampiyonModeli(AvatarRenderState s, CallbackInfo ci) {
		PlayerModel m = (PlayerModel) (Object) this;
		SampiyonRenderState ek = (SampiyonRenderState) s;
		ModelKaydi k = ek.sampiyonlar$model();
		// İzleyicinin (ölü oyuncu) vanilya hayalet kafası kalsın: orada katmanlar da çizilmez
		boolean gizli = k != null && k.oyuncuModeliGizli() && !s.isSpectator;
		m.head.visible = !gizli;
		sampiyonlar$silah.resetPose();
		if (gizli) {
			m.body.visible = false;
			m.rightArm.visible = false;
			m.leftArm.visible = false;
			m.rightLeg.visible = false;
			m.leftLeg.visible = false;
			return;
		}
		// İzleyici hayaleti (ölü tam / minik şampiyon): o modelin klibi oyuncu kemiklerine uymaz (ör. 'sag_silah'), uygulanmaz
		if (k != null && k.oyuncuModeliGizli()) return;
		// İnsan türünün sürekli pozu (silah taşıma, nefes): vanilyadan sonra, klipten önce (klip bunun üstüne eklenir)
		if (k != null && k.insanPozu() != null) k.insanPozu().poz(m, sampiyonlar$silah, s);
		Klip klip = ek.sampiyonlar$klip();
		if (klip == null) return;
		if (sampiyonlar$klipler == null) sampiyonlar$klipler = new KlipOnbellegi(this::sampiyonlar$kemik, 1, "oyuncu");
		sampiyonlar$klipler.al(klip, ek.sampiyonlar$klipAyna()).uygula(ek.sampiyonlar$klipSaniye(), 1);
		KlipOnbellegi.kokuAyagaBagla(m.root());
	}

	@Unique
	private ModelPart sampiyonlar$kemik(String ad) {
		PlayerModel m = (PlayerModel) (Object) this;
		return switch (ad) {
			case Klip.KOK -> m.root();
			case "kafa" -> m.head;
			case "govde" -> m.body;
			case "sag_kol" -> m.rightArm;
			case "sol_kol" -> m.leftArm;
			case "sag_bacak" -> m.rightLeg;
			case "sol_bacak" -> m.leftLeg;
			case Klip.SILAH -> sampiyonlar$silah;
			default -> null;
		};
	}
}
