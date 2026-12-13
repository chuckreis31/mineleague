package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Bag;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yutma;
import com.kuzencraft.sampiyonlar.champion.champions.MantraBilgesi;
import com.kuzencraft.sampiyonlar.champion.champions.RuzgarPerisi;
import com.kuzencraft.sampiyonlar.champion.champions.YeminliMizrak;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.player.Input;

/**
 * 18. parti: Rüzgar Perisi (Janna), Mantra Bilgesi (Karma), Yeminli Mızrak (Kalista) ve ortak parça {@link Bag} (şampiyonlar
 * üzerinden; Bag'ın kendi ölçümü KutuphaneTest'te). Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon
 * sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, YG 0, eşya
 * yok, kritik yok). 1 blok = 56 LoL birimi.
 * <ul>
 *   <li>Rüzgar Perisi SG 47 + 2,5×17 = 89,5; W pasifi +%10 hareket hızı → 325 × 1,1 = 357,5 (bonus 32,5).</li>
 *   <li>Mantra Bilgesi: ulti 4. derecede (seviye 18).</li>
 *   <li>Yeminli Mızrak SG 57 + 4,75×17 = 137,75.</li>
 * </ul>
 */
public class Parti18Test extends TestTabani {
	private static final double RP_SG = 89.5, RP_BONUS_HIZ = 32.5, YM_SG = 137.75;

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
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			ruzgarPerisi();
			mantraBilgesi();
			yeminliMizrak();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti18-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("18. parti testleri başarısız: " + hatalar);
	}

	// --- Rüzgar Perisi -----------------------------------------------------------------------------------------------------

	private void ruzgarPerisi() {
		hazirla("ruzgar_perisi");
		c.waitTicks(2);
		double hiz = s.computeOnServer(sv -> st(sv).hareketHizi());
		kontrol("RP W pasif: hareket hızı 325 × 1,1", hiz, Math.abs(hiz - 357.5) < 0.01);

		// Pasif: normal vuruş + bonus hareket hızının %30'u büyü
		int a = kukla(0, 5);
		saldir(a);
		c.waitTicks(12);
		float aK = kayip(a);
		kontrol("RP pasif: vuruş 89,5 + 9,75", aK, Math.abs(aK - (RP_SG + 0.3 * RP_BONUS_HIZ)) < 1);
		temizle();

		// W: 175 + %30 bonus hız = 184,75 büyü, %36 yavaşlatma; E beklemesinin %20'si (240 × 0,2 = 48 tick) iner
		hazirla("ruzgar_perisi");
		int w = kukla(0, 6);
		s.runOnServer(sv -> durum(sv).sayaclar[2] = 200);
		yetenek(1);
		c.waitTicks(15);
		float wK = kayip(w);
		double yv = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w)));
		int eSayac = s.computeOnServer(sv -> durum(sv).sayaclar[2]);
		kontrol("RP W: 184,75 büyü", wK, Math.abs(wK - (175 + 0.3 * RP_BONUS_HIZ)) < 1);
		kontrol("RP W: %36 yavaşlatma", yv, Math.abs(yv - 0.36) < 0.01);
		kontrol("RP E iadesi: 200 - 15 - 48 tick", eSayac, eSayac <= 200 - 15 - 45 && eSayac >= 200 - 15 - 52);
		temizle();

		// Q: 2 sn dolmuş hortum = 195 + 2 × 30 = 255 büyü + havaya kaldırma
		hazirla("ruzgar_perisi");
		int q = kukla(0, 8);
		yetenek(0);
		c.waitTicks(3);
		boolean doluyor = s.computeOnServer(sv -> RuzgarPerisi.hortumDoluyor(durum(sv)));
		s.runOnServer(sv -> RuzgarPerisi.dolumaSar(oyuncu(sv), durum(sv), 2.0));
		yetenek(0);
		c.waitTicks(9);
		f5Ekran("rp-q-hortum");
		boolean havada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, q)));
		c.waitTicks(25);
		float qK = kayip(q);
		kontrol("RP Q: ilk basış hortumu kurar (dolum)", doluyor ? 1 : 0, doluyor);
		kontrol("RP Q: 2 sn dolum 255 büyü", qK, Math.abs(qK - 255) < 1.5);
		kontrol("RP Q: havaya kaldırdı", havada ? 1 : 0, havada);
		temizle();
		// Kendiliğinden bırakma: 3 sn dolunca 285
		hazirla("ruzgar_perisi");
		int q2 = kukla(0, 8);
		yetenek(0);
		c.waitTicks(80);
		float q2K = kayip(q2);
		kontrol("RP Q: 3 sn dolunca kendiliğinden gider, 285", q2K, Math.abs(q2K - 285) < 1.5);
		temizle();

		// E: kendine kalkan + 30 SG; süre bitince SG geri
		hazirla("ruzgar_perisi");
		yetenek(2);
		c.waitTicks(3);
		double[] e1 = s.computeOnServer(sv -> new double[] {st(sv).ad(), oyuncu(sv).getAbsorptionAmount()});
		f5Ekran("rp-e-kalkan");
		c.waitTicks(85);
		double e2 = s.computeOnServer(sv -> st(sv).ad());
		kontrol("RP E: kalkan ve +30 SG", e1[0] + " kalkan=" + e1[1], Math.abs(e1[0] - (RP_SG + 30)) < 0.01 && e1[1] > 0);
		kontrol("RP E: 4 sn sonra SG eski", e2, Math.abs(e2 - RP_SG) < 0.01);

		// R: yakındaki düşman itilir, kanal boyunca 12 × 50 = 600 iyileştirme
		hazirla("ruzgar_perisi");
		int r = kukla(0, 3);
		double[] can0 = s.computeOnServer(sv -> {
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F);
			return new double[] {Hasar.lolCan(oyuncu(sv), oyuncu(sv).getHealth())};
		});
		yetenek(3);
		c.waitTicks(12);
		f5Ekran("rp-r-kasirga");
		double itildi = s.computeOnServer(sv -> kuklaVarlik(sv, r).distanceTo(oyuncu(sv)));
		c.waitTicks(55);
		double can1 = s.computeOnServer(sv -> Hasar.lolCan(oyuncu(sv), oyuncu(sv).getHealth()));
		boolean kanal = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
		kontrol("RP R: 3 bloktaki düşman 9+ blok itildi", itildi, itildi > 9);
		kontrol("RP R: kanalda ~600 iyileştirme (+can yenilenmesi)", can1 - can0[0], can1 - can0[0] > 580 && can1 - can0[0] < 640 && !kanal);
		temizle();
	}

	// --- Mantra Bilgesi ----------------------------------------------------------------------------------------------------

	private void mantraBilgesi() {
		// Q: ilk düşmanda 280 yarıçap patlama: iki kuklaya 260 büyü, %40 yavaşlatma
		hazirla("mantra_bilgesi");
		int q1 = kukla(0, 6), q2 = kukla(2.5, 7);
		yetenek(0);
		c.waitTicks(15);
		float k1 = kayip(q1), k2 = kayip(q2);
		double yv = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, q2)));
		kontrol("MB Q: ilk hedef 260", k1, Math.abs(k1 - 260) < 1);
		kontrol("MB Q: patlamadaki ikinci 260 + %40 yavaş", k2 + " yavas=" + yv, Math.abs(k2 - 260) < 1 && Math.abs(yv - 0.4) < 0.01);
		temizle();

		// R + Q: 260 + 220 = 480, alan 1,5 sn sonra +310 = 790; iki şampiyon isabeti ultiyi 8 sn kısaltır
		hazirla("mantra_bilgesi");
		int g = kukla(0, 6);
		yetenek(3);
		c.waitTicks(2);
		boolean soz = s.computeOnServer(sv -> MantraBilgesi.sozAcik(durum(sv)));
		// Sayaç ile sunucu saati aynı anda okunur: geçen süre istemci beklemesinden değil sunucu tick'inden hesaplanır
		// (paralel yükte 45 tick'lik bekleme 49 sunucu tick'i sürüp ölçümü düşürüyordu: 209)
		long[] r0 = s.computeOnServer(sv -> new long[] {durum(sv).sayaclar[3], sv.overworld().getGameTime()});
		int rSayac0 = (int) r0[0];
		yetenek(0);
		c.waitTicks(15);
		float gIlk = kayip(g);
		f5Ekran("mb-q-alan");
		c.waitTicks(30);
		float gSon = kayip(g);
		long[] r1 = s.computeOnServer(sv -> new long[] {durum(sv).sayaclar[3], sv.overworld().getGameTime()});
		long kisalma = (r0[0] - r1[0]) - (r1[1] - r0[1]);
		kontrol("MB R: söz açık, bekleme 34 sn", soz + " " + rSayac0, soz && rSayac0 >= 34 * 20 - 3);
		kontrol("MB güçlü Q: ilk isabet 480", gIlk, Math.abs(gIlk - 480) < 1);
		kontrol("MB güçlü Q: alan patlaması +310 = 790", gSon, Math.abs(gSon - 790) < 1.5);
		kontrol("MB pasif: iki isabet ultiyi 160 tick kısaltır", kisalma + " (gecen " + (r1[1] - r0[1]) + " tick)", Math.abs(kisalma - 160) <= 2);
		temizle();

		// W: 140 + bağ 2 sn tutunca 140 + 2 sn kök
		hazirla("mantra_bilgesi");
		int w = kukla(0, 5);
		yetenek(1);
		c.waitTicks(10);
		float wIlk = kayip(w);
		boolean bagVar = s.computeOnServer(sv -> MantraBilgesi.bag(durum(sv)) != null && MantraBilgesi.bag(durum(sv)).aktif());
		f5Ekran("mb-w-bag");
		c.waitTicks(38);
		float wSon = kayip(w);
		boolean kok = s.computeOnServer(sv -> KitleKontrol.kokluMu(kuklaVarlik(sv, w)));
		kontrol("MB W: ilk 140, bağ kuruldu", wIlk + " bag=" + bagVar, Math.abs(wIlk - 140) < 1 && bagVar);
		kontrol("MB W: bağ tuttu: 280 ve kök", wSon + " kok=" + kok, Math.abs(wSon - 280) < 1 && kok);
		temizle();
		// Kopan bağ: hedef 825 birimden (14,7 blok) uzağa giderse ikinci hasar ve kök yok
		hazirla("mantra_bilgesi");
		int w2 = kukla(0, 5);
		yetenek(1);
		c.waitTicks(10);
		s.runOnServer(sv -> kuklaVarlik(sv, w2).teleportTo(0.5, -60, 22));
		c.waitTicks(40);
		float w2K = kayip(w2);
		boolean kok2 = s.computeOnServer(sv -> KitleKontrol.kokluMu(kuklaVarlik(sv, w2)));
		int baglar = s.computeOnServer(sv -> Bag.baglari(oyuncu(sv)).size());
		kontrol("MB W: bağ koptu: yalnız 140, kök yok", w2K + " kok=" + kok2 + " bag=" + baglar, Math.abs(w2K - 140) < 1 && !kok2 && baglar == 0);
		temizle();

		// Güçlü W: başta eksik canın %17'si (yarım can: 2483 / 2 × 0,17 = 211) kadar iyileşme
		hazirla("mantra_bilgesi");
		int w3 = kukla(0, 5);
		yetenek(3);
		c.waitTicks(2);
		double mbCan0 = s.computeOnServer(sv -> {
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F);
			return Hasar.lolCan(oyuncu(sv), oyuncu(sv).getHealth());
		});
		yetenek(1);
		c.waitTicks(10);
		double mbCan1 = s.computeOnServer(sv -> Hasar.lolCan(oyuncu(sv), oyuncu(sv).getHealth()));
		kontrol("MB güçlü W: eksik canın %17'si iyileşme (~211)", mbCan1 - mbCan0, mbCan1 - mbCan0 > 200 && mbCan1 - mbCan0 < 225);
		temizle();

		// E: kendine kalkan + %40 hız; güçlü E çevredeki dost şampiyona da kalkan
		hazirla("mantra_bilgesi");
		yetenek(2);
		c.waitTicks(2);
		double[] e = s.computeOnServer(sv -> new double[] {oyuncu(sv).getAbsorptionAmount(), st(sv).bonus("hareket")});
		kontrol("MB E: kalkan ve %40 hız", e[0] + " hiz=" + e[1], e[0] > 0 && Math.abs(e[1] - 0.4) < 0.001);
		hazirla("mantra_bilgesi");
		int dost = dostKukla(3, 0);
		yetenek(3);
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(3);
		float dostKalkan = s.computeOnServer(sv -> Destek.kalkanToplami(kuklaVarlik(sv, dost)));
		kontrol("MB güçlü E: yandaki dost şampiyona da kalkan", dostKalkan, dostKalkan > 0);
		temizle();

		// Ulti 1. seviyede açık, 4 derece (1/6/11/16)
		int[] u = s.computeOnServer(sv -> {
			var st = st(sv);
			st.macBasi();
			int d1 = st.derece[3], en = st.enFazlaDerece(3);
			st.seviye = 5;
			st.puan = 1;
			boolean bes = st.artirilabilir(3);
			st.seviye = 6;
			boolean alti = st.artirilabilir(3);
			return new int[] {d1, en, bes ? 1 : 0, alti ? 1 : 0};
		});
		kontrol("MB ulti: 1. seviyede 1 derece, en çok 4, 5'te artmaz, 6'da artar", u[0] + "/" + u[1] + "/" + u[2] + "/" + u[3],
				u[0] == 1 && u[1] == 4 && u[2] == 0 && u[3] == 1);
		hazirla("kasif"); // kum havuzu seviyesi geri gelsin
	}

	// --- Yeminli Mızrak ----------------------------------------------------------------------------------------------------

	private void yeminliMizrak() {
		// Normal vuruş: 137,75 ve bir yük; üç vuruştan sonra söküm 141,43 + 2 × 103,88 = 349,18, %42 yavaşlatma
		hazirla("yeminli_mizrak");
		int a = kukla(0, 5);
		saldir(a);
		c.waitTicks(10);
		float bir = kayip(a);
		int yuk1 = s.computeOnServer(sv -> YeminliMizrak.yuk(durum(sv), kuklaVarlik(sv, a)));
		kontrol("YM vuruş: 137,75 ve 1 yük", bir + " yuk=" + yuk1, Math.abs(bir - YM_SG) < 1 && yuk1 == 1);
		for (int i = 0; i < 2; i++) {
			saldir(a);
			c.waitTicks(10);
		}
		float uc = kayip(a);
		f5Ekran("ym-yukler");
		yetenek(2);
		c.waitTicks(10);
		float sokum = kayip(a) - uc;
		double yv = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, a)));
		int yuk0 = s.computeOnServer(sv -> YeminliMizrak.yuk(durum(sv), kuklaVarlik(sv, a)));
		double sokumBek = 45 + 0.7 * YM_SG + 2 * (35 + 0.5 * YM_SG);
		kontrol("YM E: 3 yük söküm 349,18", sokum, Math.abs(sokum - sokumBek) < 1.5);
		kontrol("YM E: %42 yavaş, yükler silindi", yv + " yuk=" + yuk0, Math.abs(yv - 0.42) < 0.01 && yuk0 == 0);
		temizle();
		// Söküm öldürürse bekleme sıfırlanır
		hazirla("yeminli_mizrak");
		int o = kukla(0, 5);
		saldir(o);
		c.waitTicks(10);
		s.runOnServer(sv -> kuklaVarlik(sv, o).setHealth(20));
		yetenek(2);
		c.waitTicks(10);
		int eSayac = s.computeOnServer(sv -> durum(sv).sayaclar[2]);
		kontrol("YM E: öldürünce bekleme sıfır", eSayac, eSayac == 0);
		temizle();

		// Q: 270 + %105 SG = 414,64; öldürdüğü hedeften geçip yüklerini sonrakine aktarır
		hazirla("yeminli_mizrak");
		int q = kukla(0, 8);
		yetenek(0);
		c.waitTicks(12);
		float qK = kayip(q);
		kontrol("YM Q: 414,64 fiziksel", qK, Math.abs(qK - (270 + 1.05 * YM_SG)) < 1);
		temizle();
		hazirla("yeminli_mizrak");
		int on = kukla(0, 5), arka = kukla(0, 10);
		saldir(on);
		c.waitTicks(10);
		saldir(on);
		c.waitTicks(10);
		s.runOnServer(sv -> kuklaVarlik(sv, on).setHealth(5));
		yetenek(0);
		c.waitTicks(12);
		float arkaK = kayip(arka);
		int arkaYuk = s.computeOnServer(sv -> YeminliMizrak.yuk(durum(sv), kuklaVarlik(sv, arka)));
		kontrol("YM Q: öldürüp geçti, arkadakine 414,64 + 2 yük aktarıldı (3)", arkaK + " yuk=" + arkaYuk,
				Math.abs(arkaK - (270 + 1.05 * YM_SG)) < 1 && arkaYuk == 3);
		temizle();

		// Pasif: yürürken vuruştan sonra yana atılma (90°: 240 birim = 4,3 blok)
		hazirla("yeminli_mizrak");
		int p = kukla(0, 6);
		double x0 = s.computeOnServer(sv -> oyuncu(sv).getX());
		s.runOnServer(sv -> oyuncu(sv).setLastClientInput(new Input(false, false, true, false, false, false, false)));
		saldir(p);
		c.waitTicks(14);
		s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
		double x1 = s.computeOnServer(sv -> oyuncu(sv).getX());
		kontrol("YM pasif: yana atılma ~4,3 blok", x1 - x0, Math.abs(x1 - x0) > 2.5);
		temizle();

		// W: 2 şarj; üçüncü basış olmaz
		hazirla("yeminli_mizrak");
		yetenek(1);
		c.waitTicks(12);
		s.runOnServer(sv -> durum(sv).sayaclar[1] = 0);
		yetenek(1);
		c.waitTicks(12);
		s.runOnServer(sv -> durum(sv).sayaclar[1] = 0);
		yetenek(1);
		c.waitTicks(2);
		int sarj = s.computeOnServer(sv -> durum(sv).sampiyon.hudYuk(oyuncu(sv), durum(sv)));
		int wSayac = s.computeOnServer(sv -> durum(sv).sayaclar[1]);
		kontrol("YM W: iki gözcüden sonra şarj 0, üçüncü basış yok", sarj + " sayac=" + wSayac, sarj == 0 && wSayac == 0);

		// Yemin: dost kuklayla bağ; uzaklaşınca gevşer, dönünce gerilir
		hazirla("yeminli_mizrak");
		int d = dostKukla(2, 0);
		boolean kuruldu = s.computeOnServer(sv -> ((YeminliMizrak) durum(sv).sampiyon).yeminKur(oyuncu(sv), kuklaVarlik(sv, d)));
		c.waitTicks(12);
		boolean gergin = s.computeOnServer(sv -> YeminliMizrak.yeminBagi(durum(sv)) != null && YeminliMizrak.yeminBagi(durum(sv)).gergin());
		f5Ekran("ym-yemin");
		s.runOnServer(sv -> kuklaVarlik(sv, d).teleportTo(2.5, -60, -24));
		c.waitTicks(5);
		boolean gevsek = s.computeOnServer(sv -> YeminliMizrak.yeminBagi(durum(sv)).aktif() && !YeminliMizrak.yeminBagi(durum(sv)).gergin());
		s.runOnServer(sv -> kuklaVarlik(sv, d).teleportTo(2.5, -60, 0.5));
		c.waitTicks(5);
		boolean gergin2 = s.computeOnServer(sv -> YeminliMizrak.yeminBagi(durum(sv)).gergin());
		kontrol("YM yemin: kuruldu, gergin, uzakta gevşek, dönünce gergin",
				"" + kuruldu + gergin + gevsek + gergin2, kuruldu && gergin && gevsek && gergin2);

		// Ruh damgası: ikisi de 4 sn içinde vurunca azami canın %18'i (180) büyü
		int m = kukla(0, 5);
		saldir(m);
		c.waitTicks(10);
		float once = kayip(m);
		s.runOnServer(sv -> ((YeminliMizrak) durum(sv).sampiyon).testDostVurdu(oyuncu(sv), kuklaVarlik(sv, m)));
		c.waitTicks(2);
		float damga = kayip(m) - once;
		kontrol("YM W pasif: ruh damgası 180", damga, Math.abs(damga - 180) < 1);

		// Çağrı: dost çekilir (yutulur), tekrar basınca nişana fırlar, rakipte durur ve havaya kaldırır
		s.runOnServer(sv -> kuklaVarlik(sv, m).discard()); // damga kuklası çağrının yolunda kalmasın
		s.runCommand("tp @p 0.5 -60 0.5 0 8");
		c.waitTicks(2);
		int hedef = kukla(0, 10);
		s.runOnServer(sv -> durum(sv).statlar.mana = 10000);
		yetenek(3);
		c.waitTicks(3);
		boolean tutuldu = s.computeOnServer(sv -> YeminliMizrak.cagriAsamasi(durum(sv)) == 1 && Yutma.yutulduMu(kuklaVarlik(sv, d)));
		c.waitTicks(20);
		yetenek(3);
		c.waitTicks(16);
		f5Ekran("ym-r-cagri");
		boolean havada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, hedef)));
		boolean bitti = s.computeOnServer(sv -> YeminliMizrak.cagriAsamasi(durum(sv)) == 0 && !Yutma.yutulduMu(kuklaVarlik(sv, d)));
		double dostZ = s.computeOnServer(sv -> kuklaVarlik(sv, d).getZ());
		kontrol("YM R: dost tutuldu", tutuldu ? 1 : 0, tutuldu);
		kontrol("YM R: fırlatıldı, rakibe çarptı, havaya kaldırdı", havada + " bitti=" + bitti + " z=" + dostZ, havada && bitti && dostZ > 5);
		temizle();
	}
}
