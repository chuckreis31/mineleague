package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.AtilmaEngeli;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Itme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Küçük Çekiç (Poppy esinli): boyundan büyük bir savaş çekici taşıyan, inatçı küçük demirci kız; sırtında yuvarlak bir kalkan.
 * <ul>
 *   <li>Pasif – Demir Elçi: sonraki vuruşu uzaktan kalkanını fırlatır (ek büyü); kalkan yere düşer, alırsan kalkan kazanırsın.
 *       Düşman şampiyon üstünden geçerse yok olur.</li>
 *   <li>1 – Çekiç Şoku: önündeki yeri döver; alan yavaşlatır ve 1 sn sonra patlar (iki vuruş, hedefin azami canına göre).</li>
 *   <li>2 – Sarsılmaz Duruş: pasif zırh/büyü direnci (can azken iki katı). Etkin: hız ve çevrende aura; auraya atılan düşman
 *       durur, havaya kalkar, hasar alır, yere bağlanır.</li>
 *   <li>3 – Kahramanca Hücum: hedefe atılır, onu önüne katıp taşırsın; duvara çarparsa sersemler ve tekrar hasar alır.</li>
 *   <li>4 – Hüküm Çekici: çekici yükler (4 sn'ye kadar), tekrar basınca vurursun: kısa basış havaya kaldırır, yüklü vuruş
 *       düşmanları çok uzağa savurur.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → kucuk_cekic}). Atılma kesme ortak {@link AtilmaEngeli}, duvara çivileme
 * ortak {@link Itme}, kanal {@link Kanal}. Fırlatılan kalkan ve Hüküm Çekici'nin dalgası rüzgar duvarına takılır.
 */
@KayitSirasi(41)
@StilAraligi(5500)
public class KucukCekic extends Champion {
	// Görsel stiller (5500-5599; çizimleri istemcide client/efekt/stil/KucukCekicEfektleri)
	// Küçük Çekiç (Parti 11)
	public static final int STIL_KC_DURUS_ISABET = 5501;   // Sarsılmaz Duruş atılmayı kesti: altın şimşek (patlama)
	public static final int STIL_KC_KALKAN_UCUS = 5502;    // Demir Elçi: dönen yuvarlak kalkan (mermi)
	public static final int STIL_KC_KALKAN_YERDE = 5503;   // yerde duran kalkan (yer)
	public static final int STIL_KC_KALKAN_AL = 5504;      // kalkanı aldı: altın halka (varlık)
	public static final int STIL_KC_ISABET = 5505;         // çekiç darbesi: altın kıvılcım (patlama)
	public static final int STIL_KC_SOK = 5506;            // Çekiç Şoku: yerde parlayan çatlak (ışın)
	public static final int STIL_KC_SOK_PATLAMA = 5507;    // Çekiç Şoku patlaması (ışın)
	public static final int STIL_KC_DURUS = 5508;          // Sarsılmaz Duruş aurası (varlık; boyut = yarıçap)
	public static final int STIL_KC_CIVI = 5509;           // Kahramanca Hücum duvara çarptı: büyük darbe (patlama)
	public static final int STIL_KC_HUKUM_YUK = 5510;      // Hüküm Çekici yükleniyor: çekiçte büyüyen ışık (varlık)
	public static final int STIL_KC_HUKUM_DALGA = 5511;    // Hüküm Çekici dalgası (mermi)

	private static final int SOK = 0, DURUS = 1, HUCUM = 2, HUKUM = 3;
	/** 3B model: Hüküm Çekici'nin bırakış savuruşu ve Demir Elçi'nin kalkan fırlatışı ({@code ModelAnimasyon.OZEL + n}; istemcide KucukCekicModeli). */
	public static final int ANIM_HUKUM = 0, ANIM_KALKAN = 1;
	/** 3B model görünüş bayrağı ({@link com.kuzencraft.sampiyonlar.champion.ModelBayraklari}): kalkan fırlatıldı, yerde (geri alınana dek sırttaki gizli). */
	public static final int BAYRAK_KALKAN = 0;

