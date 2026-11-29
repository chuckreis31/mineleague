package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GeciciDuvar;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.LolBirimi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Buz Trolü (Buz Trolü esinli): mavi tüylü, iri dişli, buzdan bir sopa taşıyan dağ trolü; başında kırık buz tacı.
 * <ul>
 *   <li>Pasif – Trol Haracı: yakında ölen düşman birim, azami canının bir yüzdesi kadar seni iyileştirir.</li>
 *   <li>1 – Isırık: sonraki vuruşun ek fiziksel hasar verir, hedefi bir an yavaşlatır; saldırı gücünü çalarsın.</li>
 *   <li>2 – Donmuş Diyar: yere buz alanı; içindeyken saldırı hızı, hareket hızı ve fazla iyileşme.</li>
 *   <li>3 – Buz Sütunu: kısa gecikmeyle geçilmez buz sütunu ({@link GeciciDuvar}); yakındakileri iter ve yavaşlatır.</li>
 *   <li>4 – Boyunduruk: bir şampiyonun canını, zırhını ve büyü direncini 4 sn boyunca emersin.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → buz_trolu}). Mermi yeteneği yok.
 */
@KayitSirasi(32)
@StilAraligi(value = 10020, boyut = 10)
public class BuzTrolu extends Champion {
	// Görsel stiller (10020-10029; çizimleri istemcide client/efekt/stil/BuzTroluEfektleri)
	public static final int STIL_BT_ISIRIK = 10021;     // Isırık: buzdan çene kapanışı (patlama)
	public static final int STIL_BT_ALAN = 10022;       // Donmuş Diyar: yerde buz alanı (yer, yarıçap)
	public static final int STIL_BT_SUTUN = 10023;      // Buz Sütunu dibi: kırağı halkası (yer, yarıçap)
	public static final int STIL_BT_BAG = 10024;        // Boyunduruk: hedeften trole akan buz bağı (bağ)
	public static final int STIL_BT_ZINCIR = 10025;     // Boyunduruk altındaki hedef: buz prangaları (varlık)
	public static final int STIL_BT_ISABET = 10026;     // buz kırığı (patlama)
	public static final int STIL_BT_UYARI = 10027;      // Buz Sütunu hazırlığı: yerde çatlayan buz (yer, yarıçap)
	/** 3B model özel klibi ({@code ModelAnimasyon.OZEL + n}; istemcide BuzTroluModeli): Q'nun güçlenen vuruşundaki ısırık. */
	public static final int ANIM_ISIRIK = 0;

	private static final int ISIRIK = 0, DIYAR = 1, SUTUN = 2, BOYUNDURUK = 3;

	public BuzTrolu() {
		super("buz_trolu", "Buz Trolü");
	}

	/** Süren Boyunduruk. */
	static final class Emme {
		final LivingEntity hedef;
		final double zirh0, bd0;
		int adim, sayac, bag;

		Emme(LivingEntity hedef, double zirh0, double bd0) {
			this.hedef = hedef;
			this.zirh0 = zirh0;
			this.bd0 = bd0;
		}
	}

	static final class Veri {
		long qBitis;
		Vec3 wMerkez;
		long wBitis;
		int wGorsel;
		Vec3 eMerkez;
		int eKalan = -1;
		Vec3 sutun;
		long sutunBitis;
		Emme emme;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Buzlu Kemirme", "Kırağı Zemini", "Ayaz Dikilitaşı", "Buzul Yağması"};
	}

