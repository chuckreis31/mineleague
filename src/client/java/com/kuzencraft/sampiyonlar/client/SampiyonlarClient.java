package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru;
import com.kuzencraft.sampiyonlar.network.DurumPayload;
import com.kuzencraft.sampiyonlar.network.EfektPayload;
import com.kuzencraft.sampiyonlar.network.EkranAcPayload;
import com.kuzencraft.sampiyonlar.champion.DuvarAsimi;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.client.efekt.Gosterge;

public class SampiyonlarClient implements ClientModInitializer {
	public static final KeyMapping.Category KATEGORI = KeyMapping.Category.register(Sampiyonlar.id("yetenekler"));

	/**
	 * Varsayılan yetenek tuşları 1 2 3 4 (kullanıcı isteği, 14 Kasım 2026). Şampiyon seçiliyken aynı tuşlardaki vanilla hotbar
	 * seçimi yutulur. Kontroller menüsünden değiştirilebilir.
	 */
	public static final KeyMapping[] TUSLAR = {
			tus("yetenek_1", InputConstants.KEY_1),
			tus("yetenek_2", InputConstants.KEY_2),
			tus("yetenek_3", InputConstants.KEY_3),
			tus("ulti", InputConstants.KEY_4),
	};
	/** Eşya yuvaları 1-6: 5 6 7 8 9 0 tuşları (maçta). */
	public static final KeyMapping[] ESYA_TUSLARI = {tus("esya_1", InputConstants.KEY_5), tus("esya_2", InputConstants.KEY_6),
			tus("esya_3", InputConstants.KEY_7), tus("esya_4", InputConstants.KEY_8), tus("esya_5", InputConstants.KEY_9),
			tus("esya_6", InputConstants.KEY_0)};
	/** Totem yuvası: 1'in solundaki tuş (Türkçe Q klavyede "). */
	public static final KeyMapping TOTEM_TUSU = tus("totem", InputConstants.KEY_GRAVE);

	/** Göstergeli atış ↔ hızlı atış arasında geçiş. */
	public static final KeyMapping MOD_TUSU = tus("atis_modu", InputConstants.KEY_N);
	/** Basılı tutup yetenek tuşuna basınca o yeteneğin derecesi artar (LoL'deki Ctrl+Q gibi). */
	public static final KeyMapping GELISTIR_TUSU = tus("gelistir", InputConstants.KEY_LCONTROL);
	/** Geri çağırma (LoL'deki gibi B). */
	public static final KeyMapping GERI_CAGIR_TUSU = tus("geri_cagir", InputConstants.KEY_B);
	/** Dükkan (LoL'deki gibi P). */
	public static final KeyMapping DUKKAN_TUSU = tus("dukkan", InputConstants.KEY_P);
	/** H: hedef eşyanın parası yeten sıradaki parçasını al (dükkânda sağ çift tıkla seçilen hedef; vanilla ve modda boş tuş). */
	public static final KeyMapping HEDEF_TUSU = tus("hedef_al", InputConstants.KEY_H);
	/** Sihirdar büyüsü seçim ekranı (maç dışında; LoL'deki gibi maç sırasında değiştirilemez). */
	public static final KeyMapping BUYU_SECIM_TUSU = tus("buyu_secim", InputConstants.KEY_U);
	/** Sihirdar büyüleri (LoL'de D/F; Minecraft'ta D yürüme tuşu olduğu için F/G; 0.42.0'a kadar G/H). F vanilla'da el
	 *  değiştirme: şampiyon oynarken (maçta ya da şampiyon seçiliyken) büyüyle aynı tuştaysa yutulur (saldiriTick). */
	public static final KeyMapping[] BUYU_TUSLARI = {tus("sihirdar_1", InputConstants.KEY_F), tus("sihirdar_2", InputConstants.KEY_G)};
	/** J: ölüm özeti panelini aç/kapa (ölüyken). O değil: 26.3'te O arkadaş listesini açıyor. */
	public static final KeyMapping OZET_TUSU = tus("olum_ozeti", InputConstants.KEY_J);
	/** K: otomatik saldırı menzili halkasını aç/kapa (MenzilHalkasi; vanilla ve modda boş tuş). */
	public static final KeyMapping MENZIL_TUSU = tus("menzil_halkasi", InputConstants.KEY_K);
	/**
	 * Sohbet (LoL'deki gibi Enter; wiki Chat: "opened by pressing the Enter key"). Yalnız maçta iş görür: maçta vanilya
	 * sohbet tuşu (T) yutulur (savaşta yanlışlıkla basınca sohbet açılıp dövüşü bozuyordu; kullanıcı, 21 Kasım 2026).
	 * Maç dışında hiçbir şey değişmez (sessiz mod); "/" komut tuşu hep çalışır.
	 */
	public static final KeyMapping SOHBET_TUSU = tus("sohbet", InputConstants.KEY_RETURN);
	/** Ping (PingIstemci): kısa bas = genel ping, basılı tut + fare = radyal menü. Orta tık: V Simple Voice Chat'in menü tuşu. */
	public static final KeyMapping PING_TUSU = new KeyMapping("key.sampiyonlar.ping", InputConstants.Type.MOUSE,
			InputConstants.MOUSE_BUTTON_MIDDLE, KATEGORI);
	/** Yalnız şampiyonları hedefle (Z; LoL Target Champions Only). */
	public static final KeyMapping YALNIZ_SAMPIYON_TUSU = tus("yalniz_sampiyon", InputConstants.KEY_Z);
	/** Kendine atış (basılı tut + yetenek tuşu; LoL Alt+Q/W/E/R). */
	public static final KeyMapping KENDINE_TUSU = tus("kendine_atis", InputConstants.KEY_LALT);
	/** Atış ayarları ekranı (yuva başına Hızlı/Göstergeli/Normal ve Z tercihi). */
	public static final KeyMapping ATIS_AYAR_TUSU = tus("atis_ayari", InputConstants.KEY_X);
	/** Antrenman aracı paneli (B14). */
	public static final KeyMapping ANTRENMAN_TUSU = tus("antrenman", InputConstants.KEY_M);
	/** Skor tablosu imleci: "kamera serbest" ayarında Tab ile birlikte basılı tutulunca tabloya tıklanır ({@link TabEkrani#etkilesim}). */
	public static final KeyMapping TABLO_IMLEC_TUSU = tus("tablo_imleci", InputConstants.KEY_V);

	public static volatile DurumPayload durum = DurumPayload.BOS;
	public static volatile com.kuzencraft.sampiyonlar.network.StatPayload stat = com.kuzencraft.sampiyonlar.network.StatPayload.BOS;
	private static int saldiriBekle;

	/** true: basınca hemen atılır (gösterge yok). false: basılı tutunca gösterge, bırakınca atılır. */
	public static boolean hizliAtis = false;
	private static boolean sonHizliAtis = false;
	/** Şu an nişan alınan yuva (-1 = yok). */
	private static int nisanYuva = -1;
	/** Normal atış modunda sol tık bekleyen yetenek yuvası (-1 = yok). */
	private static int normalNisanYuva = -1;
	/** Normal atış modunda sol tık bekleyen büyü yuvası (-1 = yok). */
	private static int normalBuyuYuva = -1;
	/** Yalnız şampiyonları hedefle aç/kapa durumu. */
	private static boolean yalnizSampiyonAcik = false;
	private static final boolean[] ONCEKI = new boolean[4];

	private static KeyMapping tus(String ad, int varsayilan) {
		return new KeyMapping("key.sampiyonlar." + ad, varsayilan, KATEGORI);
	}

	/** Maçta şampiyon oynanıyor mu? (hotbar gizli, LoL HUD'u aşağıda) */
	public static boolean lolHud() {
		return EsyaHud.durum.mac() && StatHud.aktif();
	}

	/** Şampiyon seçili mi (sunucudan istatistik ya da durum paketi geldi)? */
	public static boolean sampiyonVar() {
		return stat.aktif() || !durum.sampiyon().isEmpty();
	}

