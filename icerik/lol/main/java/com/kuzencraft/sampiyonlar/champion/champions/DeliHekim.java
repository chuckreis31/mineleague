package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.CanBedeli;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KaliciYuk;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.KkSavma;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Deli Hekim (Dr. Mundo esinli): solgun zeytin tenli, dev cüsseli, tek camı büyük gözlüklü, kendi ilaçlarını kendine deneyen kaçık bir sokak hekimi; elinde
 * paslı bir kemik testeresi, sırtında yeşil iksir tüpleri. Manası yoktur: yetenekleri candan ödenir (ortak
 * {@link CanBedeli}, json {@code "kaynak": "CAN"}).
 * <ul>
 *   <li>Pasif – Bildiğini Okur: belirli aralıkla bir sonraki sersemletmeyi/köklemeyi/havaya kaldırmayı savuşturur (ortak
 *       {@link KkSavma}); bunun bedeli mevcut canının %4'ü ve yere bir iksir kabı düşer. Kabı alırsa iyileşir ve bekleme
 *       kısalır; rakip şampiyon basarsa kırılır. Ayrıca azami canına göre can yeniler.</li>
 *   <li>1 – Mikroplu Testere: testere fırlatır; vurduğu ilk düşman mevcut canına göre hasar alır ve yavaşlar. İsabet bedeli geri verir.</li>
 *   <li>2 – Kalp Şoku: 3 sn çevresini elektrikle çarpar, bu sürede aldığı hasarın çoğu gri can olur; patlayınca gri canın
 *       yarısını (şampiyon vurursa tamamını) iyileşir.</li>
 *   <li>3 – Künt Darbe: pasif olarak azami canına göre SG; etkin: sonraki vuruşu eksik canına göre ek hasar verir.</li>
 *   <li>4 – Azami Doz: azami canı ve hareket hızı artar, 10 sn boyunca hızla can yeniler.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → deli_hekim}).
 */
@KayitSirasi(44)
@StilAraligi(5800)
public class DeliHekim extends Champion {
	// Görsel stiller (5800-5899; çizimleri istemcide client/efekt/stil/DeliHekimEfektleri)
	public static final int STIL_DH_TESTERE = 5801;     // Mikroplu Testere: dönen paslı testere, yeşil iz (mermi)
	public static final int STIL_DH_ISABET = 5802;      // testere isabeti: yeşil zehir sıçraması (patlama)
	public static final int STIL_DH_SOK = 5803;         // Kalp Şoku: çevrede dönen yeşil-mavi şimşek halkası (varlık; boyut = yarıçap)
	public static final int STIL_DH_SOK_PATLAMA = 5804; // Kalp Şoku patlaması: elektrik şok dalgası (patlama, boyut = yarıçap)
	public static final int STIL_DH_DARBE_HAZIR = 5805; // Künt Darbe hazır: elde parlayan iri kemik sopa (varlık)
	public static final int STIL_DH_DARBE = 5806;       // Künt Darbe isabeti: kemik çatırtısı (patlama)
	public static final int STIL_DH_DOZ = 5807;         // Azami Doz: yeşil iksir buharı + kalp nabzı (varlık)
	public static final int STIL_DH_KAP = 5808;         // pasif: yerde yeşil iksir kabı (yer)
	/** 3B model özel klibi ({@code ModelAnimasyon.OZEL + n}; istemcide DeliHekimModeli): güçlenen vuruşun ağır indirmesi. */
	public static final int ANIM_DARBE = 0;
	public static final int STIL_DH_SAVMA = 5809;       // pasif savuşturma: kırılan zincir halkası (patlama)

	private static final int TESTERE = 0, SOK = 1, DARBE = 2, DOZ = 3;

	public DeliHekim() {
		super("deli_hekim", "Dr. Mundo");
		KkSavma.ekle(this::savustur);
	}

	static final class Veri {
		/** Pasif bekleme (tick; 0 = hazır). */
		int kapBekleme;
		Vec3 kap;
		int kapKalan, kapGorsel;
		int wKalan, wGecen, wGorsel;
		double gri;
		int eKalan, eGorsel;
		int rKalan, rGorsel;
		double rSaniyelik;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Mikroplu Testere", "Kalp Şoku", "Künt Darbe", "Azami Doz"};
	}

