package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.LolBirimi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Kılıç Ustası (Kılıç Ustası esinli): hızlı vuruşlu, öldürdükçe yetenekleri yenilenen yakın dövüşçü.
 * <ul>
 *   <li>Z – Alfa Saldırısı: hedef alınamaz olur, hedef ve çevresindeki düşmanlara 4 kez ışınlanıp keser.</li>
 *   <li>X – Meditasyon: 4 sn'ye kadar kanallar; can yeniler, gelen hasarı azaltır (hareket edince biter).</li>
 *   <li>C – Wuju Tarzı: 5 sn normal vuruşlar ek gerçek hasar verir.</li>
 *   <li>V – Dağlı: saldırı ve hareket hızı, yavaşlatma bağışıklığı; katılımlar süreyi uzatır.</li>
 *   <li>Pasif – Çifte Vuruş: her 4. normal vuruş iki kez vurur. Katılımlar temel yetenek beklemelerini %70 azaltır.</li>
 * </ul>
 * Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json, "kilic_ustasi").
 */
@KayitSirasi(13)
@StilAraligi(1300)
public class KilicUstasi extends Champion {
	// Görsel stiller (1300-1399; çizimleri istemcide client/efekt/stil/KilicUstasiEfektleri)
	// Kılıç Ustası (Kılıç Ustası esinli; yeşil-altın)
	public static final int STIL_KU_KESIK = 1301;       // Alfa Saldırısı kesiği: çapraz yeşil kılıç izleri (patlama)
	public static final int STIL_KU_MEDITASYON = 1302;  // Meditasyon: altın halkalar ve yükselen ışık (varlık)
	public static final int STIL_KU_WUJU = 1303;        // Wuju Tarzı: kılıçta yeşil parıltı (varlık)
	public static final int STIL_KU_DAGLI = 1304;       // Dağlı: mor-altın hız halkaları (varlık)
	public static final int STIL_KU_CIFTE = 1305;       // Çifte Vuruş: iki kısa beyaz kesik (patlama)
	public static final int STIL_KU_ALFA_IZ = 1306;     // Alfa Saldırısı sıçrama izi (ışın)
	/** 3B model: Çifte Vuruş'un ikinci darbesinin klibi ({@code ModelAnimasyon.OZEL + n}; istemcide KilicUstasiModeli). */
	public static final int ANIM_CIFTE = 0;

	private static final int ALFA = 0, MEDITASYON = 1, WUJU = 2, DAGLI = 3;

	public KilicUstasi() {
		super("kilic_ustasi", "Kılıç Ustası");
	}

	static final class Veri {
		// Çifte Vuruş
		int ciftYuk;
		int ciftKalan;
		boolean ekVurusta;
		// Alfa Saldırısı
		final List<LivingEntity> alfaSira = new ArrayList<>();
		final Set<UUID> alfaVurulan = new HashSet<>();
		LivingEntity alfaIlk;
		Vec3 alfaBaslangic;
		int alfaTick = -1;
		int alfaSure;
		// Meditasyon
		int medSure;
		int medGecen;
		Vec3 medKonum;
		int medKalma;
		int medGorsel;
		// Wuju, Dağlı
		int wujuSure;
		int dagliSure;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Hayalet Kesikler", "İç Dinginlik", "Saf Keskinlik", "Dizginsiz Coşku"};
	}

