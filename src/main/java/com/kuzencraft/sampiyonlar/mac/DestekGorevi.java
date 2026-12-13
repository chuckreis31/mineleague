package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Destek görev eşyası zinciri (B1; lol/ekonomi.json → destekGorevi):
 * Dünya Atlası → (400g) Rünik Pusula (3 totem şarjı) → (800g) Dünyaların Ödülü (4 totem şarjı)
 * → 5 son yükseltmeden birine bedava yükseltme. Totem şarjları üssün fıskiyesine dönünce dolar.
 */
public final class DestekGorevi {
	private DestekGorevi() {}

	private static final class Durum {
		int yuk;
		int sonrakiYukTick;
		int gorevAltini;
		int totemSarj;
		double pasifAltinKesir;
		int sonDurmeTick = -1;
		boolean baslatildi;
		/** Son yetenek kullanımı henüz dürtme yükü harcamadı (LoL: yük "saldırı ya da yetenek başına bir kez" harcanır). */
		boolean yetenekHakki;
		/** Şarjı en son doldurulan destek eşyası: yeni eşya/yükseltme bir kez doldurur (0 şarj ile "hiç dolmadı"yı ayırır), sonrası yalnız fıskiyede. */
		String totemEsya;
	}

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();

	private static JsonObject v() {
		return LolVeri.ekonomi().getAsJsonObject("destekGorevi");
	}

	private static double d(String k) {
		return v().get(k).getAsDouble();
	}

	private static int yukAralikTick() {
		return (int) Math.round(d("yukAralik") * 20);
	}

	private static int azamiYuk() {
		return (int) d("azamiYuk");
	}

	private static int odulEsik() {
		return (int) d("odulEsik");
	}

	private static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	public static void sifirla() {
		DURUMLAR.clear();
	}

	// --- Public okuma metotları (ETKİ) ------------------------------------------------------------------

	/** Oyuncunun mevcut destek görevi yükü (0..3). */
	public static int yuk(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d == null ? 0 : d.yuk;
	}

	/** Görevden biriktirilen altın (0..800). */
	public static int gorevAltini(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d == null ? 0 : d.gorevAltini;
	}

	/** Eşyanın mevcut totem şarjı (0..4). */
	public static int totemSarji(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d == null ? 0 : d.totemSarj;
	}

	/** Destek görevi (800g) tamamlandı mı? */
	public static boolean gorevTamam(ServerPlayer p) {
		String id = esyaId(p);
		if (destekSonMu(id) || "dunyanin_odulu".equals(id)) return true;
		return gorevAltini(p) >= odulEsik();
	}

	// --- Eşya tanımlama & envanter kancaları ----------------------------------------------------------

	public static boolean destekEsyasiMi(String id) {
		JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
		if (e == null) return false;
		return e.has("destekGorevi") || e.has("destekSon") && e.get("destekSon").getAsBoolean();
	}

	public static boolean destekSonMu(String id) {
		JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
		return e != null && e.has("destekSon") && e.get("destekSon").getAsBoolean();
	}

	public static boolean totemliDestekEsyasi(String id) {
		JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
		return e != null && e.has("totemSarj") && e.get("totemSarj").getAsInt() > 0;
	}

	/** Oyuncunun envanterindeki ilk destek eşyasının kimliği, yoksa null. */
	public static String esyaId(ServerPlayer p) {
		Mac.Istatistik s = Mac.istatistik(p);
		if (s == null) return null;
		for (int i = 0; i < Dukkan.yuvaSayisi(); i++) {
			String id = s.esyalar.get(i);
			if (destekEsyasiMi(id)) return id;
		}
		return null;
	}

