package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.DostSecimEkrani;
import com.kuzencraft.sampiyonlar.client.HaritaSecimEkrani;
import com.kuzencraft.sampiyonlar.client.MinimapHud;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.network.HaritaHedefPayload;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.mojang.blaze3d.platform.InputConstants;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Evrensel hedefli büyü ve yetenekler hedefi oyuncuya seçtirir (22 Kasım geri bildirimi: "Işınlan'a basınca rastgele bir
 * yere uçuyor, Denge Bekçisi ultisi de"). Maçta gerçek tuşla: duvarın ardındaki dost minyona bakarken Işınlanma kendiliğinden
 * başlamaz; Denge Bekçisi ultisi dost seçmez; Fitil Cini ultisi ve Buz Okçusu Şahin'i duvara düşmez. Hepsi seçim açar (dost: portreler; hızlı atışta nişandaki dost ekransız),
 * bekleme harcanmaz. Sonra seçimin bütün yolu: portrede dosta, haritada noktaya gerçek tık, menzil dışı ve sahte paket reddi,
 * Esc'te bedel yok, Kurtuluş, minimapte ulti yolu (piksel), kot farkı ve kaya aşan ulti, botun Işınlanması.
 */
@Katman(Katman.HIZLI)
public class EvrenselHedefTest extends TestTabani {
	private Minyon minyon;
	private String ad;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		ekranOnEki = "evrensel-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 100.5, 90);
				VadiNoktalari.kaydet(sv, n);
			});
			ad = gercekAd(s);
			s.runCommand("execute as " + ad + " run vadi katil mavi");
			s.runCommand("vadi bot ekle mavi tas_dev kolay");
			c.waitTicks(3);
			String hata = s.computeOnServer(Mac::baslat);
			for (int t = 0; t < 400 && s.computeOnServer(sv -> Mac.asama()) != Mac.Asama.OYUN; t += 5) {
				s.runOnServer(sv -> Mac.secimSayaci(2));
				c.waitTicks(5);
			}
			kontrol("mac basladi", String.valueOf(hata), s.computeOnServer(sv -> Mac.asama()) == Mac.Asama.OYUN);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runCommand("fill 30 -60 18 30 -54 23 minecraft:stone");

			// Işınlanma: bakış ışınında duvarın ardında dost minyon
			sec("tas_dev", -1);
			s.runOnServer(sv -> {
				oyuncu(sv).setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "isinlanma,arindirma");
				SihirdarBuyuleri.beklemeSifirla(oyuncu(sv));
				Minyon m = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				m.snapTo(90.5, -60, 24.5, 0, 0); // 70 blok: ışından 4 blok yanda (eski kod 7 blok tolerans veriyordu)
				m.setNoAi(true);
				minyon = m;
			});
			c.waitTicks(3);
			c.getInput().pressKey(o -> SampiyonlarClient.BUYU_TUSLARI[0]);
			c.waitTicks(8);
			boolean tp = s.computeOnServer(sv -> SihirdarBuyuleri.isinlaniyor(oyuncu(sv)));
			kontrol("isinlanma: duvar ardindaki birimi kendisi secmez, harita acar", tp + "/" + ekranAcik(), !tp && ekranAcik());

			// Denge Bekçisi R
			sec("denge_bekcisi", 3);
			c.getInput().pressKey(o -> SampiyonlarClient.TUSLAR[3]);
			c.waitTicks(8);
			boolean shen = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
			kontrol("denge bekcisi R: dostu kendisi secmez, secim acar", shen + "/" + ekranAcik(), !shen && ekranAcik());

			// Konum hedefli uzun menzil
			sec("fitil_cini", 3);
			c.getInput().pressKey(o -> SampiyonlarClient.TUSLAR[3]);
			c.waitTicks(8);
			int mega = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[3]);
			kontrol("fitil cini R: duvara dusmez, harita acar", mega + "/" + ekranAcik(), mega == 0 && ekranAcik());

			sec("buz_okcusu", 2);
			c.getInput().pressKey(o -> SampiyonlarClient.TUSLAR[2]);
			c.waitTicks(8);
			int sahin = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[2]);
			kontrol("buz okcusu E: duvara dusmez, harita acar", sahin + "/" + ekranAcik(), sahin == 0 && ekranAcik());
			c.runOnClient(mc -> mc.gui.setScreen(null));
			dostSec();
			atisModlari();
			noktaSec();
			kurtulus();
			ultiYolu();
			botIsinlanir();
			oluykenKurtulus();
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(Mac::iptal);
		}
		bitir("Evrensel hedef");
	}

	private static Bot bot(MinecraftServer sv) {
		return Botlar.hepsi().get(0);
	}

	/** Harita ekranında (x, z) dünya noktasına gerçek sol tık. */
	private void haritaTikla(double x, double z) {
		int[] p = c.computeOnClient(mc -> HaritaSecimEkrani.piksel(mc, x, z));
		c.getInput().setCursorPos(p[0], p[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(4);
	}

	private void dostSec() {
		sec("denge_bekcisi", 3);
		int botId = s.computeOnServer(sv -> {
			Bot b = bot(sv);
			b.zeka().elle = true;
			b.zeka().elleYuru(null, 1, null); // eski yürüme hedefi kalmasın
			b.teleportTo(70.5, -60, 70.5);
			return b.getId();
		});
		c.waitTicks(20); // minimap paketi (2 Hz)

		// Sahte paket: kendini "dost" diye seçemez
		int ben = s.computeOnServer(sv -> oyuncu(sv).getId());
		c.runOnClient(mc -> ClientPlayNetworking.send(new HaritaHedefPayload(HaritaHedefPayload.YETENEK, 3, false, ben, 0, 0, 0, 0)));
		c.waitTicks(5);
		boolean sahte = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
		kontrol("sahte paket: kendini secemez", sahte, !sahte);

		c.getInput().pressKey(o -> SampiyonlarClient.TUSLAR[3]);
		c.waitTicks(8);
		c.takeScreenshot(ekranOnEki + "dost-sec");
		int[] m = c.computeOnClient(mc -> DostSecimEkrani.merkez(mc, botId));
		c.getInput().setCursorPos(m[0], m[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(4);
		boolean kanal = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
		kontrol("portresi tiklanan dost: ulti kanali basladi, ekran kapandi", kanal + "/" + ekranAcik(), kanal && !ekranAcik());
		c.waitTicks(70);
		double d = s.computeOnServer(sv -> (double) oyuncu(sv).distanceTo(bot(sv)));
		kontrol("secilen dostun yanina indi (varisMesafe 175 birim)", d, d < 5);
	}

	/**
	 * Birlik Halinde iki atış modunda (kullanıcı, 22 Kasım): hızlı atışta (N) nişandaki dost şampiyona ekransız gider,
	 * nişanda kimse yoksa ve göstergeli modda harita değil dost portreleri açılır.
	 */
	private void atisModlari() {
		c.runOnClient(mc -> SampiyonlarClient.hizliAtis = true);
		String r = birlikAt(32.5, 20.5, 0, false);
		kontrol("hizli atis: nisandaki dosta ekransiz ulti", r, r.equals("kanal=true ekran=-"));
		r = birlikAt(32.5, 23.5, 0, false);
		kontrol("hizli atis: nisanin 3 blok yanindaki dost kendiliginden secilmez, portreler", r, r.equals("kanal=false ekran=DostSecimEkrani"));
		r = birlikAt(40.5, 20.5, -90, false);
		kontrol("hizli atis: duvarin ardindaki dost secilmez, portreler", r, r.equals("kanal=false ekran=DostSecimEkrani"));
		r = birlikAt(50.5, 50.5, 0, true);
		kontrol("hizli atis: ondeki dost minyon sampiyon sayilmaz, portreler", r, r.equals("kanal=false ekran=DostSecimEkrani"));
		c.runOnClient(mc -> SampiyonlarClient.hizliAtis = false);
		r = birlikAt(32.5, 20.5, 0, false);
		kontrol("gostergeli: nisanda dost olsa da portreler, harita yok", r, r.equals("kanal=false ekran=DostSecimEkrani"));
		c.runOnClient(mc -> mc.gui.setScreen(null));
	}

	/** Botu (z, x)'e koyar, oyuncuyu yaw'a baktırıp gerçek R tuşuna basar. @param minyon önüne dost minyon da koy */
	private String birlikAt(double z, double x, float yaw, boolean minyonlu) {
		sec("denge_bekcisi", 3);
		s.runCommand("tp " + ad + " 20.5 -60 20.5 " + yaw + " 0");
		s.runOnServer(sv -> {
			Kanal.kes(oyuncu(sv));
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			bot(sv).zeka().elle = true;
			bot(sv).zeka().elleYuru(null, 1, null);
			if (yaw == 0) bot(sv).teleportTo(x, -60, z);
			else bot(sv).teleportTo(z, -60, x); // doğudaki duvarın ardı
			bot(sv).setHealth(bot(sv).getMaxHealth() * 0.45F);
			if (minyonlu) {
				Minyon m = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
				m.snapTo(20.5, -60, 28.5, 0, 0);
				m.setNoAi(true);
			}
		});
		c.waitTicks(22); // minimap paketi (2 Hz)
		c.getInput().pressKey(o -> SampiyonlarClient.TUSLAR[3]);
		c.waitTicks(8);
		boolean kanal = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
		String ekran = c.computeOnClient(mc -> mc.gui.screen() == null ? "-" : mc.gui.screen().getClass().getSimpleName());
		s.runOnServer(sv -> Kanal.kes(oyuncu(sv)));
		return "kanal=" + kanal + " ekran=" + ekran;
	}

	private void noktaSec() {
		sec("fitil_cini", 3);
		c.getInput().pressKey(o -> SampiyonlarClient.TUSLAR[3]);
		c.waitTicks(8);
		c.getInput().pressKey(InputConstants.KEY_ESCAPE);
		c.waitTicks(4);
		int esc = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[3]);
		kontrol("Esc: bekleme harcanmaz", esc, esc == 0 && !ekranAcik());

		c.runOnClient(mc -> ClientPlayNetworking.send(new HaritaHedefPayload(HaritaHedefPayload.YETENEK, 3, true, 0, 4000, 4000, 0, 0)));
		c.waitTicks(5);
		int uzak = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[3]);
		kontrol("sahte paket: menzil disi nokta reddedilir, bekleme yok", uzak, uzak == 0);

		c.getInput().pressKey(o -> SampiyonlarClient.TUSLAR[3]);
		c.waitTicks(8);
		c.takeScreenshot(ekranOnEki + "nokta-sec");
		haritaTikla(60.5, 20.5); // x=30'daki duvarın ardı
		int atildi = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[3]);
		kontrol("duvarin ardindaki noktaya tik: ulti atildi, ekran kapandi", atildi, atildi > 0 && !ekranAcik());
		c.waitTicks(5);
	}

	private void kurtulus() {
		sec("tas_dev", -1);
		String id = "kurtulus_feneri";
		s.runOnServer(sv -> {
			Mac.istatistik(oyuncu(sv)).esyalar.set(0, id);
			com.kuzencraft.sampiyonlar.mac.Dukkan.kullan(oyuncu(sv), 0);
		});
		c.waitTicks(8);
		boolean hazir = s.computeOnServer(sv -> EsyaPasifleri.aktifBekleme(oyuncu(sv), id) == 0);
		kontrol("Kurtulus: harita acar, bekleme harcanmaz", id + " hazir=" + hazir, hazir && ekranAcik());
		haritaTikla(50.5, 20.5);
		boolean kullanildi = s.computeOnServer(sv -> EsyaPasifleri.aktifBekleme(oyuncu(sv), id) > 0);
		kontrol("Kurtulus: tiklanan noktaya atildi", kullanildi, kullanildi);
	}

	/** Gerçek ölüm (izleme kamerası), gerçek eşya tuşu, gerçek tık: Kurtuluş ölüyken haritadan atılır. */
	private void oluykenKurtulus() {
		sec("tas_dev", -1);
		String id = "kurtulus_feneri";
		s.runOnServer(sv -> {
			Mac.istatistik(oyuncu(sv)).esyalar.set(0, id);
			EsyaPasifleri.sifirla(); // canlıyken kullanılanın beklemesi
			oyuncu(sv).kill(oyuncu(sv).level());
		});
		int oldu = bekle(60, sv -> Mac.oluMu(oyuncu(sv)));
		c.waitTicks(15);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.getInput().pressKey(o -> SampiyonlarClient.ESYA_TUSLARI[0]);
		c.waitTicks(8);
		boolean acik = ekranAcik();
		c.takeScreenshot(ekranOnEki + "oluyken-kurtulus");
		if (acik) {
			double[] yer = s.computeOnServer(sv -> new double[] {oyuncu(sv).getX(), oyuncu(sv).getZ()});
			haritaTikla(yer[0] + 5, yer[1]);
		}
		int bekleme = s.computeOnServer(sv -> EsyaPasifleri.aktifBekleme(oyuncu(sv), id));
		kontrol("gercekten oluyken Kurtulus: harita acildi, tiklanan noktaya atildi", oldu + "/" + acik + "/" + bekleme,
				oldu >= 0 && acik && bekleme > 0);
	}

	private void ultiYolu() {
		sec("roketci", 3);
		c.getInput().holdKey(o -> SampiyonlarClient.TUSLAR[3]);
		c.waitTicks(6);
		int sari = sariPiksel(c.takeScreenshot(ekranOnEki + "ulti-yolu"));
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT); // nişanı iptal
		c.waitTicks(2);
		c.getInput().releaseKey(o -> SampiyonlarClient.TUSLAR[3]);
		c.waitTicks(4);
		kontrol("nisan alirken minimapte ulti yolu", sari, sari > 40);

		// Kot farkı ve kaya: ışın x=30'daki taş duvarı geçer, 5 blok yüksekteki hedefe değer
		for (String id : new String[] {"buz_okcusu", "kasif", "roketci", "sis_nisancisi"}) {
			sec(id, 3);
			int kukla = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(50.5, -55, 20.5), 90, Takimlar.KIRMIZI, false).getId());
			s.runOnServer(sv -> {
				if (sv.overworld().getEntity(kukla) instanceof Kukla k) k.setNoGravity(true);
			});
			c.waitTicks(2);
			s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(3, 0, 0)));
			float kayip = 0;
			for (int t = 0; t < 120 && kayip <= 0; t++) {
				c.waitTick();
				kayip = kayip(kukla);
			}
			kontrol(id + " R: duvar ve 5 blok kot farkini asar", kayip, kayip > 1);
			temizle();
		}
	}

	private void botIsinlanir() {
		sec("tas_dev", -1);
		String rol = s.computeOnServer(sv -> {
			Bot b = bot(sv);
			Minyonlar.sifirla();
			for (String k : new String[] {"ust", "orta", "alt"}) {
				Minyon m = Minyonlar.dogur(sv, "mavi", k, Minyon.Tur.YAKIN, 600);
				m.snapTo(60.5, -60, 60.5, 0, 0);
				m.setNoAi(true);
			}
			Mac.oyunSuresiAyarla(11 * 60 * 20);
			b.setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "isinlanma,sicrama");
			b.setHealth(b.getMaxHealth());
			b.teleportTo(0.5, -60, 0.5);
			return b.zeka().rol();
		});
		c.waitTicks(3);
		s.runOnServer(sv -> SihirdarBuyuleri.beklemeSifirla(bot(sv)));
		c.waitTicks(45); // Serbest'in ilk 2 sn beklemesi
		s.runOnServer(sv -> {
			SihirdarBuyuleri.beklemeSifirla(bot(sv));
			bot(sv).teleportTo(0.5, -60, 0.5);
			bot(sv).zeka().elle = false;
		});
		int basladi = bekle(100, sv -> SihirdarBuyuleri.isinlaniyor(bot(sv)));
		kontrol("bot (" + rol + ") usten koridora Isinlanma baslatti", basladi, basladi >= 0);
		int bitti = bekle(200, sv -> !SihirdarBuyuleri.isinlaniyor(bot(sv)));
		double d = s.computeOnServer(sv -> Math.hypot(bot(sv).getX() - 60.5, bot(sv).getZ() - 60.5));
		kontrol("bot dost minyonun yanina vardi", d, bitti >= 0 && d < 10);
	}

	/** Minimap karesindeki nişan yolu rengi (0xFFE070). */
	private int sariPiksel(Path png) {
		int[] y = c.computeOnClient(mc -> MinimapHud.yer(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
		int k = c.computeOnClient(mc -> (int) mc.getWindow().getGuiScale());
		try {
			BufferedImage g = ImageIO.read(png.toFile());
			int n = 0;
			for (int px = y[0] * k; px < (y[0] + y[2]) * k; px++) {
				for (int py = y[1] * k; py < (y[1] + y[2]) * k; py++) if ((g.getRGB(px, py) & 0xFFFFFF) == 0xFFE070) n++;
			}
			return n;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private boolean ekranAcik() {
		return c.computeOnClient(mc -> mc.gui.screen() != null);
	}

	/** Şampiyonu seçer, süren kanalı ve ekranı kapatır, oyuncuyu duvara (doğu) baktırır. */
	private void sec(String id, int slot) {
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> {
			AbilityManager.sampiyonSec(oyuncu(sv), ChampionRegistry.get(id));
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			var st = AbilityManager.durum(oyuncu(sv)).statlar;
			if (slot >= 0) st.derece[slot] = 1;
			st.mana = st.maxMana();
			if (SihirdarBuyuleri.isinlaniyor(oyuncu(sv))) com.kuzencraft.sampiyonlar.champion.KitleKontrol.sersemlet(oyuncu(sv), 3); // önceki kanalı kes
		});
		s.runCommand("tp " + ad + " 20.5 -60 20.5 -90 0"); // @p botu seçebilir
		c.waitTicks(25);
	}
}
