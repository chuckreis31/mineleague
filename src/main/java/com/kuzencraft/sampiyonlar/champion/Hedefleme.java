package com.kuzencraft.sampiyonlar.champion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Nişan alma yardımcıları: nişangahtaki düşman ve bakılan zemin noktası. */
public final class Hedefleme {
	private static final ThreadLocal<Boolean> YALNIZ_SAMPIYON = ThreadLocal.withInitial(() -> false);
	private static final ThreadLocal<Boolean> KENDINE_ATIS = ThreadLocal.withInitial(() -> false);

	private Hedefleme() {}

	/** Yetenek kullanımı süresince hedefleme bayraklarını ayarlar ({@link AbilityManager}). */
	public static void baslat(boolean yalnizSampiyon, boolean kendine) {
		YALNIZ_SAMPIYON.set(yalnizSampiyon);
		KENDINE_ATIS.set(kendine);
	}

	/** Yetenek kullanımı sonunda hedefleme bayraklarını temizler. */
	public static void bitir() {
		YALNIZ_SAMPIYON.remove();
		KENDINE_ATIS.remove();
		cubukSahibi = null;
		cubukHedefi = null;
		kilitYon = null;
	}

	// --- Can çubuğuna bakarak nişan (Ar-Ge 27 tur 3) -------------------------------------------------------------------
	// Birinci şahısta şampiyonun gövdesi küçük, baş üstü bloğu (ad + can çubuğu) büyük ve hep görünür: oyuncu nişangâhı
	// bloğa getirip yetenek atabilir. İstemci "nişangâhım şu varlığın bloğunda" der (YetenekKullanPayload.cubukHedef);
	// sunucu yalnız doğrular. Hile kazancı yok: bakış açısı zaten istemcidedir (değiştirilmiş istemci gövdeye tam bakan
	// açıyı da yollayabilir); sis / çalı / görünmezlik kapısı ({@link #secilebilir}) burada da aynen geçerlidir.

	/** Yalnız sunucu iş parçacığı yazar. Kullanım süresince: nişangâhı bir baş üstü bloğunda olan oyuncu ve o birim. */
	private static ServerPlayer cubukSahibi;
	private static LivingEntity cubukHedefi;
	/** Rakibin bloğuna bakılırken bakışın yerine geçen yön (gövde ortası); yoksa null. {@code mixin/NisanBakisMixin} okur. */
	private static Vec3 kilitYon;
	/** Testler: doğrulamadan geçen çubuk hedefi sayısı; kurulan bakış kilidi sayısı. */
	public static int cubukKabul, kilitKurulan;

	private static double cubukAyar(String ad) {
		return com.kuzencraft.sampiyonlar.stat.BirimGorunumu.ayar().getAsJsonObject("gosterge").get(ad).getAsDouble();
	}

	/** {@link #cubukBaslat(ServerPlayer, int, double)}, kullanımın menzili bilinmeden ({@code mcNisanMenzili}). */
	public static void cubukBaslat(ServerPlayer oyuncu, int varlikId) {
		cubukBaslat(oyuncu, varlikId, 0);
	}

