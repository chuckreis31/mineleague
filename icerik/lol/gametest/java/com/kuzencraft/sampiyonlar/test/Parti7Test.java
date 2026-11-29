package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.BuyuKalkani;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yoldas;
import com.kuzencraft.sampiyonlar.champion.champions.KaraMelek;
import com.kuzencraft.sampiyonlar.champion.champions.KorKesis;
import com.kuzencraft.sampiyonlar.champion.champions.KorKiz;
import com.kuzencraft.sampiyonlar.champion.champions.SerifNisanci;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * 7. parti: Şerif Nişancı (Şerif Nişancı), Kör Keşiş (Kör Keşiş), Kor Kız (Kor Kız), Kara Melek (Kara Melek) ve yeni ortak parçalar
 * ({@code Kanal}, {@code IkiAsamali}, {@code Itme}, {@code Yoldas}, {@code BuyuKalkani}) şampiyonlar üzerinden.
 * Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te
 * güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok: YG 0, bonus SG 0).
 * SG (18. seviye): Şerif Nişancı 126,6; Kör Keşiş 123,8. 1 blok = 56 LoL birimi.
 */
public class Parti7Test extends TestTabani {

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

			serifNisanci();
			korKesis();
			korKiz();
			ayiZiplamaz();
			karaMelek();

