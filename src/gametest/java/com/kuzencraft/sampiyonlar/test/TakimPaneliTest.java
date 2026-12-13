package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.Dokular;
import com.kuzencraft.sampiyonlar.client.MinimapHud;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.MinimapPayload;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Sağ taraftaki takım paneli (LoL): takım arkadaşları yuvarlak portre + can + ulti (hazır / bekleme saniyesi) + ölüyse yeniden
 * doğma sayacı; üstünde yalnız ÖLÜ rakipler (sayaçla). Sis kuralı: yaşayan rakibin canı/ultisi/konumu gelmez; ölü rakibin konumu
 * ve canı da gelmez, yalnız yeniden doğma süresi gelir. 5v5 botlu maç; ekran görüntüsü {@code takimpaneli-*}.
 * Pikselden ölçülür: ölü portre tanınır (dokunun ayrıntısının en az %40'ı kalır), Tab açıkken panel çizilmez.
 */
public class TakimPaneliTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		ekranOnEki = "takimpaneli-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				n.yapilar = new ArrayList<>(List.of(new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", 55.5, 0.5)));
				VadiNoktalari.kaydet(sv, n);
				Takimlar.katil(oyuncu(sv), Takimlar.MAVI);
			});
			s.runCommand("vadi bot doldur kolay");
			c.waitTicks(5);
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("baslat: 5v5 secim", hata, hata == null && Mac.asama() == Mac.Asama.SECIM);
			for (int t = 0; t < 400 && Mac.asama() != Mac.Asama.OYUN; t += 5) {
				s.runOnServer(sv -> Mac.secimSayaci(2));
				c.waitTicks(5);
			}
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(10);

			// Takım arkadaşlarından biri ultisini hazır, biri beklemede; biri ölü. Rakiplerden biri ölü.
			String[] id = s.computeOnServer(sv -> {
				List<Bot> dost = new ArrayList<>(), rakip = new ArrayList<>();
				for (Bot b : Botlar.hepsi()) (Takimlar.MAVI.equals(Takimlar.takimi(b)) ? dost : rakip).add(b);
				AbilityManager.durum(dost.get(0)).statlar.derece[3] = 1;
				AbilityManager.durum(dost.get(0)).sayaclar[3] = 0;
				AbilityManager.durum(dost.get(1)).statlar.derece[3] = 1;
				AbilityManager.durum(dost.get(1)).sayaclar[3] = 45 * 20;
				// Ölecekler sabit: rastgele şampiyon ölümü erteleyebilir (Ölümsüz Komutan), dokusunun üstü de ölçülemeyecek kadar düz olabilir
				AbilityManager.sampiyonSec(dost.get(2), ChampionRegistry.get("minik_topcu"));
				AbilityManager.sampiyonSec(rakip.get(0), ChampionRegistry.get("kor_kiz"));
				AbilityManager.sampiyonSec(rakip.get(1), ChampionRegistry.get("buz_okcusu"));
				dost.get(2).kill(dost.get(2).level());
				rakip.get(0).kill(rakip.get(0).level());
				return new String[] {dost.get(2).getId() + "", rakip.get(0).getId() + "", rakip.get(1).getId() + ""};
			});
			c.waitTicks(30);
			int oluDost = Integer.parseInt(id[0]), oluRakip = Integer.parseInt(id[1]), canliRakip = Integer.parseInt(id[2]);
			var birimler = c.computeOnClient(mc -> MinimapHud.durum().birimler());
			var od = birimler.stream().filter(b -> b.id() == oluDost).findFirst().orElse(null);
			var or = birimler.stream().filter(b -> b.id() == oluRakip).findFirst().orElse(null);
			var cr = birimler.stream().filter(b -> b.id() == canliRakip).findFirst().orElse(null);
			kontrol("olu takim arkadasi: olu + yeniden dogma sayaci", od == null ? "yok" : od.ulti() + "/" + od.dogma(), od != null && od.olu() && od.dogma() > 0);
			kontrol("olu rakip: sis disinda da gelir, sayacli, konum/can/ulti yok", or == null ? "yok" : or.olu() + "/" + or.dogma() + "/" + or.x() + "," + or.z() + "/" + or.can(),
					or != null && or.olu() && or.dogma() > 0 && or.x() == 0 && or.z() == 0 && or.can() == 0);
			kontrol("yasayan rakip: ulti bilgisi gitmez (gorunmuyorsa hic gelmez)", cr == null ? "gelmedi" : String.valueOf(cr.ulti()), cr == null || cr.ulti() == -1);
			long ultili = birimler.stream().filter(b -> b.tur() == MinimapPayload.SAMPIYON && b.takim() == 1 && !b.olu() && b.ulti() >= 0).count();
			kontrol("hicbir yasayan rakibin ultisi bilinmez", ultili, ultili == 0);
			long hazir = birimler.stream().filter(b -> b.tur() == MinimapPayload.SAMPIYON && b.takim() == 0 && b.ulti() == 0).count();
			long bekleyen = birimler.stream().filter(b -> b.tur() == MinimapPayload.SAMPIYON && b.takim() == 0 && b.ulti() > 30).count();
			kontrol("dost ultileri: hazir ve bekleyen", hazir + "/" + bekleyen, hazir >= 1 && bekleyen >= 1);
			f5Ekran("5v5-olu-dost-ve-rakip");

			// İkinci rakip de ölünce panelde iki ölü rakip
			s.runOnServer(sv -> {
				for (Bot b : Botlar.hepsi()) if (b.getId() == canliRakip) b.kill(b.level());
			});
			c.waitTicks(30);
			long oluRakipSayisi = c.computeOnClient(mc -> MinimapHud.durum().birimler().stream().filter(b -> b.olu() && b.takim() == 1).count());
			kontrol("iki olu rakip", oluRakipSayisi, oluRakipSayisi == 2);
			f5Ekran("iki-olu-rakip");
			portrePikselleri();

			// Yatay yerleşim: panel minimapin üstünde, onunla çakışmaz; küçük/büyük GUI ölçeğinde de ekran içinde
			int eskiOlcek = c.computeOnClient(mc -> mc.options.guiScale().get());
			for (int olcek : new int[] {1, 4}) {
				c.runOnClient(mc -> mc.options.guiScale().set(olcek));
				c.waitTicks(10);
				int[] yer = c.computeOnClient(mc -> MinimapHud.yer(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
				kontrol("minimap ekranda (olcek " + olcek + ")", yer[1], yer[1] > 40 && yer[0] > 0);
				f5Ekran("olcek-" + olcek);
			}
			c.runOnClient(mc -> mc.options.guiScale().set(eskiOlcek));
		}
		bitir("Takim paneli");
	}

	/** Çizilen portreleri ekran görüntüsünden ölçer (paket doğruyken çizim bozuk olabilir). */
	private void portrePikselleri() {
		List<MinimapHud.Hucre> yerler = c.computeOnClient(mc -> MinimapHud.panelYerleri(mc.getWindow().getGuiScaledWidth(),
				mc.getWindow().getGuiScaledHeight()));
		int k = c.computeOnClient(mc -> (int) mc.getWindow().getGuiScale());
		BufferedImage kapali = oku(c.takeScreenshot(ekranOnEki + "tab-kapali"));

		int olculen = 0;
		double enAz = 1;
		for (MinimapHud.Hucre h : yerler) {
			if (!h.birim().olu()) continue;
			double a = ayrinti(kapali, h, k);
			if (a < 0) continue; // dokunun üst kısmı düz renk: ölçülemez
			olculen++;
			enAz = Math.min(enAz, a);
		}
		kontrol("olu portre taninir (doku ayrintisi en az %40; olculen " + olculen + ")", enAz, olculen > 0 && enAz >= 0.4);

		MinimapHud.Hucre canli = yerler.stream().filter(h -> !h.rakip() && !h.birim().olu()).findFirst().orElse(null);
		if (canli == null) {
			kontrol("panelde yasayan takim arkadasi var", "yok", false);
			return;
		}
		int hx = canli.x() * k, hy = (canli.y() + canli.cap() / 2) * k; // halkanın sol ucu
		int acikRenk = kapali.getRGB(hx, hy) & 0xFFFFFF;
		kontrol("tab kapali: dost halkasi cizili", Integer.toHexString(acikRenk), acikRenk == DOST_HALKA);
		c.getInput().holdKey(o -> o.keyPlayerList);
		c.waitTicks(5);
		BufferedImage tab = oku(c.takeScreenshot(ekranOnEki + "tab-acik"));
		c.getInput().releaseKey(o -> o.keyPlayerList);
		c.waitTicks(2);
		int tabRenk = tab.getRGB(hx, hy) & 0xFFFFFF;
		kontrol("tab acik: takim paneli tablonun ustune cizilmez", Integer.toHexString(tabRenk), tabRenk != DOST_HALKA);
	}

	/** Halka rengi ortak paletten (Ar-Ge 27: TakimRengi). */
	private static final int DOST_HALKA = com.kuzencraft.sampiyonlar.client.TakimRengi.dostRengi() & 0xFFFFFF;

	/**
	 * Portrenin üst %30'unda ekran parlaklığının doku parlaklığına göre eğimi: 1 = örtüsüz, 0 = düz renk (tanınmaz).
	 * @return eğim; doku orada düzse -1
	 */
	private double ayrinti(BufferedImage ekran, MinimapHud.Hucre h, int k) {
		BufferedImage doku = c.computeOnClient(mc -> {
			try (InputStream in = mc.getResourceManager().open(Dokular.portre(h.birim().sampiyon()))) {
				return ImageIO.read(in);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		});
		int d = (h.cap() - 2) * k, x0 = (h.x() + 1) * k, y0 = (h.y() + 1) * k;
		double r = d / 2.0, n = 0, tx = 0, ty = 0, txx = 0, txy = 0, w = doku.getWidth(), yuk = doku.getHeight();
		for (int y = 0; y < d * 0.3; y++) {
			for (int x = 0; x < d; x++) {
				if (Math.hypot(x + 0.5 - r, y + 0.5 - r) > r - 2 * k) continue; // kenar basamakları sayılmaz
				// Yalnız düz, saydam olmayan doku alanı: örnek iki dokunun sınırına düşünce GPU hangisini seçeceği belli değil
				double u = (x + 0.5) * w / d, v = (y + 0.5) * yuk / d;
				int renk = doku.getRGB((int) u, (int) v);
				boolean duz = renk >>> 24 == 255;
				for (double i = -0.51; i < 1; i += 1.02) {
					for (double j = -0.51; j < 1; j += 1.02) {
						duz &= doku.getRGB((int) Math.clamp(u + i, 0, w - 1), (int) Math.clamp(v + j, 0, yuk - 1)) == renk;
					}
				}
				if (!duz) continue;
				double a = parlaklik(renk);
				double b = parlaklik(ekran.getRGB(x0 + x, y0 + y));
				n++;
				tx += a;
				ty += b;
				txx += a * a;
				txy += a * b;
			}
		}
		double degisim = n * txx - tx * tx;
		return n == 0 || degisim / (n * n) < 20 ? -1 : (n * txy - tx * ty) / degisim;
	}

	private static double parlaklik(int rgb) {
		return 0.299 * (rgb >> 16 & 255) + 0.587 * (rgb >> 8 & 255) + 0.114 * (rgb & 255);
	}

	private static BufferedImage oku(Path p) {
		try {
			return ImageIO.read(p.toFile());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
