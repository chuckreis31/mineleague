package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.BuyuSecimEkrani;
import com.kuzencraft.sampiyonlar.client.DukkanEkrani;
import com.kuzencraft.sampiyonlar.client.EsyaHud;
import com.kuzencraft.sampiyonlar.client.Gorus;
import com.kuzencraft.sampiyonlar.client.MacHud;
import com.kuzencraft.sampiyonlar.client.PingIstemci;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.TabEkrani;
import com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru;
import com.kuzencraft.sampiyonlar.client.efekt.MenzilHalkasi;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import com.kuzencraft.sampiyonlar.network.GorselPayload;
import com.kuzencraft.sampiyonlar.network.MacPayload;
import com.kuzencraft.sampiyonlar.network.PaketSiniri;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Items;

/**
 * Sessiz mod (Ar-Ge 9 U1, U2, U4, U5): şampiyon da maç da yokken mod fark edilmez. Normal tek oyunculu dünyada gerçek
 * tuşlarla 1-4, Ctrl+1, F, G, U, N, K, B, P ve orta tık: sunucuya hiçbir mod paketi gitmez, ekran açılmaz, eylem çubuğuna
 * mod mesajı çıkmaz, vanilya tuşları (hotbar, el değiştirme, bloğu seç) kendi işini yapar, ping menüsü kamerayı kilitlemez.
 * Sonra şampiyon seçilir: aynı tuşlar çalışır (gerileme koruması); Ctrl yalnız yetenek puanı varken derece artırır;
 * çakışan vanilya tuşu (F) yutulur; maçta P dükkânı açar. Son bölümler: başka yerdeki maç bu oyuncuda maç kurallarını
 * açmaz (U5), bozuk görsel paketi istemciyi düşürmez. Görüntüler "sessizmod-*".
 */
@Katman(Katman.HIZLI)
public class SessizModTest extends TestTabani {
	public SessizModTest() {
		bicim = "%.0f";
	}

	/** Ölçüm anındaki sayaçlar: yetenek paketi, derece paketi, ping, yutulan vanilya tuşu, sunucuya ulaşan mod paketi. */
	private int[] sayaclar() {
		c.waitTicks(3);
		int[] i = c.computeOnClient(mc -> new int[] {SampiyonlarClient.yetenekPaketi, SampiyonlarClient.derecePaketi,
				PingIstemci.gonderilen, SampiyonlarClient.yutulanVanilya});
		return new int[] {i[0], i[1], i[2], i[3], s.computeOnServer(sv -> PaketSiniri.alinan)};
	}

	private static String fark(int[] once, int[] sonra) {
		return "yetenek " + (sonra[0] - once[0]) + ", derece " + (sonra[1] - once[1]) + ", ping " + (sonra[2] - once[2])
				+ ", yutulan " + (sonra[3] - once[3]) + ", sunucuya " + (sonra[4] - once[4]);
	}

	private static boolean ayni(int[] a, int[] b) {
		return java.util.Arrays.equals(a, b);
	}