	/** Eşya envanterde değişince Dukkan.statlariUygula çağırır. */
	public static void esyaDegisti(ServerPlayer p) {
		Mac.Istatistik s = Mac.istatistik(p);
		if (s == null) return;
		int yuva = -1;
		String id = null;
		for (int i = 0; i < Dukkan.yuvaSayisi(); i++) {
			if (destekEsyasiMi(s.esyalar.get(i))) {
				yuva = i;
				id = s.esyalar.get(i);
				break;
			}
		}
		if (id == null) {
			Durum d = DURUMLAR.get(p.getUUID());
			if (d != null) {
				d.yuk = 0;
				d.totemSarj = 0;
				d.baslatildi = false;
				d.totemEsya = null;
			}
			return;
		}
		Durum d = durum(p);
		if (!d.baslatildi) {
			d.baslatildi = true;
			d.yuk = 1;
			d.sonrakiYukTick = Mac.oyunSuresi() + yukAralikTick();
		}
		JsonObject e = LolVeri.esya(id);
		if (e != null && e.has("totemSarj")) {
			int maks = e.get("totemSarj").getAsInt();
			if (!id.equals(d.totemEsya)) {
				d.totemEsya = id;
				d.totemSarj = maks;
			} else d.totemSarj = Math.min(maks, d.totemSarj);
			s.adetler[yuva] = d.totemSarj;
		}
		if (destekSonMu(id)) {
			d.gorevAltini = Math.max(d.gorevAltini, odulEsik());
			RolGorevi.destekTamamla(p);
		}
	}

	/** Son yükseltme alındığında mevcut şarjı (veya 4'ü) koru/güncelle. */
	public static void sonAlindi(ServerPlayer p, String id) {
		JsonObject e = LolVeri.esya(id);
		if (e == null || !e.has("totemSarj")) return;
		Durum d = durum(p);
		int maks = e.get("totemSarj").getAsInt();
		if (d.totemSarj <= 0) d.totemSarj = maks;
		yuvayaSarjYaz(p, id, d.totemSarj);
	}

	/** Fıskiyede totem şarjlarını doldur (Dukkan.tick çağırır). */
	public static void totemleriDoldur(ServerPlayer p) {
		Mac.Istatistik s = Mac.istatistik(p);
		if (s == null) return;
		Durum d = DURUMLAR.get(p.getUUID());
		for (int i = 0; i < Dukkan.yuvaSayisi(); i++) {
			JsonObject e = LolVeri.esya(s.esyalar.get(i));
			if (e == null || !e.has("totemSarj")) continue;
			int maks = e.get("totemSarj").getAsInt();
			if (d == null) d = durum(p);
			if (d.totemSarj < maks) d.totemSarj = maks;
			s.adetler[i] = d.totemSarj;
		}
	}

	/** Eşya yuvasına tıklandığında destek eşyasından totem diker. */
	public static String totemKullan(ServerPlayer p, Mac.Istatistik s, int yuva) {
		String id = s.esyalar.get(yuva);
		JsonObject e = LolVeri.esya(id);
		if (e == null || !e.has("totemSarj")) return null;
		Durum d = durum(p);
		if (d.totemSarj <= 0) return Ceviri.kod("sampiyonlar.dukkan.sarj_yok");
		Totem t = Totemler.esyaTotemiKoy(p);
		if (t == null) return Ceviri.kod("sampiyonlar.totem.dikilemez");
		d.totemSarj--;
		s.adetler[yuva] = d.totemSarj;
		Dukkan.gonder(p);
		return null;
	}

	private static void yuvayaSarjYaz(ServerPlayer p, String id, int sarj) {
		Mac.Istatistik s = Mac.istatistik(p);
		if (s == null) return;
		for (int i = 0; i < Dukkan.yuvaSayisi(); i++) {
			if (id.equals(s.esyalar.get(i))) {
				s.adetler[i] = sarj;
				break;
			}
		}
	}

	// --- Tick: pasif altın + yük dolumu ----------------------------------------------------------------

