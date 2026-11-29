package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.client.RunHud;
import com.kuzencraft.sampiyonlar.client.RunSayfaIstemci;
import com.kuzencraft.sampiyonlar.client.RunSayfaListesi;
import com.kuzencraft.sampiyonlar.client.RunSayfalariEkrani;
import com.kuzencraft.sampiyonlar.client.RunSecimEkrani;
import com.kuzencraft.sampiyonlar.client.SecimEkrani;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.RunSayfalari;
import com.kuzencraft.sampiyonlar.stat.Runler;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;

/**
 * Rün sayfaları (stat/RunSayfalari, client/RunSayfalariEkrani, RunSecimEkrani, RunSayfaListesi): eski tek sayfanın "Sayfa 1"
 * olarak içeri alınması; yeni / adlandır / kopyala / sil; sayfa sınırı; sunucuda geçersiz sayfa ve ad reddi; etkin sayfa
 * değişince RUN_SAYFASI ve oyundaki rün; hazır sayfa düzenlenmez ama kopyalanır; koleksiyon ekranında gerçek tıklamalarla
 * işlemler; düzenleme ekranında bilgi paneli (rün adı + açıklama), boş yuva, kaydetmeden çıkış onayı; seçim ekranındaki açılır
 * liste; maçta etkin sayfa değişmez; dünya kapatılıp açılınca sayfalar durur. Ekran görüntüleri Türkçe ve İngilizce.
 */
