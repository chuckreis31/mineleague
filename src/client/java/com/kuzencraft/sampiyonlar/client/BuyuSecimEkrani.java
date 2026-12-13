package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import net.minecraft.client.resources.language.I18n;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.BuyuPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Sihirdar büyüsü seçimi (kullanıcı isteğiyle iki adımlı): önce değiştirmek istediğin büyüye (üstteki F/G yuvasına ya da
 * listede işaretli olana) tıkla, sonra yerine koymak istediğin büyüye tıkla. Maç sırasında değiştirilemez (sunucu reddeder);
 * ana rün Mühürsüz Büyü Kitabı ise maçta aynı iki adımla tek kullanımlık büyü takılır (kuralları sunucu denetler, yuvalarda
 * maçtaki büyüler görünür). Rün büyüleri (json "secilmez": Hexflash) listede yok.
 */
public class BuyuSecimEkrani extends Screen {
	private static final int YUVA_G = 120, YUVA_Y = 34, KART_G = 74, KART_Y = 40, ARA = 6, SUTUN = 4;
	private static final int YESIL = 0xFF6AE08A, MAVI = 0xFF6AB0FF, ALTIN = 0xFFFFD86A, GRI = 0xFFB8C0D0;
	private final Screen onceki;
	private final List<String> idler = secilebilirler();
	/** Değiştirilecek yuva (-1 = henüz seçilmedi). */
	private int secilenYuva = -1;
	/** İstemcide hemen gösterilen seçim (sunucu eşitlemesi gelene kadar). */
	private String[] yerel;
	private String mesaj = "";
	private int mesajRenk = GRI;

	public BuyuSecimEkrani(Screen onceki) {
		super(Component.translatable("sampiyonlar.buyu_secim.baslik"));
		this.onceki = onceki;
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.buyu_secim.tamam"), b -> onClose()).bounds(this.width / 2 - 40, this.height - 28, 80, 20).build());
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(onceki);
	}

	/** Büyü seçiminin modu (sunucudan {@code MacModuPayload}; Ar-Ge 26 aşama 4d): klasikte ARAM büyüleri listelenmez, ARAM'da kapalılar. */
	public static volatile String mod = "klasik";

	public static List<String> secilebilirler() {
		List<String> l = new ArrayList<>();
		com.kuzencraft.sampiyonlar.mac.MacModu m = com.kuzencraft.sampiyonlar.mac.MacModu.bul(mod);
		for (var e : LolVeri.sihirdarBuyuleri().getAsJsonObject("buyuler").entrySet()) {
			JsonObject b = e.getValue().getAsJsonObject();
			if (b.has("secilmez") && b.get("secilmez").getAsBoolean()) continue;
			if (com.kuzencraft.sampiyonlar.mac.AramBuyuleri.uygun(b, m)) l.add(e.getKey());
		}
		return l;
	}

	/** Maçta mı (takımlı oyuncu: büyü seçimi kilitli)? */
	private static boolean macta() {
		return MacHud.durum.asama() == 2 && MacHud.durum.takim() >= 0;
	}

	/** Maçta Mühürsüz Büyü Kitabı ana rünü var mı (tek kullanımlık büyü takılabilir)? */
	private static boolean kitap() {
		return macta() && "muhurlu_kitap".equals(RunHud.durum.ana());
	}

	private String[] secili() {
		// Kitapla maçta: yuvalarda maçtaki (takılı) büyüler
		if (kitap() && BuyuHud.durum.buyuler().size() == 2) return BuyuHud.durum.buyuler().toArray(new String[0]);
		String s = minecraft.player == null ? null : minecraft.player.getAttached(Sampiyonlar.SIHIRDAR_BUYULERI);
		var v = LolVeri.sihirdarBuyuleri().getAsJsonArray("varsayilan");
		String[] sunucu = s == null || s.split(",").length != 2 ? new String[] {v.get(0).getAsString(), v.get(1).getAsString()} : s.split(",");
		if (yerel != null && sunucu[0].equals(yerel[0]) && sunucu[1].equals(yerel[1])) yerel = null;
		return yerel != null ? yerel : sunucu;
	}

