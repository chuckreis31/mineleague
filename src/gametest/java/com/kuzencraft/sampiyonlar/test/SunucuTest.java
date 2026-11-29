package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Gozcu;
import com.kuzencraft.sampiyonlar.mac.GozcuParali;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.Vec3;

/**
 * Faz 1.5: Ayrılmış (dedicated) sunucu testi. Tek oyunculudan farkı: sunucu ve istemci gerçekten ayrı,
 * aradaki her şey ağ paketiyle gider. Sunucu tarafında istemci sınıfı yüklenirse sunucu hiç açılmaz.
 * Test sunucusu build/run/clientGameTest içinde, ayrı bir portta (25591) çalışır; başka sunuculara dokunmaz.
 */
@Katman(Katman.GECE)
public class SunucuTest extends TestTabani {
	public SunucuTest() {
		bicim = "%.1f";
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		Properties ayar = new Properties();
		ayar.setProperty("server-port", port(25591));
		ayar.setProperty("level-name", "sampiyonlar_test_sunucusu");
		ayar.setProperty("allow-flight", "false"); // kullanıcının sunucusu gibi (varsayılan)
		try (TestDedicatedServerContext s = c.worldBuilder().createServer(ayar);
				TestDedicatedServerConnection baglanti = s.connect()) {
			baglanti.waitForChunksRender();
			kontrol("sunucu modla acildi ve istemci baglandi", 1, true);
			s.runCommand("time set midnight");
			s.runCommand("gamerule advance_time false");
			s.runCommand("gamemode survival @a");
			s.runCommand("effect give @a minecraft:resistance infinite 255 true");
			s.runCommand("tp @a 0 -60 0 0 0");
			c.waitTicks(10);

			// Op olmayan oyuncu, sohbetten komutla şampiyon seçer (istemci → sunucu komut paketi)
			c.runOnClient(mc -> mc.player.connection.sendCommand("sampiyon sec kara_buyucu"));
			c.waitTicks(10);
			String sunucuda = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON));
			kontrol("komutla secim sunucuya ulasti", "kara_buyucu".equals(sunucuda) ? 1 : 0, "kara_buyucu".equals(sunucuda));

			// Seçim attachment'ı istemciye eşitlendi mi (skin bunu kullanır), HUD durumu geldi mi
			String istemcide = c.computeOnClient(mc -> mc.player.getAttached(Sampiyonlar.SECILI_SAMPIYON));
			kontrol("secim istemciye esitlendi (skin)", "kara_buyucu".equals(istemcide) ? 1 : 0, "kara_buyucu".equals(istemcide));
			String hud = c.computeOnClient(mc -> SampiyonlarClient.durum.sampiyon());
			kontrol("HUD durum paketi geldi", "kara_buyucu".equals(hud) ? 1 : 0, "kara_buyucu".equals(hud));

