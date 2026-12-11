package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.EjderRuhu;
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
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
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Ejderha Ruhu ve Kadim Ejderha: tür sırası (ilk ikisi farklı, 3. harita türü, sonrakiler aynı), 4. ejderhada haritanın
 * türünde ruh, ardından Kadim (6 dk, en az 13. seviye), Kadim ödülü ve Ejderha Yönü (yanma, %20 altı infaz), altı ruhun
 * etkileri (minyonlar üzerinde). Düz dünya.
 */
public class RuhTest extends TestTabani {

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
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -45);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 135);
				n.ejderCukuru = new VadiNoktalari.Us(40.5, -60, -30.5, 0);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);

			// --- Tür sırası (3 kez dene) ---
			boolean sira = s.computeOnServer(sv -> {
				boolean hep = true;
				for (int deneme = 0; deneme < 3; deneme++) {
					Epikler.elementSirasiSifirla();
					List<String> l = new ArrayList<>();
					for (int i = 0; i < 6; i++) {
						String e = Epikler.sonrakiElementSec(sv);
						Epikler.cikti(e);
						l.add(e);
					}
					System.out.println("[RUH] sira: " + l);
					hep &= !l.get(0).equals(l.get(1)) && !l.get(2).equals(l.get(0)) && !l.get(2).equals(l.get(1))
							&& l.get(3).equals(l.get(2)) && l.get(5).equals(l.get(2)) && l.get(2).equals(Epikler.haritaElementi());
				}
				Epikler.elementSirasiSifirla();
				return hep;
			});
			kontrol("sira: ilk ikisi farkli, 3. harita turu, sonrakiler ayni", sira ? 1 : 0, sira);

			// --- 4 ejderha → haritanın türünde ruh, sonra 6 dk'da Kadim ---
			s.runCommand("tp @p 40.5 -60 -24.5 180 0");
			for (int i = 0; i < 4; i++) {
				s.runOnServer(sv -> Mac.oyunSuresiAyarla(Math.max(Mac.oyunSuresi(), Epikler.ejderDogacak())));
				c.waitTicks(3);
				s.runOnServer(sv -> {
					EpikCanavar e = Epikler.ejder();
					e.setHealth(1);
					Hasar.ver(oyuncu(sv), e, 100, Hasar.Tur.FIZIKSEL, true);
				});
				c.waitTicks(2);
			}
			String[] ruh = s.computeOnServer(sv -> new String[] {String.valueOf(Epikler.ruh("mavi")), String.valueOf(Epikler.haritaElementi()),
					String.valueOf(Epikler.kadimSirasi()), String.valueOf(Epikler.ejderDogacak() - Mac.oyunSuresi())});
			System.out.println("[RUH] ruh " + ruh[0] + " harita " + ruh[1]);
			kontrol("4. ejderha: haritanin turunde ruh", 0, ruh[0].equals(ruh[1]) && !ruh[0].equals("null"));
			String bolge = s.computeOnServer(sv -> String.valueOf(com.kuzencraft.sampiyonlar.mac.EjderBolgesi.element()));
			kontrol("harita ejderha bolgesine donustu (" + bolge + ")", 0, bolge.equals(ruh[1]));
			kontrol("ruhtan sonra kadim siradaki, 6 dk sonra", Double.parseDouble(ruh[3]), ruh[2].equals("true") && Math.abs(Double.parseDouble(ruh[3]) - 7200) <= 2);
			s.runOnServer(sv -> Mac.oyunSuresiAyarla(Epikler.ejderDogacak()));
			c.waitTicks(3);
			double[] kadim = s.computeOnServer(sv -> {
				EpikCanavar e = Epikler.ejder();
				return e == null ? new double[] {0, 0} : new double[] {e.kadim() ? 1 : 0, e.getMaxHealth()};
			});
			kontrol("kadim ejderha dogdu, seviye 13 cani 17796.25", kadim[1], kadim[0] == 1 && Math.abs(kadim[1] - 17796.25) < 0.5);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			s.runCommand("tp @p 40.5 -56 -15.5 180 12");
			c.waitTicks(20);
			c.takeScreenshot("ruh-kadim-ejderha");
			s.runCommand("tp @p 40.5 -60 -24.5 180 0");
			c.waitTicks(3);
			double[] yon = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				int a0 = Mac.istatistik(p).altin;
				EpikCanavar e = Epikler.ejder();
				e.setHealth(1);
				Hasar.ver(p, e, 100, Hasar.Tur.FIZIKSEL, true);
				return new double[] {Mac.istatistik(p).altin - a0, Epikler.yonVar(p) ? 1 : 0};
			});
			kontrol("kadim: +250 altin, Ejderha Yonu", yon[0], yon[0] == 250 && yon[1] == 1);

			// --- Ejderha Yönü: sahte kırmızı şampiyona vuruş → 3 vuruşluk yanma; canı %20 altındaysa infaz bekler ---
			double[] sahte = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(UUID.fromString("00000000-0000-0000-0000-00000000cafe"), "KirmiziSahte2"));
				kadroya(f, "kirmizi"); // maçta kadro dışı oyuncu karışamaz (Izleyiciler)
				AbilityManager.sampiyonSec(f, ChampionRegistry.get("tas_dev"));
				StatMotoru.uygula(f, AbilityManager.durum(f).statlar);
				EjderRuhu.hasarVerdi(p, f, 10);
				double[] yanma = EjderRuhu.yanma(f);
				boolean infazOnce = EjderRuhu.infazBekliyor(f);
				f.setHealth(f.getMaxHealth() * 0.15F);
				EjderRuhu.hasarVerdi(p, f, 10);
				boolean infaz = EjderRuhu.infazBekliyor(f);
				AbilityManager.sampiyonSec(f, null);
				kadroya(f, null);
				return new double[] {yanma[0], yanma[1], infazOnce ? 1 : 0, infaz ? 1 : 0};
			});
			// Oyun saati ~26-27. dk: 25. dk 25, 45. dk 75 → ~27-29
			kontrol("yon: 3 vurusluk yanma (dakikaya gore 25-75)", sahte[1], sahte[0] == 3 && sahte[1] >= 25 && sahte[1] <= 35);
			kontrol("yon: %20 ustunde infaz yok, altinda infaz bekliyor", sahte[3], sahte[2] == 0 && sahte[3] == 1);

			// --- Ruh etkileri minyonlar üzerinde ---
			double[] cehennem = ruhDene("cehennem", (sv, p, m1, m2) -> {
				Statlar st = AbilityManager.durum(p).statlar;
				double beklenen = 100 + 0.225 * st.bonusAd() + 0.135 * st.ap() + 0.0275 * st.bonusCan();
				double c2 = m2.getHealth();
				Hasar.ver(p, m1, 10, Hasar.Tur.FIZIKSEL, true);
				return new double[] {c2 - m2.getHealth(), beklenen};
			});
			kontrol("cehennem ruhu: patlama yandaki minyona da (100 + oranlar)", cehennem[0], Math.abs(cehennem[0] - cehennem[1]) < 0.5);
			double[] hextech = ruhDene("hextech", (sv, p, m1, m2) -> {
				Statlar st = AbilityManager.durum(p).statlar;
				double beklenen = LolVeri.seviyeArasi(25, 52.94, st.seviye);
				double c2 = m2.getHealth();
				Hasar.ver(p, m1, 10, Hasar.Tur.FIZIKSEL, true);
				boolean yavas = !m2.getAttribute(Attributes.MOVEMENT_SPEED).getModifiers().isEmpty();
				return new double[] {c2 - m2.getHealth(), beklenen, yavas ? 1 : 0};
			});
			kontrol("hextech ruhu: simsek zincirle sicradi ve yavaslatti", hextech[0], Math.abs(hextech[0] - hextech[1]) < 0.5 && hextech[2] == 1);
			double[] kimya = ruhDene("kimya", (sv, p, m1, m2) -> {
				p.setHealth(p.getMaxHealth() * 0.4F);
				return new double[] {Hasar.sonMiktar(p, m1, 100, Hasar.Tur.BUYU), Hasar.sonMiktar(p, m1, 100, Hasar.Tur.GERCEK)};
			});
			kontrol("kimya ruhu: %50 alti %13 fazla buyu hasari, gercek 100", kimya[0], Math.abs(kimya[0] - 113) < 0.01 && Math.abs(kimya[1] - 100) < 0.01);
			s.runOnServer(sv -> {
				com.kuzencraft.sampiyonlar.mac.EjderRuhu.sifirla();
				Epikler.ruhVer("mavi", "bulut");
			});
			c.waitTicks(25);
			double[] hiz = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Statlar st = AbilityManager.durum(p).statlar;
				double h0 = st.bonus("hareket");
				EjderRuhu.ultiKullanildi(p);
				return new double[] {h0, st.bonus("hareket") - h0};
			});
			kontrol("bulut ruhu: en az %15 hiz, ultiden sonra +%45 (toplam %60)", hiz[1], hiz[0] >= 0.15 - 1e-6 && Math.abs(hiz[1] - 0.45) < 1e-6);
			s.runOnServer(sv -> {
				com.kuzencraft.sampiyonlar.mac.EjderRuhu.sifirla();
				Epikler.ruhVer("mavi", "dag");
				oyuncu(sv).setAbsorptionAmount(0);
			});
			c.waitTicks(5 * 20 + 25);
			double[] dag = s.computeOnServer(sv -> {
				Statlar st = AbilityManager.durum(oyuncu(sv)).statlar;
				return new double[] {oyuncu(sv).getAbsorptionAmount(), (220 + 0.16 * st.bonusAd() + 0.12 * st.ap() + 0.12 * st.bonusCan()) * (1 + st.bonus("iyilesmeGucu"))};
			});
			kontrol("dag ruhu: 5 sn hasar almayinca kalkan", dag[0], Math.abs(dag[0] - dag[1]) < 1);
			double[] okyanus = ruhDene("okyanus", (sv, p, m1, m2) -> {
				Statlar st = AbilityManager.durum(p).statlar;
				p.setHealth(p.getMaxHealth() - 300);
				Hasar.ver(p, m1, 10, Hasar.Tur.FIZIKSEL, true);
				return new double[] {p.getHealth(), 0.3 * (150 + 0.26 * st.bonusAd() + 0.17 * st.ap() + 0.07 * st.bonusCan()) * (1 + st.bonus("iyilesmeGucu"))};
			});
			s.runCommand("tp @p 25.5 -60 25.5"); // fıskiye dışında
			c.waitTicks(90);
			double okyanusSon = s.computeOnServer(sv -> (double) oyuncu(sv).getHealth());
			// 4 sn'de minyondan %30; arada kendi yenilenmesi (+ okyanus ejderha yükü olabilir) → en az beklenen kadar
			kontrol("okyanus ruhu: minyona vurunca 4 sn'de iyilesme (%30)", okyanusSon - okyanus[0], okyanusSon - okyanus[0] >= okyanus[1] - 0.5);

			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Ruh testleri başarısız: " + hatalar);
	}

	private interface Deneme {
		double[] yap(MinecraftServer sv, ServerPlayer p, Minyon m1, Minyon m2);
	}

	/** Takıma bu ruhu ver, oyuncunun yanına iki kırmızı minyon koy (yan yana), denemeyi çalıştır, minyonları kaldır. */
	private double[] ruhDene(String ruh, Deneme d) {
		return s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			// Haritanın türü bu ruhsa önceki adımlardan kalan bekleme/kalkan ölçümü bozmasın
			com.kuzencraft.sampiyonlar.mac.EjderRuhu.sifirla();
			Epikler.ruhVer("mavi", ruh);
			Minyon m1 = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.KUSATMA, 600);
			Minyon m2 = Minyonlar.dogur(sv, "kirmizi", "orta", Minyon.Tur.KUSATMA, 600);
			m1.snapTo(p.getX() + 3, p.getY(), p.getZ(), 0, 0);
			m2.snapTo(p.getX() + 4, p.getY(), p.getZ() + 1, 0, 0);
			double[] r = d.yap(sv, p, m1, m2);
			Minyonlar.sifirla();
			return r;
		});
	}
}
