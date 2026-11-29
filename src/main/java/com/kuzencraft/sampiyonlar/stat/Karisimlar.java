package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GeciciOznitelik;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * LoL karışımları (Elixir of Iron / Sorcery / Wrath; json {@code ekonomi/esyalar.json → <id>.karisim}): 500 altın, 9. seviyeden
 * itibaren alınır, içince 180 sn sürer (ölünce durmaz), ölüyken de içilir. Aynı anda tek karışım: başkası içilince yerini
 * alır, aynısı süreyi yeniler (wiki Elixir of Iron). Satın alınca 5 sn başka karışım alınamaz.
 * <ul>
 *   <li>{@code statlar}: süre boyunca kalıcı bonus ({@code "karisim"} anahtarıyla).</li>
 *   <li>{@code boyut}: Sağlamlık: %15 büyüme. {@code iz}: yürüdüğü yerde dost şampiyonlara %15 hareket hızı veren iz.</li>
 *   <li>{@code gercekHasar}: Büyücülük: şampiyona ya da kuleye hasar verince +25 gerçek hasar (şampiyon başına 5 sn bekleme,
 *       kulede beklemesiz).</li>
 *   <li>{@code fizikselEmme}: Hiddet: şampiyonlara verilen fiziksel hasarın %12'si kadar iyileşme.</li>
 * </ul>
 */
public final class Karisimlar {
	private Karisimlar() {}

	private static final Identifier BOY = Sampiyonlar.id("karisim_boy");
	private static final String ANAHTAR = "karisim";

	/** Etkin karışım: eşya, bitiş tick'i. */
	private record Etkin(String id, long bitis) {}

	private static final Map<UUID, Etkin> ETKIN = new HashMap<>();
	/** Oyuncunun son karışım alımı (oyun tick'i): 5 sn başka karışım alınamaz. */
	private static final Map<UUID, Long> SON_ALIM = new HashMap<>();
	/** Büyücülük: (kaynak, hedef) → bekleme bitişi. */
	private static final Map<String, Long> BEKLEME = new HashMap<>();
	/** Sağlamlık izinin noktaları: konum + bitiş tick'i (oyuncu başına). */
	private record Nokta(Vec3 konum, long bitis) {}

	private static final Map<UUID, ArrayDeque<Nokta>> IZ = new HashMap<>();

	/** Eşyanın karışım verisi ya da null. */
	public static JsonObject veri(String id) {
		JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
		return e != null && e.has("karisim") ? e.getAsJsonObject("karisim") : null;
	}

	public static boolean karisimMi(String id) {
		return veri(id) != null;
	}

	/** Satın alma engeli (sunucu; seviye kuralı {@code DukkanKurali}'nde): 5 sn içinde başka karışım. @return hata kodu ya da null */
	public static String alimEngeli(ServerPlayer p, String id) {
		JsonObject v = veri(id);
		Long son = SON_ALIM.get(p.getUUID());
		if (v == null || son == null) return null;
		long kalan = son + Math.round(v.get("alimKilidi").getAsDouble() * 20) - p.level().getGameTime();
		return kalan > 0 ? com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.karisim_kilidi", (kalan + 19) / 20) : null;
	}

	public static void alindi(ServerPlayer p, String id) {
		if (karisimMi(id)) SON_ALIM.put(p.getUUID(), p.level().getGameTime());
	}

	/** Testler için: alım kilidini kaldır. */
	public static void alimKilidiniSil(ServerPlayer p) {
		SON_ALIM.remove(p.getUUID());
	}

