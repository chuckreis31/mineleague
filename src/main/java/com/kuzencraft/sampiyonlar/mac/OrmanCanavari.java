package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.LolBirimi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Orman canavarı (LoL kampı). Kampında bekler; bir şampiyon kampa vurunca bütün kamp ona saldırır. Kamp merkezinden
 * tasma mesafesinden (650 birim) uzağa çekilirse ya da hedef kaybolursa geri döner ve geri dönerken saniyede canının
 * %6'sını yeniler; kampa varınca canı dolar. Değerler {@code lol_degerleri.json → orman}. Takımı yoktur (iki takım da avlar),
 * minyon ve kuleler onu görmez.
 */
public class OrmanCanavari extends PathfinderMob implements LolBirimi {
	private static final EntityDataAccessor<String> TUR = SynchedEntityData.defineId(OrmanCanavari.class, EntityDataSerializers.STRING);

	// --- sunucu ---
	private Orman.Kamp kamp;
	private Vec3 ev = Vec3.ZERO;
	private int seviye = 1;
	private double sg, zirh, buyuDirenci, menzilBlok;
	private int saldiriAraligi, sonrakiSaldiri, yolTazele;
	private ServerPlayer hedef;
	private boolean donuyor;

	public OrmanCanavari(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder ozellikler() {
		return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 1000).add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(TUR, "");
	}

	@Override
	protected void registerGoals() {}

	public String tur() {
		return entityData.get(TUR);
	}

	/** Ejderha kutsaması (Draconic): bölgenin türü; kutsanmamışsa null. */
	String draconic;

	public String draconic() {
		return draconic;
	}

	private JsonObject veri() {
		return LolVeri.orman().getAsJsonObject("turler").getAsJsonObject(tur());
	}

	/**
	 * Canavar seviyesine göre değer: türün {@code tablolar}'ında bu stat varsa 1. seviye değeri × wiki çarpan tablosu
	 * ({@code orman.carpanlar}, Template:Jungle monster stat); yoksa (nehir yengeci) 1 → 18 doğrusal.
	 */
	public static double seviyeli(JsonObject t, String ad, int seviye) {
		var a = t.getAsJsonArray(ad);
		if (t.has("tablolar") && t.getAsJsonObject("tablolar").has(ad)) {
			var tablo = LolVeri.orman().getAsJsonObject("carpanlar").getAsJsonArray(t.getAsJsonObject("tablolar").get(ad).getAsString());
			return a.get(0).getAsDouble() * tablo.get(Math.max(0, Math.min(tablo.size() - 1, seviye - 1))).getAsDouble();
		}
		return LolVeri.seviyeArasi(a.get(0).getAsDouble(), a.get(1).getAsDouble(), seviye);
	}

