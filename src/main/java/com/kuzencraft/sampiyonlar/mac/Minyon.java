package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.LolBirimi;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Koridor minyonu (LoL). Kendi koridorunun yol noktalarını izler, menzildeki düşmana LoL öncelik sırasıyla saldırır:
 * <ol>
 *   <li>dost şampiyona saldıran düşman şampiyon (yardım çağrısı),</li>
 *   <li>dost şampiyona saldıran düşman minyon,</li>
 *   <li>dost minyona saldıran düşman minyon,</li>
 *   <li>(dost minyona saldıran düşman kule — kuleler gelince),</li>
 *   <li>en yakın düşman minyon,</li>
 *   <li>en yakın düşman şampiyon.</li>
 * </ol>
 * Bir hedef seçtikten sonra ancak daha öncelikli biri çıkarsa değiştirir. Yollar bitince rakip nexusa saldırır.
 * LoL ölçeğinde can/zırh taşır ({@link LolBirimi}); değerler {@code lol_degerleri.json → minyonlar}.
 */
public class Minyon extends PathfinderMob implements LolBirimi {
	public enum Tur {
		YAKIN("yakin"), BUYUCU("buyucu"), KUSATMA("kusatma"), SUPER("super");

		public final String id;

		Tur(String id) {
			this.id = id;
		}
	}

	private static final EntityDataAccessor<Byte> TUR = SynchedEntityData.defineId(Minyon.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> TAKIM = SynchedEntityData.defineId(Minyon.class, EntityDataSerializers.BYTE);

	/** LoL'deki minyon öncelik kademeleri (küçük = önemli). */
	static final int SAMPIYONA_SALDIRAN_SAMPIYON = 1, SAMPIYONA_SALDIRAN_MINYON = 2, MINYONA_SALDIRAN_MINYON = 3,
			MINYONA_SALDIRAN_KULE = 4, EN_YAKIN_MINYON = 5, EN_YAKIN_SAMPIYON = 6, YAPI = 7, YOK = 99;

	// --- sunucu tarafı ---
	private List<Vec3> yol = List.of();
	private int yolIndeks;
	/** Tasmadan kurtulup koridora dönüyor mu? */
	private boolean donuyor;
	private int yukseltme;
	/** LoL minyon seviyesi: doğduğu andaki takımının ortalama şampiyon seviyesi (aşağı yuvarlanır); TP telafisinde kullanılır. */
	private int seviye = 1;
	private double sg, zirh, buyuDirenci, menzilBlok, minyonaEk, yapiyaCarpan, kuleyeCarpan, mermiHizi;
	private int saldiriAraligi;
	/** Orta koridor kuşatma minyonunun kuleye vururkenki bonus saldırı hızı (json kusatma.ortaKuleSaldiriHizi; diğerlerinde 0). */
	private double kuleSaldiriHizi;
	/** Süper minyon: can yenilenmesi (5 sn'de, LoL birimi) ve güç alanı (yakındaki dost minyonlara zırh/direnç). */
	private double canYenilenmesi;
	/** Bir süper minyonun güç alanında olduğu son oyun tick'i (level.getGameTime) ve verdiği zırh/direnç. */
	private long gucAlaniBitis = -1;
	private double gucAlaniZirh, gucAlaniDirenc;
	private int sonrakiSaldiri;
	private LivingEntity hedef;
	private int hedefOncelik = YOK;
	private int yolTazele;
	/**
	 * Son {@code moveTo}'nun yol kuramadığı hedef (varlık ya da koridor noktası; yol yok ya da zaten yolun sonunda): navigasyon
	 * "bitti" görünür; aynı hedefe her tick değil {@link #YOL_YOK_BEKLE} tick'te bir yeniden yol aranır (her tick yol aramak
	 * minyon başına en pahalı işti; PerformansTest). Hedef değişince hemen aranır.
	 */
	private Object kurulamayan;
	/**
	 * json'dan bir kez okunan menziller (blok; ilk kullanımda): her minyon her tick tasmayı, her hedef bakışında edinme ve
	 * yardım menzilini json'dan okuyordu (Ar-Ge 8 P3). {@code tasmaBlok < 0} = henüz okunmadı.
	 */
	private double tasmaBlok = -1, edinmeBlok, yardimBlok;
	static final int YOL_YOK_BEKLE = 5;
	private final List<UcanSaldiri> ucanlar = new ArrayList<>();

	private record UcanSaldiri(LivingEntity hedef, double hasar, int kalan, int toplam, Vec3 cikis) {}

	public Minyon(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder ozellikler() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 465)
				.add(Attributes.MOVEMENT_SPEED, 0.14)
				.add(Attributes.FOLLOW_RANGE, 64)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(TUR, (byte) 0);
		b.define(TAKIM, (byte) 0);
	}

