package com.kuzencraft.sampiyonlar.champion;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Kalıntı: ölen bir birimden geriye kalan, <b>yalnız sahibinin normal vuruşla hedef alabildiği</b> süreli, hareketsiz işaret
 * (LoL: Viego'nun Sis Hortlağı; ileride benzer "cesede tıkla" mekanikleri). Kendi başına hiçbir şey yapmaz; sahibi vurunca
 * {@link #koy}'da verilen geri çağrı çalışır.
 * <ul>
 *   <li><b>Hedef</b>: takımsızdır ve {@link Yapi} sayılır: yetenekler, minyonlar, kuleler, botların hedef seçimi onu görmez;
 *       normal vuruş hedefi yalnız sahibi için ({@code OtomatikSaldiri.hedefOlabilir}). Hasar almaz, itilmez.</li>
 *   <li><b>Ömür</b>: {@code omur} tick sonra kalkar; {@link #omruDurdur} açıkken süre işlemez (LoL: sarılırken hortlağın
 *       süresi dolmaz). Sahibi ölünce / şampiyonu bırakınca kaldırmak sahibin işidir ({@link #sahibininkileriKaldir}).</li>
 *   <li><b>Görsel</b>: istemcide modeli yok (NoopRenderer); {@link GorselEfekt#varlik} ile kalıntıya bağlı efekt çizilir.
 *       {@link #etiket} (eşitlenir) çizene neyin kalıntısı olduğunu söyler (ör. şampiyon kimliği).</li>
 * </ul>
 * Maç başı/sonu ve sunucu duruşunda hepsi kalkar (sıfırlama defteri).
 */
public class Kalinti extends Mob implements Yapi {
	public static final EntityType<Kalinti> TUR = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			com.kuzencraft.sampiyonlar.Sampiyonlar.id("kalinti"),
			EntityType.Builder.<Kalinti>of(Kalinti::new, MobCategory.MISC).sized(0.8F, 1.8F).fireImmune().noSave().noSummon()
					.clientTrackingRange(10)
					.build(ResourceKey.create(Registries.ENTITY_TYPE, com.kuzencraft.sampiyonlar.Sampiyonlar.id("kalinti"))));

	static {
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TUR, ozellikler());
	}

	/** Neyin kalıntısı (çizen okur; ör. şampiyon kimliği). */
	public static final EntityDataAccessor<String> ETIKET = SynchedEntityData.defineId(Kalinti.class, EntityDataSerializers.STRING);
	/** Sahibinin varlık kimliği (istemci: yalnız sahibi nişan alabilsin; -1 bilinmiyor). */
	public static final EntityDataAccessor<Integer> SAHIP_ID = SynchedEntityData.defineId(Kalinti.class, EntityDataSerializers.INT);

	/**
	 * İstemci: bu kalıntı yerel oyuncu için seçilebilir mi (nişangah / tık)? İstemci kodu ayarlar (yalnız sahibine evet):
	 * başkasının nişanını kesmesin, arkasındaki rakibe vurulabilsin. Sunucuda kalıntı hiç seçilmez (ışınlar içinden geçer).
	 */
	public static volatile java.util.function.Predicate<Kalinti> istemciSecilebilir = k -> false;

	/** Sınıfı yükler (varlık türünü kaydeder); mod başlarken bir kez çağrılır. */
	public static void kaydet() {}

	private static final List<Kalinti> CANLI = new ArrayList<>();

	UUID sahip;
	int yas, omur, gorselId;
	boolean durdu;
	BiConsumer<Kalinti, ServerPlayer> vurulunca;
	/** Sahibinin kalıntıya iliştirdiği veri (ör. ödünç kitin kaynağı). */
	public Object veri;

	public Kalinti(EntityType<? extends Mob> type, Level level) {
		super(type, level);
		setNoAi(true);
		setNoGravity(true);
		setPersistenceRequired();
		setSilent(true);
	}

	public static AttributeSupplier.Builder ozellikler() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.MOVEMENT_SPEED, 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(ETIKET, "");
		b.define(SAHIP_ID, -1);
	}

	/**
	 * Kalıntı bırakır.
	 * @param etiket    neyin kalıntısı (istemci çizimi için; boş olabilir)
	 * @param omur      ömür (tick)
	 * @param stil      {@link GorselEfekt} varlık stili (0: görsel yok)
	 * @param vurulunca sahibi normal vuruşla hedef alınca (kalıntı, sahibi); kalıntı kendiliğinden kalkmaz
	 */
	public static Kalinti koy(ServerPlayer sahip, Vec3 yer, String etiket, int omur, int stil, BiConsumer<Kalinti, ServerPlayer> vurulunca) {
		ServerLevel level = sahip.level();
		Kalinti k = TUR.create(level, EntitySpawnReason.COMMAND);
		if (k == null) return null;
		k.snapTo(yer.x, yer.y, yer.z, 0, 0);
		k.sahip = sahip.getUUID();
		k.omur = omur;
		k.vurulunca = vurulunca;
		k.getEntityData().set(ETIKET, etiket == null ? "" : etiket);
		k.getEntityData().set(SAHIP_ID, sahip.getId());
		level.addFreshEntity(k);
		CANLI.add(k);
		if (stil != 0) k.gorselId = GorselEfekt.varlik(level, stil, k, 1, omur + 400);
		return k;
	}

	public static List<Kalinti> canli() {
		CANLI.removeIf(k -> !k.isAlive());
		return CANLI;
	}

	/** Bu oyuncunun canlı kalıntıları (eskiden yeniye). */
	public static List<Kalinti> sahibinkiler(UUID sahip) {
		List<Kalinti> l = new ArrayList<>();
		for (Kalinti k : canli()) if (sahip.equals(k.sahip)) l.add(k);
		return l;
	}

	public UUID sahip() {
		return sahip;
	}

	public String etiket() {
		return getEntityData().get(ETIKET);
	}

	/** Bu oyuncu sahibi mi (normal vuruş hedefi olabilir mi)? */
	public boolean sahibi(ServerPlayer p) {
		return p != null && p.getUUID().equals(sahip);
	}

	/** İstemci: yerel oyuncu sahibi mi? */
	public boolean sahibiIstemcide(Entity yerel) {
		return yerel != null && getEntityData().get(SAHIP_ID) == yerel.getId();
	}

	/** Ömür sayacı dursun / işlesin (LoL: sarılan hortlağın süresi dolmaz). */
	public void omruDurdur(boolean dur) {
		durdu = dur;
	}

	/** Kalan ömür (tick). */
	public int kalan() {
		return Math.max(0, omur - yas);
	}

	/** {@code OtomatikSaldiri}: sahibi normal vuruşla hedef aldı (menzil ve kitle kontrol denetimi yapıldı). */
	public void vuruldu(ServerPlayer p) {
		if (vurulunca != null && sahibi(p) && isAlive()) vurulunca.accept(this, p);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) return;
		if (!durdu) yas++;
		if (yas >= omur) kaldir();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		return kaynak.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, kaynak, hasar);
	}

	/** Kalıntıyı kaldırır (görseliyle). */
	public void kaldir() {
		if (gorselId != 0 && level() instanceof ServerLevel l) GorselEfekt.bitir(l, gorselId, position());
		gorselId = 0;
		discard();
		CANLI.remove(this);
	}

	@Override
	public boolean isPickable() {
		return level().isClientSide() && !isRemoved() && istemciSecilebilir.test(this);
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

	/** Maç başı/sonu: kalıntılar kalkar. */
	public static void hepsiniTemizle() {
		for (Kalinti k : new ArrayList<>(CANLI)) k.kaldir();
		CANLI.clear();
	}

	/** Bir oyuncunun bütün kalıntıları kalkar (öldü, şampiyonu bıraktı). */
	public static void sahibininkileriKaldir(UUID sahip) {
		for (Kalinti k : new ArrayList<>(canli())) if (sahip.equals(k.sahip)) k.kaldir();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Kalinti", Kalinti::hepsiniTemizle); } // sıfırlama defteri
}
