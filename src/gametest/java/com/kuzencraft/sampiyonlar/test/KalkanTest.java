package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.kalkan.EkYuvalar;
import com.kuzencraft.sampiyonlar.mac.kalkan.Kalkan;
import com.kuzencraft.sampiyonlar.mac.kalkan.KalkanHatasi;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Vadi kalkanı K1 (Ar-Ge 14 §1-3): oyuncu ve bot, dolu envanter + imleç + zanaat ızgarası, sahte "yabancı mod"
 * ({@link YabanciTestModu}: kendi özniteliği, etkisi, değiştiricileri), tabanı değişmiş vanilya özniteliği ile maça girer.
 * Seçimde: envanter boş, yabancı kalıcı/geçici değiştiriciler ve minecraft kalıcı değiştiricisi yok, minecraft geçicisi
 * duruyor, tabanlar varsayılan, yabancı etki ve maçın kullanmadığı vanilya etkisi yok. Maçta: yabancı değiştirici/etki
 * eklenemez (minecraft olanlar eklenir), dükkân çalışır, yerden eşya toplanmaz. Maç sonunda (iptal) her yuva bire bir
 * geri, kalıcı değiştiriciler ve tabanlar geri, maçta envantere giren eşya silinmez. İkinci maç: envanter doluyken taşanlar
 * listeye, {@code /vadi kasa} ile alınır. Hata atan kap (Ar-Ge 15 F1): sahte ek yuva modu ve hata atan etki/stat aşamalarıyla
 * giriş-çıkışta eşya kaybolmaz ya da ikilenmez; kasa ortasında "çökme" sonrası diskten okunan kasayla her şey geri gelir.
 */
