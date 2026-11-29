package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.KomutDili;
import com.kuzencraft.sampiyonlar.client.GeribildirimEkrani;
import com.kuzencraft.sampiyonlar.client.MacSonuEkrani;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Geribildirim;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacKaydi;
import com.kuzencraft.sampiyonlar.mac.UzakGonderici;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.GeribildirimPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.PaketSiniri;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;

/**
 * Maç sonu geri bildirim penceresi (G1): maç sonu ekranındaki "Geri bildirim ver" düğmesi, pencere kendiliğinden açılmıyor,
 * maç bitince sohbete tıklanır satır (oyuncunun dilinde komut), argümansız {@code /geribildirim} pencereyi açıyor; puan/konu/metin
 * {@code geribildirim.jsonl}'e (puan, konu, kaynak, dil), bekleme süresi, boş ret, 1000 karakter ve denetim karakteri
 * temizliği; metin kutusunda mod tuşları paket yollamıyor. Uzak gönderim: gömülü adres boşken ağ çağrısı 0 ve pencere
 * "yalnız bu sunucuya" diyor; test adresiyle (yerel sahte sunucu) gövde tam sözleşme alanları (ad/UUID yok),
 * {@code gelistiriciyeGeribildirim: false} iken gitmiyor, gömülü adrese maç verisi gitmiyor; eski ayar dosyası yükseltiliyor.
 * Görüntüler: geribildirim-mac-sonu-dugme, geribildirim-bos, geribildirim-dolu, geribildirim-tesekkur, geribildirim-bekle, geribildirim-gelistirici.
 */
public class GeribildirimTest extends TestTabani {
	/** Sahte yerel sunucuya gelen gövdeler ve User-Agent'ları. */
	private final List<String> gelen = Collections.synchronizedList(new ArrayList<>());
	private final List<String> ajan = Collections.synchronizedList(new ArrayList<>());
	private final List<String> sahibeGelen = Collections.synchronizedList(new ArrayList<>());

