package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KilitKonumu;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.SurumIstemci;
import com.kuzencraft.sampiyonlar.client.VurusHissi;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.BuyuPayload;
import com.kuzencraft.sampiyonlar.network.DereceArtirPayload;
import com.kuzencraft.sampiyonlar.network.DukkanPayload;
import com.kuzencraft.sampiyonlar.network.IsinlanmaPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.OtomatikSaldiriPayload;
import com.kuzencraft.sampiyonlar.network.PaketSiniri;
import com.kuzencraft.sampiyonlar.network.PingPayload;
import com.kuzencraft.sampiyonlar.network.RunPayload;
import com.kuzencraft.sampiyonlar.network.SecimPayload;
import com.kuzencraft.sampiyonlar.network.SurumKontrol;
import com.kuzencraft.sampiyonlar.network.SurumPayload;
import com.kuzencraft.sampiyonlar.network.VurusPayload;
import com.kuzencraft.sampiyonlar.network.YetenekBirakPayload;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * İstemciden gelen paketlerin sunucuda doğrulanması (İ4 hile kapatma: G1, G2, G3, G5, G6; T10). Ayrılmış sunucu (25595):
 * her istek gerçek ağ paketiyle gider (yetenek testlerinin aksine alıcılar atlanmaz). Değiştirilmiş istemciyi taklit etmek
 * için paketler {@link ClientPlayNetworking#send} ile elle yollanır.
 * <ul>
 *   <li>G6: girişte sürüm el sıkışması (eşit sürüm bağlantıyı bozmaz); sonda yanlış sürüm → çevrilmiş mesajla atılır.</li>
 *   <li>G1: çalıdaki rakibe kimlikle saldırı: hasar yok, cevap (menzil dışı dahil) yok; görünen rakipte ikisi de var.</li>
 *   <li>G3: sersem / havada / bastırılmış iken eşya (iksir) ve totem kullanılamaz; KK bitince kullanılır.</li>
 *   <li>T10: geçersiz yuva, NaN, bilinmeyen kimlik: sunucu ayakta, altın ve envanter değişmez.</li>
 *   <li>G5: sel (tek tick'te 200 paket): fazlası düşer, oyuncu bağlı kalır, sonra paketler yine işlenir.</li>
 *   <li>G2: maç sürerken {@code /sampiyon takim} reddedilir (takımsız oyuncu da giremez).</li>
 *   <li>F2: hedefli yetenek nişanı ({@code Hedefleme.nisanAlinan}) çalıdaki rakibe kilitlenmez, görünene kilitlenir.</li>
 *   <li>F3: köklü / yere bağlıyken ışınlanma yeteneği paketi: çalışmaz, bekleme ve mana harcanmaz.</li>
 *   <li>G4: sersem/köklüyken istemci kendini kaydırır (tek pakette, sürünerek, yukarı): sunucuda konum izin payında kalır,
 *       istemci geri çekilir; sunucu çekmesi ve ışınlaması serbest; kilit bitince aynı kayma kabul edilir.</li>
 *   <li>G7: sis paketi yalnız takımın bir kez gördüğü birimleri taşır; maçta takımsız oyuncu ortak sise tabidir (rakip kukla
 *       gönderilmez, noktası sisli), op + izleyici modu tam görür, op hayatta kalma modunda yine sisli.</li>
 * </ul>
 */
public class PaketDogrulamaTest implements FabricClientGameTest {
	private final List<String> hatalar = new ArrayList<>();
	private ClientGameTestContext c;
	private TestDedicatedServerContext s;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		Properties ayar = new Properties();
		ayar.setProperty("server-port", TestTabani.port(25595));
		ayar.setProperty("level-name", "sampiyonlar_paket_testi");
		boolean dalga = Minyonlar.dalgalarKapali, pasif = Dukkan.pasifAltinKapali;
		Minyonlar.dalgalarKapali = true;
		Dukkan.pasifAltinKapali = true;
		try (TestDedicatedServerContext sunucu = c.worldBuilder().createServer(ayar)) {
			s = sunucu;
			int dogrulanan0 = SurumKontrol.dogrulanan;
			TestDedicatedServerConnection baglanti = s.connect();
			try {
				baglanti.waitForChunksRender();
				surumEsit(dogrulanan0);
				macKur();
				dukkanTusu();
				gizliHedef();
				kkKapisi();
				kokluAtilma();
				kilitKonumu();
				sisPaketi();
				takimsizSis();
				gecersizPaketler();
				sel();
				takimKomutu();
				s.runOnServer(sv -> Mac.iptal(sv));
				c.waitTicks(5);
				surumUyusmazligi(); // son adım: bağlantıyı keser
			} finally {
				// Atılmadıysa (ya da araya hata girdiyse) bağlantıyı düzgün kapat; atıldıysa close() "önceden koptu" diye düşer
				if (c.computeOnClient(mc -> mc.level != null)) baglanti.close();
				else c.setScreen(() -> new TitleScreen());
			}
			surumZamanAsimi(); // yeni bağlantı: cevap vermeyen istemci
		} finally {
			Minyonlar.dalgalarKapali = dalga;
			Dukkan.pasifAltinKapali = pasif;
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Paket doğrulama testleri başarısız: " + hatalar);
	}

	// --- G6: sürüm el sıkışması -----------------------------------------------------------------------

	private void surumEsit(int dogrulanan0) {
		boolean tamam = false;
		for (int i = 0; i < 40 && !tamam; i++) {
			c.waitTick();
			tamam = SurumKontrol.dogrulanan > dogrulanan0;
		}
		String sunucuda = SurumIstemci.sunucuSurumu;
		kontrol("surum: el sikismasi yapildi, esit surum (" + SurumKontrol.SURUM + ")", SurumKontrol.dogrulanan - dogrulanan0,
				tamam && SurumKontrol.SURUM.equals(sunucuda));
		c.waitTicks(20);
		boolean bagli = c.computeOnClient(mc -> mc.level != null) && s.computeOnServer(sv -> sv.getPlayerList().getPlayers().size() == 1);
		kontrol("surum: esit surumde baglanti suruyor", bagli ? 1 : 0, bagli);
	}

	private void surumUyusmazligi() {
		gonder(new SurumPayload("0.0.0-eski"));
		boolean koptu = false;
		for (int i = 0; i < 100 && !koptu; i++) {
			c.waitTick();
			koptu = c.computeOnClient(mc -> mc.level == null && mc.gui.screen() instanceof DisconnectedScreen);
		}
		String sebep = koptu ? c.computeOnClient(mc -> {
			try {
				var alan = DisconnectedScreen.class.getDeclaredField("details");
				alan.setAccessible(true);
				return ((DisconnectionDetails) alan.get(mc.gui.screen())).reason().getString();
			} catch (ReflectiveOperationException e) {
				return "?";
			}
		}) : "";
		String beklenen = I18n.get("sampiyonlar.surum.uyusmuyor", SurumKontrol.SURUM, "0.0.0-eski");
		c.takeScreenshot("paket-surum-uyusmazligi");
		System.out.println("[PAKET] atilma mesaji: " + sebep.replace('\n', '|'));
		kontrol("surum: uyusmazlikta baglanti cevrilmis mesajla kesildi", koptu ? 1 : 0,
				koptu && sebep.equals(beklenen) && sebep.contains("0.0.0-eski") && !sebep.contains("sampiyonlar.surum"));
		boolean eski = !I18n.get("sampiyonlar.surum.eski", "x").startsWith("sampiyonlar.");
		kontrol("surum: eski surum mesaji cevrili", eski ? 1 : 0, eski);
	}

	/**
	 * M7: sürüm paketine cevap vermeyen istemci (cevabı yutan değiştirilmiş istemci taklidi) süre dolunca çevrilmiş mesajla
	 * atılır. Süre testte 60 tick'e kısaltılır (varsayılan {@code ag.json → surum.cevapTick}).
	 */
	private void surumZamanAsimi() {
		c.waitTicks(5);
		int z0 = SurumKontrol.zamanAsimi, d0 = SurumKontrol.dogrulanan;
		SurumIstemci.cevapKapali = true;
		SurumKontrol.cevapTick = 60;
		TestDedicatedServerConnection baglanti = s.connect();
		boolean koptu = false;
		try {
			for (int i = 0; i < 200 && !koptu; i++) {
				c.waitTick();
				koptu = c.computeOnClient(mc -> mc.level == null && mc.gui.screen() instanceof DisconnectedScreen);
			}
			String sebep = koptu ? c.computeOnClient(mc -> {
				try {
					var alan = DisconnectedScreen.class.getDeclaredField("details");
					alan.setAccessible(true);
					return ((DisconnectionDetails) alan.get(mc.gui.screen())).reason().getString();
				} catch (ReflectiveOperationException e) {
					return "?";
				}
			}) : "";
			String beklenen = I18n.get("sampiyonlar.surum.cevap_yok", SurumKontrol.SURUM);
			c.takeScreenshot("paket-surum-cevap-yok");
			System.out.println("[PAKET] cevapsiz atilma mesaji: " + sebep.replace('\n', '|'));
			kontrol("surum: cevap vermeyen istemci sure dolunca cevrilmis mesajla atildi", SurumKontrol.zamanAsimi - z0,
					koptu && SurumKontrol.zamanAsimi == z0 + 1 && SurumKontrol.dogrulanan == d0 && sebep.equals(beklenen)
							&& !sebep.contains("sampiyonlar.surum"));
		} finally {
			SurumIstemci.cevapKapali = false;
			SurumKontrol.cevapTick = SurumKontrol.CEVAP_TICK;
			if (c.computeOnClient(mc -> mc.level != null)) baglanti.close();
			else c.setScreen(() -> new TitleScreen());
		}
	}

	// --- U4: çok oyunculuda P dükkânı açar ---------------------------------------------------------------

	/**
	 * Varsayılan P vanilyada sosyal ekran tuşu: çok oyunculuda sosyal ekran açılıp dükkânı engelliyordu. Maçta aynı tuştaki
	 * vanilya eylemi yutulur ({@code SampiyonlarClient.vanilyaYut}), P dükkânı açar.
	 */
	private void dukkanTusu() {
		// Maç envanteri istemciye ulaşsın (dükkân tuşu ancak o zaman iş görür; macKur sunucudaki aşamayı bekler, paketi değil)
		for (int i = 0; i < 100 && !c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.EsyaHud.durum.mac()); i++) c.waitTick();
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(3);
		boolean cakisiyor = c.computeOnClient(mc -> mc.options.keySocialInteractions.same(SampiyonlarClient.DUKKAN_TUSU) && mc.isMultiplayerServer());
		int y0 = c.computeOnClient(mc -> SampiyonlarClient.yutulanVanilya);
		System.out.println("[PAKET] P oncesi: " + c.computeOnClient(mc -> "envanter mac " + com.kuzencraft.sampiyonlar.client.EsyaHud.durum.mac()
				+ ", stat " + SampiyonlarClient.stat.aktif() + ", mod etkin " + SampiyonlarClient.modEtkin()
				+ ", asama " + com.kuzencraft.sampiyonlar.client.MacHud.durum.asama() + ", takim " + com.kuzencraft.sampiyonlar.client.MacHud.durum.takim()
				+ ", ekran " + mc.gui.screen() + ", overlay " + mc.gui.overlay()));
		c.getInput().pressKey(SampiyonlarClient.DUKKAN_TUSU);
		c.waitTicks(4);
		String ekran = c.computeOnClient(mc -> mc.gui.screen() == null ? "yok" : mc.gui.screen().getClass().getSimpleName());
		int yutulan = c.computeOnClient(mc -> SampiyonlarClient.yutulanVanilya) - y0;
		c.takeScreenshot("paket-dukkan-tusu");
		System.out.println("[PAKET] P sonrasi ekran: " + ekran + ", yutulan vanilya basisi " + yutulan + ", varsayilan cakisma " + cakisiyor);
		kontrol("cok oyunculu, varsayilan tuslar: P dukkani acti (sosyal ekran degil)", yutulan,
				cakisiyor && ekran.equals("DukkanEkrani") && yutulan == 1);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(3);
	}

	// --- Maç kurulumu ------------------------------------------------------------------------------------

	private void macKur() {
		s.runCommand("time set noon");
		s.runCommand("gamerule advance_time false");
		s.runCommand("gamemode survival @a");
		s.runCommand("effect give @a minecraft:resistance infinite 255 true");
		s.runOnServer(sv -> {
			VadiNoktalari n = new VadiNoktalari();
			n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
			n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
			VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("execute as @a run vadi katil mavi");
		s.computeOnServer(Mac::baslat);
		c.waitTicks(5);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
		for (int i = 0; i < 200 && Mac.asama() != Mac.Asama.OYUN; i++) c.waitTick();
		c.runOnClient(mc -> mc.gui.setScreen(null));
		kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
	}

	// --- G1: gizli hedefe kimlikle saldırı -------------------------------------------------------------

	private void gizliHedef() {
		// 7×7 çalı (-43..-37, 7..13), ortasında kırmızı kukla; dışarıda (çalısız) ikinci kırmızı kukla
		s.runCommand("fill -43 -60 7 -37 -60 13 minecraft:tall_grass[half=lower]");
		s.runCommand("fill -43 -59 7 -37 -59 13 minecraft:tall_grass[half=upper]");
		int gizli = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(-39.5, -60, 10.5), 0, "kirmizi", false).getId());
		int acik = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(-30.5, -60, 16.5), 0, "kirmizi", false).getId());
		// Oyuncu çalının 6 blok güneyinde (kâşif menzili ~10 blok), çalının dışında
		s.runCommand("tp @a -39.5 -60 16.5 180 0");
		c.waitTicks(20);
		boolean[] d = s.computeOnServer(sv -> new boolean[] {Sis.gizliMi("mavi", kukla(sv, gizli)), Sis.gizliMi("mavi", kukla(sv, acik))});
		boolean istemcideYok = c.computeOnClient(mc -> mc.level.getEntity(gizli) == null);
		kontrol("calidaki kukla mavi takimdan gizli, istemciye gonderilmedi; disaridaki gorunur", d[0] ? 1 : 0, d[0] && !d[1] && istemcideYok);

		// F2: hedefli yetenek nişanı (Hedefleme.nisanAlinan; 15 şampiyonun hedefli yetenekleri) çalıdaki rakibe kilitlenmez
		// (wiki Brush: "All effects that use unit-targeting require sight of the target"); görünen rakibe kilitlenir
		boolean gizliyeKilit = s.computeOnServer(sv -> Hedefleme.nisanAlinan(oyuncu(sv), 12) != null);
		kontrol("calidaki rakibe hedefli yetenek nisani kilitlenmedi (F2)", gizliyeKilit ? 1 : 0, !gizliyeKilit);
		s.runCommand("tp @a -39.5 -60 16.5 -90 0"); // doğuya: açıktaki kukla 9 blok ötede
		c.waitTicks(3);
		int acigaKilit = s.computeOnServer(sv -> {
			var h = Hedefleme.nisanAlinan(oyuncu(sv), 12);
			return h == null ? -1 : h.getId();
		});
		kontrol("gorunen rakibe hedefli yetenek nisani kilitlendi (kontrol)", acigaKilit, acigaKilit == acik);
		s.runCommand("tp @a -39.5 -60 16.5 180 0");
		c.waitTicks(3);

		float[] sonuc = saldir(gizli);
		kontrol("calidaki rakibe kimlikle saldiri (menzilde): hasar yok", sonuc[0] - sonuc[1], sonuc[1] >= sonuc[0]);
		kontrol("calidaki rakibe kimlikle saldiri (menzilde): cevap donmedi", sonuc[2], sonuc[2] == 0);

		float[] gorunen = saldir(acik);
		kontrol("gorunen rakibe saldiri: hasar ve isabet cevabi (kontrol)", gorunen[0] - gorunen[1],
				gorunen[1] < gorunen[0] && gorunen[2] > 0 && VurusHissi.sonHedef == acik);

		// Menzil dışı: gizli hedef cevap almaz (varlığı ele verilmez), görünen hedef "menzil dışı" alır
		s.runCommand("tp @a -39.5 -60 25.5 180 0");
		c.waitTicks(20);
		float[] uzakGizli = saldir(gizli);
		kontrol("calidaki rakip menzil disinda: 'menzil disi' cevabi da donmedi", uzakGizli[2], uzakGizli[2] == 0);
		float[] uzakAcik = saldir(acik);
		kontrol("gorunen rakip menzil disinda: 'menzil disi' cevabi (kontrol)", uzakAcik[2],
				uzakAcik[2] > 0 && VurusHissi.sonSonuc == VurusPayload.MENZIL_DISI);

		// Çalıya girince gizli kukla görünür ve vurulabilir
		s.runCommand("tp @a -39.5 -60 12.5 180 0");
		c.waitTicks(20);
		float[] icerden = saldir(gizli);
		kontrol("caliya girince ayni kukla vurulur (kontrol)", icerden[0] - icerden[1], icerden[1] < icerden[0] && icerden[2] > 0);
		int icerdenKilit = s.computeOnServer(sv -> {
			var h = Hedefleme.nisanAlinan(oyuncu(sv), 12);
			return h == null ? -1 : h.getId();
		});
		kontrol("caliya girince hedefli yetenek nisani kilitlenir (kontrol)", icerdenKilit, icerdenKilit == gizli);
		s.runOnServer(sv -> {
			kukla(sv, gizli).discard();
			kukla(sv, acik).discard();
		});
		s.runCommand("fill -43 -60 7 -37 -59 13 minecraft:air");
	}

	/** İstemciden kimlikle saldırı paketi; {can önce, can sonra, gelen vuruş cevabı}. Saldırı beklemesi sıfırlanır. */
	private float[] saldir(int hedef) {
		s.runOnServer(sv -> {
			var st = com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(oyuncu(sv)).statlar;
			st.sonrakiSaldiri = 0;
		});
		float once = s.computeOnServer(sv -> kukla(sv, hedef).getHealth());
		int sayac0 = c.computeOnClient(mc -> VurusHissi.sayac);
		gonder(new OtomatikSaldiriPayload(hedef));
		float sonra = once;
		int cevap = 0;
		for (int i = 0; i < 25; i++) {
			c.waitTick();
			sonra = s.computeOnServer(sv -> kukla(sv, hedef).getHealth());
			cevap = c.computeOnClient(mc -> VurusHissi.sayac) - sayac0;
		}
		return new float[] {once, sonra, cevap};
	}

	// --- G3: kitle kontrol kapısı ----------------------------------------------------------------------

	private void kkKapisi() {
		s.runCommand("tp @a 20.5 -60 20.5 0 60");
		c.waitTicks(10);
		String[] adlar = {"sersem", "havada", "bastirilmis"};
		for (int tur = 0; tur < 3; tur++) {
			final int t = tur;
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				var ist = Mac.istatistik(p);
				ist.esyalar.set(0, "can_iksiri");
				ist.adetler[0] = 1;
				ist.esyalar.set(Totemler.YUVA, Totemler.GIZLI);
				ist.adetler[Totemler.YUVA] = 1;
				p.setHealth(p.getMaxHealth() * 0.5F);
				switch (t) {
					case 0 -> KitleKontrol.sersemlet(p, 60);
					case 1 -> KitleKontrol.havayaKaldir(p, 60, 0.5);
					default -> KitleKontrol.bastir(p, 60);
				}
			});
			int totem0 = s.computeOnServer(sv -> Totemler.canli().size());
			gonder(new DukkanPayload(DukkanPayload.KULLAN, "", 0));
			gonder(new DukkanPayload(DukkanPayload.KULLAN, "", Totemler.YUVA));
			c.waitTicks(5);
			int[] d = s.computeOnServer(sv -> {
				var ist = Mac.istatistik(oyuncu(sv));
				return new int[] {ist.adetler[0], ist.adetler[Totemler.YUVA], Totemler.canli().size()};
			});
			kontrol(adlar[t] + ": iksir ve totem kullanilamadi", d[0] + d[1], d[0] == 1 && d[1] == 1 && d[2] == totem0);
			s.runOnServer(sv -> {
				KitleKontrol.arindir(oyuncu(sv));
				KitleKontrol.bastirmaKaldir(oyuncu(sv));
			});
			c.waitTicks(70); // havaya kaldırma düşüşü, arınma
		}
		boolean serbest = s.computeOnServer(sv -> !KitleKontrol.esyaKullanamaz(oyuncu(sv)));
		gonder(new DukkanPayload(DukkanPayload.KULLAN, "", 0));
		c.waitTicks(5);
		int iksir = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).adetler[0]);
		kontrol("KK bitince iksir kullanildi (kontrol)", iksir, serbest && iksir == 0);
	}

	// --- F3: köklü / yere bağlıyken hareket yeteneği -----------------------------------------------------------------

	/**
	 * Köklü ya da yere bağlıyken Gizemli Göç (ışınlanma) paketi: yetenek çalışmaz, bekleme başlamaz, mana harcanmaz, konum
	 * aynı (wiki Root "unable to ... activate movement spells"; wiki Blink "cannot be cast while under the effects of
	 * ground or root"). Kök kalkınca aynı paket ışınlar (kontrol).
	 */
	private void kokluAtilma() {
		s.runCommand("tp @a 20.5 -60 20.5 0 0");
		c.waitTicks(5);
		String[] adlar = {"kokluyken", "yere bagliyken"};
		for (int tur = 0; tur < 2; tur++) {
			final int t = tur;
			eHazirla();
			double[] once = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				if (t == 0) KitleKontrol.kokle(p, 60);
				else com.kuzencraft.sampiyonlar.champion.AtilmaEngeli.yereBagla(p, 60);
				return new double[] {p.getX(), p.getZ(), com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(p).statlar.mana};
			});
			gonder(new YetenekKullanPayload(2, 0, 0));
			c.waitTicks(5);
			double[] sonra = eSonuc();
			double yol = Math.hypot(sonra[0] - once[0], sonra[1] - once[1]);
			kontrol(adlar[t] + " Gizemli Goc: isinlanmadi, bekleme ve mana harcanmadi (F3; bekleme " + (int) sonra[3] + ", mana "
					+ (int) once[2] + "->" + (int) sonra[2] + ", yol)", yol, yol < 0.3 && sonra[3] == 0 && sonra[2] == once[2]);
			s.runOnServer(sv -> {
				KitleKontrol.arindir(oyuncu(sv));
				com.kuzencraft.sampiyonlar.champion.AtilmaEngeli.hepsiniTemizle();
			});
			c.waitTicks(3);
		}
		eHazirla();
		double[] once = s.computeOnServer(sv -> new double[] {oyuncu(sv).getX(), oyuncu(sv).getZ()});
		gonder(new YetenekKullanPayload(2, 0, 0));
		c.waitTicks(5);
		double[] sonra = eSonuc();
		double yol = Math.hypot(sonra[0] - once[0], sonra[1] - once[1]);
		kontrol("kok kalkinca Gizemli Goc isinladi, bekleme basladi (kontrol; bekleme " + (int) sonra[3] + ", yol)", yol,
				yol > 2 && sonra[3] > 0);
	}

	/** Gizemli Göç (E) öğrenilmiş, mana dolu, beklemesiz. */
	private void eHazirla() {
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			var st = com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(p).statlar;
			st.derece[2] = Math.max(1, st.derece[2]);
			st.mana = st.maxMana();
			com.kuzencraft.sampiyonlar.champion.AbilityManager.sayaclariSifirla(p);
		});
	}

	/** {x, z, mana, E beklemesi} */
	private double[] eSonuc() {
		return s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			var durum = com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(p);
			return new double[] {p.getX(), p.getZ(), durum.statlar.mana, durum.sayaclar[2]};
		});
	}

	// --- G4: kilitliyken istemci tarafı yürüme -----------------------------------------------------------------

	private void kilitKonumu() {
		s.runCommand("tp @a 20.5 -60 -20.5 0 0");
		c.waitTicks(10);
		int red0 = s.computeOnServer(sv -> KilitKonumu.reddedilen);
		s.runOnServer(sv -> KitleKontrol.sersemlet(oyuncu(sv), 400));
		c.waitTicks(3);
		Vec3 capa = sunucuKonum();
		// Tek pakette 4 blok (vanilla 10 bloğa kadar kabul ederdi)
		istemciKaydir(4, 0, 0);
		c.waitTicks(5);
		double d1 = yatay(sunucuKonum(), capa), i1 = yatay(istemciKonum(), capa);
		int red1 = s.computeOnServer(sv -> KilitKonumu.reddedilen);
		kontrol("sersemken istemci 4 blok kaydi: sunucuda konum sabit, istemci geri cekildi", d1, d1 < 0.3 && i1 < 0.5 && red1 > red0);
		// Sürünme: tick başına 0.3 blok
		for (int i = 0; i < 15; i++) {
			istemciKaydir(0.3, 0, 0);
			c.waitTick();
		}
		c.waitTicks(5);
		double d2 = yatay(sunucuKonum(), capa);
		kontrol("sersemken surunme (15 x 0.3 blok): sunucuda izin payi (" + KilitKonumu.YATAY_ESIK + ") icinde", d2,
				d2 <= KilitKonumu.YATAY_ESIK + 0.05);
		// Sürünme + vanilla geri alma döngüsü: her adımda sunucu "moved wrongly/too quickly" gibi oyuncuyu son geçerli
		// konumuna ışınlar (aynı ServerGamePacketListenerImpl.teleport yolu); bu ışınlama çapayı taşımamalı
		for (int i = 0; i < 15; i++) {
			istemciKaydir(0.3, 0, 0);
			c.waitTick();
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot());
			});
			c.waitTicks(2);
		}
		c.waitTicks(5);
		double d3 = yatay(sunucuKonum(), capa);
		kontrol("sersemken surunme + vanilla geri alma isinlamasi dongusu: capa yerinde, izin payi icinde", d3,
				d3 <= KilitKonumu.YATAY_ESIK + 0.05);
		// Yukarı (uçma)
		Vec3 yer = sunucuKonum();
		istemciKaydir(0, 3, 0);
		double dy = -9;
		for (int i = 0; i < 8; i++) {
			c.waitTick();
			dy = Math.max(dy, sunucuKonum().y - yer.y);
		}
		kontrol("sersemken 3 blok yukari: reddedildi", dy, dy < KilitKonumu.DIKEY_ESIK);
		// Sunucu kaynaklı hareket serbest: çekme
		c.waitTicks(5);
		Vec3 once = sunucuKonum();
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Hareket.cek(oyuncu(sv), once.add(0, 0, 10), 1.0));
		c.waitTicks(25);
		double d4 = yatay(sunucuKonum(), once);
		kontrol("sersemken sunucu cekmesi (Hareket.cek) uygulandi", d4, d4 > 1.5);
		// Sunucu ışınlaması kalır; yeni yerde yine kilitli
		Vec3 isin = sunucuKonum().add(5, 0, 0);
		s.runOnServer(sv -> oyuncu(sv).teleportTo(isin.x, isin.y, isin.z));
		c.waitTicks(40);
		double d5 = yatay(sunucuKonum(), isin);
		istemciKaydir(4, 0, 0);
		c.waitTicks(5);
		double d5b = yatay(sunucuKonum(), isin);
		kontrol("sersemken sunucu isinlamasi kalir, yeni yerde yine kilitli", d5 + d5b, d5 < 0.3 && d5b < 0.3);
		// Kökleme de aynı
		s.runOnServer(sv -> {
			KitleKontrol.arindir(oyuncu(sv));
			KitleKontrol.kokle(oyuncu(sv), 200);
		});
		c.waitTicks(3);
		Vec3 kok = sunucuKonum();
		istemciKaydir(0, 0, 4);
		c.waitTicks(5);
		double d6 = yatay(sunucuKonum(), kok);
		kontrol("kokluyken istemci 4 blok kaydi: sunucuda konum sabit", d6, d6 < 0.3);
		// Kontrol: kilit bitince aynı kayma kabul edilir
		s.runOnServer(sv -> KitleKontrol.arindir(oyuncu(sv)));
		c.waitTicks(3);
		Vec3 serbest = sunucuKonum();
		istemciKaydir(3, 0, 0);
		c.waitTicks(5);
		double d7 = yatay(sunucuKonum(), serbest);
		kontrol("kilit bitince ayni kayma kabul edildi (kontrol)", d7, d7 > 2.5);
	}

	private void istemciKaydir(double dx, double dy, double dz) {
		c.runOnClient(mc -> mc.player.setPos(mc.player.getX() + dx, mc.player.getY() + dy, mc.player.getZ() + dz));
	}

	private Vec3 sunucuKonum() {
		return s.computeOnServer(sv -> oyuncu(sv).position());
	}

	private Vec3 istemciKonum() {
		return c.computeOnClient(mc -> mc.player.position());
	}

	private static double yatay(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	// --- G7: sis paketi ve takımsız oyuncu -------------------------------------------------------------------

	private void sisPaketi() {
		s.runCommand("tp @a -20.5 -60 -40.5 180 0");
		// B: çalıda, mavi takım hiç görmedi
		s.runCommand("fill -28 -60 -49 -24 -60 -45 minecraft:tall_grass[half=lower]");
		s.runCommand("fill -28 -59 -49 -24 -59 -45 minecraft:tall_grass[half=upper]");
		int a = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(-16.5, -60, -46.5), 0, "kirmizi", false).getId());
		int b = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(-25.5, -60, -46.5), 0, "kirmizi", false).getId());
		c.waitTicks(20);
		boolean[] once = s.computeOnServer(sv -> new boolean[] {Sis.gizliMi("mavi", kukla(sv, a)), Sis.gizliMi("mavi", kukla(sv, b)),
				Sis.gorulenler("mavi").contains(b)});
		kontrol("sis paketi: A gorunur, B (calida) gizli ve hic gorulmedi", 0, !once[0] && once[1] && !once[2]);
		// A da çalıya girer (görülmüştü)
		s.runCommand("fill -19 -60 -49 -15 -60 -45 minecraft:tall_grass[half=lower]");
		s.runCommand("fill -19 -59 -49 -15 -59 -45 minecraft:tall_grass[half=upper]");
		c.waitTicks(20);
		boolean ikisiGizli = s.computeOnServer(sv -> Sis.gizliMi("mavi", kukla(sv, a)) && Sis.gizliMi("mavi", kukla(sv, b)));
		boolean aListede = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.Gorus.sisListesinde(a));
		boolean bListede = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.Gorus.sisListesinde(b));
		kontrol("sis paketi: gorulup sise giren A listede, hic gorulmemis B listede degil", (aListede ? 1 : 0) + (bListede ? 2 : 0),
				ikisiGizli && aListede && !bListede);
		s.runOnServer(sv -> {
			kukla(sv, a).discard();
			kukla(sv, b).discard();
		});
		s.runCommand("fill -28 -60 -49 -15 -59 -45 minecraft:air");
	}

	private void takimsizSis() {
		s.runCommand("tp @a 0.5 -60 -40.5 180 0");
		int k = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(0.5, -60, -46.5), 0, "kirmizi", false).getId());
		c.waitTicks(20);
		boolean gorur = c.computeOnClient(mc -> mc.level.getEntity(k) != null);
		kontrol("takimli (mavi) oyuncu yakindaki rakip kuklayi goruyor (kontrol)", gorur ? 1 : 0, gorur);
		String ad = s.computeOnServer(sv -> oyuncu(sv).getScoreboardName());
		boolean op0 = s.computeOnServer(sv -> oyuncu(sv).permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER));
		s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		c.waitTicks(20);
		boolean[] d = takimsizBekle(k, x -> x[0] && !x[1] && !x[2]);
		// Tanı (kararsızdı): hangi koşul tutmadı
		String tani = s.computeOnServer(sv -> "takimsiz=" + Sis.TAKIMSIZ + " op=" + op0 + " gizle=" + d[0] + " alir=" + d[1] + " istemcide=" + d[2]
				+ " sisAktif=" + Sis.aktif() + " kadroTakimi=" + Mac.katilimciTakimi(oyuncu(sv)) + " takim=" + Takimlar.takimi(oyuncu(sv))
				+ " asama=" + Mac.asama() + " mod=" + oyuncu(sv).gameMode() + " boyut=" + oyuncu(sv).level().dimension().identifier());
		System.out.println("[PAKET] takimsiz tani: " + tani);
		kontrol("macta takimsiz oyuncu (op degil, hayatta kalma): rakip kukla gonderilmedi, noktasi da sisli", 0,
				Sis.TAKIMSIZ.equals("yetkili") && !op0 && d[0] && !d[1] && !d[2]);
		// k, oyuncu maviyken iki takımca da görüldü (ortak taraf için "görülmüş"); takımsızken konan k2 hiç görülmedi
		int k2 = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(4.5, -60, -46.5), 0, "kirmizi", false).getId());
		c.waitTicks(20);
		boolean[] d2 = takimsizBekle(k2, x -> x[0] && !x[2]);
		boolean listede = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.Gorus.sisListesinde(k2));
		kontrol("takimsizken konan kukla: gonderilmedi, sis paketinde kimligi de yok", listede ? 1 : 0, d2[0] && !d2[2] && !listede);
		s.runOnServer(sv -> kukla(sv, k2).discard());
		// Op + izleyici modu: tam görüş (hakem/yayıncı)
		s.runCommand("op " + ad);
		s.runCommand("gamemode spectator " + ad);
		c.waitTicks(20);
		boolean[] op = takimsizBekle(k, x -> !x[0] && x[1] && x[2]);
		kontrol("takimsiz op izleyici modunda her seyi gorur", 0, !op[0] && op[1] && op[2]);
		// Op ama hayatta kalma modu: yine ortak sis
		s.runCommand("gamemode survival " + ad);
		c.waitTicks(20);
		boolean[] opHayatta = takimsizBekle(k, x -> x[0] && !x[1] && !x[2]);
		kontrol("takimsiz op hayatta kalma modunda yine ortak siste", 0, opHayatta[0] && !opHayatta[1] && !opHayatta[2]);
		s.runCommand("deop " + ad);
		s.runOnServer(sv -> {
			Takimlar.katil(oyuncu(sv), Takimlar.MAVI);
			kukla(sv, k).discard();
		});
		c.waitTicks(10);
	}

	/**
	 * {@link #takimsizDurum} beklenen hâle gelene dek (en çok 100 tick daha). Ayrılmış sunucu kendi saatinde döner (istemci
	 * tick'ine kilitli değil) ve varlığı kaldırma paketi ağdan gelir: sabit 20 tick yerine koşul. (Bu ölçümün paralel
	 * testteki "kararsız"lığının asıl nedeni sızan op listesiydi: {@code TumTestler.opListesiniBosalt}.)
	 */
	private boolean[] takimsizBekle(int k, java.util.function.Predicate<boolean[]> beklenen) {
		boolean[] d = takimsizDurum(k);
		int t = 0;
		for (; t < 100 && !beklenen.test(d); t += 5) {
			c.waitTicks(5);
			d = takimsizDurum(k);
		}
		if (t > 0) System.out.println("[PAKET] takimsiz durum " + t + " tick fazladan bekledi");
		return d;
	}

	/** {sunucu gizliyor, noktadaki ses/efekti alır, istemcide varlık var} */
	private boolean[] takimsizDurum(int k) {
		boolean[] d = s.computeOnServer(sv -> new boolean[] {Sis.istemcidenGizle(oyuncu(sv), kukla(sv, k)),
				Sis.izleyenAlir(oyuncu(sv), kukla(sv, k).position().add(0, 1, 0))});
		boolean var = c.computeOnClient(mc -> mc.level.getEntity(k) != null);
		return new boolean[] {d[0], d[1], var};
	}

	// --- T10: geçersiz paketler ------------------------------------------------------------------------

	private void gecersizPaketler() {
		s.runOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin = 5000);
		int[] once = durum();
		float nan = Float.NaN;
		gonder(new YetenekKullanPayload(99, 0, 0));
		gonder(new YetenekKullanPayload(-1, nan, nan));
		gonder(new YetenekKullanPayload(Integer.MAX_VALUE, Float.POSITIVE_INFINITY, nan));
		gonder(new YetenekBirakPayload(-7));
		gonder(new DereceArtirPayload(42));
		gonder(new DukkanPayload(DukkanPayload.KULLAN, "", -5));
		gonder(new DukkanPayload(DukkanPayload.KULLAN, "", 999));
		gonder(new DukkanPayload(DukkanPayload.SAT, "", 999));
		gonder(new DukkanPayload(DukkanPayload.AL, "yok_boyle_bir_esya", 0));
		gonder(new DukkanPayload(77, "", 0));
		gonder(new BuyuPayload(7, ""));
		gonder(new BuyuPayload(-1, "isinlanma"));
		gonder(new IsinlanmaPayload(5, -1));
		gonder(new IsinlanmaPayload(0, Integer.MAX_VALUE));
		gonder(new RunPayload("x".repeat(5000)));
		gonder(new RunPayload(",,,,,,,,"));
		gonder(new com.kuzencraft.sampiyonlar.network.RunSayfaIslemPayload("sil", "s:-1", "", ""));
		gonder(new com.kuzencraft.sampiyonlar.network.RunSayfaIslemPayload("yeni", "", "§k" + "x".repeat(100), ",,,,,,,,"));
		gonder(new com.kuzencraft.sampiyonlar.network.RunSayfaIslemPayload("sec", "h:yok_boyle", "", ""));
		gonder(new com.kuzencraft.sampiyonlar.network.RunSayfaIslemPayload("hack", "s:1", "", "x".repeat(250)));
		gonder(new PingPayload(99, Double.NaN, Double.NaN, Double.NaN, -1));
		gonder(new PingPayload(0, Double.POSITIVE_INFINITY, 0, 0, Integer.MIN_VALUE));
		gonder(new OtomatikSaldiriPayload(Integer.MAX_VALUE));
		gonder(new OtomatikSaldiriPayload(oyuncuKimligi()));
		gonder(new SecimPayload("olmayan_sampiyon", true));
		c.waitTicks(10);
		int[] sonra = durum();
		boolean bagli = c.computeOnClient(mc -> mc.level != null);
		kontrol("gecersiz paketler: baglanti suruyor, altin/envanter/sampiyon degismedi", sonra[0], bagli && java.util.Arrays.equals(once, sonra));
		// Sunucu hâlâ işliyor: geçerli bir yetenek isteği beklemeyi başlatır
		qHazirla();
		gonder(new YetenekKullanPayload(0, nan, nan));
		c.waitTicks(10);
		int bekleme = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(oyuncu(sv)).sayaclar[0]);
		kontrol("gecersiz paketlerden sonra NaN yonlu gecerli Q isleniyor (bekleme)", bekleme, bekleme > 0);
	}

	/** Q öğrenilmiş, mana dolu, beklemesiz (maç başında 1. seviyede hiçbir yetenek öğrenilmemiş). */
	private void qHazirla() {
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			var st = com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(p).statlar;
			st.derece[0] = Math.max(1, st.derece[0]);
			st.mana = st.maxMana();
			com.kuzencraft.sampiyonlar.champion.AbilityManager.sayaclariSifirla(p);
		});
	}

	/** {altın, eşya yuvaları dolu sayısı, seçili şampiyon kodu, can yüzdesi} */
	private int[] durum() {
		return s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			var ist = Mac.istatistik(p);
			int dolu = 0;
			for (String e : ist.esyalar) if (!e.isEmpty()) dolu++;
			String sec = p.getAttached(com.kuzencraft.sampiyonlar.Sampiyonlar.SECILI_SAMPIYON);
			return new int[] {ist.altin, dolu, sec == null ? 0 : sec.hashCode()};
		});
	}

	private int oyuncuKimligi() {
		return s.computeOnServer(sv -> oyuncu(sv).getId());
	}

	// --- G5: sel -----------------------------------------------------------------------------------------

	private void sel() {
		c.waitTicks(PaketSiniri.PENCERE + 2);
		int dusen0 = s.computeOnServer(sv -> PaketSiniri.dusurulen);
		c.runOnClient(mc -> {
			for (int i = 0; i < 200; i++) ClientPlayNetworking.send(new DereceArtirPayload(-1));
		});
		c.waitTicks(10);
		int dusen = s.computeOnServer(sv -> PaketSiniri.dusurulen) - dusen0;
		boolean bagli = c.computeOnClient(mc -> mc.level != null);
		kontrol("sel: 200 paketin fazlasi dustu (sinir " + PaketSiniri.AZAMI + "/" + PaketSiniri.PENCERE + " tick), baglanti suruyor", dusen,
				bagli && dusen >= 200 - 2 * PaketSiniri.AZAMI && dusen <= 200 - PaketSiniri.AZAMI);
		// Pencere geçince paketler yine işlenir
		c.waitTicks(PaketSiniri.PENCERE + 2);
		qHazirla();
		gonder(new YetenekKullanPayload(0, 0, 0));
		c.waitTicks(10);
		int bekleme = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.AbilityManager.durum(oyuncu(sv)).sayaclar[0]);
		kontrol("sel sonrasi pencere gecince paket yine islendi", bekleme, bekleme > 0);
	}

	// --- G2: maçta takım komutu ---------------------------------------------------------------------------

	private void takimKomutu() {
		c.runOnClient(mc -> mc.player.connection.sendCommand("sampiyon takim kirmizi"));
		c.waitTicks(10);
		String t1 = s.computeOnServer(sv -> Takimlar.takimi(oyuncu(sv)));
		kontrol("macta katilimci /sampiyon takim ile takim degistiremez", Takimlar.MAVI.equals(t1) ? 1 : 0, Takimlar.MAVI.equals(t1));
		// Takımsız oyuncu (izleyici gibi) maç ortasında takıma giremez
		s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		c.runOnClient(mc -> mc.player.connection.sendCommand("sampiyon takim kirmizi"));
		c.waitTicks(10);
		String t2 = s.computeOnServer(sv -> Takimlar.takimi(oyuncu(sv)));
		kontrol("macta takimsiz oyuncu /sampiyon takim ile takima giremez", t2 == null ? 1 : 0, t2 == null);
		s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
	}

	// --- Yardımcılar ---------------------------------------------------------------------------------------

	private void gonder(CustomPacketPayload paket) {
		c.runOnClient(mc -> ClientPlayNetworking.send(paket));
	}

	private void kontrol(String ad, double olcum, boolean tamam) {
		TumTestler.olcum(tamam);
		System.out.println("[PAKET] " + ad + ": " + String.format("%.2f", olcum) + " -> " + (tamam ? "TAMAM" : "HATA"));
		if (!tamam) hatalar.add(ad + " = " + olcum);
	}

	private static Kukla kukla(MinecraftServer sv, int id) {
		return (Kukla) sv.overworld().getEntity(id);
	}

	private static ServerPlayer oyuncu(MinecraftServer sv) {
		return sv.getPlayerList().getPlayers().getFirst();
	}
}
