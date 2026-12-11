package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.BuyuKalkani;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.network.GorunumPayload;
import com.kuzencraft.sampiyonlar.stat.BirimGorunumu;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ar-Ge 23 ortak veri hattı ({@code stat/BirimGorunumu} → {@code GorunumPayload} → istemci {@code Gorunum}): rakibin orman
 * güçleri, Baron Eli, Ejderha Yönü, büyü kalkanı, KK (tür + toplam süre), Ağır Yara satırda; sisteki rakibin satırı sunucuda
 * yok ve istemciden düşer; görününce geri gelir; değişmeyen içerik yeniden gönderilmez; maç sıfırlanınca güçler/KK gider.
 */
@Katman(Katman.ORTA)
public class GorunumTest extends GorunumOrtak {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			macKur(List.of());
			int id = rakipKur();

			GorunumPayload.Satir bos = sunucuSatiri(id);
			kontrol("gucsuz rakibin satiri yok (gosterilecek bir sey yok)", bos == null ? 0 : bos.bitler(), bos == null);

			int sure = s.computeOnServer(sv -> {
				ServerPlayer f = bul(sv, RAKIP);
				Orman.guclendir(f, "mavi");
				Orman.guclendir(f, "kirmizi");
				Epikler.yonVer(f);
				baronEliVer(f);
				KitleKontrol.sersemlet(f, 60); // büyü kalkanından önce: kalkan KK'ye bağışık kılar
				int kalan = KitleKontrol.kkDurumu(f).kalan();
				BuyuKalkani.ver(f, 200, 400);
				AbilityManager.durum(f).statlar.geciciEkle("iyilesmeAzaltma", "gorunum_test", 0.4, 200, f.level().getGameTime());
				return kalan;
			});
			int hepsi = GorunumPayload.MAVI | GorunumPayload.KIRMIZI | GorunumPayload.BARON | GorunumPayload.YON
					| GorunumPayload.BUYU_SIPERI | GorunumPayload.AGIR_YARA;
			GorunumPayload.Satir sv = sunucuSatiri(id);
			kontrol("sunucu: mavi+kirmizi+baron+yon+buyu kalkani+agir yara bitleri", sv == null ? -1 : sv.bitler(),
					sv != null && (sv.bitler() & hepsi) == hepsi);
			kontrol("sunucu: KK sersem, toplam = sebatli sure", sv == null ? -1 : sv.kkToplam(),
					sure > 0 && sv != null && sv.kk() == KitleKontrol.KkTuru.SERSEM.ordinal() && Math.abs(sv.kkToplam() - sure) <= BirimGorunumu.ARALIK);
			kontrol("sunucu: buyu kalkani miktari", sv == null ? -1 : sv.buyuKalkani(), sv != null && sv.buyuKalkani() > 0);
			int t = istemciBitBekle(id, hepsi, 40);
			kontrol("istemci: satir geldi (butun bitler)", t, t >= 0);

			// Değişince gönder: aynı içerik TAZELE süresince yeniden gitmez
			c.waitTicks(70); // KK bitsin, içerik sabitlensin
			int once = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.efekt.Gorunum.paketSayisi);
			c.waitTicks(BirimGorunumu.ARALIK * 4);
			int sonra = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.efekt.Gorunum.paketSayisi);
			kontrol("degismeyen icerik yeniden gonderilmez (en cok 1 tazeleme)", sonra - once, sonra - once <= 1);

			// Sis: sisteki rakibin satırı sunucuda yok, istemciden düşer; görününce geri gelir
			siseGotur();
			GorunumPayload.Satir siste = sunucuSatiri(id);
			kontrol("sis: sunucu satiri yok", siste == null ? 0 : 1, siste == null);
			int d = istemciSatirYokBekle(id, 40);
			kontrol("sis: istemciden dustu", d, d >= 0);
			gorunureGetir();
			t = istemciBitBekle(id, GorunumPayload.MAVI, 40);
			kontrol("gorununce satir geri geldi", t, t >= 0);

			sifirlamaKontrol(id);
			kapat();
		}
		bitir("Gorunum");
	}
}