	public GeribildirimTest() {
		bicim = "%.0f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		com.sun.net.httpserver.HttpServer sunucu = null;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			sunucu = sahteSunucu();
			String gelistiriciAdresi = "http://127.0.0.1:" + sunucu.getAddress().getPort() + "/gb";
			String sahipAdresi = "http://127.0.0.1:" + sunucu.getAddress().getPort() + "/sahip";

			kontrol("jar'daki gomulu adres bos ya da https", UzakGonderici.gomuluAdres(), UzakGonderici.gomuluAdres().isEmpty() || UzakGonderici.gomuluAdres().startsWith("https://"));
			ayarDosyasiYukseltme();

			// --- Maç: kur, başlat ---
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
				ModNetworking.sec(oyuncu(sv), "kasif");
				Mac.istatistik(oyuncu(sv)).kilitli = true;
				Mac.secimSayaci(2);
			});
			c.waitTicks(10);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			kontrol("oyun basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			kontrol("macta pencere yok (kendiliginden acilmaz)", 0, !c.computeOnClient(mc -> GeribildirimEkrani.acik()));

			// --- Maç komutla (nexus yıkılmadan) ve kısa biter: gömülü test adresi açıkken bile maç verisi GİTMEZ (Ar-Ge 12: yarıda/kısa) ---
			UzakGonderici.testGomuluAdres(gelistiriciAdresi);
			int deneme0 = UzakGonderici.DENEME.get();
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			s.runOnServer(sv -> Mac.bitir(sv, "mavi"));
			c.waitTicks(40);
			s.runOnServer(UzakGonderici::mac); // doğrudan da: sahibinin gönderimi kapalı → hiçbir yere
			c.waitTicks(10);
			kontrol("yarida/kisa mac: gomulu adrese mac verisi gitmedi (ag cagrisi, gelen govde)", UzakGonderici.DENEME.get() - deneme0,
					UzakGonderici.DENEME.get() == deneme0 && gelen.isEmpty() && UzakGonderici.MAC_DENEME.get() == 0
							&& UzakGonderici.sonMacVerisi != null && "yarida".equals(UzakGonderici.sonMacVerisi.neden()));
			UzakGonderici.testGomuluAdres(""); // gömülü adres yok (testler jar'daki gerçek adresi kullanmaz)

			boolean macSonu = c.computeOnClient(mc -> MacSonuEkrani.acik());
			boolean pencere = c.computeOnClient(mc -> GeribildirimEkrani.acik());
			kontrol("mac sonu ekrani acik, geri bildirim penceresi KENDILIGINDEN ACILMADI", 0, macSonu && !pencere);

			// Sohbet satırı: bir kez, tıklanır komut oyuncunun dilinde
			String beklenenKomut = "/" + s.computeOnServer(sv -> KomutDili.yol(KomutDili.dil(oyuncu(sv)), "geribildirim"));
			List<String> komutlar = c.computeOnClient(GeribildirimTest::sohbetKomutlari);
			kontrol("sohbette bir kez tiklanir satir (" + beklenenKomut + ")", komutlar.size(),
					komutlar.size() == 1 && komutlar.getFirst().equals(beklenenKomut));

			// --- Düğme (gerçek tıklama) → pencere; boş gömülü adres: "yalnız bu sunucuya" ---
			int[] dugme = c.computeOnClient(MacSonuEkrani::geribildirimMerkezi);
			c.getInput().setCursorPos(dugme[0], dugme[1]);
			c.waitTicks(2);
			c.takeScreenshot("geribildirim-mac-sonu-dugme");
			tikla(dugme);
			c.waitTicks(10);
			pencere = c.computeOnClient(mc -> GeribildirimEkrani.acik());
			kontrol("dugmeye basinca pencere acildi", 0, pencere);
			String satir = c.computeOnClient(mc -> GeribildirimEkrani.hedefSatiri());
			String beklenen = c.computeOnClient(mc -> I18n.get("sampiyonlar.geribildirim.hedef_sunucu"));
			kontrol("gomulu adres bos: 'yalniz bu sunucuya' satiri", satir, bosluksuz(satir).equals(bosluksuz(beklenen)));
			c.takeScreenshot("geribildirim-bos");

			// --- Metin kutusu: mod tuşları (1-4, P, B) paket yollamaz, ekran değişmez ---
			int[] sayac0 = sayaclar();
			c.getInput().typeChars("Kasif Q 1234 pb cok guclu");
			c.waitTicks(5);
			int[] sayac1 = sayaclar();
			String taslak = c.computeOnClient(mc -> GeribildirimEkrani.durum());
			boolean ayniEkran = c.computeOnClient(mc -> GeribildirimEkrani.acik());
			kontrol("yazarken mod tuslari: yetenek/derece/sunucuya paket 0, pencere acik (" + taslak + ")",
					(sayac1[0] - sayac0[0]) + (sayac1[1] - sayac0[1]) + (sayac1[2] - sayac0[2]),
					sayac1[0] == sayac0[0] && sayac1[1] == sayac0[1] && sayac1[2] == sayac0[2] && ayniEkran && taslak.contains("uzunluk=25"));
			// F3 (vanilya kısayolu) kutuya gider: hata ayıklama ekranı açılmaz
			boolean f3once = c.computeOnClient(mc -> mc.debugEntries.isOverlayVisible());
			c.getInput().pressKey(InputConstants.KEY_F3);
			c.waitTicks(3);
			boolean f3sonra = c.computeOnClient(mc -> mc.debugEntries.isOverlayVisible());
			kontrol("F3 metin kutusunda yutuldu", 0, f3once == f3sonra);

			// Puan 4, konu Hata (gerçek tıklama)
			tikla(c.computeOnClient(mc -> GeribildirimEkrani.merkez(mc, 3)));
			tikla(c.computeOnClient(mc -> GeribildirimEkrani.merkez(mc, 5 + 2)));
			c.waitTicks(3);
			c.takeScreenshot("geribildirim-dolu");
			taslak = c.computeOnClient(mc -> GeribildirimEkrani.durum());
			kontrol("puan 4, konu hata secildi (" + taslak + ")", 0, taslak.contains("puan=4") && taslak.contains("konu=2"));

			// --- Gizlilik bildirimi mod içinde: düğme → gizlilik ekranı; kapanınca pencere taslağıyla geri gelir ---
			tikla(c.computeOnClient(mc -> GeribildirimEkrani.merkez(mc, 10)));
			c.waitTicks(3);
			int gizlilikSatir = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.GizlilikEkrani.satirSayisi());
			kontrol("Gizlilik dugmesi mod ici gizlilik ekranini aciyor (satir)", gizlilikSatir, gizlilikSatir >= 8);
			c.takeScreenshot("geribildirim-gizlilik");
			c.runOnClient(mc -> mc.gui.screen().onClose());
			c.waitTicks(3);
			String donus = c.computeOnClient(mc -> GeribildirimEkrani.acik() + " " + GeribildirimEkrani.durum());
			kontrol("gizlilik ekrani kapaninca pencere taslagiyla geri geliyor (" + donus + ")", 0,
					donus.startsWith("true") && donus.contains("puan=4") && donus.contains("konu=2"));

			// --- Gönder → teşekkür, kapanır, maç sonu ekranına döner; jsonl satırı ---
			Path gb = s.computeOnServer(sv -> MacKaydi.klasor(sv).resolve(Geribildirim.DOSYA));
			int satir0 = satirSayisi(gb);
			Geribildirim.beklemeSifirla();
			tikla(c.computeOnClient(mc -> GeribildirimEkrani.merkez(mc, 9)));
			c.waitTicks(8);
			String mesaj = c.computeOnClient(mc -> GeribildirimEkrani.mesaj());
			String tesekkur = c.computeOnClient(mc -> I18n.get("sampiyonlar.geribildirim.tesekkur"));
			c.takeScreenshot("geribildirim-tesekkur");
			kontrol("gonderince tesekkur", mesaj, mesaj.equals(tesekkur));
			c.waitTicks(40);
			boolean dondu = c.computeOnClient(mc -> !GeribildirimEkrani.acik() && MacSonuEkrani.acik());
			kontrol("pencere kapandi, mac sonu ekranina dondu", 0, dondu);
			String dil = s.computeOnServer(sv -> KomutDili.dil(oyuncu(sv)));
			JsonObject son = sonSatir(gb);
			kontrol("jsonl: puan 4, konu hata, kaynak pencere, dil, metin, macId", son,
					satirSayisi(gb) == satir0 + 1 && son.get("puan").getAsInt() == 4 && "hata".equals(son.get("konu").getAsString())
							&& "pencere".equals(son.get("kaynak").getAsString()) && dil.equals(son.get("dil").getAsString())
							&& "Kasif Q 1234 pb cok guclu".equals(son.get("metin").getAsString())
							&& MacKaydi.sonMacId().equals(son.get("macId").getAsString()) && "kasif".equals(son.get("sampiyon").getAsString()));
			kontrol("gomulu adres bos: ag cagrisi 0", UzakGonderici.DENEME.get() - deneme0, UzakGonderici.DENEME.get() == deneme0);

			// --- Argümansız /geribildirim pencereyi açar; bekleme süresi ekranda ---
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(2);
			c.runOnClient(mc -> mc.player.connection.sendCommand(beklenenKomut.substring(1))); // sohbet satırının komutu
			c.waitTicks(10);
			kontrol("sohbet satirinin komutu pencereyi acti", 0, c.computeOnClient(mc -> GeribildirimEkrani.acik()) == Boolean.TRUE);
			c.getInput().typeChars("ikinci hemen");
			c.waitTicks(2);
			tikla(c.computeOnClient(mc -> GeribildirimEkrani.merkez(mc, 9)));
			c.waitTicks(8);
			mesaj = c.computeOnClient(mc -> GeribildirimEkrani.mesaj());
			c.takeScreenshot("geribildirim-bekle");
			kontrol("bekleme suresi: ret nedeni ekranda, dosyaya yazilmadi", mesaj,
					!mesaj.isEmpty() && !mesaj.equals(tesekkur) && satirSayisi(gb) == satir0 + 1 && c.computeOnClient(mc -> GeribildirimEkrani.acik()));
			c.getInput().pressKey(InputConstants.KEY_ESCAPE);
			c.waitTicks(5);
			kontrol("Esc kapatti", 0, !c.computeOnClient(mc -> GeribildirimEkrani.acik()));
			s.runCommand("execute as @p run geribildirim");
			c.waitTicks(10);
			String korunan = c.computeOnClient(mc -> GeribildirimEkrani.durum());
			kontrol("argumansiz /geribildirim pencereyi acti; Esc taslagi korudu (" + korunan + ")", 0,
					c.computeOnClient(mc -> GeribildirimEkrani.acik()) && korunan.contains("uzunluk=12"));
			c.runOnClient(mc -> mc.gui.setScreen(null));

			// --- Sunucu doğrulaması (tek kayıt yolu) ---
			sunucuDogrulama(gb);

			// --- Test adresi (yerel sahte sunucu): gövde tam sözleşme ---
			UzakGonderici.testGomuluAdres(gelistiriciAdresi);
			Geribildirim.beklemeSifirla();
			s.runCommand("execute as @p run geribildirim");
			c.waitTicks(10);
			satir = c.computeOnClient(mc -> GeribildirimEkrani.hedefSatiri());
			beklenen = c.computeOnClient(mc -> I18n.get("sampiyonlar.geribildirim.hedef_gelistirici"));
			kontrol("test adresi: 'gelistiriciye internet uzerinden' satiri", satir, bosluksuz(satir).equals(bosluksuz(beklenen)));
			c.runOnClient(mc -> mc.gui.setScreen(null)); // taslak kalır
			c.waitTicks(2);
			s.runCommand("execute as @p run geribildirim");
			c.waitTicks(10);
			c.getInput().typeChars("pencereden uzak");
			tikla(c.computeOnClient(mc -> GeribildirimEkrani.merkez(mc, 4)));
			tikla(c.computeOnClient(mc -> GeribildirimEkrani.merkez(mc, 5 + 3)));
			c.waitTicks(3);
			c.takeScreenshot("geribildirim-gelistirici");
			int gelen0 = gelen.size();
			tikla(c.computeOnClient(mc -> GeribildirimEkrani.merkez(mc, 9)));
			for (int i = 0; i < 100 && gelen.size() == gelen0; i++) c.waitTicks(2);
			String ad = s.computeOnServer(sv -> oyuncu(sv).getGameProfile().name());
			String uuid = s.computeOnServer(sv -> oyuncu(sv).getUUID().toString());
			govdeDenetle("pencere", gelen0, ad, uuid, 5, "oneri", "pencereden uzak");
			// Komut da aynı yoldan (kaynak komut, puan 0, konu genel)
			Geribildirim.beklemeSifirla();
			gelen0 = gelen.size();
			s.runCommand("execute as @p run geribildirim komuttan uzak deneme");
			for (int i = 0; i < 100 && gelen.size() == gelen0; i++) c.waitTicks(2);
			govdeDenetle("komut", gelen0, ad, uuid, 0, "genel", "komuttan uzak deneme");
			// En kötü durum: 1000 karakter, çok baytlı + '<' (HTML kaçışı olsa 6 bayt): gövde alıcının 4096 bayt sınırında
			Geribildirim.beklemeSifirla();
			gelen0 = gelen.size();
			String uzun = "<€".repeat(500);
			s.runOnServer(sv -> Geribildirim.kaydet(sv, oyuncu(sv), uzun, 1, 3, Geribildirim.KAYNAK_PENCERE));
			for (int i = 0; i < 100 && gelen.size() == gelen0; i++) c.waitTicks(2);
			String ub = gelen.size() > gelen0 ? gelen.get(gelen0) : "";
			int baytlar = ub.getBytes(StandardCharsets.UTF_8).length;
			kontrol("1000 karakter (<€): govde <= 4096 bayt, sikisik, HTML kacissiz, metin tam", baytlar,
					baytlar > 0 && baytlar <= 4096 && !ub.contains("\\u003c") && !ub.contains("\n")
							&& uzun.equals(JsonParser.parseString(ub).getAsJsonObject().getAsJsonObject("veri").get("metin").getAsString()));

			// --- gelistiriciyeGeribildirim: false → gitmez, pencere "yalnız bu sunucuya" ---
			UzakGonderici.testGelistiriciye(false);
			Geribildirim.beklemeSifirla();
			int d1 = UzakGonderici.DENEME.get();
			gelen0 = gelen.size();
			s.runCommand("execute as @p run geribildirim kapaliyken gitmemeli");
			s.runCommand("execute as @p run geribildirim");
			c.waitTicks(20);
			satir = c.computeOnClient(mc -> GeribildirimEkrani.hedefSatiri());
			beklenen = c.computeOnClient(mc -> I18n.get("sampiyonlar.geribildirim.hedef_sunucu"));
			kontrol("gelistiriciyeGeribildirim false: ag cagrisi 0, pencere 'yalniz bu sunucuya'", UzakGonderici.DENEME.get() - d1,
					UzakGonderici.DENEME.get() == d1 && gelen.size() == gelen0 && bosluksuz(satir).equals(bosluksuz(beklenen)));
			c.runOnClient(mc -> mc.gui.setScreen(null));

			// --- Sunucu sahibinin adresi de açık: ikisine de aynı gövde; maç verisi yalnız sahibine ---
			UzakGonderici.testGelistiriciye(true);
			UzakGonderici.testAyari(true, sahipAdresi);
			Geribildirim.beklemeSifirla();
			gelen0 = gelen.size();
			int sahip0 = sahibeGelen.size();
			s.runCommand("execute as @p run geribildirim ikisine birden");
			for (int i = 0; i < 100 && (gelen.size() == gelen0 || sahibeGelen.size() == sahip0); i++) c.waitTicks(2);
			s.runOnServer(UzakGonderici::mac);
			for (int i = 0; i < 100 && sahibeGelen.size() < sahip0 + 2; i++) c.waitTicks(2);
			c.waitTicks(10);
			boolean macGomuluye = gelen.stream().anyMatch(b -> "mac".equals(tur(b)));
			kontrol("sahip + gelistirici: geri bildirim ikisine, mac verisi yalniz sahibine", (gelen.size() - gelen0) * 10 + (sahibeGelen.size() - sahip0),
					gelen.size() == gelen0 + 1 && sahibeGelen.size() == sahip0 + 2 && !macGomuluye
							&& sahibeGelen.stream().anyMatch(b -> "mac".equals(tur(b))));
			// Temizlik (MacSonuTest gibi): ekranlar kapanır, oyuncu maçtan ayrılır; sonraki test temiz başlasın
			c.runOnClient(mc -> {
				GeribildirimEkrani.sifirla();
				MacSonuEkrani.birak(false);
			});
			c.waitTicks(3);
			s.runCommand("execute as @p run vadi ayril");
			c.waitTicks(3);
		} catch (java.io.IOException e) {
			kontrol("sahte sunucu kurulamadi: " + e, 0, false);
		} finally {
			UzakGonderici.testAyari(false, "");
			UzakGonderici.testGomuluAdres("");
			UzakGonderici.testGelistiriciye(true);
			com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = false;
			if (sunucu != null) sunucu.stop(0);
		}
		bitir("Geri bildirim");
	}

	private com.sun.net.httpserver.HttpServer sahteSunucu() throws java.io.IOException {
		com.sun.net.httpserver.HttpServer h = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
		h.createContext("/gb", x -> {
			ajan.add(String.valueOf(x.getRequestHeaders().getFirst("User-Agent")));
			gelen.add(new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			x.sendResponseHeaders(204, -1);
			x.close();
		});
		h.createContext("/sahip", x -> {
			sahibeGelen.add(new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			x.sendResponseHeaders(204, -1);
			x.close();
		});
		h.start();
		return h;
	}

	/** Gelen son gövde tam olarak sözleşmedeki alanlar mı (fazlası yok), ad/UUID yok. */
	private void govdeDenetle(String kaynak, int once, String ad, String uuid, int puan, String konu, String metin) {
		if (gelen.size() != once + 1) {
			kontrol(kaynak + ": gelistiriciye 1 govde geldi", gelen.size() - once, false);
			return;
		}
		String b = gelen.get(once);
		satir(kaynak + " govde: " + b);
		JsonObject g = JsonParser.parseString(b).getAsJsonObject();
		JsonObject v = g.getAsJsonObject("veri");
		Set<String> anahtarlar = new TreeSet<>(v.keySet());
		Set<String> beklenen = new TreeSet<>(List.of("metin", "puan", "konu", "sampiyon", "dil", "modSurumu", "macId", "kaynak"));
		String dil = s.computeOnServer(sv -> KomutDili.dil(oyuncu(sv)));
		kontrol(kaynak + ": govde tam sozlesme alanlari " + anahtarlar, anahtarlar.size(),
				g.keySet().equals(Set.of("tur", "veri")) && "geribildirim".equals(g.get("tur").getAsString()) && anahtarlar.equals(beklenen)
						&& v.get("puan").getAsInt() == puan && konu.equals(v.get("konu").getAsString()) && metin.equals(v.get("metin").getAsString())
						&& kaynak.equals(v.get("kaynak").getAsString()) && "kasif".equals(v.get("sampiyon").getAsString()) && dil.equals(v.get("dil").getAsString())
						&& !v.get("modSurumu").getAsString().isEmpty() && MacKaydi.sonMacId().equals(v.get("macId").getAsString()));
		kontrol(kaynak + ": ad, UUID yok; User-Agent MineLeague/", ajan.get(once), !b.contains(uuid) && !b.contains(ad) && ajan.get(once).startsWith("MineLeague/"));
	}

	/** Boş ret, puan/konu aralığı, 1000 karakter, denetim karakterleri; pencere paketinden 1500 karakter. */
	private void sunucuDogrulama(Path gb) {
		Geribildirim.beklemeSifirla();
		String[] r = s.computeOnServer(sv -> new String[] {
				Geribildirim.kaydet(sv, oyuncu(sv), "   ", 0, 0, Geribildirim.KAYNAK_PENCERE),
				Geribildirim.kaydet(sv, oyuncu(sv), "x", 6, 0, Geribildirim.KAYNAK_PENCERE),
				Geribildirim.kaydet(sv, oyuncu(sv), "x", 0, 4, Geribildirim.KAYNAK_PENCERE),
				Geribildirim.kaydet(sv, oyuncu(sv), "x", -1, 0, Geribildirim.KAYNAK_PENCERE)});
		kontrol("bos metin + puan 0, puan 6, konu 4, puan -1 reddedildi", String.join(" | ", r),
				r[0] != null && r[0].contains("bos_pencere") && r[1] != null && r[1].contains("gecersiz") && r[2] != null && r[3] != null);
		String temiz = Geribildirim.temizle("  a\u0007b‮c§d\r\ne\t f  ");
		kontrol("denetim karakterleri temizlendi", temiz, temiz.equals("abcd\ne  f"));
		// Yalnız puan (metin boş) kabul
		String yalnizPuan = s.computeOnServer(sv -> Geribildirim.kaydet(sv, oyuncu(sv), "", 3, 1, Geribildirim.KAYNAK_PENCERE));
		JsonObject son = sonSatir(gb);
		kontrol("yalniz puan (metin bos) kaydedildi", son, yalnizPuan == null && son.get("puan").getAsInt() == 3 && "denge".equals(son.get("konu").getAsString())
				&& son.get("metin").getAsString().isEmpty());
		// Pencere paketiyle 1500 karakter: sunucu 1000'e kırpar
		Geribildirim.beklemeSifirla();
		int alinan0 = s.computeOnServer(sv -> PaketSiniri.alinan);
		c.runOnClient(mc -> ClientPlayNetworking.send(new GeribildirimPayload(2, 3, "a".repeat(1500))));
		c.waitTicks(10);
		son = sonSatir(gb);
		kontrol("1500 karakterlik paket 1000'e kirpildi", son.get("metin").getAsString().length(),
				s.computeOnServer(sv -> PaketSiniri.alinan) > alinan0 && son.get("metin").getAsString().length() == 1000 && "oneri".equals(son.get("konu").getAsString()));
		// Pencerenin kutusu da 1000'de durur
		Geribildirim.beklemeSifirla();
		s.runCommand("execute as @p run geribildirim");
		c.waitTicks(10);
		c.getInput().typeChars("b".repeat(1010));
		c.waitTicks(3);
		String d = c.computeOnClient(mc -> GeribildirimEkrani.durum());
		kontrol("pencere kutusu 1000 karakterde durdu (" + d + ")", 0, d.contains("uzunluk=1000"));
		c.runOnClient(mc -> mc.gui.setScreen(null));
		// Vazgeç benzeri temizlik: sonraki adımlar için taslağı boşalt
		c.runOnClient(mc -> GeribildirimEkrani.sifirla());
	}

	/** Eski ayar dosyası (alan yok): varsayılan true sayılır, açıklama ve alan dosyaya yazılır; tuz korunur. */
	private void ayarDosyasiYukseltme() {
		Path d = FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar-veri.json");
		try {
			String once = Files.exists(d) ? Files.readString(d) : null;
			Files.writeString(d, "{\"_aciklama\":\"eski\",\"etkin\":false,\"adres\":\"\",\"macVerisi\":true,\"geribildirim\":true,\"tuz\":\"eskituz\"}");
			s.runOnServer(sv -> UzakGonderici.yukle());
			JsonObject o = JsonParser.parseString(Files.readString(d)).getAsJsonObject();
			kontrol("eski ayar: gelistiriciyeGeribildirim true yazildi, aciklama (TR+EN) guncellendi, tuz korundu", o.toString().length(),
					o.has("gelistiriciyeGeribildirim") && o.get("gelistiriciyeGeribildirim").getAsBoolean() && !o.get("etkin").getAsBoolean()
							&& o.get("_aciklama").getAsString().contains("gelistiriciyeGeribildirim") && o.get("_aciklama").getAsString().contains("developer")
							&& "eskituz".equals(o.get("tuz").getAsString()));
			kontrol("eski ayar: macVerisi acik kaldi, sunucuNo 16 hane (SecureRandom), konsol aciklamasi yazildi", o.has("sunucuNo") ? o.get("sunucuNo").getAsString() : "-",
					o.get("macVerisi").getAsBoolean() && o.has("sunucuNo") && o.get("sunucuNo").getAsString().matches("^[0-9a-f]{16}$")
							&& o.get("macVerisiBildirildi").getAsBoolean() && o.get("_aciklama").getAsString().contains("macVerisi"));
			if (once != null) Files.writeString(d, once);
			else Files.deleteIfExists(d);
			s.runOnServer(sv -> UzakGonderici.yukle());
		} catch (java.io.IOException e) {
			kontrol("ayar dosyasi okunamadi: " + e, 0, false);
		}
	}

	private void tikla(int[] xy) {
		c.getInput().setCursorPos(xy[0], xy[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(2);
	}

	/** İstemci sayaçları + sunucuya ulaşan paket: yetenek, derece, sunucuya. */
	private int[] sayaclar() {
		int[] i = c.computeOnClient(mc -> new int[] {SampiyonlarClient.yetenekPaketi, SampiyonlarClient.derecePaketi});
		return new int[] {i[0], i[1], s.computeOnServer(sv -> PaketSiniri.alinan)};
	}

	private static String tur(String govde) {
		try {
			return JsonParser.parseString(govde).getAsJsonObject().get("tur").getAsString();
		} catch (RuntimeException e) {
			return "";
		}
	}

	private static String bosluksuz(String m) {
		return m.replaceAll("\\s+", "");
	}

	private static int satirSayisi(Path p) {
		try {
			return Files.exists(p) ? Files.readAllLines(p).size() : 0;
		} catch (java.io.IOException e) {
			return -1;
		}
	}

	private static JsonObject sonSatir(Path p) {
		try {
			List<String> l = Files.readAllLines(p);
			return JsonParser.parseString(l.getLast()).getAsJsonObject();
		} catch (Exception e) {
			JsonObject o = new JsonObject();
			o.addProperty("hata", e.toString());
			return o;
		}
	}

	/** Sohbetteki tıklanır geri bildirim komutları (RunCommand). */
	@SuppressWarnings("unchecked")
	private static List<String> sohbetKomutlari(Minecraft mc) {
		List<String> l = new ArrayList<>();
		try {
			var f = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
			f.setAccessible(true);
			for (Object m : (List<Object>) f.get(mc.gui.hud.getChat())) {
				net.minecraft.network.chat.Component icerik = ((net.minecraft.client.multiplayer.chat.GuiMessage) m).content();
				icerik.visit((st, metin) -> {
					if (st.getClickEvent() instanceof net.minecraft.network.chat.ClickEvent.RunCommand r
							&& (r.command().contains("geribildirim") || r.command().contains("feedback")) && !l.contains(r.command() + "#" + System.identityHashCode(m))) {
						l.add(r.command());
						return java.util.Optional.of(Boolean.TRUE);
					}
					return java.util.Optional.empty();
				}, net.minecraft.network.chat.Style.EMPTY);
			}
		} catch (ReflectiveOperationException e) {
			l.add("yansima hatasi: " + e);
		}
		return l;
	}
}
