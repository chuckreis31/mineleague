package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.EvrimDurumPayload;
import com.kuzencraft.sampiyonlar.network.EvrimSecPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

/**
 * Yetenek evrimi istemcisi (Parti 20, sunucu {@code champion/YetenekEvrimi}): sunucudan gelen {@link EvrimDurumPayload},
 * alt paneldeki yetenek ikonlarının üstüne <b>HUD işareti</b> (evrilmiş yuva: mor çerçeve + köşede elmas; süren evrim:
 * ikonun üstünde dolan çubuk; harcanacak puan: "EVRİM +N [Y]" yazısı ve seçilebilen yuvaların üstünde mor ok) ve
 * {@link #TUS} (varsayılan Y) ile {@link EvrimSecimEkrani}. Durum {@link IstemciDurumu#sifirla} ile silinir.
 */
public final class EvrimHud implements HudElement {
	public static volatile EvrimDurumPayload durum = EvrimDurumPayload.BOS;
	/** Son paketin geldiği istemci tick'i (süren evrimin kalanını istemci sayar). */
	private static long alindi;
	private static long tick;
	public static final int MOR = 0xFFC070FF, MOR_KOYU = 0xFF6A2EA0;
	/** Evrim seçim ekranı (LoL'de evrim yetenek üstündeki düğmeyle; burada tek tuş). Vanilya ve modda boş tuş. */
	public static final KeyMapping TUS = new KeyMapping("key.sampiyonlar.evrim", InputConstants.KEY_Y, SampiyonlarClient.KATEGORI);

	static void kaydet() {
		KeyMappingHelper.registerKeyMapping(TUS);
		ClientPlayNetworking.registerGlobalReceiver(EvrimDurumPayload.TYPE, (payload, context) -> {
			durum = payload;
			alindi = tick;
			com.kuzencraft.sampiyonlar.champion.YetenekEvrimi.istemciSampiyon = payload.sampiyon();
			com.kuzencraft.sampiyonlar.champion.YetenekEvrimi.istemciEvrilen = payload.evrilen();
		});
		HudElementRegistry.attachElementAfter(Sampiyonlar.id("yetenek_hud"), Sampiyonlar.id("evrim_hud"), new EvrimHud());
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			tick++;
			for (int t = TusOku.basis(TUS); t > 0; t--) {
				if (!SampiyonlarClient.modEtkin() || mc.player == null || mc.gui.screen() != null) continue;
				if (durum.sampiyon().isEmpty()) {
					mc.player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("sampiyonlar.evrim.yok"));
					continue;
				}
				mc.gui.setScreen(new EvrimSecimEkrani(null));
			}
		});
	}

	public static void sifirla() {
		durum = EvrimDurumPayload.BOS;
		com.kuzencraft.sampiyonlar.champion.YetenekEvrimi.istemciSampiyon = "";
		com.kuzencraft.sampiyonlar.champion.YetenekEvrimi.istemciEvrilen = 0;
		alindi = tick;
	}

	/** Süren evrimin kalanı (tick; istemci sayar). */
	public static int kalan() {
		EvrimDurumPayload d = durum;
		return d.bekleyen() < 0 ? 0 : (int) Math.max(0, d.kalan() - (tick - alindi));
	}

	/** Ekran: yuvayı seç (paket; sonucu sunucu yazar). */
	static void sec(int slot) {
		if (ClientPlayNetworking.canSend(EvrimSecPayload.TYPE)) ClientPlayNetworking.send(new EvrimSecPayload(slot));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		EvrimDurumPayload d = durum;
		if (mc.player == null || d.sampiyon().isEmpty() || Gorus.izleyici() || !AltPanel.gorunur()) return;
		if (!d.sampiyon().equals(SampiyonlarClient.durum.sampiyon())) return;
		Font font = mc.font;
		AltPanel.ac(g);
		int K = AltPanel.YETENEK;
		boolean seviyePuani = SampiyonlarClient.stat.aktif() && SampiyonlarClient.stat.puan() > 0 && !mc.player.isSpectator();
		if (d.puan() > 0 && !mc.player.isSpectator()) {
			String s = I18n.get("sampiyonlar.evrim.hud_puan", d.puan(), TUS.getTranslatedKeyMessage().getString());
			int ox = AltPanel.YETENEK_X + (4 * AltPanel.YETENEK_ARA) / 2;
			g.text(font, s, ox - font.width(s) / 2, seviyePuani ? -33 : -22, MOR, true);
		}
		for (int i = 0; i < 4; i++) {
			int x = AltPanel.YETENEK_X + i * AltPanel.YETENEK_ARA, y = AltPanel.UST;
			if (d.evrildi(i)) {
				g.outline(x - 1, y - 1, K + 2, K + 2, MOR);
				elmas(g, x + K - 3, y + 2);
			} else if (d.bekleyen() == i && d.toplam() > 0) {
				double oran = 1 - kalan() / (double) d.toplam();
				g.fill(x, y - 4, x + K, y - 2, 0xC0101018);
				g.fill(x, y - 4, x + (int) Math.round(K * oran), y - 2, MOR);
			} else if (d.secilebilir(i) && !seviyePuani) {
				ok(g, x + K / 2, -11);
			} else if (d.tur() == 1 && d.ilerleme().get(i) >= 0) {
				// Eşikli evrim: ikonun altında ince ilerleme çizgisi (derece noktalarının altında)
				int p = d.ilerleme().get(i);
				g.fill(x, y + K + 5, x + K, y + K + 6, 0xA0101018);
				g.fill(x, y + K + 5, x + K * p / 100, y + K + 6, MOR_KOYU);
			}
		}
		g.pose().popMatrix();
	}

	/** Evrim elması: 5 piksel mor elmas (özgün çizim). */
	static void elmas(GuiGraphicsExtractor g, int ox, int oy) {
		g.fill(ox, oy - 2, ox + 1, oy + 3, MOR);
		g.fill(ox - 1, oy - 1, ox + 2, oy + 2, MOR);
		g.fill(ox - 2, oy, ox + 3, oy + 1, MOR);
		g.fill(ox, oy, ox + 1, oy + 1, 0xFFFFFFFF);
	}

	private static void ok(GuiGraphicsExtractor g, int ortaX, int y) {
		int w = 14, h = 10, x = ortaX - w / 2;
		g.fill(x, y, x + w, y + h, 0xE0201030);
		g.outline(x, y, w, h, MOR);
		for (int r = 0; r < 3; r++) g.fill(ortaX - 1 - r, y + 3 + r, ortaX + 1 + r, y + 4 + r, 0xFFE0B0FF);
	}
}
