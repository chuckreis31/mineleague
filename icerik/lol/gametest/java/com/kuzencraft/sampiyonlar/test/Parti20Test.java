package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.ModelBayraklari;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.YetenekEvrimi;
import com.kuzencraft.sampiyonlar.champion.champions.BoslukAvcisi;
import com.kuzencraft.sampiyonlar.champion.champions.BoslukAvcisiBotu;
import com.kuzencraft.sampiyonlar.champion.champions.BoslukGezgini;
import com.kuzencraft.sampiyonlar.champion.champions.DemirMucit;
import com.kuzencraft.sampiyonlar.champion.champions.DemirMucitBotu;
import com.kuzencraft.sampiyonlar.client.EvrimHud;
import com.kuzencraft.sampiyonlar.client.EvrimSecimEkrani;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.player.Input;

/**
 * 20. parti: Boşluk Avcısı (Kha'Zix), Boşluk Gezgini (Kai'Sa), Demir Mucit (Viktor) ve ortak parça {@code YetenekEvrimi}
 * (şampiyonlar üzerinden; kuralların kendi ölçümü KutuphaneTest'te) + evrim seçim ekranı. Hedefler antrenman kuklası (1000 can,
 * 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu
 * (dereceler en üstte, YG 0, bonus SG 0, eşya yok, kritik yok). 1 blok = 56 LoL birimi.
 * <ul>
 *   <li>Boşluk Avcısı SG 60 + 3,1×17 = 112,7; pasif 18. seviyede 141.</li>
 *   <li>Boşluk Gezgini SG 59 + 2,6×17 = 103,2; plazma vuruş hasarı 18. seviyede 30 + yük başına 8.</li>
 *   <li>Demir Mucit SG 53 + 3×17 = 104.</li>
 * </ul>
 */
public class Parti20Test extends TestTabani {
	private static final double BA_SG = 112.7, BG_SG = 103.2, DM_SG = 104;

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

