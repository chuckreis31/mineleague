package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Baglam;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.TozTamponu;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Roller;
import com.kuzencraft.sampiyonlar.mac.UsKorumasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDestek;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Ar-Ge 23 düzeltme turu: B1'in dört destek son yükseltme pasifi (Semavi Direniş, Hayalperest, Gündönümü Kızağı, Zaz'Zak'ın
 * Taşkını) ve B2'nin dört 3. kademe çizme pasifi (Kızıl Ionia Çizmeleri, Tezyürüyüş Çizmeleri, Ebedi Yol, Zincirli Eziciler)
 * tekil senaryolarda; bütün beklenen değerler json'dan. Hayalperest baloncuk tozu {@code Takimlar.tozGoreli}'den gider (bulgu c).
 * Gündönümü Kızağı gerçek yoldan (yetenek bağlamında {@code KitleKontrol.yavaslat}) tetiklenir.
 */
@Katman(Katman.HIZLI)
public class DestekCizmePasifTest extends TestTabani {
	private static final UUID RAKIP = UUID.nameUUIDFromBytes("PasifRakip".getBytes());
	private static final UUID DOST = UUID.nameUUIDFromBytes("PasifDost".getBytes());

	/** Takımı okunabilen sahte oyuncu (düz FakePlayer'ın takımı hep null: dost/düşman kuralı işlemez). */
	private static final class Sahte extends FakePlayer {
		Sahte(ServerLevel level, GameProfile profil) {
			super(level, profil);
		}

		@Override
		public net.minecraft.world.scores.PlayerTeam getTeam() {
			return level().getScoreboard().getPlayersTeam(getScoreboardName());
		}
	}

	private static Sahte rakip, dost;

	private static JsonObject pasif(String esya, int sira) {
		return LolVeri.esya(esya).getAsJsonArray("pasifler").get(sira).getAsJsonObject();
	}

	/** Süreli bonusun miktarı (yoksa NaN). */
	private static double gecici(MinecraftServer sv, String anahtar) {
		ServerPlayer p = oyuncu(sv);
		for (Statlar.GeciciGorunum g : st(sv).geciciler(p.level().getGameTime())) if (g.anahtar().equals(anahtar)) return g.miktar();
		return Double.NaN;
	}

	private void donustur(String eski, String yeni) {
		boolean oldu = s.computeOnServer(sv -> Dukkan.donustur(oyuncu(sv), eski, yeni));
		c.waitTicks(3);
		kontrol(eski + " -> " + yeni, oldu ? 1 : 0, oldu);
	}

