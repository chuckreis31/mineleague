package com.kuzencraft.sampiyonlar.client;

import com.google.gson.JsonElement;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.client.EsyaSetleri.Blok;
import com.kuzencraft.sampiyonlar.client.EsyaSetleri.SetKaydi;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * Özel eşya seti düzenleme ekranı: set oluşturma, adlandırma, şampiyona ya da tümüne ({@code "*"}) bağlama,
 * blok ekleme/silme ve bloklara eşya ekleyip çıkarma.
 */
public class EsyaSetiEkrani extends OlcekliEkran {
	private static final int PW = 456, PH = 246, Y = EsyaHud.YUVA;
	private static final int ALTIN = AltPanel.ALTIN, YAZI = AltPanel.YAZI, SOLUK = 0xFF8C93A0;

	private record Kutu(String id, int index, int x, int y, int w, int h) {
		boolean icinde(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private record TaslakBlok(String ad, List<String> esyalar) {}

	private final Screen ebeveyn;
	private final String baslangicSetId;
	private final String varsayilanSampiyon;

	private int px, py;
	private int solX, solW, ortaX, ortaW, sagX, sagW, listeUstY, listeAltY;
	private EditBox adKutusu, blokAdKutusu, aramaKutusu;
	private Button yeniSetDugme, silSetDugme, sampiyonDugme, blokEkleDugme, blokSilDugme, kaydetDugme, geriDugme;

	private String duzenlenenId;
	private String seciliSampiyon;
	private final List<TaslakBlok> taslakBloklar = new ArrayList<>();
	private int aktifBlok;
	private double solKaydirma, blokKaydirma, katalogKaydirma;
	private int solIcerikH, blokIcerikH, katalogIcerikH;

	private final List<Kutu> setKutulari = new ArrayList<>();
	private final List<Kutu> blokBaslikKutulari = new ArrayList<>();
	private final List<Kutu> blokEsyaKutulari = new ArrayList<>();
	private final List<Kutu> katalogKutulari = new ArrayList<>();
	private final List<String> tumGecerliEsyalar = new ArrayList<>();
	private final List<String> suzulenEsyalar = new ArrayList<>();
	private String mesaj = "";
	private boolean mesajHata;

	public EsyaSetiEkrani(Screen ebeveyn, String baslangicSetId, String varsayilanSampiyon) {
		super(Component.translatable("sampiyonlar.ayar.set.baslik"), 476, 266);
		this.ebeveyn = ebeveyn;
		this.baslangicSetId = baslangicSetId;
		this.varsayilanSampiyon = varsayilanSampiyon != null && !varsayilanSampiyon.isEmpty()
				? varsayilanSampiyon : EsyaSetleri.TUM_SAMPIYONLAR;
	}

	@Override
	protected void kur() {
		px = (sg - PW) / 2;
		py = (sy - PH) / 2;
		solX = px + 8;
		solW = 104;
		ortaX = solX + solW + 8;
		ortaW = 164;
		sagX = ortaX + ortaW + 8;
		sagW = px + PW - 8 - sagX;
		listeUstY = py + 58;
		listeAltY = py + PH - 26;

		yeniSetDugme = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.ayar.set.yeni"), b -> yeniTaslak())
				.bounds(solX, py + 22, 62, 14).build());
		silSetDugme = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.ayar.set.sil"), b -> seciliSetiSil())
				.bounds(solX + 64, py + 22, solW - 64, 14).build());

		adKutusu = new EditBox(this.font, ortaX, py + 22, ortaW, 14, Component.translatable("sampiyonlar.ayar.set.ad"));
		adKutusu.setMaxLength(EsyaSetleri.AD_SINIRI);
		adKutusu.setHint(Component.translatable("sampiyonlar.ayar.set.ad").withColor(0xFF707884));
		addRenderableWidget(adKutusu);

		sampiyonDugme = addRenderableWidget(Button.builder(Component.empty(), b -> sampiyonDegistir())
				.bounds(ortaX, py + 38, ortaW, 14).build());

