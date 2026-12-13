package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.IkiAsamali;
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
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Sylas (Parti 25): zincirlerini silaha çeviren isyancı büyücü; rakibin ultisini çalıp onu kendi gücüyle kullanır.
 * <ul>
 *   <li>Pasif – Petrisit Patlaması: her yetenek 4 sn'lik bir yük verir (en çok 3); yük varken saldırı hızı artar, yüklü
 *       vuruş zincirleri savurur: ana hedefe ve çevresine büyü hasarı.</li>
 *   <li>1 – Kırbaç Zincir (Q): iki zincir hedef noktada kesişir; değdiği düşmanlara hasar ve yavaşlatma, kısa süre sonra
 *       kesişme noktası patlar.</li>
 *   <li>2 – Kral Katili (W): hedef düşmana atılıp vurur; şampiyona değerse eksik canına göre artan iyileşme.</li>
 *   <li>3 – Firar / Kaçır (E): kısa atılma; tekrar basınca zincir fırlatır, değdiği ilk düşmana atılıp havaya kaldırır.</li>
 *   <li>4 – Gasp (R): rakip şampiyonun ultisini çalar (ortak {@link KitOdunc}, tek yuva kipi): ulti yuvası 90 sn o ultidir,
 *       bir kez bedelsiz atılır, Gasp'ın derecesiyle ve Sylas'ın istatistikleriyle (YG'siz ultide SG oranları YG'ye döner).</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → kirik_zincir}). Bu sınıfın {@code tick}, {@code saldiriIsabet}
 * kancaları ödünç sürerken de asıl durumla çağrılır (tek yuva kipinde {@code AbilityManager.durum} Sylas'ın kendisidir).
 */
@KayitSirasi(75)
@StilAraligi(25100)
public class KirikZincir extends Champion implements KitOdunc.Oduncu {
	// Görsel stiller (25100-25199; çizimleri istemcide client/efekt/stil/KirikZincirEfektleri)
	public static final int STIL_KZ_ZINCIR = 25101;   // Q zinciri: yandan hedef noktaya savrulan petrisit zincir (ışın)
	public static final int STIL_KZ_Q_NISAN = 25102;  // Q kesişme noktası: patlamadan önce dolan halka (yer)
	public static final int STIL_KZ_Q_PATLAMA = 25103; // Q patlaması: mavi-beyaz büyü patlaması (patlama)
	public static final int STIL_KZ_PASIF = 25104;    // pasif vuruşu: çevreye savrulan zincir halkası (patlama, boyut = yarıçap)
	public static final int STIL_KZ_YUK = 25105;      // yük: bileklerde dönen mavi kıvılcımlar (varlık, boyut = yük)
	public static final int STIL_KZ_W = 25106;        // Kral Katili darbesi: çapraz zincir izi (patlama)
	public static final int STIL_KZ_IZ = 25107;       // atılma izi (ışın)
	public static final int STIL_KZ_KACIR = 25108;    // Kaçır zinciri (mermi)
	public static final int STIL_KZ_HAVA = 25109;     // Kaçır varışı: yere vuran zincir halkası (patlama)
	public static final int STIL_KZ_GASP = 25110;     // Gasp zinciri: Sylas'tan hedefe gerilen zincir (bağ)
	public static final int STIL_KZ_CALINTI = 25111;  // çalınan ulti: Sylas'ın çevresinde dönen kırık zincir halkaları (varlık)

	private static final int ZINCIR = 0, KRAL = 1, FIRAR = 2, GASP = 3;
	/** 3B model özel klibi ({@code ModelAnimasyon.OZEL + n}; istemcide KirikZincirModeli): Kaçır'ın zincir fırlatışı. */
	public static final int ANIM_KACIR = 0;
	/** Pasif saldırı hızı bonusunun anahtarı. */
	private static final String YUK_ANAHTARI = "kz_pasif";

	// Testler için son ölçümler (LoL değeri)
	public static double sonQIlk = -1, sonQPatlama = -1, sonW = -1, sonWIyilesme = -1, sonE = -1, sonPasif = -1, sonPasifIkincil = -1;
	public static String sonGasp;

	public KirikZincir() {
		super("kirik_zincir", "Sylas");
	}

	static final class Veri {
		int yuk;
		long yukBitis;
		boolean guclu;
		int yukGorsel = -1, calintiGorsel = -1;
		long eHazir;
		/** Kaçır penceresinin kalan süresi (tick; HUD ve gösterge için her tick güncellenir). */
		int eKalan;
		/** Gasp: hedef varlık → yeniden seçilebileceği oyun tick'i. */
		final Map<UUID, Long> kilit = new HashMap<>();
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Kırbaç Zincir", "Kral Katili", "Firar / Kaçır", "Gasp"};
	}

	@Override
	public String rol() {
		return "Büyücü · Suikastçı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Petrisit Patlaması",
				"Her yetenek kullanımın 4 sn'lik bir yük verir (en çok 3). Yük varken %125 saldırı hızı kazanırsın; yüklü vuruşun "
						+ "zincirlerini savurur: ana hedefe %130 SG (+%30 YG), 5 blok çevresindeki diğer düşmanlara %40 SG (+%20 YG) büyü "
						+ "hasarı. 25 canın altına düşen minyonlar ölür."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"İki zincirini hedef noktada kesiştirirsin (14 blok): değdiği düşmanlara 40-120 (+%40 YG) büyü ve 1,5 sn %15-35 "
						+ "yavaşlatma. 0,6 sn sonra kesişme noktası patlar: 60-280 (+%80 YG) büyü. (10-6 sn)",
				"Hedef düşmana atılıp vurursun (7 blok): 75-215 (+%60 YG) büyü. Bir şampiyona değerse 20-100 (+%30 YG) (+%5 bonus can) "
						+ "iyileşirsin; canın azaldıkça iki katına kadar artar (canın %40'ın altındayken en çok). (12-6 sn)",
				"Baktığın yöne atılırsın (7 blok). 3,5 sn içinde tekrar bas: Kaçır — zincirini fırlatırsın (15 blok), değdiği ilk "
						+ "düşmana atılırsın: 80-280 (+%80 YG) büyü ve 0,5 sn havaya kaldırma. (13-9 sn)",
				"Rakip bir şampiyonun ultisini çalarsın (17 blok): ulti yuvan 90 sn o ultidir, bir kez bedelsiz atarsın; Gasp'ın "
						+ "derecesiyle ve senin istatistiklerinle çalışır (YG'siz ultide SG oranları YG'ye döner: toplam SG ×0,6, bonus "
						+ "SG ×0,4). Aynı şampiyonu yeniden seçmek için onun ulti beklemesinin iki katı (en az 40 sn) beklemelisin. (80-30 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		boolean tekrar = aktifSureler != null && aktifSureler.length > slot && aktifSureler[slot] > 0;
		return switch (slot) {
			case ZINCIR -> Nisan.alan(lolBlok(ZINCIR, "menzil"), lolBlok(ZINCIR, "patlamaYaricap"));
			case KRAL -> Nisan.hedef(lolBlok(KRAL, "menzil"));
			case FIRAR -> tekrar ? Nisan.cizgi(lolBlok(FIRAR, "kacirMenzil"), lolBlok(FIRAR, "kacirGenislik")) : Nisan.yon(lolBlok(FIRAR, "menzil"));
			case GASP -> Nisan.hedef(lolBlok(GASP, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case ZINCIR -> 10 * 20;
			case KRAL -> 12 * 20;
			case FIRAR -> 13 * 20;
			case GASP -> 80 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == FIRAR && IkiAsamali.acik(oyuncu, FIRAR);
	}

	/** Kral Katili ve Firar / Kaçır atılmadır: köklü / yere bağlıyken kullanılmaz. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == KRAL || slot == FIRAR;
	}

	private LolVeri.Yetenek pasifVeri() {
		return LolVeri.get(id()).pasif;
	}

	private static Vec3 orta(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	private static boolean canavar(LivingEntity e) {
		return e instanceof OrmanCanavari || e instanceof EpikCanavar;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (slot == FIRAR && IkiAsamali.acik(oyuncu, FIRAR)) {
			if (oyuncu.level().getGameTime() < v.eHazir) return false; // Firar'dan 0,2 sn sonra açılır
			if (kacir(oyuncu, durum)) yukEkle(oyuncu, durum, v);
			return false; // ikinci aşama yeni bekleme başlatmaz
		}
		boolean oldu = switch (slot) {
			case ZINCIR -> kirbacZincir(oyuncu, durum);
			case KRAL -> kralKatili(oyuncu, durum);
			case FIRAR -> firar(oyuncu, durum, v);
			case GASP -> gasp(oyuncu, durum, v, gaspHedefi(oyuncu, durum));
			default -> false;
		};
		if (oldu) yukEkle(oyuncu, durum, v);
		return oldu;
	}

	// --- Pasif: Petrisit Patlaması ------------------------------------------------------------------------------------------

	private void yukEkle(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return;
		var p = pasifVeri();
		int sure = (int) Math.round(p.d("sure") * 20);
		long simdi = oyuncu.level().getGameTime();
		v.yuk = Math.min((int) p.d("yukSayisi"), v.yuk + 1);
		v.yukBitis = simdi + sure;
		durum.statlar.geciciEkle("saldiriHizi", YUK_ANAHTARI, p.d("saldiriHizi"), sure, simdi);
		yukGorseli(oyuncu, v, sure);
	}

	private static void yukGorseli(ServerPlayer oyuncu, Veri v, int sure) {
		ServerLevel level = oyuncu.level();
		if (v.yukGorsel >= 0) GorselEfekt.bitir(level, v.yukGorsel, oyuncu.position());
		v.yukGorsel = v.yuk > 0 ? GorselEfekt.varlik(level, STIL_KZ_YUK, oyuncu, v.yuk, sure) : -1;
	}

	private static void yukBitir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.yuk = 0;
		v.guclu = false;
		if (durum.statlar != null) durum.statlar.geciciKaldir(YUK_ANAHTARI);
		if (v.yukGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.yukGorsel, oyuncu.position());
		v.yukGorsel = -1;
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		v.guclu = v.yuk > 0 && oyuncu.level().getGameTime() <= v.yukBitis && !(hedef instanceof Yapi);
		return true;
	}

	/** Yüklü vuruş: vuruşun fiziksel hasarı yerine pasifin büyü hasarı (isabette). */
	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return v.guclu ? 0 : 1;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (!v.guclu || durum.statlar == null) return;
		v.guclu = false;
		Statlar st = durum.statlar;
		var p = pasifVeri();
		double carpan = kritik ? p.d("kritikCarpani") + st.bonus("kritikHasari") : 1;
		double ana = (st.ad() * p.d("adOrani") + st.ap() * p.d("apOrani")) * carpan * (canavar(hedef) ? p.d("canavarCarpani") : 1);
		sonPasif = ana;
		Hasar.ver(oyuncu, hedef, ana, Hasar.Tur.BUYU, true);
		double r = LolVeri.blok(p.d("yaricap"));
		double ikincil = st.ad() * p.d("ikincilAdOrani") + st.ap() * p.d("ikincilApOrani");
		sonPasifIkincil = ikincil;
		ServerLevel level = oyuncu.level();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, hedef.position(), r, 2.5)) {
			if (e == hedef || e instanceof Yapi) continue;
			Hasar.yetenek(oyuncu, e, ikincil * (canavar(e) ? p.d("canavarCarpani") : 1), Hasar.Tur.BUYU);
			// İkincil hedef minyon 25 canın altına inerse ölür
			if (e instanceof Minyon && e.isAlive() && Hasar.lolCan(e, e.getHealth()) < p.d("minyonInfaz")) {
				Hasar.yetenek(oyuncu, e, Hasar.lolCan(e, e.getHealth()) + 1, Hasar.Tur.GERCEK);
			}
		}
		if (--v.yuk <= 0) {
			yukBitir(oyuncu, durum, v);
		} else {
			yukGorseli(oyuncu, v, (int) Math.max(1, v.yukBitis - level.getGameTime()));
		}
		GorselEfekt.patlama(level, STIL_KZ_PASIF, hedef.position().add(0, 0.9, 0), r, 9);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 1.3F);
	}

	// --- 1: Kırbaç Zincir -----------------------------------------------------------------------------------------------------

	private boolean kirbacZincir(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		Vec3 nokta = Hedefleme.yereNisan(oyuncu, durum.blok(ZINCIR, "menzil"));
		if (nokta == null) return false;
		int gecikme = durum.tick(ZINCIR, "gecikme"), patlama = durum.tick(ZINCIR, "patlamaGecikme");
		double r = durum.blok(ZINCIR, "patlamaYaricap");
		GorselEfekt.yer(level, STIL_KZ_Q_NISAN, nokta.add(0, 0.05, 0), r, gecikme + patlama);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.0F, 0.8F);
		Zamanlayici.sonra(oyuncu, gecikme, () -> zincirSavur(oyuncu, durum, nokta));
		Zamanlayici.sonra(oyuncu, gecikme + patlama, () -> zincirPatlat(oyuncu, durum, nokta));
		return true;
	}

	/** İki zincir Sylas'ın iki yanından kesişme noktasına; değdikleri düşmanlar ilk hasarı ve yavaşlatmayı alır (bir kez). */
	private void zincirSavur(ServerPlayer oyuncu, PlayerState durum, Vec3 nokta) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = Hedefleme.duzBakis(oyuncu);
		Vec3 yan = new Vec3(-bakis.z, 0, bakis.x).scale(durum.d(ZINCIR, "mcZincirAraligi"));
		double genislik = durum.blok(ZINCIR, "genislik") / 2; // yarı genişlik (çizginin iki yanı)
		double hasar = durum.d(ZINCIR, "hasar") + durum.ap() * durum.d(ZINCIR, "apOrani");
		Set<LivingEntity> vurulan = new LinkedHashSet<>();
		Vec3 hedef = nokta.add(0, 1.0, 0);
		for (int i = -1; i <= 1; i += 2) {
			Vec3 bas = oyuncu.position().add(0, 1.2, 0).add(yan.scale(i));
			Vec3 fark = hedef.subtract(bas);
			double uzunluk = fark.length();
			if (uzunluk < 0.1) continue;
			// Zincirin ucu kesişme noktasını biraz geçer: noktadaki (nişan alınan) birim de zincirin içinde kalır
			vurulan.addAll(Hedefleme.cizgidekiDusmanlar(oyuncu, bas, fark.normalize(), uzunluk + genislik + 0.5, genislik));
			GorselEfekt.isin(level, STIL_KZ_ZINCIR, bas, hedef, 0.35, 8);
		}
		sonQIlk = hasar;
		for (LivingEntity e : vurulan) {
			if (e instanceof Yapi) continue;
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			KitleKontrol.yavaslat(e, durum.tick(ZINCIR, "yavasSure"), durum.d(ZINCIR, "yavas"));
		}
		level.playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.2F, 0.7F);
	}

	private void zincirPatlat(ServerPlayer oyuncu, PlayerState durum, Vec3 nokta) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(ZINCIR, "patlamaYaricap");
		double hasar = durum.d(ZINCIR, "patlamaHasar") + durum.ap() * durum.d(ZINCIR, "patlamaApOrani");
		sonQPatlama = hasar;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, nokta, r, 2.5)) {
			if (e instanceof Yapi) continue;
			Hasar.yetenek(oyuncu, e, e instanceof Minyon ? hasar * durum.d(ZINCIR, "minyonOrani") : hasar, Hasar.Tur.BUYU);
		}
		GorselEfekt.patlama(level, STIL_KZ_Q_PATLAMA, nokta.add(0, 0.6, 0), r, 12);
		level.playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7F, 1.5F);
	}

	// --- 2: Kral Katili ------------------------------------------------------------------------------------------------------

	private boolean kralKatili(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(KRAL, "menzil");
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, menzil + 1, e -> KitleKontrol.dusmanMi(oyuncu, e) && !(e instanceof Yapi));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_yakin_dusman_yok"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.position();
		double hiz = LolVeri.blok(durum.d(KRAL, "mcAtilmaHizi")) / 20;
		Hareket.atil(oyuncu, hedef, hiz, 30, kim -> {
			if (!hedef.isAlive()) return;
			double hasar = durum.d(KRAL, "hasar") + durum.ap() * durum.d(KRAL, "apOrani");
			sonW = hasar;
			Hasar.yetenek(oyuncu, hedef, hasar, Hasar.Tur.BUYU);
			if (Katilim.sampiyonMu(hedef)) {
				sonWIyilesme = kralIyilesmesi(oyuncu, durum);
				Destek.iyilestir(oyuncu, (float) sonWIyilesme);
			}
			GorselEfekt.patlama(level, STIL_KZ_W, orta(hedef), 1.6, 9);
			GorselEfekt.isin(level, STIL_KZ_IZ, bas.add(0, 1, 0), oyuncu.position().add(0, 1, 0), 0.7, 8);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 1.6F);
		}, null);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.9F, 0.9F);
		return true;
	}

	/**
	 * Kral Katili iyileşmesi (LoL değeri): en az 20-100 (+%30 YG) (+%5 bonus can); eksik cana göre %0-100 artar, canın
	 * {@code iyilesmeEsik} (%40) ve altındayken en çok (×{@code iyilesmeEnCokCarpan}). Ara değerler doğrusal varsayıldı.
	 */
	public static double kralIyilesmesi(ServerPlayer oyuncu, PlayerState durum) {
		double enAz = durum.d(KRAL, "iyilesme") + durum.ap() * durum.d(KRAL, "iyilesmeApOrani")
				+ (durum.statlar == null ? 0 : durum.statlar.bonusCan()) * durum.d(KRAL, "iyilesmeBonusCan");
		double eksik = 1 - oyuncu.getHealth() / Math.max(1, oyuncu.getMaxHealth());
		double esik = durum.d(KRAL, "iyilesmeEsik");
		double artis = Math.max(0, Math.min(1, eksik / Math.max(0.01, 1 - esik)));
		return enAz * (1 + artis * (durum.d(KRAL, "iyilesmeEnCokCarpan") - 1));
	}

	// --- 3: Firar / Kaçır -----------------------------------------------------------------------------------------------------

	private boolean firar(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = Hedefleme.duzBakis(oyuncu);
		Vec3 bas = oyuncu.position();
		Vec3 nokta = bas.add(bakis.scale(durum.blok(FIRAR, "menzil")));
		double hiz = durum.blok(FIRAR, "hiz") / 20;
		Hareket.atil(oyuncu, nokta, hiz, 20, null,
				iz -> GorselEfekt.isin(level, STIL_KZ_IZ, bas.add(0, 1, 0), oyuncu.position().add(0, 1, 0), 0.5, 6));
		IkiAsamali.ac(oyuncu, FIRAR, durum.tick(FIRAR, "tekrarSure"), null);
		v.eHazir = level.getGameTime() + durum.tick(FIRAR, "tekrarGecikme");
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CHAIN_FALL, SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	private boolean kacir(ServerPlayer oyuncu, PlayerState durum) {
		IkiAsamali.kapat(oyuncu, FIRAR);
		ServerLevel level = oyuncu.level();
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_KACIR, 0);
		Zamanlayici.sonra(oyuncu, durum.tick(FIRAR, "kacirGecikme"), () -> {
			Vec3 bakis = oyuncu.getLookAngle();
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.6);
			Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(FIRAR, "kacirHiz") / 20, durum.blok(FIRAR, "kacirMenzil"))
					.genislik(durum.blok(FIRAR, "kacirGenislik"))
					.filtre(e -> !(e instanceof Yapi))
					.gorsel(STIL_KZ_KACIR, 0.6F)
					.isabet((e, m) -> kacirIsabet(oyuncu, durum, e)));
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.2F, 0.6F);
		});
		return true;
	}

	/** Zincir değdi: Sylas hedefe atılır; varışta hasar ve havaya kaldırma. */
	private void kacirIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		ServerLevel level = oyuncu.level();
		int bag = GorselEfekt.bag(level, STIL_KZ_GASP, oyuncu, hedef, 0.25, 20);
		Vec3 bas = oyuncu.position();
		Hareket.atil(oyuncu, hedef, durum.blok(FIRAR, "cekilmeHiz") / 20, 30, kim -> {
			GorselEfekt.bitir(level, bag, hedef.position());
			if (!hedef.isAlive()) return;
			double hasar = durum.d(FIRAR, "hasar") + durum.ap() * durum.d(FIRAR, "apOrani");
			sonE = hasar;
			Hasar.yetenek(oyuncu, hedef, hasar, Hasar.Tur.BUYU);
			if (hedef.isAlive()) KitleKontrol.havayaKaldir(hedef, durum.tick(FIRAR, "havaSure"), 0.8);
			GorselEfekt.patlama(level, STIL_KZ_HAVA, hedef.position().add(0, 0.2, 0), 1.8, 10);
			GorselEfekt.isin(level, STIL_KZ_IZ, bas.add(0, 1, 0), oyuncu.position().add(0, 1, 0), 0.6, 8);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.2F, 0.6F);
		}, null);
	}

	// --- 4: Gasp ------------------------------------------------------------------------------------------------------------

	/** Gasp edilebilecek şampiyon mu (dönüşümlü ve başka bir Sylas değil)? */
	public static boolean calinabilir(Champion c) {
		return c != null && !(c instanceof KirikZincir) && c.lol() != null && c.lol().yetenekSayisi() <= 4;
	}

	/** Nişangâhtaki hedefin kiti (rakip şampiyon; kum havuzunda ayarla kukla): yoksa null. */
	private KitOdunc.Kaynak hedefKaynagi(ServerPlayer oyuncu, LivingEntity e) {
		if (e == null || !KitleKontrol.dusmanMi(oyuncu, e)) return null;
		if (e instanceof ServerPlayer o) return KitOdunc.Kaynak.of(o);
		if (e instanceof Kukla && Ayarlar.get().kuklaOlumPasifleri && !Mac.mactaMi(oyuncu)) {
			// Kum havuzu kolaylığı (config ayarı, varsayılan kapalı; LoL'de yok): kuklanın rastgele bir şampiyonun ultisi
			List<Champion> hepsi = new ArrayList<>();
			for (Champion c : ChampionRegistry.all()) if (calinabilir(c)) hepsi.add(c);
			if (!hepsi.isEmpty()) return KitOdunc.Kaynak.tam(hepsi.get(Math.floorMod(e.getUUID().hashCode(), hepsi.size())));
		}
		return null;
	}

	private LivingEntity gaspHedefi(ServerPlayer oyuncu, PlayerState durum) {
		return Hedefleme.nisangahtaki(oyuncu, durum.blok(GASP, "menzil") + 1, e -> hedefKaynagi(oyuncu, e) != null);
	}

	/** Testler: Gasp'ı nişansız, bu hedefe kullanır (bekleme ve mana dahil değil). @return ulti çalındıysa true */
	public static boolean gaspDene(ServerPlayer oyuncu, LivingEntity hedef) {
		PlayerState s = AbilityManager.asilDurum(oyuncu);
		if (s == null || !(s.sampiyon instanceof KirikZincir kz)) return false;
		Veri v = s.veri();
		boolean oldu = kz.gasp(oyuncu, s, v, hedef);
		if (oldu) kz.yukEkle(oyuncu, s, v);
		return oldu;
	}

	private boolean gasp(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		KitOdunc.Kaynak k = hedefKaynagi(oyuncu, hedef);
		if (hedef == null || k == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.kirik_zincir.hedef_yok"));
			return false;
		}
		if (!calinabilir(k.sampiyon())) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.kirik_zincir.calinamaz",
					com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(k.sampiyon())));
			return false;
		}
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		Long serbest = v.kilit.get(hedef.getUUID());
		if (serbest != null && simdi < serbest) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.kirik_zincir.kilitli",
					com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(k.sampiyon()), String.format("%.0f", (serbest - simdi) / 20.0)));
			return false;
		}
		// Aynı hedef: taban ulti beklemesinin %200'ü (hedefin derecesinde), en az 40 sn
		int hedefDerece = Math.max(1, k.derece() == null || k.derece().length < 4 ? 1 : k.derece()[3]);
		double hedefBekleme = k.sampiyon().lol().yetenek(3).bekleme(hedefDerece);
		double kilitSn = Math.max(durum.d(GASP, "hedefBeklemeEnAz"), hedefBekleme * durum.d(GASP, "hedefBeklemeCarpani"));
		v.kilit.put(hedef.getUUID(), simdi + Math.round(kilitSn * 20));
		// Çalınan ulti Gasp'ın derecesiyle
		int derece = Math.max(1, durum.derece(GASP));
		KitOdunc.Kaynak kaynak = new KitOdunc.Kaynak(k.sampiyon(), new int[] {1, 1, 1, derece}, 0, 0, null, null);
		int tutma = durum.tick(GASP, "tutmaSure");
		KitOdunc.Kayit kayit = KitOdunc.baslat(oyuncu, kaynak, KitOdunc.Ayar.tekYuva(GASP, tutma, durum.d(GASP, "toplamAdYg"),
				durum.d(GASP, "bonusAdYg"), durum.tick(GASP, "mcKullanimSonrasi"), durum.tick(GASP, "mcKullanimEnAz")));
		if (kayit == null) return false;
		sonGasp = k.sampiyon().id();
		GorselEfekt.bag(level, STIL_KZ_GASP, oyuncu, hedef, 0.35, 10);
		GorselEfekt.patlama(level, STIL_KZ_HAVA, orta(hedef), 1.2, 8);
		if (v.calintiGorsel >= 0) GorselEfekt.bitir(level, v.calintiGorsel, oyuncu.position());
		v.calintiGorsel = GorselEfekt.varlik(level, STIL_KZ_CALINTI, oyuncu, 1, tutma);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.4F, 0.5F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 0.8F);
		return true;
	}

	/** {@link KitOdunc.Oduncu}: çalınan ulti atıldı: yük verir, Gasp'ın beklemesi şimdi baştan başlar. */
	@Override
	public void oduncYuvasiKullanildi(ServerPlayer oyuncu, PlayerState asil, int slot) {
		if (!(asil.veri instanceof Veri v)) return;
		// Gasp'ın beklemesi baştan (AbilityManager'daki hesabın aynısı: yetenek hızı + config çarpanı)
		Statlar st = asil.statlar;
		double hiz = st == null ? 0 : st.bonus("yetenekHizi") + st.bonus("ultiYetenekHizi");
		int b = (int) Math.round(bekleme(GASP, asil) * Ayarlar.get().bekleme(id()) * 100 / (100 + hiz));
		asil.sayaclar[GASP] = b;
		asil.maksSayaclar[GASP] = b;
		yukEkle(oyuncu, asil, v);
	}

	/** {@link KitOdunc.Oduncu}: çalınan ulti bitti (atıldıktan sonraki pencere, 90 sn, ölüm, şampiyon değişimi). */
	@Override
	public void oduncBitti(ServerPlayer oyuncu, PlayerState asil, KitOdunc.Neden neden) {
		if (!(asil.veri instanceof Veri v)) return;
		if (v.calintiGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.calintiGorsel, oyuncu.position());
		v.calintiGorsel = -1;
	}

	// --- Tick / HUD -------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.yuk > 0 && oyuncu.level().getGameTime() > v.yukBitis) yukBitir(oyuncu, durum, v);
		v.eKalan = IkiAsamali.kalan(oyuncu, FIRAR);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		IkiAsamali.kapat(oyuncu, FIRAR);
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk > 0 ? com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.kirik_zincir", yuk) : null;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, v.eKalan, 0};
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static int yuk(PlayerState durum) {
		return durum.veri() instanceof Veri v ? v.yuk : -1;
	}

	/** Gasp'ın bu hedef için kilidi kalan süresi (tick; yoksa 0). */
	public static long kilit(ServerPlayer oyuncu, LivingEntity hedef) {
		PlayerState s = AbilityManager.asilDurum(oyuncu);
		if (s == null || !(s.veri instanceof Veri v)) return 0;
		Long t = v.kilit.get(hedef.getUUID());
		return t == null ? 0 : Math.max(0, t - oyuncu.level().getGameTime());
	}

	public static void kilitleriSil(ServerPlayer oyuncu) {
		PlayerState s = AbilityManager.asilDurum(oyuncu);
		if (s != null && s.veri instanceof Veri v) v.kilit.clear();
	}

	static {
		com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("KirikZincir.sonOlcumler", () -> {
			sonQIlk = sonQPatlama = sonW = sonWIyilesme = sonE = sonPasif = sonPasifIkincil = -1;
			sonGasp = null;
		});
	}
}
