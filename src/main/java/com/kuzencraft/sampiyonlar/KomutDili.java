package com.kuzencraft.sampiyonlar;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;

/**
 * Komut adlarının dilleri. Komutlar kodda Türkçe yazılır ({@code /vadi kur onay}); sunucu açılırken
 * {@code data/sampiyonlar/komutlar.json}'daki her dil için Türkçe ağacın her düz kelime dalına o dilin adı takma ad
 * olarak eklenir ({@code /rift setup confirm}). Takma ad dalı aslının bütün alt dallarını paylaşır (yönlendirme değil),
 * böylece argümandan sonra gelen kelimeler de çalışır. Her ad herkes için <b>çalışır</b> (konsol, komut blokları, testler
 * Türkçe yazar; arkadaşın söylediği komut öbür dilde de tutar), ama oyuncuya <b>önerilen</b> ağaç yalnız kendi dilindedir:
 * takma ad dalı {@link TakmaAd} (hangi dillerin adı olduğunu taşır), {@code mixin/KomutDiliMixin} gönderilen ağacı
 * {@link #onerilir} ile süzer (Türkçe istemci {@code /vadi baslat}, İngilizce {@code /rift start}; json'da bloğu olmayan dil
 * İngilizce görür, çevirisi olmayan kelime Türkçe kalır). Oyuncu dil değiştirince ağaç yeniden gider
 * ({@code mixin/KomutDiliYenileMixin}). Oyuncuya tıklanır komut yazan mesaj komutu {@link #yol} ile oyuncunun dilinde yazar
 * (tıklanan komut istemcinin ağacında yoksa istemci "ayrıştırılamadı" onayı sorar).
 * {@link #yol} oyuncunun diline göre gösterilecek adı verir (yardım ve mesajlar için).
 *
 * <p>{@code /mineleague} (kısaca {@code /ml}): moddaki bütün komutları oyuncunun dilinde, yetkisine göre listeler;
 * satıra tıklayınca komut sohbete yazılır. Liste ve sözdizimi json'daki "yardim"; açıklamalar
 * {@code sampiyonlar.yardim.<yol>} çeviri anahtarları. Alt dal: {@code /mineleague veri} (maç verisi paylaşımı, {@code mac/MacVerisi}).
 */
public final class KomutDili {
	private KomutDili() {}

	/** Modun kök komutları (takma adlar yalnız bunlara eklenir). */
	private static final List<String> KOKLER = List.of("sampiyon", "vadi", "ff", "teslim", "remake", "geribildirim",
			Kimlik.komut(), Kimlik.kisaKomut()); // yardım kökü içerik setinin adıyla (Kimlik; iç yolu "mineleague")
	public static final String VARSAYILAN_DIL = "en_us";

	/** dil -> (Türkçe kelime -> ad), dil -> (Türkçe yol -> ad) */
	private static final Map<String, Map<String, String>> KELIMELER = new LinkedHashMap<>();
	private static final Map<String, Map<String, String>> YOLLAR = new LinkedHashMap<>();
	private static final List<String> YARDIM = new ArrayList<>();

	static {
		try (InputStream in = KomutDili.class.getResourceAsStream("/data/sampiyonlar/komutlar.json")) {
			JsonObject kok = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (Map.Entry<String, JsonElement> d : kok.getAsJsonObject("diller").entrySet()) {
				JsonObject o = d.getValue().getAsJsonObject();
				KELIMELER.put(d.getKey(), harita(o.getAsJsonObject("kelimeler")));
				YOLLAR.put(d.getKey(), harita(o.getAsJsonObject("yollar")));
			}
			kok.getAsJsonArray("yardim").forEach(e -> YARDIM.add(e.getAsString()));
			// İçerik setinin kendi kelimeleri (kimlik.json → komutKelimeleri; ör. özgün modda /rift yerine /vale)
			Kimlik.komutKelimeleri().forEach((dil, m) -> KELIMELER.computeIfAbsent(dil, x -> new LinkedHashMap<>()).putAll(m));
		} catch (Exception e) {
			Sampiyonlar.LOGGER.error("komutlar.json okunamadı", e);
		}
	}

