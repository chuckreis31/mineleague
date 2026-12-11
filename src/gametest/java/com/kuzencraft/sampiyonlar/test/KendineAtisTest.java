package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.PeriCadisi;
import com.kuzencraft.sampiyonlar.client.AtisAyari;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * B10 (Kendine atış — Alt + yetenek tuşu):
 * <ul>
 *   <li>Peri Cadısı (W/E/R): düşmana veya dosta bakarken bile Alt+tuş ile kendine atılır.</li>
 *   <li>Kör Keşiş (W): dosta bakarken Alt+W atılmadan kendine kalkan verir.</li>
 *   <li>Ak Melek (W): yakında dost varken Alt+W yalnız kendini iyileştirir.</li>
 *   <li>Yıldız Şifacısı (W): kendine atılamayan yetenek Alt+W ile reddedilir.</li>
 *   <li>Normal atış modunda Alt+tuş nişan beklemesini atlayıp anında kendine atar.</li>
 * </ul>
 */
@Katman(Katman.HIZLI)
public class KendineAtisTest extends TestTabani {
	public KendineAtisTest() {
		bicim = "%.1f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));

			// --- 1. Peri Cadısı: düşman kuklaya bakarken Alt+E kendine kalkan + Pırıl ---
			hazirla("peri_cadisi");
			int dusmanId = kukla(0, 4.0);
			c.waitTicks(3);
			c.runOnClient(mc -> AtisAyari.get().yetenekAyarla(2, AtisAyari.Mod.NORMAL));
			altIleBas(2);
			c.waitTicks(4);
			boolean eNormalAtladi = c.computeOnClient(mc -> SampiyonlarClient.normalNisanYuva() == -1);
			double kalkan = s.computeOnServer(sv -> (double) oyuncu(sv).getAbsorptionAmount());
			float dusmanKayip = kayip(dusmanId);
			boolean pixBende = s.computeOnServer(sv -> PeriCadisi.pirilTasiyicisi(oyuncu(sv), durum(sv)) == oyuncu(sv));
			kontrol("Peri Cadisi Alt+E: normal atis atlandi", eNormalAtladi ? 1 : 0, eNormalAtladi);
			kontrol("Peri Cadisi Alt+E: kendine kalkan verdi, dusmana vurulmadi", kalkan, kalkan > 1 && dusmanKayip == 0 && pixBende);

			// Peri Cadısı Alt+W: düşmana bakarken dönüşüm değil kendine hız
			altIleBas(1);
			c.waitTicks(4);
			boolean kendindeHiz = s.computeOnServer(sv -> st(sv).bonus("hareket") > 0);
			kontrol("Peri Cadisi Alt+W: kendine hiz verdi", kendindeHiz ? 1 : 0, kendindeHiz);
			temizle();

			// Peri Cadısı Alt+R: dosta bakarken kendine büyüme
			int dostId = dostKukla(0, 4.0);
			c.waitTicks(3);
			float maxCanOnce = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
			float dostCanOnce = s.computeOnServer(sv -> kuklaVarlik(sv, dostId).getMaxHealth());
			altIleBas(3);
			c.waitTicks(4);
			float maxCanSonra = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
			float dostCanSonra = s.computeOnServer(sv -> kuklaVarlik(sv, dostId).getMaxHealth());
			kontrol("Peri Cadisi Alt+R: kendine can artisi, dosta degil", maxCanSonra - maxCanOnce,
					maxCanSonra > maxCanOnce && Math.abs(dostCanSonra - dostCanOnce) < 0.01);

			// --- 2. Kör Keşiş Alt+W: dosta bakarken atılmadan kendine kalkan ---
			hazirla("kor_kesis");
			c.waitTicks(3);
			double x0 = s.computeOnServer(sv -> oyuncu(sv).getZ());
			altIleBas(1);
			c.waitTicks(5);
			double kkKalkan = s.computeOnServer(sv -> (double) oyuncu(sv).getAbsorptionAmount());
			double dostKalkan = s.computeOnServer(sv -> (double) kuklaVarlik(sv, dostId).getAbsorptionAmount());
			double hareket = s.computeOnServer(sv -> Math.abs(oyuncu(sv).getZ() - x0));
			kontrol("Kor Kesis Alt+W: kendine kalkan, atilmadi, dosta kalkan yok", kkKalkan,
					kkKalkan > 1 && dostKalkan == 0 && hareket < 0.5);

			// --- 3. Ak Melek Alt+W: yakında dost varken yalnız kendini iyileştirir ---
			hazirla("ak_melek");
			s.runOnServer(sv -> {
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F);
				var d = kuklaVarlik(sv, dostId);
				d.setHealth(d.getMaxHealth() * 0.5F);
			});
			c.waitTicks(3);
			float kendiOnce = s.computeOnServer(sv -> oyuncu(sv).getHealth());
			float dostOnce = s.computeOnServer(sv -> kuklaVarlik(sv, dostId).getHealth());
			altIleBas(1);
			c.waitTicks(4);
			float kendiSonra = s.computeOnServer(sv -> oyuncu(sv).getHealth());
			float dostSonra = s.computeOnServer(sv -> kuklaVarlik(sv, dostId).getHealth());
			kontrol("Ak Melek Alt+W: kendi iyilesti, dost iyilesmedi", kendiSonra - kendiOnce,
					kendiSonra > kendiOnce && Math.abs(dostSonra - dostOnce) < 0.01);

			// --- 4. Yıldız Şifacısı Alt+W: kendine atılamaz, bekleme başlamaz ---
			hazirla("yildiz_sifacisi");
			c.waitTicks(3);
			altIleBas(1);
			c.waitTicks(4);
			int ysSayac = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[1]);
			kontrol("Yildiz Sifacisi Alt+W: kendine atilamadi (bekleme 0)", ysSayac, ysSayac == 0);

			temizle();
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		bitir("Kendine atis");
	}

	private void altIleBas(int slot) {
		c.getInput().holdKey(SampiyonlarClient.KENDINE_TUSU);
		c.waitTicks(1);
		c.getInput().pressKey(SampiyonlarClient.TUSLAR[slot]);
		c.waitTicks(2);
		c.getInput().releaseKey(SampiyonlarClient.KENDINE_TUSU);
		c.waitTicks(1);
	}
}
