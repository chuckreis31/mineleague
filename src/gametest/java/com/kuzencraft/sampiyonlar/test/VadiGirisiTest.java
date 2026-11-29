package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.KomutDili;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.VadiGunduzu;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Lobi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiGirisi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiKapilari;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Vadi normal dünyaya kuruluyken alan kuralları (Ar-Ge 13 §4, Aşama D: {@code mac/yerlesim/VadiGirisi}, istemcide
 * {@code client/VadiGunduzu}). Alan, test kancasıyla ana dünyada bir kutu (x 30…90, z −30…30); üsler (eski "ana dünya"
 * kurulumu) kutunun içinde. Ölçülenler: maç yokken alana giren oyuncuya bir kez giriş isteği (op: tıklanır "Maç başlat",
 * değilse istek), bekleme süresinde yeni mesaj yok; lobi açıkken tıklanır "Maça katıl" sohbete gelir, tıklanan komut takıma
 * katar; maç sürerken yabancı girdiği kenarın (batı, kuzey) dışına, doğrudan içeri ışınlanan en yakın kenarın dışına zemine
 * itilir, maç başına bir kez tıklanır "Maçı izle"; bot ve kadrodaki oyuncu itilmez. Giriş kapısı ({@code VadiKapilari}):
 * kaydedilen bariyerler maç yokken açılır, maçta dolar, maç bitince yine açılır. İstemci: gece + yağmurda alan dışında gece ve
 * yağmur; maç yokken alanda da (gerçek saat); maçta alanda gündüz ve kuru (ekran görüntüleri {@code vadigirisi-disari-gece},
 * {@code vadigirisi-icerde-gunduz}), sunucunun saati değişmez; alandan çıkınca yine gece.
 */
@Katman(Katman.HIZLI)
public class VadiGirisiTest extends TestTabani {
	static boolean alanda(Level l, Vec3 v) {
		return l.dimension() == Level.OVERWORLD && v.x >= 30 && v.x < 90 && v.z >= -30 && v.z < 30;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("difficulty peaceful");
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(40.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(80.5, -60, 0.5, 90);
				VadiNoktalari.kaydet(sv, n);
				VadiGirisi.testAlani = VadiGirisiTest::alanda;
			});
			c.runOnClient(mc -> VadiGunduzu.testAlani = VadiGirisiTest::alanda);
			String ad = gercekAd(s);
			git(ad, 0.5, 0.5);
			c.waitTicks(3);

			// --- Giriş kapısı: kaydedilen bariyerler maç yokken açık ---
			s.runCommand("fill 28 -60 10 28 -58 11 minecraft:barrier");
			s.runCommand("vadi kapi ekle 28 -60 10 28 -58 11");
			int kapiHucre = s.computeOnServer(sv -> VadiKapilari.kapilar(sv).stream().mapToInt(k -> k.hucreler().size()).sum());
			int acildi = bekle(30, sv -> kapi(sv).equals("hava"));
			kontrol("kapi kaydedildi (6 bariyer), mac yokken acildi", kapiHucre + " " + acildi, kapiHucre == 6 && acildi >= 0);

			// --- Maç yok, lobi yok: bir kez giriş isteği ---
			int m0 = mesajlar();
			git(ad, 32.5, 0.5);
			bekle(10, sv -> VadiGirisi.mesajSayisi > m0);
			boolean op = s.computeOnServer(sv -> Lobi.yetkili(oyuncu(sv)));
			VadiGirisi.Tur tur = s.computeOnServer(sv -> VadiGirisi.sonMesaj);
			VadiGirisi.Tur beklenenTur = op ? VadiGirisi.Tur.BASLAT : VadiGirisi.Tur.BASLAT_ISTEGI;
			kontrol("mac yokken alana girene giris istegi (" + (op ? "op: Mac baslat" : "op degil: istek") + ")", mesajlar() - m0 + " " + tur,
					mesajlar() == m0 + 1 && tur == beklenenTur);
			if (op) {
				String baslat = komut("vadi baslat");
				List<String> k = sohbette(baslat);
				kontrol("op'a tiklanir " + baslat, k, k.contains(baslat));
			}
			git(ad, 0.5, 0.5);
			c.waitTicks(3);
			git(ad, 32.5, 0.5);
			c.waitTicks(5);
			kontrol("bekleme suresinde yeniden girene mesaj yok (spam yok)", mesajlar() - m0, mesajlar() == m0 + 1);

