package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Demir Boynuz (Alistar esinli): burnunda kırık zincir halkası, boynuzlarına demir kakılmış dev bir boğa-adam; eski bir
 * arenadan kaçmış, artık zincirleri kıranları korur.
 * <ul>
 *   <li>Pasif – Zafer Kükremesi: sersemlettiği/savurduğu düşman şampiyonlar ve yakında ölen düşman birimler yük verir;
 *       7 yükte (ya da yakında düşman şampiyon ölünce) kükrer, kendini ve yakındaki dostları iyileştirir.</li>
 *   <li>1 – Ezme: yere vurur; çevredekiler havaya kalkar ve sersemler. Kafa Atma sırasında basılırsa varışta vurur.</li>
 *   <li>2 – Kafa Atma: nişangahtaki düşmana atılır, onu geri savurup sersemletir.</li>
 *   <li>3 – Çiğneme: 5 sn çevresini ezer; şampiyona değen her ezişte yük, 5 yükte sonraki vuruşu sersemletir.</li>
 *   <li>4 – Kırılmaz İrade: kitle kontrolünü temizler, 7 sn aldığı hasar büyük ölçüde azalır.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → demir_boynuz}).
 */
@KayitSirasi(49)
@StilAraligi(16200)
public class DemirBoynuz extends Champion {
	// Görsel stiller (16200-16299; çizimleri istemcide client/efekt/stil/DemirBoynuzEfektleri)
	public static final int STIL_DB_EZME = 16201;       // Ezme: yerde çatlayan şok dalgası (patlama, boyut = yarıçap)
	public static final int STIL_DB_KAFA = 16202;       // Kafa Atma: önde boynuz parıltısı, toz izi (varlık)
	public static final int STIL_DB_EZIS = 16203;       // Çiğneme: ayak çevresinde dönen toz halkası (varlık, boyut = yarıçap)
	public static final int STIL_DB_YUK = 16204;        // Çiğneme yükü: başın üstünde nal işaretleri (varlık, boyut = yük)
	public static final int STIL_DB_IRADE = 16205;      // Kırılmaz İrade: gövdede altın-kızıl öfke halesi (varlık)
	public static final int STIL_DB_KUKREME = 16206;    // Zafer Kükremesi: yeşil şifa dalgası (patlama, boyut = yarıçap)
	public static final int STIL_DB_TOZ = 16207;        // toz ve taş kırığı (patlama)

	private static final int EZME = 0, KAFA = 1, CIGNEME = 2, IRADE = 3;

	public DemirBoynuz() {
		super("demir_boynuz", "Alistar");
	}

	static final class Veri {
		int yuk;
		long kukremeHazir;
		boolean wAtiliyor, qBekliyor;
		LivingEntity wHedef;
		Vec3 wYon;
		int eKalan, eSayac, eGorsel;
		int eYuk;
		long eGucBitis;
		int eYukGorsel;
		long rBitis;
		int rGorsel;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Ezme", "Kafa Atma", "Çiğneme", "Kırılmaz İrade"};
	}

