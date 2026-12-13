package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;

/**
 * Bot şampiyonlar: az kişiyle oynarken boş kalan takım yerlerini doldurur ({@code /vadi bot ...}).
 * <p>
 * Bot bir {@link Bot} ({@code FakePlayer}) ve sunucunun oyuncu listesine eklenir: maç ({@link Mac}) onu katılımcı sayar
 * (seçim, istatistik, ölüm/doğma, skor, TP, altın), Tab listesinde ve minimapte görünür, sis onu görüş kaynağı ve
 * gizlenebilir birim sayar. İstemcisi olmadığı için gönderilen paketler yutulur. Sunucu kapanırken ya da
 * {@code /vadi bot temizle} ile listeden ve dünyadan çıkarılır (diske kaydedilmez).
 * <p>
 * Ayarlar (zorluk, şampiyon türleri; eşya dizilimi mac/Oneriler) {@code data/sampiyonlar/botlar.json}'da.
 */
public final class Botlar {
	private Botlar() {}

	/** Takım başına en fazla oyuncu (LoL 5v5). */
	public static final int TAKIM_BOYU = 5;
	/**
	 * Rol sırası: takıma ilk eklenen bot ortaya, sonra üste, alta... (az bot varsa koridorlar dolsun). Beş rol beş kişi:
	 * üst 1, orman 1, orta 1, alt koridorda 2 (nişancı + destek).
	 */
	static final String[] ROL_SIRASI = {"orta", "ust", "alt", "destek", "orman"};
	/**
	 * ARAM'ın rol sırası (Ar-Ge 26): orman yok (kamp yok, Çarpma seçilemez). Rol ARAM'da koridor belirlemez (herkes orta,
	 * {@link BotHareket#rolKoridoru}); botun eşya dizilimini ve savaş tarzını seçer. Beşinci kişi ortayı ikinci kez alır.
	 */
	static final String[] ARAM_ROL_SIRASI = {"orta", "ust", "alt", "destek"};

	/** Rol dağıtımı ARAM kuralıyla mı: beklemede seçili mod (bir sonraki maç), maçta (seçim dahil) etkin mod. */
	public static boolean aramRolleri() {
		return AramBuyuleri.secimModu() == MacModu.ARAM;
	}

	/** Bu modda verilebilen roller, veriliş sırasıyla (ARAM'da orman yok). */
	public static String[] rolSirasi() {
		return aramRolleri() ? ARAM_ROL_SIRASI : ROL_SIRASI;
	}

	/** Rol bu modda verilebilir mi? (ARAM'da orman verilmez.) */
	public static boolean rolGecerli(String rol) {
		for (String r : rolSirasi()) if (r.equals(rol)) return true;
		return false;
	}

	private static final Map<UUID, Bot> BOTLAR = new LinkedHashMap<>();
	/** Bu sunucu oturumunda eklenmiş bütün botlar (temizlenenler de): maç kaydında kalan bot "kopuk oyuncu" sayılmasın. */
	private static final java.util.Set<UUID> BILINEN = new java.util.HashSet<>();
	private static JsonObject veri;