	private static Map<String, String> harita(JsonObject o) {
		Map<String, String> m = new LinkedHashMap<>();
		if (o != null) o.entrySet().forEach(e -> m.put(e.getKey(), e.getValue().getAsString()));
		return m;
	}

	public static List<String> diller() {
		return List.copyOf(KELIMELER.keySet());
	}

	/** Türkçe yoldaki son kelimenin o dildeki adı (bilinmiyorsa Türkçesi). {@code yol}: boşlukla ayrılmış Türkçe kelimeler. */
	public static String kelime(String dil, String yol) {
		Map<String, String> y = YOLLAR.get(dil);
		if (y != null && y.containsKey(yol)) return y.get(yol);
		String son = yol.substring(yol.lastIndexOf(' ') + 1);
		Map<String, String> k = KELIMELER.get(dil);
		return k != null ? k.getOrDefault(son, son) : son;
	}

	/** {@code ad}, Türkçe {@code ebeveyn} yolunun altındaki bir Türkçe kelimenin bu dildeki takma adı mı? */
	public static boolean cevirisiMi(String dil, String ebeveyn, String ad) {
		java.util.Set<String> adaylar = new java.util.HashSet<>();
		Map<String, String> k = KELIMELER.get(dil);
		if (k != null) adaylar.addAll(k.keySet());
		Map<String, String> y = YOLLAR.get(dil);
		if (y != null) for (String yol : y.keySet()) adaylar.add(yol.substring(yol.lastIndexOf(' ') + 1));
		for (String tr : adaylar) {
			if (!tr.equals(ad) && kelime(dil, ebeveyn + " " + tr).equals(ad)) return true;
		}
		return false;
	}

	/** Türkçe komut yolunun ({@code "vadi kur onay"}) o dildeki hâli ({@code "rift setup confirm"}); başında / yok. */
	public static String yol(String dil, String turkceYol) {
		turkceYol = Kimlik.gorunenYol(turkceYol);
		if (dil == null || dil.startsWith("tr")) return turkceYol;
		String[] p = turkceYol.trim().split(" +");
		StringBuilder sb = new StringBuilder();
		StringBuilder onek = new StringBuilder();
		for (String s : p) {
			if (onek.length() > 0) onek.append(' ');
			onek.append(s);
			if (sb.length() > 0) sb.append(' ');
			sb.append(KELIMELER.containsKey(dil) ? kelime(dil, onek.toString()) : kelime(VARSAYILAN_DIL, onek.toString()));
		}
		return sb.toString();
	}

	/** Oyuncunun istemci dili ("tr_tr", "en_us"...); konsol ve bilinmeyen için İngilizce. */
	public static String dil(CommandSourceStack src) {
		ServerPlayer p = src.getPlayer();
		return p != null ? dil(p) : VARSAYILAN_DIL;
	}

	public static String dil(ServerPlayer p) {
		String d = p.clientInformation().language();
		d = d == null ? VARSAYILAN_DIL : d.toLowerCase(Locale.ROOT);
		if (d.startsWith("tr")) return "tr_tr";
		return KELIMELER.containsKey(d) ? d : VARSAYILAN_DIL;
	}

	// --- Takma adlar -------------------------------------------------------------------------------------------

	/**
	 * Bir dilin takma ad dalı: aslının ({@link #asil}) {@link #diller} dillerindeki adı. Ağaçta sıradan düz kelime gibi
	 * davranır (istemciye de öyle gider); yalnız öneri süzmesi ({@link #onerilir}) dilini okur.
	 */
	public static final class TakmaAd extends LiteralCommandNode<CommandSourceStack> {
		public final CommandNode<CommandSourceStack> asil;
		public final java.util.Set<String> diller = new java.util.LinkedHashSet<>();

		TakmaAd(String ad, CommandNode<CommandSourceStack> asil) {
			super(ad, asil.getCommand(), asil.getRequirement(), asil.getRedirect(), asil.getRedirectModifier(), asil.isFork());
			this.asil = asil;
		}
	}

