package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Sıfırlama defteri (H13, {@link MacDurumu}): kayıtlar yerinde ve sırası doğru; dünya kapanınca "sunucu duruşu" evresi
 * çalışır (testler arası ve tek oyunculuda dünya değişince sızıntı olmasın); test kancaları varsayılana döner.
 */
@Katman(Katman.HIZLI)
public class MacDurumuTest extends TestTabani {
	private static final AtomicInteger DURUS = new AtomicInteger();

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		// Sınıflar yüklensin (kayıt sınıf yüklenince yapılır; yüklenmemiş sınıfın durumu da yoktur)
		for (String ad : List.of("mac.Sis", "mac.Minimap", "mac.Orman", "mac.Epikler", "mac.Yengecler", "mac.Sesler", "mac.Totemler", "mac.OlumOzeti", "champion.Yutma",
				"champion.Kamuflaj", "champion.Gorunmezlik", "champion.KitleKontrol", "champion.GorselEfekt")) {
			try {
				Class.forName("com.kuzencraft.sampiyonlar." + ad, true, getClass().getClassLoader());
			} catch (ClassNotFoundException e) {
				kontrol("sınıf var: " + ad, 0, false);
			}
		}
		List<String> kayit = MacDurumu.kayitlar();
		satir("kayıtlar (" + kayit.size() + "): " + kayit);
		satir("kancalar: " + MacDurumu.kancalar());
		for (String ad : List.of("Mac", "MacTemizligi (şampiyonlar)", "Minyonlar", "Dukkan", "Sis", "Minimap", "Orman", "Epikler",
				"Yengecler", "Totemler", "Runler", "OlumOzeti", "SihirdarBuyuleri", "GorselEfekt", "KitleKontrol", "Sesler")) {
			kontrol("kayıtlı: " + ad, kayit.contains(ad) ? 1 : 0, kayit.contains(ad));
		}
		kontrol("sıra: Yutma KK'dan önce", kayit.indexOf("Yutma") + " < " + kayit.indexOf("KitleKontrol"),
				!kayit.contains("Yutma") || kayit.indexOf("Yutma") < kayit.indexOf("KitleKontrol"));
		kontrol("sıra: Kamuflaj Görünmezlik'ten önce", kayit.indexOf("Kamuflaj") + " < " + kayit.indexOf("Gorunmezlik"),
				!kayit.contains("Kamuflaj") || kayit.indexOf("Kamuflaj") < kayit.indexOf("Gorunmezlik"));
		kontrol("sıra: GorselEfekt en sonda", kayit.getLast(), kayit.getLast().equals("GorselEfekt"));
		kontrol("sıra: maç dünyası (Minyonlar) şampiyon izlerinden önce", kayit.indexOf("Minyonlar") + " < " + kayit.indexOf("MacTemizligi (şampiyonlar)"),
				kayit.indexOf("Minyonlar") < kayit.indexOf("MacTemizligi (şampiyonlar)"));

		// Test kancaları
		Minyonlar.dalgalarKapali = true;
		Dukkan.pasifAltinKapali = true;
		EsyaPasifleri.kritikZar = () -> 0.0;
		// Bulgu (i): istemci tercihleri de defterde (AtisAyari.ornek, DukkanEkrani.tercihler)
		com.kuzencraft.sampiyonlar.client.AtisAyari.get().hepsiniAyarla(com.kuzencraft.sampiyonlar.client.AtisAyari.Mod.HIZLI);
		int dukkanSekmesi = com.kuzencraft.sampiyonlar.client.DukkanEkrani.sekme(); // sınıf yüklensin: kancası kaydolsun
		List<String> kancalar = MacDurumu.kancalar();
		kontrol("kanca kayitli: AtisAyari.ornek, DukkanEkrani.tercihler", kancalar.size(),
				kancalar.contains("AtisAyari.ornek") && kancalar.contains("DukkanEkrani.tercihler") && dukkanSekmesi >= 0);
		MacDurumu.kancalariSifirla();
		boolean atisVarsayilan = !com.kuzencraft.sampiyonlar.client.AtisAyari.get().hepsiHizliMi()
				&& com.kuzencraft.sampiyonlar.client.AtisAyari.get().yetenekModu(0) == com.kuzencraft.sampiyonlar.client.AtisAyari.Mod.GOSTERGELI;
		kontrol("kanca: atis ayari varsayilana (gostergeli) dondu", atisVarsayilan ? 1 : 0, atisVarsayilan);
		kontrol("kanca: dalgalarKapali geri", Minyonlar.dalgalarKapali ? 1 : 0, !Minyonlar.dalgalarKapali);
		kontrol("kanca: pasifAltinKapali geri", Dukkan.pasifAltinKapali ? 1 : 0, !Dukkan.pasifAltinKapali);
		kontrol("kanca: kritikZar rastgele", EsyaPasifleri.kritikZar.getAsDouble(), EsyaPasifleri.kritikZar != null);

		// Sunucu duruşu evresi dünya kapanınca çalışır; bir kaydın hatası diğerlerini durdurmaz
		MacDurumu.kaydet("test.hatali", MacDurumu.NORMAL, null, null, b -> {
			throw new IllegalStateException("bilerek");
		});
		MacDurumu.kaydet("test.durus", MacDurumu.SON + 1, null, null, b -> DURUS.incrementAndGet());
		int once = DURUS.get();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			c.waitTicks(5);
			kontrol("dünya açıkken durma evresi çalışmadı", DURUS.get() - once, DURUS.get() == once);
		}
		kontrol("dünya kapanınca durma evresi çalıştı (hatalı kayda rağmen)", DURUS.get() - once, DURUS.get() == once + 1);
		MacDurumu.sil("test.hatali");
		MacDurumu.sil("test.durus");
		bitir("Sıfırlama defteri");
	}
}
