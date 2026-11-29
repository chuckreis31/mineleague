package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.stat.RunSayfalari;
import com.kuzencraft.sampiyonlar.stat.Runler;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * Şampiyon seçim ekranının alt şeridindeki rün sayfası seçici: {@link #dugme} etkin sayfanın adını gösterir (LoL'deki
 * açılır liste), tıklanınca bu küçük pencere düğmenin üstünde açılır: oyuncunun sayfaları, önerilen (şampiyona/role göre,
 * kendiliğinden değişir), hazır sayfalar ve "Rün sayfalarını yönet". Birini seçmek etkin sayfayı değiştirir (sunucuya
 * gider). Arkada seçim ekranı çizilmeye devam eder; dışarı tıklamak ya da Esc kapatır.
 */
public class RunSayfaListesi extends Screen {
	private static final int SATIR = 12, ALTIN = 0xFFFFD86A, BEYAZ = 0xFFF0ECE0, GRI = 0xFF8A8A96, YESIL = 0xFF6AE08A;
	private final Screen onceki;
	private final int bx, by, bw;
	private final String sampiyon;
	private int ilkG = -1, ilkY = -1;
	private float kaydirma;

	/** Bir satır: tur -1 başlık, 0..2 seçenek ({@link RunSayfaIstemci.Secenek}), 3 "yönet". */
	private record Satir(int tur, String hedef, String ad, String dize) {}

	public RunSayfaListesi(Screen onceki, int bx, int by, int bw, String sampiyon) {
		super(Component.translatable("sampiyonlar.run_sayfa.liste_baslik"));
		this.onceki = onceki;
		this.bx = bx;
		this.by = by;
		this.bw = bw;
		this.sampiyon = sampiyon == null ? "" : sampiyon;
	}

	/** Seçim ekranı için: etkin sayfanın adını gösteren açılır liste düğmesi. */
	public static Button dugme(Screen ekran, int x, int y, int w, int h, Supplier<String> sampiyon) {
		return new SeciciDugme(ekran, x, y, w, h, sampiyon);
	}

	/** Etkin sayfanın adı + "▲"; tıklanınca liste açılır. */
	public static final class SeciciDugme extends Button.Plain {
		private final Supplier<String> sampiyon;

		SeciciDugme(Screen ekran, int x, int y, int w, int h, Supplier<String> sampiyon) {
			super(x, y, w, h, Component.empty(), b -> Minecraft.getInstance().gui.setScreen(
					new RunSayfaListesi(ekran, b.getX(), b.getY(), b.getWidth(), sampiyon.get())), m -> m.get());
			this.sampiyon = sampiyon;
		}

		@Override
		public Component getMessage() {
			Minecraft mc = Minecraft.getInstance();
			String ad = RunSayfaIstemci.hedefAdi(RunSayfaIstemci.etkin(), sampiyon.get());
			String ok = " ▲";
			int kalan = getWidth() - 8 - mc.font.width(ok);
			if (mc.font.width(ad) > kalan) ad = mc.font.plainSubstrByWidth(ad, Math.max(0, kalan - mc.font.width("…"))) + "…";
			return Component.literal(ad + ok);
		}
	}

	/** Testler için: açık ekrandaki sayfa seçici düğmesi (yoksa null). */
	public static SeciciDugme secici(Minecraft mc) {
		if (mc.gui.screen() == null) return null;
		for (var c : mc.gui.screen().children()) if (c instanceof SeciciDugme d) return d;
		return null;
	}

	/** Testler için: sayfa seçicinin ekran pikseli merkezi. */
	public static int[] seciciMerkezi(Minecraft mc) {
		SeciciDugme d = secici(mc);
		if (d == null) return new int[] {-1, -1};
		double o = mc.getWindow().getGuiScale();
		return new int[] {(int) ((d.getX() + d.getWidth() / 2.0) * o), (int) ((d.getY() + d.getHeight() / 2.0) * o)};
	}