	/**
	 * {@code ebeveyn} altındaki {@code dal}, oyuncuya giden komut ağacında (öneriler) bulunsun mu? Takma ad yalnız kendi
	 * dilinde; Türkçe aslı, oyuncunun dilinde takma adı yoksa (Türkçe istemci ya da çevirisiz kelime). Oyuncu olmayan
	 * kaynak ve moddan olmayan dallar her zaman. Yazılan komutun çalışmasını etkilemez.
	 */
	public static boolean onerilir(CommandNode<?> ebeveyn, CommandNode<?> dal, Object kaynak) {
		if (!(kaynak instanceof CommandSourceStack src) || !(src.getEntity() instanceof ServerPlayer p)) return true;
		return onerilir(ebeveyn, dal, dil(p));
	}

	public static boolean onerilir(CommandNode<?> ebeveyn, CommandNode<?> dal, String dil) {
		if (dal instanceof TakmaAd t) return t.diller.contains(dil);
		if (ebeveyn == null) return true;
		for (CommandNode<?> kardes : ebeveyn.getChildren()) {
			if (kardes instanceof TakmaAd t && t.asil == dal && t.diller.contains(dil)) return false;
		}
		return true;
	}

	/** Bütün kök komutlar kaydedildikten sonra çağrılır. */
	public static void takmaAdlarEkle(CommandDispatcher<CommandSourceStack> d) {
		d.register(yardimAgaci(Kimlik.komut())); // önce: alt dalları (veri) da takma ad alsın
		d.register(yardimAgaci(Kimlik.kisaKomut()));
		CommandNode<CommandSourceStack> kok = d.getRoot();
		for (String k : KOKLER) {
			CommandNode<CommandSourceStack> n = kok.getChild(k);
			if (n != null) ekle(kok, n, k);
		}
	}

	/** Önce alt dallar (takma adları aslına eklensin), sonra bu dalın her dildeki takma adı ebeveynine. */
	private static void ekle(CommandNode<CommandSourceStack> ebeveyn, CommandNode<CommandSourceStack> n, String yol) {
		for (CommandNode<CommandSourceStack> c : new ArrayList<>(n.getChildren())) {
			ekle(n, c, c instanceof LiteralCommandNode ? yol + " " + c.getName() : yol + " <" + c.getName() + ">");
		}
		if (!(n instanceof LiteralCommandNode)) return;
		for (String dil : KELIMELER.keySet()) {
			String ad = kelime(dil, yol);
			if (ad.equals(n.getName())) continue;
			CommandNode<CommandSourceStack> var = ebeveyn.getChild(ad);
			if (var instanceof TakmaAd t && t.asil == n) {
				t.diller.add(dil); // iki dilde aynı ad: tek dal, iki dil
				continue;
			}
			if (var != null) continue; // başka bir kelimeyle çakışıyor: bu dilde Türkçesi kalır (aslı önerilir)
			TakmaAd t = new TakmaAd(ad, n);
			t.diller.add(dil);
			for (CommandNode<CommandSourceStack> c : n.getChildren()) t.addChild(c);
			ebeveyn.addChild(t);
		}
	}

	// --- /mineleague ----------------------------------------------------------------------------------------------

	private static LiteralArgumentBuilder<CommandSourceStack> yardimAgaci(String ad) {
		return Commands.literal(ad).executes(ctx -> {
			CommandSourceStack src = ctx.getSource();
			src.sendSuccess(() -> yardim(src, ctx.getSource().getServer().getCommands().getDispatcher()), false);
			return 1;
		}).then(com.kuzencraft.sampiyonlar.mac.MacVerisi.komut()) // /mineleague veri [ac|kapat], op: veri sunucu ac|kapat
				.then(Commands.literal("gorunum").executes(ctx -> gorunumEkrani(ctx.getSource()))); // Ar-Ge 27 C: görünüm ayar ekranı
	}

