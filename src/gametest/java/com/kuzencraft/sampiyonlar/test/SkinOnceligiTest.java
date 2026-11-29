package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.client.model.ModelKaydi;
import com.kuzencraft.sampiyonlar.client.model.Modeller;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * Şampiyonun skini ve 3B modeli özel skin modlarından (Quick Skin, FabricTailor, 3D Skin Layers, ETF/EMF) önce gelir.
 * Şampiyon seçiliyken oyuncunun çizim dokusu ({@code AvatarRenderer.getTextureLocation}) ve varlığın skini
 * ({@code getSkin}: dış katmanı 3B çizen modlar bundan okur) şampiyonunkidir; şampiyon yokken oyuncunun kendi (özel) skini
 * aynen çalışır (sessiz mod). Ek (Çifte Tabanca), tam (Doymaz Canavar) ve minik (Zehirli İzci) model için ön görünüm.
 * <p>Quick Skin yüklüyse ({@code -PekMod} ile kullanıcının modları) oyuncuya tamamı eflatun bir test skini verilir ve ekran
 * görüntüsünde eflatun piksel sayılır: şampiyonla ~0, şampiyonsuz binlerce olmalı. Quick Skin yoksa yalnız doku denetimi.
 * Görüntüler "skin-oncelik-*".
 */
@Katman(Katman.ORTA)
public class SkinOnceligiTest extends TestTabani {
	private static final String TEST_SKINI = "sampiyonlar_test_eflatun.png";
	private static final String[][] SAMPIYONLAR = {{"cifte_tabanca", "INSAN"}, {"doymaz_canavar", "TAM"}, {"zehirli_izci", "MINIK"}};

	private Path skinDosyasi;
	private Object ozelDoku;

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		if (System.getProperty("sampiyonlar.harita") != null) return;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			odaKur();
			FabricLoader fl = FabricLoader.getInstance();
			satir("  skin modlari: quickskin " + fl.isModLoaded("quickskin") + ", fabrictailor " + fl.isModLoaded("fabrictailor")
					+ ", skinlayers3d " + fl.isModLoaded("skinlayers3d") + ", ETF " + fl.isModLoaded("entity_texture_features")
					+ ", EMF " + fl.isModLoaded("entity_model_features"));
			boolean quickSkin = fl.isModLoaded("quickskin") && testSkiniVer();
			if (!quickSkin) satir("  Quick Skin yok: ozel skin piksel denetimi atlandi (kullanicinin modlariyla: -PekMod)");
			for (String[] s0 : SAMPIYONLAR) {
				String tur = c.computeOnClient(mc -> {
					ModelKaydi k = Modeller.get(s0[0]);
					return k == null ? "yok" : k.tur.name();
				});
				kontrol("model turu " + s0[0], tur, tur.equals(s0[1]));
			}
			String oyuncu = gercekAd(s);
			s.runCommand("tp " + oyuncu + " 0.5 -60 0.5 0 0");
			c.runOnClient(mc -> {
				mc.gui.setScreen(null);
				if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
				mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
				mc.options.fov().set(40);
			});
			c.waitTicks(10);

			// 1) Şampiyonsuz: oyuncunun kendi (özel) skini çizilir
			String doku0 = cizimDokusu();
			int ozel0 = eflatun(c.takeScreenshot("skin-oncelik-1-sampiyonsuz"), false);
			satir("  sampiyonsuz cizim dokusu " + doku0 + ", eflatun piksel " + ozel0);
			if (quickSkin) {
				kontrol("sampiyonsuz: ozel skin cizimde (Quick Skin dokusu)", doku0, doku0.equals(String.valueOf(ozelDoku)));
				kontrol("sampiyonsuz: ekranda ozel skin pikselleri", ozel0, ozel0 > 400);
			}