	/** Ölçüm: botların yapay zekâsına harcanan süre (ns) ve tick sayısı (BotTest performans raporu). */
	public static long zekaNs;
	public static int zekaTick;
	/** Bu tick'te kalan yol bulma hakkı (10 bot aynı tick'te yol aramasın). */
	static int yolButcesi;

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Botlar::tick);
		MacDurumu.kaydet("Botlar", MacDurumu.DUNYA, null, null, b -> temizle(b.server())); // sunucu durunca botlar kalkar
		BotTakas.init();
		Teslim.botMu = Botlar::botUuidMu; // botlar oy vermez, kopuk sayılmaz (temizlense de)
		// Maç dışında (ya da maçın istatistiğinde olmayan) bot ölmez: üssünde canı dolar. Maçtaki ölüm Mac'te işlenir
		// (izleyici olur, süre dolunca doğar); orada bu dinleyici karışmaz ki öldürme/asist sayılsın.
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, kaynak, miktar) -> {
			if (!(e instanceof Bot b)) return true;
			if (Mac.asama() == Mac.Asama.OYUN && Mac.istatistik(b) != null && Mac.katilimciMi(b)) return true;
			b.setHealth(b.getMaxHealth());
			usseKoy(b);
			return false;
		});
	}

	// --- Sorgular ------------------------------------------------------------------------------------------

	public static List<Bot> hepsi() {
		return new ArrayList<>(BOTLAR.values());
	}

	public static boolean botMu(Entity e) {
		return e instanceof Bot;
	}

	/** Bu UUID bot mu (şu an ya da bu oturumda temizlenmiş)? {@link Teslim#botMu}. */
	public static boolean botUuidMu(UUID u) {
		return BOTLAR.containsKey(u) || BILINEN.contains(u);
	}

	/** Testler: botlar.json. */
	public static JsonObject veriTest() {
		return veri();
	}

	/** {@code data/sampiyonlar/botlar.json} (bir kez okunur). */
	static JsonObject veri() {
		if (veri == null) {
			try (InputStream in = Botlar.class.getResourceAsStream("/data/sampiyonlar/botlar.json")) {
				if (in == null) throw new IllegalStateException("botlar.json bulunamadı");
				veri = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			} catch (java.io.IOException ex) {
				throw new IllegalStateException(ex);
			}
		}
		return veri;
	}

	/**
	 * Şampiyonun bot türü (eşya dizilimi ve savaş tarzı için; rol havuzu {@link Champion#roller()}): json "turler" ya da
	 * rol metninin ilk sözcüğü.
	 */
	public static String tur(Champion c) {
		JsonObject t = veri().getAsJsonObject("turler");
		if (t.has(c.id())) return t.get(c.id()).getAsString();
		String r = c.rol();
		if (r.startsWith("Nişancı")) return "nisanci";
		if (r.startsWith("Büyücü")) return "buyucu";
		if (r.startsWith("Tank")) return "tank";
		if (r.startsWith("Destek")) return "destek";
		return "dovuscu";
	}

	/** Testler: botun seçili şampiyonu rolüne uygun mu (ya da komutla istenen şampiyon mu)? */
	public static boolean rolUyumlu(Bot b) {
		String id = b.getAttached(Sampiyonlar.SECILI_SAMPIYON);
		Champion c = id == null ? null : ChampionRegistry.get(id);
		return c != null && (id.equals(b.zeka.tercih) || rolUyar(c, b.zeka.rol));
	}

	/** Şampiyon bu rolde oynanır mı: LoL pozisyonları ({@link Champion#roller()}). */
	public static boolean rolUyar(Champion c, String rol) {
		return c.roller().contains(rol);
	}

	/**
	 * Yedek: json'da {@code "roller"} olmayan şampiyonun rolleri, türünden ({@link #tur}; {@code botlar.json → roller}).
	 * Türü listesinin başında olan roller önce (ana rol).
	 */
	public static List<String> turRolleri(Champion c) {
		String t = tur(c);
		List<String> bas = new ArrayList<>(), son = new ArrayList<>();
		for (Roller.Rol r : Roller.HEPSI) {
			List<String> turler = rolTurleri(r.id());
			if (turler.isEmpty() || !turler.contains(t)) continue;
			(turler.getFirst().equals(t) ? bas : son).add(r.id());
		}
		bas.addAll(son);
		return bas;
	}

	/** Bu role uygun bot türleri (öncelik sırasıyla; yalnız {@link #turRolleri} yedeği). */
	static List<String> rolTurleri(String rol) {
		List<String> l = new ArrayList<>();
		JsonObject r = veri().getAsJsonObject("roller");
		if (r.has(rol)) for (JsonElement e : r.getAsJsonArray(rol)) l.add(e.getAsString());
		return l;
	}

	// --- Ekle / kaldır -------------------------------------------------------------------------------------

	/**
	 * Takıma bot ekler (maç beklerken). @param sampiyon şampiyon kimliği (null = role göre rastgele; seçimde de korunur)
	 * @return hata kodu ({@link Ceviri#kod}) ya da null
	 */
	public static String ekle(MinecraftServer sv, String takim, String sampiyon, BotZeka.Zorluk zorluk) {
		String hata = Mac.takimKontrol();
		if (hata != null) return hata;
		VadiNoktalari n = VadiNoktalari.get(sv);
		if (!n.hazir()) return Ceviri.kod("sampiyonlar.mac.us_yok");
		Champion c = null;
		if (sampiyon != null) {
			c = ChampionRegistry.get(sampiyon);
			if (c == null) return Ceviri.kod("sampiyonlar.bot.bilinmeyen_sampiyon", sampiyon);
		}
		List<ServerPlayer> takimdakiler = takimdakiler(sv, takim);
		if (takimdakiler.size() >= TAKIM_BOYU) return Ceviri.kod("sampiyonlar.bot.takim_dolu");
		String rol = bosRol(takimdakiler);
		if (c == null) c = rastgeleSampiyon(takim, takimdakiler, rol, Set.of());

		ServerLevel level = VadiNoktalari.seviye(sv);
		String ad = yeniAd(sv, takim);
		UUID uuid = UUID.nameUUIDFromBytes(("sampiyonlar-bot:" + ad).getBytes(StandardCharsets.UTF_8));
		Bot b = new Bot(level, new GameProfile(uuid, ad), zorluk, sampiyon);
		b.zeka.rol = rol;
		VadiNoktalari.Us us = n.us(takim);
		double a = BOTLAR.size() * 1.3;
		double x = us.x + Math.cos(a) * 1.5, z = us.z + Math.sin(a) * 1.5;
		b.snapTo(x, VadiNoktalari.oyuncuY(level, x, us.y, z), z, us.yaw, 0);
		// İstemciler önce oyuncu bilgisini almalı (Tab satırı, model), sonra varlığı: sıra gerçek girişteki gibi
		var liste = sv.getPlayerList();
		liste.broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(b)));
		liste.getPlayers().add(b);
		liste.getPlayersByUUID().put(uuid, b);
		level.addNewPlayer(b);
		BOTLAR.put(uuid, b);
		BILINEN.add(uuid);
		b.setGameMode(GameType.ADVENTURE);
		Takimlar.katil(b, takim);
		Roller.sec(b, rol);
		AbilityManager.sampiyonSec(b, c);
		buyuAta(b, c, rol);
		boolean mavi = Takimlar.MAVI.equals(takim);
		sv.getPlayerList().broadcastSystemMessage(Component.translatable("sampiyonlar.bot.eklendi", ad, Ceviri.sampiyonAdi(c),
				Component.translatable("sampiyonlar.rol." + rol), Component.translatable("sampiyonlar.bot.zorluk." + zorluk.id))
				.withStyle(mavi ? ChatFormatting.BLUE : ChatFormatting.RED), false);
		return null;
	}

	/** İki takımı da {@link #TAKIM_BOYU} kişiye botla tamamlar. @return eklenen bot sayısı (hata varsa -1 ve mesaj) */
	public static int doldur(MinecraftServer sv, BotZeka.Zorluk zorluk, List<String> hatalar) {
		int eklenen = 0;
		for (String takim : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			while (takimdakiler(sv, takim).size() < TAKIM_BOYU) {
				String hata = ekle(sv, takim, null, zorluk);
				if (hata != null) {
					hatalar.add(hata);
					return eklenen;
				}
				eklenen++;
			}
		}
		return eklenen;
	}

	/** Bütün botları oyundan çıkarır. @return çıkarılan sayısı */
	public static int temizle(MinecraftServer sv) {
		int n = 0;
		for (Bot b : hepsi()) {
			kaldir(sv, b);
			n++;
		}
		return n;
	}

	/** Tek bir botu çıkarır (testler). */
	public static void temizleBir(MinecraftServer sv, Bot b) {
		kaldir(sv, b);
	}

	static void kaldir(MinecraftServer sv, Bot b) {
		BOTLAR.remove(b.getUUID());
		AbilityManager.sampiyonSec(b, null); // yoldaş, alan, kalıcı stat ayarları temizlensin (Champion.birakildi)
		GeriCagir.iptal(b, "bot");
		Takimlar.katil(b, null);
		b.level().removePlayerImmediately(b, Entity.RemovalReason.DISCARDED);
		var liste = sv.getPlayerList();
		liste.getPlayers().remove(b);
		liste.getPlayersByUUID().remove(b.getUUID());
		liste.broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(b.getUUID())));
		AbilityManager.durumuAt(b.getUUID());
	}

	private static void usseKoy(Bot b) {
		VadiNoktalari n = VadiNoktalari.get(b.level().getServer());
		String takim = Takimlar.takimi(b);
		if (!n.hazir() || takim == null) return;
		Mac.usseIsinla(b);
	}

	// --- Yardımcılar ---------------------------------------------------------------------------------------

	static List<ServerPlayer> takimdakiler(MinecraftServer sv, String takim) {
		List<ServerPlayer> l = new ArrayList<>();
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) if (takim.equals(Takimlar.takimi(p))) l.add(p);
		return l;
	}

	/** Takımda kimsenin almadığı ilk rol ({@link #rolSirasi}: ARAM'da orman yok); hepsi alınmışsa orta. */
	static String bosRol(List<ServerPlayer> takimdakiler) {
		Set<String> alinan = new HashSet<>();
		for (ServerPlayer p : takimdakiler) alinan.add(p instanceof Bot b ? b.zeka.rol : Roller.rol(p));
		for (String r : rolSirasi()) if (!alinan.contains(r)) return r;
		return "orta";
	}

	/**
	 * Takımın rollerini dağıtır: önce gerçek oyuncuların seçtiği roller, sonra botlar. Rolü başkasıyla çakışmayan bot
	 * rolünü korur; çakışan bot sıradaki boş role ({@link #rolSirasi}) geçer. Maçta (OYUN) çağrılmaz: roller kilitli.
	 * ARAM'da (Ar-Ge 26) orman verilmez: ormandaki insan ilk boş role, ormandaki bot boş role (yoksa ortaya) geçer; ARAM
	 * seçiminde hiç çağrılmaz (şampiyon kartlardan gelir, rol değişimi şampiyonu değiştirmesin).
	 * @return rolü değişen bot sayısı
	 */
	public static int rolleriDagit(MinecraftServer sv, String takim) {
		if (Mac.asama() == Mac.Asama.OYUN) return 0;
		boolean aram = aramRolleri();
		if (aram && Mac.asama() != Mac.Asama.BEKLEME) return 0;
		List<ServerPlayer> l = takimdakiler(sv, takim);
		Set<String> alinan = new HashSet<>();
		List<ServerPlayer> ormandaInsan = new ArrayList<>();
		for (ServerPlayer p : l) {
			if (p instanceof Bot) continue;
			String r = Roller.rol(p);
			if (aram && !r.isEmpty() && !rolGecerli(r)) ormandaInsan.add(p);
			else if (!r.isEmpty()) alinan.add(r);
		}
		for (ServerPlayer p : ormandaInsan) {
			String yeni = "orta";
			for (String r : rolSirasi()) {
				if (!alinan.contains(r)) {
					yeni = r;
					break;
				}
			}
			alinan.add(yeni);
			Roller.sec(p, yeni);
		}
		List<Bot> tasinacak = new ArrayList<>();
		for (ServerPlayer p : l) {
			if (!(p instanceof Bot b)) continue;
			if (rolGecerli(b.zeka.rol) && alinan.add(b.zeka.rol)) continue; // rolü boştu, korur
			tasinacak.add(b);
		}
		int n = 0;
		for (Bot b : tasinacak) {
			String yeni = null;
			for (String r : rolSirasi()) {
				if (!alinan.contains(r)) {
					yeni = r;
					break;
				}
			}
			if (yeni == null && !rolGecerli(b.zeka.rol)) yeni = "orta"; // ARAM'da 5. kişi: orman yerine ikinci orta
			if (yeni == null) continue; // ARAM'da ikinci orta / takım 5'ten kalabalık: rol aynı kalır
			alinan.add(yeni);
			rolDegistir(sv, b, yeni);
			n++;
		}
		return n;
	}

	/** Botun rolünü değiştirir; seçili şampiyonu yeni role uymuyorsa (ve kilitlemediyse) uygun birine geçer. */
	private static void rolDegistir(MinecraftServer sv, Bot b, String rol) {
		b.zeka.rol = rol;
		Roller.sec(b, rol);
		String id = b.getAttached(Sampiyonlar.SECILI_SAMPIYON);
		Champion c = id == null ? null : ChampionRegistry.get(id);
		buyuAta(b, c, rol);
		if (b.zeka.tercih != null || c != null && rolUyar(c, rol)) return;
		Mac.Istatistik s = Mac.istatistik(b);
		if (s != null && s.kilitli) return;
		if (Mac.asama() == Mac.Asama.BEKLEME) {
			String takim = Takimlar.takimi(b);
			List<ServerPlayer> digerleri = takimdakiler(sv, takim);
			digerleri.remove(b);
			Champion yeni = rastgeleSampiyon(takim, digerleri, rol, Set.of());
			AbilityManager.sampiyonSec(b, yeni);
			buyuAta(b, yeni, rol);
		}
	}

	/** Testler: ARAM maçında bot bu eşyayı almaz mı ({@code botlar.json → aram.alinmazTurler}; klasikte hep false)? */
	public static boolean aramdaAlinmaz(String esya) {
		return BotAram.alinmaz(esya);
	}

	/** Botun sihirdar büyü çifti: {@code botlar.json → buyuSecimi} (şampiyon özel, yoksa rol; geçersizse yedek). Maç dışında çağrılır. */
	public static String[] buyuCifti(String sampiyon, String rol) {
		JsonObject v = veri().getAsJsonObject("buyuSecimi");
		JsonArray a = null;
		// ARAM (Ar-Ge 26 §6): Sıçrama + Tuttur; geçersizse aşağıdaki kural (o da moda göre süzer)
		if (aramRolleri() && v.has("aram")) {
			JsonObject ar = v.getAsJsonObject("aram");
			a = ar.has(rol) ? ar.getAsJsonArray(rol) : ar.has("hepsi") ? ar.getAsJsonArray("hepsi") : null;
			if (gecerliCift(a)) return new String[] {a.get(0).getAsString(), a.get(1).getAsString()};
			a = null;
		}
		if (sampiyon != null && v.getAsJsonObject("sampiyon").has(sampiyon)) {
			JsonObject o = v.getAsJsonObject("sampiyon").getAsJsonObject(sampiyon);
			a = o.has(rol) ? o.getAsJsonArray(rol) : o.has("hepsi") ? o.getAsJsonArray("hepsi") : null;
		}
		if (!gecerliCift(a)) a = v.getAsJsonObject("rol").has(rol) ? v.getAsJsonObject("rol").getAsJsonArray(rol) : null;
		if (!gecerliCift(a)) return null;
		return new String[] {a.get(0).getAsString(), a.get(1).getAsString()};
	}

	private static boolean gecerliCift(JsonArray a) {
		if (a == null || a.size() != 2 || a.get(0).getAsString().equals(a.get(1).getAsString())) return false;
		return com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.secilebilir(a.get(0).getAsString())
				&& com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.secilebilir(a.get(1).getAsString());
	}

	static void buyuAta(Bot b, Champion c, String rol) {
		if (Mac.asama() == Mac.Asama.OYUN) return;
		String[] k = buyuCifti(c == null ? null : c.id(), rol);
		if (k == null) return;
		b.setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, k[0] + "," + k[1]);
		com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.gonder(b);
	}

	/**
	 * Role uygun, takımda alınmamış ve yasaklı olmayan rastgele şampiyon (uygun yoksa herhangi bir boş şampiyon).
	 * Havuz = {@link Champion#roller()} içinde bu rol olanlar; ana rolü bu rol olan {@code secim.anaRol}, diğerleri
	 * {@code secim.yanRol} ağırlıkla; aynı takım + rolde botların son maçlarda oynadığı şampiyonlar
	 * ({@link #GECMIS}) {@code secim.gecmisCarpan} ile seyrekleşir (her maç aynı şampiyonlar gelmesin).
	 * @param takim takım (geçmiş için; null olabilir)
	 * @param haric ayrıca alınmayacaklar (yasaklılar)
	 */
	public static Champion rastgeleSampiyon(String takim, List<ServerPlayer> takimdakiler, String rol, Set<String> haric) {
		Set<String> alinan = new HashSet<>(haric);
		for (ServerPlayer p : takimdakiler) {
			String id = p.getAttached(Sampiyonlar.SECILI_SAMPIYON);
			if (id != null) alinan.add(id);
			if (p instanceof Bot b && b.zeka.tercih != null) alinan.add(b.zeka.tercih);
			// İnsanın seçim ekranındaki ön seçimi (kilitlemedi ama takım arkadaşları görüyor): bot onu kapmasın (F32)
			Mac.Istatistik s = p instanceof Bot ? null : Mac.istatistik(p);
			if (s != null && s.onSecim != null && !s.onSecim.isEmpty()) alinan.add(s.onSecim);
		}
		List<Champion> uygun = new ArrayList<>(), bos = new ArrayList<>();
		for (Champion c : ChampionRegistry.all()) {
			if (alinan.contains(c.id())) continue;
			bos.add(c);
			if (rolUyar(c, rol)) uygun.add(c);
		}
		if (uygun.isEmpty()) {
			List<Champion> l = !bos.isEmpty() ? bos : new ArrayList<>(ChampionRegistry.all());
			return l.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(l.size()));
		}
		double[] agirlik = new double[uygun.size()];
		double toplam = 0;
		for (int i = 0; i < uygun.size(); i++) {
			agirlik[i] = agirlik(uygun.get(i), takim, rol);
			toplam += agirlik[i];
		}
		double r = java.util.concurrent.ThreadLocalRandom.current().nextDouble() * toplam;
		for (int i = 0; i < uygun.size(); i++) {
			r -= agirlik[i];
			if (r < 0) return uygun.get(i);
		}
		return uygun.getLast();
	}

	/** Rastgele seçimdeki ağırlık ({@code botlar.json → secim}). */
	public static double agirlik(Champion c, String takim, String rol) {
		JsonObject s = veri().getAsJsonObject("secim");
		List<String> r = c.roller();
		double a = !r.isEmpty() && r.getFirst().equals(rol) ? s.get("anaRol").getAsDouble() : s.get("yanRol").getAsDouble();
		java.util.ArrayDeque<String> g = GECMIS.get(gecmisAnahtari(takim, rol));
		if (g != null && g.contains(c.id())) a *= s.get("gecmisCarpan").getAsDouble();
		return a;
	}

	/**
	 * Botların son maçlarda oynadığı şampiyonlar: "takım/rol" → en yeni sonda, en çok {@code secim.gecmis}. Botlar maç
	 * sonunda silinir; bu kayıt sunucu açık kaldıkça durur (maç başında yazılır, yalnız sunucu duruşunda silinir).
	 */
	private static final Map<String, java.util.ArrayDeque<String>> GECMIS = new java.util.HashMap<>();

	private static String gecmisAnahtari(String takim, String rol) {
		return (takim == null ? "" : takim) + "/" + rol;
	}

	/** Maç başı (ve testler): bu takım + rolde bot bu şampiyonu oynadı. */
	public static void gecmiseYaz(String takim, String rol, String sampiyon) {
		if (rol == null || rol.isEmpty() || sampiyon == null) return;
		java.util.ArrayDeque<String> g = GECMIS.computeIfAbsent(gecmisAnahtari(takim, rol), k -> new java.util.ArrayDeque<>());
		g.remove(sampiyon);
		g.addLast(sampiyon);
		int sinir = Math.max(0, veri().getAsJsonObject("secim").get("gecmis").getAsInt());
		while (g.size() > sinir) g.removeFirst();
	}

	/** Testler: geçmişi siler. */
	public static void gecmisiSil() {
		GECMIS.clear();
	}

	private static void macBasiGecmis(MacDurumu.Baglam bg) {
		for (ServerPlayer p : bg.oyuncular()) {
			if (p instanceof Bot b) gecmiseYaz(Takimlar.takimi(b), b.zeka.rol, b.getAttached(Sampiyonlar.SECILI_SAMPIYON));
		}
	}

	private static String yeniAd(MinecraftServer sv, String takim) {
		String on = Takimlar.MAVI.equals(takim) ? "BotMavi" : "BotKirmizi";
		for (int i = 1; ; i++) {
			String ad = on + i;
			if (sv.getPlayerList().getPlayerByName(ad) == null) return ad;
		}
	}

	// --- Tick ----------------------------------------------------------------------------------------------

	private static void tick(MinecraftServer sv) {
		if (BOTLAR.isEmpty()) return;
		// Maç dışında (bekleme, seçim) roller her saniye yeniden dağıtılır: oyuncu rolünü değiştirdiyse botlar boşalan role geçer
		if (Mac.asama() != Mac.Asama.OYUN && sv.getTickCount() % 20 == 0) {
			rolleriDagit(sv, Takimlar.MAVI);
			rolleriDagit(sv, Takimlar.KIRMIZI);
		}
		long t0 = System.nanoTime();
		yolButcesi = 3;
		for (Bot b : hepsi()) {
			if (b.isRemoved()) {
				BOTLAR.remove(b.getUUID());
				continue;
			}
			try {
				b.zeka.tick();
			} catch (RuntimeException ex) {
				// Bir botun hatası sunucuyu durdurmasın; bot o tick'te boş durur
				Sampiyonlar.LOGGER.warn("Bot {} zekâ hatası", b.getScoreboardName(), ex);
				b.zeka.dur();
			}
		}
		zekaNs += System.nanoTime() - t0;
		zekaTick++;
		bosMacKontrol(sv);
	}

	/** Maçın insan oyuncularının hiçbirinin çevrimiçi olmadığı süre (tick; botlu maç sahipsiz sürüp gitmesin, B9). */
	private static int bosSure;
	/** Testler: {@code bosMac.dakika} yerine bu kadar tick (0 = json). */
	public static int bosMacTickTest;

	/** Testler: maçın sahipsiz geçen süresi (tick). */
	public static int bosSure() {
		return bosSure;
	}

	/**
	 * Botlu maç sahipsiz mi: kadrosundaki insanlardan çevrimiçi olan yok. Lobide (ya da başka dünyada) duran maç dışı bir
	 * oyuncu maçı ayakta tutmaz (eskiden "sunucuda hiç insan yok" aranıyordu: tek bir maç dışı oyuncu yüzünden maç sonsuza
	 * sürüyordu). Kadrosunda hiç insan olmayan maç (bilerek kurulmuş bot maçı; izlenir, ölçülür) eski ölçütle değerlendirilir:
	 * sunucuda hiç insan kalmadıysa sahipsizdir.
	 */
	public static boolean macSahipsiz(MinecraftServer sv) {
		boolean kadrodaInsan = false;
		for (UUID u : Mac.kayitlar().keySet()) {
			if (botUuidMu(u)) continue;
			kadrodaInsan = true;
			if (sv.getPlayerList().getPlayer(u) != null) return false;
		}
		if (kadrodaInsan) return true;
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) if (!(p instanceof Bot)) return false;
		return true;
	}

	/** Botlu maç {@code bosMac.dakika} boyunca sahipsiz kalırsa ({@link #macSahipsiz}) iptal edilir. */
	private static void bosMacKontrol(MinecraftServer sv) {
		double sinir = bosMacTickTest > 0 ? bosMacTickTest : veri().getAsJsonObject("bosMac").get("dakika").getAsDouble() * 1200;
		if (sinir <= 0 || Mac.asama() == Mac.Asama.BEKLEME || Mac.asama() == Mac.Asama.BITTI || !macSahipsiz(sv)) {
			bosSure = 0;
			return;
		}
		if (++bosSure >= sinir) {
			bosSure = 0;
			Sampiyonlar.LOGGER.info("Maçın oyuncularından çevrimiçi kimse kalmadı: botlu maç iptal edildi");
			Mac.iptal(sv);
		}
	}

	static { MacDurumu.kanca("Botlar.bosMacTickTest", () -> bosMacTickTest = 0); } // sıfırlama defteri (test kancası)

	// --- Komut ---------------------------------------------------------------------------------------------

	/** {@code /vadi bot ...} (VadiKomutu'na eklenir). */
	public static LiteralArgumentBuilder<CommandSourceStack> komut() {
		return Commands.literal("bot").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("ekle")
						.then(takimDali(Takimlar.MAVI))
						.then(takimDali(Takimlar.KIRMIZI)))
				.then(Commands.literal("doldur")
						.executes(ctx -> doldurKomutu(ctx, BotZeka.Zorluk.ORTA))
						.then(Commands.literal("kolay").executes(ctx -> doldurKomutu(ctx, BotZeka.Zorluk.KOLAY)))
						.then(Commands.literal("orta").executes(ctx -> doldurKomutu(ctx, BotZeka.Zorluk.ORTA)))
						.then(Commands.literal("zor").executes(ctx -> doldurKomutu(ctx, BotZeka.Zorluk.ZOR))))
				.then(Commands.literal("temizle").executes(ctx -> {
					int n = temizle(ctx.getSource().getServer());
					ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.bot.temizlendi", n), true);
					return n;
				}))
				.then(Commands.literal("liste").executes(ctx -> {
					var m = Component.translatable("sampiyonlar.bot.liste", BOTLAR.size());
					for (Bot b : hepsi()) {
						String id = b.getAttached(Sampiyonlar.SECILI_SAMPIYON);
						m.append(Component.literal("\n  " + b.getScoreboardName() + " · ")).append(id == null ? Component.literal("-") : Ceviri.sampiyonAdi(id))
								.append(" · ").append(Component.translatable("sampiyonlar.rol." + b.zeka.rol))
								.append(" · ").append(Component.translatable("sampiyonlar.bot.zorluk." + b.zeka.zorluk.id));
					}
					ctx.getSource().sendSuccess(() -> m, false);
					return BOTLAR.size();
				}));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> takimDali(String takim) {
		return Commands.literal(takim)
				.executes(ctx -> ekleKomutu(ctx, takim, null, BotZeka.Zorluk.ORTA))
				.then(Commands.argument("sampiyon", StringArgumentType.word())
						.suggests((ctx, b) -> {
							List<String> l = new ArrayList<>();
							l.add("rastgele");
							l.add("random");
							for (Champion c : ChampionRegistry.all()) l.add(c.id());
							return SharedSuggestionProvider.suggest(l, b);
						})
						.executes(ctx -> ekleKomutu(ctx, takim, sampiyonArg(ctx), BotZeka.Zorluk.ORTA))
						.then(Commands.literal("kolay").executes(ctx -> ekleKomutu(ctx, takim, sampiyonArg(ctx), BotZeka.Zorluk.KOLAY)))
						.then(Commands.literal("orta").executes(ctx -> ekleKomutu(ctx, takim, sampiyonArg(ctx), BotZeka.Zorluk.ORTA)))
						.then(Commands.literal("zor").executes(ctx -> ekleKomutu(ctx, takim, sampiyonArg(ctx), BotZeka.Zorluk.ZOR))));
	}

	private static String sampiyonArg(CommandContext<CommandSourceStack> ctx) {
		String s = StringArgumentType.getString(ctx, "sampiyon");
		return "rastgele".equals(s) || "random".equals(s) ? null : s;
	}

	private static int ekleKomutu(CommandContext<CommandSourceStack> ctx, String takim, String sampiyon, BotZeka.Zorluk z) {
		String hata = ekle(ctx.getSource().getServer(), takim, sampiyon, z);
		if (hata != null) {
			ctx.getSource().sendFailure(Ceviri.coz(hata));
			return 0;
		}
		return 1;
	}

	private static int doldurKomutu(CommandContext<CommandSourceStack> ctx, BotZeka.Zorluk z) {
		List<String> hatalar = new ArrayList<>();
		int n = doldur(ctx.getSource().getServer(), z, hatalar);
		if (!hatalar.isEmpty()) ctx.getSource().sendFailure(Ceviri.coz(hatalar.getFirst()));
		ctx.getSource().sendSuccess(() -> Component.translatable("sampiyonlar.bot.dolduruldu", n), true);
		return n;
	}

	static List<String> liste(JsonArray a) {
		List<String> l = new ArrayList<>();
		if (a != null) for (JsonElement e : a) l.add(e.getAsString());
		return l;
	}

	static { MacDurumu.kaydet("BotSecimGecmisi", MacDurumu.NORMAL, Botlar::macBasiGecmis, null, b -> GECMIS.clear()); } // sıfırlama defteri: yalnız sunucu duruşunda silinir
}
