package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.EsyaHud;
import com.kuzencraft.sampiyonlar.client.GeriCagirHud;
import com.kuzencraft.sampiyonlar.client.IstemciDurumu;
import com.kuzencraft.sampiyonlar.client.MacHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.TeslimHud;
import com.kuzencraft.sampiyonlar.client.efekt.CanCubugu;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.DusenBeden;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.GeriCagirDurumPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.TeslimPayload;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Maçta düşüp geri gelen oyuncu (kullanıcı, 15 Kasım 2026: "atılıp geri girince 18. seviye, hotbar açık, her şey gitti"):
 * ayrılmış sunucuda gerçek bağlantı kesip yeniden bağlanır; takım, şampiyon, seviye, TP, dereceler, altın, eşyalar,
 * bekleme süreleri, sihirdar büyüleri, skor, can oranı ve HUD aynı kalmalı. Ölüyken çıkınca yeniden doğma süresi
 * işlemeye devam etmeli. Ayrıca ölüm ekranında kamera titremesi: ölüp izleyici bekleme sırasında istemci kamerası
 * kendiliğinden oynamamalı. Seçimde düşüp maç başladıktan sonra gelen oyuncu seviye 1, başlangıç altınıyla üste başlamalı (H2);
 * bağlantı kesilince ve yeni bağlantıda istemcinin HUD durumu sıfırlanmalı (H5).
 * <p>Port 25593: SunucuTest (25591) başka oturumlarda aynı anda çalışabilir.
 */
