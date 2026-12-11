package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.VurusEngeli;
import com.kuzencraft.sampiyonlar.champion.YerlesikBirim;
import com.kuzencraft.sampiyonlar.champion.champions.DikenBahcivan;
import com.kuzencraft.sampiyonlar.champion.champions.DisliProfesor;
import com.kuzencraft.sampiyonlar.champion.champions.FenerUstasi;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * 19. parti: Diken Bahçıvan (Zyra), Dişli Profesör (Heimerdinger), Fener Ustası (Jax) ve ortak {@link YerlesikBirim} (bitki,
 * taret). Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te
 * güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok, 0 YG, 0 bonus SG, kritik yok). 1 blok = 56 LoL birimi.
 * Yere nişanlı yetenekler için bakış 15° aşağı (göz 1,62 blokta: nişan ~6 blok önde).
 * <ul>
 *   <li>Bitki: 82,06 büyü (seviye 18), 8 vuruş canı; Diken Patlaması 220, Sarmaşık 200 + 2 sn kök, Çalılık 400.</li>
 *   <li>Taret: 23 büyü vuruş, ışın 120; roket ilk 150, sonrakiler 30; bomba 220 + ortada sersemletme.</li>
 *   <li>Fener Ustası SG 68 + 4,25×17 = 140,25; Sıçrayış 225; Parlayan Fener +190; 3. vuruş +185; Karşı Duruş 5 kaçınmayla
 *       (160 + %8 × 1000) = 400; Usta Fenerci 250 ve +75 zırh / +45 BD.</li>
 * </ul>
 */
