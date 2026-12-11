package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.GorunmezlikAlani;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.IkiAsamali;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.DumanNinja;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.CameraType;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;

/**
 * 23. parti: Akali ({@code duman_ninja}). Hedefler antrenman kuklası (1000 can, 0 zırh/büyü direnci, şampiyon sayılır).
 * Oyuncu mavi takımda, (0.5, -60, 0.5)'te güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok, kritik
 * yok): SG 62 + 3,3 × 17 = 118,1 (bonus SG 0, YG 0). Enerji 200. 1 blok = 56 LoL birimi.
 * <ul>
 *   <li>Pasif: yetenek şampiyona değince halka (500); halkadan çıkınca güçlü kama: 182 + 0,6 bonus SG = 182 büyü.</li>
 *   <li>Q: 145 + 0,65 SG = 221,77 büyü (koni 500, 20°); ucundaki hedef %50 yavaşlar.</li>
 *   <li>W: duman alanı; içinde Akali görünmez (rakip seçemez/oto saldıramaz), saldırı ve hasar kısa süre açığa çıkarır,
 *       alan dışında görünür; +100 enerji ve +100 azami enerji. Rakip kulesinin menzilinde (gerçek görüş) gizli sayılmaz.</li>
 *   <li>E: 105 + 0,3 SG = 140,43 + geri takla; ikinci basış işaretliye atılır: 245 + 0,7 SG = 327,67.</li>
 *   <li>R: hedefe/içinden atılma 330 (+0,5 bonus SG); 2,5 sn sonra ikinci atılma 210 × (1 + 2 × eksik can / 0,7).</li>
 * </ul>
 */
public class Parti23AkaliTest extends TestTabani {
	private static final double SG = 118.1;
	private static final String RAKIP = "AkaliRakip";
	private final List<String> sahteler = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		this.ekranOnEki = "parti23akali-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			damga();
			besNokta();
			perde();
			cevik();
			infaz();
			gorunum();

