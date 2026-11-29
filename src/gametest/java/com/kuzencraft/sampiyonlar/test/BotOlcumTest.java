package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.BotTakim;
import com.kuzencraft.sampiyonlar.mac.BotZeka;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.GeriCagir;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.MacYapisi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 4 (bot zekâsı) ölçümü: YALNIZ {@code -Ptest=BotOlcumTest} ile çalışır (test listesinde yok; uzun sürer).
 * Ayrılmış sunucuda ({@code tick sprint} istemciden bağımsız hızlanır) iki 5v5 bot maçı oynatır ve her tick'te sunucu
 * tarafında örnekler: koridorda kalma, son vuruş fırsatları, dalga konumu, takas, kaçış, kule, orman kampları, Çarpma,
 * epik canavarlar, takım savaşları, ulti, hedef seçimi, takılma, dakika başına CS/altın/seviye/K-D-A; maç sonu (bitti mi,
 * kaçıncı dakikada, kazanan, yapı yıkım sırası, nexusa vuran botlar).
 * Rapor: build/run/clientGameTest/bot-olcum-*.txt ve "[OLCUM]" satırları. Assert yok (ölçüm).
 * <p>
 * Ayarlar sistem özelliğiyle (gradle test JVM'ine geçsin diye ortam değişkeninden:
 * {@code $env:JAVA_TOOL_OPTIONS="-Dsampiyonlar.botOlcum=B -Dsampiyonlar.botOlcumDk=90 -Dsampiyonlar.botOlcumGercekDk=80"}):
 * {@code botOlcum} = oynanacak maçlar (A rastgele şampiyonlar, B sabit takımlar; varsayılan "A,B"), {@code botOlcumDk} = en
 * çok oyun dakikası (varsayılan A 20, B 15; maç daha önce biterse ölçüm de biter), {@code botOlcumGercekDk} = maç başına
 * en çok gerçek dakika (varsayılan 14). Tam maç (nexus yıkılana kadar) için ikisini de büyük ver.
 */
@Katman(Katman.ELLE)
public class BotOlcumTest extends TestTabani {
	private static void yaz(String s) {
		System.out.println("[OLCUM] " + s);
	}

	private static String f(double d) {
		return String.format(Locale.ROOT, "%.2f", d);
	}

	private static String f1(double d) {
		return String.format(Locale.ROOT, "%.1f", d);
	}

	// ----------------------------------------------------------------------------------------------------------
	// Ölçer (sunucu tick'inde çalışır)
	// ----------------------------------------------------------------------------------------------------------

	static final class BotKayit {
		String ad, takim, rol, sampiyon, tur;
		final Map<String, Integer> durum = new TreeMap<>();
		int ornek, canliOrnek, usteOrnek, koridorda, koridorDisi;
		final Map<String, Integer> koridorDisiDurum = new TreeMap<>();
		int kuleHedef, kuleDalis, minyonsuzKuleVurus;
		int sikisma, sikismaOrnek, isinlanma, oncekiTakilma;
		final List<String> sikismaYerleri = new ArrayList<>();
		final Vec3[] gecmis = new Vec3[20];
		boolean sikisik;
		// Yürümek isterken takılma: penceredeki her örnekte hedef uzaktaydı (vururken durmak / hedefin yeni değişmesi sayılmaz)
		final boolean[] istiyor = new boolean[20];
		int yTakilma, yTakilmaOrnek, kurtarma, dugumKapatma;
		boolean ySikisik;
		final List<String> yTakilmaYerleri = new ArrayList<>(), kurtarmaYerleri = new ArrayList<>(), dugumYerleri = new ArrayList<>();
		int kacis, kacarkenOlum, kacisBasarili;
		final List<Double> kacisCan = new ArrayList<>();
		boolean oncekiKacis, oncekiOlu;
		String oncekiDurum = "";
		int olum, kuleAltiOlum, dusukCanOrnek;
		final List<String> olumler = new ArrayList<>();
		final int[] slot = new int[4];
		final int[] oncekiSayac = new int[4];
		int ultiRakipYok, ultiHazirRakipYakin;
		int sampiyonHedefOrnek, enZayifSecildi, secenekli, tankSecildiTasiyiciVarken, tasiyiciSecildi;
		int kacanOldurme;
		int csFirsat;
		final List<String> dakika = new ArrayList<>();
		int gankOrnek, ormanBekle;
		double enYakinRakipToplam;
		int takasaGirdi;
		// Baskın (gank): başlangıç sayısı, başarı (öldürme/asist ya da yakındaki rakibe Sıçrama harcatma)
		int baskin, baskinKA, baskinFlash;
		boolean oncekiGank, baskinAcik, baskinSayildi;
		int baskinBas, baskinSon, baskinBasKA;
		// Geri çağırma: başladığı andaki altın; maçta elde biriken en çok altın
		int geriCagirma, geriCagirmaAltin, enCokAltin;
		boolean oncekiKanal;
	}

	static final class Savas {
		int bas, son, mavi, kirmizi, maviToplam, kirmiziToplam, maviYakin, kirmiziYakin;
		Vec3 yer;
		int maviOlum, kirmiziOlum, ulti;
		final java.util.Set<UUID> maviHedef = new java.util.HashSet<>(), kirmiziHedef = new java.util.HashSet<>();
		int maviHedefOrnek, kirmiziHedefOrnek;
	}

	/**
	 * Bir takımın üs savunması: tehdit = kendi üs yapısını hedef alan rakip minyon ya da ona vuran rakip bot. Olay = tehditli
	 * örneklerin 10 sn'den kısa aralıkla sürdüğü dönem; savunan = yapının 25 bloğunda canlı dost bot.
	 */
	static final class UsTehdidi {
		int ornek, savunanli, minyonOrnek, minyonSavunanli, olay, savunulanOlay, olaySonu = -100000, olayBas;
		boolean olayAcik, olaySavunuldu;
		final List<Double> tepki = new ArrayList<>();
		final List<String> olaylar = new ArrayList<>();
	}

	static final class Olcer {
		final String ad;
		final Map<UUID, BotKayit> botlar = new LinkedHashMap<>();
		final Map<UUID, double[]> minyonUzaklik = new HashMap<>();
		final Map<UUID, String> minyonSahip = new HashMap<>();
		final Map<String, Integer> kampMuharebe = new HashMap<>();
		final Map<String, Boolean> kampCanli = new HashMap<>();
		final List<String> kampKesim = new ArrayList<>();
		final Map<String, java.util.Set<String>> kesilenKamplar = new HashMap<>();
		final Map<String, Integer> ilkTur = new HashMap<>();
		final List<String> dalga = new ArrayList<>();
		final List<String> yapilar = new ArrayList<>();
		final List<Savas> savaslar = new ArrayList<>();
		Savas aktifSavas;
		int savassizSure;
		EpikCanavar ejder, baron;
		int ejderCanli, ejderYakin, ejderVurulan, baronCanli, baronYakin, baronVurulan;
		final List<String> epikOlum = new ArrayList<>();
		String fotoIstek;
		int foto;
		int sonDakika = -1;
		// Maç sonu: yapı olayları (yıkıldı / doğdu), nexusun açıldığı ve ilk hasar aldığı an, nexusa vuran botlar
		final Map<String, Boolean> yapiCanli = new TreeMap<>();
		final List<String> yapiOlay = new ArrayList<>();
		final Map<String, Integer> nexusAcildi = new TreeMap<>(), nexusIlkHasar = new TreeMap<>();
		final Map<String, Integer> nexusVuran = new TreeMap<>();
		final List<String> grup = new ArrayList<>();
		int sonSure = -1;
		String kazanan;
		/** Sıçrama (flash) beklemesi: önceki kalan tick ve son kullanım (oyun saati, yer). */
		final Map<UUID, Long> flashKalan = new HashMap<>();
		final Map<UUID, Integer> flashZaman = new HashMap<>();
		final Map<UUID, Vec3> flashYer = new HashMap<>();
		/** Üs tehdidi (İ7): takım → kendi üs yapısına (inhibitör kulesi, inhibitör, nexus kulesi, nexus) vuran rakip birim. */
		final Map<String, UsTehdidi> usTehdidi = new TreeMap<>();
		/** Dakika başı takım ortalama seviyesi (mavi, kırmızı). */
		final List<double[]> seviyeler = new ArrayList<>();

