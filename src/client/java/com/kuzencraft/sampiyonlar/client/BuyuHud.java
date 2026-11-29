package com.kuzencraft.sampiyonlar.client;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.network.BuyuDurumPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Sihirdar büyüleri: alt panelde yeteneklerin sağında iki yuva (G, H; LoL'deki D/F yeri); beklemede saat yönünde gölge ve saniye. */
public class BuyuHud implements HudElement {
	public static volatile BuyuDurumPayload durum = BuyuDurumPayload.BOS;
	private static final int KUTU = AltPanel.BUYU;

	/** Büyünün simgesi (Minecraft eşyası). */
	public static ItemStack simge(String id) {
		JsonObject b = LolVeri.sihirdarBuyuleri().getAsJsonObject("buyuler").getAsJsonObject(id);
		if (b == null) return ItemStack.EMPTY;
		Identifier rid = Identifier.tryParse(b.get("ikon").getAsString());
		return rid != null && BuiltInRegistries.ITEM.containsKey(rid) ? new ItemStack(BuiltInRegistries.ITEM.getValue(rid)) : ItemStack.EMPTY;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		BuyuDurumPayload d = durum;
		Minecraft mc = Minecraft.getInstance();
		if (d.buyuler().size() < 2 || mc.player == null || SampiyonlarClient.durum.sampiyon().isEmpty()) return;
		Font f = mc.font;
		if (AltPanel.gorunur()) {
			AltPanel.ac(g);
			String[] tus = {tusEtiketi(0), tusEtiketi(1)};
			int y0 = AltPanel.BUYU_Y;
			for (int i = 0; i < 2; i++) {
				int x = AltPanel.BUYU_X + i * AltPanel.BUYU_ARA;
				boolean serbest = d.serbest() && d.buyuler().get(i).equals("isinlanma");
				AltPanel.yuva(g, x, y0, KUTU, serbest ? 0xFFC070FF : AltPanel.KENAR);
				g.item(simge(d.buyuler().get(i)), x + 1, y0 + 1);
				int kalan = d.kalan().get(i), toplam = Math.max(1, d.toplam().get(i));
				if (kalan > 0) {
					AltPanel.saatKarartmasi(g, x, y0, KUTU, kalan / (double) toplam);
					AltPanel.beklemeYazisi(g, f, x, y0, KUTU, kalan);
				}
				if (d.buyuler().get(i).equals("carpma")) g.text(f, String.valueOf(d.carpmaYuk()), x + KUTU - 6, y0 + KUTU - 8, 0xFFFFD060, true);
				String t = tus[i].length() > 2 ? tus[i].substring(0, 2) : tus[i];
				// Tuş harfi yuvanın altında (LoL: D / F)
				AltPanel.kucukYazi(g, f, t, x + KUTU / 2F - f.width(t) * 0.7F / 2, y0 + KUTU + 2, 0.7F, AltPanel.SOLUK, false);
			}
			g.pose().popMatrix();
		}
		// Işınlanma kanalı: ekranın ortasında altta dolan çubuk (geri çağırma çubuğu gibi)
		if (d.kanal() > 0 && d.kanalToplam() > 0) {
			int w = 120, h = 6, x = g.guiWidth() / 2 - w / 2, y = g.guiHeight() / 2 + 30;
			double oran = 1 - d.kanal() / (double) d.kanalToplam();
			g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xC0000000);
			g.fill(x, y, x + (int) Math.round(w * oran), y + h, d.serbest() ? 0xFFC070FF : 0xFF9A5CFF);
			String yazi = net.minecraft.client.resources.language.I18n.get(d.serbest() ? "sampiyonlar.hud.serbest_isinlanma" : "sampiyonlar.hud.isinlanma",
					String.format("%.1f", d.kanal() / 20.0));
			g.centeredText(f, yazi, g.guiWidth() / 2, y - 11, 0xFFE8D8FF);
		}
	}

	/** Büyü yuvasının tuş etiketi (Kontroller'deki atamaya göre; varsayılan F/G). */
	public static String tusEtiketi(int yuva) {
		String s = SampiyonlarClient.BUYU_TUSLARI[yuva].getTranslatedKeyMessage().getString();
		return s.length() > 2 ? s.substring(0, 2) : s;
	}
}
