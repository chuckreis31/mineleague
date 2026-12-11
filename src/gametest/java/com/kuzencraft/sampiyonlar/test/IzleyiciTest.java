package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Baglam;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.Gorus;
import com.kuzencraft.sampiyonlar.client.MacHud;
import com.kuzencraft.sampiyonlar.client.MacSonuEkrani;
import com.kuzencraft.sampiyonlar.client.MinimapHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.TabEkrani;
import com.kuzencraft.sampiyonlar.client.TakimRengi;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Izleyiciler;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.mac.YenidenBaglanma;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.authlib.GameProfile;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Maç izleyicisi (L2, mac/Izleyiciler): maç sürerken kadroda olmayan oyuncu maça karışamaz, yalnız izler. Hazır haritada iki
 * botlu maç; gerçek oyuncu kadro dışı. Ölçülenler: {@code /vadi izle} (maç yokken ve kadrodakine ret), Vadi'de izleyici modu
 * (kendi seçimiyle çıkamaz), yetenek/normal vuruş tuşu işlemez, istemcide maç şeridi + Tab + minimap var, yetenek HUD'u ve mod
 * tuşları yok, renkler gerçek taraf (ekran görüntüleri); sahte kadro dışı şampiyon (seviye 18, eski takımı mavi) bota, kuleye,
 * minyona, orman canavarına yetenek/normal vuruş/vanilya vuruşu ile 0 hasar, 0 kitle kontrol, iyileştirme/kalkan/iksir yok,
 * hedef olamaz, onlar da ona vuramaz; TP/altın almaz; aynı işler kadrodaki bot için çalışır (kapı seçici); maç sürerken normal
 * dünyadaki kum havuzu kuklası ve maç yokken kukla eskisi gibi; maç sonu ekranı izleyiciye gelir; maç bitince eski yer + mod;
 * maç başlarken Vadi'de bulunan izleyici olur, {@code /vadi don} ile çıkar; izleyici başka boyuta "oyuncuya ışınlan"amaz;
 * sunucu maçta durursa girişte oyun modu geri gelir.
 */
public class IzleyiciTest extends TestTabani {
	private static final UUID SIZAN = UUID.fromString("00000000-0000-0000-0000-00000012e1e1");

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("vadi kur onay");
			for (int t = 0; t < 20 * 90 && s.computeOnServer(sv -> VadiHaritasi.kuruluyor()); t += 10) c.waitTicks(10);
			s.runOnServer(sv -> {
				VadiNoktalari.unut();
				Minyonlar.dalgalarKapali = true;
			});
			String adim = s.computeOnServer(sv -> oyuncu(sv).getScoreboardName());

			// --- Maç yokken: bugünkü davranış ---
			hazirla("kasif");
			int k = kukla(0, 3);
			saldir(k);
			bekle(30, sv -> kayip(sv, k) > 0);
			kontrol("mac yokken takimsiz oyuncu kuklaya vurur", kayip(k), kayip(k) > 0);
			String yok = s.computeOnServer(sv -> String.valueOf(Izleyiciler.izlet(oyuncu(sv))));
			kontrol("mac yokken /vadi izle reddedilir", yok, yok.contains("mac_yok"));
			temizle();

			// --- Maç: kadro iki bot, gerçek oyuncu kadro dışı ---
			s.runCommand("vadi bot ekle mavi kasif kolay"); // A13: bir şampiyon maçta bir kez (sahte = kırmızının tas_dev'i)
			s.runCommand("vadi bot ekle kirmizi tas_dev kolay");
			c.waitTicks(5);
			macBaslat();
			kontrol("mac baslarken takimsiz oyuncuya 'Maci izle' daveti gider", Izleyiciler.davetSayisi, Izleyiciler.davetSayisi >= 1);

