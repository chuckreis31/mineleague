package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.BotZeka;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.HedefOdulu;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * B6: Hedef ödülleri (Objective Bounties): 14:00 öncesi pasif, 14:00 sonrası altın/değer farkı eşiği aşılınca
 * gerideki takım için aktifleşmesi, ödül ölçeklemesi (en fazla +%60), hedef alınınca gerideki takıma altın
 * dağıtımı, koşul bitince 60 sn yenileme + 5 sn sönme sonrası kapanması.
 */
@Katman(Katman.HIZLI)
public class HedefOduluTest extends TestTabani {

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
				n.kirmizi = new VadiNoktalari.Us(80.5, -60, 80.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			String botHata = s.computeOnServer(sv -> Botlar.ekle(sv, Takimlar.KIRMIZI, "tas_dev", BotZeka.Zorluk.KOLAY));
			kontrol("kirmizi bot eklendi: " + botHata, botHata == null ? 1 : 0, botHata == null);
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);

			JsonObject ho = LolVeri.ekonomi().getAsJsonObject("hedefOdulu");
			int basTick = (int) Math.round(ho.get("baslangicDk").getAsDouble() * 60 * 20);
			int yenilemeTick = (int) Math.round(ho.get("yenileme").getAsDouble() * 20);
			int sonmeTick = (int) Math.round(ho.get("sonme").getAsDouble() * 20);
			int baronTaban = ho.get("baron").getAsInt();
			double maksArtis = ho.get("enFazlaArtis").getAsDouble();

			// Rakip bota büyük altın ver → mavi takım geride kalsın
			s.runOnServer(sv -> {
				for (Bot b : Botlar.hepsi()) {
					if (Takimlar.KIRMIZI.equals(Takimlar.takimi(b))) Dukkan.altinVer(b, 6000);
				}
			});

			// 14:00 öncesi aktif olmamalı
			s.runOnServer(sv -> {
				Mac.oyunSuresiAyarla(basTick - 20);
				HedefOdulu.guncelle(sv, basTick - 20);
			});
			String erken = s.computeOnServer(sv -> HedefOdulu.aktifTakim());
			kontrol("14:00 oncesi hedef odulu pasif", erken == null ? 1 : 0, erken == null);

			// 14:00 sonrası aktif olur (aktifTakim = mavi)
			s.runOnServer(sv -> {
				Mac.oyunSuresiAyarla(basTick + 20);
				HedefOdulu.guncelle(sv, basTick + 20);
			});
			String aktif = s.computeOnServer(sv -> HedefOdulu.aktifTakim());
			int baronOdul = s.computeOnServer(sv -> HedefOdulu.odul("baron"));
			kontrol("14:00 sonrasi gerideki mavi takim icin hedef odulu aktif (" + aktif + ", " + baronOdul + ")", baronOdul,
					Takimlar.MAVI.equals(aktif) && baronOdul >= baronTaban && baronOdul <= Math.round(baronTaban * (1 + maksArtis)) + 1);

			// Hedef ödülü alındığında gerideki takıma altın dağıtılır
			int altinOnce = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			s.runOnServer(sv -> HedefOdulu.odulVer(sv, Takimlar.MAVI, "disKule"));
			int altinSonra = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			int disOdul = s.computeOnServer(sv -> HedefOdulu.odul("disKule"));
			kontrol("hedef odulu alindiginda gerideki takima altin verilir", altinSonra - altinOnce,
					altinSonra - altinOnce == disOdul);

			// Altın farkı kapanınca: önce minBitis içinde açık kalır, sonra sönme (5s) sonrası kapanır
			s.runOnServer(sv -> Dukkan.altinVer(oyuncu(sv), 6000));
			s.runOnServer(sv -> HedefOdulu.guncelle(sv, basTick + 40));
			boolean icerdeAktif = s.computeOnServer(sv -> HedefOdulu.aktifTakim() != null);
			kontrol("esik kapaninca minimum yenileme suresi icinde aktif kalir", icerdeAktif ? 1 : 0, icerdeAktif);

			s.runOnServer(sv -> HedefOdulu.guncelle(sv, basTick + 20 + yenilemeTick + 5));
			boolean sonmedeAktif = s.computeOnServer(sv -> HedefOdulu.aktifTakim() != null);
			s.runOnServer(sv -> HedefOdulu.guncelle(sv, basTick + 20 + yenilemeTick + 5 + sonmeTick + 2));
			boolean kapandi = s.computeOnServer(sv -> HedefOdulu.aktifTakim() == null);
			kontrol("sonme suresi icinde korundu, sonme bitince kapandi", kapandi ? 1 : 0, sonmedeAktif && kapandi);

			s.runOnServer(sv -> {
				Botlar.temizle(sv);
				Mac.iptal(sv);
			});
		}
		bitir("Hedef ödülleri (B6)");
	}
}
