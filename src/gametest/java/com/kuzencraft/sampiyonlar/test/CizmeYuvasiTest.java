package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.DukkanEkrani;
import com.kuzencraft.sampiyonlar.client.EsyaHud;
import com.kuzencraft.sampiyonlar.client.TabEkrani;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.DukkanKurali;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.RolGorevi;
import com.kuzencraft.sampiyonlar.mac.Roller;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * A16: Alt rol görevinin çizme yuvası (LoL "Role Quest slot"). Görev tamamlanmadan yuva kapalı (6 yuva dolunca çizme de alınmaz);
 * tamamlanınca eldeki çizme görev yuvasına taşınır, boşalan yuvaya eşya alınır, hareket hızı aynı kalır, geri alma geçmişi silinir;
 * sonradan alınan çizme ve yükseltmesi o yuvaya gider, çizme dışı eşya girmez, ikinci çizme alınmaz; satma ve geri alma tutarlı;
 * totem kendi yuvasında kalır; istemci (HUD, dükkân kuralı, Tab satırı) aynı düzeni görür; sonraki maçta yuva kapalı başlar.
 */
@Katman(Katman.HIZLI)
public class CizmeYuvasiTest extends TestTabani {
	private static final int G = TabloPayload.GOREV_YUVASI;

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
			macBaslat();

