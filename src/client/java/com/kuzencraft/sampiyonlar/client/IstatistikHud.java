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

	/** Genişletilmiş panel ({@code C}, Ar-Ge 23 A8) açık mı (kullanıcı tercihi: sıfırlamada kalır). */
	public static boolean genis;
	/** {@code C}: genişletilmiş istatistik paneli (aç/kapa). */
	public static final net.minecraft.client.KeyMapping TUS = new net.minecraft.client.KeyMapping("key.sampiyonlar.istatistik_paneli",
			com.mojang.blaze3d.platform.InputConstants.KEY_C, SampiyonlarClient.KATEGORI);

	/** SampiyonlarClient tek satırla çağırır: tuşu kaydeder; yalnız mod etkinken (maçta şampiyonla) çevirir. */
	public static void tusKaydet() {
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(TUS);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			for (int tik = TusOku.basis(TUS); tik > 0; tik--) {
				if (SampiyonlarClient.modEtkin() && gorunur()) genis = !genis;
			}
		});
	}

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
		if (genis && d.ek().size() == IstatistikPayload.EK_SAYI) genisPanel(g, f, d.ek());
		g.pose().popMatrix();
		hedefKutusu(g, f, d);
	}

	/**
	 * İncelenen şampiyonun eşyaları (totem hariç): Tab tablosundaki satırından ({@code TabloPayload}; rakibinki sunucuda
	 * {@code mac/SonGorulen} süzgecinden geçmiş, son görüldüğü hâliyle). Şampiyon değilse ya da satır yoksa boş.
	 */
	public static List<String> esyalari(Entity e) {
		if (!(e instanceof Player p)) return List.of();
		String ad = p.getScoreboardName();
		for (var s : TabEkrani.tablo.satirlar()) {
			if (!s.ad().equals(ad)) continue;
			List<String> l = new java.util.ArrayList<>();
			// 6 eşya + görev yuvası (Alt rol görevinin çizmesi); totem sayılmaz
			for (int i = 0; i < s.esyalar().size() && i < com.kuzencraft.sampiyonlar.network.TabloPayload.ESYA_YUVASI - 1; i++) if (!s.esyalar().get(i).isEmpty()) l.add(s.esyalar().get(i));
			return l;
		}
		return List.of();
	}

	/** Genişletilmiş panelin genişliği (yerel). */
	public static final int GENIS_W = 112, GENIS_SATIR = 7;

	/** Genişletilmiş paneldeki bir değerin yazısı ({@link IstatistikPayload#EK_BICIM}). */
	public static String ekYazi(int i, int deger) {
		char b = IstatistikPayload.EK_BICIM.charAt(i);
		if (b == '#') return String.valueOf(deger);
		String s = deger % 10 == 0 ? String.valueOf(deger / 10) : String.format(java.util.Locale.ROOT, "%.1f", deger / 10.0);
		return b == '%' ? I18n.get("sampiyonlar.istatistik.yuzde", s) : s;
	}

	/** {@code C} paneli: istatistik kutusunun üstünde, ad solda değer sağda (LoL'deki genişletilmiş istatistikler). */
	static void genisPanel(GuiGraphicsExtractor g, Font f, List<Integer> ek) {
		int x1 = KUTU_X + KUTU_W, x0 = x1 - GENIS_W, y1 = KUTU_Y - 3;
		int y0 = y1 - IstatistikPayload.EK_SAYI * GENIS_SATIR - 14;
		AltPanel.plaka(g, x0, y0, x1, y1);
		float o = 0.65F;
		AltPanel.kucukYazi(g, f, I18n.get("sampiyonlar.istatistik.genis"), x0 + 4, y0 + 3, 0.75F, AltPanel.KENAR_ACIK, true);
		for (int i = 0; i < IstatistikPayload.EK_SAYI; i++) {
			int y = y0 + 12 + i * GENIS_SATIR;
			String ad = I18n.get("sampiyonlar.istatistik.ek." + IstatistikPayload.EK_ADLARI[i]);
			String v = ekYazi(i, ek.get(i));
			boolean sifir = ek.get(i) == 0;
			AltPanel.kucukYazi(g, f, ad, x0 + 4, y, o, AltPanel.SOLUK, false);
			AltPanel.kucukYazi(g, f, v, x1 - 4 - f.width(v) * o, y, o, sifir ? AltPanel.SOLUK : AltPanel.YAZI, true);
		}
	}

	/** Sol üstte incelenen birimin kutusu: portre (şampiyonsa) ya da ad, takım renginde çerçeve, aynı ızgara. */
	private static void hedefKutusu(GuiGraphicsExtractor g, Font f, IstatistikPayload d) {
		Minecraft mc = Minecraft.getInstance();
		if (!d.hedefVar() || mc.level == null || d.hedef() != secili) return;
		Entity e = mc.level.getEntity(d.hedef());
		if (!(e instanceof LivingEntity le)) return;
		boolean dost = mc.player != null && (mc.player.isAlliedTo(e) || e.getTeam() != null && TakimRengi.dost(e.getTeam().getName()));
		int renk = 0xFF000000 | TakimRengi.iliskiRengi(dost); // ortak palet (renk körü ayarı dahil)
		String sampiyon = e instanceof Player p ? SampiyonTanima.sampiyon(p) : null;
		String ad = sampiyon != null ? Ceviri.sampiyonAdi(sampiyon).getString() + " · " + e.getName().getString() : e.getName().getString();
		float olcek = AltPanel.yer(g).olcek();
		g.pose().pushMatrix();
		g.pose().translate(4, 4);
		g.pose().scale(olcek, olcek);
		int portre = 20, ustH = portre + 4, w = Math.max(KUTU_W, portre + 6 + (int) Math.ceil(f.width(ad) * 0.75F) + 4);
		int etkiH = EtkiHud.durum.hedef() != d.hedef() || EtkiHud.etkiler(true, true).isEmpty() && EtkiHud.etkiler(true, false).isEmpty() ? 0 : EtkiHud.HEDEF_KARE + 3;
		int esyaH = esyalari(e).isEmpty() ? 0 : 12;
		int h = ustH + 4 * SATIR + 4 + esyaH + etkiH;
		AltPanel.plaka(g, 0, 0, w, h);
		int yx = 3;
		if (sampiyon != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(sampiyon), 3, 3, 0, 0, portre, portre, portre, portre);
			g.outline(2, 2, portre + 2, portre + 2, renk);
			yx = portre + 6;
		}
		AltPanel.kucukYazi(g, f, ad, yx, 4, 0.75F, renk, true);
		// Can ve kaynak çubukları, üstlerinde sayıları (Ar-Ge 23 A8; kaynak başın üstündeki çubuğun verisinden)
		float oran = Math.max(0, Math.min(1, le.getHealth() / Math.max(1, le.getMaxHealth())));
		int cw = w - yx - 4;
		g.fill(yx, 12, yx + cw, 18, 0xFF101014);
		g.fill(yx, 12, yx + (int) (cw * oran), 18, renk);
		String canYazi = Math.round(le.getHealth()) + " / " + Math.round(le.getMaxHealth());
		AltPanel.kucukYazi(g, f, canYazi, yx + cw / 2F - f.width(canYazi) * 0.5F / 2, 13, 0.5F, 0xFFFFFFFF, true);
		var cubuk = CanCubugu.bilgi(le);
		var tur = cubuk == null ? null : CanCubugu.kaynakTuru(cubuk);
		if (tur != null && tur.cubuk() && cubuk.maks() > 0) {
			g.fill(yx, 19, yx + cw, 23, 0xFF101014);
			g.fillGradient(yx, 19, yx + (int) (cw * Math.min(1, cubuk.kaynak() / (float) cubuk.maks())), 23, tur.ust, tur.alt);
			String m = cubuk.kaynak() + " / " + cubuk.maks();
			AltPanel.kucukYazi(g, f, m, yx + cw / 2F - f.width(m) * 0.4F / 2, 19.5F, 0.4F, 0xFFFFFFFF, true);
		}
		izgara(g, f, 3, ustH + 2, d.hedefDegerleri());
		// Eşyalar (yalnız şampiyon; rakibinki Tab tablosundan = son görüldüğü hâliyle, mac/SonGorulen kuralı)
		if (esyaH > 0) {
			List<String> es = esyalari(e);
			int ey = ustH + 2 + 4 * SATIR + 1, ew = es.size() > 6 ? 7 : 9; // 7. simge (görev yuvası çizmesi) gelince sığsın diye küçülür
			for (int i = 0; i < es.size() && i < com.kuzencraft.sampiyonlar.network.TabloPayload.ESYA_YUVASI - 1; i++) {
				int ex = 4 + i * (ew + 2);
				g.fill(ex, ey, ex + ew, ey + ew, 0xFF0C1218);
				g.outline(ex - 1, ey - 1, ew + 2, ew + 2, 0xFF2A3440);
				EsyaIkonu.ciz(g, es.get(i), ex, ey, ew);
			}
		}
		// Hedefin güçlendirme/zayıflatmaları (Ar-Ge 23 A2): yalnız bu birimin etkileri geldiyse
		if (etkiH > 0) EtkiHud.hedefSatiri(g, f, 3, ustH + 2 + 4 * SATIR + esyaH, w - 6);
		g.pose().popMatrix();
	}
}