	/**
	 * Yetenek / büyü kullanımı başında ({@link #baslat}'tan sonra): istemcinin bildirdiği "nişangâhım bu varlığın baş üstü
	 * bloğunda" bilgisini doğrular ve kullanım süresince saklar ({@link #bitir} siler).
	 * <ul>
	 *   <li>Hedefli seçim ({@link #nisangahtaki}; {@link #yereNisan} de onu kullanır): nişangâh ışını kimseyi bulamazsa bu birim.
	 *       Arada duvar olabilir (Ar-Ge 27 tur 5): LoL'de hedefli yetenek görüş ister, arazi engel değildir; görüş kapısı
	 *       {@link #secilebilir} (sis, çalı, görünmezlik).</li>
	 *   <li>Rakip <b>şampiyonun</b> bloğuysa ({@link Katilim#sampiyonMu}), nişangâhta başka birim yoksa ve gözümle gövdesinin
	 *       ortası arasında blok yoksa bakış gövdesine kilitlenir ({@code getLookAngle}): çizgi yetenek başın üstünden geçmez.
	 *       Duvar arkasındaki rakipte kilit yok (tur 5): kilit çizgi yeteneği duvara gömerdi; yetenek gerçek bakışla gider
	 *       (bloğu çizilmeden önceki davranış). Dostun bloğunda kilit yok (rakibe atılan çizgi dosta dönmesin); minyon,
	 *       canavar (epik dahil) ve yapı çubuğunda da yok (Ar-Ge 27 tur 4: dalganın arkasındaki şampiyona atılan çizgi minyona
	 *       sapmasın). Onların çubuğu yalnız hedefli seçimde ve normal vuruşta kullanılır.</li>
	 * </ul>
	 * @param kullanimMenzili bu kullanımın nişan menzili (blok; {@code Champion.nisan(...).menzil()}, bilinmiyorsa 0): çubuk
	 *        sahibi en çok {@code max(mcNisanMenzili, kullanimMenzili + mcNisanMenzilPayi)} uzakta olabilir (Ar-Ge 27 tur 5:
	 *        Caitlyn R 62 blok). Yeteneğin kendi menzil denetimi ({@link #nisangahtaki}) ayrıca geçerlidir.
	 */
	public static void cubukBaslat(ServerPlayer oyuncu, int varlikId, double kullanimMenzili) {
		cubukSahibi = null;
		cubukHedefi = null;
		kilitYon = null;
		if (varlikId < 0 || kendineAtis()) return;
		double sinir = cubukSiniri(kullanimMenzili);
		if (!(oyuncu.level().getEntity(varlikId) instanceof LivingEntity e) || !cubukGecerli(oyuncu, e, sinir)) return;
		cubukSahibi = oyuncu;
		cubukHedefi = e;
		cubukKabul++;
		if (!KitleKontrol.dusmanMi(oyuncu, e) || !Katilim.sampiyonMu(e)) return;
		if (isin(oyuncu, sinir, le -> le != oyuncu && le.isAlive() && !le.isSpectator()) != null) return;
		Vec3 goz = oyuncu.getEyePosition(), govde = e.getBoundingBox().getCenter();
		// Duvar arkası: mermilerin çarptığı bloklar (COLLIDER) gövdeyi örtüyorsa kilit yok
		if (oyuncu.level().clip(new ClipContext(goz, govde, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, oyuncu)).getType() != HitResult.Type.MISS) {
			kilitDuvar++;
			return;
		}
		Vec3 fark = govde.subtract(goz);
		if (fark.lengthSqr() > 1.0E-4) {
			kilitYon = fark.normalize();
			kilitKurulan++;
		}
	}

	/** Testler: duvar arkasındaki rakibin bloğu kabul edilip bakış kilidi kurulmayan kullanım sayısı. */
	public static int kilitDuvar;

	/** Çubuk sahibinin en uzak olabileceği yer (blok, başın tepesine): {@code mcNisanMenzili} ya da kullanım menzili + pay. */
	public static double cubukSiniri(double kullanimMenzili) {
		return Math.max(cubukAyar("mcNisanMenzili"), kullanimMenzili > 0 ? kullanimMenzili + cubukAyar("mcNisanMenzilPayi") : 0);
	}

