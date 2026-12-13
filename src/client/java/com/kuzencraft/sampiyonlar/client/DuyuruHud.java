package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.DuyuruPayload;
import java.util.ArrayDeque;
import java.util.Iterator;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Maç duyuruları (LoL duyurucusu gibi; sunucu {@code mac.Duyurular}): ekranın üst kenarında, Nexus çubuklarının hemen
 * altında kısa süreli dar şerit (Ar-Ge 27 C: savaşın olduğu orta bölgeyi kapatmaz): ortada başlık, altında küçük adlar,
 * solunda öldürenin, sağında ölenin portresi. Renk göreli: kazançlı takım senin takımınsa dost rengi (mavi), değilse rakip
 * rengi (kırmızı; renk körü paletinde turuncu: {@link TakimRengi}). Duyurular sırayla gösterilir (en fazla {@link #KUYRUK} bekler), her biri başlarken
 * spikerin o satırını oyunun dilinde okur ({@link Spiker}; satırı olmayan duyuruda vanilya işaret sesi).
 */
public class DuyuruHud implements HudElement {
	private static final int KUYRUK = 4;
	private static final int PORTRE = 16;
	/** Başlık ölçeği (normal / ace ve beşli öldürme) ve ad satırının ölçeği. */
	private static final float BASLIK = 1.25F, BASLIK_BUYUK = 1.5F, ALT = 0.75F;
	/** Testler için: son çizilen şeridin ekrandaki kutusu {sol, üst, sağ, alt} (GUI birimi). */
	public static volatile int[] sonKutu = new int[4];

	private static final ArrayDeque<DuyuruPayload> BEKLEYEN = new ArrayDeque<>();
	private static DuyuruPayload simdiki;
	private static long baslangic;

	/** Testler için: gösterilmeye başlanan duyuru sayısı ve son başlık (çevrilmiş). */
	public static volatile int gosterilen;
	public static volatile String sonBaslik = "";
	public static volatile String sonAlt = "";
	/** Testler için: son başlığın rengi dost (mavi) muydu. */
	public static volatile boolean sonDost;

	public static void kaydet() {
		ClientPlayNetworking.registerGlobalReceiver(DuyuruPayload.TYPE, (payload, context) -> al(payload));
		HudElementRegistry.addLast(Sampiyonlar.id("duyuru"), new DuyuruHud());
	}

	public static synchronized void al(DuyuruPayload d) {
		// Yalnız sesli anons (maç başı, minyonlar, inhibitör doğdu, zafer/bozgun): başlık yok, hemen çalar
		if (d.tur().equals("spiker")) {
			Minecraft mc = Minecraft.getInstance();
			Spiker.duyuru(mc, d, TakimRengi.dost(d.takim()));
			return;
		}
		BEKLEYEN.addLast(d);
		// Kuyruk taşarsa önce sıradan öldürme başlıkları düşer, yoksa en eskisi
		while (BEKLEYEN.size() > KUYRUK) {
			boolean dustu = false;
			for (Iterator<DuyuruPayload> it = BEKLEYEN.iterator(); it.hasNext();) {
				String t = it.next().tur();
				if (t.equals("oldurme") || t.equals("idam")) {
					it.remove();
					dustu = true;
					break;
				}
			}
			if (!dustu) BEKLEYEN.removeFirst();
		}
	}

	public static synchronized void sifirla() {
		BEKLEYEN.clear();
		simdiki = null;
	}

	/** Gösterimde ya da sırada duyuru var mı (testler için). */
	public static synchronized int bekleyen() {
		return BEKLEYEN.size() + (simdiki == null ? 0 : 1);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		long simdi = mc.level.getGameTime();
		DuyuruPayload d;
		synchronized (DuyuruHud.class) {
			if (simdiki != null && simdi - baslangic >= simdiki.sure()) simdiki = null;
			if (simdiki == null && !BEKLEYEN.isEmpty()) {
				simdiki = BEKLEYEN.removeFirst();
				baslangic = simdi;
				basla(mc, simdiki);
			}
			d = simdiki;
		}
		if (d == null) return;
		float t = simdi - baslangic + delta.getGameTimeDeltaPartialTick(false);
		float gorunur = Math.max(0, Math.min(1, Math.min(t / 4F, (d.sure() - t) / 8F)));
		if (gorunur <= 0.02F) return;
		boolean dost = TakimRengi.dost(d.takim());
		int renk = TakimRengi.iliskiRengi(dost), karsi = TakimRengi.iliskiRengi(!dost);
		Font f = mc.font;
		String baslik = baslik(mc, d, dost), alt = alt(d);
		int a = (int) (gorunur * 255);

		float buyuk = d.tur().equals("ace") || d.tur().equals("coklu") && d.sayi() >= 5 ? BASLIK_BUYUK : BASLIK;
		// Açılışta hafif büyüyüp yerine oturur
		float olcek = buyuk * (t < 4 ? 1.15F - 0.15F * t / 4F : 1F);
		int cx = g.guiWidth() / 2;
		// Üst kenar: Nexus çubuklarının / objektif şeridinin ve izleyici şeridinin hemen altı (Ar-Ge 23 A15)
		int ust = Math.max(MacHud.ustBitis, IzleyiciHud.altKenar()) + 3;
		int baslikW = (int) Math.ceil(f.width(baslik) * buyuk), altW = alt.isEmpty() ? 0 : (int) Math.ceil(f.width(alt) * ALT);
		boolean solP = !d.oldurenSampiyon().isEmpty(), sagP = !d.kurbanSampiyon().isEmpty();
		int icerik = Math.max(baslikW, altW);
		// Bant başlığa göre simetrik: tek portre olsa da iki yanda yer açılır
		int bant = icerik + 12 + (solP || sagP ? 2 * (PORTRE + 6) : 0);
		int baslikH = (int) Math.ceil(9 * buyuk), yuk = Math.max(PORTRE + 4, baslikH + (alt.isEmpty() ? 0 : 7) + 5);
		int alt0 = ust + yuk;
		sonKutu = new int[] {cx - bant / 2, ust, cx + bant / 2, alt0};
		// Koyu yarı saydam bant + takım rengi kenar çizgileri
		g.fill(cx - bant / 2, ust, cx + bant / 2, alt0, ((int) (gorunur * 0x90) << 24));
		g.fill(cx - bant / 2, ust - 1, cx + bant / 2, ust, (a << 24) | renk);
		g.fill(cx - bant / 2, alt0, cx + bant / 2, alt0 + 1, (a << 24) | renk);

		// Başlık (gölgeli), altında küçük adlar
		int by = ust + 3;
		g.pose().pushMatrix();
		g.pose().translate(cx, by + baslikH / 2F);
		g.pose().scale(olcek, olcek);
		g.text(f, baslik, -f.width(baslik) / 2, -4, (a << 24) | renk, true);
		g.pose().popMatrix();
		if (!alt.isEmpty()) AltPanel.kucukYazi(g, f, alt, cx - f.width(alt) * ALT / 2, by + baslikH + 1, ALT, (a << 24) | 0xFFFFFF, true);

		// Portreler: solda öldüren (kazançlı takım rengi çerçeve), sağda ölen (soluk, karşı renk çerçeve)
		int py = ust + (yuk - PORTRE) / 2;
		if (solP) portre(g, d.oldurenSampiyon(), cx - icerik / 2 - 6 - PORTRE, py, renk, a, 0xFFFFFF);
		if (sagP) portre(g, d.kurbanSampiyon(), cx + icerik / 2 + 6, py, karsi, a, 0x8A8A8A);
	}

	private static void portre(GuiGraphicsExtractor g, String sampiyon, int x, int y, int cerceve, int a, int ton) {
		g.fill(x - 2, y - 2, x + PORTRE + 2, y + PORTRE + 2, (a << 24) | cerceve);
		g.blit(RenderPipelines.GUI_TEXTURED, Dokular.portre(sampiyon), x, y, 0, 0, PORTRE, PORTRE, PORTRE, PORTRE, (a << 24) | ton);
	}

	/** Bakana göre başlık metni. */
	static String baslik(Minecraft mc, DuyuruPayload d, boolean dost) {
		String ben = mc.player == null ? "" : mc.player.getScoreboardName();
		String k = "sampiyonlar.duyuru.";
		return switch (d.tur()) {
			case "oldurme" -> I18n.get(k + (d.olduren().equals(ben) ? "oldurme.ben" : d.kurban().equals(ben) ? "oldurme.bana" : dost ? "oldurme.dost" : "oldurme.rakip"));
			case "coklu" -> I18n.get(k + "coklu." + Math.min(5, d.sayi()));
			case "seri" -> I18n.get(k + "seri." + Math.min(8, d.sayi()));
			case "ace" -> I18n.get(k + (dost ? "ace.dost" : "ace.rakip"));
			// LoL ekran anonsları: idamda "kimin" öldüğü; inhibitör yıkılınca süper minyon cümlesi, öbür yapılarda kule cümlesi
			case "idam" -> I18n.get(k + (d.kurban().equals(ben) ? "idam.ben" : dost ? "idam.dost" : "idam.rakip"));
			case "yapi" -> I18n.get(k + ("inhibitor".equals(d.ek()) ? "yapi.inhib." : "yapi.kule.") + (dost ? "dost" : "rakip"));
			case "epik" -> I18n.get(k + "epik." + d.ek() + (dost ? ".dost" : ".rakip"));
			default -> I18n.get(k + d.tur());
		};
	}

	/** Alt satır: adlar. */
	static String alt(DuyuruPayload d) {
		String k = "sampiyonlar.duyuru.alt.";
		return switch (d.tur()) {
			case "seri" -> I18n.get(k + "seri", d.olduren(), d.sayi());
			case "kapatma" -> I18n.get(k + "kapatma", d.olduren(), d.kurban(), d.sayi());
			case "idam" -> d.kurban();
			case "yapi" -> I18n.get("sampiyonlar.yapi." + d.ek()) + (d.olduren().isEmpty() ? "" : "  ·  " + I18n.get(k + "son_darbe", d.olduren()));
			case "ace", "epik" -> d.olduren().isEmpty() ? "" : I18n.get(k + "son_darbe", d.olduren());
			default -> d.olduren().isEmpty() ? d.kurban() : d.olduren() + "  ⚔  " + d.kurban();
		};
	}

	private static void basla(Minecraft mc, DuyuruPayload d) {
		boolean dost = TakimRengi.dost(d.takim());
		gosterilen++;
		sonBaslik = baslik(mc, d, dost);
		sonAlt = alt(d);
		sonDost = dost;
		if (Spiker.duyuru(mc, d, dost)) return; // sesli spiker; satırı yoksa eski kısa işaret sesi
		switch (d.tur()) {
			case "oldurme" -> ses(mc, dost ? SoundEvents.NOTE_BLOCK_CHIME.value() : SoundEvents.NOTE_BLOCK_BASS.value(), dost ? 1.4F : 0.8F, 0.5F);
			case "idam" -> ses(mc, SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, 0.5F);
			case "ilk_kan" -> ses(mc, SoundEvents.BELL_BLOCK, 1.2F, 0.45F);
			case "coklu" -> {
				if (d.sayi() >= 5) ses(mc, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, dost ? 1.0F : 0.75F, 0.45F);
				else {
					ses(mc, SoundEvents.NOTE_BLOCK_PLING.value(), 0.8F + 0.2F * d.sayi(), 0.55F);
					ses(mc, SoundEvents.NOTE_BLOCK_HARP.value(), 0.6F + 0.2F * d.sayi(), 0.4F);
				}
			}
			case "seri" -> ses(mc, SoundEvents.NOTE_BLOCK_HARP.value(), 0.9F + 0.1F * Math.min(8, d.sayi() - 3), 0.55F);
			case "kapatma" -> ses(mc, SoundEvents.ANVIL_LAND, 1.5F, 0.25F);
			case "ace" -> ses(mc, SoundEvents.BELL_RESONATE, dost ? 1.0F : 0.7F, 0.6F);
			case "yapi" -> ses(mc, dost ? SoundEvents.NOTE_BLOCK_IRON_XYLOPHONE.value() : SoundEvents.NOTE_BLOCK_BASS.value(), dost ? 1.2F : 0.6F, 0.6F);
			case "epik" -> ses(mc, dost ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.BEACON_DEACTIVATE, dost ? 1.2F : 0.9F, 0.5F);
			default -> {}
		}
	}

	private static void ses(Minecraft mc, SoundEvent s, float perde, float ses) {
		mc.getSoundManager().play(SimpleSoundInstance.forUI(s, perde, ses));
	}
}