	private void kuklaDoldur(int id) {
		s.runOnServer(sv -> {
			LivingEntity k = kuklaVarlik(sv, id);
			if (k != null) k.setHealth(k.getMaxHealth());
		});
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			UsKorumasi.kapali = true; // hız ölçümleri karışmasın
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(80.5, -60, 80.5, 180);
				VadiNoktalari.kaydet(sv, n);
				Roller.sec(oyuncu(sv), "destek");
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif")); // menzilli: "uzak" değerleri
			c.waitTicks(70);

			// Eşyalar üste alınır (2. kademe çizme + Dünya Atlası), sonra dönüşümle değiştirilir
			s.runOnServer(sv -> Dukkan.altinVer(oyuncu(sv), 5000));
			String h1 = s.computeOnServer(sv -> Dukkan.satinAl(oyuncu(sv), "dunya_atlasi"));
			String h2 = s.computeOnServer(sv -> Dukkan.satinAl(oyuncu(sv), "berrak_cizmeler"));
			kontrol("dunya atlasi + berrak cizmeler alindi: " + h1 + " / " + h2, 1, h1 == null && h2 == null);
			s.runCommand("tp @p 30.5 -60 0.5 0 0");
			c.waitTicks(3);
			int rakipKukla = kukla(0, 3);
			int dostKuklaId = dostKukla(2, 0);
			s.runOnServer(sv -> {
				rakip = new Sahte(sv.overworld(), new GameProfile(RAKIP, "PasifRakip"));
				kadroya(rakip, Takimlar.KIRMIZI);
				AbilityManager.sampiyonSec(rakip, ChampionRegistry.get("tas_dev"));
				dost = new Sahte(sv.overworld(), new GameProfile(DOST, "PasifDost"));
				kadroya(dost, Takimlar.MAVI);
				AbilityManager.sampiyonSec(dost, ChampionRegistry.get("tas_dev"));
				ServerPlayer p = oyuncu(sv);
				rakip.snapTo(p.getX(), p.getY(), p.getZ() + 4, 180, 0);
				dost.snapTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
			});
			c.waitTicks(2);
			boolean uzak = s.computeOnServer(sv -> !st(sv).yakin());
			kontrol("deneme sampiyonu menzilli", uzak ? 1 : 0, uzak);

			// ============ 3. kademe çizmeler ============

			// --- Kızıl Ionia Çizmeleri (Noxus Aceleciliği): şampiyona yetenek hasarı / sihirdar büyüsü → süreli hareket hızı ---
			donustur("berrak_cizmeler", "kizil_berrak_cizmeler");
			JsonObject acele = pasif("kizil_berrak_cizmeler", 0);
			s.runOnServer(sv -> Hasar.procHasar(oyuncu(sv), kuklaVarlik(sv, rakipKukla), 20.0, Hasar.Tur.BUYU));
			double aceleProc = s.computeOnServer(sv -> gecici(sv, "noxus_acelecilik"));
			kontrol("kizil ionia: ek (proc) hasar hiz vermez", Double.isNaN(aceleProc) ? 0 : aceleProc, Double.isNaN(aceleProc));
			s.runOnServer(sv -> Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, rakipKukla), 20.0, Hasar.Tur.BUYU));
			double aceleYetenek = s.computeOnServer(sv -> gecici(sv, "noxus_acelecilik"));
			kontrol("kizil ionia: sampiyona yetenek hasari -> +%" + Math.round(acele.get("uzak").getAsDouble() * 100) + " hiz", aceleYetenek,
					Math.abs(aceleYetenek - acele.get("uzak").getAsDouble()) < 1e-9);
			c.waitTicks(2);
			s.runOnServer(sv -> {
				st(sv).geciciKaldir("noxus_acelecilik");
				EsyaPasifleriDestek.sihirdarBuyusuKullanildi(oyuncu(sv));
			});
			double aceleBuyu = s.computeOnServer(sv -> gecici(sv, "noxus_acelecilik"));
			kontrol("kizil ionia: sihirdar buyusu de hiz verir", aceleBuyu, Math.abs(aceleBuyu - acele.get("uzak").getAsDouble()) < 1e-9);
			int aceleSure = (int) Math.round(acele.get("sure").getAsDouble() * 20);
			c.waitTicks(aceleSure + 3);
			double aceleBitti = s.computeOnServer(sv -> gecici(sv, "noxus_acelecilik"));
			kontrol("kizil ionia: hiz " + acele.get("sure").getAsDouble() + " sn sonra biter", Double.isNaN(aceleBitti) ? 0 : aceleBitti, Double.isNaN(aceleBitti));
			kuklaDoldur(rakipKukla);

			// --- Tezyürüyüş Çizmeleri (Noxus Şevki): toplam hareket hızının %5'i uyarlanır güç (SG'ye 0,6 çarpanıyla) ---
			donustur("kizil_berrak_cizmeler", "tez_cizmeler");
			c.waitTicks(25);
			double sevkOran = pasif("tez_cizmeler", 0).get("oran").getAsDouble();
			double uyarlanirSg = LolVeri.runler().get("uyarlanirSg").getAsDouble();
			double[] sevk = s.computeOnServer(sv -> new double[] {st(sv).kalici("ad", "noxusSevki"), st(sv).kalici("ap", "noxusSevki"), st(sv).hareketHizi()});
			// Uyarlanır: bonus SG ≥ YG olan (büyücü olmayan) şampiyonda SG'ye (× uyarlanirSg), değilse YG'ye
			boolean sevkSg = Math.abs(sevk[0] - sevkOran * sevk[2] * uyarlanirSg) < 0.05 && sevk[1] == 0;
			boolean sevkYg = Math.abs(sevk[1] - sevkOran * sevk[2]) < 0.05 && sevk[0] == 0;
			kontrol("tezyuruyus: hareket hizinin %" + Math.round(sevkOran * 100) + "'i uyarlanir guc (SG " + sevk[0] + ", YG " + sevk[1] + ", hiz " + sevk[2] + ")",
					sevk[0] + sevk[1], (sevkSg || sevkYg) && sevk[0] + sevk[1] > 5);

			// --- Ebedi Yol (Şimdi ve Sonsuza Dek): can > %50 iken +%4 hasar; ≤ %50 iken +%12 iyileşme gücü ve can yenilenmesi ---
			donustur("tez_cizmeler", "ebedi_yol");
			JsonObject ebedi = pasif("ebedi_yol", 1);
			double sevkKalkti = s.computeOnServer(sv -> st(sv).kalici("ad", "noxusSevki") + st(sv).kalici("ap", "noxusSevki"));
			kontrol("tezyuruyus cikinca Noxus Sevki gucu silinir", sevkKalkti, sevkKalkti == 0);
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
			c.waitTicks(25);
			float ebediYuksek = s.computeOnServer(sv -> Hasar.ver(oyuncu(sv), kuklaVarlik(sv, rakipKukla), 100.0, Hasar.Tur.BUYU, false));
			double gucYuksek = s.computeOnServer(sv -> st(sv).kalici("iyilesmeGucu", "ebediYol"));
			kuklaDoldur(rakipKukla);
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() * (float) (ebedi.get("esik").getAsDouble() * 0.8)));
			c.waitTicks(25);
			float ebediDusuk = s.computeOnServer(sv -> Hasar.ver(oyuncu(sv), kuklaVarlik(sv, rakipKukla), 100.0, Hasar.Tur.BUYU, false));
			double[] gucDusuk = s.computeOnServer(sv -> new double[] {st(sv).kalici("iyilesmeGucu", "ebediYol"), st(sv).kalici("canYenilemeDuz", "ebediYol")});
			kontrol("ebedi yol: can > %50 iken +%" + Math.round(ebedi.get("hasarArtisi").getAsDouble() * 100) + " hasar (" + ebediYuksek + " / " + ebediDusuk + ")",
					ebediYuksek / ebediDusuk, Math.abs(ebediYuksek / ebediDusuk - (1 + ebedi.get("hasarArtisi").getAsDouble())) < 0.002 && gucYuksek == 0);
			kontrol("ebedi yol: can <= %50 iken +%" + Math.round(ebedi.get("destekArtisi").getAsDouble() * 100) + " iyilesme gucu ve can yenilenmesi", gucDusuk[0],
					Math.abs(gucDusuk[0] - ebedi.get("destekArtisi").getAsDouble()) < 1e-9 && gucDusuk[1] > 0);
			kuklaDoldur(rakipKukla);
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));

			// --- Zincirli Eziciler (Noxus Kararlılığı): şampiyondan BÜYÜ hasarı → kalkan; fiziksel hasar tetiklemez ---
			donustur("ebedi_yol", "zincirli_eziciler");
			JsonObject karar = pasif("zincirli_eziciler", 0);
			float fizikselKalkan = s.computeOnServer(sv -> {
				Hasar.ver(rakip, oyuncu(sv), 5.0, Hasar.Tur.FIZIKSEL, true);
				return Destek.kalkanKalan(oyuncu(sv), "noxus_kalkani");
			});
			kontrol("zincirli eziciler: fiziksel hasar kalkan acmaz", fizikselKalkan, fizikselKalkan == 0);
			double[] buyuKalkan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				double beklenen = LolVeri.seviyeArasi(karar.get("kalkanSv1").getAsDouble(), karar.get("kalkanSv18").getAsDouble(), st(sv).seviye)
						+ karar.get("bonusCanOrani").getAsDouble() * st(sv).bonusCan();
				float kayip = Hasar.ver(rakip, p, 5.0, Hasar.Tur.BUYU, false);
				return new double[] {Destek.kalkanKalan(p, "noxus_kalkani"), beklenen, kayip};
			});
			kontrol("zincirli eziciler: buyu hasari kalkan acar (" + buyuKalkan[0] + " ~ " + buyuKalkan[1] + " - vurus " + buyuKalkan[2] + ")", buyuKalkan[0],
					buyuKalkan[0] > buyuKalkan[1] - 6 && buyuKalkan[0] <= buyuKalkan[1] + 0.01);
			c.waitTicks((int) Math.round(karar.get("sure").getAsDouble() * 20) + 3);
			float kalkanBitti = s.computeOnServer(sv -> Destek.kalkanKalan(oyuncu(sv), "noxus_kalkani"));
			kontrol("zincirli eziciler: kalkan " + karar.get("sure").getAsDouble() + " sn sonra biter", kalkanBitti, kalkanBitti == 0);

			// ============ Destek son yükseltmeleri ============

			// --- Semavi Direniş (Dağın Kutsaması): şampiyondan ilk hasar ve 2 sn boyunca azalır; kırılınca çevredeki rakipler yavaşlar ---
			donustur("dunya_atlasi", "semavi_direnis");
			JsonObject kut = pasif("semavi_direnis", 0);
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));
			float kutIlk = s.computeOnServer(sv -> Hasar.ver(rakip, oyuncu(sv), 80.0, Hasar.Tur.GERCEK, false));
			c.waitTicks(5);
			float kutIkinci = s.computeOnServer(sv -> Hasar.ver(rakip, oyuncu(sv), 80.0, Hasar.Tur.GERCEK, false));
			boolean yavasOnce = s.computeOnServer(sv -> KitleKontrol.kalanlar(kuklaVarlik(sv, rakipKukla)).containsKey("yavas"));
			c.waitTicks((int) Math.round(kut.get("kalanSure").getAsDouble() * 20) + 2);
			boolean yavasSonra = s.computeOnServer(sv -> KitleKontrol.kalanlar(kuklaVarlik(sv, rakipKukla)).getOrDefault("yavas", 0) > 0);
			float kutBeklemede = s.computeOnServer(sv -> Hasar.ver(rakip, oyuncu(sv), 80.0, Hasar.Tur.GERCEK, false));
			double azaltma = kut.get("azaltmaUzak").getAsDouble();
			kontrol("semavi direnis: ilk hasar ve " + kut.get("kalanSure").getAsDouble() + " sn icindeki hasar %" + Math.round(azaltma * 100) + " azalir ("
					+ kutIlk + ", " + kutIkinci + " / " + kutBeklemede + ")", kutIlk / kutBeklemede,
					Math.abs(kutIlk / kutBeklemede - (1 - azaltma)) < 0.005 && Math.abs(kutIkinci - kutIlk) < 0.01);
			kontrol("semavi direnis: kutsama kirilinca yakindaki rakip yavaslar (oncesinde degil)", yavasSonra ? 1 : 0, !yavasOnce && yavasSonra);
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));

			// --- Hayalperest: dosta iyileştirme → baloncuklar; mavi sonraki şampiyon hasarını azaltır, mor sonraki isabete ek büyü hasarı ---
			donustur("semavi_direnis", "hayalperest");
			JsonObject hayal = pasif("hayalperest", 0);
			c.waitTicks(3);
			int tozOnce = TozTamponu.yollananNokta;
			s.runOnServer(sv -> Baglam.icinde(oyuncu(sv), () -> Destek.iyilestir(kuklaVarlik(sv, dostKuklaId), 30F))); // gerçek yol: yetenek bağlamında iyileştirme
			boolean baloncuk = s.computeOnServer(sv -> EsyaPasifleriDestek.hayalperestAktifMi(kuklaVarlik(sv, dostKuklaId)));
			c.waitTicks(3);
			int tozSonra = TozTamponu.yollananNokta;
			kontrol("hayalperest: dosta iyilestirme baloncuk verir", baloncuk ? 1 : 0, baloncuk);
			kontrol("(c) hayalperest baloncuk tozu Takimlar.tozGoreli'den gitti (nokta +" + (tozSonra - tozOnce) + ")", tozSonra - tozOnce, tozSonra - tozOnce >= 2);
			// Baloncuğu oyuncunun aldığı durum: Hayalperest'li sahte dost oyuncuya destek verir
			double[] hayalDeger = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				EsyaPasifleri.guncelle(dost, List.of("hayalperest"));
				EsyaPasifleriDestek.destekVerildi(dost, p);
				int sv0 = st(sv).seviye;
				return new double[] {LolVeri.seviyeArasi(hayal.get("maviSv1").getAsDouble(), hayal.get("maviSv18").getAsDouble(), sv0),
						LolVeri.seviyeArasi(hayal.get("morSv1").getAsDouble(), hayal.get("morSv18").getAsDouble(), sv0),
						EsyaPasifleriDestek.hayalperestAktifMi(p) ? 1 : 0, ((Kukla) kuklaVarlik(sv, rakipKukla)).buyuDirenci()};
			});
			float maviVurus = s.computeOnServer(sv -> Hasar.ver(rakip, oyuncu(sv), 150.0, Hasar.Tur.GERCEK, false));
			float duzVurus = s.computeOnServer(sv -> Hasar.ver(rakip, oyuncu(sv), 150.0, Hasar.Tur.GERCEK, false));
			kontrol("hayalperest: mavi baloncuk sonraki sampiyon hasarini " + hayalDeger[0] + " azaltir (" + maviVurus + " / " + duzVurus + "), bir kez",
					duzVurus - maviVurus, hayalDeger[2] == 1 && Math.abs(duzVurus - maviVurus - hayalDeger[0]) < 0.6);
			kuklaDoldur(rakipKukla);
			float morVurus = s.computeOnServer(sv -> {
				Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, rakipKukla), 20.0, Hasar.Tur.GERCEK);
				return kayip(sv, rakipKukla);
			});
			kuklaDoldur(rakipKukla);
			float morsuzVurus = s.computeOnServer(sv -> {
				Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, rakipKukla), 20.0, Hasar.Tur.GERCEK);
				return kayip(sv, rakipKukla);
			});
			double morBeklenen = Hasar.azalt(hayalDeger[1], hayalDeger[3]);
			kontrol("hayalperest: mor baloncuk sonraki isabete " + hayalDeger[1] + " ek buyu hasari (direncten sonra ~" + morBeklenen + "), bir kez",
					morVurus - morsuzVurus, Math.abs(morVurus - morsuzVurus - morBeklenen) < Math.max(1.0, morBeklenen * 0.03));
			kuklaDoldur(rakipKukla);
			s.runOnServer(sv -> oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth()));

			// --- Gündönümü Kızağı: rakip şampiyonu yavaşlatınca can + azalan hareket hızı; bekleme süresinde yeniden tetiklenmez ---
			donustur("hayalperest", "gundonumu_kizagi");
			JsonObject kizak = pasif("gundonumu_kizagi", 0);
			double[] kizakOlcum = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				st(sv).kaliciAyarla("canYenilemeDuz", "test_sifirla", -st(sv).canYenileme()); // yalnız kızağın iyileştirmesi ölçülsün
				p.setHealth(p.getMaxHealth() * 0.5F);
				float once = p.getHealth();
				Baglam.icinde(p, () -> KitleKontrol.yavaslat(kuklaVarlik(sv, rakipKukla), 30, 0.3)); // gerçek yol: yetenek bağlamında yavaşlatma
				double beklenen = LolVeri.seviyeArasi(kizak.get("iyilesmeSv1").getAsDouble(), kizak.get("iyilesmeSv18").getAsDouble(), st(sv).seviye);
				return new double[] {p.getHealth() - once, beklenen, gecici(sv, "kizak_hizi")};
			});
			kontrol("gundonumu kizagi: yavaslatinca " + kizakOlcum[1] + " can (olculen " + kizakOlcum[0] + ")", kizakOlcum[0],
					Math.abs(kizakOlcum[0] - kizakOlcum[1]) < 1.0);
			kontrol("gundonumu kizagi: +%" + Math.round(kizak.get("hiz").getAsDouble() * 100) + " hareket hizi", kizakOlcum[2],
					Math.abs(kizakOlcum[2] - kizak.get("hiz").getAsDouble()) < 1e-9);
			int kizakSure = (int) Math.round(kizak.get("sure").getAsDouble() * 20);
			c.waitTicks(kizakSure / 2);
			double kizakYari = s.computeOnServer(sv -> gecici(sv, "kizak_hizi"));
			c.waitTicks(kizakSure / 2 + 10);
			double kizakBitti = s.computeOnServer(sv -> gecici(sv, "kizak_hizi"));
			kontrol("gundonumu kizagi: hiz azalir (yarida " + kizakYari + ") ve " + kizak.get("sure").getAsDouble() + " sn sonra biter", kizakYari,
					kizakYari > 0.02 && kizakYari < kizak.get("hiz").getAsDouble() * 0.75 && Double.isNaN(kizakBitti));
			double kizakTekrar = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				float once = p.getHealth();
				Baglam.icinde(p, () -> KitleKontrol.yavaslat(kuklaVarlik(sv, rakipKukla), 30, 0.3));
				return p.getHealth() - once;
			});
			kontrol("gundonumu kizagi: " + kizak.get("bekleme").getAsDouble() + " sn bekleme icinde yeniden tetiklenmez", kizakTekrar, Math.abs(kizakTekrar) < 0.01);
			s.runOnServer(sv -> {
				st(sv).kaliciAyarla("canYenilemeDuz", "test_sifirla", 0);
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth());
			});
			kuklaDoldur(rakipKukla);

			// --- Zaz'Zak'ın Taşkını: şampiyona yetenek hasarından 0,5 sn sonra hedefin yerinde patlama; bekleme süresinde yenisi yok ---
			donustur("gundonumu_kizagi", "zazzakin_taskini");
			JsonObject zaz = pasif("zazzakin_taskini", 0);
			int gecikme = (int) Math.round(zaz.get("gecikme").getAsDouble() * 20);
			double[] zazIlk = s.computeOnServer(sv -> {
				Kukla k = (Kukla) kuklaVarlik(sv, rakipKukla);
				Hasar.yetenek(oyuncu(sv), k, 20.0, Hasar.Tur.GERCEK);
				double ham = zaz.get("sabit").getAsDouble() + zaz.get("apOrani").getAsDouble() * st(sv).ap()
						+ zaz.get("maxCanOrani").getAsDouble() * Hasar.lolCan(k, k.getMaxHealth());
				return new double[] {kayip(sv, rakipKukla), Hasar.azalt(ham, k.buyuDirenci())};
			});
			c.waitTicks(gecikme + 3);
			float zazSonra = kayip(rakipKukla);
			kontrol("zazzak: " + zaz.get("gecikme").getAsDouble() + " sn sonra patlama ~" + zazIlk[1] + " buyu hasari (olculen " + (zazSonra - zazIlk[0]) + ")",
					zazSonra - zazIlk[0], Math.abs(zazSonra - zazIlk[0] - zazIlk[1]) < Math.max(1.0, zazIlk[1] * 0.03));
			kuklaDoldur(rakipKukla);
			float zazIkinciIlk = s.computeOnServer(sv -> {
				Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, rakipKukla), 20.0, Hasar.Tur.GERCEK);
				return kayip(sv, rakipKukla);
			});
			c.waitTicks(gecikme + 3);
			float zazIkinciSonra = kayip(rakipKukla);
			kontrol("zazzak: " + zaz.get("bekleme").getAsDouble() + " sn bekleme icinde ikinci patlama yok", zazIkinciSonra - zazIkinciIlk,
					Math.abs(zazIkinciSonra - zazIkinciIlk) < 0.01);

			temizle();
			s.runOnServer(Mac::iptal);
		}
		rakip = null;
		dost = null;
		bitir("Destek son yükseltmeleri ve 3. kademe çizme pasifleri");
	}
}
