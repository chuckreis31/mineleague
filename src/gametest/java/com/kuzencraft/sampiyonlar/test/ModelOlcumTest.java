package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.client.model.Modeller;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * 3B şampiyon modellerinin çizim maliyeti (kaba ölçüm, makineye bağlı; eşik yok): görüş alanında 10 modelli oyuncu
 * (dört örnek model sırayla; her saniye bir klip tetiklenir) varken kare hızı, modeller açık ve kapalı
 * ({@code Modeller.kapali}: düz oyuncu modeli + skin). Sonuç log'da {@code [MODELOLCUM]} satırlarında ve test özetinde.
 * <p>{@code gradlew runClientGameTest -Ptest=ModelOlcumTest}
 */
@Katman(Katman.ELLE)
public class ModelOlcumTest extends TestTabani {
	private static final String[] MODELLER = {"kral_muhafizi", "doymaz_canavar", "zehirli_izci", "demir_boynuz"};
	private static final int SANIYE = 8;

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		if (System.getProperty("sampiyonlar.harita") != null) return;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamerule spawn_mobs false");
			s.runCommand("kill @e[type=!player]");
			s.runCommand("tp @p 0.5 -60 0.5 0 5");
			c.runOnClient(mc -> {
				mc.options.framerateLimit().set(260); // sınırsız
				mc.options.enableVsync().set(false);
				if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			});
			List<Integer> mankenler = new ArrayList<>();
			for (int i = 0; i < 10; i++) {
				int no = i;
				// iki sıra, 5'er: oyuncunun 6-8 blok önünde
				mankenler.add(s.computeOnServer(sv -> ModelTest.manken(sv, "Olcum" + no, MODELLER[no % MODELLER.length],
						0.5 + (no % 5 - 2) * 1.6, -60, 6.5 + (no / 5) * 2.2, 180).getId()));
			}
			c.waitTicks(40);
			double acik = olc(mankenler);
			c.takeScreenshot("modelolcum-acik");
			c.runOnClient(mc -> Modeller.kapali = true);
			c.waitTicks(20);
			double kapali = olc(mankenler);
			c.takeScreenshot("modelolcum-kapali");
			c.runOnClient(mc -> Modeller.kapali = false);
			c.waitTicks(20);
			double acik2 = olc(mankenler);
			double ortAcik = (acik + acik2) / 2;
			double fark = 1000 / ortAcik - 1000 / kapali;
			satir(String.format(java.util.Locale.ROOT, "10 modelli oyuncu: modeller acik %.0f fps (%.0f / %.0f), kapali %.0f fps; kare basina fark %.3f ms (oyuncu basina %.3f ms)",
					ortAcik, acik, acik2, kapali, fark, fark / 10));
			kontrol("olcum alindi (fps > 0)", ortAcik, ortAcik > 0 && kapali > 0);
			s.runOnServer(sv -> mankenler.forEach(id -> ModelTest.mankenKaldir(sv, id)));
		}
		bitir("Model ölçümü");
	}

	/** {@link #SANIYE} saniye boyunca saniyelik kare hızının ortalaması; her saniye bütün mankenlerde bir klip tetiklenir. */
	private double olc(List<Integer> mankenler) {
		double toplam = 0;
		c.waitTicks(20); // sayaç yeni duruma otursun
		for (int sn = 0; sn < SANIYE; sn++) {
			int tetik = sn % 2 == 0 ? ModelAnimasyon.DUZ_VURUS : sn % 4;
			s.runOnServer(sv -> {
				for (int id : mankenler) ModelAnimasyon.yayinla((ServerPlayer) sv.overworld().getEntity(id), tetik, tetik == ModelAnimasyon.DUZ_VURUS ? 16 : 0);
			});
			c.waitTicks(20);
			toplam += c.computeOnClient(mc -> mc.getFps());
		}
		return toplam / SANIYE;
	}
}
