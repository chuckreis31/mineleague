package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import net.minecraft.client.resources.language.I18n;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.network.SecimDurumPayload;
import com.kuzencraft.sampiyonlar.network.SecimPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Şampiyon seçim ekranı: her şampiyon için portre, ad, rol ve 4 yetenek ikonu içeren bir kart.
 * Karta tıklamak sadece ön seçim yapar (maçta takım arkadaşları görür); "Kilitle" düğmesi seçimi kesinleştirir.
 * Maçın seçim aşamasında solda takımının seçimleri ve kalan süre görünür; ekran maç başlayana kadar açık kalır.
 * Yasaklama aşamasında (çok oyunculu maç) aynı ekran yasak seçer: karta tıkla, "Yasakla"; yasaklananlar seçimde kapalıdır.
 */
public class SecimEkrani extends Screen {
	private static final int KART_G = 110;
	private static final int KART_Y = 134;
	private static final int BOSLUK = 8;
	private static final int UST = 54;
	private static final int ALT = 34, ALT_IKI_SATIR = 56;
	/** Alt şeridin yüksekliği: dar pencerede iki satır (üstte rün sayfası seçici, altta düğmeler), genişte tek satır. */
	private int alt = ALT;
	/** Takım paneli genişliği (sadece maç seçiminde). */
	private static final int TAKIM_G = 128;

	/** Sunucudan gelen takım seçim durumu (maç seçimi dışında BOS). */
	public static SecimDurumPayload takim = SecimDurumPayload.BOS;

	/** Ekranda gösterilenler: gösterilen dile göre alfabetik, arama kutusuna göre süzülmüş. */
	private final List<Champion> sampiyonlar = new ArrayList<>();
	private double kaydirma;
	/** Arama kutusu (ad içinde geçen; büyük/küçük harf ve Türkçe karakter duyarsız; LoL adı da: arama_takma_adlari.json). */
	private net.minecraft.client.gui.components.EditBox arama;
	private String aramaMetni = "";
	/** Kilitle/Bırak ile kapandı mı (değilse kapanınca sohbete "yeniden aç" mesajı). */
	private boolean secimYapildi;
	/** Karta tıklanan (henüz kilitlenmemiş) şampiyon. */
	private String aday = "";
	private Button kilitleDugmesi, birakDugmesi;
	/** A14 takas: gelen isteğe Kabul / Ret (son hazırlık bandında) ve takım satırlarındaki "⇄" alanları (ad → x, y, g, y). */
	private Button takasKabul, takasRet;
	private final java.util.Map<String, int[]> takasAlanlari = new java.util.HashMap<>();

	public SecimEkrani() {
		super(Component.translatable("sampiyonlar.secim.baslik"));
		suz();
	}

	// --- Sıralama ve arama --------------------------------------------------------------------------------

	/** Şampiyon kimliği → LoL adları (assets/sampiyonlar/arama_takma_adlari.json; dosya yoksa boş, arama yalnız özgün adla). */
	private static java.util.Map<String, List<String>> takmaAdlar;

	private static java.util.Map<String, List<String>> takmaAdlar() {
		if (takmaAdlar != null) return takmaAdlar;
		java.util.Map<String, List<String>> m = new java.util.HashMap<>();
		try (java.io.InputStream in = SecimEkrani.class.getResourceAsStream("/assets/sampiyonlar/arama_takma_adlari.json")) {
			if (in != null) {
				var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
				for (var e : json.entrySet()) {
					if (!e.getValue().isJsonArray()) continue; // _aciklama
					List<String> l = new ArrayList<>();
					for (var a : e.getValue().getAsJsonArray()) l.add(normal(a.getAsString()));
					m.put(e.getKey(), l);
				}
			}
		} catch (Exception e) {
			com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.warn("arama_takma_adlari.json okunamadı: {}", e.toString());
		}
		return takmaAdlar = m;
	}

	/** Şampiyonun LoL adıyla araması var mı (test: yeni parti takma ad dosyasına girmiş mi). */
	public static boolean takmaAdiVar(String id) {
		return !takmaAdlar().getOrDefault(id, List.of()).isEmpty();
	}

	/** Aramada karşılaştırma biçimi: küçük harf, Türkçe/aksanlı harfler düz (ı→i, ş→s...), harf ve rakam dışı atılır. */
	public static String normal(String s) {
		String k = java.text.Normalizer.normalize(s.toLowerCase(java.util.Locale.ROOT).replace('ı', 'i'), java.text.Normalizer.Form.NFD);
		StringBuilder b = new StringBuilder(k.length());
		for (int i = 0; i < k.length(); i++) {
			char c = k.charAt(i);
			if (Character.isLetterOrDigit(c)) b.append(c);
		}
		return b.toString();
	}

	/** Şampiyon aramaya uyuyor mu? (gösterilen ad, Türkçe ad, kimlik ya da LoL adı içinde geçen) */
	public static boolean uyar(Champion c, String aramaNormal) {
		if (aramaNormal.isEmpty()) return true;
		if (normal(Ceviri.sampiyonAdi(c).getString()).contains(aramaNormal) || normal(c.ad()).contains(aramaNormal)
				|| normal(c.id()).contains(aramaNormal)) return true;
		for (String t : takmaAdlar().getOrDefault(c.id(), List.of())) if (t.contains(aramaNormal)) return true;
		return false;
	}

	/** Bütün şampiyonlar, gösterilen dildeki ada göre o dilin harf sırasıyla (Türkçede ç ş ı ö ü yerinde). */
	public static List<Champion> alfabetik() {
		String dil = net.minecraft.client.Minecraft.getInstance().getLanguageManager().getSelected();
		java.text.Collator k = java.text.Collator.getInstance(java.util.Locale.forLanguageTag(dil.replace('_', '-')));
		k.setStrength(java.text.Collator.SECONDARY);
		List<Champion> l = new ArrayList<>(ChampionRegistry.all());
		java.util.Map<String, String> ad = new java.util.HashMap<>();
		for (Champion c : l) ad.put(c.id(), Ceviri.sampiyonAdi(c).getString());
		l.sort((a, b) -> k.compare(ad.get(a.id()), ad.get(b.id())));
		return l;
	}

	private void suz() {
		String q = normal(aramaMetni);
		sampiyonlar.clear();
		sonAramListesi = aramListesi();
		if (aramSecimi()) { // ARAM (Ar-Ge 26 aşama 4d): yalnız kartların + takımının kulübesi + elindeki şampiyon
			for (String id : sonAramListesi) {
				Champion c = com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get(id);
				if (c != null && uyar(c, q) && rolUyar(c, rolFiltresi)) sampiyonlar.add(c);
			}
		} else for (Champion c : alfabetik()) if (uyar(c, q) && rolUyar(c, rolFiltresi)) sampiyonlar.add(c);
		kaydirma = Math.max(0, Math.min(kaydirma, maksKaydirmaGuvenli()));
	}

