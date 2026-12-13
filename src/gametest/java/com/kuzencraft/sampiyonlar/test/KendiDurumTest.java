package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.GorunumAyarEkrani;
import com.kuzencraft.sampiyonlar.client.GorunumAyari;
import com.kuzencraft.sampiyonlar.client.KendiDurumHud;
import com.kuzencraft.sampiyonlar.client.KuleUyari;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.network.KuleUyariPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.HasarYonu;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.locale.Language;

/**
 * Ar-Ge 27 C kendi durumum (client/KendiDurumHud, stat/HasarYonu) ve görünüm ayar ekranı:
 * <ul>
 * <li>görünen kaynaktan hasar: yön gelir, ekran kenarı kırmızı parlar; kaynak dönünce yay yana döner;</li>
 * <li><b>sisteki kaynaktan hasar: yön GİTMEZ</b> (sunucu sayacı ve istemci paketi), yalnız yönsüz parlama;</li>
 * <li>eşiğin altındaki küçük hasarda parlama yok; düşük canda kalıcı kenar; sersemletmede ortada gösterge ve "Stunned!"
 * eylem çubuğu yazısı susar; kule uyarısı + düşük can + hasar + KK birlikteyken kırmızı kenar tavanı aşmaz;</li>
 * <li>ayar bayrakları kapalıyken hiçbiri çizilmez; eski savaş sayısı tercihi aktarılır;</li>
 * <li>{@code /mineleague gorunum} ayar ekranını açar; ekran TR ve EN'de yerleşim sorunsuz.</li>
 * </ul>
 * Kareler: {@code build/run/clientGameTest/screenshots/kendidurumtest-*.png}.
 */
@Katman(Katman.ORTA)
public class KendiDurumTest extends GorunumOrtak {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			macKur(List.of());
			rakipKur();
			c.runOnClient(mc -> {
				GorunumAyari.varsayilan();
				KendiDurumHud.sifirla();
			});

			// 1. Görünen kaynak (önümde): yön + parlama
			int yonlu0 = s.computeOnServer(sv -> HasarYonu.yonlu);
			vur(160);
			kontrol("gorunen kaynak: yon geldi", sonYon(), sonYon() == 1);
			kontrol("gorunen kaynak: sunucu yonlu sayaci", s.computeOnServer(sv -> HasarYonu.yonlu) - yonlu0,
					s.computeOnServer(sv -> HasarYonu.yonlu) > yonlu0);
			c.waitTick();
			float kirmizi = c.computeOnClient(mc -> KendiDurumHud.sonKenar[0]);
			kontrol("hasar parlamasi cizildi", kirmizi, kirmizi > 0.05F);
			kontrol("yon yayi cizildi", c.computeOnClient(mc -> KendiDurumHud.sonYay), c.computeOnClient(mc -> KendiDurumHud.sonYay) >= 1);
			ekran("hasar_yonu_on");
			// Sola dönünce kaynak sağımda kalır: yay sağa döner (ekran görüntüsü)
			s.runCommand("tp @p " + BEN.x + " " + BEN.y + " " + BEN.z + " 90 0");
			c.waitTicks(30);
			vur(160);
			c.waitTick();
			ekran("hasar_yonu_yan");
			benBurada();

			// 2. Sisteki kaynak: yön gitmez, yalnız yönsüz parlama
			siseGotur();
			int yonlu1 = s.computeOnServer(sv -> HasarYonu.yonlu), yonsuz1 = s.computeOnServer(sv -> HasarYonu.yonsuz);
			boolean siste = s.computeOnServer(sv -> Sis.gizliMi(Takimlar.MAVI, bul(sv, RAKIP)));
			kontrol("rakip gercekten siste", (Object) siste, siste);
			c.waitTicks(30);
			vur(160);
			kontrol("SISTEKI KAYNAKTAN YON GITMEZ (istemci paketi)", sonYon(), sonYon() == 0);
			kontrol("sisteki kaynak: sunucu yonlu sayaci artmadi", s.computeOnServer(sv -> HasarYonu.yonlu) - yonlu1,
					s.computeOnServer(sv -> HasarYonu.yonlu) == yonlu1);
			kontrol("sisteki kaynak: yonsuz sayildi", s.computeOnServer(sv -> HasarYonu.yonsuz) - yonsuz1,
					s.computeOnServer(sv -> HasarYonu.yonsuz) > yonsuz1);
			float oran = c.computeOnClient(mc -> KendiDurumHud.sonOran);
			c.waitTick();
			kontrol("sisteki kaynak: yine de yonsuz parlama", oran, oran > 0 && c.computeOnClient(mc -> KendiDurumHud.sonKenar[0]) > 0.05F);
			kontrol("sisteki kaynak: yay yok", c.computeOnClient(mc -> KendiDurumHud.sonYay), c.computeOnClient(mc -> KendiDurumHud.sonYay) == 0);
			ekran("hasar_sisten");
			gorunureGetir();