@Katman(Katman.GECE)
public class YenidenBaglanmaTest extends TestTabani {
	public YenidenBaglanmaTest() {
		super("BAGLANMA");
		bicim = "%.3f";
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		Properties ayar = new Properties();
		ayar.setProperty("server-port", port(25593));
		ayar.setProperty("level-name", "sampiyonlar_test_yeniden_baglanma");
		com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = true;
		Dukkan.pasifAltinKapali = true;
		try (TestDedicatedServerContext s = c.worldBuilder().createServer(ayar)) {
			TestDedicatedServerConnection baglanti = s.connect();
			baglanti.waitForChunksRender();
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runCommand("gamemode survival @a");
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.runOnServer(sv -> {
				String h = Mac.baslat(sv);
				if (h != null) System.out.println("[BAGLANMA] baslat hatasi: " + h);
			});
			c.waitTicks(5);
			s.runOnServer(sv -> {
				ModNetworking.sec(oyuncu(sv), "kasif");
				Mac.kilitlendi(oyuncu(sv), "kasif");
				Mac.secimSayaci(2);
			});
			c.waitTicks(20);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			boolean oyunda = s.computeOnServer(sv -> Mac.asama() == Mac.Asama.OYUN && Mac.mactaMi(oyuncu(sv)));
			kontrol("mac basladi", oyunda ? 1 : 0, oyunda);

			// Maç içi durum: seviye 7, dereceler, altın, eşya, skor, bekleme, yarım can
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				PlayerState ps = AbilityManager.durum(p);
				Statlar st = ps.statlar;
				st.tpEkle(3000);
				st.derece[0] = 3;
				st.derece[1] = 1;
				st.derece[2] = 2;
				st.derece[3] = 1;
				Mac.Istatistik ist = Mac.istatistik(p);
				ist.altin = 5000;
				String h = Dukkan.satinAl(p, "uzun_kilic");
				if (h != null) System.out.println("[BAGLANMA] satin alma: " + h);
				ist.altin = 1234;
				ist.oldurme = 3;
				ist.olum = 1;
				ist.asist = 2;
				ps.sayaclar[1] = 2400; // çevrimdışı beden yürüyüşü (~20 sn) boyunca bitmesin
				ps.maksSayaclar[1] = 2400;
				st.mana = 100;
				p.teleportTo(20.5, -60, 20.5);
			});
			c.waitTicks(10);
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F));
			c.waitTicks(10);
			Anlik once = s.computeOnServer(sv -> Anlik.al(oyuncu(sv)));
			System.out.println("[BAGLANMA] once: " + once);
			kontrol("hazirlik: seviye > 1 ve esya alindi", once.seviye, once.seviye > 1 && "uzun_kilic".equals(once.esya0));

			// --- Bağlantıyı kes, 2 sn bekle, yeniden bağlan ---
			baglanti.close();
			c.waitTicks(40);
			boolean disarida = s.computeOnServer(sv -> sv.getPlayerList().getPlayers().isEmpty());
			kontrol("baglanti kesildi", disarida ? 1 : 0, disarida);

			// --- F23: kopan oyuncunun bedeni sahada kalır, hasar almaz, hedef alınamaz, üsse YÜRÜR (ışınlanmaz) ---
			double ilkUzaklik = Math.hypot(20.5 - 0.5, 20.5 - 0.5); // çıktığı yer → mavi üs
			double[] beden = s.computeOnServer(sv -> {
				DusenBeden b = DusenBeden.bedeni(once.uuid);
				if (b == null) return new double[] {0, -1, 0, 0, 0};
				boolean vurdu = b.hurtServer((net.minecraft.server.level.ServerLevel) b.level(), b.level().damageSources().generic(), 1000);
				boolean takimda = b.getTeam() != null && Takimlar.MAVI.equals(b.getTeam().getName());
				return new double[] {1, Math.hypot(b.getX() - 0.5, b.getZ() - 0.5), vurdu || !b.isAlive() ? 0 : 1,
						com.kuzencraft.sampiyonlar.champion.Dokunulmazlik.aktif(b) ? 1 : 0, takimda ? 1 : 0};
			});
			System.out.println("[BAGLANMA] beden: " + java.util.Arrays.toString(beden));
			kontrol("beden: kopunca sahada beden kaldi (takiminda)", beden[0], beden[0] == 1 && beden[4] == 1);
			kontrol("beden: hasar almaz, hedef alinamaz", beden[2] * 10 + beden[3], beden[2] == 1 && beden[3] == 1);
			kontrol("beden: 2 sn'de usse dogru yurudu (isinlanmadi)", beden[1], beden[1] < ilkUzaklik - 2 && beden[1] > 3);
			// Üsse varınca orada bekler
			int bekle = 0;
			while (bekle < 600 && !s.computeOnServer(sv -> DusenBeden.vardiMi(once.uuid))) {
				c.waitTicks(10);
				bekle += 10;
			}
			double[] varis = s.computeOnServer(sv -> {
				DusenBeden b = DusenBeden.bedeni(once.uuid);
				return b == null ? new double[] {-1, -1, 0} : new double[] {Math.hypot(b.getX() - 0.5, b.getZ() - 0.5), b.getY(),
						DusenBeden.vardiMi(once.uuid) ? 1 : 0};
			});
			c.waitTicks(20);
			double[] varisSonra = s.computeOnServer(sv -> {
				DusenBeden b = DusenBeden.bedeni(once.uuid);
				return b == null ? new double[] {-1, -1} : new double[] {Math.hypot(b.getX() - 0.5, b.getZ() - 0.5), b.getY()};
			});
			System.out.println("[BAGLANMA] beden varis: " + bekle + " tick, " + java.util.Arrays.toString(varis) + " -> " + java.util.Arrays.toString(varisSonra));
			kontrol("beden: usse vardi (zeminde)", varis[0], varis[2] == 1 && varis[0] >= 0 && varis[0] < 2.5 && Math.abs(varis[1] + 60) < 0.01);
			kontrol("beden: ussunde bekliyor", varisSonra[0], Math.abs(varisSonra[0] - varis[0]) < 0.01);
			baglanti = s.connect();
			baglanti.waitForChunksRender();
			c.waitTicks(30);
			double[] geriYer = s.computeOnServer(sv -> new double[] {Math.hypot(oyuncu(sv).getX() - 0.5, oyuncu(sv).getZ() - 0.5),
					DusenBeden.bedeni(once.uuid) == null ? 1 : 0});
			kontrol("beden: donunce bedenin yerinden (ussunden) devam, beden kalkti", geriYer[0], geriYer[0] < 2.5 && geriYer[1] == 1);
			Anlik sonra = s.computeOnServer(sv -> Anlik.al(oyuncu(sv)));
			System.out.println("[BAGLANMA] sonra: " + sonra);
			kontrol("geri geldi: ayni takim", 0, once.takim.equals(sonra.takim));
			kontrol("geri geldi: ayni sampiyon", 0, once.sampiyon.equals(sonra.sampiyon));
			kontrol("geri geldi: mactaMi", sonra.macta ? 1 : 0, sonra.macta);
			kontrol("geri geldi: seviye ve TP ayni", sonra.seviye, sonra.seviye == once.seviye && sonra.tp == once.tp && sonra.puan == once.puan);
			kontrol("geri geldi: yetenek dereceleri ayni", 0, sonra.dereceler.equals(once.dereceler));
			kontrol("geri geldi: altin ve esya ayni", sonra.altin, sonra.altin == once.altin && once.esya0.equals(sonra.esya0));
			kontrol("geri geldi: esya bonusu (AD) ayni", sonra.ad, Math.abs(sonra.ad - once.ad) < 0.01);
			kontrol("geri geldi: O/O/A ayni", 0, sonra.kda.equals(once.kda));
			// 2 sn çevrimdışı + bağlanma: bekleme işlemeye devam eder (oyun saati gibi), ama sıfırlanmaz
			kontrol("geri geldi: W beklemesi suruyor", sonra.wBekleme, sonra.wBekleme > 1000 && sonra.wBekleme < once.wBekleme);
			kontrol("geri geldi: sihirdar buyuleri ayni", 0, once.buyuler.equals(sonra.buyuler));
			// Beden üsse yürüdü: dönen oyuncu fıskiyede, 30 tickte can biraz dolar (oran düşmez, dolmaz)
			kontrol("geri geldi: can orani korundu (fiskiyede artar)", sonra.canOrani,
					sonra.canOrani > once.canOrani - 0.05 && sonra.canOrani < once.canOrani + 0.3);
			kontrol("geri geldi: macera modu", 0, sonra.mod == GameType.ADVENTURE);
			// İstemci: HUD'lar maç modunda
			int[] istemci = c.computeOnClient(mc -> new int[] {MacHud.durum.asama(), MacHud.durum.takim(), EsyaHud.durum.mac() ? 1 : 0,
					SampiyonlarClient.lolHud() ? 1 : 0, SampiyonlarClient.stat.seviye(), "kasif".equals(SampiyonlarClient.durum.sampiyon()) ? 1 : 0,
					MacHud.durum.oldurme()});
			kontrol("istemci: mac HUD'u (asama OYUN, takim mavi)", istemci[0], istemci[0] == Mac.Asama.OYUN.ordinal() && istemci[1] == 0);
			kontrol("istemci: esya cubugu ve LoL HUD'u (hotbar gizli)", istemci[2] * 10 + istemci[3], istemci[2] == 1 && istemci[3] == 1);
			kontrol("istemci: seviye ve sampiyon HUD'da", istemci[4], istemci[4] == once.seviye && istemci[5] == 1);
			kontrol("istemci: skor HUD'da", istemci[6], istemci[6] == once.kda.get(0));
			c.takeScreenshot("yeniden-baglanma-canli");

			// --- Ölüm ekranı: kamera titrememeli ---
			s.runOnServer(sv -> oyuncu(sv).hurtServer(oyuncu(sv).level(), oyuncu(sv).level().damageSources().generic(), 100000));
			c.waitTicks(5);
			boolean olu = s.computeOnServer(sv -> Mac.oluMu(oyuncu(sv)) && oyuncu(sv).isSpectator());
			kontrol("olum: izleyici, yeniden dogma bekliyor", olu ? 1 : 0, olu);
			kameraOlc(c, "olum");
			// MOBA'da sol tık basılı tutulur: ölüyken (izleyici) tıklanan varlığa vanilla "izle" kamerası geçmemeli
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Kukla.koy(oyuncu(sv).level(),
					oyuncu(sv).getEyePosition().add(0, -1.5, 2.5), 180, Takimlar.KIRMIZI, false));
			c.waitTicks(5);
			c.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(6);
			c.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(3);
			boolean kendiKamerasi = s.computeOnServer(sv -> oyuncu(sv).getCamera() == oyuncu(sv))
					&& c.computeOnClient(mc -> mc.getCameraEntity() == mc.player);
			kontrol("olum: sol tik baska varligi izlemeye gecirmez", kendiKamerasi ? 1 : 0, kendiKamerasi);
			kameraOlc(c, "olum+tik");
			c.takeScreenshot("yeniden-baglanma-olu");

			// --- Ölüyken çık, yeniden bağlan: süre işlemeye devam eder, hâlâ ölü ---
			s.runOnServer(sv -> Mac.istatistik(oyuncu(sv)).oluSure = 200); // test doğma süresi kısa; çevrimdışı ölçüm için uzat
			int kalanOnce = 200;
			baglanti.close();
			c.waitTicks(40);
			int kalanCevrimdisi = s.computeOnServer(sv -> {
				for (var p : sv.getPlayerList().getPlayers()) return -1;
				return Mac.istatistikUuid(once.uuid).oluSure;
			});
			kontrol("olu cevrimdisi: dogma suresi isliyor", kalanCevrimdisi, kalanCevrimdisi >= 0 && kalanCevrimdisi < kalanOnce - 30);
			baglanti = s.connect();
			baglanti.waitForChunksRender();
			c.waitTicks(10);
			int[] oluGeri = s.computeOnServer(sv -> new int[] {Mac.oluMu(oyuncu(sv)) ? 1 : 0, oyuncu(sv).isSpectator() ? 1 : 0,
					Mac.istatistik(oyuncu(sv)).oluSure});
			kontrol("olu geri geldi: hala olu, izleyici", oluGeri[2], oluGeri[0] == 1 && oluGeri[1] == 1 && oluGeri[2] > 0);
			int oluHud = c.computeOnClient(mc -> MacHud.durum.oluSn());
			kontrol("olu geri geldi: HUD'da dogma sayaci", oluHud, oluHud > 0);
			c.takeScreenshot("yeniden-baglanma-olu-geri");
			c.waitTicks(oluGeri[2] + 20);
			int[] dogdu = s.computeOnServer(sv -> new int[] {oyuncu(sv).gameMode() == GameType.ADVENTURE ? 1 : 0, Mac.oluMu(oyuncu(sv)) ? 1 : 0,
					AbilityManager.durum(oyuncu(sv)).statlar.seviye});
			kontrol("olu geri geldi: suresi dolunca dogdu, seviye ayni", dogdu[2], dogdu[0] == 1 && dogdu[1] == 0 && dogdu[2] == once.seviye);

			// --- Maç biterken çevrimdışı olan oyuncu: geri gelince maç dışı (kum havuzu) ---
			baglanti.close();
			c.waitTicks(5);
			s.runOnServer(sv -> Mac.iptal(sv));
			c.waitTicks(5);
			baglanti = s.connect();
			baglanti.waitForChunksRender();
			c.waitTicks(20);
			int[] macSonu = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				PlayerState ps = AbilityManager.durum(p);
				return new int[] {Mac.mactaMi(p) ? 1 : 0, ps == null || ps.statlar == null ? -1 : ps.statlar.seviye,
						p.gameMode() == GameType.SURVIVAL ? 1 : 0};
			});
			kontrol("mac bitince cevrimdisi olan: mac disi, seviye 18, eski oyun modu", macSonu[1],
					macSonu[0] == 0 && macSonu[1] == 18 && macSonu[2] == 1);
			int hudSonu = c.computeOnClient(mc -> MacHud.durum.asama());
			kontrol("mac bitince cevrimdisi olan: istemcide mac HUD'u yok", hudSonu, hudSonu == 0);

			// --- Maç dışında Vadi'de kalmış oyuncu (sunucu maçta kapandı): girişte eski yerine döner, etrafı yüklenir ---
			// JOIN olayı oyuncuyu dünyaya yerleştirmeden çalışır; dönüş ışınlaması orada yapılırsa Moonrise'da
			// "Entity is already tracked" ve sonra "chunkPlayers is null" (etraf hiç yüklenmez) oluyordu (0.42.0, kullanıcı).
			double[] donus = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return new double[] {p.getX(), p.getY(), p.getZ()};
			});
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				var vadi = com.kuzencraft.sampiyonlar.mac.VadiBoyutu.seviye(sv);
				com.kuzencraft.sampiyonlar.mac.VadiBoyutu.girisKaydet(p, vadi);
				p.teleportTo(vadi, 8.5, 120, 8.5, java.util.Set.of(), 0, 0, true);
			});
			c.waitTicks(10);
			boolean vadide = s.computeOnServer(sv -> oyuncu(sv).level() == com.kuzencraft.sampiyonlar.mac.VadiBoyutu.seviye(sv));
			kontrol("vadide kalan: cikmadan once vadide", vadide ? 1 : 0, vadide);
			baglanti.close();
			c.waitTicks(5);
			baglanti = s.connect();
			baglanti.waitForChunksRender();
			c.waitTicks(20);
			double[] geri = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				boolean ana = p.level() == sv.overworld();
				return new double[] {ana ? 1 : 0, p.position().distanceTo(new net.minecraft.world.phys.Vec3(donus[0], donus[1], donus[2])),
						p.hasAttached(com.kuzencraft.sampiyonlar.mac.VadiBoyutu.DONUS) ? 1 : 0};
			});
			kontrol("vadide kalan: girişte eski yerine (ana dunya) dondu", geri[1], geri[0] == 1 && geri[1] < 1 && geri[2] == 0);
			boolean etrafYuklu = c.computeOnClient(mc -> mc.player != null && mc.level != null
					&& mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD
					&& mc.level.hasChunk(mc.player.getBlockX() >> 4, mc.player.getBlockZ() >> 4)
					&& mc.level.hasChunk((mc.player.getBlockX() >> 4) + 2, mc.player.getBlockZ() >> 4));
			kontrol("vadide kalan: istemcide oyuncunun etrafi yuklu", etrafYuklu ? 1 : 0, etrafYuklu);
			// Yığın kaydı sağlam: oyuncu yürüyünce (ChunkMap.move) sunucu hata vermez, yeni yığınlar gelir
			s.runOnServer(sv -> oyuncu(sv).teleportTo(sv.overworld(), donus[0] + 64, donus[1], donus[2], java.util.Set.of(), 0, 0, true));
			c.waitTicks(40);
			boolean uzakYuklu = c.computeOnClient(mc -> mc.player != null && mc.level.hasChunk(mc.player.getBlockX() >> 4, mc.player.getBlockZ() >> 4));
			kontrol("vadide kalan: 64 blok oteye gidince yeni yigin geldi", uzakYuklu ? 1 : 0, uzakYuklu);

			// --- Seçimde düşüp maç başladıktan sonra gelen oyuncu (H2) + istemci durumu sıfırlanır (H5) ---
			String h2Hata = s.computeOnServer(sv -> Mac.baslat(sv));
			kontrol("secimde dusen: secim basladi", h2Hata == null ? 1 : 0, h2Hata == null && s.computeOnServer(sv -> Mac.secimde(oyuncu(sv))));
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			// Asılı kalabilecek istemci durumu: geri çağırma çubuğu, teslim oylaması, ölümsüz can çubuğu rengi
			c.runOnClient(mc -> {
				GeriCagirHud.durumGeldi(new GeriCagirDurumPayload(4000, 4000));
				TeslimHud.al(new TeslimPayload(1, 1, 0, 3, 5, 4000, -1));
				CanCubugu.olumsuzGeldi(List.of(mc.player.getId()));
			});
			int sifirOnce = c.computeOnClient(mc -> IstemciDurumu.sayac);
			baglanti.close();
			c.waitTicks(5);
			int[] kopunca = c.computeOnClient(mc -> new int[] {GeriCagirHud.kanalda() ? 1 : 0, TeslimHud.durum.tur(), IstemciDurumu.sayac - sifirOnce,
					MacHud.durum.asama(), EsyaHud.durum.mac() ? 1 : 0});
			kontrol("istemci (H5): baglanti kesilince geri cagirma/teslim/HUD sifir", kopunca[2],
					kopunca[0] == 0 && kopunca[1] == 0 && kopunca[2] >= 1 && kopunca[3] == 0 && kopunca[4] == 0);
			// Bağlı değilken gelen eski durum (başka dünyadan kalmış gibi): yeni bağlantıda (JOIN) da sıfırlanmalı
			c.runOnClient(mc -> TeslimHud.al(new TeslimPayload(1, 1, 0, 3, 5, 4000, -1)));
			s.runOnServer(sv -> Mac.secimSayaci(2));
			c.waitTicks(20);
			Object[] bekleyen = s.computeOnServer(sv -> {
				Mac.Istatistik ist = Mac.istatistikUuid(once.uuid);
				return new Object[] {Mac.asama(), ist == null ? -1 : ist.altin, ist != null && ist.gecGelecek};
			});
			int baslangicAltini = com.kuzencraft.sampiyonlar.stat.LolVeri.ekonomi().get("baslangicAltini").getAsInt();
			kontrol("secimde dusen: mac onsuz basladi, kaydi bekliyor, baslangic altini", (int) bekleyen[1],
					bekleyen[0] == Mac.Asama.OYUN && (int) bekleyen[1] == baslangicAltini && (boolean) bekleyen[2]);
			baglanti = s.connect();
			baglanti.waitForChunksRender();
			boolean joinSifir = c.computeOnClient(mc -> TeslimHud.durum.tur() == 0);
			kontrol("istemci (H5): yeni baglantida eski teslim kutusu yok", joinSifir ? 1 : 0, joinSifir);
			c.waitTicks(30);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			double[] gec = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				PlayerState ps = AbilityManager.durum(p);
				Mac.Istatistik ist = Mac.istatistik(p);
				VadiNoktalari n = VadiNoktalari.get(sv);
				double uzak = Math.hypot(p.getX() - n.mavi.x, p.getZ() - n.mavi.z);
				return new double[] {Mac.mactaMi(p) ? 1 : 0, ps == null || ps.statlar == null ? -1 : ps.statlar.seviye,
						ps == null || ps.statlar == null ? -1 : ps.statlar.puan, ist == null ? -1 : ist.altin,
						p.gameMode() == GameType.ADVENTURE ? 1 : 0, uzak, p.level() == VadiNoktalari.seviye(sv) ? 1 : 0,
						ist != null && ist.gecGelecek ? 1 : 0, ist != null && ist.kilitli ? 1 : 0};
			});
			System.out.println("[BAGLANMA] gec gelen: " + java.util.Arrays.toString(gec));
			kontrol("secimde dusen: macta, sampiyon verildi", gec[1], gec[0] == 1 && gec[1] > 0 && gec[8] == 1);
			kontrol("secimde dusen: seviye 1, 1 yetenek puani (18 degil)", gec[1], gec[1] == 1 && gec[2] == 1);
			kontrol("secimde dusen: baslangic altini", gec[3], gec[3] == baslangicAltini);
			kontrol("secimde dusen: macera modu, ussunde", gec[5], gec[4] == 1 && gec[5] < 3 && gec[6] == 1 && gec[7] == 0);
			int[] gecHud = c.computeOnClient(mc -> new int[] {MacHud.durum.asama(), SampiyonlarClient.stat.seviye(),
					SampiyonlarClient.durum.sampiyon() == null || SampiyonlarClient.durum.sampiyon().isEmpty() ? 0 : 1});
			kontrol("secimde dusen: istemcide mac HUD'u, seviye 1, sampiyon", gecHud[1],
					gecHud[0] == Mac.Asama.OYUN.ordinal() && gecHud[1] == 1 && gecHud[2] == 1);
			c.takeScreenshot("yeniden-baglanma-secimde-dusen");
			s.runOnServer(sv -> Mac.iptal(sv));
			c.waitTicks(5);
			baglanti.close();
		} finally {
			com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Yeniden bağlanma testleri başarısız: " + hatalar);
	}

	/** Ölüyken 40 tick: kamera konumu, bakışı, görüş açısı (FOV) ve hasar sarsıntısı sabit kalmalı. */
	private void kameraOlc(ClientGameTestContext c, String ad) {
		double[] ilk = kamera(c);
		double kayma = 0, donme = 0, fov = 0, sarsinti = 0, onceki = ilk[6];
		for (int i = 0; i < 40; i++) {
			c.waitTicks(1);
			double[] k = kamera(c);
			kayma = Math.max(kayma, Math.sqrt(Math.pow(k[0] - ilk[0], 2) + Math.pow(k[1] - ilk[1], 2) + Math.pow(k[2] - ilk[2], 2)));
			donme = Math.max(donme, Math.abs(k[3] - ilk[3]) + Math.abs(k[4] - ilk[4]));
			fov = Math.max(fov, Math.abs(k[5] - ilk[5]));
			if (k[6] > onceki) sarsinti++; // yeni hasar sarsıntısı başladı (öldüren vuruşunki sönerken sayılmaz)
			onceki = k[6];
			if (i % 10 == 0) System.out.println("[BAGLANMA] kamera " + ad + " " + i + ": " + java.util.Arrays.toString(k));
		}
		kontrol(ad + ": kamera kaymiyor (blok)", kayma, kayma < 0.05);
		kontrol(ad + ": kamera donmuyor (derece)", donme, donme < 0.5);
		kontrol(ad + ": gorus acisi sabit (FOV carpani)", fov, fov < 0.01);
		kontrol(ad + ": hasar sarsintisi yok (hurtTime)", sarsinti, sarsinti == 0);
	}

	/** İstemci kamerası: x, y, z, yaw, pitch, FOV çarpanı, hurtTime. */
	private static double[] kamera(ClientGameTestContext c) {
		return c.computeOnClient(mc -> {
			var k = mc.gameRenderer.mainCamera();
			var p = k.position();
			return new double[] {p.x, p.y, p.z, mc.player.getYRot(), mc.player.getXRot(), mc.player.getFieldOfViewModifier(true, 1F),
					mc.player.hurtTime};
		});
	}

	private record Anlik(java.util.UUID uuid, String takim, String sampiyon, boolean macta, int seviye, int tp, int puan,
			List<Integer> dereceler, int altin, String esya0, double ad, List<Integer> kda, int wBekleme, String buyuler,
			double canOrani, GameType mod) {
		static Anlik al(ServerPlayer p) {
			PlayerState ps = AbilityManager.durum(p);
			Statlar st = ps.statlar;
			Mac.Istatistik i = Mac.istatistik(p);
			return new Anlik(p.getUUID(), String.valueOf(Takimlar.takimi(p)), String.valueOf(p.getAttached(Sampiyonlar.SECILI_SAMPIYON)),
					Mac.mactaMi(p), st.seviye, st.tp, st.puan, List.of(st.derece[0], st.derece[1], st.derece[2], st.derece[3]),
					i == null ? -1 : i.altin, i == null ? "" : i.esyalar.get(0), st.ad(),
					i == null ? List.of() : List.of(i.oldurme, i.olum, i.asist), ps.sayaclar[1],
					String.join(",", SihirdarBuyuleri.secili(p)),
					p.getHealth() / p.getMaxHealth(), p.gameMode());
		}
	}
}
