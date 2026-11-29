package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Derin Dalgıç (Derin Dalgıç esinli): okyanusun dibinden çıkmış, dev çapasını sürükleyen zırhlı dalgıç.
 * <ul>
 *   <li>Pasif – Sarsan Darbe: bir hedefe ilk normal vuruşun ek fiziksel hasar verir ve onu 0,75-1,5 sn kökler
 *       (aynı hedefe 6 sn'de bir).</li>
 *   <li>1 – Tarama Halatı: çapa fırlatır; düşmana takılırsa ikiniz birbirinize çekilirsiniz (hedef sersemler). Duvara
 *       takılırsa sen duvara çekilirsin; bekleme ve mananın yarısı geri gelir.</li>
 *   <li>2 – Titanın Gazabı: en yüksek canına göre kalkan; kalkan sürerken vuruşların hedefe ve çevresine iki kez büyü
 *       hasarı verir.</li>
 *   <li>3 – Girdap: çevrende üç halka dalga patlar; vurulanlar yavaşlar (azalan).</li>
 *   <li>4 – Derinlik Bombası: hedefe yeraltından ilerleyen şok dalgası; yolundakileri havaya fırlatır, hedefe varınca onu
 *       havaya fırlatıp sersemletir.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → derin_dalgic}). Tarama Halatı rüzgar duvarına takılır.
 */
@KayitSirasi(26)
@StilAraligi(3600)
public class DerinDalgic extends Champion {
	// Görsel stiller (3600-3699; çizimleri istemcide client/efekt/stil/DerinDalgicEfektleri)
	// Derin Dalgıç (Parti 8)
	public static final int STIL_DD_CAPA = 3601;        // Tarama Halatı: dönen demir çapa, arkasında zincir (mermi)
	public static final int STIL_DD_ZINCIR = 3602;      // çapa zinciri: Derin Dalgıç'tan hedefe (bağ)
	public static final int STIL_DD_KALKAN = 3603;      // Titanın Gazabı: gövdede dönen su kabuğu (varlık)
	public static final int STIL_DD_DALGA = 3604;       // Girdap: yerden fışkıran su halkası (patlama, boyut = yarıçap)
	public static final int STIL_DD_SOK = 3605;         // Derinlik Bombası: yerde ilerleyen su kabarcığı (patlama)
	public static final int STIL_DD_PATLAMA = 3606;     // Derinlik Bombası patlaması: su gayzeri (patlama)
	public static final int STIL_DD_ISABET = 3607;      // su sıçraması (patlama)
	public static final int STIL_DD_KOK = 3608;         // Sarsan Darbe kökü: ayakta zincirli çapa halkası (varlık)

	private static final int HALAT = 0, GAZAP = 1, GIRDAP = 2, BOMBA = 3;

	public DerinDalgic() {
		super("derin_dalgic", "Derin Dalgıç");
	}

	/** Gazap'ın 1,25 sn sonraki ikinci hasarı. */
	record Gecikmeli(LivingEntity hedef, int zaman, double hasar) {}

	/** Yeraltında ilerleyen Derinlik Bombası dalgası. */
	static final class Bomba {
		Vec3 konum;
		final LivingEntity hedef;
		int gecikme;
		int yas;
		final Set<LivingEntity> vurulan = new HashSet<>();

		Bomba(Vec3 konum, LivingEntity hedef, int gecikme) {
			this.konum = konum;
			this.hedef = hedef;
			this.gecikme = gecikme;
		}
	}

	static final class Veri {
		final Map<LivingEntity, Long> pasifBekleme = new HashMap<>();
		boolean halatUcuyor;
		long wBitis;
		int wGorsel;
		final List<Gecikmeli> gecikmeli = new ArrayList<>();
		int eTick = -1;
		Vec3 eMerkez;
		final Set<LivingEntity> eVurulan = new HashSet<>();
		Bomba bomba;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Çapa Fırlatışı", "Basınçlı Gövde", "Gelgit Halkaları", "Deniz Tabanı Patlaması"};
	}

