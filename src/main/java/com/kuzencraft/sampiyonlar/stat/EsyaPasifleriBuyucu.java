package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Baglam;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.HataKalkani;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KaliciYuk;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.Pasif;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Büyücü / destek eşyalarının pasif ve etkinleri (M5; {@link EsyaPasifleri}'nin eki, ortak sınıflara tek satırlık çağrılarla
 * bağlıdır). Bütün sayılar {@code lol_degerleri.json → ekonomi.esyalar}. Tipler (json {@code "tip"}):
 * <ul>
 *   <li>{@code buyuAgirYara} (Unutuş Küresi, Lanetli Tomar): şampiyona büyü hasarı Ağır Yara — {@link #hasarVerildi}.</li>
 *   <li>{@code ebedilik} (Çağ Katalizörü, Çağların Asası): alınan hasardan mana, harcanan manadan iyileşme.</li>
 *   <li>{@code zamansiz} (Çağların Asası): dakikada yük, dolunca seviye.</li>
 *   <li>{@code kotuAlev} (Kara Meşale): yetenek hasarı yakar; yanan büyük hedef başına YG yüzdesi.</li>
 *   <li>{@code ayaz} (Ayaz Asası): yetenek hasarı yavaşlatır. {@code curutucuLanet} (Kan Laneti): büyü direnci azaltma yükü.</li>
 *   <li>{@code uzakAtis} (Ufuk Merceği): uzaktan yetenek isabeti işaretler (+%10 hasar, sisten görünür), Odak.</li>
 *   <li>{@code kadimIsirik} (Yılan Dişi): isabette büyü hasarı. {@code boslukYozlasmasi} + {@code canYg} (Boşluk Örsü).</li>
 *   <li>{@code buyuDansi} (Kozmik İtki), {@code olumdenHayat} (Mezar Çiçeği), {@code ahenk} / {@code uyum} (Fısıltı Halkası,
 *       Şarkı Tacı; Mana Akışı'nın dosta harcanması).</li>
 *   <li>Dostu iyileştirme/kalkan kancası ({@link #destekVerildi}, {@code Destek}): {@code kutsama} (Kutsal Buhurdan),
 *       {@code akinti} (Akarsu Asası), {@code ruhEmme} (Ruh Yankısı), {@code yildizLutfu} (Ay Taşı). {@code ilkIsik} (Şafak Çekirdeği).</li>
 *   <li>Hareketsizleştirme kancası ({@link #kitleKontrol}): {@code buyruk} (Savunmasız), {@code denetim} (yetenek hızı).</li>
 *   <li>Etkinler ({@link #kullan}): {@code roketKusagi}, {@code somutMana}, {@code simsek}, {@code arit}, {@code savasMarsi}.</li>
 * </ul>
 */
public final class EsyaPasifleriBuyucu {
	/** Oyuncu başına durum (testler okuyabilsin diye açık). */
	public static final class Durum {
		/** Yetenek başındaki mana ve konum, o an çalışan yuva ve tick'i ({@link #yetenekBasliyor}). */
		double yetenekOnceMana = -1;
		public Vec3 atisKonumu;
		int suankiYuva = -1;
		long suankiTick = -1;
		/** Zamansız: yük ve sonraki yükün tick'i. */
		public int zamansizYuk;
		public long zamansizSonraki = -1;
		/** Çürütücü Lanet'in iç beklemesi; Odak'ın hazır olacağı tick. */
		public long lanetHazir;
		public long odakHazir;
		/** Somut Mana bitişi ve temel yeteneklerin bekleme artığı (kesirli ilerleme). */
		public long somutBitis = -1;
		final double[] beklemeArtigi = new double[3];
		/** Denetim: bir rakibi hareketsizleştirdiği görülen yuvalar. */
		public final Set<Integer> hareketsizYuvalar = new HashSet<>();
		/** Ruh Emme yükü. */
		public double ruhYuk;
		/** Uyum: son iyileştirilen/kalkan verilen dostlar (varlık → tick) ve sonraki iyileştirme. */
		final Map<LivingEntity, Long> destekVerilen = new HashMap<>();
		public long uyumSonraki;
		/** Ölümden Hayat'ın hazır olacağı tick. */
		public long olumdenHazir;
	}

	private static final class Yanma {
		final UUID kaynak;
		final LivingEntity hedef;
		final double tik, canavarEk;
		final int aralik;
		long baslangic, bitis;

		Yanma(UUID kaynak, LivingEntity hedef, double tik, double canavarEk, int aralik, long baslangic, long bitis) {
			this.kaynak = kaynak;
			this.hedef = hedef;
			this.tik = tik;
			this.canavarEk = canavarEk;
			this.aralik = aralik;
			this.baslangic = baslangic;
			this.bitis = bitis;
		}
	}

	/** Uzak Atış işareti: işaretleyen, onun takımı (sis), bitiş ve hasar çarpanı. */
	private record Isaret(UUID kaynak, String takim, long bitis, double carpan) {}

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();
	private static final List<Yanma> YANMALAR = new ArrayList<>();
	private static final Map<LivingEntity, List<Isaret>> ISARETLER = new HashMap<>();
	/** Savunmasız (Buyruk): hedef → {bitiş tick, çarpan × 1e6}. */
	private static final Map<LivingEntity, double[]> SAVUNMASIZ = new HashMap<>();
	/** Çürütücü Lanet: hedef → {yük, bitiş}. */
	private static final Map<LivingEntity, long[]> LANET = new HashMap<>();
	/** Kutsama'nın isabet hasarı: oyuncu → {bitiş, isabet hasarı}. */
	private static final Map<UUID, double[]> KUTSAMA = new HashMap<>();
	/** Roket Kuşağı: kaynak → (hedef kimliği → tekrar vurulabileceği tick). */
	private static final Map<UUID, Map<Integer, Long>> ROKET = new HashMap<>();

	private EsyaPasifleriBuyucu() {}

	public static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	public static void sifirla() {
		DURUMLAR.clear();
		YANMALAR.clear();
		ISARETLER.clear();
		SAVUNMASIZ.clear();
		LANET.clear();
		KUTSAMA.clear();
		ROKET.clear();
	}

	/** Şampiyon değişti / bırakıldı: ondan kaynaklanan yanmalar ve işaretler silinir. */
	public static void oyuncuTemizle(UUID oyuncu) {
		YANMALAR.removeIf(y -> y.kaynak.equals(oyuncu));
		for (List<Isaret> l : ISARETLER.values()) l.removeIf(i -> i.kaynak.equals(oyuncu));
	}

	private static Pasif pasif(LivingEntity e, String tip) {
		return EsyaPasifleri.pasif(e, tip);
	}

	private static int tick(JsonObject v, String k) {
		return (int) Math.round(v.get(k).getAsDouble() * 20);
	}

	private static double d(JsonObject v, String k) {
		return v.has(k) ? v.get(k).getAsDouble() : 0;
	}

	private static int seviye(LivingEntity e) {
		Statlar st = Hasar.statlar(e);
		return st == null ? 1 : st.seviye;
	}

	private static boolean dusman(ServerPlayer p, LivingEntity e) {
		return e != p && (e.isAlive() ? KitleKontrol.dusmanMi(p, e) : !p.isAlliedTo(e));
	}

	/** Kara Ateş'te sayılan hedef: şampiyon, epik ya da büyük orman canavarı. */
	private static boolean buyukHedef(LivingEntity e) {
		if (EsyaPasifleri.sampiyon(e)) return true;
		boolean canavar = e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar
				|| e instanceof com.kuzencraft.sampiyonlar.mac.NehirYengeci;
		return canavar && KaliciYuk.buyukBirim(e);
	}

	private static boolean canavar(LivingEntity e) {
		return e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
	}

	// --- Kurulum (EsyaPasifleri.guncelle / statlariTemizle / statGuncelle) -------------------------------------------

	/** Eşyalar değişti: Zamansız yükü eşyada durur (satılınca gider), artık olmayan pasiflerin süreli etkileri kalkar. */
	public static void guncelle(ServerPlayer p, Statlar st) {
		Durum d = DURUMLAR.get(p.getUUID());
		Pasif z = pasif(p, "zamansiz");
		if (z == null) {
			if (d != null) {
				d.zamansizYuk = 0;
				d.zamansizSonraki = -1;
			}
		} else if (durum(p).zamansizSonraki < 0) {
			durum(p).zamansizSonraki = p.level().getGameTime() + z.tick("aralik");
		}
		if (pasif(p, "denetim") == null && d != null) d.hareketsizYuvalar.clear();
		if (pasif(p, "ruhEmme") == null && d != null) d.ruhYuk = 0;
		if (st != null) statGuncelle(p, st);
	}

	/** Maç başı/sonu: pasiflerden gelen bonuslar kalkar. */
	public static void statlariTemizle(Statlar st) {
		for (String k : new String[] {"ap", "can", "mana"}) st.kaliciAyarla(k, "zamansiz", 0);
		st.kaliciAyarla("ap", "bosluk", 0);
		st.kaliciAyarla("ap", "ilkIsik", 0);
		st.kaliciAyarla("iyilestirmeGucu", "ilkIsik", 0);
		st.kaliciAyarla("iyilestirmeGucu", "ahenk", 0);
		st.kaliciAyarla("apCarpan", "karaAtes", 0);
		for (String k : new String[] {"kutsama", "akinti", "akintiAh", "boslukCalma", "buyuDansi", "savasMarsi", "somutMana", "agirYaraBuyu"}) {
			st.geciciKaldir(k);
		}
	}

	/** Statlara bağlı pasifler ({@link EsyaPasifleri} statGuncelle): Boşluk Aşısı, Zamansız, İlk Işık, Ahenk. */
	public static void statGuncelle(ServerPlayer p, Statlar st) {
		Pasif can = pasif(p, "canYg");
		st.kaliciAyarla("ap", "bosluk", can == null ? 0 : can.d("bonusCanOrani") * Math.max(0, st.bonusCan()));
		Pasif z = pasif(p, "zamansiz");
		Durum d = DURUMLAR.get(p.getUUID());
		int yuk = z == null || d == null ? 0 : d.zamansizYuk;
		st.kaliciAyarla("ap", "zamansiz", z == null ? 0 : yuk * z.d("ap"));
		st.kaliciAyarla("can", "zamansiz", z == null ? 0 : yuk * z.d("can"));
		st.kaliciAyarla("mana", "zamansiz", z == null ? 0 : yuk * z.d("mana"));
		// İlk Işık: her %100 bonus temel mana yenilemesi (eşyalar) için YG ve iyileştirme/kalkan gücü (doğrusal)
		Pasif isik = pasif(p, "ilkIsik");
		double yenileme = Math.max(0, st.bonus("manaYenilemeYuzde"));
		st.kaliciAyarla("ap", "ilkIsik", isik == null ? 0 : yenileme * isik.d("ap"));
		st.kaliciAyarla("iyilestirmeGucu", "ilkIsik", isik == null ? 0 : yenileme * isik.d("iyilestirmeGucu"));
		// Ahenk: bonus mananın %0.5'i kadar YÜZDE PUAN güç (oyun dosyası: 0.005 × bonus mana, yüzde olarak gösterilir)
		Pasif ahenk = pasif(p, "ahenk");
		double bonusMana = Math.max(0, st.maxMana() - st.veri.stat("mana", st.seviye));
		st.kaliciAyarla("iyilestirmeGucu", "ahenk", ahenk == null ? 0 : bonusMana * ahenk.d("bonusManaYuzde") / 100);
	}

	// --- Yetenek kancaları (AbilityManager / EsyaPasifleri.yetenekKullanildi) ---------------------------------------

	/** Yetenek kodu çalışmadan hemen önce ({@code AbilityManager}): mana (Ebedilik), atış yeri (Uzak Atış), yuva (Denetim). */
	public static void yetenekBasliyor(ServerPlayer p, int slot) {
		if (EsyaPasifleri.pasifler(p).isEmpty()) return;
		Statlar st = Hasar.statlar(p);
		Durum d = durum(p);
		d.yetenekOnceMana = st == null ? -1 : st.mana;
		d.atisKonumu = p.position();
		d.suankiYuva = slot;
		d.suankiTick = p.level().getGameTime();
	}

	/** Yetenek başarıyla kullanıldı: Ebedilik iyileşmesi (harcanan mananın %25'i, en fazla 20). */
	public static void yetenekKullanildi(ServerPlayer p, int slot) {
		Durum d = DURUMLAR.get(p.getUUID());
		if (d == null) return;
		d.suankiYuva = -1;
		Pasif x = pasif(p, "ebedilik");
		Statlar st = Hasar.statlar(p);
		if (x != null && st != null && d.yetenekOnceMana >= 0) {
			double harcanan = d.yetenekOnceMana - st.mana;
			if (harcanan > 0) Destek.iyilestir(p, (float) Math.min(x.d("enFazlaIyilesme"), harcanan * x.d("iyilesmeOrani")), false);
		}
		d.yetenekOnceMana = -1;
	}

	/** Bekleme hesabına ek yetenek hızı ({@code AbilityManager}): Denetim (hareketsizleştiren yuvalar). */
	public static double yetenekHiziEki(ServerPlayer p, int slot) {
		Pasif x = pasif(p, "denetim");
		Durum d = DURUMLAR.get(p.getUUID());
		return x != null && d != null && d.hareketsizYuvalar.contains(slot) ? x.d("yetenekHizi") : 0;
	}

	/** Bekleme sayaçları bu tick ilerledikten sonra ({@code AbilityManager}): Somut Mana temel yetenekleri %30 hızlı ilerletir. */
	public static void beklemeIlerlet(ServerPlayer p, int[] sayaclar) {
		Durum d = DURUMLAR.get(p.getUUID());
		if (d == null || p.level().getGameTime() >= d.somutBitis) return;
		JsonObject a = aktif("somutMana", p);
		double ek = a == null ? 0 : d(a, "beklemeIlerleme");
		for (int i = 0; i < 3 && i < sayaclar.length; i++) {
			if (sayaclar[i] <= 0) {
				d.beklemeArtigi[i] = 0;
				continue;
			}
			d.beklemeArtigi[i] += ek;
			while (d.beklemeArtigi[i] >= 1 && sayaclar[i] > 0) {
				sayaclar[i]--;
				d.beklemeArtigi[i] -= 1;
			}
		}
	}

	/** Oyuncunun eşyalarında bu tipte etkin varsa onun json'u (Somut Mana süresince değerleri okumak için). */
	private static JsonObject aktif(String tip, ServerPlayer p) {
		var ist = com.kuzencraft.sampiyonlar.mac.Mac.istatistik(p);
		if (ist == null) return null;
		for (String id : ist.esyalar) {
			JsonObject e = id.isEmpty() ? null : LolVeri.esya(id);
			if (e != null && e.has("aktif") && tip.equals(e.getAsJsonObject("aktif").get("tip").getAsString())) return e.getAsJsonObject("aktif");
		}
		return null;
	}

	// --- Hasar hattı ------------------------------------------------------------------------------------------------

	/**
	 * Şampiyon kaynaklı hasarın çarpanı ({@code Hasar.ver}, direnç sonrası): Savunmasız (her kaynaktan), Uzak Atış işareti,
	 * Boşluk Yozlaşması, Somut Mana (yetenek hasarı). Direnç öncesi miktardan Ruh Emme yükü ve Ebedilik manası.
	 * @param miktar direnç öncesi LoL hasarı
	 */
	public static double carpan(ServerPlayer kaynak, LivingEntity hedef, double miktar, Hasar.Tur tur, boolean otomatik, boolean proc) {
		double c = gelenCarpan(hedef);
		long simdi = kaynak.level().getGameTime();
		List<Isaret> isaret = ISARETLER.get(hedef);
		if (isaret != null) for (Isaret i : isaret) if (i.kaynak.equals(kaynak.getUUID()) && simdi < i.bitis) c *= 1 + i.carpan;
		boolean samp = EsyaPasifleri.sampiyon(hedef) && hedef != kaynak;
		// Somut Mana: eşyanın pasifi yok (yalnız etkin), pasif listesine bakmadan
		Durum sd = DURUMLAR.get(kaynak.getUUID());
		if (sd != null && simdi < sd.somutBitis && !otomatik && !proc) c *= 1 + somutGuc(kaynak);
		if (!EsyaPasifleri.pasifler(kaynak).isEmpty()) {
			Pasif bosluk = pasif(kaynak, "boslukYozlasmasi");
			if (bosluk != null) c *= 1 + bosluk.d("yuzde") * boslukYuk(kaynak, bosluk, simdi);
			Pasif ruh = pasif(kaynak, "ruhEmme");
			if (ruh != null && samp && dusman(kaynak, hedef) && miktar > 0) {
				Durum rd = durum(kaynak);
				double sinir = ruh.d("enFazlaSv1") + ruh.d("seviyeBasi") * (seviye(kaynak) - 1);
				rd.ruhYuk = Math.min(sinir, rd.ruhYuk + miktar * ruh.d("oran"));
			}
		}
		// Ebedilik: şampiyonlardan alınan direnç öncesi hasarın %10'u mana
		if (hedef instanceof ServerPlayer hp && EsyaPasifleri.sampiyon(kaynak) && dusman(kaynak, hp)) {
			Pasif e = pasif(hp, "ebedilik");
			Statlar hs = Hasar.statlar(hp);
			if (e != null && hs != null && hs.veri.kaynak == LolVeri.Kaynak.MANA) hs.mana = Math.min(hs.maxMana(), hs.mana + miktar * e.d("manaOrani"));
		}
		return c;
	}

	/** Her kaynaktan gelen hasara (birimler de; {@code Hasar.birimden}): Savunmasız. */
	public static double gelenCarpan(LivingEntity hedef) {
		if (SAVUNMASIZ.isEmpty()) return 1;
		double[] s = SAVUNMASIZ.get(hedef);
		return s != null && hedef.level().getGameTime() < s[0] ? 1 + s[1] : 1;
	}

	/** Boşluk Yozlaşması yükü: şampiyon savaşındaki saniye (en fazla 4). */
	private static long boslukYuk(ServerPlayer p, Pasif x, long simdi) {
		EsyaPasifleri.Durum ed = EsyaPasifleri.durum(p);
		return EsyaPasifleri.savasta(ed, simdi) ? Math.min((long) x.d("enFazla"), (simdi - ed.savasBaslangic) / 20) : 0;
	}

	/** Somut Mana'nın güç artışı: %15 + her bonus mana için %0.005. */
	private static double somutGuc(ServerPlayer p) {
		JsonObject a = aktif("somutMana", p);
		Statlar st = Hasar.statlar(p);
		if (a == null || st == null) return 0;
		double bonusMana = Math.max(0, st.maxMana() - st.veri.stat("mana", st.seviye));
		return d(a, "guc") + d(a, "gucBonusMana") * bonusMana;
	}

	/**
	 * Bir şampiyon hasar verdi ({@link EsyaPasifleri#hasarVerildi}, direnç sonrası): Ağır Yara (büyü), Büyü Dansı, Çürütücü
	 * Lanet; yetenek isabetinde (normal vuruş ve ek hasar değil) Kötü Alev, Kırağı Dokunuşu, Uzak Atış.
	 */
	public static void hasarVerildi(ServerPlayer kaynak, LivingEntity hedef, float kayip, Hasar.Tur tur, boolean otomatik, boolean proc, boolean samp,
			Statlar st, long simdi) {
		if (kayip <= 0 || hedef == kaynak || hedef instanceof Yapi || !dusman(kaynak, hedef)) return;
		Durum d = durum(kaynak);
		if (samp && tur == Hasar.Tur.BUYU) {
			Pasif yara = pasif(kaynak, "buyuAgirYara");
			Statlar hs = Hasar.statlar(hedef);
			// Fiziksel Ağır Yara ile aynı anahtar: üst üste binmez
			if (yara != null && hs != null) hs.geciciEkle("iyilesmeAzaltma", "agirYara", yara.d("oran"), yara.tick("sure"), simdi);
			Pasif lanet = pasif(kaynak, "curutucuLanet");
			if (lanet != null && !otomatik && simdi >= d.lanetHazir) {
				d.lanetHazir = simdi + lanet.tick("icBekleme");
				long[] y = LANET.computeIfAbsent(hedef, k -> new long[2]);
				if (simdi > y[1]) y[0] = 0;
				y[0] = Math.min((long) lanet.d("enFazla"), y[0] + 1);
				y[1] = simdi + lanet.tick("sure");
				if (hs != null) hs.geciciEkle("buyuDirenciAzaltma", "kanLaneti", y[0] * lanet.d("yuzde"), lanet.tick("sure"), simdi);
			}
		}
		if (samp && tur != Hasar.Tur.FIZIKSEL) {
			Pasif dans = pasif(kaynak, "buyuDansi");
			if (dans != null) st.geciciEkle("hareketDuz", "buyuDansi", dans.d("hareketDuz"), dans.tick("sure"), simdi);
		}
		if (otomatik || proc) return;
		// --- Yetenek isabeti ---
		Pasif alev = pasif(kaynak, "kotuAlev");
		if (alev != null) {
			int aralik = Math.max(1, alev.tick("aralik"));
			double tik = (alev.d("saniyeHasar") + alev.d("saniyeApOrani") * st.ap()) * alev.d("aralik");
			YANMALAR.removeIf(y -> y.hedef == hedef && y.kaynak.equals(kaynak.getUUID()));
			YANMALAR.add(new Yanma(kaynak.getUUID(), hedef, tik, alev.d("canavarSaniyeEk") * alev.d("aralik"), aralik, simdi, simdi + alev.tick("sure")));
		}
		Pasif ayaz = pasif(kaynak, "ayaz");
		if (ayaz != null && hedef.isAlive()) Baglam.icinde(kaynak, () -> KitleKontrol.yavaslat(hedef, ayaz.tick("sure"), ayaz.d("yavaslatma")));
		Pasif uzak = pasif(kaynak, "uzakAtis");
		if (uzak != null && samp && d.atisKonumu != null) {
			double birim = d.atisKonumu.distanceTo(hedef.position()) * LolVeri.birimBlok();
			if (birim >= uzak.d("menzil")) uzakAtis(kaynak, hedef, uzak, d, simdi);
		}
	}

	private static void uzakAtis(ServerPlayer p, LivingEntity hedef, Pasif x, Durum d, long simdi) {
		String takim = Takimlar.takimi(p);
		isaretle(p, takim, hedef, simdi + x.tick("sure"), x.d("carpan"));
		if (simdi >= d.odakHazir) {
			d.odakHazir = simdi + x.tick("odakBekleme");
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, hedef.position(), LolVeri.blok(x.d("odakYaricap")), 8)) {
				if (e != hedef && EsyaPasifleri.sampiyon(e)) isaretle(p, takim, e, simdi + x.tick("odakSure"), x.d("carpan"));
			}
		}
		p.level().sendParticles(ParticleTypes.GLOW, hedef.getX(), hedef.getY() + hedef.getBbHeight() + 0.3, hedef.getZ(), 6, 0.2, 0.1, 0.2, 0);
		p.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.SPYGLASS_USE, SoundSource.PLAYERS, 0.8F, 1.3F);
	}

	private static void isaretle(ServerPlayer p, String takim, LivingEntity e, long bitis, double carpan) {
		List<Isaret> l = ISARETLER.computeIfAbsent(e, k -> new ArrayList<>());
		l.removeIf(i -> i.kaynak.equals(p.getUUID()));
		l.add(new Isaret(p.getUUID(), takim, bitis, carpan));
	}

	/** Uzak Atış işareti bu takıma bu birimi gösteriyor mu ({@code Sis.gorur})? */
	public static boolean aciga(String takim, LivingEntity e) {
		if (ISARETLER.isEmpty() || takim == null) return false;
		List<Isaret> l = ISARETLER.get(e);
		if (l == null) return false;
		long simdi = e.level().getGameTime();
		for (Isaret i : l) if (simdi < i.bitis && takim.equals(i.takim)) return true;
		return false;
	}

	/** Bu oyuncunun bu hedefe Uzak Atış işareti var mı (testler)? */
	public static boolean isaretli(ServerPlayer p, LivingEntity e) {
		List<Isaret> l = ISARETLER.get(e);
		if (l == null) return false;
		for (Isaret i : l) if (i.kaynak.equals(p.getUUID()) && e.level().getGameTime() < i.bitis) return true;
		return false;
	}

	/** Hedefteki Çürütücü Lanet yükü (testler). */
	public static int lanetYuku(LivingEntity e) {
		long[] y = LANET.get(e);
		return y == null || e.level().getGameTime() > y[1] ? 0 : (int) y[0];
	}

	/** Kötü Alev'le yanan, bu oyuncunun büyük hedef sayısı (testler / Kara Ateş). */
	public static int yananSayisi(ServerPlayer p) {
		int n = 0;
		for (Yanma y : YANMALAR) if (y.kaynak.equals(p.getUUID()) && y.hedef.isAlive() && buyukHedef(y.hedef)) n++;
		return n;
	}

	// --- Normal vuruş -----------------------------------------------------------------------------------------------

	/**
	 * İsabet etkileri ({@link EsyaPasifleri#isabetEtkileri}; eşyasız dost da Kutsama'yı taşıyabilir diye listenin boşluğundan
	 * önce): Kadim Isırık, Kutsama'nın isabet hasarı.
	 */
	public static void isabet(ServerPlayer p, LivingEntity hedef, boolean vurus) {
		if (hedef instanceof Yapi || !hedef.isAlive()) return;
		double[] k = KUTSAMA.get(p.getUUID());
		boolean kutsama = k != null && p.level().getGameTime() < k[0];
		Pasif isirik = pasif(p, "kadimIsirik");
		if (!kutsama && isirik == null) return;
		Statlar st = Hasar.statlar(p);
		if (st == null) return;
		Hasar.proc(() -> {
			if (isirik != null) Hasar.procHasar(p, hedef, isirik.d("sabit") + isirik.d("apOrani") * st.ap(), Hasar.Tur.BUYU);
			if (kutsama && hedef.isAlive()) Hasar.procHasar(p, hedef, k[1], Hasar.Tur.BUYU);
		});
	}

	// --- İyileştirme / kalkan (Destek) -------------------------------------------------------------------------------

	private static boolean zincirde;

	/**
	 * {@code Destek} bir iyileştirme ya da kalkan veriyor ({@code verici} = o an yetenek kodu çalışan şampiyon): Somut Mana
	 * çarpanı; dosta verildiyse (kendisi hariç) Kutsama, Akıntı, Ruh Emme, Yıldız Lütfu, Mana Akışı (dosta), Uyum kaydı.
	 * @param miktar LoL miktarı (veren gücü uygulanmış) @param kalkanTick kalkan süresi (iyileştirmede -1)
	 * @return uygulanacak miktar
	 */
	public static float destekVerildi(ServerPlayer verici, LivingEntity alan, float miktar, int kalkanTick) {
		if (verici == null || zincirde || Hasar.statlar(verici) == null || EsyaPasifleri.pasifler(verici).isEmpty() && !DURUMLAR.containsKey(verici.getUUID())) {
			return miktar;
		}
		long simdi = verici.level().getGameTime();
		Durum d = durum(verici);
		if (simdi < d.somutBitis) miktar *= (float) (1 + somutGuc(verici));
		if (alan == verici || !EsyaPasifleri.sampiyon(alan) || !KitleKontrol.dostMu(verici, alan)) return miktar;
		d.destekVerilen.put(alan, simdi);
		Statlar st = Hasar.statlar(verici);
		Pasif kutsama = pasif(verici, "kutsama");
		if (kutsama != null) {
			for (LivingEntity e : new LivingEntity[] {verici, alan}) {
				Statlar es = Hasar.statlar(e);
				if (es != null) es.geciciEkle("saldiriHizi", "kutsama", kutsama.d("saldiriHizi"), kutsama.tick("sure"), simdi);
				KUTSAMA.put(e.getUUID(), new double[] {simdi + kutsama.tick("sure"), kutsama.d("isabet")});
			}
		}
		Pasif akinti = pasif(verici, "akinti");
		if (akinti != null) {
			for (LivingEntity e : new LivingEntity[] {verici, alan}) {
				Statlar es = Hasar.statlar(e);
				if (es == null) continue;
				es.geciciEkle("ap", "akinti", akinti.d("ap"), akinti.tick("sure"), simdi);
				es.geciciEkle("yetenekHizi", "akintiAh", akinti.d("yetenekHizi"), akinti.tick("sure"), simdi);
			}
		}
		Pasif mana = pasif(verici, "manaYuku");
		if (mana != null && mana.v().has("dosta") && mana.v().get("dosta").getAsBoolean()) {
			EsyaPasifleri.manaYukuHarca(verici, EsyaPasifleri.durum(verici), mana, alan, simdi);
		}
		Pasif ruh = pasif(verici, "ruhEmme");
		float ruhIyi = 0;
		if (ruh != null && d.ruhYuk >= ruh.d("enAz")) {
			ruhIyi = (float) d.ruhYuk;
			d.ruhYuk = 0;
		}
		Pasif ay = pasif(verici, "yildizLutfu");
		float zincir = ay == null ? 0 : miktar * (float) (kalkanTick < 0 ? ay.d("iyilesmeOrani") : ay.d("kalkanOrani"));
		LivingEntity ikinci = ay == null ? null : yildizHedefi(verici, alan, ay);
		float ruhF = ruhIyi;
		if (ruhF > 0 || zincir > 0) {
			// Zincir/yük iyileştirmesi bağlamsız: veren gücü bir daha uygulanmasın, kancalar kendini tetiklemesin
			ServerPlayer onceki = Destek.verici;
			zincirde = true;
			Destek.verici = null;
			try {
				if (ruhF > 0) Destek.iyilestir(alan, ruhF);
				if (zincir > 0) {
					if (kalkanTick < 0) Destek.iyilestir(ikinci, zincir);
					else Destek.kalkan(ikinci, zincir, kalkanTick, "ayTasi");
					verici.level().sendParticles(ParticleTypes.END_ROD, ikinci.getX(), ikinci.getY(1.0), ikinci.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
				}
			} finally {
				zincirde = false;
				Destek.verici = onceki;
			}
		}
		return miktar;
	}

	/** Yıldız Lütfu: dostun 800 birim yakınındaki, canı en düşük (oran) başka dost şampiyon (veren hariç); yoksa aynı dost. */
	private static LivingEntity yildizHedefi(ServerPlayer verici, LivingEntity alan, Pasif x) {
		LivingEntity en = null;
		double oran = 2;
		for (LivingEntity e : KitleKontrol.alandakiDostlar(verici, alan.position(), LolVeri.blok(x.d("yaricap")), 6)) {
			if (e == verici || e == alan || !EsyaPasifleri.sampiyon(e) || !e.isAlive()) continue;
			double o = e.getHealth() / e.getMaxHealth();
			if (o < oran) {
				oran = o;
				en = e;
			}
		}
		return en == null ? alan : en;
	}

	// --- Kitle kontrol (KitleKontrol.kkBildir) ----------------------------------------------------------------------

	/** Bir kitle kontrol uygulandı: rakip şampiyonu hareketsizleştirince Buyruk (Savunmasız) ve Denetim (yuva öğrenilir). */
	public static void kitleKontrol(LivingEntity e, Entity kaynak, int tick, boolean hareketsiz) {
		if (!hareketsiz || tick <= 0) return;
		ServerPlayer sahip = kaynak instanceof ServerPlayer sp ? sp : Runler.baglamdaki();
		if (sahip == null || e == sahip || !EsyaPasifleri.sampiyon(e) || !KitleKontrol.dusmanMi(sahip, e)) return;
		long simdi = sahip.level().getGameTime();
		Pasif buyruk = pasif(sahip, "buyruk");
		if (buyruk != null) {
			double[] s = SAVUNMASIZ.computeIfAbsent(e, k -> new double[2]);
			s[0] = Math.max(s[0], simdi + buyruk.tick("sure")); // yeni hareketsizleştirme süreyi uzatır
			s[1] = buyruk.d("carpan");
			sahip.level().sendParticles(new DustParticleOptions(0xFFC040, 1.0F), e.getX(), e.getY() + e.getBbHeight() + 0.3, e.getZ(), 8, 0.3, 0.1, 0.3, 0);
		}
		if (pasif(sahip, "denetim") != null) {
			Durum d = durum(sahip);
			int yuva = d.suankiTick == simdi && d.suankiYuva >= 0 ? d.suankiYuva : EsyaPasifleri.durum(sahip).sonSlot;
			if (yuva >= 0 && yuva <= 3) d.hareketsizYuvalar.add(yuva);
		}
	}

	/** Hedef Savunmasız mı (testler)? */
	public static boolean savunmasiz(LivingEntity e) {
		return gelenCarpan(e) > 1;
	}

	// --- Katılım (Katilim.oldu) -------------------------------------------------------------------------------------

	/** Şampiyon katılımı: Ölümden Hayat (son 3 sn'de hasar verilen rakip şampiyon ölünce cesetten yayılan iyileştirme dalgası). */
	public static void katilim(ServerPlayer p, LivingEntity olen, int onceTick) {
		Pasif x = pasif(p, "olumdenHayat");
		if (x == null || olen == p || !EsyaPasifleri.sampiyon(olen) || p.isAlliedTo(olen) || onceTick > x.tick("pencere")) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi < d.olumdenHazir) return;
		d.olumdenHazir = simdi + x.tick("bekleme");
		Statlar st = Hasar.statlar(p);
		double iyi = x.d("sabit") + x.d("apOrani") * (st == null ? 0 : st.ap());
		ServerLevel level = p.level();
		Vec3 merkez = olen.position();
		double r = LolVeri.blok(x.d("yaricap"));
		int adim = 5, sure = Math.max(adim, x.tick("yayilma"));
		Set<LivingEntity> iyilesen = new HashSet<>();
		for (int t = 0; t <= sure; t += adim) {
			double yaricap = r * Math.max(0.15, t / (double) sure);
			Zamanlayici.sonra(level, Math.max(1, t), () -> {
				if (p.isRemoved()) return;
				for (LivingEntity e : KitleKontrol.alandakiDostlar(p, merkez, yaricap, 4)) {
					if (!EsyaPasifleri.sampiyon(e) && e != p || !iyilesen.add(e)) continue;
					Baglam.icinde(p, () -> Destek.iyilestir(e, (float) iyi));
				}
				for (int i = 0; i < 16; i++) {
					double a = i * Math.PI / 8;
					level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, merkez.x + Math.cos(a) * yaricap, merkez.y + 0.3, merkez.z + Math.sin(a) * yaricap, 1, 0, 0, 0, 0);
				}
			});
		}
		level.playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.7F);
	}

	// --- Tick ---------------------------------------------------------------------------------------------------------

	/** {@link EsyaPasifleri#tick}: oyuncu döngüsünden sonra. */
	public static void tick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (EsyaPasifleri.pasifler(p).isEmpty()) continue;
			HataKalkani.calistir("büyücü eşyaları (" + p.getScoreboardName() + ")", () -> oyuncuTick(p));
		}
		if (!YANMALAR.isEmpty() && !HataKalkani.calistir("eşya: kötü alev", () -> yanmaTick(server))) YANMALAR.clear();
		if (server.getTickCount() % 20 == 0) temizlik();
	}

	private static void temizlik() {
		ISARETLER.entrySet().removeIf(en -> {
			en.getValue().removeIf(i -> en.getKey().level().getGameTime() >= i.bitis);
			return en.getValue().isEmpty() || en.getKey().isRemoved();
		});
		SAVUNMASIZ.entrySet().removeIf(en -> en.getKey().isRemoved() || en.getKey().level().getGameTime() >= en.getValue()[0]);
		LANET.entrySet().removeIf(en -> en.getKey().isRemoved() || en.getKey().level().getGameTime() > en.getValue()[1]);
	}

	private static void oyuncuTick(ServerPlayer p) {
		Statlar st = Hasar.statlar(p);
		if (st == null || !p.isAlive() || p.isSpectator()) return;
		long simdi = p.level().getGameTime();
		Durum d = durum(p);
		// Zamansız: dakikada bir yük; 10. yükte seviye
		Pasif z = pasif(p, "zamansiz");
		if (z != null && d.zamansizYuk < z.d("enFazla")) {
			if (d.zamansizSonraki < 0) d.zamansizSonraki = simdi + z.tick("aralik");
			else if (simdi >= d.zamansizSonraki) zamansizYukle(p, st, d, z, simdi);
		}
		// Boşluk Yozlaşması: en fazla yükteyken tüm can çalma (yakın %10, uzak %6)
		Pasif bosluk = pasif(p, "boslukYozlasmasi");
		if (bosluk != null && boslukYuk(p, bosluk, simdi) >= bosluk.d("enFazla")) {
			st.geciciEkle("tumCanCalma", "boslukCalma", EsyaPasifleri.yakin(st) ? bosluk.d("canCalmaYakin") : bosluk.d("canCalmaUzak"), 2, simdi);
		}
		// Kara Ateş: yanan büyük hedef başına YG yüzdesi
		Pasif alev = pasif(p, "kotuAlev");
		st.kaliciAyarla("apCarpan", "karaAtes", alev == null ? 0 : yananSayisi(p) * alev.d("apYuzdeHedefBasi"));
		// Uyum: sen ya da son 3 sn'de desteklediğin dost savaştayken saniyede bir en yaralı dosta iyileşme
		Pasif uyum = pasif(p, "uyum");
		if (uyum != null && simdi >= d.uyumSonraki) uyumTick(p, st, d, uyum, simdi);
		d.destekVerilen.entrySet().removeIf(en -> simdi - en.getValue() > 20 * 10 || !en.getKey().isAlive());
	}

	/** Zamansız'a bir yük ekler (testler de çağırır); dolunca bir seviye (TP korunur, seviye sınırı aynı). */
	public static void zamansizYukle(ServerPlayer p, Statlar st, Durum d, Pasif z, long simdi) {
		d.zamansizYuk++;
		d.zamansizSonraki = simdi + z.tick("aralik");
		statGuncelle(p, st);
		if (d.zamansizYuk >= z.d("enFazla") && st.seviye < st.azamiSeviye) {
			st.seviye++;
			st.puanVer();
			p.sendOverlayMessage(Component.translatable("sampiyonlar.seviye.atladi", st.seviye, st.puan).withStyle(ChatFormatting.GOLD));
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.2F);
		}
		StatMotoru.uygula(p, st);
	}

	private static void uyumTick(ServerPlayer p, Statlar st, Durum d, Pasif x, long simdi) {
		boolean savas = EsyaPasifleri.savasta(EsyaPasifleri.durum(p), simdi);
		if (!savas) {
			for (Map.Entry<LivingEntity, Long> en : d.destekVerilen.entrySet()) {
				if (simdi - en.getValue() > x.tick("pencere")) continue;
				if (en.getKey() instanceof ServerPlayer dp && Hasar.statlar(dp) != null && EsyaPasifleri.savasta(EsyaPasifleri.durum(dp), simdi)) {
					savas = true;
					break;
				}
			}
		}
		if (!savas) return;
		LivingEntity en = null;
		double oran = 2;
		for (LivingEntity e : KitleKontrol.alandakiDostlar(p, p.position(), LolVeri.blok(x.d("yaricap")), 6)) {
			if (!EsyaPasifleri.sampiyon(e) || !e.isAlive()) continue;
			double o = e.getHealth() / e.getMaxHealth();
			if (o < oran) {
				oran = o;
				en = e;
			}
		}
		if (en == null || oran >= 1) return;
		d.uyumSonraki = simdi + Math.max(1, x.tick("aralik"));
		LivingEntity hedef = en;
		Baglam.icinde(p, () -> Destek.iyilestir(hedef, (float) (st.maxMana() * x.d("maxManaOrani"))));
	}

	private static void yanmaTick(MinecraftServer server) {
		List<Runnable> isler = new ArrayList<>();
		for (Iterator<Yanma> it = YANMALAR.iterator(); it.hasNext();) {
			Yanma y = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(y.kaynak);
			long simdi = y.hedef.level().getGameTime();
			if (p == null || !com.kuzencraft.sampiyonlar.mac.Mac.canliMi(y.hedef) || simdi > y.bitis) {
				it.remove();
				continue;
			}
			if (simdi <= y.baslangic || (simdi - y.baslangic) % y.aralik != 0) continue;
			double h = y.tik + (canavar(y.hedef) ? y.canavarEk : 0);
			isler.add(() -> Hasar.procHasar(p, y.hedef, h, Hasar.Tur.BUYU));
			if (y.hedef.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, y.hedef.getX(), y.hedef.getY(0.6), y.hedef.getZ(), 2, 0.25, 0.4, 0.25, 0.01);
			}
		}
		isler.forEach(Runnable::run);
	}

	// --- Etkinler (EsyaPasifleri.kullan) ------------------------------------------------------------------------------

	/** Eşya tuşu (5-0). @return hata ({@code Ceviri.kod}) ya da null */
	public static String kullan(ServerPlayer p, JsonObject a, long simdi) {
		ServerLevel level = p.level();
		switch (a.get("tip").getAsString()) {
			case "savasMarsi" -> {
				for (LivingEntity e : KitleKontrol.alandakiDostlar(p, p.position(), LolVeri.blok(d(a, "yaricap")), 6)) {
					Statlar es = Hasar.statlar(e);
					if (es != null && (e == p || EsyaPasifleri.sampiyon(e))) es.geciciEkle("hareket", "savasMarsi", d(a, "hareket"), tick(a, "sure"), simdi);
				}
				Statlar st = Hasar.statlar(p);
				if (st != null) st.geciciEkle("hareket", "savasMarsi", d(a, "hareket"), tick(a, "sure"), simdi);
				level.sendParticles(ParticleTypes.NOTE, p.getX(), p.getY(2.0), p.getZ(), 12, 1.5, 0.3, 1.5, 1);
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
			}
			case "arit" -> {
				LivingEntity h = Hedefleme.nisanAlinanDost(p, LolVeri.blok(d(a, "menzil")));
				LivingEntity hedef = h != null && EsyaPasifleri.sampiyon(h) ? h : p;
				KitleKontrol.arindir(hedef);
				double iyi = LolVeri.seviyeArasi(d(a, "iyilesmeSv1"), d(a, "iyilesmeSv18"), seviye(hedef));
				Baglam.icinde(p, () -> Destek.iyilestir(hedef, (float) iyi));
				level.sendParticles(ParticleTypes.END_ROD, hedef.getX(), hedef.getY(1.0), hedef.getZ(), 15, 0.3, 0.6, 0.3, 0.05);
				level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.6F);
			}
			case "simsek" -> {
				LivingEntity h = Hedefleme.nisanAlinan(p, LolVeri.blok(d(a, "menzil")));
				if (h == null || !EsyaPasifleri.sampiyon(h)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.simsek_hedef_yok");
				Statlar st = Hasar.statlar(p);
				double hasar = LolVeri.seviyeArasi(d(a, "hasarSv1"), d(a, "hasarSv18"), seviye(p)) + d(a, "apOrani") * (st == null ? 0 : st.ap());
				Baglam.icinde(p, () -> {
					Hasar.procHasar(p, h, hasar, Hasar.Tur.BUYU);
					if (h.isAlive()) KitleKontrol.yavaslat(h, tick(a, "yavasSure"), d(a, "yavaslatma"));
				});
				Vec3 bas = p.getEyePosition(), son = h.getBoundingBox().getCenter();
				for (int i = 0; i <= 12; i++) {
					Vec3 c = bas.lerp(son, i / 12.0);
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 2, 0.05, 0.05, 0.05, 0);
				}
				level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.5F, 1.8F);
			}
			case "somutMana" -> {
				Durum d = durum(p);
				d.somutBitis = simdi + tick(a, "sure");
				Statlar st = Hasar.statlar(p);
				if (st != null) st.geciciEkle("manaBedeliArtis", "somutMana", d(a, "manaBedeliArtis"), tick(a, "sure"), simdi);
				level.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY(1.0), p.getZ(), 30, 0.5, 0.8, 0.5, 0.5);
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.8F);
			}
			case "roketKusagi" -> {
				String h = roketKusagi(p, a, simdi);
				if (h != null) return h;
			}
			default -> {
				return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.aktif_yok");
			}
		}
		return null;
	}

	/** Somut Mana sürüyor mu (testler)? */
	public static boolean somutManada(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d != null && p.level().getGameTime() < d.somutBitis;
	}

	/**
	 * Ses Ötesi: bakılan yatay yöne atılma (yere bağlı/köklüyken olmaz), yolundaki düşmanlara hasar; varınca (ya da atılma
	 * kesilince) öne yay biçiminde roketler: ilk düşmana ya da araziye çarpan roket patlar. Her düşman bir kez, aynı
	 * düşman 3 sn'de bir.
	 */
	private static String roketKusagi(ServerPlayer p, JsonObject a, long simdi) {
		if (com.kuzencraft.sampiyonlar.champion.AtilmaEngeli.yereBagliMi(p) || KitleKontrol.kokluMu(p) || KitleKontrol.hareketKilitli(p)) {
			return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.atilamaz");
		}
		Vec3 yon = Hedefleme.duzBakis(p);
		Vec3 bas = p.position().add(0, 0.5, 0);
		Vec3 son = Hedefleme.isinSonu(p, bas, yon, LolVeri.blok(d(a, "atilma")));
		Vec3 nokta = son.subtract(yon.scale(Math.min(0.5, son.distanceTo(bas)))).add(0, -0.5, 0);
		Statlar st = Hasar.statlar(p);
		double hasar = d(a, "sabit") + d(a, "apOrani") * (st == null ? 0 : st.ap());
		Set<LivingEntity> vurulan = new HashSet<>();
		double r = LolVeri.blok(d(a, "atilmaYaricap"));
		double hiz = Math.max(0.3, d(a, "mcAtilmaHizi"));
		int maks = (int) Math.ceil(nokta.distanceTo(p.position()) / hiz) + 6;
		boolean[] atildi = {false};
		Runnable roketler = () -> {
			if (atildi[0] || !p.isAlive()) return;
			atildi[0] = true;
			roketAt(p, a, yon, hasar, vurulan);
		};
		Hareket.atil(p, nokta, hiz, maks, e -> roketler.run(), konum -> {
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, konum, r + 0.5, 2.5)) roketVur(p, e, hasar, vurulan);
			p.level().sendParticles(ParticleTypes.FLAME, konum.x, konum.y + 0.3, konum.z, 3, 0.15, 0.1, 0.15, 0.01);
		});
		Zamanlayici.sonra(p, maks + 1, roketler); // atılma kesildiyse de roketler çıkar
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 0.9F);
		return null;
	}

	private static void roketAt(ServerPlayer p, JsonObject a, Vec3 yon, double hasar, Set<LivingEntity> vurulan) {
		ServerLevel level = p.level();
		int n = Math.max(1, (int) d(a, "roket"));
		double yay = Math.toRadians(d(a, "yayAcisi"));
		double menzil = LolVeri.blok(d(a, "roketMenzil"));
		double patlama = LolVeri.blok(d(a, "patlamaYaricap"));
		Vec3 bas = p.position().add(0, 1.0, 0);
		double aci0 = Math.atan2(yon.z, yon.x);
		for (int i = 0; i < n; i++) {
			double aci = aci0 + (n == 1 ? 0 : yay * (i / (double) (n - 1) - 0.5));
			Vec3 y = new Vec3(Math.cos(aci), 0, Math.sin(aci));
			List<LivingEntity> hat = Hedefleme.cizgidekiDusmanlar(p, bas, y, menzil, 0.4);
			Vec3 duvar = Hedefleme.isinSonu(p, bas, y, menzil);
			Vec3 carpma = !hat.isEmpty() ? hat.get(0).getBoundingBox().getCenter() : duvar.distanceTo(bas) < menzil - 0.05 ? duvar : null;
			Vec3 iz = carpma == null ? bas.add(y.scale(menzil)) : carpma;
			for (int k = 1; k <= 10; k++) {
				Vec3 c = bas.lerp(iz, k / 10.0);
				level.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			}
			if (carpma == null || Mermi.engellendi(level, bas, carpma, p)) continue;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, carpma, patlama, 2.5)) roketVur(p, e, hasar, vurulan);
			level.sendParticles(ParticleTypes.EXPLOSION, carpma.x, carpma.y, carpma.z, 1, 0, 0, 0, 0);
		}
		level.playSound(null, bas.x, bas.y, bas.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	private static void roketVur(ServerPlayer p, LivingEntity e, double hasar, Set<LivingEntity> vurulan) {
		if (e instanceof Yapi || !e.isAlive() || vurulan.contains(e)) return;
		long simdi = p.level().getGameTime();
		Map<Integer, Long> bekleme = ROKET.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
		bekleme.values().removeIf(t -> t < simdi);
		Long hazir = bekleme.get(e.getId());
		if (hazir != null && simdi < hazir) return;
		vurulan.add(e);
		JsonObject a = aktif("roketKusagi", p);
		bekleme.put(e.getId(), simdi + (a == null ? 60 : tick(a, "hedefBekleme")));
		// Alan hasarı: yetenek isabeti gibi işler (büyü kalkanına takılır; wiki "spell effects")
		Baglam.icinde(p, () -> Hasar.ver(p, e, hasar, Hasar.Tur.BUYU, false));
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("EsyaPasifleriBuyucu", EsyaPasifleriBuyucu::sifirla); } // sıfırlama defteri
}
