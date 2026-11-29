package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Kimlik;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.client.GizlilikEkrani;
import com.kuzencraft.sampiyonlar.client.MacSonuEkrani;
import com.kuzencraft.sampiyonlar.client.VeriBildirimEkrani;
import com.kuzencraft.sampiyonlar.client.VeriPaylasimi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacVerisi;
import com.kuzencraft.sampiyonlar.mac.UzakGonderici;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.VeriTercihiPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Anonim maç verisi (Ar-Ge 12 §6 sözleşmesi). Saf dönüşüm ({@link MacVerisi#donustur}): gövdede ad/UUID/UUID özeti yok,
 * paylaşmayanın satırı çıkıyor ({@code insanSayisi} sayıyor), olaylardaki UUID'ler şampiyon kimliği, §6 dışı alan yok
 * (kiran, olduren epikte, macId), alan adları ve aralıklar (doğrulayıcı tersine çevrilmiş gövdeleri reddediyor), kısa /
 * yarıda kalan / insansız / paylaşansız maç gönderilmiyor, 400 olay ve 32768 bayt sınırı. Gerçek maç (nexus yıkılarak):
 * ilk maçta bildirim ekranı bir kez (Gizlilik → maç verisi bölümü → geri, Kapat), {@code /mineleague veri ac|kapat} ve
 * İngilizce {@code /mineleague data on|off} istemci ayarına yazıyor, sunucu kapalıyken ağ çağrısı 0, açıkken yerel sahte
 * alıcıya tek gövde (gerçek ağ yok), maç sonu ekranındaki "Veri paylaşımı" düğmesi. Gövde örneği
 * {@code mac-verisi-ornek.json} (alıcının doğrulayıcısıyla elle denetlemek için).
 * Görüntüler: veri-bildirim, veri-gizlilik, veri-mac-sonu.
 */
@Katman(Katman.HIZLI)
public class VeriTest extends TestTabani {
	private static final Pattern KIMLIK = Pattern.compile("[0-9a-f]{32}|[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", Pattern.CASE_INSENSITIVE);
	private final List<String> gelen = Collections.synchronizedList(new ArrayList<>());

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		donusumDenetle();
		com.sun.net.httpserver.HttpServer alici = null;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			alici = sahteAlici();
			UzakGonderici.testGomuluAdres("http://127.0.0.1:" + alici.getAddress().getPort() + "/mac");
			gercekMac();
		} catch (java.io.IOException e) {
			kontrol("sahte alici kurulamadi: " + e, 0, false);
		} finally {
			UzakGonderici.testGomuluAdres("");
			if (alici != null) alici.stop(0);
			c.runOnClient(mc -> VeriPaylasimi.testSifirla(true, true)); // sonraki testlerde (ve elle denemede) ekran çıkmasın
		}
		bitir("Maç verisi");
	}

	// --- Saf dönüşüm --------------------------------------------------------------------------------------------

	private static final String A = "11111111-2222-3333-4444-555555555555", B = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
			C = "99999999-8888-7777-6666-555555555555";
	private static final String NO = "0123456789abcdef";
	private static final LocalDate GUN = LocalDate.of(2026, 11, 20);

	/** MacKaydi.olustur(server, UUID::toString, false) biçiminde örnek yerel kayıt. */
	private static JsonObject kayit(int sureSn, boolean botVar, boolean insanVar) {
		JsonObject k = new JsonObject();
		k.addProperty("bicim", 1);
		k.addProperty("modSurumu", "0.56.0");
		k.addProperty("mcSurumu", "26.3");
		k.addProperty("baslangic", "2026-11-20T18:00:00Z");
		k.addProperty("bitis", "2026-11-20T18:36:00Z");
		k.addProperty("sureSn", sureSn);
		k.addProperty("kazanan", "mavi");
		k.addProperty("macId", "2026-11-20_1836");
		JsonObject t = new JsonObject();
		for (String ad : List.of("mavi", "kirmizi")) {
			JsonObject o = new JsonObject();
			for (String a : List.of("oldurme", "kule", "inhibitor", "ejder", "baron")) o.addProperty(a, 2);
			t.add(ad, o);
		}
		k.add("takimlar", t);
		JsonArray oy = new JsonArray();
		if (insanVar) {
			oy.add(satir(A, "Ahmet", false, "mavi", "kasif"));
			oy.add(satir(B, "Bora", false, "kirmizi", "tas_dev"));
		}
		if (botVar) oy.add(satir(C, "Bot_1", true, "kirmizi", "gece_avcisi"));
		k.add("oyuncular", oy);
		JsonArray ol = new JsonArray();
		ol.add(olay(120, "kule", "mavi", "yapi", "dis", "koridor", "ust", "kiran", A));
		ol.add(olay(300, "epik", "kirmizi", "canavar", "ejder:alev", "olduren", B));
		JsonObject o = olay(400, "oldurme", "mavi", "olen", B, "olduren", A);
		o.addProperty("asist", 2);
		ol.add(o);
		JsonObject y = olay(500, "oldurme", null, "olen", insanVar ? A : C);
		y.addProperty("asist", 0);
		ol.add(y);
		ol.add(olay(900, "kule", "mavi", "yapi", "nexus_kule"));
		k.add("olaylar", ol);
		return k;
	}

	private static JsonObject satir(String uuid, String ad, boolean bot, String takim, String sampiyon) {
		JsonObject o = new JsonObject();
		o.addProperty("uuid", uuid);
		o.addProperty("ad", ad);
		o.addProperty("bot", bot);
		if (bot) o.addProperty("botZorluk", "orta");
		o.addProperty("cevrimici", true);
		o.addProperty("takim", takim);
		o.addProperty("kazandi", "mavi".equals(takim));
		o.addProperty("sampiyon", sampiyon);
		o.addProperty("rol", "orta");
		o.addProperty("seviye", 14);
		for (String a : List.of("oldurme", "olum", "asist", "minyon", "altin", "sampiyonHasari", "alinanHasar", "iyilestirme", "totemKoyulan", "totemKirilan")) {
			o.addProperty(a, 7);
		}
		JsonArray e = new JsonArray();
		for (String id : List.of("uzun_kilic", "", "", "minecraft:diamond_sword", "", "", "")) e.add(id);
		o.add("esyalar", e);
		o.addProperty("runler", "fatih,zafer,efsane_hiz,son_direnis,ikinci_nefes,asiri_buyume,adaptif,adaptif,can_olcekli");
		o.addProperty("runOneri", false);
		JsonArray b = new JsonArray();
		b.add("isinlanma");
		b.add("sicrama");
		o.add("buyuler", b);
		return o;
	}

	private static JsonObject olay(int sn, String tur, String takim, String... kv) {
		JsonObject o = new JsonObject();
		o.addProperty("sn", sn);
		o.addProperty("tur", tur);
		if (takim != null) o.addProperty("takim", takim);
		for (int i = 0; i + 1 < kv.length; i += 2) o.addProperty(kv[i], kv[i + 1]);
		return o;
	}

	private void donusumDenetle() {
		// A paylaşır, B paylaşmaz, C bot
		MacVerisi.Sonuc r = MacVerisi.donustur(kayit(2167, true, true), u -> !u.equals(B), true, NO, GUN);
		JsonObject v = r.veri();
		kontrol("tam mac gonderilir (neden: " + r.neden() + ")", 0, v != null);
		if (v == null) return;
		String metin = v.toString();
		try { // alıcının doğrulayıcısıyla elle denetlemek için (botlu, olaylı tam örnek; gönderilen biçim: null'lar yazılır)
			JsonObject g = new JsonObject();
			g.addProperty("tur", "mac");
			g.add("veri", v);
			Files.writeString(FabricLoader.getInstance().getGameDir().resolve("mac-verisi-ornek-tam.json"),
					new com.google.gson.GsonBuilder().serializeNulls().disableHtmlEscaping().create().toJson(g));
		} catch (java.io.IOException e) {
			satir("ornek yazilamadi: " + e);
		}
		kontrol("dogrulayici: gecerli", String.valueOf(MacVerisi.dogrula(v)), MacVerisi.dogrula(v) == null);
		kontrol("veri alanlari tam §6", v.keySet(), v.keySet().equals(MacVerisi.VERI_ALANLARI));
		JsonArray oy = v.getAsJsonArray("oyuncular");
		boolean satirlar = oy.size() == 2 && oy.get(0).getAsJsonObject().get("sampiyon").getAsString().equals("kasif")
				&& oy.get(1).getAsJsonObject().get("sampiyon").getAsString().equals("gece_avcisi");
		kontrol("paylasmayanin satiri yok (2 satir: kasif + bot), insanSayisi 2, bot 1, zorluk orta", oy.size(),
				satirlar && v.get("insanSayisi").getAsInt() == 2 && v.get("botSayisi").getAsInt() == 1 && "orta".equals(v.get("botZorluk").getAsString()));
		boolean alanlar = true;
		for (JsonElement e : oy) alanlar &= e.getAsJsonObject().keySet().equals(MacVerisi.OYUNCU_ALANLARI);
		kontrol("oyuncu satiri alanlari tam §6 (uuid/ad yok)", 0, alanlar);
		boolean kimliksiz = !metin.contains(A) && !metin.contains(B) && !metin.contains(C) && !metin.contains("Ahmet") && !metin.contains("Bora")
				&& !metin.contains("Bot_1") && !metin.contains("\"uuid\"") && !metin.contains("\"ad\"") && !metin.contains("macId")
				&& !metin.contains("baslangic") && !metin.contains("bitis") && !KIMLIK.matcher(metin).find();
		kontrol("govdede ad, UUID, UUID benzeri, macId, saat yok", 0, kimliksiz);
		JsonArray ol = v.getAsJsonArray("olaylar");
		JsonObject kule = ol.get(0).getAsJsonObject(), epik = ol.get(1).getAsJsonObject(), old = ol.get(2).getAsJsonObject(),
				yurutme = ol.get(3).getAsJsonObject(), nexusKule = ol.get(4).getAsJsonObject();
		kontrol("kule: kiran yok, yapi/koridor", kule.keySet(), kule.keySet().equals(Set.of("sn", "tur", "takim", "yapi", "koridor"))
				&& "ust".equals(kule.get("koridor").getAsString()) && nexusKule.get("koridor").isJsonNull());
		kontrol("epik: ejder:alev -> ejder_alev, olduren yok", epik.toString(), "ejder_alev".equals(epik.get("canavar").getAsString())
				&& epik.keySet().equals(Set.of("sn", "tur", "takim", "canavar")));
		kontrol("oldurme: UUID -> sampiyon (paylasmayaninki de)", old.toString(), "tas_dev".equals(old.get("olen").getAsString())
				&& "kasif".equals(old.get("olduren").getAsString()) && old.get("asist").getAsInt() == 2);
		kontrol("yurutme: takim ve olduren null", yurutme.toString(), yurutme.get("takim").isJsonNull() && yurutme.get("olduren").isJsonNull());
		JsonObject s0 = oy.get(0).getAsJsonObject();
		kontrol("esyalar: bos yuva yok, ad alani atildi", s0.get("esyalar").toString(), s0.getAsJsonArray("esyalar").size() == 2
				&& "diamond_sword".equals(s0.getAsJsonArray("esyalar").get(1).getAsString()));
		kontrol("gun ve sunucu", v.get("gun").getAsString(), "2026-11-20".equals(v.get("gun").getAsString()) && NO.equals(v.get("sunucu").getAsString()));

		// Gönderilmeyenler
		kontrol("kisa mac (299 sn) gonderilmez", String.valueOf(MacVerisi.donustur(kayit(299, true, true), u -> true, true, NO, GUN).neden()),
				"kisa".equals(MacVerisi.donustur(kayit(299, true, true), u -> true, true, NO, GUN).neden()));
		kontrol("300 sn gonderilir", 0, MacVerisi.donustur(kayit(300, true, true), u -> true, true, NO, GUN).veri() != null);
		kontrol("yarida kalan (nexus yikilmadan) gonderilmez", 0, "yarida".equals(MacVerisi.donustur(kayit(2000, true, true), u -> true, false, NO, GUN).neden()));
		kontrol("insansiz mac gonderilmez", 0, "insansiz".equals(MacVerisi.donustur(kayit(2000, true, false), u -> true, true, NO, GUN).neden()));
		kontrol("paylasan insan yoksa gonderilmez", 0, "paylasan_yok".equals(MacVerisi.donustur(kayit(2000, true, true), u -> false, true, NO, GUN).neden()));
		JsonObject botsuz = MacVerisi.donustur(kayit(2000, false, true), u -> true, true, NO, GUN).veri();
		kontrol("bot yoksa botZorluk null", 0, botsuz != null && botsuz.get("botZorluk").isJsonNull() && botsuz.get("botSayisi").getAsInt() == 0
				&& MacVerisi.dogrula(botsuz) == null);

		// Doğrulayıcı (alıcının kuralları) bozuk gövdeleri reddeder
		List<String> red = new ArrayList<>();
		red.add(bozuk(v, x -> x.addProperty("sureSn", 299)));
		red.add(bozuk(v, x -> x.addProperty("macId", "2026-11-20_1836")));
		red.add(bozuk(v, x -> x.getAsJsonArray("oyuncular").get(0).getAsJsonObject().addProperty("ad", "Ahmet")));
		red.add(bozuk(v, x -> x.getAsJsonArray("olaylar").get(0).getAsJsonObject().addProperty("kiran", A)));
		red.add(bozuk(v, x -> x.add("botZorluk", com.google.gson.JsonNull.INSTANCE)));
		red.add(bozuk(v, x -> x.getAsJsonArray("oyuncular").get(0).getAsJsonObject().addProperty("runler", "0123456789abcdef0123456789abcdef")));
		red.add(bozuk(v, x -> x.addProperty("sunucu", "XYZ")));
		red.add(bozuk(v, x -> x.getAsJsonArray("oyuncular").get(0).getAsJsonObject().addProperty("seviye", 31)));
		red.add(bozuk(v, x -> x.getAsJsonArray("olaylar").get(1).getAsJsonObject().addProperty("canavar", "ejder:alev")));
		kontrol("dogrulayici bozuk gövdeleri reddeder " + red, red.size(), red.stream().noneMatch(x -> x == null));

		// 400 olay ve bayt sınırı
		JsonObject cok = kayit(2000, true, true);
		JsonArray ol2 = cok.getAsJsonArray("olaylar");
		for (int i = 0; i < 600; i++) {
			JsonObject o = olay(600 + i, "oldurme", "mavi", "olen", B, "olduren", A);
			o.addProperty("asist", 1);
			ol2.add(o);
		}
		JsonObject kirpik = MacVerisi.donustur(cok, u -> true, true, NO, GUN).veri();
		boolean yapiKaldi = kirpik != null && kirpik.getAsJsonArray("olaylar").asList().stream().anyMatch(e -> "nexus_kule".equals(
				e.getAsJsonObject().has("yapi") ? e.getAsJsonObject().get("yapi").getAsString() : ""));
		// 400 olay sınırı, sonra bayt sınırı (bu örnekte ~360 olayda 32768 bayta iner): ikisinde de önce sondaki öldürmeler gider
		kontrol("600+ olay: <=400 ve 32768 bayt altina kirpildi (once oldurme), yapi olayi kaldi", kirpik == null ? -1 : kirpik.getAsJsonArray("olaylar").size(),
				kirpik != null && kirpik.getAsJsonArray("olaylar").size() <= 400 && kirpik.getAsJsonArray("olaylar").size() > 300 && yapiKaldi
						&& MacVerisi.dogrula(kirpik) == null
						&& kirpik.toString().getBytes(StandardCharsets.UTF_8).length < MacVerisi.GOVDE_SINIRI);
	}

	/** Gövdenin kopyasını bozar; doğrulayıcının hatası (null = kabul etti, yanlış). */
	private static String bozuk(JsonObject v, java.util.function.Consumer<JsonObject> boz) {
		JsonObject k = v.deepCopy();
		boz.accept(k);
		return MacVerisi.dogrula(k);
	}

	// --- Gerçek maç ------------------------------------------------------------------------------------------------

	private void gercekMac() {
		String uuid = s.computeOnServer(sv -> oyuncu(sv).getUUID().toString());
		String ad = s.computeOnServer(sv -> oyuncu(sv).getGameProfile().name());
		c.runOnClient(mc -> {
			VeriPaylasimi.testSifirla(true, false); // ilk maç: bildirim gösterilmedi
			VeriPaylasimi.bildirimKapali = false;
		});
		kontrol("bilinmeyen oyuncu acik sayilir", 0, (boolean) s.computeOnServer(sv -> MacVerisi.paylasiyor(UUID.randomUUID())));

		com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = true;
		s.runOnServer(sv -> {
			VadiNoktalari n = new VadiNoktalari();
			n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
			n.kirmizi = new VadiNoktalari.Us(40.5, -60, 40.5, 180);
			VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("execute as @p run vadi katil mavi");
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
		String hata = s.computeOnServer(Mac::baslat);
		kontrol("baslat", hata == null ? 1 : 0, hata == null);
		c.waitTicks(5);
		boolean secimdeYok = !c.computeOnClient(mc -> VeriBildirimEkrani.acik());
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), "kasif");
			Mac.istatistik(oyuncu(sv)).kilitli = true;
			Mac.secimSayaci(2);
		});
		c.waitTicks(10);
		c.runOnClient(mc -> {
			if (!(mc.gui.screen() instanceof VeriBildirimEkrani)) mc.gui.setScreen(null); // seçim ekranı kapansın
		});
		kontrol("oyun basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
		boolean acildi = false;
		for (int i = 0; i < 40 && !acildi; i++) {
			c.waitTick();
			acildi = c.computeOnClient(mc -> VeriBildirimEkrani.acik());
		}
		kontrol("ilk macta bildirim ekrani acildi (secimde degil)", 0, acildi && secimdeYok);
		c.waitTicks(3);
		c.takeScreenshot("veri-bildirim");

		// Gizlilik → maç verisi bölümüne kaymış; kapanınca bildirime döner
		tikla(c.computeOnClient(mc -> VeriBildirimEkrani.dugmeMerkezi(mc, 2)));
		c.waitTicks(3);
		int kaydirma = c.computeOnClient(mc -> GizlilikEkrani.kaydirma());
		c.waitTicks(2);
		c.takeScreenshot("veri-gizlilik");
		kontrol("Gizlilik: mac verisi bolumu (kaydirma > 0)", kaydirma, kaydirma > 0);
		c.getInput().pressKey(InputConstants.KEY_ESCAPE);
		c.waitTicks(3);
		kontrol("Gizlilik kapaninca bildirime donuldu", 0, (boolean) c.computeOnClient(mc -> VeriBildirimEkrani.acik()));

		// [Kapat] → istemci ayarı kapalı, sunucuya bildirildi
		tikla(c.computeOnClient(mc -> VeriBildirimEkrani.dugmeMerkezi(mc, 1)));
		c.waitTicks(5);
		boolean kapandi = !c.computeOnClient(mc -> VeriBildirimEkrani.acik()) && !c.computeOnClient(mc -> VeriPaylasimi.paylas());
		kontrol("[Kapat]: ekran kapandi, istemci kapali, sunucu kapali", 0, kapandi && !sunucudaAcik(uuid));
		c.waitTicks(20);
		kontrol("bildirim bir kez (yeniden acilmadi)", 0, !c.computeOnClient(mc -> VeriBildirimEkrani.acik())
				&& c.computeOnClient(mc -> VeriPaylasimi.bildirimGosterildi()));

		// Komutlar: Türkçe ve İngilizce adlarla. Kapatma hemen istemciye yazılır; açma istemcide onay ister
		// (sunucu oyuncunun bütün sunucularda geçerli kapatmasını kendi başına geri alamaz).
		s.runCommand(("execute as @p run " + Kimlik.komut() + " veri ac"));
		c.waitTicks(5);
		boolean onaySordu = c.computeOnClient(mc -> mc.gui.screen() instanceof VeriPaylasimi.OnayEkrani)
				&& !c.computeOnClient(mc -> VeriPaylasimi.paylas());
		c.runOnClient(mc -> ((VeriPaylasimi.OnayEkrani) mc.gui.screen()).cevapla(false));
		c.waitTicks(5);
		boolean hayirKapali = !c.computeOnClient(mc -> VeriPaylasimi.paylas()) && !sunucudaAcik(uuid)
				&& !(c.computeOnClient(mc -> mc.gui.screen() instanceof VeriPaylasimi.OnayEkrani));
		kontrol("sunucu 'ac' istegi: onay ekrani, Hayir -> kapali kalir", 0, onaySordu && hayirKapali);
		s.runCommand(("execute as @p run " + Kimlik.komut() + " veri ac"));
		c.waitTicks(5);
		c.runOnClient(mc -> {
			if (mc.gui.screen() instanceof VeriPaylasimi.OnayEkrani o) o.cevapla(true);
		});
		c.waitTicks(5);
		boolean ac = c.computeOnClient(mc -> VeriPaylasimi.paylas()) && sunucudaAcik(uuid);
		s.runCommand(("execute as @p run " + Kimlik.komut() + " data off"));
		c.waitTicks(5);
		boolean kapat = !c.computeOnClient(mc -> VeriPaylasimi.paylas()) && !sunucudaAcik(uuid);
		s.runCommand(("execute as @p run " + Kimlik.kisaKomut() + " data on"));
		c.waitTicks(5);
		c.runOnClient(mc -> {
			if (mc.gui.screen() instanceof VeriPaylasimi.OnayEkrani o) o.cevapla(true);
		});
		c.waitTicks(5);
		boolean ac2 = c.computeOnClient(mc -> VeriPaylasimi.paylas()) && sunucudaAcik(uuid);
		kontrol(("/" + Kimlik.komut() + " veri ac (+Evet), /" + Kimlik.komut() + " data off, /" + Kimlik.kisaKomut() + " data on (+Evet) -> istemci + sunucu"), 0, ac && kapat && ac2);
		s.runCommand(("execute as @p run " + Kimlik.komut() + " veri")); // durum (tıklanır aç/kapat): hata vermesin

		// Sunucu kapalı (op komutu): nexus yıkılarak biten uzun maçta bile hiçbir ağ çağrısı yok
		s.runCommand((Kimlik.komut() + " data server off"));
		kontrol(("/" + Kimlik.komut() + " data server off -> ayar kapali"), 0, !UzakGonderici.macVerisiAcik());
		s.runOnServer(sv -> Mac.oyunSuresiAyarla(36 * 60 * 20));
		s.runOnServer(sv -> Mac.nexusYikildi(Mac.nexus("kirmizi")));
		c.waitTicks(10);
		kontrol("sunucu kapali: ag cagrisi 0, gelen 0, hesaplanmadi", UzakGonderici.DENEME.get(),
				UzakGonderici.DENEME.get() == 0 && UzakGonderici.MAC_DENEME.get() == 0 && gelen.isEmpty() && UzakGonderici.sonMacVerisi == null
						&& Mac.nexusIleBitti());

		// Aynı biten maç (BITTI penceresi) üzerinde: sunucu açık → tek gövde; oyuncu kapalı → yok; kısa → yok
		Object[] k = s.computeOnServer(sv -> {
			sv.getCommands().performPrefixedCommand(sv.createCommandSourceStack(), (Kimlik.komut() + " veri sunucu ac"));
			boolean acik = UzakGonderici.macVerisiAcik();
			UzakGonderici.mac(sv);
			int d1 = UzakGonderici.MAC_DENEME.get();
			MacVerisi.tercihAl(new VeriTercihiPayload(false), oyuncu(sv));
			UzakGonderici.mac(sv);
			String n1 = UzakGonderici.sonMacVerisi.neden();
			MacVerisi.tercihAl(new VeriTercihiPayload(true), oyuncu(sv));
			Mac.oyunSuresiAyarla(200 * 20);
			UzakGonderici.mac(sv);
			String n2 = UzakGonderici.sonMacVerisi.neden();
			Mac.oyunSuresiAyarla(36 * 60 * 20);
			return new Object[] {acik, d1, n1, n2, UzakGonderici.MAC_DENEME.get()};
		});
		kontrol("sunucu acik: 1 gonderim; paylasmayan tek insan: " + k[2] + "; kisa: " + k[3], k[4].toString(),
				(boolean) k[0] && (int) k[1] == 1 && "paylasan_yok".equals(k[2]) && "kisa".equals(k[3]) && (int) k[4] == 1);
		for (int i = 0; i < 100 && (gelen.isEmpty() || UzakGonderici.BASARILI.get() < 1); i++) c.waitTicks(2);
		kontrol("yerel sahte aliciya tek govde ulasti (2xx)", gelen.size(), gelen.size() == 1 && UzakGonderici.BASARILI.get() == 1);
		if (!gelen.isEmpty()) {
			String govde = gelen.getFirst();
			JsonObject g = JsonParser.parseString(govde).getAsJsonObject();
			JsonObject v = g.getAsJsonObject("veri");
			String sunucuNo = sunucuNo();
			kontrol("govde: {tur: mac, veri}, dogrulayici gecerli (" + MacVerisi.dogrula(v) + ")", g.keySet(),
					g.keySet().equals(Set.of("tur", "veri")) && "mac".equals(g.get("tur").getAsString()) && MacVerisi.dogrula(v) == null);
			kontrol("govde: 1 insan, kasif, kazanan mavi, sure 2160, botZorluk null, sunucuNo config'deki", v.toString().length(),
					v.get("insanSayisi").getAsInt() == 1 && v.get("botSayisi").getAsInt() == 0 && v.get("botZorluk").isJsonNull()
							&& "kasif".equals(v.getAsJsonArray("oyuncular").get(0).getAsJsonObject().get("sampiyon").getAsString())
							&& "mavi".equals(v.get("kazanan").getAsString()) && v.get("sureSn").getAsInt() == 2160 && sunucuNo.equals(v.get("sunucu").getAsString()));
			kontrol("govdede oyuncu adi / UUID / UUID benzeri yok", 0, !govde.contains(uuid) && !govde.contains("\"" + ad + "\"")
					&& !govde.contains("\"uuid\"") && !KIMLIK.matcher(govde).find() && govde.getBytes(StandardCharsets.UTF_8).length <= MacVerisi.GOVDE_SINIRI);
			try {
				Files.writeString(FabricLoader.getInstance().getGameDir().resolve("mac-verisi-ornek.json"), govde);
			} catch (java.io.IOException e) {
				satir("ornek yazilamadi: " + e);
			}
		}

		// Maç sonu ekranındaki "Veri paylaşımı" düğmesi (gerçek tıklama)
		boolean sonuc = false;
		for (int i = 0; i < 40 && !sonuc; i++) {
			c.waitTick();
			sonuc = c.computeOnClient(mc -> MacSonuEkrani.acik());
		}
		int[] dugme = c.computeOnClient(MacSonuEkrani::veriMerkezi);
		c.getInput().setCursorPos(dugme[0], dugme[1]);
		c.waitTicks(2);
		c.takeScreenshot("veri-mac-sonu");
		tikla(dugme);
		c.waitTicks(5);
		boolean dugmeKapatti = !c.computeOnClient(mc -> VeriPaylasimi.paylas()) && !sunucudaAcik(uuid);
		tikla(dugme);
		c.waitTicks(5);
		boolean dugmeActi = c.computeOnClient(mc -> VeriPaylasimi.paylas()) && sunucudaAcik(uuid);
		kontrol("mac sonu ekrani: Veri paylasimi dugmesi kapatir/acar", 0, sonuc && dugmeKapatti && dugmeActi);
		c.runOnClient(mc -> mc.gui.setScreen(null));
	}

	/** Sunucunun bildiği seçim (sunucu iş parçacığında okunur). */
	private boolean sunucudaAcik(String uuid) {
		return s.computeOnServer(sv -> MacVerisi.paylasiyor(UUID.fromString(uuid)));
	}

	private static String sunucuNo() {
		try {
			Path d = FabricLoader.getInstance().getConfigDir().resolve("sampiyonlar-veri.json");
			return JsonParser.parseString(Files.readString(d)).getAsJsonObject().get("sunucuNo").getAsString();
		} catch (Exception e) {
			return "?";
		}
	}

	private void tikla(int[] xy) {
		c.getInput().setCursorPos(xy[0], xy[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(2);
	}

	private com.sun.net.httpserver.HttpServer sahteAlici() throws java.io.IOException {
		com.sun.net.httpserver.HttpServer h = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
		h.createContext("/mac", x -> {
			gelen.add(new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			byte[] y = "{\"ok\":true,\"id\":1}".getBytes(StandardCharsets.UTF_8);
			x.sendResponseHeaders(201, y.length);
			x.getResponseBody().write(y);
			x.close();
		});
		h.start();
		return h;
	}
}