	private int maksKaydirmaGuvenli() {
		return this.width == 0 ? 0 : maksKaydirma();
	}

	/**
	 * Rol filtresi ("" = Hepsi): yalnız o rolde oynanan şampiyonlar gösterilir (botların rol havuzuyla aynı kaynak:
	 * {@link Champion#roller()}). Oyuncunun rolünü değiştirmez: rol lobide seçilir ({@code LobiEkrani}); off-role seçim serbest.
	 */
	private String rolFiltresi = "";
	/** Rol filtresi düğmeleri ("" = Hepsi; testler gerçek tıklamayla dener). */
	private final java.util.Map<String, Button> rolDugmeleri = new java.util.HashMap<>();

	/** Şampiyon bu rol filtresine uyar mı ("" = hepsi). */
	public static boolean rolUyar(Champion c, String rol) {
		return rol.isEmpty() || c.roller().contains(rol);
	}

	/** Maçın şampiyon seçim aşamasında mıyız? */
	public static boolean macSecimi() {
		return MacHud.durum.asama() == 1 && MacHud.durum.takim() >= 0;
	}

	private String benimAdim() {
		return minecraft.player == null ? "" : minecraft.player.getScoreboardName();
	}

	/** ARAM seçimi mi (Ar-Ge 26 aşama 4d: kartlar + takım kulübesi; ön seçim, kilitle ve yasak yok)? */
	public static boolean aramSecimi() {
		return macSecimi() && takim.aram();
	}

	/** ARAM'da gösterilecek şampiyonlar: önce kartlarım, sonra kulübe, en sonda elimdeki (sırayla, tekrarsız). Klasikte boş. */
	static List<String> aramListesi() {
		if (!aramSecimi()) return List.of();
		java.util.LinkedHashSet<String> l = new java.util.LinkedHashSet<>(takim.kartlar());
		for (SecimDurumPayload.Kart k : takim.kulube()) l.add(k.sampiyon());
		String el = SampiyonlarClient.durum.sampiyon();
		if (!el.isEmpty()) l.add(el);
		return List.copyOf(l);
	}

	/** Son {@link #suz} anındaki ARAM listesi (değişince liste yenilenir). */
	private List<String> sonAramListesi = List.of();

	/** ARAM kulübesinde bu şampiyonun durumu ({@link SecimDurumPayload.Kart}; kulübede değilse -1). */
	private static int kulubeDurumu(String id) {
		for (SecimDurumPayload.Kart k : takim.kulube()) if (k.sampiyon().equals(id)) return k.durum();
		return -1;
	}

	/** Seçimin yasaklama bölümünde miyiz? */
	public static boolean yasakModu() {
		return macSecimi() && takim.yasak();
	}

	/** Son çizimdeki mod: yasaktan seçime geçince ön seçim (yasaklanan şampiyon) temizlenir. */
	private boolean sonYasak;

	/** Maç seçiminde bu oyuncu kilitledi mi? */
	private boolean kilitledim() {
		if (!macSecimi()) return false;
		for (SecimDurumPayload.Satir s : takim.satirlar()) {
			if (s.ad().equals(benimAdim())) return s.kilitli();
		}
		return false;
	}

	/** Takım arkadaşlarının kilitlediği şampiyonlar (seçilemez); seçimde yasaklananlar ve rakibin kilitledikleri de (A13). */
	private Set<String> alinanlar() {
		Set<String> l = new HashSet<>();
		if (!macSecimi() || aramSecimi()) return l; // ARAM: kart durumları kulübe listesinden
		if (!yasakModu()) {
			l.addAll(takim.yasaklilar());
			l.addAll(rakipKilitli());
		}
		for (SecimDurumPayload.Satir s : takim.satirlar()) {
			if (s.kilitli() && !s.ad().equals(benimAdim()) && !s.sampiyon().isEmpty()) l.add(s.sampiyon());
		}
		return l;
	}

	/** Rakibin kilitlediği şampiyonlar (A13: LoL Draft'ta bir şampiyon maçta bir kez). */
	private static Set<String> rakipKilitli() {
		Set<String> l = new HashSet<>();
		for (SecimDurumPayload.Satir s : takim.rakipler()) if (s.kilitli() && !s.sampiyon().isEmpty()) l.add(s.sampiyon());
		return l;
	}

	/** Sıralı seçimde (A12) kilitleme sırası bende mi? (Yasakta ve son hazırlıkta değil.) */
	public static boolean siradayim(net.minecraft.client.Minecraft mc) {
		if (!macSecimi() || takim.yasak() || takim.sonlandirma() || mc.player == null) return false;
		String ben = mc.player.getScoreboardName();
		for (SecimDurumPayload.Satir s : takim.satirlar()) if (s.ad().equals(ben)) return s.sirada();
		return false;
	}

	private boolean siradayim() {
		return siradayim(minecraft);
	}

