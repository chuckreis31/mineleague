package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Testlerin ortak tabanı (T2): eskiden 60+ testte kopyalanan yardımcılar. Testin kendisi yine {@code runTest}'i yazar;
 * dünyayı açınca {@link #c} ve {@link #s}'i doldurur (ya da {@link #dunyaHazirla}), ölçümleri {@link #kontrol} ile bildirir,
 * sonda {@link #bitir} (ya da kendi {@code throw}'u).
 *
 * <pre>{@code
 * public class OrnekTest extends TestTabani {
 *     public void runTest(ClientGameTestContext context) {
 *         c = context;
 *         try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
 *             dunyaHazirla(dunya);
 *             hazirla("gece_avcisi");
 *             int k = kukla(0, 5);
 *             yetenek(0);
 *             bekle(20, sv -> kayip(sv, k) > 0);
 *             kontrol("Q hasar", kayip(k), kayip(k) > 0);
 *         }
 *         bitir("Örnek");
 *     }
 * }
 * }</pre>
 *
 * Log satırları {@code [ETIKET] ad: ölçüm -> TAMAM/HATA}; etiket varsayılan olarak sınıf adının büyük harfi ("Test"siz:
 * {@code Parti16Test} → {@code PARTI16}), ekran görüntüsü öneki küçük harfi ({@code parti16-}). Bir yardımcı testte farklı
 * davranacaksa testte {@code protected} olarak yeniden yaz (override). Testin açıp kapattığı statik kanca için
 * {@code finally} gerekmez: koşucu her testten önce sıfırlar ({@link TestSifirla}).
 */
public abstract class TestTabani implements FabricClientGameTest {
	protected final List<String> hatalar = new ArrayList<>();
	protected ClientGameTestContext c;
	protected TestServerContext s;
	/** Log öneki (köşeli parantezsiz). */
	protected String etiket;
	/** {@link #kontrol(String, double, boolean)} sayı biçimi. */
	protected String bicim = "%.2f";
	/** {@link #f5Ekran} dosya adı öneki. */
	protected String ekranOnEki;

	protected TestTabani() {
		String ad = getClass().getSimpleName();
		if (ad.endsWith("Test")) ad = ad.substring(0, ad.length() - 4);
		etiket = ad.toUpperCase(Locale.ROOT);
		ekranOnEki = ad.toLowerCase(Locale.ROOT) + "-";
	}

	protected TestTabani(String etiket) {
		this();
		this.etiket = etiket;
	}

	// --- Ölçüm ---------------------------------------------------------------------------------------------------------

	/** Ölçümü özet tablosuna sayar, log'a yazar; tutmazsa {@link #hatalar}'a ekler. */
	protected void kontrol(String ad, double olcum, boolean tamam) {
		TumTestler.olcum(tamam);
		System.out.println("[" + etiket + "] " + ad + ": " + String.format(bicim, olcum) + " -> " + (tamam ? "TAMAM" : "HATA"));
		if (!tamam) hatalar.add(ad + " = " + olcum);
	}

	/** Sayı olmayan ölçüm (metin, konum...). */
	protected void kontrol(String ad, Object deger, boolean tamam) {
		TumTestler.olcum(tamam);
		satir(ad + ": " + deger + " -> " + (tamam ? "TAMAM" : "HATA"));
		if (!tamam) hatalar.add(ad + " = " + deger);
	}

	/** {@code [ETIKET] metin} log satırı. */
	protected void satir(String metin) {
		System.out.println("[" + etiket + "] " + metin);
	}

	/** Hata varsa testi düşürür. */
	protected void bitir(String baslik) {
		if (!hatalar.isEmpty()) throw new AssertionError(baslik + " testleri başarısız: " + hatalar);
	}

	// --- Dünya / bekleme -----------------------------------------------------------------------------------------------

	/** Parçalar çizilince {@link #s}'i doldurur; hayatta kalma, öğlen, zaman durur (testlerin çoğunun başı). */
	protected void dunyaHazirla(TestSingleplayerContext dunya) {
		dunya.getConnection().waitForChunksRender();
		s = dunya.getServer();
		s.runCommand("gamemode survival @a");
		s.runCommand("time set noon");
		s.runCommand("gamerule advance_time false");
	}

	/**
	 * Koşul sunucuda doğru olana dek tick tick bekler (sabit {@code waitTicks} yerine: kararsız ölçüm olmasın).
	 * @return beklenen tick; koşul {@code sinir} tick'te gelmediyse -1
	 */
	protected int bekle(int sinir, Predicate<MinecraftServer> kosul) {
		for (int t = 0; t <= sinir; t++) {
			if (s.computeOnServer(kosul::test)) return t;
			c.waitTick();
		}
		return -1;
	}

	/**
	 * Ayrılmış sunucu testinin portu ({@code server-port}): {@code tercih} boşsa o (testlerin 25591-25599 arası kendi
	 * portu), doluysa işletim sisteminin verdiği boş bir port (F7: başka bir worktree'nin testi ya da başka bir program
	 * aynı portu tutuyorsa sunucu açılamıyordu). İstemci bağlanırken portu sunucudan okur ({@code connect}).
	 */
	protected static String port(int tercih) {
		try (java.net.ServerSocket dene = new java.net.ServerSocket(tercih)) {
			return Integer.toString(tercih);
		} catch (java.io.IOException dolu) {
			try (java.net.ServerSocket bos = new java.net.ServerSocket(0)) {
				System.out.println("[TESTLER] port " + tercih + " dolu, " + bos.getLocalPort() + " kullanılıyor");
				return Integer.toString(bos.getLocalPort());
			} catch (java.io.IOException e) {
				return Integer.toString(tercih);
			}
		}
	}

	// --- Oyuncu --------------------------------------------------------------------------------------------------------

	/** Gerçek oyuncu (botlar ve sahte oyuncular sayılmaz; yoksa ilk oyuncu). */
	/**
	 * Gerçek test oyuncusunun adı (komut seçicisi yerine). Botlu maçta {@code @p} kullanma: sunucu konsolunun {@code @p}'si
	 * komut konumuna en yakın oyuncudur, bot da olabilir (bot ışınlanır, koridorundan kopar; BotTest böyle düşmüştü).
	 */
	protected static String gercekAd(TestServerContext sunucu) {
		return sunucu.computeOnServer(x -> oyuncu(x).getScoreboardName());
	}

	protected static ServerPlayer oyuncu(MinecraftServer sv) {
		List<ServerPlayer> l = sv.getPlayerList().getPlayers();
		for (ServerPlayer p : l) {
			if (!(p instanceof net.fabricmc.fabric.api.entity.FakePlayer)) return p;
		}
		return l.getFirst();
	}

	protected static PlayerState durum(MinecraftServer sv) {
		return AbilityManager.durum(oyuncu(sv));
	}

	protected static Statlar st(MinecraftServer sv) {
		return durum(sv).statlar;
	}

	/**
	 * Oyuncuyu (0.5, -60, 0.5)'e güneye bakar koyar, şampiyonu seçer; beklemeler, etkiler, mana, saldırı sırası ve can
	 * sıfırlanır.
	 */
	protected void hazirla(String sampiyon) {
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), sampiyon);
			AbilityManager.sayaclariSifirla(oyuncu(sv));
			oyuncu(sv).removeAllEffects();
			Statlar st = st(sv);
			if (st != null) {
				st.mana = st.maxMana();
				st.sonrakiSaldiri = 0;
			}
		});
		c.waitTicks(3);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
	}

	/** Yetenek tuşu (0 Q, 1 W, 2 E, 3 R) sunucuda, hedefsiz. */
	protected void yetenek(int slot) {
		s.runOnServer(sv -> AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(slot, 0, 0)));
	}

	/** Saldırı sırasını sıfırlayıp kuklaya normal vuruş. */
	protected void saldir(int id) {
		s.runOnServer(sv -> {
			st(sv).sonrakiSaldiri = 0;
			OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, id));
		});
	}

	/**
	 * Sahte oyuncuyu (dünyaya eklenmemiş {@code FakePlayer}) süren maçın kadrosuna takımıyla yazar. Maç kuruluyken kadro dışı
	 * oyuncu maçın birimlerine (kadro, minyon, yapı...) karışamaz ve onlardan etkilenmez ({@code mac.Izleyiciler}): maç içinde
	 * sahte rakiple ölçen test onu önce kadroya alır. {@code FakePlayer}'ın takımı her zaman null'dır: kapı onu maç kaydıyla
	 * kadroda sayar (takım yine yazılır, Bot gibi takımı okunabilen sahte oyuncular için). {@code takim} null = çıkarır.
	 */
	protected static void kadroya(ServerPlayer f, String takim) {
		Takimlar.katil(f, takim);
		com.kuzencraft.sampiyonlar.mac.Mac.testSatiri(f.getUUID(), takim, f.getScoreboardName(), "");
	}

	// --- Kukla ---------------------------------------------------------------------------------------------------------

	/** Oyuncuya göre (dx, dz) noktasına düşman (kırmızı) kukla. @return varlık kimliği */
	protected int kukla(double dx, double dz) {
		return s.computeOnServer(sv -> Kukla.koy(sv.overworld(), oyuncu(sv).position().add(dx, 0, dz), 180, Takimlar.KIRMIZI, false).getId());
	}

	/** Oyuncuya göre (dx, dz) noktasına dost (mavi) kukla. */
	protected int dostKukla(double dx, double dz) {
		return s.computeOnServer(sv -> Kukla.koy(sv.overworld(), oyuncu(sv).position().add(dx, 0, dz), 180, Takimlar.MAVI, true).getId());
	}

	protected static LivingEntity kuklaVarlik(MinecraftServer sv, int id) {
		return (LivingEntity) sv.overworld().getEntity(id);
	}

	/** Kuklanın kaybettiği can (kukla yoksa -1). */
	protected float kayip(int id) {
		return s.computeOnServer(sv -> kayip(sv, id));
	}

	protected static float kayip(MinecraftServer sv, int id) {
		return sv.overworld().getEntity(id) instanceof Kukla k ? k.getMaxHealth() - k.getHealth() : -1F;
	}

	/** Bütün kuklalar kalkar. */
	protected void temizle() {
		s.runOnServer(Kukla::temizle);
		c.waitTicks(2);
	}

	// --- Ekran ---------------------------------------------------------------------------------------------------------

	/** Üçüncü şahıs (F5) ekran görüntüsü, sohbet temiz; sonra birinci şahsa döner. */
	protected void f5Ekran(String ad) {
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(2);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot(ekranOnEki + ad);
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}
}
