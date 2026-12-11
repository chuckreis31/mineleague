package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.LobiEkrani;
import com.kuzencraft.sampiyonlar.client.SecimEkrani;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Lobi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Roller;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;

/**
 * Şampiyon seçimi sırası ve rol (21 Kasım geri bildirimi G5): lobide rol çubuğu (gerçek tıklama; botlar boşalan role geçer,
 * satırlarda roller), seçim ekranındaki rol düğmeleri yalnız filtre (Hepsi / rol; oyuncunun rolü değişmez); sıralı seçimde
 * (Ar-Ge 23 A12) ilk sıradaki insan kilitlemeden kimse seçmez, tur süresi dolunca insana ön seçimi kilitlenir ve botlar kendi
 * turlarında seçer; insan erken kilitlerse botlar sırayla ve hemen seçer.
 */
@Katman(Katman.HIZLI)
public class SecimSirasiTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				VadiNoktalari.kaydet(sv, n);
			});

			// --- Lobi: katılan rolsüz oyuncuya boş rol; rol çubuğundan Üst (gerçek tıklama) ---
			s.runCommand("vadi baslat");
			bekleIstemci(40, () -> c.computeOnClient(mc -> mc.gui.screen() instanceof LobiEkrani));
			tikla("bos:mavi");
			bekle(20, sv -> Takimlar.MAVI.equals(Takimlar.takimi(oyuncu(sv))));
			String ilk = s.computeOnServer(sv -> Roller.rol(oyuncu(sv)));
			kontrol("takima katilan rolsuz oyuncuya bos rol verilir", ilk, Roller.bul(ilk) != null);
			s.runCommand("vadi bot doldur");
			c.waitTicks(10);
			boolean tik = tikla("rol:ust");
			bekle(20, sv -> "ust".equals(Roller.rol(oyuncu(sv))));
			c.waitTicks(25); // botlar rolleri her saniye de dağıtır
			String roller = s.computeOnServer(sv -> Roller.rol(oyuncu(sv)) + " | " + takimRolleri(sv, Takimlar.MAVI));
			kontrol("lobide rol cubugu: Ust secildi, mavi botlar Ust'u bosaltti", roller, tik && roller.equals("ust | alt,destek,orman,orta"));
			String satirRolu = c.computeOnClient(mc -> {
				String ben = mc.player.getScoreboardName();
				for (var st : LobiEkrani.durum.satirlar()) if (st.ad().equals(ben)) return st.rol();
				return "?";
			});
			kontrol("lobi satirinda rol gorunur (paket)", satirRolu, satirRolu.equals("ust"));
			c.waitTicks(3);
			c.takeScreenshot(ekranOnEki + "lobi-rol");
			// Rolü botta olan bir rol de seçilebilir (bot yer açar); geri Üst
			tikla("rol:orman");
			bekle(20, sv -> "orman".equals(Roller.rol(oyuncu(sv))));
			boolean carpma = s.computeOnServer(sv -> String.join(",", com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.secili(oyuncu(sv))).contains("carpma"));
			kontrol("lobide Orman -> Carpma (Roller kurali)", carpma, carpma);
			tikla("rol:ust");
			bekle(20, sv -> "ust".equals(Roller.rol(oyuncu(sv))));
			c.waitTicks(25);

			// --- Maç: yasak hızlı geçer; seçim ekranı ---
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("mac basladi", hata, hata == null);
			// --- Boş yasak: yasak ekranında "Yasak yok" düğmesi (gerçek tıklama) kimseyi yasaklamadan kilitler ---
			bekleIstemci(40, () -> c.computeOnClient(mc -> mc.gui.screen() instanceof SecimEkrani && SecimEkrani.yasakModu()));
			c.waitTicks(5); // ekran ilk çizimde düğmeleri günceller
			int[] yy = c.computeOnClient(SecimEkrani::yasakYokDugmesi);
			c.takeScreenshot(ekranOnEki + "yasak-yok-dugmesi");
			if (yy[0] >= 0) {
				c.getInput().setCursorPos(yy[0], yy[1]);
				c.waitTicks(2);
				c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
				c.waitTicks(5);
			}
			String bos = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).yasakKilitli + " [" + Mac.istatistik(oyuncu(sv)).yasak + "]");
			kontrol("Yasak yok dugmesi: yasak kilitli, bos yasak", bos + " dugme=" + yy[0] + "," + yy[2], yy[0] >= 0 && yy[2] == 1 && bos.equals("true []"));
			bekle(20 * 8, sv -> Mac.istatistik(oyuncu(sv)) != null && !Mac.yasakAsamasinda());
			String yasaklar = s.computeOnServer(sv -> Mac.asama() + " " + Mac.yasaklilar().size() + " " + (Mac.yasakAsamasinda() ? "yasakta" : "yasaksiz"));
			kontrol("bos yasakla secime gecildi, kimse yasaklanmadi", yasaklar, yasaklar.startsWith("SECIM 0"));
			yasakBitir();
			bekleIstemci(40, () -> c.computeOnClient(mc -> mc.gui.screen() instanceof SecimEkrani));

			// --- Rol filtresi: yalnız gösterim, rol değişmez ---
			int toplam = ChampionRegistry.all().size();
			boolean f1 = dugme("orman");
			List<String> orman = c.computeOnClient(SecimEkrani::gosterilenler);
			boolean hepsiOrman = !orman.isEmpty();
			for (String id : orman) hepsiOrman &= ChampionRegistry.get(id).roller().contains("orman");
			kontrol("rol filtresi Orman: yalniz ormanda oynananlar", orman.size() + "/" + toplam, f1 && hepsiOrman && orman.size() < toplam);
			c.takeScreenshot(ekranOnEki + "secim-filtre-orman");
			String rolSonra = s.computeOnServer(sv -> Roller.rol(oyuncu(sv)));
			kontrol("filtre oyuncunun rolunu degistirmez", rolSonra, rolSonra.equals("ust"));
			dugme("");
			int hepsi = c.computeOnClient(SecimEkrani::gosterilenler).size();
			kontrol("Hepsi: butun sampiyonlar", hepsi, hepsi == toplam);
			dugme("destek");
			dugme("destek"); // seçili role yine tıklamak Hepsi'ne döner
			int geri = c.computeOnClient(SecimEkrani::gosterilenler).size();
			kontrol("secili role yine tiklamak filtreyi kaldirir", geri, geri == toplam);

			// --- Sıralı seçim (Ar-Ge 23 A12): insan mavinin ilk seçicisi; o kilitlemeden kimse (iki takımın botları) seçmez ---
			// Off-role ön seçim: Üst oyuncusu bir destek şampiyonu ister (serbest)
			String istenen = s.computeOnServer(sv -> offRole("ust"));
			s.runOnServer(sv -> Mac.onSecimYap(oyuncu(sv), istenen));
			c.waitTicks(20 * 5);
			String durum = s.computeOnServer(sv -> "mavi bot kilitli=" + kilitliSayisi(sv, Takimlar.MAVI) + " kirmizi=" + kilitliSayisi(sv, Takimlar.KIRMIZI)
					+ " sirada=" + Mac.siradaMi(oyuncu(sv)));
			kontrol("insan (ilk sira) secmeden iki takimin botlari da bekler", durum, durum.equals("mavi bot kilitli=0 kirmizi=0 sirada=true"));
			c.takeScreenshot(ekranOnEki + "secim-bot-bekliyor");

			// --- Tur süresi doluyor, insan kilitlemedi: ön seçimi kilitlenir, sıra sonraki turlara geçer ---
			s.runOnServer(sv -> Mac.turSayaci(1));
			c.waitTicks(3);
			String ek = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).kilitli + " " + oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON)
					+ " tur=" + Mac.tur());
			kontrol("tur suresi dolunca insana on secimi kilitlenir, sira sonraki tura gecer", ek, ek.equals("true " + istenen + " tur=1"));
			int b = bekle(20 * 40, sv -> kilitliSayisi(sv, Takimlar.MAVI) == 4 && kilitliSayisi(sv, Takimlar.KIRMIZI) == 5);
			String botlar = s.computeOnServer(sv -> takimSampiyonlari(sv, Takimlar.MAVI) + " | " + takimSampiyonlari(sv, Takimlar.KIRMIZI));
			kontrol("botlar kendi turlarinda secti, insanin sampiyonunu almadi", botlar + " t=" + b, b >= 0 && !botlar.contains(istenen));
			boolean son = bekle(10, sv -> Mac.sonlandirmada()) >= 0;
			s.runOnServer(sv -> Mac.secimSayaci(1)); // son hazırlığı (takas) bekleme
			int o = bekle(20 * 5, sv -> Mac.asama() == Mac.Asama.OYUN);
			kontrol("turlar bitti: son hazirlik, sonra mac basladi", son + " t=" + o, son && o >= 0);
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));

			// --- İkinci maç: insan erken kilitler, botlar hemen ardından (süre dolmadan) seçer ---
			// Botlar maçla gider: yeniden doldur (oyuncu takımda ve Üst'te kalır)
			s.runCommand("vadi bot doldur");
			c.waitTicks(25);
			hata = s.computeOnServer(Mac::baslat);
			yasakBitir();
			String kilit = s.computeOnServer(sv -> offRole("ust"));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), kilit));
			int k = bekle(20 * 30, sv -> kilitliSayisi(sv, Takimlar.MAVI) == 4);
			String erken = s.computeOnServer(sv -> Mac.asama() + " " + takimSampiyonlari(sv, Takimlar.MAVI));
			kontrol("insan kilitleyince botlar sirayla, tur suresi dolmadan secer", erken + " t=" + k,
					hata == null && k >= 0 && erken.startsWith("SECIM") && !erken.contains(kilit));

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runCommand("vadi bot temizle");
			s.runCommand("execute as @p run vadi ayril");
			s.runOnServer(sv -> Roller.sec(oyuncu(sv), ""));
			if (Lobi.acik()) s.runOnServer(sv -> Lobi.kapat(sv, false));
			Minyonlar.dalgalarKapali = false;
			s.runCommand("gamemode creative @p");
		}
		bitir("Seçim sırası");
	}

	/** Yasaklama varsa hemen bitirir, seçime geçişi bekler. */
	private void yasakBitir() {
		for (int i = 0; i < 40 && s.computeOnServer(sv -> Mac.yasakAsamasinda()); i++) {
			s.runOnServer(sv -> Mac.secimSayaci(1));
			c.waitTicks(3);
		}
	}

	/** Rolü {@code rol} olmayan (off-role) bir şampiyon. */
	private static String offRole(String rol) {
		for (var ch : ChampionRegistry.all()) if (!ch.roller().contains(rol) && ch.roller().contains("destek")) return ch.id();
		return ChampionRegistry.all().iterator().next().id();
	}

	private static int kilitliSayisi(MinecraftServer sv, String takim) {
		int n = 0;
		for (Bot b : Botlar.hepsi()) {
			Mac.Istatistik st = Mac.istatistik(b);
			if (takim.equals(Takimlar.takimi(b)) && st != null && st.kilitli && b.getAttached(Sampiyonlar.SECILI_SAMPIYON) != null) n++;
		}
		return n;
	}

	private static String takimRolleri(MinecraftServer sv, String takim) {
		List<String> l = new ArrayList<>();
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) l.add(Roller.rol(b));
		Collections.sort(l);
		return String.join(",", l);
	}

	private static String takimSampiyonlari(MinecraftServer sv, String takim) {
		List<String> l = new ArrayList<>();
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) l.add(String.valueOf(b.getAttached(Sampiyonlar.SECILI_SAMPIYON)));
		return String.join(",", l);
	}

	/** Seçim ekranında rol filtresi düğmesine gerçek tıklama ("" = Hepsi). @return düğme bulundu ve seçili oldu/kalktı */
	private boolean dugme(String rol) {
		int[] n = c.computeOnClient(mc -> SecimEkrani.rolDugmesi(mc, rol));
		if (n[0] < 0) {
			satir("rol dugmesi yok: " + rol);
			return false;
		}
		c.getInput().setCursorPos(n[0], n[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		return c.computeOnClient(mc -> SecimEkrani.rolDugmesi(mc, rol))[2] == 1 || rol.isEmpty();
	}

	/** Lobi ekranındaki bir alana gerçek fare tıklaması. */
	private boolean tikla(String alan) {
		// Ekran açılsa da alanlar ilk çizimde (durum paketi gelince) oluşur: alan görünene kadar bekle
		Map<String, int[]> m = c.computeOnClient(LobiEkrani::alanMerkezleri);
		for (int i = 0; i < 60 && !m.containsKey(alan); i++) {
			c.waitTick();
			m = c.computeOnClient(LobiEkrani::alanMerkezleri);
		}
		int[] n = m.get(alan);
		if (n == null) {
			satir("alan yok: " + alan + " (var: " + m.keySet() + ")");
			return false;
		}
		c.getInput().setCursorPos(n[0], n[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		return true;
	}

	private int bekleIstemci(int sinir, java.util.function.BooleanSupplier kosul) {
		for (int i = 0; i <= sinir; i++) {
			if (kosul.getAsBoolean()) return i;
			c.waitTick();
		}
		return -1;
	}
}
