package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Totem;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * B3: Uzak Görüş Dönüşümü (mavi totem): 9. seviye şartı, 3 gizli totem sınırını etkilememesi, ilk 2 sn 800 → 500
 * görüş, rakip şampiyon yaklaşınca 3 sn 800 uyarı görüşü ve kırılması, ekran görüntüsü.
 */
@Katman(Katman.HIZLI)
public class UzakGorusTest extends TestTabani {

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
				n.kirmizi = new VadiNoktalari.Us(120.5, -60, 120.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);

			JsonObject ug = LolVeri.gorus().getAsJsonObject("uzakGorus");
			int seviye = ug.get("seviye").getAsInt();
			double ilkBlok = LolVeri.blok(ug.get("ilkGorus").getAsDouble());
			double normalBlok = LolVeri.blok(ug.get("gorus").getAsDouble());
			int ilkTick = (int) Math.round(ug.get("ilkSure").getAsDouble() * 20);
			int uyariTick = (int) Math.round(ug.get("uyariSure").getAsDouble() * 20);

			// Seviye 1'de değişim reddedilir
			String erkenHata = s.computeOnServer(sv -> Totemler.degistir(oyuncu(sv), Totemler.UZAK));
			kontrol("seviye " + seviye + " altinda uzak gorus alinmaz", erkenHata != null ? 1 : 0, erkenHata != null);

			// Seviye 9'a çıkar ve Uzak Görüş Dönüşümü al
			String degisHata = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				st(sv).seviye = seviye;
				StatMotoru.uygula(p, st(sv));
				return Totemler.degistir(p, Totemler.UZAK);
			});
			kontrol("seviye 9da uzak goruse gecildi: " + degisHata, degisHata == null ? 1 : 0, degisHata == null);

			// Önceden 3 gizli totem varken bile uzak totem koyulabilmeli
			s.runCommand("tp @p 20.5 -60 20.5 0 0");
			c.waitTicks(2);
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				for (int i = 0; i < 3; i++) {
					Totemler.olustur(sv.overworld(), p.position().add(10 + i * 2, 0, 10), Takimlar.MAVI, false, p.getUUID(), 2000);
				}
			});
			String koyHata = s.computeOnServer(sv -> Totemler.uzakKoy(oyuncu(sv)));
			c.waitTicks(4);
			Totem uzak = s.computeOnServer(sv -> {
				for (Totem t : Totemler.canli()) if (t.uzak()) return t;
				return null;
			});
			double gorusTaban = s.computeOnServer(sv -> uzak == null ? 0 : Totemler.gorus(uzak));
			boolean ilkEkAcik = s.computeOnServer(sv -> EkGorus.kaynaklar(sv, Takimlar.MAVI).stream()
					.anyMatch(k -> Math.abs(k.yaricap() - ilkBlok) < 0.1));
			kontrol("3 gizli totem varken uzak totem koyuldu, taban gorus " + Math.round(normalBlok) + " ve ilk 2sn ek gorus " + Math.round(ilkBlok),
					(int) Math.round(gorusTaban),
					koyHata == null && uzak != null && Math.abs(gorusTaban - normalBlok) < 0.1 && ilkEkAcik);

			f5Ekran("uzak-gorus-totem");

			// Birleşim düzeltmesi 3: Uzak Görüş totemi gizli totem sınırına sayılmaz. Uzak totem en eski totem olana dek gizli
			// totem dikilir (sınır + 0 kadar yeni totem: eski hatada sıra uzak toteme gelip onu kırardı)
			int gizliSinir = LolVeri.gorus().get("gizliSinir").getAsInt();
			int[] sinir = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				int dikilen = 0;
				for (int i = 0; i < gizliSinir; i++) if (Totemler.koy(p, false) != null) dikilen++;
				int gizli = 0;
				for (Totem t : Totemler.canli()) if (p.getUUID().equals(t.sahip()) && !t.uzak() && !t.kontrol()) gizli++;
				return new int[] {dikilen, gizli, uzak.isAlive() && Totemler.canli().contains(uzak) ? 1 : 0};
			});
			kontrol("(birlesim 3) " + sinir[0] + " gizli totem daha dikildi: uzak totem duruyor", sinir[2], sinir[0] == gizliSinir && sinir[2] == 1);
			kontrol("(birlesim 3) gizli totem siniri yalniz gizli totemleri sayar (" + sinir[1] + " = " + gizliSinir + ")", sinir[1], sinir[1] == gizliSinir);

			// 2 sn geçince ilk ek görüş alanı kapanır, taban görüş 500 birim (~8.93 blok) kalır
			c.waitTicks(ilkTick + 2);
			boolean ilkEkBitti = s.computeOnServer(sv -> EkGorus.kaynaklar(sv, Takimlar.MAVI).stream()
					.noneMatch(k -> Math.abs(k.yaricap() - ilkBlok) < 0.1));
			double gorusSonra = s.computeOnServer(sv -> Totemler.gorus(uzak));
			kontrol("ilk sure sonrasi ek gorus biter, normal gorus kalir", (int) Math.round(gorusSonra),
					ilkEkBitti && Math.abs(gorusSonra - normalBlok) < 0.1);

			// Rakip kukla yakına gelince 800 uyarı görüşü ve uyariSure sonra kırılma
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Kukla.koy(
					sv.overworld(), uzak.position().add(1, 0, 0), 180, Takimlar.KIRMIZI, false));
			c.waitTicks(3);
			boolean uyariEkAcik = s.computeOnServer(sv -> EkGorus.kaynaklar(sv, Takimlar.MAVI).stream()
					.anyMatch(k -> Math.abs(k.yaricap() - ilkBlok) < 0.1));
			kontrol("rakip girince uyari ek gorusu = " + Math.round(ilkBlok), uyariEkAcik ? 1 : 0, uyariEkAcik);

			c.waitTicks(uyariTick + 4);
			boolean kirildi = s.computeOnServer(sv -> !uzak.isAlive() || !Totemler.canli().contains(uzak));
			kontrol("uyari suresi bitince uzak totem kirildi", kirildi ? 1 : 0, kirildi);

			temizle();
			s.runOnServer(Mac::iptal);
		}
		bitir("Uzak görüş dönüşümü (B3)");
	}
}
