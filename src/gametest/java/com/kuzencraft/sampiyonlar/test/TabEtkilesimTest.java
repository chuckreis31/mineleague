package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.AtisAyari;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.TabEkrani;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Pingler;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.DurumPingPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Tab etkileşimi testi (Ar-Ge 23 B15):
 * Tab açıkken fare imleci serbest, tıklayıp durum pingi (dost R, rakip kayıp + SonGorulen seviye/eşya güvenlik süzgeci),
 * satır sıralama (Rol / Altın / KDA), spam sınırı ve susturma (ping + sohbet + maç sonu sıfırlama).
 * "Kamera serbest" ayarı ({@link AtisAyari#tabFareSerbest} = false): Tab basılıyken tablo etkileşimsiz, tıklama tabloya gitmez;
 * imleç tuşu ({@code TABLO_IMLEC_TUSU}) da basılınca imleç serbest kalır ve tıklama çalışır.
 */
@Katman(Katman.HIZLI)
public class TabEtkilesimTest extends TestTabani {
	private final List<String> sahteler = new ArrayList<>();

	public TabEtkilesimTest() {
		bicim = "%.0f";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				n.kamplar = new ArrayList<>();
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			int bas = bekle(300, sv -> Mac.asama() == Mac.Asama.OYUN);
			kontrol("mac basladi", bas, bas >= 0);

			s.runCommand("tp @p -100.5 -60 0.5 0 0");
			c.waitTicks(6);

			String dostAd = "TabDostB15", rakipAd = "TabRakipB15";
			try {
				s.runOnServer(sv -> {
					ServerPlayer d = sahte(sv, dostAd, Takimlar.MAVI, "sancak_prensi", new Vec3(-98.5, -60, 4.5));
					ServerPlayer r = sahte(sv, rakipAd, Takimlar.KIRMIZI, "sancak_prensi", new Vec3(-96.5, -60, 0.5));
					Mac.Istatistik di = Mac.istatistik(d);
					di.rol = "orman";
					di.altin = 3200;
					di.oldurme = 1;
					di.olum = 4;
					di.asist = 1;
					di.esyalar.set(0, "uzun_kilic");
					PlayerState dps = AbilityManager.durum(d);
					if (dps != null && dps.statlar != null) {
						dps.statlar.seviye = 1;
						dps.statlar.derece[3] = 1;
						dps.sayaclar[3] = 0;
					}
					PlayerState rps = AbilityManager.durum(r);
					if (rps != null && rps.statlar != null) rps.statlar.seviye = 1;
					Mac.Istatistik ri = Mac.istatistik(r);
					ri.rol = "ust";
					ri.esyalar.set(0, "cizme");

					Mac.Istatistik ben = Mac.istatistik(oyuncu(sv));
					ben.rol = "nisanci";
					ben.altin = 1400;
					ben.oldurme = 3;
					ben.olum = 1;
					ben.asist = 1;
				});

				// SonGorulen görür hâlde sv.1 + cizme kaydetsin ve TabloPayload istemciye gelsin
				c.waitTicks(20);

				// Rakibi sise çek (-100.5, -60, -49.5: görüş menzilinin dışı), ardından gizlice sv.6 ve 2. eşya ver
				s.runOnServer(sv -> sv.getPlayerList().getPlayerByName(rakipAd).snapTo(-100.5, -60, -49.5, 0, 0));
				int sisTick = bekle(40, sv -> Sis.gizliMi(Takimlar.MAVI, sv.getPlayerList().getPlayerByName(rakipAd)));
				kontrol("rakip siste kayboldu", sisTick >= 0 ? 1 : 0, sisTick >= 0);

				s.runOnServer(sv -> {
					ServerPlayer r = sv.getPlayerList().getPlayerByName(rakipAd);
					AbilityManager.durum(r).statlar.seviye = 6;
					Mac.istatistik(r).esyalar.set(1, "hancer");
				});
				c.waitTicks(15);

				boolean bastaTutulu = c.computeOnClient(mc -> mc.mouseHandler.isMouseGrabbed());
				// 2. Tab'ı aç → imleç serbest, ekran görüntüsü al
				c.getInput().holdKey(o -> o.keyPlayerList);
				for (int i = 0; i < 15 && !c.computeOnClient(mc -> TabEkrani.acik()); i++) c.waitTicks(1);
				c.waitTicks(4);
				boolean acikVeSerbest = c.computeOnClient(mc -> TabEkrani.acik() && !mc.mouseHandler.isMouseGrabbed());
				kontrol("Tab acikken fare imleci serbest", acikVeSerbest ? 1 : 0, acikVeSerbest);
				c.takeScreenshot("tab-etkilesim");

				// 3. Sıralama: Altın (dostBot 3200 > Player0 1400) -> KDA (Player0 4.0 > dostBot 0.5) -> Rol
				tiklaTab("sira:altin");
				List<String> altinSira = c.computeOnClient(mc -> TabEkrani.gorunenSira(true));
				kontrol("altina gore siralama en zengin dostu one aldi", altinSira.isEmpty() ? 0 : 1,
						c.computeOnClient(mc -> TabEkrani.siraModu()) == TabEkrani.SIRA_ALTIN && !altinSira.isEmpty() && dostAd.equals(altinSira.get(0)));

				tiklaTab("sira:kda");
				List<String> kdaSira = c.computeOnClient(mc -> TabEkrani.gorunenSira(true));
				kontrol("KDA siralamasi en yuksek KDA oyuncuyu one aldi", kdaSira.isEmpty() ? 0 : 1,
						c.computeOnClient(mc -> TabEkrani.siraModu()) == TabEkrani.SIRA_KDA && !kdaSira.isEmpty()
								&& kdaSira.get(0).equals(c.computeOnClient(mc -> mc.player.getScoreboardName())));

				tiklaTab("sira:rol");
				kontrol("rol siralamasina donuldu", c.computeOnClient(mc -> TabEkrani.siraModu()),
						c.computeOnClient(mc -> TabEkrani.siraModu()) == TabEkrani.SIRA_ROL);

				// 4. Tıklayıp ping: dost satırı (R hazır), dost eşya, rakip satırı (SonGorulen sv.1), görünen vs sisteki eşya
				s.runOnServer(sv -> Pingler.kabul = 0);
				tiklaTab("satir:" + dostAd);
				int p1 = s.computeOnServer(sv -> Pingler.kabul);
				String dUlti = s.computeOnServer(sv -> Pingler.sonDurumMesaji == null ? "" : Pingler.sonDurumMesaji.getString());
				kontrol("dost satira tik R durum pingi atti", p1, p1 == 1 && dUlti.contains(dostAd));

				tiklaTab("esya:" + dostAd + ":0");
				int p2 = s.computeOnServer(sv -> Pingler.kabul);
				kontrol("dost esya yuvasina tik esya pingi atti", p2, p2 == 2);

				tiklaTab("satir:" + rakipAd);
				int p3 = s.computeOnServer(sv -> Pingler.kabul);
				String rKayip = s.computeOnServer(sv -> Pingler.sonDurumMesaji == null ? "" : Pingler.sonDurumMesaji.getString());
				kontrol("rakip satira tik SonGorulen seviye 1 ile kayip pingi atti", p3, p3 == 3 && rKayip.contains(rakipAd) && rKayip.contains("1"));

				// Sisteki yeni eşya (yuva 1) sahte paketle bile sızmaz; görünen yuva 0 çalışır
				c.runOnClient(mc -> ClientPlayNetworking.send(new DurumPingPayload(DurumPingPayload.TAB_OYUNCU, 1, rakipAd)));
				c.waitTicks(3);
				int pSisteki = s.computeOnServer(sv -> Pingler.kabul);
				kontrol("sisteki gorunmeyen esya pingi engellendi", pSisteki, pSisteki == 3);

				tiklaTab("esya:" + rakipAd + ":0");
				int pGoren = s.computeOnServer(sv -> Pingler.kabul);
				kontrol("rakibin gorunen esyasi pinglendi", pGoren, pGoren == 4);

				// 5. Spam sınırı: mevcut ping sınırından geçer
				s.runOnServer(sv -> {
					Pingler.sifirla(oyuncu(sv).getUUID());
					Pingler.kabul = 0;
				});
				c.runOnClient(mc -> {
					for (int i = 0; i < Pingler.SINIR + 3; i++) {
						ClientPlayNetworking.send(new DurumPingPayload(DurumPingPayload.TAB_OYUNCU, -1, dostAd));
					}
				});
				c.waitTicks(4);
				int spamKabul = s.computeOnServer(sv -> Pingler.kabul);
				kontrol("Tab pingi spam sinirina uyar", spamKabul, spamKabul == Pingler.SINIR);

				// 6. Susturma: tıklayınca sunucu pingi süzülür ve ALLOW_CHAT reddeder; açınca düzelir
				s.runOnServer(sv -> Pingler.sifirla(oyuncu(sv).getUUID()));
				tiklaTab("sustur:" + dostAd);
				c.waitTicks(2);
				boolean susturAcik = c.computeOnClient(mc -> TabEkrani.susturulduMu(dostAd))
						&& s.computeOnServer(sv -> Pingler.susturduMu(oyuncu(sv).getUUID(), dostAd));
				int susturTeslim = s.computeOnServer(sv -> {
					ServerPlayer db = sv.getPlayerList().getPlayerByName(dostAd);
					Pingler.sifirla(db.getUUID());
					Pingler.gonder(db, Pingler.TEHLIKE, db.position(), -1);
					return Pingler.sonTeslimSayisi;
				});
				boolean sohbetEngelli = c.computeOnClient(mc -> !ClientReceiveMessageEvents.ALLOW_CHAT.invoker()
						.allowReceiveChatMessage(Component.literal("deneme"), null, new GameProfile(UUID.randomUUID(), dostAd), null, Instant.now()));
				kontrol("susturma ping ve sohbeti engelledi", (susturAcik && sohbetEngelli && susturTeslim == 1) ? 1 : 0,
						susturAcik && sohbetEngelli && susturTeslim == 1);

				tiklaTab("sustur:" + dostAd);
				c.waitTicks(2);
				int acikTeslim = s.computeOnServer(sv -> {
					ServerPlayer db = sv.getPlayerList().getPlayerByName(dostAd);
					Pingler.sifirla(db.getUUID());
					Pingler.gonder(db, Pingler.TEHLIKE, db.position(), -1);
					return Pingler.sonTeslimSayisi;
				});
				boolean sohbetAcik = c.computeOnClient(mc -> ClientReceiveMessageEvents.ALLOW_CHAT.invoker()
						.allowReceiveChatMessage(Component.literal("deneme"), null, new GameProfile(UUID.randomUUID(), dostAd), null, Instant.now()));
				kontrol("susturmayi kaldirinca ping ve sohbet geri geldi", (sohbetAcik && acikTeslim == 2) ? 1 : 0,
						sohbetAcik && acikTeslim == 2);

				// 6b. "Kamera serbest" ayarı: Tab basılıyken tablo etkileşimsiz; imleç tuşuyla etkileşim açılır
				c.runOnClient(mc -> AtisAyari.get().tabFareSerbest = false);
				c.waitTicks(4);
				boolean etkilesimsiz = c.computeOnClient(mc -> TabEkrani.acik() && !TabEkrani.etkilesim());
				boolean geriTutuldu = c.computeOnClient(mc -> mc.mouseHandler.isMouseGrabbed());
				kontrol("kamera serbest: Tab acik ama tablo etkilesimsiz (imlec basta tutulu=" + bastaTutulu + ", simdi=" + geriTutuldu + ")",
						etkilesimsiz ? 1 : 0, etkilesimsiz && geriTutuldu == bastaTutulu);
				tiklaTab("sira:altin");
				int siraDokunulmadi = c.computeOnClient(mc -> TabEkrani.siraModu());
				kontrol("kamera serbest: tiklama tabloya gitmedi (sira modu rol kaldi)", siraDokunulmadi, siraDokunulmadi == TabEkrani.SIRA_ROL);
				c.getInput().holdKey(SampiyonlarClient.TABLO_IMLEC_TUSU);
				c.waitTicks(4);
				boolean imlecTusuyla = c.computeOnClient(mc -> TabEkrani.etkilesim() && !mc.mouseHandler.isMouseGrabbed());
				kontrol("kamera serbest: imlec tusu basiliyken imlec serbest", imlecTusuyla ? 1 : 0, imlecTusuyla);
				tiklaTab("sira:altin");
				int siraImlecle = c.computeOnClient(mc -> TabEkrani.siraModu());
				kontrol("kamera serbest: imlec tusuyla tiklama calisti (sira modu altin)", siraImlecle, siraImlecle == TabEkrani.SIRA_ALTIN);
				tiklaTab("sira:rol");
				c.getInput().releaseKey(SampiyonlarClient.TABLO_IMLEC_TUSU);
				c.waitTicks(4);
				boolean birakinca = c.computeOnClient(mc -> TabEkrani.acik() && !TabEkrani.etkilesim() && mc.mouseHandler.isMouseGrabbed() == bastaTutulu);
				kontrol("kamera serbest: imlec tusu birakilinca etkilesim kapandi", birakinca ? 1 : 0, birakinca);
				c.runOnClient(mc -> AtisAyari.get().tabFareSerbest = true);
				c.waitTicks(4);
				boolean yineSerbest = c.computeOnClient(mc -> TabEkrani.etkilesim() && !mc.mouseHandler.isMouseGrabbed());
				kontrol("fare serbest ayarina donunce imlec yine serbest", yineSerbest ? 1 : 0, yineSerbest);

				// 7. Tekrar susturup maçı bitir → maç sonu sıfırlaması
				tiklaTab("sustur:" + dostAd);
				c.waitTicks(2);
				c.getInput().releaseKey(o -> o.keyPlayerList);
				c.waitTicks(3);
				s.runOnServer(sv -> {
					Mac.iptal(sv);
					temizleSahteler(sv);
				});
				for (int i = 0; i < 20 && c.computeOnClient(mc -> TabEkrani.susturulduMu(dostAd)); i++) c.waitTicks(1);
				boolean macSonuSifir = !c.computeOnClient(mc -> TabEkrani.susturulduMu(dostAd))
						&& !s.computeOnServer(sv -> Pingler.susturduMu(oyuncu(sv).getUUID(), dostAd));
				kontrol("mac sonunda susturma durumu sifirlandi", macSonuSifir ? 1 : 0, macSonuSifir);
			} finally {
				c.getInput().releaseKey(o -> o.keyPlayerList);
				c.getInput().releaseKey(SampiyonlarClient.TABLO_IMLEC_TUSU);
				c.runOnClient(mc -> AtisAyari.get().tabFareSerbest = true);
				s.runOnServer(this::temizleSahteler);
			}
		}
		bitir("Tab etkileşimi (B15)");
	}

	private void tiklaTab(String hedef) {
		int[] k = c.computeOnClient(mc -> TabEkrani.tikKonumu(mc, hedef));
		c.getInput().setCursorPos(k[0], k[1]);
		c.waitTicks(1);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
	}

	private ServerPlayer sahte(MinecraftServer sv, String ad, String takim, String sampiyon, Vec3 yer) {
		ServerLevel l = (ServerLevel) oyuncu(sv).level();
		FakePlayer f = new FakePlayer(l, new GameProfile(UUID.nameUUIDFromBytes(("tabetk:" + ad).getBytes()), ad)) {
			@Override
			public net.minecraft.world.scores.PlayerTeam getTeam() {
				return level().getScoreboard().getPlayersTeam(getScoreboardName());
			}
		};
		f.snapTo(yer.x, yer.y, yer.z, 0, 0);
		var liste = sv.getPlayerList();
		liste.broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
		liste.getPlayers().add(f);
		liste.getPlayersByUUID().put(f.getUUID(), f);
		kadroya(f, takim);
		l.addNewPlayer(f);
		AbilityManager.sampiyonSec(f, ChampionRegistry.get(sampiyon));
		sahteler.add(ad);
		return f;
	}

	private void temizleSahteler(MinecraftServer sv) {
		var liste = sv.getPlayerList();
		for (String ad : sahteler) {
			ServerPlayer f = sv.getPlayerList().getPlayerByName(ad);
			if (f == null) continue;
			AbilityManager.sampiyonSec(f, null);
			Takimlar.katil(f, null);
			Mac.testSatiri(f.getUUID(), null, null, null);
			f.level().removePlayerImmediately(f, Entity.RemovalReason.DISCARDED);
			liste.getPlayers().remove(f);
			liste.getPlayersByUUID().remove(f.getUUID());
			liste.broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(f.getUUID())));
			AbilityManager.durumuAt(f.getUUID());
		}
		sahteler.clear();
	}
}
