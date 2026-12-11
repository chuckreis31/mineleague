package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.SecimEkrani;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Şampiyon seçim ekranı: alfabetik sıra (gösterilen dile göre, Türkçe harf sırası), arama kutusu (gerçek klavyeyle:
 * Türkçe karakter ve büyük/küçük harf duyarsız, LoL adıyla da), maç seçiminde Esc ile kapatınca sohbete "yeniden aç" mesajı
 * ve /sampiyon ile seçim süresince yeniden açılması.
 */
@Katman(Katman.HIZLI)
public class SecimEkraniTest extends TestTabani {
	public SecimEkraniTest() {
		super("SECIM");
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -45);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 135);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			dilSec("tr_tr", "Şampiyonunu Seç"); // Türkçe harf sırası ve /sampiyon ölçülsün
			String hata = s.computeOnServer(Mac::baslat);
			c.waitTicks(15);
			kontrol("mac secim asamasi, ekran acildi", 0, hata == null && Mac.asama() == Mac.Asama.SECIM
					&& c.computeOnClient(mc -> mc.gui.screen() instanceof SecimEkrani));

			// --- Alfabetik (Türkçe harf sırası) ---
			List<String> sira = c.computeOnClient(SecimEkrani::gosterilenler);
			List<String> adlar = c.computeOnClient(mc -> {
				List<String> l = new ArrayList<>();
				for (String id : SecimEkrani.gosterilenler(mc)) l.add(com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(id).getString());
				return l;
			});
			System.out.println("[SECIM] sira: " + adlar);
			java.text.Collator k = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("tr-TR"));
			boolean sirali = true;
			for (int i = 1; i < adlar.size(); i++) if (k.compare(adlar.get(i - 1), adlar.get(i)) > 0) sirali = false;
			int toplam = com.kuzencraft.sampiyonlar.champion.ChampionRegistry.all().size();
			kontrol("butun sampiyonlar alfabetik (tr Collator)", sira.size(), sirali && sira.size() == toplam);
			// Alfabetik uçlar: Aatrox yok, Ahri en başta ve Zyra en sonda
			int ahri = sira.indexOf("tilki_buyucu"), zyra = sira.indexOf("diken_bahcivan");
			kontrol("Alfabetik sira: Ahri basta, Zyra sonda", ahri, ahri == 0 && zyra == toplam - 1);
			c.takeScreenshot("secim-alfabetik");

			// --- Arama: gerçek klavye; kutu açılışta odakta ---
			int[] kutu = c.computeOnClient(SecimEkrani::aramaKutusu);
			kontrol("arama kutusu acilista odakta", kutu[2], kutu[2] == 1);
			c.getInput().typeChars("VAYNE");
			c.waitTicks(3);
			List<String> vayne = c.computeOnClient(SecimEkrani::gosterilenler);
			// LoL adıyla arama yalnız LoL kopyasında (icerik/lol: arama_takma_adlari.json); özgün modda LoL adı hiçbir şey bulmaz (Ar-Ge 20)
			boolean takmaAdVar = SecimEkrani.class.getResource("/assets/sampiyonlar/arama_takma_adlari.json") != null;
			if (takmaAdVar) kontrol("LoL adiyla arama (VAYNE -> Gece Avcisi)", vayne.size(), vayne.equals(List.of("gece_avcisi")));
			else kontrol("ozgun sette LoL adiyla arama bos (VAYNE)", vayne.size(), vayne.isEmpty());
			c.takeScreenshot("secim-arama-lol-adi");
			if (takmaAdVar) {
				// Her şampiyonun LoL adı var (yeni parti eklenince araclar/arama_takma_adlari.py unutulmasın) + dükkânda LoL adı / kısaltma
				List<String> adsiz = c.computeOnClient(cl -> com.kuzencraft.sampiyonlar.champion.ChampionRegistry.all().stream()
						.map(ch -> ch.id()).filter(id -> !SecimEkrani.takmaAdiVar(id)).toList());
				kontrol("her sampiyonun LoL adiyla aramasi var " + adsiz, adsiz.size(), adsiz.isEmpty());
				// Beklenen adlar dosyadan (kaynakta LoL eşya adı yazılmaz; açık depoya bu dosya girmez): her eşyanın her adı/kısaltması
				// kendi eşyasını bulur, ilk eşyanın adı ikinci eşyayı bulmaz
				boolean esya = true;
				String ilk = null, ikinci = null, ilkAd = null;
				try (java.io.InputStream in = SecimEkraniTest.class.getResourceAsStream("/assets/sampiyonlar/arama_esya_takma_adlari.json")) {
					if (in == null) esya = false;
					else for (var e : com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) {
						if (!e.getValue().isJsonArray()) continue;
						for (var a : e.getValue().getAsJsonArray()) {
							String id = e.getKey(), ad = a.getAsString();
							if (!c.computeOnClient(cl -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.aramayaUyar(id, SecimEkrani.normal(ad)))) esya = false;
						}
						if (ilk == null) { ilk = e.getKey(); ilkAd = e.getValue().getAsJsonArray().get(0).getAsString(); }
						else if (ikinci == null) ikinci = e.getKey();
					}
				} catch (java.io.IOException ex) {
					throw new RuntimeException(ex);
				}
				String ik = ikinci, ia = ilkAd;
				if (ik != null && c.computeOnClient(cl -> com.kuzencraft.sampiyonlar.client.DukkanEkrani.aramayaUyar(ik, SecimEkrani.normal(ia)))) esya = false;
				kontrol("dukkanda LoL adiyla arama (her esya adi ve kisaltmasi kendi esyasini bulur)", esya ? 1 : 0, esya);
			}
			sil(5);
			c.getInput().typeChars("kaisa");
			c.waitTicks(3);
			List<String> kaisa = c.computeOnClient(SecimEkrani::gosterilenler);
			kontrol("Noktalama duyarsiz (kaisa -> Kai'Sa)", kaisa.size(), kaisa.contains("bosluk_gezgini"));
			sil(5);
			c.getInput().typeChars("chogath");
			c.waitTicks(3);
			List<String> cho = c.computeOnClient(SecimEkrani::gosterilenler);
			kontrol("Kesme duyarsiz (chogath -> Cho'Gath)", cho.size(), cho.contains("doymaz_canavar"));
			sil(7);
			c.getInput().typeChars("YASUO");
			c.waitTicks(3);
			List<String> yasuo = c.computeOnClient(SecimEkrani::gosterilenler);
			System.out.println("[SECIM] YASUO: " + yasuo);
			kontrol("buyuk harf (YASUO -> ruzgar_kilici)", yasuo.size(), yasuo.contains("ruzgar_kilici"));
			c.takeScreenshot("secim-arama-muhafiz");
			sil(5);
			c.getInput().typeChars("zzqq");
			c.waitTicks(3);
			kontrol("eslesme yok -> bos liste", 0, c.computeOnClient(SecimEkrani::gosterilenler).isEmpty());
			c.takeScreenshot("secim-arama-sonuc-yok");
			sil(4);
			c.waitTicks(3);
			kontrol("arama silinince hepsi geri", 0, c.computeOnClient(SecimEkrani::gosterilenler).size() == toplam);

			// --- Esc ile seçmeden kapat: sohbete mesaj; /sampiyon (gerçek istemci komutu) yeniden açar ---
			int mesaj0 = SecimEkrani.yenidenAcMesajSayisi;
			c.getInput().pressKey(InputConstants.KEY_ESCAPE);
			c.waitTicks(5);
			boolean kapandi = c.computeOnClient(mc -> mc.gui.screen() == null);
			kontrol("Esc: ekran kapandi, 'yeniden ac' mesaji yazildi", SecimEkrani.yenidenAcMesajSayisi - mesaj0,
					kapandi && SecimEkrani.yenidenAcMesajSayisi == mesaj0 + 1);
			String komut = c.computeOnClient(mc -> {
				var t = SecimEkrani.yenidenAcMesaji();
				String[] bulunan = {""};
				t.visit((st, metin) -> {
					if (st.getClickEvent() instanceof net.minecraft.network.chat.ClickEvent.RunCommand r) bulunan[0] = r.command();
					return java.util.Optional.empty();
				}, net.minecraft.network.chat.Style.EMPTY);
				return bulunan[0];
			});
			kontrol("mesajdaki komut tiklanabilir (/sampiyon)", 0, komut.equals("/sampiyon"));
			c.waitTicks(5);
			c.takeScreenshot("secim-kapandi-mesaj");
			c.runOnClient(mc -> mc.player.connection.sendCommand(komut.substring(1)));
			c.waitTicks(10);
			boolean yeniden = c.computeOnClient(mc -> mc.gui.screen() instanceof SecimEkrani);
			kontrol("/sampiyon secim suresince ekrani yeniden acti", yeniden ? 1 : 0, yeniden && Mac.asama() == Mac.Asama.SECIM);
			// İngilizce takma ad da (/champion)
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(3);
			c.runOnClient(mc -> mc.player.connection.sendCommand("champion"));
			c.waitTicks(10);
			boolean ing = c.computeOnClient(mc -> mc.gui.screen() instanceof SecimEkrani);
			kontrol("/champion da acar", ing ? 1 : 0, ing);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			dilSec("en_us", "Choose Your Champion");
			String ingKomut = c.computeOnClient(mc -> SecimEkrani.yenidenAcMesaji().getString());
			kontrol("Ingilizcede mesaj /champion der", 0, ingKomut.contains("/champion"));

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			Minyonlar.dalgalarKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Seçim ekranı testleri başarısız: " + hatalar);
	}

	private void dilSec(String dil, String baslik) {
		c.runOnClient(mc -> {
			mc.options.languageCode = dil;
			mc.getLanguageManager().setSelected(dil);
			mc.reloadResourcePacks();
		});
		c.waitFor(mc -> mc.gui.overlay() == null
				&& net.minecraft.locale.Language.getInstance().getOrDefault("sampiyonlar.secim.baslik").equals(baslik), 20 * 60);
	}

	private void sil(int n) {
		for (int i = 0; i < n; i++) c.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		c.waitTicks(2);
	}
}
