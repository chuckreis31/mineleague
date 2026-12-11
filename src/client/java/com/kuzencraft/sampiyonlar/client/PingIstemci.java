package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.Pingler;
import com.kuzencraft.sampiyonlar.network.DurumPingPayload;
import com.kuzencraft.sampiyonlar.network.PingPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Ping (LoL'deki gibi; sunucu tarafı {@code mac.Pingler}). Ping tuşuna (varsayılan orta tık) kısa basınca baktığın yere ya da
 * birime genel ping; basılı tutunca ekranın ortasında radyal menü açılır, kamera durur, fareyle bir yön seçip bırakınca o
 * ping atılır (Tehlike, Geri çekil, Yardıma geliyorum, Rakip kayıp, Yardım iste, Totem iste). Ping yeri tuşa basıldığı
 * anki bakış noktasıdır. Takımdan gelen pingler: dünyada simge ({@code efekt.PingGorseli}), minimapte simge, kısa ses.
 * Minimap tıklanamadığı için (oyunda imleç yok) ping yalnız dünyadan atılır.
 */
public final class PingIstemci implements HudElement {
	/** Türe göre simge ve renk ({@link Pingler#GENEL} ... {@link Pingler#GORUS_TEMIZLENDI}). */
	public static final String[] SIMGE = {"!", "⚠", "«", "➜", "?", "✚", "◉", "⚔", "»", "✦", "×", "✔"};
	public static final int[] RENK = {0x5AC8FF, 0xFF4A3A, 0xFFA030, 0x5AE06A, 0xFFD23A, 0x5A9AFF, 0xC08AFF, 0xFF3030,
			0x60E0A0, 0xFF6A30, 0xE06080, 0x70E0D0};
	/** Radyal menü dilimleri, saat yönünde yukarıdan başlayarak (36°'de bir, indeks 0 = TEHLIKE). */
	public static final int[] DILIM = {Pingler.TEHLIKE, Pingler.ITTIR, Pingler.GELIYORUM, Pingler.HEPSI_GIR, Pingler.YARDIM,
			Pingler.GERI_CEKIL, Pingler.GORUS_TEMIZLENDI, Pingler.TOTEM, Pingler.GORUS_YOK, Pingler.KAYIP};
	/** Bu kadar tick basılı tutunca menü görünür. */
	private static final int MENU_GECIKME = 4;
	/** Fare bu kadar (kamera dönüş birimi) kayınca dilim seçilir. */
	public static final double ESIK = 40;
	/** Ping'in dünyada ve minimapte kalma süresi (tick). */
	public static final int SURE = 60;

	public record Ping(int tur, Vec3 p, int hedef, int gonderen, long bitis) {}

	private static final List<Ping> AKTIF = new ArrayList<>();
	private static boolean basiliydi;
	private static int basiliTick;
	private static boolean durumPingiAtildi;
	private static int objeIndeks;
	private static Vec3 yer;
	private static int hedef = -1;
	/** Menü açıkken fareyle biriken yön (ekran koordinatı: sağ +x, aşağı +y). */
	private static double fareX, fareY;
	/** Testler için: gönderilen son pingin türü (-1 yok) ve gönderilen / alınan sayıları. */
	public static volatile int sonGonderilen = -1, gonderilen, alinan, durumGonderilen;

	public static void kaydet() {
		ClientTickEvents.START_CLIENT_TICK.register(PingIstemci::tick);
		HudElementRegistry.addLast(Sampiyonlar.id("ping_menu"), new PingIstemci());
	}

	/** Menü açık mı (kamera dönmez, fare dilim seçer; mixin.MouseHandlerMixin). */
	/** Ping tuşu basılı mı (basılıyken yetenek tuşu durum pingidir, yetenek atılmaz). */
	public static boolean pingBasili() {
		return basiliydi;
	}

	public static boolean menuAcik() {
		return basiliydi && yer != null;
	}

	/** Menü açıkken fare hareketi (kameranın döneceği miktar). */
	public static void fare(double xo, double yo) {
		fareX += xo;
		fareY += yo;
		double r = Math.hypot(fareX, fareY), sinir = ESIK * 3;
		if (r > sinir) {
			fareX *= sinir / r;
			fareY *= sinir / r;
		}
	}

	/** Seçili dilimin ping türü; fare merkezdeyse genel. */
	public static int secili() {
		if (Math.hypot(fareX, fareY) < ESIK) return Pingler.GENEL;
		double aci = Math.toDegrees(Math.atan2(fareX, -fareY));
		int i = (int) Math.round(((aci % 360) + 360) % 360 / (360.0 / DILIM.length)) % DILIM.length;
		return DILIM[i];
	}

	private static void tick(Minecraft mc) {
		ortaTikYut(mc);
		LocalPlayer p = mc.player;
		int tik = TusOku.basis(SampiyonlarClient.PING_TUSU);
		if (!etkin(p)) {
			// Kapı kapalı (U2): takım da maç da yok. Menü durumu sıfır, kamera kilitlenmez, paket gitmez; vanilya orta tık
			// (bloğu seç) kendi atamasından çalışmaya devam eder (ona hiç dokunulmaz).
			basiliydi = false;
			yer = null;
			fareX = fareY = 0;
			durumPingiAtildi = false;
			sure(mc);
			return;
		}
		boolean basili = p != null && mc.gui.screen() == null && !p.isSpectator() && TusOku.basili(SampiyonlarClient.PING_TUSU);
		if (basili && !basiliydi) {
			basla(mc);
		} else if (!basili && basiliydi) {
			bitir();
		} else if (!basili && tik > 0 && p != null && mc.gui.screen() == null) {
			// aynı tick içinde basılıp bırakıldı: genel ping
			basla(mc);
			bitir();
		}
		basiliydi = basili;
		if (basili) {
			basiliTick++;
			durumTuslari(p);
		}
		sure(mc);
	}

	private static void durumTuslari(LocalPlayer p) {
		if (p == null || !SampiyonlarClient.modEtkin()) return;
		for (int i = 0; i < SampiyonlarClient.TUSLAR.length; i++) {
			if (TusOku.basis(SampiyonlarClient.TUSLAR[i]) > 0) {
				durumGonder(DurumPingPayload.YETENEK, i, "");
				durumPingiAtildi = true;
			}
		}
		for (int i = 0; i < SampiyonlarClient.BUYU_TUSLARI.length; i++) {
			if (TusOku.basis(SampiyonlarClient.BUYU_TUSLARI[i]) > 0) {
				durumGonder(DurumPingPayload.BUYU, i, "");
				durumPingiAtildi = true;
			}
		}
		if (TusOku.basis(SampiyonlarClient.GERI_CAGIR_TUSU) > 0) {
			durumGonder(DurumPingPayload.CAN_MANA, 0, "");
			durumPingiAtildi = true;
		}
		if (TusOku.basis(SampiyonlarClient.HEDEF_TUSU) > 0) {
			durumGonder(DurumPingPayload.ESYA, 0, "");
			durumPingiAtildi = true;
		}
		if (TusOku.basis(SampiyonlarClient.MENZIL_TUSU) > 0) {
			durumGonder(DurumPingPayload.OBJE, objeIndeks, "");
			objeIndeks = (objeIndeks + 1) % 3;
			durumPingiAtildi = true;
		}
	}

	/** Sunucuya durum pingi paketi gönderir (Dükkân Alt+Sol tık da burayı kullanır). */
	public static void durumGonder(int kategori, int indeks, String ekId) {
		if (!ClientPlayNetworking.canSend(DurumPingPayload.TYPE)) return;
		ClientPlayNetworking.send(new DurumPingPayload(kategori, indeks, ekId == null ? "" : ekId));
		durumGonderilen++;
	}

	/** Süresi dolan pingleri siler. */
	private static void sure(Minecraft mc) {
		if (mc.level != null && !AKTIF.isEmpty()) {
			long t = mc.level.getGameTime();
			AKTIF.removeIf(x -> x.bitis() <= t);
		}
	}

	/**
	 * Ping atılabilir mi: oyuncu modun bir takımında (mavi / kırmızı; sunucudaki {@code Pingler} takımsız oyuncuyu geri
	 * çevirir) ya da maç katılımcısı. Başka dünyalarda orta tık yalnız vanilyanın işini yapar.
	 */
	public static boolean etkin(LocalPlayer p) {
		if (p == null) return false;
		if (SampiyonlarClient.macKatilimcisi()) return true;
		var t = p.getTeam();
		return t != null && (com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI.equals(t.getName())
				|| com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI.equals(t.getName()));
	}

	/** Maçta orta tık vanilla "bloğu seç" işini yapmasın (hotbar gizli). */
	private static void ortaTikYut(Minecraft mc) {
		if (mc.player != null && SampiyonlarClient.lolHud() && mc.options.keyPickItem.same(SampiyonlarClient.PING_TUSU)) {
			while (mc.options.keyPickItem.consumeClick()) {}
		}
	}

	private static void basla(Minecraft mc) {
		fareX = fareY = 0;
		basiliTick = 0;
		durumPingiAtildi = false;
		objeIndeks = 0;
		hedef = -1;
		yer = null;
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) return;
		double menzil = 200;
		Vec3 goz = p.getEyePosition(), bakis = p.getLookAngle();
		BlockHitResult blok = mc.level.clip(new ClipContext(goz, goz.add(bakis.scale(menzil)), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, p));
		double blokUzak = blok.getType() == HitResult.Type.MISS ? menzil : blok.getLocation().distanceTo(goz);
		Entity e = birim(p, goz, bakis, blokUzak);
		if (e != null) {
			hedef = e.getId();
			yer = e.position();
		} else if (blok.getType() != HitResult.Type.MISS) {
			yer = blok.getLocation();
		}
	}

	/** Bakış ışınına en yakın canlı (bloktan önce; ışından uzaklık toleranslı, uzakta da kolay seçilsin). */
	private static Entity birim(LocalPlayer p, Vec3 goz, Vec3 bakis, double uzak) {
		Entity en = null;
		double enIyi = Double.MAX_VALUE;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(Math.min(uzak, 120) + 2),
				x -> x != p && x.isAlive() && !x.isSpectator() && !x.isInvisible())) {
			Vec3 fark = e.getBoundingBox().getCenter().subtract(goz);
			double ileri = fark.dot(bakis);
			if (ileri <= 0 || ileri > uzak + e.getBbWidth()) continue;
			double tolerans = Math.max(0.6, e.getBbWidth() * 0.6) + ileri * 0.02;
			if (fark.subtract(bakis.scale(ileri)).length() > tolerans + e.getBbHeight() * 0.3) continue;
			if (ileri < enIyi) {
				enIyi = ileri;
				en = e;
			}
		}
		return en;
	}

	private static void bitir() {
		if (!durumPingiAtildi && yer != null && ClientPlayNetworking.canSend(PingPayload.TYPE)) {
			int tur = secili();
			ClientPlayNetworking.send(new PingPayload(tur, yer.x, yer.y, yer.z, hedef));
			sonGonderilen = tur;
			gonderilen++;
		}
		durumPingiAtildi = false;
		yer = null;
		fareX = fareY = 0;
	}

	/** Sunucudan (takımdan) gelen ping: minimap kaydı ve kısa ses. Dünya simgesini efekt motoru çizer. */
	public static void al(int tur, Vec3 p, int hedefId, int gonderen) {
		Minecraft mc = Minecraft.getInstance();
		if (tur < 0 || tur >= SIMGE.length) tur = Pingler.GENEL;
		long t = mc.level == null ? 0 : mc.level.getGameTime();
		AKTIF.add(new Ping(tur, p, hedefId, gonderen, t + SURE));
		while (AKTIF.size() > 40) AKTIF.removeFirst();
		alinan++;
		// Özgün ping sesleri (Ar-Ge 25 P2; 4 aile: genel, tehlike, saldırı, kayıp)
		mc.getSoundManager().play(SimpleSoundInstance.forUI(com.kuzencraft.sampiyonlar.mac.ModSesleri.ping(tur), 1.0F, 0.7F));
	}

	/** Testler ve minimap için: süren pingler. */
	public static List<Ping> aktifler() {
		return List.copyOf(AKTIF);
	}

	public static void temizle() {
		AKTIF.clear();
		yer = null;
		basiliydi = false;
		durumPingiAtildi = false;
		objeIndeks = 0;
	}

	/** Minimapte süren pingler: ilk saniye genişleyen halka, sonra yanıp sönen simge. */
	static void minimapCiz(GuiGraphicsExtractor g, Font f, int x0, int y0, int s) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || AKTIF.isEmpty()) return;
		float simdi = mc.level.getGameTime() + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		for (Ping p : AKTIF) {
			if (MinimapHud.disarida(p.p().x, p.p().z)) continue;
			int px = MinimapHud.ekranX(p.p().x, p.p().z, x0, s), py = MinimapHud.ekranY(p.p().x, p.p().z, y0, s);
			float yas = simdi - (p.bitis() - SURE);
			int renk = RENK[p.tur()];
			if (yas < 20) {
				int r = 3 + (int) (yas * 0.6F);
				int a = (int) (255 * (1 - yas / 20F));
				cerceve(g, px - r, py - r, px + r, py + r, a << 24 | renk);
			}
			if (yas > 20 && ((int) (yas / 5)) % 2 == 1 && p.bitis() - simdi < 20) continue; // sonda yanıp söner
			String sim = SIMGE[p.tur()];
			g.fill(px - 4, py - 5, px + 5, py + 5, 0xB0000000);
			g.text(f, sim, px - f.width(sim) / 2 + 1, py - 4, 0xFF000000 | renk, true);
		}
	}

	private static void cerceve(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int renk) {
		g.fill(x0, y0, x1, y0 + 1, renk);
		g.fill(x0, y1 - 1, x1, y1, renk);
		g.fill(x0, y0, x0 + 1, y1, renk);
		g.fill(x1 - 1, y0, x1, y1, renk);
	}

	/** Radyal menü: ekranın ortasında on dilim, merkezde genel ping; seçili dilim parlak. */
	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!menuAcik() || basiliTick < MENU_GECIKME && Math.hypot(fareX, fareY) < ESIK) return;
		Font f = Minecraft.getInstance().font;
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2, r = 56;
		int sec = secili();
		// merkez
		boolean merkez = sec == Pingler.GENEL;
		g.fill(cx - 9, cy - 9, cx + 9, cy + 9, merkez ? 0xD0303848 : 0x90000000);
		g.text(f, SIMGE[Pingler.GENEL], cx - f.width(SIMGE[Pingler.GENEL]) / 2 + 1, cy - 4, 0xFF000000 | RENK[Pingler.GENEL], true);
		for (int i = 0; i < DILIM.length; i++) {
			int tur = DILIM[i];
			double a = Math.toRadians(i * (360.0 / DILIM.length));
			int x = cx + (int) Math.round(Math.sin(a) * r), y = cy - (int) Math.round(Math.cos(a) * r);
			boolean bu = tur == sec;
			int k = bu ? 13 : 11;
			g.fill(x - k, y - k, x + k, y + k, bu ? 0xE0202430 : 0xA0000000);
			if (bu) cerceve(g, x - k, y - k, x + k, y + k, 0xFF000000 | RENK[tur]);
			String sim = SIMGE[tur];
			g.text(f, sim, x - f.width(sim) / 2 + 1, y - 4, 0xFF000000 | RENK[tur], true);
			if (bu) {
				String ad = I18n.get("sampiyonlar.ping.tur." + Pingler.ADLAR[tur]);
				g.text(f, ad, x - f.width(ad) / 2, y + k + 2, 0xFFFFFFFF, true);
			}
		}
		// farenin yönü: merkezden küçük bir nokta
		double fr = Math.min(1, Math.hypot(fareX, fareY) / (ESIK * 3));
		double fa = Math.atan2(fareX, -fareY);
		int nx = cx + (int) Math.round(Math.sin(fa) * fr * r), ny = cy - (int) Math.round(Math.cos(fa) * fr * r);
		g.fill(nx - 1, ny - 1, nx + 2, ny + 2, 0xFFFFFFFF);
		if (merkez) {
			String ad = I18n.get("sampiyonlar.ping.tur.genel");
			g.text(f, ad, cx - f.width(ad) / 2, cy + 12, 0xFFFFFFFF, true);
		}
	}
}