	@Override
	public String rol() {
		return "Tank · Öncü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Yosun Kapanı",
				"Bir hedefe ilk normal vuruşun 14-128 ek fiziksel hasar verir ve onu 0,75-1,5 sn kökler (aynı hedefe 6 sn'de bir)."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Önüne çapa fırlatırsın (uçarken kımıldayamazsın). Düşmana: 85-245 (+%90 YG) büyü, 1 sn sersemletme; ikiniz "
						+ "birbirinize çekilirsiniz. Duvara: sen duvara çekilirsin, bekleme ve mananın yarısı geri gelir. (14-10 sn)",
				"6 sn 50-90 (+en yüksek canın %8-12'si) kalkan. Kalkan sürerken vuruşların hedefe ve çevresine 15-35 (+%20 YG) "
						+ "büyü verir, 1,25 sn sonra bir kez daha. (12 sn)",
				"Çevrende üç halka dalga patlar: ilk dalga 55-195 (+%50 YG), sonrakiler yarısı kadar büyü. Vurulanlar %30-50 "
						+ "yavaşlar (1,5 sn'de azalır). (7-5 sn)",
				"Nişangahtaki düşmana yeraltından hızlanan bir şok dalgası gönderirsin. Yolundakiler 125-225 (+%40 YG) büyü alır "
						+ "ve havaya fırlar; hedef 150-400 (+%80 YG) büyü alır, havaya fırlar ve toplam 1-2 sn sersemler. (120-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case HALAT -> Nisan.cizgi(lolBlok(HALAT, "menzil"), lolBlok(HALAT, "genislik"));
			case GIRDAP -> {
				var l = lol();
				yield Nisan.cevre(l == null ? 10 : LolVeri.blok(l.yetenek(GIRDAP).dizi("dalgaDis").get(2).getAsDouble()));
			}
			case BOMBA -> Nisan.hedef(lolBlok(BOMBA, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case HALAT -> 14 * 20;
			case GAZAP -> 12 * 20;
			case GIRDAP -> 7 * 20;
			case BOMBA -> 120 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). Q isabette atılma (wiki Derin Dalgıç: Grounded Disabled). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == HALAT;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case HALAT -> halat(oyuncu, durum, v);
			case GAZAP -> gazap(oyuncu, durum, v);
			case GIRDAP -> girdap(oyuncu, durum, v);
			case BOMBA -> bomba(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Sarsan Darbe -------------------------------------------------------------------------------------------

	private static int kokSure(PlayerState durum) {
		var p = durum.statlar.veri.pasif;
		var esikler = p.dizi("kokSeviyeleri");
		int kademe = 1;
		for (int i = 0; i < esikler.size(); i++) if (durum.statlar.seviye >= esikler.get(i).getAsInt()) kademe = i + 1;
		return (int) Math.round(p.d("kokSure", kademe) * 20);
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return !v.halatUcuyor;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null || hedef instanceof Yapi) return;
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		var p = durum.statlar.veri.pasif;
		Long hazir = v.pasifBekleme.get(hedef);
		if (hazir == null || hazir <= simdi) {
			v.pasifBekleme.put(hedef, simdi + Math.round(p.d("hedefBekleme") * 20));
			double ek = LolVeri.seviyeArasi(p.d("hasar", 1), p.d("hasar", 2), durum.statlar.seviye);
			Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.FIZIKSEL);
			int kok = kokSure(durum);
			KitleKontrol.kokle(hedef, kok);
			GorselEfekt.varlik(level, STIL_DD_KOK, hedef, 1, kok);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 0.6F);
		}
		if (gazapAktif(oyuncu, v)) {
			double h = durum.d(GAZAP, "hasar") + durum.ap() * durum.d(GAZAP, "apOrani");
			int zaman = (int) simdi + durum.tick(GAZAP, "ikinciGecikme");
			List<LivingEntity> hedefler = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, hedef.position(), durum.blok(GAZAP, "yaricap"), 3));
			if (!hedefler.contains(hedef)) hedefler.add(hedef);
			for (LivingEntity e : hedefler) {
				if (e instanceof Yapi) continue;
				Hasar.procHasar(oyuncu, e, h, Hasar.Tur.BUYU);
				v.gecikmeli.add(new Gecikmeli(e, zaman, h));
			}
			GorselEfekt.patlama(level, STIL_DD_ISABET, hedef.position().add(0, 0.3, 0), durum.blok(GAZAP, "yaricap"), 8);
		}
	}

	// --- 1: Tarama Halatı ----------------------------------------------------------------------------------------------

	private boolean halat(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.halatUcuyor) return false;
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.4, 0).add(bakis.scale(0.6));
		double hasar = durum.d(HALAT, "hasar") + durum.ap() * durum.d(HALAT, "apOrani");
		boolean[] vurdu = {false};
		v.halatUcuyor = true;
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(HALAT, "hiz") / 20, durum.blok(HALAT, "menzil"))
				.genislik(durum.blok(HALAT, "genislik") / 2)
				.maksIsabet(1)
				.gorsel(STIL_DD_CAPA, 0.9F)
				.isabet((e, m) -> {
					vurdu[0] = true;
					v.halatUcuyor = false;
					Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
					KitleKontrol.sersemlet(e, durum.tick(HALAT, "sersem"));
					// İkisi birbirine çekilir, ortada buluşur (0,9 sn)
					Vec3 orta = oyuncu.position().add(e.position()).scale(0.5);
					double yari = oyuncu.position().distanceTo(e.position()) / 2;
					int sure = Math.max(4, durum.tick(HALAT, "cekmeSure"));
					double hiz = Math.max(0.5, yari / sure * 1.8);
					Vec3 yonu = e.position().subtract(oyuncu.position());
					Vec3 duz = new Vec3(yonu.x, 0, yonu.z);
					duz = duz.lengthSqr() < 1.0E-4 ? Vec3.ZERO : duz.normalize();
					Hareket.surukle(e, orta.add(duz.scale(0.6)), hiz, sure + 10, null, null);
					Hareket.atil(oyuncu, orta.subtract(duz.scale(0.6)), hiz, sure + 10, null, null);
					GorselEfekt.bag(level, STIL_DD_ZINCIR, oyuncu, e, 0.25, sure);
					GorselEfekt.patlama(level, STIL_DD_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.0, 6);
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.5F, 0.6F);
				})
				.engellenince(p -> v.halatUcuyor = false)
				.bitince(p -> {
					v.halatUcuyor = false;
					if (vurdu[0]) return;
					Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
					if (duz.lengthSqr() < 1.0E-4) return;
					duz = duz.normalize();
					// Duvar: önü ve bir üstü katı → oyuncu duvara çekilir, bekleme ve mananın yarısı iade
					if (!Hedefleme.kati(level, p.add(duz.scale(0.6))) || !Hedefleme.kati(level, p.add(duz.scale(0.6)).add(0, 0.9, 0))) return;
					Vec3 nokta = p.subtract(duz.scale(0.8));
					Hareket.atil(oyuncu, new Vec3(nokta.x, oyuncu.getY(), nokta.z), durum.d(HALAT, "mcDuvarAtilmaHizi"), durum.tick(HALAT, "mcDuvarAtilmaSure"), null, null);
					double iade = durum.d(HALAT, "duvarIade");
					durum.sayaclar[HALAT] = (int) Math.round(durum.sayaclar[HALAT] * (1 - iade));
					if (durum.statlar != null) {
						durum.statlar.mana = Math.min(durum.statlar.maxMana(), durum.statlar.mana + durum.d(HALAT, "mana") * iade);
					}
					GorselEfekt.patlama(level, STIL_DD_ISABET, p, 1.0, 6);
					level.playSound(null, p.x, p.y, p.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 1.0F, 0.6F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.5F, 0.5F);
		return true;
	}

	// --- 2: Titanın Gazabı ---------------------------------------------------------------------------------------------

	private static boolean gazapAktif(ServerPlayer oyuncu, Veri v) {
		return v.wBitis > oyuncu.level().getGameTime() && Destek.kalkanKalan(oyuncu, "dd_w") > 0;
	}

	private boolean gazap(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(GAZAP, "sure");
		double miktar = durum.d(GAZAP, "kalkan") + durum.d(GAZAP, "kalkanCanOrani") * Hasar.lolCan(oyuncu);
		Destek.kalkan(oyuncu, (float) miktar, sure, "dd_w");
		if (v.wBitis > level.getGameTime()) GorselEfekt.bitir(level, v.wGorsel, oyuncu.position());
		v.wBitis = level.getGameTime() + sure;
		v.wGorsel = GorselEfekt.varlik(level, STIL_DD_KALKAN, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.0F);
		return true;
	}

	// --- 3: Girdap -----------------------------------------------------------------------------------------------------

	private boolean girdap(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.eTick = 0;
		v.eMerkez = oyuncu.position();
		v.eVurulan.clear();
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.5F, 0.6F);
		return true;
	}

	private void girdapTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		var y = durum.statlar.veri.yetenek(GIRDAP);
		var ic = y.dizi("dalgaIc");
		var dis = y.dizi("dalgaDis");
		int n = ic.size();
		double toplam = durum.d(GIRDAP, "sure") * 20;
		ServerLevel level = oyuncu.level();
		for (int i = 0; i < n; i++) {
			int zaman = n == 1 ? 0 : (int) Math.round(toplam * i / (n - 1));
			if (zaman != v.eTick) continue;
			double r0 = LolVeri.blok(ic.get(i).getAsDouble()), r1 = LolVeri.blok(dis.get(i).getAsDouble());
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, v.eMerkez, r1 + 1, 3)) {
				double d = Math.hypot(e.getX() - v.eMerkez.x, e.getZ() - v.eMerkez.z);
				double w = e.getBbWidth() / 2;
				if (d + w < r0 || d - w > r1) continue;
				boolean ilk = v.eVurulan.add(e);
				double h = ilk ? durum.d(GIRDAP, "hasar") + durum.ap() * durum.d(GIRDAP, "apOrani")
						: durum.d(GIRDAP, "ekHasar") + durum.ap() * durum.d(GIRDAP, "ekApOrani");
				Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
				KitleKontrol.yavaslatAzalan(e, durum.tick(GIRDAP, "yavasSure"), durum.d(GIRDAP, "yavas"));
			}
			GorselEfekt.patlama(level, STIL_DD_DALGA, v.eMerkez.add(0, 0.1, 0), r1, 10);
			level.playSound(null, v.eMerkez.x, v.eMerkez.y, v.eMerkez.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.0F, 0.7F + 0.2F * i);
		}
		if (++v.eTick > toplam + 1) v.eTick = -1;
	}

	// --- 4: Derinlik Bombası -------------------------------------------------------------------------------------------

	private boolean bomba(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, durum.blok(BOMBA, "menzil") + 1.2,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && !(e instanceof Yapi));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok_genel"));
			return false;
		}
		v.bomba = new Bomba(oyuncu.position(), hedef, Math.max(1, durum.tick(BOMBA, "gecikme")));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 0.6F, 1.4F);
		return true;
	}

	private void bombaTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Bomba b = v.bomba;
		ServerLevel level = oyuncu.level();
		if (!b.hedef.isAlive() || b.hedef.level() != level) {
			v.bomba = null;
			return;
		}
		if (b.gecikme > 0) {
			b.gecikme--;
			return;
		}
		b.yas++;
		// Hız: 275 birim/sn'den saniyede 466,67 birim artar
		double hizBirim = durum.d(BOMBA, "hiz") + durum.d(BOMBA, "ivme") * b.yas / 20.0;
		double adim = LolVeri.blok(hizBirim) / 20;
		Vec3 hedefYer = b.hedef.position();
		Vec3 fark = new Vec3(hedefYer.x - b.konum.x, 0, hedefYer.z - b.konum.z);
		double mesafe = fark.length();
		boolean kopma = mesafe > LolVeri.blok(durum.d(BOMBA, "kopma"));
		Vec3 yeni = mesafe <= adim ? new Vec3(hedefYer.x, b.konum.y, hedefYer.z) : b.konum.add(fark.scale(adim / mesafe));
		Vec3 zemin = Hedefleme.zemin(level, yeni, 2, 3);
		b.konum = zemin != null ? zemin : yeni;
		double r = durum.blok(BOMBA, "yaricap");
		// Yoldakiler: hasar + havaya kaldırma
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, b.konum, r + 0.3, 3)) {
			if (e == b.hedef || !b.vurulan.add(e)) continue;
			Hasar.yetenek(oyuncu, e, durum.d(BOMBA, "hasar") + durum.ap() * durum.d(BOMBA, "apOrani"), Hasar.Tur.BUYU);
			KitleKontrol.havayaKaldir(e, durum.tick(BOMBA, "havaSure"), 1.5);
			GorselEfekt.patlama(level, STIL_DD_PATLAMA, e.position(), 1.2, 12);
		}
		if (b.yas % 2 == 0) GorselEfekt.patlama(level, STIL_DD_SOK, b.konum, 1.0, 10);
		double varis = b.hedef.getBbWidth() / 2 + 0.4;
		if (mesafe <= adim + varis || kopma) {
			LivingEntity h = b.hedef;
			Hasar.yetenek(oyuncu, h, durum.d(BOMBA, "anaHasar") + durum.ap() * durum.d(BOMBA, "anaApOrani"), Hasar.Tur.BUYU);
			KitleKontrol.havayaKaldir(h, durum.tick(BOMBA, "havaSure"), 1.8);
			KitleKontrol.sersemlet(h, durum.tick(BOMBA, "sersem"));
			GorselEfekt.patlama(level, STIL_DD_PATLAMA, h.position(), 2.2, 18);
			level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 0.6F);
			level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.5F, 0.5F);
			v.bomba = null;
		}
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		// Çapa uçarken kımıldayamaz
		if (v.halatUcuyor) Hareket.hizVer(oyuncu, new Vec3(0, Math.min(0, oyuncu.getDeltaMovement().y), 0));
		v.pasifBekleme.values().removeIf(t -> t <= simdi);
		if (v.wBitis > simdi && Destek.kalkanKalan(oyuncu, "dd_w") <= 0) {
			v.wBitis = 0;
			GorselEfekt.bitir(level, v.wGorsel, oyuncu.position());
		}
		for (Iterator<Gecikmeli> it = v.gecikmeli.iterator(); it.hasNext();) {
			Gecikmeli g = it.next();
			if (g.zaman() > simdi) continue;
			it.remove();
			if (g.hedef().isAlive()) Hasar.procHasar(oyuncu, g.hedef(), g.hasar(), Hasar.Tur.BUYU);
		}
		if (v.eTick >= 0) girdapTick(oyuncu, durum, v);
		if (v.bomba != null) bombaTick(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		if (v.wBitis > oyuncu.level().getGameTime()) GorselEfekt.bitir(oyuncu.level(), v.wGorsel, oyuncu.position());
		v.gecikmeli.clear();
		v.bomba = null;
		v.halatUcuyor = false;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		return new int[4];
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static boolean halatUcuyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.halatUcuyor;
	}

	public static boolean bombaVar(PlayerState durum) {
		Veri v = durum.veri();
		return v.bomba != null;
	}
}