			// Zombi koy, gerçek tuşla (Z, göstergeli: bas-bırak) yeteneği at → sunucuda hasar ve bekleme
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Zombie z = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
				z.snapTo(p.getX(), p.getY(), p.getZ() + 6, 180, 0);
				z.setNoAi(true);
				z.setPersistenceRequired();
				p.level().addFreshEntity(z);
			});
			c.waitTicks(10);
			float onceki = can(s);
			c.getInput().holdKey(SampiyonlarClient.TUSLAR[0]);
			c.waitTicks(4);
			c.takeScreenshot("sunucu-gosterge");
			c.getInput().releaseKey(SampiyonlarClient.TUSLAR[0]);
			c.waitTicks(25);
			int bekleme = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).sayaclar[0]);
			kontrol("tusla atilan yetenek sunucuda calisti (bekleme)", bekleme, bekleme > 0);
			float sonra = can(s);
			kontrol("zombi hasar aldi", onceki - sonra, sonra < onceki);
			int istemciBekleme = c.computeOnClient(mc -> SampiyonlarClient.durum.sayaclar().get(0));
			kontrol("bekleme suresi HUD'a yansidi", istemciBekleme, istemciBekleme > 0);
			c.takeScreenshot("sunucu-sonra");

			tilkiHucumu(c, s);

			// Şampiyonu bırak
			c.runOnClient(mc -> mc.player.connection.sendCommand("sampiyon birak"));
			c.waitTicks(10);
			String birakti = c.computeOnClient(mc -> mc.player.getAttached(Sampiyonlar.SECILI_SAMPIYON));
			kontrol("birakma istemciye esitlendi", birakti == null ? 1 : 0, birakti == null);

			rodeo(c, s);
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Sunucu testleri başarısız: " + hatalar);
	}

	/**
	 * Tilki Büyücü R'si (3 atılma) ayrılmış sunucuda. Kullanıcı hatası: gecikmeli bağlantıda (VPN) atılmanın hareket
	 * paketleri tek tick'te topluca gelince (5'ten fazla) vanilla izin payını 10 bloğa indirip "moved too quickly" ile
	 * oyuncuyu atılmanın başına geri ışınlıyordu. Gecikmeyi, tek tick'te işlenen 10 paketlik bir yığınla (13,8 blok)
	 * taklit eder: atılma yokken vanilla geri çevirir (denetim çalışıyor), atılmadan sonra kabul edilir.
	 */
	private void tilkiHucumu(ClientGameTestContext c, TestDedicatedServerContext s) {
		s.runCommand("tp @a 0 -60 0 0 0");
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), "tilki_buyucu");
			AbilityManager.sayaclariSifirla(oyuncu(sv));
		});
		c.waitTicks(80); // önceki yeteneklerin hız payı bitsin
		double kontrolYol = paketYigini(s);
		kontrol("hiz denetimi: atilma yokken 13.8 blokluk paket yigini geri cevrildi (< 12)", kontrolYol, kontrolYol < 12);
		s.runCommand("tp @a 0 -60 0 0 0");
		c.waitTicks(20);

		double z0 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		for (int i = 0; i < 3; i++) {
			s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new com.kuzencraft.sampiyonlar.network.YetenekKullanPayload(3, 0, 0)));
			c.waitTicks(22); // LoL: atılmalar arası 1 sn
		}
		double z3 = s.computeOnServer(sv -> oyuncu(sv).getZ());
		c.waitTicks(20);
		double z3Sonra = s.computeOnServer(sv -> oyuncu(sv).getZ());
		double zIstemci = c.computeOnClient(mc -> mc.player.getZ());
		double menzil = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(500);
		kontrol("tilki R: 3 atilma (sunucuda > 2.5 x menzil)", z3 - z0, z3 - z0 > 2.5 * menzil);
		kontrol("tilki R: 20 tick sonra geri cekilmedi", Math.abs(z3Sonra - z3), Math.abs(z3Sonra - z3) < 1);
		kontrol("tilki R: istemci de son varista", Math.abs(zIstemci - z3Sonra), Math.abs(zIstemci - z3Sonra) < 1);
		// 3. atılmadan ~35 tick sonra gelen gecikmiş paket yığını: artık geri ışınlanmaz
		double atilmaYol = paketYigini(s);
		kontrol("hiz denetimi: atilmadan sonra gelen paket yigini kabul edildi (> 13)", atilmaYol, atilmaYol > 13);
		c.waitTicks(20);
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
	}

	/** Tek sunucu tick'inde 10 istemci tick'inin hareket paketleri (+z, 1,38 blok aralıklı: atılma hızı) işletir; sunucunun kabul ettiği yol. */
	private static double paketYigini(TestDedicatedServerContext s) {
		return s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Vec3 bas = p.position();
			for (int i = 1; i <= 10; i++) {
				// Her istemci tick'i "tick sonu" paketiyle biter (26.x: tick başına tek konum paketi)
				p.connection.handleClientTickEnd(net.minecraft.network.protocol.game.ServerboundClientTickEndPacket.INSTANCE);
				p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(
						bas.x, bas.y, bas.z + 1.38 * i, true, false));
			}
			return p.getZ() - bas.z;
		});
	}

	/**
	 * Paralı Gözcü'ye binip 12.5 sn sürmek (allow-flight=false ayrılmış sunucu). Eskiden binici sırtta yerden yüksekte
	 * durduğu için vanilla 80 tick sonra "Flying is not enabled on this server" diye atıyordu.
	 */
	private void rodeo(ClientGameTestContext c, TestDedicatedServerContext s) {
		boolean dalga = Minyonlar.dalgalarKapali, pasif = Dukkan.pasifAltinKapali;
		Minyonlar.dalgalarKapali = true;
		Dukkan.pasifAltinKapali = true;
		try {
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -45);
				n.kirmizi = new VadiNoktalari.Us(300.5, -60, 300.5, 135);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @a run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("rodeo: mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @a 20.5 -60 20.5 -90 0");
			c.waitTicks(10);
			boolean binildi = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				GozcuParali m = Gozcu.cagir(p);
				if (m == null) return false;
				m.snapTo(22.5, -60, 20.5, -90, 0);
				m.kosuTest(p, new Vec3(1, 0, 0));
				return true;
			});
			kontrol("rodeo: paralı Gozcu cagrildi ve binildi", binildi ? 1 : 0, binildi);
			double enYuksek = 0;
			int kosuTick = 0, enSayac = 0;
			boolean bagli = true;
			for (int i = 0; i < 15 * 4; i++) {
				c.waitTicks(5);
				bagli = s.computeOnServer(sv -> !sv.getPlayerList().getPlayers().isEmpty());
				if (!bagli) break;
				double[] d = s.computeOnServer(sv -> {
					GozcuParali m = Gozcu.parali();
					ServerPlayer p = oyuncu(sv);
					return new double[] {m != null && m.sirtta(p) ? 1 : 0, p.getY() - (m == null ? p.getY() : m.getY())};
				});
				if (d[0] == 1) {
					kosuTick += 5;
					enSayac = Math.max(enSayac, s.computeOnServer(sv -> havaSayaci(oyuncu(sv))));
				}
				enYuksek = Math.max(enYuksek, d[1]);
				if (i == 8 && d[0] == 1) {
					// Ayrılmış sunucuda (gerçek ağ) sürüş akıcılığı: istemcide yolcu, ardışık tick'lerde göz konumu sıçramaz
					java.util.List<double[]> kamera = new java.util.ArrayList<>();
					for (int j = 0; j < 20; j++) {
						c.waitTicks(1);
						kamera.add(c.computeOnClient(mc -> new double[] {mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(),
								mc.player.getVehicle() instanceof GozcuParali ? 1 : 0}));
					}
					kosuTick += 20;
					double en = 0;
					boolean yolcu = true;
					for (int j = 2; j < kamera.size(); j++) {
						double[] a0 = kamera.get(j - 2), b0 = kamera.get(j - 1), d0 = kamera.get(j);
						double ax = (d0[0] - b0[0]) - (b0[0] - a0[0]), ay = (d0[1] - b0[1]) - (b0[1] - a0[1]), az = (d0[2] - b0[2]) - (b0[2] - a0[2]);
						en = Math.max(en, Math.sqrt(ax * ax + ay * ay + az * az));
						yolcu &= d0[3] == 1;
					}
					double yol = Math.hypot(kamera.getLast()[0] - kamera.getFirst()[0], kamera.getLast()[2] - kamera.getFirst()[2]);
					System.out.println(String.format(java.util.Locale.ROOT, "[SUNUCU] rodeo kamera: yolcu=%s yol=%.2f en sarsinti=%.3f", yolcu, yol, en));
					kontrol("rodeo: istemcide binici Gozcu'nun yolcusu", yolcu ? 1 : 0, yolcu);
					kontrol("rodeo: ayrilmis sunucuda surus kamerasi titremez (< 0.08 blok/tick2)", en, yol > 1 && en < 0.08);
				}
				if (i == 20) {
					c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
					c.waitTicks(2);
					c.takeScreenshot("sunucu-rodeo");
					c.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
				}
				if (i > 4 && d[0] == 0) break;
			}
			System.out.println("[SUNUCU] rodeo: sirtta " + kosuTick + " tick, binici en cok " + String.format("%.2f", enYuksek)
					+ " blok yukarida, havada kalma sayaci en cok " + enSayac);
			kontrol("rodeo: surus boyunca havada kalma sayaci 80'e varmadi", enSayac, bagli && enSayac < 80);
			kontrol("rodeo: binici sirtta 4 sn'den (80 tick) uzun surdu", kosuTick, kosuTick > 100);
			c.waitTicks(40);
			boolean sonra = bagli && s.computeOnServer(sv -> !sv.getPlayerList().getPlayers().isEmpty());
			boolean istemci = c.computeOnClient(mc -> mc.getConnection() != null && mc.player != null);
			kontrol("rodeo: oyuncu sunucudan atilmadi (flying kick yok)", sonra && istemci ? 1 : 0, sonra && istemci);
			c.takeScreenshot("sunucu-rodeo-sonra");

			// İstisna yalnızca sürüşte: binmeyen havadaki oyuncuda vanilla sayacı işlemeye devam eder. Yerçekimi 0 → eşik sonsuz
			// (atılmaz) ama sayaç her tick 1 artmalı. Sunucudaki "altında zemin var" bayrağı yalnızca dikey harekette tazelendiği
			// için küçük bir sunucu hareketiyle tazelenir; sonra vanilla işleyicisine konumsuz bir durum paketi verilir.
			s.runOnServer(sv -> oyuncu(sv).getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY).setBaseValue(0));
			c.waitTicks(3);
			s.runOnServer(sv -> oyuncu(sv).connection.teleport(40.5, -50, 40.5, 0, 0));
			c.waitTicks(10);
			int normal = 0;
			for (int i = 0; i < 12; i++) {
				s.runOnServer(sv -> {
					ServerPlayer p = oyuncu(sv);
					p.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(0, 1.0E-3, 0));
					p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.StatusOnly(false, false));
				});
				c.waitTicks(5);
				normal = Math.max(normal, s.computeOnServer(sv -> havaSayaci(oyuncu(sv))));
			}
			System.out.println("[SUNUCU] normal oyuncu havada kalma sayaci en cok " + normal);
			s.runOnServer(sv -> oyuncu(sv).getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY).setBaseValue(0.08));
			s.runCommand("tp @a 40.5 -60 40.5");
			c.waitTicks(20);
			kontrol("normal oyuncu hala denetleniyor: havada 60 tick, sayac 40+", normal, normal >= 40);
		} finally {
			s.runOnServer(Mac::iptal);
			Minyonlar.dalgalarKapali = dalga;
			Dukkan.pasifAltinKapali = pasif;
		}
	}

	/** Vanilla'nın havada kalma sayacı (ServerGamePacketListenerImpl.aboveGroundTickCount; 80'i geçince atar). */
	private static int havaSayaci(ServerPlayer p) {
		try {
			var f = net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredField("aboveGroundTickCount");
			f.setAccessible(true);
			return f.getInt(p.connection);
		} catch (ReflectiveOperationException e) {
			return -1;
		}
	}

	private static float can(TestDedicatedServerContext s) {
		return s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			return p.level().getEntitiesOfClass(Zombie.class, p.getBoundingBox().inflate(20)).stream()
					.map(Zombie::getHealth).findFirst().orElse(-1F);
		});
	}
}
