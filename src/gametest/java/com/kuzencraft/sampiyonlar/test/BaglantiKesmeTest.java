package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.HataKalkani;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.DusenBeden;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/**
 * Maçta bağlantısı kopan oyuncunun çıkış işleri (düşen beden, can oranı) sunucu iş parçacığında yapılmalı (kullanıcı,
 * 28 Kasım 2026: Moonrise'lı sunucuda "Cannot add entity off-main thread"; beden Netty ağ iş parçacığında dünyaya ekleniyordu,
 * çünkü {@code ServerPlayConnectionEvents.DISCONNECT} istemci bağlantıyı kapatınca ağ iş parçacığında gelir).
 * <p>Ayrılmış sunucuda (port 25594) gerçek bağlantı iki kez kesilip kurulur; her turda: oyuncu listeden düştüğü anda bedeni
 * sahadadır, beden sunucu iş parçacığında eklenmiştir, loga iş parçacığı hatası düşmemiştir, hata kalkanı boştur; geri
 * gelince maçtadır, bedeni kalkmıştır, can oranı korunmuştur ve bedenin yürüdüğü yerden devam eder.
 * <p>İki dedektör: vanilyada varlığın yanlış iş parçacığında eklenmesi sessizdir (varlık yükleme olayının iş parçacığına
 * bakılır); Moonrise ({@code -PekMod=...Moonrise...jar}) eklemeyi reddedip ERROR loglar (log yakalanır).
 * Moonrise'la koşarken {@code -Ptest}'e tek ayrılmış sunucu testi yaz: sunucu kapanınca Moonrise iş havuzunu kapatır,
 * aynı koşudaki ikinci sunucu açılamaz ("Queue is shutdown").
 * Uzun yürüyüş, ölüyken çıkış, seçimde düşme: YenidenBaglanmaTest.
 */
