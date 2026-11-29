package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.KomutDili;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * İlk maçta bir kez açılan maç verisi bildirimi (Ar-Ge 12 §3): ne gönderilir, ne gönderilmez (kısa), nasıl değiştirilir;
 * <b>[Tamam]</b> (seçim olduğu gibi: varsayılan açık), <b>[Kapat]</b> (paylaşım kapanır), <b>[Gizlilik]</b> (gizlilik ekranının
 * maç verisi bölümü; kapanınca buraya dönülür). Esc = Tamam. Açan {@link VeriPaylasimi}.
 */
public class VeriBildirimEkrani extends Screen {
	private static final int ALTIN = 0xFFFFD060, BEYAZ = 0xFFE8E8E8, ZEMIN = 0xE0101018, CERCEVE = 0xFF8A7A40;
	private static final int GEN = 320, SATIR = 10;

	public VeriBildirimEkrani() {
		super(Component.translatable("sampiyonlar.veri.ekran_baslik"));
	}

	private int genislik() {
		return Math.min(GEN, this.width - 16);
	}

	private int sol() {
		return (this.width - genislik()) / 2;
	}

	private int yukseklik() {
		return 24 + satirlar().size() * SATIR + 34;
	}

	private int ust() {
		return Math.max(4, (this.height - yukseklik()) / 2);
	}

	/** Oyuncunun dilinde komut ({@code /mineleague veri}, İngilizcede {@code /mineleague data}). */
	private static String komut() {
		Minecraft mc = Minecraft.getInstance();
		return "/" + KomutDili.yol(mc.options.languageCode, "mineleague veri");
	}

	private List<FormattedCharSequence> satirlar() {
		List<FormattedCharSequence> l = new ArrayList<>();
		int w = genislik() - 20;
		l.addAll(this.font.split(Component.translatable("sampiyonlar.veri.ekran_p1"), w));
		l.add(null);
		l.addAll(this.font.split(Component.translatable("sampiyonlar.veri.ekran_p2"), w));
		l.add(null);
		l.addAll(this.font.split(Component.translatable("sampiyonlar.veri.ekran_p3", Component.literal(komut()).withStyle(ChatFormatting.YELLOW)), w));
		return l;
	}

	@Override
	protected void init() {
		int by = ust() + yukseklik() - 26, orta = this.width / 2;
		addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.veri.ekran_tamam").withStyle(ChatFormatting.GREEN), b -> onClose())
				.bounds(orta - 124, by, 80, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.veri.ekran_kapat"), b -> {
			VeriPaylasimi.ayarla(false);
			onClose();
		}).bounds(orta - 40, by, 80, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.gizlilik.dugme"),
				b -> this.minecraft.gui.setScreen(new GizlilikEkrani(this, GizlilikEkrani.MAC_VERISI_PARAGRAFI))).bounds(orta + 44, by, 80, 20).build());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		Font f = this.font;
		int x = sol(), y = ust(), w = genislik(), h = yukseklik();
		g.fill(0, 0, this.width, this.height, 0x80000000);
		g.fill(x, y, x + w, y + h, ZEMIN);
		g.outline(x, y, w, h, CERCEVE);
		g.centeredText(f, this.title, this.width / 2, y + 7, ALTIN);
		List<FormattedCharSequence> l = satirlar();
		for (int i = 0; i < l.size(); i++) {
			FormattedCharSequence s = l.get(i);
			if (s != null) g.text(f, s, x + 10, y + 24 + i * SATIR, BEYAZ, false);
		}
		super.extractRenderState(g, mx, my, a);
	}

	/** Testler: düğmenin gerçek piksel merkezi (0 Tamam, 1 Kapat, 2 Gizlilik; {-1,-1}: ekran kapalı). */
	public static int[] dugmeMerkezi(Minecraft mc, int i) {
		if (!(mc.gui.screen() instanceof VeriBildirimEkrani e)) return new int[] {-1, -1};
		int by = e.ust() + e.yukseklik() - 26, orta = e.width / 2;
		double gs = mc.getWindow().getGuiScale();
		int[] solX = {orta - 124, orta - 40, orta + 44};
		return new int[] {(int) ((solX[i] + 40) * gs), (int) ((by + 10) * gs)};
	}

	public static boolean acik() {
		return Minecraft.getInstance().gui.screen() instanceof VeriBildirimEkrani;
	}
}
