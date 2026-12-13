package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.DukkanKurali;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacModu;
import com.kuzencraft.sampiyonlar.mac.Odul;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.stat.Deneyim;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiGirisi;
import java.util.List;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Ar-Ge 26 §5.1 eksik listesi (13.12.2026): ARAM'a özel kalan kurallar, her biri klasik karşı ölçümüyle.
 * <ol>
 * <li>Harita adı geçen metinler (giriş, koruma, kurulum, kalıp) ARAM haritasında kendi adını yazar
 * ({@link HaritaTanimi#metin}; varsayılan haritada anahtar aynı kalır).</li>
 * <li>Kule zırhı / büyü direnci zamanla artar (dış ve nexus kulesi 60 → 81, inhibitör kulesi 63 → 84, 0:00-8:00 dakikada bir;
 * dış kule 12:00'de 40); SG inhibitör/nexus kulesinde dakikada +12, 15:00'de en yüksek (wiki Turret, pp şablonu).</li>
 * <li>Ödüller (wiki ARAM Champion Gold Bounties): 180 taban, 1:2 birikim, +600 tavan, ölünce 1:4 düşüş, asist 90, ilk kan %50,
 * erken oyun %50-100; minyon deneyimi 64/32/94/100, süper minyon 45 altın.</li>
 * <li>ARAM'da totem yok (tuş yuvası boş; tuş eşyaları ve Kontrol Totemi alınamaz).</li>
 * <li>Şampiyonun kendi can yenilemesi ARAM denge çarpanından geçer ({@code Destek.kendiniIyilestir}).</li>
 * <li>Ayrılmış sunucu istemcisi ARAM veri katmanını {@code MacModuPayload}'dan kurar ({@code IstemciDurumu.modUygula}).</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class AramKuralTest extends AramTabani {
	/** Harita adı geçen, ARAM'da kendi metni olan anahtarlar (içerik seti {@code .aram} sürümlerini tanımlar). */
	private static final List<String> HARITA_METINLERI = List.of("sampiyonlar.vadigiris.istek_geldi", "sampiyonlar.vadigiris.istek_iletildi",
			"sampiyonlar.vadigiris.lobi_acik", "sampiyonlar.vadigiris.mac_suruyor", "sampiyonlar.vadigiris.mac_yok_op",
			"sampiyonlar.vadigiris.yonetici_yok", "sampiyonlar.vadidisi.birakildi", "sampiyonlar.vadidisi.git_ipucu",
			"sampiyonlar.vadidisi.secilemez", "sampiyonlar.koruma.yasak", "sampiyonlar.vadi.durum", "sampiyonlar.vadi.geldin",
			"sampiyonlar.vadi.geldin_don", "sampiyonlar.vadi.kur_bilgi", "sampiyonlar.vadi.kuruldu_harita", "sampiyonlar.vadi.kuruluyor",
			"sampiyonlar.kalip.ad");

	/** Boş eşya yuvaları (DukkanKurali.engel: boş liste "yuva dolu" sayılır). */
	private static final List<String> BOS_YUVA = java.util.Collections.nCopies(6, "");
	private static final List<Integer> BOS_ADET = java.util.Collections.nCopies(6, 0);

	@Override
	protected void kurallar() {
		HaritaTanimi sr = HaritaTanimi.varsayilan(), aram = HaritaTanimi.al("aram");
		kontrol("klasik: varsayılan haritada anahtar aynı", sr.metin("sampiyonlar.vadigiris.lobi_acik"),
				sr.metin("sampiyonlar.vadigiris.lobi_acik").equals("sampiyonlar.vadigiris.lobi_acik"));
		kontrol("ARAM haritasında .aram anahtarı", aram.metin("sampiyonlar.vadigiris.lobi_acik"),
				aram.metin("sampiyonlar.vadigiris.lobi_acik").equals("sampiyonlar.vadigiris.lobi_acik.aram"));
		// İstemcinin dil dosyasında her ARAM metni var ve SR adını yazmıyor; SR metni SR adını yazmaya devam ediyor
		String eksik = c.computeOnClient(mc -> {
			StringBuilder b = new StringBuilder();
			for (String k : HARITA_METINLERI) {
				String m = I18n.get(k + ".aram");
				if (!net.minecraft.locale.Language.getInstance().has(k + ".aram") || m.contains("Summoner") || m.contains("Sihirdar")) b.append(k).append(' ');
			}
			return b.toString();
		});
		kontrol("ARAM metinleri tanımlı, SR adı geçmiyor", eksik, eksik.isEmpty());
		odulVeDeneyim();
		istemciKatmani();
		// Totem: klasikte başlangıç Gizli Totem, tuş eşyası ve Kontrol Totemi serbest; ARAM katmanında alınamaz
		String klasikTotem = Totemler.baslangicTusEsyasi() + "|" + DukkanKurali.engel("kontrol_totemi", BOS_YUVA, BOS_ADET, "gizli_totem", false)
				+ "|" + DukkanKurali.engel("kahin_mercegi", BOS_YUVA, BOS_ADET, "gizli_totem", false);
		kontrol("klasik: Gizli Totemle başlar, Kontrol Totemi ve Kâhin Merceği alınır", klasikTotem, klasikTotem.equals("gizli_totem|null|null"));
		try {
			MacModu.ayarla(MacModu.ARAM);
			String aramTotem = Totemler.baslangicTusEsyasi() + "|" + DukkanKurali.engel("kahin_mercegi", BOS_YUVA, BOS_ADET, "", false);
			kontrol("ARAM: tuş yuvası boş başlar, Kâhin Merceği alınamaz", aramTotem, aramTotem.startsWith("|") && aramTotem.endsWith("sampiyonlar.dukkan.alinmaz"));
		} finally {
			MacModu.ayarla(MacModu.KLASIK);
		}
		// Klasik karşı ölçüm: SR kule kayıtlarında zaman tablosu yok, SG adımları klasik json'la aynı
		MacModu.ayarla(MacModu.KLASIK);
		JsonObject k = LolVeri.yapilar().getAsJsonObject("kuleler");
		kontrol("klasik kulelerde zirhTablosu yok", k.keySet(), k.keySet().stream().noneMatch(n -> k.getAsJsonObject(n).has("zirhTablosu")));
		String srMetni = c.computeOnClient(mc -> I18n.get("sampiyonlar.vadigiris.lobi_acik"));
		kontrol("klasik giriş metni değişmedi (SR adı)", srMetni, srMetni.contains("Summoner") || srMetni.contains("Sihirdar"));
	}

	/**
	 * Ayrılmış sunucuya bağlı istemci: {@code MacModuPayload} ARAM katmanını istemcinin LoL verisine kurar ve kaldırır (dükkân/ipucu
	 * ARAM sayılarıyla). Tek oyunculuda dokunmaz (sunucuyla aynı veri). Test tümleşik sunucuda: tekOyunculu=false yolu elle çağrılır.
	 */
	private void istemciKatmani() {
		try {
			com.kuzencraft.sampiyonlar.client.IstemciDurumu.modUygula("aram", true);
			kontrol("tek oyunculu istemci katmana dokunmaz", LolVeri.katmanVar(), !LolVeri.katmanVar() && !MacModu.aram());
			com.kuzencraft.sampiyonlar.client.IstemciDurumu.modUygula("aram", false);
			int bas = LolVeri.ekonomi().get("baslangicAltini").getAsInt();
			kontrol("ayrılmış sunucu istemcisi ARAM katmanını kurar (başlangıç altını 1400)", bas, LolVeri.katmanVar() && MacModu.aram() && bas == 1400);
			com.kuzencraft.sampiyonlar.client.IstemciDurumu.modUygula("klasik", false);
			bas = LolVeri.ekonomi().get("baslangicAltini").getAsInt();
			kontrol("klasik paketi katmanı kaldırır (500)", bas, !LolVeri.katmanVar() && bas == 500);
		} finally {
			MacModu.ayarla(MacModu.KLASIK);
		}
	}

	/** ARAM ödül modeli (wiki ARAM Champion Gold Bounties) ve minyon deneyimi; aynı adımlar klasikte eski sonuçları verir. */
	private void odulVeDeneyim() {
		try {
			MacModu.ayarla(MacModu.ARAM);
			Mac.Istatistik x = new Mac.Istatistik();
			Odul.macBasi(x);
			int[] r = new int[6];
			r[0] = Odul.oldurmeOdulu(x, 10);           // 180
			Odul.oldurmeKazanci(x, 400, 0);            // 1:2 → +200
			Odul.tick(x, 1_000_000);
			r[1] = Odul.oldurmeOdulu(x, 10);           // 380
			Odul.gvKazanci(x, 1000);                   // minyon altını sayılmaz
			Odul.tick(x, 2_000_000);
			r[2] = Odul.oldurmeOdulu(x, 10);           // 380
			Odul.oldurmeKazanci(x, 2000, 0);           // tavan: tabanın 600 üstü
			Odul.tick(x, 3_000_000);
			r[3] = Odul.oldurmeOdulu(x, 10);           // 780
			Odul.olum(x, 10, 870);                     // 1:4 → −217,5 (silinmez)
			r[4] = Odul.oldurmeOdulu(x, 10);           // 563
			Odul.olum(x, 10, 100000);                  // tabanın altına inmez (TAHMİN)
			r[5] = Odul.oldurmeOdulu(x, 10);           // 180
			String odul = java.util.Arrays.toString(r);
			kontrol("ARAM ödülü: 180, +1/2 altın, GV sayılmaz, +600 tavan, ölünce 1/4 düşer", odul, odul.equals("[180, 380, 380, 780, 563, 180]"));
			String carpan = String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f %.2f %.2f %.1f/%.1f", Odul.aramCarpani(0, false),
					Odul.aramCarpani(101 * 20, false), Odul.aramCarpani(102 * 20, false), Odul.aramCarpani(209 * 20, false),
					Odul.aramCarpani(210 * 20, false), Odul.asistHavuzu(180, 180, 0.5, 0, false), Odul.asistHavuzu(400, 180, 0.5, 300 * 20, true));
			kontrol("ödül çarpanı %50 → 3:30 %100 (12 sn'de +%5); asist havuzu 90 × çarpan, ilk kan ×1,5", carpan,
					carpan.equals("0.50 0.50 0.55 0.95 1.00 45.0/135.0"));
			kontrol("ARAM ilk kan sabit eki yok", LolVeri.ekonomi().get("ilkKan"), LolVeri.ekonomi().get("ilkKan").getAsInt() == 0);
			String xp = Deneyim.minyonPayi("yakin", 1) + "/" + Deneyim.minyonPayi("buyucu", 1) + "/" + Deneyim.minyonPayi("kusatma", 1) + "/"
					+ Deneyim.minyonPayi("super", 1);
			kontrol("ARAM minyon deneyimi 64/32/94/100", xp, xp.equals("64.0/32.0/94.0/100.0"));
			int superAltin = LolVeri.minyonlar().getAsJsonObject("turler").getAsJsonObject("super").get("altin").getAsInt();
			kontrol("ARAM süper minyon 45 altın", superAltin, superAltin == 45);
		} finally {
			MacModu.ayarla(MacModu.KLASIK);
		}
		// Klasik karşı ölçüm: aynı adımlar eski kurallarla
		Mac.Istatistik x = new Mac.Istatistik();
		Odul.macBasi(x);
		Odul.oldurmeKazanci(x, 3000, 0);
		Odul.tick(x, 1_000_000);
		int once = Odul.oldurmeOdulu(x, 10);           // 340 + 700
		Odul.olum(x, 10, 1000);                        // kapatma silinir, 700'ü aşan kalır
		int sonra = Odul.oldurmeOdulu(x, 10);
		String klasik = once + "/" + sonra + String.format(java.util.Locale.ROOT, " %.2f %.1f", Odul.aramCarpani(0, true), Odul.asistHavuzu(340, 340, 0.5, 0, false))
				+ " " + Deneyim.minyonPayi("yakin", 1) + " " + LolVeri.ekonomi().get("ilkKan").getAsInt()
				+ " " + LolVeri.minyonlar().getAsJsonObject("turler").getAsJsonObject("super").get("altin").getAsInt();
		kontrol("klasik: ödül 1040 → ölünce 540, çarpan 1, asist 85, yakın minyon 62 TP, ilk kan 100, süper 50", klasik,
				klasik.equals("1040/540 1.00 85.0 62.0 100 50"));
	}

	@Override
	protected void macOncesi() {
		// ARAM ayrı boyuta kurulu: alan mesajı seçili haritanın (ARAM) metni
		String k = s.computeOnServer(sv -> ((TranslatableContents) VadiGirisi.mesaj(oyuncu(sv), VadiGirisi.Tur.BASLAT).getContents()).getKey());
		kontrol("ARAM'a girişte mesaj ARAM metni", k, k.equals("sampiyonlar.vadigiris.mac_yok_op.aram"));
		String alan = s.computeOnServer(sv -> HaritaTanimi.alandaki(sv).kimlik());
		kontrol("alandaki harita ARAM", alan, "aram".equals(alan));
	}

	@Override
	protected void oyun() {
		kuleTablosu();
		totemler();
		kendiniIyilestirme();
	}

	/**
	 * Şampiyonun kendi can yenilemesi (eskiden doğrudan heal: Morgana, Garen, Soraka) ARAM denge çarpanından geçer
	 * ({@code Destek.kendiniIyilestir}). Bugün bu üçünün çarpanı 1; ölçüm için Kaşif'in denge kaydına geçici iyilestirme 0,5 yazılır.
	 */
	private void kendiniIyilestirme() {
		String olcum = s.computeOnServer(sv -> {
			var p = oyuncu(sv);
			JsonObject kayit = LolVeri.aram().getAsJsonObject("denge").getAsJsonObject("sampiyonlar").getAsJsonObject(sampiyon);
			StringBuilder b = new StringBuilder();
			try {
				for (double c : new double[] {1, 0.5}) {
					kayit.addProperty("iyilestirme", c);
					p.setHealth(p.getMaxHealth() / 2);
					float once = p.getHealth();
					com.kuzencraft.sampiyonlar.champion.Destek.kendiniIyilestir(p, 4f);
					b.append(String.format(java.util.Locale.ROOT, "%.2f ", p.getHealth() - once));
				}
				MacModu.ayarla(MacModu.KLASIK); // klasik karşı ölçüm: çarpan yok
				p.setHealth(p.getMaxHealth() / 2);
				float once = p.getHealth();
				com.kuzencraft.sampiyonlar.champion.Destek.kendiniIyilestir(p, 4f);
				b.append(String.format(java.util.Locale.ROOT, "%.2f", p.getHealth() - once));
			} finally {
				kayit.remove("iyilestirme");
				MacModu.ayarla(MacModu.ARAM);
			}
			return b.toString();
		});
		kontrol("kendi iyileşmesi ARAM denge çarpanıyla (1 → 4, 0,5 → 2), klasikte çarpansız (4)", olcum, olcum.equals("4.00 2.00 4.00"));
	}

	/** ARAM'da totem yok: tuş yuvası boş, tuş eşyası ve Kontrol Totemi alınamaz, dikme tuşu bir şey yapmaz. */
	private void totemler() {
		String olcum = s.computeOnServer(sv -> {
			var p = oyuncu(sv);
			Mac.Istatistik st = Mac.istatistik(p);
			return st.esyalar.get(Totemler.YUVA) + "/" + st.adetler[Totemler.YUVA] + "|" + Totemler.degistir(p, "kahin_mercegi") + "|"
					+ DukkanKurali.engel("kontrol_totemi", BOS_YUVA, BOS_ADET, "", false) + "|" + Totemler.gizliKoy(p);
		});
		String[] r = olcum.split("\\|");
		kontrol("ARAM tuş yuvası boş (0 şarj)", olcum, r[0].equals("/0"));
		kontrol("ARAM'da Kâhin Merceğine geçilemez, Kontrol Totemi alınamaz", olcum, r[1].endsWith("sampiyonlar.dukkan.alinmaz") && r[2].endsWith("sampiyonlar.dukkan.alinmaz"));
		kontrol("ARAM'da totem dikme tuşu boşa düşer", olcum, r[3].equals("null"));
	}

	/** Mavi kulelerin zırh / BD / SG'si zamana göre (Mac.oyunSuresiAyarla). */
	private void kuleTablosu() {
		String olcum = s.computeOnServer(sv -> {
			StringBuilder b = new StringBuilder();
			for (VadiYapisi y : Yapilar.hepsi()) {
				if (!Takimlar.MAVI.equals(y.takim()) || !(y instanceof Kule k)) continue;
				b.append(y.tur().id).append('=');
				for (int dk : new int[] {0, 4, 8, 11, 12, 15}) {
					Mac.oyunSuresiAyarla(dk * DK);
					b.append(String.format(java.util.Locale.ROOT, "%d:%.2f/%.2f/%.0f ", dk, k.zirh(), k.buyuDirenci(), k.sg(dk * 60.0)));
				}
				b.append('|');
			}
			Mac.oyunSuresiAyarla(0);
			return b.toString();
		});
		satir("kule tablosu: " + olcum);
		kontrol("dış kule zırh/BD 60 → 70,5 (4:00) → 81 (8:00) → 40 (12:00), SG 293 (12:00)", olcum,
				olcum.contains("dis=0:60.00/60.00/185 4:70.50/70.50/221 8:81.00/81.00/257 11:81.00/81.00/284 12:40.00/40.00/293"));
		kontrol("inhibitör kulesi 63 → 84 (8:00), SG +12/dk → 385 (15:00)", olcum,
				olcum.contains("inhibKule=0:63.00/63.00/205 4:73.50/73.50/253 8:84.00/84.00/301") && olcum.contains("15:84.00/84.00/385 |"));
		kontrol("nexus kulesi 60 → 81 (8:00), SG 375 (15:00)", olcum,
				olcum.contains("nexusKule=0:60.00/60.00/195 4:70.50/70.50/243 8:81.00/81.00/291") && olcum.contains("15:81.00/81.00/375 |"));
	}
}