public class Parti19Test extends TestTabani {
	private static final double FU_SG = 68 + 4.25 * 17;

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
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0);

			dikenBahcivan();
			disliProfesor();
			fenerUstasi();

			s.runOnServer(sv -> {
				YerlesikBirim.hepsiniTemizle();
				Kukla.temizle(sv);
				EsyaPasifleri.kritikZar = Math::random;
				Takimlar.katil(oyuncu(sv), null);
			});
		}
		if (!hatalar.isEmpty()) throw new AssertionError("19. parti testleri başarısız: " + hatalar);
	}

	private void sifirla(String sampiyon, float egim) {
		s.runOnServer(sv -> YerlesikBirim.hepsiniTemizle());
		temizle();
		hazirla(sampiyon);
		s.runCommand("tp @p 0.5 -60 0.5 0 " + egim);
		c.waitTicks(2);
	}

	private void bahceyiDurdur() {
		s.runOnServer(sv -> DikenBahcivan.bahceyiErtele(durum(sv), Long.MAX_VALUE / 2));
	}

	private void tohum(double dx, double dz) {
		s.runOnServer(sv -> DikenBahcivan.testTohumu(oyuncu(sv), durum(sv), oyuncu(sv).position().add(dx, 0, dz)));
	}

	private int birimSayisi(String tur) {
		return s.computeOnServer(sv -> YerlesikBirim.sahibinTuru(oyuncu(sv), tur).size());
	}

	private void sifirlaBekleme() {
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
	}

	// --- Diken Bahçıvan ---------------------------------------------------------------------------------------------------

	private void dikenBahcivan() {
		// Q tohumsuz: 220
		sifirla("diken_bahcivan", 15);
		bahceyiDurdur();
		int q = kukla(0, 6);
		yetenek(0);
		c.waitTicks(20);
		float qK = kayip(q);
		kontrol("DB Q: Diken Patlaması 220", qK, Math.abs(qK - 220) < 1);

		// Q tohumla: tohum Diken Tükürücü olur; bitki kuklayı 82,06 ile vurur; 8 vuruş canı
		sifirla("diken_bahcivan", 15);
		bahceyiDurdur();
		int q2 = kukla(0, 6);
		tohum(1.5, 5.8);
		yetenek(0);
		c.waitTicks(16);
		int bitki = birimSayisi(DikenBahcivan.TUKURUCU);
		int tohum = s.computeOnServer(sv -> DikenBahcivan.tohumSayisi(durum(sv)));
		kontrol("DB pasif: Q'nun değdiği tohum Diken Tükürücü oldu (tohum kalmadı)", bitki * 10 + tohum, bitki == 1 && tohum == 0);
		c.waitTicks(30);
		float q2K = kayip(q2);
		double bitkiH = (q2K - 220) / 82.06;
		kontrol("DB bitki: vuruşları 82,06 (" + String.format("%.2f", bitkiH) + " vuruş)", q2K,
				bitkiH >= 0.98 && Math.abs(bitkiH - Math.round(bitkiH)) < 0.03);
		f5Ekran("bitki");
		float[] can = s.computeOnServer(sv -> {
			YerlesikBirim b = YerlesikBirim.sahibinTuru(oyuncu(sv), DikenBahcivan.TUKURUCU).getFirst();
			float bas = b.getHealth();
			FakePlayer rakip = FakePlayer.get(sv.overworld());
			Hasar.yetenek(rakip, b, 500, Hasar.Tur.BUYU);
			float yetenekSonra = b.getHealth();
			Hasar.procHasar(rakip, b, 500, Hasar.Tur.BUYU);
			return new float[] {bas, yetenekSonra, b.getHealth()};
		});
		kontrol("DB bitki: 8 vuruş canı, yetenek 3 götürür, ek etki 0", can[0] + "/" + can[1] + "/" + can[2],
				can[0] == 8 && can[1] == 5 && can[2] == 5);

		// E: sarmaşık 200 + 2 sn kök; yoldaki tohum Kırbaç Sarmaşığı olur ve yavaşlatır
		sifirla("diken_bahcivan", 0);
		bahceyiDurdur();
		int e = kukla(0, 8);
		tohum(0, 5);
		yetenek(2);
		c.waitTicks(16);
		float eK = kayip(e);
		boolean kok = s.computeOnServer(sv -> KitleKontrol.kokluMu(kuklaVarlik(sv, e)));
		int sarmasik = birimSayisi(DikenBahcivan.SARMASIK);
		kontrol("DB E: 200 + kök", eK, eK >= 199 && kok);
		kontrol("DB E: yoldaki tohum Kırbaç Sarmaşığı oldu", sarmasik, sarmasik == 1);
		c.waitTicks(10);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, e)));
		kontrol("DB sarmaşık: vuruşu %30 yavaşlatır", yavas, yavas >= 0.29);

		// W: şarj 2 → 1, tohum +1
		int[] w = s.computeOnServer(sv -> new int[] {DikenBahcivan.sarj(durum(sv)), DikenBahcivan.tohumSayisi(durum(sv))});
		yetenek(1);
		c.waitTicks(2);
		int[] w2 = s.computeOnServer(sv -> new int[] {DikenBahcivan.sarj(durum(sv)), DikenBahcivan.tohumSayisi(durum(sv))});
		kontrol("DB W: şarj 1 azaldı, tohum kondu", w[0] + ">" + w2[0] + " tohum " + w[1] + ">" + w2[1], w2[0] == w[0] - 1 && w2[1] == w[1] + 1);

		// R: 400, 2 sn sonra havaya kaldırma; alandaki bitki öfkelenir (en çok can 12)
		sifirla("diken_bahcivan", 15);
		bahceyiDurdur();
		int r = kukla(0, 6);
		tohum(1.5, 5.8);
		yetenek(0);
		c.waitTicks(16);
		sifirlaBekleme();
		float rOnce = kayip(r);
		yetenek(3);
		c.waitTicks(8);
		float rK = kayip(r) - rOnce;
		double[] ofke = s.computeOnServer(sv -> {
			List<YerlesikBirim> l = YerlesikBirim.sahibinTuru(oyuncu(sv), DikenBahcivan.TUKURUCU);
			return l.isEmpty() ? new double[] {0, 0} : new double[] {DikenBahcivan.ofkeli(l.getFirst()) ? 1 : 0, l.getFirst().getMaxHealth()};
		});
		kontrol("DB R: Boğan Çalılık 400 (+ bitki vuruşu)", rK, rK >= 399 && rK < 400 + 3 * 82.06);
		kontrol("DB R: alandaki bitki öfkeli, en çok can 12", ofke[1], ofke[0] == 1 && Math.abs(ofke[1] - 12) < 0.01);
		c.waitTicks(42); // gecikme 5 + kaldırma 40 tick
		boolean havada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, r)));
		kontrol("DB R: 2 sn sonra havaya kaldırma", havada ? 1 : 0, havada);

		// Pasif: bahçe zamanı gelince seviye 18'de iki tohum
		sifirla("diken_bahcivan", 0);
		int once = s.computeOnServer(sv -> DikenBahcivan.tohumSayisi(durum(sv)));
		s.runOnServer(sv -> DikenBahcivan.bahceyiErtele(durum(sv), sv.overworld().getGameTime()));
		c.waitTicks(3);
		int sonra = s.computeOnServer(sv -> DikenBahcivan.tohumSayisi(durum(sv)));
		kontrol("DB pasif: Diken Bahçesi iki tohum düşürdü (seviye 18)", sonra - once, sonra - once == 2);
	}

	// --- Dişli Profesör ---------------------------------------------------------------------------------------------------

	private void disliProfesor() {
		// Q: taret kurulur, kuklayı 23 ile vurur; ışın dolunca 120
		sifirla("disli_profesor", 15);
		int k = kukla(0, 9);
		yetenek(0);
		c.waitTicks(25);
		int taret = birimSayisi(DisliProfesor.TARET);
		float tK = kayip(k);
		double vurus = tK / 23.0;
		kontrol("DP Q: taret kuruldu", taret, taret == 1);
		kontrol("DP taret: vuruşları 23 (" + String.format("%.2f", vurus) + " vuruş)", tK, vurus >= 0.98 && Math.abs(vurus - Math.round(vurus)) < 0.03);
		double[] st = s.computeOnServer(sv -> {
			YerlesikBirim b = DisliProfesor.taretler(oyuncu(sv)).getFirst();
			return new double[] {b.getMaxHealth(), b.zirh(), b.buyuDirenci()};
		});
		kontrol("DP taret: seviye 18 can 700, zırh 110, BD 86", st[0] + "/" + st[1] + "/" + st[2],
				Math.abs(st[0] - 700) < 0.5 && Math.abs(st[1] - 110) < 0.01 && Math.abs(st[2] - 86) < 0.01);
		f5Ekran("taret");
		float onceIsin = kayip(k);
		s.runOnServer(sv -> DisliProfesor.isinYukuAyarla(DisliProfesor.taretler(oyuncu(sv)).getFirst(), 1));
		c.waitTicks(14);
		float isin = kayip(k) - onceIsin;
		double kalanYuk = s.computeOnServer(sv -> DisliProfesor.isinYuku(DisliProfesor.taretler(oyuncu(sv)).getFirst()));
		kontrol("DP taret ışını: 120 (+ vuruşlar), yük sıfırlandı", isin, isin >= 119 && kalanYuk < 0.05);

		// Kit: 3 taret, kit biter, 4. kurulamaz
		for (int i = 0; i < 3; i++) {
			sifirlaBekleme();
			yetenek(0);
			c.waitTicks(2);
		}
		int[] kit = s.computeOnServer(sv -> new int[] {DisliProfesor.kit(durum(sv)), DisliProfesor.taretler(oyuncu(sv)).size()});
		kontrol("DP Q: üç kit harcandı, en çok 3 taret (en eskisi söküldü)", kit[0] + " kit, " + kit[1] + " taret", kit[0] == 0 && kit[1] == 3);

		// Pasif: kendi taretinin yanında +%20 hareket hızı
		s.runOnServer(sv -> {
			var b = DisliProfesor.taretler(oyuncu(sv)).getLast();
			oyuncu(sv).teleportTo(b.getX() + 1, b.getY(), b.getZ());
		});
		c.waitTicks(8);
		double hiz = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		kontrol("DP pasif: taretin yanında +%20 hareket", hiz, Math.abs(hiz - 0.2) < 0.001);

		// W: ilk roket 150, aynı hedefe sonrakiler 30
		sifirla("disli_profesor", 0);
		int w = kukla(0, 8);
		yetenek(1);
		c.waitTicks(20);
		float wK = kayip(w);
		double sonraki = (wK - 150) / 30.0;
		kontrol("DP W: 150 + n × 30 (" + String.format("%.2f", sonraki) + ")", wK, wK >= 149 && wK <= 271 && Math.abs(sonraki - Math.round(sonraki)) < 0.05);

		// E: 220 + ortada sersemletme
		sifirla("disli_profesor", 15);
		int e = kukla(0, 6);
		yetenek(2);
		c.waitTicks(14);
		float eK = kayip(e);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, e)));
		kontrol("DP E: 220 ve sersemletme", eK, Math.abs(eK - 220) < 1 && sersem);

		// R: açınca güçlü, sonraki Q üstün taret; Büyük Güncelleme'nin beklemesi başlar, Q manası iade
		sifirla("disli_profesor", 15);
		double mana0 = s.computeOnServer(sv -> st(sv).mana);
		yetenek(3);
		c.waitTicks(2);
		boolean guclu = s.computeOnServer(sv -> DisliProfesor.guclu(durum(sv)));
		double mana1 = s.computeOnServer(sv -> st(sv).mana);
		yetenek(0);
		c.waitTicks(3);
		int ustun = birimSayisi(DisliProfesor.USTUN);
		int[] r = s.computeOnServer(sv -> new int[] {DisliProfesor.guclu(durum(sv)) ? 1 : 0, durum(sv).sayaclar[3]});
		double mana2 = s.computeOnServer(sv -> st(sv).mana);
		// iki okuma arasında mana yenilenir (yükte daha çok tick geçer): fark yalnız 100'ün altına kayabilir
		kontrol("DP R: açıldı, 100 mana", mana0 - mana1, guclu && mana0 - mana1 > 94 && mana0 - mana1 < 100.5);
		kontrol("DP R: güçlü Q üstün taret kurdu, R beklemede (70 sn)", ustun + " / " + r[1], ustun == 1 && r[0] == 0 && r[1] > 60 * 20);
		kontrol("DP R: güçlü yetenek mana harcamaz (yalnız yenilenme)", mana1 - mana2, mana2 >= mana1 - 0.5);
		f5Ekran("ustun-taret");
	}

	// --- Fener Ustası -----------------------------------------------------------------------------------------------------

	private void fenerUstasi() {
		// Q: sıçrayıp 225
		sifirla("fener_ustasi", 0);
		int q = kukla(0, 6);
		yetenek(0);
		c.waitTicks(15);
		float qK = kayip(q);
		double mesafe = s.computeOnServer(sv -> oyuncu(sv).distanceTo(kuklaVarlik(sv, q)));
		kontrol("FU Q: 225 fiziksel, hedefin yanında", qK, Math.abs(qK - 225) < 1 && mesafe < 3);

		// W + üç vuruş: 140,25 + 190 / 140,25 / 140,25 + 185 (her 3. vuruş); pasif 3 yük
		sifirla("fener_ustasi", 0);
		int a = kukla(0, 1.8);
		yetenek(1);
		c.waitTicks(2);
		saldir(a);
		c.waitTicks(6);
		float a1 = kayip(a);
		saldir(a);
		c.waitTicks(6);
		float a2 = kayip(a) - a1;
		saldir(a);
		c.waitTicks(6);
		float a3 = kayip(a) - a1 - a2;
		int yuk = s.computeOnServer(sv -> FenerUstasi.yuk(durum(sv)));
		kontrol("FU W: vuruş 140,25 + 190", a1, Math.abs(a1 - (FU_SG + 190)) < 1);
		kontrol("FU: 2. vuruş düz 140,25", a2, Math.abs(a2 - FU_SG) < 1);
		kontrol("FU R pasifi: 3. vuruş +185", a3, Math.abs(a3 - (FU_SG + 185)) < 1);
		kontrol("FU pasif: 3 yük", yuk, yuk == 3);

		// E: 5 kaçınma → iki kat: 320 + %8 × 1000 = 400 ve sersemletme; kaçınırken %25 azaltma
		sifirla("fener_ustasi", 0);
		int e = kukla(0, 1.8);
		yetenek(2);
		c.waitTicks(2);
		double[] ek = s.computeOnServer(sv -> {
			int engel = 0;
			for (int i = 0; i < 5; i++) if (VurusEngeli.engellendi(kuklaVarlik(sv, e), oyuncu(sv))) engel++;
			return new double[] {engel, FenerUstasi.kacinilan(durum(sv)), st(sv).bonus("hasarAzaltma")};
		});
		kontrol("FU E: kule dışı vuruşlardan kaçınır (5/5), %25 azaltma", ek[0] + "/" + ek[1] + "/" + ek[2],
				ek[0] == 5 && ek[1] == 5 && Math.abs(ek[2] - 0.25) < 0.001);
		c.waitTicks(20);
		yetenek(2); // 1 sn sonra tekrar basış
		c.waitTicks(3);
		float eK = kayip(e);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, e)));
		boolean bitti = !s.computeOnServer(sv -> FenerUstasi.kacinmada(durum(sv)));
		kontrol("FU E: 5 kaçınmayla 400 + sersemletme", eK, Math.abs(eK - 400) < 1 && sersem && bitti);

		// R: 0,25 sn sonra 250, +75 zırh / +45 BD, %10 boy
		sifirla("fener_ustasi", 0);
		int r = kukla(0, 1.8);
		double[] once = s.computeOnServer(sv -> new double[] {st(sv).bonus("zirh"), st(sv).bonus("buyuDirenci")});
		yetenek(3);
		c.waitTicks(8);
		float rK = kayip(r);
		double[] sonra = s.computeOnServer(sv -> new double[] {st(sv).bonus("zirh"), st(sv).bonus("buyuDirenci"),
				oyuncu(sv).getAttributeValue(Attributes.SCALE)});
		kontrol("FU R: 250 büyü", rK, Math.abs(rK - 250) < 1);
		kontrol("FU R: +75 zırh, +45 BD, %10 boy", (sonra[0] - once[0]) + "/" + (sonra[1] - once[1]) + "/" + sonra[2],
				Math.abs(sonra[0] - once[0] - 75) < 0.01 && Math.abs(sonra[1] - once[1] - 45) < 0.01 && Math.abs(sonra[2] - 1.1) < 0.01);
		f5Ekran("fener");
	}
}
