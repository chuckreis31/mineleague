package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.HataKalkani;
import com.kuzencraft.sampiyonlar.champion.HedefliAtis;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.OlumIsareti;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.champion.champions.Kasif;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Runler;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Teslim;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Sağlamlık (Ar-Ge 8, İ1): bilerek hata atan sahte şampiyon sunucuyu düşürmüyor (log + o oyuncunun yetenek durumu sıfırlanır),
 * ölü (izleyici) oyuncunun şampiyon tick'i çalışmıyor, maç bittikten sonraki BİTTİ penceresinde ölüm yok, ikinci maçta nexus
 * uyarısı sıfır, 350'lik eşya 245'e satılıyor, İngilizce şampiyon adları "The" ile başlamıyor, temizlenen bot bot sayılıyor.
 * Ar-Ge 9 (Ç3, Ç5, Ç6): ortak yardımcıların geri çağrısında (atılma varışı, kanal bitişi, gecikmeli iş, hedefli atış, ölüm
 * işareti, uçan normal vuruşun isabeti) atılan hata maçı düşürmüyor; ölen oyuncunun kanalı/atılması/işleri kesiliyor ve
 * {@code Champion.olunce} çağrılıyor; sonlu olmayan (NaN) hasar, kalkan ve iyileştirme işlenmiyor.
 */
public class SaglamlikTest extends TestTabani {

	/** Sahte şampiyon: bayrak açıkken tick/kullan/alan hata atar. */
	static final class Hatali extends Champion {
		static volatile boolean tickPatla, kullanPatla;
		static volatile int olunceSayisi;

		static final class Veri {
			int tick;
		}

		Hatali() {
			super("saglamlik_hatali", "Hatalı");
		}

		@Override
		public String[] yetenekAdlari() {
			return new String[] {"A", "B", "C", "D"};
		}

		@Override
		public String rol() {
			return "test";
		}

		@Override
		public String[] yetenekAciklamalari() {
			return new String[] {"", "", "", ""};
		}

		@Override
		public int temelBekleme(int slot) {
			return 20;
		}

		@Override
		public Object yeniVeri() {
			return new Veri();
		}

		@Override
		public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
			if (kullanPatla) throw new IllegalStateException("SaglamlikTest: bilerek kullan hatası");
			return true;
		}

		@Override
		public void tick(ServerPlayer oyuncu, PlayerState durum) {
			((Veri) durum.veri()).tick++;
			if (tickPatla) throw new IllegalStateException("SaglamlikTest: bilerek tick hatası");
		}

