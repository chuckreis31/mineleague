package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.KomutDili;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.GeribildirimDurumPayload;
import com.kuzencraft.sampiyonlar.network.GeribildirimPayload;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Oyuncunun geri bildirimi; tek kayıt yolu {@link #kaydet}: metin, puan (0-5), konu, kaynak, dil, mod sürümü, son maç kimliği
 * ve şampiyon {@code <dünya>/mineleague/geribildirim.jsonl} dosyasına bir satır olarak eklenir, sonra açık hedeflere
 * ({@link UzakGonderici}: geliştiricinin gömülü adresi ve/veya sunucu sahibinin adresi) anonim olarak gider.
 * <ul>
 * <li>{@code /geribildirim <metin>} ({@code /feedback}): eskisi gibi doğrudan kaydeder (kaynak "komut").</li>
 * <li>Argümansız {@code /geribildirim}: istemcide mod varsa geri bildirim penceresini açar ({@link GeribildirimDurumPayload#AC};
 * maç sonu ekranındaki düğme ve maç bitince sohbete giden satır da bunu çalıştırır). Pencere {@link GeribildirimPayload}
 * yollar (kaynak "pencere"), sonucu {@link GeribildirimDurumPayload#SONUC} ile döner.</li>
 * </ul>
 * Pencere kendiliğinden açılmaz; maç dışında tuş/HUD yok (sessiz mod).
 */
public final class Geribildirim {
	public static final String DOSYA = "geribildirim.jsonl";
	/** En çok karakter (pencere de aynı sınırı uygular). */
	public static final int AZAMI_KARAKTER = 1000;
	/** Konular (paketteki sıra; dosyaya ve gövdeye bu adlarla yazılır). */
	public static final String[] KONULAR = {"genel", "denge", "hata", "oneri"};
	public static final String KAYNAK_PENCERE = "pencere", KAYNAK_KOMUT = "komut";
	/** Aynı oyuncudan iki geri bildirim arası (ms) ve dosya sınırı (sunucu diskini doldurmasın). */
	private static final long BEKLEME_MS = 30_000, DOSYA_SINIRI = 5L * 1024 * 1024;
	private static final Map<UUID, Long> SON = new HashMap<>();
	private static final Gson GSON = new Gson();

	private Geribildirim() {}

	public static void komutKaydet(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("geribildirim").executes(ctx -> pencereAc(ctx.getSource()))
				.then(Commands.argument("metin", StringArgumentType.greedyString())
						.executes(ctx -> komutla(ctx.getSource(), StringArgumentType.getString(ctx, "metin")))));
	}

	/** Paket alıcısı (ModNetworking): pencereden gelen geri bildirim. */
	public static void paketAl(GeribildirimPayload paket, ServerPlayer p) {
		String hata = kaydet(p.level().getServer(), p, paket.metin(), paket.puan(), paket.konu(), KAYNAK_PENCERE);
		if (ServerPlayNetworking.canSend(p, GeribildirimDurumPayload.TYPE)) {
			ServerPlayNetworking.send(p, new GeribildirimDurumPayload(GeribildirimDurumPayload.SONUC, UzakGonderici.geribildirimHedefi(), hata == null ? "" : hata));
		}
	}

	/** Testler için bekleme sıfırlanır. */
	public static void beklemeSifirla() {
		SON.clear();
	}

	/** Argümansız komut: istemcide mod varsa pencereyi aç, yoksa eskisi gibi "metin yaz". */
	private static int pencereAc(CommandSourceStack src) {
		ServerPlayer p = src.getPlayer();
		if (p == null || !ServerPlayNetworking.canSend(p, GeribildirimDurumPayload.TYPE)) {
			src.sendFailure(Component.translatable("sampiyonlar.geribildirim.bos"));
			return 0;
		}
		ServerPlayNetworking.send(p, new GeribildirimDurumPayload(GeribildirimDurumPayload.AC, UzakGonderici.geribildirimHedefi(), ""));
		return 1;
	}

	private static int komutla(CommandSourceStack src, String metin) {
		String hata = kaydet(src.getServer(), src.getPlayer(), metin, 0, 0, KAYNAK_KOMUT);
		if (hata != null) {
			src.sendFailure(Ceviri.coz(hata));
			return 0;
		}
		src.sendSuccess(() -> Component.translatable("sampiyonlar.geribildirim.tesekkur").withStyle(ChatFormatting.GREEN), false);
		int hedef = UzakGonderici.geribildirimHedefi();
		if (hedef != 0) {
			String anahtar = (hedef & UzakGonderici.HEDEF_GELISTIRICI) != 0 ? "sampiyonlar.geribildirim.iletilecek_gelistirici" : "sampiyonlar.geribildirim.iletilecek";
			src.sendSuccess(() -> Component.translatable(anahtar).withStyle(ChatFormatting.GRAY), false);
		}
		return 1;
	}

	/** Metni temizler: baş/son boşluk, denetim karakterleri (satır sonu kalır), yön değiştiren biçim karakterleri, §; en çok {@link #AZAMI_KARAKTER}. */
	public static String temizle(String metin) {
		if (metin == null) return "";
		String m = metin.replace("\r\n", "\n").replace('\r', '\n').replace('\t', ' ');
		StringBuilder sb = new StringBuilder(m.length());
		m.codePoints().forEach(c -> {
			if (c == '\n' || !(Character.isISOControl(c) || c == '§' || (c >= 0x202A && c <= 0x202E) || (c >= 0x2066 && c <= 0x2069)
					|| c == 0x200E || c == 0x200F)) sb.appendCodePoint(c);
		});
		String s = sb.toString().replaceAll("\n{3,}", "\n\n").strip();
		if (s.length() > AZAMI_KARAKTER) {
			int son = Character.isHighSurrogate(s.charAt(AZAMI_KARAKTER - 1)) ? AZAMI_KARAKTER - 1 : AZAMI_KARAKTER;
			s = s.substring(0, son).strip();
		}
		return s;
	}

	/**
	 * Tek kayıt yolu (komut ve pencere): doğrular, dosyaya yazar, açıksa uzağa gönderir.
	 * @param p     gönderen (konsolsa null; kadro dışı izleyici de olabilir)
	 * @param puan  0 (verilmedi) - 5
	 * @param konu  {@link #KONULAR} sırası
	 * @return hata ({@link Ceviri#kod}) ya da başarıda null
	 */
	public static String kaydet(MinecraftServer server, ServerPlayer p, String metin, int puan, int konu, String kaynak) {
		if (puan < 0 || puan > 5 || konu < 0 || konu >= KONULAR.length) return Ceviri.kod("sampiyonlar.geribildirim.gecersiz");
		metin = temizle(metin);
		if (metin.isEmpty() && puan == 0) return Ceviri.kod(KAYNAK_PENCERE.equals(kaynak) ? "sampiyonlar.geribildirim.bos_pencere" : "sampiyonlar.geribildirim.bos");
		long simdi = System.currentTimeMillis();
		if (p != null) {
			Long son = SON.get(p.getUUID());
			if (son != null && simdi - son < BEKLEME_MS) {
				return Ceviri.kod("sampiyonlar.geribildirim.bekle", String.valueOf((BEKLEME_MS - (simdi - son) + 999) / 1000));
			}
		}
		String sampiyon = p == null ? "" : String.valueOf(p.getAttached(Sampiyonlar.SECILI_SAMPIYON) == null ? "" : p.getAttached(Sampiyonlar.SECILI_SAMPIYON));
		String dil = p == null ? "" : KomutDili.dil(p);
		String macId = MacKaydi.sonMacId();
		JsonObject o = new JsonObject();
		o.addProperty("zaman", Instant.now().toString());
		o.addProperty("modSurumu", MacKaydi.modSurumu());
		o.addProperty("macId", macId);
		if (p != null) {
			o.addProperty("uuid", p.getUUID().toString());
			o.addProperty("ad", p.getGameProfile().name());
			o.addProperty("sampiyon", sampiyon);
			o.addProperty("macta", Mac.mactaMi(p)); // eskiden takımı olan herkes için true yazıyordu (maç yokken de)
		}
		o.addProperty("puan", puan);
		o.addProperty("konu", KONULAR[konu]);
		o.addProperty("kaynak", kaynak);
		o.addProperty("dil", dil);
		o.addProperty("metin", metin);
		Path d = MacKaydi.klasor(server).resolve(DOSYA);
		try {
			Files.createDirectories(d.getParent());
			if (Files.exists(d) && Files.size(d) > DOSYA_SINIRI) return Ceviri.kod("sampiyonlar.geribildirim.dolu");
			Files.writeString(d, GSON.toJson(o) + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (IOException e) {
			Sampiyonlar.LOGGER.warn("Geri bildirim yazılamadı", e);
			return Ceviri.kod("sampiyonlar.geribildirim.hata");
		}
		if (p != null) SON.put(p.getUUID(), simdi);
		Sampiyonlar.LOGGER.info("Geri bildirim ({}, {}, puan {}, {}): {}", p == null ? "konsol" : p.getGameProfile().name(), kaynak, puan, KONULAR[konu],
				metin.replace("\n", "\\n")); // satır sonu günlükte sahte satır üretmesin
		try {
			UzakGonderici.geribildirim(UzakGonderici.geribildirimGovdesi(metin, puan, KONULAR[konu], sampiyon, dil, macId, kaynak));
		} catch (RuntimeException e) {
			Sampiyonlar.LOGGER.warn("Geri bildirim gönderilemedi", e); // yerel kayıt yazıldı; oyuncu etkilenmez
		}
		return null;
	}

	/** Maç bitti: oyuncuya bir kez tıklanır "Geri bildirim ver" satırı (yalnız istemcide mod varsa; komut oyuncunun dilinde). */
	static void davetEt(ServerPlayer p) {
		if (Botlar.botMu(p) || !ServerPlayNetworking.canSend(p, GeribildirimDurumPayload.TYPE)) return;
		String komut = "/" + KomutDili.yol(KomutDili.dil(p), "geribildirim");
		p.sendSystemMessage(Component.translatable("sampiyonlar.geribildirim.davet_on").withStyle(ChatFormatting.GRAY)
				.append(Component.translatable("sampiyonlar.geribildirim.davet").withStyle(Style.EMPTY.withColor(ChatFormatting.GOLD).withUnderlined(true)
						.withClickEvent(new ClickEvent.RunCommand(komut))
						.withHoverEvent(new HoverEvent.ShowText(Component.translatable("sampiyonlar.geribildirim.davet_ipucu"))))));
	}

	static { MacDurumu.sunucuDurunca("Geribildirim", Geribildirim::beklemeSifirla); MacDurumu.kanca("Geribildirim.bekleme", Geribildirim::beklemeSifirla); } // sıfırlama defteri
}