public class RunSayfaTest extends TestTabani {
	private static final String TANK = "h:tank", BUYUCU = "h:buyucu", DOVUSCU = "h:dovuscu";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		Runler.oneriKapali = false; // öneri (etkin = "") ölçülür; koşucu sonra sıfırlar (MacDurumu.kanca)
		TestWorldSave kayit;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("tp @p 0.5 -60 0.5 0 0");
			dilSec("tr_tr", "Rün Sayfaları");
			gocme();
			demirBoynuzSayfasi();
			kurallar();
			etkinSayfa();
			koleksiyonEkrani();
			duzenlemeEkrani();
			yerlesim("tr");
			secimListesi();
			macta();
			ingilizce();
			kayit = dunya.getWorldSave();
		}
		// Yeniden açılış: sayfalar oyuncu verisinde
		String beklenen = beklenenOzet;
		try (TestSingleplayerContext dunya = kayit.open()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			c.waitTicks(10);
			String ozet = s.computeOnServer(sv -> ozet(RunSayfalari.koleksiyon(oyuncu(sv))));
			kontrol("yeniden acilista sayfalar duruyor", ozet, ozet.equals(beklenen));
			String istemci = c.computeOnClient(mc -> ozet(RunSayfaIstemci.koleksiyon()));
			kontrol("yeniden acilista istemciye esitlendi", istemci, istemci.equals(beklenen));
		}
		bitir("Rün sayfası");
	}

	private String beklenenOzet = "";

	private static String ozet(RunSayfalari.Koleksiyon k) {
		StringBuilder b = new StringBuilder(k.etkin()).append("|");
		for (RunSayfalari.Kayit r : k.sayfalar()) b.append(r.no()).append(':').append(r.ad()).append(':').append(r.dize()).append(';');
		return b.toString();
	}

	private static String hazir(String hedef) {
		return Runler.hazir(hedef.substring(2));
	}

	/** Sunucuda işlem; sonucu {@link #islem} alanına da yazar (kontrol koşulunda kullanılsın diye: argümanlar soldan sağa). */
	private String islem(String tur, String hedef, String ad, String dize) {
		this.islem = s.computeOnServer(sv -> RunSayfalari.islem(oyuncu(sv), tur, hedef, ad, dize));
		return this.islem;
	}

	/** İstemcide koşulu en çok {@code sinir} tick bekler. */
	private boolean bekleIstemci(int sinir, java.util.function.Predicate<Minecraft> kosul) {
		for (int t = 0; t <= sinir; t++) {
			if (c.computeOnClient(kosul::test)) return true;
			c.waitTick();
		}
		return false;
	}

	private int adet() {
		return s.computeOnServer(sv -> RunSayfalari.koleksiyon(oyuncu(sv)).sayfalar().size());
	}

	private String etkin() {
		return s.computeOnServer(sv -> RunSayfalari.koleksiyon(oyuncu(sv)).etkinHedef());
	}

	private String runSayfasi() {
		return s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.RUN_SAYFASI));
	}

	/** Son kayıtlı sayfanın hedefi. */
	private String sonHedef() {
		return s.computeOnServer(sv -> {
			List<RunSayfalari.Kayit> l = RunSayfalari.koleksiyon(oyuncu(sv)).sayfalar();
			return l.isEmpty() ? "" : l.get(l.size() - 1).hedef();
		});
	}

	// --- Eski tek sayfadan geçiş ---

	private void gocme() {
		String eski = hazir(DOVUSCU);
		String ozet = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			p.removeAttached(Sampiyonlar.RUN_SAYFALARI);
			p.setAttached(Sampiyonlar.RUN_SAYFASI, eski);
			return ozet(RunSayfalari.gocur(p));
		});
		kontrol("eski tek sayfa Sayfa 1 olarak alindi ve etkin", ozet, ozet.equals("s:1|1::" + eski + ";"));
		c.waitTicks(3);
		String ad = c.computeOnClient(mc -> {
			RunSayfalari.Koleksiyon k = RunSayfaIstemci.koleksiyon();
			return k.sayfalar().isEmpty() ? "" : RunSayfaIstemci.ad(k.sayfalar().get(0));
		});
		kontrol("istemcide ad 'Sayfa 1'", ad, ad.equals("Sayfa 1"));
		String ikinci = s.computeOnServer(sv -> ozet(RunSayfalari.gocur(oyuncu(sv))));
		kontrol("ikinci gocme koleksiyona dokunmaz", ikinci, ikinci.equals(ozet));
		kontrol("etkin sayfa = eski sayfa (RUN_SAYFASI degismedi)", runSayfasi(), eski.equals(runSayfasi()));
	}

	// --- Sunucu kuralları ---

	private void kurallar() {
		String buyucu = hazir(BUYUCU);
		kontrol("yeni sayfa", islem(RunSayfalari.YENI, "", "Deneme", buyucu), islem == null);
		String yeni = sonHedef();
		kontrol("yeni sayfa etkin oldu (mac disi)", etkin(), etkin().equals(yeni) && buyucu.equals(runSayfasi()));
		kontrol("adlandir", islem(RunSayfalari.ADLANDIR, yeni, "  Büyü Sayfam  ", ""), islem == null);
		String ad = s.computeOnServer(sv -> RunSayfalari.koleksiyon(oyuncu(sv)).bul(yeni).ad());
		kontrol("ad bosluklari kirpildi", ad, ad.equals("Büyü Sayfam"));
		int once = adet();
		kontrol("oyuncu sayfasini kopyala", islem(RunSayfalari.KOPYALA, yeni, "Kopya", ""), islem == null && adet() == once + 1);
		String kopya = sonHedef();
		String kopyaDize = s.computeOnServer(sv -> RunSayfalari.koleksiyon(oyuncu(sv)).bul(kopya).dize());
		kontrol("kopyanin dizesi ayni", kopyaDize, buyucu.equals(kopyaDize));
		kontrol("sil", islem(RunSayfalari.SIL, kopya, "", ""), islem == null && adet() == once);
		kontrol("silinen sayfa yok", islem(RunSayfalari.SIL, kopya, "", ""), islem != null);
		// Hazır sayfa düzenlenmez ama kopyalanır
		kontrol("hazir sayfa kaydedilemez", islem(RunSayfalari.KAYDET, TANK, "x", hazir(TANK)), islem != null);
		kontrol("hazir sayfa adlandirilamaz", islem(RunSayfalari.ADLANDIR, TANK, "x", ""), islem != null);
		kontrol("hazir sayfa silinemez", islem(RunSayfalari.SIL, TANK, "", ""), islem != null);
		kontrol("hazir sayfa kopyalanir", islem(RunSayfalari.KOPYALA, TANK, "Tankım", ""), islem == null && adet() == once + 1);
		String tankKopya = sonHedef();
		String td = s.computeOnServer(sv -> RunSayfalari.koleksiyon(oyuncu(sv)).bul(tankKopya).dize());
		kontrol("hazir kopyasi duzenlenebilir", islem(RunSayfalari.KAYDET, tankKopya, "Tankım 2", td), islem == null);

		// Geçersiz sayfalar (ana ağaçtan başka ağacın küçük rünü)
		String[] a = buyucu.split(",");
		String anaAgac = Runler.agac(a[0]);
		String baska = Runler.agaclar().stream().filter(t -> !t.equals(anaAgac)).findFirst().orElseThrow();
		a[1] = Runler.satirRunleri(baska, 1).get(0);
		String yanlis = String.join(",", a);
		kontrol("yanlis agactan run reddedilir", islem(RunSayfalari.YENI, "", "Yanlis", yanlis), islem != null);
		kontrol("bozuk dize reddedilir", islem(RunSayfalari.YENI, "", "Bozuk", "x,y,z"), islem != null);
		kontrol("kaydet: yanlis dize reddedilir", islem(RunSayfalari.KAYDET, yeni, "Ad", yanlis), islem != null);
		String uygulanmamis = uygulanmamisSayfa();
		if (uygulanmamis == null) satir("uygulanmamis run kalmadi: o olcum atlandi");
		else kontrol("uygulanmamis run reddedilir", islem(RunSayfalari.YENI, "", "Yok", uygulanmamis), islem != null);
		// Adlar
		kontrol("25 karakter ad reddedilir", islem(RunSayfalari.YENI, "", "a".repeat(25), buyucu), islem != null);
		kontrol("24 karakter ad kabul", islem(RunSayfalari.ADLANDIR, tankKopya, "ç".repeat(24), ""), islem == null);
		kontrol("bicim kodu reddedilir", islem(RunSayfalari.ADLANDIR, tankKopya, "§cKırmızı", ""), islem != null);
		kontrol("gorunmez bicim karakteri reddedilir", islem(RunSayfalari.ADLANDIR, tankKopya, "A​b", ""), islem != null);
		kontrol("denetim karakteri reddedilir", islem(RunSayfalari.ADLANDIR, tankKopya, "a\nb", ""), islem != null);
		kontrol("bos ad reddedilir", islem(RunSayfalari.ADLANDIR, tankKopya, "   ", ""), islem != null);
		kontrol("bilinmeyen islem reddedilir", islem("hack", "", "", ""), islem != null);
		// Sınır
		int sinir = RunSayfalari.sinir();
		while (adet() < sinir) islem(RunSayfalari.YENI, "", "Dolgu " + adet(), buyucu);
		kontrol("sinir: " + sinir + " sayfa", adet(), adet() == sinir);
		kontrol("sinir asilinca yeni reddedilir", islem(RunSayfalari.YENI, "", "Fazla", buyucu), islem != null && adet() == sinir);
		kontrol("sinir asilinca kopya reddedilir", islem(RunSayfalari.KOPYALA, TANK, "Fazla", ""), islem != null && adet() == sinir);
		// Dolguları sil (ilk üç sayfa kalsın: Sayfa 1, Büyü Sayfam, Tankım kopyası)
		List<String> dolgu = s.computeOnServer(sv -> RunSayfalari.koleksiyon(oyuncu(sv)).sayfalar().stream()
				.filter(k -> k.ad().startsWith("Dolgu")).map(RunSayfalari.Kayit::hedef).toList());
		for (String h : dolgu) islem(RunSayfalari.SIL, h, "", "");
		kontrol("dolgular silindi", adet(), adet() == 3);
		islem(RunSayfalari.ADLANDIR, tankKopya, "Tankım", "");
	}

	private String islem;

	/** Uygulanmamış bir rün içeren (ama başka bakımdan geçerli) sayfa; uygulanmamış rün kalmadıysa null. */
	private static String uygulanmamisSayfa() {
		for (String agac : Runler.agaclar()) {
			for (int satir = 0; satir < 4; satir++) {
				for (String r : Runler.satirRunleri(agac, satir)) {
					if (Runler.uygulandi(r)) continue;
					for (String h : Runler.hazirAdlari()) {
						String[] a = Runler.hazir(h).split(",");
						if (!Runler.agac(a[0]).equals(agac)) continue;
						a[satir] = r; // 0 ana, 1..3 küçük
						return String.join(",", a);
					}
				}
			}
		}
		return null;
	}

	// --- Etkin sayfa ve oyundaki etki ---

	private void etkinSayfa() {
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kral_muhafizi"));
		c.waitTicks(5);
		kontrol("sec s:1", islem(RunSayfalari.SEC, "s:1", "", ""), islem == null);
		String d1 = hazir(DOVUSCU);
		String ana1 = d1.split(",")[0];
		boolean var1 = s.computeOnServer(sv -> Runler.var(oyuncu(sv), ana1));
		kontrol("etkin s:1 -> RUN_SAYFASI ve oyundaki ana run (" + ana1 + ")", runSayfasi(), d1.equals(runSayfasi()) && var1);
		kontrol("sec hazir (buyucu)", islem(RunSayfalari.SEC, BUYUCU, "", ""), islem == null);
		String d2 = hazir(BUYUCU), ana2 = d2.split(",")[0];
		boolean[] v = s.computeOnServer(sv -> new boolean[] {Runler.var(oyuncu(sv), ana2), Runler.var(oyuncu(sv), ana1)});
		kontrol("etkin hazir -> yeni ana run calisir, eskisi calismaz", runSayfasi(), d2.equals(runSayfasi()) && v[0] && !v[1]);
		boolean hud = bekleIstemci(60, mc -> ana2.equals(RunHud.durum.ana()));
		kontrol("istemci HUD'u yeni ana runu gosteriyor", c.computeOnClient(mc -> RunHud.durum.ana()), hud);
		kontrol("sec oneri ('')", islem(RunSayfalari.SEC, "", "", ""), islem == null && runSayfasi() == null && etkin().isEmpty());
		String oneriAna = s.computeOnServer(sv -> Runler.sayfa(oyuncu(sv)).ana());
		kontrol("oneri: sampiyonun onerisi calisir", oneriAna, Runler.oneri("kral_muhafizi", null).ana().equals(oneriAna));
		kontrol("olmayan sayfa secilemez", islem(RunSayfalari.SEC, "s:99", "", ""), islem != null);
		islem(RunSayfalari.SEC, "s:1", "", "");
	}

	// --- Koleksiyon ekranı ---

	private void tikla(Function<Minecraft, int[]> konum) {
		int[] k = c.computeOnClient(konum::apply);
		if (k[0] < 0) {
			hatalar.add("tiklanacak yer bulunamadi");
			return;
		}
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
	}

	private void koleksiyonEkrani() {
		s.runCommand("execute as @p run sampiyon runler");
		bekleIstemci(40, mc -> RunSayfalariEkrani.acik(mc) != null);
		kontrol("/sampiyon runler koleksiyonu acar", 0, (boolean) c.computeOnClient(mc -> RunSayfalariEkrani.acik(mc) != null));
		c.waitTicks(3);
		c.takeScreenshot("runsayfa-koleksiyon");
		// Kart üzerine gelme (ipucu: ağaç adları + rünler)
		int[] k = c.computeOnClient(mc -> RunSayfalariEkrani.acik(mc).kartMerkezi("s:1"));
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(3);
		c.takeScreenshot("runsayfa-kart-ustu");
		// Seç + kopyala (gerçek tıklama)
		int once = adet();
		tikla(mc -> RunSayfalariEkrani.acik(mc).kartMerkezi("s:2"));
		kontrol("karta tiklayinca secilir", c.computeOnClient(mc -> RunSayfalariEkrani.acik(mc).secili()), "s:2".equals(c.computeOnClient(mc -> RunSayfalariEkrani.acik(mc).secili())));
		tikla(mc -> RunSayfalariEkrani.acik(mc).dugmeMerkezi(3));
		c.waitTicks(3);
		kontrol("ekran: Kopyala", adet(), adet() == once + 1);
		String kopya = sonHedef();
		// Etkin yap
		tikla(mc -> RunSayfalariEkrani.acik(mc).dugmeMerkezi(0));
		c.waitTicks(3);
		kontrol("ekran: Etkin yap", etkin(), "s:2".equals(etkin()) && hazir(BUYUCU).equals(runSayfasi()));
		// Yeniden adlandır (pencere)
		tikla(mc -> RunSayfalariEkrani.acik(mc).kartMerkezi(kopya));
		tikla(mc -> RunSayfalariEkrani.acik(mc).dugmeMerkezi(2));
		kontrol("ekran: adlandirma penceresi acildi", 0, (boolean) c.computeOnClient(mc -> RunSayfalariEkrani.acik(mc).pencere() == 1));
		c.runOnClient(mc -> RunSayfalariEkrani.acik(mc).adYaz("Ekrandan Ad"));
		c.takeScreenshot("runsayfa-adlandir");
		tikla(mc -> RunSayfalariEkrani.acik(mc).dugmeMerkezi(5));
		c.waitTicks(3);
		String ad = s.computeOnServer(sv -> {
			RunSayfalari.Kayit r = RunSayfalari.koleksiyon(oyuncu(sv)).bul(kopya);
			return r == null ? "" : r.ad();
		});
		kontrol("ekran: yeniden adlandir", ad, ad.equals("Ekrandan Ad"));
		// Sil (onaylı)
		tikla(mc -> RunSayfalariEkrani.acik(mc).kartMerkezi(kopya));
		tikla(mc -> RunSayfalariEkrani.acik(mc).dugmeMerkezi(4));
		kontrol("ekran: silme onayi soruldu (henuz silinmedi)", adet(), c.computeOnClient(mc -> RunSayfalariEkrani.acik(mc).pencere() == 2) && adet() == once + 1);
		c.takeScreenshot("runsayfa-sil-onay");
		tikla(mc -> RunSayfalariEkrani.acik(mc).dugmeMerkezi(5));
		c.waitTicks(3);
		kontrol("ekran: onaylayinca silindi", adet(), adet() == once);
		// Hazır kart: düzenle/adlandır/sil soluk, kopyala açık
		c.runOnClient(mc -> RunSayfalariEkrani.acik(mc).gorunurYap(TANK));
		c.waitTicks(2);
		tikla(mc -> RunSayfalariEkrani.acik(mc).kartMerkezi(TANK));
		boolean[] d = c.computeOnClient(mc -> {
			RunSayfalariEkrani e = RunSayfalariEkrani.acik(mc);
			return new boolean[] {e.dugmeEtkin(1), e.dugmeEtkin(2), e.dugmeEtkin(4), e.dugmeEtkin(3), e.dugmeEtkin(0)};
		});
		kontrol("ekran: hazir kart duzenlenemez/adlandirilamaz/silinemez, kopyalanir/etkin yapilir", 0, !d[0] && !d[1] && !d[2] && d[3] && d[4]);
		c.takeScreenshot("runsayfa-hazir-secili");
	}

	// --- Düzenleme ekranı ---

	private void duzenlemeEkrani() {
		// "Yeni oluştur" kartı → düzenleme ekranı (öneriden başlar)
		c.runOnClient(mc -> RunSayfalariEkrani.acik(mc).gorunurYap(RunSayfalariEkrani.YENI_KART));
		c.waitTicks(2);
		tikla(mc -> RunSayfalariEkrani.acik(mc).kartMerkezi(RunSayfalariEkrani.YENI_KART));
		kontrol("Yeni olustur -> duzenleme ekrani", 0, (boolean) c.computeOnClient(mc -> mc.gui.screen() instanceof RunSecimEkrani));
		// Bilgi paneli: üzerine gelinen rünün adı ve açıklaması
		String hedefRun = Runler.satirRunleri(Runler.agaclar().get(0), 0).stream().filter(Runler::uygulandi).findFirst().orElseThrow();
		tikla(mc -> RunSecimEkrani.merkez(mc, 0, Runler.agaclar().get(0), 0));
		tikla(mc -> RunSecimEkrani.merkez(mc, 2, hedefRun, 0)); // seç; imleç üstünde kalır (bilgi paneli + ipucu)
		String bilgi = c.computeOnClient(RunSecimEkrani::bilgiMetni);
		String beklenenAd = c.computeOnClient(mc -> Ceviri.runAdi(hedefRun).getString());
		String beklenenAciklama = c.computeOnClient(mc -> Ceviri.runAciklamasi(hedefRun).getString());
		kontrol("bilgi paneli: run adi ve aciklamasi (" + beklenenAd + ")", bilgi == null ? "null" : bilgi.length(),
				bilgi != null && bilgi.startsWith(beklenenAd + "\n") && bilgi.endsWith(beklenenAciklama) && beklenenAciklama.length() > 10);
		c.takeScreenshot("runsayfa-duzenleme-bilgi");
		// Kaydet (gerçek tıklama): yeni sayfa olur
		int once = adet();
		tikla(RunSecimEkrani::kaydetMerkezi);
		bekleIstemci(60, mc -> RunSayfalariEkrani.acik(mc) != null);
		kontrol("Kaydet -> yeni sayfa, koleksiyona donuldu", adet(), adet() == once + 1 && c.computeOnClient(mc -> RunSayfalariEkrani.acik(mc) != null));
		String yeni = sonHedef();
		String yeniDize = s.computeOnServer(sv -> RunSayfalari.koleksiyon(oyuncu(sv)).bul(yeni).dize());
		kontrol("kaydedilen sayfanin ana runu " + hedefRun, yeniDize, yeniDize.startsWith(hedefRun + ","));
		// Kaydedilmemiş değişiklik onayı
		c.runOnClient(mc -> mc.gui.setScreen(new RunSecimEkrani(RunSayfalariEkrani.acik(mc), "", "s:1", "Sayfa 1", hazir(DOVUSCU))));
		c.waitTicks(2);
		tikla(mc -> RunSecimEkrani.merkez(mc, 0, Runler.agaclar().get(Runler.agaclar().size() - 1), 0));
		c.runOnClient(mc -> mc.gui.screen().onClose());
		c.waitTicks(2);
		kontrol("degisiklikle cikista onay sorulur", 0, (boolean) c.computeOnClient(RunSecimEkrani::cikisOnayiAcik));
		c.takeScreenshot("runsayfa-cikis-onayi");
		c.runOnClient(mc -> mc.gui.screen().onClose()); // onay penceresini kapat (geri dön)
		c.waitTicks(2);
		kontrol("onay kapaninca ekran acik kalir", 0, (boolean) c.computeOnClient(mc -> mc.gui.screen() instanceof RunSecimEkrani && !RunSecimEkrani.cikisOnayiAcik(mc)));
		// Boş yuva: kurala uymayan küçük rün → kaydedilemez, hangi yuvanın boş olduğu yazar
		String[] a = hazir(DOVUSCU).split(",");
		a[2] = "olmayan_run";
		String bozuk = String.join(",", a);
		c.runOnClient(mc -> mc.gui.setScreen(new RunSecimEkrani(null, "", "s:1", "Sayfa 1", bozuk)));
		c.waitTicks(3);
		int sayi = adet();
		c.runOnClient(RunSecimEkrani::kaydet);
		c.waitTicks(5);
		String durum = c.computeOnClient(RunSecimEkrani::durum);
		kontrol("bos yuva: kaydedilemez, '2. kucuk run' yazar", durum, durum != null && durum.contains("2. küçük rün") && adet() == sayi
				&& c.computeOnClient(mc -> mc.gui.screen() instanceof RunSecimEkrani));
		c.takeScreenshot("runsayfa-bos-yuva");
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(2);
	}

	// --- Yeni hazır sayfa: Mühürsüz Büyü Kitabı (Demir Boynuz'un önerisi) ---

	private void demirBoynuzSayfasi() {
		String dize = Runler.hazir("muhurlu_kitap");
		Runler.Sayfa sayfa = dize == null ? null : Runler.coz(dize);
		kontrol("hazir sayfa muhurlu_kitap var ve gecerli", dize, sayfa != null && Runler.hazirAdlari().contains("muhurlu_kitap")
				&& sayfa.ana().equals("muhurlu_kitap"));
		List<String> hepsi = new ArrayList<>(List.of(dize.split(",")));
		hepsi.removeIf(Runler::uygulandi); // uygulanmış rün de, parça da değil: yalnız uygulanmamış rünler kalsın
		hepsi.removeIf(r -> Runler.run(r) == null); // parçalar
		kontrol("hazir sayfada yalniz uygulanmis runler", hepsi, hepsi.isEmpty());
		Runler.Sayfa oneri = Runler.oneri("demir_boynuz", null);
		kontrol("Demir Boynuz'un onerisi muhurlu_kitap sayfasi", oneri == null ? "null" : oneri.dize(), oneri != null && oneri.dize().equals(dize));
		String tr = c.computeOnClient(mc -> RunSayfaIstemci.hazirAdi("muhurlu_kitap"));
		kontrol("hazir sayfa adi (tr) cevrilmis", tr, tr.equals("Destek (Mühürsüz Kitap)"));
	}

	// --- Yerleşim: başlıklar, sütunlar, alt düğmeler (iki dil × 854x480 GUI 2 ve 3 × 1920x1080 GUI 4) ---

	private void yerlesim(String dil) {
		int eski = c.computeOnClient(mc -> mc.options.guiScale().get());
		int[][] boyutlar = {{854, 480, 2}, {854, 480, 3}, {1920, 1080, 4}};
		List<String> sorunlar = new ArrayList<>();
		StringBuilder secici = new StringBuilder();
		for (int[] b : boyutlar) {
			c.getInput().resizeWindow(b[0], b[1]);
			c.runOnClient(mc -> {
				mc.options.guiScale().set(b[2]);
				mc.resizeGui();
				mc.gui.setScreen(new RunSecimEkrani(null, "kral_muhafizi", "s:1", dil.equals("en") ? "Page 1" : "Sayfa 1", hazir(DOVUSCU)));
			});
			c.waitTicks(3);
			String etiket = dil + " " + b[0] + "x" + b[1] + "/GUI" + b[2];
			for (String sorun : c.computeOnClient(RunSecimEkrani::yerlesimSorunlari)) sorunlar.add(etiket + " duzenleme: " + sorun);
			c.takeScreenshot("runsayfa-yerlesim-" + dil + "-" + b[0] + "-g" + b[2]);
			c.runOnClient(mc -> mc.gui.setScreen(new SecimEkrani()));
			c.waitTicks(3);
			for (String sorun : c.computeOnClient(SecimEkrani::altSorunlari)) sorunlar.add(etiket + " secim: " + sorun);
			int w = c.computeOnClient(mc -> RunSayfaListesi.secici(mc) == null ? 0 : RunSayfaListesi.secici(mc).getWidth());
			secici.append(' ').append(b[0]).append("/GUI").append(b[2]).append('=').append(w);
			if (b[0] == 854 && w < 80) sorunlar.add(etiket + ": sayfa secici dar (" + w + ")");
			c.takeScreenshot("runsayfa-secim-alt-" + dil + "-" + b[0] + "-g" + b[2]);
		}
		kontrol("yerlesim " + dil + ": baslik/sutun/alt dugme sorunu yok", sorunlar, sorunlar.isEmpty());
		satir("sayfa secici genislikleri (" + dil + "):" + secici);
		c.getInput().resizeWindow(854, 480);
		c.runOnClient(mc -> {
			mc.gui.setScreen(null);
			mc.options.guiScale().set(eski);
			mc.resizeGui();
		});
		c.waitTicks(3);
	}

	// --- Seçim ekranındaki açılır liste ---

	private void secimListesi() {
		Minyonlar.dalgalarKapali = true;
		s.runOnServer(sv -> {
			VadiNoktalari n = new VadiNoktalari();
			n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -45);
			n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 135);
			VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("execute as @p run vadi katil mavi");
		String hata = s.computeOnServer(Mac::baslat);
		bekleIstemci(60, mc -> mc.gui.screen() instanceof SecimEkrani);
		kontrol("mac secim asamasi", hata, hata == null && Mac.asama() == Mac.Asama.SECIM);
		c.waitTicks(5);
		String ilkMesaj = c.computeOnClient(mc -> RunSayfaListesi.secici(mc) == null ? "" : RunSayfaListesi.secici(mc).getMessage().getString());
		String etkinAd = c.computeOnClient(mc -> RunSayfaIstemci.hedefAdi(RunSayfaIstemci.etkin(), ""));
		kontrol("secicide etkin sayfanin adi", ilkMesaj, ilkMesaj.startsWith(etkinAd.substring(0, Math.min(6, etkinAd.length()))));
		tikla(RunSayfaListesi::seciciMerkezi);
		kontrol("acilir liste acildi", 0, (boolean) c.computeOnClient(mc -> mc.gui.screen() instanceof RunSayfaListesi));
		List<String> adlar = c.computeOnClient(RunSayfaListesi::adlar);
		kontrol("listede oyuncu sayfalari + oneri + hazirlar (" + adlar.size() + ")", adlar.size(),
				adlar.size() == adet() + 1 + Runler.hazirAdlari().size() + 1);
		int[] m = c.computeOnClient(mc -> RunSayfaListesi.satirMerkezi(mc, TANK, 2));
		c.getInput().setCursorPos(m[0], m[1]);
		c.waitTicks(3);
		c.takeScreenshot("runsayfa-secim-acilir-liste");
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(5);
		kontrol("listeden secince etkin sayfa degisti (tank)", etkin(), TANK.equals(etkin()) && hazir(TANK).equals(runSayfasi())
				&& c.computeOnClient(mc -> mc.gui.screen() instanceof SecimEkrani));
		String yeniMesaj = c.computeOnClient(mc -> RunSayfaListesi.secici(mc).getMessage().getString());
		String tankAdi = c.computeOnClient(mc -> RunSayfaIstemci.hazirAdi("tank"));
		kontrol("secici yeni adi gosteriyor", yeniMesaj, yeniMesaj.startsWith(tankAdi.substring(0, 4)));
	}

	// --- Maç sırasında ---

	private void macta() {
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kral_muhafizi"));
		c.runOnClient(mc -> mc.gui.setScreen(null));
		int t = bekle(400, sv -> Mac.asama() == Mac.Asama.OYUN);
		kontrol("mac basladi", t, t >= 0);
		String once = runSayfasi();
		kontrol("macta etkin sayfa degismez", islem(RunSayfalari.SEC, "s:1", "", ""), islem != null && TANK.equals(etkin()) && once.equals(runSayfasi()));
		kontrol("macta etkin olmayan sayfa adlandirilabilir", islem(RunSayfalari.ADLANDIR, "s:1", "Sayfa Bir", ""), islem == null);
		int n = adet();
		kontrol("macta yeni sayfa kaydedilir ama etkin olmaz", islem(RunSayfalari.YENI, "", "Maç Sayfası", hazir(BUYUCU)), islem == null
				&& adet() == n + 1 && TANK.equals(etkin()) && once.equals(runSayfasi()));
		islem(RunSayfalari.SIL, sonHedef(), "", "");
		s.runCommand("execute as @p run sampiyon runler");
		bekleIstemci(40, mc -> RunSayfalariEkrani.acik(mc) != null);
		c.waitTicks(3);
		tikla(mc -> RunSayfalariEkrani.acik(mc).kartMerkezi("s:1"));
		boolean etkinYap = c.computeOnClient(mc -> RunSayfalariEkrani.acik(mc).dugmeEtkin(0));
		kontrol("macta koleksiyon acilir, Etkin yap soluk", 0, (boolean) c.computeOnClient(mc -> RunSayfalariEkrani.acik(mc) != null) && !etkinYap);
		c.takeScreenshot("runsayfa-macta");
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(Mac::iptal);
		Minyonlar.dalgalarKapali = false;
		c.waitTicks(10);
		s.runCommand("execute as @p run vadi ayril");
		c.waitTicks(5);
		islem(RunSayfalari.ADLANDIR, "s:1", "Sayfa Bir", "");
	}

	// --- İngilizce ---

	private void ingilizce() {
		dilSec("en_us", "Rune Pages");
		s.runOnServer(sv -> oyuncu(sv).setAttached(Sampiyonlar.RUN_SAYFALARI, new RunSayfalari.Koleksiyon(
				RunSayfalari.koleksiyon(oyuncu(sv)).sayfalar().stream().map(k -> k.no() == 1 ? new RunSayfalari.Kayit(1, "", k.dize()) : k).toList(),
				RunSayfalari.koleksiyon(oyuncu(sv)).etkin(), RunSayfalari.koleksiyon(oyuncu(sv)).sonNo())));
		c.waitTicks(3);
		String ad = c.computeOnClient(mc -> RunSayfaIstemci.ad(RunSayfaIstemci.koleksiyon().bul("s:1")));
		kontrol("ingilizce varsayilan ad 'Page 1'", ad, ad.equals("Page 1"));
		c.runOnClient(mc -> mc.gui.setScreen(new RunSayfalariEkrani(null, "kral_muhafizi")));
		c.waitTicks(3);
		c.runOnClient(mc -> RunSayfalariEkrani.acik(mc).gorunurYap(BUYUCU));
		c.waitTicks(2);
		int[] k = c.computeOnClient(mc -> RunSayfalariEkrani.acik(mc).kartMerkezi(BUYUCU));
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(3);
		c.takeScreenshot("runsayfa-koleksiyon-en");
		c.runOnClient(mc -> mc.gui.setScreen(new RunSecimEkrani(RunSayfalariEkrani.acik(mc), "kral_muhafizi", "s:1", "Page 1", hazir(DOVUSCU))));
		c.waitTicks(3);
		String ikincil = hazir(DOVUSCU).split(",")[4];
		int[] m = c.computeOnClient(mc -> RunSecimEkrani.merkez(mc, 3, ikincil, 0));
		c.getInput().setCursorPos(m[0], m[1]);
		c.waitTicks(3);
		String bilgi = c.computeOnClient(RunSecimEkrani::bilgiMetni);
		kontrol("en: bilgi paneli dolu", bilgi == null ? 0 : bilgi.length(), bilgi != null && bilgi.length() > 20);
		c.takeScreenshot("runsayfa-duzenleme-en");
		c.runOnClient(mc -> mc.gui.setScreen(new SecimEkrani()));
		c.waitTicks(3);
		tikla(RunSayfaListesi::seciciMerkezi);
		int[] r = c.computeOnClient(mc -> RunSayfaListesi.satirMerkezi(mc, "s:1", 0));
		c.getInput().setCursorPos(r[0], r[1]);
		c.waitTicks(3);
		c.takeScreenshot("runsayfa-secim-acilir-liste-en");
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(5);
		kontrol("en: listeden Page 1 secildi", etkin(), "s:1".equals(etkin()));
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(2);
		buyukOlcek();
		yerlesim("en");
		beklenenOzet = s.computeOnServer(sv -> ozet(RunSayfalari.koleksiyon(oyuncu(sv))));
		satir("kayitli koleksiyon: " + beklenenOzet);
	}

	/** GUI ölçeği 3 (854×480'de 284×160): ekranlar küçülür, taşmaz; tıklama ölçekli koordinatta doğru karta düşer. */
	private void buyukOlcek() {
		int eski = c.computeOnClient(mc -> mc.options.guiScale().get());
		c.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.resizeGui();
			mc.gui.setScreen(new RunSayfalariEkrani(null, "kral_muhafizi"));
		});
		c.waitTicks(3);
		tikla(mc -> RunSayfalariEkrani.acik(mc).kartMerkezi("s:2"));
		String sec = c.computeOnClient(mc -> RunSayfalariEkrani.acik(mc).secili());
		kontrol("olcek 3: tiklama dogru karta duser", sec, "s:2".equals(sec));
		c.takeScreenshot("runsayfa-olcek3-koleksiyon");
		c.runOnClient(mc -> mc.gui.setScreen(new RunSecimEkrani(null, "kral_muhafizi", "s:2", "Büyü Sayfam", hazir(BUYUCU))));
		c.waitTicks(3);
		String ana = hazir(BUYUCU).split(",")[0];
		int[] m = c.computeOnClient(mc -> RunSecimEkrani.merkez(mc, 2, ana, 0));
		c.getInput().setCursorPos(m[0], m[1]);
		c.waitTicks(3);
		String bilgi = c.computeOnClient(RunSecimEkrani::bilgiMetni);
		String ad = c.computeOnClient(mc -> Ceviri.runAdi(ana).getString());
		kontrol("olcek 3: imlec dogru rune duser", bilgi, bilgi != null && bilgi.startsWith(ad));
		c.takeScreenshot("runsayfa-olcek3-duzenleme");
		c.runOnClient(mc -> {
			mc.gui.setScreen(null);
			mc.options.guiScale().set(eski);
			mc.resizeGui();
		});
		c.waitTicks(2);
	}

	private void dilSec(String dil, String baslik) {
		c.runOnClient(mc -> {
			mc.options.languageCode = dil;
			mc.getLanguageManager().setSelected(dil);
			mc.reloadResourcePacks();
		});
		c.waitFor(mc -> mc.gui.overlay() == null
				&& net.minecraft.locale.Language.getInstance().getOrDefault("sampiyonlar.run_sayfa.baslik").equals(baslik), 20 * 60);
	}
}