			s.runOnServer(this::temizleSahteler);
			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti23akali-sonu");
		}
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			kuleGercekGorus();
		}
		if (!hatalar.isEmpty()) throw new AssertionError("23. parti (Akali) testleri başarısız: " + hatalar);
	}

	// --- Pasif: Suikastçının Damgası ---------------------------------------------------------------------------------------

	private void damga() {
		hazirla("duman_ninja");
		int k = kukla(0, 2);
		yetenek(0);
		c.waitTicks(4);
		boolean halka = s.computeOnServer(sv -> DumanNinja.halkaVar(durum(sv)));
		boolean once = s.computeOnServer(sv -> DumanNinja.kamaHazir(oyuncu(sv), durum(sv)));
		f5Ekran("pasif-halka");
		s.runCommand("tp @p 0.5 -60 -12.5 0 0"); // halkanın (500 = 8,9 blok) dışına
		c.waitTicks(4);
		boolean kama = s.computeOnServer(sv -> DumanNinja.kamaHazir(oyuncu(sv), durum(sv)));
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		c.waitTicks(3);
		f5Ekran("pasif-kama");
		saldir(k);
		c.waitTicks(12);
		float kK = kayip(k);
		boolean sonra = s.computeOnServer(sv -> DumanNinja.kamaHazir(oyuncu(sv), durum(sv)));
		double q = 145 + 0.65 * SG;
		kontrol("Akali pasif: Q sampiyona degince halka", halka, halka);
		kontrol("Akali pasif: halkadayken kama hazir degil", once, !once);
		kontrol("Akali pasif: halkadan cikinca kama hazir", kama, kama);
		kontrol("Akali pasif: guclu kama 182 buyu", DumanNinja.sonPasif, Math.abs(DumanNinja.sonPasif - 182) < 0.5);
		kontrol("Akali pasif: Q + vurus + 182", kK, Math.abs(kK - (q + SG + 182)) < 3);
		kontrol("Akali pasif: kama harcandi", sonra, !sonra);
		temizle();
	}

	// --- Q: Beş Nokta Saldırısı ----------------------------------------------------------------------------------------------

	private void besNokta() {
		hazirla("duman_ninja");
		int yakin = kukla(0, 2);
		int uc = kukla(0, 8.4);
		int yan = kukla(4.5, 2);
		yetenek(0);
		c.waitTicks(2);
		f5Ekran("q-koni");
		double yYakin = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, yakin)));
		double yUc = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(kuklaVarlik(sv, uc)));
		c.waitTicks(8);
		float a = kayip(yakin), b = kayip(uc), d = kayip(yan);
		double q = 145 + 0.65 * SG;
		kontrol("Akali Q: yakindaki 221,77 buyu", a, Math.abs(a - q) < 1);
		kontrol("Akali Q: uctaki 221,77 buyu", b, Math.abs(b - q) < 1);
		kontrol("Akali Q: koni disindaki etkilenmez", d, d == 0);
		kontrol("Akali Q: iki isabet", DumanNinja.sonQSayisi, DumanNinja.sonQSayisi == 2);
		kontrol("Akali Q: uctaki %50 yavas", yUc, Math.abs(yUc - 0.5) < 0.01);
		kontrol("Akali Q: yakindaki yavaslamaz", yYakin, yYakin == 0);
		temizle();
	}

	// --- W: Alacakaranlık Perdesi (görünmezlik + enerji) ---------------------------------------------------------------------

	private void perde() {
		hazirla("duman_ninja");
		s.runOnServer(sv -> sahte(sv, RAKIP, Takimlar.KIRMIZI, 10.5, -8.5));
		c.waitTicks(3);
		int k = kukla(0, 1.6);
		boolean[] once = s.computeOnServer(sv -> new boolean[] {Hedefleme.secilebilir(bul(sv), oyuncu(sv)),
				OtomatikSaldiri.hedefOlabilir(bul(sv), oyuncu(sv))});
		double azami0 = s.computeOnServer(sv -> st(sv).maxMana());
		yetenek(1);
		c.waitTicks(5);
		boolean[] icinde = s.computeOnServer(sv -> new boolean[] {Gorunmezlik.aktif(oyuncu(sv)), GorunmezlikAlani.gizli(oyuncu(sv)),
				Hedefleme.secilebilir(bul(sv), oyuncu(sv)), OtomatikSaldiri.hedefOlabilir(bul(sv), oyuncu(sv)),
				Gorunmezlik.gizliMi(bul(sv), oyuncu(sv))});
		double azami1 = s.computeOnServer(sv -> st(sv).maxMana());
		f5Ekran("w-duman");
		c.waitTicks(30);
		double enerji = s.computeOnServer(sv -> st(sv).mana);

		// Saldırı görünmezliği bozar, kilit (seviye 16+: 0,625 sn) bitince yeniden gizlenir
		saldir(k);
		c.waitTicks(3);
		boolean saldiriBozdu = !s.computeOnServer(sv -> Gorunmezlik.aktif(oyuncu(sv)));
		c.waitTicks(20);
		boolean yeniden = s.computeOnServer(sv -> Gorunmezlik.aktif(oyuncu(sv)));

		// Alandaki Akali'ye değen hasar kısa süre açığa çıkarır (MC uyarlaması, mcHasarAciga 0,5 sn)
		s.runOnServer(sv -> oyuncu(sv).hurtServer(sv.overworld(), oyuncu(sv).damageSources().magic(), 1F));
		c.waitTicks(2);
		boolean hasarBozdu = !s.computeOnServer(sv -> Gorunmezlik.aktif(oyuncu(sv)));
		c.waitTicks(16);
		boolean hasarSonra = s.computeOnServer(sv -> Gorunmezlik.aktif(oyuncu(sv)));

		// Alanın dışına çıkınca görünür
		s.runCommand("tp @p 0.5 -60 -20.5 0 0");
		c.waitTicks(3);
		boolean disarida = s.computeOnServer(sv -> Gorunmezlik.aktif(oyuncu(sv)));
		boolean disSecilir = s.computeOnServer(sv -> Hedefleme.secilebilir(bul(sv), oyuncu(sv)));

		kontrol("Akali W oncesi: rakip secebilir", once[0], once[0]);
		kontrol("Akali W oncesi: rakip oto saldirabilir", once[1], once[1]);
		kontrol("Akali W: dumanda gorunmez", icinde[0], icinde[0] && icinde[1]);
		kontrol("Akali W: rakip nisanla secemez", icinde[2], !icinde[2]);
		kontrol("Akali W: rakip oto saldiramaz", icinde[3], !icinde[3]);
		kontrol("Akali W: gizliMi (kule yok)", icinde[4], icinde[4]);
		kontrol("Akali W: azami enerji 200 -> 300", azami1, Math.abs(azami0 - 200) < 0.01 && Math.abs(azami1 - 300) < 0.01);
		kontrol("Akali W: +100 enerji (300)", enerji, enerji > 299);
		kontrol("Akali W: saldiri gorunmezligi bozar", saldiriBozdu, saldiriBozdu);
		kontrol("Akali W: kilit bitince yeniden gizlenir", yeniden, yeniden);
		kontrol("Akali W: hasar aciga cikarir", hasarBozdu, hasarBozdu);
		kontrol("Akali W: hasardan sonra yeniden gizlenir", hasarSonra, hasarSonra);
		kontrol("Akali W: alan disinda gorunur", disarida, !disarida && disSecilir);
		s.runOnServer(this::temizleSahteler);
		temizle();
	}

	// --- E: Çevik Silah ------------------------------------------------------------------------------------------------------

	private void cevik() {
		hazirla("duman_ninja");
		int k = kukla(0, 6);
		yetenek(2);
		c.waitTicks(16);
		float ilk = kayip(k);
		boolean isaret = s.computeOnServer(sv -> IkiAsamali.acik(oyuncu(sv), 2));
		double z1 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		f5Ekran("e-isaret");
		yetenek(2);
		c.waitTicks(4);
		f5Ekran("e-atilis");
		c.waitTicks(20);
		float toplam = kayip(k);
		double z2 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		int bekleme = s.computeOnServer(sv -> durum(sv).sayaclar[2]);
		double e1 = 105 + 0.3 * SG, e2 = 245 + 0.7 * SG;
		kontrol("Akali E: shuriken 140,43 buyu", ilk, Math.abs(ilk - e1) < 1);
		kontrol("Akali E: isaret acik", isaret, isaret);
		kontrol("Akali E: geri takla (z azaldi)", z1, z1 < -3);
		kontrol("Akali E: ikinci atilma 327,67", toplam - ilk, Math.abs((toplam - ilk) - e2) < 1.5);
		kontrol("Akali E: hedefe atildi", z2, z2 > 3);
		kontrol("Akali E: bekleme basladi", bekleme, bekleme > 0);
		temizle();
	}

	// --- R: Kusursuz İnfaz ---------------------------------------------------------------------------------------------------

	private void infaz() {
		hazirla("duman_ninja");
		yetenek(3);
		c.waitTicks(2);
		int bos = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("Akali R: nisanda sampiyon yoksa bekleme yok", bos, bos == 0);

		int k = kukla(0, 6);
		yetenek(3);
		c.waitTicks(4);
		f5Ekran("r-atilis");
		c.waitTicks(20);
		float ilk = kayip(k);
		double z = s.computeOnServer(sv -> oyuncu(sv).getZ());
		int bekleme = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("Akali R1: 330 buyu", ilk, Math.abs(ilk - 330) < 1);
		kontrol("Akali R1: hedefin icinden gecti (750 birim)", z, z > 10);
		kontrol("Akali R1: bekleme ilk basista basladi", bekleme, bekleme > 0);

		// 2,5 sn dolmadan ikinci basış işlemez
		yetenek(3);
		c.waitTicks(2);
		boolean erken = kayip(k) == ilk;
		kontrol("Akali R2: 2,5 sn dolmadan olmaz", erken, erken);

		s.runCommand("execute as @p at @p run tp @p ~ ~ ~ 180 0");
		c.waitTicks(30);
		yetenek(3);
		c.waitTicks(3);
		f5Ekran("r-infaz");
		c.waitTicks(20);
		float toplam = kayip(k);
		double r2 = 210 * (1 + 2 * Math.min(1, 0.33 / 0.7));
		kontrol("Akali R2: eksik cana gore 408", DumanNinja.sonR2, Math.abs(DumanNinja.sonR2 - r2) < 2);
		kontrol("Akali R2: hedefe isledi", toplam - ilk, Math.abs((toplam - ilk) - DumanNinja.sonR2) < 1);
		temizle();
	}

	// --- Görünüm: skin önden ve HUD -----------------------------------------------------------------------------------------

	private void gorunum() {
		hazirla("duman_ninja");
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			mc.gui.hud.getChat().clearMessages(false);
		});
		c.waitTicks(4);
		c.takeScreenshot(ekranOnEki + "skin-on");
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		c.waitTicks(4);
		c.takeScreenshot(ekranOnEki + "hud");
	}

	// --- Kule gerçek görüşü (maç içi) -----------------------------------------------------------------------------------

	/** Görünmez Akali rakip kulenin menzilinde gizli sayılmaz (seçilir), menzil dışında gizlidir. Hepsi aynı tick'te (kule ateşlemeden). */
	private void kuleGercekGorus() {
		s.runCommand("gamemode survival @a");
		s.runCommand("time set noon");
		s.runCommand("gamerule advance_time false");
		Minyonlar.dalgalarKapali = true;
		s.runOnServer(sv -> {
			VadiNoktalari n = new VadiNoktalari();
			n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
			n.kirmizi = new VadiNoktalari.Us(100.5, -60, 0.5, 90);
			n.yapilar = new ArrayList<>(List.of(
					new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "dis", 55.5, 0.5),
					new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "ic", 66.5, 0.5),
					new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "inhibKule", 75.5, 0.5),
					new VadiNoktalari.YapiNoktasi("kirmizi", "orta", "inhibitor", 81.5, 0.5),
					new VadiNoktalari.YapiNoktasi("kirmizi", null, "nexusKule", 85.5, 6.5),
					new VadiNoktalari.YapiNoktasi("kirmizi", null, "nexusKule", 85.5, -5.5),
					new VadiNoktalari.YapiNoktasi("mavi", "orta", "dis", 30.5, 0.5)));
			VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("execute as @p run vadi katil mavi");
		s.computeOnServer(Mac::baslat);
		c.waitTicks(5);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "duman_ninja"));
		int t = bekle(300, sv -> Mac.asama() == Mac.Asama.OYUN);
		kontrol("Akali kule: mac basladi", t, t >= 0);
		int yapi = s.computeOnServer(sv -> Yapilar.hepsi().size());
		kontrol("Akali kule: yapilar kuruldu", yapi, yapi >= 7);
		s.runOnServer(sv -> {
			ServerPlayer f = sahte(sv, RAKIP, null, 58.5, 4.5);
			kadroya(f, Takimlar.KIRMIZI);
		});
		c.waitTicks(5);
		// Görünmezlik bayrağı ve sis bir sonraki tick'te güncellenir: önce yerleştir, bekle, sonra sor
		s.runOnServer(sv -> {
			ServerPlayer a = oyuncu(sv);
			Gorunmezlik.ver(a, 400);
			a.teleportTo(52.5, -60, 0.5); // kırmızı dış kulenin (55.5) 3 blok önü: gerçek görüşte
		});
		c.waitTicks(8);
		boolean[] yakin = s.computeOnServer(sv -> new boolean[] {Gorunmezlik.aktif(oyuncu(sv)),
				Gorunmezlik.gizliMi(bul(sv), oyuncu(sv)), Hedefleme.secilebilir(bul(sv), oyuncu(sv))});
		s.runOnServer(sv -> oyuncu(sv).teleportTo(15.5, -60, -12.5)); // kulelerden uzak
		c.waitTicks(8);
		boolean[] uzak = s.computeOnServer(sv -> new boolean[] {Gorunmezlik.aktif(oyuncu(sv)), Gorunmezlik.gizliMi(bul(sv), oyuncu(sv))});
		s.runOnServer(sv -> Gorunmezlik.kaldir(oyuncu(sv)));
		boolean[] r = {yakin[1], yakin[2], uzak[1]};
		kontrol("Akali kule: gorunmezlik iki konumda da surdu", yakin[0], yakin[0] && uzak[0]);
		kontrol("Akali kule: kule menzilinde gizli sayilmaz", r[0], !r[0]);
		kontrol("Akali kule: kule menzilinde rakip secebilir", r[1], r[1]);
		kontrol("Akali kule: menzil disinda gizli", r[2], r[2]);
		s.runOnServer(this::temizleSahteler);
		c.waitTicks(5);
		s.runCommand("execute as @p run vadi ayril");
		c.waitTicks(5);
	}

	// --- Sahte rakip (görünmezliği soran oyuncu) -------------------------------------------------------------------------

	private static ServerPlayer bul(MinecraftServer sv) {
		return sv.getPlayerList().getPlayerByName(RAKIP);
	}

	/** Oyuncu listesinde sahte rakip (TabSisTest'teki gibi); takım verilirse kadro dışı katılır. */
	private ServerPlayer sahte(MinecraftServer sv, String ad, String takim, double x, double z) {
		var l = sv.overworld();
		FakePlayer f = new FakePlayer(l, new GameProfile(UUID.nameUUIDFromBytes(("akali:" + ad).getBytes()), ad)) {
			@Override
			public net.minecraft.world.scores.PlayerTeam getTeam() {
				return level().getScoreboard().getPlayersTeam(getScoreboardName());
			}
		};
		f.snapTo(x, -60, z, 0, 0);
		var liste = sv.getPlayerList();
		liste.broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
		liste.getPlayers().add(f);
		liste.getPlayersByUUID().put(f.getUUID(), f);
		if (takim != null) Takimlar.katil(f, takim);
		l.addNewPlayer(f);
		AbilityManager.sampiyonSec(f, ChampionRegistry.get("kasif"));
		sahteler.add(ad);
		return f;
	}

	private void temizleSahteler(MinecraftServer sv) {
		var liste = sv.getPlayerList();
		for (String ad : sahteler) {
			ServerPlayer f = liste.getPlayerByName(ad);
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
