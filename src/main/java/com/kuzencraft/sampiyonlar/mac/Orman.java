package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Orman (Faz 3E, LoL 26.01+): kamplar 0:55 / 1:07'de doğar, kampın bütün canavarları ölünce 2:15 (güçlendirmeler 5:00)
 * sonra yeniden doğar. Canavar seviyesi doğduğundaki şampiyon seviyesi ortalaması. Altın ve TP yalnızca öldürene.
 * Mavi Bekçi → Kavrayış Arması (mavi güç: yetenek hızı + mana yenilenmesi), Kızıl Dikenli → Kor Arması (kırmızı güç:
 * vuruşlar yakar ve yavaşlatır); 2 dk sürer, sahibini öldüren şampiyona geçer. Değerler {@code lol_degerleri.json → orman}.
 * <p><b>Draconic kamplar</b> (wiki Elemental Rift / Blue Sentinel): harita bir ejderha bölgesine dönünce Mavi Bekçi ve
 * Kızıl Dikenli kutsanır (yaşıyorsa hemen, sonra her doğuşta; bölgenin renginde parlar). Kutsanmış olan ölünce kampta
 * 60 sn'lik bir arma ruhu kalır: öldürenin takımından orman yavrusu sahibi bir şampiyon (öldüren değil) üstünden geçerse
 * aynı güçlendirmeyi alır (bir kişi). Baron 20:00'de doğunca yeni doğanlar artık kutsanmaz.
 */
public final class Orman {
	/** Haritadaki bir kamp. */
	public static final class Kamp {
		public final String tur;
		public Vec3 merkez;
		final List<OrmanCanavari> uyeler = new ArrayList<>();
		/** Doğma zamanı (oyun tick'i); -1 = canavarlar sahada. */
		int dogacak;

		Kamp(String tur, Vec3 merkez, int dogacak) {
			this.tur = tur;
			this.merkez = merkez;
			this.dogacak = dogacak;
		}

		public List<OrmanCanavari> uyeler() {
			return Collections.unmodifiableList(uyeler);
		}

		public int dogacak() {
			return dogacak;
		}
	}

	private record Yanma(UUID kaynak, LivingEntity hedef, double hasar, int zaman) {}

	/** Draconic arma ruhu: kampta kalan güçlendirme ({@code yalnizOrmanci}: yalnız orman yavrusu sahibi dost alır). */
	public record ArmaRuhu(Vec3 yer, String guc, String takim, UUID olduren, int bitis, boolean yalnizOrmanci) {
		public ArmaRuhu(Vec3 yer, String guc, String takim, UUID olduren, int bitis) {
			this(yer, guc, takim, olduren, bitis, true);
		}
	}

	private static final List<ArmaRuhu> RUHLAR = new ArrayList<>();

	public static List<ArmaRuhu> ruhlar() {
		return Collections.unmodifiableList(RUHLAR);
	}

	/** Yeni doğan Mavi Bekçi / Kızıl Dikenli kutsanır mı? (bölge var, Baron henüz doğmadı) */
	public static boolean draconicZamani() {
		return EjderBolgesi.element() != null && !Yengecler.boslukZamani();
	}

	/** Bölge türünün rengi (Draconic parıltısı). */
	static int draconicRengi(String element) {
		JsonObject t = LolVeri.epik().getAsJsonObject("ejder").getAsJsonObject("turler").getAsJsonObject(element);
		return t == null ? 0xFFFFFF : Integer.parseInt(t.get("renk").getAsString(), 16);
	}

	private static boolean kutsanir(OrmanCanavari c) {
		return veri().getAsJsonObject("turler").getAsJsonObject(c.tur()).has("guclendirme");
	}

	/** Harita dönüştü: yaşayan Mavi Bekçi ve Kızıl Dikenli hemen kutsanır. */
	static void draconicYap() {
		if (!draconicZamani()) return;
		for (Kamp k : KAMPLAR) for (OrmanCanavari c : k.uyeler) if (c.isAlive() && kutsanir(c)) c.draconic = EjderBolgesi.element();
	}

	private static final List<Kamp> KAMPLAR = new ArrayList<>();
	/** oyuncu → (güç adı → bitiş tick'i) */
	private static final Map<UUID, Map<String, Integer>> GUCLER = new HashMap<>();
	private static final List<Yanma> YANMALAR = new ArrayList<>();

	private Orman() {}

