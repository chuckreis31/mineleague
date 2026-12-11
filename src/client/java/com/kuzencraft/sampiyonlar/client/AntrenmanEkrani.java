package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.mac.Antrenman;
import com.kuzencraft.sampiyonlar.network.AntrenmanDurumPayload;
import com.kuzencraft.sampiyonlar.network.AntrenmanPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * Antrenman aracı paneli (B14, varsayılan tuş {@code M} veya {@code /sampiyon antrenman}):
 * bekleme sıfırlama, can/mana doldurma, altın, seviye, kuklalar, minyon/kule aç-kapa ve oyun saati.
 */
public class AntrenmanEkrani extends OlcekliEkran {
	public static volatile AntrenmanDurumPayload durum = AntrenmanDurumPayload.BOS;

	private static final int PW = 340, PH = 212;
	private static final int ALTIN = AltPanel.ALTIN, YAZI = AltPanel.YAZI, SOLUK = 0xFF8C93A0, KIRMIZI = 0xFFFF6860;

	private record Dugme(String kimlik, int x, int y, int w, int h, Runnable tik) {
		boolean icinde(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private final List<Dugme> dugmeler = new ArrayList<>();
	private Button kapatDugmesi;
	private int px, py;

	public AntrenmanEkrani() {
		super(Component.translatable("sampiyonlar.antrenman.baslik"), 360, 232);
	}

	public static void sifirla() {
		durum = AntrenmanDurumPayload.BOS;
	}

	@Override
	protected void kur() {
		px = (sg - PW) / 2;
		py = (sy - PH) / 2;
		kapatDugmesi = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.ekran.kapat"), b -> onClose())
				.bounds(px + PW - 54, py + PH - 22, 46, 15).build());
		yenileDugmeler();
		if (ClientPlayNetworking.canSend(AntrenmanPayload.TYPE)) {
			ClientPlayNetworking.send(new AntrenmanPayload(AntrenmanPayload.DURUM_SOR, 0));
		}
	}

	private static void gonder(int islem, int deger) {
		if (!ClientPlayNetworking.canSend(AntrenmanPayload.TYPE)) return;
		ClientPlayNetworking.send(new AntrenmanPayload(islem, deger));
	}

	private int mevcutSeviye() {
		return SampiyonlarClient.stat.aktif() ? Math.max(1, SampiyonlarClient.stat.seviye()) : Math.max(1, durum.seviye());
	}

	private int azamiSeviye() {
		return Math.max(LolVeri.seviyeTavani(), durum.azamiSeviye());
	}

	private void yenileDugmeler() {
		dugmeler.clear();
		int x0 = px + 10;
		int sag = px + PW - 10;
		int w3 = 104, ara = 4;

		// Grup 1: Şampiyon
		int y1 = py + 35;
		dugmeler.add(new Dugme("bekleme_sifirla", x0, y1, w3, 15, () -> gonder(AntrenmanPayload.BEKLEME_SIFIRLA, 0)));
		dugmeler.add(new Dugme("can_mana_doldur", x0 + w3 + ara, y1, w3, 15, () -> gonder(AntrenmanPayload.CAN_MANA_DOLDUR, 0)));
		dugmeler.add(new Dugme("altin_ver", x0 + 2 * (w3 + ara), y1, w3, 15, () -> gonder(AntrenmanPayload.ALTIN_VER, Antrenman.altinAdimi())));

		int y2 = py + 54;
		int swMax = 64, swAdim = 44;
		dugmeler.add(new Dugme("seviye_eksi", sag - swMax - ara - swAdim * 2 - ara, y2, swAdim, 15,
				() -> gonder(AntrenmanPayload.SEVIYE_AYARLA, Math.max(1, mevcutSeviye() - 1))));
		dugmeler.add(new Dugme("seviye_arti", sag - swMax - ara - swAdim, y2, swAdim, 15,
				() -> gonder(AntrenmanPayload.SEVIYE_AYARLA, Math.min(azamiSeviye(), mevcutSeviye() + 1))));
		dugmeler.add(new Dugme("seviye_azami", sag - swMax, y2, swMax, 15,
				() -> gonder(AntrenmanPayload.SEVIYE_AYARLA, azamiSeviye())));

		// Grup 2: Kuklalar
		int y3 = py + 91;
		dugmeler.add(new Dugme("kukla_dusman", x0, y3, w3, 15, () -> gonder(AntrenmanPayload.KUKLA_DUSMAN, 0)));
		dugmeler.add(new Dugme("kukla_dost", x0 + w3 + ara, y3, w3, 15, () -> gonder(AntrenmanPayload.KUKLA_DOST, 0)));
		dugmeler.add(new Dugme("kukla_temizle", x0 + 2 * (w3 + ara), y3, w3, 15, () -> gonder(AntrenmanPayload.KUKLA_TEMIZLE, 0)));

		// Grup 3: Harita & Süre
		int y4 = py + 129;
		int w2 = 158;
		dugmeler.add(new Dugme("minyon_degistir", x0, y4, w2, 15, () -> gonder(AntrenmanPayload.MINYON_DEGISTIR, 0)));
		dugmeler.add(new Dugme("kule_degistir", x0 + w2 + ara, y4, w2, 15, () -> gonder(AntrenmanPayload.KULE_DEGISTIR, 0)));

		int y5 = py + 148;
		int tw = 64;
		dugmeler.add(new Dugme("sure_kisa", sag - tw * 2 - ara, y5, tw, 15, () -> gonder(AntrenmanPayload.SURE_ILERI, Antrenman.sureAdimiSn())));
		dugmeler.add(new Dugme("sure_uzun", sag - tw, y5, tw, 15, () -> gonder(AntrenmanPayload.SURE_ILERI, Antrenman.sureUzunAdimiSn())));
	}

