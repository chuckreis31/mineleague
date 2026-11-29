package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.BuyuKalkani;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.KaraMelek;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Kara Melek oyun içi hataları (0.36.0 sonrası):
 * <ul>
 *   <li>W (Işkence Gölgesi): her hasar tıkı vanilla geri tepmesiyle hedefi zıplatıyordu. Hedef yerinden oynamamalı.
 *       Kuklanın geri tepme direnci gerçek oyuncu gibi 0 yapılır (yoksa hata görünmez).</li>
 *   <li>E (Kara Kalkan): kalkanlı hedefi Zincir Bekçisi'nin kancası çekiyordu. Kalkan kırılana kadar bütün kitle kontroller
 *       ve zorla yer değiştirmeler işlemez; kırılınca yeniden işler.</li>
 *   <li>R (Ruh Prangaları): zincir yeşil-mor (ekran görüntüsü).</li>
 * </ul>
 */
@Katman(Katman.HIZLI)
public class KaraMelekTest extends TestTabani {
	public KaraMelekTest() {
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
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));

			wZiplatmaz();
			eBagisiklik();
			rZincir();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Kara Melek testleri başarısız: " + hatalar);
	}

	// --- W: hasar tıkları hedefi zıplatmaz ---------------------------------------------------------------------------

	private void wZiplatmaz() {
		hazirla("kara_melek", 11);
		int w = kukla(0, 8);
		// Gerçek oyuncunun geri tepme direnci 0: hata ancak böyle görünür
		s.runOnServer(sv -> kuklaVarlik(sv, w).getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0));
		c.waitTicks(5);
		Vec3 bas = s.computeOnServer(sv -> kuklaVarlik(sv, w).position());
		yetenek(1);
		double maksYukselme = 0, maksYatay = 0, maksDikeyHiz = 0;
		for (int i = 0; i < 115; i++) {
			c.waitTicks(1);
			double[] o = s.computeOnServer(sv -> {
				LivingEntity k = kuklaVarlik(sv, w);
				return new double[] {k.getY(), k.getX(), k.getZ(), k.getDeltaMovement().y};
			});
			maksYukselme = Math.max(maksYukselme, o[0] - bas.y);
			maksYatay = Math.max(maksYatay, Math.hypot(o[1] - bas.x, o[2] - bas.z));
			maksDikeyHiz = Math.max(maksDikeyHiz, o[3]);
		}
		float hasar = kayip(w);
		kontrol("KM W: havuz hasar verdi (410,60)", hasar, Math.abs(hasar - 410.6) < 1);
		kontrol("KM W: hedef zıplamadı (en çok yükselme)", maksYukselme, maksYukselme < 0.05);
		kontrol("KM W: hedefin dikey hızı artmadı", maksDikeyHiz, maksDikeyHiz < 0.05);
		kontrol("KM W: hedef itilmedi (yatay kayma)", maksYatay, maksYatay < 0.05);
		temizle();
	}

	// --- E: Kara Kalkan bütün kitle kontrollere bağışıklık verir --------------------------------------------------------

	private void eBagisiklik() {
		hazirla("kara_melek", 0);
		int k = dostKukla(0, 6);
		c.waitTicks(2);
		yetenek(2);
		c.waitTicks(2);
		boolean kalkanli = s.computeOnServer(sv -> BuyuKalkani.aktif(kuklaVarlik(sv, k)));
		kontrol("KM E: dosta kalkan verildi", kalkanli ? 1 : 0, kalkanli);

		// Bekçi olup takım değiştir: kalkanlı kukla artık düşman
		sec("zincir_bekcisi");
		s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.KIRMIZI));
		c.waitTicks(2);
		double z0 = z(k);
		yetenek(0);
		boolean sersem = false;
		for (int i = 0; i < 20; i++) {
			c.waitTicks(1);
			sersem |= s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, k)));
		}
		double z1 = z(k);
		boolean hasarAldi = s.computeOnServer(sv -> BuyuKalkani.kalan(kuklaVarlik(sv, k)) < 319);
		kontrol("KM E + ZB Q: kanca kalkana isabet etti (büyü emildi)", hasarAldi ? 1 : 0, hasarAldi);
		kontrol("KM E + ZB Q: kalkanlı hedef çekilmedi (z farkı)", z0 - z1, Math.abs(z1 - z0) < 0.05);
		kontrol("KM E + ZB Q: kalkanlı hedef sersemlemedi", sersem ? 1 : 0, !sersem);

		// Bütün kitle kontroller ve zorla yer değiştirmeler: hiçbiri işlemez
		double[] cc = s.computeOnServer(sv -> {
			LivingEntity e = kuklaVarlik(sv, k);
			Vec3 uzak = e.position().add(0, 0, -10);
			e.setDeltaMovement(Vec3.ZERO);
			Hareket.cek(e, uzak, 1.0);
			double cek = e.getDeltaMovement().length();
			e.setDeltaMovement(Vec3.ZERO);
			Hareket.it(e, uzak, 1.0);
			double it = e.getDeltaMovement().length();
			boolean surukle = Hareket.surukle(e, uzak, 1.0, 20, null, null) || Hareket.atiliyorMu(e);
			KitleKontrol.sersemlet(e, 40);
			KitleKontrol.kokle(e, 40);
			KitleKontrol.yavaslat(e, 40, 0.5);
			KitleKontrol.sustur(e, 40);
			KitleKontrol.havayaKaldir(e, 20, 1.0);
			KitleKontrol.korkut(e, oyuncu(sv), 40);
			KitleKontrol.buyule(e, oyuncu(sv), 40);
			double hava = e.getDeltaMovement().length();
			boolean herhangi = KitleKontrol.sersemMi(e) || KitleKontrol.kokluMu(e) || KitleKontrol.yavaslamaOrani(e) > 0
					|| KitleKontrol.susturulduMu(e) || KitleKontrol.havadaMi(e) || KitleKontrol.korkuMu(e) || KitleKontrol.buyuluMu(e);
			return new double[] {cek, it, surukle ? 1 : 0, hava, herhangi ? 1 : 0};
		});
		kontrol("KM E: Hareket.cek işlemedi (hız)", cc[0], cc[0] < 0.01);
		kontrol("KM E: Hareket.it işlemedi (hız)", cc[1], cc[1] < 0.01);
		kontrol("KM E: Hareket.surukle işlemedi", cc[2], cc[2] == 0);
		kontrol("KM E: havaya kaldırma işlemedi (hız)", cc[3], cc[3] < 0.01);
		kontrol("KM E: sersem/kök/yavaş/susturma/hava/korku/büyü yok", cc[4], cc[4] == 0);

		// Kalkan büyü hasarıyla kırılınca kitle kontrol yeniden işler
		boolean kirildi = s.computeOnServer(sv -> {
			LivingEntity e = kuklaVarlik(sv, k);
			// Kancadan sonra kalkanda ~20 kaldı: 40 büyü kırar, kukla canlı kalır
			Hasar.yetenek(oyuncu(sv), e, 40, Hasar.Tur.BUYU);
			return !BuyuKalkani.aktif(e) && e.isAlive();
		});
		kontrol("KM E: kalkan büyü hasarıyla kırıldı (kukla canlı)", kirildi ? 1 : 0, kirildi);
		// İlk kancanın ikinci basış penceresi (1,5 sn) kapansın; yoksa Q yeni kanca değil hedefe atılma olur
		c.waitTicks(35);
		sec("zincir_bekcisi");
		double z2 = z(k);
		yetenek(0);
		boolean sersem2 = false;
		for (int i = 0; i < 20; i++) {
			c.waitTicks(1);
			sersem2 |= s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, k)));
		}
		double z3 = z(k);
		kontrol("KM E kırık + ZB Q: hedef çekildi (z farkı)", z2 - z3, z2 - z3 > 1);
		kontrol("KM E kırık + ZB Q: hedef sersemledi", sersem2 ? 1 : 0, sersem2);
		s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
		temizle();
	}

	// --- R: yeşil-mor zincir --------------------------------------------------------------------------------------------

	private void rZincir() {
		hazirla("kara_melek", 0);
		kukla(2.5, 5);
		kukla(-2.5, 5);
		c.waitTicks(2);
		yetenek(3);
		c.waitTicks(5);
		int zincir = s.computeOnServer(sv -> KaraMelek.zincirSayisi(durum(sv)));
		kontrol("KM R: iki zincir", zincir, zincir == 2);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("karamelek-r-zincir");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		c.waitTicks(1);
		c.takeScreenshot("karamelek-r-zincir-goz");
		temizle();
	}

	// --- Yardımcılar ---------------------------------------------------------------------------------------------------

	private void hazirla(String sampiyon, int egim) {
		s.runCommand("tp @p 0.5 -60 0.5 0 " + egim);
		sec(sampiyon);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
	}

	private void sec(String sampiyon) {
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			oyuncu(sv).removeAllEffects();
			Statlar st = durum(sv).statlar;
			if (st != null) {
				st.mana = st.maxMana();
				st.sonrakiSaldiri = 0;
			}
		});
		c.waitTicks(3);
	}

	private double z(int id) {
		return s.computeOnServer(sv -> kuklaVarlik(sv, id).getZ());
	}
}
