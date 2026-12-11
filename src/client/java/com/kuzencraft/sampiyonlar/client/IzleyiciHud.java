package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.network.IzleyiciIstekPayload;
import com.kuzencraft.sampiyonlar.network.IzleyiciPayload;
import com.kuzencraft.sampiyonlar.stat.KaynakCubugu;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;

/**
 * İzleyici yayın HUD'u (Ar-Ge 23 A15; LoL'deki maç izleme arayüzü): yalnız sunucunun {@link IzleyiciPayload} yolladığı tam
 * görüşlü izleyicide, üstte (Nexus çubukları ve objektif şeridinin altında) 5v5 şerit: solda mavi, sağda kırmızı takımın
 * kartları (portre, seviye, can + kaynak çubuğu, ulti noktası, iki sihirdar büyüsü bekleme gölgesiyle, ölüyse doğma sayacı),
 * ortada öldürme skoru, takım değerleri ve farkı, yıkılan kuleler. Altında görüş ve kamera satırı.
 * <p>Tuşlar ({@link TusOku}, yalnız şerit görünürken iş görür; vanilyada boş tuşlar): {@code I} görüş (tam → iki takım → mavi
 * → kırmızı), sağ/sol ok sıradaki/önceki oyuncuya kameraya kilitlen, aşağı ok bırak (vanilyada Shift de bırakır).
 * Maç yokken ve paket gelmemişken hiçbir şey çizilmez, tuşlar paket yollamaz (sessiz mod).
 */
public class IzleyiciHud implements HudElement {
	/** Sunucudan son gelen (IstemciDurumu.sifirla BOS'a çeker). */
	public static volatile IzleyiciPayload durum = IzleyiciPayload.BOS;
	/** Testler: istemcinin yolladığı istek sayısı. */
	public static int gonderilen;

	public static final KeyMapping GORUS_TUSU = tus("izleyici_gorus", InputConstants.KEY_I);
	public static final KeyMapping SONRAKI_TUSU = tus("izleyici_sonraki", InputConstants.KEY_RIGHT);
	public static final KeyMapping ONCEKI_TUSU = tus("izleyici_onceki", InputConstants.KEY_LEFT);
	public static final KeyMapping BIRAK_TUSU = tus("izleyici_birak", InputConstants.KEY_DOWN);

	private static final int MAVI = 0xFF4A9AFF, KIRMIZI = 0xFFFF4A4A, BEYAZ = 0xFFF0ECE0, GRI = 0xFF9A9A90, ALTIN = AltPanel.ALTIN;
	/** Kart ve şerit ölçüleri (ölçeklenmeden önce). */
	static final int KART_W = 28, KART_H = 27, ARA = 2, PORTRE = 18, ORTA_W = 84,
			TARAF_W = 5 * KART_W + 4 * ARA, SERIT_W = 2 * TARAF_W + 2 * 4 + ORTA_W;

	private static KeyMapping tus(String ad, int varsayilan) {
		return new KeyMapping("key.sampiyonlar." + ad, varsayilan, SampiyonlarClient.KATEGORI);
	}

	/** SampiyonlarClient tek satırla çağırır (MacHud'dan sonra: onun üst kenarını kullanır). */
	public static void kaydet() {
		for (KeyMapping k : new KeyMapping[] {GORUS_TUSU, SONRAKI_TUSU, ONCEKI_TUSU, BIRAK_TUSU}) KeyMappingHelper.registerKeyMapping(k);
		ClientPlayNetworking.registerGlobalReceiver(IzleyiciPayload.TYPE, (payload, context) -> durum = payload);
		ClientTickEvents.END_CLIENT_TICK.register(IzleyiciHud::tick);
		HudElementRegistry.addLast(Sampiyonlar.id("izleyici_hud"), new IzleyiciHud());
	}

	/** Son karede şeridin (ipucu satırı dahil) alt kenarı; çizilmediyse 0. Ortadaki duyuru bandı bunun altına iner. */
	private static int altKenar;

	public static int altKenar() {
		return altKenar;
	}

	/** Bağlantı / dünya değişince. */
	public static void sifirla() {
		durum = IzleyiciPayload.BOS;
		istenenGorus = -1;
		istenenKamera = KAMERA_YOK;
	}

