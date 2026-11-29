package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.TusGocu;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;

/** Tuş göçü: eski varsayılandaki atamalar (Z, Alt, 1, büyü G/H) yeniye çekilir, oyuncunun seçtiği atamalar (Q, K) korunur. */
@Katman(Katman.HIZLI)
public class TusGocuTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		String sonuc = context.computeOnClient(mc -> {
			try {
				java.nio.file.Files.deleteIfExists(FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar_tuslar.txt"));
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
			SampiyonlarClient.TUSLAR[0].setKey(InputConstants.getKey("key.keyboard.z"));
			SampiyonlarClient.TUSLAR[1].setKey(InputConstants.getKey("key.keyboard.q"));
			SampiyonlarClient.GELISTIR_TUSU.setKey(InputConstants.getKey("key.keyboard.left.alt"));
			SampiyonlarClient.ESYA_TUSLARI[0].setKey(InputConstants.getKey("key.keyboard.1"));
			SampiyonlarClient.BUYU_TUSLARI[0].setKey(InputConstants.getKey("key.keyboard.g"));
			SampiyonlarClient.BUYU_TUSLARI[1].setKey(InputConstants.getKey("key.keyboard.k"));
			TusGocu.uygula(mc);
			String r = SampiyonlarClient.TUSLAR[0].saveString() + " " + SampiyonlarClient.TUSLAR[1].saveString() + " "
					+ SampiyonlarClient.GELISTIR_TUSU.saveString() + " " + SampiyonlarClient.ESYA_TUSLARI[0].saveString() + " "
					+ SampiyonlarClient.BUYU_TUSLARI[0].saveString() + " " + SampiyonlarClient.BUYU_TUSLARI[1].saveString();
			// İkinci büyü eski H'de kalmışsa G'ye (göç 2. kez: dosya silinir)
			try {
				java.nio.file.Files.deleteIfExists(FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar_tuslar.txt"));
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
			SampiyonlarClient.BUYU_TUSLARI[1].setKey(InputConstants.getKey("key.keyboard.h"));
			TusGocu.uygula(mc);
			r += " " + SampiyonlarClient.BUYU_TUSLARI[1].saveString();
			// Testten sonra varsayılana dön
			SampiyonlarClient.TUSLAR[1].setKey(SampiyonlarClient.TUSLAR[1].getDefaultKey());
			SampiyonlarClient.BUYU_TUSLARI[1].setKey(SampiyonlarClient.BUYU_TUSLARI[1].getDefaultKey());
			net.minecraft.client.KeyMapping.resetMapping();
			return r;
		});
		boolean tamam = sonuc.equals("key.keyboard.1 key.keyboard.q key.keyboard.left.control key.keyboard.5 key.keyboard.f key.keyboard.k key.keyboard.g");
		System.out.println("[TUS-GOCU] " + sonuc + " -> " + (tamam ? "TAMAM" : "HATA"));
		if (!tamam) throw new AssertionError("Tus gocu: " + sonuc);
	}
}
