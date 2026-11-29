package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import net.minecraft.client.resources.language.I18n;
import com.kuzencraft.sampiyonlar.network.IsinlanmaPayload;
import com.kuzencraft.sampiyonlar.network.MinimapPayload;
import com.kuzencraft.sampiyonlar.network.MinimapPayload.Birim;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/**
 * Işınlanma'nın haritadan hedef seçimi (LoL'de minimape tıklamak gibi). Maçta Işınlanma tuşu her zaman bu ekranı açar;
 * öbür evrensel hedefler alt sınıfta ({@link HaritaSecimEkrani}). Büyük harita: dost kule, minyon ve totemler parlak ve seçilebilir; rakip birimler
 * soluk (seçilemez); sisteki rakip zaten gelmez ({@link MinimapPayload} takımın görüşüne göre). Sol tık: en yakın dost
 * hedefe ışınlan (sunucu yeniden doğrular). Sağ tık / Esc: vazgeç.
 */
public class IsinlanmaEkrani extends Screen {
	private static final int ALTIN = 0xFFFFD86A, GRI = 0xFFB8C0D0, SECILI = 0xFFFFFFFF;
	/** Tıklamanın bir hedefe sayılacağı en büyük uzaklık (GUI pikseli). */
	private static final int TIK_YARICAP = 8;
	protected final int yuva;
	protected String mesaj = "";

	public IsinlanmaEkrani(int yuva) {
		this(Ceviri.buyuAdi("isinlanma"), yuva);
	}

	protected IsinlanmaEkrani(Component baslik, int yuva) {
		super(baslik);
		this.yuva = yuva;
	}

	/** Harita karesi: {x, y, boyut}. */
	protected final int[] harita() {
		int s = Math.max(60, Math.min(this.width - 40, this.height - 64));
		return new int[] {this.width / 2 - s / 2, 34, s};
	}

	protected boolean secilebilir(Birim b) {
		return TakimRengi.dost(b.takim()) && (b.tur() == MinimapPayload.MINYON || b.tur() == MinimapPayload.KULE || b.tur() == MinimapPayload.TOTEM);
	}