	/** Karışımı iç (eşya tuşu; ölüyken de). Başka karışımın yerini alır, aynısı süreyi yeniler. */
	public static void ic(ServerPlayer p, String id) {
		JsonObject v = veri(id);
		if (v == null) return;
		Etkin eski = ETKIN.get(p.getUUID());
		Statlar st = Hasar.statlar(p);
		if (eski != null && st != null) statlariSil(p, st);
		long sure = Math.round(v.get("sure").getAsDouble() * 20);
		ETKIN.put(p.getUUID(), new Etkin(id, p.level().getGameTime() + sure));
		if (st != null) {
			for (Map.Entry<String, JsonElement> e : statlar(v).entrySet()) st.kaliciAyarla(e.getKey(), ANAHTAR, e.getValue().getAsDouble());
			StatMotoru.uygula(p, st);
		}
		if (v.has("boyut")) GeciciOznitelik.ekle(p, Attributes.SCALE, BOY, v.get("boyut").getAsDouble(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE, (int) sure);
		else GeciciOznitelik.kaldir(p, Attributes.SCALE, BOY);
	}

	/** Etkin karışım (yoksa ""). */
	public static String etkin(ServerPlayer p) {
		Etkin e = ETKIN.get(p.getUUID());
		return e == null ? "" : e.id();
	}

	/** Kalan süre (tick; yoksa 0). */
	public static int kalan(ServerPlayer p) {
		Etkin e = ETKIN.get(p.getUUID());
		return e == null ? 0 : (int) Math.max(0, e.bitis() - p.level().getGameTime());
	}

	private static JsonObject statlar(JsonObject v) {
		return v.has("statlar") ? v.getAsJsonObject("statlar") : new JsonObject();
	}

	private static void statlariSil(ServerPlayer p, Statlar st) {
		for (String k : new String[] {"can", "sebat", "ap", "ad", "manaYenilemeYuzde"}) st.kaliciAyarla(k, ANAHTAR, 0);
		Etkin e = ETKIN.get(p.getUUID());
		if (e != null) for (String k : statlar(veri(e.id())).keySet()) st.kaliciAyarla(k, ANAHTAR, 0);
	}

	/** Maç sonu / şampiyon bırakılınca: karışım bonuslarını kaldır ({@code Dukkan.bonuslariTemizle}). */
	public static void statlariTemizle(ServerPlayer p, Statlar st) {
		if (st != null) {
			statlariSil(p, st);
			StatMotoru.uygula(p, st);
		}
		ETKIN.remove(p.getUUID());
		IZ.remove(p.getUUID());
		GeciciOznitelik.kaldir(p, Attributes.SCALE, BOY);
	}

	public static void tick(MinecraftServer server) {
		if (ETKIN.isEmpty() && IZ.isEmpty()) return;
		for (Iterator<Map.Entry<UUID, Etkin>> it = ETKIN.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Etkin> en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null) continue; // çevrimdışı: süre işler, dönünce biterse aşağıda silinir
			long simdi = p.level().getGameTime();
			JsonObject v = veri(en.getValue().id());
			if (v == null || simdi >= en.getValue().bitis()) {
				Statlar st = Hasar.statlar(p);
				if (st != null) {
					statlariSil(p, st);
					StatMotoru.uygula(p, st);
				}
				GeciciOznitelik.kaldir(p, Attributes.SCALE, BOY);
				it.remove();
				continue;
			}
			if (v.has("iz") && p.isAlive() && simdi % 5 == 0) izBirak(p, v.getAsJsonObject("iz"), simdi);
		}
		izTick(server);
	}

	/** Sağlamlık: yürüdükçe iz noktası bırakır (takım tozuyla görünür). */
	private static void izBirak(ServerPlayer p, JsonObject iz, long simdi) {
		ArrayDeque<Nokta> l = IZ.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
		Vec3 k = p.position();
		if (!l.isEmpty() && l.peekLast().konum().distanceToSqr(k) < 0.25) return; // durmuş
		l.addLast(new Nokta(k, simdi + Math.round(iz.get("mcIzSuresi").getAsDouble() * 20)));
		String takim = Takimlar.takimi(p);
		if (takim != null) Takimlar.tozGoreli(p.level(), takim, 0xD0D8E0, 0xD0D8E0, 0.8F, k.x, k.y + 0.1, k.z, 3, 0.3, 0.02, 0.3);
	}

