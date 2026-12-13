package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.OduncPayload;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * <b>Kit ödünç alma</b> (Parti 24): bir şampiyonun, başka bir şampiyonun yeteneklerini süreli olarak kullanması (LoL: Viego'nun
 * ele geçirmesi; ileride Sylas'ın çaldığı ulti). Şampiyon sınıfı kendi içinde başkasının kitini taklit etmez; kaynağı
 * ({@link Kaynak}) ve kuralları ({@link Ayar}) verip {@link #baslat} der, gerisi buradadır.
 *
 * <h2>Nasıl çalışır</h2>
 * Oyuncunun iki durumu olur:
 * <ul>
 *   <li><b>Asıl</b>: kendi şampiyonunun {@link PlayerState}'i. {@code AbilityManager}'ın kaydında ve
 *       {@code SECILI_SAMPIYON} ekinde o kalır: kimlik (skor tablosu, maç kaydı, seçim) değişmez; kendi beklemeleri,
 *       yükleri ve statları olduğu gibi park edilir, beklemeleri işlemeyi sürdürür.</li>
 *   <li><b>Misafir</b>: ödünç şampiyonun sıfırdan kurulmuş durumu (kendi {@code veri}'si, sıfır beklemeler) ve asıl
 *       statların <b>çatalı</b> ({@link Statlar#catalla}): taban istatistikler ödünç şampiyonun, seviye / eşya / rün
 *       bonusları sahibin. Misafir kitin yazdığı hiçbir kalıcı bonus asıl statlara geçmez.</li>
 * </ul>
 * {@link Ayar#tam} kipinde (Viego) {@link AbilityManager#durum} <b>misafiri</b> döndürür: normal vuruş, kaynak çubuğu,
 * botlar, rünler ve ödünç şampiyonun kendi kodu ({@code AbilityManager.durum(oyuncu)} + {@code instanceof Veri}) hiçbir
 * değişiklik istemeden ödünç kitle çalışır. Asıl durum {@link AbilityManager#asilDurum} ile okunur; motor olay kancalarını
 * (tick, vurdu, katılım, normal vuruş isabeti, ölüm) iki şampiyona da iletir ({@link #asilaDa}). Yetenek tuşu yuvaya göre
 * yönlenir ({@link Ayar#yuvalar}): maskedeki yuvalar misafire, gerisi asıla; {@link Ayar#serbest} yuvalar ödünç sürerken
 * bedelsiz ve beklemesizdir (Viego: Kederli Yürek), kullanılınca ödüncü bitirmek sahibin işidir.
 *
 * <h2>Temiz bitiş</h2>
 * Bütün bitiş yolları (süre, {@link #bitir}, ölüm, şampiyon değişimi, hata sıfırlaması, çıkış, maç başı/sonu) tek yerden
 * geçer: misafir şampiyona {@code olunce} + {@code birakildi} (yoldaş, tuzak, yerleşik birim, öznitelik: her şampiyonun
 * zaten var olan temizlik sözleşmesi), kanal ve atılma kesilir, bekleyen gecikmeli işler, ikinci basış pencereleri ve
 * görünüş bayrakları silinir, misafir durum atılır, çatal {@link Statlar#catalDon} ile geri alınır, eşyalar geri gelir.
 * Ödünç şampiyonun kendi kodunun verdiği süreli stat bonusları o anda düşer ({@link Statlar#misafirEtiketi}); kalkanlar,
 * yere bırakılmış alanlar ve havadaki mermiler kendi sürelerince kalır (LoL: "certain effects gained from the possessed
 * champion's abilities will be immediately removed", kalkanlar korunur; alan ve mermiler için kural yazılmamış).
 * Misafirin {@code veri}'sindeki her şey (yük, form, işaret, ikinci aşama) nesneyle birlikte gider.
 *
 * <h2>Tek yuva kipi (Sylas)</h2>
 * {@link Ayar#tam} değilse ({@link Ayar#tekYuva}; Parti 25, Sylas'ın Gasp'ı) oyuncu kendi şampiyonu olarak kalır:
 * {@link AbilityManager#durum} <b>asılı</b> döndürür (normal vuruş, kaynak, pasif, botlar, HUD kimliği sahibinin), beden,
 * eşyalar ve statlar değişmez. Misafir durumun statları sahibin statlarının <b>yansımasıdır</b> ({@link Statlar#yansima}):
 * yetenek sayıları ödünç şampiyonun json'undan, can / SG / YG / zırh / bonuslar canlı olarak sahibinden; yuva derecesi
 * {@link Kaynak#derece}'den (Sylas: Gasp'ın derecesi). Ödünç ulti YG ile ölçeklenmiyorsa ({@code LolVeri.Yetenek.ygOlcekli})
 * SG oranları YG'ye döner ({@link Ayar#toplamAdYg}, {@link Ayar#bonusAdYg}). Misafir kod yalnız kendi çağrılarında
 * ({@code kullan}, {@code tusBirakildi}, {@code tick}: {@link #kapsamda}) {@code AbilityManager.durum}'dan kendi durumunu
 * okur. Yuva kullanılınca ({@link #yuvaKullanildi}) ödünç {@link Ayar#kullanimSonrasi} kadar daha yaşar (tekrar basışlı
 * ultiler, süren etkiler), sonra biter; bitişte sahibin kanalı, atılması ve gecikmeli işleri kesilmez.
 */
public final class KitOdunc {
	private KitOdunc() {}

	/** Ödünç alan şampiyon sınıfı uygular (isteğe bağlı). */
	public interface Oduncu {
		/** Ödünç bitti; {@code asil} kendi durumu (statlar geri alınmış, görünüm dönmüş). */
		default void oduncBitti(ServerPlayer p, PlayerState asil, Neden neden) {}

		/** Tek yuva kipinde ödünç yuva kullanıldı (Sylas: çalınan ulti atıldı). */
		default void oduncYuvasiKullanildi(ServerPlayer p, PlayerState asil, int slot) {}
	}

	public enum Neden {
		/** Süre doldu. */
		SURE,
		/** Sahibi bitirdi (serbest yuva, yeni ödünç). */
		ISTEK,
		/** Sahibi öldü. */
		OLUM,
		/** Şampiyon değişti / durum sıfırlandı / oyuncu çıktı / maç sınırı. */
		SIFIRLAMA
	}

	/**
	 * Kitin kaynağı: hangi şampiyon, hangi derecelerle. {@code derece} 4 yuva (0 = öğrenilmemiş: en az 1 sayılır);
	 * {@code form} dönüşümlüde öldüğü form; {@code evrilen} evrilmiş yuvaların bit alanı; {@code esyalar} / {@code adetler}
	 * maçtaki eşya dizisi (yoksa null).
	 */
	public record Kaynak(Champion sampiyon, int[] derece, int form, int evrilen, List<String> esyalar, int[] adetler) {
		/** Canlı (ya da ölmekte olan) bir oyuncunun şu anki kiti; şampiyonu yoksa null. Ödünç kullanan oyuncunun asıl kiti alınır. */
		public static Kaynak of(ServerPlayer o) {
			PlayerState s = o == null ? null : AbilityManager.asilDurum(o);
			if (s == null) return null;
			int[] d = s.statlar == null ? new int[] {5, 5, 5, 3} : s.statlar.derece.clone();
			Donusum dn = Donusum.of(s);
			Mac.Istatistik ist = Mac.mactaMi(o) ? Mac.istatistik(o) : null;
			return new Kaynak(s.sampiyon, d, dn == null ? 0 : dn.form(), YetenekEvrimi.evrilenler(s),
					ist == null ? null : new ArrayList<>(ist.esyalar), ist == null ? null : ist.adetler.clone());
		}

		/** Bir şampiyonun kiti en üst derecelerle (kum havuzu, test). */
		public static Kaynak tam(Champion c) {
			return c == null ? null : new Kaynak(c, new int[] {9, 9, 9, 9}, 0, 0, null, null);
		}
	}

	/**
	 * Ödünç kuralları.
	 * @param yuvalar       misafire giden yuvaların bit alanı (Q W E = 0b0111)
	 * @param tam           tam kip: {@link AbilityManager#durum} misafiri döndürür (normal vuruş, kaynak, pasif ödünç kitten)
	 * @param sure          tick
	 * @param serbest       asıl şampiyonun ödünç sürerken bedelsiz / beklemesiz açık yuvaları (bit alanı)
	 * @param serbestKilit  serbest yuvaların açılmasına kadar geçen süre (tick)
	 * @param esyalar       kaynağın eşyaları da geçsin mi (totem yuvası hariç; maçta)
	 * @param toplamAdYg    tek yuva kipi: YG'siz ödünç yetenekte toplam SG başına YG oranı (NaN = çeviri yok)
	 * @param bonusAdYg     tek yuva kipi: bonus SG başına YG oranı
	 * @param kullanimSonrasi tek yuva kipi: ödünç yuva kullanılınca ödüncün en çok yaşayacağı süre (tick; tekrar basışlı ulti)
	 * @param kullanimEnAz  tek yuva kipi: kullanımdan sonra en az bu kadar (tick) yaşar; sonra yuva tekrar basılamıyorsa biter
	 */
	public record Ayar(int yuvalar, boolean tam, int sure, int serbest, int serbestKilit, boolean esyalar,
			double toplamAdYg, double bonusAdYg, int kullanimSonrasi, int kullanimEnAz) {
		/** Eski biçim (tam kip, Viego): çeviri yok, kullanım sonrası penceresi yok. */
		public Ayar(int yuvalar, boolean tam, int sure, int serbest, int serbestKilit, boolean esyalar) {
			this(yuvalar, tam, sure, serbest, serbestKilit, esyalar, Double.NaN, Double.NaN, 0, 0);
		}

		/** Tek yuva kipi (Sylas): yalnız {@code yuva} ödünç, beden / statlar / eşyalar sahibin. */
		public static Ayar tekYuva(int yuva, int sure, double toplamAdYg, double bonusAdYg, int kullanimSonrasi, int kullanimEnAz) {
			int sonra = Math.max(1, kullanimSonrasi);
			return new Ayar(1 << yuva, false, sure, 0, 0, false, toplamAdYg, bonusAdYg, sonra, Math.max(0, Math.min(sonra, kullanimEnAz)));
		}
	}

	/** Süren bir ödünç. */
	public static final class Kayit {
		public final PlayerState asil, misafir;
		public final Ayar ayar;
		final long baslangic;
		List<String> esyaYedek;
		int[] adetYedek;
		boolean bitiyor;
		/** Tek yuva kipi: ödünç yuva kullanıldıysa ödüncün bitiş zamanı (oyun tick'i); kullanılmadıysa -1. */
		long kullanimBitis = -1;
		/** Tek yuva kipi: ödünç yuvanın ilk kullanıldığı oyun tick'i (-1: kullanılmadı). */
		long kullanimAni = -1;

		Kayit(PlayerState asil, PlayerState misafir, Ayar ayar, long baslangic) {
			this.asil = asil;
			this.misafir = misafir;
			this.ayar = ayar;
			this.baslangic = baslangic;
		}

		/** Bu yuvanın tuşu hangi duruma gider? */
		public PlayerState yuvaDurumu(int slot) {
			return (ayar.yuvalar & (1 << slot)) != 0 ? misafir : asil;
		}

		/** Tek yuva kipinde ödünç yuva kullanıldı mı (ödünç kısa süre daha yaşar)? */
		public boolean kullanildi() {
			return kullanimBitis >= 0;
		}

		/** Asıl şampiyonun bedelsiz açık yuvası mı? */
		public boolean serbest(int slot) {
			return (ayar.yuvalar & (1 << slot)) == 0 && (ayar.serbest & (1 << slot)) != 0;
		}
	}

	/**
	 * Ödünç görünüm: oyuncu şu an bu şampiyonun bedeninde görünür (3B model + skin). Herkese eşitlenir, kaydedilmez;
	 * yoksa görünüm {@code SECILI_SAMPIYON}'dan. İstemci {@code Modeller} / {@code Dokular} / {@code AvatarRendererMixin}
	 * {@link #gorunum} ile okur.
	 */
	public static final AttachmentType<String> GORUNUM = AttachmentRegistry.<String>builder()
			.syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all())
			.buildAndRegister(Sampiyonlar.id("odunc_gorunum"));

	private static final Map<UUID, Kayit> KAYITLAR = new HashMap<>();
	/**
	 * Tek yuva kipi, artçı: atılmış ödünç ulti erken biter (yuva sahibine döner) ama kendi süren işleri (şarj, kanal
	 * sayacı gibi {@code tick}'le yürüyenler) {@link Ayar#kullanimSonrasi} dolana dek misafir durumla tick almaya devam eder;
	 * misafirin {@code olunce}/{@code birakildi} temizliği artçı bitince çağrılır.
	 */
	private static final Map<UUID, Kayit> ARTCI = new HashMap<>();
	private static final DegisinceGonder GONDER = new DegisinceGonder();
	/** Testler: başlayan / biten ödünç sayısı. */
	public static int baslayan, biten;

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(OduncPayload.TYPE, OduncPayload.CODEC);
	}

	// --- Sorgular -----------------------------------------------------------------------------------------------------------

	/** Varlığın görünen şampiyonu: ödünç görünüm varsa o, yoksa seçili şampiyon (istemcide de çağrılır; yoksa null). */
	public static String gorunum(Entity e) {
		String g = e.getAttached(GORUNUM);
		return g != null ? g : e.getAttached(Sampiyonlar.SECILI_SAMPIYON);
	}

	/** Varlık şu an başka bir şampiyonun bedeninde mi görünüyor (istemcide de)? */
	public static boolean oduncGorunumlu(Entity e) {
		return e.getAttached(GORUNUM) != null;
	}

	public static Kayit kayit(ServerPlayer p) {
		return p == null ? null : KAYITLAR.get(p.getUUID());
	}

	public static boolean aktif(ServerPlayer p) {
		return kayit(p) != null;
	}

	/** Bu durum süren bir ödüncün misafir durumu mu? (ödünç şampiyonun kendi kodu "ben ödüncüm" diye sorabilir) */
	public static boolean misafirMi(PlayerState s) {
		if (s == null || s.statlar == null || (s.statlar.catalSahibi == null && s.statlar.yansimaKaynagi == null)) return false;
		for (Kayit k : KAYITLAR.values()) if (k.misafir == s) return true;
		for (Kayit k : ARTCI.values()) if (k.misafir == s) return true;
		return false;
	}

	/** Kalan süre (tick; ödünç yoksa 0). */
	public static int kalan(ServerPlayer p) {
		Kayit k = kayit(p);
		return k == null ? 0 : (int) Math.max(0, bitis(k) - p.level().getGameTime());
	}

	/** Ödüncün biteceği oyun tick'i (süre ya da kullanım sonrası penceresi, hangisi önceyse). */
	/** Tek yuva kipi: ödünç yuvalardan biri şu an tekrar basılabilir mi (misafirin kendi kuralı, kapsamında)? */
	private static boolean tekrarAcik(ServerPlayer p, Kayit k) {
		boolean[] acik = {false};
		kapsamda(p, k.misafir, () -> {
			for (int i = 0; i < 4; i++) {
				if ((k.ayar.yuvalar() & (1 << i)) != 0 && k.misafir.sampiyon.tekrarKullanilabilir(p, k.misafir, i)) acik[0] = true;
			}
		});
		return acik[0];
	}

	private static long bitis(Kayit k) {
		long b = k.baslangic + k.ayar.sure;
		return k.kullanimBitis >= 0 ? Math.min(b, k.kullanimBitis) : b;
	}

	/** Serbest yuvaların açılmasına kalan süre (tick). */
	public static int serbestKilit(ServerPlayer p) {
		Kayit k = kayit(p);
		return k == null ? 0 : (int) Math.max(0, k.baslangic + k.ayar.serbestKilit - p.level().getGameTime());
	}

	/** {@link AbilityManager#durum}: asıl durumun yerine geçen etkin durum (tam kipte misafir). Bayat kaydı atar. */
	static PlayerState etkin(ServerPlayer p, PlayerState asil) {
		if (KAPSAM != null && KAPSAM.asil == asil && ARTCI.get(p.getUUID()) == KAPSAM) return KAPSAM.misafir;
		Kayit k = KAYITLAR.get(p.getUUID());
		if (k == null) return asil;
		if (k.asil != asil) { // asıl durum yenilenmiş (bitiş yolu atlanmış): misafir sahipsiz kalmasın
			KAYITLAR.remove(p.getUUID());
			return asil;
		}
		return k.ayar.tam || KAPSAM == k ? k.misafir : asil;
	}

	/** Tek yuva kipi: şu an misafir şampiyonun kendi kodu çalışıyor ({@link #kapsamda}); yoksa null. */
	private static Kayit KAPSAM;

	/**
	 * Tek yuva kipinde misafir şampiyonun kodunu ({@code kullan}, {@code tusBirakildi}, {@code tick}) çalıştırır: süresince
	 * {@link AbilityManager#durum} misafir durumu döndürür (şampiyonların "{@code durum(oyuncu).veri() instanceof Veri}"
	 * okumaları kendi verisini bulsun). {@code s} bu oyuncunun tek yuva misafiri değilse yalnız {@code is} çalışır.
	 */
	public static void kapsamda(ServerPlayer p, PlayerState s, Runnable is) {
		Kayit k = kayit(p);
		if (k == null || k.ayar.tam || k.misafir != s) {
			Kayit a = ARTCI.get(p.getUUID());
			if (a != null && a.misafir == s) {
				kapsamIle(a, is);
				return;
			}
			is.run();
			return;
		}
		kapsamIle(k, is);
	}

	private static void kapsamIle(Kayit k, Runnable is) {
		Kayit onceki = KAPSAM;
		KAPSAM = k;
		try {
			is.run();
		} finally {
			KAPSAM = onceki;
		}
	}

	/** Tek yuva kipinde süren ödünçte {@code is}'i misafir durumla çalıştırır (motorun asıla ilettiği tick vb. için). */
	public static void misafireDe(ServerPlayer p, Consumer<PlayerState> is) {
		Kayit k = kayit(p);
		if (k != null && !k.ayar.tam && !k.bitiyor) kapsamda(p, k.misafir, () -> is.accept(k.misafir));
		Kayit a = ARTCI.get(p.getUUID());
		if (a != null) kapsamIle(a, () -> is.accept(a.misafir));
	}

	/** Artçıyı bitirir: misafirin temizliği (kapsamında). */
	private static void artciBitir(ServerPlayer p) {
		Kayit a = ARTCI.remove(p.getUUID());
		if (a == null) return;
		String id = a.misafir.sampiyon.id();
		kapsamIle(a, () -> {
			HataKalkani.calistir(id + ".olunce (ödünç artçısı bitti)", () -> a.misafir.sampiyon.olunce(p, a.misafir));
			HataKalkani.calistir(id + ".birakildi (ödünç artçısı bitti)", () -> a.misafir.sampiyon.birakildi(p));
		});
	}

	/**
	 * {@code AbilityManager.useAbility}: yuva başarıyla kullanıldı. Tek yuva kipinde ödünç yuvadaysa ödünç
	 * {@link Ayar#kullanimSonrasi} sonra biter ve sahibin şampiyonuna bildirilir ({@link Oduncu#oduncYuvasiKullanildi}).
	 * Pencere içindeki tekrar basışlar (ikinci aşama) pencereyi uzatmaz.
	 */
	public static void yuvaKullanildi(ServerPlayer p, PlayerState s, int slot) {
		Kayit k = kayit(p);
		if (k == null || k.ayar.tam || k.misafir != s || k.kullanildi()) return;
		k.kullanimAni = p.level().getGameTime();
		k.kullanimBitis = k.kullanimAni + k.ayar.kullanimSonrasi();
		if (k.asil.sampiyon instanceof Oduncu o) {
			HataKalkani.calistir(k.asil.sampiyon.id() + ".oduncYuvasiKullanildi", () -> o.oduncYuvasiKullanildi(p, k.asil, slot));
		}
		AbilityManager.hudYenile(p);
	}

	/** Tam kipte süren ödünçte {@code is}'i asıl durumla da çalıştırır (motorun misafire ilettiği olay kancaları için). */
	public static void asilaDa(ServerPlayer p, Consumer<PlayerState> is) {
		Kayit k = kayit(p);
		if (k != null && k.ayar.tam && !k.bitiyor) is.accept(k.asil);
	}

	/** Ödünç sürerken dükkân ve eşya aktifleri kapalı mı (eşyalar kaynağınsa: LoL)? */
	public static boolean esyaKilitli(ServerPlayer p) {
		Kayit k = kayit(p);
		return k != null && k.esyaYedek != null;
	}

	// --- Başlat / bitir -----------------------------------------------------------------------------------------------------

	/**
	 * Ödüncü başlatır (süren ödünç varsa önce o biter). Can yüzdesi korunur.
	 * @return kayıt; oyuncunun şampiyonu ya da kaynak yoksa null
	 */
	public static Kayit baslat(ServerPlayer p, Kaynak kaynak, Ayar ayar) {
		if (kaynak == null || kaynak.sampiyon() == null) return null;
		bitir(p, Neden.ISTEK);
		PlayerState asil = AbilityManager.asilDurum(p);
		if (asil == null || asil.statlar == null) return null;
		LolVeri.Sampiyon veri = kaynak.sampiyon().lol();
		if (veri == null) return null;
		if (!ayar.tam()) return tekYuvaBaslat(p, kaynak, ayar, asil, veri);
		float oran = p.getHealth() / Math.max(1, p.getMaxHealth());
		Statlar f = asil.statlar.catalla(veri);
		f.bedelsiz = true;
		Champion misafir = kaynak.sampiyon(), sahip = asil.sampiyon;
		f.misafirEtiketi = () -> misafirKodu(misafir, sahip);
		int[] kd = kaynak.derece();
		for (int i = 0; i < 4; i++) f.derece[i] = Math.max(1, Math.min(f.enFazlaDerece(i), kd == null || i >= kd.length ? 1 : kd[i]));
		f.puansizUltiyiAyarla();
		f.mana = f.maxMana();
		PlayerState m = new PlayerState(kaynak.sampiyon(), f);
		Kayit k = new Kayit(asil, m, ayar, p.level().getGameTime());
		KAYITLAR.put(p.getUUID(), k);
		baslayan++;
		IkiAsamali.temizle(p);
		ModelBayraklari.temizle(p);
		if (ayar.esyalar() && kaynak.esyalar() != null) esyalariTak(p, k, kaynak);
		p.setAttached(GORUNUM, kaynak.sampiyon().id());
		if (kaynak.form() == 1) HataKalkani.calistir("ödünç: form", () -> Donusum.formaGec(p, m, 1));
		if (kaynak.evrilen() != 0) HataKalkani.calistir("ödünç: evrim", () -> YetenekEvrimi.kopyala(p, m, kaynak.evrilen()));
		StatMotoru.uygula(p, f);
		p.setHealth(Math.max(1, p.getMaxHealth() * oran));
		AbilityManager.hudYenile(p);
		return k;
	}

	/**
	 * Tek yuva kipi: misafir durum sahibin statlarının yansımasıyla kurulur; beden, eşyalar, statlar ve can dokunulmaz.
	 * Ödünç yuvalardan biri YG ile ölçeklenmiyorsa SG → YG çevirisi açılır (LoL Sylas: "Hijacked ultimates ... that do not
	 * scale with ability power have their attack damage ratios converted to ability power ratios").
	 */
	private static Kayit tekYuvaBaslat(ServerPlayer p, Kaynak kaynak, Ayar ayar, PlayerState asil, LolVeri.Sampiyon veri) {
		Statlar f = asil.statlar.yansima(veri);
		f.bedelsiz = true;
		int[] kd = kaynak.derece();
		boolean ygli = true;
		for (int i = 0; i < 4; i++) {
			f.derece[i] = Math.max(1, Math.min(f.enFazlaDerece(i), kd == null || i >= kd.length ? 1 : kd[i]));
			if ((ayar.yuvalar() & (1 << i)) != 0 && i < veri.yetenekSayisi() && !veri.yetenek(i).ygOlcekli()) ygli = false;
		}
		f.puansizUltiyiAyarla();
		if (!ygli) {
			f.toplamAdYg = ayar.toplamAdYg();
			f.bonusAdYg = ayar.bonusAdYg();
		}
		PlayerState m = new PlayerState(kaynak.sampiyon(), f);
		Kayit k = new Kayit(asil, m, ayar, p.level().getGameTime());
		KAYITLAR.put(p.getUUID(), k);
		baslayan++;
		AbilityManager.hudYenile(p);
		return k;
	}

	/** Süren ödüncü bitirir (yoksa etkisiz). Bütün bitiş yolları buradan geçer. */
	public static void bitir(ServerPlayer p, Neden neden) {
		if (neden != Neden.SURE) artciBitir(p); // ölüm, şampiyon değişimi, yeni ödünç, sıfırlama: artçı da biter
		Kayit k = KAYITLAR.get(p.getUUID());
		if (k == null || k.bitiyor) return;
		k.bitiyor = true;
		float oran = p.getHealth() / Math.max(1, p.getMaxHealth());
		String id = k.misafir.sampiyon.id();
		// Tek yuva, atılmış ulti süre içinde bitiyor: yuva hemen döner, ultinin süren işleri artçıda yaşar (temizlik sonra)
		boolean artci = !k.ayar.tam && neden == Neden.SURE && k.kullanildi() && p.level().getGameTime() < k.kullanimBitis;
		// Misafir hâlâ kayıtlıyken: şampiyonların temizliği AbilityManager.durum(oyuncu)'dan kendi verisini okur
		// (tek yuva kipinde kapsam içinde: misafir kod durum(oyuncu)'dan kendi durumunu bulsun)
		if (!artci) {
			kapsamda(p, k.misafir, () -> {
				HataKalkani.calistir(id + ".olunce (ödünç bitti)", () -> k.misafir.sampiyon.olunce(p, k.misafir));
				HataKalkani.calistir(id + ".birakildi (ödünç bitti)", () -> k.misafir.sampiyon.birakildi(p));
			});
		}
		if (!k.ayar.tam) { // tek yuva: beden ve kendi işleri sahibin; kanalı, atılması, gecikmeli işleri kesilmez
			KAYITLAR.remove(p.getUUID());
			if (artci) {
				artciBitir(p);
				ARTCI.put(p.getUUID(), k);
			}
			biten++;
			AbilityManager.hudYenile(p);
			if (k.asil.sampiyon instanceof Oduncu o) {
				HataKalkani.calistir(k.asil.sampiyon.id() + ".oduncBitti", () -> o.oduncBitti(p, k.asil, neden));
			}
			return;
		}
		HataKalkani.calistir("ödünç: kanal", () -> Kanal.kes(p));
		Hareket.durdur(p);
		Zamanlayici.temizle(p);
		IkiAsamali.temizle(p);
		ModelBayraklari.temizle(p);
		KAYITLAR.remove(p.getUUID());
		biten++;
		k.misafir.statlar.catalEsitle();
		k.asil.statlar.catalDon(k.misafir.statlar);
		p.removeAttached(GORUNUM);
		if (k.esyaYedek != null) esyalariGeriVer(p, k);
		if (AbilityManager.asilDurum(p) == k.asil && neden != Neden.SIFIRLAMA) {
			StatMotoru.uygula(p, k.asil.statlar);
			if (p.isAlive()) p.setHealth(Math.max(1, p.getMaxHealth() * oran));
		}
		AbilityManager.hudYenile(p);
		if (k.asil.sampiyon instanceof Oduncu o) {
			HataKalkani.calistir(k.asil.sampiyon.id() + ".oduncBitti", () -> o.oduncBitti(p, k.asil, neden));
		}
	}

	private static final StackWalker YIGIN = StackWalker.getInstance();
	private static final String SAMPIYON_PAKETI = Champion.class.getPackageName() + ".champions.";
	private static final String STAT_PAKETI = Statlar.class.getPackageName() + ".", MAC_PAKETI = Mac.class.getPackageName() + ".";
	/** {@link #misafirKodu} çağrı yığınında en çok bu kadar kare geriye bakar. */
	private static final int YIGIN_DERINLIGI = 24;

	/**
	 * Çatal statlara şu an süreli bonus yazan kod ödünç şampiyonun kendi sınıfı mı ({@link Statlar#misafirEtiketi})? Çağrı
	 * yığınında bonusa en yakın "sahip" karesine bakılır: önce bir eşya / rün / maç sınıfı geliyorsa (yetenek hasarının
	 * tetiklediği eşya pasifi) ya da en yakın şampiyon sınıfı ödünç şampiyon değilse hayır. Yalnız ödünç sürerken ve yalnız
	 * süreli bonus yazılırken çalışır. Sahibi ödünç şampiyonla aynı sınıftansa (Viego Viego'yu ele geçirdi) ayırt edilemez: hayır.
	 */
	private static boolean misafirKodu(Champion misafir, Champion sahip) {
		if (misafir.getClass() == sahip.getClass()) return false;
		String ad = misafir.getClass().getName();
		return YIGIN.walk(kareler -> kareler.limit(YIGIN_DERINLIGI).map(StackWalker.StackFrame::getClassName)
				.filter(c -> c.startsWith(SAMPIYON_PAKETI) || c.startsWith(MAC_PAKETI)
						|| (c.startsWith(STAT_PAKETI) && !c.equals(Statlar.class.getName())))
				.findFirst().map(c -> c.equals(ad) || c.startsWith(ad + "$")).orElse(false));
	}

	private static void esyalariTak(ServerPlayer p, Kayit k, Kaynak kaynak) {
		Mac.Istatistik ist = Mac.mactaMi(p) ? Mac.istatistik(p) : null;
		if (ist == null) return;
		k.esyaYedek = new ArrayList<>(ist.esyalar);
		k.adetYedek = ist.adetler.clone();
		int n = Math.min(com.kuzencraft.sampiyonlar.mac.Totemler.YUVA, Math.min(ist.esyalar.size(), kaynak.esyalar().size()));
		for (int i = 0; i < n; i++) {
			if (i == TabloPayload.GOREV_YUVASI && !ist.gorevYuvasi) continue; // görev yuvası kapalıysa çizme sığmaz
			ist.esyalar.set(i, kaynak.esyalar().get(i));
			ist.adetler[i] = kaynak.adetler() == null || i >= kaynak.adetler().length ? 0 : kaynak.adetler()[i];
		}
		HataKalkani.calistir("ödünç: eşya", () -> com.kuzencraft.sampiyonlar.mac.Dukkan.statlariUygula(p));
	}

	private static void esyalariGeriVer(ServerPlayer p, Kayit k) {
		Mac.Istatistik ist = Mac.istatistikUuid(p.getUUID());
		if (ist == null) return;
		for (int i = 0; i < Math.min(ist.esyalar.size(), k.esyaYedek.size()); i++) {
			if (i == com.kuzencraft.sampiyonlar.mac.Totemler.YUVA) continue; // totem ödünç sırasında da sahibinindi (değişmiş olabilir)
			ist.esyalar.set(i, k.esyaYedek.get(i));
			ist.adetler[i] = k.adetYedek[i];
		}
		if (AbilityManager.asilDurum(p) == k.asil) {
			HataKalkani.calistir("ödünç: eşya iadesi", () -> com.kuzencraft.sampiyonlar.mac.Dukkan.statlariUygula(p));
		}
	}

	// --- Tick ve HUD --------------------------------------------------------------------------------------------------------

	/** {@code AbilityManager} her tick (şampiyon tick'lerinden sonra): seviye eşitleme, süre, HUD paketi. */
	static void tick(ServerPlayer p) {
		Kayit artci = ARTCI.get(p.getUUID());
		if (artci != null && (p.level().getGameTime() >= artci.kullanimBitis || AbilityManager.asilDurum(p) != artci.asil)) artciBitir(p);
		Kayit k = KAYITLAR.get(p.getUUID());
		if (k != null && !k.ayar.tam) { // tek yuva: yansımanın seviyesi sahibinden; süre / kullanım sonrası penceresi
			k.misafir.statlar.yansimaEsitle();
			long simdi = p.level().getGameTime();
			boolean bitti = simdi >= bitis(k);
			// Atıldıktan sonra: en az süre geçti ve yuva tekrar basılamıyorsa (tek atışlık ulti) hemen biter; tekrar basışlı
			// ulti (pencere açık) kullanım sonrası penceresi boyunca yaşar
			if (!bitti && k.kullanildi() && simdi >= k.kullanimAni + k.ayar.kullanimEnAz() && !tekrarAcik(p, k)) bitti = true;
			if (bitti) {
				bitir(p, Neden.SURE);
				k = null;
			}
		} else if (k != null) {
			k.misafir.statlar.catalEsitle();
			// Ödünç kit bedelsizdir: bedeli kendisi düşen (ikinci basış, basılı tutma) ya da manaya / enerjiye bakan kit kaynaksız kalmasın
			Statlar ms = k.misafir.statlar;
			if (ms.bedelsiz && ms.veri != null && ms.veri.kaynak.bedelli()) ms.mana = ms.maxMana();
			if (p.level().getGameTime() >= bitis(k)) {
				bitir(p, Neden.SURE);
				k = null;
			}
		}
		if (!ServerPlayNetworking.canSend(p, OduncPayload.TYPE)) return;
		int simdi = p.level().getServer().getTickCount();
		if (k == null) {
			if (GONDER.gerekli(p, OduncPayload.BOS, simdi) ) ServerPlayNetworking.send(p, OduncPayload.BOS);
			return;
		}
		// Kalan her tick değişir: kalan hariç karşılaştır (istemci kendi sayar; tazeleme kaymayı düzeltir)
		OduncPayload kiyas = new OduncPayload(k.asil.sampiyon.id(), k.misafir.sampiyon.id(), k.ayar.yuvalar, k.ayar.serbest, (int) k.baslangic, k.ayar.sure);
		if (GONDER.gerekli(p, kiyas, simdi)) {
			ServerPlayNetworking.send(p, new OduncPayload(k.asil.sampiyon.id(), k.misafir.sampiyon.id(), k.ayar.yuvalar, k.ayar.serbest, kalan(p), k.ayar.sure));
		}
	}

	// --- İstemci aynası (istemcide OduncHud yazar; IstemciDurumu.sifirla siler) ---------------------------------------------

	private static volatile OduncPayload istemci = OduncPayload.BOS;
	private static volatile long istemciBitis;

	/** İstemci: sunucudan gelen son ödünç durumu ({@code simdi} = istemci dünya zamanı, tick). */
	public static void istemciAyarla(OduncPayload p, long simdi) {
		istemci = p == null ? OduncPayload.BOS : p;
		istemciBitis = simdi + istemci.kalan();
	}

	public static OduncPayload istemciDurumu() {
		return istemci;
	}

	/** İstemci: kalan süre (tick). */
	public static int istemciKalan(long simdi) {
		return istemci.bos() ? 0 : (int) Math.max(0, istemciBitis - simdi);
	}

	/** İstemci: bu yuvanın ikonu / adı / göstergesi hangi şampiyondan? ({@code hudSampiyon} = durum paketindeki kimlik) */
	public static String istemciYuvaSampiyonu(String hudSampiyon, int slot) {
		OduncPayload o = istemci;
		if (o.bos() || slot < 0 || slot > 3) return hudSampiyon;
		boolean misafirde = (o.yuvalar() & (1 << slot)) != 0;
		if (o.misafir().equals(hudSampiyon)) return misafirde ? o.misafir() : o.asil(); // tam kip: HUD ödünç şampiyonda
		if (o.asil().equals(hudSampiyon) && misafirde) return o.misafir(); // tek yuva kipi: HUD sahibinde, ödünç yuva misafirden
		return hudSampiyon;
	}

	/** Maç sınırı / sunucu duruşu: kayıtlar atılır (çevrimiçi oyuncuların ödüncü {@code AbilityManager.durumuYenile} ile zaten bitmiştir). */
	public static void hepsiniTemizle() {
		KAYITLAR.clear();
		ARTCI.clear();
		GONDER.temizle();
	}

	static {
		MacDurumu.kaydet("KitOdunc", KitOdunc::hepsiniTemizle);
		MacDurumu.kanca("KitOdunc.sayaclar", () -> { baslayan = 0; biten = 0; });
	}
}
