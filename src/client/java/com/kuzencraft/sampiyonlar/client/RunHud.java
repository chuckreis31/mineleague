package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.RunDurumPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Ana rün: alt panelde yeteneklerin solunda (LoL'deki pasif yuvasının yeri) bir kutu. Beklemede karartılır ve kalan saniye yazılır; yükler
 * (Fatih, Ölümcül Tempo, ruhlar, Çevik Ayak enerjisi...) sağ altta; güçlenmişken (dolu Çevik Ayak, hazır Kavrayış) altın
 * çerçeve. Sol üst köşesinde ikincil ağacın küçük simgesi.
 */
public class RunHud implements HudElement {
	public static volatile RunDurumPayload durum = RunDurumPayload.BOS;
	public static final int KUTU = AltPanel.RUN;

	/** Ekranda ana rün kutusu var mı? (YetenekHud etiketi onu geçsin) */
	public static boolean gorunur() {
		Minecraft mc = Minecraft.getInstance();
		return !durum.ana().isEmpty() && mc.player != null && AltPanel.gorunur();
	}

	/** Kutunun sol üst köşesi, ekran koordinatı (testler için). */
	public static int[] konum(GuiGraphicsExtractor g) {
		AltPanel.Yer y = AltPanel.yer(g);
		return new int[] {y.ekranX(AltPanel.RUN_X), y.ekranY(AltPanel.RUN_Y)};
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!gorunur()) return;
		RunDurumPayload d = durum;
		Font f = Minecraft.getInstance().font;
		AltPanel.ac(g);
		int x = AltPanel.RUN_X, y = AltPanel.RUN_Y;
		AltPanel.yuva(g, x, y, KUTU, d.aktif() ? 0xFFFFD84A : AltPanel.KENAR);
		g.blit(RenderPipelines.GUI_TEXTURED, Dokular.run(d.ana()), x, y, 0, 0, KUTU, KUTU, KUTU, KUTU);
		if (!d.ikincil().isEmpty()) {
			g.blit(RenderPipelines.GUI_TEXTURED, Dokular.runAgaci(d.ikincil()), x - 3, y - 3, 0, 0, 8, 8, 8, 8);
		}
		if (d.kalan() > 0) {
			AltPanel.saatKarartmasi(g, x, y, KUTU, Math.min(1, d.kalan() / (double) Math.max(1, d.toplam())));
			AltPanel.beklemeYazisi(g, f, x, y, KUTU, d.kalan());
		}
		if (d.aktif()) g.outline(x - 2, y - 2, KUTU + 4, KUTU + 4, 0x90FFD84A);
		if (d.yuk() > 0) {
			String y2 = String.valueOf(d.yuk());
			g.pose().pushMatrix();
			g.pose().translate(x + KUTU - 1, y + KUTU - 6);
			g.pose().scale(0.75F, 0.75F);
			g.text(f, y2, -f.width(y2), 0, 0xFFFFE08A, true);
			g.pose().popMatrix();
		}
		g.pose().popMatrix();
	}
}
