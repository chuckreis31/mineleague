package com.kuzencraft.sampiyonlar.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Tasarım boyutundan ({@link #tasarimG} × {@link #tasarimY}) küçük pencerede (büyük GUI ölçeği) içeriği bütünüyle
 * küçülten ekran: bütün yerleşim ve widget'lar sanal koordinatta ({@link #sg} × {@link #sy}), çizim ve fare olayları
 * {@link #olcek} ile çevrilir. Böylece 854×480'de GUI ölçeği 3'te de hiçbir şey taşmaz. İpuçları (tooltip) gerçek
 * koordinatta çizilir: {@code ipucu(...)} gerçek fare konumunu kullanır.
 */
public abstract class OlcekliEkran extends Screen {
	protected final int tasarimG, tasarimY;
	/** Sanal genişlik/yükseklik (init'te hesaplanır). */
	protected int sg, sy;
	protected float olcek = 1;
	/** Son çizimdeki gerçek fare konumu (ipucu için). */
	protected int gercekX, gercekY;

	protected OlcekliEkran(Component baslik, int tasarimG, int tasarimY) {
		super(baslik);
		this.tasarimG = tasarimG;
		this.tasarimY = tasarimY;
	}

	@Override
	protected final void init() {
		olcek = Math.min(1f, Math.min(this.width / (float) tasarimG, this.height / (float) tasarimY));
		sg = (int) Math.floor(this.width / olcek);
		sy = (int) Math.floor(this.height / olcek);
		kur();
	}

	/** init'in yerine: widget'ları sanal koordinatta ekle. */
	protected abstract void kur();

	/** Sanal koordinatta çizim (fare sanal). Widget'lar için {@link #widgetlar} çağır. */
	protected abstract void ciz(GuiGraphicsExtractor g, int mx, int my, float a);

	protected final void widgetlar(GuiGraphicsExtractor g, int mx, int my, float a) {
		super.extractRenderState(g, mx, my, a);
	}

	@Override
	public final void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		gercekX = mx;
		gercekY = my;
		g.pose().pushMatrix();
		g.pose().scale(olcek, olcek);
		ciz(g, sanal(mx), sanal(my), a);
		g.pose().popMatrix();
	}

	protected int sanal(double gercek) {
		return (int) Math.floor(gercek / olcek);
	}

	/** Sanal bir noktanın ekran pikseli (testler için: GUI ölçeği de çarpılır). */
	public int[] piksel(double x, double y) {
		double o = minecraft.getWindow().getGuiScale() * olcek;
		return new int[] {(int) (x * o), (int) (y * o)};
	}

	private MouseButtonEvent cevir(MouseButtonEvent e) {
		return new MouseButtonEvent(e.x() / olcek, e.y() / olcek, e.buttonInfo());
	}

	@Override
	public final boolean mouseClicked(MouseButtonEvent e, boolean ciftTik) {
		return tiklandi(cevir(e), ciftTik);
	}

	/** Sanal koordinatta tıklama; varsayılan widget'lara gider. */
	protected boolean tiklandi(MouseButtonEvent e, boolean ciftTik) {
		return super.mouseClicked(e, ciftTik);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		return super.mouseReleased(cevir(e));
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		return super.mouseDragged(cevir(e), dx / olcek, dy / olcek);
	}

	@Override
	public final boolean mouseScrolled(double x, double y, double sx, double sy2) {
		return kaydirildi(x / olcek, y / olcek, sy2) || super.mouseScrolled(x / olcek, y / olcek, sx, sy2);
	}

	/** Sanal koordinatta tekerlek. */
	protected boolean kaydirildi(double x, double y, double miktar) {
		return false;
	}

	@Override
	public void mouseMoved(double x, double y) {
		super.mouseMoved(x / olcek, y / olcek);
	}

	/** Metni genişliğe sığdırır (sığmazsa "…" ile kısaltır). */
	protected String kirp(String s, int genislik) {
		if (this.font.width(s) <= genislik) return s;
		return this.font.plainSubstrByWidth(s, Math.max(0, genislik - this.font.width("…"))) + "…";
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
