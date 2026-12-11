package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.HucreAlani;
import com.kuzencraft.sampiyonlar.champion.Itme;
import com.kuzencraft.sampiyonlar.champion.Kalinti;
import com.kuzencraft.sampiyonlar.champion.Kamuflaj;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitOdunc;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Viego (Parti 24): Kara Sis'in efendisi, yıkık kral; öldürdüğü rakibin bedenine girip onun kitiyle dövüşür.
 * <ul>
 *   <li>Pasif – Kralın Hükmü: 3 sn içinde hasar verdiği rakip şampiyon ölünce yerinde 8 sn bir hortlak kalır (ortak
 *       {@link Kalinti}). Viego hortlağa normal vuruşla saldırınca 1 sn sarar (hedef alınamaz), yerine geçer, iyileşir ve
 *       10 sn o şampiyonu <b>ele geçirir</b> (ortak {@link KitOdunc}): onun biçimi, normal vuruşu, temel yetenekleri ve
 *       eşyaları; ulti yuvasında kendi Kederli Yürek'i bedelsiz durur, kullanınca ele geçirme biter.</li>
 *   <li>1 – Mahvolmuş Kralın Kılıcı (Q): öne saplama (fiziksel). Pasif: vuruşlar hedefin mevcut canının yüzdesi kadar ek
 *       hasar verir; yetenekle vurduğu hedefe sonraki vuruşu ikinci kez iner ve iyileştirir.</li>
 *   <li>2 – Hortlağın Dişleri (W): basılı tutunca şarj olur; bırakınca öne atılır ve ilk düşmanı sersemleten sis topu atar.</li>
 *   <li>3 – Ecel Yolu (E): hayalet salar; geçtiği yerde ve çarptığı duvarın çevresinde sis kalır. Siste saldırı hızı; saldırmadıkça
 *       hareket hızı ve kamuflaj (ortak {@link Kamuflaj}).</li>
 *   <li>4 – Kederli Yürek (R): seçilen yere ışınlanır; en yaralı rakip şampiyona eksik canına göre hasar, çevredekilere
 *       fiziksel hasar ve itme.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → yikik_kral}). Ele geçirme sürerken bu sınıfın {@code tick},
 * {@code saldiriIsabet}, {@code katilim} kancaları asıl durumla çağrılmaya devam eder ({@code KitOdunc.asilaDa}).
 */
@KayitSirasi(74)
@StilAraligi(24100)
public class YikikKral extends Champion implements KitOdunc.Oduncu {
	// Görsel stiller (24100-24199; çizimleri istemcide client/efekt/stil/YikikKralEfektleri)
	public static final int STIL_YK_HORTLAK = 24101;  // sis hortlağı: ölen şampiyonun silueti (varlık; Kalinti.ETIKET)
	public static final int STIL_YK_SARMA = 24102;    // hortlağı sarma: Viego'dan hortlağa sis bağı (bağ)
	public static final int STIL_YK_ELE = 24103;      // ele geçirilmiş beden: kara sis ve kırık taç işareti (varlık)
	public static final int STIL_YK_KILIC = 24104;    // Q saplaması (ışın)
	public static final int STIL_YK_ISARET = 24105;   // Q işareti: hedefte sis lekesi (varlık)
	public static final int STIL_YK_IKINCI = 24106;   // ikinci vuruş / pasif darbesi (patlama)
	public static final int STIL_YK_SARJ = 24107;     // W şarjı: elde toplanan sis (varlık)
	public static final int STIL_YK_AGIZ = 24108;     // W sis topu: dişli hortlak (mermi)
	public static final int STIL_YK_SERSEM = 24109;   // W isabeti (patlama)
	public static final int STIL_YK_HAYALET = 24110;  // E hayaleti (mermi)
	public static final int STIL_YK_SIS = 24111;      // E sisi (yer)
	public static final int STIL_YK_SISTE = 24112;    // siste Viego: sis sarmalı (varlık)
	public static final int STIL_YK_R_NISAN = 24113;  // R iniş noktası (yer)
	public static final int STIL_YK_R = 24114;        // R darbesi (patlama)
	public static final int STIL_YK_DAGILMA = 24115;  // sise karışma / bedenden çıkma (patlama)

	private static final int KILIC = 0, AGIZ = 1, YOL = 2, YIKIM = 3;
	/** Model klipleri ({@code ModelAnimasyon.OZEL + n}). */
	public static final int ANIM_SARMA = 0, ANIM_BIRAK = 1;

	public YikikKral() {
		super("yikik_kral", "Viego");
	}

	/** Hortlağın taşıdığı kayıt ({@link Kalinti#veri}): ödünç alınacak kit ve ölenin azami canı (LoL; iyileşme için). */
	public record Hortlak(KitOdunc.Kaynak kaynak, double azamiCan) {}

	/**
	 * Ecel Yolu sisi: hayaletin yolu boyunca şerit + çarptığı arazi parçasının çevresi, hücre kümesi olarak (ortak
	 * {@link HucreAlani}; atılırken bir kez hesaplanır). {@code bekleyen}: henüz gösterilmemiş görsel karoları (sis
	 * yayıldıkça sırayla gösterilir), {@code gorseller}: gösterilenlerin efekt kimlikleri.
	 */
	private record Sis(HucreAlani alan, ArrayDeque<HucreAlani.Karo> bekleyen, List<Integer> gorseller, double dikey, Vec3 bas) {}

