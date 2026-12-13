package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Gecitler;
import com.kuzencraft.sampiyonlar.mac.HaritaSecimi;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.NexusEngeli;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiMaskesi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.kuzencraft.sampiyonlar.network.MinimapPayload;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Ar-Ge 26 §2 (ARAM aşama 1): motor çok haritalı. Test kaynağındaki küçük ek harita ({@code harita_test_tek.json}, jar'a girmez)
 * seçilince üs, koridor, yapı, geçit, nexus engeli, ulti yolu (maske) ve minimap paketi onun tanımından gelir; her haritanın kurulum
 * kaydı ayrı dosyadadır (SR'ninkine dokunulmaz); seçim dünyaya yazılır; gerçek dünyada bir anda tek yerleşim (varsayılanınki
 * dururken ek harita seçilince yerleşim alanı korunur, ek haritayla yerleşim komutu durur; ARAM'ın kendi yerleşimi:
 * AramYerlesimTest); varsayılana dönünce her şey eskisi gibi.
 */
@Katman(Katman.HIZLI)
public class CokHaritaTest extends TestTabani {
	private static final String EK = "test_tek";
	/** Varsayılan haritanın (SR) ana dünyaya yerleşimi (VadiYerlesimTest ile aynı). */
	private static final VadiYerlesimi YER = new VadiYerlesimi("minecraft:overworld", 400, -71, 0);

	@Override
	public void runTest(ClientGameTestContext context) {
		TumTestler.haritaTanimiGerekli();
		c = context;
		katalog();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			try {
				secim();
			} finally {
				s.runOnServer(sv -> HaritaSecimi.sec(sv, HaritaTanimi.varsayilan().kimlik()));
			}
		}
		bitir("Çok harita");
	}

	/** Sunucusuz: tanım kataloğu ve minimap paketinin teli. */
	private void katalog() {
		HaritaTanimi v = HaritaTanimi.varsayilan(), e = HaritaTanimi.al(EK);
		kontrol("varsayılan = harita.json, hazir() varsayılan", v.kimlik(), v.var() && HaritaTanimi.hazir() == v && HaritaTanimi.al(v.kimlik()) == v);
		kontrol("ek harita okunur (test kaynağı)", e.kimlik() + " yapı " + e.yapilar().size(),
				e.var() && EK.equals(e.kimlik()) && e.yapilar().size() == 2 && e.cerceve().minX() == 2000);
		kontrol("bilinmeyen / geçersiz kimlik boş", "", !HaritaTanimi.al("yok_boyle").var() && !HaritaTanimi.al("../harita").var());
		kontrol("bilinen haritalarda varsayılan", HaritaTanimi.kimlikler(), HaritaTanimi.kimlikler().contains(v.kimlik()));

		for (MinimapPayload p : List.of(new MinimapPayload(MinimapPayload.DOKU_INDIRILEN, EK, List.of()),
				new MinimapPayload(MinimapPayload.DOKU_INDIRILEN, List.of()), new MinimapPayload(MinimapPayload.DOKU_YOK, List.of()))) {
			var b = io.netty.buffer.Unpooled.buffer();
			MinimapPayload.CODEC.encode(b, p);
			MinimapPayload geri = MinimapPayload.CODEC.decode(b);
			kontrol("minimap paketi teli (doku " + p.doku() + ", harita '" + p.harita() + "')", geri.harita(), geri.equals(p) && b.readableBytes() == 0);
		}
	}

	private void secim() {
		// Varsayılan haritanın kaydı: ana dünyaya yerleşik (yerleşim alanı ek harita seçiliyken de korunmalı)
		String srDosya = s.computeOnServer(sv -> {
			VadiNoktalari n = VadiNoktalari.vadiHaritasi(HaritaTanimi.varsayilan());
			n.yerlesimAyarla(YER);
			VadiNoktalari.kaydet(sv, n);
			return okuDosya(sv.getWorldPath(LevelResource.ROOT).resolve("sampiyonlar_vadi.json"));
		});
		int srGecit = Gecitler.gecitler().length, srNexus = NexusEngeli.yapilar().size();

		String hata = s.computeOnServer(sv -> String.valueOf(HaritaSecimi.sec(sv, "yok_boyle")));
		kontrol("bilinmeyen harita seçilemez", hata, !"null".equals(hata) && HaritaTanimi.varsayilanSecili());

		hata = s.computeOnServer(sv -> String.valueOf(HaritaSecimi.sec(sv, EK)));
		kontrol("ek harita seçilir", hata, "null".equals(hata) && EK.equals(HaritaTanimi.hazir().kimlik()) && !HaritaTanimi.varsayilanSecili());

		String bos = s.computeOnServer(sv -> String.valueOf(VadiNoktalari.get(sv).mavi));
		kontrol("ek haritanın kaydı ayrı (henüz kurulmamış: boş)", bos, "null".equals(bos));

		String ek = s.computeOnServer(sv -> {
			VadiNoktalari n = VadiNoktalari.vadiHaritasi();
			n.boyut = VadiYerlesimi.AYRI_BOYUT.dunya();
			VadiNoktalari.kaydet(sv, n);
			VadiNoktalari.unut(); // diskten yeniden okusun
			VadiNoktalari g = VadiNoktalari.get(sv);
			Path kok = sv.getWorldPath(LevelResource.ROOT);
			return g.harita + " " + g.us(Takimlar.MAVI).x + " " + g.yapilar().size() + " " + g.koridor("orta").get(1).x + " " + g.vadiMi()
					+ " " + Files.exists(kok.resolve("sampiyonlar_vadi_" + EK + ".json"));
		});
		kontrol("ek harita: kaydı kendi dosyasında, noktalar tanımından", ek, ek.equals(EK + " 2004.5 2 2032.0 true true"));

		String srSonra = s.computeOnServer(sv -> okuDosya(sv.getWorldPath(LevelResource.ROOT).resolve("sampiyonlar_vadi.json")));
		kontrol("varsayılanın kaydına dokunulmadı", srSonra.length(), srSonra.equals(srDosya));

		Gecitler.Gecit[] g = Gecitler.gecitler();
		kontrol("geçitler seçili haritadan", g.length + " (SR " + srGecit + ")", g.length == 1 && g[0].takim().equals(Takimlar.MAVI) && srGecit != 1);
		kontrol("nexus engeli seçili haritadan", NexusEngeli.yapilar().size() + " (SR " + srNexus + ")",
				NexusEngeli.yapilar().size() == 1 && NexusEngeli.yapilar().get(0).x() == 2010.5);

		// Ulti yolu: ek haritanın maskesi yok = bütün çerçeve; ortadan +x'e giden çizgi çerçevenin kenarında (x 2064) biter
		double yol = VadiMaskesi.yolBoyu(HaritaTanimi.hazir(), 2032.5, 16.5, 1, 0, 200);
		kontrol("ulti yolu seçili haritanın sınırında", yol, Math.abs(yol - 31.5) < 0.5);

		String alan = s.computeOnServer(sv -> {
			VadiNoktalari.unut();
			VadiNoktalari.get(sv);
			return String.valueOf(VadiAlani.sunucuYerlesimi(sv));
		});
		kontrol("ek harita seçiliyken varsayılanın yerleşim alanı korunur", alan, YER.toString().equals(alan));
		String yerlesim = s.computeOnServer(sv -> String.valueOf(HaritaSecimi.yerlesimHatasi(sv)));
		kontrol("varsayılanın yerleşimi dururken ek haritayla yerleşim yok", yerlesim, yerlesim.contains("harita_yerlesim_baska"));

		String dosya = s.computeOnServer(sv -> okuDosya(sv.getWorldPath(LevelResource.ROOT).resolve(HaritaSecimi.DOSYA)));
		kontrol("seçim dünyaya yazılır", dosya, dosya.contains(EK));

		String geri = s.computeOnServer(sv -> {
			String h = HaritaSecimi.sec(sv, HaritaTanimi.varsayilan().kimlik());
			VadiNoktalari n = VadiNoktalari.get(sv);
			return h + " " + n.harita + " " + n.yerlestirildi + " " + n.yerlesim().kx();
		});
		kontrol("varsayılana dönüş: kendi kaydı (yerleşim) geri gelir", geri,
				geri.equals("null " + HaritaTanimi.varsayilan().kimlik() + " true 400") && HaritaTanimi.varsayilanSecili());
		kontrol("varsayılana dönüş: geçit / nexus engeli eskisi gibi", Gecitler.gecitler().length + " / " + NexusEngeli.yapilar().size(),
				Gecitler.gecitler().length == srGecit && NexusEngeli.yapilar().size() == srNexus);
	}

	private static String okuDosya(Path p) {
		try {
			return Files.exists(p) ? Files.readString(p) : "";
		} catch (java.io.IOException e) {
			return "HATA " + e.getMessage();
		}
	}
}
