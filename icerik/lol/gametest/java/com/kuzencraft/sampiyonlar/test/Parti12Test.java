package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.KaliciYuk;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.DeliHekim;
import com.kuzencraft.sampiyonlar.champion.champions.DoymazCanavar;
import com.kuzencraft.sampiyonlar.champion.champions.KumBilgesi;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * 12. parti: Kum Bilgesi (Kum Bilgesi), Doymaz Canavar (Doymaz Canavar), Deli Hekim (Deli Hekim). Hedefler antrenman kuklası (1000 can,
 * 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu
 * (dereceler en üstte, eşya yok: YG 0, bonus SG 0, kritik 0). 1 blok = 56 LoL birimi.
 * SG (18): Kum Bilgesi 67 + 4×17 = 135; Doymaz Canavar 69 + 4,2×17 = 140,4; Deli Hekim 61 + 2,5×17 = 103,5 (+Künt Darbe pasifi
 * azami canın %3,2'si). Can (18): Kum Bilgesi 650 + 104×17 = 2418; Doymaz Canavar 644 + 94×17 = 2242; Deli Hekim 640 + 103×17 = 2391.
 */
public class Parti12Test extends TestTabani {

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

			kumBilgesi();
			doymazCanavar();
			deliHekim();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> KaliciYuk.hepsiniTemizle(List.of(oyuncu(sv))));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti12-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("12. parti testleri başarısız: " + hatalar);
	}

	// --- Kum Bilgesi ----------------------------------------------------------------------------------------------------------

	private void kumBilgesi() {
		hazirla("kum_bilgesi");
		double[] temel = s.computeOnServer(sv -> new double[] {st(sv).ad(), st(sv).bonus("canCalma"), st(sv).maxCan()});
		kontrol("KB: 18. seviye SG 135", temel[0], Math.abs(temel[0] - 135) < 0.01);
		kontrol("KB pasif: %20 can calma (18. seviye)", temel[1], Math.abs(temel[1] - 0.2) < 1.0E-6);
		kontrol("KB: 18. seviye can 2418", temel[2], Math.abs(temel[2] - 2418) < 0.01);

		// Q: sonraki vuruş 135 + 110 (+0 yük); yük 50 → +50
		int k = kukla(0, 2);
		s.runOnServer(sv -> KaliciYuk.ayarla(oyuncu(sv), "kum_bilgesi.q", 0));
		yetenek(0);
		saldir(k);
		c.waitTicks(3);
		float q1 = kayip(k);
		kontrol("KB Q: vurus 135 + 110 = 245", q1, Math.abs(q1 - 245) < 1);
		temizle();
		hazirla("kum_bilgesi");
		k = kukla(0, 2);
		s.runOnServer(sv -> KaliciYuk.ayarla(oyuncu(sv), "kum_bilgesi.q", 50));
		yetenek(0);
		saldir(k);
		c.waitTicks(3);
		float q2 = kayip(k);
		kontrol("KB Q: 50 yukle 295", q2, Math.abs(q2 - 295) < 1);
		// Q'lu vuruşla öldürmek (kukla şampiyon sayılır): +10 yük
		sifirla();
		int kk = k;
		s.runOnServer(sv -> kuklaVarlik(sv, kk).setHealth(100));
		yetenek(0);
		saldir(k);
		c.waitTicks(3);
		int yuk = s.computeOnServer(sv -> KumBilgesi.yuk(oyuncu(sv)));
		kontrol("KB Q: sampiyon oldurunce +10 yuk (50 -> 60)", yuk, yuk == 60);
		// Yük ölünce kaybolmaz (copyOnDeath ile korunur); MacBasiTest maç başında sıfırlandığını ölçer
		temizle();

		// W: hedef 5 sn yavaşlar; %35'ten saniyede +%15 (5. derece): 2 sn'de %65, 4 sn'de %95
		hazirla("kum_bilgesi");
		int w = kukla(0, 6);
		yetenek(1);
		c.waitTicks(2);
		double w0 = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w)));
		c.waitTicks(39);
		double w2 = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w)));
		c.waitTicks(40);
		double w4 = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, w)));
		kontrol("KB W: baslangic %35", w0, Math.abs(w0 - 0.35) < 0.001);
		kontrol("KB W: 2 sn sonra %65", w2, Math.abs(w2 - 0.65) < 0.001);
		kontrol("KB W: 4 sn sonra %95 (tavan)", w4, Math.abs(w4 - 0.95) < 0.001);
		temizle();

		// E: 0,264 sn sonra 170; sonra 5 sn saniyede 34 → toplam 340
		hazirla("kum_bilgesi");
		int e = kukla(0, 6);
		s.runCommand("tp @p 0.5 -60 0.5 0 15");
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(10);
		float e1 = kayip(e);
		c.waitTicks(110);
		float e2 = kayip(e);
		kontrol("KB E: ilk vurus 170", e1, Math.abs(e1 - 170) < 1);
		kontrol("KB E: toplam 170 + 5 x 34 = 340", e2, Math.abs(e2 - 340) < 1);
		temizle();

		// R: +600 can, +70 zırh, %40 boy; 0,5 sn'de bir azami canın %2,5'i (1000 → 25); Q beklemesi yarıya (3,5 → 1,75 sn)
		hazirla("kum_bilgesi");
		int r = kukla(0, 3);
		double zirhOnce = s.computeOnServer(sv -> st(sv).zirh());
		yetenek(3);
		c.waitTicks(2);
		double[] rr = s.computeOnServer(sv -> new double[] {st(sv).maxCan(), st(sv).zirh() - zirhOnce,
				oyuncu(sv).getAttributeValue(Attributes.SCALE), KumBilgesi.ofkeKalan(durum(sv))});
		kontrol("KB R: azami can 2418 + 600", rr[0], Math.abs(rr[0] - 3018) < 0.01);
		kontrol("KB R: +70 zirh", rr[1], Math.abs(rr[1] - 70) < 0.01);
		kontrol("KB R: boy x1,4", rr[2], Math.abs(rr[2] - 1.4) < 0.01);
		c.waitTicks(38); // 40 tick: 4 vuruş
		float r1 = kayip(r);
		kontrol("KB R: 2 sn'de 4 x 25 = 100", r1, Math.abs(r1 - 100) < 1);
		yetenek(0);
		int qb = s.computeOnServer(sv -> durum(sv).sayaclar[0]);
		kontrol("KB R: Q beklemesi yariya (35 tick)", qb, qb == 35);
		f5Ekran("kum-r");
		temizle();
	}

	// --- Doymaz Canavar -------------------------------------------------------------------------------------------------------

	private void doymazCanavar() {
		hazirla("doymaz_canavar");
		double ad = s.computeOnServer(sv -> st(sv).ad());
		kontrol("DC: 18. seviye SG 140,4", ad, Math.abs(ad - 140.4) < 0.01);

		// Q: 0,627 sn sonra 300 büyü, havaya kaldırma, %60 yavaşlatma; dışarıdaki kukla etkilenmez
		int q = kukla(0, 6), disari = kukla(4, 6);
		s.runCommand("tp @p 0.5 -60 0.5 0 15");
		c.waitTicks(2);
		yetenek(0);
		c.waitTicks(8);
		float qErken = kayip(q);
		boolean havada = false;
		for (int i = 0; i < 10 && !havada; i++) {
			c.waitTicks(1);
			havada = s.computeOnServer(sv -> KitleKontrol.havadaMi(kuklaVarlik(sv, q)));
		}
		float q1 = kayip(q), qd = kayip(disari);
		double qYavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, q)));
		kontrol("DC Q: gecikmede hasar yok", qErken, qErken < 0.5);
		kontrol("DC Q: 300 buyu + havada", q1, Math.abs(q1 - 300) < 1 && havada);
		kontrol("DC Q: %60 yavaslatma", qYavas, Math.abs(qYavas - 0.6) < 0.001);
		kontrol("DC Q: alan disi kukla 0", qd, qd < 0.5);
		temizle();

		// W: yarım saniye sonra koni: 280 büyü + susturma; koninin dışı (80 derece yanda) etkilenmez
		hazirla("doymaz_canavar");
		int w = kukla(1, 6), yan = kukla(6, 1);
		yetenek(1);
		c.waitTicks(5);
		float wErken = kayip(w);
		c.waitTicks(8);
		float w1 = kayip(w), wy = kayip(yan);
		boolean sus = s.computeOnServer(sv -> KitleKontrol.susturulduMu(kuklaVarlik(sv, w)));
		kontrol("DC W: yarim saniye once hasar yok", wErken, wErken < 0.5);
		kontrol("DC W: konideki kukla 280 + susturma", w1, Math.abs(w1 - 280) < 1 && sus);
		kontrol("DC W: koni disi kukla 0", wy, wy < 0.5);
		temizle();

		// E: vuruş 140,4 + diken 110 + azami canın %3,9'u (39) = 289,4; arkadaki kukla yalnız diken (149)
		hazirla("doymaz_canavar");
		int e = kukla(0, 2), arka = kukla(0, 7);
		yetenek(2);
		saldir(e);
		c.waitTicks(3);
		float e1 = kayip(e), ea = kayip(arka);
		double eYavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, arka)));
		kontrol("DC E: hedef 140,4 + 149 = 289,4", e1, Math.abs(e1 - 289.4) < 1);
		kontrol("DC E: arkadaki kukla diken 149", ea, Math.abs(ea - 149) < 1);
		kontrol("DC E: diken yavaslatmasi (azalan, <= %50)", eYavas, eYavas > 0.4 && eYavas <= 0.5);
		temizle();

		// R: 650 gerçek; öldürürse yığın: +160 can, boy +%10, menzil +7,7
		hazirla("doymaz_canavar");
		s.runOnServer(sv -> KaliciYuk.sil(oyuncu(sv), "doymaz_canavar."));
		int r = kukla(0, 2.5);
		yetenek(3);
		c.waitTicks(2);
		float r1 = kayip(r);
		kontrol("DC R: sampiyona 650 gercek", r1, Math.abs(r1 - 650) < 1);
		sifirla();
		s.runOnServer(sv -> kuklaVarlik(sv, r).setHealth(100));
		yetenek(3);
		c.waitTicks(3);
		double[] yig = s.computeOnServer(sv -> new double[] {DoymazCanavar.yigin(oyuncu(sv)), st(sv).maxCan(),
				oyuncu(sv).getAttributeValue(Attributes.SCALE)});
		kontrol("DC R: oldurunce 1 yigin", yig[0], yig[0] == 1);
		kontrol("DC R: azami can 2242 + 160", yig[1], Math.abs(yig[1] - 2402) < 0.01);
		kontrol("DC R: boy x1,1", yig[2], Math.abs(yig[2] - 1.1) < 0.01);
		f5Ekran("dc-r-buyume");
		s.runOnServer(sv -> KaliciYuk.sil(oyuncu(sv), "doymaz_canavar."));
		temizle();
	}

	// --- Deli Hekim -----------------------------------------------------------------------------------------------------------

	private void deliHekim() {
		hazirla("deli_hekim");
		double[] temel = s.computeOnServer(sv -> new double[] {st(sv).maxCan(), st(sv).ad(), st(sv).maxMana(), st(sv).bonus("canYenilemeDuz")});
		kontrol("DH: 18. seviye can 2391", temel[0], Math.abs(temel[0] - 2391) < 0.01);
		kontrol("DH: SG 103,5 + %3,2 x 2391 = 180,0", temel[1], Math.abs(temel[1] - (103.5 + 0.032 * 2391)) < 0.01);
		kontrol("DH: mana yok", temel[2], temel[2] == 0);
		kontrol("DH pasif: 5 sn'de azami canin %2,3'u", temel[3], Math.abs(temel[3] - 0.023 * 2391) < 0.01);

		// Q: 90 can bedeli; kukla mevcut canının %30'u (300); şampiyon isabeti bedeli tamamen geri verir; %40 yavaşlatma
		int q = kukla(0, 8);
		yetenek(0);
		c.waitTicks(1);
		float bedelSonrasi = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth() - oyuncu(sv).getHealth());
		c.waitTicks(10);
		float q1 = kayip(q);
		double[] qq = s.computeOnServer(sv -> new double[] {oyuncu(sv).getMaxHealth() - oyuncu(sv).getHealth(),
				KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, q))});
		kontrol("DH Q: 90 can bedeli kesildi (yarim saniyelik yenilenme payi ~7)", bedelSonrasi, Math.abs(bedelSonrasi - 90) < 8);
		kontrol("DH Q: kukla %30 mevcut can = 300", q1, Math.abs(q1 - 300) < 1);
		kontrol("DH Q: sampiyona isabet bedeli geri verdi", qq[0], qq[0] < 1);
		kontrol("DH Q: %40 yavaslatma", qq[1], Math.abs(qq[1] - 0.4) < 0.001);
		temizle();
		// Can yetmezse kullanılamaz
		hazirla("deli_hekim");
		s.runOnServer(sv -> oyuncu(sv).setHealth(50));
		yetenek(0);
		int qb = s.computeOnServer(sv -> durum(sv).sayaclar[0]);
		kontrol("DH Q: 50 canla (bedel 90) kullanilamaz", qb, qb == 0);

		// W: %8 mevcut can; aldığı hasarın %95'i gri can; tekrar basınca 80 büyü ve (şampiyon vurdu) grinin tamamı iyileşir
		hazirla("deli_hekim");
		int w = kukla(2, 0);
		float wOnce = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		yetenek(1);
		c.waitTicks(1);
		float wBedel = wOnce - s.computeOnServer(sv -> oyuncu(sv).getHealth());
		// 2 tick'te 100 hasar ver (kukla adına), alınan kadarının %95'i gri olmalı
		float[] alinan = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			float once = p.getHealth();
			com.kuzencraft.sampiyonlar.stat.Hasar.birimden((net.minecraft.world.entity.Mob) kuklaVarlik(sv, w), p, 100, true);
			return new float[] {once - p.getHealth(), (float) DeliHekim.gri(durum(sv))};
		});
		c.waitTicks(10);
		float wTik = kayip(w);
		float canOnce = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		yetenek(1); // tekrar bas
		c.waitTicks(1);
		float canSonra = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		float wToplam = kayip(w);
		kontrol("DH W: bedel mevcut canin %8'i (191,3; 1 tick yenilenme payi ~7)", wBedel, Math.abs(wBedel - wOnce * 0.08F) < 8);
		kontrol("DH W: alinan hasarin %95'i gri can (alinan " + alinan[0] + ")", alinan[1], alinan[0] > 0 && Math.abs(alinan[1] - alinan[0] * 0.95) < 0.5);
		kontrol("DH W: 0,25 sn'de 20 (11 tick: 2 vurus = 40)", wTik, Math.abs(wTik - 40) < 1);
		kontrol("DH W: patlama 80 (toplam 120)", wToplam, Math.abs(wToplam - 120) < 1);
		kontrol("DH W: grinin tamami iyilesti (yenilenme payi ~7)", canSonra - canOnce, Math.abs((canSonra - canOnce) - alinan[1]) < 8);
		temizle();

		// E: 70 can bedeli; tam canla (bedel sonrası eksik ~%3) vuruş 180 + 45..63 arası
		hazirla("deli_hekim");
		int e = kukla(0, 2);
		yetenek(2);
		c.waitTicks(1);
		double eksik = s.computeOnServer(sv -> 1 - oyuncu(sv).getHealth() / oyuncu(sv).getMaxHealth());
		saldir(e);
		c.waitTicks(3);
		float e1 = kayip(e);
		double beklenen = 103.5 + 0.032 * 2391 + 45 + 18 * eksik;
		kontrol("DH E: vurus + eksik cana gore ek (" + String.format("%.1f", beklenen) + ")", e1, Math.abs(e1 - beklenen) < 1);
		temizle();

		// R: yarı canla: eksik canın %25'i azami can, %35 hız; 10 sn'de azami canın %60'ı yenilenir
		hazirla("deli_hekim");
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() / 2));
		yetenek(3);
		c.waitTicks(3);
		double[] rr = s.computeOnServer(sv -> new double[] {oyuncu(sv).getMaxHealth(), st(sv).bonus("hareket")});
		kontrol("DH R: azami can 2391 + 1195,5 x %25", rr[0], Math.abs(rr[0] - (2391 + 1195.5 * 0.25)) < 1);
		kontrol("DH R: %35 hareket hizi", rr[1], Math.abs(rr[1] - 0.35) < 0.001);

		// Pasif: ilk sersemletme savuşturulur (mevcut canın %4'ü gider, kap düşer), ikincisi tutar; kabı almak iyileştirir
		hazirla("deli_hekim");
		float[] pas = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			float once = p.getHealth();
			KitleKontrol.sersemlet(p, 20);
			return new float[] {KitleKontrol.sersemMi(p) ? 1 : 0, once - p.getHealth(), DeliHekim.kap(durum(sv)) == null ? 0 : 1,
					DeliHekim.pasifBeklemesi(durum(sv)), once};
		});
		kontrol("DH pasif: ilk sersemletme savusturuldu", pas[0], pas[0] == 0);
		kontrol("DH pasif: mevcut canin %4'u gitti", pas[1], Math.abs(pas[1] - pas[4] * 0.04F) < 1);
		kontrol("DH pasif: kap dustu, bekleme basladi (18. seviye 15 sn)", pas[3], pas[2] == 1 && pas[3] == 300);
		boolean ikinci = s.computeOnServer(sv -> {
			KitleKontrol.sersemlet(oyuncu(sv), 20);
			return KitleKontrol.sersemMi(oyuncu(sv));
		});
		kontrol("DH pasif: ikinci sersemletme tutar", ikinci ? 1 : 0, ikinci);
		c.waitTicks(22);
		Vec3 kap = s.computeOnServer(sv -> DeliHekim.kap(durum(sv)));
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() / 2)); // iyileşme tam can sınırına takılmasın
		float kapOnce = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		s.runCommand("tp @p " + kap.x + " " + kap.y + " " + kap.z);
		c.waitTicks(3);
		float[] kapSonra = s.computeOnServer(sv -> new float[] {oyuncu(sv).getHealth(), DeliHekim.kap(durum(sv)) == null ? 0 : 1,
				DeliHekim.pasifBeklemesi(durum(sv))});
		kontrol("DH pasif: kap alindi, azami canin %4'u iyilesti", kapSonra[0] - kapOnce,
				kapSonra[1] == 0 && kapSonra[0] - kapOnce >= 2391 * 0.04F - 1);
		kontrol("DH pasif: kap beklemeyi 15 sn kisaltti", kapSonra[2], kapSonra[2] == 0);
		temizle();
	}

	
	private void sifirla() {
		s.runOnServer(sv -> {
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			st(sv).mana = st(sv).maxMana();
			st(sv).sonrakiSaldiri = 0;
		});
	}
}
