package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.Donusum;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Yoldas;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Örümcek Kraliçe (Elise esinli): insan ↔ örümcek dönüşen büyücü ormancı. Parti 21; iki formu ortak {@link Donusum},
 * yavruları ortak {@link Yoldas} (görünüş {@link Yoldas#TUR_ORUMCEK}).
 * <ul>
 *   <li>Pasif – Kraliçe: insanken isabet eden her yetenek bir yavru saklar (en çok 2-5); örümceğe geçince yavrular çağrılır,
 *       insana dönünce saklanır. Örümcekken normal vuruş ek büyü hasarı verir ve iyileştirir.</li>
 *   <li>İnsan (uzak, 550): 1 Zehir Damlası (şimdiki cana göre hasar), 2 Patlayan Yavru (yürüyüp patlayan yavru), 3 Koza
 *       (ilk rakibi sersemleten ağ).</li>
 *   <li>Örümcek (yakın, 125): 1 Zehirli Isırık (rakibe atılıp eksik cana göre hasar), 2 Çılgın Koşuşturma (kendine ve yavrulara
 *       saldırı hızı), 3 İple Yükseliş (yükselip kaybolur, ikinci basışta rakibin arkasına iner).</li>
 *   <li>4 – Örümcek Biçimi / İnsan Biçimi: form değiştirir; örümcekte +25 hareket hızı.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → orumcek_kralice}).
 */
@KayitSirasi(65)
@StilAraligi(21200)
public class OrumcekKralice extends Champion implements Donusum.Donusen {
	// Görsel stiller (21200-21299; çizimleri istemcide client/efekt/stil/OrumcekKraliceEfektleri)
	public static final int STIL_OK_ZEHIR = 21201;     // Zehir Damlası (mermi)
	public static final int STIL_OK_YAVRU = 21202;     // Patlayan Yavru (yer mermisi)
	public static final int STIL_OK_PATLAMA = 21203;   // yavru patlaması / ısırık (patlama)
	public static final int STIL_OK_KOZA = 21204;      // Koza (mermi)
	public static final int STIL_OK_SARILI = 21205;    // kozaya sarılı hedef (varlık)
	public static final int STIL_OK_IP = 21206;        // İple Yükseliş ipi (sütun)
	public static final int STIL_OK_COSKU = 21207;     // Çılgın Koşuşturma (varlık)
	public static final int STIL_OK_DONUSUM = 21208;   // dönüşüm (varlık)

	/** Görünüş bayrağı: örümcek formu (model dosyası ikinci biçime geçer: örümcek gövdeli tam model). */
	public static final int BAYRAK_ORUMCEK = 0;

	public static final int ZEHIR = 0, YAVRU = 1, KOZA = 2, BICIM = 3;
	public static final int ISIRIK = 0, COSKU = 1, IP = 2;
	public static final int INSAN = 0, ORUMCEK = 1;

	public OrumcekKralice() {
		super("orumcek_kralice", "Elise");
	}

	static final class Veri implements Donusum.Sahibi {
		final Donusum donusum = new Donusum();
		/** Saklanan yavru sayısı (-1: henüz dolmadı, ilk sorguda en çoğa). */
		int depo = -1;
		final List<Yoldas> yavrular = new ArrayList<>();
		/** İple Yükseliş: 0 yok, kalan tick (yükseliş + kayboluş). */
		int ipTick;
		/** İnişten sonra pasif güçlenmesi (tick). */
		int guclenmeTick;
		double guclenme;
		/** Bu yetenek basışı yavru kazandırdı mı (yetenek başına bir). */
		int sonKazanc = -1;
		int basis;

		@Override
		public Donusum donusum() {
			return donusum;
		}
	}

	private static final Donusum.Tanim TANIM = new Donusum.Tanim(new double[] {550, 125}, false, BAYRAK_ORUMCEK);