	/** Şerit görünür mü: sunucu yayın verisi yolladı ve maçın izleyicisiyiz. */
	public static boolean gorunur() {
		return !durum.oyuncular().isEmpty() && Gorus.izleyici();
	}

	private static void tick(Minecraft mc) {
		int g = TusOku.basis(GORUS_TUSU), s = TusOku.basis(SONRAKI_TUSU), o = TusOku.basis(ONCEKI_TUSU), b = TusOku.basis(BIRAK_TUSU);
		if (mc.player == null || mc.gui.screen() != null || !gorunur() || !ClientPlayNetworking.canSend(IzleyiciIstekPayload.TYPE)) return;
		IzleyiciPayload d = durum;
		// Art arda basış sunucunun cevabını (yarım saniyede bir paket) beklemesin: son istek cevap gelene dek taban olur
		if (istenenGorus >= 0 && (d.gorus() == istenenGorus || mc.level.getGameTime() - istekZamani > ISTEK_ZAMAN_ASIMI)) istenenGorus = -1;
		if (istenenKamera != KAMERA_YOK && (d.kamera() == istenenKamera || mc.level.getGameTime() - istekZamani > ISTEK_ZAMAN_ASIMI)) istenenKamera = KAMERA_YOK;
		if (g > 0) {
			istenenGorus = ((istenenGorus >= 0 ? istenenGorus : d.gorus()) + 1) % IzleyiciPayload.GORUS_SAYISI;
			gonder(mc, IzleyiciIstekPayload.GORUS, istenenGorus);
		}
		int kamera = istenenKamera != KAMERA_YOK ? istenenKamera : d.kamera();
		if (s > 0 || o > 0) {
			List<IzleyiciPayload.Oyuncu> l = d.oyuncular();
			int i = -1;
			for (int k = 0; k < l.size(); k++) if (l.get(k).id() == kamera) i = k;
			int n = l.size();
			int j = i < 0 ? (s > 0 ? 0 : n - 1) : (i + (s > 0 ? 1 : -1) + n) % n;
			istenenKamera = l.get(j).id();
			gonder(mc, IzleyiciIstekPayload.KAMERA, istenenKamera);
		}
		if (b > 0 && kamera >= 0) {
			istenenKamera = -1;
			gonder(mc, IzleyiciIstekPayload.KAMERA, -1);
		}
	}

	/** Cevabı beklenen son istekler (-1 / {@link #KAMERA_YOK} = yok) ve zamanı; cevap gelmezse bu kadar tick sonra unutulur. */
	private static int istenenGorus = -1, istenenKamera = Integer.MIN_VALUE;
	private static final int KAMERA_YOK = Integer.MIN_VALUE, ISTEK_ZAMAN_ASIMI = 40;
	private static long istekZamani;

	private static void gonder(Minecraft mc, byte islem, int deger) {
		istekZamani = mc.level.getGameTime();
		ClientPlayNetworking.send(new IzleyiciIstekPayload(islem, deger));
		gonderilen++;
	}

	/** Görüşün çevrilmiş adı. */
	static String gorusAdi(int g) {
		return I18n.get(switch (g) {
			case IzleyiciPayload.IKISI -> "sampiyonlar.izleyici.gorus_ikisi";
			case IzleyiciPayload.MAVI -> "sampiyonlar.izleyici.gorus_mavi";
			case IzleyiciPayload.KIRMIZI -> "sampiyonlar.izleyici.gorus_kirmizi";
			default -> "sampiyonlar.izleyici.gorus_tam";
		});
	}

