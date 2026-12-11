package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.Donusum;
import com.kuzencraft.sampiyonlar.champion.HataKalkani;
import com.kuzencraft.sampiyonlar.champion.Kalinti;
import com.kuzencraft.sampiyonlar.champion.Kamuflaj;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KitOdunc;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.YikikKral;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * 24. parti: Viego (iç kimlik {@code yikik_kral}) ve ortak ödünç kit yapısı ({@code champion/KitOdunc}, {@code Kalinti}).
 * Hedefler antrenman kuklası (1000 can, 0 zırh / büyü direnci, şampiyon sayılır). Oyuncu mavi takımda, (0.5, -60, 0.5)'te
 * güneye (+Z) bakar; seviye 18 kum havuzu (dereceler en üstte, eşya yok, kritik yok). SG 57 + 4×17 = 125, YG 0.
 * <ul>
 *   <li>Q: 85 + SG×0,7; işaretli hedefe vuruş: %6 mevcut can + ikinci vuruş SG×0,2 + iyileşme ×1,5.</li>
 *   <li>W: hemen bırakınca kısa menzil / kısa sersem, tam şarjda 900 birim ve 1,25 sn; süre dolunca iptal.</li>
 *   <li>E: siste saldırı hızı, hareket hızı, kamuflaj; vuruş hızı ve kamuflajı keser; sisten çıkınca hepsi biter.</li>
 *   <li>R: en yaralıya eksik canın %20'si + SG×1,2; öbürü itilir.</li>
 *   <li>Ele geçirme: hortlak, 1 sn sarma, iyileşme, ödünç kit, R kilidi ve bedelsiz R, süre sonu, başka hortlak, ölüm,
 *       şampiyon değişimi; zor kitler (dönüşümlü, iki aşamalı, yoldaşlı, enerjili) ve bütün şampiyonların taraması.</li>
 *   <li>Maçta: hedefin eşyaları takılır, dükkân kilitlenir, bitince Viego'nun eşyaları ve statları geri gelir.</li>
 * </ul>
 * Ekran görüntüleri: Q, sis, R, hortlak, sarma, ele geçirilmiş beden (F5 + HUD), skin önden.
 */
