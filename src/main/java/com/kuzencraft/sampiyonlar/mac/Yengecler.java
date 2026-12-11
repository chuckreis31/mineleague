package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Nehir yengeçleri (LoL Rift Scuttler, 26.01): 2:55'te her nehir yarısında bir tane (%35 az can, %13 küçük). İkisi de
 * ölünce 2:30 sonra tek yengeç rastgele bir nehirde doğar; o da ölünce yine 2:30. Öldürene altın ve TP; ölünce
 * yengeç tarafındaki çukurun (Ejderha / Baron) önünde 90 sn'lik hız türbesi kurulur: öldüren takımın içinden geçen
 * şampiyonları, son 5 sn'de bir birime hasar vermedilerse 1.5 sn %30 hızlandırır ve öldüren takıma 525 birim görüş
 * verir ({@link EkGorus}). Baron 20:00'de doğunca yengeçler kalıcı olarak <b>Boşluk yengeci</b> olur (ilk doğuştaki
 * küçüklük kalkar, can artmaz): ölünce cesedinden 1.5 sn'de yayılan enerji, öldüren takıma rakip şampiyonları 3 sn,
 * şampiyon dışı rakip birimleri 12 sn açığa çıkarır, totemlerin canını 1'e düşürür; enerji yayıldıktan sonra 3 sn görüş
 * kalır. Değerler {@code orman.yengec}. Gözetleme noktası olan haritada ({@link Gozetleme#acik()}) hız türbesi kurulmaz.
 */
public final class Yengecler {
	/** Bir nehir yarısı: yengecin halka yolu ve türbenin yeri. */
	public static final class Nehir {
		public final String ad;
		public final List<Vec3> yol;
		public final Vec3 turbe;
		NehirYengeci yengec;

		Nehir(String ad, List<Vec3> yol, Vec3 turbe) {
			this.ad = ad;
			this.yol = yol;
			this.turbe = turbe;
		}

		public NehirYengeci yengec() {
			return yengec != null && yengec.isAlive() ? yengec : null;
		}
	}

	/** Hız türbesi: öldüren takım (takımı yoksa öldürenin kendisi). */
	public record Turbe(Vec3 merkez, String takim, UUID sahip, int bitis) {}

	private static final List<Nehir> NEHIRLER = new ArrayList<>();
	private static final List<Turbe> TURBELER = new ArrayList<>();
	/** oyuncu → bir birime son hasar verdiği oyun tick'i */
	private static final Map<UUID, Integer> SON_VURUS = new HashMap<>();
	/** Boşluk yengecinin ölüm enerjisi: merkez, öldüren takım, başlangıç tick'i. */
	public record Enerji(Vec3 merkez, String takim, int baslangic) {}

	private static final List<Enerji> ENERJILER = new ArrayList<>();
	/** Sonraki doğma (oyun tick'i); -1 = sahada yengeç var. */
	private static int dogacak = -1;
	private static boolean ilkDogdu;

	private Yengecler() {}

	private static JsonObject veri() {
		return NehirYengeci.veri();
	}

	public static List<Nehir> nehirler() {
		return Collections.unmodifiableList(NEHIRLER);
	}

	public static List<Turbe> turbeler() {
		return Collections.unmodifiableList(TURBELER);
	}

	public static int dogacak() {
		return dogacak;
	}

	public static List<Enerji> enerjiler() {
		return Collections.unmodifiableList(ENERJILER);
	}

	/** Baron doğma saati (20:00) geçti mi? Yengeçler artık Boşluk yengeci. */
	public static boolean boslukZamani() {
		return Mac.oyunSuresi() >= LolVeri.epik().getAsJsonObject("baron").get("ilk").getAsDouble() * 20;
	}

	// --- Maç ------------------------------------------------------------------------------------------------

	public static void kur(MinecraftServer server) {
		sifirla(server);
		ServerLevel level = VadiNoktalari.seviye(server);
		VadiNoktalari v = VadiNoktalari.get(server);
		VadiNoktalari.Us ejder = v.ejderCukuru(), baron = v.baronCukuru();
		if (ejder == null || baron == null) return; // vadi haritası değil, çukurlar da tanımlı değil: nehir yok
		// Nehir iki çukuru birleştiren çizgide; orta koridor iki çukurun ortasından geçer
		Vec3 orta = new Vec3((ejder.x + baron.x) / 2, 0, (ejder.z + baron.z) / 2);
		NEHIRLER.add(nehir(level, "alt", ejder, orta, v.ejderTurbesi(), v.yengecYolu("alt")));
		NEHIRLER.add(nehir(level, "ust", baron, orta, v.baronTurbesi(), v.yengecYolu("ust")));
		dogacak = (int) Math.round(veri().get("ilk").getAsDouble() * 20);
		ilkDogdu = false;
	}

	/**
	 * Çukurdan ortaya giden çizginin {@code yolBasi..yolSonu} kısmında, iki yanına {@code yolGenislik} blok açılan
	 * halka: bir kenardan ortaya gider, öbür kenardan çukura döner. Noktalar nehir zeminine oturtulur. Haritanın tanımında
	 * yengeç çizgisi varsa ({@code cizgi}: [baş, son]) çukur → orta yerine o çizgi (yükseklik yine çukurdan).
	 */
	private static Nehir nehir(ServerLevel level, String ad, VadiNoktalari.Us cukur, Vec3 orta, VadiNoktalari.Us turbeYeri, VadiNoktalari.Us[] cizgi) {
		JsonObject t = veri();
		double bas = t.get("yolBasi").getAsDouble(), son = t.get("yolSonu").getAsDouble(), gen = t.get("yolGenislik").getAsDouble();
		int adim = t.get("yolNokta").getAsInt();
		double ox = cizgi != null ? cizgi[0].x : cukur.x, oz = cizgi != null ? cizgi[0].z : cukur.z;
		if (cizgi != null) orta = new Vec3(cizgi[1].x, 0, cizgi[1].z);
		double dx = orta.x - ox, dz = orta.z - oz;
		double l = Math.sqrt(dx * dx + dz * dz);
		double px = dz / l, pz = -dx / l; // çizgiye dik
		List<Vec3> yol = new ArrayList<>(), duz = new ArrayList<>();
		for (int yan : new int[] {1, -1}) {
			for (int i = 0; i < adim; i++) {
				double f = yan == 1 ? (double) i / (adim - 1) : 1 - (double) i / (adim - 1);
				double k = bas + (son - bas) * f;
				double x = ox + dx * k + px * gen * yan, z = oz + dz * k + pz * gen * yan;
				double yd = VadiNoktalari.guvenliY(level, x, cukur.y - 4, z);
				if (Math.abs(yd - cukur.y) <= 1.5) duz.add(new Vec3(x, yd, z));
				// Hazır haritada nehir kıvrımlı: düz çizginin noktası kıyıya düşebiliyor, yengeç karaya çıkıp takılıyordu
				// (kullanıcı, 14 Kasım 2026). Nokta en yakın nehir hücresine (cam zemin / su) taşınır; bulunamazsa atlanır.
				double[] n = enYakinNehir(level, x, z, cukur.y, 6);
				if (n == null) continue;
				double y = VadiNoktalari.guvenliY(level, n[0], cukur.y - 4, n[1]);
				// Nehir zemini çukurla aynı seviyede; ağaç/kaya tepesine düşen nokta atlanır
				if (Math.abs(y - cukur.y) <= 1.5) yol.add(new Vec3(n[0], y, n[1]));
			}
		}
		// Türbe: haritada ölçülmüş yer (vadi haritası, çukurun önündeki nehir) ya da çukur→orta çizgisinin "konum" oranı
		double tk = t.getAsJsonObject("turbe").get("konum").getAsDouble();
		double tx = turbeYeri != null ? turbeYeri.x : ox + dx * tk, tz = turbeYeri != null ? turbeYeri.z : oz + dz * tk;
		Vec3 turbe = new Vec3(tx, VadiNoktalari.guvenliY(level, tx, cukur.y - 4, tz), tz);
		// Nehri (cam/su) olmayan haritada (düz test dünyası, elle kurulan arena) düz çizgi yolu
		return new Nehir(ad, List.copyOf(yol.size() >= 4 ? yol : duz), turbe);
	}

	/**
	 * Bu sütun nehir mi? Yürüme yüksekliği {@code yurume}'nün hemen altı (ya da bir altı) cam (nehir camı, üstünde yürünür) ya da
	 * su ise. Düz/üretilmiş haritalarda cam yoksa su yeterli.
	 */
	public static boolean nehirMi(ServerLevel level, double x, double z, double yurume) {
		net.minecraft.core.BlockPos.MutableBlockPos p = new net.minecraft.core.BlockPos.MutableBlockPos();
		for (int dy = 1; dy <= 3; dy++) {
			p.set(Math.floor(x), Math.floor(yurume) - dy, Math.floor(z));
			var st = level.getBlockState(p);
			if (st.is(net.minecraft.tags.BlockTags.IMPERMEABLE) || st.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) return true;
		}
		return false;
	}

	/** (x, z)'ye en yakın nehir sütununun ortası (en çok {@code yaricap} blok); yoksa null. */
	static double[] enYakinNehir(ServerLevel level, double x, double z, double yurume, int yaricap) {
		double[] en = null;
		double enD = Double.MAX_VALUE;
		int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
		for (int ox = -yaricap; ox <= yaricap; ox++) {
			for (int oz = -yaricap; oz <= yaricap; oz++) {
				double d = ox * ox + oz * oz;
				if (d >= enD || d > yaricap * yaricap) continue;
				// Kenardaki tek hücreye değil, iki yanı da nehir olan hücreye otur (yengeç kıyıya sürtmesin)
				double cx = bx + ox + 0.5, cz = bz + oz + 0.5;
				if (nehirMi(level, cx, cz, yurume) && nehirMi(level, cx + 1, cz, yurume) && nehirMi(level, cx - 1, cz, yurume)
						&& nehirMi(level, cx, cz + 1, yurume) && nehirMi(level, cx, cz - 1, yurume)) {
					enD = d;
					en = new double[] {cx, cz};
				}
			}
		}
		return en;
	}

	public static void sifirla(MinecraftServer server) {
		for (Nehir n : NEHIRLER) if (n.yengec != null) n.yengec.discard();
		NEHIRLER.clear();
		TURBELER.clear();
		SON_VURUS.clear();
		ENERJILER.clear();
		EkGorus.temizle();
		dogacak = -1;
		ilkDogdu = false;
	}

	public static void tick(MinecraftServer server, int oyunTick) {
		if (dogacak >= 0 && oyunTick >= dogacak) {
			dogacak = -1;
			if (!ilkDogdu) {
				ilkDogdu = true;
				for (Nehir n : NEHIRLER) dogur(server, n, true);
			} else if (!NEHIRLER.isEmpty()) {
				dogur(server, NEHIRLER.get(VadiNoktalari.seviye(server).getRandom().nextInt(NEHIRLER.size())), false);
			}
		}
		// 20:00: sahadaki yengeçler de kalıcı olarak Boşluk yengecine döner
		if (oyunTick % 20 == 0 && boslukZamani()) {
			for (Nehir n : NEHIRLER) if (n.yengec() != null && !n.yengec.bosluk()) n.yengec.boslukYap();
		}
		turbeTick(server, oyunTick);
		enerjiTick(server, oyunTick);
	}

	/** Testler için: bu nehirde hemen bir yengeç doğur (ilk = ilk doğma kuralları). */
	public static NehirYengeci dogur(MinecraftServer server, Nehir n, boolean ilk) {
		if (n.yol.isEmpty()) return null;
		ServerLevel level = VadiNoktalari.seviye(server);
		if (n.yengec != null) n.yengec.discard();
		NehirYengeci y = Sampiyonlar.NEHIR_YENGECI.create(level, EntitySpawnReason.EVENT);
		if (y == null) return null;
		int bas = ilk ? n.yol.size() / 4 : level.getRandom().nextInt(n.yol.size());
		Vec3 yer = n.yol.get(bas);
		y.snapTo(yer.x, yer.y, yer.z, level.getRandom().nextFloat() * 360, 0);
		y.kur(n, Math.floorMod(bas + 1, n.yol.size()), Orman.ortalamaSeviye(server), ilk);
		if (boslukZamani()) y.boslukYap();
		level.addFreshEntity(y);
		n.yengec = y;
		return y;
	}

	static void oldu(NehirYengeci y, DamageSource kaynak) {
		Nehir n = y.nehir;
		if (n == null || n.yengec != y) return;
		n.yengec = null;
		MinecraftServer server = ((ServerLevel) y.level()).getServer();
		JsonObject t = veri();
		if (Mac.asama() == Mac.Asama.OYUN && kaynak.getEntity() instanceof ServerPlayer p && Mac.katilimciMi(p) && !Mac.oluMu(p)) {
			Dukkan.gvAltinVer(p, (int) Math.round(OrmanCanavari.seviyeli(t, "altin", y.seviye())), RolGorevi.ormanKampEkAltin(p), y);
			Mac.canavarCs(p, t);
			OrmanYavrusu.canavarOldu(p, "yengec", OrmanCanavari.seviyeli(t, "altin", y.seviye()), true, true); // yengeç büyük canavar
			PlayerState ps = AbilityManager.durum(p);
			if (ps != null && ps.statlar != null) StatMotoru.tpVer(p, ps.statlar,
					(int) Math.round(OrmanCanavari.seviyeli(t, "tp", y.seviye())) + RolGorevi.ormanKampEkTp(p));
			if (!Gozetleme.acik()) turbeKur(server, n, p); // gözetleme noktası olan haritada türbenin yerini o alır (Ar-Ge 21 karar 11)
			if (y.bosluk()) enerjiBaslat(server, y.position(), Takimlar.takimi(p));
		}
		boolean kalanVar = false;
		for (Nehir m : NEHIRLER) if (m.yengec() != null) kalanVar = true;
		if (!kalanVar) dogacak = Mac.oyunSuresi() + (int) Math.round(t.get("yeniden").getAsDouble() * 20);
	}

	// --- Hız türbesi ----------------------------------------------------------------------------------------

	public static void turbeKur(MinecraftServer server, Nehir n, ServerPlayer olduren) {
		JsonObject tb = veri().getAsJsonObject("turbe");
		int sure = (int) Math.round(tb.get("sure").getAsDouble() * 20);
		TURBELER.add(new Turbe(n.turbe, Takimlar.takimi(olduren), olduren.getUUID(), Mac.oyunSuresi() + sure));
		// Türbe öldüren takıma 525 birim görüş verir (duvar keser)
		EkGorus.alan(Takimlar.takimi(olduren), n.turbe.add(0, LolVeri.gorus("goz"), 0), LolVeri.blok(tb.get("gorus").getAsDouble()),
				Mac.oyunSuresi() + sure, false);
		olduren.sendSystemMessage(Component.translatable(n.ad.equals("alt") ? "sampiyonlar.yengec.turbe_ejder" : "sampiyonlar.yengec.turbe_baron").withStyle(ChatFormatting.LIGHT_PURPLE));
		VadiNoktalari.seviye(server).playSound(null, n.turbe.x, n.turbe.y, n.turbe.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.NEUTRAL, 1.0F, 1.2F);
	}

	private static boolean sahibiMi(Turbe t, ServerPlayer p) {
		if (p.getUUID().equals(t.sahip())) return true;
		String takim = Takimlar.takimi(p);
		return t.takim() != null && Objects.equals(t.takim(), takim);
	}

	/** Bir birime hasar verdi (Mac.hasarKaydi): türbe 5 sn hızlandırmaz. Bitkiler (totem/ward) henüz yok. */
	public static void hasarKaydi(LivingEntity kurban, DamageSource kaynak) {
		if (kaynak.getEntity() instanceof ServerPlayer s && s != kurban) SON_VURUS.put(s.getUUID(), Mac.oyunSuresi());
	}

	public static boolean savasta(ServerPlayer p) {
		Integer t = SON_VURUS.get(p.getUUID());
		return t != null && Mac.oyunSuresi() - t < Math.round(veri().getAsJsonObject("turbe").get("savasYok").getAsDouble() * 20);
	}

	// --- Boşluk yengeci enerjisi -------------------------------------------------------------------------------

	/** Boşluk yengeci öldü: enerji cesetten yayılmaya başlar; bittikten sonra 3 sn görüş kalır. */
	public static void enerjiBaslat(MinecraftServer server, Vec3 merkez, String takim) {
		if (takim == null) return;
		JsonObject b = veri().getAsJsonObject("bosluk");
		int simdi = Mac.oyunSuresi();
		ENERJILER.add(new Enerji(merkez, takim, simdi));
		int bitis = simdi + (int) Math.round((b.get("yayilma").getAsDouble() + b.get("kalanGorus").getAsDouble()) * 20);
		EkGorus.alan(takim, merkez.add(0, LolVeri.gorus("goz"), 0), LolVeri.blok(b.get("yaricap").getAsDouble()), bitis, true);
		VadiNoktalari.seviye(server).playSound(null, merkez.x, merkez.y, merkez.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.NEUTRAL, 0.6F, 1.6F);
	}

	private static void enerjiTick(MinecraftServer server, int oyunTick) {
		if (ENERJILER.isEmpty()) return;
		JsonObject b = veri().getAsJsonObject("bosluk");
		int yayilma = (int) Math.round(b.get("yayilma").getAsDouble() * 20);
		double r = LolVeri.blok(b.get("yaricap").getAsDouble());
		ENERJILER.removeIf(e -> oyunTick - e.baslangic() > yayilma);
		ServerLevel level = VadiNoktalari.seviye(server);
		int sampiyonSure = (int) Math.round(b.get("sampiyonAciga").getAsDouble() * 20), digerSure = (int) Math.round(b.get("digerAciga").getAsDouble() * 20);
		for (Enerji e : ENERJILER) {
			double simdikiR = r * Math.min(1, (oyunTick - e.baslangic() + 1) / (double) yayilma);
			if (oyunTick % 2 == 0) {
				for (int i = 0; i < 32; i++) {
					double a = i * Math.PI * 2 / 32;
					level.sendParticles(ParticleTypes.REVERSE_PORTAL, e.merkez().x + Math.cos(a) * simdikiR, e.merkez().y + 0.4,
							e.merkez().z + Math.sin(a) * simdikiR, 1, 0, 0.1, 0, 0);
				}
			}
			var kutu = new net.minecraft.world.phys.AABB(e.merkez(), e.merkez()).inflate(simdikiR, 8, simdikiR);
			for (LivingEntity o : level.getEntitiesOfClass(LivingEntity.class, kutu, x -> x.isAlive() && x.getTeam() != null
					&& !e.takim().equals(x.getTeam().getName()))) {
				double dx = o.getX() - e.merkez().x, dz = o.getZ() - e.merkez().z;
				if (dx * dx + dz * dz > simdikiR * simdikiR) continue;
				boolean sampiyon = o instanceof ServerPlayer || o instanceof com.kuzencraft.sampiyonlar.champion.Kukla;
				// Enerjide kaldıkça açığa çıkma yenilenir
				EkGorus.aciga(e.takim(), o, oyunTick + (sampiyon ? sampiyonSure : digerSure));
				if (o instanceof Totem t && t.getHealth() > 1) t.setHealth(1);
			}
		}
	}

	private static void turbeTick(MinecraftServer server, int oyunTick) {
		TURBELER.removeIf(t -> t.bitis() <= oyunTick);
		if (TURBELER.isEmpty()) return;
		JsonObject tb = veri().getAsJsonObject("turbe");
		double r = LolVeri.blok(tb.get("yaricap").getAsDouble());
		ServerLevel level = VadiNoktalari.seviye(server);
		for (Turbe t : TURBELER) {
			if (oyunTick % 10 == 0) {
				for (int i = 0; i < 40; i++) {
					double a = i * Math.PI * 2 / 40 + oyunTick * 0.01;
					level.sendParticles(new DustParticleOptions(0xB28CFF, 1.2F), t.merkez().x + Math.cos(a) * r, t.merkez().y + 0.2,
							t.merkez().z + Math.sin(a) * r, 1, 0, 0, 0, 0);
				}
				level.sendParticles(ParticleTypes.END_ROD, t.merkez().x, t.merkez().y + 1, t.merkez().z, 2, 0.4, 0.6, 0.4, 0.01);
			}
			if (oyunTick % 5 != 0) continue;
			for (ServerPlayer p : Mac.katilimcilar(server)) {
				if (Mac.oluMu(p) || !sahibiMi(t, p) || savasta(p)) continue;
				double dx = p.getX() - t.merkez().x, dz = p.getZ() - t.merkez().z;
				if (dx * dx + dz * dz > r * r || Math.abs(p.getY() - t.merkez().y) > 4) continue;
				PlayerState ps = AbilityManager.durum(p);
				if (ps == null || ps.statlar == null) continue;
				ps.statlar.geciciEkle("hareket", "hiz_turbesi", tb.get("hiz").getAsDouble(),
						(int) Math.round(tb.get("hizSure").getAsDouble() * 20), p.level().getGameTime());
			}
		}
	}

	static { MacDurumu.kaydet("Yengecler", MacDurumu.DUNYA, null, b -> sifirla(b.server()), b -> sifirla(null)); } // sıfırlama defteri: + EkGorus
}
