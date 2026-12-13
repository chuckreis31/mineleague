package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.AramBuyuleri;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.BotZeka;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.GeriCagir;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacModu;
import com.kuzencraft.sampiyonlar.mac.Oneriler;
import com.kuzencraft.sampiyonlar.mac.SaglikPaketleri;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * ARAM'a özel bot davranışları (Ar-Ge 26 §6; {@code mac/BotAram}, eşikler {@code botlar.json → aram}). ARAM gri kutusunda
 * 1 mavi bot (kararları kendisi verir) + 1 kırmızı bot (elle sürülür: yerinde durur, her ölçümde canı doldurulur), dalgalar
 * kapalı. Her davranış için ölçüm ve karşı ölçüm:
 * <ol>
 * <li>Büyü: iki bot da Sıçrama + Tuttur alır; ARAM'da seçilemeyen (Işınlanma, Çarpma) yok.</li>
 * <li>Sağlık paketi: %30 canlı bot 12 bloktaki hazır pakete gider ve alır / tam canlı gitmez / yolda rakip varsa gitmez /
 * rakip kulesinin menzilindeki konuma gitmez, kendi tarafındakine gider (karar sorgusu).</li>
 * <li>Tuttur: tam canlı bot 8 bloktaki rakibe atar ve işaretliye atılır / canı azken atılmaz / hedef rakip kulesi altındaysa
 * atılmaz / hedefin yanında sayıca azsa atılmaz (karar sorgusu).</li>
 * <li>Alışveriş: üsten çıkmış bot 5000 altınla alışveriş için dönmez (geri çağırma yok, alım yok); ölünce alışveriş yapar;
 * ARAM'da orman/totem eşyası almaz, klasikte bu süzgeç yok.</li>
 * <li>Üsse dönüş: ARAM'da az canlı, tehlikesiz bot geri çağırmaz; aynı sahne klasik kuralla (etkin mod KLASİK) geri çağırır.</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class AramBotDavranisTest extends AramTabani {
	/** Mavi dış paketin 12 blok gerisi (kendi tarafı, dükkân alanı dışı): paket ve alışveriş ölçümlerinin başlangıcı. */
	private Vec3 maviBas;
	private static String f(double d) {
		return String.format(Locale.ROOT, "%.2f", d);
	}

	private static Bot bot(String takim) {
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) return b;
		return null;
	}

	private static Bot mavi() {
		return bot(Takimlar.MAVI);
	}

	private static Bot kirmizi() {
		return bot(Takimlar.KIRMIZI);
	}

	/** Oyuncuyu {@code v}'nin yatay konumunda zemine koyar. */
	private static void koy(MinecraftServer sv, ServerPlayer p, Vec3 v) {
		ServerLevel l = VadiNoktalari.seviye(sv);
		double y = VadiNoktalari.yukseklik(l, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(v.x), (int) Math.floor(v.z));
		p.teleportTo(l, v.x, y, v.z, Set.of(), p.getYRot(), 0, true);
	}

	private static Vec3 us(MinecraftServer sv, String takim) {
		VadiNoktalari.Us u = VadiNoktalari.get(sv).us(takim);
		return new Vec3(u.x, u.y, u.z);
	}

	/** Yatay birim yön {@code a → b}. */
	private static Vec3 yon(Vec3 a, Vec3 b) {
		return new Vec3(b.x - a.x, 0, b.z - a.z).normalize();
	}

	/** İki üssün ortası (kule menzilleri dışında). */
	private static Vec3 orta(MinecraftServer sv) {
		Vec3 a = us(sv, Takimlar.MAVI), b = us(sv, Takimlar.KIRMIZI);
		return new Vec3((a.x + b.x) / 2, 0, (a.z + b.z) / 2);
	}

	private static Kule kirmiziDisKule() {
		for (VadiYapisi y : Yapilar.hepsi()) if (y instanceof Kule k && k.isAlive() && Takimlar.KIRMIZI.equals(y.takim()) && y.tur() == VadiYapisi.Tur.DIS) return k;
		return null;
	}

	/** Kırmızı dış kuleden mavi üsse doğru, kulenin menzilinden ilk çıkılan uzaklık (blok). */
	private static double kuleMenzilSonu(MinecraftServer sv, Kule k) {
		Vec3 d = yon(k.position(), us(sv, Takimlar.MAVI));
		for (int i = 1; i < 60; i++) {
			Vec3 p = k.position().add(d.scale(i));
			if (!k.sekilIcinde(p.x, p.z, 1)) return i;
		}
		return 60;
	}

	/** İzleme sonucu: mavi botun görülen durumları ve karar gerekçeleri. */
	private record Iz(Set<String> durumlar, Set<String> paket, Set<String> karTopu, boolean geriCagirdi, boolean hedefe, Set<String> sorgu) {
		String ozet() {
			return "durum=" + durumlar + " paket=" + paket + " tuttur=" + karTopu + (geriCagirdi ? " geri_cagirdi" : "")
					+ (hedefe ? " izlenen_pakete_yurudu" : "") + (sorgu.isEmpty() ? "" : " sorgu=" + sorgu);
		}
	}

	private Iz izle(int tick, Predicate<MinecraftServer> bitti) {
		return izle(tick, bitti, null);
	}

	/** {@code tick} boyunca (ya da {@code bitti} sağlanana dek) 5 tick'te bir mavi botu izler; kırmızı botun canını doldurur. */
	/** @param paket izlenen paket konumu (null = yok): bot oraya yürüdü mü, o pakete karar sorgusu ne diyor */
	private Iz izle(int tick, Predicate<MinecraftServer> bitti, Vec3 paket) {
		Set<String> d = new LinkedHashSet<>(), p = new LinkedHashSet<>(), t = new LinkedHashSet<>(), sorgu = new LinkedHashSet<>();
		boolean[] gc = {false, false};
		for (int i = 0; i < tick; i += 5) {
			c.waitTicks(5);
			boolean son = s.computeOnServer(sv -> {
				Bot m = mavi(), k = kirmizi();
				if (k != null && k.isAlive() && !Mac.oluMu(k)) k.setHealth(k.getMaxHealth());
				if (m != null) {
					d.add(m.zeka().durum);
					p.add(m.zeka().paketGerekcesi());
					t.add(m.zeka().karTopuGerekcesi());
					gc[0] |= GeriCagir.kanalda(m);
					if (paket != null) {
						Vec3 h = m.zeka().hedefNokta();
						gc[1] |= "saglik_paketi".equals(m.zeka().durum) && h != null && h.distanceTo(paket) < 1;
						sorgu.add(String.valueOf(m.zeka().paketEngeli(paket, Takimlar.MAVI)));
					}
				}
				return bitti != null && bitti.test(sv);
			});
			if (son) break;
		}
		return new Iz(d, p, t, gc[0], gc[1], sorgu);
	}

	@Override
	protected void macOncesi() {
		s.runCommand("vadi mod aram");
		String hata = s.computeOnServer(sv -> {
			String a = Botlar.ekle(sv, Takimlar.MAVI, null, BotZeka.Zorluk.ORTA);
			String b = Botlar.ekle(sv, Takimlar.KIRMIZI, null, BotZeka.Zorluk.ORTA);
			return a == null && b == null ? null : a + "/" + b;
		});
		kontrol("iki bot eklendi (mavi, kırmızı)", hata, hata == null);
	}

	@Override
	protected void oyun() {
		if (s.computeOnServer(sv -> mavi() == null || kirmizi() == null)) {
			kontrol("maçta iki bot var", "yok", false);
			return;
		}
		s.runOnServer(sv -> {
			Bot k = kirmizi();
			k.zeka().elle = true;
			k.zeka().elleYuru(null, 1, null);
			koy(sv, oyuncu(sv), us(sv, Takimlar.MAVI)); // oyuncu üste: sayım ve yola karışmasın
		});
		String buyu = s.computeOnServer(sv -> String.join(",", SihirdarBuyuleri.secili(mavi())) + " " + String.join(",", SihirdarBuyuleri.secili(kirmizi()))
				+ " rol=" + mavi().zeka().rol());
		kontrol("ARAM: botlar Sıçrama + Tuttur alır (Işınlanma/Çarpma yok)", buyu,
				buyu.startsWith("sicrama,kar_topu sicrama,kar_topu") && !buyu.contains("isinlanma") && !buyu.contains("carpma"));
		paket();
		karTopu();
		alisveris();
		usseDonus();
	}

	// --- Sağlık paketi -----------------------------------------------------------------------------------------------

	private void paket() {
		SaglikPaketleri.Paket pk = s.computeOnServer(sv -> {
			for (SaglikPaketleri.Paket p : SaglikPaketleri.paketler()) if (Takimlar.MAVI.equals(p.takim) && p.no == 0) return p;
			return null;
		});
		kontrol("mavi dış paket var", "", pk != null);
		if (pk == null) return;
		Vec3[] bas = new Vec3[1];
		s.runOnServer(sv -> {
			bas[0] = pk.konum.add(yon(pk.konum, us(sv, Takimlar.MAVI)).scale(12));
			maviBas = bas[0];
			Mac.oyunSuresiAyarla(pk.hazirTick());
			koy(sv, kirmizi(), us(sv, Takimlar.KIRMIZI));
			Bot m = mavi();
			koy(sv, m, bas[0]);
			m.setHealth(m.getMaxHealth() * 0.3F);
		});
		Iz iz = izle(20 * 15, sv -> !pk.hazir());
		boolean alindi = s.computeOnServer(sv -> !pk.hazir());
		kontrol("%30 canlı bot 12 bloktaki hazır pakete gider ve alır", iz.ozet() + " alındı=" + alindi, alindi && iz.durumlar.contains("saglik_paketi"));

		// Karşı: tam can
		s.runOnServer(sv -> {
			Mac.oyunSuresiAyarla(pk.hazirTick());
			Bot m = mavi();
			koy(sv, m, bas[0]);
			m.setHealth(m.getMaxHealth());
		});
		iz = izle(20 * 6, null);
		boolean hazir = s.computeOnServer(sv -> pk.hazir());
		kontrol("tam canlı bot pakete gitmez (gerekçe can)", iz.ozet() + " paket hazır=" + hazir,
				!iz.durumlar.contains("saglik_paketi") && iz.paket.contains("can"));

		// Karşı: yolda rakip şampiyon. Rakip önce konur, sis güncellenince (görünür olunca) mavi bot az canla başlar: ışınlanan
		// rakip ilk kararda sisin eski hâliyle görünmez sayılırdı (oyunda rakip ışınlanmaz; sisten çıkınca görünür)
		s.runOnServer(sv -> {
			if (!pk.hazir()) Mac.oyunSuresiAyarla(pk.hazirTick());
			koy(sv, mavi(), bas[0]);
			koy(sv, kirmizi(), new Vec3((bas[0].x + pk.konum.x) / 2, 0, (bas[0].z + pk.konum.z) / 2));
		});
		bekle(40, sv -> !com.kuzencraft.sampiyonlar.mac.Sis.gizliMi(Takimlar.MAVI, kirmizi()));
		c.waitTicks(5);
		s.runOnServer(sv -> {
			Bot m = mavi();
			koy(sv, m, bas[0]);
			m.setHealth(m.getMaxHealth() * 0.3F);
		});
		iz = izle(20 * 3, null, pk.konum);
		kontrol("yolda rakip varken az canlı bot o pakete yürümez (sorgu yol)", iz.ozet(), !iz.hedefe && iz.sorgu.contains("yol"));

		// Karşı: rakip kulesinin menzilindeki konum (karar sorgusu; aynı bot, aynı can, kendi tarafındaki konuma gider)
		String kule = s.computeOnServer(sv -> {
			Kule k = kirmiziDisKule();
			if (k == null) return "kule yok";
			koy(sv, kirmizi(), us(sv, Takimlar.KIRMIZI));
			Vec3 d = yon(k.position(), us(sv, Takimlar.MAVI));
			double son = kuleMenzilSonu(sv, k);
			Bot m = mavi();
			koy(sv, m, k.position().add(d.scale(son + 3)));
			m.setHealth(m.getMaxHealth() * 0.3F);
			String alti = m.zeka().paketEngeli(k.position().add(d.scale(2)), null);
			String geri = m.zeka().paketEngeli(k.position().add(d.scale(son + 8)), null);
			// Bilgi: haritadaki gerçek paketlerden mavi için rakip kulesi menzilinde olanlar
			StringBuilder b = new StringBuilder();
			for (SaglikPaketleri.Paket p : SaglikPaketleri.paketler()) {
				for (VadiYapisi y : Yapilar.hepsi()) {
					if (y instanceof Kule kk && kk.isAlive() && Takimlar.KIRMIZI.equals(y.takim()) && kk.sekilIcinde(p.konum.x, p.konum.z, 1)) b.append(p.takim).append(p.no).append(' ');
				}
			}
			return alti + "/" + geri + " (menzil sonu " + f(son) + "; kule menzilindeki paketler: " + b.toString().trim() + ")";
		});
		kontrol("rakip kulesi menzilindeki konuma gitmez (kule), kendi tarafındakine gider (null)", kule, kule.startsWith("kule/null"));
		s.runOnServer(sv -> SihirdarBuyuleri.beklemeSifirla(mavi()));
	}

	// --- Tuttur (Kar Topu) -------------------------------------------------------------------------------------------

	/** Mavi bot ölüyse hemen doğurur (bekler); önceki aşamadan kalan Tuttur işaretinin bitmesini bekler. */
	private void temizBasla() {
		s.runOnServer(sv -> {
			if (Mac.oluMu(mavi())) Mac.istatistik(mavi()).oluSure = 1;
		});
		bekle(20 * 6, sv -> !Mac.oluMu(mavi()) && mavi().isAlive() && !AramBuyuleri.isaretli(mavi()));
		satir("temiz başlangıç: ölü=" + s.computeOnServer(sv -> Mac.oluMu(mavi())) + " işaretli=" + s.computeOnServer(sv -> AramBuyuleri.isaretli(mavi())));
	}

	private void karTopu() {
		temizBasla();
		int[] once = s.computeOnServer(sv -> {
			Vec3 o = orta(sv);
			Vec3 d = yon(us(sv, Takimlar.MAVI), us(sv, Takimlar.KIRMIZI));
			Bot m = mavi(), k = kirmizi();
			koy(sv, m, o.subtract(d.scale(4)));
			koy(sv, k, o.add(d.scale(4)));
			m.setHealth(m.getMaxHealth());
			SihirdarBuyuleri.beklemeSifirla(m);
			return new int[] {m.zeka().karTopuAtis(), m.zeka().karTopuAtilma()};
		});
		Iz iz = izle(20 * 6, sv -> mavi().zeka().karTopuAtilma() > once[1]);
		int[] sonra = s.computeOnServer(sv -> new int[] {mavi().zeka().karTopuAtis(), mavi().zeka().karTopuAtilma()});
		kontrol("tam canlı bot 8 bloktaki rakibe Kar Topu atar", (sonra[0] - once[0]) + " " + iz.ozet(), sonra[0] > once[0]);
		kontrol("koşullar sağlanınca (can, kule dışı, sayı eşit) işaretliye atılır", (sonra[1] - once[1]) + " " + iz.ozet(), sonra[1] > once[1] && iz.karTopu.contains("atil"));

		JsonObject b = s.computeOnServer(sv -> SihirdarBuyuleri.buyu("kar_topu"));
		// Karşı: canım az
		int a1 = s.computeOnServer(sv -> {
			Vec3 o = orta(sv);
			Vec3 d = yon(us(sv, Takimlar.MAVI), us(sv, Takimlar.KIRMIZI));
			Bot m = mavi(), k = kirmizi();
			koy(sv, m, o.subtract(d.scale(4)));
			koy(sv, k, o.add(d.scale(4)));
			m.setHealth(m.getMaxHealth() * 0.3F);
			AramBuyuleri.isabet(m, b, k);
			return m.zeka().karTopuAtilma();
		});
		iz = izle(30, null);
		String can = s.computeOnServer(sv -> (mavi().zeka().karTopuAtilma() - a1) + " işaretli=" + AramBuyuleri.isaretli(mavi()));
		kontrol("canı azken işaretliye atılmaz (gerekçe can)", can + " " + iz.ozet(), can.startsWith("0 ") && iz.karTopu.contains("can"));

		// Karşı: hedef rakip kulesinin altında
		int a2 = s.computeOnServer(sv -> {
			Kule t = kirmiziDisKule();
			if (t == null) return -1;
			Vec3 d = yon(t.position(), us(sv, Takimlar.MAVI));
			Bot m = mavi(), k = kirmizi();
			koy(sv, k, t.position().add(d.scale(2)));
			koy(sv, m, t.position().add(d.scale(kuleMenzilSonu(sv, t) + 3)));
			m.setHealth(m.getMaxHealth());
			AramBuyuleri.isabet(m, b, k);
			return m.zeka().karTopuAtilma();
		});
		iz = izle(30, null);
		int kuleFark = s.computeOnServer(sv -> mavi().zeka().karTopuAtilma()) - a2;
		s.runOnServer(sv -> koy(sv, mavi(), orta(sv))); // kule menzilinden uzaklaştır (kule öldürmesin)
		kontrol("hedef rakip kulesi altındayken atılmaz (gerekçe kule)", kuleFark + " " + iz.ozet(), a2 >= 0 && kuleFark == 0 && iz.karTopu.contains("kule"));

		// Karşı: hedefin yanında sayıca azım (karar sorgusu)
		String sayi = s.computeOnServer(sv -> {
			Vec3 o = orta(sv);
			Vec3 d = yon(us(sv, Takimlar.MAVI), us(sv, Takimlar.KIRMIZI));
			Vec3 yan = new Vec3(-d.z, 0, d.x);
			Bot m = mavi(), k = kirmizi();
			koy(sv, m, o.subtract(d.scale(4)));
			koy(sv, k, o.add(d.scale(4)));
			m.setHealth(m.getMaxHealth());
			String tek = m.zeka().karTopuAtilmaEngeli(k);
			ServerLevel l = VadiNoktalari.seviye(sv);
			List<Kukla> ek = new ArrayList<>();
			for (int i : new int[] {-2, 2}) {
				Vec3 p = k.position().add(yan.scale(i));
				ek.add(Kukla.koy(l, new Vec3(p.x, k.getY(), p.z), 0, Takimlar.KIRMIZI, false));
			}
			String uc = m.zeka().karTopuAtilmaEngeli(k);
			for (Kukla x : ek) x.discard();
			return tek + "/" + uc;
		});
		kontrol("bire bir atılır (null), hedefin yanında 3 rakip varken atılmaz (sayi)", sayi, sayi.equals("null/sayi"));
	}

	// --- Alışveriş -----------------------------------------------------------------------------------------------------

	private static int esyaSayisi(ServerPlayer p) {
		Mac.Istatistik s = Mac.istatistik(p);
		int n = 0;
		for (String e : s.esyalar.subList(0, Dukkan.yuvaSayisi(s))) if (!e.isEmpty()) n++;
		return n;
	}

	private void alisveris() {
		temizBasla();
		// Üsten çıkmış bot (dükkânı kilitli) bol altınla dönmez; kendi tarafında (ortada rakip kulesine itip ölmesin)
		int[] once = s.computeOnServer(sv -> {
			Bot m = mavi();
			koy(sv, kirmizi(), us(sv, Takimlar.KIRMIZI));
			koy(sv, m, maviBas != null ? maviBas : orta(sv));
			m.setHealth(m.getMaxHealth());
			Mac.istatistik(m).altin = 5000;
			return new int[] {esyaSayisi(m), m.zeka().altinDonusSayisi};
		});
		double[] enYakin = {Double.MAX_VALUE};
		Iz iz = izle(20 * 5, sv -> {
			Bot m = mavi();
			// Ölçüm "canlıyken dönmez": ARAM şampiyonu rastgele, kırılgan şampiyon 5 sn'de rakip kulesinde ölüp ölüyken (kurala uygun)
			// alışveriş yapınca ölçüm bozuluyordu (13.12.2026). Can dolu tutulur; ölüyken alışveriş aşağıda ayrıca ölçülür.
			if (!Mac.oluMu(m)) m.setHealth(m.getMaxHealth());
			Vec3 u = us(sv, Takimlar.MAVI);
			enYakin[0] = Math.min(enYakin[0], Math.hypot(m.getX() - u.x, m.getZ() - u.z));
			return false;
		});
		String donmez = s.computeOnServer(sv -> {
			Bot m = mavi();
			double r = Dukkan.aramDukkanYaricapi(VadiNoktalari.get(sv), Takimlar.MAVI);
			return (esyaSayisi(m) - once[0]) + " " + (m.zeka().altinDonusSayisi - once[1]) + " " + (Mac.istatistik(m).altin >= 5000) + " "
					+ (enYakin[0] > r) + " (üsse en yakın " + f(enYakin[0]) + ", alan " + f(r) + ", ölü " + Mac.oluMu(m) + ") kilitli=" + Dukkan.aramKilitli(m);
		});
		kontrol("üsten çıkmış bot 5000 altınla alışveriş için dönmez (eşya artmadı, altın harcanmadı, geri çağırma 0, dükkân alanına girmedi)", donmez + " " + iz.ozet(),
				Integer.parseInt(donmez.split(" ")[0]) <= 0 && donmez.contains(" 0 true true ") && donmez.endsWith("kilitli=true") && !iz.geriCagirdi);

		// Ölünce alışveriş
		String olum = s.computeOnServer(sv -> {
			Bot m = mavi(), k = kirmizi();
			Hasar.ver(k, m, 1.0E5, Hasar.Tur.GERCEK, false);
			Mac.istatistik(m).oluSure = 80;
			return String.valueOf(Mac.oluMu(m));
		});
		kontrol("bot öldü (ön koşul)", olum, olum.equals("true"));
		c.waitTicks(50);
		String aldi = s.computeOnServer(sv -> {
			Bot m = mavi();
			return (esyaSayisi(m) - once[0]) + " altın=" + Mac.istatistik(m).altin + " ölü=" + Mac.oluMu(m) + " " + Mac.istatistik(m).esyalar;
		});
		kontrol("ölüyken alışveriş yaptı (eşya arttı, altın azaldı)", aldi, Integer.parseInt(aldi.split(" ")[0]) > 0 && Integer.parseInt(aldi.split("altın=")[1].split(" ")[0]) < 5000);
		c.waitTicks(60);
		String dogdu = s.computeOnServer(sv -> {
			Bot m = mavi();
			Mac.Istatistik st = Mac.istatistik(m);
			StringBuilder anlamsiz = new StringBuilder();
			for (String e : st.esyalar.subList(0, Dukkan.yuvaSayisi(st))) if (!e.isEmpty() && Botlar.aramdaAlinmaz(e)) anlamsiz.append(e).append(' ');
			return Mac.oluMu(m) + " anlamsız=[" + anlamsiz.toString().trim() + "]";
		});
		kontrol("yeniden doğdu, eşyalarında orman/totem yok", dogdu, dogdu.equals("false anlamsız=[]"));

		// Süzgeç: ARAM'da orman yavrusu ve totem alınmaz, başlangıç eşyası alınır; klasikte süzgeç yok
		String suzgec = s.computeOnServer(sv -> {
			StringBuilder b = new StringBuilder();
			for (String e : Oneriler.blok("orman", "baslangic")) b.append(e).append('=').append(Botlar.aramdaAlinmaz(e)).append(' ');
			b.append("gozcu_gozu=").append(Botlar.aramdaAlinmaz("gozcu_gozu")).append(" acemi_kilici=").append(Botlar.aramdaAlinmaz("acemi_kilici"));
			MacModu.ayarla(MacModu.KLASIK);
			b.append(" | klasik kor_yavrusu=").append(Botlar.aramdaAlinmaz("kor_yavrusu"));
			MacModu.ayarla(MacModu.ARAM);
			return b.toString();
		});
		kontrol("ARAM süzgeci: yavrular ve totem alınmaz, iksir/Doran alınır; klasikte süzgeç yok", suzgec,
				suzgec.contains("kor_yavrusu=true") && suzgec.contains("can_iksiri=false") && suzgec.contains("gozcu_gozu=true")
						&& suzgec.contains("acemi_kilici=false") && suzgec.endsWith("klasik kor_yavrusu=false"));
	}

	// --- Üsse dönüş: ARAM'da yok, klasikte var ---------------------------------------------------------------------------

	private void usseDonus() {
		temizBasla();
		s.runOnServer(sv -> {
			Bot m = mavi();
			koy(sv, kirmizi(), us(sv, Takimlar.KIRMIZI));
			koy(sv, m, orta(sv));
			m.setHealth(m.getMaxHealth() * 0.15F);
		});
		Iz iz = izle(20 * 6, null);
		String aram = s.computeOnServer(sv -> mavi().zeka().geriCekiliyor() + " " + mavi().zeka().durum);
		kontrol("ARAM: az canlı, tehlikesiz bot geri çağırmaz, kaçışı biter (üste iyileşme yok)", aram + " " + iz.ozet(),
				!iz.geriCagirdi && aram.startsWith("false ") && !iz.durumlar.contains("usde") && !iz.durumlar.contains("geri_cagir"));

		s.runOnServer(sv -> {
			MacModu.ayarla(MacModu.KLASIK);
			Bot m = mavi();
			koy(sv, m, orta(sv));
			m.setHealth(m.getMaxHealth());
		});
		c.waitTicks(5);
		s.runOnServer(sv -> mavi().setHealth(mavi().getMaxHealth() * 0.15F));
		try {
			iz = izle(20 * 10, sv -> GeriCagir.kanalda(mavi()));
			kontrol("klasik kural: aynı sahnede bot geri çekilir ve geri çağırır (üsse dönüş korunur)", iz.ozet(),
					iz.geriCagirdi && (iz.durumlar.contains("kacis") || iz.durumlar.contains("geri_cagir")));
		} finally {
			s.runOnServer(sv -> {
				GeriCagir.iptal(mavi(), "test");
				MacModu.ayarla(MacModu.ARAM);
			});
		}
	}
}
