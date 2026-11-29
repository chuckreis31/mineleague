package com.kuzencraft.sampiyonlar.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Gizlilik bildirimi (mod içinde): geri bildirim penceresindeki ve maç verisi bildirimindeki ({@link VeriBildirimEkrani})
 * "Gizlilik" düğmesi açar. İki bölüm: geri bildirim (p1-p8) ve maç verisi (p9-p12, Ar-Ge 12 tanımının özeti). Ne gönderilir, ne
 * gönderilmez, kim görür, ne kadar saklanır, silme isteği, oyuncunun ve sunucu sahibinin kapatma yolu; metin
 * {@code sampiyonlar.gizlilik.p1..pN} çeviri anahtarlarında (uzun hâli docs/GIZLILIK.md; ikisi birlikte güncellenir). Sığmazsa
 * fare tekerleğiyle kayar. Kapanınca geldiği ekrana döner (geri bildirim penceresi taslağıyla).
 */
public class GizlilikEkrani extends Screen {
	/** Paragraf sayısı ({@code sampiyonlar.gizlilik.p1} ... {@code pN}). */
	public static final int PARAGRAF = 12;
	/** Maç verisi bölümünün ilk paragrafı. */
	public static final int MAC_VERISI_PARAGRAFI = 9;
	private static final int ALTIN = 0xFFFFD060, BEYAZ = 0xFFE8E8E8, GRI = 0xFFA0A0A0, ZEMIN = 0xE0101018, CERCEVE = 0xFF8A7A40;
	private static final int GEN = 340, SATIR = 10;

	private int kaydir;
	/** Kapanınca dönülecek ekran (null: geri bildirim penceresi). */
	private final Screen geri;
	/** Açılışta bu paragrafa kaydırılsın (1 = baş); ilk çizimde uygulanır. */
	private int baslangic;

	public GizlilikEkrani() {
		this(null, 1);
	}

	/** @param geri kapanınca dönülecek ekran; {@code paragraf}: açılışta görünen ilk paragraf */
	public GizlilikEkrani(Screen geri, int paragraf) {
		super(Component.translatable("sampiyonlar.gizlilik.baslik"));
		this.geri = geri;
		this.baslangic = paragraf;
	}

	private int genislik() {
		return Math.min(GEN, this.width - 16);
	}

	private int sol() {
		return (this.width - genislik()) / 2;
	}

	private int yukseklik() {
		return Math.min(this.height - 8, 24 + satirlar().size() * SATIR + 34);
	}

	private int ust() {
		return Math.max(4, (this.height - yukseklik()) / 2);
	}

	/** Görünen satır sayısı (başlık ve düğme payı düşülür). */
	private int gorunen() {
		return Math.max(1, (yukseklik() - 24 - 34) / SATIR);
	}

	/** Bütün paragraflar satırlara bölünmüş; paragraf arası bir boş satır (null). */
	private List<FormattedCharSequence> satirlar() {
		List<FormattedCharSequence> l = new ArrayList<>();
		for (int i = 1; i <= PARAGRAF; i++) {
			if (i > 1) l.add(null);
			l.addAll(this.font.split(Component.translatable("sampiyonlar.gizlilik.p" + i), genislik() - 20));
		}
		return l;
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.gizlilik.geri"), b -> onClose())
				.bounds(this.width / 2 - 50, ust() + yukseklik() - 26, 100, 20).build());
	}

	@Override
	public void onClose() {
		if (geri != null) this.minecraft.gui.setScreen(geri);
		else GeribildirimEkrani.geriDon();
	}

	/** {@code paragraf}ın ilk satırının sırası (paragraf arası boş satırlar dahil). */
	private int paragrafSatiri(int paragraf) {
		int n = 0;
		for (int i = 1; i < paragraf && i <= PARAGRAF; i++) n += this.font.split(Component.translatable("sampiyonlar.gizlilik.p" + i), genislik() - 20).size() + 1;
		return n;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		int enCok = Math.max(0, satirlar().size() - gorunen());
		kaydir = Math.max(0, Math.min(enCok, kaydir - (int) Math.signum(sy) * 2));
		return true;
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
		int gor = gorunen();
		if (baslangic > 1) {
			kaydir = paragrafSatiri(baslangic);
			baslangic = 0;
		}
		kaydir = Math.max(0, Math.min(Math.max(0, l.size() - gor), kaydir));
		for (int i = 0; i < gor && kaydir + i < l.size(); i++) {
			FormattedCharSequence s = l.get(kaydir + i);
			if (s != null) g.text(f, s, x + 10, y + 24 + i * SATIR, BEYAZ, false);
		}
		if (l.size() > gor) {
			// Kaydırma çubuğu (sağ kenar)
			int yol = gor * SATIR, boy = Math.max(8, yol * gor / l.size()), yer = (yol - boy) * kaydir / Math.max(1, l.size() - gor);
			g.fill(x + w - 5, y + 24, x + w - 3, y + 24 + yol, 0xFF2A2A34);
			g.fill(x + w - 5, y + 24 + yer, x + w - 3, y + 24 + yer + boy, GRI);
		}
		super.extractRenderState(g, mx, my, a);
	}

	/** Testler için: görünen ilk satır (kaydırma); ekran kapalıysa -1. */
	public static int kaydirma() {
		return net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof GizlilikEkrani e ? e.kaydir : -1;
	}

	/** Testler için: ekran açık mı ve kaç satır metin var. */
	public static int satirSayisi() {
		return net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof GizlilikEkrani e ? e.satirlar().size() : -1;
	}
}