		@Override
		public void olunce(ServerPlayer oyuncu, PlayerState durum) {
			olunceSayisi++;
		}
	}

	/** Gerçek (uzak menzilli, statlı) şampiyonun yerine geçen sahte: bayrak açıkken normal vuruşun isabet kancası hata atar. */
	static final class PatlayanKasif extends Kasif {
		static volatile boolean isabetPatla;

		@Override
		public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
			if (isabetPatla) throw new IllegalStateException("SaglamlikTest: bilerek isabet hatası");
			super.saldiriIsabet(oyuncu, durum, hedef, hasar, kritik);
		}
	}

	static volatile boolean kesildi, bitti, isCalisti;
	static final Set<String> BAGLAMDA = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/** Geri çağrı sahibinin bağlamında mı çalışıyor (rün bağlamı + destek vericisi)? */
	static void isaretle(String ad, ServerPlayer p) {
		if (Destek.verici == p && Runler.baglamdaki() == p) BAGLAMDA.add(ad);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		Hatali sahte = new Hatali();
		ChampionRegistry.testKaydet(sahte);
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			try {
				sahteSampiyon(sahte);
				geriCagrilar();
				baglam();
				olum();
				sonluOlmayan();
				normalVurusIsabeti();
			} finally {
				Hatali.tickPatla = Hatali.kullanPatla = false;
				s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
				ChampionRegistry.testKaldir(sahte.id());
			}
			statik();
			bittiPenceresi();
		} finally {
			ChampionRegistry.testKaldir(sahte.id());
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Sağlamlık testleri başarısız: " + hatalar);
	}

	/** H1 + H10: hata atan tick/kullan/alan; izleyici oyuncuda tick yok. */
	private void sahteSampiyon(Hatali sahte) {
		s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), sahte));
		c.waitTicks(5);
		Object ilkVeri = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)).veri);
		int yakalananOnce = HataKalkani.yakalanan;
		int sunucuTickOnce = s.computeOnServer(MinecraftServer::getTickCount);

		// Tick hatası: 10 tick boyunca her tick patlar
		Hatali.tickPatla = true;
		c.waitTicks(10);
		Hatali.tickPatla = false;
		c.waitTicks(5);
		int sunucuTick = s.computeOnServer(MinecraftServer::getTickCount);
		kontrol("tick hatasi yakalandi", HataKalkani.yakalanan - yakalananOnce, HataKalkani.yakalanan - yakalananOnce >= 5);
		kontrol("sunucu tick ilerliyor", sunucuTick - sunucuTickOnce, sunucuTick - sunucuTickOnce >= 14);
		Object[] sonra = s.computeOnServer(sv -> {
			PlayerState d = AbilityManager.durum(oyuncu(sv));
			return new Object[] {d, d == null ? null : d.veri};
		});
		kontrol("sampiyon secili kaldi", sonra[0] == null ? 0 : 1, sonra[0] != null && ((PlayerState) sonra[0]).sampiyon == sahte);
		kontrol("yetenek verisi sifirlandi (yeni veri)", sonra[1] == ilkVeri ? 0 : 1, sonra[1] != null && sonra[1] != ilkVeri);
		int t1 = s.computeOnServer(sv -> ((Hatali.Veri) AbilityManager.durum(oyuncu(sv)).veri).tick);
		c.waitTicks(5);
		int t2 = s.computeOnServer(sv -> ((Hatali.Veri) AbilityManager.durum(oyuncu(sv)).veri).tick);
		kontrol("hata gecince tick yine calisiyor", t2 - t1, t2 - t1 >= 4);

		// Yetenek kullanımında hata: sunucu sürer, bekleme başlamaz
		Hatali.kullanPatla = true;
		int yk = HataKalkani.yakalanan;
		int bekleme = s.computeOnServer(sv -> {
			AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(0, 0, 0));
			return AbilityManager.durum(oyuncu(sv)).sayaclar[0];
		});
		Hatali.kullanPatla = false;
		kontrol("kullan hatasi yakalandi", HataKalkani.yakalanan - yk, HataKalkani.yakalanan - yk == 1 && bekleme == 0);
		int beklemeIyi = s.computeOnServer(sv -> {
			AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(0, 0, 0));
			return AbilityManager.durum(oyuncu(sv)).sayaclar[0];
		});
		kontrol("hata gecince yetenek kullaniliyor", beklemeIyi, beklemeIyi > 0);

		// Alan geri çağrısında hata: alan atılır, sunucu sürer
		int ya = HataKalkani.yakalanan;
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Alan.koy(new Alan(p, p.position(), 2, 40).herTick((a, t) -> {
				throw new IllegalStateException("SaglamlikTest: bilerek alan hatası");
			}));
		});
		c.waitTicks(5);
		int alanSayisi = s.computeOnServer(sv -> (int) Alan.aktifler().stream().filter(a -> a.sahip == oyuncu(sv)).count());
		kontrol("alan hatasi yakalandi, alan atildi", HataKalkani.yakalanan - ya, HataKalkani.yakalanan - ya >= 1 && alanSayisi == 0);

		// H10: izleyici (maçta ölü) oyuncunun şampiyon tick'i çalışmaz
		s.runOnServer(sv -> oyuncu(sv).setGameMode(GameType.SPECTATOR));
		c.waitTicks(2);
		int i1 = s.computeOnServer(sv -> ((Hatali.Veri) AbilityManager.durum(oyuncu(sv)).veri).tick);
		c.waitTicks(10);
		int i2 = s.computeOnServer(sv -> ((Hatali.Veri) AbilityManager.durum(oyuncu(sv)).veri).tick);
		kontrol("izleyicide sampiyon tick yok", i2 - i1, i2 == i1);
		s.runOnServer(sv -> oyuncu(sv).setGameMode(GameType.SURVIVAL));
		c.waitTicks(2);
	}

	/** Ç3 (Ar-Ge 9): ortak yardımcıların tick döngüsünde çalışan şampiyon geri çağrısı hata atar; sunucu sürer. */
	private void geriCagrilar() {
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		c.waitTicks(3);
		int tickOnce = s.computeOnServer(MinecraftServer::getTickCount);

		int y = HataKalkani.yakalanan;
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Hareket.atil(p, p.position(), 1.0, 20, e -> {
				throw new IllegalStateException("SaglamlikTest: bilerek varış hatası");
			}, null);
		});
		c.waitTicks(5);
		boolean atiliyor = s.computeOnServer(sv -> Hareket.atiliyorMu(oyuncu(sv)));
		kontrol("atilma varisi hatasi yakalandi", HataKalkani.yakalanan - y, HataKalkani.yakalanan - y == 1 && !atiliyor);

		y = HataKalkani.yakalanan;
		s.runOnServer(sv -> Kanal.baslat(oyuncu(sv), 2, false, null, () -> {
			throw new IllegalStateException("SaglamlikTest: bilerek kanal bitişi hatası");
		}, null));
		c.waitTicks(6);
		boolean kanalda = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
		kontrol("kanal bitisi hatasi yakalandi", HataKalkani.yakalanan - y, HataKalkani.yakalanan - y == 1 && !kanalda);

		y = HataKalkani.yakalanan;
		s.runOnServer(sv -> Kanal.baslat(oyuncu(sv), 40, false, (o, gecen) -> {
			throw new IllegalStateException("SaglamlikTest: bilerek kanal koşulu hatası");
		}, null, null));
		c.waitTicks(4);
		kanalda = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
		kontrol("kanal kosulu hatasi yakalandi, kanal kesildi", HataKalkani.yakalanan - y, HataKalkani.yakalanan - y == 1 && !kanalda);

		y = HataKalkani.yakalanan;
		s.runOnServer(sv -> {
			Zamanlayici.sonra(oyuncu(sv), 1, () -> {
				throw new IllegalStateException("SaglamlikTest: bilerek gecikmeli iş hatası");
			});
			Zamanlayici.sonra(oyuncu(sv).level(), 1L, () -> {
				throw new IllegalStateException("SaglamlikTest: bilerek dünya işi hatası");
			});
		});
		c.waitTicks(5);
		int bekleyen = s.computeOnServer(sv -> Zamanlayici.bekleyen(oyuncu(sv)));
		kontrol("zamanlayici isi hatasi yakalandi (oyuncu + dunya)", HataKalkani.yakalanan - y, HataKalkani.yakalanan - y == 2 && bekleyen == 0);

		int k = kukla(0, 3);
		c.waitTicks(2);
		y = HataKalkani.yakalanan;
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			HedefliAtis.at(p, kuklaVarlik(sv, k), p.getEyePosition(), 1.0, 0, 0.3, h -> {
				throw new IllegalStateException("SaglamlikTest: bilerek atış isabeti hatası");
			});
			OlumIsareti.isaretle(p, kuklaVarlik(sv, k), 2, 0, (h, birikim) -> {
				throw new IllegalStateException("SaglamlikTest: bilerek işaret patlaması hatası");
			});
		});
		c.waitTicks(8);
		int ucan = s.computeOnServer(sv -> HedefliAtis.ucanSayisi());
		kontrol("hedefli atis + olum isareti hatasi yakalandi", HataKalkani.yakalanan - y, HataKalkani.yakalanan - y == 2 && ucan == 0);
		temizle();

		int tick = s.computeOnServer(MinecraftServer::getTickCount);
		kontrol("geri cagri hatalarinda sunucu tick ilerledi", tick - tickOnce, tick - tickOnce >= 25);
		boolean secili = s.computeOnServer(sv -> AbilityManager.durum(oyuncu(sv)) != null);
		kontrol("sampiyon secili kaldi (geri cagri hatalari)", secili ? 1 : 0, secili);
	}

	/** Ç3 bağlam: ortak yardımcıların geri çağrıları sahibin bağlamında çalışır (eskiden yalnız yetenek tuşu ve şampiyon tick'i). */
	private void baglam() {
		BAGLAMDA.clear();
		int k = kukla(0, 3);
		c.waitTicks(2);
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Hareket.atil(p, p.position(), 1.0, 20, e -> isaretle("atilma", p), null);
			Kanal.baslat(p, 2, false, null, () -> isaretle("kanal", p), null);
			Alan.koy(new Alan(p, p.position(), 2, 3).herTick((a, t) -> isaretle("alan", p)));
			HedefliAtis.at(p, kuklaVarlik(sv, k), p.getEyePosition(), 1.0, 0, 0.3, h -> isaretle("atis", p));
			OlumIsareti.isaretle(p, kuklaVarlik(sv, k), 2, 0, (h, birikim) -> isaretle("isaret", p));
			Zamanlayici.sonra(p, 1, () -> isaretle("is", p));
		});
		c.waitTicks(8);
		List<String> beklenen = List.of("atilma", "kanal", "alan", "atis", "isaret", "is");
		kontrol("geri cagrilar sahibin baglaminda " + BAGLAMDA, BAGLAMDA.size(), BAGLAMDA.containsAll(beklenen));
		boolean bos = s.computeOnServer(sv -> Destek.verici == null && Runler.baglamdaki() == null);
		kontrol("geri cagri disinda baglam bos", bos ? 1 : 0, bos);
		temizle();
	}

	/** Ç5: ölen oyuncunun kanalı kesilir, atılması durur, bekleyen işi silinir, şampiyonun olunce kancası çalışır. */
	private void olum() {
		kesildi = bitti = isCalisti = false;
		int once = Hatali.olunceSayisi;
		Object[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Kanal.baslat(p, 400, false, null, () -> bitti = true, () -> kesildi = true);
			Hareket.atil(p, p.position().add(30, 0, 0), 0.05, 400, e -> isCalisti = true, null);
			Zamanlayici.sonra(p, 300, () -> isCalisti = true);
			AbilityManager.oyuncuOldu(p);
			return new Object[] {Kanal.aktif(p), Hareket.atiliyorMu(p), Zamanlayici.bekleyen(p)};
		});
		kontrol("olunce kanal kesildi (kesilince calisti)", (Boolean) r[0] ? 1 : 0, !(Boolean) r[0] && kesildi && !bitti);
		kontrol("olunce atilma durdu", (Boolean) r[1] ? 1 : 0, !(Boolean) r[1]);
		kontrol("olunce bekleyen is silindi", (int) (Integer) r[2], (Integer) r[2] == 0);
		kontrol("Champion.olunce cagrildi", Hatali.olunceSayisi - once, Hatali.olunceSayisi - once == 1);
		c.waitTicks(5);
		kontrol("kesilen islerin geri cagrisi calismadi", 0, !bitti && !isCalisti);
	}

	/** Ç6: NaN / sonsuz miktar hasar, kalkan ve iyileştirme olarak işlenmez. */
	private void sonluOlmayan() {
		int k = kukla(0, 3);
		c.waitTicks(2);
		int once = Hasar.gecersizSayisi;
		Object[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			LivingEntity h = kuklaVarlik(sv, k);
			float can = h.getHealth(), oyuncuCan = p.getHealth();
			float a = Hasar.ver(p, h, Double.NaN, Hasar.Tur.BUYU, false);
			float b = Hasar.ver(p, h, Double.POSITIVE_INFINITY, Hasar.Tur.GERCEK, false);
			Destek.kalkan(p, Float.NaN, 40);
			Destek.iyilestir(p, Float.NaN);
			return new Object[] {a == 0 && b == 0 && h.getHealth() == can && h.isAlive(),
					Float.isFinite(p.getAbsorptionAmount()) && p.getAbsorptionAmount() == 0 && p.getHealth() == oyuncuCan};
		});
		kontrol("NaN / sonsuz hasar islenmedi", (Boolean) r[0] ? 1 : 0, (boolean) (Boolean) r[0]);
		kontrol("NaN kalkan / iyilestirme islenmedi", (Boolean) r[1] ? 1 : 0, (boolean) (Boolean) r[1]);
		kontrol("sonlu olmayan miktar sayildi", Hasar.gecersizSayisi - once, Hasar.gecersizSayisi - once == 4);
		temizle();
	}

	/** Ç3: uçan normal vuruşun isabet kancası hata atar (gerçek şampiyonun yerine geçen sahteyle); hasar işler, sunucu sürer. */
	private void normalVurusIsabeti() {
		Champion asil = ChampionRegistry.get("kasif");
		PatlayanKasif sahte = new PatlayanKasif();
		try {
			ChampionRegistry.testKaydet(sahte); // aynı kimlik: kayıttaki Kaşif'in yerine geçer
			s.runCommand("tp @p 0.5 -60 0.5 0 0");
			s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), sahte));
			c.waitTicks(5);
			int k = kukla(0, 4);
			c.waitTicks(2);
			PatlayanKasif.isabetPatla = true;
			int y = HataKalkani.yakalanan;
			int tickOnce = s.computeOnServer(MinecraftServer::getTickCount);
			s.runOnServer(sv -> {
				AbilityManager.durum(oyuncu(sv)).statlar.sonrakiSaldiri = 0;
				OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, k));
			});
			int vurdu = bekle(40, sv -> kayip(sv, k) > 0);
			c.waitTicks(5);
			int tick = s.computeOnServer(MinecraftServer::getTickCount);
			kontrol("normal vurus isabet etti (hasar isledi)", vurdu, vurdu >= 0);
			kontrol("normal vurus isabeti hatasi yakalandi", HataKalkani.yakalanan - y, HataKalkani.yakalanan - y == 1);
			kontrol("isabet hatasinda sunucu tick ilerledi", tick - tickOnce, tick - tickOnce >= 5);
		} finally {
			PatlayanKasif.isabetPatla = false;
			s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
			ChampionRegistry.testKaydet(asil);
			temizle();
		}
	}

	/** H7, H8, H9: sunucu durumu gerektirmeyen denetimler. */
	private void statik() {
		int satis = Dukkan.satisAltini(350, 0.7);
		kontrol("350 x 0,7 = 245", satis, satis == 245);
		int satis2 = Dukkan.satisAltini(3000, 0.7);
		kontrol("3000 x 0,7 = 2100", satis2, satis2 == 2100);

		try (var in = SaglamlikTest.class.getResourceAsStream("/assets/sampiyonlar/lang/en_us.json")) {
			JsonObject en = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			List<String> the = new ArrayList<>();
			for (Champion ch : ChampionRegistry.all()) {
				var ad = en.get("sampiyonlar.sampiyon." + ch.id());
				if (ad != null && ad.getAsString().startsWith("The ")) the.add(ch.id());
			}
			kontrol("Ingilizce sampiyon adi 'The' ile baslamiyor " + the, the.size(), the.isEmpty());
		} catch (Exception e) {
			kontrol("en_us okunamadi: " + e, 0, false);
		}

		boolean botAtandi;
		try {
			var f = com.kuzencraft.sampiyonlar.mac.Botlar.class.getDeclaredField("BILINEN");
			f.setAccessible(true);
			@SuppressWarnings("unchecked") Set<UUID> bilinen = (Set<UUID>) f.get(null);
			UUID u = UUID.randomUUID();
			boolean once = Teslim.botMu.test(u);
			bilinen.add(u); // temizlenmiş bot: listede yok ama bu oturumda eklenmişti
			botAtandi = !once && Teslim.botMu.test(u);
			bilinen.remove(u);
		} catch (ReflectiveOperationException e) {
			botAtandi = false;
		}
		kontrol("Teslim.botMu atandi (temizlenen bot da bot)", botAtandi ? 1 : 0, botAtandi);
	}

	/** H3 + H4: BİTTİ penceresinde ölüm yok; maç sıfırlanınca nexus uyarı zamanı sıfır. */
	private void bittiPenceresi() {
		com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = true;
		s.runOnServer(sv -> {
			VadiNoktalari n = new VadiNoktalari();
			n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
			n.kirmizi = new VadiNoktalari.Us(40.5, -60, 40.5, 180);
			VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("execute as @p run vadi katil mavi");
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
		String hata = s.computeOnServer(Mac::baslat);
		kontrol("baslat", hata == null ? 1 : 0, hata == null);
		c.waitTicks(5);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), "kasif");
			Mac.istatistik(oyuncu(sv)).kilitli = true;
			Mac.secimSayaci(2);
		});
		c.waitTicks(10);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		kontrol("oyun basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
		// Nexus uyarı zamanını büyük bir değere çek (önceki uzun maç gibi)
		alanYaz("maviUyari", 50_000);
		s.runOnServer(sv -> Mac.bitir(sv, "mavi"));
		c.waitTicks(2);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		kontrol("asama BITTI", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.BITTI);
		Object[] sonuc = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			int olumOnce = Mac.istatistik(p).olum;
			p.damageCooldownTime = 0;
			p.hurtServer(sv.overworld(), p.damageSources().generic(), 100_000);
			return new Object[] {p.isAlive() && !p.isDeadOrDying(), p.isSpectator(), Mac.istatistik(p).olum - olumOnce};
		});
		boolean yasiyor = (Boolean) sonuc[0];
		kontrol("BITTI'de olmuyor", yasiyor ? 1 : 0, yasiyor);
		kontrol("BITTI'de izleyici olmuyor, olum sayilmiyor", (Integer) sonuc[2], !(Boolean) sonuc[1] && (Integer) sonuc[2] == 0);
		for (int i = 0; i < 30 && Mac.asama() != Mac.Asama.BEKLEME; i++) c.waitTicks(10);
		kontrol("mac sifirlandi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.BEKLEME);
		int uyari = alanOku("maviUyari");
		kontrol("nexus uyari zamani sifirlandi", uyari, uyari == -1000);
	}

	private static void alanYaz(String ad, int deger) {
		try {
			var f = Mac.class.getDeclaredField(ad);
			f.setAccessible(true);
			f.setInt(null, deger);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static int alanOku(String ad) {
		try {
			var f = Mac.class.getDeclaredField(ad);
			f.setAccessible(true);
			return f.getInt(null);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	protected void kontrol(String ad, double olcum, boolean tamam) {
		System.out.println("[SAGLAMLIK] " + ad + ": " + String.format("%.2f", olcum) + " -> " + (tamam ? "TAMAM" : "HATA"));
		if (!tamam) hatalar.add(ad + " = " + olcum);
	}
}
