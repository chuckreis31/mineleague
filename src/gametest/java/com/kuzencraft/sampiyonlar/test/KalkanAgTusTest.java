package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.client.Gorus;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.TusKalkani;
import com.kuzencraft.sampiyonlar.client.efekt.MenzilHalkasi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.kalkan.AgDuvari;
import com.kuzencraft.sampiyonlar.mac.kalkan.KalkanAyari;
import com.kuzencraft.sampiyonlar.mac.kalkan.KalkanBildirimi;
import com.kuzencraft.sampiyonlar.mac.kalkan.KalkanKapsami;
import com.kuzencraft.sampiyonlar.network.GeriCagirPayload;
import com.kuzencraft.sampiyonlar.network.PaketSiniri;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Vadi kalkanı K2 (Ar-Ge 14 §4, §6, §7): config okuma (bilinmeyen alan, sunucu nesnesi, ekler, bozuk dosya, yoksa oluşturma);
 * gerçek bir maçta (seçimden maç sonuna) ağ duvarı (yabancı ad alanlı C2S paket susar, izinli ve modun kendi paketi geçer,
 * maç dışında ve katman kapalıyken geçer), bilgi satırı ve Xaero adil oyun / sıfırlama kodları, tuş katmanı (modun U
 * tuşundaki yabancı atama maçta basılı sayılmaz ve tıklaması tüketilir, maç dışında çalışır; çakışmayan yabancı tuş da maçta
 * susar: vanilya "Hareket" kategorisindeki takla tuşu (Combat Roll gibi) dahil; izinli modun (voicechat) tuşu çalışır). {@code -PekMod} ile gerçek mod paketinde: maçta U/N/K/B başka modun ekranını açmaz (maç dışında açtıkları
 * bilgi olarak yazılır), susturulan ad alanları konsolda.
 */
public class KalkanAgTusTest extends TestTabani {
	/** Test paketi: kimliği verilen tek örnek (gövdesiz). */
	static final class Deneme implements CustomPacketPayload {
		final Type<Deneme> tip;
		final AtomicInteger alinan = new AtomicInteger();

		Deneme(String adAlani, String yol) {
			tip = new Type<>(Identifier.fromNamespaceAndPath(adAlani, yol));
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return tip;
		}
	}

	static final Deneme YABANCI = new Deneme("kalkan_deneme", "vurus");
	static final Deneme IZINLI = new Deneme("voicechat", "kalkan_deneme");
	private static boolean kayitli;
	/**
	 * Yabancı mod atamaları (istemci iş parçacığında bir kez oluşturulur): U = modun büyü seçim tuşu, Y = boş tuş (numara 9),
	 * takla = Combat Roll gibi vanilya Hareket kategorisinde (numara 7), ses = izinli modun (voicechat) tuşu (numara 8).
	 */
	static KeyMapping yabanciU, yabanciY, yabanciTakla, izinliSes;

