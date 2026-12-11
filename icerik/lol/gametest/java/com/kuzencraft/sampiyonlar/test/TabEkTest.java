package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.EsyaHud;
import com.kuzencraft.sampiyonlar.client.IstemciDurumu;
import com.kuzencraft.sampiyonlar.client.MacHud;
import com.kuzencraft.sampiyonlar.client.TabEkrani;
import com.kuzencraft.sampiyonlar.mac.Larvalar;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.MacSonu;
import com.kuzencraft.sampiyonlar.mac.TabEkBilgisi;
import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import com.kuzencraft.sampiyonlar.network.MacPayload;
import com.kuzencraft.sampiyonlar.network.TabEkPayload;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import com.kuzencraft.sampiyonlar.stat.Runler;
import java.util.Collections;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Tab ekleri (Ar-Ge 23 A10): {@code mac/TabEkBilgisi} kadrodaki şampiyonun ana rününü ve ikincil ağacını
 * ({@code Runler.sayfa}), takımların yıktığı kuleyi ({@code MacSonu}) ve Hiçlik Larvası yükünü ({@code Larvalar}) toplar;
 * rakibin seviye/eşyası bu pakete girmez (sis kuralı Tab tablosunda, {@code SonGorulen}); defterde sıfırlama kaydı var;
 * istemci sıfırlaması ekleri siler. Tab açıkken satırda rün ikonları, başlıkta kule/larva (görüntü "tab-ek").
 */
@Katman(Katman.HIZLI)
public class TabEkTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamerule spawn_mobs false");
			c.getInput().resizeWindow(1920, 1080);
			hazirla("alev_lordu");
			String ben = s.computeOnServer(sv -> oyuncu(sv).getScoreboardName());
			s.runOnServer(sv -> {
				kadroya(oyuncu(sv), Takimlar.MAVI);
				Larvalar.yukVer(Takimlar.MAVI, 3);
				// Testlerde öneri sayfası kapalı: CokmeOlumTest'teki geçerli sayfa
				Runler.sec(oyuncu(sv), "olum_atesi,mana_bandi,askinlik,firtina_toplama,zaman_tonigi,kozmik_icgoru,yetenek_hizi,adaptif,can_olcekli");
			});
			TabEkPayload p = s.computeOnServer(TabEkBilgisi::paket);
			String[] run = s.computeOnServer(sv -> {
				Runler.Sayfa sf = Runler.sayfa(oyuncu(sv));
				return sf == null ? new String[] {"", ""} : new String[] {sf.ana(), sf.ikincil().isEmpty() ? "" : sf.ikincilAgac()};
			});
			int kuleMavi = s.computeOnServer(sv -> MacSonu.kule(Takimlar.MAVI));
			satir("paket: " + p + " sayfa " + run[0] + "/" + run[1]);
			TabEkPayload.Run r = p.run(ben);
			kontrol("kadrodaki oyuncunun ana runu ve ikincil agaci", r == null ? 0 : 1,
					r != null && r.ana().equals(run[0]) && r.agac().equals(run[1]) && !run[0].isEmpty());
			kontrol("larva: mavi 3, kirmizi 0", p.larva(0), p.larva(0) == 3 && p.larva(1) == 0);
			kontrol("kule = MacSonu sayaci", p.kule(0), p.kule(0) == kuleMavi);
			kontrol("pakette yalniz herkese acik alanlar (run, kule, larva)", TabEkPayload.class.getRecordComponents().length,
					TabEkPayload.class.getRecordComponents().length == 3);
			boolean kayit = MacDurumu.kayitlar().contains("TabEkBilgisi");
			kontrol("MacDurumu defterinde TabEkBilgisi", kayit ? 1 : 0, kayit);

			// İstemci: Tab açık, satırda rünler, başlıkta kule (2-1) ve larva (3-0)
			TabEkPayload goster = new TabEkPayload(List.of(new TabEkPayload.Run(ben, run[0], run[1]), new TabEkPayload.Run("Rakip", "fatih", "azim")),
					List.of(2, 1), List.of(3, 0));
			c.runOnClient(mc -> {
				MacHud.durum = new MacPayload(com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN.ordinal(), 0, 900, 4, 2, 0, 0, 0, 0, 0, 0, -1, 100, 100);
				EsyaHud.durum = new EnvanterPayload(true, 500, List.of(), List.of(), false, "", 0, 0, List.of(), List.of(), false,
						EnvanterPayload.Yavru.YOK, "");
				List<String> bos = Collections.nCopies(TabloPayload.ESYA_YUVASI, "");
				TabEkrani.tablo = new TabloPayload(List.of(
						new TabloPayload.Satir(ben, 0, "alev_lordu", 9, 4, 1, 2, 80, 4200, 0, 0, bos, "", 0, "sicrama", "tutustur"),
						new TabloPayload.Satir("Rakip", 1, "golge_ustasi", 8, 2, 4, 1, 70, -1, 0, -1, bos, "", 0, "sicrama", "tutustur")));
				TabEkrani.ek = goster;
			});
			c.getInput().holdKey(o -> o.keyPlayerList);
			c.waitTicks(3);
			boolean acik = c.computeOnClient(mc -> TabEkrani.acik());
			kontrol("Tab tablosu acik", acik ? 1 : 0, acik);
			c.takeScreenshot("tab-ek");
			c.getInput().releaseKey(o -> o.keyPlayerList);

			boolean silindi = c.computeOnClient(mc -> {
				IstemciDurumu.sifirla();
				return TabEkrani.ek.runler().isEmpty() && TabEkrani.ek.kule(0) == 0;
			});
			kontrol("IstemciDurumu.sifirla Tab eklerini siler", silindi ? 1 : 0, silindi);
			s.runOnServer(sv -> {
				Larvalar.yukVer(Takimlar.MAVI, 0);
				Runler.sec(oyuncu(sv), "");
				kadroya(oyuncu(sv), null);
			});
		}
		bitir("Tab ekleri");
		if (!hatalar.isEmpty()) throw new AssertionError("Tab ekleri: " + hatalar);
	}
}