			// --- Lobi açık: tıklanır "Maça katıl" ---
			git(ad, 0.5, 0.5);
			c.waitTicks(3);
			s.runOnServer(sv -> VadiGirisi.beklemeyiUnut());
			s.runCommand("vadi baslat");
			bekle(20, sv -> Lobi.acik());
			c.waitTicks(10);
			c.runOnClient(mc -> {
				mc.gui.setScreen(null);
				mc.gui.hud.getChat().clearMessages(false);
			});
			int m1 = mesajlar();
			git(ad, 32.5, 0.5);
			bekle(10, sv -> VadiGirisi.mesajSayisi > m1);
			String katil = komut("vadi katil");
			List<String> k = sohbette(katil);
			tur = s.computeOnServer(sv -> VadiGirisi.sonMesaj);
			kontrol("lobi acikken sohbete tiklanir 'Maca katil' (" + katil + ")", tur + " " + k, tur == VadiGirisi.Tur.KATIL && k.contains(katil));
			c.takeScreenshot(ekranOnEki + "katil");
			c.runOnClient(mc -> mc.player.connection.sendCommand(katil.substring(1))); // sohbet satırının komutu
			bekle(20, sv -> Mac.takimdaMi(oyuncu(sv)));
			String takim = s.computeOnServer(sv -> String.valueOf(Takimlar.takimi(oyuncu(sv))));
			kontrol("tiklanan komut takima katar", takim, takim.equals(Takimlar.MAVI) || takim.equals(Takimlar.KIRMIZI));

			// --- Maç sürerken yabancı ---
			s.runCommand("execute as " + ad + " run vadi ayril");
			git(ad, 0.5, 0.5);
			s.runCommand("vadi bot ekle mavi tas_dev kolay");
			s.runCommand("vadi bot ekle kirmizi tas_dev kolay");
			c.waitTicks(5);
			s.runCommand("vadi baslat hemen");
			bekle(20, sv -> Mac.asama() != Mac.Asama.BEKLEME);
			int kapandi = bekle(30, sv -> kapi(sv).equals("bariyer"));
			kontrol("macta kapi bariyerle doldu", kapandi, kapandi >= 0);
			c.runOnClient(mc -> {
				mc.gui.setScreen(null);
				mc.gui.hud.getChat().clearMessages(false);
			});
			int m2 = mesajlar(), i0 = s.computeOnServer(sv -> VadiGirisi.itmeSayisi);
			git(ad, 20.5, 0.5);
			c.waitTicks(3);
			git(ad, 32.5, 0.5);
			bekle(10, sv -> VadiGirisi.itmeSayisi > i0);
			Vec3 v = konum();
			kontrol("mac surerken yabanci bati kenarindan girer, batiya itilir (zeminde)", v,
					!alanda(v) && v.x < 30 && v.x > 22 && Math.abs(v.z - 0.5) < 1.5 && Math.abs(v.y + 60) < 0.01);
			String izle = komut("vadi izle");
			k = sohbette(izle);
			tur = s.computeOnServer(sv -> VadiGirisi.sonMesaj);
			kontrol("bir kez 'mac suruyor, izle' (tiklanir " + izle + ")", mesajlar() - m2 + " " + tur + " " + k,
					mesajlar() == m2 + 1 && tur == VadiGirisi.Tur.IZLE && k.contains(izle));
			c.takeScreenshot(ekranOnEki + "itildi");

			int i1 = s.computeOnServer(sv -> VadiGirisi.itmeSayisi);
			git(ad, 60.5, -40.5);
			c.waitTicks(3);
			git(ad, 60.5, -28.5);
			bekle(10, sv -> VadiGirisi.itmeSayisi > i1);
			v = konum();
			kontrol("kuzeyden giren kuzeye itilir", v, !alanda(v) && v.z < -30 && v.z > -38 && Math.abs(v.x - 60.5) < 1.5);
			kontrol("izle onerisi mac basina bir kez", mesajlar() - m2, mesajlar() == m2 + 1);