	/** Bu oyuncu süren bir maçın (seçim aşaması dahil) katılımcısı mı? */
	public static boolean macKatilimcisi() {
		return EsyaHud.durum.mac() || MacHud.durum.asama() != 0 && MacHud.durum.takim() >= 0;
	}

	/**
	 * Mod bu oyuncu için etkin mi: şampiyonu var ya da maçta. Değilse (normal hayatta kalma dünyası, modsuz sunucu) hiçbir
	 * mod tuşu paket yollamaz, ekran açmaz, eylem çubuğuna yazmaz, vanilya tuşunu yutmaz (Ar-Ge 9 U1). Tuşla tetiklenen her
	 * yeni iş bu yüklemi kullanır; {@code /sampiyon} komutu ve seçim ekranı sunucudan açıldığı için buna bağlı değildir.
	 */
	public static boolean modEtkin() {
		return (sampiyonVar() || macKatilimcisi()) && !Gorus.izleyici(); // maçın izleyicisi: kum havuzu şampiyonu olsa da tuş yok
	}

	/** Maçın izleyicisine gösterilmeyen HUD parçası (yetenek çubuğu, eşya yuvaları, büyüler...). */
	private static net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement izleyiciyeGizli(
			net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement h) {
		return (g, d) -> {
			if (!Gorus.izleyici()) h.extractRenderState(g, d);
		};
	}

	/** LoL HUD'unun aşağı kayma miktarı (hotbar gizliyken onun yüksekliği kadar). */
	public static int altKayma() {
		return lolHud() ? 22 : 0;
	}