	/** 12345 → "12.3k" (LoL izleyicisi gibi). */
	static String altin(int a) {
		return String.format(Locale.ROOT, "%.1fk", a / 1000.0);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		altKenar = 0;
		if (mc.player == null || !gorunur() || TabEkrani.acik()) return;
		IzleyiciPayload d = durum;
		Font f = mc.font;
		float o = Math.min(1F, (g.guiWidth() - 8) / (float) SERIT_W);
		int y0 = MacHud.ustBitis + 3;
		altKenar = y0 + (int) Math.ceil((KART_H + 9) * o);
		g.pose().pushMatrix();
		g.pose().translate(g.guiWidth() / 2F - SERIT_W * o / 2, y0);
		g.pose().scale(o, o);

		// Kartlar: mavi soldan sağa (ortaya doğru), kırmızı ortadan sağa
		int mi = 0, ki = 0;
		for (IzleyiciPayload.Oyuncu p : d.oyuncular()) {
			if (p.takim() == 0 && mi < 5) kart(g, f, p, (mi++) * (KART_W + ARA), 0, MAVI, p.id() == d.kamera());
			else if (p.takim() == 1 && ki < 5) kart(g, f, p, TARAF_W + 8 + ORTA_W + (ki++) * (KART_W + ARA), 0, KIRMIZI, p.id() == d.kamera());
		}
		orta(g, f, d, TARAF_W + 4, 0);

		// Görüş ve kamera satırı
		String kamera = I18n.get("sampiyonlar.izleyici.kamera_serbest");
		for (IzleyiciPayload.Oyuncu p : d.oyuncular()) if (p.id() == d.kamera()) kamera = p.ad();
		String s = I18n.get("sampiyonlar.izleyici.serit_ipucu", gorusAdi(d.gorus()), GORUS_TUSU.getTranslatedKeyMessage().getString(),
				kamera, ONCEKI_TUSU.getTranslatedKeyMessage().getString(), SONRAKI_TUSU.getTranslatedKeyMessage().getString(),
				BIRAK_TUSU.getTranslatedKeyMessage().getString());
		float yo = 0.7F;
		int sw = (int) (f.width(s) * yo);
		g.fill(SERIT_W / 2 - sw / 2 - 3, KART_H + 1, SERIT_W / 2 + sw / 2 + 3, KART_H + 9, 0xA0060A0E);
		AltPanel.kucukYazi(g, f, s, SERIT_W / 2F - sw / 2F, KART_H + 2, yo, GRI, true);
		g.pose().popMatrix();
	}

