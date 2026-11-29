package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.client.DostSecimEkrani;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Birlik Halinde'nin dost portreleri (kullanıcı, 22 Kasım): tam takımda dört portre canlarıyla çıkar; ölü dost seçilmez,
 * sağ tıkta bedel yok, tıklanan dostun yanına inilir. Hızlı atışın nişanı EvrenselHedefTest'te.
 */
public class DostSecimTest extends TestTabani {
	private static final String[] TAKIM = {"tas_dev", "agit_hortlagi", "roketci", "demir_boynuz"};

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
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 100.5, 90);
				VadiNoktalari.kaydet(sv, n);
			});
			String ad = gercekAd(s);
			s.runCommand("execute as " + ad + " run vadi katil mavi");
			for (String id : TAKIM) s.runCommand("vadi bot ekle mavi " + id + " kolay");
			c.waitTicks(3);
			String hata = s.computeOnServer(Mac::baslat);
			for (int t = 0; t < 400 && s.computeOnServer(sv -> Mac.asama()) != Mac.Asama.OYUN; t += 5) {
				s.runOnServer(sv -> Mac.secimSayaci(2));
				c.waitTicks(5);
			}
			kontrol("mac basladi", String.valueOf(hata), s.computeOnServer(sv -> Mac.asama()) == Mac.Asama.OYUN);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> {
				AbilityManager.sampiyonSec(oyuncu(sv), ChampionRegistry.get("denge_bekcisi"));
				AbilityManager.sayaclariSifirla(oyuncu(sv));
				var st = AbilityManager.durum(oyuncu(sv)).statlar;
				st.derece[3] = 1;
				st.mana = st.maxMana();
				float[] can = {1, 0.55F, 0.2F, 1};
				List<Bot> botlar = Botlar.hepsi();
				for (int i = 0; i < botlar.size(); i++) {
					Bot b = botlar.get(i);
					b.zeka().elle = true;
					b.zeka().elleYuru(null, 1, null);
					b.teleportTo(30.5 + i * 12, -60, 40.5);
					b.setHealth(b.getMaxHealth() * can[i]);
				}
			});
			s.runCommand("tp " + ad + " 10.5 -60 10.5 -45 0");
			int olu = s.computeOnServer(sv -> {
				Bot b = Botlar.hepsi().get(3);
				b.kill(b.level());
				return b.getId();
			});
			bekle(60, sv -> Mac.oluMu(Botlar.hepsi().get(3)));
			c.waitTicks(30); // minimap paketi (2 Hz)

			c.getInput().pressKey(o -> SampiyonlarClient.TUSLAR[3]);
			c.waitTicks(8);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.waitTicks(2);
			c.takeScreenshot(ekranOnEki + "portreler");
			List<Integer> idler = s.computeOnServer(sv -> Botlar.hepsi().stream().map(Bot::getId).toList());
			Set<Integer> yerler = new HashSet<>();
			for (int id : idler) {
				int[] m = c.computeOnClient(mc -> DostSecimEkrani.merkez(mc, id));
				if (m[0] >= 0) yerler.add(m[0]);
			}
			kontrol("dort takim arkadasinin portresi ayri yerde", yerler.size(), yerler.size() == 4);

			tikla(olu, InputConstants.MOUSE_BUTTON_LEFT);
			boolean oluSecildi = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
			kontrol("olu dost secilmez, ekran acik kalir", oluSecildi + "/" + acik(), !oluSecildi && acik());

			tikla(idler.get(2), InputConstants.MOUSE_BUTTON_RIGHT);
			int bedel = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[3]);
			kontrol("sag tik: vazgecildi, bekleme yok", bedel + "/" + acik(), bedel == 0 && !acik());

			c.getInput().pressKey(o -> SampiyonlarClient.TUSLAR[3]);
			c.waitTicks(8);
			tikla(idler.get(2), InputConstants.MOUSE_BUTTON_LEFT);
			boolean kanal = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
			kontrol("portresi tiklanan az canli dosta ulti", kanal + "/" + acik(), kanal && !acik());
			c.waitTicks(75);
			double d = s.computeOnServer(sv -> (double) oyuncu(sv).distanceTo(Botlar.hepsi().get(2)));
			kontrol("tiklanan dostun (oburlerinin degil) yanina indi", d, d < 5);
			s.runOnServer(Mac::iptal);
		}
		bitir("Dost secimi");
	}

	private void tikla(int varlik, int dugme) {
		int[] m = c.computeOnClient(mc -> DostSecimEkrani.merkez(mc, varlik));
		c.getInput().setCursorPos(m[0], m[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(dugme);
		c.waitTicks(4);
	}

	private boolean acik() {
		return c.computeOnClient(mc -> mc.gui.screen() instanceof DostSecimEkrani);
	}
}
