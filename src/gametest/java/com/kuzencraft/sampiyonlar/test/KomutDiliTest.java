package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Kimlik;

import com.kuzencraft.sampiyonlar.KomutDili;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;

/**
 * Komut dilleri (KomutDili): Türkçe ağaçtaki her düz kelime yolu, json'daki her dilde de ayrıştırılmalı
 * ({@code /vadi kur onay} ↔ {@code /rift setup confirm}); argümandan sonra gelen kelime de
 * ({@code /rift bot add blue random easy}). Ayrıca gerçek çalıştırma (kukla koy/kaldır İngilizce adlarla) ve
 * {@code /mineleague} yardım listesi (İngilizce adlarla, op komutları dahil) ve alt dalı {@code /mineleague veri} ({@code /ml data}).
 *
 * <p>Öneri ağacı (KomutDiliMixin): istemcinin aldığı komut ağacında her düzeyde yalnız oyuncunun dilindeki adlar var
 * (tr_tr: {@code /vadi baslat}, en_us: {@code /rift start}, bloğu olmayan de_de: İngilizce); karışık yol yok; dil
 * değişince ağaç yeniden gelir; {@code /mineleague}, {@code /ml} ve vanilya komutları her dilde. Öbür dilin adı yazılınca
 * istemci ayrıştıramaz (kırmızı) ama Enter'la sunucuda çalışır; tıklanır komut (RunCommand) olarak ise onay sorulur.
 * Ekran görüntüleri: komut-onerisi-{tr,en}-*.
 */
