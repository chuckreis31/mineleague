package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.KaynakCubugu;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ring Patronu (Sett): yarı-canavar yumruk dövüşçüsü; aldığı darbeleri inat olarak biriktirip tek bir dev yumrukla geri verir.
 * <ul>
 *   <li>Pasif – vuruşlar sırayla sol / sağ yumruk (2 sn sağ atılmazsa sıra sola döner); sağ yumruk +50 menzil ve ek fiziksel
 *       hasar. Eksik canının her %1'i için saniyede ek can yenilenmesi.</li>
 *   <li>Q – sonraki iki vuruşun hedefin azami canına bağlı ek fiziksel hasar verir; yakında düşman şampiyon varsa kısa süre
 *       hızlanır.</li>
 *   <li>W – pasif: alınan hasar İnat olarak birikir (azami canın yarısına kadar, 4 sn sonra söner). Etkin: bütün İnatı kalkana
 *       çevirir, 0,75 sn sonra önüne dev yumruk: orta çizgide gerçek, kenarlarda fiziksel hasar.</li>
 *   <li>E – önündeki ve arkasındaki düşmanları kendine çekip çarpıştırır: iki yanda da düşman varsa sersemletir, yoksa
 *       yavaşlatır.</li>
 *   <li>R – düşman şampiyonu kavrayıp bastırarak ileri taşır ve yere çarpar: hasar kavrananın bonus canıyla büyür, iniş
 *       noktasından uzaklaştıkça azalır; vurulanlar yavaşlar.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → ring_patronu}).
 */
@KayitSirasi(67)
@StilAraligi(22100)
public class RingPatronu extends Champion {
	// Görsel stiller (22100-22199; çizimleri istemcide client/efekt/stil/RingPatronuEfektleri)
	public static final int STIL_RP_SAG_YUMRUK = 22101; // sağ yumruğun / güçlü vuruşun çarpması: şok halkası (patlama)
	public static final int STIL_RP_Q_HAZIR = 22102;    // Q: iki yumrukta kor parıltı (varlık)
	public static final int STIL_RP_W_HAZIRLIK = 22103; // W hazırlığı: göğüste toplanan altın inat, yerde yamuk uyarısı (varlık, boyut = menzil)
	public static final int STIL_RP_W_DARBE = 22104;    // W: dev hayalet yumruk yamuk boyunca ileri fırlar (ışın, genişlik = son genişlik)
	public static final int STIL_RP_E_CEKIS = 22105;    // E: hedefi yakalayan kollar (bağ)
	public static final int STIL_RP_E_CARPMA = 22106;   // E: kafa kafaya çarpma yıldızı (patlama)
	public static final int STIL_RP_R_INIS = 22107;     // R: iniş krateri + toz dalgası (patlama, boyut = yarıçap)
	public static final int STIL_RP_R_TASIMA = 22108;   // R: kavranan hedefin çevresinde dönen hız çizgileri (varlık)

	private static final int YAPISTIR = 0, BALYOZ = 1, SURAT = 2, YUREK = 3;
	/** 3B model: sağ yumruğun klibi ({@code ModelAnimasyon.OZEL + n}; istemcide RingPatronuModeli). */
	public static final int ANIM_SAG = 0;

	public RingPatronu() {
		super("ring_patronu", "Sett");
	}

	/** İnat parçası: alındığı andaki değer, kalan, yaş (tick). */
	static final class Parca {
		final double ilk;
		double kalan;
		int yas;

		Parca(double ilk) {
			this.ilk = ilk;
			this.kalan = ilk;
		}
	}

	static final class Veri {
		// Pasif: sıradaki yumruk (true = sağ), son sol yumruğun zamanı, bu vuruş sağ mı
		boolean sagSirada, buVurusSag;
		long sonSol;
		// Q
		int qVurus, qKalan, qGorsel;
		// W
		final List<Parca> inat = new ArrayList<>();
		int wKalan, wGorsel;
		double wHarcanan;
		Vec3 wYon;
		// E
		int eKalan, eKilit;
		Vec3 eYon;
		// R
		LivingEntity rHedef;
		int rKalan, rGorsel;
		Vec3 rYon;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Yapıştır", "Balyoz Gibi", "Surat Dağıtan", "Yürek Hoplatan"};
	}

