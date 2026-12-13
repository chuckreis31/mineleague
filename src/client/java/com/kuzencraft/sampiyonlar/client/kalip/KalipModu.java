package com.kuzencraft.sampiyonlar.client.kalip;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.TusOku;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.kuzencraft.sampiyonlar.network.KalipAcPayload;
import com.kuzencraft.sampiyonlar.network.KalipOnayPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Vadi'yi gerçek dünyaya yerleştirmenin istemci <b>kalıp</b> (önizleme) modu (Ar-Ge 13 §3, aşama C). Sunucu op'un
 * {@code /vadi yerlestir} komutuna {@link KalipAcPayload}{@code (true)} yollar; kalıp bakılan yere, zemine oturan bir çerçeve
 * olarak görünür ({@link KalipCizimi}, {@link KalipHud}). Kalıbın merkezi bakılan noktadır: köken = merkez − yerel alan merkezi,
 * {@code ky = zemin − haritanın zemini}. Varsayılan zemin alanın ortanca yüksekliği ({@link KalipOlcumu}; yüklü yer yoksa bakılan nokta).
 * <p>Kontroller (yalnız kalıp açıkken; kapalıyken hiçbir tuş yutulmaz, paket gitmez = sessiz mod):
 * bakış kaydırır, tekerlek/PageUp/PageDown zemin ±1 (Shift ile ±5), R ya da sol tık dondurur/çözer, Enter ya da sağ tık
 * {@link KalipOnayPayload}{@code (koken)} yollar, Backspace ya da Esc iptal eder. Onaydan sonra kalıp donuk kalır ("son onay
 * sohbette"): sunucu {@code KalipAcPayload(false)} yollayınca, iptal tuşuyla ya da {@link #GONDERILDI_SURESI} sonra kapanır.
 * Kapanır: {@code KalipAcPayload(false)}, çıkış/yeni bağlantı ({@code IstemciDurumu}), ölüm, boyut değişimi.
 */
public final class KalipModu {
	public enum Durum { KAPALI, ACIK, GONDERILDI }

	/** Onaydan sonra sunucudan haber gelmezse kalıp bu kadar tick sonra kendiliğinden kapanır (1 dk). */
	static final int GONDERILDI_SURESI = 1200;
	/** Bakış ışınının menzili ve ışın bir şeye çarpmazsa kalıp merkezinin öndeki uzaklığı (blok). */
	public static final double ISIN = 512, ONDE = 120;
	/** Ölçüm en sık bu kadar tick'te bir yenilenir (kalıp kayarken). */
	private static final int OLCUM_ARALIGI = 4;

	public static final KeyMapping ONAY_TUSU = tus("kalip_onay", InputConstants.KEY_RETURN);
	public static final KeyMapping IPTAL_TUSU = tus("kalip_iptal", InputConstants.KEY_BACKSPACE);
	public static final KeyMapping DONDUR_TUSU = tus("kalip_dondur", InputConstants.KEY_R);
	public static final KeyMapping YUKARI_TUSU = tus("kalip_yukari", InputConstants.KEY_PAGEUP);
	public static final KeyMapping ASAGI_TUSU = tus("kalip_asagi", InputConstants.KEY_PAGEDOWN);
	private static final KeyMapping[] TUSLAR = {ONAY_TUSU, IPTAL_TUSU, DONDUR_TUSU, YUKARI_TUSU, ASAGI_TUSU};

	static Durum durum = Durum.KAPALI;
	private static @Nullable ClientLevel seviye;
	static boolean donuk;
	/** Kullanıcının tekerlekle verdiği zemin farkı (otomatik zemine eklenir). */
	static int yFarki;
	/** Donukken kullanılan otomatik zemin (donma anındaki). */
	private static int donukOtomatik;
	/** Kalıbın merkezi (dünya blok x, z) ve bakılan noktanın yüksekliği (yüklü yer yoksa zemin). */
	static int mx, mz, bakilanY;
	static @Nullable KalipOlcumu olcum;
	private static int olcumX = Integer.MIN_VALUE, olcumZ, olcumYasi;
	private static int gonderildiYasi;
	/** Esc duraklatma ekranını açtı: bir sonraki tick'te kapatılıp kalıp iptal edilir. */
	private static boolean escIptal;
	private static double tekerlekBirikimi;

	/** Testler için: gönderilen onay paketi sayısı ve son köken. */
	public static volatile int gonderilen;
	public static volatile @Nullable BlockPos sonGonderilen;

	private KalipModu() {}

	private static KeyMapping tus(String ad, int varsayilan) {
		return new KeyMapping("key.sampiyonlar." + ad, varsayilan, SampiyonlarClient.KATEGORI);
	}

	public static void init() {
		for (KeyMapping k : TUSLAR) KeyMappingHelper.registerKeyMapping(k);
		ClientPlayNetworking.registerGlobalReceiver(KalipAcPayload.TYPE, (p, ctx) -> {
			if (p.ac()) ac(p.harita().isEmpty() ? null : p.harita());
			else kapat();
		});
		ClientTickEvents.START_CLIENT_TICK.register(KalipModu::fareTick);
		ClientTickEvents.END_CLIENT_TICK.register(KalipModu::tick);
		ScreenEvents.AFTER_INIT.register((mc, ekran, w, h) -> {
			if (durum == Durum.ACIK && ekran instanceof PauseScreen) escIptal = true;
		});
		KalipCizimi.init();
		HudElementRegistry.addLast(Sampiyonlar.id("kalip_hud"), new KalipHud());
	}

	// --- Durum -----------------------------------------------------------------------------------------------------

	public static Durum durum() {
		return durum;
	}

	/** Kalıp görünüyor mu (açık ya da onay gönderilmiş)? */
	public static boolean gorunur() {
		return durum != Durum.KAPALI;
	}

	public static boolean donuk() {
		return donuk;
	}

	/** Testler için: kalıbın merkezi (dünya x, z), bilgi panelinin metni, son karede çizilen dörtgen, son ölçüm. */
	public static int[] merkez() {
		return new int[] {mx, mz};
	}

	public static String hudMetni() {
		return gorunur() ? KalipHud.metin() : "";
	}

	public static int cizilenDortgen() {
		return KalipCizimi.sonDortgen;
	}

	public static @Nullable KalipOlcumu olcum() {
		return olcum;
	}

	/** Kalıbın haritası (sunucunun seçili haritası, {@code KalipAcPayload#harita}; null = varsayılan). */
	private static String harita;

	/** Kalıbın haritasının tanımı (çerçeve, zemin, maske, işaretler). */
	public static com.kuzencraft.sampiyonlar.mac.HaritaTanimi tanim() {
		return com.kuzencraft.sampiyonlar.mac.HaritaTanimi.al(harita);
	}

	/** Kalıbın yerel çerçevesi. */
	public static BoundingBox yerelAlan() {
		return tanim().cerceve();
	}

	static int yerelZemin() {
		return tanim().zemin();
	}

	/** Varsayılan haritanın kalıbını açar. */
	public static void ac() {
		ac(null);
	}

	/** Kalıp modunu açar (sunucudan {@code KalipAcPayload(true)}); açıksa baştan başlatır. */
	public static void ac(String haritaKimligi) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		harita = VadiYerlesimi.kimlik(haritaKimligi);
		durum = Durum.ACIK;
		seviye = mc.level;
		donuk = false;
		yFarki = 0;
		olcum = null;
		olcumX = Integer.MIN_VALUE;
		escIptal = false;
		// Komutu yollayan Enter hâlâ basılıysa onay sayılmasın
		for (KeyMapping k : TUSLAR) TusOku.basiliSay(k);
		hedefle(mc);
		olcumuGuncelle(mc, true);
	}

	/** Kalıbı kapatır (iz bırakmaz). Bağlantı kesilince/yeni bağlantıda da çağrılır ({@code IstemciDurumu}). */
	public static void kapat() {
		durum = Durum.KAPALI;
		seviye = null;
		donuk = false;
		yFarki = 0;
		olcum = null;
		olcumX = Integer.MIN_VALUE;
		escIptal = false;
		KalipCizimi.sonDortgen = 0;
	}

	/** Oyuncu iptal etti: kapat + eylem çubuğunda kısa bilgi. */
	public static void iptal() {
		if (durum == Durum.KAPALI) return;
		kapat();
		LocalPlayer p = Minecraft.getInstance().player;
		if (p != null) p.sendOverlayMessage(Component.translatable("sampiyonlar.kalip.iptal_edildi"));
	}

	/** Onay: köken sunucuya gider, kalıp donuk kalır (son onay sohbette). */
	public static void onayla() {
		if (durum != Durum.ACIK) return;
		BlockPos k = koken();
		if (!ClientPlayNetworking.canSend(KalipOnayPayload.TYPE)) {
			kapat(); // sunucuda mod yok: kalıbın anlamı kalmadı
			return;
		}
		ClientPlayNetworking.send(new KalipOnayPayload(k));
		gonderilen++;
		sonGonderilen = k;
		durum = Durum.GONDERILDI;
		dondur(true);
		gonderildiYasi = 0;
	}

	public static void dondurDegistir() {
		if (durum == Durum.ACIK) dondur(!donuk);
	}

	/** Donunca otomatik zemin o anki değerinde kalır (parçalar yüklendikçe ortanca değişse de kalıp oynamaz). */
	private static void dondur(boolean d) {
		if (d && !donuk) donukOtomatik = otomatikZemin();
		donuk = d;
	}

	/** Zemini {@code fark} blok kaydırır (alan dünyanın dikey sınırına sığacak kadar). */
	public static void zeminKaydir(int fark) {
		if (durum != Durum.ACIK || fark == 0) return;
		yFarki += fark;
		int z = zemin(), sinirli = sinirla(z);
		yFarki += sinirli - z;
	}

	// --- Geometri ----------------------------------------------------------------------------------------------------

	/** Otomatik zemin (ortanca yükseklik; yüklü yer yoksa bakılan nokta). */
	static int otomatikZemin() {
		if (donuk) return donukOtomatik;
		KalipOlcumu o = olcum;
		return o != null && o.yuklu > 0 ? o.ortancaZemin : bakilanY;
	}

	/** Seçili zemin (ayak hizası): haritanın yerel zemin yüksekliği buraya oturur. */
	public static int zemin() {
		return otomatikZemin() + yFarki;
	}

	/** Yerel (0,0,0)'ın dünyadaki yeri = {@link KalipOnayPayload#koken()}. */
	public static BlockPos koken() {
		return new BlockPos(mx - VadiSemasi.merkezX(), zemin() - yerelZemin(), mz - VadiSemasi.merkezZ());
	}

	/** Alanın dünyadaki kutusu. */
	public static BoundingBox alan() {
		BlockPos k = koken();
		return yerelAlan().moved(k.getX(), k.getY(), k.getZ());
	}

	/** Zemini, alan dünyanın dikey sınırına sığacak biçimde sınırlar. */
	private static int sinirla(int z) {
		ClientLevel l = Minecraft.getInstance().level;
		if (l == null) return z;
		BoundingBox a = yerelAlan();
		int alt = l.getMinY() - a.minY() + yerelZemin();
		int ust = l.getMaxY() - a.maxY() + yerelZemin();
		return Mth.clamp(z, alt, ust);
	}

	// --- Tick --------------------------------------------------------------------------------------------------------

	/** Tekerlek ({@code mixin/MouseHandlerMixin}): kalıp açıksa zemini kaydırır ve vanilyaya bırakmaz. */
	public static boolean tekerlek(double y) {
		Minecraft mc = Minecraft.getInstance();
		if (durum != Durum.ACIK || mc.player == null || mc.gui.screen() != null) return false;
		// Dokunmatik yüzeyin küçük adımları birikir (fare tekerleğinde her çentik ±1)
		if (Math.signum(y) != Math.signum(tekerlekBirikimi)) tekerlekBirikimi = 0;
		tekerlekBirikimi += y;
		int adim = (int) tekerlekBirikimi;
		tekerlekBirikimi -= adim;
		zeminKaydir(adim * (mc.hasShiftDown() ? 5 : 1));
		return true;
	}

	/**
	 * Tick başı (vanilya tuşları işlemeden önce): kalıp açıkken sol/sağ tık kalıbındır (blok kırma/kullanma olmasın).
	 * Basılı kalan tıklar bırakılmış sayılır: basılı tutunca sürekli kırma/kullanma da başlamasın.
	 */
	private static void fareTick(Minecraft mc) {
		if (escIptal) {
			escIptal = false;
			if (mc.gui.screen() instanceof PauseScreen) mc.gui.setScreen(null);
			iptal();
			return;
		}
		if (durum != Durum.ACIK || mc.player == null || mc.gui.screen() != null) return;
		var o = mc.options;
		int sol = 0, sag = 0;
		while (o.keyAttack.consumeClick()) sol++;
		while (o.keyUse.consumeClick()) sag++;
		o.keyAttack.setDown(false);
		o.keyUse.setDown(false);
		if (sol > 0) dondurDegistir();
		if (sag > 0) onayla();
	}

	private static void tick(Minecraft mc) {
		// Tuş kenarları her tick güncel kalsın (kapı kapalıyken de: açıldığı an basılı duran tuş yeni basış sayılmasın).
		// Ekran açıkken basılı sayılır: sohbeti Enter ile gönderince kalıp onaylanmasın.
		int[] b = new int[TUSLAR.length];
		for (int i = 0; i < TUSLAR.length; i++) {
			b[i] = TusOku.basis(TUSLAR[i]);
			if (mc.gui.screen() != null) TusOku.basiliSay(TUSLAR[i]);
		}
		if (durum == Durum.KAPALI) return;
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.level != seviye || !p.isAlive()) {
			kapat();
			return;
		}
		if (durum == Durum.GONDERILDI) {
			if (++gonderildiYasi > GONDERILDI_SURESI || b[1] > 0) kapat();
			return;
		}
		if (mc.gui.screen() != null) return;
		if (b[1] > 0) {
			iptal();
			return;
		}
		if (b[2] > 0) dondurDegistir();
		int adim = mc.hasShiftDown() ? 5 : 1;
		if (b[3] > 0) zeminKaydir(adim);
		if (b[4] > 0) zeminKaydir(-adim);
		if (!donuk) hedefle(mc);
		olcumuGuncelle(mc, false);
		if (b[0] > 0) onayla();
	}

	/** Bakılan noktaya merkezle (ışın çarpmazsa öndeki {@link #ONDE} blok). */
	static void hedefle(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null) return;
		float kesir = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		HitResult hr = p.pick(ISIN, kesir, true);
		Vec3 nokta;
		if (hr instanceof BlockHitResult bh && hr.getType() == HitResult.Type.BLOCK) {
			nokta = hr.getLocation();
			bakilanY = bh.getBlockPos().getY() + 1;
		} else {
			Vec3 bakis = p.getViewVector(kesir);
			Vec3 yatay = new Vec3(bakis.x, 0, bakis.z);
			yatay = yatay.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : yatay.normalize();
			nokta = p.getEyePosition(kesir).add(yatay.scale(ONDE));
			int x = Mth.floor(nokta.x), z = Mth.floor(nokta.z);
			int y = mc.level == null ? Integer.MIN_VALUE : KalipOlcumu.yuzey(mc.level, x, z);
			bakilanY = y != Integer.MIN_VALUE ? y : Mth.floor(p.getY());
		}
		mx = Mth.floor(nokta.x);
		mz = Mth.floor(nokta.z);
	}

	/** Kalıp kaydıysa (ya da parçalar yüklendikçe ara ara) araziyi yeniden ölçer. */
	private static void olcumuGuncelle(Minecraft mc, boolean hemen) {
		if (mc.level == null) return;
		olcumYasi++;
		boolean kaydi = mx != olcumX || mz != olcumZ;
		if (!hemen && !(kaydi && olcumYasi >= OLCUM_ARALIGI) && olcumYasi < 40) return;
		BlockPos k = new BlockPos(mx - VadiSemasi.merkezX(), 0, mz - VadiSemasi.merkezZ());
		olcum = KalipOlcumu.olc(mc.level, yerelAlan().moved(k.getX(), 0, k.getZ()), k); // yalnız maske
		olcumX = mx;
		olcumZ = mz;
		olcumYasi = 0;
		yFarki += sinirla(zemin()) - zemin();
	}
}
