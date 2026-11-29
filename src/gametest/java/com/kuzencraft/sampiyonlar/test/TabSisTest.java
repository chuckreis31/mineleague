package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.CubukBilgisi;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.TabEkrani;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Tab'da rakip son görüldüğü hâliyle (Ar-Ge 18 H, {@code mac/SonGorulen}): sisteki rakip eşya alır, seviye/CS kazanır →
 * istemcideki tablo eski; görününce yeni. Hiç görülmemiş = başlangıç hâli; ölü ve görünmez rakip yenilenmez; KDA açık; dost
 * hep güncel; izleyici ortak sis, op hakem tam; maç bitince açık, yeni maçta silinir. Hesaba girmemiş rakip gizli başlar.
 */
@Katman(Katman.ORTA)
public class TabSisTest extends TestTabani {
	/**
	 * Şampiyon görüşü ≈ 24,5 blok. SIS 40 blok: can çubuğu menzilinin (48) içinde ama sisin ardında, yani o satırı yalnız sis
	 * süzer. UZAK: dost, iki takımın görüşünün de dışında.
	 */
	private static final Vec3 BEN = new Vec3(-100.5, -60, 0.5), SIS = new Vec3(-100.5, -60, -39.5),
			ACIK = new Vec3(-97.5, -60, -9.5), UZAK = new Vec3(-160.5, -60, 60.5);
	private static final String RAKIP = "TabRakip", DOST = "TabDost", IZLEYEN = "TabIzleyen", GEC = "TabGec";
	private static final String BASLANGIC = "1/0/-", BIR = "7/33/uzun_kilic", IKI = "11/90/uzun_kilic,cizme",
			UC = "12/104/uzun_kilic,cizme,hancer", DORT = "13/120/uzun_kilic,cizme,hancer,yakut";