		blokAdKutusu = new EditBox(this.font, ortaX, py + 56, ortaW - 68, 14, Component.translatable("sampiyonlar.ayar.set.blok_ad"));
		blokAdKutusu.setMaxLength(EsyaSetleri.AD_SINIRI);
		blokAdKutusu.setHint(Component.translatable("sampiyonlar.ayar.set.blok_ad").withColor(0xFF707884));
		blokAdKutusu.setResponder(v -> {
			if (aktifBlok >= 0 && aktifBlok < taslakBloklar.size()) {
				TaslakBlok eski = taslakBloklar.get(aktifBlok);
				taslakBloklar.set(aktifBlok, new TaslakBlok(v, eski.esyalar()));
			}
		});
		addRenderableWidget(blokAdKutusu);

		blokEkleDugme = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.ayar.set.blok_ekle"), b -> blokEkle())
				.bounds(ortaX + ortaW - 66, py + 56, 42, 14).build());
		blokSilDugme = addRenderableWidget(Button.builder(Component.literal("×"), b -> aktifBlokuSil())
				.bounds(ortaX + ortaW - 22, py + 56, 22, 14).build());

		aramaKutusu = new EditBox(this.font, sagX, py + 22, sagW, 14, Component.translatable("sampiyonlar.dukkan.ara"));
		aramaKutusu.setMaxLength(32);
		aramaKutusu.setHint(Component.translatable("sampiyonlar.dukkan.ara").withColor(0xFF707884));
		aramaKutusu.setResponder(s -> katalogSuz());
		addRenderableWidget(aramaKutusu);