	private List<Satir> satirlar() {
		List<Satir> l = new ArrayList<>();
		boolean oyuncuBasligi = false, hazirBasligi = false;
		for (RunSayfaIstemci.Secenek s : RunSayfaIstemci.secenekler(sampiyon)) {
			if (s.tur() == RunSayfaIstemci.Secenek.OYUNCU && !oyuncuBasligi) {
				l.add(new Satir(-1, "", I18n.get("sampiyonlar.run_sayfa.sayfalarim"), null));
				oyuncuBasligi = true;
			}
			if (s.tur() == RunSayfaIstemci.Secenek.ONERI) l.add(new Satir(-1, "", I18n.get("sampiyonlar.run_sayfa.onerilen"), null));
			if (s.tur() == RunSayfaIstemci.Secenek.HAZIR && !hazirBasligi) {
				l.add(new Satir(-1, "", I18n.get("sampiyonlar.run_sayfa.hazirlar"), null));
				hazirBasligi = true;
			}
			l.add(new Satir(s.tur(), s.hedef(), s.ad(), s.dize()));
		}
		l.add(new Satir(3, "", I18n.get("sampiyonlar.run_sayfa.yonet"), null));
		return l;
	}

	private int panelG() {
		return Math.min(this.width - 8, Math.max(bw, 170));
	}

	private int panelX() {
		return Math.max(4, Math.min(bx, this.width - 4 - panelG()));
	}

	/** Görünen satır sayısı (düğmenin üstüne sığan). */
	private int gorunen() {
		return Math.max(3, Math.min(satirlar().size(), (by - 8) / SATIR));
	}

	private int panelY() {
		return by - 2 - gorunen() * SATIR - 4;
	}

	private float maksKaydirma() {
		return Math.max(0, satirlar().size() - gorunen());
	}