	/**
	 * Bildirilen çubuk sahibi akla yatkın mı: canlı, görülen ({@link #secilebilir}), menzilde ({@code sinir}, başın
	 * tepesine; {@link #cubukSiniri}) ve bakış, birimin dikey ekseninin (ayaktan başın {@code mcNisanUstPayi} blok üstüne) bir
	 * noktasına {@code mcNisanAcisi} derece içinde. Eksen: çubuk her birimde başın üstünde değil (kule çubuğu göz hizasında,
	 * gövdenin önünde; Ar-Ge 27 tur 4); yakından yüksek yapıya bakarken yalnız tepeye ölçülen açı geçerli çubuğu reddederdi.
	 * Görüş hattı aranmaz (tur 5: takımın gördüğü rakibe duvar arkasından da; LoL).
	 */
	private static boolean cubukGecerli(ServerPlayer oyuncu, LivingEntity e, double sinir) {
		if (e == oyuncu || !e.isAlive() || e.isSpectator() || !secilebilir(oyuncu, e)) return false;
		Vec3 goz = oyuncu.getEyePosition();
		double tepe = e.getY() + e.getBbHeight();
		double dx = e.getX() - goz.x, dz = e.getZ() - goz.z, dy = tepe - goz.y;
		if (Math.sqrt(dx * dx + dy * dy + dz * dz) > sinir) return false;
		Vec3 bakis = gercekBakis(oyuncu);
		double esik = Math.cos(Math.toRadians(cubukAyar("mcNisanAcisi"))), ust = cubukAyar("mcNisanUstPayi");
		// Eksen üzerinde 9 nokta (ayak → tepe + pay): en iyi açı yeter (kaba ama ucuz; eşik gevşek)
		for (int i = 0; i <= 8; i++) {
			double y = e.getY() + (e.getBbHeight() + ust) * i / 8.0 - goz.y;
			double uzak = Math.sqrt(dx * dx + y * y + dz * dz);
			if (uzak < 1.0E-3 || (dx * bakis.x + y * bakis.y + dz * bakis.z) / uzak >= esik) return true;
		}
		return false;
	}

	/** Oyuncunun gerçek bakışı (bakış kilidinden etkilenmez). */
	public static Vec3 gercekBakis(LivingEntity oyuncu) {
		return Entity.calculateViewVector(oyuncu.getXRot(), oyuncu.getYRot());
	}

	/** {@code mixin/NisanBakisMixin}: bu varlığın bakışı şu an bir gövdeye kilitli mi (yön; değilse null). */
	public static Vec3 bakisKilidi(Entity e) {
		return kilitYon != null && e == cubukSahibi ? kilitYon : null;
	}

	/** Bu kullanımda doğrulanmış çubuk hedefi (yoksa null). */
	public static LivingEntity cubukHedefi(ServerPlayer oyuncu) {
		return oyuncu == cubukSahibi ? cubukHedefi : null;
	}

	/** "Yalnız şampiyonları hedefle" bayrağı etkin mi? */
	public static boolean yalnizSampiyon() {
		return YALNIZ_SAMPIYON.get();
	}

	/** "Kendine atış" (Alt+yetenek) bayrağı etkin mi? */
	public static boolean kendineAtis() {
		return KENDINE_ATIS.get();
	}

	/** Bakışın yatay (y = 0) birim yönü; dümdüz yukarı/aşağı bakarken +z. */
	public static Vec3 duzBakis(LivingEntity oyuncu) {
		Vec3 b = oyuncu.getLookAngle();
		Vec3 d = new Vec3(b.x, 0, b.z);
		return d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
	}

	/** Silah ağzı: gözün 0,3 blok altı, bakış yönünde {@code ileri} blok önü (mermi çıkış noktası). */
	public static Vec3 namlu(LivingEntity oyuncu, double ileri) {
		return namlu(oyuncu, ileri, 0.3, 0);
	}

	/** Silah ağzı: gözün {@code asagi} blok altı, {@code ileri} blok önü, sağa {@code yan} blok (sol için eksi; iki tabanca). */
	public static Vec3 namlu(LivingEntity oyuncu, double ileri, double asagi, double yan) {
		Vec3 b = oyuncu.getLookAngle();
		Vec3 n = oyuncu.getEyePosition().add(0, -asagi, 0).add(b.scale(ileri));
		if (yan == 0) return n;
		Vec3 sag = new Vec3(-b.z, 0, b.x);
		sag = sag.lengthSqr() < 1.0E-4 ? Vec3.ZERO : sag.normalize();
		return n.add(sag.scale(yan));
	}

	/** Oyuncunun nişangahındaki düşman; arada duvar varsa ya da takımı onu görmüyorsa ({@link #secilebilir}) sayılmaz. */
	public static LivingEntity nisanAlinan(ServerPlayer oyuncu, double menzil) {
		return nisangahtaki(oyuncu, menzil, le -> KitleKontrol.dusmanMi(oyuncu, le) && (!yalnizSampiyon() || Katilim.sampiyonMu(le)));
	}

