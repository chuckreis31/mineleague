package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.RuzgarKilici;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Antrenman kuklası ve rüzgar duvarı denetimi (kullanıcı: "Yasuo'nun duvarı Işık Büyücüsü, Kara Büyücü, Taş Dev Q'su gibi yetenekleri de
 * durdurmalı"). LoL'de Rüzgar Duvarı'nın durdurduğu her mermi yeteneği için: önce duvarsız kuklaya isabet ettiği, sonra araya
 * düşman rüzgar duvarı konunca kuklanın hiç hasar almadığı ölçülür. Ayrıca dost kukla iyileştirme alır, düşman kukla
 * kendini yeniler, ölen kukla yeniden çıkar.
 */
@Katman(Katman.GECE)
public class KuklaTest extends TestTabani {

	/** (şampiyon, yuva, bakış eğimi, ikinci basış) — LoL'de Rüzgar Duvarı'nın durdurduğu mermi yetenekleri. */
	private record Durum(String sampiyon, int yuva, String ad, float egim, boolean ikinciBasis) {}

	private static final Durum[] DURUMLAR = {
			new Durum("isik_buyucusu", 0, "Işık Büyücüsü Q", 0, false),
			new Durum("isik_buyucusu", 2, "Işık Büyücüsü E", 11, true),
			new Durum("kara_buyucu", 0, "Kara Büyücü Q", 0, false),
			new Durum("kara_buyucu", 3, "Kara Büyücü R", 0, false),
			new Durum("tas_dev", 0, "Taş Dev Q", 0, false),
			new Durum("kasif", 0, "Kaşif Q", 0, false),
			new Durum("kasif", 1, "Kaşif W (+Q ile patlatma)", 0, false),
			new Durum("kasif", 3, "Kaşif R", 0, false),
			new Durum("zincir_bekcisi", 0, "Zincir Bekçisi Q", 0, false),
			new Durum("tilki_buyucu", 0, "Tilki Büyücü Q", 0, false),
			new Durum("tilki_buyucu", 1, "Tilki Büyücü W", 0, false),
			new Durum("tilki_buyucu", 2, "Tilki Büyücü E", 0, false),
			new Durum("roketci", 1, "Roketçi W", 0, false),
			new Durum("roketci", 3, "Roketçi R", 0, false),
			new Durum("gece_avcisi", 2, "Gece Avcısı E", 0, false),
			new Durum("gunes_muhafizi", 2, "Güneş Muhafızı E", 0, false),
			new Durum("hancer_dansci", 0, "Hançer Dansçısı Q", 0, false),
			new Durum("hancer_dansci", 3, "Hançer Dansçısı R", 0, false),
			new Durum("lanetli_mumya", 0, "Lanetli Mumya Q", 0, false),
			new Durum("golge_ustasi", 0, "Gölge Ustası Q", 0, false),
			new Durum("peri_cadisi", 0, "Peri Cadısı Q (cadi + peri mizragi)", 0, false),
			new Durum("serif_nisanci", 0, "Şerif Nişancı Q", 0, false),
			new Durum("serif_nisanci", 2, "Şerif Nişancı E", 0, false),
			new Durum("serif_nisanci", 3, "Şerif Nişancı R (kanal + kursun)", 0, false),
			new Durum("kor_kesis", 0, "Kör Keşiş Q", 0, false),
			new Durum("kor_kiz", 0, "Kor Kız Q", 0, false),
			new Durum("kara_melek", 0, "Kara Melek Q", 0, false),
			new Durum("buz_okcusu", 1, "Buz Okçusu W", 0, false),
			new Durum("buz_okcusu", 3, "Buz Okçusu R", 0, false),
			new Durum("alev_lordu", 0, "Alev Lordu Q", 0, false),
			new Durum("alev_lordu", 3, "Alev Lordu R", 0, false),
			new Durum("derin_dalgic", 0, "Derin Dalgıç Q", 0, false),
			new Durum("kurmali_bebek", 0, "Kurmalı Bebek Q (top)", 0, false),
			new Durum("koca_yurek", 0, "Koca Yürek Q", 0, false),
			new Durum("zehirli_izci", 0, "Zehirli İzci Q (dart)", 0, false),
			// Parti 14
			new Durum("fitil_cini", 0, "Fitil Cini Q (seken bomba)", 0, false),
			new Durum("fitil_cini", 1, "Fitil Cini W (canta, tekrar bas)", 0, true),
			new Durum("fitil_cini", 2, "Fitil Cini E (mayin kesesi)", 0, false),
			new Durum("ak_melek", 0, "Ak Melek Q", 0, false),
			new Durum("hilal_mizrak", 1, "Hilal Mızrak W (saplama)", 0, false),
			new Durum("olumsuz_komutan", 2, "Ölümsüz Komutan E", 0, false),
			new Durum("kucuk_cekic", 3, "Küçük Çekiç R (yuklu dalga)", 0, true),
			new Durum("deli_hekim", 0, "Deli Hekim Q", 0, false), // Parti 12
			// Parti 15 (Korsan Kraliçe R ve Çifte Tabanca R kuklayı 2 sn içinde öldürür, kanal sonraki denemeye taşar: Parti15Test.ultiDuvari)
			new Durum("korsan_kralice", 0, "Korsan Kraliçe Q (hedefli kursun)", 0, false),
			new Durum("minik_topcu", 3, "Minik Topçu R (gulle)", 0, false),
			new Durum("cifte_tabanca", 1, "Çifte Tabanca W", 0, false),
			new Durum("buhar_golemi", 0, "Buhar Golemi Q", 0, false),
			new Durum("sis_nisancisi", 1, "Sis Nişancısı W", 0, false),
			new Durum("sis_nisancisi", 3, "Sis Nişancısı R", 0, false),
			new Durum("nehir_oburu", 0, "Nehir Oburu Q", 0, false),
	};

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

			kuklalar();
			for (Durum d : DURUMLAR) duvar(d);

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Kukla testleri başarısız: " + hatalar);
	}

	/** Kuklaların kendi davranışı: komut, dost/düşman, yenilenme, yeniden doğma. */
	private void kuklalar() {
		s.runCommand("tp @p 0 -60 0 0 0");
		c.waitTicks(3);
		s.runCommand("execute as @p run sampiyon kukla dusman 3");
		s.runCommand("tp @p 0 -60 0 180 0");
		c.waitTicks(2);
		s.runCommand("execute as @p run sampiyon kukla dost 2");
		s.runCommand("tp @p 0 -60 -7 0 10");
		c.waitTicks(20);
		int[] sayi = s.computeOnServer(sv -> {
			int dost = 0, dusman = 0;
			for (Kukla k : kuklalar(sv)) {
				if (k.dost() && "mavi".equals(k.getTeam().getName())) dost++;
				if (!k.dost() && "kirmizi".equals(k.getTeam().getName())) dusman++;
			}
			return new int[] {dusman, dost};
		});
		kontrol("komut: 3 dusman (kirmizi) + 2 dost (mavi) kukla", sayi[0] * 10 + sayi[1], sayi[0] == 3 && sayi[1] == 2);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("kukla-dost-dusman");

		// Dost kukla yarım canla durur; iyileştirme ona gider
		float[] dost = s.computeOnServer(sv -> {
			Kukla k = kuklalar(sv).stream().filter(Kukla::dost).findFirst().orElseThrow();
			float once = k.getHealth();
			k.heal(200);
			return new float[] {once / k.getMaxHealth(), k.getHealth() - once};
		});
		kontrol("dost kukla yari canla (iyilestirme 200 aldi)", dost[0], Math.abs(dost[0] - 0.5) < 0.01 && Math.abs(dost[1] - 200) < 0.5);

		// Düşman kukla LoL ölçeğinde hasar alır, 4 sn vurulmayınca canı dolar
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
		int hedef = s.computeOnServer(sv -> kuklalar(sv).stream().filter(k -> !k.dost()).findFirst().orElseThrow().getId());
		float kayip = s.computeOnServer(sv -> {
			Kukla k = (Kukla) sv.overworld().getEntity(hedef);
			AbilityManager.ekHasar(oyuncu(sv), k, 270, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL);
			return k.getMaxHealth() - k.getHealth();
		});
		kontrol("dusman kukla LoL olcekli hasar aldi (270 fiziksel, zirh 0)", kayip, Math.abs(kayip - 270) < 1);
		c.waitTicks(100);
		float dolu = s.computeOnServer(sv -> ((Kukla) sv.overworld().getEntity(hedef)).getHealth());
		kontrol("dusman kukla 4 sn sonra yenilendi", dolu, dolu >= 999.5);

		// Ölen kukla 2 sn sonra aynı yerde yeniden çıkar
		Vec3 yer = s.computeOnServer(sv -> {
			Kukla k = (Kukla) sv.overworld().getEntity(hedef);
			Vec3 p = k.position();
			AbilityManager.ekHasar(oyuncu(sv), k, 5000, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK);
			return p;
		});
		c.waitTicks(55);
		boolean dondu = s.computeOnServer(sv -> kuklalar(sv).stream().anyMatch(k -> !k.dost() && k.isAlive() && k.position().distanceTo(yer) < 0.5
				&& k.getHealth() >= 999.5));
		kontrol("olen kukla ayni yerde yeniden cikti", dondu ? 1 : 0, dondu);
		s.runOnServer(Kukla::temizle);
		int kalan = s.computeOnServer(sv -> kuklalar(sv).size());
		kontrol("kukla temizle: hepsi kalkti", kalan, kalan == 0);
	}

	/** Bir mermi yeteneği: duvarsız kuklaya isabet eder, düşman rüzgar duvarı varken etmez. */
	private void duvar(Durum d) {
		float duvarsiz = dene(d, false);
		float duvarli = dene(d, true);
		kontrol(d.ad() + ": duvarsiz isabet (" + duvarsiz + "), duvarda durdu (kayip " + duvarli + ")", duvarli,
				duvarsiz > 1 && duvarli < 0.5);
	}

	/** @return kuklanın can kaybı */
	private float dene(Durum d, boolean duvarVar) {
		s.runCommand("tp @p 0 -60 0 0 " + d.egim());
		c.waitTicks(2);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), d.sampiyon());
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			RuzgarKilici.testDuvarlariTemizle();
			Kukla.temizle(sv);
			Kukla.koy(sv.overworld(), new Vec3(0.5, -60, 8.5), 180, Takimlar.KIRMIZI, false);
			if (duvarVar) {
				ServerPlayer rakip = net.fabricmc.fabric.api.entity.FakePlayer.get(sv.overworld());
				sv.getScoreboard().addPlayerToTeam(rakip.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), Takimlar.KIRMIZI));
				RuzgarKilici.testDuvari(rakip, new Vec3(0.5, -60, 4.5), new Vec3(0, 0, 1), 200);
			}
			var durum = AbilityManager.durum(oyuncu(sv));
			if (durum != null && durum.statlar != null) durum.statlar.mana = 10000;
		});
		c.waitTicks(3);
		s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(d.yuva(), 0, 0)));
		c.waitTicks(d.ikinciBasis() ? 15 : 40);
		// Kaşif W kendi başına hasar vermez, işaretler; Q ile patlatılır (duvar ikisini de keser)
		if (d.ad().startsWith("Kaşif W")) {
			s.runOnServer(sv -> {
				AbilityManager.sayaclariSifirla(oyuncu(sv));
				AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(0, 0, 0));
			});
			c.waitTicks(30);
		}
		if (d.ikinciBasis()) {
			s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(d.yuva(), 0, 0)));
			c.waitTicks(25);
		}
		if (duvarVar && "Işık Büyücüsü Q".equals(d.ad())) c.takeScreenshot("kukla-ruzgar-duvari");
		float kayip = s.computeOnServer(sv -> {
			float k = 0;
			for (Kukla x : kuklalar(sv)) k += x.getMaxHealth() - x.getHealth();
			return k;
		});
		System.out.println("[KUKLA] " + d.ad() + (duvarVar ? " duvarli" : " duvarsiz") + ": kayip " + kayip);
		s.runOnServer(sv -> {
			RuzgarKilici.testDuvarlariTemizle();
			Kukla.temizle(sv);
		});
		return kayip;
	}

	private static List<Kukla> kuklalar(MinecraftServer sv) {
		List<Kukla> l = new ArrayList<>();
		for (var e : sv.overworld().getAllEntities()) if (e instanceof Kukla k && k.isAlive()) l.add(k);
		return l;
	}
}
