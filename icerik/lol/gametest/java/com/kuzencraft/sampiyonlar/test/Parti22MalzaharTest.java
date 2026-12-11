package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.BoslukKahini;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * 22. parti: Hiçlik Kâhini (Malzahar). Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu
 * mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, YG 0, eşya yok, kritik yok).
 * 1 blok = 56 LoL birimi. Beklenenler:
 * <ul>
 *   <li>Q 210 büyü + 2 sn susturma; E 220 büyü 4 sn'de (16 vuruş); ölen kehanetli hedeften en yakın düşmana sıçrar.</li>
 *   <li>Q ve E birer Sürü yükü verir (en çok 2); W 1 + yük = 3 haşere çağırır, yükler sıfırlanır; haşereler kehanetli
 *       hedefe saldırır.</li>
 *   <li>R 2,5 sn bastırma, ışın 275 (10 vuruş); hedefin yerinde 5 sn alan: 0,5 sn'de bir azami canın %4 × 0,5 = 20
 *       (kukla şampiyon: 120 sınırı yok) → toplam 275 + 200.</li>
 *   <li>Pasif: hazırken gelen (minyon olmayan) hasar %90 azalır, KK işlemez; tetiklenince 0,25 sn sürer, sonra beklemeye girer.</li>
 * </ul>
 */