	@Override
	public String rol() {
		return "Destek · Tank";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Zafer Kükremesi",
				"Sersemlettiğin ya da yerinden ettiğin her düşman şampiyon ve yakında ölen her düşman minyon/canavar 1 yük verir. "
						+ "7 yükte ya da yakında bir düşman şampiyon ölünce kükrersin: azami canının %5'i kadar iyileşirsin, yakındaki "
						+ "dost şampiyonlar azami canlarının %7'si kadar iyileşir (3 sn'de bir)."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Yere vurursun: çevrendeki düşmanlar 60-220 (+%80 YG) büyü alır, 1 sn havaya kalkar ve sersemler. Boynuz Toslaması "
						+ "sırasında basarsan vardığında vurursun. (14-10 sn)",
				"Nişangahtaki düşmana atılırsın: 55-275 (+%100 YG) büyü alır, geriye savrulur ve 0,75 sn sersemler (Toynak Sarsıntısı ile "
						+ "birlikte daha kısa savrulur). (14-10 sn)",
				"5 sn çevreni ezersin: 0,5 sn'de bir 8-20 (+%7 YG) büyü. Şampiyona değen her eziş 1 yük; 5 yükte 6 sn içinde düşman "
						+ "şampiyona sonraki vuruşun 20-275 ek büyü verir ve 1 sn sersemletir. (12-10 sn)",
				"Üstündeki bütün kitle kontrolü kalkar; 7 sn aldığın hasar %55-75 azalır. (120-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case EZME -> Nisan.cevre(lolBlok(EZME, "yaricap"));
			case KAFA -> Nisan.hedef(lolBlok(KAFA, "menzil"));
			case CIGNEME -> Nisan.cevre(lolBlok(CIGNEME, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case EZME, KAFA -> 14 * 20;
			case CIGNEME -> 12 * 20;
			case IRADE -> 120 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). W hedefe atılma. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == KAFA;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case EZME -> ezme(oyuncu, durum, v);
			case KAFA -> kafaAtma(oyuncu, durum, v);
			case CIGNEME -> cigneme(oyuncu, durum, v);
			case IRADE -> irade(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Zafer Kükremesi ----------------------------------------------------------------------------------------------

	private void yukEkle(ServerPlayer oyuncu, PlayerState durum, Veri v, int n) {
		if (durum.statlar == null) return;
		int enCok = (int) durum.statlar.veri.pasif.d("yiginEnCok");
		v.yuk = Math.min(enCok, v.yuk + n);
		if (v.yuk >= enCok) kukre(oyuncu, durum, v);
	}

	/** Bir düşman birimini sersemletti/yerinden etti: şampiyonsa 1 yük. */
	private void kkVerdi(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity e) {
		if (Katilim.sampiyonMu(e)) yukEkle(oyuncu, durum, v, 1);
	}

	private void kukre(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (simdi < v.kukremeHazir || durum.statlar == null) return; // yük birikmeye devam eder; bekleme bitince kükrer
		var p = durum.statlar.veri.pasif;
		v.yuk = 0;
		v.kukremeHazir = simdi + Math.round(p.d("bekleme") * 20);
		Destek.iyilestir(oyuncu, (float) (oyuncu.getMaxHealth() * p.d("kendiIyilesme")));
		double r = LolVeri.blok(p.d("yaricap"));
		for (LivingEntity d : KitleKontrol.alandakiDostlar(oyuncu, oyuncu.position(), r, 4)) {
			if (d == oyuncu || !Katilim.sampiyonMu(d)) continue;
			Destek.iyilestir(d, (float) (Hasar.lolCan(d) * p.d("dostIyilesme")));
		}
		GorselEfekt.patlama(level, STIL_DB_KUKREME, oyuncu.position(), Math.min(r, 8), 16);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.5F, 1.0F);
	}

	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(olen.level() instanceof ServerLevel level) || olen instanceof Yapi) return;
		for (ServerPlayer p : level.players()) {
			PlayerState s = AbilityManager.durumVarsa(p, this);
			if (s == null || s.statlar == null || olen == p || p.isSpectator() || p.isAlliedTo(olen)) continue; // maçta ölü = izleyici
			if (p.distanceTo(olen) > LolVeri.blok(s.statlar.veri.pasif.d("yaricap"))) continue;
			Veri v = s.veri();
			if (Katilim.sampiyonMu(olen) || olen instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar) {
				// LoL: yakında düşman şampiyon ya da epik canavar ölünce hemen kükrer (beklemedeyse 7 yüke çıkar)
				v.yuk = (int) s.statlar.veri.pasif.d("yiginEnCok");
				kukre(p, s, v);
			} else if (olen instanceof com.kuzencraft.sampiyonlar.mac.Minyon || olen instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari) {
				yukEkle(p, s, v, 1);
			}
		}
	}

	// --- 1: Ezme -------------------------------------------------------------------------------------------------------------

