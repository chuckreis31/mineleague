package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import net.minecraft.world.phys.AABB;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Sihirdar Vadisi maç akışı (tek oyuncu): üsler → takım → seçim → oyun → ölüm/doğma → fıskiye → zafer → sıfırlama.
 * İki oyuncu gerektiren öldürme/asist sayımı burada ölçülemez.
 */
@Katman(Katman.GECE)
public class MacTest extends TestTabani {
	private static final String[] BUYULER = {"sicrama", "tutusturma", "iyilestirme", "bariyer", "hayalet", "carpma", "bitkinlik", "arindirma"};

	/** Ekran görüntüsü adlarının öneki (DilTest Türkçe çalıştırırken "tr-"). */
	String onEk = "";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			// Minyon dalgaları MinyonTest'te; burada oyuncuya saldırıp ölçümleri bozmasınlar
			com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = true;

			// Başlatma: üs yokken hata vermeli
			s.runOnServer(sv -> VadiNoktalari.unut());
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("usler yokken baslatma reddedildi", hata != null ? 1 : 0, hata != null);

			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(40.5, -60, 40.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			String hata2 = s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null)); // açılan seçim ekranını kapat
			if (hata2 != null) System.out.println("[MAC] baslat hatasi: " + hata2);
			kontrol("baslat: secim asamasi", Mac.asama().ordinal(), hata2 == null && Mac.asama() == Mac.Asama.SECIM);
			String sampiyon = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			kontrol("baslat: eski sampiyon birakildi", sampiyon == null ? 1 : 0, sampiyon == null);
			c.takeScreenshot(onEk + "mac-secim");

			// --- Kilitleme (kullanıcı: "tek tıkla seçilmesin, tıklayıp kilitle dememiz gereksin"; süre 1 dk; takım ekranı) ---
			c.runOnClient(mc -> mc.gui.setScreen(new com.kuzencraft.sampiyonlar.client.SecimEkrani()));
			c.waitTicks(15);
			int kalanSn = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.SecimEkrani.takim.kalanSn());
			int turSn = (int) Math.round(com.kuzencraft.sampiyonlar.stat.LolVeri.mac("secimTuruSuresi")); // sıralı seçim (A12): tur süresi
			kontrol("secim turu suresi (json secimTuruSuresi)", kalanSn, kalanSn >= turSn - 5 && kalanSn <= turSn);
			int[] kart = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.SecimEkrani.kartKonumu(mc, "tas_dev"));
			c.getInput().setCursorPos(kart[0], kart[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(15);
			boolean onSecim = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON) == null
					&& "tas_dev".equals(Mac.istatistik(oyuncu(sv)).onSecim) && !Mac.istatistik(oyuncu(sv)).kilitli);
			String takimda = c.computeOnClient(mc -> {
				var l = com.kuzencraft.sampiyonlar.client.SecimEkrani.takim.satirlar();
				return l.isEmpty() ? "" : l.getFirst().sampiyon() + (l.getFirst().kilitli() ? "+" : "-");
			});
			kontrol("karta tik: sadece on secim (sampiyon verilmedi), takim panelinde goruldu", onSecim ? 1 : 0, onSecim && "tas_dev-".equals(takimda));
			c.takeScreenshot(onEk + "mac-secim-on-secim");
			int[] kilit = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.SecimEkrani.kilitleDugmesi(mc));
			c.getInput().setCursorPos(kilit[0], kilit[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(15);
			boolean kilitlendi = s.computeOnServer(sv -> "tas_dev".equals(oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON))
					&& Mac.istatistik(oyuncu(sv)).kilitli);
			boolean acik = c.computeOnClient(mc -> mc.gui.screen() instanceof com.kuzencraft.sampiyonlar.client.SecimEkrani);
			kontrol("Kilitle: sampiyon verildi, ekran mac baslayana kadar acik", kilit[2] * 100 + (kilitlendi ? 10 : 0) + (acik ? 1 : 0), kilit[2] == 1 && kilitlendi && acik);
			c.takeScreenshot(onEk + "mac-secim-kilitli");
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif")); // kilitliyken değişmez
			String degismedi = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			kontrol("kilitledikten sonra sampiyon degistirilemez", "tas_dev".equals(degismedi) ? 1 : 0, "tas_dev".equals(degismedi));
			c.waitTicks(70); // herkes kilitleyince 3 sn sonra başlar
			kontrol("secim bitti: oyun asamasi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			boolean kapandi = c.computeOnClient(mc -> !(mc.gui.screen() instanceof com.kuzencraft.sampiyonlar.client.SecimEkrani));
			kontrol("oyun basladi: secim ekrani kapandi", kapandi ? 1 : 0, kapandi);
			double[] konum = s.computeOnServer(sv -> new double[] {oyuncu(sv).getX(), oyuncu(sv).getZ()});
			boolean usde = Math.abs(konum[0] - 0.5) < 2.5 && Math.abs(konum[1] - 0.5) < 2.5;
			kontrol("oyun: mavi usse isinlandi", konum[0], usde);
			boolean macera = s.computeOnServer(sv -> oyuncu(sv).gameMode() == GameType.ADVENTURE);
			kontrol("oyun: macera modu", macera ? 1 : 0, macera);

			// Maç sırasında şampiyon değiştirilemez
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			String hala = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			kontrol("oyun: sampiyon degistirilemez", "tas_dev".equals(hala) ? 1 : 0, "tas_dev".equals(hala));

			// LoL'de zamanla TP gelmez: 5 sn boyunca hiçbir şey öldürmeyen oyuncu seviye 1 / 0 TP kalır
			int[] tpOnce = s.computeOnServer(sv -> new int[] {st(sv).seviye, st(sv).tp});
			c.waitTicks(100);
			int[] tpSonra = s.computeOnServer(sv -> new int[] {st(sv).seviye, st(sv).tp});
			kontrol("oyun: zamanla TP gelmez (5 sn sonra seviye 1, 0 TP)", tpSonra[1],
					tpOnce[0] == 1 && tpSonra[0] == 1 && tpSonra[1] == tpOnce[1] && tpSonra[1] == 0);

			// --- Geri çağırma (B): 8 sn kanal → üsse; hareket ve hasar keser ---
			s.runCommand("tp @p 20.5 -60 20.5 0 0");
			c.waitTicks(3);
			c.getInput().pressKey(o -> com.kuzencraft.sampiyonlar.client.SampiyonlarClient.GERI_CAGIR_TUSU);
			c.waitTicks(100);
			boolean kanalda = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.mac.GeriCagir.kanalda(oyuncu(sv)));
			boolean hudDa = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.GeriCagirHud.kanalda());
			kontrol("geri cagirma: B tusuyla basladi, 5 sn'de hala kanalda (HUD dahil)", kanalda && hudDa ? 1 : 0, kanalda && hudDa);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot(onEk + "mac-geri-cagirma");
			c.waitTicks(70);
			double[] us = s.computeOnServer(sv -> new double[] {oyuncu(sv).getX(), oyuncu(sv).getZ()});
			boolean donuldu = Math.hypot(us[0] - 0.5, us[1] - 0.5) < 3;
			kontrol("geri cagirma: 8 sn sonra usse dondu", Math.hypot(us[0] - 0.5, us[1] - 0.5), donuldu);
			s.runCommand("tp @p 20.5 -60 20.5 0 0");
			c.waitTicks(3);
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.mac.GeriCagir.baslat(oyuncu(sv)));
			c.waitTicks(10);
			s.runCommand("tp @p 21.5 -60 20.5 0 0");
			c.waitTicks(3);
			boolean hareketKesti = !s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.mac.GeriCagir.kanalda(oyuncu(sv)));
			kontrol("geri cagirma: hareket kesti", hareketKesti ? 1 : 0, hareketKesti);
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.mac.GeriCagir.baslat(oyuncu(sv)));
			c.waitTicks(10);
			s.runOnServer(sv -> oyuncu(sv).hurtServer(sv.overworld(), sv.overworld().damageSources().magic(), 1));
			c.waitTicks(2);
			boolean hasarKesti = !s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.mac.GeriCagir.kanalda(oyuncu(sv)));
			boolean hudBitti = !c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.GeriCagirHud.kanalda());
			kontrol("geri cagirma: hasar kesti (HUD da kapandi)", hasarKesti && hudBitti ? 1 : 0, hasarKesti && hudBitti);
			c.waitTicks(5);
			c.takeScreenshot(onEk + "mac-oyun");
			// Minimap: maçta sağ altta; kendi şampiyonun portresiyle gelir, nexuslar her zaman görünür
			var mm = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.MinimapHud.durum());
			boolean benVar = mm.birimler().stream().anyMatch(b -> b.tur() == com.kuzencraft.sampiyonlar.network.MinimapPayload.SAMPIYON
					&& "tas_dev".equals(b.sampiyon()));
			long nexus = mm.birimler().stream().filter(b -> b.tur() == com.kuzencraft.sampiyonlar.network.MinimapPayload.NEXUS).count();
			kontrol("minimap: kendi sampiyonun ve 2 nexus geldi", nexus, benVar && nexus == 2);
			c.takeScreenshot(onEk + "mac-minimap");

			// Tab skor tablosu: örnek eşya/altın/seviye (dükkan gelene kadar sadece testte)
			s.runOnServer(sv -> {
				Mac.Istatistik ist = Mac.istatistik(oyuncu(sv));
				ist.esyalar.set(0, "minecraft:diamond_sword");
				ist.esyalar.set(1, "minecraft:iron_chestplate");
				ist.esyalar.set(2, "minecraft:golden_apple");
				ist.esyalar.set(com.kuzencraft.sampiyonlar.mac.Totemler.YUVA, "minecraft:ender_eye");
				ist.seviye = 6;
				ist.altin = 1250;
				ist.minyon = 42;
				ist.oldurme = 3;
				ist.asist = 5;
				// Tab sırası ve düşman altını: çevrimdışı örnek satırlar (rolleri karışık sırada)
				String[][] ornek = {{"mavi", "DostDestek", "destek"}, {"kirmizi", "RakipRolsuz", ""}, {"mavi", "DostUst", "ust"},
						{"kirmizi", "RakipOrta", "orta"}, {"kirmizi", "RakipOrman", "orman"}};
				for (String[] o : ornek) {
					Mac.Istatistik t = Mac.testSatiri(java.util.UUID.nameUUIDFromBytes(o[1].getBytes()), o[0], o[1], o[2]);
					t.altin = 777;
				}
			});
			var tab = s.computeOnServer(sv -> Mac.tabloSatirlari(sv, oyuncu(sv)));
			String sira = String.join(",", tab.stream().map(r -> r.ad()).toList());
			String ben = s.computeOnServer(sv -> oyuncu(sv).getScoreboardName());
			System.out.println("[MAC] tab sirasi: " + sira);
			// rolsüz oyuncu takımdaki ilk boş rolün yerinde (mavi: ben → orman; kırmızı: RakipRolsuz → üst)
			kontrol("tab: rol sirasi (ust, orman, orta, nisanci, destek; rolsuz ilk bos rolde)", tab.size(),
					sira.equals("DostUst," + ben + ",DostDestek,RakipRolsuz,RakipOrman,RakipOrta"));
			boolean rakipGizli = tab.stream().filter(r -> r.takim() == 1).allMatch(r -> r.altin() == -1);
			boolean dostAcik = tab.stream().filter(r -> r.takim() == 0).allMatch(r -> r.altin() >= 0)
					&& tab.stream().anyMatch(r -> r.ad().equals(ben) && r.altin() >= 1250);
			kontrol("tab: dusman altini gonderilmez (-1), dostunki gider", rakipGizli && dostAcik ? 1 : 0, rakipGizli && dostAcik);
			c.waitTicks(25);
			var istemci = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.TabEkrani.tablo);
			boolean istemciGizli = istemci.satirlar().stream().noneMatch(r -> r.takim() == 1 && r.altin() >= 0) && istemci.satirlar().size() == 6;
			kontrol("tab: istemciye gelen pakette de dusman altini yok", istemci.satirlar().size(), istemciGizli);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.getInput().holdKey(o -> o.keyPlayerList);
			c.waitTicks(3);
			boolean tabAcik = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.TabEkrani.acik());
			kontrol("tab: skor tablosu acik", tabAcik ? 1 : 0, tabAcik);
			c.takeScreenshot(onEk + "mac-tab");
			c.getInput().releaseKey(o -> o.keyPlayerList);
			arayuzOlcekleri(c, onEk);
			s.runOnServer(sv -> {
				for (String ad : new String[] {"DostDestek", "RakipRolsuz", "DostUst", "RakipOrta", "RakipOrman"}) {
					Mac.testSatiri(java.util.UUID.nameUUIDFromBytes(ad.getBytes()), null, null, null);
				}
			});
			s.runOnServer(sv -> {
				Mac.Istatistik ist = Mac.istatistik(oyuncu(sv));
				ist.oldurme = 0;
				ist.asist = 0;
			});

			// Ölüm: oyuncu ölmez, izleyici olur, sonra üste doğar
			s.runCommand("tp @p 10 -60 10");
			s.runOnServer(sv -> oyuncu(sv).hurtServer(sv.overworld(), sv.overworld().damageSources().generic(), 1000));
			c.waitTicks(10);
			boolean izleyici = s.computeOnServer(sv -> oyuncu(sv).isSpectator());
			int olum = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).olum);
			kontrol("olum: izleyici oldu", izleyici ? 1 : 0, izleyici);
			kontrol("olum: olum sayildi", olum, olum == 1);
			// Ölüm özeti: varlıksız (çevre) hasar, tamamı gerçek; panel ölüm ekranında
			var ozet = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.OlumOzetiHud.ozet);
			System.out.println("[MAC] olum ozeti: " + ozet + " gorunur=" + c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.OlumOzetiHud.gorunur()));
			boolean ozetCevre = ozet != null && ozet.kaynaklar().size() == 1
					&& ozet.kaynaklar().getFirst().tur() == com.kuzencraft.sampiyonlar.network.OlumOzetiPayload.CEVRE
					&& ozet.kaynaklar().getFirst().olduren() && ozet.toplam() > 0
					&& c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.OlumOzetiHud.gorunur());
			kontrol("olum: olum ozeti geldi (cevre, son vurus)", ozet == null ? -1 : ozet.toplam(), ozetCevre);
			System.out.println("[MAC] olu panel: " + c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.AltPanel.gorunur() + " stat="
					+ com.kuzencraft.sampiyonlar.client.SampiyonlarClient.stat.seviye() + " samp=" + com.kuzencraft.sampiyonlar.client.SampiyonlarClient.durum.sampiyon()
					+ " mac=" + com.kuzencraft.sampiyonlar.client.EsyaHud.durum.mac() + " izleyici=" + mc.player.isSpectator()));
			c.takeScreenshot(onEk + "mac-olu");
			// Doğma süresi LoL tablosundan (seviye BRW'si; 15:00'ten önce süre çarpanı yok): ölümden 10 tick sonra kalan
			int[] kalanDogma = s.computeOnServer(sv -> new int[] {Mac.istatistik(oyuncu(sv)).oluSure,
					Mac.dogmaSuresi(AbilityManager.durum(oyuncu(sv)).statlar.seviye, 0)});
			kontrol("dogma: sure LoL tablosundan (BRW)", kalanDogma[0], Math.abs(kalanDogma[0] + 10 - kalanDogma[1]) <= 2);
			c.waitTicks(kalanDogma[0] + 20);
			boolean dogdu = s.computeOnServer(sv -> oyuncu(sv).gameMode() == GameType.ADVENTURE
					&& Math.abs(oyuncu(sv).getX() - 0.5) < 2.5 && oyuncu(sv).getHealth() >= 19.9F);
			kontrol("dogma: sure dolunca usse dogdu, can dolu", dogdu ? 1 : 0, dogdu);
			agitHortlagiPasifi();

			// Fıskiye: düşman üssünde hasar, kendi üssünde iyileşme
			s.runCommand("tp @p 40.5 -60 40.5");
			c.waitTicks(25);
			float dusmanUssu = s.computeOnServer(sv -> oyuncu(sv).getHealth());
			float maxCan = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
			kontrol("fiskiye: dusman ussunde hasar", maxCan - dusmanUssu, dusmanUssu <= maxCan - 100);
			s.runCommand("tp @p 0.5 -60 0.5");
			c.waitTicks(25);
			float kendiUssu = s.computeOnServer(sv -> oyuncu(sv).getHealth());
			kontrol("fiskiye: kendi ussunde iyilesme", kendiUssu - dusmanUssu, kendiUssu > dusmanUssu + 3);

			// Nexus kuralları: rakip nexusa normal vuruş işler; kendi nexusuna ve yeteneklere işlemez
			int nexusSayisi = s.computeOnServer(sv -> nexuslar(sv).size());
			kontrol("nexus: iki nexus kondu", nexusSayisi, nexusSayisi == 2);
			float[] canlar = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Nexus kirmizi = nexus(sv, "kirmizi"), mavi = nexus(sv, "mavi");
				p.teleportTo(kirmizi.getX() - 2, kirmizi.getY(), kirmizi.getZ());
				float once = kirmizi.getHealth();
				com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(p, kirmizi);
				float vurus = kirmizi.getHealth();
				kirmizi.damageCooldownTime = 0;
				kirmizi.damageCooldownTime = 0;
				AbilityManager.ekHasar(p, kirmizi, 50);
				float yetenek = kirmizi.getHealth();
				float maviOnce = mavi.getHealth();
				mavi.damageCooldownTime = 0;
				AbilityManager.durum(p).statlar.sonrakiSaldiri = 0;
				com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(p, mavi);
				return new float[] {once - vurus, vurus - yetenek, maviOnce - mavi.getHealth()};
			});
			// Wiki Nexus: 20 zırh (fiziksel vuruş × 100/120), saniyede 20 can yenilenmesi (F5)
			double nexusZirh = Nexus.veri().get("zirh").getAsDouble();
			kontrol("nexus: rakip nexusa otomatik saldiri (SG ~62, 20 zirh)", canlar[0],
					nexusZirh == 20 && Math.abs(canlar[0] - com.kuzencraft.sampiyonlar.stat.Hasar.azalt(62, nexusZirh)) < 1);
			kontrol("nexus: yetenek hasari islemedi", canlar[1], canlar[1] == 0);
			kontrol("nexus: kendi nexusuna vurulamaz", canlar[2], canlar[2] == 0);
			float yenilenmeOnce = s.computeOnServer(sv -> nexus(sv, "kirmizi").getHealth());
			c.waitTicks(25);
			float yenilenme = s.computeOnServer(sv -> nexus(sv, "kirmizi").getHealth()) - yenilenmeOnce;
			// 25 tickte saniye sınırı bir ya da iki kez geçer: +20 ya da +40
			kontrol("nexus: saniyede 20 can yenilenir", yenilenme, Math.abs(yenilenme - 20) < 0.01 || Math.abs(yenilenme - 40) < 0.01);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot(onEk + "mac-nexus");

			// Rakip nexus yıkılınca maç biter
			s.runOnServer(sv -> {
				Nexus kirmizi = nexus(sv, "kirmizi");
				kirmizi.setHealth(2);
				kirmizi.damageCooldownTime = 0;
				AbilityManager.durum(oyuncu(sv)).statlar.sonrakiSaldiri = 0;
				com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), kirmizi);
			});
			c.waitTicks(10);
			kontrol("zafer: nexus yikilinca bitti", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.BITTI);
			kontrol("zafer: kazanan mavi", "mavi".equals(Mac.kazanan()) ? 1 : 0, "mavi".equals(Mac.kazanan()));
			c.takeScreenshot(onEk + "mac-zafer");
			c.waitTicks(10 * 20);
			boolean sifir = Mac.asama() == Mac.Asama.BEKLEME;
			boolean modGeri = s.computeOnServer(sv -> oyuncu(sv).gameMode() == GameType.SURVIVAL);
			int kalanNexus = s.computeOnServer(sv -> nexuslar(sv).size());
			kontrol("sifirlama: nexuslar kaldirildi", kalanNexus, kalanNexus == 0);
			kontrol("sifirlama: beklemeye dondu", sifir ? 1 : 0, sifir);
			kontrol("sifirlama: eski oyun modu", modGeri ? 1 : 0, modGeri);

			// --- Yasaklama aşaması (LoL seçimli maç): normalde 2+ oyuncuda; testte 1 oyuncuya indir ---
			int eskiEnAz = com.kuzencraft.sampiyonlar.Ayarlar.get().macYasakEnAzOyuncu;
			com.kuzencraft.sampiyonlar.Ayarlar.get().macYasakEnAzOyuncu = 1;
			String hata3 = s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(new com.kuzencraft.sampiyonlar.client.SecimEkrani()));
			c.waitTicks(15);
			boolean yasakta = Mac.yasakAsamasinda();
			int[] yasakSn = c.computeOnClient(mc -> new int[] {com.kuzencraft.sampiyonlar.client.SecimEkrani.takim.kalanSn(),
					com.kuzencraft.sampiyonlar.client.SecimEkrani.yasakModu() ? 1 : 0});
			kontrol("yasak: baslatinca once yasaklama (30 sn, ekran yasak modunda)", yasakSn[0],
					hata3 == null && yasakta && yasakSn[0] >= 25 && yasakSn[0] <= 30 && yasakSn[1] == 1);
			// Yasaklarken şampiyon seçilemez
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			String yasaktaSecim = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			kontrol("yasak: yasaklarken sampiyon secilemez", yasaktaSecim == null ? 1 : 0, yasaktaSecim == null);
			// Karta tıkla → ön yasak; "Yasakla" → kilitli yasak
			int[] yKart = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.SecimEkrani.kartKonumu(mc, "tas_dev"));
			c.getInput().setCursorPos(yKart[0], yKart[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(10);
			String onYasak = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).yasak);
			kontrol("yasak: karta tik on yasak", "tas_dev".equals(onYasak) ? 1 : 0, "tas_dev".equals(onYasak));
			int[] yDugme = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.SecimEkrani.kilitleDugmesi(mc));
			c.getInput().setCursorPos(yDugme[0], yDugme[1]);
			c.waitTicks(2);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(10);
			boolean yasakKilit = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).yasakKilitli);
			kontrol("yasak: Yasakla dugmesi kilitledi", yasakKilit ? 1 : 0, yasakKilit && yDugme[2] == 1);
			c.takeScreenshot(onEk + "mac-yasak");
			// Herkes yasaklayınca 2 sn sonra seçime geçer; yasaklanan seçilemez, ekranda kapalı
			c.waitTicks(45);
			boolean secimde = Mac.asama() == Mac.Asama.SECIM && !Mac.yasakAsamasinda() && Mac.yasaklilar().contains("tas_dev");
			kontrol("yasak: secime gecildi, tas_dev yasakli", secimde ? 1 : 0, secimde);
			c.waitTicks(12);
			boolean ekranda = c.computeOnClient(mc -> !com.kuzencraft.sampiyonlar.client.SecimEkrani.yasakModu()
					&& com.kuzencraft.sampiyonlar.client.SecimEkrani.takim.yasaklilar().contains("tas_dev"));
			kontrol("yasak: ekran secim modunda, yasakli listede", ekranda ? 1 : 0, ekranda);
			c.takeScreenshot(onEk + "mac-yasak-secim");
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "tas_dev"));
			String yasakliSecim = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			kontrol("yasak: yasakli sampiyon secilemedi", yasakliSecim == null ? 1 : 0, yasakliSecim == null);
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			String serbest = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			kontrol("yasak: baska sampiyon secildi", "kasif".equals(serbest) ? 1 : 0, "kasif".equals(serbest));
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(Mac::iptal);
			com.kuzencraft.sampiyonlar.Ayarlar.get().macYasakEnAzOyuncu = eskiEnAz;
			c.waitTicks(5);
			s.runCommand("execute as @p run vadi ayril");
		}
		com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = false;
		if (!hatalar.isEmpty()) throw new AssertionError("Maç testleri başarısız: " + hatalar);
	}

	/**
	 * Parti 14: Ağıt Hortlağı'nın Ölüme Meydan Okuma'sı maçta. Ölümcül hasarda hemen ölmez (ölüm sayılmaz, izleyici olmaz),
	 * 7 sn hortlak kalır: dokunulmaz, yetenek kullanır (mana 0 iken bile, bedelsiz); 4 sn'den sonra Ağıt kullanılamaz.
	 * Süre dolunca maçın ölüm akışı işler (ölüm +1, izleyici), sonra doğar. Ardından Taş Dev'e dönülür.
	 */
	private void agitHortlagiPasifi() {
		// Yeni seçilen şampiyonun durumu 18. seviyeyle kurulur: maçtaki seviye/TP sonra Taş Dev'e geri yazılır
		int[] eski = s.computeOnServer(sv -> new int[] {AbilityManager.durum(oyuncu(sv)).statlar.seviye, AbilityManager.durum(oyuncu(sv)).statlar.tp});
		s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get("agit_hortlagi")));
		c.waitTicks(3);
		s.runOnServer(sv -> {
			var d = AbilityManager.durum(oyuncu(sv));
			d.statlar.derece[0] = 1;
			d.statlar.derece[3] = 1;
			d.statlar.mana = 0;
		});
		int olumOnce = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).olum);
		s.runCommand("tp @p 10 -60 10 0 20");
		c.waitTicks(2);
		s.runOnServer(sv -> oyuncu(sv).hurtServer(sv.overworld(), sv.overworld().damageSources().generic(), 1000));
		c.waitTicks(3);
		boolean[] h = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			return new boolean[] {p.isAlive() && !p.isSpectator(), com.kuzencraft.sampiyonlar.champion.OlumErtele.aktif(p),
					Mac.istatistik(p).olum == olumOnce, com.kuzencraft.sampiyonlar.champion.Dokunulmazlik.aktif(p)};
		});
		kontrol("hortlak: olumcul hasarda ayakta, olum sayilmadi, dokunulmaz", (h[0] ? 1000 : 0) + (h[1] ? 100 : 0) + (h[2] ? 10 : 0) + (h[3] ? 1 : 0),
				h[0] && h[1] && h[2] && h[3]);
		// Mana 0'dı: hortlakken bedelsiz Çorak Toprak
		s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new com.kuzencraft.sampiyonlar.network.YetenekKullanPayload(0, 0, 0)));
		int qBekleme = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[0]);
		kontrol("hortlak: yetenek kullanildi (bedelsiz)", qBekleme, qBekleme > 0);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		c.waitTicks(4);
		c.takeScreenshot(onEk + "mac-hortlak");
		c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		c.waitTicks(80); // ~4,5 sn: Ağıt artık kullanılamaz
		s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new com.kuzencraft.sampiyonlar.network.YetenekKullanPayload(3, 0, 0)));
		boolean agitYok = s.computeOnServer(sv -> !com.kuzencraft.sampiyonlar.champion.Kanal.aktif(oyuncu(sv))
				&& AbilityManager.durum(oyuncu(sv)).sayaclar[3] == 0);
		kontrol("hortlak: 4 sn'den sonra Agit kullanilamaz", agitYok ? 1 : 0, agitYok);
		c.waitTicks(60); // toplam 7 sn'yi geçti
		boolean[] o = s.computeOnServer(sv -> new boolean[] {oyuncu(sv).isSpectator(), Mac.istatistik(oyuncu(sv)).olum == olumOnce + 1,
				!com.kuzencraft.sampiyonlar.champion.OlumErtele.aktif(oyuncu(sv))});
		kontrol("hortlak: 7 sn sonra oldu (izleyici, olum +1)", (o[0] ? 100 : 0) + (o[1] ? 10 : 0) + (o[2] ? 1 : 0), o[0] && o[1] && o[2]);
		c.waitTicks(s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).oluSure) + 20); // LoL doğma süresi (seviyeye göre)
		boolean dogdu = s.computeOnServer(sv -> !oyuncu(sv).isSpectator() && oyuncu(sv).getHealth() > 1);
		kontrol("hortlak: sonra normal dogdu", dogdu ? 1 : 0, dogdu);
		s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get("tas_dev")));
		c.waitTicks(3);
		s.runOnServer(sv -> {
			var st = AbilityManager.durum(oyuncu(sv)).statlar;
			st.macBasi();
			st.seviye = eski[0];
			st.tp = eski[1];
		});
		c.waitTicks(5); // azami can özniteliği yeni seviyeye insin
		s.runOnServer(sv -> {
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			System.out.println("[MAC] hortlak sonrasi: can " + oyuncu(sv).getHealth() + "/" + oyuncu(sv).getMaxHealth() + " emilim "
					+ oyuncu(sv).getAbsorptionAmount() + " mod " + oyuncu(sv).gameMode());
		});
		c.waitTicks(3);
	}

	private static List<Nexus> nexuslar(MinecraftServer sv) {
		return sv.overworld().getEntitiesOfClass(Nexus.class, new AABB(-200, -100, -200, 200, 100, 200), e -> true);
	}

	private static Nexus nexus(MinecraftServer sv, String takim) {
		for (Nexus x : nexuslar(sv)) {
			if (x.getTeam() != null && x.getTeam().getName().equals(takim)) return x;
		}
		throw new IllegalStateException("nexus yok: " + takim);
	}

	protected static com.kuzencraft.sampiyonlar.stat.Statlar st(MinecraftServer s) {
		return AbilityManager.durum(oyuncu(s)).statlar;
	}

	/**
	 * Arayüz ekran görüntüleri: 1920x1080 pencerede GUI ölçeği 2 ve 3 için alt panel ve 10 kişilik örnek Tab tablosu
	 * (tablo istemcide sahte veriyle doldurulur; sunucunun sonraki paketi gerçeğine döndürür). Sonra pencere eski hâline.
	 */
	private static void arayuzOlcekleri(ClientGameTestContext c, String onEk) {
		int eskiOlcek = c.computeOnClient(mc -> mc.options.guiScale().get());
		var gercek = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.TabEkrani.tablo);
		var gercekObjektif = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.ObjektifHud.durum);
		c.getInput().resizeWindow(1920, 1080);
		String[] roller = {"ust", "orman", "orta", "alt", "destek"};
		for (int olcek : new int[] {2, 3}) {
			c.runOnClient(mc -> {
				mc.options.guiScale().set(olcek);
				mc.resizeGui();
			});
			c.waitTicks(3);
			c.takeScreenshot(onEk + "arayuz-hud-olcek" + olcek);
			c.getInput().holdKey(o -> o.keyPlayerList);
			c.runOnClient(mc -> {
				var satirlar = new java.util.ArrayList<com.kuzencraft.sampiyonlar.network.TabloPayload.Satir>();
				var ids = com.kuzencraft.sampiyonlar.champion.ChampionRegistry.all().stream().map(ch -> ch.id()).toList();
				String ben = mc.player.getScoreboardName();
				int benimTakim = com.kuzencraft.sampiyonlar.client.TakimRengi.benim() == 1 ? 1 : 0;
				for (int i = 0; i < 10; i++) {
					int takim = i < 5 ? benimTakim : 1 - benimTakim;
					String ad = i == 0 ? ben : (i < 5 ? "Dost" : "Rakip") + "Oyuncu" + i;
					var esya = java.util.List.of("minecraft:diamond_sword", "minecraft:iron_chestplate", i % 2 == 0 ? "minecraft:golden_apple" : "",
							i % 3 == 0 ? "minecraft:bow" : "", "", "", i == 3 ? "minecraft:leather_boots" : "", "minecraft:ender_eye"); // 6 eşya + görev yuvası + totem
					satirlar.add(new com.kuzencraft.sampiyonlar.network.TabloPayload.Satir(ad, takim, ids.get((i * 3) % ids.size()), 6 + i % 7,
							i % 4, i % 3, (i * 2) % 7, 20 + i * 13, 1500 + i * 420, i == 7 ? 23 : 0, i < 5 ? (i % 2 == 0 ? 0 : 35) : -1,
							esya, roller[i % 5], i == 2 ? 300 : 0, BUYULER[i % BUYULER.length], BUYULER[(i + 3) % BUYULER.length]));
				}
				com.kuzencraft.sampiyonlar.client.TabEkrani.tablo = new com.kuzencraft.sampiyonlar.network.TabloPayload(satirlar);
				// Örnek objektifler ve takım ejderhaları (sunucunun sonraki paketi gerçeğine döndürür)
				int simdi = com.kuzencraft.sampiyonlar.client.MacHud.durum.sureSn();
				com.kuzencraft.sampiyonlar.client.ObjektifHud.durum = new com.kuzencraft.sampiyonlar.network.ObjektifPayload(java.util.List.of(
						new com.kuzencraft.sampiyonlar.network.ObjektifPayload.Obj("ejder:bulut", false, simdi + 95),
						new com.kuzencraft.sampiyonlar.network.ObjektifPayload.Obj("baron", false, simdi + 410),
						new com.kuzencraft.sampiyonlar.network.ObjektifPayload.Obj("larva", true, 0),
						new com.kuzencraft.sampiyonlar.network.ObjektifPayload.Obj("gozcu", false, simdi + 620)),
						java.util.List.of(new com.kuzencraft.sampiyonlar.network.ObjektifPayload.Takim(java.util.List.of("cehennem", "bulut", "okyanus"), "", 0, simdi + 140),
								new com.kuzencraft.sampiyonlar.network.ObjektifPayload.Takim(java.util.List.of("dag", "hextech", "kimya", "cehennem"), "cehennem", simdi + 75, 0)));
			});
			c.waitTicks(1);
			c.takeScreenshot(onEk + "arayuz-tab-olcek" + olcek);
			c.getInput().releaseKey(o -> o.keyPlayerList);
		}
		c.runOnClient(mc -> {
			com.kuzencraft.sampiyonlar.client.TabEkrani.tablo = gercek;
			com.kuzencraft.sampiyonlar.client.ObjektifHud.durum = gercekObjektif;
			mc.options.guiScale().set(eskiOlcek);
			mc.resizeGui();
		});
		c.getInput().resizeWindow(854, 480);
		c.waitTicks(3);
	}
}
