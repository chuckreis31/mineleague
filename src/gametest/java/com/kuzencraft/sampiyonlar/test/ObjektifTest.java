package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.ObjektifHud;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.ObjektifPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Tab ekranı ve üst çubuk (C grubu, 22 Kasım istekleri): objektif zamanlayıcıları (ejderha sıradaki türüyle, Baron, larva,
 * Gözcü) json süreleriyle doğru gelir, doğunca "canlı", kesilince yeni sayaç; kesilen ejderha takımın listesine alınma
 * sırasıyla eklenir; Tab satırlarında sihirdar büyüleri vardır; paket herkese açık bilgi dışında (konum/can) bir şey taşımaz.
 * Düz dünya; ekran görüntüleri: Tab ve üst çubuk.
 */
public class ObjektifTest extends TestTabani {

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
				n.baronCukuru = new VadiNoktalari.Us(10.5, -60, -30.5, 0);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);

			// --- Sihirdar büyüleri Tab verisinde (herkese açık) ---
			var satirlar = s.computeOnServer(sv -> Mac.tabloSatirlari(sv, oyuncu(sv)));
			var ben = satirlar.get(0);
			kontrol("tab satirinda iki sihirdar buyusu", 0, !ben.buyu1().isEmpty() && !ben.buyu2().isEmpty() && !ben.buyu1().equals(ben.buyu2()));

			// --- Objektif süreleri json'dan ---
			var epik = LolVeri.epik();
			ObjektifPayload d = s.computeOnServer(sv -> Epikler.objektifDurumu(sv));
			var ejder = tur(d, "ejder:");
			var baron = tur(d, ObjektifPayload.BARON);
			var larva = tur(d, ObjektifPayload.LARVA);
			var gozcu = tur(d, ObjektifPayload.GOZCU);
			int oyunSn = Mac.oyunSuresi() / 20;
			kontrol("ejderha sayaci json'daki ilk sure", ejder == null ? -1 : ejder.dogmaSn(),
					ejder != null && !ejder.canli() && Math.abs(ejder.dogmaSn() - epik.getAsJsonObject("ejder").get("ilk").getAsInt()) <= 1);
			kontrol("baron sayaci json'daki ilk sure", baron == null ? -1 : baron.dogmaSn(),
					baron != null && Math.abs(baron.dogmaSn() - epik.getAsJsonObject("baron").get("ilk").getAsInt()) <= 1);
			kontrol("larva sayaci json'daki ilk sure", larva == null ? -1 : larva.dogmaSn(),
					larva != null && Math.abs(larva.dogmaSn() - epik.getAsJsonObject("larva").get("ilk").getAsInt()) <= 1);
			kontrol("gozcu sayaci json'daki ilk sure", gozcu == null ? -1 : gozcu.dogmaSn(),
					gozcu != null && Math.abs(gozcu.dogmaSn() - epik.getAsJsonObject("gozcu").get("ilk").getAsInt()) <= 1);

			// --- İstemciye gelir ---
			c.waitTicks(25);
			ObjektifPayload ist = c.computeOnClient(mc -> ObjektifHud.durum);
			kontrol("istemciye objektif paketi geldi", ist.objektifler().size(), ist.objektifler().size() == d.objektifler().size() && ist.objektifler().size() >= 3);
			int kalan = c.computeOnClient(mc -> ObjektifHud.liste().isEmpty() ? -1 : ObjektifHud.kalan(ObjektifHud.liste().get(0)));
			kontrol("istemci sayaci oyun suresinden hesaplanir", kalan, kalan > 0 && kalan <= epik.getAsJsonObject("ejder").get("ilk").getAsInt());

			// --- Takımlar: ejderha türleri sırayla, ruh, Kadim süresi ---
			s.runOnServer(sv -> {
				Epikler.ejderEkle("mavi", "cehennem");
				Epikler.ejderEkle("mavi", "bulut");
				Epikler.ejderEkle("kirmizi", "okyanus");
				Epikler.ruhVer("kirmizi", "dag");
				Epikler.yonVer(oyuncu(sv));
			});
			c.waitTicks(25);
			ist = c.computeOnClient(mc -> ObjektifHud.durum);
			var mavi = ist.takim(0);
			var kirmizi = ist.takim(1);
			kontrol("mavi takim ejderhalari sirasiyla", mavi.ejderler().size(), mavi.ejderler().equals(java.util.List.of("cehennem", "bulut")));
			kontrol("kirmizi takim ejderhasi ve ruhu", kirmizi.ejderler().size(), kirmizi.ejderler().equals(java.util.List.of("okyanus")) && kirmizi.ruh().equals("dag"));
			kontrol("Kadim Ejderha Yonu suresi takimda gorunur", mavi.kadimBitis(), mavi.kadimBitis() > oyunSn);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot(ekranOnEki + "ust-cubuk");
			c.getInput().holdKey(o -> o.keyPlayerList);
			c.waitTicks(3);
			c.takeScreenshot(ekranOnEki + "tab");
			c.getInput().releaseKey(o -> o.keyPlayerList);

			// --- Ejderha doğunca "canlı", kesilince yeni sayaç ve takımın listesine eklenir ---
			s.runOnServer(sv -> Mac.oyunSuresiAyarla(Math.max(Mac.oyunSuresi(), Epikler.ejderDogacak())));
			s.runCommand("tp @p 40.5 -60 -24.5 180 0");
			c.waitTicks(30);
			var canli = tur(c.computeOnClient(mc -> ObjektifHud.durum), "ejder:");
			kontrol("ejderha dogdu: istemcide canli gostergesi", 0, canli != null && canli.canli());
			String tur = s.computeOnServer(sv -> Epikler.ejder() == null ? "" : Epikler.ejder().element());
			s.runOnServer(sv -> {
				EpikCanavar e = Epikler.ejder();
				e.setHealth(1);
				Hasar.ver(oyuncu(sv), e, 100, Hasar.Tur.FIZIKSEL, true);
			});
			c.waitTicks(30);
			var son = c.computeOnClient(mc -> ObjektifHud.durum);
			var yeni = tur(son, "ejder:");
			kontrol("kesilen ejderha mavi listesinde", son.takim(0).ejderler().size(),
					son.takim(0).ejderler().size() == 3 && son.takim(0).ejderler().get(2).equals(tur));
			kontrol("kesince ejderha sayaci yeniden basladi", yeni == null ? -1 : yeni.dogmaSn(),
					yeni != null && !yeni.canli() && yeni.dogmaSn() - Mac.oyunSuresi() / 20 > 200);
		}
		bitir("Objektif");
	}

	/** Türü (önek) uyan ilk objektif. */
	private static ObjektifPayload.Obj tur(ObjektifPayload d, String onek) {
		for (var o : d.objektifler()) if (o.tur().startsWith(onek)) return o;
		return null;
	}
}
