package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.DonusumPayload;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * İki formlu şampiyon (LoL "transform": Vahşi Cadı insan ↔ puma, Örümcek Kraliçe insan ↔ örümcek, Çekiç Mucit çekiç ↔ top;
 * Parti 21). Kurallar:
 * <ul>
 *   <li><b>Yetenek seti:</b> Q W E (yuva 0-2) formdan forma değişir, R (yuva 3) iki formda da form değiştirmedir. İkinci formun
 *       LoL sayıları json'da {@code yetenekler[4..6]}; {@link PlayerState#d}, bekleme ve mana bedeli şu anki formun kaydını
 *       okur ({@link #veriYuvasi}). Şampiyon kodu her zaman {@code durum.d(slot, ...)} yazar, formu kendisi seçmez.</li>
 *   <li><b>Ayrı beklemeler:</b> her formun Q W E beklemesi kendine; form değişince {@link PlayerState#sayaclar} öbür formun
 *       sayaçlarıyla takas edilir, formdan çıkınca beklemeler de işlemeye devam eder ({@link #tick}).</li>
 *   <li><b>Derece:</b> ikinci formun Q W E'si ya kendi yuvasının derecesiyle (Çekiç Mucit, Örümcek Kraliçe) ya ultinin
 *       derecesiyle (Vahşi Cadı'nın pumada yetenekleri: {@link Tanim#ikinciUltiDerecesi}) güçlenir.</li>
 *   <li><b>Stat:</b> formun normal vuruş menzili {@link Tanim#menziller} (yakın / uzak kuralı da: {@code Statlar.yakin});
 *       forma bağlı başka stat {@link Donusen#formStatlari} (her tick, aynı anahtarla: Örümcek Kraliçe +25 hareket).</li>
 *   <li><b>Görünüş:</b> ikinci formda {@link ModelBayraklari} bayrağı {@link Tanim#bayrak} açık; istemcide model dosyası o
 *       bayrakla ikinci model tanımına geçer ({@code ModelKurucu.bicim}) ya da parça gösterir / gizler.</li>
 *   <li><b>HUD:</b> öbür formun beklemeleri ve şu anki form {@link DonusumPayload} ile (yalnız değişince); istemci formu
 *       {@link #istemciFormu} (gösterge, ikonlar).</li>
 * </ul>
 * Kullanım: şampiyon sınıfı {@link Donusen}'i, oyuncu başı verisi ({@link Champion#yeniVeri}) {@link Sahibi}'ni uygular; R'nin
 * {@code kullan}'ında {@link #degistir}. Form durumu oyuncunun verisinde durur: şampiyon bırakılınca / maç başında / hata
 * kalkanında veri yeniden kurulur ve oyuncu ilk forma döner (bayrak {@code ModelBayraklari.temizle} ile, menzil ve stat bir
 * sonraki tick'te).
 */
public final class Donusum {
	/** İkinci formun Q W E'sinin json'daki ilk sırası ({@code yetenekler[4]}). */
	public static final int VERI_BASI = 4;
	/** İkinci formun yetenek adlarının sırası ({@code yetenekAdlari()[4..7]}: Q W E R; ikonlar {@code <id>_4.._7}). */
	public static final int AD_BASI = 4;

	/** Şampiyon sınıfı uygular. */
	public interface Donusen {
		Tanim donusumTanimi();

		/**
		 * Forma bağlı stat değişimi (menzil dışında): her tick çağrılır, form değişince kendiliğinden geri döner. Kalıcı bonusu
		 * hep aynı anahtarla yaz ({@code st.kaliciAyarla("hareketDuz", "donusum", form == 1 ? 25 : 0)}).
		 */
		default void formStatlari(ServerPlayer oyuncu, PlayerState durum, int form) {}

		/** Form değişti (R ya da {@link #formaGec}): formdan çıkınca biten etkileri burada bitir. */
		default void formDegisti(ServerPlayer oyuncu, PlayerState durum, int eski, int yeni) {}
	}

	/** Şampiyonun oyuncu başı verisi uygular: formu ve öbür formun beklemelerini taşıyan nesne. */
	public interface Sahibi {
		Donusum donusum();
	}

	/**
	 * @param menziller           form başına normal vuruş menzili (LoL birimi; 0. form, 1. form)
	 * @param ikinciUltiDerecesi  ikinci formun Q W E'si ultinin derecesiyle mi güçlenir (Vahşi Cadı)
	 * @param bayrak              ikinci formun görünüş bayrağı ({@link ModelBayraklari}, 0-30)
	 */
	public record Tanim(double[] menziller, boolean ikinciUltiDerecesi, int bayrak) {}

	private int form;
	/** Öbür formun Q W E bekleme sayaçları (tick) ve tam süreleri (HUD dairesi). */
	private final int[] sayac = new int[3], maks = new int[3];

	public int form() {
		return form;
	}

	public boolean ikinci() {
		return form == 1;
	}

	/** Öbür formun yuvadaki kalan beklemesi (tick; testler, HUD). */
	public int digerSayac(int slot) {
		return slot >= 0 && slot < 3 ? sayac[slot] : 0;
	}

	public int digerMaks(int slot) {
		return slot >= 0 && slot < 3 ? maks[slot] : 0;
	}

	/** Öbür formdaki yuvaya bekleme yaz (Vahşi Cadı: işaretlemede puma sıçrayışı); şu anki form için {@code sayaclar}. */
	public void digerBeklemeAyarla(int slot, int tick) {
		if (slot < 0 || slot > 2) return;
		sayac[slot] = Math.max(0, tick);
		maks[slot] = Math.max(maks[slot], sayac[slot]);
	}

	// --- Sorgular (motor) ---------------------------------------------------------------------------------------------------

	/** Oyuncunun dönüşüm durumu; dönüşümlü değilse null. */
	public static Donusum of(PlayerState s) {
		return s != null && s.veri instanceof Sahibi h ? h.donusum() : null;
	}

	/** Şampiyonun dönüşüm tanımı; dönüşümlü değilse null (istemcide de çağrılır). */
	public static Tanim tanim(Champion c) {
		return c instanceof Donusen d ? d.donusumTanimi() : null;
	}

	/** Bu yuvanın şu anki LoL yetenek kaydının sırası ({@code yetenekler[]}). */
	public static int veriYuvasi(PlayerState s, int slot) {
		Donusum d = of(s);
		return d != null && d.form == 1 && slot >= 0 && slot < 3 ? VERI_BASI + slot : slot;
	}

	/** Bu yuvanın derecesinin geldiği yuva ({@code Statlar.derece[]}). */
	public static int dereceYuvasi(PlayerState s, int slot) {
		Donusum d = of(s);
		if (d == null || d.form == 0 || slot < 0 || slot > 2) return slot;
		Tanim t = tanim(s.sampiyon);
		return t != null && t.ikinciUltiDerecesi() ? 3 : slot;
	}

	// --- Form değiştirme ----------------------------------------------------------------------------------------------------

	/** Öbür forma geç (R). @return her zaman true (R'nin bekleme süresi başlar) */
	public static boolean degistir(ServerPlayer p, PlayerState s) {
		Donusum d = of(s);
		if (d == null) return false;
		formaGec(p, s, 1 - d.form);
		return true;
	}

	/** Belirli forma geç (aynıysa bir şey yapmaz). Q W E beklemeleri öbür formunkilerle takas olur. */
	public static void formaGec(ServerPlayer p, PlayerState s, int yeni) {
		Donusum d = of(s);
		if (d == null || yeni == d.form || yeni < 0 || yeni > 1) return;
		int eski = d.form;
		for (int i = 0; i < 3; i++) {
			int a = s.sayaclar[i], am = s.maksSayaclar[i];
			s.sayaclar[i] = d.sayac[i];
			s.maksSayaclar[i] = d.maks[i];
			d.sayac[i] = a;
			d.maks[i] = am;
		}
		d.form = yeni;
		formUygula(p, s, d);
		if (s.sampiyon instanceof Donusen dn) dn.formDegisti(p, s, eski, yeni);
	}

	/** Formun menzili, statları ve görünüş bayrağı (değişmediyse ağa bir şey yazılmaz). */
	private static void formUygula(ServerPlayer p, PlayerState s, Donusum d) {
		Tanim t = tanim(s.sampiyon);
		if (t == null) return;
		if (s.statlar != null) s.statlar.formMenzili = t.menziller()[d.form];
		if (s.sampiyon instanceof Donusen dn && s.statlar != null) dn.formStatlari(p, s, d.form);
		ModelBayraklari.ayarla(p, t.bayrak(), d.form == 1);
	}

	/** Bütün beklemeleri (iki form) sıfırlar ({@code AbilityManager.sayaclariSifirla}). */
	static void beklemeleriSifirla(PlayerState s) {
		Donusum d = of(s);
		if (d == null) return;
		java.util.Arrays.fill(d.sayac, 0);
	}

	// --- Tick ve HUD --------------------------------------------------------------------------------------------------------

	private static final DegisinceGonder GONDERILEN = new DegisinceGonder();

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(DonusumPayload.TYPE, DonusumPayload.CODEC);
	}

	/** {@code AbilityManager} her tick (şu anki formun sayaçlarından hemen sonra): öbür formun beklemeleri, stat, HUD. */
	static void tick(ServerPlayer p, PlayerState s) {
		Donusum d = of(s);
		if (d == null) return;
		for (int i = 0; i < 3; i++) if (d.sayac[i] > 0) d.sayac[i]--;
		formUygula(p, s, d);
		if (!ServerPlayNetworking.canSend(p, DonusumPayload.TYPE)) return;
		DonusumPayload paket = new DonusumPayload(s.sampiyon.id(), d.form, List.of(d.sayac[0], d.sayac[1], d.sayac[2]),
				List.of(d.maks[0], d.maks[1], d.maks[2]));
		if (GONDERILEN.gerekli(p, paket, p.level().getServer().getTickCount())) ServerPlayNetworking.send(p, paket);
	}

	// --- İstemci aynası (istemcide DonusumHud yazar; IstemciDurumu.sifirla siler) -------------------------------------------

	private static volatile DonusumPayload istemci = DonusumPayload.BOS;

	/** İstemci: sunucudan gelen son dönüşüm durumu. */
	public static void istemciAyarla(DonusumPayload p) {
		istemci = p == null ? DonusumPayload.BOS : p;
	}

	public static DonusumPayload istemciDurumu() {
		return istemci;
	}

	/** İstemci: yerel oyuncunun bu şampiyondaki formu (bilinmiyorsa 0). Şampiyonun {@code nisan}'ı buna bakar. */
	public static int istemciFormu(Champion c) {
		DonusumPayload d = istemci;
		return c != null && c.id().equals(d.sampiyon()) ? d.form() : 0;
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Donusum", GONDERILEN::temizle); } // sıfırlama defteri
}