	/** Fareye en yakın seçilebilir birim (yarıçap içinde) ya da null. */
	private Birim enYakin(double mx, double my) {
		int[] h = harita();
		Birim en = null;
		double enUzak = TIK_YARICAP * TIK_YARICAP;
		for (Birim b : MinimapHud.durum().birimler()) {
			if (!secilebilir(b)) continue;
			double dx = MinimapHud.ekranX(b.x(), b.z(), h[0], h[2]) - mx, dy = MinimapHud.ekranY(b.x(), b.z(), h[1], h[2]) - my;
			double u = dx * dx + dy * dy;
			// Eşit uzaklıkta kule ve totem minyondan önce (kalabalık dalgada istenen hedef)
			if (b.tur() != MinimapPayload.MINYON) u -= 4;
			if (u <= enUzak) {
				enUzak = u;
				en = b;
			}
		}
		return en;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		super.extractRenderState(g, mx, my, a);
		g.fill(0, 0, this.width, this.height, 0x90000000);
		MinimapPayload d = MinimapHud.durum();
		int[] h = harita();
		int x0 = h[0], y0 = h[1], s = h[2];
		g.centeredText(this.font, baslikYazisi(), this.width / 2, 8, ALTIN);
		g.centeredText(this.font, ipucu(), this.width / 2, 20, GRI);
		MinimapHud.zemin(g, x0, y0, s, d.doku());
		Birim uzerinde = enYakin(mx, my);
		int benim = Minecraft.getInstance().player == null ? -1 : Minecraft.getInstance().player.getId();

		// Önce rakipler (soluk), sonra dost hedefler; şampiyonlar yalnızca konum için (seçilemez)
		for (int kat = 0; kat < 3; kat++) {
			for (Birim b : d.birimler()) {
				boolean sec = secilebilir(b);
				boolean samp = b.tur() == MinimapPayload.SAMPIYON;
				if (kat == 0 && (sec || samp) || kat == 1 && (!sec || samp) || kat == 2 && !samp) continue;
				int px = MinimapHud.ekranX(b.x(), b.z(), x0, s), py = MinimapHud.ekranY(b.x(), b.z(), y0, s);
				boolean dost = TakimRengi.dost(b.takim());
				int renk = dost ? 0xFF4A9AFF : 0xFF7A3434;
				if (samp) {
					if (b.ulti() == -3) continue;
					boolean ben = b.id() == benim;
					if (b == uzerinde) g.fill(px - 6, py - 6, px + 6, py + 6, SECILI);
					g.fill(px - 4, py - 4, px + 4, py + 4, ben ? ALTIN : dost ? 0xFF4A9AFF : 0xFFFF4A4A);
					if (!b.sampiyon().isEmpty()) g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(b.sampiyon()), px - 3, py - 3, 0, 0, 6, 6, 6, 6);
					continue;
				}
				if (b == uzerinde) {
					g.fill(px - 6, py - 6, px + 6, py + 6, SECILI);
					g.fill(px - 5, py - 5, px + 5, py + 5, 0xFF000000);
				}
				switch (b.tur()) {
					case MinimapPayload.MINYON -> {
						int r = sec ? 2 : 1;
						if (sec) g.fill(px - r - 1, py - r - 1, px + r + 1, py + r + 1, 0xFF0A0A10);
						g.fill(px - r, py - r, px + r, py + r, renk);
					}
					case MinimapPayload.KULE -> MinimapHud.kare(g, px, py, sec ? 4 : 2, renk);
					case MinimapPayload.INHIBITOR, MinimapPayload.NEXUS -> MinimapHud.kare(g, px, py, 2, dost ? 0xFF2A4A70 : renk);
					case MinimapPayload.TOTEM -> MinimapHud.totem(g, px, py, renk, "kontrol".equals(b.sampiyon()) ? 0xFFFF5AA0 : 0xFFFFE04A);
					default -> {}
				}
			}
		}
		ustCiz(g, x0, y0, s, mx, my);
		String alt = uzerinde != null ? hedefYazisi(uzerinde) : mesaj;
		if (!alt.isEmpty()) g.centeredText(this.font, alt, this.width / 2, y0 + s + 8, uzerinde != null ? SECILI : 0xFFFF9A6A);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean ciftTik) {
		if (e.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT) {
			onClose();
			return true;
		}
		if (e.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return false;
		tiklandi(enYakin(e.x(), e.y()), e.x(), e.y());
		return true;
	}

	/** Sol tık: {@code b} tıklanan seçilebilir birim (yoksa null). */
	protected void tiklandi(Birim b, double mx, double my) {
		if (b == null) {
			mesaj = I18n.get("sampiyonlar.isinlanma.gecersiz");
			return;
		}
		if (ClientPlayNetworking.canSend(IsinlanmaPayload.TYPE)) ClientPlayNetworking.send(new IsinlanmaPayload(yuva, b.id()));
		onClose();
	}

	protected String baslikYazisi() {
		return I18n.get("sampiyonlar.isinlanma.hedef_sec");
	}

	protected String ipucu() {
		return I18n.get("sampiyonlar.isinlanma.ipucu");
	}

	protected String hedefYazisi(Birim b) {
		return I18n.get("sampiyonlar.isinlanma.hedef", I18n.get(switch (b.tur()) {
			case MinimapPayload.KULE -> "sampiyonlar.isinlanma.dost_kule";
			case MinimapPayload.TOTEM -> "kontrol".equals(b.sampiyon()) ? "sampiyonlar.isinlanma.dost_kontrol_totemi" : "sampiyonlar.isinlanma.dost_totem";
			default -> "sampiyonlar.isinlanma.dost_minyon";
		}), b.can());
	}

	/** Alt sınıfın harita üstü çizimi (menzil, alan). */
	protected void ustCiz(GuiGraphicsExtractor g, int x0, int y0, int s, int mx, int my) {}

	/** Testler için: bir birimin ekrandaki gerçek piksel merkezi (ekran açık değilse ya da birim yoksa {-1, -1}). */
	public static int[] merkez(Minecraft mc, int varlik) {
		if (!(mc.gui.screen() instanceof IsinlanmaEkrani e)) return new int[] {-1, -1};
		int[] h = e.harita();
		double o = mc.getWindow().getGuiScale();
		for (Birim b : MinimapHud.durum().birimler()) {
			if (b.id() == varlik) return new int[] {(int) ((MinimapHud.ekranX(b.x(), b.z(), h[0], h[2]) + 0.5) * o), (int) ((MinimapHud.ekranY(b.x(), b.z(), h[1], h[2]) + 0.5) * o)};
		}
		return new int[] {-1, -1};
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
