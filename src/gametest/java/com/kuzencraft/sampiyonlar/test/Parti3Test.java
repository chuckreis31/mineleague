package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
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
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.Vec3;

/**
 * 3. parti şampiyonlarını (Roketçi, Kılıç Ustası) oyunda ölçer ve "parti3-*" ekran görüntüleri alır.
 * Oyuncu (0, -60, 0)'da güneye (+Z) bakar; seviye 18 kum havuzu: tüm dereceler en üstte, eşya yok.
 * Roketçi SG = 59 + 3×17 = 110, Kılıç Ustası SG = 65 + 2,5×17 = 107,5. Vanilla zombiye hasar = LoL / 30.
 */
public class Parti3Test extends TestTabani {
	public Parti3Test() {
		bicim = "%.3f";
	}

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

			roketci();
			kilicUstasi();
		}
		if (!hatalar.isEmpty()) throw new AssertionError("3. parti testleri başarısız: " + hatalar);
	}

	// --- Roketçi -------------------------------------------------------------------------------------

	private void roketci() {
		// W Şok: 0,6 sn yükleme, sonra 210 + %140 SG (110) = 364 → 12,13; 2 sn %80 yavaşlatma
		hazirla("roketci", 0);
		int z1 = zombi(0, 10);
		yetenek(1);
		c.waitTicks(6);
		boolean kokluKendi = s.computeOnServer(sv -> oyuncu(sv).getAttributeValue(Attributes.MOVEMENT_SPEED) < 1e-6);
		ekran("parti3-rc-sok-yukleme");
		c.waitTicks(9);
		ekran("parti3-rc-sok");
		c.waitTicks(4);
		double hiz = s.computeOnServer(sv -> ((LivingEntity) var(sv, z1)).getAttributeValue(Attributes.MOVEMENT_SPEED));
		kontrol("RC W: yuklerken koklu", kokluKendi ? 1 : 0, kokluKendi);
		kontrol("RC W: sok 364/30 (20 -> ~7.87)", can(z1), Math.abs(can(z1) - 7.87) < 0.4);
		kontrol("RC W: %80 yavaslatma (zombi hizi 0.23 -> ~0.046)", hiz, hiz < 0.06 && hiz > 0.02);
		temizle();

		// E Tuzak: nişan noktasına üç tuzak; 0,9 sn sonra kurulur, basan köklenir: 290 büyü → 9,67
		hazirla("roketci", 30);
		int z2 = nisanaZombi(14);
		yetenek(2);
		c.waitTicks(8);
		ekran("parti3-rc-tuzak-kurulum");
		float erken = can(z2);
		c.waitTicks(16);
		boolean koklu = s.computeOnServer(sv -> ((LivingEntity) var(sv, z2)).getAttributeValue(Attributes.MOVEMENT_SPEED) < 1e-6);
		ekran("parti3-rc-tuzak");
		kontrol("RC E: kurulmadan patlamadi", erken, erken > 19.9);
		kontrol("RC E: tuzak 290/30 (20 -> ~10.33)", can(z2), Math.abs(can(z2) - 10.33) < 0.4);
		kontrol("RC E: basan koklendi", koklu ? 1 : 0, koklu);
		temizle();

		// Q makineli: 3 saldırıda +%130 saldırı hızı (0,625 × (1 + 0,17 + 1,30) = 1,544)
		hazirla("roketci", 0);
		int z3 = zombi(0, 5);
		double hiz0 = s.computeOnServer(sv -> st(sv).saldiriHizi());
		for (int i = 0; i < 3; i++) {
			saldir(z3);
			c.waitTicks(6);
		}
		double hiz3 = s.computeOnServer(sv -> st(sv).saldiriHizi());
		kontrol("RC Q: makineli taban saldiri hizi 0.731", hiz0, Math.abs(hiz0 - 0.731) < 0.01);
		kontrol("RC Q: 3 kat makineli 1.544", hiz3, Math.abs(hiz3 - 1.544) < 0.01);
		temizle();

		// Q roket: menzil 525 → 725 (9,4 → 12,9 blok); 20 mana; %110 SG ve 250 birim çevreye aynı hasar
		hazirla("roketci", 0);
		int uzak = zombi(0, 12);
		int yan = zombi(2.5, 12.5);
		c.waitTicks(2);
		saldir(uzak);
		c.waitTicks(10);
		float makineliUzak = can(uzak);
		yetenek(0);
		c.waitTicks(2);
		double mana0 = s.computeOnServer(sv -> st(sv).mana);
		saldir(uzak);
		double mana1 = s.computeOnServer(sv -> st(sv).mana);
		c.waitTicks(4);
		ekran("parti3-rc-roket-ucus");
		c.waitTicks(5);
		ekran("parti3-rc-roket-patlama");
		kontrol("RC Q: makineli 12 blok uzaga yetismez", makineliUzak, makineliUzak > 19.9);
		kontrol("RC Q: roket 20 mana", mana0 - mana1, Math.abs(mana0 - mana1 - 20) < 0.01);
		// 121 fiziksel → 4,03 (zombi zırhı 2 ile ~3,97); çevreye aynı hasar
		kontrol("RC Q: roket 121/30 (20 -> ~16)", can(uzak), Math.abs(can(uzak) - 16.0) < 0.25);
		kontrol("RC Q: roket alan hasari (20 -> ~16)", can(yan), Math.abs(can(yan) - 16.0) < 0.25);
		temizle();

		// R Mega Roket: ~26 blok yol (~1450 birim) → %97 ölçek → ~487 → ~16,2; 400 birim çevreye %80
		hazirla("roketci", 0);
		int m1 = zombi(0, 30);
		int m2 = zombi(3, 31);
		yetenek(3);
		c.waitTicks(16);
		ekran("parti3-rc-mega-ucus");
		c.waitTicks(24);
		ekran("parti3-rc-mega-patlama");
		float cm1 = can(m1), cm2 = can(m2);
		kontrol("RC R: mega roket (20 -> 2.5..5.5)", cm1, cm1 > 2.5 && cm1 < 5.5);
		kontrol("RC R: cevreye %80 (20 -> 5.5..9)", cm2, cm2 > 5.5 && cm2 < 9);
		temizle();

		// Pasif Heyecan: Şok ile öldürülen zombi → +%175 hareket (azalan) ve +%25 saldırı hızı
		hazirla("roketci", 0);
		int z4 = zombi(0, 6);
		s.runOnServer(sv -> ((LivingEntity) var(sv, z4)).setHealth(2));
		yetenek(1);
		c.waitTicks(20);
		double hareket = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		double asBonus = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		ekran("parti3-rc-heyecan");
		kontrol("RC pasif: heyecan hareket (1.75'ten azaliyor, > 1.3)", hareket, hareket > 1.3 && hareket <= 1.75);
		kontrol("RC pasif: heyecan +%25 saldiri hizi", asBonus, Math.abs(asBonus - 0.25) < 0.001);
		temizle();
	}

	// --- Kılıç Ustası -------------------------------------------------------------------------------

	private void kilicUstasi() {
		// Q Alfa Saldırısı: 4 kesik / 2 hedef → her biri 1 tam (100 + %70×107,5 = 175,25 → 5,84) + 1 tekrar (%25 → 1,46)
		hazirla("kilic_ustasi", 0);
		int a = zombi(0, 5);
		int b = zombi(2, 6);
		c.waitTicks(2);
		yetenek(0);
		c.waitTicks(3);
		boolean dokunulmaz = s.computeOnServer(sv -> Dokunulmazlik.aktif(oyuncu(sv)));
		boolean gorunmez = s.computeOnServer(sv -> oyuncu(sv).hasEffect(MobEffects.INVISIBILITY));
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ekran("parti3-ku-alfa");
		c.waitTicks(21); // 4 kesik × 0,231 sn (5 tick) = 20 tick
		ekran("parti3-ku-alfa-son");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		double uzaklik = s.computeOnServer(sv -> oyuncu(sv).distanceTo(var(sv, a)));
		boolean sonra = s.computeOnServer(sv -> Dokunulmazlik.aktif(oyuncu(sv)));
		kontrol("KU Q: kesik sirasinda hedef alinamaz", dokunulmaz ? 1 : 0, dokunulmaz && gorunmez);
		kontrol("KU Q: ilk hedef 5.84 + 1.46 (20 -> ~12.70)", can(a), Math.abs(can(a) - 12.70) < 0.3);
		kontrol("KU Q: ikinci hedef (20 -> ~12.70)", can(b), Math.abs(can(b) - 12.70) < 0.3);
		kontrol("KU Q: ilk hedefin onunde belirdi (< 3 blok; wiki)", uzaklik, uzaklik < 3);
		kontrol("KU Q: sonra tekrar hedef alinabilir", sonra ? 1 : 0, !sonra);
		temizle();

		// Pasif Çifte Vuruş: 4. vuruş ikinci kez %50 SG vurur; her vuruş Alfa beklemesini 1 sn azaltır
		hazirla("kilic_ustasi", 0);
		int z = zombi(0, 2);
		c.waitTicks(2);
		float[] canlar = new float[5];
		canlar[0] = can(z);
		int alfaSayac = 0;
		for (int i = 1; i <= 4; i++) {
			if (i == 1) {
				alfaSayac = s.computeOnServer(sv -> {
					PlayerState ps = AbilityManager.durum(oyuncu(sv));
					ps.sayaclar[0] = 200;
					ps.statlar.sonrakiSaldiri = 0;
					OtomatikSaldiri.dene(oyuncu(sv), (LivingEntity) var(sv, z));
					return ps.sayaclar[0];
				});
			} else {
				saldir(z);
			}
			c.waitTicks(3);
			canlar[i] = can(z);
		}
		ekran("parti3-ku-cifte");
		float normal = canlar[0] - canlar[1], dorduncu = canlar[3] - canlar[4];
		kontrol("KU pasif: normal vurus 107.5/30 (~3.5)", normal, Math.abs(normal - 3.53) < 0.15);
		kontrol("KU pasif: 4. vurus cifte (+%50 SG, ~5.3)", dorduncu, Math.abs(dorduncu - 5.3) < 0.25);
		kontrol("KU Q: normal vurus beklemeyi 1 sn azaltir (200 -> 180)", alfaSayac, alfaSayac == 180);
		temizle();

		// E Wuju: normal vuruşa 40 gerçek hasar (+1,33)
		hazirla("kilic_ustasi", 0);
		int w = zombi(0, 2);
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(2);
		saldir(w);
		c.waitTicks(3);
		ekran("parti3-ku-wuju");
		float wuju = 20 - can(w);
		kontrol("KU E: wuju vurusu 3.53 + 1.33", wuju, Math.abs(wuju - 4.86) < 0.15);
		temizle();

		// W Meditasyon: 4 sn; 440 can, eksik canın %1'i başına %1 fazla; ilk 0,5 sn %70 sonra %55 hasar azaltma
		hazirla("kilic_ustasi", 0);
		s.runOnServer(sv -> {
			oyuncu(sv).setHealth(1000);
			st(sv).mana = st(sv).maxMana();
		});
		double maxCan = s.computeOnServer(sv -> (double) oyuncu(sv).getMaxHealth());
		yetenek(1);
		c.waitTicks(4);
		double ilkAzaltma = s.computeOnServer(sv -> st(sv).bonus("hasarAzaltma"));
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ekran("parti3-ku-meditasyon");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		c.waitTicks(16);
		double sonrakiAzaltma = s.computeOnServer(sv -> st(sv).bonus("hasarAzaltma"));
		c.waitTicks(64);
		double iyilesen = s.computeOnServer(sv -> (double) oyuncu(sv).getHealth()) - 1000;
		c.waitTicks(15);
		double bitis = s.computeOnServer(sv -> st(sv).bonus("hasarAzaltma"));
		kontrol("KU W: max can 640 + 105x17 = 2425", maxCan, Math.abs(maxCan - 2425) < 1);
		kontrol("KU W: ilk 0.5 sn %70 azaltma", ilkAzaltma, Math.abs(ilkAzaltma - 0.70) < 0.001);
		kontrol("KU W: sonra %55 azaltma", sonrakiAzaltma, Math.abs(sonrakiAzaltma - 0.55) < 0.001);
		// 440 × (1 + eksik oran ~0,59→0,35) ≈ 640 + doğal yenilenme (~15)
		kontrol("KU W: meditasyon iyilesmesi (600..720)", iyilesen, iyilesen > 600 && iyilesen < 720);
		kontrol("KU W: bitince azaltma kalkar", bitis, bitis == 0);
		temizle();

		// R Dağlı: +%65 saldırı hızı, +%60 hareket, yavaşlatma bağışıklığı; katılım beklemeleri %70 azaltır, süreyi uzatır
		hazirla("kilic_ustasi", 0);
		double as0 = s.computeOnServer(sv -> st(sv).saldiriHizi());
		yetenek(3);
		c.waitTicks(2);
		double as1 = s.computeOnServer(sv -> st(sv).saldiriHizi());
		double hareket = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		s.runOnServer(sv -> KitleKontrol.yavaslat(oyuncu(sv), 100, 0.5));
		c.waitTicks(2);
		double hiz = s.computeOnServer(sv -> oyuncu(sv).getAttribute(Attributes.MOVEMENT_SPEED).getModifier(
				com.kuzencraft.sampiyonlar.Sampiyonlar.id("yavaslama")) == null ? 1.0 : 0.0);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ekran("parti3-ku-dagli");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		int k = zombi(0, 2);
		s.runOnServer(sv -> ((LivingEntity) var(sv, k)).setHealth(1));
		c.waitTicks(2);
		int[] once = s.computeOnServer(sv -> {
			PlayerState ps = AbilityManager.durum(oyuncu(sv));
			ps.sayaclar[1] = 200;
			return ps.sampiyon.hudAktifSureler(ps);
		});
		saldir(k);
		c.waitTicks(1);
		int[] sonra2 = s.computeOnServer(sv -> {
			PlayerState ps = AbilityManager.durum(oyuncu(sv));
			return new int[] {ps.sayaclar[1], ps.sampiyon.hudAktifSureler(ps)[3]};
		});
		kontrol("KU R: saldiri hizi 0.968 -> 1.409", as1, Math.abs(as0 - 0.968) < 0.01 && Math.abs(as1 - 1.409) < 0.01);
		kontrol("KU R: +%60 hareket", hareket, Math.abs(hareket - 0.60) < 0.001);
		kontrol("KU R: yavaslatma bagisikligi", hiz, hiz == 1.0);
		kontrol("KU R: katilim beklemeyi %70 azaltir (200 -> ~60)", sonra2[0], sonra2[0] >= 55 && sonra2[0] <= 62);
		kontrol("KU R: katilim sureyi 7 sn uzatir", sonra2[1] - once[3], sonra2[1] - once[3] > 130);
		temizle();

		alfaIsabetEtkileri();
		meditasyonKuleye();
	}

	/**
	 * Alfa Saldırısı isabet etkilerini %75 etkinlikle uygular (aynı hedefe tekrar kesikte %75 × %25 = %18,75).
	 * Tek kukla (zırh 0): 4 kesik = 1 tam + 3 tekrar → 175,25 + 3 × 43,81 = 306,69.
	 * Wuju (40 gerçek) + 100 isabet hasarı (Kavisli Yay gibi) ile: 140 × (0,75 + 3 × 0,1875) = 183,75 fazla → 490,44.
	 */
	private void alfaIsabetEtkileri() {
		float[] kayip = new float[2];
		for (int i = 0; i < 2; i++) {
			boolean etkili = i == 1;
			hazirla("kilic_ustasi", 12); // kukla kısa: nişangah gövdesine gelsin
			int k = s.computeOnServer(sv -> {
				Kukla.temizle(sv);
				return Kukla.koy(sv.overworld(), oyuncu(sv).position().add(0, 0, 5), 180, null, false).getId();
			});
			if (etkili) {
				s.runOnServer(sv -> st(sv).kaliciAyarla("isabet", "test", 100));
				yetenek(2); // Wuju Tarzı
				c.waitTicks(2);
			}
			c.waitTicks(2);
			yetenek(0);
			c.waitTicks(22);
			if (etkili) ekran("parti3-ku-alfa-isabet");
			kayip[i] = s.computeOnServer(sv -> var(sv, k) instanceof LivingEntity l ? l.getMaxHealth() - l.getHealth() : -1F);
			s.runOnServer(sv -> {
				st(sv).kaliciAyarla("isabet", "test", 0);
				Kukla.temizle(sv);
			});
			c.waitTicks(3);
		}
		kontrol("KU Q: alfa kuklaya 1 tam + 3 tekrar kesik (306.69)", kayip[0], Math.abs(kayip[0] - 306.69) < 1);
		kontrol("KU Q: isabet etkileri %75 / tekrar %18.75 (wuju + 100 isabet: +183.75 = 490.44)", kayip[1], Math.abs(kayip[1] - 490.44) < 1);
	}

	/**
	 * Meditasyon'un hasar azaltması kulelere karşı yarıya iner: %55 → %27,5. Aynı tickte (hareket bozmadan) kule ve
	 * zombi kaynaklı 300 fiziksel: zırh 33 + 5×17 = 118 → 137,61; zombiden ×0,45 = 61,93, kuleden ×0,725 = 99,77.
	 */
	private void meditasyonKuleye() {
		hazirla("kilic_ustasi", 0);
		yetenek(1);
		c.waitTicks(15); // ilk 0,5 sn'lik ek azaltma bitsin
		double[] olcum = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Kule kule = Sampiyonlar.KULE.create(p.level(), EntitySpawnReason.COMMAND);
			Zombie zb = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
			double azaltma = st(sv).bonus("hasarAzaltma");
			double kuleden = Hasar.birimden(kule, p, 300, false);
			double zombiden = Hasar.birimden(zb, p, 300, false);
			return new double[] {azaltma, kuleden, zombiden};
		});
		ekran("parti3-ku-meditasyon-kule");
		kontrol("KU W: meditasyon azaltmasi %55", olcum[0], Math.abs(olcum[0] - 0.55) < 0.001);
		kontrol("KU W: zombiden 300 -> 61.93", olcum[2], Math.abs(olcum[2] - 61.93) < 0.5);
		kontrol("KU W: kuleden yarim azaltma 300 -> 99.77", olcum[1], Math.abs(olcum[1] - 99.77) < 0.5);
		temizle();
	}

	// --- Yardımcılar -----------------------------------------------------------------------------

	private void hazirla(String sampiyon, int egim) {
		s.runCommand("tp @p 0 -60 0 0 " + egim);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			oyuncu(sv).removeAllEffects();
			Statlar st = st(sv);
			if (st != null) st.mana = st.maxMana();
		});
		c.waitTicks(3);
	}

	/** Otomatik saldırı (saldırı zamanlayıcısı sıfırlanarak). */
	protected void saldir(int id) {
		s.runOnServer(sv -> {
			st(sv).sonrakiSaldiri = 0;
			OtomatikSaldiri.dene(oyuncu(sv), (LivingEntity) var(sv, id));
		});
	}

	private void ekran(String ad) {
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot(ad);
	}

	protected void temizle() {
		s.runCommand("kill @e[type=minecraft:zombie]");
		c.waitTicks(25);
	}

	private float can(int id) {
		return s.computeOnServer(sv -> var(sv, id) instanceof LivingEntity l && l.isAlive() ? l.getHealth() : 0F);
	}

	private int nisanaZombi(double menzil) {
		int id = s.computeOnServer(sv -> {
			var m = com.kuzencraft.sampiyonlar.champion.Hedefleme.yereNisan(oyuncu(sv), menzil);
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

	protected static Statlar st(MinecraftServer sv) {
		PlayerState ps = AbilityManager.durum(oyuncu(sv));
		return ps == null ? null : ps.statlar;
	}

	private static Entity var(MinecraftServer s, int id) {
		return oyuncu(s).level().getEntity(id);
	}
}
