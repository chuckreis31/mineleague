package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.OlumErtele;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ağıt Hortlağı (Ağıt Hortlağı esinli): ölümü bir şarkıya, savaşı bir cenaze törenine çeviren yaşayan ölü ozan.
 * <ul>
 *   <li>Pasif – Ölüme Meydan Okuma: ölümcül hasar alınca 7 sn hortlak olur ({@link OlumErtele}): hedef alınamaz, hasar
 *       almaz, kitle kontrole bağışık, yürüyemez ve saldıramaz, ama yeteneklerini bedelsiz kullanır. Sonra ölür.</li>
 *   <li>1 – Çorak Toprak: nişan noktası kısa gecikmeyle patlar; yalnız bir birim vurursa iki kat hasar.</li>
 *   <li>2 – Acı Duvarı: bakışa dik bir ruh duvarı; değen düşman 5 sn yavaşlar (azalarak) ve büyü direnci %25 düşer.</li>
 *   <li>3 – Kirletme: aç/kapa aura; saniyede mana yakar, çevreye sürekli büyü hasarı. Birim öldürünce mana kazanır.</li>
 *   <li>4 – Ağıt: 3 sn kanal; bitince haritadaki bütün rakip şampiyonlar (görülmeyenler dahil) büyü hasarı alır.</li>
 * </ul>
 */
@KayitSirasi(34)
@StilAraligi(14200)
public class AgitHortlagi extends Champion implements OlumErtele.Erteleyen {
	// Görsel stiller (14200-14299; çizimleri istemcide client/efekt/stil/AgitHortlagiEfektleri)
	public static final int STIL_AH_UYARI = 14201;       // Çorak Toprak uyarısı: yerde mor-yeşil kafatası halkası (yer)
	public static final int STIL_AH_PATLAMA = 14202;     // Çorak Toprak patlaması: yerden fışkıran yeşil ruh alevi (patlama, boyut = yarıçap)
	public static final int STIL_AH_PATLAMA_TEK = 14203; // tek hedef (iki kat): daha parlak, mor çekirdekli patlama (patlama)
	public static final int STIL_AH_DUVAR = 14204;       // Acı Duvarı: yerden yükselen soluk yeşil ruh perdesi (ışın: a→b zemin, genişlik = yükseklik)
	public static final int STIL_AH_AURA = 14205;        // Kirletme: ayakta dönen yeşil-mor çürüme halkası (varlık, boyut = yarıçap)
	public static final int STIL_AH_AGIT = 14206;        // Ağıt uyarısı: rakibin üstünde inen kara-yeşil nota halkası (varlık)
	public static final int STIL_AH_AGIT_VURUS = 14207;  // Ağıt isabeti: gökten inen yeşil ruh sütunu (patlama)
	public static final int STIL_AH_HORTLAK = 14208;     // hortlak: gövdede yeşil alev, soluk ruh kabuğu (varlık)
	public static final int STIL_AH_KANAL = 14209;       // Ağıt kanalı: ayakta yükselen notalar, yeşil halka (varlık)

	private static final int CORAK = 0, DUVAR = 1, KIRLETME = 2, AGIT = 3;

	/**
	 * 3B model görünüş bayrağı ({@link com.kuzencraft.sampiyonlar.champion.ModelBayraklari}): hortlak (pasif) süresince
	 * kukuletanın üstünde ve omuzlarda yeşil ruh alevi belirir (istemcide AgitHortlagiModeli).
	 */
	public static final int BAYRAK_HORTLAK = 0;

	public AgitHortlagi() {
		super("agit_hortlagi", "Ağıt Hortlağı");
	}

	static final class Patlama {
		final Vec3 yer;
		int kalan;

		Patlama(Vec3 yer, int kalan) {
			this.yer = yer;
			this.kalan = kalan;
		}
	}

	static final class Duvar {
		final Vec3 a, b;
		final double kalinlik;
		final Set<Integer> degenler = new HashSet<>();
		int kalan;

