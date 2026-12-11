package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.function.BiConsumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Çağrılmış yoldaş birim (LoL "pet": Kor Kız'ın Ateş Ayısı gibi). Sahibinin takımındadır, LoL ölçeğinde can / zırh /
 * büyü direnci taşır ({@link LolBirimi}; minyon gibi hasar alır, şampiyon sayılmaz), süresi ({@code omur}) dolunca ya da
 * sahibi şampiyonu bırakınca kaybolur.
 * <ul>
 *   <li>Hedef: önce sahibin verdiği emir ({@link #emret}), yoksa sahibin son vurduğu düşman ({@link #sahipVurdu}), yoksa
 *       {@code tasma} içindeki en yakın düşman; düşman yoksa sahibinin yanına döner.</li>
 *   <li>Normal vuruşları sahibin adına büyü hasarıdır ({@link Hasar#procHasar}: öldürme/asist sahibine yazılır).</li>
 *   <li>{@code aura} her tick çağrılır (yanma aurası gibi süreli alan etkileri için).</li>
 *   <li>{@link #ofkelen}: süreli saldırı hızı ve hareket hızı artışı (LoL "frenzy").</li>
 * </ul>
 * Görünüş istemcide ({@code YoldasRenderer}); yeni bir yoldaş türü = yeni {@link #tur} değeri + istemcide çizimi.
 * Hareketsiz, sayılı çağrılmış birimler (taret, bitki) bundan türeyen {@link YerlesikBirim}'dir.
 */
public class Yoldas extends PathfinderMob implements LolBirimi {
	/** Görünüş türü (istemci çizimi, {@link #GORUNUS} ile eşitlenir). 0 = ateş ayısı, {@link #TUR_ORUMCEK} = örümcek yavrusu. */
	public int tur;
	/** Görünüş türü: örümcek yavrusu (Parti 21, Örümcek Kraliçe; istemcide vanilya örümcek modeli). */
	public static final int TUR_ORUMCEK = 1;
	/** Görünüş türü: Hiçlik yaratığı (Parti 22, Hiçlik Kâhini; istemcide vanilya endermit modeli, mor). */
	public static final int TUR_HICLIK = 2;
	protected ServerPlayer sahip;
	protected double zirh, buyuDirenci, saldiriHasari, saldiriHizi = 0.625, menzilBlok = 2.7, tasmaBlok = 14;
	protected int omur;
	protected LivingEntity emir, sahipHedefi;
	protected int sahipHedefiKalan;
	protected long sonrakiSaldiri;
	private int ofkeKalan, ofkeToplam;
	private double ofkeHareket;
	/** Öfkeli vuruşların saldırı hızları sırayla (LoL Tibbers: 1,736 → 0,739 söner); son değer tekrar eder. */
	private double[] ofkeSaldiriHizlari = new double[0];
	private int ofkeSaldiriKalan, ofkeSaldiriSirasi;
	/** Sahibi ölünce de kalır (LoL Tibbers: Annie ölünce intikam öfkesi); varsayılan: sahibiyle kaybolur. */
	private boolean sahipOlunceKalir;
	private double lolHareket = 350;
	private BiConsumer<Yoldas, Integer> aura;
	/** Vuruş hasarı hedefe göre çarpan (minyona fazla, epik canavara az...); null = 1. */
	private java.util.function.ToDoubleFunction<LivingEntity> hedefCarpani;
	private int yolTazele;

	/** İstemci çizimi için: saldırı animasyonu (kalan tick) ve öfke. */
	protected static final net.minecraft.network.syncher.EntityDataAccessor<Integer> SALDIRI =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Yoldas.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
	protected static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> OFKE =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Yoldas.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
	/** Görünüş türü ({@link #tur}) istemciye. */
	protected static final net.minecraft.network.syncher.EntityDataAccessor<Integer> GORUNUS =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Yoldas.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
	protected int saldiriAnimasyonu;

	public Yoldas(EntityType<? extends Yoldas> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(SALDIRI, 0);
		b.define(OFKE, false);
		b.define(GORUNUS, 0);
	}

	/** İstemci: saldırı animasyonunun oranı (1 = tam ayağa kalkmış, 0 = dört ayak). */
	public float saldiriOrani() {
		return Math.min(1, entityData.get(SALDIRI) / 6F);
	}

	public boolean ofkeliGorunur() {
		return entityData.get(OFKE);
	}

	/** İstemci: görünüş türü ({@link #tur}). */
	public int gorunus() {
		return entityData.get(GORUNUS);
	}

	public static AttributeSupplier.Builder ozellikler() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 1000)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	/**
	 * Yoldaş çağırır (sahibin takımına girer). @param can LoL canı @param omur tick
	 * @return yoldaş (oluşturulamazsa null)
	 */
	public static Yoldas cagir(ServerPlayer sahip, Vec3 yer, int tur, double can, double zirh, double buyuDirenci,
			double saldiriHasari, double saldiriHizi, double menzilLol, double hareketLol, int omur) {
		ServerLevel level = sahip.level();
		Yoldas y = Sampiyonlar.YOLDAS.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (y == null) return null;
		y.tur = tur;
		y.entityData.set(GORUNUS, tur);
		y.sahip = sahip;
		y.zirh = zirh;
		y.buyuDirenci = buyuDirenci;
		y.saldiriHasari = saldiriHasari;
		y.saldiriHizi = saldiriHizi;
		y.menzilBlok = Math.max(2.2, LolVeri.blok(menzilLol) + 1.2);
		y.lolHareket = hareketLol;
		y.omur = omur;
		y.snapTo(yer.x, yer.y, yer.z, sahip.getYRot(), 0);
		y.setYHeadRot(sahip.getYRot());
		y.setYBodyRot(sahip.getYRot());
		var c = y.getAttribute(Attributes.MAX_HEALTH);
		if (c != null) c.setBaseValue(Math.max(1, can));
		y.setHealth((float) Math.max(1, can));
		y.hizGuncelle();
		level.addFreshEntity(y);
		var takim = sahip.getTeam();
		if (takim != null) level.getServer().getScoreboard().addPlayerToTeam(y.getScoreboardName(), level.getServer().getScoreboard().getPlayerTeam(takim.getName()));
		y.setCustomName(Component.translatable("sampiyonlar.yoldas", sahip.getName()));
		y.setCustomNameVisible(false);
		return y;
	}

	public ServerPlayer sahip() {
		return sahip;
	}

	public Yoldas aura(BiConsumer<Yoldas, Integer> aura) {
		this.aura = aura;
		return this;
	}

	/** Vuruş hasarı hedefe göre çarpılır (Hiçlik yaratıkları: minyona ×3, epik canavara ×0,5). */
	public Yoldas hedefCarpani(java.util.function.ToDoubleFunction<LivingEntity> carpan) {
		this.hedefCarpani = carpan;
		return this;
	}

	public int omur() {
		return omur;
	}

	/** Belirli bir düşmana saldırma emri (LoL'de yoldaşı yeniden yönlendirmek). */
	public void emret(LivingEntity hedef) {
		this.emir = hedef;
	}

	/** Sahibi bir düşmana saldırdı/yetenek vurdu: emir yoksa 4 sn ona yönelir. */
	public void sahipVurdu(LivingEntity hedef) {
		if (hedef == this || !gecerli(hedef)) return;
		sahipHedefi = hedef;
		sahipHedefiKalan = 80;
	}

	/** Öfke: {@code tick} boyunca hareket hızı +{@code hareket} (sönerek) ve sonraki {@code saldiri} vuruş {@code saldiriHizi}. */
	public void ofkelen(int tick, double hareket, double saldiriHizi, int saldiri) {
		ofkelen(tick, hareket, new double[] {saldiriHizi}, saldiri);
	}

	/** Öfke, vuruş vuruş sönen saldırı hızıyla: {@code saldiriHizlari[i]} = i. öfkeli vuruşun hızı (son değer tekrar eder). */
	public void ofkelen(int tick, double hareket, double[] saldiriHizlari, int saldiri) {
		ofkeKalan = tick;
		ofkeToplam = Math.max(1, tick);
		ofkeHareket = hareket;
		ofkeSaldiriHizlari = saldiriHizlari;
		ofkeSaldiriKalan = saldiriHizlari.length == 0 ? 0 : saldiri;
		ofkeSaldiriSirasi = 0;
		hizGuncelle();
	}

	/** Sahibi ölünce kaybolmaz (süresi dolana ya da sahibi yeniden doğana dek). */
	public Yoldas sahipOlunceKalir() {
		this.sahipOlunceKalir = true;
		return this;
	}

	/** Testler için: anlık LoL hareket hızı (öfke dahil). */
	public double lolHareketHizi() {
		return lolHareket * (1 + (ofkeKalan > 0 ? ofkeHareket * ofkeKalan / (double) ofkeToplam : 0));
	}

	public boolean ofkeli() {
		return ofkeKalan > 0 || ofkeSaldiriKalan > 0;
	}

	private void hizGuncelle() {
		double hh = lolHareketHizi();
		var a = getAttribute(Attributes.MOVEMENT_SPEED);
		if (a != null) a.setBaseValue(Minyonlar.hizOzniteligi(hh));
	}

	/** Yoldaşı hemen kaldırır. */
	public void bitir() {
		if (level() instanceof ServerLevel l && getTeam() != null) l.getServer().getScoreboard().removePlayerFromTeam(getScoreboardName());
		discard();
	}

	protected boolean gecerli(LivingEntity h) {
		return h != null && h.isAlive() && h.level() == level() && sahip != null && KitleKontrol.dusmanMi(sahip, h)
				&& !(h instanceof Yapi y && y.korunuyor()) && h.distanceTo(this) < tasmaBlok * 1.5;
	}

	@Override
	protected void registerGoals() {
		// Kendi yapay zekâsı: customServerAiStep
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (sahip == null || sahip.isRemoved() || !sahip.isAlive() && omur > 200 && !sahipOlunceKalir || --omur <= 0) {
			bitir();
			return;
		}
		if (ofkeKalan > 0 && --ofkeKalan % 10 == 0) hizGuncelle();
		if (saldiriAnimasyonu > 0) saldiriAnimasyonu--;
		entityData.set(SALDIRI, saldiriAnimasyonu);
		entityData.set(OFKE, ofkeli());
		if (sahipHedefiKalan > 0) sahipHedefiKalan--;
		// Varlık tick'inde: istisna sunucuyu düşürürdü. Hata sahibin durumunu sıfırlar (birakildi yoldaşı kaldırabilir)
		if (aura != null) Baglam.calistir(sahip, "yoldaş aurası", () -> aura.accept(this, tickCount));
		if (isRemoved()) return;
		if (KitleKontrol.sersemMi(this)) {
			getNavigation().stop();
			return;
		}
		LivingEntity hedef = gecerli(emir) ? emir : sahipHedefiKalan > 0 && gecerli(sahipHedefi) ? sahipHedefi : enYakinDusman();
		if (hedef == null) {
			emir = null;
			if (distanceTo(sahip) > 4 && (yolTazele-- <= 0 || getNavigation().isDone())) {
				getNavigation().moveTo(sahip, 1.0);
				yolTazele = 10;
			}
			return;
		}
		getLookControl().setLookAt(hedef, 30, 30);
		double mesafe = distanceTo(hedef) - hedef.getBbWidth() / 2 - getBbWidth() / 2;
		if (mesafe <= menzilBlok) {
			getNavigation().stop();
			if (level.getGameTime() >= sonrakiSaldiri && !KitleKontrol.silahsizMi(this)) saldir(level, hedef);
		} else if (yolTazele-- <= 0 || getNavigation().isDone()) {
			getNavigation().moveTo(hedef, 1.0);
			yolTazele = 8;
		}
	}

	private LivingEntity enYakinDusman() {
		LivingEntity en = null;
		double enMesafe = Double.MAX_VALUE;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(sahip, position(), tasmaBlok, 4)) {
			if (!gecerli(e)) continue;
			double m = e.distanceToSqr(this);
			if (m < enMesafe) {
				enMesafe = m;
				en = e;
			}
		}
		return en;
	}

	private void saldir(ServerLevel level, LivingEntity hedef) {
		double hiz = saldiriHizi;
		if (ofkeSaldiriKalan > 0) {
			hiz = ofkeSaldiriHizlari[Math.min(ofkeSaldiriSirasi++, ofkeSaldiriHizlari.length - 1)];
			ofkeSaldiriKalan--;
		}
		sonrakiSaldiri = level.getGameTime() + Math.max(4, Math.round(20 / hiz));
		saldiriAnimasyonu = 10;
		Hasar.procHasar(sahip, hedef, saldiriHasari * (hedefCarpani == null ? 1 : hedefCarpani.applyAsDouble(hedef)), Hasar.Tur.BUYU);
		if (ses().saldiri != null) level.playSound(null, getX(), getY(), getZ(), ses().saldiri, SoundSource.HOSTILE, 0.6F, 1.2F);
	}

	/**
	 * Birimin sesleri: saldırı (Yoldas'ın kendi vuruşu), yaralanma, ölüm; null = o an sessiz. Yürüyen yoldaşta görünüş
	 * türünden ({@link #tur}), yerleşik birimde {@code Tanim.ses}'ten. Eskiden hepsi ayı sesiydi (örümcek yavrusu da;
	 * kullanıcı, 10 Aralık 2026).
	 */
	public enum Ses {
		AYI(SoundEvents.POLAR_BEAR_WARNING, SoundEvents.POLAR_BEAR_HURT, SoundEvents.POLAR_BEAR_DEATH),
		ORUMCEK(SoundEvents.SPIDER_AMBIENT, SoundEvents.SPIDER_HURT, SoundEvents.SPIDER_DEATH),
		HICLIK(SoundEvents.ENDERMITE_AMBIENT, SoundEvents.ENDERMITE_HURT, SoundEvents.ENDERMITE_DEATH),
		/** Taret: metal çınlaması, gıcırtı yok. */
		MEKANIK(null, SoundEvents.IRON_GOLEM_DAMAGE, SoundEvents.IRON_GOLEM_DEATH),
		BITKI(null, SoundEvents.BIG_DRIPLEAF_HIT, SoundEvents.AZALEA_LEAVES_BREAK),
		SESSIZ(null, null, null);

		public final net.minecraft.sounds.SoundEvent saldiri, yara, olum;

		Ses(net.minecraft.sounds.SoundEvent saldiri, net.minecraft.sounds.SoundEvent yara, net.minecraft.sounds.SoundEvent olum) {
			this.saldiri = saldiri;
			this.yara = yara;
			this.olum = olum;
		}
	}

	/** Bu birimin sesleri (sunucuda; yerleşik birim ezer). */
	public Ses ses() {
		return tur == TUR_ORUMCEK ? Ses.ORUMCEK : tur == TUR_HICLIK ? Ses.HICLIK : Ses.AYI;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource kaynak) {
		return ses().yara;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return ses().olum;
	}

	/** Sahibinin vurduğu ve sahibine yönelik hasar dışında çevreden (düşme, ateş, boğulma) hasar almaz. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		if (kaynak.getEntity() == null && !kaynak.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		return super.hurtServer(level, kaynak, hasar);
	}

	@Override
	public void die(DamageSource kaynak) {
		super.die(kaynak);
		if (level() instanceof ServerLevel l && getTeam() != null) l.getServer().getScoreboard().removePlayerFromTeam(getScoreboardName());
	}

	@Override
	public boolean fireImmune() {
		return true;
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
	protected int getBaseExperienceReward(ServerLevel level) {
		return 0;
	}

	@Override
	public boolean removeWhenFarAway(double mesafe) {
		return false;
	}

	@Override
	public void checkDespawn() {}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource kaynak) {}
}
