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
 * Antrenman kuklası ve rüzgar duvarı denetimi (kullanıcı: "Yasuo'nun duvarı Lux, Veigar, Malphite Q'su gibi yetenekleri de
 * durdurmalı"). LoL'de Rüzgar Duvarı'nın durdurduğu her mermi yeteneği için: önce duvarsız kuklaya isabet ettiği, sonra araya
 * düşman rüzgar duvarı konunca kuklanın hiç hasar almadığı ölçülür. Ayrıca dost kukla iyileştirme alır, düşman kukla
 * kendini yeniler, ölen kukla yeniden çıkar.
 */
@Katman(Katman.GECE)
public class KuklaTest extends TestTabani {

	/** (şampiyon, yuva, bakış eğimi, ikinci basış) — LoL'de Rüzgar Duvarı'nın durdurduğu mermi yetenekleri. */
	private record Durum(String sampiyon, int yuva, String ad, float egim, boolean ikinciBasis) {}

	private static final Durum[] DURUMLAR = {
			new Durum("isik_buyucusu", 0, "Lux Q", 0, false),
			new Durum("isik_buyucusu", 2, "Lux E", 11, true),
			new Durum("kara_buyucu", 0, "Veigar Q", 0, false),
			new Durum("kara_buyucu", 3, "Veigar R", 0, false),
			new Durum("tas_dev", 0, "Malphite Q", 0, false),
			new Durum("kasif", 0, "Ezreal Q", 0, false),
			new Durum("kasif", 1, "Ezreal W (+Q ile patlatma)", 0, false),
			new Durum("kasif", 3, "Ezreal R", 0, false),
			new Durum("zincir_bekcisi", 0, "Thresh Q", 0, false),
			new Durum("tilki_buyucu", 0, "Ahri Q", 0, false),
			new Durum("tilki_buyucu", 1, "Ahri W", 0, false),
			new Durum("tilki_buyucu", 2, "Ahri E", 0, false),
			new Durum("roketci", 1, "Jinx W", 0, false),
			new Durum("roketci", 3, "Jinx R", 0, false),
			new Durum("gece_avcisi", 2, "Vayne E", 0, false),
			new Durum("gunes_muhafizi", 2, "Leona E", 0, false),
			new Durum("hancer_dansci", 0, "Katarina Q", 0, false),
			new Durum("hancer_dansci", 3, "Katarina R", 0, false),
			new Durum("lanetli_mumya", 0, "Amumu Q", 0, false),
			new Durum("golge_ustasi", 0, "Zed Q", 0, false),
			new Durum("peri_cadisi", 0, "Lulu Q (cadi + peri mizragi)", 0, false),
			new Durum("serif_nisanci", 0, "Caitlyn Q", 0, false),
			new Durum("serif_nisanci", 2, "Caitlyn E", 0, false),
			new Durum("serif_nisanci", 3, "Caitlyn R (kanal + kursun)", 0, false),
			new Durum("kor_kesis", 0, "Lee Sin Q", 0, false),
			new Durum("kor_kiz", 0, "Annie Q", 0, false),
			new Durum("kara_melek", 0, "Morgana Q", 0, false),
			new Durum("buz_okcusu", 1, "Ashe W", 0, false),
			new Durum("buz_okcusu", 3, "Ashe R", 0, false),
			new Durum("alev_lordu", 0, "Brand Q", 0, false),
			new Durum("alev_lordu", 3, "Brand R", 0, false),
			new Durum("derin_dalgic", 0, "Nautilus Q", 0, false),
			new Durum("kurmali_bebek", 0, "Orianna Q (top)", 0, false),
			new Durum("koca_yurek", 0, "Braum Q", 0, false),
			new Durum("zehirli_izci", 0, "Teemo Q (dart)", 0, false),
			// Parti 14
			new Durum("fitil_cini", 0, "Ziggs Q (seken bomba)", 0, false),
			new Durum("fitil_cini", 1, "Ziggs W (canta, tekrar bas)", 0, true),
			new Durum("fitil_cini", 2, "Ziggs E (mayin kesesi)", 0, false),
			new Durum("ak_melek", 0, "Kayle Q", 0, false),
			new Durum("hilal_mizrak", 1, "Xin Zhao W (saplama)", 0, false),
			new Durum("olumsuz_komutan", 2, "Sion E", 0, false),
			new Durum("kucuk_cekic", 3, "Poppy R (yuklu dalga)", 0, true),
			new Durum("deli_hekim", 0, "Dr. Mundo Q", 0, false), // Parti 12
			// Parti 15 (Miss Fortune R ve Lucian R kuklayı 2 sn içinde öldürür, kanal sonraki denemeye taşar: Parti15Test.ultiDuvari)
			new Durum("korsan_kralice", 0, "Miss Fortune Q (hedefli kursun)", 0, false),
			new Durum("minik_topcu", 3, "Tristana R (gulle)", 0, false),
			new Durum("cifte_tabanca", 1, "Lucian W", 0, false),
			new Durum("buhar_golemi", 0, "Blitzcrank Q", 0, false),
			new Durum("sis_nisancisi", 1, "Senna W", 0, false),
			new Durum("sis_nisancisi", 3, "Senna R", 0, false),
			new Durum("nehir_oburu", 0, "Tahm Kench Q", 0, false),
			// Parti 18 (Janna Q: ilk basış hortumu kurar, ikinci basış yollar)
			new Durum("ruzgar_perisi", 0, "Janna Q", 0, true),
			new Durum("ruzgar_perisi", 1, "Janna W", 0, false),
			new Durum("mantra_bilgesi", 0, "Karma Q", 0, false),
			new Durum("yeminli_mizrak", 0, "Kalista Q", 0, false),
			// Parti 19 (Fener Ustası'nın mermisi yok: sıçrayışı rüzgar duvarına takılmaz, LoL'deki gibi)
			new Durum("diken_bahcivan", 2, "Zyra E (sarmasik)", 0, false),
			new Durum("disli_profesor", 1, "Heimerdinger W (roketler)", 0, false),
			new Durum("disli_profesor", 2, "Heimerdinger E (bomba)", 11, false),
			// Parti 21 (dönüşüm: Jayce'in güllesi top formunda, "ikinci form" adlı durumda önce forma geçilir)
			new Durum("vahsi_cadi", 0, "Nidalee Q (mizrak)", 0, false),
			new Durum("orumcek_kralice", 0, "Elise Q (zehir, hedefli)", 0, false),
			new Durum("cekic_mucit", 0, "Jayce Q (gulle, ikinci form)", 0, false),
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
			if (d.ad().contains("ikinci form")) com.kuzencraft.sampiyonlar.champion.Donusum.formaGec(oyuncu(sv), durum, 1);
		});
		c.waitTicks(3);
		s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(d.yuva(), 0, 0)));
		c.waitTicks(d.ikinciBasis() ? 15 : 40);
		// Ezreal W kendi başına hasar vermez, işaretler; Q ile patlatılır (duvar ikisini de keser)
		if (d.ad().startsWith("Ezreal W")) {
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
		if (duvarVar && "Lux Q".equals(d.ad())) c.takeScreenshot("kukla-ruzgar-duvari");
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
