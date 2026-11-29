package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Kimlik;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.MinimapHud;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.KampBilgisi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.YapiYikimi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.KampPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Hazır Vadi haritasında iki iş:
 * <ol>
 *   <li><b>Minimapte kamplar</b> ({@link KampBilgisi}): sıradan kamplar, mavi/kırmızı güçlendirme, ejderha ve Baron
 *       işaretleri istemciye gelir; sis kuralı: sisteki kampı rakip temizlerse takım hâlâ dolu görür, görüşe girince boş
 *       görür; kendi temizlediği kamp her zaman bilinir ve doğma zamanı gelince kendiliğinden dolar; görüşte ölen kampın
 *       zamanı bilinir, sisteyken boş bulunanınki bilinmez; paket yalnız değişince gelir. Ekran görüntüleri:
 *       kamp-minimap-hepsi, kamp-minimap-sis, kamp-minimap-gordu.</li>
 *   <li><b>Kule kalıntısı engeli</b> ({@link YapiYikimi#ENGEL_BOY}): ayakta kulelerin taban izi ve koridor çizgisine
 *       uzaklığı ölçülür; engel kapalıyken mavi orta iç kulenin molozunun üstünden kırmızı minyon yürür mü (kullanıcının
 *       gördüğü hata), engel açıkken kırmızı orta iç kulenin kalıntısına mavi minyon çıkmaz ve takılmadan geçer. Bütün
 *       kuleler yıkılınca hepsinin taban izi bariyerli; oyuncu bariyeri kıramaz; maç sıfırlanınca kule geri gelir, bariyer
 *       kalkar. Ekran görüntüleri: kule-kalinti-engelsiz, kule-kalinti-engelli.</li>
 * </ol>
 */
@Katman(Katman.GECE)
public class KampKuleTest extends TestTabani {
	public KampKuleTest() {
		super("KAMP-KULE");
	}

	private TestServerContext sv;

	private static void yaz(String s) {
		System.out.println("[KAMP-KULE] " + s);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			sv = dunya.getServer();
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 90) {
				c.waitTicks(10);
				bekle += 10;
			}
			sv.runOnServer(s -> {
				VadiNoktalari.unut();
				Minyonlar.dalgalarKapali = true;
				Dukkan.pasifAltinKapali = true;
			});
			sv.runCommand("gamerule advance_time false");
			sv.runCommand("time set noon");
			sv.runCommand("execute as @p run vadi katil mavi");
			String hata = sv.computeOnServer(Mac::baslat);
			kontrol("mac basladi (secim)", hata, hata == null);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			sv.runOnServer(s -> ModNetworking.sec(oyuncu(s), "kasif"));
			int t = 0;
			while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 40) {
				c.waitTicks(10);
				t += 10;
			}
			kontrol("oyun basladi", Mac.asama(), Mac.asama() == Mac.Asama.OYUN);
			c.runOnClient(mc -> mc.gui.setScreen(null));

			kamplar(dunya);
			kuleler(dunya);

			sv.runOnServer(s -> {
				Minyonlar.dalgalarKapali = false;
				Dukkan.pasifAltinKapali = false;
				YapiYikimi.engelKapali = false;
			});
			sv.runCommand("execute as @p run vadi ayril");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("KampKuleTest: " + String.join("; ", hatalar));
	}

	// --- Kamplar ----------------------------------------------------------------------------------------------

	/** Orman.kamplar() içinde bu türün (x, z)'ye en yakın kampının dizini. */
	private static int kampDizini(String tur, double x, double z) {
		List<Orman.Kamp> l = Orman.kamplar();
		int en = -1;
		double enAz = Double.MAX_VALUE;
		for (int i = 0; i < l.size(); i++) {
			Orman.Kamp k = l.get(i);
			double d = Math.hypot(k.merkez.x - x, k.merkez.z - z);
			if (k.tur.equals(tur) && d < enAz) {
				enAz = d;
				en = i;
			}
		}
		return en;
	}

	/** İstemcinin bildiği: i. kamp canlı mı (yoksa null). */
	private Boolean istemci(int i) {
		return c.computeOnClient(mc -> {
			List<KampPayload.Kamp> l = MinimapHud.kamplar().kamplar();
			return i < l.size() ? l.get(i).canli() : null;
		});
	}

	private void tp(double x, double y, double z, float yaw, float pitch) {
		sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	/** Kampın bütün canavarlarını öldür: {@code oyuncudan} true ise öldüren oyuncu (takımı mavi), değilse sahipsiz. */
	private static void kampiOldur(MinecraftServer s, int i, boolean oyuncudan) {
		Orman.Kamp k = Orman.kamplar().get(i);
		ServerLevel level = VadiBoyutu.seviye(s);
		for (int tur = 0; tur < 5 && !k.uyeler().isEmpty(); tur++) { // kayalar bölünür: küçükleri de
			for (OrmanCanavari m : new ArrayList<>(k.uyeler())) {
				if (oyuncudan) {
					m.setHealth(1);
					Hasar.ver(oyuncu(s), m, 50, Hasar.Tur.GERCEK, true);
				} else {
					m.kill(level);
				}
			}
		}
	}

	private void kamplar(TestSingleplayerContext dunya) {
		// Oyuncu üste (kampların hiçbiri görüşte değil); kamplar 1:07'de hepsi doğmuş olsun
		Mac.oyunSuresiAyarla(70 * 20);
		c.waitTicks(30);
		int[] say = sv.computeOnServer(s -> new int[] {Orman.kamplar().size(), (int) Orman.kamplar().stream().filter(k -> k.dogacak() < 0).count()});
		kontrol("12 orman kampi, hepsi dogdu", say[0] + "/" + say[1], say[0] == 12 && say[1] == 12);
		String turler = c.computeOnClient(mc -> {
			int[] n = new int[8]; // 5-7: gözetleme noktaları (Iron Vale), aşağıdaki dökümde sayılmaz
			int canli = 0;
			for (KampPayload.Kamp k : MinimapHud.kamplar().kamplar()) {
				n[k.tur()]++;
				if (k.canli()) canli++;
			}
			return n[0] + "," + n[1] + "," + n[2] + "," + n[3] + "," + n[4] + " canli=" + canli;
		});
		// İlk doğuş herkesçe bilinir: sisteki kamplar da dolu; epikler henüz doğmadı (ejderha 5:00, larvalar 8:00)
		kontrol("istemcide 8 kamp + 2 mavi + 2 kirmizi guc + ejder + baron; 12 orman kampi dolu", turler, turler.equals("8,2,2,1,1 canli=12"));
		c.waitTicks(30);
		dunya.getConnection().waitForChunksRender();
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot("kamp-minimap-hepsi");

		int kurtKirmizi = sv.computeOnServer(s -> kampDizini("kurtlar", 103.5, 132.5));
		int kurbagaMavi = sv.computeOnServer(s -> kampDizini("kurbaga", 106.5, -24.5));
		int kayaMavi = sv.computeOnServer(s -> kampDizini("kayalar", 2.5, 89.5));

		// Paket yalnız değişince: 3 sn boyunca hiçbir şey değişmedi, yeni paket gelmez
		int alinan0 = c.computeOnClient(mc -> MinimapHud.kampPaketi);
		c.waitTicks(60);
		int alinan1 = c.computeOnClient(mc -> MinimapHud.kampPaketi);
		kontrol("degisiklik yokken kamp paketi gelmez (3 sn)", alinan1 - alinan0, alinan1 == alinan0);

		// --- Sisteki rakip kampını (kırmızı kurtlar) "rakip" temizledi: mavi hâlâ dolu görür ---
		sv.runOnServer(s -> kampiOldur(s, kurtKirmizi, false));
		c.waitTicks(25);
		Boolean sisteKurt = istemci(kurtKirmizi);
		boolean sunucuMavi = sv.computeOnServer(s -> KampBilgisi.biliyorCanli(Takimlar.MAVI, kurtKirmizi));
		kontrol("siste temizlenen kamp mavi icin hala dolu (istemci, sunucu)", sisteKurt + "/" + sunucuMavi, Boolean.TRUE.equals(sisteKurt) && sunucuMavi);
		c.takeScreenshot("kamp-minimap-sis");

		// Görüşe gir: boş görür
		Vec3 kurtYer = sv.computeOnServer(s -> Orman.kamplar().get(kurtKirmizi).merkez);
		tp(kurtYer.x + 3, kurtYer.y + 0.5, kurtYer.z + 3, 135, 20);
		c.waitTicks(30);
		Boolean gordu = istemci(kurtKirmizi);
		kontrol("goruse girince bos gorur", gordu, Boolean.FALSE.equals(gordu));
		dunya.getConnection().waitForChunksRender();
		c.takeScreenshot("kamp-minimap-gordu");
		// Sisteyken boş bulundu: doğma zamanı bilinmez; uzaklaş, kamp doğsun: hâlâ boş bilinir
		Vec3 us = sv.computeOnServer(s -> {
			VadiNoktalari.Us u = VadiNoktalari.get(s).mavi;
			return new Vec3(u.x, u.y, u.z);
		});
		tp(us.x, us.y, us.z, 0, 0);
		c.waitTicks(10);
		Mac.oyunSuresiAyarla(sv.computeOnServer(s -> Orman.kamplar().get(kurtKirmizi).dogacak()) + 20);
		c.waitTicks(30);
		boolean dogdu = sv.computeOnServer(s -> !Orman.kamplar().get(kurtKirmizi).uyeler().isEmpty());
		Boolean bilinmez = istemci(kurtKirmizi);
		kontrol("siste bos bulunan kamp dogdu (sunucu) ama mavi hala bos bilir", dogdu + "/" + bilinmez, dogdu && Boolean.FALSE.equals(bilinmez));
		// Tekrar görüşe girince dolu
		tp(kurtYer.x + 3, kurtYer.y + 0.5, kurtYer.z + 3, 135, 20);
		c.waitTicks(30);
		Boolean yeniden = istemci(kurtKirmizi);
		kontrol("tekrar gorunce dolu", yeniden, Boolean.TRUE.equals(yeniden));
		tp(us.x, us.y, us.z, 0, 0);
		c.waitTicks(20);

		// --- Kendi takımı temizledi (uzaktan; görüş yok): boş bilinir, doğma zamanı gelince kendiliğinden dolu ---
		sv.runOnServer(s -> kampiOldur(s, kurbagaMavi, true));
		c.waitTicks(25);
		Boolean kendiBos = istemci(kurbagaMavi);
		kontrol("kendi temizledigi kamp (gorus yok) bos", kendiBos, Boolean.FALSE.equals(kendiBos));
		Mac.oyunSuresiAyarla(sv.computeOnServer(s -> Orman.kamplar().get(kurbagaMavi).dogacak()) + 20);
		c.waitTicks(30);
		Boolean kendiDolu = istemci(kurbagaMavi);
		kontrol("kendi temizledigi kamp dogma zamaninda dolu (gorus yok)", kendiDolu, Boolean.TRUE.equals(kendiDolu));

		// --- Görüşte ölen kamp: zamanı bilinir ---
		Vec3 kayaYer = sv.computeOnServer(s -> Orman.kamplar().get(kayaMavi).merkez);
		tp(kayaYer.x + 3, kayaYer.y + 0.5, kayaYer.z + 3, 135, 20);
		c.waitTicks(30);
		sv.runOnServer(s -> kampiOldur(s, kayaMavi, false));
		c.waitTicks(25);
		Boolean gorduOldu = istemci(kayaMavi);
		tp(us.x, us.y, us.z, 0, 0);
		c.waitTicks(20);
		Mac.oyunSuresiAyarla(sv.computeOnServer(s -> Orman.kamplar().get(kayaMavi).dogacak()) + 20);
		c.waitTicks(30);
		Boolean zamanBilinir = istemci(kayaMavi);
		kontrol("goruste olen kamp bos, sonra (gorus yok) zamaninda dolu", gorduOldu + "/" + zamanBilinir,
				Boolean.FALSE.equals(gorduOldu) && Boolean.TRUE.equals(zamanBilinir));

		// Kırmızı takımın bilgisi maviden ayrı: kırmızı mavinin kurbağa kampının temizlendiğini hiç görmedi
		boolean kirmiziKurbaga = sv.computeOnServer(s -> KampBilgisi.biliyorCanli(Takimlar.KIRMIZI, kurbagaMavi));
		kontrol("kirmizi takim (gorus yok) mavi kurbagayi hep dolu bildi", kirmiziKurbaga, kirmiziKurbaga);
		c.waitTicks(20);
		c.takeScreenshot("kamp-minimap-son");
	}

	// --- Kuleler ----------------------------------------------------------------------------------------------

	private static VadiYapisi yapi(String takim, String koridor, VadiYapisi.Tur tur) {
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y.takim().equals(takim) && tur == y.tur() && java.util.Objects.equals(koridor, y.koridor)) return y;
		}
		return null;
	}

	/** Koridor yolu (minyonun takımına göre yönlü). */
	private static List<Vec3> yol(MinecraftServer s, String takim, String koridor) {
		List<Vec3> l = new ArrayList<>(VadiNoktalari.get(s).koridor(koridor));
		if (Takimlar.KIRMIZI.equals(takim)) Collections.reverse(l);
		return l;
	}

	/** Noktanın yol üstündeki konumu (baştan yay uzunluğu) ve yola uzaklığı: {s, d}. */
	private static double[] yolKonumu(List<Vec3> yol, double x, double z) {
		double en = Double.MAX_VALUE, sEn = 0, toplam = 0;
		for (int i = 0; i + 1 < yol.size(); i++) {
			Vec3 a = yol.get(i), b = yol.get(i + 1);
			double abx = b.x - a.x, abz = b.z - a.z, uz = Math.hypot(abx, abz);
			double t = uz < 1e-6 ? 0 : Math.max(0, Math.min(1, ((x - a.x) * abx + (z - a.z) * abz) / (uz * uz)));
			double d = Math.hypot(a.x + abx * t - x, a.z + abz * t - z);
			if (d < en) {
				en = d;
				sEn = toplam + t * uz;
			}
			toplam += uz;
		}
		return new double[] {sEn, en};
	}

	/** Yol üstünde baştan {@code s} blok ilerideki nokta. */
	private static Vec3 yolNoktasi(List<Vec3> yol, double s) {
		double toplam = 0;
		for (int i = 0; i + 1 < yol.size(); i++) {
			Vec3 a = yol.get(i), b = yol.get(i + 1);
			double uz = Math.hypot(b.x - a.x, b.z - a.z);
			if (toplam + uz >= s) {
				double t = (s - toplam) / uz;
				return new Vec3(a.x + (b.x - a.x) * t, 0, a.z + (b.z - a.z) * t);
			}
			toplam += uz;
		}
		return yol.getLast();
	}

	private void kuleler(TestSingleplayerContext dunya) {
		// Ayakta kuleler: taban izi, 1 blok yüksek (basamak) sütunlar, koridor çizgisine uzaklık
		String ayakta = sv.computeOnServer(s -> {
			StringBuilder sb = new StringBuilder();
			for (VadiYapisi y : Yapilar.hepsi()) {
				List<BlockPos> b = YapiYikimi.yapiBloklari(y);
				if (b.isEmpty()) continue;
				int zemin = Integer.MAX_VALUE;
				for (BlockPos p : b) zemin = Math.min(zemin, p.getY());
				Map<Long, Integer> tepe = new HashMap<>();
				for (BlockPos p : b) tepe.merge(BlockPos.asLong(p.getX(), 0, p.getZ()), p.getY(), Math::max);
				int basamak = 0;
				for (int h : tepe.values()) if (h == zemin) basamak++;
				double d = y.koridor == null ? -1 : yolKonumu(yol(s, Takimlar.MAVI, y.koridor), y.getX(), y.getZ())[1];
				sb.append(String.format(Locale.ROOT, "%n  %s %s %s merkez=(%.1f,%.1f) zemin=%d sutun=%d basamak=%d yolaUzaklik=%.1f",
						y.takim(), y.koridor, y.tur().id, y.getX(), y.getZ(), zemin, tepe.size(), basamak, d));
			}
			return sb.toString();
		});
		yaz("ayakta kuleler:" + ayakta);

		// Kırmızı orta iç kule (kullanıcının gördüğü): çevresinin yükseklik haritası ve haritanın kendi blokları
		Vec3 ic = sv.computeOnServer(s -> yapi(Takimlar.KIRMIZI, "orta", VadiYapisi.Tur.IC).position());
		yaz("kirmizi orta ic ayakta, yukseklik haritasi:" + sv.computeOnServer(s -> yukseklikHaritasi(s, ic, Takimlar.KIRMIZI)));
		String onceki = sv.computeOnServer(s -> bloklar(s, ic));

		// --- Engel kapalı (eski davranış, ölçüm): kalıntının üstünden mavi minyon yürür mü ---
		sv.runOnServer(s -> YapiYikimi.engelKapali = true);
		String engelsiz = kalintiYuru(dunya, Takimlar.KIRMIZI, "kule-kalinti-engelsiz");
		yaz("engel kapali (olcum): " + engelsiz);
		yaz("engelsiz kalinti yukseklik haritasi:" + sv.computeOnServer(s -> yukseklikHaritasi(s, ic, Takimlar.KIRMIZI)));
		// Kuleler yeniden: kalıntı geri, aynı kule engelle (oyuncu önce üsse: yeniden doğan kule onu vurmasın)
		sv.runOnServer(s -> {
			VadiNoktalari.Us u = VadiNoktalari.get(s).mavi;
			oyuncu(s).teleportTo(VadiBoyutu.seviye(s), u.x, u.y, u.z, java.util.Set.of(), 0, 0, false);
		});
		c.waitTicks(10);
		sv.runOnServer(s -> {
			YapiYikimi.engelKapali = false;
			Yapilar.kur(s);
		});
		c.waitTicks(5);
		String geri0 = sv.computeOnServer(s -> bloklar(s, ic));
		String f0 = fark(onceki, geri0);
		kontrol("kule yeniden kurulunca kalinti tamamen eski haline dondu", f0, f0.startsWith("0 fark"));
		String engelli = kalintiYuru(dunya, Takimlar.KIRMIZI, "kule-kalinti-engelli");
		yaz("engelli kalinti yukseklik haritasi:" + sv.computeOnServer(s -> yukseklikHaritasi(s, ic, Takimlar.KIRMIZI)));
		kontrol("engelli kalinti: minyon taban izine hic basmadi ve gecti", engelli, engelli.startsWith("ustune=0 ") && engelli.contains("gecti=true"));

		// --- Rampadaki yapılar (Ar-Ge 21): çevredeki arazi sütunları yıkımda yerinde kalır, bariyer araziye taşmaz ---
		// Iron Vale orta / alt inhibitör kuleleri üs rampasında: eskiden rampa silinip bariyerle doluyordu (minyon yolu kapandı).
		Map<String, Map<Long, Integer>> araziler = new HashMap<>();
		Map<String, String> araziOnce = new HashMap<>();
		sv.runOnServer(s -> {
			ServerLevel level = VadiBoyutu.seviye(s);
			for (VadiYapisi y : Yapilar.hepsi()) {
				Map<Long, Integer> a = YapiYikimi.araziSutunlari(y);
				if (a.isEmpty()) continue;
				String k = y.takim() + "/" + y.koridor + "/" + y.tur().id;
				araziler.put(k, a);
				araziOnce.put(k, araziBloklari(level, a));
			}
		});
		yaz("rampadaki yapilar (arazi sutunu): " + araziler.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue().size()).sorted().toList());
		// Eski kuralla (arazi ayrımı kapalı) yapı blokları: yalnız rampadaki yapılarda fark olmalı (SR: hiç fark yok)
		String eskiFark = sv.computeOnServer(s -> {
			List<String> l = new ArrayList<>();
			for (VadiYapisi y : Yapilar.hepsi()) {
				Set<BlockPos> yeni = new HashSet<>(YapiYikimi.yapiBloklari(y));
				YapiYikimi.araziKapali = true;
				Set<BlockPos> eski = new HashSet<>(YapiYikimi.yapiBloklari(y));
				YapiYikimi.araziKapali = false;
				int eksilen = 0;
				for (BlockPos p : eski) if (!yeni.contains(p)) eksilen++;
				if (eksilen > 0 || !eski.containsAll(yeni)) l.add(y.takim() + "/" + y.koridor + "/" + y.tur().id + " -" + eksilen + (eski.containsAll(yeni) ? "" : " +YENI"));
			}
			Collections.sort(l);
			return l.size() + " " + l;
		});
		yaz("eski kurala gore yapi blogu farki (yapi -silinmeyen arazi blogu): " + eskiFark);
		if (Kimlik.komut().equals("ironvale")) {
			kontrol("Iron Vale: fark yalniz rampadaki orta/alt inhibitor kulelerinde", eskiFark,
					eskiFark.startsWith("4 ") && !eskiFark.contains("+YENI") && eskiFark.contains("mavi/orta/inhibKule") && eskiFark.contains("kirmizi/alt/inhibKule"));
		} else {
			kontrol("SR: arazi ayrimi yapi bloklarini degistirmedi", eskiFark, eskiFark.startsWith("0 "));
		}
		if (Kimlik.komut().equals("ironvale")) {
			kontrol("Iron Vale: rampadaki 4 inhibitor kulesi arazi sutunu buldu", araziler.keySet().stream().sorted().toList(),
					araziler.keySet().stream().filter(k -> k.endsWith("/inhibKule")).count() >= 4);
		}

		// --- Bütün kuleler yıkılsın: her kalıntının taban izi tam bariyerli ---
		sv.runOnServer(s -> {
			for (VadiYapisi y : new ArrayList<>(Yapilar.hepsi())) if (y.isAlive()) y.kill(VadiBoyutu.seviye(s));
		});
		int b = 0;
		while (!sv.computeOnServer(s -> YapiYikimi.hepsiBitti()) && b < 20 * 20) {
			c.waitTicks(10);
			b += 10;
		}
		String tablo = sv.computeOnServer(s -> {
			ServerLevel level = VadiBoyutu.seviye(s);
			StringBuilder sb = new StringBuilder();
			int eksik = 0;
			for (VadiNoktalari.YapiNoktasi n : VadiNoktalari.get(s).yapilar()) {
				List<int[]> iz = YapiYikimi.tabanIzi(n.takim, n.koridor, n.tur);
				int tam = 0;
				double enYakin = Double.MAX_VALUE;
				for (int[] p : iz) {
					boolean dolu = true;
					for (int i = 0; i < 3; i++) if (level.getBlockState(new BlockPos(p[0], p[2] + i, p[1])).isAir()) dolu = false;
					if (dolu) tam++;
					if (n.koridor != null) enYakin = Math.min(enYakin, yolKonumu(yol(s, Takimlar.MAVI, n.koridor), p[0] + 0.5, p[1] + 0.5)[1]);
				}
				if (iz.isEmpty() || tam < iz.size()) eksik++;
				sb.append(String.format(Locale.ROOT, "%n  %s %s %s iz=%d dolu=%d koridorCizgisi=%s", n.takim, n.koridor, n.tur, iz.size(), tam,
						n.koridor == null ? "-" : String.format(Locale.ROOT, "%.1f", enYakin)));
			}
			return eksik + sb.toString();
		});
		yaz("yikik kuleler:" + tablo);
		String araziSonuc = sv.computeOnServer(s -> {
			ServerLevel level = VadiBoyutu.seviye(s);
			StringBuilder sb = new StringBuilder();
			int bozuk = 0;
			for (Map.Entry<String, Map<Long, Integer>> e : araziler.entrySet()) {
				String[] p = e.getKey().split("/");
				Set<Long> iz = new HashSet<>();
				for (int[] q : YapiYikimi.tabanIzi(p[0], "null".equals(p[1]) ? null : p[1], p[2])) iz.add(BlockPos.asLong(q[0], 0, q[1]));
				int tasan = 0, bariyer = 0;
				for (Map.Entry<Long, Integer> c : e.getValue().entrySet()) {
					if (iz.contains(c.getKey())) {
						tasan++; // yapı bu arazi sütununun üstüne de oturuyor: bariyer orada modelin izinde, sayılmaz
						continue;
					}
					BlockPos sut = BlockPos.of(c.getKey());
					for (int i = 1; i <= 3; i++) if (level.getBlockState(new BlockPos(sut.getX(), c.getValue() + i, sut.getZ())).is(Blocks.BARRIER)) bariyer++;
				}
				boolean ayni = araziBloklari(level, e.getValue()).equals(araziOnce.get(e.getKey()));
				if (bariyer > 0 || !ayni) bozuk++;
				sb.append(String.format(Locale.ROOT, "%n  %s arazi=%d iz=%d izdeArazi=%d araziUstuBariyer=%d araziAyni=%s", e.getKey(), e.getValue().size(),
						iz.size(), tasan, bariyer, ayni));
			}
			return bozuk + sb.toString();
		});
		yaz("rampadaki yikik yapilar:" + araziSonuc);
		if (!araziler.isEmpty()) kontrol("rampadaki yikik yapilar: arazi yerinde, bariyer yalniz model izinde",
				araziSonuc.substring(0, araziSonuc.indexOf('\n')).trim(), araziSonuc.startsWith("0"));
		if (Kimlik.komut().equals("ironvale") && !araziler.isEmpty()) {
			// Iron Vale modelleri 3×3 tabanlı: kalıntı izi (bariyer) her rampadaki yapıda tam 9 sütun
			kontrol("Iron Vale: rampadaki yapilarin kalinti izi 9 sutun (model tabani)", araziSonuc.contains("iz=") && !araziSonuc.matches("(?s).*iz=(?!9 ).*"),
					araziSonuc.contains("iz=") && !araziSonuc.matches("(?s).*iz=(?!9 ).*"));
		}
		boolean kaide = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().yapiBloklari();
		if (kaide) kontrol("butun kalintilarin taban izi 3 blok dolu (moloz + bariyer)", tablo.substring(0, tablo.indexOf('\n')).trim(), tablo.startsWith("0"));
		else yaz("haritada kule kaidesi yok (gri kutu): kalinti taban izi ve bariyer denetimi atlandi");

		// Oyuncu bariyeri kıramaz (hayatta kalma)
		String kir = sv.computeOnServer(s -> {
			List<int[]> iz = YapiYikimi.tabanIzi(Takimlar.KIRMIZI, "orta", "ic");
			ServerLevel level = VadiBoyutu.seviye(s);
			for (int[] p : iz) {
				BlockPos q = new BlockPos(p[0], p[2] + 2, p[1]);
				if (!level.getBlockState(q).is(Blocks.BARRIER)) continue;
				oyuncu(s).setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
				boolean k = oyuncu(s).gameMode.destroyBlock(q);
				return k + " " + level.getBlockState(q).is(Blocks.BARRIER);
			}
			return "bariyer yok";
		});
		if (kaide) kontrol("hayatta kalma oyuncusu bariyeri kiramaz", kir, kir.equals("false true"));

		// Sıfırlama (maç sonu / başı): kuleler geri, bariyer kalkar (blok blok kurulmadan önceki hâli)
		sv.runOnServer(s -> Yapilar.sifirla());
		String son = sv.computeOnServer(s -> bloklar(s, ic));
		String f = fark(onceki, son);
		kontrol("sifirlaninca kirmizi orta ic kule ve cevresi blok blok eski haline dondu (cimen->toprak haric)", YapiYikimi.sayi() + " " + f, f.startsWith("0 fark") && YapiYikimi.sayi() == 0);
	}

	/** Arazi sütunlarının yer katmanı (tepeden 4 blok aşağısı) blok blok, sıralı. */
	private static String araziBloklari(ServerLevel level, Map<Long, Integer> arazi) {
		StringBuilder sb = new StringBuilder();
		arazi.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(c -> {
			BlockPos b = BlockPos.of(c.getKey());
			for (int y = c.getValue() - 3; y <= c.getValue(); y++) sb.append(level.getBlockState(new BlockPos(b.getX(), y, b.getZ()))).append(';');
		});
		return sb.toString();
	}

	private static String fark(String a, String b) {
		String[] x = a.split(";"), y = b.split(";");
		StringBuilder sb = new StringBuilder();
		int n = 0;
		for (int i = 0; i < Math.min(x.length, y.length); i++) {
			// Kalıntının altında kalan çimen toprağa döner (vanilla; molozda da öyleydi): maç başında HaritaOnarim geri alır
			if (x[i].equals(y[i]) || x[i].contains("grass_block") && y[i].endsWith("{minecraft:dirt}")) continue;
			if (n++ < 6) sb.append(x[i]).append(" -> ").append(y[i].substring(y[i].indexOf('=') + 1)).append(" | ");
		}
		return n + " fark " + sb;
	}

	/** Kulenin çevresindeki (±8, zemin-1..+12) bloklar: kurulumdan önceki hâliyle karşılaştırmak için. */
	private static String bloklar(MinecraftServer s, Vec3 m) {
		ServerLevel level = VadiBoyutu.seviye(s);
		StringBuilder sb = new StringBuilder();
		int bx = (int) Math.floor(m.x), bz = (int) Math.floor(m.z), by = (int) Math.floor(m.y);
		for (BlockPos p : BlockPos.betweenClosed(bx - 8, by - 1, bz - 8, bx + 8, by + 12, bz + 8)) sb.append(p.toShortString()).append('=').append(level.getBlockState(p)).append(';');
		return sb.toString();
	}

	/**
	 * Kuşbakışı yükseklik haritası (±10): her sütunda zeminin (kulenin zemini) üstündeki yürünebilir yüzey; '.' zemin, 1-2
	 * basamak, '#' 3+ (duvar/kule), 'B' bariyer üst, 'o' koridor yolu. Satır = x, sütun = z.
	 */
	private static String yukseklikHaritasi(MinecraftServer s, Vec3 m, String takim) {
		ServerLevel level = VadiBoyutu.seviye(s);
		int bx = (int) Math.floor(m.x), bz = (int) Math.floor(m.z), zemin = (int) Math.floor(m.y);
		List<Vec3> y = yol(s, takim, "orta");
		StringBuilder sb = new StringBuilder();
		for (int x = bx + 10; x >= bx - 10; x--) {
			sb.append(String.format(Locale.ROOT, "%n  x=%4d ", x));
			for (int z = bz - 10; z <= bz + 10; z++) {
				int tepe = zemin - 3;
				boolean bariyer = false;
				for (int yy = zemin + 6; yy >= zemin - 3; yy--) {
					var st = level.getBlockState(new BlockPos(x, yy, z));
					if (!st.getCollisionShape(level, new BlockPos(x, yy, z)).isEmpty()) {
						tepe = yy;
						bariyer = st.is(Blocks.BARRIER);
						break;
					}
				}
				int h = tepe - zemin + 1;
				char ch = bariyer ? 'B' : h <= 0 ? '.' : h >= 3 ? '#' : (char) ('0' + h);
				if (ch == '.' && yolKonumu(y, x + 0.5, z + 0.5)[1] < 0.75) ch = 'o';
				sb.append(ch);
			}
		}
		return sb.toString();
	}

	/**
	 * {@code kuleTakimi}'nın orta dış ve iç kulesini yık, iç kulenin kalıntısının 14 blok gerisinden rakip minyon yürüt.
	 * Sonuç: taban izi sütunlarında geçen tick, oradaki en yüksek ayak (zemine göre), geçti mi, süre.
	 */
	private String kalintiYuru(TestSingleplayerContext dunya, String kuleTakimi, String ekran) {
		String minyonTakimi = Takimlar.MAVI.equals(kuleTakimi) ? Takimlar.KIRMIZI : Takimlar.MAVI;
		Vec3 kule = sv.computeOnServer(s -> {
			VadiYapisi ic = yapi(kuleTakimi, "orta", VadiYapisi.Tur.IC);
			Vec3 v = ic.position();
			ic.kill(VadiBoyutu.seviye(s));
			yapi(kuleTakimi, "orta", VadiYapisi.Tur.DIS).kill(VadiBoyutu.seviye(s));
			return v;
		});
		int b = 0;
		while (!sv.computeOnServer(s -> YapiYikimi.hepsiBitti()) && b < 20 * 20) {
			c.waitTicks(10);
			b += 10;
		}
		String iz = sv.computeOnServer(s -> {
			List<int[]> l = YapiYikimi.tabanIzi(kuleTakimi, "orta", "ic");
			ServerLevel level = VadiBoyutu.seviye(s);
			int moloz = 0, bariyer = 0, enYuksek = 0;
			for (int[] p : l) {
				int h = 0;
				for (int i = 0; i < 3; i++) {
					var st = level.getBlockState(new BlockPos(p[0], p[2] + i, p[1]));
					if (st.is(Blocks.BARRIER)) bariyer++;
					else if (!st.isAir()) {
						moloz++;
						h = i + 1;
					}
				}
				enYuksek = Math.max(enYuksek, h);
			}
			return "iz=" + l.size() + " moloz=" + moloz + " bariyer=" + bariyer + " enYuksekMoloz=" + enYuksek;
		});
		yaz(kuleTakimi + " orta ic kalintisi: " + iz);

		int[] kimlik = sv.computeOnServer(s -> {
			ServerLevel level = VadiBoyutu.seviye(s);
			List<Vec3> y = yol(s, minyonTakimi, "orta");
			double[] k = yolKonumu(y, kule.x, kule.z);
			Vec3 bas = yolNoktasi(y, Math.max(0, k[0] - 14));
			Minyon m = Minyonlar.dogur(s, minyonTakimi, "orta", Minyon.Tur.YAKIN, Mac.oyunSuresi());
			double zy = VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(bas.x), (int) Math.floor(bas.z));
			m.snapTo(bas.x, zy, bas.z, 0, 0);
			m.yolaYerles(y);
			return new int[] {m.getId(), (int) Math.round(k[0])};
		});
		Set<Long> sutunlar = new HashSet<>();
		int zemin = sv.computeOnServer(s -> {
			int z = 0;
			for (int[] p : YapiYikimi.tabanIzi(kuleTakimi, "orta", "ic")) {
				sutunlar.add(BlockPos.asLong(p[0], 0, p[1]));
				z = p[2];
			}
			return z;
		});
		// Kalıntıya bakan kamera (ekran görüntüsü için)
		sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp @p %.1f %d %.1f facing %.1f %d %.1f",
				kule.x - 6, zemin + 10, kule.z - 6, kule.x, zemin, kule.z));
		int ustune = 0, sure = 0;
		double enYuksek = -9;
		boolean gecti = false, ekranAlindi = false;
		for (; sure < 20 * 40 && !gecti; sure += 2) {
			c.waitTicks(2);
			double[] d = sv.computeOnServer(s -> {
				var e = VadiBoyutu.seviye(s).getEntity(kimlik[0]);
				if (e == null || !e.isAlive()) return null;
				List<Vec3> y = yol(s, minyonTakimi, "orta");
				return new double[] {e.getX(), e.getY(), e.getZ(), yolKonumu(y, e.getX(), e.getZ())[0]};
			});
			if (d == null) {
				yaz("  minyon oldu/kayboldu (" + sure / 20.0 + " sn)");
				break;
			}
			if (sure % 20 == 0) yaz(String.format(Locale.ROOT, "  t=%.0f minyon (%.1f, %.2f, %.1f) yol=%.1f (kule %d)", sure / 20.0, d[0], d[1], d[2], d[3], kimlik[1]));
			if (sutunlar.contains(BlockPos.asLong((int) Math.floor(d[0]), 0, (int) Math.floor(d[2])))) {
				ustune += 2;
				enYuksek = Math.max(enYuksek, d[1] - zemin);
			}
			if (!ekranAlindi && d[3] > kimlik[1] - 3) {
				dunya.getConnection().waitForChunksRender();
				c.takeScreenshot(ekran);
				ekranAlindi = true;
			}
			gecti = d[3] > kimlik[1] + 8;
		}
		sv.runOnServer(s -> Minyonlar.sifirla());
		return String.format(Locale.ROOT, "ustune=%d enYuksekAyak=%.2f gecti=%s sure=%.1fsn (%s)", ustune, enYuksek, gecti, sure / 20.0, iz);
	}
}