			// Maç sürerken normal dünyada (kum havuzu) kuklaya vurmak serbest: kapı yalnız maçın birimleri için
			s.runCommand("tp " + adim + " 0.5 -60 0.5 0 0");
			c.waitTicks(3);
			int k2 = kukla(0, 3);
			saldir(k2);
			bekle(30, sv -> kayip(sv, k2) > 0);
			kontrol("mac surerken normal dunyadaki kuklaya vurulur (kum havuzu)", kayip(k2), kayip(k2) > 0);
			temizle();

			// --- /vadi izle ---
			s.runCommand("execute as " + adim + " run vadi izle");
			c.waitTicks(5);
			String izle = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				VadiBoyutu.Donus d = p.getAttached(VadiBoyutu.DONUS);
				return "vadi=" + (p.level() == VadiBoyutu.seviye(sv)) + " mod=" + p.gameMode() + " donus=" + (d == null ? null : d.mod())
						+ " ek=" + p.getAttached(Mac.ONCEKI_MOD) + " izleyici=" + Izleyiciler.izleyiciMi(p);
			});
			kontrol("/vadi izle: Vadi'de izleyici modu, donus yeri ve eski mod saklandi", izle,
					izle.equals("vadi=true mod=SPECTATOR donus=SURVIVAL ek=SURVIVAL izleyici=true"));
			String kadroda = s.computeOnServer(sv -> String.valueOf(Izleyiciler.izlet(bot(Takimlar.MAVI))));
			kontrol("/vadi izle kadrodakine reddedilir", kadroda, kadroda.contains("kadroda"));
			s.runCommand("gamemode survival " + adim);
			c.waitTicks(10);
			GameType zorla = s.computeOnServer(sv -> oyuncu(sv).gameMode());
			kontrol("izleyici Vadi'de izleyici modundan cikamaz", zorla, zorla == GameType.SPECTATOR);

			// Yetenek ve normal vuruş tuşu (sunucu kapısı): izleyici modunda olmasa da (hakem gibi yaratıcıda) işlemez. Mod aynı
			// sunucu çağrısında değişir: izleyici zorlaması (5 tick'te bir) araya girmeden ölçülür.
			s.runCommand("op " + adim); // tek oyunculu test dünyasında yetki vermeyebilir; aşağıda yetkiye göre ölçülür
			String hakem = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.setGameMode(GameType.CREATIVE);
				Bot hedef = bot(Takimlar.KIRMIZI);
				p.teleportTo(hedef.level(), hedef.getX(), hedef.getY(), hedef.getZ() - 2, Set.of(), 0, 0, true);
				hedef.setHealth(hedef.getMaxHealth());
				PlayerState ps = AbilityManager.durum(p);
				AbilityManager.sayaclariSifirla(p);
				int once = ps.sayaclar[0];
				AbilityManager.useAbility(p, new YetenekKullanPayload(0, 0, 1));
				ps.statlar.sonrakiSaldiri = 0;
				OtomatikSaldiri.dene(p, hedef);
				return "mod=" + p.gameMode() + " Q=" + (ps.sayaclar[0] == once) + " vurus=" + (hedef.getHealth() >= hedef.getMaxHealth());
			});
			kontrol("izleyici yaraticidayken de (hakem) yetenek ve normal vurus islemez", hakem, hakem.equals("mod=CREATIVE Q=true vurus=true"));
			c.waitTicks(10);
			String hakemModu = s.computeOnServer(sv -> oyuncu(sv).gameMode() + " hakem=" + Izleyiciler.hakem(oyuncu(sv)));
			kontrol("yetkisiz yaratici izleyici moduna doner; op ise (hakem) yaratici kalir", hakemModu,
					hakemModu.equals("SPECTATOR hakem=false") || hakemModu.equals("CREATIVE hakem=true"));
			s.runCommand("deop " + adim); // izleyici op değil: ortak sis (Sis.serbestGorur)
			s.runCommand("gamemode spectator " + adim);
			c.waitTicks(10);

			// --- İstemci: maç şeridi, Tab, minimap var; yetenek HUD'u ve mod tuşları yok ---
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				VadiNoktalari n = VadiNoktalari.get(sv);
				double x = (n.mavi.x + n.kirmizi.x) / 2, z = (n.mavi.z + n.kirmizi.z) / 2;
				p.teleportTo(VadiBoyutu.seviye(sv), x, VadiNoktalari.guvenliY(VadiBoyutu.seviye(sv), x, n.mavi.y, z) + 24, z, Set.of(), 0, 60, true);
			});
			int hud = bekleIstemci(200, () -> MacHud.durum.asama() == 2 && MacHud.durum.takim() == -1 && TabEkrani.tablo.satirlar().size() == 2
					&& !MinimapHud.durum().birimler().isEmpty());
			String istemci = c.computeOnClient(mc -> "izleyici=" + Gorus.izleyici() + " modEtkin=" + SampiyonlarClient.modEtkin()
					+ " renk=" + TakimRengi.benim() + "/" + TakimRengi.dost(true) + "/" + TakimRengi.dost(false));
			kontrol("istemci: mac seridi, Tab (2 satir), minimap geldi", hud, hud >= 0);
			kontrol("istemci: izleyici, mod tuslari kapali, mavi=mavi kirmizi=kirmizi", istemci,
					istemci.equals("izleyici=true modEtkin=false renk=-1/true/false"));
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("izleyici-hud");
			c.getInput().holdKey(o -> o.keyPlayerList);
			c.waitTicks(3);
			c.takeScreenshot("izleyici-tab");
			c.getInput().releaseKey(o -> o.keyPlayerList);

			// Vanilya izleyici menüsü: başka boyuttaki varlığa ışınlanamaz, Vadi'dekine ışınlanır
			UUID uzak = s.computeOnServer(sv -> Kukla.koy(sv.overworld(), new Vec3(0.5, -60, 8.5), 180, Takimlar.KIRMIZI, false).getUUID());
			c.runOnClient(mc -> mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundTeleportToEntityPacket(uzak)));
			c.waitTicks(5);
			boolean kaldi = s.computeOnServer(sv -> oyuncu(sv).level() == VadiBoyutu.seviye(sv));
			UUID botUuid = s.computeOnServer(sv -> bot(Takimlar.MAVI).getUUID());
			c.runOnClient(mc -> mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundTeleportToEntityPacket(botUuid)));
			c.waitTicks(5);
			double botaUzak = s.computeOnServer(sv -> oyuncu(sv).position().distanceTo(bot(Takimlar.MAVI).position()));
			kontrol("izleyici baska boyuttaki varliga isinlanamaz, Vadi'dekine isinlanir", botaUzak, kaldi && botaUzak < 3);
			temizle();

			// --- Karışma kapısı: sahte kadro dışı şampiyon (seviye 18, eski takımı mavi), Vadi'de hayatta kalma ---
			s.runOnServer(sv -> Mac.oyunSuresiAyarla(68 * 20)); // orman kampları doğsun
			bekle(200, sv -> canavar() != null);
			String kapi = s.computeOnServer(IzleyiciTest::kapilar);
			kontrol("kadro disi sampiyon: hasar/KK/destek/hedef/odul yok (kadrodaki bot icin var)", kapi, kapi.equals(
					"botaHasar=0 kuleye=0 minyona=0 canavara=0 vanilya=0/0 kk=false/false/0.00/false iyilesme=0 kalkan=0 iksir=false hedef=false/false/false/false"
							+ " dost=false geri=0/0/0 kkGeri=false tp=0 altin=null | bot: hasar=true kk=true"));
			String uctan = s.computeOnServer(sv -> yetenekleriDene(sv, sahte(sv), bot(Takimlar.MAVI)));
			c.waitTicks(30);
			float sizanHasari = s.computeOnServer(sv -> bot(Takimlar.MAVI).getMaxHealth() - bot(Takimlar.MAVI).getHealth());
			kontrol("kadro disi sampiyonun dort yetenegi (dogrudan, kapisiz giris) bota 0 hasar, 0 KK", uctan + " hasar=" + sizanHasari,
					sizanHasari <= 0.01F && uctan.equals("kk=false"));
			// Maçta ölüm = izleyici (isAlive doğru kalır): botlar koridorda ölmüş olabilir; karşılaştırma ikisi de sahadayken
			int dirilme = bekle(20 * 40, sv -> !bot(Takimlar.MAVI).isSpectator() && !bot(Takimlar.KIRMIZI).isSpectator());
			if (dirilme > 0) satir("karsilastirma oncesi botlarin dirilmesi " + dirilme + " tick beklendi");
			s.runOnServer(sv -> yetenekleriDene(sv, bot(Takimlar.KIRMIZI), bot(Takimlar.MAVI)));
			c.waitTicks(30);
			// Kalkan dahil (F36): mavi bot Taş Dev; 8 sn hasar almadıysa Granit Kalkanı (canın %10'u) hasarı yutar, can
			// eksilmez. Kalkanın o an olup olmadığı botun önceki saniyelerine bağlıydı: paralel testte 0 diye kararsız düşüyordu
			float botHasari = s.computeOnServer(sv -> sonOnce - (bot(Takimlar.MAVI).getHealth() + bot(Takimlar.MAVI).getAbsorptionAmount()));
			kontrol("karsilastirma: ayni yetenekler kadrodaki kirmizi bottan mavi bota hasar verir (kalkan dahil; once kalkan "
					+ String.format(java.util.Locale.ROOT, "%.1f", sonKalkan) + ", " + sonTani + ")", botHasari, botHasari > 0);

			// --- Maç sonu: istatistik ekranı izleyiciye de; sonra eski yer + mod ---
			s.runCommand("execute in minecraft:overworld run tp " + adim + " 0.5 -60 0.5"); // DONUS testin başındaki yer
			s.runCommand("gamemode survival " + adim);
			c.waitTicks(10);
			s.runCommand("execute as " + adim + " run vadi izle");
			c.waitTicks(5);
			s.runOnServer(sv -> Mac.bitir(sv, Takimlar.MAVI));
			int sonEkran = bekleIstemci(60, MacSonuEkrani::acik);
			kontrol("mac sonu ekrani izleyiciye de acilir", sonEkran, sonEkran >= 0);
			c.waitTicks(10);
			c.takeScreenshot("izleyici-mac-sonu");
			c.runOnClient(mc -> mc.gui.setScreen(null));
			int bitti = bekle(600, sv -> Mac.asama() == Mac.Asama.BEKLEME);
			c.waitTicks(10);
			String sonra = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return "bitti=" + (bitti >= 0) + " dunya=" + (p.level() == sv.overworld()) + " yer=" + (p.position().distanceTo(new Vec3(0.5, -60, 0.5)) < 2)
						+ " mod=" + p.gameMode() + " ek=" + p.getAttached(Mac.ONCEKI_MOD) + " donus=" + p.hasAttached(VadiBoyutu.DONUS);
			});
			kontrol("mac bitince izleyici eski yerine ve oyun moduna doner", sonra, sonra.equals("bitti=true dunya=true yer=true mod=SURVIVAL ek=null donus=false"));

			// --- Maç başlarken Vadi'de bulunan izleyici olur; /vadi don ile çıkar ---
			s.runCommand("execute as " + adim + " run vadi git"); // maç dışı: dönüş yeri kaydedilir, hayatta kalma
			c.waitTicks(5);
			macBaslat();
			c.waitTicks(10);
			String vadide = s.computeOnServer(sv -> oyuncu(sv).gameMode() + " ek=" + oyuncu(sv).getAttached(Mac.ONCEKI_MOD));
			kontrol("mac baslarken Vadi'deki kadro disi oyuncu izleyici olur", vadide, vadide.equals("SPECTATOR ek=SURVIVAL"));
			s.runCommand("execute as " + adim + " run vadi don");
			c.waitTicks(10);
			String dondu = s.computeOnServer(sv -> (oyuncu(sv).level() == sv.overworld()) + " " + oyuncu(sv).gameMode() + " ek=" + oyuncu(sv).getAttached(Mac.ONCEKI_MOD));
			kontrol("/vadi don: normal dunyaya, eski moduyla (izleyici kaydi silinir)", dondu, dondu.equals("true SURVIVAL ek=null"));

			// --- Lobi izleyicisi: oyun başlayınca komut yazmadan izlemeye alınır (Lobi "Başlat" → Izleyiciler.oyunBaslayincaIzlet) ---
			s.runOnServer(Mac::iptal);
			c.waitTicks(10);
			int davetOnce = s.computeOnServer(sv -> {
				Izleyiciler.oyunBaslayincaIzlet(java.util.List.of(oyuncu(sv).getUUID()));
				return Izleyiciler.davetSayisi;
			});
			macBaslat();
			c.waitTicks(10);
			String lobiden = s.computeOnServer(sv -> (oyuncu(sv).level() == VadiBoyutu.seviye(sv)) + " " + oyuncu(sv).gameMode()
					+ " ek=" + oyuncu(sv).getAttached(Mac.ONCEKI_MOD) + " davet=" + (Izleyiciler.davetSayisi - davetOnce));
			kontrol("lobi izleyicisi oyun baslayinca davetsiz izlemeye alinir", lobiden, lobiden.equals("true SPECTATOR ek=SURVIVAL davet=0"));
			s.runCommand("execute as " + adim + " run vadi don");
			c.waitTicks(10);
			String lobiDon = s.computeOnServer(sv -> (oyuncu(sv).level() == sv.overworld()) + " " + oyuncu(sv).gameMode());
			kontrol("lobi izleyicisi /vadi don ile eski yerine ve moduna doner", lobiDon, lobiDon.equals("true SURVIVAL"));

			// --- Sunucu maç sürerken durur: girişte oyun modu ve yeri geri gelir ---
			s.runCommand("execute as " + adim + " run vadi izle");
			c.waitTicks(5);
			String durus = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				String ara = p.gameMode() + "/" + p.getAttached(Mac.ONCEKI_MOD);
				MacDurumu.sunucuDur(sv); // bellekteki maç ve izleyici listesi gider; ekler oyuncu verisinde
				YenidenBaglanma.geldi(p); // yeniden açılan sunucuya giriş (VadiBoyutu girişi de dönüş yerine yollar)
				if (p.hasAttached(VadiBoyutu.DONUS) && !Mac.mactaMi(p)) VadiBoyutu.don(p);
				return ara + " -> " + p.gameMode() + " ek=" + p.getAttached(Mac.ONCEKI_MOD) + " dunya=" + (p.level() == sv.overworld());
			});
			kontrol("sunucu macta durunca izleyicinin oyun modu ve yeri giriste geri gelir", durus, durus.equals("SPECTATOR/SURVIVAL -> SURVIVAL ek=null dunya=true"));
			s.runOnServer(Mac::iptal);
			s.runCommand("vadi bot temizle");
			c.waitTicks(5);
		}
		bitir("İzleyici");
	}

	/** İki bot hazırken maçı başlatır ve seçimi hızla bitirir. */
	private void macBaslat() {
		// Botlar maç bitince oyundan çıkar (Mac.sifirla): sonraki maçın iki botu yeniden eklenir
		if (s.computeOnServer(sv -> Botlar.hepsi().isEmpty())) {
			s.runCommand("vadi bot ekle mavi kasif kolay"); // A13: bir şampiyon maçta bir kez (sahte = kırmızının tas_dev'i)
			s.runCommand("vadi bot ekle kirmizi tas_dev kolay");
			c.waitTicks(5);
		}
		String hata = s.computeOnServer(Mac::baslat);
		for (int t = 0; t < 400 && Mac.asama() != Mac.Asama.OYUN; t += 5) {
			s.runOnServer(sv -> Mac.secimSayaci(2));
			c.waitTicks(5);
		}
		c.runOnClient(mc -> mc.gui.setScreen(null));
		kontrol("mac basladi (kadro iki bot)", hata + "/" + Mac.asama(), hata == null && Mac.asama() == Mac.Asama.OYUN);
	}

	/** Sahte kadro dışı şampiyon: kırmızı botun şampiyonu (kum havuzu, seviye 18), eski takımı mavi, Vadi'de mavi botun yanında, hayatta kalma. */
	private static FakePlayer sahte(MinecraftServer sv) {
		ServerLevel vadi = VadiBoyutu.seviye(sv);
		FakePlayer f = FakePlayer.get(vadi, new GameProfile(SIZAN, "Sizan"));
		// Kırmızı botla aynı şampiyon: yetenek karşılaştırması aynı kitle yapılır
		String id = bot(Takimlar.KIRMIZI).getAttached(com.kuzencraft.sampiyonlar.Sampiyonlar.SECILI_SAMPIYON);
		if (AbilityManager.durum(f) == null) AbilityManager.sampiyonSec(f, ChampionRegistry.get(id == null ? "tas_dev" : id));
		Takimlar.katil(f, Takimlar.MAVI);
		Statlar st = AbilityManager.durum(f).statlar;
		StatMotoru.uygula(f, st);
		f.setGameMode(GameType.SURVIVAL);
		f.setHealth(f.getMaxHealth());
		Bot b = bot(Takimlar.MAVI);
		yerlestir(f, b.getX(), b.getY(), b.getZ() - 2.5);
		return f;
	}

	private static String kapilar(MinecraftServer sv) {
		ServerLevel vadi = VadiBoyutu.seviye(sv);
		FakePlayer f = sahte(sv);
		Bot mavi = bot(Takimlar.MAVI), kirmizi = bot(Takimlar.KIRMIZI);
		Kule kule = kule();
		Minyon m = Minyonlar.dogur(sv, Takimlar.KIRMIZI, "orta", Minyon.Tur.YAKIN, Mac.oyunSuresi());
		OrmanCanavari can = canavar();
		for (LivingEntity e : new LivingEntity[] {mavi, kirmizi}) {
			e.setHealth(e.getMaxHealth());
			KitleKontrol.arindir(e);
		}
		StringBuilder r = new StringBuilder();
		r.append("botaHasar=").append(Math.round(kayip(kirmizi, () -> Hasar.ver(f, kirmizi, 300, Hasar.Tur.FIZIKSEL, true))));
		r.append(" kuleye=").append(Math.round(kayip(kule, () -> Hasar.ver(f, kule, 300, Hasar.Tur.FIZIKSEL, true))));
		r.append(" minyona=").append(Math.round(kayip(m, () -> Hasar.ver(f, m, 300, Hasar.Tur.BUYU, false))));
		r.append(" canavara=").append(Math.round(kayip(can, () -> Hasar.ver(f, can, 300, Hasar.Tur.GERCEK, false))));
		r.append(" vanilya=").append(Math.round(kayip(kirmizi, () -> kirmizi.hurtServer(vadi, f.damageSources().playerAttack(f), 5))))
				.append('/').append(Math.round(kayip(m, () -> m.hurtServer(vadi, f.damageSources().playerAttack(f), 5))));
		Baglam.icinde(f, () -> {
			KitleKontrol.sersemlet(kirmizi, 60);
			KitleKontrol.kokle(kirmizi, 60);
			KitleKontrol.yavaslat(kirmizi, 60, 0.5);
		});
		boolean itmeBagisik = KitleKontrol.bagisikMi(kirmizi);
		boolean[] icerde = {false};
		Baglam.icinde(f, () -> icerde[0] = KitleKontrol.bagisikMi(kirmizi));
		r.append(" kk=").append(KitleKontrol.sersemMi(kirmizi)).append('/').append(KitleKontrol.kokluMu(kirmizi)).append('/')
				.append(String.format(java.util.Locale.ROOT, "%.2f", KitleKontrol.yavaslamaOrani(kirmizi))).append('/').append(itmeBagisik || !icerde[0]);
		mavi.setHealth(mavi.getMaxHealth() - 200);
		float once = mavi.getHealth();
		Baglam.icinde(f, () -> {
			Destek.iyilestir(mavi, 150);
			Destek.kalkan(mavi, 150, 60);
		});
		r.append(" iyilesme=").append(Math.round(mavi.getHealth() - once)).append(" kalkan=").append(Math.round(Destek.kalkanToplami(mavi)));
		r.append(" iksir=").append(mavi.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100), f));
		r.append(" hedef=").append(KitleKontrol.dusmanMi(f, kirmizi)).append('/').append(OtomatikSaldiri.hedefOlabilir(f, kirmizi)).append('/')
				.append(OtomatikSaldiri.hedefOlabilir(f, kule)).append('/').append(OtomatikSaldiri.hedefOlabilir(f, m));
		r.append(" dost=").append(KitleKontrol.dostMu(f, mavi));
		// Ters yön: maçın birimleri kadro dışı oyuncuya vuramaz
		r.append(" geri=").append(Math.round(kayip(f, () -> Hasar.birimden(kule, f, 300, false)))).append('/')
				.append(Math.round(kayip(f, () -> Hasar.birimden(m, f, 100, Hasar.Tur.FIZIKSEL)))).append('/')
				.append(Math.round(kayip(f, () -> Hasar.ver(kirmizi, f, 300, Hasar.Tur.GERCEK, false))));
		Baglam.icinde(kirmizi, () -> KitleKontrol.sersemlet(f, 60));
		r.append(" kkGeri=").append(KitleKontrol.sersemMi(f));
		// Ödül
		Statlar st = AbilityManager.durum(f).statlar;
		int tp = st.tp, sv0 = st.seviye;
		StatMotoru.tpVer(f, st, 500);
		Dukkan.altinVer(f, 100);
		r.append(" tp=").append(st.tp - tp + (st.seviye - sv0)).append(" altin=").append(Mac.istatistik(f));
		// Karşılaştırma: kadrodaki bot aynı işleri yapabilir
		KitleKontrol.arindir(kirmizi);
		kirmizi.setHealth(kirmizi.getMaxHealth());
		float botHasar = kayip(kirmizi, () -> Hasar.ver(mavi, kirmizi, 100, Hasar.Tur.GERCEK, false));
		Baglam.icinde(mavi, () -> KitleKontrol.sersemlet(kirmizi, 20));
		r.append(" | bot: hasar=").append(botHasar > 0).append(" kk=").append(KitleKontrol.sersemMi(kirmizi));
		KitleKontrol.arindir(kirmizi);
		KitleKontrol.arindir(f);
		m.discard();
		return r.toString();
	}

	/**
	 * {@code kaynak}'ın dört yeteneğini {@code hedef}'e bakarak doğrudan şampiyon koduyla kullandırır (AbilityManager girişindeki
	 * izleyici kapısı atlanır: alttaki ortak geçitleri ölçer). @return 2 tick sonra değil, hemen hedefte KK var mı
	 */
	/** Son {@link #yetenekleriDene}'de yeteneklerden hemen önce hedefin canı + kalkanı ve kalkanı. */
	private static volatile float sonOnce, sonKalkan;
	private static volatile String sonTani = "";

	private static String yetenekleriDene(MinecraftServer sv, ServerPlayer kaynak, ServerPlayer hedef) {
		ServerLevel vadi = VadiBoyutu.seviye(sv);
		VadiNoktalari n = VadiNoktalari.get(sv);
		Bot kirmizi = bot(Takimlar.KIRMIZI);
		// Hedef mavi yarıda, kulelerden ve kırmızı bottan uzak (kendi kendine dövüşmesinler)
		double x = n.mavi.x + (n.kirmizi.x - n.mavi.x) * 0.3, z = n.mavi.z + (n.kirmizi.z - n.mavi.z) * 0.3;
		double y = VadiNoktalari.guvenliY(vadi, x, n.mavi.y, z);
		if (kaynak != kirmizi) kirmizi.teleportTo(vadi, n.kirmizi.x, VadiNoktalari.guvenliY(vadi, n.kirmizi.x, n.kirmizi.y, n.kirmizi.z), n.kirmizi.z, Set.of(), 0, 0, true);
		hedef.teleportTo(vadi, x, y, z, Set.of(), 180, 0, true);
		hedef.setHealth(hedef.getMaxHealth());
		KitleKontrol.arindir(hedef);
		if (kaynak instanceof FakePlayer) yerlestir(kaynak, x, y, z - 2.5);
		else kaynak.teleportTo(vadi, x, y, z - 2.5, Set.of(), 0, 0, true);
		PlayerState ps = AbilityManager.durum(kaynak);
		AbilityManager.sayaclariSifirla(kaynak);
		ps.statlar.mana = ps.statlar.maxMana();
		sonKalkan = hedef.getAbsorptionAmount();
		sonOnce = hedef.getHealth() + sonKalkan;
		Vec3 yon = hedef.position().subtract(kaynak.position()).normalize();
		StringBuilder sonuc = new StringBuilder();
		for (int slot = 0; slot < 4; slot++) {
			int sl = slot;
			boolean[] oldu = new boolean[1];
			Baglam.calistir(kaynak, "IzleyiciTest", () -> oldu[0] = ps.sampiyon.kullan(kaynak, ps, sl, yon));
			sonuc.append(oldu[0] ? '+' : '-');
		}
		sonTani = "yetenekler " + sonuc + " mesafe " + String.format(java.util.Locale.ROOT, "%.1f", kaynak.distanceTo(hedef))
				+ " hedefCanli=" + hedef.isAlive() + "/" + !hedef.isSpectator() + " kaynakCanli=" + kaynak.isAlive() + "/" + !kaynak.isSpectator();
		return "kk=" + (KitleKontrol.sersemMi(hedef) || KitleKontrol.kokluMu(hedef) || KitleKontrol.havadaMi(hedef) || KitleKontrol.yavaslamaOrani(hedef) > 0);
	}

	/** Dünyaya eklenmemiş sahte oyuncuyu koyar, +z'ye (yaw 0) baktırır. */
	private static void yerlestir(ServerPlayer f, double x, double y, double z) {
		f.setPos(x, y, z);
		f.setYRot(0);
		f.setYHeadRot(0);
		f.setXRot(0);
	}

	/** Bir işin hedefe verdirdiği can kaybı (kalkan dahil). */
	private static float kayip(LivingEntity e, Runnable is) {
		float once = e.getHealth() + e.getAbsorptionAmount();
		is.run();
		return Math.max(0, once - (e.getHealth() + e.getAbsorptionAmount()));
	}

	private static OrmanCanavari canavar() {
		for (Orman.Kamp k : Orman.kamplar()) for (OrmanCanavari m : k.uyeler()) if (m.isAlive()) return m;
		return null;
	}

	private static Bot bot(String takim) {
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) return b;
		throw new IllegalStateException(takim + " botu yok");
	}

	private static Kule kule() {
		for (VadiYapisi y : Yapilar.hepsi()) if (y instanceof Kule k && y.isAlive()) return k;
		throw new IllegalStateException("kule yok");
	}

	/** İstemci koşulu doğru olana dek bekler. @return beklenen tick ya da -1 */
	private int bekleIstemci(int sinir, java.util.function.BooleanSupplier kosul) {
		for (int t = 0; t <= sinir; t++) {
			if (c.computeOnClient(mc -> kosul.getAsBoolean())) return t;
			c.waitTick();
		}
		return -1;
	}
}