	@Override
	public String rol() {
		return "Tank · Dövüşçü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Bildiğini Okur",
				"Manan yok, yeteneklerin candan ödenir. 60-15 sn'de bir sonraki sersemletme/kökleme/havaya kaldırmaya aldırmazsın: "
						+ "mevcut canının %4'ünü kaybedersin, yere iksir kabı düşer. Kabı alırsan azami canının %4'ü iyileşir, bekleme "
						+ "15 sn kısalır; rakip şampiyon basarsa kırılır. 5 sn'de azami canının %0,4-2,3'ünü yenilersin."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"50-90 can: testere fırlatırsın; ilk düşman mevcut canının %20-30'u (en az 80-280) büyü alır, 2 sn %40 yavaşlar. "
						+ "İsabette bedelin yarısı, şampiyon/canavara tamamı geri gelir. (4 sn)",
				"Mevcut canının %8'i: 3 sn çevrene 0,25 sn'de bir 5-20 büyü; aldığın hasarın %80-95'i gri can olur (0,75 sn sonra "
						+ "%25). Tekrar bas ya da süre bitsin: 20-80 (+bonus canının %7'si) büyü, gri canın %50'si (şampiyon vurduysan "
						+ "%100) iyileşir. (17-15 sn)",
				"Pasif: azami canının %2-3,2'si kadar SG. 10-70 can: sonraki vuruşun eksik canına göre +5-45 ile +7-63 (+bonus "
						+ "canının %5-7'si) fiziksel vurur; minyon ve canavara %40 fazla. (9-6 sn)",
				"10 sn: eksik canının %15-25'i kadar azami can kazanırsın, %15-35 hızlanırsın ve azami canının %20-60'ını yenilersin. "
						+ "3. derecede yakındaki her rakip şampiyon için +%5. (120 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case TESTERE -> Nisan.cizgi(lolBlok(TESTERE, "menzil"), lolBlok(TESTERE, "genislik"));
			case SOK -> Nisan.cevre(lolBlok(SOK, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case TESTERE -> 4 * 20;
			case SOK -> 17 * 20;
			case DARBE -> 9 * 20;
			case DOZ -> 120 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case TESTERE -> testere(oyuncu, durum);
			case SOK -> sok(oyuncu, durum, v);
			case DARBE -> darbe(oyuncu, durum, v);
			case DOZ -> doz(oyuncu, durum, v);
			default -> false;
		};
	}

	/** Mevcut can (LoL ölçeğinde). */
	static double lolMevcutCan(LivingEntity e) {
		return Hasar.lolOlcekli(e) ? e.getHealth() : e.getHealth() * Hasar.VANILLA_OLCEK;
	}

	// --- Pasif: Bildiğini Okur -----------------------------------------------------------------------------------------------

	private int pasifBekleme(Statlar st) {
		var p = st.veri.pasif;
		return (int) Math.round(LolVeri.seviyeArasi(p.d("bekleme", 1), p.d("bekleme", 2), st.seviye) * 20);
	}

	/** {@link KkSavma}: hareketsizleştirme geldiğinde pasif hazırsa savuştur. */
	private boolean savustur(LivingEntity hedef, Entity kaynak) {
		if (!(hedef instanceof ServerPlayer p)) return false;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || d.statlar == null || !p.isAlive()) return false;
		Veri v = d.veri();
		if (v.kapBekleme > 0) return false;
		var ps = d.statlar.veri.pasif;
		v.kapBekleme = pasifBekleme(d.statlar);
		p.setHealth((float) Math.max(1, p.getHealth() * (1 - ps.d("canOrani"))));
		ServerLevel level = p.level();
		// Kap kaynağa doğru (bilinmiyorsa bakış yönünde) 525 birim öteye düşer
		Vec3 yon = kaynak != null ? kaynak.position().subtract(p.position()) : p.getLookAngle();
		yon = new Vec3(yon.x, 0, yon.z);
		yon = yon.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : yon.normalize();
		Vec3 hedefNokta = p.position().add(yon.scale(LolVeri.blok(ps.d("menzil"))));
		Vec3 zemin = Hedefleme.zemin(level, hedefNokta, 3, 6);
		if (v.kapGorsel > 0) GorselEfekt.bitir(level, v.kapGorsel, v.kap == null ? p.position() : v.kap);
		v.kap = zemin == null ? hedefNokta : zemin;
		v.kapKalan = (int) Math.round(ps.d("kapSure") * 20);
		v.kapGorsel = GorselEfekt.yer(level, STIL_DH_KAP, v.kap, 0.6, v.kapKalan);
		GorselEfekt.patlama(level, STIL_DH_SAVMA, p.position().add(0, p.getBbHeight() * 0.5, 0), 1.6, 10);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.2F, 0.7F);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 0.5F);
		return true;
	}

	private void kapTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		var ps = durum.statlar.veri.pasif;
		boolean bitti = --v.kapKalan <= 0;
		if (!bitti && oyuncu.position().distanceTo(v.kap) < 1.3) {
			Destek.iyilestir(oyuncu, (float) (oyuncu.getMaxHealth() * ps.d("kapIyilesme")));
			v.kapBekleme = Math.max(0, v.kapBekleme - (int) Math.round(ps.d("kapBekleme") * 20));
			level.playSound(null, v.kap.x, v.kap.y, v.kap.z, SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
			bitti = true;
		} else if (!bitti) {
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, v.kap, 1.0, 2)) {
				if (Katilim.sampiyonMu(e)) { // rakip şampiyon basarsa kırılır
					level.playSound(null, v.kap.x, v.kap.y, v.kap.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 1.2F);
					level.sendParticles(ParticleTypes.ITEM_SLIME, v.kap.x, v.kap.y + 0.3, v.kap.z, 10, 0.3, 0.2, 0.3, 0.05);
					bitti = true;
					break;
				}
			}
		}
		if (bitti) {
			GorselEfekt.bitir(level, v.kapGorsel, v.kap);
			v.kap = null;
			v.kapGorsel = 0;
		}
	}

	// --- 1: Mikroplu Testere -------------------------------------------------------------------------------------------------

	private boolean testere(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.4, 0).add(bakis.scale(0.6));
		double bedel = durum.d(TESTERE, "canBedeli");
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(TESTERE, "hiz") / 20, durum.blok(TESTERE, "menzil"))
				.maksIsabet(1)
				.genislik(durum.blok(TESTERE, "genislik") / 2)
				.gorsel(STIL_DH_TESTERE, 0.7F)
				.isabet((h, m) -> {
					boolean canavar = com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.canavarMi(h);
					double miktar = Math.max(durum.d(TESTERE, "enAz"), durum.d(TESTERE, "oran") * lolMevcutCan(h));
					if (canavar) miktar = Math.min(miktar, durum.d(TESTERE, "canavarTavan"));
					AbilityManager.ekHasar(oyuncu, h, miktar, Hasar.Tur.BUYU);
					if (h.isAlive()) KitleKontrol.yavaslat(h, durum.tick(TESTERE, "yavasSure"), durum.d(TESTERE, "yavas"));
					// İsabet: bedelin %50'si, şampiyon/canavara %100'ü geri
					boolean tam = Katilim.sampiyonMu(h) || canavar;
					CanBedeli.iadeEt(oyuncu, bedel * durum.d(TESTERE, tam ? "iadeSampiyon" : "iade"));
					GorselEfekt.patlama(level, STIL_DH_ISABET, h.getBoundingBox().getCenter(), 1.3, 9);
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 0.6F);
				})
				.bitince(p -> GorselEfekt.patlama(level, STIL_DH_ISABET, p, 0.6, 6)));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.7F);
		return true;
	}

	// --- 2: Kalp Şoku --------------------------------------------------------------------------------------------------------

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == SOK && durum.<Veri>veri().wKalan > 0;
	}

	private boolean sok(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.wKalan > 0) {
			// İkinci basış: 0,5 sn geçtiyse hemen patlat
			if (v.wGecen >= durum.tick(SOK, "tekrar")) sokPatla(oyuncu, durum, v);
			return false;
		}
		v.wKalan = durum.tick(SOK, "sure");
		v.wGecen = 0;
		v.gri = 0;
		v.wGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_DH_SOK, oyuncu, durum.blok(SOK, "yaricap"), v.wKalan);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.8F);
		return true;
	}

	/** Kalp Şoku sürerken aldığı hasarın bir kısmı gri can olur. */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(hedef instanceof ServerPlayer p) || hasar <= 0) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || d.statlar == null) return;
		Veri v = d.veri();
		if (v.wKalan <= 0) return;
		var y = d.statlar.veri.yetenek(SOK);
		double oran = v.wGecen < Math.round(y.d("depolamaSure") * 20)
				? LolVeri.seviyeArasi(y.d("depolama", 1), y.d("depolama", 2), d.statlar.seviye)
				: y.d("depolamaGec");
		v.gri += hasar * oran;
	}

	private void sokTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.wGecen++;
		int aralik = Math.max(1, durum.tick(SOK, "aralik"));
		if (v.wGecen % aralik == 0) {
			for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), durum.blok(SOK, "yaricap") + 0.3, 2.5)) {
				AbilityManager.ekHasar(oyuncu, h, durum.d(SOK, "tikHasar"), Hasar.Tur.BUYU);
			}
		}
		if (--v.wKalan <= 0) sokPatla(oyuncu, durum, v);
	}

	private void sokPatla(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		v.wKalan = 0;
		if (v.wGorsel > 0) GorselEfekt.bitir(level, v.wGorsel, oyuncu.position());
		v.wGorsel = 0;
		double bonusCan = durum.statlar == null ? 0 : durum.statlar.bonusCan();
		double hasar = durum.d(SOK, "patlamaHasar") + bonusCan * durum.d(SOK, "bonusCanOrani");
		boolean buyuk = false;
		for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), durum.blok(SOK, "yaricap") + 0.3, 2.5)) {
			if (Katilim.sampiyonMu(h) || KaliciYuk.buyukBirim(h) && com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.canavarMi(h)) buyuk = true;
			AbilityManager.ekHasar(oyuncu, h, hasar, Hasar.Tur.BUYU);
		}
		double iyilesme = v.gri * durum.d(SOK, buyuk ? "iyilesmeSampiyon" : "iyilesme");
		if (iyilesme > 0) Destek.iyilestir(oyuncu, (float) iyilesme);
		v.gri = 0;
		GorselEfekt.patlama(level, STIL_DH_SOK_PATLAMA, oyuncu.position().add(0, 1.0, 0), durum.blok(SOK, "yaricap"), 10);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6F, 1.6F);
	}

	// --- 3: Künt Darbe -------------------------------------------------------------------------------------------------------

	private boolean darbe(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.eKalan = durum.tick(DARBE, "sure");
		if (durum.statlar != null) durum.statlar.sonrakiSaldiri = 0; // saldırı sayacı sıfırlanır
		ServerLevel level = oyuncu.level();
		if (v.eGorsel > 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		v.eGorsel = GorselEfekt.varlik(level, STIL_DH_DARBE_HAZIR, oyuncu, 1, v.eKalan);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1.0F, 0.5F);
		return true;
	}

	/** Künt Darbe ek hasarı: eksik cana göre en az ile en çok arası (doğrusal), minyon/canavara ×1,4. */
	static double darbeHasari(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		double bonusCan = durum.statlar == null ? 0 : durum.statlar.bonusCan();
		double enAz = durum.d(DARBE, "enAz") + bonusCan * durum.d(DARBE, "enAzBonusCan");
		double enCok = durum.d(DARBE, "enCok") + bonusCan * durum.d(DARBE, "enCokBonusCan");
		double eksik = Math.max(0, Math.min(1, 1 - oyuncu.getHealth() / oyuncu.getMaxHealth()));
		double h = enAz + (enCok - enAz) * eksik;
		if (!Katilim.sampiyonMu(hedef)) h *= durum.d(DARBE, "birimCarpani");
		return h;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (v.eKalan <= 0) return;
		v.eKalan = 0;
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_DARBE, 0); // 3B model: güçlenen vuruş
		ServerLevel level = oyuncu.level();
		if (v.eGorsel > 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		v.eGorsel = 0;
		if (hedef.isAlive() && !(hedef instanceof Yapi)) Hasar.procHasar(oyuncu, hedef, darbeHasari(oyuncu, durum, hedef), Hasar.Tur.FIZIKSEL);
		GorselEfekt.patlama(level, STIL_DH_DARBE, hedef.position().add(0, hedef.getBbHeight() * 0.55, 0), 1.5, 9);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1.0F, 0.8F);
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
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return durum.<Veri>veri().eKalan > 0 ? LolVeri.blok(durum.d(DARBE, "ekMenzil")) : 0;
	}

	// --- 4: Azami Doz --------------------------------------------------------------------------------------------------------

	private boolean doz(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(DOZ, "sure");
		// 3. derece: yakındaki her rakip şampiyon için +%5 can ve yenilenme
		double ek = 0;
		if (durum.d(DOZ, "sampiyonBasina") > 0) {
			int n = 0;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), durum.blok(DOZ, "aramaMenzil"), 6)) {
				if (Katilim.sampiyonMu(e)) n++;
			}
			ek = n * durum.d(DOZ, "sampiyonBasina");
		}
		double eksik = oyuncu.getMaxHealth() - oyuncu.getHealth();
		Destek.azamiCanEkle(oyuncu, eksik * (durum.d(DOZ, "canArtisi") + ek), sure, "deli_hekim_r");
		if (durum.statlar != null) durum.statlar.geciciEkle("hareket", "deli_hekim_r_hiz", durum.d(DOZ, "hareket"), sure, level.getGameTime());
		v.rKalan = sure;
		// Toplam yenilenme azami canın %20-60'ı, 0,5 sn'de bir eşit parçalar (azami can artışından sonra hesaplanır: tick'te)
		v.rSaniyelik = durum.d(DOZ, "yenilenme") + ek;
		if (v.rGorsel > 0) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		v.rGorsel = GorselEfekt.varlik(level, STIL_DH_DOZ, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 1.4F, 0.6F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 0.6F, 1.4F);
		return true;
	}

	private void dozTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		int aralik = Math.max(1, durum.tick(DOZ, "aralik"));
		int sure = Math.max(1, durum.tick(DOZ, "sure"));
		if (v.rKalan % aralik == 0) {
			// rSaniyelik = toplam oran; parça sayısı = süre / aralık
			Destek.iyilestir(oyuncu, (float) (oyuncu.getMaxHealth() * v.rSaniyelik * aralik / sure), false);
		}
		if (--v.rKalan <= 0) v.rGorsel = 0;
	}

	// --- tick, HUD -----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		Statlar st = durum.statlar;
		if (st != null) {
			var ps = st.veri.pasif;
			// Pasif yenilenme: 5 sn'de azami canın %0,4-2,3'ü (canYenileme 5 sn'lik)
			st.kaliciAyarla("canYenilemeDuz", "deli_hekim_pasif",
					st.maxCan() * LolVeri.seviyeArasi(ps.d("yenilenme", 1), ps.d("yenilenme", 2), st.seviye));
			// Künt Darbe pasifi: azami canın %2-3,2'si SG (yetenek öğrenildiyse)
			st.kaliciAyarla("ad", "deli_hekim_e", st.derece[DARBE] > 0 ? st.maxCan() * durum.d(DARBE, "adOrani") : 0);
		}
		if (v.kapBekleme > 0) v.kapBekleme--;
		if (v.kap != null && st != null) kapTick(oyuncu, durum, v);
		if (v.wKalan > 0) sokTick(oyuncu, durum, v);
		if (v.eKalan > 0 && --v.eKalan == 0 && v.eGorsel > 0) {
			GorselEfekt.bitir(oyuncu.level(), v.eGorsel, oyuncu.position());
			v.eGorsel = 0;
		}
		if (v.rKalan > 0) dozTick(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState d = AbilityManager.durumVarsa(oyuncu, this);
		if (d == null) return;
		Veri v = d.veri();
		if (v.kapGorsel > 0 && v.kap != null) GorselEfekt.bitir(oyuncu.level(), v.kapGorsel, v.kap);
	}

	/** HUD yükü: pasif kalan bekleme (sn; 0 = hazır). */
	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		return (durum.<Veri>veri().kapBekleme + 19) / 20;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk <= 0 ? com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.deli_hekim_hazir")
				: com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.deli_hekim", yuk);
	}

	/** Yük = kalan bekleme saniyesi: pasif yuvası onu zaten saat gölgesi + geri sayımla gösterir ({@link #pasifBeklemesi}); sağ alta ikinci kez yazılmaz. */
	@Override
	public int pasifYuku(int yuk) {
		return 0;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, v.wKalan, v.eKalan, v.rKalan};
	}

	// --- Testler -------------------------------------------------------------------------------------------------------------

	public static int pasifBeklemesi(PlayerState durum) {
		return durum.<Veri>veri().kapBekleme;
	}

	@Override
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		return durum.statlar == null ? PASIF_BEKLEMESIZ : new int[] {pasifBeklemesi(durum), pasifBekleme(durum.statlar)};
	}

	public static Vec3 kap(PlayerState durum) {
		return durum.<Veri>veri().kap;
	}

	public static double gri(PlayerState durum) {
		return durum.<Veri>veri().gri;
	}
}
