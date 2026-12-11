package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.UsKorumasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * B7: Üs Koruması (Homeguard Yama 26.1): fıskiyede aktivasyon, 14:00 öncesi (%80 → %40) ve sonrası (%150 → %65)
 * hareket hızı oranı, 4 sn azalma, savaşta kesilme, ekran görüntüsü.
 */
@Katman(Katman.HIZLI)
public class UsKorumasiTest extends TestTabani {
	/** Dost nexus kulesinin ve dış kulenin x = z koordinatı (üs 0.5, 0.5'te). */
	private static final double NEXUS_KULE = 16.5, DIS_KULE = 70.5;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(200.5, -60, 200.5, 180);
				// Dost yapılar: üssün dibinde nexus kulesi, ileride dış kule (koruma en ileri dost yapının hizasında biter)
				n.yapilar = new java.util.ArrayList<>(java.util.List.of(
						new VadiNoktalari.YapiNoktasi("mavi", "orta", "nexusKule", NEXUS_KULE, NEXUS_KULE),
						new VadiNoktalari.YapiNoktasi("mavi", "orta", "dis", DIS_KULE, DIS_KULE)));
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);

			JsonObject uk = LolVeri.mac().getAsJsonObject("usKorumasi");
			double ilkOncesi = uk.get("hizIlkOncesi").getAsDouble();
			double ilkSonrasi = uk.get("hizIlkSonrasi").getAsDouble();
			double sonSonrasi = uk.get("hizSonSonrasi").getAsDouble();
			int donemTick = (int) Math.round(uk.get("donemSn").getAsDouble() * 20);
			int azalmaTick = (int) Math.round(uk.get("azalmaSn").getAsDouble() * 20);

			// 14:00 öncesi fıskiyede aktif ve ilkOncesi (%80)
			boolean aktif1 = s.computeOnServer(sv -> UsKorumasi.aktifMi(oyuncu(sv)));
			double oran1 = s.computeOnServer(sv -> UsKorumasi.hizOrani(oyuncu(sv)));
			kontrol("14:00 oncesi fiskiyede us korumasi = " + ilkOncesi, (int) Math.round(oran1 * 100),
					aktif1 && Math.abs(oran1 - ilkOncesi) < 0.01);

			// 14:00 sonrası fıskiyede ilkSonrasi (%150)
			s.runOnServer(sv -> Mac.oyunSuresiAyarla(donemTick + 20));
			c.waitTicks(6);
			double oran2 = s.computeOnServer(sv -> UsKorumasi.hizOrani(oyuncu(sv)));
			kontrol("14:00 sonrasi fiskiyede us korumasi = " + ilkSonrasi, (int) Math.round(oran2 * 100),
					Math.abs(oran2 - ilkSonrasi) < 0.01);

			// Fıskiyeden çıkınca azalma başlar ve sonSonrasi (%65) değerine düşer
			s.runCommand("tp @p 12.5 -60 12.5 0 0");
			c.waitTicks(12);
			f5Ekran("us-korumasi");

			s.runOnServer(sv -> Mac.oyunSuresiAyarla(Mac.oyunSuresi() + azalmaTick + 5));
			c.waitTicks(6);
			double oranSon = s.computeOnServer(sv -> UsKorumasi.hizOrani(oyuncu(sv)));
			boolean aktifSon = s.computeOnServer(sv -> UsKorumasi.aktifMi(oyuncu(sv)));
			kontrol("azalma suresi sonunda 14:00 sonrasi oran = " + sonSonrasi, (int) Math.round(oranSon * 100),
					aktifSon && Math.abs(oranSon - sonSonrasi) < 0.02);

			// Savaşa girince Üs Koruması kesilir
			s.runOnServer(sv -> Epikler.savasKaydi(oyuncu(sv), sv.overworld().damageSources().generic()));
			c.waitTicks(6);
			boolean savasBitti = s.computeOnServer(sv -> !UsKorumasi.aktifMi(oyuncu(sv)));
			kontrol("savasa girince us korumasi biter", savasBitti ? 1 : 0, savasBitti);

			// Birleşim düzeltmesi 4: nexus kulesinin hizasında bitmez, en ileri dost yapının (dış kule) hizasında biter
			int savasYok = (int) Math.round(uk.get("savasYok").getAsDouble() * 20);
			double hizaPayi = uk.get("mcHizaPayi").getAsDouble();
			double nexusMesafe = Math.hypot(NEXUS_KULE - 0.5, NEXUS_KULE - 0.5), disMesafe = Math.hypot(DIS_KULE - 0.5, DIS_KULE - 0.5);
			int kuleSayisi = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.mac.Yapilar.hepsi().size());
			s.runCommand("tp @p 0.5 -60 0.5 0 0");
			s.runOnServer(sv -> Mac.oyunSuresiAyarla(Mac.oyunSuresi() + savasYok + 10));
			c.waitTicks(12);
			boolean yenidenAktif = s.computeOnServer(sv -> UsKorumasi.aktifMi(oyuncu(sv)));
			double ara = (nexusMesafe + 12) / Math.sqrt(2) + 0.5; // nexus kulesinin 12 blok ötesi, dış kulenin çok berisi
			s.runCommand("tp @p " + ara + " -60 " + ara + " 0 0");
			c.waitTicks(12);
			boolean araAktif = s.computeOnServer(sv -> UsKorumasi.aktifMi(oyuncu(sv)));
			kontrol("(birlesim 4) nexus kulesinin (" + Math.round(nexusMesafe) + " blok) otesinde koruma surer", araAktif ? 1 : 0,
					kuleSayisi == 2 && yenidenAktif && araAktif && nexusMesafe + 12 < disMesafe - hizaPayi - 10);
			double ileri = (disMesafe - hizaPayi + 2) / Math.sqrt(2) + 0.5; // dış kulenin hizasının 2 blok ötesi
			s.runCommand("tp @p " + ileri + " -60 " + ileri + " 0 0");
			c.waitTicks(12);
			boolean ileriBitti = s.computeOnServer(sv -> !UsKorumasi.aktifMi(oyuncu(sv)));
			kontrol("(birlesim 4) en ileri dost yapinin (dis kule, " + Math.round(disMesafe) + " blok) hizasinda biter", ileriBitti ? 1 : 0, ileriBitti);

			s.runOnServer(Mac::iptal);
		}
		bitir("Üs koruması (B7)");
	}
}
