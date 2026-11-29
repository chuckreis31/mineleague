package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.mac.KahinMercegi;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.Totem;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Gizli tuzak (LoL görünmez tuzak: Zehirli İzci'nin mantarı; ileride kapan/kutu türleri): yere konan, kurulunca rakibe
 * görünmez olan, üstüne basan ilk düşmanla patlayan küçük birim.
 * <ul>
 *   <li><b>Görünürlük</b> ({@link #aciga}): kendi takımı hep görür; kurulurken ({@code kurulma}) herkes görür. Sonra rakip
 *       takım yalnız gerçek görüşle (kule alanı), kendi Kontrol Totemi menzilinde ya da Kâhin Merceği açık bir oyuncusunun
 *       yarıçapında görür. Savaş sisi ({@code mac/Sis}) görünmeyen tuzağı rakip istemcilere hiç göndermez (hilesiz).</li>
 *   <li><b>Hasar</b>: yapı sayılır ({@link Yapi}: yetenekler etkilemez); yalnız onu görebilen rakip şampiyonun normal vuruşu
 *       can götürür (yakın / uzak vuruş başına ayrı miktar).</li>
 *   <li><b>Tetik</b> ({@link #tetikler}): kurulduktan sonra {@code tetikYaricap} içine giren rakip maç birimi: şampiyon
 *       (bot dahil), minyon, kukla, orman/epik canavar. LoL (wiki Zehirli İzci, Noxious Trap): "will explode upon enemy contact";
 *       Nehir Yengeci yalnız saldırı altındayken (kaçarken) tetikler ("Rift Scuttler will not trigger Noxious Trap's
 *       explosion if it is not being attacked"). Vanilya yaratıklar (gerçek dünyaya kurulmuş Vadi) tetiklemez.
 *       Geri çağrı patlamayı yapar, tuzak yok olur.</li>
 * </ul>
 * Görsel: istemcide modeli yok (NoopRenderer); {@link GorselEfekt#varlik} ile tuzağa bağlı efekt çizilir (tuzak istemciye
 * gitmezse efekt de çizilmez). Maç başı/sonu {@link #hepsiniTemizle} (kullanan şampiyonun {@link Champion#macTemizligi}'nden).
 */
public class GizliTuzak extends Mob implements Yapi {
	public static final EntityType<GizliTuzak> TUR = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			com.kuzencraft.sampiyonlar.Sampiyonlar.id("gizli_tuzak"),
			EntityType.Builder.<GizliTuzak>of(GizliTuzak::new, MobCategory.MISC).sized(0.7F, 0.5F).fireImmune().noSave().noSummon()
					.clientTrackingRange(10)
					.build(ResourceKey.create(Registries.ENTITY_TYPE, com.kuzencraft.sampiyonlar.Sampiyonlar.id("gizli_tuzak"))));

	static {
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TUR, ozellikler());
	}

	/** Sınıfı yükler (varlık türünü kaydeder); mod başlarken bir kez çağrılır (şampiyon kurucusu). */
	public static void kaydet() {}

	private static final List<GizliTuzak> CANLI = new ArrayList<>();

	UUID sahip;
	String takim;
	int yas, kurulma, omur, gorselId;
	double tetikYaricap;
	float yakinHasar = 1, uzakHasar = 1;
	long acikKadar;
	String tur = "";
	BiConsumer<GizliTuzak, ServerPlayer> tetik;

	public GizliTuzak(EntityType<? extends Mob> type, Level level) {
		super(type, level);
		setNoAi(true);
		setNoGravity(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder ozellikler() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.MOVEMENT_SPEED, 0);
	}

	/**
	 * Tuzak koyar.
	 * @param tur        sahibine göre tuzak türü (ör. "mantar"; {@link #sahibinkiler} süzgeci)
	 * @param kurulma    kurulma süresi (tick; bu sürede görünür ve tetiklenmez)
	 * @param omur       ömür (tick)
	 * @param tetikYaricap blok
	 * @param can        vuruş sayısı cinsinden can (LoL mantarı 6; uzak vuruş 2, yakın 3 götürür)
	 * @param stil       {@link GorselEfekt} varlık stili (0: görsel yok)
	 * @param tetik      bir düşman basınca (tuzak, sahibi); tuzak sonra kaldırılır
	 */
	public static GizliTuzak koy(ServerPlayer sahip, Vec3 yer, String tur, int kurulma, int omur, double tetikYaricap, float can,
			float yakinHasar, float uzakHasar, int stil, BiConsumer<GizliTuzak, ServerPlayer> tetik) {
		ServerLevel level = sahip.level();
		GizliTuzak t = TUR.create(level, EntitySpawnReason.COMMAND);
		if (t == null) return null;
		t.snapTo(yer.x, yer.y, yer.z, level.getRandom().nextFloat() * 360, 0);
		t.sahip = sahip.getUUID();
		t.takim = Takimlar.takimi(sahip);
		t.tur = tur;
		t.kurulma = kurulma;
		t.omur = omur;
		t.tetikYaricap = tetikYaricap;
		t.yakinHasar = yakinHasar;
		t.uzakHasar = uzakHasar;
		t.tetik = tetik;
		t.getAttribute(Attributes.MAX_HEALTH).setBaseValue(can);
		t.setHealth(can);
		level.addFreshEntity(t);
		if (sahip.getTeam() != null) level.getServer().getScoreboard().addPlayerToTeam(t.getScoreboardName(), sahip.getTeam());
		CANLI.add(t);
		if (stil != 0) t.gorselId = GorselEfekt.varlik(level, stil, t, 1, omur);
		return t;
	}

	public static List<GizliTuzak> canli() {
		CANLI.removeIf(t -> !t.isAlive());
		return CANLI;
	}

	/** Bu oyuncunun bu türdeki canlı tuzakları (eskiden yeniye). */
	public static List<GizliTuzak> sahibinkiler(UUID sahip, String tur) {
		List<GizliTuzak> l = new ArrayList<>();
		for (GizliTuzak t : canli()) if (sahip.equals(t.sahip) && tur.equals(t.tur)) l.add(t);
		return l;
	}

	public String takim() {
		return takim != null ? takim : getTeam() != null ? getTeam().getName() : null;
	}

	public UUID sahip() {
		return sahip;
	}

	public boolean kuruldu() {
		return yas >= kurulma;
	}

	/** {@code tick} süre herkese görünür olur (ör. tetiklenince ya da gözcü). */
	public void acigaCikar(int tick) {
		acikKadar = Math.max(acikKadar, level().getGameTime() + tick);
	}

	/** Bu takım bu tuzağı görebilir mi (sis ayrıca uygulanır)? */
	public boolean aciga(String bakanTakim) {
		String t = takim();
		if (bakanTakim == null || t == null || bakanTakim.equals(t) || !kuruldu()) return true;
		if (level().getGameTime() < acikKadar) return true;
		if (Sis.gercekGorus(bakanTakim, this)) return true;
		double r = LolVeri.blok(LolVeri.gorus("kontrolGorus"));
		for (Totem k : Totemler.canli()) {
			if (k.kontrol() && bakanTakim.equals(k.takim()) && yatayKare(k) <= r * r) return true;
		}
		MinecraftServer sv = level().getServer();
		if (sv != null) {
			for (ServerPlayer o : sv.getPlayerList().getPlayers()) {
				if (o.level() != level() || !bakanTakim.equals(Takimlar.takimi(o)) || !KahinMercegi.aktif(o)) continue;
				double m = KahinMercegi.yaricap(o);
				if (yatayKare(o) <= m * m) return true;
			}
		}
		return false;
	}

	/** Oyuncu bu tuzağı hedef alabilir mi? (görünmezse ya da sisteyse hayır) */
	public boolean hedeflenebilir(ServerPlayer p) {
		String t = Takimlar.takimi(p);
		if (t == null) return true;
		return aciga(t) && !Sis.gizliMi(t, this);
	}

	private double yatayKare(Entity e) {
		double dx = e.getX() - getX(), dz = e.getZ() - getZ();
		return dx * dx + dz * dz;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) return;
		yas++;
		if (yas >= omur) {
			kaldir();
			return;
		}
		if (!kuruldu() || tetik == null || !(level() instanceof ServerLevel sl)) return;
		ServerPlayer s = sl.getServer().getPlayerList().getPlayer(sahip);
		if (s == null || s.level() != level()) return;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(s, position(), tetikYaricap, 2)) {
			if (!tetikler(e)) continue;
			acigaCikar(20);
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.PLAYERS, 1.2F, 0.8F);
			var t = tetik;
			tetik = null;
			Baglam.calistir(s, "tuzak tetiği", () -> t.accept(this, s)); // varlık tick'inde: istisna sunucuyu düşürürdü
			kaldir();
			return;
		}
	}

	/**
	 * Bu (zaten düşman olduğu bilinen) birim tuzağı tetikler mi? Yalnız maç birimleri: şampiyon, minyon, kukla, canavar;
	 * Nehir Yengeci yalnız saldırı altındayken (LoL).
	 */
	public static boolean tetikler(LivingEntity e) {
		if (e instanceof com.kuzencraft.sampiyonlar.mac.NehirYengeci y) return y.kaciyor();
		return e instanceof ServerPlayer || e instanceof Minyon || e instanceof Kukla
				|| e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		if (kaynak.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, kaynak, hasar);
		// LoL: yalnız rakip şampiyonun normal vuruşu; görmediği tuzağa vuramaz
		if (!com.kuzencraft.sampiyonlar.stat.Hasar.otomatikAktif() || !(kaynak.getEntity() instanceof ServerPlayer p)
				|| p.isAlliedTo(this) || !hedeflenebilir(p)) {
			return false;
		}
		PlayerState s = AbilityManager.durum(p);
		boolean yakin = s != null && s.statlar != null && s.statlar.veri.yakin();
		setHealth(getHealth() - (yakin ? yakinHasar : uzakHasar));
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 1.0F, 1.2F);
		if (getHealth() <= 0.01F) kaldir();
		return true;
	}

	/** Tuzağı kaldırır (görseliyle). */
	public void kaldir() {
		if (level() instanceof ServerLevel l) {
			if (gorselId != 0) GorselEfekt.bitir(l, gorselId, position());
			l.getServer().getScoreboard().removePlayerFromTeam(getScoreboardName());
		}
		gorselId = 0;
		discard();
		CANLI.remove(this);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void push(Entity e) {}

	@Override
	protected void pushEntities() {}

	@Override
	public void setDeltaMovement(Vec3 v) {
		super.setDeltaMovement(Vec3.ZERO);
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double mesafe) {
		return false;
	}

	/** Maç başı/sonu ve şampiyon bırakılınca: tuzaklar kalkar. */
	public static void hepsiniTemizle() {
		for (GizliTuzak t : new ArrayList<>(CANLI)) t.kaldir();
		CANLI.clear();
	}

	/** Bir oyuncunun bütün tuzakları kalkar. */
	public static void sahibininkileriKaldir(UUID sahip) {
		for (GizliTuzak t : new ArrayList<>(canli())) if (sahip.equals(t.sahip)) t.kaldir();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("GizliTuzak", GizliTuzak::hepsiniTemizle); } // sıfırlama defteri
}