	@Override
	public String rol() {
		return "Dövüşçü · Suikastçı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Yankılanan Kılıç",
				"Her 4. normal vuruş ikinci kez (%50 SG) vurur. Şampiyon katılımı temel yeteneklerin kalan beklemesini %70 azaltır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Hedef alınamaz olup hedef ve yakınındaki 4 düşmana keser: 20-100 (+%70 SG) fiziksel, aynı hedefe tekrar %25. İsabet etkileri %75 etkinlikle. Normal vuruşlar beklemeyi 1 sn kısaltır. (20-18 sn)",
				"4 sn kanallar: 120-440 (+%100 YG) can, eksik canla artar; gelen hasar %45-55 azalır (ilk 0,5 sn %70; kulelere karşı yarısı). Hareket edince biter. (10 sn)",
				"5 sn boyunca normal vuruşların ek 20-40 (+%35 bonus SG) gerçek hasar verir. (14 sn)",
				"7 sn +%25-65 saldırı hızı, +%40-60 hareket hızı, yavaşlatma bağışıklığı. Şampiyon katılımı süreyi 7 sn uzatır. (85 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return slot == ALFA ? Nisan.hedef(lolBlok(ALFA, "menzil")) : Nisan.YOK;
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case ALFA -> 19 * 20;
			case MEDITASYON -> 10 * 20;
			case WUJU -> 14 * 20;
			case DAGLI -> 85 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		if (v.alfaTick >= 0) return false; // Alfa Saldırısı sırasında başka yetenek yok
		if (slot != MEDITASYON) meditasyonuBitir(oyuncu, durum, v);
		switch (slot) {
			case ALFA -> {
				LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(ALFA, "menzil"));
				if (hedef == null) {
					oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.menzilde_hedef_yok"));
					return false;
				}
				alfaBasla(oyuncu, durum, v, hedef);
				return true;
			}
			case MEDITASYON -> {
				if (v.medSure > 0) return false;
				v.medSure = durum.tick(MEDITASYON, "sure");
				v.medGecen = 0;
				v.medKonum = oyuncu.position();
				v.medGorsel = GorselEfekt.varlik(level, STIL_KU_MEDITASYON, oyuncu, 1.0, v.medSure);
				medAzaltma(durum, true);
				level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.4F);
				return true;
			}
			case WUJU -> {
				v.wujuSure = durum.tick(WUJU, "sure");
				GorselEfekt.varlik(level, STIL_KU_WUJU, oyuncu, 0.8, v.wujuSure);
				level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 1.6F);
				return true;
			}
			case DAGLI -> {
				v.dagliSure = durum.tick(DAGLI, "sure");
				dagliAyarla(durum, true);
				KitleKontrol.yavaslamaKaldir(oyuncu);
				GorselEfekt.varlik(level, STIL_KU_DAGLI, oyuncu, 0.9, v.dagliSure);
				level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.7F, 1.6F);
				return true;
			}
			default -> {
				return false;
			}
		}
	}

	// --- Alfa Saldırısı --------------------------------------------------------------------------------------

	private void alfaBasla(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		v.alfaSira.clear();
		v.alfaVurulan.clear();
		v.alfaIlk = hedef;
		v.alfaBaslangic = oyuncu.position();
		v.alfaTick = 0;
		int vurus = (int) durum.d(ALFA, "vurus");
		int aralik = durum.tick(ALFA, "aralik");
		v.alfaSure = vurus * aralik;
		Dokunulmazlik.ver(oyuncu, v.alfaSure + 1);
		KitleKontrol.kokle(oyuncu, v.alfaSure + 1);
		oyuncu.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, v.alfaSure + 1, 0, false, false));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2F, 1.4F);
	}

	/**
	 * Sıradaki kesiğin hedefi (LoL): ilk hedefin çevresinde 600 birimdeki en yakın görünür (sis) ve henüz işaretlenmemiş
	 * düşman; işaretlenmemiş kalmadıysa işaretlenenler yeniden (sırayla).
	 */
	private LivingEntity alfaSonraki(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity merkez = v.alfaIlk;
		if (v.alfaVurulan.isEmpty() && merkez.isAlive()) return merkez;
		Vec3 m = merkez.isAlive() ? merkez.position() : (v.alfaSira.isEmpty() ? oyuncu.position() : v.alfaSira.get(v.alfaSira.size() - 1).position());
		// 3 blok: dikey arama yüksekliği (MC)
		List<LivingEntity> adaylar = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, m, durum.blok(ALFA, "sicrama"), 3.0));
		adaylar.removeIf(e -> e != merkez && !com.kuzencraft.sampiyonlar.champion.Hedefleme.gorunur(oyuncu, e));
		adaylar.sort(Comparator.comparingDouble(e -> e.distanceToSqr(m)));
		for (LivingEntity e : adaylar) {
			if (!v.alfaVurulan.contains(e.getUUID())) return e;
		}
		return adaylar.isEmpty() ? null : adaylar.get(v.alfaSira.size() % adaylar.size());
	}

	private void alfaTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		int aralik = Math.max(1, durum.tick(ALFA, "aralik"));
		if (v.alfaTick < v.alfaSure && v.alfaTick % aralik == 0) {
			LivingEntity h = alfaSonraki(oyuncu, durum, v);
			if (h != null) {
				boolean tekrar = !v.alfaVurulan.add(h.getUUID());
				Vec3 onceki = v.alfaSira.isEmpty() ? oyuncu.getEyePosition() : v.alfaSira.get(v.alfaSira.size() - 1).getBoundingBox().getCenter();
				v.alfaSira.add(h);
				AbilityManager.ekHasar(oyuncu, h, alfaHasar(oyuncu, durum, h, tekrar), Hasar.Tur.FIZIKSEL);
				// İsabet etkileri %75 etkinlikle (aynı hedefe tekrar kesikte %75 × %25); Wuju Tarzı da isabet etkisidir
				double etkinlik = durum.d(ALFA, "isabetCarpan") * (tekrar ? durum.d(ALFA, "tekrarCarpan") : 1);
				OtomatikSaldiri.yetenekIsabeti(oyuncu, h, etkinlik, () -> wujuVur(oyuncu, durum, v, h));
				Vec3 c = h.getBoundingBox().getCenter();
				GorselEfekt.isin(level, STIL_KU_ALFA_IZ, onceki, c, 0.6, 6);
				GorselEfekt.patlama(level, STIL_KU_KESIK, c, 1.6, 8);
				level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.3F);
			}
		}
		v.alfaTick++;
		if (v.alfaTick >= v.alfaSure) alfaBitir(oyuncu, durum, v);
	}

	/** Bir kesiğin hasarı: taban + %70 SG; tekrar vuruş %25; kritik vurabilir; canavarlara ek hasar. */
	static double alfaHasar(ServerPlayer oyuncu, PlayerState durum, LivingEntity h, boolean tekrar) {
		double hasar = durum.d(ALFA, "hasar") + durum.ad() * durum.d(ALFA, "adOrani");
		if (tekrar) hasar *= durum.d(ALFA, "tekrarCarpan");
		var st = durum.statlar;
		if (st != null && st.kritik() > 0 && EsyaPasifleri.kritikZar.getAsDouble() < st.kritik()) {
			hasar *= LolVeri.ekonomi().get("kritikHasarTaban").getAsDouble() + st.bonus("kritikHasari");
		}
		// Orman canavarlarına ek hasar (minyonlara ve antrenman kuklasına değil)
		if (com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.canavarMi(h)) {
			hasar += durum.d(ALFA, "canavarHasar") * (tekrar ? durum.d(ALFA, "tekrarCarpan") : 1);
		}
		return hasar;
	}

	private void alfaBitir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.alfaTick = -1;
		Dokunulmazlik.kaldir(oyuncu);
		oyuncu.removeEffect(MobEffects.INVISIBILITY);
		// LoL: ilk hedefin 75 birim önünde belirirsin; ilk hedef öldüyse ya da 2000 birimden uzağa gittiyse başladığın yerde
		LivingEntity son = v.alfaIlk;
		if (son == null || !son.isAlive() || son.isRemoved() || son.position().distanceTo(v.alfaBaslangic) > durum.blok(ALFA, "takipSiniri")) {
			Hareket.yerlestir(oyuncu, v.alfaBaslangic);
			oyuncu.resetFallDistance();
			son = null;
		}
		if (son != null) {
			// İlk hedefin 75 birim önünde (geldiğin yöne doğru) belirir
			Vec3 yon = v.alfaBaslangic.subtract(son.position());
			yon = new Vec3(yon.x, 0, yon.z);
			yon = yon.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : yon.normalize();
			double uzak = durum.blok(ALFA, "onunde") + son.getBbWidth() / 2 + oyuncu.getBbWidth() / 2;
			Vec3 hedefNokta = son.position().add(yon.scale(uzak));
			if (oyuncu.level().noCollision(oyuncu, oyuncu.getBoundingBox().move(hedefNokta.subtract(oyuncu.position())))) {
				Hareket.yerlestir(oyuncu, hedefNokta);
			} else {
				Hareket.yerlestir(oyuncu, son.position());
			}
			Vec3 bak = son.getEyePosition().subtract(oyuncu.getEyePosition());
			float yaw = (float) Math.toDegrees(Math.atan2(-bak.x, bak.z));
			oyuncu.setYRot(yaw);
			oyuncu.setYHeadRot(yaw);
			oyuncu.resetFallDistance();
		}
		v.alfaSira.clear();
		v.alfaIlk = null;
	}

	// --- Meditasyon --------------------------------------------------------------------------------------------

	/** Hasar azaltma: ilk 0,5 sn ek azaltma. Kalma süresi (0,5 sn) bitince kaldırılır. */
	private static void medAzaltma(PlayerState durum, boolean ilk) {
		if (durum.statlar == null) return;
		medAyarla(durum, durum.d(MEDITASYON, "hasarAzaltma") + (ilk ? durum.d(MEDITASYON, "ilkAzaltmaEk") : 0));
	}

	/** Azaltmayı ayarlar; kulelere karşı "kuleCarpan" kadarı işler (kalanı "hasarAzaltmaKuleKaybi", bkz. Hasar.birimden). */
	private static void medAyarla(PlayerState durum, double a) {
		durum.statlar.kaliciAyarla("hasarAzaltma", "ku_meditasyon", a);
		durum.statlar.kaliciAyarla("hasarAzaltmaKuleKaybi", "ku_meditasyon", a * (1 - durum.d(MEDITASYON, "kuleCarpan")));
	}

	private void meditasyonTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.medKalma > 0 && --v.medKalma == 0 && v.medSure == 0 && durum.statlar != null) {
			medAyarla(durum, 0);
		}
		if (v.medSure <= 0) return;
		// Hareket ya da saldırı kanalı bozar (0,2 blok: yerinde sayılma payı, MC)
		if (oyuncu.position().distanceToSqr(v.medKonum) > 0.04 || KitleKontrol.sersemMi(oyuncu)) {
			meditasyonuBitir(oyuncu, durum, v);
			return;
		}
		v.medGecen++;
		v.medSure--;
		if (v.medGecen == durum.tick(MEDITASYON, "ilkSure")) medAzaltma(durum, false);
		// Saniyede en yüksek mananın %6'sı; yetmezse biter
		if (v.medGecen % 20 == 0 && durum.statlar != null) {
			double bedel = durum.statlar.maxMana() * durum.d(MEDITASYON, "saniyelikManaYuzde");
			if (durum.statlar.mana < bedel) {
				meditasyonuBitir(oyuncu, durum, v);
				return;
			}
			durum.statlar.mana -= bedel;
		}
		// Meditasyon "yukAralik" sn'de bir Çifte Vuruş yükü verir
		if (v.medGecen % Math.max(1, durum.tick(MEDITASYON, "yukAralik")) == 0) ciftYukEkle(v);
		int aralik = Math.max(1, durum.tick(MEDITASYON, "aralik"));
		if (v.medGecen % aralik == 0) {
			// Toplam iyileşme süreye bölünür; eksik cana göre %0..eksikCanEk fazla
			double parca = durum.tick(MEDITASYON, "sure") / (double) aralik;
			double miktar = (durum.d(MEDITASYON, "iyilesme") + durum.ap() * durum.d(MEDITASYON, "apOrani")) / parca;
			double eksikOran = 1 - oyuncu.getHealth() / oyuncu.getMaxHealth();
			Destek.iyilestir(oyuncu, (float) (miktar * (1 + eksikOran * durum.d(MEDITASYON, "eksikCanEk"))));
		}
		if (v.medSure == 0) meditasyonuBitir(oyuncu, durum, v);
	}

	private void meditasyonuBitir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.medSure <= 0 && v.medGecen == 0) return;
		if (v.medGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.medGorsel, oyuncu.position());
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.dur(oyuncu, MEDITASYON); // 3B model: bağdaş klibi biter
		v.medSure = 0;
		v.medGecen = 0;
		v.medGorsel = 0;
		v.medKalma = durum.tick(MEDITASYON, "kalma");
		if (v.medKalma <= 0 && durum.statlar != null) medAyarla(durum, 0);
	}

	// --- Dağlı -------------------------------------------------------------------------------------------------

	private static void dagliAyarla(PlayerState durum, boolean acik) {
		if (durum.statlar == null) return;
		durum.statlar.kaliciAyarla("saldiriHizi", "ku_dagli", acik ? durum.d(DAGLI, "saldiriHizi") : 0);
		durum.statlar.kaliciAyarla("hareket", "ku_dagli", acik ? durum.d(DAGLI, "hareketHizi") : 0);
	}

	// --- Otomatik saldırı ve pasif -------------------------------------------------------------------------------

	/** Çifte Vuruş değerleri (json "pasif"). */
	private LolVeri.Yetenek ciftVurus() {
		return lol().pasif;
	}

	private void ciftYukEkle(Veri v) {
		var pasif = ciftVurus();
		v.ciftYuk = Math.min((int) pasif.d("yuk"), v.ciftYuk + 1);
		v.ciftKalan = (int) Math.round(pasif.d("sure") * 20);
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		if (v.alfaTick >= 0) return false;
		meditasyonuBitir(oyuncu, durum, v);
		return true;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		// Alfa Saldırısı beklemesi her normal vuruşta 1 sn azalır
		durum.sayaclar[ALFA] = Math.max(0, durum.sayaclar[ALFA] - durum.tick(ALFA, "saldiriBeklemeAzalma"));
		wujuVur(oyuncu, durum, v, hedef);
		var pasif = ciftVurus();
		if (v.ciftYuk >= (int) pasif.d("yuk")) {
			v.ciftYuk = 0;
			v.ciftKalan = 0;
			if (hedef.isAlive()) {
				OtomatikSaldiri.ekVurus(oyuncu, hedef, pasif.d("adOrani"));
				com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_CIFTE, 0);
				wujuVur(oyuncu, durum, v, hedef);
				GorselEfekt.patlama(level, STIL_KU_CIFTE, hedef.getBoundingBox().getCenter(), 1.3, 6);
				level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9F, 1.7F);
			}
		} else {
			ciftYukEkle(v);
		}
	}

	private static void wujuVur(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		if (v.wujuSure <= 0 || !hedef.isAlive()) return;
		Hasar.procHasar(oyuncu, hedef, durum.d(WUJU, "hasar") + durum.bonusAd() * durum.d(WUJU, "bonusAdOrani"), Hasar.Tur.GERCEK);
	}

	@Override
	public void katilim(ServerPlayer oyuncu, PlayerState durum, LivingEntity olen, int tickOnce) {
		if (!Katilim.sampiyonMu(olen) || olen instanceof LolBirimi) return;
		if (durum.statlar != null && durum.statlar.derece[DAGLI] == 0) return; // Dağlı'nın pasifi: ulti öğrenilince
		Veri v = durum.veri();
		double iade = durum.d(DAGLI, "beklemeIade");
		for (int i = 0; i < 3; i++) durum.sayaclar[i] = (int) Math.round(durum.sayaclar[i] * (1 - iade));
		if (v.dagliSure > 0) {
			v.dagliSure += durum.tick(DAGLI, "uzatma");
			GorselEfekt.varlik(oyuncu.level(), STIL_KU_DAGLI, oyuncu, 0.9, v.dagliSure);
		}
		oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.kilic_ustasi.katilim", Math.round(iade * 100)));
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.alfaTick >= 0) alfaTick(oyuncu, durum, v);
		meditasyonTick(oyuncu, durum, v);
		if (v.wujuSure > 0) v.wujuSure--;
		if (v.ciftYuk > 0 && --v.ciftKalan <= 0) v.ciftYuk = 0;
		if (v.dagliSure > 0) {
			KitleKontrol.yavaslamaKaldir(oyuncu); // yavaşlatma bağışıklığı
			if (--v.dagliSure == 0) dagliAyarla(durum, false);
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		Dokunulmazlik.kaldir(oyuncu);
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.ciftYuk;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.kilic_ustasi", yuk, (int) ciftVurus().d("yuk"));
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {Math.max(0, v.alfaTick >= 0 ? v.alfaSure - v.alfaTick : 0), v.medSure, v.wujuSure, v.dagliSure};
	}
}