	/** Sağlamlık izinin üstündeki dost şampiyonlar (sahibi dahil değil) hareket hızı kazanır. */
	private static void izTick(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, ArrayDeque<Nokta>>> it = IZ.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, ArrayDeque<Nokta>> en = it.next();
			ServerPlayer sahip = server.getPlayerList().getPlayer(en.getKey());
			ArrayDeque<Nokta> l = en.getValue();
			long simdi = sahip == null ? 0 : sahip.level().getGameTime();
			while (!l.isEmpty() && (sahip == null || l.peekFirst().bitis() <= simdi)) l.pollFirst();
			if (l.isEmpty()) {
				it.remove();
				continue;
			}
			if (simdi % 5 != 0) continue;
			JsonObject iz = veri("saglamlik_karisimi") != null ? veri("saglamlik_karisimi").getAsJsonObject("iz") : null;
			if (iz == null) continue;
			double r2 = Math.pow(iz.get("mcIzYaricap").getAsDouble(), 2);
			String takim = Takimlar.takimi(sahip);
			for (ServerPlayer d : sahip.level().players()) {
				if (d == sahip || takim == null || !takim.equals(Takimlar.takimi(d)) || Hasar.statlar(d) == null || !d.isAlive()) continue;
				for (Nokta n : l) {
					if (n.konum().distanceToSqr(d.position()) <= r2) {
						Hasar.statlar(d).geciciEkle("hareket", "demirIzi", iz.get("hareket").getAsDouble(), 10, simdi);
						break;
					}
				}
			}
		}
	}

	/**
	 * Bir şampiyon hasar verdi ({@link EsyaPasifleri#hasarVerildi}): Büyücülük'ün gerçek hasarı, Gazap'ın iyileşmesi.
	 * @param proc ek hasar mı (Büyücülük kendi hasarından yeniden tetiklenmesin)
	 */
	public static void hasarVerildi(ServerPlayer kaynak, LivingEntity hedef, float kayip, Hasar.Tur tur, boolean proc) {
		Etkin e = ETKIN.get(kaynak.getUUID());
		if (e == null || kayip <= 0 || hedef == kaynak) return;
		JsonObject v = veri(e.id());
		if (v == null) return;
		boolean samp = EsyaPasifleri.sampiyon(hedef) && (hedef.isAlive() ? KitleKontrol.dusmanMi(kaynak, hedef) : !kaynak.isAlliedTo(hedef));
		boolean kule = hedef instanceof com.kuzencraft.sampiyonlar.champion.Yapi y && y.kuleMi() && !kaynak.isAlliedTo(hedef);
		long simdi = kaynak.level().getGameTime();
		if (v.has("gercekHasar") && !proc && (samp || kule) && hedef.isAlive()) {
			String k = kaynak.getUUID() + ">" + hedef.getUUID();
			Long son = BEKLEME.get(k);
			if (kule || son == null || simdi >= son) {
				if (samp) BEKLEME.put(k, simdi + Math.round(v.get("sampiyonBekleme").getAsDouble() * 20));
				Hasar.procHasar(kaynak, hedef, v.get("gercekHasar").getAsDouble(), Hasar.Tur.GERCEK);
			}
		}
		if (v.has("fizikselEmme") && tur == Hasar.Tur.FIZIKSEL && samp) {
			double lol = Hasar.lolOlcekli(hedef) ? kayip : kayip * Hasar.VANILLA_OLCEK;
			Destek.iyilestir(kaynak, (float) (lol * v.get("fizikselEmme").getAsDouble()), false);
		}
	}

	public static void sifirla() {
		ETKIN.clear();
		SON_ALIM.clear();
		BEKLEME.clear();
		IZ.clear();
	}

	static { MacDurumu.kaydet("Karisimlar", Karisimlar::sifirla); }
}