	/**
	 * Nişangahtaki düşman <b>şampiyon</b> ({@link Katilim#sampiyonMu}: oyuncu, bot, kukla; minyon, canavar, yapı değil). LoL'de
	 * yalnız şampiyona atılan hedefli yetenekler için (Veigar R gibi): ışın minyonun içinden geçer, arkasındaki şampiyonu bulur.
	 */
	public static LivingEntity nisanAlinanSampiyon(ServerPlayer oyuncu, double menzil) {
		return nisangahtaki(oyuncu, menzil, le -> KitleKontrol.dusmanMi(oyuncu, le) && Katilim.sampiyonMu(le));
	}

	/** Nişangahtaki takım arkadaşı (kendin hariç); destek yetenekleri için. Kendine atışta null döner. */
	public static LivingEntity nisanAlinanDost(ServerPlayer oyuncu, double menzil) {
		if (kendineAtis()) return null;
		return nisangahtaki(oyuncu, menzil, le -> le != oyuncu && KitleKontrol.dostMu(oyuncu, le));
	}

	/**
	 * {@code bakan} bu birimi hedef alabilir mi (görüyor mu)? Görünmez değil ve takımının savaş sisinde / çalıda gizli değil
	 * ({@link com.kuzencraft.sampiyonlar.mac.Sis#istemcidenGizle}: istemciye gönderilmeyen birim; maç dışında hep görünür).
	 * LoL wiki Brush: "All effects that use unit-targeting require sight of the target"; wiki Sight: görünmeyen birim
	 * "unable to selected for unit-targeted attacks". Normal vuruş aynı kapıdan geçer ({@code OtomatikSaldiri.hedefOlabilir}).
	 * Maçta Vadi'deki yabancı yaratık da seçilmez ({@code VadiAlaniSunucu.hedefDisi}): nişan içinden geçer.
	 */
	public static boolean secilebilir(ServerPlayer bakan, LivingEntity e) {
		return !Gorunmezlik.gizliMi(bakan, e) && !com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu.hedefDisi(e)
				&& !com.kuzencraft.sampiyonlar.mac.Sis.istemcidenGizle(bakan, e);
	}

	/**
	 * Nişangahtaki, {@code uygun}'u sağlayan ilk birim. Görülmeyen birim ({@link #secilebilir}) hiç aday olmaz (F2): ışın
	 * onun içinden geçer, çalıdaki/sisteki rakibe hedefli yetenek kilitlenmez (değiştirilmiş istemciyle de).
	 */
	public static LivingEntity nisangahtaki(ServerPlayer oyuncu, double menzil, java.util.function.Predicate<LivingEntity> uygun) {
		java.util.function.Predicate<LivingEntity> suz = le -> le.isPickable() && secilebilir(oyuncu, le) && uygun.test(le)
				&& (!yalnizSampiyon() || !KitleKontrol.dusmanMi(oyuncu, le) || Katilim.sampiyonMu(le))
				&& !com.kuzencraft.sampiyonlar.mac.Izleyiciler.karisamaz(oyuncu, le);
		LivingEntity isinda = isin(oyuncu, menzil, suz);
		if (isinda != null) return isinda;
		// Can çubuğuna bakış (cubukBaslat): ışın kimseyi bulamadıysa nişangâhın üstünde durduğu baş üstü bloğunun sahibi.
		// Görüş kapısı aynı (suz → secilebilir); LoL'de hedefli yetenek görüş ister, arazi engel değildir.
		if (oyuncu == cubukSahibi && cubukHedefi != null && cubukHedefi.isAlive() && suz.test(cubukHedefi)
				&& cubukHedefi.getBoundingBox().distanceToSqr(oyuncu.getEyePosition()) <= menzil * menzil) return cubukHedefi;
		return null;
	}

	/** Gerçek bakış doğrultusunda (blok engeline kadar) {@code suz}'ü sağlayan ilk birim. */
	private static LivingEntity isin(ServerPlayer oyuncu, double menzil, java.util.function.Predicate<LivingEntity> suz) {
		Vec3 goz = oyuncu.getEyePosition();
		Vec3 bitis = goz.add(gercekBakis(oyuncu).scale(menzil));

		HitResult blok = oyuncu.level().clip(new ClipContext(goz, bitis, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, oyuncu));
		if (blok.getType() != HitResult.Type.MISS) {
			bitis = blok.getLocation();
		}

		AABB alan = oyuncu.getBoundingBox().expandTowards(bitis.subtract(goz)).inflate(1.0);
		EntityHitResult sonuc = ProjectileUtil.getEntityHitResult(oyuncu, goz, bitis, alan,
				e -> e instanceof LivingEntity le && suz.test(le), menzil * menzil);
		if (sonuc == null) return null;
		Entity e = sonuc.getEntity();
		return e instanceof LivingEntity le ? le : null;
	}

