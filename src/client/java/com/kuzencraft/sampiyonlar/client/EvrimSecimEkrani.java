package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.network.EvrimDurumPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Yetenek evrimi seçim ekranı (Parti 20; {@code BuyuSecimEkrani} / {@code RunSecimEkrani} düzeninde): evrilebilen her yuva bir
 * kart (ikon, yetenek adı, evrim adı, durum; üstüne gelince açıklama). Seçimle evrilen şampiyonda puan varken seçilebilir
 * karta tıklamak {@code EvrimSecPayload} yollar; kuralı sunucu denetler ({@code YetenekEvrimi.sec}), sonuç HUD paketiyle
 * gelir. Eşikle evrilen şampiyonda kartlar eşiğe ilerlemeyi gösterir (tıklanmaz). Oyunu durdurmaz; Y ya da Esc kapatır.
 */
public class EvrimSecimEkrani extends Screen {
	private static final int KART_Y = 118, ARA = 8;
	private static final int YESIL = 0xFF6AE08A, ALTIN = 0xFFFFD86A, GRI = 0xFFB8C0D0, KIRMIZI = 0xFFFF8A6A;
	private final Screen onceki;
	private String mesaj = "";
	private int mesajRenk = GRI;

	public EvrimSecimEkrani(Screen onceki) {
		super(Component.translatable("sampiyonlar.evrim.baslik"));
		this.onceki = onceki;
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.evrim.kapat"), b -> onClose())
				.bounds(this.width / 2 - 40, this.height - 26, 80, 20).build());
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(onceki);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Bu şampiyonun evrilebilen yuvaları (dil dosyasında evrim adı olanlar). */
	private static List<Integer> yuvalar(String id) {
		List<Integer> l = new ArrayList<>();
		for (int i = 0; i < 4; i++) if (net.minecraft.locale.Language.getInstance().has("sampiyonlar.evrim." + id + "." + i)) l.add(i);
		return l;
	}

	private int kartG(int n) {
		return Math.max(70, Math.min(116, (this.width - 40 - (n - 1) * ARA) / Math.max(1, n)));
	}

	private int kartX(int sira, int n) {
		int g = kartG(n), top = n * g + (n - 1) * ARA;
		return this.width / 2 - top / 2 + sira * (g + ARA);
	}