	/** Eylem çubuğunda şu an görünen mesaj (yoksa ""). */
	private String eylemCubugu() {
		return c.computeOnClient(mc -> {
			try {
				var metin = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageString");
				var sure = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageTime");
				metin.setAccessible(true);
				sure.setAccessible(true);
				Component m = (Component) metin.get(mc.gui.hud);
				return m == null || sure.getInt(mc.gui.hud) <= 0 ? "" : m.getString();
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
		});
	}

	private void eylemCubuguTemizle() {
		c.runOnClient(mc -> {
			try {
				var sure = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageTime");
				sure.setAccessible(true);
				sure.setInt(mc.gui.hud, 0);
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
		});
	}

	private boolean ekranYok() {
		return c.computeOnClient(mc -> mc.gui.screen() == null);
	}

	private void bas(KeyMapping tus) {
		c.getInput().pressKey(tus);
		c.waitTicks(3);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("tp @p 0.5 -60 0.5 0 60");
			c.waitTicks(20); // girişteki sürüm el sıkışması geçsin (o da bir mod paketi)
			sampiyonsuz();
			sampiyonlu();
			baskaYerdeMac();
			bozukGorsel();
		}
		bitir("Sessiz mod");
	}

	// --- 1. Şampiyon yok, maç yok: mod hiçbir şey yapmaz ---------------------------------------------------------------

	private void sampiyonsuz() {
		boolean etkin = c.computeOnClient(mc -> SampiyonlarClient.modEtkin());
		kontrol("sampiyonsuz: mod etkin degil", etkin ? 1 : 0, !etkin);
		boolean hizli0 = c.computeOnClient(mc -> SampiyonlarClient.hizliAtis), halka0 = c.computeOnClient(mc -> MenzilHalkasi.acik);
		s.runCommand("item replace entity @p hotbar.0 with minecraft:stick");
		s.runCommand("item replace entity @p hotbar.5 with minecraft:grass_block");
		s.runCommand("item replace entity @p weapon.offhand with minecraft:air");
		c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		c.waitTicks(5);
		eylemCubuguTemizle();
		int[] once = sayaclar();

		// 1-4, U, N, K, B, G: paket yok, ekran yok, mesaj yok
		StringBuilder mesajlar = new StringBuilder();
		boolean ekran = false;
		KeyMapping[] tuslar = {SampiyonlarClient.TUSLAR[0], SampiyonlarClient.TUSLAR[1], SampiyonlarClient.TUSLAR[2],
				SampiyonlarClient.TUSLAR[3], SampiyonlarClient.BUYU_SECIM_TUSU, SampiyonlarClient.MOD_TUSU,
				SampiyonlarClient.MENZIL_TUSU, SampiyonlarClient.GERI_CAGIR_TUSU, SampiyonlarClient.BUYU_TUSLARI[1]};
		for (KeyMapping k : tuslar) {
			bas(k);
			if (!ekranYok()) {
				ekran = true;
				mesajlar.append('[').append(k.saveString()).append(" ekran açtı] ");
				c.runOnClient(mc -> mc.gui.setScreen(null));
			}
			String m = eylemCubugu();
			if (!m.isEmpty()) mesajlar.append('[').append(k.saveString()).append(": ").append(m).append("] ");
			eylemCubuguTemizle();
		}
		kontrol("sampiyonsuz: 1-4, U, N, K, B, G ekran acmadi", ekran ? 1 : 0, !ekran);
		kontrol("sampiyonsuz: 1-4, U, N, K, B, G eylem cubuguna yazmadi", mesajlar.toString(), mesajlar.isEmpty());
		// Vanilya hotbar seçimi yutulmadı: 4'e en son basıldı
		int yuva = c.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
		kontrol("sampiyonsuz: vanilya hotbar secimi calisiyor (4 -> yuva 3)", yuva, yuva == 3);
		boolean degismedi = c.computeOnClient(mc -> SampiyonlarClient.hizliAtis) == hizli0 && c.computeOnClient(mc -> MenzilHalkasi.acik) == halka0;
		kontrol("sampiyonsuz: N atis modunu, K menzil halkasini degistirmedi", degismedi ? 1 : 0, degismedi);

		// Ctrl + 1
		c.getInput().holdKey(SampiyonlarClient.GELISTIR_TUSU);
		c.waitTicks(1);
		bas(SampiyonlarClient.TUSLAR[0]);
		c.getInput().releaseKey(SampiyonlarClient.GELISTIR_TUSU);
		c.waitTicks(2);
		String ctrl = eylemCubugu();
		kontrol("sampiyonsuz: Ctrl+1 eylem cubuguna yazmadi", ctrl, ctrl.isEmpty());

		// F: vanilya el değiştirme çalışır (yutulmaz): 1. yuvadaki çubuk öbür ele geçer
		bas(SampiyonlarClient.BUYU_TUSLARI[0]);
		c.waitTicks(3);
		boolean elDegisti = s.computeOnServer(sv -> oyuncu(sv).getOffhandItem().is(Items.STICK));
		kontrol("sampiyonsuz: F vanilya el degistirmeyi yapti (cubuk obur elde)", elDegisti ? 1 : 0, elDegisti);
		String f = eylemCubugu();
		kontrol("sampiyonsuz: F eylem cubuguna yazmadi", f, f.isEmpty());

		// P: dükkân açılmaz; vanilya sosyal ekran tuşu kendi işini yapar (tek oyunculuda "kullanılamaz" yazısı)
		eylemCubuguTemizle();
		bas(SampiyonlarClient.DUKKAN_TUSU);
		boolean pEkran = !ekranYok();
		String p = eylemCubugu();
		String vanilya = Component.translatable("multiplayer.socialInteractions.not_available").getString();
		kontrol("sampiyonsuz: P ekran acmadi, vanilya sosyal tusu calisti (" + p + ")", pEkran ? 1 : 0, !pEkran && p.equals(vanilya));
		eylemCubuguTemizle();

		// Orta tık: ping gitmez, basılı tutunca menü açılmaz, kamera döner, vanilya "bloğu seç" çalışır (çimen → yuva 5)
		c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		c.waitTicks(3);
		bas(SampiyonlarClient.PING_TUSU);
		int secilen = c.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
		kontrol("sampiyonsuz: orta tik vanilya blok secmeyi yapti (yuva 5)", secilen, secilen == 5);
		c.runOnClient(mc -> mc.mouseHandler.grabMouse());
		c.waitTicks(2);
		c.getInput().moveCursor(1, 0);
		c.waitTicks(2);
		float[] bakis0 = c.computeOnClient(mc -> new float[] {mc.player.getYRot(), mc.player.getXRot()});
		c.getInput().holdKey(SampiyonlarClient.PING_TUSU);
		c.waitTicks(6);
		c.getInput().moveCursor(200, 0);
		c.waitTicks(3);
		boolean menu = c.computeOnClient(mc -> PingIstemci.menuAcik());
		float[] bakis1 = c.computeOnClient(mc -> new float[] {mc.player.getYRot(), mc.player.getXRot()});
		double donme = Math.abs(bakis1[0] - bakis0[0]) + Math.abs(bakis1[1] - bakis0[1]);
		c.getInput().releaseKey(SampiyonlarClient.PING_TUSU);
		c.waitTicks(3);
		kontrol("sampiyonsuz: orta tik basiliyken ping menusu acilmadi", menu ? 1 : 0, !menu);
		bicim = "%.1f";
		kontrol("sampiyonsuz: orta tik basiliyken kamera dondu (kilitlenmedi)", donme, donme > 2);
		bicim = "%.0f";
		String orta = eylemCubugu();
		kontrol("sampiyonsuz: orta tik eylem cubuguna yazmadi", orta, orta.isEmpty());

		int[] sonra = sayaclar();
		kontrol("sampiyonsuz: hicbir tus paket yollamadi, vanilya tusu yutmadi (" + fark(once, sonra) + ")", sonra[4] - once[4], ayni(once, sonra));
		s.runCommand("tp @p 0.5 -60 0.5 0 20");
		c.waitTicks(3);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot(ekranOnEki + "sampiyonsuz");
	}

	// --- 2. Şampiyon seçilince tuşlar çalışır ---------------------------------------------------------------------------

	private void sampiyonlu() {
		s.runCommand("item replace entity @p weapon.offhand with minecraft:air");
		s.runCommand("item replace entity @p hotbar.0 with minecraft:stick");
		hazirla("kasif");
		c.runOnClient(mc -> {
			SampiyonlarClient.hizliAtis = false;
			mc.player.getInventory().setSelectedSlot(0);
		});
		for (int i = 0; i < 40 && !c.computeOnClient(mc -> SampiyonlarClient.stat.aktif()); i++) c.waitTick();
		boolean etkin = c.computeOnClient(mc -> SampiyonlarClient.modEtkin());
		kontrol("sampiyonlu: mod etkin", etkin ? 1 : 0, etkin);

		// 1: yetenek paketi gider, sunucuda yetenek atılır; vanilya hotbar seçimi yutulur
		int[] a = sayaclar();
		bas(SampiyonlarClient.TUSLAR[0]);
		int[] b = sayaclar();
		int bekleme = s.computeOnServer(sv -> durum(sv).sayaclar[0]);
		kontrol("sampiyonlu: 1 yetenegi atti (" + fark(a, b) + ")", bekleme, b[0] == a[0] + 1 && b[4] > a[4] && bekleme > 0);
		bas(SampiyonlarClient.TUSLAR[2]);
		int yuva = c.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
		kontrol("sampiyonlu: 3 vanilya hotbar yuvasini degistirmedi", yuva, yuva == 0);

		// Ctrl + 2, harcanacak puan yok (kum havuzu): derece paketi gitmez, yetenek atılır (Ctrl = koşma tuşu)
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		c.waitTicks(3);
		int puan = c.computeOnClient(mc -> SampiyonlarClient.stat.puan());
		a = sayaclar();
		c.getInput().holdKey(SampiyonlarClient.GELISTIR_TUSU);
		c.waitTicks(1);
		bas(SampiyonlarClient.TUSLAR[1]);
		c.getInput().releaseKey(SampiyonlarClient.GELISTIR_TUSU);
		b = sayaclar();
		kontrol("sampiyonlu: puan yokken (" + puan + ") Ctrl+2 yetenegi atar, derece artirmaz (" + fark(a, b) + ")", b[0] - a[0],
				puan == 0 && b[0] == a[0] + 1 && b[1] == a[1]);

		// Ctrl + 2, puan var (maç başı: seviye 1, 1 puan): derece artar, yetenek atılmaz; puan bitince hâlâ basılı Ctrl ile
		// sıradaki tuş da yetenek atmaz (Ctrl bırakılana dek geliştirme modu)
		s.runOnServer(sv -> st(sv).macBasi());
		for (int i = 0; i < 40 && c.computeOnClient(mc -> SampiyonlarClient.stat.puan()) == 0; i++) c.waitTick();
		a = sayaclar();
		c.getInput().holdKey(SampiyonlarClient.GELISTIR_TUSU);
		c.waitTicks(1);
		bas(SampiyonlarClient.TUSLAR[1]);
		for (int i = 0; i < 40 && c.computeOnClient(mc -> SampiyonlarClient.stat.puan()) > 0; i++) c.waitTick();
		int[] ara = sayaclar();
		bas(SampiyonlarClient.TUSLAR[0]);
		c.getInput().releaseKey(SampiyonlarClient.GELISTIR_TUSU);
		b = sayaclar();
		int derece = s.computeOnServer(sv -> st(sv).derece[1]);
		kontrol("sampiyonlu: puan varken Ctrl+2 derece artirir, atmaz (" + fark(a, ara) + ")", derece, derece == 1 && ara[1] == a[1] + 1 && ara[0] == a[0]);
		kontrol("sampiyonlu: puan bitti, Ctrl hala basili: 1 yetenek atmaz (" + fark(ara, b) + ")", b[0] - ara[0], b[0] == ara[0]);
		hazirla("kasif"); // kum havuzu dereceleri geri

		// N, K: kullanıcı tercihi değişir (ve geri alınır)
		boolean hizli0 = c.computeOnClient(mc -> SampiyonlarClient.hizliAtis), halka0 = c.computeOnClient(mc -> MenzilHalkasi.acik);
		eylemCubuguTemizle();
		bas(SampiyonlarClient.MOD_TUSU);
		boolean hizli1 = c.computeOnClient(mc -> SampiyonlarClient.hizliAtis);
		String nMesaj = eylemCubugu();
		bas(SampiyonlarClient.MOD_TUSU);
		kontrol("sampiyonlu: N atis modunu degistirdi (" + nMesaj + ")", hizli1 ? 1 : 0, hizli1 != hizli0 && !nMesaj.isEmpty());
		bas(SampiyonlarClient.MENZIL_TUSU);
		boolean halka1 = c.computeOnClient(mc -> MenzilHalkasi.acik);
		bas(SampiyonlarClient.MENZIL_TUSU);
		kontrol("sampiyonlu: K menzil halkasini degistirdi", halka1 ? 1 : 0, halka1 != halka0);

		// U: büyü seçim ekranı
		bas(SampiyonlarClient.BUYU_SECIM_TUSU);
		boolean buyu = c.computeOnClient(mc -> mc.gui.screen() instanceof BuyuSecimEkrani);
		kontrol("sampiyonlu: U buyu secim ekranini acti", buyu ? 1 : 0, buyu);
		c.takeScreenshot(ekranOnEki + "buyu-secim");
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(2);

		// F: büyü paketi gider, vanilya el değiştirme yutulur (çubuk ana elde kalır)
		c.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		c.waitTicks(3);
		a = sayaclar();
		bas(SampiyonlarClient.BUYU_TUSLARI[0]);
		b = sayaclar();
		boolean elAyni = s.computeOnServer(sv -> oyuncu(sv).getMainHandItem().is(Items.STICK) && oyuncu(sv).getOffhandItem().isEmpty());
		kontrol("sampiyonlu: F buyu paketi yolladi, vanilya el degistirme yutuldu (" + fark(a, b) + ")", elAyni ? 1 : 0,
				elAyni && b[3] == a[3] + 1 && b[4] > a[4]);

		// B: geri çağırma paketi gider
		a = sayaclar();
		bas(SampiyonlarClient.GERI_CAGIR_TUSU);
		b = sayaclar();
		kontrol("sampiyonlu: B geri cagirma paketi yolladi (" + fark(a, b) + ")", b[4] - a[4], b[4] == a[4] + 1);

		// Orta tık: takımsızken ping yok (sunucu "takımsız" derdi), takımdayken var (yere bakarak: ping yeri gerekir)
		s.runCommand("tp @p 0.5 -60 0.5 0 30");
		c.waitTicks(5);
		eylemCubuguTemizle();
		a = sayaclar();
		bas(SampiyonlarClient.PING_TUSU);
		b = sayaclar();
		String takimsiz = eylemCubugu();
		kontrol("sampiyonlu, takimsiz: orta tik ping yollamadi, mesaj yok (" + takimsiz + ")", b[2] - a[2], b[2] == a[2] && b[4] == a[4] && takimsiz.isEmpty());
		s.runOnServer(sv -> {
			Takimlar.katil(oyuncu(sv), Takimlar.MAVI);
			com.kuzencraft.sampiyonlar.mac.Pingler.sifirla();
		});
		c.waitTicks(5);
		a = sayaclar();
		bas(SampiyonlarClient.PING_TUSU);
		b = sayaclar();
		kontrol("sampiyonlu, takimda: orta tik ping yolladi (" + fark(a, b) + ")", b[2] - a[2], b[2] == a[2] + 1 && b[4] > a[4]);
		s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		c.waitTicks(3);

		// P: maç dışında dükkân açılmaz; maçta açılır ve aynı tuştaki vanilya sosyal ekran tuşu yutulur
		// (maç durumu istemcide taklit edilir; çok oyunculudaki gerçek ölçüm PaketDogrulamaTest'te)
		bas(SampiyonlarClient.DUKKAN_TUSU);
		boolean disarida = ekranYok();
		kontrol("sampiyonlu, mac disi: P dukkani acmadi", disarida ? 1 : 0, disarida);
		c.runOnClient(mc -> EsyaHud.durum = new EnvanterPayload(true, 0, List.of(), List.of(), false, "", 0, 0, List.of(), List.of(), false, com.kuzencraft.sampiyonlar.network.EnvanterPayload.Yavru.YOK, ""));
		c.waitTicks(2);
		eylemCubuguTemizle();
		a = sayaclar();
		bas(SampiyonlarClient.DUKKAN_TUSU);
		b = sayaclar();
		boolean dukkan = c.computeOnClient(mc -> mc.gui.screen() instanceof DukkanEkrani);
		String sosyal = eylemCubugu();
		kontrol("sampiyonlu, macta: P dukkani acti, vanilya sosyal tusu yutuldu (" + fark(a, b) + ")", dukkan ? 1 : 0,
				dukkan && b[3] == a[3] + 1 && sosyal.isEmpty());
		c.takeScreenshot(ekranOnEki + "dukkan");
		c.runOnClient(mc -> {
			mc.gui.setScreen(null);
			EsyaHud.durum = EnvanterPayload.BOS;
		});
		c.waitTicks(3);
		f5Ekran("sampiyonlu");

		// Şampiyonu bırakınca mod yine susar
		s.runCommand("execute as @p run sampiyon birak");
		for (int i = 0; i < 40 && c.computeOnClient(mc -> SampiyonlarClient.modEtkin()); i++) c.waitTick();
		a = sayaclar();
		bas(SampiyonlarClient.TUSLAR[0]);
		bas(SampiyonlarClient.GERI_CAGIR_TUSU);
		b = sayaclar();
		kontrol("sampiyon birakildi: tuslar yine paket yollamiyor (" + fark(a, b) + ")", b[4] - a[4], ayni(a, b));
	}

	// --- 3. U5: başka yerde süren maç bu oyuncuda maç kurallarını açmaz -------------------------------------------------

	private static boolean[] macKurallari(Minecraft mc) {
		return new boolean[] {Gorus.macBenim(), Gorus.macta(), Gorus.macEkrani()};
	}

	private void baskaYerdeMac() {
		// Sunucu MacPayload'ı herkese yollar: maç sürüyor (aşama 2), ben katılımcı değilim (takım -1), üst dünyadayım
		c.runOnClient(mc -> {
			MacHud.durum = new MacPayload(2, 0, 120, 3, 2, 50, -1, 0, 0, 0, 0, -1, 100, 100);
			TabEkrani.tablo = new TabloPayload(List.of(new TabloPayload.Satir("Biri", 0, "kasif", 5, 1, 0, 0, 10, 500, 0, 0, List.of(), "", 0, "sicrama", "tutustur")));
		});
		c.waitTicks(3);
		boolean[] k = c.computeOnClient(SessizModTest::macKurallari);
		kontrol("baska yerde mac: mac kurallari kapali (etiket gizleme, cali, serit)", (k[0] ? 4 : 0) + (k[1] ? 2 : 0) + (k[2] ? 1 : 0), !k[0] && !k[1] && !k[2]);
		c.getInput().holdKey(o -> o.keyPlayerList);
		c.waitTicks(3);
		boolean tab = c.computeOnClient(mc -> TabEkrani.acik());
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot(ekranOnEki + "baska-yerde-mac");
		kontrol("baska yerde mac: Tab mac tablosunu acmadi (vanilya liste)", tab ? 1 : 0, !tab);

		// Çevrede maç yapısı varsa (harita bu dünyada, sahayı izliyorum) kurallar açık
		int kule = s.computeOnServer(sv -> {
			Kule x = Sampiyonlar.KULE.create(sv.overworld(), EntitySpawnReason.EVENT);
			x.snapTo(oyuncu(sv).getX() + 6, oyuncu(sv).getY(), oyuncu(sv).getZ() + 6, 0, 0);
			x.kur(VadiYapisi.Tur.DIS, Takimlar.KIRMIZI, "orta", 5000, 0, 0);
			sv.overworld().addFreshEntity(x);
			return x.getId();
		});
		for (int i = 0; i < 40 && !c.computeOnClient(mc -> mc.level.getEntity(kule) != null); i++) c.waitTick();
		c.waitTicks(2);
		k = c.computeOnClient(SessizModTest::macKurallari);
		boolean tab2 = c.computeOnClient(mc -> TabEkrani.acik());
		kontrol("sahayi izleyen takimsiz: mac kurallari acik, Tab tablosu acik", (k[0] ? 4 : 0) + (k[1] ? 2 : 0) + (k[2] ? 1 : 0), k[0] && k[1] && k[2] && tab2);
		s.runOnServer(sv -> sv.overworld().getEntity(kule).discard());
		for (int i = 0; i < 40 && c.computeOnClient(mc -> mc.level.getEntity(kule) != null); i++) c.waitTick();
		c.waitTicks(2);
		c.getInput().releaseKey(o -> o.keyPlayerList);

		// Katılımcıysam (takım 0) kurallar açık
		c.runOnClient(mc -> MacHud.durum = new MacPayload(2, 0, 120, 3, 2, 50, 0, 0, 0, 0, 0, -1, 100, 100));
		c.waitTicks(2);
		k = c.computeOnClient(SessizModTest::macKurallari);
		kontrol("katilimci: mac kurallari acik", (k[0] ? 4 : 0) + (k[1] ? 2 : 0) + (k[2] ? 1 : 0), k[0] && k[1] && k[2]);
		c.runOnClient(mc -> {
			MacHud.durum = MacPayload.BOS;
			TabEkrani.tablo = TabloPayload.BOS;
		});
		c.waitTicks(2);
	}

	// --- 4. Beklenmeyen uzunlukta görsel paketi istemciyi düşürmez --------------------------------------------------------

	private void bozukGorsel() {
		int once = c.computeOnClient(mc -> EfektMotoru.bozukPaket);
		s.runOnServer(sv -> {
			// Mermi 9+ sayı bekler; 2 sayı gelir
			ServerPlayNetworking.send(oyuncu(sv), new GorselPayload(GorselEfekt.TUR_MERMI, 1, 0, -1, List.of(1F, 2F)));
			ServerPlayNetworking.send(oyuncu(sv), new GorselPayload(GorselEfekt.TUR_PATLAMA, 1, 0, -1, List.of()));
		});
		c.waitTicks(10);
		int sonra = c.computeOnClient(mc -> EfektMotoru.bozukPaket);
		boolean bagli = c.computeOnClient(mc -> mc.level != null && mc.player != null);
		kontrol("bozuk gorsel paketi: atlandi, istemci bagli", sonra - once, sonra == once + 2 && bagli);
	}
}
