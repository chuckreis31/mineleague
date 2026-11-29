package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.OlumErtele;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;

/**
 * Bot Ağıt Hortlağı ultisini atar (22 Kasım geri bildirimi #14: "hiç ulti atmıyor"; gerçek bot zekâsıyla): güvendeyken
 * haritanın öbür yanında görünen, ölecek rakibe; sisteki rakibe ve dibinde rakip varken (hayattayken) atmaz; hortlakken
 * hemen atar. Kanal boyunca yerinde durur.
 */
public class BotAgitTest extends TestTabani {
	private String ad;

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
				n.kirmizi = new VadiNoktalari.Us(150.5, -60, 150.5, 90);
				VadiNoktalari.kaydet(sv, n);
			});
			ad = gercekAd(s);
			s.runCommand("execute as " + ad + " run vadi katil kirmizi");
			s.runCommand("vadi bot ekle mavi agit_hortlagi zor");
			s.runCommand("vadi bot ekle kirmizi tas_dev zor");
			c.waitTicks(3);
			String hata = s.computeOnServer(Mac::baslat);
			for (int t = 0; t < 400 && s.computeOnServer(sv -> Mac.asama()) != Mac.Asama.OYUN; t += 5) {
				s.runOnServer(sv -> Mac.secimSayaci(2));
				c.waitTicks(5);
			}
			kontrol("mac basladi", String.valueOf(hata), s.computeOnServer(sv -> Mac.asama()) == Mac.Asama.OYUN);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> {
				// seçim süresi dolunca rastgele atanabilir: ikisini de sabitle
				AbilityManager.sampiyonSec(karthus(sv), ChampionRegistry.get("agit_hortlagi"));
				AbilityManager.sampiyonSec(oyuncu(sv), ChampionRegistry.get("kasif")); // kalkan pasifi olmayan rakip (Taş Dev ultiyi emiyordu)
			});

			kur(false, false, 1);
			kontrol("saglam rakibe ulti harcamaz", basla(40), basla(0) < 0);

			kur(false, false, 0.1F);
			kontrol("sisteki az canli rakibi bilmez, atmaz", basla(40), basla(0) < 0);

			kur(true, true, 0.1F);
			kontrol("dibinde rakip varken kanala girmez", basla(30), basla(0) < 0);

			kur(true, false, 0.1F);
			int t = basla(80);
			double[] yer = s.computeOnServer(sv -> new double[] {karthus(sv).getX(), karthus(sv).getZ()});
			c.waitTicks(40);
			double kayma = s.computeOnServer(sv -> Math.hypot(karthus(sv).getX() - yer[0], karthus(sv).getZ() - yer[1]));
			kontrol("guvendeyken uzaktaki gorunen, olecek rakibe ulti", t, t >= 0);
			kontrol("kanal boyunca yerinde durur", kayma, t >= 0 && kayma < 1);
			int oldu = bekle(60, sv -> Mac.oluMu(oyuncu(sv)));
			kontrol("ulti haritanin obur yanindaki rakibi oldurdu", oldu, oldu >= 0);
			bekle(1200, sv -> !Mac.oluMu(oyuncu(sv)));

			kur(false, false, 1); // sisteki sağlam rakip: hortlakken bedava, yine atar
			s.runOnServer(sv -> karthus(sv).kill(karthus(sv).level()));
			c.waitTicks(1);
			boolean hortlak = s.computeOnServer(sv -> OlumErtele.aktif(karthus(sv)));
			int h = basla(40);
			kontrol("hortlakken hemen ulti", hortlak + "/" + h, hortlak && h >= 0);
			float once = s.computeOnServer(sv -> oyuncu(sv).getHealth());
			int vurdu = bekle(80, sv -> oyuncu(sv).getHealth() < once - 20);
			kontrol("hortlagin ultisi olmeden once bitti ve vurdu", vurdu, vurdu >= 0);
			s.runOnServer(Mac::iptal);
		}
		bitir("Bot Agit");
	}

	private static Bot karthus(MinecraftServer sv) {
		return Botlar.hepsi().get(0);
	}

	/** @return ultinin kanalı kaç tick içinde başladı (-1 = başlamadı) */
	private int basla(int sinir) {
		return bekle(sinir, sv -> Kanal.aktif(karthus(sv)) && AbilityManager.durum(karthus(sv)).sayaclar[3] > 0);
	}

	/**
	 * Ağıt Hortlağı (40, 40)'ta, oyuncu (rakip) 100 blok ötede {@code can} oranında.
	 *
	 * @param gorunur oyuncunun yanında Karthus'un takımının minyonu var
	 * @param dipte   kırmızı bot Karthus'un 6 blok yanında
	 */
	private void kur(boolean gorunur, boolean dipte, float can) {
		s.runOnServer(sv -> {
			Bot k = karthus(sv), r = Botlar.hepsi().get(1);
			k.zeka().elle = r.zeka().elle = true;
			k.zeka().elleYuru(null, 1, null);
			r.zeka().elleYuru(null, 1, null);
			Kanal.kes(k);
			Minyonlar.sifirla();
			k.teleportTo(40.5, -60, 40.5);
			r.teleportTo(dipte ? 46.5 : 130.5, -60, dipte ? 40.5 : 20.5);
			r.setHealth(r.getMaxHealth());
		});
		s.runCommand("tp " + ad + " 140.5 -60 40.5 90 0");
		s.runOnServer(sv -> {
			if (!gorunur) return;
			Minyon m = Minyonlar.dogur(sv, "mavi", "orta", Minyon.Tur.YAKIN, 600);
			m.snapTo(134.5, -60, 40.5, 0, 0);
			m.setNoAi(true);
		});
		c.waitTicks(15); // sis hesabı
		s.runOnServer(sv -> {
			Bot k = karthus(sv);
			k.setHealth(k.getMaxHealth());
			AbilityManager.sayaclariSifirla(k);
			var st = AbilityManager.durum(k).statlar;
			st.derece[3] = 1;
			st.mana = st.maxMana();
			oyuncu(sv).setAbsorptionAmount(0);
			oyuncu(sv).setHealth(Math.max(1, Math.min(can < 1 ? 80 : Float.MAX_VALUE, oyuncu(sv).getMaxHealth() * can)));
			k.zeka().elle = false;
		});
	}
}