			// 3. Küçük hasar: parlama yok
			c.waitTicks(30);
			vur(4);
			c.waitTick();
			float kucuk = c.computeOnClient(mc -> KendiDurumHud.sonKenar[0]);
			kontrol("esik alti kucuk hasar: parlama yok", kucuk, kucuk < 0.01F);

			// 4. Düşük can: kalıcı kenar
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.18F));
			c.waitTicks(20);
			float dusuk = c.computeOnClient(mc -> KendiDurumHud.sonKenar[0]);
			kontrol("dusuk can kenari", dusuk, dusuk > 0.05F);
			ekran("dusuk_can");

			// 5. Sersemletme: ortada gösterge, eylem çubuğu yazısı susar
			int sus0 = c.computeOnClient(mc -> KendiDurumHud.susturulan);
			s.runOnServer(sv -> KitleKontrol.sersemlet(oyuncu(sv), 70));
			int t = -1;
			for (int i = 0; i < 40 && t < 0; i++) {
				if (c.computeOnClient(mc -> KendiDurumHud.sonKk).equals("kk_sersem")) t = i;
				else c.waitTick();
			}
			kontrol("sersem: ortada KK gostergesi", t, t >= 0);
			kontrol("sersem: \"Stunned!\" eylem cubugu yazisi sustu", c.computeOnClient(mc -> KendiDurumHud.susturulan) - sus0,
					c.computeOnClient(mc -> KendiDurumHud.susturulan) > sus0);
			ekran("kk_sersem");

			// 6. Hepsi birden: düşük can + kule + hasar + KK → kırmızı tavanı aşılmaz
			c.runOnClient(mc -> KuleUyari.al(new KuleUyariPayload(987654, true)));
			// Can %25'e çekilir: hasar sonrası düşük can eşiğinde kalır ama ölmez (ölünce HUD çizilmez)
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.25F));
			vur(60);
			float enCok = 0;
			for (int i = 0; i < 8; i++) {
				enCok = Math.max(enCok, c.computeOnClient(mc -> KendiDurumHud.sonKenar[0]));
				if (i == 1) ekran("hepsi_birden");
				c.waitTick();
			}
			kontrol("hepsi birden: kirmizi kenar tavani (0.55)", enCok, enCok <= 0.551F && enCok > 0.2F);
			kontrol("kule uyarisi ayri bicimde cizildi (kose cercevesi)", c.computeOnClient(mc -> KuleUyari.sonAlfa),
					c.computeOnClient(mc -> KuleUyari.sonAlfa) > 0);
			c.runOnClient(mc -> KuleUyari.al(new KuleUyariPayload(987654, false)));
			c.waitTicks(80); // sersem biter

			// 7. Ayarlar kapalı: hiçbiri çizilmez
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
			c.runOnClient(mc -> {
				GorunumAyari a = GorunumAyari.get();
				a.hasarKenarUyarisi = false;
				a.dusukCanUyarisi = false;
				a.kkOrtaGosterge = false;
				a.hasarYonu = false;
				KendiDurumHud.sifirla();
			});
			vur(160);
			s.runOnServer(sv -> {
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.18F);
				KitleKontrol.sersemlet(oyuncu(sv), 40);
			});
			c.waitTicks(10);
			float[] kapali = c.computeOnClient(mc -> KendiDurumHud.sonKenar.clone());
			kontrol("ayar kapali: kenar yok", kapali[0] + kapali[1], kapali[0] == 0 && kapali[1] == 0);
			String kkYay = c.computeOnClient(mc -> KendiDurumHud.sonKk + "/" + KendiDurumHud.sonYay);
			kontrol("ayar kapali: KK gostergesi ve yay yok", (Object) kkYay, kkYay.equals("/0"));
			c.runOnClient(mc -> GorunumAyari.varsayilan());
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
			c.waitTicks(50);

			// 8. Eski savaş sayısı tercihi ("0" = kapalı) ilk yüklemede aktarılır
			boolean aktarildi = c.computeOnClient(mc -> {
				try {
					Path p = Files.createTempFile("sampiyonlar_savas_sayilari", ".txt");
					Files.writeString(p, "0", StandardCharsets.UTF_8);
					GorunumAyari a = new GorunumAyari();
					GorunumAyari.eskiTercihler(a, p);
					GorunumAyari b = new GorunumAyari();
					Files.writeString(p, "1", StandardCharsets.UTF_8);
					GorunumAyari.eskiTercihler(b, p);
					Files.deleteIfExists(p);
					return !a.savasYazilari && b.savasYazilari;
				} catch (java.io.IOException e) {
					return false;
				}
			});
			kontrol("eski savas sayisi tercihi aktarildi", aktarildi, aktarildi);

			// 9. Ayar ekranı: komutla açılır, TR ve EN'de yerleşim sorunsuz
			String ilkDil = c.computeOnClient(mc -> mc.options.languageCode);
			if (!ilkDil.equals("tr_tr")) dilSec("tr_tr");
			s.runCommand("execute as @p run mineleague gorunum");
			int ac = -1;
			for (int i = 0; i < 40 && ac < 0; i++) {
				if (c.computeOnClient(mc -> mc.gui.screen() instanceof GorunumAyarEkrani)) ac = i;
				else c.waitTick();
			}
			kontrol("/mineleague gorunum ekrani acti", ac, ac >= 0);
			c.waitTicks(3);
			List<String> sorun = c.computeOnClient(GorunumAyarEkrani::yerlesimSorunlari);
			kontrol("ayar ekrani yerlesimi (tr)", sorun, sorun.isEmpty());
			c.takeScreenshot(ekranOnEki + "ayar_ekrani_tr");
			dilSec("en_us");
			if (!(c.computeOnClient(mc -> mc.gui.screen() instanceof GorunumAyarEkrani))) {
				c.runOnClient(mc -> mc.gui.setScreen(new GorunumAyarEkrani()));
				c.waitTicks(3);
			}
			sorun = c.computeOnClient(GorunumAyarEkrani::yerlesimSorunlari);
			kontrol("ayar ekrani yerlesimi (en)", sorun, sorun.isEmpty());
			c.takeScreenshot(ekranOnEki + "ayar_ekrani_en");
			c.runOnClient(mc -> mc.gui.setScreen(null));
			// EN'de KK göstergesi
			s.runOnServer(sv -> KitleKontrol.sersemlet(oyuncu(sv), 70));
			for (int i = 0; i < 40 && !c.computeOnClient(mc -> KendiDurumHud.sonKk).equals("kk_sersem"); i++) c.waitTick();
			vur(160);
			c.waitTick();
			ekran("kk_hasar_en");
			if (!ilkDil.equals("en_us")) dilSec(ilkDil);
			c.runOnClient(mc -> GorunumAyari.varsayilan());
			kapat();
		}
		bitir("Kendi durumum");
	}

	/** Rakipten bana büyü hasarı (LoL), paketin gelmesini bekler. */
	private void vur(double miktar) {
		int once = c.computeOnClient(mc -> KendiDurumHud.alinan);
		s.runOnServer(sv -> Hasar.yetenek(bul(sv, RAKIP), oyuncu(sv), miktar, Hasar.Tur.BUYU));
		for (int i = 0; i < 10 && c.computeOnClient(mc -> KendiDurumHud.alinan) == once; i++) c.waitTick();
	}

	private int sonYon() {
		return c.computeOnClient(mc -> KendiDurumHud.sonYonSayisi);
	}

	private void dilSec(String dil) {
		c.runOnClient(mc -> {
			mc.options.languageCode = dil;
			mc.getLanguageManager().setSelected(dil);
			mc.reloadResourcePacks();
		});
		String hedef = dil.equals("en_us") ? "Display" : dil.equals("tr_tr") ? "Görünüm" : null;
		c.waitFor(mc -> mc.gui.overlay() == null && (hedef == null || Language.getInstance().getOrDefault("sampiyonlar.gorunum.baslik").equals(hedef)), 20 * 60);
	}
}