	@Override
	public String rol() {
		return "Dövüşçü · Üst koridor";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Dövüşçü İnadı",
				"Normal vuruşların sırayla sol ve sağ yumruktur (2 sn sağ yumruk atmazsan sıra sola döner). Sağ yumruk +50 menzilden "
						+ "vurur ve 5-90 (seviyeye göre) (+%55 bonus SG) ek fiziksel hasar verir. Eksik canının her %1'i için saniyede "
						+ "0,03-0,4 (seviyeye göre) ek can yenilersin."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Sonraki iki normal vuruşun (4 sn) +50 menzilden vurur ve 10-50 (+azami canın %1'i + 100 SG başına %1-3'ü) ek fiziksel "
						+ "hasar verir (canavarlara en çok 400). Yakında düşman şampiyon varsa 1,5 sn %30 hızlanırsın. (9-5 sn)",
				"Pasif: aldığın hasar İnat olarak birikir (azami canının %50'sine kadar); 4 sn sonra hızla söner. Etkin: bütün İnatın "
						+ "3 sn'de sönen kalkana dönüşür; 0,75 sn sonra önüne dev bir yumruk indirirsin: 80-160 (+harcanan İnatın %25'i "
						+ "+ 100 bonus SG başına %25'i). Orta çizgidekiler gerçek, kenardakiler fiziksel hasar alır. (18-12 sn)",
				"Önündeki ve arkandaki düşmanları kendine çekip çarpıştırırsın: 50-130 (+%60 SG) fiziksel. İki yanında da düşman "
						+ "varsa hepsi 1 sn sersemler, yoksa 0,5 sn %70 yavaşlar. (16-10 sn)",
				"Bir düşman şampiyonu kavrayıp bastırırsın, onu ileri taşıyıp yere çarparsın: 200-400 (+%120 bonus SG + kavrananın "
						+ "bonus canının %40-60'ı) fiziksel. İniş yerinden uzaklaştıkça hasar %50'ye iner; vurulanlar 1 sn %99 "
						+ "yavaşlar. (120-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case BALYOZ -> Nisan.cizgi(lolBlok(BALYOZ, "menzil"), lolBlok(BALYOZ, "sonGenislik"));
			case SURAT -> Nisan.cevre(lolBlok(SURAT, "menzil"));
			case YUREK -> Nisan.hedef(lolBlok(YUREK, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case YAPISTIR -> 5 * 20;
			case BALYOZ -> 12 * 20;
			case SURAT -> 10 * 20;
			case YUREK -> 80 * 20;
			default -> 0;
		};
	}

	/** R bir atılmadır: köklü / yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == YUREK;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		// Balyoz hazırlığı, Surat Dağıtan ve taşıma sürerken başka yetenek yok
		if (v.wKalan > 0 || v.eKalan > 0 || v.eKilit > 0 || v.rHedef != null) return false;
		return switch (slot) {
			case YAPISTIR -> yapistir(oyuncu, durum, v);
			case BALYOZ -> balyoz(oyuncu, durum, v);
			case SURAT -> surat(oyuncu, durum, v);
			case YUREK -> yurek(oyuncu, durum, v);
			default -> false;
		};
	}

	private static Vec3 yatayBakis(ServerPlayer oyuncu) {
		Vec3 b = oyuncu.getLookAngle();
		Vec3 d = new Vec3(b.x, 0, b.z);
		return d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
	}

	// --- Pasif: Dövüşçü İnadı -------------------------------------------------------------------------------------------

	/** Sol / sağ sırası: 2 sn içinde sağ yumruk atılmazsa (Q açıkken değil) sıra sola döner. */
	private static void siraGuncelle(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.sagSirada || v.qVurus > 0 || durum.statlar == null) return;
		long gecen = oyuncu.level().getGameTime() - v.sonSol;
		if (gecen > Math.round(durum.statlar.veri.pasif.d("sifirlanma") * 20)) v.sagSirada = false;
	}

	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		siraGuncelle(oyuncu, durum, v);
		v.buVurusSag = v.sagSirada;
		// 3B model: sağ yumruk kendi klibiyle (aynı tıkta yayınlanan düz vuruş klibinin yerine geçer)
		if (v.buVurusSag) ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_SAG, 0);
		return 1;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		Vec3 nokta = hedef.position().add(0, hedef.getBbHeight() * 0.6, 0);
		if (v.buVurusSag) {
			var p = durum.statlar.veri.pasif;
			double ek = p.d("sagYumruk", durum.statlar.seviye) + durum.bonusAd() * p.d("sagYumrukBonusAdOrani");
			if (hedef.isAlive()) Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.FIZIKSEL);
			v.sagSirada = false;
			GorselEfekt.patlama(level, STIL_RP_SAG_YUMRUK, nokta, 1.1, 7);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.9F, 0.8F);
		} else {
			v.sagSirada = true;
			v.sonSol = level.getGameTime();
		}
		v.buVurusSag = false;
		if (v.qVurus > 0) {
			v.qVurus--;
			if (hedef.isAlive() && !(hedef instanceof Yapi)) {
				double ek = qEkHasari(durum, hedef);
				Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.FIZIKSEL);
				GorselEfekt.patlama(level, STIL_RP_SAG_YUMRUK, nokta, 1.5, 8);
			}
			if (v.qVurus == 0) qBitir(oyuncu, v);
		}
	}

	/** Q'nun vuruş başı ek hasarı: taban + azami canın (%1 + 100 SG başına %1-3'ü); canavarlara en çok 400. */
	static double qEkHasari(PlayerState durum, LivingEntity hedef) {
		double oran = durum.d(YAPISTIR, "azamiCanOrani") + durum.ad() / 100 * durum.d(YAPISTIR, "azamiCanAdOrani");
		double ek = durum.d(YAPISTIR, "hasar") + oran * Hasar.lolCan(hedef);
		if (OrmanYavrusu.canavarMi(hedef)) ek = Math.min(ek, durum.d(YAPISTIR, "canavarSiniri"));
		return ek;
	}

	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return 0;
		if (v.qVurus > 0) return LolVeri.blok(durum.d(YAPISTIR, "menzilEk"));
		siraGuncelle(oyuncu, durum, v);
		return v.sagSirada ? LolVeri.blok(durum.statlar.veri.pasif.d("sagMenzil")) : 0;
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return surekliEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return surekliEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return v.wKalan <= 0 && v.eKalan <= 0 && v.eKilit <= 0 && v.rHedef == null;
	}

	/** Eksik cana bağlı can yenilenmesi (yarım saniyede bir). */
	private static void yenilen(ServerPlayer oyuncu, PlayerState durum) {
		Statlar st = durum.statlar;
		double eksikYuzde = (1 - oyuncu.getHealth() / oyuncu.getMaxHealth()) * 100;
		if (eksikYuzde <= 0 || !oyuncu.isAlive()) return;
		double saniyelik = st.veri.pasif.d("yenilenme", st.seviye) * eksikYuzde;
		Destek.iyilestir(oyuncu, (float) (saniyelik * 0.5));
	}

	// --- W pasifi: İnat ----------------------------------------------------------------------------------------------------

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(hedef instanceof ServerPlayer p) || hasar <= 0) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || d.statlar == null) return;
		Veri v = d.veri();
		double sinir = inatSiniri(d);
		double yer = sinir - inat(v);
		if (yer <= 0) return;
		v.inat.add(new Parca(Math.min(yer, Hasar.lolCan(p, hasar))));
	}

	private static double inatSiniri(PlayerState durum) {
		return durum.statlar == null ? 0 : durum.statlar.maxCan() * durum.d(BALYOZ, "inatSiniri");
	}

	private static double inat(Veri v) {
		double t = 0;
		for (Parca p : v.inat) t += p.kalan;
		return t;
	}

	/** Her parça 4 sn sonra saniyede ilk değerinin %30'u kadar söner. */
	private static void inatSondur(PlayerState durum, Veri v) {
		int bekle = durum.tick(BALYOZ, "inatSonmeBekleme");
		double tikBasi = durum.d(BALYOZ, "inatSonme") / 20;
		v.inat.removeIf(p -> {
			if (++p.yas > bekle) p.kalan -= p.ilk * tikBasi;
			return p.kalan <= 1.0E-6;
		});
	}

	@Override
	public KaynakCubugu.Yuk kaynakYuku(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return new KaynakCubugu.Yuk(inat(v), inatSiniri(durum));
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return (int) Math.floor(inat(v));
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.ring_patronu", yuk);
	}

	// --- Q: Yapıştır ----------------------------------------------------------------------------------------------------

	private boolean yapistir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.qVurus = (int) durum.d(YAPISTIR, "vurus");
		v.qKalan = durum.tick(YAPISTIR, "sure");
		v.sagSirada = false; // ilk güçlü vuruş sol, sonra sağ
		if (durum.statlar != null) {
			durum.statlar.sonrakiSaldiri = 0; // saldırı sayacı sıfırlanır
			boolean sampiyon = false;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), durum.blok(YAPISTIR, "hareketMenzil"), 6)) {
				if (Katilim.sampiyonMu(e)) {
					sampiyon = true;
					break;
				}
			}
			if (sampiyon) {
				durum.statlar.geciciEkle("hareket", "rp_q_hiz", durum.d(YAPISTIR, "hareket"), durum.tick(YAPISTIR, "hareketSure"),
						oyuncu.level().getGameTime());
			}
		}
		if (v.qGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.qGorsel, oyuncu.position());
		v.qGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_RP_Q_HAZIR, oyuncu, 1, v.qKalan);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	private static void qBitir(ServerPlayer oyuncu, Veri v) {
		v.qVurus = 0;
		v.qKalan = 0;
		if (v.qGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.qGorsel, oyuncu.position());
		v.qGorsel = 0;
	}

	// --- W: Balyoz Gibi -------------------------------------------------------------------------------------------------

	private boolean balyoz(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.wHarcanan = inat(v);
		v.inat.clear();
		if (v.wHarcanan > 0) {
			Destek.sonenKalkan(oyuncu, Hasar.olcekle(oyuncu, v.wHarcanan * durum.d(BALYOZ, "kalkanOrani")), durum.tick(BALYOZ, "kalkanSure"), "rp_w");
		}
		v.wYon = yatayBakis(oyuncu);
		v.wKalan = Math.max(1, durum.tick(BALYOZ, "gecikme"));
		v.wGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_RP_W_HAZIRLIK, oyuncu, durum.blok(BALYOZ, "menzil"), v.wKalan);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.7F, 1.4F);
		return true;
	}

	private void balyozVur(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double uzunluk = durum.blok(BALYOZ, "menzil");
		double basYari = durum.blok(BALYOZ, "basGenislik") / 2, sonYari = durum.blok(BALYOZ, "sonGenislik") / 2;
		double merkez = durum.blok(BALYOZ, "merkezYariGenislik");
		double hasar = durum.d(BALYOZ, "hasar")
				+ v.wHarcanan * (durum.d(BALYOZ, "inatOrani") + durum.bonusAd() * durum.d(BALYOZ, "inatBonusAdOrani"));
		Vec3 yon = v.wYon;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), uzunluk + 1, 3)) {
			Vec3 fark = new Vec3(e.getX() - oyuncu.getX(), 0, e.getZ() - oyuncu.getZ());
			double ileri = fark.dot(yon);
			double yan = Math.abs(fark.x * yon.z - fark.z * yon.x);
			int bolge = balyozBolgesi(ileri, yan, e.getBbWidth() / 2, uzunluk, basYari, sonYari, merkez);
			if (bolge == 0) continue;
			Hasar.yetenek(oyuncu, e, hasar, bolge == 2 ? Hasar.Tur.GERCEK : Hasar.Tur.FIZIKSEL);
		}
		Vec3 bas = oyuncu.position().add(0, 1.1, 0);
		GorselEfekt.isin(level, STIL_RP_W_DARBE, bas, bas.add(yon.scale(uzunluk)), sonYari * 2, 9);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 1.3F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2F, 0.5F);
		v.wHarcanan = 0;
	}

	/**
	 * Balyoz yamuğunda nokta: 0 = dışarıda, 1 = kenar (fiziksel), 2 = orta çizgi (gerçek). {@code ileri}/{@code yan}: yumruk
	 * doğrultusunda ve ona dik uzaklık (blok), {@code pay}: hedefin yarı genişliği; yamuk {@code basYari}'den {@code sonYari}'ye açılır.
	 */
	public static int balyozBolgesi(double ileri, double yan, double pay, double uzunluk, double basYari, double sonYari, double merkez) {
		if (ileri < -0.5 || ileri > uzunluk + pay) return 0;
		double yari = basYari + (sonYari - basYari) * Math.max(0, Math.min(1, ileri / uzunluk));
		if (yan > yari + pay) return 0;
		return yan <= merkez + pay ? 2 : 1;
	}

	// --- E: Surat Dağıtan -----------------------------------------------------------------------------------------------

	private boolean surat(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.eYon = yatayBakis(oyuncu);
		v.eKalan = Math.max(1, durum.tick(SURAT, "gecikme"));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.7F);
		return true;
	}

	private void suratVur(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(SURAT, "menzil"), yari = durum.blok(SURAT, "genislik") / 2;
		Vec3 yon = v.eYon;
		List<LivingEntity> on = new ArrayList<>(), arka = new ArrayList<>();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil + 1, 3)) {
			Vec3 fark = new Vec3(e.getX() - oyuncu.getX(), 0, e.getZ() - oyuncu.getZ());
			double ileri = fark.dot(yon);
			double yan = Math.abs(fark.x * yon.z - fark.z * yon.x);
			double pay = e.getBbWidth() / 2;
			if (Math.abs(ileri) > menzil + pay || yan > yari + pay) continue;
			(ileri >= 0 ? on : arka).add(e);
		}
		boolean sersem = !on.isEmpty() && !arka.isEmpty();
		double hasar = durum.d(SURAT, "hasar") + durum.ad() * durum.d(SURAT, "adOrani");
		double canavarEk = durum.statlar == null ? 0
				: LolVeri.seviyeArasi(durum.d(SURAT, "canavarSv1"), durum.d(SURAT, "canavarSv18"), durum.statlar.seviye);
		int sersemTick = durum.tick(SURAT, "sersem"), yavasTick = durum.tick(SURAT, "yavasSure");
		double yavas = durum.d(SURAT, "yavas");
		double sekme = Math.max(1.0, durum.blok(SURAT, "geriSekme"));
		double hiz = durum.d(SURAT, "mcCekisHizi");
		int cekTick = durum.tick(SURAT, "mcCekisSure");
		for (int yan = 0; yan < 2; yan++) {
			List<LivingEntity> liste = yan == 0 ? on : arka;
			Vec3 varis = oyuncu.position().add(yon.scale(yan == 0 ? sekme : -sekme));
			for (LivingEntity e : liste) {
				Hasar.yetenek(oyuncu, e, hasar + (OrmanYavrusu.canavarMi(e) ? canavarEk : 0), Hasar.Tur.FIZIKSEL);
				if (!e.isAlive()) continue;
				if (sersem) KitleKontrol.sersemlet(e, sersemTick);
				else KitleKontrol.yavaslat(e, yavasTick, yavas);
				GorselEfekt.bag(level, STIL_RP_E_CEKIS, oyuncu, e, 0.35, 7);
				Hareket.surukle(e, varis, hiz, cekTick, k -> {}, p -> {});
			}
		}
		v.eKilit = durum.tick(SURAT, "kilit");
		if (!on.isEmpty() || !arka.isEmpty()) {
			GorselEfekt.patlama(level, STIL_RP_E_CARPMA, oyuncu.position().add(0, 1.2, 0), sersem ? 2.4 : 1.6, 9);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, sersem ? 0.9F : 0.5F, 0.8F);
		}
	}

	// --- R: Yürek Hoplatan ----------------------------------------------------------------------------------------------

	private boolean yurek(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(YUREK, "menzil");
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, menzil + 1,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && Katilim.sampiyonMu(e));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.dusman_sampiyon_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, YUREK)));
			return false;
		}
		v.rHedef = hedef;
		v.rYon = yatayBakis(oyuncu);
		double hiz = durum.blok(YUREK, "tasimaHizi") / 20;
		v.rKalan = Math.max(1, (int) Math.round(durum.blok(YUREK, "tasima") / hiz));
		KitleKontrol.bastir(hedef, v.rKalan + 2);
		Hareket.yerlestir(hedef, tutusNoktasi(oyuncu, v));
		Hareket.atil(oyuncu, oyuncu.position().add(v.rYon.scale(durum.blok(YUREK, "tasima"))), hiz, v.rKalan, k -> {}, p -> {});
		v.rGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_RP_R_TASIMA, hedef, 1, v.rKalan + 1);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.0F, 0.8F);
		return true;
	}

	/** Kavranan hedef Ring Patronu'nun önünde, omuz hizasında taşınır. */
	private static Vec3 tutusNoktasi(ServerPlayer oyuncu, Veri v) {
		return oyuncu.position().add(v.rYon.scale(0.9)).add(0, 0.4, 0);
	}

	private void yurekIndir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity h = v.rHedef;
		v.rHedef = null;
		v.rGorsel = 0;
		ServerLevel level = oyuncu.level();
		Vec3 inis = oyuncu.position().add(v.rYon.scale(0.9));
		if (h != null) {
			KitleKontrol.bastirmaKaldir(h);
			if (h.isAlive()) Hareket.yerlestir(h, inis);
		}
		Statlar hs = h == null ? null : Hasar.statlar(h);
		double bonusCan = hs == null ? 0 : hs.bonusCan();
		double hasar = durum.d(YUREK, "hasar") + durum.bonusAd() * durum.d(YUREK, "bonusAdOrani") + bonusCan * durum.d(YUREK, "bonusCanOrani");
		double r = durum.blok(YUREK, "yaricap"), tam = durum.blok(YUREK, "tamYaricap"), kenar = durum.d(YUREK, "kenarCarpani");
		int yavasTick = durum.tick(YUREK, "yavasSure");
		double yavas = durum.d(YUREK, "yavas");
		List<LivingEntity> vurulan = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, inis, r + 0.3, 3));
		if (h != null && h.isAlive() && !vurulan.contains(h) && KitleKontrol.dusmanMi(oyuncu, h)) vurulan.add(h);
		for (LivingEntity e : vurulan) {
			double carpan = e == h ? 1 : yurekCarpani(Math.hypot(e.getX() - inis.x, e.getZ() - inis.z), tam, r, kenar);
			Hasar.yetenek(oyuncu, e, hasar * carpan, Hasar.Tur.FIZIKSEL);
			if (e.isAlive()) KitleKontrol.yavaslat(e, yavasTick, yavas);
		}
		GorselEfekt.patlama(level, STIL_RP_R_INIS, inis.add(0, 0.1, 0), r, 14);
		level.playSound(null, inis.x, inis.y, inis.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 0.7F);
		level.playSound(null, inis.x, inis.y, inis.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.0F, 0.5F);
	}

	/** İniş noktasına uzaklıkla hasar çarpanı: {@code tam} içinde 1, kenarda {@code kenar} (doğrusal). */
	public static double yurekCarpani(double uzaklik, double tam, double r, double kenar) {
		if (uzaklik <= tam) return 1;
		double t = Math.min(1, (uzaklik - tam) / Math.max(1.0E-6, r - tam));
		return 1 - (1 - kenar) * t;
	}

	// --- Tick ------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		inatSondur(durum, v);
		if (oyuncu.tickCount % 10 == 0) yenilen(oyuncu, durum);
		if (v.qKalan > 0 && --v.qKalan == 0) qBitir(oyuncu, v);
		if (v.wKalan > 0) {
			Hareket.hizVer(oyuncu, new Vec3(0, Math.min(0, oyuncu.getDeltaMovement().y), 0));
			if (--v.wKalan == 0) {
				v.wGorsel = 0;
				balyozVur(oyuncu, durum, v);
			}
		}
		if (v.eKalan > 0 && --v.eKalan == 0) suratVur(oyuncu, durum, v);
		if (v.eKilit > 0) {
			v.eKilit--;
			Hareket.hizVer(oyuncu, new Vec3(0, Math.min(0, oyuncu.getDeltaMovement().y), 0));
		}
		if (v.rHedef != null) {
			if (!v.rHedef.isAlive() || !oyuncu.isAlive()) {
				if (v.rHedef.isAlive()) KitleKontrol.bastirmaKaldir(v.rHedef);
				v.rHedef = null;
				v.rKalan = 0;
			} else {
				Hareket.yerlestir(v.rHedef, tutusNoktasi(oyuncu, v));
				if (--v.rKalan <= 0) yurekIndir(oyuncu, durum, v);
			}
		}
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.rHedef != null) KitleKontrol.bastirmaKaldir(v.rHedef);
		v.rHedef = null;
		v.inat.clear();
		v.wKalan = v.eKalan = v.eKilit = v.rKalan = 0;
		v.qVurus = v.qKalan = 0;
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null) return;
		Object veri = durum.veri();
		if (veri instanceof Veri v && v.rHedef != null) KitleKontrol.bastirmaKaldir(v.rHedef);
		if (durum.statlar != null) durum.statlar.geciciKaldir("rp_q_hiz");
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.qKalan, v.wKalan, v.eKalan, v.rKalan};
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	/** Biriken İnat (LoL can). */
	public static double inat(PlayerState durum) {
		Veri v = durum.veri();
		return inat(v);
	}

	/** Sıradaki vuruş sağ yumruk mu. */
	public static boolean sagSirada(PlayerState durum) {
		Veri v = durum.veri();
		return v.sagSirada;
	}

	/** Q'nun kalan güçlü vuruşu. */
	public static int qVurus(PlayerState durum) {
		Veri v = durum.veri();
		return v.qVurus;
	}

	/** R taşıması sürüyor mu. */
	public static boolean tasiyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.rHedef != null;
	}
}