	static final class Veri {
		// Pasif: sarılan hortlak
		Kalinti sarilan;
		int sarmaGorsel = -1, eleGorsel = -1;
		// Q: işaretler (varlık kimliği → {bitiş, görsel}) ve sarma kilidi
		final Map<Integer, long[]> isaret = new HashMap<>();
		long kilit;
		// W
		boolean wSarj, wBirak;
		long wBas;
		int wGorsel = -1;
		// E
		final List<Sis> sisler = new ArrayList<>();
		long eBozuk;
		int sisteGorsel = -1;
		boolean siste;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Mahvolmuş Kralın Kılıcı", "Hortlağın Dişleri", "Ecel Yolu", "Kederli Yürek"};
	}

	@Override
	public String rol() {
		return "Suikastçı · Dövüşçü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Kralın Hükmü",
				"3 sn içinde hasar verdiğin rakip şampiyon ölünce yerinde 8 sn bir hortlak kalır. Hortlağa normal vuruşla saldırınca "
						+ "1 sn onu sararsın (hedef alınamazsın), yerine geçer, iyileşir ve 10 sn o şampiyonu ele geçirirsin: onun biçimi, "
						+ "normal vuruşu, temel yetenekleri ve eşyaları senindir (mana harcamaz). Ulti yuvasında Kederli Yürek bedelsiz "
						+ "durur; kullanınca ele geçirme biter. Rakip şampiyonlara doğru %10 hızlı koşarsın."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Kılıcını öne saplarsın (11 blok): 25-85 (+%70 SG) fiziksel, kritik şansına göre +%60'a kadar. Pasif: vuruşların "
						+ "hedefin mevcut canının %2-6'sı kadar ek fiziksel verir; yetenekle vurduğun hedefe 4 sn içindeki ilk vuruşun ikinci "
						+ "kez iner: %20 SG (+%15 YG) fiziksel ve verdiği hasarın %100-150'si kadar iyileşme. (5-3 sn)",
				"Basılı tut: 1 sn içinde menzil ve sersemletme büyür (en çok 3 sn tutulur). Bırakınca 5 blok atılır ve sis topu "
						+ "atarsın (9-16 blok): ilk düşmana 80-300 (+%100 YG) büyü ve 0,25-1,25 sn sersemletme. (8 sn)",
				"Öne bir hayalet salarsın (14 blok): geçtiği yerde ve çarptığı duvarın çevresinde 8 sn sis kalır. Siste %30-50 saldırı "
						+ "hızı kazanırsın; saldırmadıkça ve yetenek kullanmadıkça %25-35 (+%4/100 YG) hareket hızı ve kamuflaj. (14-6 sn)",
				"Bedeni bırakıp seçtiğin yere ışınlanırsın (9 blok): 5 blok çevrendeki en yaralı rakip şampiyona eksik canının "
						+ "%12-20'si (+%5/100 bonus SG) fiziksel ve kısa yavaşlatma; çevredekilere %120 SG fiziksel (kritik şansına göre "
						+ "+%70'e kadar) ve itme. (120-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case KILIC -> Nisan.cizgi(lolBlok(KILIC, "menzil"), lolBlok(KILIC, "genislik"));
			case AGIZ -> Nisan.cizgi(lolBlok(AGIZ, "menzil"), lolBlok(AGIZ, "genislik"));
			case YOL -> Nisan.cizgi(lolBlok(YOL, "menzil"), lolBlok(YOL, "genislik"));
			case YIKIM -> Nisan.alan(lolBlok(YIKIM, "menzil"), lolBlok(YIKIM, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KILIC -> 5 * 20;
			case AGIZ -> 8 * 20;
			case YOL -> 14 * 20;
			case YIKIM -> 120 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tutulabilir(int slot) {
		return slot == AGIZ;
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == AGIZ && v.wSarj;
	}

	/** Kederli Yürek ışınlanmadır: köklü / yere bağlıyken kullanılmaz. Hortlağın Dişleri köklüyken atılmadan atılır. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == YIKIM;
	}

	private LolVeri.Yetenek pasifVeri() {
		return LolVeri.get(id()).pasif;
	}

	private static Vec3 orta(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	private static double ara(double a, double b, double t) {
		return a + (b - a) * Math.max(0, Math.min(1, t));
	}

	/** Oyuncunun şu an geçerli statları: ele geçirmede ödünç bedenin statları (asıl durumun statları o sırada bekler). */
	private static Statlar canliStat(ServerPlayer oyuncu, PlayerState durum) {
		PlayerState e = AbilityManager.durum(oyuncu);
		return e != null && e.statlar != null ? e.statlar : durum.statlar;
	}

	/** Kritik hasarı çarpanı (2,0 + eşya bonusu). */
	private static double kritikHasari(Statlar st) {
		return (LolVeri.ekonomi().get("kritikHasarTaban").getAsDouble() + st.bonus("kritikHasari")) * st.kritikHasarCarpani();
	}

	/** Kritik şansına göre büyüyen yetenek çarpanı: 1 + şans × oran × (kritik hasarı − 1). */
	private static double kritikCarpani(Statlar st, double oran) {
		return st == null ? 1 : 1 + st.kritik() * oran * (kritikHasari(st) - 1);
	}

	/** Bu durum, Viego'yu ele geçirmiş başka bir Viego'nun ödünç durumu mu? Pasifler yalnız asıl durumda işler (çift saymasın). */
	private boolean oduncViego(ServerPlayer oyuncu, PlayerState durum) {
		return KitOdunc.misafirMi(durum);
	}

	private static boolean canavar(LivingEntity e) {
		return e instanceof OrmanCanavari || e instanceof EpikCanavar;
	}

	private static boolean buyukCanavar(LivingEntity e) {
		if (e instanceof EpikCanavar) return true;
		if (!(e instanceof OrmanCanavari c)) return false;
		for (var b : OrmanYavrusu.veri().getAsJsonArray("buyukler")) if (b.getAsString().equals(c.tur())) return true;
		return false;
	}

	// --- Pasif: Kralın Hükmü -----------------------------------------------------------------------------------------------------

	@Override
	public void katilim(ServerPlayer oyuncu, PlayerState durum, LivingEntity olen, int tickOnce) {
		if (oduncViego(oyuncu, durum) || olen == oyuncu || oyuncu.isAlliedTo(olen)) return;
		var pv = pasifVeri();
		if (tickOnce > Math.round(pv.d("pencere") * 20)) return;
		KitOdunc.Kaynak kaynak = null;
		if (olen instanceof ServerPlayer o) {
			kaynak = KitOdunc.Kaynak.of(o);
		} else if (olen instanceof Kukla && Ayarlar.get().kuklaOlumPasifleri && !Mac.mactaMi(oyuncu)) {
			// Kum havuzu kolaylığı (config ayarı, varsayılan kapalı; LoL'de yok): kukla rastgele bir şampiyonun hortlağını bırakır
			List<Champion> hepsi = new ArrayList<>(ChampionRegistry.all());
			hepsi.remove(this);
			if (!hepsi.isEmpty()) kaynak = KitOdunc.Kaynak.tam(hepsi.get(oyuncu.getRandom().nextInt(hepsi.size())));
		}
		if (kaynak == null) return;
		hortlakBirak(oyuncu, olen.position(), kaynak, Hasar.lolCan(olen, olen.getMaxHealth()));
	}

	/** {@code yer}'e bu oyuncunun saldırabileceği bir hortlak bırakır (testler de çağırır). */
	public static Kalinti hortlakBirak(ServerPlayer oyuncu, Vec3 yer, KitOdunc.Kaynak kaynak, double azamiCan) {
		PlayerState asil = AbilityManager.asilDurum(oyuncu);
		if (asil == null || !(asil.sampiyon instanceof YikikKral yk) || kaynak == null) return null;
		int omur = (int) Math.round(yk.pasifVeri().d("hortlakSure") * 20);
		Kalinti k = Kalinti.koy(oyuncu, yer, kaynak.sampiyon().id(), omur, STIL_YK_HORTLAK, yk::hortlagaSaldir);
		if (k == null) return null;
		k.veri = new Hortlak(kaynak, azamiCan);
		oyuncu.level().playSound(null, yer.x, yer.y, yer.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.4F, 0.6F);
		return k;
	}

	/** Viego hortlağına normal vuruşla saldırdı: süren ele geçirme biter, 1 sn sarma başlar. */
	private void hortlagaSaldir(Kalinti k, ServerPlayer oyuncu) {
		PlayerState asil = AbilityManager.asilDurum(oyuncu);
		if (asil == null || asil.sampiyon != this || !(asil.veri instanceof Veri v)) return;
		if (v.sarilan != null || !(k.veri instanceof Hortlak) || !k.isAlive()) return;
		ServerLevel level = oyuncu.level();
		if (v.wSarj) agizKes(oyuncu, asil, v);
		KitOdunc.bitir(oyuncu, KitOdunc.Neden.ISTEK); // başka hortlağa saldırmak ele geçirmeyi bitirir
		int sure = Math.max(1, (int) Math.round(pasifVeri().d("sarma") * 20));
		v.sarilan = k;
		k.omruDurdur(true);
		Dokunulmazlik.ver(oyuncu, sure + 2);
		if (asil.statlar != null) asil.statlar.sonrakiSaldiri = Math.max(asil.statlar.sonrakiSaldiri, level.getGameTime() + sure);
		v.sarmaGorsel = GorselEfekt.bag(level, STIL_YK_SARMA, oyuncu, k, 0.6, sure + 2);
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_SARMA, 0);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.7F, 1.5F);
		Kanal.baslat(oyuncu, sure, true, null, () -> eleGecir(oyuncu, asil, v, k), () -> sarmaIptal(oyuncu, v));
	}

	private void sarmaBitir(ServerPlayer oyuncu, Veri v) {
		if (v.sarmaGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.sarmaGorsel, oyuncu.position());
		v.sarmaGorsel = -1;
		v.sarilan = null;
		Dokunulmazlik.kaldir(oyuncu);
	}

	/** Sarma kesildi (ölüm, şampiyon değişimi): hortlak kalan süresiyle yerinde kalır. */
	private void sarmaIptal(ServerPlayer oyuncu, Veri v) {
		Kalinti k = v.sarilan;
		if (k == null) return;
		k.omruDurdur(false);
		sarmaBitir(oyuncu, v);
		ModelAnimasyon.dur(oyuncu, ModelAnimasyon.OZEL + ANIM_SARMA);
	}

	/** Sarma bitti: hortlağın yerine geç, iyileş, bedeni ele geçir. */
	private void eleGecir(ServerPlayer oyuncu, PlayerState asil, Veri v, Kalinti k) {
		sarmaBitir(oyuncu, v);
		if (!k.isAlive() || !(k.veri instanceof Hortlak h) || !oyuncu.isAlive() || asil.statlar == null) return;
		ServerLevel level = oyuncu.level();
		var pv = pasifVeri();
		Vec3 yer = k.position();
		k.kaldir();
		GorselEfekt.patlama(level, STIL_YK_DAGILMA, orta(oyuncu), 1.4, 10);
		Hareket.isinlanNoktaya(oyuncu, yer);
		// İyileşme: hedefin azami canının yüzdesi (Viego'nun kendi statlarıyla)
		Statlar st = asil.statlar;
		double yuzde = pv.d("iyilesmeYuzde") + st.bonusAd() * pv.d("iyilesmeBonusAd") + st.ap() * pv.d("iyilesmeAp")
				+ st.bonusSaldiriHizi() * pv.d("iyilesmeBonusSH") + st.bonusCan() * pv.d("iyilesmeBonusCan");
		sonIyilesme = h.azamiCan() * yuzde / 100;
		Destek.iyilestir(oyuncu, (float) sonIyilesme);
		int sure = (int) Math.round(pv.d("sure") * 20);
		KitOdunc.Kayit kayit = KitOdunc.baslat(oyuncu, h.kaynak(),
				new KitOdunc.Ayar(0b0111, true, sure, 1 << YIKIM, (int) Math.round(pv.d("ultiKilit") * 20), pv.d("mcEsyalarHedefin") > 0));
		if (kayit == null) return;
		v.eleGorsel = GorselEfekt.varlik(level, STIL_YK_ELE, oyuncu, 1, sure + 5);
		GorselEfekt.patlama(level, STIL_YK_DAGILMA, yer.add(0, 1, 0), 1.8, 12);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.35F, 1.7F);
	}

