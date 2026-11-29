package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.LolBirimi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Epik canavarlar (LoL): ejderha, Kadim Ejderha, Baron, Mor Larva (Voidgrub), çukur kıymığı (Voidmite) ve Çukur Gözcüsü
 * (Rift Herald). Baron ve larva çukurunda sabit durur ve menzilden vurur; ejderha çukurunun içinde yerde yürüyerek kovalar
 * (çukurdan çıkmaz, duvar aşmaz: {@link #yuru}), gözcü ve kıymık yürür. Ejderha ve gözcü tasmalıdır: tasma dışında sabrı (3 sn) biterse kampına döner, dönerken %6/sn yenilenir.
 * 5 sn kimse vurmazsa sıfırlanır ve %6/sn yenilenir. Baron'un kiti {@link BaronKiti}, larvalar {@link Larvalar}, gözcü
 * {@link Gozcu}. Değerler {@code lol_degerleri.json → epik}. Takımı yoktur; minyon ve kuleler onu görmez.
 * Hedefi en yakın birimdir (wiki: "nearest unit, including summons"): şampiyon, kukla, minyon, paralı Gözcü, kıymık.
 * Larva ve Gözcü şampiyon dışına %50 fazla vurur (Cull the Weak). Baron: Varlık (doğunca çevresini iter, içine giren
 * şampiyonu önüne iter) ve Gecikmeli Evrim (30 sn savaş dışı kalmadan seviye atlamaz).
 */
public class EpikCanavar extends PathfinderMob implements LolBirimi {
	/** "ejder:cehennem", "kadim", "baron", "larva", "kiymik" ya da "gozcu". */
	private static final EntityDataAccessor<String> TUR = SynchedEntityData.defineId(EpikCanavar.class, EntityDataSerializers.STRING);

	Vec3 ev = Vec3.ZERO;
	/** Yüzünün döndüğü yatay yön (Baron: haritanın ortasına; vuruş biçimi "önde/arkada" buna göre). */
	Vec3 yon = new Vec3(0, 0, 1);
	private int seviye = 1;
	private double sg, zirh, buyuDirenci, menzilBlok, tasmaBlok;
	private int saldiriAraligi, sonrakiSaldiri;
	LivingEntity hedef;
	int sonVurulma = -100000;
	/** Gecikmeli Evrim: son vurduğu ya da vurulduğu oyun tick'i. */
	int sonSavasTick = -100000;
	/** Yetenek hazırlığı sürerken normal vuruş yok (oyun tick'i). */
	int mesgulBitis;
	/** Kıymık: doğduğu tick (6 sn'de erir). */
	private int dogus;
	private boolean ozelHasar;
	/** Tasma: sabır bitti, kampa dönüyor. */
	private boolean donuyor;
	/** Tasma dışında geçen tick (sabır). */
	private int sabirKaybi;
	/** Ejderha: tick başına blok (LoL hızı). */
	private double yuruyusHizi;
	/** Ejderha: kampın merkezinden en çok bu kadar uzaklaşır (blok; çukurun içi, {@code epik.ejder.mcCukurYaricapi}). */
	private double cukurBlok;
	/** Ejderha: bu tick hedefe yürüyemedi (çukurun sınırı ya da duvar); sabır sayılır. */
	private boolean ulasamiyor;

	public EpikCanavar(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder ozellikler() {
		return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 10000).add(Attributes.MOVEMENT_SPEED, 0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 32);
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

	public boolean baron() {
		return tur().equals("baron");
	}

	public boolean kadim() {
		return tur().equals("kadim");
	}

	public boolean larva() {
		return tur().equals("larva");
	}

	public boolean kiymik() {
		return tur().equals("kiymik");
	}

	public boolean gozcu() {
		return tur().equals("gozcu");
	}

	/** Yerinden kıpırdayan tür mü? (gözcü, kıymık, ejderha ve Kadim). Baron ve larva sabit. */
	public boolean hareketli() {
		return gozcu() || kiymik() || ucan();
	}

	/**
	 * Ejderhalar ve Kadim: çukurunun içinde yerde yürüyerek kovalar ({@link #yuru}). Ad eskiden kaldı (0.57'ye kadar uçardı:
	 * yükselip duvarların üstünden geçiyordu, 21 Kasım maçı).
	 */
	public boolean ucan() {
		return kadim() || tur().startsWith("ejder:");
	}

	/** Tasmadan çıkıp sabrı bitti; kampına dönüyor (yumuşak sıfırlanma). */
	public boolean donuyor() {
		return donuyor;
	}

	/** Ejderhanın türü (cehennem, dag...); diğerlerinde boş. */
	public String element() {
		String t = tur();
		return t.startsWith("ejder:") ? t.substring(6) : "";
	}

	/** İstemci: türün rengi. */
	public int renk() {
		if (baron()) return 0xFFB070FF;
		JsonObject e = LolVeri.epik();
		if (kadim()) return 0xFF000000 | Integer.parseInt(e.getAsJsonObject("kadim").get("renk").getAsString(), 16);
		if (larva() || kiymik()) return 0xFF000000 | Integer.parseInt(e.getAsJsonObject("larva").get("renk").getAsString(), 16);
		if (gozcu()) return 0xFF000000 | Integer.parseInt(e.getAsJsonObject("gozcu").get("renk").getAsString(), 16);
		JsonObject t = e.getAsJsonObject("ejder").getAsJsonObject("turler").getAsJsonObject(element());
		return t == null ? 0xFFFFFFFF : 0xFF000000 | Integer.parseInt(t.get("renk").getAsString(), 16);
	}

	private static double ara(JsonObject o, String ad, double oran) {
		var a = o.getAsJsonArray(ad);
		return a.get(0).getAsDouble() + (a.get(1).getAsDouble() - a.get(0).getAsDouble()) * oran;
	}

	/** {@code en} → 18. seviye doğrusal oran. */
	private double seviyeOrani(int en, int seviye) {
		this.seviye = Math.max(en, Math.min(18, seviye));
		return en >= 18 ? 1 : (this.seviye - en) / (double) (18 - en);
	}

	void kur(String tur, Vec3 ev, int seviye) {
		entityData.set(TUR, tur);
		this.ev = ev;
		JsonObject e = LolVeri.epik();
		double can, boy;
		JsonObject b; // istatistik bloğu
		if (tur.equals("kadim")) {
			b = e.getAsJsonObject("kadim");
			double oran = seviyeOrani(b.get("enAzSeviye").getAsInt(), seviye);
			can = ara(b, "can", oran);
			sg = b.get("sg").getAsDouble();
			zirh = ara(b, "zirh", oran);
			buyuDirenci = ara(b, "buyuDirenci", oran);
			saldiriAraligi = (int) Math.round(20 / b.get("saldiriHizi").getAsDouble());
			boy = 4.5;
		} else if (tur.equals("baron") || tur.equals("larva") || tur.equals("gozcu")) {
			b = e.getAsJsonObject(tur);
			double oran = seviyeOrani(b.get("enAzSeviye").getAsInt(), seviye);
			can = ara(b, "can", oran);
			sg = ara(b, "sg", oran);
			zirh = ara(b, "zirh", oran);
			buyuDirenci = ara(b, "buyuDirenci", oran);
			saldiriAraligi = (int) Math.round(20 / b.get("saldiriHizi").getAsDouble());
			boy = switch (tur) {
				case "baron" -> 1.6;
				case "larva" -> 2.6;
				default -> 1.5;
			};
		} else if (tur.equals("kiymik")) {
			JsonObject l = e.getAsJsonObject("larva");
			b = l.getAsJsonObject("kiymik");
			double oran = seviyeOrani(l.get("enAzSeviye").getAsInt(), seviye);
			can = ara(b, "can", oran);
			sg = ara(b, "sg", oran);
			zirh = 0;
			buyuDirenci = 0;
			saldiriAraligi = Math.max(1, (int) Math.round(20 / b.get("saldiriHizi").getAsDouble()));
			boy = 1.3;
		} else {
			JsonObject d = e.getAsJsonObject("ejder");
			b = d;
			JsonObject t = d.getAsJsonObject("turler").getAsJsonObject(element());
			// LoL: ejderhalar en az 6. seviyede doğar (wiki: Starting level 6), can/zırh 6 → 18 doğrusal
			double oran = seviyeOrani(d.get("enAzSeviye").getAsInt(), seviye);
			can = ara(d, "can", oran) * (t.has("canCarpani") ? t.get("canCarpani").getAsDouble() : 1);
			sg = t.get("sg").getAsDouble();
			zirh = ara(d, "zirh", oran);
			buyuDirenci = ara(d, "buyuDirenci", oran);
			saldiriAraligi = (int) Math.round(20 / t.get("saldiriHizi").getAsDouble());
			boy = 3.5;
		}
		menzilBlok = LolVeri.blok(b.get("menzil").getAsDouble());
		tasmaBlok = b.has("tasma") ? LolVeri.blok(b.get("tasma").getAsDouble()) : 0;
		getAttribute(Attributes.SCALE).setBaseValue(boy);
		if (ucan()) {
			// Ejderha: yol bulucu yerine çukurun içinde düz yürüyüş (customServerAiStep → yuru), çarpışmalı ve yerçekimli
			yuruyusHizi = LolVeri.blok(b.get("hiz").getAsDouble()) / 20;
			cukurBlok = e.getAsJsonObject("ejder").get("mcCukurYaricapi").getAsDouble();
		} else if (hareketli()) {
			setNoGravity(false);
			getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Minyonlar.hizOzniteligi(b.get("hiz").getAsDouble()));
		}
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(can);
		setHealth((float) can);
		dogus = Mac.oyunSuresi();
	}

	public int seviye() {
		return seviye;
	}

	public double sg() {
		return sg;
	}

	public LivingEntity hedef() {
		return hedef;
	}

	/** Seviye atlar (canının oranı korunur): Baron'un Gecikmeli Evrimi. */
	void seviyeAtla(int yeni) {
		if (yeni <= seviye) return;
		float oran = getHealth() / getMaxHealth();
		int d = dogus;
		kur(tur(), ev, yeni);
		dogus = d;
		setHealth(Math.max(1F, getMaxHealth() * oran));
	}

	public double menzilBlok() {
		return menzilBlok;
	}

	@Override
	public double zirh() {
		return zirh;
	}

	@Override
	public double buyuDirenci() {
		return buyuDirenci;
	}

	/** Son 5 sn'de vuruldu ya da hedefi var mı? */
	public boolean savasta() {
		return hedef != null || Mac.oyunSuresi() - sonVurulma <= LolVeri.epik().get("sifirlamaSuresi").getAsDouble() * 20;
	}

	boolean menzilde(LivingEntity p) {
		return gecerliBirim(p) && Math.max(0, p.distanceTo(this) - getBbWidth() / 2) <= menzilBlok;
	}

	/**
	 * Epik canavarın vurabileceği birim: maçtaki şampiyon ya da takımlı LoL birimi (minyon, paralı Gözcü, saldırı
	 * kıymığı, kukla). Canavarlar ve yapılar değil.
	 */
	static boolean gecerliBirim(LivingEntity e) {
		if (e instanceof ServerPlayer p) return gecerliOyuncu(p);
		return e != null && e.isAlive() && e.getTeam() != null && (e instanceof Minyon || e instanceof Kukla);
	}

	/** Şampiyon sayılır mı? (kukla da şampiyon sayılır) — Cull the Weak bunlara işlemez. */
	static boolean sampiyon(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof Kukla;
	}

	/** Larva ve Gözcü şampiyon dışına %50 fazla vurur (wiki Cull the Weak, V26.01). */
	public double zayifCarpani(LivingEntity e) {
		if (sampiyon(e) || !(larva() || gozcu())) return 1;
		return 1 + LolVeri.epik().getAsJsonObject(larva() ? "larva" : "gozcu").get("sampiyonDisi").getAsDouble();
	}

	static boolean gecerliOyuncu(ServerPlayer p) {
		return p != null && p.isAlive() && !p.isSpectator() && !p.isCreative() && !Mac.oluMu(p) && Mac.katilimciMi(p);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		int simdi = Mac.oyunSuresi();
		JsonObject e = LolVeri.epik();
		if (kiymik()) {
			// Çukur kıymığı 6 sn'de erir
			double omur = e.getAsJsonObject("larva").getAsJsonObject("kiymik").get("omur").getAsDouble() * 20;
			if (simdi - dogus >= omur) {
				discard();
				return;
			}
			setHealth((float) Math.max(1, getHealth() - getMaxHealth() / omur));
		}
		if (!hareketli()) {
			// Çukurunda sabit: itilse de yerine döner
			if (ev != Vec3.ZERO && position().distanceToSqr(ev) > 0.01) {
				setPos(ev.x, ev.y, ev.z);
				setDeltaMovement(Vec3.ZERO);
			}
		}
		if (larva()) Larvalar.tick(this, level);
		if (gozcu()) Gozcu.tick(this, level);
		if (baron()) {
			BaronKiti.tick(this, level);
			// Gecikmeli Evrim: 30 sn savaş dışında kalmadan seviye atlamaz
			if (tickCount % 20 == 0 && simdi - sonSavasTick >= e.getAsJsonObject("baron").get("evrimBekleme").getAsDouble() * 20) {
				seviyeAtla(Orman.ortalamaSeviye(level.getServer()));
			}
		}
		// Tasma (wiki Monster, patience): tasma dışında hedefi kovalarken sabrı azalır; bitince yumuşak sıfırlanma
		if (tasmaBlok > 0 && !donuyor) {
			// Ejderha çukurdan çıkmaz: hedefe yürüyemiyorsa (çukurun sınırı/duvar, menzil dışında) da sabrı azalır
			if (hedef != null && (evdenUzak() > tasmaBlok || ulasamiyor)) {
				if (++sabirKaybi >= e.get("sabir").getAsDouble() * 20) {
					donuyor = true;
					hedef = null;
				}
			} else {
				sabirKaybi = 0;
			}
		}
		if (donuyor) {
			// Kampına döner, saniyede canının %6'sını yeniler, tasma dışındaki saldırganları yok sayar
			sabirKaybi = 0;
			if (tickCount % 20 == 0) heal((float) (getMaxHealth() * e.get("sifirlamaYenilenme").getAsDouble()));
			if (evdenUzak() < 1.2) {
				donuyor = false;
				getNavigation().stop();
			} else if (ucan()) {
				yuru(level, ev);
			} else if (tickCount % 10 == 0) {
				getNavigation().moveTo(ev.x, ev.y, ev.z, 1.3);
			}
			return;
		}
		if (hedef != null && !(hareketli() ? gecerliBirim(hedef) && hedef.distanceTo(this) < menzilBlok + 12 : menzilde(hedef))) {
			hedef = null;
			// Ejderha hedefini kampından uzakta kaybetti (kaçtı/öldü): yumuşak sıfırlanmayla kampına döner
			if (ucan() && tasmaBlok > 0 && evdenUzak() > 1.2) {
				donuyor = true;
				return;
			}
		}
		if (hedef == null && (kiymik() || savasta())) {
			// Savaş sürüyor: menzildeki (yürüyenlerde yakındaki) en yakın birime dön (şampiyon, minyon, kukla...)
			hedef = enYakin(level, hareketli() ? menzilBlok + 10 : menzilBlok);
		}
		if (hedef == null) {
			ulasamiyor = false;
			if (ucan() && ev != Vec3.ZERO) {
				if (evdenUzak() > 0.05 || !onGround()) yuru(level, ev);
			} else if (hareketli() && ev != Vec3.ZERO && !kiymik() && position().distanceTo(ev) > 1.5) {
				if (tickCount % 10 == 0) getNavigation().moveTo(ev.x, ev.y, ev.z, 1.0);
			}
			// Sıfırlanma: kimse vurmuyor, yenilen
			if (tickCount % 20 == 0 && getHealth() < getMaxHealth() && !kiymik() && !savasta()) {
				heal((float) (getMaxHealth() * e.get("sifirlamaYenilenme").getAsDouble()));
			}
			return;
		}
		getLookControl().setLookAt(hedef, 30, 30);
		ulasamiyor = false;
		if (simdi < mesgulBitis) {
			getNavigation().stop();
			return;
		}
		if (hareketli()) {
			double m = Math.max(0, hedef.distanceTo(this) - getBbWidth() / 2);
			if (m > menzilBlok) {
				if (ucan()) ulasamiyor = !yuru(level, hedef.position());
				else if (tickCount % 5 == 0) getNavigation().moveTo(hedef, 1.0);
				return;
			}
			getNavigation().stop();
			if (ucan()) {
				yuzunuDondur(hedef.position());
				if (!onGround()) yuru(level, position()); // yere otur
			}
		}
		if (tickCount >= sonrakiSaldiri) {
			// Baron her vuruşta menzilindeki en yakın birimi seçer (wiki: "targets nearest unit"). Eskiden ilk vurana kilitli
			// kalıyordu: arkadan vuran nişancı hem bütün vuruşları hem Baron'un Bakışı'nı (%50 az hasar) yiyordu (21 Kasım maçı).
			if (baron()) {
				LivingEntity yakin = enYakin(level, menzilBlok);
				if (yakin != null) hedef = yakin;
			}
			saldir(level, hedef);
		}
	}

	/** {@code r} blok (+ gövde yarıçapı) içindeki en yakın geçerli birim (şampiyon, minyon, kukla...); yoksa null. */
	private LivingEntity enYakin(ServerLevel level, double r) {
		LivingEntity en = null;
		for (LivingEntity p : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r), EpikCanavar::gecerliBirim)) {
			if (p.distanceTo(this) <= r + getBbWidth() / 2 && (en == null || p.distanceTo(this) < en.distanceTo(this))) en = p;
		}
		return en;
	}

	/** Kampın merkezinden yatay uzaklık (blok). */
	public double evdenUzak() {
		return Math.sqrt(Math.pow(getX() - ev.x, 2) + Math.pow(getZ() - ev.z, 2));
	}

	/**
	 * Ejderha bir tick {@code hedefNokta}'ya doğru yerde yürür (LoL hızıyla). Kampın merkezinden {@link #cukurBlok}'tan fazla
	 * uzaklaşmaz (çukurdan çıkmaz); {@link #move} ile çarpışır (duvara tırmanmaz, adım yüksekliği vanilla 0.6) ve yere oturur.
	 * Eskiden uçuyordu: önündeki en yüksek zeminin üstüne yükselip duvarları aşıyordu (21 Kasım maçı).
	 * @return hedefe doğru ilerleyebildi mi (sınıra ya da duvara takıldıysa false)
	 */
	boolean yuru(ServerLevel level, Vec3 hedefNokta) {
		double dx = hedefNokta.x - getX(), dz = hedefNokta.z - getZ();
		double yatay = Math.sqrt(dx * dx + dz * dz);
		double adim = Math.min(yatay, yuruyusHizi);
		double mx = 0, mz = 0;
		if (yatay > 1e-4) {
			mx = dx / yatay * adim;
			mz = dz / yatay * adim;
			yuzunuDondur(hedefNokta);
		}
		if (cukurBlok > 0 && ev != Vec3.ZERO) {
			double ox = getX() - ev.x, oz = getZ() - ev.z, simdiki = Math.sqrt(ox * ox + oz * oz);
			double nx = ox + mx, nz = oz + mz, sonraki = Math.sqrt(nx * nx + nz * nz);
			if (sonraki > cukurBlok && sonraki > simdiki) {
				if (simdiki >= cukurBlok) {
					mx = 0; // sınırda: yalnız içeri doğru
					mz = 0;
				} else {
					mx = ev.x + nx / sonraki * cukurBlok - getX();
					mz = ev.z + nz / sonraki * cukurBlok - getZ();
				}
			}
		}
		double x0 = getX(), z0 = getZ();
		move(net.minecraft.world.entity.MoverType.SELF, new Vec3(mx, -0.4, mz)); // yerçekimi: zemine oturur
		setDeltaMovement(Vec3.ZERO);
		double ilerleme = Math.sqrt(Math.pow(getX() - x0, 2) + Math.pow(getZ() - z0, 2));
		return adim < 1e-3 || ilerleme >= adim * 0.25;
	}

	/** Gövdeyi ve başı yataydaki bir noktaya çevirir. */
	private void yuzunuDondur(Vec3 n) {
		double dx = n.x - getX(), dz = n.z - getZ();
		if (dx * dx + dz * dz < 1e-6) return;
		float aci = (float) Math.toDegrees(Math.atan2(-dx, dz));
		setYRot(aci);
		yBodyRot = aci;
		yHeadRot = aci;
	}

	void saldiriyiErtele(int tick) {
		sonrakiSaldiri = Math.max(sonrakiSaldiri, tickCount + tick);
	}

	private void saldir(ServerLevel level, LivingEntity p) {
		sonrakiSaldiri = tickCount + saldiriAraligi;
		sonSavasTick = Mac.oyunSuresi();
		Minyonlar.saldiriKaydi(this, p);
		if (baron()) {
			BaronKiti.saldir(this, level, p);
			return;
		}
		double hasar = sg;
		JsonObject e = LolVeri.epik();
		if (gozcu()) hasar += p.getHealth() * e.getAsJsonObject("gozcu").get("anlikCan").getAsDouble();
		boolean yakin = menzilBlok < LolVeri.blok(300);
		if (!yakin) {
			Vec3 a = position().add(0, getBbHeight() * 0.6, 0), b = p.position().add(0, 1, 0);
			DustParticleOptions toz = new DustParticleOptions(renk() & 0xFFFFFF, 2.5F);
			for (int i = 0; i <= 12; i++) {
				Vec3 n = a.lerp(b, i / 12.0);
				level.sendParticles(toz, n.x, n.y, n.z, 2, 0.05, 0.05, 0.05, 0);
			}
		} else {
			swingForAttack(net.minecraft.world.InteractionHand.MAIN_HAND);
		}
		Hasar.birimden(this, p, hasar * zayifCarpani(p), Hasar.Tur.FIZIKSEL);
		level.playSound(null, getX(), getY(), getZ(), larva() || kiymik() ? SoundEvents.SILVERFISH_HURT
				: gozcu() ? SoundEvents.RAVAGER_ATTACK : SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 0.7F, 1.0F);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		if (kaynak.getEntity() == null && !kaynak.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		if (ozelHasar) return super.hurtServer(level, kaynak, hasar);
		// Baron'un Bakışı: son vurduğu birimden %50 az hasar
		if (baron()) hasar *= (float) BaronKiti.bakisCarpani(this, kaynak.getEntity());
		boolean otomatik = Hasar.otomatikAktif() && !Hasar.procAktif();
		boolean sonuc = super.hurtServer(level, kaynak, hasar);
		if (sonuc) sonSavasTick = Mac.oyunSuresi();
		if (sonuc && kaynak.getEntity() instanceof ServerPlayer p && Mac.katilimciMi(p)) {
			sonVurulma = Mac.oyunSuresi();
			saldirgan(p);
			if (gozcu()) Gozcu.vuruldu(this, p, otomatik && isAlive());
			if (larva()) Larvalar.vuruldu(this);
		} else if (sonuc && kaynak.getEntity() instanceof LivingEntity b && !(b instanceof ServerPlayer) && gecerliBirim(b)) {
			// Minyon / paralı Gözcü / kukla vurdu: savaş başlar, hedef olur
			sonVurulma = Mac.oyunSuresi();
			saldirgan(b);
		}
		return sonuc;
	}

	/**
	 * Vuruldu: hedefi yoksa saldırganı hedefler. Dönüşteyken (yumuşak sıfırlanma) yalnızca tasma içinden gelen saldırı
	 * onu geri döndürür (wiki Monster).
	 */
	private void saldirgan(LivingEntity b) {
		if (donuyor) {
			if (Math.sqrt(Math.pow(b.getX() - ev.x, 2) + Math.pow(b.getZ() - ev.z, 2)) > tasmaBlok) return;
			donuyor = false;
		}
		if (hedef == null && (menzilde(b) || hareketli())) hedef = b;
	}

	/** Kendi ek hasarı (göz, larvanın kendini yemesi): bakış/göz kancaları tekrar çalışmasın. */
	void ozel(Runnable r) {
		boolean once = ozelHasar;
		ozelHasar = true;
		try {
			damageCooldownTime = 0;
			r.run();
		} finally {
			ozelHasar = once;
		}
	}

	@Override
	public void die(DamageSource kaynak) {
		boolean ilk = !isRemoved() && !dead;
		super.die(kaynak);
		if (ilk && level() instanceof ServerLevel) Epikler.oldu(this, kaynak);
	}

	@Override
	public boolean isPushable() {
		return false;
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