	private int kartUst() {
		return Math.max(50, this.height / 2 - KART_Y / 2 - 8);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		super.extractRenderState(g, mx, my, a);
		EvrimDurumPayload d = EvrimHud.durum;
		Champion c = ChampionRegistry.get(d.sampiyon());
		g.centeredText(this.font, this.title, this.width / 2, 12, EvrimHud.MOR);
		if (c == null) {
			g.centeredText(this.font, I18n.get("sampiyonlar.evrim.yok"), this.width / 2, 30, GRI);
			return;
		}
		g.centeredText(this.font, Ceviri.sampiyonAdi(c).getString(), this.width / 2, 24, ALTIN);
		String alt;
		if (d.tur() == 1) alt = I18n.get("sampiyonlar.evrim.esik_bilgi");
		else if (d.parcaBedeli() > 0) alt = I18n.get("sampiyonlar.evrim.parca_bilgi", d.puan(), d.parca() % d.parcaBedeli(), d.parcaBedeli());
		else alt = I18n.get("sampiyonlar.evrim.puan_bilgi", d.puan());
		g.centeredText(this.font, alt, this.width / 2, 36, d.puan() > 0 ? YESIL : GRI);

		List<Integer> yuvalar = yuvalar(c.id());
		int n = yuvalar.size(), kg = kartG(n), ky = kartUst();
		List<FormattedCharSequence> ipucu = null;
		for (int s = 0; s < n; s++) {
			int i = yuvalar.get(s), x = kartX(s, n);
			boolean ustunde = mx >= x && mx < x + kg && my >= ky && my < ky + KART_Y;
			boolean secilir = d.secilebilir(i);
			boolean evrildi = d.evrildi(i);
			int cerceve = evrildi ? EvrimHud.MOR : secilir ? (ustunde ? 0xFFFFFFFF : YESIL) : 0xFF4A4A5A;
			g.fill(x, ky, x + kg, ky + KART_Y, evrildi ? 0xF0201028 : ustunde && secilir ? 0xF0242030 : 0xE0141018);
			g.outline(x, ky, kg, KART_Y, cerceve);
			g.blit(RenderPipelines.GUI_TEXTURED, Dokular.kucukIkon(c.id(), i), x + kg / 2 - 11, ky + 6, 0, 0, 22, 22, 22, 22);
			if (evrildi) {
				g.outline(x + kg / 2 - 12, ky + 5, 24, 24, EvrimHud.MOR);
				EvrimHud.elmas(g, x + kg / 2 + 9, ky + 8);
			}
			String tus = SampiyonlarClient.TUSLAR[i].getTranslatedKeyMessage().getString();
			g.text(this.font, tus.length() > 2 ? tus.substring(0, 2) : tus, x + 3, ky + 3, GRI, true);
			int yy = ky + 32;
			for (FormattedCharSequence satir : this.font.split(Ceviri.yetenekAdi(c, i), kg - 6)) {
				g.centeredText(this.font, satir, x + kg / 2, yy, 0xFFE8E8E8);
				yy += 10;
			}
			// Ok: yetenek → evrim
			int ox = x + kg / 2;
			for (int r = 0; r < 3; r++) g.fill(ox - 2 + r, yy + 1 + r, ox + 3 - r, yy + 2 + r, EvrimHud.MOR_KOYU);
			yy += 7;
			for (FormattedCharSequence satir : this.font.split(Component.translatable("sampiyonlar.evrim." + c.id() + "." + i), kg - 6)) {
				g.centeredText(this.font, satir, x + kg / 2, yy, EvrimHud.MOR);
				yy += 10;
			}
			// Durum satırı (kartın altında)
			String durumYazi;
			int renk;
			if (evrildi) {
				durumYazi = I18n.get("sampiyonlar.evrim.evrildi");
				renk = EvrimHud.MOR;
			} else if (d.bekleyen() == i) {
				durumYazi = I18n.get("sampiyonlar.evrim.evriliyor", String.format("%.1f", EvrimHud.kalan() / 20.0));
				renk = ALTIN;
			} else if (d.tur() == 1) {
				int p = Math.max(0, d.ilerleme().get(i));
				durumYazi = I18n.get("sampiyonlar.evrim.ilerleme", p);
				renk = GRI;
				g.fill(x + 6, ky + KART_Y - 8, x + kg - 6, ky + KART_Y - 5, 0xFF20202A);
				g.fill(x + 6, ky + KART_Y - 8, x + 6 + (kg - 12) * p / 100, ky + KART_Y - 5, EvrimHud.MOR);
			} else if (secilir) {
				durumYazi = I18n.get("sampiyonlar.evrim.tikla");
				renk = YESIL;
			} else if (d.puan() > 0) {
				durumYazi = I18n.get("sampiyonlar.evrim.kilitli");
				renk = KIRMIZI;
			} else {
				durumYazi = I18n.get("sampiyonlar.evrim.puan_yok");
				renk = GRI;
			}
			g.centeredText(this.font, durumYazi, x + kg / 2, ky + KART_Y - 20, renk);
			if (ustunde) {
				ipucu = new ArrayList<>();
				ipucu.add(Component.translatable("sampiyonlar.evrim." + c.id() + "." + i).withColor(0xE0B0FF).getVisualOrderText());
				ipucu.addAll(this.font.split(Component.translatable("sampiyonlar.evrim." + c.id() + "." + i + ".aciklama").withColor(0xC8C8C8), 220));
				if (d.tur() == 1) {
					ipucu.addAll(this.font.split(Component.translatable("sampiyonlar.evrim." + c.id() + "." + i + ".kosul").withColor(0xFFD86A), 220));
				}
			}
		}
		if (!mesaj.isEmpty()) g.centeredText(this.font, mesaj, this.width / 2, ky + KART_Y + 8, mesajRenk);
		if (ipucu != null) g.setTooltipForNextFrame(ipucu, mx, my);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean ciftTik) {
		if (super.mouseClicked(e, ciftTik)) return true;
		EvrimDurumPayload d = EvrimHud.durum;
		Champion c = ChampionRegistry.get(d.sampiyon());
		if (c == null) return false;
		List<Integer> yuvalar = yuvalar(c.id());
		int n = yuvalar.size(), kg = kartG(n), ky = kartUst();
		for (int s = 0; s < n; s++) {
			int i = yuvalar.get(s), x = kartX(s, n);
			if (e.x() < x || e.x() >= x + kg || e.y() < ky || e.y() >= ky + KART_Y) continue;
			if (d.tur() == 1 || d.evrildi(i)) return true;
			if (!d.secilebilir(i)) {
				mesaj = I18n.get(d.puan() > 0 ? "sampiyonlar.evrim.kilitli" : "sampiyonlar.evrim.puan_yok");
				mesajRenk = KIRMIZI;
				return true;
			}
			EvrimHud.sec(i);
			mesaj = I18n.get("sampiyonlar.evrim.istendi", I18n.get("sampiyonlar.evrim." + c.id() + "." + i));
			mesajRenk = YESIL;
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent k) {
		if (EvrimHud.TUS.matches(k)) {
			onClose();
			return true;
		}
		return super.keyPressed(k);
	}

	/** Testler için: yuvanın kartının ekran pikseli merkezi (-1: kart yok / ekran kapalı). */
	public static int[] merkez(net.minecraft.client.Minecraft mc, int slot) {
		if (!(mc.gui.screen() instanceof EvrimSecimEkrani e)) return new int[] {-1, -1};
		Champion c = ChampionRegistry.get(EvrimHud.durum.sampiyon());
		if (c == null) return new int[] {-1, -1};
		List<Integer> l = yuvalar(c.id());
		int s = l.indexOf(slot);
		if (s < 0) return new int[] {-1, -1};
		double o = mc.getWindow().getGuiScale();
		return new int[] {(int) ((e.kartX(s, l.size()) + e.kartG(l.size()) / 2.0) * o), (int) ((e.kartUst() + KART_Y / 2.0) * o)};
	}
}