public class Parti24ViegoTest extends TestTabani {
	private static final double SG = 57 + 4 * 17;
	private static final String ID = "yikik_kral";
	private static final KitOdunc.Ayar AYAR = new KitOdunc.Ayar(0b0111, true, 200, 0b1000, 30, true);

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		this.ekranOnEki = "parti24viego-";
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamemode survival @a");
			s.runCommand("time set noon");
			s.runCommand("gamerule advance_time false");
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = () -> 1.0); // kritik yok

			kilic();
			agiz();
			yol();
			yikim();
			eleGecirme();
			bitisYollari();
			bitisteKalanlar();
			kuklaHortlagi();
			gorunum();
			zorKitler();
			tumSampiyonlar();
			temizle();
			macEsyalari();

			s.runOnServer(Kukla::temizle);
			s.runOnServer(sv -> EsyaPasifleri.kritikZar = Math::random);
			s.runOnServer(sv -> oyuncu(sv).setLastClientInput(Input.EMPTY));
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
			context.takeScreenshot("parti24viego-sonu");
		}
		if (!hatalar.isEmpty()) throw new AssertionError("24. parti (Viego) testleri başarısız: " + hatalar);
	}

	private void sifir() {
		s.runOnServer(sv -> {
			KitOdunc.bitir(oyuncu(sv), KitOdunc.Neden.SIFIRLAMA);
			Kalinti.hepsiniTemizle();
		});
		hazirla(ID);
		YikikKral.sonQ = -1;
		YikikKral.sonIsabet = -1;
		YikikKral.sonIkinci = -1;
		YikikKral.sonIkinciIyilesme = -1;
		YikikKral.sonIyilesme = -1;
		YikikKral.sonW = null;
		YikikKral.sonR = null;
		YikikKral.sonE = null;
		YikikKral.sonQSarma = -1;
	}

	private static PlayerState asil(MinecraftServer sv) {
		return AbilityManager.asilDurum(oyuncu(sv));
	}

	private double lolCan() {
		return s.computeOnServer(sv -> Hasar.lolCan(oyuncu(sv), oyuncu(sv).getHealth()));
	}

	private boolean aktif() {
		return s.computeOnServer(sv -> KitOdunc.aktif(oyuncu(sv)));
	}

	private String etkinId() {
		return s.computeOnServer(sv -> durum(sv).sampiyon.id());
	}

	/** Oyuncuya göre (dx, dz)'ye {@code id} şampiyonunun hortlağı. @return varlık kimliği */
	private int hortlak(String id, double dx, double dz) {
		return s.computeOnServer(sv -> YikikKral.hortlakBirak(oyuncu(sv), oyuncu(sv).position().add(dx, 0, dz),
				KitOdunc.Kaynak.tam(ChampionRegistry.get(id)), 2000).getId());
	}

	/** Sarmayı beklemeden doğrudan ödünç başlatır (form: dönüşümlüde öldüğü form). */
	private void odunc(String id, int form) {
		s.runOnServer(sv -> KitOdunc.baslat(oyuncu(sv), new KitOdunc.Kaynak(ChampionRegistry.get(id), new int[] {5, 5, 5, 3}, form, 0, null, null), AYAR));
	}

	private final List<String> kalanlar = new java.util.concurrent.CopyOnWriteArrayList<>();

	/** Kukla, hortlak ve oyuncu dışındaki canlı varlıklar (çağrılan birim, mermi...); adları {@link #kalanlar}'da. */
	private int varlikSayisi() {
		kalanlar.clear();
		return s.computeOnServer(sv -> {
			int n = 0;
			for (Entity e : sv.overworld().getAllEntities()) {
				if (e instanceof Player || e instanceof Kukla || e instanceof Kalinti || !e.isAlive()) continue;
				n++;
				kalanlar.add(e.getType().toShortString());
			}
			return n;
		});
	}

	// --- Q: Mahvolmuş Kralın Kılıcı ------------------------------------------------------------------------------------------------

	private void kilic() {
		sifir();
		int k = kukla(0, 5);
		yetenek(0);
		c.waitTicks(3);
		float erken = kayip(k);
		c.waitTicks(4);
		s.runCommand("tp @p 0.5 -60 0.5 0 28"); // kamera yukarıdan: hedef modelin arkasında kalmasın
		f5Ekran("kilic");
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		float h = kayip(k);
		boolean isaret = s.computeOnServer(sv -> YikikKral.isaretli(oyuncu(sv), durum(sv), kuklaVarlik(sv, k)));
		// Sarma süresi saldırı hızıyla kısalır: 0,23 / toplam saldırı hızı (18. seviyede ~0,24 sn; taban hızda 0,35 sn)
		double sh = s.computeOnServer(sv -> st(sv).saldiriHizi());
		int sarma = YikikKral.sonQSarma;
		kontrol("Viego Q: sarma bitmeden hasar yok", erken, erken == 0);
		kontrol("Viego Q: sarma = 0,23 / saldırı hızı (" + String.format("%.3f", sh) + ") = " + Math.round(0.23 / sh * 20) + " tick", sarma,
				sarma == Math.max(1, Math.round(0.23 / sh * 20)) && sarma >= 4 && sarma < 7);
		kontrol("Viego Q: taban saldırı hızında (0,658) sarma 0,35 sn", 0.23 / 0.658, Math.abs(0.23 / 0.658 - 0.35) < 0.001);
		kontrol("Viego Q: 85 + SG×0,7 = 172,5 fiziksel", h, Math.abs(h - (85 + SG * 0.7)) < 1.5);
		kontrol("Viego Q: yetenek hasarı hedefi işaretledi", isaret, isaret);
		temizle();
		// +%100 saldırı hızı: sarma daha da kısalır
		sifir();
		s.runOnServer(sv -> st(sv).geciciEkle("saldiriHizi", "test_sh", 1.0, 200, sv.overworld().getGameTime()));
		double shHizli = s.computeOnServer(sv -> st(sv).saldiriHizi());
		yetenek(0);
		c.waitTicks(8);
		kontrol("Viego Q: +%100 saldırı hızıyla sarma kısaldı (" + Math.round(0.23 / shHizli * 20) + " tick)", YikikKral.sonQSarma,
				YikikKral.sonQSarma == Math.max(1, Math.round(0.23 / shHizli * 20)) && YikikKral.sonQSarma < sarma);

		// İşaretli hedefe vuruş: SG + %6 mevcut can, ikinci vuruş SG×0,2 + %6 mevcut can, iyileşme = ikinci vuruş × 1,5.
		// Can yüzdesi her seferinde o vuruşun hasarı düşülmeden ÖNCEKİ candan (LoL)
		sifir();
		int k2 = kukla(0, 2);
		yetenek(0);
		c.waitTicks(10);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F));
		double canOnce = lolCan();
		saldir(k2);
		c.waitTicks(6);
		float toplam = kayip(k2);
		double q = 85 + SG * 0.7, kalan = 1000 - q;
		double i1 = kalan * 0.06, i2 = (kalan - SG - i1) * 0.06;
		double beklenen = q + SG + i1 + SG * 0.2 + i2;
		double iyilesme = lolCan() - canOnce;
		boolean isaret2 = s.computeOnServer(sv -> YikikKral.isaretli(oyuncu(sv), durum(sv), kuklaVarlik(sv, k2)));
		kontrol("Viego Q pasif: ikinci vuruş SG×0,2 = 25", YikikKral.sonIkinci, Math.abs(YikikKral.sonIkinci - SG * 0.2) < 0.01);
		kontrol("Viego Q pasif: ikinci vuruşun isabeti, ikinci vuruştan önceki canın %6'sı = " + Math.round(i2), YikikKral.sonIsabet, Math.abs(YikikKral.sonIsabet - i2) < 1.0);
		kontrol("Viego Q pasif: kendi bedeninde ikinci vuruş isabet etkilerini tetikler", YikikKral.sonIkinciEtkili, YikikKral.sonIkinciEtkili);
		kontrol("Viego Q pasif: toplam hasar " + Math.round(beklenen), toplam, Math.abs(toplam - beklenen) < 3);
		kontrol("Viego Q pasif: ikinci vuruş ×1,5 iyileştirdi (37,5)", iyilesme, Math.abs(iyilesme - SG * 0.2 * 1.5) < 4);
		kontrol("Viego Q pasif: işaret tüketildi", !isaret2, !isaret2);
		// İşaretsiz vuruş: yalnız SG + %6 (ikinci vuruş yok)
		YikikKral.sonIkinci = -1;
		float once = kayip(k2);
		saldir(k2);
		c.waitTicks(6);
		float tek = kayip(k2) - once;
		double tekBeklenen = SG + Math.max(30, (1000 - once) * 0.06); // vuruştan önceki canın %6'sı; en az 30 (5. derece)
		kontrol("Viego Q pasif: işaretsiz vuruş SG + vuruştan önceki canın %6'sı = " + Math.round(tekBeklenen), tek, Math.abs(tek - tekBeklenen) < 1.5);
		kontrol("Viego Q pasif: isabet vuruştan sonraki candan hesaplanmadı", YikikKral.sonIsabet,
				Math.abs(YikikKral.sonIsabet - (1000 - once) * 0.06) < 0.5 && Math.abs(YikikKral.sonIsabet - (1000 - once - SG) * 0.06) > 5);
		kontrol("Viego Q pasif: işaretsiz vuruşta ikinci vuruş yok", YikikKral.sonIkinci, YikikKral.sonIkinci < 0);
		temizle();
	}

	// --- W: Hortlağın Dişleri ------------------------------------------------------------------------------------------------------

	private void agiz() {
		// Hemen bırak: kısa menzil (500 + 400×t), kısa sersem
		sifir();
		int k = kukla(0, 8.5);
		yetenek(1);
		c.waitTicks(2);
		s.runOnServer(sv -> AbilityManager.tusBirakildi(oyuncu(sv), 1));
		c.waitTicks(14);
		float h = kayip(k);
		double ileri = s.computeOnServer(sv -> oyuncu(sv).getZ() - 0.5);
		int sayac = s.computeOnServer(sv -> durum(sv).sayaclar[1]);
		double[] w = YikikKral.sonW;
		kontrol("Viego W: 300 büyü", h, Math.abs(h - 300) < 1.5);
		kontrol("Viego W: hemen bırakınca menzil ~9,6 blok", w == null ? -1 : w[1], w != null && w[1] > LolVeri.blok(500) && w[1] < LolVeri.blok(620));
		kontrol("Viego W: hemen bırakınca sersem 5-9 tick", w == null ? -1 : w[2], w != null && w[2] >= 5 && w[2] <= 9);
		kontrol("Viego W: 300 birim (~5,4 blok) öne atıldı (atılma sonu kayma payı)", ileri, ileri > 4.5 && ileri < 7.2);
		kontrol("Viego W: bekleme bırakınca başladı", sayac, sayac > 120);
		temizle();

		// Tam şarj: 900 birim, 1,25 sn sersem
		sifir();
		int uzak = kukla(0, 15);
		yetenek(1);
		c.waitTicks(24);
		boolean yavas = s.computeOnServer(sv -> KitleKontrol.yavaslamaOrani(oyuncu(sv)) > 0.05);
		s.runOnServer(sv -> AbilityManager.tusBirakildi(oyuncu(sv), 1));
		c.waitTicks(15);
		boolean sersem = s.computeOnServer(sv -> KitleKontrol.sersemMi(kuklaVarlik(sv, uzak)));
		float h2 = kayip(uzak);
		w = YikikKral.sonW;
		kontrol("Viego W: şarjda kendini %10 yavaşlatır", yavas, yavas);
		kontrol("Viego W: tam şarj menzil 900 birim", w == null ? -1 : w[1], w != null && Math.abs(w[1] - LolVeri.blok(900)) < 0.01);
		kontrol("Viego W: tam şarj sersem 25 tick", w == null ? -1 : w[2], w != null && w[2] == 25);
		kontrol("Viego W: 15 blok ötedeki hedefe vurdu", h2, Math.abs(h2 - 300) < 1.5);
		kontrol("Viego W: hedef sersem", sersem, sersem);
		temizle();

		// Süre doldu: iptal, tam bekleme, sis topu yok
		sifir();
		yetenek(1);
		c.waitTicks(66);
		int dolu = s.computeOnServer(sv -> durum(sv).sayaclar[1]);
		kontrol("Viego W: 3 sn bırakılmazsa iptal, tam bekleme", dolu, dolu > 140 && YikikKral.sonW == null);
	}

	// --- E: Ecel Yolu -------------------------------------------------------------------------------------------------------------

	private void yol() {
		sifir();
		yetenek(2);
		c.waitTicks(5);
		boolean siste = s.computeOnServer(sv -> YikikKral.siste(oyuncu(sv), durum(sv)));
		double sh = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		double hiz = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		boolean kamuflaj = s.computeOnServer(sv -> Kamuflaj.aktif(oyuncu(sv)));
		double[] e = YikikKral.sonE;
		kontrol("Viego E: oyuncu siste", siste, siste);
		kontrol("Viego E: düz zeminde hayalet 775 birim gitti, duvara çarpmadı", e == null ? -1 : e[0], e != null && e[1] == 0 && Math.abs(e[0] - LolVeri.blok(775)) < 0.3);
		kontrol("Viego E: siste %50 saldırı hızı", sh, Math.abs(sh - 0.5) < 0.001);
		kontrol("Viego E: siste %35 hareket hızı", hiz, Math.abs(hiz - 0.35) < 0.001);
		kontrol("Viego E: siste kamuflaj", kamuflaj, kamuflaj);
		f5Ekran("sis");
		// Vuruş hareket hızını ve kamuflajı keser, 0,6 sn sonra geri gelir; saldırı hızı kalır
		int k = kukla(0, 2);
		saldir(k);
		c.waitTicks(3);
		double hizVurus = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		double shVurus = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi"));
		boolean gizli = s.computeOnServer(sv -> Kamuflaj.gizliMi(oyuncu(sv)));
		kontrol("Viego E: vuruş hareket hızını kesti", hizVurus, hizVurus < 0.001);
		kontrol("Viego E: vuruşta saldırı hızı sürer", shVurus, Math.abs(shVurus - 0.5) < 0.001);
		kontrol("Viego E: vuruş kamuflajı bozdu", !gizli, !gizli);
		temizle();
		c.waitTicks(16);
		double hizGeri = s.computeOnServer(sv -> st(sv).bonus("hareket"));
		kontrol("Viego E: 0,6 sn sonra hareket hızı geri geldi", hizGeri, Math.abs(hizGeri - 0.35) < 0.001);
		// Sisten çıkınca hepsi biter
		s.runCommand("tp @p 30.5 -60 0.5 0 0");
		c.waitTicks(8);
		boolean disarida = s.computeOnServer(sv -> !YikikKral.siste(oyuncu(sv), durum(sv)));
		double shDis = s.computeOnServer(sv -> st(sv).bonus("saldiriHizi") + st(sv).bonus("hareket"));
		boolean kamuflajDis = s.computeOnServer(sv -> Kamuflaj.aktif(oyuncu(sv)));
		kontrol("Viego E: sisten çıkınca bonuslar ve kamuflaj biter", shDis, disarida && shDis < 0.001 && !kamuflajDis);
		duvarSisi();
	}

	/** Sunucu oyun saati {@code zaman} olana dek bekler (yayılma / süre ölçümleri tick kaymasından etkilenmesin). */
	private void zamanaDek(long zaman) {
		long simdi = s.computeOnServer(sv -> sv.overworld().getGameTime());
		if (zaman > simdi) c.waitTicks((int) (zaman - simdi));
	}

	private boolean sisteNokta(double x, double z) {
		return s.computeOnServer(sv -> YikikKral.sisteNokta(oyuncu(sv), durum(sv), new Vec3(x, -60, z)));
	}

	/**
	 * Köşeli (L biçimli) duvara Ecel Yolu: 3 blok yüksek, 1 blok kalın duvar; yatay kol z = 8'de x -6…6, dikey kol x = 6'da
	 * z 8…16. Hayalet (0, 8)'e çarpar (~5. tick). Sis duvarın içinden geçmez: duvar boyunca iki yöne yayılır (1200 birim/sn ≈
	 * 1,07 blok/tick), köşeyi döner, parçanın çevresini dolaşıp arkasına ancak yol uzunluğu kadar sonra ulaşır.
	 */
	private void duvarSisi() {
		sifir();
		s.runCommand("fill -6 -60 8 6 -58 8 minecraft:stone");
		s.runCommand("fill 6 -60 9 6 -58 16 minecraft:stone");
		c.waitTicks(2);
		yetenek(2);
		long t0 = s.computeOnServer(sv -> sv.overworld().getGameTime());
		zamanaDek(t0 + 9);
		double[] e = YikikKral.sonE;
		boolean on = sisteNokta(0.5, 6.5), arkaErken = sisteNokta(0.5, 9.5), uzakErken = sisteNokta(8.5, 12.5);
		kontrol("Viego E duvar: hayalet duvara çarptı (7,5 blok)", e == null ? -1 : e[0], e != null && e[1] == 1 && Math.abs(e[0] - 7.5) < 0.5);
		kontrol("Viego E duvar: duvarın önü siste", on, on);
		kontrol("Viego E duvar: sis duvarın içinden arkaya geçmez (çarpmadan hemen sonra arkası temiz)", !arkaErken, !arkaErken);
		kontrol("Viego E duvar: yayılma zaman alır (köşenin ötesi henüz temiz)", !uzakErken, !uzakErken);
		zamanaDek(t0 + 22); // çarpmadan ~17 tick sonra: kollar ön yüz boyunca uçlara ve köşenin ötesine vardı
		boolean solUc = sisteNokta(-5.5, 6.5), koseOtesi = sisteNokta(8.5, 12.5), seritDisi = sisteNokta(-5.5, -3.5), seritIci = sisteNokta(-5.5, 0.5);
		kontrol("Viego E duvar: sis duvar boyunca yayıldı (yolun 6 blok yanında, duvarın dibi)", solUc, solUc);
		kontrol("Viego E duvar: sis köşeyi dönüp dikey kolu izledi", koseOtesi, koseOtesi);
		kontrol("Viego E duvar: 500 birimlik (~8,9 blok) şeridin içi siste", seritIci, seritIci);
		kontrol("Viego E duvar: şeridin dışı (duvardan 11 blok) temiz", !seritDisi, !seritDisi);
		zamanaDek(t0 + 46); // çarpmadan ~40 tick sonra: iki kol parçanın arkasında buluştu
		boolean arka = sisteNokta(0.5, 9.5), icKose = sisteNokta(4.5, 10.5), duvarUstu = sisteNokta(0.5, 8.5);
		int hucre = e == null ? 0 : (int) e[2];
		kontrol("Viego E duvar: kollar parçayı dolaşıp arkasına ulaştı", arka, arka);
		kontrol("Viego E duvar: iç köşe (girinti) siste", icKose, icKose);
		kontrol("Viego E duvar: duvarın kendi hücresi sis değil", !duvarUstu, !duvarUstu);
		kontrol("Viego E duvar: hücre kümesi yolun şeridinden büyük", hucre, hucre > 300);
		// Kuşbakışı görüntü: sis L duvarın çevresini izliyor
		s.runCommand("tp @p 0.5 -30 9.5 0 90"); // 30 blok yukarıdan; ekranın üstü güney (+Z): Viego alttan yukarı doğru atmış görünür
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		c.waitTicks(3);
		c.takeScreenshot(ekranOnEki + "duvar-sisi");
		c.runOnClient(mc -> {
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		c.waitTicks(2);
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
		// Süre: her hücre başladığı andan 8 sn sonra biter. Yol ve ön yüz ~t0+165'te; kolların en son vardığı iç taraf
		// (dikey kolun batı yüzü, çarpmadan ~24 blok yol) ~t0+187'de
		zamanaDek(t0 + 174);
		boolean onBitti = !sisteNokta(0.5, 6.5), arkaSuruyor = sisteNokta(4.5, 12.5);
		kontrol("Viego E duvar: yol sisi 8 sn sonra bitti, geç başlayan arka taraf sürüyor", "ön bitti=" + onBitti + " arka sürüyor=" + arkaSuruyor, onBitti && arkaSuruyor);
		zamanaDek(t0 + 200);
		boolean hepsiBitti = !sisteNokta(0.5, 9.5) && !sisteNokta(4.5, 12.5);
		kontrol("Viego E duvar: bütün sis bitti", hepsiBitti, hepsiBitti);
		s.runCommand("fill -6 -60 8 6 -58 16 minecraft:air");
		c.waitTicks(2);
	}

	// --- R: Kederli Yürek ---------------------------------------------------------------------------------------------------------

	private void yikim() {
		sifir();
		int a = kukla(0, 6), b = kukla(2.5, 6);
		s.runOnServer(sv -> kuklaVarlik(sv, a).setHealth(500));
		yetenek(3);
		c.waitTicks(5);
		double erken = s.computeOnServer(sv -> oyuncu(sv).getZ());
		c.waitTicks(8);
		f5Ekran("yikim");
		double z = s.computeOnServer(sv -> oyuncu(sv).getZ());
		float ha = kayip(a) - 500, hb = kayip(b);
		double itme = s.computeOnServer(sv -> kuklaVarlik(sv, b).position().subtract(kuklaVarlik(sv, a).position()).horizontalDistance());
		double[] r = YikikKral.sonR;
		kontrol("Viego R: 0,5 sn sarma bitmeden ışınlanmaz", erken, erken < 1.5);
		kontrol("Viego R: hedef noktaya ışınlandı", z, z > 5 && z < 7.5);
		kontrol("Viego R: en yaralıya SG×1,2 + eksik canın %20'si = 250", ha, Math.abs(ha - (SG * 1.2 + 500 * 0.2)) < 2);
		kontrol("Viego R: öbür düşmana SG×1,2 = 150", hb, Math.abs(hb - SG * 1.2) < 1.5);
		kontrol("Viego R: iki hedef, eksik can payı 100", r == null ? -1 : r[1], r != null && r[2] == 2 && Math.abs(r[1] - 100) < 0.5);
		kontrol("Viego R: öbür düşman 400 birime itildi", itme, itme > 5.5);
		temizle();
	}

	// --- Pasif: hortlak, sarma, ele geçirme ------------------------------------------------------------------------------------------

	private void eleGecirme() {
		sifir();
		float azami = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
		Statlar asilSt = s.computeOnServer(sv -> st(sv));
		double bonusSh = s.computeOnServer(sv -> st(sv).bonusSaldiriHizi());
		s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * 0.5F));
		int h = hortlak("tilki_buyucu", 1.8, 2.5);
		c.waitTicks(4);
		f5Ekran("hortlak");
		double canOnce = lolCan();
		saldir(h);
		c.waitTicks(3);
		boolean sariyor = s.computeOnServer(sv -> YikikKral.sariyor(asil(sv)));
		boolean dokunulmaz = s.computeOnServer(sv -> Dokunulmazlik.aktif(oyuncu(sv)));
		boolean erken = aktif();
		kontrol("Viego pasif: hortlağa vuruş sarmayı başlattı", sariyor, sariyor);
		kontrol("Viego pasif: sararken hedef alınamaz", dokunulmaz, dokunulmaz);
		kontrol("Viego pasif: 1 sn dolmadan ele geçirme yok", !erken, !erken);
		yetenek(0); // sararken yetenek kullanılamaz
		c.waitTicks(1);
		kontrol("Viego pasif: sararken yetenek yok", YikikKral.sonQ, YikikKral.sonQ < 0);
		f5Ekran("sarma");
		c.waitTicks(16);
		boolean ele = aktif();
		String etkin = etkinId();
		String asilId = s.computeOnServer(sv -> asil(sv).sampiyon.id());
		String gorunum = s.computeOnServer(sv -> KitOdunc.gorunum(oyuncu(sv)));
		double z = s.computeOnServer(sv -> oyuncu(sv).getZ());
		double oran = s.computeOnServer(sv -> (double) (oyuncu(sv).getHealth() / oyuncu(sv).getMaxHealth()));
		double beklenenIyilesme = 2000 * (2 + bonusSh * 5) / 100;
		boolean hortlakKalkti = s.computeOnServer(sv -> Kalinti.sahibinkiler(oyuncu(sv).getUUID()).isEmpty());
		boolean dokunulur = s.computeOnServer(sv -> !Dokunulmazlik.aktif(oyuncu(sv)));
		kontrol("Viego pasif: 1 sn sonra ele geçirme başladı", ele, ele);
		kontrol("Viego pasif: etkin kit Ahri", etkin, "tilki_buyucu".equals(etkin));
		kontrol("Viego pasif: asıl şampiyon Viego kalır", asilId, ID.equals(asilId));
		kontrol("Viego pasif: görünüm hedefin bedeni", gorunum, "tilki_buyucu".equals(gorunum));
		double x = s.computeOnServer(sv -> oyuncu(sv).getX());
		kontrol("Viego pasif: hortlağın yerine geçti", z, Math.abs(z - 3.0) < 0.8 && Math.abs(x - 2.3) < 0.8);
		kontrol("Viego pasif: hortlak tüketildi, hedef alınabilir", hortlakKalkti && dokunulur, hortlakKalkti && dokunulur);
		kontrol("Viego pasif: iyileşme = hedef azami canının %(2 + 5×bonus SH) = " + Math.round(beklenenIyilesme), YikikKral.sonIyilesme,
				Math.abs(YikikKral.sonIyilesme - beklenenIyilesme) < 0.5);
		kontrol("Viego pasif: can yüzdesi korunur (%50 + iyileşme)", oran, oran > 0.5 && oran < 0.6);
		f5Ekran("ele-gecirme");
		// R kilidi (ilk 1,5 sn): basılsa da ele geçirme sürer
		yetenek(3);
		c.waitTicks(2);
		boolean kilitli = aktif();
		kontrol("Viego pasif: ilk 1,5 sn R kilitli", kilitli, kilitli);
		// Ödünç Q (Ahri'nin küresi): hasar verir, mana harcamaz
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		int k = kukla(0, 5);
		c.waitTicks(3);
		yetenek(0);
		c.waitTicks(25);
		float hq = kayip(k);
		double mana = s.computeOnServer(sv -> st(sv).maxMana() - st(sv).mana);
		boolean catal = s.computeOnServer(sv -> st(sv).catalSahibi == asil(sv).statlar);
		// Ele geçirmede işaretli hedefe vuruş: ikinci vuruş yok, aynı hasar "isabette ek hasar" olur (isabet etkisi tetiklemez)
		YikikKral.sonIkinci = -1;
		YikikKral.sonIkinciIyilesme = -1;
		double eleSg = s.computeOnServer(sv -> st(sv).ad()), eleYg = s.computeOnServer(sv -> st(sv).ap());
		saldir(k);
		c.waitTicks(12);
		float eleVurus = kayip(k) - hq;
		double eleEk = eleSg * 0.2 + eleYg * 0.15;
		double eleBeklenen = eleSg + Math.max(30, (1000 - hq) * 0.06) + eleEk;
		kontrol("Viego pasif: ele geçirmede ek hasar bedenin statlarından (SG×0,2 + YG×0,15)", YikikKral.sonIkinci, Math.abs(YikikKral.sonIkinci - eleEk) < 0.01);
		kontrol("Viego pasif: ele geçirmede ikinci vuruş isabet etkisi tetiklemez", !YikikKral.sonIkinciEtkili, !YikikKral.sonIkinciEtkili);
		kontrol("Viego pasif: ele geçirmede vuruş = SG + tek %6 can + ek hasar = " + Math.round(eleBeklenen), eleVurus, Math.abs(eleVurus - eleBeklenen) < 2.5);
		kontrol("Viego pasif: ele geçirmede ek hasar iyileştirir", YikikKral.sonIkinciIyilesme, YikikKral.sonIkinciIyilesme > 1);
		kontrol("Viego pasif: ödünç Q hasar verdi", hq, hq > 50);
		kontrol("Viego pasif: ödünç yetenek mana harcamaz", mana, mana < 0.5);
		kontrol("Viego pasif: statlar asıl statların çatalı", catal, catal);
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		c.waitTicks(6);
		c.takeScreenshot(ekranOnEki + "ele-hud");
		// Bedelsiz R: ele geçirme biter, R atılır, kendi beklemesi başlamaz
		temizle();
		int ya = kukla(0, 6);
		c.waitTicks(3);
		yetenek(3);
		c.waitTicks(2);
		boolean bitti = !aktif();
		c.waitTicks(12);
		float hr = kayip(ya);
		int rSayac = s.computeOnServer(sv -> durum(sv).sayaclar[3]);
		kontrol("Viego pasif: R ele geçirmeyi bitirdi", bitti, bitti);
		kontrol("Viego pasif: bedelsiz R vurdu (SG×1,2 = 150)", hr, Math.abs(hr - SG * 1.2) < 2);
		kontrol("Viego pasif: bedelsiz R kendi beklemesini başlatmaz", rSayac, rSayac == 0);
		temizle();
		temizDurum("R ile bitiş", azami, asilSt);

		// Süre sonu: 10 sn sonra kendiliğinden biter, statlar ve azami can geri gelir
		sifir();
		azami = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
		asilSt = s.computeOnServer(sv -> st(sv));
		int h2 = hortlak("kral_muhafizi", 0, 2.5);
		saldir(h2);
		c.waitTicks(24);
		boolean ele2 = aktif();
		float azamiEle = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
		int kalan = s.computeOnServer(sv -> KitOdunc.kalan(oyuncu(sv)));
		kontrol("Viego pasif: Garen ele geçirildi", ele2, ele2 && "kral_muhafizi".equals(etkinId()));
		kontrol("Viego pasif: azami can hedefin temel statlarından", azamiEle, Math.abs(azamiEle - azami) > 0.01);
		kontrol("Viego pasif: süre 10 sn", kalan, kalan > 185 && kalan <= 200);
		c.waitTicks(kalan + 4);
		boolean sureBitti = !aktif();
		kontrol("Viego pasif: 10 sn sonra ele geçirme bitti", sureBitti, sureBitti);
		temizDurum("süre sonu", azami, asilSt);
	}

	/** Ödünç bittikten sonra: etkin şampiyon Viego, asıl statlar geri, çatal bağı yok, azami can eski, görünüm temiz. */
	private void temizDurum(String ne, float azami, Statlar asilSt) {
		String id = etkinId();
		boolean ayni = s.computeOnServer(sv -> st(sv) == asilSt && st(sv).catalSahibi == null);
		float simdi = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
		String gorunum = s.computeOnServer(sv -> KitOdunc.gorunum(oyuncu(sv)));
		boolean kanal = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)));
		boolean form = s.computeOnServer(sv -> Donusum.of(durum(sv)) == null);
		boolean tamam = ID.equals(id) && ayni && Math.abs(simdi - azami) < 0.01 && ID.equals(gorunum) && !kanal && form;
		kontrol("Ödünç temizliği (" + ne + "): Viego, asıl statlar, azami can, görünüm, kanal yok",
				id + " stat=" + ayni + " can=" + simdi + "/" + azami + " gorunum=" + gorunum + " kanal=" + kanal, tamam);
	}

	// --- Bitiş yolları: başka hortlak, ölüm, şampiyon değişimi -----------------------------------------------------------------------

	private void bitisYollari() {
		// Başka hortlağa saldırmak ele geçirmeyi bitirir ve yenisini başlatır
		sifir();
		float azami = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
		Statlar asilSt = s.computeOnServer(sv -> st(sv));
		odunc("tilki_buyucu", 0);
		c.waitTicks(3);
		int h = hortlak("kral_muhafizi", 0, 2.5);
		int baslayan = KitOdunc.baslayan;
		s.runOnServer(sv -> {
			st(sv).sonrakiSaldiri = 0;
			com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, h));
		});
		c.waitTicks(2);
		boolean ara = !aktif() && s.computeOnServer(sv -> YikikKral.sariyor(asil(sv)));
		c.waitTicks(22);
		boolean yeni = aktif() && "kral_muhafizi".equals(etkinId());
		kontrol("Viego pasif: başka hortlağa saldırı ele geçirmeyi bitirip sarmayı başlattı", ara, ara);
		kontrol("Viego pasif: yeni beden Garen", yeni, yeni && KitOdunc.baslayan == baslayan + 1);

		// Ölüm: ele geçirme biter, hortlaklar kaybolur
		hortlak("tilki_buyucu", 3, 3);
		s.runOnServer(sv -> AbilityManager.oyuncuOldu(oyuncu(sv)));
		c.waitTicks(3);
		boolean olum = !aktif();
		boolean hortlakYok = s.computeOnServer(sv -> Kalinti.sahibinkiler(oyuncu(sv).getUUID()).isEmpty());
		kontrol("Viego pasif: ölünce ele geçirme biter", olum, olum);
		kontrol("Viego pasif: ölünce hortlaklar kaybolur", hortlakYok, hortlakYok);
		temizDurum("ölüm", azami, asilSt);

		// Sararken ölüm: hortlak kalır mı değil; sarma kesilir, dokunulmazlık kalkar
		sifir();
		int h2 = hortlak("tilki_buyucu", 0, 2.5);
		saldir(h2);
		c.waitTicks(5);
		s.runOnServer(sv -> AbilityManager.oyuncuOldu(oyuncu(sv)));
		c.waitTicks(25);
		boolean kesildi = !aktif() && s.computeOnServer(sv -> !YikikKral.sariyor(asil(sv)) && !Dokunulmazlik.aktif(oyuncu(sv)));
		kontrol("Viego pasif: sararken ölüm sarmayı keser, ele geçirme başlamaz", kesildi, kesildi);

		// Şampiyon değişimi: ödünç biter, yeni şampiyon temiz başlar
		sifir();
		odunc("vahsi_cadi", 1);
		c.waitTicks(3);
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "pusu_aslani"));
		c.waitTicks(3);
		String id = etkinId();
		boolean temiz = !aktif() && s.computeOnServer(sv -> st(sv).catalSahibi == null && AbilityManager.asilDurum(oyuncu(sv)) == durum(sv));
		String gorunum = s.computeOnServer(sv -> KitOdunc.gorunum(oyuncu(sv)));
		kontrol("Ödünç: şampiyon değişince biter, yeni şampiyon temiz", id + " gorunum=" + gorunum, "pusu_aslani".equals(id) && temiz && "pusu_aslani".equals(gorunum));
	}

	// --- Ödünç bitince ödünç kitten kalanlar (LoL wiki: yeteneklerden gelen etkiler hemen kalkar, kalkan kalır) --------------------

	private void bitisteKalanlar() {
		// Garen'in Cesaret'i (W): süreli hasar azaltma ödünç şampiyonun kodundan gelir → bitince hemen düşer.
		// Aynı sırada eşya / rün benzeri dış kaynaktan gelen süreli bonus ve kalkan kalır.
		sifir();
		odunc("kral_muhafizi", 0);
		c.waitTicks(3);
		yetenek(1);
		c.waitTicks(3);
		s.runOnServer(sv -> {
			st(sv).geciciEkle("hareket", "test_dis", 0.1, 400, sv.overworld().getGameTime());
			com.kuzencraft.sampiyonlar.champion.Destek.kalkan(oyuncu(sv), 100, 400, "test_kalkan");
		});
		boolean cesaret = s.computeOnServer(sv -> gecici(sv, "cesaret"));
		kontrol("Ödünç: Garen'in W bonusu ele geçirmede işliyor", cesaret, cesaret);
		s.runOnServer(sv -> KitOdunc.bitir(oyuncu(sv), KitOdunc.Neden.SURE));
		c.waitTicks(2);
		boolean dustu = s.computeOnServer(sv -> !gecici(sv, "cesaret"));
		boolean disKaldi = s.computeOnServer(sv -> gecici(sv, "test_dis"));
		float kalkan = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.Destek.kalkanKalan(oyuncu(sv), "test_kalkan"));
		kontrol("Ödünç bitti: ödünç şampiyonun yeteneğinden gelen süreli bonus hemen düştü", dustu, dustu);
		kontrol("Ödünç bitti: ödünç kit dışından gelen süreli bonus kaldı", disKaldi, disKaldi);
		kontrol("Ödünç bitti: kalkan korunur", kalkan, kalkan > 1);
		s.runOnServer(sv -> {
			st(sv).geciciKaldir("test_dis");
			com.kuzencraft.sampiyonlar.champion.Destek.hepsiniTemizle();
		});
		// Morgana'nın Eziyet Veren Gölge'si (W): yere bırakılan alan ödünç bitince kendi süresince kalır (LoL'de kural yazılmamış)
		sifir();
		odunc("kara_melek", 0);
		c.waitTicks(3);
		s.runCommand("tp @p 0.5 -60 0.5 0 20");
		yetenek(1);
		c.waitTicks(4);
		long alanOnce = s.computeOnServer(sv -> (long) com.kuzencraft.sampiyonlar.champion.Alan.aktifler().size());
		s.runOnServer(sv -> KitOdunc.bitir(oyuncu(sv), KitOdunc.Neden.SURE));
		c.waitTicks(3);
		long alanSonra = s.computeOnServer(sv -> (long) com.kuzencraft.sampiyonlar.champion.Alan.aktifler().size());
		kontrol("Ödünç bitti: yere bırakılmış alan kendi süresince kalır", alanOnce + " → " + alanSonra, alanOnce >= 1 && alanSonra == alanOnce);
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		c.waitTicks(120);
	}

	private static boolean gecici(MinecraftServer sv, String anahtar) {
		for (Statlar.GeciciGorunum g : st(sv).geciciler(sv.overworld().getGameTime())) if (g.anahtar().equals(anahtar)) return true;
		return false;
	}

	// --- Katılım yolu: kum havuzunda kukla hortlağı ---------------------------------------------------------------------------------

	private void kuklaHortlagi() {
		// Varsayılan (LoL): kukla şampiyon değildir, hortlak bırakmaz
		sifir();
		int k0 = kukla(0, 2);
		s.runOnServer(sv -> kuklaVarlik(sv, k0).setHealth(5));
		saldir(k0);
		c.waitTicks(6);
		boolean yok = s.computeOnServer(sv -> Kalinti.sahibinkiler(oyuncu(sv).getUUID()).isEmpty());
		kontrol("Viego pasif: varsayılan ayarda öldürülen kukla hortlak bırakmaz (LoL)", yok, yok);
		s.runOnServer(Kukla::temizle);
		c.waitTicks(25);
		// Deneme ayarı açıkken (config kuklaOlumPasifleri) kukla rastgele bir şampiyonun hortlağını bırakır
		com.kuzencraft.sampiyonlar.Ayarlar.get().kuklaOlumPasifleri = true;
		try {
			kuklaHortlagiAcik();
		} finally {
			com.kuzencraft.sampiyonlar.Ayarlar.get().kuklaOlumPasifleri = false;
		}
	}

	private void kuklaHortlagiAcik() {
		sifir();
		int k = kukla(0, 2);
		s.runOnServer(sv -> kuklaVarlik(sv, k).setHealth(5));
		saldir(k);
		c.waitTicks(6);
		List<String> hortlaklar = s.computeOnServer(sv -> {
			List<String> l = new ArrayList<>();
			for (Kalinti x : Kalinti.sahibinkiler(oyuncu(sv).getUUID())) l.add(x.etiket());
			return l;
		});
		boolean gecerli = hortlaklar.size() == 1 && !ID.equals(hortlaklar.getFirst()) && ChampionRegistry.get(hortlaklar.getFirst()) != null;
		kontrol("Viego pasif: ayar açıkken öldürülen kukla bir şampiyonun hortlağını bıraktı", hortlaklar, gecerli);
		// Hortlağı yalnız sahibi normal vuruşla hedef alır; yetenekler (düşman listesi) görmez
		boolean dusmanDegil = s.computeOnServer(sv -> {
			List<Kalinti> l = Kalinti.sahibinkiler(oyuncu(sv).getUUID());
			return !l.isEmpty() && !KitleKontrol.dusmanMi(oyuncu(sv), l.getFirst())
					&& com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.hedefOlabilir(oyuncu(sv), l.getFirst());
		});
		kontrol("Kalıntı: yeteneklere hedef değil, sahibinin vuruşuna hedef", dusmanDegil, dusmanDegil);
		s.runOnServer(Kukla::temizle);
		c.waitTicks(165);
		boolean bitti = s.computeOnServer(sv -> Kalinti.sahibinkiler(oyuncu(sv).getUUID()).isEmpty());
		kontrol("Viego pasif: hortlak 8 sn sonra kaybolur", bitti, bitti);
	}

	// --- Zor kitler -----------------------------------------------------------------------------------------------------------------

	private void zorKitler() {
		zorKit("vahsi_cadi", 0, "dönüşümlü (insan)");
		zorKit("vahsi_cadi", 1, "dönüşümlü (öldüğü form: puma)");
		zorKit("cekic_mucit", 1, "dönüşümlü (ikinci form)");
		zorKit("orumcek_kralice", 0, "dönüşümlü + yavrular");
		zorKit("kor_kesis", 0, "iki aşamalı, enerjili");
		zorKit("duman_ninja", 0, "enerjili, iki aşamalı");
		zorKit("golge_ustasi", 0, "enerjili, gölge");
		zorKit("bosluk_kahini", 0, "yoldaşlı (hiçlik yavruları)");
		zorKit("diken_bahcivan", 0, "yoldaşlı (bitkiler)");
		zorKit("disli_profesor", 0, "yoldaşlı (taretler)");
		zorKit("zaman_bukucu", 0, "geri sarma kaydı");
		zorKit("yeminli_mizrak", 0, "vuruşa bağlı pasif");
		zorKit(ID, 0, "Viego Viego'yu ele geçirir");
	}

	/** Kukla ölmüş olabilir (taramada güçlü kitler): varsa vur. */
	private void guvenliSaldir(int id) {
		s.runOnServer(sv -> {
			if (kuklaVarlik(sv, id) == null || !kuklaVarlik(sv, id).isAlive()) return;
			st(sv).sonrakiSaldiri = 0;
			com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, id));
		});
	}

	private void zorKit(String id, int form, String etiket) {
		sifir();
		float azami = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
		Statlar asilSt = s.computeOnServer(sv -> st(sv));
		int k = kukla(0, 3);
		c.waitTicks(2);
		int varlik = varlikSayisi();
		int hata = HataKalkani.yakalanan;
		odunc(id, form);
		c.waitTicks(3);
		boolean basladi = aktif() && id.equals(etkinId());
		int formu = s.computeOnServer(sv -> Donusum.of(durum(sv)) == null ? 0 : Donusum.of(durum(sv)).form());
		for (int tur = 0; tur < 2; tur++) { // ikinci tur: iki aşamalı yeteneklerin ikinci basışı
			for (int slot = 0; slot < 3; slot++) {
				s.runCommand("tp @p 0.5 -60 0.5 0 0");
				yetenek(slot);
				c.waitTicks(tur == 0 ? 7 : 4);
				int y = slot;
				s.runOnServer(sv -> AbilityManager.tusBirakildi(oyuncu(sv), y));
			}
			guvenliSaldir(k);
			c.waitTicks(4);
		}
		double mana = s.computeOnServer(sv -> st(sv).maxMana() - st(sv).mana);
		boolean hasar = kayip(k) != 0; // -1: kukla öldü (o da hasardır)
		s.runOnServer(sv -> KitOdunc.bitir(oyuncu(sv), KitOdunc.Neden.SURE));
		c.waitTicks(30);
		int varlikSonra = varlikSayisi();
		kontrol("Zor kit " + id + " (" + etiket + "): ödünç başladı, form " + form, formu, basladi && formu == form);
		kontrol("Zor kit " + id + ": yetenekler/vuruş hasar verdi, mana/enerji harcanmadı", mana, hasar && mana < 0.5);
		kontrol("Zor kit " + id + ": bitince çağrılan birim kalmadı (" + varlik + " → " + varlikSonra + ") " + kalanlar, varlikSonra, varlikSonra <= varlik);
		kontrol("Zor kit " + id + ": yakalanan hata yok", HataKalkani.yakalanan - hata, HataKalkani.yakalanan == hata);
		temizDurum(id, azami, asilSt);
		// Viego'nun kendi kiti ödünçten sonra çalışır
		temizle();
		int k2 = kukla(0, 5);
		s.runCommand("tp @p 0.5 -60 0.5 0 0");
		s.runOnServer(sv -> AbilityManager.sayaclariSifirla(oyuncu(sv)));
		c.waitTicks(2);
		yetenek(0);
		c.waitTicks(10);
		float q = kayip(k2);
		kontrol("Zor kit " + id + ": sonrasında Viego Q'su çalışır (172,5)", q, Math.abs(q - (85 + SG * 0.7)) < 1.5);
		temizle();
	}

	/** Bütün şampiyonlar: ödünç al, üç temel yeteneği bas, bitir; hata yakalanmamalı, durum temiz dönmeli. */
	private void tumSampiyonlar() {
		sifir();
		float azami = s.computeOnServer(sv -> oyuncu(sv).getMaxHealth());
		Statlar asilSt = s.computeOnServer(sv -> st(sv));
		c.waitTicks(2);
		int varlik = varlikSayisi();
		int hata = HataKalkani.yakalanan;
		List<String> idler = s.computeOnServer(sv -> {
			List<String> l = new ArrayList<>();
			for (Champion ch : ChampionRegistry.all()) l.add(ch.id());
			l.sort(null);
			return l;
		});
		List<String> bozuk = new ArrayList<>();
		for (String id : idler) {
			int once = HataKalkani.yakalanan;
			s.runCommand("tp @p 0.5 -60 0.5 0 0");
			s.runOnServer(Kukla::temizle);
			int k = kukla(0, 3);
			odunc(id, 0);
			c.waitTicks(1);
			boolean basladi = aktif() && id.equals(etkinId());
			for (int slot = 0; slot < 3; slot++) {
				yetenek(slot);
				c.waitTicks(2);
			}
			guvenliSaldir(k);
			c.waitTicks(3);
			s.runOnServer(sv -> KitOdunc.bitir(oyuncu(sv), KitOdunc.Neden.SURE));
			c.waitTicks(2);
			boolean temiz = s.computeOnServer(sv -> ID.equals(durum(sv).sampiyon.id()) && st(sv) == asilSt && st(sv).catalSahibi == null
					&& Math.abs(oyuncu(sv).getMaxHealth() - azami) < 0.01 && !Kanal.aktif(oyuncu(sv)) && oyuncu(sv).isAlive());
			if (!basladi || !temiz || HataKalkani.yakalanan != once) bozuk.add(id + (basladi ? "" : " başlamadı") + (temiz ? "" : " kirli")
					+ (HataKalkani.yakalanan != once ? " hata" : ""));
			s.runOnServer(sv -> {
				Kalinti.hepsiniTemizle();
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			});
		}
		c.waitTicks(60);
		int varlikSonra = varlikSayisi();
		kontrol("Bütün şampiyonlar (" + idler.size() + "): ödünç al / kullan / bitir temiz " + bozuk, bozuk.size(), bozuk.isEmpty() && idler.size() >= 74);
		kontrol("Bütün şampiyonlar: yakalanan hata yok", HataKalkani.yakalanan - hata, HataKalkani.yakalanan == hata);
		kontrol("Bütün şampiyonlar: sonunda çağrılan birim kalmadı (" + varlik + " → " + varlikSonra + ") " + kalanlar, varlikSonra, varlikSonra <= varlik);
		temizDurum("tarama", azami, asilSt);
		temizle();
	}

	// --- Görünüm ---------------------------------------------------------------------------------------------------------------------

	private void gorunum() {
		sifir();
		c.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			mc.gui.hud.getChat().clearMessages(false);
		});
		c.waitTicks(4);
		c.takeScreenshot(ekranOnEki + "skin-on");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		c.waitTicks(2);
	}

	// --- Maçta: eşya takası ----------------------------------------------------------------------------------------------------------

	private static Mac.Istatistik ist(MinecraftServer sv) {
		return Mac.istatistik(oyuncu(sv));
	}

	private void macEsyalari() {
		Minyonlar.dalgalarKapali = true;
		Dukkan.pasifAltinKapali = true;
		s.runOnServer(sv -> {
			KitOdunc.bitir(oyuncu(sv), KitOdunc.Neden.SIFIRLAMA);
			VadiNoktalari n = new VadiNoktalari();
			n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -45);
			n.kirmizi = new VadiNoktalari.Us(60.5, -60, 60.5, 135);
			VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("execute as @p run vadi katil mavi");
		s.computeOnServer(Mac::baslat);
		c.waitTicks(5);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), ID));
		c.waitTicks(70);
		kontrol("Maç başladı", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);
		s.runCommand("tp @p 25.5 -60 25.5 0 0"); // fıskiye dışında
		c.waitTicks(3);
		// Viego'nun eşyası: Uzun Kılıç; rakip Ahri'nin eşyası: Büyü Kitabı
		s.runOnServer(sv -> {
			Mac.Istatistik i = ist(sv);
			i.esyalar.set(0, "uzun_kilic");
			i.adetler[0] = 1;
			Dukkan.statlariUygula(oyuncu(sv));
		});
		c.waitTicks(2);
		double sgOnce = s.computeOnServer(sv -> st(sv).bonusAd());
		String totem = s.computeOnServer(sv -> ist(sv).esyalar.get(Totemler.YUVA));
		Statlar asilSt = s.computeOnServer(sv -> st(sv));
		UUID sahteId = UUID.fromString("00000000-0000-0000-0000-0000000f2401");
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(sahteId, "ViegoSahte"));
			kadroya(f, "kirmizi");
			AbilityManager.sampiyonSec(f, ChampionRegistry.get("tilki_buyucu"));
			StatMotoru.uygula(f, AbilityManager.durum(f).statlar);
			f.setPos(p.getX(), p.getY(), p.getZ() + 2.5);
			Mac.Istatistik fi = Mac.istatistik(f);
			fi.esyalar.set(0, "buyu_kitabi");
			fi.adetler[0] = 1;
			// Viego hasar verdi, rakip öldü (katılım yolu): hortlak rakibin kitini ve eşyalarını taşır
			var kaynak = p.damageSources().playerAttack(p);
			Katilim.hasar(f, kaynak);
			Katilim.oldu(f, kaynak);
		});
		c.waitTicks(2);
		int h = s.computeOnServer(sv -> {
			List<Kalinti> l = Kalinti.sahibinkiler(oyuncu(sv).getUUID());
			return l.isEmpty() ? -1 : l.getFirst().getId();
		});
		String etiket = h < 0 ? "" : s.computeOnServer(sv -> ((Kalinti) sv.overworld().getEntity(h)).etiket());
		kontrol("Maç: katılım aldığı rakip şampiyon hortlak bıraktı", etiket, "tilki_buyucu".equals(etiket));
		if (h >= 0) {
			saldir(h);
			c.waitTicks(25);
			boolean ele = aktif();
			String e0 = s.computeOnServer(sv -> ist(sv).esyalar.get(0));
			String totemEle = s.computeOnServer(sv -> ist(sv).esyalar.get(Totemler.YUVA));
			double sgEle = s.computeOnServer(sv -> st(sv).bonusAd());
			double ygEle = s.computeOnServer(sv -> st(sv).ap());
			String dukkan = s.computeOnServer(sv -> String.valueOf(Dukkan.satinAl(oyuncu(sv), "uzun_kilic")));
			kontrol("Maç: ele geçirme başladı", ele, ele);
			kontrol("Maç: hedefin eşyası takıldı (Büyü Kitabı)", e0, "buyu_kitabi".equals(e0));
			kontrol("Maç: totem Viego'nun kalır", totemEle, totem.equals(totemEle));
			kontrol("Maç: statlar hedefin eşyalarından (SG bonusu 0, YG > 0)", ygEle, sgEle < 0.01 && ygEle >= 15);
			kontrol("Maç: ele geçirmede dükkân kilitli", dukkan, dukkan.contains("odunc"));
			s.runOnServer(sv -> KitOdunc.bitir(oyuncu(sv), KitOdunc.Neden.SURE));
			c.waitTicks(3);
			String e1 = s.computeOnServer(sv -> ist(sv).esyalar.get(0));
			double sgSonra = s.computeOnServer(sv -> st(sv).bonusAd());
			double ygSonra = s.computeOnServer(sv -> st(sv).ap());
			boolean ayni = s.computeOnServer(sv -> st(sv) == asilSt);
			kontrol("Maç: bitince Viego'nun eşyası geri geldi (Uzun Kılıç)", e1, "uzun_kilic".equals(e1));
			kontrol("Maç: bitince statlar Viego'nun eşyalarından", sgSonra, ayni && Math.abs(sgSonra - sgOnce) < 0.01 && ygSonra < 0.01);
		}
		// Ölüm özeti: bedeni ele geçirmiş rakip Viego'nun hasarı. Kaynak Viego görünür; satırlar yeteneğin gerçek sahibinin
		// adıyla (Q = ele geçirilen Ahri'nin Q'su, R = Viego'nun kendi R'si)
		List<String> ozet = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			p.setHealth(p.getMaxHealth());
			FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(sahteId, "ViegoSahte"));
			AbilityManager.sampiyonSec(f, ChampionRegistry.get(ID));
			StatMotoru.uygula(f, AbilityManager.durum(f).statlar);
			KitOdunc.baslat(f, KitOdunc.Kaynak.tam(ChampionRegistry.get("tilki_buyucu")), AYAR);
			com.kuzencraft.sampiyonlar.mac.OlumOzeti.yetenekKullanildi(f, 0);
			Hasar.yetenek(f, p, 60, Hasar.Tur.BUYU);
			com.kuzencraft.sampiyonlar.mac.OlumOzeti.yetenekKullanildi(f, 3);
			Hasar.yetenek(f, p, 40, Hasar.Tur.FIZIKSEL);
			List<String> l = new ArrayList<>();
			for (var kaynak : com.kuzencraft.sampiyonlar.mac.OlumOzeti.ozet(p).kaynaklar()) {
				l.add("kaynak=" + kaynak.sampiyon());
				for (var satir : kaynak.satirlar()) l.add("satir=" + satir.ad().getString());
			}
			l.add("q=" + com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(ChampionRegistry.get("tilki_buyucu"), 0).getString());
			l.add("r=" + com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(ChampionRegistry.get(ID), 3).getString());
			KitOdunc.bitir(f, KitOdunc.Neden.SIFIRLAMA);
			p.setHealth(p.getMaxHealth());
			return l;
		});
		String qAdi = ozet.get(ozet.size() - 2).substring(2), rAdi = ozet.get(ozet.size() - 1).substring(2);
		kontrol("Ölüm özeti: ele geçirmede kaynak Viego", ozet, ozet.contains("kaynak=" + ID) && !ozet.contains("kaynak=tilki_buyucu"));
		kontrol("Ölüm özeti: Q satırı ele geçirilen şampiyonun yeteneği (" + qAdi + ")", ozet, ozet.contains("satir=" + qAdi));
		kontrol("Ölüm özeti: R satırı Viego'nun kendi yeteneği (" + rAdi + ")", ozet, ozet.contains("satir=" + rAdi));
		s.runOnServer(sv -> {
			FakePlayer f = FakePlayer.get(sv.overworld(), new GameProfile(sahteId, "ViegoSahte"));
			AbilityManager.sampiyonSec(f, null);
			kadroya(f, null);
			AbilityManager.durumuAt(sahteId);
		});
		s.runOnServer(Mac::iptal);
		c.waitTicks(5);
		Minyonlar.dalgalarKapali = false;
		Dukkan.pasifAltinKapali = false;
		s.runCommand("execute as @p run vadi ayril");
		s.runCommand("gamemode creative @p");
		c.runOnClient(mc -> mc.gui.setScreen(null));
	}
}
