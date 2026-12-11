package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Kanama;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.EjderRuhu;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.EtkiPayload;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Etki toplayıcı (Ar-Ge 23 A1; LoL'deki güçlendirme/zayıflatma çubuğunun verisi): bir birimin üstündeki bütün etkin
 * güçlendirme ve zayıflatmaları tek listede toplar. Her kaynak bir {@link Saglayici}: orman güçleri, Baron Eli, Ejderha Yönü,
 * ejderha yükleri ve ruh beklemesi, karışımlar, eşya pasifleri, rün yükleri, kitle kontrol, süreli stat bonusları
 * ({@code Statlar.geciciler}: Ağır Yara, direnç kırma, Tutuşturma, Bitkinlik ve yeteneklerin hız/direnç bonusları),
 * süreli hasar yığınları (kanama, zehir, yanma). Yeni kaynak tek satır: {@code EtkiListesi.saglayici("ad", (e, t) -> ...)}.
 * <p>
 * Oyuncuya {@link #ARALIK} tick'te bir tek {@link EtkiPayload} gider: kendi etkileri ve incelenen birimin
 * ({@code IstatistikBilgisi}: nişangahtaki birim) etkileri; yalnız değişince ({@link DegisinceGonder}; karşılaştırma bitiş
 * zamanıyla, kalan süre her pakette değişse de). İncelenen rakip yalnız görülürken (istatistik kutusundaki sis süzgeci).
 * Sessiz mod: şampiyonu olmayana paket gitmez. Etkinin toplam süresi kaynak vermezse ilk görüldüğü andaki kalan sayılır
 * (yenilenince yeniden).
 */
public final class EtkiListesi {
	/** Gönderme aralığı (tick). */
	public static final int ARALIK = 5;
	/** Bir birimde en çok bu kadar etki gider (çubuk taşmasın). */
	public static final int EN_COK = 16;

	/** Kaynak: birimin etkilerini toplayıcıya ekler. */
	@FunctionalInterface
	public interface Saglayici {
		void topla(LivingEntity e, Toplayici t);
	}

	/** Toplanan bir etki (sağlayıcı alanlarını doldurur). */
	public static final class Yeni {
		final String id;
		final boolean guclendirme;
		int kalan, toplam, yuk;
		String ikon, ad, aciklama;
		final List<String> arg = new ArrayList<>();

		Yeni(String id, boolean guclendirme, int kalan) {
			this.id = id;
			this.guclendirme = guclendirme;
			this.kalan = kalan;
			this.ikon = id;
			this.ad = "sampiyonlar.etki." + id;
			this.aciklama = ad + ".aciklama";
		}

		/** Toplam süre (tick; saat gölgesi). Verilmezse ilk görüldüğü andaki kalan. */
		public Yeni toplam(int t) {
			toplam = t;
			return this;
		}

		public Yeni yuk(int y) {
			yuk = y;
			return this;
		}

		/** İkon anahtarı: {@code textures/gui/etki/<ikon>.png}; {@code esya:<id>} eşya ikonu. */
		public Yeni ikon(String i) {
			ikon = i;
			return this;
		}

		/** Ad ve açıklama çeviri anahtarları. */
		public Yeni metin(String ad, String aciklama) {
			this.ad = ad;
			this.aciklama = aciklama;
			return this;
		}

		/** Açıklamanın argümanı (önceden biçimlenmiş). */
		public Yeni arg(Object a) {
			arg.add(String.valueOf(a));
			return this;
		}
	}

	/** Sağlayıcıların eklediği etkileri biriktirir. */
	public static final class Toplayici {
		final List<Yeni> liste = new ArrayList<>();

		/** Güçlendirme; {@code kalan} tick, süresizse -1. */
		public Yeni guclendirme(String id, int kalan) {
			Yeni y = new Yeni(id, true, kalan);
			liste.add(y);
			return y;
		}

		/** Zayıflatma; {@code kalan} tick, süresizse -1. */
		public Yeni zayiflatma(String id, int kalan) {
			Yeni y = new Yeni(id, false, kalan);
			liste.add(y);
			return y;
		}
	}

	private static final Map<String, Saglayici> SAGLAYICILAR = new LinkedHashMap<>();
	private static final DegisinceGonder GIDEN = new DegisinceGonder();
	/** birim → (etki → {son kalan, toplam}): kaynağın bilmediği toplam süre. */
	private static final Map<LivingEntity, Map<String, int[]>> TOPLAM = new WeakHashMap<>();

	private EtkiListesi() {}

	/** Yeni etki kaynağı kaydet (aynı adla yeniden çağrılırsa yerini alır). Sıra = çubuktaki sıra. */
	public static void saglayici(String ad, Saglayici s) {
		SAGLAYICILAR.put(ad, s);
	}

	/** Sağlayıcıyı kaldır (testler). */
	public static void saglayiciKaldir(String ad) {
		SAGLAYICILAR.remove(ad);
	}

	public static void init() {
		saglayici("orman", EtkiListesi::orman);
		saglayici("epik", EtkiListesi::epik);
		saglayici("karisim", EtkiListesi::karisim);
		saglayici("esya", EtkiListesi::esya);
		saglayici("esyaZehri", EtkiListesi::esyaZehri);
		saglayici("run", EtkiListesi::run);
		saglayici("kk", EtkiListesi::kk);
		saglayici("gecici", EtkiListesi::gecici);
		saglayici("kanama", EtkiListesi::kanama);
		saglayici("gorev", EtkiListesi::gorev);
		ServerTickEvents.END_SERVER_TICK.register(sv -> {
			if (sv.getTickCount() % ARALIK == 4) gonder(sv);
		});
		com.kuzencraft.sampiyonlar.champion.OyuncuCikisi.dinle("etki listesi", GIDEN::unut);
	}

	// --- Toplama ---------------------------------------------------------------------------------------------------

	/** Birimin etkileri (sağlayıcı sırasıyla; aynı kimlik birleşir: en uzun kalan, en çok yük). */
	public static List<EtkiPayload.Etki> topla(LivingEntity e) {
		if (e == null || !e.isAlive()) return List.of();
		Toplayici t = new Toplayici();
		for (Saglayici s : SAGLAYICILAR.values()) {
			try {
				s.topla(e, t);
			} catch (RuntimeException ex) {
				com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.warn("Etki sağlayıcısı hata verdi", ex);
			}
		}
		Map<String, Yeni> birlesik = new LinkedHashMap<>();
		for (Yeni y : t.liste) {
			Yeni o = birlesik.get(y.id);
			if (o == null) birlesik.put(y.id, y);
			else {
				if (y.kalan < 0 || o.kalan >= 0 && y.kalan > o.kalan) o.kalan = y.kalan;
				o.yuk = Math.max(o.yuk, y.yuk);
				o.toplam = Math.max(o.toplam, y.toplam);
				if (o.arg.isEmpty()) o.arg.addAll(y.arg);
			}
		}
		Map<String, int[]> izler = TOPLAM.computeIfAbsent(e, k -> new java.util.HashMap<>());
		izler.keySet().retainAll(birlesik.keySet());
		List<EtkiPayload.Etki> sonuc = new ArrayList<>();
		for (Yeni y : birlesik.values()) {
			if (y.kalan == 0) continue; // süresi geçmiş (ör. sıfırlanmamış rün yükü)
			int toplam = y.toplam;
			if (y.kalan > 0) {
				int[] iz = izler.get(y.id);
				if (iz == null || y.kalan > iz[0]) iz = new int[] {y.kalan, y.kalan};
				iz[0] = y.kalan;
				iz[1] = Math.max(iz[1], y.kalan);
				izler.put(y.id, iz);
				if (toplam <= 0) toplam = iz[1];
			}
			sonuc.add(new EtkiPayload.Etki(y.id, y.guclendirme, Math.max(-1, y.kalan), Math.max(toplam, y.kalan), y.yuk, y.ikon, y.ad,
					y.aciklama, List.copyOf(y.arg)));
			if (sonuc.size() >= EN_COK) break;
		}
		return sonuc;
	}

	// --- Gönderme --------------------------------------------------------------------------------------------------

	public static void gonder(MinecraftServer sv) {
		int simdi = sv.getTickCount();
		for (ServerPlayer o : sv.getPlayerList().getPlayers()) {
			if (!ServerPlayNetworking.canSend(o, EtkiPayload.TYPE)) continue;
			EtkiPayload p = paket(o);
			if (p == null) continue;
			// Karşılaştırma bitiş zamanıyla: kalan her pakette azalır ama içerik değişmediyse yeniden gitmesin
			if (GIDEN.gerekli(o, p.anahtar(simdi), simdi)) ServerPlayNetworking.send(o, p);
		}
	}

	/** Bu oyuncuya gidecek paket; şampiyonu yoksa null (sessiz mod). */
	public static EtkiPayload paket(ServerPlayer o) {
		PlayerState s = AbilityManager.durum(o);
		if (s == null || s.statlar == null) return null;
		List<EtkiPayload.Etki> kendi = o.isSpectator() ? List.of() : topla(o);
		int hedef = IstatistikBilgisi.incelenen(o);
		List<EtkiPayload.Etki> hedefEtki = List.of();
		if (hedef >= 0) {
			Entity e = o.level().getEntity(hedef);
			if (IstatistikBilgisi.gorunurHedef(o, e)) hedefEtki = topla((LivingEntity) e);
			else hedef = -1;
		}
		return new EtkiPayload(kendi, hedef, hedefEtki);
	}

	public static void temizle() {
		GIDEN.temizle();
		TOPLAM.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("EtkiListesi", EtkiListesi::temizle); } // sıfırlama defteri

	// --- Sağlayıcılar ----------------------------------------------------------------------------------------------

	private static int tick(JsonObject o, String k) {
		return o != null && o.has(k) ? (int) Math.round(o.get(k).getAsDouble() * 20) : 0;
	}

	/** Mavi Bekçi / Kızıl Dikenli güçleri. */
	private static void orman(LivingEntity e, Toplayici t) {
		if (!(e instanceof ServerPlayer p)) return;
		JsonObject v = LolVeri.orman();
		int mavi = Orman.gucKalan(p, "mavi"), kirmizi = Orman.gucKalan(p, "kirmizi");
		if (mavi > 0) t.guclendirme("orman_mavi", mavi).toplam(tick(v.getAsJsonObject("maviGuc"), "sure"));
		if (kirmizi > 0) t.guclendirme("orman_kirmizi", kirmizi).toplam(tick(v.getAsJsonObject("kirmiziGuc"), "sure"));
	}

	/** Baron Eli, Ejderha Yönü, ejderha yükleri, ejderha ruhu ve beklemesi. */
	private static void epik(LivingEntity e, Toplayici t) {
		if (!(e instanceof ServerPlayer p)) return;
		JsonObject v = LolVeri.epik();
		int el = Epikler.baronEliKalan(p);
		if (el > 0) t.guclendirme("baron_eli", el).toplam(tick(v.getAsJsonObject("baron").getAsJsonObject("el"), "sure"));
		int yon = Epikler.yonKalan(p);
		if (yon > 0) t.guclendirme("ejderha_yonu", yon).toplam(tick(v.getAsJsonObject("kadim").getAsJsonObject("yon"), "sure"));
		String takim = Takimlar.takimi(p);
		if (takim == null) return;
		for (Map.Entry<String, Integer> en : Epikler.yukler(takim).entrySet()) {
			if (en.getValue() <= 0) continue;
			t.guclendirme("ejder_" + en.getKey(), -1).yuk(en.getValue()).ikon("ejder_" + en.getKey())
					.metin("sampiyonlar.ejder." + en.getKey(), "sampiyonlar.ejder." + en.getKey() + ".aciklama");
		}
		String ruh = Epikler.ruh(takim);
		if (ruh != null) {
			int bekleme = EjderRuhu.beklemeKalan(p, ruh);
			// Ruh güçlendirmesi süresiz; etkisi beklemedeyse bekleme süresi saat gölgesi olarak
			t.guclendirme("ruh_" + ruh, bekleme > 0 ? bekleme : -1).ikon("ruh_" + ruh)
					.metin("sampiyonlar.etki.ruh." + ruh, "sampiyonlar.ejder." + ruh + ".aciklama");
		}
	}

	/** İçilen karışım (eşya ikonuyla). */
	private static void karisim(LivingEntity e, Toplayici t) {
		if (!(e instanceof ServerPlayer p)) return;
		String id = Karisimlar.etkin(p);
		int kalan = Karisimlar.kalan(p);
		if (id.isEmpty() || kalan <= 0) return;
		t.guclendirme("karisim", kalan).ikon("esya:" + id).metin("sampiyonlar.esya." + id, "sampiyonlar.esya." + id + ".aciklama");
	}

	/** Eşya pasifleri: Büyü Kılıcı hazır, Öfke yükü (süreli kısmı {@link #gecici}'den birleşir). */
	private static void esya(LivingEntity e, Toplayici t) {
		if (!(e instanceof ServerPlayer p)) return;
		long simdi = p.level().getGameTime();
		EsyaPasifleri.Durum d = EsyaPasifleri.durum(p);
		EsyaPasifleri.Pasif kilic = EsyaPasifleri.pasif(p, "buyuKilici");
		if (kilic != null && d.buyuKiliciBitis > simdi) {
			t.guclendirme("buyuKilici", (int) (d.buyuKiliciBitis - simdi)).ikon("esya:" + kilic.esya())
					.metin("sampiyonlar.esya." + kilic.esya(), "sampiyonlar.etki.buyuKilici.aciklama");
		}
		EsyaPasifleri.Pasif ofke = EsyaPasifleri.pasif(p, "ofke");
		if (ofke != null && d.ofkeYuk > 0 && d.ofkeBitis > simdi) {
			t.guclendirme("ofke", (int) (d.ofkeBitis - simdi)).yuk(d.ofkeYuk).ikon("esya:" + ofke.esya())
					.metin("sampiyonlar.esya." + ofke.esya(), "sampiyonlar.esya." + ofke.esya() + ".aciklama");
		}
	}

	/** Rakibin eşyasından gelen zayıflatma: Kalkan Kıran zehri (şampiyon, kukla ya da başka birimde; süresi ve oranı kaynaktan). */
	private static void esyaZehri(LivingEntity e, Toplayici t) {
		EsyaPasifleriNisanci.ZehirGorunumu z = EsyaPasifleriNisanci.zehir(e);
		if (z == null) return;
		t.zayiflatma("kalkan_zehri", z.kalan()).ikon("esya:" + z.esya())
				.metin("sampiyonlar.esya." + z.esya(), "sampiyonlar.etki.kalkan_zehri.aciklama").arg(yuzde(z.oran()));
	}

	/** Rün yükleri: Fatih, Ölümcül Tempo (LoL'de güçlendirme çubuğunda yük sayısıyla). */
	private static void run(LivingEntity e, Toplayici t) {
		if (!(e instanceof ServerPlayer p)) return;
		long simdi = p.level().getGameTime();
		Runler.Durum d = Runler.durum(p);
		if (d.fatih > 0 && d.fatihBitisi() > simdi) {
			t.guclendirme("run_fatih", (int) (d.fatihBitisi() - simdi)).yuk(d.fatih).ikon("run:fatih")
					.metin("sampiyonlar.run.fatih", "sampiyonlar.run.fatih.aciklama");
		}
		if (d.tempo > 0) {
			// Süresi Statlar'daki "run_tempo" bonusundan birleşir
			t.guclendirme("run_tempo", 0).yuk(d.tempo).ikon("run:olumcul_tempo")
					.metin("sampiyonlar.run.olumcul_tempo", "sampiyonlar.run.olumcul_tempo.aciklama");
		}
	}

	/** Kitle kontrol (LoL'de zayıflatma çubuğunun başında). Yanma (KK.yak) burada değil, süreli hasar sayılır. */
	private static void kk(LivingEntity e, Toplayici t) {
		for (Map.Entry<String, Integer> en : KitleKontrol.kalanlar(e).entrySet()) {
			String tur = en.getKey().equals("azalan") ? "yavas" : en.getKey();
			if (tur.equals("yanma")) t.zayiflatma("yanma", en.getValue()).ikon("yanma");
			else t.zayiflatma("kk_" + tur, en.getValue()).ikon("kk_" + tur);
		}
	}

	/** Statlar'da LoL'de zayıflatma sayılan stat adları. */
	private static final Set<String> KOTU = Set.of("zirhAzaltma", "buyuDirenciAzaltma", "iyilesmeAzaltma", "saldiriHiziAzaltma",
			"hasarCikisAzaltma", "manaBedeliArtis");
	/** Düz (yüzde olmayan) statlar. */
	private static final Set<String> DUZ = Set.of("ad", "ap", "zirh", "buyuDirenci", "hareketDuz", "menzil", "yetenekHizi", "can",
			"canYenilemeDuz", "olumculluk");
	/** Bilinen anahtar → etki kimliği (ikon ve ad bu kimlikle). */
	private static final Map<String, String> BILINEN = Map.of("agirYara", "agir_yara", "dikenler", "agir_yara", "tutusturma",
			"tutusturma", "bitkinlik", "bitkinlik", "run_tempo", "run_tempo", "ofke", "ofke", "arindirma", "arindirma");

	/** Süreli stat bonusları ({@code Statlar.geciciler}). */
	private static void gecici(LivingEntity e, Toplayici t) {
		if (!(e instanceof ServerPlayer p)) return;
		PlayerState s = AbilityManager.durum(p);
		if (s == null || s.statlar == null) return;
		for (Statlar.GeciciGorunum g : s.statlar.geciciler(p.level().getGameTime())) {
			if (g.miktar() == 0 || g.kalan() <= 0) continue;
			int kalan = (int) Math.min(Integer.MAX_VALUE, g.kalan());
			boolean kotu = KOTU.contains(g.stat()) || g.miktar() < 0 && !g.stat().endsWith("Azaltma");
			String bilinen = BILINEN.get(g.anahtar());
			Yeni y;
			if (bilinen != null) {
				y = kotu ? t.zayiflatma(bilinen, kalan) : t.guclendirme(bilinen, kalan);
				if (bilinen.equals("agir_yara") || bilinen.equals("tutusturma")) y.arg(yuzde(g.miktar()));
			} else {
				EsyaPasifleri.Pasif es = EsyaPasifleri.pasif(p, g.anahtar());
				String id = "g_" + g.anahtar();
				y = kotu ? t.zayiflatma(id, kalan) : t.guclendirme(id, kalan);
				y.ikon("stat_" + g.stat()).metin("sampiyonlar.etki.stat." + g.stat(), "sampiyonlar.etki.stat." + g.stat() + ".aciklama")
						.arg(deger(g.stat(), g.miktar()));
				if (es != null) y.ikon("esya:" + es.esya()).metin("sampiyonlar.esya." + es.esya(), y.aciklama);
			}
		}
	}

	/** Ar-Ge 23 B tarafının durumları: Üs Koruması, destek görevi yükü, Orta/Orman görevi bonusları, antrenman modu (salt okuma). */
	private static void gorev(LivingEntity e, Toplayici t) {
		if (!(e instanceof ServerPlayer p)) return;
		if (com.kuzencraft.sampiyonlar.mac.UsKorumasi.aktifMi(p)) {
			t.guclendirme("us_korumasi", -1).ikon("stat_hareket")
					.arg(Math.round(com.kuzencraft.sampiyonlar.mac.UsKorumasi.hizOrani(p) * 100));
		}
		String destek = com.kuzencraft.sampiyonlar.mac.DestekGorevi.esyaId(p);
		if (destek != null && com.kuzencraft.sampiyonlar.mac.DestekGorevi.destekEsyasiMi(destek)
				&& !com.kuzencraft.sampiyonlar.mac.DestekGorevi.gorevTamam(p)) {
			t.guclendirme("destek_gorevi", -1).yuk(com.kuzencraft.sampiyonlar.mac.DestekGorevi.yuk(p)).ikon("esya:" + destek)
					.metin("sampiyonlar.esya." + destek, "sampiyonlar.etki.destek_gorevi.aciklama")
					.arg(com.kuzencraft.sampiyonlar.mac.DestekGorevi.gorevAltini(p));
		}
		// Rol görevi stat bonusları: RolGorevi'nin kalıcı stat anahtarlarından okunur (görev tamam ve bonus etkinken görünür)
		PlayerState ps = AbilityManager.durum(p);
		if (ps != null && ps.statlar != null) {
			double orta = ps.statlar.kalici("bonusAdCarpan", "rol_orta");
			if (orta > 0) t.guclendirme("orta_gorevi", -1).ikon("stat_ad").arg(yuzde(orta));
			double orman = ps.statlar.kalici("hareket", "rol_orman_hiz");
			if (orman > 0) t.guclendirme("orman_gorevi", -1).ikon("stat_hareket").arg(yuzde(orman));
		}
		if (com.kuzencraft.sampiyonlar.mac.Antrenman.etkinMi()) {
			t.guclendirme("antrenman", -1);
		}
	}

	/** Süreli hasar yığınları (kanama, zehir, yanma: {@code Kanama}). */
	private static void kanama(LivingEntity e, Toplayici t) {
		for (Kanama.Gorunum g : Kanama.yiginlar(e)) {
			String tur = g.tur() == Hasar.Tur.FIZIKSEL ? "kanama" : g.tur() == Hasar.Tur.BUYU ? "zehir" : "yanma";
			t.zayiflatma(tur + "_" + g.ad(), g.kalan()).yuk(g.adet() > 1 ? g.adet() : 0).ikon(tur)
					.metin("sampiyonlar.etki." + tur, "sampiyonlar.etki." + tur + ".aciklama");
		}
	}

	/** 0.4 → "40" (yüzde işareti çeviride). */
	static String yuzde(double oran) {
		return String.format(Locale.ROOT, "%.0f", Math.abs(oran) * 100);
	}

	/** Statın görünen değeri: düz statlar sayı, öbürleri yüzde; işaretli. */
	static String deger(String stat, double miktar) {
		if (DUZ.contains(stat)) return (miktar >= 0 ? "+" : "-") + String.format(Locale.ROOT, "%.0f", Math.abs(miktar));
		return (miktar >= 0 || stat.endsWith("Azaltma") ? "" : "-") + yuzde(miktar) + "%";
	}
}
