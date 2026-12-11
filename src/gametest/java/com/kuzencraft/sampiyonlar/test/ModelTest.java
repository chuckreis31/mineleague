package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.ModelBayraklari;
import com.kuzencraft.sampiyonlar.client.model.Baglama;
import com.kuzencraft.sampiyonlar.client.model.ModelKaydi;
import com.kuzencraft.sampiyonlar.client.model.Modeller;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.AnimasyonDurumu;
import com.kuzencraft.sampiyonlar.network.EfektPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.CameraType;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.component.SwingAnimation;

/**
 * 3B şampiyon modeli önizleme aracı (ölçüm yok; ekran görüntüleri {@code model-<id>-*}). Her şampiyon için sabit arka
 * planlı bir odada:
 * <ul>
 *   <li>dört açı (ön, çapraz, yan, arka): model başka bir oyuncuda (sahte oyuncu = botların çizildiği yol) durur, kamera döner;</li>
 *   <li>model dosyasının bağladığı her klibin üç karesi (ilerleme %20, %40, %70 ya da bağlamanın {@code onizleme(...)}
 *       oranları; klip dondurulur, zamanlamaya bağlı değil);</li>
 *   <li>sol elli oyuncu (duruş + düz vuruş), yandan yürüme (manken kameranın önünden geçer), 20 blok uzaktan oyun açısıyla;</li>
 *   <li>modelin görünüş bayrakları varsa ({@code k.gizle}) hepsi açıkken çapraz ve arka (biçim değiştiren yetenek);</li>
 *   <li>{@code -PmodelKitaplik}: ortak kitaplığın klipleri (yaratık klipleri yalnız tam modelde), insanda hazır taşıma pozları;</li>
 *   <li>kendi oyuncusunda: yürürken üçüncü şahıs, yarı saydam (gizlenmiş) hâli, birinci şahıs el / silah ve vuruş anı;</li>
 *   <li>her kamera yerinden boş oda karesi ({@code 0-bos-*}): kontak sayfası modeli bundan ayırıp yakın kırpar.</li>
 * </ul>
 * Kullanım (kontak sayfasını da üretir): {@code python araclar/model_onizleme.py kral_muhafizi zehirli_izci}. Yalnız test:
 * {@code gradlew runClientGameTest -Ptest=ModelTest -Pmodel=kral_muhafizi,zehirli_izci} ({@code -Pmodel} yoksa modeli olan
 * bütün şampiyonlar).
 */