	private static JsonObject veri() {
		return LolVeri.orman();
	}

	public static List<Kamp> kamplar() {
		return Collections.unmodifiableList(KAMPLAR);
	}

	// --- Maç ------------------------------------------------------------------------------------------------

	public static void kur(MinecraftServer server) {
		sifirla(server);
		KampBilgisi.sifirla();
		ServerLevel level = VadiNoktalari.seviye(server);
		for (VadiNoktalari.KampNoktasi n : VadiNoktalari.get(server).kamplar()) {
			JsonObject k = veri().getAsJsonObject("kamplar").getAsJsonObject(n.tur);
			if (k == null) continue;
			double y = n.y != null ? n.y : VadiNoktalari.yukseklik(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(n.x), (int) Math.floor(n.z));
			KAMPLAR.add(new Kamp(n.tur, new Vec3(n.x, y, n.z), (int) Math.round(k.get("ilk").getAsDouble() * 20)));
		}
	}

	/**
	 * /vadi kamp: maç sürerken bir kampı yeni merkezine taşır. Canavarları sahadaysa kaldırılır ve 1 sn sonra yeni yerde
	 * yeniden doğar; henüz doğmadıysa doğma zamanı değişmez.
	 */
	public static void kampTasi(String tur, double eskiX, double eskiZ, Vec3 yeni) {
		for (Kamp k : KAMPLAR) {
			double dx = k.merkez.x - eskiX, dz = k.merkez.z - eskiZ;
			if (!k.tur.equals(tur) || dx * dx + dz * dz > 1) continue;
			k.merkez = yeni;
			boolean sahada = k.dogacak < 0;
			for (OrmanCanavari c : k.uyeler) c.discard();
			k.uyeler.clear();
			if (sahada) k.dogacak = Mac.oyunSuresi() + 20;
			return;
		}
	}

	public static void sifirla(MinecraftServer server) {
		for (Kamp k : KAMPLAR) for (OrmanCanavari c : k.uyeler) c.discard();
		KAMPLAR.clear();
		RUHLAR.clear();
		if (server != null) {
			// Kopya üzerinde: gucleriKaldir haritadan siler
			for (UUID u : new ArrayList<>(GUCLER.keySet())) {
				ServerPlayer p = server.getPlayerList().getPlayer(u);
				if (p != null) gucleriKaldir(p);
			}
		}
		GUCLER.clear();
		YANMALAR.clear();
	}

	public static void tick(MinecraftServer server, int oyunTick) {
		for (Kamp k : KAMPLAR) {
			if (k.dogacak >= 0 && oyunTick >= k.dogacak) {
				k.dogacak = -1;
				dogur(server, k);
			}
		}
		gucTick(server, oyunTick);
		ruhTick(server, oyunTick);
	}

