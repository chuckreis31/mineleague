package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Ejderha Ruhu (takımın 4. ejderhası, haritanın türünde) ve Ejderha Yönü (Kadim Ejderha) vuruş etkileri.
 * <ul>
 *   <li>Cehennem: hasar verince patlama (100 + %22.5 bonus SG + %13.5 YG + %2.75 bonus can), hedef ve çevresine; 3 sn.</li>
 *   <li>Dağ: 5 sn hasar almazsan 220 + ... kalkan.</li>
 *   <li>Okyanus: şampiyona hasar → 4 sn'de 150 + ... can ve 100 + %3.5 mana (şampiyon dışına %30).</li>
 *   <li>Bulut: %15 hız; ultiden sonra 6 sn %60 (30 sn'de bir).</li>
 *   <li>Hextech: hasar verince şimşek 25→52.94 gerçek hasar, %45/%35 yavaşlatma, 3 hedefe sıçrar; 8 sn.</li>
 *   <li>Kimya: canın %50'nin altındayken %13 fazla hasar ve %13 hasar azaltma.</li>
 *   <li>Ejderha Yönü: şampiyona hasar → 3 vuruşluk yanma (dakikaya göre 25→75); canı %20'nin altına düşeni 0.5 sn sonra infaz.</li>
 * </ul>
 */
public final class EjderRuhu {
	private record Zamanli(UUID kaynak, LivingEntity hedef, double miktar, int zaman, boolean infaz) {}

	private record Iyilesme(UUID oyuncu, double canTick, double manaTick, int bitis) {}

	private static final Map<UUID, Map<String, Integer>> BEKLEME = new HashMap<>();
	private static final List<Zamanli> ZAMANLI = new ArrayList<>();
	private static final List<Iyilesme> IYILESME = new ArrayList<>();
	private static final Map<UUID, Integer> SON_HASAR_ALINAN = new HashMap<>();
	private static final Map<UUID, Boolean> DAG_KALKANI = new HashMap<>();
	private static final Map<UUID, Integer> INFAZ_KILIDI = new HashMap<>();
	private static boolean isleniyor;

	private EjderRuhu() {}

	private static JsonObject ruh() {
		return LolVeri.epik().getAsJsonObject("ruh");
	}

	/** Ruh durumunu (bekleme, kalkan, yanma) sıfırlar; maç sonunda ve testlerde ruh denemeleri arasında. */
	public static void sifirla() {
		BEKLEME.clear();
		ZAMANLI.clear();
		IYILESME.clear();
		SON_HASAR_ALINAN.clear();
		DAG_KALKANI.clear();
		INFAZ_KILIDI.clear();
	}

	private static boolean hazir(ServerPlayer p, String ad, double saniye) {
		Map<String, Integer> m = BEKLEME.computeIfAbsent(p.getUUID(), u -> new HashMap<>());
		int simdi = Mac.oyunSuresi(), sure = (int) Math.round(saniye * 20);
		int hazirOlur = m.getOrDefault(ad, -100000);
		// Oyun saati geri alındıysa (test/komut) bekleme süreden uzun kalmasın
		if (hazirOlur > simdi && hazirOlur - simdi <= sure) return false;
		m.put(ad, simdi + sure);
		return true;
	}

	/** Okuma (Ar-Ge 23 A1, {@code stat/EtkiListesi}): ruh etkisinin ({@code ad}: cehennem, hextech, bulut) kalan beklemesi (tick). */
	public static int beklemeKalan(ServerPlayer p, String ad) {
		Map<String, Integer> m = BEKLEME.get(p.getUUID());
		return m == null ? 0 : Math.max(0, m.getOrDefault(ad, -100000) - Mac.oyunSuresi());
	}

	private static Statlar st(ServerPlayer p) {
		PlayerState ps = AbilityManager.durum(p);
		return ps == null ? null : ps.statlar;
	}

	private static double olcekli(JsonObject k, Statlar s) {
		return k.get("taban").getAsDouble() + k.get("bonusAd").getAsDouble() * s.bonusAd() + k.get("ap").getAsDouble() * s.ap()
				+ k.get("bonusCan").getAsDouble() * s.bonusCan();
	}

	private static boolean sampiyon(LivingEntity e) {
		return e instanceof ServerPlayer && Hasar.statlar(e) != null;
	}

	/** Hasar.ver bir şampiyonun verdiği hasarın ardından çağırır. */
	public static void hasarVerdi(ServerPlayer p, LivingEntity hedef, float kayip) {
		if (isleniyor || kayip <= 0 || hedef instanceof Yapi || Mac.asama() != Mac.Asama.OYUN || !Mac.katilimciMi(p)) return;
		Statlar s = st(p);
		if (s == null) return;
		isleniyor = true;
		try {
			String ruh = Epikler.ruh(Takimlar.takimi(p));
			if ("cehennem".equals(ruh) && hazir(p, "cehennem", ruh().getAsJsonObject("cehennem").get("bekleme").getAsDouble())) {
				cehennem(p, s, hedef);
			}
			if ("okyanus".equals(ruh)) okyanus(p, s, hedef);
			if ("hextech".equals(ruh) && hazir(p, "hextech", ruh().getAsJsonObject("hextech").get("bekleme").getAsDouble())) {
				hextech(p, s, hedef);
			}
			if (Epikler.yonVar(p) && sampiyon(hedef)) yon(p, hedef);
		} finally {
			isleniyor = false;
		}
	}

	private static void cehennem(ServerPlayer p, Statlar s, LivingEntity hedef) {
		JsonObject k = ruh().getAsJsonObject("cehennem");
		double miktar = olcekli(k, s);
		Hasar.Tur tur = s.bonusAd() > s.ap() ? Hasar.Tur.FIZIKSEL : Hasar.Tur.BUYU; // uyarlanır hasar
		double r = LolVeri.blok(k.get("yaricap").getAsDouble());
		List<LivingEntity> hedefler = new ArrayList<>(KitleKontrol.alandakiDusmanlar(p, hedef.position(), r, 3));
		if (!hedefler.contains(hedef)) hedefler.add(hedef);
		for (LivingEntity e : hedefler) if (!(e instanceof Yapi)) Hasar.procHasar(p, e, miktar, tur);
		ServerLevel level = p.level();
		level.sendParticles(ParticleTypes.FLAME, hedef.getX(), hedef.getY() + 1, hedef.getZ(), 30, r / 3, 0.5, r / 3, 0.05);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.4F, 1.4F);
	}

	private static void okyanus(ServerPlayer p, Statlar s, LivingEntity hedef) {
		for (Iyilesme i : IYILESME) if (i.oyuncu().equals(p.getUUID())) return; // sürerken yenilenmez
		JsonObject k = ruh().getAsJsonObject("okyanus");
		double oran = sampiyon(hedef) ? 1 : k.get("sampiyonDisi").getAsDouble();
		int sure = (int) Math.round(k.get("sure").getAsDouble() * 20);
		double can = olcekli(k, s) * oran, mana = (k.get("manaTaban").getAsDouble() + k.get("manaYuzde").getAsDouble() * s.maxMana()) * oran;
		IYILESME.add(new Iyilesme(p.getUUID(), can / sure, mana / sure, Mac.oyunSuresi() + sure));
	}

	private static void hextech(ServerPlayer p, Statlar s, LivingEntity hedef) {
		JsonObject k = ruh().getAsJsonObject("hextech");
		double hasar = LolVeri.seviyeArasi(k.getAsJsonArray("hasar").get(0).getAsDouble(), k.getAsJsonArray("hasar").get(1).getAsDouble(), s.seviye);
		double yavas = (s.yakin() ? k.get("yavasYakin") : k.get("yavasUzak")).getAsDouble();
		int sure = (int) Math.round(k.get("yavasSure").getAsDouble() * 20);
		List<LivingEntity> zincir = new ArrayList<>();
		zincir.add(hedef);
		double r = LolVeri.blok(k.get("zincirMenzil").getAsDouble());
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, hedef.position(), r, 3)) {
			if (zincir.size() > k.get("zincir").getAsInt()) break;
			if (e != hedef && !(e instanceof Yapi)) zincir.add(e);
		}
		ServerLevel level = p.level();
		LivingEntity onceki = p;
		for (LivingEntity e : zincir) {
			Hasar.procHasar(p, e, hasar, Hasar.Tur.GERCEK);
			KitleKontrol.yavaslat(e, sure, yavas);
			for (int i = 0; i <= 8; i++) {
				var n = onceki.position().add(0, 1, 0).lerp(e.position().add(0, 1, 0), i / 8.0);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, n.x, n.y, n.z, 2, 0.05, 0.05, 0.05, 0.02);
			}
			onceki = e;
		}
	}

	private static void yon(ServerPlayer p, LivingEntity hedef) {
		JsonObject y = LolVeri.epik().getAsJsonObject("kadim").getAsJsonObject("yon");
		double dk = Mac.oyunSuresi() / 1200.0;
		var d = y.getAsJsonArray("dakika");
		double oran = Math.max(0, Math.min(1, (dk - d.get(0).getAsDouble()) / (d.get(1).getAsDouble() - d.get(0).getAsDouble())));
		double vurus = y.getAsJsonArray("yanma").get(0).getAsDouble() + (y.getAsJsonArray("yanma").get(1).getAsDouble() - y.getAsJsonArray("yanma").get(0).getAsDouble()) * oran;
		int simdi = Mac.oyunSuresi();
		ZAMANLI.removeIf(z -> z.hedef() == hedef && z.kaynak().equals(p.getUUID()) && !z.infaz());
		int ilk = (int) Math.round(y.get("yanmaIlk").getAsDouble() * 20), ara = (int) Math.round(y.get("yanmaArasi").getAsDouble() * 20);
		for (int i = 0; i < y.get("yanmaVurus").getAsInt(); i++) ZAMANLI.add(new Zamanli(p.getUUID(), hedef, vurus, simdi + ilk + i * ara, false));
		infazKontrol(p, hedef);
	}

	private static void infazKontrol(ServerPlayer p, LivingEntity hedef) {
		JsonObject y = LolVeri.epik().getAsJsonObject("kadim").getAsJsonObject("yon");
		if (hedef.getHealth() >= hedef.getMaxHealth() * y.get("infazEsik").getAsDouble()) return;
		int simdi = Mac.oyunSuresi();
		if (INFAZ_KILIDI.getOrDefault(hedef.getUUID(), -100000) > simdi) return;
		INFAZ_KILIDI.put(hedef.getUUID(), simdi + (int) Math.round(y.get("infazBekleme").getAsDouble() * 20));
		ZAMANLI.add(new Zamanli(p.getUUID(), hedef, 0, simdi + (int) Math.round(y.get("infazGecikme").getAsDouble() * 20), true));
	}

	/** Test: bu hedef için bekleyen infaz var mı? */
	public static boolean infazBekliyor(LivingEntity hedef) {
		for (Zamanli z : ZAMANLI) if (z.infaz() && z.hedef() == hedef) return true;
		return false;
	}

	/** Test: bu hedef için bekleyen yanma vuruşu sayısı ve ilkinin miktarı. */
	public static double[] yanma(LivingEntity hedef) {
		int n = 0;
		double m = 0;
		for (Zamanli z : ZAMANLI) {
			if (!z.infaz() && z.hedef() == hedef) {
				n++;
				m = z.miktar();
			}
		}
		return new double[] {n, m};
	}

	/** Kimya ruhu: canı %50'nin altındaki sahibin verdiği hasar %13 fazla, aldığı %13 az. */
	public static double kimyaCarpani(LivingEntity kaynak, LivingEntity hedef) {
		JsonObject k = ruh().getAsJsonObject("kimya");
		double c = 1, esik = k.get("esik").getAsDouble();
		if (kaynak instanceof ServerPlayer p && "kimya".equals(Epikler.ruh(Takimlar.takimi(p))) && p.getHealth() < p.getMaxHealth() * esik) {
			c *= 1 + k.get("hasarArtisi").getAsDouble();
		}
		if (hedef instanceof ServerPlayer h && "kimya".equals(Epikler.ruh(Takimlar.takimi(h))) && h.getHealth() < h.getMaxHealth() * esik) {
			c *= 1 - k.get("hasarAzaltma").getAsDouble();
		}
		return c;
	}

	/** Hasar alındı (Dağ ruhunun 5 sn sayacı). */
	static void hasarAldi(ServerPlayer p) {
		SON_HASAR_ALINAN.put(p.getUUID(), Mac.oyunSuresi());
		DAG_KALKANI.remove(p.getUUID());
	}

	/** Ulti kullanıldı (Bulut ruhu). */
	public static void ultiKullanildi(ServerPlayer p) {
		if (Mac.asama() != Mac.Asama.OYUN || !"bulut".equals(Epikler.ruh(Takimlar.takimi(p)))) return;
		JsonObject k = ruh().getAsJsonObject("bulut");
		if (!hazir(p, "bulut", k.get("ultiBekleme").getAsDouble())) return;
		Statlar s = st(p);
		if (s != null) s.geciciEkle("hareket", "bulut_ruhu", k.get("ultiHiz").getAsDouble() - k.get("hiz").getAsDouble(),
				(int) Math.round(k.get("ultiSure").getAsDouble() * 20), p.level().getGameTime());
	}

	static void tick(MinecraftServer server, int simdi) {
		// Zamanı gelenleri önce ayır: işlerken infazKontrol listeye yeni infaz ekleyebilir (aynı listede dolaşırken
		// eklemek sunucuyu ConcurrentModificationException ile çökertiyordu)
		List<Zamanli> gelen = new ArrayList<>();
		for (Iterator<Zamanli> it = ZAMANLI.iterator(); it.hasNext();) {
			Zamanli z = it.next();
			if (simdi < z.zaman()) continue;
			it.remove();
			gelen.add(z);
		}
		for (Zamanli z : gelen) {
			ServerPlayer p = server.getPlayerList().getPlayer(z.kaynak());
			if (p == null || !Mac.canliMi(z.hedef())) continue;
			isleniyor = true;
			try {
				if (z.infaz()) {
					Hasar.procHasar(p, z.hedef(), z.hedef().getHealth() * 10 + 1000, Hasar.Tur.GERCEK);
					p.level().sendParticles(new DustParticleOptions(0xE8D0FF, 3F), z.hedef().getX(), z.hedef().getY() + 1, z.hedef().getZ(), 40, 0.4, 0.8, 0.4, 0);
				} else {
					Hasar.procHasar(p, z.hedef(), z.miktar(), Hasar.Tur.GERCEK);
					infazKontrol(p, z.hedef());
				}
			} finally {
				isleniyor = false;
			}
		}
		for (Iterator<Iyilesme> it = IYILESME.iterator(); it.hasNext();) {
			Iyilesme i = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(i.oyuncu());
			if (!Mac.canliMi(p) || simdi >= i.bitis()) {
				it.remove();
				continue;
			}
			p.heal((float) i.canTick());
			Statlar s = st(p);
			if (s != null) s.mana = Math.min(s.maxMana(), s.mana + i.manaTick());
		}
		if (simdi % 10 == 0) {
			JsonObject dag = ruh().getAsJsonObject("dag");
			for (ServerPlayer p : Mac.katilimcilar(server)) {
				if (!"dag".equals(Epikler.ruh(Takimlar.takimi(p))) || Mac.oluMu(p) || DAG_KALKANI.containsKey(p.getUUID())) continue;
				if (simdi - SON_HASAR_ALINAN.getOrDefault(p.getUUID(), -100000) < dag.get("bekleme").getAsDouble() * 20) continue;
				Statlar s = st(p);
				if (s == null) continue;
				Destek.kalkan(p, (float) olcekli(dag, s), 20 * 60 * 30);
				DAG_KALKANI.put(p.getUUID(), true);
			}
		}
	}
}