	public KucukCekic() {
		super("kucuk_cekic", "Poppy");
	}

	/** Etkin Sarsılmaz Duruş auraları (bütün Küçük Çekiçler; atılma kesme için). */
	static final class Aura {
		final ServerPlayer sahip;
		final PlayerState durum;
		final long bitis;
		final Set<LivingEntity> vurulan = new HashSet<>();

		Aura(ServerPlayer sahip, PlayerState durum, long bitis) {
			this.sahip = sahip;
			this.durum = durum;
			this.bitis = bitis;
		}
	}

	private static final List<Aura> AURALAR = new ArrayList<>();

	static {
		AtilmaEngeli.ENGELLER.add(atilan -> {
			if (AURALAR.isEmpty()) return false;
			AURALAR.removeIf(a -> !a.sahip.isAlive() || a.bitis <= a.sahip.level().getGameTime());
			for (Aura a : AURALAR) {
				if (a.sahip.level() != atilan.level() || !KitleKontrol.dusmanMi(a.sahip, atilan) || atilan instanceof Yapi) continue;
				double r = a.durum.blok(DURUS, "yaricap") + atilan.getBbWidth() / 2;
				if (Math.hypot(atilan.getX() - a.sahip.getX(), atilan.getZ() - a.sahip.getZ()) > r) continue;
				// Wiki Poppy: "It can only block a single dash per enemy per cast" (eskiden aura, vurduğu rakibin her atılmasını kesiyordu)
				if (a.vurulan.add(atilan)) {
					PlayerState d = a.durum;
					ServerLevel level = a.sahip.level();
					// Kitle kontrole bağışık (durdurulamaz) atılan hasarı alır ama durmaz: wiki Poppy "still trigger the aura and
					// take the damage"; kitle kontrolleri bağışıklığa takılır, AtilmaEngeli de durdurmaz
					boolean durmaz = com.kuzencraft.sampiyonlar.champion.Durdurulamaz.aktif(atilan);
					if (!durmaz) Hareket.hizVer(atilan, new Vec3(0, Math.min(atilan.getDeltaMovement().y, 0), 0));
					KitleKontrol.havayaKaldir(atilan, d.tick(DURUS, "hava"), 0.8);
					Hasar.yetenek(a.sahip, atilan, d.d(DURUS, "hasar") + d.d(DURUS, "apOrani") * d.ap(), Hasar.Tur.BUYU);
					AtilmaEngeli.yereBagla(atilan, d.tick(DURUS, "yereBagli"));
					KitleKontrol.yavaslat(atilan, d.tick(DURUS, "yereBagli"), d.d(DURUS, "yavas"));
					GorselEfekt.patlama(level, STIL_KC_DURUS_ISABET, atilan.position().add(0, atilan.getBbHeight() * 0.5, 0), 1.8, 12);
					level.playSound(null, atilan.getX(), atilan.getY(), atilan.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.2F, 1.4F);
					if (!durmaz) sonDurdurma = atilan.getId();
					return true;
				}
			}
			return false;
		});
	}

	static final class Veri {
		// Demir Elçi
		long pasifHazir;
		Vec3 kalkanYer;
		long kalkanInis, kalkanBitis;
		int kalkanGorsel = -1;
		// Çekiç Şoku
		int qKalan = -1;
		int qPatlama = -1;
		Vec3 qBas, qYon;
		int qGorsel = -1;
		// Sarsılmaz Duruş
		Aura aura;
		int wGorsel = -1;
		// Kahramanca Hücum
		boolean atiliyor;
		LivingEntity eHedef;
		Vec3 eYon;
		boolean tasiniyor;
		// Hüküm Çekici
		boolean rYukleniyor, rBirak;
		long rBas;
		int rGorsel = -1;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Çekiç Şoku", "Sarsılmaz Duruş", "Kahramanca Hücum", "Hüküm Çekici"};
	}

