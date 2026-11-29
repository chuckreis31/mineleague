package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * 2. parti şampiyonlarının (Zincir Bekçisi, Tilki Büyücü, Yıldız Şifacısı, Taş Dev) yeteneklerini oyunda ölçer
 * ve "parti2-*" ekran görüntüleri alır. Oyuncu (0, -60, 0)'da güneye (+Z) bakar; hedefler +Z yönüne konur.
 * Yaratıkları çekme/itme testlerinde domuz kullanılır (NoAI yaratıklar hız almaz).
 */
public class Parti2Test extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set midnight");
			s.runCommand("gamerule advance_time false");
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");

			zincirBekcisi();
			tilkiBuyucu();
			yildizSifacisi();
			tasDev();
		}
		if (!hatalar.isEmpty()) throw new AssertionError("2. parti testleri başarısız: " + hatalar);
	}

	// --- Zincir Bekçisi ----------------------------------------------------------------------------

	private void zincirBekcisi() {
		hazirla("zincir_bekcisi", 0);
		// Q: kanca domuzu yakalar, sersemletir, çeker (domuz 40 canlı: LoL hasarı tek vuruşta öldürmesin)
		int d = domuz(0, 8);
		c.waitTicks(2);
		yetenek(0);
		c.waitTicks(3);
		ekran("parti2-zb-kanca");
		c.waitTicks(4);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi((LivingEntity) var(sv, d)));
		float canD = can(d);
		ekran("parti2-zb-zincir");
		c.waitTicks(6);
		double zD = z(d);
		kontrol("ZB Q: kanca 300/30=10 (domuz 40 -> 30)", canD, Math.abs(canD - 30) < 0.6);
		kontrol("ZB Q: sersemletti", sersem ? 1 : 0, sersem);
		kontrol("ZB Q: cekti (z < 6.5)", zD, zD < 6.5);
		// Tekrar bas: hedefe atıl
		yetenek(0);
		c.waitTicks(12);
		double zP = s.computeOnServer(sv -> oyuncu(sv).getZ());
		kontrol("ZB Q2: hedefe atildi (oyuncu z > 2)", zP, zP > 2);
		temizle();

		// Pasif: kancayla öldürülen zombinin ruhu
		hazirla("zincir_bekcisi", 0);
		int z0 = zombi(0, 6);
		s.runOnServer(sv -> ((LivingEntity) var(sv, z0)).setHealth(2));
		yetenek(0);
		c.waitTicks(10);
		int ruh = s.computeOnServer(sv -> {
			PlayerState ps = AbilityManager.durum(oyuncu(sv));
			return ps.sampiyon.hudYuk(oyuncu(sv), ps);
		});
		kontrol("ZB pasif: oldurulen dusmandan ruh", ruh, ruh >= 1);
		temizle();

		// W: fener — kendine kalkan; feneri yanında eğilen dost çekilir
		hazirla("zincir_bekcisi", 12);
		s.runCommand("team add testdost");
		s.runCommand("team join testdost @p");
		yetenek(1);
		c.waitTicks(2);
		float kalkan = s.computeOnServer(sv -> oyuncu(sv).getAbsorptionAmount());
		kontrol("ZB W: kendine kalkan (130 + ruh)", kalkan, kalkan >= 129.9);
		int dost = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			// Fenerin konduğu yer: oyuncunun nişan aldığı zemin noktası
			var m = com.kuzencraft.sampiyonlar.champion.Hedefleme.yereNisan(p, 12);
			Pig pg = EntityTypes.PIG.create(p.level(), EntitySpawnReason.COMMAND);
			pg.snapTo(m.x, m.y, m.z, 0, 0);
			pg.setPersistenceRequired();
			p.level().addFreshEntity(pg);
			return pg.getId();
		});
		s.runCommand("team join testdost @e[type=minecraft:pig]");
		c.waitTicks(4);
		ekran("parti2-zb-fener");
		double once = s.computeOnServer(sv -> var(sv, dost).distanceTo(oyuncu(sv)));
		s.runOnServer(sv -> var(sv, dost).setShiftKeyDown(true));
		c.waitTicks(12);
		double sonra = s.computeOnServer(sv -> var(sv, dost).distanceTo(oyuncu(sv)));
		kontrol("ZB W: egilen dost fenerle cekildi (mesafe azaldi)", once - sonra, sonra < once - 1.5);
		s.runCommand("team remove testdost");
		temizle();

		// E: savuruş — öndeki domuz hasar alır ve arkaya savrulur
		hazirla("zincir_bekcisi", 0);
		int d2 = domuz(0, 3);
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(2);
		ekran("parti2-zb-savurus");
		c.waitTicks(10);
		kontrol("ZB E: savurus 245/30 (40 -> ~31.8)", can(d2), Math.abs(can(d2) - 31.83) < 0.6);
		kontrol("ZB E: arkaya savurdu (z < 1.5)", z(d2), z(d2) < 1.5);
		temizle();

		// R: kafes — duvardan geçen ilk düşman 9, sonraki 4 hasar; kırık duvar bir daha vurmaz
		hazirla("zincir_bekcisi", 0);
		int a = zombi(0, 2);
		int b = zombi(-2, 0);
		yetenek(3);
		c.waitTicks(4);
		s.runCommand("tp @p 0 -60 0 0 35");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(3);
		ekran("parti2-zb-kafes");
		s.runOnServer(sv -> var(sv, a).teleportTo(0.5, -60, 7.5));
		c.waitTicks(3);
		s.runOnServer(sv -> var(sv, b).teleportTo(-7, -60, 0.5));
		c.waitTicks(3);
		float canA = can(a), canB = can(b);
		// Her duvar 500 / 30 ≈ 16,7
		kontrol("ZB R: ilk gecen (20 -> ~3.3)", canA, canA <= 3.8);
		kontrol("ZB R: ikinci duvar (20 -> ~3.3)", canB, canB <= 3.8);
		int c2 = zombi(0, 2);
		c.waitTicks(2);
		s.runOnServer(sv -> var(sv, c2).teleportTo(0.5, -60, 7.5));
		c.waitTicks(3);
		kontrol("ZB R: kirik duvar vurmaz (20 kalir)", can(c2), can(c2) >= 19.9);
		ekran("parti2-zb-kafes-kirik");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		temizle();
	}

	// --- Tilki Büyücü -------------------------------------------------------------------------------

	private void tilkiBuyucu() {
		hazirla("tilki_buyucu", 0);
		int z1 = zombi(0, 6);
		yetenek(0);
		c.waitTicks(4);
		ekran("parti2-tb-kure");
		c.waitTicks(36);
		// 135 büyü + 135 gerçek = 270 / 30 = 9
		kontrol("TB Q: gidis + donus (20 -> 11)", can(z1), Math.abs(can(z1) - 11) < 0.6);
		temizle();

		hazirla("tilki_buyucu", 0);
		int z2 = zombi(3, 3);
		yetenek(1);
		c.waitTicks(3);
		ekran("parti2-tb-ates");
		c.waitTicks(17);
		boolean hizli = s.computeOnServer(sv -> hareket(sv) > 330.5);
		// 120 + 48 + 48 = 216 / 30 = 7,2
		kontrol("TB W: 3 ates (20 -> 12.8)", can(z2), Math.abs(can(z2) - 12.8) < 0.6);
		kontrol("TB W: hizlandi", hizli ? 1 : 0, hizli);
		temizle();

		hazirla("tilki_buyucu", 0);
		int z3 = zombi(0, 6);
		yetenek(2);
		c.waitTicks(8);
		boolean buyulu = s.computeOnServer(sv -> KitleKontrol.buyuluMu((LivingEntity) var(sv, z3)));
		ekran("parti2-tb-buyu");
		kontrol("TB E: buyuleme 240/30=8 (20 -> 12)", can(z3), Math.abs(can(z3) - 12) < 0.6);
		kontrol("TB E: buyulendi", buyulu ? 1 : 0, buyulu);
		temizle();

		// R: üç atılma, dördüncüsü yok; her atılma yakındaki düşmana ruh oku
		hazirla("tilki_buyucu", 0);
		int z4 = zombi(4, 10);
		double z0P = s.computeOnServer(sv -> oyuncu(sv).getZ());
		yetenek(3);
		c.waitTicks(4);
		ekran("parti2-tb-hucum");
		c.waitTicks(18); // atılmalar arası 1 sn kilit
		double z1P = s.computeOnServer(sv -> oyuncu(sv).getZ());
		yetenek(3);
		c.waitTicks(22); // LoL: atılmalar arası 1 sn
		double z2P = s.computeOnServer(sv -> oyuncu(sv).getZ());
		yetenek(3);
		c.waitTicks(22);
		double z3P = s.computeOnServer(sv -> oyuncu(sv).getZ());
		yetenek(3);
		c.waitTicks(22);
		double z4P = s.computeOnServer(sv -> oyuncu(sv).getZ());
		kontrol("TB R: 1. atilma (z > 4)", z1P, z1P > 4);
		kontrol("TB R: 2. atilma (+4)", z2P - z1P, z2P - z1P > 4);
		kontrol("TB R: 3. atilma (+4)", z3P - z2P, z3P - z2P > 4);
		kontrol("TB R: 4. atilma yok", z4P - z3P, z4P - z3P < 1);
		// Kullanıcı hatası: 3. atılmadan sonra başladığı yere geri çekiliyordu. Son konum başlangıçtan uzak,
		// son varışta ve sonra da orada kalıyor (gecikmeli sunucudaki asıl ölçüm: SunucuTest.tilkiHucumu)
		double menzilB = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(500);
		c.waitTicks(20);
		double z5P = s.computeOnServer(sv -> oyuncu(sv).getZ());
		kontrol("TB R: 3 atilma sonrasi baslangictan uzak (> 2.5 x menzil)", z3P - z0P, z3P - z0P > 2.5 * menzilB);
		// Son varış: 3. atılma 2.'si kadar yol alır (ikisi de menzil + aynı küçük kayma)
		kontrol("TB R: 3. atilma son varista (2. atilma kadar yol)", Math.abs((z3P - z2P) - (z2P - z1P)), Math.abs((z3P - z2P) - (z2P - z1P)) < 1);
		kontrol("TB R: 40 tick sonra hala son varista", Math.abs(z5P - z3P), Math.abs(z5P - z3P) < 1);
		kontrol("TB R: ruh oklari isabet (175/30 her biri)", can(z4), can(z4) <= 14.5);
		temizle();
	}

	// --- Yıldız Şifacısı -------------------------------------------------------------------------------

	private void yildizSifacisi() {
		hazirla("yildiz_sifacisi", 40);
		s.runOnServer(sv -> oyuncu(sv).setHealth(300));
		int z1 = nisanaZombi();
		// LoL: yenilenme yalnız şampiyona isabette; zombinin yanına rakip kukla (şampiyon sayılır)
		s.runOnServer(sv -> {
			var m = com.kuzencraft.sampiyonlar.champion.Hedefleme.yereNisan(oyuncu(sv), 16);
			com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), m.add(0.6, 0, 0), 180, com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI, false);
		});
		c.waitTicks(2);
		yetenek(0);
		c.waitTicks(6);
		ekran("parti2-ys-yildiz");
		c.waitTicks(10);
		c.waitTicks(40);
		boolean yenilenme = s.computeOnServer(sv -> oyuncu(sv).getHealth() > 300 + 100);
		kontrol("YS Q: yildiz 225/30=7.5 (20 -> 12.5)", can(z1), Math.abs(can(z1) - 12.5) < 0.6);
		kontrol("YS Q: isabette yenilenme", yenilenme ? 1 : 0, yenilenme);
		s.runOnServer(com.kuzencraft.sampiyonlar.champion.Kukla::temizle);
		temizle();

		// E: eşitleme — susturma, sonra kök
		hazirla("yildiz_sifacisi", 40);
		int z2 = nisanaZombi();
		yetenek(2);
		c.waitTicks(4);
		boolean sustu = s.computeOnServer(sv -> KitleKontrol.susturulduMu((LivingEntity) var(sv, z2)));
		ekran("parti2-ys-esitleme");
		c.waitTicks(30);
		double hiz = s.computeOnServer(sv -> ((LivingEntity) var(sv, z2)).getAttributeValue(Attributes.MOVEMENT_SPEED));
		kontrol("YS E: susturdu", sustu ? 1 : 0, sustu);
		kontrol("YS E: sonunda kokledi (hiz 0)", hiz, hiz < 0.001);
		// Başta ve sonda 170 / 30 ≈ 5,7 (toplam ~11,3)
		kontrol("YS E: hasar iki kez (20 -> ~8.7)", can(z2), Math.abs(can(z2) - 8.67) < 0.7);
		temizle();

		// W: astral bağış — dost domuzu 3 kalp iyileştirir, 1 kalbe mal olur; pasif hızlanma
		hazirla("yildiz_sifacisi", 15);
		s.runCommand("team add testdost");
		s.runCommand("team join testdost @p");
		int d = domuz(0, 4);
		s.runCommand("team join testdost @e[type=minecraft:pig]");
		s.runOnServer(sv -> {
			((LivingEntity) var(sv, d)).setHealth(3);
			((Pig) var(sv, d)).setNoAi(true);
		});
		c.waitTicks(12);
		boolean pasifHiz = s.computeOnServer(sv -> hareket(sv) > 325.5);
		float oyuncuOnce = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		yetenek(1);
		c.waitTicks(3);
		ekran("parti2-ys-bagis");
		float oyuncuSonra = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		kontrol("YS pasif: cani az dost yakinda -> hiz", pasifHiz ? 1 : 0, pasifHiz);
		// 170 LoL → domuza /30 ≈ 5,7
		kontrol("YS W: dost iyilesti (3 -> ~8.7)", can(d), Math.abs(can(d) - 8.67) < 0.5);
		kontrol("YS W: bedel en yuksek canin %10'u (~210)", oyuncuOnce - oyuncuSonra, Math.abs(oyuncuOnce - oyuncuSonra - 210.1) < 3);
		s.runCommand("team remove testdost");
		temizle();

		// R: dilek — kendini iyileştir (canı az: 12)
		hazirla("yildiz_sifacisi", 0);
		s.runOnServer(sv -> oyuncu(sv).setHealth(6));
		yetenek(3);
		c.waitTicks(4);
		s.runCommand("tp @p 0 -60 0 0 30");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		ekran("parti2-ys-dilek");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		float sonCan = s.computeOnServer(sv -> oyuncu(sv).getHealth());
		kontrol("YS R: dilek, cani az (6 + 350x1.5 = 531)", sonCan, Math.abs(sonCan - 531) < 3);
	}

	// --- Taş Dev -------------------------------------------------------------------------------

	private void tasDev() {
		hazirla("tas_dev", 0);
		c.waitTicks(15);
		float kalkan = s.computeOnServer(sv -> oyuncu(sv).getAbsorptionAmount());
		kontrol("TD pasif: granit kalkan (%10 can ~243)", kalkan, Math.abs(kalkan - 243.3) < 3);

		int z1 = zombi(0, 6);
		yetenek(0);
		c.waitTicks(3);
		ekran("parti2-td-parca");
		c.waitTicks(6);
		boolean hizli = s.computeOnServer(sv -> hareket(sv) > 335.5);
		kontrol("TD Q: kaya 270/30=9 (20 -> 11)", can(z1), Math.abs(can(z1) - 11) < 0.6);
		kontrol("TD Q: hiz caldi", hizli ? 1 : 0, hizli);
		temizle();

		hazirla("tas_dev", 0);
		int a = zombi(0, 2.2);
		int b = zombi(1.2, 2.6);
		yetenek(1);
		c.waitTicks(2);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), (LivingEntity) var(sv, a)));
		c.waitTicks(3);
		ekran("parti2-td-gok");
		kontrol("TD W: saldiri + guclu vurus + koni", can(a), can(a) <= 11);
		kontrol("TD W: yanindakine koni yayildi", can(b), can(b) <= 17.5 && can(b) > 0);
		temizle();

		hazirla("tas_dev", 0);
		int z3 = zombi(2, 1);
		yetenek(2);
		c.waitTicks(3);
		boolean yorgun = s.computeOnServer(sv -> ((LivingEntity) var(sv, z3)).hasEffect(MobEffects.MINING_FATIGUE));
		s.runCommand("tp @p 0 -60 0 0 45");
		c.waitTicks(2);
		ekran("parti2-td-darbe");
		kontrol("TD E: yer darbesi (+%40 zirh)", can(z3), can(z3) <= 11.5 && can(z3) > 0);
		kontrol("TD E: saldiri yavasligi", yorgun ? 1 : 0, yorgun);
		temizle();

		hazirla("tas_dev", 12);
		int z4 = s.computeOnServer(sv -> {
			var m = com.kuzencraft.sampiyonlar.champion.Hedefleme.yereNisan(oyuncu(sv), 14);
			return zombiYer(sv, m.x, m.y, m.z);
		});
		yetenek(3);
		c.waitTicks(4);
		ekran("parti2-td-hucum");
		c.waitTicks(8);
		boolean havada = s.computeOnServer(sv -> KitleKontrol.havadaMi((LivingEntity) var(sv, z4)));
		double zP = s.computeOnServer(sv -> oyuncu(sv).getZ());
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(1);
		ekran("parti2-td-carpma");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		kontrol("TD R: atildi (z > 5)", zP, zP > 5);
		kontrol("TD R: 400/30 (20 -> ~6.7)", can(z4), Math.abs(can(z4) - 6.67) < 0.6);
		kontrol("TD R: havaya kaldirdi", havada ? 1 : 0, havada);
		temizle();
	}

	// --- Yardımcılar -----------------------------------------------------------------------------

	private void hazirla(String sampiyon, int egim) {
		s.runCommand("tp @p 0 -60 0 0 " + egim);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			oyuncu(sv).setHealth(20);
			oyuncu(sv).removeAllEffects();
		});
		s.runCommand("effect give @a minecraft:resistance infinite 255 true");
		c.waitTicks(3);
	}

	private void ekran(String ad) {
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot(ad);
	}

	protected void temizle() {
		s.runCommand("kill @e[type=minecraft:zombie]");
		s.runCommand("kill @e[type=minecraft:pig]");
		c.waitTicks(25); // önceki efektler bitsin
	}

	private float can(int id) {
		return s.computeOnServer(sv -> var(sv, id) instanceof LivingEntity l && l.isAlive() ? l.getHealth() : 0F);
	}

	private double z(int id) {
		return s.computeOnServer(sv -> var(sv, id) == null ? 99 : var(sv, id).getZ());
	}

	/** Oyuncunun yere nişan aldığı noktaya zombi koy. */
	private int nisanaZombi() {
		int id = s.computeOnServer(sv -> {
			var m = com.kuzencraft.sampiyonlar.champion.Hedefleme.yereNisan(oyuncu(sv), 16);
			return zombiYer(sv, m.x, m.y, m.z);
		});
		c.waitTicks(2);
		return id;
	}

	private int zombi(double dx, double dz) {
		return s.computeOnServer(sv -> zombiYer(sv, oyuncu(sv).getX() + dx, oyuncu(sv).getY(), oyuncu(sv).getZ() + dz));
	}

	private static int zombiYer(MinecraftServer sv, double x, double y, double z) {
		ServerPlayer p = oyuncu(sv);
		Zombie zb = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
		zb.snapTo(x, y, z, 180, 0);
		zb.setNoAi(true);
		zb.setPersistenceRequired();
		p.level().addFreshEntity(zb);
		return zb.getId();
	}

	/** Oyuncunun LoL hareket hızı. */
	private static double hareket(MinecraftServer sv) {
		var s = AbilityManager.durum(oyuncu(sv));
		return s == null || s.statlar == null ? 0 : s.statlar.hareketHizi();
	}

	private int domuz(double dx, double dz) {
		return s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Pig d = EntityTypes.PIG.create(p.level(), EntitySpawnReason.COMMAND);
			d.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
			d.setHealth(40);
			d.snapTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180, 0);
			d.setPersistenceRequired();
			p.level().addFreshEntity(d);
			return d.getId();
		});
	}

	private static Entity var(MinecraftServer s, int id) {
		return oyuncu(s).level().getEntity(id);
	}
}
