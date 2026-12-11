package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.SecimEkrani;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Lobi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.SecimDurumPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Karşı seçim (Ar-Ge 23 A13, LoL Draft Pick): rakibin yasak niyeti ve sırası gelmemişken yaptığı ön seçim pakette yok;
 * sırası gelmişken üzerinde durduğu şampiyon görünür (wiki Team drafting), kilitlediği görünür ve ekranda "RAKİPTE";
 * bir şampiyon maçta bir kez (rakibin kilitlediği ne kilitlenir ne ön seçilir; süre dolunca verilen rastgele şampiyon da
 * çakışmaz); maç sonunda rakip satırları gitmez.
 */
@Katman(Katman.ORTA)
public class KarsiSecimTest extends TestTabani {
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
			s.runCommand("execute as @p run vadi katil mavi");
			s.runCommand("vadi bot doldur");
			c.waitTicks(25);
			Mac.testBotlarBekler = true;
			List<String> ids = s.computeOnServer(sv -> {
				List<String> l = new ArrayList<>();
				for (Champion ch : ChampionRegistry.all()) l.add(ch.id());
				return l;
			});
			String x = ids.get(0), y = ids.get(1), a = ids.get(2), z = ids.get(3); // z: yasak denemesi (süre dolunca gerçekten yasaklanır)

			// --- Yasak aşaması: rakibin ön yasağı pakette yok (bot daha düşünürken, aynı sunucu adımında) ---
			String yasak = s.computeOnServer(sv -> {
				String h = Mac.baslat(sv);
				if (h != null) return "hata " + h;
				Mac.yasakla(rakip(sv, 0), z, false);
				SecimDurumPayload p = Mac.secimDurumu(oyuncu(sv));
				return p.yasak() + " " + rakipSampiyonlari(p) + " kilitli=" + rakipKilitliSayisi(p);
			});
			kontrol("yasakta rakibin on yasagi pakette yok", yasak, yasak.equals("true [,,,,] kilitli=0"));
			for (int i = 0; i < 40 && s.computeOnServer(sv -> Mac.yasakAsamasinda()); i++) {
				s.runOnServer(sv -> Mac.turSayaci(1));
				c.waitTicks(3);
			}
			bekle(20, sv -> Mac.tur() == 0);

			// --- Sırası gelmemiş rakibin ön seçimi rakibe gitmez (paket) ---
			String gizli = s.computeOnServer(sv -> {
				Mac.onSecimYap(rakip(sv, 0), x);
				return rakipSampiyonlari(Mac.secimDurumu(oyuncu(sv))) + " sirada=" + Mac.siradaMi(rakip(sv, 0));
			});
			c.waitTicks(15);
			String istemcide = c.computeOnClient(mc -> rakipSampiyonlari(SecimEkrani.takim));
			kontrol("sirasi gelmemis rakibin on secimi pakette yok (sunucu + istemci)", gizli + " | " + istemcide,
					gizli.equals("[,,,,] sirada=false") && istemcide.equals("[,,,,]"));
			String dostta = s.computeOnServer(sv -> {
				for (SecimDurumPayload.Satir st : Mac.secimDurumu(Botlar.hepsi().stream().filter(b -> Takimlar.KIRMIZI.equals(Takimlar.takimi(b)) && b != rakip(sv, 0)).findFirst().orElseThrow()).satirlar())
					if (st.ad().equals(rakip(sv, 0).getScoreboardName())) return st.sampiyon();
				return "?";
			});
			kontrol("ayni on secim kendi takim arkadasina gider", dostta, dostta.equals(x));