	@Override
	public void onInitializeClient() {
		// Eski sürümden kalan Z/X/C/V, Alt, 1-6, G/H atamaları bir kez yeni varsayılana (TusGocu)
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(TusGocu::uygula);
		for (KeyMapping k : TUSLAR) {
			KeyMappingHelper.registerKeyMapping(k);
		}
		KeyMappingHelper.registerKeyMapping(MOD_TUSU);
		KeyMappingHelper.registerKeyMapping(GELISTIR_TUSU);
		for (KeyMapping k : ESYA_TUSLARI) KeyMappingHelper.registerKeyMapping(k);
		KeyMappingHelper.registerKeyMapping(TOTEM_TUSU);
		KeyMappingHelper.registerKeyMapping(GERI_CAGIR_TUSU);
		KeyMappingHelper.registerKeyMapping(DUKKAN_TUSU);
		KeyMappingHelper.registerKeyMapping(HEDEF_TUSU);
		KeyMappingHelper.registerKeyMapping(BUYU_SECIM_TUSU);
		for (KeyMapping k : BUYU_TUSLARI) KeyMappingHelper.registerKeyMapping(k);
		KeyMappingHelper.registerKeyMapping(OZET_TUSU);
		KeyMappingHelper.registerKeyMapping(SOHBET_TUSU);
		// Ölüm özeti (Death Recap): ölüyken yeniden doğma sayacının altında; J ile aç/kapa
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.OlumOzetiPayload.TYPE, (payload, context) -> OlumOzetiHud.al(payload));
		HudElementRegistry.addLast(Sampiyonlar.id("olum_ozeti"), new OlumOzetiHud());
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			for (int tik = TusOku.basis(OZET_TUSU); tik > 0; tik--) {
				if (OlumOzetiHud.gorunur()) OlumOzetiHud.acik = !OlumOzetiHud.acik;
			}
		});
		KeyMappingHelper.registerKeyMapping(MENZIL_TUSU);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			for (int tik = TusOku.basis(MENZIL_TUSU); tik > 0; tik--) {
				if (!modEtkin()) continue;
				com.kuzencraft.sampiyonlar.client.efekt.MenzilHalkasi.degistir();
				if (mc.player != null) mc.player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
						com.kuzencraft.sampiyonlar.client.efekt.MenzilHalkasi.acik ? "sampiyonlar.istemci.menzil_acik" : "sampiyonlar.istemci.menzil_kapali"));
			}
		});
		KeyMappingHelper.registerKeyMapping(PING_TUSU);
		KeyMappingHelper.registerKeyMapping(YALNIZ_SAMPIYON_TUSU);
		KeyMappingHelper.registerKeyMapping(KENDINE_TUSU);
		KeyMappingHelper.registerKeyMapping(ATIS_AYAR_TUSU);
		KeyMappingHelper.registerKeyMapping(ANTRENMAN_TUSU);
		KeyMappingHelper.registerKeyMapping(TABLO_IMLEC_TUSU);
		AtisAyari.yukle();
		modYenilendi();
		PingIstemci.kaydet();
		DonusumHud.init(); // Parti 21: dönüşümlü şampiyonun formu ve öbür formun beklemeleri
		OduncHud.init(); // Parti 24: ödünç kit (ele geçirme) durumu
		com.kuzencraft.sampiyonlar.champion.Kalinti.istemciSecilebilir = k -> k.sahibiIstemcide(Minecraft.getInstance().player);
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.BuyuDurumPayload.TYPE,
				(payload, context) -> BuyuHud.durum = payload);
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.MacModuPayload.TYPE,
				(payload, context) -> {
					BuyuSecimEkrani.mod = payload.mod();
					IstemciDurumu.modUygula(payload.mod(), context.client().hasSingleplayerServer()); // ARAM katmanı (ayrılmış sunucu)
				});
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Sampiyonlar.id("buyu_hud"), izleyiciyeGizli(new BuyuHud()));
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.RunDurumPayload.TYPE,
				(payload, context) -> RunHud.durum = payload);
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Sampiyonlar.id("run_hud"), izleyiciyeGizli(new RunHud()));
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.EnvanterPayload.TYPE,
				(payload, context) -> EsyaHud.guncelle(payload));
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.DukkanMesajPayload.TYPE,
				(payload, context) -> DukkanEkrani.mesajGeldi(payload.basarili(), com.kuzencraft.sampiyonlar.Ceviri.coz(payload.metin()).getString()));
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Sampiyonlar.id("esya_hud"), izleyiciyeGizli(new EsyaHud()));
		// LoL minimapi (maçta sağ alt; takım arkadaşlarının canı ve ultisi)
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.MinimapPayload.TYPE,
				(payload, context) -> MinimapHud.al(payload));
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.KampPayload.TYPE,
				(payload, context) -> MinimapHud.kamplarGeldi(payload));
		// Vadi alanı (Ar-Ge 13): görüş, sis, minimap, geçitler sunucuyla aynı kutuya sorsun
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.VadiAlaniPayload.TYPE,
				(payload, context) -> com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.istemciAyarla(payload.yerlesim()));
		// Takım renkli toz (minyon/kule mermisi izi, geri çağırma halkası): tick başına tek paket, renk TakimRengi ile
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.TozPayload.TYPE,
				(payload, context) -> com.kuzencraft.sampiyonlar.client.efekt.TakimTozu.al(payload));
		// Skor tablosundan (Tab) önce: dar ekranda minimap tablonun eşya sütununu kapatmasın
		HudElementRegistry.attachElementBefore(VanillaHudElements.PLAYER_LIST, Sampiyonlar.id("minimap"), new MinimapHud());
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.GeriCagirDurumPayload.TYPE,
				(payload, context) -> GeriCagirHud.durumGeldi(payload));
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Sampiyonlar.id("geri_cagir_hud"), izleyiciyeGizli(new GeriCagirHud()));
		// Teslim / yeniden başlatma oylaması (sağda oy sayacı)
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.TeslimPayload.TYPE,
				(payload, context) -> TeslimHud.al(payload));
		HudElementRegistry.addLast(Sampiyonlar.id("teslim_hud"), new TeslimHud());
		// Kule hedef uyarısı: ses + ekran kenarında kırmızı parlama (çizgi: efekt.KuleUyariGorseli)
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.KuleUyariPayload.TYPE,
				(payload, context) -> KuleUyari.al(payload));
		HudElementRegistry.addLast(Sampiyonlar.id("kule_uyari"), new KuleUyari());
		KendiDurumHud.init(); // Ar-Ge 27 C: hasar parlaması, düşük can, KK göstergesi, hasar yönü
		CephaneHud.init(); // mermi göstergesi + sol tık yuvası (champion/VurusDurumu)
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.GorunumEkraniPayload.TYPE,
				(payload, context) -> context.client().gui.setScreen(new GorunumAyarEkrani())); // /mineleague gorunum
		DuyuruHud.kaydet(); // maç duyuruları (üst orta başlık + portreler + ses)
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.StatPayload.TYPE, (payload, context) -> stat = payload);
		com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.SampiyonVarMi.kaynak = () -> stat.aktif();
		// Otomatik saldırı: vanilla sol tıktan ÖNCE (tick başında) yakala
		ClientTickEvents.START_CLIENT_TICK.register(SampiyonlarClient::saldiriTick);
		// Vuruş hissi: otomatik saldırı sonucu (nişangah işareti, kıvılcım, çarpma sesi) yalnız vurana
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.VurusPayload.TYPE, (payload, context) -> VurusHissi.al(payload));
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.OlumsuzPayload.TYPE,
				(payload, context) -> com.kuzencraft.sampiyonlar.client.efekt.CanCubugu.olumsuzGeldi(payload.kimlikler()));
		// Can çubuğunda seviye + kaynak (sunucu yalnız görülen şampiyonları yollar; CanCubugu.sifirla IstemciDurumu'nda)
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.CubukPayload.TYPE,
				(payload, context) -> com.kuzencraft.sampiyonlar.client.efekt.CanCubugu.bilgiGeldi(payload.satirlar()));
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Sampiyonlar.id("vurus_hissi"), new VurusHissi());
		SurumIstemci.init(); // mod sürümü el sıkışması (sunucu karşılaştırır)
		VeriPaylasimi.init(); // anonim maç verisi seçimi (istemci ayarı; girişte sunucuya, ilk maçta bildirim ekranı)

		ClientPlayNetworking.registerGlobalReceiver(DurumPayload.TYPE, (payload, context) -> durum = payload);
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.MacPayload.TYPE, (payload, context) -> {
			// Yeni maçın seçimi başladı: önceki maçın sonuç ekranı kapanır
			if (payload.asama() == 1 && MacHud.durum.asama() != 1) MacSonuEkrani.birak(false);
			MacHud.durum = payload;
			if (payload.asama() == 0) {
				TabEkrani.tablo = com.kuzencraft.sampiyonlar.network.TabloPayload.BOS;
				TabEkrani.sifirla();
				ObjektifHud.durum = com.kuzencraft.sampiyonlar.network.ObjektifPayload.BOS;
				Gorus.sisTemizle();
			}
			// Seçim bitti: seçim ekranı (kilitledikten sonra açık bekleyen) kapanır
			if (payload.asama() != 1) {
				SecimEkrani.takim = com.kuzencraft.sampiyonlar.network.SecimDurumPayload.BOS;
				if (payload.asama() == 2 && context.client().gui.screen() instanceof SecimEkrani) context.client().gui.setScreen(null);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.TabloPayload.TYPE, (payload, context) -> TabEkrani.tablo = payload);
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.ObjektifPayload.TYPE, (payload, context) -> ObjektifHud.durum = payload);
		// Maç sonu ekranı (Nexus / teslim); dönüşteki yükleme ekranından sonra yeniden açılır
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.MacSonuPayload.TYPE, (payload, context) -> MacSonuEkrani.al(payload));
		ClientTickEvents.END_CLIENT_TICK.register(MacSonuEkrani::tick);
		// Geri bildirim penceresi: yalnız sunucu açar (maç sonu düğmesi, sohbet satırı, /geribildirim); tuş/HUD yok
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.GeribildirimDurumPayload.TYPE,
				(payload, context) -> GeribildirimEkrani.al(payload));
		ClientTickEvents.END_CLIENT_TICK.register(GeribildirimEkrani::tick);
		ClientPlayNetworking.registerGlobalReceiver(EfektPayload.TYPE, (payload, context) -> EfektDurumu.al(payload));
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.SisPayload.TYPE,
				(payload, context) -> Gorus.sisGeldi(payload));
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.SecimDurumPayload.TYPE,
				(payload, context) -> SecimEkrani.takim = payload);
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.IsinlanmaPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() == null) context.client().gui.setScreen(new IsinlanmaEkrani(payload.yuva()));
		});
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.HaritaHedefPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() == null) {
				context.client().gui.setScreen(payload.nokta() ? new HaritaSecimEkrani(payload) : new DostSecimEkrani(payload));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(EkranAcPayload.TYPE, (payload, context) ->
				context.client().gui.setScreen(new SecimEkrani()));
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.AntrenmanDurumPayload.TYPE, (payload, context) -> {
			AntrenmanEkrani.durum = payload;
			if (payload.ekranAc() && context.client().gui.screen() == null) context.client().gui.setScreen(new AntrenmanEkrani());
		});
		// Rün sayfaları: koleksiyon ekranını aç (/sampiyon runler) ya da işlemin sonucu
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.RunSayfaSonucPayload.TYPE,
				(payload, context) -> RunSayfaIstemci.al(payload));
		LobiEkrani.kaydet(); // takım seçme lobisi (mac/Lobi): lobi açıkken gelen durum, ekran
		VadiGunduzu.init(); // normal dünyadaki Vadi alanında maçta ekranda gündüz, yağmursuz (dünya saati değişmez)
		IstemciDurumu.init(); // bağlantı kesilince ve yeni bağlantıda bütün istemci durumu sıfırlanır (H5)
		TusKalkani.init(); // Vadi kalkanı (Ar-Ge 14 §6): maçta modun tuşlarıyla çakışan başka mod tuşları susar

		ClientTickEvents.END_CLIENT_TICK.register(SampiyonlarClient::tusTick);

		EfektMotoru.init();
		com.kuzencraft.sampiyonlar.client.kalip.KalipModu.init(); // Vadi yerleştirme kalıbı (Ar-Ge 13 §3; sunucu açar)

		// Alt panelin plakaları ve portresi: hotbardan önce (öbür alt parçalar üstüne çizer)
		HudElementRegistry.attachElementBefore(VanillaHudElements.HOTBAR, Sampiyonlar.id("alt_panel"), izleyiciyeGizli(new AltPanel()));
		// İstatistik kutusu (portrenin solu) + incelenen birimin kutusu (sol üst): Ar-Ge 17 A1
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Sampiyonlar.id("istatistik_hud"), izleyiciyeGizli(new IstatistikHud()));
		ClientPlayNetworking.registerGlobalReceiver(com.kuzencraft.sampiyonlar.network.IstatistikPayload.TYPE,
				(payload, context) -> IstatistikHud.durum = payload);
		ClientTickEvents.END_CLIENT_TICK.register(IstatistikHud::tick);
		EtkiHud.init(); // güçlendirme/zayıflatma çubuğu (Ar-Ge 23 A1-A2)
		IstatistikHud.tusKaydet(); // C: genişletilmiş istatistik paneli (Ar-Ge 23 A8)
		TabEkrani.ekKaydet(); // Tab: rünler, kule ve larva sayıları (Ar-Ge 23 A10) + tıklayıp ping / susturma (B15)
		ClientTickEvents.END_CLIENT_TICK.register(TabEkrani::tick);
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Sampiyonlar.id("yetenek_hud"), izleyiciyeGizli(new YetenekHud()));
		EvrimHud.kaydet(); // Parti 20: yetenek evrimi HUD işareti + Y seçim ekranı (yetenek_hud'dan sonra çizilir)
		// Hotbar'a bağlı değil: ölüyken (izleyici modunda hotbar çizilmez) de görünsün
		HudElementRegistry.addLast(Sampiyonlar.id("mac_hud"), new MacHud());
		IzleyiciHud.kaydet(); // izleyici yayını: 5v5 şerit, I görüş, oklar kamera (Ar-Ge 23 A15; MacHud'dan sonra)
		// LoL can/mana barı: şampiyon seçiliyken kalpler, açlık, zırh ve TP çubuğu gizlenir
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Sampiyonlar.id("stat_hud"), izleyiciyeGizli(new StatHud()));
		// Ölüyken (izleyici modu) vanilla hotbar katmanı ve ona bağlı parçalar çizilmez; LoL'de panel ölüyken de durur
		// (gri ekran, portrede doğma sayacı): o zaman alt panel buradan çizilir
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement[] oluPanel = {new AltPanel(), new StatHud(), new YetenekHud(), new BuyuHud(),
				new RunHud(), new EsyaHud(), new IstatistikHud()};
		HudElementRegistry.addLast(Sampiyonlar.id("olu_panel"), (g, d) -> {
			var oyuncu = net.minecraft.client.Minecraft.getInstance().player;
			if (oyuncu == null || !oyuncu.isSpectator() || !AltPanel.gorunur() || Gorus.izleyici()) return;
			for (var parca : oluPanel) parca.extractRenderState(g, d);
		});
		for (var parca : new net.minecraft.resources.Identifier[] {VanillaHudElements.HEALTH_BAR, VanillaHudElements.ARMOR_BAR,
				VanillaHudElements.FOOD_BAR, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL}) {
			HudElementRegistry.replaceElement(parca, StatHud::gizle);
		}
		// Maçta LoL düzeni: vanilla 1-9 hotbarı ve elde tutulan eşyanın adı gizlenir (eşyalar 5-0, totem "), can/mana
		// çubuğu ile yetenekler hotbarın yerine iner (kullanıcı isteği, 13 Kasım 2026)
		for (var parca : new net.minecraft.resources.Identifier[] {VanillaHudElements.HOTBAR, VanillaHudElements.HELD_ITEM_TOOLTIP}) {
			HudElementRegistry.replaceElement(parca, vanilla -> (g, d) -> {
				if (!lolHud() && vanilla != null) vanilla.extractRenderState(g, d);
			});
		}
		// Aksiyon çubuğu mesajı (H-68) yetenek çubuğunun üstüne binmesin: şampiyon seçiliyken çubuğun üstüne kaydır
		HudElementRegistry.replaceElement(VanillaHudElements.OVERLAY_MESSAGE, vanilla -> (g, d) -> {
			if (vanilla == null) return;
			// Ölüm özeti açıkken eylem çubuğundaki doğma sayacı (MacHud'da zaten büyük) panelin üstüne binmesin
			if (OlumOzetiHud.gorunur() && OlumOzetiHud.acik) return;
			if (!StatHud.aktif()) {
				vanilla.extractRenderState(g, d);
				return;
			}
			g.pose().pushMatrix();
			// Vanilla mesaj y = h - 68; alt panelin (ve üstündeki seviye/ok satırının) üstüne çıkar
			int hedef = AltPanel.gorunur() ? AltPanel.ust(g) - 22 : g.guiHeight() - 68 - 29;
			g.pose().translate(0, Math.min(0, hedef - (g.guiHeight() - 68)));
			vanilla.extractRenderState(g, d);
			g.pose().popMatrix();
		});
		// Maç sırasında Tab: vanilla oyuncu listesi yerine takım skor tablosu (maç dışında vanilla liste)
		HudElementRegistry.replaceElement(VanillaHudElements.PLAYER_LIST, TabEkrani::new);
		// Nexus'un kendi modeli yok (haritadaki kristal + bizim ışık efektimiz); adı ve canı ad etiketinde
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(Sampiyonlar.NEXUS,
				net.minecraft.client.renderer.entity.NoopRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(Sampiyonlar.MINYON, MinyonRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(Sampiyonlar.KUKLA, KuklaRenderer::new);
		// 3B şampiyon modelleri (client/model): kayıtlar paket taramasıyla, çizim oyuncu çizicisine tek katman olarak
		com.kuzencraft.sampiyonlar.client.model.Modeller.init();
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((tur, cizici, kayit, ctx) -> {
			if (cizici instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> a) {
				@SuppressWarnings("unchecked")
				var ebeveyn = (net.minecraft.client.renderer.entity.RenderLayerParent<net.minecraft.client.renderer.entity.state.AvatarRenderState,
						net.minecraft.client.model.player.PlayerModel>) (Object) a;
				kayit.register(new com.kuzencraft.sampiyonlar.client.model.ModelKatmani(ebeveyn));
			}
		});
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(Sampiyonlar.YOLDAS, YoldasRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.kuzencraft.sampiyonlar.champion.YerlesikBirim.TUR, YerlesikBirimRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(Sampiyonlar.TOTEM, TotemRenderer::new);
		// Kalıntı (hortlak): modeli yok, sunucunun varlık efekti çizer
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.kuzencraft.sampiyonlar.champion.Kalinti.TUR,
				net.minecraft.client.renderer.entity.NoopRenderer::new);
		// Gizli tuzak (mantar): modeli yok, sunucunun varlık efekti çizer (görünmezse istemciye hiç gelmez)
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.kuzencraft.sampiyonlar.champion.GizliTuzak.TUR,
				net.minecraft.client.renderer.entity.NoopRenderer::new);
		CanavarRenderer.kaydet();
		EpikRenderer.kaydet();
		// Kule ve inhibitörün modeli haritadaki taş yapı; biz üstüne can çubuğu ve menzil çemberi çizeriz (KuleGorseli)
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(Sampiyonlar.KULE,
				net.minecraft.client.renderer.entity.NoopRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(Sampiyonlar.INHIBITOR,
				net.minecraft.client.renderer.entity.NoopRenderer::new);
	}

	/**
	 * Tuş mantığı. Göstergeli modda: basılı tut → yerde menzil göstergesi, bırak → at, sağ tık → iptal.
	 * Göstergesi olmayan yetenekler (kendine güçlendirme) ve hızlı atış modunda: basınca hemen atılır.
	 */
	/**
	 * Sol tık → otomatik saldırı (şampiyon seçiliyken). Nişangahta uygun bir hedef varsa tıklamayı yakalar; yoksa vanilla
	 * (blok kırma) çalışır. Basılı tutunca saldırı hızı kadar art arda saldırır (sunucu sınırlar).
	 */
	private static void saldiriTick(Minecraft mc) {
		// Vanilla hotbar seçimini yut (bu tick'te vanilla tuşları işlemeden önce): maçta hepsi (hotbar gizli), maç dışında
		// şampiyon seçiliyse yetenek / eşya / totem tuşlarıyla çakışanlar
		if (mc.player != null && mc.gui.screen() == null && modEtkin()) {
			for (KeyMapping h : mc.options.keyHotbarSlots) {
				if (EsyaHud.durum.mac() || bizimTus(h)) {
					while (h.consumeClick()) {}
				}
			}
			vanilyaYut(mc);
		}
		// Maçta envanter (E) kapalı: savaşta yanlışlıkla basınca ekran açılıp dövüşü bozuyordu (kullanıcı, 15 Kasım 2026).
		// Dükkân P ile açılır; yaratıcı moddaki (harita düzenleyen op) envanterini kullanabilir.
		if (mc.player != null && mc.gui.screen() == null && EsyaHud.durum.mac() && !mc.player.isCreative()) {
			while (mc.options.keyInventory.consumeClick()) {}
		}
		sohbetTick(mc);
		// Maçta eşyalar 5-0, totem " (1-4 yetenekler)
		if (mc.player != null && mc.gui.screen() == null && EsyaHud.durum.mac()
				&& ClientPlayNetworking.canSend(com.kuzencraft.sampiyonlar.network.DukkanPayload.TYPE)) {
			for (int i = 0; i < ESYA_TUSLARI.length; i++) {
				for (int tik = TusOku.basis(ESYA_TUSLARI[i]); tik > 0; tik--) esyaKullan(i);
			}
			for (int tik = TusOku.basis(TOTEM_TUSU); tik > 0; tik--) esyaKullan(com.kuzencraft.sampiyonlar.mac.Totemler.YUVA);
		}
		if (saldiriBekle > 0) saldiriBekle--;
		LocalPlayer p = mc.player;
		if (p == null || mc.gui.screen() != null || !stat.aktif() || p.isSpectator()) return;
		if (modEtkin() && (normalNisanYuva >= 0 || normalBuyuYuva >= 0)) {
			boolean sagIptal = mc.options.keyUse.isDown();
			while (mc.options.keyUse.consumeClick()) sagIptal = true;
			if (sagIptal) {
				normalNisanYuva = -1;
				normalBuyuYuva = -1;
				Gosterge.aktif = null;
				p.sendOverlayMessage(Component.translatable("sampiyonlar.istemci.yetenek_iptal"));
				return;
			}
			int ntik = 0;
			while (mc.options.keyAttack.consumeClick()) ntik++;
			if (ntik > 0) {
				if (normalNisanYuva >= 0) {
					gonder(p, normalNisanYuva);
					normalNisanYuva = -1;
				} else if (normalBuyuYuva >= 0) {
					if (ClientPlayNetworking.canSend(com.kuzencraft.sampiyonlar.network.BuyuPayload.TYPE)) {
						ClientPlayNetworking.send(new com.kuzencraft.sampiyonlar.network.BuyuPayload(normalBuyuYuva, "",
								com.kuzencraft.sampiyonlar.client.efekt.CubukNisani.hedefId()));
					}
					normalBuyuYuva = -1;
				}
				Gosterge.aktif = null;
				saldiriBekle = 3;
			}
			return;
		}
		// Sol tık yeteneğe dönüştüyse (Büyük Final kanalında kurşun: Champion.solTikYuvasi) her basış o yuvanın tuşu gibi
		// yetenek paketi yollar, düz vuruş yollanmaz (çift atış yok; sunucu kanalda düz vuruşu zaten reddeder). Basılı tutmak
		// yinelemez (R'ye tek tek basmak gibi).
		int solTik = CephaneHud.solTikYuvasi();
		if (solTik >= 0 && modEtkin()) {
			int t = 0;
			while (mc.options.keyAttack.consumeClick()) t++;
			if (t > 0) {
				gonder(p, solTik);
				solTikYetenek++;
				saldiriBekle = 3;
			}
			return;
		}
		boolean yalniz = yalnizSampiyonEtkin();
		net.minecraft.world.entity.Entity hedef = mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult e ? e.getEntity() : null;
		if (!(hedef instanceof net.minecraft.world.entity.LivingEntity) || p.isAlliedTo(hedef) || (yalniz && !istemciSampiyonMu(hedef))) hedef = null;
		// Gerçek saldırı menzili = yerdeki halka (sunucunun OtomatikSaldiri.halkaMenzili'si: seviye/yetenek ek menzilleri dahil;
		// Ak Melek 6/16. seviye ve Yıldız Ateşi Kılıcı). Temel menzil yalnız halka henüz gelmediyse.
		double menzil = stat.halkaBlok() > 0
				? stat.halkaBlok() - com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.MENZIL_PAYI
				: com.kuzencraft.sampiyonlar.stat.LolVeri.blok(stat.menzil());
		boolean yakin = menzil <= com.kuzencraft.sampiyonlar.stat.LolVeri.blok(250) + 0.01;
		// Vanilla seçimi yapının taşını bulur (kule/nexus varlığı taşların içinde): ışını kendimiz yapıya kadar sürelim.
		// Yakın dövüşte menzilin biraz ötesine de bak: sunucu "menzil dışı" desin, tık sessizce kaybolmasın.
		if (hedef == null) {
			hedef = VurusHissi.nisandaki(p, yakin ? Math.max(menzil, 2.6) + com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.MENZIL_PAYI + 2.5 : menzil + 1.5, yalniz);
		}
		if (hedef == null && !yakin) hedef = nisandaki(p, menzil + 1.5, yalniz);
		// Can çubuğuna bakış: nişangâhta gövde yoksa, üstünde durduğu baş üstü çubuğunun sahibi (rakipse; şampiyon bloğu önce,
		// sonra minyon / canavar / yapı çubuğu: son vuruş kolaylaşır). Menzili ve görüşü sunucu denetler
		// (OtomatikSaldiri.hedefOlabilir); yakın dövüşte menzil dışı tık sessizce kaybolmaz. Dostun çubuğu rakibinkinin
		// önünde dursa da rakip seçilir (CubukNisani.rakipVarlik: en yakın rakip, şampiyon sınıfı önce).
		if (hedef == null) {
			final boolean yalnizSampiyon = yalniz;
			hedef = com.kuzencraft.sampiyonlar.client.efekt.CubukNisani.rakipVarlik(x -> !yalnizSampiyon || istemciSampiyonMu(x));
		}
		if (hedef == null) {
			if (yalniz && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult er
					&& er.getEntity() instanceof net.minecraft.world.entity.LivingEntity) {
				while (mc.options.keyAttack.consumeClick()) {}
			}
			return;
		}
		int tik = 0;
		while (mc.options.keyAttack.consumeClick()) tik++;
		if ((tik > 0 || (mc.options.keyAttack.isDown() && saldiriBekle == 0))
				&& ClientPlayNetworking.canSend(com.kuzencraft.sampiyonlar.network.OtomatikSaldiriPayload.TYPE)) {
			ClientPlayNetworking.send(new com.kuzencraft.sampiyonlar.network.OtomatikSaldiriPayload(hedef.getId(), yalniz));
			saldiriBekle = 3;
		}
	}

	/** Önceki tick'te bir ekran (sohbet) açık mıydı: kapandığında hâlâ basılı Enter sohbeti yeniden açmasın. */
	private static boolean ekranAcikti;
	/** Testler için: maçta yutulan vanilya sohbet (T) basışı sayısı. */
	public static volatile int yutulanSohbet;

	/**
	 * Maçta sohbet: vanilya sohbet tuşu (T) yutulur, sohbet {@link #SOHBET_TUSU} (Enter) ile açılır. Oyuncu vanilya sohbetini
	 * bizim tuşla aynı tuşa bağladıysa yutulmaz (vanilya açar). Yaratıcıdaki (harita düzenleyen op) T'si çalışır.
	 * Sohbette Enter ile mesaj gönderilince ekran kapanır; tuş hâlâ basılıysa yeni basış sayılmaz ({@link TusOku#basiliSay}).
	 */
	private static void sohbetTick(Minecraft mc) {
		if (mc.gui.screen() != null) {
			ekranAcikti = true;
			return;
		}
		if (ekranAcikti) {
			ekranAcikti = false;
			if (TusOku.basili(SOHBET_TUSU)) TusOku.basiliSay(SOHBET_TUSU);
		}
		int basis = TusOku.basis(SOHBET_TUSU); // maç dışında da okunur: yükselen kenar durumu güncel kalsın
		if (mc.player == null || !Gorus.macta() || !modEtkin()) return; // maçın izleyicisinde T çalışır
		boolean ayniTus = mc.options.keyChat.same(SOHBET_TUSU);
		if (ayniTus) return; // vanilya sohbeti zaten bu tuşta: o açar
		if (!mc.player.isCreative()) {
			while (mc.options.keyChat.consumeClick()) yutulanSohbet++;
		}
		if (basis > 0) mc.gui.openChatScreen(net.minecraft.client.gui.components.ChatComponent.ChatMethod.MESSAGE);
	}

	private static void esyaKullan(int yuva) {
		ClientPlayNetworking.send(new com.kuzencraft.sampiyonlar.network.DukkanPayload(
				com.kuzencraft.sampiyonlar.network.DukkanPayload.KULLAN, "", yuva,
				com.kuzencraft.sampiyonlar.client.efekt.CubukNisani.hedefId()));
	}

	/** Testler için: {@link #vanilyaYut}'un yuttuğu vanilya tuş basışı sayısı. */
	public static volatile int yutulanVanilya;

	/**
	 * Şu an iş gören bir mod tuşuyla aynı fiziksel tuşa bağlı vanilya "basınca çalışan" eylemleri yutar (vanilya tuşları
	 * işlemeden önce, tick başında): el değiştirme (F = sihirdar büyüsü 1), sosyal ekran (P = dükkân; çok oyunculuda sosyal
	 * ekran açılıp dükkânı engelliyordu), hızlı eylemler (G = sihirdar büyüsü 2), ilerlemeler, eşya atma, envanter (Ar-Ge 9 U4).
	 * Varsayılan tuşlar değişmez; oyuncu Kontroller'den tuşu taşırsa çakışma kalkar, yutma da biter. Basılı tutmaya bakan
	 * vanilya tuşları (koşma = Sol Ctrl, yürüme) yutulmaz: onlar mod tuşuyla birlikte çalışır.
	 */
	private static void vanilyaYut(Minecraft mc) {
		var o = mc.options;
		for (KeyMapping v : new KeyMapping[] {o.keySwapOffhand, o.keySocialInteractions, o.keyQuickActions, o.keyAdvancements,
				o.keyDrop, o.keyInventory}) {
			if (!etkinTusumuz(v)) continue;
			while (v.consumeClick()) yutulanVanilya++;
		}
	}

	/** Bu vanilya tuşu, şu an iş gören bir mod tuşuyla aynı fiziksel tuşta mı? (dükkân, eşya, totem yalnız maçta iş görür) */
	private static boolean etkinTusumuz(KeyMapping v) {
		for (KeyMapping k : TUSLAR) if (v.same(k)) return true;
		for (KeyMapping k : BUYU_TUSLARI) if (v.same(k)) return true;
		if (v.same(MOD_TUSU) || v.same(GERI_CAGIR_TUSU) || v.same(MENZIL_TUSU) || v.same(BUYU_SECIM_TUSU)
				|| v.same(YALNIZ_SAMPIYON_TUSU) || v.same(ATIS_AYAR_TUSU) || v.same(ANTRENMAN_TUSU)) return true;
		if (IstatistikHud.gorunur() && v.same(IstatistikHud.TUS)) return true; // C: istatistik paneli (yalnız kutu görünürken iş görür)
		if (OlumOzetiHud.gorunur() && v.same(OZET_TUSU)) return true;
		if (!EsyaHud.durum.mac()) return false;
		if (v.same(DUKKAN_TUSU) || v.same(TOTEM_TUSU) || v.same(HEDEF_TUSU)) return true;
		for (KeyMapping k : ESYA_TUSLARI) if (v.same(k)) return true;
		return false;
	}

	/** Yalnız şampiyonları hedefle modu şu an etkin mi? */
	public static boolean yalnizSampiyonEtkin() {
		return modEtkin() && (AtisAyari.get().yalnizSampiyonBasiliTut ? TusOku.basili(YALNIZ_SAMPIYON_TUSU) : yalnizSampiyonAcik);
	}

	/** İstemci tarafında hedef şampiyon sayılır mı (minyon, yapı, canavar, totem değil)? */
	public static boolean istemciSampiyonMu(net.minecraft.world.entity.Entity e) {
		return e instanceof net.minecraft.world.entity.player.Player
				|| e instanceof com.kuzencraft.sampiyonlar.champion.Kalinti // ölen şampiyonun kalıntısı (yalnız sahibine seçilebilir)
				|| e instanceof com.kuzencraft.sampiyonlar.champion.Kukla
				|| (!(e instanceof com.kuzencraft.sampiyonlar.champion.LolBirimi)
						&& !(e instanceof com.kuzencraft.sampiyonlar.champion.Yapi)
						&& !(e instanceof com.kuzencraft.sampiyonlar.mac.Totem));
	}

	private static void senkronlaAtisModu() {
		if (hizliAtis != sonHizliAtis) {
			sonHizliAtis = hizliAtis;
			AtisAyari.get().hepsiniAyarla(hizliAtis ? AtisAyari.Mod.HIZLI : AtisAyari.Mod.GOSTERGELI);
		}
	}

	/** {@link AtisAyarEkrani} tarafından ayar güncellenince {@link #hizliAtis} alanını uyumlu tutar. */
	public static void modYenilendi() {
		hizliAtis = sonHizliAtis = AtisAyari.get().hepsiHizliMi();
	}

	public static AtisAyari.Mod yetenekModu(int slot) {
		senkronlaAtisModu();
		return AtisAyari.get().yetenekModu(slot);
	}

	public static AtisAyari.Mod buyuModu(int slot) {
		senkronlaAtisModu();
		return AtisAyari.get().buyuModu(slot);
	}

	/** Bu vanilla tuşu bizim yetenek / eşya / totem tuşlarımızdan biriyle aynı fiziksel tuşta mı? */
	private static boolean bizimTus(KeyMapping h) {
		for (KeyMapping k : TUSLAR) if (h.same(k)) return true;
		for (KeyMapping k : ESYA_TUSLARI) if (h.same(k)) return true;
		return h.same(TOTEM_TUSU);
	}

	/** Bakış doğrultusundaki en yakın canlı (uzak menzilli otomatik saldırı için). */
	private static net.minecraft.world.entity.LivingEntity nisandaki(LocalPlayer p, double menzil, boolean yalnizSampiyon) {
		Vec3 goz = p.getEyePosition(), bakis = p.getLookAngle();
		net.minecraft.world.entity.LivingEntity en = null;
		double enIyi = Double.MAX_VALUE;
		for (net.minecraft.world.entity.LivingEntity e : p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
				p.getBoundingBox().inflate(menzil),
				x -> x != p && x.isAlive() && !x.isSpectator() && !p.isAlliedTo(x) && (!yalnizSampiyon || istemciSampiyonMu(x)))) {
			Vec3 fark = e.getBoundingBox().getCenter().subtract(goz);
			double ileri = fark.dot(bakis);
			if (ileri <= 0 || ileri > menzil + e.getBbWidth()) continue;
			if (fark.subtract(bakis.scale(ileri)).length() > Math.max(0.9, e.getBbWidth() * 0.8)) continue;
			if (ileri < enIyi) {
				enIyi = ileri;
				en = e;
			}
		}
		return en;
	}

	private static void tusTick(Minecraft client) {
		senkronlaAtisModu();
		LocalPlayer oyuncu = client.player;
		// Tek kapı (U1): şampiyon da maç da yoksa aşağıdaki hiçbir tuş iş görmez. TusOku.basis yine her tick çağrılır
		// (tuş kenarı durumu güncel kalsın: kapı açıldığı an basılı duran tuş yeni basış sayılmasın).
		boolean etkin = modEtkin();
		if (!etkin) {
			buyuBekleyen = -1;
			normalBuyuYuva = -1;
		}
		for (int tik = TusOku.basis(YALNIZ_SAMPIYON_TUSU); tik > 0; tik--) {
			if (!etkin || oyuncu == null || client.gui.screen() != null || AtisAyari.get().yalnizSampiyonBasiliTut) continue;
			yalnizSampiyonAcik = !yalnizSampiyonAcik;
			oyuncu.sendOverlayMessage(Component.translatable(
					yalnizSampiyonAcik ? "sampiyonlar.istemci.yalniz_sampiyon_acik" : "sampiyonlar.istemci.yalniz_sampiyon_kapali"));
		}
		for (int tik = TusOku.basis(ATIS_AYAR_TUSU); tik > 0; tik--) {
			if (etkin && oyuncu != null && client.gui.screen() == null) {
				TusOku.basiliSay(ATIS_AYAR_TUSU);
				client.gui.setScreen(new AtisAyarEkrani());
			}
		}
		for (int tik = TusOku.basis(ANTRENMAN_TUSU); tik > 0; tik--) {
			if (etkin && oyuncu != null && client.gui.screen() == null) {
				TusOku.basiliSay(ANTRENMAN_TUSU);
				client.gui.setScreen(new AntrenmanEkrani());
			}
		}
		for (int i = 0; i < BUYU_TUSLARI.length; i++) {
			int tik = TusOku.basis(BUYU_TUSLARI[i]);
			boolean basili = TusOku.basili(BUYU_TUSLARI[i]);
			boolean gonderilebilir = etkin && oyuncu != null && client.gui.screen() == null
					&& ClientPlayNetworking.canSend(com.kuzencraft.sampiyonlar.network.BuyuPayload.TYPE);
			if (buyuBekleyen == i) {
				// Basılı tutulan Sıçrama (nişan göstergesi): bırakınca at; sağ tık / ekran (Esc) iptal
				tik = 0;
				if (!gonderilebilir || client.options.keyUse.isDown()) {
					buyuBekleyen = -1;
					if (oyuncu != null) oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.istemci.yetenek_iptal"));
				} else if (!basili) {
					buyuBekleyen = -1;
					ClientPlayNetworking.send(new com.kuzencraft.sampiyonlar.network.BuyuPayload(i, "",
						com.kuzencraft.sampiyonlar.client.efekt.CubukNisani.hedefId()));
				}
			}
			AtisAyari.Mod bMod = buyuModu(i);
			for (; tik > 0; tik--) {
				if (!gonderilebilir) continue;
				if (bMod == AtisAyari.Mod.NORMAL && sicramaMenzili(i) > 0) {
					normalBuyuYuva = i;
					normalNisanYuva = -1;
					buyuBekleyen = -1;
					break;
				}
				if (basili && buyuBekleyen < 0 && bMod == AtisAyari.Mod.GOSTERGELI && sicramaMenzili(i) > 0) {
					// Konum hedefli büyü (Sıçrama/Flash): yetenekler gibi basılı tutunca nişan göstergesi + duvar önizlemesi,
					// bırakınca atılır (kısa basış da bırakınca atılır); hızlı atış (N) modunda hemen atılır
					buyuBekleyen = i;
					break;
				}
				ClientPlayNetworking.send(new com.kuzencraft.sampiyonlar.network.BuyuPayload(i, "",
						com.kuzencraft.sampiyonlar.client.efekt.CubukNisani.hedefId()));
			}
		}
		for (int tik = TusOku.basis(BUYU_SECIM_TUSU); tik > 0; tik--) {
			if (!etkin || oyuncu == null || client.gui.screen() != null) continue;
			if (EsyaHud.durum.mac()) {
				oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.istemci.buyu_macta"));
			} else {
				client.gui.setScreen(new BuyuSecimEkrani(null));
			}
		}
		for (int tik = TusOku.basis(DUKKAN_TUSU); tik > 0; tik--) {
			if (oyuncu != null && client.gui.screen() == null && EsyaHud.durum.mac()) client.gui.setScreen(new DukkanEkrani());
		}
		for (int tik = TusOku.basis(HEDEF_TUSU); tik > 0; tik--) {
			if (oyuncu != null && client.gui.screen() == null && EsyaHud.durum.mac()) DukkanEkrani.hedefParcasiAl();
		}
		for (int tik = TusOku.basis(GERI_CAGIR_TUSU); tik > 0; tik--) {
			if (etkin && oyuncu != null && client.gui.screen() == null
					&& ClientPlayNetworking.canSend(com.kuzencraft.sampiyonlar.network.GeriCagirPayload.TYPE)) {
				ClientPlayNetworking.send(com.kuzencraft.sampiyonlar.network.GeriCagirPayload.INSTANCE);
			}
		}
		for (int tik = TusOku.basis(MOD_TUSU); tik > 0; tik--) {
			if (!etkin) continue;
			hizliAtis = !hizliAtis;
			sonHizliAtis = hizliAtis;
			AtisAyari.get().hepsiniAyarla(hizliAtis ? AtisAyari.Mod.HIZLI : AtisAyari.Mod.GOSTERGELI);
			if (oyuncu != null) {
				oyuncu.sendOverlayMessage(Component.translatable(hizliAtis ? "sampiyonlar.istemci.atis_hizli" : "sampiyonlar.istemci.atis_gostergeli"));
			}
		}
		boolean oynanabilir = etkin && oyuncu != null && client.gui.screen() == null && !PingIstemci.pingBasili();
		if (!oynanabilir) {
			nisanYuva = -1;
			normalNisanYuva = -1;
			normalBuyuYuva = -1;
			Gosterge.aktif = null;
		}
		// Ctrl + tuş yalnız harcanacak yetenek puanı varken derece artırır (U4: Sol Ctrl vanilyada koşma; koşarken basılan
		// 1-4 yetenek atmıyordu). Puan varken başlayan geliştirme Ctrl bırakılana dek sürer: son puan harcanınca hâlâ basılı
		// duran Ctrl ile sıradaki tuş yanlışlıkla yetenek atmasın.
		boolean ctrl = TusOku.basili(GELISTIR_TUSU);
		if (!ctrl) gelistirModu = false;
		else if (stat.puan() > 0) gelistirModu = true;
		boolean gelistir = ctrl && gelistirModu;
		boolean kendine = TusOku.basili(KENDINE_TUSU);
		for (int slot = 0; slot < TUSLAR.length; slot++) {
			int tik = TusOku.basis(TUSLAR[slot]);
			boolean basili = TusOku.basili(TUSLAR[slot]);
			if (oynanabilir && gelistir) {
				// Ctrl + tuş: yetenek geliştir (atma)
				for (int i = 0; i < tik; i++) {
					if (ClientPlayNetworking.canSend(com.kuzencraft.sampiyonlar.network.DereceArtirPayload.TYPE)) {
						derecePaketi++;
						ClientPlayNetworking.send(new com.kuzencraft.sampiyonlar.network.DereceArtirPayload(slot));
					}
				}
				if (nisanYuva == slot) nisanYuva = -1;
				if (normalNisanYuva == slot) normalNisanYuva = -1;
			} else if (oynanabilir && tutulabilir(slot)) {
				// Basılı tutulabilen yetenek (LoL "tut" biçimi): basınca hemen at, bırakınca bildir
				for (int i = 0; i < tik; i++) gonder(oyuncu, slot, kendine);
				if (nisanYuva == slot) nisanYuva = -1;
				if (normalNisanYuva == slot) normalNisanYuva = -1;
				if ((ONCEKI[slot] || tik > 0) && !basili
						&& ClientPlayNetworking.canSend(com.kuzencraft.sampiyonlar.network.YetenekBirakPayload.TYPE)) {
					ClientPlayNetworking.send(new com.kuzencraft.sampiyonlar.network.YetenekBirakPayload(slot));
				}
			} else if (oynanabilir && kendine) {
				// Alt + tuş: gösterge ve normal atışı atlayıp doğrudan kendine atış gönder
				for (int i = 0; i < tik; i++) gonder(oyuncu, slot, true);
				if (nisanYuva == slot) nisanYuva = -1;
				if (normalNisanYuva == slot) normalNisanYuva = -1;
			} else if (oynanabilir) {
				AtisAyari.Mod mod = yetenekModu(slot);
				Nisan n = nisan(slot);
				boolean goster = mod != AtisAyari.Mod.HIZLI && n.tur() != Nisan.Tur.YOK && !haritadanSecer(slot); // harita açan yetenekte nişan yok
				if (!goster) {
					// Hızlı atış (veya göstergesiz yetenek): her basışta bir kez
					for (int i = 0; i < tik; i++) if (!nisandakiDosta(oyuncu, slot)) gonder(oyuncu, slot, false);
					// Gösterge açıkken yetenek göstergesiz olduysa (ör. Rüzgar Kılıcı E'si sürerken Q): bırakmayı bekleme, hemen at
					if (nisanYuva == slot) {
						if (tik == 0) gonder(oyuncu, slot, false);
						nisanYuva = -1;
					}
					if (normalNisanYuva == slot) {
						if (tik == 0) gonder(oyuncu, slot, false);
						normalNisanYuva = -1;
					}
				} else if (mod == AtisAyari.Mod.NORMAL) {
					if (tik > 0) {
						normalNisanYuva = slot;
						nisanYuva = -1;
						normalBuyuYuva = -1;
					}
				} else if (basili && !ONCEKI[slot]) {
					nisanYuva = slot; // basıldı: göstergeyi aç
					normalNisanYuva = -1;
				} else if (!basili && (ONCEKI[slot] || tik > 0)) {
					// bırakıldı (ya da aynı tick içinde basılıp bırakıldı): at
					if (nisanYuva == slot || (tik > 0 && !ONCEKI[slot])) gonder(oyuncu, slot, false);
					if (nisanYuva == slot) nisanYuva = -1;
				}
			}
			ONCEKI[slot] = basili;
		}
		// Sağ tık nişanı iptal eder (LoL'deki gibi)
		if ((nisanYuva >= 0 || normalNisanYuva >= 0 || normalBuyuYuva >= 0) && client.options.keyUse.isDown()) {
			nisanYuva = -1;
			normalNisanYuva = -1;
			normalBuyuYuva = -1;
			if (oyuncu != null) oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.istemci.yetenek_iptal"));
		}
		int aktifNisan = normalNisanYuva >= 0 ? normalNisanYuva : nisanYuva;
		if (oynanabilir && aktifNisan >= 0) {
			Gosterge.aktif = nisan(aktifNisan);
			Gosterge.hareketYonu = hareketYonu(oyuncu);
		} else {
			Gosterge.aktif = null;
		}
		// Duvar aşan atılma önizlemesi (basılı tutunca duvar saydam, iniş işaretli): yetenek göstergesi ya da bekleyen Sıçrama
		Vec3 onizYon = null;
		double onizMenzil = 0;
		int aktifBuyu = normalBuyuYuva >= 0 ? normalBuyuYuva : buyuBekleyen;
		if (oynanabilir && aktifNisan >= 0 && Gosterge.aktif != null && Gosterge.aktif.duvarAsar()) {
			if (Gosterge.aktif.tur() == Nisan.Tur.ALAN) {
				// Konuma sıçrama (Roket Zıplayışı): bakış duvara çarpıyorsa sunucuyla aynı uzaklıkta duvarın ardı
				double d = DuvarAsimi.alanNisaniUzakligi(oyuncu.level(), oyuncu, oyuncu.getEyePosition(), oyuncu.getLookAngle(), Gosterge.aktif.menzil());
				if (d > 0) {
					onizYon = bakisDuz(oyuncu);
					onizMenzil = d;
				}
			} else {
				Vec3 h = Gosterge.hareketYonu;
				onizYon = h.lengthSqr() > 1.0E-4 ? h : bakisDuz(oyuncu);
				onizMenzil = Gosterge.aktif.menzil();
			}
		} else if (oynanabilir && aktifBuyu >= 0) {
			onizYon = bakisDuz(oyuncu);
			onizMenzil = sicramaMenzili(aktifBuyu);
			Gosterge.aktif = Nisan.yon(onizMenzil).duvarAsan();
			Gosterge.hareketYonu = Vec3.ZERO;
		}
		if (!oynanabilir) {
			buyuBekleyen = -1;
			normalBuyuYuva = -1;
		}
		DuvarOnizleme.tick(oyuncu, onizYon, onizMenzil);
	}

	/** Nişan göstergesiyle basılı tutulan Sıçrama'nın büyü yuvası (-1 = yok). */
	static int buyuBekleyen = -1;
	/** Ctrl, yetenek puanı varken basıldı: bırakılana dek 1-4 derece artırır (atmaz). */
	private static boolean gelistirModu;

	/** {@link IstemciDurumu}: açık nişan, bekleyen Sıçrama ve tuş kenarları başka dünyaya taşınmasın. */
	static void tuslariSifirla() {
		nisanYuva = -1;
		normalNisanYuva = -1;
		buyuBekleyen = -1;
		normalBuyuYuva = -1;
		yalnizSampiyonAcik = false;
		gelistirModu = false;
		java.util.Arrays.fill(ONCEKI, false);
		Gosterge.aktif = null;
	}

	/** Normal atış modunda şu an sol tık bekleyen yetenek yuvası (-1 = yok). */
	public static int normalNisanYuva() {
		return normalNisanYuva;
	}

	/** Bu büyü yuvası Sıçrama ise menzili (blok), değilse 0. */
	private static double sicramaMenzili(int yuva) {
		var d = BuyuHud.durum;
		if (yuva >= d.buyuler().size() || !"sicrama".equals(d.buyuler().get(yuva))) return 0;
		return com.kuzencraft.sampiyonlar.stat.LolVeri.blok(
				com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.buyu("sicrama").get("menzil").getAsDouble());
	}

	/** Bakışın yatay doğrultusu (sunucudaki Sıçrama ile aynı). */
	private static Vec3 bakisDuz(LocalPlayer p) {
		Vec3 b = p.getLookAngle();
		Vec3 d = new Vec3(b.x, 0, b.z);
		return d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
	}

	private static boolean tutulabilir(int slot) {
		Champion c = ChampionRegistry.get(durum.sampiyon());
		return c != null && c.tutulabilir(slot);
	}

	/** Maçta hedefi haritadan seçilen yetenek ({@code champion/HaritaHedefi}): basınca harita açılır. */
	private static boolean haritadanSecer(int slot) {
		Champion c = ChampionRegistry.get(durum.sampiyon());
		return c != null && c.haritaHedefi(slot) != com.kuzencraft.sampiyonlar.champion.HaritaHedefi.Tur.YOK && Gorus.macta();
	}

	/**
	 * Hızlı atışta evrensel dost hedefli yetenek (Birlik Halinde): nişandaki dost şampiyona ekransız gider.
	 *
	 * @return gönderildi; değilse olağan tuş yolu (sunucu {@link DostSecimEkrani} açtırır, hedefi kimse seçmez)
	 */
	private static boolean nisandakiDosta(LocalPlayer oyuncu, int slot) {
		if (yetenekModu(slot) != AtisAyari.Mod.HIZLI || !Gorus.macta()) return false;
		Champion c = ChampionRegistry.get(durum.sampiyon());
		if (c == null || c.haritaHedefi(slot) != com.kuzencraft.sampiyonlar.champion.HaritaHedefi.Tur.DOST) return false;
		int dost = DostSecimEkrani.nisandaki(oyuncu, nisan(slot).menzil());
		if (dost < 0) return false;
		yetenekPaketi++;
		DostSecimEkrani.gonder(slot, dost);
		return true;
	}

	private static Nisan nisan(int slot) {
		DurumPayload d = durum;
		Champion c = OduncHud.yuvaSampiyonu(ChampionRegistry.get(d.sampiyon()), slot); // ödünç kit: yuvanın sahibi
		if (c == null) return Nisan.YOK;
		int[] aktif = d.aktifSureler().stream().mapToInt(Integer::intValue).toArray();
		return c.nisan(slot, aktif);
	}

	/** WASD girdisinin dünya koordinatındaki yatay yönü (girdi yoksa sıfır). */
	private static Vec3 hareketYonu(LocalPlayer oyuncu) {
		Vec2 girdi = oyuncu.input.getMoveVector(); // x = sağ/sol (sol +), y = ileri/geri (ileri +)
		float yaw = oyuncu.getYRot() * Mth.DEG_TO_RAD;
		float sin = Mth.sin(yaw);
		float cos = Mth.cos(yaw);
		Vec3 v = new Vec3(girdi.x * cos - girdi.y * sin, 0, girdi.y * cos + girdi.x * sin);
		return v.lengthSqr() < 1.0E-4 ? Vec3.ZERO : v.normalize();
	}

	/** Yeteneği sunucuya gönderir (WASD yönüyle, atılmalar için). */
	/** Testler için: gönderilen yetenek paketi sayısı (basılı tuş tek paket: H6). */
	public static volatile int yetenekPaketi;
	/** Testler için: yetenek paketine dönüşen sol tık sayısı ({@link CephaneHud#solTikYuvasi}). */
	public static volatile int solTikYetenek;
	/** Testler için: gönderilen derece artırma paketi sayısı. */
	public static volatile int derecePaketi;

	private static void gonder(LocalPlayer oyuncu, int slot) {
		gonder(oyuncu, slot, false);
	}

	private static void gonder(LocalPlayer oyuncu, int slot, boolean kendine) {
		if (!ClientPlayNetworking.canSend(YetenekKullanPayload.TYPE)) return;
		yetenekPaketi++;
		Vec3 y = hareketYonu(oyuncu);
		int bayraklar = (yalnizSampiyonEtkin() ? YetenekKullanPayload.BAYRAK_YALNIZ_SAMPIYON : 0)
				| (kendine ? YetenekKullanPayload.BAYRAK_KENDINE : 0);
		ClientPlayNetworking.send(new YetenekKullanPayload(slot, (float) y.x, (float) y.z, bayraklar,
				kendine ? -1 : com.kuzencraft.sampiyonlar.client.efekt.CubukNisani.hedefId()));
	}

	static Minecraft mc() {
		return Minecraft.getInstance();
	}
}
