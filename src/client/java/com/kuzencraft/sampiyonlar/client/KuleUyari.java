package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.KuleUyariPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Kule hedef uyarısı (LoL'deki gibi; sunucu yalnız hedef alınan oyuncuya yollar). Kilitlenme anında bir kez özgün iki
 * notalı uyarı sesi (vanilla nota bloğu çan + pling, alçalan) ve ekran kenarında 1 sn'de sönen kırmızı parlama; kule hedefte
 * kaldıkça kuleden sana kırmızı çizgi ({@code efekt.KuleUyariGorseli}).
 */
public class KuleUyari implements HudElement {
	/** Seni hedef alan kulenin varlık kimliği (-1 = yok). */
	private static volatile int kuleId = -1;
	/** Son kilitlenmenin istemci oyun zamanı (tick). */
	private static volatile long baslangic = Long.MIN_VALUE / 2;
	/** Testler için: alınan kilitlenme uyarısı sayısı (her biri bir ses). */
	public static volatile int sayac;
	/** Kenar parlamasının süresi (tick). */
	private static final float PARLAMA = 20;

	public static void al(KuleUyariPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (!p.aktif()) {
			if (p.kuleId() == kuleId) kuleId = -1;
			return;
		}
		kuleId = p.kuleId();
		baslangic = mc.level == null ? 0 : mc.level.getGameTime();
		sayac++;
		// Özgün uyarı: yüksek çan + bir aralık aşağıda pling (konumsuz, yalnız sana)
		mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.6F, 0.9F));
		mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8F, 0.7F));
	}

	/** Seni hedef alan kule (yoksa -1). */
	public static int kule() {
		return kuleId;
	}

	/** Kilitlenmeden beri geçen tick (kesirli). */
	public static float gecen(float kesir) {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? Float.MAX_VALUE : mc.level.getGameTime() - baslangic + kesir;
	}

	/** Maç bitince / dünyadan çıkınca. */
	public static void sifirla() {
		kuleId = -1;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (kuleId < 0) return;
		float t = gecen(delta.getGameTimeDeltaPartialTick(false));
		if (t < 0 || t > PARLAMA) return;
		float guc = 1 - t / PARLAMA;
		int w = g.guiWidth(), h = g.guiHeight();
		int kalinlik = Math.max(10, Math.min(w, h) / 14), adim = 2;
		// Kenardan içe doğru sönen kırmızı şeritler (dört kenar)
		for (int i = 0; i < kalinlik; i += adim) {
			float a = guc * 0.55F * (1 - (float) i / kalinlik);
			int renk = ((int) (a * 255) << 24) | 0xE01818;
			if ((renk >>> 24) == 0) continue;
			g.fill(i, i, w - i, i + adim, renk);
			g.fill(i, h - i - adim, w - i, h - i, renk);
			g.fill(i, i + adim, i + adim, h - i - adim, renk);
			g.fill(w - i - adim, i + adim, w - i, h - i - adim, renk);
		}
	}
}