	@Override
	public String rol() {
		return "Tank · Savaşçı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Demir Elçi",
				"Sonraki vuruşun +350 menzilden kalkanını fırlatır: 20-199 ek büyü (16-6 sn'de bir). Kalkan hedefin yanına düşer; "
						+ "4 sn içinde alırsan 3 sn azami canının %11-21'i kadar kalkan. Düşman şampiyon üstünden geçerse kırılır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Önündeki yeri dövüp çatlatırsın (8 blok): hemen ve 1 sn sonra patlayınca iki kez 30-130 (+%75 bonus SG) (+hedefin azami "
						+ "canının %7-9'u) fiziksel. Çatlak %20-32 yavaşlatır. (8-4 sn)",
				"Pasif: %16 zırh ve büyü direnci (canın %40'ın altındayken %32). Etkin: 2 sn %40 hız ve çevrende aura: auraya atılan "
						+ "düşman durur, 0,5 sn havaya kalkar, 70-230 (+%70 YG) büyü alır, 2 sn atılamaz ve %25 yavaşlar. (20-12 sn)",
				"Nişangahtaki hedefe atılırsın: 40-120 (+%60 bonus SG) fiziksel; onu 7 blok önüne katıp taşırsın. Duvara çarparsa "
						+ "aynı hasarı tekrar alır ve 1,6-2 sn sersemler. (14-10 sn)",
				"Çekici 4 sn'ye kadar yüklersin (%15 yavaş), tekrar basınca vurursun. Kısa basış (yarım sn'den az): 9 blok, 100-200 "
						+ "(+%45 bonus SG), 1 sn havaya kaldırma. Yüklü: 15-21 blok, 200-400 (+%90 bonus SG); düşmanlar 60 bloğa kadar "
						+ "savrulur. Kanal kesilir ya da süre dolarsa 30 sn bekleme. (140-100 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case SOK -> Nisan.cizgi(lolBlok(SOK, "menzil"), lolBlok(SOK, "genislik"));
			case DURUS -> Nisan.cevre(lolBlok(DURUS, "yaricap"));
			case HUCUM -> Nisan.hedef(lolBlok(HUCUM, "menzil"));
			case HUKUM -> Nisan.cizgi(lolBlok(HUKUM, "menzil"), lolBlok(HUKUM, "genislik"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case SOK -> 8 * 20;
			case DURUS -> 20 * 20;
			case HUCUM -> 14 * 20;
			case HUKUM -> 140 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == HUKUM && v.rYukleniyor;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). E atılma. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == HUCUM;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case SOK -> sok(oyuncu, durum, v);
			case DURUS -> durus(oyuncu, durum, v);
			case HUCUM -> hucum(oyuncu, durum, v);
			case HUKUM -> hukum(oyuncu, durum, v);
			default -> false;
		};
	}

	private static double seviyeli(PlayerState durum, String anahtar) {
		var a = durum.statlar.veri.pasif.dizi(anahtar);
		return LolVeri.seviyeArasi(a.get(0).getAsDouble(), a.get(1).getAsDouble(), durum.statlar.seviye);
	}

	// --- Pasif: Demir Elçi ---------------------------------------------------------------------------------------------------

	private static int pasifBekleme(PlayerState durum) {
		var p = durum.statlar.veri.pasif;
		var b = p.dizi("bekleme");
		var e = p.dizi("seviyeler");
		int k = 0;
		for (int i = 0; i < e.size(); i++) if (durum.statlar.seviye >= e.get(i).getAsInt()) k = i;
		return (int) Math.round(b.get(Math.min(k, b.size() - 1)).getAsDouble() * 20);
	}