	/** {@link KitOdunc.Oduncu}: ele geçirme bitti (süre, R, başka hortlak, ölüm). */
	@Override
	public void oduncBitti(ServerPlayer oyuncu, PlayerState asil, KitOdunc.Neden neden) {
		if (!(asil.veri instanceof Veri v)) return;
		if (v.eleGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.eleGorsel, oyuncu.position());
		v.eleGorsel = -1;
		if (neden != KitOdunc.Neden.SIFIRLAMA && oyuncu.isAlive()) {
			GorselEfekt.patlama(oyuncu.level(), STIL_YK_DAGILMA, orta(oyuncu), 1.4, 10);
		}
	}

	/** Ele geçirmede: bakış yönünde, menzildeki bir rakip şampiyona doğru hareket hızı. */
	private void eleHizi(ServerPlayer oyuncu, PlayerState durum, long simdi) {
		var pv = pasifVeri();
		double menzil = LolVeri.blok(pv.d("hizMenzil"));
		Vec3 bakis = Hedefleme.duzBakis(oyuncu);
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil, 12)) {
			if (!(e instanceof ServerPlayer) && !(e instanceof Kukla)) continue;
			Vec3 f = e.position().subtract(oyuncu.position());
			if (f.x * bakis.x + f.z * bakis.z <= 0) continue;
			canliStat(oyuncu, durum).geciciEkle("hareket", "yk_ele_hiz", pv.d("hiz"), 6, simdi);
			return;
		}
	}

	// --- Normal vuruş: Q pasifi ---------------------------------------------------------------------------------------------------

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return v.sarilan == null && oyuncu.level().getGameTime() >= v.kilit && !v.wSarj;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (oduncViego(oyuncu, durum) || !(durum.veri instanceof Veri v)) return;
		long simdi = oyuncu.level().getGameTime();
		sisBoz(oyuncu, durum, v, hedef);
		if (hedef instanceof Yapi || !durum.ogrenildi(KILIC)) return;
		Statlar st = canliStat(oyuncu, durum);
		// Mevcut can yüzdesi vuruşun kendi hasarı düşülmeden önceki canla hesaplanır (LoL)
		if (hedef.isAlive()) kilicIsabeti(oyuncu, durum, st, hedef, OtomatikSaldiri.vurusOncesiCan, kritik);
		long[] i = v.isaret.remove(hedef.getId());
		if (i == null) return;
		GorselEfekt.bitir(oyuncu.level(), (int) i[1], hedef.position());
		if (simdi > i[0] || !hedef.isAlive() || st == null) return;
		// İkinci vuruş: %20 SG (+%15 YG) fiziksel, kritik vurabilir (asıl vuruş kritikse), verdiği hasar kadar iyileşme.
		// Kendi bedeninde gerçekten ikinci kez vurur: isabet etkileri (kılıcın can yüzdesi dahil) bir daha işler.
		// Ele geçirmede ikinci vuruş yoktur: aynı hasar "isabette ek hasar" olur, isabet etkilerini tetiklemez (LoL).
		boolean ele = KitOdunc.aktif(oyuncu);
		double ikinci = (st.ad() * durum.d(KILIC, "ikinciAdOrani") + st.ap() * durum.d(KILIC, "ikinciApOrani")) * (kritik ? kritikHasari(st) : 1);
		float ikinciOnce = hedef.getHealth();
		float kayip = Hasar.procHasar(oyuncu, hedef, ikinci, Hasar.Tur.FIZIKSEL);
		sonIkinciEtkili = !ele;
		if (!ele && hedef.isAlive()) kilicIsabeti(oyuncu, durum, st, hedef, ikinciOnce, kritik);
		if (!ele && hedef.isAlive()) EsyaPasifleri.isabetEtkileri(oyuncu, hedef, false);
		double oran = hedef instanceof Minyon ? durum.d(KILIC, "iyilesmeMinyon")
				: canavar(hedef) ? durum.d(KILIC, "iyilesmeCanavar") : durum.d(KILIC, "iyilesmeSampiyon");
		sonIkinci = ikinci;
		sonIkinciIyilesme = Hasar.lolCan(hedef, kayip) * oran;
		if (sonIkinciIyilesme > 0) Destek.iyilestir(oyuncu, (float) sonIkinciIyilesme, false);
		GorselEfekt.patlama(oyuncu.level(), STIL_YK_IKINCI, orta(hedef), 1.3, 8);
		oyuncu.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 1.5F);
	}

	/**
	 * Kılıcın isabet etkisi: hedefin mevcut canının yüzdesi (en az taban; canavara sınırlı; kritikte büyür).
	 * @param can hedefin, bu isabeti taşıyan vuruşun hasarı düşülmeden önceki canı (Minecraft canı)
	 */
	private void kilicIsabeti(ServerPlayer oyuncu, PlayerState durum, Statlar st, LivingEntity hedef, float can, boolean kritik) {
		double h = Math.max(durum.d(KILIC, "isabetEnAz"), Hasar.lolCan(hedef, Math.max(can, hedef.getHealth())) * durum.d(KILIC, "isabetYuzde"));
		if (kritik && st != null) h *= 1 + durum.d(KILIC, "isabetKritikOrani") * (kritikHasari(st) - 1);
		if (canavar(hedef)) h = Math.min(h, durum.d(KILIC, "canavarSinir"));
		sonIsabet = h;
		Hasar.procHasar(oyuncu, hedef, h, Hasar.Tur.FIZIKSEL);
	}

	/**
	 * Viego'nun (ele geçirdiği bedenin de) yetenek hasarı hedefi işaretler; verdiği her hasar sis kamuflajını bozar.
	 * Yetenek hasarında {@code vurdu} çağrılmadığı için dünyadaki hasar dinleyicisinden okunur.
	 */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(kaynak.getEntity() instanceof ServerPlayer oyuncu) || hedef == oyuncu) return;
		PlayerState asil = AbilityManager.asilDurum(oyuncu);
		if (asil == null || asil.sampiyon != this || !(asil.veri instanceof Veri v)) return;
		sisBoz(oyuncu, asil, v, hedef);
		if (!Hasar.yetenekAktif() || Hasar.procAktif() || hedef instanceof Yapi || !hedef.isAlive() || !asil.ogrenildi(KILIC)) return;
		ServerLevel level = oyuncu.level();
		int sure = asil.tick(KILIC, "isaretSure");
		long[] eski = v.isaret.get(hedef.getId());
		if (eski != null) GorselEfekt.bitir(level, (int) eski[1], hedef.position());
		v.isaret.put(hedef.getId(), new long[] {level.getGameTime() + sure, GorselEfekt.varlik(level, STIL_YK_ISARET, hedef, 1, sure)});
	}

	// --- Yetenekler ---------------------------------------------------------------------------------------------------------------

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		if (v.sarilan != null || simdi < v.kilit) return false; // hortlağı sararken / Q-R sarmasında yetenek yok
		if (v.wSarj && slot != AGIZ && slot != YOL) return false; // şarjda yalnız Ecel Yolu
		return switch (slot) {
			case KILIC -> kilic(oyuncu, durum, v);
			case AGIZ -> agiz(oyuncu, durum, v);
			case YOL -> yol(oyuncu, durum, v);
			case YIKIM -> yikim(oyuncu, durum, v);
			default -> false;
		};
	}

	// 1: Mahvolmuş Kralın Kılıcı

	private boolean kilic(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		// Sarma süresi saldırı hızıyla kısalır: 0,23 / toplam saldırı hızı (taban hızda 0,35 sn; ele geçirmede bedenin hızı)
		Statlar hiz = canliStat(oyuncu, durum);
		int gecikme = hiz == null ? Math.max(1, durum.tick(KILIC, "gecikme"))
				: Math.max(1, (int) Math.round(durum.d(KILIC, "gecikmeSaldiriHizi") / hiz.saldiriHizi() * 20));
		sonQSarma = gecikme;
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		v.kilit = level.getGameTime() + gecikme;
		sisBoz(oyuncu, durum, v, null);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.9F, 0.7F);
		Zamanlayici.sonra(oyuncu, gecikme, () -> {
			Statlar st = canliStat(oyuncu, durum);
			double menzil = durum.blok(KILIC, "menzil"), yari = durum.blok(KILIC, "genislik") / 2;
			double hasar = (durum.d(KILIC, "hasar") + durum.ad() * durum.d(KILIC, "adOrani")) * kritikCarpani(st, durum.d(KILIC, "kritikOrani"));
			Vec3 bas = oyuncu.position().add(0, 1.0, 0);
			sonQ = hasar;
			GorselEfekt.isin(level, STIL_YK_KILIC, bas.add(yon.scale(0.8)), Hedefleme.isinSonu(oyuncu, bas, yon, menzil), yari, 7);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.6F);
			for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, bas, yon, menzil, yari)) {
				if (e instanceof Yapi) continue;
				Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
			}
		});
		return true;
	}

	// 2: Hortlağın Dişleri

	private boolean agiz(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.wSarj) { // tutmayan istemci / ikinci basış: bırakma gibi
			agizBirak(oyuncu, durum, v);
			return false;
		}
		ServerLevel level = oyuncu.level();
		v.wSarj = true;
		v.wBirak = false;
		v.wBas = level.getGameTime();
		int tutma = durum.tick(AGIZ, "tutmaSure");
		v.wGorsel = GorselEfekt.varlik(level, STIL_YK_SARJ, oyuncu, 1, tutma + 2);
		sisBoz(oyuncu, durum, v, null);
		Kanal.baslat(oyuncu, tutma, false, null, () -> agizBosa(oyuncu, durum, v), () -> {
			if (!v.wBirak) agizKesildi(oyuncu, durum, v);
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.5F, 1.6F);
		return true;
	}

	@Override
	public void tusBirakildi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		if (slot != AGIZ) return;
		Veri v = durum.veri();
		if (v.wSarj) agizBirak(oyuncu, durum, v);
	}

	private void sarjBitir(ServerPlayer oyuncu, Veri v) {
		v.wSarj = false;
		if (v.wGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.wGorsel, oyuncu.position());
		v.wGorsel = -1;
	}

	/** Tutma süresi doldu, bırakılmadı: iptal, tam bekleme. */
	private void agizBosa(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.wSarj) return;
		sarjBitir(oyuncu, v);
		ModelAnimasyon.dur(oyuncu, AGIZ);
		durum.sayaclar[AGIZ] = durum.maksSayaclar[AGIZ];
	}

	/** Sersemletme / susturma / ölüm şarjı kesti: kısa bekleme. */
	private void agizKesildi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.wSarj) return;
		sarjBitir(oyuncu, v);
		ModelAnimasyon.dur(oyuncu, AGIZ);
		int b = durum.tick(AGIZ, "kesilmeBekleme");
		durum.sayaclar[AGIZ] = b;
		durum.maksSayaclar[AGIZ] = b;
	}

	/** Şarjı Viego'nun kendisi bıraktı (hortlağa saldırdı): kesilmiş sayılır. */
	private void agizKes(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.wBirak = true;
		Kanal.kes(oyuncu);
		v.wBirak = false;
		agizKesildi(oyuncu, durum, v);
	}

	private void agizBirak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double sn = (level.getGameTime() - v.wBas) / 20.0;
		v.wBirak = true;
		sarjBitir(oyuncu, v);
		Kanal.kes(oyuncu);
		double t = sn / Math.max(0.05, durum.d(AGIZ, "sarjSure"));
		double menzil = ara(durum.blok(AGIZ, "menzilEnAz"), durum.blok(AGIZ, "menzil"), t);
		int sersem = (int) Math.round(ara(durum.d(AGIZ, "sersemEnAz"), durum.d(AGIZ, "sersem"), t) * 20);
		double hasar = durum.d(AGIZ, "hasar") + durum.ap() * durum.d(AGIZ, "apOrani");
		// Bekleme bırakınca başlar (LoL): şarj boyunca işleyen sayaç tam değere döner
		durum.sayaclar[AGIZ] = durum.maksSayaclar[AGIZ];
		Statlar st = canliStat(oyuncu, durum);
		if (st != null) st.sonrakiSaldiri = 0; // saldırı zamanlayıcısını sıfırlar
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		sonW = new double[] {sn, menzil, sersem, hasar};
		Mermi.firlat(new Mermi(oyuncu, Hedefleme.namlu(oyuncu, 0.6), yon, durum.blok(AGIZ, "hiz") / 20, menzil)
				.genislik(durum.blok(AGIZ, "genislik") / 2 + 0.2)
				.maksIsabet(1)
				.filtre(e -> !(e instanceof Yapi))
				.gorsel(STIL_YK_AGIZ, 0.9F)
				.isabet((e, m) -> {
					Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
					if (e.isAlive()) KitleKontrol.sersemlet(e, sersem);
					GorselEfekt.patlama(level, STIL_YK_SERSEM, orta(e), 1.5, 10);
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 1.0F, 0.8F);
				}));
		// Öne atılma (köklüyse atılma başlamaz; sis topu yine gider)
		double atilma = durum.blok(AGIZ, "atilma"), hiz = durum.blok(AGIZ, "atilmaHiz") / 20;
		Hareket.atil(oyuncu, oyuncu.position().add(yon.scale(atilma)), hiz, (int) Math.ceil(atilma / hiz) + 3, null, null);
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_BIRAK, 0);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.6F, 1.4F);
	}

	// 3: Ecel Yolu

	private boolean yol(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		Vec3 bas = oyuncu.position();
		double menzil = durum.blok(YOL, "menzil"), yari = durum.blok(YOL, "genislik") / 2, hiz = durum.blok(YOL, "hiz") / 20;
		int sure = durum.tick(YOL, "sure");
		// Sis bir kez, burada hesaplanır: hayaletin yolu boyunca şerit; duvara çarptıysa çarpma noktasından iki yöne, o arazi
		// parçasının çevresini izleyen iki kol (LoL WallFollowMovement: duvar hızı, kol uzunlukları, yarı yolda buluşma)
		HucreAlani alan = new HucreAlani(level, durum.d(YOL, "mcBasamak"));
		HucreAlani.Yol hat = alan.yol(bas, yon, menzil);
		alan.koridor(hat, yari, simdi, hiz, sure);
		if (hat.carpti()) {
			alan.sar(hat, durum.blok(YOL, "duvarGenislik"), durum.blok(YOL, "duvarUzunluk"), durum.blok(YOL, "duvarUzunlukTers"),
					simdi + Math.round(hat.boy() / hiz), durum.blok(YOL, "duvarHiz") / 20, sure);
		}
		Sis sis = new Sis(alan, new ArrayDeque<>(alan.karolar((int) durum.d(YOL, "mcGorselKaro"))), new ArrayList<>(), durum.d(YOL, "mcDikeyPay"), bas);
		v.sisler.add(sis);
		sisGoster(level, sis, simdi);
		sonE = new double[] {hat.boy(), hat.carpti() ? 1 : 0, alan.boyut()};
		GorselEfekt.mermi(level, STIL_YK_HAYALET, bas.add(0, 1.0, 0), yon, hiz, Math.max(0.5, hat.boy()), 1.0, null);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1.0F, 0.6F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2F, 0.8F);
		return true;
	}

	/** Yayılma sırası gelen sis karolarını gösterir (görsel, "siste mi" sorusuyla aynı hücre kümesinden). */
	private static void sisGoster(ServerLevel level, Sis s, long simdi) {
		while (!s.bekleyen.isEmpty() && s.bekleyen.peek().bas() <= simdi) {
			HucreAlani.Karo k = s.bekleyen.poll();
			if (k.bitis() > simdi) s.gorseller.add(GorselEfekt.yer(level, STIL_YK_SIS, k.merkez(), k.yaricap(), (int) (k.bitis() - simdi)));
		}
	}

	/** Oyuncu süren sislerinden birinin içinde mi (testler de okur)? */
	public static boolean siste(ServerPlayer oyuncu, PlayerState durum) {
		return sisteNokta(oyuncu, durum, oyuncu.position());
	}

	/** Verilen nokta şu an bu oyuncunun sislerinden birinin içinde mi (testler de okur)? */
	public static boolean sisteNokta(ServerPlayer oyuncu, PlayerState durum, Vec3 nokta) {
		if (!(durum.veri instanceof Veri v)) return false;
		long simdi = oyuncu.level().getGameTime();
		for (Sis s : v.sisler) if (s.alan.icinde(nokta, simdi, s.dikey)) return true;
		return false;
	}

	/** Saldırı / yetenek: sisin hareket hızı ve kamuflajı bir süre kesilir (büyük canavara vurunca daha uzun). */
	private void sisBoz(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		if (v.sisler.isEmpty()) return;
		int sure = durum.tick(YOL, hedef != null && buyukCanavar(hedef) ? "yenidenCanavar" : "yeniden");
		v.eBozuk = Math.max(v.eBozuk, oyuncu.level().getGameTime() + sure);
		Kamuflaj.boz(oyuncu, sure);
		canliStat(oyuncu, durum).geciciKaldir("yk_e_hiz");
	}

	private void sisTick(ServerPlayer oyuncu, PlayerState durum, Veri v, long simdi) {
		ServerLevel level = oyuncu.level();
		for (Iterator<Sis> it = v.sisler.iterator(); it.hasNext();) {
			Sis s = it.next();
			if (simdi >= s.alan.sonBitis()) it.remove();
			else sisGoster(level, s, simdi);
		}
		boolean iceride = !v.sisler.isEmpty() && siste(oyuncu, durum);
		if (iceride) {
			Statlar st = canliStat(oyuncu, durum);
			st.geciciEkle("saldiriHizi", "yk_e_sh", durum.d(YOL, "saldiriHizi"), 4, simdi);
			if (simdi >= v.eBozuk) {
				st.geciciEkle("hareket", "yk_e_hiz", durum.d(YOL, "hareket") + st.ap() * durum.d(YOL, "hareketApOrani"), 4, simdi);
				Kamuflaj.ver(oyuncu, 4, durum.blok(YOL, "acigaMenzil"));
			}
		}
		if (iceride && v.sisteGorsel < 0) v.sisteGorsel = GorselEfekt.varlik(level, STIL_YK_SISTE, oyuncu, 1, 20 * 60);
		else if (!iceride && v.sisteGorsel >= 0) {
			GorselEfekt.bitir(level, v.sisteGorsel, oyuncu.position());
			v.sisteGorsel = -1;
		}
		v.siste = iceride;
	}

	private void sisleriKaldir(ServerPlayer oyuncu, Veri v) {
		ServerLevel level = oyuncu.level();
		for (Sis s : v.sisler) for (int id : s.gorseller) GorselEfekt.bitir(level, id, s.bas);
		v.sisler.clear();
		if (v.sisteGorsel >= 0) GorselEfekt.bitir(level, v.sisteGorsel, oyuncu.position());
		v.sisteGorsel = -1;
		v.siste = false;
	}

	// 4: Kederli Yürek

	private boolean yikim(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 nokta = Hedefleme.yereNisan(oyuncu, durum.blok(YIKIM, "menzil"));
		if (nokta == null) return false;
		// Bedeni bırakır: ele geçirme biter (önce bitir; ödünç bitişi bekleyen gecikmeli işleri siler)
		KitOdunc.bitir(oyuncu, KitOdunc.Neden.ISTEK);
		int gecikme = Math.max(1, durum.tick(YIKIM, "gecikme"));
		double yaricap = durum.blok(YIKIM, "yaricap");
		v.kilit = level.getGameTime() + gecikme;
		GorselEfekt.yer(level, STIL_YK_R_NISAN, nokta, yaricap, gecikme + 4);
		GorselEfekt.patlama(level, STIL_YK_DAGILMA, orta(oyuncu), 1.4, 10);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.8F, 0.6F);
		Zamanlayici.sonra(oyuncu, gecikme, () -> yikimInis(oyuncu, durum, nokta, yaricap));
		return true;
	}

	private void yikimInis(ServerPlayer oyuncu, PlayerState durum, Vec3 nokta, double yaricap) {
		if (!oyuncu.isAlive()) return;
		ServerLevel level = oyuncu.level();
		Hareket.isinlanNoktaya(oyuncu, nokta);
		Statlar st = durum.statlar;
		double alan = durum.ad() * durum.d(YIKIM, "adOrani") * kritikCarpani(st, durum.d(YIKIM, "kritikOrani"));
		List<LivingEntity> vurulan = new ArrayList<>();
		LivingEntity yarali = null;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, nokta, yaricap, 3)) {
			if (e instanceof Yapi) continue;
			vurulan.add(e);
			if (!Katilim.sampiyonMu(e)) continue;
			if (yarali == null || e.getHealth() / e.getMaxHealth() < yarali.getHealth() / yarali.getMaxHealth()) yarali = e;
		}
		// En yaralı rakip şampiyon: eksik canının yüzdesi (alan hasarından önceki eksik canla)
		double eksik = yarali == null ? 0 : Hasar.lolCan(yarali, yarali.getMaxHealth() - yarali.getHealth())
				* (durum.d(YIKIM, "eksikCan") + durum.bonusAd() * durum.d(YIKIM, "eksikCanBonusAd"));
		sonR = new double[] {alan, eksik, vurulan.size()};
		double itmeMenzil = durum.blok(YIKIM, "itmeMenzil"), itmeHiz = durum.blok(YIKIM, "itmeHiz") / 20;
		for (LivingEntity e : vurulan) {
			Hasar.yetenek(oyuncu, e, alan + (e == yarali ? eksik : 0), Hasar.Tur.FIZIKSEL);
			if (!e.isAlive()) continue;
			if (e == yarali) {
				KitleKontrol.yavaslat(e, Math.max(1, durum.tick(YIKIM, "yavasSure")), durum.d(YIKIM, "yavas"));
				EsyaPasifleri.isabetEtkileri(oyuncu, e, false);
				continue;
			}
			Vec3 f = e.position().subtract(nokta);
			double uzak = Math.sqrt(f.x * f.x + f.z * f.z);
			double mesafe = itmeMenzil - uzak;
			if (mesafe > 0.2) Itme.it(oyuncu, e, uzak < 0.05 ? Hedefleme.duzBakis(oyuncu) : f, mesafe, itmeHiz, 0, null, null);
		}
		GorselEfekt.patlama(level, STIL_YK_R, nokta.add(0, 0.2, 0), yaricap, 14);
		level.playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.7F, 0.7F);
		level.playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.5F, 1.4F);
	}

	// --- Tick / temizlik / HUD ------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		if (v.wSarj) KitleKontrol.kendiYavaslat(oyuncu, 3, durum.d(AGIZ, "kendiYavas"));
		if (!v.sisler.isEmpty() || v.sisteGorsel >= 0) sisTick(oyuncu, durum, v, simdi);
		if (simdi % 20 == 0) v.isaret.values().removeIf(i -> i[0] < simdi);
		if (oduncViego(oyuncu, durum)) return; // aşağısı yalnız asıl Viego
		if (KitOdunc.aktif(oyuncu)) eleHizi(oyuncu, durum, simdi);
		// Bot: yakınındaki hortlağını kendiliğinden sarar (botlar hortlağı hedef seçmez)
		if (simdi % 10 == 0 && v.sarilan == null && !KitOdunc.aktif(oyuncu) && Botlar.botMu(oyuncu)) {
			double menzil = LolVeri.blok(pasifVeri().d("mcBotMenzil"));
			for (Kalinti k : Kalinti.sahibinkiler(oyuncu.getUUID())) {
				if (k.distanceToSqr(oyuncu) > menzil * menzil) continue;
				hortlagaSaldir(k, oyuncu);
				break;
			}
		}
	}

	private void sifirla(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.wSarj) {
			v.wBirak = true;
			Kanal.kes(oyuncu);
		}
		sarjBitir(oyuncu, v);
		if (v.sarilan != null) {
			Kalinti k = v.sarilan;
			sarmaBitir(oyuncu, v);
			k.omruDurdur(false);
		}
		sisleriKaldir(oyuncu, v);
		Kamuflaj.kaldir(oyuncu);
		for (long[] i : v.isaret.values()) GorselEfekt.bitir(level, (int) i[1], oyuncu.position());
		v.isaret.clear();
		if (v.eleGorsel >= 0) GorselEfekt.bitir(level, v.eleGorsel, oyuncu.position());
		v.eleGorsel = -1;
		v.kilit = 0;
		// Hortlaklar Viego ölünce / şampiyonu bırakınca kaybolur (ödünç Viego'nun temizliği sahibin hortlaklarına dokunmaz)
		if (!KitOdunc.misafirMi(durum)) Kalinti.sahibininkileriKaldir(oyuncu.getUUID());
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.veri instanceof Veri v) sifirla(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum != null && durum.sampiyon == this && durum.veri instanceof Veri v) sifirla(oyuncu, durum, v);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, v.wSarj ? 1 : 0, v.siste ? 1 : 0, 0};
	}

	// --- Testler için ------------------------------------------------------------------------------------------------------------

	/** Son Q hasarı, son isabet (% can) hasarı, son ikinci vuruş hasarı ve iyileşmesi, son ele geçirme iyileşmesi (LoL). */
	public static double sonQ, sonIsabet, sonIkinci, sonIkinciIyilesme, sonIyilesme;
	/** Son Q'nun sarma süresi (tick); son ikinci vuruş gerçekten ikinci kez mi vurdu (isabet etkileriyle; ele geçirmede hayır). */
	public static int sonQSarma;
	public static boolean sonIkinciEtkili;
	/** Son E: {hayaletin gittiği yol (blok), duvara çarptı mı (1/0), sis hücresi sayısı}. */
	public static double[] sonE;
	/** Son W: {şarj sn, menzil (blok), sersem (tick), hasar}; son R: {alan hasarı, eksik can hasarı, vurulan sayısı}. */
	public static double[] sonW, sonR;

	/** Hedef şu an Q işaretli mi? */
	public static boolean isaretli(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		long[] i = v.isaret.get(hedef.getId());
		return i != null && i[0] >= oyuncu.level().getGameTime();
	}

	/** Hortlağı sarıyor mu? */
	public static boolean sariyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.sarilan != null;
	}
}