	private static void ruhTick(MinecraftServer server, int oyunTick) {
		RUHLAR.removeIf(r -> r.bitis() <= oyunTick);
		if (RUHLAR.isEmpty()) return;
		ServerLevel level = VadiNoktalari.seviye(server);
		double al = LolVeri.blok(veri().getAsJsonObject("draconic").get("toplama").getAsDouble()) + 0.6;
		for (var it = RUHLAR.iterator(); it.hasNext();) {
			ArmaRuhu r = it.next();
			if (oyunTick % 5 == 0) {
				level.sendParticles(EjderBolgesi.renk(r.guc().equals("mavi") ? 0x60B0FF : 0xFF5040), r.yer().x, r.yer().y + 1, r.yer().z, 4, 0.2, 0.3, 0.2, 0);
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, r.yer().x, r.yer().y + 1.2, r.yer().z, 1, 0.1, 0.1, 0.1, 0);
			}
			for (ServerPlayer p : Mac.katilimcilar(server)) {
				String pTakim = takimBul(p);
				if (Mac.oluMu(p) || p.getUUID().equals(r.olduren()) || r.takim() == null || !r.takim().equals(pTakim)
						|| (r.yalnizOrmanci() && OrmanYavrusu.yavru(p) == null) || p.position().distanceTo(r.yer()) > al) continue;
				guclendir(p, r.guc());
				it.remove();
				break;
			}
		}
	}

	private static String takimBul(ServerPlayer p) {
		String t = com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(p);
		if (t != null) return t;
		Mac.Istatistik ist = Mac.istatistik(p);
		return ist == null ? null : ist.takim;
	}

	/** Testler için: kampta bir arma ruhu bırak. */
	public static void ruhBirak(Vec3 yer, String guc, ServerPlayer olduren) {
		ruhBirak(yer, guc, olduren, false);
	}

	/** Kampta bir arma ruhu bırak (@param yalnizOrmanci true: sadece yavrusu olanlar; false: tüm takım). */
	public static void ruhBirak(Vec3 yer, String guc, ServerPlayer olduren, boolean yalnizOrmanci) {
		RUHLAR.add(new ArmaRuhu(yer, guc, takimBul(olduren), olduren.getUUID(),
				Mac.oyunSuresi() + (int) Math.round(veri().getAsJsonObject("draconic").get("ruhSure").getAsDouble() * 20), yalnizOrmanci));
	}

	/**
	 * Güç kampı (Mavi Bekçi / Kızıl Dikenli) ölünce arma ruhu kuralı (wiki Red Brambleback, Crest of Cinders; V14.1'den beri):
	 * ruh <b>yalnız Draconic kampta</b> kalır (yavrunun evrimine bakılmaz; o kural V13.11'di). Öldüren yavru sahibiyse herhangi bir
	 * dost alır; değilse yalnız yavru sahibi dost alır. Öldürenin kendisi hiçbir durumda alamaz ({@link #ruhTick}).
	 * @return ruh bırakıldı mı
	 */
	public static boolean olumdeRuhBirak(Vec3 yer, String guc, ServerPlayer olduren, boolean draconic) {
		if (!draconic || takimBul(olduren) == null) return false;
		ruhBirak(yer, guc, olduren, OrmanYavrusu.yavru(olduren) == null);
		return true;
	}

	/** Şampiyonların ortalama seviyesi (yuvarlanmış; kimse yoksa 1). */
	static int ortalamaSeviye(MinecraftServer server) {
		int toplam = 0, n = 0;
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			PlayerState s = AbilityManager.durum(p);
			if (s == null || s.statlar == null) continue;
			toplam += s.statlar.seviye;
			n++;
		}
		return n == 0 ? 1 : Math.max(1, Math.round((float) toplam / n));
	}

	static void dogur(MinecraftServer server, Kamp k) {
		JsonArray uyeler = veri().getAsJsonObject("kamplar").getAsJsonObject(k.tur).getAsJsonArray("uyeler");
		int seviye = ortalamaSeviye(server);
		for (int i = 0; i < uyeler.size(); i++) {
			// İlk (büyük) canavar merkezde, küçükler etrafında
			double a = i * Math.PI * 2 / Math.max(1, uyeler.size() - 1);
			Vec3 yer = i == 0 ? k.merkez : k.merkez.add(Math.cos(a) * 2.5, 0, Math.sin(a) * 2.5);
			canavar(server, k, uyeler.get(i).getAsString(), yer, seviye);
		}
	}

	private static EntityType<OrmanCanavari> tip(String model) {
		return switch (model) {
			case "ravager" -> Sampiyonlar.ORMAN_RAVAGER;
			case "kurbaga" -> Sampiyonlar.ORMAN_KURBAGA;
			case "kurt" -> Sampiyonlar.ORMAN_KURT;
			case "tavuk" -> Sampiyonlar.ORMAN_TAVUK;
			case "kaya" -> Sampiyonlar.ORMAN_KAYA;
			default -> Sampiyonlar.ORMAN_GOLEM;
		};
	}

	static OrmanCanavari canavar(MinecraftServer server, Kamp k, String tur, Vec3 yer, int seviye) {
		ServerLevel level = VadiNoktalari.seviye(server);
		JsonObject t = veri().getAsJsonObject("turler").getAsJsonObject(tur);
		OrmanCanavari c = tip(t.get("model").getAsString()).create(level, EntitySpawnReason.EVENT);
		if (c == null) return null;
		Vec3 ev = guvenliYer(level, yer, k.merkez);
		c.snapTo(ev.x, ev.y, ev.z, level.getRandom().nextFloat() * 360, 0);
		c.kur(tur, k, ev, seviye);
		if (draconicZamani() && kutsanir(c)) c.draconic = EjderBolgesi.element();
		level.addFreshEntity(c);
		k.uyeler.add(c);
		return c;
	}

	/**
	 * Duvar ya da ağaç içine doğmasın: önce istenen nokta, olmazsa kamp merkezi; zemin yüksekliği aşağıdan yukarı aranır
	 * (altı dolu, iki bloğu boş ilk yer; tepedeki yaprak/çatı yerine kampın zemini).
	 */
	private static Vec3 guvenliYer(ServerLevel level, Vec3 yer, Vec3 merkez) {
		for (Vec3 aday : new Vec3[] {yer, merkez}) {
			double y = VadiNoktalari.guvenliY(level, aday.x, merkez.y - 4, aday.z);
			if (Math.abs(y - merkez.y) <= 3) return new Vec3(aday.x, y, aday.z);
		}
		return new Vec3(merkez.x, VadiNoktalari.guvenliY(level, merkez.x, merkez.y - 4, merkez.z), merkez.z);
	}

	/** Kamptan birine vuruldu: bütün kamp saldırgana döner (LoL'deki gibi kampça saldırı). */
	static void kampaSaldirildi(Kamp k, ServerPlayer p) {
		if (Mac.asama() != Mac.Asama.OYUN || !Mac.katilimciMi(p)) return;
		for (OrmanCanavari c : k.uyeler) if (c.isAlive()) c.saldirildi(p);
	}

	static void oldu(OrmanCanavari c, DamageSource kaynak) {
		Kamp k = c.kamp();
		if (k == null) return;
		k.uyeler.remove(c);
		MinecraftServer server = ((ServerLevel) c.level()).getServer();
		JsonObject t = veri().getAsJsonObject("turler").getAsJsonObject(c.tur());
		// Kaya bölünmesi: küçük kayalar aynı kampa katılır
		if (t.has("bolunme")) {
			for (Map.Entry<String, JsonElement> b : t.getAsJsonObject("bolunme").entrySet()) {
				for (int i = 0; i < b.getValue().getAsInt(); i++) {
					double a = i * Math.PI * 2 / b.getValue().getAsInt();
					OrmanCanavari kucuk = canavar(server, k, b.getKey(), c.position().add(Math.cos(a), 0, Math.sin(a)), c.seviye());
					if (kucuk != null && kaynak.getEntity() instanceof ServerPlayer p) kucuk.saldirildi(p);
				}
			}
		}
		boolean buyuk = false;
		for (var b : OrmanYavrusu.veri().getAsJsonArray("buyukler")) if (b.getAsString().equals(c.tur())) buyuk = true;
		ServerPlayer yavruSahibi = null;
		if (Mac.asama() == Mac.Asama.OYUN && kaynak.getEntity() instanceof ServerPlayer p && Mac.katilimciMi(p) && !Mac.oluMu(p)) {
			yavruSahibi = p;
			Dukkan.gvAltinVer(p, t.get("altin").getAsInt(), buyuk ? RolGorevi.ormanKampEkAltin(p) : 0, c);
			Mac.canavarCs(p, t);
			PlayerState ps = AbilityManager.durum(p);
			if (ps != null && ps.statlar != null) {
				int tp = (int) Math.round(OrmanCanavari.seviyeli(t, "tp", c.seviye())) + (buyuk ? RolGorevi.ormanKampEkTp(p) : 0);
				StatMotoru.tpVer(p, ps.statlar, tp);
			}
			if (t.has("guclendirme")) {
				guclendir(p, t.get("guclendirme").getAsString());
				olumdeRuhBirak(c.position(), t.get("guclendirme").getAsString(), p, c.draconic() != null); // Draconic: 60 sn arma ruhu
			}
		}
		if (k.uyeler.isEmpty()) {
			JsonObject kv = veri().getAsJsonObject("kamplar").getAsJsonObject(k.tur);
			k.dogacak = Mac.oyunSuresi() + (int) Math.round(kv.get("yeniden").getAsDouble() * 20);
			// Minimap: kampı temizleyen takım boşaldığını ve yeniden doğma zamanını bilir (sisten bağımsız)
			if (kaynak.getEntity() instanceof ServerPlayer p) KampBilgisi.temizlendi(k, com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(p));
		}
		// Orman yavrusu: büyük canavarda ödül, iyileşme, TP; kamp bitince Yosun kalkanı
		if (yavruSahibi != null) {
			OrmanYavrusu.canavarOldu(yavruSahibi, c.tur(), t.get("altin").getAsDouble(), buyuk, k.uyeler.isEmpty());
		}
	}

	// --- Güçlendirmeler ---------------------------------------------------------------------------------------

	private static int basamak(JsonObject g, int seviye) {
		return basamak(g, "basamaklar", seviye);
	}

	private static int basamak(JsonObject g, String alan, int seviye) {
		JsonArray b = g.getAsJsonArray(alan);
		int i = 0;
		for (int j = 0; j < b.size(); j++) if (seviye >= b.get(j).getAsInt()) i = j;
		return i;
	}

	private static int seviyesi(ServerPlayer p) {
		PlayerState ps = AbilityManager.durum(p);
		return ps == null || ps.statlar == null ? 1 : ps.statlar.seviye;
	}

	public static boolean gucuVar(ServerPlayer p, String guc) {
		Map<String, Integer> m = GUCLER.get(p.getUUID());
		return m != null && m.getOrDefault(guc, -1) > Mac.oyunSuresi();
	}

	public static int gucKalan(ServerPlayer p, String guc) {
		Map<String, Integer> m = GUCLER.get(p.getUUID());
		return m == null ? 0 : Math.max(0, m.getOrDefault(guc, 0) - Mac.oyunSuresi());
	}

	/** "mavi" ya da "kirmizi" güçlendirmesini ver (tam süre; varsa yenilenir). */
	public static void guclendir(ServerPlayer p, String guc) {
		JsonObject g = veri().getAsJsonObject(guc.equals("mavi") ? "maviGuc" : "kirmiziGuc");
		int sure = (int) Math.round(g.get("sure").getAsDouble() * 20);
		GUCLER.computeIfAbsent(p.getUUID(), u -> new HashMap<>()).put(guc, Mac.oyunSuresi() + sure);
		gucStatlari(p);
		p.sendSystemMessage(Component.translatable(guc.equals("mavi") ? "sampiyonlar.orman.mavi_guc" : "sampiyonlar.orman.kirmizi_guc").withStyle(guc.equals("mavi") ? ChatFormatting.AQUA : ChatFormatting.RED));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7F, 1.4F);
	}

	/** Mavi gücün yetenek hızını istatistiğe yaz (seviyeye göre). */
	private static void gucStatlari(ServerPlayer p) {
		PlayerState ps = AbilityManager.durum(p);
		if (ps == null || ps.statlar == null) return;
		double yh = 0;
		if (gucuVar(p, "mavi")) {
			JsonObject g = veri().getAsJsonObject("maviGuc");
			yh = g.getAsJsonArray("yetenekHizi").get(basamak(g, ps.statlar.seviye)).getAsDouble();
		}
		ps.statlar.kaliciAyarla("yetenekHizi", "mavi_guc", yh);
	}

	private static void gucleriKaldir(ServerPlayer p) {
		GUCLER.remove(p.getUUID());
		PlayerState ps = AbilityManager.durum(p);
		if (ps != null && ps.statlar != null) ps.statlar.kaliciAyarla("yetenekHizi", "mavi_guc", 0);
	}

	/** Şampiyon öldü: güçlendirmeleri öldüren şampiyona geçer (tam süreyle), yoksa kaybolur. */
	static void olum(ServerPlayer kurban, ServerPlayer olduren) {
		Map<String, Integer> m = GUCLER.get(kurban.getUUID());
		if (m == null) return;
		List<String> aktif = new ArrayList<>();
		for (Map.Entry<String, Integer> e : m.entrySet()) if (e.getValue() > Mac.oyunSuresi()) aktif.add(e.getKey());
		gucleriKaldir(kurban);
		if (olduren != null) for (String g : aktif) guclendir(olduren, g);
	}

	private static void gucTick(MinecraftServer server, int oyunTick) {
		// Mavi güç: 5 sn'de bir en yüksek mananın %5'i + 25; Kırmızı güç: savaş dışı 5 sn'de bir %0.5 / %1 / %3 azami can
		JsonObject mavi = veri().getAsJsonObject("maviGuc");
		JsonObject kirmizi = veri().getAsJsonObject("kirmiziGuc");
		int aralik = (int) Math.round(mavi.get("manaAraligi").getAsDouble() * 20);
		int kirmiziAralik = (int) Math.round(kirmizi.get("canYenilemeAralik").getAsDouble() * 20);
		int savasDisi = (int) Math.round(kirmizi.get("canYenilemeSavasDisi").getAsDouble() * 20);
		for (Iterator<Map.Entry<UUID, Map<String, Integer>>> it = GUCLER.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Map<String, Integer>> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null) {
				it.remove();
				continue;
			}
			boolean maviVar = e.getValue().getOrDefault("mavi", -1) > oyunTick;
			boolean kirmiziVar = e.getValue().getOrDefault("kirmizi", -1) > oyunTick;
			if (!maviVar && e.getValue().containsKey("mavi")) {
				e.getValue().remove("mavi");
				gucStatlari(p);
			}
			e.getValue().values().removeIf(b -> b <= oyunTick);
			if (maviVar && oyunTick % aralik == 0) {
				PlayerState ps = AbilityManager.durum(p);
				if (ps != null && ps.statlar != null && ps.statlar.maxMana() > 0) {
					Statlar st = ps.statlar;
					st.mana = Math.min(st.maxMana(), st.mana + st.maxMana() * mavi.get("manaYuzde").getAsDouble() + mavi.get("manaDuz").getAsDouble());
				}
			}
			if (kirmiziVar && oyunTick % kirmiziAralik == 0 && !Mac.oluMu(p) && p.isAlive()
					&& oyunTick - Epikler.sonSavasMinyonsuz(p) >= savasDisi && p.getHealth() < p.getMaxHealth()) {
				int sv = seviyesi(p);
				double oran = kirmizi.getAsJsonArray("canYenilemeOran").get(basamak(kirmizi, "canYenilemeBasamak", sv)).getAsDouble();
				// Can yenilenmesiyle aynı yol (StatMotoru): uçan iyileşme sayısı yazmaz; Ağır Yara ve iyileşme gücü heal
				// mixin'inde (LivingEntityHasarMixin) her iyileşmeye uygulanır (wiki Grievous Wounds: yenilenmeyi de azaltır)
				float miktar = (float) (p.getMaxHealth() * oran);
				com.kuzencraft.sampiyonlar.stat.SavasSayilari.yenilenme(() -> p.heal(miktar));
			}
			if (maviVar && oyunTick % 200 == 0) gucStatlari(p); // seviye atladıysa basamak güncellensin
		}
		// Kırmızı güç yanmaları
		for (Iterator<Yanma> it = YANMALAR.iterator(); it.hasNext();) {
			Yanma y = it.next();
			if (oyunTick < y.zaman()) continue;
			it.remove();
			ServerPlayer p = server.getPlayerList().getPlayer(y.kaynak());
			if (p != null && y.hedef().isAlive()) Hasar.procHasar(p, y.hedef(), y.hasar(), Hasar.Tur.GERCEK);
		}
	}

	/** Normal vuruş isabet etti (OtomatikSaldiri çağırır): kırmızı güç yakar ve yavaşlatır. */
	public static void isabet(ServerPlayer p, LivingEntity hedef) {
		if (hedef instanceof Yapi || !hedef.isAlive() || !gucuVar(p, "kirmizi")) return;
		JsonObject g = veri().getAsJsonObject("kirmiziGuc");
		int sv = seviyesi(p);
		double toplam = LolVeri.seviyeArasi(g.getAsJsonArray("yanma").get(0).getAsDouble(), g.getAsJsonArray("yanma").get(1).getAsDouble(), sv);
		int vurus = g.get("yanmaVurus").getAsInt();
		// Aynı hedefteki eski yanma yenilenir
		YANMALAR.removeIf(y -> y.hedef() == hedef && y.kaynak().equals(p.getUUID()));
		Hasar.procHasar(p, hedef, toplam, Hasar.Tur.GERCEK);
		for (int i = 1; i < vurus; i++) YANMALAR.add(new Yanma(p.getUUID(), hedef, toplam, Mac.oyunSuresi() + i * 20));
		PlayerState ps = AbilityManager.durum(p);
		boolean yakin = ps != null && ps.statlar != null && ps.statlar.yakin();
		double oran = g.getAsJsonArray(yakin ? "yavaslatmaYakin" : "yavaslatmaUzak").get(basamak(g, sv)).getAsDouble();
		KitleKontrol.yavaslat(hedef, (int) Math.round(g.get("yavasSure").getAsDouble() * 20), oran);
	}

	static { MacDurumu.kaydet("Orman", MacDurumu.DUNYA, null, b -> sifirla(b.server()), b -> sifirla(null)); } // sıfırlama defteri: + KampBilgisi; durunca birimlere dokunmaz (eski Mac.init zinciri gibi)
}
