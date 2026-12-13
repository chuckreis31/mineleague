package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.AramSecimi;
import com.kuzencraft.sampiyonlar.mac.HaritaSecimi;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacModu;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * ARAM gri kutusunda maç kuran testlerin ortağı (Ar-Ge 26 aşama 4): {@code aram} haritasını kurar, oyuncuyu mavi takımda
 * {@link #sampiyon} ile ARAM maçına sokar (kırmızıda sahte rakip, dalgalar kapalı), {@link #oyun} çalışır, sonunda maçı kapatıp
 * varsayılan haritaya döner.
 */
public abstract class AramTabani extends TestTabani {
	protected static final int DK = 60 * 20;
	protected String sampiyon = "kasif";
	/** Maç başında oyuncunun seçili büyüleri ({@code null}: değiştirme). */
	protected String buyuler;

	/** Maç sürerken (aşama OYUN) yapılan ölçümler. */
	protected abstract void oyun();

	/** Harita kurulduktan sonra, maça katılmadan (aşama BEKLEME). */
	protected void macOncesi() {}

	/** Şampiyon seçimi sürerken ({@code Mac.baslat}'tan hemen sonra, aşama SECIM). */
	protected void secim() {}

	/** Haritasız ölçümler (dünya açılmadan). */
	protected void kurallar() {}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		kurallar();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			try {
				if (haritaKur()) mac();
			} finally {
				s.runOnServer(Mac::iptal);
				c.waitTicks(5);
				s.runOnServer(sv -> HaritaSecimi.sec(sv, HaritaTanimi.varsayilan().kimlik()));
			}
		}
		bitir(getClass().getSimpleName());
	}

	private boolean haritaKur() {
		s.runCommand("vadi harita aram");
		s.runCommand("vadi kur onay");
		int bekle = 0;
		while (s.computeOnServer(x -> VadiHaritasi.kuruluyor()) && bekle < 20 * 120) {
			c.waitTicks(10);
			bekle += 10;
		}
		boolean hazir = s.computeOnServer(x -> {
			VadiNoktalari.unut();
			return VadiNoktalari.get(x).hazir() && "aram".equals(VadiNoktalari.get(x).harita);
		});
		kontrol("ARAM haritası kuruldu", "", hazir);
		return hazir;
	}

	private void mac() {
		UUID rakip = UUID.randomUUID();
		macOncesi();
		s.runCommand("execute as @p run vadi katil mavi");
		s.runCommand("gamemode survival @a");
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			if (buyuler != null) oyuncu(sv).setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, buyuler);
		});
		String hata = s.computeOnServer(Mac::baslat);
		secim();
		// baslat şampiyonu bırakır: ARAM seçiminde istenen şampiyon oyuncunun kartlarına konup alınır (yoksa rastgele kart gelirdi)
		s.runOnServer(sv -> {
			if (!AramSecimi.secti(oyuncu(sv).getUUID())) AramSecimi.testKarti(oyuncu(sv), sampiyon);
			Mac.onSecimYap(oyuncu(sv), sampiyon);
		});
		c.waitTicks(3);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> {
			Mac.testSatiri(rakip, Takimlar.KIRMIZI, "Rakip", "");
			Minyonlar.dalgalarKapali = true;
			Mac.secimSayaci(1);
		});
		c.waitTicks(10);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		try {
			boolean basladi = s.computeOnServer(sv -> Mac.asama() == Mac.Asama.OYUN && MacModu.aram());
			kontrol("ARAM maçı başladı" + (hata == null ? "" : " (" + hata + ")"), "", basladi);
			if (basladi) oyun();
		} finally {
			s.runOnServer(sv -> {
				Mac.testSatiri(rakip, null, null, null);
				Minyonlar.dalgalarKapali = false;
			});
		}
		s.runOnServer(Mac::iptal);
		c.waitTicks(5);
		s.runCommand("execute as @p run vadi ayril");
	}
}
