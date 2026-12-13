package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.Deneyim;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * LoL istatistik sistemi: can/mana (seviye büyümesi), mana bedeli, vanilla ölçek (zombi ×30), otomatik saldırı
 * (yakın/uzak, saldırı hızı), seviye/TP, yetenek geliştirme kuralları, zırh formülü, 1024 can sınırının kalkması.
 */
@Katman(Katman.HIZLI)
public class StatTest extends TestTabani {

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
			s.runCommand("difficulty normal");

			// --- Can ve mana (seviye 18, kum havuzu) ---
			sec("kara_buyucu");
			float can = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
			double mana = s.computeOnServer(sv -> oyuncuDurumu(sv).statlar.maxMana());
			kontrol("can sv18: 580 + 108x17 = 2416", can, Math.abs(can - 2416) < 1);
			kontrol("mana sv18: 490 + 26x17 = 932", mana, Math.abs(mana - 932) < 1);
			sec("tas_dev");
			float tasCan = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
			kontrol("1024 can siniri kalkti (Tas Dev 2433)", tasCan, Math.abs(tasCan - 2433) < 1);

			// --- Mana bedeli ---
			sec("kara_buyucu");
			// Önce/sonra aynı sunucu görevinde okunur: araya tick giremez. Arada 1 tick beklenince, o tick'in yarım saniyelik
			// mana yenilenmesine (StatMotoru.tick: tickCount % 10, sv18'de 2,16) denk geldiği koşuda fark 47,84 çıkıyordu
			double harcanan = s.computeOnServer(sv -> {
				double once = oyuncuDurumu(sv).statlar.mana;
				AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(0, 0, 0));
				return once - oyuncuDurumu(sv).statlar.mana;
			});
			kontrol("Q mana bedeli 50", harcanan, Math.abs(harcanan - 50) < 0.01);

			// --- Zırh formülü ---
			kontrol("zirh formulu: 100 zirhta %50", Hasar.azalt(100, 100), Math.abs(Hasar.azalt(100, 100) - 50) < 0.01);
			kontrol("negatif zirh: -50'de x1.33", Hasar.azalt(100, -50), Math.abs(Hasar.azalt(100, -50) - 133.33) < 0.1);

			// --- Vanilla ölçek: zombi şampiyona 30 kat vurur ---
			sec("kral_muhafizi");
			int z = zombi(0, 1.2, false);
			// Önce/sonra aynı görevde: araya can yenilenmesi ya da yapay zekâlı zombinin kendi vuruşu giremez
			float kayip = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Zombie zb = (Zombie) sv.overworld().getEntity(z);
				p.damageCooldownTime = 0;
				float once = p.getHealth();
				boolean vurdu = p.hurtServer(sv.overworld(), sv.overworld().damageSources().mobAttack(zb), 3.0F);
				System.out.println("[STAT] zombi vurusu hurtServer sonucu: " + vurdu);
				return once - p.getHealth();
			});
			kontrol("zombi vurusu x30 (normal zorluk 3 → ~90, zirhla azalmaz)", kayip, kayip >= 60);
			s.runCommand("kill @e[type=minecraft:zombie]");

			// --- Otomatik saldırı: yakın (Kral Muhafızı, SG 145,5 → zombiye 4,85) ---
			int z1 = zombi(0, 2.0, true);
			float[] yakin = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				LivingEntity h = (LivingEntity) sv.overworld().getEntity(z1);
				OtomatikSaldiri.dene(p, h);
				float bir = h.getHealth();
				OtomatikSaldiri.dene(p, h); // saldırı hızı: hemen ikinci saldırı olmaz
				return new float[] {bir, h.getHealth()};
			});
			kontrol("otomatik saldiri yakin: 145.5/30 (20 -> 15.15)", yakin[0], Math.abs(yakin[0] - 15.15) < 0.1);
			kontrol("saldiri hizi: hemen ikinci saldiri yok", yakin[1], yakin[1] == yakin[0]);
			s.runCommand("kill @e[type=minecraft:zombie]");

			// --- Otomatik saldırı: uzak (Kaşif, SG 123,75 → 4,125; menzil 550 ≈ 9,8 blok) ---
			sec("kasif");
			int z2 = zombi(0, 8, true);
			int z3 = zombi(4, 14, true);
			s.runOnServer(sv -> OtomatikSaldiri.dene(oyuncu(sv), (LivingEntity) sv.overworld().getEntity(z2)));
			c.waitTicks(4);
			c.takeScreenshot("stat-uzak-saldiri");
			c.waitTicks(6);
			float uzak = s.computeOnServer(sv -> ((LivingEntity) sv.overworld().getEntity(z2)).getHealth());
			kontrol("otomatik saldiri uzak: mermi vardi (20 -> 15.875)", uzak, Math.abs(uzak - 15.875) < 0.1);
			s.runOnServer(sv -> {
				oyuncuDurumu(sv).statlar.sonrakiSaldiri = 0;
				OtomatikSaldiri.dene(oyuncu(sv), (LivingEntity) sv.overworld().getEntity(z3));
			});
			c.waitTicks(12);
			float menzilDisi = s.computeOnServer(sv -> ((LivingEntity) sv.overworld().getEntity(z3)).getHealth());
			kontrol("otomatik saldiri: menzil disi (14.6 blok) vurulmaz", menzilDisi, menzilDisi >= 19.99);
			s.runCommand("kill @e[type=minecraft:zombie]");

			// --- Seviye, TP, yetenek geliştirme (maç başı) ---
			sec("isik_buyucusu");
			s.runOnServer(sv -> oyuncuDurumu(sv).statlar.macBasi());
			c.waitTicks(2);
			int[] basla = s.computeOnServer(sv -> new int[] {oyuncuDurumu(sv).statlar.seviye, oyuncuDurumu(sv).statlar.puan, oyuncuDurumu(sv).statlar.derece[0]});
			kontrol("mac basi: seviye 1, 1 puan, Q ogrenilmemis", basla[0] * 100 + basla[1] * 10 + basla[2], basla[0] == 1 && basla[1] == 1 && basla[2] == 0);
			s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(0, 0, 0)));
			int ogrenilmemis = s.computeOnServer(sv -> oyuncuDurumu(sv).sayaclar[0]);
			kontrol("ogrenilmemis Q kullanilamaz", ogrenilmemis, ogrenilmemis == 0);
			String ultiHata = s.computeOnServer(sv -> StatMotoru.dereceArtir(oyuncu(sv), oyuncuDurumu(sv).statlar, 3));
			kontrol("seviye 1'de ulti acilmaz", ultiHata == null ? 0 : 1, ultiHata != null);
			String qHata = s.computeOnServer(sv -> StatMotoru.dereceArtir(oyuncu(sv), oyuncuDurumu(sv).statlar, 0));
			kontrol("seviye 1'de Q acilir", qHata == null ? 1 : 0, qHata == null);
			String q2Hata = s.computeOnServer(sv -> {
				StatMotoru.tpVer(oyuncu(sv), oyuncuDurumu(sv).statlar, 280); // seviye 2
				return StatMotoru.dereceArtir(oyuncu(sv), oyuncuDurumu(sv).statlar, 0);
			});
			kontrol("seviye 2'de Q 2. derece olmaz (seviye 3 gerekir)", q2Hata == null ? 0 : 1, q2Hata != null);
			int[] sv6 = s.computeOnServer(sv -> {
				StatMotoru.tpVer(oyuncu(sv), oyuncuDurumu(sv).statlar, 380 + 480 + 580 + 680); // seviye 6
				return new int[] {oyuncuDurumu(sv).statlar.seviye, StatMotoru.dereceArtir(oyuncu(sv), oyuncuDurumu(sv).statlar, 3) == null ? 1 : 0};
			});
			kontrol("TP tablosu: 2400 TP = seviye 6, ulti acilir", sv6[0] * 10 + sv6[1], sv6[0] == 6 && sv6[1] == 1);
			c.waitTicks(10);
			float canSv6 = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
			// 580 + 99 × 5 × (0.7025 + 0.0175 × 5) = 580 + 99 × 5 × 0.79 = 971.05
			kontrol("seviye 6 can (LoL buyume formulu) 971", canSv6, Math.abs(canSv6 - 971.05) < 1);
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("stat-hud-seviye6");

			// --- Deneyim kuralları (LoL V26.01): minyon paylaşımı, şampiyon öldürme, seviye farkı ---
			double[] pay = s.computeOnServer(sv -> new double[] {
					Deneyim.minyonPayi("yakin", 1), Deneyim.minyonPayi("yakin", 2), Deneyim.minyonPayi("buyucu", 1),
					Deneyim.minyonPayi("kusatma", 5), Deneyim.sampiyonPayi(1, 1, 1), Deneyim.sampiyonPayi(18, 18, 1),
					Deneyim.sampiyonPayi(5, 1, 1), Deneyim.sampiyonPayi(1, 10, 1)});
			kontrol("minyon TP: yakin tek 62", pay[0], Math.abs(pay[0] - 62) < 0.01);
			kontrol("minyon TP: yakin 2 kisi %65 = 40.3", pay[1], Math.abs(pay[1] - 40.3) < 0.01);
			kontrol("minyon TP: buyucu 31", pay[2], Math.abs(pay[2] - 31) < 0.01);
			kontrol("minyon TP: kusatma 5 kisi %26 = 19.5", pay[3], Math.abs(pay[3] - 19.5) < 0.01);
			kontrol("sampiyon TP: sv1 kurban tek 42", pay[4], Math.abs(pay[4] - 42) < 0.01);
			kontrol("sampiyon TP: sv18 kurban tek 990", pay[5], Math.abs(pay[5] - 990) < 0.01);
			// sv5 kurban: 42 + 948 × 4/17 = 265.06; 4 seviye fark → 3 ek seviye × %20 → ×1.6 = 424.09
			kontrol("sampiyon TP: geride olan +%20/seviye (424)", pay[6], Math.abs(pay[6] - 424.09) < 0.1);
			// 9 seviye önde → ×(1 - 0.2×8) en az %40 → 16.8
			kontrol("sampiyon TP: onde olan en az %40 (16.8)", pay[7], Math.abs(pay[7] - 16.8) < 0.01);
			int[] minyonSonra = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				int once = oyuncuDurumu(sv).statlar.tp;
				// Son vuruş yok, 20 blok (1120 birim) uzakta ölen yakın minyon → 1500 birim içinde, TP alır
				Deneyim.minyonOldu(p.position().add(20, 0, 0), "yakin", null, List.of(p));
				int alinan = oyuncuDurumu(sv).statlar.tp - once;
				// 30 blok (1680 birim) → menzil dışı, almaz
				Deneyim.minyonOldu(p.position().add(30, 0, 0), "yakin", null, List.of(p));
				return new int[] {alinan, oyuncuDurumu(sv).statlar.tp - once - alinan};
			});
			kontrol("minyon olumu: son vurus gerekmez, 1500 birimde 62 TP", minyonSonra[0], minyonSonra[0] == 62);
			kontrol("minyon olumu: menzil disinda TP yok", minyonSonra[1], minyonSonra[1] == 0);
		}
		if (!hatalar.isEmpty()) throw new AssertionError("İstatistik testleri başarısız: " + hatalar);
	}

	private void sec(String id) {
		s.runCommand("tp @p 0 -60 0 0 0");
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), id);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
		});
		c.waitTicks(3);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
	}

	private int zombi(double dx, double dz, boolean noAi) {
		return s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Zombie zb = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
			zb.snapTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180, 0);
			zb.setNoAi(noAi);
			zb.setPersistenceRequired();
			p.level().addFreshEntity(zb);
			return zb.getId();
		});
	}

	private static PlayerState oyuncuDurumu(MinecraftServer sv) {
		return AbilityManager.durum(oyuncu(sv));
	}
}
