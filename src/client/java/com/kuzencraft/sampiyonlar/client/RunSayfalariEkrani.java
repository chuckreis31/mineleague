package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.stat.RunSayfalari;
import com.kuzencraft.sampiyonlar.stat.Runler;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Rün sayfaları koleksiyonu (LoL istemcisindeki "rün sayfaları" düzeni; görseller kendi ikonlarımız ve ağaç rengi). Üstte
 * ada göre arama, ana ağaca göre süzgeç ikonları, "hazır sayfaları gizle", "n / sınır" sayacı ve "Yeni". Altında kartlar:
 * "Yeni oluştur", oyuncunun sayfaları, hazır sayfalar (önerilen en başta, ★). Kartta ad, ana rün ikonu, ana ve ikincil
 * ağaç ikonu; üzerine gelince ağaç adları ve seçili rünler. Bir karta tıklayınca seçilir, alttaki düğmeler ona uygulanır:
 * Etkin yap, Düzenle (çift tık da), Yeniden adlandır, Kopyala (hazır sayfa düzenlenemez, kopyalanır), Sil (onaylı).
 * Maç sırasında açılabilir (görüntüleme); etkin sayfayı değiştiren düğmeler soluk (sunucu da reddeder).
 */
public class RunSayfalariEkrani extends OlcekliEkran {
	static final int ALTIN = 0xFFFFD86A, GRI = 0xFF9A9AA6, BEYAZ = 0xFFF0ECE0, YESIL = 0xFF6AE08A, HATA = 0xFFFF6A6A,
			ZEMIN = 0xE0141018, KENAR = 0xFF4A4A56, USTUNDE = 0xF0242030;
	private static final int KG = 84, KY = 68, ARA = 6, UST = 44, BASLIK_SATIRI = 14;
	private static final Locale TR = Locale.forLanguageTag("tr");

	/** Kişisel kolaylık: oturum boyunca hatırlanır. */
	private static boolean hazirlariGizle;
	private static final Set<String> AGAC_SUZGECI = new HashSet<>();
	private static String aramaMetni = "";

	private final Screen onceki;
	private final String sampiyon;
	/** Seçili kart: hedef, {@link #YENI} ya da null. */
	private String secili;
	private float kaydirma;
	private EditBox arama;
	private Button etkinDugme, duzenleDugme, adDugme, kopyaDugme, silDugme;
	/** Açık pencere: 0 yok, 1 yeniden adlandır, 2 silme onayı. */
	private int pencere;
	private EditBox adKutusu;
	private Button pencereTamam, pencereVazgec;
	private String pencereHedef = "";
	private String mesaj = "";
	private int mesajRenk = YESIL;
	private int beklenenSonuc = -1;
	static final String YENI = "+";
	/** Testler için: "Yeni oluştur" kartının hedefi. */
	public static final String YENI_KART = YENI;

	public RunSayfalariEkrani(Screen onceki, String sampiyon) {
		super(Component.translatable("sampiyonlar.run_sayfa.baslik"), 400, 230);
		this.onceki = onceki;
		this.sampiyon = sampiyon == null ? "" : sampiyon;
	}

	// --- Öğeler ve yerleşim -----------------------------------------------------------------------------------

	/** Bir kart ya da başlık: tur 0 yeni, 1 oyuncu, 2 hazır, 3 başlık. */
	private record Oge(int tur, String hedef, String ad, String dize, int x, int y) {}

	private int sutun() {
		return Math.max(1, (sg - 16 + ARA) / (KG + ARA));
	}

	private int solKenar() {
		int s = sutun();
		return (sg - (s * KG + (s - 1) * ARA)) / 2;
	}

	private int altY() {
		return sy - 40;
	}

	private boolean gorunur(String ad, String dize) {
		String q = aramaMetni.strip().toLowerCase(TR);
		if (!q.isEmpty() && !ad.toLowerCase(TR).contains(q)) return false;
		if (AGAC_SUZGECI.isEmpty()) return true;
		return AGAC_SUZGECI.contains(RunSayfaIstemci.agaclar(dize)[0]);
	}