@Katman(Katman.ORTA)
public class KalkanTest extends TestTabani {
	private static final Identifier YABANCI_KALICI = YabanciTestModu.id("guc");
	private static final Identifier YABANCI_GECICI = YabanciTestModu.id("hiz");
	private static final Identifier YABANCI_OZ = YabanciTestModu.id("buyu_bonusu");
	private static final Identifier VANILYA_KALICI = Identifier.withDefaultNamespace("kalkan_test_kalici");
	private static final Identifier VANILYA_GECICI = Identifier.withDefaultNamespace("kalkan_test_gecici");

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 0.5, 90);
				VadiNoktalari.kaydet(sv, n);
			});
			String adim = gercekAd(s);
			s.runCommand("vadi bot ekle kirmizi tas_dev kolay");
			c.waitTicks(5);
			s.runCommand("execute as " + adim + " run vadi katil mavi");
			c.waitTicks(2);

			// --- Maç öncesi: "yabancı mod" durumu ---
			s.runOnServer(sv -> {
				yabanciHazirla(oyuncu(sv), true);
				yabanciHazirla(bot(), false);
			});
			// Ek yuva modu (Trinkets/Accessories) yalnız -PekMod ile yüklüyse: ilk yuvaya bir eşya
			String ekYuva = s.computeOnServer(sv -> {
				for (var en : EkYuvalar.hepsi(oyuncu(sv)).entrySet()) {
					if (en.getValue().boyut() == 0 || en.getKey().endsWith("#kozmetik")) continue;
					en.getValue().koy(0, new ItemStack(Items.GOLD_INGOT, 3));
					return en.getKey();
				}
				return null;
			});
			satir("ek yuva modlari: " + s.computeOnServer(sv -> EkYuvalar.kaynakAdlari()) + ", denenen yuva: " + ekYuva);
			c.waitTicks(2);
			Anlik once = s.computeOnServer(sv -> Anlik.al(oyuncu(sv)));
			Anlik botOnce = s.computeOnServer(sv -> Anlik.al(bot()));
			satir("once: " + once);
			kontrol("hazirlik: yabanci durum kuruldu", once.toString(), once.yuvalar.size() >= 4 && once.kalici.contains(YABANCI_KALICI.toString())
					&& once.etkiler.contains(YabanciTestModu.AD + ":ofke"));

			// --- Kalkana giriş: /vadi baslat (seçim) ---
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("baslat: secim", String.valueOf(hata), hata == null && Mac.asama() == Mac.Asama.SECIM);
			c.waitTicks(3);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(2);
			c.takeScreenshot("kalkan-giris");
			String secim = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return "kalkan=" + Kalkan.kalkanda(p) + " esya=" + esyaSayisi(p) + " imlec=" + p.containerMenu.getCarried().isEmpty()
						+ " izgara=" + p.inventoryMenu.getCraftSlots().isEmpty()
						+ " yabanciKalici=" + var(p, Attributes.ATTACK_DAMAGE, YABANCI_KALICI) + " yabanciGecici=" + var(p, Attributes.MOVEMENT_SPEED, YABANCI_GECICI)
						+ " mcKalici=" + var(p, Attributes.ARMOR, VANILYA_KALICI) + " mcGecici=" + var(p, Attributes.LUCK, VANILYA_GECICI)
						+ " canTaban=" + (int) p.getAttribute(Attributes.MAX_HEALTH).getBaseValue()
						+ " ozTaban=" + (int) p.getAttribute(YabanciTestModu.OZNITELIK).getBaseValue() + " ozDeg=" + var(p, YabanciTestModu.OZNITELIK, YABANCI_OZ)
						+ " ofke=" + p.hasEffect(YabanciTestModu.ETKI) + " guc=" + p.hasEffect(MobEffects.STRENGTH) + " hiz=" + p.hasEffect(MobEffects.SPEED);
			});
			kontrol("secim: kasa, envanter/imlec/izgara bos, yabanci ve mc kalici degistirici yok, mc gecici duruyor, tabanlar varsayilan, yabanci etki yok",
					secim, secim.equals("kalkan=true esya=0 imlec=true izgara=true yabanciKalici=false yabanciGecici=false mcKalici=false mcGecici=true"
							+ " canTaban=20 ozTaban=0 ozDeg=false ofke=false guc=false hiz=true"));
			String botSecim = s.computeOnServer(sv -> "kalkan=" + Kalkan.kalkanda(bot()) + " esya=" + esyaSayisi(bot())
					+ " yabanciKalici=" + var(bot(), Attributes.ATTACK_DAMAGE, YABANCI_KALICI));
			kontrol("secim: bot da kalkanda", botSecim, botSecim.equals("kalkan=true esya=0 yabanciKalici=false"));
			if (ekYuva != null) {
				String ekSecim = s.computeOnServer(sv -> ekYuvaDurumu(oyuncu(sv), ekYuva));
				kontrol("secim: ek yuva bos, kasada", ekSecim, ekSecim.equals("bos kasada"));
			}

			// --- Oyun ---
			s.runOnServer(sv -> {
				ModNetworking.sec(oyuncu(sv), "kasif");
				Mac.kilitlendi(oyuncu(sv), "kasif");
			});
			for (int t = 0; t < 400 && Mac.asama() != Mac.Asama.OYUN; t += 5) {
				s.runOnServer(sv -> Mac.secimSayaci(2));
				c.waitTicks(5);
			}
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(5);
			kontrol("oyun basladi", Mac.asama().toString(), Mac.asama() == Mac.Asama.OYUN);

			int engelOnce = s.computeOnServer(sv -> Kalkan.engellenenSayisi());
			String engel = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				p.getAttribute(Attributes.ATTACK_DAMAGE).addPermanentModifier(new AttributeModifier(YabanciTestModu.id("macta"), 5, AttributeModifier.Operation.ADD_VALUE));
				p.getAttribute(YabanciTestModu.OZNITELIK).addTransientModifier(new AttributeModifier(YabanciTestModu.id("macta2"), 5, AttributeModifier.Operation.ADD_VALUE));
				p.getAttribute(Attributes.LUCK).addTransientModifier(new AttributeModifier(Identifier.withDefaultNamespace("kalkan_test_macta"), 1, AttributeModifier.Operation.ADD_VALUE));
				boolean ofke = p.addEffect(new MobEffectInstance(YabanciTestModu.ETKI, 600));
				boolean parilti = p.addEffect(new MobEffectInstance(MobEffects.GLOWING, 600));
				return "yabanciKalici=" + var(p, Attributes.ATTACK_DAMAGE, YabanciTestModu.id("macta"))
						+ " kaliciListede=" + p.getAttribute(Attributes.ATTACK_DAMAGE).getPermanentModifiers().stream().anyMatch(m -> m.id().equals(YabanciTestModu.id("macta")))
						+ " yabanciGecici=" + var(p, YabanciTestModu.OZNITELIK, YabanciTestModu.id("macta2"))
						+ " mc=" + var(p, Attributes.LUCK, Identifier.withDefaultNamespace("kalkan_test_macta"))
						+ " ofke=" + ofke + "/" + p.hasEffect(YabanciTestModu.ETKI) + " parilti=" + parilti;
			});
			int engelSonra = s.computeOnServer(sv -> Kalkan.engellenenSayisi());
			kontrol("macta: yabanci degistirici ve etki eklenemez, minecraft olanlar eklenir", engel,
					engel.equals("yabanciKalici=false kaliciListede=false yabanciGecici=false mc=true ofke=false/false parilti=true"));
			kontrol("macta: engellenenler sayildi", engelSonra - engelOnce, engelSonra - engelOnce >= 3);

			// Dükkân kasadan etkilenmez
			String dukkan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Statlar st = AbilityManager.durum(p).statlar;
				Mac.istatistik(p).altin = 5000;
				double ad = st.ad();
				String h = Dukkan.satinAl(p, "uzun_kilic");
				return h + " ad+" + Math.round(st.ad() - ad) + " esya=" + Mac.istatistik(p).esyalar.contains("uzun_kilic");
			});
			kontrol("macta: dukkan calisir (uzun kilic)", dukkan, dukkan.startsWith("null ad+") && !dukkan.startsWith("null ad+0") && dukkan.endsWith("esya=true"));

			// Yerden eşya toplanmaz
			int elmasId = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				ItemEntity e = new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), new ItemStack(Items.DIAMOND));
				e.setNoPickUpDelay();
				p.level().addFreshEntity(e);
				return e.getId();
			});
			c.waitTicks(20);
			String toplama = s.computeOnServer(sv -> "envanterde=" + oyuncu(sv).getInventory().contains(new ItemStack(Items.DIAMOND))
					+ " yerde=" + (oyuncu(sv).level().getEntity(elmasId) != null));
			kontrol("macta: kalkandaki oyuncu yerden esya toplamaz", toplama, toplama.equals("envanterde=false yerde=true"));
			s.runOnServer(sv -> {
				var e = oyuncu(sv).level().getEntity(elmasId);
				if (e != null) e.discard();
				oyuncu(sv).getInventory().setItem(20, new ItemStack(Items.BREAD, 3)); // maçta envantere giren eşya (komut, başka mod)
			});

			// --- Maç biter (iptal = /vadi bitir): her şey bire bir geri; bot maçla birlikte oyundan çıkar (kalkanı ondan önce geri verilir) ---
			ServerPlayer botu = s.computeOnServer(sv -> bot());
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			Anlik sonra = s.computeOnServer(sv -> Anlik.al(oyuncu(sv)));
			Anlik botSonra = s.computeOnServer(sv -> Anlik.al(botu));
			int kalanBot = s.computeOnServer(sv -> Botlar.hepsi().size());
			kontrol("bitis: bot oyundan cikti", kalanBot, kalanBot == 0);
			satir("sonra: " + sonra);
			kontrol("bitis: kalkan kalkti", sonra.kalkan, !sonra.kalkan && !botSonra.kalkan);
			kontrol("bitis: her yuva bire bir geri (envanter, zirh, ikinci el)", sonra.yuvalar.toString(), yuvalarAyni(once, sonra));
			String ek = s.computeOnServer(sv -> {
				Inventory inv = oyuncu(sv).getInventory();
				return "elma=" + inv.contains(new ItemStack(Items.APPLE)) + " cubuk=" + inv.contains(new ItemStack(Items.STICK))
						+ " ekmek=" + inv.getItem(20).is(Items.BREAD) + " elmas=" + inv.contains(new ItemStack(Items.DIAMOND));
			});
			kontrol("bitis: imlec ve izgara envantere, maçta giren ekmek silinmedi", ek, ek.equals("elma=true cubuk=true ekmek=true elmas=false"));
			kontrol("bitis: kalici degistiriciler (yabanci + minecraft) geri", sonra.kalici.toString(), sonra.kalici.equals(once.kalici));
			String etkiDeg = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return "hiz=" + var(p, Attributes.MOVEMENT_SPEED, Identifier.withDefaultNamespace("effect.speed")) + " guc=" + var(p, Attributes.ATTACK_DAMAGE, Identifier.withDefaultNamespace("effect.strength"))
						+ " ofke=" + var(p, Attributes.ATTACK_DAMAGE, YabanciTestModu.id("ofke_gucu"));
			});
			kontrol("bitis: biten/kaldirilan etkilerin degistiricisi geri gelmez (sahipsiz kalmaz)", etkiDeg, etkiDeg.equals("hiz=false guc=false ofke=false"));
			kontrol("bitis: tabanlar geri", sonra.tabanlar.toString(), sonra.tabanlar.equals(once.tabanlar));
			String gecici = s.computeOnServer(sv -> "yabanciGecici=" + var(oyuncu(sv), Attributes.MOVEMENT_SPEED, YABANCI_GECICI)
					+ " mcGecici=" + var(oyuncu(sv), Attributes.LUCK, VANILYA_GECICI) + " engellenenYok=" + !var(oyuncu(sv), Attributes.ATTACK_DAMAGE, YabanciTestModu.id("macta")));
			kontrol("bitis: yabanci gecici saklanmaz (kaynagi yeniden ekler), mc gecici duruyor, engellenen yok", gecici,
					gecici.equals("yabanciGecici=false mcGecici=true engellenenYok=true"));
			if (ekYuva != null) {
				String ekSonra = s.computeOnServer(sv -> ekYuvaDurumu(oyuncu(sv), ekYuva));
				kontrol("bitis: ek yuva geri", ekSonra, ekSonra.equals("altin3 -"));
			}
			kontrol("bitis: bot da bire bir geri", botSonra.yuvalar + " " + botSonra.kalici, yuvalarAyni(botOnce, botSonra) && botSonra.kalici.equals(botOnce.kalici));

			// --- İkinci maç: envanter doluyken taşanlar listeye, /vadi kasa ile gelir ---
			hata = s.computeOnServer(Mac::baslat);
			kontrol("ikinci mac: baslat", String.valueOf(hata), hata == null);
			c.waitTicks(3);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			int kasadaki = s.computeOnServer(sv -> oyuncu(sv).getAttached(Kalkan.KASA).esyalar().size());
			s.runOnServer(sv -> {
				Inventory inv = oyuncu(sv).getInventory();
				for (int i = 0; i < 36; i++) inv.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
			});
			s.runOnServer(Mac::iptal);
			c.waitTicks(3);
			String tasan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				return "kalkan=" + Kalkan.kalkanda(p) + " tasan=" + p.getAttachedOrElse(Kalkan.TASAN, List.of()).size()
						+ " gogus=" + p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE) + " kalkanEl=" + p.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.SHIELD);
			});
			satir("ikinci mac kasasi: " + kasadaki + " esya");
			// kasa: kılıç, toprak, elma, çubuk, ekmek (ana envanter) + göğüslük, kalkan (kendi yuvaları boş: yerine)
			kontrol("tasan: ana envanter doluyken 5 esya listeye, zirh ve ikinci el yerine", tasan, tasan.equals("kalkan=false tasan=5 gogus=true kalkanEl=true"));
			s.runOnServer(sv -> {
				Inventory inv = oyuncu(sv).getInventory();
				for (int i = 0; i < 36; i++) inv.setItem(i, ItemStack.EMPTY);
			});
			s.runCommand("execute as " + adim + " run vadi kasa");
			c.waitTicks(2);
			String alinan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Inventory inv = p.getInventory();
				return "tasan=" + p.getAttachedOrElse(Kalkan.TASAN, List.of()).size() + " kilic=" + inv.contains(new ItemStack(Items.DIAMOND_SWORD))
						+ " toprak=" + inv.countItem(Items.DIRT) + " ekmek=" + inv.countItem(Items.BREAD);
			});
			kontrol("/vadi kasa: taşanlar envantere", alinan, alinan.equals("tasan=0 kilic=true toprak=64 ekmek=3"));

			hataAtanKap();
			s.runCommand("vadi bot temizle");
		}
		bitir("Vadi kalkanı");
	}

	/**
	 * Ar-Ge 15 F1, kasa atomik: sahte ek yuva modu ({@link EkYuvalar#testKaynagi}) dört kapla ve etki/stat aşamaları hata
	 * atarken hiçbir eşya kaybolmaz ya da ikilenmez. (1) Giriş: boşaltırken hata atan kap eşyasını tutar (kasada değil),
	 * yazıp hata atan kabınki kasada, okunamayan kap atlanır; çıkış: geri koyarken hata atan kabınki envantere, yazıp hata
	 * atan kap eşyasını yerinde bulur (envantere ikinci kopya yok). (2) Sunucunun kasa ortasında düşmesi: envanter kaydedilip
	 * boşaltıldıktan sonra hata; kasa oyuncu verisine kodlanıp geri okunur (diskten açılış) ve o kasayla geri verilir.
	 */
	private void hataAtanKap() {
		Map<String, HataliKap> kaplar = new LinkedHashMap<>();
		kaplar.put("A", new HataliKap(false, true, false, false)); // boşaltırken hata (yazmadan)
		kaplar.put("B", new HataliKap(false, false, true, false)); // her yazışta önce yazar, sonra hata
		kaplar.put("C", new HataliKap(true, false, false, false)); // okunamaz
		kaplar.put("D", new HataliKap(false, false, false, true)); // geri koyarken hata (yazmadan)
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			java.util.UUID kimlik = p.getUUID();
			EkYuvalar.testKaynagi = o -> o.getUUID().equals(kimlik) ? Map.copyOf(kaplar) : Map.of();
			hataliHazirla(p, kaplar);
			KalkanHatasi.testHatasi = "etki,stat";
		});
		String once = s.computeOnServer(sv -> konumlar(oyuncu(sv), kaplar));
		kontrol("hata atan kap: hazirlik", once, once.equals("kilic:env1 zumrut:env7 gogus:env1 altin:A3 kizil:B4 lapis:C5 kuvars:D6"));

		String hata = s.computeOnServer(Mac::baslat);
		kontrol("hata atan kap: baslat (aşama hataları maçı durdurmaz)", String.valueOf(hata), hata == null && Mac.asama() == Mac.Asama.SECIM);
		c.waitTicks(3);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		String giris = s.computeOnServer(sv -> "kalkan=" + Kalkan.kalkanda(oyuncu(sv)) + " " + konumlar(oyuncu(sv), kaplar));
		kontrol("hata atan kap: giriste her esya ya kasada ya yerinde (A tutar, B kasada, C atlanir)", giris,
				giris.equals("kalkan=true kilic:kasa1 zumrut:kasa7 gogus:kasa1 altin:A3 kizil:kasa4 lapis:C5 kuvars:kasa6"));
		String log = s.computeOnServer(sv -> "yakalanan=" + KalkanHatasi.yakalanan + " mod=" + KalkanHatasi.bildirildi(EkYuvalar.TEST_KAYNAK));
		kontrol("hata atan kap: hatalar yakalandi, kaynak mod adiyla loglandi", log, KalkanHatasi.yakalanan >= 5 && log.endsWith("mod=true"));

		s.runOnServer(Mac::iptal);
		c.waitTicks(3);
		String cikis = s.computeOnServer(sv -> "kalkan=" + Kalkan.kalkanda(oyuncu(sv)) + " " + konumlar(oyuncu(sv), kaplar));
		kontrol("hata atan kap: cikista hepsi bir kez (B yerinde, D envantere)", cikis,
				cikis.equals("kalkan=false kilic:env1 zumrut:env7 gogus:env1 altin:A3 kizil:B4 lapis:C5 kuvars:env6"));

		// (2) Sunucu kasa ortasında düşer: envanter kaydedildi + boşaltıldı, ek yuvalara hiç gelinmedi
		s.runOnServer(sv -> {
			hataliHazirla(oyuncu(sv), kaplar);
			KalkanHatasi.testHatasi = "esya-orta";
		});
		hata = s.computeOnServer(Mac::baslat);
		kontrol("cokme benzetimi: baslat", String.valueOf(hata), hata == null);
		c.waitTicks(3);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		String orta = s.computeOnServer(sv -> konumlar(oyuncu(sv), kaplar));
		kontrol("cokme benzetimi: bosaltilan envanter kasada, ek yuvalar yerinde", orta,
				orta.equals("kilic:kasa1 zumrut:kasa7 gogus:kasa1 altin:A3 kizil:B4 lapis:C5 kuvars:D6"));
		String disk = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, sv.registryAccess());
			Kalkan.Kasa k = p.getAttached(Kalkan.KASA);
			Kalkan.Kasa okunan = Kalkan.Kasa.CODEC.parse(ops, Kalkan.Kasa.CODEC.encodeStart(ops, k).getOrThrow()).getOrThrow();
			p.setAttached(Kalkan.KASA, okunan); // diskten açılmış gibi: geri verme okunan kasayla
			return ozet(k) + " | " + ozet(okunan);
		});
		String[] iki = disk.split(" \\| ");
		kontrol("cokme benzetimi: kasa oyuncu verisine yazilip geri okunuyor", disk, iki.length == 2 && iki[0].equals(iki[1]) && iki[0].split(",").length == 3);
		s.runOnServer(Mac::iptal);
		c.waitTicks(3);
		String son = s.computeOnServer(sv -> "kalkan=" + Kalkan.kalkanda(oyuncu(sv)) + " " + konumlar(oyuncu(sv), kaplar));
		kontrol("cokme benzetimi: diskteki kasayla her sey geri, kayip ve ikilenme yok", son,
				son.equals("kalkan=false kilic:env1 zumrut:env7 gogus:env1 altin:A3 kizil:B4 lapis:C5 kuvars:D6"));
		s.runOnServer(sv -> {
			KalkanHatasi.testHatasi = null;
			EkYuvalar.testKaynagi = null;
		});
	}

	/** Sahte ek yuva modunun tek yuvalı kabı: seçilen işte hata atar (başka modun kodu gibi). */
	private static final class HataliKap implements EkYuvalar.Kap {
		final SimpleContainer c = new SimpleContainer(1);
		final boolean okumaHatasi, bosaltmaHatasi, yazipHata, geriKoymaHatasi;

		HataliKap(boolean okumaHatasi, boolean bosaltmaHatasi, boolean yazipHata, boolean geriKoymaHatasi) {
			this.okumaHatasi = okumaHatasi;
			this.bosaltmaHatasi = bosaltmaHatasi;
			this.yazipHata = yazipHata;
			this.geriKoymaHatasi = geriKoymaHatasi;
		}

		@Override
		public int boyut() {
			if (okumaHatasi) throw new IllegalStateException("hatali_mod: okunamadi");
			return c.getContainerSize();
		}

		@Override
		public ItemStack al(int i) {
			return c.getItem(i);
		}

		@Override
		public void koy(int i, ItemStack s) {
			if (s.isEmpty() ? bosaltmaHatasi : geriKoymaHatasi) throw new IllegalStateException("hatali_mod: yazilamadi");
			c.setItem(i, s);
			if (yazipHata) throw new IllegalStateException("hatali_mod: yazdiktan sonra");
		}
	}

	private static final List<Item> IZLENEN = List.of(Items.DIAMOND_SWORD, Items.EMERALD, Items.IRON_CHESTPLATE, Items.GOLD_INGOT, Items.REDSTONE,
			Items.LAPIS_LAZULI, Items.QUARTZ);
	private static final List<String> IZLENEN_AD = List.of("kilic", "zumrut", "gogus", "altin", "kizil", "lapis", "kuvars");

	/** Envanter boş; kılıç, zümrüt, göğüslük envanterde, A-D kaplarında birer yığın; taşan listesi boş. */
	private static void hataliHazirla(ServerPlayer p, Map<String, HataliKap> kaplar) {
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) inv.setItem(i, ItemStack.EMPTY);
		p.containerMenu.setCarried(ItemStack.EMPTY);
		p.removeAttached(Kalkan.TASAN);
		inv.setItem(0, new ItemStack(Items.DIAMOND_SWORD));
		inv.setItem(5, new ItemStack(Items.EMERALD, 7));
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		kaplar.get("A").c.setItem(0, new ItemStack(Items.GOLD_INGOT, 3));
		kaplar.get("B").c.setItem(0, new ItemStack(Items.REDSTONE, 4));
		kaplar.get("C").c.setItem(0, new ItemStack(Items.LAPIS_LAZULI, 5));
		kaplar.get("D").c.setItem(0, new ItemStack(Items.QUARTZ, 6));
	}

	/** İzlenen her eşyanın nerede ve kaç tane olduğu: {@code ad:yer<adet>} (birden çok yerdeyse {@code +} ile). */
	private static String konumlar(ServerPlayer p, Map<String, HataliKap> kaplar) {
		List<String> l = new ArrayList<>();
		Kalkan.Kasa kasa = p.getAttached(Kalkan.KASA);
		for (int n = 0; n < IZLENEN.size(); n++) {
			Item e = IZLENEN.get(n);
			List<String> yer = new ArrayList<>();
			int env = p.getInventory().countItem(e);
			if (env > 0) yer.add("env" + env);
			for (var en : kaplar.entrySet()) {
				ItemStack s = en.getValue().c.getItem(0);
				if (s.is(e)) yer.add(en.getKey() + s.getCount());
			}
			int k = kasa == null ? 0 : kasa.esyalar().stream().filter(y -> y.esya().is(e)).mapToInt(y -> y.esya().getCount()).sum();
			if (k > 0) yer.add("kasa" + k);
			int t = p.getAttachedOrElse(Kalkan.TASAN, List.of()).stream().filter(x -> x.is(e)).mapToInt(ItemStack::getCount).sum();
			if (t > 0) yer.add("tasan" + t);
			l.add(IZLENEN_AD.get(n) + ":" + (yer.isEmpty() ? "YOK" : String.join("+", yer)));
		}
		return String.join(" ", l);
	}

	/** Kasanın karşılaştırılabilir özeti: {@code yer=eşya×adet}, virgülle. */
	private static String ozet(Kalkan.Kasa k) {
		if (k == null) return "-";
		List<String> l = new ArrayList<>();
		for (var y : k.esyalar()) l.add(y.yer() + "=" + BuiltInRegistries.ITEM.getKey(y.esya().getItem()).getPath() + "x" + y.esya().getCount());
		return String.join(",", l);
	}

	/** Oyuncu: dolu envanter, zırh, ikinci el, imleç, ızgara; yabancı ve minecraft değiştiricileri, tabanlar, etkiler. */
	private static void yabanciHazirla(ServerPlayer p, boolean tam) {
		Inventory inv = p.getInventory();
		inv.setItem(0, new ItemStack(Items.DIAMOND_SWORD));
		inv.setItem(7, new ItemStack(Items.DIRT, 64));
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		p.getAttribute(Attributes.ATTACK_DAMAGE).addPermanentModifier(new AttributeModifier(YABANCI_KALICI, 3, AttributeModifier.Operation.ADD_VALUE));
		if (!tam) return;
		p.containerMenu.setCarried(new ItemStack(Items.APPLE, 5));
		p.inventoryMenu.getCraftSlots().setItem(0, new ItemStack(Items.STICK, 2));
		p.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(YABANCI_GECICI, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		p.getAttribute(Attributes.ARMOR).addPermanentModifier(new AttributeModifier(VANILYA_KALICI, 4, AttributeModifier.Operation.ADD_VALUE));
		p.getAttribute(Attributes.LUCK).addTransientModifier(new AttributeModifier(VANILYA_GECICI, 1, AttributeModifier.Operation.ADD_VALUE));
		p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
		AttributeInstance oz = p.getAttribute(YabanciTestModu.OZNITELIK);
		oz.setBaseValue(5);
		oz.addPermanentModifier(new AttributeModifier(YABANCI_OZ, 7, AttributeModifier.Operation.ADD_VALUE));
		p.addEffect(new MobEffectInstance(YabanciTestModu.ETKI, 6000));
		p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 6000));
		p.addEffect(new MobEffectInstance(MobEffects.SPEED, 6000));
	}

	private static String ekYuvaDurumu(ServerPlayer p, String anahtar) {
		EkYuvalar.Kap kap = EkYuvalar.hepsi(p).get(anahtar);
		if (kap == null) return "kap yok";
		ItemStack s = kap.al(0);
		String yuva = s.isEmpty() ? "bos" : s.is(Items.GOLD_INGOT) ? "altin" + s.getCount() : s.toString();
		Kalkan.Kasa k = p.getAttached(Kalkan.KASA);
		return yuva + " " + (k == null ? "-" : k.esyalar().stream().anyMatch(y -> y.yer().equals("x:" + anahtar + ":0")) ? "kasada" : "kasada-degil");
	}

	private static ServerPlayer bot() {
		return Botlar.hepsi().getFirst();
	}

	private static boolean var(ServerPlayer p, Holder<Attribute> oz, Identifier id) {
		AttributeInstance o = p.getAttribute(oz);
		return o != null && o.hasModifier(id);
	}

	private static int esyaSayisi(ServerPlayer p) {
		int n = 0;
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) if (!inv.getItem(i).isEmpty()) n++;
		return n;
	}

	/** Önceki yuvaların hepsi sonra da aynı (eşya, adet, bileşenler). */
	private static boolean yuvalarAyni(Anlik once, Anlik sonra) {
		for (var en : once.yuvalar.entrySet()) {
			if (!en.getValue().equals(sonra.yuvalar.get(en.getKey()))) return false;
		}
		return !once.yuvalar.isEmpty();
	}

	/** Oyuncunun karşılaştırılan hâli. */
	record Anlik(boolean kalkan, TreeMap<Integer, String> yuvalar, List<String> kalici, TreeMap<String, Double> tabanlar, List<String> etkiler) {
		static Anlik al(ServerPlayer p) {
			TreeMap<Integer, String> y = new TreeMap<>();
			Inventory inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack s = inv.getItem(i);
				if (!s.isEmpty()) y.put(i, BuiltInRegistries.ITEM.getKey(s.getItem()) + "x" + s.getCount() + s.getComponentsPatch());
			}
			List<String> kalici = new ArrayList<>();
			TreeMap<String, Double> tabanlar = new TreeMap<>();
			for (Holder<Attribute> h : List.of(Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.LUCK, YabanciTestModu.OZNITELIK)) {
				AttributeInstance o = p.getAttribute(h);
				if (o == null) continue;
				// etki değiştiricileri (vanilya kalıcı listeye yazar) etkiyle gelir/gider: karşılaştırmaya girmez
				for (AttributeModifier m : o.getPermanentModifiers()) if (!m.id().getPath().startsWith("effect.") && !m.id().equals(YabanciTestModu.id("ofke_gucu"))) kalici.add(m.id().toString());
				tabanlar.put(h.getRegisteredName(), o.getBaseValue());
			}
			kalici.sort(null);
			List<String> etkiler = new ArrayList<>();
			for (MobEffectInstance e : p.getActiveEffects()) etkiler.add(e.getEffect().getRegisteredName());
			return new Anlik(Kalkan.kalkanda(p), y, kalici, tabanlar, etkiler);
		}
	}
}
