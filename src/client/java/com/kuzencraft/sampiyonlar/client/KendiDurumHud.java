package com.kuzencraft.sampiyonlar.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.EtkiPayload;
import com.kuzencraft.sampiyonlar.network.HasarYonuPayload;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Kendi durumum (Ar-Ge 27 C, teşhis sorun 6; LoL ayarları "Screen flash on damage" ve "Screen flash on loss of control"):
 * <ul>
 * <li><b>Hasar parlaması:</b> hasar alınca ekran kenarında kısa kırmızı parlama; şiddeti alınan kaybın azami cana oranıyla,
 * eşiğin altındaki küçük hasarda yok ({@code kendi_durum.json}). Veri {@link HasarYonuPayload} (sunucu {@code stat/HasarYonu}).</li>
 * <li><b>Düşük can:</b> can eşiğin altındayken kenarda kalıcı, yavaş atan koyu kırmızı.</li>
 * <li><b>Kitle kontrolü:</b> sert KK altındayken nişangâhın altında ikon + durum adı + kalan süre çubuğu, başlarken kenarda kısa
 * beyaz parlama. Veri mevcut etki listesi ({@code stat/EtkiListesi} → {@link EtkiPayload} → {@link EtkiHud}); gösterge açıkken
 * sunucunun KK uygulanınca yazdığı eylem çubuğu yazısı ({@code sampiyonlar.kk.*}, ör. "Stunned!") gösterilmez (yerini bu alır;
 * göstergede olmayan alay ve "yere bağlı" yazıları kalır).</li>
 * <li><b>Hasar yönü:</b> nişangâhın çevresinde kısa süre yay; yalnız görünen kaynaktan (sunucu süzer: sis/adalet).</li>
 * <li><b>Son mermi:</b> sıradaki normal vuruş şarjörün özel son mermisiyken (Dört Kurşun'un 4. kurşunu; {@link CephaneHud#sonMermiSirada})
 * ekranın yalnız sağ ve sol kenarında hafif, yavaş atan kırmızı. Maç dışında da (şampiyon seçili, sessiz mod kapısı).</li>
 * </ul>
 * Kenar katmanları tek yerde birleşir: kırmızılar (hasar + düşük can) üst üste binince toplam alfa tavanı aşılmaz, beyaz KK
 * parlaması kalan paya sığar; kule hedef uyarısı ({@link KuleUyari}) ayrı biçimde (amber köşe çerçevesi) çizilir. Hepsi yalnız
 * maçta ({@link Gorus#macta}, {@link SampiyonlarClient#modEtkin}) ve {@link GorunumAyari} bayraklarıyla kapanır.
 */
public final class KendiDurumHud {
	private KendiDurumHud() {}

	private static final JsonObject AYAR = oku();
	private static final JsonObject KENAR = AYAR.getAsJsonObject("kenar"), HASAR = AYAR.getAsJsonObject("hasarParlamasi"),
			DUSUK = AYAR.getAsJsonObject("dusukCan"), MERMI = AYAR.getAsJsonObject("sonMermi"), KK = AYAR.getAsJsonObject("kitleKontrolu"), YON = AYAR.getAsJsonObject("hasarYonu");

	/** Gösterilen sert kitle kontrolleri, öncelik sırasıyla (KitleKontrol.KkTuru ile aynı sıra; yavaşlatma ve yanma değil). */
	public static final List<String> SERT_KK = List.of("kk_bastir", "kk_havada", "kk_sersem", "kk_korku", "kk_buyu", "kk_donusum",
			"kk_kok", "kk_sustur");
	/** Göstergenin yerini aldığı eylem çubuğu yazıları (KK uygulanınca sunucunun yazdığı). Alay, yere bağlı göstergede yok: kalır. */
	private static final List<String> SUSTURULAN = List.of("sampiyonlar.kk.sersem", "sampiyonlar.kk.havada", "sampiyonlar.kk.korku",
			"sampiyonlar.kk.buyulendin", "sampiyonlar.kk.bastirma", "sampiyonlar.kk.donusum", "sampiyonlar.kk.sustur");

	/** Düşük can tonu (koyu kırmızı; renk körü paletinde de: nabız ve koyuluk ayırır). */
	private static final int DUSUK_RENK = 0x9A0C14;

	private record Yon(float aci, long zaman) {}

	private static final List<Yon> YONLER = new ArrayList<>();
	private static float hasarGucu;
	private static long hasarZamani = Long.MIN_VALUE / 2;
	private static String kkSon = "";
	private static int kkSonKalan;
	private static long kkZamani = Long.MIN_VALUE / 2;

	/** Testler için: alınan hasar paketi, son paketin oranı ve yön sayısı, son karenin kenar alfaları ve KK göstergesi. */
	public static volatile int alinan, sonYonSayisi, susturulan;
	public static volatile float sonOran;
	/** Son karede kenarın en dış alfası: [kırmızı (hasar + düşük can), beyaz (KK), yan kırmızı (son mermi)]. */
	public static volatile float[] sonKenar = new float[3];
	/** Son karede ortada gösterilen KK etkisinin kimliği ("" = yok) ve çizilen yön yayı sayısı. */
	public static volatile String sonKk = "";
	public static volatile int sonYay;

	private static JsonObject oku() {
		try (InputStream in = KendiDurumHud.class.getResourceAsStream("/data/sampiyonlar/kendi_durum.json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			throw new IllegalStateException("kendi_durum.json okunamadı", e);
		}
	}

	private static float d(JsonObject o, String a) {
		return o.get(a).getAsFloat();
	}

	/** SampiyonlarClient tek satırla çağırır. */
	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(HasarYonuPayload.TYPE, (p, ctx) -> al(p));
		// Kenar katmanı nişangâhtan önce (alt panel ve HUD üstüne biner), ortadaki gösterge ve yön yayı nişangâhtan sonra
		HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, Sampiyonlar.id("kendi_kenar"), KendiDurumHud::kenar);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Sampiyonlar.id("kendi_durum"), KendiDurumHud::merkez);
		ClientReceiveMessageEvents.ALLOW_GAME.register((mesaj, ustte) -> !(ustte && susturulur(mesaj)));
	}

	/** Gösterge açıkken KK eylem çubuğu yazısı gösterilmez. */
	private static boolean susturulur(Component mesaj) {
		if (!(mesaj.getContents() instanceof TranslatableContents t) || !SUSTURULAN.contains(t.getKey())) return false;
		if (!GorunumAyari.get().kkOrtaGosterge || !aktif()) return false;
		susturulan++;
		return true;
	}

	/** Göstergeler etkin mi: maçta, kendi şampiyonumla, izleyici değil. */
	public static boolean aktif() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.level != null && !mc.player.isSpectator() && Gorus.macta() && SampiyonlarClient.modEtkin();
	}

	public static synchronized void al(HasarYonuPayload p) {
		alinan++;
		sonOran = p.oran();
		sonYonSayisi = p.yonler().size();
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !aktif()) return;
		long simdi = mc.level.getGameTime();
		GorunumAyari ayar = GorunumAyari.get();
		float esik = d(HASAR, "esikOran"), tam = d(HASAR, "tamOran");
		if (ayar.hasarKenarUyarisi && p.oran() >= esik) {
			float guc = Math.max(d(HASAR, "enAzGuc"), Math.min(1, (p.oran() - esik) / Math.max(1.0E-3F, tam - esik)));
			// Üst üste vuruşlar: sönmekte olan parlama yenisinden güçlüyse korunur
			hasarGucu = Math.max(guc, hasarGucu * kalanPay(simdi, hasarZamani, d(HASAR, "sureTick")));
			hasarZamani = simdi;
		}
		if (ayar.hasarYonu) {
			for (float a : p.yonler()) YONLER.add(new Yon(a, simdi));
			while (YONLER.size() > 16) YONLER.removeFirst();
		}
	}

	/** Bağlantı / dünya değişince ({@link IstemciDurumu}). */
	public static synchronized void sifirla() {
		YONLER.clear();
		hasarGucu = 0;
		hasarZamani = Long.MIN_VALUE / 2;
		kkSon = "";
		kkSonKalan = 0;
		kkZamani = Long.MIN_VALUE / 2;
		sonKenar = new float[3];
		sonKk = "";
		sonYay = 0;
	}

	/** {@code bas}'tan beri geçen süreye göre 1 → 0 sönüm. */
	private static float kalanPay(float simdi, long bas, float sure) {
		float t = simdi - bas;
		return t < 0 || t >= sure ? 0 : 1 - t / sure;
	}

	// --- Ekran kenarı ---------------------------------------------------------------------------------------------

	private static void kenar(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		GorunumAyari ayar = GorunumAyari.get();
		float mermi = sonMermiAlfa(mc, ayar, delta);
		if (!aktif()) {
			// Maç dışı: yalnız son mermi uyarısı (antrenmanda da görünsün)
			sonKenar = new float[] {0, 0, Math.min(mermi, d(KENAR, "toplamAlfaTavani"))};
			if (sonKenar[2] > 0.004F) yanParilti(g, g.guiWidth(), g.guiHeight(), mermiKalinligi(g), sonKenar[2], MERMI_RENK);
			return;
		}
		float simdi = mc.level.getGameTime() + delta.getGameTimeDeltaPartialTick(false);
		kkIzle(mc.level.getGameTime());

		float hasar;
		synchronized (KendiDurumHud.class) {
			hasar = ayar.hasarKenarUyarisi ? d(HASAR, "enCokAlfa") * hasarGucu * kalanPay(simdi, hasarZamani, d(HASAR, "sureTick")) : 0;
		}
		float dusuk = 0;
		float can = mc.player.getHealth(), azami = Math.max(1, mc.player.getMaxHealth());
		if (ayar.dusukCanUyarisi && can > 0 && can / azami < d(DUSUK, "oran")) {
			float derin = 1 - can / azami / d(DUSUK, "oran"); // eşikte 0, ölümde 1
			float nabiz = 0.5F - 0.5F * (float) Math.cos(2 * Math.PI * simdi / d(DUSUK, "periyotTick"));
			dusuk = d(DUSUK, "enAzAlfa") + (d(DUSUK, "enCokAlfa") - d(DUSUK, "enAzAlfa")) * (0.4F * derin + 0.6F * nabiz);
		}
		float beyaz = ayar.kkOrtaGosterge ? d(KK, "parlamaAlfa") * kalanPay(simdi, kkZamani, d(KK, "parlamaTick")) : 0;

		float tavan = d(KENAR, "toplamAlfaTavani");
		// Kırmızılar birleşir (üst üste binen iki saydam katman gibi), tavanla sınırlı; renk hangisi baskınsa ona yakın
		float kirmizi = Math.min(tavan, 1 - (1 - hasar) * (1 - dusuk));
		float pay = hasar + dusuk <= 0 ? 0 : hasar / (hasar + dusuk);
		int ton = karistir(DUSUK_RENK, TakimRengi.rakipRengi(), pay);
		// Beyaz KK parlaması kalan paya sığar (en az biraz görünür)
		beyaz = Math.min(beyaz, Math.max(0.12F, tavan - kirmizi));
		// Son mermi yan kızarması da tavana sığar (hasar / düşük can varken onların altında kalır, ekran kıpkırmızı olmaz)
		mermi = Math.min(mermi, Math.max(0, tavan - kirmizi));
		sonKenar = new float[] {kirmizi, beyaz, mermi};
		if (kirmizi <= 0.004F && beyaz <= 0.004F && mermi <= 0.004F) return;
		int w = g.guiWidth(), h = g.guiHeight();
		int kalinlik = Math.max(8, (int) (Math.min(w, h) / d(KENAR, "kalinlikBolen")));
		if (mermi > 0.004F) yanParilti(g, w, h, mermiKalinligi(g), mermi, MERMI_RENK);
		if (kirmizi > 0.004F) parilti(g, w, h, kalinlik, kirmizi, ton);
		if (beyaz > 0.004F) parilti(g, w, h, kalinlik * 2 / 3, beyaz, 0xFFFFFF);
	}

	/** Son mermi uyarısının tonu (yumuşak kırmızı; düşük can koyu kırmızısından açık, rakip renginden bağımsız). */
	private static final int MERMI_RENK = 0xE0303A;

	/** Son mermi yan kızarmasının bu karedeki alfası (kapalı / sırada değilse 0); yavaş nabız, en az enAzAlfa. */
	private static float sonMermiAlfa(Minecraft mc, GorunumAyari ayar, DeltaTracker delta) {
		if (!ayar.sonMermiUyarisi || mc.player == null || mc.level == null || mc.player.isSpectator() || !SampiyonlarClient.modEtkin()
				|| !CephaneHud.sonMermiSirada() || !CephaneHud.gorunur()) return 0;
		float simdi = mc.level.getGameTime() + delta.getGameTimeDeltaPartialTick(false);
		float nabiz = 0.5F - 0.5F * (float) Math.cos(2 * Math.PI * simdi / d(MERMI, "periyotTick"));
		return d(MERMI, "enAzAlfa") + (d(MERMI, "enCokAlfa") - d(MERMI, "enAzAlfa")) * nabiz;
	}

	private static int mermiKalinligi(GuiGraphicsExtractor g) {
		return Math.max(10, (int) (g.guiWidth() / d(MERMI, "kalinlikBolen")));
	}

	/** Yalnız sağ ve sol kenardan içe sönen dikey şeritler (üst / alt kenar boş: göz yormasın). */
	static void yanParilti(GuiGraphicsExtractor g, int w, int h, int kalinlik, float alfa, int rgb) {
		int adim = 2;
		for (int i = 0; i < kalinlik; i += adim) {
			float k = 1 - (float) i / kalinlik;
			int ai = (int) (alfa * k * k * 255);
			if (ai <= 0) continue;
			int renk = (ai << 24) | (rgb & 0xFFFFFF);
			g.fill(i, 0, i + adim, h, renk);
			g.fill(w - i - adim, 0, w - i, h, renk);
		}
	}

	/** Kenardan içe doğru sönen şeritler (dört kenar). */
	static void parilti(GuiGraphicsExtractor g, int w, int h, int kalinlik, float alfa, int rgb) {
		int adim = 2;
		for (int i = 0; i < kalinlik; i += adim) {
			float k = 1 - (float) i / kalinlik;
			float a = alfa * k * k;
			int ai = (int) (a * 255);
			if (ai <= 0) continue;
			int renk = (ai << 24) | (rgb & 0xFFFFFF);
			g.fill(i, i, w - i, i + adim, renk);
			g.fill(i, h - i - adim, w - i, h - i, renk);
			g.fill(i, i + adim, i + adim, h - i - adim, renk);
			g.fill(w - i - adim, i + adim, w - i, h - i - adim, renk);
		}
	}

	private static int karistir(int a, int b, float t) {
		t = Math.max(0, Math.min(1, t));
		int r = (int) ((a >> 16 & 0xFF) * (1 - t) + (b >> 16 & 0xFF) * t);
		int gg = (int) ((a >> 8 & 0xFF) * (1 - t) + (b >> 8 & 0xFF) * t);
		int bb = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
		return r << 16 | gg << 8 | bb;
	}

	// --- Kitle kontrolü ---------------------------------------------------------------------------------------------

	/** Şu an süren en öncelikli sert KK (yoksa null). */
	public static EtkiPayload.Etki sertKk() {
		EtkiPayload.Etki en = null;
		int enSira = Integer.MAX_VALUE;
		for (EtkiPayload.Etki e : EtkiHud.etkiler(false, false)) {
			int i = SERT_KK.indexOf(e.id());
			if (i >= 0 && i < enSira) {
				en = e;
				enSira = i;
			}
		}
		return en;
	}

	/** Yeni ya da tazelenen sert KK'da beyaz parlama başlar. */
	private static void kkIzle(long simdi) {
		EtkiPayload.Etki e = sertKk();
		String id = e == null ? "" : e.id();
		int kalan = e == null ? 0 : EtkiHud.kalan(e);
		if (!id.isEmpty() && (!id.equals(kkSon) || kalan > kkSonKalan + 2)) kkZamani = simdi;
		kkSon = id;
		kkSonKalan = kalan;
	}

	private static void merkez(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!aktif()) {
			sonKk = "";
			sonYay = 0;
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		GorunumAyari ayar = GorunumAyari.get();
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
		float simdi = mc.level.getGameTime() + delta.getGameTimeDeltaPartialTick(false);
		sonYay = ayar.hasarYonu ? yonler(g, cx, cy, simdi, mc.player.getYRot()) : 0;
		EtkiPayload.Etki e = ayar.kkOrtaGosterge ? sertKk() : null;
		sonKk = e == null ? "" : e.id();
		if (e != null) {
			// Alt panelin "SEVİYE ATLA" yazısına ve etki satırına binmesin (küçük ekranda yukarı kayar)
			AltPanel.Yer p = AltPanel.yer(g);
			int tavan = (int) (p.y() - (24 + CephaneHud.yukseklik()) * p.olcek()) - (16 + 6);
			kkGostergesi(g, mc.font, e, cx, Math.min(cy + (int) d(KK, "gostergeAltY"), tavan));
		}
	}

	/**
	 * Nişangâhın altında: koyu plaka, solda ikon, sağında durum adı (beyaz), altında kalan süreyi gösteren daralan çubuk ve
	 * saniye. Başında alay yok (etki listesinde değil).
	 */
	private static void kkGostergesi(GuiGraphicsExtractor g, Font f, EtkiPayload.Etki e, int cx, int y) {
		String ad = I18n.get(e.ad());
		int kalan = EtkiHud.kalan(e);
		String sn = kalan < 0 ? "" : I18n.get("sampiyonlar.kendi.saniye", String.format(Locale.ROOT, "%.1f", kalan / 20.0));
		float snO = 0.75F;
		int ikon = 16, ic = Math.max(64, Math.max(f.width(ad), (int) Math.ceil(f.width(sn) * snO) + 30));
		int w = 4 + ikon + 5 + ic + 5, hh = ikon + 6;
		int x = cx - w / 2;
		g.fill(x, y, x + w, y + hh, 0xC80C1016);
		g.outline(x, y, w, hh, 0xB0FFFFFF);
		g.fill(x + 3, y + 3, x + 3 + ikon, y + 3 + ikon, AltPanel.PLAKA_IC);
		EtkiIkonu.ciz(g, f, e, x + 3, y + 3, ikon);
		int tx = x + 4 + ikon + 5;
		g.text(f, ad, tx, y + 3, 0xFFFFFFFF, true);
		if (!sn.isEmpty()) AltPanel.kucukYazi(g, f, sn, x + w - 5 - f.width(sn) * snO, y + 4, snO, 0xFFC8CCD4, true);
		// Kalan süre çubuğu
		int by = y + hh - 6, bw = x + w - 5 - tx;
		g.fill(tx, by, tx + bw, by + 3, 0xFF2A2E36);
		if (kalan > 0 && e.toplam() > 0) g.fill(tx, by, tx + (int) Math.ceil(bw * Math.min(1, kalan / (double) e.toplam())), by + 3, 0xFFF2F2F2);
	}

	// --- Hasar yönü -------------------------------------------------------------------------------------------------

	/** Süren yön yaylarını çizer. @return çizilen yay sayısı */
	private static int yonler(GuiGraphicsExtractor g, int cx, int cy, float simdi, float bakis) {
		List<Yon> l;
		synchronized (KendiDurumHud.class) {
			float sure = d(YON, "sureTick");
			YONLER.removeIf(y -> simdi - y.zaman() >= sure);
			l = new ArrayList<>(YONLER);
		}
		int r = (int) d(YON, "yaricap");
		float yay = d(YON, "yayDerece"), sure = d(YON, "sureTick");
		int rgb = TakimRengi.rakipRengi();
		for (Yon y : l) {
			float a = kalanPay(simdi, y.zaman(), sure);
			// Göreli açı: 0 = önüm (ekranda yukarı), artı = sağım (Minecraft yaw'ı sağa dönünce artar)
			float goreli = y.aci() - bakis;
			for (float d = -yay / 2; d <= yay / 2 + 0.01F; d += 4) {
				float uc = 1 - Math.abs(d) / (yay / 2); // ortası kalın ve parlak
				int alfa = (int) (255 * a * (0.45F + 0.55F * uc));
				if (alfa <= 4) continue;
				int kal = uc > 0.5F ? 3 : 2;
				g.pose().pushMatrix();
				g.pose().translate(cx, cy);
				g.pose().rotate((float) Math.toRadians(goreli + d));
				g.fill(-2, -r - kal, 3, -r, (alfa << 24) | rgb);
				g.pose().popMatrix();
			}
			// Ortada dışa bakan küçük uç (yön oku)
			g.pose().pushMatrix();
			g.pose().translate(cx, cy);
			g.pose().rotate((float) Math.toRadians(goreli));
			int ai = (int) (255 * a);
			g.fill(-3, -r - 5, 4, -r - 3, (ai << 24) | rgb);
			g.fill(-2, -r - 7, 3, -r - 5, (ai << 24) | rgb);
			g.fill(-1, -r - 9, 2, -r - 7, (ai << 24) | rgb);
			g.pose().popMatrix();
		}
		return l.size();
	}
}
