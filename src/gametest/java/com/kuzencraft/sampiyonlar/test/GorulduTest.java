package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.efekt.GorulduSimgesi;
import com.kuzencraft.sampiyonlar.mac.Cali;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.network.GorunumPayload;
import com.kuzencraft.sampiyonlar.stat.BirimGorunumu;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 23 A11 "Görüldün": çalıdayken rakip beni görmüyorsa göz yok; rakip çalıya girip (görüş kaynağı çalıda) beni görünce
 * kendi satırımda GORULDUN biti ve HUD'da göz + "Görüldün"; rakip çıkınca gider; bit yalnız bana gider (rakibin paketinde
 * benim satırımda yok); maç bitince (sis kapalı) gider.
 */
@Katman(Katman.ORTA)
public class GorulduTest extends GorunumOrtak {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			// Benim çevremde 5x5 çalı
			int x = (int) Math.floor(BEN.x), z = (int) Math.floor(BEN.z);
			s.runCommand("fill " + (x - 2) + " -60 " + (z - 2) + " " + (x + 2) + " -60 " + (z + 2) + " minecraft:tall_grass[half=lower]");
			s.runCommand("fill " + (x - 2) + " -59 " + (z - 2) + " " + (x + 2) + " -59 " + (z + 2) + " minecraft:tall_grass[half=upper]");
			s.runOnServer(sv -> Cali.temizle());
			macKur(List.of());
			rakipKur();
			int ben = s.computeOnServer(sv -> oyuncu(sv).getId());
			boolean calida = s.computeOnServer(sv -> Cali.icinde(oyuncu(sv)));
			kontrol("ben calidayim", calida, calida);

			c.waitTicks(15);
			boolean gorulmedi = s.computeOnServer(sv -> !Sis.goruldu(oyuncu(sv)));
			kontrol("rakip disarida: gorulmedim", gorulmedi, gorulmedi);
			boolean cizilmedi = c.computeOnClient(mc -> !GorulduSimgesi.cizildi);
			kontrol("goz simgesi yok", cizilmedi, cizilmedi);

			// Rakip çalıya girer: beni görür
			tasi(BEN.add(1.5, 0, -1));
			int t = istemciBitBekle(ben, GorunumPayload.GORULDUN, 60);
			kontrol("rakip calida: GORULDUN biti geldi", t, t >= 0);
			c.waitTicks(3);
			boolean cizildi = c.computeOnClient(mc -> GorulduSimgesi.cizildi);
			kontrol("HUD'da goz cizildi", cizildi, cizildi);
			String yazi = c.computeOnClient(mc -> I18n.get("sampiyonlar.savas.goruldun"));
			kontrol("metin cevrildi (TR Görüldün / EN Revealed)", yazi, yazi.equals("Görüldün") || yazi.equals("Revealed"));
			ekran("goruldun");

			// Bit yalnız bana: rakibin paketinde benim satırımda yok
			boolean yalnizBana = s.computeOnServer(sv -> BirimGorunumu.paket(bul(sv, RAKIP)).satirlar().stream()
					.noneMatch(r -> r.kimlik() == ben && r.var(GorunumPayload.GORULDUN)));
			kontrol("GORULDUN yalniz kendime gider", yalnizBana, yalnizBana);

			// Rakip çıkar: göz gider
			tasi(new Vec3(BEN.x, BEN.y, BEN.z - 12));
			int d = -1;
			for (int i = 0; i < 60 && d < 0; i++) {
				GorunumPayload.Satir r = istemciSatiri(ben);
				if (r == null || !r.var(GorunumPayload.GORULDUN)) d = i;
				else c.waitTick();
			}
			kontrol("rakip cikinca goz gider", d, d >= 0);

			// Yeniden görülür, maç bitince sis kapanır: göz gider
			tasi(BEN.add(1.5, 0, -1));
			t = istemciBitBekle(ben, GorunumPayload.GORULDUN, 60);
			kontrol("yeniden goruldum", t, t >= 0);
			s.runOnServer(com.kuzencraft.sampiyonlar.mac.Mac::iptal);
			d = -1;
			for (int i = 0; i < 80 && d < 0; i++) {
				GorunumPayload.Satir r = istemciSatiri(ben);
				if (r == null || !r.var(GorunumPayload.GORULDUN)) d = i;
				else c.waitTick();
			}
			kontrol("mac sifirlaninca goz gider", d, d >= 0);
			kapat();
		}
		bitir("Goruldu");
	}
}