			s.runOnServer(Kukla::temizle);
			s.runCommand("kill @e[type=sampiyonlar:yoldas]");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti7-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("7. parti testleri başarısız: " + hatalar);
	}

	// --- Şerif Nişancı ----------------------------------------------------------------------------------------------

	private void serifNisanci() {
		hazirla("serif_nisanci");
		// Q: 0,625 sn sonra delici mermi. İlk isabet 230 + %205 × 126,6 = 489,53; sonraki %60 = 293,72
		int on = kukla(0, 5), arka = kukla(0, 9);
		yetenek(0);
		c.waitTicks(8);
		float qErken = kayip(on);
		c.waitTicks(15);
		float q1 = kayip(on), q2 = kayip(arka);
		kontrol("SN Q: 0,625 sn'den once hasar yok", qErken, qErken < 0.5);
		kontrol("SN Q: ilk isabet 489,53", q1, Math.abs(q1 - 489.53) < 1);
		kontrol("SN Q: ikinci isabet %60 = 293,72", q2, Math.abs(q2 - 293.72) < 1);
		temizle();

		// Pasif: 5 yük, 6. vuruş Kafa Vuruşu: 126,6 + %80 × 126,6 = 227,88
		hazirla("serif_nisanci");
		int p = kukla(0, 6);
		for (int i = 0; i < 5; i++) {
			saldir(p);
			c.waitTicks(4);
		}
		int yuk = s.computeOnServer(sv -> SerifNisanci.yuk(durum(sv)));
		kontrol("SN pasif: 5 vurusta 5 yuk", yuk, yuk == 5);
		s.runOnServer(sv -> kuklaVarlik(sv, p).setHealth(1000));
		saldir(p);
		c.waitTicks(6);
		float kafa = kayip(p);
		int yuk0 = s.computeOnServer(sv -> SerifNisanci.yuk(durum(sv)));
		kontrol("SN pasif: Kafa Vurusu 126,6 + 101,28 = 227,88", kafa, Math.abs(kafa - 227.88) < 1);
		kontrol("SN pasif: yuk sifirlandi", yuk0, yuk0 == 0);
		temizle();

		// W: kapan (kurulu) uzak kuklayı kökler; 1300 menzilden yük harcamadan Kafa Vuruşu: 126,6 + 101,28 + 215 = 442,88
		hazirla("serif_nisanci");
		int uzak = kukla(0, 16); // 16 blok ≈ 896 birim: normal menzil (650) dışı, kapan menzili (1300) içi
		int sarj0 = s.computeOnServer(sv -> SerifNisanci.kapanYuku(durum(sv)));
		kontrol("SN W: 5 kapan yuku (5. derece)", sarj0, sarj0 == 5);
		s.runOnServer(sv -> SerifNisanci.kapanKur(oyuncu(sv), durum(sv), kuklaVarlik(sv, uzak).position(), 0));
		c.waitTicks(3);
		boolean[] kapan = s.computeOnServer(sv -> new boolean[] {KitleKontrol.kokluMu(kuklaVarlik(sv, uzak)),
				SerifNisanci.ozelKafaVurusu(oyuncu(sv), durum(sv), kuklaVarlik(sv, uzak)), SerifNisanci.kapanSayisi(durum(sv)) == 0});
		kontrol("SN W: kapan kokledi ve kalkti", kapan[0] && kapan[2] ? 1 : 0, kapan[0] && kapan[2]);
		kontrol("SN W: ozel Kafa Vurusu hazir", kapan[1] ? 1 : 0, kapan[1]);
		saldir(uzak);
		c.waitTicks(10);
		float kapanKafa = kayip(uzak);
		int yukW = s.computeOnServer(sv -> SerifNisanci.yuk(durum(sv)));
		kontrol("SN W: 16 bloktan Kafa Vurusu 442,88", kapanKafa, Math.abs(kapanKafa - 442.88) < 1);
		kontrol("SN W: yuk harcanmadi (0 kaldi)", yukW, yukW == 0);
		// Kapan tuşla: nişan noktasına kurulur, yük düşer
		s.runCommand("tp @p 0.5 -60 0.5 0 30");
		c.waitTicks(2);
		yetenek(1);
		c.waitTicks(2);
		int[] w = s.computeOnServer(sv -> new int[] {SerifNisanci.kapanSayisi(durum(sv)), SerifNisanci.kapanYuku(durum(sv))});
		kontrol("SN W: tusla kuruldu, yuk 5 -> 4", w[0] * 10 + w[1], w[0] == 1 && w[1] == 4);
		temizle();

		// E: ilk düşmana 280 büyü, %50 yavaşlatma; kendisi ~7 blok geri
		hazirla("serif_nisanci");
		int e = kukla(0, 6);
		yetenek(2);
		c.waitTicks(4);
		double[] eOl = s.computeOnServer(sv -> new double[] {KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, e)),
				SerifNisanci.ozelKafaVurusu(oyuncu(sv), durum(sv), kuklaVarlik(sv, e)) ? 1 : 0});
		c.waitTicks(16);
		float eHasar = kayip(e);
		double z = s.computeOnServer(sv -> oyuncu(sv).getZ());
		kontrol("SN E: 280 buyu", eHasar, Math.abs(eHasar - 280) < 1);
		kontrol("SN E: %50 yavaslatma", eOl[0], Math.abs(eOl[0] - 0.5) < 0.02);
		kontrol("SN E: ag ozel Kafa Vurusu verdi", eOl[1], eOl[1] == 1);
		kontrol("SN E: geri sicradi (z < -4)", z, z < -4);
		temizle();

		// R: 1 sn kanal, sonra 650 fiziksel. Araya giren (çizginin 0,6 blok yanındaki) kukla kurşunu yer
		hazirla("serif_nisanci");
		int hedef = kukla(0, 30), araci = kukla(0.6, 15);
		yetenek(3);
		c.waitTicks(10);
		boolean kanalda = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
		float rErken = kayip(hedef) + kayip(araci);
		f5Ekran("sn-r-kanal");
		c.waitTicks(25);
		float rHedef = kayip(hedef), rAraci = kayip(araci);
		kontrol("SN R: kanal suruyor, henuz hasar yok", rErken, kanalda && rErken < 0.5);
		kontrol("SN R: araya giren kukla 650 aldi", rAraci, Math.abs(rAraci - 650) < 1);
		kontrol("SN R: hedef kurtuldu", rHedef, rHedef < 0.5);
		temizle();
		// Kanal sersemletmeyle kesilir: bekleme 5 sn, hasar yok
		hazirla("serif_nisanci");
		int r2 = kukla(0, 20);
		yetenek(3);
		c.waitTicks(5);
		s.runOnServer(sv -> KitleKontrol.sersemlet(oyuncu(sv), 20));
		c.waitTicks(30);
		float rKes = kayip(r2);
		int rSayac = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("SN R: sersemletme kanali kesti (hasar yok)", rKes, rKes < 0.5);
		kontrol("SN R: kesilince bekleme ~5 sn", rSayac, rSayac > 40 && rSayac <= 100);
		temizle();
	}

	// --- Kör Keşiş ---------------------------------------------------------------------------------------------------

	private void korKesis() {
		hazirla("kor_kesis");
		// Q1: 180 fiziksel + işaret; Q2: atılır, 180 × (1 + eksik can 0,18) = 212,4
		int q = kukla(0, 8);
		yetenek(0);
		c.waitTicks(8);
		float q1 = kayip(q);
		int[] q1Durum = s.computeOnServer(sv -> new int[] {durum(sv).sayaclar[0], KorKesis.akis(durum(sv)), durum(sv).sampiyon.hudAktifSureler(durum(sv))[0]});
		kontrol("KK Q1: 180 fiziksel", q1, Math.abs(q1 - 180) < 1);
		kontrol("KK Q1: tekrar penceresi acik, Hiz Akisi 2", q1Durum[2] * 10 + q1Durum[1], q1Durum[2] > 0 && q1Durum[1] == 2);
		// Bedel aynı tick'te ölçülür (enerji yarım saniyede bir dolar)
		double harcanan = s.computeOnServer(sv -> {
			double once = st(sv).mana;
			AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(0, 0, 0));
			return once - st(sv).mana;
		});
		c.waitTicks(15);
		float q2 = kayip(q) - q1;
		double[] q2Durum = s.computeOnServer(sv -> new double[] {oyuncu(sv).distanceTo(kuklaVarlik(sv, q)), durum(sv).sayaclar[0]});
		kontrol("KK Q2: 180 x 1,18 = 212,4", q2, Math.abs(q2 - 212.4) < 1);
		kontrol("KK Q2: hedefe atildi (< 2,5 blok)", q2Durum[0], q2Durum[0] < 2.5);
		kontrol("KK Q2: 25 enerji (Q1 beklemesi suruyor)", harcanan, Math.abs(harcanan - 25) < 0.01 && q2Durum[1] > 0);
		// Pasif: 2 vuruş 40 + 20 enerji geri verir
		double en1 = vurusEnerjisi(q);
		double en2 = vurusEnerjisi(q);
		kontrol("KK pasif: 1. vurus +40 enerji", en1, Math.abs(en1 - 40) < 0.01);
		kontrol("KK pasif: 2. vurus +20 enerji", en2, Math.abs(en2 - 20) < 0.01);
		temizle();

		// W1: dost kuklaya atılır, ikisine 240 kalkan; W2: %26 her hasardan can çalma
		hazirla("kor_kesis");
		int dost = dostKukla(0, 6);
		yetenek(1);
		c.waitTicks(15);
		double[] wKalkan = s.computeOnServer(sv -> new double[] {Destek.kalkanKalan(kuklaVarlik(sv, dost), "kk_w"),
				Destek.kalkanKalan(oyuncu(sv), "kk_w"), oyuncu(sv).distanceTo(kuklaVarlik(sv, dost))});
		kontrol("KK W1: dosta 240 kalkan", wKalkan[0], Math.abs(wKalkan[0] - 240) < 1);
		kontrol("KK W1: kendine 240 kalkan", wKalkan[1], Math.abs(wKalkan[1] - 240) < 1);
		kontrol("KK W1: dosta atildi", wKalkan[2], wKalkan[2] < 2.5);
		yetenek(1);
		c.waitTicks(1);
		double vamp = s.computeOnServer(sv -> st(sv).bonus("tumCanCalma"));
		kontrol("KK W2: %26 her hasardan can calma", vamp, Math.abs(vamp - 0.26) < 0.001);
		temizle();

		// E1: 135 + %90 × 123,8 = 246,42 büyü; E2: %75 azalan yavaşlatma
		hazirla("kor_kesis");
		int e = kukla(0, 3);
		yetenek(2);
		c.waitTicks(2);
		float e1 = kayip(e);
		kontrol("KK E1: 246,42 buyu", e1, Math.abs(e1 - 246.42) < 1);
		yetenek(2);
		c.waitTicks(2);
		double eYavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, e)));
		kontrol("KK E2: azalan yavaslatma (~%75)", eYavas, eYavas > 0.65 && eYavas <= 0.75);
		temizle();

		// R: yakın kuklayı tekmeler (550); savrulan kukla arkadakine çarpar: havaya kalkar, 550 alır
		hazirla("kor_kesis");
		int a = kukla(0, 2.5), b = kukla(0, 9);
		yetenek(3);
		c.waitTicks(3);
		f5Ekran("kk-r-tekme");
		c.waitTicks(10);
		boolean bHavada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, b)) || kayip(sv, b) > 0);
		c.waitTicks(10);
		float ra = kayip(a), rb = kayip(b);
		double aZ = s.computeOnServer(sv -> kuklaVarlik(sv, a).getZ());
		kontrol("KK R: tekmelenen 550", ra, Math.abs(ra - 550) < 1);
		kontrol("KK R: tekmelenen savruldu (z > 8)", aZ, aZ > 8);
		kontrol("KK R: carpilan 550 ve havada", rb, Math.abs(rb - 550) < 1 && bHavada);
		temizle();
	}

	// --- Kor Kız -----------------------------------------------------------------------------------------------------

	private void korKiz() {
		hazirla("kor_kiz");
		// Q: 260 büyü; Piromani 4 yükle sersemletir
		int q = kukla(0, 6);
		s.runOnServer(sv -> KorKiz.piromaniAyarla(durum(sv), 4));
		yetenek(0);
		c.waitTicks(8);
		float qHasar = kayip(q);
		boolean[] qDurum = s.computeOnServer(sv -> new boolean[] {KitleKontrol.sersemMi(kuklaVarlik(sv, q)), KorKiz.piromani(durum(sv)) == 0});
		kontrol("KZ Q: 260 buyu", qHasar, Math.abs(qHasar - 260) < 1);
		kontrol("KZ pasif: 4 yukle sersemletti, yuk sifirlandi", qDurum[0] && qDurum[1] ? 1 : 0, qDurum[0] && qDurum[1]);
		temizle();

		// W: konideki kukla 230, yandaki (90°) kalmaz; yük 0 → 1
		hazirla("kor_kiz");
		int on = kukla(0, 5), yan = kukla(5, 0.5);
		yetenek(1);
		c.waitTicks(3);
		float wOn = kayip(on), wYan = kayip(yan);
		int wYuk = s.computeOnServer(sv -> KorKiz.piromani(durum(sv)));
		kontrol("KZ W: konide 230", wOn, Math.abs(wOn - 230) < 1);
		kontrol("KZ W: yandaki vurulmadi", wYan, wYan < 0.5);
		kontrol("KZ pasif: yuk 1", wYuk, wYuk == 1);
		temizle();

		// E: kendine 200 kalkan; kalkanlıya vuran zombi 65 büyü yansıması alır (vanilla: 65 / 30 = 2,17)
		hazirla("kor_kiz");
		yetenek(2);
		c.waitTicks(2);
		double eKalkan = s.computeOnServer(sv -> (double) Destek.kalkanKalan(oyuncu(sv), "kz_e"));
		double eHiz = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		kontrol("KZ E: 200 kalkan", eKalkan, Math.abs(eKalkan - 200) < 1);
		kontrol("KZ E: sonen hareket hizi (%50)", eHiz, Math.abs(eHiz - 0.5) < 0.01);
		float zombiKayip = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Zombie zb = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
			zb.snapTo(p.getX(), p.getY(), p.getZ() + 1.2, 180, 0);
			zb.setNoAi(true);
			p.level().addFreshEntity(zb);
			float once = zb.getHealth();
			zb.doHurtTarget(p.level(), p);
			zb.doHurtTarget(p.level(), p); // ikinci vuruş yansımaz (her düşmana bir kez)
			float kayip = once - zb.getHealth();
			zb.discard();
			return kayip;
		});
		kontrol("KZ E: saldiran zombi bir kez 65/30 = 2,17 aldi", zombiKayip, Math.abs(zombiKayip - 65 / 30.0) < 0.05);
		temizle();

		// R: nişan noktasına ayı iner: 400 büyü; ayı 4100 canla savaşır, yanma aurası ve vuruşlarıyla hasar sürer
		hazirla("kor_kiz");
		int r = kukla(0, 8);
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(8);
		float rHasar = kayip(r);
		double ayiCan = s.computeOnServer(sv -> {
			Yoldas y = KorKiz.ayi(durum(sv));
			return y == null ? -1 : (double) y.getMaxHealth();
		});
		kontrol("KZ R: inis 400 buyu (+ aura ve ilk pence)", rHasar, rHasar >= 399 && rHasar < 480);
		kontrol("KZ R: ayi 4100 canla cikti", ayiCan, Math.abs(ayiCan - 4100) < 1);
		f5Ekran("kz-r-ayi");
		c.waitTicks(40);
		float rSonra = kayip(r) - rHasar;
		kontrol("KZ R: ayi 2 sn'de hasar vermeye devam etti", rSonra, rSonra > 60);
		// Tekrar bas: ayı öfkelenmez ama emre uyar; Piromani'li yetenek ayıyı öfkelendirir
		s.runOnServer(sv -> {
			KorKiz.piromaniAyarla(durum(sv), 4);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
		});
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		c.waitTicks(2);
		yetenek(0);
		c.waitTicks(8);
		boolean ofke = s.computeOnServer(sv -> KorKiz.ayi(durum(sv)) != null && KorKiz.ayi(durum(sv)).ofkeli());
		kontrol("KZ R: Piromani sersemletince ayi ofkelendi", ofke ? 1 : 0, ofke);
		ekran("kz-ayi-ofke");
		temizle();
		s.runCommand("kill @e[type=sampiyonlar:yoldas]");
	}

	/**
	 * Ayı (ortak {@link Yoldas}) hasar alınca yerinde kalır: yetenek, otomatik saldırı, LoL birimi (kukla) ve vanilla
	 * yaratık (zombi) vuruşlarından sonra 12 tick boyunca sunucuda ve istemcide dikey sıçrama / yatay kayma ölçülür.
	 * Ayının vurduğu düşman da zıplamaz (yetenek hasarında vanilla geri tepme kapalı: LivingEntityHasarMixin).
	 */
	private void ayiZiplamaz() {
		hazirla("kor_kiz");
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(10);
		// Oyuncuyu ayının yanına al: ayı sahibine yürümesin, yerinde dursun
		s.runOnServer(sv -> {
			Yoldas y = KorKiz.ayi(durum(sv));
			if (y != null) oyuncu(sv).teleportTo(y.getX() + 2.5, y.getY(), y.getZ());
		});
		c.waitTicks(30);
		int dost = s.computeOnServer(sv -> {
			Yoldas y = KorKiz.ayi(durum(sv));
			return Kukla.koy(sv.overworld(), y.position().add(-2.5, 0, 0), 90, Takimlar.MAVI, true).getId();
		});
		// Ayı durulana kadar bekle (çağrılınca yürüyüp sahibinin yanına gelir)
		double[] onceki = {Double.NaN, 0, 0};
		for (int i = 0; i < 60; i++) {
			c.waitTicks(2);
			double[] k = s.computeOnServer(sv -> {
				Yoldas y = KorKiz.ayi(durum(sv));
				return new double[] {y.getX(), y.getY(), y.getZ()};
			});
			boolean durdu = Math.abs(k[0] - onceki[0]) + Math.abs(k[1] - onceki[1]) + Math.abs(k[2] - onceki[2]) < 0.001;
			System.arraycopy(k, 0, onceki, 0, 3);
			if (durdu) break;
		}
		String[] kaynaklar = {"yetenek", "otomatik", "kukla", "zombi"};
		for (String kaynak : kaynaklar) {
			for (int tekrar = 0; tekrar < 3; tekrar++) {
				double[] once = s.computeOnServer(sv -> {
					Yoldas y = KorKiz.ayi(durum(sv));
					y.setHealth(y.getMaxHealth());
					double[] o = {y.getX(), y.getY(), y.getZ(), 0};
					ServerPlayer p = oyuncu(sv);
					switch (kaynak) {
						case "yetenek" -> Hasar.yetenek(p, y, 50, Hasar.Tur.BUYU);
						case "otomatik" -> Hasar.ver(p, y, 50, Hasar.Tur.FIZIKSEL, true);
						case "kukla" -> Hasar.birimden((Kukla) kuklaVarlik(sv, dost), y, 50, false);
						default -> {
							Zombie zb = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
							zb.snapTo(y.getX() - 1.5, y.getY(), y.getZ(), -90, 0);
							zb.setNoAi(true);
							p.level().addFreshEntity(zb);
							zb.doHurtTarget(p.level(), y);
							zb.discard();
						}
					}
					o[3] = y.getMaxHealth() - y.getHealth();
					return o;
				});
				double istemciY0 = c.computeOnClient(mc -> istemciAyiY(mc));
				double yukselme = 0, kayma = 0, istemciYukselme = 0;
				for (int t = 0; t < 12; t++) {
					c.waitTicks(1);
					double[] simdi = s.computeOnServer(sv -> {
						Yoldas y = KorKiz.ayi(durum(sv));
						return new double[] {y.getX(), y.getY(), y.getZ()};
					});
					yukselme = Math.max(yukselme, simdi[1] - once[1]);
					kayma = Math.max(kayma, Math.hypot(simdi[0] - once[0], simdi[2] - once[2]));
					double iy = c.computeOnClient(mc -> istemciAyiY(mc));
					istemciYukselme = Math.max(istemciYukselme, iy - istemciY0);
				}
				String ad = "KZ ayi: " + kaynak + " hasari (" + (tekrar + 1) + ") ";
				kontrol(ad + "aldi", once[3], once[3] > 0);
				kontrol(ad + "sonra ziplamadi (sunucu)", yukselme, yukselme < 0.05);
				kontrol(ad + "sonra ziplamadi (istemci)", istemciYukselme, istemciYukselme < 0.05);
				kontrol(ad + "sonra itilmedi", kayma, kayma < 0.05);
			}
		}
		// Ayının vurduğu hedef zıplamaz (oyuncudaki şikâyet): pençe ve yanma aurası yetenek yolundan (procHasar) gider;
		// vanilla geri tepmesi yerdeki şampiyonu her vuruşta 0,4 yukarı atıyordu. Geri tepme direnci 0 olan düşman kukla
		// şampiyon oyuncunun yerine geçer.
		double[] hedefIlk = s.computeOnServer(sv -> {
			Yoldas y = KorKiz.ayi(durum(sv));
			Kukla k = Kukla.koy(sv.overworld(), y.position().add(0, 0, 2.5), 180, Takimlar.KIRMIZI, false);
			k.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
			return new double[] {k.getId(), k.getX(), k.getY(), k.getZ()};
		});
		int hedef = (int) hedefIlk[0];
		double hedefYukselme = 0, hedefKayma = 0;
		for (int t = 0; t < 50; t++) {
			c.waitTicks(1);
			double[] k = s.computeOnServer(sv -> {
				LivingEntity e = kuklaVarlik(sv, hedef);
				return new double[] {e.getX(), e.getY(), e.getZ()};
			});
			hedefYukselme = Math.max(hedefYukselme, k[1] - hedefIlk[2]);
			hedefKayma = Math.max(hedefKayma, Math.hypot(k[0] - hedefIlk[1], k[2] - hedefIlk[3]));
		}
		float hedefKayip = kayip(hedef);
		kontrol("KZ ayi: yakindaki dusmana vurdu (pence + aura)", hedefKayip, hedefKayip > 50);
		kontrol("KZ ayi: vurdugu dusman ziplamadi", hedefYukselme, hedefYukselme < 0.05);
		kontrol("KZ ayi: vurdugu dusman itilmedi", hedefKayma, hedefKayma < 0.05);
		s.runOnServer(sv -> kuklaVarlik(sv, hedef).discard());
		c.waitTicks(2);
		// Kendi yürüyüşü bozulmadı: sahibi uzaklaşınca peşinden gelir
		double[] yurume = s.computeOnServer(sv -> {
			Yoldas y = KorKiz.ayi(durum(sv));
			double[] o = {y.getX(), y.getZ()};
			oyuncu(sv).teleportTo(y.getX() + 10, y.getY(), y.getZ());
			return o;
		});
		c.waitTicks(30);
		double yurunen = s.computeOnServer(sv -> {
			Yoldas y = KorKiz.ayi(durum(sv));
			return Math.hypot(y.getX() - yurume[0], y.getZ() - yurume[1]);
		});
		kontrol("KZ ayi: sahibinin pesinden yurudu", yurunen, yurunen > 1.5);
		temizle();
		s.runCommand("kill @e[type=sampiyonlar:yoldas]");
	}

	private static double istemciAyiY(net.minecraft.client.Minecraft mc) {
		if (mc.level == null) return 0;
		for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof Yoldas) return e.getY();
		}
		return 0;
	}

	// --- Kara Melek ----------------------------------------------------------------------------------------------------

	private void karaMelek() {
		hazirla("kara_melek");
		// Q: 300 büyü, 3 sn kök; pasif: %18 = 54 iyileşme
		int q = kukla(0, 7);
		s.runOnServer(sv -> oyuncu(sv).setHealth(1000));
		yetenek(0);
		c.waitTicks(12);
		float qHasar = kayip(q);
		double[] qDurum = s.computeOnServer(sv -> new double[] {KitleKontrol.kokluMu(kuklaVarlik(sv, q)) ? 1 : 0, oyuncu(sv).getHealth()});
		kontrol("KM Q: 300 buyu", qHasar, Math.abs(qHasar - 300) < 1);
		kontrol("KM Q: koklendi", qDurum[0], qDurum[0] == 1);
		kontrol("KM pasif: %18 = 54 iyilesti", qDurum[1], qDurum[1] >= 1053 && qDurum[1] <= 1058); // + 12 tick can yenilenmesi (Moonrise ile bir tick fazla)
		c.waitTicks(55);
		boolean kokBitti = s.computeOnServer(sv -> !KitleKontrol.kokluMu(kuklaVarlik(sv, q)));
		kontrol("KM Q: 3 sn sonra kok bitti", kokBitti ? 1 : 0, kokBitti);
		temizle();

		// W: 5 sn havuz, 10 tık × 35 (eksik canla artar) ≥ 350; pasif W beklemesini kısaltır
		hazirla("kara_melek");
		int w = kukla(0, 8);
		s.runCommand("tp @p 0.5 -60 0.5 0 11");
		c.waitTicks(2);
		yetenek(1);
		c.waitTicks(30);
		f5Ekran("km-w-havuz");
		c.waitTicks(80);
		float wHasar = kayip(w);
		// Her tık 35 × (1 + eksik can oranı); kukla 1000 candan: 10 tık toplamı 410,60
		kontrol("KM W: 10 tik, eksik canla artan = 410,60", wHasar, Math.abs(wHasar - 410.6) < 1);
		temizle();

		// E: dosta 320 büyü kalkanı; sersemletme işlemez, büyü hasarını emer, fiziksel geçer
		hazirla("kara_melek");
		int dost = dostKukla(0, 5);
		yetenek(2);
		c.waitTicks(2);
		double[] e = s.computeOnServer(sv -> {
			LivingEntity k = kuklaVarlik(sv, dost);
			double kalan = BuyuKalkani.kalan(k);
			KitleKontrol.sersemlet(k, 40);
			boolean sersem = KitleKontrol.sersemMi(k);
			float once = k.getHealth();
			Hasar.yetenek(oyuncu(sv), k, 100, Hasar.Tur.BUYU);
			float buyuKayip = once - k.getHealth();
			Hasar.yetenek(oyuncu(sv), k, 50, Hasar.Tur.FIZIKSEL);
			float fizKayip = once - buyuKayip - k.getHealth();
			return new double[] {kalan, sersem ? 1 : 0, buyuKayip, BuyuKalkani.kalan(k), fizKayip};
		});
		kontrol("KM E: 320 buyu kalkani", e[0], Math.abs(e[0] - 320) < 1);
		kontrol("KM E: sersemletme islemedi", e[1], e[1] == 0);
		kontrol("KM E: 100 buyu emildi (kalan 220)", e[2], e[2] < 0.5 && Math.abs(e[3] - 220) < 1);
		kontrol("KM E: fiziksel gecti (50)", e[4], Math.abs(e[4] - 50) < 1);
		f5Ekran("km-e-kalkan");
		temizle();

		// R: yakındaki iki kukla 350 + zincir; biri 625 dışına çıkınca kopar. 3 sn sonra kalan: +350 ve sersemler
		hazirla("kara_melek");
		int yakin = kukla(2, 4), kacan = kukla(-2, 4);
		yetenek(3);
		c.waitTicks(3);
		int zincir = s.computeOnServer(sv -> KaraMelek.zincirSayisi(durum(sv)));
		float r1 = kayip(yakin);
		kontrol("KM R: iki zincir", zincir, zincir == 2);
		kontrol("KM R: ilk hasar 350", r1, Math.abs(r1 - 350) < 1);
		f5Ekran("km-r-zincir");
		s.runOnServer(sv -> kuklaVarlik(sv, kacan).teleportTo(-2, -60, 20));
		c.waitTicks(62);
		float rYakin = kayip(yakin), rKacan = kayip(kacan);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, yakin)));
		kontrol("KM R: zincirli kalan 700 aldi ve sersemledi", rYakin, Math.abs(rYakin - 700) < 1 && sersem);
		kontrol("KM R: kacan sadece 350", rKacan, Math.abs(rKacan - 350) < 1);
		temizle();
	}

	

	/** Yakın dövüş vuruşu anında işlenir: kazanılan enerji aynı tick'te ölçülür. */
	private double vurusEnerjisi(int id) {
		return s.computeOnServer(sv -> {
			st(sv).mana = 0;
			st(sv).sonrakiSaldiri = 0;
			OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, id));
			return st(sv).mana;
		});
	}

	protected void f5Ekran(String ad) {
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		ekran(ad);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	private void ekran(String ad) {
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("parti7-" + ad);
	}

	protected float kayip(int id) {
		return s.computeOnServer(sv -> kayip(sv, id));
	}
}
