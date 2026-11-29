package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.network.GeribildirimDurumPayload;
import com.kuzencraft.sampiyonlar.network.GeribildirimPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Geri bildirim penceresi: 1-5 puan (isteğe bağlı), konu (Genel / Denge / Hata / Öneri), çok satırlı metin (en çok 1000
 * karakter, sayaçlı), yazılanın <b>nereye gittiğini</b> söyleyen satır (sunucunun {@link GeribildirimDurumPayload#hedef}i),
 * Gönder / Vazgeç. Kendiliğinden açılmaz: yalnız sunucu {@link GeribildirimDurumPayload#AC} yollayınca (argümansız
 * {@code /geribildirim}; maç sonu ekranındaki düğme ve maç bitince sohbete giden satır bu komutu çalıştırır). Maç dışında tuş ya da
 * HUD yok (sessiz mod). Sağ üstteki "Gizlilik" düğmesi mod içi gizlilik bildirimini ({@link GizlilikEkrani}) açar.
 * <p>Gönderince sunucunun cevabı ({@link GeribildirimDurumPayload#SONUC}) beklenir: kaydedildiyse kısa teşekkür ve kapanır,
 * reddedildiyse (bekleme süresi, boş) neden pencerede görünür. Yazılan taslak gönderilene ya da Vazgeç'e kadar saklanır
 * (maç sonrası dönüşteki yükleme ekranı pencereyi kapatırsa kendiliğinden yeniden açılır). Metin kutusu odaktayken bütün
 * tuşlar kutuya gider (mod tuşları zaten ekran açıkken çalışmaz; F3 gibi vanilya kısayolları da yutulur).
 */
public class GeribildirimEkrani extends Screen {
	public static final int AZAMI = 1000;
	private static final String[] KONULAR = {"genel", "denge", "hata", "oneri"};
	private static final int ALTIN = 0xFFFFD060, GRI = 0xFFA0A0A0, BEYAZ = 0xFFFFFFFF, YESIL = 0xFF5AD06A, HATA = 0xFFFF6A5A,
			SOLUK = 0xFF505060, ZEMIN = 0xE0101018, CERCEVE = 0xFF8A7A40;
	private static final int GEN = 300;

	/** Taslak (gönderilene ya da Vazgeç'e kadar; bağlantı kopunca silinir). */
	static int puan, konu;
	static String metin = "";
	/** Sunucunun bildirdiği hedef (bit: 1 geliştirici, 2 sunucu sahibi). */
	static int hedef;
	/** Yükleme ekranı kapatırsa yeniden açılsın. */
	private static boolean acikKalsin;
	/** Açıldığı ekran (maç sonu ekranı): kapanınca ona dönülür. */
	private static Screen onceki;

	/** Gönderildi, cevap bekleniyor (tick). */
	private int bekliyor;
	/** Kaydedildi: kapanmaya kalan tick. */
	private int kapanis = -1;
	private String mesaj = "";
	private boolean mesajHata;
	private MultiLineEditBox kutu;
	private Button gonder, vazgec, gizlilik;

	public GeribildirimEkrani() {
		super(Component.translatable("sampiyonlar.geribildirim.baslik"));
	}

	// --- Akış ------------------------------------------------------------------------------------

	/** Sunucudan: pencereyi aç ya da gönderimin sonucu. */
	public static void al(GeribildirimDurumPayload p) {
		Minecraft mc = Minecraft.getInstance();
		hedef = p.hedef();
		if (p.tur() == GeribildirimDurumPayload.AC) {
			Screen s = mc.gui.screen();
			if (s instanceof GeribildirimEkrani) return;
			onceki = s instanceof MacSonuEkrani ? s : null;
			acikKalsin = true;
			mc.gui.setScreen(new GeribildirimEkrani());
		} else if (mc.gui.screen() instanceof GeribildirimEkrani e) {
			e.sonuc(p.hata());
		} else if (p.hata().isEmpty()) {
			taslakSil();
		}
	}

	/** İstemci tick'i: yükleme ekranı pencereyi kapattıysa yeniden aç; başka ekran açıldıysa bırak. */
	public static void tick(Minecraft mc) {
		if (!acikKalsin || mc.player == null || mc.level == null) return;
		Screen s = mc.gui.screen();
		if (s == null) mc.gui.setScreen(new GeribildirimEkrani());
		else if (!(s instanceof GeribildirimEkrani) && !(s instanceof LevelLoadingScreen)) acikKalsin = false;
	}

	/** Bağlantı koptu / yeni bağlantı: taslak ve pencere gider. */
	public static void sifirla() {
		taslakSil();
		hedef = 0;
		acikKalsin = false;
		onceki = null;
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() instanceof GeribildirimEkrani) mc.gui.setScreen(null);
	}

	private static void taslakSil() {
		puan = 0;
		konu = 0;
		metin = "";
	}

	/** Gizlilik ekranından dönüş: pencere taslağıyla yeniden açılır (geldiği maç sonu ekranı korunur). */
	static void geriDon() {
		acikKalsin = true;
		Minecraft.getInstance().gui.setScreen(new GeribildirimEkrani());
	}

	public static boolean acik() {
		return Minecraft.getInstance().gui.screen() instanceof GeribildirimEkrani;
	}

	private void sonuc(String hata) {
		bekliyor = 0;
		if (hata.isEmpty()) {
			// Taslak pencere kapanırken silinir (teşekkür anında yazılan görünür kalsın)
			mesaj = I18n.get("sampiyonlar.geribildirim.tesekkur");
			mesajHata = false;
			kapanis = 30;
		} else {
			mesaj = Ceviri.coz(hata).getString();
			mesajHata = true;
		}
	}

	private void gonderBas() {
		if (!gonderilebilir() || !ClientPlayNetworking.canSend(GeribildirimPayload.TYPE)) return;
		ClientPlayNetworking.send(new GeribildirimPayload(puan, konu, metin.length() > AZAMI ? metin.substring(0, AZAMI) : metin));
		bekliyor = 100; // cevap gelmezse 5 sn sonra yeniden denenebilir
		mesaj = I18n.get("sampiyonlar.geribildirim.gonderiliyor");
		mesajHata = false;
	}

	private boolean gonderilebilir() {
		return bekliyor == 0 && kapanis < 0 && (puan > 0 || !metin.isBlank());
	}

	@Override
	public void onClose() {
		acikKalsin = false;
		Screen o = onceki;
		onceki = null;
		this.minecraft.gui.setScreen(o);
	}

	/** Ekran değişti (kapandı ya da yükleme ekranı geldi): kaydedildiyse taslak silinir, yeniden açılmaz. */
	@Override
	public void removed() {
		if (kapanis >= 0) {
			taslakSil();
			acikKalsin = false;
		}
		super.removed();
	}

	/** Vazgeç: taslak silinir, pencere kapanır. */
	private void vazgec() {
		taslakSil();
		onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void tick() {
		if (bekliyor > 0 && --bekliyor == 0 && !mesajHata) mesaj = "";
		if (kapanis > 0 && --kapanis == 0) onClose();
		if (gonder != null) gonder.active = gonderilebilir();
	}

	// --- Düzen -----------------------------------------------------------------------------------

	private int genislik() {
		return Math.min(GEN, this.width - 16);
	}

	private int sol() {
		return (this.width - genislik()) / 2;
	}

	/** Panelin üstü: dikeyde ortalı (yükseklik sabit düzene göre). */
	private int ust() {
		return Math.max(4, (this.height - yukseklik()) / 2);
	}

	private int kutuYuksekligi() {
		return Math.max(36, Math.min(90, this.height - 190));
	}

	private int yukseklik() {
		return 82 + kutuYuksekligi() + 12 + bilgiSatirlari().size() * 10 + 14 + 26;
	}

	private List<FormattedCharSequence> bilgiSatirlari() {
		String anahtar = switch (hedef & 3) {
			case 1 -> "sampiyonlar.geribildirim.hedef_gelistirici";
			case 2 -> "sampiyonlar.geribildirim.hedef_sahip";
			case 3 -> "sampiyonlar.geribildirim.hedef_ikisi";
			default -> "sampiyonlar.geribildirim.hedef_sunucu";
		};
		return this.font.split(Component.translatable(anahtar), genislik() - 16);
	}

	/** Yıldız kutusu (ekran koordinatı): {x, y, w, h}. */
	private int[] yildiz(int i) {
		return new int[] {sol() + 70 + i * 16, ust() + 24, 14, 14};
	}

	private int[] konuKutusu(int i) {
		int w = (genislik() - 70 - 8 - 3 * 4) / 4;
		return new int[] {sol() + 70 + i * (w + 4), ust() + 46, w, 14};
	}

	private static boolean icinde(int[] k, double x, double y) {
		return x >= k[0] && x < k[0] + k[2] && y >= k[1] && y < k[1] + k[3];
	}

	@Override
	protected void init() {
		int x = sol() + 8, w = genislik() - 16;
		kutu = MultiLineEditBox.builder().setX(x).setY(ust() + 70).setPlaceholder(Component.translatable("sampiyonlar.geribildirim.yer_tutucu"))
				.build(this.font, w, kutuYuksekligi(), Component.translatable("sampiyonlar.geribildirim.baslik"));
		kutu.setCharacterLimit(AZAMI);
		kutu.setValue(metin);
		kutu.setValueListener(m -> metin = m);
		addRenderableWidget(kutu);
		int by = ust() + yukseklik() - 26;
		gonder = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.geribildirim.gonder").withStyle(ChatFormatting.GREEN), b -> gonderBas())
				.bounds(this.width / 2 - 104, by, 100, 20).build());
		vazgec = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.geribildirim.vazgec"), b -> vazgec())
				.bounds(this.width / 2 + 4, by, 100, 20).build());
		// Gizlilik bildirimi (mod içinde): panelin sağ üst köşesi
		gizlilik = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.gizlilik.dugme"), b -> this.minecraft.gui.setScreen(new GizlilikEkrani()))
				.bounds(sol() + genislik() - 66, ust() + 3, 62, 14).build());
		gonder.active = gonderilebilir();
		setInitialFocus(kutu);
	}

	// --- Çizim -----------------------------------------------------------------------------------

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		Font f = this.font;
		int x = sol(), y = ust(), w = genislik(), h = yukseklik();
		g.fill(0, 0, this.width, this.height, 0x80000000);
		g.fill(x, y, x + w, y + h, ZEMIN);
		g.outline(x, y, w, h, CERCEVE);
		g.centeredText(f, this.title, this.width / 2, y + 7, ALTIN);

		// Puan: 5 yıldız (aynı yıldıza yeniden basınca 0 = verilmedi)
		g.text(f, I18n.get("sampiyonlar.geribildirim.puan"), x + 8, y + 27, BEYAZ, false);
		int uzerinde = -1;
		for (int i = 0; i < 5; i++) if (icinde(yildiz(i), mx, my)) uzerinde = i;
		for (int i = 0; i < 5; i++) {
			int[] k = yildiz(i);
			boolean dolu = uzerinde >= 0 ? i <= uzerinde : i < puan;
			g.fill(k[0], k[1], k[0] + k[2], k[1] + k[3], i == uzerinde ? 0xFF2A2A34 : 0xFF1A1A22);
			g.centeredText(f, "★", k[0] + k[2] / 2, k[1] + 3, dolu ? ALTIN : SOLUK);
		}
		g.text(f, puan == 0 ? I18n.get("sampiyonlar.geribildirim.puan_istege") : puan + "/5", yildiz(4)[0] + 20, y + 27, GRI, false);

		// Konu
		g.text(f, I18n.get("sampiyonlar.geribildirim.konu"), x + 8, y + 49, BEYAZ, false);
		for (int i = 0; i < 4; i++) {
			int[] k = konuKutusu(i);
			boolean secili = konu == i, ust = icinde(k, mx, my);
			g.fill(k[0], k[1], k[0] + k[2], k[1] + k[3], secili ? 0xFF3A3220 : ust ? 0xFF2A2A34 : 0xFF1A1A22);
			g.outline(k[0], k[1], k[2], k[3], secili ? ALTIN : 0xFF4A4A58);
			String ad = f.plainSubstrByWidth(I18n.get("sampiyonlar.geribildirim.konu." + KONULAR[i]), k[2] - 4);
			g.centeredText(f, ad, k[0] + k[2] / 2, k[1] + 3, secili ? ALTIN : BEYAZ);
		}

		super.extractRenderState(g, mx, my, a); // metin kutusu ve düğmeler

		// Nereye gittiği, sonuç (karakter sayacını kutunun kendisi çizer: sınır verilince "n/1000")
		int by = ust() + 70 + kutuYuksekligi() + 14;
		for (FormattedCharSequence s : bilgiSatirlari()) {
			g.text(f, s, x + 8, by, (hedef & 1) != 0 ? 0xFFFFE08A : GRI, false);
			by += 10;
		}
		if (!mesaj.isEmpty()) g.centeredText(f, mesaj, this.width / 2, by + 2, mesajHata ? HATA : YESIL);
	}

	// --- Girdi -----------------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean ciftTik) {
		if (e.button() == InputConstants.MOUSE_BUTTON_LEFT && kapanis < 0) {
			for (int i = 0; i < 5; i++) {
				if (icinde(yildiz(i), e.x(), e.y())) {
					puan = puan == i + 1 ? 0 : i + 1;
					return true;
				}
			}
			for (int i = 0; i < 4; i++) {
				if (icinde(konuKutusu(i), e.x(), e.y())) {
					konu = i;
					return true;
				}
			}
		}
		return super.mouseClicked(e, ciftTik);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		boolean islendi = super.keyPressed(e); // Esc kapatır; odaktaki kutu yazar
		// Metin kutusu odaktayken her tuş kutunun: F3 gibi vanilya kısayolları da çalışmasın (Esc yukarıda kapattı)
		return islendi || getFocused() == kutu;
	}

	@Override
	public boolean keyReleased(KeyEvent e) {
		return super.keyReleased(e) || getFocused() == kutu;
	}

	// --- Testler ---------------------------------------------------------------------------------

	/** Testler için: yıldız (0-4), konu (5-8), Gönder (9) ya da Gizlilik (10) düğmesinin gerçek piksel merkezi ({-1,-1}: kapalı). */
	public static int[] merkez(Minecraft mc, int ne) {
		if (!(mc.gui.screen() instanceof GeribildirimEkrani e)) return new int[] {-1, -1};
		int[] k = ne < 5 ? e.yildiz(ne) : ne < 9 ? e.konuKutusu(ne - 5) : ne == 10 ? new int[] {e.gizlilik.getX(), e.gizlilik.getY(), e.gizlilik.getWidth(), e.gizlilik.getHeight()}
				: new int[] {e.gonder.getX(), e.gonder.getY(), e.gonder.getWidth(), e.gonder.getHeight()};
		double g = mc.getWindow().getGuiScale();
		return new int[] {(int) ((k[0] + k[2] / 2.0) * g), (int) ((k[1] + k[3] / 2.0) * g)};
	}

	/** Testler için: ekrandaki hedef satırı, sonuç mesajı ve taslak. */
	public static String durum() {
		Minecraft mc = Minecraft.getInstance();
		String m = mc.gui.screen() instanceof GeribildirimEkrani e ? e.mesaj : "";
		return "hedef=" + hedef + " puan=" + puan + " konu=" + konu + " uzunluk=" + metin.length() + " mesaj=" + m;
	}

	/** Testler için: ekrandaki sonuç mesajı (kapalıysa boş). */
	public static String mesaj() {
		return Minecraft.getInstance().gui.screen() instanceof GeribildirimEkrani e ? e.mesaj : "";
	}

	/** Testler için: ekrandaki hedef satırının metni. */
	public static String hedefSatiri() {
		Minecraft mc = Minecraft.getInstance();
		if (!(mc.gui.screen() instanceof GeribildirimEkrani e)) return "";
		StringBuilder sb = new StringBuilder();
		for (FormattedCharSequence s : e.bilgiSatirlari()) {
			s.accept((i, st, c) -> {
				sb.appendCodePoint(c);
				return true;
			});
			sb.append(' ');
		}
		return sb.toString().trim();
	}
}
