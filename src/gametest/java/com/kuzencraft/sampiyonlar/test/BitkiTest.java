package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiBitkileri;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Vadi bitkileri ({@link VadiBitkileri}): patlangaç ve nehirdeki bal meyvesinin yerleri, doğma zamanları, patlangacın
 * savurması (patlatan + rakip kukla, mesafe ~16 blok, rakip havada), bal meyvesinin iyileştirmesi ve yavaşlatması.
 * Düz dünyada iki kamp ve iki çukur.
 */
@Katman(Katman.HIZLI)
public class BitkiTest extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		try (TestSingleplayerContext dunya = c.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(-40.5, -60, 40.5, -45);
				n.kirmizi = new VadiNoktalari.Us(80.5, -60, -60.5, 135);
				n.ejderCukuru = new VadiNoktalari.Us(50.5, -60, 30.5, 0);
				n.baronCukuru = new VadiNoktalari.Us(-10.5, -60, -50.5, 0);
				n.kamplar = new ArrayList<>(List.of(new VadiNoktalari.KampNoktasi("kurtlar", -20.5, 10.5),
						new VadiNoktalari.KampNoktasi("yirticilar", 50.5, -30.5)));
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);

			// --- Yerler: 2 kamp → 2 iç + 4 dış patlangaç; 2 nehir yarısı x 2 bal meyvesi yeri ---
			int[] say = s.computeOnServer(sv -> {
				int p = 0, b = 0;
				for (var x : VadiBitkileri.bitkiler()) if (x.tur == VadiBitkileri.Tur.PATLANGAC) p++; else if (x.tur == VadiBitkileri.Tur.BAL) b++;
				return new int[] {p, b};
			});
			kontrol("yerler: 6 patlangac + 4 bal meyvesi yeri", say[0] * 10 + say[1], say[0] == 6 && say[1] == 4);

			// --- Doğma zamanları ---
			Mac.oyunSuresiAyarla(70 * 20);
			c.waitTicks(2);
			int erken = s.computeOnServer(sv -> olgun(VadiBitkileri.Tur.PATLANGAC));
			Mac.oyunSuresiAyarla(86 * 20);
			c.waitTicks(2);
			int ic = s.computeOnServer(sv -> olgun(VadiBitkileri.Tur.PATLANGAC));
			int balErken = s.computeOnServer(sv -> olgun(VadiBitkileri.Tur.BAL));
			Mac.oyunSuresiAyarla(391 * 20);
			c.waitTicks(2);
			int bal = s.computeOnServer(sv -> olgun(VadiBitkileri.Tur.BAL));
			int disErken = s.computeOnServer(sv -> olgun(VadiBitkileri.Tur.PATLANGAC));
			Mac.oyunSuresiAyarla(571 * 20);
			c.waitTicks(2);
			int hepsi = s.computeOnServer(sv -> olgun(VadiBitkileri.Tur.PATLANGAC));
			int blok = s.computeOnServer(sv -> {
				int n = 0;
				for (var x : VadiBitkileri.bitkiler()) if (x.olgun() && !sv.overworld().getBlockState(x.yer).isAir()) n++;
				return n;
			});
			kontrol("ic patlangac 1:15 oncesi yok, 1:26'da 2", erken * 10 + ic, erken == 0 && ic == 2);
			kontrol("dis patlangac 9:31'de (6 hepsi), 6:31'de yok", disErken * 10 + hepsi, disErken == 2 && hepsi == 6);
			kontrol("bal meyvesi 6:00 oncesi yok, 6:31'de nehrin her yarisinda 1", balErken * 10 + bal, balErken == 0 && bal == 2);
			kontrol("olgun bitkilerin bloklari dikili (6 + 2 + 6)", blok, blok == 14);

			// --- Patlangaç: patlatan ve rakip kukla savrulur ---
			BlockPos py = s.computeOnServer(sv -> VadiBitkileri.bitkiler().stream().filter(b -> b.tur == VadiBitkileri.Tur.PATLANGAC && b.ic)
					.findFirst().orElseThrow().yer);
			s.runCommand(String.format(Locale.ROOT, "tp @p %.2f %d %.2f -90 20", py.getX() - 1.5, py.getY(), py.getZ() + 0.5));
			c.waitTicks(5);
			Kukla[] k = new Kukla[1];
			double[] once = s.computeOnServer(sv -> {
				k[0] = Kukla.koy(sv.overworld(), new Vec3(py.getX() + 2.5, py.getY(), py.getZ() + 0.5), 0, "kirmizi", false);
				ServerPlayer p = oyuncu(sv);
				return new double[] {p.getX(), p.getZ()};
			});
			c.waitTicks(3);
			double havada = s.computeOnServer(sv -> {
				var b = VadiBitkileri.bitkiler().stream().filter(x -> x.yer.equals(py)).findFirst().orElseThrow();
				VadiBitkileri.patlat(oyuncu(sv), b);
				return KitleKontrol.havadaMi(k[0]) ? 1.0 : 0.0;
			});
			c.waitTicks(12);
			c.takeScreenshot("bitki-patlangac-havada");
			c.waitTicks(40);
			double[] sonra = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Vec3 m = Vec3.atBottomCenterOf(py);
				var b = VadiBitkileri.bitkiler().stream().filter(x -> x.yer.equals(py)).findFirst().orElseThrow();
				return new double[] {Math.hypot(p.getX() - once[0], p.getZ() - once[1]), Math.hypot(k[0].getX() - m.x, k[0].getZ() - m.z),
						b.olgun() ? 1 : 0, sv.overworld().getBlockState(py).isAir() ? 1 : 0, p.getX() - m.x};
			});
			double bek = LolVeri.blok(900);
			kontrol("patlangac: patlatan ~" + String.format(Locale.ROOT, "%.0f", bek) + " blok savruldu (geri yonde)", sonra[0],
					sonra[0] > bek * 0.6 && sonra[0] < bek * 1.5 && sonra[4] < 0);
			kontrol("patlangac: rakip kukla savruldu ve havaya kalkti", sonra[1], sonra[1] > bek * 0.6 && havada == 1);
			kontrol("patlangac: bitki gitti, yeniden buyuyecek", sonra[2] * 10 + sonra[3], sonra[2] == 0 && sonra[3] == 1);
			c.takeScreenshot("bitki-patlangac-sonra");
			s.runOnServer(sv -> k[0].discard());

			// --- Bal meyvesi: 5 meyve, iyileşme + yavaşlama, yürüyerek yeme ---
			BlockPos by = s.computeOnServer(sv -> VadiBitkileri.bitkiler().stream().filter(b -> b.tur == VadiBitkileri.Tur.BAL && b.olgun())
					.findFirst().orElseThrow().yer);
			s.runCommand(String.format(Locale.ROOT, "tp @p %.2f %d %.2f 90 40", by.getX() + 3.5, by.getY(), by.getZ() + 0.5));
			c.waitTicks(5);
			c.takeScreenshot("bitki-bal-meyvesi");
			double[] my = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				var b = VadiBitkileri.bitkiler().stream().filter(x -> x.yer.equals(by)).findFirst().orElseThrow();
				VadiBitkileri.patlat(p, b);
				int adet = VadiBitkileri.meyveler().size();
				p.setHealth(p.getMaxHealth() - 400);
				float h0 = p.getHealth();
				com.kuzencraft.sampiyonlar.mac.KimyaBitkileri.ye(p, false);
				Statlar st = AbilityManager.durum(p).statlar;
				double bekIyi = Math.max(p.getMaxHealth() * 0.035, LolVeri.seviyeArasi(14, 116, st.seviye));
				return new double[] {adet, p.getHealth() - h0, bekIyi, KitleKontrol.yavaslamaOrani(p),
						com.kuzencraft.sampiyonlar.champion.Destek.kalkanToplami(p)};
			});
			kontrol("bal meyvesi: 5 meyve dustu", my[0], my[0] == 5);
			kontrol("bal meyvesi: %3.5 can / 14-116 iyilesme", my[1], Math.abs(my[1] - my[2]) < 1);
			kontrol("bal meyvesi: %35 yavaslatir, kalkan yok (Kimya degil)", my[3], Math.abs(my[3] - 0.35) < 0.01 && my[4] < 1);
			c.takeScreenshot("bitki-bal-meyveler");
			s.runOnServer(sv -> {
				var f = VadiBitkileri.meyveler().get(0);
				oyuncu(sv).teleportTo(f.yer().x, f.yer().y, f.yer().z);
			});
			c.waitTicks(3);
			int kalan = s.computeOnServer(sv -> VadiBitkileri.meyveler().size());
			kontrol("bal meyvesi: ustunden gecen yer", kalan, kalan == 4);

			// --- Maç sonu: bloklar geri (dikili bir patlangaç yeri boşalır) ---
			BlockPos dikili = s.computeOnServer(sv -> VadiBitkileri.bitkiler().stream().filter(b -> b.tur == VadiBitkileri.Tur.PATLANGAC && b.olgun())
					.findFirst().orElseThrow().yer);
			s.computeOnServer(sv -> {
				Mac.iptal(sv);
				return 0;
			});
			c.waitTicks(5);
			int kalanBlok = s.computeOnServer(sv -> sv.overworld().getBlockState(dikili).isAir() ? 0 : 1);
			kontrol("mac sonu: bitki listesi bos, bloklar geri", VadiBitkileri.bitkiler().size() + kalanBlok,
					VadiBitkileri.bitkiler().isEmpty() && kalanBlok == 0);
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Bitki testleri başarısız: " + hatalar);
	}

	private static int olgun(VadiBitkileri.Tur tur) {
		int n = 0;
		for (var x : VadiBitkileri.bitkiler()) if (x.tur == tur && x.olgun()) n++;
		return n;
	}

	protected void kontrol(String ad, double olcum, boolean tamam) {
		TumTestler.olcum(tamam);
		System.out.println("[BITKI] " + ad + ": " + String.format(Locale.ROOT, "%.2f", olcum) + " -> " + (tamam ? "TAMAM" : "HATA"));
		if (!tamam) hatalar.add(ad + " = " + olcum);
	}
}
