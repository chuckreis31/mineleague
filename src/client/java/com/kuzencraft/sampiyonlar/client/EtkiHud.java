package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.EtkiPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Güçlendirme/zayıflatma çubuğu (Ar-Ge 23 A1-A2; LoL'deki etki çubuğu, çizim özgün): alt panelin üstünde, yetenek
 * sırasının solunda güçlendirmeler (sağdan sola; yeşil, süresizse mavi çerçeve), sağında zayıflatmalar (kırmızı). Karede
 * ikon ({@link EtkiIkonu}), geçen süre kadar saat yönünde gölge, sağ altta yük. İmleç serbestken (sohbet vb. açık) karenin
 * üstüne gelince adı, açıklaması ve kalan süresi ipucu kutusunda. İncelenen birimin etkileri {@link IstatistikHud}'un hedef
 * kutusunda ({@link #hedefSatiri}).
 * <p>
 * Veri sunucudan ({@code stat/EtkiListesi}, {@link EtkiPayload}, değişince); kalan süre istemcide paketin geldiği andan
 * sayılır. Yalnız alt panel görünürken (sessiz mod).
 */
public final class EtkiHud implements HudElement {
	/** Kare boyu ve aralığı (yerel, panel ölçeğinde). */
	public static final int KARE = 11, ARA = 13;
	/** Çubuğun panelin üst kenarına göre yeri (yerel y). */
	public static final int Y = -KARE - 3;
	/** Hedef kutusundaki kare boyu. */
	public static final int HEDEF_KARE = 9;

	/** Sunucudan son gelen (IstemciDurumu.sifirla BOS'a çeker). */
	public static volatile EtkiPayload durum = EtkiPayload.BOS;
	/** Paketin geldiği istemci tick'i (oyuncunun tickCount'u). */
	private static int alinma;
	/** Testler: alınan paket sayısı. */
	public static int alinan;

	/** SampiyonlarClient tek satırla çağırır. */
	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(EtkiPayload.TYPE, (payload, context) -> {
			durum = payload;
			alinma = simdi();
			alinan++;
		});
		HudElementRegistry.addLast(Sampiyonlar.id("etki_hud"), new EtkiHud());
	}

	public static void sifirla() {
		durum = EtkiPayload.BOS;
		alinma = 0;
		EtkiIkonu.unut();
	}

	private static int simdi() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? 0 : mc.player.tickCount;
	}

	/** Etkinin şu anki kalan süresi (tick; -1 süresiz, 0 bitti). */
	public static int kalan(EtkiPayload.Etki e) {
		if (e.suresiz()) return -1;
		int gecen = Math.max(0, simdi() - alinma);
		return Math.max(0, e.kalan() - gecen);
	}

	/** Hâlâ süren etkiler (kendi ya da incelenen birim), güçlendirme ya da zayıflatma. */
	public static List<EtkiPayload.Etki> etkiler(boolean hedef, boolean guclendirme) {
		EtkiPayload d = durum;
		List<EtkiPayload.Etki> l = new ArrayList<>();
		for (EtkiPayload.Etki e : hedef ? d.hedefEtkileri() : d.kendi()) {
			if (e.guclendirme() == guclendirme && kalan(e) != 0) l.add(e);
		}
		return l;
	}

	/** Çubuk görünür ve en az bir etki var mı? ({@code AltPanel.ust} bunu da hesaba katar.) */
	public static boolean gorunur() {
		Minecraft mc = Minecraft.getInstance();
		return AltPanel.gorunur() && mc.player != null && !mc.player.isSpectator() && !Gorus.izleyici()
				&& (!etkiler(false, true).isEmpty() || !etkiler(false, false).isEmpty());
	}

	/** Bir karenin yerel yeri: güçlendirme {@code i}. kare yetenek sırasının solunda sağdan sola, zayıflatma sağında. */
	public static int kareX(boolean guclendirme, int i) {
		if (guclendirme) return AltPanel.YETENEK_X - 3 - KARE - i * ARA;
		return AltPanel.YETENEK_X + 4 * AltPanel.YETENEK_ARA + 1 + i * ARA;
	}

	/** Sığan kare sayısı: güçlendirmeler istatistik kutusunun sol kenarına, zayıflatmalar panelin sağ kenarına kadar. */
	public static int sigan(boolean guclendirme) {
		if (guclendirme) return Math.max(1, (AltPanel.YETENEK_X - 3 + IstatistikHud.solTasma()) / ARA);
		return Math.max(1, (AltPanel.genislik() - kareX(false, 0)) / ARA);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!gorunur()) return;
		Minecraft mc = Minecraft.getInstance();
		Font f = mc.font;
		AltPanel.Yer yer = AltPanel.ac(g);
		EtkiPayload.Etki ustunde = null;
		boolean imlec = !mc.mouseHandler.isMouseGrabbed();
		double mx = 0, my = 0;
		if (imlec) {
			mx = (mc.mouseHandler.getScaledXPos(mc.getWindow()) - yer.x()) / yer.olcek();
			my = (mc.mouseHandler.getScaledYPos(mc.getWindow()) - yer.y()) / yer.olcek();
		}
		for (boolean guclu : new boolean[] {true, false}) {
			List<EtkiPayload.Etki> l = etkiler(false, guclu);
			int n = Math.min(l.size(), sigan(guclu));
			for (int i = 0; i < n; i++) {
				int x = kareX(guclu, i);
				EtkiIkonu.kare(g, f, l.get(i), x, Y, KARE);
				if (imlec && mx >= x - 1 && mx < x + KARE + 1 && my >= Y - 1 && my < Y + KARE + 1) ustunde = l.get(i);
			}
		}
		g.pose().popMatrix();
		if (ustunde != null) {
			g.setTooltipForNextFrame(f, ipucu(ustunde), Optional.empty(), (int) mc.mouseHandler.getScaledXPos(mc.getWindow()),
					(int) mc.mouseHandler.getScaledYPos(mc.getWindow()));
		}
	}

	/** İpucu satırları: ad (türünün renginde), açıklama, kalan süre / süresiz, yük. */
	public static List<Component> ipucu(EtkiPayload.Etki e) {
		List<Component> l = new ArrayList<>();
		l.add(Component.translatable(e.ad()).withStyle(e.guclendirme() ? ChatFormatting.GREEN : ChatFormatting.RED));
		l.add(Component.translatable(e.aciklama(), e.arg().toArray()).withStyle(ChatFormatting.GRAY));
		int k = kalan(e);
		if (e.yuk() > 0) l.add(Component.translatable("sampiyonlar.etki.yuk", e.yuk()).withStyle(ChatFormatting.GOLD));
		l.add(k < 0 ? Component.translatable("sampiyonlar.etki.suresiz").withStyle(ChatFormatting.DARK_GRAY)
				: Component.translatable("sampiyonlar.etki.kalan", String.format(java.util.Locale.ROOT, "%.1f", k / 20.0))
						.withStyle(ChatFormatting.DARK_GRAY));
		return l;
	}

	/**
	 * Hedef kutusunun altındaki etki satırı (yerel, kutunun ölçeğinde): önce güçlendirmeler, sonra zayıflatmalar; en çok
	 * {@code genislik}e sığan. @return çizilen satırın yüksekliği (yoksa 0)
	 */
	public static int hedefSatiri(GuiGraphicsExtractor g, Font f, int x, int y, int genislik) {
		List<EtkiPayload.Etki> l = new ArrayList<>(etkiler(true, true));
		l.addAll(etkiler(true, false));
		if (l.isEmpty()) return 0;
		int ara = HEDEF_KARE + 2, n = Math.min(l.size(), Math.max(1, (genislik + 2) / ara));
		for (int i = 0; i < n; i++) EtkiIkonu.kare(g, f, l.get(i), x + 1 + i * ara, y + 1, HEDEF_KARE);
		return HEDEF_KARE + 3;
	}
}
