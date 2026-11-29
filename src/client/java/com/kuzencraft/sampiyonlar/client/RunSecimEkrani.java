package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.stat.RunSayfalari;
import com.kuzencraft.sampiyonlar.stat.Runler;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Rün sayfası düzenleme (LoL): solda ana ağaç (ağaç sekmeleri, büyük ana rün, 3 küçük rün satırı), ortada ikincil ağaç
 * (farklı satırlardan 2 rün), sağda 3 stat parçası satırı, en sağda kalıcı <b>bilgi paneli</b> (üzerine gelinen ya da son
 * seçilen rünün adı, ağacı ve açıklaması; uzun açıklama tekerlekle kayar). Seçili rünlerin adları satırlarının altında
 * yazar. Uygulanmamış rünler soluk ve seçilemez ("henüz yok"). Üstte sayfa adı (düzenlenebilir), Kaydet, Vazgeç,
 * Sıfırla. Boş yuva varsa (örn. eski sayfadaki bir rün artık yok) o satır kırmızı çerçeveli ve sayfa kaydedilemez.
 * Kaydedince sunucuya gider ({@link RunSayfaIstemci#gonder}: yeni sayfa ya da düzenlenen sayfa) ve cevap gelince kapanır;
 * değişiklik varken çıkılırsa onay sorar. Hazır sayfa düzenlenmez: hazır ya da önerilen sayfadan açılırsa yeni sayfa olarak
 * kaydedilir.
 */
public class RunSecimEkrani extends OlcekliEkran {
	private static final int ALTIN = 0xFFFFD86A, GRI = 0xFFB8C0D0, HATA = 0xFFFF6A6A, YESIL = 0xFF6AE08A, BEYAZ = 0xFFF0ECE0,
			SEKME = 16, ANA = 24, KUCUK = 18, PARCA = 16, ARA = 4;
	private static final int BOSLUK = 6, TASARIM_G = 400, TASARIM_Y = 240, BILGI_ASGARI = 80, PARCA_ADIM = PARCA + 22;
	/**
	 * Sütun genişlikleri (kur'da ölçülür): sol (ana ağaç) = dört ana rünün simgeleri ve en uzun rün adı; orta (ikincil ağaç) =
	 * en uzun rün/ağaç adı ve başlık; sağ (stat parçaları) = başlık ve parça adlarının en çok iki satıra bölünebileceği en dar genişlik.
	 */
	private int g1 = 108, g2 = 80, g3 = 80;
	private final Screen onceki;
	private final String sampiyon;
	/** Düzenlenen hedef ("s:no"; "" = yeni sayfa). */
	private final String hedef;
	// Düzenlenen sayfa (null = boş yuva)
	private String anaAgac, ikincilAgac, ana;
	private final String[] kucuk = new String[3];
	private final List<String> ikincil = new ArrayList<>();
	private final String[] parca = new String[3];
	private final String ilkAd, ilkDize;
	private String baslangicAdi;
	private EditBox adKutusu;
	private Button kaydetDugme;
	/** Bilgi panelinde gösterilen (son tıklanan) öğe: "r:<rün>", "p:<parça>", "a:<ağaç>". */
	private String odak;
	private float bilgiKaydirma;
	private String bilgiSon = "";
	private String mesaj = "";
	private int mesajRenk = YESIL;
	/** Kaydetme cevabı beklenen sonuç sayacı (-1 yok) ve kalan tick. */
	private int beklenen = -1, beklemeTick;
	/** Kaydedilmemiş değişiklik onayı açık mı. */
	private boolean cikisOnayi;
	private Button cikDugme, geriDugme;

	/** Etkin sayfayı düzenle (etkin sayfa oyuncunun değilse — öneri / hazır — onu temel alan yeni sayfa). */
	public RunSecimEkrani(Screen onceki, String sampiyon) {
		this(onceki, sampiyon, etkinOyuncuHedefi(), etkinAd(sampiyon), etkinDize(sampiyon));
	}

	public RunSecimEkrani(Screen onceki, String sampiyon, String hedef, String ad, String dize) {
		super(Component.translatable("sampiyonlar.run_secim.baslik"), TASARIM_G, TASARIM_Y);
		this.onceki = onceki;
		this.sampiyon = sampiyon == null ? "" : sampiyon;
		this.hedef = hedef == null ? "" : hedef;
		yukle(dize);
		this.ilkAd = ad == null ? "" : ad;
		this.ilkDize = dize();
		this.baslangicAdi = this.ilkAd;
	}

	private static String etkinOyuncuHedefi() {
		String e = RunSayfaIstemci.etkin();
		return e.startsWith("s:") ? e : "";
	}

	private static String etkinAd(String sampiyon) {
		String e = RunSayfaIstemci.etkin();
		return e.startsWith("s:") ? RunSayfaIstemci.hedefAdi(e, sampiyon) : RunSayfaIstemci.yeniAd();
	}

	private static String etkinDize(String sampiyon) {
		String d = RunSayfaIstemci.hedefDizesi(RunSayfaIstemci.etkin(), sampiyon);
		return d != null ? d : RunSayfaIstemci.hedefDizesi("", sampiyon);
	}

	// --- Sayfa ------------------------------------------------------------------------------------------------

	private static String ilkUygulanan(List<String> l) {
		for (String r : l) if (Runler.uygulandi(r)) return r;
		return null;
	}

	/** Dizeyi yuvalara açar; kurala uymayan / artık olmayan / uygulanmamış rün boş yuva olur. */
	private void yukle(String dize) {
		String[] a = dize == null ? new String[0] : dize.split(",", -1);
		String al0 = a.length > 0 ? a[0] : "";
		anaAgac = Runler.agaclar().contains(Runler.agac(al0)) ? Runler.agac(al0) : Runler.agaclar().get(0);
		ana = Runler.run(al0) != null && Runler.satir(al0) == 0 && Runler.uygulandi(al0) ? al0 : null;
		for (int i = 0; i < 3; i++) {
			String k = a.length > i + 1 ? a[i + 1] : "";
			kucuk[i] = Runler.run(k) != null && Runler.agac(k).equals(anaAgac) && Runler.satir(k) == i + 1 && Runler.uygulandi(k) ? k : null;
		}
		String i0 = a.length > 4 ? a[4] : "";
		String ia = Runler.agac(i0);
		ikincilAgac = !ia.isEmpty() && !ia.equals(anaAgac) ? ia : null;
		if (ikincilAgac == null) for (String t : Runler.agaclar()) if (!t.equals(anaAgac)) {
			ikincilAgac = t;
			break;
		}
		ikincil.clear();
		for (int i = 4; i < 6 && i < a.length; i++) {
			String r = a[i];
			if (Runler.run(r) != null && Runler.agac(r).equals(ikincilAgac) && Runler.satir(r) >= 1 && Runler.uygulandi(r)
					&& ikincil.stream().noneMatch(x -> Runler.satir(x) == Runler.satir(r))) ikincil.add(r);
		}
		for (int i = 0; i < 3; i++) {
			String p = a.length > i + 6 ? a[i + 6] : "";
			parca[i] = Runler.parcaSatiri(i).contains(p) ? p : null;
		}
	}

	private String dize() {
		List<String> l = new ArrayList<>();
		l.add(ana == null ? "" : ana);
		for (String k : kucuk) l.add(k == null ? "" : k);
		for (int i = 0; i < 2; i++) l.add(i < ikincil.size() ? ikincil.get(i) : "");
		for (String p : parca) l.add(p == null ? "" : p);
		return String.join(",", l);
	}

	/** İlk boş yuvanın adı (yoksa null). */
	private String eksik() {
		if (ana == null) return I18n.get("sampiyonlar.run_sayfa.yuva.ana");
		for (int i = 0; i < 3; i++) if (kucuk[i] == null) return I18n.get("sampiyonlar.run_sayfa.yuva.kucuk", i + 1);
		if (ikincil.size() < 2) return I18n.get("sampiyonlar.run_sayfa.yuva.ikincil", ikincil.size() + 1);
		for (int i = 0; i < 3; i++) if (parca[i] == null) return I18n.get("sampiyonlar.run_sayfa.yuva.parca", i + 1);
		return null;
	}

	private boolean degisti() {
		return !dize().equals(ilkDize) || !adKutusu.getValue().strip().equals(ilkAd.strip());
	}

	// --- Widget'lar -------------------------------------------------------------------------------------------

	@Override
	protected void kur() {
		sutunGenislikleri();
		int dg = 52, x = sg - 8 - 3 * dg - 2 * ARA;
		adKutusu = new EditBox(this.font, 8, 5, Math.min(170, x - 16), 16, Component.translatable("sampiyonlar.run_sayfa.ad"));
		adKutusu.setMaxLength(RunSayfalari.adSiniri());
		adKutusu.setValue(baslangicAdi);
		adKutusu.setHint(Component.translatable("sampiyonlar.run_sayfa.ad").withColor(0x808890));
		adKutusu.setResponder(m -> baslangicAdi = m);
		addRenderableWidget(adKutusu);
		kaydetDugme = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.kaydet"), b -> kaydet()).bounds(x, 4, dg, 18).build());
		addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.vazgec"), b -> onClose()).bounds(x + dg + ARA, 4, dg, 18).build());
		addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.sifirla"), b -> {
			yukle(ilkDize);
			adKutusu.setValue(ilkAd);
			mesaj = "";
		}).bounds(x + 2 * (dg + ARA), 4, dg, 18).build());
		int pg = 240, px = (sg - pg) / 2, py = sy / 2 - 30;
		cikDugme = addWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.kaydetmeden_cik"), b -> {
			cikisOnayi = false;
			kapat();
		}).bounds(px + 8, py + 40, pg / 2 - 12, 20).build());
		geriDugme = addWidget(Button.builder(Component.translatable("sampiyonlar.run_sayfa.geri_don"), b -> cikisOnayi = false)
				.bounds(px + pg / 2 + 4, py + 40, pg / 2 - 12, 20).build());
	}

	private void kaydet() {
		String e = eksik();
		if (e != null) {
			mesajYaz(I18n.get("sampiyonlar.run_sayfa.eksik", e), HATA);
			return;
		}
		String h = RunSayfalari.adHatasi(adKutusu.getValue());
		if (h != null) {
			mesajYaz(Ceviri.coz(h).getString(), HATA);
			return;
		}
		if (hedef.isEmpty() && RunSayfaIstemci.koleksiyon().sayfalar().size() >= RunSayfalari.sinir()) {
			mesajYaz(I18n.get("sampiyonlar.run_sayfa.dolu", RunSayfalari.sinir()), HATA);
			return;
		}
		if (!RunSayfaIstemci.gonder(hedef.isEmpty() ? RunSayfalari.YENI : RunSayfalari.KAYDET, hedef, adKutusu.getValue(), dize())) {
			mesajYaz(I18n.get("sampiyonlar.secim_mesaj.istemci_yok"), HATA);
			return;
		}
		beklenen = RunSayfaIstemci.sonucSayaci + 1;
		beklemeTick = 100;
		mesajYaz(I18n.get("sampiyonlar.run_sayfa.kaydediliyor"), GRI);
	}

	@Override
	public void tick() {
		if (beklenen < 0) return;
		if (RunSayfaIstemci.sonucSayaci >= beklenen) {
			beklenen = -1;
			if (RunSayfaIstemci.sonHata.isEmpty()) kapat();
			else mesajYaz(Ceviri.coz(RunSayfaIstemci.sonHata).getString(), HATA);
		} else if (--beklemeTick <= 0) {
			beklenen = -1;
			mesajYaz(I18n.get("sampiyonlar.run_sayfa.cevap_yok"), HATA);
		}
	}

	private void mesajYaz(String m, int renk) {
		mesaj = m;
		mesajRenk = renk;
	}

	@Override
	public void onClose() {
		if (cikisOnayi) {
			cikisOnayi = false;
			return;
		}
		if (degisti()) {
			cikisOnayi = true;
			return;
		}
		kapat();
	}

	private void kapat() {
		minecraft.gui.setScreen(onceki);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (!cikisOnayi && adKutusu.isFocused() && (e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_NUMPADENTER)) {
			kaydet();
			return true;
		}
		return super.keyPressed(e);
	}

	// --- Seçim kuralları --------------------------------------------------------------------------------------

	private void anaAgacSec(String agac) {
		if (agac.equals(anaAgac)) return;
		anaAgac = agac;
		ana = ilkUygulanan(Runler.satirRunleri(agac, 0));
		for (int i = 0; i < 3; i++) kucuk[i] = ilkUygulanan(Runler.satirRunleri(agac, i + 1));
		if (agac.equals(ikincilAgac)) {
			for (String a : Runler.agaclar()) {
				if (!a.equals(agac)) {
					ikincilAgacSec(a);
					break;
				}
			}
		}
	}

	private void ikincilAgacSec(String agac) {
		if (agac.equals(ikincilAgac) || agac.equals(anaAgac)) return;
		ikincilAgac = agac;
		ikincil.clear();
		for (int s = 1; s <= 3 && ikincil.size() < 2; s++) {
			String r = ilkUygulanan(Runler.satirRunleri(agac, s));
			if (r != null) ikincil.add(r);
		}
	}

	private void ikincilSec(String r) {
		if (ikincil.contains(r)) return;
		int satir = Runler.satir(r);
		ikincil.removeIf(x -> Runler.satir(x) == satir);
		if (ikincil.size() >= 2) ikincil.remove(0); // en eskisi düşer (LoL)
		ikincil.add(r);
	}

	// --- Yerleşim (sanal koordinat) ---------------------------------------------------------------------------

	/** Üç sütunun başlık etiketleri (gri, üst satır). */
	private String[] etiketler() {
		return new String[] {I18n.get("sampiyonlar.run_sayfa.ana_agac"), I18n.get("sampiyonlar.run_sayfa.ikincil_agac"), I18n.get("sampiyonlar.run_secim.parcalar")};
	}

	private void sutunGenislikleri() {
		String[] e = etiketler();
		int ag = 0, run1 = 0, run2 = 0;
		for (String t : Runler.agaclar()) {
			ag = Math.max(ag, this.font.width(Ceviri.runAgaciAdi(t).getString()));
			for (int sr = 0; sr < 4; sr++) for (String r : Runler.satirRunleri(t, sr)) {
				int w = this.font.width(Ceviri.runAdi(r).getString());
				run1 = Math.max(run1, w);
				if (sr > 0) run2 = Math.max(run2, w);
			}
		}
		g1 = Math.max(4 * (ANA + ARA) - ARA, Math.max(ag, Math.max(run1, this.font.width(e[0]))) + 2);
		g2 = Math.max(3 * (KUCUK + ARA) - ARA, Math.max(ag, Math.max(run2, this.font.width(e[1]))) + 2);
		g3 = Math.max(3 * (PARCA + ARA) - ARA, this.font.width(e[2]) + 2);
		while (g3 < 130 && parcaAdiUzun(g3)) g3++;
	}

	/** Bir parça adı verilen genişlikte ikiden çok satıra bölünüyor mu. */
	private boolean parcaAdiUzun(int genislik) {
		for (int sr = 0; sr < 3; sr++) for (String p : Runler.parcaSatiri(sr)) {
			if (this.font.split(Component.literal(Ceviri.parcaAdi(p).getString()), genislik).size() > 2) return true;
		}
		return false;
	}

	private int bilgiG() {
		return Math.max(BILGI_ASGARI, Math.min(200, sg - 16 - g1 - g2 - g3 - 4 * BOSLUK));
	}

	private int solX() {
		int toplam = g1 + g2 + g3 + 3 * BOSLUK + bilgiG();
		return Math.max(4, (sg - toplam) / 2);
	}

	private int ortaX() {
		return solX() + g1 + BOSLUK;
	}

	private int sagX() {
		return ortaX() + g2 + BOSLUK;
	}

	private int bilgiX() {
		return sagX() + g3 + BOSLUK;
	}

	/** Başlık: üst satır gri etiket, altındaki satır ağaç adı (renkli); sekmeler bunun altında. */
	private static final int UST = 33, AD_Y = UST + 10;

	private int sekmeY() {
		return UST + 22;
	}

	private int anaY() {
		return UST + 43;
	}

	/** Küçük rün satırının (1..3) ikon y'si. */
	private int satirY(int s) {
		return anaY() + ANA + 12 + (s - 1) * (KUCUK + 12);
	}

	private int parcaY(int s) {
		return anaY() + s * PARCA_ADIM;
	}

	private int altSinir() {
		return sy - 18;
	}

	/** Bir öğenin kutusu: x, y, boyut. tur: 0 ana ağaç sekmesi, 1 ikincil sekme, 2 ana ağaç rünü, 3 ikincil rün, 4 parça. */
	private int[] kutu(int tur, String id, int satir) {
		switch (tur) {
			case 0 -> {
				int i = Runler.agaclar().indexOf(id);
				return new int[] {solX() + i * (SEKME + ARA), sekmeY(), SEKME};
			}
			case 1 -> {
				int i = 0;
				for (String a : Runler.agaclar()) {
					if (a.equals(anaAgac)) continue;
					if (a.equals(id)) break;
					i++;
				}
				return new int[] {ortaX() + i * (SEKME + ARA), sekmeY(), SEKME};
			}
			case 2 -> {
				int s = Runler.satir(id);
				List<String> l = Runler.satirRunleri(Runler.agac(id), s);
				int b = s == 0 ? ANA : KUCUK;
				int i = l.indexOf(id);
				return new int[] {solX() + i * (b + ARA), s == 0 ? anaY() : satirY(s), b};
			}
			case 3 -> {
				int s = Runler.satir(id);
				int i = Runler.satirRunleri(Runler.agac(id), s).indexOf(id);
				return new int[] {ortaX() + i * (KUCUK + ARA), satirY(s), KUCUK};
			}
			default -> {
				int i = Runler.parcaSatiri(satir).indexOf(id);
				return new int[] {sagX() + i * (PARCA + ARA), parcaY(satir), PARCA};
			}
		}
	}

	private static boolean icinde(double mx, double my, int[] k) {
		return mx >= k[0] && mx < k[0] + k[2] && my >= k[1] && my < k[1] + k[2];
	}

	// --- Çizim ------------------------------------------------------------------------------------------------

	private void cizIkon(GuiGraphicsExtractor g, Identifier doku, int[] k, boolean secili, boolean soluk, boolean ustunde) {
		g.blit(RenderPipelines.GUI_TEXTURED, doku, k[0], k[1], 0, 0, k[2], k[2], k[2], k[2]);
		if (soluk) g.fill(k[0], k[1], k[0] + k[2], k[1] + k[2], 0xB0101018);
		else if (!secili) g.fill(k[0], k[1], k[0] + k[2], k[1] + k[2], 0x60101018);
		if (secili) g.outline(k[0] - 1, k[1] - 1, k[2] + 2, k[2] + 2, ALTIN);
		else if (ustunde) g.outline(k[0] - 1, k[1] - 1, k[2] + 2, k[2] + 2, 0xFFFFFFFF);
	}

	/** Satırın altına seçili adın yazısı ya da boş yuva uyarısı (kırmızı çerçeve). */
	private void satirAdi(GuiGraphicsExtractor g, String secili, MutableComponent ad, int x, int y, int genislik, int satirG, int ikon) {
		if (secili == null) {
			g.outline(x - 2, y - 2, satirG + 3, ikon + 4, HATA);
			g.text(this.font, kirp(I18n.get("sampiyonlar.run_sayfa.bos_yuva"), genislik), x, y + ikon + 2, HATA, true);
		} else {
			g.text(this.font, kirp(ad.getString(), genislik), x, y + ikon + 2, 0xFFE8E0C8, true);
		}
	}

	@Override
	protected void ciz(GuiGraphicsExtractor g, int mx0, int my0, float a) {
		onayDugmeleri();
		int mx = cikisOnayi ? -1 : mx0, my = cikisOnayi ? -1 : my0;
		String eksik = eksik();
		kaydetDugme.active = eksik == null && beklenen < 0;
		widgetlar(g, mx, my, a);
		List<FormattedCharSequence> ipucu = null;
		String bilgi = null; // üzerine gelinen
		int renk = 0xFF000000 | Runler.agacRengi(anaAgac), renk2 = 0xFF000000 | Runler.agacRengi(ikincilAgac);
		// Başlıklar
		String[] et = etiketler();
		g.text(this.font, kirp(et[0], g1), solX(), UST, GRI, true);
		g.text(this.font, kirp(et[1], g2), ortaX(), UST, GRI, true);
		g.text(this.font, kirp(et[2], g3), sagX(), UST, GRI, true);
		g.text(this.font, kirp(Ceviri.runAgaciAdi(anaAgac).getString(), g1), solX(), AD_Y, renk, true);
		g.text(this.font, kirp(Ceviri.runAgaciAdi(ikincilAgac).getString(), g2), ortaX(), AD_Y, renk2, true);
		// Ağaç sekmeleri
		for (String t : Runler.agaclar()) {
			int[] k = kutu(0, t, 0);
			boolean u = icinde(mx, my, k);
			cizIkon(g, Dokular.runAgaci(t), k, t.equals(anaAgac), false, u);
			if (u) bilgi = "a:" + t;
			if (t.equals(anaAgac)) continue;
			int[] k2 = kutu(1, t, 0);
			boolean u2 = icinde(mx, my, k2);
			cizIkon(g, Dokular.runAgaci(t), k2, t.equals(ikincilAgac), false, u2);
			if (u2) bilgi = "a:" + t;
		}
		// Ana ağaç rünleri
		for (int s = 0; s < 4; s++) {
			for (String r : Runler.satirRunleri(anaAgac, s)) {
				int[] k = kutu(2, r, 0);
				boolean u = icinde(mx, my, k);
				boolean secili = s == 0 ? r.equals(ana) : r.equals(kucuk[s - 1]);
				cizIkon(g, Dokular.run(r), k, secili, !Runler.uygulandi(r), u);
				if (u) bilgi = "r:" + r;
			}
			int n = Runler.satirRunleri(anaAgac, s).size(), b = s == 0 ? ANA : KUCUK;
			int y = s == 0 ? anaY() : satirY(s);
			String sec = s == 0 ? ana : kucuk[s - 1];
			satirAdi(g, sec, sec == null ? null : Ceviri.runAdi(sec), solX(), y, g1, n * (b + ARA) - ARA, b);
		}
		// İkincil ağaç (ana rün satırı yok)
		for (int s = 1; s < 4; s++) {
			String sec = null;
			for (String r : Runler.satirRunleri(ikincilAgac, s)) {
				int[] k = kutu(3, r, 0);
				boolean u = icinde(mx, my, k);
				cizIkon(g, Dokular.run(r), k, ikincil.contains(r), !Runler.uygulandi(r), u);
				if (u) bilgi = "r:" + r;
				if (ikincil.contains(r)) sec = r;
			}
			if (sec != null) g.text(this.font, kirp(Ceviri.runAdi(sec).getString(), g2), ortaX(), satirY(s) + KUCUK + 2, 0xFFE8E0C8, true);
		}
		if (ikincil.size() < 2) {
			int n = Runler.satirRunleri(ikincilAgac, 1).size();
			g.outline(ortaX() - 2, satirY(1) - 2, n * (KUCUK + ARA) - ARA + 3, satirY(3) + KUCUK + 2 - satirY(1) + 2, HATA);
			g.text(this.font, kirp(I18n.get("sampiyonlar.run_sayfa.ikincil_eksik", 2 - ikincil.size()), g2), ortaX(), satirY(3) + KUCUK + 12, HATA, true);
		}
		// Stat parçaları
		for (int s = 0; s < 3; s++) {
			List<String> satir = Runler.parcaSatiri(s);
			for (String p : satir) {
				int[] k = kutu(4, p, s);
				boolean u = icinde(mx, my, k);
				cizIkon(g, Dokular.parca(p), k, p.equals(parca[s]), false, u);
				if (u) bilgi = "p:" + p;
			}
			if (parca[s] == null) satirAdi(g, null, null, sagX(), parcaY(s), g3, satir.size() * (PARCA + ARA) - ARA, PARCA);
			else {
				int ty = parcaY(s) + PARCA + 2;
				for (FormattedCharSequence satirYazi : this.font.split(Ceviri.parcaAdi(parca[s]).copy().withColor(0xFFE8E0C8), g3)) {
					g.text(this.font, satirYazi, sagX(), ty, 0xFFE8E0C8, true);
					ty += 9;
				}
			}
		}
		// Bilgi paneli
		bilgiPaneli(g, bilgi != null ? bilgi : odak != null ? odak : ana != null ? "r:" + ana : "a:" + anaAgac);
		if (bilgi != null) ipucu = ipucu(bilgi);
		// Durum satırı
		String alt = !mesaj.isEmpty() ? mesaj : eksik != null ? I18n.get("sampiyonlar.run_sayfa.eksik", eksik) : degisti() ? I18n.get("sampiyonlar.run_sayfa.kaydedilmedi") : "";
		int altRenk = !mesaj.isEmpty() ? mesajRenk : eksik != null ? HATA : GRI;
		if (!alt.isEmpty()) {
			List<FormattedCharSequence> durum = this.font.split(Component.literal(alt).withColor(altRenk), sg - 16);
			int dy = sy - 3 - 9 * Math.min(2, durum.size());
			for (int i = 0; i < Math.min(2, durum.size()); i++) g.centeredText(this.font, durum.get(i), sg / 2, dy + 9 * i, altRenk);
		}
		String tur = I18n.get(hedef.isEmpty() ? "sampiyonlar.run_sayfa.yeni_sayfa" : "sampiyonlar.run_sayfa.duzenleniyor");
		g.text(this.font, kirp(tur, adKutusu.getWidth()), 8, 23, 0xFFA8A8B4, false);
		// Çıkış onayı
		if (cikisOnayi) {
			g.nextStratum();
			g.fill(0, 0, sg, sy, 0xA0000000);
			int pg = 240, px = (sg - pg) / 2, py = sy / 2 - 30;
			g.fill(px, py, px + pg, py + 68, 0xF0141018);
			g.outline(px, py, pg, 68, ALTIN);
			g.centeredText(this.font, kirp(I18n.get("sampiyonlar.run_sayfa.degisiklik_var"), pg - 12), sg / 2, py + 10, BEYAZ);
			g.centeredText(this.font, kirp(I18n.get("sampiyonlar.run_sayfa.degisiklik_soru"), pg - 12), sg / 2, py + 24, GRI);
			cikDugme.extractRenderState(g, mx0, my0, a);
			geriDugme.extractRenderState(g, mx0, my0, a);
			ipucu = null;
		}
		if (ipucu != null) g.setTooltipForNextFrame(ipucu, gercekX, gercekY);
	}

	/** Bilgi panelinin başlığı, ikonu ve açıklaması. */
	private record Bilgi(Identifier ikon, MutableComponent ad, MutableComponent alt, int altRenk, MutableComponent aciklama, boolean yok) {}

	private Bilgi bilgi(String oge) {
		String id = oge.substring(2);
		return switch (oge.charAt(0)) {
			case 'r' -> {
				String t = Runler.agac(id);
				MutableComponent alt = Ceviri.runAgaciAdi(t).copy();
				alt.append(" · ").append(Component.translatable(Runler.satir(id) == 0 ? "sampiyonlar.run_sayfa.ana_run" : "sampiyonlar.run_sayfa.satir", Runler.satir(id)));
				yield new Bilgi(Dokular.run(id), Ceviri.runAdi(id), alt, Runler.agacRengi(t), Ceviri.runAciklamasi(id), !Runler.uygulandi(id));
			}
			case 'p' -> new Bilgi(Dokular.parca(id), Ceviri.parcaAdi(id), Component.translatable("sampiyonlar.run_secim.parcalar"), 0xB8C0D0,
					Ceviri.parcaAciklamasi(id), false);
			default -> {
				List<String> anaRunler = new ArrayList<>();
				for (String r : Runler.satirRunleri(id, 0)) anaRunler.add(Ceviri.runAdi(r).getString());
				yield new Bilgi(Dokular.runAgaci(id), Ceviri.runAgaciAdi(id), Component.translatable("sampiyonlar.run_sayfa.agac"), Runler.agacRengi(id),
						Component.translatable("sampiyonlar.run_sayfa.agac_aciklama", String.join(", ", anaRunler)), false);
			}
		};
	}

	private void bilgiPaneli(GuiGraphicsExtractor g, String oge) {
		if (!oge.equals(bilgiSon)) {
			bilgiSon = oge;
			bilgiKaydirma = 0;
		}
		int x = bilgiX(), y = UST - 2, w = bilgiG(), h = altSinir() - y;
		g.fill(x, y, x + w, y + h, 0xC0101018);
		g.outline(x, y, w, h, 0xFF4A4A56);
		Bilgi b = bilgi(oge);
		g.blit(RenderPipelines.GUI_TEXTURED, b.ikon(), x + 4, y + 4, 0, 0, 24, 24, 24, 24);
		if (b.yok()) g.fill(x + 4, y + 4, x + 28, y + 28, 0xB0101018);
		// Ad: ikonun yanında en çok üç satır
		List<FormattedCharSequence> ad = this.font.split(b.ad().copy().withColor(0xFFD86A), w - 36);
		int adSatir = Math.min(3, ad.size());
		int ty = y + 4 + Math.max(0, (24 - adSatir * 10) / 2);
		for (int i = 0; i < adSatir; i++, ty += 10) g.text(this.font, ad.get(i), x + 32, ty, 0xFFFFD86A, true);
		// Ağaç · satır: ikonun altında tam genişlikte, sığmazsa iki satır
		int ay = y + 4 + Math.max(24, adSatir * 10) + 4;
		List<FormattedCharSequence> alt = this.font.split(b.alt().copy().withColor(0xFF000000 | b.altRenk()), w - 8);
		int altSatir = Math.min(2, alt.size());
		for (int i = 0; i < altSatir; i++) g.text(this.font, alt.get(i), x + 4, ay + 10 * i, 0xFF000000 | b.altRenk(), false);
		int dy = ay + 10 * altSatir + 3;
		g.fill(x + 4, dy - 2, x + w - 4, dy - 1, 0xFF3A3A44);
		List<FormattedCharSequence> satirlar = new ArrayList<>();
		if (b.yok()) satirlar.addAll(this.font.split(Component.translatable("sampiyonlar.run_secim.yakinda").withColor(0xFF8080), w - 10));
		satirlar.addAll(this.font.split(b.aciklama().copy().withColor(0xD0D0D8), w - 10));
		int gorunen = (y + h - 4 - dy) / 10;
		float mk = Math.max(0, satirlar.size() - gorunen);
		bilgiKaydirma = Math.max(0, Math.min(bilgiKaydirma, mk));
		g.enableScissor(x + 1, dy, x + w - 1, y + h - 2);
		int bas = (int) bilgiKaydirma;
		for (int i = bas; i < satirlar.size(); i++) g.text(this.font, satirlar.get(i), x + 5, dy + 1 + (i - bas) * 10, 0xFFD0D0D8, false);
		g.disableScissor();
		if (mk > 0) {
			int ch = Math.max(10, (y + h - 4 - dy) * gorunen / satirlar.size());
			int cy = dy + (int) ((y + h - 4 - dy - ch) * (bilgiKaydirma / mk));
			g.fill(x + w - 3, cy, x + w - 2, cy + ch, 0xC0FFFFFF);
		}
	}

	private List<FormattedCharSequence> ipucu(String oge) {
		Bilgi b = bilgi(oge);
		List<FormattedCharSequence> l = new ArrayList<>();
		l.add(b.ad().copy().withColor(0xFFD86A).getVisualOrderText());
		if (oge.charAt(0) == 'a') {
			l.add(Component.translatable("sampiyonlar.run_sayfa.agac_tikla").withColor(0xC8C8C8).getVisualOrderText());
			return l;
		}
		if (b.yok()) l.add(Component.translatable("sampiyonlar.run_secim.yakinda").withColor(0xFF8080).getVisualOrderText());
		else l.add(Component.translatable("sampiyonlar.run_sayfa.bilgi_panelde").withColor(0xA0A0A8).getVisualOrderText());
		return l;
	}

	// --- Fare ---------------------------------------------------------------------------------------------------

	@Override
	protected boolean kaydirildi(double x, double y, double miktar) {
		if (cikisOnayi || x < bilgiX() || x >= bilgiX() + bilgiG()) return false;
		bilgiKaydirma = (float) Math.max(0, bilgiKaydirma - miktar * 2);
		return true;
	}

	@Override
	protected boolean tiklandi(MouseButtonEvent e, boolean ciftTik) {
		onayDugmeleri();
		if (cikisOnayi) {
			for (Button b : List.of(cikDugme, geriDugme)) if (b.isMouseOver(e.x(), e.y())) return b.mouseClicked(e, ciftTik);
			return true;
		}
		if (super.tiklandi(e, ciftTik)) return true;
		if (e.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		double mx = e.x(), my = e.y();
		for (String t : Runler.agaclar()) {
			if (icinde(mx, my, kutu(0, t, 0))) {
				anaAgacSec(t);
				return secildi("a:" + t);
			}
			if (!t.equals(anaAgac) && icinde(mx, my, kutu(1, t, 0))) {
				ikincilAgacSec(t);
				return secildi("a:" + t);
			}
		}
		for (int s = 0; s < 4; s++) {
			for (String r : Runler.satirRunleri(anaAgac, s)) {
				if (!icinde(mx, my, kutu(2, r, 0))) continue;
				if (!Runler.uygulandi(r)) return yakinda(r);
				if (s == 0) ana = r;
				else kucuk[s - 1] = r;
				return secildi("r:" + r);
			}
		}
		for (int s = 1; s < 4; s++) {
			for (String r : Runler.satirRunleri(ikincilAgac, s)) {
				if (!icinde(mx, my, kutu(3, r, 0))) continue;
				if (!Runler.uygulandi(r)) return yakinda(r);
				ikincilSec(r);
				return secildi("r:" + r);
			}
		}
		for (int s = 0; s < 3; s++) {
			for (String p : Runler.parcaSatiri(s)) {
				if (!icinde(mx, my, kutu(4, p, s))) continue;
				parca[s] = p;
				return secildi("p:" + p);
			}
		}
		return false;
	}

	/**
	 * Çıkış onayının düğmeleri yalnız onay açıkken görünür ve tıklanır. (Çizilmeyen ama {@code addWidget} ile eklenmiş düğme
	 * yine tıklanabiliyordu: ikincil ağacın ikinci satırına tıklamak görünmeyen "Kaydetmeden çık"a basıp ekranı kapatıyordu.)
	 */
	private void onayDugmeleri() {
		if (cikDugme != null) cikDugme.visible = cikisOnayi;
		if (geriDugme != null) geriDugme.visible = cikisOnayi;
	}

	private boolean secildi(String oge) {
		odak = oge;
		mesaj = "";
		return true;
	}

	private boolean yakinda(String r) {
		odak = "r:" + r;
		mesajYaz(I18n.get("sampiyonlar.run_secim.yakinda"), HATA);
		return true;
	}

	// --- Testler ------------------------------------------------------------------------------------------------

	/** Testler için: bir öğenin ekran pikseli merkezi. tur: 0 ana sekme, 1 ikincil sekme, 2 ana rün, 3 ikincil rün, 4 parça. */
	public static int[] merkez(Minecraft mc, int tur, String id, int satir) {
		if (!(mc.gui.screen() instanceof RunSecimEkrani e)) return new int[] {-1, -1};
		int[] k = e.kutu(tur, id, satir);
		return e.piksel(k[0] + k[2] / 2.0, k[1] + k[2] / 2.0);
	}

	/** Testler için: ekrandaki (henüz kaydedilmemiş) sayfa dizesi. */
	public static String duzenlenen(Minecraft mc) {
		return mc.gui.screen() instanceof RunSecimEkrani e ? e.dize() : null;
	}

	/** Testler için: Kaydet düğmesine basılmış gibi. */
	public static void kaydet(Minecraft mc) {
		if (mc.gui.screen() instanceof RunSecimEkrani e) e.kaydet();
	}

	/** Testler için: Kaydet düğmesinin piksel merkezi. */
	public static int[] kaydetMerkezi(Minecraft mc) {
		if (!(mc.gui.screen() instanceof RunSecimEkrani e)) return new int[] {-1, -1};
		Button b = e.kaydetDugme;
		return e.piksel(b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0);
	}

	/** Testler için: bilgi panelindeki öğenin adı ve açıklaması (ad + "\n" + açıklama). */
	public static String bilgiMetni(Minecraft mc) {
		if (!(mc.gui.screen() instanceof RunSecimEkrani e) || e.bilgiSon.isEmpty()) return null;
		Bilgi b = e.bilgi(e.bilgiSon);
		return b.ad().getString() + "\n" + b.aciklama().getString();
	}

	/** Testler için: durum satırı (mesaj ya da eksik yuva). */
	public static String durum(Minecraft mc) {
		if (!(mc.gui.screen() instanceof RunSecimEkrani e)) return null;
		String eksik = e.eksik();
		return !e.mesaj.isEmpty() ? e.mesaj : eksik != null ? I18n.get("sampiyonlar.run_sayfa.eksik", eksik) : "";
	}

	/**
	 * Testler için: yerleşim sorunları. Her başlık/rün adı/parça adı/durum metni, kırpılmadan kendi sütununa sığmalı;
	 * komşu başlıklar birbirine değmemeli; hiçbir şey pencerenin ({@link #sg} × {@link #sy}) dışına taşmamalı.
	 * Boş liste = sorun yok.
	 */
	public static List<String> yerlesimSorunlari(Minecraft mc) {
		List<String> l = new ArrayList<>();
		if (!(mc.gui.screen() instanceof RunSecimEkrani e)) {
			l.add("duzenleme ekrani acik degil");
			return l;
		}
		e.yerlesimDenetle(l);
		return l;
	}

	private void sigmali(List<String> l, String ne, String metin, int genislik) {
		int w = this.font.width(metin);
		if (w > genislik) l.add(ne + " siğmiyor: \"" + metin + "\" " + w + " > " + genislik);
	}

	private void yerlesimDenetle(List<String> l) {
		String[] et = etiketler();
		int[] gen = {g1, g2, g3}, x = {solX(), ortaX(), sagX()};
		for (int i = 0; i < 3; i++) sigmali(l, "baslik etiketi " + i, et[i], gen[i]);
		for (String t : Runler.agaclar()) {
			String ad = Ceviri.runAgaciAdi(t).getString();
			sigmali(l, "agac adi (ana)", ad, g1);
			sigmali(l, "agac adi (ikincil)", ad, g2);
			for (int s = 0; s < 4; s++) for (String r : Runler.satirRunleri(t, s)) {
				String rad = Ceviri.runAdi(r).getString();
				sigmali(l, "ana sutun run adi", rad, g1);
				if (s > 0) sigmali(l, "ikincil sutun run adi", rad, g2);
				// bilgi paneli başlığı en çok iki satır
				if (this.font.split(Component.literal(rad), bilgiG() - 36).size() > 3) l.add("bilgi paneli run adi 3 satira siğmiyor: " + rad);
				sigmali(l, "bilgi paneli satir etiketi", I18n.get(s == 0 ? "sampiyonlar.run_sayfa.ana_run" : "sampiyonlar.run_sayfa.satir", s), bilgiG() - 8);
				sigmali(l, "bilgi paneli agac adi", Ceviri.runAgaciAdi(t).getString(), bilgiG() - 8);
			}
		}
		for (int s = 0; s < 3; s++) for (String p : Runler.parcaSatiri(s)) {
			String pad = Ceviri.parcaAdi(p).getString();
			if (this.font.split(Component.literal(pad), g3).size() > 2) l.add("parca adi 2 satira siğmiyor: " + pad + " (" + g3 + ")");
			if (this.font.split(Component.literal(pad), bilgiG() - 36).size() > 3) l.add("bilgi paneli parca adi 3 satira siğmiyor: " + pad);
		}
		sigmali(l, "bos yuva (ana sutun)", I18n.get("sampiyonlar.run_sayfa.bos_yuva"), g1);
		sigmali(l, "bos yuva (parca sutunu)", I18n.get("sampiyonlar.run_sayfa.bos_yuva"), g3);
		for (int n = 1; n <= 2; n++) sigmali(l, "ikincil eksik", I18n.get("sampiyonlar.run_sayfa.ikincil_eksik", n), g2);
		// Başlık satırları yan yana: bir sonraki sütunun başlangıcına değmesin (genişlik + 2 px boşluk)
		for (int i = 0; i < 2; i++) if (x[i] + gen[i] + 2 > x[i + 1]) l.add("sutun " + i + " sutun " + (i + 1) + "'e degiyor");
		// Pencere içinde
		if (x[0] < 0 || bilgiX() + bilgiG() > sg) l.add("sutunlar pencereden tasiyor: sag kenar " + (bilgiX() + bilgiG()) + " > " + sg);
		if (parcaY(2) + PARCA + 2 + 18 > altSinir()) l.add("parca satirlari alt siniri asiyor");
		if (satirY(3) + KUCUK + 12 + 9 > sy - 21) l.add("ikincil eksik yazisi durum satirina biniyor");
		// Durum satırı (sg - 16) ve üst çubuk
		// Durum satırı en çok iki satıra bölünür
		List<String> durumlar = new ArrayList<>(List.of(I18n.get("sampiyonlar.run_sayfa.kaydedilmedi"), I18n.get("sampiyonlar.run_sayfa.kaydediliyor"),
				I18n.get("sampiyonlar.run_sayfa.cevap_yok"), I18n.get("sampiyonlar.run_sayfa.dolu", RunSayfalari.sinir()), I18n.get("sampiyonlar.secim_mesaj.istemci_yok")));
		for (String h : List.of("ad_bos", "ad_karakter", "ad_uzun", "hazir", "sinir", "yok")) durumlar.add(I18n.get("sampiyonlar.run_sayfa.hata." + h, 24));
		int durumG = sg - 16;
		for (String d : durumlar) if (this.font.split(Component.literal(d), durumG).size() > 2) l.add("durum metni 2 satira siğmiyor: " + d);
		for (String y : List.of("ana", "kucuk", "ikincil", "parca")) {
			String ad = I18n.get("sampiyonlar.run_sayfa.yuva." + y, 3);
			if (this.font.split(Component.literal(I18n.get("sampiyonlar.run_sayfa.eksik", ad)), durumG).size() > 2) l.add("eksik yuva metni 2 satira siğmiyor: " + y);
		}
		sigmali(l, "tur yazisi (yeni)", I18n.get("sampiyonlar.run_sayfa.yeni_sayfa"), adKutusu.getWidth());
		sigmali(l, "tur yazisi (duzenleniyor)", I18n.get("sampiyonlar.run_sayfa.duzenleniyor"), adKutusu.getWidth());
		for (String d : List.of("kaydet", "vazgec", "sifirla")) sigmali(l, "dugme " + d, I18n.get("sampiyonlar.run_sayfa." + d), 52 - 8);
		if (adKutusu.getX() + adKutusu.getWidth() + 4 > kaydetDugme.getX()) l.add("sayfa adi kutusu Kaydet dugmesine degiyor");
		if (kaydetDugme.getX() + 3 * 52 + 2 * ARA > sg) l.add("ust dugmeler pencereden tasiyor");
		// Çıkış onayı penceresi (240 geniş)
		sigmali(l, "onay: baslik", I18n.get("sampiyonlar.run_sayfa.degisiklik_var"), 240 - 12);
		sigmali(l, "onay: soru", I18n.get("sampiyonlar.run_sayfa.degisiklik_soru"), 240 - 12);
		sigmali(l, "onay: cik", I18n.get("sampiyonlar.run_sayfa.kaydetmeden_cik"), 240 / 2 - 12 - 8);
		sigmali(l, "onay: geri", I18n.get("sampiyonlar.run_sayfa.geri_don"), 240 / 2 - 12 - 8);
	}

	public static boolean cikisOnayiAcik(Minecraft mc) {
		return mc.gui.screen() instanceof RunSecimEkrani e && e.cikisOnayi;
	}

	public static void adYaz(Minecraft mc, String ad) {
		if (mc.gui.screen() instanceof RunSecimEkrani e) e.adKutusu.setValue(ad);
	}
}