	/** {@code /mineleague gorunum}: istemcinin görünüm ayar ekranını açar (ayarlar yalnız istemcide). */
	private static int gorunumEkrani(CommandSourceStack src) {
		net.minecraft.server.level.ServerPlayer p = src.getPlayer();
		if (p == null || !net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p,
				com.kuzencraft.sampiyonlar.network.GorunumEkraniPayload.TYPE)) return 0;
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, com.kuzencraft.sampiyonlar.network.GorunumEkraniPayload.INSTANCE);
		return 1;
	}

	public static MutableComponent yardim(CommandSourceStack src, CommandDispatcher<CommandSourceStack> d) {
		String dil = dil(src);
		MutableComponent m = Component.translatable("sampiyonlar.yardim.baslik").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		boolean opBaslik = false;
		for (String satir : YARDIM) {
			String[] p = Kimlik.gorunenYol(satir).split(" +"); // komut ağacı ve görünen ad: setin kök adı
			String[] ic = satir.split(" +");                      // yardım anahtarı: iç (Türkçe) yol
			// Yetki: baştaki düz kelimelerin yolu
			CommandNode<CommandSourceStack> n = d.getRoot();
			boolean op = false;
			List<String> anahtar = new ArrayList<>();
			for (int i = 0; i < p.length; i++) {
				String s = p[i];
				if (s.startsWith("<") || s.startsWith("[")) break;
				anahtar.add(ic[i].replace('|', '_'));
				if (s.contains("|") || n == null) continue;
				n = n.getChild(s);
				if (n != null && !n.canUse(src)) n = null;
				if (n != null && n.getRequirement() != null && !n.getRequirement().test(src.withPermission(net.minecraft.server.permissions.PermissionSet.NO_PERMISSIONS))) op = true;
			}
			if (n == null) continue;
			if (op && !opBaslik) {
				m.append(Component.literal("\n")).append(Component.translatable("sampiyonlar.yardim.yonetici").withStyle(ChatFormatting.GOLD));
				opBaslik = true;
			}
			String goster = "/" + cevir(dil, p);
			String yaz = "/" + cevir(dil, kirp(p)) + " ";
			m.append(Component.literal("\n" + goster).withStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW)
					.withClickEvent(new ClickEvent.SuggestCommand(yaz))
					.withHoverEvent(new HoverEvent.ShowText(Component.translatable("sampiyonlar.yardim.tikla")))))
					.append(Component.literal(" — ").withStyle(ChatFormatting.DARK_GRAY))
					.append(Component.translatable("sampiyonlar.yardim." + String.join(".", anahtar)).withStyle(ChatFormatting.GRAY));
		}
		m.append(Component.literal("\n")).append(Component.translatable("sampiyonlar.yardim.diller", String.join(", ", diller())).withStyle(ChatFormatting.DARK_GRAY));
		return m;
	}

	/** Satırı dile çevirir: düz kelimeler yol olarak, a|b seçenekleri ve &lt;arg&gt; adları tek tek. */
	private static String cevir(String dil, String[] p) {
		StringBuilder sb = new StringBuilder();
		StringBuilder turkceYol = new StringBuilder();
		for (String s : p) {
			if (sb.length() > 0) sb.append(' ');
			char ac = s.charAt(0);
			boolean parantez = ac == '<' || ac == '[';
			String ic = parantez ? s.substring(1, s.length() - 1) : s;
			List<String> parca = new ArrayList<>();
			for (String sec : ic.split("\\|")) {
				String yol = (turkceYol.length() > 0 ? turkceYol + " " : "") + sec;
				parca.add(dil.startsWith("tr") ? sec : kelime(KELIMELER.containsKey(dil) ? dil : VARSAYILAN_DIL, yol));
			}
			if (!parantez && !ic.contains("|")) {
				if (turkceYol.length() > 0) turkceYol.append(' ');
				turkceYol.append(ic);
			}
			String j = String.join("|", parca);
			sb.append(parantez ? ac + j + (ac == '<' ? ">" : "]") : j);
		}
		return sb.toString();
	}

	/** Tıklayınca yazılacak kısım: ilk seçenek/argümana kadar. */
	private static String[] kirp(String[] p) {
		List<String> l = new ArrayList<>();
		for (String s : p) {
			if (s.startsWith("<") || s.startsWith("[") || s.contains("|")) break;
			l.add(s);
		}
		return l.toArray(String[]::new);
	}
}
