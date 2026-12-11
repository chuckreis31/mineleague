package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.mac.KuleInfazi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Fitil Cini (Ziggs esinli): bombadan başka bir şeyle ilgilenmeyen, kısa boylu ve kısa fitilli patlayıcı ustası.
 * <ul>
 *   <li>Pasif – Kısa Fitil: 12 sn'de bir sonraki vuruşu ek büyü hasarı verir (yapılara daha çok); her yetenek bu süreyi
 *       4/5/6 sn kısaltır.</li>
 *   <li>1 – Seken Bomba: nişan noktasına atılan bomba iki kez ileri seker; düşmana değdiği, ya da son sekmede patlar.</li>
 *   <li>2 – Çanta Bombası: yere düşen çanta 4 sn bekler (tekrar bas: patlat); patlama düşmanları ve Fitil Cini'yi iter,
 *       canı belli oranın altındaki rakip kuleyi yıkar ({@link KuleInfazi}).</li>
 *   <li>3 – Mayın Tarlası: 11 mayın saçar; değen düşman hasar alır ve yavaşlar (aynı düşmana sonraki mayınlar %40).</li>
 *   <li>4 – Mega Cehennem Bombası: haritanın uzağına atılan dev bomba; merkezdekilere tam, çevredekilere %65 hasar.</li>
 * </ul>
 * Seken Bomba, Çanta ve mayınlar uçarken rüzgar duvarına takılır ({@link Mermi#engellendi}); Mega bomba takılmaz (LoL).
 */
@KayitSirasi(33)
@StilAraligi(14100)
public class FitilCini extends Champion {
	// Görsel stiller (14100-14199; çizimleri istemcide client/efekt/stil/FitilCiniEfektleri)
	public static final int STIL_FC_BOMBA = 14101;       // Seken Bomba / güçlü vuruş: fitili yanan yuvarlak bomba (mermi)
	public static final int STIL_FC_KUCUK_BOMBA = 14102; // normal vuruş: küçük bomba (mermi)
	public static final int STIL_FC_PATLAMA = 14103;     // turuncu-sarı bomba patlaması + duman halkası (patlama, boyut = yarıçap)
	public static final int STIL_FC_SEKME = 14104;       // bomba sekmesi: yerde toz ve kıvılcım (patlama)
	public static final int STIL_FC_CANTA = 14105;       // yerdeki çanta: yanıp sönen kese + yarıçap halkası (yer)
	public static final int STIL_FC_CANTA_UCUS = 14106;  // uçan çanta / mayın kesesi (mermi)
	public static final int STIL_FC_MAYIN = 14107;       // mayın: küçük yanıp sönen sarı-kızıl düğme (yer)
	public static final int STIL_FC_UYARI = 14108;       // Mega Bomba düşeceği yer: daralan kızıl nişan (yer)
	public static final int STIL_FC_MEGA = 14109;        // Mega Bomba: gökten düşen dev bomba (düşen)
	public static final int STIL_FC_MEGA_PATLAMA = 14110; // dev patlama: mantar bulutu + yer halkası (patlama, boyut = yarıçap)
	/** 3B model: Kısa Fitil'in güçlü vuruş klibi ({@code ModelAnimasyon.OZEL + n}; istemcide FitilCiniModeli). */
	public static final int ANIM_GUCLU = 0;
	public static final int STIL_FC_FITIL = 14111;       // Kısa Fitil hazır: elde çıtırdayan kıvılcım (varlık)

	private static final int BOMBA = 0, CANTA = 1, MAYIN = 2, MEGA = 3;

	public FitilCini() {
		super("fitil_cini", "Ziggs");
	}

	/** Havada yay çizerek uçan bir şey (bomba sekmesi, çanta, mayın kesesi, mega bomba). */
	static final class Ucus {
		final Vec3 bas, son;
		final int toplam;
		final double yukseklik;
		final boolean engellenir;
		final java.util.function.Consumer<Vec3> varinca;
		int gecen;

		Ucus(Vec3 bas, Vec3 son, int toplam, double yukseklik, boolean engellenir, java.util.function.Consumer<Vec3> varinca) {
			this.bas = bas;
			this.son = son;
			this.toplam = Math.max(1, toplam);
			this.yukseklik = yukseklik;
			this.engellenir = engellenir;
			this.varinca = varinca;
		}

		Vec3 konum(int t) {
			double k = Math.min(1, t / (double) toplam);
			return bas.lerp(son, k).add(0, 4 * yukseklik * k * (1 - k), 0);
		}
	}

	/** Yerdeki mayın. */
	static final class Mayin {
		final Vec3 yer;
		final int kume, gorselId;
		int kurulma, kalan;

		Mayin(Vec3 yer, int kume, int kurulma, int kalan, int gorselId) {
			this.yer = yer;
			this.kume = kume;
			this.kurulma = kurulma;
			this.kalan = kalan;
			this.gorselId = gorselId;
		}
	}

	static final class Veri {
		final List<Ucus> ucuslar = new ArrayList<>();
		final List<Mayin> mayinlar = new ArrayList<>();
		/** Mayın kümesi → o kümenin mayınına değmiş düşmanlar (sonraki mayınlar %40). */
		final Map<Integer, java.util.Set<Integer>> kumeVurulan = new HashMap<>();
		int kumeSayaci;
		/** Yerdeki çanta (yoksa null), kalan tick ve görsel kimliği. */
		Vec3 canta;
		int cantaKalan, cantaGorsel;
		boolean cantaUcuyor, cantaErkenPatla;
		/** Kısa Fitil hazır olacağı oyun zamanı. */
		long fitilHazir;
		boolean fitilGorseli;
		/** Atılmış, isabet etmesi beklenen güçlü vuruş sayısı (şampiyon/birim hedefler). */
		int bekleyenFitil;
		boolean sonAtisGuclu;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Seken Bomba", "Çanta Bombası", "Mayın Tarlası", "Mega Cehennem Bombası"};
	}

	@Override
	public String rol() {
		return "Büyücü · Kuşatmacı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Kısa Fitil",
				"12 sn'de bir sonraki normal vuruşun 20-184 (+%50 YG) ek büyü hasarı verir; yapılara 35-322 (+%87,5 YG). Her yetenek "
						+ "kullandığında bu bekleme 4/5/6 sn (1/7/13. seviye) kısalır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Nişan noktasına seken bir bomba atarsın: iki kez ileri seker, düşmana değince ya da son sekmede patlar: 80-280 "
						+ "(+%60-80 YG) büyü. (6-4 sn)",
				"Nişan noktasına çanta bombası atarsın; 4 sn bekler, tekrar basınca patlar: 70-210 (+%50 YG) büyü, düşmanları dışarı "
						+ "iter (yakınındaysan seni de uzağa fırlatır). Canı %25-35'in altındaki rakip kuleyi yıkar. (20-12 sn)",
				"Nişan noktasına 11 mayın saçarsın (10 sn): değen düşman 30-190 (+%25-45 YG) büyü alır ve 1,5 sn %10-50 yavaşlar; "
						+ "aynı düşmana sonraki mayınlar %40 vurur. (16 sn)",
				"Haritanın uzağına (89 bloğa kadar) dev bir bomba atarsın: merkezdekiler 300-700 (+%100 YG), çevredekiler bunun %65'i "
						+ "büyü hasarı alır. (120-70 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case BOMBA -> Nisan.alan(lolBlok(BOMBA, "menzil"), lolBlok(BOMBA, "yaricap"));
			case CANTA -> Nisan.alan(lolBlok(CANTA, "menzil"), lolBlok(CANTA, "yaricap"));
			case MAYIN -> Nisan.alan(lolBlok(MAYIN, "menzil"), lolBlok(MAYIN, "alanYaricap"));
			case MEGA -> Nisan.alan(lolBlok(MEGA, "menzil"), lolBlok(MEGA, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case BOMBA -> 6 * 20;
			case CANTA -> 20 * 20;
			case MAYIN -> 16 * 20;
			case MEGA -> 120 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == CANTA && (v.canta != null || v.cantaUcuyor);
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (slot == CANTA && (v.canta != null || v.cantaUcuyor)) {
			// İkinci basış: yerdeyse hemen, uçuyorsa düşer düşmez patlar (bekleme değişmez)
			if (v.canta != null) cantaPatla(oyuncu, durum, v);
			else v.cantaErkenPatla = true;
			return false;
		}
		boolean ok = switch (slot) {
			case BOMBA -> bomba(oyuncu, durum, v);
			case CANTA -> canta(oyuncu, durum, v);
			case MAYIN -> mayin(oyuncu, durum, v);
			case MEGA -> mega(oyuncu, durum, v);
			default -> false;
		};
		if (ok) fitilKisalt(oyuncu, durum, v);
		return ok;
	}

	// --- Pasif: Kısa Fitil ---------------------------------------------------------------------------------------------

	private static int seviyeBasamagi(PlayerState durum) {
		var p = durum.statlar.veri.pasif;
		int sv = durum.statlar.seviye;
		int b = 1;
		for (int i = 1; i <= 3; i++) if (sv >= p.d("seviyeler", i)) b = i;
		return b;
	}

	private void fitilKisalt(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return;
		long kisalt = Math.round(durum.statlar.veri.pasif.d("azaltma", seviyeBasamagi(durum)) * 20);
		v.fitilHazir = Math.max(oyuncu.level().getGameTime(), v.fitilHazir - kisalt);
	}

	public static boolean fitilHazir(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return oyuncu.level().getGameTime() >= v.fitilHazir;
	}

	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		v.sonAtisGuclu = false;
		if (durum.statlar == null || !fitilHazir(oyuncu, durum)) return 1;
		v.fitilHazir = oyuncu.level().getGameTime() + Math.round(durum.statlar.veri.pasif.d("bekleme") * 20);
		v.sonAtisGuclu = true;
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_GUCLU, 0);
		var p = durum.statlar.veri.pasif;
		int sv = durum.statlar.seviye;
		if (hedef instanceof Yapi) {
			// Yapılara ek hasar vuruşun içine katılır (yapılar yalnız normal vuruştan hasar alır)
			double ek = LolVeri.seviyeArasi(p.d("yapiHasar", 1), p.d("yapiHasar", 2), sv) + durum.ap() * p.d("yapiApOrani");
			double ad = Math.max(1, durum.ad());
			return (ad + ek) / ad;
		}
		v.bekleyenFitil++;
		return 1;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (v.bekleyenFitil <= 0 || durum.statlar == null) return;
		v.bekleyenFitil--;
		var p = durum.statlar.veri.pasif;
		double ek = LolVeri.seviyeArasi(p.d("hasar", 1), p.d("hasar", 2), durum.statlar.seviye) + durum.ap() * p.d("apOrani");
		Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.BUYU);
		GorselEfekt.patlama(oyuncu.level(), STIL_FC_PATLAMA, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 0.8, 8);
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.sonAtisGuclu ? STIL_FC_BOMBA : STIL_FC_KUCUK_BOMBA;
	}

	@Override
	public double saldiriGorselBoyutu(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.sonAtisGuclu ? 0.55 : 0.35;
	}

	// --- Ortak: yay çizen uçuş --------------------------------------------------------------------------------------

	/** Uçuş başlatır ve görselini (aynı süreli mermi) gönderir. */
	private void uc(ServerPlayer oyuncu, Veri v, Vec3 bas, Vec3 son, int tick, double yukseklik, boolean engellenir, int stil,
			double boyut, java.util.function.Consumer<Vec3> varinca) {
		v.ucuslar.add(new Ucus(bas, son, tick, yukseklik, engellenir, varinca));
		double uzaklik = bas.distanceTo(son);
		if (uzaklik > 0.05) {
			GorselEfekt.mermi(oyuncu.level(), stil, bas, son.subtract(bas), uzaklik / Math.max(1, tick), uzaklik, boyut, null);
		}
	}

	private static Vec3 zemin(ServerLevel level, Vec3 p) {
		Vec3 z = Hedefleme.zemin(level, p, 3, 8);
		return z == null ? p : z;
	}

	private static Vec3 el(ServerPlayer oyuncu) {
		return oyuncu.getEyePosition().add(0, -0.4, 0).add(oyuncu.getLookAngle().scale(0.6));
	}

	/** Alan hasarı: yarıçaptaki düşmanlar (yapılar hariç). */
	private static List<LivingEntity> alan(ServerPlayer oyuncu, Vec3 merkez, double r) {
		List<LivingEntity> l = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, merkez, r, 3));
		l.removeIf(e -> e instanceof Yapi);
		return l;
	}

	// --- 1: Seken Bomba ---------------------------------------------------------------------------------------------

	private boolean bomba(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 hedef = Hedefleme.yereNisan(oyuncu, durum.blok(BOMBA, "menzil"));
		Vec3 yatay = new Vec3(oyuncu.getLookAngle().x, 0, oyuncu.getLookAngle().z);
		if (yatay.lengthSqr() < 1.0E-4) yatay = new Vec3(0, 0, 1);
		yatay = yatay.normalize();
		if (hedef == null) hedef = zemin(level, oyuncu.position().add(yatay.scale(durum.blok(BOMBA, "menzil"))));
		Vec3 bas = el(oyuncu);
		double d = Math.max(1, Math.hypot(hedef.x - oyuncu.getX(), hedef.z - oyuncu.getZ()));
		double hiz = durum.blok(BOMBA, "hiz") / 20;
		Vec3 s1 = hedef;
		Vec3 s2 = zemin(level, s1.add(yatay.scale(d * durum.d(BOMBA, "sekme1"))));
		Vec3 s3 = zemin(level, s2.add(yatay.scale(d * durum.d(BOMBA, "sekme2"))));
		int sekme = Math.max(1, durum.tick(BOMBA, "sekmeSure"));
		double hasar = durum.d(BOMBA, "hasar") + durum.ap() * durum.d(BOMBA, "apOrani");
		double carpisma = durum.blok(BOMBA, "carpisma"), r = durum.blok(BOMBA, "yaricap");
		// İniş noktasında düşman varsa patlar; yoksa sıradaki sekme
		java.util.function.Consumer<Vec3> son = p -> {
			if (p != null) bombaPatla(oyuncu, p, r, hasar);
		};
		java.util.function.Consumer<Vec3> ucuncu = p -> {
			if (p == null) return;
			if (!alan(oyuncu, p, carpisma).isEmpty()) bombaPatla(oyuncu, p, r, hasar);
			else uc(oyuncu, v, p.add(0, 0.3, 0), s3.add(0, 0.3, 0), sekme, 0.8, true, STIL_FC_BOMBA, 0.6, son);
		};
		java.util.function.Consumer<Vec3> ikinci = p -> {
			if (p == null) return;
			GorselEfekt.patlama(level, STIL_FC_SEKME, p, 0.8, 6);
			if (!alan(oyuncu, p, carpisma).isEmpty()) bombaPatla(oyuncu, p, r, hasar);
			else uc(oyuncu, v, p.add(0, 0.3, 0), s2.add(0, 0.3, 0), sekme, 1.4, true, STIL_FC_BOMBA, 0.6,
					q -> {
						if (q == null) return;
						GorselEfekt.patlama(level, STIL_FC_SEKME, q, 0.7, 6);
						ucuncu.accept(q);
					});
		};
		int ilk = (int) Math.max(2, Math.ceil(bas.distanceTo(s1) / hiz));
		uc(oyuncu, v, bas, s1.add(0, 0.3, 0), ilk, Math.min(3, d * 0.12), true, STIL_FC_BOMBA, 0.6, ikinci);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	private void bombaPatla(ServerPlayer oyuncu, Vec3 p, double r, double hasar) {
		ServerLevel level = oyuncu.level();
		for (LivingEntity e : alan(oyuncu, p, r)) Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
		GorselEfekt.patlama(level, STIL_FC_PATLAMA, p.add(0, 0.4, 0), r, 10);
		level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.9F, 1.4F);
	}

	// --- 2: Çanta Bombası ---------------------------------------------------------------------------------------------

	private boolean canta(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 hedef = Hedefleme.yereNisan(oyuncu, durum.blok(CANTA, "menzil"));
		if (hedef == null) return false;
		Vec3 bas = el(oyuncu);
		int t = (int) Math.max(2, Math.ceil(bas.distanceTo(hedef) / (durum.blok(CANTA, "hiz") / 20)));
		v.cantaUcuyor = true;
		v.cantaErkenPatla = false;
		uc(oyuncu, v, bas, hedef.add(0, 0.2, 0), t, Math.min(2.5, bas.distanceTo(hedef) * 0.15), true, STIL_FC_CANTA_UCUS, 0.6, p -> {
			v.cantaUcuyor = false;
			if (p == null) return; // rüzgar duvarı
			v.canta = p;
			v.cantaKalan = durum.tick(CANTA, "sure");
			v.cantaGorsel = GorselEfekt.yer(level, STIL_FC_CANTA, p, durum.blok(CANTA, "yaricap"), v.cantaKalan + 2);
			if (v.cantaErkenPatla) cantaPatla(oyuncu, durum, v);
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1.0F, 0.8F);
		return true;
	}

	private void cantaPatla(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 m = v.canta;
		if (m == null) return;
		v.canta = null;
		ServerLevel level = oyuncu.level();
		GorselEfekt.bitir(level, v.cantaGorsel, m);
		double r = durum.blok(CANTA, "yaricap");
		double hasar = durum.d(CANTA, "hasar") + durum.ap() * durum.d(CANTA, "apOrani");
		double itme = durum.blok(CANTA, "itme");
		int sure = Math.max(1, durum.tick(CANTA, "itmeSure"));
		for (LivingEntity e : alan(oyuncu, m, r)) {
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			if (e.isAlive()) Hareket.surukle(e, disari(m, e.position(), itme), Math.max(0.2, itme / sure), sure + 2, null, null);
		}
		// Kendini de fırlatır (yarıçap içindeyse; kökte/sersemken değil)
		double kendi = Math.hypot(oyuncu.getX() - m.x, oyuncu.getZ() - m.z);
		if (kendi <= r + 0.3 && !KitleKontrol.kokluMu(oyuncu) && !KitleKontrol.sersemMi(oyuncu)) {
			double uz = durum.blok(CANTA, "kendiItme");
			Hareket.atil(oyuncu, disari(m, oyuncu.position(), uz), Math.max(0.3, uz / sure), sure + 2, null, null);
		}
		int yikilan = KuleInfazi.alanda(oyuncu, m, r, durum.d(CANTA, "kuleEsik"));
		GorselEfekt.patlama(level, STIL_FC_PATLAMA, m.add(0, 0.4, 0), r, 12);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 1.1F);
		if (yikilan > 0) level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 0.6F);
	}

	/** {@code m}'den {@code p} yönünde, merkezden {@code uzaklik} kadar uzaktaki nokta (aynı yükseklik). */
	private static Vec3 disari(Vec3 m, Vec3 p, double uzaklik) {
		Vec3 y = new Vec3(p.x - m.x, 0, p.z - m.z);
		y = y.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : y.normalize();
		return new Vec3(m.x + y.x * uzaklik, p.y, m.z + y.z * uzaklik);
	}

	// --- 3: Mayın Tarlası ------------------------------------------------------------------------------------------------

	private boolean mayin(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 hedef = Hedefleme.yereNisan(oyuncu, durum.blok(MAYIN, "menzil"));
		if (hedef == null) return false;
		Vec3 bas = el(oyuncu);
		int t = (int) Math.max(2, Math.ceil(bas.distanceTo(hedef) / (durum.blok(MAYIN, "hiz") / 20)));
		uc(oyuncu, v, bas, hedef.add(0, 0.2, 0), t, Math.min(2.5, bas.distanceTo(hedef) * 0.15), true, STIL_FC_CANTA_UCUS, 0.5, p -> {
			if (p != null) mayinSac(oyuncu, durum, v, hedef);
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1.0F, 1.0F);
		return true;
	}

	private void mayinSac(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 merkez) {
		ServerLevel level = oyuncu.level();
		int kume = ++v.kumeSayaci;
		v.kumeVurulan.put(kume, new java.util.HashSet<>());
		int n = (int) durum.d(MAYIN, "mayin");
		int ic = Math.min(3, n), dis = n - ic;
		double ofset = oyuncu.getRandom().nextDouble() * Math.PI * 2;
		int kurulma = Math.max(1, durum.tick(MAYIN, "kurulma")), sure = durum.tick(MAYIN, "sure");
		double icR = durum.blok(MAYIN, "icHalka"), disR = durum.blok(MAYIN, "disHalka");
		for (int i = 0; i < n; i++) {
			boolean icte = i < ic;
			double a = ofset + (icte ? i * Math.PI * 2 / ic : (i - ic) * Math.PI * 2 / dis);
			double rr = icte ? icR : disR;
			Vec3 yer = zemin(level, merkez.add(Math.cos(a) * rr, 0.5, Math.sin(a) * rr));
			int id = GorselEfekt.yer(level, STIL_FC_MAYIN, yer, 0.45, kurulma + sure);
			v.mayinlar.add(new Mayin(yer, kume, kurulma, sure, id));
		}
		GorselEfekt.patlama(level, STIL_FC_SEKME, merkez.add(0, 0.3, 0), 1.2, 6);
		level.playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 1.4F);
	}

	private void mayinlariIsle(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.mayinlar.isEmpty()) return;
		ServerLevel level = oyuncu.level();
		double r = durum.blok(MAYIN, "mayinYaricap");
		double tam = durum.d(MAYIN, "hasar") + durum.ap() * durum.d(MAYIN, "apOrani");
		double sonraki = tam * durum.d(MAYIN, "sonrakiOran");
		for (Iterator<Mayin> it = v.mayinlar.iterator(); it.hasNext();) {
			Mayin m = it.next();
			if (m.kurulma > 0) {
				m.kurulma--;
				continue;
			}
			if (--m.kalan <= 0) {
				it.remove();
				continue;
			}
			LivingEntity degen = null;
			for (LivingEntity e : alan(oyuncu, m.yer, r + 0.3)) {
				if (Math.hypot(e.getX() - m.yer.x, e.getZ() - m.yer.z) <= r + e.getBbWidth() / 2) {
					degen = e;
					break;
				}
			}
			if (degen == null) continue;
			it.remove();
			GorselEfekt.bitir(level, m.gorselId, m.yer);
			// Patlama yalnız değen düşmana işler (LoL: mayın patlama yarıçapı 135, tek hedef)
			var vurulan = v.kumeVurulan.computeIfAbsent(m.kume, k -> new java.util.HashSet<>());
			boolean ilk = vurulan.add(degen.getId());
			Hasar.yetenek(oyuncu, degen, ilk ? tam : sonraki, Hasar.Tur.BUYU);
			KitleKontrol.yavaslat(degen, durum.tick(MAYIN, "yavasSure"), durum.d(MAYIN, "yavas"));
			GorselEfekt.patlama(level, STIL_FC_PATLAMA, m.yer.add(0, 0.3, 0), 0.9, 7);
			level.playSound(null, m.yer.x, m.yer.y, m.yer.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5F, 1.8F);
		}
		// Mayını kalmayan kümelerin kaydı silinir
		v.kumeVurulan.keySet().removeIf(k -> v.mayinlar.stream().noneMatch(m -> m.kume == k));
	}

	// --- 4: Mega Cehennem Bombası ----------------------------------------------------------------------------------------

	private boolean mega(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double megaMenzil = durum.blok(MEGA, "menzil");
		Vec3 hedef = com.kuzencraft.sampiyonlar.champion.HaritaHedefi.noktaSecildi(oyuncu) ? com.kuzencraft.sampiyonlar.champion.HaritaHedefi.nokta(oyuncu, megaMenzil) : Hedefleme.yereNisan(oyuncu, megaMenzil);
		if (hedef == null) return false;
		double lolUzaklik = Math.hypot(hedef.x - oyuncu.getX(), hedef.z - oyuncu.getZ()) * LolVeri.birimBlok();
		double yakin = durum.d(MEGA, "yakinMenzil"), sn;
		if (lolUzaklik <= yakin) sn = durum.d(MEGA, "yakinSure");
		else sn = durum.d(MEGA, "yakinSure") + (durum.d(MEGA, "uzakSure") - durum.d(MEGA, "yakinSure"))
				* Math.min(1, (lolUzaklik - yakin) / Math.max(1, durum.d(MEGA, "menzil") - yakin));
		int t = Math.max(2, (int) Math.round(sn * 20));
		double r = durum.blok(MEGA, "yaricap");
		GorselEfekt.yer(level, STIL_FC_UYARI, hedef, r, t + 2);
		GorselEfekt.dusen(level, STIL_FC_MEGA, hedef, t, 1.4);
		// Görsel ayrı (gökten düşen); sunucu tarafı yalnız süreyi sayar, rüzgar duvarı durdurmaz
		v.ucuslar.add(new Ucus(hedef, hedef, t, 0, false, p -> megaPatla(oyuncu, durum, hedef)));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.4F, 0.6F);
		return true;
	}

	private void megaPatla(ServerPlayer oyuncu, PlayerState durum, Vec3 m) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(MEGA, "yaricap"), ic = durum.blok(MEGA, "icYaricap");
		double hasar = durum.d(MEGA, "hasar") + durum.ap() * durum.d(MEGA, "apOrani");
		for (LivingEntity e : alan(oyuncu, m, r)) {
			double d = Math.hypot(e.getX() - m.x, e.getZ() - m.z) - e.getBbWidth() / 2;
			Hasar.yetenek(oyuncu, e, d <= ic ? hasar : hasar * durum.d(MEGA, "disOran"), Hasar.Tur.BUYU);
		}
		GorselEfekt.patlama(level, STIL_FC_MEGA_PATLAMA, m.add(0, 0.3, 0), r, 18);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.0F, 0.6F);
	}

	// --- Tick --------------------------------------------------------------------------------------------------------------

	@Override
	public com.kuzencraft.sampiyonlar.champion.HaritaHedefi.Tur haritaHedefi(int slot) {
		return slot == MEGA ? com.kuzencraft.sampiyonlar.champion.HaritaHedefi.Tur.NOKTA : com.kuzencraft.sampiyonlar.champion.HaritaHedefi.Tur.YOK;
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		// Uçuşlar (sırasında yeni uçuş eklenebilir: sekmeler)
		List<Ucus> bitenler = new ArrayList<>();
		for (Iterator<Ucus> it = v.ucuslar.iterator(); it.hasNext();) {
			Ucus u = it.next();
			Vec3 once = u.konum(u.gecen);
			u.gecen++;
			Vec3 simdi = u.konum(u.gecen);
			if (u.engellenir && Mermi.engellendi(level, once, simdi, oyuncu)) {
				it.remove();
				GorselEfekt.patlama(level, STIL_FC_SEKME, simdi, 0.6, 5);
				u.varinca.accept(null); // engellendi: her geri çağırma null'ı "yok oldu" sayar
				continue;
			}
			if (u.gecen >= u.toplam) {
				it.remove();
				bitenler.add(u);
			}
		}
		for (Ucus u : bitenler) u.varinca.accept(u.son);
		mayinlariIsle(oyuncu, durum, v);
		if (v.canta != null && --v.cantaKalan <= 0) cantaPatla(oyuncu, durum, v);
		// Kısa Fitil hazır: elde kıvılcım
		boolean hazir = fitilHazir(oyuncu, durum);
		if (hazir && (!v.fitilGorseli || level.getGameTime() % 40 == 0)) {
			GorselEfekt.varlik(level, STIL_FC_FITIL, oyuncu, 1, 42);
		}
		v.fitilGorseli = hazir;
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		v.ucuslar.clear();
		v.mayinlar.clear();
		v.kumeVurulan.clear();
		v.canta = null;
		v.cantaUcuyor = false;
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static int mayinSayisi(PlayerState durum) {
		Veri v = durum.veri();
		return v.mayinlar.size();
	}

	public static Vec3 cantaYeri(PlayerState durum) {
		Veri v = durum.veri();
		return v.canta;
	}

	public static boolean cantaYerde(PlayerState durum) {
		Veri v = durum.veri();
		return v.canta != null;
	}

	public static void fitilHazirla(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		v.fitilHazir = oyuncu.level().getGameTime();
	}

	public static long fitilKalan(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return Math.max(0, v.fitilHazir - oyuncu.level().getGameTime());
	}

	/** Pasif yuvasının beklemesi (Ar-Ge 23 A17): {kalan, toplam} tick. */
	@Override
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null || !(durum.veri instanceof Veri v)) return PASIF_BEKLEMESIZ;
		return kalanBekleme(v.fitilHazir, oyuncu.level().getGameTime(), Math.round(durum.statlar.veri.pasif.d("bekleme") * 20));
	}
}
