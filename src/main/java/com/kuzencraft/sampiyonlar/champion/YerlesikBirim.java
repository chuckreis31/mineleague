package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Yerleşik (hareketsiz) çağrılmış birim: LoL'deki taret, bitki, asker gibi sahibinin kurduğu, yerinden kımıldamayan, süreli,
 * kendi hedefini seçip ateş eden birimler (Dişli Profesör'ün taretleri, Diken Bahçıvan'ın bitkileri). {@link Yoldas}'tan türer:
 * sahibinin takımındadır, LoL ölçeğinde can / zırh / büyü direnci taşır ({@link LolBirimi}), vuruşları sahibin adına ek hasardır
 * (öldürme / asist sahibine). Farkı:
 * <ul>
 *   <li><b>Hareketsiz</b>: yürümez, itilmez, çekilmez (her tick kurulduğu noktaya döner); yerçekimi ve blok etkileri yok (İ8).</li>
 *   <li><b>Sayılı</b> ({@link Tanim#sinir}): aynı sahibin aynı gruptaki birimi sınırı aşınca en eskisi kalkar (LoL: 4. taret ilkini siler).</li>
 *   <li><b>Hedef</b>: önce sahibin son {@link #sahipVurdu} hedefi (menzildeyse), {@link Tanim#sampiyonOnce} ise menzildeki en yakın
 *       rakip şampiyon, sonra menzildeki en yakın düşman. Hedef aramak 10 tick'te bir (menzil kutusu), hedefsiz birim ucuzdur.</li>
 *   <li><b>Uyku</b> ({@link Tanim#uyku}): sahibi belirli mesafeden uzun süre uzak kalınca ateş etmez (LoL taret "dormant").</li>
 *   <li><b>Vuruş canı</b> ({@link Tanim#vurusCani}): LoL bitkileri gibi canı vuruş sayısıyla ölçülen birimde gelen hasarın
 *       miktarı değil kaynağı sayılır ({@link VurusPuani}: yakın vuruş 8, uzak vuruş 4, yetenek 3, minyon 1, kule 12...).</li>
 *   <li>Minyonlar ve kuleler onu minyon gibi hedefler ({@code Minyon.dusman}, {@code Kule.dusman}); sis kaynağıdır ve siste
 *       gizlenir ({@code mac/Sis}).</li>
 * </ul>
 * Görünüş istemcide {@code client/model/birim/} paketindeki {@code BirimModeli} sınıflarından, {@link Tanim#tur} kimliğiyle
 * (eşitlenen {@link #TUR_VERI}). Şampiyon kendi davranışını {@link Tanim#saldiri} ve {@link Tanim#tick} ile, birim başı durumunu
 * {@link #veri} ile ekler. Maç başı/sonu ve sunucu duruşunda hepsi kalkar (sıfırlama defteri).
 */
public class YerlesikBirim extends Yoldas {
	public static final EntityType<YerlesikBirim> TUR = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			com.kuzencraft.sampiyonlar.Sampiyonlar.id("yerlesik_birim"),
			EntityType.Builder.<YerlesikBirim>of(YerlesikBirim::new, MobCategory.MISC).sized(0.8F, 1.0F).fireImmune().noSave().noSummon()
					.clientTrackingRange(10)
					.build(ResourceKey.create(Registries.ENTITY_TYPE, com.kuzencraft.sampiyonlar.Sampiyonlar.id("yerlesik_birim"))));

	/** Görünüş türü (istemci modeli). */
	public static final EntityDataAccessor<String> TUR_VERI = SynchedEntityData.defineId(YerlesikBirim.class, EntityDataSerializers.STRING);
	/** Uykuda mı (istemci: sönük çizilir). */
	public static final EntityDataAccessor<Boolean> UYKU = SynchedEntityData.defineId(YerlesikBirim.class, EntityDataSerializers.BOOLEAN);
	/** Şampiyona özel küçük görünüş sayısı (ör. taret ışın yükü 0-100). */
	public static final EntityDataAccessor<Integer> GOSTERGE = SynchedEntityData.defineId(YerlesikBirim.class, EntityDataSerializers.INT);

	private static final List<YerlesikBirim> CANLI = new ArrayList<>();
	/** Ölçüm (KutuphaneTest, PerformansTest): kurulan / sınırdan silinen toplam ve hedef aramaları. */
	public static int kurulan, sinirdanSilinen, hedefAramasi;

	/** Sınıfı yükler (varlık türünü ve özniteliklerini kaydeder); mod başlarken bir kez. */
	public static void kaydet() {}

	static {
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TUR, ozellikler());
	}

	/** Vuruş canlı birimde kaynak başına götürülen puan (LoL Zyra bitkisi tablosu). */
	public record VurusPuani(double yakinVurus, double uzakVurus, double yetenek, double ek, double minyon, double buyukMinyon,
			double canavar, double epik, double kule) {
		/** json nesnesinden (eksik anahtar 1). */
		public static VurusPuani oku(com.google.gson.JsonObject o) {
			java.util.function.ToDoubleFunction<String> d = k -> o != null && o.has(k) ? o.get(k).getAsDouble() : 1;
			return new VurusPuani(d.applyAsDouble("yakinVurus"), d.applyAsDouble("uzakVurus"), d.applyAsDouble("yetenek"), d.applyAsDouble("ek"),
					d.applyAsDouble("minyon"), d.applyAsDouble("buyukMinyon"), d.applyAsDouble("canavar"), d.applyAsDouble("epik"), d.applyAsDouble("kule"));
		}
	}

	/** Birimin saldırısı (varsayılan: hedefe sahibin adına {@link Tanim#hasar} ek hasar). */
	public interface Saldiri {
		void saldir(YerlesikBirim birim, LivingEntity hedef);
	}

	/** Kurulacak birimin tarifi (akıcı kurucu). Mesafeler LoL birimi, süreler tick. */
	public static final class Tanim {
		final String tur;
		String grup, adAnahtari;
		double can = 100, zirh, buyuDirenci, hasar, saldiriHizi = 1, menzilLol = 500, gorusLol, uykuGorusLol, uykuMesafeLol;
		Hasar.Tur hasarTur = Hasar.Tur.BUYU;
		int omur = 20 * 8, sinir, uykuGecikme;
		double vurusCani, yakinCarpan = 1, kuleCarpan = 1;
		VurusPuani puan;
		boolean sampiyonOnce;
		Ses ses = Ses.SESSIZ;
		Saldiri saldiri;
		BiConsumer<YerlesikBirim, Integer> tick;

		/** @param tur görünüş kimliği (istemcide aynı kimlikli {@code BirimModeli}); sayım grubu da varsayılan olarak budur */
		public Tanim(String tur) {
			this.tur = tur;
			this.grup = tur;
		}

		public Tanim grup(String g) { grup = g; return this; }
		/** Görünen adın çeviri anahtarı (içerik dilinde; yoksa "sampiyonlar.yoldas"). */
		public Tanim ad(String anahtar) { adAnahtari = anahtar; return this; }
		public Tanim can(double c) { can = c; return this; }
		public Tanim direnc(double zirh, double buyuDirenci) { this.zirh = zirh; this.buyuDirenci = buyuDirenci; return this; }
		/** Vuruş hasarı (sahibin adına, direnç öncesi) ve türü. */
		public Tanim hasar(double h, Hasar.Tur t) { hasar = h; hasarTur = t; return this; }
		public Tanim saldiriHizi(double sh) { saldiriHizi = sh; return this; }
		public Tanim menzil(double lol) { menzilLol = lol; return this; }
		/** Görüş yarıçapı (sis kaynağı; 0 = görmez). */
		public Tanim gorus(double lol) { gorusLol = lol; uykuGorusLol = lol; return this; }
		/** Görüş; uykudayken {@code uykuLol}. */
		public Tanim gorus(double lol, double uykuLol) { gorusLol = lol; uykuGorusLol = uykuLol; return this; }
		public Tanim omur(int tick) { omur = tick; return this; }
		/** Aynı sahibin aynı gruptaki en çok birimi (0 = sınırsız); aşınca en eskisi kalkar. */
		public Tanim sinir(int n) { sinir = n; return this; }
		/** Sahibi {@code mesafeLol}'dan uzakta {@code gecikme} tick kalırsa uyur (ateş etmez). */
		public Tanim uyku(double mesafeLol, int gecikme) { uykuMesafeLol = mesafeLol; uykuGecikme = gecikme; return this; }
		/** Canı vuruş sayısıyla ölçülür: {@code can} puan, kaynak başına {@code puan}. */
		public Tanim vurusCani(double can, VurusPuani puan) { vurusCani = can; this.puan = puan; return this; }
		public Tanim sampiyonOnce() { sampiyonOnce = true; return this; }
		/** Yakın şampiyon vuruşundan ve kuleden gelen hasarın çarpanı (LoL taret: ikisinden %40 fazla). */
		public Tanim gelenCarpan(double yakinVurus, double kule) { yakinCarpan = yakinVurus; kuleCarpan = kule; return this; }
		public Tanim saldiri(Saldiri s) { saldiri = s; return this; }
		/** Yaralanma/ölüm sesi (varsayılan sessiz; taret {@link Ses#MEKANIK}, bitki {@link Ses#BITKI}). */
		public Tanim ses(Ses s) { ses = s; return this; }
		/** Her tick (birim, yaşı). */
		public Tanim tick(BiConsumer<YerlesikBirim, Integer> t) { tick = t; return this; }
	}

	private Tanim tanim;
	private Vec3 capa;
	private long dogum;
	private int yas, uzakKalan, aramaSayac;
	private LivingEntity hedef;
	private double hasarCarpani = 1;
	/** Şampiyonun birim başı durumu (taret ışın yükü, öfke...). */
	public Object veri;

	public YerlesikBirim(EntityType<? extends Yoldas> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setNoAi(true); // yol bulma / bakış denetimi çalışmaz: davranış tick()'te (İ8)
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(TUR_VERI, "");
		b.define(UYKU, false);
		b.define(GOSTERGE, 0);
	}

	public static AttributeSupplier.Builder ozellikler() {
		return Yoldas.ozellikler().add(Attributes.MOVEMENT_SPEED, 0);
	}

	/**
	 * Birim kurar (sahibin takımına girer). Sınır aşılıyorsa önce sahibin o gruptaki en eski birimi kalkar.
	 * @return birim (kurulamazsa null)
	 */
	public static YerlesikBirim kur(ServerPlayer sahip, Vec3 yer, Tanim t) {
		ServerLevel level = sahip.level();
		if (t.sinir > 0) {
			List<YerlesikBirim> eski = sahibin(sahip, t.grup);
			for (int i = 0; i <= eski.size() - t.sinir; i++) {
				eski.get(i).bitir();
				sinirdanSilinen++;
			}
		}
		YerlesikBirim b = TUR.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (b == null) return null;
		b.tanim = t;
		b.sahip = sahip;
		b.zirh = t.zirh;
		b.buyuDirenci = t.buyuDirenci;
		b.saldiriHasari = t.hasar;
		b.saldiriHizi = t.saldiriHizi;
		b.menzilBlok = LolVeri.blok(t.menzilLol);
		b.omur = t.omur;
		b.capa = yer;
		b.dogum = level.getGameTime();
		b.snapTo(yer.x, yer.y, yer.z, sahip.getYRot(), 0);
		b.setYHeadRot(sahip.getYRot());
		b.setYBodyRot(sahip.getYRot());
		double can = t.vurusCani > 0 ? t.vurusCani : Math.max(1, t.can);
		var c = b.getAttribute(Attributes.MAX_HEALTH);
		if (c != null) c.setBaseValue(can);
		b.setHealth((float) can);
		b.entityData.set(TUR_VERI, t.tur);
		level.addFreshEntity(b);
		var takim = sahip.getTeam();
		if (takim != null) level.getServer().getScoreboard().addPlayerToTeam(b.getScoreboardName(), level.getServer().getScoreboard().getPlayerTeam(takim.getName()));
		b.setCustomName(t.adAnahtari != null ? Component.translatable(t.adAnahtari) : Component.translatable("sampiyonlar.yoldas", sahip.getName()));
		b.setCustomNameVisible(false);
		CANLI.add(b);
		kurulan++;
		return b;
	}

	/** Canlı bütün yerleşik birimler. */
	public static List<YerlesikBirim> canli() {
		CANLI.removeIf(b -> !b.isAlive() || b.isRemoved());
		return CANLI;
	}

	/** Sahibin bu gruptaki canlı birimleri (eskiden yeniye). */
	public static List<YerlesikBirim> sahibin(ServerPlayer sahip, String grup) {
		List<YerlesikBirim> l = new ArrayList<>();
		for (YerlesikBirim b : canli()) if (b.sahip == sahip && (grup == null || grup.equals(b.tanim.grup))) l.add(b);
		l.sort(Comparator.comparingLong(b -> b.dogum));
		return l;
	}

	/** Sahibin bu türdeki canlı birimleri (eskiden yeniye; grup değil görünüş türü). */
	public static List<YerlesikBirim> sahibinTuru(ServerPlayer sahip, String tur) {
		List<YerlesikBirim> l = sahibin(sahip, null);
		l.removeIf(b -> !tur.equals(b.tur()));
		return l;
	}

	/** Sahibin bütün birimlerini kaldırır (şampiyon bırakılınca). */
	public static void sahibininHepsiniKaldir(ServerPlayer sahip) {
		for (YerlesikBirim b : new ArrayList<>(canli())) if (b.sahip == sahip) b.bitir();
	}

	public static void hepsiniTemizle() {
		for (YerlesikBirim b : new ArrayList<>(CANLI)) b.bitir();
		CANLI.clear();
	}

	// --- Erişim ------------------------------------------------------------------------------------------------------

	public String tur() {
		return tanim != null ? tanim.tur : entityData.get(TUR_VERI);
	}

	public String grup() {
		return tanim != null ? tanim.grup : tur();
	}

	public int yas() {
		return yas;
	}

	public long dogum() {
		return dogum;
	}

	public LivingEntity hedef() {
		return hedef;
	}

	public double menzilBlok() {
		return menzilBlok;
	}

	public double gorusBlok() {
		return tanim == null ? 0 : LolVeri.blok(uykuda() ? tanim.uykuGorusLol : tanim.gorusLol);
	}

	public boolean uykuda() {
		return entityData.get(UYKU);
	}

	public int gosterge() {
		return entityData.get(GOSTERGE);
	}

	public void gosterge(int g) {
		if (entityData.get(GOSTERGE) != g) entityData.set(GOSTERGE, g);
	}

	public String takim() {
		return getTeam() != null ? getTeam().getName() : null;
	}

	/** Sahibin işareti: {@code tick} boyunca menzildeyse önce bu hedef vurulur (LoL "high-priority mark"). */
	public void isaretle(LivingEntity h, int tick) {
		if (h == this || h == null || !h.isAlive()) return;
		sahipHedefi = h;
		sahipHedefiKalan = tick;
	}

	/** Sahibin bu gruptaki bütün birimlerine işaret ({@link #isaretle}). */
	public static void hepsiniIsaretle(ServerPlayer sahip, String grup, LivingEntity h, int tick) {
		for (YerlesikBirim b : canli()) if (b.sahip == sahip && (grup == null || grup.equals(b.grup()))) b.isaretle(h, tick);
	}

	/** Kalan ömrü yeniler (LoL: Diken Bahçıvan'ın ultisi bitkinin süresini tazeler). */
	public void omurYenile(int tick) {
		omur = tick;
	}

	/** Vuruş hasarını çarpar (öfke). */
	public void hasarCarpani(double c) {
		hasarCarpani = c;
	}

	public double vurusHasari() {
		return saldiriHasari * hasarCarpani;
	}

	/** Saldırı aralığını değiştirir (saldırı / sn). */
	public void saldiriHiziAyarla(double sh) {
		saldiriHizi = sh;
	}

	/** En çok canı {@code carpan} ile büyütür, şimdiki canın {@code iyilesme} oranını ekler. */
	public void canBuyut(double carpan, double iyilesme) {
		var c = getAttribute(Attributes.MAX_HEALTH);
		if (c != null) c.setBaseValue(c.getBaseValue() * carpan);
		setHealth((float) Math.min(getMaxHealth(), getHealth() * (1 + iyilesme)));
	}

	public void ofkeGoster(boolean b) {
		if (entityData.get(OFKE) != b) entityData.set(OFKE, b);
	}

	// --- Davranış ----------------------------------------------------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level) || tanim == null) return;
		if (sahip == null || sahip.isRemoved() || --omur <= 0) {
			bitir();
			return;
		}
		yas++;
		// Hareketsiz: itme, çekme, atılma kurulduğu yerden ayırmaz
		if (position().distanceToSqr(capa) > 1.0E-4) {
			setPos(capa.x, capa.y, capa.z);
			setDeltaMovement(Vec3.ZERO);
		}
		if (saldiriAnimasyonu > 0) {
			saldiriAnimasyonu--;
			entityData.set(SALDIRI, saldiriAnimasyonu);
		}
		if (sahipHedefiKalan > 0) sahipHedefiKalan--;
		if (tanim.tick != null) Baglam.calistir(sahip, "yerleşik birim", () -> tanim.tick.accept(this, yas));
		if (isRemoved()) return;
		// Uyku: sahibi uzakta uzun kalınca ateş etmez
		boolean uyu = false;
		if (tanim.uykuGecikme > 0) {
			boolean uzak = !sahip.isAlive() || sahip.level() != level || sahip.distanceToSqr(this) > sq(LolVeri.blok(tanim.uykuMesafeLol));
			uzakKalan = uzak ? uzakKalan + 1 : 0;
			uyu = uzakKalan >= tanim.uykuGecikme;
		}
		if (entityData.get(UYKU) != uyu) entityData.set(UYKU, uyu);
		if (uyu || KitleKontrol.sersemMi(this) || KitleKontrol.silahsizMi(this)) {
			hedef = null;
			return;
		}
		if (hedef != null && !menzilde(hedef)) hedef = null;
		LivingEntity sh = sahipHedefiKalan > 0 && menzilde(sahipHedefi) ? sahipHedefi : null;
		if (sh != null) hedef = sh;
		else if (hedef == null && --aramaSayac <= 0) {
			aramaSayac = 10;
			hedef = ara(level);
		}
		if (hedef == null) return;
		double dx = hedef.getX() - getX(), dz = hedef.getZ() - getZ();
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		if (level.getGameTime() >= sonrakiSaldiri) {
			sonrakiSaldiri = level.getGameTime() + Math.max(2, Math.round(20 / Math.max(0.05, saldiriHizi)));
			saldiriAnimasyonu = 8;
			entityData.set(SALDIRI, saldiriAnimasyonu);
			LivingEntity h = hedef;
			Baglam.calistir(sahip, "yerleşik birim saldırısı", () -> {
				if (tanim.saldiri != null) tanim.saldiri.saldir(this, h);
				else Hasar.procHasar(sahip, h, vurusHasari(), tanim.hasarTur);
			});
		}
	}

	private static double sq(double d) {
		return d * d;
	}

	/** Hedef geçerli ve menzilde mi (kenardan). */
	public boolean menzilde(LivingEntity h) {
		if (!gecerli(h) || h instanceof Yapi) return false;
		double r = menzilBlok + h.getBbWidth() / 2 + getBbWidth() / 2;
		double dx = h.getX() - getX(), dz = h.getZ() - getZ();
		return dx * dx + dz * dz <= r * r && Math.abs(h.getY() - getY()) < 4 && Hedefleme.gorunur(sahip, h);
	}

	private LivingEntity ara(ServerLevel level) {
		hedefAramasi++;
		double r = menzilBlok + 1;
		AABB kutu = getBoundingBox().inflate(r, 3, r);
		LivingEntity en = null, enSampiyon = null;
		double enM = Double.MAX_VALUE, enSM = Double.MAX_VALUE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, kutu, e -> e != this && e.isAlive())) {
			if (!menzilde(e)) continue;
			double m = e.distanceToSqr(this);
			if (m < enM) {
				enM = m;
				en = e;
			}
			if (e instanceof ServerPlayer && m < enSM) {
				enSM = m;
				enSampiyon = e;
			}
		}
		return tanim.sampiyonOnce && enSampiyon != null ? enSampiyon : en;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void push(Entity e) {}

	@Override
	protected void doPush(Entity e) {}

	@Override
	public void knockback(double guc, double x, double z, DamageSource kaynak, float hasar, boolean etkiden) {}

	@Override
	protected boolean isAffectedByBlocks() {
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		// Yürüyen yoldaş yapay zekâsı yok: davranış tick()'te
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		if (tanim != null && tanim.vurusCani > 0 && tanim.puan != null && kaynak.getEntity() != null) hasar = (float) puan(kaynak.getEntity());
		else if (tanim != null && kaynak.getEntity() instanceof Kule) hasar *= (float) tanim.kuleCarpan;
		else if (tanim != null && kaynak.getEntity() instanceof ServerPlayer sp && Hasar.otomatikAktif() && !Hasar.procAktif()) {
			var st = Hasar.statlar(sp);
			if (st != null && st.menzilBlok() <= LolVeri.blok(300)) hasar *= (float) tanim.yakinCarpan;
		}
		if (hasar <= 0) return false;
		return super.hurtServer(level, kaynak, hasar);
	}

	/** Vuruş canlı birimde bu kaynağın götürdüğü puan. */
	private double puan(Entity k) {
		VurusPuani p = tanim.puan;
		if (k instanceof Kule) return p.kule();
		if (k instanceof ServerPlayer sp) {
			if (Hasar.procAktif()) return p.ek();
			if (Hasar.otomatikAktif()) {
				var st = Hasar.statlar(sp);
				return st != null && st.menzilBlok() > LolVeri.blok(300) ? p.uzakVurus() : p.yakinVurus();
			}
			return p.yetenek();
		}
		if (k instanceof Minyon m) return m.tur() == Minyon.Tur.KUSATMA || m.tur() == Minyon.Tur.SUPER ? p.buyukMinyon() : p.minyon();
		if (k instanceof EpikCanavar) return p.epik();
		if (k instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari) return p.canavar();
		return p.minyon();
	}

	@Override
	public Ses ses() {
		return tanim != null ? tanim.ses : Ses.SESSIZ;
	}

	@Override
	public void bitir() {
		CANLI.remove(this);
		super.bitir();
	}

	@Override
	public void die(DamageSource kaynak) {
		CANLI.remove(this);
		super.die(kaynak);
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("YerlesikBirim", YerlesikBirim::hepsiniTemizle); } // sıfırlama defteri
}
