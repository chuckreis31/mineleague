package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/**
 * Çeviri: oyun dili Türkçeyken bütün mod anahtarları tr_tr.json'daki metni, İngilizceyken en_us.json'dakini verir;
 * sunucunun gönderdiği translatable mesaj istemcinin dilinde çözülür. Türkçe dilde MacTest'i bir kez daha
 * çalıştırır (ekran görüntüleri "tr-mac-*"); varsayılan (İngilizce) olanlar MacTest'in "mac-*" görüntüleri.
 */
@Katman(Katman.GECE)
public class DilTest extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		try {
			dilKontrol(context, "en_us");
			dilKontrol(context, "tr_tr");
			// Sunucu tarafında kurulan mesaj (sayı argümanlı) istemcinin dilinde
			String mesaj = context.computeOnClient(mc -> Component.translatable("sampiyonlar.mac.yeniden_dogma", 7).getString());
			if (!mesaj.equals("Yeniden doğma: 7 sn")) hatalar.add("tr argümanlı mesaj: " + mesaj);
			// json'daki adlar (% işaretli açıklama dahil) Türkçede json'daki metin
			String[] json = context.computeOnClient(mc -> new String[] {com.kuzencraft.sampiyonlar.Ceviri.esyaAdi("uzun_kilic").getString(),
					com.kuzencraft.sampiyonlar.Ceviri.esyaAciklamasi("ruzgar_yavrusu").getString(),
					com.kuzencraft.sampiyonlar.Ceviri.buyuAdi("sicrama").getString()});
			if (!json[0].equals("Demir Kısa Kılıç")) hatalar.add("tr esya adi: " + json[0]);
			if (!json[1].equals(com.kuzencraft.sampiyonlar.stat.LolVeri.esya("ruzgar_yavrusu").get("aciklama").getAsString())) {
				hatalar.add("tr esya aciklamasi: " + json[1]);
			}
			if (!json[2].equals("Sıçrama")) hatalar.add("tr buyu adi: " + json[2]);
			sampiyonKontrol(context, "Kara Büyücü", "Fesat Küresi", "Kara Büyücü bu maçta yasaklandı.", "Yetersiz altın (5 / 10).");
			// Türkçe ekranlar (İngilizceleri DukkanTest / BuyuTest görüntülerinde)
			try (var dunya = context.worldBuilder().create()) { // eşya simgeleri dünya olmadan çizilemez
				dunya.getConnection().waitForChunksRender();
				context.runOnClient(mc -> mc.gui.setScreen(new com.kuzencraft.sampiyonlar.client.DukkanEkrani()));
				context.waitTicks(3);
				context.takeScreenshot("tr-dukkan-ekrani");
				context.runOnClient(mc -> mc.gui.setScreen(new com.kuzencraft.sampiyonlar.client.BuyuSecimEkrani(null)));
				context.waitTicks(3);
				context.takeScreenshot("tr-buyu-secim-ekrani");
				context.runOnClient(mc -> mc.gui.setScreen(null));
			}
			MacTest mac = new MacTest();
			mac.onEk = "tr-";
			mac.runTest(context);
			// İngilizcede de json adları çevrili
			dilSec(context, "en_us");
			String en = context.computeOnClient(mc -> com.kuzencraft.sampiyonlar.Ceviri.esyaAdi("uzun_kilic").getString());
			if (!en.equals("Iron Shortblade")) hatalar.add("en esya adi: " + en);
			sampiyonKontrol(context, "Dark Sorcerer", "Wicked Orb", "The Dark Sorcerer is banned this match.", "Not enough gold (5 / 10).");
		} finally {
			dilSec(context, "en_us");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Çeviri testleri başarısız: " + hatalar);
	}

	/**
	 * Şampiyon adı/yetenek adı (şampiyon sınıfındaki Türkçe kaynak) ve String dönen kontrollerin çevrilebilir mesaj kodu
	 * (Ceviri.kod → Ceviri.coz) o anki dilde.
	 */
	private void sampiyonKontrol(ClientGameTestContext context, String ad, String yetenek, String yasak, String altin) {
		String[] s = context.computeOnClient(mc -> {
			var c = com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get("kara_buyucu"); // iki içerik setinde de adı aynı
			return new String[] {com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(c).getString(),
					com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(c, 0).getString(),
					com.kuzencraft.sampiyonlar.Ceviri.coz(com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.secim_mesaj.yasakli",
							com.kuzencraft.sampiyonlar.Ceviri.sampiyon(c))).getString(),
					com.kuzencraft.sampiyonlar.Ceviri.coz(com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.yetersiz_altin_mesaj", 5, 10)).getString()};
		});
		String[] bekl = {ad, yetenek, yasak, altin};
		for (int i = 0; i < bekl.length; i++) if (!s[i].equals(bekl[i])) hatalar.add("sampiyon/kod " + i + ": " + s[i] + " (beklenen " + bekl[i] + ")");
	}

	private void dilKontrol(ClientGameTestContext context, String dil) {
		dilSec(context, dil);
		JsonObject beklenen = dosya(dil);
		List<String> yanlis = context.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			Language dilNesnesi = Language.getInstance();
			for (String k : beklenen.keySet()) {
				String olan = dilNesnesi.getOrDefault(k);
				if (!olan.equals(beklenen.get(k).getAsString())) l.add(dil + " " + k + " = " + olan);
			}
			return l;
		});
		hatalar.addAll(yanlis);
		String altin = context.computeOnClient(mc -> I18n.get("sampiyonlar.hud.altin", 125));
		String bekl = dil.equals("tr_tr") ? "125 altın" : "125 gold";
		if (!altin.equals(bekl)) hatalar.add(dil + " hud.altin: " + altin);
		String nexus = context.computeOnClient(mc -> I18n.get("sampiyonlar.hud.nexus", "Nexus", 80));
		bekl = dil.equals("tr_tr") ? "Nexus %80" : "Nexus 80%";
		if (!nexus.equals(bekl)) hatalar.add(dil + " hud.nexus: " + nexus);
		// Bütün mod varlıklarının adı çevrili olsun (Xaero gibi minimaplar ham "entity.sampiyonlar.kule" gösteriyordu)
		List<String> adsiz = context.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			for (var tur : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
				var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(tur);
				if (!"sampiyonlar".equals(id.getNamespace())) continue;
				String ad = tur.getDescription().getString();
				if (ad.startsWith("entity.")) l.add(dil + " varlık adı yok: " + id);
			}
			return l;
		});
		hatalar.addAll(adsiz);
	}

	private static void dilSec(ClientGameTestContext context, String dil) {
		context.runOnClient(mc -> {
			mc.options.languageCode = dil;
			mc.getLanguageManager().setSelected(dil);
			mc.reloadResourcePacks();
		});
		String hedef = dosya(dil).get("sampiyonlar.tab.altin").getAsString();
		context.waitFor(mc -> mc.gui.overlay() == null && Language.getInstance().getOrDefault("sampiyonlar.tab.altin").equals(hedef), 20 * 60);
	}

	private static JsonObject dosya(String dil) {
		try (var in = DilTest.class.getResourceAsStream("/assets/sampiyonlar/lang/" + dil + ".json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			throw new RuntimeException(dil, e);
		}
	}
}
