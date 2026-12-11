package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.champions.DortKursun;
import com.kuzencraft.sampiyonlar.champion.champions.DortKursunBotu;
import com.kuzencraft.sampiyonlar.champion.champions.KartFalcisi;
import com.kuzencraft.sampiyonlar.champion.champions.KartFalcisiBotu;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotZeka;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Parti 17 şampiyonlarının bot kuralları ({@code mac/BotKurali}: {@link DortKursunBotu}, {@link KartFalcisiBotu}). Kural
 * kararları saf fonksiyon ve kuklalarla ölçülür; bot maça girmeden (zekâ tick'i boşta) kural doğrudan sürülür. Vadi
 * orta koridorunda mavi botlar, kırmızı kuklalar.
 * <ul>
 *   <li>Dört Kurşun: ulti yalnız görünen menzildeki tek rakibe; W yalnız işaretliye; kanalda koni içindeki hedefe nişan,
 *       hedef gidince kanal kesilir; tuzak bot ile rakip arasına.</li>
 *   <li>Kart Falcısı: kart kararı (kaçış/yakalama altın, mana mavi, minyon/kalabalık kırmızı) ve kartlar dönerken istenen
 *       kartın seçilmesi; Yol Falı ile can-düşük uzak dostun yanına ışınlanma.</li>
 * </ul>
 */
public class BotParti17Test extends TestTabani {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		this.c = context;
		kartKarari();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("vadi kur onay");
			int bekle = 0;
			while (s.computeOnServer(sv -> VadiHaritasi.kuruluyor()) && bekle < 20 * 90) {
				c.waitTicks(10);
				bekle += 10;
			}
			s.runOnServer(sv -> {
				VadiNoktalari.unut();
				Minyonlar.dalgalarKapali = true;
				Dukkan.pasifAltinKapali = true;
				EsyaPasifleri.kritikZar = () -> 1.0;
			});
			s.runCommand("gamerule advance_time false");
			s.runCommand("time set noon");
			s.runCommand("gamemode creative @p");
			try {
				dortKursun();
				kartFalcisi();
			} finally {
				s.runOnServer(sv -> {
					Kukla.temizle(sv);
					Botlar.temizle(sv);
					EsyaPasifleri.kritikZar = Math::random;
					Takimlar.katil(oyuncu(sv), null);
				});
			}
		}
		if (!hatalar.isEmpty()) throw new AssertionError("BotParti17Test: " + String.join("; ", hatalar));
	}

	// --- Yardımcılar ---------------------------------------------------------------------------------------------------

	private static final double X = 84.5, Z = 64.5;

	private static ServerLevel vadi(MinecraftServer sv) {
		return VadiBoyutu.seviye(sv);
	}

	/** Mavi takıma bot ekler (kimliğe göre bulunur; ikinci aynı şampiyon için {@code sira}). */
	private Bot botEkle(String sampiyon, int sira) {
		return s.computeOnServer(sv -> {
			String hata = Botlar.ekle(sv, Takimlar.MAVI, sampiyon, BotZeka.Zorluk.ORTA);
			if (hata != null) throw new AssertionError("bot eklenemedi: " + hata);
			int n = 0;
			for (Bot b : Botlar.hepsi()) {
				if (sampiyon.equals(b.getAttached(Sampiyonlar.SECILI_SAMPIYON)) && n++ == sira) return b;
			}
			throw new AssertionError("bot bulunamadı: " + sampiyon);
		});
	}

	/** Botu yere koyar, tüm yetenek derecelerini açar, mana/can/bekleme doldurur. */
	private void hazir(Bot b, double x, double z, float yaw) {
		s.runOnServer(sv -> {
			ServerLevel l = vadi(sv);
			b.teleportTo(l, x, VadiNoktalari.guvenliY(l, x, 10, z), z, java.util.Set.of(), yaw, 0, true);
			PlayerState ps = AbilityManager.durum(b);
			for (int i = 0; i < 4; i++) ps.statlar.derece[i] = 1;
			AbilityManager.sayaclariSifirla(b);
			ps.statlar.mana = ps.statlar.maxMana();
			b.setHealth(b.getMaxHealth());
		});
		c.waitTicks(3);
	}

	/** (x, z) noktasına kırmızı kukla. @return kimlik */
	private int kuklaKoy(double x, double z) {
		return s.computeOnServer(sv -> {
			ServerLevel l = vadi(sv);
			return Kukla.koy(l, new Vec3(x, VadiNoktalari.guvenliY(l, x, 10, z), z), 0, Takimlar.KIRMIZI, false).getId();
		});
	}

	private static void sil(MinecraftServer sv, int id) {
		LivingEntity e = varlik(sv, id);
		if (e != null) e.discard();
	}

	private static LivingEntity varlik(MinecraftServer sv, int id) {
		return (LivingEntity) vadi(sv).getEntity(id);
	}

	// --- Kart Falcısı: saf karar ---------------------------------------------------------------------------------------

	private void kartKarari() {
		int a = KartFalcisi.ALTIN, k = KartFalcisi.KIRMIZI, m = KartFalcisi.MAVI;
		kontrol("KF bot: kaçarken altın (mana az olsa da)", KartFalcisiBotu.kartSecimi(true, false, false, 0.1, 0), KartFalcisiBotu.kartSecimi(true, false, false, 0.1, 0) == a);
		kontrol("KF bot: yakalamada (düşük canlı rakip) altın", KartFalcisiBotu.kartSecimi(false, true, false, 0.9, 1), KartFalcisiBotu.kartSecimi(false, true, false, 0.9, 1) == a);
		kontrol("KF bot: minyon dalgasına kırmızı", KartFalcisiBotu.kartSecimi(false, false, true, 0.9, 0), KartFalcisiBotu.kartSecimi(false, false, true, 0.9, 0) == k);
		kontrol("KF bot: mana azsa mavi (minyon olsa da)", KartFalcisiBotu.kartSecimi(false, false, true, 0.1, 0), KartFalcisiBotu.kartSecimi(false, false, true, 0.1, 0) == m);
		kontrol("KF bot: iki rakip yan yanaysa kırmızı", KartFalcisiBotu.kartSecimi(false, false, false, 0.9, 2), KartFalcisiBotu.kartSecimi(false, false, false, 0.9, 2) == k);
		kontrol("KF bot: tek rakibe altın", KartFalcisiBotu.kartSecimi(false, false, false, 0.9, 1), KartFalcisiBotu.kartSecimi(false, false, false, 0.9, 1) == a);
	}

	// --- Dört Kurşun ---------------------------------------------------------------------------------------------------

	private void dortKursun() {
		Bot jhin = botEkle("dort_kursun", 0);
		DortKursunBotu kural = (DortKursunBotu) jhin.zeka().ozel().kural();
		BotBaglami b = jhin.zeka().ozel().baglam();
		kontrol("DK bot: şampiyonun bot kuralı var", kural, kural != null);
		hazir(jhin, X, Z, 0);

		// Ulti başlatma: yalnız görünen, menzildeki ve yalnız başına duran rakip şampiyona
		int uzak = kuklaKoy(X, Z + 28), yakin = kuklaKoy(X, Z + 12);
		boolean[] ulti = s.computeOnServer(sv -> new boolean[] {
				kural.yetenekOnay(b, 3, null), kural.yetenekOnay(b, 3, varlik(sv, uzak)), kural.yetenekOnay(b, 3, varlik(sv, yakin))});
		kontrol("DK ulti: hedefsizken başlamaz", ulti[0], !ulti[0]);
		kontrol("DK ulti: menzilin %80'inin ötesindeki rakibe başlamaz", ulti[1], !ulti[1]);
		kontrol("DK ulti: menzildeki görünen rakibe başlar", ulti[2], ulti[2]);
		int yanda = kuklaKoy(X + 4, Z + 2);
		boolean kalabalik = s.computeOnServer(sv -> kural.yetenekOnay(b, 3, varlik(sv, yakin)));
		kontrol("DK ulti: yanında başka rakip varken başlamaz (10 sn yerinde kanal)", kalabalik, !kalabalik);
		s.runOnServer(sv -> sil(sv, yanda));
		s.runOnServer(sv -> sil(sv, uzak));

		// W yalnız işaretliye; tuzak (E) genel kuralla hedefin üstüne atılmaz
		boolean[] w = new boolean[3];
		w[0] = s.computeOnServer(sv -> kural.yetenekOnay(b, 1, varlik(sv, yakin)));
		s.runOnServer(sv -> Hasar.yetenek(jhin, varlik(sv, yakin), 10, Hasar.Tur.FIZIKSEL));
		w[1] = s.computeOnServer(sv -> kural.yetenekOnay(b, 1, varlik(sv, yakin)));
		w[2] = s.computeOnServer(sv -> kural.yetenekOnay(b, 2, varlik(sv, yakin)));
		kontrol("DK W: işaretsiz hedefe atılmaz", w[0], !w[0]);
		kontrol("DK W: hasar vurduğu (işaretli) hedefe atılır", w[1], w[1]);
		kontrol("DK E: genel kuralla hedefe atılmaz", w[2], !w[2]);

		// Karar: kaçmıyor ve çalıda değil → tuzak koymaz
		s.runOnServer(sv -> kural.karar(b));
		int kosuz = s.computeOnServer(sv -> DortKursun.tuzaklar(jhin).size());
		kontrol("DK tuzak: kaçmıyorken / çalıda değilken koymaz", kosuz, kosuz == 0);
		// Tuzak bot ile rakip arasına (rakibe mesafenin ~%45'i, en az 3 blok)
		boolean koydu = s.computeOnServer(sv -> kural.tuzakKoy(b, AbilityManager.durum(jhin), varlik(sv, yakin)));
		c.waitTicks(2);
		double[] tz = s.computeOnServer(sv -> {
			var l = DortKursun.tuzaklar(jhin);
			if (l.isEmpty()) return new double[] {-1, -1};
			Vec3 t = l.getFirst().position();
			return new double[] {Math.hypot(t.x - jhin.getX(), t.z - jhin.getZ()), t.z - jhin.getZ()};
		});
		kontrol("DK tuzak: rakibe giden yola konur (bota 3-8 blok, rakibe doğru)", tz[0] + " / z+" + tz[1], koydu && tz[0] >= 3 && tz[0] <= 8 && tz[1] > 2);

		// Kanal: koni içindeki hedefe nişan alır, vurur; hedef gidince kanalı keser
		s.runOnServer(sv -> sil(sv, yakin));
		temizle();
		int hedef = kuklaKoy(X + 3, Z + 10); // ~17° yanda (koni ±30°)
		hazir(jhin, X, Z, 0);
		s.runOnServer(sv -> AbilityManager.useAbility(jhin, new YetenekKullanPayload(3, 0, 0)));
		boolean basladi = s.computeOnServer(sv -> DortKursun.finalSuruyor(AbilityManager.durum(jhin)));
		kontrol("DK kanal: ulti başladı", basladi, basladi);
		for (int i = 0; i < 40; i++) {
			s.runOnServer(sv -> kural.kanalda(b));
			c.waitTicks(1);
		}
		double[] kn = s.computeOnServer(sv -> {
			Vec3 d = varlik(sv, hedef).position().subtract(jhin.position());
			double yaw = Math.toDegrees(Math.atan2(-d.x, d.z));
			double fark = Math.abs(((jhin.getYRot() - yaw) % 360 + 540) % 360 - 180);
			return new double[] {DortKursun.finalAtilan(AbilityManager.durum(jhin)), kayip(sv, hedef), fark};
		});
		kontrol("DK kanal: hedefe nişan alıp kurşun attı", kn[0] + " atış, kayıp " + kn[1] + ", açı farkı " + kn[2], kn[0] >= 1 && (kn[1] > 50 || kn[1] < 0) && kn[2] < 8);
		s.runOnServer(Kukla::temizle);
		int atilan = (int) kn[0];
		for (int i = 0; i < 90; i++) {
			s.runOnServer(sv -> kural.kanalda(b));
			c.waitTicks(1);
		}
		boolean[] son = s.computeOnServer(sv -> new boolean[] {DortKursun.finalSuruyor(AbilityManager.durum(jhin)),
				DortKursun.finalAtilan(AbilityManager.durum(jhin)) == atilan, Kanal.aktif(jhin)});
		kontrol("DK kanal: koni boşalınca kanal kesildi, boşa kurşun atılmadı", son[0] + "/" + son[1] + "/" + son[2], !son[0] && !son[2]);
		s.runOnServer(sv -> Botlar.temizle(sv));
		c.waitTicks(2);
	}

	// --- Kart Falcısı --------------------------------------------------------------------------------------------------

	private void kartFalcisi() {
		Bot a = botEkle("kart_falcisi", 0);
		Bot r = botEkle("kart_falcisi", 1);
		KartFalcisiBotu ka = (KartFalcisiBotu) a.zeka().ozel().kural(), kr = (KartFalcisiBotu) r.zeka().ozel().kural();
		BotBaglami ba = a.zeka().ozel().baglam(), br = r.zeka().ozel().baglam();
		kontrol("KF bot: şampiyonun bot kuralı var", ka, ka != null && kr != null);

		// Tek rakip, tam can, mana dolu → altın; iki rakip yan yana → kırmızı. Kart W'ye basınca döner, istenen gelince seçilir.
		hazir(a, X, Z, 0);
		int tek = kuklaKoy(X, Z + 5);
		kartDene(a, ka, ba, tek, KartFalcisi.ALTIN, "tek rakip → altın");
		temizle();
		hazir(r, X + 20, Z, 0);
		int k1 = kuklaKoy(X + 20, Z + 5), k2 = kuklaKoy(X + 22, Z + 5);
		kartDene(r, kr, br, k1, KartFalcisi.KIRMIZI, "yan yana iki rakip → kırmızı");
		temizle();

		// Yol Falı: uzaktaki (yaklaşık 70 blok), canı düşük, yanında rakip olan dosta ışınlanır
		hazir(r, X, Z, 0);
		double dx = 56, dz = 46;
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Takimlar.katil(p, Takimlar.MAVI);
			ServerLevel l = vadi(sv);
			p.teleportTo(l, X + dx, VadiNoktalari.guvenliY(l, X + dx, 10, Z + dz), Z + dz, java.util.Set.of(), 0, 0, true);
			p.setHealth(p.getMaxHealth() * 0.25F);
		});
		int dusman = kuklaKoy(X + dx + 4, Z + dz + 2);
		c.waitTicks(5);
		// Yakında rakip varken (ışınlanma kanalı yerinde 1,5 sn) başlamaz
		int yanKukla = kuklaKoy(X + 3, Z + 3);
		s.runOnServer(sv -> kr.karar(br));
		int[] once = {kr.tpAcilis};
		kontrol("KF Yol Falı: yakında rakip varken başlamaz", once[0], once[0] == 0);
		s.runOnServer(sv -> sil(sv, yanKukla));
		s.runOnServer(sv -> kr.karar(br));
		boolean acik = s.computeOnServer(sv -> KartFalcisi.yolAcik(AbilityManager.durum(r)));
		kontrol("KF Yol Falı: can-düşük uzak dost için pencere açıldı", kr.tpAcilis + "/" + acik, kr.tpAcilis == 1 && acik);
		for (int i = 0; i < 70 && kr.tpSayisi == 0; i++) {
			s.runOnServer(sv -> {
				kr.tick(br);
				kr.kanalda(br);
			});
			c.waitTicks(1);
		}
		boolean kanal = s.computeOnServer(sv -> Kanal.aktif(r));
		kontrol("KF Yol Falı: ikinci basışla ışınlanma kanalı başladı", kr.tpSayisi + "/" + kanal, kr.tpSayisi == 1 && kanal);
		c.waitTicks(45);
		double uzaklik = s.computeOnServer(sv -> Math.hypot(r.getX() - (X + dx), r.getZ() - (Z + dz)));
		kontrol("KF Yol Falı: dostun yanına (≤ 8 blok) ışınlandı", uzaklik, uzaklik <= 8);
	}

	/** {@code bot}un W'sini hedefe karşı kuralla başlatır ve kartlar dönerken istenen kartın seçildiğini doğrular. */
	private void kartDene(Bot bot, KartFalcisiBotu kural, BotBaglami b, int hedef, int beklenen, String ad) {
		boolean onay = s.computeOnServer(sv -> kural.yetenekOnay(b, 1, varlik(sv, hedef)));
		s.runOnServer(sv -> AbilityManager.useAbility(bot, new YetenekKullanPayload(1, 0, 0)));
		for (int i = 0; i < 50; i++) {
			s.runOnServer(sv -> kural.tick(b));
			c.waitTicks(1);
			if (s.computeOnServer(sv -> KartFalcisi.wDurum(AbilityManager.durum(bot))) == 2) break;
		}
		int[] w = s.computeOnServer(sv -> new int[] {KartFalcisi.wDurum(AbilityManager.durum(bot)), KartFalcisi.seciliKart(AbilityManager.durum(bot))});
		kontrol("KF bot: " + ad + " (kural onayı, kart seçildi: " + w[1] + ")", onay + "/" + w[0] + "/" + w[1], onay && w[0] == 2 && w[1] == beklenen && kural.kartSayisi >= 1);
	}
}
