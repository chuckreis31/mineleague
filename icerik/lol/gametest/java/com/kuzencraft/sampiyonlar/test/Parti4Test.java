package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Lanet;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.HancerDansci;
import com.kuzencraft.sampiyonlar.champion.champions.LanetliMumya;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.Vec3;

/**
 * 4. parti: Hançer Dansçısı (Hançer Dansçısı) ve Lanetli Mumya (Lanetli Mumya). Hedefler antrenman kuklası (1000 can, 0 zırh / büyü
 * direnci: LoL hasarı olduğu gibi düşer). Oyuncu mavi takımda, (0, -60, 0)'da güneye (+Z) bakar; seviye 18 kum havuzu
 * (dereceler en üstte, eşya yok: YG 0, bonus SG 0).
 */
public class Parti4Test extends TestTabani {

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

			hancerDansci();
			ruzgarKilici();
			lanetliMumya();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti4-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("4. parti testleri başarısız: " + hatalar);
	}

	// --- Hançer Dansçısı ----------------------------------------------------------------------------------------

	private void hancerDansci() {
		hazirla("hancer_dansci", 0);
		// Q: 220 büyü; 2 kez seker (3 kukla); hançer 1 sn sonra ilk hedefin arkasına düşer
		int a = kukla(0, 6), b = kukla(3, 7), d = kukla(-3, 7);
		yetenek(0);
		c.waitTicks(25);
		float[] q = {kayip(a), kayip(b), kayip(d)};
		kontrol("HD Q: ilk hedef 220", q[0], Math.abs(q[0] - 220) < 1);
		kontrol("HD Q: iki sekme (220 + 220)", q[1] + q[2], Math.abs(q[1] - 220) < 1 && Math.abs(q[2] - 220) < 1);
		int yerde = s.computeOnServer(sv -> HancerDansci.yerdekiHancer(durum(sv)));
		kontrol("HD Q: hancer ilk hedefin arkasina dustu", yerde, yerde == 1);
		c.takeScreenshot("hd-q-hancer-yerde");

		// Pasif: hançerin üstüne git → çevredeki (340) kuklalara 240 büyü (seviye 18), Şunpo beklemesi %96 azalır
		s.runOnServer(sv -> {
			for (Kukla k : kuklalar(sv)) k.setHealth(k.getMaxHealth());
			durum(sv).sayaclar[2] = 200;
			durum(sv).maksSayaclar[2] = 200;
		});
		// Hançer ilk kuklanın 350 birim (≈6,25 blok) arkasında: z ≈ 12,25. Alma yarıçapı ≈2,7 blok, hasar yarıçapı ≈6 blok
		s.runCommand("tp @p 0 -60 11 0 0");
		c.waitTicks(4);
		float pasif = kayip(a);
		int eBekleme = s.computeOnServer(sv -> durum(sv).sayaclar[2]);
		kontrol("HD pasif: hancer alininca 240 buyu", pasif, Math.abs(pasif - 240) < 1);
		kontrol("HD pasif: Sunpo beklemesi %96 azaldi (200 -> ~8)", eBekleme, eBekleme <= 10);
		temizle();

		// W: %90 hareket hızı (azalarak), 1,25 sn sonra hançer olduğun yere düşer
		hazirla("hancer_dansci", 0);
		yetenek(1);
		c.waitTicks(1);
		double hiz = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		s.runCommand("tp @p 5 -60 0 0 0"); // hançerin düştüğü yerde durursan hemen alırsın (LoL'de de)
		kontrol("HD W: baslangicta ~%90 hareket hizi", hiz, hiz > 0.8 && hiz <= 0.9001);
		c.waitTicks(28);
		int wHancer = s.computeOnServer(sv -> HancerDansci.yerdekiHancer(durum(sv)));
		double sonHiz = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		kontrol("HD W: 1,25 sn sonra hancer yerde, hiz bitti", wHancer, wHancer == 1 && sonHiz < 0.01);
		temizle();

		// E: kuklaya ışınlan, 60 + %40 SG (112,4) = 104,96 büyü
		hazirla("hancer_dansci", 0);
		int e = kukla(0, 10);
		yetenek(2);
		c.waitTicks(3);
		float eHasar = kayip(e);
		double uzak = s.computeOnServer(sv -> oyuncu(sv).distanceTo(sv.overworld().getEntity(e)));
		kontrol("HD E: kuklaya isinlandi", uzak, uzak < 2.5);
		kontrol("HD E: 60 + 0,4 x 112,4 = 104,96 buyu", eHasar, Math.abs(eHasar - 104.96) < 1);
		temizle();

		// R: 2,5 sn, her 0,166 sn 50 büyü (bonus SG 0 → fiziksel 0) ≈ 15 hançer ≈ 750
		hazirla("hancer_dansci", 0);
		int r = kukla(0, 5);
		yetenek(3);
		c.waitTicks(10);
		boolean lotusta = s.computeOnServer(sv -> HancerDansci.lotusta(durum(sv)));
		c.takeScreenshot("hd-r-olum-lotusu");
		c.waitTicks(50);
		float rHasar = kayip(r);
		kontrol("HD R: kanal surdu, ~15 hancer x 50 (650-800)", rHasar, lotusta && rHasar > 650 && rHasar < 800);
		temizle();

		// R isabet etkileri %35 etkinlikle (3. derece): 20 isabet hasarı → hançer başına 7 fiziksel (kukla 1000 canla ölmesin)
		hazirla("hancer_dansci", 0);
		int r2 = kukla(0, 5);
		s.runOnServer(sv -> st(sv).kaliciAyarla("isabet", "test", 20));
		yetenek(3);
		c.waitTicks(60);
		float rHasar2 = kayip(r2);
		double hancerBasi = s.computeOnServer(sv -> Hasar.azalt(20 * 0.35, ((Kukla) sv.overworld().getEntity(r2)).zirh()));
		s.runOnServer(sv -> st(sv).kaliciAyarla("isabet", "test", 0));
		double ekHancer = (rHasar2 - rHasar) / hancerBasi;
		System.out.println("[PARTI4] HD R isabet: " + rHasar + " -> " + rHasar2 + ", hancer basi " + hancerBasi + " -> " + ekHancer + " hancer");
		kontrol("HD R: isabet etkileri %35 (~15 hancer x 7 fiziksel)", ekHancer, ekHancer > 12 && ekHancer < 18);
		temizle();
		hazirla("hancer_dansci", 0);
		int rD = kukla(0, 5);

		// Doymazlık: şampiyon (kukla) katılımı bütün beklemeleri 15 sn (300 tick) azaltır
		s.runOnServer(sv -> {
			for (int i = 0; i < 4; i++) durum(sv).sayaclar[i] = 1000;
			durum(sv).sayaclar[2] = 0;
			((Kukla) sv.overworld().getEntity(rD)).setHealth(50);
		});
		s.runCommand("tp @p 0 -60 0 0 0");
		c.waitTicks(2);
		yetenek(2); // Şunpo ile öldür
		c.waitTicks(5);
		int[] say = s.computeOnServer(sv -> durum(sv).sayaclar.clone());
		kontrol("HD pasif: katilim beklemeleri 300 tick azaltti (1000 -> ~700)", say[3], say[3] <= 700 && say[3] >= 690 && say[0] <= 700);
		temizle();
	}

	// --- Rüzgar Kılıcı: kritik şansı ×2, %100 üstü SG'ye, kritik hasarı ×0.95 (wiki V26.22) -------------------------

	private void ruzgarKilici() {
		temizle();
		hazirla("ruzgar_kilici", 0);
		int k = kukla(0, 3);
		double[] kr = s.computeOnServer(sv -> {
			Statlar st = st(sv);
			st.kaliciAyarla("kritik", "test", 0.3);
			double k1 = st.kritik();
			double ad0 = st.bonusAd();
			st.kaliciAyarla("kritik", "test", 0.6);
			double k2 = st.kritik(), ek = st.bonusAd() - ad0;
			EsyaPasifleri.kritikZar = () -> 0.0;
			double c1 = EsyaPasifleri.saldiriCarpani(oyuncu(sv), st, (Kukla) sv.overworld().getEntity(k));
			EsyaPasifleri.kritikZar = Math::random;
			st.kaliciAyarla("kritik", "test", 0);
			return new double[] {k1, k2, ek, c1};
		});
		kontrol("RK pasif: %30 kritik -> %60", kr[0], Math.abs(kr[0] - 0.6) < 1e-9);
		kontrol("RK pasif: %60 -> %100, fazla %20 -> +10 SG", kr[2], Math.abs(kr[1] - 1) < 1e-9 && Math.abs(kr[2] - 10) < 1e-6);
		kontrol("RK pasif: kritik %200 x 0.95 = 1.9", kr[3], Math.abs(kr[3] - 1.9) < 1e-9);
		temizle();
	}

	// --- Lanetli Mumya -------------------------------------------------------------------------------------------

	private void lanetliMumya() {
		hazirla("lanetli_mumya", 0);
		// Q: 170 büyü, 1 sn sersemletme, mumya hedefe çekilir; 2 yük, atışlar arası 3 sn
		int a = kukla(0, 12);
		yetenek(0);
		c.waitTicks(6);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi((net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity(a)));
		c.waitTicks(10);
		float qHasar = kayip(a);
		double uzak = s.computeOnServer(sv -> oyuncu(sv).distanceTo(sv.overworld().getEntity(a)));
		int[] yuk = s.computeOnServer(sv -> new int[] {LanetliMumya.yuk(durum(sv)), durum(sv).sayaclar[0]});
		kontrol("LM Q: 170 buyu + sersemletme", qHasar, Math.abs(qHasar - 170) < 1 && sersem);
		kontrol("LM Q: mumya hedefe cekildi", uzak, uzak < 3);
		kontrol("LM Q: 1 yuk kaldi, atislar arasi 3 sn (60 tick)", yuk[1], yuk[0] == 1 && yuk[1] > 40 && yuk[1] <= 60);
		s.runOnServer(sv -> durum(sv).sayaclar[0] = 0);
		yetenek(0);
		c.waitTicks(3);
		int[] yuk2 = s.computeOnServer(sv -> new int[] {LanetliMumya.yuk(durum(sv)), durum(sv).sayaclar[0]});
		kontrol("LM Q: yuk bitti, bekleme = yukun dolmasi (~12 sn)", yuk2[1], yuk2[0] == 0 && yuk2[1] > 200 && yuk2[1] <= 240);
		temizle();

		// Pasif: normal vuruş lanetler; lanetli kukla büyü hasarının %10'unu ayrıca gerçek hasar alır (E: 185 + 18,5)
		hazirla("lanetli_mumya", 0);
		int k = kukla(0, 1.8);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), (Kukla) sv.overworld().getEntity(k)));
		c.waitTicks(3);
		boolean lanetli = s.computeOnServer(sv -> Lanet.lanetliMi((Kukla) sv.overworld().getEntity(k)));
		kontrol("LM pasif: normal vurus lanetledi", lanetli ? 1 : 0, lanetli);
		s.runOnServer(sv -> ((Kukla) sv.overworld().getEntity(k)).setHealth(1000));
		yetenek(2);
		c.waitTicks(3);
		float eHasar = kayip(k);
		kontrol("LM E + lanet: 185 buyu + 18,5 gercek = 203,5", eHasar, Math.abs(eHasar - 203.5) < 1);

		// E pasif: fiziksel hasar 13 azalır (bonus zırh 0); normal vuruş yiyince bekleme 0,75 sn kısalır
		double azaltma = s.computeOnServer(sv -> st(sv).bonus("fizikselSabitAzaltma"));
		kontrol("LM E pasif: fiziksel sabit azaltma 13", azaltma, Math.abs(azaltma - 13) < 0.01);
		float[] vurus = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			p.removeAllEffects();
			p.setHealth(p.getMaxHealth());
			durum(sv).sayaclar[2] = 100;
			Zombie z = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
			z.snapTo(p.getX() + 1, p.getY(), p.getZ(), 0, 0);
			z.setNoAi(true);
			p.level().addFreshEntity(z);
			float once = p.getHealth();
			Hasar.birimden(z, p, 100, false); // zırh 101: 100 × 100/201 = 49,75 → -13 = 36,75
			z.discard();
			return new float[] {once - p.getHealth(), durum(sv).sayaclar[2]};
		});
		kontrol("LM E pasif: 100 fiziksel -> zirh -> -13 = 36,75", vurus[0], Math.abs(vurus[0] - 36.75) < 0.5);
		kontrol("LM E pasif: vurus yiyince bekleme 15 tick kisaldi", vurus[1], vurus[1] == 85);
		temizle();

		// W: aç/kapa; her 0,5 sn 5 + %1 en yüksek can (1000 → 15) büyü, saniyede 8 mana
		hazirla("lanetli_mumya", 0);
		int w = kukla(0, 2.5);
		double mana0 = s.computeOnServer(sv -> st(sv).mana);
		yetenek(1);
		c.waitTicks(21);
		float wHasar = kayip(w);
		double mana1 = s.computeOnServer(sv -> st(sv).mana);
		boolean acik = s.computeOnServer(sv -> LanetliMumya.umutsuzlukAcik(durum(sv)));
		kontrol("LM W: 1 sn'de 2 vurus x 15 (30-45)", wHasar, acik && wHasar >= 29 && wHasar <= 46);
		// 8 mana harcanır, mana yenilenmesi (seviye 18: ~3,4/sn) bir kısmını geri verir
		kontrol("LM W: saniyede 8 mana (yenilenme dusulunce 3-9)", mana0 - mana1, mana0 - mana1 >= 3 && mana0 - mana1 <= 9);
		c.takeScreenshot("lm-w-umutsuzluk");
		yetenek(1); // kapat
		c.waitTicks(2);
		boolean kapali = !s.computeOnServer(sv -> LanetliMumya.umutsuzlukAcik(durum(sv)));
		kontrol("LM W: ikinci basis kapatti", kapali ? 1 : 0, kapali);
		temizle();

		// R: çevredeki herkese 400 büyü + lanet (%10 → +40 gerçek), 1,5 sn sersemletme
		hazirla("lanetli_mumya", 0);
		int r1 = kukla(4, 4), r2 = kukla(-5, 3);
		yetenek(3);
		c.waitTicks(4);
		float[] r = {kayip(r1), kayip(r2)};
		boolean rSersem = s.computeOnServer(sv -> KitleKontrol.sersemMi((net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity(r2)));
		c.takeScreenshot("lm-r-lanet");
		kontrol("LM R: iki kuklaya 400 + 40 lanet = 440, sersem", r[0] + r[1], Math.abs(r[0] - 440) < 1 && Math.abs(r[1] - 440) < 1 && rSersem);
		temizle();
	}

	// --- Yardımcılar ---------------------------------------------------------------------------------------------

	private void hazirla(String sampiyon, int egim) {
		s.runCommand("tp @p 0 -60 0 0 " + egim);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			oyuncu(sv).removeAllEffects();
			Statlar st = st(sv);
			if (st != null) st.mana = st.maxMana();
		});
		c.waitTicks(3);
	}

	private static List<Kukla> kuklalar(MinecraftServer sv) {
		List<Kukla> l = new ArrayList<>();
		for (var e : sv.overworld().getAllEntities()) if (e instanceof Kukla k && k.isAlive()) l.add(k);
		return l;
	}
}
