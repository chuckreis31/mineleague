package com.kuzencraft.sampiyonlar.client.model;

import java.util.function.BiConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.jspecify.annotations.Nullable;

/**
 * İnsan şampiyonun oyuncu modelinin <b>üstüne</b> takılan ek parçalar (boynuz, omuzluk, kemer, pelerin...). Parçalar oyuncu
 * modelinin kemik adlarını taşıyan köklere asılır: {@code kafa}, {@code govde}, {@code sag_kol}, {@code sol_kol},
 * {@code sag_bacak}, {@code sol_bacak} (hepsi isteğe bağlı; kemik kökü oyuncu modelindeki kemiğin yerinde, kutular oyuncu
 * modelinin piksel ölçeğinde). Kemik dönünce parça da döner: yürüme, vanilya savurma, takla ve bizim klipler aynen taşınır.
 * <p>
 * Çizim ertelemeli olduğu için parçalar oyuncu modelinin o anki pozuna güvenemez (çizilirken model başka oyuncunun
 * pozundadır). Bunun yerine burada gizli bir oyuncu iskeleti aynı durumla yeniden pozlanır ve kemik pozları kopyalanır;
 * iskelet {@code PlayerModel} olduğundan {@code mixin/PlayerModelMixin}'in uyguladığı klipler de gelir.
 */
public final class EkModel extends EntityModel<AvatarRenderState> {
	private static final String[] KEMIKLER = {"kafa", "govde", "sag_kol", "sol_kol", "sag_bacak", "sol_bacak"};

	/** Yalnız poz hesabı için (hiç çizilmez); çizim iş parçacığında, bütün ek modeller paylaşır. */
	private static @Nullable PlayerModel iskelet;

	private final ModelPart[] kemikler = new ModelPart[KEMIKLER.length];
	private final @Nullable BiConsumer<ModelPart, AvatarRenderState> herKare;
	/** Görünüş bayrağı kuralları ({@link ModelKurucu#gizle}); yoksa null. Açılışta bir kez yazılır. */
	GorunusKurali @Nullable [] gorunus;

	EkModel(ModelPart kok, @Nullable BiConsumer<ModelPart, AvatarRenderState> herKare, String sampiyon) {
		super(kok);
		this.herKare = herKare;
		int bulunan = 0;
		for (int i = 0; i < KEMIKLER.length; i++) {
			if (kok.hasChild(KEMIKLER[i])) {
				kemikler[i] = kok.getChild(KEMIKLER[i]);
				bulunan++;
			}
		}
		if (bulunan == 0) {
			throw new IllegalStateException(sampiyon + " ek modeli: kökte hiç kemik yok (" + String.join(", ", KEMIKLER) + ")");
		}
	}

	@Override
	public void setupAnim(AvatarRenderState s) {
		super.setupAnim(s);
		GorunusKurali.sifirla(gorunus);
		PlayerModel m = iskelet;
		if (m == null) {
			m = iskelet = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
		}
		m.setupAnim(s);
		kopyala(m.root(), root);
		for (int i = 0; i < kemikler.length; i++) {
			if (kemikler[i] == null) continue;
			kopyala(switch (i) {
				case 0 -> m.head;
				case 1 -> m.body;
				case 2 -> m.rightArm;
				case 3 -> m.leftArm;
				case 4 -> m.rightLeg;
				default -> m.leftLeg;
			}, kemikler[i]);
		}
		if (herKare != null) herKare.accept(root, s);
		GorunusKurali.uygula(gorunus, s);
	}

	private static void kopyala(ModelPart kaynak, ModelPart hedef) {
		hedef.x = kaynak.x;
		hedef.y = kaynak.y;
		hedef.z = kaynak.z;
		hedef.xRot = kaynak.xRot;
		hedef.yRot = kaynak.yRot;
		hedef.zRot = kaynak.zRot;
		hedef.xScale = kaynak.xScale;
		hedef.yScale = kaynak.yScale;
		hedef.zScale = kaynak.zScale;
	}
}
