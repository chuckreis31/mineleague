package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * Yetenek görsellerinin (efekt motoru) ekran görüntüleri: her yeteneğin en okunaklı anında bir kare.
 * Görüntüler build/run/clientGameTest/screenshots altında "gorsel-*" adıyla.
 */
@Katman(Katman.GECE)
public class GorselEfektTest extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set 18000"); // gece: parlayan efektler daha iyi görünür
			s.runCommand("gamerule advance_time false");
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");

			// --- Kara Büyücü ---
			hazirla("kara_buyucu", 0);
			zombi(0, 10);
			yetenek(0);
			c.waitTicks(4);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-kb-q-mermi");
			c.waitTicks(6);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-kb-q-carpma");
			temizle();

			hazirla("kara_buyucu", 30);
			yetenek(1);
			c.waitTicks(14);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-kb-w-uyari");
			c.waitTicks(11);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-kb-w-kubbe");

			s.runCommand("tp @p 0 -60 -4 0 25");
			yetenek(2);
			c.waitTicks(4);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-kb-e-olusum");
			c.waitTicks(16);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-kb-e-kafes");
			context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			c.waitTicks(3);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-kb-e-kafes-f5");
			context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

			hazirla("kara_buyucu", 0);
			zombi(0, 12);
			yetenek(3);
			c.waitTicks(5);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-kb-r-mermi");
			temizle();

			// --- Işık Büyücüsü ---
			hazirla("isik_buyucusu", 0);
			zombi(0, 8);
			yetenek(0);
			c.waitTicks(3);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-ib-q-mermi");
			c.waitTicks(6);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-ib-q-bag");

			yetenek(1);
			c.waitTicks(5);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-ib-w-asa");
			context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			c.waitTicks(3);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-ib-w-baloncuk-f5");
			context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			temizle();

			hazirla("isik_buyucusu", 30);
			yetenek(2);
			c.waitTicks(12);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-ib-e-alan");
			yetenek(2); // ikinci basış: patlat
			c.waitTicks(3);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-ib-e-patlama");

			hazirla("isik_buyucusu", 0);
			yetenek(3);
			c.waitTicks(5);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-ib-r-sarj");
			c.waitTicks(8);
			context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			context.takeScreenshot("gorsel-ib-r-isin");

			temizle();
			parti1Gorselleri(context);
			parti6Gorselleri(context);
			parti7Gorselleri(context);
			parti8Gorselleri(context);
			parti9Gorselleri(context);
			parti10Gorselleri(context);
			parti16Gorselleri(context);
			parti14Gorselleri(context);
			parti13Gorselleri(context);
			parti12Gorselleri(context);
			parti15Gorselleri(context);
			parti11Gorselleri(context);
			parti22Gorselleri(context);
			skinVeElGorselleri(context);
			epikGorselleri(context);

			int aktif = EfektMotoru.aktifSayisi();
			System.out.println("[GORSEL] test sonu aktif efekt sayisi: " + aktif);
		}
	}

	/** Şampiyon skinleri (önden, F5 iki kez) ve birinci şahıs büyü animasyonu. */
	private void skinVeElGorselleri(ClientGameTestContext context) {
		s.runCommand("time set 6000"); // gündüz: skin renkleri net görünsün
		s.runCommand("kill @e[type=minecraft:zombie]");
		c.waitTicks(40); // önceki efektler bitsin
		for (String ad : new String[] {"gece_avcisi", "gunes_muhafizi", "kara_buyucu", "kral_muhafizi", "isik_buyucusu", "ruzgar_kilici", "kasif",
				"zincir_bekcisi", "tilki_buyucu", "yildiz_sifacisi", "tas_dev", "roketci", "kilic_ustasi", "hancer_dansci", "lanetli_mumya", "golge_ustasi", "kurt_avci",
				"kanli_balta", "peri_cadisi", "serif_nisanci", "kor_kesis", "kor_kiz", "kara_melek",
				"buz_okcusu", "alev_lordu", "derin_dalgic", "sancak_prensi", "kurmali_bebek", "koca_yurek",
				"zehirli_izci", "olmez_savasci", "buz_trolu",
				"fitil_cini", "agit_hortlagi", "ak_melek",
				"bulut_maymunu", "hilal_mizrak", "firtina_ayisi",
				"kum_bilgesi", "doymaz_canavar", "deli_hekim",
				"korsan_kralice", "minik_topcu", "cifte_tabanca",
				"buhar_golemi", "demir_boynuz", "sis_nisancisi", "nehir_oburu",
				"denge_bekcisi", "olumsuz_komutan", "kucuk_cekic",
				"dort_kursun", "sacma_haydut", "kart_falcisi", "ruzgar_perisi", "mantra_bilgesi", "yeminli_mizrak",
				"diken_bahcivan", "disli_profesor", "fener_ustasi",
				"bosluk_avcisi", "bosluk_gezgini", "demir_mucit", "bosluk_kahini"}) {
			hazirla(ad, 0);
			context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			c.waitTicks(4);
			ekran(context, "skin-" + ad);
		}
		context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		inceKolSkinleri(context);
		hazirla("isik_buyucusu", 0);
		c.waitTicks(3);
		ekran(context, "el-once");
		yetenek(0);
		c.waitTicks(2);
		ekran(context, "el-buyu-z");
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		c.waitTicks(10);
		yetenek(3);
		c.waitTicks(2);
		ekran(context, "el-buyu-v");
	}

	/**
	 * İnce kollu (Alex, "slim") skin kullanan oyuncular: şampiyon skini geniş kol modeliyle çizilmeli. Mankenler soldan sağa:
	 * Kral Muhafızı geniş / ince, Güneş Muhafızı geniş / ince, şampiyonsuz ince (Alex; ince modelin gerçekten açık olduğunu gösterir).
	 * Her çiftin iki üyesi birebir aynı görünmeli.
	 */
	private void inceKolSkinleri(ClientGameTestContext context) {
		s.runCommand("tp @p 0 -60 0 0 10");
		String[][] mankenler = {{"-2", "wide", "kral_muhafizi"}, {"-1", "slim", "kral_muhafizi"}, {"0", "wide", "gunes_muhafizi"},
				{"1", "slim", "gunes_muhafizi"}, {"2", "slim", ""}};
		for (int i = 0; i < mankenler.length; i++) {
			String[] m = mankenler[i];
			String doku = m[1].equals("slim") ? "entity/player/slim/alex" : "entity/player/wide/steve";
			s.runCommand("summon minecraft:mannequin " + m[0] + " -60 3.5 {Rotation:[180f,0f],immovable:1b,Tags:[\"ince_kol_testi\",\"ik" + i
					+ "\"],profile:{texture:\"" + doku + "\",model:\"" + m[1] + "\"}}");
			if (!m[2].isEmpty()) {
				int no = i;
				s.runOnServer(sv -> {
					for (var e : sv.overworld().getAllEntities()) {
						if (e.entityTags().contains("ik" + no)) e.setAttached(com.kuzencraft.sampiyonlar.Sampiyonlar.SECILI_SAMPIYON, m[2]);
					}
				});
			}
		}
		c.waitTicks(10);
		ekran(context, "skin-ince-kol");
		// İstemcide ince kollu mankenin çizim durumu geniş modeli seçmeli
		String sonuc = context.computeOnClient(mc -> {
			StringBuilder sb = new StringBuilder();
			for (var e : mc.level.entitiesForRendering()) {
				if (!(e instanceof net.minecraft.client.entity.ClientAvatarEntity ca)) continue;
				var st = mc.getEntityRenderDispatcher().extractEntity(e, 0);
				if (st instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState ar && ca.getSkin().model() == net.minecraft.world.entity.player.PlayerModelType.SLIM) {
					sb.append(e.getAttached(com.kuzencraft.sampiyonlar.Sampiyonlar.SECILI_SAMPIYON)).append('=').append(ar.skin.model()).append(' ');
				}
			}
			return sb.toString();
		});
		System.out.println("[SKIN] ince kollu mankenler (secili=model): " + sonuc);
		s.runCommand("kill @e[type=minecraft:mannequin]");
		c.waitTicks(3);
	}

	/** Yeni epik canavarlar (Mor Larva, kıymık, Çukur Gözcüsü) ve Baron, maç dışında yan yana (gündüz). */
	private void epikGorselleri(ClientGameTestContext context) {
		s.runCommand("time set 6000");
		s.runCommand("tp @p 0 -60 0 180 10");
		s.runOnServer(sv -> {
			var l = sv.overworld();
			for (int i = 0; i < 3; i++) com.kuzencraft.sampiyonlar.mac.Epikler.testDogur(l, "larva", new net.minecraft.world.phys.Vec3(-4 + i * 1.6, -60, -7), 7);
			for (int i = 0; i < 2; i++) com.kuzencraft.sampiyonlar.mac.Epikler.testDogur(l, "kiymik", new net.minecraft.world.phys.Vec3(-3.5 + i, -60, -5), 7);
			com.kuzencraft.sampiyonlar.mac.Epikler.testDogur(l, "gozcu", new net.minecraft.world.phys.Vec3(3.5, -60, -8), 9);
			com.kuzencraft.sampiyonlar.mac.Epikler.testDogur(l, "baron", new net.minecraft.world.phys.Vec3(0.5, -60, -16), 11);
		});
		c.waitTicks(20);
		ekran(context, "gorsel-epik-larva-gozcu-baron");
		// Gözcü binicisi (rodeo): oyuncu Gözcü'nün sırtında, üçüncü şahıs
		s.runOnServer(sv -> {
			var g = sv.overworld().getEntitiesOfClass(com.kuzencraft.sampiyonlar.mac.EpikCanavar.class,
					new net.minecraft.world.phys.AABB(-20, -70, -30, 20, -40, 10), com.kuzencraft.sampiyonlar.mac.EpikCanavar::gozcu);
			if (g.isEmpty()) return;
			var p = sv.getPlayerList().getPlayers().getFirst();
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			p.teleportTo(g.getFirst().getX(), g.getFirst().getY() + g.getFirst().getBbHeight() * 0.85, g.getFirst().getZ());
		});
		c.waitTicks(5);
		f5(context, true);
		c.waitTicks(5);
		ekran(context, "gorsel-epik-gozcu-binici");
		f5(context, false);
		s.runCommand("tp @p 0 -60 0 180 10");
		s.runCommand("kill @e[type=sampiyonlar:epik_larva]");
		s.runCommand("kill @e[type=sampiyonlar:epik_kiymik]");
		s.runCommand("kill @e[type=sampiyonlar:epik_gozcu]");
		s.runCommand("kill @e[type=sampiyonlar:epik_baron]");
	}

	private void ekran(ClientGameTestContext context, String ad) {
		context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		context.takeScreenshot(ad);
	}

	private void f5(ClientGameTestContext context, boolean ac) {
		context.runOnClient(mc -> mc.options.setCameraType(ac ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON));
		c.waitTicks(2);
	}

	/** Güneş Muhafızı, Gece Avcısı, Kral Muhafızı, Rüzgar Kılıcı, Kaşif görselleri. */
	private void parti1Gorselleri(ClientGameTestContext context) {
		// Güneş Muhafızı
		hazirla("gunes_muhafizi", 0);
		yetenek(1);
		f5(context, true);
		c.waitTicks(8);
		ekran(context, "gorsel-gm-w-tutulma-f5");
		f5(context, false);
		zombi(0, 10);
		yetenek(2);
		c.waitTicks(2);
		ekran(context, "gorsel-gm-e-kilic");
		temizle();
		hazirla("gunes_muhafizi", 30);
		yetenek(3);
		c.waitTicks(8);
		ekran(context, "gorsel-gm-r-uyari");
		c.waitTicks(6);
		ekran(context, "gorsel-gm-r-isin");
		c.waitTicks(20);

		// Gece Avcısı
		hazirla("gece_avcisi", 0);
		yetenek(3);
		f5(context, true);
		c.waitTicks(10);
		ekran(context, "gorsel-ga-r-kanat-f5");
		f5(context, false);
		s.runCommand("fill -2 -60 6 2 -57 6 minecraft:stone");
		zombi(0, 4);
		c.waitTicks(3);
		yetenek(2);
		c.waitTicks(4);
		ekran(context, "gorsel-ga-e-civi");
		temizle();
		s.runCommand("fill -2 -60 6 2 -57 6 minecraft:air");

		// Kral Muhafızı
		hazirla("kral_muhafizi", 0);
		yetenek(2);
		f5(context, true);
		c.waitTicks(10);
		ekran(context, "gorsel-km-e-yargi-f5");
		f5(context, false);
		zombi(0, 6);
		c.waitTicks(3);
		yetenek(3);
		c.waitTicks(2);
		ekran(context, "gorsel-km-r-kilic-iniyor");
		c.waitTicks(5);
		ekran(context, "gorsel-km-r-catlak");
		temizle();

		// Rüzgar Kılıcı
		hazirla("ruzgar_kilici", 0);
		yetenek(1);
		c.waitTicks(6);
		ekran(context, "gorsel-rk-w-duvar");
		zombi(0, 3);
		for (int i = 0; i < 3; i++) {
			s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
			yetenek(0);
			c.waitTicks(4);
		}
		ekran(context, "gorsel-rk-q-kasirga");
		temizle();

		// Kaşif
		hazirla("kasif", 0);
		zombi(0, 12);
		yetenek(0);
		c.waitTicks(3);
		ekran(context, "gorsel-ks-q-atis");
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		yetenek(1);
		c.waitTicks(5);
		ekran(context, "gorsel-ks-w-kure");
		c.waitTicks(8);
		ekran(context, "gorsel-ks-w-isaret");
		yetenek(3);
		c.waitTicks(16);
		ekran(context, "gorsel-ks-r-sarj");
		c.waitTicks(8);
		ekran(context, "gorsel-ks-r-dalga");
		temizle();
	}

	/** Kanlı Balta ve Peri Cadısı görselleri (Giyotin ve Dönüşüm şampiyon ister: antrenman kuklası). */
	private void parti6Gorselleri(ClientGameTestContext context) {
		c.waitTicks(200); // önceki şampiyonların uzun süreli efektleri (Son Saat kanatları) bitsin
		// Kanlı Balta: Kıyım hazırlığı ve savuruşu (F5), Kanama + Nox Kudreti, Yakalama, Giyotin
		hazirla("kanli_balta", 15);
		int k1 = kukla(0, 6), k2 = kukla(3, 4);
		f5(context, true);
		yetenek(0);
		c.waitTicks(8);
		ekran(context, "gorsel-kb-q-hazirlik-f5");
		c.waitTicks(10);
		ekran(context, "gorsel-kb-q-savurus-f5");
		for (int i = 0; i < 5; i++) {
			s.runOnServer(sv -> {
				var st = AbilityManager.durum(oyuncu(sv)).statlar;
				st.sonrakiSaldiri = 0;
				com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), (net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity(k1));
			});
			c.waitTicks(1);
		}
		s.runCommand("tp @p 0 -60 4 0 15");
		yetenek(1);
		c.waitTicks(6);
		ekran(context, "gorsel-kb-kanama-kudret-f5");
		f5(context, false);
		s.runCommand("tp @p 0 -60 0 0 10");
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(8);
		ekran(context, "gorsel-kb-e-yakalama");
		c.waitTicks(20);
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		kuklaTemizle();
		s.runCommand("tp @p 0 -60 0 0 10");
		kukla(0, 7);
		c.waitTicks(2);
		yetenek(3);
		f5(context, true);
		c.waitTicks(7);
		ekran(context, "gorsel-kb-r-giyotin-f5");
		c.waitTicks(5);
		ekran(context, "gorsel-kb-r-catlak-f5");
		f5(context, false);
		kuklaTemizle();

		// Peri Cadısı: Pırıl (F5), mızraklar, Dönüşüm, kalkan, Vahşi Büyüme
		hazirla("peri_cadisi", 10);
		f5(context, true);
		c.waitTicks(4);
		ekran(context, "gorsel-pc-piril-f5");
		f5(context, false);
		zombi(0, 14);
		yetenek(0);
		c.waitTicks(10);
		ekran(context, "gorsel-pc-q-mizraklar");
		temizle();
		int d = kukla(0, 4);
		yetenek(1);
		c.waitTicks(6);
		ekran(context, "gorsel-pc-w-donusum");
		kuklaTemizle();
		hazirla("peri_cadisi", 10);
		f5(context, true);
		yetenek(2);
		c.waitTicks(6);
		ekran(context, "gorsel-pc-e-kalkan-f5");
		kukla(2, 3);
		kukla(-2, 4);
		yetenek(3);
		c.waitTicks(5);
		ekran(context, "gorsel-pc-r-buyume-f5");
		c.waitTicks(25);
		ekran(context, "gorsel-pc-r-alan-f5");
		f5(context, false);
		kuklaTemizle();
	}

	/** Zehirli İzci, Ölmez Savaşçı, Buz Trolü görselleri. */
	private void parti10Gorselleri(ClientGameTestContext context) {
		c.waitTicks(40);
		// Zehirli İzci: dart, körlük dumanı, mantar fırlatma, yerde mantar (F5), patlama, zehir, Çevik Adımlar (F5)
		hazirla("zehirli_izci", 0);
		kukla(0, 8);
		yetenek(0);
		c.waitTicks(3);
		ekran(context, "gorsel-zi-q-dart");
		c.waitTicks(8);
		ekran(context, "gorsel-zi-q-korluk");
		kuklaTemizle();
		hazirla("zehirli_izci", 20);
		yetenek(3);
		c.waitTicks(3);
		ekran(context, "gorsel-zi-r-firlat");
		c.waitTicks(12);
		f5(context, true);
		ekran(context, "gorsel-zi-r-mantar-f5");
		s.runCommand("tp @p 2 -60 2 160 30");
		c.waitTicks(4);
		ekran(context, "gorsel-zi-r-mantar-yakin");
		c.waitTicks(10);
		s.runOnServer(sv -> {
			var l = com.kuzencraft.sampiyonlar.champion.champions.ZehirliIzci.mantarlar(oyuncu(sv));
			if (!l.isEmpty()) com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), l.getFirst().position(), 180,
					com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI, false);
		});
		c.waitTicks(5);
		ekran(context, "gorsel-zi-r-patlama");
		c.waitTicks(15);
		ekran(context, "gorsel-zi-zehir");
		kuklaTemizle();
		hazirla("zehirli_izci", 10);
		f5(context, true);
		yetenek(1);
		c.waitTicks(4);
		ekran(context, "gorsel-zi-w-f5");
		f5(context, false);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.GizliTuzak.hepsiniTemizle());

		// Ölmez Savaşçı: Kan Hırsı (F5), Alaycı Kükreme + lanet, Dönen Kesik (F5), Ölümsüz Öfke (F5 ve önden)
		hazirla("olmez_savasci", 0);
		f5(context, true);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-os-q-f5");
		kukla(0, 5);
		yetenek(1);
		c.waitTicks(3);
		ekran(context, "gorsel-os-w-kukreme-f5");
		c.waitTicks(6);
		ekran(context, "gorsel-os-w-lanet-f5");
		kuklaTemizle();
		hazirla("olmez_savasci", 0);
		kukla(0, 5);
		yetenek(2);
		c.waitTicks(4);
		ekran(context, "gorsel-os-e-kesik-f5");
		c.waitTicks(10);
		yetenek(3);
		c.waitTicks(4);
		ekran(context, "gorsel-os-r-f5");
		context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		c.waitTicks(4);
		ekran(context, "gorsel-os-r-onden");
		f5(context, false);
		kuklaTemizle();

		// Buz Trolü: Isırık, Donmuş Diyar (F5), Buz Sütunu (uyarı + sütun), Boyunduruk (F5)
		hazirla("buz_trolu", 0);
		int k = kukla(0, 2);
		yetenek(0);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), (net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity(k)));
		c.waitTicks(2);
		ekran(context, "gorsel-bt-q-isirik");
		kuklaTemizle();
		hazirla("buz_trolu", 25);
		f5(context, true);
		yetenek(1);
		c.waitTicks(8);
		ekran(context, "gorsel-bt-w-diyar-f5");
		f5(context, false);
		hazirla("buz_trolu", 0);
		kukla(0, 7);
		yetenek(2);
		c.waitTicks(2);
		ekran(context, "gorsel-bt-e-uyari");
		c.waitTicks(10);
		ekran(context, "gorsel-bt-e-sutun");
		s.runCommand("tp @p -6 -59 1 -45 10");
		c.waitTicks(4);
		ekran(context, "gorsel-bt-e-sutun-yandan");
		s.runOnServer(com.kuzencraft.sampiyonlar.champion.GeciciDuvar::hepsiniTemizle);
		kuklaTemizle();
		hazirla("buz_trolu", 0);
		kukla(0, 6);
		f5(context, true);
		yetenek(3);
		c.waitTicks(12);
		ekran(context, "gorsel-bt-r-boyunduruk-f5");
		f5(context, false);
		kuklaTemizle();
	}

	/** Parti 14: Fitil Cini, Ağıt Hortlağı, Ak Melek yetenek görselleri. */
	private void parti14Gorselleri(ClientGameTestContext context) {
		c.waitTicks(40);
		// Fitil Cini: seken bomba, çanta yerde, mayın tarlası (F5), Mega Bomba düşerken ve patlarken
		hazirla("fitil_cini", 15);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-fc-q-bomba");
		c.waitTicks(12);
		hazirla("fitil_cini", 15);
		yetenek(1);
		c.waitTicks(14);
		ekran(context, "gorsel-fc-w-canta");
		yetenek(1);
		c.waitTicks(2);
		ekran(context, "gorsel-fc-w-patlama");
		hazirla("fitil_cini", 20);
		f5(context, true);
		yetenek(2);
		c.waitTicks(16);
		ekran(context, "gorsel-fc-e-mayinlar-f5");
		f5(context, false);
		hazirla("fitil_cini", 6);
		yetenek(3);
		c.waitTicks(20);
		ekran(context, "gorsel-fc-r-dusuyor");
		c.waitTicks(16);
		ekran(context, "gorsel-fc-r-patlama");
		c.waitTicks(20);

		// Ağıt Hortlağı: Çorak Toprak, Acı Duvarı, Kirletme (F5), Ağıt kanalı (F5) ve isabeti
		hazirla("agit_hortlagi", 20);
		kukla(0, 4.5);
		yetenek(0);
		c.waitTicks(6);
		ekran(context, "gorsel-ah-q-uyari");
		c.waitTicks(6);
		ekran(context, "gorsel-ah-q-patlama");
		kuklaTemizle();
		hazirla("agit_hortlagi", 12);
		yetenek(1);
		c.waitTicks(8);
		ekran(context, "gorsel-ah-w-duvar");
		hazirla("agit_hortlagi", 10);
		f5(context, true);
		kukla(0, 5);
		yetenek(2);
		c.waitTicks(10);
		ekran(context, "gorsel-ah-e-kirletme-f5");
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		yetenek(2);
		yetenek(3);
		c.waitTicks(20);
		ekran(context, "gorsel-ah-r-kanal-f5");
		c.waitTicks(42);
		ekran(context, "gorsel-ah-r-isabet-f5");
		f5(context, false);
		kuklaTemizle();

		// Ak Melek: Işık Patlaması, Göksel Lütuf, Yıldız Ateşi Kılıcı + kanatlar (F5), İlahi Yargı kubbe ve kılıçlar (F5)
		hazirla("ak_melek", 0);
		kukla(0, 10);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-am-q-isik");
		c.waitTicks(10);
		hazirla("ak_melek", 0);
		f5(context, true);
		yetenek(1);
		c.waitTicks(5);
		ekran(context, "gorsel-am-w-lutuf-f5");
		yetenek(2);
		c.waitTicks(25);
		ekran(context, "gorsel-am-e-kanat-f5");
		context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		c.waitTicks(4);
		ekran(context, "gorsel-am-kanat-onden");
		f5(context, true);
		kukla(2, 3);
		yetenek(3);
		c.waitTicks(10);
		ekran(context, "gorsel-am-r-kubbe-f5");
		c.waitTicks(42);
		ekran(context, "gorsel-am-r-kiliclar-f5");
		f5(context, false);
		kuklaTemizle();
	}

	/** Parti 13: Bulut Maymunu, Hilal Mızrak, Fırtına Ayısı. */
	private void parti13Gorselleri(ClientGameTestContext context) {
		c.waitTicks(40);
		// Bulut Maymunu: Ezici Darbe isabeti, kopya (F5 ve yandan), Bulut Darbesi, Kasırga (F5) + kopyanın kasırgası
		hazirla("bulut_maymunu", 0);
		int bmk = kukla(0, 2);
		yetenek(0);
		saldir(bmk);
		c.waitTicks(2);
		ekran(context, "gorsel-bm-q-darbe");
		kuklaTemizle();
		hazirla("bulut_maymunu", 0);
		kukla(1.5, 1);
		f5(context, true);
		yetenek(1);
		c.waitTicks(12);
		ekran(context, "gorsel-bm-w-kopya-f5");
		s.runCommand("tp @p -5 -60 3 -90 8");
		c.waitTicks(8);
		ekran(context, "gorsel-bm-w-kopya-yandan");
		s.runCommand("tp @p 0 -60 6 180 8");
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(10);
		ekran(context, "gorsel-bm-r-kasirga-kopya-f5");
		f5(context, false);
		kuklaTemizle();
		hazirla("bulut_maymunu", 0);
		kukla(0, 8);
		kukla(1.4, 8.5);
		yetenek(2);
		c.waitTicks(3);
		ekran(context, "gorsel-bm-e-bulut");
		kuklaTemizle();

		// Hilal Mızrak: Rüzgâr Şimşek Olur (kesik + saplama), Cüretkâr Hücum, Hilal Muhafız (F5) ve Meydan Okuma işareti
		hazirla("hilal_mizrak", 0);
		kukla(0, 3);
		kukla(0.3, 12);
		yetenek(1);
		c.waitTicks(3);
		ekran(context, "gorsel-hm-w-kesik");
		c.waitTicks(8);
		ekran(context, "gorsel-hm-w-saplama");
		c.waitTicks(3);
		ekran(context, "gorsel-hm-meydan");
		kuklaTemizle();
		hazirla("hilal_mizrak", 0);
		kukla(0, 9);
		yetenek(2);
		c.waitTicks(3);
		ekran(context, "gorsel-hm-e-hucum");
		kuklaTemizle();
		hazirla("hilal_mizrak", 10);
		kukla(2, 2);
		kukla(-2, 3);
		f5(context, true);
		yetenek(3);
		c.waitTicks(9);
		ekran(context, "gorsel-hm-r-hilal-f5");
		c.waitTicks(10);
		ekran(context, "gorsel-hm-r-koruma-f5");
		f5(context, false);
		kuklaTemizle();

		// Fırtına Ayısı: Gök Gürültüsü koşusu (F5), Çılgın Pençe, Gök Yaran (uyarı ve yıldırım), Fırtına Getiren (iniş, dönüşüm F5)
		hazirla("firtina_ayisi", 10);
		f5(context, true);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-fa-q-kosu-f5");
		f5(context, false);
		hazirla("firtina_ayisi", 0);
		kukla(0, 3);
		yetenek(1);
		c.waitTicks(8);
		ekran(context, "gorsel-fa-w-pence");
		kuklaTemizle();
		hazirla("firtina_ayisi", 11);
		kukla(0, 8);
		yetenek(2);
		c.waitTicks(20);
		ekran(context, "gorsel-fa-e-uyari");
		c.waitTicks(21);
		ekran(context, "gorsel-fa-e-yildirim");
		kuklaTemizle();
		hazirla("firtina_ayisi", 11);
		kukla(0, 8);
		yetenek(3);
		c.waitTicks(22);
		ekran(context, "gorsel-fa-r-inis");
		f5(context, true);
		c.waitTicks(10);
		ekran(context, "gorsel-fa-r-donusum-f5");
		f5(context, false);
		kuklaTemizle();
	}

	protected void saldir(int id) {
		s.runOnServer(sv -> {
			var st = AbilityManager.durum(oyuncu(sv)).statlar;
			if (st != null) st.sonrakiSaldiri = 0;
			com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), (net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity(id));
		});
	}

	/** Şerif Nişancı, Kör Keşiş, Kor Kız, Kara Melek görselleri (hedefler antrenman kuklası). */
	/** 8. parti: Buz Okçusu, Alev Lordu, Derin Dalgıç yetenek görselleri. */
	private void parti8Gorselleri(ClientGameTestContext context) {
		c.waitTicks(60);
		// Buz Okçusu: Ok Yağmuru konisi, Şahin, Kristal Ok (F5) ve isabeti
		hazirla("buz_okcusu", 0);
		kukla(0, 10);
		yetenek(1);
		c.waitTicks(3);
		ekran(context, "gorsel-bo-w-yagmur");
		c.waitTicks(10);
		ekran(context, "gorsel-bo-w-buz");
		kuklaTemizle();
		// Şahin ve kristal ok: atıştan sonra oyuncu yana alınır, uçan efekt yandan görünür
		hazirla("buz_okcusu", -5);
		yetenek(2);
		s.runCommand("tp @p 9 -59 8 90 -5");
		c.waitTicks(6);
		ekran(context, "gorsel-bo-e-sahin-yandan");
		hazirla("buz_okcusu", 0);
		kukla(0, 22);
		yetenek(3);
		s.runCommand("tp @p 9 -60 10 90 0");
		c.waitTicks(7);
		ekran(context, "gorsel-bo-r-ok-yandan");
		s.runCommand("tp @p 0 -60 0 0 0");
		f5(context, true);
		c.waitTicks(10);
		ekran(context, "gorsel-bo-r-donmus-f5");
		f5(context, false);
		kuklaTemizle();

		// Alev Lordu: Kavurma, Alev Sütunu uyarısı + sütun, yanma, Yangın, Alevler Fırtınası
		hazirla("alev_lordu", 0);
		kukla(0, 10);
		kukla(2.5, 11);
		yetenek(0);
		c.waitTicks(3);
		ekran(context, "gorsel-al-q-ates");
		c.waitTicks(6);
		ekran(context, "gorsel-al-yanma");
		hazirla("alev_lordu", 8);
		yetenek(1);
		c.waitTicks(6);
		ekran(context, "gorsel-al-w-uyari");
		c.waitTicks(8);
		ekran(context, "gorsel-al-w-sutun");
		hazirla("alev_lordu", 0);
		yetenek(2);
		c.waitTicks(2);
		ekran(context, "gorsel-al-e-yangin");
		hazirla("alev_lordu", 0);
		f5(context, true);
		yetenek(3);
		c.waitTicks(6);
		ekran(context, "gorsel-al-r-sekme-f5");
		c.waitTicks(30);
		ekran(context, "gorsel-al-halka-f5");
		f5(context, false);
		kuklaTemizle();

		// Derin Dalgıç: çapa, zincir çekişi, kalkan (F5), Girdap (F5), Derinlik Bombası (F5)
		hazirla("derin_dalgic", 0);
		kukla(0, 14);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-dd-q-capa");
		c.waitTicks(5);
		ekran(context, "gorsel-dd-q-zincir");
		kuklaTemizle();
		hazirla("derin_dalgic", 10);
		f5(context, true);
		yetenek(1);
		c.waitTicks(4);
		ekran(context, "gorsel-dd-w-kalkan-f5");
		kukla(0, 4);
		kukla(0, -8);
		yetenek(2);
		c.waitTicks(4);
		ekran(context, "gorsel-dd-e-girdap-f5");
		kuklaTemizle();
		hazirla("derin_dalgic", 0);
		kukla(0, 13);
		kukla(1.5, 6);
		yetenek(3);
		c.waitTicks(20);
		ekran(context, "gorsel-dd-r-dalga-f5");
		c.waitTicks(14);
		ekran(context, "gorsel-dd-r-patlama-f5");
		f5(context, false);
		kuklaTemizle();
	}

	private void parti7Gorselleri(ClientGameTestContext context) {
		c.waitTicks(60);
		// Şerif Nişancı: Barış Yapıcı mermisi, kapan, ağ, Kozunu Oyna nişanı (F5)
		hazirla("serif_nisanci", 5);
		kukla(0, 12);
		yetenek(0);
		c.waitTicks(15);
		ekran(context, "gorsel-sn-q-mermi");
		s.runCommand("tp @p 0 -60 0 0 25");
		c.waitTicks(2);
		yetenek(1);
		c.waitTicks(25);
		ekran(context, "gorsel-sn-w-kapan");
		s.runCommand("tp @p 0 -60 0 0 5");
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(3);
		ekran(context, "gorsel-sn-e-ag");
		kuklaTemizle();
		hazirla("serif_nisanci", 0);
		kukla(0, 16);
		f5(context, true);
		yetenek(3);
		c.waitTicks(12);
		ekran(context, "gorsel-sn-r-nisan-f5");
		c.waitTicks(10);
		ekran(context, "gorsel-sn-r-kursun-f5");
		f5(context, false);
		kuklaTemizle();

		// Kör Keşiş: Ses Dalgası + işaret, Koruma kalkanı, Fırtına, Ejder Öfkesi (F5)
		hazirla("kor_kesis", 5);
		kukla(0, 10);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-kk-q-dalga");
		c.waitTicks(8);
		ekran(context, "gorsel-kk-q-isaret");
		kuklaTemizle();
		hazirla("kor_kesis", 10);
		f5(context, true);
		yetenek(1);
		c.waitTicks(4);
		ekran(context, "gorsel-kk-w-kalkan-f5");
		kukla(0, 3);
		yetenek(2);
		c.waitTicks(3);
		ekran(context, "gorsel-kk-e-firtina-f5");
		kuklaTemizle();
		hazirla("kor_kesis", 10);
		kukla(0, 2.5);
		kukla(0.4, 9);
		f5(context, true);
		yetenek(3);
		c.waitTicks(5);
		ekran(context, "gorsel-kk-r-tekme-f5");
		c.waitTicks(8);
		ekran(context, "gorsel-kk-r-carpma-f5");
		f5(context, false);
		kuklaTemizle();

		// Kor Kız: Parçala, Yak konisi, Erimiş Kalkan (F5), Ateş Ayısı (F5)
		hazirla("kor_kiz", 0);
		kukla(0, 9);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-kz-q-ates");
		c.waitTicks(10);
		yetenek(1);
		c.waitTicks(5);
		ekran(context, "gorsel-kz-w-koni");
		f5(context, true);
		yetenek(2);
		c.waitTicks(5);
		ekran(context, "gorsel-kz-e-kalkan-f5");
		s.runCommand("tp @p 0 -60 0 0 12");
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(8);
		ekran(context, "gorsel-kz-r-inis-f5");
		c.waitTicks(30);
		ekran(context, "gorsel-kz-r-ayi-f5");
		f5(context, false);
		s.runCommand("kill @e[type=sampiyonlar:yoldas]");
		kuklaTemizle();

		// Kara Melek: Karanlık Bağ, Işkence Gölgesi, Kara Kalkan (F5), Ruh Prangaları (F5)
		hazirla("kara_melek", 0);
		kukla(0, 9);
		yetenek(0);
		c.waitTicks(6);
		ekran(context, "gorsel-km-q-bag");
		c.waitTicks(8);
		ekran(context, "gorsel-km-q-kok");
		s.runCommand("tp @p 0 -60 0 0 12");
		c.waitTicks(2);
		yetenek(1);
		c.waitTicks(20);
		ekran(context, "gorsel-km-w-havuz");
		kuklaTemizle();
		hazirla("kara_melek", 10);
		f5(context, true);
		yetenek(2);
		c.waitTicks(5);
		ekran(context, "gorsel-km-e-kalkan-f5");
		kukla(2, 4);
		kukla(-2, 5);
		yetenek(3);
		c.waitTicks(8);
		ekran(context, "gorsel-km-r-zincir-f5");
		c.waitTicks(55);
		ekran(context, "gorsel-km-r-sersem-f5");
		f5(context, false);
		kuklaTemizle();
	}

	private void parti9Gorselleri(ClientGameTestContext context) {
		c.waitTicks(40);
		// Sancak Prensi: mızrak, sancak (F5), Altın Kalkan (F5), Kıyamet halkası (F5)
		hazirla("sancak_prensi", 0);
		kukla(0, 8);
		yetenek(0);
		c.waitTicks(9);
		ekran(context, "gorsel-sp-q-mizrak");
		hazirla("sancak_prensi", 11);
		yetenek(2);
		c.waitTicks(4);
		ekran(context, "gorsel-sp-e-sancak-ucus");
		s.runCommand("tp @p -5 -60 2 -120 5");
		c.waitTicks(8);
		ekran(context, "gorsel-sp-e-sancak-yandan");
		hazirla("sancak_prensi", 10);
		f5(context, true);
		yetenek(1);
		c.waitTicks(4);
		ekran(context, "gorsel-sp-w-kalkan-f5");
		kuklaTemizle();
		hazirla("sancak_prensi", 0);
		kukla(0, 8);
		yetenek(3);
		c.waitTicks(14);
		ekran(context, "gorsel-sp-r-halka-f5");
		s.runCommand("tp @p -9 -58 8 -90 10");
		c.waitTicks(4);
		ekran(context, "gorsel-sp-r-halka-yandan");
		f5(context, false);
		s.runOnServer(com.kuzencraft.sampiyonlar.champion.GeciciDuvar::hepsiniTemizle);
		kuklaTemizle();

		// Kurmalı Bebek: top yanında (F5), Saldırı uçuşu, yerde top + Ahenksizlik, Şok Dalgası
		hazirla("kurmali_bebek", 0);
		f5(context, true);
		c.waitTicks(4);
		ekran(context, "gorsel-kur-top-bagli-f5");
		f5(context, false);
		kukla(0, 8);
		hazirla("kurmali_bebek", 11);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-kur-q-ucus");
		c.waitTicks(10);
		yetenek(1);
		c.waitTicks(4);
		ekran(context, "gorsel-kur-w-ahenk");
		yetenek(3);
		c.waitTicks(6);
		ekran(context, "gorsel-kur-r-hazirlik");
		c.waitTicks(6);
		ekran(context, "gorsel-kur-r-sok");
		kuklaTemizle();

		// Koca Yürek: Kış Isırığı, Kırılmaz (F5 ve önden), Buzul Yarığı
		hazirla("koca_yurek", 0);
		kukla(0, 10);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-ky-q-buz");
		c.waitTicks(6);
		ekran(context, "gorsel-ky-yigin");
		kuklaTemizle();
		hazirla("koca_yurek", 10);
		f5(context, true);
		yetenek(2);
		c.waitTicks(4);
		ekran(context, "gorsel-ky-e-kalkan-f5");
		context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		c.waitTicks(4);
		ekran(context, "gorsel-ky-e-kalkan-onden");
		f5(context, false);
		hazirla("koca_yurek", 5);
		kukla(0, 8);
		kukla(0.6, 14);
		yetenek(3);
		c.waitTicks(16);
		ekran(context, "gorsel-ky-r-yarik");
		c.waitTicks(16);
		ekran(context, "gorsel-ky-r-buz-alani");
		kuklaTemizle();
	}

	/** Parti 11: Denge Bekçisi, Ölümsüz Komutan, Küçük Çekiç. */
	private void parti11Gorselleri(ClientGameTestContext context) {
		c.waitTicks(40);
		// Denge Bekçisi: yerde kılıç (F5), geri uçan kılıç, Ruh Sığınağı (F5), Gölge Atılışı, Birlik Halinde kanalı (F5)
		hazirla("denge_bekcisi", 10);
		f5(context, true);
		c.waitTicks(4);
		ekran(context, "gorsel-db-kilic-f5");
		yetenek(1);
		c.waitTicks(10);
		ekran(context, "gorsel-db-w-siginak-f5");
		f5(context, false);
		hazirla("denge_bekcisi", 0);
		c.waitTicks(3);
		kukla(0, 6);
		s.runCommand("tp @p 0.5 -60 12 180 5");
		c.waitTicks(3);
		yetenek(0);
		c.waitTicks(3);
		ekran(context, "gorsel-db-q-kilic-ucus");
		kuklaTemizle();
		hazirla("denge_bekcisi", 5);
		kukla(0, 5);
		f5(context, true);
		yetenek(2);
		c.waitTicks(5);
		ekran(context, "gorsel-db-e-atilis-f5");
		f5(context, false);
		kuklaTemizle();
		hazirla("denge_bekcisi", 0);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Takimlar.katil(oyuncu(sv), com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI));
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(), oyuncu(sv).position().add(0, 0, 8), 180,
				com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI, false));
		c.waitTicks(2);
		f5(context, true);
		yetenek(3);
		c.waitTicks(30);
		ekran(context, "gorsel-db-r-kanal-f5");
		c.waitTicks(36);
		f5(context, false);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Takimlar.katil(oyuncu(sv), null));
		kuklaTemizle();

		// Ölümsüz Komutan: Kıyım yüklenirken ve inince, Ruh Ocağı (F5), Gözdağı Kükremesi, Durdurulamaz Saldırı (F5)
		hazirla("olumsuz_komutan", 5);
		kukla(0, 9);
		yetenek(0);
		c.waitTicks(25);
		ekran(context, "gorsel-ok-q-yuk");
		yetenek(0);
		c.waitTicks(3);
		ekran(context, "gorsel-ok-q-darbe");
		kuklaTemizle();
		hazirla("olumsuz_komutan", 10);
		f5(context, true);
		yetenek(1);
		c.waitTicks(6);
		ekran(context, "gorsel-ok-w-ocak-f5");
		f5(context, false);
		hazirla("olumsuz_komutan", 3);
		kukla(0, 10);
		yetenek(2);
		c.waitTicks(8);
		ekran(context, "gorsel-ok-e-kukreme");
		kuklaTemizle();
		hazirla("olumsuz_komutan", 10);
		f5(context, true);
		yetenek(3);
		c.waitTicks(20);
		ekran(context, "gorsel-ok-r-hucum-f5");
		yetenek(3);
		c.waitTicks(14);
		ekran(context, "gorsel-ok-r-yere-vurus-f5");
		f5(context, false);

		// Küçük Çekiç: kalkan fırlatma + yerdeki kalkan, Çekiç Şoku, Sarsılmaz Duruş (F5), Hüküm Çekici yükü ve dalgası
		hazirla("kucuk_cekic", 10);
		int k = kukla(0, 5);
		c.waitTicks(2);
		s.runOnServer(sv -> {
			var st = AbilityManager.durum(oyuncu(sv)).statlar;
			if (st != null) st.sonrakiSaldiri = 0;
			com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), (net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity(k));
		});
		c.waitTicks(2);
		ekran(context, "gorsel-kc-pasif-firlatma");
		c.waitTicks(24);
		ekran(context, "gorsel-kc-pasif-yerde");
		kuklaTemizle();
		hazirla("kucuk_cekic", 15);
		kukla(0, 6);
		yetenek(0);
		c.waitTicks(10);
		ekran(context, "gorsel-kc-q-catlak");
		c.waitTicks(15);
		ekran(context, "gorsel-kc-q-patlama");
		kuklaTemizle();
		hazirla("kucuk_cekic", 10);
		f5(context, true);
		yetenek(1);
		c.waitTicks(5);
		ekran(context, "gorsel-kc-w-durus-f5");
		hazirla("kucuk_cekic", 10);
		kukla(0, 10);
		yetenek(3);
		c.waitTicks(30);
		ekran(context, "gorsel-kc-r-yuk-f5");
		yetenek(3);
		c.waitTicks(4);
		ekran(context, "gorsel-kc-r-dalga-f5");
		f5(context, false);
		c.waitTicks(30);
		kuklaTemizle();
	}

	/** Parti 16: Buhar Golemi, Demir Boynuz, Sis Nişancısı, Nehir Oburu. */
	private void parti16Gorselleri(ClientGameTestContext context) {
		c.waitTicks(40);
		// Buhar Golemi: kanca uçuşu, çekiş (F5), Güç Yumruğu (F5), Aşırı Yük (F5), Statik Alan (F5)
		hazirla("buhar_golemi", 0);
		kukla(0, 12);
		yetenek(0);
		c.waitTicks(3);
		ekran(context, "gorsel-bg-q-kanca");
		f5(context, true);
		c.waitTicks(3);
		ekran(context, "gorsel-bg-q-cekis-f5");
		yetenek(2);
		yetenek(1);
		c.waitTicks(4);
		ekran(context, "gorsel-bg-e-w-f5");
		kuklaTemizle();
		hazirla("buhar_golemi", 0);
		kukla(0, 6);
		kukla(3, 4);
		f5(context, true);
		yetenek(3);
		c.waitTicks(4);
		ekran(context, "gorsel-bg-r-alan-f5");
		f5(context, false);
		kuklaTemizle();

		// Demir Boynuz: Ezme (F5), Kafa Atma (F5), Çiğneme (F5), Kırılmaz İrade (F5)
		hazirla("demir_boynuz", 0);
		kukla(0, 3);
		kukla(-2, 2);
		f5(context, true);
		yetenek(0);
		c.waitTicks(3);
		ekran(context, "gorsel-db-q-ezme-f5");
		kuklaTemizle();
		hazirla("demir_boynuz", 11);
		kukla(0, 8);
		f5(context, true);
		yetenek(1);
		c.waitTicks(5);
		ekran(context, "gorsel-db-w-kafa-f5");
		c.waitTicks(6);
		ekran(context, "gorsel-db-w-savurma-f5");
		kuklaTemizle();
		hazirla("demir_boynuz", 0);
		kukla(0, 2.5);
		f5(context, true);
		yetenek(2);
		yetenek(3);
		c.waitTicks(20);
		ekran(context, "gorsel-db-e-r-f5");
		f5(context, false);
		kuklaTemizle();

		// Sis Nişancısı: Delen Karanlık, Son Kucak (uçuş + yapışma), Kara Sis (F5), Şafak Gölgesi, hayalet (F5)
		hazirla("sis_nisancisi", 0);
		kukla(0, 8);
		yetenek(0);
		c.waitTicks(9);
		ekran(context, "gorsel-sn-q-isin");
		kuklaTemizle();
		hazirla("sis_nisancisi", 0);
		kukla(0, 10);
		yetenek(1);
		c.waitTicks(3);
		ekran(context, "gorsel-sn-w-ucus");
		c.waitTicks(8);
		ekran(context, "gorsel-sn-w-yapis");
		c.waitTicks(16);
		ekran(context, "gorsel-sn-w-kok");
		kuklaTemizle();
		hazirla("sis_nisancisi", 0);
		f5(context, true);
		yetenek(2);
		c.waitTicks(26);
		ekran(context, "gorsel-sn-e-sis-f5");
		f5(context, false);
		hazirla("sis_nisancisi", 0);
		kukla(0, 20);
		yetenek(3);
		c.waitTicks(22);
		ekran(context, "gorsel-sn-r-isin");
		f5(context, true);
		c.waitTicks(1);
		ekran(context, "gorsel-sn-r-isin-f5");
		kuklaTemizle();
		int olen = kukla(2, 4);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.stat.Hasar.yetenek(oyuncu(sv), (net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity(olen),
				5000, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK));
		c.waitTicks(10);
		ekran(context, "gorsel-sn-ruh-f5");
		f5(context, false);
		kuklaTemizle();

		// Nehir Oburu: Dil Kamçısı, Derinlere Dalış (hedef + iniş, F5), Kalın Deri (F5), Yutma (F5)
		hazirla("nehir_oburu", 0);
		kukla(0, 10);
		yetenek(0);
		c.waitTicks(2);
		ekran(context, "gorsel-no-q-dil");
		c.waitTicks(3);
		ekran(context, "gorsel-no-q-yigin");
		kuklaTemizle();
		hazirla("nehir_oburu", 11);
		kukla(0, 10);
		f5(context, true);
		yetenek(1);
		c.waitTicks(14);
		ekran(context, "gorsel-no-w-hedef-f5");
		c.waitTicks(15);
		ekran(context, "gorsel-no-w-inis-f5");
		kuklaTemizle();
		hazirla("nehir_oburu", 0);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.stat.Hasar.yetenek(net.fabricmc.fabric.api.entity.FakePlayer.get(sv.overworld()), oyuncu(sv),
				800, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.GERCEK));
		yetenek(2);
		c.waitTicks(4);
		ekran(context, "gorsel-no-e-kalkan-f5");
		int yem = kukla(0, 2);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.champions.NehirOburu.yiginAyarla(AbilityManager.durum(oyuncu(sv)),
				(net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity(yem), 3));
		c.waitTicks(3);
		ekran(context, "gorsel-no-yigin3-f5");
		yetenek(3);
		c.waitTicks(6);
		ekran(context, "gorsel-no-r-yutma-f5");
		c.waitTicks(60);
		f5(context, false);
		kuklaTemizle();
	}

	/** Parti 15: Korsan Kraliçe, Minik Topçu, Çifte Tabanca. */
	private void parti15Gorselleri(ClientGameTestContext context) {
		c.waitTicks(40);
		// Korsan Kraliçe: Çifte Atış (sekme), Salınım (F5), Yağmur Yağdır, Kurşun Zamanı (F5)
		hazirla("korsan_kralice", 0);
		kukla(0, 7);
		kukla(1, 11);
		yetenek(0);
		c.waitTicks(3);
		ekran(context, "gorsel-krk-q-kursun");
		c.waitTicks(4);
		ekran(context, "gorsel-krk-q-sekme");
		f5(context, true);
		yetenek(1);
		c.waitTicks(4);
		ekran(context, "gorsel-krk-w-salinim-f5");
		f5(context, false);
		hazirla("korsan_kralice", 11);
		yetenek(2);
		c.waitTicks(16);
		ekran(context, "gorsel-krk-e-yagmur");
		hazirla("korsan_kralice", 0);
		f5(context, true);
		yetenek(3);
		c.waitTicks(20);
		ekran(context, "gorsel-krk-r-dalgalar-f5");
		f5(context, false);
		c.waitTicks(50);
		kuklaTemizle();

		// Minik Topçu: Hızlı Ateş (F5), Roket Zıplayışı (F5), Patlayıcı Yük (bomba), Patlatıcı Atış (gülle + itme)
		hazirla("minik_topcu", 0);
		f5(context, true);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-mt-q-hizli-f5");
		hazirla("minik_topcu", 12);
		yetenek(1);
		c.waitTicks(9);
		ekran(context, "gorsel-mt-w-ucus-f5");
		c.waitTicks(10);
		ekran(context, "gorsel-mt-w-inis-f5");
		f5(context, false);
		hazirla("minik_topcu", 0);
		kukla(0, 7);
		yetenek(2);
		c.waitTicks(12);
		ekran(context, "gorsel-mt-e-bomba");
		c.waitTicks(80);
		ekran(context, "gorsel-mt-e-patlama");
		kuklaTemizle();
		hazirla("minik_topcu", 0);
		kukla(0, 7);
		yetenek(3);
		c.waitTicks(8);
		ekran(context, "gorsel-mt-r-gulle");
		c.waitTicks(5);
		ekran(context, "gorsel-mt-r-itme");
		kuklaTemizle();

		// Çifte Tabanca: Delici Işık, Ateşli Alev (artı), Amansız Takip (F5), Kıyım (F5)
		hazirla("cifte_tabanca", 0);
		kukla(0, 6);
		kukla(0.3, 12);
		yetenek(0);
		c.waitTicks(9);
		ekran(context, "gorsel-ct-q-isin");
		c.waitTicks(20);
		yetenek(1);
		c.waitTicks(11);
		ekran(context, "gorsel-ct-w-arti");
		kuklaTemizle();
		hazirla("cifte_tabanca", 10);
		f5(context, true);
		yetenek(2);
		c.waitTicks(3);
		ekran(context, "gorsel-ct-e-atilma-f5");
		hazirla("cifte_tabanca", 0);
		kukla(0, 9);
		yetenek(3);
		c.waitTicks(15);
		ekran(context, "gorsel-ct-r-kiyim-f5");
		f5(context, false);
		c.waitTicks(50);
		kuklaTemizle();
	}

	/** Parti 22: Hiçlik Kâhini (geçitler + dalga, haşereler F5, kehanet, pençe ışını + alan F5, Hiçlik Geçişi F5). */
	private void parti22Gorselleri(ClientGameTestContext context) {
		c.waitTicks(40);
		hazirla("bosluk_kahini", 0);
		kukla(0, 8);
		kukla(2, 5);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-bk-q-gecit");
		c.waitTicks(6);
		ekran(context, "gorsel-bk-q-dalga");
		yetenek(2);
		c.waitTicks(10);
		ekran(context, "gorsel-bk-e-kehanet");
		f5(context, true);
		yetenek(1);
		c.waitTicks(25);
		ekran(context, "gorsel-bk-w-haseler-f5");
		f5(context, false);
		hazirla("bosluk_kahini", 0);
		f5(context, true);
		yetenek(3);
		c.waitTicks(20);
		ekran(context, "gorsel-bk-r-pence-f5");
		f5(context, false);
		c.waitTicks(60);
		kuklaTemizle();
	}

	private void kuklaTemizle() {
		s.runOnServer(com.kuzencraft.sampiyonlar.champion.Kukla::temizle);
		c.waitTicks(3);
	}

	private void hazirla(String sampiyon, int egim) {
		s.runCommand("tp @p 0 -60 0 0 " + egim);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
		});
		c.waitTicks(5);
	}

	protected void temizle() {
		s.runCommand("kill @e[type=minecraft:zombie]");
		c.waitTicks(3);
	}

	private void zombi(double dx, double dz) {
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Zombie z = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
			z.snapTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180, 0);
			z.setNoAi(true);
			z.setPersistenceRequired();
			p.level().addFreshEntity(z);
		});
	}

	/** Parti 12: Kum Bilgesi, Doymaz Canavar, Deli Hekim. */
	private void parti12Gorselleri(ClientGameTestContext context) {
		// Kum Bilgesi: Emici Darbe hazır (F5), Soldurma, Ruh Ateşi, Kumların Öfkesi
		hazirla("kum_bilgesi", 10);
		f5(context, true);
		yetenek(0);
		c.waitTicks(4);
		ekran(context, "gorsel-kum-q-hazir-f5");
		f5(context, false);
		hazirla("kum_bilgesi", 8);
		kukla(0, 6);
		yetenek(1);
		c.waitTicks(4);
		ekran(context, "gorsel-kum-w-solma");
		kuklaTemizle();
		hazirla("kum_bilgesi", 18);
		kukla(0, 6);
		yetenek(2);
		c.waitTicks(16);
		ekran(context, "gorsel-kum-e-ruh-atesi");
		kuklaTemizle();
		hazirla("kum_bilgesi", 10);
		kukla(1, 4);
		f5(context, true);
		yetenek(3);
		c.waitTicks(10);
		ekran(context, "gorsel-kum-r-firtina-f5");
		f5(context, false);
		ekran(context, "gorsel-kum-r-firtina");
		kuklaTemizle();
		c.waitTicks(20);

		// Doymaz Canavar: Yarılma uyarısı + patlama, Vahşi Çığlık, Keskin Dikenler, Ziyafet
		hazirla("doymaz_canavar", 15);
		kukla(0, 6);
		yetenek(0);
		c.waitTicks(6);
		ekran(context, "gorsel-dc-q-uyari");
		c.waitTicks(10);
		ekran(context, "gorsel-dc-q-yarik");
		kuklaTemizle();
		hazirla("doymaz_canavar", 5);
		kukla(0, 6);
		yetenek(1);
		c.waitTicks(14);
		ekran(context, "gorsel-dc-w-ciglik");
		kuklaTemizle();
		hazirla("doymaz_canavar", 10);
		int k = kukla(0, 2.5);
		f5(context, true);
		yetenek(2);
		c.waitTicks(4);
		ekran(context, "gorsel-dc-e-hazir-f5");
		f5(context, false);
		s.runOnServer(sv -> {
			var st = AbilityManager.durum(oyuncu(sv)).statlar;
			st.sonrakiSaldiri = 0;
			com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), (net.minecraft.world.entity.LivingEntity) sv.overworld().getEntity(k));
		});
		c.waitTicks(5);
		ekran(context, "gorsel-dc-e-dikenler");
		yetenek(3);
		c.waitTicks(4);
		ekran(context, "gorsel-dc-r-ziyafet");
		kuklaTemizle();

		// Deli Hekim: Mikroplu Testere, Kalp Şoku, Azami Doz, pasif kabı
		hazirla("deli_hekim", 8);
		kukla(0, 12);
		yetenek(0);
		c.waitTicks(3);
		ekran(context, "gorsel-dh-q-testere");
		c.waitTicks(6);
		ekran(context, "gorsel-dh-q-isabet");
		kuklaTemizle();
		hazirla("deli_hekim", 25);
		kukla(2, 2);
		f5(context, true);
		yetenek(1);
		c.waitTicks(10);
		ekran(context, "gorsel-dh-w-sok-f5");
		f5(context, false);
		ekran(context, "gorsel-dh-w-sok");
		c.waitTicks(55);
		ekran(context, "gorsel-dh-w-patlama");
		kuklaTemizle();
		hazirla("deli_hekim", 10);
		f5(context, true);
		yetenek(3);
		c.waitTicks(10);
		ekran(context, "gorsel-dh-r-doz-f5");
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.champion.KitleKontrol.sersemlet(oyuncu(sv), 20));
		c.waitTicks(4);
		ekran(context, "gorsel-dh-pasif-savma-f5");
		f5(context, false);
		s.runCommand("tp @p 0 -60 0 0 12");
		c.waitTicks(4);
		ekran(context, "gorsel-dh-pasif-kap");
	}
}