	private static final String ADIL = "§f§a§i§r§x§a§e§r§o";
	private static final String SIFIRLA = "§r§e§s§e§t§x§a§e§r§o";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		configOku();
		c.runOnClient(mc -> {
			if (yabanciU == null) {
				yabanciU = new KeyMapping("key.kalkan_deneme.u", InputConstants.KEY_U, KeyMapping.Category.MISC);
				yabanciY = new KeyMapping("key.kalkan_deneme.y", InputConstants.KEY_NUMPAD9, KeyMapping.Category.MISC);
				yabanciTakla = new KeyMapping("keybinds.kalkan_deneme.roll", InputConstants.KEY_NUMPAD7, KeyMapping.Category.MOVEMENT);
				izinliSes = new KeyMapping("key.voicechat.kalkan_deneme", InputConstants.KEY_NUMPAD8, KeyMapping.Category.MISC);
			}
		});
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			kaydet();
			Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
				n.yapilar = new ArrayList<>();
				VadiNoktalari.kaydet(sv, n);
			});
			String adim = gercekAd(s);
			c.waitTicks(20); // girişteki sürüm el sıkışması

			// --- 1. Maç dışı: hiçbir şey değişmez ---
			boolean korunan = s.computeOnServer(sv -> KalkanKapsami.korunuyor(oyuncu(sv).getUUID()));
			kontrol("mac disi: kalkan yok", korunan ? 1 : 0, !korunan);
			int[] p = paketler();
			kontrol("mac disi: yabanci ad alanli paket gecti, susmadi", p[0], p[0] == 1 && p[2] == 0);
			int[] t = yabanciTus();
			// Gerçek mod paketinde (-PekMod) U'daki gerçek mod (Xaero) ekran açar: vanilya ekran açılınca bütün tuşları bırakır,
			// deneme ataması ölçülemez; o zaman gerçek modun ekranı "tuş çalışıyor" kanıtıdır
			kontrol("mac disi: modun U tusundaki yabanci atama calisti (tik, basili; ya da gercek modun ekrani acildi)", t[0] * 10 + t[1],
					t[0] >= 1 && t[1] == 1 || t[3] == 1);
			Map<String, String> disaridaEkran = gercekModEkranlari(false);

			// --- 2. Maç (seçim): kalkan, bilgi satırı, harita kodu, ağ duvarı ---
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			s.runCommand("execute as " + adim + " run vadi katil mavi");
			c.waitTicks(2);
			String hata = s.computeOnServer(Mac::baslat);
			int girdi = bekle(40, sv -> KalkanKapsami.korunuyor(oyuncu(sv).getUUID()));
			kontrol("baslat: secimde kalkan altinda (" + hata + ")", girdi, hata == null && girdi >= 0 && Mac.asama() == Mac.Asama.SECIM);
			int satir = bekleIstemci(40, () -> sohbetIceren(ADIL) != null);
			String bilgi = c.computeOnClient(mc -> sohbetIceren(ADIL));
			String beklenen = Component.translatable("sampiyonlar.kalkan_bilgi.acik").getString();
			kontrol("bilgi satiri geldi, sonunda Xaero adil oyun kodu", bilgi, satir >= 0 && bilgi != null && bilgi.startsWith(beklenen));
			p = paketler();
			kontrol("macta: yabanci ad alanli paket sustu (sayildi)", p[0] * 10 + p[2], p[0] == 0 && p[2] == 1);
			kontrol("macta: izinli ad alani (voicechat) gecti", p[1], p[1] == 1);
			kontrol("macta: modun kendi paketi gecti (PaketSiniri'ne ulasti)", p[3], p[3] == 1);
			int ns = s.computeOnServer(sv -> AgDuvari.susturulan("kalkan_deneme"));
			kontrol("macta: ad alani basina sayac", ns, ns >= 1);
			// Sunucu sahibi ağ katmanını kapatırsa yabancı paket geçer
			s.runOnServer(sv -> KalkanAyari.ayarla(KalkanAyari.oku(varsayilan(), json("{\"katmanlar\":{\"ag\":false}}"))));
			p = paketler();
			kontrol("macta, ag katmani kapali: yabanci paket gecti", p[0], p[0] == 1 && p[2] == 0);
			s.runOnServer(sv -> KalkanAyari.ayarla(null));

			// --- 3. Oyun: tuş katmanı ---
			for (int i = 0; i < 400 && s.computeOnServer(sv -> Mac.asama()) != Mac.Asama.OYUN; i += 5) {
				s.runOnServer(sv -> Mac.secimSayaci(2));
				c.waitTicks(5);
			}
			c.runOnClient(mc -> mc.gui.setScreen(null));
			int aktif = bekleIstemci(100, () -> Gorus.macta() && SampiyonlarClient.modEtkin() && TusKalkani.vanilyaMi(Minecraft.getInstance().options.keyUp));
			for (int i = 0; i < 5; i++) c.waitTick();
			// dynamic_fps (gerçek mod paketi) odaksız pencerede kare çizmez: ekran görüntüsü sonsuza dek bekler
			boolean ekranAlinir = !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("dynamic_fps");
			if (ekranAlinir) c.takeScreenshot(ekranOnEki + "bilgi"); // sohbette seçimde gelen bilgi satırı
			boolean katman = c.computeOnClient(mc -> TusKalkani.susar(yabanciU, InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_U)));
			kontrol("oyunda: tus katmani etkin (yabanci U susar, vanilya taninir)", aktif, aktif >= 0 && katman);
			int yutulan0 = c.computeOnClient(mc -> TusKalkani.yutulan);
			t = yabanciTus();
			int yutulan = c.computeOnClient(mc -> TusKalkani.yutulan) - yutulan0;
			kontrol("macta: modun U tusundaki yabanci atama sustu (tik, basili, yabanci ekran; yutulan " + yutulan + ")",
					t[0] * 10 + t[1] + t[3] * 100, t[0] == 0 && t[1] == 0 && t[3] == 0 && yutulan >= 1);
			kontrol("macta: modun U tusu kendisi basili sayiliyor", t[2], t[2] == 1);
			int[] b = baskaTuslar();
			kontrol("macta: cakismayan yabanci tus (numara 9) da sustu", b[0], b[0] == 0);
			kontrol("macta: vanilya Hareket kategorisindeki takla tusu (numara 7) basili sayilmiyor", b[1], b[1] == 0);
			kontrol("macta: izinli modun (voicechat) tusu (numara 8) calisiyor", b[2], b[2] >= 1);
			c.runOnClient(TusKalkaniTestYardim::yabanciEkranKapat);
			c.waitTicks(2);
			Map<String, String> macEkrani = gercekModEkranlari(true);
			kontrol("macta: U/N/K/B baska modun ekranini acmadi " + macEkrani + " (mac disinda acilanlar: " + disaridaEkran + ")",
					macEkrani.size(), macEkrani.isEmpty());
			if (ekranAlinir) f5Ekran("macta");

			// --- 4. Maç sonu: kalkan kalkar, sıfırlama kodu, her şey eskisi gibi ---
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			s.runOnServer(Mac::iptal);
			int cikti = bekle(60, sv -> !KalkanKapsami.korunuyor(oyuncu(sv).getUUID()));
			kontrol("mac sonu: kalkan kalkti", cikti, cikti >= 0);
			int sifir = bekleIstemci(40, () -> sohbetIceren(SIFIRLA) != null);
			kontrol("mac sonu: Xaero sifirlama kodu geldi", sifir, sifir >= 0);
			c.waitTicks(5);
			p = paketler();
			kontrol("mac sonu: yabanci paket yine geciyor", p[0], p[0] == 1 && p[2] == 0);
			// Şampiyon bırakılır (maç sonunda şampiyon kalır; U büyü seçim ekranını açar, ekran açılınca vanilya bütün tuşları
			// bırakır: ölçüm bozulmasın)
			s.runCommand("execute as " + adim + " run sampiyon birak");
			int sessiz = bekleIstemci(60, () -> !SampiyonlarClient.modEtkin() && !Gorus.macta());
			t = yabanciTus();
			kontrol("mac sonu: yabanci U yine calisiyor (sessiz mod; bekleme " + sessiz + ")", t[0] * 10 + t[1], t[0] >= 1 && t[1] == 1 || t[3] == 1);
			b = baskaTuslar();
			kontrol("mac sonu: numara 9 ve takla tusu yine calisiyor", b[0] * 10 + b[1], b[0] >= 1 && b[1] == 1);
			int bildirim = s.computeOnServer(sv -> KalkanBildirimi.gonderilen);
			satir("gonderilen bilgi satiri: " + bildirim);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(3);
		}
		bitir("Kalkan ağ/tuş");
	}

	// --- Config okuma ----------------------------------------------------------------------------------------------------

	private static JsonObject json(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}

	private static JsonObject varsayilan() {
		try (var in = KalkanAyari.class.getResourceAsStream("/data/sampiyonlar/kalkan.json")) {
			return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	private void configOku() {
		KalkanAyari v = KalkanAyari.oku(varsayilan(), null);
		String temel = v.izinli("minecraft") + "/" + v.izinli("c") + "/" + v.izinli("fabric") + "/" + v.izinli("fabric-networking-api-v1")
				+ "/" + v.izinli("sampiyonlar") + "/" + v.izinli("voicechat") + "/" + v.izinli("bettercombat") + "/" + v.izinli("fabricx")
				+ "/" + v.katmanAcik("ag") + v.katmanAcik("tuslar") + v.katmanAcik("harita") + v.katmanAcik("esya");
		kontrol("varsayilan: temel izinler + voicechat, bettercombat yok, katmanlar acik", temel,
				temel.equals("true/true/true/true/true/true/false/false/truetruetruetrue"));
		kontrol("varsayilan: Xaero adil oyun ve sifirlama kodlari", v.haritaBaslangic() + " " + v.haritaBitis(),
				v.haritaBaslangic().equals(List.of(ADIL)) && v.haritaBitis().equals(List.of(SIFIRLA)));
		KalkanAyari k = KalkanAyari.oku(varsayilan(), json("""
				{"_aciklama": "x", "bilinmeyen": [1, 2], "katmanlar": {"tuslar": false, "esya": false, "_aciklama": "y", "ag": "evet"},
				 "agIzinEki": ["plasmo*", "voicechat", 5, ""], "harita": {"baslangic": ["§n§o§m§i§n§i§m§a§p"]},
				 "sunucu": {"esyaKasasi": {"tasan": true}}}"""));
		String ek = k.katmanAcik("ag") + "/" + k.katmanAcik("tuslar") + "/" + k.katmanAcik("esya") + "/" + k.izinli("plasmo_voice") + "/"
				+ k.izinListesi() + "/" + k.haritaBaslangic().size() + "/" + k.sunucu().getAsJsonObject("esyaKasasi").get("tasan");
		kontrol("config: katman kapatma, yanlis tip atlanir, izin eki (onek), kod eki, sunucu nesnesi saklanir", ek,
				ek.equals("true/false/false/true/[voicechat, emotecraft, plasmo*]/2/true"));
		try {
			Path gecici = Files.createTempDirectory("kalkan").resolve("sampiyonlar-kalkan.json");
			String h1 = KalkanAyari.yukle(gecici);
			String yazilan = Files.readString(gecici, StandardCharsets.UTF_8);
			boolean olustu = h1 == null && yazilan.contains("\"agIzinEki\"") && yazilan.contains("\"_aciklama\"") && KalkanAyari.katman("tuslar");
			Files.writeString(gecici, "{\"katmanlar\": {\"harita\": false}, \"agIzinEki\": [\"ornekmod\"]}", StandardCharsets.UTF_8);
			String h2 = KalkanAyari.yukle(gecici);
			boolean okundu = h2 == null && !KalkanAyari.katman("harita") && KalkanAyari.aktif().izinli("ornekmod");
			Files.writeString(gecici, "{bozuk", StandardCharsets.UTF_8);
			String h3 = KalkanAyari.yukle(gecici);
			boolean bozuk = h3 != null && KalkanAyari.katman("harita") && !KalkanAyari.aktif().izinli("ornekmod");
			kontrol("config dosyasi: yoksa aciklamali olusur, okunur, bozuksa varsayilan", olustu + "/" + okundu + "/" + bozuk,
					olustu && okundu && bozuk);
		} catch (java.io.IOException e) {
			kontrol("config dosyasi: gecici dosya", e.toString(), false);
		}
		KalkanAyari.ayarla(null);
	}

	// --- Ağ ---------------------------------------------------------------------------------------------------------------

	private static void kaydet() {
		if (kayitli) return;
		kayitli = true;
		for (Deneme d : List.of(YABANCI, IZINLI)) {
			PayloadTypeRegistry.serverboundPlay().register(d.tip, StreamCodec.unit(d));
			ServerPlayNetworking.registerGlobalReceiver(d.tip, (payload, ctx) -> d.alinan.incrementAndGet());
		}
	}

	/**
	 * İstemciden yabancı, izinli ve modun kendi (geri çağırma) paketini birer kez yollar.
	 * @return {yabancı alındı, izinli alındı, susturulan farkı, PaketSiniri'ne ulaşan farkı}
	 */
	private int[] paketler() {
		int y0 = YABANCI.alinan.get(), i0 = IZINLI.alinan.get(), s0 = AgDuvari.TOPLAM.get();
		int m0 = s.computeOnServer(sv -> PaketSiniri.alinan);
		c.runOnClient(mc -> {
			ClientPlayNetworking.send(YABANCI);
			ClientPlayNetworking.send(IZINLI);
			ClientPlayNetworking.send(GeriCagirPayload.INSTANCE);
		});
		for (int t = 0; t < 20 && (IZINLI.alinan.get() == i0 || s.computeOnServer(sv -> PaketSiniri.alinan) == m0); t++) c.waitTick();
		c.waitTicks(3);
		return new int[] {YABANCI.alinan.get() - y0, IZINLI.alinan.get() - i0, AgDuvari.TOPLAM.get() - s0,
				s.computeOnServer(sv -> PaketSiniri.alinan) - m0};
	}

	// --- Tuş --------------------------------------------------------------------------------------------------------------

	/**
	 * U'ya basıp bırakır; sonra basılı tutar.
	 * @return {yabancı U tıklaması, yabancı U basılı (tutarken), modun U'su basılı, başka modun ekranı açıldı (1/0)}
	 */
	private int[] yabanciTus() {
		c.runOnClient(mc -> {
			while (yabanciU.consumeClick()) {}
		});
		c.getInput().pressKey(SampiyonlarClient.BUYU_SECIM_TUSU);
		c.waitTicks(2);
		int tik = c.computeOnClient(mc -> {
			int n = 0;
			while (yabanciU.consumeClick()) n++;
			return n;
		});
		boolean yabanciEkran = c.computeOnClient(TusKalkaniTestYardim::yabanciEkranKapat);
		c.getInput().holdKey(SampiyonlarClient.BUYU_SECIM_TUSU);
		c.waitTicks(2);
		int[] basili = c.computeOnClient(mc -> new int[] {yabanciU.isDown() ? 1 : 0, SampiyonlarClient.BUYU_SECIM_TUSU.isDown() ? 1 : 0});
		c.getInput().releaseKey(SampiyonlarClient.BUYU_SECIM_TUSU);
		c.waitTicks(2);
		yabanciEkran |= c.computeOnClient(TusKalkaniTestYardim::yabanciEkranKapat);
		c.runOnClient(mc -> {
			while (yabanciU.consumeClick()) {}
		});
		c.waitTicks(2);
		return new int[] {tik, basili[0], basili[1], yabanciEkran ? 1 : 0};
	}

	/** Numara 9'a basar (Y tıklaması), numara 7'yi basılı tutar (takla basılı mı), numara 8'e basar (ses tıklaması). */
	private int[] baskaTuslar() {
		c.runOnClient(mc -> {
			while (yabanciY.consumeClick()) {}
			while (izinliSes.consumeClick()) {}
		});
		c.getInput().pressKey(InputConstants.KEY_NUMPAD9);
		c.getInput().pressKey(InputConstants.KEY_NUMPAD8);
		c.waitTicks(2);
		int[] tik = c.computeOnClient(mc -> {
			int y = 0, ses = 0;
			while (yabanciY.consumeClick()) y++;
			while (izinliSes.consumeClick()) ses++;
			return new int[] {y, ses};
		});
		c.getInput().holdKey(InputConstants.KEY_NUMPAD7);
		c.waitTicks(2);
		int takla = c.computeOnClient(mc -> yabanciTakla.isDown() ? 1 : 0);
		c.getInput().releaseKey(InputConstants.KEY_NUMPAD7);
		c.waitTicks(2);
		return new int[] {tik[0], takla, tik[1]};
	}

	/**
	 * Gerçek mod paketinde ({@code -PekMod}): modun U, N, K, B tuşlarıyla aynı tuşa bağlı başka mod atamalarını yazar, her
	 * tuşa basıp başka modun ekranı açıldı mı bakar (açılanı kapatır). Atama yoksa boş döner.
	 * @return tuş → açılan yabancı ekran sınıfı
	 */
	private Map<String, String> gercekModEkranlari(boolean macta) {
		KeyMapping[] tuslar = {SampiyonlarClient.BUYU_SECIM_TUSU, SampiyonlarClient.MOD_TUSU, SampiyonlarClient.MENZIL_TUSU,
				SampiyonlarClient.GERI_CAGIR_TUSU};
		String cakisan = c.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			for (KeyMapping k : mc.options.keyMappings) {
				if (k.getCategory() == SampiyonlarClient.KATEGORI || TusKalkani.vanilyaMi(k)) continue;
				for (KeyMapping b : tuslar) if (k.same(b)) l.add(k.getName() + "=" + k.saveString());
			}
			return String.join(", ", l);
		});
		satir((macta ? "macta" : "mac disi") + ": modun U/N/K/B tuslariyla cakisan yabanci atamalar: [" + cakisan + "]");
		Map<String, String> acilan = new TreeMap<>();
		if (cakisan.isEmpty()) return acilan;
		boolean hizli = c.computeOnClient(mc -> SampiyonlarClient.hizliAtis), halka = c.computeOnClient(mc -> MenzilHalkasi.acik);
		for (KeyMapping k : tuslar) {
			c.getInput().pressKey(k);
			c.waitTicks(4);
			String ekran = c.computeOnClient(mc -> {
				Screen e = mc.gui.screen();
				return e == null || e.getClass().getName().startsWith("com.kuzencraft.") ? null : e.getClass().getName();
			});
			if (ekran != null) acilan.put(k.saveString(), ekran);
			c.runOnClient(mc -> {
				if (mc.gui.screen() != null) mc.gui.setScreen(null);
			});
			c.waitTicks(2);
		}
		c.runOnClient(mc -> {
			SampiyonlarClient.hizliAtis = hizli;
			MenzilHalkasi.acik = halka;
		});
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.mac.GeriCagir.iptal(oyuncu(sv), ""));
		return acilan;
	}

	static final class TusKalkaniTestYardim {
		/** Açık ekranı kapatır. @return başka bir modun (com.kuzencraft dışı) ekranı açıktı */
		static boolean yabanciEkranKapat(Minecraft mc) {
			Screen e = mc.gui.screen();
			if (e == null) return false;
			mc.gui.setScreen(null);
			return !e.getClass().getName().startsWith("com.kuzencraft.");
		}
	}

	// --- Sohbet -----------------------------------------------------------------------------------------------------------

	/** İstemci sohbetinde metni içeren son satır (yoksa null). Yalnız istemci iş parçacığında. */
	private static String sohbetIceren(String parca) {
		try {
			var alan = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
			alan.setAccessible(true);
			for (Object o : (List<?>) alan.get(Minecraft.getInstance().gui.hud.getChat())) {
				String m = ((net.minecraft.client.multiplayer.chat.GuiMessage) o).content().getString();
				if (m.contains(parca)) return m;
			}
			return null;
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	private int bekleIstemci(int sinir, java.util.function.BooleanSupplier kosul) {
		for (int t = 0; t <= sinir; t++) {
			if (c.computeOnClient(mc -> kosul.getAsBoolean())) return t;
			c.waitTick();
		}
		return -1;
	}
}