	private static JsonObject buyu(String id) {
		return LolVeri.sihirdarBuyuleri().getAsJsonObject("buyuler").getAsJsonObject(id);
	}

	// --- Yerleşim ---

	private int yuvaX(int i) {
		return this.width / 2 - YUVA_G - 6 + i * (YUVA_G + 12);
	}

	private int yuvaY() {
		return 46;
	}

	private int kartX(int i) {
		int satirdaki = Math.min(SUTUN, idler.size() - (i / SUTUN) * SUTUN);
		int genislik = satirdaki * KART_G + (satirdaki - 1) * ARA;
		return this.width / 2 - genislik / 2 + (i % SUTUN) * (KART_G + ARA);
	}

	private int kartY(int i) {
		return yuvaY() + YUVA_Y + 30 + (i / SUTUN) * (KART_Y + ARA);
	}

	private static boolean icinde(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		super.extractRenderState(g, mx, my, a);
		String[] s = secili();
		g.centeredText(this.font, this.title, this.width / 2, 12, ALTIN);
		g.centeredText(this.font, I18n.get(secilenYuva < 0 ? "sampiyonlar.buyu_secim.adim1" : "sampiyonlar.buyu_secim.adim2"),
				this.width / 2, 26, secilenYuva < 0 ? GRI : ALTIN);
		if (kitap()) g.centeredText(this.font, I18n.get("sampiyonlar.buyu_secim.kitap"), this.width / 2, 36, 0xFFC8A0FF);

		// Üstte iki yuva: [G] ve [H]
		List<FormattedCharSequence> ipucu = null;
		for (int i = 0; i < 2; i++) {
			int x = yuvaX(i), y = yuvaY();
			boolean ustunde = icinde(mx, my, x, y, YUVA_G, YUVA_Y);
			int renk = i == 0 ? YESIL : MAVI;
			g.fill(x, y, x + YUVA_G, y + YUVA_Y, secilenYuva == i ? 0xF0302810 : 0xE0141018);
			g.outline(x, y, YUVA_G, YUVA_Y, secilenYuva == i ? ALTIN : ustunde ? 0xFFFFFFFF : renk);
			if (secilenYuva == i) g.outline(x - 1, y - 1, YUVA_G + 2, YUVA_Y + 2, ALTIN);
			g.text(this.font, i == 0 ? "[G]" : "[H]", x + 5, y + 4, renk, true);
			g.item(BuyuHud.simge(s[i]), x + 6, y + 14);
			g.text(this.font, Ceviri.buyuAdi(s[i]).getString(), x + 28, y + 18, 0xFFFFFFFF, true);
			if (secilenYuva == i) {
				String degisecek = I18n.get("sampiyonlar.buyu_secim.degisecek");
				g.text(this.font, degisecek, x + YUVA_G - this.font.width(degisecek) - 4, y + 4, ALTIN, true);
			}
		}

		// Bütün büyüler
		for (int i = 0; i < idler.size(); i++) {
			String id = idler.get(i);
			int x = kartX(i), y = kartY(i);
			boolean ustunde = icinde(mx, my, x, y, KART_G, KART_Y);
			int yuva = id.equals(s[0]) ? 0 : id.equals(s[1]) ? 1 : -1;
			int cerceve = yuva == 0 ? YESIL : yuva == 1 ? MAVI : ustunde && secilenYuva >= 0 ? ALTIN : ustunde ? 0xFFFFFFFF : 0xFF4A4A5A;
			g.fill(x, y, x + KART_G, y + KART_Y, ustunde ? 0xF0242030 : 0xE0141018);
			g.outline(x, y, KART_G, KART_Y, cerceve);
			g.item(BuyuHud.simge(id), x + KART_G / 2 - 8, y + 5);
			g.centeredText(this.font, Ceviri.buyuAdi(id).getString(), x + KART_G / 2, y + 26, 0xFFE8E8E8);
			if (yuva >= 0) g.text(this.font, BuyuHud.tusEtiketi(yuva), x + 3, y + 3, yuva == 0 ? YESIL : MAVI, true);
			if (ustunde) {
				JsonObject b = buyu(id);
				ipucu = new ArrayList<>();
				ipucu.add(Component.translatable("sampiyonlar.buyu_secim.ipucu_baslik", Ceviri.buyuAdi(id), b.get("bekleme").getAsInt()).withColor(0xFFD86A).getVisualOrderText());
				ipucu.addAll(this.font.split(Ceviri.buyuAciklamasi(id).withColor(0xC8C8C8), 200));
			}
		}
		if (!mesaj.isEmpty()) g.centeredText(this.font, mesaj, this.width / 2, this.height - 42, mesajRenk);
		if (ipucu != null) g.setTooltipForNextFrame(ipucu, mx, my);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean ciftTik) {
		if (super.mouseClicked(e, ciftTik)) return true;
		if (e.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && e.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT) return false;
		String[] s = secili();
		// Yuvaya tıklama: seç / seçimi kaldır
		for (int i = 0; i < 2; i++) {
			if (icinde(e.x(), e.y(), yuvaX(i), yuvaY(), YUVA_G, YUVA_Y)) {
				secilenYuva = secilenYuva == i ? -1 : i;
				mesaj = "";
				return true;
			}
		}
		for (int i = 0; i < idler.size(); i++) {
			if (!icinde(e.x(), e.y(), kartX(i), kartY(i), KART_G, KART_Y)) continue;
			String id = idler.get(i);
			if (secilenYuva < 0) {
				// İlk tık: listedeki takılı büyüye tıklamak da o yuvayı seçer
				int yuva = id.equals(s[0]) ? 0 : id.equals(s[1]) ? 1 : -1;
				if (yuva >= 0) {
					secilenYuva = yuva;
					mesaj = "";
				} else {
					mesaj = I18n.get("sampiyonlar.buyu_secim.once_yuva");
					mesajRenk = 0xFFFF9A6A;
				}
				return true;
			}
			if (id.equals(s[secilenYuva])) {
				secilenYuva = -1;
				return true;
			}
			ClientPlayNetworking.send(new BuyuPayload(secilenYuva, id));
			if (kitap()) { // sunucu kuralları denetler, sonucu ekranın üstünde yazar; yuvalar büyü HUD'undan güncellenir
				mesaj = I18n.get("sampiyonlar.buyu_secim.kitap_istendi", secilenYuva == 0 ? "[G]" : "[H]", Ceviri.buyuAdi(id).getString());
				mesajRenk = 0xFFC8A0FF;
				secilenYuva = -1;
				return true;
			}
			String[] y = s.clone();
			if (y[1 - secilenYuva].equals(id)) y[1 - secilenYuva] = y[secilenYuva]; // öbür yuvadaysa yer değiştirir
			y[secilenYuva] = id;
			yerel = y;
			mesaj = I18n.get("sampiyonlar.buyu_secim.secildi", secilenYuva == 0 ? "[G]" : "[H]", Ceviri.buyuAdi(id).getString());
			if (macta()) {
				mesaj = I18n.get("sampiyonlar.buyu_secim.macta_degismez");
				yerel = null;
			}
			mesajRenk = yerel == null ? 0xFFFF6A6A : YESIL;
			secilenYuva = -1;
			return true;
		}
		return false;
	}

	/** Testler için: yuvanın (0 G, 1 H) ya da büyü kartının ekran pikseli merkezi. */
	public static int[] merkez(net.minecraft.client.Minecraft mc, int yuva, String id) {
		if (!(mc.gui.screen() instanceof BuyuSecimEkrani e)) return new int[] {-1, -1};
		double o = mc.getWindow().getGuiScale();
		if (id == null) return new int[] {(int) ((e.yuvaX(yuva) + YUVA_G / 2.0) * o), (int) ((e.yuvaY() + YUVA_Y / 2.0) * o)};
		int i = e.idler.indexOf(id);
		return new int[] {(int) ((e.kartX(i) + KART_G / 2.0) * o), (int) ((e.kartY(i) + KART_Y / 2.0) * o)};
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
