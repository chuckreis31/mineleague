package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.network.HaritaHedefPayload;
import com.kuzencraft.sampiyonlar.network.MinimapPayload.Birim;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Evrensel dost hedefli yeteneğin ({@code HaritaHedefi.Tur.DOST}: Birlik Halinde) hedef seçimi (kullanıcı, 22 Kasım: "harita
 * değil, sadece takım arkadaşlarımızın avatarları ve canları gelsin"): dünya görünür kalır, ortada dost portreleri (soldan
 * TOP..SUP), canları; ölü dost gri + sayaç, seçilemez. Sol tık seçer, sağ tık / Esc vazgeçer (bedel yok). Hızlı atışta
 * ({@link #nisandaki}) nişandaki dost şampiyona ekransız atılır. Sunucu hedefi yeniden doğrular.
 */
public class DostSecimEkrani extends Screen {
	private static final int ALTIN = 0xFFFFD86A, GRI = 0xFFB8C0D0, BEYAZ = 0xFFFFFFFF, KOYU = 0xFF0A0A10, ZEMIN = 0xB0101420;
	private static final int PORTRE = 44, PORTRE_MIN = 20, ARALIK = 22, UST = 24, ALT = 28;
	/** Hızlı atış nişan payı: dostun kutusu en az bu kadar (blok) ve uzaklığın bu oranı kadar genişler. */
	private static final double PAY = 0.3, PAY_ORANI = 0.02;

	private final HaritaHedefPayload istek;

	public DostSecimEkrani(HaritaHedefPayload istek) {
		super(baslik(istek.yuva()));
		this.istek = istek;
	}

	private static Component baslik(int yuva) {
		Champion c = ChampionRegistry.get(SampiyonlarClient.durum.sampiyon());
		return c != null && yuva >= 0 && yuva < 4 ? Component.empty().append(Ceviri.yetenekAdi(c, yuva)) : Component.empty();
	}

	/**
	 * Hızlı atış: nişangahın üstünde, arada blok olmayan dost şampiyon; birden çoksa nişana en yakını. Yanındakine, duvarın
	 * ardındakine ve minyona kaymaz.
	 *
	 * @return varlık kimliği, yoksa -1
	 */
	static int nisandaki(LocalPlayer p, double menzil) {
		Vec3 goz = p.getEyePosition(), bakis = p.getLookAngle(), son = goz.add(bakis.scale(menzil));
		int en = -1;
		double enAci = Double.MAX_VALUE;
		for (Birim b : MinimapHud.takimArkadaslari()) {
			if (b.olu()) continue;
			Entity e = p.level().getEntity(b.id());
			if (e == null || !e.isAlive() || e.isInvisibleTo(p)) continue;
			AABB kutu = e.getBoundingBox();
			Vec3 orta = kutu.getCenter(), fark = orta.subtract(goz);
			double ileri = fark.dot(bakis);
			if (ileri <= 0 || ileri > menzil) continue;
			AABB payli = kutu.inflate(Math.max(PAY, ileri * PAY_ORANI));
			if (!payli.contains(goz) && payli.clip(goz, son).isEmpty()) continue;
			if (!gorunur(p, goz, orta) && !gorunur(p, goz, e.getEyePosition())) continue;
			double aci = fark.subtract(bakis.scale(ileri)).length() / ileri;
			if (aci < enAci) {
				enAci = aci;
				en = b.id();
			}
		}
		return en;
	}

	private static boolean gorunur(LocalPlayer p, Vec3 goz, Vec3 hedef) {
		return p.level().clip(new ClipContext(goz, hedef, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	private record Kutu(Birim birim, int x, int y, int cap) {
		boolean icinde(double mx, double my) {
			int pay = ARALIK / 2;
			return mx >= x - pay && mx < x + cap + pay && my >= y - 4 && my < y + cap + ALT;
		}
	}

	private List<Kutu> kutular() {
		List<Birim> dost = MinimapHud.takimArkadaslari().reversed(); // panel listesi Destek'ten başlar
		int n = dost.size();
		List<Kutu> l = new ArrayList<>(n);
		if (n == 0) return l;
		int cap = Math.max(PORTRE_MIN, Math.min(PORTRE, (this.width - 16) / n - ARALIK));
		int adim = cap + ARALIK, x = this.width / 2 - (adim * n - ARALIK) / 2;
		int y = Math.max(UST + 4, this.height / 2 - cap - ALT);
		for (int i = 0; i < n; i++) l.add(new Kutu(dost.get(i), x + adim * i, y, cap));
		return l;
	}

	/** Dünya görünür kalır: bulanıklık ve karartma yok. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		super.extractRenderState(g, mx, my, a);
		List<Kutu> l = kutular();
		String baslik = I18n.get("sampiyonlar.harita_hedef.dost_sec", getTitle().getString());
		String ipucu = I18n.get(l.isEmpty() ? "sampiyonlar.harita_hedef.dost_yok" : "sampiyonlar.harita_hedef.dost_ipucu");
		int orta = this.width / 2, yari = Math.max(this.font.width(baslik), this.font.width(ipucu)) / 2 + 8;
		int y0 = this.height / 2 - 24, y1 = this.height / 2;
		if (!l.isEmpty()) {
			Kutu ilk = l.getFirst(), son = l.getLast();
			yari = Math.max(yari, (son.x() + son.cap() - ilk.x()) / 2 + ARALIK / 2 + 4);
			y0 = ilk.y() - UST - 4;
			y1 = ilk.y() + ilk.cap() + ALT;
		}
		g.fill(orta - yari, y0, orta + yari, y1, ZEMIN);
		g.centeredText(this.font, baslik, orta, y0 + 4, ALTIN);
		g.centeredText(this.font, ipucu, orta, y0 + 14, GRI);
		for (Kutu k : l) kutuCiz(g, k, !k.birim().olu() && k.icinde(mx, my));
	}

	private void kutuCiz(GuiGraphicsExtractor g, Kutu k, boolean uzerinde) {
		Birim b = k.birim();
		int x = k.x(), y = k.y(), d = k.cap(), orta = x + d / 2;
		MinimapHud.secimPortresi(g, b, x, y, d, uzerinde);
		if (b.olu()) {
			g.centeredText(this.font, String.valueOf(Math.max(1, b.dogma())), orta, y + d / 2 - 4, BEYAZ);
		}
		int can = b.olu() ? 0 : Math.max(0, Math.min(100, b.can())), by = y + d + 2;
		g.fill(x - 2, by, x + d + 2, by + 8, KOYU);
		g.fill(x - 1, by + 1, x - 1 + (d + 2) * can / 100, by + 7, can > 50 ? 0xFF3CBE50 : can > 25 ? 0xFFD8A020 : 0xFFD03C30);
		String yuzde = can + "%";
		AltPanel.kucukYazi(g, this.font, yuzde, orta - this.font.width(yuzde) * 0.4F, by + 1, 0.8F, BEYAZ, true);
		Champion c = ChampionRegistry.get(b.sampiyon());
		if (c == null) return;
		String ad = Ceviri.sampiyonAdi(c).getString();
		float o = Math.min(0.8F, (float) (d + ARALIK - 4) / Math.max(1, this.font.width(ad)));
		AltPanel.kucukYazi(g, this.font, ad, orta - this.font.width(ad) * o / 2, by + 11, o, uzerinde ? ALTIN : GRI, true);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean ciftTik) {
		if (e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT) {
			onClose();
			return true;
		}
		if (e.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return false;
		for (Kutu k : kutular()) {
			if (k.birim().olu() || !k.icinde(e.x(), e.y())) continue;
			gonder(istek.yuva(), k.birim().id());
			onClose();
			break;
		}
		return true;
	}

	/** Seçilen dost sunucuya: yetenek bütün kapılardan orada geçer. */
	static void gonder(int yuva, int varlik) {
		if (ClientPlayNetworking.canSend(HaritaHedefPayload.TYPE)) {
			ClientPlayNetworking.send(new HaritaHedefPayload(HaritaHedefPayload.YETENEK, yuva, false, varlik, 0, 0, 0, 0));
		}
	}

	/** Testler için: dostun portresinin ekrandaki piksel merkezi (ekran ya da dost yoksa {-1, -1}). */
	public static int[] merkez(Minecraft mc, int varlik) {
		if (!(mc.gui.screen() instanceof DostSecimEkrani e)) return new int[] {-1, -1};
		double o = mc.getWindow().getGuiScale();
		for (Kutu k : e.kutular()) {
			if (k.birim().id() == varlik) return new int[] {(int) ((k.x() + k.cap() / 2.0) * o), (int) ((k.y() + k.cap() / 2.0) * o)};
		}
		return new int[] {-1, -1};
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
