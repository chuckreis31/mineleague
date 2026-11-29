package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.BuyuKalkani;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GeciciOznitelik;
import com.kuzencraft.sampiyonlar.champion.Golgeler;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yoldas;
import com.kuzencraft.sampiyonlar.champion.champions.KaraBuyucu;
import com.kuzencraft.sampiyonlar.champion.champions.KorKiz;
import com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Totem;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Maç başı temizliği (kullanıcı: kum havuzunda/seçimde Kor Kız ultisiyle çağrılan ayı maç başlayınca kaybolmuyor, koridora
 * gidip 1. seviyede düşmana saldırıyordu). Maç öncesi bırakılan her şey (ayı, gölge, alan, totem, kalkan, büyü kalkanı,
 * yavaşlatma, süreli öznitelik, Kara Büyücü gücü, Piromani yükü, bekleme, istemci görselleri) maç başlayınca gitmeli;
 * maç sonunda (iptal) da maçtan kalanlar temizlenmeli.
 */
@Katman(Katman.HIZLI)
public class MacBasiTest extends TestTabani {
	private static final net.minecraft.resources.Identifier HIZ = Sampiyonlar.id("macbasi_test_hiz");
	private static net.minecraft.world.entity.LivingEntity YUTULAN;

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
			com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(40.5, -60, 40.5, 180);
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			c.waitTicks(3);