public class BaglantiKesmeTest extends TestTabani {
	/** Beden sunucu iş parçacığı dışında / içinde dünyaya eklendi (olay dinleyicisi kaldırılamaz: sayaçlar statik). */
	private static final AtomicInteger YANLIS = new AtomicInteger(), DOGRU = new AtomicInteger();
	private static boolean dinleniyor;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		Properties ayar = new Properties();
		ayar.setProperty("server-port", port(25594));
		ayar.setProperty("level-name", "sampiyonlar_test_baglanti_kesme");
		Minyonlar.dalgalarKapali = true;
		Dukkan.pasifAltinKapali = true;
		if (!dinleniyor) {
			dinleniyor = true;
			ServerEntityEvents.ENTITY_LOAD.register((varlik, level) -> {
				if (varlik instanceof DusenBeden) (level.getServer().isSameThread() ? DOGRU : YANLIS).incrementAndGet();
			});
		}
		LogYakalayici log = new LogYakalayici();
		var kok = (org.apache.logging.log4j.core.Logger) LogManager.getRootLogger();
		log.start();
		kok.addAppender(log);
		try (TestDedicatedServerContext sunucu = c.worldBuilder().createServer(ayar)) {
			s = sunucu;
			TestDedicatedServerConnection baglanti = sunucu.connect();
			baglanti.waitForChunksRender();
			sunucu.runCommand("time set noon");
			sunucu.runCommand("gamerule advance_time false");
			sunucu.runCommand("gamemode survival @a");
			sunucu.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			sunucu.runCommand("execute as @p run vadi katil mavi");
			String baslatHatasi = sunucu.computeOnServer(sv -> Mac.baslat(sv));
			c.waitTicks(5);
			sunucu.runOnServer(sv -> {
				String id = ChampionRegistry.get("kasif") != null ? "kasif" : ChampionRegistry.all().iterator().next().id();
				ModNetworking.sec(oyuncu(sv), id);
				Mac.kilitlendi(oyuncu(sv), id);
				Mac.secimSayaci(2);
			});
			int basladi = bekle(100, sv -> Mac.asama() == Mac.Asama.OYUN && Mac.mactaMi(oyuncu(sv)));
			c.runOnClient(mc -> mc.gui.setScreen(null));
			kontrol("mac basladi", String.valueOf(baslatHatasi), baslatHatasi == null && basladi >= 0);
			// Üsten uzakta, yarım canla: beden yürürken geri gelinsin (üssün fıskiyesi canı doldurmasın)
			sunucu.runOnServer(sv -> oyuncu(sv).teleportTo(40.5, -60, 40.5));
			c.waitTicks(10);
			sunucu.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F));
			c.waitTicks(5);
			UUID uuid = sunucu.computeOnServer(sv -> oyuncu(sv).getUUID());

			for (int tur = 1; tur <= 2; tur++) {
				String t = "tur " + tur + ": ";
				double[] once = sunucu.computeOnServer(sv -> {
					ServerPlayer p = oyuncu(sv);
					return new double[] {p.getHealth() / p.getMaxHealth(), Math.hypot(p.getX() - 0.5, p.getZ() - 0.5), HataKalkani.yakalanan};
				});
				YANLIS.set(0);
				DOGRU.set(0);
				log.satirlar.clear();

				baglanti.close();
				int cikti = bekle(200, sv -> sv.getPlayerList().getPlayers().isEmpty());
				// Oyuncu listeden düştüğü tick: bedeni çoktan sahada olmalı (çıkış işi oyuncu kaldırılmadan önce yapılır)
				double[] beden = sunucu.computeOnServer(sv -> {
					DusenBeden b = DusenBeden.bedeni(uuid);
					if (b == null) return new double[] {0, 0, -1};
					boolean takimda = b.getTeam() != null && Takimlar.MAVI.equals(b.getTeam().getName());
					return new double[] {1, takimda ? 1 : 0, Math.hypot(b.getX() - 0.5, b.getZ() - 0.5)};
				});
				kontrol(t + "oyuncu sunucudan cikti (tick)", cikti, cikti >= 0);
				kontrol(t + "cikar cikmaz bedeni sahada (takiminda)", beden[0] * 10 + beden[1], beden[0] == 1 && beden[1] == 1);
				c.waitTicks(20);
				int yanlis = YANLIS.get(), dogru = DOGRU.get();
				satir(t + "beden ekleme: sunucu is parcaciginda " + dogru + ", disinda " + yanlis + "; log: " + log.satirlar);
				kontrol(t + "beden sunucu is parcacigi disinda eklenmedi", yanlis, yanlis == 0);
				kontrol(t + "beden sunucu is parcaciginda bir kez eklendi", dogru, dogru == 1);
				kontrol(t + "loga is parcacigi hatasi dusmedi", log.satirlar.size(), log.satirlar.isEmpty());
				int kalkan = sunucu.computeOnServer(sv -> HataKalkani.yakalanan) - (int) once[2];
				kontrol(t + "cikis islerinde hata kalkanina dusen yok", kalkan, kalkan == 0);
				double yurudu = sunucu.computeOnServer(sv -> {
					DusenBeden b = DusenBeden.bedeni(uuid);
					return b == null ? -1 : Math.hypot(b.getX() - 0.5, b.getZ() - 0.5);
				});
				kontrol(t + "beden usse dogru yuruyor (use uzaklik)", yurudu, yurudu >= 0 && yurudu < once[1] - 1);

				baglanti = sunucu.connect();
				baglanti.waitForChunksRender();
				c.waitTicks(20);
				c.runOnClient(mc -> mc.gui.setScreen(null));
				double[] sonra = sunucu.computeOnServer(sv -> {
					ServerPlayer p = oyuncu(sv);
					boolean durumVar = AbilityManager.durum(p) != null && AbilityManager.durum(p).statlar != null;
					return new double[] {Mac.mactaMi(p) && durumVar ? 1 : 0, DusenBeden.bedeni(uuid) == null ? 1 : 0,
							p.getHealth() / p.getMaxHealth(), Math.hypot(p.getX() - 0.5, p.getZ() - 0.5)};
				});
				kontrol(t + "geri geldi: macta, bedeni kalkti", sonra[0] * 10 + sonra[1], sonra[0] == 1 && sonra[1] == 1);
				kontrol(t + "geri geldi: can orani korundu", sonra[2], sonra[2] > once[0] - 0.05 && sonra[2] < once[0] + 0.3);
				kontrol(t + "geri geldi: bedenin yurudugu yerden devam (use uzaklik)", sonra[3], sonra[3] <= yurudu + 0.5);
			}
			c.takeScreenshot("baglanti-kesme");
			sunucu.runOnServer(sv -> Mac.iptal(sv));
			c.waitTicks(5);
			baglanti.close();
		} finally {
			kok.removeAppender(log);
			log.stop();
		}
		bitir("Bağlantı kesme");
	}

	/** ERROR düzeyindeki iş parçacığı hatalarını toplar (Moonrise: "Thread failed main thread check: ... off-main thread"). */
	private static final class LogYakalayici extends AbstractAppender {
		final List<String> satirlar = new CopyOnWriteArrayList<>();

		LogYakalayici() {
			super("baglanti-kesme-testi", null, null, true, Property.EMPTY_ARRAY);
		}

		@Override
		public void append(LogEvent olay) {
			if (!olay.getLevel().isMoreSpecificThan(Level.ERROR)) return;
			String m = olay.getMessage().getFormattedMessage();
			String kucuk = m.toLowerCase(java.util.Locale.ROOT);
			if (kucuk.contains("thread check") || kucuk.contains("off-main") || kucuk.contains("off main"))
				satirlar.add("[" + olay.getThreadName() + "] " + (m.length() > 160 ? m.substring(0, 160) : m));
		}
	}
}
