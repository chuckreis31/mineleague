package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Rüzgar Kılıcı E→Q (EQ): gerçek tuş basışlarıyla (oyuncu gibi, göstergeli ve hızlı atış modunda) E ile kuklaya atılıp
 * atılmanın başında/ortasında/sonunda Q basılır. LoL'deki gibi Q atılma sürerken BASILDIYSA varışta dairesel darbe
 * olmalı (bırakma anı önemsiz).
 * <p>Yerleşim (oyuncu +Z'ye bakar): A (0, 4) atılma hedefi → varış ≈ (0, 6,5); B (-1,8, 5,2) varışın arkasında yanda
 * (yalnız daire vurur); C (0, 12) varışın önünde (yalnız düz Q çizgisi vurur).
 */
@Katman(Katman.HIZLI)
public class RuzgarEqTest extends TestTabani {
	public RuzgarEqTest() {
		super("EQ");
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));

			// Göstergeli mod (varsayılan): Q basılı tutulunca atılmaz, bırakınca atılır
			context.runOnClient(mc -> SampiyonlarClient.hizliAtis = false);
			for (int gecikme : new int[] {0, 2, 4, 6, 8}) {
				for (int tutma : new int[] {1, 4, 8, 16}) dene("gosterge", gecikme, tutma, false);
			}
			// Geç basış: düz Q kalmalı
			dene("gosterge", 20, 2, false);
			// Kasırga hazırken (Q3): EQ havaya kaldırmalı
			dene("gosterge", 3, 4, true);
			// Hızlı atış (N): basınca atılır
			context.runOnClient(mc -> SampiyonlarClient.hizliAtis = true);
			for (int gecikme : new int[] {0, 3, 6}) dene("hizli", gecikme, 2, false);
			context.runOnClient(mc -> SampiyonlarClient.hizliAtis = false);

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		if (!hatalar.isEmpty()) throw new AssertionError("EQ testleri başarısız: " + hatalar);
	}

	/**
	 * @param gecikme E tuşuna basıldıktan kaç tick sonra Q'ya basılır
	 * @param tutma   Q kaç tick basılı tutulur
	 */
	private void dene(String mod, int gecikme, int tutma, boolean kasirga) {
		s.runOnServer(Kukla::temizle);
		s.runCommand("tp @p 0 -60 0 0 0");
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), "ruzgar_kilici");
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			oyuncu(sv).setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
		});
		c.waitTicks(5);
		int a = kukla(0, 4), b = kukla(-1.8, 5.2), cc = kukla(0, 12);
		c.waitTicks(3);
		if (kasirga) {
			// Kasırga yükü: iki düz Q isabeti (A önde, 4 blok)
			for (int i = 0; i < 2; i++) {
				s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
				s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new com.kuzencraft.sampiyonlar.network.YetenekKullanPayload(0, 0, 0)));
				c.waitTicks(2);
			}
			s.runOnServer(sv -> {
				AbilityManager.sayaclariSifirla(oyuncu(sv));
				for (Kukla k : kuklalar(sv)) k.setHealth(k.getMaxHealth());
			});
			c.waitTicks(2);
		}

		c.getInput().pressKey(SampiyonlarClient.TUSLAR[2]); // E: dokun (bas-bırak)
		// T6: sınıflama sunucu saatine göre. İstemcinin tuşa bastığı tick ile sunucunun Q'yu işlediği tick arasında paket
		// 0-2 tick gecikir; eskiden istemci tick'i (qBasis) sunucuda örneklenen atılma sonuyla karşılaştırılıyordu, sınırdaki
		// basışlar rastgele sınıflanıyordu. Şimdi ikisi de sunucuda, aynı yoklamayla: Q'nun işlendiği (beklemeye girdiği)
		// oyun tick'i ve atılmanın bittiği oyun tick'i.
		int basla = -1, bitis = -1, qBasis = -1;
		long t0 = s.computeOnServer(sv -> sv.overworld().getGameTime());
		long qSunucu = -1, baslaS = -1, bitisS = -1;
		boolean havada = false;
		for (int t = 0; t < 40; t++) {
			if (t == gecikme) {
				c.getInput().holdKey(SampiyonlarClient.TUSLAR[0]);
				qBasis = t;
			}
			if (t == gecikme + tutma) c.getInput().releaseKey(SampiyonlarClient.TUSLAR[0]);
			c.waitTicks(1);
			long[] o = s.computeOnServer(sv -> new long[] {Hareket.atiliyorMu(oyuncu(sv)) ? 1 : 0,
					AbilityManager.durum(oyuncu(sv)).sayaclar[0] > 0 ? 1 : 0, sv.overworld().getGameTime() - t0,
					sv.overworld().getEntity(b) instanceof LivingEntity l && KitleKontrol.havadaMi(l) ? 1 : 0});
			boolean atiliyor = o[0] == 1;
			if (atiliyor && basla < 0) {
				basla = t;
				baslaS = o[2];
			}
			if (!atiliyor && basla >= 0 && bitis < 0) {
				bitis = t;
				bitisS = o[2];
			}
			if (o[1] == 1 && qSunucu < 0 && qBasis >= 0) qSunucu = o[2];
			havada |= o[3] == 1;
		}
		c.getInput().releaseKey(SampiyonlarClient.TUSLAR[0]);
		float ka = kayip(a), kb = kayip(b), kc = kayip(cc);
		int qSayac = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[0]);
		String sonuc = qSayac == 0 ? "Q-YOK" : kb > 0 ? "EQ" : kc > 0 ? "DUZ-Q" : "Q-BOS";
		System.out.printf("[EQ] mod=%s gecikme=%d tutma=%d kasirga=%s | atilma %d..%d, Q basis %d, birakma %d | sunucu: atilma %d..%d, Q %d | A=%.0f B=%.0f C=%.0f havada=%s -> %s%n",
				mod, gecikme, tutma, kasirga, basla, bitis, qBasis, gecikme + tutma, baslaS, bitisS, qSunucu, ka, kb, kc, havada, sonuc);

		String ad = mod + " gecikme=" + gecikme + " tutma=" + tutma + (kasirga ? " kasirga" : "");
		kontrol(ad + ": E atildi (A hasar aldi)", ka, ka > 0 && basla >= 0);
		kontrol(ad + ": Q sunucuda islendi (tick)", qSunucu, qSunucu >= 0);
		// Q atılma sürerken (ya da bittiği tick: paketler tick başında, atılma tick sonunda işlenir) sunucuya vardıysa EQ beklenir
		if (basla >= 0 && qSunucu >= 0 && (bitisS < 0 || qSunucu <= bitisS)) {
			kontrol(ad + ": EQ dairesel darbe (B hasar aldi, C almadi)", kb, kb > 0 && kc == 0);
			if (kasirga) kontrol(ad + ": EQ kasirgasi B'yi havaya kaldirdi", havada ? 1 : 0, havada);
		} else if (bitisS >= 0 && qSunucu > bitisS + 8) {
			// Pencere (atılma + 0,25 sn tampon) çoktan kapandı: düz Q
			kontrol(ad + ": gec Q duz (C hasar aldi, B almadi)", kc, kc > 0 && kb == 0);
		}
	}

	private static List<Kukla> kuklalar(MinecraftServer sv) {
		List<Kukla> l = new ArrayList<>();
		for (var e : sv.overworld().getAllEntities()) if (e instanceof Kukla k && k.isAlive()) l.add(k);
		return l;
	}
}