@Katman(Katman.HIZLI)
public class KomutDiliTest extends TestTabani {
	/** Vadi komutunun İngilizce adı (içerik setine göre: lol /rift, ozgun /vale). */
	private static final String RIFT = com.kuzencraft.sampiyonlar.KomutDili.kelime("en_us", "vadi");
	private static final List<String> KOKLER = List.of("sampiyon", "vadi", "ff", "teslim", "remake", (Kimlik.komut()), (Kimlik.kisaKomut()));

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		List<String> hatalar = new ArrayList<>();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext s = dunya.getServer();
			List<String> sonuc = s.computeOnServer(sv -> denetle(sv));
			List<String> oneri = oneriDenetle(context, s);
			for (String r : concat(sonuc, oneri)) {
				System.out.println("[KOMUT-DILI] " + r);
				if (r.startsWith("HATA")) hatalar.add(r);
			}
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Komut dili testleri başarısız: " + hatalar);
	}

	private static List<String> concat(List<String> a, List<String> b) {
		List<String> l = new ArrayList<>(a);
		l.addAll(b);
		return l;
	}

	// --- Öneri ağacı oyuncunun dilinde -------------------------------------------------------------------------

	private List<String> oneriDenetle(ClientGameTestContext context, TestServerContext s) {
		List<String> r = new ArrayList<>();
		String eskiDil = context.computeOnClient(mc -> mc.options.languageCode);
		Set<String> modKokleri = s.computeOnServer(KomutDiliTest::modKokleri);
		r.addAll(s.computeOnServer(KomutDiliTest::sizintiRiski));
		// op: yönetici dalları (/vadi baslat, /sampiyon kukla) da ağaçta olsun (op olunca ağaç zaten yeniden gider)
		s.runOnServer(sv -> sv.getPlayerList().op(oyuncu(sv).nameAndId()));
		for (String dil : List.of("tr_tr", "en_us", "de_de")) {
			dilYolla(context, dil);
			String gorunen = dil.equals("tr_tr") ? "tr_tr" : KomutDili.diller().contains(dil) ? dil : KomutDili.VARSAYILAN_DIL;
			String kok = KomutDili.yol(gorunen, "vadi");
			String diger = gorunen.equals("tr_tr") ? KomutDili.yol(KomutDili.VARSAYILAN_DIL, "vadi") : "vadi";
			// (d) dil değişince ağaç yeniden gelir (yeniden bağlanmadan)
			try {
				context.waitFor(mc -> mc.getConnection() != null && mc.getConnection().getCommands().getRoot().getChild(kok) != null
						&& mc.getConnection().getCommands().getRoot().getChild(diger) == null, 100);
				r.add("tamam " + dil + ": ağaç geldi (/" + kok + " var, /" + diger + " yok)");
			} catch (Throwable t) {
				r.add("HATA " + dil + ": ağaç dile göre gelmedi (/" + kok + " bekleniyordu, /" + diger + " olmamalı)");
				continue;
			}
			List<String> yollar = context.computeOnClient(mc -> istemciYollari(mc.getConnection().getCommands().getRoot(), modKokleri));
			List<String> kokler = context.computeOnClient(mc -> mc.getConnection().getCommands().getRoot().getChildren().stream()
					.map(CommandNode::getName).toList());
			r.addAll(s.computeOnServer(sv -> agacDenetle(sv, dil, gorunen, yollar, kokler)));
			if (!dil.equals("de_de")) ekranGoruntusu(context, dil.substring(0, 2), kok);
			if (dil.equals("en_us")) yabanciAdOlc(context, s, r);
		}
		dilYolla(context, eskiDil);
		context.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> sv.getPlayerList().deop(oyuncu(sv).nameAndId()));
		return r;
	}

	/** Dil ekranındaki "Bitti" gibi: istemci dili değişir, ayarlar sunucuya gider (Options.save → broadcastOptions). */
	private static void dilYolla(ClientGameTestContext context, String dil) {
		context.runOnClient(mc -> {
			mc.options.languageCode = dil;
			mc.options.broadcastOptions();
		});
		context.waitTicks(3);
	}

	/** Sunucu kökünde modun dalları (Türkçe kökler ve takma adları): istemci ağacında bunların altı gezilir. */
	private static Set<String> modKokleri(MinecraftServer sv) {
		Set<String> l = new HashSet<>(KOKLER);
		for (CommandNode<CommandSourceStack> n : sv.getCommands().getDispatcher().getRoot().getChildren()) {
			if (n instanceof KomutDili.TakmaAd) l.add(n.getName());
		}
		return l;
	}

	/** İstemci ağacında modun dallarının bütün yolları (argümanlar adlarıyla), boşlukla. */
	private static <S> List<String> istemciYollari(CommandNode<S> kok, Set<String> modKokleri) {
		List<String> l = new ArrayList<>();
		for (CommandNode<S> n : kok.getChildren()) {
			if (modKokleri.contains(n.getName())) istemciGez(n, n.getName(), l);
		}
		return l;
	}

	private static <S> void istemciGez(CommandNode<S> n, String yol, List<String> l) {
		l.add(yol);
		if (l.size() > 50000) return;
		for (CommandNode<S> c : n.getChildren()) istemciGez(c, yol + " " + c.getName(), l);
	}

	private static List<String> agacDenetle(MinecraftServer sv, String dil, String gorunen, List<String> yollar, List<String> kokler) {
		List<String> r = new ArrayList<>();
		CommandDispatcher<CommandSourceStack> d = sv.getCommands().getDispatcher();
		CommandSourceStack psrc = oyuncu(sv).createCommandSourceStack();
		// Her istemci yolu sunucuda var ve her dalı bu dilde önerilir (karışık yol yok)
		int yanlis = 0;
		for (String yol : yollar) {
			CommandNode<CommandSourceStack> ebeveyn = d.getRoot();
			for (String ad : yol.split(" ")) {
				CommandNode<CommandSourceStack> n = ebeveyn.getChild(ad);
				if (n == null || !KomutDili.onerilir(ebeveyn, n, gorunen)) {
					if (yanlis++ < 10) r.add("HATA " + dil + ": önerilmemesi gereken yol istemcide: /" + yol);
					break;
				}
				ebeveyn = n;
			}
		}
		// Türkçe ağacın her yolu, bu dildeki adıyla istemcide (yetkisi varsa)
		Set<String> istemci = new HashSet<>(yollar);
		List<String> turkce = new ArrayList<>();
		for (String k : KOKLER) {
			CommandNode<CommandSourceStack> n = d.getRoot().getChild(k);
			if (n != null) gez(n, k, turkce);
		}
		int eksik = 0, var = 0;
		for (String yol : turkce) {
			if (!yetkili(d, yol, psrc)) continue;
			String c = KomutDili.yol(gorunen, yol);
			if (istemci.contains(c)) var++;
			else if (eksik++ < 10) r.add("HATA " + dil + ": istemcide yok: /" + c);
		}
		r.add((eksik == 0 && yanlis == 0 ? "tamam " : "HATA ") + dil + ": " + yollar.size() + " istemci yolu, " + var + " komut kendi dilinde, "
				+ eksik + " eksik, " + yanlis + " yanlış dilde");
		boolean tr = gorunen.equals("tr_tr");
		String basla = KomutDili.yol(gorunen, "vadi baslat");
		String yabanci = tr ? "vadi " + KomutDili.kelime(KomutDili.VARSAYILAN_DIL, "vadi baslat") : KomutDili.yol(gorunen, "vadi") + " baslat";
		r.add((istemci.contains(basla) ? "tamam" : "HATA") + " " + dil + ": /" + basla + " önerilir");
		r.add((!istemci.contains(yabanci) ? "tamam" : "HATA") + " " + dil + ": /" + yabanci + " önerilmez");
		String sampiyon = KomutDili.yol(gorunen, "sampiyon");
		String sampiyonDiger = tr ? KomutDili.yol(KomutDili.VARSAYILAN_DIL, "sampiyon") : "sampiyon";
		r.add((kokler.contains(sampiyon) && !kokler.contains(sampiyonDiger) ? "tamam" : "HATA") + " " + dil + ": kökte /" + sampiyon
				+ " var, /" + sampiyonDiger + " yok");
		for (String k : List.of((Kimlik.komut()), (Kimlik.kisaKomut()), "msg", "ff")) {
			r.add((kokler.contains(k) ? "tamam" : "HATA") + " " + dil + ": kökte /" + k);
		}
		boolean gm = d.getRoot().getChild("gamemode").canUse(psrc);
		r.add((kokler.contains("gamemode") == gm ? "tamam" : "HATA") + " " + dil + ": /gamemode yetkiye göre (" + (gm ? "var" : "yok") + ")");
		return r;
	}

	/** Türkçe yoldaki her dala oyuncunun yetkisi var mı? */
	private static boolean yetkili(CommandDispatcher<CommandSourceStack> d, String yol, CommandSourceStack src) {
		CommandNode<CommandSourceStack> n = d.getRoot();
		for (String ad : yol.split(" ")) {
			n = n.getChild(ad);
			if (n == null || !n.canUse(src)) return false;
		}
		return true;
	}

	/**
	 * Sunucudan sorulan öneriler (ASK_SERVER) sunucunun tam ağacıyla hesaplanır: önerisi sunucudan gelen bir argümanın
	 * kardeşi dile bağlı düz kelimeyse öbür dilin adı da önerilebilir. Böyle bir dal yoksa sızıntı yok.
	 */
	private static List<String> sizintiRiski(MinecraftServer sv) {
		CommandDispatcher<CommandSourceStack> d = sv.getCommands().getDispatcher();
		List<String> riskli = new ArrayList<>();
		for (String k : KOKLER) {
			CommandNode<CommandSourceStack> n = d.getRoot().getChild(k);
			if (n != null) riskGez(n, k, riskli, new HashSet<>());
		}
		return List.of((riskli.isEmpty() ? "tamam" : "HATA") + " sunucu önerisi sızıntısı riski: " + riskli);
	}

	private static void riskGez(CommandNode<CommandSourceStack> n, String yol, List<String> out, Set<CommandNode<?>> gorulen) {
		if (!gorulen.add(n)) return;
		boolean sorar = false, dilli = false;
		for (CommandNode<CommandSourceStack> c : n.getChildren()) {
			if (c instanceof ArgumentCommandNode<?, ?> a && a.getCustomSuggestions() != null) sorar = true;
			if (c instanceof KomutDili.TakmaAd) dilli = true;
		}
		if (sorar && dilli) out.add("/" + yol);
		for (CommandNode<CommandSourceStack> c : n.getChildren()) {
			if (c instanceof KomutDili.TakmaAd) continue;
			riskGez(c, yol + " " + (c instanceof LiteralCommandNode ? c.getName() : "<" + c.getName() + ">"), out, gorulen);
		}
	}

	/** Sohbette "/", "/r" (İngilizcede /rift görünür) ve "/vadi " (ya da "/rift ") yazılıyken öneri listesi. */
	private static void ekranGoruntusu(ClientGameTestContext context, String on, String kok) {
		for (String[] y : new String[][] {{"/", "kok"}, {"/r", "r"}, {"/" + kok + " ", kok}}) {
			// Elle yazılır gibi (öneri listesi yazınca açılır)
			context.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
			context.waitTicks(2);
			context.getInput().typeChars(y[0]);
			context.waitTicks(10);
			context.takeScreenshot("komut-onerisi-" + on + "-" + y[1]);
		}
		context.runOnClient(mc -> mc.gui.setScreen(null));
	}

	/**
	 * İngilizce istemcide Türkçe ad: istemci ağacında yok (sohbet kutusu kırmızı), ama Enter'la sunucuya gider ve çalışır.
	 * Tıklanır komut (RunCommand → sendUnattendedCommand) olarak ise istemci "ayrıştırılamadı" onayı sorar.
	 */
	private static void yabanciAdOlc(ClientGameTestContext context, TestServerContext s, List<String> r) {
		String komut = "sampiyon kukla dusman 1";
		boolean ayristi = context.computeOnClient(mc -> {
			var p = mc.getConnection().getCommands().parse(komut, mc.getConnection().getSuggestionsProvider());
			return !p.getReader().canRead() && p.getExceptions().isEmpty();
		});
		r.add((!ayristi ? "tamam" : "HATA") + " en_us: istemci /" + komut + " ayrıştıramıyor (sohbette kırmızı): " + !ayristi);
		context.runOnClient(mc -> mc.gui.setScreen(new ChatScreen("", false)));
		context.waitTicks(2);
		context.getInput().typeChars("/vadi baslat");
		context.waitTicks(10);
		context.takeScreenshot("komut-onerisi-en-turkce-ad");
		context.runOnClient(mc -> {
			mc.gui.setScreen(null);
			mc.getConnection().sendCommand(komut);
		});
		context.waitTicks(5);
		int kalkti = s.computeOnServer(sv -> calistir(sv.getCommands().getDispatcher(), "sampiyon kukla temizle", oyuncu(sv).createCommandSourceStack()));
		r.add((kalkti == 1 ? "tamam" : "HATA") + " en_us: yazılan /" + komut + " sunucuda çalıştı (kaldırılan kukla: " + kalkti + ")");
		// Tıklanır komut: istemci ağacında olmayan ad onay sorar, dilindeki ad sormaz
		String en = KomutDili.yol("en_us", "sampiyon liste");
		boolean onayTr = onaySorar(context, "sampiyon liste");
		boolean onayEn = onaySorar(context, en);
		r.add((onayTr && !onayEn ? "tamam" : "HATA") + " en_us: tıklanan /sampiyon liste onay sorar: " + onayTr + ", /" + en + " sorar: " + onayEn);
	}

	private static boolean onaySorar(ClientGameTestContext context, String komut) {
		context.runOnClient(mc -> mc.getConnection().sendUnattendedCommand(komut, null));
		context.waitTicks(2);
		return context.computeOnClient(mc -> {
			boolean b = mc.gui.screen() instanceof ConfirmScreen;
			mc.gui.setScreen(null);
			return b;
		});
	}

	private static List<String> denetle(MinecraftServer sv) {
		List<String> r = new ArrayList<>();
		CommandDispatcher<CommandSourceStack> d = sv.getCommands().getDispatcher();
		CommandSourceStack src = sv.createCommandSourceStack();
		// 1) Türkçe ağaçtaki her çalıştırılabilir düz kelime yolu, her dilde ayrıştırılır
		List<String> yollar = new ArrayList<>();
		for (String k : KOKLER) {
			CommandNode<CommandSourceStack> n = d.getRoot().getChild(k);
			if (n == null) r.add("HATA kök yok: " + k);
			else gez(n, k, yollar);
		}
		int tamam = 0;
		for (String yol : yollar) {
			for (String dil : KomutDili.diller()) {
				String c = KomutDili.yol(dil, yol);
				if (ayristi(d, c, src)) tamam++;
				else r.add("HATA ayrışmadı (" + dil + "): /" + c + "  (Türkçesi /" + yol + ")");
			}
			if (!ayristi(d, yol, src)) r.add("HATA Türkçe ayrışmadı: /" + yol);
		}
		r.add("yol " + yollar.size() + " x dil " + KomutDili.diller().size() + ": " + tamam + " ayrıştı");
		// 2) Argümandan sonra gelen çevrilmiş kelime
		for (String c : List.of((Kimlik.komut() + " data off"), (Kimlik.kisaKomut() + " data server on"), (Kimlik.komut() + " veri sunucu kapat"), (RIFT + " bot add blue random easy"), (RIFT + " bot add red gece_avcisi medium"), "champion dummy enemy 2",
				(RIFT + " setup original confirm 70"), "champion spell f flash")) {
			r.add((ayristi(d, c, src) ? "tamam " : "HATA ayrışmadı ") + "/" + c);
		}
		// 3) Gerçek çalıştırma: İngilizce adlarla kukla koy, Türkçe adla kaldır (koyan oyuncu gerekir)
		var oyuncu = sv.getPlayerList().getPlayers().get(0);
		CommandSourceStack psrc = src.withEntity(oyuncu).withPosition(oyuncu.position()).withLevel(oyuncu.level());
		int kondu = calistir(d, "champion dummy enemy 2", psrc);
		int kalkti = calistir(d, "sampiyon kukla temizle", psrc);
		r.add((kondu == 2 && kalkti == 2 ? "tamam" : "HATA") + " kukla: /champion dummy enemy 2 -> " + kondu + ", /sampiyon kukla temizle -> " + kalkti);
		// 4) Yardım
		String y = KomutDili.yardim(src, d).getString();
		for (String beklenen : List.of(("/" + RIFT + " setup confirm"), "/champion pick <champion>", ("/" + RIFT + " bot fill [easy|medium|hard]"), "/ff yes|no",
				"/champion team blue|red|none", ("/" + Kimlik.komut() + " data on|off"), ("/" + Kimlik.komut() + " data server on|off"))) {
			r.add((y.contains(beklenen) ? "tamam" : "HATA") + " yardımda: " + beklenen);
		}
		r.add((KomutDili.yol("tr_tr", "vadi kur onay").equals("vadi kur onay") ? "tamam" : "HATA") + " Türkçe yol olduğu gibi");
		r.add((ayristi(d, (Kimlik.komut()), src) && ayristi(d, (Kimlik.kisaKomut()), src) ? "tamam" : "HATA") + (" /" + Kimlik.komut() + " ve /" + Kimlik.kisaKomut()));
		System.out.println("[KOMUT-DILI] yardım metni:\n" + y);
		return r;
	}

	private static void gez(CommandNode<CommandSourceStack> n, String yol, List<String> out) {
		if (n.getCommand() != null) out.add(yol);
		for (CommandNode<CommandSourceStack> c : n.getChildren()) {
			if (!(c instanceof LiteralCommandNode)) continue;
			// Takma adları atla: yalnız Türkçe ağacın kelimeleri (json'da Türkçe kelime ya da bilinmeyen)
			if (takmaAd(yol, c.getName())) continue;
			gez(c, yol + " " + c.getName(), out);
		}
	}

	private static boolean takmaAd(String ebeveyn, String ad) {
		for (String dil : KomutDili.diller()) {
			if (KomutDili.cevirisiMi(dil, ebeveyn, ad)) return true;
		}
		return false;
	}

	private static boolean ayristi(CommandDispatcher<CommandSourceStack> d, String c, CommandSourceStack src) {
		ParseResults<CommandSourceStack> p = d.parse(c, src);
		return !p.getReader().canRead() && p.getExceptions().isEmpty() && p.getContext().build(c).getCommand() != null;
	}

	private static int calistir(CommandDispatcher<CommandSourceStack> d, String c, CommandSourceStack src) {
		try {
			return d.execute(c, src);
		} catch (Exception e) {
			return -1;
		}
	}
}
