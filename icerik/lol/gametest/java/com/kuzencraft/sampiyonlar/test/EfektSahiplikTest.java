package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Baglam;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.DemirMucit;
import com.kuzencraft.sampiyonlar.champion.champions.SancakPrensi;
import com.kuzencraft.sampiyonlar.client.GorunumAyari;
import com.kuzencraft.sampiyonlar.client.TakimRengi;
import com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru;
import com.kuzencraft.sampiyonlar.client.efekt.KatmanAnahtari;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.GorselPayload;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Efekt sahipliği (Ar-Ge 27 sorun 2: "alan kimin"). {@code GorselPayload.sahip}: sahibin takımı + "alıcının kendi efekti"
 * biti. Kendi efektim MAVİ+KENDİ, dostunki MAVİ, sisteki rakibin görülen noktadaki efekti KIRMIZI (kendi değil), sahipsiz
 * efekt YOK. Sis: sisteki sahibin paketi sahipsiz aynı efektten yalnız takım bitiyle ayrılır (varlık kimliği yok, sayı
 * listesi aynı); kenarı görülen büyük alanı yine gelmez (SisSahipTest kuralı). İstemci ilişkiyi {@code TakimRengi.dost} ile
 * kurar. Son kare: kendi / dost / rakip alanı yan yana (takım kenarı: dost mavi düz, rakip kırmızı kesikli).
 * <p>Ar-Ge 27 tur 6, mermi ve ışında sahiplik: yön atışı mermisinin çevresinde takım renkli halka, ışının iki yanında
 * takım renkli kenar şeridi (dost mavi düz, rakip kırmızı kesikli). Ölçüm: kare başı çizilen işaret (kendi / dost / rakip
 * ayrı, rengi {@code TakimRengi}'nden) ve ekran görüntüsünde mermi çevresindeki halkada takım renkli piksel; karşı ölçüm:
 * takipli mermi (normal vuruş gibi) ve sahipsiz mermi/ışın işaret almaz, ayar ({@code mermiIsinIsareti}) kapalıyken
 * hiçbiri çizilmez ve renkli piksel düşer. İki ayar birbirinden bağımsızdır: {@code mermiIsinIsareti} yalnız mermi/ışın
 * işaretini, {@code alanKenariTakimRengi} yalnız yer alanının kenarını yönetir.
 */
@Katman(Katman.ORTA)
public class EfektSahiplikTest extends TestTabani {
	/** Oyuncu kuzeye bakar; sis noktası 50 blok kuzeyde, açık nokta 10 blok. */
	private static final Vec3 BEN = new Vec3(-100.5, -60, 0.5), SIS = new Vec3(-100.5, -60, -49.5), ACIK = new Vec3(-100.5, -60, -9.5);
	private final List<Integer> sahteler = new ArrayList<>();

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
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 180);
				n.kamplar = new ArrayList<>();
				VadiNoktalari.kaydet(sv, n);
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.network.ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);
			kontrol("mac basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
			s.runCommand("tp @p " + BEN.x + " " + BEN.y + " " + BEN.z + " 180 30");
			int rakip = sahte("SahiplikRakip", "kirmizi", "sancak_prensi", SIS);
			int dost = sahte("SahiplikDost", "mavi", "sancak_prensi", new Vec3(-103.5, -60, -5.5));
			c.waitTicks(25);
			boolean gizli = s.computeOnServer(sv -> Sis.gizliMi("mavi", (ServerPlayer) sv.overworld().getEntity(rakip)));
			kontrol("rakip siste (sunucu)", gizli ? 1 : 0, gizli);

			bitler(rakip, dost);
			mermiIsin(rakip, dost);
			ayarAyrimi(rakip, dost);

			s.runOnServer(this::temizle);
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
			s.runCommand("execute as @p run vadi ayril");
			s.runCommand("gamemode creative @p");
		} finally {
			EfektMotoru.paketKaydi = null;
			c.runOnClient(mc -> GorunumAyari.varsayilan());
		}
		if (!hatalar.isEmpty()) throw new AssertionError("Efekt sahipligi: " + hatalar);
	}

	private void bitler(int rakip, int dost) {
		List<GorselPayload> kayit = new CopyOnWriteArrayList<>();
		EfektMotoru.paketKaydi = kayit;
		Vec3 sol = ACIK.add(-6, 0, 0), sag = ACIK.add(6, 0, 0);
		int[] id = s.computeOnServer(sv -> {
			var l = sv.overworld();
			ServerPlayer ben = oyuncu(sv), r = (ServerPlayer) l.getEntity(rakip), d = (ServerPlayer) l.getEntity(dost);
			int[] sonuc = new int[6];
			Baglam.icinde(ben, () -> sonuc[0] = GorselEfekt.yer(l, SancakPrensi.STIL_SP_BAYRAK, sol, 3, 200));
			Baglam.icinde(d, () -> sonuc[1] = GorselEfekt.yer(l, SancakPrensi.STIL_SP_BAYRAK, ACIK, 3, 200));
			Baglam.icinde(r, () -> {
				sonuc[2] = GorselEfekt.yer(l, SancakPrensi.STIL_SP_BAYRAK, sag, 3, 200);
				sonuc[3] = GorselEfekt.yer(l, SancakPrensi.STIL_SP_BAYRAK, SIS, 32, 200); // kenarı görüşe değer: gelmez
			});
			sonuc[4] = GorselEfekt.yer(l, SancakPrensi.STIL_SP_BAYRAK, ACIK.add(0, 0, -6), 2, 200);
			Baglam.icinde(ben, () -> sonuc[5] = GorselEfekt.mermi(l, SancakPrensi.STIL_SP_MIZRAK, BEN.add(0, 1, 0), new Vec3(0, 0, -1), 0.2, 6, 0.5, null));
			return sonuc;
		});
		c.waitTicks(8);
		int[] b = c.computeOnClient(mc -> new int[] {EfektMotoru.sahipBitleri(id[0]), EfektMotoru.sahipBitleri(id[1]),
				EfektMotoru.sahipBitleri(id[2]), EfektMotoru.sahipBitleri(id[3]), EfektMotoru.sahipBitleri(id[4]),
				EfektMotoru.sahipBitleri(id[5])});
		int mavi = GorselPayload.TAKIM_MAVI, kirmizi = GorselPayload.TAKIM_KIRMIZI, kendi = GorselPayload.SAHIP_KENDI;
		kontrol("kendi alanim: mavi + kendi", b[0], b[0] == (mavi | kendi));
		kontrol("dostun alani: mavi, kendi degil", b[1], b[1] == mavi);
		kontrol("sisteki rakibin gorulen noktadaki alani: kirmizi, kendi degil", b[2], b[2] == kirmizi);
		kontrol("sisteki rakibin kenari gorulen buyuk alani gelmez", b[3], b[3] == -1);
		kontrol("sahipsiz alan: takim yok", b[4], b[4] == GorselPayload.TAKIM_YOK);
		kontrol("kendi mermim: mavi + kendi", b[5], b[5] == (mavi | kendi));
		// İlişki istemcide: mavi dost, kırmızı rakip (oyuncu mavi)
		boolean[] iliski = c.computeOnClient(mc -> new boolean[] {TakimRengi.dost(true), TakimRengi.dost(false)});
		kontrol("istemci: mavi dost, kirmizi rakip", iliski[1] ? 1 : 0, iliski[0] && !iliski[1]);
		// Ham paket: sisteki rakibin efekti sahipsiz aynı efektten yalnız takım bitiyle ayrılır
		GorselPayload pr = bul(kayit, id[2]), pn = bul(kayit, id[4]);
		kontrol("rakip paketi geldi", pr == null ? 0 : 1, pr != null && pn != null);
		if (pr != null && pn != null) {
			kontrol("rakip paketinde varlik kimligi yok (-1)", pr.varlik(), pr.varlik() == -1);
			kontrol("rakip paketinin sayi listesi sahipsizinkiyle ayni boyda", pr.sayilar().size(), pr.sayilar().size() == pn.sayilar().size());
			kontrol("rakip paketinde yalniz takim biti (kendi biti yok)", pr.sahip(), pr.sahip() == kirmizi);
		}
		for (GorselPayload p : kayit) {
			if (p.kendi() && p.id() != id[0] && p.id() != id[5]) kontrol("kendi biti yalniz kendi efektimde", p.id(), false);
		}
		c.waitTicks(4);
		c.takeScreenshot("efekt-sahiplik");
		EfektMotoru.paketKaydi = null;
		s.runOnServer(sv -> {
			for (int i : id) GorselEfekt.bitir(sv.overworld(), i, ACIK);
		});
		c.waitTicks(3);
	}

	/** Işın ömrü (tik): Kesici Işın ilk %62'sinde uzar; ölçüm ~12. tikte yarı yolda, ~45. tikte tam boyda. */
	private static final int ISIN_SURE = 60;

	/** Ar-Ge 27 tur 6: mermi ve ışında sahiplik (dost / rakip / kendi ayrı; karşı ölçüm: takipli, sahipsiz, ayar kapalı). */
	private void mermiIsin(int rakip, int dost) {
		c.runOnClient(mc -> GorunumAyari.varsayilan());
		// Yavaş mermiler (0,01 blok/tick) ekranda yerinde durur; ışınlar daha uzakta yatay
		Vec3 mKendi = ACIK.add(-4, 1.5, 0), mDost = ACIK.add(0, 1.5, 0), mRakip = ACIK.add(4, 1.5, 0);
		Vec3 sag = new Vec3(1, 0, 0);
		int[] id = s.computeOnServer(sv -> {
			var l = sv.overworld();
			ServerPlayer ben = oyuncu(sv), r = (ServerPlayer) l.getEntity(rakip), d = (ServerPlayer) l.getEntity(dost);
			int st = DemirMucit.STIL_DM_EMIS, isin = DemirMucit.STIL_DM_ISIN;
			int[] o = new int[9];
			Baglam.icinde(ben, () -> o[0] = GorselEfekt.mermi(l, st, mKendi, sag, 0.01, 100, 0.6, null));
			Baglam.icinde(d, () -> {
				o[1] = GorselEfekt.mermi(l, st, mDost, sag, 0.01, 100, 0.6, null);
				o[3] = GorselEfekt.mermi(l, st, ACIK.add(-2, 1.5, 3), sag, 0.01, 100, 0.6, ben); // takipli: normal vuruş gibi
				o[6] = GorselEfekt.isin(l, isin, ACIK.add(-2, 1, -5), ACIK.add(2, 1, -5), 0.4, ISIN_SURE);
			});
			Baglam.icinde(r, () -> {
				o[2] = GorselEfekt.mermi(l, st, mRakip, sag, 0.01, 100, 0.6, null);
				o[7] = GorselEfekt.isin(l, isin, ACIK.add(3, 1, -5), ACIK.add(7, 1, -5), 0.4, ISIN_SURE);
			});
			Baglam.icinde(ben, () -> o[5] = GorselEfekt.isin(l, isin, ACIK.add(-7, 1, -5), ACIK.add(-3, 1, -5), 0.4, ISIN_SURE));
			o[4] = GorselEfekt.mermi(l, st, ACIK.add(2, 1.5, 3), sag, 0.01, 100, 0.6, null); // sahipsiz
			o[8] = GorselEfekt.isin(l, isin, ACIK.add(-2, 1, -9), ACIK.add(2, 1, -9), 0.4, ISIN_SURE); // sahipsiz
			return o;
		});
		c.waitTicks(8);
		// Kare başı işaret sayısı (ayar açık)
		c.runOnClient(mc -> KatmanAnahtari.sayacSifirla());
		c.waitTicks(4);
		float[] acik = c.computeOnClient(mc -> sayac());
		int[] renk = c.computeOnClient(mc -> KatmanAnahtari.SAHIPLIK_RENGI.clone());
		String[] ad = {"dost mermi", "rakip mermi", "kendi mermi", "dost isin", "rakip isin", "kendi isin"};
		for (int i = 0; i < 6; i++) kontrol(ad[i] + " isareti kare basi 1", acik[i], Math.abs(acik[i] - 1) < 0.01);
		kontrol("karsi: takipli ve sahipsiz mermi halka almaz (kare basi toplam 3)", acik[0] + acik[1] + acik[2],
				Math.abs(acik[0] + acik[1] + acik[2] - 3) < 0.01);
		kontrol("karsi: sahipsiz isin kenar almaz (kare basi toplam 3)", acik[3] + acik[4] + acik[5], Math.abs(acik[3] + acik[4] + acik[5] - 3) < 0.01);
		int dostR = TakimRengi.DOST, rakipR = TakimRengi.RAKIP;
		kontrol("dost mermi halkasi dost renginde", Integer.toHexString(renk[0]), renk[0] == dostR);
		kontrol("rakip mermi halkasi rakip renginde", Integer.toHexString(renk[1]), renk[1] == rakipR);
		kontrol("kendi mermi halkasi dost renginde", Integer.toHexString(renk[2]), renk[2] == dostR);
		kontrol("dost isin kenari dost renginde", Integer.toHexString(renk[3]), renk[3] == dostR);
		kontrol("rakip isin kenari rakip renginde", Integer.toHexString(renk[4]), renk[4] == rakipR);
		// Uzayan ışın: şerit, ışının o karede çizilen boyunu izler (varacağı yeri önceden göstermez)
		float[][] yari = c.computeOnClient(mc -> izKopya());
		for (int i = 0; i < 3; i++) {
			float[] z = yari[i];
			satir(String.format(java.util.Locale.ROOT, "%s isin yari yolda: serit %.2f..%.2f, cizilen uc %.2f, boy %.2f", ad[3 + i].split(" ")[0], z[0], z[1], z[2], z[3]));
			kontrol(ad[3 + i] + ": serit ucu cizilen isin ucunu gecmiyor", z[1] + " / " + z[2], z[3] > 0 && z[1] <= z[2] + 0.02F);
			kontrol(ad[3 + i] + ": isin yari yolda, serit tam boy degil (uc < %75 boy)", z[1] + " / " + z[3], z[1] > 0.2F && z[1] < 0.75F * z[3]);
		}
		// Ekranda: mermi çevresindeki halkada takım renkli piksel (açık) − (ayar kapalı)
		double[][] merkez = c.computeOnClient(mc -> new double[][] {ekran(mc, EfektMotoru.mermiKonumu(id[1])),
				ekran(mc, EfektMotoru.mermiKonumu(id[2]))});
		java.awt.image.BufferedImage a = oku(c.takeScreenshot("efekt-sahiplik-mermi-isin"));
		c.runOnClient(mc -> GorunumAyari.get().mermiIsinIsareti = false);
		c.runOnClient(mc -> KatmanAnahtari.sayacSifirla());
		c.waitTicks(4);
		float[] kapali = c.computeOnClient(mc -> sayac());
		java.awt.image.BufferedImage b = oku(c.takeScreenshot("efekt-sahiplik-mermi-isin-ayar-kapali"));
		float topKapali = 0;
		for (float v : kapali) topKapali += v;
		kontrol("karsi: ayar kapaliyken hic isaret yok", topKapali, topKapali == 0);
		// Karşı ölçüm: ışın tam uzayınca şerit de tam boy (yarı yoldaki kısalık ölçüm hatası değil)
		c.runOnClient(mc -> GorunumAyari.get().mermiIsinIsareti = true);
		c.waitTicks(22);
		c.runOnClient(mc -> KatmanAnahtari.sayacSifirla());
		c.waitTicks(2);
		float[][] tam = c.computeOnClient(mc -> izKopya());
		for (int i = 0; i < 3; i++) {
			satir(String.format(java.util.Locale.ROOT, "%s isin tam: serit %.2f..%.2f, boy %.2f", ad[3 + i].split(" ")[0], tam[i][0], tam[i][1], tam[i][3]));
			kontrol("karsi: " + ad[3 + i] + " tam uzayinca serit tam boy (uc > %95 boy)", tam[i][1] + " / " + tam[i][3], tam[i][3] > 0 && tam[i][1] > 0.95F * tam[i][3]);
		}
		if (a == null || b == null || merkez[0] == null || merkez[1] == null) {
			kontrol("ekran goruntusu / mermi konumu okunamadi", 0, false);
		} else {
			int dostA = renkli(a, merkez[0], true), dostB = renkli(b, merkez[0], true);
			int rakipA = renkli(a, merkez[1], false), rakipB = renkli(b, merkez[1], false);
			int caprazA = renkli(a, merkez[0], false), caprazB = renkli(b, merkez[0], false);
			satir(String.format(java.util.Locale.ROOT, "mermi halkasi piksel (acik / kapali): dost mavi %d / %d, rakip kirmizi %d / %d, dost merminin cevresinde kirmizi %d / %d",
					dostA, dostB, rakipA, rakipB, caprazA, caprazB));
			kontrol("dost merminin cevresinde mavi halka (acik - kapali >= 40 piksel)", dostA - dostB, dostA - dostB >= 40);
			kontrol("rakip merminin cevresinde kirmizi halka (acik - kapali >= 40 piksel)", rakipA - rakipB, rakipA - rakipB >= 40);
			kontrol("karsi: dost merminin cevresinde kirmizi yok (fark <= 10)", caprazA - caprazB, Math.abs(caprazA - caprazB) <= 10);
		}
		c.runOnClient(mc -> GorunumAyari.varsayilan());
		s.runOnServer(sv -> {
			for (int i : id) if (i > 0) GorselEfekt.bitir(sv.overworld(), i, ACIK);
		});
		c.waitTicks(10);
	}

	/**
	 * İki görünüm ayarı ayrıdır: dost alanı + rakip alanı (takım kenarı) ve dost mermisi + rakip ışını (sahiplik işareti)
	 * aynı karedeyken dört ayar bileşiminde kare başı kaç kenar ve kaç işaret çizildiği.
	 */
	private void ayarAyrimi(int rakip, int dost) {
		c.runOnClient(mc -> GorunumAyari.varsayilan());
		int[] id = s.computeOnServer(sv -> {
			var l = sv.overworld();
			ServerPlayer r = (ServerPlayer) l.getEntity(rakip), d = (ServerPlayer) l.getEntity(dost);
			int[] o = new int[4];
			Baglam.icinde(d, () -> {
				o[0] = GorselEfekt.yer(l, SancakPrensi.STIL_SP_BAYRAK, ACIK.add(-4, 0, 0), 2, 400);
				o[1] = GorselEfekt.mermi(l, DemirMucit.STIL_DM_EMIS, ACIK.add(-1, 1.5, 0), new Vec3(1, 0, 0), 0.01, 400, 0.6, null);
			});
			Baglam.icinde(r, () -> {
				o[2] = GorselEfekt.yer(l, SancakPrensi.STIL_SP_BAYRAK, ACIK.add(4, 0, 0), 2, 400);
				o[3] = GorselEfekt.isin(l, DemirMucit.STIL_DM_ISIN, ACIK.add(3, 1, -5), ACIK.add(7, 1, -5), 0.4, 400);
			});
			return o;
		});
		c.waitTicks(22); // ışın tam uzasın (yarı yoldaki ışında şerit her karede olmayabilir)
		boolean[][] bilesim = {{true, true}, {true, false}, {false, true}, {false, false}}; // {alan kenari, mermi/isin}
		for (boolean[] b : bilesim) {
			c.runOnClient(mc -> {
				GorunumAyari.get().alanKenariTakimRengi = b[0];
				GorunumAyari.get().mermiIsinIsareti = b[1];
			});
			c.waitTicks(2);
			c.runOnClient(mc -> KatmanAnahtari.sayacSifirla());
			c.waitTicks(4);
			float[] o = c.computeOnClient(mc -> {
				float kare = Math.max(1, KatmanAnahtari.kare), isaret = 0;
				float[] tur = sayac();
				for (float v : tur) isaret += v;
				return new float[] {KatmanAnahtari.takimKenari / kare, isaret, tur[0], tur[4]};
			});
			String ad = "alan kenari " + (b[0] ? "acik" : "kapali") + ", mermi/isin " + (b[1] ? "acik" : "kapali");
			kontrol(ad + ": kare basi alan kenari " + (b[0] ? 2 : 0), o[0], Math.abs(o[0] - (b[0] ? 2 : 0)) < 0.01);
			kontrol(ad + ": kare basi mermi/isin isareti " + (b[1] ? 2 : 0) + " (dost mermi " + o[2] + ", rakip isin " + o[3] + ")", o[1],
					Math.abs(o[1] - (b[1] ? 2 : 0)) < 0.01);
			if (b[0] != b[1]) c.takeScreenshot("efekt-sahiplik-ayar-kenar-" + (b[0] ? "acik" : "kapali") + "-isaret-" + (b[1] ? "acik" : "kapali"));
		}
		c.runOnClient(mc -> GorunumAyari.varsayilan());
		s.runOnServer(sv -> {
			for (int i : id) if (i > 0) GorselEfekt.bitir(sv.overworld(), i, ACIK);
		});
		c.waitTicks(10);
	}

	/** {@link KatmanAnahtari#ISIN_IZ} kopyası (dost, rakip, kendi). */
	private static float[][] izKopya() {
		float[][] r = new float[3][];
		for (int i = 0; i < 3; i++) r[i] = KatmanAnahtari.ISIN_IZ[i].clone();
		return r;
	}

	/** Kare başı sahiplik işareti ({@link KatmanAnahtari#SAHIPLIK} / çizilen kare). */
	private static float[] sayac() {
		float k = Math.max(1, KatmanAnahtari.kare);
		float[] r = new float[6];
		for (int i = 0; i < 6; i++) r[i] = KatmanAnahtari.SAHIPLIK[i] / k;
		return r;
	}

	/** Dünya noktasının ekran konumu (pencere pikseli), 1 bloğun o uzaklıktaki piksel boyu, pencere eni; nokta yoksa null. */
	private static double[] ekran(net.minecraft.client.Minecraft mc, Vec3 p) {
		if (p == null) return null;
		Vec3 n = mc.gameRenderer.projectPointToScreen(p);
		Vec3 n2 = mc.gameRenderer.projectPointToScreen(p.add(1, 0, 0));
		double w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight();
		double x = (n.x + 1) / 2 * w, y = (1 - n.y) / 2 * h, x2 = (n2.x + 1) / 2 * w;
		return new double[] {x, y, Math.abs(x2 - x), w};
	}

	/** Merkezin çevresindeki halka bandında (0,25..0,8 blok) takım renkli piksel sayısı. */
	private static int renkli(java.awt.image.BufferedImage im, double[] m, boolean mavi) {
		double olcek = im.getWidth() / m[3];
		double cx = m[0] * olcek, cy = m[1] * olcek, blok = m[2] * olcek;
		double ic = 0.25 * blok, dis = 0.8 * blok;
		int n = 0;
		for (int y = (int) (cy - dis); y <= cy + dis; y++) {
			for (int x = (int) (cx - dis); x <= cx + dis; x++) {
				if (x < 0 || y < 0 || x >= im.getWidth() || y >= im.getHeight()) continue;
				double d = Math.hypot(x - cx, y - cy);
				if (d < ic || d > dis) continue;
				int p = im.getRGB(x, y), r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, bl = p & 0xFF;
				if (mavi ? r < 130 && bl > 200 && bl - r > 110 && bl - g > 60 : r > 170 && r - g > 80 && r - bl > 80) n++; // gök (177, 204, 255) mavi sayılmaz
			}
		}
		return n;
	}

	private static java.awt.image.BufferedImage oku(java.nio.file.Path yol) {
		try {
			return javax.imageio.ImageIO.read(yol.toFile());
		} catch (java.io.IOException ex) {
			return null;
		}
	}

	private static GorselPayload bul(List<GorselPayload> l, int id) {
		for (GorselPayload p : l) if (p.id() == id && p.tur() == GorselEfekt.TUR_YER) return p;
		return null;
	}

	/** Maç kadrosunda sahte şampiyon (SisSahipTest'teki gibi). */
	private int sahte(String ad, String takim, String sampiyon, Vec3 yer) {
		int id = s.computeOnServer(sv -> {
			var l = sv.overworld();
			FakePlayer f = new FakePlayer(l, new GameProfile(UUID.nameUUIDFromBytes(("efektsahip:" + ad).getBytes()), ad)) {
				@Override
				public net.minecraft.world.scores.PlayerTeam getTeam() {
					return level().getScoreboard().getPlayersTeam(getScoreboardName());
				}
			};
			f.snapTo(yer.x, yer.y, yer.z, 0, 0);
			var liste = sv.getPlayerList();
			liste.broadcastAll(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
			liste.getPlayers().add(f);
			liste.getPlayersByUUID().put(f.getUUID(), f);
			l.addNewPlayer(f);
			Takimlar.katil(f, takim);
			Mac.testSatiri(f.getUUID(), takim, ad, "");
			AbilityManager.sampiyonSec(f, ChampionRegistry.get(sampiyon));
			return f.getId();
		});
		sahteler.add(id);
		return id;
	}

	private void temizle(MinecraftServer sv) {
		for (int id : sahteler) {
			if (!(sv.overworld().getEntity(id) instanceof ServerPlayer f)) continue;
			AbilityManager.sampiyonSec(f, null);
			Takimlar.katil(f, null);
			Mac.testSatiri(f.getUUID(), null, null, null);
			f.level().removePlayerImmediately(f, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			var liste = sv.getPlayerList();
			liste.getPlayers().remove(f);
			liste.getPlayersByUUID().remove(f.getUUID());
			liste.broadcastAll(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(List.of(f.getUUID())));
			AbilityManager.durumuAt(f.getUUID());
		}
	}
}
