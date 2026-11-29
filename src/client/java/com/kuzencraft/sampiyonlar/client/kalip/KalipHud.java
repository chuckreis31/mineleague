package com.kuzencraft.sampiyonlar.client.kalip;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Kalıp modunun bilgi paneli (sol üst): köken, boyut, zemin, kaldırılacak/doldurulacak tahmini blok, su ve yüklü olmayan alan
 * uyarısı, tuş ipuçları (tuş adları oyuncunun kendi atamasından).
 */
final class KalipHud implements HudElement {
	private static final int BEYAZ = 0xFFFFFFFF, GRI = 0xFFB8C4CC, ALTIN = 0xFFFFD25A, SARI = 0xFFFFE08A, KIRMIZI = 0xFFFF7A6A,
			YESIL = 0xFF7CFF8A;

	private record Satir(String metin, int renk) {}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!KalipModu.gorunur()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		List<Satir> satirlar = satirlar();
		Font f = mc.font;
		int w = 0, h = 6;
		for (Satir s : satirlar) {
			w = Math.max(w, f.width(s.metin));
			h += s.metin.isEmpty() ? 4 : 10;
		}
		// Panel ekranın en çok %42'sini kaplasın (küçük pencerede küçülür)
		float olcek = Math.max(0.6F, Math.min(1F, g.guiWidth() * 0.42F / (w + 10)));
		int cerceve = 0xFF000000 | switch (KalipModu.durum()) {
			case GONDERILDI -> KalipCizimi.GONDERILDI_RENK;
			default -> KalipModu.donuk() ? KalipCizimi.DONUK_RENK : KalipCizimi.ACIK_RENK;
		};
		g.pose().pushMatrix();
		g.pose().translate(4, 4);
		g.pose().scale(olcek, olcek);
		g.fill(0, 0, w + 10, h, 0xB0101418);
		g.fill(0, 0, 2, h, cerceve);
		int y = 4;
		for (Satir s : satirlar) {
			if (!s.metin.isEmpty()) g.text(f, s.metin, 6, y, s.renk, true);
			y += s.metin.isEmpty() ? 4 : 10;
		}
		g.pose().popMatrix();
	}

	/** Paneldeki satırlar (testler de okur). */
	static List<Satir> satirlar() {
		List<Satir> l = new ArrayList<>();
		BlockPos k = KalipModu.koken();
		BoundingBox a = KalipModu.alan();
		int zemin = KalipModu.zemin(), oto = KalipModu.otomatikZemin(), fark = zemin - oto;
		String baslik = I18n.get("sampiyonlar.kalip.baslik");
		if (KalipModu.durum() == KalipModu.Durum.GONDERILDI) baslik += "  " + I18n.get("sampiyonlar.kalip.gonderildi");
		else if (KalipModu.donuk()) baslik += "  " + I18n.get("sampiyonlar.kalip.donuk");
		l.add(new Satir(baslik, KalipModu.durum() == KalipModu.Durum.GONDERILDI ? YESIL : ALTIN));
		l.add(new Satir(I18n.get("sampiyonlar.kalip.koken", k.getX(), k.getY(), k.getZ(), a.getXSpan(), a.getZSpan(), a.getYSpan()), BEYAZ));
		l.add(new Satir(fark == 0 ? I18n.get("sampiyonlar.kalip.zemin", zemin)
				: I18n.get("sampiyonlar.kalip.zemin_farkli", zemin, oto, (fark > 0 ? "+" : "") + fark), BEYAZ));
		KalipOlcumu o = KalipModu.olcum;
		if (o != null && o.yuklu > 0) {
			l.add(new Satir(I18n.get("sampiyonlar.kalip.tahmin", sayi(o.kaldirilacak(zemin)), sayi(o.doldurulacak(zemin))), GRI));
			double su = o.suOrani();
			if (su >= 0.02) l.add(new Satir(I18n.get("sampiyonlar.kalip.su", yuzde(su)), su >= 0.25 ? KIRMIZI : SARI));
		}
		double yuksuz = o == null ? 1 : o.yukluDegilOrani();
		if (yuksuz >= 0.01) l.add(new Satir(I18n.get("sampiyonlar.kalip.yuklu_degil", yuzde(yuksuz)), SARI));
		l.add(new Satir("", BEYAZ));
		if (KalipModu.durum() == KalipModu.Durum.GONDERILDI) {
			l.add(new Satir(I18n.get("sampiyonlar.kalip.ipucu.kapat", tus(KalipModu.IPTAL_TUSU)), GRI));
			return l;
		}
		l.add(new Satir(I18n.get(KalipModu.donuk() ? "sampiyonlar.kalip.ipucu.coz" : "sampiyonlar.kalip.ipucu.dondur",
				tus(KalipModu.DONDUR_TUSU)), GRI));
		l.add(new Satir(I18n.get("sampiyonlar.kalip.ipucu.zemin", tus(KalipModu.YUKARI_TUSU), tus(KalipModu.ASAGI_TUSU)), GRI));
		l.add(new Satir(I18n.get("sampiyonlar.kalip.ipucu.onay", tus(KalipModu.ONAY_TUSU), tus(KalipModu.IPTAL_TUSU)), GRI));
		return l;
	}

	/** Testler için: panelin düz metni. */
	static String metin() {
		StringBuilder b = new StringBuilder();
		for (Satir s : satirlar()) b.append(s.metin).append('\n');
		return b.toString();
	}

	private static String tus(KeyMapping k) {
		return k.getTranslatedKeyMessage().getString();
	}

	private static Locale dil() {
		return Locale.forLanguageTag(Minecraft.getInstance().options.languageCode.replace('_', '-'));
	}

	private static String yuzde(double oran) {
		return String.valueOf(Math.round(oran * 100));
	}

	/** Kaba sayı: 950, 12 bin, 1,4 milyon (dile göre). */
	static String sayi(long n) {
		if (n < 1000) return String.valueOf(n);
		if (n < 1_000_000) return I18n.get("sampiyonlar.kalip.bin", String.format(dil(), "%d", Math.round(n / 1000.0)));
		return I18n.get("sampiyonlar.kalip.milyon", String.format(dil(), "%.1f", n / 1_000_000.0));
	}
}