		Duvar(Vec3 a, Vec3 b, double kalinlik, int kalan) {
			this.a = a;
			this.b = b;
			this.kalinlik = kalinlik;
			this.kalan = kalan;
		}

		/** Varlık duvara değiyor mu (yatay; varlığın yarı genişliği dahil)? */
		boolean degiyor(LivingEntity e) {
			double ax = b.x - a.x, az = b.z - a.z;
			double uz2 = ax * ax + az * az;
			double t = uz2 < 1.0E-6 ? 0 : ((e.getX() - a.x) * ax + (e.getZ() - a.z) * az) / uz2;
			t = Math.max(0, Math.min(1, t));
			double px = a.x + ax * t, pz = a.z + az * t;
			return Math.hypot(e.getX() - px, e.getZ() - pz) <= kalinlik / 2 + e.getBbWidth() / 2
					&& e.getY() < Math.max(a.y, b.y) + 3 && e.getY() + e.getBbHeight() > Math.min(a.y, b.y) - 1;
		}
	}

	static final class Veri {
		final List<Patlama> patlamalar = new ArrayList<>();
		final List<Duvar> duvarlar = new ArrayList<>();
		boolean kirletme;
		int kirletmeSayac, kirletmeGorsel;
		boolean hortlakGorseli;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Yas Patlaması", "Ağlayan Perde", "Mezar Uğultusu", "Cenaze Korosu"};
	}