	@Override
	protected void ciz(GuiGraphicsExtractor g, int mx, int my, float a) {
		AltPanel.plaka(g, px, py, px + PW, py + PH);
		g.centeredText(this.font, I18n.get("sampiyonlar.antrenman.baslik"), px + PW / 2, py + 7, ALTIN);
		g.fill(px + 8, py + 19, px + PW - 8, py + 20, AltPanel.KENAR);

		int x0 = px + 10;
		g.text(this.font, I18n.get("sampiyonlar.antrenman.grup.sampiyon"), x0, py + 24, SOLUK, true);
		g.text(this.font, I18n.get("sampiyonlar.antrenman.seviye", mevcutSeviye(), azamiSeviye()), x0, py + 58, YAZI, true);

		g.fill(px + 8, py + 74, px + PW - 8, py + 75, 0x604A5560);
		g.text(this.font, I18n.get("sampiyonlar.antrenman.grup.kukla"), x0, py + 79, SOLUK, true);

		g.fill(px + 8, py + 112, px + PW - 8, py + 113, 0x604A5560);
		g.text(this.font, I18n.get("sampiyonlar.antrenman.grup.harita"), x0, py + 117, SOLUK, true);
		int sn = Math.max(0, durum.sureSn());
		String saat = String.format("%d:%02d", sn / 60, sn % 60);
		g.text(this.font, I18n.get("sampiyonlar.antrenman.sure", saat), x0, py + 152, YAZI, true);

		boolean yetkili = durum.yetkili();
		for (Dugme d : dugmeler) {
			boolean kapaliDurum = d.kimlik().equals("minyon_degistir") && durum.minyonKapali()
					|| d.kimlik().equals("kule_degistir") && durum.kuleKapali();
			boolean ust = yetkili && d.icinde(mx, my);
			int dolgu = !yetkili ? 0xFF12161B : kapaliDurum ? 0xFF4A2525 : ust ? 0xFF253240 : 0xFF141C24;
			int kenar = !yetkili ? 0xFF2B323A : kapaliDurum ? ALTIN : ust ? AltPanel.KENAR_ACIK : AltPanel.KENAR;
			int yazi = !yetkili ? SOLUK : kapaliDurum ? ALTIN : YAZI;
			g.fill(d.x(), d.y(), d.x() + d.w(), d.y() + d.h(), dolgu);
			g.outline(d.x(), d.y(), d.w(), d.h(), kenar);
			g.centeredText(this.font, kirp(dugmeMetni(d.kimlik()), d.w() - 6), d.x() + d.w() / 2, d.y() + 4, yazi);
		}

		g.fill(px + 8, py + 169, px + PW - 8, py + 170, 0x604A5560);
		String alt = I18n.get(yetkili ? "sampiyonlar.antrenman.bilgi" : "sampiyonlar.antrenman.yetkisiz");
		g.text(this.font, kirp(alt, PW - 70), x0, py + 176, yetkili ? SOLUK : KIRMIZI, true);
		widgetlar(g, mx, my, a);
	}