	@Override
	protected void init() {
		if (ilkG >= 0 && (ilkG != this.width || ilkY != this.height)) {
			minecraft.gui.setScreen(onceki); // boyut değişti: seçim ekranı kendini yeniden kurar
			return;
		}
		ilkG = this.width;
		ilkY = this.height;
		// Etkin satır görünsün
		List<Satir> l = satirlar();
		String etkin = RunSayfaIstemci.etkin();
		for (int i = 0; i < l.size(); i++) {
			if (l.get(i).tur >= 0 && l.get(i).tur < 3 && l.get(i).hedef.equals(etkin)) {
				kaydirma = Math.max(0, Math.min(maksKaydirma(), i - gorunen() / 2));
				break;
			}
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
		if (onceki == null) {
			super.extractBackground(g, mx, my, a);
			return;
		}
		onceki.extractBackground(g, -1, -1, a);
		g.nextStratum();
		onceki.extractRenderState(g, -1, -1, a);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		super.extractRenderState(g, mx, my, a);
		int x = panelX(), w = panelG(), y = panelY(), n = gorunen(), h = n * SATIR + 4;
		g.fill(x, y, x + w, y + h, 0xF4141018);
		g.outline(x, y, w, h, ALTIN);
		g.outline(bx, by, bw, 20, ALTIN);
		List<Satir> l = satirlar();
		String etkin = RunSayfaIstemci.etkin();
		boolean kilitli = RunSayfaIstemci.etkinKilitli();
		List<net.minecraft.util.FormattedCharSequence> ipucu = null;
		int bas = (int) kaydirma;
		for (int i = bas; i < Math.min(l.size(), bas + n); i++) {
			Satir s = l.get(i);
			int sy = y + 2 + (i - bas) * SATIR;
			if (s.tur == -1) {
				g.text(this.font, kirp(s.ad, w - 8), x + 4, sy + 2, GRI, false);
				g.fill(x + 6 + this.font.width(kirp(s.ad, w - 8)), sy + 6, x + w - 4, sy + 7, 0xFF3A3A44);
				continue;
			}
			boolean u = mx >= x && mx < x + w && my >= sy && my < sy + SATIR;
			boolean gecerli = s.tur == 3 || Runler.coz(s.dize) != null;
			boolean etkinMi = s.tur < 3 && s.hedef.equals(etkin);
			if (u && gecerli) g.fill(x + 1, sy, x + w - 1, sy + SATIR, 0xFF2A2A3A);
			if (s.tur < 3) {
				String agac = RunSayfaIstemci.agaclar(s.dize)[0];
				if (!agac.isEmpty()) g.blit(RenderPipelines.GUI_TEXTURED, Dokular.runAgaci(agac), x + 4, sy + 2, 0, 0, 8, 8, 8, 8);
			}
			int renk = !gecerli ? 0xFFFF6A6A : etkinMi ? ALTIN : s.tur == 3 ? YESIL : s.tur == 2 ? 0xFFC8C8D0 : BEYAZ;
			String on = s.tur == 3 ? "✎ " : "";
			String son = etkinMi ? " ✔" : "";
			g.text(this.font, kirp(on + s.ad, w - 20 - this.font.width(son)) + son, x + 15, sy + 2, renk, false);
			if (u && s.tur < 3) {
				ipucu = new ArrayList<>();
				ipucu.add(Component.literal(s.ad).withColor(0xFFD86A).getVisualOrderText());
				if (s.tur == RunSayfaIstemci.Secenek.ONERI) ipucu.add(Component.translatable("sampiyonlar.run_sayfa.oneri_ipucu").withColor(0xC8C8C8).getVisualOrderText());
				if (kilitli) ipucu.add(Component.translatable("sampiyonlar.run_sayfa.macta").withColor(0xFF8080).getVisualOrderText());
				for (Component c : RunSayfaIstemci.runListesi(s.dize)) ipucu.add(c.getVisualOrderText());
			}
		}
		if (maksKaydirma() > 0) {
			int ch = Math.max(8, (h - 4) * n / l.size()), cy = y + 2 + (int) ((h - 4 - ch) * (kaydirma / maksKaydirma()));
			g.fill(x + w - 3, cy, x + w - 2, cy + ch, 0xC0FFFFFF);
		}
		if (ipucu != null) g.setTooltipForNextFrame(ipucu, mx, my);
	}

	private String kirp(String s, int genislik) {
		if (this.font.width(s) <= genislik) return s;
		return this.font.plainSubstrByWidth(s, Math.max(0, genislik - this.font.width("…"))) + "…";
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean ciftTik) {
		int x = panelX(), w = panelG(), y = panelY(), n = gorunen();
		double mx = e.x(), my = e.y();
		if (e.button() != InputConstants.MOUSE_BUTTON_LEFT || mx < x || mx >= x + w || my < y || my >= y + n * SATIR + 4) {
			onClose();
			return true;
		}
		int i = (int) ((my - y - 2) / SATIR) + (int) kaydirma;
		List<Satir> l = satirlar();
		if (i < 0 || i >= l.size()) return true;
		Satir s = l.get(i);
		if (s.tur == 3) {
			minecraft.gui.setScreen(new RunSayfalariEkrani(onceki, sampiyon));
			return true;
		}
		if (s.tur < 0 || Runler.coz(s.dize) == null) return true;
		if (RunSayfaIstemci.etkinKilitli()) {
			if (minecraft.player != null) minecraft.player.sendOverlayMessage(Component.translatable("sampiyonlar.run_mesaj.macta_degismez"));
			onClose();
			return true;
		}
		if (!s.hedef.equals(RunSayfaIstemci.etkin())) RunSayfaIstemci.gonder(RunSayfalari.SEC, s.hedef, "", "");
		onClose();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		kaydirma = (float) Math.max(0, Math.min(maksKaydirma(), kaydirma - sy));
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(onceki);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// --- Testler ------------------------------------------------------------------------------------------------

	/** Testler için: bir seçeneğin (hedef) satırının ekran pikseli merkezi; görünmüyorsa kaydırır. */
	public static int[] satirMerkezi(Minecraft mc, String hedef, int tur) {
		if (!(mc.gui.screen() instanceof RunSayfaListesi e)) return new int[] {-1, -1};
		List<Satir> l = e.satirlar();
		for (int i = 0; i < l.size(); i++) {
			Satir s = l.get(i);
			if (s.tur != tur || !s.hedef.equals(hedef)) continue;
			int n = e.gorunen();
			if (i < e.kaydirma || i >= e.kaydirma + n) e.kaydirma = Math.max(0, Math.min(e.maksKaydirma(), i - n / 2));
			int sy = e.panelY() + 2 + (i - (int) e.kaydirma) * SATIR + SATIR / 2;
			double o = mc.getWindow().getGuiScale();
			return new int[] {(int) ((e.panelX() + e.panelG() / 2.0) * o), (int) (sy * o)};
		}
		return new int[] {-1, -1};
	}

	/** Testler için: listedeki seçeneklerin görünen adları. */
	public static List<String> adlar(Minecraft mc) {
		List<String> l = new ArrayList<>();
		if (mc.gui.screen() instanceof RunSayfaListesi e) for (Satir s : e.satirlar()) if (s.tur >= 0) l.add(s.ad);
		return l;
	}
}