		Olcer(String ad) {
			this.ad = ad;
		}
	}

	static volatile Olcer olcer;
	private static boolean kayitli;
	private static Method turM;

	private static String tur(Champion c) {
		try {
			return (String) turM.invoke(null, c);
		} catch (Exception e) {
			return "?";
		}
	}

	private static String koridorOf(String rol) {
		return switch (rol) {
			case "ust" -> "ust";
			case "alt", "destek" -> "alt";
			case "orman" -> "orman";
			default -> "orta";
		};
	}

	/** Noktanın koridora uzaklığı ve ilerlemesi (mavi nexusundan blok). */
	private static double[] koridorKonum(List<Vec3> yol, Vec3 p) {
		double enIyi = Double.MAX_VALUE, sonuc = 0, toplam = 0;
		for (int i = 0; i + 1 < yol.size(); i++) {
			Vec3 a = yol.get(i), b = yol.get(i + 1);
			double dx = b.x - a.x, dz = b.z - a.z, uz = Math.sqrt(dx * dx + dz * dz);
			if (uz < 1.0E-6) continue;
			double t = Math.max(0, Math.min(1, ((p.x - a.x) * dx + (p.z - a.z) * dz) / (uz * uz)));
			double qx = a.x + dx * t, qz = a.z + dz * t;
			double d = (p.x - qx) * (p.x - qx) + (p.z - qz) * (p.z - qz);
			if (d < enIyi) {
				enIyi = d;
				sonuc = toplam + uz * t;
			}
			toplam += uz;
		}
		return new double[] {Math.sqrt(enIyi), sonuc, toplam};
	}