	private boolean ezme(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.wAtiliyor) {
			// LoL: Kafa Atma sırasında tamponlanır, varışta (bulunduğu yerde) patlar
			v.qBekliyor = true;
			return true;
		}
		ezmePatlat(oyuncu, durum, v);
		return true;
	}

	private void ezmePatlat(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(EZME, "yaricap");
		double hasar = durum.d(EZME, "hasar") + durum.ap() * durum.d(EZME, "apOrani");
		int sure = durum.tick(EZME, "sure");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			if (!e.isAlive()) continue;
			KitleKontrol.havayaKaldir(e, sure, 1.4);
			KitleKontrol.sersemlet(e, sure);
			kkVerdi(oyuncu, durum, v, e);
		}
		GorselEfekt.patlama(level, STIL_DB_EZME, oyuncu.position(), r, 14);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.2F, 0.5F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.2F);
	}

	// --- 2: Kafa Atma --------------------------------------------------------------------------------------------------------

	private boolean kafaAtma(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.wAtiliyor) return false;
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, durum.blok(KAFA, "menzil") + 1.0);
		if (hedef == null || hedef instanceof Yapi) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok", Ceviri.yetenekAdi(this, KAFA)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		double hiz = durum.blok(KAFA, "hiz") / 20;
		int maks = (int) Math.ceil(oyuncu.distanceTo(hedef) / hiz) + 10;
		v.wAtiliyor = true;
		v.wHedef = hedef;
		// Savurma yönü atılma yönü (varışta iç içe geçince hedef-oyuncu farkı ters dönebilir)
		Vec3 fark = hedef.position().subtract(oyuncu.position());
		fark = new Vec3(fark.x, 0, fark.z);
		v.wYon = fark.lengthSqr() < 1.0E-4 ? null : fark.normalize();
		GorselEfekt.varlik(level, STIL_DB_KAFA, oyuncu, 1, maks);
		Hareket.atil(oyuncu, hedef, hiz, maks, x -> kafaVaris(oyuncu, durum, v), null);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.PLAYERS, 1.5F, 0.8F);
		return true;
	}

	private void kafaVaris(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity h = v.wHedef;
		v.wAtiliyor = false;
		v.wHedef = null;
		boolean kombin = v.qBekliyor;
		v.qBekliyor = false;
		if (kombin) ezmePatlat(oyuncu, durum, v);
		if (h == null || !h.isAlive() || !KitleKontrol.dusmanMi(oyuncu, h)) return;
		// LoL: hasar ve itme yalnız hedef varışta 400 birim içindeyse
		if (oyuncu.distanceTo(h) - h.getBbWidth() / 2 > durum.blok(KAFA, "varisMenzil")) return;
		ServerLevel level = oyuncu.level();
		Hasar.yetenek(oyuncu, h, durum.d(KAFA, "hasar") + durum.ap() * durum.d(KAFA, "apOrani"), Hasar.Tur.BUYU);
		if (!h.isAlive()) return;
		Vec3 yon = v.wYon;
		if (yon == null) {
			Vec3 b = oyuncu.getLookAngle();
			yon = new Vec3(b.x, 0, b.z).normalize();
		}
		double mesafe = durum.blok(KAFA, kombin ? "kombinItme" : "itme");
		int itmeSure = Math.max(1, durum.tick(KAFA, "itmeSure"));
		int sersem = durum.tick(KAFA, "sersem");
		KitleKontrol.sersemlet(h, sersem);
		Hareket.surukle(h, h.position().add(yon.scale(mesafe)), mesafe / itmeSure, itmeSure + 6, null, null);
		kkVerdi(oyuncu, durum, v, h);
		GorselEfekt.patlama(level, STIL_DB_TOZ, h.position().add(0, h.getBbHeight() * 0.5, 0), 1.6, 10);
		level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 1.0F, 0.6F);
	}

	// --- 3: Çiğneme ----------------------------------------------------------------------------------------------------------

	private boolean cigneme(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		if (v.eKalan > 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		v.eKalan = durum.tick(CIGNEME, "sure");
		v.eSayac = 0;
		v.eGorsel = GorselEfekt.varlik(level, STIL_DB_EZIS, oyuncu, durum.blok(CIGNEME, "yaricap"), v.eKalan);
		return true;
	}

	private void cignemeTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.eKalan <= 0) return;
		int aralik = Math.max(1, durum.tick(CIGNEME, "aralik"));
		if (v.eSayac++ % aralik == 0) {
			ServerLevel level = oyuncu.level();
			double h = durum.d(CIGNEME, "hasar") + durum.ap() * durum.d(CIGNEME, "apOrani");
			boolean sampiyon = false;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), durum.blok(CIGNEME, "yaricap"), 3)) {
				Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
				if (Katilim.sampiyonMu(e)) sampiyon = true;
			}
			int enCok = (int) durum.d(CIGNEME, "yiginEnCok");
			if (sampiyon && v.eYuk < enCok) {
				v.eYuk++;
				GorselEfekt.bitir(level, v.eYukGorsel, oyuncu.position());
				if (v.eYuk >= enCok) {
					int sure = durum.tick(CIGNEME, "guclenmeSure");
					v.eGucBitis = level.getGameTime() + sure;
					v.eYukGorsel = GorselEfekt.varlik(level, STIL_DB_YUK, oyuncu, v.eYuk, sure);
					level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.6F, 1.6F);
				} else {
					v.eYukGorsel = GorselEfekt.varlik(level, STIL_DB_YUK, oyuncu, v.eYuk, v.eKalan + 20);
				}
			}
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.PLAYERS, 0.7F, 1.2F);
		}
		if (--v.eKalan == 0 && v.eGucBitis <= oyuncu.level().getGameTime()) {
			// Güçlenmeden bitti: yükler gider
			v.eYuk = 0;
			GorselEfekt.bitir(oyuncu.level(), v.eYukGorsel, oyuncu.position());
		}
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		if (v.eGucBitis <= level.getGameTime() || durum.statlar == null || !Katilim.sampiyonMu(hedef) || hedef instanceof Yapi) return;
		v.eGucBitis = 0;
		v.eYuk = 0;
		GorselEfekt.bitir(level, v.eYukGorsel, oyuncu.position());
		var j = durum.statlar.veri.yetenek(CIGNEME).dizi("vurusHasar");
		double ek = LolVeri.seviyeArasi(j.get(0).getAsDouble(), j.get(1).getAsDouble(), durum.statlar.seviye);
		Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.BUYU);
		if (hedef.isAlive()) {
			KitleKontrol.sersemlet(hedef, durum.tick(CIGNEME, "sersem"));
			kkVerdi(oyuncu, durum, v, hedef);
		}
		GorselEfekt.patlama(level, STIL_DB_TOZ, hedef.position().add(0, hedef.getBbHeight() * 0.5, 0), 1.8, 10);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8F, 0.8F);
	}

	// --- 4: Kırılmaz İrade ---------------------------------------------------------------------------------------------------

	private boolean irade(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return false;
		ServerLevel level = oyuncu.level();
		KitleKontrol.arindir(oyuncu);
		int sure = durum.tick(IRADE, "sure");
		durum.statlar.geciciEkle("hasarAzaltma", "db_r", durum.d(IRADE, "azaltma"), sure, level.getGameTime());
		if (v.rBitis > level.getGameTime()) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		v.rBitis = level.getGameTime() + sure;
		v.rGorsel = GorselEfekt.varlik(level, STIL_DB_IRADE, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 2.0F, 0.6F);
		return true;
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		// Atılma engele takılıp zaman aşımına uğradıysa (varinca çağrılmaz) tamponlanan Ezme yine patlar
		if (v.wAtiliyor && !Hareket.atiliyorMu(oyuncu)) {
			v.wAtiliyor = false;
			v.wHedef = null;
			if (v.qBekliyor) {
				v.qBekliyor = false;
				ezmePatlat(oyuncu, durum, v);
			}
		}
		cignemeTick(oyuncu, durum, v);
		// 7 yük birikti ama kükreme beklemedeydi: bekleme bitince kükrer
		if (durum.statlar != null && v.yuk >= (int) durum.statlar.veri.pasif.d("yiginEnCok")) kukre(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		if (durum.statlar != null) durum.statlar.geciciKaldir("db_r");
		if (v.eKalan > 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
		if (v.rBitis > level.getGameTime()) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		GorselEfekt.bitir(level, v.eYukGorsel, oyuncu.position());
		v.eKalan = 0;
		v.eYuk = 0;
		v.eGucBitis = 0;
		v.wAtiliyor = false;
		v.qBekliyor = false;
	}

	/** Ölünce yarıda kalan Kafa Atma ve tamponlanan Ezme biter (yoksa dirilince üste patlardı). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		v.wAtiliyor = false;
		v.wHedef = null;
		v.qBekliyor = false;
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		return ((Veri) durum.veri()).yuk;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return Ceviri.istemcide("sampiyonlar.yuk.demir_boynuz", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, v.eKalan, 0};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static int yuk(PlayerState durum) {
		return durum.veri instanceof Veri v ? v.yuk : -1;
	}

	public static void yukAyarla(PlayerState durum, int yuk) {
		if (durum.veri instanceof Veri v) v.yuk = yuk;
	}

	public static int cignemeYuku(PlayerState durum) {
		return durum.veri instanceof Veri v ? v.eYuk : -1;
	}

	public static boolean guclu(PlayerState durum, long simdi) {
		return durum.veri instanceof Veri v && v.eGucBitis > simdi;
	}

	/** Pasif yuvasının beklemesi (Ar-Ge 23 A17): {kalan, toplam} tick. */
	@Override
	public int[] pasifBeklemesi(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null || !(durum.veri instanceof Veri v)) return PASIF_BEKLEMESIZ;
		return kalanBekleme(v.kukremeHazir, oyuncu.level().getGameTime(), Math.round(durum.statlar.veri.pasif.d("bekleme") * 20));
	}
}