			// 2) Her model türünde şampiyon: doku ve getSkin şampiyonun, ekranda özel skin yok
			int sira = 2;
			for (String[] s0 : SAMPIYONLAR) {
				String id = s0[0];
				String tur = s0[1].toLowerCase(java.util.Locale.ROOT);
				s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), id));
				c.waitTicks(15);
				c.runOnClient(mc -> mc.gui.setScreen(null));
				c.waitTicks(3);
				String beklenen = "sampiyonlar:textures/skin/" + id + ".png";
				String doku = cizimDokusu();
				String skin = c.computeOnClient(mc -> mc.player.getSkin().body().texturePath().toString());
				int ozel = eflatun(c.takeScreenshot("skin-oncelik-" + sira++ + "-" + tur + "-" + id), false);
				satir("  " + id + " (" + tur + "): cizim dokusu " + doku + ", getSkin " + skin + ", eflatun piksel " + ozel);
				kontrol(tur + " " + id + ": cizim dokusu sampiyon skini", doku, doku.equals(beklenen));
				kontrol(tur + " " + id + ": getSkin sampiyon skini (3B dis katman modlari bundan okur)", skin, skin.equals(beklenen));
				if (quickSkin) kontrol(tur + " " + id + ": ekranda ozel skin pikseli yok", ozel, ozel <= Math.max(20, ozel0 / 100));
			}

			// 3) Birinci şahıs (Çifte Tabanca): kol şampiyonun skiniyle
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "cifte_tabanca"));
			c.waitTicks(10);
			c.runOnClient(mc -> {
				mc.gui.setScreen(null);
				mc.options.setCameraType(CameraType.FIRST_PERSON);
				mc.options.fov().set(70);
				if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
				mc.gui.hud.getChat().clearMessages(false);
			});
			c.waitTicks(10);
			// Yalnız ellerin köşeleri: ortadaki HUD / hotbar (başka modların mor işaretleri) sayılmaz
			int birinci = eflatun(c.takeScreenshot("skin-oncelik-" + sira++ + "-birinci-cifte_tabanca"), true);
			satir("  birinci sahis eflatun piksel " + birinci);
			if (quickSkin) kontrol("birinci sahis: kolda ozel skin pikseli yok", birinci, birinci <= 20);

			// 4) Şampiyon bırakılınca özel skin geri gelir
			c.runOnClient(mc -> {
				if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
				mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
				mc.options.fov().set(40);
			});
			s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
			c.waitTicks(10);
			String doku1 = cizimDokusu();
			int ozel1 = eflatun(c.takeScreenshot("skin-oncelik-" + sira + "-birakinca"), false);
			satir("  birakinca cizim dokusu " + doku1 + ", eflatun piksel " + ozel1);
			kontrol("birakinca cizim dokusu sampiyonsuzla ayni", doku1, doku1.equals(doku0));
			if (quickSkin) kontrol("birakinca: ozel skin geri geldi", ozel1, ozel1 > 400);
			c.runOnClient(mc -> {
				mc.options.setCameraType(CameraType.FIRST_PERSON);
				mc.options.fov().set(70);
				if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			});
			if (quickSkin) testSkiniKaldir();
		}
		bitir("Skin önceliği");
	}

	/** Gri duvarlı oda: arka plan sade, eflatun yok. */
	private void odaKur() {
		s.runCommand("fill -12 -61 -12 12 -61 12 minecraft:smooth_stone");
		s.runCommand("fill -12 -60 -12 12 -48 -12 minecraft:light_gray_concrete");
		s.runCommand("fill -12 -60 12 12 -48 12 minecraft:light_gray_concrete");
		s.runCommand("fill -12 -60 -12 -12 -48 12 minecraft:light_gray_concrete");
		s.runCommand("fill 12 -60 -12 12 -48 12 minecraft:light_gray_concrete");
		s.runCommand("weather clear");
		s.runCommand("gamerule spawn_mobs false");
		s.runCommand("kill @e[type=!player]");
	}

	/** Yerel oyuncunun gövde modelini çizen doku ({@code AvatarRenderer.getTextureLocation}: skin modları buraya da kancalanır). */
	private String cizimDokusu() {
		return c.computeOnClient(mc -> {
			AvatarRenderer<?> cizici = (AvatarRenderer<?>) mc.getEntityRenderDispatcher().getRenderer(mc.player);
			AvatarRenderState d = (AvatarRenderState) ((net.minecraft.client.renderer.entity.EntityRenderer) cizici).createRenderState(mc.player, 1F);
			return cizici.getTextureLocation(d).toString();
		});
	}

	/**
	 * Ekran görüntüsündeki eflatun (test skini) piksel sayısı: ışıkla koyulaşsa da kırmızı ≈ mavi, yeşil çok düşük.
	 * {@code eller}: yalnız alt yarının sol / sağ dörtte biri (birinci şahıs kolları; HUD ortada).
	 */
	private int eflatun(Path yol, boolean eller) {
		BufferedImage img;
		try {
			img = javax.imageio.ImageIO.read(yol.toFile());
		} catch (java.io.IOException ex) {
			return -1;
		}
		if (img == null) return -1;
		int n = 0;
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				if (eller && (y < img.getHeight() / 2 || x > img.getWidth() / 4 && x < img.getWidth() * 3 / 4)) continue;
				int p = img.getRGB(x, y);
				int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
				int az = Math.min(r, b), cok = Math.max(r, b);
				if (az > 70 && g * 5 < az && cok - az < cok / 6) n++;
			}
		}
		return n;
	}

	// --- Quick Skin (yansıma: mod yoksa sınıf yüklenmez) ---------------------------------------------------------------

	private static Object qs(String sinif) throws ReflectiveOperationException {
		return Class.forName("com.quickskin.mod.client.services." + sinif).getMethod("getInstance").invoke(null);
	}

	/** Quick Skin'in yerel skin klasörüne eflatun bir skin koyar ve oyuncuya giydirir (kullanıcının yerel skin yolu). */
	private boolean testSkiniVer() {
		try {
			boolean tamam = c.computeOnClient(mc -> {
				try {
					Object varlik = qs("LocalAssetManager");
					Path klasor = (Path) varlik.getClass().getMethod("getSkinsDirectory").invoke(varlik);
					Files.createDirectories(klasor);
					skinDosyasi = klasor.resolve(TEST_SKINI);
					BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
					for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) img.setRGB(x, y, 0xFFFF00FF);
					javax.imageio.ImageIO.write(img, "png", skinDosyasi.toFile());
					varlik.getClass().getMethod("discoverLocalAssets").invoke(varlik);
					String hash = null;
					for (Object m : (List<?>) varlik.getClass().getMethod("getAllSkins").invoke(varlik)) {
						Path p = (Path) m.getClass().getMethod("path").invoke(m);
						if (p != null && p.getFileName().toString().equals(TEST_SKINI)) hash = (String) m.getClass().getMethod("hash").invoke(m);
					}
					if (hash == null) return false;
					Object servis = qs("PlayerAppearanceService");
					servis.getClass().getMethod("applySkin", UUID.class, String.class, String.class)
							.invoke(servis, mc.player.getUUID(), "local_skin:" + hash, "classic");
					return true;
				} catch (Exception e) {
					satir("  Quick Skin test skini verilemedi: " + e);
					return false;
				}
			});
			if (!tamam) return false;
			for (int t = 0; t < 40 && ozelDoku == null; t++) {
				c.waitTick();
				ozelDoku = c.computeOnClient(mc -> {
					try {
						Object servis = qs("PlayerAppearanceService");
						return servis.getClass().getMethod("getSkinLocation", UUID.class).invoke(servis, mc.player.getUUID());
					} catch (ReflectiveOperationException e) {
						return null;
					}
				});
			}
			satir("  Quick Skin test skini: " + ozelDoku);
			kontrol("Quick Skin test skini giydirildi", String.valueOf(ozelDoku), ozelDoku != null);
			return ozelDoku != null;
		} catch (RuntimeException e) {
			satir("  Quick Skin test skini verilemedi: " + e);
			return false;
		}
	}

	private void testSkiniKaldir() {
		c.runOnClient(mc -> {
			try {
				Object servis = qs("PlayerAppearanceService");
				servis.getClass().getMethod("applySkin", UUID.class, String.class, String.class).invoke(servis, mc.player.getUUID(), "", null);
				if (skinDosyasi != null) Files.deleteIfExists(skinDosyasi);
			} catch (Exception e) {
				satir("  Quick Skin test skini kaldirilamadi: " + e);
			}
		});
	}
}