	@Override
	public String rol() {
		return "Orman · Dövüşçü · Tank";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Leş İştahı",
				"Yakınında (1400 birim) ölen her düşman birim, azami canının %1,8-5,94'ü kadar seni iyileştirir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"7 sn içindeki sonraki vuruşun biraz uzağa uzanır: 10-90 (+%15-55 SG) ek fiziksel, hedef bir an %75 yavaşlar. 5 sn "
						+ "sen 20-40 saldırı gücü kazanırsın, hedef 10-20 kaybeder. (3,5 sn)",
				"Nişangahtaki yeri 8 sn dondurursun: buzun üstündeyken %30-110 saldırı hızı, %20-52 hareket hızı ve %25 fazla "
						+ "iyileşme. (18-14 sn)",
				"Çeyrek saniye sonra nişangahtaki yere 6 sn geçilmez buz sütunu dikilir: yakındaki düşmanlar dışarı itilir ve "
						+ "sütunun yakınında %34-50 yavaşlar. (21-15 sn)",
				"Nişangahtaki şampiyonun azami canının %20-30'unu (+100 YG başına %2) 4 sn'de emersin (çeyreği anında), o kadar "
						+ "iyileşirsin. Zırhının ve büyü direncinin %40'ını çalarsın (yarısı anında); 4 sn daha sürer. (120-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case DIYAR -> Nisan.alan(lolBlok(DIYAR, "menzil"), lolBlok(DIYAR, "yaricap"));
			case SUTUN -> Nisan.alan(lolBlok(SUTUN, "menzil"), lolBlok(SUTUN, "yaricap"));
			case BOYUNDURUK -> Nisan.hedef(lolBlok(BOYUNDURUK, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case ISIRIK -> 70;
			case DIYAR -> 18 * 20;
			case SUTUN -> 21 * 20;
			case BOYUNDURUK -> 120 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case ISIRIK -> isirik(oyuncu, durum, v);
			case DIYAR -> diyar(oyuncu, durum, v);
			case SUTUN -> sutun(oyuncu, durum, v);
			case BOYUNDURUK -> boyunduruk(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Trol Haracı --------------------------------------------------------------------------------------------------

	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (olen.level().getServer() == null || olen instanceof Yapi || olen instanceof com.kuzencraft.sampiyonlar.mac.Totem) return;
		for (ServerPlayer p : olen.level().getServer().getPlayerList().getPlayers()) {
			if (p == olen || !p.isAlive() || p.isSpectator() || p.level() != olen.level() || p.isAlliedTo(olen)) continue; // maçta ölü = izleyici
			PlayerState d = AbilityManager.durumVarsa(p, this);
			if (d == null || d.statlar == null) continue;
			var ps = d.statlar.veri.pasif;
			double r = LolVeri.blok(ps.d("yaricap"));
			if (p.distanceToSqr(olen) > r * r) continue;
			double oran = LolVeri.seviyeArasi(ps.d("canOrani", 1), ps.d("canOrani", 2), d.statlar.seviye);
			Destek.iyilestir(p, (float) (oran * Hasar.lolCan(olen)));
		}
	}

	// --- 1: Isırık -----------------------------------------------------------------------------------------------------------

	private boolean isirik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.qBitis = oyuncu.level().getGameTime() + durum.tick(ISIRIK, "pencere");
		if (durum.statlar != null) durum.statlar.sonrakiSaldiri = 0; // saldırı zamanlayıcısı sıfırlanır
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.PLAYERS, 0.8F, 1.3F);
		return true;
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
		Veri v = durum.veri();
		return v.qBitis > oyuncu.level().getGameTime() ? durum.blok(ISIRIK, "ekMenzil") : 0;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.qBitis <= simdi || hedef instanceof Yapi || durum.statlar == null) return;
		v.qBitis = 0;
		double h = durum.d(ISIRIK, "hasar") + durum.ad() * durum.d(ISIRIK, "adOrani");
		Hasar.procHasar(oyuncu, hedef, h, Hasar.Tur.FIZIKSEL);
		int sure = durum.tick(ISIRIK, "sure");
		if (hedef.isAlive()) KitleKontrol.yavaslat(hedef, Math.max(2, durum.tick(ISIRIK, "yavasSure")), durum.d(ISIRIK, "yavas"));
		durum.statlar.geciciEkle("ad", "bt_q", durum.d(ISIRIK, "adKazanc"), sure, simdi);
		Statlar hs = Hasar.statlar(hedef);
		if (hs != null) hs.geciciEkle("ad", "bt_q_calinan", -durum.d(ISIRIK, "adAzaltma"), sure, simdi);
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_ISIRIK, 0);
		GorselEfekt.patlama(level, STIL_BT_ISIRIK, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 1.6, 10);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.2F, 0.8F);
	}

	// --- 2: Donmuş Diyar -----------------------------------------------------------------------------------------------------

	private static Vec3 yerSec(ServerPlayer oyuncu, double menzil) {
		Vec3 yer = Hedefleme.yereNisan(oyuncu, menzil + 2);
		if (yer == null) return null;
		Vec3 fark = new Vec3(yer.x - oyuncu.getX(), 0, yer.z - oyuncu.getZ());
		if (fark.length() > menzil) {
			Vec3 k = oyuncu.position().add(fark.normalize().scale(menzil));
			Vec3 z = Hedefleme.zemin(oyuncu.level(), new Vec3(k.x, yer.y + 1, k.z), 3, 8);
			if (z != null) yer = z;
		}
		return yer;
	}

	private boolean diyar(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 yer = yerSec(oyuncu, durum.blok(DIYAR, "menzil"));
		if (yer == null) return false;
		int sure = durum.tick(DIYAR, "sure");
		if (v.wGorsel != 0) GorselEfekt.bitir(level, v.wGorsel, yer);
		v.wMerkez = yer;
		v.wBitis = level.getGameTime() + sure;
		v.wGorsel = GorselEfekt.yer(level, STIL_BT_ALAN, yer, durum.blok(DIYAR, "yaricap"), sure);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	// --- 3: Buz Sütunu -------------------------------------------------------------------------------------------------------

	private boolean sutun(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.eKalan >= 0) return false;
		Vec3 yer = yerSec(oyuncu, durum.blok(SUTUN, "menzil"));
		if (yer == null) return false;
		v.eMerkez = yer;
		v.eKalan = Math.max(0, durum.tick(SUTUN, "gecikme"));
		GorselEfekt.yer(oyuncu.level(), STIL_BT_UYARI, yer, durum.blok(SUTUN, "sutunYaricap"), v.eKalan + 4);
		return true;
	}

	private void sutunDik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 m = v.eMerkez;
		double rs = durum.blok(SUTUN, "sutunYaricap"), itme = durum.blok(SUTUN, "itme");
		int sure = durum.tick(SUTUN, "sure");
		// Düşmanlar sütunun çevresine itilir (LoL: merkezden 225 birime kadar)
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, itme + 0.5, 3)) {
			Vec3 fark = new Vec3(e.getX() - m.x, 0, e.getZ() - m.z);
			Vec3 dis = fark.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, oyuncu.getYRot()) : fark.normalize();
			Vec3 hedef = new Vec3(m.x, e.getY(), m.z).add(dis.scale(itme + e.getBbWidth() / 2 + 0.3));
			if (fark.length() < rs + 0.5) Hareket.yerlestir(e, new Vec3(m.x + dis.x * (rs + 1.0), e.getY(), m.z + dis.z * (rs + 1.0)));
			Hareket.surukle(e, hedef, durum.d(SUTUN, "mcItmeHizi"), durum.tick(SUTUN, "mcItmeSure"), null, null);
		}
		// Sütunun yerindeki başka birimler (dostlar, kendin) kenara çekilir
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(m, m).inflate(rs + 0.5, 3, rs + 0.5), LivingEntity::isAlive)) {
			Vec3 fark = new Vec3(e.getX() - m.x, 0, e.getZ() - m.z);
			if (fark.length() >= rs + 0.4) continue;
			Vec3 dis = fark.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : fark.normalize();
			Hareket.yerlestir(e, new Vec3(m.x + dis.x * (rs + 0.8), e.getY(), m.z + dis.z * (rs + 0.8)));
		}
		List<BlockPos> yerler = new ArrayList<>();
		int r = (int) Math.ceil(rs);
		int y0 = (int) Math.floor(m.y + 1.0E-3);
		int yuk = (int) Math.round(durum.d(SUTUN, "sutunYukseklik"));
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				double x = Math.floor(m.x) + dx + 0.5, z = Math.floor(m.z) + dz + 0.5;
				if ((x - m.x) * (x - m.x) + (z - m.z) * (z - m.z) > rs * rs) continue;
				for (int dy = 0; dy < yuk; dy++) yerler.add(new BlockPos((int) Math.floor(x), y0 + dy, (int) Math.floor(z)));
			}
		}
		GeciciDuvar.koy(level, yerler, Blocks.PACKED_ICE.defaultBlockState(), sure, null);
		v.sutun = m;
		v.sutunBitis = level.getGameTime() + sure;
		GorselEfekt.yer(level, STIL_BT_SUTUN, m, durum.blok(SUTUN, "yaricap"), sure);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 2.0F, 0.5F);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6F, 0.6F);
	}

	// --- 4: Boyunduruk -------------------------------------------------------------------------------------------------------

	private boolean boyunduruk(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(BOYUNDURUK, "menzil");
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, menzil + 1.2,
				le -> KitleKontrol.dusmanMi(oyuncu, le) && Katilim.sampiyonMu(le));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok",
					com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, BOYUNDURUK)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		if (v.emme != null) emmeBitir(level, v);
		Statlar hs = Hasar.statlar(hedef);
		double z0 = hs != null ? hs.zirh() : hedef instanceof LolBirimi b ? b.zirh() : 0;
		double b0 = hs != null ? hs.buyuDirenci() : hedef instanceof LolBirimi b ? b.buyuDirenci() : 0;
		Emme em = new Emme(hedef, Math.max(0, z0), Math.max(0, b0));
		v.emme = em;
		double can = Hasar.lolCan(hedef), ap = durum.ap();
		double ilk = (durum.d(BOYUNDURUK, "ilkOran") + ap * durum.d(BOYUNDURUK, "ilkApOrani")) * can;
		Hasar.yetenek(oyuncu, hedef, ilk, Hasar.Tur.BUYU);
		Destek.iyilestir(oyuncu, (float) ilk);
		direncCal(oyuncu, durum, em);
		int sure = durum.tick(BOYUNDURUK, "sure");
		em.bag = GorselEfekt.bag(level, STIL_BT_BAG, hedef, oyuncu, 0.5, sure);
		GorselEfekt.varlik(level, STIL_BT_ZINCIR, hedef, 1, sure);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.5F, 0.6F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.PLAYERS, 1.2F, 0.6F);
		return true;
	}

	/** Zırh/büyü direnci azaltması (hedef) ve kazancı (trol): %20 + saniyede %5, emme bitince 4 sn daha. */
	private void direncCal(ServerPlayer oyuncu, PlayerState durum, Emme em) {
		long simdi = oyuncu.level().getGameTime();
		double oran = durum.d(BOYUNDURUK, "direncIlk") + durum.d(BOYUNDURUK, "direncTik") * em.adim;
		int kalan = durum.tick(BOYUNDURUK, "sure") - em.adim * 20 + durum.tick(BOYUNDURUK, "kalmaSure");
		Statlar hs = Hasar.statlar(em.hedef);
		if (hs != null) {
			hs.geciciEkle("zirh", "bt_r_azalt", -oran * em.zirh0, kalan, simdi);
			hs.geciciEkle("buyuDirenci", "bt_r_azalt_bd", -oran * em.bd0, kalan, simdi);
		}
		if (durum.statlar != null) {
			durum.statlar.geciciEkle("zirh", "bt_r", oran * em.zirh0, kalan, simdi);
			durum.statlar.geciciEkle("buyuDirenci", "bt_r_bd", oran * em.bd0, kalan, simdi);
		}
	}

	private static void emmeBitir(ServerLevel level, Veri v) {
		if (v.emme == null) return;
		if (v.emme.bag != 0) GorselEfekt.bitir(level, v.emme.bag, v.emme.hedef.position());
		v.emme = null;
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.qBitis > 0 && v.qBitis <= simdi) v.qBitis = 0;
		// Donmuş Diyar: içindeyken güçlenme
		if (v.wMerkez != null) {
			if (v.wBitis <= simdi) {
				v.wMerkez = null;
			} else {
				double r = durum.blok(DIYAR, "yaricap");
				double dx = oyuncu.getX() - v.wMerkez.x, dz = oyuncu.getZ() - v.wMerkez.z;
				if (dx * dx + dz * dz <= r * r && Math.abs(oyuncu.getY() - v.wMerkez.y) < 4) {
					durum.statlar.geciciEkle("saldiriHizi", "bt_w", durum.d(DIYAR, "saldiriHizi"), 5, simdi);
					durum.statlar.geciciEkle("hareket", "bt_w_hiz", durum.d(DIYAR, "hareket"), 5, simdi);
					durum.statlar.geciciEkle("iyilesmeGucu", "bt_w_iyilesme", durum.d(DIYAR, "iyilesme"), 5, simdi);
				}
			}
		}
		// Buz Sütunu: gecikme, sonra yakındaki düşmanlar yavaşlar
		if (v.eKalan >= 0 && v.eKalan-- == 0) sutunDik(oyuncu, durum, v);
		if (v.sutun != null) {
			if (v.sutunBitis <= simdi) {
				v.sutun = null;
			} else if (simdi % 5 == 0) {
				for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, v.sutun, durum.blok(SUTUN, "yaricap"), 4)) {
					KitleKontrol.yavaslat(e, 7, durum.d(SUTUN, "yavas"));
				}
			}
		}
		// Boyunduruk: saniyede bir emme
		Emme em = v.emme;
		if (em != null) {
			if (!em.hedef.isAlive() || em.hedef.level() != level) {
				emmeBitir(level, v);
			} else if (++em.sayac % 20 == 0) {
				em.adim++;
				double ap = durum.ap();
				double h = (durum.d(BOYUNDURUK, "saniyelikOran") + ap * durum.d(BOYUNDURUK, "saniyelikApOrani")) * Hasar.lolCan(em.hedef);
				Hasar.yetenek(oyuncu, em.hedef, h, Hasar.Tur.BUYU);
				Destek.iyilestir(oyuncu, (float) h);
				direncCal(oyuncu, durum, em);
				GorselEfekt.patlama(level, STIL_BT_ISABET, em.hedef.position().add(0, em.hedef.getBbHeight() * 0.6, 0), 1.0, 8);
				if (em.adim >= durum.tick(BOYUNDURUK, "sure") / 20) emmeBitir(level, v);
			}
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		emmeBitir(oyuncu.level(), v);
		v.wMerkez = null;
		v.sutun = null;
		v.eKalan = -1;
		v.qBitis = 0;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, v.emme != null ? 1 : 0};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static boolean isirikAktif(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.qBitis > oyuncu.level().getGameTime();
	}

	public static boolean emiyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.emme != null;
	}

	public static Vec3 sutunYeri(PlayerState durum) {
		Veri v = durum.veri();
		return v.sutun;
	}
}
