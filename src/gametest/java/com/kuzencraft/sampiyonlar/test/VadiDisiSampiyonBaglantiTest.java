package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.KomutDili;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.Lobi;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiDisiSampiyon;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;

/**
 * Kullanıcının durumu, gerçek bağlantıyla (ayrılmış sunucu, port 25592): şampiyon seçimi oyuncu verisinde kalıcı; oyuncu
 * çevrimdışıyken Vadi dünyaya yerleşir ve sunucu "yeniden açılır" ({@code MacDurumu.sunucuDur}: bellekteki durum gider),
 * oyuncu alanın dışında girer → şampiyon girişte bırakılır, istemcide seçim (skin/model) yok
 * ({@link VadiDisiSampiyon}). Yerleşim yokken çıkıp girmek şampiyonu bırakmaz (eski davranış).
 */
@Katman(Katman.ORTA)
public class VadiDisiSampiyonBaglantiTest extends TestTabani {
	private static final VadiYerlesimi YER = new VadiYerlesimi("minecraft:overworld", 400, -71, 0);

	public VadiDisiSampiyonBaglantiTest() {
		super("VADIDISI_BAGLANTI");
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		TumTestler.haritaTanimiGerekli(); // setin hazır harita tanımı (ozgun: yok, atlanır)
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = c;
		Properties ayar = new Properties();
		ayar.setProperty("server-port", port(25592));
		ayar.setProperty("level-name", "sampiyonlar_test_vadidisi");
		try (TestDedicatedServerContext s = c.worldBuilder().createServer(ayar)) {
			TestDedicatedServerConnection baglanti = s.connect();
			baglanti.waitForChunksRender();
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runCommand("gamemode survival @a");
			s.runCommand("tp @p 0.5 -60 0.5");
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "cifte_tabanca"));
			c.waitTicks(5);

			// Yerleşim yok: çıkıp girmek seçimi bozmaz
			baglanti.close();
			c.waitTicks(10);
			baglanti = s.connect();
			baglanti.waitForChunksRender();
			c.waitTicks(20);
			String eski = s.computeOnServer(sv -> String.valueOf(oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON)));
			kontrol("yerlesim yokken yeniden giris: sampiyon kalir", eski, eski.equals("cifte_tabanca"));

			// Çevrimdışıyken Vadi yerleşir, sunucu yeniden açılır; oyuncu alanın dışında girer
			baglanti.close();
			c.waitTicks(10);
			s.runOnServer(sv -> {
				VadiNoktalari n = VadiNoktalari.vadiHaritasi();
				n.yerlesimAyarla(YER);
				VadiNoktalari.kaydet(sv, n);
				MacDurumu.sunucuDur(sv);
			});
			int b0 = s.computeOnServer(sv -> VadiDisiSampiyon.birakilan);
			baglanti = s.connect();
			baglanti.waitForChunksRender();
			c.waitTicks(20);
			String giris = s.computeOnServer(sv -> String.valueOf(oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON))
					+ " etkin=" + VadiDisiSampiyon.etkin(sv) + " birakilan=" + (VadiDisiSampiyon.birakilan - b0));
			kontrol("girişte alanin disinda: sampiyon birakilir", giris, giris.equals("null etkin=true birakilan=1"));
			boolean istemci = c.computeOnClient(mc -> mc.player.hasAttached(Sampiyonlar.SECILI_SAMPIYON));
			kontrol("istemcide secim yok (kendi skini)", istemci, !istemci);

			// Dışarıda seçim reddedilir; op'a tıklanır "Vadi'ye git" (oyuncunun dilinde)
			s.runCommand("op @p");
			c.waitTicks(5);
			String git = s.computeOnServer(sv -> "/" + KomutDili.yol(KomutDili.dil(oyuncu(sv)), "vadi git"));
			String sec = s.computeOnServer(sv -> "/" + KomutDili.yol(KomutDili.dil(oyuncu(sv)), "sampiyon sec") + " cifte_tabanca");
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.runOnClient(mc -> mc.player.connection.sendCommand(sec.substring(1)));
			c.waitTicks(10);
			String red = s.computeOnServer(sv -> String.valueOf(oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON)) + " op=" + Lobi.yetkili(oyuncu(sv)));
			java.util.List<String> komutlar = c.computeOnClient(VadiDisiSampiyonBaglantiTest::sohbetKomutlari);
			kontrol("disarida secim reddedilir, op'a tiklanir " + git, red + " " + komutlar, red.equals("null op=true") && komutlar.contains(git));
			c.takeScreenshot("vadidisi-baglanti-secilemez");
			baglanti.close();
		}
		bitir("Vadi dışında şampiyon (bağlantı)");
	}

	/** Sohbetteki tıklanır komutlar (RunCommand). */
	@SuppressWarnings("unchecked")
	private static java.util.List<String> sohbetKomutlari(net.minecraft.client.Minecraft mc) {
		java.util.List<String> l = new java.util.ArrayList<>();
		try {
			var f = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
			f.setAccessible(true);
			for (Object m : (java.util.List<Object>) f.get(mc.gui.hud.getChat())) {
				net.minecraft.network.chat.Component icerik = ((net.minecraft.client.multiplayer.chat.GuiMessage) m).content();
				icerik.visit((st, metin) -> {
					if (st.getClickEvent() instanceof net.minecraft.network.chat.ClickEvent.RunCommand r && !l.contains(r.command())) l.add(r.command());
					return java.util.Optional.empty();
				}, net.minecraft.network.chat.Style.EMPTY);
			}
		} catch (ReflectiveOperationException e) {
			l.add("yansima hatasi: " + e);
		}
		return l;
	}
}