	/**
	 * Bakılan yerdeki zemin noktası; havaya bakıyorsan menzil sonundan aşağı iner. Zemin yoksa null.
	 * <p>Nokta her zaman bir yüzeyin <b>üstündedir</b> (yarım blok, patika, merdiven, halı dahil gerçek yüksekliğiyle):
	 * eskiden yan yüze (basamak, duvar) ya da yarım bloğa çarpan bakış alanı bloğun içine gömüyordu.
	 * Yan yüze çarpınca: o sütunun tepesi bir bloktan yakınsa tepeye, değilse duvarın önündeki zemine konur.
	 * <p>Nişangah görünen bir birimin (düşman, dost, minyon) üstündeyse nokta onun ayağıdır: LoL'de imleç şampiyonun
	 * üstündeyken tıklanan yer odur. Eskiden ışın birimin içinden geçip arkasındaki uzak zemine düşüyor, alan hedefi ıskalıyordu.
	 */
	public static Vec3 yereNisan(ServerPlayer oyuncu, double menzil) {
		ServerLevel level = oyuncu.level();
		LivingEntity birim = nisangahtaki(oyuncu, menzil, le -> le != oyuncu && le.isAlive() && !le.isSpectator());
		if (birim != null) return zemineOturt(level, birim.position(), 6.0);
		Vec3 goz = oyuncu.getEyePosition();
		Vec3 bitis = goz.add(oyuncu.getLookAngle().scale(menzil));
		BlockHitResult sonuc = level.clip(new ClipContext(goz, bitis, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, oyuncu));
		if (sonuc.getType() == HitResult.Type.MISS) return zemin(level, bitis, 0.0, 14);
		return carpmaZemini(level, sonuc, 14);
	}

