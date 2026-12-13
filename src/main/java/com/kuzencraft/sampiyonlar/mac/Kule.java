package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Koridor ve nexus kulesi (LoL 26.01). Menzil 750 birim (merkezden hedefin kenarına); hazır haritada koridor boyunca daha
 * uzun ve duvar ardına vurmaz ({@link #menzilSiniri}, {@link #duvarYok}; harita uyarlaması).
 * <ul>
 *   <li><b>Hedef:</b> menzile ilk giren düşmana kilitlenir; ölene ya da menzilden çıkana dek bırakmaz. Yeni hedef seçerken
 *       önce kuşatma/süper, sonra yakın, sonra büyücü minyon, en son şampiyon.</li>
 *   <li><b>Yardım çağrısı:</b> 1400 birim içinde dost şampiyona hasar veren düşman şampiyon menzildeyse ona döner.</li>
 *   <li><b>Hasar:</b> şampiyona SG (dakikayla artar) fiziksel + her ardışık şampiyon vuruşunda %50 ısınma (en çok %150,
 *       5 sn vurmazsa sıfırlanır); minyona en yüksek canının yüzdesi (yakın %45, büyücü %70, kuşatma %14/11/8, süper %5).</li>
 * </ul>
 */
public class Kule extends VadiYapisi {
	private LivingEntity hedef;
	private int sonrakiAtis;
	private int isinmaYuku;
	private int sonSampiyonVurusu = -10000;
	/** Siper eşiklerinden kaçı geçildi; Siper'in bittiği oyun tick'i. */
	private int esikIndeks;
	/** Siper yüklerinin bitiş tick'leri: her yük kendi süresini sayar (26.01: "overlaps instead of refreshing"). */
	private final List<Integer> siperBitisleri = new ArrayList<>();
	private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> KAPLAMA =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Kule.class, net.minecraft.network.syncher.EntityDataSerializers.BYTE);
	private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> SIPER =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Kule.class, net.minecraft.network.syncher.EntityDataSerializers.BYTE);
	private static final net.minecraft.network.syncher.EntityDataAccessor<Float> MENZIL =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Kule.class, net.minecraft.network.syncher.EntityDataSerializers.FLOAT);
	/** Koridor şeridi (haritaya özgü menzil yalnız bunun içinde): doğrultu açısı (radyan), normal üstündeki alt/üst sınır (blok). */
	private static final net.minecraft.network.syncher.EntityDataAccessor<Float> SERIT_ACI =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Kule.class, net.minecraft.network.syncher.EntityDataSerializers.FLOAT);
	private static final net.minecraft.network.syncher.EntityDataAccessor<Float> SERIT_ALT =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Kule.class, net.minecraft.network.syncher.EntityDataSerializers.FLOAT);
	private static final net.minecraft.network.syncher.EntityDataAccessor<Float> SERIT_UST =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Kule.class, net.minecraft.network.syncher.EntityDataSerializers.FLOAT);
	/** Kristal Büyümesi gücü (0 = yok, 1..100 = en düşükten en yükseğe; istemcide görsel için). */
	private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> KRISTAL =
			net.minecraft.network.syncher.SynchedEntityData.defineId(Kule.class, net.minecraft.network.syncher.EntityDataSerializers.BYTE);
	/** Kristalin büyümeye başladığı oyun tick'i ({@link #YOK} = yok) ve bir sonraki büyüme zamanı (YOK = henüz hesaplanmadı). */
	private static final int YOK = Integer.MIN_VALUE;
	private int kristalBaslangic = YOK, kristalSonraki = YOK;
	private final List<Ucan> ucanlar = new ArrayList<>();
	/** Kuleye hasar veren düşman şampiyonlar → son hasar tick'i (kaplama altını asisti için). */
	private final java.util.Map<java.util.UUID, Integer> hasarVerenler = new java.util.HashMap<>();

	private record Ucan(LivingEntity hedef, int kalan, int toplam, Vec3 cikis) {}

	public Kule(EntityType<? extends Mob> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(KAPLAMA, (byte) 0);
		b.define(SIPER, (byte) 0);
		b.define(MENZIL, 0F);
		b.define(SERIT_ACI, 0F);
		b.define(SERIT_ALT, 0F);
		b.define(SERIT_UST, 0F);
		b.define(KRISTAL, (byte) 0);
	}

	// --- Kristal Büyümesi (26.01) ---------------------------------------------------------------------------

	/** İstemci görseli için güç (0 = yok, 1..100). */
	public int kristal() {
		return entityData.get(KRISTAL);
	}

	private static JsonObject kristalVeri() {
		return LolVeri.yapilar().getAsJsonObject("kristal");
	}

	/** 0 → 1: 60 sn en düşükte bekler, sonra 240 sn'de doğrusal en yükseğe çıkar. */
	private double kristalOlcek(int oyunTick) {
		JsonObject k = kristalVeri();
		double sn = (oyunTick - kristalBaslangic) / 20.0 - k.get("enAzSure").getAsDouble();
		return Math.max(0, Math.min(1, sn / k.get("artisSure").getAsDouble()));
	}

	private void kristalTick(ServerLevel level, int oyunTick) {
		if (!koridorKulesi() || korunuyor()) {
			if (kristal() != 0) entityData.set(KRISTAL, (byte) 0);
			return;
		}
		JsonObject k = kristalVeri();
		if (kristalSonraki == YOK) kristalSonraki = (int) Math.round(k.get("ilk").getAsDouble() * 20);
		if (kristalBaslangic == YOK && oyunTick >= kristalSonraki) {
			// LoL: o an kulenin yanında düşman varsa büyüme ertelenir; düşmanlar gidince kaldığı yerden "ileri sarılır"
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(menzil() + 2, 6, menzil() + 2), this::dusman)) {
				if (menzilde(e)) return;
			}
			kristalBaslangic = kristalSonraki;
		}
		if (kristalBaslangic != YOK) entityData.set(KRISTAL, (byte) Math.max(1, Math.round(100 * kristalOlcek(oyunTick))));
	}

	/** Testler için: kristali {@code saniyeOnce} saniye önce büyümüş yap (negatif → kristali kaldır). */
	public void kristalAyarla(double saniyeOnce) {
		if (saniyeOnce < 0) {
			kristalBaslangic = YOK;
			kristalSonraki = Integer.MAX_VALUE / 2;
			entityData.set(KRISTAL, (byte) 0);
		} else {
			kristalBaslangic = Mac.oyunSuresi() - (int) Math.round(saniyeOnce * 20);
			entityData.set(KRISTAL, (byte) Math.max(1, Math.round(100 * kristalOlcek(Mac.oyunSuresi()))));
		}
	}

	/** Kristal Büyümesi'nin bu oyuncunun vuruşuna ekleyeceği gerçek hasar (yoksa 0). Saldıran takımın ortalama seviyesiyle. */
	public double kristalHasari(ServerPlayer p) {
		if (kristalBaslangic == YOK || Yapilar.arkaKapiAktif(this)) return 0;
		JsonObject k = kristalVeri();
		String takim = com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(p);
		double toplam = 0;
		int n = 0;
		for (ServerPlayer o : Mac.katilimcilar(p.level().getServer())) {
			var st = Hasar.statlar(o);
			if (st == null || takim == null || !takim.equals(com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(o))) continue;
			toplam += st.seviye;
			n++;
		}
		double sv = n == 0 ? (Hasar.statlar(p) == null ? 1 : Hasar.statlar(p).seviye) : toplam / n;
		double s = Math.max(0, Math.min(1, (sv - 1) / 17.0));
		var a = k.getAsJsonArray("sv1");
		var b = k.getAsJsonArray("sv18");
		double enAz = a.get(0).getAsDouble() + (b.get(0).getAsDouble() - a.get(0).getAsDouble()) * s;
		double enCok = a.get(1).getAsDouble() + (b.get(1).getAsDouble() - a.get(1).getAsDouble()) * s;
		return getMaxHealth() * (enAz + (enCok - enAz) * kristalOlcek(Mac.oyunSuresi()));
	}

	private void kristalTuket() {
		kristalBaslangic = YOK;
		kristalSonraki = Mac.oyunSuresi() + (int) Math.round(kristalVeri().get("bekleme").getAsDouble() * 20);
		entityData.set(KRISTAL, (byte) 0);
		if (level() instanceof ServerLevel level) {
			Sis.yapidan(() -> {
				level.sendParticles(new DustParticleOptions(0xB07AFF, 2.2F), getX(), getY() + getBbHeight() * 0.5, getZ(), 60,
						getBbWidth() / 2, getBbHeight() / 3, getBbWidth() / 2, 0.15);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 2.0F, 0.8F);
			});
		}
	}

	/** Şampiyonun normal vuruşu kristali tüketir: vuruşa gerçek hasar eklenir (zırhtan etkilenmez). */
	@Override
	public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource kaynak, float hasar) {
		double ek = 0;
		if (Hasar.otomatikAktif() && kaynak.getEntity() instanceof ServerPlayer p && !korunuyor() && Mac.asama() == Mac.Asama.OYUN
				&& !takim().equals(com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(p))) {
			ek = kristalHasari(p);
		}
		if (kaynak.getEntity() instanceof ServerPlayer p && hasar > 0 && !korunuyor() && Mac.katilimciMi(p)
				&& !takim().equals(com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(p))) {
			hasarVerenler.put(p.getUUID(), Mac.oyunSuresi()); // hasarSonrasi'ndaki kaplama altını bunu görsün diye önce
		}
		boolean sonuc = super.hurtServer(level, kaynak, (float) (hasar + ek));
		if (sonuc && ek > 0) kristalTuket();
		return sonuc;
	}

	/** Son {@code saniye} saniyede bu kuleye hasar vermiş düşman şampiyonların kimlikleri. */
	public java.util.Set<java.util.UUID> sonHasarVerenler(double saniye) {
		int sinir = Mac.oyunSuresi() - (int) Math.round(saniye * 20);
		hasarVerenler.values().removeIf(t -> t < sinir);
		return hasarVerenler.keySet();
	}

	public LivingEntity hedef() {
		return hedef;
	}

	public int isinmaYuku() {
		return isinmaYuku;
	}

	private JsonObject veri() {
		return LolVeri.yapilar().getAsJsonObject("kuleler").getAsJsonObject(tur().id);
	}

	/** Oyun saniyesine göre saldırı gücü (LoL: ilk artış saniyesinden sonra her dakika bir basamak, en yüksekte durur). */
	public double sg(double sn) {
		JsonObject v = veri();
		var a = v.getAsJsonArray("sg");
		var adim = v.getAsJsonArray("sgAdim");
		double bas = a.get(0).getAsDouble(), son = a.get(1).getAsDouble();
		double ilk = adim.get(0).getAsDouble();
		int basamak = sn < ilk ? 0 : (int) Math.floor((sn - ilk) / 60) + 1;
		return Math.min(son, bas + basamak * adim.get(1).getAsDouble());
	}

	// --- Kaplama, Siper, aşınma ----------------------------------------------------------------------------

	/** Koridor kulesi mi? (dış, iç, inhibitör kulesi: kaplama ve Siper yalnız bunlarda) */
	public boolean koridorKulesi() {
		return tur() != Tur.NEXUS_KULE;
	}

	/** Doğunca: koridor kulelerine 5 kaplama. */
	void kaplamaKur() {
		entityData.set(KAPLAMA, (byte) (koridorKulesi() ? LolVeri.yapilar().getAsJsonObject("kaplama").get("sayi").getAsInt() : 0));
		entityData.set(SIPER, (byte) 0);
		siperBitisleri.clear();
		esikIndeks = 0;
	}

	/** Testler için: can dolu, 5 kaplama, Siper yok. */
	public void testSifirla() {
		setHealth(getMaxHealth());
		kaplamaKur();
	}

	/** Kalan kaplama sayısı (istemcide de doğru). */
	public int kaplama() {
		return entityData.get(KAPLAMA);
	}

	/** Etkin Siper yükü (0-4; istemcide de doğru). */
	public int siperYuku() {
		return entityData.get(SIPER);
	}

	/** Siper'in yük başına bonus direnci: 850 birimdeki canlı düşman şampiyon sayısına göre 30 → 50. */
	public double siperYukBasi() {
		JsonObject s = LolVeri.yapilar().getAsJsonObject("siper");
		double r = LolVeri.blok(s.get("yakinMenzil").getAsDouble());
		int n = 0;
		for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(r, 10, r),
				p -> p.isAlive() && !p.isSpectator() && dusman(p))) {
			double dx = p.getX() - getX(), dz = p.getZ() - getZ();
			if (dx * dx + dz * dz <= r * r) n++;
		}
		var a = s.getAsJsonArray("yukBasi");
		int enFazla = s.get("enFazlaSampiyon").getAsInt();
		n = Math.min(enFazla, n);
		double bas = a.get(0).getAsDouble(), son = a.get(1).getAsDouble();
		return n <= 1 ? bas : bas + (son - bas) * (n - 1) / (enFazla - 1);
	}

	private double siperBonusu() {
		int yuk = siperYuku();
		return yuk == 0 || level().isClientSide() ? 0 : yuk * siperYukBasi();
	}

	/** Dış kule aşınmasının basamağı (11:00'den 15:00'e her dakika bir; diğer kulelerde 0). */
	private int asinmaBasamagi() {
		if (tur() != Tur.DIS) return 0;
		JsonObject a = LolVeri.yapilar().getAsJsonObject("asinma");
		int dk = Mac.oyunSuresi() / 20 / 60;
		return Math.max(0, Math.min(a.get("adim").getAsInt(), dk - a.get("baslangicDakika").getAsInt() + 1));
	}

	/** Aşınmanın küresel altından düşürdüğü miktar. */
	public int asinmaAltini() {
		return asinmaBasamagi() * LolVeri.yapilar().getAsJsonObject("asinma").get("altin").getAsInt();
	}

	/** Aşınma: dakikada -10 zırh, -15 büyü direnci (en fazla -40 / -60). */
	private double asinmaDirenci(String anahtar) {
		return asinmaBasamagi() * LolVeri.yapilar().getAsJsonObject("asinma").get(anahtar).getAsDouble();
	}

	@Override
	public double zirh() {
		return Math.max(0, tabloDirenci(super.zirh()) + siperBonusu() - asinmaDirenci("zirh"));
	}

	@Override
	public double buyuDirenci() {
		return Math.max(0, tabloDirenci(super.buyuDirenci()) + siperBonusu() - asinmaDirenci("buyuDirenci"));
	}

	/**
	 * ARAM (Turret → Howling Abyss): dış kulenin zırhı ve büyü direnci 12:00'de 40'a iner. Tür kaydında {@code zirhTablosu}
	 * ([[sn, değer], ...], ikisine birden) varsa o anki değer, yoksa (klasik) kurulumdaki değer.
	 */
	private double tabloDirenci(double kurulu) {
		if (level().isClientSide()) return kurulu;
		JsonObject v = veri();
		return v.has("zirhTablosu") ? LolVeri.zamanTablosu(v.getAsJsonArray("zirhTablosu"), Mac.oyunSuresi() / 20.0) : kurulu;
	}

	@Override
	protected void hasarSonrasi(float once, net.minecraft.world.entity.Entity saldiran) {
		if (!koridorKulesi()) return;
		float oran = Math.max(0, getHealth()) / getMaxHealth();
		// Siper: her eşik bir yük; her yük kendi süresini sayar (26.01: süre yenilenmez, üst üste biner)
		JsonObject s = LolVeri.yapilar().getAsJsonObject("siper");
		var esikler = s.getAsJsonArray("esikler");
		int bitis = Mac.oyunSuresi() + (int) Math.round(s.get("sure").getAsDouble() * 20);
		while (isAlive() && esikIndeks < esikler.size() && oran <= esikler.get(esikIndeks).getAsDouble()) {
			esikIndeks++;
			siperBitisleri.add(bitis);
			while (siperBitisleri.size() > s.get("enFazlaYuk").getAsInt()) siperBitisleri.removeFirst();
			entityData.set(SIPER, (byte) siperBitisleri.size());
		}
		// Kaplama: can json'daki eşiklerin (26.01: %90/75/55/30) altına indikçe bir kaplama düşer, sonuncusu yıkılışta
		JsonObject kv = LolVeri.yapilar().getAsJsonObject("kaplama");
		var kEsik = kv.getAsJsonArray("esikler");
		int gecilen = 0;
		for (int i = 0; i < kEsik.size(); i++) if (oran <= kEsik.get(i).getAsDouble() + 1.0E-6) gecilen++;
		int kalan = isAlive() ? Math.min(kaplama(), kv.get("sayi").getAsInt() - gecilen) : 0;
		int dusen = kaplama() - kalan;
		if (dusen <= 0) return;
		entityData.set(KAPLAMA, (byte) kalan);
		if (level() instanceof ServerLevel level) {
			Sis.yapidan(() -> level.sendParticles(new DustParticleOptions(0xC8C8D0, 2.0F), getX(), getY() + getBbHeight() * 0.6, getZ(),
					30 * dusen, getBbWidth() / 3, getBbHeight() / 4, getBbWidth() / 3, 0.1));
		}
		// Kıran kim olursa olsun (minyon, şampiyon, başka birim) yakındaki rakip şampiyonlar altını alır (LoL 14.19)
		ServerPlayer kiran = saldiran instanceof ServerPlayer p && Mac.katilimciMi(p)
				&& !takim().equals(com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(p)) ? p : null;
		Yapilar.kaplamaAltini(this, kiran, dusen);
	}

	/** En uzun saldırı menzili (blok): haritaya özgü değer varsa o (istemciye eşitlenir), yoksa json'daki 750 birim. */
	public double menzil() {
		float ozel = entityData.get(MENZIL);
		return ozel > 0 ? LolVeri.blok(ozel) : lolMenzili();
	}

	/** LoL'deki kule menzili (750 birim, blok). Koridor şeridi dışında geçerli olan menzil. */
	public static double lolMenzili() {
		return LolVeri.blok(LolVeri.yapilar().get("menzil").getAsDouble());
	}

	/** Haritaya özgü menzil (LoL birimi; 0 = json'daki). Yapilar ve testler. */
	public void menzilAyarla(double birim) {
		entityData.set(MENZIL, (float) birim);
	}

	/**
	 * Koridor şeridi: kulenin önündeki koridor, açısı {@code aciDerece} olan doğrultuda uzanan, normal (-sin, cos) üstünde
	 * kuleye göre [alt, ust] blok aralığındaki bant (koridor duvarları arası, KuleMenzilTest ölçümü). Kule şeridin içindedir.
	 */
	public void seritAyarla(double aciDerece, double alt, double ust) {
		entityData.set(SERIT_ACI, (float) Math.toRadians(aciDerece));
		entityData.set(SERIT_ALT, (float) alt);
		entityData.set(SERIT_UST, (float) ust);
	}

	/** Menzil tam daire değil mi (koridor şeridi var ve haritaya özgü menzil LoL'ünkünden uzun)? */
	public boolean seritli() {
		return (entityData.get(SERIT_ALT) != 0 || entityData.get(SERIT_UST) != 0) && menzil() > lolMenzili();
	}

	/**
	 * Harita uyarlaması (kullanıcı, 14 Kasım 2026: "iç kuleler ormanın içine kadar mesafe alıyor; kısalım ya da özel bir
	 * şekil verelim"): menzil tam daire değil. LoL'ün 750 birimi (13,4 blok) her yönde; haritaya özgü büyütülmüş menzil
	 * ({@link #menzil()}, koridorun uzak kenarına yetişsin diye) yalnız koridor şeridinin içinde. Şerit yoksa düz daire.
	 * Bu, kulenin merkezinden {@code yon} (yatay birim vektör) doğrultusundaki menzil sınırıdır (blok).
	 */
	public double menzilSiniri(double yonX, double yonZ) {
		double uzun = menzil(), kisa = Math.min(uzun, lolMenzili());
		float alt = entityData.get(SERIT_ALT), ust = entityData.get(SERIT_UST);
		if (alt == 0 && ust == 0) return uzun;
		double a = entityData.get(SERIT_ACI);
		double v = -Math.sin(a) * yonX + Math.cos(a) * yonZ; // bu doğrultuda 1 blok gidince normal üstünde ilerleme
		double seritte = v > 1.0E-6 ? ust / v : v < -1.0E-6 ? alt / v : Double.MAX_VALUE;
		return Math.max(kisa, Math.min(uzun, seritte));
	}

	/** Hedef menzil şeklinin içinde mi (merkezden hedefin kenarına yatay mesafe; duvara bakmadan)? */
	public boolean sekilIcinde(double x, double z, double kenar) {
		double dx = x - getX(), dz = z - getZ(), d = Math.sqrt(dx * dx + dz * dz);
		if (d < 1.0E-6) return true;
		return d - kenar <= menzilSiniri(dx / d, dz / d);
	}

	/** Merkezden hedefin kenarına yatay mesafe. */
	private double mesafe(LivingEntity e) {
		double dx = e.getX() - getX(), dz = e.getZ() - getZ();
		return Math.max(0, Math.sqrt(dx * dx + dz * dz) - e.getBbWidth() / 2);
	}

	/** Kule bu hedefe vurabilir mi: menzil şeklinin içinde, aynı katta ve arada duvar yok (istemci çemberin rengi için de). */
	public boolean menzilde(LivingEntity e) {
		return sekilIcinde(e.getX(), e.getZ(), e.getBbWidth() / 2) && Math.abs(e.getY() - getY()) < 10 && duvarYok(e);
	}

	/**
	 * Harita uyarlaması (kullanıcı, 14 Kasım 2026: "iç kuleler ormanın içinde gezerken vurabiliyor"): LoL'de kule duvar
	 * ardına da vurur, ama bu haritada kuleler koridorun kenarında ve menzilleri koridoru kaplasın diye büyütüldü; çember
	 * koridor duvarının ötesindeki ormana taşıyor. Kule ile hedef arasında duvar varsa vurmaz (Sis.gorusHatti gibi ışın).
	 * Duvar: üst üste en az 2 katı blok (koridordaki tek basamak, levha, kulenin kendi taşları ve hedefin dibi sayılmaz).
	 * Işın kule tabanından 2 blok yukarıdan hedefin ayak+1 ve gövde hizasına (zeminin 1-2 blok üstü bandı); biri açıksa vurur.
	 */
	public boolean duvarYok(LivingEntity e) {
		return duvarYok(level(), getX(), getY(), getZ(), tur().genislik / 2 + 1, e);
	}

	/** {@link #duvarYok(LivingEntity)}'un hesabı (testler kulesiz ölçüm için de kullanır). @param ic yok sayılan yarıçap */
	public static boolean duvarYok(Level level, double x, double y, double z, double ic, LivingEntity e) {
		Vec3 goz = new Vec3(x, y + 2.0, z);
		for (double h : new double[] {1.0, Math.max(1.0, e.getBbHeight() * 0.8)}) {
			if (!duvarVar(level, goz, e.position().add(0, h, 0), ic, e.blockPosition())) return true;
		}
		return false;
	}

	/** Gözden hedefe çizgide duvar var mı? */
	public static boolean duvarVar(Level level, Vec3 goz, Vec3 hedef, double ic, net.minecraft.core.BlockPos hedefBlok) {
		Boolean sonuc = net.minecraft.world.level.BlockGetter.traverseBlocks(goz, hedef, level, (lv, pos) -> {
			double dx = pos.getX() + 0.5 - goz.x, dz = pos.getZ() + 0.5 - goz.z;
			if (dx * dx + dz * dz < ic * ic) return null;
			if (pos.getX() == hedefBlok.getX() && pos.getZ() == hedefBlok.getZ()) return null;
			// Bant zeminin 1-2 blok üstünde: buradaki katı blok altı ya da üstü de doluysa en az 2 blokluk duvardır
			return kati(lv, pos) && (kati(lv, pos.above()) || kati(lv, pos.below())) ? Boolean.TRUE : null;
		}, lv -> Boolean.FALSE);
		return sonuc;
	}

	private static boolean kati(net.minecraft.world.level.BlockGetter lv, net.minecraft.core.BlockPos pos) {
		var st = lv.getBlockState(pos);
		return !st.isAir() && !st.getCollisionShape(lv, pos).isEmpty();
	}

	private boolean dusman(LivingEntity e) {
		if (e == null || !e.isAlive() || e.isSpectator() || e.getTeam() == null || takim().equals(e.getTeam().getName())) return false;
		if (e instanceof ServerPlayer p) return Mac.katilimciMi(p) && !Mac.oluMu(p) && !p.isCreative();
		return e instanceof Minyon || e instanceof com.kuzencraft.sampiyonlar.champion.YerlesikBirim; // taret / bitki minyondan sonra
	}

	/** Seçim önceliği (küçük = önce). */
	private static int oncelik(LivingEntity e) {
		if (e instanceof Minyon m) {
			return switch (m.tur()) {
				case KUSATMA, SUPER -> 1;
				case YAKIN -> 2;
				case BUYUCU -> 3;
			};
		}
		if (e instanceof com.kuzencraft.sampiyonlar.champion.YerlesikBirim) return 4; // taret / bitki: minyonlardan sonra, şampiyondan önce
		return 5;
	}

	// --- Devre dışı (Fırtına Getiren gibi yetenekler; ortak giriş champion/KuleKapatma) ----------------------------

	/** Devre dışılığın bittiği dünya tick'i. */
	private long devreDisiBitis;

	/** Kule {@code tick} süre ateş etmez ve hedef tutmaz (uçan atışları yine varır). Süreler üst üste binmez, uzun olan kalır. */
	public void devreDisiBirak(int tick) {
		devreDisiBitis = Math.max(devreDisiBitis, level().getGameTime() + tick);
		hedef = null;
		hedefUyarisi();
	}

	public boolean devreDisiMi() {
		return kulelerKapali || level().getGameTime() < devreDisiBitis;
	}

	/** Kalan devre dışı süresi (tick; 0 = çalışıyor). */
	public int devreDisiKalan() {
		return (int) Math.max(0, devreDisiBitis - level().getGameTime());
	}

	/** Yapilar her tick çağırır (yapay zekâsı kapalı yaratık). */
	void kuleTick(ServerLevel level, int oyunTick) {
		ucanlariIlerlet(level);
		kristalTick(level, oyunTick);
		if (devreDisiMi()) {
			if (hedef != null) {
				hedef = null;
				hedefUyarisi();
			}
			return;
		}
		if (!siperBitisleri.isEmpty() && siperBitisleri.removeIf(b -> oyunTick >= b)) entityData.set(SIPER, (byte) siperBitisleri.size());
		if (oyunTick - sonSampiyonVurusu > LolVeri.yapilar().get("isinmaSifirlama").getAsDouble() * 20) isinmaYuku = 0;
		if (oyunTick % 4 == 0 || hedef != null && !(dusman(hedef) && menzilde(hedef))) hedefSec(level, oyunTick);
		if (hedef != null && oyunTick >= sonrakiAtis) at(level, oyunTick);
		hedefUyarisi();
	}

	/** Uyarı gönderilen (kilitlenilen) şampiyon; testler için toplam kilitlenme uyarısı sayısı. */
	private ServerPlayer uyarilan;
	public static int uyariSayisi;
	/** Antrenman aracı: true iken bütün kuleler devre dışı kalır (hedef tutmaz, ateş etmez). */
	public static boolean kulelerKapali;

	/**
	 * Hedef uyarısı (LoL): kule bir şampiyona kilitlendiği an yalnız o oyuncuya uyarı gider (ses + ekran kenarı + kırmızı
	 * çizgi istemcide); kilit sürdükçe tekrar çalmaz, hedef değişince/bırakınca "bıraktı" gider. Savaş sisi: başka
	 * oyunculara gitmez.
	 */
	private void hedefUyarisi() {
		ServerPlayer yeni = isAlive() && hedef instanceof ServerPlayer p && p.isAlive() ? p : null;
		if (yeni == uyarilan) return;
		if (uyarilan != null && !uyarilan.isRemoved()) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(uyarilan,
					new com.kuzencraft.sampiyonlar.network.KuleUyariPayload(getId(), false));
		}
		uyarilan = yeni;
		if (yeni != null) {
			uyariSayisi++;
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(yeni,
					new com.kuzencraft.sampiyonlar.network.KuleUyariPayload(getId(), true));
		}
	}

	@Override
	public void die(net.minecraft.world.damagesource.DamageSource kaynak) {
		hedef = null;
		hedefUyarisi();
		super.die(kaynak);
	}

	private void hedefSec(ServerLevel level, int simdi) {
		if (hedef != null && !(dusman(hedef) && menzilde(hedef))) hedef = null;
		double r = menzil() + 2;
		double yardim = LolVeri.blok(LolVeri.yapilar().get("yardimMenzili").getAsDouble());
		List<LivingEntity> adaylar = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 6, r), e -> dusman(e) && menzilde(e));
		// Yardım çağrısı: dost şampiyona vuran düşman şampiyon her şeyden önce gelir
		for (LivingEntity e : adaylar) {
			if (!(e instanceof ServerPlayer)) continue;
			LivingEntity kurban = Minyonlar.sonKurban(e, simdi);
			if (kurban instanceof ServerPlayer k && k.isAlive() && k.getTeam() != null && takim().equals(k.getTeam().getName())
					&& k.distanceTo(this) <= yardim) {
				if (hedef != e) sonrakiAtis = Math.max(sonrakiAtis, simdi + 4);
				hedef = e;
				return;
			}
		}
		if (hedef != null) return;
		LivingEntity enIyi = null;
		for (LivingEntity e : adaylar) {
			if (enIyi == null || oncelik(e) < oncelik(enIyi) || oncelik(e) == oncelik(enIyi) && mesafe(e) < mesafe(enIyi)) enIyi = e;
		}
		hedef = enIyi;
	}

	private void at(ServerLevel level, int simdi) {
		sonrakiAtis = simdi + Math.max(1, (int) Math.round(20 / LolVeri.yapilar().get("saldiriHizi").getAsDouble()));
		Minyonlar.saldiriKaydi(this, hedef);
		Vec3 cikis = position().add(0, getBbHeight() + 0.5, 0);
		Vec3 hedefNokta = hedef.position().add(0, hedef.getBbHeight() / 2, 0);
		double blokTick = LolVeri.blok(LolVeri.yapilar().get("mermiHizi").getAsDouble()) / 20;
		int sure = Math.max(1, (int) Math.ceil(cikis.distanceTo(hedefNokta) / blokTick));
		ucanlar.add(new Ucan(hedef, sure, sure, cikis));
		Sis.yapidan(() -> level.playSound(null, getX(), getY() + getBbHeight(), getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.0F, 0.6F));
	}

	private void ucanlariIlerlet(ServerLevel level) {
		if (ucanlar.isEmpty()) return;
		List<Ucan> kalan = new ArrayList<>();
		for (Ucan u : ucanlar) {
			Vec3 hedefNokta = u.hedef().position().add(0, u.hedef().getBbHeight() / 2, 0);
			if (u.kalan() <= 1) {
				// LoL: kule yıkıldıysa havadaki mermi hasar vermez
				if (isAlive() && u.hedef().isAlive()) vur(level, u.hedef());
				level.sendParticles(ParticleTypes.EXPLOSION, hedefNokta.x, hedefNokta.y, hedefNokta.z, 1, 0, 0, 0, 0);
				continue;
			}
			double t = 1 - (u.kalan() - 1) / (double) u.toplam();
			Vec3 p = u.cikis().lerp(hedefNokta, t);
			com.kuzencraft.sampiyonlar.champion.Takimlar.tozGoreli(level, takim(), 0x7FC0FF, 0xFF8A6A, 3.0F, p.x, p.y, p.z, 3, 0.08, 0.08, 0.08);
			level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
			kalan.add(new Ucan(u.hedef(), u.kalan() - 1, u.toplam(), u.cikis()));
		}
		ucanlar.clear();
		ucanlar.addAll(kalan);
	}

	/** Bu kulenin bu hedefe şu an vuracağı hasar (zırhtan önce; minyona gerçek hasar). */
	public double hasar(LivingEntity e, double sn) {
		JsonObject y = LolVeri.yapilar();
		if (e instanceof Minyon m) {
			double oran = m.tur() == Minyon.Tur.KUSATMA ? veri().get("kusatmaHasari").getAsDouble()
					: y.getAsJsonObject("minyonaHasar").get(m.tur().id).getAsDouble();
			return m.getMaxHealth() * oran;
		}
		if (e instanceof com.kuzencraft.sampiyonlar.champion.YerlesikBirim) return sg(sn); // ısınmasız
		double isinma = Math.min(y.get("isinmaEnFazla").getAsDouble(), isinmaYuku * y.get("isinma").getAsDouble());
		return sg(sn) * (1 + isinma);
	}

	private void vur(ServerLevel level, LivingEntity e) {
		int simdi = Mac.oyunSuresi();
		double miktar = hasar(e, simdi / 20.0);
		if (e instanceof Minyon) {
			Hasar.birimden(this, e, miktar, true);
		} else if (e instanceof com.kuzencraft.sampiyonlar.champion.YerlesikBirim) {
			Hasar.birimden(this, e, miktar, false); // ısınma yükü şampiyon vuruşunda artar
		} else {
			Hasar.birimden(this, e, miktar, false);
			isinmaYuku++;
			sonSampiyonVurusu = simdi;
		}
		level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.4F, 1.6F);
	}

	static { MacDurumu.kanca("Kule.uyariSayisi", () -> uyariSayisi = 0); MacDurumu.kanca("Kule.kulelerKapali", () -> kulelerKapali = false); MacDurumu.kaydet("Kule.antrenman", MacDurumu.DUNYA, null, b -> kulelerKapali = false, b -> kulelerKapali = false); } // sıfırlama defteri
}