		kaydetDugme = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.ayar.set.kaydet"), b -> kaydet())
				.bounds(ortaX, py + PH - 20, 74, 14).build());
		geriDugme = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.ekran.kapat"), b -> onClose())
				.bounds(px + PW - 58, py + PH - 20, 50, 14).build());

		katalogHazirla();
		if (duzenlenenId == null) {
			SetKaydi acilacak = baslangicSetId != null ? EsyaSetleri.bul(baslangicSetId) : null;
			if (acilacak != null) setYukle(acilacak);
			else yeniTaslak();
		} else {
			guncelleButonlar();
		}
	}

	private void katalogHazirla() {
		tumGecerliEsyalar.clear();
		for (Map.Entry<String, JsonElement> en : LolVeri.ekonomi().getAsJsonObject("esyalar").entrySet()) {
			if (EsyaSetleri.gecerliEsya(en.getKey())) tumGecerliEsyalar.add(en.getKey());
		}
		tumGecerliEsyalar.sort(Comparator.comparingInt((String id) -> LolVeri.esya(id).get("altin").getAsInt())
				.thenComparing(id -> Ceviri.esyaAdi(id).getString()));
		katalogSuz();
	}

	private void katalogSuz() {
		suzulenEsyalar.clear();
		String q = aramaKutusu == null ? "" : SecimEkrani.normal(aramaKutusu.getValue());
		for (String id : tumGecerliEsyalar) {
			if (DukkanEkrani.aramayaUyar(id, q)) suzulenEsyalar.add(id);
		}
		katalogKaydirma = 0;
	}

	private void setYukle(SetKaydi s) {
		duzenlenenId = s.id();
		seciliSampiyon = s.sampiyon();
		adKutusu.setValue(s.ad());
		taslakBloklar.clear();
		for (Blok b : s.bloklar()) taslakBloklar.add(new TaslakBlok(b.ad(), new ArrayList<>(b.esyalar())));
		aktifBlok = taslakBloklar.isEmpty() ? -1 : 0;
		blokKaydirma = 0;
		guncelleButonlar();
	}

	private void yeniTaslak() {
		duzenlenenId = UUID.randomUUID().toString();
		seciliSampiyon = varsayilanSampiyon;
		adKutusu.setValue(I18n.get("sampiyonlar.ayar.set.varsayilan_ad"));
		taslakBloklar.clear();
		taslakBloklar.add(new TaslakBlok(I18n.get("sampiyonlar.ayar.set.varsayilan_blok"), new ArrayList<>()));
		aktifBlok = 0;
		blokKaydirma = 0;
		mesaj = "";
		guncelleButonlar();
	}

	private void guncelleButonlar() {
		if (sampiyonDugme != null) {
			String ad;
			if (EsyaSetleri.TUM_SAMPIYONLAR.equals(seciliSampiyon)) {
				ad = I18n.get("sampiyonlar.ayar.set.tum_sampiyonlar");
			} else {
				Champion c = ChampionRegistry.get(seciliSampiyon);
				ad = c != null ? Ceviri.sampiyonAdi(c).getString() : seciliSampiyon;
			}
			sampiyonDugme.setMessage(Component.translatable("sampiyonlar.ayar.set.sampiyon", ad));
		}
		if (blokAdKutusu != null) {
			if (aktifBlok >= 0 && aktifBlok < taslakBloklar.size()) {
				String bAd = taslakBloklar.get(aktifBlok).ad();
				if (!blokAdKutusu.getValue().equals(bAd)) blokAdKutusu.setValue(bAd);
				blokAdKutusu.active = true;
			} else {
				if (!blokAdKutusu.getValue().isEmpty()) blokAdKutusu.setValue("");
				blokAdKutusu.active = false;
			}
		}
		if (silSetDugme != null) silSetDugme.active = EsyaSetleri.bul(duzenlenenId) != null;
		if (blokSilDugme != null) blokSilDugme.active = aktifBlok >= 0 && aktifBlok < taslakBloklar.size();
	}

	private void sampiyonDegistir() {
		List<String> secenekler = new ArrayList<>();
		secenekler.add(EsyaSetleri.TUM_SAMPIYONLAR);
		if (!EsyaSetleri.TUM_SAMPIYONLAR.equals(varsayilanSampiyon)) secenekler.add(varsayilanSampiyon);
		for (Champion c : ChampionRegistry.all()) {
			if (!secenekler.contains(c.id())) secenekler.add(c.id());
		}
		int i = secenekler.indexOf(seciliSampiyon);
		seciliSampiyon = secenekler.get((i + 1) % secenekler.size());
		guncelleButonlar();
	}

	private void blokEkle() {
		String ad = I18n.get("sampiyonlar.ayar.set.varsayilan_blok_no", taslakBloklar.size() + 1);
		taslakBloklar.add(new TaslakBlok(ad, new ArrayList<>()));
		aktifBlok = taslakBloklar.size() - 1;
		guncelleButonlar();
	}

	private void aktifBlokuSil() {
		if (aktifBlok < 0 || aktifBlok >= taslakBloklar.size()) return;
		taslakBloklar.remove(aktifBlok);
		aktifBlok = taslakBloklar.isEmpty() ? -1 : Math.min(aktifBlok, taslakBloklar.size() - 1);
		guncelleButonlar();
	}

	private void esyaEkle(String id) {
		if (!EsyaSetleri.gecerliEsya(id)) return;
		if (taslakBloklar.isEmpty()) blokEkle();
		if (aktifBlok < 0 || aktifBlok >= taslakBloklar.size()) aktifBlok = 0;
		taslakBloklar.get(aktifBlok).esyalar().add(id);
	}

	private void seciliSetiSil() {
		if (EsyaSetleri.sil(duzenlenenId)) {
			mesaj = I18n.get("sampiyonlar.ayar.set.silindi");
			mesajHata = false;
			List<SetKaydi> kalan = EsyaSetleri.tumu();
			if (!kalan.isEmpty()) setYukle(kalan.get(0));
			else yeniTaslak();
		}
	}

	private void kaydet() {
		String ad = adKutusu.getValue();
		if (!EsyaSetleri.adGecerli(ad)) {
			mesaj = I18n.get("sampiyonlar.ayar.set.ad_bos");
			mesajHata = true;
			return;
		}
		List<Blok> bloklar = new ArrayList<>();
		for (TaslakBlok tb : taslakBloklar) {
			String bad = EsyaSetleri.adGecerli(tb.ad()) ? tb.ad() : I18n.get("sampiyonlar.ayar.set.varsayilan_blok");
			bloklar.add(new Blok(bad, tb.esyalar()));
		}
		SetKaydi kaydedilen = EsyaSetleri.guncelle(new SetKaydi(duzenlenenId, ad, seciliSampiyon, bloklar));
		if (kaydedilen != null) {
			duzenlenenId = kaydedilen.id();
			mesaj = I18n.get("sampiyonlar.ayar.set.kaydedildi");
			mesajHata = false;
			guncelleButonlar();
		}
	}

	@Override
	protected void ciz(GuiGraphicsExtractor g, int mx, int my, float a) {
		AltPanel.plaka(g, px, py, px + PW, py + PH);
		g.centeredText(this.font, I18n.get("sampiyonlar.ayar.set.baslik"), px + PW / 2, py + 7, ALTIN);
		g.fill(px + 8, py + 18, px + PW - 8, py + 19, AltPanel.KENAR);

		setKutulari.clear();
		blokBaslikKutulari.clear();
		blokEsyaKutulari.clear();
		katalogKutulari.clear();

		// Sol: kayıtlı setler
		int solUst = py + 40;
		g.fill(solX, solUst, solX + solW, listeAltY, 0xA00D141C);
		g.outline(solX, solUst, solW, listeAltY - solUst, AltPanel.KENAR);
		g.enableScissor(solX + 1, solUst + 1, solX + solW - 1, listeAltY - 1);
		List<SetKaydi> setler = EsyaSetleri.tumu();
		int sy0 = solUst + 3 - (int) solKaydirma;
		for (int i = 0; i < setler.size(); i++) {
			SetKaydi s = setler.get(i);
			int y = sy0 + i * 16;
			boolean sec = s.id().equals(duzenlenenId);
			boolean ust = mx >= solX + 2 && mx < solX + solW - 2 && my >= y && my < y + 14 && my >= solUst && my < listeAltY;
			g.fill(solX + 2, y, solX + solW - 2, y + 14, sec ? 0xFF2C3846 : ust ? 0xFF1E2833 : 0xFF141C24);
			if (sec) g.outline(solX + 2, y, solW - 4, 14, ALTIN);
			g.text(this.font, kirp(s.ad(), solW - 8), solX + 5, y + 3, sec ? ALTIN : YAZI, true);
			setKutulari.add(new Kutu(s.id(), i, solX + 2, y, solW - 4, 14));
		}
		solIcerikH = setler.size() * 16 + 6;
		g.disableScissor();

		// Orta: bloklar ve içindeki eşyalar
		int ortaUst = py + 74;
		g.fill(ortaX, ortaUst, ortaX + ortaW, listeAltY, 0xA00D141C);
		g.outline(ortaX, ortaUst, ortaW, listeAltY - ortaUst, AltPanel.KENAR);
		g.enableScissor(ortaX + 1, ortaUst + 1, ortaX + ortaW - 1, listeAltY - 1);
		int by = ortaUst + 4 - (int) blokKaydirma;
		int sutun = Math.max(1, (ortaW - 10) / (Y + 2));
		for (int bi = 0; bi < taslakBloklar.size(); bi++) {
			TaslakBlok tb = taslakBloklar.get(bi);
			boolean aktif = bi == aktifBlok;
			g.fill(ortaX + 3, by, ortaX + ortaW - 3, by + 13, aktif ? 0xFF283644 : 0xFF18222C);
			if (aktif) g.outline(ortaX + 3, by, ortaW - 6, 13, ALTIN);
			g.text(this.font, kirp(tb.ad(), ortaW - 12), ortaX + 6, by + 3, aktif ? ALTIN : YAZI, true);
			blokBaslikKutulari.add(new Kutu("", bi, ortaX + 3, by, ortaW - 6, 13));
			by += 15;
			for (int ei = 0; ei < tb.esyalar().size(); ei++) {
				int ex = ortaX + 5 + (ei % sutun) * (Y + 2);
				int ey = by + (ei / sutun) * (Y + 2);
				String eid = tb.esyalar().get(ei);
				boolean ust = mx >= ex && mx < ex + Y && my >= ey && my < ey + Y && my >= ortaUst && my < listeAltY;
				EsyaHud.yuvaCiz(g, this.font, ex, ey, eid, 1, ust ? 0xFFFF6060 : 0xFF3A4A5A);
				blokEsyaKutulari.add(new Kutu(eid, bi * 1000 + ei, ex, ey, Y, Y));
			}
			int satirSay = Math.max(1, (tb.esyalar().size() + sutun - 1) / sutun);
			by += satirSay * (Y + 2) + 4;
		}
		blokIcerikH = by - (ortaUst + 4 - (int) blokKaydirma);
		g.disableScissor();

		// Sağ: eşya kataloğu
		int sagUst = py + 40;
		g.fill(sagX, sagUst, sagX + sagW, listeAltY, 0xA00D141C);
		g.outline(sagX, sagUst, sagW, listeAltY - sagUst, AltPanel.KENAR);
		g.enableScissor(sagX + 1, sagUst + 1, sagX + sagW - 1, listeAltY - 1);
		int kSutun = Math.max(1, (sagW - 8) / (Y + 2));
		int ky0 = sagUst + 4 - (int) katalogKaydirma;
		for (int i = 0; i < suzulenEsyalar.size(); i++) {
			String eid = suzulenEsyalar.get(i);
			int ex = sagX + 4 + (i % kSutun) * (Y + 2);
			int ey = ky0 + (i / kSutun) * (Y + 2);
			if (ey + Y < sagUst || ey > listeAltY) continue;
			boolean ust = mx >= ex && mx < ex + Y && my >= ey && my < ey + Y && my >= sagUst && my < listeAltY;
			EsyaHud.yuvaCiz(g, this.font, ex, ey, eid, 1, ust ? ALTIN : 0xFF3A4A5A);
			katalogKutulari.add(new Kutu(eid, i, ex, ey, Y, Y));
		}
		katalogIcerikH = ((suzulenEsyalar.size() + kSutun - 1) / kSutun) * (Y + 2) + 8;
		g.disableScissor();

		if (!mesaj.isEmpty()) {
			g.text(this.font, kirp(mesaj, PW - 160), ortaX + 80, py + PH - 17, mesajHata ? 0xFFFF6A6A : 0xFF60E070, true);
		}
		widgetlar(g, mx, my, a);
	}

	@Override
	protected boolean tiklandi(MouseButtonEvent e, boolean ciftTik) {
		if (super.tiklandi(e, ciftTik)) return true;
		if (e.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		double mx = e.x(), my = e.y();
		for (Kutu k : setKutulari) {
			if (k.icinde(mx, my)) {
				SetKaydi s = EsyaSetleri.bul(k.id());
				if (s != null) setYukle(s);
				return true;
			}
		}
		for (Kutu k : blokBaslikKutulari) {
			if (k.icinde(mx, my)) {
				aktifBlok = k.index();
				guncelleButonlar();
				return true;
			}
		}
		for (Kutu k : blokEsyaKutulari) {
			if (k.icinde(mx, my)) {
				int bi = k.index() / 1000, ei = k.index() % 1000;
				if (bi >= 0 && bi < taslakBloklar.size()) {
					List<String> l = taslakBloklar.get(bi).esyalar();
					if (ei >= 0 && ei < l.size()) l.remove(ei);
				}
				return true;
			}
		}
		for (Kutu k : katalogKutulari) {
			if (k.icinde(mx, my)) {
				esyaEkle(k.id());
				return true;
			}
		}
		return false;
	}

	@Override
	protected boolean kaydirildi(double mx, double my, double miktar) {
		if (mx >= solX && mx < solX + solW && my >= py + 40 && my < listeAltY) {
			solKaydirma = Math.max(0, Math.min(Math.max(0, solIcerikH - (listeAltY - (py + 40))), solKaydirma - miktar * 14));
			return true;
		}
		if (mx >= ortaX && mx < ortaX + ortaW && my >= py + 74 && my < listeAltY) {
			blokKaydirma = Math.max(0, Math.min(Math.max(0, blokIcerikH - (listeAltY - (py + 74))), blokKaydirma - miktar * 16));
			return true;
		}
		if (mx >= sagX && mx < sagX + sagW && my >= py + 40 && my < listeAltY) {
			katalogKaydirma = Math.max(0, Math.min(Math.max(0, katalogIcerikH - (listeAltY - (py + 40))), katalogKaydirma - miktar * 18));
			return true;
		}
		return false;
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) this.minecraft.gui.setScreen(ebeveyn);
	}

	// --- Testler için ---

	public static int[] dugmeKonumu(Minecraft mc, String ne) {
		if (!(mc.gui.screen() instanceof EsyaSetiEkrani ek)) return new int[] {-1, -1};
		Button b = switch (ne) {
			case "yeni" -> ek.yeniSetDugme;
			case "sil" -> ek.silSetDugme;
			case "sampiyon" -> ek.sampiyonDugme;
			case "blok_ekle" -> ek.blokEkleDugme;
			case "blok_sil" -> ek.blokSilDugme;
			case "kaydet" -> ek.kaydetDugme;
			case "geri" -> ek.geriDugme;
			default -> null;
		};
		return b == null ? new int[] {-1, -1} : ek.piksel(b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0);
	}

	public static int[] katalogKonumu(Minecraft mc, String id) {
		if (!(mc.gui.screen() instanceof EsyaSetiEkrani ek)) return new int[] {-1, -1};
		for (Kutu k : ek.katalogKutulari) {
			if (k.id().equals(id)) return ek.piksel(k.x() + k.w() / 2.0, k.y() + k.h() / 2.0);
		}
		return new int[] {-1, -1};
	}

	public static List<String> yerlesimSorunlari(Minecraft mc) {
		if (!(mc.gui.screen() instanceof EsyaSetiEkrani ek)) return List.of("eşya seti ekranı açık değil");
		List<String> sorunlar = new ArrayList<>();
		Map<String, int[]> kutular = new LinkedHashMap<>();
		for (var en : Map.of("yeni", ek.yeniSetDugme, "sil", ek.silSetDugme, "ad", ek.adKutusu,
				"sampiyon", ek.sampiyonDugme, "blok_ad", ek.blokAdKutusu, "blok_ekle", ek.blokEkleDugme,
				"blok_sil", ek.blokSilDugme, "arama", ek.aramaKutusu, "kaydet", ek.kaydetDugme, "geri", ek.geriDugme).entrySet()) {
			var w = en.getValue();
			kutular.put(en.getKey(), new int[] {w.getX(), w.getY(), w.getX() + w.getWidth(), w.getY() + w.getHeight()});
		}
		List<String> adlar = new ArrayList<>(kutular.keySet());
		for (int i = 0; i < adlar.size(); i++) {
			int[] r = kutular.get(adlar.get(i));
			if (r[0] < ek.px || r[1] < ek.py || r[2] > ek.px + PW || r[3] > ek.py + PH) {
				sorunlar.add(adlar.get(i) + " panel dışında");
			}
			for (int j = i + 1; j < adlar.size(); j++) {
				int[] s = kutular.get(adlar.get(j));
				if (r[0] < s[2] && s[0] < r[2] && r[1] < s[3] && s[1] < r[3]) {
					sorunlar.add(adlar.get(i) + " ∩ " + adlar.get(j));
				}
			}
		}
		return sorunlar;
	}
}
