package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.network.LobiIslemPayload;
import com.kuzencraft.sampiyonlar.network.LobiPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/**
 * Takım seçme (lobi) ekranı ({@code mac/Lobi}): solda Mavi takım, sağda Kırmızı takım (5'er yuva), altta İzleyiciler.
 * Boş yuvaya tıklayan o takıma katılır; takımdaki oyuncu panellerin altındaki rol çubuğundan koridorunu/rolünü seçer
 * (satırlarda herkesin rolü görünür; seçim ekranındaki rol düğmeleri yalnız filtre); "İzleyici ol" takımdan çıkarır; karşı takımdaki bir satırın ⇄ düğmesi yer
 * değiştirme isteği gönderir (gelen istek altta Kabul/Ret ile cevaplanır). Yönetici ek olarak: takım başlığında "+ Bot",
 * bot satırında ×, oyuncunun adına tıklayıp bir bölüme tıklayarak taşıma, Bot doldur, Başlat, Lobiyi kapat.
 * Bütün kararlar sunucuda; ekran yalnız istek gönderir. Renkler takımın gerçek tarafı (Mavi/Kırmızı): lobide taraf seçilir.
 * Lobi kapalıyken bu sınıf hiçbir şey çizmez, göndermez (sessiz mod).
 */
public class LobiEkrani extends Screen {
	/** Sunucudan gelen son lobi durumu (lobi kapalıyken {@link LobiPayload#KAPALI}). */
	public static LobiPayload durum = LobiPayload.KAPALI;
	/** Ekran açılacak (yükleme ekranı kapanınca). */
	private static boolean acilacak;
	/** Botların zorluğu (0 kolay, 1 orta, 2 zor); oturum boyunca hatırlanır. */
	private static int zorluk = 1;
	/** Testler için: "yeniden aç" sohbet satırı kaç kez yazıldı. */
	public static int yenidenAcMesajSayisi;

	private static final int MAVI = 0xFF5AA8FF, KIRMIZI = 0xFFFF5A50, GRI = 0xFF9A9A90, BEYAZ = 0xFFF0ECE0, ALTIN = 0xFFFFD86A,
			YESIL = 0xFF6AE08A, HATA = 0xFFFF6A6A, ZEMIN = 0xE0141018, USTUNDE = 0xF0242030;
	private static final int BASLIK = 14, SATIR = 13, IZLEYICI_SUTUN = 3;

