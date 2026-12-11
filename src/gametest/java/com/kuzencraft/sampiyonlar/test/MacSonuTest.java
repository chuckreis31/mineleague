package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.client.MacSonuEkrani;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.mac.Geribildirim;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacKaydi;
import com.kuzencraft.sampiyonlar.mac.MacSonu;
import com.kuzencraft.sampiyonlar.mac.Totem;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.UzakGonderici;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.MacSonuPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Maç sonu ekranı: sayaçlar (şampiyona verilen / alınan hasar, iyileştirme + kalkan, totem, takım kule/ejder/Baron) doğru
 * sayılıyor mu, maç bitince ekran herkese açılıyor mu, sekmeler, Esc ile kapatma ve {@code /sampiyon sonuc} ile yeniden açma.
 * Ekran görüntüleri: mac-sonu-ozet, mac-sonu-grafik, mac-sonu-dolu (10 oyunculu örnek tablo).
 */
@Katman(Katman.GECE)
public class MacSonuTest extends TestTabani {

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
			com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(40.5, -60, 40.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("baslat", hata == null ? 1 : 0, hata == null);
			c.waitTicks(5);
			s.runOnServer(sv -> {
				ModNetworking.sec(oyuncu(sv), "kasif"); // seçimde kilitler
				Mac.istatistik(oyuncu(sv)).kilitli = true;
				Mac.secimSayaci(2);
			});
			c.waitTicks(10);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			kontrol("oyun basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @p 20.5 -60 20.5 0 0");
			c.waitTicks(5);

			// --- Şampiyona verilen hasar: düşman kuklasına yetenek (Hasar boru hattı) ---
			double[] hasar = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Kukla k = Kukla.oyuncuyaKoy(p, false, 4);
				float a = Hasar.yetenek(p, k, 150, Hasar.Tur.BUYU);
				k.damageCooldownTime = 0;
				float b = Hasar.yetenek(p, k, 100, Hasar.Tur.GERCEK);
				return new double[] {a + b, Mac.istatistik(p).sampiyonHasari};
			});
			kontrol("sampiyona verilen hasar = kuklanin kaybettigi can", hasar[1], hasar[0] > 50 && Math.abs(hasar[0] - hasar[1]) < 0.5);
			// Minyona/yapıya giden sayılmaz: dost kuklaya da sayılmaz
			double dostHasar = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				double once = Mac.istatistik(p).sampiyonHasari;
				Kukla d = Kukla.oyuncuyaKoy(p, true, 4);
				Hasar.yetenek(p, d, 100, Hasar.Tur.GERCEK);
				return Mac.istatistik(p).sampiyonHasari - once;
			});
			kontrol("dost kuklaya hasar sayilmaz", dostHasar, dostHasar == 0);

			// --- Alınan hasar: birimden (kukla saldırısı gibi) ---
			double[] alinan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Kukla k = sv.overworld().getEntitiesOfClass(Kukla.class, p.getBoundingBox().inflate(20), x -> !x.dost()).getFirst();
				double once = Mac.istatistik(p).alinanHasar;
				p.damageCooldownTime = 0;
				float kayip = Hasar.birimden(k, p, 120, true);
				return new double[] {kayip, Mac.istatistik(p).alinanHasar - once};
			});
			kontrol("alinan hasar sayildi", alinan[1], alinan[0] > 50 && Math.abs(alinan[0] - alinan[1]) < 0.5);

			// --- İyileştirme + kalkan (Destek) ---
			double[] iyi = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				double once = Mac.istatistik(p).iyilestirme;
				p.setHealth(p.getMaxHealth() - 200);
				Destek.iyilestir(p, 80);
				Destek.iyilestir(p, 500); // 120 eksik kalmıştı: yalnız 120 sayılır
				Destek.kalkan(p, 60, 100);
				return new double[] {Mac.istatistik(p).iyilestirme - once};
			});
			kontrol("iyilestirme 80 + 120 (tasma sayilmaz) + kalkan 60 = 260", iyi[0], Math.abs(iyi[0] - 260) < 1);

			// --- Totem: dikilen ve kırılan ---
			int[] dikildi = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setXRot(60);
				Totem t = Totemler.koy(p, true);
				Totem rakip = Totemler.olustur(sv.overworld(), p.position().add(1.5, 0, 0), "kirmizi", true, null, -1);
				return new int[] {t == null ? 0 : 1, rakip.getId()};
			});
			c.waitTicks(20); // görüş (sis) hesaplansın: rakip totem hedeflenebilsin
			for (int i = 0; i < 12; i++) {
				boolean canli = s.computeOnServer(sv -> {
					var t = sv.overworld().getEntity(dikildi[1]);
					if (t == null || !t.isAlive()) return false;
					com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), (Totem) t);
					return true;
				});
				if (!canli) break;
				c.waitTicks(40);
			}
			int[] totem = s.computeOnServer(sv -> {
				Mac.Istatistik ist = Mac.istatistik(oyuncu(sv));
				return new int[] {dikildi[0], ist.totemKoyulan, sv.overworld().getEntity(dikildi[1]) == null ? 1 : 0, ist.totemKirilan};
			});
			kontrol("totem dikildi sayildi", totem[1], totem[0] == 1 && totem[1] == 1);
			kontrol("rakip totem kirildi sayildi", totem[3], totem[2] == 1 && totem[3] == 1);

			// --- Takım toplamları + örnek oyuncu satırı ---
			s.runOnServer(sv -> {
				MacSonu.yapiYikildi("mavi", false);
				MacSonu.yapiYikildi("mavi", false);
				MacSonu.yapiYikildi("mavi", true);
				MacSonu.epik("mavi", false);
				MacSonu.epik("kirmizi", true);
				Mac.Istatistik ist = Mac.istatistik(oyuncu(sv));
				ist.oldurme = 4;
				ist.olum = 1;
				ist.asist = 3;
				ist.minyon = 87;
				ist.altin = 6420;
				ist.esyalar.set(0, "minecraft:diamond_sword");
				ist.esyalar.set(1, "minecraft:iron_chestplate");
				ist.esyalar.set(com.kuzencraft.sampiyonlar.mac.Totemler.YUVA, "minecraft:ender_eye");
				Mac.oyunSuresiAyarla(14 * 60 * 20 + 33 * 20);
			});
			double sunucuHasar = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).sampiyonHasari);

			// --- Maç biter (teslim / Nexus aynı yol: Mac.bitir) → ekran açılır ---
			s.runOnServer(sv -> Mac.bitir(sv, "mavi"));
			c.waitTicks(10);
			boolean acik = c.computeOnClient(mc -> MacSonuEkrani.acik());
			MacSonuPayload p = c.computeOnClient(mc -> MacSonuEkrani.son);
			kontrol("mac bitti: ekran acildi", acik ? 1 : 0, acik && p != null);
			if (p != null) {
				MacSonuPayload.Satir sa = p.satirlar().getFirst();
				kontrol("tablo: kazanan mavi, sure 14:33", p.sureSn(), p.kazanan() == 0 && p.sureSn() == 14 * 60 + 33);
				kontrol("tablo: K/O/A 4/1/3, minyon 87, altin 6420, seviye", sa.oldurme() * 100 + sa.olum() * 10 + sa.asist(),
						sa.oldurme() == 4 && sa.olum() == 1 && sa.asist() == 3 && sa.minyon() == 87 && sa.altin() == 6420 && sa.seviye() >= 1);
				kontrol("tablo: hasar sunucuyla ayni", sa.hasar(), Math.abs(sa.hasar() - sunucuHasar) <= 1);
				kontrol("tablo: alinan, iyilestirme, totem", sa.iyilestirme(), sa.alinan() >= 50 && Math.abs(sa.iyilestirme() - 260) <= 1
						&& sa.totemKoy() == 1 && sa.totemKir() == 1);
				kontrol("tablo: sampiyon ve esya simgeleri", sa.esyalar().size(), "kasif".equals(sa.sampiyon()) && sa.esyalar().size() == com.kuzencraft.sampiyonlar.network.TabloPayload.ESYA_YUVASI
						&& !sa.esyalar().getFirst().isEmpty());
				MacSonuPayload.Takim m = p.mavi(), k = p.kirmizi();
				kontrol("takim: mavi 2 kule 1 inhib 1 ejder 4 oldurme, kirmizi 1 Baron",
						m.kule() * 1000 + m.inhibitor() * 100 + m.ejder() * 10 + k.baron(),
						m.kule() == 2 && m.inhibitor() == 1 && m.ejder() == 1 && m.baron() == 0 && k.baron() == 1 && m.oldurme() == 4);
				kontrol("MVP: tek oyuncu (kazanan takim)", p.mvp(), p.mvp() == 0);
			}
			c.takeScreenshot("mac-sonu-ozet");

			// Hasar grafiği sekmesi (gerçek tıkla)
			int[] sekme = c.computeOnClient(mc -> MacSonuEkrani.sekmeMerkezi(mc, 1));
			c.getInput().setCursorPos(sekme[0], sekme[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(3);
			c.takeScreenshot("mac-sonu-grafik");
			boolean grafik = c.computeOnClient(mc -> MacSonuEkrani.acik() && grafikSekmesi());
			kontrol("sekme: hasar grafigi", grafik ? 1 : 0, grafik);
			int[] ozet = c.computeOnClient(mc -> MacSonuEkrani.sekmeMerkezi(mc, 0));
			c.getInput().setCursorPos(ozet[0], ozet[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(3);

			// Esc kapatır, kendiliğinden yeniden açılmaz; komut yeniden açar
			c.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
			c.waitTicks(10);
			boolean kapandi = c.computeOnClient(mc -> !MacSonuEkrani.acik() && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen));
			kontrol("Esc: ekran kapandi, acik kalmadi", kapandi ? 1 : 0, kapandi);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runCommand("execute as @p run sampiyon sonuc");
			c.waitTicks(5);
			boolean yeniden = c.computeOnClient(mc -> MacSonuEkrani.acik());
			kontrol("/sampiyon sonuc yeniden acti", yeniden ? 1 : 0, yeniden);
			macVerisi();

			// Lobiye dönüş akışı bozulmaz: 10 sn sonra maç sıfırlanır, tablo saklı kalır
			c.waitTicks(11 * 20);
			boolean bekleme = Mac.asama() == Mac.Asama.BEKLEME;
			boolean saklandi = s.computeOnServer(sv -> MacSonu.son() != null && MacSonu.son().satirlar().size() == 1);
			kontrol("sifirlama: beklemeye dondu, tablo saklandi", bekleme && saklandi ? 1 : 0, bekleme && saklandi);
			boolean hala = c.computeOnClient(mc -> MacSonuEkrani.acik());
			kontrol("lobiye donuste ekran acik kaldi", hala ? 1 : 0, hala);
			c.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
			c.waitTicks(10);
			boolean kapali = c.computeOnClient(mc -> !MacSonuEkrani.acik());
			kontrol("kapatinca tekrar acilmaz", kapali ? 1 : 0, kapali);

			// 5'e 5 örnek tablo (görsel düzen; istemcide)
			c.runOnClient(mc -> MacSonuEkrani.al(ornek()));
			c.waitTicks(5);
			c.takeScreenshot("mac-sonu-dolu");
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(3);
			c.runOnClient(mc -> MacSonuEkrani.al(ornek()));
			c.waitTicks(2);
			c.getInput().setCursorPos(c.computeOnClient(mc -> MacSonuEkrani.sekmeMerkezi(mc, 1))[0], c.computeOnClient(mc -> MacSonuEkrani.sekmeMerkezi(mc, 1))[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(3);
			c.takeScreenshot("mac-sonu-dolu-grafik");
			int mvp = ornek().mvp();
			kontrol("ornek: MVP kazanan takimin en yuksek KDA+hasari", mvp, mvp == 1);
			c.runOnClient(mc -> MacSonuEkrani.birak(false));
			c.waitTicks(3);
			s.runOnServer(Kukla::temizle);
			s.runCommand("execute as @p run vadi ayril");
		}
		com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = false;
		if (!hatalar.isEmpty()) throw new AssertionError("Maç sonu testleri başarısız: " + hatalar);
	}

	/**
	 * Maç kaydı (dünya/mineleague/maclar/*.json), /geribildirim (+ /feedback) ve uzak gönderici: kapalıyken (varsayılan) ve
	 * yerel olmayan http adresinde hiç ağ çağrısı yok; açıkken yalnız sahte yerel sunucuya, ad ve UUID'siz gövde.
	 */
	private void macVerisi() {
		// --- Maç kaydı ---
		java.nio.file.Path dosya = MacKaydi.sonDosya();
		kontrol("mac kaydi yazildi (mineleague/maclar)", dosya == null ? 0 : 1, dosya != null && java.nio.file.Files.exists(dosya)
				&& dosya.getParent().getFileName().toString().equals("maclar") && dosya.getParent().getParent().getFileName().toString().equals("mineleague"));
		String uuid = s.computeOnServer(sv -> oyuncu(sv).getUUID().toString());
		try {
			JsonObject k = JsonParser.parseString(java.nio.file.Files.readString(dosya)).getAsJsonObject();
			System.out.println("[MACSONU] kayit: " + k);
			JsonObject o = k.getAsJsonArray("oyuncular").get(0).getAsJsonObject();
			kontrol("kayit: macId = dosya adi, surum, sure 873, kazanan mavi", k.get("sureSn").getAsInt(),
					dosya.getFileName().toString().equals(k.get("macId").getAsString() + ".json") && !k.get("modSurumu").getAsString().isEmpty()
							&& k.get("sureSn").getAsInt() == 14 * 60 + 33 && "mavi".equals(k.get("kazanan").getAsString())
							&& k.has("baslangic") && k.has("bitis") && k.has("mcSurumu"));
			kontrol("kayit: takim toplamlari (mavi 2 kule 1 inhib, kirmizi 1 Baron)", k.getAsJsonObject("takimlar").getAsJsonObject("mavi").get("kule").getAsInt(),
					k.getAsJsonObject("takimlar").getAsJsonObject("mavi").get("kule").getAsInt() == 2
							&& k.getAsJsonObject("takimlar").getAsJsonObject("mavi").get("inhibitor").getAsInt() == 1
							&& k.getAsJsonObject("takimlar").getAsJsonObject("kirmizi").get("baron").getAsInt() == 1 && k.get("olaylar").isJsonArray());
			kontrol("kayit: oyuncu uuid, ad, bot degil, takim, kazandi, sampiyon, rol, seviye", o.get("seviye").getAsInt(),
					uuid.equals(o.get("uuid").getAsString()) && !o.get("ad").getAsString().isEmpty() && !o.get("bot").getAsBoolean()
							&& "mavi".equals(o.get("takim").getAsString()) && o.get("kazandi").getAsBoolean() && "kasif".equals(o.get("sampiyon").getAsString())
							&& o.has("rol") && o.get("seviye").getAsInt() >= 1);
			kontrol("kayit: KDA 4/1/3, CS 87, altin 6420, hasar, iyilestirme 260, totem", o.get("altin").getAsInt(),
					o.get("oldurme").getAsInt() == 4 && o.get("olum").getAsInt() == 1 && o.get("asist").getAsInt() == 3 && o.get("minyon").getAsInt() == 87
							&& o.get("altin").getAsInt() == 6420 && o.get("sampiyonHasari").getAsInt() > 50 && o.get("alinanHasar").getAsInt() > 50
							&& Math.abs(o.get("iyilestirme").getAsInt() - 260) <= 1 && o.get("totemKoyulan").getAsInt() == 1 && o.get("totemKirilan").getAsInt() == 1);
			kontrol("kayit: 8 esya yuvasi (6 + gorev + totem), runler, 2 buyu", o.getAsJsonArray("esyalar").size(),
					o.getAsJsonArray("esyalar").size() == com.kuzencraft.sampiyonlar.network.TabloPayload.ESYA_YUVASI && "minecraft:diamond_sword".equals(o.getAsJsonArray("esyalar").get(0).getAsString())
							&& o.has("runler") && o.get("runler").getAsString().split(",").length == 9 && o.getAsJsonArray("buyuler").size() == 2);
		} catch (Exception e) {
			kontrol("kayit okunamadi: " + e, 0, false);
		}

		// --- /geribildirim ve /feedback ---
		Geribildirim.beklemeSifirla();
		s.runCommand("execute as @p run geribildirim Kasif biraz guclu, Q cok uzun");
		c.waitTicks(3);
		s.runCommand("execute as @p run geribildirim ikinci hemen yazilamaz");
		Geribildirim.beklemeSifirla();
		s.runCommand("execute as @p run feedback english alias works");
		c.waitTicks(3);
		java.nio.file.Path gb = s.computeOnServer(sv -> MacKaydi.klasor(sv).resolve(Geribildirim.DOSYA));
		try {
			List<String> satir = java.nio.file.Files.readAllLines(gb);
			JsonObject g = JsonParser.parseString(satir.getFirst()).getAsJsonObject();
			kontrol("geribildirim: 2 satir (bekleme 2. yazimi engelledi), metin, surum, macId, uuid", satir.size(),
					satir.size() == 2 && g.get("metin").getAsString().equals("Kasif biraz guclu, Q cok uzun") && g.has("modSurumu")
							&& MacKaydi.sonMacId().equals(g.get("macId").getAsString()) && uuid.equals(g.get("uuid").getAsString())
							&& JsonParser.parseString(satir.get(1)).getAsJsonObject().get("metin").getAsString().equals("english alias works"));
		} catch (Exception e) {
			kontrol("geribildirim okunamadi: " + e, 0, false);
		}

		// --- Uzak gönderici: kapalı (varsayılan) → ağ çağrısı yok ---
		kontrol("gonderici varsayilan kapali, ag cagrisi 0", UzakGonderici.DENEME.get(), !UzakGonderici.acik() && UzakGonderici.DENEME.get() == 0);
		UzakGonderici.testAyari(true, "http://example.com/topla"); // yerel olmayan http: geçersiz
		s.runOnServer(UzakGonderici::mac);
		UzakGonderici.testAyari(false, "https://example.com/topla"); // adres var ama etkin değil
		s.runOnServer(UzakGonderici::mac);
		kontrol("gecersiz adres / etkin degil: ag cagrisi 0", UzakGonderici.DENEME.get(), !UzakGonderici.acik() && UzakGonderici.DENEME.get() == 0);

		// --- Açık + sahte yerel sunucu: gövde anonim ---
		List<String> gelen = java.util.Collections.synchronizedList(new ArrayList<>());
		com.sun.net.httpserver.HttpServer sunucu = null;
		try {
			sunucu = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
			sunucu.createContext("/topla", h -> {
				gelen.add(new String(h.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
				h.sendResponseHeaders(204, -1);
				h.close();
			});
			sunucu.start();
			UzakGonderici.testAyari(true, "http://127.0.0.1:" + sunucu.getAddress().getPort() + "/topla");
			s.runOnServer(UzakGonderici::mac);
			Geribildirim.beklemeSifirla();
			s.runCommand("execute as @p run geribildirim uzak deneme");
			for (int i = 0; i < 100 && (gelen.size() < 2 || UzakGonderici.BASARILI.get() < 2); i++) c.waitTicks(2);
			String ad = s.computeOnServer(sv -> oyuncu(sv).getGameProfile().name());
			boolean anonim = gelen.size() == 2 && gelen.stream().noneMatch(b -> b.contains(uuid) || b.contains("\"" + ad + "\""));
			JsonObject mac = gelen.stream().map(JsonParser::parseString).map(x -> x.getAsJsonObject()).filter(x -> "mac".equals(x.get("tur").getAsString()))
					.findFirst().orElse(null);
			JsonObject oy = mac == null ? null : mac.getAsJsonObject("veri").getAsJsonArray("oyuncular").get(0).getAsJsonObject();
			kontrol("acik + yerel sahte sunucu: 2 gonderim (mac + geribildirim), ad/UUID yok", gelen.size(),
					anonim && oy != null && !oy.has("ad") && oy.get("uuid").getAsString().length() == 16 && "kasif".equals(oy.get("sampiyon").getAsString())
							&& UzakGonderici.BASARILI.get() == 2);
		} catch (java.io.IOException e) {
			kontrol("sahte sunucu kurulamadi: " + e, 0, false);
		} finally {
			UzakGonderici.testAyari(false, "");
			if (sunucu != null) sunucu.stop(0);
		}
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runCommand("execute as @p run sampiyon sonuc");
		c.waitTicks(5);
	}

	private static boolean grafikSekmesi() {
		try {
			var f = MacSonuEkrani.class.getDeclaredField("sekme");
			f.setAccessible(true);
			return f.getInt(null) == 1;
		} catch (ReflectiveOperationException e) {
			return false;
		}
	}

	/** 10 oyunculu örnek tablo (MVP: Bey2, mavi takımın en yüksek KDA + hasarı). */
	private static MacSonuPayload ornek() {
		String[] samp = {"kasif", "tas_dev", "gece_avcisi", "yildiz_sifacisi", "kilic_ustasi", "kurt_avci", "kara_melek", "kor_kiz", "ruzgar_kilici", "derin_dalgic"};
		int[][] v = {
				{3, 2, 9, 140, 9800, 15200, 18400, 2100, 9, 3}, {9, 1, 6, 210, 13400, 28700, 14100, 900, 4, 2}, {5, 3, 11, 38, 8100, 12300, 21800, 300, 6, 1},
				{1, 4, 17, 22, 6900, 6100, 9800, 14800, 21, 6}, {6, 2, 7, 176, 11200, 22400, 16900, 4100, 7, 2},
				{2, 5, 4, 131, 7600, 11800, 23000, 1200, 6, 1}, {4, 4, 3, 188, 9100, 19600, 17500, 700, 5, 3}, {3, 6, 5, 44, 7200, 9900, 26100, 6200, 11, 4},
				{1, 3, 6, 25, 5800, 4300, 11200, 9100, 19, 5}, {3, 6, 2, 152, 8300, 16700, 20400, 2600, 8, 0}};
		String[][] esya = {{"minecraft:diamond_sword", "minecraft:bow", "minecraft:golden_boots"}, {"minecraft:netherite_sword", "minecraft:iron_chestplate"},
				{"minecraft:blaze_rod", "minecraft:book"}, {"minecraft:golden_apple", "minecraft:amethyst_shard"}, {"minecraft:iron_sword", "minecraft:shield"}};
		List<MacSonuPayload.Satir> l = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			List<String> e = new ArrayList<>(java.util.Collections.nCopies(com.kuzencraft.sampiyonlar.network.TabloPayload.ESYA_YUVASI, ""));
			String[] es = esya[i % 5];
			for (int j = 0; j < es.length; j++) e.set(j, es[j]);
			if (i % 5 == 2) e.set(com.kuzencraft.sampiyonlar.network.TabloPayload.GOREV_YUVASI, "minecraft:leather_boots"); // Alt rol görevinin çizme yuvası (A16)
			e.set(com.kuzencraft.sampiyonlar.mac.Totemler.YUVA, i % 3 == 0 ? "minecraft:ender_eye" : "minecraft:spider_eye");
			int[] x = v[i];
			l.add(new MacSonuPayload.Satir(i < 5 ? "Mavi" + (i + 1) : "Kirmizi" + (i - 4), i < 5 ? 0 : 1, samp[i], 13 + (i * 7) % 6, x[0], x[1], x[2], x[3], x[4],
					e, x[5], x[6], x[7], x[8], x[9]));
		}
		return new MacSonuPayload(31 * 60 + 7, 0, new MacSonuPayload.Takim(24, 9, 2, 3, 1), new MacSonuPayload.Takim(16, 4, 0, 1, 0), l);
	}
}
