package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.GuclenmeYuku;
import com.kuzencraft.sampiyonlar.champion.HaritaHedefi;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.YonluKalkan;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Eğilmez Mızrak (Pantheon, Parti 22): tunç miğferli, kızıl sorguçlu, yuvarlak kalkanlı ve mızraklı ölümlü savaşçı.
 * <ul>
 *   <li>Pasif – Fani Dirayeti: her normal vuruş ve her yetenek 1 yük; 5 yükte sonraki Q / W / E yükleri harcayıp güçlenir.
 *       Maç başında, dirilince, geri çağırma bitince ve R inişinde 5 yük (ortak {@link GuclenmeYuku}).</li>
 *   <li>1 – Meteor Mızrağı (Q, tutulabilir): 0,35 sn'den önce bırakılırsa önde kısa saplama (beklemenin %60'ı iade), sonra
 *       bırakılırsa uzağa fırlatılan delen mızrak (ilk hedef tam, sonrakiler %50). Canı %20 altındakine infaz hasarı.
 *       Güçlü: ek fiziksel hasar.</li>
 *   <li>2 – Kalkan Hücumu (W): nişandaki düşmana atılır, varınca azami can yüzdesi hasar + 1 sn sersemletme. Güçlü: 4 sn
 *       içindeki sonraki normal vuruş 3 kez vurur.</li>
 *   <li>3 – Siperli Saldırı (E): 1,5 sn bakılan yöne kalkan tutar (o yönden gelen kule dışı hasara dokunulmaz), önündeki
 *       koniye art arda mızrak saplar, sonunda kalkan darbesi. Güçlü: darbede zırh + büyü direnci ve hareket hızı.</li>
 *   <li>4 – Gökkubbenin Çöküşü (R): pasif zırh delme. Etkin: haritadan seçilen noktaya ({@link HaritaHedefi}) 2 sn hazırlanıp
 *       havalanır (hedef alınamaz), önce mızrağını düşürür (yavaşlatma), sonra meteor gibi iner (merkezde tam, kenarda yarı).</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → egilmez_mizrak}); Minecraft uyarlamaları json'da {@code mc*}.
 */
@KayitSirasi(70)
@StilAraligi(22400)
public class EgilmezMizrak extends Champion {
	// Görsel stiller (22400-22499; çizimleri istemcide client/efekt/stil/EgilmezMizrakEfektleri)
	public static final int STIL_EM_MIZRAK = 22401;     // fırlatılan mızrak (mermi): tunç uç, kızıl iz
	public static final int STIL_EM_SAPLAMA = 22402;    // kısa saplama ve E'nin koni saplamaları (ışın)
	public static final int STIL_EM_DARBE = 22403;      // mızrak / kalkan isabeti: altın kıvılcım (patlama)
	public static final int STIL_EM_KALKAN = 22404;     // W varışı: kalkan darbesi şok halkası (patlama)
	public static final int STIL_EM_SIPER = 22405;      // E: önde tutulan altın kalkan ışığı (varlık)
	public static final int STIL_EM_GUCLU = 22406;      // Fani Dirayeti dolu: ayakta kızıl-altın halka (varlık)
	public static final int STIL_EM_W_GUCLU = 22407;    // güçlü W: sonraki vuruş hazır, mızrak ucunda parıltı (varlık)
	public static final int STIL_EM_R_HEDEF = 22408;    // R iniş alanı uyarısı (yer)
	public static final int STIL_EM_R_KALKIS = 22409;   // R havalanma: göğe yükselen ateş sütunu (sütun)
	public static final int STIL_EM_R_DUSEN = 22410;    // R: gökten düşen meteor / mızrak (düşen; boyut büyük = meteor)
	public static final int STIL_EM_R_INIS = 22411;     // R inişi: yerde çatlak + şok dalgası (patlama)

	private static final int MIZRAK = 0, HUCUM = 1, SIPER = 2, COKUS = 3;
	/** 3B model özel klipleri ({@code ModelAnimasyon.OZEL + n}; istemcide EgilmezMizrakModeli). */
	public static final int ANIM_FIRLATMA = 0, ANIM_INIS = 1;

	public EgilmezMizrak() {
		super("egilmez_mizrak", "Pantheon");
	}

