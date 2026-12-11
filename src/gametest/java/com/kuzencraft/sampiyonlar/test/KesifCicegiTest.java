package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Totem;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiBitkileri;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * B4: Standart Vadi'de Keşif Çiçeği: harita.json'daki 8 nokta, VadiBitkileri.Tur.KESIF'in koni içinde
 * rakip kukla ve gizli totemi açığa çıkarması, standart Vadi'de hareket hızı vermemesi, ekran görüntüsü.
 */
@Katman(Katman.HIZLI)
public class KesifCicegiTest extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;

			int tanimSayisi = s.computeOnServer(sv -> HaritaTanimi.hazir().bitkiler().kesifCicegi.size());
			kontrol("harita.json 8 kesif cicegi noktasi icerir", tanimSayisi, tanimSayisi == 8);

			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(-40.5, -60, 40.5, -45);
				n.kirmizi = new VadiNoktalari.Us(80.5, -60, -60.5, 135);
				n.ejderCukuru = new VadiNoktalari.Us(50.5, -60, 30.5, 0);
				n.baronCukuru = new VadiNoktalari.Us(-10.5, -60, -50.5, 0);
				n.kamplar = new ArrayList<>(List.of(new VadiNoktalari.KampNoktasi("kurtlar", 15.5, 15.5)));
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);

			// Keşif çiçeğinin doğduğu zamana sar (ilk aralığın üst sınırı + 5 tick)
			int bas = (int) Math.round(VadiBitkileri.veri().getAsJsonObject("kesifCicegi").getAsJsonArray("ilk").get(1).getAsDouble() * 20);
			s.runOnServer(sv -> Mac.oyunSuresiAyarla(bas + 5));
			c.waitTicks(3);

			VadiBitkileri.Bitki kesif = s.computeOnServer(sv -> {
				for (VadiBitkileri.Bitki b : VadiBitkileri.bitkiler()) {
					if (b.tur == VadiBitkileri.Tur.KESIF && b.olgun()) return b;
				}
				return null;
			});
			kontrol("vadi bitkilerinde kesif cicegi dogdu", kesif != null ? 1 : 0, kesif != null);

			Vec3 cicekYer = Vec3.atBottomCenterOf(kesif.yer);
			s.runCommand(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f 0 0", cicekYer.x, cicekYer.y, cicekYer.z - 3.0));
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.mac.Epikler.savasKaydi(oyuncu(sv), sv.overworld().damageSources().generic()));
			c.waitTicks(6); // Üs Koruması kapansın ki hız bonusu yalnız çiçekten ölçülsün
			int rakipId = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Kukla.koy(
					sv.overworld(), cicekYer.add(0, 0, 8.0), 180, Takimlar.KIRMIZI, false).getId());
			Totem rakipTotem = s.computeOnServer(sv -> Totemler.olustur(
					sv.overworld(), cicekYer.add(1.0, 0, 7.0), Takimlar.KIRMIZI, false, null, 2000));
			c.waitTicks(2);

			// Çiçeği patlat (+Z yönündeki koni)
			s.runOnServer(sv -> VadiBitkileri.patlat(oyuncu(sv), kesif));
			c.waitTicks(2);
			f5Ekran("kesif-cicegi");

			boolean kuklaAcik = s.computeOnServer(sv -> EkGorus.acigaMi(Takimlar.MAVI, kuklaVarlik(sv, rakipId)));
			boolean totemAcik = s.computeOnServer(sv -> Totemler.aciga(rakipTotem, Takimlar.MAVI));
			double hizBonus = s.computeOnServer(sv -> st(sv).bonus("hareket"));
			kontrol("standart kesif cicegi konideki rakip kukla ve totemi acar, hiz vermez",
					(int) Math.round(hizBonus * 100), kuklaAcik && totemAcik && Math.abs(hizBonus) < 0.001);

			temizle();
			s.runOnServer(Mac::iptal);
		}
		bitir("Keşif çiçeği (B4)");
	}
}
