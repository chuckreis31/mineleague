package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.TeslimHud;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import com.kuzencraft.sampiyonlar.mac.Teslim;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.TeslimPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Teslim olma ve yeniden başlatma oylaması (mac.Teslim, LoL wiki Surrender): kural hesapları (oran, süre), sonra tek
 * oyunculu maçta sahte takım arkadaşlarıyla (Teslim.TEST_SECMEN / TEST_KOPUK) oylama: HUD sayacı, erken reddedilme,
 * %30'dan fazla hayırla hemen başarısızlık, takım (3 dk) ve çağıran (6 dk) beklemesi, süre dolunca başarısızlık,
 * kabulde Nexus'un patlayıp bozgunla bitmesi; yeniden başlatma penceresi ve berabere biten maç.
 */
@Katman(Katman.HIZLI)
public class TeslimTest extends TestTabani {
	private static final int DK = 60 * 20;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		kurallar();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(40.5, -60, 40.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");

			macaBasla();
			teslimOylamasi();
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			macaBasla();
			yenidenBaslatma();
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			s.runCommand("execute as @p run vadi ayril");
		} finally {
			com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = false;
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Teslim testleri başarısız: " + hatalar);
	}

	/** Saf kurallar: gereken oy, erken başarısızlık, açılma zamanları. */
	private void kurallar() {
		kontrol("gerekli oy 5 kiside 4", Teslim.teslimGerekli(5, false), Teslim.teslimGerekli(5, false) == 4);
		kontrol("gerekli oy 4 kiside 3", Teslim.teslimGerekli(4, false), Teslim.teslimGerekli(4, false) == 3);
		kontrol("gerekli oy 3 kiside oybirligi", Teslim.teslimGerekli(3, false), Teslim.teslimGerekli(3, false) == 3);
		kontrol("gerekli oy 2/1 kiside oybirligi", Teslim.teslimGerekli(2, false) * 10 + Teslim.teslimGerekli(1, false),
				Teslim.teslimGerekli(2, false) == 2 && Teslim.teslimGerekli(1, false) == 1);
		kontrol("erken (AFK) teslim 5 kiside 5", Teslim.teslimGerekli(5, true), Teslim.teslimGerekli(5, true) == 5);
		kontrol("yeniden baslatma 4 bagliya 2", Teslim.yenidenGerekli(4), Teslim.yenidenGerekli(4) == 2);
		kontrol("sonuc: 4 evet kabul", 0, Teslim.sonuc(5, 4, 0, 4, false) == Teslim.Sonuc.KABUL);
		kontrol("sonuc: 2 hayir (%30'dan fazla) hemen red", 0, Teslim.sonuc(5, 1, 2, 4, false) == Teslim.Sonuc.RED);
		kontrol("sonuc: 1 hayir suruyor", 0, Teslim.sonuc(5, 2, 1, 4, false) == Teslim.Sonuc.SURUYOR);
		kontrol("sonuc: sure bitti, oy vermeyen hayir", 0, Teslim.sonuc(5, 3, 0, 4, true) == Teslim.Sonuc.RED);
		String z1 = Teslim.teslimZamani(15 * DK - 1, false);
		kontrol("14:59 teslim yok", 0, z1 != null && !z1.isEmpty());
		kontrol("15:00 teslim acik", 0, Teslim.teslimZamani(15 * DK, false) == null);
		kontrol("3:30 kopuk varken oybirligiyle", 0, "".equals(Teslim.teslimZamani(3 * DK + 600, true)));
		String z2 = Teslim.teslimZamani(3 * DK + 599, true);
		kontrol("3:29 kopuk olsa da yok", 0, z2 != null && !z2.isEmpty());
		kontrol("yeniden: 1:00, 55 sn kopuk acik", 0, Teslim.yenidenZamani(DK, 55 * 20, false) == null);
		kontrol("yeniden: 54 sn kopuk yetmez", 0, Teslim.yenidenZamani(DK, 54 * 20, false) != null);
		kontrol("yeniden: 2:26 gec", 0, Teslim.yenidenZamani(2 * DK + 26 * 20, 100 * 20, false) != null);
		kontrol("yeniden: rakip ilk kani aldiysa yok", 0, Teslim.yenidenZamani(DK, 55 * 20, true) != null);
	}