			int i2 = s.computeOnServer(sv -> VadiGirisi.itmeSayisi);
			git(ad, -60.5, 0.5);
			c.waitTicks(3);
			git(ad, 60.5, -20.5); // kenar bilinmiyor (uzaktan ışınlandı): en yakın kenar kuzey (9.5 blok)
			bekle(10, sv -> VadiGirisi.itmeSayisi > i2);
			v = konum();
			kontrol("dogrudan iceri isinlanan en yakin kenarin disina itilir", v, !alanda(v) && v.z < -30 && v.z > -38);

			c.waitTicks(10);
			String botlar = s.computeOnServer(sv -> {
				StringBuilder b = new StringBuilder();
				for (Bot bot : Botlar.hepsi()) b.append(alanda(bot.level(), bot.position()) ? "icerde " : "DISARIDA ");
				return b.toString().trim();
			});
			kontrol("bot itilmez (alandaki botlar alanda kalir)", botlar, !botlar.isEmpty() && !botlar.contains("DISARIDA"));

			s.runOnServer(sv -> kadroya(oyuncu(sv), Takimlar.MAVI));
			int i3 = s.computeOnServer(sv -> VadiGirisi.itmeSayisi);
			git(ad, 35.5, 5.5);
			c.waitTicks(10);
			v = konum();
			int i4 = s.computeOnServer(sv -> VadiGirisi.itmeSayisi);
			kontrol("kadrodaki oyuncu itilmez", v + " itme=" + (i4 - i3), alanda(v) && i4 == i3);
			s.runOnServer(Mac::iptal);
			s.runCommand("vadi bot temizle");
			int yeniden = bekle(30, sv -> kapi(sv).equals("hava"));
			kontrol("mac bitince kapi yine acik", yeniden, yeniden >= 0);
			c.waitTicks(5);

			// --- İstemci: maç yokken alanda gerçek saat; maçta gündüz, yağmursuz ---
			s.runCommand("time set midnight");
			s.runCommand("weather rain");
			git(ad, 10.5, 0.5);
			s.runCommand("tp " + ad + " 10.5 -60 0.5 -90 -25");
			c.waitTicks(130); // istemcide yağmur düzeyi yavaş yükselir
			c.runOnClient(mc -> {
				mc.gui.setScreen(null);
				mc.gui.hud.getChat().clearMessages(false);
			});
			String disari = c.computeOnClient(VadiGirisiTest::gorunum);
			kontrol("alan disinda gece ve yagmur", disari, disari.startsWith("etkin=false") && yagmur(disari) > 0.5 && isik(disari) < 8);
			c.takeScreenshot(ekranOnEki + "disari-gece");

			s.runCommand("tp " + ad + " 45.5 -60 0.5 -90 -25");
			c.waitTicks(5);
			String macYok = c.computeOnClient(VadiGirisiTest::gorunum);
			kontrol("mac yokken alanda da gece ve yagmur (gercek saat)", macYok,
					macYok.startsWith("etkin=false") && yagmur(macYok) > 0.5 && isik(macYok) < 8);