	@Override
	public Donusum.Tanim donusumTanimi() {
		var v = lol();
		return v == null ? TANIM : new Donusum.Tanim(new double[] {v.sayi("menzil"), v.sayi("orumcekMenzil")}, false, BAYRAK_ORUMCEK);
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Nörotoksin", "İntihar Örümceği", "Koza", "Örümcek Hali",
				"Zehirli Isırık", "Eklembacaklı İstilası", "Örümcek İnişi", "İnsan Hali"};
	}

	@Override
	public String rol() {
		return "Orman · Büyücü Suikastçı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Örümcek Kraliçe", "İnsanken isabet eden her yetenek bir yavru saklar (en çok 2-5). Örümceğe geçince yavruların "
				+ "çağrılır, insana dönünce saklanır. Örümcekken normal vuruşların +14-44 (+%15 YG) büyü hasarı verir ve seni 6-12 (+%8 YG) iyileştirir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Rakibe zehir fırlatırsın: 40-160 büyü + şimdiki canının %4'ü (+%3 / 100 YG). (6 sn)",
				"Yürüyüp patlayan bir yavru salarsın: yakındaki rakibe yönelir, değince 60-220 (+%75 YG) büyü hasarıyla patlar. (12 sn)",
				"Bir koza ağı fırlatırsın: ilk rakip 1,6-2,4 sn sersemler ve açığa çıkar. (12-10 sn)",
				"Örümceğe dönüşürsün (yakın, 125 menzil, +25 hareket hızı); saklanan yavruların çağrılır. 1. seviyede açıktır. (3 sn)",
				"Örümcek: rakibe atılıp ısırırsın: 50-170 büyü + eksik canının %8'i (+%3 / 100 YG); yavruların da ona saldırır. (6 sn)",
				"Örümcek: 3 sn kendine ve yavrularına %70-130 saldırı hızı. Pasif: yavruların %5-25 saldırı hızı kazanır. (6 sn)",
				"Örümcek: ipe tırmanıp kaybolursun (hedef alınamazsın). Tekrar bas: nişandaki rakibin yanına ya da bulunduğun yere inersin; "
						+ "5 sn vuruşların %40-100 güçlenir. (22-18 sn)",
				"İnsana dönersin (uzak, 550 menzil); yaşayan yavruların saklanır. (3 sn)",
		};
	}

	// --- Form ve yavrular ----------------------------------------------------------------------------------------------------

	private static int form(PlayerState durum) {
		Donusum d = Donusum.of(durum);
		return d == null ? INSAN : d.form();
	}

	private static int ultiDerecesi(PlayerState durum) {
		return durum.statlar == null ? 4 : Math.max(1, durum.statlar.derece[BICIM]);
	}

	/** Saklanabilecek en çok yavru (dönüşümün derecesi). */
	public static int yavruSiniri(PlayerState durum) {
		return durum.statlar == null ? 0 : (int) durum.statlar.veri.pasif.d("yavruSinir", ultiDerecesi(durum));
	}

	private static int depo(PlayerState durum, Veri v) {
		if (v.depo < 0) v.depo = yavruSiniri(durum);
		return v.depo;
	}

	@Override
	public void formStatlari(ServerPlayer oyuncu, PlayerState durum, int form) {
		durum.statlar.kaliciAyarla("hareketDuz", "ok_orumcek", form == ORUMCEK ? durum.statlar.veri.pasif.d("orumcekHizi") : 0);
	}

	@Override
	public void formDegisti(ServerPlayer oyuncu, PlayerState durum, int eski, int yeni) {
		Veri v = durum.veri();
		if (yeni == ORUMCEK) {
			yavrulariCagir(oyuncu, durum, v);
		} else {
			yavrulariSakla(v);
			if (durum.statlar != null) durum.statlar.geciciKaldir("ok_cosku"); // Çılgın Koşuşturma forma dönünce biter
		}
		GorselEfekt.varlik(oyuncu.level(), STIL_OK_DONUSUM, oyuncu, yeni, 12);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), yeni == ORUMCEK ? SoundEvents.SPIDER_AMBIENT : SoundEvents.ALLAY_ITEM_TAKEN,
				SoundSource.PLAYERS, 0.8F, yeni == ORUMCEK ? 0.8F : 1.2F);
	}

	private void yavrulariCagir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		yavrulariSakla(v);
		Statlar st = durum.statlar;
		if (st == null) return;
		var p = st.veri.pasif;
		int r = ultiDerecesi(durum);
		int n = Math.min(depo(durum, v), yavruSiniri(durum));
		double can = LolVeri.seviyeArasi(p.dizi("yavruCan").get(0).getAsDouble(), p.dizi("yavruCan").get(1).getAsDouble(), st.seviye);
		double hasar = p.d("yavruHasar", r) + st.ap() * p.d("yavruApOrani");
		double sh = p.d("yavruSaldiriHizi") * (1 + (st.derece[COSKU] > 0 ? st.veri.yetenek(Donusum.VERI_BASI + COSKU).d("yavruPasif", st.derece[COSKU]) : 0));
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / Math.max(1, n);
			Vec3 yer = oyuncu.position().add(Math.cos(a) * 1.2, 0, Math.sin(a) * 1.2);
			Yoldas y = Yoldas.cagir(oyuncu, yer, Yoldas.TUR_ORUMCEK, can, p.d("yavruZirh", r), p.d("yavruBd", r), hasar, sh,
					p.d("yavruMenzil"), p.d("yavruHiz"), 20 * 60 * 30);
			if (y == null) continue;
			var olcek = y.getAttribute(Attributes.SCALE);
			if (olcek != null) olcek.setBaseValue(p.d("mcYavruOlcek"));
			v.yavrular.add(y);
		}
		v.depo = 0;
	}

	/** Yaşayan yavrular saklanır (sayıları depoya), çağrılanlar kalkar. */
	private static void yavrulariSakla(Veri v) {
		int yasayan = 0;
		for (Yoldas y : v.yavrular) {
			if (y.isAlive()) {
				yasayan++;
				y.bitir();
			}
		}
		v.yavrular.clear();
		if (yasayan > 0) v.depo = Math.max(0, v.depo) + yasayan;
	}

	/** İnsanken yetenek isabeti: bu basış için bir yavru saklar. */
	private void yavruKazan(PlayerState durum, Veri v, int basis) {
		if (v.sonKazanc == basis) return;
		v.sonKazanc = basis;
		v.depo = Math.min(yavruSiniri(durum), depo(durum, v) + 1);
	}

	private static List<Yoldas> yasayanYavrular(Veri v) {
		v.yavrular.removeIf(y -> !y.isAlive());
		return v.yavrular;
	}

	// --- Gösterge, kullanım --------------------------------------------------------------------------------------------------

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return nisanFormda(slot, Donusum.istemciFormu(this));
	}

	@Override
	public Nisan nisan(int slot, PlayerState durum) {
		return nisanFormda(slot, form(durum));
	}

	private Nisan nisanFormda(int slot, int form) {
		if (form == INSAN) {
			return switch (slot) {
				case ZEHIR -> Nisan.hedef(lolBlok(ZEHIR, "menzil"));
				case YAVRU -> Nisan.alan(lolBlok(YAVRU, "menzil"), lolBlok(YAVRU, "yaricap"));
				case KOZA -> Nisan.cizgi(lolBlok(KOZA, "menzil"), lolBlok(KOZA, "genislik"));
				default -> Nisan.YOK;
			};
		}
		return switch (slot) {
			case ISIRIK -> Nisan.hedef(lolBlok(Donusum.VERI_BASI + ISIRIK, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case 0 -> 6 * 20;
			case 1 -> 12 * 20;
			case 2 -> 11 * 20;
			case 3 -> 3 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return form(durum) == ORUMCEK && (slot == ISIRIK || slot == IP);
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == IP && form(durum) == ORUMCEK && durum.veri() instanceof Veri v && v.ipTick > 0;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		if (durum.statlar == null) return false;
		Veri v = durum.veri();
		if (slot == BICIM) {
			if (v.ipTick > 0) return false; // ipteyken dönüşülmez
			return Donusum.degistir(oyuncu, durum);
		}
		int basis = ++v.basis;
		if (form(durum) == INSAN) {
			return switch (slot) {
				case ZEHIR -> zehir(oyuncu, durum, v, basis);
				case YAVRU -> patlayanYavru(oyuncu, durum, v, basis);
				case KOZA -> koza(oyuncu, durum, v, basis);
				default -> false;
			};
		}
		return switch (slot) {
			case ISIRIK -> isirik(oyuncu, durum, v);
			case COSKU -> cosku(oyuncu, durum, v);
			case IP -> ip(oyuncu, durum, v);
			default -> false;
		};
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return form(durum) == ORUMCEK ? yasayanYavrular(v).size() : depo(durum, v);
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.orumcek_kralice", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		int[] a = new int[4];
		if (durum.veri() instanceof Veri v && form(durum) == ORUMCEK) a[IP] = v.ipTick;
		return a;
	}

	/** %şimdiki ya da eksik can payı (canavara sınırlı) + düz hasar. */
	private static double yuzdeHasar(PlayerState durum, int slot, LivingEntity e, boolean eksik) {
		double lolCan = Hasar.lolCan(e, eksik ? e.getMaxHealth() - e.getHealth() : e.getHealth());
		double pay = (durum.d(slot, "yuzde") + durum.ap() * durum.d(slot, "yuzdeApOrani")) * lolCan;
		if (OrmanYavrusu.canavarMi(e)) pay = Math.min(pay, durum.d(slot, "canavarSinir") + durum.ap() * durum.d(slot, "canavarApOrani"));
		return durum.d(slot, "hasar") + pay;
	}

	// --- İnsan 1: Zehir Damlası ----------------------------------------------------------------------------------------------

	private boolean zehir(ServerPlayer oyuncu, PlayerState durum, Veri v, int basis) {
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(ZEHIR, "menzil") + 0.6);
		if (hedef == null || hedef instanceof Yapi) return false;
		double hiz = durum.blok(ZEHIR, "hiz") / 20;
		// Sayılar şimdi (isabette örümceğe geçmiş olabilir); hedefin canı isabet anında
		double duz = durum.d(ZEHIR, "hasar"), yuzde = durum.d(ZEHIR, "yuzde") + durum.ap() * durum.d(ZEHIR, "yuzdeApOrani");
		double sinir = durum.d(ZEHIR, "canavarSinir") + durum.ap() * durum.d(ZEHIR, "canavarApOrani");
		Zamanlayici.sonra(oyuncu, Math.max(1, durum.tick(ZEHIR, "gecikme")), () -> {
			if (!oyuncu.isAlive() || !hedef.isAlive()) return;
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2);
			Mermi.firlat(new Mermi(oyuncu, bas, hedef.position().add(0, hedef.getBbHeight() / 2, 0).subtract(bas), hiz, 40)
					.takip(hedef)
					.maksIsabet(1)
					.gorsel(STIL_OK_ZEHIR, 0.45F)
					.filtre(e -> e == hedef)
					.isabet((e, m) -> {
						double pay = yuzde * Hasar.lolCan(e, e.getHealth());
						if (OrmanYavrusu.canavarMi(e)) pay = Math.min(pay, sinir);
						Hasar.yetenek(oyuncu, e, duz + pay, Hasar.Tur.BUYU);
						yavruKazan(durum, v, basis);
					}));
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SPIDER_HURT, SoundSource.PLAYERS, 0.6F, 1.6F);
		});
		return true;
	}

	// --- İnsan 2: Patlayan Yavru ---------------------------------------------------------------------------------------------

	private boolean patlayanYavru(ServerPlayer oyuncu, PlayerState durum, Veri v, int basis) {
		Vec3 nokta = Hedefleme.yereNisan(oyuncu, durum.blok(YAVRU, "menzil"));
		double r = durum.blok(YAVRU, "yaricap"), arama = durum.blok(YAVRU, "arama");
		double hasar = durum.d(YAVRU, "hasar") + durum.ap() * durum.d(YAVRU, "apOrani");
		double hiz = durum.d(YAVRU, "mcHiz");
		int sure = durum.tick(YAVRU, "sure");
		Zamanlayici.sonra(oyuncu, Math.max(1, durum.tick(YAVRU, "gecikme")), () -> {
			if (!oyuncu.isAlive()) return;
			ServerLevel level = oyuncu.level();
			Vec3 bas = oyuncu.position().add(0, 0.3, 0);
			// Hedef noktanın çevresindeki en yakın rakibe kilitlenir (LoL: 0,75 sn sonra yakındakine yönelir)
			LivingEntity av = null;
			double en = Double.MAX_VALUE;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, nokta, arama, 3)) {
				if (e instanceof Yapi) continue;
				double d = e.distanceToSqr(nokta);
				if (d < en) {
					en = d;
					av = e;
				}
			}
			Vec3 hedefNokta = av != null ? av.position() : nokta;
			Vec3 yon = hedefNokta.subtract(bas);
			double menzil = Math.min(hiz * sure, Math.max(1, yon.length() + (av != null ? 3 : 0)));
			Mermi m = new Mermi(oyuncu, bas, new Vec3(yon.x, 0, yon.z), hiz, menzil)
					.genislik(durum.blok(YAVRU, "carpisma") / 2 + 0.3)
					.maksIsabet(1)
					.gorsel(STIL_OK_YAVRU, 0.5F)
					.isabet((e, mm) -> {})
					.bitince(son -> {
						for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, son, r, 3)) {
							if (e instanceof Yapi) continue;
							Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
							yavruKazan(durum, v, basis);
						}
						GorselEfekt.patlama(level, STIL_OK_PATLAMA, son.add(0, 0.3, 0), r, 9);
						level.playSound(null, son.x, son.y, son.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 0.7F);
					});
			if (av != null) m.takip(av);
			Mermi.firlat(m);
		});
		return true;
	}

	// --- İnsan 3: Koza -------------------------------------------------------------------------------------------------------

	private boolean koza(ServerPlayer oyuncu, PlayerState durum, Veri v, int basis) {
		double menzil = durum.blok(KOZA, "menzil"), genislik = durum.blok(KOZA, "genislik"), hiz = durum.blok(KOZA, "hiz") / 20;
		int sersem = durum.tick(KOZA, "sersem");
		Zamanlayici.sonra(oyuncu, Math.max(1, durum.tick(KOZA, "gecikme")), () -> {
			if (!oyuncu.isAlive()) return;
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2);
			Mermi.firlat(new Mermi(oyuncu, bas, oyuncu.getLookAngle(), hiz, menzil)
					.genislik(genislik / 2 + 0.25)
					.maksIsabet(1)
					.gorsel(STIL_OK_KOZA, 0.55F)
					.isabet((e, m) -> {
						if (e instanceof Yapi) return;
						KitleKontrol.sersemlet(e, sersem);
						GorselEfekt.varlik(oyuncu.level(), STIL_OK_SARILI, e, 1, sersem);
						String takim = Takimlar.takimi(oyuncu);
						if (takim != null) EkGorus.aciga(takim, e, Mac.oyunSuresi() + sersem);
						yavruKazan(durum, v, basis);
						oyuncu.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.COBWEB_PLACE, SoundSource.PLAYERS, 1.0F, 0.8F);
					}));
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SPIDER_STEP, SoundSource.PLAYERS, 1.0F, 1.5F);
		});
		return true;
	}

	// --- Örümcek 1: Zehirli Isırık -------------------------------------------------------------------------------------------

	private boolean isirik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(ISIRIK, "menzil") + 0.6);
		if (hedef == null || hedef instanceof Yapi) return false;
		double hiz = durum.d(ISIRIK, "mcHiz");
		Runnable isir = () -> {
			if (!hedef.isAlive() || !oyuncu.isAlive()) return;
			Hasar.yetenek(oyuncu, hedef, yuzdeHasar(durum, ISIRIK, hedef, true), Hasar.Tur.BUYU);
			GorselEfekt.patlama(oyuncu.level(), STIL_OK_PATLAMA, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 0.9, 7);
			oyuncu.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.SPIDER_HURT, SoundSource.PLAYERS, 1.0F, 0.7F);
		};
		for (Yoldas y : yasayanYavrular(v)) y.emret(hedef);
		double mesafe = oyuncu.distanceTo(hedef) - hedef.getBbWidth() / 2;
		if (mesafe <= durum.statlar.menzilBlok() + 1) {
			isir.run(); // vuruş menzilindeyse atılmaz
			return true;
		}
		int maks = (int) Math.ceil(mesafe / hiz) + 4;
		return Hareket.atil(oyuncu, hedef, hiz, maks, k -> isir.run(), null);
	}

	// --- Örümcek 2: Çılgın Koşuşturma ----------------------------------------------------------------------------------------

	private boolean cosku(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		int sure = durum.tick(COSKU, "sure");
		double sh = durum.d(COSKU, "saldiriHizi");
		durum.statlar.geciciEkle("saldiriHizi", "ok_cosku", sh, sure, oyuncu.level().getGameTime());
		durum.statlar.sonrakiSaldiri = 0;
		for (Yoldas y : yasayanYavrular(v)) y.ofkelen(sure, 0, sh, 99);
		GorselEfekt.varlik(oyuncu.level(), STIL_OK_COSKU, oyuncu, 1, sure);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SPIDER_AMBIENT, SoundSource.PLAYERS, 1.0F, 1.5F);
		return true;
	}

	// --- Örümcek 3: İple Yükseliş --------------------------------------------------------------------------------------------

	private boolean ip(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.ipTick > 0) { // ikinci basış: in
			in(oyuncu, durum, v, true);
			return false; // bekleme ilk basışta başladı
		}
		int yukselme = durum.tick(IP, "yukselme"), sure = durum.tick(IP, "sure");
		v.ipTick = yukselme + sure;
		v.guclenme = durum.d(IP, "guclenme");
		Dokunulmazlik.ver(oyuncu, v.ipTick + 2);
		Gorunmezlik.ver(oyuncu, v.ipTick + 2);
		GorselEfekt.sutun(oyuncu.level(), STIL_OK_IP, oyuncu.position(), 0.3, durum.d(IP, "mcYukseklik") + 2, yukselme + 6);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SPIDER_STEP, SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	/** İpten in: nişandaki rakibin yanına (menzildeyse) ya da bulunduğu yere; görünür olur, vuruşlar 5 sn güçlenir. */
	private void in(ServerPlayer oyuncu, PlayerState durum, Veri v, boolean hedefli) {
		if (v.ipTick <= 0) return;
		v.ipTick = 0;
		Dokunulmazlik.kaldir(oyuncu);
		Gorunmezlik.kaldir(oyuncu);
		if (hedefli) {
			LivingEntity h = Hedefleme.nisanAlinan(oyuncu, durum.blok(IP, "menzil") + 0.6);
			if (h != null && !(h instanceof Yapi)) {
				// Rakibin arkasına (Örümcek Kraliçe'ye göre öbür yanına) iner
				Vec3 fark = h.position().subtract(oyuncu.position()).multiply(1, 0, 1);
				Vec3 yer = fark.lengthSqr() < 1.0E-4 ? h.position() : h.position().add(fark.normalize().scale(1.0));
				Hareket.isinlanNoktaya(oyuncu, yer);
				for (Yoldas y : yasayanYavrular(v)) y.emret(h);
			}
		}
		v.guclenmeTick = durum.tick(IP, "guclenmeSure");
		GorselEfekt.patlama(oyuncu.level(), STIL_OK_PATLAMA, oyuncu.position().add(0, 0.2, 0), 1.6, 8);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SPIDER_AMBIENT, SoundSource.PLAYERS, 1.0F, 0.9F);
	}

	// --- Pasif: örümcek vuruşu -----------------------------------------------------------------------------------------------

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (form(durum) != ORUMCEK || durum.statlar == null || hedef instanceof Yapi) return;
		var p = durum.statlar.veri.pasif;
		int r = ultiDerecesi(durum);
		double carpan = 1 + (v.guclenmeTick > 0 ? v.guclenme : 0);
		Hasar.procHasar(oyuncu, hedef, (p.d("vurusHasar", r) + durum.ap() * p.d("vurusApOrani")) * carpan, Hasar.Tur.BUYU);
		Destek.iyilestir(oyuncu, (float) ((p.d("iyilesme", r) + durum.ap() * p.d("iyilesmeApOrani")) * carpan));
	}

	@Override
	public void vurdu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, net.minecraft.world.damagesource.DamageSource kaynak, float hasar) {
		if (durum.veri() instanceof Veri v) for (Yoldas y : yasayanYavrular(v)) y.sahipVurdu(hedef);
	}

	// --- Tick, ölüm ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.guclenmeTick > 0) v.guclenmeTick--;
		if (v.ipTick > 0) {
			v.ipTick--;
			if (v.ipTick == 0) {
				v.ipTick = 1;
				in(oyuncu, durum, v, false); // süre doldu: bulunduğu yere iner
			}
		}
		if (v.depo < 0) depo(durum, v);
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.ipTick > 0) {
			v.ipTick = 0;
			Dokunulmazlik.kaldir(oyuncu);
			Gorunmezlik.kaldir(oyuncu);
		}
		v.guclenmeTick = 0;
		yavrulariSakla(v);
		v.depo = -1; // LoL: dirilince yavrular dolu
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState s = AbilityManager.durumVarsa(oyuncu, this);
		if (s == null || !(s.veri() instanceof Veri v)) return;
		for (Yoldas y : v.yavrular) if (y.isAlive()) y.bitir();
		v.yavrular.clear();
		if (v.ipTick > 0) {
			Dokunulmazlik.kaldir(oyuncu);
			Gorunmezlik.kaldir(oyuncu);
		}
		if (s.statlar != null) s.statlar.kaliciAyarla("hareketDuz", "ok_orumcek", 0);
	}

	@Override
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return new OrumcekKraliceBotu();
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static int yavruSayisi(PlayerState durum) {
		return durum.veri() instanceof Veri v ? yasayanYavrular(v).size() : 0;
	}

	public static int depoSayisi(PlayerState durum) {
		return durum.veri() instanceof Veri v ? depo(durum, v) : 0;
	}

	/** Testler: çağrılmış yavruları kaldırır (sayılmaz, saklanmaz). */
	public static void testYavrulariKaldir(PlayerState durum) {
		if (!(durum.veri() instanceof Veri v)) return;
		for (Yoldas y : v.yavrular) if (y.isAlive()) y.bitir();
		v.yavrular.clear();
	}

	public static boolean ipte(PlayerState durum) {
		return durum.veri() instanceof Veri v && v.ipTick > 0;
	}
}