	/**
	 * Haritada tıklanan (x, z) için yürünür zemin: {@code y}'ye en yakın, iki blok boşluklu yüzey (ağaç tepesi yerine altındaki
	 * yol). Harita tıklaması yükseklik taşımaz; Vadi'nin kot farkı bir düzine bloğu geçmez, bulunamazsa {@code y}.
	 */
	public static Vec3 haritaZemini(ServerLevel level, double x, double y, double z) {
		int bx = Mth.floor(x), bz = Mth.floor(z), by = Mth.floor(y);
		level.getChunk(bx >> 4, bz >> 4);
		for (int i = 0; i <= 24; i++) {
			for (int isaret = -1; isaret <= 1; isaret += 2) {
				BlockPos p = new BlockPos(bx, by + i * isaret, bz);
				if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()
						&& level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
						&& !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) {
					return new Vec3(x, p.getY(), z);
				}
			}
		}
		return new Vec3(x, y, z);
	}

	/**
	 * Duvar aşan alan nişanı (Roket Zıplayışı gibi konuma sıçrayan atılmalar; nişanı {@code Nisan.alan(...).duvarAsan()}):
	 * nişangah bir birimin üstündeyse {@link #yereNisan} gibi onun ayağı; bakış bir duvarın yan yüzüne çarpıyor ve ardında
	 * geçerli iniş varsa duvarın ardındaki nokta ({@link DuvarAsimi#alanNisani}; istemci önizlemesi aynı hesabı gösterir);
	 * değilse {@link #yereNisan}. LoL'de konum hedefli atılmada imleç duvarın ardındaki zemine konur; Minecraft'ta duvar
	 * zemini sakladığı için duvara bakış "duvarın ardı" sayılır.
	 */
	public static Vec3 yereNisanDuvarAsan(ServerPlayer oyuncu, double menzil) {
		LivingEntity birim = nisangahtaki(oyuncu, menzil, le -> le != oyuncu && le.isAlive() && !le.isSpectator());
		if (birim == null) {
			Vec3 ardi = DuvarAsimi.alanNisani(oyuncu.level(), oyuncu, oyuncu.getEyePosition(), oyuncu.getLookAngle(), menzil);
			if (ardi != null) return ardi;
		}
		return yereNisan(oyuncu, menzil);
	}

	/**
	 * Bir birime çarpan/yapışan şeyin (bomba patlaması, çarpma efekti, sesi) noktası. Sıradan birimde gövde ortası. Üs yapısında
	 * ({@link com.kuzencraft.sampiyonlar.mac.MacYapisi}: kule, inhibitör, nexus) gövde ortası taşın içinde ve yerden metrelerce
	 * yukarıda kalır (efekt havada asılı, ses sisin duvar ışınına takılır): nokta yapının {@code kaynak}'a bakan yüzünün hemen
	 * dışında, zeminden {@code 0,9} blok yukarıdadır. Alan hasarının merkezi yine yapının kendisidir (LoL: patlama hedefin
	 * üstünde); bu yalnız görsel/ses noktası.
	 */
	public static Vec3 carpmaNoktasi(LivingEntity hedef, Vec3 kaynak) {
		if (!(hedef instanceof com.kuzencraft.sampiyonlar.mac.MacYapisi)) return hedef.getBoundingBox().getCenter();
		Level level = hedef.level();
		Vec3 m = hedef.position();
		Vec3 yon = new Vec3(kaynak.x - m.x, 0, kaynak.z - m.z);
		yon = yon.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : yon.normalize();
		// Yüz: kutunun kenarı (kare kutuda yön köşeye bakıyorsa kenar daha uzak); taş taban kutudan taşıyorsa dışarı doğru ilerle
		double yari = hedef.getBbWidth() / 2;
		double kenar = yari / Math.max(Math.abs(yon.x), Math.abs(yon.z));
		Vec3 p = m.add(yon.scale(Math.min(kenar, yari * 1.42) + 0.3));
		for (int i = 0; i < 8 && icinde(level, p.add(0, 0.5, 0)); i++) p = p.add(yon.scale(0.5));
		p = zemineOturt(level, p.add(0, 0.5, 0), 4.0);
		return p.add(0, 0.9, 0);
	}

	/**
	 * Hedefe yapışık/çarpan şeyin sesi ve efekti: hedef üs yapısıysa yapı kaynaklı sayılır ({@link
	 * com.kuzencraft.sampiyonlar.mac.Sis#yapidan}: yapılar her zaman görünür, kuleye yapışan bombanın sesi sise takılmaz);
	 * değilse olduğu gibi (sis süzer).
	 */
	public static void yapidanIse(LivingEntity hedef, Runnable r) {
		if (hedef instanceof com.kuzencraft.sampiyonlar.mac.MacYapisi) com.kuzencraft.sampiyonlar.mac.Sis.yapidan(r);
		else r.run();
	}

	/** Bir blok çarpmasının (ışın, mermi) altındaki/üstündeki yürünebilir yüzey; bkz. {@link #yereNisan}. */
	public static Vec3 carpmaZemini(Level level, BlockHitResult sonuc, double asagi) {
		Vec3 n = sonuc.getLocation();
		Direction yuz = sonuc.getDirection();
		Vec3 normal = new Vec3(yuz.getStepX(), yuz.getStepY(), yuz.getStepZ());
		if (yuz == Direction.UP) {
			Vec3 z = zemin(level, n, 0.05, 1.0);
			return z != null ? z : n;
		}
		Vec3 on = n.add(normal.scale(0.05)); // çarpılan yüzün önündeki hava
		if (yuz == Direction.DOWN) return zemin(level, on, 0.0, asagi);
		Vec3 tepe = zemin(level, n.subtract(normal.scale(0.05)), 1.25, 0.0); // çarpılan sütunun (basamağın) tepesi
		Vec3 onu = zemin(level, on, 0.0, asagi);
		if (tepe != null && (onu == null || tepe.y - n.y <= n.y - onu.y)) return tepe;
		return onu;
	}

	/**
	 * (x, z) sütununda {@code p.y + yukari}'dan {@code p.y - asagi}'ya inerek üstü boş ilk çarpışma yüzeyi
	 * (yarım blok, patika, merdiven, cam dahil gerçek yüksekliğiyle). Arama penceresinde yoksa null.
	 * Gömülmüş bir noktayı yüzeye çıkarmak için {@code yukari}'yı büyük tut.
	 */
	public static Vec3 zemin(Level level, Vec3 p, double yukari, double asagi) {
		int x = Mth.floor(p.x), z = Mth.floor(p.z);
		double ust = p.y + yukari, alt = p.y - asagi;
		BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
		for (int y = Mth.floor(ust); y >= Mth.floor(alt) - 1; y--) {
			bp.set(x, y, z);
			VoxelShape sekil = level.getBlockState(bp).getCollisionShape(level, bp);
			if (sekil.isEmpty()) continue;
			BlockHitResult h = sekil.clip(new Vec3(p.x, y + 1.6, p.z), new Vec3(p.x, y - 0.01, p.z), bp);
			if (h == null) continue; // şekil bu (x, z)'yi örtmüyor (çit kenarı, merdiven yanı...)
			double tepe = h.getLocation().y;
			if (tepe > ust + 1.0E-6) continue; // pencerenin üstünde: içinden başladık, aşağı devam
			if (tepe < alt - 1.0E-6) return null;
			if (!icinde(level, new Vec3(p.x, tepe + 0.02, p.z)) && !icinde(level, new Vec3(p.x, tepe + 0.5, p.z))) {
				return new Vec3(p.x, tepe, p.z);
			}
		}
		return null;
	}

	/**
	 * Nokta bir yüzeyin içine gömülmüşse (yer altında) üstündeki ilk yüzeye çıkarır (en çok 3 blok); değilse olduğu gibi.
	 * Alan merkezleri ve yer görselleri için: havadaki noktayı indirmez.
	 */
	public static Vec3 yuzeyeCikar(Level level, Vec3 p) {
		if (!icinde(level, p.add(0, 0.01, 0))) return p;
		Vec3 z = zemin(level, p, 3.0, 0.0);
		return z != null ? z : p;
	}

	/**
	 * Yerdeki bir şeyin (alan, tuzak, atılma varışı) noktası: gömülmüşse üstteki yüzeye çıkar, havadaysa en çok
	 * {@code asagi} blok aşağıdaki zemine iner; ikisi de yoksa olduğu gibi.
	 */
	public static Vec3 zemineOturt(Level level, Vec3 p, double asagi) {
		if (icinde(level, p.add(0, 0.01, 0))) return yuzeyeCikar(level, p);
		Vec3 z = zemin(level, p, 0.0, asagi);
		return z != null ? z : p;
	}

	/** Nokta bir bloğun gerçek çarpışma şeklinin içinde mi (yarım bloğun boş yarısı, patikanın üstü sayılmaz). */
	public static boolean icinde(Level level, Vec3 p) {
		BlockPos bp = BlockPos.containing(p);
		VoxelShape sekil = level.getBlockState(bp).getCollisionShape(level, bp);
		if (sekil.isEmpty()) return false;
		double x = p.x - bp.getX(), y = p.y - bp.getY(), z = p.z - bp.getZ();
		for (AABB k : sekil.toAabbs()) {
			if (x >= k.minX && x <= k.maxX && y >= k.minY && y < k.maxY && z >= k.minZ && z <= k.maxZ) return true;
		}
		return false;
	}

	/**
	 * Anlık ışın/lazer: {@code bas}'tan {@code yon} doğrultusunda {@code uzunluk} blok (duvarda kesilir),
	 * {@code genislik} yarıçapındaki tüm düşmanlar, yakından uzağa sıralı.
	 * @return [0] = ışının bittiği nokta değil; düşman listesi. Bitiş noktası için {@link #isinSonu}.
	 */
	public static java.util.List<LivingEntity> cizgidekiDusmanlar(ServerPlayer oyuncu, Vec3 bas, Vec3 yon, double uzunluk, double genislik) {
		Vec3 son = isinSonu(oyuncu, bas, yon, uzunluk);
		Vec3 fark = son.subtract(bas);
		double boy = fark.length();
		java.util.List<LivingEntity> sonuc = new java.util.ArrayList<>();
		if (boy < 1.0E-4) return sonuc;
		Vec3 birim = fark.scale(1 / boy);
		AABB kutu = new AABB(bas, son).inflate(genislik + 1);
		for (LivingEntity e : oyuncu.level().getEntitiesOfClass(LivingEntity.class, kutu, x -> KitleKontrol.dusmanMi(oyuncu, x))) {
			Vec3 m = e.getBoundingBox().getCenter();
			double t = m.subtract(bas).dot(birim);
			if (t < 0 || t > boy) continue;
			Vec3 enYakin = bas.add(birim.scale(t));
			double r = genislik + e.getBbWidth() / 2;
			if (m.distanceToSqr(enYakin) <= r * r + e.getBbHeight() * e.getBbHeight() / 4) sonuc.add(e);
		}
		sonuc.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(bas)));
		return sonuc;
	}

	/** Işının duvara çarptığı ya da menzilin bittiği nokta. */
	public static Vec3 isinSonu(ServerPlayer oyuncu, Vec3 bas, Vec3 yon, double uzunluk) {
		Vec3 bitis = bas.add(yon.normalize().scale(uzunluk));
		HitResult blok = oyuncu.level().clip(new ClipContext(bas, bitis, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, oyuncu));
		return blok.getType() == HitResult.Type.MISS ? bitis : blok.getLocation();
	}

	/** Bir noktada katı blok var mı (mermiler duvarda durur); gerçek şekle göre (yarım bloğun boş yarısı katı değil). */
	public static boolean kati(ServerLevel level, Vec3 p) {
		return icinde(level, p);
	}

	/** {@code bakan}'ın takımı bu birimi görüyor mu (savaş sisi, {@link com.kuzencraft.sampiyonlar.mac.Sis}; maç dışında hep görünür)? */
	public static boolean gorunur(ServerPlayer bakan, LivingEntity e) {
		String takim = Takimlar.takimi(bakan);
		return takim == null || !com.kuzencraft.sampiyonlar.mac.Sis.gizliMi(takim, e);
	}

	/**
	 * LoL "yalnız" (Isolated, Parti 20: Boşluk Avcısı): {@code hedef}'in {@code yaricap} (blok, yatay) içinde <b>kendi
	 * tarafından</b> hiçbir birimi yok mu? Sayılanlar: şampiyonlar (kukla dahil), minyonlar, canavarlar, kuleler; sayılmayanlar:
	 * totem (ward), tuzak, kule dışı yapılar, zırh askısı, ölü / izleyici. Takımlı hedefin dostu aynı takımdakilerdir
	 * ({@code Pingler.takimi}); takımsız hedefte (orman canavarı, vanilya yaratığı) takımsız oyuncu-dışı birimler birbirinin
	 * dostudur (LoL: canavarlar canavarların dostu), takımsız oyuncunun takımsız oyuncular.
	 */
	public static boolean yalnizMi(LivingEntity hedef, double yaricap) {
		String takim = com.kuzencraft.sampiyonlar.mac.Pingler.takimi(hedef);
		boolean oyuncu = hedef instanceof net.minecraft.world.entity.player.Player;
		AABB kutu = hedef.getBoundingBox().inflate(yaricap, 4, yaricap);
		for (LivingEntity e : hedef.level().getEntitiesOfClass(LivingEntity.class, kutu, x -> x != hedef && x.isAlive() && !x.isSpectator())) {
			if (e instanceof net.minecraft.world.entity.decoration.ArmorStand || e instanceof com.kuzencraft.sampiyonlar.mac.Totem) continue;
			if (e instanceof Yapi && !(e instanceof com.kuzencraft.sampiyonlar.mac.Kule)) continue;
			double dx = e.getX() - hedef.getX(), dz = e.getZ() - hedef.getZ();
			if (dx * dx + dz * dz > yaricap * yaricap) continue;
			String t = com.kuzencraft.sampiyonlar.mac.Pingler.takimi(e);
			boolean dost = takim != null ? takim.equals(t)
					: t == null && (e instanceof net.minecraft.world.entity.player.Player) == oyuncu;
			if (dost) return false;
		}
		return true;
	}
}