	private final List<String> sahteler = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			macKur();
			sis();
			olumVeGorunmezlik();
			izleyiciler();
			hesabaGirmemisRakip();
			macSonuVeYeniMac();
			s.runOnServer(this::temizleSahteler);
			c.waitTicks(5);
			s.runCommand("execute as @p run vadi ayril");
		}
		bitir("Tab sis");
	}

	private void macKur() {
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
		int t = bekle(300, sv -> Mac.asama() == Mac.Asama.OYUN);
		kontrol("mac basladi", t, t >= 0);
		s.runCommand("tp @p " + BEN.x + " " + BEN.y + " " + BEN.z + " 180 0");
		c.waitTicks(10);
		s.runOnServer(sv -> {
			sahte(sv, RAKIP, "kirmizi", "sancak_prensi", SIS);
			sahte(sv, DOST, "mavi", "sancak_prensi", UZAK);
		});
		c.waitTicks(15);
	}

	/** Sisteki değişim gitmez, görününce gelir, yine sise girince o hâliyle donar. */
	private void sis() {
		boolean gizli = s.computeOnServer(sv -> Sis.gizliMi("mavi", bul(sv, RAKIP)));
		kontrol("rakip siste", gizli, gizli);
		degistir(RAKIP, 7, 33, "uzun_kilic");
		degistir(DOST, 9, 50, "cizme");
		s.runOnServer(sv -> Mac.istatistik(bul(sv, RAKIP)).oldurme = 3);
		c.waitTicks(30);
		esit("sunucu: hic gorulmemis rakip baslangic halinde", BASLANGIC, sunucu(RAKIP));
		esit("istemci: hic gorulmemis rakip baslangic halinde", BASLANGIC, istemci(RAKIP));
		esit("istemci: dost uzakta da guncel", "9/50/cizme", istemci(DOST));
		int oldurme = c.computeOnClient(mc -> satir(TabEkrani.tablo.satirlar(), RAKIP).oldurme());
		kontrol("istemci: sisteki rakibin KDA'si acik", oldurme, oldurme == 3);

		tasi(ACIK);
		esitOlunca("gorununce seviye, CS, esya gelir", BIR);

		tasi(SIS);
		sisteBekle();
		degistir(RAKIP, 11, 90, "uzun_kilic", "cizme");
		c.waitTicks(50); // Tab saniyede bir gider
		esit("sunucu: sisteyken alinan esya/seviye/CS gitmez", BIR, sunucu(RAKIP));
		esit("istemci: sisteyken alinan esya/seviye/CS yok", BIR, istemci(RAKIP));
		ekran("siste");

		tasi(ACIK);
		esitOlunca("yeniden gorununce yenilenir", IKI);
		ekran("gorundu");
	}

	private void olumVeGorunmezlik() {
		s.runOnServer(sv -> Mac.istatistik(bul(sv, RAKIP)).oluSure = 600);
		degistir(RAKIP, 12, 104, "uzun_kilic", "cizme", "hancer");
		c.waitTicks(50);
		esit("olu rakip (dogmayi beklerken alisveris) yenilenmez", IKI, istemci(RAKIP));
		int sayac = c.computeOnClient(mc -> satir(TabEkrani.tablo.satirlar(), RAKIP).oluSn());
		kontrol("olum sayaci acik", sayac, sayac > 0);
		s.runOnServer(sv -> Mac.istatistik(bul(sv, RAKIP)).oluSure = 0);
		esitOlunca("dogunca gorunurse yenilenir", UC);

		s.runOnServer(sv -> Gorunmezlik.ver(bul(sv, RAKIP), 600));
		sisteBekle();
		degistir(RAKIP, 13, 120, "uzun_kilic", "cizme", "hancer", "yakut");
		c.waitTicks(50);
		esit("gorunmez rakip yenilenmez", UC, istemci(RAKIP));
		s.runOnServer(sv -> Gorunmezlik.kaldir(bul(sv, RAKIP)));
		esitOlunca("gorunmezlik bitince yenilenir", DORT);
		tasi(SIS);
		sisteBekle();
	}

	/** Öbür takımın, izleyicinin ve hakemin tablosu. */
	private void izleyiciler() {
		degistir(RAKIP, 15, 150, "kazma");
		c.waitTicks(10);
		s.runOnServer(sv -> sahte(sv, IZLEYEN, null, null, BEN.add(2, 0, 2)));
		c.waitTicks(10);
		esit("kendi takimi guncel", "15/150/kazma", bakis(RAKIP, RAKIP));
		esit("kirmizidan: hic gorulmemis mavi baslangic halinde", BASLANGIC, bakis(RAKIP, DOST));
		esit("izleyici: rakip takimin son gordugu", DORT, bakis(IZLEYEN, RAKIP));
		esit("izleyici: hic gorulmemis mavi baslangic halinde", BASLANGIC, bakis(IZLEYEN, DOST));
		boolean serbest = s.computeOnServer(sv -> {
			ServerPlayer f = bul(sv, IZLEYEN);
			sv.getPlayerList().op(f.nameAndId());
			f.setGameMode(GameType.SPECTATOR);
			return Sis.serbestGorur(f);
		});
		kontrol("op izleyici serbest gorur", serbest, serbest);
		esit("hakem: kirmizi guncel", "15/150/kazma", bakis(IZLEYEN, RAKIP));
		esit("hakem: mavi guncel", "9/50/cizme", bakis(IZLEYEN, DOST));
		s.runOnServer(sv -> sv.getPlayerList().deop(bul(sv, IZLEYEN).nameAndId()));
	}

	/** Yeniden bağlanan rakip yeni kimlikle gelir: ilk sis hesabına kadar da gizli, can çubuğu seviyesi gitmez. */
	private void hesabaGirmemisRakip() {
		boolean[] v = s.computeOnServer(sv -> {
			ServerPlayer f = sahte(sv, GEC, "kirmizi", "sancak_prensi", SIS.add(1, 0, 0));
			ServerPlayer ben = oyuncu(sv);
			return new boolean[] {Sis.istemcidenGizle(ben, f),
					CubukBilgisi.satirlar(ben).stream().noneMatch(r -> r.kimlik() == f.getId())};
		});
		kontrol("hesaba girmemis rakip gizli", v[0], v[0]);
		kontrol("hesaba girmemis rakibin can cubugu seviyesi yok", v[1], v[1]);
		s.runOnServer(sv -> bul(sv, GEC).snapTo(ACIK.x + 2, ACIK.y, ACIK.z, 0, 0));
		int t = bekle(40, sv -> !Sis.istemcidenGizle(oyuncu(sv), bul(sv, GEC)));
		kontrol("gorus alanindaysa ilk hesapta acilir", t, t >= 0);
	}

	private void macSonuVeYeniMac() {
		s.runOnServer(sv -> Mac.bitir(sv, "mavi"));
		esit("mac bitince guncel", "15/150/kazma", sunucu(RAKIP));
		s.runOnServer(sv -> {
			Mac.iptal(sv);
			Mac.testSatiri(bul(sv, RAKIP).getUUID(), "kirmizi", RAKIP, ""); // yeni kadro satırı: kayıt taşınmamalı
		});
		esit("mac sifirlaninca kayit silinir", BASLANGIC, bakis(IZLEYEN, RAKIP));
	}

	// --- Yardımcılar ---

	private void esit(String ad, String beklenen, String olan) {
		kontrol(ad, olan, beklenen.equals(olan));
	}

	/** İstemciye gelen tablo bu hâle gelene dek bekler. */
	private void esitOlunca(String ad, String beklenen) {
		for (int i = 0; i < 80 && !beklenen.equals(istemci(RAKIP)); i++) c.waitTick();
		esit(ad, beklenen, istemci(RAKIP));
	}

	private void sisteBekle() {
		int t = bekle(40, sv -> Sis.gizliMi("mavi", bul(sv, RAKIP)));
		kontrol("rakip gozden kayboldu", t, t >= 0);
	}

	private void tasi(Vec3 yer) {
		s.runOnServer(sv -> bul(sv, RAKIP).snapTo(yer.x, yer.y, yer.z, 0, 0));
	}

	private void degistir(String ad, int seviye, int cs, String... esyalar) {
		s.runOnServer(sv -> {
			ServerPlayer p = bul(sv, ad);
			AbilityManager.durum(p).statlar.seviye = seviye;
			Mac.Istatistik ist = Mac.istatistik(p);
			ist.minyon = cs;
			for (int i = 0; i < ist.esyalar.size(); i++) ist.esyalar.set(i, i < esyalar.length ? esyalar[i] : "");
		});
	}

	private String sunucu(String hedef) {
		return s.computeOnServer(sv -> ozet(satir(Mac.tabloSatirlari(sv, oyuncu(sv)), hedef)));
	}

	private String bakis(String alici, String hedef) {
		return s.computeOnServer(sv -> ozet(satir(Mac.tabloSatirlari(sv, bul(sv, alici)), hedef)));
	}

	private String istemci(String hedef) {
		return c.computeOnClient(mc -> ozet(satir(TabEkrani.tablo.satirlar(), hedef)));
	}

	private static TabloPayload.Satir satir(List<TabloPayload.Satir> l, String ad) {
		for (TabloPayload.Satir r : l) if (r.ad().equals(ad)) return r;
		return null;
	}

	private static String ozet(TabloPayload.Satir r) {
		if (r == null) return "satir yok";
		String e = String.join(",", r.esyalar().stream().filter(x -> !x.isEmpty()).toList());
		return r.seviye() + "/" + r.minyon() + "/" + (e.isEmpty() ? "-" : e);
	}

	private void ekran(String ad) {
		c.getInput().holdKey(o -> o.keyPlayerList);
		c.waitTicks(4);
		c.takeScreenshot(ekranOnEki + ad);
		c.getInput().releaseKey(o -> o.keyPlayerList);
		c.waitTicks(2);
	}

	private static ServerPlayer bul(MinecraftServer sv, String ad) {
		return sv.getPlayerList().getPlayerByName(ad);
	}

	/** Oyuncu listesinde sahte şampiyon (SisSahipTest'teki gibi); {@code takim} null = kadro dışı izleyen. */
	private ServerPlayer sahte(MinecraftServer sv, String ad, String takim, String sampiyon, Vec3 yer) {
		var l = sv.overworld();
		FakePlayer f = new FakePlayer(l, new GameProfile(UUID.nameUUIDFromBytes(("tabsis:" + ad).getBytes()), ad)) {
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
		if (takim != null) kadroya(f, takim); // dünyaya eklenmeden: takip ilk andan kadro kuralıyla
		l.addNewPlayer(f);
		if (sampiyon != null) AbilityManager.sampiyonSec(f, ChampionRegistry.get(sampiyon));
		sahteler.add(ad);
		return f;
	}

	private void temizleSahteler(MinecraftServer sv) {
		var liste = sv.getPlayerList();
		for (String ad : sahteler) {
			ServerPlayer f = bul(sv, ad);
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
