package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yoldas;
import com.kuzencraft.sampiyonlar.champion.champions.KorKiz;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Kor Kız (Annie) R, Tibbers'ın saniye başına hasarı (10.12.2026 "ayı çok güçlü" bildirimi; rapor
 * {@code docs/arge/tibbers_denetimi.md}). Seviye 18, R 3. derece, YG 0, bonus can 0, hedef 0 dirençli kukla.
 * LoL 16.24: iniş 400; aura 0,25 sn'de 5 (sn'de 20); pençe 70, normal saldırı hızı 0,625; çağrılınca 3 sn öfke ve
 * sonraki 5 vuruş 1,736 → 0,739 sönen saldırı hızı; can 4000; hareket hızı 400, öfkede +%100 (sönerek).
 * <ul>
 *   <li>Öfke penceresi (iniş sonrası 4 sn): aura 16 × 5 = 80 + 4-6 pençe × 70.</li>
 *   <li>Düz pencere (öfke bitince 5 sn): aura 20 × 5 = 100 + 3-4 pençe × 70 = 310-380 → sn'de 62-76.</li>
 *   <li>10 sn'lik intikam öfkesinde hareket hızı en çok 2 kat (eski hata: 60 tick'e bölünüp ~4,3 kat).</li>
 * </ul>
 */
@Katman(Katman.ORTA)
public class TibbersHasarTest extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		this.ekranOnEki = "tibbers-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));

			olc();

			s.runOnServer(Kukla::temizle);
			s.runCommand("kill @e[type=sampiyonlar:yoldas]");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Tibbers hasar testleri başarısız: " + hatalar);
	}

	private void canDoldur(int id) {
		s.runOnServer(sv -> {
			if (sv.overworld().getEntity(id) instanceof Kukla k) k.setHealth(k.getMaxHealth());
		});
	}

	private void olc() {
		hazirla("kor_kiz");
		int k = kukla(0, 8);
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(7);
		float inis = kayip(k);
		kontrol("Tibbers inis 400 (+ ilk aura/pence)", inis, inis >= 399 && inis < 490);
		double[] ayi = s.computeOnServer(sv -> {
			Yoldas y = KorKiz.ayi(durum(sv));
			return y == null ? new double[] {-1, 0, 0} : new double[] {y.getMaxHealth(), y.ofkeli() ? 1 : 0, y.lolHareketHizi()};
		});
		kontrol("Tibbers can 4000 (seviye 18, YG 0, bonus can 0)", ayi[0], Math.abs(ayi[0] - 4000) < 1);
		kontrol("Tibbers cagrilinca ofkeli (sersemletme olmadan da)", ayi[1], ayi[1] == 1);
		kontrol("Tibbers ofke hareket hizi <= 800", ayi[2], ayi[2] <= 801);

		// Öfke penceresi: 4 sn
		canDoldur(k);
		c.waitTicks(80);
		float ofke = kayip(k);
		kontrol("Tibbers ofke 4 sn: 80 aura + 4-6 pence x 70 (360-500)", ofke, ofke >= 355 && ofke <= 505);

		// Öfkeli vuruşlar bitsin; düz pencere 5 sn
		c.waitTicks(40);
		canDoldur(k);
		c.waitTicks(100);
		float duz = kayip(k);
		kontrol("Tibbers duz 5 sn: 100 aura + 3-4 pence x 70 (310-380), sn'de " + String.format(java.util.Locale.ROOT, "%.1f", duz / 5), duz,
				duz >= 305 && duz <= 385);
		f5Ekran("duz");

		// İntikam öfkesi (10 sn): hareket hızı süreye göre söner, en çok 2 kat
		double intikam = s.computeOnServer(sv -> {
			Yoldas y = KorKiz.ayi(durum(sv));
			if (y == null) return -1.0;
			y.ofkelen(200, 1.0, new double[] {1.736, 1.536, 1.307, 1.043, 0.739}, 5);
			return y.lolHareketHizi();
		});
		kontrol("Tibbers intikam ofkesi hareket hizi <= 800 (eski: ~1733)", intikam, intikam > 0 && intikam <= 801);
		temizle();
		s.runCommand("kill @e[type=sampiyonlar:yoldas]");
	}
}