	static final class Veri {
		final GuclenmeYuku yuk = new GuclenmeYuku(5, 5);
		int yukGorsel = -1;
		// Meteor Mızrağı (tutma)
		boolean qTut, qBirak;
		long qBas;
		// Kalkan Hücumu: güçlü sonraki vuruş
		boolean wGuclu;
		long wBitis;
		int wGorsel = -1;
		// Siperli Saldırı
		boolean eAktif, eGuclu;
		long eBas;
		int eSonVurus;
		Vec3 eYon = new Vec3(0, 0, 1);
		int eGorsel = -1;
		// Gökkubbenin Çöküşü
		boolean rHazirlik, rHavada;
		Vec3 rHedef;
		int rUyari = -1;
		final int[] hud = new int[4];
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Meteor Mızrağı", "Kalkan Hücumu", "Siperli Saldırı", "Gökkubbenin Çöküşü"};
	}

	@Override
	public String rol() {
		return "Dövüşçü · Suikastçı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Fani Dirayeti",
				"Her normal vuruşun ve yeteneğin 1 yük verir. 5 yükte sonraki Meteor Mızrağı, Kalkan Hücumu ya da Siperli Saldırı "
						+ "yükleri harcayıp güçlenir. Dirilince, geri çağırma bitince ve Gökkubbenin Çöküşü'nden inince 5 yük."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Tuşa dokunursan önüne 10 blok mızrak saplarsın; basılı tutup (0,35 sn sonra) bırakırsan 21 blok fırlatırsın: "
						+ "70-190 (+%115 bonus SG) fiziksel (fırlatmada +%50 YG; ilk hedeften sonrakiler %50). Canı %20 altındaki "
						+ "hedefe 155-455 (+%230 bonus SG). Saplama beklemenin %60'ını geri verir. Güçlü: +20-240 (+%115 bonus SG). (11-8 sn)",
				"Nişandaki düşmana atılırsın: varınca azami canının %6-8'i fiziksel vurup 1 sn sersemletirsin. Güçlü: 4 sn içindeki "
						+ "sonraki normal vuruşun 3 kez vurur (her biri SG'nin %40-55'i). (13-9 sn)",
				"1,5 sn baktığın yöne kalkan tutarsın: o yönden gelen kule dışı hasarı almazsın, önündeki koniye 0,25 sn'de bir mızrak "
						+ "saplarsın (toplam %100 SG). Sonunda (ya da yeniden basınca) kalkanla vurursun: 55-255 (+%150 bonus SG) fiziksel. "
						+ "Güçlü: 4 sn 5-30 zırh ve büyü direnci, 1,5 sn %60 hareket hızı. (22-18 sn)",
				"Pasif: %10-30 zırh delme. Haritadan seçtiğin noktaya (98 blok) 2 sn hazırlanıp havalanırsın (hedef alınamazsın): önce "
						+ "mızrağın düşer (Q hasarı, 2 sn %50 yavaşlatma), sonra meteor gibi inersin: 300-700 (+%100 YG) büyü, kenarda yarısı. "
						+ "Hazırlık kesilirse bekleme 30 sn. (180-150 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case MIZRAK -> Nisan.cizgi(lolBlok(MIZRAK, "menzil"), lolBlok(MIZRAK, "genislik"));
			case HUCUM -> Nisan.hedef(lolBlok(HUCUM, "menzil"));
			case SIPER -> Nisan.yon(lolBlok(SIPER, "yaricap"));
			case COKUS -> Nisan.alan(lolBlok(COKUS, "menzil"), lolBlok(COKUS, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public HaritaHedefi.Tur haritaHedefi(int slot) {
		return slot == COKUS ? HaritaHedefi.Tur.NOKTA : HaritaHedefi.Tur.YOK;
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case MIZRAK -> 11 * 20;
			case HUCUM -> 13 * 20;
			case SIPER -> 22 * 20;
			case COKUS -> 180 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tutulabilir(int slot) {
		return slot == MIZRAK;
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		if (slot == MIZRAK) return v.qTut;
		return slot == SIPER && v.eAktif;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz (wiki Pantheon: W ve R "Grounded: Disabled"). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == HUCUM || slot == COKUS;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case MIZRAK -> mizrak(oyuncu, durum, v);
			case HUCUM -> hucum(oyuncu, durum, v);
			case SIPER -> siper(oyuncu, durum, v);
			case COKUS -> cokus(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Fani Dirayeti -----------------------------------------------------------------------------------------------

	/** Yetenek atıldı: yük doluysa harcanır (güçlü), değilse 1 yük. @return güçlü mü */
	private boolean yetenekAtildi(Veri v) {
		if (v.yuk.harca()) return true;
		v.yuk.ekle(1);
		return false;
	}

	private static int seviye(PlayerState durum) {
		return durum.statlar == null ? 18 : durum.statlar.seviye;
	}

	private double seviyeDegeri(PlayerState durum, int slot, String anahtar) {
		var y = durum.yetenekVerisi(slot);
		if (y == null) return 0;
		var d = y.dizi(anahtar);
		return LolVeri.seviyeArasi(d.get(0).getAsDouble(), d.get(1).getAsDouble(), seviye(durum));
	}

	/** Testler için: Fani Dirayeti yükü. */
	public static int yuk(PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk.yuk();
	}

	/** Testler için: yükü ayarla. */
	public static void yukAyarla(PlayerState durum, int n) {
		Veri v = durum.veri();
		v.yuk.sifirla();
		v.yuk.ekle(n);
	}

	@Override
	public void geriCagirildi(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.veri instanceof Veri v) v.yuk.doldur();
	}

	// --- 1: Meteor Mızrağı -------------------------------------------------------------------------------------------------

	private boolean mizrak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.qTut) { // tutmayan istemci / ikinci basış: bırakma gibi
			mizrakBirak(oyuncu, durum, v);
			return false;
		}
		v.qTut = true;
		v.qBirak = false;
		v.qBas = oyuncu.level().getGameTime();
		Kanal.baslat(oyuncu, durum.tick(MIZRAK, "tutmaSure"), false, null, () -> mizrakBosa(oyuncu, durum, v), () -> {
			if (!v.qBirak) mizrakBosa(oyuncu, durum, v);
		});
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
		return true;
	}

	@Override
	public void tusBirakildi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		if (slot != MIZRAK) return;
		Veri v = durum.veri();
		if (v.qTut) mizrakBirak(oyuncu, durum, v);
	}

	private static void manaIade(PlayerState durum, int slot, double oran) {
		Statlar st = durum.statlar;
		if (st == null) return;
		st.mana = Math.min(st.maxMana(), st.mana + StatMotoru.manaBedeli(durum, slot) * oran);
	}

	/** Tutma süresi doldu ya da kesildi (sersem, susturma, ölüm): atılmaz, tam bekleme, manasının yarısı iade. */
	private void mizrakBosa(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.qTut) return;
		v.qTut = false;
		ModelAnimasyon.dur(oyuncu, MIZRAK);
		manaIade(durum, MIZRAK, durum.d(MIZRAK, "manaIadesi"));
		durum.sayaclar[MIZRAK] = durum.maksSayaclar[MIZRAK];
	}

	private void mizrakBirak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double sn = (level.getGameTime() - v.qBas) / 20.0;
		v.qTut = false;
		v.qBirak = true;
		Kanal.kes(oyuncu);
		boolean guclu = yetenekAtildi(v);
		// Bekleme bırakınca başlar (LoL): tutma boyunca işleyen sayaç tam değere döner
		durum.sayaclar[MIZRAK] = durum.maksSayaclar[MIZRAK];
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_FIRLATMA, 0);
		if (sn < durum.d(MIZRAK, "enAzTutma")) {
			// Dokunuş: önde saplama, ek hedeflere azalma yok; beklemenin %60'ı iade
			Vec3 bas = oyuncu.position().add(0, oyuncu.getBbHeight() * 0.55, 0);
			double uzunluk = durum.blok(MIZRAK, "dokunusMenzil");
			Vec3 son = Hedefleme.isinSonu(oyuncu, bas, yon, uzunluk);
			int vurulan = 0;
			for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, bas, yon, uzunluk, durum.blok(MIZRAK, "dokunusGenislik") / 2)) {
				if (e instanceof Yapi) continue;
				Hasar.yetenek(oyuncu, e, qHasar(durum, e, false, guclu), Hasar.Tur.FIZIKSEL);
				GorselEfekt.patlama(level, STIL_EM_DARBE, e.position().add(0, e.getBbHeight() * 0.5, 0), 1.2, 8);
				vurulan++;
			}
			GorselEfekt.isin(level, STIL_EM_SAPLAMA, bas, son, 0.8, 6);
			int iade = (int) Math.round(durum.maksSayaclar[MIZRAK] * durum.d(MIZRAK, "beklemeIadesi"));
			durum.sayaclar[MIZRAK] = Math.max(0, durum.maksSayaclar[MIZRAK] - iade);
			sonQ = new double[] {0, vurulan, guclu ? 1 : 0};
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 1.1F);
			return;
		}
		// Fırlatma: delen mızrak, ilk hedef tam, sonrakiler %50
		Vec3 bas = Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2);
		int[] sayi = {0};
		double ikincil = durum.d(MIZRAK, "ikincilOran");
		Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(MIZRAK, "hiz") / 20, durum.blok(MIZRAK, "menzil"))
				.genislik(durum.blok(MIZRAK, "genislik") / 2 + 0.3)
				.maksIsabet(Integer.MAX_VALUE)
				.gorsel(STIL_EM_MIZRAK, 0.7F)
				.isabet((e, m) -> {
					if (e instanceof Yapi) {
						m.dur();
						return;
					}
					double h = qHasar(durum, e, true, guclu);
					if (sayi[0]++ > 0) h *= ikincil;
					Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
					GorselEfekt.patlama(level, STIL_EM_DARBE, e.position().add(0, e.getBbHeight() * 0.5, 0), 1.4, 8);
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 0.9F);
				}));
		sonQ = new double[] {1, 0, guclu ? 1 : 0};
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.2F, 0.8F);
	}

	/** Meteor Mızrağı'nın bu hedefe ham hasarı (infaz, güçlenme, minyon / canavar çarpanı dahil; ikincil azalma hariç). */
	public double qHasar(PlayerState durum, LivingEntity e, boolean firlatma, boolean guclu) {
		boolean infaz = e.getMaxHealth() > 0 && e.getHealth() / e.getMaxHealth() < durum.d(MIZRAK, "infazEsigi");
		double h = infaz ? durum.d(MIZRAK, "infazHasar") + durum.d(MIZRAK, "infazBonusAdOrani") * durum.bonusAd()
				: durum.d(MIZRAK, "hasar") + durum.d(MIZRAK, "bonusAdOrani") * durum.bonusAd()
						+ (firlatma ? durum.d(MIZRAK, "apOrani") * durum.ap() : 0);
		if (guclu) {
			var p = LolVeri.get(id()).pasif;
			var d = p.dizi("guclenmisQ");
			h += LolVeri.seviyeArasi(d.get(0).getAsDouble(), d.get(1).getAsDouble(), seviye(durum)) + p.d("guclenmisQBonusAd") * durum.bonusAd();
		}
		if (e instanceof Minyon) h *= durum.d(MIZRAK, "minyonCarpani");
		else if (OrmanYavrusu.canavarMi(e)) h *= durum.d(MIZRAK, "canavarCarpani");
		return h;
	}

	/** Testler için: son Meteor Mızrağı {0 saplama / 1 fırlatma, saplamada vurulan, güçlü}. */
	public static double[] sonQ;

	// --- 2: Kalkan Hücumu ---------------------------------------------------------------------------------------------------

	private boolean hucum(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(HUCUM, "menzil");
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, menzil);
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.egilmez_mizrak.hedef_yok"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		boolean guclu = yetenekAtildi(v);
		double hiz = Math.max(durum.d(HUCUM, "mcEnAzHiz"), durum.blok(HUCUM, "hiz") / 20);
		double kopma = durum.blok(HUCUM, "kopma");
		int maks = (int) Math.ceil(kopma / hiz) + 6;
		boolean basladi = Hareket.atil(oyuncu, hedef, hiz, maks, k -> hucumVaris(oyuncu, durum, v, hedef, guclu), konum -> {});
		if (!basladi) hucumVaris(oyuncu, durum, v, hedef, guclu); // yanı başındaysa / atılamadıysa yerinde vurur
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
		return true;
	}

	private void hucumVaris(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef, boolean guclu) {
		ServerLevel level = oyuncu.level();
		if (guclu) {
			v.wGuclu = true;
			v.wBitis = level.getGameTime() + durum.tick(HUCUM, "guclenmisSure");
			if (v.wGorsel >= 0) GorselEfekt.bitir(level, v.wGorsel, oyuncu.position());
			v.wGorsel = GorselEfekt.varlik(level, STIL_EM_W_GUCLU, oyuncu, 1, durum.tick(HUCUM, "guclenmisSure"));
		}
		if (durum.statlar != null) durum.statlar.sonrakiSaldiri = 0; // saldırı sayacı sıfırlanır
		if (!hedef.isAlive() || hedef.isRemoved() || hedef.distanceTo(oyuncu) > durum.blok(HUCUM, "kopma")) return;
		double yuzde = durum.d(HUCUM, "canYuzde") + durum.d(HUCUM, "apCanOrani") * durum.ap()
				+ durum.d(HUCUM, "bonusCanOrani") * (durum.statlar == null ? 0 : durum.statlar.bonusCan());
		double h = yuzde * Hasar.lolCan(hedef);
		if (hedef instanceof Minyon || OrmanYavrusu.canavarMi(hedef))
			h = Math.max(durum.d(HUCUM, "birimEnAz"), Math.min(durum.d(HUCUM, "birimEnCok"), h));
		if (!(hedef instanceof Yapi)) {
			Hasar.yetenek(oyuncu, hedef, h, Hasar.Tur.FIZIKSEL);
			KitleKontrol.sersemlet(hedef, durum.tick(HUCUM, "sersem"));
		}
		sonW = h;
		GorselEfekt.patlama(level, STIL_EM_KALKAN, hedef.position().add(0, hedef.getBbHeight() * 0.5, 0), 1.8, 10);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.3F, 0.7F);
	}

	/** Testler için: son Kalkan Hücumu ham hasarı. */
	public static double sonW;

	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return v.wGuclu ? seviyeDegeri(durum, HUCUM, "vurusOrani") : 1;
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return !v.eAktif && !v.rHazirlik && !v.rHavada;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		v.yuk.ekle(1);
		if (!v.wGuclu) return;
		// Güçlü vuruş: bu vuruş + 2 ek vuruş (her biri SG × oran); her isabet 1 yük
		v.wGuclu = false;
		if (v.wGorsel >= 0) GorselEfekt.bitir(oyuncu.level(), v.wGorsel, oyuncu.position());
		v.wGorsel = -1;
		double oran = seviyeDegeri(durum, HUCUM, "vurusOrani");
		int ek = (int) durum.d(HUCUM, "guclenmisVurus") - 1;
		for (int i = 1; i <= ek; i++) {
			Zamanlayici.sonra(oyuncu, i * 3, () -> {
				if (!hedef.isAlive() || hedef.isRemoved()) return;
				OtomatikSaldiri.ekVurus(oyuncu, hedef, oran);
				v.yuk.ekle(1);
				GorselEfekt.patlama(oyuncu.level(), STIL_EM_DARBE, hedef.position().add(0, hedef.getBbHeight() * 0.5, 0), 1.0, 6);
			});
		}
	}

	// --- 3: Siperli Saldırı -------------------------------------------------------------------------------------------------

	private boolean siper(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.eAktif) { // yeniden basış: kilitten sonra erken bitir
			if (level.getGameTime() - v.eBas >= durum.tick(SIPER, "tekrarKilidi")) siperBitir(oyuncu, durum, v);
			return false;
		}
		v.eGuclu = yetenekAtildi(v);
		v.eAktif = true;
		v.eBas = level.getGameTime();
		v.eSonVurus = 0;
		v.eYon = Hedefleme.duzBakis(oyuncu);
		int sure = durum.tick(SIPER, "sure");
		YonluKalkan.ver(oyuncu, v.eYon, 1.0, durum.d(SIPER, "mcKalkanMesafe"), sure + 1, false);
		if (v.eGorsel >= 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		v.eGorsel = GorselEfekt.varlik(level, STIL_EM_SIPER, oyuncu, 1, sure + 2);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
		return true;
	}

	/** Koni içindeki düşmanlar (E'nin yönü, oyuncunun bugünkü konumu). */
	private List<LivingEntity> konidekiler(ServerPlayer oyuncu, PlayerState durum, Veri v, double yaricap) {
		Vec3 o = oyuncu.position();
		double cosSinir = Math.cos(Math.toRadians(durum.d(SIPER, "mcKoniYarimAci")));
		return KitleKontrol.alandakiDusmanlar(oyuncu, o, yaricap, 2.5).stream().filter(e -> {
			if (e instanceof Yapi) return false;
			Vec3 f = new Vec3(e.getX() - o.x, 0, e.getZ() - o.z);
			return f.lengthSqr() < 0.25 || f.normalize().dot(v.eYon) >= cosSinir;
		}).toList();
	}

	private void siperVurusu(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double h = durum.d(SIPER, "vurusAdOrani") * durum.ad();
		double yaricap = durum.blok(SIPER, "yaricap");
		for (LivingEntity e : konidekiler(oyuncu, durum, v, yaricap)) {
			Hasar.yetenek(oyuncu, e, e instanceof Minyon ? h * durum.d(SIPER, "minyonCarpani") : h, Hasar.Tur.FIZIKSEL);
		}
		// Saplama görseli: koninin içinde sırayla sağa-sola kayan mızrak hamleleri
		double aci = Math.toRadians(durum.d(SIPER, "mcKoniYarimAci")) * ((v.eSonVurus % 3) - 1) * 0.6;
		Vec3 yon = new Vec3(v.eYon.x * Math.cos(aci) - v.eYon.z * Math.sin(aci), 0, v.eYon.x * Math.sin(aci) + v.eYon.z * Math.cos(aci));
		Vec3 bas = oyuncu.position().add(0, oyuncu.getBbHeight() * 0.55, 0).add(yon.scale(0.8));
		GorselEfekt.isin(level, STIL_EM_SAPLAMA, bas, bas.add(yon.scale(yaricap - 0.8)), 0.5, 4);
		v.eSonVurus++;
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.5F, 1.3F + 0.1F * (v.eSonVurus % 3));
	}

	private void siperBitir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.eAktif) return;
		v.eAktif = false;
		ServerLevel level = oyuncu.level();
		YonluKalkan.kaldir(oyuncu);
		if (v.eGorsel >= 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		v.eGorsel = -1;
		double h = durum.d(SIPER, "darbeHasar") + durum.d(SIPER, "darbeBonusAdOrani") * durum.bonusAd();
		int vurulan = 0;
		for (LivingEntity e : konidekiler(oyuncu, durum, v, durum.blok(SIPER, "darbeYaricap"))) {
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
			vurulan++;
		}
		Vec3 m = oyuncu.position().add(v.eYon.scale(1.6)).add(0, 1.0, 0);
		GorselEfekt.patlama(level, STIL_EM_KALKAN, m, 2.2, 10);
		if (v.eGuclu && durum.statlar != null) {
			long simdi = level.getGameTime();
			double direnc = seviyeDegeri(durum, SIPER, "direnc") + durum.d(SIPER, "direncBonusCanOrani") * durum.statlar.bonusCan();
			int dSure = durum.tick(SIPER, "direncSure");
			durum.statlar.geciciEkle("zirh", "em_e_zirh", direnc, dSure, simdi);
			durum.statlar.geciciEkle("buyuDirenci", "em_e_bd", direnc, dSure, simdi);
			durum.statlar.geciciEkle("hareket", "em_e_hiz", durum.d(SIPER, "hiz"), durum.tick(SIPER, "hizSure"), simdi);
		}
		sonE = new double[] {h, vurulan, v.eGuclu ? 1 : 0};
		v.eGuclu = false;
		ModelAnimasyon.dur(oyuncu, SIPER);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8F, 1.2F);
	}

	/** Testler için: son kalkan darbesi {hasar, vurulan, güçlü}. */
	public static double[] sonE;

	/** Testler için: Siperli Saldırı sürüyor mu. */
	public static boolean siperde(PlayerState durum) {
		Veri v = durum.veri();
		return v.eAktif;
	}

	// --- 4: Gökkubbenin Çöküşü ----------------------------------------------------------------------------------------------

	private boolean cokus(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.rHazirlik || v.rHavada) return false;
		double menzil = durum.blok(COKUS, "menzil");
		Vec3 hedef = HaritaHedefi.noktaSecildi(oyuncu) ? HaritaHedefi.nokta(oyuncu, menzil) : Hedefleme.yereNisan(oyuncu, menzil);
		if (hedef == null) return false;
		ServerLevel level = oyuncu.level();
		v.rHazirlik = true;
		v.rHedef = hedef;
		int hazirlik = durum.tick(COKUS, "hazirlik");
		int havada = durum.tick(COKUS, "havada");
		double yaricap = durum.blok(COKUS, "yaricap");
		v.rUyari = GorselEfekt.yer(level, STIL_EM_R_HEDEF, hedef, yaricap, hazirlik + havada + 2);
		Kanal.baslat(oyuncu, hazirlik, true, null, () -> havalan(oyuncu, durum, v), () -> {
			if (v.rHazirlik) cokusIptal(oyuncu, durum, v);
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	/** Hazırlık kesildi (sersem, susturma, ölüm): 30 sn bekleme, alan uyarısı kalkar. */
	private void cokusIptal(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.rHazirlik = false;
		v.rHedef = null;
		if (v.rUyari >= 0) GorselEfekt.bitir(oyuncu.level(), v.rUyari, oyuncu.position());
		v.rUyari = -1;
		ModelAnimasyon.dur(oyuncu, COKUS);
		int b = durum.tick(COKUS, "iptalBekleme");
		durum.sayaclar[COKUS] = b;
		durum.maksSayaclar[COKUS] = b;
	}

	private void havalan(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.rHazirlik) return;
		v.rHazirlik = false;
		v.rHavada = true;
		ServerLevel level = oyuncu.level();
		Vec3 hedef = v.rHedef;
		int havada = durum.tick(COKUS, "havada");
		Dokunulmazlik.ver(oyuncu, havada + 2);
		GorselEfekt.sutun(level, STIL_EM_R_KALKIS, oyuncu.position(), 1.2, 24, 14);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.5F, 0.5F);
		// Havada: yerinde kilitli (LoL'de haritadan çıkar), hedef alınamaz; ikinci kanal kesilemez
		Kanal.baslat(oyuncu, havada, true, null, () -> inis(oyuncu, durum, v), () -> {
			if (v.rHavada && oyuncu.isAlive()) inis(oyuncu, durum, v);
		});
		// Mızrak önce düşer: Q tutma hasarı + yavaşlatma
		int mizrakAni = durum.tick(COKUS, "mizrakAni");
		GorselEfekt.dusen(level, STIL_EM_R_DUSEN, hedef, mizrakAni, 0.6);
		Zamanlayici.sonra(oyuncu, mizrakAni, () -> {
			double h = durum.d(MIZRAK, "hasar") + durum.d(MIZRAK, "bonusAdOrani") * durum.bonusAd() + durum.d(MIZRAK, "apOrani") * durum.ap();
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, hedef, durum.blok(COKUS, "mcMizrakYaricap"), 3)) {
				if (e instanceof Yapi) continue;
				Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
				KitleKontrol.yavaslat(e, durum.tick(COKUS, "yavasSure"), durum.d(COKUS, "yavas"));
			}
			GorselEfekt.patlama(level, STIL_EM_DARBE, hedef.add(0, 0.3, 0), 1.8, 10);
			level.playSound(null, hedef.x, hedef.y, hedef.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.5F, 0.7F);
		});
		GorselEfekt.dusen(level, STIL_EM_R_DUSEN, hedef, havada, 1.6);
	}

	private void inis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.rHavada) return;
		v.rHavada = false;
		ServerLevel level = oyuncu.level();
		Vec3 hedef = v.rHedef;
		v.rHedef = null;
		if (v.rUyari >= 0) GorselEfekt.bitir(level, v.rUyari, hedef);
		v.rUyari = -1;
		Dokunulmazlik.kaldir(oyuncu);
		Hareket.isinlanNoktaya(oyuncu, hedef);
		double tam = durum.d(COKUS, "hasar") + durum.d(COKUS, "apOrani") * durum.ap();
		double yaricap = durum.blok(COKUS, "yaricap"), tatli = durum.blok(COKUS, "tatliNokta");
		double kenar = durum.d(COKUS, "kenarAzaltma");
		int vurulan = 0;
		double enCok = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, hedef, yaricap, 3)) {
			if (e instanceof Yapi) continue;
			double uz = Math.hypot(e.getX() - hedef.x, e.getZ() - hedef.z);
			double t = Math.max(0, Math.min(1, (uz - tatli) / Math.max(0.01, yaricap - tatli)));
			double h = tam * (1 - kenar * t);
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
			vurulan++;
			enCok = Math.max(enCok, h);
		}
		sonR = new double[] {tam, vurulan, enCok};
		v.yuk.doldur(); // iniş Fani Dirayeti'ni hazırlar
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_INIS, 0);
		GorselEfekt.patlama(level, STIL_EM_R_INIS, hedef.add(0, 0.1, 0), yaricap, 18);
		level.playSound(null, hedef.x, hedef.y, hedef.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 0.6F);
		level.playSound(null, hedef.x, hedef.y, hedef.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.2F, 0.5F);
	}

	/** Testler için: son iniş {tam hasar, vurulan, en büyük hasar}. */
	public static double[] sonR;

	/** Testler için: R sürüyor mu (hazırlık ya da havada). */
	public static boolean cokuste(PlayerState durum) {
		Veri v = durum.veri();
		return v.rHazirlik || v.rHavada;
	}

	// --- Tick / HUD ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		Statlar st = durum.statlar;
		// R pasifi: yüzde zırh delme (derece öğrenildiyse)
		if (st != null) st.kaliciAyarla("yuzdeZirhDelme", "em_r", st.derece[COKUS] > 0 ? durum.d(COKUS, "zirhDelme") : 0);
		if (v.qTut) KitleKontrol.kendiYavaslat(oyuncu, 3, durum.d(MIZRAK, "kendiYavas"));
		if (v.wGuclu && simdi > v.wBitis) {
			v.wGuclu = false;
			if (v.wGorsel >= 0) GorselEfekt.bitir(level, v.wGorsel, oyuncu.position());
			v.wGorsel = -1;
		}
		if (v.eAktif) {
			long gecen = simdi - v.eBas;
			int aralik = Math.max(1, durum.tick(SIPER, "vurusAraligi"));
			if (gecen > 0 && gecen % aralik == 0) siperVurusu(oyuncu, durum, v);
			if (gecen >= durum.tick(SIPER, "sure")) siperBitir(oyuncu, durum, v);
		}
		// Fani Dirayeti dolu: ayakta halka
		if (v.yuk.dolu() && v.yukGorsel < 0) v.yukGorsel = GorselEfekt.varlik(level, STIL_EM_GUCLU, oyuncu, 1, 20 * 600);
		else if (!v.yuk.dolu() && v.yukGorsel >= 0) {
			GorselEfekt.bitir(level, v.yukGorsel, oyuncu.position());
			v.yukGorsel = -1;
		}
		v.hud[MIZRAK] = v.qTut ? (int) Math.max(1, durum.tick(MIZRAK, "tutmaSure") - (simdi - v.qBas)) : 0;
		v.hud[HUCUM] = v.wGuclu ? (int) Math.max(1, v.wBitis - simdi) : 0;
		v.hud[SIPER] = v.eAktif ? (int) Math.max(1, durum.tick(SIPER, "sure") - (simdi - v.eBas)) : 0;
		v.hud[COKUS] = v.rHazirlik || v.rHavada ? 1 : 0;
	}

	private void gorselleriBitir(ServerPlayer oyuncu, Veri v) {
		ServerLevel level = oyuncu.level();
		for (int id : new int[] {v.yukGorsel, v.wGorsel, v.eGorsel, v.rUyari}) {
			if (id >= 0) GorselEfekt.bitir(level, id, oyuncu.position());
		}
		v.yukGorsel = v.wGorsel = v.eGorsel = v.rUyari = -1;
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		v.qTut = false;
		v.wGuclu = false;
		if (v.eAktif) {
			v.eAktif = false;
			YonluKalkan.kaldir(oyuncu);
		}
		v.rHazirlik = v.rHavada = false;
		v.rHedef = null;
		Dokunulmazlik.kaldir(oyuncu);
		gorselleriBitir(oyuncu, v);
		v.yuk.doldur(); // LoL: dirilince Fani Dirayeti hazır
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		if (v.qTut) {
			v.qBirak = true;
			v.qTut = false;
		}
		if (Kanal.aktif(oyuncu)) Kanal.kes(oyuncu);
		if (v.eAktif) {
			v.eAktif = false;
			YonluKalkan.kaldir(oyuncu);
		}
		if (v.rHavada) Dokunulmazlik.kaldir(oyuncu);
		v.rHazirlik = v.rHavada = false;
		gorselleriBitir(oyuncu, v);
		if (durum.statlar != null) durum.statlar.kaliciAyarla("yuzdeZirhDelme", "em_r", 0);
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.yuk.yuk();
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.egilmez_mizrak", yuk, 5);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return v.hud.clone();
	}
}
