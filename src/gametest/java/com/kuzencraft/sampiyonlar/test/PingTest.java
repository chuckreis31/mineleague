package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.PingIstemci;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Pingler;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Ping sistemi (mac.Pingler + client.PingIstemci): kendi ve dost pingi gelir (dünya simgesi + minimap kaydı + sohbet),
 * rakibin pingi gelmez, takımsız oyuncu ping atamaz, spam sınırı (5 sn'de 6) ve süre dolunca yeniden açılması, rakip birime
 * genel ping "Saldır" olur, sisteki birim işaretlenemez (yalnız yer). Gerçek tuş akışı GostergeTest'te.
 * Düz dünya, maç: mavi üs (0.5, 0.5), kırmızı üs (60.5, 60.5); oyuncu mavi, Kaşif.
 */
public class PingTest extends TestTabani {
	public PingTest() {
		bicim = "%.0f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		if (!dinleniyor) {
			dinleniyor = true;
			net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((m, ustte) -> {
				if (!ustte) SOHBET.add(m.getString());
			});
		}
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});

			// --- Takımsız: ping atılamaz ---
			String hata = s.computeOnServer(sv -> Pingler.gonder(oyuncu(sv), Pingler.GENEL, oyuncu(sv).position(), -1));
			kontrol("takimsiz oyuncu ping atamaz", hata == null ? 0 : 1, hata != null && hata.contains("takimsiz"));

			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @p -30 -60 -30 180 20");
			c.waitTicks(10);

			// --- Kendi pingi: dünya + minimap kaydı + sohbet ---
			int once = alinan();
			Vec3 yer = new Vec3(-30, -60, -36);
			hata = s.computeOnServer(sv -> Pingler.gonder(oyuncu(sv), Pingler.TEHLIKE, yer, -1));
			c.waitTicks(3);
			kontrol("kendi pingi kabul", hata == null ? 1 : 0, hata == null);
			kontrol("kendi pingi bana geldi", alinan() - once, alinan() - once == 1);
			boolean kayit = c.computeOnClient(mc -> PingIstemci.aktifler().stream()
					.anyMatch(p -> p.tur() == Pingler.TEHLIKE && p.p().distanceTo(yer) < 0.1));
			kontrol("minimap kaydi (tehlike, dogru yer)", kayit ? 1 : 0, kayit);
			boolean sohbet = c.computeOnClient(mc -> sohbetteVar(mc, "Tehlike") || sohbetteVar(mc, "Danger"));
			kontrol("sohbette 'Tehlike' satiri", sohbet ? 1 : 0, sohbet);
			c.takeScreenshot("ping-dunya");

			// --- Dost (mavi bot) pingi gelir, rakip (kırmızı bot) pingi gelmez ---
			once = alinan();
			s.runOnServer(sv -> Pingler.gonder(bot(sv, "MaviDost", Takimlar.MAVI), Pingler.GELIYORUM, new Vec3(-28, -60, -34), -1));
			c.waitTicks(3);
			kontrol("dost pingi geldi", alinan() - once, alinan() - once == 1);
			once = alinan();
			s.runOnServer(sv -> Pingler.gonder(bot(sv, "KirmiziRakip", Takimlar.KIRMIZI), Pingler.KAYIP, new Vec3(-28, -60, -34), -1));
			c.waitTicks(3);
			kontrol("rakip pingi gelmedi", alinan() - once, alinan() == once);
			boolean rakipAlici = s.computeOnServer(sv -> Pingler.alicilar(sv, Takimlar.KIRMIZI).contains(oyuncu(sv)));
			kontrol("rakip takim alicilarinda ben yokum", rakipAlici ? 1 : 0, !rakipAlici);

			// --- Rakip birime genel ping: "Saldır" + birimi izler; sisteki uzak birim işaretlenemez ---
			int[] kuklalar = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				Kukla yakin = Kukla.koy(l, new Vec3(-30, -60, -38), 0, Takimlar.KIRMIZI, false);
				Kukla uzak = Kukla.koy(l, new Vec3(-75.5, -60, -45.5), 0, Takimlar.KIRMIZI, false);
				return new int[] {yakin.getId(), uzak.getId()};
			});
			c.waitTicks(15);
			Pingler.sifirla();
			boolean gizli = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.mac.Sis.istemcidenGizle(oyuncu(sv), sv.overworld().getEntity(kuklalar[1])));
			kontrol("on kosul: uzak kukla sisten gizli", gizli ? 1 : 0, gizli);
			once = alinan();
			s.runOnServer(sv -> Pingler.gonder(oyuncu(sv), Pingler.GENEL, Vec3.ZERO, kuklalar[0]));
			c.waitTicks(3);
			boolean saldir = c.computeOnClient(mc -> PingIstemci.aktifler().stream()
					.anyMatch(p -> p.tur() == Pingler.SALDIR && p.hedef() == kuklalar[0]));
			kontrol("rakip birime genel ping = Saldir (birimi izler)", saldir ? 1 : 0, saldir);
			boolean sohbetHedef = c.computeOnClient(mc -> sohbetteVar(mc, "kukla") || sohbetteVar(mc, "dummy"));
			kontrol("sohbette hedefin adi", sohbetHedef ? 1 : 0, sohbetHedef);
			c.takeScreenshot("ping-saldir");
			s.runOnServer(sv -> Pingler.gonder(oyuncu(sv), Pingler.GENEL, new Vec3(-75.5, -60, -44.5), kuklalar[1]));
			c.waitTicks(3);
			boolean sisteHedef = c.computeOnClient(mc -> PingIstemci.aktifler().stream().anyMatch(p -> p.hedef() == kuklalar[1]));
			boolean sisteYer = c.computeOnClient(mc -> PingIstemci.aktifler().stream()
					.anyMatch(p -> p.tur() == Pingler.GENEL && p.hedef() == -1 && p.p().x < -70));
			kontrol("sisteki birim isaretlenemez (yalniz yer)", sisteHedef ? 1 : 0, !sisteHedef && sisteYer);

			// --- Spam sınırı: 5 sn'de 6 ping, 7.si reddedilir; süre dolunca yeniden ---
			Pingler.sifirla();
			int[] sonuc = s.computeOnServer(sv -> {
				int ok = 0;
				String son = null;
				for (int i = 0; i < Pingler.SINIR + 1; i++) {
					son = Pingler.gonder(oyuncu(sv), Pingler.YARDIM, oyuncu(sv).position(), -1);
					if (son == null) ok++;
				}
				return new int[] {ok, son != null && son.contains("spam") ? 1 : 0};
			});
			kontrol("spam: ilk " + Pingler.SINIR + " kabul", sonuc[0], sonuc[0] == Pingler.SINIR);
			kontrol("spam: fazlasi reddedildi", sonuc[1], sonuc[1] == 1);
			c.waitTicks(Pingler.PENCERE + 2);
			String yeniden = s.computeOnServer(sv -> Pingler.gonder(oyuncu(sv), Pingler.YARDIM, oyuncu(sv).position(), -1));
			kontrol("spam: sure dolunca yeniden ping", yeniden == null ? 1 : 0, yeniden == null);

			// --- Ping süresi dolunca minimapten kalkar ---
			c.waitTicks(PingIstemci.SURE + 5);
			int kalan = c.computeOnClient(mc -> PingIstemci.aktifler().size());
			kontrol("sure dolunca pingler kalkti", kalan, kalan == 0);

			s.runOnServer(sv -> Kukla.temizle(sv));
			s.runOnServer(Mac::iptal);
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Ping testleri başarısız: " + hatalar);
	}

	private int alinan() {
		return c.computeOnClient(mc -> PingIstemci.alinan);
	}

	/** İstemcinin aldığı sistem mesajları (sohbet satırları). */
	private static final List<String> SOHBET = java.util.Collections.synchronizedList(new ArrayList<>());
	private static boolean dinleniyor;

	private static boolean sohbetteVar(net.minecraft.client.Minecraft mc, String parca) {
		synchronized (SOHBET) {
			for (String m : SOHBET) if (m.contains(parca)) return true;
		}
		return false;
	}

	private ServerPlayer bot(MinecraftServer sv, String ad, String takim) {
		Bot b = new Bot(sv.overworld(), new GameProfile(UUID.nameUUIDFromBytes(ad.getBytes()), ad));
		b.snapTo(-30, -60, -30, 0, 0);
		Takimlar.katil(b, takim);
		Mac.testSatiri(b.getUUID(), takim, ad, ""); // maç kadrosuna da: ping yalnız kadrodakilere gider (M1)
		return b;
	}

	/** Fabric'in FakePlayer'ı takımda görünmez (getTeam hep null); takımı skor tablosundan okusun (KuleTest'teki gibi). */
	private static final class Bot extends net.fabricmc.fabric.api.entity.FakePlayer {
		Bot(ServerLevel level, GameProfile profil) {
			super(level, profil);
		}

		@Override
		public net.minecraft.world.scores.PlayerTeam getTeam() {
			return level().getScoreboard().getPlayersTeam(getScoreboardName());
		}
	}
}