	public static void tick(MinecraftServer server, int oyunTick) {
		double bas = LolVeri.ekonomi().get("pasifAltinBaslangic").getAsDouble() * 20;
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			String id = esyaId(p);
			if (id == null) continue;
			JsonObject e = LolVeri.esya(id);
			Durum d = durum(p);
			if (!d.baslatildi) {
				d.baslatildi = true;
				d.yuk = 1;
				d.sonrakiYukTick = oyunTick + yukAralikTick();
			}
			// Yük dolumu (20 sn'de bir, en fazla 3)
			if (d.yuk < azamiYuk() && oyunTick >= d.sonrakiYukTick) {
				d.yuk++;
				d.sonrakiYukTick = oyunTick + yukAralikTick();
			}
			// Pasif altın akışı (pasifAltin10 / 10 sn -> her 0.5 sn'de yarım saniyelik pay)
			if (!Dukkan.pasifAltinKapali && oyunTick >= bas && oyunTick % 10 == 0 && e != null && e.has("pasifAltin10")) {
				d.pasifAltinKesir += e.get("pasifAltin10").getAsDouble() / 20.0;
				int tam = (int) Math.floor(d.pasifAltinKesir);
				if (tam > 0) {
					Dukkan.destekAltiniVer(p, tam, null); // sessiz + ödül birikimine GV
					d.pasifAltinKesir -= tam;
				}
			}
		}
	}

	// --- Yakındaki dost, minyon infazı ve dürtme altını -----------------------------------------------

	/** 1050 birim içinde canlı bir dost şampiyon (ya da dost kukla) var mı? */
	public static boolean yakindaDost(ServerPlayer p) {
		String takim = Takimlar.takimi(p);
		if (takim == null) return false;
		double r = LolVeri.blok(d("yakindaDostMenzil"));
		if (enYakinDostOyuncu(p) != null) return true;
		for (Kukla k : p.level().getEntitiesOfClass(Kukla.class, p.getBoundingBox().inflate(r, 4, r))) {
			if (k.isAlive() && k.getTeam() != null && takim.equals(k.getTeam().getName()) && k.distanceToSqr(p) <= r * r) {
				return true;
			}
		}
		return false;
	}

	private static ServerPlayer enYakinDostOyuncu(ServerPlayer p) {
		String takim = Takimlar.takimi(p);
		if (takim == null) return null;
		double r = LolVeri.blok(d("yakindaDostMenzil"));
		double enD = r * r;
		ServerPlayer en = null;
		for (ServerPlayer d : Mac.yasayanDostlar(p.level().getServer(), takim)) {
			if (d == p) continue;
			double dist = d.distanceToSqr(p);
			if (dist <= enD) {
				enD = dist;
				en = d;
			}
		}
		return en;
	}

	/**
	 * Destek eşyasının şu an normal vuruşla minyon infaz eşiği (en yüksek canın oranı; yük yok / görev bitti / yakında dost
	 * yoksa 0). {@link #minyonHasar} ve son vuruş göstergesi ({@code stat/SonVurus}) ortak kullanır.
	 */
	public static double minyonInfazEsigi(ServerPlayer p) {
		if (esyaId(p) == null) return 0;
		Durum d = DURUMLAR.get(p.getUUID());
		if (d == null || d.yuk <= 0 || d.gorevAltini >= odulEsik() || !yakindaDost(p)) return 0;
		Statlar st = Hasar.statlar(p);
		return st != null && !st.yakin() ? d("minyonInfazUzak") : d("minyonInfazYakin");
	}

	/** Normal saldırıyla eşik altındaki minyonu infaz et. */
	public static void minyonHasar(ServerPlayer p, Minyon m, boolean otomatik) {
		if (!otomatik || !m.isAlive()) return;
		double esik = minyonInfazEsigi(p);
		if (esik > 0 && m.getHealth() <= m.getMaxHealth() * esik) {
			Hasar.procHasar(p, m, m.getHealth() * d("mcInfazCarpani") + d("mcInfazEk"), Hasar.Tur.GERCEK);
		}
	}

	private static int yukAltini(ServerPlayer p) {
		return "runik_pusula".equals(esyaId(p)) ? (int) d("pusulaAltin") : (int) d("atlasAltin");
	}

	/**
	 * Minyon öldürüldüğünde destek paylaşımını uygular.
	 * @return true ise destek görevi yükü harcanıp altın verildi (normal son vuruş altını verilmemeli)
	 */
	public static boolean minyonOldu(ServerPlayer olduren, Minyon m, int normalAltin) {
		if (esyaId(olduren) == null) return false;
		Durum d = durum(olduren);
		if (d.yuk > 0 && d.gorevAltini < odulEsik() && yakindaDost(olduren)) {
			if (d.yuk == azamiYuk()) d.sonrakiYukTick = Mac.oyunSuresi() + yukAralikTick();
			d.yuk--;
			int kazanilan = yukAltini(olduren);
			Dukkan.gvAltinVer(olduren, kazanilan, m);
			gorevAltiniEkle(olduren, d, kazanilan);
			ServerPlayer dost = enYakinDostOyuncu(olduren);
			if (dost != null) {
				Dukkan.gvAltinVer(dost, normalAltin, m);
				Mac.Istatistik dist = Mac.istatistik(dost);
				if (dist != null) dist.minyon++;
			}
			return true;
		}
		return false;
	}

	/** Yetenek kullanıldı (AbilityManager → EsyaPasifleri.yetenekKullanildi): bu kullanım bir dürtme yükü harcayabilir. */
	public static void yetenekKullanildi(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		if (d != null) d.yetenekHakki = true;
	}

	/**
	 * Rakip şampiyon veya yapıya normal saldırı ya da yetenekle hasar verildiğinde dürtme altını (LoL wiki, World Atlas →
	 * Shared Riches: "Damage an enemy champion or structure with a basic attack or ability"; "A charge may be consumed this
	 * way only once per attack or ability"). Ek (proc) hasar (eşya pasifi, yanma, kırmızı güç, rün) saldırı da yetenek de
	 * değildir: yük harcamaz. Bir yetenek kullanımının süreli hasarı / çoklu isabeti toplam bir yük harcar; her normal
	 * saldırı kendi yükünü harcar. Aynı hedef için ayrı bekleme yoktur (wiki'de yok).
	 */
	public static void hasarVerildi(ServerPlayer p, LivingEntity hedef, boolean otomatik, boolean proc) {
		if (proc) return;
		if (esyaId(p) == null || hedef == p) return;
		if (hedef instanceof MacYapisi yapi) {
			// KitleKontrol.dusmanMi yapılarda hep false döner (yapı kitle kontrol/yetenek hedefi değildir): takımına bakılır
			String takim = Takimlar.takimi(p);
			if (takim == null || yapi.takim() == null || takim.equals(yapi.takim())) return;
		} else if (!EsyaPasifleri.sampiyon(hedef) || !KitleKontrol.dusmanMi(p, hedef)) return;
		Durum d = DURUMLAR.get(p.getUUID());
		if (d == null || d.yuk <= 0 || d.gorevAltini >= odulEsik() || !yakindaDost(p)) return;
		int simdi = Mac.oyunSuresi();
		if (d.sonDurmeTick == simdi) return; // tek saldırı/yetenek aynı tick'te birden çok hedefe vurabilir
		if (!otomatik) {
			if (!d.yetenekHakki) return; // bu yetenek kullanımı yükünü harcadı (süreli hasarın sonraki vuruşları)
			d.yetenekHakki = false;
		}
		d.sonDurmeTick = simdi;
		if (d.yuk == azamiYuk()) d.sonrakiYukTick = simdi + yukAralikTick();
		d.yuk--;
		int kazanilan = yukAltini(p);
		Dukkan.destekAltiniVer(p, kazanilan, Dukkan.bas(hedef));
		gorevAltiniEkle(p, d, kazanilan);
	}

	private static void gorevAltiniEkle(ServerPlayer p, Durum d, int miktar) {
		d.gorevAltini = Math.min(odulEsik(), d.gorevAltini + miktar);
		String id = esyaId(p);
		if ("dunya_atlasi".equals(id) && d.gorevAltini >= (int) d("pusulaEsik")) {
			if (Dukkan.donustur(p, "dunya_atlasi", "runik_pusula")) {
				d.totemSarj = (int) d("pusulaTotem");
				yuvayaSarjYaz(p, "runik_pusula", d.totemSarj);
				Dukkan.gonder(p);
			}
		}
		id = esyaId(p);
		if ("runik_pusula".equals(id) && d.gorevAltini >= odulEsik()) {
			if (Dukkan.donustur(p, "runik_pusula", "dunyanin_odulu")) {
				d.totemSarj = (int) d("sonTotem");
				yuvayaSarjYaz(p, "dunyanin_odulu", d.totemSarj);
				RolGorevi.destekTamamla(p);
				Dukkan.gonder(p);
			}
		}
	}

	static { MacDurumu.kaydet("DestekGorevi", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); } // sıfırlama defteri
}