			// --- Kum havuzu (maç dışı): ortak yardımcılarla kalıcı izler ---
			s.runCommand("tp @p 10.5 -60 10.5 0 0");
			c.waitTicks(3);
			int gorselId = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Vec3 o = p.position();
				Golgeler.olustur(p, "test", o.add(2, 0, 0), o.add(2, 0, 0), 0, 4000, 0, 0);
				Alan.koy(new Alan(p, o.add(0, 0, 3), 2, 4000));
				Totemler.olustur(p.level(), o.add(-2, 0, 0), Takimlar.MAVI, false, p.getUUID(), 4000);
				Destek.kalkan(p, 300, 4000);
				KitleKontrol.yavaslat(p, 4000, 0.5); // büyü kalkanı KK'yi engeller: önce
				BuyuKalkani.ver(p, 200, 4000);
				GeciciOznitelik.ekle(p, Attributes.MOVEMENT_SPEED, HIZ, 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, 4000);
				p.setAttached(KaraBuyucu.GUC, 77);
				// Yeni ortak kalıcı nesneler: geçici arazi (Kıyamet halkası) ve yönlü kalkan (Kırılmaz)
				com.kuzencraft.sampiyonlar.champion.GeciciDuvar.halka(p.level(), o.add(0, 0, -8), 3, 2,
						net.minecraft.world.level.block.Blocks.CALCITE.defaultBlockState(), 4000);
				com.kuzencraft.sampiyonlar.champion.YonluKalkan.ver(p, new Vec3(0, 0, 1), 0.5, 2, 4000, true);
				// Parti 16: kamuflaj (oyuncu) ve yutma (oyuncu bir kuklayı yutmuş)
				com.kuzencraft.sampiyonlar.champion.Kamuflaj.ver(p, 4000, 5);
				YUTULAN = com.kuzencraft.sampiyonlar.champion.Kukla.koy(p.level(), o.add(-3, 0, -3), 0, null, false);
				com.kuzencraft.sampiyonlar.champion.Yutma.yut(p, YUTULAN, 4000, false);
				return GorselEfekt.yer(p.level(), KorKiz.STIL_KZ_AURA, o.add(0, 0, 3), 2, 4000);
			});
			c.waitTicks(5);
			// Bit maskesi: eksik olan parça ölçümde görünür (127 = hepsi var)
			int once = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return (Golgeler.golgeler(p).isEmpty() ? 0 : 1) | (alanSayisi(p) > 0 ? 2 : 0) | (totemSayisi(sv) > 0 ? 4 : 0)
						| (p.getAbsorptionAmount() > 0 ? 8 : 0) | (BuyuKalkani.aktif(p) ? 16 : 0) | (KitleKontrol.yavaslamaOrani(p) > 0 ? 32 : 0)
						| (KaraBuyucu.guc(p) == 77 ? 64 : 0)
						| (com.kuzencraft.sampiyonlar.champion.GeciciDuvar.aktifSayisi() > 0 ? 256 : 0)
						| (com.kuzencraft.sampiyonlar.champion.YonluKalkan.aktif(p) ? 512 : 0)
						| (com.kuzencraft.sampiyonlar.champion.Kamuflaj.aktif(p) ? 1024 : 0)
						| (com.kuzencraft.sampiyonlar.champion.Yutma.yutulduMu(YUTULAN) ? 2048 : 0);
			}) | (c.computeOnClient(mc -> EfektMotoru.kimlikVar(gorselId)) ? 128 : 0);
			kontrol("on kosul: kum havuzunda golge, alan, totem, kalkan, buyu kalkani, yavaslama, guc, gorsel, gecici arazi, yonlu kalkan, kamuflaj, yutma var",
					once, once == 4095);

			// Parti 10: görünmez tuzak (mantar), körlük, asgari can eşiği
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				com.kuzencraft.sampiyonlar.champion.GizliTuzak.koy(p, p.position().add(3, 0, -3), "test", 20, 4000, 1, 6, 3, 2, 0, null);
				com.kuzencraft.sampiyonlar.champion.Korluk.ver(p, 4000);
				com.kuzencraft.sampiyonlar.champion.OlumEsigi.ver(p, 50, 4000);
			});
			int p10Once = s.computeOnServer(sv -> (com.kuzencraft.sampiyonlar.champion.GizliTuzak.canli().isEmpty() ? 0 : 1)
					| (com.kuzencraft.sampiyonlar.champion.Korluk.korMu(oyuncu(sv)) ? 2 : 0)
					| (com.kuzencraft.sampiyonlar.champion.OlumEsigi.aktif(oyuncu(sv)) ? 4 : 0));
			kontrol("on kosul: kum havuzunda mantar, korluk, olum esigi var", p10Once, p10Once == 7);

			// Parti 12: maç boyu kalıcı yükler (Emici Darbe, Ziyafet; ortak KaliciYuk) + Ziyafet büyümesi kum havuzunda birikir
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				ModNetworking.sec(p, "doymaz_canavar");
				com.kuzencraft.sampiyonlar.champion.KaliciYuk.ayarla(p, "kum_bilgesi.q", 40);
				com.kuzencraft.sampiyonlar.champion.KaliciYuk.ayarla(p, "doymaz_canavar.yigin", 3);
				com.kuzencraft.sampiyonlar.champion.KaliciYuk.ayarla(p, "doymaz_canavar.boyut", 0.3);
			});
			c.waitTicks(3);
			double[] p12Once = s.computeOnServer(sv -> new double[] {
					com.kuzencraft.sampiyonlar.champion.KaliciYuk.al(oyuncu(sv), "kum_bilgesi.q"),
					com.kuzencraft.sampiyonlar.champion.champions.DoymazCanavar.yigin(oyuncu(sv)),
					oyuncu(sv).getAttributeValue(Attributes.SCALE)});
			kontrol("on kosul (Parti 12): kalici yukler 40 + 3, boy 1,3", p12Once[0] * 10 + p12Once[1],
					p12Once[0] == 40 && p12Once[1] == 3 && Math.abs(p12Once[2] - 1.3) < 0.01);

			// --- Seçim aşaması: Kor Kız kilitlenir (kum havuzu statları, seviye 18) ve ayıyı çağırır ---
			String hata = s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			kontrol("baslat: secim asamasi", hata == null ? 1 : 0, hata == null && Mac.asama() == Mac.Asama.SECIM);
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kor_kiz"));
			s.runCommand("tp @p 0.5 -60 0.5 0 11");
			c.waitTicks(2);
			s.runOnServer(sv -> {
				KorKiz.piromaniAyarla(durum(sv), 3);
				AbilityManager.useAbility(oyuncu(sv), new YetenekKullanPayload(3, 0, 0));
			});
			c.waitTicks(10);
			int[] secimde = s.computeOnServer(sv -> new int[] {yoldasSayisi(sv), durum(sv).statlar.seviye, durum(sv).sayaclar[3],
					Mac.asama() == Mac.Asama.SECIM ? 1 : 0});
			kontrol("secimde: seviye 18 Kor Kiz ayiyi cagirdi, R beklemede", secimde[0],
					secimde[0] == 1 && secimde[1] == 18 && secimde[2] > 0 && secimde[3] == 1);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.takeScreenshot("macbasi-secimde-ayi");

			// --- Maç başlar: hepsi gitmiş olmalı ---
			for (int i = 0; i < 20 && Mac.asama() != Mac.Asama.OYUN; i++) c.waitTicks(10);
			kontrol("oyun asamasi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			int[] sonra = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				PlayerState d = durum(sv);
				return new int[] {yoldasSayisi(sv), Golgeler.golgeler(p).size(), alanSayisi(p), totemSayisi(sv),
						(int) Math.ceil(p.getAbsorptionAmount()), (int) Math.ceil(Destek.kalkanToplami(p)), BuyuKalkani.aktif(p) ? 1 : 0,
						(int) Math.round(KitleKontrol.yavaslamaOrani(p) * 100), GeciciOznitelik.kalan(p, Attributes.MOVEMENT_SPEED, HIZ),
						KaraBuyucu.guc(p), KorKiz.piromani(d), d.sayaclar[3], d.statlar.seviye};
			});
			kontrol("mac basi: ayi yok", sonra[0], sonra[0] == 0);
			kontrol("mac basi: golge yok", sonra[1], sonra[1] == 0);
			kontrol("mac basi: alan yok", sonra[2], sonra[2] == 0);
			kontrol("mac basi: totem yok", sonra[3], sonra[3] == 0);
			kontrol("mac basi: kalkan yok (emilim + kayit)", sonra[4] + sonra[5], sonra[4] == 0 && sonra[5] == 0);
			kontrol("mac basi: buyu kalkani yok", sonra[6], sonra[6] == 0);
			kontrol("mac basi: yavaslama yok", sonra[7], sonra[7] == 0);
			kontrol("mac basi: sureli oznitelik yok", sonra[8], sonra[8] == 0);
			kontrol("mac basi: Kara Buyucu gucu sifir", sonra[9], sonra[9] == 0);
			kontrol("mac basi: Piromani yuku sifir", sonra[10], sonra[10] == 0);
			kontrol("mac basi: R beklemesi sifir", sonra[11], sonra[11] == 0);
			kontrol("mac basi: seviye 1", sonra[12], sonra[12] == 1);
			double[] p12Sonra = s.computeOnServer(sv -> new double[] {
					com.kuzencraft.sampiyonlar.champion.KaliciYuk.al(oyuncu(sv), "kum_bilgesi.q"),
					com.kuzencraft.sampiyonlar.champion.KaliciYuk.al(oyuncu(sv), "doymaz_canavar.yigin"),
					oyuncu(sv).getAttributeValue(Attributes.SCALE)});
			kontrol("mac basi (Parti 12): kalici yukler sifir, boy 1", p12Sonra[0] * 10 + p12Sonra[1],
					p12Sonra[0] == 0 && p12Sonra[1] == 0 && Math.abs(p12Sonra[2] - 1) < 0.01);
			int[] yeniParcalar = s.computeOnServer(sv -> new int[] {com.kuzencraft.sampiyonlar.champion.GeciciDuvar.aktifSayisi(),
					sv.overworld().getBlockState(net.minecraft.core.BlockPos.containing(13.5, -59.5, 2.5)).isAir() ? 0 : 1,
					com.kuzencraft.sampiyonlar.champion.YonluKalkan.aktif(oyuncu(sv)) ? 1 : 0});
			kontrol("mac basi: gecici arazi kalkti, bloklar eski haline dondu", yeniParcalar[0] * 10 + yeniParcalar[1],
					yeniParcalar[0] == 0 && yeniParcalar[1] == 0);
			kontrol("mac basi: yonlu kalkan yok", yeniParcalar[2], yeniParcalar[2] == 0);
			int p10Sonra = s.computeOnServer(sv -> (com.kuzencraft.sampiyonlar.champion.GizliTuzak.canli().isEmpty() ? 0 : 1)
					| (com.kuzencraft.sampiyonlar.champion.Korluk.korMu(oyuncu(sv)) ? 2 : 0)
					| (com.kuzencraft.sampiyonlar.champion.OlumEsigi.aktif(oyuncu(sv)) ? 4 : 0));
			kontrol("mac basi: mantar, korluk, olum esigi yok", p10Sonra, p10Sonra == 0);
			boolean[] p16 = s.computeOnServer(sv -> new boolean[] {com.kuzencraft.sampiyonlar.champion.Kamuflaj.aktif(oyuncu(sv)),
					com.kuzencraft.sampiyonlar.champion.Yutma.yutulduMu(YUTULAN), com.kuzencraft.sampiyonlar.champion.Dokunulmazlik.aktif(YUTULAN)});
			kontrol("mac basi: kamuflaj yok, yutulan birakildi (dokunulmazlik yok)", p16[0] || p16[1] || p16[2] ? 1 : 0, !p16[0] && !p16[1] && !p16[2]);
			boolean gorselGitti = c.computeOnClient(mc -> !EfektMotoru.kimlikVar(gorselId));
			kontrol("mac basi: istemcideki sure gorsel silindi", gorselGitti ? 1 : 0, gorselGitti);
			c.waitTicks(60);
			int geriGeldi = s.computeOnServer(MacBasiTest::yoldasSayisi);
			kontrol("mac basi: 3 sn sonra da ayi yok", geriGeldi, geriGeldi == 0);
			c.takeScreenshot("macbasi-temiz");

			// --- Maç sonu (iptal): maçta bırakılanlar da kalkar, kum havuzuna (seviye 18) dönülür ---
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Alan.koy(new Alan(p, p.position(), 2, 4000));
				Destek.kalkan(p, 300, 4000);
				KitleKontrol.yavaslat(p, 4000, 0.5);
				KorKiz.piromaniAyarla(durum(sv), 2);
			});
			c.waitTicks(3);
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			int[] bitti = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				PlayerState d = durum(sv);
				return new int[] {alanSayisi(p), (int) Math.ceil(Destek.kalkanToplami(p)), (int) Math.round(KitleKontrol.yavaslamaOrani(p) * 100),
						d == null ? -1 : KorKiz.piromani(d), d == null ? -1 : d.statlar.seviye};
			});
			kontrol("mac sonu: alan, kalkan, yavaslama, yuk temiz", bitti[0] + bitti[1] + bitti[2] + bitti[3],
					bitti[0] == 0 && bitti[1] == 0 && bitti[2] == 0 && bitti[3] == 0);
			kontrol("mac sonu: kum havuzu seviye 18", bitti[4], bitti[4] == 18);
			s.runCommand("execute as @p run vadi ayril");
		}
		com.kuzencraft.sampiyonlar.mac.Minyonlar.dalgalarKapali = false;
		if (!hatalar.isEmpty()) throw new AssertionError("Maç başı testleri başarısız: " + hatalar);
	}

	private static int yoldasSayisi(MinecraftServer sv) {
		int n = 0;
		for (var level : sv.getAllLevels()) {
			for (var e : level.getAllEntities()) if (e instanceof Yoldas && e.isAlive()) n++;
		}
		return n;
	}

	private static int totemSayisi(MinecraftServer sv) {
		return sv.overworld().getEntitiesOfClass(Totem.class, new AABB(-100, -100, -100, 100, 100, 100), e -> e.isAlive()).size();
	}

	private static int alanSayisi(ServerPlayer p) {
		return (int) Alan.aktifler().stream().filter(a -> a.sahip == p).count();
	}

	protected static PlayerState durum(MinecraftServer s) {
		return AbilityManager.durum(oyuncu(s));
	}
}