	private void macaBasla() {
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
		String hata = s.computeOnServer(Mac::baslat);
		c.waitTicks(3);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> Mac.secimSayaci(1));
		c.waitTicks(10);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		boolean oyun = s.computeOnServer(sv -> Mac.asama() == Mac.Asama.OYUN);
		kontrol("mac basladi" + (hata == null ? "" : " (" + hata + ")"), 0, oyun);
	}

	private void teslimOylamasi() {
		UUID[] f = new UUID[4];
		for (int i = 0; i < 4; i++) f[i] = UUID.randomUUID();
		// 14:59: reddedilir (tek başına da)
		s.runOnServer(sv -> Mac.oyunSuresiAyarla(15 * DK - 30));
		String erken = s.computeOnServer(sv -> Teslim.baslat(oyuncu(sv), Teslim.Tur.TESLIM));
		kontrol("14:59'da /ff reddedildi", 0, erken != null);

		// 5 kişilik takım: oyuncu + 4 sahte bağlı seçmen
		s.runOnServer(sv -> {
			for (UUID u : f) Teslim.TEST_SECMEN.put(u, Takimlar.MAVI);
			Mac.oyunSuresiAyarla(15 * DK);
		});
		s.runCommand("execute as @p run ff");
		hudBekle(1);
		int[] d = s.computeOnServer(sv -> {
			Teslim.Oylama o = Teslim.oylama(Takimlar.MAVI);
			return o == null ? new int[] {-1, 0} : new int[] {o.evet(), o.hayir()};
		});
		kontrol("/ff oylama acti, cagiran evet", d[0], d[0] == 1 && d[1] == 0);
		TeslimPayload hud = c.computeOnClient(mc -> TeslimHud.durum);
		kontrol("HUD: 1/4 evet, 5 secmen", hud.evet() * 100 + hud.gerekli() * 10 + hud.secmen(),
				hud.tur() == 1 && hud.evet() == 1 && hud.gerekli() == 4 && hud.secmen() == 5 && hud.oyum() == 1);
		c.takeScreenshot("teslim-oylama");
		String tekrar = s.computeOnServer(sv -> Teslim.oyVer(oyuncu(sv), true));
		kontrol("ikinci oy reddedildi", 0, tekrar != null);

		// 1 evet + 2 hayır: 5 - 2 = 3 < 4 → hemen başarısız
		s.runOnServer(sv -> {
			Teslim.oyVer(sv, f[0], Takimlar.MAVI, true);
			Teslim.oyVer(sv, f[1], Takimlar.MAVI, false);
			Teslim.oyVer(sv, f[2], Takimlar.MAVI, false);
		});
		boolean bitti = s.computeOnServer(sv -> Teslim.oylama(Takimlar.MAVI) == null && Mac.asama() == Mac.Asama.OYUN);
		kontrol("2 hayir: oylama hemen basarisiz, mac suruyor", 0, bitti);
		hudBekle(0);
		int hudTur = c.computeOnClient(mc -> TeslimHud.durum.tur());
		kontrol("HUD kapandi", hudTur, hudTur == 0);

		// Takım beklemesi 3 dk
		String takimBek = s.computeOnServer(sv -> Teslim.baslat(sv, f[3], "f3", Takimlar.MAVI, Teslim.Tur.TESLIM));
		kontrol("takim beklemesi: hemen yeni oylama yok", 0, takimBek != null);
		s.runOnServer(sv -> Mac.oyunSuresiAyarla(Mac.oyunSuresi() + 3 * DK));
		String cagiranBek = s.computeOnServer(sv -> Teslim.baslat(oyuncu(sv), Teslim.Tur.TESLIM));
		kontrol("cagiran beklemesi 6 dk: 3 dk sonra cagiran acamaz", 0, cagiranBek != null);
		String baskasi = s.computeOnServer(sv -> Teslim.baslat(sv, f[3], "f3", Takimlar.MAVI, Teslim.Tur.TESLIM));
		kontrol("3 dk sonra baska oyuncu acabilir", 0, baskasi == null);

		// Süre dolar: oy vermeyen hayır → başarısız
		s.runOnServer(sv -> Mac.oyunSuresiAyarla(Teslim.oylama(Takimlar.MAVI).bitis));
		c.waitTicks(3);
		boolean sureBitti = s.computeOnServer(sv -> Teslim.oylama(Takimlar.MAVI) == null && Mac.asama() == Mac.Asama.OYUN);
		kontrol("25 sn dolunca basarisiz", 0, sureBitti);

		// Kabul: 4 evet → Nexus patlar, kırmızı kazanır
		s.runOnServer(sv -> Mac.oyunSuresiAyarla(Mac.oyunSuresi() + 3 * DK + 20));
		boolean nexusVar = s.computeOnServer(sv -> Mac.nexus(Takimlar.MAVI) != null && Mac.nexus(Takimlar.MAVI).isAlive());
		String ac = s.computeOnServer(sv -> Teslim.baslat(sv, f[0], "f0", Takimlar.MAVI, Teslim.Tur.TESLIM));
		kontrol("yeni oylama acildi", 0, ac == null);
		s.runCommand("execute as @p run ff evet");
		s.runOnServer(sv -> Teslim.oyVer(sv, f[1], Takimlar.MAVI, false));
		s.runOnServer(sv -> Teslim.oyVer(sv, f[2], Takimlar.MAVI, true));
		boolean surer = s.computeOnServer(sv -> Teslim.oylama(Takimlar.MAVI) != null);
		kontrol("3 evet 1 hayir: hala suruyor", 0, surer);
		s.runOnServer(sv -> Teslim.oyVer(sv, f[3], Takimlar.MAVI, true));
		c.waitTicks(5);
		boolean bozgun = s.computeOnServer(sv -> {
			Nexus x = Mac.nexus(Takimlar.MAVI);
			return Mac.asama() == Mac.Asama.BITTI && Takimlar.KIRMIZI.equals(Mac.kazanan()) && (x == null || !x.isAlive());
		});
		kontrol("4/5 evet: mavi Nexus patladi, kirmizi kazandi", nexusVar ? 1 : 0, nexusVar && bozgun);
		c.waitTicks(10);
		c.takeScreenshot("teslim-bozgun");
	}

	private void yenidenBaslatma() {
		UUID kopuk = UUID.randomUUID();
		UUID[] f = {UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()};
		s.runOnServer(sv -> {
			Mac.oyunSuresiAyarla(20 * 20);
			Teslim.TEST_KOPUK.put(kopuk, Takimlar.MAVI);
			for (UUID u : f) Teslim.TEST_SECMEN.put(u, Takimlar.MAVI);
		});
		c.waitTicks(3);
		String kisa = s.computeOnServer(sv -> Teslim.baslat(oyuncu(sv), Teslim.Tur.YENIDEN));
		kontrol("yeniden: kopukluk 55 sn olmadan yok", 0, kisa != null);
		s.runOnServer(sv -> Mac.oyunSuresiAyarla(2 * DK + 30 * 20));
		String gec = s.computeOnServer(sv -> Teslim.baslat(oyuncu(sv), Teslim.Tur.YENIDEN));
		kontrol("yeniden: 2:30'da gec", 0, gec != null);
		String ffErken = s.computeOnServer(sv -> Teslim.baslat(oyuncu(sv), Teslim.Tur.TESLIM));
		kontrol("2:30'da kopuk olsa da teslim yok (3:30'dan once)", 0, ffErken != null);
		s.runOnServer(sv -> Mac.oyunSuresiAyarla(DK + 20 * 20));
		s.runCommand("execute as @p run remake");
		int[] d = s.computeOnServer(sv -> {
			Teslim.Oylama o = Teslim.oylama(Takimlar.MAVI);
			return o == null ? new int[] {-1} : new int[] {o.evet(), o.tur.ordinal()};
		});
		kontrol("/remake oylama acti (4 bagli, 2 gerekli)", d[0], d.length == 2 && d[0] == 1 && d[1] == Teslim.Tur.YENIDEN.ordinal());
		hudBekle(2);
		TeslimPayload hud = c.computeOnClient(mc -> TeslimHud.durum);
		kontrol("HUD: yeniden baslatma 1/2, 4 secmen", hud.gerekli() * 10 + hud.secmen(), hud.tur() == 2 && hud.gerekli() == 2 && hud.secmen() == 4);
		c.takeScreenshot("teslim-yeniden");
		s.runOnServer(sv -> Teslim.oyVer(sv, f[0], Takimlar.MAVI, true));
		c.waitTicks(3);
		boolean berabere = s.computeOnServer(sv -> Mac.asama() == Mac.Asama.BEKLEME && Mac.kazanan() == null);
		kontrol("2/4 evet: mac berabere bitti (kazanan yok)", 0, berabere);

		// Erken (AFK) teslim: 3:30'dan sonra, kopuk varken oybirliği
		macaBasla();
		UUID k2 = UUID.randomUUID(), g = UUID.randomUUID();
		s.runOnServer(sv -> {
			Mac.oyunSuresiAyarla(3 * DK + 40 * 20);
			Teslim.TEST_KOPUK.put(k2, Takimlar.MAVI);
			Teslim.TEST_SECMEN.put(g, Takimlar.MAVI);
		});
		c.waitTicks(3);
		String afk = s.computeOnServer(sv -> Teslim.baslat(oyuncu(sv), Teslim.Tur.TESLIM));
		boolean oybirligi = s.computeOnServer(sv -> Teslim.oylama(Takimlar.MAVI) != null && Teslim.oylama(Takimlar.MAVI).oybirligi);
		kontrol("3:40 kopuk varken erken teslim (oybirligi)", 0, afk == null && oybirligi);
		s.runOnServer(sv -> Teslim.oyVer(sv, g, Takimlar.MAVI, false));
		boolean red = s.computeOnServer(sv -> Teslim.oylama(Takimlar.MAVI) == null && Mac.asama() == Mac.Asama.OYUN);
		kontrol("oybirliginde tek hayir: hemen basarisiz", 0, red);
	}

	/** İstemcideki oylama HUD'u bu türe gelene kadar bekler (yük altında sunucu geride kalabilir; en çok 5 sn). */
	private void hudBekle(int tur) {
		for (int i = 0; i < 100 && c.computeOnClient(mc -> TeslimHud.durum.tur()) != tur; i++) c.waitTicks(1);
		c.waitTicks(2);
	}
}