	private List<Oge> ogeler() {
		List<Oge> l = new ArrayList<>();
		int s = sutun(), x0 = solKenar(), y = UST - (int) kaydirma;
		List<String[]> kartlar = new ArrayList<>(); // tur, hedef, ad, dize
		kartlar.add(new String[] {"0", YENI, I18n.get("sampiyonlar.run_sayfa.yeni_olustur"), null});
		for (RunSayfalari.Kayit k : RunSayfaIstemci.koleksiyon().sayfalar()) {
			String ad = RunSayfaIstemci.ad(k);
			if (gorunur(ad, k.dize())) kartlar.add(new String[] {"1", k.hedef(), ad, k.dize()});
		}
		int i = 0;
		for (String[] k : kartlar) {
			l.add(new Oge(Integer.parseInt(k[0]), k[1], k[2], k[3], x0 + (i % s) * (KG + ARA), y + (i / s) * (KY + ARA)));
			i++;
		}
		y += ((i + s - 1) / s) * (KY + ARA);
		if (!hazirlariGizle) {
			List<String[]> hazir = new ArrayList<>();
			for (String h : RunSayfaIstemci.hazirSirali(sampiyon)) {
				String ad = RunSayfaIstemci.hazirAdi(h), d = Runler.hazir(h);
				if (gorunur(ad, d)) hazir.add(new String[] {"2", "h:" + h, ad, d});
			}
			if (!hazir.isEmpty()) {
				l.add(new Oge(3, "", I18n.get("sampiyonlar.run_sayfa.hazirlar"), null, x0, y));
				y += BASLIK_SATIRI;
				i = 0;
				for (String[] k : hazir) {
					l.add(new Oge(2, k[1], k[2], k[3], x0 + (i % s) * (KG + ARA), y + (i / s) * (KY + ARA)));
					i++;
				}
				y += ((i + s - 1) / s) * (KY + ARA);
			}
		}
		return l;
	}

	private int icerikYuksekligi() {
		int en = UST;
		for (Oge o : ogeler()) en = Math.max(en, o.y + (o.tur == 3 ? BASLIK_SATIRI : KY) + (int) kaydirma);
		return en - UST;
	}

	private float maksKaydirma() {
		return Math.max(0, icerikYuksekligi() - (altY() - UST - 4));
	}

	// --- Widget'lar ---------------------------------------------------------------------------------------------

