package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.SecimEkrani;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Lobi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sıralı seçim (Ar-Ge 23 A12, LoL Draft Pick): turlar json'daki düzende (1-2-2-2-2-1, mavi önce; takım içinde insan önce),
 * sırası gelmeyen ön seçim yapar ama kilitleyemez (sunucu reddeder, ekranda "Sıranı bekle"), botlar yalnız kendi turunda
 * seçer, tur süresi (json) dolunca turdaki herkese ön seçimi ya da rastgele şampiyon kilitlenir ve sıra geçer, kilitlenme
 * sırası turların sırasına uyar, turlar bitince son hazırlık (json süresi), maç sonunda turlar silinir; metinler iki dilde.
 */
@Katman(Katman.ORTA)
public class SiraliSecimTest extends TestTabani {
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
				Ayarlar.get().macYasakSuresi = 0; // yasak aşaması bu testin konusu değil (Ayarlar her testten önce dosyaya döner)
			});
			s.runCommand("execute as @p run vadi katil kirmizi");
			s.runCommand("vadi bot doldur");
			c.waitTicks(25);
			Mac.testBotlarBekler = true;
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("mac basladi (secim)", hata, hata == null && Mac.asama() == Mac.Asama.SECIM);

			// --- Kural: turlar json düzeninde, mavi önce; insan kırmızının ilk seçicisi ---
			String turlar = s.computeOnServer(sv -> turDizisi(sv));
			String beklenen = beklenenDizi();
			kontrol("turlar json secimSirasi duzeninde (mavi once): " + beklenen, turlar, turlar.equals(beklenen));
			int insanTuru = s.computeOnServer(sv -> turu(oyuncu(sv).getUUID()));
			boolean ilkKirmizi = s.computeOnServer(sv -> Mac.turlar().get(insanTuru).getFirst().equals(oyuncu(sv).getUUID()));
			kontrol("insan kirmizinin ilk secicisi (takim icinde insan once)", insanTuru, insanTuru == 1 && ilkKirmizi);

			// --- Sırası gelmeyen: ön seçim serbest, kilitleme reddedilir (sunucu + ekran) ---
			bekleIstemci(40, () -> c.computeOnClient(mc -> mc.gui.screen() instanceof SecimEkrani));
			c.waitTicks(15);
			String aday = s.computeOnServer(sv -> ChampionRegistry.all().iterator().next().id());
			String onHata = s.computeOnServer(sv -> String.valueOf(Mac.onSecimYap(oyuncu(sv), aday)));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), aday));
			String sonuc = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).onSecim + " kilitli=" + Mac.istatistik(oyuncu(sv)).kilitli
					+ " secili=" + oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON) + " sirada=" + Mac.siradaMi(oyuncu(sv)));
			kontrol("sira gelmeden: on secim yapildi, kilitleme reddedildi", onHata + " | " + sonuc,
					onHata.equals("null") && sonuc.equals(aday + " kilitli=false secili=null sirada=false"));
			int[] kart = c.computeOnClient(mc -> SecimEkrani.kartKonumu(mc, aday));
			tikla(kart);
			c.waitTicks(10);
			int[] dugme = c.computeOnClient(SecimEkrani::kilitleDugmesi);
			String paket = c.computeOnClient(mc -> {
				StringBuilder b = new StringBuilder();
				for (var st : SecimEkrani.takim.satirlar()) b.append(st.sira()).append(st.sirada() ? "*" : "").append(' ');
				b.append("| ");
				for (var st : SecimEkrani.takim.rakipler()) b.append(st.sira()).append(st.sirada() ? "*" : "").append(' ');
				return b.toString().trim() + " kalan=" + SecimEkrani.takim.kalanSn();
			});
			int turSn = (int) Math.round(LolVeri.mac("secimTuruSuresi"));
			int kalan = c.computeOnClient(mc -> SecimEkrani.takim.kalanSn());
			kontrol("ekran: Kilitle kapali (siranı bekle), satirlarda sira numarasi, rakibin ilk secicisi sirada", paket + " dugme=" + dugme[2],
					dugme[2] == 0 && paket.startsWith("2 3 6 7 10 | 1* 4 5 8 9 ") && kalan <= turSn && kalan >= turSn - 3);
			c.takeScreenshot(ekranOnEki + "sirali-secim-bekle");

			// --- Botlar yalnız kendi turunda: mavi ilk bot seçer, sıra insana gelir ---
			Mac.testBotlarBekler = false;
			int t1 = bekle(20 * 6, sv -> Mac.tur() == 1);
			Mac.testBotlarBekler = true; // bundan sonra turlar elle ilerlesin
			c.waitTicks(15);
			// İnsanla aynı turdaki kırmızı bot (R2) o arada seçmiş olabilir (LoL: turdakiler aynı anda seçer); başka kimse seçmemeli
			String kirmiziKilitli = s.computeOnServer(sv -> {
				int disarida = 0;
				for (Bot b : Botlar.hepsi()) {
					Mac.Istatistik st = Mac.istatistik(b);
					if (st != null && st.kilitli && turu(b.getUUID()) > 1) disarida++;
				}
				return "tur>1 kilitli=" + disarida + " mavi=" + kilitli(sv, Takimlar.MAVI);
			});
			boolean siradayim = c.computeOnClient(SecimEkrani::siradayim);
			kontrol("mavi ilk secici (bot) kilitledi, sira insana (ve R2'ye) gecti; sonraki turlar secmedi", "t=" + t1 + " " + kirmiziKilitli,
					t1 >= 0 && siradayim && kirmiziKilitli.equals("tur>1 kilitli=0 mavi=1"));
			c.takeScreenshot(ekranOnEki + "sirali-secim-sira-sende");
			int[] kilit = c.computeOnClient(SecimEkrani::kilitleDugmesi);
			tikla(kilit);
			c.waitTicks(10);
			String kilitlendi = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).kilitli + " " + oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			kontrol("sirasi gelince Kilitle (gercek tiklama) kilitledi", kilitlendi + " dugme=" + kilit[2], kilit[2] == 1 && kilitlendi.equals("true " + aday));

			// --- Tur süresi (json) dolunca turdaki herkese otomatik şampiyon, sıra geçer ---
			s.runOnServer(sv -> { if (Mac.tur() == 1) Mac.turSayaci(1); }); // kırmızının ikinci seçicisi (bot) süre dolunca
			int t2 = bekle(20, sv -> Mac.tur() == 2);
			s.runOnServer(sv -> Mac.turSayaci(1));
			c.waitTicks(3);
			String oto = s.computeOnServer(sv -> {
				StringBuilder b = new StringBuilder("tur=" + Mac.tur());
				for (UUID u : Mac.turlar().get(2)) {
					ServerPlayer p = sv.getPlayerList().getPlayer(u);
					b.append(' ').append(Mac.istatistik(p).kilitli).append('/').append(p.getAttached(Sampiyonlar.SECILI_SAMPIYON) != null);
				}
				return b.toString();
			});
			kontrol("tur suresi dolunca turdaki herkese sampiyon kilitlendi, sira gecti", "t=" + t2 + " " + oto,
					t2 >= 0 && oto.equals("tur=3 true/true true/true"));
			Mac.testBotlarBekler = false;
			int t3 = bekle(20 * 30, sv -> Mac.sonlandirmada());
			kontrol("botlar kalan turlarda secti, son hazirlik basladi", t3, t3 >= 0);

			// --- Kilitlenme sırası turların sırasına uyar; maçta her şampiyon bir kez ---
			String sira = s.computeOnServer(sv -> {
				int onceki = -1;
				for (UUID u : Mac.kilitSirasi()) {
					int t = turu(u);
					if (t < onceki) return "BOZUK " + Mac.kilitSirasi().indexOf(u);
					onceki = t;
				}
				return "sirali " + Mac.kilitSirasi().size();
			});
			String tekil = s.computeOnServer(sv -> {
				Set<String> l = new HashSet<>();
				int n = 0;
				for (ServerPlayer p : Mac.katilimcilar(sv)) {
					n++;
					l.add(p.getAttached(Sampiyonlar.SECILI_SAMPIYON));
				}
				return l.size() + "/" + n;
			});
			kontrol("kilitlenme sirasi turlara uyar, 10 farkli sampiyon", sira + " " + tekil, sira.equals("sirali 10") && tekil.equals("10/10"));
			int sonSn = (int) Math.round(LolVeri.mac("sonlandirmaSuresi"));
			c.waitTicks(12);
			int[] son = c.computeOnClient(mc -> new int[] {SecimEkrani.takim.kalanSn(), SecimEkrani.takim.sonlandirma() ? 1 : 0});
			kontrol("son hazirlik json suresiyle (" + sonSn + " sn), pakette", son[0], son[1] == 1 && son[0] <= sonSn && son[0] >= sonSn - 3);
			c.takeScreenshot(ekranOnEki + "sirali-secim-son-hazirlik");

			// --- Sıfırlama: maç bitince turlar ve kilit sırası silinir; test kancası defterde ---
			s.runOnServer(sv -> Mac.secimSayaci(1));
			int o = bekle(20 * 5, sv -> Mac.asama() == Mac.Asama.OYUN);
			kontrol("son hazirliktan sonra mac basladi", o, o >= 0);
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			String sifir = s.computeOnServer(sv -> Mac.turlar().size() + " " + Mac.tur() + " " + Mac.kilitSirasi().size() + " " + Mac.sonlandirmada());
			boolean kanca = MacDurumu.kancalar().contains("Mac.testBotlarBekler");
			kontrol("mac bitince turlar silindi, test kancasi defterde", sifir + " kanca=" + kanca, sifir.equals("0 -1 0 false") && kanca);

			// --- Çeviri: yeni metinler iki dilde ---
			kontrol("yeni secim metinleri iki dilde", ceviriEksik(), ceviriEksik().isEmpty());

			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runCommand("vadi bot temizle");
			s.runCommand("execute as @p run vadi ayril");
			if (Lobi.acik()) s.runOnServer(sv -> Lobi.kapat(sv, false));
			Minyonlar.dalgalarKapali = false;
			s.runCommand("gamemode creative @p");
		}
		bitir("Sıralı seçim");
	}

	/** Yeni A12-A14 metinleri (tr_tr ve en_us'ta var ve farklı). */
	static List<String> ceviriEksik() {
		List<String> eksik = new ArrayList<>();
		Map<String, Map<String, String>> diller = new HashMap<>();
		for (String dil : new String[] {"tr_tr", "en_us"}) {
			try (var in = SiraliSecimTest.class.getResourceAsStream("/assets/sampiyonlar/lang/" + dil + ".json")) {
				Map<String, String> m = new HashMap<>();
				var j = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
				for (var e : j.entrySet()) m.put(e.getKey(), e.getValue().getAsString());
				diller.put(dil, m);
			} catch (Exception e) {
				eksik.add(dil + ": " + e);
				return eksik;
			}
		}
		for (String k : diller.get("tr_tr").keySet()) {
			if (!k.startsWith("sampiyonlar.secim.")) continue;
			String en = diller.get("en_us").get(k);
			if (en == null) eksik.add("en_us yok: " + k);
		}
		for (String k : List.of("sampiyonlar.secim.sira_degil", "sampiyonlar.secim.rakip_secti", "sampiyonlar.secim.sira_sende",
				"sampiyonlar.secim.sirani_bekle", "sampiyonlar.secim.sonlandirma_baslik", "sampiyonlar.secim.kart.rakipte")) {
			String tr = diller.get("tr_tr").get(k), en = diller.get("en_us").get(k);
			if (tr == null || en == null || tr.equals(en)) eksik.add("cevrilmemis: " + k);
		}
		return eksik;
	}

	/** Turların takım + kişi sayısı dizisi (ör. "M1 K2 M2 K2 M2 K1"). */
	private static String turDizisi(MinecraftServer sv) {
		List<String> l = new ArrayList<>();
		for (List<UUID> t : Mac.turlar()) {
			ServerPlayer p = sv.getPlayerList().getPlayer(t.getFirst());
			l.add((Takimlar.MAVI.equals(Takimlar.takimi(p)) ? "M" : "K") + t.size());
		}
		return String.join(" ", l);
	}

	/** json secimSirasi'ndan beklenen dizi (5v5). */
	private static String beklenenDizi() {
		List<String> l = new ArrayList<>();
		boolean mavi = true;
		for (var e : LolVeri.mac().getAsJsonArray("secimSirasi")) {
			l.add((mavi ? "M" : "K") + e.getAsInt());
			mavi = !mavi;
		}
		return String.join(" ", l);
	}

	private static int turu(UUID u) {
		List<List<UUID>> t = Mac.turlar();
		for (int i = 0; i < t.size(); i++) if (t.get(i).contains(u)) return i;
		return -1;
	}

	private static int kilitli(MinecraftServer sv, String takim) {
		int n = 0;
		for (Bot b : Botlar.hepsi()) {
			Mac.Istatistik st = Mac.istatistik(b);
			if (takim.equals(Takimlar.takimi(b)) && st != null && st.kilitli) n++;
		}
		return n;
	}

	private void tikla(int[] n) {
		if (n[0] < 0) {
			satir("tiklanacak yer yok");
			return;
		}
		c.getInput().setCursorPos(n[0], n[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
	}

	private int bekleIstemci(int sinir, java.util.function.BooleanSupplier kosul) {
		for (int i = 0; i <= sinir; i++) {
			if (kosul.getAsBoolean()) return i;
			c.waitTick();
		}
		return -1;
	}
}
