package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.LolBirimi;
import com.kuzencraft.sampiyonlar.client.efekt.CanCubugu;
import com.kuzencraft.sampiyonlar.client.efekt.SampiyonTanima;
import com.kuzencraft.sampiyonlar.network.IncelePayload;
import com.kuzencraft.sampiyonlar.network.IstatistikPayload;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * İstatistik kutusu (Ar-Ge 17 A1; LoL'deki alt sol panel, çizim özgün): alt paneldeki portrenin solunda iki sütun,
 * dört satır: saldırı gücü | yetenek gücü, zırh | büyü direnci, saldırı hızı | yetenek hızı, kritik şansı | hareket hızı.
 * İkonlar {@code araclar/istatistik_ikonlari.py}. Değerler sunucudan ({@code stat/IstatistikBilgisi}, değişince).
 * <p>
 * İnceleme (LoL'de birimi seçmek): nişangahtaki şampiyon / minyon / canavar ({@link #MENZIL} blok, duvar arkası değil)
 * sunucuya bildirilir ({@link IncelePayload}, yalnız değişince); nişangahtan çıkınca {@link #BEKLE} tick daha seçili kalır.
 * Onun değerleri sol üstte hedef kutusunda çizilir. Rakibin değerleri yalnız görülürken gelir (sunucu sis kuralı).
 * <p>
 * Yalnız maçta ve alt panel görünürken (sessiz mod). Sohbet panelle çakışmasın diye {@link #sohbetKaydirma} kadar yukarı
 * kalkar ({@code mixin/SohbetYeriMixin}).
 */
public class IstatistikHud implements HudElement {
	/** İkon şeridi (9x9 × 8). */
	public static final Identifier IKON = Sampiyonlar.id("textures/gui/istatistik.png");
	public static final int IKON_B = 9;
	/** Kutu (yerel, panel ölçeğinde): portrenin solunda. */
	public static final int SATIR = 12, SUTUN = 30, KUTU_W = 2 * SUTUN + 4, KUTU_X = -KUTU_W - 4, KUTU_Y = 3;
	/** İnceleme menzili (blok) ve nişangahtan çıkınca seçimin kalma süresi (tick). */
	public static final double MENZIL = 30;
	public static final int BEKLE = 40;
	/** En sık bu kadar tick'te bir inceleme paketi. */
	private static final int GONDERME_ARALIGI = 4;

	/** Sunucudan son gelen (IstemciDurumu.sifirla BOS'a çeker). */
	public static volatile IstatistikPayload durum = IstatistikPayload.BOS;
	/** İstemcinin seçtiği birim, sunucuya son bildirilen, seçimin son görüldüğü tick. */
	private static int secili = -1, bildirilen = -1, sonGorulme, sonGonderme = -100;
	/** Testler: gönderilen inceleme paketi sayısı. */
	public static int gonderilen;

	/** Bağlantı / dünya değişince. */
	public static void sifirla() {
		durum = IstatistikPayload.BOS;
		secili = -1;
		bildirilen = -1;
		sonGonderme = -100;
	}

	/** Kutu görünür mü: maçta, alt panel açıkken, değerler gelmişken. */
	public static boolean gorunur() {
		return AltPanel.gorunur() && Gorus.macta() && durum.aktif();
	}

	/** Alt panelin portresinin solundan taşan genişlik (yerel). */
	public static int solTasma() {
		return gorunur() ? -KUTU_X : 0;
	}

	// --- İnceleme ------------------------------------------------------------------------------------------------

	/** İstemci tick'i: nişangahtaki birimi seç, değişince sunucuya bildir. */
	public static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		int simdi = p == null ? 0 : p.tickCount;
		boolean etkin = p != null && mc.level != null && SampiyonlarClient.modEtkin() && Gorus.macta() && AltPanel.gorunur();
		if (!etkin) secili = -1;
		else {
			LivingEntity e = nisandaki(p, MENZIL);
			if (e != null) {
				secili = e.getId();
				sonGorulme = simdi;
			} else if (secili >= 0 && (simdi - sonGorulme > BEKLE || simdi < sonGorulme || !(mc.level.getEntity(secili) instanceof LivingEntity l)
					|| !l.isAlive())) {
				secili = -1;
			}
		}
		if (secili == bildirilen || simdi - sonGonderme < GONDERME_ARALIGI && simdi >= sonGonderme) return;
		if (!ClientPlayNetworking.canSend(IncelePayload.TYPE)) return;
		// Mod etkin değilken yalnız önceden bildirilmiş seçimi bırakır (sessiz mod: yeni paket yok)
		if (!etkin && bildirilen < 0) return;
		ClientPlayNetworking.send(new IncelePayload(secili));
		bildirilen = secili;
		sonGonderme = simdi;
		gonderilen++;
	}

	/** İncelenebilir birim mi: şampiyon (oyuncu) ya da LoL ölçekli birim. */
	public static boolean incelenebilir(Entity e) {
		return e instanceof Player || e instanceof LolBirimi;
	}

	/** Nişangah ışınının değdiği en yakın incelenebilir canlı (dost ya da rakip); duvarın arkasındaki seçilmez. */
	public static LivingEntity nisandaki(LocalPlayer p, double menzil) {
		Vec3 goz = p.getEyePosition(), bakis = p.getLookAngle(), son = goz.add(bakis.scale(menzil));
		BlockHitResult blok = p.level().clip(new ClipContext(goz, son, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		double blokUzak = blok.getType() == HitResult.Type.BLOCK ? goz.distanceTo(blok.getLocation()) : Double.MAX_VALUE;
		LivingEntity en = null;
		double enIyi = Double.MAX_VALUE;
		AABB alan = p.getBoundingBox().expandTowards(bakis.scale(menzil)).inflate(2);
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, alan,
				x -> x != p && x.isAlive() && !x.isSpectator() && incelenebilir(x) && !x.isInvisibleTo(p))) {
			if (e instanceof Player o && !Gorus.gorunur(o)) continue;
			Optional<Vec3> v = e.getBoundingBox().inflate(0.1).clip(goz, son);
			double uz = e.getBoundingBox().contains(goz) ? 0 : v.map(goz::distanceTo).orElse(Double.MAX_VALUE);
			if (uz > menzil || uz > blokUzak + 0.3) continue;
			if (uz < enIyi) {
				enIyi = uz;
				en = e;
			}
		}
		return en;
	}

	/** Testler: istemcinin seçtiği birim. */
	public static int secili() {
		return secili;
	}

	// --- Sohbet --------------------------------------------------------------------------------------------------

	/**
	 * Sohbet yukarı ne kadar kalksın (GUI pikseli): maçta alt panel (istatistik kutusuyla) sohbetin altına giriyorsa sohbetin
	 * alt kenarı panelin üstüne çıkar; sohbet panelin solunda kalıyorsa 0.
	 */
	public static int sohbetKaydirma(int w, int h) {
		if (!AltPanel.gorunur() || !Gorus.macta()) return 0;
		Minecraft mc = Minecraft.getInstance();
		AltPanel.Yer y = AltPanel.yer(w, h);
		int sag = ChatComponent.getWidth(mc.options.chatWidth().get()) + 12;
		if (sag <= y.ekranX(-solTasma())) return 0;
		int ust = AltPanel.ust(w, h);
		return Math.max(0, (h - 40) - (ust - 2));
	}

	// --- Çizim ---------------------------------------------------------------------------------------------------

	/** Değerin yazısı: saldırı hızı iki ondalık, kritik yüzde, bilinmeyen "-". */
	public static String yazi(int sira, int deger) {
		if (deger == IstatistikPayload.BILINMIYOR) return "-";
		if (sira == IstatistikPayload.SH) return String.format(java.util.Locale.ROOT, "%.2f", deger / 100.0);
		if (sira == IstatistikPayload.KRITIK) return I18n.get("sampiyonlar.istatistik.yuzde", deger);
		return String.valueOf(deger);
	}

	/** 2x4 ızgara: (x, y) sol üst köşe, yerel ölçekte. */
	static void izgara(GuiGraphicsExtractor g, Font f, int x, int y, List<Integer> degerler) {
		float o = 0.75F;
		for (int i = 0; i < IstatistikPayload.SAYI && i < degerler.size(); i++) {
			int cx = x + (i % 2) * SUTUN, cy = y + (i / 2) * SATIR;
			g.blit(RenderPipelines.GUI_TEXTURED, IKON, cx, cy, i * IKON_B, 0, IKON_B, IKON_B, IKON_B * IstatistikPayload.SAYI, IKON_B);
			String s = yazi(i, degerler.get(i));
			// Uzun sayı sütuna sığsın
			float k = Math.min(o, (SUTUN - IKON_B - 2F) / Math.max(1, f.width(s)));
			AltPanel.kucukYazi(g, f, s, cx + IKON_B + 1.5F, cy + (IKON_B - 8 * k) / 2F + 0.5F, k,
					degerler.get(i) == IstatistikPayload.BILINMIYOR ? AltPanel.SOLUK : AltPanel.YAZI, true);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!gorunur()) return;
		Minecraft mc = Minecraft.getInstance();
		Font f = mc.font;
		IstatistikPayload d = durum;
		AltPanel.ac(g);
		int x0 = KUTU_X, y0 = KUTU_Y, x1 = KUTU_X + KUTU_W, y1 = AltPanel.YUKSEKLIK - 3;
		AltPanel.plaka(g, x0, y0, x1, y1);
		int icY = y0 + (y1 - y0 - 4 * SATIR) / 2 + 1;
		izgara(g, f, x0 + 3, icY, d.kendi());
		g.pose().popMatrix();
		hedefKutusu(g, f, d);
	}

	/** Sol üstte incelenen birimin kutusu: portre (şampiyonsa) ya da ad, takım renginde çerçeve, aynı ızgara. */
	private static void hedefKutusu(GuiGraphicsExtractor g, Font f, IstatistikPayload d) {
		Minecraft mc = Minecraft.getInstance();
		if (!d.hedefVar() || mc.level == null || d.hedef() != secili) return;
		Entity e = mc.level.getEntity(d.hedef());
		if (!(e instanceof LivingEntity le)) return;
		boolean dost = mc.player != null && (mc.player.isAlliedTo(e) || e.getTeam() != null && TakimRengi.dost(e.getTeam().getName()));
		int renk = 0xFF000000 | (dost ? CanCubugu.DOST : CanCubugu.RAKIP);
		String sampiyon = e instanceof Player p ? SampiyonTanima.sampiyon(p) : null;
		String ad = sampiyon != null ? Ceviri.sampiyonAdi(sampiyon).getString() + " · " + e.getName().getString() : e.getName().getString();
		float olcek = AltPanel.yer(g).olcek();
		g.pose().pushMatrix();
		g.pose().translate(4, 4);
		g.pose().scale(olcek, olcek);
		int portre = 20, ustH = portre + 4, w = Math.max(KUTU_W, portre + 6 + (int) Math.ceil(f.width(ad) * 0.75F) + 4);
		int h = ustH + 4 * SATIR + 4;
		AltPanel.plaka(g, 0, 0, w, h);
		int yx = 3;
		if (sampiyon != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(sampiyon), 3, 3, 0, 0, portre, portre, portre, portre);
			g.outline(2, 2, portre + 2, portre + 2, renk);
			yx = portre + 6;
		}
		AltPanel.kucukYazi(g, f, ad, yx, 4, 0.75F, renk, true);
		// Can (oran) ince çubuk
		float oran = Math.max(0, Math.min(1, le.getHealth() / Math.max(1, le.getMaxHealth())));
		int cw = w - yx - 4;
		g.fill(yx, 14, yx + cw, 18, 0xFF101014);
		g.fill(yx, 14, yx + (int) (cw * oran), 18, renk);
		izgara(g, f, 3, ustH + 2, d.hedefDegerleri());
		g.pose().popMatrix();
	}
}
