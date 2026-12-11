package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.SecimEkrani;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Lobi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.SecimTakasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;

/**
 * Takım içi şampiyon takası (Ar-Ge 23 A14, LoL Swapping): seçim turlarında istenemez, yalnız son hazırlıkta; rakiple
 * istenemez; ekrandaki takas düğmesine gerçek tıklamayla bot arkadaşa istek (bot hemen kabul eder, şampiyonlar yer değişir);
 * bottan gelen istek ekranda Kabul / Ret ile cevaplanır (kalan süre json'dan), reddeden kişiye aynı istek yinelenemez;
 * süresi dolan istek düşer; son {@code takasKapanis} sn'de bekleyen istekler düşer ve yeni istek reddedilir; rakip takas
 * mesajını almaz; maç bitince istekler silinir; metinler iki dilde.
 */
@Katman(Katman.ORTA)
public class SecimTakasTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				VadiNoktalari.kaydet(sv, n);
				Ayarlar.get().macYasakSuresi = 0;
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.runCommand("vadi bot doldur");
			c.waitTicks(25);
			Mac.testBotlarBekler = true;
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("mac basladi", hata, hata == null);
			String benim = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.ChampionRegistry.all().iterator().next().id());
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), benim));
			bekle(20, sv -> Mac.tur() == 1);

			// --- Seçim turlarında takas yok ---
			String erken = s.computeOnServer(sv -> String.valueOf(SecimTakasi.iste(oyuncu(sv), dost(sv, 0).getScoreboardName())));
			kontrol("secim turlarinda takas istenemez", erken, erken.contains("takas_yok"));

			// Kalan turlar süre dolarak geçer (botlar bekler), son hazırlık başlar
			for (int i = 0; i < 12 && !s.computeOnServer(sv -> Mac.sonlandirmada()); i++) {
				s.runOnServer(sv -> Mac.turSayaci(1));
				c.waitTicks(3);
			}
			boolean son = s.computeOnServer(sv -> Mac.sonlandirmada());
			kontrol("turlar bitti, son hazirlik", son, son);

			// --- Rakiple takas yok ---
			String rakip = s.computeOnServer(sv -> String.valueOf(SecimTakasi.iste(oyuncu(sv), kirmiziBot(sv).getScoreboardName())));
			kontrol("rakiple takas istenemez", rakip, rakip.contains("takas_takim_disi"));

			// --- Ekrandaki takas düğmesi (gerçek tıklama) → bot hemen kabul eder ---
			c.runOnClient(mc -> {
				if (!(mc.gui.screen() instanceof SecimEkrani)) mc.gui.setScreen(new SecimEkrani());
			});
			c.waitTicks(15);
			String hedef = s.computeOnServer(sv -> dost(sv, 0).getScoreboardName());
			String onunki = s.computeOnServer(sv -> dost(sv, 0).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			int[] tus = c.computeOnClient(mc -> SecimEkrani.takasDugmesi(mc, hedef));
			c.takeScreenshot(ekranOnEki + "secim-takas-dugmeleri");
			tikla(tus);
			c.waitTicks(10);
			String sonra = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON) + " " + dost(sv, 0).getAttached(Sampiyonlar.SECILI_SAMPIYON)
					+ " " + Mac.istatistik(oyuncu(sv)).onSecim);
			kontrol("takas dugmesi: bot kabul etti, sampiyonlar yer degisti", sonra + " dugme=" + tus[0],
					tus[0] >= 0 && sonra.equals(onunki + " " + benim + " " + onunki));

			// --- Bottan gelen istek: ekranda Kabul / Ret; kalan süre json'dan ---
			String b1 = s.computeOnServer(sv -> String.valueOf(SecimTakasi.iste(dost(sv, 1), oyuncu(sv).getScoreboardName())));
			c.waitTicks(12);
			int istekSn = (int) Math.round(LolVeri.mac("takasIstekSuresi"));
			String gelen = c.computeOnClient(mc -> SecimEkrani.takim.takasGelen() + " " + SecimEkrani.takim.takasKalan());
			String b1ad = s.computeOnServer(sv -> dost(sv, 1).getScoreboardName());
			int gelenSn = c.computeOnClient(mc -> SecimEkrani.takim.takasKalan());
			kontrol("gelen istek pakette, kalan sure json takasIstekSuresi", b1 + " | " + gelen,
					b1.equals("null") && gelen.startsWith(b1ad + " ") && gelenSn <= istekSn && gelenSn >= istekSn - 2);
			String rakipteYok = s.computeOnServer(sv -> Mac.secimDurumu(kirmiziBot(sv)).takasGelen() + "|" + Mac.secimDurumu(kirmiziBot(sv)).takasGiden());
			kontrol("rakibin paketinde takas yok", rakipteYok, rakipteYok.equals("|"));
			c.takeScreenshot(ekranOnEki + "secim-takas-istek");
			int[] ret = c.computeOnClient(mc -> SecimEkrani.takasCevapDugmesi(mc, false));
			String onceRet = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			tikla(ret);
			c.waitTicks(10);
			String retSonra = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON) + " " + SecimTakasi.sayilar()[0]
					+ " yine=" + SecimTakasi.iste(dost(sv, 1), oyuncu(sv).getScoreboardName()));
			kontrol("Ret (gercek tiklama): takas olmadi, ayni kisi yeniden isteyemez", retSonra + " dugme=" + ret[0],
					ret[0] >= 0 && retSonra.startsWith(onceRet + " 0 yine=") && retSonra.contains("takas_reddetti"));

			// --- Kabul (gerçek tıklama) ---
			String kabulOnce = s.computeOnServer(sv -> dost(sv, 2).getAttached(Sampiyonlar.SECILI_SAMPIYON) + " " + oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			s.runOnServer(sv -> SecimTakasi.iste(dost(sv, 2), oyuncu(sv).getScoreboardName()));
			c.waitTicks(12);
			int[] kabul = c.computeOnClient(mc -> SecimEkrani.takasCevapDugmesi(mc, true));
			tikla(kabul);
			c.waitTicks(10);
			String kabulSonra = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON) + " " + dost(sv, 2).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			String[] o = kabulOnce.split(" ");
			kontrol("Kabul (gercek tiklama): sampiyonlar yer degisti", kabulSonra + " dugme=" + kabul[0], kabul[0] >= 0 && kabulSonra.equals(o[0] + " " + o[1]));

			// --- Süresi dolan istek düşer ---
			s.runOnServer(sv -> SecimTakasi.iste(dost(sv, 3), oyuncu(sv).getScoreboardName()));
			int[] bekleyen = s.computeOnServer(sv -> SecimTakasi.sayilar());
			s.runOnServer(SecimTakasi::testSureleriBitir);
			c.waitTicks(3);
			int[] dustu = s.computeOnServer(sv -> SecimTakasi.sayilar());
			kontrol("suresi dolan istek duser", bekleyen[0] + "->" + dustu[0], bekleyen[0] == 1 && dustu[0] == 0);

			// --- Son takasKapanis sn: bekleyen düşer, yeni istek reddedilir ---
			s.runOnServer(sv -> SecimTakasi.iste(oyuncu(sv), dost(sv, 3).getScoreboardName())); // bot: hemen takas
			s.runOnServer(sv -> SecimTakasi.ret(oyuncu(sv)));
			String insanIstek = s.computeOnServer(sv -> String.valueOf(SecimTakasi.iste(dost(sv, 0), oyuncu(sv).getScoreboardName())));
			int kapanis = (int) Math.round(LolVeri.mac("takasKapanis") * 20);
			s.runOnServer(sv -> Mac.turSayaci(kapanis));
			c.waitTicks(3);
			String kapali = s.computeOnServer(sv -> SecimTakasi.sayilar()[0] + " " + SecimTakasi.iste(dost(sv, 0), oyuncu(sv).getScoreboardName()));
			kontrol("son " + kapanis / 20 + " sn: bekleyen istek dustu, yeni istek reddedildi", insanIstek + " | " + kapali,
					insanIstek.equals("null") && kapali.startsWith("0 ") && kapali.contains("takas_kapandi"));

			// --- Sıfırlama ---
			int o2 = bekle(20 * 10, sv -> Mac.asama() == Mac.Asama.OYUN);
			int[] sifir = s.computeOnServer(sv -> SecimTakasi.sayilar());
			boolean kayit = MacDurumu.kayitlar().contains("SecimTakasi");
			kontrol("mac basinda takas durumu silindi, defterde kayitli", sifir[0] + "/" + sifir[1] + " t=" + o2 + " kayit=" + kayit,
					o2 >= 0 && sifir[0] == 0 && sifir[1] == 0 && kayit);
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);

			// --- Çeviri ---
			List<String> eksik = SiraliSecimTest.ceviriEksik();
			for (String k : List.of("sampiyonlar.secim.takas_iste", "sampiyonlar.secim.takas_geldi", "sampiyonlar.secim.takas_kabul",
					"sampiyonlar.secim.takas_ret", "sampiyonlar.secim.takas_oldu", "sampiyonlar.secim.takas_kapandi")) {
				String tr = c.computeOnClient(mc -> net.minecraft.client.resources.language.I18n.get(k).equals(k) ? "yok" : "var");
				if (!tr.equals("var")) eksik.add("tr yok: " + k);
			}
			kontrol("takas metinleri iki dilde", eksik, eksik.isEmpty());

			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runCommand("vadi bot temizle");
			s.runCommand("execute as @p run vadi ayril");
			if (Lobi.acik()) s.runOnServer(sv -> Lobi.kapat(sv, false));
			Minyonlar.dalgalarKapali = false;
			s.runCommand("gamemode creative @p");
		}
		bitir("Seçim takası");
	}

	/** Mavi takımdaki i. bot (insanın takım arkadaşı). */
	private static Bot dost(MinecraftServer sv, int i) {
		List<Bot> l = new ArrayList<>();
		for (Bot b : Botlar.hepsi()) if (Takimlar.MAVI.equals(Takimlar.takimi(b))) l.add(b);
		l.sort(java.util.Comparator.comparing(Bot::getScoreboardName));
		return l.get(i);
	}

	private static Bot kirmiziBot(MinecraftServer sv) {
		for (Bot b : Botlar.hepsi()) if (Takimlar.KIRMIZI.equals(Takimlar.takimi(b))) return b;
		throw new IllegalStateException("kirmizi bot yok");
	}

	private void tikla(int[] n) {
		if (n[0] < 0) {
			satir("tiklanacak yer yok");
			return;
		}
		c.getInput().setCursorPos(n[0], n[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
	}
}