	/** Bir tıklanabilir alan (her karede yeniden kurulur). */
	private record Alan(String id, int x, int y, int w, int h, Runnable tik, Component ipucu) {
		boolean icinde(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final List<Alan> alanlar = new ArrayList<>();
	/** Yöneticinin taşımak için seçtiği oyuncu (null = yok). */
	private String secili;
	private Button izleyiciOl, kapat, zorlukDugmesi, doldur, baslat, iptal, kabul, ret, haritaDugmesi, modDugmesi;
	private int altY;

	public LobiEkrani() {
		super(Component.translatable("sampiyonlar.lobi.baslik"));
	}

	// --- Ağ / akış -----------------------------------------------------------------------------------------

	public static void kaydet() {
		ClientPlayNetworking.registerGlobalReceiver(LobiPayload.TYPE, (payload, context) -> al(context.client(), payload));
		ClientTickEvents.END_CLIENT_TICK.register(LobiEkrani::istemciTick);
	}

	static void al(Minecraft mc, LobiPayload p) {
		if (!p.acik()) {
			sifirla();
			if (mc.gui.screen() instanceof LobiEkrani) mc.gui.setScreen(null);
			return;
		}
		durum = p;
		if (!p.ekraniAc() || mc.gui.screen() instanceof LobiEkrani) return;
		if (mc.player == null || mc.gui.screen() instanceof LevelLoadingScreen) acilacak = true;
		else mc.gui.setScreen(new LobiEkrani());
	}

	private static void istemciTick(Minecraft mc) {
		if (!acilacak) return;
		if (!durum.acik()) acilacak = false;
		else if (mc.player != null && mc.gui.screen() == null) {
			acilacak = false;
			mc.gui.setScreen(new LobiEkrani());
		}
	}

	/** Bağlantı değişince ({@link IstemciDurumu}) ve lobi kapanınca. */
	public static void sifirla() {
		durum = LobiPayload.KAPALI;
		acilacak = false;
	}

	private static void gonder(int islem, String hedef, int sayi) {
		if (ClientPlayNetworking.canSend(LobiIslemPayload.TYPE)) ClientPlayNetworking.send(new LobiIslemPayload(islem, hedef, sayi));
	}

	// --- Yardımcılar ---------------------------------------------------------------------------------------

	private String benimAdim() {
		return minecraft.player == null ? "" : minecraft.player.getScoreboardName();
	}

	/** Benim bölümüm ({@link LobiPayload#MAVI}, {@link LobiPayload#KIRMIZI}, {@link LobiPayload#IZLEYICI}). */
	private int benimBolumum() {
		String ben = benimAdim();
		for (LobiPayload.Satir s : durum.satirlar()) if (s.ad().equals(ben)) return s.bolum();
		return LobiPayload.IZLEYICI;
	}

	private static List<LobiPayload.Satir> bolumdekiler(int bolum) {
		List<LobiPayload.Satir> l = new ArrayList<>();
		for (LobiPayload.Satir s : durum.satirlar()) if (s.bolum() == bolum) l.add(s);
		return l;
	}

	private static String takimId(int bolum) {
		return bolum == LobiPayload.MAVI ? "mavi" : "kirmizi";
	}

	private static Component zorlukAdi() {
		return Component.translatable("sampiyonlar.bot.zorluk." + new String[] {"kolay", "orta", "zor"}[zorluk]);
	}

	// --- Ekran ---------------------------------------------------------------------------------------------

	/** Seçili haritanın görünen adı (Ar-Ge 26 aşama 4d; dil anahtarı yoksa kimlik). */
	static String haritaAdi(String kimlik) {
		String a = "sampiyonlar.lobi.harita_adi." + kimlik;
		String m = I18n.get(a);
		return m.equals(a) ? kimlik : m;
	}

	/** Listede {@code simdi}'den sonraki öğe (sona gelince başa döner). */
	static String sonraki(List<String> l, String simdi) {
		if (l.isEmpty()) return simdi;
		int i = l.indexOf(simdi);
		return l.get((i + 1) % l.size());
	}

	@Override
	protected void init() {
		// Harita ve mod (Ar-Ge 26 aşama 4d): herkes görür, yalnız yönetici tıklayınca sıradakine geçer (sunucu da denetler)
		haritaDugmesi = addRenderableWidget(Button.builder(Component.empty(),
				b -> gonder(LobiIslemPayload.HARITA, sonraki(durum.haritalar(), durum.harita()), 0)).bounds(0, 0, 80, 13).build());
		modDugmesi = addRenderableWidget(Button.builder(Component.empty(),
				b -> gonder(LobiIslemPayload.MOD, "aram".equals(durum.mod()) ? "klasik" : "aram", 0)).bounds(0, 0, 80, 13).build());
		izleyiciOl = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.lobi.izleyici_ol"),
				b -> gonder(LobiIslemPayload.IZLEYICI_OL, "", 0)).bounds(0, 0, 80, 20).build());
		zorlukDugmesi = addRenderableWidget(Button.builder(Component.empty(), b -> zorluk = (zorluk + 1) % 3).bounds(0, 0, 80, 20).build());
		doldur = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.lobi.bot_doldur"),
				b -> gonder(LobiIslemPayload.BOT_DOLDUR, "", zorluk)).bounds(0, 0, 80, 20).build());
		baslat = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.lobi.baslat").withStyle(ChatFormatting.GREEN),
				b -> gonder(LobiIslemPayload.BASLAT, "", 0)).bounds(0, 0, 80, 20).build());
		iptal = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.lobi.iptal"),
				b -> gonder(LobiIslemPayload.IPTAL, "", 0)).bounds(0, 0, 80, 20).build());
		kapat = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.lobi.kapat"), b -> onClose()).bounds(0, 0, 80, 20).build());
		kabul = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.lobi.kabul").withStyle(ChatFormatting.GREEN),
				b -> gonder(LobiIslemPayload.DEGIS_KABUL, "", 0)).bounds(0, 0, 60, 16).build());
		ret = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.lobi.ret").withStyle(ChatFormatting.RED),
				b -> gonder(LobiIslemPayload.DEGIS_RET, "", 0)).bounds(0, 0, 60, 16).build());
	}

	/** Alttaki düğmeleri görünürlüğe göre ortalanmış satırlara dizer (sığmazsa iki satır). */
	private void dugmeleriDiz() {
		boolean yetkili = durum.yetkili();
		izleyiciOl.visible = benimBolumum() != LobiPayload.IZLEYICI;
		zorlukDugmesi.setMessage(Component.translatable("sampiyonlar.lobi.zorluk", zorlukAdi()));
		zorlukDugmesi.visible = doldur.visible = baslat.visible = iptal.visible = yetkili;
		haritaDugmesi.setMessage(Component.translatable("sampiyonlar.lobi.harita", haritaAdi(durum.harita())));
		modDugmesi.setMessage(Component.translatable("sampiyonlar.lobi.mod", Component.translatable("sampiyonlar.mod." + durum.mod())));
		haritaDugmesi.active = yetkili && durum.haritalar().size() > 1;
		modDugmesi.active = yetkili;
		List<Button> l = new ArrayList<>();
		// Harita ve mod üst köşelerde (alt düğme sıraları değişmez); yönetici olmayan için yalnız gösterge
		for (Button b : new Button[] {haritaDugmesi, modDugmesi}) b.setWidth(Math.max(50, this.font.width(b.getMessage()) + 12));
		haritaDugmesi.setPosition(4, 2);
		modDugmesi.setPosition(this.width - 4 - modDugmesi.getWidth(), 2);
		for (Button b : new Button[] {izleyiciOl, zorlukDugmesi, doldur, baslat, iptal, kapat}) {
			if (!b.visible) continue;
			b.setWidth(Math.max(50, this.font.width(b.getMessage()) + 12));
			l.add(b);
		}
		List<List<Button>> satirlar = new ArrayList<>();
		List<Button> satir = new ArrayList<>();
		int g = 0;
		for (Button b : l) {
			if (!satir.isEmpty() && g + 4 + b.getWidth() > this.width - 8) {
				satirlar.add(satir);
				satir = new ArrayList<>();
				g = 0;
			}
			g += (satir.isEmpty() ? 0 : 4) + b.getWidth();
			satir.add(b);
		}
		if (!satir.isEmpty()) satirlar.add(satir);
		int y = this.height - 24;
		for (int i = satirlar.size() - 1; i >= 0; i--) {
			List<Button> s = satirlar.get(i);
			int toplam = -4;
			for (Button b : s) toplam += b.getWidth() + 4;
			int x = this.width / 2 - toplam / 2;
			for (Button b : s) {
				b.setX(x);
				b.setY(y);
				x += b.getWidth() + 4;
			}
			y -= 22;
		}
		altY = y + 22;
	}

	@Override
	public void tick() {
		if (!durum.acik()) minecraft.gui.setScreen(null); // lobi kapandı (paket gelmeden önce de)
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		dugmeleriDiz();
		// İstek satırı: Kabul/Ret düğmeleri (super çizer)
		boolean gelen = !durum.gelenIstek().isEmpty();
		kabul.visible = ret.visible = gelen;
		// İstek bloğu İzleyiciler panelinin altında (panel yükseklikleri durumdan bilinir; düğmeler super'den önce yerleşmeli)
		int takimAlt = 30 + BASLIK + Math.max(com.kuzencraft.sampiyonlar.mac.Botlar.TAKIM_BOYU,
				Math.max(bolumdekiler(LobiPayload.MAVI).size(), bolumdekiler(LobiPayload.KIRMIZI).size())) * SATIR + 3;
		int izleyiciSatir = Math.max(1, (bolumdekiler(LobiPayload.IZLEYICI).size() + IZLEYICI_SUTUN - 1) / IZLEYICI_SUTUN);
		int rolY = takimAlt + 6 + BASLIK + izleyiciSatir * SATIR + 3 + 6;
		boolean takimda = benimBolumum() != LobiPayload.IZLEYICI;
		int istekY = rolY + (takimda ? ROL_H + 6 : 0);
		if (gelen) {
			kabul.setPosition(this.width / 2 - 62, istekY + 11);
			ret.setPosition(this.width / 2 + 2, istekY + 11);
		}
		super.extractRenderState(g, mx, my, a);
		alanlar.clear();
		String ben = benimAdim();
		int benim = benimBolumum();
		boolean yetkili = durum.yetkili();
		if (secili != null && !yetkili) secili = null;

		g.centeredText(this.font, this.title, this.width / 2, 6, ALTIN);
		String ipucu = secili != null ? I18n.get("sampiyonlar.lobi.tasi_secili", secili)
				: I18n.get(yetkili ? "sampiyonlar.lobi.ipucu_yonetici" : "sampiyonlar.lobi.ipucu");
		g.centeredText(this.font, ipucu, this.width / 2, 17, secili != null ? ALTIN : GRI);

		// İki takım paneli
		int panelG = Math.min(170, (this.width - 24) / 2);
		int ust = 30;
		int enAlt = ust;
		for (int bolum : new int[] {LobiPayload.MAVI, LobiPayload.KIRMIZI}) {
			int x = bolum == LobiPayload.MAVI ? this.width / 2 - panelG - 5 : this.width / 2 + 5;
			enAlt = Math.max(enAlt, takimPaneli(g, mx, my, bolum, x, ust, panelG, ben, benim, yetkili));
		}
		// İzleyiciler
		izleyiciPaneli(g, mx, my, this.width / 2 - panelG - 5, enAlt + 6, panelG * 2 + 10, ben, yetkili);

		if (takimda) rolCubugu(g, mx, my, rolY, ben, benim);

		// Yer değiştirme isteği (gelen ya da giden) ve son işlemin sonucu
		if (gelen) {
			g.centeredText(this.font, I18n.get("sampiyonlar.lobi.istek_geldi", durum.gelenIstek(), durum.gelenKalanSn()), this.width / 2, istekY, ALTIN);
		} else if (!durum.gidenIstek().isEmpty()) {
			g.centeredText(this.font, I18n.get("sampiyonlar.lobi.istek_bekliyor", durum.gidenIstek(), durum.gidenKalanSn()), this.width / 2, istekY, GRI);
		}
		if (!durum.mesaj().isEmpty()) {
			g.centeredText(this.font, Ceviri.coz(durum.mesaj()), this.width / 2, altY - 11, durum.mesajHata() ? HATA : YESIL);
		}
		for (Alan al : alanlar) {
			if (al.ipucu() != null && al.icinde(mx, my)) {
				g.setTooltipForNextFrame(al.ipucu(), mx, my);
				break;
			}
		}
	}

	/** @return panelin alt kenarı */
	private int takimPaneli(GuiGraphicsExtractor g, int mx, int my, int bolum, int x, int y, int w, String ben, int benim, boolean yetkili) {
		List<LobiPayload.Satir> l = bolumdekiler(bolum);
		int renk = bolum == LobiPayload.MAVI ? MAVI : KIRMIZI;
		int yuva = Math.max(com.kuzencraft.sampiyonlar.mac.Botlar.TAKIM_BOYU, l.size());
		boolean dolu = l.size() >= com.kuzencraft.sampiyonlar.mac.Botlar.TAKIM_BOYU;
		int h = BASLIK + yuva * SATIR + 3;
		g.fill(x, y, x + w, y + h, ZEMIN);
		g.fill(x, y, x + w, y + BASLIK, bolum == LobiPayload.MAVI ? 0xC0183A60 : 0xC0601A18);
		g.outline(x, y, w, h, benim == bolum ? ALTIN : renk);
		String takim = takimId(bolum);
		g.text(this.font, I18n.get("sampiyonlar.takim." + takim), x + 4, y + 3, renk, true);
		String sayac = l.size() + "/" + com.kuzencraft.sampiyonlar.mac.Botlar.TAKIM_BOYU;
		int sayacX = x + w - 4 - this.font.width(sayac);
		// Yönetici: başlıkta "+ Bot"
		if (yetkili && !dolu) {
			String bot = I18n.get("sampiyonlar.lobi.bot_ekle");
			int bw = this.font.width(bot) + 6, bx = sayacX - 6 - bw;
			boolean ust = mx >= bx && mx < bx + bw && my >= y + 1 && my < y + BASLIK - 1;
			g.fill(bx, y + 1, bx + bw, y + BASLIK - 1, ust ? 0xFF3A5A3A : 0xFF243824);
			g.text(this.font, bot, bx + 3, y + 3, YESIL, true);
			alanlar.add(new Alan("bot_ekle:" + takim, bx, y + 1, bw, BASLIK - 2, () -> gonder(LobiIslemPayload.BOT_EKLE, takim, zorluk),
					Component.translatable("sampiyonlar.lobi.bot_ekle_ipucu", zorlukAdi())));
		}
		g.text(this.font, sayac, sayacX, y + 3, dolu ? ALTIN : BEYAZ, true);
		// Seçili oyuncu bu panele taşınabilir: başlığa tıkla
		if (secili != null) alanlar.add(new Alan("panel:" + takim, x, y, w, BASLIK, () -> tasi(bolum), null));

		for (int i = 0; i < yuva; i++) {
			int sy = y + BASLIK + 1 + i * SATIR;
			if (i >= l.size()) {
				// Boş yuva: tıkla → katıl (ya da seçili oyuncuyu taşı)
				boolean ustunde = mx >= x + 1 && mx < x + w - 1 && my >= sy && my < sy + SATIR;
				boolean katilabilir = secili != null || benim != bolum;
				if (ustunde && katilabilir) g.fill(x + 1, sy, x + w - 1, sy + SATIR, USTUNDE);
				String metin = ustunde && katilabilir ? I18n.get(secili != null ? "sampiyonlar.lobi.buraya_tasi" : "sampiyonlar.lobi.katil")
						: I18n.get("sampiyonlar.lobi.bos");
				g.text(this.font, metin, x + 6, sy + 3, ustunde && katilabilir ? YESIL : 0xFF5A5A62, false);
				if (katilabilir) {
					String id = "bos:" + takim + (i == l.size() ? "" : ":" + i);
					alanlar.add(new Alan(id, x + 1, sy, w - 2, SATIR, () -> {
						if (secili != null) tasi(bolum);
						else gonder(LobiIslemPayload.KATIL, takim, 0);
					}, null));
				}
				continue;
			}
			LobiPayload.Satir s = l.get(i);
			boolean benMi = s.ad().equals(ben);
			if (benMi) g.fill(x + 1, sy, x + w - 1, sy + SATIR, 0x40FFD86A);
			if (i >= com.kuzencraft.sampiyonlar.mac.Botlar.TAKIM_BOYU) g.fill(x + 1, sy, x + w - 1, sy + SATIR, 0x60FF3030); // fazla kişi
			int sag = x + w - 3;
			// Yer değiştir: karşı takımdan (izleyici için: dolu takımdan)
			if (!benMi && (benim != LobiPayload.IZLEYICI ? benim != bolum : dolu)) {
				sag = kucukDugme(g, mx, my, "degis:" + s.ad(), "⇄", sag, sy, ALTIN,
						() -> gonder(LobiIslemPayload.DEGIS_ISTE, s.ad(), 0),
						Component.translatable(s.bot() ? "sampiyonlar.lobi.degis_bot_ipucu" : "sampiyonlar.lobi.degis_ipucu", s.ad()));
			}
			if (yetkili && s.bot()) {
				sag = kucukDugme(g, mx, my, "cikar:" + s.ad(), "×", sag, sy, HATA,
						() -> gonder(LobiIslemPayload.BOT_CIKAR, s.ad(), 0), Component.translatable("sampiyonlar.lobi.cikar_ipucu"));
			}
			var rol = com.kuzencraft.sampiyonlar.mac.Roller.bul(s.rol());
			if (rol != null) {
				String kisa = rol.kisaMetni();
				int rw = this.font.width(kisa);
				g.text(this.font, kisa, sag - rw, sy + 3, rol.renk(), true);
				sag -= rw + 4;
			}
			adCiz(g, mx, my, s, x + 4, sy, sag - x - 6, benMi, yetkili);
		}
		return y + h;
	}

	private void izleyiciPaneli(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String ben, boolean yetkili) {
		List<LobiPayload.Satir> l = bolumdekiler(LobiPayload.IZLEYICI);
		int satir = Math.max(1, (l.size() + IZLEYICI_SUTUN - 1) / IZLEYICI_SUTUN);
		int h = BASLIK + satir * SATIR + 3;
		g.fill(x, y, x + w, y + h, ZEMIN);
		g.fill(x, y, x + w, y + BASLIK, 0xC0303038);
		g.outline(x, y, w, h, benimBolumum() == LobiPayload.IZLEYICI ? ALTIN : 0xFF6A6A72);
		g.text(this.font, I18n.get("sampiyonlar.lobi.izleyiciler"), x + 4, y + 3, 0xFFD0D0D8, true);
		String sayac = String.valueOf(l.size());
		g.text(this.font, sayac, x + w - 4 - this.font.width(sayac), y + 3, BEYAZ, true);
		if (secili != null) alanlar.add(new Alan("panel:izleyici", x, y, w, h, () -> tasi(LobiPayload.IZLEYICI), null));
		if (l.isEmpty()) {
			g.text(this.font, I18n.get("sampiyonlar.lobi.izleyici_yok"), x + 6, y + BASLIK + 3, 0xFF5A5A62, false);
			return;
		}
		int sutunG = w / IZLEYICI_SUTUN;
		for (int i = 0; i < l.size(); i++) {
			LobiPayload.Satir s = l.get(i);
			int sx = x + (i % IZLEYICI_SUTUN) * sutunG, sy = y + BASLIK + 1 + (i / IZLEYICI_SUTUN) * SATIR;
			boolean benMi = s.ad().equals(ben);
			if (benMi) g.fill(sx + 1, sy, sx + sutunG - 1, sy + SATIR, 0x40FFD86A);
			adCiz(g, mx, my, s, sx + 4, sy, sutunG - 8, benMi, yetkili);
		}
	}

	/** Satır adı (bot etiketiyle); yönetici için tıklanınca taşımaya seçilir. */
	private void adCiz(GuiGraphicsExtractor g, int mx, int my, LobiPayload.Satir s, int x, int sy, int w, boolean benMi, boolean yetkili) {
		int cx = x;
		if (s.bot()) {
			String bot = I18n.get("sampiyonlar.lobi.bot");
			g.fill(cx - 1, sy + 2, cx + this.font.width(bot) + 2, sy + SATIR - 2, 0xFF3A3A44);
			g.text(this.font, bot, cx + 1, sy + 3, 0xFFB8C0D0, false);
			cx += this.font.width(bot) + 5;
		}
		boolean sec = s.ad().equals(secili);
		String ad = s.ad() + (benMi ? " " + I18n.get("sampiyonlar.lobi.sen") : "");
		ad = this.font.plainSubstrByWidth(ad, Math.max(10, x + w - cx));
		g.text(this.font, ad, cx, sy + 3, sec ? ALTIN : benMi ? 0xFFFFF0B0 : s.bot() ? 0xFFC8C8D0 : BEYAZ, true);
		if (yetkili) {
			int aw = Math.max(10, x + w - cx);
			boolean ustunde = mx >= cx && mx < cx + aw && my >= sy && my < sy + SATIR;
			if (ustunde || sec) g.outline(cx - 2, sy, Math.min(aw, this.font.width(ad) + 4), SATIR, sec ? ALTIN : 0x80FFFFFF);
			alanlar.add(new Alan("ad:" + s.ad(), cx - 2, sy, aw, SATIR, () -> secili = sec ? null : s.ad(),
					Component.translatable("sampiyonlar.lobi.tasi_ipucu")));
		}
	}

	private static final int ROL_H = 16;

	/**
	 * Rol (koridor) çubuğu: "Rolün:" + 5 rol. Benim rolüm vurgulu; takımdaki başka bir insanın rolü sönük (ipucu: kimin);
	 * botun rolü seçilebilir (bot boş role geçer). Seçimi sunucu denetler. ARAM'da orman yok (Ar-Ge 26): düğmesi gizli.
	 */
	private void rolCubugu(GuiGraphicsExtractor g, int mx, int my, int y, String ben, int benim) {
		var roller = com.kuzencraft.sampiyonlar.mac.Roller.HEPSI;
		if ("aram".equals(durum.mod())) roller = roller.stream().filter(r -> !"orman".equals(r.id())).toList();
		String benimRol = "";
		Map<String, String> insanda = new HashMap<>();
		for (LobiPayload.Satir s : bolumdekiler(benim)) {
			if (s.ad().equals(ben)) benimRol = s.rol();
			else if (!s.bot() && !s.rol().isEmpty()) insanda.put(s.rol(), s.ad());
		}
		String etiket = I18n.get("sampiyonlar.lobi.rolun");
		int bw = 0;
		for (var r : roller) bw = Math.max(bw, this.font.width(r.adMetni()) + 10);
		int toplam = this.font.width(etiket) + 6 + roller.size() * (bw + 4) - 4;
		int x = this.width / 2 - toplam / 2;
		g.text(this.font, etiket, x, y + 4, ALTIN, true);
		x += this.font.width(etiket) + 6;
		for (var r : roller) {
			boolean benimki = r.id().equals(benimRol);
			String tutan = insanda.get(r.id());
			boolean ustunde = mx >= x && mx < x + bw && my >= y && my < y + ROL_H;
			int zemin = benimki ? 0xFF3A3420 : tutan != null ? 0xFF1C1C22 : ustunde ? 0xFF3A3A48 : 0xFF2A2A34;
			g.fill(x, y, x + bw, y + ROL_H, zemin);
			if (benimki) g.outline(x, y, bw, ROL_H, ALTIN);
			int renk = tutan != null ? 0xFF5A5A62 : r.renk();
			g.centeredText(this.font, r.adMetni(), x + bw / 2, y + 4, renk);
			String id = r.id();
			Component ipucu = tutan != null ? Component.translatable("sampiyonlar.lobi.rol_kimde", tutan)
					: Component.translatable("sampiyonlar.lobi.rol_ipucu", Component.translatable("sampiyonlar.rol." + id));
			alanlar.add(new Alan("rol:" + id, x, y, bw, ROL_H, () -> {
				if (!id.equals(rolBenim())) gonder(LobiIslemPayload.ROL, id, 0);
			}, ipucu));
			x += bw + 4;
		}
	}

	/** Sunucunun bildirdiği rolüm ("" = yok). */
	private String rolBenim() {
		String ben = benimAdim();
		for (LobiPayload.Satir s : durum.satirlar()) if (s.ad().equals(ben)) return s.rol();
		return "";
	}

	/** Satırın sağında küçük düğme. @return bir sonraki düğmenin sağ kenarı */
	private int kucukDugme(GuiGraphicsExtractor g, int mx, int my, String id, String simge, int sag, int sy, int renk, Runnable tik, Component ipucu) {
		int bw = 11, bx = sag - bw;
		boolean ustunde = mx >= bx && mx < bx + bw && my >= sy + 1 && my < sy + SATIR - 1;
		g.fill(bx, sy + 1, bx + bw, sy + SATIR - 1, ustunde ? 0xFF4A4A5A : 0xFF2A2A34);
		g.centeredText(this.font, simge, bx + bw / 2 + 1, sy + 3, renk);
		alanlar.add(new Alan(id, bx, sy + 1, bw, SATIR - 2, tik, ipucu));
		return bx - 2;
	}

	private void tasi(int bolum) {
		if (secili == null) return;
		gonder(LobiIslemPayload.TASI, secili, bolum);
		secili = null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean ciftTik) {
		if (super.mouseClicked(e, ciftTik)) return true;
		if (e.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return false;
		// Önce küçük düğmeler ve adlar (panel alanları sonra eklendi ama daha geniş): en dar eşleşen
		Alan en = null;
		for (Alan al : alanlar) {
			if (al.icinde(e.x(), e.y()) && (en == null || al.w() * al.h() < en.w() * en.h())) en = al;
		}
		if (en == null) {
			secili = null;
			return false;
		}
		en.tik().run();
		return true;
	}

	@Override
	public void onClose() {
		boolean yazilsin = durum.acik();
		super.onClose();
		if (yazilsin && minecraft.player != null) {
			minecraft.player.sendSystemMessage(yenidenAcMesaji());
			yenidenAcMesajSayisi++;
		}
	}

	/** "Takım seçme ekranını yeniden açmak için /vadi lobi" (komut adı dile göre: /rift lobby); tıklanınca çalışır. */
	public static Component yenidenAcMesaji() {
		String komut = I18n.get("sampiyonlar.lobi.ac_komut");
		Component k = Component.literal(komut).withStyle(st -> st.withColor(ChatFormatting.AQUA).withUnderlined(true)
				.withClickEvent(new ClickEvent.RunCommand(komut))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(komut))));
		return Component.translatable("sampiyonlar.lobi.yeniden_ac", k).withStyle(ChatFormatting.YELLOW);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// --- Testler -------------------------------------------------------------------------------------------

	/** Son çizilen karedeki alanların ekran pikseli merkezleri (ör. "bos:mavi", "degis:Ad", "bot_ekle:kirmizi"). */
	public static Map<String, int[]> alanMerkezleri(Minecraft mc) {
		Map<String, int[]> m = new HashMap<>();
		if (!(mc.gui.screen() instanceof LobiEkrani e)) return m;
		double o = mc.getWindow().getGuiScale();
		for (Alan al : e.alanlar) m.put(al.id(), new int[] {(int) ((al.x() + al.w() / 2.0) * o), (int) ((al.y() + al.h() / 2.0) * o)});
		String[] adlar = {"izleyici_ol", "zorluk", "doldur", "baslat", "iptal", "kapat", "kabul", "ret"};
		Button[] dugmeler = {e.izleyiciOl, e.zorlukDugmesi, e.doldur, e.baslat, e.iptal, e.kapat, e.kabul, e.ret};
		for (int i = 0; i < adlar.length; i++) {
			Button b = dugmeler[i];
			if (b != null && b.visible) m.put("dugme:" + adlar[i], new int[] {(int) ((b.getX() + b.getWidth() / 2.0) * o), (int) ((b.getY() + b.getHeight() / 2.0) * o)});
		}
		return m;
	}
}