	private boolean pasifHazir(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return durum.statlar != null && oyuncu.level().getGameTime() >= v.pasifHazir;
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return pasifHazir(oyuncu, durum) && !(hedef instanceof Yapi) ? LolVeri.blok(durum.statlar.veri.pasif.d("ekMenzil")) : 0;
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return pasifHazir(oyuncu, durum) ? LolVeri.blok(durum.statlar.veri.pasif.d("ekMenzil")) : 0;
	}

	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return azamiEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (!pasifHazir(oyuncu, durum) || hedef instanceof Yapi) return;
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		var p = durum.statlar.veri.pasif;
		v.pasifHazir = simdi + pasifBekleme(durum);
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_KALKAN, 0);
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0);
		Vec3 son = hedef.getBoundingBox().getCenter();
		GorselEfekt.mermi(level, STIL_KC_KALKAN_UCUS, bas, son.subtract(bas), LolVeri.blok(p.d("hiz")) / 20, bas.distanceTo(son) + 1, 0.8, hedef);
		kalkanBitir(level, v);
		if (Mermi.engellendi(level, bas, son, oyuncu)) {
			// Rüzgar duvarı: hasar yok, kalkan Küçük Çekiç'in önüne düşer
			Vec3 yon = son.subtract(bas);
			kalkanDusur(oyuncu, durum, v, oyuncu.position().add(new Vec3(yon.x, 0, yon.z).normalize().scale(1.5)));
			return;
		}
		Hasar.procHasar(oyuncu, hedef, seviyeli(durum, "hasar"), Hasar.Tur.BUYU);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.5F, 1.3F);
		if (!hedef.isAlive()) {
			// Vuruş öldürdü: kalkan hemen geri döner
			kalkanAl(oyuncu, durum, v);
			return;
		}
		Vec3 geri = oyuncu.position().subtract(hedef.position());
		geri = new Vec3(geri.x, 0, geri.z);
		geri = geri.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : geri.normalize();
		Vec3 yan = new Vec3(-geri.z, 0, geri.x);
		kalkanDusur(oyuncu, durum, v, hedef.position().add(geri.scale(hedef.getBbWidth() / 2 + 1.2)).add(yan.scale(0.8)));
	}

	private void kalkanDusur(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 yer) {
		ServerLevel level = oyuncu.level();
		var p = durum.statlar.veri.pasif;
		Vec3 z = Hedefleme.zemineOturt(level, yer, 4);
		long simdi = level.getGameTime();
		int dus = (int) Math.round(p.d("dusmeSure") * 20);
		int yerde = (int) Math.round(p.d("yerdeSure") * 20);
		v.kalkanYer = z;
		v.kalkanInis = simdi + dus;
		v.kalkanBitis = v.kalkanInis + yerde;
		v.kalkanGorsel = GorselEfekt.yer(level, STIL_KC_KALKAN_YERDE, z, 0.6, dus + yerde);
	}

	private void kalkanAl(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		var p = durum.statlar.veri.pasif;
		kalkanBitir(level, v);
		Destek.kalkan(oyuncu, (float) (seviyeli(durum, "kalkanOrani") * oyuncu.getMaxHealth()), (int) Math.round(p.d("kalkanSure") * 20), "kc_pasif");
		GorselEfekt.varlik(level, STIL_KC_KALKAN_AL, oyuncu, 1, (int) Math.round(p.d("kalkanSure") * 20));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1.5F, 1.0F);
	}

	private static void kalkanBitir(ServerLevel level, Veri v) {
		if (v.kalkanGorsel >= 0 && v.kalkanYer != null) GorselEfekt.bitir(level, v.kalkanGorsel, v.kalkanYer);
		v.kalkanGorsel = -1;
		v.kalkanYer = null;
	}

	private void kalkanTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (simdi >= v.kalkanBitis) {
			kalkanBitir(level, v);
			return;
		}
		if (simdi < v.kalkanInis) return;
		if (Math.hypot(oyuncu.getX() - v.kalkanYer.x, oyuncu.getZ() - v.kalkanYer.z) <= 1.3 && Math.abs(oyuncu.getY() - v.kalkanYer.y) < 2) {
			kalkanAl(oyuncu, durum, v);
			return;
		}
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, v.kalkanYer, 0.9, 1.5)) {
			if (e instanceof ServerPlayer || e instanceof com.kuzencraft.sampiyonlar.champion.Kukla) {
				GorselEfekt.patlama(level, STIL_KC_ISABET, v.kalkanYer.add(0, 0.3, 0), 0.9, 8);
				level.playSound(null, v.kalkanYer.x, v.kalkanYer.y, v.kalkanYer.z, SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
				kalkanBitir(level, v);
				return;
			}
		}
	}

	// --- 1: Çekiç Şoku -------------------------------------------------------------------------------------------------------

	private boolean sok(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.qKalan >= 0 || v.qPatlama >= 0) return false;
		v.qYon = Hedefleme.duzBakis(oyuncu);
		v.qBas = oyuncu.position();
		v.qKalan = Math.max(0, (int) Math.round(durum.d(SOK, "gecikme") * 20));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	private void sokVurus(ServerPlayer oyuncu, PlayerState durum, Veri v, boolean ikinci) {
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(SOK, "menzil");
		double taban = durum.d(SOK, "hasar") + durum.d(SOK, "bonusAdOrani") * durum.bonusAd();
		for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, v.qBas.add(0, 0.9, 0), v.qYon, menzil, durum.blok(SOK, "genislik") / 2)) {
			if (e instanceof Yapi) continue;
			double y = durum.d(SOK, "canOrani") * Hasar.lolCan(e);
			if (!Katilim.sampiyonMu(e)) y = Math.min(y, durum.d(SOK, "canavarSiniri"));
			Hasar.yetenek(oyuncu, e, taban + y, Hasar.Tur.FIZIKSEL);
			GorselEfekt.patlama(level, STIL_KC_ISABET, e.position().add(0, 0.5, 0), 1.2, 8);
		}
		Vec3 son = v.qBas.add(v.qYon.scale(menzil));
		if (ikinci) {
			GorselEfekt.isin(level, STIL_KC_SOK_PATLAMA, v.qBas, son, durum.blok(SOK, "genislik"), 12);
			level.playSound(null, son.x, son.y, son.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0F, 1.3F);
		} else {
			int p = (int) Math.round(durum.d(SOK, "patlama") * 20);
			v.qGorsel = GorselEfekt.isin(level, STIL_KC_SOK, v.qBas, son, durum.blok(SOK, "genislik"), p + 2);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.2F, 0.8F);
		}
	}

	// --- 2: Sarsılmaz Duruş --------------------------------------------------------------------------------------------------

	private boolean durus(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		int sure = durum.tick(DURUS, "sure");
		if (v.aura != null) AURALAR.remove(v.aura);
		v.aura = new Aura(oyuncu, durum, simdi + sure);
		AURALAR.add(v.aura);
		if (durum.statlar != null) durum.statlar.geciciEkle("hareket", "kc_w", durum.d(DURUS, "hareket"), sure, simdi);
		v.wGorsel = GorselEfekt.varlik(level, STIL_KC_DURUS, oyuncu, durum.blok(DURUS, "yaricap"), sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	/** Pasif: toplam zırh/büyü direncinin %16'sı (can %40'ın altındayken %32). */
	private void durusPasifi(ServerPlayer oyuncu, PlayerState durum) {
		var st = durum.statlar;
		if (st == null) return;
		if (st.derece[DURUS] == 0) {
			st.kaliciAyarla("zirh", "kc_w_pasif", 0);
			st.kaliciAyarla("buyuDirenci", "kc_w_pasif", 0);
			return;
		}
		double oran = oyuncu.getHealth() < oyuncu.getMaxHealth() * durum.d(DURUS, "dusukCan") ? durum.d(DURUS, "direncDusuk") : durum.d(DURUS, "direnc");
		st.kaliciAyarla("zirh", "kc_w_pasif", 0);
		st.kaliciAyarla("buyuDirenci", "kc_w_pasif", 0);
		double z = st.zirh(), b = st.buyuDirenci();
		st.kaliciAyarla("zirh", "kc_w_pasif", z * oran);
		st.kaliciAyarla("buyuDirenci", "kc_w_pasif", b * oran);
	}

	// --- 3: Kahramanca Hücum -------------------------------------------------------------------------------------------------

	private boolean hucum(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.atiliyor || v.tasiniyor) return false;
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(HUCUM, "menzil") + 1.2);
		if (hedef == null || hedef instanceof Yapi) return false;
		ServerLevel level = oyuncu.level();
		double hiz = durum.blok(HUCUM, "hiz") / 20;
		v.atiliyor = true;
		v.eHedef = hedef;
		Hareket.atil(oyuncu, hedef, hiz, (int) Math.ceil(durum.blok(HUCUM, "menzil") / hiz) + 8, x -> {
			v.atiliyor = false;
			tasi(oyuncu, durum, v, hedef);
		}, konum -> {});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.PLAYERS, 1.5F, 1.4F);
		return true;
	}

	private void tasi(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		if (!hedef.isAlive()) return;
		ServerLevel level = oyuncu.level();
		double h = durum.d(HUCUM, "hasar") + durum.d(HUCUM, "bonusAdOrani") * durum.bonusAd();
		Hasar.yetenek(oyuncu, hedef, h, Hasar.Tur.FIZIKSEL);
		Vec3 yon = hedef.position().subtract(oyuncu.position());
		yon = new Vec3(yon.x, 0, yon.z);
		yon = yon.lengthSqr() < 1.0E-4 ? Hedefleme.duzBakis(oyuncu) : yon.normalize();
		v.eYon = yon;
		v.eHedef = hedef;
		v.tasiniyor = true;
		double mesafe = durum.blok(HUCUM, "itme");
		double hiz = durum.blok(HUCUM, "hiz") / 20;
		GorselEfekt.patlama(level, STIL_KC_ISABET, hedef.position().add(0, 0.8, 0), 1.3, 8);
		if (KitleKontrol.bagisikMi(hedef)) {
			v.tasiniyor = false;
			return;
		}
		Itme.it(oyuncu, hedef, yon, mesafe, hiz, 0, null, x -> v.tasiniyor = false);
		// Küçük Çekiç de hedefin arkasından gelir
		Hareket.atil(oyuncu, oyuncu.position().add(yon.scale(Math.max(0, mesafe - 1.0))), hiz, (int) Math.ceil(mesafe / hiz) + 6, null, null);
	}

	private void tasimaTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity e = v.eHedef;
		if (e == null || !e.isAlive()) {
			v.tasiniyor = false;
			return;
		}
		ServerLevel level = oyuncu.level();
		Vec3 on = e.position().add(v.eYon.scale(e.getBbWidth() / 2 + 0.3));
		boolean duvar = Hedefleme.kati(level, on.add(0, 0.5, 0)) || Hedefleme.kati(level, on.add(0, 1.2, 0));
		if (duvar) {
			v.tasiniyor = false;
			Hareket.durdur(e);
			Hareket.durdur(oyuncu);
			double h = durum.d(HUCUM, "hasar") + durum.d(HUCUM, "bonusAdOrani") * durum.bonusAd();
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
			KitleKontrol.sersemlet(e, durum.tick(HUCUM, "sersem"));
			sonCivileme = e.getId();
			GorselEfekt.patlama(level, STIL_KC_CIVI, e.position().add(0, e.getBbHeight() * 0.5, 0).add(v.eYon.scale(0.4)), 2.0, 14);
			level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.8F, 0.8F);
			return;
		}
		if (!Hareket.atiliyorMu(e)) v.tasiniyor = false;
	}

	// --- 4: Hüküm Çekici -----------------------------------------------------------------------------------------------------

	private boolean hukum(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.rYukleniyor) {
			v.rBirak = true;
			Kanal.kes(oyuncu);
			return false;
		}
		v.rYukleniyor = true;
		v.rBirak = false;
		v.rBas = level.getGameTime();
		int kanal = durum.tick(HUKUM, "kanal");
		KitleKontrol.kendiYavaslat(oyuncu, kanal + 2, durum.d(HUKUM, "yavas"));
		v.rGorsel = GorselEfekt.varlik(level, STIL_KC_HUKUM_YUK, oyuncu, 1, kanal + 2);
		Kanal.baslat(oyuncu, kanal, false, null, () -> hukumBitti(oyuncu, durum, v, false), () -> hukumBitti(oyuncu, durum, v, v.rBirak));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	private void hukumBitti(ServerPlayer oyuncu, PlayerState durum, Veri v, boolean vur) {
		if (!v.rYukleniyor) return;
		v.rYukleniyor = false;
		ServerLevel level = oyuncu.level();
		KitleKontrol.yavaslamaKaldir(oyuncu);
		if (v.rGorsel >= 0) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		v.rGorsel = -1;
		if (!vur) {
			com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.dur(oyuncu, HUKUM); // 3B model: yükleme klibi biter
			int b = durum.tick(HUKUM, "kesilmeBekleme");
			durum.sayaclar[HUKUM] = b;
			durum.maksSayaclar[HUKUM] = b;
			return;
		}
		double sn = (level.getGameTime() - v.rBas) / 20.0;
		boolean yuklu = sn >= durum.d(HUKUM, "yukEsik");
		double t = (sn - durum.d(HUKUM, "yukEsik")) / Math.max(0.01, durum.d(HUKUM, "kanal") - durum.d(HUKUM, "yukEsik"));
		double menzil = yuklu ? durum.blok(HUKUM, "menzilEnAz") + (durum.blok(HUKUM, "menzil") - durum.blok(HUKUM, "menzilEnAz")) * Math.max(0, Math.min(1, t))
				: durum.blok(HUKUM, "kisaMenzil");
		double h = yuklu ? durum.d(HUKUM, "hasar") + durum.d(HUKUM, "bonusAdOrani") * durum.bonusAd()
				: durum.d(HUKUM, "kisaHasar") + durum.d(HUKUM, "kisaBonusAd") * durum.bonusAd();
		Vec3 yon = Hedefleme.duzBakis(oyuncu);
		Vec3 bas = oyuncu.position().add(0, 0.9, 0).add(yon.scale(0.5));
		double itme = durum.blok(HUKUM, "itme");
		sonHukum = new double[] {sn, h, yuklu ? 1 : 0, menzil};
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_HUKUM, 0);
		Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(HUKUM, "hiz") / 20, menzil)
				.genislik(durum.blok(HUKUM, "genislik") / 2)
				.maksIsabet(64)
				.gorsel(STIL_KC_HUKUM_DALGA, yuklu ? 1.4F : 1.0F)
				.isabet((e, m) -> {
					if (e instanceof Yapi) return;
					Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
					GorselEfekt.patlama(level, STIL_KC_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.5, 10);
					if (!yuklu) {
						KitleKontrol.havayaKaldir(e, durum.tick(HUKUM, "hava"), 1.4);
					} else if (!KitleKontrol.bagisikMi(e)) {
						double hiz = 1.6;
						int ucus = (int) Math.ceil(itme / hiz) + 6;
						Dokunulmazlik.ver(e, ucus);
						Itme.it(oyuncu, e, yon, itme, hiz, 0, null, x -> Dokunulmazlik.kaldir(x));
					}
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 2.0F, 0.5F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		durusPasifi(oyuncu, durum);
		if (v.kalkanYer != null) kalkanTick(oyuncu, durum, v);
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(oyuncu, BAYRAK_KALKAN, v.kalkanYer != null);
		if (v.qKalan >= 0 && v.qKalan-- == 0) {
			sokVurus(oyuncu, durum, v, false);
			v.qPatlama = (int) Math.round(durum.d(SOK, "patlama") * 20);
		}
		if (v.qPatlama >= 0) {
			// Çatlak yavaşlatır (+%0,8 / 100 bonus can)
			double oran = durum.d(SOK, "yavas") + durum.d(SOK, "yavasBonusCan") * durum.statlar.bonusCan() / 100;
			for (LivingEntity e : Hedefleme.cizgidekiDusmanlar(oyuncu, v.qBas.add(0, 0.9, 0), v.qYon, durum.blok(SOK, "menzil"), durum.blok(SOK, "genislik") / 2)) {
				if (!(e instanceof Yapi)) KitleKontrol.yavaslat(e, 3, oran);
			}
			if (v.qPatlama-- == 0) {
				if (v.qGorsel >= 0) GorselEfekt.bitir(level, v.qGorsel, v.qBas);
				v.qGorsel = -1;
				sokVurus(oyuncu, durum, v, true);
			}
		}
		if (v.aura != null && v.aura.bitis <= level.getGameTime()) {
			AURALAR.remove(v.aura);
			v.aura = null;
		}
		if (v.atiliyor && !Hareket.atiliyorMu(oyuncu)) v.atiliyor = false;
		if (v.tasiniyor) tasimaTick(oyuncu, durum, v);
		if (v.rYukleniyor && !Kanal.aktif(oyuncu)) hukumBitti(oyuncu, durum, v, false);
		// Bot tuşa bir kez basar: 1 sn yükleyip kendisi vurur (yoksa kanal süresi dolup boşa giderdi)
		if (v.rYukleniyor && com.kuzencraft.sampiyonlar.mac.Botlar.botMu(oyuncu) && level.getGameTime() - v.rBas >= 20) {
			v.rBirak = true;
			Kanal.kes(oyuncu);
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		if (Kanal.aktif(oyuncu)) Kanal.kes(oyuncu);
		v.rYukleniyor = false;
		kalkanBitir(level, v);
		if (v.aura != null) AURALAR.remove(v.aura);
		v.aura = null;
		v.qKalan = v.qPatlama = -1;
		if (durum.statlar != null) {
			durum.statlar.kaliciAyarla("zirh", "kc_w_pasif", 0);
			durum.statlar.kaliciAyarla("buyuDirenci", "kc_w_pasif", 0);
		}
	}

	@Override
	public void macTemizligi(List<ServerPlayer> oyuncular) {
		AURALAR.clear();
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		return new int[4];
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	private static int sonDurdurma = -1, sonCivileme = -1;
	private static double[] sonHukum = new double[4];

	public static int sonDurdurma() {
		return sonDurdurma;
	}

	public static int sonCivileme() {
		return sonCivileme;
	}

	/** {yük sn, hasar, yüklü mü (1/0), menzil} */
	public static double[] sonHukum() {
		return sonHukum;
	}

	public static Vec3 kalkanYeri(PlayerState durum) {
		Veri v = durum.veri();
		return v.kalkanYer;
	}

	public static boolean pasifHazirMi(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return durum.statlar != null && oyuncu.level().getGameTime() >= v.pasifHazir;
	}

	/** Pasif yuvasının beklemesi (Ar-Ge 23 A17): {kalan, toplam} tick. */
	@Override
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null || !(durum.veri instanceof Veri v)) return PASIF_BEKLEMESIZ;
		return kalanBekleme(v.pasifHazir, oyuncu.level().getGameTime(), pasifBekleme(durum));
	}
}