public class Parti22MalzaharTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		this.ekranOnEki = "parti22-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			hazirla("bosluk_kahini");
			cagriVeKehanet();
			suru();
			sicrama();
			pence();
			gecis();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti22-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("22. parti (Malzahar) testleri başarısız: " + hatalar);
	}

	private void sifirla(int slot) {
		s.runOnServer(sv -> {
			durum(sv).sayaclar[slot] = 0;
			st(sv).mana = st(sv).maxMana();
		});
	}

	/** Q: nişangahtaki kuklanın üstünde iki geçit; 0,4 sn sonra aradaki dalga 210 büyü + susturma. E: 220 / 4 sn. */
	private void cagriVeKehanet() {
		int q = kukla(0, 8);
		c.waitTicks(2);
		yetenek(0);
		c.waitTicks(3);
		float erken = kayip(q);
		kontrol("BK Q: geçitler açılmadan hasar yok", erken, erken < 0.5);
		c.waitTicks(10);
		float qK = kayip(q);
		boolean sus = s.computeOnServer(sv -> KitleKontrol.susturulduMu(kuklaVarlik(sv, q)));
		kontrol("BK Q: 210 büyü", qK, Math.abs(qK - 210) < 1.5);
		kontrol("BK Q: susturma", sus, sus);
		int y1 = s.computeOnServer(sv -> BoslukKahini.yuk(durum(sv)));
		kontrol("BK Q: 1 Sürü yükü", y1, y1 == 1);
		f5Ekran("q");
		temizle();

		int e = kukla(0, 6);
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(40);
		float yarim = kayip(e);
		kontrol("BK E: 2 sn'de yaklaşık yarısı (110)", yarim, Math.abs(yarim - 110) < 15);
		f5Ekran("e");
		c.waitTicks(50);
		float eK = kayip(e);
		boolean bitti = !s.computeOnServer(sv -> BoslukKahini.lanetli(durum(sv), kuklaVarlik(sv, e)));
		kontrol("BK E: 4 sn'de 220 büyü", eK, Math.abs(eK - 220) < 1.5);
		kontrol("BK E: süre bitince kehanet kalkar", bitti, bitti);
		int y2 = s.computeOnServer(sv -> BoslukKahini.yuk(durum(sv)));
		kontrol("BK E: 2 Sürü yükü", y2, y2 == 2);
		temizle();
	}

	/** W: 1 + 2 yük = 3 haşere (0,5 sn arayla), yük sıfırlanır; kehanetli kuklaya saldırırlar. */
	private void suru() {
		int k = kukla(0, 4);
		c.waitTicks(2);
		sifirla(2);
		yetenek(2); // kehanet (yük sınırda kalır)
		c.waitTicks(2);
		yetenek(1);
		c.waitTicks(2);
		int y0 = s.computeOnServer(sv -> BoslukKahini.yuk(durum(sv)));
		kontrol("BK W: yükler harcandı", y0, y0 == 0);
		c.waitTicks(24);
		int n = s.computeOnServer(sv -> BoslukKahini.haseler(durum(sv)).size());
		kontrol("BK W: 3 haşere", n, n == 3);
		f5Ekran("w");
		c.waitTicks(40);
		// 70 tick'te kehanet 14 vuruş = 192,5; haşereler üstüne ekler
		float kK = kayip(k);
		kontrol("BK W: haşereler kehanetli hedefe vurur (> 230)", kK, kK > 230);
		s.runOnServer(sv -> BoslukKahini.haseler(durum(sv)).forEach(y -> y.bitir()));
		temizle();
	}

	/** Kehanetli hedef ölünce yakındaki düşmana sıçrar. */
	private void sicrama() {
		int a = kukla(0, 5);
		int b = kukla(3, 7);
		c.waitTicks(2);
		s.runOnServer(sv -> kuklaVarlik(sv, a).setHealth(5));
		sifirla(2);
		yetenek(2);
		c.waitTicks(12);
		boolean oldu = s.computeOnServer(sv -> kuklaVarlik(sv, a) == null || !kuklaVarlik(sv, a).isAlive());
		boolean sicradi = s.computeOnServer(sv -> kuklaVarlik(sv, b) != null && BoslukKahini.lanetli(durum(sv), kuklaVarlik(sv, b)));
		kontrol("BK E: hedef öldü", oldu, oldu);
		kontrol("BK E: kehanet yakındaki düşmana sıçradı", sicradi, sicradi);
		temizle();
	}

	/** R: bastırma + 10 vuruşta 275; hedefin yerinde 5 sn alan (10 × 20). */
	private void pence() {
		int k = kukla(0, 6);
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(5);
		boolean bas = s.computeOnServer(sv -> KitleKontrol.bastirildiMi(kuklaVarlik(sv, k)));
		boolean hedef = s.computeOnServer(sv -> BoslukKahini.pencedeki(durum(sv)) == kuklaVarlik(sv, k));
		kontrol("BK R: bastırma", bas, bas);
		kontrol("BK R: pençedeki hedef kukla", hedef, hedef);
		c.waitTicks(15);
		f5Ekran("r");
		c.waitTicks(40);
		boolean serbest = !s.computeOnServer(sv -> KitleKontrol.bastirildiMi(kuklaVarlik(sv, k)));
		kontrol("BK R: 2,5 sn sonra bastırma biter", serbest, serbest);
		c.waitTicks(55);
		float rK = kayip(k);
		kontrol("BK R: ışın 275 + alan 200 = 475", rK, Math.abs(rK - 475) < 25);
		temizle();
	}

	/** Pasif: hazırken KK işlemez, hasar %90 azalır (gerçek hasar azalmaz: proje kuralı); sonra beklemeye girer ve hasar tam gelir. */
	private void gecis() {
		hazirla("bosluk_kahini");
		s.runOnServer(sv -> BoslukKahini.gecisSifirla(durum(sv)));
		c.waitTicks(3);
		boolean hazir = s.computeOnServer(sv -> BoslukKahini.gecisHazir(durum(sv)));
		kontrol("BK pasif: hazır", hazir, hazir);
		f5Ekran("pasif");
		s.runOnServer(sv -> KitleKontrol.sersemlet(oyuncu(sv), 20));
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(oyuncu(sv)));
		kontrol("BK pasif: sersemletme işlemez", sersem, !sersem);
		c.waitTicks(10);
		boolean bekleme = !s.computeOnServer(sv -> BoslukKahini.gecisHazir(durum(sv)));
		kontrol("BK pasif: tetiklendikten 0,25 sn sonra beklemede", bekleme, bekleme);

		s.runOnServer(sv -> BoslukKahini.gecisSifirla(durum(sv)));
		c.waitTicks(3);
		int k = kukla(0, 3);
		c.waitTicks(2);
		float az = s.computeOnServer(sv -> Hasar.birimden((Kukla) kuklaVarlik(sv, k), oyuncu(sv), 100, Hasar.Tur.BUYU));
		c.waitTicks(10);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
		float tam = s.computeOnServer(sv -> Hasar.birimden((Kukla) kuklaVarlik(sv, k), oyuncu(sv), 100, Hasar.Tur.BUYU));
		double oran = tam > 0 ? az / tam : -1;
		kontrol("BK pasif: hazırken hasar %90 azalır (oran 0,1)", oran, Math.abs(oran - 0.1) < 0.02);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
		temizle();
	}
}