	@Override
	protected void kur() {
		arama = new EditBox(this.font, 8, 22, 96, 16, Component.translatable("sampiyonlar.run_sayfa.ara"));
		arama.setMaxLength(32);
		arama.setHint(Component.translatable("sampiyonlar.run_sayfa.ara").withColor(0x808890));
		arama.setValue(aramaMetni);
		arama.setResponder(m -> {
			aramaMetni = m;
			kaydirma = 0;
		});
		addRenderableWidget(arama);
		Button yeni = Button.builder(Component.translatable("sampiyonlar.run_sayfa.yeni"), b -> yeniSayfa()).bounds(sg - 8 - 56, 21, 56, 18).build();
		addRenderableWidget(yeni);
		int n = 6, a = 4, g = Math.min(72, (sg - 16 - (n - 1) * a) / n), x = (sg - (n * g + (n - 1) * a)) / 2, y = sy - 25;
		etkinDugme = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.etkin_yap"), b -> etkinYap()).bounds(x, y, g, 20).build());
		duzenleDugme = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.duzenle"), b -> duzenle()).bounds(x + (g + a), y, g, 20).build());
		adDugme = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.adlandir"), b -> pencereAc(1)).bounds(x + 2 * (g + a), y, g, 20).build());
		kopyaDugme = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.kopyala"), b -> kopyala()).bounds(x + 3 * (g + a), y, g, 20).build());
		silDugme = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.sil"), b -> pencereAc(2)).bounds(x + 4 * (g + a), y, g, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.ekran.kapat"), b -> onClose()).bounds(x + 5 * (g + a), y, g, 20).build());
		// Pencere (yeniden adlandır / silme onayı): çizimi elle, en üstte
		int pg = 220, px = (sg - pg) / 2, py = sy / 2 - 30;
		adKutusu = new EditBox(this.font, px + 10, py + 22, pg - 20, 16, Component.translatable("sampiyonlar.run_sayfa.ad"));
		adKutusu.setMaxLength(RunSayfalari.adSiniri());
		addWidget(adKutusu);
		pencereTamam = addWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.tamam"), b -> pencereTamam()).bounds(px + pg / 2 - 84, py + 44, 80, 20).build());
		pencereVazgec = addWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.vazgec"), b -> pencereKapat()).bounds(px + pg / 2 + 4, py + 44, 80, 20).build());
		pencereGuncelle();
		setInitialFocus(arama);
	}

	private void dugmeleriGuncelle() {
		boolean pencereYok = pencere == 0;
		boolean oyuncu = secili != null && secili.startsWith("s:"), hazir = secili != null && secili.startsWith("h:");
		String d = secili == null || secili.equals(YENI) ? null : RunSayfaIstemci.hedefDizesi(secili, sampiyon);
		boolean gecerli = Runler.coz(d) != null;
		boolean kilitli = RunSayfaIstemci.etkinKilitli();
		boolean etkinMi = secili != null && secili.equals(RunSayfaIstemci.etkin());
		boolean dolu = RunSayfaIstemci.koleksiyon().sayfalar().size() >= RunSayfalari.sinir();
		etkinDugme.active = pencereYok && (oyuncu || hazir) && gecerli && !etkinMi && !kilitli;
		duzenleDugme.active = pencereYok && (oyuncu || YENI.equals(secili) && !dolu);
		adDugme.active = pencereYok && oyuncu;
		kopyaDugme.active = pencereYok && (oyuncu || hazir) && gecerli && !dolu;
		silDugme.active = pencereYok && oyuncu && !(etkinMi && kilitli);
		arama.active = pencereYok;
	}

	private void pencereGuncelle() {
		adKutusu.visible = pencere == 1;
		pencereTamam.visible = pencereVazgec.visible = pencere != 0;
		pencereTamam.setMessage(Component.translatable(pencere == 2 ? "sampiyonlar.run_sayfa.sil" : "sampiyonlar.run_sayfa.tamam"));
	}

	// --- İşlemler -----------------------------------------------------------------------------------------------

	private void yeniSayfa() {
		if (RunSayfaIstemci.koleksiyon().sayfalar().size() >= RunSayfalari.sinir()) {
			mesajYaz(I18n.get("sampiyonlar.run_sayfa.dolu", RunSayfalari.sinir()), HATA);
			return;
		}
		minecraft.gui.setScreen(new RunSecimEkrani(this, sampiyon, "", RunSayfaIstemci.yeniAd(), RunSayfaIstemci.hedefDizesi("", sampiyon)));
	}

	private void etkinYap() {
		if (secili == null || secili.equals(YENI)) return;
		gonder(RunSayfalari.SEC, secili, "", "");
	}

	private void duzenle() {
		if (YENI.equals(secili)) {
			yeniSayfa();
			return;
		}
		RunSayfalari.Kayit k = secili == null ? null : RunSayfaIstemci.koleksiyon().bul(secili);
		if (k == null) return;
		minecraft.gui.setScreen(new RunSecimEkrani(this, sampiyon, k.hedef(), RunSayfaIstemci.ad(k), k.dize()));
	}

	private void kopyala() {
		if (secili == null || secili.equals(YENI)) return;
		gonder(RunSayfalari.KOPYALA, secili, RunSayfaIstemci.kopyaAdi(RunSayfaIstemci.hedefAdi(secili, sampiyon)), "");
	}

	private void pencereAc(int tur) {
		if (secili == null || !secili.startsWith("s:")) return;
		pencere = tur;
		pencereHedef = secili;
		if (tur == 1) {
			adKutusu.setValue(RunSayfaIstemci.hedefAdi(secili, sampiyon));
			setFocused(adKutusu);
			adKutusu.moveCursorToEnd(false);
		} else {
			setFocused(null);
		}
		pencereGuncelle();
	}

	private void pencereKapat() {
		pencere = 0;
		pencereGuncelle();
		setFocused(arama);
	}

	private void pencereTamam() {
		if (pencere == 1) {
			String h = RunSayfalari.adHatasi(adKutusu.getValue());
			if (h != null) {
				mesajYaz(Ceviri.coz(h).getString(), HATA);
				return;
			}
			gonder(RunSayfalari.ADLANDIR, pencereHedef, adKutusu.getValue(), "");
		} else if (pencere == 2) {
			gonder(RunSayfalari.SIL, pencereHedef, "", "");
		}
		pencereKapat();
	}

	private void gonder(String islem, String hedef, String ad, String dize) {
		if (RunSayfaIstemci.gonder(islem, hedef, ad, dize)) {
			beklenenSonuc = RunSayfaIstemci.sonucSayaci + 1;
			mesaj = "";
		} else {
			mesajYaz(I18n.get("sampiyonlar.secim_mesaj.istemci_yok"), HATA);
		}
	}

	private void mesajYaz(String m, int renk) {
		mesaj = m;
		mesajRenk = renk;
	}

	@Override
	public void tick() {
		if (beklenenSonuc > 0 && RunSayfaIstemci.sonucSayaci >= beklenenSonuc) {
			beklenenSonuc = -1;
			if (RunSayfaIstemci.sonHata.isEmpty()) mesajYaz(I18n.get("sampiyonlar.run_sayfa.tamam." + RunSayfaIstemci.sonIslem), YESIL);
			else mesajYaz(Ceviri.coz(RunSayfaIstemci.sonHata).getString(), HATA);
		}
		// Silinen sayfa seçili kalmasın
		if (secili != null && secili.startsWith("s:") && RunSayfaIstemci.koleksiyon().bul(secili) == null) secili = null;
		kaydirma = Math.max(0, Math.min(kaydirma, maksKaydirma()));
	}

	@Override
	public void onClose() {
		if (pencere != 0) {
			pencereKapat();
			return;
		}
		minecraft.gui.setScreen(onceki);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (pencere == 1 && (e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_NUMPADENTER)) {
			pencereTamam();
			return true;
		}
		return super.keyPressed(e);
	}

	// --- Çizim --------------------------------------------------------------------------------------------------

	private int suzgecX(int i) {
		return 8 + 96 + 6 + i * 16;
	}

	private int[] gizleKutusu() {
		int x = suzgecX(Runler.agaclar().size()) + 6;
		return new int[] {x, 25, 12 + this.font.width(I18n.get("sampiyonlar.run_sayfa.hazirlari_gizle")), 10};
	}

	@Override
	protected void ciz(GuiGraphicsExtractor g, int mx, int my, float a) {
		dugmeleriGuncelle();
		List<FormattedCharSequence> ipucu = null;
		g.centeredText(this.font, this.title, sg / 2, 7, ALTIN);
		// Ağaç süzgeci
		List<String> agaclar = Runler.agaclar();
		for (int i = 0; i < agaclar.size(); i++) {
			String t = agaclar.get(i);
			int x = suzgecX(i), y = 23;
			boolean secik = AGAC_SUZGECI.contains(t), u = pencere == 0 && mx >= x && mx < x + 14 && my >= y && my < y + 14;
			g.blit(RenderPipelines.GUI_TEXTURED, Dokular.runAgaci(t), x, y, 0, 0, 14, 14, 14, 14);
			if (!secik && !AGAC_SUZGECI.isEmpty()) g.fill(x, y, x + 14, y + 14, 0x90101018);
			if (secik) g.outline(x - 1, y - 1, 16, 16, 0xFF000000 | Runler.agacRengi(t));
			else if (u) g.outline(x - 1, y - 1, 16, 16, 0xFFFFFFFF);
			if (u) ipucu = List.of(Ceviri.runAgaciAdi(t).getVisualOrderText(),
					Component.translatable("sampiyonlar.run_sayfa.suzgec_ipucu").withColor(0xA0A0A8).getVisualOrderText());
		}
		// Hazırları gizle
		int[] gk = gizleKutusu();
		boolean gu = pencere == 0 && icinde(mx, my, gk);
		g.fill(gk[0], gk[1], gk[0] + 10, gk[1] + 10, 0xFF101018);
		g.outline(gk[0], gk[1], 10, 10, gu ? 0xFFFFFFFF : 0xFF8A8A96);
		if (hazirlariGizle) g.fill(gk[0] + 2, gk[1] + 2, gk[0] + 8, gk[1] + 8, ALTIN);
		g.text(this.font, I18n.get("sampiyonlar.run_sayfa.hazirlari_gizle"), gk[0] + 13, gk[1] + 1, gu ? BEYAZ : 0xFFC8C8D0, true);
		// Sayaç
		int adet = RunSayfaIstemci.koleksiyon().sayfalar().size(), sinir = RunSayfalari.sinir();
		String sayac = String.format("%02d / %02d", adet, sinir);
		int sx = sg - 8 - 56 - 6 - this.font.width(sayac);
		g.text(this.font, sayac, sx, 26, adet >= sinir ? HATA : 0xFFC8C8D0, true);
		if (mx >= sx && mx < sx + this.font.width(sayac) && my >= 23 && my < 36 && pencere == 0) {
			ipucu = List.of(Component.translatable("sampiyonlar.run_sayfa.sayac_ipucu", sinir).getVisualOrderText());
		}

		// Kartlar
		String etkin = RunSayfaIstemci.etkin();
		g.enableScissor(0, UST - 2, sg, altY());
		for (Oge o : ogeler()) {
			if (o.y + KY < UST - 2 || o.y > altY()) continue;
			if (o.tur == 3) {
				g.text(this.font, o.ad, o.x, o.y + 3, 0xFFC8C8D0, true);
				int cx = o.x + this.font.width(o.ad) + 4;
				g.fill(cx, o.y + 7, sg - solKenar(), o.y + 8, KENAR);
				continue;
			}
			boolean u = pencere == 0 && my >= UST - 2 && my < altY() && mx >= o.x && mx < o.x + KG && my >= o.y && my < o.y + KY;
			kart(g, o, u, etkin);
			if (u) ipucu = kartIpucu(o, etkin);
		}
		g.disableScissor();
		// Kaydırma çubuğu
		float mk = maksKaydirma();
		if (mk > 0) {
			int h = altY() - UST, cy = UST + (int) ((h - 20) * (kaydirma / mk));
			g.fill(sg - 5, UST, sg - 3, altY(), 0x40FFFFFF);
			g.fill(sg - 5, cy, sg - 3, cy + 20, 0xC0FFFFFF);
		}
		if (!mesaj.isEmpty()) g.centeredText(this.font, kirp(mesaj, sg - 16), sg / 2, sy - 37, mesajRenk);
		else if (RunSayfaIstemci.etkinKilitli()) g.centeredText(this.font, kirp(I18n.get("sampiyonlar.run_sayfa.macta"), sg - 16), sg / 2, sy - 37, GRI);

		widgetlar(g, pencere == 0 ? mx : -1, pencere == 0 ? my : -1, a);

		if (pencere != 0) {
			g.nextStratum();
			g.fill(0, 0, sg, sy, 0xA0000000);
			int pg = 220, px = (sg - pg) / 2, py = sy / 2 - 30;
			g.fill(px, py, px + pg, py + 72, 0xF0141018);
			g.outline(px, py, pg, 72, pencere == 2 ? HATA : ALTIN);
			String ad = RunSayfaIstemci.hedefAdi(pencereHedef, sampiyon);
			String baslik = pencere == 1 ? I18n.get("sampiyonlar.run_sayfa.adlandir_baslik") : I18n.get("sampiyonlar.run_sayfa.sil_onay", ad);
			g.centeredText(this.font, kirp(baslik, pg - 12), sg / 2, py + 8, BEYAZ);
			if (pencere == 2) g.centeredText(this.font, kirp(I18n.get("sampiyonlar.run_sayfa.geri_alinamaz"), pg - 12), sg / 2, py + 24, GRI);
			else {
				int uz = adKutusu.getValue().strip().codePointCount(0, adKutusu.getValue().strip().length());
				String sayi = uz + "/" + RunSayfalari.adSiniri();
				g.text(this.font, sayi, px + pg - 10 - this.font.width(sayi), py + 12, uz > RunSayfalari.adSiniri() ? HATA : GRI, false);
				adKutusu.extractRenderState(g, mx, my, a);
			}
			pencereTamam.extractRenderState(g, mx, my, a);
			pencereVazgec.extractRenderState(g, mx, my, a);
			ipucu = null;
		}
		if (ipucu != null) g.setTooltipForNextFrame(ipucu, gercekX, gercekY);
	}

	private static boolean icinde(int mx, int my, int[] k) {
		return mx >= k[0] && mx < k[0] + k[2] && my >= k[1] && my < k[1] + k[3];
	}

	private static int karart(int renk, float f) {
		int r = (int) (((renk >> 16) & 0xFF) * f), gr = (int) (((renk >> 8) & 0xFF) * f), b = (int) ((renk & 0xFF) * f);
		return 0xFF000000 | (r << 16) | (gr << 8) | b;
	}

	private void kart(GuiGraphicsExtractor g, Oge o, boolean ustunde, String etkin) {
		int x = o.x, y = o.y;
		boolean sec = o.hedef.equals(secili);
		if (o.tur == 0) {
			boolean dolu = RunSayfaIstemci.koleksiyon().sayfalar().size() >= RunSayfalari.sinir();
			g.fill(x, y, x + KG, y + KY, ustunde ? USTUNDE : 0xB0141018);
			int r = sec ? ALTIN : ustunde ? 0xFFFFFFFF : 0xFF6A6A76;
			for (int i = 0; i < KG; i += 6) {
				g.fill(x + i, y, x + Math.min(KG, i + 3), y + 1, r);
				g.fill(x + i, y + KY - 1, x + Math.min(KG, i + 3), y + KY, r);
			}
			for (int i = 0; i < KY; i += 6) {
				g.fill(x, y + i, x + 1, y + Math.min(KY, i + 3), r);
				g.fill(x + KG - 1, y + i, x + KG, y + Math.min(KY, i + 3), r);
			}
			int renk = dolu ? 0xFF6A6A76 : ALTIN;
			g.pose().pushMatrix();
			g.pose().translate(x + KG / 2f, y + 22);
			g.pose().scale(2.5f, 2.5f);
			g.centeredText(this.font, "+", 0, -4, renk);
			g.pose().popMatrix();
			g.centeredText(this.font, kirp(o.ad, KG - 6), x + KG / 2, y + KY - 16, dolu ? 0xFF8A8A96 : BEYAZ);
			return;
		}
		String[] ag = RunSayfaIstemci.agaclar(o.dize);
		boolean gecerli = Runler.coz(o.dize) != null;
		int renk = ag[0].isEmpty() ? 0x606070 : Runler.agacRengi(ag[0]);
		g.fill(x, y, x + KG, y + KY, ZEMIN);
		g.fillGradient(x + 1, y + 1, x + KG - 1, y + 38, karart(renk, 0.55f), 0xFF141018);
		// Ana rün
		String ana = o.dize == null ? "" : o.dize.split(",")[0];
		if (Runler.run(ana) != null) g.blit(RenderPipelines.GUI_TEXTURED, Dokular.run(ana), x + KG / 2 - 13, y + 7, 0, 0, 26, 26, 26, 26);
		// Rozetler
		boolean etkinMi = o.hedef.equals(etkin) || o.tur == 2 && etkin.isEmpty() && RunSayfaIstemci.oneriMi(o.hedef.substring(2), sampiyon);
		if (etkinMi) rozet(g, x + 2, y + 2, I18n.get(etkin.isEmpty() ? "sampiyonlar.run_sayfa.etkin_oto" : "sampiyonlar.run_sayfa.etkin"), 0xFF1E5A2E, YESIL);
		if (o.tur == 2 && RunSayfaIstemci.oneriMi(o.hedef.substring(2), sampiyon)) {
			g.text(this.font, "★", x + KG - 10, y + 3, ALTIN, true);
		}
		if (!gecerli) g.text(this.font, "!", x + KG - 8, y + 3, HATA, true);
		// Ad
		g.text(this.font, kirp(o.ad, KG - 6), x + 3, y + 40, !gecerli ? HATA : o.tur == 2 ? 0xFFD0D0D8 : BEYAZ, true);
		// Ağaçlar
		if (!ag[0].isEmpty()) g.blit(RenderPipelines.GUI_TEXTURED, Dokular.runAgaci(ag[0]), x + 3, y + 52, 0, 0, 12, 12, 12, 12);
		if (!ag[1].isEmpty()) g.blit(RenderPipelines.GUI_TEXTURED, Dokular.runAgaci(ag[1]), x + 17, y + 54, 0, 0, 10, 10, 10, 10);
		if (o.tur == 2) {
			String h = I18n.get("sampiyonlar.run_sayfa.hazir_etiket");
			g.text(this.font, h, x + KG - 3 - this.font.width(h), y + 55, 0xFF8A8A96, false);
		}
		int kenar = sec ? ALTIN : etkinMi ? YESIL : ustunde ? 0xFFFFFFFF : KENAR;
		g.outline(x, y, KG, KY, kenar);
		if (sec) g.outline(x + 1, y + 1, KG - 2, KY - 2, ALTIN);
	}

	private void rozet(GuiGraphicsExtractor g, int x, int y, String metin, int zemin, int renk) {
		int w = this.font.width(metin) + 4;
		g.fill(x, y, x + w, y + 10, zemin);
		g.text(this.font, metin, x + 2, y + 1, renk, false);
	}

	private List<FormattedCharSequence> kartIpucu(Oge o, String etkin) {
		List<FormattedCharSequence> l = new ArrayList<>();
		if (o.tur == 0) {
			l.add(Component.literal(o.ad).withColor(0xFFD86A).getVisualOrderText());
			boolean dolu = RunSayfaIstemci.koleksiyon().sayfalar().size() >= RunSayfalari.sinir();
			l.add(Component.translatable(dolu ? "sampiyonlar.run_sayfa.dolu" : "sampiyonlar.run_sayfa.yeni_ipucu", RunSayfalari.sinir())
					.withColor(dolu ? 0xFF8080 : 0xC8C8C8).getVisualOrderText());
			return l;
		}
		l.add(Component.literal(o.ad).withColor(0xFFD86A).getVisualOrderText());
		if (o.tur == 2 && RunSayfaIstemci.oneriMi(o.hedef.substring(2), sampiyon)) {
			l.add(Component.translatable("sampiyonlar.run_sayfa.onerilen_ipucu").withColor(0xFFD86A).getVisualOrderText());
		}
		if (Runler.coz(o.dize) == null) l.add(Component.translatable("sampiyonlar.run_sayfa.gecersiz_ipucu").withColor(0xFF8080).getVisualOrderText());
		for (Component c : RunSayfaIstemci.runListesi(o.dize)) l.add(c.getVisualOrderText());
		if (o.tur == 2) l.add(Component.translatable("sampiyonlar.run_sayfa.hazir_ipucu").withColor(0x909098).getVisualOrderText());
		return l;
	}

	// --- Fare ---------------------------------------------------------------------------------------------------

	@Override
	protected boolean tiklandi(MouseButtonEvent e, boolean ciftTik) {
		if (pencere != 0) {
			// Yalnız pencerenin widget'ları
			for (var w : List.of(adKutusu, pencereTamam, pencereVazgec)) {
				if (w.visible && w.isMouseOver(e.x(), e.y())) {
					setFocused(w);
					return w.mouseClicked(e, ciftTik);
				}
			}
			return true;
		}
		if (super.tiklandi(e, ciftTik)) return true;
		if (e.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		int mx = (int) e.x(), my = (int) e.y();
		List<String> agaclar = Runler.agaclar();
		for (int i = 0; i < agaclar.size(); i++) {
			int x = suzgecX(i);
			if (mx >= x && mx < x + 14 && my >= 23 && my < 37) {
				if (!AGAC_SUZGECI.remove(agaclar.get(i))) AGAC_SUZGECI.add(agaclar.get(i));
				kaydirma = 0;
				return true;
			}
		}
		if (icinde(mx, my, gizleKutusu())) {
			hazirlariGizle = !hazirlariGizle;
			kaydirma = 0;
			return true;
		}
		if (my < UST - 2 || my >= altY()) return false;
		for (Oge o : ogeler()) {
			if (o.tur == 3 || mx < o.x || mx >= o.x + KG || my < o.y || my >= o.y + KY) continue;
			secili = o.hedef;
			mesaj = "";
			if (ciftTik && (o.tur == 1 || o.tur == 0)) duzenle();
			else if (o.tur == 0) yeniSayfa();
			return true;
		}
		return false;
	}

	@Override
	protected boolean kaydirildi(double x, double y, double miktar) {
		if (pencere != 0 || y < UST || y >= altY()) return false;
		kaydirma = (float) Math.max(0, Math.min(maksKaydirma(), kaydirma - miktar * 24));
		return true;
	}

	// --- Testler ------------------------------------------------------------------------------------------------

	public static RunSayfalariEkrani acik(Minecraft mc) {
		return mc.gui.screen() instanceof RunSayfalariEkrani e ? e : null;
	}

	/** Testler için: kartın ekran pikseli merkezi (görünmüyorsa -1). */
	public int[] kartMerkezi(String hedef) {
		for (Oge o : ogeler()) if (o.tur != 3 && o.hedef.equals(hedef)) return piksel(o.x + KG / 2.0, o.y + KY / 2.0);
		return new int[] {-1, -1};
	}

	/** Testler için: kartı kaydırarak görünür yapar. */
	public void gorunurYap(String hedef) {
		for (Oge o : ogeler()) {
			if (o.tur == 3 || !o.hedef.equals(hedef)) continue;
			float hedefY = o.y + kaydirma - UST;
			kaydirma = Math.max(0, Math.min(maksKaydirma(), hedefY - 4));
			return;
		}
	}

	/** Testler için: düğme merkezi (0 etkin yap, 1 düzenle, 2 adlandır, 3 kopyala, 4 sil, 5 pencere tamam). */
	public int[] dugmeMerkezi(int i) {
		Button b = switch (i) {
			case 0 -> etkinDugme;
			case 1 -> duzenleDugme;
			case 2 -> adDugme;
			case 3 -> kopyaDugme;
			case 4 -> silDugme;
			default -> pencereTamam;
		};
		return piksel(b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0);
	}

	public boolean dugmeEtkin(int i) {
		dugmeleriGuncelle();
		return switch (i) {
			case 0 -> etkinDugme.active;
			case 1 -> duzenleDugme.active;
			case 2 -> adDugme.active;
			case 3 -> kopyaDugme.active;
			default -> silDugme.active;
		};
	}

	public String secili() {
		return secili;
	}

	public int pencere() {
		return pencere;
	}

	public String mesaj() {
		return mesaj;
	}

	public void adYaz(String ad) {
		adKutusu.setValue(ad);
	}
}
