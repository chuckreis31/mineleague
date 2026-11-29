package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Gozetleme;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.HizYolu;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.NehirYengeci;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.Yengecler;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;

/**
 * İmza mekanikleri setin hazır haritasında (Ar-Ge 21 §14). Iron Vale ({@code ozgun}): harita tanımındaki her "gozetleme" yuvası
 * nehir zemininde bir nokta, her "hizYolu" yuvası takım başına bir şerit olur; fener oyunda alınır, şeritte hız gelir, yengeç
 * ölünce hız türbesi <b>kurulmaz</b>. Yuvası ve sayısı olmayan sette (LoL kopyası, SR) iki mekanik kapalıdır ve türbe kurulur.
 * Ekran görüntüleri: {@code imza-harita-fener}, {@code imza-harita-yol}. Harita paketi yoksa atlanır.
 */
@Katman(Katman.GECE)
public class ImzaHaritaTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("vadi kur onay");
			int bekle = 0;
			while (s.computeOnServer(sv -> VadiHaritasi.kuruluyor()) && bekle < 20 * 90) {
				c.waitTicks(10);
				bekle += 10;
			}
			s.runOnServer(sv -> VadiNoktalari.unut());
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runCommand("gamerule advance_time false");
			s.runCommand("time set noon");
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			int t = bekle(20 * 40, sv -> Mac.asama() == Mac.Asama.OYUN);
			kontrol("mac basladi", t, t >= 0);
			c.waitTicks(10);

			int yuvaG = HaritaTanimi.hazir().yuvalar("gozetleme").size(), yuvaH = HaritaTanimi.hazir().yuvalar("hizYolu").size();
			boolean veri = LolVeri.imza("gozetleme") != null && LolVeri.imza("hizYolu") != null;
			int[] kur = s.computeOnServer(sv -> new int[] {Gozetleme.noktalar().size(), HizYolu.parcalar().size()});
			if (!veri || yuvaG == 0) {
				kontrol("yuvasi/sayisi olmayan sette kapali", kur[0] + "/" + kur[1], kur[0] == 0 && kur[1] == 0);
				int turbe = yengecOldur();
				kontrol("gozetleme yokken yengec turbesi kurulur", turbe, turbe == 1);
			} else {
				kontrol("her gozetleme yuvasi bir nokta, her hiz yolu yuvasi iki serit", kur[0] + "/" + kur[1], kur[0] == yuvaG && kur[1] == 2 * yuvaH);
				// Noktalar nehir zemininde (çukurun yüksekliğinde), durulabilir
				String zemin = s.computeOnServer(sv -> {
					ServerLevel l = VadiBoyutu.seviye(sv);
					StringBuilder b = new StringBuilder();
					for (Gozetleme.Nokta n : Gozetleme.noktalar()) {
						var p = net.minecraft.core.BlockPos.containing(n.merkez);
						boolean ok = !l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty() && l.getBlockState(p).getCollisionShape(l, p).isEmpty()
								&& Math.abs(n.merkez.y - VadiNoktalari.get(sv).ejderCukuru().y) <= 2;
						b.append(String.format(Locale.ROOT, "(%.1f %.1f %.1f %s) ", n.merkez.x, n.merkez.y, n.merkez.z, ok ? "tamam" : "HATA"));
					}
					return b.toString();
				});
				kontrol("noktalar nehir zemininde", zemin, !zemin.contains("HATA"));

				// Fener oyunda alınır
				var gv = LolVeri.imza("gozetleme");
				int gereken = (int) (gv.get("eleGecirme").getAsDouble() * 20);
				Mac.oyunSuresiAyarla((int) (gv.get("acilis").getAsDouble() * 20));
				double[] g = s.computeOnServer(sv -> {
					var m = Gozetleme.noktalar().get(0).merkez;
					return new double[] {m.x, m.y, m.z};
				});
				tp(g[0] + 1.5, g[1], g[2], 90, 25);
				c.waitTicks(gereken / 2);
				dunya.getConnection().waitForChunksRender();
				int al = bekle(gereken + 40, sv -> Takimlar.MAVI.equals(Gozetleme.noktalar().get(0).sahip()));
				kontrol("fener haritada alinir", al, al >= 0);
				c.waitTicks(25);
				c.takeScreenshot("imza-harita-fener");
				int turbe = yengecOldur();
				kontrol("gozetleme varken yengec turbesi kurulmaz", turbe, turbe == 0);

				// Şeritler: mavi üssün yanında, kırmızıya kapalı; üstünde hız
				double[] y = s.computeOnServer(sv -> {
					for (HizYolu.Parca p : HizYolu.parcalar()) {
						if (!p.takim().equals(Takimlar.MAVI)) continue;
						int i = p.xs().length / 2;
						double x = (p.xs()[i - 1] + p.xs()[i]) / 2, z = (p.zs()[i - 1] + p.zs()[i]) / 2;
						VadiNoktalari.Us us = VadiNoktalari.get(sv).us(Takimlar.MAVI);
						return new double[] {x, VadiNoktalari.oyuncuY(VadiBoyutu.seviye(sv), x, us.y - 6, z), z,
								HizYolu.ustunde(Takimlar.MAVI, x, z) ? 1 : 0, HizYolu.ustunde(Takimlar.KIRMIZI, x, z) ? 1 : 0,
								Math.hypot(x - us.x, z - us.z), Math.hypot(x - VadiNoktalari.get(sv).us(Takimlar.KIRMIZI).x, z - VadiNoktalari.get(sv).us(Takimlar.KIRMIZI).z)};
					}
					return new double[7];
				});
				kontrol("mavi serit mavi usse yakin, yalniz maviye", String.format(Locale.ROOT, "%.0f/%.0f blok", y[5], y[6]), y[3] == 1 && y[4] == 0 && y[5] < y[6]);
				double taban = s.computeOnServer(sv -> st(sv).bonus("hareket"));
				tp(y[0], y[1], y[2], 0, 20);
				c.waitTicks(100); // fenerdeki yengeç vuruşundan sonra savaş dışı süresi dolsun
				dunya.getConnection().waitForChunksRender();
				double hiz = s.computeOnServer(sv -> st(sv).bonus("hareket") - taban);
				kontrol("haritadaki seritte hiz", hiz, Math.abs(hiz - LolVeri.imza("hizYolu").get("hiz").getAsDouble()) < 1.0E-6);
				c.takeScreenshot("imza-harita-yol");
			}
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		}
		bitir("Imza harita");
	}

	private void tp(double x, double y, double z, float yaw, float pitch) {
		s.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	/** İlk nehirde bir yengeç doğurup oyuncuya öldürtür. @return kurulan türbe sayısı */
	private int yengecOldur() {
		return s.computeOnServer(sv -> {
			NehirYengeci y = Yengecler.dogur(sv, Yengecler.nehirler().get(0), true);
			if (y == null) return -1;
			y.setHealth(1);
			Hasar.ver(oyuncu(sv), y, 100, Hasar.Tur.FIZIKSEL, true);
			return Yengecler.turbeler().size();
		});
	}
}
