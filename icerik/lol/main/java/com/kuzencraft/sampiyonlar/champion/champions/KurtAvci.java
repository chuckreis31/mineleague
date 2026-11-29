package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KanKokusu;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Kurt Avcı (Kurt Avcı esinli): kan kokusunu alan, ısırdıkça iyileşen, avını yere çivileyen orman avcısı.
 * <ul>
 *   <li>Z – Canavarın Çenesi: hedefe atılıp ısırır: en yüksek canının %6-10'u + %120 SG + %100 YG büyü; verdiği hasarın
 *       %25-75'i kadar iyileşir. İsabet etkilerini uygular. Basılı tutulursa 0,5 sn hedefe yapışır, sonra arkasına atlar.</li>
 *   <li>X – Kan Avı: pasif: canı %50'nin altındaki düşmana %70-110 saldırı hızı; düşük canlı düşman şampiyonların kokusunu
 *       alırsın, onlara doğru koşarken %35-65 hareket hızı (%25'in altındakilere iki katı). Etkin: en yakın düşman şampiyonu
 *       8 sn av olarak işaretler (canı ne olursa olsun kokusunu alırsın); kimse yoksa bekleme %30 kısalır.</li>
 *   <li>C – İlkel Uluma: 2,75 sn %35-55 hasar azaltma; tekrar basınca (ya da süre bitince) uluyup çevredekileri 1 sn korkutursun.</li>
 *   <li>V – Sonsuz Baskı: hareket hızının 2,5 katı uzağa sıçrarsın; yolda ilk düşman şampiyonu 1,5 sn bastırırsın (hareket,
 *       saldırı, yetenek yok; arınma kaldırmaz): 175-525 (+%167 bonus SG) büyü, 6 vuruşta; verdiğin hasar kadar iyileşirsin.</li>
 *   <li>Pasif – Sonsuz Açlık: normal vuruşlar 6-60,76 (+%15 bonus SG, +%10 YG) ek büyü hasarı verir. Canın %50'nin altındaysa bu
 *       hasarın %100'ü, %25'in altındaysa %250'si kadar iyileşirsin.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → kurt_avci}).
 */
@KayitSirasi(17)
@StilAraligi(1700)
public class KurtAvci extends Champion {
	// Görsel stiller (1700-1799; çizimleri istemcide client/efekt/stil/KurtAvciEfektleri)
	// Kurt Avcı (Kurt Avcı esinli; kan kızılı, kurt grisi)
	public static final int STIL_KA_ISIRIK = 1701;      // Canavarın Çenesi: kapanan kızıl çene hilalleri (patlama)
	public static final int STIL_KA_KAN_IZI = 1702;     // yerdeki kan izi lekesi (yer)
	public static final int STIL_KA_AV = 1703;          // Kan Avı ile işaretli hedef: başında kızıl göz halkası (varlık)
	public static final int STIL_KA_ULUMA = 1704;       // İlkel Uluma: gövdede gri-mavi koruma halkaları (varlık)
	public static final int STIL_KA_DALGA = 1705;       // uluma dalgası: genişleyen gri ses halkaları (patlama)
	public static final int STIL_KA_SICRAMA = 1706;     // Sonsuz Baskı sıçrama izi (ışın)
	public static final int STIL_KA_BASTIRMA = 1707;    // bastırılan hedef: üstünde kızıl pençe izleri + yerde halka (varlık)
	public static final int STIL_KA_PENCE = 1708;       // pençe kesiği (patlama)

	private static final int CENE = 0, AV = 1, ULUMA = 2, BASKI = 3;
	/** 3B model özel klipleri ({@code ModelAnimasyon.OZEL + n}; istemcide KurtAvciModeli): bastırma, uluma. */
	private static final int ANIM_BASKI = 0, ANIM_ULUMA = 1;

	public KurtAvci() {
		super("kurt_avci", "Kurt Avcı");
	}

	static final class Veri {
		// Q: atılma sürüyor
		LivingEntity qHedef;
		int qKalan;
		// Q basılı tutuluyor mu (LoL "tut": ısırdıktan sonra hedefe yapışıp arkasına atlar)
		boolean qBasili;
		LivingEntity qTutHedef;
		int qTutKalan;
		Vec3 qTutFark;
		// W: av işareti
		LivingEntity wHedef;
		int wKalan, wGorsel;
		boolean wBulunamadi;
		Vec3 sonKonum;
		Vec3 hareket = Vec3.ZERO;
		int izSayac;
		// W hızı için son hasar alma anı (oyun tick'i) ve önceki hurtTime (yeni darbeyi ayırt etmek için)
		long sonHasar = Long.MIN_VALUE / 2;
		int oncekiHurt;
		// E
		int eKalan, eTekrar, eGorsel;
		// R
		LivingEntity rHedef;
		int rKalan, rVurus, rSayac, rGorsel;
		boolean rSicriyor;
		Vec3 rBas;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Kemiren Atılış", "Kızıl İz", "Tüy Kabartan Uluma", "Yere Seren Sıçrayış"};
	}

	@Override
	public String rol() {
		return "Dövüşçü · Ormancı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Vahşi İştah",
				"Normal vuruşların 6-60,76 (+%15 bonus SG, +%10 YG) ek büyü hasarı verir. Canın %50'nin altındaysa bu hasarın %100'ü, "
						+ "%25'in altındaysa %250'si kadar iyileşirsin."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Hedefe atılıp ısırırsın: en yüksek canının %6-10'u (+%120 SG, +%100 YG) büyü; verdiğin hasarın %25-75'i kadar iyileşirsin. "
						+ "İsabet etkilerini uygular. Basılı tutarsan 0,5 sn hedefe yapışıp arkasına atlarsın. (8-6 sn)",
				"Pasif: canı %50'nin altındaki düşmana %70-110 saldırı hızı. Düşük canlı düşman şampiyonlara koşarken %35-65 hareket hızı "
						+ "(%25'in altındakilere iki katı). Etkin: en yakın düşman şampiyonu 8 sn av olarak işaretlersin. (80-40 sn)",
				"2,75 sn boyunca %35-55 daha az hasar alırsın. Tekrar bas (ya da süre bitsin): uluyup 6,7 bloktaki düşmanları 1 sn "
						+ "korkutursun. (15-11 sn)",
				"Hareket hızının 2,5 katı kadar ileri sıçrarsın; çarptığın ilk düşman şampiyonu 1,5 sn bastırırsın: 175-525 (+%167 bonus SG) "
						+ "büyü, verdiğin hasar kadar iyileşirsin. (110-70 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case CENE -> Nisan.hedef(lolBlok(CENE, "menzil"));
			case ULUMA -> Nisan.cevre(lolBlok(ULUMA, "yaricap"));
			case BASKI -> {
				var v = lol();
				yield Nisan.yon(v == null ? 15 : LolVeri.blok(Math.max(v.yetenek(BASKI).d("mcEnAz"), v.sayi("hareketHizi") * v.yetenek(BASKI).d("hizCarpani")))).duvarAsan();
			}
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case CENE -> 6 * 20;
			case AV -> 40 * 20;
			case ULUMA -> 11 * 20;
			case BASKI -> 70 * 20;
			default -> 0;
		};
	}

	@Override
	public int bekleme(int slot, PlayerState durum) {
		int b = super.bekleme(slot, durum);
		Veri v = durum.veri();
		if (slot == AV && v.wBulunamadi) {
			v.wBulunamadi = false;
			b = (int) Math.round(b * (1 - durum.d(AV, "bulunamazsaAzalma")));
		}
		return b;
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == ULUMA && v.eKalan > 0 && v.eTekrar == 0;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). R sıçrama. Q değil: wiki Kurt Avcı "Jaws of the Beast's channel cannot be initiated while grounded or rooted. Kurt Avcı can only use the normal cast.". */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == BASKI;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (v.rHedef != null) return false; // bastırırken kanal
		return switch (slot) {
			case CENE -> cene(oyuncu, durum, v);
			case AV -> av(oyuncu, durum, v);
			case ULUMA -> uluma(oyuncu, durum, v);
			case BASKI -> baski(oyuncu, durum, v);
			default -> false;
		};
	}

	/** Kızgın kurt hırlaması (26.x: kurt sesleri değişkene göre). */
	private static net.minecraft.sounds.SoundEvent hirlama() {
		return SoundEvents.WOLF_SOUNDS.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.ANGRY).adultSounds().growlSound().value();
	}

	/** Uluma: vanilla'da kurt uluması yok; derin bir kükreme. */
	private static net.minecraft.sounds.SoundEvent uluma() {
		return SoundEvents.RAVAGER_ROAR;
	}

	/** Verilen (Minecraft canı) kaybı LoL canına çevirir. */
	private static double lol(LivingEntity hedef, float kayip) {
		return Hasar.lolOlcekli(hedef) ? kayip : kayip * Hasar.VANILLA_OLCEK;
	}

	// --- Pasif: Sonsuz Açlık ---------------------------------------------------------------------------------------

	/** İsabet: ek büyü hasarı, düşük candaysan iyileşme. */
	private void aclik(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		if (durum.statlar == null || !hedef.isAlive()) return;
		var p = durum.statlar.veri.pasif;
		double hasar = LolVeri.buyumeArasi(p.d("hasar", 1), p.d("hasar", 2), durum.statlar.seviye)
				+ durum.bonusAd() * p.d("bonusAdOrani") + durum.ap() * p.d("apOrani");
		float kayip = Hasar.procHasar(oyuncu, hedef, hasar, Hasar.Tur.BUYU);
		double can = KanKokusu.canOrani(oyuncu);
		if (kayip > 0 && can < p.d("esik")) {
			double oran = can < p.d("esikCok") ? p.d("iyilesmeCok") : p.d("iyilesme");
			Destek.iyilestir(oyuncu, (float) (lol(hedef, kayip) * oran));
		}
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		aclik(oyuncu, durum, hedef);
	}

	// --- Z: Canavarın Çenesi -----------------------------------------------------------------------------------------

	private boolean cene(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(CENE, "menzil");
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, menzil + 1);
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.hedef_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 0)));
			return false;
		}
		v.qHedef = hedef;
		// İstemci tuşu bırakınca tusBirakildi (Champion.tutulabilir). Wiki Kurt Avcı: "Jaws of the Beast's channel cannot be
		// initiated while grounded or rooted. Kurt Avcı can only use the normal cast." → köklü/yere bağlıyken basılı tutma yok
		v.qBasili = com.kuzencraft.sampiyonlar.champion.AtilmaEngeli.hareketEngeli(oyuncu) == null;
		v.qKalan = durum.tick(CENE, "atilmaSure") + 2; // +2 tick: varış payı (MC)
		if (oyuncu.distanceTo(hedef) <= 2.2) { // dibindeyse atılmadan ısır (MC yakın dövüş payı)
			isir(oyuncu, durum, v);
		} else {
			// LoL: atılma süresi mesafeyle ölçeklenir, en uzak menzilde atilmaSure → sabit hız = menzil / atilmaSure
			// (0,8 blok/tick: Minecraft'ta en düşük atılma hızı)
			double hiz = Math.max(0.8, menzil / Math.max(1, durum.tick(CENE, "atilmaSure")));
			// Normal basış köklüyken de çalışır (wiki Kurt Avcı: "Kurt Avcı can only use the normal cast"): emniyet kapısı dışında
			com.kuzencraft.sampiyonlar.champion.AtilmaEngeli.kokeRagmen(
					() -> Hareket.atil(oyuncu, hedef, hiz, v.qKalan, k -> isir(oyuncu, durum, v), p -> {}));
		}
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), hirlama(), SoundSource.PLAYERS, 1.0F, 0.8F);
		return true;
	}

	private void isir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity h = v.qHedef;
		v.qHedef = null;
		v.qKalan = 0;
		if (h == null || !h.isAlive() || !KitleKontrol.dusmanMi(oyuncu, h)) return;
		double enYuksek = lol(h, h.getMaxHealth());
		double yuzdeKismi = durum.d(CENE, "canYuzde") * enYuksek;
		if (com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.canavarMi(h)) yuzdeKismi = Math.min(yuzdeKismi, durum.d(CENE, "canavarSiniri"));
		double hasar = yuzdeKismi + durum.ad() * durum.d(CENE, "adOrani") + durum.ap() * durum.d(CENE, "apOrani");
		float kayip = Hasar.yetenek(oyuncu, h, hasar, Hasar.Tur.BUYU);
		if (kayip > 0) Destek.iyilestir(oyuncu, (float) (lol(h, kayip) * durum.d(CENE, "iyilesme")));
		if (h.isAlive()) {
			aclik(oyuncu, durum, h); // isabet etkileri
			EsyaPasifleri.isabetEtkileri(oyuncu, h, true);
		}
		// Basılı tut: 0,5 sn hedefe yapışıp onunla gider, sonra arkasına (saldırı menzilinin kenarına) atlar
		if (v.qBasili && h.isAlive() && !KitleKontrol.kokluMu(oyuncu)) {
			v.qTutHedef = h;
			v.qTutKalan = Math.max(1, durum.tick(CENE, "tutma"));
			v.qTutFark = oyuncu.position().subtract(h.position());
		}
		v.qBasili = false;
		GorselEfekt.patlama(oyuncu.level(), STIL_KA_ISIRIK, h.position().add(0, h.getBbHeight() * 0.6, 0), 1.3, 8);
		oyuncu.level().playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.WOLF_SHAKE, SoundSource.PLAYERS, 1.0F, 0.6F);
		oyuncu.level().playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 0.8F);
	}

	@Override
	public boolean tutulabilir(int slot) {
		return slot == CENE;
	}

	@Override
	public void tusBirakildi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		v.qBasili = false; // ısırıştan önce bırakıldıysa yalnız ısırır (yapışma başladıysa sürer)
	}

	/** Q tutma: hedefle birlikte gider, süre bitince hedefin arkasına atlar. */
	private void tutmaTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity h = v.qTutHedef;
		if (h == null) return;
		if (!h.isAlive() || h.isRemoved() || !oyuncu.isAlive()) {
			v.qTutHedef = null;
			return;
		}
		if (--v.qTutKalan > 0) {
			Vec3 yer = h.position().add(v.qTutFark);
			Hareket.yerlestir(oyuncu, yer);
			oyuncu.resetFallDistance();
			return;
		}
		v.qTutHedef = null;
		Vec3 yon = h.position().subtract(oyuncu.position());
		yon = new Vec3(yon.x, 0, yon.z);
		if (yon.lengthSqr() < 1e-4) yon = new Vec3(oyuncu.getLookAngle().x, 0, oyuncu.getLookAngle().z);
		yon = yon.normalize();
		double menzil = durum.statlar != null ? durum.statlar.menzilBlok() : com.kuzencraft.sampiyonlar.stat.LolVeri.blok(125);
		Vec3 arka = h.position().add(yon.scale(menzil + h.getBbWidth() / 2));
		double hiz = Math.max(0.8, durum.blok(CENE, "menzil") / Math.max(1, durum.tick(CENE, "atilmaSure")));
		Hareket.atilDuvarAsar(oyuncu, arka, hiz, (int) Math.ceil(oyuncu.position().distanceTo(arka) / hiz) + 3, null, null); // birime atılma duvar aşar
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WOLF_SHAKE, SoundSource.PLAYERS, 0.8F, 1.2F);
	}

	// --- X: Kan Avı ----------------------------------------------------------------------------------------------------

	/** Saldırı hızı: canı %50'nin (çok: %25) altındaki hedefe vururken. */
	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		if (durum.statlar != null && durum.statlar.derece[AV] > 0) {
			double can = KanKokusu.canOrani(hedef);
			if (can < durum.d(AV, "esik")) {
				double as = durum.d(AV, "saldiriHizi") * (can < durum.d(AV, "esikCok") ? durum.d(AV, "carpanCok") : 1);
				durum.statlar.geciciEkle("saldiriHizi", "ka_w", as, durum.tick(AV, "saldiriHiziSure"), oyuncu.level().getGameTime());
			}
		}
		return true;
	}

	private boolean av(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double r = durum.blok(AV, "yaricap");
		LivingEntity hedef = KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 32).stream()
				.filter(Katilim::sampiyonMu)
				.min(Comparator.comparingDouble(e -> e.distanceToSqr(oyuncu)))
				.orElse(null);
		ServerLevel level = oyuncu.level();
		GorselEfekt.patlama(level, STIL_KA_DALGA, oyuncu.position().add(0, 1, 0), 3, 14);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), uluma(), SoundSource.PLAYERS, 0.8F, 1.2F);
		if (hedef == null) {
			v.wBulunamadi = true;
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.kurt_avci.kan_avi_yok", Math.round(durum.d(AV, "bulunamazsaAzalma") * 100)));
			return true;
		}
		if (v.wGorsel > 0 && v.wHedef != null) GorselEfekt.bitir(level, v.wGorsel, v.wHedef.position());
		v.wHedef = hedef;
		v.wKalan = durum.tick(AV, "isaretSure");
		v.wGorsel = GorselEfekt.varlik(level, STIL_KA_AV, hedef, 1, v.wKalan);
		return true;
	}

	/** Kan kokusu: düşük canlı (ya da avlanan) düşmana doğru koşarken hız; arkalarında kan izi. */
	private void kanKokusu(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return;
		if (v.wKalan > 0 && --v.wKalan == 0 || v.wHedef != null && !v.wHedef.isAlive()) {
			if (v.wGorsel > 0 && v.wHedef != null) GorselEfekt.bitir(oyuncu.level(), v.wGorsel, v.wHedef.position());
			v.wHedef = null;
			v.wKalan = 0;
			v.wGorsel = 0;
		}
		// Savaş: hasar aldığın an (hurtTime yeniden dolunca) kaydedilir
		long zaman = oyuncu.level().getGameTime();
		if (oyuncu.hurtTime > v.oncekiHurt) v.sonHasar = zaman;
		v.oncekiHurt = oyuncu.hurtTime;
		if (oyuncu.tickCount % 5 != 0) return;
		Vec3 simdi = oyuncu.position();
		v.hareket = v.sonKonum == null ? Vec3.ZERO : simdi.subtract(v.sonKonum);
		v.sonKonum = simdi;
		double oran = 0;
		if (durum.statlar.derece[AV] > 0) {
			List<LivingEntity> av = KanKokusu.dusukCanlilar(oyuncu, durum.blok(AV, "yaricap"), durum.d(AV, "esik"));
			if (v.wHedef != null && !av.contains(v.wHedef)) av.add(0, v.wHedef);
			// Savaşa girince (hasar alınca) hız savasSure boyunca yok, sonra yenidenKurulma sn'de doğrusal geri gelir
			long savasSonrasi = zaman - v.sonHasar - durum.tick(AV, "savasSure");
			double kurulma = savasSonrasi < 0 ? 0 : Math.min(1, savasSonrasi / Math.max(1.0, durum.tick(AV, "yenidenKurulma")));
			for (LivingEntity e : av) {
				// 0,25 blok / 5 tick: "hedefe doğru ilerliyor" sayılacak en az hareket (MC payı)
				if (kurulma <= 0 || !KanKokusu.yoneliyor(simdi, v.hareket, e.position(), 0.25)) continue;
				double o = durum.d(AV, "hareket") * (KanKokusu.canOrani(e) < durum.d(AV, "esikCok") ? durum.d(AV, "carpanCok") : 1);
				oran = Math.max(oran, o * kurulma);
			}
			// Kan izi: düşük canlı şampiyonun ardında
			if (++v.izSayac % 2 == 0) {
				for (LivingEntity e : av) {
					if (e.distanceToSqr(oyuncu) < 64 * 64) GorselEfekt.yer(oyuncu.level(), STIL_KA_KAN_IZI, e.position(), 0.6, 60);
				}
			}
		}
		durum.statlar.kaliciAyarla("hareket", "ka_w", oran);
	}

	/** Testler için: Kan Avı hız bonusu. */
	public static double kanAviHizi(PlayerState durum) {
		return durum.statlar == null ? 0 : durum.statlar.bonus("hareket");
	}

	// --- C: İlkel Uluma -------------------------------------------------------------------------------------------------

	private boolean uluma(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.eKalan > 0) {
			if (v.eTekrar == 0) korkut(oyuncu, durum, v);
			return false;
		}
		v.eKalan = durum.tick(ULUMA, "sure");
		v.eTekrar = durum.tick(ULUMA, "tekrarBekleme");
		if (durum.statlar != null) {
			durum.statlar.geciciEkle("hasarAzaltma", "ka_e", durum.d(ULUMA, "azaltma"), v.eKalan, oyuncu.level().getGameTime());
		}
		v.eGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_KA_ULUMA, oyuncu, 1, v.eKalan);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), hirlama(), SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	private void korkut(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		v.eKalan = 0;
		v.eTekrar = 0;
		if (durum.statlar != null) durum.statlar.geciciKaldir("ka_e");
		if (v.eGorsel > 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		v.eGorsel = 0;
		double r = durum.blok(ULUMA, "yaricap");
		int sure = durum.tick(ULUMA, "korku");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			KitleKontrol.korkut(e, oyuncu, sure);
			KitleKontrol.yavaslat(e, sure, durum.d(ULUMA, "yavas"));
		}
		GorselEfekt.patlama(level, STIL_KA_DALGA, oyuncu.position().add(0, 1, 0), r, 12);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), uluma(), SoundSource.PLAYERS, 1.2F, 0.8F);
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_ULUMA, 0); // 3B model: başını göğe kaldırıp ulur
	}

	// --- V: Sonsuz Baskı ------------------------------------------------------------------------------------------------

	private boolean baski(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double hh = durum.statlar == null ? lol().sayi("hareketHizi") : durum.statlar.hareketHizi();
		double menzil = LolVeri.blok(Math.max(durum.d(BASKI, "mcEnAz"), hh * durum.d(BASKI, "hizCarpani")));
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
		if (duz.lengthSqr() < 1.0E-4) duz = new Vec3(0, 0, 1);
		duz = duz.normalize();
		Vec3 bas = oyuncu.position();
		Vec3 son = Hedefleme.isinSonu(oyuncu, bas.add(0, 0.6, 0), duz, menzil);
		Vec3 varis = new Vec3(son.x, bas.y, son.z);
		double hiz = 1.4; // sıçrama hızı (blok/tick); wiki'de sabit hız verilmiyor, Minecraft uyarlaması
		v.rSicriyor = true;
		v.rBas = bas;
		double carpisma = durum.blok(BASKI, "carpismaYaricap");
		// Başlarken dibindeki hedefe de çarpar
		if (!carp(oyuncu, durum, v, bas, carpisma)) {
			// LoL: Sonsuz Baskı duvarın ardına sıçrar; aşılabilir duvar yoksa eski ışın sonu
			boolean asar = com.kuzencraft.sampiyonlar.champion.DuvarAsimi.hesapla(oyuncu.level(), oyuncu, bas, duz, menzil).asar();
			Hareket.atilDuvarAsar(oyuncu, asar ? bas.add(duz.scale(menzil)) : varis, hiz, (int) Math.ceil(menzil / hiz) + 6, k -> v.rSicriyor = false, p -> {
				if (v.rSicriyor) carp(oyuncu, durum, v, p, carpisma);
			});
		}
		GorselEfekt.isin(oyuncu.level(), STIL_KA_SICRAMA, bas.add(0, 0.8, 0), varis.add(0, 0.8, 0), 0.8, 10);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), uluma(), SoundSource.PLAYERS, 1.0F, 1.0F);
		return true;
	}

	/** Sıçrama yolunda düşman şampiyon ara; varsa yakala. */
	private boolean carp(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 p, double yaricap) {
		LivingEntity hedef = KitleKontrol.alandakiDusmanlar(oyuncu, p, yaricap + 1, 2.5).stream()
				.filter(e -> Katilim.sampiyonMu(e) && Math.hypot(e.getX() - p.x, e.getZ() - p.z) <= yaricap + e.getBbWidth() / 2)
				.min(Comparator.comparingDouble(e -> e.distanceToSqr(p)))
				.orElse(null);
		if (hedef == null) return false;
		v.rSicriyor = false;
		Hareket.durdur(oyuncu);
		Hareket.hizVer(oyuncu, Vec3.ZERO);
		int sure = durum.tick(BASKI, "sure");
		KitleKontrol.bastir(hedef, sure);
		v.rHedef = hedef;
		v.rKalan = sure;
		v.rVurus = 0;
		v.rSayac = 0;
		v.rGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_KA_BASTIRMA, hedef, 1, sure);
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_BASKI, sure); // 3B model: bastırma boyunca pençe yağmuru
		oyuncu.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), hirlama(), SoundSource.PLAYERS, 1.2F, 0.5F);
		return true;
	}

	private void baskiTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity h = v.rHedef;
		// 6 blok: hedef bir şekilde koparsa kanalı kes (MC güvenlik payı; LoL'de bastırılan hedef kımıldamaz)
		if (!h.isAlive() || h.level() != oyuncu.level() || KitleKontrol.sersemMi(oyuncu) || oyuncu.distanceTo(h) > 6) {
			baskiBitir(oyuncu, v);
			return;
		}
		// Kanal: Kurt Avcı da yerinde durur
		Hareket.hizVer(oyuncu, new Vec3(0, Math.min(0, oyuncu.getDeltaMovement().y), 0));
		int sure = Math.max(1, durum.tick(BASKI, "sure"));
		int vurus = (int) durum.d(BASKI, "vurus");
		int aralik = Math.max(1, sure / vurus);
		v.rSayac++;
		if (v.rSayac % aralik == 0 && v.rVurus < vurus) {
			// LoL: 1., 3., 5. vuruşlar (isabetSayisi kadar) isabet etkilerini uygular ve isabetAgirlik kat (2/9) hasar verir,
			// diğerleri 1/9
			int isabetSayisi = Math.max(1, Math.min(vurus, (int) durum.d(BASKI, "isabetSayisi")));
			int adim = Math.max(1, vurus / isabetSayisi);
			boolean isabetli = v.rVurus % adim == 0 && v.rVurus / adim < isabetSayisi;
			double agir = durum.d(BASKI, "isabetAgirlik");
			double payda = isabetSayisi * agir + (vurus - isabetSayisi);
			double toplam = durum.d(BASKI, "hasar") + durum.bonusAd() * durum.d(BASKI, "bonusAdOrani");
			float kayip = Hasar.yetenek(oyuncu, h, toplam * (isabetli ? agir : 1) / payda, Hasar.Tur.BUYU);
			if (kayip > 0) Destek.iyilestir(oyuncu, (float) (lol(h, kayip) * durum.d(BASKI, "iyilesme")));
			if (isabetli && h.isAlive()) {
				aclik(oyuncu, durum, h);
				EsyaPasifleri.isabetEtkileri(oyuncu, h, true);
			}
			v.rVurus++;
			GorselEfekt.patlama(oyuncu.level(), STIL_KA_PENCE, h.position().add(0, h.getBbHeight() * 0.6, 0), 1.1, 5);
			oyuncu.level().playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 0.7F);
		}
		if (--v.rKalan <= 0 || v.rVurus >= vurus) baskiBitir(oyuncu, v);
	}

	private void baskiBitir(ServerPlayer oyuncu, Veri v) {
		if (v.rHedef != null) {
			KitleKontrol.bastirmaKaldir(v.rHedef);
			if (v.rGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.rGorsel, v.rHedef.position());
		}
		v.rHedef = null;
		v.rKalan = 0;
		v.rGorsel = 0;
		ModelAnimasyon.dur(oyuncu, ModelAnimasyon.OZEL + ANIM_BASKI); // 3B model: hedef erken düştüyse pençe yağmuru kesilir
	}

	// --- Tick ------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.qKalan > 0 && --v.qKalan == 0 && v.qHedef != null) {
			// Atılma süresi bitti ama varılamadı: yakınsa yine de ısır
			if (oyuncu.distanceTo(v.qHedef) <= durum.blok(CENE, "menzil") + 1.5) isir(oyuncu, durum, v);
			else v.qHedef = null;
		}
		tutmaTick(oyuncu, durum, v);
		kanKokusu(oyuncu, durum, v);
		if (v.eTekrar > 0) v.eTekrar--;
		if (v.eKalan > 0 && --v.eKalan == 0) korkut(oyuncu, durum, v); // süre bitince kendiliğinden ulur
		if (v.rHedef != null) baskiTick(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum != null && durum.statlar != null) {
			durum.statlar.kaliciAyarla("hareket", "ka_w", 0);
			durum.statlar.geciciKaldir("ka_e");
			durum.statlar.geciciKaldir("ka_w");
		}
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		// Z: atılma ve yapışma (yapışma sürseydi dirilen Kurt Avcı hedefin yanına taşınırdı)
		v.qHedef = null;
		v.qKalan = 0;
		v.qBasili = false;
		v.qTutHedef = null;
		v.qTutKalan = 0;
		// X: av işareti ve kan kokusu hızı (ölüm yerinden üsse olan fark "hareket" sayılmasın)
		if (v.wGorsel > 0 && v.wHedef != null) GorselEfekt.bitir(oyuncu.level(), v.wGorsel, v.wHedef.position());
		v.wHedef = null;
		v.wKalan = 0;
		v.wGorsel = 0;
		v.sonKonum = null;
		v.hareket = Vec3.ZERO;
		// C: hasar azaltma biter, ulumaz (korkutma yok)
		v.eKalan = 0;
		v.eTekrar = 0;
		if (v.eGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.eGorsel, oyuncu.position());
		v.eGorsel = 0;
		// V: sıçrama ve bastırma (hedef serbest kalır)
		v.rSicriyor = false;
		baskiBitir(oyuncu, v);
		if (durum.statlar != null) {
			durum.statlar.kaliciAyarla("hareket", "ka_w", 0);
			durum.statlar.geciciKaldir("ka_e");
		}
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, v.wKalan, v.eKalan, v.rKalan};
	}

	/** Testler için: bastırılan hedef (yoksa null). */
	public static LivingEntity bastirilan(PlayerState durum) {
		Veri v = durum.veri();
		return v.rHedef;
	}

	/** Testler için: Kan Avı ile işaretli hedef. */
	public static LivingEntity avlanan(PlayerState durum) {
		Veri v = durum.veri();
		return v.wHedef;
	}

	/** Testler için: İlkel Uluma sürüyor mu. */
	public static boolean uluyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.eKalan > 0;
	}
}
