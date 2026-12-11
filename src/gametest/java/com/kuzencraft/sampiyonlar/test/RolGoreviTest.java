package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.GeriCagir;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.RolGorevi;
import com.kuzencraft.sampiyonlar.mac.Roller;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerPlayer;

/**
 * B2: Rol görevleri (Orta/Üst/Alt/Destek) + 3. kademe çizme yükseltmesi ve pasifleri (Zırhlı Atılım / Sonsuz Yol)
 * + Üst rolü seviye 20 tavanı + Orta Güçlendirilmiş Geri Çağırma.
 */
@Katman(Katman.HIZLI)
public class RolGoreviTest extends TestTabani {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
				n.kirmizi = new VadiNoktalari.Us(80.5, -60, 80.5, 180);
				n.kamplar = new java.util.ArrayList<>(java.util.List.of(new VadiNoktalari.KampNoktasi("kirmizi", 25.5, 25.5)));
				VadiNoktalari.kaydet(sv, n);
				Roller.sec(oyuncu(sv), "orta");
			});
			s.runCommand("execute as @p run vadi katil mavi");
			s.computeOnServer(Mac::baslat);
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
			c.waitTicks(70);

			JsonObject rg = LolVeri.mac().getAsJsonObject("rolGorevi");
			double bonusAdOran = rg.getAsJsonObject("orta").get("bonusAdOran").getAsDouble();
			double apOran = rg.getAsJsonObject("orta").get("apOran").getAsDouble();

			// Orta: 2. kademe çizme al → görev tamamlanınca 3. kademeye bedava dönüşür + +%8 bonus SG ve +%8 YG (Geri Çağırma kalktı)
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				Dukkan.altinVer(p, 5000);
				Dukkan.satinAl(p, "uzun_kilic");
				Dukkan.satinAl(p, "buyu_kitabi");
			});
			double[] ortaOnce = s.computeOnServer(sv -> new double[] {st(sv).bonusAd(), st(sv).ap()});
			String ch = s.computeOnServer(sv -> Dukkan.satinAl(oyuncu(sv), "celik_cizmeler"));
			kontrol("celik cizmeler alindi: " + ch, ch == null ? 1 : 0, ch == null);
			c.waitTicks(2);

			s.runOnServer(sv -> RolGorevi.puanEkle(oyuncu(sv), RolGorevi.hedefPuan("orta")));
			c.waitTicks(2);
			boolean ortaTamam = s.computeOnServer(sv -> RolGorevi.tamamlandi(oyuncu(sv)));
			boolean zirhliVar = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).esyalar.contains("zirhli_atilim"));
			int sureTick = s.computeOnServer(sv -> GeriCagir.sureTick(oyuncu(sv)));
			double[] ortaSonra = s.computeOnServer(sv -> new double[] {st(sv).bonusAd(), st(sv).ap()});
			kontrol("orta gorevi tamam: 3. kademe cizme + geri cagir normal (" + sureTick + "t)", sureTick,
					ortaTamam && zirhliVar && sureTick == GeriCagir.sureTick());
			kontrol("orta gorevi +%8 bonus SG ve +%8 YG verir", ortaSonra[0] - ortaOnce[0],
					ortaOnce[0] > 0 && ortaOnce[1] > 0
							&& Math.abs(ortaSonra[0] - ortaOnce[0] * (1 + bonusAdOran)) < 0.05
							&& Math.abs(ortaSonra[1] - ortaOnce[1] * (1 + apOran)) < 0.05);
			String ortaEtki = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.stat.EtkiListesi.topla(oyuncu(sv)).stream().filter(e -> e.id().equals("orta_gorevi"))
					.map(e -> e.guclendirme() + ":" + e.arg()).findFirst().orElse("yok"));
			kontrol("orta gorevi etki cubugunda (" + ortaEtki + ")", ortaEtki.length(),
					ortaEtki.equals("true:[" + Math.round(bonusAdOran * 100) + "]"));

			// Normal geri çağırma çubuğu toplam süresi ve boş başlaması (h)
			s.runCommand("tp @p 25.5 -60 0.5 0 0");
			c.waitTicks(2);
			s.runOnServer(sv -> GeriCagir.baslat(oyuncu(sv)));
			c.waitTicks(4);
			float[] cubuk = c.computeOnClient(mc -> com.kuzencraft.sampiyonlar.client.GeriCagirHud.cubuk());
			kontrol("(h) geri cagirma cubugu: toplam " + cubuk[0] + " tick, baslangic dolulugu " + cubuk[1], cubuk[0],
					cubuk[0] == sureTick && cubuk[1] < 0.2F);
			s.runOnServer(sv -> GeriCagir.iptal(oyuncu(sv), "test"));

			// Zırhlı Atılım pasifi: rakip şampiyondan fiziksel darbede kalkan tetiklenir
			float kalkan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				FakePlayer rakip = FakePlayer.get(sv.overworld(), new GameProfile(UUID.randomUUID(), "RakipVurucu"));
				kadroya(rakip, Takimlar.KIRMIZI);
				AbilityManager.sampiyonSec(rakip, ChampionRegistry.get("tas_dev"));
				Hasar.ver(rakip, p, 10.0, Hasar.Tur.FIZIKSEL, true);
				return p.getAbsorptionAmount();
			});
			kontrol("zirhli atilim noxus kalkani acildi", (int) Math.round(kalkan * 10), kalkan > 1.0F);

			// Alt rolü: +300 altın + ekstra altın
			s.runCommand("tp @p 25.5 -60 0.5 0 0");
			c.waitTicks(2);
			s.runOnServer(sv -> {
				RolGorevi.sifirla();
				oyuncu(sv).setAttached(Sampiyonlar.ROL, "alt");
			});
			// Bulgu (e): görev tamamlanmadan ek altın yok; minyon son vuruşunun altını ölçülür (karşılaştırma tabanı)
			int[] ekOnce = s.computeOnServer(sv -> new int[] {RolGorevi.minyonEkAltin(oyuncu(sv)), RolGorevi.katilimEkAltin(oyuncu(sv))});
			int minyonAltinOnce = minyonOldur();
			int altinOnce = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			s.runOnServer(sv -> RolGorevi.puanEkle(oyuncu(sv), RolGorevi.hedefPuan("alt")));
			c.waitTicks(2);
			int altEk = rg.getAsJsonObject("alt").get("odulAltin").getAsInt();
			int altinSonra = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
			kontrol("alt rolu +" + altEk + " anlik altin", altinSonra - altinOnce, altinSonra - altinOnce == altEk);
			// Bulgu (e): tamamlanınca minyon başına sabit ek altın (yüzde değil), öldürme/asist başına sabit ek altın;
			// ek altın ödül birikimine girmez (birikime yalnız minyonun kendi altını / gvOrani yazılır)
			int minyonEk = rg.getAsJsonObject("alt").get("minyonEkAltin").getAsInt();
			int katilimEk = rg.getAsJsonObject("alt").get("katilimEkAltin").getAsInt();
			int[] ekSonra = s.computeOnServer(sv -> new int[] {RolGorevi.minyonEkAltin(oyuncu(sv)), RolGorevi.katilimEkAltin(oyuncu(sv))});
			kontrol("(e) alt gorevi ek altini: once 0/0, sonra " + minyonEk + "/" + katilimEk, ekSonra[0],
					ekOnce[0] == 0 && ekOnce[1] == 0 && ekSonra[0] == minyonEk && ekSonra[1] == katilimEk);
			double birikimOnce = s.computeOnServer(sv -> {
				Mac.Istatistik ist = Mac.istatistik(oyuncu(sv));
				ist.odulBirikim = 0; // birikim eksideyken oran değişir (gvOraniEksi)
				ist.odulBekleyen = 0;
				return 0.0; // bekleyen, savaş dışında hemen birikime işlenir: ikisinin toplamı ölçülür
			});
			int minyonAltinSonra = minyonOldur();
			double birikimSonra = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).odulBekleyen + Mac.istatistik(oyuncu(sv)).odulBirikim);
			double gvOrani = LolVeri.ekonomi().getAsJsonObject("odul").get("gvOrani").getAsDouble();
			kontrol("(e) minyon son vurusu: " + minyonAltinOnce + " -> " + minyonAltinSonra + " altin (+" + minyonEk + " sabit)", minyonAltinSonra - minyonAltinOnce,
					minyonAltinOnce > 0 && minyonAltinSonra - minyonAltinOnce == minyonEk);
			kontrol("(e) ek altin odul birikimine girmez (birikim +" + (birikimSonra - birikimOnce) + " = " + minyonAltinOnce + "/" + gvOrani + ")",
					birikimSonra - birikimOnce, Math.abs(birikimSonra - birikimOnce - minyonAltinOnce / gvOrani) < 1e-6);

			// Destek rolü: Kontrol Totemi indirimli fiyat 40g
			int kontrolIndirim = rg.getAsJsonObject("destek").get("kontrolFiyat").getAsInt();
			int yeniFiyat = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				RolGorevi.sifirla();
				p.setAttached(Sampiyonlar.ROL, "destek");
				RolGorevi.destekTamamla(p);
				return RolGorevi.kontrolTotemiFiyati(p, LolVeri.esya("kontrol_totemi").get("altin").getAsInt());
			});
			kontrol("destek rolu kontrol totemi indirimli fiyat = " + kontrolIndirim, yeniFiyat, yeniFiyat == kontrolIndirim);

			// Üst rolü: seviye tavanı 20 + 600 TP
			int ustTavan = rg.getAsJsonObject("ust").get("seviyeTavani").getAsInt();
			int[] ustSonuc = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				RolGorevi.sifirla();
				p.setAttached(Sampiyonlar.ROL, "ust");
				Statlar st = st(sv);
				// Bulgu (b): 1 → 18 arası 18 puan gelir (hepsi harcanabilir); 19–20 harcanamayan puan vermez
				st.macBasi();
				st.tpEkle(1_000_000);
				int sv18 = st.seviye, puan18 = st.puan, kalan18 = st.kalanDerece();
				for (int i = 0; i < 4; i++) st.derece[i] = st.enFazlaDerece(i);
				st.puan = 0;
				double can18 = st.veri.stat("can", st.seviye), ad18 = st.veri.stat("saldiriGucu", st.seviye);
				st.tp = 0;
				RolGorevi.puanEkle(p, RolGorevi.hedefPuan("ust"));
				st.tpEkle(5000);
				ustStat = new double[] {can18, st.veri.stat("can", st.seviye), st.veri.stat("can", 2) - st.veri.stat("can", 1), ad18,
						st.veri.stat("saldiriGucu", st.seviye)};
				return new int[] {RolGorevi.seviyeTavani(p), st.seviye, sv18, puan18, kalan18, st.puan, st.kalanDerece()};
			});
			kontrol("ust rolu seviye tavani 20 ve 19+ ulasabilir", ustSonuc[1],
					ustSonuc[0] == ustTavan && ustSonuc[1] == ustTavan);
			kontrol("(b) 1-18 arasi toplam " + ustSonuc[3] + " puan (= harcanabilir derece " + ustSonuc[4] + ")", ustSonuc[3],
					ustSonuc[2] == LolVeri.seviyeTavani() && ustSonuc[3] == ustSonuc[4] && ustSonuc[3] == 18);
			kontrol("(b) dereceler doluyken 19-20 yetenek puani vermez", ustSonuc[5], ustSonuc[5] == 0 && ustSonuc[6] == 0);
			// Stat büyümesi 19–20'de sürer (wiki Champion statistic: 18'den sonraki iki seviye büyümenin %266,5'ini verir)
			double canArtis = ustStat[2] / 0.72;
			kontrol("(b) 19-20 temel can buyur: " + ustStat[0] + " -> " + ustStat[1] + " (+" + (canArtis * 2.665) + " beklenir)", ustStat[1] - ustStat[0],
					Math.abs(ustStat[1] - ustStat[0] - canArtis * 2.665) < 0.01 && ustStat[4] > ustStat[3]);

			// Üst rolü: Işınlanma varış kalkanı (RolGorevi.isinlanmaVardi; SihirdarBuyuleri ışınlanma varışında çağırır)
			JsonObject ustV = rg.getAsJsonObject("ust");
			float[] isinKalkan = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				com.kuzencraft.sampiyonlar.stat.StatMotoru.uygula(p, st(sv));
				p.setHealth(p.getMaxHealth());
				RolGorevi.isinlanmaVardi(p);
				return new float[] {com.kuzencraft.sampiyonlar.champion.Destek.kalkanKalan(p, "rol_ust_isinlanma"),
						(float) (Hasar.lolCan(p, p.getMaxHealth()) * ustV.get("isinlanmaKalkanOran").getAsDouble())};
			});
			kontrol("ust rolu isinlanma varis kalkani = azami canin %" + Math.round(ustV.get("isinlanmaKalkanOran").getAsDouble() * 100) + " (" + isinKalkan[1] + ")",
					isinKalkan[0], isinKalkan[1] > 100 && Math.abs(isinKalkan[0] - isinKalkan[1]) < 0.5F);
			float isinYok = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				com.kuzencraft.sampiyonlar.champion.Destek.kalkanlariAzalt(p, 1.0);
				RolGorevi.sifirla(); // görev tamamlanmamış üst: kalkan yok
				float once = com.kuzencraft.sampiyonlar.champion.Destek.kalkanKalan(p, "rol_ust_isinlanma");
				RolGorevi.isinlanmaVardi(p);
				return com.kuzencraft.sampiyonlar.champion.Destek.kalkanKalan(p, "rol_ust_isinlanma") - once;
			});
			kontrol("ust gorevi tamamlanmadan isinlanma kalkan vermez", isinYok, isinYok == 0);

			// Üst rolü Yama 26.9: katılımda +80 sabit TP (TP çarpanı uygulanmaz), diğer TP kaynaklarında %11 çarpan
			int[] ustKatilim = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				RolGorevi.sifirla();
				p.setAttached(Sampiyonlar.ROL, "ust");
				Statlar st = st(sv);
				st.macBasi();
				st.tp = 0;
				RolGorevi.puanEkle(p, RolGorevi.hedefPuan("ust"));
				st.seviye = 10;
				st.tp = 0;
				int once = st.tp;
				RolGorevi.katilim(p);
				int sabit = st.tp - once;
				double carp = RolGorevi.tpCarpani(p);
				return new int[] {sabit, (int) Math.round(carp * 100)};
			});
			int beklenenKatilimTp = ustV.get("katilimTp").getAsInt();
			int beklenenTpCarp = (int) Math.round((1.0 + ustV.get("tpCarpan").getAsDouble()) * 100);
			kontrol("ust rolu katilim +" + beklenenKatilimTp + " sabit TP ve tpCarpani %" + beklenenTpCarp, ustKatilim[0],
					ustKatilim[0] == beklenenKatilimTp && ustKatilim[1] == beklenenTpCarp);

			// Orman rolü: yavru son evrime (2) ulaşınca görev tamamlanır (RolGorevi.tick → ormanTamamla)
			com.google.gson.JsonArray evrim = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.veri().getAsJsonArray("evrim");
			s.runOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				RolGorevi.sifirla();
				p.setAttached(Sampiyonlar.ROL, "orman");
				Mac.Istatistik ist = Mac.istatistik(p);
				ist.esyalar.set(ist.esyalar.indexOf(""), "kor_yavrusu");
				com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.odulAyarla(p, evrim.get(0).getAsInt());
			});
			c.waitTicks(4);
			int[] ormanIlk = s.computeOnServer(sv -> new int[] {com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.evrim(oyuncu(sv)), RolGorevi.tamamlandi(oyuncu(sv)) ? 1 : 0});
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.odulAyarla(oyuncu(sv), evrim.get(1).getAsInt()));
			c.waitTicks(4);
			int[] ormanSon = s.computeOnServer(sv -> new int[] {com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.evrim(oyuncu(sv)), RolGorevi.tamamlandi(oyuncu(sv)) ? 1 : 0});
			kontrol("orman rolu: ilk evrimde (" + ormanIlk[0] + ") tamamlanmaz, son evrimde (" + ormanSon[0] + ") tamamlanir", ormanSon[1],
					ormanIlk[0] == 1 && ormanIlk[1] == 0 && ormanSon[0] == 2 && ormanSon[1] == 1);

			// Orman rolü Yama 26.1: büyük canavarda +10 altın/+10 TP ve orman/nehirde +%4 / savaş dışı +%8 hareket hızı
			JsonObject ormV = rg.getAsJsonObject("orman");
			int[] ormEk = s.computeOnServer(sv -> new int[] {RolGorevi.ormanKampEkAltin(oyuncu(sv)), RolGorevi.ormanKampEkTp(oyuncu(sv))});
			kontrol("orman rolu buyuk canavar ek odulu (" + ormEk[0] + "g / " + ormEk[1] + "tp)", ormEk[0],
					ormEk[0] == ormV.get("kampEkAltin").getAsInt() && ormEk[1] == ormV.get("kampEkTp").getAsInt());

			s.runCommand("tp @p 25.5 -60 25.5 0 0"); // test kampı merkezinde (orman bölgesi)
			s.runOnServer(sv -> {
				int savasDisi = (int) Math.round(ormV.get("savasDisiSure").getAsDouble() * 20);
				Mac.oyunSuresiAyarla(Mac.oyunSuresi() + savasDisi + 20);
			});
			c.waitTicks(3);
			double ormHizDisi = s.computeOnServer(sv -> st(sv).kalici("hareket", "rol_orman_hiz"));
			String ormEtki = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.stat.EtkiListesi.topla(oyuncu(sv)).stream().filter(e -> e.id().equals("orman_gorevi"))
					.map(e -> String.valueOf(e.arg())).findFirst().orElse("yok"));
			s.runOnServer(sv -> com.kuzencraft.sampiyonlar.mac.Epikler.savasKaydi(oyuncu(sv), sv.overworld().damageSources().generic()));
			c.waitTicks(3);
			double ormHizSavas = s.computeOnServer(sv -> st(sv).kalici("hareket", "rol_orman_hiz"));
			s.runCommand("tp @p 0.5 -60 0.5 0 0"); // kamp dışı (üs)
			c.waitTicks(3);
			double ormHizDisarda = s.computeOnServer(sv -> st(sv).kalici("hareket", "rol_orman_hiz"));
			boolean ormEtkiDisarda = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.stat.EtkiListesi.topla(oyuncu(sv)).stream().anyMatch(e -> e.id().equals("orman_gorevi")));
			kontrol("orman gorevi etki cubugunda ormanda (" + ormEtki + "), disarda yok", ormEtkiDisarda ? 1 : 0,
					ormEtki.equals("[" + Math.round(ormV.get("hizSavasDisi").getAsDouble() * 100) + "]") && !ormEtkiDisarda);
			kontrol("orman rolu ormanda savas disi +%" + Math.round(ormV.get("hizSavasDisi").getAsDouble() * 100)
					+ ", savasta +%" + Math.round(ormV.get("hizSavas").getAsDouble() * 100) + ", disarda 0", ormHizDisi,
					Math.abs(ormHizDisi - ormV.get("hizSavasDisi").getAsDouble()) < 1e-6
							&& Math.abs(ormHizSavas - ormV.get("hizSavas").getAsDouble()) < 1e-6
							&& ormHizDisarda == 0);

			// Birleşim incelemesi: hazır haritada kamp alanı (VadiNoktalari.kamplar) null, kamplar erişiciden okunur.
			// Eski kod alanı okuyordu: orman görevi tamam oyuncuda her tick NullPointerException (hız hiç çalışmaz)
			int hataOnce = s.computeOnServer(sv -> {
				VadiNoktalari n2 = VadiNoktalari.get(sv);
				n2.kamplar = null;
				VadiNoktalari.kaydet(sv, n2);
				return com.kuzencraft.sampiyonlar.champion.HataKalkani.yakalanan;
			});
			c.waitTicks(5);
			int hataSonra = s.computeOnServer(sv -> com.kuzencraft.sampiyonlar.champion.HataKalkani.yakalanan);
			boolean ormanBolgesi = s.computeOnServer(sv -> RolGorevi.ormandaVeyaNehirde(oyuncu(sv)));
			kontrol("(birlesim) kamp alani bosken orman hizi hesabi hata vermiyor (hata kalkani +" + (hataSonra - hataOnce) + ")",
					hataSonra - hataOnce, hataSonra == hataOnce && !ormanBolgesi);

			// Birleşim incelemesi: rol görevi stat bonusları maç bitince silinir (maç dışında +%8 SG/YG, ormanda hız kalmasın)
			s.runOnServer(sv -> {
				st(sv).kaliciAyarla("bonusAdCarpan", "rol_orta", rg.getAsJsonObject("orta").get("bonusAdOran").getAsDouble());
				st(sv).kaliciAyarla("apCarpan", "rol_orta", rg.getAsJsonObject("orta").get("apOran").getAsDouble());
				st(sv).kaliciAyarla("hareket", "rol_orman_hiz", ormV.get("hizSavasDisi").getAsDouble());
			});
			temizle();
			s.runOnServer(Mac::iptal);
			c.waitTicks(3);
			double kalan = s.computeOnServer(sv -> st(sv).kalici("bonusAdCarpan", "rol_orta") + st(sv).kalici("apCarpan", "rol_orta")
					+ st(sv).kalici("hareket", "rol_orman_hiz"));
			kontrol("(birlesim) mac bitince rol gorevi stat bonuslari silindi", kalan, kalan == 0);
		}
		bitir("Rol görevleri (B2)");
	}

	private static double[] ustStat = new double[5];

	/** Oyuncunun yanına 1 canlı rakip yakın dövüş minyonu koyup normal saldırıyla öldürür. @return kazanılan altın */
	private int minyonOldur() {
		int once = s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin);
		int id = s.computeOnServer(sv -> {
			com.kuzencraft.sampiyonlar.mac.Minyon m = Minyonlar.dogur(sv, Takimlar.KIRMIZI, "orta", com.kuzencraft.sampiyonlar.mac.Minyon.Tur.YAKIN, Mac.oyunSuresi());
			ServerPlayer p = oyuncu(sv);
			m.teleportTo(p.getX() + 1.5, p.getY(), p.getZ() + 2.0);
			m.setHealth(1F);
			return m.getId();
		});
		c.waitTicks(2);
		s.runOnServer(sv -> {
			st(sv).sonrakiSaldiri = 0;
			com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(oyuncu(sv), kuklaVarlik(sv, id));
		});
		bekle(40, sv -> sv.overworld().getEntity(id) == null || !sv.overworld().getEntity(id).isAlive());
		c.waitTicks(2);
		return s.computeOnServer(sv -> Mac.istatistik(oyuncu(sv)).altin) - once;
	}
}
