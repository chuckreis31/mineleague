package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.Yapi;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Totem (LoL ward): yere dikilen, takımına görüş veren küçük birim. Yönetimi {@link Totemler}.
 * <ul>
 *   <li><b>Gizli Totem</b> (sarı): sınırlı süre, rakibe görünmez (dikildikten sonraki birkaç saniye ve rakip Kontrol
 *       Totemi menzilindeyken hariç).</li>
 *   <li><b>Kontrol Totemi</b> (kırmızı): kalıcı, görünür (sisteyse görünmez), rakip gizli totemleri açığa çıkarır ve kapatır.</li>
 * </ul>
 * Yapı sayılır ({@link Yapi}): yetenekler etkilemez, yalnızca rakip şampiyonun normal vuruşu 1 can götürür.
 */
public class Totem extends Mob implements Yapi {
	public static final int TUR_GIZLI = 0;
	public static final int TUR_KONTROL = 1;
	public static final int TUR_UZAK = 2;

	private static final EntityDataAccessor<Byte> TUR = SynchedEntityData.defineId(Totem.class, EntityDataSerializers.BYTE);

	UUID sahip;
	String takim;
	/** Kalan ömür (tick); -1 = kalıcı. */
	int kalan = -1;
	int yas;
	int sonHasar = -100000;
	/** Uzak Görüş totemi: rakip şampiyon yaklaşınca kırılacağı yas tick'i (-1 = tetiklenmedi). */
	int uzakTetik = -1;

	public Totem(EntityType<? extends Mob> type, Level level) {
		super(type, level);
		setNoAi(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder ozellikler() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 4).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.MOVEMENT_SPEED, 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(TUR, (byte) TUR_GIZLI);
	}

	public int tur() {
		return entityData.get(TUR);
	}

	public boolean kontrol() {
		return tur() == TUR_KONTROL;
	}

	public boolean uzak() {
		return tur() == TUR_UZAK;
	}

	void turAyarla(int t) {
		entityData.set(TUR, (byte) t);
	}

	void kontrolAyarla(boolean k) {
		turAyarla(k ? TUR_KONTROL : TUR_GIZLI);
	}

	public String takim() {
		return takim != null ? takim : getTeam() != null ? getTeam().getName() : null;
	}

	public UUID sahip() {
		return sahip;
	}

	/** Gizli totem görünmezliği bitti mi (dikildikten sonraki görünür süre geçti mi)? Kontrol ve Uzak totem hep görünür. */
	public boolean gizlendi() {
		return tur() == TUR_GIZLI && yas >= Totemler.gizliGorunurTick();
	}

	void adiYaz() {
		Object sure = kalan > 0 ? Component.translatable("sampiyonlar.totem.sure", (kalan + 19) / 20) : "";
		String anahtar = uzak() ? "sampiyonlar.totem.ad.uzak" : kontrol() ? "sampiyonlar.totem.ad.kontrol" : "sampiyonlar.totem.ad.gizli";
		setCustomName(Component.translatable(anahtar, (int) Math.ceil(getHealth()), (int) getMaxHealth(), sure));
		setCustomNameVisible(true);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) return;
		yas++;
		if (kalan > 0 && --kalan == 0) {
			Totemler.sure(this);
			return;
		}
		if (yas % 10 == 0) adiYaz();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		if (kaynak.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, kaynak, hasar);
		// LoL: totemlere sadece rakip şampiyonun normal vuruşu işler, her vuruş 1 can
		if (!com.kuzencraft.sampiyonlar.stat.Hasar.otomatikAktif() || !(kaynak.getEntity() instanceof ServerPlayer p)
				|| p.isAlliedTo(this) || !Totemler.hedeflenebilir(p, this)) {
			return false;
		}
		sonHasar = yas;
		setHealth(getHealth() - 1 - com.kuzencraft.sampiyonlar.stat.EsyaPasifleriNisanci.totemEkVurus(p, this)); // Karartma: ek vuruş
		level.playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.GLASS_HIT, net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 1.2F);
		if (getHealth() <= 0.01F) Totemler.kirildi(this, p);
		else adiYaz();
		return true;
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
}
