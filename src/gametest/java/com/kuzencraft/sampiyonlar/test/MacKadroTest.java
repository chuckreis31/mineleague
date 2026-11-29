package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.MacHud;
import com.kuzencraft.sampiyonlar.client.MinimapHud;
import com.kuzencraft.sampiyonlar.client.TabEkrani;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.GeriCagir;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Pingler;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Maç kadrosu bütünlüğü (Ar-Ge 9 M1, U5, M5, B9): maç {@code /vadi baslat} anındaki kadroyla kilitlenir. Takımı olan ama
 * kadroda olmayan oyuncu (önceki maçtan takımı kalmış ya da sonradan takıma eklenmiş; testte gerçek oyuncu, kadro iki bot)
 * seçimde kadroya girmez, maçta geri çağıramaz, Nexus'a ve kuleye vuramaz, takımının pingini/minimapini almaz, düşme hasarı
 * muafiyetinden yararlanmaz; Tab'da iki takımın altınını/ultisini görmez; başka dünyaya geçince maç HUD'u boşalır.
 * Ayrıca: {@code /vadi katil} 6. oyuncuyu reddeder, sahipsiz botlu maç ölçütü kadrodaki insanlara bakar.
 */
public class MacKadroTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				n.yapilar = new ArrayList<>(List.of(new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", 55.5, 0.5)));
				VadiNoktalari.kaydet(sv, n);
			});

			// Botlar da oyuncu: @p / @a onları da seçer, komutlar gerçek oyuncunun adıyla çalışır
			String adim = s.computeOnServer(sv -> oyuncu(sv).getScoreboardName());

			// --- /vadi katil: takım başına 5 (botlar dahil) ---
			s.runCommand("vadi bot doldur kolay");
			c.waitTicks(3);
			s.runCommand("execute as " + adim + " run vadi katil mavi");
			s.runCommand("execute as " + adim + " run vadi katil");
			c.waitTicks(2);
			String takimi = s.computeOnServer(sv -> String.valueOf(Takimlar.takimi(oyuncu(sv))));
			kontrol("katil: iki takim da 5 kisiyken 6. oyuncu reddedilir (takimi yok)", takimi, takimi.equals("null"));
			// Sınırı aşan eski takım (çevrimdışıyken dolmuş takıma sonradan giren): maç başlamaz
			String kalabalik = s.computeOnServer(sv -> {
				Takimlar.katil(oyuncu(sv), Takimlar.MAVI);
				String h = Mac.baslat(sv);
				Takimlar.katil(oyuncu(sv), null);
				return h + " / " + Mac.asama();
			});
			kontrol("baslat: 6 kisilik takimla mac baslamaz", kalabalik, kalabalik.contains("takim_kalabalik") && kalabalik.endsWith("BEKLEME"));
			s.runCommand("vadi bot temizle");
			c.waitTicks(3);

			// --- Seçim: kadro iki bot; oyuncu seçim sırasında takıma giriyor (eski takımıyla sonradan gelen oyuncu) ---
			s.runCommand("vadi bot ekle mavi kasif kolay");
			s.runCommand("vadi bot ekle kirmizi tas_dev kolay");
			s.runCommand("tp " + adim + " 10.5 -60 30.5 0 0");
			c.waitTicks(5);
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("baslat: botlarla secim", hata, hata == null && Mac.asama() == Mac.Asama.SECIM);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			for (int t = 0; t < 400 && Mac.asama() != Mac.Asama.OYUN; t += 5) {
				s.runOnServer(sv -> Mac.secimSayaci(2));
				c.waitTicks(5);
			}
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(10);
			String kadro = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return Mac.asama() + " takim=" + Mac.takimdaMi(p) + " kayit=" + (Mac.istatistik(p) != null) + " katilimci=" + Mac.katilimciMi(p)
						+ " macta=" + Mac.mactaMi(p) + " mod=" + p.gameMode() + " yer=" + (p.position().distanceTo(new net.minecraft.world.phys.Vec3(10.5, -60, 30.5)) < 2)
						+ " kadro=" + Mac.katilimcilar(sv).size();
			});
			kontrol("secimde sonradan gelen eski takimli oyuncu kadroya girmez (isinlanmaz, modu degismez)", kadro,
					kadro.equals("OYUN takim=true kayit=false katilimci=false macta=false mod=" + GameType.SURVIVAL + " yer=true kadro=2"));

			// --- Maç: kadro dışı (takımlı) oyuncu oyuna karışamaz; kadrodaki bot aynı işleri yapabilir (karşılaştırma) ---
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif")); // kadro dışı: kum havuzu şampiyonu (seviye 18)
			c.waitTicks(5);
			String kapilar = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Bot mavi = bot(Takimlar.MAVI);
				GeriCagir.baslat(p);
				boolean geri = GeriCagir.kanalda(p);
				boolean nexusBen = Mac.nexusaVurabilir(p, Mac.nexus(Takimlar.KIRMIZI)), nexusBot = Mac.nexusaVurabilir(mavi, Mac.nexus(Takimlar.KIRMIZI));
				Kule k = kule();
				float once = k.getHealth();
				Hasar.ver(p, k, 200, Hasar.Tur.FIZIKSEL, true);
				float ben = once - k.getHealth();
				Hasar.ver(mavi, k, 200, Hasar.Tur.FIZIKSEL, true);
				float botHasari = once - ben - k.getHealth();
				String ping = Pingler.gonder(p, Pingler.GENEL, p.position(), -1);
				var alicilar = Pingler.alicilar(sv, Takimlar.MAVI);
				return "geri=" + geri + " nexus=" + nexusBen + "/" + nexusBot + " kule=" + (ben > 0) + "/" + (botHasari > 0)
						+ " ping=" + (ping != null) + " alici=" + alicilar.contains(p) + "/" + alicilar.contains(mavi)
						+ " sisTakimi=" + Mac.katilimciTakimi(p) + "/" + Mac.katilimciTakimi(mavi);
			});
			kontrol("kadro disi oyuncu: geri cagirma, nexus, kule, ping, takim gorusu yok (kadrodaki bot icin var)", kapilar,
					kapilar.equals("geri=false nexus=false/true kule=false/true ping=true alici=false/true sisTakimi=null/mavi"));
			float dusme = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setHealth(p.getMaxHealth());
				float once = p.getHealth();
				p.hurtServer(p.level(), p.level().damageSources().fall(), 4);
				float kayip = once - p.getHealth();
				p.setHealth(p.getMaxHealth());
				return kayip;
			});
			kontrol("kadro disi oyuncu macin dusme hasari muafiyetinden yararlanmaz", dusme, dusme > 0);
			c.waitTicks(25);
			// L2: maçın dünyasındaki kadro dışı oyuncu izleyicidir: minimap ortak sisle gelir (takımının değil), kimsenin ultisi yok
			String minimap = c.computeOnClient(mc -> MinimapHud.durum().birimler().size() + " ulti=" + MinimapHud.durum().birimler().stream()
					.allMatch(b -> b.tur() != com.kuzencraft.sampiyonlar.network.MinimapPayload.SAMPIYON || b.ulti() < 0));
			kontrol("kadro disi oyuncu (izleyici) ortak gorusle minimap alir, ulti bilgisi yok", minimap, !minimap.startsWith("0 ") && minimap.endsWith("ulti=true"));

			// --- M5: Tab'da kadro dışı alıcıya altın ve ulti gizli (tam görüşlü izleyici hariç) ---
			String tab = s.computeOnServer(sv -> {
				for (Mac.Istatistik i : List.of(Mac.istatistik(bot(Takimlar.MAVI)), Mac.istatistik(bot(Takimlar.KIRMIZI)))) i.altin = 777;
				var satirlar = Mac.tabloSatirlari(sv, oyuncu(sv));
				return satirlar.size() + " altin=" + satirlar.stream().allMatch(r -> r.altin() == -1) + " ulti=" + satirlar.stream().allMatch(r -> r.ultiSn() == -1)
						+ " serbest=" + Sis.serbestGorur(oyuncu(sv));
			});
			kontrol("tab: kadro disi (hayatta kalma) aliciya iki takimin altini ve ultisi gizli", tab, tab.equals("2 altin=true ulti=true serbest=false"));

			// --- U5: maçın dünyasındaki izleyici HUD'u alır; başka dünyaya geçince "maç yok" bir kez gider ---
			int vadide = c.computeOnClient(mc -> MacHud.durum.asama() * 10 + (MacHud.durum.takim() == -1 ? 1 : 0));
			kontrol("macin dunyasindaki izleyiciye mac HUD'u gider (asama OYUN, takim yok)", vadide, vadide == 21);
			s.runCommand("gamemode spectator " + adim);
			c.waitTicks(3);
			String tabSerbest = s.computeOnServer(sv -> {
				var satirlar = Mac.tabloSatirlari(sv, oyuncu(sv));
				return Sis.serbestGorur(oyuncu(sv)) + "/" + satirlar.stream().allMatch(r -> r.altin() >= 0); // pasif altın işler: >= 0
			});
			kontrol("tab: altin yalniz tam goruslu izleyiciye acik (serbestGorur ile ayni)", tabSerbest, tabSerbest.equals("true/true") || tabSerbest.equals("false/false"));
			s.runCommand("execute in minecraft:the_nether run tp " + adim + " 0.5 200 0.5");
			int bos = bekleIstemci(200, () -> MacHud.durum.asama() == 0 && TabEkrani.tablo.satirlar().isEmpty());
			boolean macSuruyor = s.computeOnServer(sv -> Mac.asama() == Mac.Asama.OYUN && !Mac.macIlgilisi(oyuncu(sv)));
			kontrol("baska dunyadaki mac disi oyuncuda mac HUD'u ve Tab bosalir (mac suruyor)", bos, bos >= 0 && macSuruyor);
			c.waitTicks(30);
			int halaBos = c.computeOnClient(mc -> MacHud.durum.asama());
			kontrol("baska dunyadayken mac paketi gelmez", halaBos, halaBos == 0);
			s.runCommand("execute in minecraft:overworld run tp " + adim + " 10.5 -60 30.5");
			int geldi = bekleIstemci(200, () -> MacHud.durum.asama() == 2);
			kontrol("macin dunyasina donunce HUD yeniden gelir", geldi, geldi >= 0);
			s.runCommand("gamemode survival " + adim);

			// --- B9: sahipsiz botlu maç. Kadrosunda insan olmayan maç izleyici varken sürer; kadrodaki insan çevrimdışıysa
			//     (maç dışı biri sunucuda dursa da) iptal edilir ---
			Botlar.bosMacTickTest = 30;
			c.waitTicks(60);
			String botMaci = s.computeOnServer(sv -> Mac.asama() + "/" + Botlar.macSahipsiz(sv));
			kontrol("bot maci (kadroda insan yok) izleyici varken surer", botMaci, botMaci.equals("OYUN/false"));
			java.util.UUID giden = java.util.UUID.nameUUIDFromBytes("GidenInsan".getBytes());
			boolean sahipsiz = s.computeOnServer(sv -> {
				Mac.testSatiri(giden, Takimlar.MAVI, "GidenInsan", "");
				return Botlar.macSahipsiz(sv);
			});
			int iptal = bekle(120, sv -> Mac.asama() == Mac.Asama.BEKLEME);
			kontrol("kadrodaki insan cevrimdisi, mac disi oyuncu sunucuda: mac sahipsiz ve iptal edilir", iptal, sahipsiz && iptal >= 0 && iptal <= 60);
			Botlar.bosMacTickTest = 0;
			// Kadrodaki insan çevrimiçiyse sahipsiz değil
			c.waitTicks(5);
			s.runCommand("execute as " + adim + " run vadi katil mavi");
			String kadrolu = s.computeOnServer(sv -> Mac.baslat(sv) + "/" + Mac.katilimciMi(oyuncu(sv)) + "/" + Botlar.macSahipsiz(sv));
			kontrol("kadrodaki insan cevrimici: sahipsiz degil", kadrolu, kadrolu.equals("null/true/false"));
			c.waitTicks(3);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			s.runCommand("vadi bot temizle");
		}
		bitir("Maç kadrosu");
	}

	/** İstemci koşulu doğru olana dek bekler. @return beklenen tick ya da -1 */
	private int bekleIstemci(int sinir, java.util.function.BooleanSupplier kosul) {
		for (int t = 0; t <= sinir; t++) {
			if (c.computeOnClient(mc -> kosul.getAsBoolean())) return t;
			c.waitTick();
		}
		return -1;
	}

	private static Bot bot(String takim) {
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) return b;
		throw new IllegalStateException(takim + " botu yok");
	}

	private static Kule kule() {
		for (VadiYapisi y : Yapilar.hepsi()) if (y instanceof Kule k && y.isAlive()) return k;
		throw new IllegalStateException("kule yok");
	}
}
