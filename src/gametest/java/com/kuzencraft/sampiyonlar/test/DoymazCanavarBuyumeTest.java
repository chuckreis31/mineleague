package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.client.efekt.CanCubugu;
import com.kuzencraft.sampiyonlar.client.model.Modeller;
import com.kuzencraft.sampiyonlar.client.model.anim.AnimasyonDurumu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Doymaz Canavar'ın Ziyafet yığınıyla büyümesi 3B modele yansıyor mu (önizleme + ölçüm; ekran görüntüsü
 * {@code model-doymaz-canavar-buyume}). İki manken yan yana: solda yığınsız, sağda boyut yığını en çok (+%100 değil, oyunda
 * sık görülen +%60: 6 yığın × %10). Büyüme şampiyon sınıfında ölçek özniteliğiyle ({@code Attributes.SCALE}) uygulanır;
 * çizici modeli, can çubuğu tepesini ({@link CanCubugu#tepe}) ve etiketi aynı oranda büyütmeli. Ardından 20 blok öteden
 * görüntü ({@code model-doymaz-canavar-uzak}) ve düz vuruş klip sırası (pençe / ısırık, Keskin Dikenler'de diken savurma).
 */
@Katman(Katman.ELLE)
public class DoymazCanavarBuyumeTest extends TestTabani {
	private static final double Y = -60;
	private static final double BUYUME = 0.6;

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		if (System.getProperty("sampiyonlar.harita") != null) return;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("fill -9 -61 -9 9 -61 9 minecraft:smooth_stone");
			s.runCommand("fill -9 -60 9 9 -52 9 minecraft:light_gray_concrete");
			s.runCommand("weather clear");
			s.runCommand("gamerule spawn_mobs false");
			s.runCommand("kill @e[type=!player]");
			String oyuncu = gercekAd(s);
			s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
			int kucuk = s.computeOnServer(sv -> ModelTest.manken(sv, "Manken_dc_1", "doymaz_canavar", -1.3, Y, 2.5, 180).getId());
			int buyuk = s.computeOnServer(sv -> {
				ServerPlayer m = ModelTest.manken(sv, "Manken_dc_2", "doymaz_canavar", 2.2, Y, 2.5, 180);
				m.getAttribute(Attributes.SCALE).addOrUpdateTransientModifier(new AttributeModifier(Sampiyonlar.id("doymaz_canavar_boy"), BUYUME,
						AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
				return m.getId();
			});
			c.runOnClient(mc -> {
				mc.options.setCameraType(CameraType.FIRST_PERSON);
				mc.options.fov().set(50);
			});
			s.runCommand("tp " + oyuncu + " 0.5 " + Y + " -9.5 0 -8");
			c.waitTicks(30);
			c.takeScreenshot("model-doymaz-canavar-buyume");
			double[] olcum = c.computeOnClient(mc -> {
				LivingEntity a = (LivingEntity) mc.level.getEntity(kucuk), b = (LivingEntity) mc.level.getEntity(buyuk);
				return new double[] {a.getScale(), b.getScale(), CanCubugu.tepe(a), CanCubugu.tepe(b), Modeller.boy(b)};
			});
			kontrol("istemcide olcek (buyuk manken)", olcum[1], Math.abs(olcum[1] - (1 + BUYUME)) < 0.01);
			kontrol("can cubugu tepesi yiginsiz = model boyu", olcum[2], Math.abs(olcum[2] - olcum[4]) < 0.01);
			kontrol("can cubugu tepesi buyuyunce olcekle", olcum[3], Math.abs(olcum[3] - olcum[4] * (1 + BUYUME)) < 0.01);
			// 20 blok öteden, oyundaki bakış açısıyla: siluet tek bakışta okunuyor mu (yalnız görüntü)
			s.runCommand("fill -9 -60 9 9 -52 9 minecraft:air");
			c.runOnClient(mc -> mc.options.fov().set(70));
			s.runCommand("tp " + oyuncu + " 0.5 " + (Y + 3) + " -17.5 0 8");
			c.waitTicks(15);
			c.takeScreenshot("model-doymaz-canavar-uzak");
			s.runOnServer(sv -> {
				ModelTest.mankenKaldir(sv, kucuk);
				ModelTest.mankenKaldir(sv, buyuk);
			});
			vurusSirasi();
		}
		bitir("Doymaz Canavar büyüme");
	}

	/**
	 * Gerçek yol (OtomatikSaldiri → şampiyon kancası → ModelAnimasyon): düz vuruşlar pençe, ısırık, pençe sırasıyla; Keskin
	 * Dikenler doluyken diken savurma. İkinci bildirim aynı tick'te gelir, istemcide pençenin yerine geçmeli.
	 */
	private void vurusSirasi() {
		hazirla("doymaz_canavar");
		c.runOnClient(mc -> mc.gui.setScreen(null));
		int ben = s.computeOnServer(sv -> oyuncu(sv).getId());
		int k = kukla(0, 2);
		c.waitTicks(3);
		String[] sira = new String[4];
		for (int i = 0; i < sira.length; i++) {
			if (i == 3) {
				yetenek(2); // Keskin Dikenler
				c.waitTicks(3);
			}
			s.runOnServer(sv -> {
				st(sv).sonrakiSaldiri = 0;
				OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, k));
			});
			c.waitTicks(3);
			Klip klip = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben));
			sira[i] = klip == null ? "-" : klip.ad;
			c.runOnClient(mc -> AnimasyonDurumu.sifirla());
			c.waitTicks(2);
		}
		String beklenen = "pence,isirik,pence,diken_savurma";
		String olcum = String.join(",", sira);
		kontrol("vurus klipleri sirasi (" + beklenen + ")", olcum, olcum.equals(beklenen));
		s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
	}
}