	private String dugmeMetni(String kimlik) {
		return switch (kimlik) {
			case "bekleme_sifirla" -> I18n.get("sampiyonlar.antrenman.bekleme_sifirla");
			case "can_mana_doldur" -> I18n.get("sampiyonlar.antrenman.can_mana_doldur");
			case "altin_ver" -> I18n.get("sampiyonlar.antrenman.altin_ver", Antrenman.altinAdimi());
			case "seviye_eksi" -> I18n.get("sampiyonlar.antrenman.seviye_eksi");
			case "seviye_arti" -> I18n.get("sampiyonlar.antrenman.seviye_arti");
			case "seviye_azami" -> I18n.get("sampiyonlar.antrenman.seviye_azami", azamiSeviye());
			case "kukla_dusman" -> I18n.get("sampiyonlar.antrenman.kukla_dusman");
			case "kukla_dost" -> I18n.get("sampiyonlar.antrenman.kukla_dost");
			case "kukla_temizle" -> I18n.get("sampiyonlar.antrenman.kukla_temizle");
			case "minyon_degistir" -> I18n.get(durum.minyonKapali()
					? "sampiyonlar.antrenman.minyon_kapali" : "sampiyonlar.antrenman.minyon_acik");
			case "kule_degistir" -> I18n.get(durum.kuleKapali()
					? "sampiyonlar.antrenman.kule_kapali" : "sampiyonlar.antrenman.kule_acik");
			case "sure_kisa" -> I18n.get("sampiyonlar.antrenman.sure_ileri", Antrenman.sureAdimiSn());
			case "sure_uzun" -> I18n.get("sampiyonlar.antrenman.sure_ileri", Antrenman.sureUzunAdimiSn());
			default -> kimlik;
		};
	}

	@Override
	protected boolean tiklandi(MouseButtonEvent e, boolean ciftTik) {
		if (super.tiklandi(e, ciftTik)) return true;
		if (e.button() != InputConstants.MOUSE_BUTTON_LEFT || !durum.yetkili()) return false;
		for (Dugme d : dugmeler) {
			if (d.icinde(e.x(), e.y())) {
				d.tik().run();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (SampiyonlarClient.ANTRENMAN_TUSU.matches(e)) {
			TusOku.basiliSay(SampiyonlarClient.ANTRENMAN_TUSU);
			onClose();
			return true;
		}
		return super.keyPressed(e);
	}

	// --- Testler için ---

	public static int[] dugmeKonumu(Minecraft mc, String kimlik) {
		if (!(mc.gui.screen() instanceof AntrenmanEkrani ek)) return new int[] {-1, -1};
		for (Dugme d : ek.dugmeler) {
			if (d.kimlik().equals(kimlik)) return ek.piksel(d.x() + d.w() / 2.0, d.y() + d.h() / 2.0);
		}
		return new int[] {-1, -1};
	}

	public static List<String> yerlesimSorunlari(Minecraft mc) {
		if (!(mc.gui.screen() instanceof AntrenmanEkrani ek)) return List.of("antrenman ekranı açık değil");
		List<String> sorunlar = new ArrayList<>();
		Map<String, int[]> kutular = new LinkedHashMap<>();
		for (Dugme d : ek.dugmeler) kutular.put(d.kimlik(), new int[] {d.x(), d.y(), d.x() + d.w(), d.y() + d.h()});
		if (ek.kapatDugmesi != null) {
			kutular.put("kapat", new int[] {ek.kapatDugmesi.getX(), ek.kapatDugmesi.getY(),
					ek.kapatDugmesi.getX() + ek.kapatDugmesi.getWidth(), ek.kapatDugmesi.getY() + ek.kapatDugmesi.getHeight()});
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
