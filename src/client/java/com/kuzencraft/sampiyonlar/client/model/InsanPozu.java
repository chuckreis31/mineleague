package com.kuzencraft.sampiyonlar.client.model;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * İnsan türünde oyuncu modelinin <b>sürekli</b> pozu (tam / minik modeldeki {@code poz} / {@code minikPoz}'un insan karşılığı):
 * silahı omuzda taşıma, duruşta nefes, yürürken kolun vanilya gibi sallanmaması. Model dosyasında
 * {@code k.insanPozu(Sinif::poz)} ile bağlanır; {@code mixin/PlayerModelMixin} vanilya pozundan <b>sonra</b>, klipten
 * <b>önce</b> çağırır (klip bunun üstüne eklenir). Ek parçaların gizli iskeleti de oyuncu modeli olduğu için parçalar ve
 * eldeki silah aynı pozu alır.
 * <p>Kurallar: yalnız durumdan ({@code s}) oku, alan tutma (aynı model herkes için); kare başına nesne üretme. {@code silah}
 * eldeki silahın tutuş noktasındaki kemiği (klibin {@code silah} kemiği; her kare sıfırdan başlar).
 */
@FunctionalInterface
public interface InsanPozu {
	void poz(PlayerModel m, ModelPart silah, AvatarRenderState s);
}