	@Override
	public String rol() {
		return "Büyücü · Ozan";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Yarım Kalan Dize",
				"Ölünce 7 sn hortlak olarak kalırsın: hedef alınamaz, hasar almaz ve kitle kontrolden etkilenmezsin; yürüyemez ve "
						+ "saldıramazsın ama yeteneklerin bedelsizdir (Cenaze Korosu yalnız ilk 4 sn'de, Mezar Uğultusu kapanmaz). Sonra ölürsün."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Nişan noktası kısa bir gecikmeyle patlar: 40-116 (+%35 YG) büyü. Yalnız bir birim vurursa iki kat: 80-232 (+%70 YG). (1 sn)",
				"Nişan noktasında bakışına dik bir ruh duvarı (14-21 blok, 5 sn): değen düşman 5 sn %40-80 yavaşlar (azalarak) ve "
						+ "büyü direnci %25 düşer. (15 sn)",
				"Aç/kapa: çevrendeki (10 blok) düşmanlar saniyede 30-110 (+%20 YG) büyü alır; saniyede 30-78 mana yakar. Bir birim "
						+ "öldürünce 10-50 mana kazanırsın. (0,5 sn)",
				"3 sn şarkı söylersin (kanal, yerinde): bitince haritadaki bütün rakip şampiyonlar, görmediklerin dahil, 200-500 "
						+ "(+%70 YG) büyü hasarı alır. Sersemletme ve susturma keser. (200-160 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case CORAK -> Nisan.alan(lolBlok(CORAK, "menzil"), lolBlok(CORAK, "yaricap"));
			case DUVAR -> Nisan.duvar(lolBlok(DUVAR, "menzil"), lolBlok(DUVAR, "uzunluk"));
			case KIRLETME -> Nisan.cevre(lolBlok(KIRLETME, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case CORAK -> 20;
			case DUVAR -> 15 * 20;
			case KIRLETME -> 10;
			case AGIT -> 200 * 20;
			default -> 0;
		};
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		int[] s = new int[4];
		if (v.kirletme) s[KIRLETME] = 20;
		return s;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case CORAK -> corak(oyuncu, durum, v);
			case DUVAR -> duvar(oyuncu, durum, v);
			case KIRLETME -> kirletme(oyuncu, durum, v);
			case AGIT -> agit(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Ölüme Meydan Okuma ---------------------------------------------------------------------------------------

	@Override
	public int olumuErtele(ServerPlayer oyuncu, PlayerState durum, DamageSource kaynak) {
		if (durum.statlar == null) return 0;
		Veri v = durum.veri();
		int sure = (int) Math.round(durum.statlar.veri.pasif.d("sure") * 20);
		ServerLevel level = oyuncu.level();
		GorselEfekt.varlik(level, STIL_AH_HORTLAK, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6F, 1.6F);
		// Kirletme hortlakken açık kalır (öğrenildiyse)
		if (durum.statlar.derece[KIRLETME] > 0 && !v.kirletme) kirletmeAc(oyuncu, durum, v);
		durum.statlar.mana = durum.statlar.maxMana();
		v.hortlakGorseli = true;
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(oyuncu, BAYRAK_HORTLAK, true);
		return sure;
	}

	@Override
	public void ertelemeBitti(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		v.hortlakGorseli = false;
		com.kuzencraft.sampiyonlar.champion.ModelBayraklari.ayarla(oyuncu, BAYRAK_HORTLAK, false);
		Kanal.kes(oyuncu);
		if (v.kirletme) kirletmeKapat(oyuncu, durum, v, false);
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return !OlumErtele.aktif(oyuncu);
	}

	// --- 1: Çorak Toprak -----------------------------------------------------------------------------------------------

	private boolean corak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 yer = Hedefleme.yereNisan(oyuncu, durum.blok(CORAK, "menzil"));
		if (yer == null) return false;
		int gecikme = Math.max(1, durum.tick(CORAK, "gecikme"));
		v.patlamalar.add(new Patlama(yer, gecikme));
		GorselEfekt.yer(oyuncu.level(), STIL_AH_UYARI, yer, durum.blok(CORAK, "yaricap"), gecikme + 1);
		oyuncu.level().playSound(null, yer.x, yer.y, yer.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
		return true;
	}

	private void corakPatla(ServerPlayer oyuncu, PlayerState durum, Vec3 yer) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(CORAK, "yaricap");
		List<LivingEntity> l = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, yer, r, 3));
		l.removeIf(e -> e instanceof Yapi);
		double hasar = durum.d(CORAK, "hasar") + durum.ap() * durum.d(CORAK, "apOrani");
		if (l.size() == 1) hasar *= durum.d(CORAK, "tekCarpan");
		for (LivingEntity e : l) Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
		GorselEfekt.patlama(level, l.size() == 1 ? STIL_AH_PATLAMA_TEK : STIL_AH_PATLAMA, yer, r, 12);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.6F, 1.4F);
	}

	// --- 2: Acı Duvarı -------------------------------------------------------------------------------------------------

	private boolean duvar(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 m = Hedefleme.yereNisan(oyuncu, durum.blok(DUVAR, "menzil"));
		if (m == null) return false;
		Vec3 bakis = new Vec3(oyuncu.getLookAngle().x, 0, oyuncu.getLookAngle().z);
		if (bakis.lengthSqr() < 1.0E-4) bakis = new Vec3(0, 0, 1);
		bakis = bakis.normalize();
		Vec3 dik = new Vec3(-bakis.z, 0, bakis.x);
		double yarim = durum.blok(DUVAR, "uzunluk") / 2;
		ServerLevel level = oyuncu.level();
		Vec3 a = zemin(level, m.add(dik.scale(yarim))), b = zemin(level, m.subtract(dik.scale(yarim)));
		int sure = durum.tick(DUVAR, "sure");
		v.duvarlar.add(new Duvar(a, b, durum.blok(DUVAR, "kalinlik"), sure));
		GorselEfekt.isin(level, STIL_AH_DUVAR, a, b, 2.4, sure);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.4F, 0.5F);
		return true;
	}

	private static Vec3 zemin(ServerLevel level, Vec3 p) {
		Vec3 z = Hedefleme.zemin(level, p, 3, 8);
		return z == null ? p : z;
	}

	private void duvarIsle(ServerPlayer oyuncu, PlayerState durum, Duvar d) {
		AABB kutu = new AABB(d.a, d.b).inflate(d.kalinlik + 1, 3, d.kalinlik + 1);
		long simdi = oyuncu.level().getGameTime();
		for (LivingEntity e : oyuncu.level().getEntitiesOfClass(LivingEntity.class, kutu, e -> KitleKontrol.dusmanMi(oyuncu, e))) {
			if (e instanceof Yapi || d.degenler.contains(e.getId()) || !d.degiyor(e)) continue;
			d.degenler.add(e.getId());
			KitleKontrol.yavaslatAzalan(e, durum.tick(DUVAR, "yavasSure"), durum.d(DUVAR, "yavas"));
			var hs = Hasar.statlar(e);
			if (hs != null) hs.geciciEkle("buyuDirenciAzaltma", "ah_duvar", durum.d(DUVAR, "direncAzaltma"), durum.tick(DUVAR, "yavasSure"), simdi);
			GorselEfekt.patlama(oyuncu.level(), STIL_AH_PATLAMA, e.position().add(0, e.getBbHeight() * 0.5, 0), 0.6, 6);
		}
	}

	// --- 3: Kirletme -----------------------------------------------------------------------------------------------------

	private boolean kirletme(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.kirletme) {
			if (OlumErtele.aktif(oyuncu)) return false; // hortlakken kapanmaz
			kirletmeKapat(oyuncu, durum, v, true);
			return true;
		}
		if (durum.statlar != null && durum.statlar.mana < durum.d(KIRLETME, "manaSaniye") / 4) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek.yetersiz_mana", (int) durum.statlar.mana,
					(int) Math.ceil(durum.d(KIRLETME, "manaSaniye") / 4)));
			return false;
		}
		kirletmeAc(oyuncu, durum, v);
		return true;
	}

	private void kirletmeAc(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.kirletme = true;
		v.kirletmeSayac = 0;
		v.kirletmeGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_AH_AURA, oyuncu, durum.blok(KIRLETME, "yaricap"), 20 * 60 * 10);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
	}

	private void kirletmeKapat(ServerPlayer oyuncu, PlayerState durum, Veri v, boolean sonTik) {
		if (sonTik) kirletmeTik(oyuncu, durum);
		v.kirletme = false;
		GorselEfekt.bitir(oyuncu.level(), v.kirletmeGorsel, oyuncu.position());
	}

	private void kirletmeTik(ServerPlayer oyuncu, PlayerState durum) {
		double hasar = durum.d(KIRLETME, "hasar") + durum.ap() * durum.d(KIRLETME, "apOrani");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), durum.blok(KIRLETME, "yaricap"), 3)) {
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
		}
	}

	/** Birim öldürünce mana (Kirletme öğrenildiyse). */
	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(kaynak.getEntity() instanceof ServerPlayer p) || olen == p) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || d.statlar == null || d.statlar.derece[KIRLETME] <= 0 || olen.isAlliedTo(p)) return;
		d.statlar.mana = Math.min(d.statlar.maxMana(), d.statlar.mana + d.d(KIRLETME, "manaIadesi"));
	}

	// --- 4: Ağıt -------------------------------------------------------------------------------------------------------

	private boolean agit(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (OlumErtele.aktif(oyuncu) && durum.statlar != null
				&& OlumErtele.gecen(oyuncu) >= durum.statlar.veri.pasif.d("ultiSinir") * 20) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.ah_agit_gec"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		int kanal = Math.max(1, durum.tick(AGIT, "kanal"));
		// Kanal başlarken bütün rakip şampiyonların üstünde uyarı (LoL: herkese gösterilir)
		for (LivingEntity e : rakipSampiyonlar(oyuncu)) GorselEfekt.varlik(level, STIL_AH_AGIT, e, 1, kanal + 4);
		GorselEfekt.varlik(level, STIL_AH_KANAL, oyuncu, 1, kanal);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 1.0F, 0.5F);
		// 3B model: kanal kesilirse şarkı klibi de durur
		Kanal.baslat(oyuncu, kanal, true, null, () -> agitBitti(oyuncu, durum),
				() -> com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.dur(oyuncu, AGIT));
		return true;
	}

	private void agitBitti(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		double hasar = evrenselHasar(durum, AGIT);
		for (LivingEntity e : rakipSampiyonlar(oyuncu)) {
			// Görülmeyen ya da görünmez rakipler de vurulur (LoL); dokunulmaz/ölümsüz olanlara hasar işlemez (Hasar)
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			GorselEfekt.patlama(level, STIL_AH_AGIT_VURUS, e.position().add(0, e.getBbHeight() * 0.5, 0), 1.6, 14);
			level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1.0F, 0.6F);
		}
	}

	@Override
	public double evrenselHasar(PlayerState durum, int slot) {
		return slot == AGIT && durum.statlar != null ? durum.d(AGIT, "hasar") + durum.ap() * durum.d(AGIT, "apOrani") : 0;
	}

	/**
	 * Oyuncunun boyutundaki bütün rakip şampiyonlar (oyuncular + antrenman kuklaları), uzaklık sınırı yok. Hedef seçimi
	 * yeteneklerin ortak düşman denetiminden geçer ({@link KitleKontrol#dusmanMi}: takım, izleyici, dokunulmazlık); maçta
	 * yalnız maçın katılımcısı olan oyuncular.
	 */
	public static List<LivingEntity> rakipSampiyonlar(ServerPlayer oyuncu) {
		Set<LivingEntity> l = new LinkedHashSet<>();
		ServerLevel level = oyuncu.level();
		boolean mac = com.kuzencraft.sampiyonlar.mac.Mac.asama() == com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN;
		for (ServerPlayer p : level.players()) {
			if (p == oyuncu || !Katilim.sampiyonMu(p) || !KitleKontrol.dusmanMi(oyuncu, p)) continue;
			if (mac && !com.kuzencraft.sampiyonlar.mac.Mac.katilimciMi(p)) continue;
			l.add(p);
		}
		// Antrenman kuklaları (şampiyon sayılır): yalnız Kukla sınıfı taranır
		for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
			if (e instanceof com.kuzencraft.sampiyonlar.champion.Kukla k && KitleKontrol.dusmanMi(oyuncu, k)) l.add(k);
		}
		return new ArrayList<>(l);
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		boolean hortlak = OlumErtele.aktif(oyuncu);
		if (hortlak) durum.statlar.mana = durum.statlar.maxMana(); // hortlakken yetenekler bedelsiz
		for (Iterator<Patlama> it = v.patlamalar.iterator(); it.hasNext();) {
			Patlama p = it.next();
			if (--p.kalan <= 0) {
				it.remove();
				corakPatla(oyuncu, durum, p.yer);
			}
		}
		for (Iterator<Duvar> it = v.duvarlar.iterator(); it.hasNext();) {
			Duvar d = it.next();
			if (--d.kalan <= 0) {
				it.remove();
				continue;
			}
			duvarIsle(oyuncu, durum, d);
		}
		if (v.kirletme) {
			if (!hortlak) {
				double yak = durum.d(KIRLETME, "manaSaniye") / 20;
				if (durum.statlar.mana < yak) {
					kirletmeKapat(oyuncu, durum, v, true);
					return;
				}
				durum.statlar.mana -= yak;
			}
			int aralik = Math.max(1, durum.tick(KIRLETME, "aralik"));
			if (++v.kirletmeSayac % aralik == 0) kirletmeTik(oyuncu, durum);
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		OlumErtele.kaldir(oyuncu);
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		if (v.kirletme) GorselEfekt.bitir(oyuncu.level(), v.kirletmeGorsel, oyuncu.position());
		v.kirletme = false;
		v.patlamalar.clear();
		v.duvarlar.clear();
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static boolean kirletmeAcik(PlayerState durum) {
		Veri v = durum.veri();
		return v.kirletme;
	}

	public static int duvarSayisi(PlayerState durum) {
		Veri v = durum.veri();
		return v.duvarlar.size();
	}
}
