package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.Kasif;
import com.kuzencraft.sampiyonlar.client.MinimapHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Locale;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * Harita boyu ultiler (kullanıcı, 22 Kasım 2026: "haritanın bir ucundan bir ucuna ölç, 10 blok ekle; görünmez duvarda
 * bitsin"): düz dünyada gerçek Vadi maskesiyle. Buz Okçusu ve Kaşif R haritanın en uzun açık hattını (403 blok) geçer,
 * içerideki bariyerde sönmez; dördü de sınırın dışındaki hedefe değmez (taşınmış Vadi'de de); minimap yolu sınırda
 * kesilir; uzun merminin görseli yolunun üstündeki uzak oyuncuya gider. Hazır olmayan haritada takımsız izleyiciye
 * (ortak sis) sisteki atış, yol alanın dışına çıktı diye gitmez (atanın yeri paketten hesaplanıyordu).
 */
public class UltiSiniriTest extends TestTabani {
	/** Yerel: en uzun açık hattın uçları (maske sütunları). */
	private static final Vec3 BAS = new Vec3(-53.5, -60, -75.5), SON = new Vec3(229.5, -60, 212.5);
	/** Yerel: sınıra 11 blok iç nokta ve sınırın 18 blok dışındaki hedef (kuzeydoğu boş köşe). */
	private static final Vec3 IC = new Vec3(193.5, -60, -38.5), DIS = new Vec3(214.5, -60, -58.5);

	private static final Vec3 ONIZLEME = new Vec3(160.5, -60, -7.5);

	private String ad;

	@Override
	public void runTest(ClientGameTestContext context) {
		TumTestler.haritaTanimiGerekli(); // setin hazır harita tanımı (ozgun: yok, atlanır)
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		ekranOnEki = "ultisiniri-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			ad = gercekAd(s);
			s.runOnServer(sv -> {
				VadiNoktalari.kaydet(sv, VadiNoktalari.vadiHaritasi());
				Takimlar.katil(oyuncu(sv), Takimlar.MAVI);
			});

			// Uçtan uca (maçtaki gibi iki uç yüklü); yolun ortasında haritanın içindeki bariyer
			Vec3 yon = SON.subtract(BAS).normalize(), hedef = SON.subtract(yon.scale(1.5));
			Vec3 orta = BAS.lerp(SON, 0.5);
			parcaTut(hedef, true);
			parcaTut(orta, true);
			c.waitTicks(20);
			s.runCommand(String.format(Locale.ROOT, "fill %d -60 %d %d -52 %d minecraft:barrier", (int) orta.x - 1, (int) orta.z - 1,
					(int) orta.x + 1, (int) orta.z + 1));
			for (String id : new String[] {"buz_okcusu", "kasif"}) {
				float k = atis(id, BAS, hedef, 360);
				kontrol(id + " R: haritanin obur ucuna (402 blok) vardi, icerideki bariyerde sonmedi", k, k > 1);
			}
			parcaTut(hedef, false);
			parcaTut(orta, false);

			// Sınırın dışındaki hedef
			parcaTut(DIS, true);
			for (String id : new String[] {"buz_okcusu", "kasif", "roketci", "sis_nisancisi"}) {
				float k = atis(id, IC, DIS, 120);
				kontrol(id + " R: sinirin disindaki hedefe degmez", k, k == 0);
			}
			parcaTut(DIS, false);

			// Uzun mermi: atıştan 150 blok ötede, yolun üstünde duran oyuncu görseli alır
			int alici = s.computeOnServer(sv -> {
				Vec3 p = oyuncu(sv).position();
				int id = GorselEfekt.mermi(sv.overworld(), Kasif.STIL_KS_DALGA, p.add(-150, 1, 0), new Vec3(1, 0, 0), 2, 300, 1, null);
				int n = GorselEfekt.aliciSayisi(id);
				GorselEfekt.bitir(sv.overworld(), id, p);
				return n;
			});
			kontrol("uzun merminin gorseli yolun ustundeki uzak oyuncuya gider", alici, alici == 1);

			onizleme();

			// Gerçek dünyaya taşınmış Vadi: sınır yerel hatla birlikte kayar
			Vec3 kok = new Vec3(1000, 0, 2000);
			s.runOnServer(sv -> {
				VadiNoktalari n = VadiNoktalari.vadiHaritasi();
				n.yerlesimAyarla(new VadiYerlesimi("minecraft:overworld", 1000, -64, 2000));
				VadiNoktalari.kaydet(sv, n);
				Takimlar.katil(oyuncu(sv), Takimlar.MAVI);
			});
			parcaTut(DIS.add(kok), true);
			float disari = atis("kasif", IC.add(kok), DIS.add(kok), 120);
			kontrol("tasinmis Vadi: sinirin disindaki hedefe degmez", disari, disari == 0);
			Vec3 icHedef = IC.add(DIS.subtract(IC).normalize().scale(6));
			float iceri = atis("kasif", IC.add(kok), icHedef.add(kok), 120);
			kontrol("tasinmis Vadi: sinirin icindeki hedefe deger", iceri, iceri > 1);
			parcaTut(DIS.add(kok), false);
		}
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			ortakSis();
		}
		bitir("Ulti siniri");
	}

	/** Takımsız oyuncu, hazır olmayan harita: sis alanı üslerin kutusu + 120 (x −120…220). */
	private void ortakSis() {
		Minyonlar.dalgalarKapali = true;
		ad = gercekAd(s);
		s.runOnServer(sv -> {
			VadiNoktalari n = new VadiNoktalari();
			n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
			n.kirmizi = new VadiNoktalari.Us(100.5, -60, 100.5, 90);
			VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("vadi bot ekle mavi tas_dev kolay");
		s.runCommand("vadi bot ekle kirmizi tas_dev kolay");
		c.waitTicks(5);
		String hata = s.computeOnServer(Mac::baslat);
		for (int t = 0; t < 400 && s.computeOnServer(sv -> Mac.asama()) != Mac.Asama.OYUN; t += 5) {
			s.runOnServer(sv -> Mac.secimSayaci(2));
			c.waitTicks(5);
		}
		s.runCommand("gamemode survival " + ad);
		s.runCommand("tp " + ad + " 240.5 -60 -90.5 0 0"); // alanın dışında, yolun üstünde
		c.waitTicks(30);
		int[] r = s.computeOnServer(sv -> {
			Vec3 sisli = new Vec3(50.5, -59, -90.5), acik = new Vec3(230.5, -59, -90.5), dogu = new Vec3(1, 0, 0);
			int ortak = Sis.izleyenTakimi(oyuncu(sv)) != null && !Sis.izleyenAlir(oyuncu(sv), sisli) ? 1 : 0;
			int once = GorselEfekt.bekleyenSayisi();
			int a = GorselEfekt.mermi(sv.overworld(), Kasif.STIL_KS_DALGA, sisli, dogu, 2, 416, 1, null);
			int sizan = GorselEfekt.bekleyenSayisi() - once + GorselEfekt.aliciSayisi(a);
			GorselEfekt.bitir(sv.overworld(), a, sisli);
			int b = GorselEfekt.mermi(sv.overworld(), Kasif.STIL_KS_DALGA, acik, dogu, 2, 100, 1, null);
			int disarida = GorselEfekt.aliciSayisi(b);
			GorselEfekt.bitir(sv.overworld(), b, acik);
			return new int[] {ortak, sizan, disarida};
		});
		kontrol("ortak sis kurulumu: takimsiz oyuncu, atis noktasi sisli", hata + "/" + r[0], r[0] == 1);
		kontrol("ortak sis: sisteki atis alanin disina cikinca gonderilmez", r[1], r[1] == 0);
		kontrol("ortak sis: alanin disinda atilan mermi gorunur", r[2], r[2] == 1);

		// Zeminde kayan mermi görselini yeni noktadan yeniden başlatır: yeni nokta alanın dışında (x > 220)
		s.runCommand("fill 225 -60 -92 227 -60 -89 minecraft:stone_slab");
		c.waitTicks(3);
		int kayan = kayanAlici(200.5);
		kontrol("ortak sis: alanin disinda zeminde kayip yenilenen sisli atis gonderilmez", kayan, kayan == 0);
		int acikKayan = kayanAlici(222.5);
		kontrol("ortak sis: alanin disinda atilip kayan mermi gorunur", acikKayan, acikKayan == 1);
		s.runOnServer(Mac::iptal);
	}

	/** Zeminde kayan mermi atar; uçuş boyunca (ilk ve yenilenen görseli) en çok kaç alıcısı oldu. */
	private int kayanAlici(double x) {
		int ilk = s.computeOnServer(sv -> {
			int isaret = GorselEfekt.yeniId();
			Mermi.firlat(new Mermi(Botlar.hepsi().get(0), new Vec3(x, -59.65, -90.5), new Vec3(1, 0, 0), 1, 60)
					.gorsel(Kasif.STIL_KS_DALGA, 1));
			return isaret;
		});
		int enCok = 0;
		for (int t = 0; t < 70; t++) {
			enCok = Math.max(enCok, s.computeOnServer(sv -> {
				int n = 0;
				for (int id = ilk + 1; id < ilk + 20; id++) n = Math.max(n, GorselEfekt.aliciSayisi(id));
				return n;
			}));
			c.waitTick();
		}
		return enCok;
	}

	/**
	 * R'yi {@code bas}'tan {@code hedef}teki düşman kuklaya atar.
	 *
	 * @return kuklanın kaybı (kukla yoksa -1)
	 */
	private float atis(String id, Vec3 bas, Vec3 hedef, int sinir) {
		sec(id);
		bak(bas, hedef);
		int k = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), hedef, 90, Takimlar.KIRMIZI, false).getId());
		s.runOnServer(sv -> {
			if (kuklaVarlik(sv, k) instanceof Kukla kukla) kukla.setNoGravity(true);
		});
		c.waitTicks(5);
		yetenek(3);
		bekle(sinir, sv -> kayip(sv, k) > 0);
		float kayip = kayip(k);
		temizle();
		return kayip;
	}

	private void parcaTut(Vec3 p, boolean tut) {
		int x = (int) Math.floor(p.x), z = (int) Math.floor(p.z);
		s.runCommand(String.format(Locale.ROOT, "forceload %s %d %d %d %d", tut ? "add" : "remove", x - 20, z - 20, x + 20, z + 20));
		c.waitTicks(5);
	}

	private void sec(String id) {
		s.runOnServer(sv -> {
			AbilityManager.sampiyonSec(oyuncu(sv), ChampionRegistry.get(id));
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			st(sv).derece[3] = 1;
			st(sv).mana = st(sv).maxMana();
		});
	}

	private void bak(Vec3 bas, Vec3 hedef) {
		double yaw = Math.toDegrees(Math.atan2(-(hedef.x - bas.x), hedef.z - bas.z));
		s.runCommand(String.format(Locale.ROOT, "tp %s %.2f -60 %.2f %.3f 0", ad, bas.x, bas.z, yaw));
		c.waitTicks(30);
	}

	/** Maçta gerçek tuş: minimapteki sarı yol sınırda biter. */
	private void onizleme() {
		s.runCommand("execute as " + ad + " run vadi katil mavi");
		String hata = s.computeOnServer(Mac::baslat);
		for (int t = 0; t < 400 && s.computeOnServer(sv -> Mac.asama()) != Mac.Asama.OYUN; t += 5) {
			s.runOnServer(sv -> Mac.secimSayaci(2));
			c.waitTicks(5);
		}
		kontrol("mac basladi", String.valueOf(hata), s.computeOnServer(sv -> Mac.asama()) == Mac.Asama.OYUN);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		sec("kasif");
		bak(ONIZLEME, DIS); // sınıra ~56 blok, doku kenarına ~92 (portre ilk ~17 bloğu örter)
		double kisa = nisanla("sinirda-yol");
		kontrol("minimapte ulti yolu sinirda biter (sinir ~56 blok; doku kenari ~92)", kisa, kisa > 20 && kisa < 60);
		bak(BAS, SON);
		double uzun = nisanla("uctan-uca-yol");
		kontrol("minimapte ulti yolu haritanin obur ucuna varir", uzun, uzun > 300); // ~405; uçlar portre ve nexus simgesinin altında, eski menzil 120
		s.runOnServer(Mac::iptal);
		c.waitTicks(5);
	}

	/** R'yi basılı tutar, ekranı alır, nişanı iptal eder. */
	private double nisanla(String ekran) {
		c.getInput().holdKey(o -> SampiyonlarClient.TUSLAR[3]);
		c.waitTicks(6);
		double blok = yolUzunlugu(c.takeScreenshot(ekranOnEki + ekran));
		c.getInput().holdKey(o -> o.keyUse); // sağ tık iptali tick'te okunur: bas-çek değil basılı
		c.waitTicks(2);
		c.getInput().releaseKey(o -> SampiyonlarClient.TUSLAR[3]);
		c.waitTicks(2);
		c.getInput().releaseKey(o -> o.keyUse);
		c.waitTicks(4);
		return blok;
	}

	/** Minimapteki sarı yolun uçtan uca boyu (blok; doku 288 bloğu kapsar). */
	private double yolUzunlugu(Path png) {
		int[] y = c.computeOnClient(mc -> MinimapHud.yer(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
		int k = c.computeOnClient(mc -> (int) mc.getWindow().getGuiScale());
		try {
			BufferedImage g = ImageIO.read(png.toFile());
			int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = -1, z1 = -1;
			for (int px = y[0] * k; px < (y[0] + y[2]) * k; px++) {
				for (int py = y[1] * k; py < (y[1] + y[2]) * k; py++) {
					if ((g.getRGB(px, py) & 0xFFFFFF) != 0xFFE070) continue;
					x0 = Math.min(x0, px);
					x1 = Math.max(x1, px);
					z0 = Math.min(z0, py);
					z1 = Math.max(z1, py);
				}
			}
			return x1 < 0 ? 0 : Math.hypot(x1 - x0, z1 - z0) / (y[2] * k) * 288;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