			boslukAvcisi();
			evrimEkrani();
			boslukGezgini();
			demirMucit();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti20-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("20. parti testleri başarısız: " + hatalar);
	}

	private void evrimle(int slot) {
		s.runOnServer(sv -> YetenekEvrimi.zorla(oyuncu(sv), durum(sv), slot));
	}

	// --- Boşluk Avcısı ------------------------------------------------------------------------------------------------------

	private void boslukAvcisi() {
		// Q: yalnız kukla ×2,1 = 378; yanında takım arkadaşı varken 180
		hazirla("bosluk_avcisi");
		int a = kukla(0, 3);
		yetenek(0);
		c.waitTicks(10);
		float yalniz = kayip(a);
		temizle();
		hazirla("bosluk_avcisi");
		int b = kukla(0, 3);
		kukla(2, 4);
		yetenek(0);
		c.waitTicks(10);
		float kalabalik = kayip(b);
		kontrol("BA Q: yalniz hedefe 180 x 2,1 = 378", yalniz, Math.abs(yalniz - 378) < 1);
		kontrol("BA Q: yaninda dostu olan hedefe 180", kalabalik, Math.abs(kalabalik - 180) < 1);
		temizle();

		// Evrilmiş Q: yalnıza vurunca beklemenin %45'i iade (80 tick → 75 × 0,55 ≈ 41), vuruş menzili +50 birim
		hazirla("bosluk_avcisi");
		evrimle(0);
		int q = kukla(0, 3);
		yetenek(0);
		c.waitTicks(10);
		int qSayac = s.computeOnServer(sv -> durum(sv).sayaclar[0]);
		double ekMenzil = s.computeOnServer(sv -> durum(sv).sampiyon.surekliEkSaldiriMenzili(oyuncu(sv), durum(sv)));
		kontrol("BA Q evrimi: yalniza iade (sayac < 45)", qSayac, qSayac < 45 && qSayac > 20);
		kontrol("BA Q evrimi: vurus menzili +50 birim (0,89 blok)", ekMenzil, Math.abs(ekMenzil - 50.0 / 56) < 0.01);
		temizle();

		// W: ilk isabette 195 fiziksel; evrilmiş W: üç diken, yalnıza %60 yavaşlatma, tek hedefe bir küme
		hazirla("bosluk_avcisi");
		int w = kukla(0, 8);
		yetenek(1);
		c.waitTicks(20);
		float wK = kayip(w);
		kontrol("BA W: 195 fiziksel", wK, Math.abs(wK - 195) < 1);
		temizle();
		hazirla("bosluk_avcisi");
		evrimle(1);
		int w2 = kukla(0, 8);
		yetenek(1);
		c.waitTicks(12);
		f5Ekran("p20-ba-w-evrim");
		c.waitTicks(4);
		float w2K = kayip(w2);
		double yv = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w2)));
		kontrol("BA W evrimi: tek hedefe bir kume (195), yalniza %60 yavaslatma", w2K + " / " + yv, Math.abs(w2K - 195) < 1 && Math.abs(yv - 0.6) < 0.01);
		temizle();

		// E: nişandaki kuklanın yanına sıçrar, inişte 205 fiziksel
		hazirla("bosluk_avcisi");
		int e = kukla(0, 9);
		yetenek(2);
		c.waitTicks(25);
		float eK = kayip(e);
		double eMesafe = s.computeOnServer(sv -> kuklaVarlik(sv, e).distanceTo(oyuncu(sv)));
		kontrol("BA E: sicradi (mesafe < 2,5) ve 205 fiziksel", eK + " / " + eMesafe, Math.abs(eK - 205) < 1 && eMesafe < 2.5);
		temizle();

		// R: görünmezlik + pasif hazır; sonraki şampiyon vuruşu 112,7 + 141 büyü, %25 yavaşlatma; pencerede bir basış daha
		hazirla("bosluk_avcisi");
		int r = kukla(0, 2);
		yetenek(3);
		c.waitTicks(3);
		boolean[] rDurum = s.computeOnServer(sv -> new boolean[] {Gorunmezlik.aktif(oyuncu(sv)), BoslukAvcisi.pusuHazir(durum(sv))});
		int kalan1 = s.computeOnServer(sv -> BoslukAvcisi.kilikKalan(durum(sv)));
		saldir(r);
		c.waitTicks(12);
		float rK = kayip(r);
		double rYv = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, r)));
		s.runOnServer(sv -> BoslukAvcisi.kilikSar(durum(sv), oyuncu(sv).level().getGameTime()));
		yetenek(3);
		c.waitTicks(3);
		int[] r2 = s.computeOnServer(sv -> new int[] {BoslukAvcisi.kilikKalan(durum(sv)), Gorunmezlik.aktif(oyuncu(sv)) ? 1 : 0});
		kontrol("BA R: gorunmez ve pasif hazir; 1 basis kaldi", (rDurum[0] ? 10 : 0) + (rDurum[1] ? 1 : 0) + " / " + kalan1,
				rDurum[0] && rDurum[1] && kalan1 == 1);
		kontrol("BA pasif: vurus 112,7 + 141 buyu, %25 yavaslatma", rK + " / " + rYv, Math.abs(rK - (BA_SG + 141)) < 1.5 && Math.abs(rYv - 0.25) < 0.01);
		kontrol("BA R: ikinci basis yine gorunmez, basis bitti", r2[0] * 10 + r2[1], r2[0] == 0 && r2[1] == 1);
		temizle();

		// Bot: evrim puanını kendisi harcar (sıra: Q önce)
		hazirla("bosluk_avcisi");
		int bekleyen = s.computeOnServer(sv -> {
			new BoslukAvcisiBotu().evrimSec(oyuncu(sv), durum(sv));
			return YetenekEvrimi.bekleyen(durum(sv));
		});
		kontrol("BA bot: evrimi kendisi secer (Q)", bekleyen, bekleyen == 0);

		// Bütün evrimler: görünüş bayrakları (kanat, orak, sırt dikeni, omuz kabuğu) ve ekran görüntüsü
		hazirla("bosluk_avcisi");
		for (int i = 0; i < 4; i++) evrimle(i);
		c.waitTicks(3);
		int bayrak = s.computeOnServer(sv -> ModelBayraklari.deger(oyuncu(sv)));
		kontrol("BA evrim gorunusu: dort bayrak acik", bayrak, bayrak == 0b1111);
		s.runCommand("tp @p 0.5 -60 0.5 200 10");
		c.waitTicks(5);
		c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		c.waitTicks(4);
		c.takeScreenshot("p20-ba-evrimler-onden");
		c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
	}

	// --- Evrim ekranı ---------------------------------------------------------------------------------------------------------

	/** Y tuşu ekranı açar; seçilebilir karta tıklamak sunucuya evrim isteği yollar (sunucu denetler); HUD işareti. */
	private void evrimEkrani() {
		hazirla("bosluk_avcisi");
		c.waitTicks(10);
		int puan = c.computeOnClient(mc -> EvrimHud.durum.puan());
		kontrol("ekran: istemciye 3 evrim puani geldi", puan, puan == 3);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("p20-evrim-hud-puan");
		c.getInput().pressKey(EvrimHud.TUS);
		c.waitTicks(5);
		boolean acik = c.computeOnClient(mc -> mc.gui.screen() instanceof EvrimSecimEkrani);
		kontrol("ekran: Y evrim ekranini acar", acik ? 1 : 0, acik);
		c.takeScreenshot("p20-evrim-ekrani");
		int[] kart = c.computeOnClient(mc -> EvrimSecimEkrani.merkez(mc, 2));
		c.getInput().setCursorPos(kart[0], kart[1]);
		c.waitTicks(2);
		c.takeScreenshot("p20-evrim-ekrani-ipucu");
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(5);
		int bekleyen = s.computeOnServer(sv -> YetenekEvrimi.bekleyen(durum(sv)));
		c.takeScreenshot("p20-evrim-ekrani-evriliyor");
		c.waitTicks(45);
		boolean evrildi = s.computeOnServer(sv -> YetenekEvrimi.evrildi(durum(sv), 2));
		int istemci = c.computeOnClient(mc -> EvrimHud.durum.evrilen());
		c.takeScreenshot("p20-evrim-ekrani-evrildi");
		kontrol("ekran: E kartina tiklamak E evrimini baslatir, 2 sn sonra evrilir (istemci de gordu)", bekleyen + " " + evrildi + " " + istemci,
				bekleyen == 2 && evrildi && istemci == 0b100);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(3);
		c.takeScreenshot("p20-evrim-hud-evrildi");
		// Evrilmeyen şampiyonda ekran açılmaz (bilgi mesajı), HUD durumu boşalır
		hazirla("kara_buyucu");
		c.waitTicks(10);
		c.getInput().pressKey(EvrimHud.TUS);
		c.waitTicks(4);
		boolean[] bos = c.computeOnClient(mc -> new boolean[] {mc.gui.screen() == null, EvrimHud.durum.sampiyon().isEmpty()});
		kontrol("ekran: evrilmeyen sampiyonda ekran acilmaz, HUD durumu bos", (bos[0] ? 10 : 0) + (bos[1] ? 1 : 0), bos[0] && bos[1]);
	}

	// --- Boşluk Gezgini -----------------------------------------------------------------------------------------------------

	private void boslukGezgini() {
		// Pasif: vuruş + 30 büyü, 1 plazma
		hazirla("bosluk_gezgini");
		int a = kukla(0, 6);
		saldir(a);
		c.waitTicks(15);
		float aK = kayip(a);
		int yuk = s.computeOnServer(sv -> BoslukGezgini.yuk(durum(sv), kuklaVarlik(sv, a)));
		kontrol("BG pasif: vurus 103,2 + 30 buyu, 1 plazma", aK + " / " + yuk, Math.abs(aK - (BG_SG + 30)) < 1 && yuk == 1);
		// Patlama: 400 gerçek hasardan sonra 5 plazma → eksik canın %15'i = 60
		float patlama = s.computeOnServer(sv -> {
			var k = kuklaVarlik(sv, a);
			AbilityManager.ekHasar(oyuncu(sv), k, 400 - kayip(sv, a), Hasar.Tur.GERCEK);
			float once = kayip(sv, a);
			((BoslukGezgini) durum(sv).sampiyon).plazma(oyuncu(sv), durum(sv), k, 4);
			return kayip(sv, a) - once;
		});
		kontrol("BG pasif: 5. plazma eksik canin %15'i (400 → 60)", patlama, Math.abs(patlama - 60) < 1);
		temizle();

		// Q (26.24): tek hedefe 6 füze = 95 + 5 × 23,75 = 213,75; evrilmiş 12 füze = 356,25
		hazirla("bosluk_gezgini");
		int q = kukla(0, 6);
		yetenek(0);
		c.waitTicks(6);
		f5Ekran("p20-bg-q");
		c.waitTicks(20);
		float qK = kayip(q);
		kontrol("BG Q: tek hedefe 213,75 fiziksel", qK, Math.abs(qK - 213.75) < 1);
		temizle();
		hazirla("bosluk_gezgini");
		evrimle(0);
		int q2 = kukla(0, 6);
		yetenek(0);
		c.waitTicks(25);
		float q2K = kayip(q2);
		kontrol("BG Q evrimi: 12 fuze, 356,25", q2K, Math.abs(q2K - 356.25) < 1);
		temizle();

		// W: 130 + 1,3 × 103,2 = 264,16 büyü, 2 plazma
		hazirla("bosluk_gezgini");
		int w = kukla(0, 10);
		yetenek(1);
		c.waitTicks(20);
		float wK = kayip(w);
		int wYuk = s.computeOnServer(sv -> BoslukGezgini.yuk(durum(sv), kuklaVarlik(sv, w)));
		kontrol("BG W: 264,16 buyu, 2 plazma", wK + " / " + wYuk, Math.abs(wK - (130 + 1.3 * BG_SG)) < 1 && wYuk == 2);

		// R: plazma işaretli kuklanın yanına atılır, kalkan alır (W işaretledi, kukla 10 blokta)
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		yetenek(3);
		c.waitTicks(4);
		f5Ekran("p20-bg-r");
		c.waitTicks(8);
		// Varış sunucuda ölçülür: istemci varıştan sonra son hızla ~2 blok daha kayabiliyor (motorun noktaya atılması)
		double rMesafe = s.computeOnServer(sv -> {
			var v = BoslukGezgini.sonVaris(durum(sv));
			return v == null ? -1 : Math.hypot(v.x - kuklaVarlik(sv, w).getX(), v.z - kuklaVarlik(sv, w).getZ());
		});
		float kalkan = s.computeOnServer(sv -> Destek.kalkanKalan(oyuncu(sv), "bg_r"));
		kontrol("BG R: isaretli kuklanin 300 birim (5,36 blok) berisine indi, kalkan", rMesafe + " / " + kalkan,
				Math.abs(rMesafe - 300 / 56.0) < 0.9 && kalkan > 0);
		temizle();
		hazirla("bosluk_gezgini");
		kukla(0, 8);
		yetenek(3);
		c.waitTicks(3);
		int rSayac = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("BG R: isaretsiz hedefe kullanilmaz (bekleme baslamaz)", rSayac, rSayac == 0);
		temizle();

		// E: dolarken vuramaz ve hızlanır; dolum bitince saldırı hızı +%80
		hazirla("bosluk_gezgini");
		double hiz0 = s.computeOnServer(sv -> st(sv).hareketHizi());
		yetenek(2);
		c.waitTicks(3);
		double hiz1 = s.computeOnServer(sv -> st(sv).hareketHizi());
		boolean izin = s.computeOnServer(sv -> durum(sv).sampiyon.saldiriyaIzin(oyuncu(sv), durum(sv), oyuncu(sv)));
		c.waitTicks(25);
		double sh = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		kontrol("BG E: dolarken hizli ve vuramaz", hiz0 + " → " + hiz1, hiz1 > hiz0 * 1.5 && !izin);
		kontrol("BG E: dolum sonrasi +%80 saldiri hizi", sh, Math.abs(sh - 0.8) < 0.01);

		// Bütün evrimler: zırhın görünüşü (kapsül kapağı, kol topu, sırt kanadı)
		hazirla("bosluk_gezgini");
		for (int i = 0; i < 3; i++) evrimle(i);
		c.waitTicks(3);
		int bayrak = s.computeOnServer(sv -> ModelBayraklari.deger(oyuncu(sv)));
		kontrol("BG evrim gorunusu: uc bayrak acik", bayrak, bayrak == 0b111);
		s.runCommand("tp @p 0.5 -60 0.5 200 10");
		c.waitTicks(5);
		c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		c.waitTicks(4);
		c.takeScreenshot("p20-bg-evrimler-onden");
		c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
	}

	// --- Demir Mucit ---------------------------------------------------------------------------------------------------------

	private void demirMucit() {
		// Q: 120 büyü + kalkan; sonraki vuruş 104 + 120 büyü
		hazirla("demir_mucit");
		int a = kukla(0, 6);
		yetenek(0);
		c.waitTicks(15);
		float qK = kayip(a);
		boolean[] q = s.computeOnServer(sv -> new boolean[] {Destek.kalkanKalan(oyuncu(sv), "dm_q") > 0, DemirMucit.bosalmaHazir(durum(sv))});
		saldir(a);
		c.waitTicks(15);
		float vurus = kayip(a) - qK;
		kontrol("DM Q: 120 buyu, kalkan, bosalma hazir", qK, Math.abs(qK - 120) < 1 && q[0] && q[1]);
		kontrol("DM Q: sonraki vurus 104 + 120", vurus, Math.abs(vurus - (DM_SG + 120)) < 1);
		temizle();

		// W: 0,75 sn sonra %45 yavaşlatma, 5 yükte (≈ 2 sn) sersem
		hazirla("demir_mucit");
		int w = kukla(0, 6);
		yetenek(1);
		c.waitTicks(22);
		double yv = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w)));
		c.waitTicks(8);
		f5Ekran("p20-dm-w");
		c.waitTicks(15);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, w)));
		kontrol("DM W: %45 yavaslatma, 5 yukte sersem", yv + " / " + sersem, Math.abs(yv - 0.45) < 0.01 && sersem);
		temizle();

		// E: nişandaki kuklanın ayağından ilerleyen ışın 230; evrilmiş: 1 sn sonra +140
		hazirla("demir_mucit");
		int e = kukla(0, 6);
		yetenek(2);
		c.waitTicks(6);
		f5Ekran("p20-dm-e");
		c.waitTicks(10);
		float eK = kayip(e);
		kontrol("DM E: 230 buyu", eK, Math.abs(eK - 230) < 1);
		temizle();
		hazirla("demir_mucit");
		evrimle(2);
		int e2 = kukla(0, 6);
		yetenek(2);
		c.waitTicks(40);
		float e2K = kayip(e2);
		kontrol("DM E evrimi: 230 + 140 artci", e2K, Math.abs(e2K - 370) < 1);
		temizle();

		// R: 250 ilk vuruş + saniyede 145 (3 vuruş: 685), fırtına sürer; kukla ölünce (katılım) 20 parça
		hazirla("demir_mucit");
		int r = kukla(0, 6);
		yetenek(3);
		c.waitTicks(30);
		f5Ekran("p20-dm-r");
		c.waitTicks(40);
		float rK = kayip(r);
		boolean firtina = s.computeOnServer(sv -> DemirMucit.firtinaVar(durum(sv)));
		kontrol("DM R: 250 + 3 x 145 = 685, firtina suruyor", rK + " / " + firtina, Math.abs(rK - 685) < 1 && firtina);
		int parca = s.computeOnServer(sv -> {
			AbilityManager.ekHasar(oyuncu(sv), kuklaVarlik(sv, r), 5000, Hasar.Tur.GERCEK);
			return YetenekEvrimi.parca(durum(sv));
		});
		kontrol("DM pasif: sampiyon katilimi 20 parca", parca, parca == 20);
		temizle();

		// Bot: 100 parçada evrimi kendisi seçer (sıra: E önce)
		hazirla("demir_mucit");
		int evrilen = s.computeOnServer(sv -> {
			YetenekEvrimi.parcaEkle(durum(sv), 100);
			new DemirMucitBotu().evrimSec(oyuncu(sv), durum(sv));
			return YetenekEvrimi.evrilenler(durum(sv));
		});
		kontrol("DM bot: 100 parcada evrimi kendisi secer (E)", evrilen, evrilen == 0b100);
		s.runCommand("tp @p 0.5 -60 0.5 200 10");
		c.waitTicks(5);
		c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		c.waitTicks(4);
		c.takeScreenshot("p20-dm-onden");
		c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
	}
}
