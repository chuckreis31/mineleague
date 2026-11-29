package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Kule ve inhibitörün ortak tabanı: kıpırdamaz, itilmez, kaydedilmez; haritadaki taş yapının içinde durur (görünmez,
 * istemci üstüne can çubuğu çizer). LoL'deki gibi yalnızca rakip şampiyonların normal vuruşları ve minyonlar hasar verir;
 * önündeki yapı yıkılmadan hasar almaz ({@link #korunuyor()}).
 */
public abstract class VadiYapisi extends Mob implements MacYapisi {
	public enum Tur {
		DIS("dis", "Dış Kule", 7, 9), IC("ic", "İç Kule", 7, 9), INHIB_KULE("inhibKule", "İnhibitör Kulesi", 5, 8),
		NEXUS_KULE("nexusKule", "Nexus Kulesi", 5, 8), INHIBITOR("inhibitor", "İnhibitör", 5, 4);

		public final String id, ad;
		public final float genislik, yukseklik;

		Tur(String id, String ad, float genislik, float yukseklik) {
			this.id = id;
			this.ad = ad;
			this.genislik = genislik;
			this.yukseklik = yukseklik;
		}

		public static Tur bul(String id) {
			for (Tur t : values()) if (t.id.equals(id)) return t;
			throw new IllegalArgumentException("yapı türü: " + id);
		}

		public boolean kule() {
			return this != INHIBITOR;
		}
	}

	private static final EntityDataAccessor<Byte> TUR = SynchedEntityData.defineId(VadiYapisi.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> TAKIM = SynchedEntityData.defineId(VadiYapisi.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> KORUNUYOR = SynchedEntityData.defineId(VadiYapisi.class, EntityDataSerializers.BOOLEAN);
	/** Haritadaki taş yapının ölçülen yüksekliği (0 = türün varsayılanı); can çubuğu tepesine çizilir. */
	private static final EntityDataAccessor<Float> BOY = SynchedEntityData.defineId(VadiYapisi.class, EntityDataSerializers.FLOAT);

	/** Sunucu: koridor (nexus kulelerinde null). */
	public String koridor;
	protected double zirh, buyuDirenci;
	private boolean minyondan;
	/** Yapıya işleyen yetenek hasarı sürüyor ({@link #yetenekHasari}; ör. Fırtına Getiren kuleye de vurur). */
	private static boolean yetenekIzni;
	/** Yakında en son düşman minyonu görülen oyun tick'i (arka kapı korumasının 3 sn gecikmesi). */
	int sonMinyonTick = Integer.MIN_VALUE / 2;

	protected VadiYapisi(EntityType<? extends Mob> type, Level level) {
		super(type, level);
		setNoAi(true);
		setNoGravity(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder ozellikler() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 5000).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.MOVEMENT_SPEED, 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(TUR, (byte) 0);
		b.define(TAKIM, (byte) 0);
		b.define(KORUNUYOR, true);
		b.define(BOY, 0F);
	}

	public void kur(Tur tur, String takim, String koridor, double can, double zirh, double buyuDirenci) {
		entityData.set(TUR, (byte) tur.ordinal());
		entityData.set(TAKIM, (byte) (Takimlar.MAVI.equals(takim) ? 0 : 1));
		this.koridor = koridor;
		this.zirh = zirh;
		this.buyuDirenci = buyuDirenci;
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(can);
		setHealth((float) can);
		refreshDimensions();
	}

	/** Yapının haritadaki gerçek yüksekliği (Yapilar ölçer). */
	public void boyAyarla(float boy) {
		entityData.set(BOY, boy);
		refreshDimensions();
	}

	public Tur tur() {
		return Tur.values()[Math.floorMod(entityData.get(TUR), Tur.values().length)];
	}

	public boolean mavi() {
		return entityData.get(TAKIM) == 0;
	}

	@Override
	public String takim() {
		return mavi() ? Takimlar.MAVI : Takimlar.KIRMIZI;
	}

	@Override
	public String koridor() {
		return koridor;
	}

	/** Dıştan içe: dış kule, iç kule, inhibitör kulesi, nexus kulesi, inhibitör ({@link Tur} sırası). */
	@Override
	public int kusatmaSirasi() {
		return tur().ordinal();
	}

	/** Sunucuda kural canlı hesaplanır; istemci eşitlenen bayrağı okur (can çubuğu gri). */
	@Override
	public boolean korunuyor() {
		return level().isClientSide() ? entityData.get(KORUNUYOR) : Yapilar.korunuyor(this);
	}

	void korumaAyarla(boolean k) {
		if (korunuyor() != k) entityData.set(KORUNUYOR, k);
	}

	@Override
	public boolean kuleMi() {
		return tur().kule();
	}

	@Override
	public double zirh() {
		return zirh;
	}

	@Override
	public double buyuDirenci() {
		return buyuDirenci;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> a) {
		super.onSyncedDataUpdated(a);
		if (TUR.equals(a) || BOY.equals(a)) refreshDimensions();
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		Tur t = tur();
		float boy = entityData.get(BOY);
		return EntityDimensions.fixed(t.genislik, boy > 0 ? boy : t.yukseklik);
	}

	// --- Hasar ---------------------------------------------------------------------------------------------

	/** Hasar çarpanı (erken koruma, arka kapı). Alt sınıf geçersiz kılar. */
	protected double hasarCarpani() {
		return Yapilar.hasarCarpani(this);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		if (kaynak.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, kaynak, hasar);
		if (korunuyor() || Mac.asama() != Mac.Asama.OYUN) return false;
		boolean izinli = minyondan || (Hasar.otomatikAktif() || yetenekIzni) && kaynak.getEntity() instanceof ServerPlayer p
				&& Mac.katilimciMi(p) && !Mac.oluMu(p) && !takim().equals(Takimlar.takimi(p));
		if (!izinli) return false;
		Entity saldiran = kaynak.getEntity();
		float once = getHealth();
		boolean sonuc = super.hurtServer(level, kaynak, (float) (hasar * hasarCarpani()));
		if (sonuc && saldiran instanceof ServerPlayer p) Yapilar.vuruldu(this, p);
		if (sonuc) hasarSonrasi(once, saldiran);
		return sonuc;
	}

	/** Hasar işledikten sonra (yıkıldıysa da): kule kaplamaları ve Siper burada. */
	protected void hasarSonrasi(float once, Entity saldiran) {}

	/**
	 * Yapılara da işleyen yetenek hasarı (LoL'de çoğu yetenek yapıya vurmaz; Fırtına Getiren gibi istisnalar için).
	 * Normal yetenek hasarı gibi {@link Hasar#yetenek} üzerinden geçer (direnç, kaplama, Siper); korunan yapıya işlemez.
	 */
	public static float yetenekHasari(ServerPlayer kaynak, VadiYapisi y, double miktar, Hasar.Tur tur) {
		yetenekIzni = true;
		try {
			return Hasar.yetenek(kaynak, y, miktar, tur);
		} finally {
			yetenekIzni = false;
		}
	}

	/** Minyon otomatik saldırısı (çarpanı minyon uygular; yapının zırhı burada). */
	public void minyonVurdu(Minyon m, double hasar) {
		if (korunuyor() || m.takim().equals(takim()) || hasar <= 0) return;
		minyondan = true;
		try {
			damageCooldownTime = 0;
			hurtServer((ServerLevel) level(), damageSources().mobAttack(m), (float) Hasar.azalt(hasar, zirh()));
		} finally {
			minyondan = false;
		}
	}

	@Override
	public void die(DamageSource kaynak) {
		boolean ilk = !isRemoved() && !dead;
		super.die(kaynak);
		if (ilk && level() instanceof ServerLevel) Yapilar.yikildi(this, kaynak);
	}

	@Override
	protected int getBaseExperienceReward(ServerLevel level) {
		return 0;
	}

	// --- Kıpırdamaz ----------------------------------------------------------------------------------------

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

	@Override
	public void checkDespawn() {}

	/**
	 * Durağan yapı: blok içi etkileri ({@code checkInsideBlocks}) atlanır. Kımıldamasa da her tick bütün gövde kutusundaki
	 * blokları (kule 5×5×8) tarıyordu; PerformansTest'te kalan {@code checkInsideBlocks} payının kaynağı buydu (Ar-Ge 8 P1).
	 */
	@Override
	protected boolean isAffectedByBlocks() {
		return false;
	}
}