	void kur(String tur, Orman.Kamp kamp, Vec3 ev, int seviye) {
		entityData.set(TUR, tur);
		this.kamp = kamp;
		this.ev = ev;
		this.seviye = seviye;
		JsonObject t = veri();
		double can = seviyeli(t, "can", seviye);
		sg = seviyeli(t, "sg", seviye);
		zirh = t.get("zirh").getAsDouble();
		buyuDirenci = t.get("buyuDirenci").getAsDouble();
		menzilBlok = LolVeri.blok(t.get("menzil").getAsDouble());
		saldiriAraligi = Math.max(1, (int) Math.round(20 / t.get("saldiriHizi").getAsDouble()));
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(can);
		setHealth((float) can);
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Minyonlar.hizOzniteligi(t.get("hareketHizi").getAsDouble()));
		getAttribute(Attributes.SCALE).setBaseValue(t.get("boy").getAsDouble());
	}

	public int seviye() {
		return seviye;
	}

	public double sg() {
		return sg;
	}

	public ServerPlayer hedef() {
		return hedef;
	}

	public boolean donuyor() {
		return donuyor;
	}

	Orman.Kamp kamp() {
		return kamp;
	}

	@Override
	public double zirh() {
		return zirh;
	}

	@Override
	public double buyuDirenci() {
		return buyuDirenci;
	}

	// --- Yapay zekâ ------------------------------------------------------------------------------------

	/** Kampa saldırıldı (Orman çağırır): dönüşteyken bile tasma içindeyse geri döner ve saldırır. */
	void saldirildi(ServerPlayer p) {
		if (!uygun(p)) return;
		if (donuyor && ev.distanceTo(position()) > tasma()) return;
		donuyor = false;
		if (hedef == null || !uygun(hedef)) hedef = p;
	}

	/** Tasma yarıçapı (blok; json {@code orman.tasma}). Sabır çubuğu ve çekme sınırı halkası da bunu gösterir (A9). */
	public double tasma() {
		return LolVeri.blok(LolVeri.orman().get("tasma").getAsDouble());
	}

	/** Kampındaki yeri (geri döndüğü nokta). */
	public Vec3 ev() {
		return ev;
	}

	/** Kampına yatay uzaklığı (blok); tasmayı aşınca hedefini bırakıp döner. */
	public double evdenUzak() {
		return Math.sqrt(Math.pow(getX() - ev.x, 2) + Math.pow(getZ() - ev.z, 2));
	}

	private static boolean uygun(ServerPlayer p) {
		return p != null && p.isAlive() && !p.isSpectator() && !p.isCreative() && !Mac.oluMu(p);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		// Draconic (ejderha kutsaması): bölgenin renginde parıltı
		if (draconic != null && tickCount % 6 == 0) {
			level.sendParticles(EjderBolgesi.renk(Orman.draconicRengi(draconic)), getX(), getY() + getBbHeight() * 0.6, getZ(), 3,
					getBbWidth() * 0.6, getBbHeight() * 0.4, getBbWidth() * 0.6, 0);
		}
		if (kamp == null) return;
		double evdenUzak = Math.sqrt(Math.pow(getX() - ev.x, 2) + Math.pow(getZ() - ev.z, 2));
		if (hedef != null && (!uygun(hedef) || evdenUzak > tasma() || hedef.distanceTo(this) > tasma() * 2)) {
			hedef = null;
			donuyor = true;
		}
		if (donuyor) {
			if (tickCount % 20 == 0) heal((float) (getMaxHealth() * LolVeri.orman().get("sifirlamaYenilenme").getAsDouble()));
			if (evdenUzak < 1.2) {
				donuyor = false;
				setHealth(getMaxHealth());
				getNavigation().stop();
			} else if (yolTazele-- <= 0 || getNavigation().isDone()) {
				getNavigation().moveTo(ev.x, ev.y, ev.z, 1.3);
				yolTazele = 10;
			}
			return;
		}
		if (hedef == null) {
			if (evdenUzak > 1.5 && (yolTazele-- <= 0 || getNavigation().isDone())) {
				getNavigation().moveTo(ev.x, ev.y, ev.z, 1.0);
				yolTazele = 20;
			}
			return;
		}
		getLookControl().setLookAt(hedef, 30, 30);
		double mesafe = Math.max(0, distanceTo(hedef) - hedef.getBbWidth() / 2 - getBbWidth() / 2);
		if (mesafe <= menzilBlok) {
			getNavigation().stop();
			if (tickCount >= sonrakiSaldiri) saldir(hedef);
		} else if (yolTazele-- <= 0 || getNavigation().isDone()) {
			getNavigation().moveTo(hedef, 1.0);
			yolTazele = 8;
		}
	}

	/** Bu vuruşun hasarı (zırhtan önce) ve türü. */
	public double vurusHasari(ServerPlayer p) {
		JsonObject t = veri();
		double h = sg;
		if (t.has("anlikCanFiziksel")) h += t.get("anlikCanFiziksel").getAsDouble() * p.getHealth();
		return h;
	}

	private void saldir(ServerPlayer p) {
		sonrakiSaldiri = tickCount + saldiriAraligi;
		swingForAttack(InteractionHand.MAIN_HAND);
		JsonObject t = veri();
		boolean buyu = t.has("buyuHasari") && t.get("buyuHasari").getAsBoolean();
		double h = vurusHasari(p);
		if (t.has("anlikCanBuyu")) h += t.get("anlikCanBuyu").getAsDouble() * p.getHealth();
		Minyonlar.saldiriKaydi(this, p);
		Hasar.birimden(this, p, h, buyu ? Hasar.Tur.BUYU : Hasar.Tur.FIZIKSEL);
		level().playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 0.5F, 1.2F);
	}

	// --- Hasar, ölüm ---------------------------------------------------------------------------------------

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		// LoL'de canavarlar çevreden hasar almaz (duvar içinde boğulma, düşme, lav...); sadece saldırılar ve /kill
		if (kaynak.getEntity() == null && !kaynak.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		boolean sonuc = super.hurtServer(level, kaynak, hasar);
		if (sonuc && kaynak.getEntity() instanceof ServerPlayer p && kamp != null) Orman.kampaSaldirildi(kamp, p);
		return sonuc;
	}

	@Override
	public void die(DamageSource kaynak) {
		boolean ilk = !isRemoved() && !dead;
		super.die(kaynak);
		if (ilk && level() instanceof ServerLevel) Orman.oldu(this, kaynak);
	}

	@Override
	protected int getBaseExperienceReward(ServerLevel level) {
		return 0;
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
	 * Blok içi etkileri (basınç plakası, kamp ateşi, örümcek ağı, lav...) ve {@code stepOn} atlanır: Vadi'de bu birimlerin
	 * yolunda böyle blok yok, varlık tick'inin ~%10-18'i buydu (Ar-Ge 3/8 P1). Çarpışma (geçit camı, kalıntı bariyeri) etkilenmez.
	 */
	@Override
	protected boolean isAffectedByBlocks() {
		return false;
	}
}