			s.runCommand("execute as " + ad + " run vadi katil mavi");
			s.runCommand("vadi bot ekle kirmizi tas_dev kolay");
			c.waitTicks(5);
			s.runCommand("vadi baslat hemen");
			bekle(20, sv -> Mac.asama() != Mac.Asama.BEKLEME);
			for (int i = 0; i < 400 && s.computeOnServer(sv -> Mac.asama()) != Mac.Asama.OYUN; i += 5) {
				s.runOnServer(sv -> Mac.secimSayaci(2));
				c.waitTicks(5);
			}
			int macta = -1;
			for (int i = 0; i <= 100 && macta < 0; i++) {
				if (c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.Gorus.macta())) macta = i;
				else c.waitTick();
			}
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runCommand("tp " + ad + " 45.5 -60 0.5 -90 -25");
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			String icerde = c.computeOnClient(VadiGirisiTest::gorunum);
			kontrol("istemci macta", macta, macta >= 0);
			long saat = s.computeOnServer(sv -> sv.overworld().getOverworldClockTime() % 24000);
			boolean sunucuYagmur = s.computeOnServer(sv -> sv.overworld().isRaining());
			kontrol("macta alanda ekranda gunduz ve kuru", icerde, icerde.startsWith("etkin=true") && yagmur(icerde) == 0 && isik(icerde) >= 14);
			kontrol("dunya saati ve havasi degismez (sunucu)", saat + " yagmur=" + sunucuYagmur, saat == 18000 && sunucuYagmur);
			c.takeScreenshot(ekranOnEki + "icerde-gunduz");

			s.runCommand("tp " + ad + " 10.5 -60 0.5 -90 -25");
			c.waitTicks(5);
			String geri = c.computeOnClient(VadiGirisiTest::gorunum);
			kontrol("alandan cikinca yine gece ve yagmur", geri, geri.startsWith("etkin=false") && yagmur(geri) > 0.5 && isik(geri) < 8);
			s.runOnServer(Mac::iptal);
			s.runCommand("vadi bot temizle");
			s.runCommand("weather clear");
		}
		bitir("VadiGirisi");
	}

	private void git(String ad, double x, double z) {
		s.runCommand("tp " + ad + " " + x + " -60 " + z);
	}

	/** Kapı hücresi (28, -59, 10): "hava", "bariyer" ya da blok adı. */
	private static String kapi(net.minecraft.server.MinecraftServer sv) {
		var b = sv.overworld().getBlockState(new net.minecraft.core.BlockPos(28, -59, 10));
		return b.isAir() ? "hava" : b.is(net.minecraft.world.level.block.Blocks.BARRIER) ? "bariyer" : b.toString();
	}

	private int mesajlar() {
		return s.computeOnServer(sv -> VadiGirisi.mesajSayisi);
	}

	private Vec3 konum() {
		return s.computeOnServer(sv -> oyuncu(sv).position());
	}

	private boolean alanda(Vec3 v) {
		return alanda(s.computeOnServer(sv -> (Level) oyuncu(sv).level()), v);
	}

	/** Oyuncunun dilinde tıklanır komut ({@code /vadi katil} ya da {@code /rift join}). */
	private String komut(String yol) {
		return s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			return "/" + KomutDili.yol(KomutDili.dil(p), yol);
		});
	}

	private static String gorunum(Minecraft mc) {
		float isik = mc.level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL);
		return "etkin=" + VadiGunduzu.etkin() + " yagmur=" + mc.level.getRainLevel(1F) + " isik=" + isik;
	}

	private static float yagmur(String g) {
		return Float.parseFloat(g.replaceAll(".*yagmur=([0-9.E-]+).*", "$1"));
	}

	private static float isik(String g) {
		return Float.parseFloat(g.replaceAll(".*isik=([0-9.E-]+).*", "$1"));
	}

	/**
	 * Sohbetteki tıklanır komutlar, {@code komut} gelene dek (en çok 20 tick). Sunucu mesajı saydı diye istemci onu almış
	 * olmayabilir: paket yükte bir iki tick gecikir (F36: "KATIL []" diye kararsız düşüyordu).
	 */
	private List<String> sohbette(String komut) {
		List<String> k = c.computeOnClient(VadiGirisiTest::sohbetKomutlari);
		for (int t = 0; t < 20 && !k.contains(komut); t++) {
			c.waitTick();
			k = c.computeOnClient(VadiGirisiTest::sohbetKomutlari);
		}
		return k;
	}

	/** Sohbetteki tıklanır komutlar (RunCommand). */
	@SuppressWarnings("unchecked")
	private static List<String> sohbetKomutlari(Minecraft mc) {
		List<String> l = new ArrayList<>();
		try {
			var f = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
			f.setAccessible(true);
			for (Object m : (List<Object>) f.get(mc.gui.hud.getChat())) {
				Component icerik = ((net.minecraft.client.multiplayer.chat.GuiMessage) m).content();
				icerik.visit((st, metin) -> {
					if (st.getClickEvent() instanceof ClickEvent.RunCommand r && !l.contains(r.command())) l.add(r.command());
					return java.util.Optional.empty();
				}, Style.EMPTY);
			}
		} catch (ReflectiveOperationException e) {
			l.add("yansima hatasi: " + e);
		}
		return l;
	}
}
