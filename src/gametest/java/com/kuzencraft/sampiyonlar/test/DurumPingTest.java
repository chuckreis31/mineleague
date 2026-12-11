package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.DukkanEkrani;
import com.kuzencraft.sampiyonlar.client.PingIstemci;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.efekt.MenzilHalkasi;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Pingler;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * B12 (Durum pingleri ve 4 yeni taktiksel ping + 10 dilimli radyal menü):
 * <ul>
 *   <li>Radyal menü 10 dilimlidir ve indeks 0 {@link Pingler#TEHLIKE} kalır.</li>
 *   <li>4 yeni taktiksel ping (İttir, Hepsi gir, Görüş yok, Görüş temizlendi) takıma gider, rakibe gitmez.</li>
 *   <li>Ping basılıyken 1–4, F/G, B, H, K ve Dükkânda Alt+Sol tık sunucu yetkili durum pingi yollar, eylemleri tetiklemez.</li>
 * </ul>
 */
@Katman(Katman.HIZLI)
public class DurumPingTest extends TestTabani {
	private static final List<String> SOHBET = Collections.synchronizedList(new ArrayList<>());
	private static boolean dinleniyor;

	public DurumPingTest() {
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
		SOHBET.clear();

		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> {
				ModNetworking.sec(oyuncu(sv), "kasif");
				AbilityManager.durum(oyuncu(sv)).statlar.macBasi();
				Pingler.sifirla();
			});
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);

			// --- 1. 10 dilimli radyal menü + indeks 0 = TEHLIKE ---
			kontrol("radyal menu 10 dilim", PingIstemci.DILIM.length, PingIstemci.DILIM.length == 10);
			kontrol("indeks 0 = TEHLIKE", PingIstemci.DILIM[0], PingIstemci.DILIM[0] == Pingler.TEHLIKE);

			s.runCommand("tp @p 0.5 -60 0.5 0 20");
			c.waitTicks(2);
			c.runOnClient(mc -> mc.mouseHandler.grabMouse());
			c.waitTicks(2);
			c.getInput().moveCursor(1, 0);
			c.waitTicks(2);
			c.getInput().holdKey(SampiyonlarClient.PING_TUSU);
			c.waitTicks(6);
			c.getInput().moveCursor(120, -160);
			c.waitTicks(3);
			boolean acik = c.computeOnClient(mc -> PingIstemci.menuAcik());
			kontrol("radyal menu acildi", acik ? 1 : 0, acik);
			c.takeScreenshot("durumping-radyal");

			// Ping basılıyken 1 (yetenek: öğrenilmedi)
			SOHBET.clear();
			c.getInput().pressKey(SampiyonlarClient.TUSLAR[0]);
			c.waitTicks(3);
			kontrol("ping+1: yetenek ogrenilmedi satiri", sohbette("Öğrenilmedi") || sohbette("Not learned") ? 1 : 0,
					sohbette("Öğrenilmedi") || sohbette("Not learned"));

			// Yetenek 1 öğren + beklemede iken Ping+1
			s.runOnServer(sv -> {
				var st = AbilityManager.durum(oyuncu(sv)).statlar;
				com.kuzencraft.sampiyonlar.stat.StatMotoru.dereceArtir(oyuncu(sv), st, 0);
				AbilityManager.durum(oyuncu(sv)).sayaclar[0] = 100;
			});
			c.waitTicks(2);
			SOHBET.clear();
			c.getInput().pressKey(SampiyonlarClient.TUSLAR[0]);
			c.waitTicks(3);
			kontrol("ping+1: sunucu bekleme suresi (5 sn)", sohbette("5") ? 1 : 0, sohbette("5"));
			int kalSayac = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[0]);
			kontrol("ping+1: yetenek atilmadi", kalSayac, kalSayac <= 100 && kalSayac > 0);

			// Birleşim düzeltmesi 5: yetenek HAZIRKEN ping + yetenek tuşu → durum pingi gider, yetenek paketi gitmez
			// (Göstergeli atışta tuş bırakılınca, Hızlı atışta basılınca atılırdı)
			for (boolean hizli : new boolean[] {false, true}) {
				s.runOnServer(sv -> {
					AbilityManager.durum(oyuncu(sv)).sayaclar[0] = 0;
					Pingler.sifirla();
				});
				c.runOnClient(mc -> SampiyonlarClient.hizliAtis = hizli);
				c.waitTicks(4);
				SOHBET.clear();
				int paketOnce = c.computeOnClient(mc -> SampiyonlarClient.yetenekPaketi);
				c.getInput().pressKey(SampiyonlarClient.TUSLAR[0]);
				c.waitTicks(5);
				int paketSonra = c.computeOnClient(mc -> SampiyonlarClient.yetenekPaketi);
				int sayac = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[0]);
				boolean hazirSatiri = sohbette("Hazır") || sohbette("Ready");
				kontrol("(birlesim 5) ping+1 yetenek hazirken, " + (hizli ? "hizli" : "gostergeli") + " atis: durum pingi gitti, yetenek paketi gitmedi",
						paketSonra - paketOnce, hazirSatiri && paketSonra == paketOnce && sayac == 0);
			}
			c.runOnClient(mc -> SampiyonlarClient.hizliAtis = false);
			c.waitTicks(3);

			// Ping+F (büyü), Ping+B (can/mana), Ping+H (hedef eşya), Ping+K (obje)
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				SihirdarBuyuleri.sec(p, 0, "sicrama");
				SihirdarBuyuleri.beklemeSifirla(p);
				Dukkan.hedefSec(p, "uzun_kilic");
				Mac.istatistik(p).altin = 100;
			});
			c.waitTicks(3);
			boolean halka0 = c.computeOnClient(mc -> MenzilHalkasi.acik);
			SOHBET.clear();
			c.getInput().pressKey(SampiyonlarClient.BUYU_TUSLARI[0]);
			c.waitTicks(2);
			c.getInput().pressKey(SampiyonlarClient.GERI_CAGIR_TUSU);
			c.waitTicks(2);
			c.getInput().pressKey(SampiyonlarClient.HEDEF_TUSU);
			c.waitTicks(2);
			c.getInput().pressKey(SampiyonlarClient.MENZIL_TUSU);
			c.waitTicks(4);
			c.getInput().releaseKey(SampiyonlarClient.PING_TUSU);
			c.runOnClient(mc -> mc.mouseHandler.releaseMouse());
			c.waitTicks(3);

			boolean buyuHazir = sohbette("Hazır") || sohbette("Ready");
			boolean canSatiri = sohbette("%100") || sohbette("100%");
			int eksikBeklenen = LolVeri.esya("uzun_kilic").get("altin").getAsInt() - 100;
			boolean esyaEksik = sohbette(String.valueOf(eksikBeklenen));
			boolean objeSatiri = sohbette("Ejderha") || sohbette("Dragon");
			boolean halkaAyni = c.computeOnClient(mc -> MenzilHalkasi.acik) == halka0;
			long buyuBekleme = s.computeOnServer(sv -> SihirdarBuyuleri.kalanTick(oyuncu(sv), 0));
			kontrol("ping+F/B/H/K durum satirlari",
					buyuHazir && canSatiri && esyaEksik && objeSatiri ? 1 : 0,
					buyuHazir && canSatiri && esyaEksik && objeSatiri);
			kontrol("ping+F/K buyuyu atip halkayi degistirmedi", halkaAyni && buyuBekleme == 0 ? 1 : 0, halkaAyni && buyuBekleme == 0);

			// --- 2. 4 yeni taktiksel ping + rakip izolasyonu ---
			s.runOnServer(sv -> Pingler.sifirla());
			SOHBET.clear();
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Pingler.gonder(p, Pingler.ITTIR, p.position(), -1);
				Pingler.gonder(p, Pingler.HEPSI_GIR, p.position(), -1);
				Pingler.gonder(p, Pingler.GORUS_YOK, p.position(), -1);
				Pingler.gonder(p, Pingler.GORUS_TEMIZLENDI, p.position(), -1);
			});
			c.waitTicks(3);
			boolean dortPing = (sohbette("İttir") || sohbette("Push"))
					&& (sohbette("Hepsi gir") || sohbette("All in"))
					&& (sohbette("Görüş yok") || sohbette("No vision"))
					&& (sohbette("Görüş temizlendi") || sohbette("Vision cleared"));
			kontrol("4 yeni taktiksel ping sohbete geldi", dortPing ? 1 : 0, dortPing);

			// Rakibin durum pingi bize gelmez
			SOHBET.clear();
			s.runOnServer(sv -> {
				Bot rakip = new Bot(sv.overworld(), new GameProfile(UUID.nameUUIDFromBytes("KirmiziBot".getBytes()), "KirmiziBot"));
				rakip.snapTo(60, -60, 60, 0, 0);
				Takimlar.katil(rakip, Takimlar.KIRMIZI);
				Mac.testSatiri(rakip.getUUID(), Takimlar.KIRMIZI, "KirmiziBot", "");
				Pingler.durumPingi(rakip, 4, 0, "");
			});
			c.waitTicks(3);
			kontrol("rakip durum pingi bize gelmedi", SOHBET.size(), SOHBET.isEmpty());

			// --- 3. Dükkân Alt + Sol tık eşya altın pingi ---
			s.runOnServer(sv -> Pingler.sifirla());
			SOHBET.clear();
			c.getInput().pressKey(SampiyonlarClient.DUKKAN_TUSU);
			c.waitFor(mc -> mc.gui.screen() instanceof DukkanEkrani, 20);
			c.waitTicks(2);
			c.runOnClient(mc -> DukkanEkrani.sekmeSec(mc, DukkanEkrani.TUM));
			c.waitTicks(2);
			int[] esyaKonum = c.computeOnClient(mc -> DukkanEkrani.konum(mc, "uzun_kilic"));
			int altinOnce = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			c.getInput().holdKey(SampiyonlarClient.KENDINE_TUSU);
			c.waitTicks(1);
			c.getInput().setCursorPos(esyaKonum[0], esyaKonum[1]);
			c.waitTicks(1);
			c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(3);
			c.getInput().releaseKey(SampiyonlarClient.KENDINE_TUSU);
			c.waitTicks(3);
			int altinSonra = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			kontrol("Dukkan Alt+Sol tik: esya altin pingi gitti, satin almadi",
					sohbette(String.valueOf(eksikBeklenen)) && altinOnce == altinSonra ? 1 : 0,
					sohbette(String.valueOf(eksikBeklenen)) && altinOnce == altinSonra);
			c.runOnClient(mc -> mc.gui.setScreen(null));

			s.runOnServer(Mac::iptal);
		}
		bitir("Durum pingi");
	}

	private static boolean sohbette(String parca) {
		synchronized (SOHBET) {
			for (String s : SOHBET) if (s.contains(parca)) return true;
		}
		return false;
	}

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
