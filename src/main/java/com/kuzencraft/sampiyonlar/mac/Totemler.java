package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Mac.Istatistik;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Totemler (LoL ward'ları; değerler {@code lol_degerleri.json → gorus}).
 * <ul>
 *   <li><b>Totem yuvası</b> (7. yuva, " tuşu: 1'in solu): Gizli Totem. 2 şarj; şarj ortalama şampiyon seviyesine göre 210 → 90 sn'de
 *       dolar. Totem 90 → 120 sn yaşar, 900 birim görüş verir. Oyuncu başı 3 totem (fazlası en eskisini kırar).</li>
 *   <li><b>Kontrol Totemi</b> (dükkânda 75 altın, eşya yuvasının tuşuyla dikilir): kalıcı, 4 can, oyuncu başı 1.
 *       900 birimdeki rakip gizli totemleri açığa çıkarır ve görüşlerini keser. 6 sn hasar almazsa 3 sn'de 1 can yeniler.</li>
 *   <li>Rakip totemi kıran şampiyon altın alır (gizli 10, kontrol 30).</li>
 *   <li><b>Tuş eşyası</b> değiştirilebilir ({@link #degistir}, dükkânda bedava): Gizli Totem ya da Kâhin Merceği
 *       ({@link KahinMercegi}); şarj ve dolum sayacı korunur. Gözcü Gözü yuvayı geçici olarak alır ({@link Gozcu}).</li>
 * </ul>
 */
public final class Totemler {
	private Totemler() {}

	/** Totem yuvasının indisi (Tab tablosundaki 7. yuva). */
	public static final int YUVA = TabloPayload.ESYA_YUVASI - 1;
	public static final String GIZLI = "gizli_totem";
	public static final String KONTROL = "kontrol_totemi";
	public static final String UZAK = "uzak_gorus";

	private static final List<Totem> CANLI = new ArrayList<>();
	/** Oyuncu → bir sonraki şarja kalan tick (0 = şarj dolu). */
	private static final Map<UUID, Integer> DOLUM = new HashMap<>();
	/** Oyuncu → iki dikiş arası bekleme. */
	private static final Map<UUID, Integer> BEKLEME = new HashMap<>();

	private static double v(String k) {
		return LolVeri.gorus(k);
	}

	private static double uzak(String k) {
		return LolVeri.gorus().getAsJsonObject("uzakGorus").get(k).getAsDouble();
	}

	static int gizliGorunurTick() {
		return (int) Math.round(v("gizliGorunurSure") * 20);
	}

	public static List<Totem> canli() {
		CANLI.removeIf(t -> !t.isAlive());
		return CANLI;
	}

	// --- Maç başı / sonu ------------------------------------------------------------------------------

	static void macBasi(Istatistik s) {
		String bas = baslangicTusEsyasi();
		s.esyalar.set(YUVA, bas);
		s.adetler[YUVA] = bas.isEmpty() ? 0 : (int) v("totemBaslangicSarj");
	}

	/** Maç başı tuş eşyası: {@code ekonomi.baslangicTusEsyasi} (ARAM katmanı "": tuş yuvası boş; LoL ARAM'da totem yok), yoksa Gizli Totem. */
	public static String baslangicTusEsyasi() {
		var e = LolVeri.ekonomi();
		return e.has("baslangicTusEsyasi") ? e.get("baslangicTusEsyasi").getAsString() : GIZLI;
	}

	static void sifirla() {
		for (Totem t : new ArrayList<>(CANLI)) {
			if (t.getTeam() != null) t.level().getServer().getScoreboard().removePlayerFromTeam(t.getScoreboardName());
			t.discard();
		}
		CANLI.clear();
		DOLUM.clear();
		BEKLEME.clear();
		KahinMercegi.sifirla();
	}

	/** Maçtaki şampiyonların ortalama seviyesi (totem süresi ve şarj dolumu buna göre). */
	public static double ortalamaSeviye(MinecraftServer server) {
		double t = 0;
		int n = 0;
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			PlayerState s = AbilityManager.durum(p);
			if (s == null || s.statlar == null) continue;
			t += s.statlar.seviye;
			n++;
		}
		return n == 0 ? 1 : t / n;
	}

	/** Seviye 1 → 18 arasında doğrusal değer. */
	static double seviyeyle(MinecraftServer server, double sv1, double sv18) {
		double k = Math.max(0, Math.min(1, (ortalamaSeviye(server) - 1) / 17.0));
		return sv1 + (sv18 - sv1) * k;
	}

	public static int gizliSureTick(MinecraftServer server) {
		return (int) Math.round(seviyeyle(server, v("gizliSureMin"), v("gizliSureMaks")) * 20);
	}

	public static int dolumTick(MinecraftServer server) {
		return (int) Math.round(seviyeyle(server, v("totemDolumMaks"), v("totemDolumMin")) * 20);
	}

	static void tick(MinecraftServer server) {
		BEKLEME.replaceAll((u, k) -> Math.max(0, k - 1));
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			Istatistik s = Mac.istatistik(p);
			if (s == null || !tusEsyasi(s.esyalar.get(YUVA))) continue;
			String id = s.esyalar.get(YUVA);
			int sarjMaks = sarjMaks(id);
			if (s.adetler[YUVA] >= sarjMaks) {
				DOLUM.remove(p.getUUID());
				continue;
			}
			int k = DOLUM.computeIfAbsent(p.getUUID(), u -> com.kuzencraft.sampiyonlar.stat.Runler.totemDolumu(p, dolumTick(server, id)));
			if (--k <= 0) {
				s.adetler[YUVA]++;
				k = s.adetler[YUVA] < sarjMaks ? com.kuzencraft.sampiyonlar.stat.Runler.totemDolumu(p, dolumTick(server, id)) : 0; // Ürkütücü Hatıralar
			}
			DOLUM.put(p.getUUID(), k);
		}
		KahinMercegi.tick(server);
		// Kontrol totemi yenilenmesi: 6 sn hasar almazsa 3 sn'de 1 can; Uzak totem rakip yaklaşınca 3 sn uyarı görüşü + kırılma
		int bekle = (int) Math.round(v("kontrolYenilenmeBekleme") * 20), aralik = (int) Math.round(v("kontrolYenilenmeAraligi") * 20);
		double uzakR = LolVeri.blok(uzak("gorus"));
		int uyariSure = (int) Math.round(uzak("uyariSure") * 20);
		double uyariR = LolVeri.blok(uzak("uyariGorus"));
		for (Totem t : new ArrayList<>(canli())) {
			if (t.kontrol() && t.getHealth() < t.getMaxHealth() && t.yas - t.sonHasar >= bekle && (t.yas - t.sonHasar - bekle) % aralik == aralik - 1) {
				t.setHealth(t.getHealth() + 1);
				t.adiYaz();
			} else if (t.uzak() && t.takim() != null) {
				if (t.uzakTetik < 0 && rakipSampiyonYakinda(t, uzakR)) {
					t.uzakTetik = t.yas + uyariSure;
					EkGorus.alan(t.takim(), t.position().add(0, v("goz"), 0), uyariR, Mac.oyunSuresi() + uyariSure, false);
				} else if (t.uzakTetik >= 0 && t.yas >= t.uzakTetik) {
					kaldir(t);
				}
			}
		}
	}

	private static boolean rakipSampiyonYakinda(Totem t, double r) {
		for (net.minecraft.world.entity.LivingEntity e : t.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
				t.getBoundingBox().inflate(r, 4, r), x -> x.isAlive() && x.getTeam() != null && !t.takim().equals(x.getTeam().getName())
						&& (x instanceof ServerPlayer sp && !Mac.oluMu(sp) && !sp.isSpectator() || x instanceof com.kuzencraft.sampiyonlar.champion.Kukla))) {
			double dx = e.getX() - t.getX(), dz = e.getZ() - t.getZ();
			if (dx * dx + dz * dz <= r * r) return true;
		}
		return false;
	}

	// --- Tuş eşyası (LoL trinket) ------------------------------------------------------------------------

	/** Tuş eşyası mı (json {@code tusEsyasi}: Gizli Totem, Kâhin Merceği)? */
	public static boolean tusEsyasi(String id) {
		var e = LolVeri.esya(id);
		return e != null && e.has("tusEsyasi") && e.get("tusEsyasi").getAsBoolean();
	}

	public static int sarjMaks(String id) {
		return KahinMercegi.ID.equals(id) ? KahinMercegi.sarjMaks() : UZAK.equals(id) ? (int) uzak("sarj") : (int) v("totemSarj");
	}

	/** Tuş eşyasının şarj dolum süresi (tick). */
	public static int dolumTick(MinecraftServer server, String id) {
		if (KahinMercegi.ID.equals(id)) return KahinMercegi.dolumTick(server);
		if (UZAK.equals(id)) return (int) Math.round(seviyeyle(server, uzak("dolumMaks"), uzak("dolumMin")) * 20);
		return dolumTick(server);
	}

	/** Şarjlar doluyken ilki harcandı: dolum sayacı başlasın. */
	static void dolumBaslat(ServerPlayer p) {
		Istatistik s = Mac.istatistik(p);
		if (s != null) DOLUM.put(p.getUUID(), dolumTick(p.level().getServer(), s.esyalar.get(YUVA)));
	}

	/** Oyuncunun seçili tuş eşyası (yuvada Gözcü Gözü varsa göz bitince dönecek olan). */
	public static String seciliTusEsyasi(ServerPlayer p) {
		Istatistik s = Mac.istatistik(p);
		if (s == null) return "";
		String y = s.esyalar.get(YUVA);
		return Gozcu.GOZ.equals(y) ? Gozcu.oncekiTusEsyasi() : y;
	}

	/**
	 * Dükkânda tuş eşyasını değiştir (LoL Trinket: bedava, yalnız dükkânda; beklemesi aynen kalır). Şarj sayısı ve dolum sayacı
	 * korunur (yeni eşyanın en fazla şarjına kırpılır). Yuvada Gözcü Gözü varsa değişiklik göz kullanılınca dönecek eşyaya işler.
	 * @return hata ya da null
	 */
	public static String degistir(ServerPlayer p, String id) {
		Istatistik s = Mac.istatistik(p);
		if (s == null || !tusEsyasi(id)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.alinmaz");
		if (Dukkan.dukkandaYok(LolVeri.esya(id))) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.alinmaz"); // ARAM: json alinmaz
		if (!Dukkan.dukkanda(p)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.sadece_fiskiye_al");
		var e = LolVeri.esya(id);
		PlayerState ps = AbilityManager.durum(p);
		int seviye = ps == null || ps.statlar == null ? 1 : ps.statlar.seviye;
		if (e != null && e.has("seviye") && seviye < e.get("seviye").getAsInt()) {
			return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.seviye_gerek", e.get("seviye").getAsInt());
		}
		if (id.equals(seciliTusEsyasi(p))) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.mercek.zaten");
		if (Gozcu.GOZ.equals(s.esyalar.get(YUVA))) {
			Gozcu.oncekiDegistir(id, sarjMaks(id));
		} else {
			s.esyalar.set(YUVA, id);
			s.adetler[YUVA] = Math.min(s.adetler[YUVA], sarjMaks(id));
			if (s.adetler[YUVA] >= sarjMaks(id)) DOLUM.remove(p.getUUID());
		}
		Sesler.kisisel(p, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.2F);
		Dukkan.gonder(p);
		return null;
	}

	/** İstemciye: bir sonraki şarja kalan saniye (0 = dolu). */
	public static int dolumSn(ServerPlayer p) {
		return (DOLUM.getOrDefault(p.getUUID(), 0) + 19) / 20;
	}

	// --- Dikme ------------------------------------------------------------------------------------------

	/** " tuşu: gizli totem dik. @return hata ya da null */
	public static String gizliKoy(ServerPlayer p) {
		Istatistik s = Mac.istatistik(p);
		if (s == null || Mac.oluMu(p) || Mac.asama() != Mac.Asama.OYUN) return null;
		if (!GIZLI.equals(s.esyalar.get(YUVA))) return null;
		if (s.adetler[YUVA] <= 0) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.totem.sarj_yok", dolumSn(p));
		if (BEKLEME.getOrDefault(p.getUUID(), 0) > 0) return null;
		Totem t = koy(p, false);
		if (t == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.totem.dikilemez");
		if (s.adetler[YUVA] == (int) v("totemSarj")) DOLUM.put(p.getUUID(), com.kuzencraft.sampiyonlar.stat.Runler.totemDolumu(p, dolumTick(p.level().getServer())));
		s.adetler[YUVA]--;
		Dukkan.gonder(p);
		return null;
	}

	/** Destek görev eşyası üzerinden gizli totem koyar (tuş eşyası şarjını harcamaz; 3 gizli totem sınırına uyar). */
	public static Totem esyaTotemiKoy(ServerPlayer p) {
		if (Mac.oluMu(p) || Mac.asama() != Mac.Asama.OYUN) return null;
		if (BEKLEME.getOrDefault(p.getUUID(), 0) > 0) return null;
		return koy(p, false);
	}

	/** " tuşu: Uzak Görüş Dönüşümü (mavi totem) dik. @return hata ya da null */
	public static String uzakKoy(ServerPlayer p) {
		Istatistik s = Mac.istatistik(p);
		if (s == null || Mac.oluMu(p) || Mac.asama() != Mac.Asama.OYUN) return null;
		if (!UZAK.equals(s.esyalar.get(YUVA))) return null;
		if (s.adetler[YUVA] <= 0) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.totem.sarj_yok", dolumSn(p));
		if (BEKLEME.getOrDefault(p.getUUID(), 0) > 0) return null;
		String takim = Takimlar.takimi(p);
		if (takim == null) return null;
		double menzil = LolVeri.blok(uzak("menzil"));
		Vec3 yer = yerBul(p, menzil);
		if (yer == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.totem.dikilemez");
		Totem t = olusturUzak(p.level(), yer, takim, p.getUUID());
		if (t == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.totem.dikilemez");
		EkGorus.alan(takim, yer.add(0, v("goz"), 0), LolVeri.blok(uzak("ilkGorus")),
				Mac.oyunSuresi() + (int) Math.round(uzak("ilkSure") * 20), false);
		BEKLEME.put(p.getUUID(), (int) Math.round(v("totemBekleme") * 20));
		MacSonu.totemKoyuldu(p);
		GeriCagir.iptal(p, "totem");
		p.level().playSound(null, yer.x, yer.y, yer.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.6F);
		if (s.adetler[YUVA] >= sarjMaks(UZAK)) DOLUM.put(p.getUUID(), com.kuzencraft.sampiyonlar.stat.Runler.totemDolumu(p, dolumTick(p.level().getServer(), UZAK)));
		s.adetler[YUVA]--;
		Dukkan.gonder(p);
		return null;
	}

	/** Uzak totem oluşturur (1 can, kalıcı, gizli totem sınırını etkilemez). */
	public static Totem olusturUzak(ServerLevel level, Vec3 yer, String takim, UUID sahip) {
		Totem t = Sampiyonlar.TOTEM.create(level, EntitySpawnReason.COMMAND);
		if (t == null) return null;
		t.snapTo(yer.x, yer.y, yer.z, 0, 0);
		t.turAyarla(Totem.TUR_UZAK);
		t.sahip = sahip;
		t.takim = takim;
		t.kalan = -1;
		double can = uzak("can");
		t.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(can);
		t.setHealth((float) can);
		level.addFreshEntity(t);
		level.getServer().getScoreboard().addPlayerToTeam(t.getScoreboardName(), Takimlar.takim(level.getServer().getScoreboard(), takim));
		t.adiYaz();
		CANLI.add(t);
		return t;
	}

	/** Eşya yuvasındaki Kontrol Totemi: dik. @return hata ya da null (dikildi) */
	public static String kontrolKoy(ServerPlayer p) {
		if (Mac.oluMu(p)) return null;
		if (BEKLEME.getOrDefault(p.getUUID(), 0) > 0) return "";
		return koy(p, true) == null ? com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.totem.dikilemez") : null;
	}

	/** Baktığı yere (menzil sınırında) totem diker; sınır aşılırsa en eski totemi kırar. */
	public static Totem koy(ServerPlayer p, boolean kontrol) {
		String takim = Takimlar.takimi(p);
		if (takim == null) return null;
		double menzil = LolVeri.blok(v(kontrol ? "kontrolMenzil" : "gizliMenzil"));
		Vec3 yer = yerBul(p, menzil);
		if (yer == null) return null;
		int omur = kontrol ? -1 : gizliSureTick(p.level().getServer());
		Totem t = olustur(p.level(), yer, takim, kontrol, p.getUUID(), omur);
		if (t == null) return null;
		com.kuzencraft.sampiyonlar.stat.Runler.totemDikildi(p, t, omur); // Derin Totem
		// Oyuncu başı sınır: en eskisi kırılır (LoL)
		int sinir = (int) v(kontrol ? "kontrolSinir" : "gizliSinir");
		List<Totem> benim = new ArrayList<>();
		for (Totem x : canli()) if (x != t && p.getUUID().equals(x.sahip) && x.kontrol() == kontrol && !x.uzak()) benim.add(x);
		while (benim.size() >= sinir) kaldir(benim.remove(0));
		BEKLEME.put(p.getUUID(), (int) Math.round(v("totemBekleme") * 20));
		MacSonu.totemKoyuldu(p);
		GeriCagir.iptal(p, "totem");
		p.level().playSound(null, yer.x, yer.y, yer.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, kontrol ? 0.7F : 1.3F);
		return t;
	}

	/** Derin Totem (rün): totemin canı {@code ekCan} artar, ömrü {@code omur} tick olur. */
	public static void derinlestir(Totem t, int ekCan, int omur) {
		double can = t.getMaxHealth() + ekCan;
		t.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(can);
		t.setHealth((float) can);
		t.kalan = omur;
		t.adiYaz();
	}

	/** Testler: totemin kalan ömrü (tick; -1 kalıcı). */
	public static int kalanOmur(Totem t) {
		return t.kalan;
	}

	/** Totemi doğrudan oluştur (testler ve {@link #koy}). @param omur tick, -1 kalıcı */
	public static Totem olustur(ServerLevel level, Vec3 yer, String takim, boolean kontrol, UUID sahip, int omur) {
		Totem t = Sampiyonlar.TOTEM.create(level, EntitySpawnReason.COMMAND);
		if (t == null) return null;
		t.snapTo(yer.x, yer.y, yer.z, 0, 0);
		t.kontrolAyarla(kontrol);
		t.sahip = sahip;
		t.takim = takim;
		t.kalan = omur;
		double can = v(kontrol ? "kontrolCan" : "gizliCan");
		t.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(can);
		t.setHealth((float) can);
		level.addFreshEntity(t);
		level.getServer().getScoreboard().addPlayerToTeam(t.getScoreboardName(), Takimlar.takim(level.getServer().getScoreboard(), takim));
		t.adiYaz();
		CANLI.add(t);
		return t;
	}

	/**
	 * Bakış doğrultusunda zemin: bloğa çarparsa orası, çarpmazsa menzil sınırındaki noktanın altındaki zemin.
	 * LoL'deki gibi menzilden uzağa tıklanırsa menzil sınırına dikilir.
	 */
	static Vec3 yerBul(ServerPlayer p, double menzil) {
		Vec3 goz = p.getEyePosition(), bakis = p.getLookAngle();
		Vec3 son = goz.add(bakis.scale(menzil * 1.6));
		var isabet = p.level().clip(new ClipContext(goz, son, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 hedef = isabet.getType() == HitResult.Type.MISS ? son : isabet.getLocation();
		Vec3 fark = new Vec3(hedef.x - p.getX(), 0, hedef.z - p.getZ());
		if (fark.length() > menzil) fark = fark.normalize().scale(menzil);
		double x = p.getX() + fark.x, z = p.getZ() + fark.z;
		// Zemin: göz hizasından 8 blok aşağıya kadar ilk dolu blok (çalı/çim bloklarının içinden geçer)
		int ust = (int) Math.floor(Math.max(goz.y, hedef.y)) + 1;
		for (int y = ust; y > ust - 10; y--) {
			BlockPos b = BlockPos.containing(x, y, z);
			var st = p.level().getBlockState(b);
			if (!st.getCollisionShape(p.level(), b).isEmpty() && p.level().getBlockState(b.above()).getCollisionShape(p.level(), b.above()).isEmpty()) {
				double tepe = b.getY() + st.getCollisionShape(p.level(), b).max(net.minecraft.core.Direction.Axis.Y);
				return new Vec3(x, tepe, z);
			}
		}
		return null;
	}

	// --- Kırılma ----------------------------------------------------------------------------------------

	/** Süresi doldu. */
	static void sure(Totem t) {
		kaldir(t);
	}

	/** Rakip şampiyon kırdı: ödül altını. */
	static void kirildi(Totem t, ServerPlayer kiran) {
		int odul = t.uzak() ? (int) uzak("odul") : (int) v(t.kontrol() ? "kontrolOdul" : "gizliOdul");
		MacSonu.totemKirildi(kiran);
		if (Mac.istatistik(kiran) != null) Dukkan.altinVer(kiran, odul, Dukkan.bas(t));
		kaldir(t);
	}

	private static void kaldir(Totem t) {
		if (t.level() instanceof ServerLevel l) {
			l.sendParticles(ParticleTypes.POOF, t.getX(), t.getY() + 0.4, t.getZ(), 8, 0.2, 0.2, 0.2, 0.02);
			l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 0.8F, 1.4F);
			l.getServer().getScoreboard().removePlayerFromTeam(t.getScoreboardName());
		}
		t.discard();
		CANLI.remove(t);
	}

	// --- Görüş ------------------------------------------------------------------------------------------

	/** Bu gizli totem bu takıma açık mı? (dikildikten sonraki görünür süre ya da takımın kontrol totemi yakında) */
	public static boolean aciga(Totem t, String takim) {
		if (takim.equals(t.takim()) || t.kontrol() || t.uzak() || !t.gizlendi()) return true;
		return kontrolMenzilinde(t, takim) || KahinMercegi.acik(t) || com.kuzencraft.sampiyonlar.stat.Runler.sezildi(t, takim) // Altıncı His (sv11)
				|| com.kuzencraft.sampiyonlar.stat.EsyaPasifleriNisanci.karartildi(t); // Karanlık Pala: Karartma
	}

	/** Takımın bir kontrol totemi bu totemin yakınında mı? */
	static boolean kontrolMenzilinde(Totem t, String takim) {
		double r = LolVeri.blok(v("kontrolGorus"));
		for (Totem k : canli()) {
			if (!k.kontrol() || !takim.equals(k.takim())) continue;
			double dx = k.getX() - t.getX(), dz = k.getZ() - t.getZ();
			if (dx * dx + dz * dz <= r * r) return true;
		}
		return false;
	}

	/** Gizli totem rakip kontrol totemi menzilinde: kapatılmış, görüş vermez. Uzak ve Kontrol totemi kapanmaz. */
	public static boolean kapali(Totem t) {
		if (t.kontrol() || t.uzak()) return false;
		String rakip = Takimlar.MAVI.equals(t.takim()) ? Takimlar.KIRMIZI : Takimlar.MAVI;
		return kontrolMenzilinde(t, rakip) || KahinMercegi.acik(t) || com.kuzencraft.sampiyonlar.stat.EsyaPasifleriNisanci.karartildi(t); // Karartma
	}

	/** Oyuncu bu totemi hedef alabilir mi? (sisteyse ya da görünmezse hayır) */
	public static boolean hedeflenebilir(ServerPlayer p, Totem t) {
		String takim = Takimlar.takimi(p);
		if (takim == null) return true;
		return aciga(t, takim) && !Sis.gizliMi(takim, t);
	}

	/** Görüş yarıçapı (blok). */
	public static double gorus(Totem t) {
		return LolVeri.blok(t.uzak() ? uzak("gorus") : v(t.kontrol() ? "kontrolGorus" : "gizliGorus"));
	}

	static { MacDurumu.kaydet("Totemler", Totemler::sifirla); } // sıfırlama defteri: + KahinMercegi
}
