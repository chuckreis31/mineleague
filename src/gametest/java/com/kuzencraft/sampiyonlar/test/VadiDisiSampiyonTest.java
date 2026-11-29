package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.KomutDili;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.HaritaOnarim;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.kalkan.Kalkan;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiDisiSampiyon;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Şampiyon Vadi'de kalır ({@link VadiDisiSampiyon}; kullanıcı, 21 Kasım 2026: hayatta kalma dünyasına kurulan Vadi'de seçilen
 * Çifte Tabanca maçtan sonra da kaldı, dünyada şampiyon skiniyle dolaştı).
 * <ol>
 *   <li><b>Ayrı Vadi boyutu</b> ({@code /vadi kur onay}; Vadi sunucusu, eski davranış korunur): ana dünyada seçim serbest ve
 *       kalır; maç sonunda (iptal) şampiyon kalır, kalkan eşyaları geri verir.</li>
 *   <li><b>Gerçek dünyaya yerleştirilmiş Vadi</b> (düz dünyada yerleşim kaydı, inşa edilmiş sayılır): şampiyonu seçili oyuncu
 *       alanın dışındayken Vadi yerleşince şampiyon bırakılır (sunucu yeniden açılınca / girişte dışarıda); dışarıda
 *       {@code /sampiyon sec} ve {@code /sampiyon} reddedilir (op'a tıklanır {@code /vadi git}); alanda seçim serbest ve kalır;
 *       alandan çıkınca bırakılır, sohbette bilgi, istemcide kendi skini (ekran görüntüleri {@code vadidisi-alanda-sampiyon},
 *       {@code vadidisi-disarida-kendi-skini}); kalkanı dolu dönen kadro ({@code Kalkan.geldi}) alanda da bırakır.</li>
 *   <li>Yerleştirilmiş Vadi'de maç sonu ({@code /vadi bitir}): şampiyon bırakılır, eşyalar ve can üst sınırı geri; sunucu
 *       duruşunda (maç sürerken {@code MacDurumu.sunucuDur}) da aynı.</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class VadiDisiSampiyonTest extends TestTabani {
	/** Düz dünyada yerleşim (VadiYerlesimTest'teki gibi): yerel y 10 = zemin -61. */
	private static final VadiYerlesimi YER = new VadiYerlesimi("minecraft:overworld", 400, -71, 0);
	private static final String SAMPIYON = "cifte_tabanca";
	private static final String SKIN = "sampiyonlar:textures/skin/" + SAMPIYON + ".png";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("difficulty peaceful");
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			String ad = gercekAd(s);
			ayriBoyut(ad);
			yerlesim(ad);
		}
		bitir("Vadi dışında şampiyon");
	}

	// --- 1) Ayrı Vadi boyutu: eski davranış --------------------------------------------------------------------------------

	private void ayriBoyut(String ad) {
		s.runCommand("vadi kur onay");
		for (int t = 0; t < 20 * 120 && s.computeOnServer(sv -> VadiHaritasi.kuruluyor()); t += 10) c.waitTicks(10);
		boolean kurulu = s.computeOnServer(sv -> VadiBoyutu.seviye(sv) != null && !VadiHaritasi.kuruluyor());
		kontrol("ayri boyut: Vadi kuruldu", kurulu, kurulu);
		git(ad, 0.5, 0.5);
		sec(ad);
		c.waitTicks(20);
		String disari = s.computeOnServer(sv -> secili(sv) + " etkin=" + VadiDisiSampiyon.etkin(sv) + " birakilan=" + VadiDisiSampiyon.birakilan
				+ " red=" + VadiDisiSampiyon.reddedilen);
		kontrol("ayri boyut: ana dunyada secim serbest ve kalir (kural yok)", disari, disari.equals(SAMPIYON + " etkin=false birakilan=0 red=0"));

		macaGir(ad);
		String macta = s.computeOnServer(sv -> secili(sv) + " vadide=" + VadiAlani.ayriBoyut(oyuncu(sv).level()) + " kalkan=" + Kalkan.kalkanda(oyuncu(sv)));
		kontrol("ayri boyut: macta (Vadi boyutunda, kalkanda)", macta, macta.equals(SAMPIYON + " vadide=true kalkan=true"));
		s.runCommand("vadi bitir");
		bekle(40, sv -> Mac.asama() == Mac.Asama.BEKLEME);
		c.waitTicks(10);
		String sonra = s.computeOnServer(sv -> secili(sv) + " " + esyalar(oyuncu(sv)) + " vadide=" + VadiAlani.ayriBoyut(oyuncu(sv).level())
				+ " macSonuBirakilan=" + VadiDisiSampiyon.macSonuBirakilan);
		satir("ayri boyut mac sonu: " + sonra);
		kontrol("ayri boyut: mac sonu sampiyon kalir (eski davranis), esyalar geri, ana dunyaya donus", sonra,
				sonra.equals(SAMPIYON + " kilic=true gogus=true kalkan=false vadide=false macSonuBirakilan=0"));
	}

	// --- 2) Gerçek dünyaya yerleştirilmiş Vadi -----------------------------------------------------------------------------

	private void yerlesim(String ad) {
		// Şampiyon seçiliyken (ayrı boyut evresinden) Vadi yerleşir; oyuncu alanın dışında (sunucu yeniden açılıp girişte
		// dışarıda olmanın eşi: seçim oyuncu verisinde kalıcı, kural her tick bakar)
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		s.runOnServer(sv -> {
			VadiNoktalari n = VadiNoktalari.vadiHaritasi();
			n.yerlesimAyarla(YER);
			VadiNoktalari.kaydet(sv, n);
			HaritaOnarim.yerlesimDegisti(); // inşacı kurmuş gibi: ilk maçta düz dünyaya tam onarım yapılmasın
		});
		git(ad, 100.5, 0.5);
		int t = bekle(20, sv -> !oyuncu(sv).hasAttached(Sampiyonlar.SECILI_SAMPIYON));
		kontrol("yerlesim: alanin disindaki secili sampiyon birakilir (tick " + t + ")", t, t >= 0);
		c.waitTicks(5);
		List<String> anahtar = c.computeOnClient(VadiDisiSampiyonTest::sohbetAnahtarlari);
		kontrol("yerlesim: sohbette bilgi (vadidisi.birakildi)", anahtar, anahtar.contains("sampiyonlar.vadidisi.birakildi"));

		// Dışarıda seçim reddedilir; op'a tıklanır /vadi git
		s.runCommand("op " + ad); // op'a tıklanır /vadi git düğmesi (tek oyunculuda yetki vermeyebilir)
		s.runCommand("title " + ad + " clear");
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		int red0 = s.computeOnServer(sv -> VadiDisiSampiyon.reddedilen);
		sec(ad);
		s.runCommand("execute as " + ad + " run sampiyon");
		c.waitTicks(5);
		boolean op = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.mac.Lobi.yetkili(oyuncu(sv)));
		String git = komut("vadi git");
		String red = s.computeOnServer(sv -> secili(sv) + " red=" + (VadiDisiSampiyon.reddedilen - red0));
		boolean ekranYok = c.computeOnClient(mc -> mc.gui.screen() == null);
		List<String> komutlar = c.computeOnClient(VadiDisiSampiyonTest::sohbetKomutlari);
		anahtar = c.computeOnClient(VadiDisiSampiyonTest::sohbetAnahtarlari);
		kontrol("yerlesim: disarida /sampiyon sec ve /sampiyon reddedilir (ekran acilmaz)", red + " ekranYok=" + ekranYok,
				red.equals("- red=2") && ekranYok && anahtar.contains("sampiyonlar.vadidisi.secilemez"));
		// Tek oyunculu test dünyası op vermeyebilir: düğme VadiDisiSampiyonBaglantiTest'te (ayrılmış sunucu, op) de ölçülür
		if (op) kontrol("yerlesim: op'a tiklanir " + git, komutlar, komutlar.contains(git));
		else satir("op degil: tiklanir /vadi git olcumu atlandi");
		c.takeScreenshot(ekranOnEki + "secilemez");

		// Alanda seçim serbest ve kalır
		git(ad, YER.kx() + 88.5, YER.kz() + 68.5);
		c.waitTicks(3);
		sec(ad);
		c.waitTicks(40);
		String alanda = s.computeOnServer(sv -> secili(sv) + " icinde=" + VadiAlani.icinde(oyuncu(sv)));
		kontrol("yerlesim: alanda mac disi secim serbest ve kalir (antrenman)", alanda, alanda.equals(SAMPIYON + " icinde=true"));
		String doku0 = cizimDokusu();
		kontrol("yerlesim: alanda istemcide sampiyon skini", doku0, doku0.equals(SKIN));
		f5On("alanda-sampiyon");

		// Alandan çıkınca bırakılır; istemcide kendi skini
		int b0 = s.computeOnServer(sv -> VadiDisiSampiyon.birakilan);
		git(ad, 100.5, 0.5);
		t = bekle(20, sv -> !oyuncu(sv).hasAttached(Sampiyonlar.SECILI_SAMPIYON));
		c.waitTicks(10);
		int b1 = s.computeOnServer(sv -> VadiDisiSampiyon.birakilan);
		kontrol("yerlesim: alandan cikinca bir kez birakilir (tick " + t + ")", b1 - b0, t >= 0 && b1 == b0 + 1);
		boolean istemciSecili = c.computeOnClient(mc -> mc.player.hasAttached(Sampiyonlar.SECILI_SAMPIYON));
		String doku1 = cizimDokusu();
		kontrol("yerlesim: disarida istemcide secim yok, kendi skini", doku1 + " secili=" + istemciSecili, !istemciSecili && !doku1.equals(SKIN));
		f5On("disarida-kendi-skini");
		c.waitTicks(20);
		int b2 = s.computeOnServer(sv -> VadiDisiSampiyon.birakilan);
		kontrol("yerlesim: bir kez (sonraki tick'lerde yeniden yok)", b2 - b0, b2 == b1);

		// Kalkanı dolu dönen kadro (maç biterken çevrimdışıydı / sunucu çöktü): alanda girse de bırakılır
		git(ad, YER.kx() + 88.5, YER.kz() + 68.5);
		c.waitTicks(3);
		sec(ad);
		c.waitTicks(3);
		int m0 = s.computeOnServer(sv -> VadiDisiSampiyon.macSonuBirakilan);
		s.runOnServer(sv -> VadiDisiSampiyon.kadroDondu(oyuncu(sv)));
		t = bekle(10, sv -> !oyuncu(sv).hasAttached(Sampiyonlar.SECILI_SAMPIYON));
		int m1 = s.computeOnServer(sv -> VadiDisiSampiyon.macSonuBirakilan);
		kontrol("yerlesim: kalkanla donen kadro alanda da birakilir", (m1 - m0) + " tick " + t, t >= 0 && m1 == m0 + 1);

		// --- 3) Maç sonu: şampiyon bırakılır, eşyalar geri ---
		macaGir(ad);
		String macta = s.computeOnServer(sv -> secili(sv) + " icinde=" + VadiAlani.icinde(oyuncu(sv)) + " kalkan=" + Kalkan.kalkanda(oyuncu(sv))
				+ " kilic=" + oyuncu(sv).getInventory().getItem(0).is(Items.DIAMOND_SWORD));
		kontrol("yerlesim: macta sampiyon, Vadi alaninda, kalkanda (esyalar kasada)", macta, macta.equals(SAMPIYON + " icinde=true kalkan=true kilic=false"));
		int mm0 = s.computeOnServer(sv -> VadiDisiSampiyon.macSonuBirakilan);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		s.runCommand("vadi bitir");
		bekle(40, sv -> Mac.asama() == Mac.Asama.BEKLEME);
		c.waitTicks(10);
		String sonra = s.computeOnServer(sv -> secili(sv) + " " + esyalar(oyuncu(sv)) + " can=" + (int) oyuncu(sv).getMaxHealth()
				+ " birakilan=" + (VadiDisiSampiyon.macSonuBirakilan - mm0));
		satir("yerlesim mac sonu: " + sonra);
		kontrol("yerlesim: mac sonu sampiyon birakilir, esyalar ve can ust siniri geri", sonra,
				sonra.equals("- kilic=true gogus=true kalkan=false can=20 birakilan=1"));
		anahtar = c.computeOnClient(VadiDisiSampiyonTest::sohbetAnahtarlari);
		kontrol("yerlesim: mac sonu sohbette bilgi (vadidisi.mac_bitti)", anahtar, anahtar.contains("sampiyonlar.vadidisi.mac_bitti"));
		boolean istemci = c.computeOnClient(mc -> mc.player.hasAttached(Sampiyonlar.SECILI_SAMPIYON));
		kontrol("yerlesim: mac sonu istemcide secim yok (skin/model)", istemci, !istemci);

		// Sunucu duruşu maç sürerken: kadronun şampiyonu bırakılır, kalkan geri verir
		macaGir(ad);
		String sd = s.computeOnServer(sv -> {
			MacDurumu.sunucuDur(sv);
			return secili(sv) + " " + esyalar(oyuncu(sv)) + " asama=" + Mac.asama();
		});
		kontrol("yerlesim: sunucu durusunda sampiyon birakilir, esyalar geri", sd, sd.equals("- kilic=true gogus=true kalkan=false asama=BEKLEME"));
	}

	// --- Yardımcılar -------------------------------------------------------------------------------------------------------

	/** Eşya verir, bot + oyuncu kadroya, maç başlar, şampiyon kilitlenir, oyun başlar. */
	private void macaGir(String ad) {
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			p.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		});
		s.runCommand("vadi bot ekle kirmizi tas_dev kolay");
		c.waitTicks(5);
		s.runCommand("execute as " + ad + " run vadi katil mavi");
		c.waitTicks(2);
		String hata = s.computeOnServer(Mac::baslat);
		kontrol("mac: baslat", String.valueOf(hata), hata == null);
		c.waitTicks(3);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), SAMPIYON);
			Mac.kilitlendi(oyuncu(sv), SAMPIYON);
		});
		for (int t = 0; t < 600 && Mac.asama() != Mac.Asama.OYUN; t += 5) {
			s.runOnServer(sv -> Mac.secimSayaci(2));
			c.waitTicks(5);
		}
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(10);
		kontrol("mac: oyun basladi", Mac.asama().toString(), Mac.asama() == Mac.Asama.OYUN);
	}

	private void git(String ad, double x, double z) {
		s.runCommand("tp " + ad + " " + x + " -60 " + z + " 0 0");
	}

	/** Oyuncunun kendisi {@code /sampiyon sec} yazar (sunucu kapısından geçer). */
	private void sec(String ad) {
		s.runCommand("execute as " + ad + " run sampiyon sec " + SAMPIYON);
	}

	private static String secili(MinecraftServer sv) {
		String id = oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON);
		return id == null ? "-" : id;
	}

	private static String esyalar(ServerPlayer p) {
		return "kilic=" + p.getInventory().getItem(0).is(Items.DIAMOND_SWORD) + " gogus=" + p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE)
				+ " kalkan=" + Kalkan.kalkanda(p);
	}

	private String komut(String yol) {
		return s.computeOnServer(sv -> "/" + KomutDili.yol(KomutDili.dil(oyuncu(sv)), yol));
	}

	/** Önden üçüncü şahıs ekran görüntüsü (skin görünsün), HUD ve sohbet kapalı. */
	private void f5On(String ad) {
		c.runOnClient(mc -> {
			mc.gui.setScreen(null);
			mc.gui.hud.getChat().clearMessages(false);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		});
		c.waitTicks(5);
		c.takeScreenshot(ekranOnEki + ad);
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
	}

	/** Yerel oyuncunun gövdesini çizen doku (SkinOnceligiTest'teki gibi). */
	private String cizimDokusu() {
		return c.computeOnClient(mc -> {
			AvatarRenderer<?> cizici = (AvatarRenderer<?>) mc.getEntityRenderDispatcher().getRenderer(mc.player);
			AvatarRenderState d = (AvatarRenderState) ((net.minecraft.client.renderer.entity.EntityRenderer) cizici).createRenderState(mc.player, 1F);
			return cizici.getTextureLocation(d).toString();
		});
	}

	@SuppressWarnings("unchecked")
	private static List<Component> sohbet(Minecraft mc) throws ReflectiveOperationException {
		var f = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
		f.setAccessible(true);
		List<Component> l = new ArrayList<>();
		for (Object m : (List<Object>) f.get(mc.gui.hud.getChat())) l.add(((net.minecraft.client.multiplayer.chat.GuiMessage) m).content());
		return l;
	}

	/** Sohbetteki tıklanır komutlar (RunCommand). */
	private static List<String> sohbetKomutlari(Minecraft mc) {
		List<String> l = new ArrayList<>();
		try {
			for (Component icerik : sohbet(mc)) {
				icerik.visit((st, metin) -> {
					if (st.getClickEvent() instanceof ClickEvent.RunCommand r && !l.contains(r.command())) l.add(r.command());
					return java.util.Optional.empty();
				}, Style.EMPTY);
			}
		} catch (ReflectiveOperationException e) {
			l.add("yansima hatasi: " + e);
		}
		return l;
	}

	/** Sohbetteki çeviri anahtarları (iç içe argümanlar ve kardeşler dahil). */
	private static List<String> sohbetAnahtarlari(Minecraft mc) {
		List<String> l = new ArrayList<>();
		try {
			for (Component icerik : sohbet(mc)) anahtarlar(icerik, l);
		} catch (ReflectiveOperationException e) {
			l.add("yansima hatasi: " + e);
		}
		return l;
	}

	private static void anahtarlar(Component c, List<String> l) {
		if (c.getContents() instanceof TranslatableContents t) {
			l.add(t.getKey());
			for (Object a : t.getArgs()) if (a instanceof Component ac) anahtarlar(ac, l);
		}
		for (Component k : c.getSiblings()) anahtarlar(k, l);
	}
}
