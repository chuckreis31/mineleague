package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Kimlik;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.VeriTercihiPayload;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Oyuncunun anonim maç verisi seçimi (Ar-Ge 12 §3): istemci ayarı, bütün sunucularda geçerli, varsayılan <b>açık</b>.
 * Dosya {@code config/sampiyonlar-istemci.json}. Seçim girişte ve değişince sunucuya bildirilir ({@link VeriTercihiPayload};
 * sunucu bilmediğini açık sayar). İlk kez maça girilince ({@link Gorus#macta}, başka ekran yokken) bir kez
 * {@link VeriBildirimEkrani} açılır; Esc ile kapatılırsa seçim açık kalır. Sonradan: {@code /mineleague veri ac|kapat} (sunucu
 * {@link VeriTercihiPayload} ile ister) ve maç sonu ekranındaki "Veri paylaşımı" düğmesi.
 * <p>Güven: sunucu bu ayarı kendi başına AÇAMAZ (ayar bütün sunucularda geçerli; başka bir sunucu oyuncunun kapatmasını
 * geri alamamalı). Sunucudan gelen "kapat" hemen uygulanır; "aç" isteği oyuncuya onay ekranı açar.
 */
public final class VeriPaylasimi {
	private VeriPaylasimi() {}

	/** Ayar dosyası (gson). */
	static final class Ayar {
		String _aciklama = (Kimlik.modAdi() + " istemci ayarlari. macVerisiPaylas: anonim mac verisinde senin satirin gonderilsin mi (ad/UUID yok; ")
				+ ("butun sunucularda). bildirimGosterildi: ilk mac bildirimi gosterildi mi. / " + Kimlik.modAdi() + " client settings. macVerisiPaylas: ")
				+ "include your row in the anonymous match data (no name/UUID; on every server). bildirimGosterildi: first-match notice shown.";
		boolean macVerisiPaylas = true;
		boolean bildirimGosterildi = false;
	}

	private static final String DOSYA = "sampiyonlar-istemci.json";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static Ayar ayar;
	/**
	 * Testler: ilk maç bildirimi gösterilmesin (öbür testler maçta ekran beklemesin). Test koşucusu {@code -Dsampiyonlar
	 * .veriBildirimiKapali=true} verir; bildirimi deneyen test kapatır.
	 */
	public static volatile boolean bildirimKapali = Boolean.getBoolean("sampiyonlar.veriBildirimiKapali");
	/** Testler: sunucuya kaç kez seçim bildirildi. */
	public static volatile int bildirilen;

	public static void init() {
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> bildir());
		ClientPlayNetworking.registerGlobalReceiver(VeriTercihiPayload.TYPE, (payload, context) -> sunucuIstegi(payload.paylas()));
		ClientTickEvents.END_CLIENT_TICK.register(VeriPaylasimi::tick);
		com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("VeriPaylasimi.bildirimKapali",
				() -> bildirimKapali = Boolean.getBoolean("sampiyonlar.veriBildirimiKapali"));
	}

	private static Ayar ayar() {
		if (ayar == null) ayar = oku();
		return ayar;
	}

	private static Path dosya() {
		return FabricLoader.getInstance().getConfigDir().resolve(DOSYA);
	}

	private static Ayar oku() {
		Path d = dosya();
		try {
			if (Files.exists(d)) {
				Ayar a = GSON.fromJson(Files.readString(d, StandardCharsets.UTF_8), Ayar.class);
				if (a != null) return a;
			}
		} catch (IOException | RuntimeException e) {
			Sampiyonlar.LOGGER.warn("{} okunamadı; varsayılan (maç verisi paylaşımı açık)", DOSYA, e);
		}
		return new Ayar();
	}

	private static void kaydet() {
		try {
			Path d = dosya();
			Files.createDirectories(d.getParent());
			Files.writeString(d, GSON.toJson(ayar()), StandardCharsets.UTF_8);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.warn("{} yazılamadı", DOSYA, e);
		}
	}

	/** Oyuncu maç verisini paylaşıyor mu (varsayılan açık). */
	public static boolean paylas() {
		return ayar().macVerisiPaylas;
	}

	/** Seçimi değiştirir, saklar ve (bağlıysa) sunucuya bildirir. */
	public static void ayarla(boolean paylas) {
		ayar().macVerisiPaylas = paylas;
		kaydet();
		bildir();
	}

	/**
	 * Sunucunun seçim isteği ({@code /mineleague veri ac|kapat}): kapatma hemen uygulanır; açma yalnız oyuncu onay ekranında
	 * "Evet" derse (kötü niyetli bir sunucu oyuncunun bütün sunucularda geçerli kapatmasını geri alamasın).
	 */
	static void sunucuIstegi(boolean paylas) {
		if (!paylas) {
			ayarla(false);
			return;
		}
		if (paylas()) {
			bildir(); // zaten açık: sunucunun bildiği seçimi tazele
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		net.minecraft.client.gui.screens.Screen onceki = mc.gui.screen();
		mc.gui.setScreen(new OnayEkrani(evet -> {
			if (evet) ayarla(true);
			else bildir();
			mc.gui.setScreen(onceki);
		}));
	}

	/** Sunucunun "aç" isteğinin onay ekranı. */
	public static final class OnayEkrani extends net.minecraft.client.gui.screens.ConfirmScreen {
		OnayEkrani(it.unimi.dsi.fastutil.booleans.BooleanConsumer cevap) {
			super(cevap, net.minecraft.network.chat.Component.translatable("sampiyonlar.veri.onay_baslik"),
					net.minecraft.network.chat.Component.translatable("sampiyonlar.veri.onay_metin"));
		}

		/** Testler: düğmeye basmış gibi cevap ver. */
		public void cevapla(boolean evet) {
			callback.accept(evet);
		}
	}

	/** Seçimi sunucuya bildirir (sessiz mod: sunucuda mod yoksa hiçbir şey gitmez). */
	static void bildir() {
		if (!ClientPlayNetworking.canSend(VeriTercihiPayload.TYPE)) return;
		ClientPlayNetworking.send(new VeriTercihiPayload(paylas()));
		bildirilen++;
	}

	/** İlk maç: bir kez bildirim ekranı (başka ekran açıksa kapanınca). */
	private static void tick(Minecraft mc) {
		if (bildirimKapali || mc.player == null || mc.gui.screen() != null || !Gorus.macta()) return;
		if (ayar().bildirimGosterildi) return;
		ayar().bildirimGosterildi = true;
		kaydet();
		mc.gui.setScreen(new VeriBildirimEkrani());
	}

	/** Testler: bildirim yeniden gösterilsin (gösterildi bayrağı silinir) ve seçim verilen değer. */
	public static void testSifirla(boolean paylas, boolean gosterildi) {
		ayar().macVerisiPaylas = paylas;
		ayar().bildirimGosterildi = gosterildi;
		kaydet();
	}

	/** Testler: ilk maç bildirimi gösterildi mi. */
	public static boolean bildirimGosterildi() {
		return ayar().bildirimGosterildi;
	}
}
