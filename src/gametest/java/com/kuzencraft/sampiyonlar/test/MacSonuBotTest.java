package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Botlar maçla gelir, maçla gider (kullanıcı, 20 Kasım 2026: "/vadi bitir dedim, botlar Vadi'de kaldı"): her bitiş yolunda
 * ({@code /vadi bitir}, {@code /vadi bitir mavi} = teslimin yolu {@link Mac#bitir}, nexus yıkılması, sahipsiz botlu maçın
 * iptali, sunucu duruşu) maç bekleme aşamasına dönünce hiç bot kalmaz: {@link Botlar#hepsi()} boş, sunucunun oyuncu
 * listesinde ve istemcinin Tab listesinde bot yok. Harita gerekmez (düz dünyada iki üs noktası).
 */
@Katman(Katman.ORTA)
public class MacSonuBotTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 0.5, 90);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("gamemode spectator @p"); // takımsız izleyici: kadroda yalnız botlar

			yol("/vadi bitir (iptal)", sv -> sv.getCommands().performPrefixedCommand(sv.createCommandSourceStack(), "vadi bitir"));
			yol("/vadi bitir mavi (teslimin yolu: Mac.bitir)", sv -> sv.getCommands().performPrefixedCommand(sv.createCommandSourceStack(), "vadi bitir mavi"));
			yol("nexus yıkıldı", sv -> Mac.nexusYikildi(Mac.nexus(Takimlar.KIRMIZI)));
			yol("sahipsiz botlu maç iptali", sv -> {
				Botlar.bosMacTickTest = 20;
				Mac.testSatiri(UUID.nameUUIDFromBytes("macsonubot-kopuk".getBytes()), Takimlar.MAVI, "Kopuk", "orta"); // kadroda çevrimdışı insan
			});
			yol("sunucu duruşu", MacDurumu::sunucuDur);
		}
		bitir("MacSonuBot");
	}

	/** İki botla maçı oyuna kadar götürür, {@code bitis} ile bitirir, bekleme aşamasında bot kalmadığını denetler. */
	private void yol(String ad, Consumer<MinecraftServer> bitis) {
		s.runCommand("vadi bot ekle mavi tas_dev kolay");
		s.runCommand("vadi bot ekle kirmizi tas_dev kolay");
		c.waitTicks(5);
		String hata = s.computeOnServer(Mac::baslat);
		int t = 0;
		while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 60) {
			s.runOnServer(sv -> {
				boolean hazir = true;
				for (Bot b : Botlar.hepsi()) {
					Mac.Istatistik st = Mac.istatistik(b);
					hazir &= st != null && (Mac.yasakAsamasinda() ? st.yasakKilitli : st.kilitli);
				}
				if (hazir) Mac.secimSayaci(1);
			});
			c.waitTicks(5);
			t += 5;
		}
		c.runOnClient(mc -> mc.gui.setScreen(null));
		int once = s.computeOnServer(sv -> Botlar.hepsi().size());
		kontrol(ad + ": maç oyunda, iki bot", hata + "/" + Mac.asama() + "/" + once, hata == null && Mac.asama() == Mac.Asama.OYUN && once == 2);
		s.runOnServer(bitis::accept);
		int bekledi = bekle(20 * 30, sv -> Mac.asama() == Mac.Asama.BEKLEME);
		c.waitTicks(5);
		String kalan = s.computeOnServer(sv -> {
			int listede = 0;
			for (ServerPlayer p : sv.getPlayerList().getPlayers()) if (p instanceof Bot) listede++;
			return Botlar.hepsi().size() + "/" + listede;
		});
		boolean tabdaYok = c.computeOnClient(mc -> mc.getConnection().getPlayerInfo("BotMavi1") == null && mc.getConnection().getPlayerInfo("BotKirmizi1") == null);
		kontrol(ad + ": maç bitti, bot kalmadı (Botlar/oyuncu listesi, Tab'da yok)", kalan + " tab=" + tabdaYok + " t=" + bekledi,
				bekledi >= 0 && kalan.equals("0/0") && tabdaYok);
		s.runOnServer(sv -> Botlar.bosMacTickTest = 0);
	}
}
