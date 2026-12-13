package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Baglam;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacModu;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.stat.AramDengesi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Runler;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.Locale;
import java.util.function.ToDoubleFunction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Ar-Ge 26 aşama 4c: ARAM dengesi ({@link AramDengesi}): {@code lol/aram.json → aura} ve {@code lol/aram/denge.json}.
 * <ol>
 * <li>Saf kurallar: uzak hasar (%85 → %70, 1000-2000 birim), zamana bağlı yapı eki (18-30. dk, %0 → %25), şampiyon çarpanları
 * istatistiğe yalnız ARAM'da işler (sebat, yakın BD +15, sihirdar büyüsü hızı +70, yetenek hızlandırma, toplam saldırı hızı,
 * enerji, mana yenilenmesi %0,1/sn); klasikte bütün değerler klasikle aynı.</li>
 * <li>ARAM maçında (Kör Keşiş: verilen 1,05, alınan 0,95, iyileştirme 1,1, kalkan 1,2): verilen/alınan hasar, başkasına
 * iyileştirme −%50, kalkan, minyona can çalma −%40, yapıya ve kuşatma minyonuna ek, yakındaki minyon ölünce 6 altın.</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class AramDengeTest extends AramTabani {
	private static final double PAY = 1e-6;

	public AramDengeTest() {
		sampiyon = "kor_kesis";
	}

	@Override
	protected void kurallar() {
		MacModu.ayarla(MacModu.ARAM);
		try {
			JsonObject denge = LolVeri.aram().getAsJsonObject("denge");
			int adet = denge == null ? 0 : denge.getAsJsonObject("sampiyonlar").size();
			kontrol("denge.json jar'da (aram.denge)", adet, adet >= 60);
			JsonObject u = LolVeri.aram().getAsJsonObject("aura").getAsJsonObject("uzakHasar");
			String uzak = String.format(Locale.ROOT, "%.3f %.3f %.3f %.3f %.3f", AramDengesi.uzakOrani(u, 900), AramDengesi.uzakOrani(u, 1050),
					AramDengesi.uzakOrani(u, 1500), AramDengesi.uzakOrani(u, 2000), AramDengesi.uzakOrani(u, 3000));
			kontrol("uzak hasar: ≤1000 = 1, sonra %85 → %70", uzak, uzak.equals("1.000 0.850 0.775 0.700 0.700"));
			String yapi = String.format(Locale.ROOT, "%.4f %.4f %.4f %.4f %.4f", AramDengesi.yapiEki(10), AramDengesi.yapiEki(18.5),
					AramDengesi.yapiEki(24), AramDengesi.yapiEki(30), AramDengesi.yapiEki(45));
			kontrol("yapı eki: 18. dk %0 → 30. dk %25", yapi, yapi.equals("0.0000 0.0000 0.1250 0.2500 0.2500"));

			double[] aram = istatistikler();
			MacModu.ayarla(MacModu.KLASIK);
			double[] klasik = istatistikler();
			kontrol("klasikte ARAM eki yok (sebat, BD, büyü hızı, yetenek hızı)", klasik[0] + " " + klasik[2] + " " + klasik[3],
					klasik[0] == 0 && klasik[2] == 0 && klasik[3] == 0);
			kontrol("klasikte çarpan 1", AramDengesi.carpan(LolVeri.get("kor_kesis"), "verilenHasar", 1),
					AramDengesi.carpan(LolVeri.get("kor_kesis"), "verilenHasar", 1) == 1);
			kontrol("ARAM: Boşluk Avcısı sebat %20", aram[0], Math.abs(aram[0] - 0.2) < PAY);
			kontrol("ARAM: yakın dövüşçüye +15 BD, menzilliye yok", (aram[1] - klasik[1]) + " / " + (aram[5] - klasik[5]),
					Math.abs(aram[1] - klasik[1] - 15) < PAY && Math.abs(aram[5] - klasik[5]) < PAY);
			kontrol("ARAM: sihirdar büyüsü hızı +70", aram[2], Math.abs(aram[2] - 70) < PAY);
			kontrol("ARAM: Çifte Tabanca yetenek hızlandırma +10", aram[3], Math.abs(aram[3] - 10) < PAY);
			kontrol("ARAM: Boşluk Gezgini toplam saldırı hızı ×1,025", aram[4] / klasik[4], Math.abs(aram[4] / klasik[4] - 1.025) < 1e-4);
			kontrol("ARAM: mana yenilenmesi + azami mananın %0,1'i/sn (5 sn'de %0,5)", aram[6] - klasik[6],
					Math.abs(aram[6] - klasik[6] - aram[7] * 0.005) < 1e-6);
			kontrol("ARAM: Kör Keşiş enerji yenilenmesi ×1,2", aram[8] / klasik[8], Math.abs(aram[8] / klasik[8] - 1.2) < 1e-6);
		} finally {
			MacModu.ayarla(MacModu.KLASIK);
		}
	}

	/** {sebat, BD (yakın), büyü hızı, yetenek hızı, saldırı hızı, BD (menzilli), mana yen., azami mana, enerji yen.} */
	private static double[] istatistikler() {
		Statlar avci = new Statlar(LolVeri.get("bosluk_avcisi"));
		Statlar gezgin = new Statlar(LolVeri.get("bosluk_gezgini"));
		Statlar tabanca = new Statlar(LolVeri.get("cifte_tabanca"));
		Statlar kesis = new Statlar(LolVeri.get("kor_kesis"));
		return new double[] {avci.sebat(), avci.buyuDirenci(), avci.sihirdarBuyuHizi(), tabanca.yetenekHizi(), gezgin.saldiriHizi(),
				gezgin.buyuDirenci(), gezgin.manaYenileme(), gezgin.maxMana(), kesis.manaYenileme()};
	}

	/** Aynı ölçümü klasik ve ARAM modunda yapar: ARAM / klasik oranı. */
	private double oran(ToDoubleFunction<MinecraftServer> olcum) {
		return s.computeOnServer(sv -> {
			try {
				MacModu.ayarla(MacModu.KLASIK);
				double k = olcum.applyAsDouble(sv);
				MacModu.ayarla(MacModu.ARAM);
				double a = olcum.applyAsDouble(sv);
				return a / k;
			} finally {
				MacModu.ayarla(MacModu.ARAM);
			}
		});
	}

	@Override
	protected void oyun() {
		int k = s.computeOnServer(sv -> Kukla.koy(seviye(sv), oyuncu(sv).position().add(0, 0, 3), 180, Takimlar.KIRMIZI, false).getId());
		int dost = s.computeOnServer(sv -> Kukla.koy(seviye(sv), oyuncu(sv).position().add(3, 0, 0), 180, Takimlar.MAVI, true).getId());
		double ver = oran(sv -> {
			LivingEntity e = (LivingEntity) seviye(sv).getEntity(k);
			e.setHealth(e.getMaxHealth());
			Hasar.ver(oyuncu(sv), e, 50, Hasar.Tur.GERCEK, false);
			return (double) (e.getMaxHealth() - e.getHealth());
		});
		kontrol("verilen hasar ×1,05 (Kör Keşiş)", ver, Math.abs(ver - 1.05) < 1e-3);

		double[] minyonId = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Minyon m = Minyonlar.dogur(sv, Takimlar.KIRMIZI, "orta", Minyon.Tur.KUSATMA, 600);
			m.snapTo(p.getX() + 4, p.getY(), p.getZ() + 1, 0, 0);
			m.setNoAi(true);
			return new double[] {m.getId()};
		});
		int mid = (int) minyonId[0];
		double alinan = oran(sv -> {
			ServerPlayer p = oyuncu(sv);
			p.setHealth(p.getMaxHealth());
			Hasar.birimden((Minyon) seviye(sv).getEntity(mid), p, 100, Hasar.Tur.GERCEK);
			return (double) (p.getMaxHealth() - p.getHealth());
		});
		kontrol("birimden alınan hasar ×0,95", alinan, Math.abs(alinan - 0.95) < 2e-3);

		double kendi = oran(sv -> {
			double[] r = new double[1];
			Baglam.icinde(oyuncu(sv), () -> r[0] = Runler.iyilestirmeCarpani(oyuncu(sv)));
			return r[0];
		});
		double baskasi = oran(sv -> {
			double[] r = new double[1];
			Baglam.icinde(oyuncu(sv), () -> r[0] = Runler.iyilestirmeCarpani((LivingEntity) seviye(sv).getEntity(dost)));
			return r[0];
		});
		double kalkan = oran(sv -> {
			double[] r = new double[1];
			Baglam.icinde(oyuncu(sv), () -> r[0] = Runler.iyilestirmeCarpani((LivingEntity) seviye(sv).getEntity(dost), true));
			return r[0];
		});
		kontrol("kendine iyileştirme ×1,1 (aura −%50 işlemez)", kendi, Math.abs(kendi - 1.1) < 1e-6);
		kontrol("başkasına iyileştirme ×1,1 × 0,5", baskasi, Math.abs(baskasi - 0.55) < 1e-6);
		kontrol("kalkan ×1,2 (aura kalkana işlemez)", kalkan, Math.abs(kalkan - 1.2) < 1e-6);
		double bagsiz = s.computeOnServer(sv -> AramDengesi.destekCarpani(null, oyuncu(sv), false));
		kontrol("verici yok (sağlık paketi): çarpan 1", bagsiz, bagsiz == 1);

		String carpanlar = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Minyon m = (Minyon) seviye(sv).getEntity(mid);
			VadiYapisi kule = Yapilar.hepsi().stream().filter(y -> Takimlar.KIRMIZI.equals(y.takim())).findFirst().orElse(null);
			Mac.oyunSuresiAyarla(10 * DK);
			double erken = kule == null ? -1 : AramDengesi.hasarCarpani(p, kule, Hasar.Tur.FIZIKSEL, true);
			Mac.oyunSuresiAyarla(24 * DK);
			double gec = kule == null ? -1 : AramDengesi.hasarCarpani(p, kule, Hasar.Tur.FIZIKSEL, true);
			Mac.oyunSuresiAyarla(100);
			return String.format(Locale.ROOT, "%.4f %.4f %.4f %.4f %.4f", AramDengesi.canCalmaCarpani(p, m),
					AramDengesi.hasarCarpani(p, m, Hasar.Tur.FIZIKSEL, true), AramDengesi.hasarCarpani(p, m, Hasar.Tur.FIZIKSEL, false), erken, gec);
		});
		kontrol("minyona can çalma 1,1 × 0,6; kuşatma minyonuna yakın vuruş ×1,2 (yetenek değil); kuleye 10. dk ×1,05, 24. dk ×1,05 × 1,125",
				carpanlar, carpanlar.equals("0.6600 1.2600 1.0500 1.0500 1.1813"));

		int[] altin = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Mac.Istatistik ist = Mac.istatistik(p);
			int once = ist.altin;
			Minyon yakin = Minyonlar.dogur(sv, Takimlar.KIRMIZI, "orta", Minyon.Tur.YAKIN, 600);
			yakin.snapTo(p.getX() + 6, p.getY(), p.getZ(), 0, 0);
			yakin.kill((ServerLevel) yakin.level());
			int yakindan = ist.altin - once;
			Minyon uzak = Minyonlar.dogur(sv, Takimlar.KIRMIZI, "orta", Minyon.Tur.YAKIN, 600);
			uzak.snapTo(p.getX() + 40, p.getY(), p.getZ(), 0, 0);
			uzak.kill((ServerLevel) uzak.level());
			return new int[] {yakindan, ist.altin - once - yakindan};
		});
		kontrol("1250 birimde ölen rakip minyon 6 altın, uzaktaki vermez", altin[0] + " / " + altin[1], altin[0] == 6 && altin[1] == 0);
		s.runOnServer(Kukla::temizle);
	}

	private static ServerLevel seviye(MinecraftServer sv) {
		return com.kuzencraft.sampiyonlar.mac.VadiNoktalari.seviye(sv);
	}
}