	@Override
	protected void init() {
		if (aday.isEmpty()) aday = SampiyonlarClient.durum.sampiyon();
		// Arama kutusu (sol üst; maçta takım paneli bunun altında başlar). Açılınca odakta: yazmaya başlamak yeter.
		arama = new net.minecraft.client.gui.components.EditBox(this.font, 8, 8, 120, 16, Component.translatable("sampiyonlar.secim.ara"));
		arama.setMaxLength(32);
		arama.setHint(Component.translatable("sampiyonlar.secim.ara").withColor(0x808890));
		arama.setValue(aramaMetni);
		arama.setResponder(m -> {
			aramaMetni = m;
			kaydirma = 0;
			suz();
		});
		addRenderableWidget(arama);
		setInitialFocus(arama);
		// Rol filtresi: Hepsi + 5 rol; tıklanan rolün şampiyonları gösterilir, seçili role tekrar tıklayınca Hepsi'ne döner.
		// Yalnız gösterim: oyuncunun rolü değişmez (rol lobide seçilir).
		var roller = com.kuzencraft.sampiyonlar.mac.Roller.HEPSI;
		if (aramSecimi()) roller = roller.stream().filter(r -> !"orman".equals(r.id())).toList(); // ARAM: orman yok (Ar-Ge 26)
		if ("orman".equals(rolFiltresi) && aramSecimi()) rolFiltresi = "";
		rolDugmeleri.clear();
		int rg = 56, ra = 4, rx = this.width / 2 - ((roller.size() + 1) * (rg + ra) - ra) / 2;
		for (int i = 0; i <= roller.size(); i++) {
			String id = i == 0 ? "" : roller.get(i - 1).id();
			int renk = i == 0 ? 0xFFFFFF : roller.get(i - 1).renk() & 0xFFFFFF;
			String ad = i == 0 ? I18n.get("sampiyonlar.secim.rol_hepsi") : roller.get(i - 1).adMetni();
			boolean secili = id.equals(rolFiltresi);
			rolDugmeleri.put(id, addRenderableWidget(Button.builder(Component.literal((secili ? "▶ " : "") + ad).withColor(secili ? renk : 0xFFFFFF), b -> {
				rolFiltresi = secili ? "" : id;
				kaydirma = 0;
				suz();
				rebuildWidgets();
			}).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("sampiyonlar.secim.rol_filtre_ipucu")))
					.bounds(rx + i * (rg + ra), 26, rg, 18).build()));
		}
		// Alt düğmeler: her biri yazısına yetecek genişlikte. Rün sayfası seçici (açılır liste + kalem) uzun sayfa adı için geniş olmalı:
		// aynı satıra sığıyorsa düğmelerin yanında, sığmıyorsa (küçük pencere) düğmelerin üstünde ayrı satırda.
		int a = 4, kalem = 20, EN_COK = 120, SECICI_ISTENEN = 130, SECICI_EN_COK = 220;
		String[][] yazilar = {{"sampiyonlar.secim.kilitle", "sampiyonlar.secim.kilitlendi", "sampiyonlar.secim.yasakla", "sampiyonlar.secim.yasaklandi_tik", "sampiyonlar.secim.sirani_bekle"},
				{"sampiyonlar.secim.birak"}, {"sampiyonlar.buyu_secim.baslik"}, {"sampiyonlar.ekran.kapat"}};
		int[] bg = new int[4];
		int toplamDugme = 0;
		for (int i = 0; i < 4; i++) {
			int w = 0;
			for (String k : yazilar[i]) w = Math.max(w, this.font.width(I18n.get(k)));
			bg[i] = Math.max(56, Math.min(EN_COK, w + 14));
			toplamDugme += bg[i];
		}
		int yer = this.width - 16;
		boolean tekSatir = toplamDugme + 4 * a + SECICI_ISTENEN + kalem + 2 <= yer;
		alt = tekSatir ? ALT : ALT_IKI_SATIR;
		int y = this.height - ALT + 8; // düğme satırı
		int rs, sx, sy;
		if (tekSatir) {
			rs = Math.min(SECICI_EN_COK, yer - toplamDugme - 4 * a - kalem - 2);
			sx = this.width / 2 - (toplamDugme + rs + 2 + kalem + 4 * a) / 2;
			sy = y;
		} else {
			rs = Math.min(SECICI_EN_COK, yer - kalem - 2);
			sx = this.width / 2 - (rs + 2 + kalem) / 2;
			sy = y - 24;
		}
		int x = tekSatir ? sx : this.width / 2 - (toplamDugme + 3 * a) / 2; // düğmelerin ilk x'i
		kilitleDugmesi = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.secim.kilitle"), b -> kilitle())
				.bounds(x, y, bg[0], 20).build());
		x += bg[0] + a;
		birakDugmesi = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.secim.birak"), b -> {
			if (yasakModu()) { // boş yasak: kimseyi yasaklamadan kilitle, ekran açık kalır
				aday = "";
				secimYapildi = true;
				ClientPlayNetworking.send(new SecimPayload("", true));
				return;
			}
			aday = "";
			secimYapildi = true;
			ClientPlayNetworking.send(new SecimPayload("", true));
			onClose();
		}).bounds(x, y, bg[1], 20).build());
		x += bg[1] + a;
		addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.buyu_secim.baslik"), b -> minecraft.gui.setScreen(new BuyuSecimEkrani(this)))
				.bounds(x, y, bg[2], 20).build());
		x += bg[2] + a;
		int kapatX;
		if (tekSatir) {
			addRenderableWidget(RunSayfaListesi.dugme(this, x, sy, rs, 20, () -> aday));
			addRenderableWidget(Button.builder(Component.literal("✎"), b -> minecraft.gui.setScreen(new RunSecimEkrani(this, aday)))
					.tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("sampiyonlar.run_sayfa.duzenle_ipucu")))
					.bounds(x + rs + 2, sy, kalem, 20).build());
			kapatX = x + rs + 2 + kalem + a;
		} else {
			addRenderableWidget(RunSayfaListesi.dugme(this, sx, sy, rs, 20, () -> aday));
			addRenderableWidget(Button.builder(Component.literal("✎"), b -> minecraft.gui.setScreen(new RunSecimEkrani(this, aday)))
					.tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("sampiyonlar.run_sayfa.duzenle_ipucu")))
					.bounds(sx + rs + 2, sy, kalem, 20).build());
			kapatX = x;
		}
		addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.ekran.kapat"), b -> onClose())
				.bounds(kapatX, y, bg[3], 20).build());
		int kg = Math.max(this.font.width(I18n.get("sampiyonlar.secim.takas_kabul")), this.font.width(I18n.get("sampiyonlar.secim.takas_ret"))) + 12;
		takasKabul = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.secim.takas_kabul").withStyle(net.minecraft.ChatFormatting.GREEN),
				b -> ClientPlayNetworking.send(new com.kuzencraft.sampiyonlar.network.SecimTakasPayload(com.kuzencraft.sampiyonlar.network.SecimTakasPayload.KABUL, "")))
				.bounds(0, 0, kg, 16).build());
		takasRet = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.secim.takas_ret").withStyle(net.minecraft.ChatFormatting.RED),
				b -> ClientPlayNetworking.send(new com.kuzencraft.sampiyonlar.network.SecimTakasPayload(com.kuzencraft.sampiyonlar.network.SecimTakasPayload.RET, "")))
				.bounds(0, 0, kg, 16).build());
		dugmeleriGuncelle();
	}

	private void dugmeleriGuncelle() {
		if (kilitleDugmesi == null) return;
		kilitleDugmesi.visible = birakDugmesi.visible = !aramSecimi(); // ARAM: karta tıklamak seçer; bırakmak yok
		boolean kilitli = kilitledim();
		boolean yasak = yasakModu();
		// A12: maç seçiminde kilitleme yalnız sıra gelince (ön seçim her zaman)
		boolean sirasiDegil = macSecimi() && !yasak && !kilitli && !siradayim();
		kilitleDugmesi.active = !aday.isEmpty() && !kilitli && !sirasiDegil && !alinanlar().contains(aday)
				&& (macSecimi() || !aday.equals(SampiyonlarClient.durum.sampiyon()));
		kilitleDugmesi.setMessage(Component.translatable(yasak ? (kilitli ? "sampiyonlar.secim.yasaklandi_tik" : "sampiyonlar.secim.yasakla")
				: kilitli ? "sampiyonlar.secim.kilitlendi" : sirasiDegil ? "sampiyonlar.secim.sirani_bekle" : "sampiyonlar.secim.kilitle"));
		birakDugmesi.setMessage(Component.translatable(yasak ? "sampiyonlar.secim.yasak_yok_dugme" : "sampiyonlar.secim.birak"));
		birakDugmesi.active = yasak ? !kilitli : !macSecimi() && !SampiyonlarClient.durum.sampiyon().isEmpty();
		// A14: gelen takas isteği bandı (kart alanının üstünde; küçük pencerede de görünür)
		boolean gelen = takasBandiVar() && !takim.takasGelen().isEmpty();
		takasKabul.visible = takasRet.visible = gelen;
		for (Button r : rolDugmeleri.values()) r.visible = !takasBandiVar(); // bant onların yerinde: tıklama alttaki düğmeye gitmesin
		if (gelen) {
			int[] b = takasBandi();
			takasRet.setPosition(b[2] - 3 - takasRet.getWidth(), b[1] + 3);
			takasKabul.setPosition(takasRet.getX() - 3 - takasKabul.getWidth(), b[1] + 3);
		}
	}

	/** Son hazırlıkta takas bandı gösterilecek mi (gelen ya da giden istek var)? */
	private static boolean takasBandiVar() {
		return macSecimi() && takim.sonlandirma() && (!takim.takasGelen().isEmpty() || !takim.takasGiden().isEmpty());
	}

	/** Takas bandının kutusu (x0, y0, x1, y1): tam genişlikte, rol süzgeci satırının yerinde (son hazırlıkta seçim bitti). */
	private int[] takasBandi() {
		return new int[] {6, 24, this.width - 6, 46};
	}

	/** Takas bandı: gelen istek (kim, iki şampiyon, kalan süre; Kabul / Ret düğmeleri) ya da bekleyen giden istek. */
	private void takasBandiCiz(GuiGraphicsExtractor g) {
		int[] b = takasBandi();
		g.fill(b[0], b[1], b[2], b[3], 0xF0182030);
		g.outline(b[0], b[1], b[2] - b[0], b[3] - b[1], 0xFFFFD86A);
		String metin;
		if (!takim.takasGelen().isEmpty()) {
			String onun = "", benim = "";
			for (SecimDurumPayload.Satir st : takim.satirlar()) {
				String ad = st.sampiyon().isEmpty() ? "" : Ceviri.sampiyonAdi(st.sampiyon()).getString();
				if (st.ad().equals(takim.takasGelen())) onun = ad;
				if (st.ad().equals(benimAdim())) benim = ad;
			}
			metin = I18n.get("sampiyonlar.secim.takas_gelen_bant", takim.takasGelen(), onun, benim, takim.takasKalan());
		} else {
			metin = I18n.get("sampiyonlar.secim.takas_giden_bant", takim.takasGiden(), takim.takasKalan());
		}
		int sag = takasKabul.visible ? takasKabul.getX() - 4 : b[2] - 4;
		g.text(this.font, kisalt(metin, sag - b[0] - 6), b[0] + 5, b[1] + 7, 0xFFFFD86A, true);
	}

	private void kilitle() {
		if (aday.isEmpty()) return;
		ClientPlayNetworking.send(new SecimPayload(aday, true));
		secimYapildi = true;
		// Maç seçiminde ekran açık kalır (takımı izle); maç dışında hemen kapanır
		if (!macSecimi()) onClose();
	}

	/** Seçim yapılmadan kapatıldıysa (Esc / Kapat) sohbete tıklanabilir "yeniden açmak için /sampiyon" yaz. */
	@Override
	public void onClose() {
		boolean yazilsin = !secimYapildi && (macSecimi() ? !kilitledim() : SampiyonlarClient.durum.sampiyon().isEmpty());
		super.onClose();
		if (yazilsin && minecraft.player != null) {
			minecraft.player.sendSystemMessage(yenidenAcMesaji());
			yenidenAcMesajSayisi++;
		}
	}

	/** Testler için: "yeniden aç" mesajı kaç kez yazıldı. */
	public static int yenidenAcMesajSayisi;

	/** "Seçim ekranını yeniden açmak için /sampiyon" (komut dile göre: /champion); komuta tıklanınca çalışır. */
	public static Component yenidenAcMesaji() {
		String komut = I18n.get("sampiyonlar.secim.yeniden_ac_komut");
		Component k = Component.literal(komut).withStyle(st -> st.withColor(net.minecraft.ChatFormatting.AQUA).withUnderlined(true)
				.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand(komut))
				.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal(komut))));
		return Component.translatable("sampiyonlar.secim.yeniden_ac", k).withStyle(net.minecraft.ChatFormatting.YELLOW);
	}

	private int solKenar() {
		return macSecimi() ? TAKIM_G + 10 : 0;
	}

	/** Sağdaki rakip takım paneli (A13; yalnız maç seçiminde, rakip varsa). */
	private int sagKenar() {
		return macSecimi() && !takim.rakipler().isEmpty() ? TAKIM_G + 10 : 0;
	}

	private int sutun() {
		return Math.max(1, Math.min(sampiyonlar.size(), (this.width - solKenar() - sagKenar() - 20) / (KART_G + BOSLUK)));
	}

	private int kartX(int i) {
		int s = sutun();
		int satirdaki = Math.min(s, sampiyonlar.size() - (i / s) * s);
		int genislik = satirdaki * KART_G + (satirdaki - 1) * BOSLUK;
		int orta = solKenar() + (this.width - solKenar() - sagKenar()) / 2;
		return orta - genislik / 2 + (i % s) * (KART_G + BOSLUK);
	}

	private int kartY(int i) {
		return UST + (i / sutun()) * (KART_Y + BOSLUK) - (int) kaydirma;
	}

	private int maksKaydirma() {
		int satir = (sampiyonlar.size() + sutun() - 1) / sutun();
		int icerik = satir * (KART_Y + BOSLUK) - BOSLUK;
		return Math.max(0, icerik - (this.height - UST - alt));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		if (!aramListesi().equals(sonAramListesi)) suz(); // ARAM kartları / kulübe değişti
		boolean yasakModu = yasakModu();
		if (sonYasak && !yasakModu) aday = ""; // yasak bitti: yasakladığın şampiyon ön seçim olarak kalmasın
		sonYasak = yasakModu;
		dugmeleriGuncelle();
		super.extractRenderState(g, mx, my, a);
		if (yasakModu) g.centeredText(this.font, Component.translatable("sampiyonlar.secim.bir_sampiyon_yasakla"), this.width / 2, 12, 0xFFFF6A6A);
		else if (aramSecimi()) g.centeredText(this.font, Component.translatable(takim.sonlandirma() ? "sampiyonlar.aram.secim.baslik_son" : "sampiyonlar.aram.secim.baslik"),
				this.width / 2, 12, 0xFF6AE0FF);
		else if (macSecimi()) g.centeredText(this.font, siraBasligi(), this.width / 2, 12, siradayim() ? 0xFF6AE0FF : 0xFFFFD86A);
		else g.centeredText(this.font, this.title, this.width / 2, 12, 0xFFFFD86A);
		Set<String> yasakli = macSecimi() && !yasakModu ? new HashSet<>(takim.yasaklilar()) : Set.of();
		Set<String> rakipte = macSecimi() && !yasakModu ? rakipKilitli() : Set.of();

		String secili = SampiyonlarClient.durum.sampiyon();
		boolean kilitli = kilitledim();
		Set<String> alinan = alinanlar();
		List<FormattedCharSequence> ipucu = null;

		g.enableScissor(0, UST - 4, this.width, this.height - alt + 2);
		for (int i = 0; i < sampiyonlar.size(); i++) {
			Champion c = sampiyonlar.get(i);
			int x = kartX(i), y = kartY(i);
			if (y + KART_Y < UST - 4 || y > this.height - alt) continue;

			boolean ustunde = mx >= x && mx < x + KART_G && my >= y && my < y + KART_Y && my < this.height - alt;
			// Maç seçiminde "SEÇİLİ" ancak kilitlenince; maç dışında mevcut şampiyonun
			boolean seciliMi = !yasakModu && c.id().equals(secili) && (!macSecimi() || kilitli || aramSecimi());
			boolean adayMi = c.id().equals(aday) && !seciliMi;
			boolean alindi = alinan.contains(c.id());
			int cerceve = seciliMi ? 0xFF6AE08A : adayMi ? (yasakModu ? 0xFFFF5A5A : 0xFF60E0FF) : ustunde && !alindi ? 0xFFFFD86A : 0xFF4A4A5A;

			g.fill(x, y, x + KART_G, y + KART_Y, ustunde ? 0xE8201A28 : 0xE0141018);
			g.outline(x, y, KART_G, KART_Y, cerceve);
			if (ustunde || seciliMi || adayMi) g.outline(x + 1, y + 1, KART_G - 2, KART_Y - 2, cerceve & 0x80FFFFFF);

			// Portre
			int px = x + (KART_G - 64) / 2, py = y + 6;
			g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(c.id()), px, py, 0, 0, 64, 64, 64, 64);
			if (seciliMi) {
				g.fill(px, py + 54, px + 64, py + 64, 0xC0103018);
				g.centeredText(this.font, I18n.get(macSecimi() ? "sampiyonlar.secim.kart.kilitli" : "sampiyonlar.secim.kart.secili"), x + KART_G / 2, py + 55, 0xFF6AE08A);
			} else if (aramSecimi()) { // ARAM kart durumu: kulübede kilitli / bekliyor, ya da benim kartım
				int kd = kulubeDurumu(c.id());
				if (kd == SecimDurumPayload.Kart.KILITLI || kd == SecimDurumPayload.Kart.BEKLIYOR) {
					g.fill(px, py, px + 64, py + 64, 0xA0000000);
					g.centeredText(this.font, I18n.get(kd == SecimDurumPayload.Kart.KILITLI ? "sampiyonlar.aram.secim.kilitli_kart" : "sampiyonlar.aram.secim.bekliyor"),
							x + KART_G / 2, py + 28, 0xFFFF8A6A);
				} else if (takim.kartlar().contains(c.id()) && kd < 0) {
					g.fill(px, py + 54, px + 64, py + 64, 0xC0102030);
					g.centeredText(this.font, I18n.get("sampiyonlar.aram.secim.kartin"), x + KART_G / 2, py + 55, 0xFF60E0FF);
				}
			} else if (adayMi && yasakModu) {
				g.fill(px, py, px + 64, py + 64, kilitli ? 0xA0400008 : 0x60400008);
				g.centeredText(this.font, I18n.get(kilitli ? "sampiyonlar.secim.kart.yasaklandi" : "sampiyonlar.secim.kart.yasakla"), x + KART_G / 2, py + 28, 0xFFFF6A6A);
			} else if (adayMi) {
				g.fill(px, py + 54, px + 64, py + 64, 0xC0102030);
				g.centeredText(this.font, I18n.get("sampiyonlar.secim.kart.kilitle"), x + KART_G / 2, py + 55, 0xFF60E0FF);
			} else if (yasakli.contains(c.id())) {
				g.fill(px, py, px + 64, py + 64, 0xC0200004);
				g.centeredText(this.font, I18n.get("sampiyonlar.secim.kart.yasakli"), x + KART_G / 2, py + 28, 0xFFFF4A4A);
			} else if (rakipte.contains(c.id())) {
				g.fill(px, py, px + 64, py + 64, 0xB0300010);
				g.centeredText(this.font, I18n.get("sampiyonlar.secim.kart.rakipte"), x + KART_G / 2, py + 28, 0xFFFF8A6A);
			} else if (alindi) {
				g.fill(px, py, px + 64, py + 64, 0xA0000000);
				g.centeredText(this.font, I18n.get(yasakModu ? "sampiyonlar.secim.kart.yasaklandi" : "sampiyonlar.secim.kart.alindi"), x + KART_G / 2, py + 28, 0xFFFF6A6A);
			}

			g.centeredText(this.font, kisalt(Ceviri.sampiyonAdi(c).getString(), KART_G - 6), x + KART_G / 2, y + 74, 0xFFFFFFFF);
			g.centeredText(this.font, kisalt(Ceviri.rol(c).getString(), KART_G - 6), x + KART_G / 2, y + 85, 0xFF9AA4B0);

			// Yetenek ikonları
			int ikonY = y + 100;
			int ikonX0 = x + (KART_G - (4 * 24 + 3 * 2)) / 2;
			for (int s = 0; s < 4; s++) {
				int ix = ikonX0 + s * 26;
				g.blit(RenderPipelines.GUI_TEXTURED, Dokular.kucukIkon(c.id(), s), ix, ikonY, 0, 0, 24, 24, 24, 24);
				if (mx >= ix && mx < ix + 24 && my >= ikonY && my < ikonY + 24) {
					g.outline(ix - 1, ikonY - 1, 26, 26, 0xFFFFFFFF);
					ipucu = yetenekIpucu(c, s);
				}
			}

			// Pasif (yuvasız) varsa portrenin üstüne gelince göster
			if (c.pasif() != null && mx >= px && mx < px + 64 && my >= py && my < py + 64) {
				ipucu = metin(I18n.get("sampiyonlar.secim.pasif_baslik", Ceviri.pasifAdi(c).getString()), Ceviri.pasifAciklamasi(c).getString());
			}
		}
		g.disableScissor();
		if (sampiyonlar.isEmpty()) g.centeredText(this.font, I18n.get("sampiyonlar.secim.sonuc_yok", aramaMetni), solKenar() + (this.width - solKenar()) / 2, UST + 30, 0xFF9AA4B0);

		if (macSecimi()) takimPaneli(g);
		if (sagKenar() > 0) rakipPaneli(g);
		if (takasBandiVar()) {
			takasBandiCiz(g);
			takasKabul.extractRenderState(g, mx, my, a); // bant düğmelerin üstüne çizildi: düğmeler yeniden
			takasRet.extractRenderState(g, mx, my, a);
		}
		for (int[] r : takasAlanlari.values()) {
			if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) ipucu = List.of(Component.translatable("sampiyonlar.secim.takas_iste").getVisualOrderText());
		}

		if (maksKaydirma() > 0) {
			String ipucuMetni = kaydirma < maksKaydirma() ? I18n.get("sampiyonlar.secim.kaydir", sampiyonlar.size()) : I18n.get("sampiyonlar.secim.yukari_kaydir");
			int ix = this.width - this.font.width(ipucuMetni) - 6;
			int baslikG = this.font.width(yasakModu ? Component.translatable("sampiyonlar.secim.bir_sampiyon_yasakla") : macSecimi() ? siraBasligi() : this.title);
			// başlığın sağında (rol düğmeleriyle çakışmasın); uzun başlığın (sıralı seçim) üstüne binecekse yazılmaz
			if (ix > this.width / 2 + baslikG / 2 + 6) g.text(this.font, ipucuMetni, ix, 12, 0xFF8A8A8A, false);
		}
		if (ipucu != null) {
			g.setTooltipForNextFrame(ipucu, mx, my);
		}
	}

	/** Sol panel: kalan süre ve takım arkadaşlarının seçimleri (kilitli: yeşil tik, ön seçim: soluk). */
	private void takimPaneli(GuiGraphicsExtractor g) {
		int x = 6, y = UST - 4, satir = 26;
		int n = Math.max(1, takim.satirlar().size());
		g.fill(x, y, x + TAKIM_G, y + 30 + n * satir, 0xC0101018);
		g.fill(x, y, x + 2, y + 30 + n * satir, 0xFF4A90FF); // kendi takımın her zaman mavi (LoL)
		int kalan = Math.max(0, takim.kalanSn() > 0 ? takim.kalanSn() : MacHud.durum.kalanSn());
		boolean yasak = yasakModu();
		g.text(this.font, I18n.get(yasak ? "sampiyonlar.secim.takim_yasaklari" : "sampiyonlar.secim.takimin"), x + 6, y + 4, yasak ? 0xFFFF8A8A : 0xFFB8C0D0, true);
		String sure = I18n.get("sampiyonlar.secim.sn", kalan);
		g.text(this.font, sure, x + TAKIM_G - 6 - this.font.width(sure), y + 4, kalan <= 10 ? 0xFFFF6A6A : 0xFFFFD86A, true);
		if (aramSecimi()) g.text(this.font, takim.aramBekleme() > 0 ? I18n.get("sampiyonlar.aram.secim.bekleme", takim.aramBekleme())
				: I18n.get(kilitledim() ? "sampiyonlar.secim.kilitledin" : "sampiyonlar.aram.secim.baslik"), x + 6, y + 16, 0xFF808890, false);
		else g.text(this.font, I18n.get(yasak ? (kilitledim() ? "sampiyonlar.secim.yasakladin" : "sampiyonlar.secim.yasakla_iki_takim") : kilitledim() ? "sampiyonlar.secim.kilitledin" : "sampiyonlar.secim.sec_kilitle"),
				x + 6, y + 16, 0xFF808890, false);
		int sy = y + 30;
		takasAlanlari.clear();
		boolean takasOlur = takim.sonlandirma() && kilitledim();
		for (SecimDurumPayload.Satir s : takim.satirlar()) {
			boolean ben = s.ad().equals(benimAdim());
			// A14: son hazırlıkta kilitli takım arkadaşının satırında "⇄" (takas iste)
			if (takasOlur && !ben && s.kilitli()) {
				int bx = x + TAKIM_G - 20, by = sy + 3;
				boolean bekliyor = s.ad().equals(takim.takasGiden());
				g.fill(bx, by, bx + 16, by + 14, 0xFF203048);
				g.outline(bx, by, 16, 14, bekliyor ? 0xFFFFD86A : 0xFF60E0FF);
				g.centeredText(this.font, "⇄", bx + 8, by + 3, bekliyor ? 0xFFFFD86A : 0xFF60E0FF);
				takasAlanlari.put(s.ad(), new int[] {bx, by, 16, 14});
			}
			if (ben) g.fill(x + 3, sy - 2, x + TAKIM_G - 2, sy + satir - 4, 0x40FFFFFF);
			if (s.sirada() && !yasak) g.outline(x + 3, sy - 2, TAKIM_G - 5, satir - 2, 0xFF6AE0FF); // A12: sırası gelen
			Champion c = s.sampiyon().isEmpty() ? null : ChampionRegistry.get(s.sampiyon());
			if (c != null) {
				g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(c.id()), x + 6, sy, 0, 0, 20, 20, 20, 20);
				if (!s.kilitli()) g.fill(x + 6, sy, x + 26, sy + 20, 0x90000000);
			} else {
				g.fill(x + 6, sy, x + 26, sy + 20, 0xFF202028);
				g.centeredText(this.font, "?", x + 16, sy + 6, 0xFF808890);
			}
			int yazi = takasAlanlari.containsKey(s.ad()) ? TAKIM_G - 56 : TAKIM_G - 36;
			g.text(this.font, kisalt(s.ad(), yazi), x + 30, sy + 1, ben ? 0xFFFFD86A : 0xFFFFFFFF, true);
			String cad = c == null ? "" : Ceviri.sampiyonAdi(c).getString();
			String alt = yasak ? (c == null ? I18n.get(s.kilitli() ? "sampiyonlar.secim.yasak_yok" : "sampiyonlar.secim.yasakliyor") : s.kilitli() ? "⛔ " + cad : I18n.get("sampiyonlar.secim.on_yasak", cad))
					: c == null ? I18n.get(s.sirada() || s.sira() == 0 ? "sampiyonlar.secim.seciyor" : "sampiyonlar.secim.bekliyor") : s.kilitli() ? "✔ " + cad : I18n.get("sampiyonlar.secim.on_secim", cad);
			int renk = yasak ? (s.kilitli() ? 0xFFFF6A6A : 0xFF9AA4B0) : s.kilitli() ? 0xFF6AE08A : 0xFF9AA4B0;
			g.text(this.font, kisalt(alt, yazi), x + 30, sy + 11, renk, false);
			sy += satir;
		}
		// Seçimde: iki takımın yasakları (küçük, soluk portreler)
		if (!yasak && !takim.yasaklilar().isEmpty()) {
			sy += 6;
			g.text(this.font, I18n.get("sampiyonlar.secim.yasaklilar"), x + 6, sy, 0xFFFF8A8A, true);
			sy += 12;
			int i = 0;
			for (String id : takim.yasaklilar()) {
				if (ChampionRegistry.get(id) == null) continue;
				int ix = x + 6 + (i % 5) * 24, iy = sy + (i / 5) * 24;
				g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(id), ix, iy, 0, 0, 20, 20, 20, 20);
				g.fill(ix, iy, ix + 20, iy + 20, 0x90400008);
				i++;
			}
		}
	}

	/**
	 * Sağ panel (A13): rakip takımın seçim sırası; şampiyon yalnız kilitlediyse ya da sırası gelmişken üzerinde durduğu
	 * (sunucu süzer: sırası gelmemiş rakibin ön seçimi pakette yok).
	 */
	private void rakipPaneli(GuiGraphicsExtractor g) {
		int x = this.width - 6 - TAKIM_G, y = UST - 4, satir = 26;
		int n = Math.max(1, takim.rakipler().size());
		g.fill(x, y, x + TAKIM_G, y + 18 + n * satir, 0xC0101018);
		g.fill(x + TAKIM_G - 2, y, x + TAKIM_G, y + 18 + n * satir, 0xFFE04A4A); // rakip her zaman kırmızı (LoL)
		g.text(this.font, I18n.get("sampiyonlar.secim.rakip_takim"), x + 6, y + 4, 0xFFFF9A9A, true);
		int sy = y + 18;
		for (SecimDurumPayload.Satir s : takim.rakipler()) {
			if (s.sirada() && !yasakModu()) g.outline(x + 2, sy - 2, TAKIM_G - 5, satir - 2, 0xFFFF8A6A);
			Champion c = s.sampiyon().isEmpty() ? null : ChampionRegistry.get(s.sampiyon());
			if (c != null) {
				g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(c.id()), x + 6, sy, 0, 0, 20, 20, 20, 20);
				if (!s.kilitli()) g.fill(x + 6, sy, x + 26, sy + 20, 0x90000000);
			} else {
				g.fill(x + 6, sy, x + 26, sy + 20, 0xFF202028);
				g.centeredText(this.font, "?", x + 16, sy + 6, 0xFF808890);
			}
			g.text(this.font, kisalt(s.ad(), TAKIM_G - 36), x + 30, sy + 1, 0xFFFFFFFF, true);
			String cad = c == null ? "" : Ceviri.sampiyonAdi(c).getString();
			String alt = yasakModu() ? "" : s.kilitli() ? "✔ " + cad : s.sirada() ? (c == null ? I18n.get("sampiyonlar.secim.seciyor") : I18n.get("sampiyonlar.secim.on_secim", cad))
					: I18n.get("sampiyonlar.secim.bekliyor");
			g.text(this.font, kisalt(alt, TAKIM_G - 36), x + 30, sy + 11, s.kilitli() ? 0xFFFF8A6A : 0xFF9AA4B0, false);
			sy += satir;
		}
	}

	/** Maç seçiminin başlığı (A12): sıra bende / kimde / son hazırlık. */
	private Component siraBasligi() {
		if (takim.sonlandirma()) return Component.translatable("sampiyonlar.secim.sonlandirma_baslik");
		if (siradayim()) return Component.translatable("sampiyonlar.secim.sira_sende");
		List<String> adlar = new ArrayList<>();
		for (SecimDurumPayload.Satir s : takim.satirlar()) if (s.sirada()) adlar.add(s.ad());
		for (SecimDurumPayload.Satir s : takim.rakipler()) if (s.sirada()) adlar.add(s.ad());
		return adlar.isEmpty() ? this.title : Component.translatable("sampiyonlar.secim.sira_kimde", String.join(", ", adlar));
	}

	private String kisalt(String s, int g) {
		if (this.font.width(s) <= g) return s;
		while (s.length() > 1 && this.font.width(s + "…") > g) s = s.substring(0, s.length() - 1);
		return s + "…";
	}

	private List<FormattedCharSequence> yetenekIpucu(Champion c, int s) {
		String tus = c.temelBekleme(s) == 0 ? I18n.get("sampiyonlar.secim.pasif")
				: SampiyonlarClient.TUSLAR[s].getTranslatedKeyMessage().getString();
		return metin(Ceviri.yetenekAdi(c, s).getString() + "  [" + tus + "]", Ceviri.yetenekAciklamasi(c, s).getString());
	}

	private List<FormattedCharSequence> metin(String baslik, String aciklama) {
		List<FormattedCharSequence> satirlar = new ArrayList<>();
		satirlar.add(Component.literal(baslik).withColor(0xFFD86A).getVisualOrderText());
		satirlar.addAll(this.font.split(Component.literal(aciklama).withColor(0xC8C8C8), 180));
		return satirlar;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean ciftTik) {
		// Kilitle: sol tıkı doğrudan yakala (dükkândaki "Satın al" gibi)
		Button k = kilitleDugmesi;
		if (k != null && e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && k.active && e.x() >= k.getX() && e.x() < k.getX() + k.getWidth()
				&& e.y() >= k.getY() && e.y() < k.getY() + k.getHeight()) {
			k.playDownSound(minecraft.getSoundManager());
			kilitle();
			return true;
		}
		if (super.mouseClicked(e, ciftTik)) return true;
		// A14: takım satırındaki "⇄" → takas isteği
		for (var en : takasAlanlari.entrySet()) {
			int[] r = en.getValue();
			if (e.x() >= r[0] && e.x() < r[0] + r[2] && e.y() >= r[1] && e.y() < r[1] + r[3]) {
				minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
				ClientPlayNetworking.send(new com.kuzencraft.sampiyonlar.network.SecimTakasPayload(com.kuzencraft.sampiyonlar.network.SecimTakasPayload.ISTE, en.getKey()));
				return true;
			}
		}
		if (e.y() >= UST - 4 && e.y() < this.height - alt) {
			for (int i = 0; i < sampiyonlar.size(); i++) {
				int x = kartX(i), y = kartY(i);
				if (e.x() >= x && e.x() < x + KART_G && e.y() >= y && e.y() < y + KART_Y) {
					adaySec(sampiyonlar.get(i).id());
					return true;
				}
			}
		}
		return false;
	}

	/** Karta tıklama: sadece ön seçim (maçta sunucuya bildirilir, takım arkadaşları görür). Kilitledikten sonra değişmez. */
	private void adaySec(String id) {
		if (aramSecimi()) { // ARAM: tıklamak alır / değiştirir (sunucu kart, kulübe ve bekleme kuralını denetler)
			int kd = kulubeDurumu(id);
			if (id.equals(SampiyonlarClient.durum.sampiyon()) || kd == SecimDurumPayload.Kart.KILITLI || kd == SecimDurumPayload.Kart.BEKLIYOR) return;
			aday = id;
			ClientPlayNetworking.send(new SecimPayload(id, true));
			return;
		}
		if (kilitledim() || alinanlar().contains(id)) return;
		aday = id;
		if (macSecimi()) ClientPlayNetworking.send(new SecimPayload(id, false));
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		kaydirma = Math.max(0, Math.min(maksKaydirma(), kaydirma - sy * 20));
		return true;
	}

	/** Testler için: ekrandaki kartların kimlikleri (gösterim sırasıyla). */
	public static List<String> gosterilenler(net.minecraft.client.Minecraft mc) {
		List<String> l = new ArrayList<>();
		if (mc.gui.screen() instanceof SecimEkrani e) for (Champion c : e.sampiyonlar) l.add(c.id());
		return l;
	}

	/** Testler için: rol filtresi düğmesinin ortası (pencere pikseli; "" = Hepsi) ve seçili filtre mi (1/0); yoksa {-1, -1, 0}. */
	public static int[] rolDugmesi(net.minecraft.client.Minecraft mc, String rol) {
		if (!(mc.gui.screen() instanceof SecimEkrani e) || !e.rolDugmeleri.containsKey(rol)) return new int[] {-1, -1, 0};
		Button b = e.rolDugmeleri.get(rol);
		double o = mc.getWindow().getGuiScale();
		return new int[] {(int) ((b.getX() + b.getWidth() / 2.0) * o), (int) ((b.getY() + b.getHeight() / 2.0) * o), rol.equals(e.rolFiltresi) ? 1 : 0};
	}

	/** Testler için: "Yasak yok" düğmesinin ortası (pencere pikseli) ve etkin mi (1/0); yasak modunda değilse {-1, -1, 0}. */
	public static int[] yasakYokDugmesi(net.minecraft.client.Minecraft mc) {
		if (!(mc.gui.screen() instanceof SecimEkrani e) || !yasakModu() || e.birakDugmesi == null) return new int[] {-1, -1, 0};
		double o = mc.getWindow().getGuiScale();
		Button b = e.birakDugmesi;
		return new int[] {(int) ((b.getX() + b.getWidth() / 2.0) * o), (int) ((b.getY() + b.getHeight() / 2.0) * o), b.active ? 1 : 0};
	}

	/** Testler için: takım satırındaki "⇄" (takas iste) alanının ortası (pencere pikseli); yoksa {-1, -1}. */
	public static int[] takasDugmesi(net.minecraft.client.Minecraft mc, String ad) {
		if (!(mc.gui.screen() instanceof SecimEkrani e) || !e.takasAlanlari.containsKey(ad)) return new int[] {-1, -1};
		double o = mc.getWindow().getGuiScale();
		int[] r = e.takasAlanlari.get(ad);
		return new int[] {(int) ((r[0] + r[2] / 2.0) * o), (int) ((r[1] + r[3] / 2.0) * o)};
	}

	/** Testler için: takas bandındaki Kabul ({@code kabul}) / Ret düğmesinin ortası (pencere pikseli); görünmüyorsa {-1, -1}. */
	public static int[] takasCevapDugmesi(net.minecraft.client.Minecraft mc, boolean kabul) {
		if (!(mc.gui.screen() instanceof SecimEkrani e) || e.takasKabul == null || !e.takasKabul.visible) return new int[] {-1, -1};
		double o = mc.getWindow().getGuiScale();
		Button b = kabul ? e.takasKabul : e.takasRet;
		return new int[] {(int) ((b.getX() + b.getWidth() / 2.0) * o), (int) ((b.getY() + b.getHeight() / 2.0) * o)};
	}

	/** Testler için: arama kutusunun ortası (pencere pikseli) ve odakta mı (1/0). */
	public static int[] aramaKutusu(net.minecraft.client.Minecraft mc) {
		if (!(mc.gui.screen() instanceof SecimEkrani e) || e.arama == null) return new int[] {-1, -1, 0};
		double o = mc.getWindow().getGuiScale();
		return new int[] {(int) ((e.arama.getX() + e.arama.getWidth() / 2) * o), (int) ((e.arama.getY() + e.arama.getHeight() / 2) * o), e.arama.isFocused() ? 1 : 0};
	}

	/** Testler için: ekrandaki aday (karta tıklanan) şampiyon. */
	public static String aday(net.minecraft.client.Minecraft mc) {
		return mc.gui.screen() instanceof SecimEkrani e ? e.aday : "";
	}

	/** Testler için: şampiyon kartının ortası (pencere pikseli); yoksa {-1, -1}. */
	public static int[] kartKonumu(net.minecraft.client.Minecraft mc, String id) {
		if (!(mc.gui.screen() instanceof SecimEkrani e)) return new int[] {-1, -1};
		double o = mc.getWindow().getGuiScale();
		for (int i = 0; i < e.sampiyonlar.size(); i++) {
			if (e.sampiyonlar.get(i).id().equals(id)) {
				// Kart görünür alanda değilse oraya kaydır (küçük pencerede alt satırlar ekran dışında kalır)
				int satirY = UST + (i / e.sutun()) * (KART_Y + BOSLUK);
				if (e.kartY(i) < UST || e.kartY(i) + KART_Y > e.height - e.alt) {
					e.kaydirma = Math.max(0, Math.min(e.maksKaydirma(), satirY - UST));
				}
				return new int[] {(int) ((e.kartX(i) + KART_G / 2) * o), (int) ((e.kartY(i) + 40) * o)};
			}
		}
		return new int[] {-1, -1};
	}

	/** Testler için: "Kilitle" düğmesinin ortası (pencere pikseli) ve etkin mi (1/0). */
	public static int[] kilitleDugmesi(net.minecraft.client.Minecraft mc) {
		if (!(mc.gui.screen() instanceof SecimEkrani e) || e.kilitleDugmesi == null) return new int[] {-1, -1, 0};
		double o = mc.getWindow().getGuiScale();
		Button b = e.kilitleDugmesi;
		return new int[] {(int) ((b.getX() + b.getWidth() / 2) * o), (int) ((b.getY() + b.getHeight() / 2) * o), b.active ? 1 : 0};
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/**
	 * Testler için: alt düğme şeridinin yerleşim sorunları (düğmeler pencere dışına taşmasın, birbirine değmesin,
	 * yazıları düğmesine sığsın; sayfa seçici dışında). Boş liste = sorun yok.
	 */
	public static List<String> altSorunlari(net.minecraft.client.Minecraft mc) {
		List<String> l = new ArrayList<>();
		if (!(mc.gui.screen() instanceof SecimEkrani e)) {
			l.add("secim ekrani acik degil");
			return l;
		}
		List<Button> satir = new ArrayList<>();
		for (var c : e.children()) if (c instanceof Button b && b.getY() >= e.height - e.alt + 2) satir.add(b);
		for (int i = 0; i < satir.size(); i++) {
			Button b = satir.get(i);
			if (b.getX() < 0 || b.getX() + b.getWidth() > e.width || b.getY() + b.getHeight() > e.height) l.add("alt dugme " + i + " pencereden tasiyor");
			for (int j = 0; j < i; j++) {
				Button o = satir.get(j);
				if (b.getX() < o.getX() + o.getWidth() && o.getX() < b.getX() + b.getWidth() && b.getY() < o.getY() + o.getHeight() && o.getY() < b.getY() + b.getHeight())
					l.add("alt dugme " + j + " dugme " + i + "'e degiyor");
			}
			if (!(b instanceof RunSayfaListesi.SeciciDugme) && e.font.width(b.getMessage().getString()) + 8 > b.getWidth())
				l.add("alt dugme yazisi siğmiyor: " + b.getMessage().getString() + " (" + b.getWidth() + ")");
		}
		if (satir.size() != 6) l.add("alt dugme sayisi " + satir.size() + " (6 beklenir)");
		return l;
	}
}
