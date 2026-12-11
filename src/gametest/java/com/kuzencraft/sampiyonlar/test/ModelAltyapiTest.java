package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.efekt.CanCubugu;
import com.kuzencraft.sampiyonlar.client.model.Baglama;
import com.kuzencraft.sampiyonlar.client.model.ModelKaydi;
import com.kuzencraft.sampiyonlar.client.model.Modeller;
import com.kuzencraft.sampiyonlar.client.model.anim.AnimasyonDurumu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;

/**
 * 3B şampiyon modeli altyapısı (client/model): kayıtlar paket taramasıyla bulunuyor mu, tetikleyiciler (düz vuruş, yetenek,
 * geri çağırma) doğru klibi doğru sürede başlatıyor mu, başka bir oyuncunun (sahte oyuncu = bot yolu) animasyonu istemciye
 * ulaşıyor mu, bağlamayan şampiyonda eski davranış kalıyor mu, silah yalnız çizim durumunda mı (envanterde eşya yok), can
 * çubuğu model boyunu izliyor mu, dünyadan çıkınca oynayan klipler temizleniyor mu. Görüntü denetimi {@link ModelTest}'te.
 */
@Katman(Katman.HIZLI)
public class ModelAltyapiTest extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		if (System.getProperty("sampiyonlar.harita") != null) return;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			kayitlar();
			tetikleyiciler();
			baskaOyuncu();
			silahVeBoy();
			// Uzun bir klip oynarken dünyadan çık: IstemciDurumu.sifirla temizlemeli (aşağıda)
			s.runOnServer(sv -> ModelAnimasyon.yayinla(oyuncu(sv), ModelAnimasyon.GERI_CAGIRMA, 400));
			c.waitTicks(4);
			int once = c.computeOnClient(mc -> AnimasyonDurumu.oynayanSayisi());
			kontrol("dunyadan cikmadan once oynayan klip", once, once >= 1);
		}
		int sonra = c.computeOnClient(mc -> AnimasyonDurumu.oynayanSayisi());
		kontrol("dunyadan cikinca oynayan klip kalmadi (IstemciDurumu.sifirla)", sonra, sonra == 0);
		bitir("Model altyapısı");
	}

	/** Dört örnek model paket taramasıyla kayıtlı, türleri doğru; ortak kitaplığın süreleri veride. */
	private void kayitlar() {
		int sayi = c.computeOnClient(mc -> Modeller.sayi());
		kontrol("kayitli model sayisi (en az 4 ornek)", sayi, sayi >= 4);
		String[][] beklenen = {{"demir_boynuz", "INSAN"}, {"doymaz_canavar", "TAM"}, {"zehirli_izci", "MINIK"}, {"kral_muhafizi", "INSAN"}};
		for (String[] b : beklenen) {
			String tur = c.computeOnClient(mc -> {
				ModelKaydi k = Modeller.get(b[0]);
				return k == null ? "yok" : k.tur.name();
			});
			kontrol("model turu " + b[0], tur, tur.equals(b[1]));
		}
		boolean gizli = c.computeOnClient(mc -> Modeller.get("doymaz_canavar").oyuncuModeliGizli() && Modeller.get("zehirli_izci").oyuncuModeliGizli()
				&& !Modeller.get("kral_muhafizi").oyuncuModeliGizli() && !Modeller.get("demir_boynuz").oyuncuModeliGizli());
		kontrol("oyuncu modeli yalniz tam / minik turde gizli", gizli, gizli);
		int eksik = 0;
		for (Klip k : Klipler.HEPSI) {
			if (!LolVeri.animasyon().getAsJsonObject("mcKlipSuresi").has(k.ad)) eksik++;
		}
		kontrol("ortak kliplerin suresi veride (animasyon.json), eksik", eksik, eksik == 0);
		kontrol("ortak kitaplikta en az 8 klip", Klipler.HEPSI.length, Klipler.HEPSI.length >= 8);
		// Her modelin doku yerleşimi Java'yla uyumlu: çakışan / boyanmamış / taşan yüz yok (DokuDenetimi)
		java.util.List<String> sorunlar = c.computeOnClient(mc -> {
			java.util.List<String> out = new java.util.ArrayList<>();
			java.util.List<String> idler = new java.util.ArrayList<>(Modeller.kimlikler());
			java.util.Collections.sort(idler);
			for (String id : idler) {
				out.addAll(com.kuzencraft.sampiyonlar.client.model.DokuDenetimi.denetle(Modeller.get(id)));
				for (var b : Modeller.get(id).bicimler()) out.addAll(com.kuzencraft.sampiyonlar.client.model.DokuDenetimi.denetle(b)); // ikinci formlar
			}
			return out;
		});
		for (String sorun : sorunlar) satir("  doku: " + sorun);
		int yuz = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.model.DokuDenetimi.yuzSayisi(Modeller.get("doymaz_canavar")));
		kontrol("doku denetimi yuzleri tariyor (doymaz_canavar yuz sayisi)", yuz, yuz > 300);
		kontrol("model dokulari Java yerlesimiyle uyumlu (DokuDenetimi), sorun", sorunlar.size(), sorunlar.isEmpty());
	}

	/** Kral Muhafızı: düz vuruş, E, R ve geri çağırma bağlandığı klibi veriden gelen sürede başlatır; kesme çalışır. */
	private void tetikleyiciler() {
		hazirla("kral_muhafizi");
		c.runOnClient(mc -> mc.gui.setScreen(null));
		int ben = s.computeOnServer(sv -> oyuncu(sv).getId());
		int k = kukla(0, 2);
		c.waitTicks(3);
		// Düz vuruş: klip saldırı aralığından (20 / saldırı hızı tick) × mcDuzVurusOrani, sınırlar içinde
		int[] aralik = new int[1];
		s.runOnServer(sv -> {
			st(sv).sonrakiSaldiri = 0;
			long simdi = oyuncu(sv).level().getGameTime();
			OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, k));
			aralik[0] = (int) (st(sv).sonrakiSaldiri - simdi);
		});
		// Bağlanan klipler model dosyasından okunur (şampiyonun cilası klip adını değiştirebilir; düz vuruş sıralı olabilir)
		Baglama duz = km(ModelAnimasyon.DUZ_VURUS);
		bekleBaglama(ben, duz, 20);
		Klip vurus = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben));
		kontrol("duz vurus -> baglanan klip (" + duz.klip + ")", String.valueOf(vurus), duz.iceriyor(vurus));
		kontrol("duz vurus kuklaya hasar verdi (vurus gercekten oldu)", kayip(k), kayip(k) > 0);
		var a = LolVeri.animasyon();
		float beklenen = 20 * Math.max(a.get("mcDuzVurusEnKisa").getAsFloat(),
				Math.min(a.get("mcDuzVurusEnUzun").getAsFloat(), aralik[0] / 20F * a.get("mcDuzVurusOrani").getAsFloat()));
		float sure = c.computeOnClient(mc -> AnimasyonDurumu.toplamTick(ben));
		kontrol("duz vurus klip suresi = saldiri araligi (" + aralik[0] + " tick) x oran, beklenen " + beklenen, sure, Math.abs(sure - beklenen) < 0.01);
		// Klip oynarken çizim durumu: klip yazılı, vanilya savurma bastırılmış (üçüncü şahısta)
		c.runOnClient(mc -> {
			mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
			AnimasyonDurumu.testOran = 0.3F;
		});
		c.waitTicks(2);
		float[] durum = c.computeOnClient(mc -> {
			AvatarRenderState d = cizimDurumu(mc, mc.player);
			SampiyonRenderState ek = (SampiyonRenderState) d;
			return new float[] {ek.sampiyonlar$klip() == vurus ? 1 : 0, ek.sampiyonlar$klipSaniye(), d.swingAnimation,
					ek.sampiyonlar$model() == Modeller.get("kral_muhafizi") ? 1 : 0};
		});
		kontrol("cizim durumunda model kaydi ve klip yazili", durum[0] + durum[3], durum[0] == 1 && durum[3] == 1);
		kontrol("klip zamani dondurulan orana gore (0.3 x cizelge)", durum[1], Math.abs(durum[1] - 0.3F * vurus.tanim.lengthInSeconds()) < 1e-3);
		kontrol("klip oynarken vanilya savurma bastirildi", durum[2], durum[2] == 0);
		c.runOnClient(mc -> {
			AnimasyonDurumu.testOran = -1;
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		});
		// E (Yargı): döngülü dönme, toplam süre verideki "sure"
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		yetenek(2);
		Klip eKlip = km(2).klip;
		bekleKlip(ben, eKlip, 20);
		Klip e = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben));
		float eSure = c.computeOnClient(mc -> AnimasyonDurumu.toplamTick(ben));
		float eVeri = (float) LolVeri.get("kral_muhafizi").yetenek(2).d("sure", 1) * 20;
		kontrol("E -> baglanan dongulu klip (" + eKlip + ")", String.valueOf(e), e == eKlip && e.dongulu());
		kontrol("E klip suresi verideki sure (" + eVeri + " tick)", eSure, Math.abs(eSure - eVeri) < 0.01);
		// Geri çağırma: sunucunun yolladığı süre; kesme (dur) yalnız o tetikleyicinin klibini keser
		s.runOnServer(sv -> ModelAnimasyon.yayinla(oyuncu(sv), ModelAnimasyon.GERI_CAGIRMA, 160));
		Klip gKlip = km(ModelAnimasyon.GERI_CAGIRMA).klip;
		bekleKlip(ben, gKlip, 20);
		float gSure = c.computeOnClient(mc -> AnimasyonDurumu.toplamTick(ben));
		kontrol("geri cagirma -> " + gKlip + ", sure sunucudan (160 tick)", gSure, c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben)) == gKlip && gSure == 160);
		s.runOnServer(sv -> ModelAnimasyon.dur(oyuncu(sv), 3)); // başka tetikleyicinin kesmesi dokunmaz
		c.waitTicks(4);
		boolean suruyor = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben) == gKlip);
		kontrol("baska tetikleyicinin kesmesi kanali kesmedi", suruyor, suruyor);
		s.runOnServer(sv -> ModelAnimasyon.dur(oyuncu(sv), ModelAnimasyon.GERI_CAGIRMA));
		int t = 0;
		while (t++ < 20 && c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben) != null)) c.waitTick();
		boolean kesildi = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben) == null);
		kontrol("geri cagirma kesilince klip durdu", kesildi, kesildi);
		// Düz vuruşu bağlamayan şampiyon: bildirim gelir ama klip başlamaz, vanilya savurma kalır. Bütün şampiyonlar model
		// alınca böyle şampiyon kalmayabilir: o zaman denetim atlanır (eski davranışın yolu kodda duruyor).
		String baglamayan = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.champion.ChampionRegistry.all().stream()
				.map(com.kuzencraft.sampiyonlar.champion.Champion::id)
				.filter(id -> Modeller.get(id) == null || Modeller.get(id).baglama(ModelAnimasyon.DUZ_VURUS) == null)
				.sorted().findFirst().orElse(null));
		if (baglamayan == null) {
			satir("  her sampiyon duz vurusu bagliyor: baglamayan sampiyon denetimi atlandi");
			temizle();
			return;
		}
		temizle();
		hazirla(baglamayan);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		int k2 = kukla(0, 2);
		c.waitTicks(3);
		int yayin0 = s.computeOnServer(sv -> ModelAnimasyon.sayac);
		saldir(k2);
		bekle(20, sv -> kayip(sv, k2) > 0);
		c.waitTicks(4);
		int yayin = s.computeOnServer(sv -> ModelAnimasyon.sayac) - yayin0;
		boolean yok = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(ben) == null);
		kontrol("baglamayan sampiyonda da bildirim yayinlandi", yayin, yayin >= 1);
		kontrol("baglamayan sampiyonda klip baslamadi (eski davranis)", yok, yok);
		temizle();
	}

	/** Başka bir oyuncunun (sahte oyuncu: botların çizildiği yol) vuruşu ve yeteneği bu istemcide klip başlatır. */
	private void baskaOyuncu() {
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		int manken = s.computeOnServer(sv -> ModelTest.manken(sv, "AltyapiManken", "kral_muhafizi", 0.5, -60, 4.5, 180).getId());
		c.waitTicks(15);
		boolean geldi = c.computeOnClient(mc -> mc.level.getEntity(manken) != null && Modeller.get(mc.level.getEntity(manken)) != null);
		kontrol("baska oyuncunun modeli istemcide (secili sampiyon esitlendi)", geldi, geldi);
		// Gerçek yol: sahte oyuncu kuklaya düz vuruş yapar (OtomatikSaldiri → ModelAnimasyon → bu istemci)
		int k = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Kukla.koy(sv.overworld(),
				new net.minecraft.world.phys.Vec3(0.5, -60, 6), 0, com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI, false).getId());
		c.waitTicks(3);
		s.runOnServer(sv -> {
			ServerPlayer f = (ServerPlayer) sv.overworld().getEntity(manken);
			AbilityManager.durum(f).statlar.sonrakiSaldiri = 0;
			OtomatikSaldiri.dene(f, kuklaVarlik(sv, k));
		});
		Baglama duz = km(ModelAnimasyon.DUZ_VURUS);
		bekleBaglama(manken, duz, 20);
		Klip v = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(manken));
		kontrol("baska oyuncunun duz vurusu kuklaya isledi", kayip(k), kayip(k) > 0);
		kontrol("baska oyuncunun duz vurusu -> baglanan klip (yayin ulasti)", String.valueOf(v), duz.iceriyor(v));
		s.runOnServer(sv -> ModelAnimasyon.yayinla((ServerPlayer) sv.overworld().getEntity(manken), 3, 0));
		Klip rKlip = km(3).klip;
		bekleKlip(manken, rKlip, 20);
		Klip r = c.computeOnClient(mc -> AnimasyonDurumu.oynayan(manken));
		kontrol("baska oyuncunun R'si -> " + rKlip, String.valueOf(r), r == rKlip);
		// Çizim durumu: başka oyuncuda silah sağ elde, kol tutuş pozunda; sunucuda elinde eşya yok
		boolean[] silah = c.computeOnClient(mc -> {
			AvatarRenderState d = cizimDurumu(mc, mc.level.getEntity(manken));
			return new boolean[] {!d.rightHandItemState.isEmpty(), d.rightArmPose == net.minecraft.client.model.HumanoidModel.ArmPose.ITEM};
		});
		boolean bos = s.computeOnServer(sv -> ((ServerPlayer) sv.overworld().getEntity(manken)).getMainHandItem().isEmpty());
		kontrol("baska oyuncuda silah cizim durumunda, kol tutus pozunda", silah[0] && silah[1], silah[0] && silah[1]);
		kontrol("sunucuda eli bos (silah yalniz goruntu)", bos, bos);
		s.runOnServer(sv -> ModelTest.mankenKaldir(sv, manken));
		temizle();
	}

	/** Silah envantere girmez, gerçek eşya tutulunca çizilmez; can çubuğu görünen modelin tepesinde. */
	private void silahVeBoy() {
		hazirla("kral_muhafizi");
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(5);
		boolean envanterTemiz = s.computeOnServer(sv -> !oyuncu(sv).getInventory().contains(st -> st.is(Items.STICK)) && oyuncu(sv).getMainHandItem().isEmpty());
		kontrol("envantere esya verilmedi", envanterTemiz, envanterTemiz);
		boolean cizimde = c.computeOnClient(mc -> !cizimDurumu(mc, mc.player).rightHandItemState.isEmpty());
		kontrol("bos elde silah cizim durumunda", cizimde, cizimde);
		// Gerçek eşya tutunca vanilya davranışı: o eşya çizilir, bizim silah değil
		s.runOnServer(sv -> oyuncu(sv).getInventory().setItem(oyuncu(sv).getInventory().getSelectedSlot(), new net.minecraft.world.item.ItemStack(Items.APPLE)));
		c.waitTicks(5);
		boolean elma = c.computeOnClient(mc -> cizimDurumu(mc, mc.player).rightHandItemStack.is(Items.APPLE));
		kontrol("gercek esya tutulunca o cizilir (silah karismaz)", elma, elma);
		s.runOnServer(sv -> oyuncu(sv).getInventory().clearContent());
		// Boy: tam model 2,25 blok, minik 1,4 (şapkayla), insan kutu boyu; şampiyon bırakınca model ve silah gider
		double[] boy = new double[3];
		String[] idler = {"doymaz_canavar", "zehirli_izci", "kral_muhafizi"};
		for (int i = 0; i < 3; i++) {
			String id = idler[i];
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), id));
			c.waitTicks(8);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			boy[i] = c.computeOnClient(mc -> CanCubugu.tepe(mc.player));
		}
		kontrol("can cubugu tepesi: tam model 2.25", boy[0], Math.abs(boy[0] - 2.25) < 0.01);
		kontrol("can cubugu tepesi: minik 1.4", boy[1], Math.abs(boy[1] - 1.4) < 0.01);
		kontrol("can cubugu tepesi: insan = kutu boyu 1.8", boy[2], Math.abs(boy[2] - 1.8) < 0.01);
		// Tam / minik modelde üçüncü şahıs eline silah takılmaz (oyuncu kolu gizli); birinci şahıs kolu modelin kendisinin
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "zehirli_izci"));
		c.waitTicks(8);
		boolean minikEl = c.computeOnClient(mc -> cizimDurumu(mc, mc.player).rightHandItemState.isEmpty());
		kontrol("minik modelde oyuncu eline silah takilmadi", minikEl, minikEl);
		s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
		c.waitTicks(8);
		boolean sessiz = c.computeOnClient(mc -> {
			AvatarRenderState d = cizimDurumu(mc, mc.player);
			return ((SampiyonRenderState) d).sampiyonlar$model() == null && d.rightHandItemState.isEmpty() && Modeller.get(mc.player) == null;
		});
		kontrol("sampiyon yokken model / silah yok (sessiz mod)", sessiz, sessiz);
	}

	/** Kral Muhafızı modelinin bu tetikleyicideki bağlaması. */
	private Baglama km(int tetik) {
		return c.computeOnClient(mc -> Modeller.get("kral_muhafizi").baglama(tetik));
	}

	private void bekleBaglama(int varlik, Baglama b, int sinir) {
		int t = 0;
		while (t++ < sinir && c.computeOnClient(mc -> !b.iceriyor(AnimasyonDurumu.oynayan(varlik)))) c.waitTick();
	}

	/** Klip istemcide başlayana dek bekler (paket + bir tick). */
	private void bekleKlip(int varlik, Klip klip, int sinir) {
		int t = 0;
		while (t++ < sinir && c.computeOnClient(mc -> AnimasyonDurumu.oynayan(varlik) != klip)) c.waitTick();
	}

	/** Varlığın o anki çizim durumu (çizicinin çıkardığı; mixin'lerimiz uygulanmış). */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static AvatarRenderState cizimDurumu(Minecraft mc, Entity e) {
		net.minecraft.client.renderer.entity.EntityRenderer cizici = mc.getEntityRenderDispatcher().getRenderer(e);
		return (AvatarRenderState) cizici.createRenderState(e, 1F);
	}
}
