package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Hareket yardımcıları: anlık hız, birkaç tick süren atılma, ışınlanma (blink), çekme.
 * <p>
 * ⚠️ Minecraft 26.x: oyuncuya hız vermek için {@code needsSync} yetmez, {@code syncVelocity} da gerekir
 * ({@link #hizVer} ikisini de yapar). Hız verirken her zaman bunu kullan.
 */
public final class Hareket {
	private Hareket() {}

	/**
	 * Atılmanın varışsız bitme sebebi ({@link #kesilince}). LoL: kesilen atılmanın varış etkisi olmaz (wiki Dash, knockdown:
	 * "has its dash or displacement interrupted and is placed on the ground instantly").
	 */
	public enum Kesilme {
		/** {@link AtilmaEngeli}: atılma kesici (Sarsılmaz Duruş). */
		ENGEL,
		/** Birim öldü, dünyadan kalktı ya da izleyici oldu ({@link AbilityManager#oyuncuOldu} dahil). */
		OLUM,
		/** Aynı birim yeni bir atılmaya başladı; eskisi yerini verdi. */
		YENI_ATILMA,
		/** Birimin kendi ışınlanması ({@link #isinlan} ...) kendi atılmasını bitirdi. */
		ISINLANMA,
		/** Kod {@link #durdur} çağırdı (yolda çarpma, yutulma, ölüm ertelemesi...). */
		DURDURMA,
		/** Hedef varlık öldü ya da başka boyuta geçti. */
		HEDEF_YOK,
		/** Süre bitti, hedefe varılamadı (duvar, takılma). */
		SURE,
		/** {@code iz} geri çağrısı hata verdi. */
		HATA
	}

	/** Atılma: her tick hedefe doğru hız verir; varınca ya da süre bitince durur. */
	private static final class Atilma {
		final LivingEntity kim;
		final Entity hedefVarlik;
		final Vec3 hedefNokta;
		final double hiz;
		final double varisMesafesi;
		int kalan;
		final Consumer<LivingEntity> varinca;
		final Consumer<Vec3> iz;
		/** Varışsız biterse ({@link #kesilince}); null olabilir. */
		Consumer<Kesilme> kesilince;
		/** Varış ya da kesilme bildirildi mi (ikinci bildirim olmasın)? */
		boolean bitti;
		/** Birimin kendi atılması mı ({@link #atil}; {@link AtilmaEngeli} durdurabilir)? Sürükleme değil. */
		boolean kendi;
		/** Duvar aşan atılma ({@link #atilDuvarAsar}): sıradaki duvar geçişleri, başlangıç ve yatay doğrultu. */
		java.util.ArrayDeque<DuvarAsimi.Gecis> gecisler;
		Vec3 gecisBas, gecisYon;
		/** Yay atılması ({@link #atilYay}): başlangıç, iniş, tepe yüksekliği (blok), adım ve toplam adım (tick). */
		Vec3 yayBas, yaySon;
		double yayTepe;
		int yayAdim, yayToplam;

		Atilma(LivingEntity kim, Entity hedefVarlik, Vec3 hedefNokta, double hiz, double varisMesafesi, int kalan,
				Consumer<LivingEntity> varinca, Consumer<Vec3> iz) {
			this.kim = kim;
			this.hedefVarlik = hedefVarlik;
			this.hedefNokta = hedefNokta;
			this.hiz = hiz;
			this.varisMesafesi = varisMesafesi;
			this.kalan = kalan;
			this.varinca = varinca;
			this.iz = iz;
		}
	}

	private static final Map<LivingEntity, Atilma> ATILMALAR = new HashMap<>();
	/**
	 * Oyuncu → sunucunun "çok hızlı hareket etti" denetimini atladığı son oyun zamanı. Gecikmeli bağlantıda (VPN) bir
	 * atılmanın hareket paketleri tek tick'te topluca gelir; 5'ten fazlaysa vanilla izin payını 10 bloğa indirir ve
	 * oyuncuyu atılmanın başına geri ışınlar ("moved too quickly"). Modun verdiği hızlarda bu denetim kapanır.
	 */
	private static final Map<java.util.UUID, Long> SERBEST = new HashMap<>();
	/** Hız verildikten sonra denetimin kapalı kaldığı süre: geciken paket yığınları da gelsin (tick). */
	private static final int SERBEST_PAY = 60;

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Atilma a : new ArrayList<>(ATILMALAR.values())) {
				if (!atilmaTick(a)) ATILMALAR.remove(a.kim, a);
			}
			if (server.getTickCount() % 200 == 0) SERBEST.values().removeIf(t -> t < server.getTickCount());
		});
		// Pay sunucunun tick sayacıyla tutulur; yeni açılan sunucuda (tek oyunculu dünya, test) sayaç sıfırdan başlar,
		// önceki sunucudan kalan pay yeni sunucuda dakikalarca açık kalmasın
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTING.register(server -> hepsiniTemizle());
	}

	/**
	 * Sunucu bu oyuncunun "çok hızlı hareket" denetimini gevşetsin mi ({@code mixin/HizDenetimiMixin}): atılırken ve
	 * atılma/sürüklenme bittikten {@link #SERBEST_PAY} tick sonrasına kadar ({@link #atil}, {@link #surukle}; tek seferlik
	 * {@link #hizVer} pay açmaz). Denetim kapanmaz, payı genişler.
	 */
	public static boolean hizDenetimiAtla(ServerPlayer p) {
		if (ATILMALAR.containsKey(p)) return true;
		Long t = SERBEST.get(p.getUUID());
		return t != null && p.level().getServer().getTickCount() <= t;
	}

	/** Anlık hız ver (oyuncular dahil herkese doğru senkronlanır). */
	public static void hizVer(Entity e, Vec3 hiz) {
		e.setDeltaMovement(hiz);
		e.needsSync = true;
		e.syncVelocity = true; // 26.x: oyuncunun kendisine de gönder
	}

	/** Atılmayı kaydeder; aynı birimin süren atılması varsa o {@link Kesilme#YENI_ATILMA} ile biter (bildirilir). */
	private static void kaydet(Atilma at) {
		Atilma eski = ATILMALAR.put(at.kim, at);
		if (eski != null && eski != at) kesildi(eski, Kesilme.YENI_ATILMA);
	}

	/** Atılma varışsız bitti: bir kez {@code kesilince} çağrılır (hata kalkanlı). */
	private static void kesildi(Atilma a, Kesilme sebep) {
		if (a.bitti) return;
		a.bitti = true;
		if (a.kesilince != null) geriCagri(a, "atılma kesildi", () -> a.kesilince.accept(sebep));
	}

	/** Atılma vardı: bir kez {@code varinca} çağrılır. */
	private static void vardi(Atilma a) {
		if (a.bitti) return;
		a.bitti = true;
		if (a.varinca != null) geriCagri(a, "atılma varışı", () -> a.varinca.accept(a.kim));
	}

	/**
	 * Süren atılmaya "varışsız biterse" bildirimi ekler (F18): yeni atılma, {@link #durdur}, {@link AtilmaEngeli}, ölüm,
	 * kendi ışınlanması, hedefin ölmesi ya da süre dolup varılamaması. {@code varinca}'dan ya da {@code kesilince}'den yalnız
	 * biri, bir kez çağrılır. Atılma yoksa (başlamadıysa) bir şey yapmaz. Çağıran atılmayı başlattıktan hemen sonra ekler:
	 * {@code if (Hareket.atil(...)) Hareket.kesilince(oyuncu, sebep -> ...)}.
	 */
	public static void kesilince(LivingEntity kim, Consumer<Kesilme> is) {
		Atilma a = ATILMALAR.get(kim);
		if (a != null && !a.bitti) a.kesilince = is;
	}

	/**
	 * Bir varlığa doğru atıl (Güneş Muhafızı'nın Zirve Kılıcı gibi). LoL'deki gibi birime atılma araziyi aşar: atılma
	 * başlarken hedefe giden yol bir duvarla kesiliyorsa birim duvara varınca ardına geçer ({@link DuvarAsimi}; rakip
	 * geçit/bariyer aşılmaz, o zaman duvarın önünde kalır).
	 * @param hiz      blok/tick (1.5 hızlı bir atılma)
	 * @param varinca  hedefe varınca çağrılır (null olabilir)
	 * @return başladı mı (yetenek tuşu işlenirken köklü/yere bağlı kullanıcıda başlamaz: {@link AtilmaEngeli#baslatabilir})
	 */
	public static boolean atil(LivingEntity kim, Entity hedef, double hiz, int maksTick, Consumer<LivingEntity> varinca, Consumer<Vec3> iz) {
		if (!AtilmaEngeli.baslatabilir(kim)) return false;
		Atilma at = new Atilma(kim, hedef, null, hiz, 1.6, maksTick, varinca, iz);
		at.kendi = true;
		Vec3 bas = kim.position();
		Vec3 fark = new Vec3(hedef.getX() - bas.x, 0, hedef.getZ() - bas.z);
		DuvarAsimi a = DuvarAsimi.hesapla(kim.level(), kim, bas, fark, fark.length());
		if (a.asar()) {
			at.gecisler = new java.util.ArrayDeque<>(a.gecisler());
			at.gecisBas = bas;
			at.gecisYon = fark.normalize();
			at.kalan += 4; // ışınlanma payı (atilDuvarAsar ile aynı)
		}
		kaydet(at);
		com.kuzencraft.sampiyonlar.stat.Runler.atildi(kim); // Ani Darbe
		return true;
	}

	/** Bir noktaya atıl. @return başladı mı ({@link #atil(LivingEntity, Entity, double, int, Consumer, Consumer)}) */
	public static boolean atil(LivingEntity kim, Vec3 nokta, double hiz, int maksTick, Consumer<LivingEntity> varinca, Consumer<Vec3> iz) {
		if (!AtilmaEngeli.baslatabilir(kim)) return false;
		noktayaAtil(kim, nokta, hiz, maksTick, varinca, iz);
		ATILMALAR.get(kim).kendi = true;
		com.kuzencraft.sampiyonlar.stat.Runler.atildi(kim); // Ani Darbe
		return true;
	}

	/**
	 * Duvar aşabilen atılma (LoL: çoğu atılma ince duvarın ardına geçer; {@link DuvarAsimi}). {@code nokta} doğrultusundaki
	 * yol bir duvarla kesiliyor ve ardında geçerli bir iniş varsa birim duvara varınca duvarın ardına geçer (sunucu doğrular;
	 * rakip geçit/bariyer/harita dışı aşılmaz) ve inişe kadar atılmaya devam eder. Duvar yoksa ya da aşılamıyorsa {@link #atil}.
	 * @return iniş noktası (duvar aşıldıysa), değilse {@code nokta}; başlamadıysa ({@link AtilmaEngeli#baslatabilir})
	 *         bulunduğu yer
	 */
	public static Vec3 atilDuvarAsar(LivingEntity kim, Vec3 nokta, double hiz, int maksTick, Consumer<LivingEntity> varinca, Consumer<Vec3> iz) {
		if (!AtilmaEngeli.baslatabilir(kim)) return kim.position();
		Vec3 bas = kim.position();
		Vec3 fark = new Vec3(nokta.x - bas.x, 0, nokta.z - bas.z);
		DuvarAsimi a = DuvarAsimi.hesapla(kim.level(), kim, bas, fark, fark.length());
		if (!a.asar()) {
			atil(kim, nokta, hiz, maksTick, varinca, iz);
			return nokta;
		}
		// Duvarın içinden geçerken yavaşlamadığı için süre aynı; ışınlanma payı için birkaç tick ek
		atil(kim, a.varis(), hiz, maksTick + 4, varinca, iz);
		Atilma at = ATILMALAR.get(kim);
		at.gecisler = new java.util.ArrayDeque<>(a.gecisler());
		at.gecisBas = bas;
		at.gecisYon = fark.normalize();
		return a.varis();
	}

	/**
	 * Duvar aşabilen ışınlanma (Sıçrama, Gizemli Göç): yol duvarla kesiliyor ve ardında geçerli iniş varsa oraya
	 * ({@link DuvarAsimi}), değilse {@link #isinlan} (duvarın önünde durur).
	 * @return varılan nokta; yere bağlıyken ({@link AtilmaEngeli#yereBagliMi}) ışınlanmaz ve {@code null} döner (çağıran
	 *         yeteneği kullanılmamış saysın: bekleme/mana harcanmaz)
	 */
	public static Vec3 isinlanDuvarAsar(ServerPlayer oyuncu, Vec3 yon, double menzil) {
		if (AtilmaEngeli.yereBagliMi(oyuncu) || !AtilmaEngeli.baslatabilir(oyuncu)) return null;
		Vec3 duz = new Vec3(yon.x, 0, yon.z);
		if (duz.lengthSqr() < 1.0E-4) {
			Vec3 b = oyuncu.getLookAngle();
			duz = new Vec3(b.x, 0, b.z);
		}
		DuvarAsimi a = DuvarAsimi.hesapla(oyuncu.level(), oyuncu, oyuncu.position(), duz, menzil);
		if (!a.asar()) return isinlan(oyuncu, duz, menzil);
		Vec3 v = a.varis();
		kendiAtilmasiBiter(oyuncu);
		oyuncu.teleportTo(v.x, v.y, v.z);
		oyuncu.resetFallDistance();
		com.kuzencraft.sampiyonlar.stat.Runler.atildi(oyuncu); // Ani Darbe
		return v;
	}

	private static void noktayaAtil(LivingEntity kim, Vec3 nokta, double hiz, int maksTick, Consumer<LivingEntity> varinca, Consumer<Vec3> iz) {
		// Varış noktası zeminde: gömülü nokta (yokuş yukarı atılma) varılamaz olurdu, varinca hiç çağrılmazdı
		nokta = Hedefleme.zemineOturt(kim.level(), nokta, 3.0);
		kaydet(new Atilma(kim, null, nokta, hiz, 0.8, maksTick, varinca, iz));
	}

	/**
	 * Zorla yer değiştirme: başkasını bir noktaya sürükler (kanca çekişi, itme, savurma). Kitle kontrole bağışık hedef
	 * ({@link KitleKontrol#bagisikMi}) yerinden oynamaz. Kendi atılman için {@link #atil} kullan.
	 * @return sürüklendi mi
	 */
	public static boolean surukle(LivingEntity kim, Vec3 nokta, double hiz, int maksTick, Consumer<LivingEntity> varinca, Consumer<Vec3> iz) {
		if (KitleKontrol.kkEngellendi(kim)) return false;
		noktayaAtil(kim, nokta, hiz, maksTick, varinca, iz);
		return true;
	}

	/** Zorla anlık hız (savurma/itme); kitle kontrole bağışık hedefe işlemez. @return uygulandı mı */
	public static boolean zorlaHiz(LivingEntity e, Vec3 hiz) {
		if (KitleKontrol.kkEngellendi(e)) return false;
		hizVer(e, hiz);
		return true;
	}

	/** Süren atılmayı hemen bitirir (varinca çağrılmaz, {@link #kesilince} {@link Kesilme#DURDURMA} ile); ör. yolda bir hedefe çarpan sıçrama. */
	public static void durdur(LivingEntity e) {
		durdur(e, Kesilme.DURDURMA);
	}

	/** {@link #durdur}, sebebiyle ({@link AbilityManager#oyuncuOldu}: {@link Kesilme#OLUM}). */
	public static void durdur(LivingEntity e, Kesilme sebep) {
		Atilma a = ATILMALAR.remove(e);
		if (a != null) kesildi(a, sebep);
	}

	public static boolean atiliyorMu(LivingEntity e) {
		return ATILMALAR.containsKey(e);
	}

	/**
	 * Birimin kendi ışınlanması (blink: Sıçrama, Gizemli Göç, hedefin arkasına geçme...) süren kendi atılmasını bitirir
	 * ({@code varinca} çağrılmaz). LoL: "Dashes are interrupted by stasis (from an enemy), knockdown, and blinks"
	 * (wiki, Flash sayfasındaki Dash tanımı). Eskiden atılma sürüyor, ışınlanan oyuncuyu eski hedefe geri çekiyordu
	 * (Roket Zıplayışı + Sıçrama). Sürükleme (kitle kontrol) bitmez.
	 */
	private static void kendiAtilmasiBiter(LivingEntity kim) {
		Atilma a = ATILMALAR.get(kim);
		if (a != null && a.kendi) {
			ATILMALAR.remove(kim);
			kesildi(a, Kesilme.ISINLANMA);
		}
	}

	private static boolean atilmaTick(Atilma a) {
		LivingEntity kim = a.kim;
		if (a.bitti || ATILMALAR.get(kim) != a) return false; // bu tick'te başka bir geri çağrı yerine yenisini koydu
		// İzleyici = maçta ölü (isAlive doğru kalır): ölünün atılması sürmez (AbilityManager.oyuncuOldu zaten durdurur; ikinci kilit)
		if (!kim.isAlive() || kim.isRemoved() || kim.isSpectator()) {
			kesildi(a, Kesilme.OLUM);
			return false;
		}
		if (a.kendi && AtilmaEngeli.durdurulsunMu(kim)) { // Sarsılmaz Duruş (kök/yere bağlılık süren atılmayı kesmez)
			kesildi(a, Kesilme.ENGEL);
			return false;
		}
		if (--a.kalan < 0) {
			if (!zamanAsimi(a)) kesildi(a, Kesilme.SURE);
			return false;
		}
		if (a.yaySon != null) return yayTick(a);
		Vec3 hedef;
		if (a.hedefVarlik != null) {
			if (!a.hedefVarlik.isAlive() || a.hedefVarlik.level() != kim.level()) {
				kesildi(a, Kesilme.HEDEF_YOK);
				return false;
			}
			hedef = a.hedefVarlik.position();
		} else {
			hedef = a.hedefNokta;
		}
		// Duvar aşan atılma: duvara varınca (ya da süre azalıp hâlâ önündeyse) duvarın ardına geç. Birim duvarın giriş
		// noktasının yanında olmalı (F21): birime atılmada hedef yana kaçınca yol eğilir, başlangıçta hesaplanan duvar artık
		// yolda değildir; eskiden süre biterken ("kalan <= 3") birim nerede olursa olsun o duvarın ardına ışınlanıyordu.
		if (a.gecisler != null && !a.gecisler.isEmpty()) {
			DuvarAsimi.Gecis g = a.gecisler.peek();
			Vec3 f = kim.position().subtract(a.gecisBas);
			double ilerleme = f.x * a.gecisYon.x + f.z * a.gecisYon.z;
			double gx = a.gecisBas.x + a.gecisYon.x * g.giris(), gz = a.gecisBas.z + a.gecisYon.z * g.giris();
			boolean giriste = Math.hypot(kim.getX() - gx, kim.getZ() - gz) <= GECIS_PAYI + kim.getBbWidth() / 2;
			if ((ilerleme >= g.giris() - 0.6 || a.kalan <= 3) && giriste) {
				a.gecisler.poll();
				kim.teleportTo(g.cikis().x, g.cikis().y, g.cikis().z);
			}
		}
		// Gerçek atılma: bitişinden SERBEST_PAY tick sonrasına kadar gecikmiş paket yığını geri ışınlanmasın
		if (kim instanceof ServerPlayer p) SERBEST.put(p.getUUID(), (long) p.level().getServer().getTickCount() + SERBEST_PAY);
		Vec3 fark = hedef.subtract(kim.position());
		double mesafe = fark.length();
		// Noktaya atılmada varış yatayda ölçülür (LoL 2B): basamak/yarım blok yüzünden birkaç kesir blok
		// yukarıda/aşağıda kalmak varışı engellemesin. Hedef aşağıdaysa (yükseltilmiş üsten inen atılma) yatayda varmak
		// yeter: eskiden birim hedefin üstünde süre bitene dek asılı kalıyor, varinca hiç çağrılmıyordu.
		boolean vardi = a.hedefVarlik == null
				? Math.hypot(fark.x, fark.z) < a.varisMesafesi && (Math.abs(fark.y) < 1.5 || kim.onGround() || fark.y < 0)
				: mesafe < a.varisMesafesi;
		if (vardi) {
			varisaIndir(a);
			vardi(a);
			return false;
		}
		Vec3 yon = fark.normalize();
		double h = Math.min(a.hiz, mesafe * 0.55);
		// Hedef aşağıdaysa iner (en çok atılma hızıyla); değilse basamak çıkabilsin diye hafif yukarı
		double vy = fark.y < -0.3 ? Math.max(-a.hiz, yon.y * h) : Math.max(0.05, yon.y * h + 0.08);
		hizVer(kim, new Vec3(yon.x * h, vy, yon.z * h));
		kim.resetFallDistance();
		if (a.iz != null && !geriCagri(a, "atılma izi", () -> a.iz.accept(kim.position()))) { // hatalı iz: atılma biter
			kesildi(a, Kesilme.HATA);
			return false;
		}
		return true;
	}

	/** Duvar geçişinde birimin kenarının giriş noktasına en çok uzaklığı (blok; F21). Duvara dayanan birim ≈ 0,1-0,6. */
	private static final double GECIS_PAYI = 1.0;

	/**
	 * Varışta birimi yere bırakır: hedef noktası en çok {@link DuvarAsimi#IN} blok aşağıdaysa ve oraya sığıyorsa oraya konur
	 * (havada kalıp inişi süre sonuna bırakmasın); hız aşağı doğru biter (yukarı savrulmaz).
	 */
	private static void varisaIndir(Atilma a) {
		LivingEntity kim = a.kim;
		if (a.hedefNokta != null) {
			double dy = a.hedefNokta.y - kim.getY();
			if (dy < -0.5 && dy >= -DuvarAsimi.IN && bos(kim, a.hedefNokta)) {
				durarakYerlestir(kim, a.hedefNokta);
				kim.resetFallDistance();
				return;
			}
		}
		hizVer(kim, new Vec3(0, Math.min(kim.getDeltaMovement().y, 0), 0));
		kim.resetFallDistance();
	}

	/**
	 * Atılma sonu konum düzeltmesi: birim {@code nokta}ya konur ve hızı sıfırlanır (hafif aşağı). Oyuncuda tek paket
	 * (konum + hız): {@code teleportTo} istemcinin hızını korur, ayrı gelen hız paketinden önce bir tick daha kayıyordu.
	 */
	private static void durarakYerlestir(LivingEntity kim, Vec3 nokta) {
		Vec3 dur = new Vec3(0, -0.08, 0);
		kim.setDeltaMovement(dur);
		if (kim instanceof ServerPlayer p) {
			p.connection.teleport(new net.minecraft.world.entity.PositionMoveRotation(nokta, dur, 0, 0), net.minecraft.world.entity.Relative.ROTATION);
		} else {
			yerlestir(kim, nokta);
			hizVer(kim, dur);
		}
	}

	/**
	 * Süre doldu: noktaya atılmada birim hedefin hemen yanında/üstündeyse (yatayda {@code varisMesafesi + 1} blok, en çok
	 * {@link DuvarAsimi#IN} blok yukarıda) varmış sayılır ({@code varinca} çağrılır); değilse atılma varışsız biter.
	 * @return varmış sayıldı mı
	 */
	private static boolean zamanAsimi(Atilma a) {
		LivingEntity kim = a.kim;
		Vec3 hedef = a.yaySon != null ? a.yaySon : a.hedefNokta;
		if (hedef == null) return false;
		Vec3 f = hedef.subtract(kim.position());
		if (Math.hypot(f.x, f.z) >= a.varisMesafesi + 1.0 || f.y > 1.5 || f.y < -DuvarAsimi.IN) return false;
		if (a.yaySon != null) {
			if (bos(kim, hedef)) durarakYerlestir(kim, hedef);
			else hizVer(kim, new Vec3(0, -0.08, 0));
			kim.resetFallDistance();
		} else {
			varisaIndir(a);
		}
		vardi(a);
		return true;
	}

	/** Birimin kutusu bu noktada (ayak) bir bloğa çarpmadan sığıyor mu? */
	private static boolean bos(LivingEntity kim, Vec3 nokta) {
		return kim.level().noCollision(kim, kim.getBoundingBox().move(nokta.subtract(kim.position())));
	}

	// --- Yay atılması (Roket Zıplayışı) ----------------------------------------------------------------------------------

	/**
	 * Yay çizerek bir noktaya atılma (LoL Roket Zıplayışı: konuma sıçrama; "Most dashes can be used to pass through otherwise
	 * impassable terrain", wiki Dash). Birim her tick {@code bas → iniş} doğrusunun {@code sin(πf) × tepe} blok üstündeki
	 * noktaya gider; yoldaki duvar yaydan yüksekse tepe onu aşacak kadar (en çok {@code tepeEnCok}) yükselir, yine aşılamıyorsa
	 * birim duvarın ardındaki ilk boş yay noktasına geçer. Kendi atılmasıdır: {@link AtilmaEngeli} durdurur, ışınlanma bitirir.
	 * <p>
	 * İniş doğrulanır ({@link #atilDuvarAsar} ile aynı kural): {@code nokta} sığılan bir zemindeyse, yol rakip geçidi /
	 * bariyerden geçmiyorsa ve oyun alanındaysa oraya ({@link DuvarAsimi#yaySerbest}); değilse {@link DuvarAsimi#hesapla}'nın
	 * inişi (duvarın ardındaki ya da önündeki en yakın geçerli nokta). Varış süresi yatay mesafe / {@code hiz} (LoL 2B).
	 * @param hiz       blok/tick (yatay)
	 * @param tepe      istenen tepe yüksekliği (blok; json {@code mc*})
	 * @param tepeEnCok duvar aşarken tepenin çıkabileceği en çok yükseklik (blok)
	 * @return iniş noktası; başlamadıysa ({@link AtilmaEngeli#baslatabilir}) bulunduğu yer
	 */
	public static Vec3 atilYay(LivingEntity kim, Vec3 nokta, double hiz, double tepe, double tepeEnCok, Consumer<LivingEntity> varinca, Consumer<Vec3> iz) {
		if (!AtilmaEngeli.baslatabilir(kim)) return kim.position();
		net.minecraft.world.level.Level level = kim.level();
		Vec3 bas = kim.position();
		Vec3 son = Hedefleme.zemineOturt(level, nokta, DuvarAsimi.IN);
		boolean yerde = Hedefleme.zemin(level, son, 0.05, 0.1) != null;
		double t = yayTepesi(kim, bas, son, tepe, tepeEnCok);
		if (!yerde || !bos(kim, son) || !DuvarAsimi.yaySerbest(level, kim, bas, son, t)) {
			Vec3 fark = new Vec3(son.x - bas.x, 0, son.z - bas.z);
			son = DuvarAsimi.hesapla(level, kim, bas, fark, fark.length()).varis();
			t = yayTepesi(kim, bas, son, tepe, tepeEnCok);
		}
		double yatay = Math.hypot(son.x - bas.x, son.z - bas.z);
		Atilma at = new Atilma(kim, null, son, hiz, 0.6, 0, varinca, iz);
		at.kendi = true;
		at.yayBas = bas;
		at.yaySon = son;
		at.yayTepe = t;
		at.yayToplam = Math.max(2, (int) Math.ceil(yatay / Math.max(0.05, hiz)));
		at.kalan = at.yayToplam + 6;
		kaydet(at);
		com.kuzencraft.sampiyonlar.stat.Runler.atildi(kim); // Ani Darbe
		return son;
	}

	/** Süren yay atılmasının tepe yüksekliği (blok; yay yoksa -1). Testler için. */
	public static double yayTepesi(LivingEntity kim) {
		Atilma a = ATILMALAR.get(kim);
		return a == null || a.yaySon == null ? -1 : a.yayTepe;
	}

	/** Yay atılmasında konum farkının her tick düzeltilen payı (istemci gecikmesiyle salınmayacak kadar küçük). */
	private static final double YAY_DUZELTME = 0.3;

	/** Yay noktası: {@code f} ∈ [0, 1]. */
	private static Vec3 yayNoktasi(Atilma a, double f) {
		return a.yayBas.lerp(a.yaySon, f).add(0, Math.sin(Math.PI * f) * a.yayTepe, 0);
	}

	/**
	 * Yolu aşacak tepe: yol boyunca (yarım blok adımla) birimin sığması için doğrunun ne kadar üstüne çıkması gerektiğine
	 * bakılır; yay her yerde onu geçecek kadar yükselir. {@code enCok}'u aşan duvar sayılmaz (yay içinden ışınlanarak geçer).
	 */
	private static double yayTepesi(LivingEntity kim, Vec3 bas, Vec3 son, double tepe, double enCok) {
		double gerekli = Math.min(tepe, enCok);
		double yatay = Math.hypot(son.x - bas.x, son.z - bas.z);
		int n = (int) Math.ceil(yatay / 0.5);
		for (int i = 1; i < n; i++) {
			double f = (double) i / n, s = Math.sin(Math.PI * f);
			if (s < 0.25) continue; // uçlara yakın: kalkış/iniş zemini
			Vec3 taban = bas.lerp(son, f);
			double dy = 0;
			while (dy <= enCok && !bos(kim, taban.add(0, dy, 0))) dy += 0.5;
			if (dy > 0 && dy <= enCok) gerekli = Math.max(gerekli, (dy + 0.3) / s);
		}
		return Math.min(gerekli, enCok);
	}

	/** Yay atılmasının bir tick'i: sıradaki yay noktasına hız; sığılmayan nokta atlanır; sonunda inişe konur. */
	private static boolean yayTick(Atilma a) {
		LivingEntity kim = a.kim;
		if (kim instanceof ServerPlayer p) SERBEST.put(p.getUUID(), (long) p.level().getServer().getTickCount() + SERBEST_PAY);
		kim.resetFallDistance();
		if (a.yayAdim >= a.yayToplam) {
			// İniş: istemci kayması ya da yarım kalan adım için tam iniş noktasına
			if (kim.position().distanceToSqr(a.yaySon) > 0.01 && bos(kim, a.yaySon)) durarakYerlestir(kim, a.yaySon);
			else hizVer(kim, new Vec3(0, -0.08, 0));
			vardi(a);
			return false;
		}
		int i = ++a.yayAdim;
		Vec3 p = yayNoktasi(a, (double) i / a.yayToplam);
		if (!bos(kim, p)) {
			// Yay duvarın içinden geçiyor (tepeyi aşan duvar): duvarın ardındaki ilk boş yay noktasına
			Vec3 q = null;
			for (int j = i + 1; j <= a.yayToplam && q == null; j++) {
				Vec3 aday = yayNoktasi(a, (double) j / a.yayToplam);
				if (bos(kim, aday)) {
					q = aday;
					a.yayAdim = j;
				}
			}
			if (q == null) {
				q = a.yaySon;
				a.yayAdim = a.yayToplam;
			}
			yerlestir(kim, q);
			hizVer(kim, yayNoktasi(a, Math.min(1.0, (a.yayAdim + 1.0) / a.yayToplam)).subtract(q));
		} else {
			// İleri besleme: yayın bu adımdaki yer değiştirmesi + konum farkının küçük bir payı. Salt "hedef - konum" hızı
			// istemcinin bir tick gecikmeli konumuyla salınıp tepeyi ve inişi aşıyordu (ölçüm: 2 blok yerine 3,5 blok tepe).
			Vec3 onceki = yayNoktasi(a, (i - 1.0) / a.yayToplam);
			Vec3 sapma = onceki.subtract(kim.position());
			if (sapma.lengthSqr() > 4 * (a.hiz * a.hiz + 1)) {
				// İstemci takıldı (köşe, gecikme): yaydan kopmasın, noktaya konur
				yerlestir(kim, onceki);
				sapma = Vec3.ZERO;
			}
			hizVer(kim, p.subtract(onceki).add(sapma.scale(YAY_DUZELTME)));
		}
		if (a.iz != null && !geriCagri(a, "atılma izi", () -> a.iz.accept(kim.position()))) {
			kesildi(a, Kesilme.HATA);
			return false;
		}
		return true;
	}

	/**
	 * Atılmanın şampiyon geri çağrısı ({@code varinca} / {@code iz}): hata sunucuyu düşürmesin ({@link Baglam}). Kendi
	 * atılmasında ({@link #atil}) sahip atılan birimdir; sürüklemede ({@link #surukle}) geri çağrı sürükleyenindir ama o
	 * bilinmez: yalnız kalkan (sürüklenen oyuncunun durumu sıfırlanmaz).
	 */
	private static boolean geriCagri(Atilma a, String yer, Runnable is) {
		return a.kendi ? Baglam.calistir(a.kim, yer, is) : HataKalkani.calistir(yer + " (sürükleme)", is);
	}

	/**
	 * Işınlanma (blink): {@code yon} doğrultusunda en fazla {@code menzil} blok, duvarın içine girmeden; ötesi havadaysa
	 * en çok {@link DuvarAsimi#IN} blok aşağıdaki zemine iner. Süren kendi atılmasını bitirir.
	 * @return varılan nokta (sığacak yer yoksa bulunduğu yer); yere bağlıyken ({@link AtilmaEngeli#yereBagliMi})
	 *         ışınlanmaz ve {@code null} döner (çağıran yeteneği kullanılmamış saysın)
	 */
	public static Vec3 isinlan(ServerPlayer oyuncu, Vec3 yon, double menzil) {
		if (AtilmaEngeli.yereBagliMi(oyuncu) || !AtilmaEngeli.baslatabilir(oyuncu)) return null;
		com.kuzencraft.sampiyonlar.stat.Runler.atildi(oyuncu); // Ani Darbe
		ServerLevel level = oyuncu.level();
		Vec3 duz = new Vec3(yon.x, 0, yon.z);
		if (duz.lengthSqr() < 1.0E-4) {
			Vec3 b = oyuncu.getLookAngle();
			duz = new Vec3(b.x, 0, b.z);
		}
		duz = duz.normalize();
		Vec3 bas = oyuncu.position();
		// Göz hizasında engel ara; engelden yarım blok önce dur
		Vec3 gozBas = bas.add(0, 0.6, 0);
		BlockHitResult carp = level.clip(new ClipContext(gozBas, gozBas.add(duz.scale(menzil)),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, oyuncu));
		double gidilebilir = carp.getType() == HitResult.Type.MISS ? menzil : Math.max(0, carp.getLocation().distanceTo(gozBas) - 0.5);
		// Geri doğru: oyuncunun sığdığı ilk noktayı bul (yokuşlarda bir blok yukarı da dene)
		for (double d = gidilebilir; d >= 0; d -= 0.5) {
			Vec3 aday = bas.add(duz.scale(d));
			for (double dy : new double[] {0, 1, -1}) {
				Vec3 a = aday.add(0, dy, 0);
				AABB kutu = oyuncu.getBoundingBox().move(a.subtract(bas));
				if (level.noCollision(oyuncu, kutu)) {
					// Yükseltinin kenarından ötesi havada: en çok 3 blok aşağıdaki zemine (sığıyorsa) iner
					Vec3 zemin = Hedefleme.zemin(level, a, 0.0, DuvarAsimi.IN);
					if (zemin != null && zemin.y < a.y - 0.01 && level.noCollision(oyuncu, oyuncu.getBoundingBox().move(zemin.subtract(bas)))) a = zemin;
					kendiAtilmasiBiter(oyuncu);
					oyuncu.teleportTo(a.x, a.y, a.z);
					oyuncu.resetFallDistance();
					return a;
				}
			}
		}
		return bas;
	}

	/**
	 * Birimin kendi ışınlanma/yer değiştirme yeteneği (blink, hedefin arkasına geçme, dalış inişi) {@code nokta}ya: yere
	 * bağlıysa ({@link AtilmaEngeli#yereBagliMi}, LoL "grounded") olmaz; düşme mesafesi sıfırlanır, süren kendi atılması biter. Duvar denetimi yapmaz
	 * (çağıran uygun noktayı bulur; duvarın önünde durmak için {@link #isinlan}).
	 * @return ışınlandı mı
	 */
	public static boolean isinlanNoktaya(LivingEntity kim, Vec3 nokta) {
		if (AtilmaEngeli.yereBagliMi(kim) || !AtilmaEngeli.baslatabilir(kim)) return false;
		kendiAtilmasiBiter(kim);
		kim.teleportTo(nokta.x, nokta.y, nokta.z);
		kim.resetFallDistance();
		return true;
	}

	/** {@link #isinlanNoktaya}, başka boyuta da (Birlik: dostun yanına). Bakış korunur. */
	public static boolean isinlanNoktaya(ServerPlayer oyuncu, ServerLevel level, Vec3 nokta) {
		if (AtilmaEngeli.yereBagliMi(oyuncu) || !AtilmaEngeli.baslatabilir(oyuncu)) return false;
		kendiAtilmasiBiter(oyuncu);
		oyuncu.teleportTo(level, nokta.x, nokta.y, nokta.z, java.util.Set.of(), oyuncu.getYRot(), oyuncu.getXRot(), true);
		oyuncu.resetFallDistance();
		return true;
	}

	/**
	 * Yeteneğin kendisi olmayan konum düzeltmesi: kanal boyunca yerinde tutma, hedefe tutunup onunla gitme, ışınlanma
	 * sonu (başlangıç yeteneği zaten kullanıldı), yolu kapanan birimi kenara alma, yutulanı taşıma. Engel sormaz.
	 */
	public static void yerlestir(Entity e, Vec3 nokta) {
		e.teleportTo(nokta.x, nokta.y, nokta.z);
	}

	/** Hedefi bir noktaya doğru çeker (kanca, rüzgar); kitle kontrole bağışık hedefe işlemez. @param guc 1.0 ≈ ~6 blok */
	public static void cek(LivingEntity hedef, Vec3 nokta, double guc) {
		if (KitleKontrol.kkEngellendi(hedef)) return;
		Vec3 fark = nokta.subtract(hedef.position());
		double mesafe = fark.length();
		if (mesafe < 0.5) return;
		Vec3 yon = fark.normalize();
		double h = Math.min(guc * 1.6, mesafe * 0.35);
		hizVer(hedef, new Vec3(yon.x * h, 0.25 + Math.max(0, yon.y) * h, yon.z * h));
	}

	/** Hedefi bir noktadan uzağa iter; kitle kontrole bağışık hedefe işlemez. @param guc 1.0 ≈ ~6 blok */
	public static void it(LivingEntity hedef, Vec3 kaynak, double guc) {
		if (KitleKontrol.kkEngellendi(hedef)) return;
		Vec3 yon = hedef.position().subtract(kaynak);
		yon = new Vec3(yon.x, 0, yon.z);
		if (yon.lengthSqr() < 1.0E-4) yon = new Vec3(1, 0, 0);
		yon = yon.normalize();
		hizVer(hedef, new Vec3(yon.x * guc * 1.6, 0.25, yon.z * guc * 1.6));
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}): süren atılma/sürüklemeler biter ({@code varinca} çalışmaz). */
	public static void hepsiniTemizle() {
		ATILMALAR.clear();
		SERBEST.clear();
		AtilmaEngeli.hepsiniTemizle();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Hareket", Hareket::hepsiniTemizle); } // sıfırlama defteri: + AtilmaEngeli
}
