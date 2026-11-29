package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.client.OlumOzetiHud;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.OlumOzeti;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.OlumOzetiPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ölüm özeti (Death Recap): maçta sahte bir rakip şampiyon (Taş Dev) yetenek (Q, büyü), normal vuruş (fiziksel) ve ek
 * hasar (gerçek) vurur, dört minyon vurur (özette tek satır), oyuncunun kalkanı bir kısmını emer, son vuruşu kule yapar. Ölen oyuncunun
 * istemcisine gelen özet: kaynaklar, yetenek satırları, türler, toplam (= can + kalkan), kalkan, son vuruş; panel
 * ekran görüntüsü; J tuşuyla kapanıp açılır.
 */
public class OlumOzetiTest extends TestTabani {
	public OlumOzetiTest() {
		super("OZET");
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				n.yapilar = new ArrayList<>(List.of(new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", 55.5, 0.5)));
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "golge_ustasi"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runOnServer(sv -> {
				for (VadiYapisi y : Yapilar.hepsi()) if (y instanceof Kule k) k.menzilAyarla(1); // kendi kendine ateş etmesin
			});
			s.runCommand("tp @p 20.5 -60 0.5 -90 0");
			c.waitTicks(10);

			// --- Hasarlar (sunucuda, aynı anda): her birinin gerçek kaybı ölçülür ---
			float[] r = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setHealth(p.getMaxHealth());
				float can = p.getHealth();
				FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(UUID.fromString("00000000-0000-0000-0000-0000000d0e57"), "OzetSahte"));
				kadroya(f, "kirmizi"); // maçta kadro dışı oyuncu karışamaz (Izleyiciler)
				AbilityManager.sampiyonSec(f, ChampionRegistry.get("tas_dev"));
				StatMotoru.uygula(f, AbilityManager.durum(f).statlar);
				Destek.kalkan(p, 120, 200);
				float kalkan = p.getAbsorptionAmount();
				// Q (büyü): yetenek kullanıldı → gecikmeli hasar da Q'ya yazılır
				OlumOzeti.yetenekKullanildi(f, 0);
				float q = Hasar.yetenek(f, p, 200, Hasar.Tur.BUYU);
				float oto = Hasar.ver(f, p, 120, Hasar.Tur.FIZIKSEL, true);
				float ek = Hasar.procHasar(f, p, 60, Hasar.Tur.GERCEK);
				// Dört minyon (iki tür) vurur: özette tek "Minyonlar ×4" kaynağı, tek temel saldırı satırı
				float mi = 0;
				for (int i = 0; i < 4; i++) {
					Minyon m = Minyonlar.dogur(sv, "kirmizi", "orta", i % 2 == 0 ? Minyon.Tur.YAKIN : Minyon.Tur.BUYUCU, 600);
					m.snapTo(22.5, -60, 0.5 + i, 90, 0);
					m.setNoAi(true);
					mi += Hasar.birimden(m, p, 40, false);
				}
				Kule k = null;
				for (VadiYapisi y : Yapilar.hepsi()) if (y instanceof Kule ku && y.takim().equals("kirmizi")) k = ku;
				Hasar.birimden(k, p, 100000, Hasar.Tur.FIZIKSEL);
				AbilityManager.sampiyonSec(f, null);
				kadroya(f, null);
				return new float[] {can, kalkan, q, oto, ek, mi};
			});
			System.out.printf("[OZET] can %.1f kalkan %.1f | Q %.1f oto %.1f ek %.1f minyon %.1f%n", r[0], r[1], r[2], r[3], r[4], r[5]);
			c.waitTicks(10);
			boolean izleyici = s.computeOnServer(sv -> oyuncu(sv).isSpectator() && Mac.oluMu(oyuncu(sv)));
			kontrol("kule oldurdu: izleyici (olu)", izleyici ? 1 : 0, izleyici);