	@Override
	protected void registerGoals() {
		// Vanilla hedefleri yok: davranış customServerAiStep'te
	}

	public Tur tur() {
		return Tur.values()[Math.floorMod(entityData.get(TUR), Tur.values().length)];
	}

	/** İstemci için: 0 mavi, 1 kırmızı. */
	public boolean mavi() {
		return entityData.get(TAKIM) == 0;
	}

	public String takim() {
		return mavi() ? Takimlar.MAVI : Takimlar.KIRMIZI;
	}

	public int yukseltme() {
		return yukseltme;
	}

	public int seviye() {
		return seviye;
	}

	public void seviyeAyarla(int seviye) {
		this.seviye = Math.max(1, Math.min(18, seviye));
	}

	/** Doğarken bir kez: tür, takım, koridor yolu (kendi nexusundan rakibe), yükseltme sayısı ve oyun saniyesi. */
	public void kur(Tur tur, String takim, List<Vec3> yol, int yukseltme, double oyunSn) {
		entityData.set(TUR, (byte) tur.ordinal());
		entityData.set(TAKIM, (byte) (Takimlar.MAVI.equals(takim) ? 0 : 1));
		this.yol = yol;
		this.yolIndeks = Math.min(1, yol.size() - 1);
		this.yukseltme = yukseltme;
		JsonObject v = LolVeri.minyonlar(), t = v.getAsJsonObject("turler").getAsJsonObject(tur.id);
		double oran = yukseltmeOrani(yukseltme, v.get("yukseltmeSiniri").getAsInt());
		double can = ara(t, "can", oran);
		sg = ara(t, "sg", oran);
		zirh = ara(t, "zirh", oran);
		buyuDirenci = ara(t, "buyuDirenci", oran);
		menzilBlok = LolVeri.blok(t.get("menzil").getAsDouble() + t.get("yaricap").getAsDouble());
		minyonaEk = t.get("minyonaEk").getAsDouble();
		yapiyaCarpan = t.has("yapiyaHasar") ? t.get("yapiyaHasar").getAsDouble() : v.get("yapiyaHasar").getAsDouble();
		kuleyeCarpan = t.has("kuleyeHasar") ? t.get("kuleyeHasar").getAsDouble() : v.get("kuleyeHasar").getAsDouble();
		mermiHizi = t.get("mermiHizi").getAsDouble();
		saldiriAraligi = Math.max(1, (int) Math.round(20 / t.get("saldiriHizi").getAsDouble()));
		kuleSaldiriHizi = t.has("ortaKuleSaldiriHizi") ? t.get("ortaKuleSaldiriHizi").getAsDouble() : 0;
		canYenilenmesi = t.has("canYenilenmesi") ? ara(t, "canYenilenmesi", oran) : 0;
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(can);
		setHealth((float) can);
		dogusSn = oyunSn;
		hizGuncelle();
		double boy = switch (tur) {
			// LoL'de minyon şampiyonun yarısı kadar; oyuncu boyunda olunca savaşta ortalık karışıyordu
			case YAKIN -> 0.55;
			case BUYUCU -> 0.5;
			case KUSATMA -> 0.7;
			case SUPER -> 0.95;
		};
		getAttribute(Attributes.SCALE).setBaseValue(boy);
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(switch (tur) {
			case YAKIN -> Items.IRON_SWORD;
			case BUYUCU -> Items.BLAZE_ROD;
			case KUSATMA -> Items.CROSSBOW;
			case SUPER -> Items.NETHERITE_AXE;
		}));
		setDropChance(EquipmentSlot.MAINHAND, 0);
	}

	/** 1. yükseltme → 0, sınır → 1 (ilk dalga json'daki en düşük değerle doğar). */
	static double yukseltmeOrani(int yukseltme, int sinir) {
		return Math.max(0, Math.min(1, (yukseltme - 1) / (double) (sinir - 1)));
	}

	/**
	 * Yükseltme formülü (LoL wiki, minyon sayfaları): taban + ilk basamağa kadar ilkArtis/yükseltme, sonra artis/yükseltme
	 * (+ karesel: ilk basamaktan sonra karesel × (x − b − 1)(x − b) / 2, yakın minyon zırhı), en fazla enFazla.
	 */
	public static double formul(JsonObject f, int x) {
		double b = f.has("ilkBasamak") ? f.get("ilkBasamak").getAsDouble() : 0;
		double artis = f.get("artis").getAsDouble();
		double ilk = f.has("ilkArtis") ? f.get("ilkArtis").getAsDouble() : artis;
		double s = Math.max(0, x - b);
		double v = f.get("taban").getAsDouble() + ilk * Math.min(x, b) + artis * s;
		if (f.has("karesel")) v += f.get("karesel").getAsDouble() * Math.max(0, s - 1) * s / 2;
		return Math.min(f.get("enFazla").getAsDouble(), v);
	}

	private double ara(JsonObject t, String ad, double oran) {
		if (t.get(ad).isJsonObject()) return formul(t.getAsJsonObject(ad), Math.max(1, yukseltme));
		var a = t.getAsJsonArray(ad);
		double en = a.get(0).getAsDouble(), ust = a.get(1).getAsDouble();
		return en + (ust - en) * oran;
	}

	public double sg() {
		return sg;
	}

	@Override
	public double zirh() {
		return zirh + (gucAlanindaMi() ? gucAlaniZirh : 0) + com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDovuscu.minyonDirenci(this); // Çıkarma Ekibi
	}

	@Override
	public double buyuDirenci() {
		return buyuDirenci + (gucAlanindaMi() ? gucAlaniDirenc : 0) + com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDovuscu.minyonDirenci(this); // Çıkarma Ekibi
	}

	/** Bir dost süper minyonun güç alanında mı (wiki Super minion: Super Mech Power Field)? */
	public boolean gucAlanindaMi() {
		return gucAlaniBitis >= level().getGameTime();
	}

	/**
	 * Süper minyon saniyede bir: canını yeniler (json super.canYenilenmesi, 5 sn'lik) ve güç alanı menzilindeki dost minyonlara
	 * (süper olmayan) zırh/büyü direnci verir (json super.gucAlani). Alan, son yenilemeden 30 tick sonra söner. (Testler de çağırır.)
	 */
	public void superTick(ServerLevel level) {
		if (canYenilenmesi > 0 && getHealth() < getMaxHealth()) heal((float) (canYenilenmesi / 5));
		JsonObject a = LolVeri.minyonlar().getAsJsonObject("turler").getAsJsonObject(Tur.SUPER.id).getAsJsonObject("gucAlani");
		double r = LolVeri.blok(a.get("menzil").getAsDouble());
		long bitis = level.getGameTime() + 30;
		for (Minyon m : level.getEntitiesOfClass(Minyon.class, getBoundingBox().inflate(r, 4, r),
				m -> m != this && m.isAlive() && m.tur() != Tur.SUPER && m.mavi() == mavi())) {
			if (yatay(position(), m.position()) > r) continue;
			m.gucAlaniBitis = bitis;
			m.gucAlaniZirh = a.get("zirh").getAsDouble();
			m.gucAlaniDirenc = a.get("buyuDirenci").getAsDouble();
		}
	}

	/**
	 * Bu hedefe saldırılar arası tick (Baron Eli'nden önce). Orta koridor kuşatma minyonu kuleye vururken %30 bonus saldırı
	 * hızıyla (wiki Siege minion, V10.23: "Mid lane siege minions gain 30% bonus attack speed while attacking turrets").
	 */
	public int temelAralik(LivingEntity e) {
		if (kuleSaldiriHizi <= 0 || !(e instanceof Kule) || !"orta".equals(koridor)) return saldiriAraligi;
		return Math.max(1, (int) Math.round(saldiriAraligi / (1 + kuleSaldiriHizi)));
	}

	/** Saldırılar arası tick (Baron Eli dahil; botların son vuruş tahmini için). */
	public int saldiriAraligiTick() {
		return BaronEliMinyon.saldiriAraligi(this, saldiriAraligi);
	}

	public LivingEntity hedef() {
		return hedef;
	}

	/** Testler için: yardım çağrısıyla şampiyonu hedef almış gibi yapar. */
	public void yardimCagrisiTesti(LivingEntity e) {
		hedef = e;
		hedefOncelik = SAMPIYONA_SALDIRAN_SAMPIYON;
	}

	public int yolIndeks() {
		return yolIndeks;
	}

	/** Şu an yürüdüğü yol noktası (testler: çarpmadan sonra ileri mi gidiyor). */
	public Vec3 siradakiNokta() {
		return yol.isEmpty() ? position() : yol.get(yolIndeks);
	}

	/** Yolun son noktası (rakip nexus tarafı). */
	public Vec3 yolSonu() {
		return yol.isEmpty() ? position() : yol.getLast();
	}

	/** Yol uzunluğu (nokta sayısı). */
	public int yolUzunlugu() {
		return yol.size();
	}

	/** Hangi koridorda (ust/orta/alt; testler ve ileride kuleler için). */
	public String koridor = "";
	/** Doğduğu oyun saniyesi ve yan koridor başlangıç hız bonusu (LoL birimi; 0 = yok). */
	private double dogusSn, yanHiz;

	/** LoL: üst/alt koridor minyonlarına doğunca verilen ek hız (bkz. {@link Minyonlar#yanKoridorHizi}). */
	void yanHizAyarla(double baslangic) {
		this.yanHiz = baslangic;
		hizGuncelle();
	}

	/** Testler için. */
	public void yanHizTesti(double baslangic) {
		yanHizAyarla(baslangic);
	}

	/** Şu anki LoL hareket hızı: dakikaya göre taban + yan koridor bonusu. */
	public double lolHiz() {
		JsonObject v = LolVeri.minyonlar();
		double sn = dogusSn + tickCount / 20.0;
		double hiz = LolVeri.zamanTablosu(v.getAsJsonArray("hareketHizi"), sn);
		if (yanHiz > 0) {
			JsonObject y = v.getAsJsonObject("yanKoridorHizi");
			double gecen = tickCount / 20.0, sinir = 0;
			int biten = 0;
			var asamalar = y.getAsJsonArray("asamalar");
			for (var a : asamalar) {
				sinir += a.getAsDouble();
				if (gecen >= sinir) biten++;
			}
			if (biten < asamalar.size()) hiz += Math.max(0, yanHiz - biten * y.get("asamaAzalma").getAsDouble());
		}
		return hiz;
	}

	private void menzilleriOku() {
		if (tasmaBlok >= 0) return;
		JsonObject v = LolVeri.minyonlar();
		edinmeBlok = LolVeri.blok(v.get("edinmeMenzili").getAsDouble());
		yardimBlok = LolVeri.blok(v.get("yardimMenzili").getAsDouble());
		tasmaBlok = LolVeri.blok(v.get("tasma").getAsDouble());
	}

	private void hizGuncelle() {
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Minyonlar.hizOzniteligi(lolHiz()));
	}

	// --- Yapay zekâ ---------------------------------------------------------------------------------

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (yol.isEmpty()) return;
		// Hız: dakika basamakları ve yan koridor bonusunun aşamaları (saniyede bir)
		if (tickCount % 20 == 0) hizGuncelle();
		if (tickCount % 20 == 0 && tur() == Tur.SUPER) superTick(level);
		ucanlariIlerlet(level);
		// Tasma: koridordan fazla uzaklaştıysa hedefi bırak ve koridora dön (dönerken yeni hedef almaz)
		double uzak = koridordanUzaklik();
		menzilleriOku();
		double tasma = tasmaBlok;
		if (uzak > tasma) {
			hedef = null;
			hedefOncelik = YOK;
			donuyor = true;
		} else if (donuyor && uzak < tasma / 2) {
			donuyor = false;
		}
		if (donuyor) {
			koridordaYuru(level);
			return;
		}
		// Hedef bakışı 5 tick'te bir; kimliğe göre kaydırılır ki aynı tick doğan dalga hep aynı tick'te aramasın (Ar-Ge 8 P3)
		if ((tickCount + getId()) % 5 == 0 || hedef != null && !gecerli(hedef)) hedefSec(level);
		if (hedef != null) {
			double mesafe = kenarMesafesi(hedef);
			getLookControl().setLookAt(hedef, 30, 30);
			if (mesafe <= menzilBlok()) {
				getNavigation().stop();
				if (tickCount >= sonrakiSaldiri) saldir(level, hedef);
			} else if (yolTazele-- <= 0 || getNavigation().isDone() && kurulamayan != hedef) {
				boolean kuruldu = getNavigation().moveTo(hedef, 1.0);
				kurulamayan = kuruldu ? null : hedef;
				yolTazele = kuruldu ? 10 : YOL_YOK_BEKLE;
			}
			return;
		}
		koridordaYuru(level);
	}

	private void koridordaYuru(ServerLevel level) {
		// İleri itildiysek (hedef kovalarken) sonraki noktalara atla
		while (yolIndeks + 1 < yol.size() && yatay(position(), yol.get(yolIndeks + 1)) < yatay(yol.get(yolIndeks), yol.get(yolIndeks + 1))) {
			yolIndeks++;
		}
		Vec3 n = yol.get(yolIndeks);
		if (yatay(position(), n) < 2.5 && yolIndeks + 1 < yol.size()) {
			yolIndeks++;
			n = yol.get(yolIndeks);
			yolTazele = 0;
		}
		if (yolTazele-- <= 0 || getNavigation().isDone() && kurulamayan != n) {
			double y = Double.isNaN(n.y) ? VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(n.x), (int) Math.floor(n.z)) : n.y;
			boolean kuruldu = getNavigation().moveTo(n.x, y, n.z, 1.0);
			kurulamayan = kuruldu ? null : n;
			yolTazele = kuruldu ? 20 : YOL_YOK_BEKLE;
		}
	}

	/**
	 * Yolu (kendi nexusundan rakibe) değiştir ve şu anki konuma en yakın yol parçasının ilerisindeki noktadan devam et:
	 * koridorun ortasında doğan ya da koridordan uzağa sürülen birim geriye (kendi üssüne) değil ileriye yürür.
	 */
	public void yolaYerles(List<Vec3> yeniYol) {
		if (yeniYol.isEmpty()) return;
		yol = yeniYol;
		int en = 0;
		double enAz = Double.MAX_VALUE;
		for (int i = 0; i + 1 < yol.size(); i++) {
			Vec3 a = yol.get(i), b = yol.get(i + 1);
			double abx = b.x - a.x, abz = b.z - a.z, uz = abx * abx + abz * abz;
			double t = uz < 1.0E-6 ? 0 : Math.max(0, Math.min(1, ((getX() - a.x) * abx + (getZ() - a.z) * abz) / uz));
			double px = a.x + abx * t - getX(), pz = a.z + abz * t - getZ(), d = px * px + pz * pz;
			if (d < enAz) {
				enAz = d;
				en = i;
			}
		}
		yolIndeks = Math.min(en + 1, yol.size() - 1);
		donuyor = false;
		yolTazele = 0;
		getNavigation().stop();
	}

	/** Koridor yolundan (yol noktaları arasındaki doğrulardan) yatay uzaklık. */
	public double koridordanUzaklik() {
		double en = Double.MAX_VALUE;
		for (int i = 0; i + 1 < yol.size(); i++) {
			Vec3 a = yol.get(i), b = yol.get(i + 1);
			double abx = b.x - a.x, abz = b.z - a.z;
			double uz = abx * abx + abz * abz;
			double t = uz < 1.0E-6 ? 0 : Math.max(0, Math.min(1, ((getX() - a.x) * abx + (getZ() - a.z) * abz) / uz));
			double px = a.x + abx * t - getX(), pz = a.z + abz * t - getZ();
			en = Math.min(en, Math.sqrt(px * px + pz * pz));
		}
		return yol.size() == 1 ? yatay(position(), yol.getFirst()) : en;
	}

	public boolean donuyor() {
		return donuyor;
	}

	private static double yatay(Vec3 a, Vec3 b) {
		double dx = a.x - b.x, dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** İki gövdenin kenarları arası yatay mesafe (LoL menzili kenardan kenara ölçülür; kendi yarıçapımız menzile eklendi). */
	private double kenarMesafesi(LivingEntity e) {
		return Math.max(0, yatay(position(), e.position()) - e.getBbWidth() / 2);
	}

	private boolean dusman(LivingEntity e) {
		if (e == this || !e.isAlive() || e.isSpectator() || e.getTeam() == null) return false;
		if (takim().equals(e.getTeam().getName())) return false;
		// LoL: minyon göremediği birimi hedef alamaz. Çalıdaki ya da sisteki rakip (takımın görüşüne göre, Sis) hedef olmaz;
		// çalıdan saldırınca kısa süre açığa çıkar (Sis.saldirdi). Kullanıcı (16 Kasım 2026): üst koridorda çalıya giren mavi
		// oyuncuyu kırmızı minyonlar hâlâ kovalıyordu — burada sis hiç sorulmuyordu.
		if (Sis.gizliMi(takim(), e)) return false;
		if (e instanceof ServerPlayer p) return sampiyonaSaldirir() && Mac.katilimciMi(p) && !Mac.oluMu(p) && !p.isCreative();
		if (e instanceof com.kuzencraft.sampiyonlar.champion.Yapi y) return (e instanceof Nexus || e instanceof VadiYapisi) && !y.korunuyor();
		if (sadeceYapi()) return false;
		return e instanceof Minyon || e instanceof com.kuzencraft.sampiyonlar.champion.YerlesikBirim; // taret / bitki minyon gibi
	}

	private boolean gecerli(LivingEntity e) {
		if (!dusman(e) || e.level() != level()) return false;
		// Şampiyon edinme menzilinden (500) kaçarsa bırakılır (LoL: minyon hedefini birkaç saniyede bir yeniden değerlendirir;
		// eskiden yalnızca 1000'in dışına çıkınca bırakıyordu, minyon da peşinden koştuğu için kovalama hiç bitmiyordu)
		menzilleriOku();
		if (e instanceof ServerPlayer) return kenarMesafesi(e) <= Math.max(edinmeBlok, menzilBlok()) + 1;
		return yatay(position(), e.position()) <= yardimBlok + 2;
	}

	private void hedefSec(ServerLevel level) {
		menzilleriOku();
		double yardim = yardimBlok;
		int simdi = Mac.oyunSuresi();
		// Mevcut hedefin önceliği her bakışta yeniden hesaplanır: yardım çağrısı (dost şampiyona vuran şampiyon) bitince
		// o şampiyon "en yakın şampiyon"a düşer ve minyon dövüştüğü minyonlara geri döner (LoL). Eskiden öncelik hedef
		// alındığı andaki gibi kalıyordu; bir kez rakip şampiyona vuran oyuncu minyonlardan hiç kurtulamıyordu.
		if (hedef != null) {
			int o = gecerli(hedef) ? oncelik(hedef, simdi, yardim) : YOK;
			if (o == YOK) {
				hedef = null;
				hedefOncelik = YOK;
			} else {
				hedefOncelik = o;
			}
		}
		LivingEntity enIyi = null;
		int enIyiOncelik = YOK;
		double enIyiMesafe = Double.MAX_VALUE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(yardim, 4, yardim), this::dusman)) {
			int o = oncelik(e, simdi, yardim);
			double m = kenarMesafesi(e);
			if (o < enIyiOncelik || o == enIyiOncelik && o != YOK && m < enIyiMesafe) {
				enIyi = e;
				enIyiOncelik = o;
				enIyiMesafe = m;
			}
		}
		if (enIyi == null) return;
		// LoL: hedef ancak daha öncelikli biri çıkınca değişir
		if (hedef == null || enIyiOncelik < hedefOncelik) {
			hedef = enIyi;
			hedefOncelik = enIyiOncelik;
			yolTazele = 0;
		}
	}

	/** {@code e}'nin şu anki LoL öncelik kademesi (hedef olamazsa {@link #YOK}). */
	private int oncelik(LivingEntity e, int simdi, double yardim) {
		menzilleriOku();
		double edinme = edinmeBlok;
		double m = kenarMesafesi(e);
		boolean edinilir = m <= Math.max(edinme, menzilBlok());
		LivingEntity kurban = Minyonlar.sonKurban(e, simdi);
		boolean kurbanDost = kurban != null && kurban.isAlive() && kurban.getTeam() != null
				&& takim().equals(kurban.getTeam().getName()) && yatay(position(), kurban.position()) <= yardim;
		if (e instanceof ServerPlayer) {
			if (kurbanDost && kurban instanceof ServerPlayer && m <= yardim) return SAMPIYONA_SALDIRAN_SAMPIYON;
			return edinilir ? EN_YAKIN_SAMPIYON : YOK;
		}
		if (e instanceof Minyon || e instanceof com.kuzencraft.sampiyonlar.champion.YerlesikBirim) {
			if (!edinilir) return YOK;
			if (kurbanDost && kurban instanceof ServerPlayer) return SAMPIYONA_SALDIRAN_MINYON;
			if (kurbanDost && kurban instanceof Minyon) return MINYONA_SALDIRAN_MINYON;
			return EN_YAKIN_MINYON;
		}
		if (e instanceof Kule && kurbanDost && kurban instanceof Minyon && edinilir) return MINYONA_SALDIRAN_KULE;
		if ((e instanceof Nexus || e instanceof VadiYapisi) && (edinilir || yolIndeks >= yol.size() - 1)) return YAPI;
		return YOK;
	}

	/** Bu saldırıda hedefe gidecek ham fiziksel hasar (LoL çarpanları uygulanmış, zırhtan önce). */
	public double saldiriHasari(LivingEntity e) {
		JsonObject v = LolVeri.minyonlar();
		double sg = this.sg + BaronEliMinyon.ekSg(this); // Baron Eli: büyücü +20, kuşatma +50
		double baron = BaronEliMinyon.kusatmaHasari(this, e, this.sg); // Baron Eli kuşatma: yapıya taban×2 + bonus×3...
		if (baron >= 0) return baron;
		if (e instanceof ServerPlayer) return sg * v.get("sampiyonaHasar").getAsDouble();
		if (e instanceof Kule) return sg * kuleyeCarpan;
		if (e instanceof Nexus || e instanceof VadiYapisi) return sg * yapiyaCarpan;
		if (e instanceof Minyon km) return Minyonlar.itmeHasari(this, km, sg + minyonaEk * e.getHealth()); // itme güçlendirmesi
		return sg;
	}

	/** Acı ve ölüm sesleri (vanilla makeSound): kısık, oyuncu başına sınırlı ({@link Sesler#minyon}). */
	@Override
	public void makeSound(net.minecraft.sounds.SoundEvent ses) {
		if (ses == null || isSilent() || !(level() instanceof ServerLevel l)) return;
		Sesler.minyon(l, this, ses, ses == getDeathSound() ? "olum" : "aci", getVoicePitch());
	}

	/** Yürüme sesi (json "minyon.adim"; LoL'de minyon adımı duyulmaz). */
	@Override
	protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState durum) {
		if (Sesler.minyonAdimi()) super.playStepSound(pos, durum);
	}

	private void saldir(ServerLevel level, LivingEntity e) {
		// ±1 tick oynama (ortalama aynı): oyuncusuz maç hep aynı bitmesin (B8)
		sonrakiSaldiri = tickCount + Math.max(1, BaronEliMinyon.saldiriAraligi(this, temelAralik(e)) + getRandom().nextInt(3) - 1);
		swingForAttack(InteractionHand.MAIN_HAND);
		double hasar = saldiriHasari(e);
		Minyonlar.saldiriKaydi(this, e);
		Sis.saldirdi(this);
		if (mermiHizi <= 0) {
			vur(e, hasar);
			Sesler.minyon(level, this, SoundEvents.PLAYER_ATTACK_WEAK, "vurus", 1F);
			return;
		}
		Vec3 cikis = position().add(0, getBbHeight() * 0.7, 0);
		double blokTick = LolVeri.blok(BaronEliMinyon.mermiHizi(this, mermiHizi)) / 20;
		int sure = Math.max(1, (int) Math.ceil(cikis.distanceTo(e.position().add(0, e.getBbHeight() / 2, 0)) / blokTick));
		ucanlar.add(new UcanSaldiri(e, hasar, sure, sure, cikis));
		Sesler.minyon(level, this, tur() == Tur.KUSATMA ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.BLAZE_SHOOT, "atis", 1F);
	}

	private void vur(LivingEntity e, double hasar) {
		if (com.kuzencraft.sampiyonlar.champion.Korluk.korMu(this)) return; // kör minyonun vuruşu ıskalar (Kör Eden Dart)
		BaronEliMinyon.sicrama(this, e); // Baron Eli kuşatma: 200 birim sıçrama
		if (e instanceof Nexus x) {
			x.minyonVurdu(this, hasar);
			return;
		}
		if (e instanceof VadiYapisi y) {
			y.minyonVurdu(this, hasar);
			return;
		}
		Hasar.birimden(this, e, hasar, false);
	}

	private void ucanlariIlerlet(ServerLevel level) {
		if (ucanlar.isEmpty()) return;
		List<UcanSaldiri> yeni = new ArrayList<>();
		for (Iterator<UcanSaldiri> it = ucanlar.iterator(); it.hasNext();) {
			UcanSaldiri u = it.next();
			it.remove();
			Vec3 hedefNokta = u.hedef().position().add(0, u.hedef().getBbHeight() / 2, 0);
			// Rüzgar duvarı gibi engeller menzilli minyon atışını yok eder
			Vec3 onceki = u.cikis().lerp(hedefNokta, Math.max(0, 1 - u.kalan() / (double) u.toplam()));
			Vec3 simdi = u.kalan() <= 1 ? hedefNokta : u.cikis().lerp(hedefNokta, 1 - (u.kalan() - 1) / (double) u.toplam());
			if (Mermi.engellendi(level, onceki, simdi, this)) continue;
			if (u.kalan() <= 1) {
				if (u.hedef().isAlive()) vur(u.hedef(), u.hasar());
				level.sendParticles(tur() == Tur.KUSATMA ? ParticleTypes.EXPLOSION : ParticleTypes.CRIT,
						hedefNokta.x, hedefNokta.y, hedefNokta.z, tur() == Tur.KUSATMA ? 1 : 4, 0.1, 0.1, 0.1, 0.05);
				continue;
			}
			double t = 1 - (u.kalan() - 1) / (double) u.toplam();
			Vec3 p = u.cikis().lerp(hedefNokta, t);
			Takimlar.tozGoreli(level, takim(), 0x5AA0FF, 0xFF5A5A, tur() == Tur.KUSATMA ? 2.2F : 1.2F, p.x, p.y, p.z, 2, 0.03, 0.03, 0.03);
			yeni.add(new UcanSaldiri(u.hedef(), u.hasar(), u.kalan() - 1, u.toplam(), u.cikis()));
		}
		ucanlar.addAll(yeni);
	}

	// --- Ölüm, kayıt, itme -----------------------------------------------------------------------------

	/** LoL'de minyonlar çevreden hasar almaz (haritada duvara sıkışma, düşme); sadece saldırılar ve /kill. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		if (kaynak.getEntity() == null && !kaynak.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		return super.hurtServer(level, kaynak, hasar);
	}

	@Override
	public void die(DamageSource kaynak) {
		boolean ilk = !isRemoved() && !dead;
		super.die(kaynak);
		if (ilk && level() instanceof ServerLevel) olunce(kaynak);
	}

	/** Ölüm ödülü (alt sınıflar: Larva Açlığı kıymığı, paralı Gözcü kendi ödülünü verir). */
	protected void olunce(DamageSource kaynak) {
		Minyonlar.oldu(this, kaynak);
	}

	/** Şampiyonlara saldırır mı? (paralı Gözcü saldırmaz) */
	protected boolean sampiyonaSaldirir() {
		return !sadeceYapi();
	}

	/** Yalnız yapılara mı saldırır? (Larva Açlığı kıymığı) */
	protected boolean sadeceYapi() {
		return false;
	}

	/** Saldırı menzili (blok; Baron Eli ekiyle). */
	public double menzilBlok() {
		return menzilBlok + BaronEliMinyon.menzilEk(this);
	}

	/** Alt sınıflar: json minyon türü yerine kendi istatistikleri (LoL birimi; menzil kendi yarıçapı dahil). */
	protected void ozelKur(double can, double sg, double zirh, double buyuDirenci, double menzilBirim, double saldiriHizi) {
		this.sg = sg;
		this.zirh = zirh;
		this.buyuDirenci = buyuDirenci;
		this.menzilBlok = LolVeri.blok(menzilBirim);
		this.minyonaEk = 0;
		this.mermiHizi = 0;
		this.saldiriAraligi = Math.max(1, (int) Math.round(20 / saldiriHizi));
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(can);
		setHealth((float) can);
		hizGuncelle();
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

	@Override
	public boolean isPushable() {
		return true;
	}

	/** LoL'de minyonlar şampiyonu itmez: oyuncuyla çarpışınca sadece minyon kenara kayar. */
	@Override
	public void push(net.minecraft.world.entity.Entity e) {
		if (!(e instanceof net.minecraft.world.entity.player.Player)) {
			super.push(e);
			return;
		}
		double xa = e.getX() - getX(), za = e.getZ() - getZ();
		double dd = net.minecraft.util.Mth.absMax(xa, za);
		if (dd < 0.01) return;
		dd = Math.sqrt(dd);
		double guc = Math.min(1, 1 / dd) * 0.05 / dd;
		push(-xa * guc, 0, -za * guc);
	}

	@Override
	protected void doPush(net.minecraft.world.entity.Entity e) {
		if (e instanceof net.minecraft.world.entity.player.Player) push(e);
		else super.doPush(e);
	}
}