@Katman(Katman.ELLE)
public class ModelTest extends TestTabani {
	/** Modelin durduğu nokta (odanın ortası); kuzeye (−Z) bakar. */
	private static final double X = 0.5, Y = -60, Z = 0.5;
	/** Bakış alanı: dar açı, az perspektif bozulması. Kameranın uzaklığı modelin boyuna göre ({@link #uzak}). */
	private static final int BAKIS = 30;
	private double uzak = 6;
	private static final float[] KARELER = {0.2F, 0.4F, 0.7F};

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		if (System.getProperty("sampiyonlar.harita") != null) return;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			List<String> idler = secilenler();
			satir("modeller: " + idler);
			odaKur();
			c.runOnClient(mc -> mc.options.fov().set(BAKIS));
			for (String id : idler) cek(id);
		}
		bitir("Model önizleme");
	}

	/** {@code -Pmodel=a,b}; yoksa modeli olan bütün şampiyonlar (ad sırasıyla). */
	private List<String> secilenler() {
		String secim = System.getProperty("sampiyonlar.model");
		List<String> hepsi = c.computeOnClient(mc -> new ArrayList<String>(Modeller.kimlikler()));
		java.util.Collections.sort(hepsi);
		List<String> out = new ArrayList<>();
		if (secim == null || secim.isBlank()) {
			for (String id : hepsi) bicimleriyle(id, out);
			return out;
		}
		for (String s : secim.split(",")) {
			String id = s.trim();
			if (id.isEmpty()) continue;
			kontrol("modeli var: " + id, hepsi.contains(id), hepsi.contains(id));
			if (hepsi.contains(id)) bicimleriyle(id, out);
		}
		return out;
	}

	/** Şampiyon + ikinci biçimleri ({@code ModelKurucu.bicim}; dönüşümlü şampiyon): {@code id}, {@code id@ek}. */
	private void bicimleriyle(String id, List<String> out) {
		out.add(id);
		List<String> ekler = c.computeOnClient(mc -> {
			List<String> l = new ArrayList<>();
			for (ModelKaydi b : Modeller.get(id).bicimler()) l.add(b.bicimEki);
			return l;
		});
		for (String ek : ekler) out.add(id + "@" + ek);
	}

	/** İkinci biçimi aç: dönüşümlü şampiyonda gerçek form değişimi ({@code Donusum.formaGec}), değilse bayrak. */
	private static void bicimeGec(ServerPlayer p, int bayrak) {
		var durum = AbilityManager.durum(p);
		if (com.kuzencraft.sampiyonlar.champion.Donusum.of(durum) != null) com.kuzencraft.sampiyonlar.champion.Donusum.formaGec(p, durum, 1);
		ModelBayraklari.ayarla(p, bayrak, true);
	}

	/** Dört yanı açık gri duvarlı, tavansız oda (20 blok uzaklık karesine yer: ±30, duvar 25 yüksek): arka plan her yönde aynı. */
	private void odaKur() {
		s.runCommand("fill -30 -61 -30 30 -61 30 minecraft:smooth_stone");
		s.runCommand("fill -30 -60 -30 30 -36 -30 minecraft:light_gray_concrete");
		s.runCommand("fill -30 -60 30 30 -36 30 minecraft:light_gray_concrete");
		s.runCommand("fill -30 -60 -30 -30 -36 30 minecraft:light_gray_concrete");
		s.runCommand("fill 30 -60 -30 30 -36 30 minecraft:light_gray_concrete");
		s.runCommand("weather clear");
		s.runCommand("time set noon");
		s.runCommand("gamerule spawn_mobs false");
		s.runCommand("kill @e[type=!player]");
	}

	private void cek(String giris) {
		// "id@ek": dönüşümlü şampiyonun ikinci biçimi (ayrı kontak sayfası: <id>_<ek>)
		int at = giris.indexOf('@');
		String id = at < 0 ? giris : giris.substring(0, at), bicim = at < 0 ? null : giris.substring(at + 1);
		String ad = (bicim == null ? id : id + "_" + bicim).replace('_', '-');
		int bicimBayragi = bicim == null ? -1 : c.computeOnClient(mc -> {
			ModelKaydi t = Modeller.get(id);
			for (int i = 0; i < t.bicimler().size(); i++) if (bicim.equals(t.bicimler().get(i).bicimEki)) return t.bicimBayragi(i);
			return -1;
		});
		String oyuncu = gercekAd(s);
		// --- Başka oyuncuda (manken): dört açı + klipler ---
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); // el ve HUD görünmesin
		});
		s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
		ModelKaydi kayit = c.computeOnClient(mc -> bicimBayragi < 0 ? Modeller.get(id) : Modeller.get(id).bicim(1 << bicimBayragi));
		// Kamera modelin ortasına baksın: uzun modelde biraz yukarı, minikte aşağı
		double boy = kayit.boy > 0 ? kayit.boy : 1.8;
		double orta = Math.max(0.75, boy / 2);
		// minik model kadrajı doldursun; çekiç / mızrak gibi uzun silah (yere çakılan, göğe kalkan) karenin dışına taşmasın
		uzak = boy < 1.6 ? 5.2 : 7.5;
		// Boş oda kareleri (model_onizleme.py modeli bunlardan ayırıp yakın kırpar): her kamera yerinden bir kez
		bos(ad, oyuncu, "on", 0, -1, orta);
		bos(ad, oyuncu, "capraz", 1, -1, orta);
		bos(ad, oyuncu, "yan", 1, 0, orta);
		bos(ad, oyuncu, "arka", 0, 1, orta);
		bos(ad, oyuncu, "solcapraz", -1, -1, orta);
		int manken = s.computeOnServer(sv -> manken(sv, "Manken_" + id, id, X, Y, Z, 180).getId());
		if (bicimBayragi >= 0) s.runOnServer(sv -> bicimeGec((ServerPlayer) sv.overworld().getEntity(manken), bicimBayragi));
		kamera(oyuncu, 0, -1, orta);
		c.waitTicks(25);
		c.takeScreenshot("model-" + ad + "-1-on");
		kamera(oyuncu, 1, -1, orta);
		c.waitTicks(6);
		c.takeScreenshot("model-" + ad + "-2-capraz");
		kamera(oyuncu, 1, 0, orta);
		c.waitTicks(6);
		c.takeScreenshot("model-" + ad + "-3-yan");
		kamera(oyuncu, 0, 1, orta);
		c.waitTicks(6);
		c.takeScreenshot("model-" + ad + "-4-arka");
		// Klipler: silahlı (sağ) kolun göründüğü çaprazdan (kamera modelin sağ ön çaprazında)
		kamera(oyuncu, 1, -1, orta);
		c.waitTicks(6);
		for (int t = 0; t < ModelAnimasyon.TETIK_SAYISI; t++) {
			int tetik = t;
			Baglama b = kayit.baglama(tetik);
			if (b == null) continue;
			float[] kareler = b.onizlemeKareleri() != null ? b.onizlemeKareleri() : KARELER;
			// Sıralı bağlama (düz vuruşta soldan / sağdan / yukarıdan): her klip ayrı satır
			for (int sira = 0; sira < b.klipSayisi(); sira++) {
				int sr = sira;
				com.kuzencraft.sampiyonlar.client.model.anim.Klip klip = b.klip(sira);
				String etiket = tetikAdi(tetik) + "-" + klip.ad.replace('_', '-');
				for (int i = 0; i < kareler.length; i++) {
					float oran = kareler[i];
					c.runOnClient(mc -> {
						AnimasyonDurumu.testOran = oran;
						AnimasyonDurumu.testSira = sr;
					});
					s.runOnServer(sv -> ModelAnimasyon.yayinla((ServerPlayer) sv.overworld().getEntity(manken), tetik,
							tetik == ModelAnimasyon.DUZ_VURUS ? 16 : tetik == ModelAnimasyon.GERI_CAGIRMA ? 160 : 0));
					c.waitTicks(4);
					boolean oynuyor = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(manken) == klip);
					if (i == 0) kontrol(id + ": " + etiket + " mankende oynuyor", oynuyor, oynuyor);
					c.takeScreenshot("model-" + ad + "-5-klip-" + etiket + "-" + (i + 1) + "-" + Math.round(oran * 100));
				}
			}
			testKlipBitir();
		}
		// Görünüş bayrakları (biçim değiştiren yetenek: sancak yerde, kalkan yerde) hepsi açık: çapraz ve arkadan
		if (kayit.bayrakMaskesi != 0) {
			int bb = bicimBayragi < 0 ? 0 : 1 << bicimBayragi;
			s.runOnServer(sv -> sv.overworld().getEntity(manken).setAttached(ModelBayraklari.BAYRAKLAR, kayit.bayrakMaskesi | bb));
			kamera(oyuncu, 1, -1, orta);
			c.waitTicks(6);
			c.takeScreenshot("model-" + ad + "-14-bayrak-capraz");
			kamera(oyuncu, 0, 1, orta);
			c.waitTicks(6);
			c.takeScreenshot("model-" + ad + "-14-bayrak-arka");
			s.runOnServer(sv -> {
				sv.overworld().getEntity(manken).removeAttached(ModelBayraklari.BAYRAKLAR);
				if (bicimBayragi >= 0) ModelBayraklari.ayarla((ServerPlayer) sv.overworld().getEntity(manken), bicimBayragi, true);
			});
			c.waitTicks(3);
		}
		// Sol elli oyuncu: duruş (silah / elde tutulan sol elde) ve düz vuruşun %30'u, sol ön çaprazdan
		s.runOnServer(sv -> ((ServerPlayer) sv.overworld().getEntity(manken)).setMainArm(HumanoidArm.LEFT));
		kamera(oyuncu, -1, -1, orta);
		c.waitTicks(8);
		c.takeScreenshot("model-" + ad + "-12-solak");
		if (kayit.baglama(ModelAnimasyon.DUZ_VURUS) != null) {
			c.runOnClient(mc -> AnimasyonDurumu.testOran = 0.3F);
			s.runOnServer(sv -> ModelAnimasyon.yayinla((ServerPlayer) sv.overworld().getEntity(manken), ModelAnimasyon.DUZ_VURUS, 16));
			c.waitTicks(4);
			c.takeScreenshot("model-" + ad + "-12-solak-vurus");
			testKlipBitir();
		}
		s.runOnServer(sv -> ((ServerPlayer) sv.overworld().getEntity(manken)).setMainArm(HumanoidArm.RIGHT));
		// -PmodelKitaplik: ortak kitaplığın klipleri (yaratık klipleri yalnız tam modelde) ve insanda hazır taşıma pozları
		if (System.getProperty("sampiyonlar.modelKitaplik") != null) {
			kamera(oyuncu, 1, -1, orta);
			c.waitTicks(6);
			for (com.kuzencraft.sampiyonlar.client.model.anim.Klip klip : com.kuzencraft.sampiyonlar.client.model.anim.Klipler.HEPSI) {
				boolean yaratik = java.util.Arrays.asList(com.kuzencraft.sampiyonlar.client.model.anim.Klipler.YARATIK).contains(klip);
				if (yaratik != (kayit.tur == ModelKaydi.Tur.TAM)) continue;
				boolean minik = java.util.Arrays.asList(com.kuzencraft.sampiyonlar.client.model.anim.Klipler.MINIK).contains(klip);
				if (minik && kayit.tur != ModelKaydi.Tur.MINIK) continue; // minik kol / elde tutulan açıları
				for (int i = 0; i < KARELER.length; i++) {
					float oran = KARELER[i];
					c.runOnClient(mc -> {
						AnimasyonDurumu.testOran = oran;
						AnimasyonDurumu.testOynat(mc.level.getEntity(manken), klip);
					});
					c.waitTicks(2);
					c.takeScreenshot("model-" + ad + "-9-kitaplik-" + klip.ad.replace('_', '-') + "-" + (i + 1));
				}
			}
			testKlipBitir();
			if (kayit.tur == ModelKaydi.Tur.INSAN && kayit.silah(true) != null) {
				for (TasimaPozu poz : TasimaPozu.HEPSI) {
					c.runOnClient(mc -> TasimaPozu.testPoz = poz);
					c.waitTicks(3);
					c.takeScreenshot("model-" + ad + "-13-poz-" + poz.ad.replace('_', '-'));
				}
				c.runOnClient(mc -> TasimaPozu.testPoz = null);
			}
		}
		// Yandan yürüme: manken kuzeye bakarak (dönmeden; uzak istemcide gövde dönüşü geç gelir) kameranın önünden öne yürür,
		// kamera sağında; istemci adımı konum farkından hesaplar
		kamera(oyuncu, 1, 0, orta);
		s.runOnServer(sv -> mankenYerlestir(sv, manken, X + uzak + 3, Z, 180)); // kameranın arkasında: boş kare
		c.waitTicks(8);
		c.takeScreenshot("model-" + ad + "-0-bos-yanyurume");
		s.runOnServer(sv -> mankenYerlestir(sv, manken, X, Z + 2.2, 180));
		c.waitTicks(8);
		for (int i = 0; i <= 22; i++) {
			double z = Z + 2.2 - i * 0.2;
			s.runOnServer(sv -> mankenYerlestir(sv, manken, X, z, 180));
			c.waitTicks(1);
			if (i == 11 || i == 14) {
				// Uzak istemcide gövde açısı konum farkından geç döner (boş kare yerinden ışınlanırken batıya dönmüş kalır):
				// kareden önce gövde ve kafa kuzeye sabitlenir ki gerçekten yandan görünsün
				c.runOnClient(mc -> {
					if (mc.level.getEntity(manken) instanceof net.minecraft.world.entity.LivingEntity l) {
						l.setYBodyRot(180);
						l.yBodyRotO = 180;
						l.setYHeadRot(180);
						l.yHeadRotO = 180;
					}
				});
				c.takeScreenshot("model-" + ad + "-10-yandan-yurume-" + (i == 11 ? 1 : 2));
			}
		}
		s.runOnServer(sv -> mankenYerlestir(sv, manken, X, Z, 180));
		// 20 blok uzaktan, oyundaki görüş açısıyla (uzaktan okunuyor mu)
		double eskiUzak = uzak;
		uzak = 20;
		c.runOnClient(mc -> mc.options.fov().set(70));
		kamera(oyuncu, 1, -1, orta);
		s.runOnServer(sv -> mankenYerlestir(sv, manken, X + 20, Z - 20, 180)); // kameranın arkasında: boş kare
		c.waitTicks(8);
		c.takeScreenshot("model-" + ad + "-0-bos-uzak");
		s.runOnServer(sv -> mankenYerlestir(sv, manken, X, Z, 180));
		c.waitTicks(10);
		c.takeScreenshot("model-" + ad + "-11-uzak");
		uzak = eskiUzak;
		c.runOnClient(mc -> mc.options.fov().set(BAKIS));
		s.runOnServer(sv -> mankenKaldir(sv, manken));
		c.waitTicks(3);

		// --- Kendi oyuncusunda: yürüme, hayalet, birinci şahıs ---
		s.runCommand("tp " + oyuncu + " " + X + " " + Y + " -6.5 0 0");
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), id));
		if (bicimBayragi >= 0) {
			c.waitTicks(2);
			s.runOnServer(sv -> bicimeGec(oyuncu(sv), bicimBayragi));
		}
		c.waitTicks(15);
		c.runOnClient(mc -> {
			mc.gui.setScreen(null);
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			mc.options.fov().set(40); // F5 kamerası yakın: model kadraja sığsın
		});
		c.getInput().holdKey(o -> o.keyUp);
		c.waitTicks(11);
		c.takeScreenshot("model-" + ad + "-6-yurume-1");
		c.waitTicks(4);
		c.takeScreenshot("model-" + ad + "-6-yurume-2");
		c.getInput().releaseKey(o -> o.keyUp);
		c.waitTicks(8);
		// Gizlenmiş oyuncu kendine yarı saydam görünür (görünmezlik / kamuflaj / çalı uyumu)
		s.runOnServer(sv -> AbilityManager.efektYayinla(oyuncu(sv), new EfektPayload(EfektPayload.GIZLILIK, oyuncu(sv).getId(), 0, 0, 200)));
		c.waitTicks(5);
		c.takeScreenshot("model-" + ad + "-7-hayalet");
		s.runOnServer(sv -> AbilityManager.efektYayinla(oyuncu(sv), new EfektPayload(EfektPayload.GIZLILIK, oyuncu(sv).getId(), 0, 0, 0)));
		c.waitTicks(3);
		// Birinci şahıs: el / silah, sonra vuruş (vanilya savurma silahı taşır)
		s.runCommand("tp " + oyuncu + " " + X + " " + Y + " -6.5 0 10");
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(70); // elin oyundaki görünüşü
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			mc.gui.hud.getChat().clearMessages(false);
		});
		c.waitTicks(12);
		c.takeScreenshot("model-" + ad + "-8-birinci");
		s.runOnServer(sv -> oyuncu(sv).swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true));
		c.waitTicks(3);
		c.takeScreenshot("model-" + ad + "-8-birinci-vurus");
		c.runOnClient(mc -> mc.options.fov().set(BAKIS));
		s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
		c.waitTicks(3);
	}

	/** Boş oda karesi (model yokken): model_onizleme.py farkı alıp modeli yakın kırpar. */
	private void bos(String ad, String oyuncu, String aci, int dx, int dz, double orta) {
		kamera(oyuncu, dx, dz, orta);
		c.waitTicks(4);
		c.takeScreenshot("model-" + ad + "-0-bos-" + aci);
	}

	private void testKlipBitir() {
		c.runOnClient(mc -> {
			AnimasyonDurumu.testOran = -1;
			AnimasyonDurumu.testSira = -1;
			AnimasyonDurumu.sifirla();
		});
	}

	/** Mankeni oda zemininde (x, z)'ye koyar, yaw'a döndürür (istemciler konum farkından yürüme adımı hesaplar). */
	private static void mankenYerlestir(MinecraftServer sv, int id, double x, double z, float yaw) {
		if (!(sv.overworld().getEntity(id) instanceof ServerPlayer f)) return;
		f.setPos(x, Y, z);
		f.setYRot(yaw);
		f.setYHeadRot(yaw);
		f.setYBodyRot(yaw);
	}

	/** Kamerayı (yerel oyuncu) modelin {@link #uzak} blok ötesine, ona bakar koyar. (dx, dz) yön: (0,-1) ön, (1,0) sağ yan... */
	private void kamera(String oyuncu, int dx, int dz, double ortaYukseklik) {
		double boy = Math.sqrt(dx * dx + dz * dz);
		double x = X + dx / boy * uzak, z = Z + dz / boy * uzak;
		double yaw = Math.toDegrees(Math.atan2(-(X - x), Z - z));
		// Göz 1,62'de; modelin ortasına bakacak eğim
		double pitch = Math.toDegrees(Math.atan2(1.62 - ortaYukseklik, uzak));
		s.runCommand(String.format(java.util.Locale.ROOT, "tp %s %.3f %.1f %.3f %.2f %.2f", oyuncu, x, Y, z, yaw, pitch));
	}

	private static String tetikAdi(int tetik) {
		return switch (tetik) {
			case 0 -> "q";
			case 1 -> "w";
			case 2 -> "e";
			case 3 -> "r";
			case ModelAnimasyon.DUZ_VURUS -> "vurus";
			case ModelAnimasyon.GERI_CAGIRMA -> "geri";
			default -> "ozel" + (tetik - ModelAnimasyon.OZEL);
		};
	}

	// --- Manken (dünyada görünen sahte oyuncu; ModelAltyapiTest ve ModelOlcumTest de kullanır) --------------------------

	/**
	 * Verilen şampiyonu seçmiş, hareketsiz bir sahte oyuncuyu dünyaya ekler: istemciler onu başka bir oyuncu gibi izler ve
	 * çizer (botların görünüşüyle aynı yol). Sunucunun oyuncu listesine <b>girmez</b>, yani şampiyon mantığı (tick, pasifler)
	 * onda çalışmaz: durduğu yerde gizlenen şampiyon (Zehirli İzci) önizlemede kaybolmasın. Vuruş / yetenek elle çağrılabilir
	 * ({@code OtomatikSaldiri.dene}, {@code ModelAnimasyon.yayinla}). {@link #mankenKaldir} ile kaldırılır.
	 */
	static ServerPlayer manken(MinecraftServer sv, String ad, String sampiyon, double x, double y, double z, float yaw) {
		var level = sv.overworld();
		UUID uuid = UUID.nameUUIDFromBytes(("sampiyonlar-manken:" + ad).getBytes(StandardCharsets.UTF_8));
		FakePlayer f = new FakePlayer(level, new GameProfile(uuid, ad.length() > 16 ? ad.substring(0, 16) : ad)) {};
		f.snapTo(x, y, z, yaw, 0);
		f.setYHeadRot(yaw);
		f.setYBodyRot(yaw);
		var liste = sv.getPlayerList();
		liste.broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
		level.addNewPlayer(f);
		AbilityManager.sampiyonSec(f, ChampionRegistry.get(sampiyon));
		return f;
	}

	static void mankenKaldir(MinecraftServer sv, int id) {
		if (!(sv.overworld().getEntity(id) instanceof ServerPlayer f)) return;
		AbilityManager.sampiyonSec(f, null);
		f.discard();
		sv.getPlayerList().broadcastAll(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(List.of(f.getUUID())));
	}
}