	/** Bir oyuncunun kartı (yerel x, y). */
	private static void kart(GuiGraphicsExtractor g, Font f, IzleyiciPayload.Oyuncu p, int x, int y, int renk, boolean kamera) {
		g.fill(x, y, x + KART_W, y + KART_H, p.olu() ? 0xC0401414 : 0xC0060A0E);
		g.fill(x, y, x + KART_W, y + 1, renk);
		if (kamera) g.outline(x - 1, y - 1, KART_W + 2, KART_H + 2, ALTIN);
		// Portre + seviye
		int px = x + 1, py = y + 2;
		Champion c = ChampionRegistry.get(p.sampiyon());
		if (c != null) g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(c.id()), px, py, 0, 0, PORTRE, PORTRE, PORTRE, PORTRE);
		else g.fill(px, py, px + PORTRE, py + PORTRE, 0xFF303030);
		if (p.olu()) {
			g.fill(px, py, px + PORTRE, py + PORTRE, 0xB0000000);
			String t = String.valueOf(p.dogma());
			g.text(f, t, px + PORTRE / 2 - f.width(t) / 2, py + 5, 0xFFFF5A5A, true);
		}
		String sev = String.valueOf(p.seviye());
		int sw = (int) Math.ceil(f.width(sev) * 0.6F);
		g.fill(px + PORTRE - sw - 1, py + PORTRE - 6, px + PORTRE, py + PORTRE, 0xE0060A0E);
		AltPanel.kucukYazi(g, f, sev, px + PORTRE - sw, py + PORTRE - 5, 0.6F, BEYAZ, false);
		// Ulti: portrenin sağ üstünde nokta (hazır yeşil, beklemede gri + saniye; öğrenilmediyse yok)
		if (p.ulti() >= 0 && !p.olu()) {
			boolean hazir = p.ulti() == 0;
			g.fill(px + PORTRE - 5, py - 1, px + PORTRE, py + 4, 0xFF060A0E);
			g.fill(px + PORTRE - 4, py, px + PORTRE - 1, py + 3, hazir ? 0xFF50E070 : 0xFF606060);
			if (!hazir) {
				String u = String.valueOf(p.ulti());
				g.fill(px, py, px + (int) Math.ceil(f.width(u) * 0.55F) + 1, py + 5, 0xC0060A0E);
				AltPanel.kucukYazi(g, f, u, px + 1, py + 0.5F, 0.55F, GRI, false);
			}
		}
		// Sihirdar büyüleri: sağda iki küçük ikon, beklemedeyse kalan oranı kadar karartılır
		for (int i = 0; i < 2; i++) {
			String id = i == 0 ? p.buyu1() : p.buyu2();
			int kalan = i == 0 ? p.buyu1Kalan() : p.buyu2Kalan(), toplam = i == 0 ? p.buyu1Toplam() : p.buyu2Toplam();
			int bx = x + PORTRE + 2, by = y + 2 + i * 9;
			g.fill(bx, by, bx + 8, by + 8, 0xFF0C1218);
			if (id.isEmpty()) continue;
			g.pose().pushMatrix();
			g.pose().translate(bx, by);
			g.pose().scale(0.5F, 0.5F);
			g.item(BuyuHud.simge(id), 0, 0);
			g.pose().popMatrix();
			if (kalan > 0) {
				int h = Math.max(1, Math.min(8, Math.round(8F * kalan / Math.max(kalan, toplam))));
				g.fill(bx, by, bx + 8, by + h, 0xB0000000);
			}
		}
		// Can ve kaynak çubuğu
		int cy = y + PORTRE + 3;
		g.fill(x + 1, cy, x + KART_W - 1, cy + 2, 0xFF202020);
		if (!p.olu()) g.fill(x + 1, cy, x + 1 + (KART_W - 2) * p.can() / 100, cy + 2, 0xFF3CC85A);
		g.fill(x + 1, cy + 3, x + KART_W - 1, cy + 5, 0xFF202020);
		if (p.kaynak() >= 0 && !p.olu()) {
			KaynakCubugu.Tur t = KaynakCubugu.Tur.of(p.kaynakTur());
			g.fill(x + 1, cy + 3, x + 1 + (KART_W - 2) * p.kaynak() / 100, cy + 5, t.cubuk() ? t.ust : 0xFF4A8CF0);
		}
	}

	/** Ortadaki skor kutusu: öldürmeler, takım değerleri + fark, yıkılan kuleler. */
	private static void orta(GuiGraphicsExtractor g, Font f, IzleyiciPayload d, int x, int y) {
		int w = ORTA_W, cx = x + w / 2;
		g.fill(x, y, x + w, y + KART_H, 0xD0060A0E);
		g.fill(x, y, x + w / 2, y + 1, MAVI);
		g.fill(x + w / 2, y, x + w, y + 1, KIRMIZI);
		var mac = MacHud.durum;
		String m = String.valueOf(mac.maviSkor()), k = String.valueOf(mac.kirmiziSkor());
		g.text(f, m, cx - 7 - f.width(m), y + 2, MAVI, true);
		g.text(f, "⚔", cx - f.width("⚔") / 2, y + 2, GRI, true);
		g.text(f, k, cx + 7, y + 2, KIRMIZI, true);
		// Takım değerleri: sikke + değer; ortada farkı önde olanın renginde
		String ma = altin(d.maviAltin()), ka = altin(d.kirmiziAltin());
		AltPanel.kucukYazi(g, f, ma, x + 3, y + 12, 0.7F, ALTIN, true);
		AltPanel.kucukYazi(g, f, ka, x + w - 3 - f.width(ka) * 0.7F, y + 12, 0.7F, ALTIN, true);
		int fark = d.maviAltin() - d.kirmiziAltin();
		if (fark != 0) {
			String fs = "+" + altin(Math.abs(fark));
			AltPanel.kucukYazi(g, f, fs, cx - f.width(fs) * 0.35F, y + 12, 0.7F, fark > 0 ? MAVI : KIRMIZI, true);
		}
		// Yıkılan kuleler (Tab'daki sayının aynısı: TabEkPayload, herkese açık)
		var ek = TabEkrani.ek;
		String kk = String.valueOf(ek.kule(0)), kr = String.valueOf(ek.kule(1));
		TabEkrani.kuleSimgesi(g, x + 3, y + 18);
		AltPanel.kucukYazi(g, f, kk, x + 13, y + 19, 0.7F, BEYAZ, true);
		TabEkrani.kuleSimgesi(g, x + w - 12, y + 18);
		AltPanel.kucukYazi(g, f, kr, x + w - 14 - f.width(kr) * 0.7F, y + 19, 0.7F, BEYAZ, true);
	}
}