			// --- Görevden önce: 6 yuva, görev yuvası kapalı ---------------------------------------------------
			String once = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Dukkan.altinVer(p, 30000);
				StringBuilder b = new StringBuilder();
				b.append(Dukkan.satinAl(p, "cizme"));
				for (int i = 0; i < 5; i++) b.append('/').append(Dukkan.satinAl(p, "uzun_kilic"));
				return b.toString();
			});
			kontrol("gorevden once: cizme + 5 esya alindi (" + once + ")", 6, once.equals("null/null/null/null/null/null"));
			String dolu = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = Mac.istatistik(p);
				return Dukkan.yuvaSayisi(ist) + " g=" + ist.gorevYuvasi + " y0=" + ist.esyalar.get(0) + " y6=[" + ist.esyalar.get(G) + "] totem="
						+ !ist.esyalar.get(Totemler.YUVA).isEmpty() + " yedinci=" + (Dukkan.satinAl(p, "uzun_kilic") != null);
			});
			kontrol("gorevden once: 6 yuva, gorev yuvasi kapali, 7. esya alinmaz", dolu,
					dolu.equals("6 g=false y0=cizme y6=[] totem=true yedinci=true"));
			c.waitTicks(3);
			boolean istemciKapali = c.computeOnClient(mc -> !EsyaHud.gorevYuvasiAcik(EsyaHud.durum) && EsyaHud.durum.esyalar().size() == G);
			kontrol("gorevden once: istemcide gorev yuvasi yok", istemciKapali ? 1 : 0, istemciKapali);
			double hizOnce = s.computeOnServer(sv -> st(sv).hareketHizi());

			// --- Görev tamamlanır: çizme görev yuvasına taşınır -----------------------------------------------
			s.runOnServer(sv -> RolGorevi.puanEkle(oyuncu(sv), RolGorevi.hedefPuan("alt")));
			c.waitTicks(3);
			String tamam = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = Mac.istatistik(p);
				return RolGorevi.tamamlandi(p) + " " + Dukkan.yuvaSayisi(ist) + " y0=[" + ist.esyalar.get(0) + "] y6=" + ist.esyalar.get(G) + "x" + ist.adetler[G]
						+ " totem=" + !ist.esyalar.get(Totemler.YUVA).isEmpty() + " geriAl=" + Dukkan.geriAlinabilir(p);
			});
			kontrol("gorev tamam: cizme gorev yuvasina tasindi, eski yuva bos, gecmis silindi", tamam,
					tamam.equals("true 7 y0=[] y6=cizmex1 totem=true geriAl=false"));
			double hizSonra = s.computeOnServer(sv -> st(sv).hareketHizi());
			kontrol("tasinan cizmenin hareket hizi korunur (" + hizOnce + " -> " + hizSonra + ")", hizSonra, Math.abs(hizSonra - hizOnce) < 1e-6);
			String istemci = c.computeOnClient(mc -> EsyaHud.gorevYuvasiAcik(EsyaHud.durum) + " " + EsyaHud.gorevEsyasi(EsyaHud.durum)
					+ " " + EsyaHud.durum.esyalar().size());
			kontrol("istemci: gorev yuvasi acik, icinde cizme", istemci, istemci.equals("true cizme 7"));

			// --- Boşalan yuva dolar; çizme dışı eşya görev yuvasına girmez --------------------------------------
			String yedi = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = Mac.istatistik(p);
				String ilk = Dukkan.satinAl(p, "uzun_kilic");
				String ikinci = Dukkan.satinAl(p, "uzun_kilic");
				return ilk + " y0=" + ist.esyalar.get(0) + " sekizinci=" + (ikinci != null) + " y6=" + ist.esyalar.get(G);
			});
			kontrol("bosalan yuvaya esya alinir; yuvalar dolunca cizme disi esya gorev yuvasina girmez", yedi,
					yedi.equals("null y0=uzun_kilic sekizinci=true y6=cizme"));
			c.waitTicks(3);
			// İstemcinin dükkân kuralı sunucuyla aynı kararı verir (düğme boşuna yanmasın)
			String kural = c.computeOnClient(mc -> {
				List<String> sahip = EsyaHud.durum.esyalar();
				return (DukkanKurali.engel("uzun_kilic", sahip, EsyaHud.durum.adetler(), EsyaHud.durum.totem(), false) != null)
						+ "/" + DukkanKurali.engel("celik_cizmeler", sahip, EsyaHud.durum.adetler(), EsyaHud.durum.totem(), false);
			});
			kontrol("istemci kurali: esya 'yuva dolu', cizme yukseltmesi serbest", kural, kural.equals("true/null"));

			// --- Yükseltme görev yuvasında kalır; ikinci çizme yok; geri al / sat tutarlı ------------------------
			String yukselt = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = Mac.istatistik(p);
				int altin = ist.altin;
				String al = Dukkan.satinAl(p, "celik_cizmeler");
				String ikinci = Dukkan.satinAl(p, "cizme");
				String y6 = ist.esyalar.get(G);
				String geri = Dukkan.geriAl(p);
				return al + " y6=" + y6 + " ikinciCizme=" + (ikinci != null)
						+ " geri=" + geri + " y6=" + ist.esyalar.get(G) + " altin=" + (ist.altin == altin);
			});
			kontrol("cizme yukseltmesi gorev yuvasinda; ikinci cizme alinmaz; geri al eskiye doner", yukselt,
					yukselt.equals("null y6=celik_cizmeler ikinciCizme=true geri=null y6=cizme altin=true"));
			double hizYukseltme = s.computeOnServer(sv -> {
				Dukkan.satinAl(oyuncu(sv), "celik_cizmeler");
				return st(sv).hareketHizi();
			});
			kontrol("gorev yuvasindaki cizmenin stati islenir (hiz " + hizSonra + " -> " + hizYukseltme + ")", hizYukseltme, hizYukseltme > hizSonra + 1);
			// Görev yuvasının tuşu yok: kullanma isteği hiçbir şey yapmaz (çizme yerinde, geri alma geçmişi durur)
			String kullan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = Mac.istatistik(p);
				return Dukkan.kullan(p, G) + " y6=" + ist.esyalar.get(G) + "x" + ist.adetler[G] + " geriAl=" + Dukkan.geriAlinabilir(p);
			});
			kontrol("gorev yuvasi etkinlestirilemez: istek bir sey degistirmez", kullan, kullan.equals("null y6=celik_cizmelerx1 geriAl=true"));

			// Tab satırı: çizme 6. dizinde, totem sonda
			String satir = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				for (TabloPayload.Satir t : Mac.tabloSatirlari(sv, p)) {
					if (!t.ad().equals(p.getGameProfile().name())) continue;
					return t.esyalar().size() + " " + t.esyalar().get(G).equals(Dukkan.ikonlar(List.of("celik_cizmeler")).get(0))
							+ " " + !t.esyalar().get(Totemler.YUVA).isEmpty();
				}
				return "satir yok";
			});
			kontrol("Tab satiri: 8 yuva, cizme gorev yuvasinda, totem sonda", satir, satir.equals("8 true true"));

			// --- Görüntüler: HUD, dükkân, Tab -------------------------------------------------------------------
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.waitTicks(5);
			c.takeScreenshot("cizme-yuvasi-hud");
			c.runOnClient(mc -> mc.gui.setScreen(new DukkanEkrani()));
			c.waitTicks(5);
			c.takeScreenshot("cizme-yuvasi-dukkan");
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.getInput().holdKey(o -> o.keyPlayerList);
			c.waitTicks(5);
			boolean tabAcik = c.computeOnClient(mc -> TabEkrani.acik());
			kontrol("Tab tablosu acik", tabAcik ? 1 : 0, tabAcik);
			c.takeScreenshot("cizme-yuvasi-tab");
			c.getInput().releaseKey(o -> o.keyPlayerList);
			c.waitTicks(2);

			// --- Sat: görev yuvası boşalır; yuvalar doluyken alınan çizme yine oraya gider ------------------------
			String sat = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = Mac.istatistik(p);
				String satis = Dukkan.sat(p, G);
				String bos = ist.esyalar.get(G);
				String al = Dukkan.satinAl(p, "cizme");
				return satis + " y6=[" + bos + "] " + al + " y6=" + ist.esyalar.get(G) + " y0=" + ist.esyalar.get(0);
			});
			kontrol("gorev yuvasindaki cizme satilir; 6 yuva doluyken alinan cizme gorev yuvasina gider", sat,
					sat.equals("null y6=[] null y6=cizme y0=uzun_kilic"));
			// Boş görev yuvası + boş eşya yuvası: çizme yine görev yuvasına (wiki Boots: "exclusively placed in the Role Quest slot")
			String bosYuva = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Mac.Istatistik ist = Mac.istatistik(p);
				Dukkan.sat(p, G);
				Dukkan.sat(p, 0);
				String al = Dukkan.satinAl(p, "cizme");
				return al + " y0=[" + ist.esyalar.get(0) + "] y6=" + ist.esyalar.get(G);
			});
			kontrol("bos esya yuvasi olsa da cizme gorev yuvasina gider", bosYuva, bosYuva.equals("null y0=[] y6=cizme"));

			// --- Sonraki maç: yuva kapalı başlar -----------------------------------------------------------------
			s.runOnServer(sv -> Mac.bitir(sv, "mavi"));
			c.waitTicks(10);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			int bitti = bekle(600, sv -> Mac.asama() == Mac.Asama.BEKLEME);
			c.waitTicks(10);
			macBaslat();
			String yeniMac = s.computeOnServer(sv -> {
				Mac.Istatistik ist = Mac.istatistik(oyuncu(sv));
				return (bitti >= 0) + " " + (ist == null ? "istatistik yok" : Dukkan.yuvaSayisi(ist) + " g=" + ist.gorevYuvasi + " y6=[" + ist.esyalar.get(G) + "]");
			});
			kontrol("sonraki mac: gorev yuvasi kapali ve bos", yeniMac, yeniMac.equals("true 6 g=false y6=[]"));
			bitir("Çizme yuvası (A16)");
		} finally {
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
		}
	}

	/** Oyuncu Alt rolüyle maviye girer, maç başlar, şampiyon seçilir. */
	private void macBaslat() {
		s.runOnServer(sv -> Roller.sec(oyuncu(sv), "alt"));
		s.runCommand("execute as @p run vadi katil mavi");
		String hata = s.computeOnServer(Mac::baslat);
		c.waitTicks(5);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
		c.waitTicks(70);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		String rol = s.computeOnServer(sv -> Roller.rol(oyuncu(sv)));
		kontrol("mac basladi, rol alt (" + hata + ", " + rol + ")", hata == null ? 1 : 0, hata == null && "alt".equals(rol));
	}
}
