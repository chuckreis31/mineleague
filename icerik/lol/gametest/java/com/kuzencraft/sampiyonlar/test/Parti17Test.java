package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Cephane;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.DortKursun;
import com.kuzencraft.sampiyonlar.champion.champions.KartFalcisi;
import com.kuzencraft.sampiyonlar.champion.champions.SacmaHaydut;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * 17. parti: Dört Kurşun (Dört Kurşun), Saçma Haydut (Saçma Haydut), Kart Falcısı (Kart Falcısı) ve ortak parçalar {@link Cephane}
 * (normal vuruş şarjörü) ile {@code UzakIsinlanma}. Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon
 * sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok,
 * kritik zarı hep tutmaz). 1 blok = 56 LoL birimi.
 * <ul>
 *   <li>Dört Kurşun SG: (61 + 4,4×17) × (1 + 0,44 + 0,3 × 0,51) = 135,8 × 1,593 = 216,33; SH 0,625 × 1,51 = 0,944 (eşya SH'si işlemez).</li>
 *   <li>Saçma Haydut SG: 66 + 4×17 = 134; SH 0,475 + 0,49 × 0,51 = 0,725.</li>
 *   <li>Kart Falcısı SG: 52 + 2,5×17 = 94,5.</li>
 * </ul>
 */
public class Parti17Test extends TestTabani {
	private static final double DK_SG = 135.8 * (1 + 0.44 + 0.3 * 0.51), SH_SG = 134, KF_SG = 94.5;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		cephaneMantigi();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			dortKursun();
			sacmaHaydut();
			kartFalcisi();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti17-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("17. parti testleri başarısız: " + hatalar);
	}

	// --- Cephane (dünyasız) ----------------------------------------------------------------------------------------------

	private void cephaneMantigi() {
		Cephane c4 = new Cephane(4, 50, 200, 50);
		int[] sira = {c4.harca(0), c4.harca(1), c4.harca(2), c4.harca(3)};
		kontrol("Cephane: sıralar 1-4", sira[0] * 1000 + sira[1] * 100 + sira[2] * 10 + sira[3], sira[0] == 1 && sira[3] == 4);
		kontrol("Cephane: boşken atamaz, dolum sürer", c4.kalan(10) + (c4.doluyor(10) ? 10 : 0), !c4.atabilir(10) && c4.doluyor(10));
		kontrol("Cephane: 50 tick sonra dolu", c4.kalan(53), c4.atabilir(53) && c4.kalan(53) == 4);
		Cephane c2 = new Cephane(2, 40, 40, 26);
		c2.harca(0);
		kontrol("Cephane: kısmi dolum beklemesi içinde 1", c2.kalan(30), c2.kalan(30) == 1);
		kontrol("Cephane: 40 + 26 tick vuruşsuz kalınca dolu", c2.kalan(66), c2.kalan(66) == 2);
		c2.harca(70);
		c2.ekle(1, 71);
		kontrol("Cephane: yetenekle mermi eklenir", c2.kalan(71), c2.kalan(71) == 2);
	}

	// --- Dört Kurşun -------------------------------------------------------------------------------------------------------

	private void dortKursun() {
		hazirla("dort_kursun");
		double[] st = s.computeOnServer(sv -> new double[] {st(sv).ad(), st(sv).saldiriHizi()});
		kontrol("DK: SG 216,33 (pasif dahil)", st[0], Math.abs(st[0] - DK_SG) < 0.05);
		kontrol("DK: SH 0,944", st[1], Math.abs(st[1] - 0.625 * 1.51) < 0.001);
		double[] esya = s.computeOnServer(sv -> {
			st(sv).kaliciAyarla("saldiriHizi", "test", 1.0);
			com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(oyuncu(sv)).sampiyon.tick(oyuncu(sv), durum(sv));
			double[] r = {st(sv).saldiriHizi(), st(sv).ad()};
			st(sv).kaliciAyarla("saldiriHizi", "test", 0);
			return r;
		});
		kontrol("DK pasif: eşya saldırı hızı SH'yi değiştirmez", esya[0], Math.abs(esya[0] - st[1]) < 0.001);
		kontrol("DK pasif: %100 bonus SH SG'ye döner (+%30 × 135,8)", esya[1], Math.abs(esya[1] - (DK_SG + 0.3 * 135.8)) < 0.1);
		c.waitTicks(2); // pasif SG bir sonraki tick'te eski hâline döner

		// 3 kurşun A'ya, 4. kurşun (kritik ×1,3125 + eksik canın %25'i) B'ye
		int a = kukla(0, 6), b = kukla(1.5, 6);
		for (int i = 0; i < 3; i++) {
			saldir(a);
			c.waitTicks(8);
		}
		float aK = kayip(a);
		int kalan = s.computeOnServer(sv -> DortKursun.kursun(oyuncu(sv), durum(sv)));
		saldir(b);
		c.waitTicks(8);
		float bK = kayip(b);
		double kritik = DK_SG * 2.0 * 0.75; // kritik hasarı %200 (ekonomi kritikHasarTaban) × %75
		double hareket = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		kontrol("DK pasif: üç kurşun 3 × 216,33", aK, Math.abs(aK - 3 * DK_SG) < 1.5);
		kontrol("DK pasif: üçten sonra 1 kurşun", kalan, kalan == 1);
		kontrol("DK pasif: 4. kurşun kritik 324,5 + eksik canın %25'i (81,1) = 405,6", bK, Math.abs(bK - kritik * 1.25) < 1.5);
		kontrol("DK pasif: kritikte +%36,4 hız", hareket, Math.abs(hareket - (0.14 + 0.44 * 0.51)) < 0.001);
		// Boş şarjör: vuruş yok, 2,5 sn sonra dolu
		saldir(a);
		c.waitTicks(8);
		float bos = kayip(a) - aK;
		boolean doluyor = s.computeOnServer(sv -> DortKursun.doluyor(oyuncu(sv), durum(sv)));
		c.waitTicks(45);
		int dolu = s.computeOnServer(sv -> DortKursun.kursun(oyuncu(sv), durum(sv)));
		kontrol("DK pasif: dolumda vuruş yok", bos, bos < 0.5 && doluyor);
		kontrol("DK pasif: 2,5 sn sonra 4 kurşun", dolu, dolu == 4);
		temizle();

		// Q: hedefe 144 + %74 SG = 304,08; yakındaki ikinci kuklaya seker, uzaktakine sekmez
		hazirla("dort_kursun");
		int q1 = kukla(0, 6), q2 = kukla(2, 8), uzak = kukla(-12, 6);
		yetenek(0);
		c.waitTicks(40);
		double qH = 144 + 0.74 * DK_SG;
		float q1K = kayip(q1), q2K = kayip(q2), uK = kayip(uzak);
		kontrol("DK Q: ilk hedef 304,08", q1K, Math.abs(q1K - qH) < 1);
		kontrol("DK Q: sekme 304,08", q2K, Math.abs(q2K - qH) < 1);
		kontrol("DK Q: 8 blok (450 birim) ötedekine sekmez", uK, uK < 0.5);
		temizle();

		// W: 210 + %50 SG = 318,17; ilk şampiyonda durur; işaretsiz kök yok, işaretli köklenir
		hazirla("dort_kursun");
		int w1 = kukla(0, 15), w2 = kukla(0, 20);
		yetenek(1);
		c.waitTicks(25);
		double wH = 210 + 0.5 * DK_SG;
		float w1K = kayip(w1), w2K = kayip(w2);
		boolean kok1 = s.computeOnServer(sv -> KitleKontrol.kokluMu(kuklaVarlik(sv, w1)));
		kontrol("DK W: ilk şampiyon 318,17", w1K, Math.abs(w1K - wH) < 1);
		kontrol("DK W: arkadaki şampiyona geçmez", w2K, w2K < 0.5);
		kontrol("DK W: işaretsiz hedef köklenmez", kok1 ? 1 : 0, !kok1);
		s.runOnServer(sv -> durum(sv).sayaclar[1] = 0);
		yetenek(1); // ilk W'nin hasarı işaret bıraktı (4 sn)
		c.waitTicks(20);
		boolean kok2 = s.computeOnServer(sv -> KitleKontrol.kokluMu(kuklaVarlik(sv, w1)));
		kontrol("DK W: 4 sn içinde hasar yemiş hedef köklenir", kok2 ? 1 : 0, kok2);
		f5Ekran("dk-w");
		temizle();

		// E: tuzak kurulur (2 → 1 yük), kukla basınca %35 yavaşlar, 2 sn sonra 260 + %120 SG = 519,6 büyü
		hazirla("dort_kursun");
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(25); // kurulma 1 sn
		int sarj = s.computeOnServer(sv -> DortKursun.tuzakSarj(durum(sv)));
		Vec3 tuzak = s.computeOnServer(sv -> {
			var l = DortKursun.tuzaklar(oyuncu(sv));
			return l.isEmpty() ? null : l.getFirst().position();
		});
		kontrol("DK E: tuzak kuruldu, 1 yük kaldı", sarj + " tuzak=" + tuzak, sarj == 1 && tuzak != null);
		if (tuzak != null) {
			int e = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), tuzak, 180, Takimlar.KIRMIZI, false).getId());
			c.waitTicks(10);
			double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, e)));
			boolean aciga = s.computeOnServer(sv -> EkGorus.acigaMi(Takimlar.MAVI, kuklaVarlik(sv, e)));
			c.takeScreenshot("parti17-dk-e-acan");
			c.waitTicks(40);
			float eK = kayip(e);
			kontrol("DK E: basınca %35 yavaşlatma", yavas, Math.abs(yavas - 0.35) < 0.01);
			kontrol("DK E: basan açığa çıktı", aciga ? 1 : 0, aciga);
			kontrol("DK E: patlama 519,6 büyü", eK, Math.abs(eK - (260 + 1.2 * DK_SG)) < 1);
		}
		temizle();

		// R: kanal; kurşun 192 + %25 SG = 246,08 × (1 + 3 × eksik can oranı); 4. kurşun iki kat; 4 kurşundan sonra kanal biter
		hazirla("dort_kursun");
		int r = kukla(0, 12);
		yetenek(3);
		c.waitTicks(6);
		boolean suruyor = s.computeOnServer(sv -> DortKursun.finalSuruyor(durum(sv)));
		yetenek(3);
		c.waitTicks(8);
		float r1 = kayip(r);
		satir("DK R: ilk kurşundan sonra kukla " + (s.computeOnServer(sv -> kuklaVarlik(sv, r) != null) ? "var, can " + (1000 - r1) : "YOK"));
		if (r1 < 0) {
			kontrol("DK R: ilk kurşundan sonra kukla yerinde", r1, false);
			temizle();
			return;
		}
		s.runOnServer(sv -> kuklaVarlik(sv, r).setHealth(700));
		c.waitTicks(14);
		yetenek(3);
		c.waitTicks(8);
		float r2 = 700 - s.computeOnServer(sv -> kuklaVarlik(sv, r).getHealth());
		f5Ekran("dk-r");
		s.runOnServer(sv -> kuklaVarlik(sv, r).setHealth(1000));
		c.waitTicks(14);
		yetenek(3);
		c.waitTicks(22);
		s.runOnServer(sv -> kuklaVarlik(sv, r).setHealth(1000));
		yetenek(3);
		c.waitTicks(8);
		float r4 = kayip(r);
		boolean bitti = !s.computeOnServer(sv -> DortKursun.finalSuruyor(durum(sv)));
		int atilan = s.computeOnServer(sv -> DortKursun.finalAtilan(durum(sv)));
		int bekleme = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		double rT = 192 + 0.25 * DK_SG;
		kontrol("DK R: kanal sürüyor", suruyor ? 1 : 0, suruyor);
		kontrol("DK R: tam canlı hedefe 246,08", r1, Math.abs(r1 - rT) < 1);
		kontrol("DK R: %30 eksik canlı hedefe 246,08 × 1,9 = 467,6", r2, Math.abs(r2 - rT * 1.9) < 1.5);
		kontrol("DK R: 4. kurşun tam canlı hedefe iki kat 492,2", r4, Math.abs(r4 - 2 * rT) < 1.5);
		kontrol("DK R: 4 kurşundan sonra kanal bitti, bekleme 90 sn", atilan + " bekleme=" + bekleme, bitti && atilan == 4 && bekleme > 1700);
		temizle();
	}

	// --- Saçma Haydut ------------------------------------------------------------------------------------------------------

	private void sacmaHaydut() {
		hazirla("sacma_haydut");
		double[] st = s.computeOnServer(sv -> new double[] {st(sv).ad(), st(sv).saldiriHizi()});
		kontrol("SH: SG 134", st[0], Math.abs(st[0] - SH_SG) < 0.01);
		kontrol("SH: SH 0,725", st[1], Math.abs(st[1] - 0.72490) < 0.001);
		// Yakındaki kukla: 4 saçmanın hepsi = 134 + 3 × 44,6 = 267,9 (en az ilk saçma 134)
		int k = kukla(0, 3);
		saldir(k);
		c.waitTicks(6);
		float p1 = kayip(k);
		kontrol("SH pasif: yakına 4 saçma 267,9", p1, Math.abs(p1 - SH_SG * 2) < 1.5);
		f5Ekran("sh-sacma");
		saldir(k);
		c.waitTicks(6);
		int fisek = s.computeOnServer(sv -> SacmaHaydut.fisek(oyuncu(sv), durum(sv)));
		float once = kayip(k);
		saldir(k);
		c.waitTicks(6);
		float bos = kayip(k) - once;
		kontrol("SH pasif: iki atıştan sonra fişek 0, vuruş yok", fisek + " bos=" + bos, fisek == 0 && bos < 0.5);
		c.waitTicks(30); // dolum: 2,08 × 0,475 / 0,725 = 1,36 sn
		int dolu = s.computeOnServer(sv -> SacmaHaydut.fisek(oyuncu(sv), durum(sv)));
		kontrol("SH pasif: 1,4 sn sonra 2 fişek", dolu, dolu == 2);
		temizle();

		// E: atılma, bir fişek doldurur, önde rakip şampiyon → 2 yığın (2 × 19 zırh, 2 × 9,5 büyü direnci)
		hazirla("sacma_haydut");
		int ek = kukla(2, 6);
		saldir(ek);
		c.waitTicks(4);
		int once1 = s.computeOnServer(sv -> SacmaHaydut.fisek(oyuncu(sv), durum(sv)));
		double z0 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		yetenek(2);
		c.waitTicks(12);
		double[] e = s.computeOnServer(sv -> new double[] {SacmaHaydut.fisek(oyuncu(sv), durum(sv)), SacmaHaydut.yigin(durum(sv)),
				st(sv).bonus("zirh"), st(sv).bonus("buyuDirenci"), oyuncu(sv).getZ()});
		kontrol("SH E: bir fişek doldu", once1 + " -> " + e[0], once1 == 1 && e[0] == 2);
		kontrol("SH E: önde şampiyon → 2 yığın, +38 zırh, +19 büyü direnci", e[1] + " zirh=" + e[2] + " bd=" + e[3],
				e[1] == 2 && Math.abs(e[2] - 38) < 0.01 && Math.abs(e[3] - 19) < 0.01);
		kontrol("SH E: ~6,7 blok atıldı", e[4] - z0, e[4] - z0 > 5);
		temizle();

		// Q: yoldaki kukla 150; durduğu yerdeki kukla 150 + 260 = 410 (2 sn sonra)
		hazirla("sacma_haydut");
		int q1 = kukla(0, 6), q2 = kukla(0, 14.9);
		yetenek(0);
		c.waitTicks(20);
		float q1a = kayip(q1);
		c.waitTicks(30);
		c.takeScreenshot("parti17-sh-q-patlama");
		c.waitTicks(10);
		float q2K = kayip(q2);
		kontrol("SH Q: yoldaki kukla 150", q1a, Math.abs(q1a - 150) < 1);
		kontrol("SH Q: sondaki kukla 150 + patlama 260", q2K, Math.abs(q2K - 410) < 1);
		temizle();

		// W: nişan yerinde 260 büyü + %50 yavaşlatma
		hazirla("sacma_haydut");
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		Vec3 yer = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Hedefleme.yereNisan(oyuncu(sv), 17));
		int w = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), yer, 180, Takimlar.KIRMIZI, false).getId());
		yetenek(1);
		c.waitTicks(12);
		double yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w)));
		float wK = kayip(w);
		f5Ekran("sh-w-duman");
		kontrol("SH W: 260 büyü", wK, Math.abs(wK - 260) < 1);
		kontrol("SH W: %50 yavaşlatma", yavas, Math.abs(yavas - 0.5) < 0.01);
		c.waitTicks(80);
		temizle();

		// R: ilk şampiyona 575; arkasındaki konide 440; Haydut geri teper
		hazirla("sacma_haydut");
		int r1 = kukla(0, 8), r2 = kukla(1, 12), yan = kukla(-10, 8);
		double rz0 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		yetenek(3);
		c.waitTicks(15);
		float r1K = kayip(r1), r2K = kayip(r2), yK = kayip(yan);
		double rz1 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		c.takeScreenshot("parti17-sh-r");
		kontrol("SH R: ilk şampiyon 575", r1K, Math.abs(r1K - 575) < 1);
		kontrol("SH R: arkadaki konide 440", r2K, Math.abs(r2K - 440) < 1);
		kontrol("SH R: koni dışındaki 0", yK, yK < 0.5);
		kontrol("SH R: geri tepti", rz1 - rz0, rz1 - rz0 < -1);
		temizle();
	}

	// --- Kart Falcısı ------------------------------------------------------------------------------------------------------

	private void kartFalcisi() {
		hazirla("kart_falcisi");
		double ad = s.computeOnServer(sv -> st(sv).ad());
		kontrol("KF: SG 94,5", ad, Math.abs(ad - KF_SG) < 0.01);
		// Q: ortadaki ve 28° yandaki kuklaya 240 büyü
		int q1 = kukla(0, 8), q2 = kukla(8 * Math.sin(Math.toRadians(28)), 8 * Math.cos(Math.toRadians(28)));
		yetenek(0);
		c.waitTicks(25);
		float q1K = kayip(q1), q2K = kayip(q2);
		kontrol("KF Q: ortadaki kart 240", q1K, Math.abs(q1K - 240) < 1);
		kontrol("KF Q: yandaki kart 240", q2K, Math.abs(q2K - 240) < 1);
		f5Ekran("kf-q");
		temizle();

		// W altın: 45 + 94,5 = 139,5 büyü + sersemletme; kart seçilince bekleme yeniden başlar
		hazirla("kart_falcisi");
		int k = kukla(0, 5);
		yetenek(1);
		c.waitTicks(3);
		s.runOnServer(sv -> KartFalcisi.donguyeSar(oyuncu(sv), durum(sv), KartFalcisi.ALTIN));
		c.waitTicks(2);
		f5Ekran("kf-w-donuyor");
		yetenek(1);
		c.waitTicks(1);
		int[] w = s.computeOnServer(sv -> new int[] {KartFalcisi.wDurum(durum(sv)), KartFalcisi.seciliKart(durum(sv)), durum(sv).sayaclar[1]});
		kontrol("KF W: altın kart seçildi, bekleme 6 sn baştan", w[0] + "/" + w[1] + " bekleme=" + w[2], w[0] == 2 && w[1] == KartFalcisi.ALTIN && w[2] >= 118);
		saldir(k);
		c.waitTicks(8);
		float aK = kayip(k);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, k)));
		kontrol("KF W altın: 139,5 büyü", aK, Math.abs(aK - (45 + KF_SG)) < 1);
		kontrol("KF W altın: sersemletti", sersem ? 1 : 0, sersem);
		temizle();
		// Kırmızı: hedef ve yanındaki 90 + 94,5 = 184,5, %50 yavaşlatma
		hazirla("kart_falcisi");
		int kr = kukla(0, 5), yanK = kukla(2.5, 6);
		yetenek(1);
		c.waitTicks(3);
		s.runOnServer(sv -> KartFalcisi.donguyeSar(oyuncu(sv), durum(sv), KartFalcisi.KIRMIZI));
		yetenek(1);
		saldir(kr);
		c.waitTicks(8);
		float krK = kayip(kr), yanKK = kayip(yanK);
		double yv = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, yanK)));
		kontrol("KF W kırmızı: hedef 184,5", krK, Math.abs(krK - (90 + KF_SG)) < 1);
		kontrol("KF W kırmızı: yandaki 184,5 + %50 yavaş", yanKK + " yavas=" + yv, Math.abs(yanKK - (90 + KF_SG)) < 1 && Math.abs(yv - 0.5) < 0.01);
		temizle();
		// Mavi: 120 + 94,5 = 214,5 ve 150 mana
		hazirla("kart_falcisi");
		int km = kukla(0, 5);
		yetenek(1);
		c.waitTicks(3);
		s.runOnServer(sv -> {
			KartFalcisi.donguyeSar(oyuncu(sv), durum(sv), KartFalcisi.MAVI);
			st(sv).mana = 0;
		});
		yetenek(1);
		saldir(km);
		c.waitTicks(8);
		float mK = kayip(km);
		double mana = s.computeOnServer(sv -> st(sv).mana);
		kontrol("KF W mavi: 214,5 büyü", mK, Math.abs(mK - (120 + KF_SG)) < 1);
		kontrol("KF W mavi: 150 mana", mana, mana >= 150 && mana < 156); // + 8 tick mana yenilenmesi
		temizle();

		// E: +%55 SH; 3 vuruştan sonraki vuruş +165 büyü
		hazirla("kart_falcisi");
		double ekSh = s.computeOnServer(sv -> st(sv).kalici("saldiriHizi", "kf_el"));
		kontrol("KF E: +%55 saldırı hızı", ekSh, Math.abs(ekSh - 0.55) < 0.001);
		int ke = kukla(0, 5);
		for (int i = 0; i < 3; i++) {
			saldir(ke);
			c.waitTicks(8);
		}
		float uc = kayip(ke);
		saldir(ke);
		c.waitTicks(8);
		float dort = kayip(ke) - uc;
		kontrol("KF E: üç vuruş 3 × 94,5", uc, Math.abs(uc - 3 * KF_SG) < 1);
		kontrol("KF E: 4. vuruş 94,5 + 165", dort, Math.abs(dort - (KF_SG + 165)) < 1);
		temizle();

		// R: rakip şampiyonlar açığa çıkar; tekrar basınca 1,5 sn kanal ve nişangahtaki yere ışınlanma
		hazirla("kart_falcisi");
		int uzakK = kukla(30, 30);
		yetenek(3);
		c.waitTicks(2);
		boolean aciga = s.computeOnServer(sv -> EkGorus.acigaMi(Takimlar.MAVI, kuklaVarlik(sv, uzakK)));
		kontrol("KF R: uzaktaki rakip açığa çıktı", aciga ? 1 : 0, aciga);
		c.waitTicks(10);
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		double z0 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		yetenek(3);
		c.waitTicks(10);
		f5Ekran("kf-r-kanal");
		c.waitTicks(25);
		double z1 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		boolean acik = s.computeOnServer(sv -> KartFalcisi.yolAcik(durum(sv)));
		kontrol("KF R: nişangahtaki yere ışınlandı (~8 blok)", z1 - z0, z1 - z0 > 6 && !acik);
		temizle();
	}
}
