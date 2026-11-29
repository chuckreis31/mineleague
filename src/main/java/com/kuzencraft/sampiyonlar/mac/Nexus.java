package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Takımın nexusu: üsteki kristal. Yıkılınca o takım kaybeder.
 * <ul>
 *   <li>Hareket etmez, itilmez, kaydedilmez (maç başında oluşturulur, sonunda silinir).</li>
 *   <li>LoL'deki gibi yeteneklerden hasar almaz; sadece rakip takım şampiyonlarının otomatik saldırıları işler
 *       (saldırı gücü kadar). Can, zırh ve yenilenme LoL değerleri ({@link #veri()}).</li>
 * </ul>
 */
public class Nexus extends Mob implements MacYapisi {
	public Nexus(EntityType<? extends Mob> type, Level level) {
		super(type, level);
		setNoAi(true);
		setNoGravity(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder ozellikler() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 5500)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.MOVEMENT_SPEED, 0);
	}

	private boolean minyondan;
	/** Hazır haritada gövde (genişlik, boy): kristal yapıyı kaplar ({@link NexusEngeli}). 0 = türün varsayılanı. */
	private static final EntityDataAccessor<Float> EN = SynchedEntityData.defineId(Nexus.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> BOY = SynchedEntityData.defineId(Nexus.class, EntityDataSerializers.FLOAT);

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(EN, 0F);
		b.define(BOY, 0F);
	}

	/** Gövdeyi haritadaki yapıya göre büyütür (yakın dövüş menzili yapının kenarından ölçülür). */
	public void govdeAyarla(float en, float boy) {
		entityData.set(EN, en);
		entityData.set(BOY, boy);
		refreshDimensions();
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> a) {
		super.onSyncedDataUpdated(a);
		if (EN.equals(a) || BOY.equals(a)) refreshDimensions();
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		float en = entityData.get(EN);
		return en > 0 ? EntityDimensions.fixed(en, entityData.get(BOY)) : super.getDefaultDimensions(pose);
	}

	/** Nexus kristali gövdesinden geniş (düz dünyada kaide, hazır haritada bariyer halkası): duvarına vuruş da sayılır. */
	@Override
	public double tasPayi() {
		return 2.5;
	}

	/** LoL: iki nexus kulesi yıkılmadan (ve bir inhibitör düşmeden) nexus vurulamaz. */
	@Override
	public boolean korunuyor() {
		return !level().isClientSide() && getTeam() != null && !Yapilar.nexusAcik(getTeam().getName());
	}

	@Override
	public String takim() {
		return getTeam() == null ? null : getTeam().getName();
	}

	/** Üs içinde: koridoru yok. */
	@Override
	public String koridor() {
		return null;
	}

	/** Açılmış nexus her yapıdan önce gelir (maçı bitir). */
	@Override
	public int kusatmaSirasi() {
		return -1;
	}

	@Override
	public boolean minyonsuzVurulur() {
		return true;
	}

	/** Minyon otomatik saldırısı (LoL: minyonlar yapılara SG × %60 vurur; çarpanı minyon uygular). */
	public void minyonVurdu(Minyon m, double hasar) {
		if (!Mac.nexusaVurabilir(m, this) || hasar <= 0) return;
		minyondan = true;
		try {
			damageCooldownTime = 0;
			hurtServer((ServerLevel) level(), damageSources().mobAttack(m), (float) com.kuzencraft.sampiyonlar.stat.Hasar.azalt(hasar, zirh()));
		} finally {
			minyondan = false;
		}
	}

	/** Maç ayarındaki can ile doldurur. */
	public void canAyarla(double can) {
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(can);
		setHealth((float) can);
	}

	/** LoL değerleri: {@code lol_degerleri.json → yapilar.nexus} (wiki Nexus: 5500 can, 20 can/sn, 20 zırh, 0 büyü direnci). */
	public static com.google.gson.JsonObject veri() {
		return com.kuzencraft.sampiyonlar.stat.LolVeri.yapilar().getAsJsonObject("nexus");
	}

	/** Zırh (normal vuruşlar {@code Hasar.sonMiktar}'da, minyon vuruşu {@link #minyonVurdu}'da; zırh delme yapıya işlemez). */
	@Override
	public double zirh() {
		return veri().get("zirh").getAsDouble();
	}

	@Override
	public double buyuDirenci() {
		return veri().get("buyuDirenci").getAsDouble();
	}

	/** Testler: hasarı yenilenme karışmadan ölçmek için (MinyonTest). */
	public static boolean yenilenmeKapali;

	/** Saniyede bir (Mac): can yenilenmesi, savaşta da (LoL). @return can değişti mi */
	boolean yenile() {
		if (yenilenmeKapali || !isAlive() || getHealth() >= getMaxHealth()) return false;
		setHealth((float) Math.min(getMaxHealth(), getHealth() + veri().get("yenilenme").getAsDouble()));
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		// /kill gibi komutlar her zaman işler
		if (kaynak.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, kaynak, hasar);
		if (minyondan) {
			boolean sonuc = super.hurtServer(level, kaynak, hasar);
			if (sonuc) Mac.nexusVuruldu(this, null);
			return sonuc;
		}
		// LoL: yapılara sadece otomatik saldırı işler (yetenekler değil)
		if (!com.kuzencraft.sampiyonlar.stat.Hasar.otomatikAktif() || !(kaynak.getEntity() instanceof ServerPlayer p)
				|| !Mac.nexusaVurabilir(p, this)) {
			return false;
		}
		boolean sonuc = super.hurtServer(level, kaynak, hasar);
		if (sonuc) {
			Sis.yapidan(() -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 1.5F, 0.6F));
			Mac.nexusVuruldu(this, p);
		}
		return sonuc;
	}

	@Override
	public void die(DamageSource kaynak) {
		super.die(kaynak);
		Mac.nexusYikildi(this);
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

	/**
	 * Durağan yapı: blok içi etkileri ({@code checkInsideBlocks}) atlanır. Kımıldamasa da her tick bütün gövde kutusundaki
	 * blokları (kule 5×5×8) tarıyordu; PerformansTest'te kalan {@code checkInsideBlocks} payının kaynağı buydu (Ar-Ge 8 P1).
	 */
	@Override
	protected boolean isAffectedByBlocks() {
		return false;
	}

	static { MacDurumu.kanca("Nexus.yenilenmeKapali", () -> yenilenmeKapali = false); } // sıfırlama defteri
}
