package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.phys.Vec3;

/**
 * 1. parti şampiyonlarının (Kral Muhafızı, Işık Büyücüsü, Rüzgar Kılıcı, Kaşif) yeteneklerini oyunda ölçer.
 * Oyuncu (0, -60, 0)'da güneye (+Z) bakar; hedefler +Z yönüne konur.
 */
@Katman(Katman.HIZLI)
public class Parti1Test extends TestTabani {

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
			s.runCommand("effect give @a minecraft:resistance infinite 255 true"); // testte oyuncu ölmesin

			kralMuhafizi();
			isikBuyucusu();
			ruzgarKilici();
			kasif();

			context.takeScreenshot("parti1-sonu");
		}
		if (!hatalar.isEmpty()) {
			throw new AssertionError("1. parti testleri başarısız: " + hatalar);
		}
	}

	// --- Kral Muhafızı ----------------------------------------------------------------------------

	private void kralMuhafizi() {
		hazirla("kral_muhafizi");
		int z = zombi(0, 2.5);
		yetenek(0); // Kesin Zafer
		c.waitTicks(2);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), (LivingEntity) var(sv, z)));
		c.waitTicks(3);
		float can = can(z);
		boolean sustu = s.computeOnServer(sv -> KitleKontrol.susturulduMu((LivingEntity) var(sv, z)));
		// Sv18: saldırı 145,5 + Q 150 (+%50 SG = 72,75) fiziksel → zombiye /30 ≈ 12,3
		kontrol("Kral Muhafizi Q: otomatik saldiri + Q bonusu (20 -> ~7.7), susturma", can, can <= 8.5 && can >= 6.5 && sustu);

		int z2 = zombi(1.5, 0);
		s.runOnServer(sv -> ((LivingEntity) var(sv, z2)).setHealth(20));
		yetenek(2); // Yargı
		c.waitTicks(62);
		float yargi = can(z2);
		// 7 dönüş × (16 + %52 SG = 91,7) / 30 ≈ 21,4 → zombi ölür
		kontrol("Kral Muhafizi E: 7 donus (21 hasar, zombi olur)", yargi, yargi <= 0.5);

		temizle(); // önceki zombiler nişan çizgisinde durmasın
		int z3 = zombi(0, 6);
		s.runOnServer(sv -> ((LivingEntity) var(sv, z3)).setHealth(6));
		yetenek(3); // Kralın Adaleti: 8 + 14*0.35 = 12.9 > 6
		c.waitTicks(3);
		kontrol("Kral Muhafizi R: infaz (can 6 -> 0)", can(z3), can(z3) <= 0);
		temizle();
	}

	// --- Işık Büyücüsü -------------------------------------------------------------------------------

	private void isikBuyucusu() {
		hazirla("isik_buyucusu");
		int z = zombi(0, 6);
		yetenek(0); // Işık Bağı
		c.waitTicks(10);
		float can = can(z);
		double hiz = s.computeOnServer(sv -> ((LivingEntity) var(sv, z)).getAttributeValue(Attributes.MOVEMENT_SPEED));
		// 240 büyü / 30 = 8
		kontrol("Isik Buyucusu Q: hasar 240/30=8 (20 -> 12) + kokleme", can, Math.abs(can - 12) < 0.6 && hiz < 0.001);

		float kalkan = s.computeOnServer(sv -> {
			AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(1, 0, 0));
			return oyuncu(sv).getAbsorptionAmount();
		});
		kontrol("Isik Buyucusu W: kendine kalkan (100)", kalkan, kalkan >= 99.9);

		// E: aşağı bakıp yere alan koy, sonra ikinci basışla patlat
		s.runCommand("tp @p 0 -60 0 0 40");
		c.waitTicks(3);
		int z2 = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Vec3 m = p.getEyePosition().add(p.getLookAngle().scale(2.4)); // yaklaşık nişan noktası
			return zombiYer(sv, m.x, -60, m.z);
		});
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(10);
		int sayacOnce = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[2]);
		yetenek(2); // tekrar bas: patlat
		c.waitTicks(4);
		float patlama = can(z2);
		// 265 / 30 ≈ 8,8
		kontrol("Isik Buyucusu E: ikinci basista patlama (20 -> ~11.2)", patlama, patlama <= 11.7 && sayacOnce > 0);
		s.runCommand("tp @p 0 -60 0 0 0");
		c.waitTicks(3);

		// R: çizgideki iki zombi
		int a = zombi(0, 10);
		int b = zombi(0, 20);
		yetenek(3);
		c.waitTicks(26); // LoL: 1 sn şarj
		// 500 / 30 ≈ 16,7
		kontrol("Isik Buyucusu R: 10. bloktaki zombi (20 -> ~3.3)", can(a), can(a) <= 3.8);
		kontrol("Isik Buyucusu R: 20. bloktaki zombi (20 -> ~3.3)", can(b), can(b) <= 3.8);
		temizle();
	}

	// --- Rüzgar Kılıcı -----------------------------------------------------------------------------------

	private void ruzgarKilici() {
		hazirla("ruzgar_kilici");
		int d = domuz(0, 3);
		for (int i = 0; i < 2; i++) {
			s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
			s.runOnServer(sv -> ((LivingEntity) var(sv, d)).setHealth(10));
			yetenek(0);
			c.waitTicks(3);
		}
		s.runOnServer(sv -> {
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			((LivingEntity) var(sv, d)).setHealth(10);
		});
		yetenek(0); // 3. basış: kasırga
		c.waitTicks(6);
		boolean havada = s.computeOnServer(sv -> KitleKontrol.havadaMi((LivingEntity) var(sv, d)));
		kontrol("Ruzgar Kilici Q: 3. basista kasirga havaya kaldirir", havada ? 1 : 0, havada);

		yetenek(3); // Son Nefes
		c.waitTicks(3);
		double uzaklik = s.computeOnServer(sv -> var(sv, d).distanceTo(oyuncu(sv)));
		kontrol("Ruzgar Kilici R: havadaki hedefe isinlanma (mesafe)", uzaklik, uzaklik < 3.5);
		temizle();

		// E: önündeki zombinin arkasına atılma
		int z = zombi(0, 4);
		yetenek(2);
		// Varış oyuncunun istemciden gelen konumuna bağlı (yükte 12 tick'i aşabiliyor): sabit bekleme yerine atılmanın sonu
		int eSure = bekle(40, sv -> !Hareket.atiliyorMu(oyuncu(sv)));
		double ilerleme = s.computeOnServer(sv -> oyuncu(sv).getZ() - var(sv, z).getZ());
		kontrol("Ruzgar Kilici E: hedefin arkasina gecti (z farki, atilma " + eSure + " tick)", ilerleme, eSure >= 0 && ilerleme > 0.5);
		temizle();

		// EQ (kullanıcı: "E ile gittiğin düşmana hemen Q atarsan hortum atmadan zıplatması lazım"):
		// kasırga hazırken E'den hemen sonra Q → hortum değil, varışta dairesel darbe; arkada kalan zombi havaya kalkar.
		// F36: eskiden önceki E'nin atılması bitti mi bakılmadan ışınlanılıyordu (sabit 12 + 2 tick). Yükte atılma uzarsa süren
		// atılma yığma Q'larını da bozar (atılırken basılan Q düz vurmaz, varışı bekler): kasırga yükü dolmaz, EQ yüksüz dairesel
		// darbe olur, havaya kaldırmaz. Şimdi atılma bitip oyuncu durunca başlar, kasırganın dolduğu ayrıca ölçülür, Q
		// atılmanın sürdüğü sunucuda görülünce basılır ve darbe atılmanın sonuna göre beklenir (sabit tick yok).
		bekle(40, sv -> !Hareket.atiliyorMu(oyuncu(sv)));
		s.runCommand("tp @p 0 -60 0 0 0"); // önceki E oyuncuyu ileri taşıdı
		s.runOnServer(sv -> oyuncu(sv).setDeltaMovement(Vec3.ZERO));
		c.waitTicks(5);
		int eq = zombi(0, 4);
		for (int i = 0; i < 2; i++) {
			s.runOnServer(sv -> {
				AbilityManager.sayaclariSifirla(oyuncu(sv));
				((LivingEntity) var(sv, eq)).setHealth(20);
			});
			yetenek(0);
			c.waitTicks(3);
		}
		boolean kasirga = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sampiyon.hudAktifSureler(AbilityManager.durum(oyuncu(sv)))[0] > 0);
		kontrol("Ruzgar Kilici EQ: iki duz Q isabetiyle kasirga hazir", kasirga ? 1 : 0, kasirga);
		// Her vuruştan önce can yenilenir (yoksa EQ'nun hasarıyla ölüp "havada" sayılmaz)
		s.runOnServer(sv -> {
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			((LivingEntity) var(sv, eq)).setHealth(20);
		});
		yetenek(2);
		// Atılma sürerken (750 + %60 hareket hızı ≈ 0,85 blok/tick, ~6,5 blok, en az ~8 tick): Q varışta EQ olur
		c.waitTicks(2);
		boolean atiliyor = s.computeOnServer(sv -> Hareket.atiliyorMu(oyuncu(sv)));
		s.runOnServer(sv -> {
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			((LivingEntity) var(sv, eq)).setHealth(20);
		});
		yetenek(0); // atılma sürüyorsa varışta, bittiyse hemen dairesel darbe
		// Darbe atılma bitince: atılmanın sonunu bekle, sonra havaya kalkmayı (havada kalma 0,9 sn)
		int varis = bekle(40, sv -> !Hareket.atiliyorMu(oyuncu(sv)));
		boolean eqHavada = false;
		for (int t = 0; t < 10 && !eqHavada; t++) {
			eqHavada = s.computeOnServer(sv -> KitleKontrol.havadaMi((LivingEntity) var(sv, eq)));
			if (!eqHavada) c.waitTick();
		}
		kontrol("Ruzgar Kilici EQ: E'den hemen sonra Q arkadaki hedefi havaya kaldirdi (hortum yok; Q atilirken="
				+ atiliyor + ", varis +" + varis + " tick)", eqHavada ? 1 : 0, atiliyor && eqHavada);
		temizle();

		// W: düşman oku duvarda yok olmalı
		yetenek(1);
		c.waitTicks(2);
		int[] ok = new int[1];
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Zombie atan = (Zombie) var(sv, zombi(0, 9));
			Arrow a = EntityTypes.ARROW.create(p.level(), EntitySpawnReason.COMMAND);
			a.snapTo(p.getX(), p.getY() + 1.2, p.getZ() + 7, 0, 0);
			a.setOwner(atan);
			a.setDeltaMovement(new Vec3(0, 0.05, -1.2));
			p.level().addFreshEntity(a);
			ok[0] = a.getId();
		});
		c.waitTicks(8);
		boolean yokOldu = s.computeOnServer(sv -> var(sv, ok[0]) == null || var(sv, ok[0]).isRemoved());
		kontrol("Ruzgar Kilici W: dusman oku duvarda yok oldu", yokOldu ? 1 : 0, yokOldu);
		temizle();
	}

	// --- Kaşif ----------------------------------------------------------------------------------------------

	private void kasif() {
		hazirla("kasif");
		int z = zombi(0, 8);
		s.runOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[3] = 200);
		yetenek(0); // Gizemli Atış
		c.waitTicks(8);
		float can = can(z);
		int ulti = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[3]);
		// 120 + %130 × 123,75 SG = 280,9 fiziksel / 30 ≈ 9,4
		kontrol("Kasif Q: hasar ~9.4 (20 -> ~10.6)", can, Math.abs(can - 10.6) < 0.7);
		kontrol("Kasif Q: isabet ulti beklemesini 1,5 sn kisaltti (200 - 8 - 30)", ulti, ulti <= 165);

		s.runOnServer(sv -> {
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			((LivingEntity) var(sv, z)).setHealth(20);
		});
		yetenek(1); // Büyü Akışı (işaret)
		c.waitTicks(12);
		yetenek(0); // Gizemli Atış patlatır: 5 + 6
		c.waitTicks(8);
		float patlama = can(z);
		kontrol("Kasif W + Q: isaret patladi (300/30 + 9.4 → ~0.6)", patlama, patlama <= 1.2);

		// E: 7 blok ışınlanma + takip eden ok (zombi ışınlanma sonrası 10 blok içinde olsun)
		s.runOnServer(sv -> {
			((LivingEntity) var(sv, z)).setHealth(20);
			var(sv, z).teleportTo(0, -60, 5);
		});
		double[] once = new double[1];
		once[0] = s.computeOnServer(sv -> oyuncu(sv).getX());
		s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(2, 1, 0))); // +X yönüne
		c.waitTicks(15);
		double gidilen = s.computeOnServer(sv -> oyuncu(sv).getX()) - once[0];
		float goc = can(z);
		kontrol("Kasif E: isinlanma (blok)", gidilen, gidilen > 6.0);
		kontrol("Kasif E: takip eden ok isabet (280/30 → ~10.7)", goc, goc <= 11.2);
		s.runCommand("tp @p 0 -60 0 0 0");
		temizle();

		// R: araya taş duvar koy; küresel ulti duvardan geçip uzaktaki iki zombiyi delmeli
		s.runCommand("fill -3 -60 10 3 -56 10 minecraft:stone");
		int a = zombi(0, 20);
		int b = zombi(0, 35);
		yetenek(3);
		c.waitTicks(45);
		// Şampiyon olmayanlara 300 / 30 = 10
		kontrol("Kasif R: duvarin arkasindaki 20. bloktaki zombi (20 -> 10)", can(a), Math.abs(can(a) - 10) < 0.6);
		kontrol("Kasif R: duvarin arkasindaki 35. bloktaki zombi (20 -> 10)", can(b), Math.abs(can(b) - 10) < 0.6);
		s.runCommand("fill -3 -60 10 3 -56 10 minecraft:air");
		temizle();
	}

	// --- Yardımcılar ----------------------------------------------------------------------------------------

	protected void hazirla(String sampiyon) {
		s.runCommand("tp @p 0 -60 0 0 0");
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
		});
		c.waitTicks(3);
	}

	protected void temizle() {
		s.runCommand("kill @e[type=minecraft:zombie]");
		s.runCommand("kill @e[type=minecraft:pig]");
		s.runCommand("kill @e[type=minecraft:arrow]");
		c.waitTicks(3);
	}

	private float can(int id) {
		return s.computeOnServer(sv -> var(sv, id) instanceof LivingEntity l && l.isAlive() ? l.getHealth() : 0F);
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

	private int domuz(double dx, double dz) {
		return s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Pig d = EntityTypes.PIG.create(p.level(), EntitySpawnReason.COMMAND);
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
