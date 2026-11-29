package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.EsyaIkonu;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;

/**
 * Eşya ikonları (araclar/esya_ikonlari.py): dükkândaki her eşyanın özgün dokusu jar'da, 16x16 ve hiçbiri bir başkasının
 * aynısı değil; json'daki yedek {@code ikon} gerçek bir Minecraft eşyası. Dokusu olmayan kimlikte EsyaIkonu Minecraft
 * simgesine düşer (uydurma kimlik boş, Minecraft kimliği o eşya). Bütün ikonlar oyunda 16'lık (dükkân/alt panel),
 * 13'lük (Tab) ve 10'luk (maç sonu) boyda çizilip çekilir: "esyaikonu-hepsi".
 */
@Katman(Katman.HIZLI)
public class EsyaIkonuTest extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		List<String> kimlikler = new ArrayList<>(LolVeri.ekonomi().getAsJsonObject("esyalar").keySet());
		kimlikler.removeIf(k -> k.startsWith("_"));

		String[] sonuc = c.computeOnClient(mc -> {
			List<String> eksik = new ArrayList<>(), boyut = new ArrayList<>(), ayni = new ArrayList<>(), ikonsuz = new ArrayList<>();
			Map<String, String> gorulen = new HashMap<>();
			for (String id : kimlikler) {
				Identifier d = EsyaIkonu.doku(id);
				var kaynak = d == null ? java.util.Optional.<net.minecraft.server.packs.resources.Resource>empty()
						: mc.getResourceManager().getResource(d);
				if (kaynak.isEmpty()) {
					eksik.add(id);
				} else {
					try (InputStream in = kaynak.get().open(); NativeImage im = NativeImage.read(in)) {
						if (im.getWidth() != 16 || im.getHeight() != 16) boyut.add(id + "=" + im.getWidth() + "x" + im.getHeight());
						int[] p = new int[im.getWidth() * im.getHeight()];
						for (int y = 0; y < im.getHeight(); y++) for (int x = 0; x < im.getWidth(); x++) p[y * im.getWidth() + x] = im.getPixel(x, y);
						String once = gorulen.putIfAbsent(Arrays.toString(p), id);
						if (once != null) ayni.add(once + "=" + id);
					} catch (Exception e) {
						boyut.add(id + " okunamadi: " + e.getMessage());
					}
				}
				String ikon = LolVeri.esya(id).get("ikon").getAsString();
				Identifier rid = Identifier.tryParse(ikon);
				if (rid == null || !BuiltInRegistries.ITEM.containsKey(rid)) ikonsuz.add(id + "=" + ikon);
			}
			return new String[] {String.join(",", eksik), String.join(",", boyut), String.join(",", ayni), String.join(",", ikonsuz)};
		});
		kontrol("her esyanin dokusu var (" + kimlikler.size() + ")", sonuc[0].isEmpty() ? "-" : sonuc[0], sonuc[0].isEmpty());
		kontrol("dokular 16x16", sonuc[1].isEmpty() ? "-" : sonuc[1], sonuc[1].isEmpty());
		kontrol("hicbir iki ikon ayni degil", sonuc[2].isEmpty() ? "-" : sonuc[2], sonuc[2].isEmpty());
		kontrol("yedek Minecraft ikonu gecerli", sonuc[3].isEmpty() ? "-" : sonuc[3], sonuc[3].isEmpty());

		// Yedek simge ve vitrin için dünya gerekir (ItemStack bileşenleri dünyaya girince bağlanır)
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			// Dokusu olmayan kimlik: Minecraft simgesine düşer
			boolean[] yedek = c.computeOnClient(mc -> new boolean[] {
					EsyaIkonu.doku("uydurma_esya") == null && EsyaIkonu.simge("uydurma_esya").isEmpty(),
					EsyaIkonu.doku("uzun_kilic", d -> false) == null
							&& EsyaIkonu.simge("uzun_kilic").getItem() == BuiltInRegistries.ITEM.getValue(Identifier.tryParse(
									LolVeri.esya("uzun_kilic").get("ikon").getAsString())),
					EsyaIkonu.doku("minecraft:apple") == null && EsyaIkonu.simge("minecraft:apple").is(Items.APPLE),
					EsyaIkonu.doku("uzun_kilic") != null});
			kontrol("uydurma kimlik: doku yok, simge bos", yedek[0], yedek[0]);
			kontrol("dokusuz esya: json ikonu (Minecraft esyasi)", yedek[1], yedek[1]);
			kontrol("Minecraft kimligi: o esya", yedek[2], yedek[2]);
			kontrol("gercek esya: ozgun doku", yedek[3], yedek[3]);

			// Bütün ikonlar oyunda üç boyda (16 dükkân/alt panel, 13 Tab, 10 maç sonu)
			// (1920x1080, GUI 2: her doku pikseli 2x2 ekran pikseli; 13 ve 10'da en yakın piksel)
			int eskiOlcek = c.computeOnClient(mc -> mc.options.guiScale().get());
			c.getInput().resizeWindow(1920, 1080);
			c.runOnClient(mc -> {
				mc.options.guiScale().set(2);
				mc.resizeGui();
				mc.gui.setScreen(new Vitrin(kimlikler));
			});
			c.waitTicks(5);
			c.takeScreenshot("esyaikonu-hepsi");
			c.getInput().resizeWindow(854, 480);
			c.runOnClient(mc -> {
				mc.gui.setScreen(null);
				mc.options.guiScale().set(eskiOlcek);
				mc.resizeGui();
			});
		}
		bitir("Esya ikonu");
	}

	/** Bütün ikonlar koyu dükkân zemininde: her eşya için 16, 13 ve 10 piksellik kare. */
	private static final class Vitrin extends Screen {
		private final List<String> kimlikler;

		Vitrin(List<String> kimlikler) {
			super(Component.literal("esya ikonlari"));
			this.kimlikler = kimlikler;
		}

		@Override
		public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
			g.fill(0, 0, this.width, this.height, 0xFF1A1A20);
			int hucre = 44, sutun = Math.max(1, (this.width - 4) / hucre);
			for (int i = 0; i < kimlikler.size(); i++) {
				int x = 4 + (i % sutun) * hucre, y = 4 + (i / sutun) * 20;
				g.fill(x, y, x + 18, y + 18, 0xC0141418);
				g.outline(x, y, 18, 18, 0xFF4A5A4A);
				EsyaIkonu.ciz(g, kimlikler.get(i), x + 1, y + 1, 16);
				EsyaIkonu.ciz(g, kimlikler.get(i), x + 20, y + 2, 13);
				EsyaIkonu.ciz(g, kimlikler.get(i), x + 34, y + 4, 10);
			}
		}

		@Override
		public boolean isPauseScreen() {
			return false;
		}
	}
}