	private static double yatay(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	private static boolean dostAltinda(Kule k, String takim) {
		for (Minyon m : Minyonlar.canli()) if (m.isAlive() && takim.equals(m.takim()) && k.sekilIcinde(m.getX(), m.getZ(), 0.5)) return true;
		return false;
	}

	private static int esyaDegeri(Mac.Istatistik s) {
		int t = 0;
		for (String e : s.esyalar) {
			if (e == null || e.isEmpty()) continue;
			JsonObject o = LolVeri.esya(e);
			if (o != null && o.has("altin")) t += o.get("altin").getAsInt();
		}
		return t;
	}

	private static void tick(MinecraftServer sv) {
		Olcer o = olcer;
		if (o != null && Mac.asama() == Mac.Asama.BITTI && o.kazanan == null) o.kazanan = Mac.kazanan();
		if (o == null || Mac.asama() != Mac.Asama.OYUN) return;
		o.sonSure = Mac.oyunSuresi();
		try {
			ornekle(sv, o);
		} catch (Exception e) {
			yaz("ornekleme hatasi: " + e);
		}
	}

	private static void ornekle(MinecraftServer sv, Olcer o) throws Exception {
		int zaman = Mac.oyunSuresi();
		List<Bot> botlar = Botlar.hepsi();
		// Yetenek kullanımı (her tick): bekleme sayacı sıçradıysa
		for (Bot b : botlar) {
			BotKayit k = o.botlar.get(b.getUUID());
			PlayerState ps = AbilityManager.durum(b);
			if (k == null || ps == null) continue;
			for (int i = 0; i < 4; i++) {
				int s = ps.sayaclar[i];
				if (s > k.oncekiSayac[i] + 5) {
					k.slot[i]++;
					if (i == 3) {
						boolean rakip = false;
						for (Bot r : botlar) if (!Takimlar.takimi(r).equals(k.takim) && !Mac.oluMu(r) && r.distanceTo(b) < 15) rakip = true;
						if (!rakip) k.ultiRakipYok++;
						if (o.aktifSavas != null) o.aktifSavas.ulti++;
					}
				}
				k.oncekiSayac[i] = s;
			}
			int t = b.zeka().takilma();
			if (k.oncekiTakilma >= 5 && t == 0) k.isinlanma++;
			k.oncekiTakilma = t;
			if (b.zeka().kurtarma() != k.kurtarma) {
				k.kurtarma = b.zeka().kurtarma();
				k.kurtarmaYerleri.add(f1(zaman / 1200.0) + "dk " + b.zeka().sonKurtarma());
			}
			if (b.zeka().dugumKapatma() != k.dugumKapatma) {
				k.dugumKapatma = b.zeka().dugumKapatma();
				k.dugumYerleri.add(f1(zaman / 1200.0) + "dk " + b.zeka().sonDugumKapatma());
			}
		}
		if (zaman % 10 != 0) return;
		VadiNoktalari n = VadiNoktalari.get(sv);
		// Sıçrama kullanımı: beklemesi sıçradıysa
		for (Bot b : botlar) {
			String[] bu = com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.secili(b);
			int yuva = "sicrama".equals(bu[0]) ? 0 : "sicrama".equals(bu[1]) ? 1 : -1;
			if (yuva < 0) continue;
			long kalan = com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.kalanTick(b, yuva);
			Long once = o.flashKalan.put(b.getUUID(), kalan);
			if (once != null && kalan > once + 100) {
				o.flashZaman.put(b.getUUID(), zaman);
				o.flashYer.put(b.getUUID(), b.position());
			}
		}

		// --- Bot başına ---
		for (Bot b : botlar) {
			BotKayit k = o.botlar.get(b.getUUID());
			if (k == null) continue;
			BotZeka z = b.zeka();
			String d = z.durum;
			boolean olu = Mac.oluMu(b) || !b.isAlive() || b.isSpectator();
			k.ornek++;
			// Ölüm
			if (olu && !k.oncekiOlu) {
				k.olum++;
				int dost = 0, rakip = 0;
				boolean kule = false;
				for (Bot r : botlar) {
					if (r == b || Mac.oluMu(r) || r.distanceTo(b) > 15) continue;
					if (Takimlar.takimi(r).equals(k.takim)) dost++;
					else rakip++;
				}
				for (VadiYapisi y : Yapilar.hepsi()) {
					if (y instanceof Kule ku && ku.isAlive() && ku.getTeam() != null && !k.takim.equals(ku.getTeam().getName()) && ku.sekilIcinde(b.getX(), b.getZ(), 1)) kule = true;
				}
				k.olumler.add(f1(zaman / 1200.0) + "dk durum=" + k.oncekiDurum + (k.oncekiKacis ? "(kaçarken)" : "") + " yakın dost/rakip=" + dost + "/" + rakip + (kule ? " RAKİP KULESİ" : ""));
				if (k.oncekiKacis) k.kacarkenOlum++;
				if (kule) k.kuleAltiOlum++;
				if (o.aktifSavas != null) {
					if (Takimlar.MAVI.equals(k.takim)) o.aktifSavas.maviOlum++;
					else o.aktifSavas.kirmiziOlum++;
				}
			}
			// Baskın: "gank" durumuna giriş; pencere baskın bitince 10 sn daha açık kalır
			Mac.Istatistik ist = Mac.istatistik(b);
			int ka = ist == null ? 0 : ist.oldurme + ist.asist;
			boolean gank = !olu && d.startsWith("gank");
			if (gank && !k.oncekiGank) {
				k.baskin++;
				k.baskinAcik = true;
				k.baskinSayildi = false;
				k.baskinBas = zaman;
				k.baskinBasKA = ka;
			}
			k.oncekiGank = gank;
			if (k.baskinAcik) {
				if (gank) k.baskinSon = zaman + 200;
				if (!k.baskinSayildi && ka > k.baskinBasKA) {
					k.baskinSayildi = true;
					k.baskinKA++;
				}
				if (!k.baskinSayildi) {
					for (Bot r : botlar) {
						Integer fz = o.flashZaman.get(r.getUUID());
						if (fz == null || fz < k.baskinBas || Takimlar.takimi(r).equals(k.takim)) continue;
						if (yatay(o.flashYer.get(r.getUUID()), b.position()) < 20) {
							k.baskinSayildi = true;
							k.baskinFlash++;
							break;
						}
					}
				}
				if (zaman > k.baskinSon) k.baskinAcik = false;
			}
			if (ist != null) k.enCokAltin = Math.max(k.enCokAltin, ist.altin);
			boolean kanal = !olu && GeriCagir.kanalda(b);
			if (kanal && !k.oncekiKanal && ist != null) {
				k.geriCagirma++;
				k.geriCagirmaAltin += ist.altin;
			}
			k.oncekiKanal = kanal;
			boolean kacis = z.geriCekiliyor();
			if (!olu && kacis && !k.oncekiKacis) {
				k.kacis++;
				k.kacisCan.add((double) (b.getHealth() / b.getMaxHealth()));
			}
			if (!olu && k.oncekiKacis && !kacis) k.kacisBasarili++;
			k.oncekiKacis = kacis && !olu;
			k.oncekiOlu = olu;
			if (olu) continue;
			k.oncekiDurum = d;
			k.canliOrnek++;
			k.durum.merge(d, 1, Integer::sum);
			// Düşük canla rakip yanında kalma (kaçmıyor, geri çağırmıyor)
			if (b.getHealth() / b.getMaxHealth() < 0.3 && !z.geriCekiliyor() && !GeriCagir.kanalda(b)) {
				for (Bot r : botlar) {
					if (!Takimlar.takimi(r).equals(k.takim) && !Mac.oluMu(r) && r.distanceTo(b) < 12) {
						k.dusukCanOrnek++;
						break;
					}
				}
			}
			if (d.equals("gank")) k.gankOrnek++;
			if (d.equals("orman_bekle")) k.ormanBekle++;
			if (d.equals("takas") || d.equals("oldur")) k.takasaGirdi++;
			Vec3 us = n.us(k.takim).konum();
			boolean uste = yatay(b.position(), us) < 30;
			if (uste) k.usteOrnek++;
			// Koridorda kalma (koridor rolleri, üs dışında)
			String kor = koridorOf(k.rol);
			if (!kor.equals("orman") && !uste) {
				double[] kk = koridorKonum(n.koridor(kor), b.position());
				if (kk[0] < 12) k.koridorda++;
				else {
					k.koridorDisi++;
					k.koridorDisiDurum.merge(d, 1, Integer::sum);
				}
			}
			// Kule
			for (VadiYapisi y : Yapilar.hepsi()) {
				if (!(y instanceof Kule ku) || !ku.isAlive() || ku.getTeam() == null || k.takim.equals(ku.getTeam().getName())) continue;
				if (ku.hedef() == b) k.kuleHedef++;
				if (ku.sekilIcinde(b.getX(), b.getZ(), 0) && !dostAltinda(ku, k.takim)) k.kuleDalis++;
			}
			LivingEntity h = z.saldiriHedefi();
			if (h instanceof Kule ku && !dostAltinda(ku, k.takim)) k.minyonsuzKuleVurus++;
			// Hedef seçimi
			PlayerState ps = AbilityManager.durum(b);
			double menzil = ps == null || ps.statlar == null ? 3 : Math.max(ps.statlar.menzilBlok(), 2.6);
			List<ServerPlayer> menzilde = new ArrayList<>();
			ServerPlayer enYakin = null;
			for (Bot r : botlar) {
				if (Takimlar.takimi(r).equals(k.takim) || Mac.oluMu(r) || Sis.gizliMi(k.takim, r)) continue;
				if (enYakin == null || r.distanceTo(b) < enYakin.distanceTo(b)) enYakin = r;
				if (r.distanceTo(b) - r.getBbWidth() / 2 <= menzil + 1) menzilde.add(r);
			}
			if (h instanceof ServerPlayer hp) {
				k.sampiyonHedefOrnek++;
				if (menzilde.size() >= 2) {
					k.secenekli++;
					ServerPlayer zayif = null;
					boolean tasiyiciVar = false;
					for (ServerPlayer r : menzilde) {
						if (zayif == null || r.getHealth() / r.getMaxHealth() < zayif.getHealth() / zayif.getMaxHealth()) zayif = r;
						String tr = turOf(r);
						if (tr.equals("nisanci") || tr.equals("buyucu")) tasiyiciVar = true;
					}
					if (zayif == hp) k.enZayifSecildi++;
					String ht = turOf(hp);
					if (ht.equals("nisanci") || ht.equals("buyucu")) k.tasiyiciSecildi++;
					else if (ht.equals("tank") && tasiyiciVar) k.tankSecildiTasiyiciVarken++;
				}
			} else {
				for (ServerPlayer r : menzilde) {
					boolean kuleAlti = false;
					for (VadiYapisi y : Yapilar.hepsi()) {
						if (y instanceof Kule ku && ku.isAlive() && ku.getTeam() != null && !k.takim.equals(ku.getTeam().getName()) && ku.sekilIcinde(r.getX(), r.getZ(), 1)) kuleAlti = true;
					}
					if (!kuleAlti && r.getHealth() / r.getMaxHealth() < 0.25 && b.getHealth() / b.getMaxHealth() > 0.4) {
						k.kacanOldurme++;
						break;
					}
				}
			}
			// Ulti hazır + rakip yakın
			if (ps != null && ps.statlar != null && ps.statlar.derece[3] > 0 && ps.sayaclar[3] == 0 && enYakin != null && enYakin.distanceTo(b) < 10) k.ultiHazirRakipYakin++;
			if (enYakin != null) k.enYakinRakipToplam += Math.min(60, enYakin.distanceTo(b));
			// Takılma: 10 sn'de 1 bloktan az yer değiştirmiş ve hedef noktası uzakta
			System.arraycopy(k.gecmis, 1, k.gecmis, 0, k.gecmis.length - 1);
			k.gecmis[k.gecmis.length - 1] = b.position();
			Vec3 hedefNokta = z.hedefNokta();
			double durma = z.durma();
			boolean sikisik = false;
			if (k.gecmis[0] != null && hedefNokta != null && !uste && !GeriCagir.kanalda(b) && !Dukkan.dukkanda(b)) {
				double max = 0;
				for (Vec3 p : k.gecmis) if (p != null) max = Math.max(max, yatay(p, k.gecmis[0]));
				sikisik = max < 1.0 && yatay(b.position(), hedefNokta) > durma + 2;
			}
			// Yürümek isterken takılma: penceredeki bütün örneklerde hedef uzaktaydı
			System.arraycopy(k.istiyor, 1, k.istiyor, 0, k.istiyor.length - 1);
			k.istiyor[k.istiyor.length - 1] = hedefNokta != null && yatay(b.position(), hedefNokta) > durma + 2 && !uste
					&& !GeriCagir.kanalda(b) && !Dukkan.dukkanda(b);
			boolean hepIstedi = true;
			for (boolean x : k.istiyor) hepIstedi &= x;
			boolean ySikisik = sikisik && hepIstedi;
			if (ySikisik) {
				k.yTakilmaOrnek++;
				if (!k.ySikisik) {
					k.yTakilma++;
					k.yTakilmaYerleri.add(f1(zaman / 1200.0) + "dk " + (int) b.getX() + "," + (int) b.getY() + "," + (int) b.getZ() + " durum=" + d
							+ " hedef=" + (int) hedefNokta.x + "," + (int) hedefNokta.z + " sayaç=" + b.zeka().takilma());
				}
			}
			k.ySikisik = ySikisik;
			if (sikisik) {
				k.sikismaOrnek++;
				if (!k.sikisik) {
					k.sikisma++;
					String yer = (int) b.getX() + "," + (int) b.getY() + "," + (int) b.getZ() + " durum=" + d + " hedef=" + (int) hedefNokta.x + "," + (int) hedefNokta.z;
					k.sikismaYerleri.add(f1(zaman / 1200.0) + "dk " + yer);
					if (o.foto < 3 && o.fotoIstek == null) o.fotoIstek = "takilma-" + k.ad + "|" + b.getX() + "|" + b.getY() + "|" + b.getZ();
				}
			}
			k.sikisik = sikisik;
		}

		// --- Son vuruş fırsatları: koridorcunun 12 blok yakınında ölen rakip minyon ---
		Map<UUID, Minyon> canli = new HashMap<>();
		for (Minyon m : Minyonlar.canli()) if (m.isAlive()) canli.put(m.getUUID(), m);
		for (var e : new ArrayList<>(o.minyonUzaklik.entrySet())) {
			if (canli.containsKey(e.getKey())) continue;
			String sahip = o.minyonSahip.remove(e.getKey());
			o.minyonUzaklik.remove(e.getKey());
			if (sahip != null && e.getValue()[0] < 12) {
				for (BotKayit k : o.botlar.values()) if (k.ad.equals(sahip)) k.csFirsat++;
			}
		}
		for (Minyon m : canli.values()) {
			String rakipTakim = Takimlar.MAVI.equals(m.takim()) ? Takimlar.KIRMIZI : Takimlar.MAVI;
			Bot koridorcu = null;
			for (Bot b : botlar) {
				BotKayit k = o.botlar.get(b.getUUID());
				if (k == null || !k.takim.equals(rakipTakim) || k.rol.equals("destek") || k.rol.equals("orman") || !koridorOf(k.rol).equals(m.koridor)) continue;
				koridorcu = b;
			}
			if (koridorcu == null) continue;
			double uz = Mac.oluMu(koridorcu) ? 999 : koridorcu.distanceTo(m);
			o.minyonUzaklik.put(m.getUUID(), new double[] {uz});
			o.minyonSahip.put(m.getUUID(), koridorcu.getScoreboardName());
		}

		// --- Orman kampları ---
		for (Orman.Kamp kamp : Orman.kamplar()) {
			String anahtar = kamp.tur + "@" + (int) kamp.merkez.x + "," + (int) kamp.merkez.z;
			boolean c = false;
			for (OrmanCanavari m : kamp.uyeler()) if (m.isAlive()) c = true;
			Vec3 mavi = n.us(Takimlar.MAVI).konum(), kirmizi = n.us(Takimlar.KIRMIZI).konum();
			String yan = yatay(kamp.merkez, mavi) <= yatay(kamp.merkez, kirmizi) ? Takimlar.MAVI : Takimlar.KIRMIZI;
			if (c) {
				boolean yakinda = false;
				for (Bot b : botlar) if (!Mac.oluMu(b) && yatay(b.position(), kamp.merkez) < 8) yakinda = true;
				if (yakinda) o.kampMuharebe.putIfAbsent(anahtar, zaman);
				else if (o.kampMuharebe.containsKey(anahtar) && zaman - o.kampMuharebe.get(anahtar) > 20 * 60) o.kampMuharebe.remove(anahtar);
			}
			Boolean once = o.kampCanli.get(anahtar);
			if (once != null && once && !c) {
				Integer bas = o.kampMuharebe.remove(anahtar);
				String kesen = "-";
				double enD = 1e9;
				for (Bot b : botlar) {
					double dd = yatay(b.position(), kamp.merkez);
					if (!Mac.oluMu(b) && dd < enD) {
						enD = dd;
						BotKayit k = o.botlar.get(b.getUUID());
						kesen = k == null ? b.getScoreboardName() : k.ad + "(" + k.takim + "/" + k.rol + ")";
					}
				}
				o.kampKesim.add(f1(zaman / 1200.0) + "dk " + kamp.tur + " [" + yan + " yarısı] kesen=" + kesen
						+ " süre=" + (bas == null ? "?" : f1((zaman - bas) / 20.0) + "sn"));
				var set = o.kesilenKamplar.computeIfAbsent(yan, x -> new java.util.HashSet<>());
				set.add(anahtar);
				int kendi = 0;
				for (Orman.Kamp kk : Orman.kamplar()) {
					String ky = yatay(kk.merkez, mavi) <= yatay(kk.merkez, kirmizi) ? Takimlar.MAVI : Takimlar.KIRMIZI;
					if (ky.equals(yan)) kendi++;
				}
				if (set.size() >= kendi && !o.ilkTur.containsKey(yan)) o.ilkTur.put(yan, zaman);
			}
			o.kampCanli.put(anahtar, c);
		}

		// --- Epik canavarlar ---
		EpikCanavar[] ep = {Epikler.ejder(), Epikler.baron()};
		for (int i = 0; i < 2; i++) {
			EpikCanavar e = ep[i];
			EpikCanavar once = i == 0 ? o.ejder : o.baron;
			if (once != null && (once != e || !once.isAlive())) {
				LivingEntity v = once.getLastHurtByMob();
				String kim = v instanceof ServerPlayer p ? Takimlar.takimi(p) + "/" + p.getScoreboardName() : v == null ? "-" : v.getType().toShortString();
				o.epikOlum.add(f1(zaman / 1200.0) + "dk " + once.tur() + " öldü/kayboldu, son vuran=" + kim);
				once = null;
			}
			if (e != null && e.isAlive()) {
				once = e;
				boolean yakin = false, vurulan = false;
				for (Bot b : botlar) {
					if (Mac.oluMu(b)) continue;
					if (b.distanceTo(e) < 15) yakin = true;
					if (b.zeka().saldiriHedefi() == e) vurulan = true;
				}
				if (i == 0) {
					o.ejderCanli++;
					if (yakin) o.ejderYakin++;
					if (vurulan) o.ejderVurulan++;
				} else {
					o.baronCanli++;
					if (yakin) o.baronYakin++;
					if (vurulan) o.baronVurulan++;
				}
			} else once = null;
			if (i == 0) o.ejder = once;
			else o.baron = once;
		}

		// --- Takım savaşı: bir şampiyonun 12 blok içinde iki takımdan da en az 2 canlı ---
		Bot merkez = null;
		int enCok = 0;
		for (Bot b : botlar) {
			if (Mac.oluMu(b)) continue;
			int mv = 0, kr = 0;
			for (Bot r : botlar) {
				if (Mac.oluMu(r) || r.distanceTo(b) > 12) continue;
				if (Takimlar.MAVI.equals(Takimlar.takimi(r))) mv++;
				else kr++;
			}
			if (mv >= 2 && kr >= 2 && mv + kr > enCok) {
				enCok = mv + kr;
				merkez = b;
			}
		}
		if (merkez != null) {
			o.savassizSure = 0;
			Savas s = o.aktifSavas;
			if (s == null) {
				s = new Savas();
				s.bas = zaman;
				o.aktifSavas = s;
				o.savaslar.add(s);
				if (o.foto < 5 && o.fotoIstek == null) o.fotoIstek = "savas-" + o.savaslar.size() + "|" + merkez.getX() + "|" + merkez.getY() + "|" + merkez.getZ();
			}
			s.son = zaman;
			int mv = 0, kr = 0, mvT = 0, krT = 0, mvY = 0, krY = 0;
			for (Bot r : botlar) {
				boolean m = Takimlar.MAVI.equals(Takimlar.takimi(r));
				if (Mac.oluMu(r)) continue;
				if (m) mvT++;
				else krT++;
				double dd = r.distanceTo(merkez);
				if (dd <= 12) {
					if (m) mv++;
					else kr++;
				}
				if (dd <= 30) {
					if (m) mvY++;
					else krY++;
				}
				LivingEntity h = r.zeka().saldiriHedefi();
				if (h instanceof ServerPlayer hp && dd <= 20) {
					if (m) {
						s.maviHedef.add(hp.getUUID());
						s.maviHedefOrnek++;
					} else {
						s.kirmiziHedef.add(hp.getUUID());
						s.kirmiziHedefOrnek++;
					}
				}
			}
			if (mv + kr >= s.mavi + s.kirmizi) {
				s.mavi = mv;
				s.kirmizi = kr;
				s.maviToplam = mvT;
				s.kirmiziToplam = krT;
				s.maviYakin = mvY;
				s.kirmiziYakin = krY;
				s.yer = merkez.position();
			}
		} else if (o.aktifSavas != null && (o.savassizSure += 10) > 200) {
			o.aktifSavas = null;
		}
		// --- Yapı olayları ve nexus ---
		Map<String, Boolean> simdiCanli = new TreeMap<>();
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y.isAlive()) simdiCanli.put(y.takim() + " " + (y.koridor == null ? "us" : y.koridor) + " " + y.tur().id + " @" + (int) y.getX() + "," + (int) y.getZ(), true);
		}
		for (String k : simdiCanli.keySet()) if (o.yapiCanli.put(k, true) == Boolean.FALSE) o.yapiOlay.add(f1(zaman / 1200.0) + "dk DOĞDU " + k);
		for (var e : o.yapiCanli.entrySet()) {
			if (e.getValue() && !simdiCanli.containsKey(e.getKey())) {
				e.setValue(false);
				o.yapiOlay.add(f1(zaman / 1200.0) + "dk yıkıldı " + e.getKey());
			}
		}
		for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			Nexus x = Mac.nexus(t);
			if (x == null) continue;
			if (Yapilar.nexusAcik(t) && o.nexusAcildi.putIfAbsent(t, zaman) == null) o.yapiOlay.add(f1(zaman / 1200.0) + "dk " + t + " NEXUS AÇILDI");
			if (x.getHealth() < x.getMaxHealth() && o.nexusIlkHasar.putIfAbsent(t, zaman) == null) o.yapiOlay.add(f1(zaman / 1200.0) + "dk " + t + " nexus ilk hasar");
		}
		for (Bot b : botlar) {
			BotKayit k = o.botlar.get(b.getUUID());
			if (k != null && !Mac.oluMu(b) && b.zeka().saldiriHedefi() instanceof Nexus) o.nexusVuran.merge(k.takim + "/" + k.rol + " " + k.ad + "(" + k.sampiyon + ")", 1, Integer::sum);
		}
		// --- Üs tehdidi (İ7): kendi üs yapısını hedef alan rakip minyon / ona vuran rakip bot; 25 blokta savunan dost bot ---
		for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			UsTehdidi ut = o.usTehdidi.computeIfAbsent(t, x -> new UsTehdidi());
			boolean tehdit = false, minyonTehdidi = false, savunan = false;
			String neresi = "";
			for (MacYapisi y : Yapilar.macYapilari()) {
				LivingEntity v = y.varlik();
				if (!v.isAlive() || !t.equals(y.takim())) continue;
				if (v instanceof VadiYapisi vy && (vy.tur() == VadiYapisi.Tur.DIS || vy.tur() == VadiYapisi.Tur.IC)) continue;
				int minyon = 0, sampiyon = 0;
				for (Minyon m : Minyonlar.canli()) if (m.isAlive() && !t.equals(m.takim()) && m.hedef() == v) minyon++;
				for (Bot r : botlar) if (!t.equals(Takimlar.takimi(r)) && !Mac.oluMu(r) && r.zeka().saldiriHedefi() == v) sampiyon++;
				if (minyon + sampiyon == 0) continue;
				tehdit = true;
				minyonTehdidi |= minyon > 0;
				neresi = (y.koridor() == null ? "us" : y.koridor()) + "/" + (v instanceof VadiYapisi vy ? vy.tur().id : "nexus") + " minyon=" + minyon + " şampiyon=" + sampiyon;
				for (Bot b : botlar) if (t.equals(Takimlar.takimi(b)) && !Mac.oluMu(b) && yatay(b.position(), v.position()) < 25) savunan = true;
			}
			if (tehdit) {
				ut.ornek++;
				if (savunan) ut.savunanli++;
				if (minyonTehdidi) {
					ut.minyonOrnek++;
					if (savunan) ut.minyonSavunanli++;
				}
				if (!ut.olayAcik) {
					ut.olayAcik = true;
					ut.olaySavunuldu = false;
					ut.olayBas = zaman;
					ut.olay++;
					ut.olaylar.add(f1(zaman / 1200.0) + "dk " + neresi);
				}
				ut.olaySonu = zaman;
				if (savunan && !ut.olaySavunuldu) {
					ut.olaySavunuldu = true;
					ut.savunulanOlay++;
					ut.tepki.add((zaman - ut.olayBas) / 20.0);
				}
			} else if (ut.olayAcik && zaman - ut.olaySonu > 200) {
				ut.olayAcik = false;
				ut.olaylar.add("    → " + f1((ut.olaySonu - ut.olayBas) / 20.0) + " sn, " + (ut.olaySavunuldu ? "savunuldu (" + f1(ut.tepki.getLast()) + " sn)" : "SAVUNAN YOK"));
			}
		}

		// --- Dakika başı: CS/altın/seviye/KDA, dalga konumu, ayakta yapılar ---
		int dk = zaman / 1200;
		if (dk != o.sonDakika) {
			o.sonDakika = dk;
			double[] svy = new double[4];
			for (Bot b : botlar) {
				Mac.Istatistik s = Mac.istatistik(b);
				if (s == null) continue;
				int i = Takimlar.MAVI.equals(Takimlar.takimi(b)) ? 0 : 1;
				svy[i] += s.seviye;
				svy[i + 2]++;
			}
			o.seviyeler.add(new double[] {dk, svy[0] / Math.max(1, svy[2]), svy[1] / Math.max(1, svy[3])});
			for (Bot b : botlar) {
				BotKayit k = o.botlar.get(b.getUUID());
				Mac.Istatistik s = Mac.istatistik(b);
				if (k == null || s == null) continue;
				k.dakika.add(dk + ":" + s.minyon + "/" + s.seviye + "/" + (s.altin + esyaDegeri(s)) + "/" + s.oldurme + "-" + s.olum + "-" + s.asist);
			}
			StringBuilder sb = new StringBuilder(dk + "dk");
			for (String kor : new String[] {"ust", "orta", "alt"}) {
				List<Vec3> yol = n.koridor(kor);
				double maviOn = -1, kirmiziOn = 1e9, uz = 0;
				for (Minyon m : Minyonlar.canli()) {
					if (!m.isAlive() || !kor.equals(m.koridor)) continue;
					double[] kk = koridorKonum(yol, m.position());
					uz = kk[2];
					if (Takimlar.MAVI.equals(m.takim())) maviOn = Math.max(maviOn, kk[1]);
					else kirmiziOn = Math.min(kirmiziOn, kk[1]);
				}
				if (uz == 0) uz = koridorKonum(yol, yol.getFirst())[2];
				sb.append(' ').append(kor).append('=');
				if (maviOn >= 0 && kirmiziOn < 1e9) sb.append(f((maviOn + kirmiziOn) / 2 / uz));
				else if (maviOn >= 0) sb.append("M>").append(f(maviOn / uz));
				else if (kirmiziOn < 1e9) sb.append("K<").append(f(kirmiziOn / uz));
				else sb.append('-');
			}
			o.dalga.add(sb.toString());
			int mk = 0, kk = 0, mi = 0, ki = 0;
			for (VadiYapisi y : Yapilar.hepsi()) {
				if (!y.isAlive() || y.getTeam() == null) continue;
				boolean mavi = Takimlar.MAVI.equals(y.getTeam().getName());
				if (y instanceof Kule) {
					if (mavi) mk++;
					else kk++;
				} else if (mavi) mi++;
				else ki++;
			}
			Nexus mn = Mac.nexus(Takimlar.MAVI), kn = Mac.nexus(Takimlar.KIRMIZI);
			o.yapilar.add(dk + "dk kule mavi/kırmızı=" + mk + "/" + kk + " inhibitör=" + mi + "/" + ki
					+ " nexus canı=" + (mn == null ? "-" : String.valueOf((int) mn.getHealth())) + "/" + (kn == null ? "-" : String.valueOf((int) kn.getHealth()))
					+ " skor=" + Mac.skor(Takimlar.MAVI) + "-" + Mac.skor(Takimlar.KIRMIZI));
			o.grup.add(dk + "dk mavi " + grupOzeti(Takimlar.MAVI) + " | kırmızı " + grupOzeti(Takimlar.KIRMIZI));
		}
	}

	/** Takım beyninin durumu: evre ve grup kuşatmasının hedefi. */
	private static String grupOzeti(String takim) {
		BotTakim t = BotTakim.get(takim);
		LivingEntity h = t.grupHedef();
		String hedef = h == null ? "-" : h instanceof Nexus ? "NEXUS" : h instanceof VadiYapisi y ? (y.koridor == null ? "us" : y.koridor) + "/" + y.tur().id : "?";
		return t.evre() + " hedef=" + hedef;
	}

	private static String turOf(ServerPlayer p) {
		String id = p.getAttached(Sampiyonlar.SECILI_SAMPIYON);
		Champion c = id == null ? null : ChampionRegistry.get(id);
		return c == null ? "?" : tur(c);
	}

	// ----------------------------------------------------------------------------------------------------------
	// Test akışı
	// ----------------------------------------------------------------------------------------------------------

	private TestDedicatedServerContext sv;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		this.c = context;
		try {
			turM = Botlar.class.getDeclaredMethod("tur", Champion.class);
			turM.setAccessible(true);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		if (!kayitli) {
			kayitli = true;
			ServerTickEvents.END_SERVER_TICK.register(BotOlcumTest::tick);
		}
		Properties ayar = new Properties();
		ayar.setProperty("server-port", port(25597));
		ayar.setProperty("level-name", "sampiyonlar_test_bot_olcum");
		try (TestDedicatedServerContext s = context.worldBuilder().createServer(ayar);
				TestDedicatedServerConnection baglanti = s.connect()) {
			sv = s;
			baglanti.waitForChunksRender();
			s.runCommand("vadi kur onay");
			int bekle = 0;
			while (s.computeOnServer(x -> VadiHaritasi.kuruluyor()) && bekle < 20 * 120) {
				c.waitTicks(10);
				bekle += 10;
			}
			s.runOnServer(x -> {
				VadiNoktalari.unut();
				Minyonlar.dalgalarKapali = false;
				Dukkan.pasifAltinKapali = false;
				for (ServerPlayer p : x.getPlayerList().getPlayers()) if (!(p instanceof Bot)) p.setGameMode(GameType.SPECTATOR);
			});
			s.runCommand("gamerule advance_time false");
			s.runCommand("time set noon");

			// İstemci testinde sunucu istemci karesine kilitli: vanilya 10 dk girişsiz kalınca (ya da simge durumunda) 10 fps'ye
			// iner → sunucu 10 tps koşar (Ar-Ge 3). Ölçüm bundan etkilenmesin.
			c.runOnClient(mc -> {
				mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
				if (mc.getWindow().isIconified()) org.lwjgl.sdl.SDLVideo.SDL_RestoreWindow(mc.getWindow().handle());
			});
			String setler = System.getProperty("sampiyonlar.botOlcum", "A,B");
			int dakikaA = Integer.getInteger("sampiyonlar.botOlcumDk", 20);
			if (setler.contains("A")) mac("A-rastgele", null, dakikaA);
			if (setler.contains("B")) mac("B-sabit", new String[][] {
					// orta, üst, alt, destek, orman (Botlar.bosRol sırası)
					{"kara_buyucu", "kanli_balta", "buz_okcusu", "yildiz_sifacisi", "kor_kesis"},
					{"tilki_buyucu", "tas_dev", "serif_nisanci", "gunes_muhafizi", "gece_avcisi"}}, Integer.getInteger("sampiyonlar.botOlcumDk", 15));
		}
	}

	private String oyuncuAdi() {
		return sv.computeOnServer(x -> {
			for (ServerPlayer p : x.getPlayerList().getPlayers()) if (!(p instanceof Bot)) return p.getScoreboardName();
			return "@p";
		});
	}

	private void mac(String ad, String[][] set, int dakika) {
		yaz("=== MAÇ " + ad + " (" + dakika + " oyun dakikası) ===");
		sv.runOnServer(x -> {
			Mac.iptal(x);
			Botlar.temizle(x);
		});
		c.waitTicks(10);
		if (set == null) sv.runCommand("vadi bot doldur");
		else {
			sv.runOnServer(x -> {
				for (int i = 0; i < 5; i++) {
					String h1 = Botlar.ekle(x, Takimlar.MAVI, set[0][i], BotZeka.Zorluk.ORTA);
					String h2 = Botlar.ekle(x, Takimlar.KIRMIZI, set[1][i], BotZeka.Zorluk.ORTA);
					if (h1 != null || h2 != null) yaz("ekle hatası: " + h1 + " / " + h2);
				}
			});
		}
		c.waitTicks(10);
		String h = sv.computeOnServer(Mac::baslat);
		if (h != null) yaz("başlatma hatası: " + h);
		int t = 0;
		while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 90) {
			c.waitTicks(20);
			t += 20;
		}
		Olcer o = new Olcer(ad);
		sv.runOnServer(x -> {
			for (Bot b : Botlar.hepsi()) {
				BotKayit k = new BotKayit();
				k.ad = b.getScoreboardName();
				k.takim = Takimlar.takimi(b);
				k.rol = b.zeka().rol();
				k.sampiyon = b.getAttached(Sampiyonlar.SECILI_SAMPIYON);
				Champion ch = k.sampiyon == null ? null : ChampionRegistry.get(k.sampiyon);
				k.tur = ch == null ? "?" : tur(ch);
				o.botlar.put(b.getUUID(), k);
			}
		});
		olcer = o;
		String oyuncu = oyuncuAdi();
		int hedef = dakika * 1200;
		sv.runCommand("tick sprint " + (hedef + 200));
		long bas = System.currentTimeMillis();
		int sonYazilan = -1;
		while (Mac.asama() == Mac.Asama.OYUN && sv.computeOnServer(x -> Mac.oyunSuresi()) < hedef
				&& System.currentTimeMillis() - bas < Integer.getInteger("sampiyonlar.botOlcumGercekDk", 14) * 60 * 1000L) {
			c.waitTicks(20);
			int zaman = sv.computeOnServer(x -> Mac.oyunSuresi());
			if (zaman / 1200 != sonYazilan) {
				sonYazilan = zaman / 1200;
				yaz(ad + " oyun " + sonYazilan + " dk, gerçek " + (System.currentTimeMillis() - bas) / 1000 + " sn");
			}
			String istek = o.fotoIstek;
			if (istek != null) {
				o.foto++;
				String[] p = istek.split("\\|");
				double x = Double.parseDouble(p[1]), y = Double.parseDouble(p[2]), z = Double.parseDouble(p[3]);
				sv.runCommand("tick sprint stop");
				sv.runCommand(String.format(Locale.ROOT, "execute in sampiyonlar:vadi run tp %s %.1f %.1f %.1f facing %.1f %.1f %.1f", oyuncu, x - 5, y + 7, z - 5, x, y, z));
				c.waitTicks(30);
				c.takeScreenshot("bot-olcum-" + ad + "-" + p[0]);
				o.fotoIstek = null;
				int kalan = hedef + 200 - sv.computeOnServer(x2 -> Mac.oyunSuresi());
				if (kalan > 0) sv.runCommand("tick sprint " + kalan);
			}
		}
		sv.runCommand("tick sprint stop");
		long sure = (System.currentTimeMillis() - bas) / 1000;
		// Kuşbakışı son ekran
		sv.runCommand("execute in sampiyonlar:vadi run tp " + oyuncu + " " + TestHaritasi.merkez(110) + " 0 90");
		c.waitTicks(40);
		c.takeScreenshot("bot-olcum-" + ad + "-son");
		olcer = null;
		String rapor = sv.computeOnServer(x -> rapor(o, x));
		rapor = "Maç " + ad + ": gerçek süre " + sure + " sn\n" + rapor;
		for (String satir : rapor.split("\n")) yaz(satir);
		try {
			Files.writeString(Path.of("bot-olcum-" + ad + ".txt"), rapor, StandardCharsets.UTF_8);
		} catch (IOException e) {
			yaz("rapor yazılamadı: " + e);
		}
		sv.runOnServer(x -> {
			Mac.iptal(x);
			Botlar.temizle(x);
		});
		c.waitTicks(20);
	}

	private static String rapor(Olcer o, MinecraftServer x) {
		StringBuilder r = new StringBuilder();
		r.append("oyun süresi ").append(f1(Mac.oyunSuresi() / 1200.0)).append(" dk, aşama=").append(Mac.asama()).append(" kazanan=").append(Mac.kazanan())
				.append(" skor ").append(Mac.skor(Takimlar.MAVI)).append('-').append(Mac.skor(Takimlar.KIRMIZI)).append('\n');
		r.append("\n## MAÇ SONU\n  ").append(o.kazanan == null ? "MAÇ BİTMEDİ (ölçüm süresi doldu), son oyun dakikası " : "maç bitti, kazanan " + o.kazanan + ", oyun dakikası ")
				.append(f1(o.sonSure / 1200.0)).append('\n');
		r.append("  nexus açıldı (takımın kendi nexusu): ");
		for (var e : o.nexusAcildi.entrySet()) r.append(e.getKey()).append('=').append(f1(e.getValue() / 1200.0)).append("dk ");
		r.append("; ilk hasar: ");
		for (var e : o.nexusIlkHasar.entrySet()) r.append(e.getKey()).append('=').append(f1(e.getValue() / 1200.0)).append("dk ");
		r.append("\n  nexusa vuran botlar (").append(o.nexusVuran.size()).append("; örnek ×0.5 sn): ").append(o.nexusVuran).append('\n');
		r.append("  yapı olayları:\n");
		for (String s : o.yapiOlay) r.append("    ").append(s).append('\n');
		r.append("  takım beyni (evre, grup hedefi):\n");
		for (String s : o.grup) r.append("    ").append(s).append('\n');
		r.append("\n## Botlar (ad takım/rol şampiyon(tür))\n");
		for (BotKayit k : o.botlar.values()) {
			double cn = Math.max(1, k.canliOrnek);
			r.append("\n### ").append(k.ad).append(' ').append(k.takim).append('/').append(k.rol).append(' ').append(k.sampiyon).append('(').append(k.tur).append(")\n");
			r.append("  canlı örnek ").append(k.canliOrnek).append("/").append(k.ornek).append(", üste %").append(f1(100 * k.usteOrnek / cn)).append('\n');
			StringBuilder dd = new StringBuilder();
			for (var e : k.durum.entrySet()) dd.append(e.getKey().isEmpty() ? "(boş)" : e.getKey()).append('=').append(f1(100 * e.getValue() / cn)).append("% ");
			r.append("  durum: ").append(dd).append('\n');
			if (!k.rol.equals("orman")) {
				int kt = k.koridorda + k.koridorDisi;
				r.append("  koridorda (üs dışı) %").append(f1(100.0 * k.koridorda / Math.max(1, kt))).append(" koridor dışı durumları ").append(k.koridorDisiDurum).append('\n');
			}
			r.append("  dakika (cs/sv/toplam altın/K-D-A): ").append(String.join(" ", k.dakika)).append('\n');
			r.append("  son vuruş fırsatı (12 blok içinde ölen rakip minyon) ").append(k.csFirsat).append('\n');
			r.append("  yetenek Q/W/E/R ").append(k.slot[0]).append('/').append(k.slot[1]).append('/').append(k.slot[2]).append('/').append(k.slot[3])
					.append(", rakip yokken ulti ").append(k.ultiRakipYok).append(", ulti hazır+rakip<10 blok örnek ").append(k.ultiHazirRakipYakin).append('\n');
			for (Bot b : Botlar.hepsi()) {
				if (!b.getScoreboardName().equals(k.ad)) continue;
				if (b.zeka().baskinDegerlendirme > 0) r.append("  baskın değerlendirme ").append(b.zeka().baskinDegerlendirme).append(", ort. puan ")
						.append(f(b.zeka().baskinPuanToplam / b.zeka().baskinDegerlendirme)).append(", en iyi ").append(f(b.zeka().baskinEnIyi))
						.append(", altınla geri çağırma ").append(b.zeka().altinDonusSayisi).append(", sihirdar büyüsü ").append(b.zeka().buyuSayisi).append('\n');
				r.append("  dosta yetenek ").append(b.zeka().dostYetenekSayisi).append(", iksir ").append(b.zeka().iksirSayisi)
						.append(", eşya etkini ").append(b.zeka().esyaSayisi).append('\n');
			}
			r.append("  takas/öldür örnek ").append(k.takasaGirdi).append(", gank örnek ").append(k.gankOrnek).append(", orman_bekle örnek ").append(k.ormanBekle)
					.append(", en yakın rakip ort. ").append(f1(k.enYakinRakipToplam / cn)).append(" blok\n");
			r.append("  hedef: şampiyona vuruş örnek ").append(k.sampiyonHedefOrnek).append(", seçenekli ").append(k.secenekli).append(" (en zayıf ").append(k.enZayifSecildi)
					.append(", taşıyıcı ").append(k.tasiyiciSecildi).append(", taşıyıcı varken tank ").append(k.tankSecildiTasiyiciVarken).append(")")
					.append(", menzilde %25 altı rakip varken başka hedef ").append(k.kacanOldurme).append('\n');
			r.append("  kule: hedefi oldu ").append(k.kuleHedef).append(" örnek (×0.5 sn), dost minyonsuz menzilde ").append(k.kuleDalis).append(", minyonsuz kuleye vurdu ").append(k.minyonsuzKuleVurus).append('\n');
			r.append("  kaçış ").append(k.kacis).append(" (başlangıç canları ").append(k.kacisCan.stream().map(BotOlcumTest::f).toList()).append("), kaçarken ölüm ").append(k.kacarkenOlum)
					.append(", ölüm ").append(k.olum).append('\n');
			for (String s : k.olumler) r.append("    ölüm ").append(s).append('\n');
			r.append("  baskın ").append(k.baskin).append(" (başarılı: öldürme/asist ").append(k.baskinKA).append(", Sıçrama harcattı ").append(k.baskinFlash)
					.append("); geri çağırma ").append(k.geriCagirma).append(", başlarken ort. altın ")
					.append(k.geriCagirma == 0 ? "-" : String.valueOf(k.geriCagirmaAltin / k.geriCagirma)).append(", elde en çok altın ").append(k.enCokAltin).append('\n');
			r.append("  takılma (kaba ölçüt: 10 sn yerinde + hedef uzak; vururken durup yeni hedefe geçiş de sayılır) ").append(k.sikisma).append(" kez, ").append(f1(k.sikismaOrnek / 2.0)).append(" sn; ışınlanma (takılma kurtarma) ").append(k.isinlanma).append('\n');
			for (String s : k.sikismaYerleri) r.append("    takıldı ").append(s).append('\n');
			r.append("  yürümek isterken takılma ").append(k.yTakilma).append(" kez, ").append(f1(k.yTakilmaOrnek / 2.0))
					.append(" sn; gerçek kurtarma ışınlanması ").append(k.kurtarma).append(", kapatılan ağ düğümü ").append(k.dugumKapatma).append('\n');
			for (String s : k.yTakilmaYerleri) r.append("    yürürken takıldı ").append(s).append('\n');
			for (String s : k.kurtarmaYerleri) r.append("    kurtarma ").append(s).append('\n');
			for (String s : k.dugumYerleri) r.append("    düğüm kapandı ").append(s).append('\n');
		}
		// Özet (önce/sonra tablosu için)
		int bk = 0, bb = 0, gc = 0, gca = 0, tk = 0, otk = 0, enAltin = 0, okGc = 0, okGca = 0, oyt = 0, kyt = 0, okr = 0, kkr = 0;
		for (BotKayit k : o.botlar.values()) {
			gc += k.geriCagirma;
			gca += k.geriCagirmaAltin;
			enAltin = Math.max(enAltin, k.enCokAltin);
			if (k.rol.equals("orman")) {
				bk += k.baskin;
				bb += k.baskinKA + k.baskinFlash;
				otk += k.sikisma;
				oyt += k.yTakilma;
				okr += k.kurtarma;
				okGc += k.geriCagirma;
				okGca += k.geriCagirmaAltin;
			} else {
				tk += k.sikisma;
				kyt += k.yTakilma;
				kkr += k.kurtarma;
			}
		}
		r.append("\n## ÖZET\n  ormancı baskın ").append(bk).append(", başarılı ").append(bb)
				.append("; ormancı takılma ").append(otk).append(", koridorcu takılma ").append(tk)
				.append(" (yürümek isterken ormancı/koridorcu ").append(oyt).append('/').append(kyt)
				.append(", gerçek kurtarma ışınlanması ").append(okr).append('/').append(kkr).append(')')
				.append("; geri çağırma ").append(gc).append(" ort. altın ").append(gc == 0 ? "-" : String.valueOf(gca / gc))
				.append(" (ormancı ").append(okGc).append(" ort. ").append(okGc == 0 ? "-" : String.valueOf(okGca / okGc)).append(")")
				.append("; elde en çok altın ").append(enAltin).append("; ilk tur ");
		for (var e : o.ilkTur.entrySet()) r.append(e.getKey()).append('=').append(f1(e.getValue() / 20.0)).append("sn ");
		r.append('\n');
		// İ7: savunma ve hayatta kalma (önce/sonra tablosu)
		int[] olum = new int[2], bot = new int[2], kuleAlti = new int[2], kacarken = new int[2], dusukCan = new int[2], kuleHedefi = new int[2];
		for (BotKayit k : o.botlar.values()) {
			int i = Takimlar.MAVI.equals(k.takim) ? 0 : 1;
			olum[i] += k.olum;
			bot[i]++;
			kuleAlti[i] += k.kuleAltiOlum;
			kacarken[i] += k.kacarkenOlum;
			dusukCan[i] += k.dusukCanOrnek;
			kuleHedefi[i] += k.kuleHedef;
		}
		double dk = Math.max(1, o.sonSure) / 1200.0;
		int toplamBot = Math.max(1, bot[0] + bot[1]);
		r.append("\n## İ7 ÖZET (savunma ve hayatta kalma)\n");
		r.append("  süre ").append(f1(dk)).append(" dk; bot ölümü M/K=").append(olum[0]).append('/').append(olum[1])
				.append(", bot başına ").append(f((olum[0] + olum[1]) / (double) toplamBot))
				.append(" (20 dk'ya oranla ").append(f((olum[0] + olum[1]) / (double) toplamBot * 20 / dk)).append(")\n");
		r.append("  rakip kulesi altında ölüm M/K=").append(kuleAlti[0]).append('/').append(kuleAlti[1])
				.append(", kaçarken ölüm M/K=").append(kacarken[0]).append('/').append(kacarken[1])
				.append(", canı %30 altında kaçmadan rakip yanında örnek M/K=").append(dusukCan[0]).append('/').append(dusukCan[1])
				.append(", kule hedefi oldu örnek M/K=").append(kuleHedefi[0]).append('/').append(kuleHedefi[1]).append('\n');
		double enFark = 0, sonFark = 0;
		for (double[] sv : o.seviyeler) {
			enFark = Math.max(enFark, Math.abs(sv[1] - sv[2]));
			sonFark = Math.abs(sv[1] - sv[2]);
		}
		double[] son = o.seviyeler.isEmpty() ? new double[] {0, 0, 0} : o.seviyeler.getLast();
		r.append("  ortalama seviye (son dakika ").append((int) son[0]).append(") M/K=").append(f1(son[1])).append('/').append(f1(son[2]))
				.append(", fark son ").append(f(sonFark)).append(" en çok ").append(f(enFark)).append('\n');
		for (var e : o.usTehdidi.entrySet()) {
			UsTehdidi ut = e.getValue();
			double ort = 0;
			for (double d : ut.tepki) ort += d;
			r.append("  üs tehdidi ").append(e.getKey()).append(": olay ").append(ut.olay).append(", savunulan ").append(ut.savunulanOlay)
					.append(", ort. tepki ").append(ut.tepki.isEmpty() ? "-" : f1(ort / ut.tepki.size()) + " sn")
					.append("; tehditli örnek ").append(ut.ornek).append(" (savunanlı %").append(f1(100.0 * ut.savunanli / Math.max(1, ut.ornek)))
					.append("), dalga tehdidi örnek ").append(ut.minyonOrnek).append(" (savunanlı %").append(f1(100.0 * ut.minyonSavunanli / Math.max(1, ut.minyonOrnek))).append(")\n");
			for (String sa : ut.olaylar) r.append("    ").append(sa).append('\n');
			if (ut.olayAcik) r.append("        → (ölçüm bitti, sürüyor) ").append(ut.olaySavunuldu ? "savunuldu" : "SAVUNAN YOK").append('\n');
		}
		r.append("\n## Orman kampları (kesim sırası)\n");
		for (String s : o.kampKesim) r.append("  ").append(s).append('\n');
		r.append("  ilk tam tur (kendi yarısındaki bütün kamplar): ");
		for (var e : o.ilkTur.entrySet()) r.append(e.getKey()).append('=').append(f1(e.getValue() / 20.0)).append("sn ");
		r.append('\n');
		for (Bot b : Botlar.hepsi()) if (b.zeka().rol().equals("orman")) r.append("  ").append(b.getScoreboardName()).append(" Çarpma ").append(b.zeka().carpmaSayisi).append('\n');
		r.append("\n## Epik\n  ejder canlı örnek ").append(o.ejderCanli).append(", yanında bot ").append(o.ejderYakin).append(", vurulan ").append(o.ejderVurulan)
				.append("; baron canlı ").append(o.baronCanli).append(", yanında ").append(o.baronYakin).append(", vurulan ").append(o.baronVurulan).append('\n');
		for (String s : o.epikOlum) r.append("  ").append(s).append('\n');
		r.append("\n## Takım savaşları (12 blokta iki takımdan ≥2)\n  sayı ").append(o.savaslar.size()).append('\n');
		for (Savas s : o.savaslar) {
			r.append("  ").append(f1(s.bas / 1200.0)).append("dk ").append(f1((s.son - s.bas) / 20.0)).append("sn yer=")
					.append(s.yer == null ? "-" : (int) s.yer.x + "," + (int) s.yer.z)
					.append(" en kalabalık anda 12 blokta M/K=").append(s.mavi).append('/').append(s.kirmizi)
					.append(" 30 blokta=").append(s.maviYakin).append('/').append(s.kirmiziYakin)
					.append(" canlı=").append(s.maviToplam).append('/').append(s.kirmiziToplam)
					.append(" ulti=").append(s.ulti).append(" ölüm M/K=").append(s.maviOlum).append('/').append(s.kirmiziOlum)
					.append(" farklı hedef M/K=").append(s.maviHedef.size()).append('/').append(s.kirmiziHedef.size()).append('\n');
		}
		r.append("\n## Dalga buluşma noktası (0 = mavi nexus, 1 = kırmızı nexus)\n");
		for (String s : o.dalga) r.append("  ").append(s).append('\n');
		r.append("\n## Yapılar\n");
		for (String s : o.yapilar) r.append("  ").append(s).append('\n');
		return r.toString();
	}
}