			// --- İnsan (mavi ilk) a'yı kilitler; sıra kırmızıda: üzerinde durduğu x görünür (LoL), kilitli değil ---
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), a));
			bekle(20, sv -> Mac.tur() == 1);
			String sirada = s.computeOnServer(sv -> {
				SecimDurumPayload p = Mac.secimDurumu(oyuncu(sv));
				return Mac.siradaMi(rakip(sv, 0)) + " " + rakipSampiyonlari(p) + " kilitli=" + rakipKilitliSayisi(p);
			});
			kontrol("sirasi gelen rakibin uzerinde durdugu sampiyon gorunur, kilitli degil", sirada, sirada.equals("true [" + x + ",,,,] kilitli=0"));

			// --- Bir şampiyon maçta bir kez: rakip a'yı alamaz (kilit de ön seçim de) ---
			String rakipA = s.computeOnServer(sv -> {
				String on = Mac.onSecimYap(rakip(sv, 1), a);
				ModNetworking.sec(rakip(sv, 1), a);
				return (on != null) + " " + rakip(sv, 1).getAttached(Sampiyonlar.SECILI_SAMPIYON) + " " + Mac.istatistik(rakip(sv, 1)).kilitli;
			});
			kontrol("rakibin kilitledigi sampiyon ne on secilir ne kilitlenir", rakipA, rakipA.equals("true null false"));

			// --- Rakip x'i kilitler: istemcide görünür, kart "RAKİPTE", insan alamaz ---
			s.runOnServer(sv -> ModNetworking.sec(rakip(sv, 0), x));
			c.waitTicks(15);
			String gorunen = c.computeOnClient(mc -> {
				for (SecimDurumPayload.Satir st : SecimEkrani.takim.rakipler()) if (st.kilitli()) return st.sampiyon();
				return "";
			});
			kontrol("rakibin kilitledigi istemcide gorunur", gorunen, gorunen.equals(x));
			c.runOnClient(mc -> {
				if (!(mc.gui.screen() instanceof SecimEkrani)) mc.gui.setScreen(new SecimEkrani());
			});
			c.waitTicks(10);
			c.computeOnClient(mc -> SecimEkrani.kartKonumu(mc, x)); // karta kaydır
			c.waitTicks(5);
			c.takeScreenshot(ekranOnEki + "karsi-secim-rakipte");
			String bizde = s.computeOnServer(sv -> {
				Bot dost = maviBot(sv);
				String on = Mac.onSecimYap(dost, x);
				return String.valueOf(on != null);
			});
			kontrol("rakibin kilitledigi sampiyon bizde on secilemez", bizde, bizde.equals("true"));

			// --- Süre dolunca verilenler çakışmaz: kalan turlar hemen (rastgele) kilitlenir; 10 farklı şampiyon ---
			s.runOnServer(sv -> Mac.onSecimYap(maviBot(sv), y)); // ön seçim bot için de geçerli
			s.runOnServer(sv -> Mac.secimSayaci(1));
			int o = bekle(20 * 5, sv -> Mac.asama() == Mac.Asama.OYUN);
			String tekil = s.computeOnServer(sv -> {
				Set<String> l = new HashSet<>();
				int n = 0;
				for (ServerPlayer p : Mac.katilimcilar(sv)) {
					n++;
					l.add(p.getAttached(Sampiyonlar.SECILI_SAMPIYON));
				}
				return l.size() + "/" + n + " " + x + "=" + Takimlar.takimi(sahibi(sv, x)) + " " + a + "=" + Takimlar.takimi(sahibi(sv, a));
			});
			kontrol("mac basladi; 10 farkli sampiyon, x kirmizida, a mavide", tekil + " t=" + o,
					o >= 0 && tekil.equals("10/10 " + x + "=kirmizi " + a + "=mavi"));

			// --- Sıfırlama: maç bitince rakip satırı gitmez ---
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			int satir = s.computeOnServer(sv -> Mac.secimDurumu(oyuncu(sv)).rakipler().size());
			kontrol("mac bitince rakip satiri yok", satir, satir == 0);

			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runCommand("vadi bot temizle");
			s.runCommand("execute as @p run vadi ayril");
			if (Lobi.acik()) s.runOnServer(sv -> Lobi.kapat(sv, false));
			Minyonlar.dalgalarKapali = false;
			s.runCommand("gamemode creative @p");
		}
		bitir("Karşı seçim");
	}

	/** Kırmızı takımın seçim sırasındaki i. oyuncusu (bot). */
	private static ServerPlayer rakip(MinecraftServer sv, int i) {
		List<ServerPlayer> l = new ArrayList<>();
		for (List<UUID> t : Mac.turlar()) for (UUID u : t) {
			ServerPlayer p = sv.getPlayerList().getPlayer(u);
			if (p != null && Takimlar.KIRMIZI.equals(Takimlar.takimi(p))) l.add(p);
		}
		return l.get(i);
	}

	/** Mavi takımdan bir bot (insanın takım arkadaşı). */
	private static Bot maviBot(MinecraftServer sv) {
		for (Bot b : Botlar.hepsi()) if (Takimlar.MAVI.equals(Takimlar.takimi(b)) && !Mac.istatistik(b).kilitli) return b;
		throw new IllegalStateException("kilitsiz mavi bot yok");
	}

	private static ServerPlayer sahibi(MinecraftServer sv, String id) {
		for (ServerPlayer p : Mac.katilimcilar(sv)) if (id.equals(p.getAttached(Sampiyonlar.SECILI_SAMPIYON))) return p;
		return null;
	}

	private static String rakipSampiyonlari(SecimDurumPayload p) {
		List<String> l = new ArrayList<>();
		for (SecimDurumPayload.Satir st : p.rakipler()) l.add(st.sampiyon());
		return "[" + String.join(",", l) + "]";
	}

	private static int rakipKilitliSayisi(SecimDurumPayload p) {
		int n = 0;
		for (SecimDurumPayload.Satir st : p.rakipler()) if (st.kilitli()) n++;
		return n;
	}
}