			OlumOzetiPayload o = c.computeOnClient(mc -> OlumOzetiHud.ozet);
			kontrol("ozet istemciye geldi", o == null ? 0 : 1, o != null);
			if (o != null) {
				for (OlumOzetiPayload.Kaynak k : o.kaynaklar()) {
					System.out.printf("[OZET] kaynak %s tur %d sampiyon %s olduren %s toplam %.1f%n", k.ad().getString(), k.tur(), k.sampiyon(), k.olduren(), k.toplam());
					for (OlumOzetiPayload.Satir st : k.satirlar())
						System.out.printf("[OZET]    %s yuva %d tur %d miktar %.1f kalkan %.1f%n", st.ad().getString(), st.yuva(), st.tur(), st.miktar(), st.kalkan());
				}
				OlumOzetiPayload.Kaynak sampiyon = bul(o, OlumOzetiPayload.SAMPIYON), kule = bul(o, OlumOzetiPayload.KULE),
						minyon = bul(o, OlumOzetiPayload.MINYON);
				kontrol("3 kaynak: sampiyon, kule, minyon", o.kaynaklar().size(), o.kaynaklar().size() == 3 && sampiyon != null && kule != null && minyon != null);
				if (sampiyon != null && kule != null && minyon != null) {
					kontrol("sampiyon: Tas Dev portresi, adinda oyuncu adi", 0, "tas_dev".equals(sampiyon.sampiyon()) && sampiyon.ad().getString().contains("OzetSahte"));
					OlumOzetiPayload.Satir sq = satir(sampiyon, 0), so = satir(sampiyon, OlumOzetiPayload.OTOMATIK), se = satir(sampiyon, OlumOzetiPayload.EK);
					kontrol("sampiyon satirlari: Q buyu, normal vurus fiziksel, ek gercek", sampiyon.satirlar().size(),
							sq != null && sq.tur() == OlumOzetiPayload.BUYU && so != null && so.tur() == OlumOzetiPayload.FIZIKSEL
									&& se != null && se.tur() == OlumOzetiPayload.GERCEK);
					if (sq != null && so != null && se != null) {
						kontrol("Q miktari = verilen kayip", sq.miktar(), Math.abs(sq.miktar() - r[2]) < 0.6);
						kontrol("normal vurus miktari = verilen kayip", so.miktar(), Math.abs(so.miktar() - r[3]) < 0.6);
						kontrol("ek hasar miktari = verilen kayip", se.miktar(), Math.abs(se.miktar() - r[4]) < 0.6);
						kontrol("Q satirinin adi yetenek adi", 0, !sq.ad().getString().isBlank());
					}
					kontrol("minyon miktari = verilen kayip, fiziksel", minyon.toplam(), Math.abs(minyon.toplam() - r[5]) < 0.6
							&& minyon.satirlar().getFirst().tur() == OlumOzetiPayload.FIZIKSEL);
					kontrol("dort minyon tek kaynak, adinda x4, tek satir", minyon.satirlar().size(),
							minyon.ad().getString().contains("4") && minyon.satirlar().size() == 1);
					kontrol("son vurus kulede (yalniz kule olduren)", 0, kule.olduren() && !sampiyon.olduren() && !minyon.olduren());
				}
				kontrol("toplam = can + kalkan", o.toplam(), Math.abs(o.toplam() - (r[0] + r[1])) < 1.5);
				kontrol("kalkanin emdigi = verilen kalkan", o.kalkan(), Math.abs(o.kalkan() - r[1]) < 1);
				float turToplam = o.tur(0) + o.tur(1) + o.tur(2);
				kontrol("turler toplami = toplam", turToplam, Math.abs(turToplam - o.toplam()) < 0.5);
			}
			boolean gorunur = c.computeOnClient(mc -> OlumOzetiHud.gorunur() && OlumOzetiHud.acik);
			kontrol("panel olum ekraninda acik (varsayilan)", gorunur ? 1 : 0, gorunur);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.waitTicks(30); // başlık sönsün
			c.takeScreenshot("olum-ozeti");
			c.getInput().pressKey(o2 -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.OZET_TUSU);
			c.waitTicks(3);
			boolean kapali = c.computeOnClient(mc -> !OlumOzetiHud.acik);
			kontrol("J tusu paneli kapatti", kapali ? 1 : 0, kapali);
			c.takeScreenshot("olum-ozeti-kapali");
			c.getInput().pressKey(o2 -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.OZET_TUSU);
			c.waitTicks(3);
			boolean yineAcik = c.computeOnClient(mc -> OlumOzetiHud.acik);
			kontrol("J tusu paneli yeniden acti", yineAcik ? 1 : 0, yineAcik);

			// Doğunca panel kaybolur
			int sure = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).oluSure);
			c.waitTicks(sure + 30);
			String tani = c.computeOnClient(mc -> "oluSn=" + com.kuzencraft.sampiyonlar.client.MacHud.durum.oluSn() + " asama="
					+ com.kuzencraft.sampiyonlar.client.MacHud.durum.asama() + " izleyici=" + mc.player.isSpectator());
			System.out.println("[OZET] dogma sonrasi: sure " + sure + " " + tani);
			boolean gitti = c.computeOnClient(mc -> !OlumOzetiHud.gorunur());
			kontrol("dogunca panel gizlendi", gitti ? 1 : 0, gitti);

			s.runOnServer(Mac::iptal);
			s.runOnServer(sv -> Minyonlar.sifirla());
			Minyonlar.dalgalarKapali = false;
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Ölüm özeti testleri başarısız: " + hatalar);
	}

	private static OlumOzetiPayload.Kaynak bul(OlumOzetiPayload o, int tur) {
		for (OlumOzetiPayload.Kaynak k : o.kaynaklar()) if (k.tur() == tur) return k;
		return null;
	}

	private static OlumOzetiPayload.Satir satir(OlumOzetiPayload.Kaynak k, int yuva) {
		for (OlumOzetiPayload.Satir st : k.satirlar()) if (st.yuva() == yuva) return st;
		return null;
	}
}
